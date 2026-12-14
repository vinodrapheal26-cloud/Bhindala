package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.sqrt

data class SmartSleepSnapshot(
    val state: String = SmartSleepMonitor.STATE_AWAKE,
    val sleepStartedMillis: Long = 0L,
    val lastActivityMillis: Long = System.currentTimeMillis(),
    val pendingWakeCheckStartMillis: Long = 0L,
    val autoDetected: Boolean = false,
    val autoSleepEnabled: Boolean = true,
    val autoWakeUpEnabled: Boolean = true,
    val inactivityTimeoutMinutes: Int = 15,
    val wakeConfirmMinutes: Int = 2,
    val bedtimeStartHour: Int = 22,
    val bedtimeStartMinute: Int = 0,
    val bedtimeEndHour: Int = 7,
    val bedtimeEndMinute: Int = 0,
    val shareLiveSleepStatus: Boolean = false // Strictly private by default!
)

/**
 * Pure helper to check whether [currentMinuteOfDay] (0..1439) falls inside the configured
 * night auto-sleep window, supporting overnight wrap-around (e.g. 22:30 -> 07:15) and Always (-1).
 */
internal fun isMinuteInNightWindow(
    currentMinuteOfDay: Int,
    startHour: Int,
    startMinute: Int,
    endHour: Int,
    endMinute: Int
): Boolean {
    if (startHour < 0) return true // "Always" mode selected by user
    val startTotal = startHour.coerceIn(0, 23) * 60 + startMinute.coerceIn(0, 59)
    val endTotal = endHour.coerceIn(0, 23) * 60 + endMinute.coerceIn(0, 59)
    if (startTotal == endTotal) return true
    return if (startTotal < endTotal) {
        currentMinuteOfDay in startTotal until endTotal
    } else {
        currentMinuteOfDay >= startTotal || currentMinuteOfDay < endTotal
    }
}

/**
 * Pure helper evaluating 2-minute continuous screen-on Wake-Up confirmation logic.
 * - If screen goes OFF before [wakeConfirmMillis] elapses (e.g., midnight time check), pending wake check resets.
 * - Once screen stays ON continuously for >= [wakeConfirmMillis], Wake-Up is confirmed at [pendingWakeStartMillis].
 */
internal sealed interface WakeCheckDecision {
    data object NoChange : WakeCheckDecision
    data class StartPending(val startedAtMillis: Long) : WakeCheckDecision
    data object CancelPending : WakeCheckDecision
    data class ConfirmWakeUp(val wakeAtMillis: Long) : WakeCheckDecision
}

internal fun evaluateWakeCheckDecision(
    nowMillis: Long,
    sleepStartedMillis: Long,
    pendingWakeStartMillis: Long,
    isScreenInteractive: Boolean,
    autoWakeUpEnabled: Boolean,
    minSleepForAutoWakeMillis: Long,
    wakeConfirmMillis: Long
): WakeCheckDecision {
    if (!autoWakeUpEnabled) {
        return if (pendingWakeStartMillis > 0L) WakeCheckDecision.CancelPending else WakeCheckDecision.NoChange
    }
    if (!isScreenInteractive) {
        return if (pendingWakeStartMillis > 0L) WakeCheckDecision.CancelPending else WakeCheckDecision.NoChange
    }
    val sleptMillis = if (sleepStartedMillis > 0L) (nowMillis - sleepStartedMillis).coerceAtLeast(0L) else 0L
    if (sleptMillis < minSleepForAutoWakeMillis) {
        return WakeCheckDecision.NoChange
    }
    if (pendingWakeStartMillis <= 0L) {
        return WakeCheckDecision.StartPending(nowMillis)
    }
    val activeScreenOnMillis = (nowMillis - pendingWakeStartMillis).coerceAtLeast(0L)
    return if (activeScreenOnMillis >= wakeConfirmMillis) {
        WakeCheckDecision.ConfirmWakeUp(pendingWakeStartMillis)
    } else {
        WakeCheckDecision.NoChange
    }
}

/**
 * Privacy-safe, 100% on-device Smart Sleep & Wake-Up Monitor.
 *
 * Uses ONLY:
 *  - Dynamic screen lock/unlock broadcasts (ACTION_SCREEN_OFF / ACTION_SCREEN_ON / ACTION_USER_PRESENT)
 *  - Optional low-power accelerometer stillness check (zero runtime permissions)
 *  - 2-minute continuous screen-on confirmation before activating Wake-Up Mode (ignores quick midnight time checks)
 *
 * NEVER accesses messages, notifications, camera, microphone, location, AccessibilityService,
 * or App Usage Stats.
 */
class SmartSleepMonitor(
    private val appContext: Context,
    private val onStateSnapshotChanged: (SmartSleepSnapshot) -> Unit,
    private val onAutoSleepDetected: (approxSleepStartMillis: Long) -> Unit,
    private val onAutoWakeUpDetected: (sleepStartMillis: Long, wakeMillis: Long) -> Unit,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val screenInteractiveProvider: (() -> Boolean)? = null
) : SensorEventListener {

    companion object {
        const val STATE_AWAKE = "AWAKE"
        const val STATE_SLEEPY = "SLEEPY"
        const val STATE_ASLEEP = "ASLEEP"

        private const val PREFS_NAME = "bhindla_smart_sleep_prefs"
        private const val KEY_STATE = "sleep_state"
        private const val KEY_SLEEP_START = "sleep_started_millis"
        private const val KEY_LAST_ACTIVITY = "last_activity_millis"
        private const val KEY_PENDING_WAKE_START = "pending_wake_check_start_millis"
        private const val KEY_AUTO_DETECTED = "auto_detected"
        private const val KEY_AUTO_SLEEP = "auto_sleep_enabled"
        private const val KEY_AUTO_WAKE = "auto_wake_enabled"
        private const val KEY_TIMEOUT_MIN = "inactivity_timeout_min"
        private const val KEY_WAKE_CONFIRM_MIN = "wake_confirm_min"
        private const val KEY_BED_START_HOUR = "bedtime_start_hour"
        private const val KEY_BED_START_MINUTE = "bedtime_start_minute"
        private const val KEY_BED_END_HOUR = "bedtime_end_hour"
        private const val KEY_BED_END_MINUTE = "bedtime_end_minute"
        private const val KEY_SHARE_LIVE = "share_live_sleep_status"

        const val MIN_SLEEP_FOR_AUTO_WAKE_MS = 10L * 60_000L
        const val MIN_OVERNIGHT_DOZE_AUTO_LOG_MS = 45L * 60_000L
        private const val MOTION_THRESHOLD_MS2 = 0.75f
        private const val MOTION_UPDATE_THROTTLE_MS = 5_000L
    }

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var receiverRegistered = false
    private var sensorRegistered = false
    private var lastMagnitude = SensorManager.GRAVITY_EARTH
    private var lastMotionWriteMs = 0L

    private fun isScreenInteractive(): Boolean {
        return screenInteractiveProvider?.invoke() ?: (powerManager?.isInteractive ?: true)
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val now = nowProvider()
            val snap = readSnapshot()
            when (action) {
                Intent.ACTION_SCREEN_OFF -> {
                    if (snap.state == STATE_ASLEEP) {
                        // Quick midnight time-check ended before 2 min -> cancel pending wake check & keep sleeping!
                        if (snap.pendingWakeCheckStartMillis > 0L) {
                            prefs.edit().putLong(KEY_PENDING_WAKE_START, 0L).apply()
                            emitSnapshot()
                        }
                    } else {
                        // Mark moment screen went dark as last active point if not already asleep
                        prefs.edit()
                            .putLong(KEY_LAST_ACTIVITY, now)
                            .putLong(KEY_PENDING_WAKE_START, 0L)
                            .apply()
                        emitSnapshot()
                        refreshSensorWatch()
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    handlePhoneBecameActive(now = now, fromUnlock = false)
                }
                Intent.ACTION_USER_PRESENT -> {
                    handlePhoneBecameActive(now = now, fromUnlock = true)
                }
            }
        }
    }

    fun start() {
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            runCatching {
                ContextCompat.registerReceiver(
                    appContext,
                    screenReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                receiverRegistered = true
            }
        }
        emitSnapshot()
        refreshSensorWatch()
    }

    fun setAppForeground(inForeground: Boolean) {
        if (inForeground) {
            evaluateAutoTransitions()
        } else {
            refreshSensorWatch()
        }
    }

    fun stop() {
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(screenReceiver) }
            receiverRegistered = false
        }
        unregisterSensor()
    }

    fun readSnapshot(): SmartSleepSnapshot {
        val now = nowProvider()
        val lastAct = prefs.getLong(KEY_LAST_ACTIVITY, 0L).let { if (it <= 0L) now else it }
        return SmartSleepSnapshot(
            state = prefs.getString(KEY_STATE, STATE_AWAKE) ?: STATE_AWAKE,
            sleepStartedMillis = prefs.getLong(KEY_SLEEP_START, 0L),
            lastActivityMillis = lastAct,
            pendingWakeCheckStartMillis = prefs.getLong(KEY_PENDING_WAKE_START, 0L),
            autoDetected = prefs.getBoolean(KEY_AUTO_DETECTED, false),
            autoSleepEnabled = prefs.getBoolean(KEY_AUTO_SLEEP, true),
            autoWakeUpEnabled = prefs.getBoolean(KEY_AUTO_WAKE, true),
            inactivityTimeoutMinutes = prefs.getInt(KEY_TIMEOUT_MIN, 15).coerceIn(10, 30),
            wakeConfirmMinutes = prefs.getInt(KEY_WAKE_CONFIRM_MIN, 2).coerceIn(1, 10),
            bedtimeStartHour = prefs.getInt(KEY_BED_START_HOUR, 22),
            bedtimeStartMinute = prefs.getInt(KEY_BED_START_MINUTE, 0).coerceIn(0, 59),
            bedtimeEndHour = prefs.getInt(KEY_BED_END_HOUR, 7),
            bedtimeEndMinute = prefs.getInt(KEY_BED_END_MINUTE, 0).coerceIn(0, 59),
            shareLiveSleepStatus = prefs.getBoolean(KEY_SHARE_LIVE, false)
        )
    }

    fun setStateManual(newState: String, sleepStartMillis: Long = 0L, autoDetected: Boolean = false) {
        val now = nowProvider()
        val editor = prefs.edit()
            .putString(KEY_STATE, newState)
            .putBoolean(KEY_AUTO_DETECTED, autoDetected)
            .putLong(KEY_LAST_ACTIVITY, now)
            .putLong(KEY_PENDING_WAKE_START, 0L)
        if (newState == STATE_ASLEEP) {
            val start = if (sleepStartMillis > 0L) sleepStartMillis else now
            editor.putLong(KEY_SLEEP_START, start)
        } else {
            editor.putLong(KEY_SLEEP_START, 0L)
        }
        editor.apply()
        emitSnapshot()
        refreshSensorWatch()
    }

    fun updateActiveSleepStartMillis(newSleepStartMillis: Long) {
        val snap = readSnapshot()
        if (snap.state != STATE_ASLEEP || newSleepStartMillis <= 0L) return
        prefs.edit()
            .putLong(KEY_SLEEP_START, newSleepStartMillis)
            .apply()
        emitSnapshot()
    }

    fun setAutoSleepEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SLEEP, enabled).apply()
        emitSnapshot()
        refreshSensorWatch()
    }

    fun setAutoWakeUpEnabled(enabled: Boolean) {
        val editor = prefs.edit().putBoolean(KEY_AUTO_WAKE, enabled)
        if (!enabled) {
            editor.putLong(KEY_PENDING_WAKE_START, 0L)
        }
        editor.apply()
        emitSnapshot()
    }

    fun setInactivityTimeoutMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_TIMEOUT_MIN, minutes.coerceIn(10, 30)).apply()
        emitSnapshot()
    }

    fun setWakeConfirmMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_WAKE_CONFIRM_MIN, minutes.coerceIn(1, 10)).apply()
        emitSnapshot()
    }

    fun setBedtimeWindow(startHour: Int, startMinute: Int = 0, endHour: Int, endMinute: Int = 0) {
        prefs.edit()
            .putInt(KEY_BED_START_HOUR, startHour)
            .putInt(KEY_BED_START_MINUTE, if (startHour < 0) 0 else startMinute.coerceIn(0, 59))
            .putInt(KEY_BED_END_HOUR, endHour.coerceIn(0, 23))
            .putInt(KEY_BED_END_MINUTE, endMinute.coerceIn(0, 59))
            .apply()
        emitSnapshot()
        refreshSensorWatch()
    }

    fun setShareLiveSleepStatus(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHARE_LIVE, enabled).apply()
        emitSnapshot()
    }

    fun recordUserActivity() {
        val snap = readSnapshot()
        val now = nowProvider()
        if (snap.state != STATE_ASLEEP) {
            prefs.edit().putLong(KEY_LAST_ACTIVITY, now).apply()
        } else if (snap.autoWakeUpEnabled && isScreenInteractive()) {
            // User is actively interacting inside the app during Sleep Mode -> ensure 2-min wake check is ticking
            applyWakeDecision(snap, now, isScreenInteractive = true)
        }
    }

    fun isInNightWindow(timeMillis: Long = nowProvider()): Boolean {
        val snap = readSnapshot()
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val currentMinuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return isMinuteInNightWindow(
            currentMinuteOfDay = currentMinuteOfDay,
            startHour = snap.bedtimeStartHour,
            startMinute = snap.bedtimeStartMinute,
            endHour = snap.bedtimeEndHour,
            endMinute = snap.bedtimeEndMinute
        )
    }

    fun evaluateAutoTransitions() {
        val snap = readSnapshot()
        val now = nowProvider()
        val screenOn = isScreenInteractive()

        // 1. If already in Sleep Mode -> evaluate 2-minute continuous screen-on Wake-Up confirmation
        if (snap.state == STATE_ASLEEP) {
            applyWakeDecision(snap, now, isScreenInteractive = screenOn)
            return
        }

        // 2. Otherwise -> evaluate Night Window / Sleepy stillness Auto-Sleep activation
        refreshSensorWatch()
        if (!snap.autoSleepEnabled) return

        val watching = snap.state == STATE_SLEEPY || isInNightWindow(now)
        if (!watching) return

        // Avoid false sleep detection if user is actively watching a video with screen ON (unless they tapped Sleepy)
        if (screenOn && snap.state != STATE_SLEEPY) return

        val idleMillis = (now - snap.lastActivityMillis).coerceAtLeast(0L)
        val thresholdMillis = snap.inactivityTimeoutMinutes * 60_000L
        if (idleMillis >= thresholdMillis) {
            val approxSleepStart = snap.lastActivityMillis
            prefs.edit()
                .putString(KEY_STATE, STATE_ASLEEP)
                .putLong(KEY_SLEEP_START, approxSleepStart)
                .putLong(KEY_PENDING_WAKE_START, 0L)
                .putBoolean(KEY_AUTO_DETECTED, true)
                .apply()
            unregisterSensor()
            emitSnapshot()
            onAutoSleepDetected(approxSleepStart)
        }
    }

    private fun handlePhoneBecameActive(now: Long, fromUnlock: Boolean) {
        val snap = readSnapshot()
        if (snap.state == STATE_ASLEEP) {
            // Do NOT wake immediately on unlock! Start / check the 2-minute continuous screen-on timer.
            applyWakeDecision(snap, now, isScreenInteractive = true)
            return
        }

        // Overnight Android Doze case: phone was idle in Sleepy / Night Window for 45+ min while suspended,
        // and user just woke/unlocked the phone. Promote to STATE_ASLEEP retroactively and start the 2-min
        // wake confirmation timer so a quick midnight time check won't falsely end sleep!
        val idleMillis = (now - snap.lastActivityMillis).coerceAtLeast(0L)
        val wasWatching = snap.state == STATE_SLEEPY || isInNightWindow(snap.lastActivityMillis)
        val threshold = maxOf(snap.inactivityTimeoutMinutes * 60_000L, MIN_OVERNIGHT_DOZE_AUTO_LOG_MS)
        if (snap.autoSleepEnabled && wasWatching && idleMillis >= threshold) {
            val inferredStart = snap.lastActivityMillis
            val pendingStart = if (snap.autoWakeUpEnabled) now else 0L
            prefs.edit()
                .putString(KEY_STATE, STATE_ASLEEP)
                .putLong(KEY_SLEEP_START, inferredStart)
                .putLong(KEY_PENDING_WAKE_START, pendingStart)
                .putBoolean(KEY_AUTO_DETECTED, true)
                .apply()
            unregisterSensor()
            emitSnapshot()
            onAutoSleepDetected(inferredStart)
            return
        }

        // Normal awake usage (screen turned on or unlocked) -> unregister accelerometer immediately to save battery
        if (fromUnlock || snap.state != STATE_ASLEEP) {
            prefs.edit()
                .putLong(KEY_LAST_ACTIVITY, now)
                .putLong(KEY_PENDING_WAKE_START, 0L)
                .apply()
            emitSnapshot()
            refreshSensorWatch()
        }
    }

    private fun applyWakeDecision(
        snap: SmartSleepSnapshot,
        now: Long,
        isScreenInteractive: Boolean
    ) {
        val start = if (snap.sleepStartedMillis > 0L) snap.sleepStartedMillis else snap.lastActivityMillis
        val decision = evaluateWakeCheckDecision(
            nowMillis = now,
            sleepStartedMillis = start,
            pendingWakeStartMillis = snap.pendingWakeCheckStartMillis,
            isScreenInteractive = isScreenInteractive,
            autoWakeUpEnabled = snap.autoWakeUpEnabled,
            minSleepForAutoWakeMillis = MIN_SLEEP_FOR_AUTO_WAKE_MS,
            wakeConfirmMillis = snap.wakeConfirmMinutes * 60_000L
        )
        when (decision) {
            WakeCheckDecision.NoChange -> Unit
            is WakeCheckDecision.StartPending -> {
                prefs.edit().putLong(KEY_PENDING_WAKE_START, decision.startedAtMillis).apply()
                emitSnapshot()
            }
            WakeCheckDecision.CancelPending -> {
                prefs.edit().putLong(KEY_PENDING_WAKE_START, 0L).apply()
                emitSnapshot()
            }
            is WakeCheckDecision.ConfirmWakeUp -> {
                prefs.edit()
                    .putString(KEY_STATE, STATE_AWAKE)
                    .putLong(KEY_SLEEP_START, 0L)
                    .putLong(KEY_PENDING_WAKE_START, 0L)
                    .putBoolean(KEY_AUTO_DETECTED, true)
                    .putLong(KEY_LAST_ACTIVITY, now)
                    .apply()
                emitSnapshot()
                refreshSensorWatch()
                onAutoWakeUpDetected(start, decision.wakeAtMillis)
            }
        }
    }

    private fun refreshSensorWatch() {
        val snap = readSnapshot()
        val screenOn = isScreenInteractive()
        // Battery optimization: NEVER keep accelerometer active while screen is ON in normal AWAKE mode.
        // Only listen when user explicitly tapped Sleepy OR screen is OFF inside the configured night window.
        val shouldWatch = snap.autoSleepEnabled &&
            snap.state != STATE_ASLEEP &&
            (snap.state == STATE_SLEEPY || (!screenOn && isInNightWindow()))
        if (shouldWatch && !sensorRegistered && accelerometer != null) {
            runCatching {
                // Hardware FIFO batching (5s latency) dramatically cuts CPU wakeups while preserving stillness detection
                sensorManager?.registerListener(
                    this,
                    accelerometer,
                    SensorManager.SENSOR_DELAY_NORMAL,
                    5_000_000
                )
                sensorRegistered = true
            }
        } else if (!shouldWatch && sensorRegistered) {
            unregisterSensor()
        }
    }

    private fun unregisterSensor() {
        if (sensorRegistered) {
            runCatching { sensorManager?.unregisterListener(this) }
            sensorRegistered = false
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val vals = event?.values ?: return
        if (vals.size < 3) return
        val mag = sqrt(vals[0] * vals[0] + vals[1] * vals[1] + vals[2] * vals[2])
        val delta = abs(mag - lastMagnitude)
        lastMagnitude = mag
        if (delta > MOTION_THRESHOLD_MS2) {
            val now = nowProvider()
            if (now - lastMotionWriteMs >= MOTION_UPDATE_THROTTLE_MS) {
                lastMotionWriteMs = now
                prefs.edit().putLong(KEY_LAST_ACTIVITY, now).apply()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun emitSnapshot() {
        onStateSnapshotChanged(readSnapshot())
    }
}
