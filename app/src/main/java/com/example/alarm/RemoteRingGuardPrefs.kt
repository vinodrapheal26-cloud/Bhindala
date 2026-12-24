package com.example.alarm

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RemoteRingGuardContext(
    val userId: String = "",
    val localDeviceId: String = "",
    val displayName: String = "Bhindla User",
    val sharedSpaceId: String = "",
    val inviteCode: String = ""
)

object RemoteRingEligibility {
    const val INITIAL_SNAPSHOT_MAX_AGE_SEC = 120L
    const val LIVE_EVENT_MAX_AGE_SEC = 180L
    const val FUTURE_SKEW_TOLERANCE_SEC = -15L

    /**
     * Pure eligibility check for incoming remote ring events.
     * Shared by both the foreground ViewModel (fallback) and RemoteRingListenerService
     * so stale historical rings, own-device echoes, and duplicates never ring falsely.
     */
    fun shouldTrigger(
        status: String,
        senderDeviceId: String,
        localDeviceId: String,
        targetUserId: String,
        currentUserId: String,
        createdAtSec: Long?,
        nowSec: Long,
        alreadyHandled: Boolean,
        maxAgeSec: Long = LIVE_EVENT_MAX_AGE_SEC
    ): Boolean {
        if (alreadyHandled) return false
        if (status != "RINGING") return false
        if (localDeviceId.isNotBlank() && senderDeviceId == localDeviceId) return false
        if (targetUserId.isNotBlank() && currentUserId.isNotBlank() && targetUserId != currentUserId) {
            return false
        }
        val ageSec = createdAtSec?.let { nowSec - it } ?: 0L
        return ageSec in FUTURE_SKEW_TOLERANCE_SEC..maxAgeSec
    }
}

object RemoteRingDeduper {
    private const val PREFS_NAME = "bhindla_ring_guard_prefs"
    private const val KEY_HANDLED_IDS = "handled_ring_ids_v1"
    private const val RETENTION_MS = 24L * 60L * 60L * 1000L
    private const val MAX_ENTRIES = 200

    private val lock = Any()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Atomically checks if [ringId] was already handled within the last 24h; if not,
     * persists it and returns `true` so the caller should trigger the ring once.
     */
    fun markAndCheckIfNew(
        context: Context,
        ringId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (ringId.isBlank()) return false
        synchronized(lock) {
            val sp = prefs(context)
            val entries = parseEntries(sp.getString(KEY_HANDLED_IDS, "").orEmpty(), nowMs)
            if (entries.containsKey(ringId)) {
                return false
            }
            entries[ringId] = nowMs
            sp.edit().putString(KEY_HANDLED_IDS, serializeEntries(entries)).apply()
            return true
        }
    }

    fun isHandled(
        context: Context,
        ringId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (ringId.isBlank()) return false
        synchronized(lock) {
            val entries = parseEntries(prefs(context).getString(KEY_HANDLED_IDS, "").orEmpty(), nowMs)
            return entries.containsKey(ringId)
        }
    }

    fun markHandled(
        context: Context,
        ringId: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (ringId.isBlank()) return
        synchronized(lock) {
            val sp = prefs(context)
            val entries = parseEntries(sp.getString(KEY_HANDLED_IDS, "").orEmpty(), nowMs)
            entries[ringId] = nowMs
            sp.edit().putString(KEY_HANDLED_IDS, serializeEntries(entries)).apply()
        }
    }

    fun clear(context: Context) {
        synchronized(lock) {
            prefs(context).edit().remove(KEY_HANDLED_IDS).apply()
        }
    }

    internal fun parseEntries(raw: String, nowMs: Long): LinkedHashMap<String, Long> {
        val cutoff = nowMs - RETENTION_MS
        val map = LinkedHashMap<String, Long>()
        if (raw.isBlank()) return map
        raw.split(';').forEach { token ->
            val sep = token.lastIndexOf('|')
            if (sep <= 0 || sep >= token.lastIndex) return@forEach
            val id = token.substring(0, sep)
            val ts = token.substring(sep + 1).toLongOrNull() ?: return@forEach
            if (ts >= cutoff) {
                map[id] = ts
            }
        }
        return map
    }

    internal fun serializeEntries(entries: Map<String, Long>): String {
        val trimmed = if (entries.size > MAX_ENTRIES) {
            entries.entries.sortedByDescending { it.value }.take(MAX_ENTRIES)
        } else {
            entries.entries
        }
        return trimmed.joinToString(";") { "${it.key.replace(";", "").replace("|", "")}|${it.value}" }
    }
}

object RemoteRingGuardPrefs {
    private const val PREFS_NAME = "bhindla_ring_guard_prefs"
    private const val KEY_ENABLED = "guard_enabled"
    private const val KEY_MIGRATED_ALWAYS_ON_V2 = "migrated_to_always_on_ring_v2"
    private const val KEY_FCM_TOKEN = "fcm_token_v1"
    private const val KEY_FCM_SYNCED = "fcm_token_synced_v1"
    private const val KEY_USER_ID = "guard_user_id"
    private const val KEY_DEVICE_ID = "guard_device_id"
    private const val KEY_DISPLAY_NAME = "guard_display_name"
    private const val KEY_SPACE_ID = "guard_space_id"
    private const val KEY_INVITE_CODE = "guard_invite_code"

    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    private val _activeIncomingRingId = MutableStateFlow<String?>(null)
    val activeIncomingRingId: StateFlow<String?> = _activeIncomingRingId.asStateFlow()

    private val _fcmTokenReady = MutableStateFlow(false)
    val fcmTokenReady: StateFlow<Boolean> = _fcmTokenReady.asStateFlow()

    private val _fcmTokenSynced = MutableStateFlow(false)
    val fcmTokenSynced: StateFlow<Boolean> = _fcmTokenSynced.asStateFlow()

    internal fun setServiceRunning(running: Boolean) {
        _serviceRunning.value = running
    }

    internal fun setActiveIncomingRingId(ringId: String?) {
        _activeIncomingRingId.value = ringId
    }

    internal fun setFcmTokenState(ready: Boolean, synced: Boolean) {
        _fcmTokenReady.value = ready
        _fcmTokenSynced.value = synced
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Enabled by default so Remote Ring wakes the connected phone even when Bhindla is closed,
     * locked, or rebooted without requiring a separate Cloud Function deployment.
     * Users can hide the minimal 'Ring Standby' channel in 1 tap without stopping loud rings,
     * or turn this off once `functions/index.js` is deployed for FCM push delivery.
     */
    fun isEnabled(context: Context): Boolean {
        val sp = prefs(context)
        if (!sp.getBoolean(KEY_MIGRATED_ALWAYS_ON_V2, false)) {
            sp.edit()
                .putBoolean(KEY_MIGRATED_ALWAYS_ON_V2, true)
                .putBoolean(KEY_ENABLED, true)
                .apply()
            return true
        }
        return sp.getBoolean(KEY_ENABLED, true)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_MIGRATED_ALWAYS_ON_V2, true)
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun saveFcmToken(context: Context, token: String, synced: Boolean) {
        prefs(context).edit()
            .putString(KEY_FCM_TOKEN, token.trim())
            .putBoolean(KEY_FCM_SYNCED, synced)
            .apply()
        setFcmTokenState(token.isNotBlank(), synced && token.isNotBlank())
    }

    fun getFcmToken(context: Context): String =
        prefs(context).getString(KEY_FCM_TOKEN, "").orEmpty()

    fun isFcmTokenSynced(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FCM_SYNCED, false)

    fun saveContext(
        context: Context,
        userId: String,
        localDeviceId: String,
        displayName: String,
        sharedSpaceId: String,
        inviteCode: String
    ) {
        prefs(context).edit()
            .putString(KEY_USER_ID, userId.trim())
            .putString(KEY_DEVICE_ID, localDeviceId.trim())
            .putString(KEY_DISPLAY_NAME, displayName.trim().ifBlank { "Bhindla User" })
            .putString(KEY_SPACE_ID, sharedSpaceId.trim())
            .putString(KEY_INVITE_CODE, inviteCode.trim())
            .apply()
    }

    fun loadContext(context: Context): RemoteRingGuardContext {
        val sp = prefs(context)
        val deviceFallback = context.applicationContext
            .getSharedPreferences("bhindla_device_prefs", Context.MODE_PRIVATE)
            .getString("device_id", "")
            .orEmpty()
        return RemoteRingGuardContext(
            userId = sp.getString(KEY_USER_ID, "").orEmpty(),
            localDeviceId = sp.getString(KEY_DEVICE_ID, "").orEmpty().ifBlank { deviceFallback },
            displayName = sp.getString(KEY_DISPLAY_NAME, "Bhindla User").orEmpty().ifBlank { "Bhindla User" },
            sharedSpaceId = sp.getString(KEY_SPACE_ID, "").orEmpty(),
            inviteCode = sp.getString(KEY_INVITE_CODE, "").orEmpty()
        )
    }

    fun clearSession(context: Context) {
        prefs(context).edit()
            .remove(KEY_USER_ID)
            .remove(KEY_SPACE_ID)
            .remove(KEY_INVITE_CODE)
            .apply()
        _activeIncomingRingId.value = null
    }
}
