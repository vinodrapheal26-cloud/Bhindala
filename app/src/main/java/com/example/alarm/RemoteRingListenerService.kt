package com.example.alarm

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.RemoteRingRecord
import com.example.data.repository.BhindlaRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Process-wide owner of the single [OfflineDirectRingManager] socket listener so that
 * both [RemoteRingListenerService] (background) and BhindlaViewModel (foreground fallback)
 * share one TCP/UDP port binding without BindException collisions.
 */
object OfflineDirectRingHub {
    private val lock = Any()
    private val owners = mutableSetOf<String>()
    @Volatile
    private var manager: OfflineDirectRingManager? = null
    @Volatile
    private var managerOwnerUserId: String = ""

    private val _discoveredPeers = MutableStateFlow<List<LocalRingPeer>>(emptyList())
    val discoveredPeers: StateFlow<List<LocalRingPeer>> = _discoveredPeers.asStateFlow()

    private val _savedManualIp = MutableStateFlow("")
    val savedManualIp: StateFlow<String> = _savedManualIp.asStateFlow()

    @Volatile
    var onMoodSyncReceived: ((emotionKey: String, colorHex: String, emoji: String, label: String, senderName: String) -> Unit)? = null

    fun ensureManager(context: Context, userId: String, localDeviceId: String): OfflineDirectRingManager {
        val appCtx = context.applicationContext
        val resolvedUid = userId.ifBlank {
            RemoteRingGuardPrefs.loadContext(appCtx).userId
        }
        val resolvedDevice = localDeviceId.ifBlank {
            RemoteRingGuardPrefs.loadContext(appCtx).localDeviceId
        }
        synchronized(lock) {
            val existing = manager
            if (existing != null && (resolvedUid.isBlank() || managerOwnerUserId == resolvedUid)) {
                return existing
            }
            existing?.stop()
            val fresh = OfflineDirectRingManager(
                appContext = appCtx,
                localDeviceId = resolvedDevice.ifBlank { "unknown_device" },
                currentUserId = resolvedUid,
                onIncomingRing = { ringId, senderName, message, bypassSilent ->
                    if (RemoteRingDeduper.markAndCheckIfNew(appCtx, ringId)) {
                        RemoteRingListenerService.triggerWithWakeLock(
                            context = appCtx,
                            ringId = ringId,
                            senderName = senderName,
                            message = message,
                            bypassSilent = bypassSilent
                        )
                    }
                },
                onIncomingStop = { ringId ->
                    AlarmScheduler.stopRemoteRing(appCtx, ringId)
                    if (RemoteRingGuardPrefs.activeIncomingRingId.value == ringId) {
                        RemoteRingGuardPrefs.setActiveIncomingRingId(null)
                    }
                },
                onIncomingMoodSync = { emotionKey, moodColorHex, moodEmoji, moodLabel, senderName ->
                    onMoodSyncReceived?.invoke(emotionKey, moodColorHex, moodEmoji, moodLabel, senderName)
                }
            )
            manager = fresh
            managerOwnerUserId = resolvedUid
            return fresh
        }
    }

    fun retain(owner: String, context: Context, userId: String, localDeviceId: String): OfflineDirectRingManager {
        val mgr = ensureManager(context, userId, localDeviceId)
        val hasUiOwner: Boolean
        synchronized(lock) {
            owners.add(owner)
            hasUiOwner = owners.any { it.startsWith("bhindla_viewmodel") }
        }
        val guardCtx = RemoteRingGuardPrefs.loadContext(context)
        mgr.updatePairingContext(
            name = guardCtx.displayName,
            spaceId = guardCtx.sharedSpaceId,
            spaceInviteCode = guardCtx.inviteCode
        )
        mgr.setLowPowerMode(!hasUiOwner)
        runCatching { mgr.start() }
        return mgr
    }

    fun release(owner: String) {
        val toStop: OfflineDirectRingManager?
        val stillHasUiOwner: Boolean
        val activeMgr: OfflineDirectRingManager?
        synchronized(lock) {
            owners.remove(owner)
            stillHasUiOwner = owners.any { it.startsWith("bhindla_viewmodel") }
            activeMgr = manager
            toStop = if (owners.isEmpty()) manager else null
        }
        if (toStop != null) {
            toStop.stop()
        } else {
            activeMgr?.setLowPowerMode(!stillHasUiOwner)
        }
    }

    fun setLowPowerMode(enabled: Boolean) {
        manager?.setLowPowerMode(enabled)
    }

    fun currentOrNull(): OfflineDirectRingManager? = manager

    fun publishPeers(peers: List<LocalRingPeer>) {
        _discoveredPeers.value = peers
    }

    fun publishManualIp(ip: String) {
        _savedManualIp.value = ip
    }
}

/**
 * Sticky foreground service that keeps Remote Ring listening alive even when Bhindla
 * is minimized, the screen is locked/off, or the task is swiped away from recents.
 *
 * Listens on BOTH:
 * 1) Cloud Firestore (`remoteRings` owned by user + shared via `sharedViewerUids`)
 * 2) Local Wi-Fi / Mobile Hotspot direct LAN sockets via [OfflineDirectRingHub]
 */
class RemoteRingListenerService : Service() {

    private var ownRegistration: ListenerRegistration? = null
    private var sharedRegistration: ListenerRegistration? = null
    private var attachedUserId: String = ""
    private var initialOwnLoaded = false
    private var initialSharedLoaded = false
    private val knownRings = ConcurrentHashMap<String, RemoteRingRecord>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE_GUARD) {
            RemoteRingGuardPrefs.setEnabled(this, false)
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        if (!RemoteRingGuardPrefs.isEnabled(this)) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val uid = resolveActiveUserId()
        if (uid.isBlank()) {
            Log.d(TAG, "No signed-in user for Remote Ring Guard; stopping service.")
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        startForegroundSafely()
        RemoteRingGuardPrefs.setServiceRunning(true)

        val guardCtx = RemoteRingGuardPrefs.loadContext(this)
        val mgr = OfflineDirectRingHub.retain(
            owner = HUB_OWNER,
            context = this,
            userId = uid,
            localDeviceId = guardCtx.localDeviceId
        )
        mgr.updatePairingContext(
            name = guardCtx.displayName,
            spaceId = guardCtx.sharedSpaceId,
            spaceInviteCode = guardCtx.inviteCode
        )

        attachFirestoreListenersIfNeeded(uid)
        return START_STICKY
    }

    override fun onDestroy() {
        detachFirestoreListeners()
        OfflineDirectRingHub.release(HUB_OWNER)
        RemoteRingGuardPrefs.setServiceRunning(false)
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Re-request start if user still has Background Ring Guard enabled.
        if (RemoteRingGuardPrefs.isEnabled(this) && resolveActiveUserId().isNotBlank()) {
            startIfEnabled(applicationContext)
        }
    }

    private fun stopSelfCleanly() {
        detachFirestoreListeners()
        OfflineDirectRingHub.release(HUB_OWNER)
        RemoteRingGuardPrefs.setServiceRunning(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundSafely() {
        val notification = buildGuardNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to promote RemoteRingListenerService to foreground: ${e.message}")
            stopSelfCleanly()
        }
    }

    private fun buildGuardNotification(): Notification {
        val openPending = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, NotificationHelper.CHANNEL_RING_GUARD)
            .setSmallIcon(R.drawable.ic_notif_bhindla)
            .setContentTitle("Ring Standby")
            .setContentText("Tap to manage or hide")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setBadgeIconType(NotificationCompat.BADGE_ICON_NONE)
            .setOngoing(true)
            .setSilent(true)
            .setLocalOnly(true)
            .setShowWhen(false)
            .setContentIntent(openPending)
            .build()
    }

    private fun resolveActiveUserId(): String {
        val authUid = runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) "" else FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        }.getOrDefault("")
        if (authUid.isNotBlank()) return authUid
        return RemoteRingGuardPrefs.loadContext(this).userId
    }

    private fun attachFirestoreListenersIfNeeded(uid: String) {
        if (attachedUserId == uid && ownRegistration != null && sharedRegistration != null) {
            return
        }
        detachFirestoreListeners()
        attachedUserId = uid
        initialOwnLoaded = false
        initialSharedLoaded = false
        knownRings.clear()

        val db = runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) return
            val databaseId = getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), databaseId)
        }.getOrNull() ?: return

        ownRegistration = db.collection(BhindlaRepository.COL_REMOTE_RINGS)
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Own remoteRings listener error: ${error.message}")
                    return@addSnapshotListener
                }
                val records = snap?.toObjects(
                    RemoteRingRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).orEmpty()
                val isInitial = !initialOwnLoaded
                initialOwnLoaded = true
                handleRemoteRingBatch(records, uid, isInitial)
            }

        sharedRegistration = db.collection(BhindlaRepository.COL_REMOTE_RINGS)
            .whereArrayContains("sharedViewerUids", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Shared remoteRings listener error: ${error.message}")
                    return@addSnapshotListener
                }
                val records = snap?.toObjects(
                    RemoteRingRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).orEmpty()
                val isInitial = !initialSharedLoaded
                initialSharedLoaded = true
                handleRemoteRingBatch(records, uid, isInitial)
            }
    }

    private fun detachFirestoreListeners() {
        ownRegistration?.remove()
        ownRegistration = null
        sharedRegistration?.remove()
        sharedRegistration = null
        attachedUserId = ""
    }

    private fun handleRemoteRingBatch(
        records: List<RemoteRingRecord>,
        currentUserId: String,
        isInitialSnapshot: Boolean
    ) {
        val guardCtx = RemoteRingGuardPrefs.loadContext(this)
        val localDeviceId = guardCtx.localDeviceId
        val nowSec = System.currentTimeMillis() / 1000L
        val maxAge = if (isInitialSnapshot) {
            RemoteRingEligibility.INITIAL_SNAPSHOT_MAX_AGE_SEC
        } else {
            RemoteRingEligibility.LIVE_EVENT_MAX_AGE_SEC
        }

        records.forEach { ring ->
            if (ring.id.isNotBlank()) {
                knownRings[ring.id] = ring
            }
        }

        // Stop currently ringing incoming alert if sender stopped/dismissed it.
        val activeId = RemoteRingGuardPrefs.activeIncomingRingId.value
        if (activeId != null) {
            val match = knownRings[activeId]
            if (match != null && match.status != "RINGING") {
                AlarmScheduler.stopRemoteRing(this, activeId)
                RemoteRingGuardPrefs.setActiveIncomingRingId(null)
            }
        }

        // Trigger the freshest eligible incoming ring; mark stale historical rings as handled.
        var triggeredInBatch = false
        records.sortedByDescending { it.createdAt?.seconds ?: nowSec }.forEach { ring ->
            if (ring.id.isBlank()) return@forEach
            val alreadyHandled = RemoteRingDeduper.isHandled(this, ring.id)
            val eligible = RemoteRingEligibility.shouldTrigger(
                status = ring.status,
                senderDeviceId = ring.senderDeviceId,
                localDeviceId = localDeviceId,
                targetUserId = ring.targetUserId,
                currentUserId = currentUserId,
                createdAtSec = ring.createdAt?.seconds,
                nowSec = nowSec,
                alreadyHandled = alreadyHandled,
                maxAgeSec = maxAge
            )
            if (eligible && !triggeredInBatch) {
                if (RemoteRingDeduper.markAndCheckIfNew(this, ring.id)) {
                    triggeredInBatch = true
                    triggerWithWakeLock(
                        context = this,
                        ringId = ring.id,
                        senderName = ring.authorName,
                        message = ring.message,
                        bypassSilent = ring.bypassSilent
                    )
                }
            } else if (isInitialSnapshot && !alreadyHandled) {
                // Prevent old historical records from firing later on reconnect.
                RemoteRingDeduper.markHandled(this, ring.id)
            }
        }
    }

    companion object {
        private const val TAG = "RemoteRingGuard"
        private const val HUB_OWNER = "remote_ring_service"
        const val NOTIFICATION_ID = 9410
        const val ACTION_START = "com.example.bhindla.ACTION_START_RING_GUARD"
        const val ACTION_REFRESH_CONTEXT = "com.example.bhindla.ACTION_REFRESH_RING_GUARD"
        const val ACTION_PAUSE_GUARD = "com.example.bhindla.ACTION_PAUSE_RING_GUARD"

        fun startIfEnabled(context: Context) {
            val appCtx = context.applicationContext
            if (!RemoteRingGuardPrefs.isEnabled(appCtx)) return
            val hasUser = runCatching {
                if (FirebaseApp.getApps(appCtx).isNotEmpty() &&
                    !FirebaseAuth.getInstance().currentUser?.uid.isNullOrBlank()
                ) {
                    true
                } else {
                    RemoteRingGuardPrefs.loadContext(appCtx).userId.isNotBlank()
                }
            }.getOrDefault(false)
            if (!hasUser) return

            val intent = Intent(appCtx, RemoteRingListenerService::class.java).apply {
                action = ACTION_START
            }
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (e: Exception) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    e is ForegroundServiceStartNotAllowedException
                ) {
                    Log.w(TAG, "Deferred starting RemoteRingListenerService (background FGS restriction): ${e.message}")
                } else {
                    Log.w(TAG, "Could not start RemoteRingListenerService: ${e.message}")
                }
            }
        }

        fun refreshContextIfRunning(context: Context) {
            if (!RemoteRingGuardPrefs.serviceRunning.value) return
            val appCtx = context.applicationContext
            val guardCtx = RemoteRingGuardPrefs.loadContext(appCtx)
            OfflineDirectRingHub.currentOrNull()?.updatePairingContext(
                name = guardCtx.displayName,
                spaceId = guardCtx.sharedSpaceId,
                spaceInviteCode = guardCtx.inviteCode
            )
            runCatching {
                appCtx.startService(
                    Intent(appCtx, RemoteRingListenerService::class.java).apply {
                        action = ACTION_REFRESH_CONTEXT
                    }
                )
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            runCatching {
                appCtx.stopService(Intent(appCtx, RemoteRingListenerService::class.java))
            }
            RemoteRingGuardPrefs.setServiceRunning(false)
        }

        internal fun triggerWithWakeLock(
            context: Context,
            ringId: String,
            senderName: String,
            message: String,
            bypassSilent: Boolean
        ) {
            val appCtx = context.applicationContext
            RemoteRingGuardPrefs.setActiveIncomingRingId(ringId)
            val wakeLock = runCatching {
                val pm = appCtx.getSystemService(PowerManager::class.java)
                pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "bhindla:remote_ring_wake")?.apply {
                    setReferenceCounted(false)
                    acquire(20_000L)
                }
            }.getOrNull()
            try {
                AlarmScheduler.triggerRemoteRing(
                    context = appCtx,
                    ringId = ringId,
                    senderName = senderName,
                    message = message,
                    forceMaxVolume = bypassSilent
                )
            } finally {
                // Keep lock briefly so AlarmSoundPlayer/full-screen notification finish starting;
                // it auto-expires after 20s even if we don't release immediately.
                if (wakeLock == null) Unit
            }
        }
    }
}
