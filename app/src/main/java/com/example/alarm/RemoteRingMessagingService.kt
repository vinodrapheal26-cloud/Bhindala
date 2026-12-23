package com.example.alarm

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * WhatsApp-style push receiver for Silent-Bypass Remote Rings.
 *
 * - ZERO persistent notification in the status bar / shade.
 * - ZERO background polling or battery drain.
 * - Wakes the phone immediately even when the app is closed, locked, or swiped from recents
 *   when triggered by a high-priority FCM data push from the Cloud Function in `functions/index.js`.
 */
class RemoteRingMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
        RemoteRingGuardPrefs.saveFcmToken(applicationContext, token, synced = false)
        RemoteRingPushRegistrar.uploadTokenIfPossible(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        if (data.isEmpty()) return

        val type = data["type"].orEmpty().trim().uppercase()
        val ringId = data["ringId"].orEmpty().trim()
        if (ringId.isBlank()) return

        when (type) {
            "REMOTE_RING" -> {
                val guardCtx = RemoteRingGuardPrefs.loadContext(applicationContext)
                val currentUid = resolveCurrentUserId(applicationContext)
                val senderDeviceId = data["senderDeviceId"].orEmpty().trim()
                val targetUserId = data["targetUserId"].orEmpty().trim()
                val senderName = data["senderName"].orEmpty().trim().ifBlank { "Connected Member" }
                val ringMsg = data["message"].orEmpty().trim().ifBlank { "Remote Ring from Bhindla" }
                val bypassSilent = data["bypassSilent"]?.toBooleanStrictOrNull() ?: true
                val createdAtSec = data["createdAtSec"]?.toLongOrNull()
                val nowSec = System.currentTimeMillis() / 1000L

                val eligible = RemoteRingEligibility.shouldTrigger(
                    status = "RINGING",
                    senderDeviceId = senderDeviceId,
                    localDeviceId = guardCtx.localDeviceId,
                    targetUserId = targetUserId,
                    currentUserId = currentUid,
                    createdAtSec = createdAtSec,
                    nowSec = nowSec,
                    alreadyHandled = RemoteRingDeduper.isHandled(applicationContext, ringId),
                    maxAgeSec = RemoteRingEligibility.LIVE_EVENT_MAX_AGE_SEC
                )

                if (eligible && RemoteRingDeduper.markAndCheckIfNew(applicationContext, ringId)) {
                    RemoteRingListenerService.triggerWithWakeLock(
                        context = applicationContext,
                        ringId = ringId,
                        senderName = senderName,
                        message = ringMsg,
                        bypassSilent = bypassSilent
                    )
                }
            }
            "REMOTE_RING_STOP" -> {
                AlarmScheduler.stopRemoteRing(applicationContext, ringId)
                if (RemoteRingGuardPrefs.activeIncomingRingId.value == ringId) {
                    RemoteRingGuardPrefs.setActiveIncomingRingId(null)
                }
            }
        }
    }

    private fun resolveCurrentUserId(context: Context): String {
        val authUid = runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) "" else FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        }.getOrDefault("")
        return authUid.ifBlank { RemoteRingGuardPrefs.loadContext(context).userId }
    }

    companion object {
        private const val TAG = "RemoteRingFCM"
    }
}

object RemoteRingPushRegistrar {
    private const val TAG = "RemoteRingPushReg"
    const val COL_FCM_TOKENS = "fcmTokens"

    fun buildTokenDocId(userId: String, deviceId: String): String {
        val safeUid = userId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(32)
        val safeDev = deviceId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(64)
        return "${safeUid}_${safeDev}".take(120)
    }

    fun syncTokenIfSignedIn(context: Context) {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) return
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
        if (uid.isBlank()) return

        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        RemoteRingGuardPrefs.saveFcmToken(appCtx, token, synced = false)
                        uploadTokenIfPossible(appCtx, token)
                    }
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "FCM token fetch failed: ${e.message}")
                    val cached = RemoteRingGuardPrefs.getFcmToken(appCtx)
                    RemoteRingGuardPrefs.setFcmTokenState(cached.isNotBlank(), false)
                }
        }.onFailure { e ->
            Log.w(TAG, "FirebaseMessaging unavailable: ${e.message}")
        }
    }

    fun uploadTokenIfPossible(context: Context, tokenOverride: String? = null) {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) return
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
        if (uid.isBlank()) return

        val token = (tokenOverride ?: RemoteRingGuardPrefs.getFcmToken(appCtx)).trim()
        if (token.length < 20) return

        val guardCtx = RemoteRingGuardPrefs.loadContext(appCtx)
        val deviceId = guardCtx.localDeviceId.trim().ifBlank { return }
        val docId = buildTokenDocId(uid, deviceId)
        val databaseId = runCatching { appCtx.getString(R.string.firestore_database_id) }.getOrNull().orEmpty()
        if (databaseId.isBlank()) return

        val db = runCatching {
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), databaseId)
        }.getOrNull() ?: return

        val payload = mapOf(
            "userId" to uid,
            "deviceId" to deviceId,
            "token" to token,
            "platform" to "android",
            "sharedSpaceId" to guardCtx.sharedSpaceId.take(128),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        db.collection(COL_FCM_TOKENS)
            .document(docId)
            .set(payload)
            .addOnSuccessListener {
                RemoteRingGuardPrefs.saveFcmToken(appCtx, token, synced = true)
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Failed to sync FCM token to Firestore: ${e.message}")
                RemoteRingGuardPrefs.saveFcmToken(appCtx, token, synced = false)
            }
    }

    fun clearOnSignOut(context: Context) {
        val appCtx = context.applicationContext
        val uid = runCatching {
            if (FirebaseApp.getApps(appCtx).isEmpty()) "" else FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        }.getOrDefault("")
        val deviceId = RemoteRingGuardPrefs.loadContext(appCtx).localDeviceId.trim()
        if (uid.isNotBlank() && deviceId.isNotBlank()) {
            val docId = buildTokenDocId(uid, deviceId)
            val databaseId = runCatching { appCtx.getString(R.string.firestore_database_id) }.getOrNull().orEmpty()
            if (databaseId.isNotBlank()) {
                runCatching {
                    FirebaseFirestore.getInstance(FirebaseApp.getInstance(), databaseId)
                        .collection(COL_FCM_TOKENS)
                        .document(docId)
                        .delete()
                }
            }
        }
        RemoteRingGuardPrefs.saveFcmToken(appCtx, "", synced = false)
    }
}
