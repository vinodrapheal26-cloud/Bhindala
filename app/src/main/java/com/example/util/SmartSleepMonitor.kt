package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.content.ContextCompat
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.sqrt

data class SmartSleepSnapshot(
    val state: String = SmartSleepMonitor.STATE_AWAKE,
    val sleepStartedMillis: Long = 0L,
    val lastActivityMillis: Long = System.currentTimeMillis(),
    val autoDetected: Boolean = false,
    val autoSleepEnabled: Boolean = true,
    val autoWakeUpEnabled: Boolean = true,
    val inactivityTimeoutMinutes: Int = 15,
    val bedtimeStartHour: Int = 22,
    val bedtimeEndHour: Int = 7,
    val shareLiveSleepStatus: Boolean = false // Strictly private by default!
)

/**
 * Privacy-safe, 100% on-device Smart Sleep & Wake-Up Monitor.
 *
 * Uses ONLY:
 *  - Dynamic screen lock/unlock broadcasts (ACTION_SCREEN_OFF / ACTION_SCREEN_ON / ACTION_USER_PRESENT)
 *  - Optional low-power accelerometer stillness check (zero runtime permissions)
 *
 * NEVER accesses messages, notifications, camera, microphone, location, AccessibilityService,
 * or App Usage Stats.
 */
class SmartSleepMonitor(
    private val appContext: Context,
    private val onStateSnapshotChanged: (SmartSleepSnapshot) -> Unit,
    private val onAutoSleepDetected: (approxSleepStartMillis: Long) -> Unit,
    private val onAutoWakeUpDetected: (sleepStartMillis: Long, wakeMillis: Long) -> Unit
) : SensorEventListener {

    companion object {
        const val STATE_AWAKE = "AWAKE"
        const val STATE_SLEEPY = "SLEEPY"
        const val STATE_ASLEEP = "ASLEEP"

        private const val PREFS_NAME = "bhindla_smart_sleep_prefs"
        private const val KEY_STATE = "sleep_state"
        private const val KEY_SLEEP_START = "sleep_started_millis"
        private const val KEY_LAST_ACTIVITY = "last_activity_millis"
        private const val KEY_AUTO_DETECTED = "auto_detected"
        private const val KEY_AUTO_SLEEP = "auto_sleep_enabled"
        private const val KEY_AUTO_WAKE = "auto_wake_enabled"
        private const val KEY_TIMEOUT_MIN = "inactivity_timeout_min"
        private const val KEY_BED_START_HOUR = "bedtime_start_hour"
        private const val KEY_BED_END_HOUR = "bedtime_end_hour"
        private const val KEY_SHARE_LIVE = "share_live_sleep_status"

        private const val MIN_SLEEP_FOR_AUTO_WAKE_MS = 10L * 60_000L
        private const val MIN_OVERNIGHT_DOZE_AUTO_LOG_MS = 45L * 60_000L
        private const val MOTION_THRESHOLD_MS2 = 0.75f
        private const val MOTION_UPDATE_THROTTLE_MS = 5_000L
    }

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var receiverRegistered = false
    private var sensorRegistered = false
    private var lastMagnitude = SensorManager.GRAVITY_EARTH
    private var lastMotionWriteMs = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val now = System.currentTimeMillis()
            val snap = readSnapshot()
            when (action) {
                Intent.ACTION_SCREEN_OFF -> {
                    // Mark moment screen went dark as last active point if not already asleep
                    if (snap.state != STATE_ASLEEP) {
                        prefs.edit().putLong(KEY_LAST_ACTIVITY, now).apply()
                        emitSnapshot()
                        refreshSensorWatch()
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (snap.state != STATE_ASLEEP) {
                        prefs.edit().putLong(KEY_LAST_ACTIVITY, now).apply()
                        emitSnapshot()
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    handleUserUnlockedPhone(now)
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

    fun stop() {
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(screenReceiver) }
            receiverRegistered = false
        }
        unregisterSensor()
    }

    fun readSnapshot(): SmartSleepSnapshot {
        val now = System.currentTimeMillis()
        val lastAct = prefs.getLong(KEY_LAST_ACTIVITY, 0L).let { if (it <= 0L) now else it }
        return SmartSleepSnapshot(
            state = prefs.getString(KEY_STATE, STATE_AWAKE) ?: STATE_AWAKE,
            sleepStartedMillis = prefs.getLong(KEY_SLEEP_START, 0L),
            lastActivityMillis = lastAct,
            autoDetected = prefs.getBoolean(KEY_AUTO_DETECTED, false),
            autoSleepEnabled = prefs.getBoolean(KEY_AUTO_SLEEP, true),
            autoWakeUpEnabled = prefs.getBoolean(KEY_AUTO_WAKE, true),
            inactivityTimeoutMinutes = prefs.getInt(KEY_TIMEOUT_MIN, 15).coerceIn(10, 30),
            bedtimeStartHour = prefs.getInt(KEY_BED_START_HOUR, 22),
            bedtimeEndHour = prefs.getInt(KEY_BED_END_HOUR, 7),
            shareLiveSleepStatus = prefs.getBoolean(KEY_SHARE_LIVE, false)
        )
    }

    fun setStateManual(newState: String, sleepStartMillis: Long = 0L, autoDetected: Boolean = false) {
        val now = System.currentTimeMillis()
        val editor = prefs.edit()
            .putString(KEY_STATE, newState)
            .putBoolean(KEY_AUTO_DETECTED, autoDetected)
            .putLong(KEY_LAST_ACTIVITY, now)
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

    fun setAutoSleepEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SLEEP, enabled).apply()
        emitSnapshot()
        refreshSensorWatch()
    }

    fun setAutoWakeUpEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_WAKE, enabled).apply()
        emitSnapshot()
    }

    fun setInactivityTimeoutMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_TIMEOUT_MIN, minutes.coerceIn(10, 30)).apply()
        emitSnapshot()
    }

    fun setBedtimeWindow(startHour: Int, endHour: Int) {
        prefs.edit()
            .putInt(KEY_BED_START_HOUR, startHour)
            .putInt(KEY_BED_END_HOUR, endHour)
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
        if (snap.state != STATE_ASLEEP) {
            prefs.edit().putLong(KEY_LAST_ACTIVITY, System.currentTimeMillis()).apply()
        }
    }

    fun isInNightWindow(timeMillis: Long = System.currentTimeMillis()): Boolean {
        val snap = readSnapshot()
        if (snap.bedtimeStartHour < 0) return true // "Always" mode selected by user
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val start = snap.bedtimeStartHour
        val end = snap.bedtimeEndHour
        return if (start <= end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    fun evaluateAutoTransitions() {
        val snap = readSnapshot()
        refreshSensorWatch()
        if (!snap.autoSleepEnabled || snap.state == STATE_ASLEEP) return

        val watching = snap.state == STATE_SLEEPY || isInNightWindow()
        if (!watching) return

        val now = System.currentTimeMillis()
        val idleMillis = now - snap.lastActivityMillis
        val thresholdMillis = snap.inactivityTimeoutMinutes * 60_000L
        if (idleMillis >= thresholdMillis) {
            val approxSleepStart = snap.lastActivityMillis
            prefs.edit()
                .putString(KEY_STATE, STATE_ASLEEP)
                .putLong(KEY_SLEEP_START, approxSleepStart)
                .putBoolean(KEY_AUTO_DETECTED, true)
                .apply()
            unregisterSensor()
            emitSnapshot()
            onAutoSleepDetected(approxSleepStart)
        }
    }

    private fun handleUserUnlockedPhone(now: Long) {
        val snap = readSnapshot()
        if (snap.state == STATE_ASLEEP) {
            val start = if (snap.sleepStartedMillis > 0L) snap.sleepStartedMillis else snap.lastActivityMillis
            val sleptMillis = now - start
            if (snap.autoWakeUpEnabled && sleptMillis >= MIN_SLEEP_FOR_AUTO_WAKE_MS) {
                prefs.edit()
                    .putString(KEY_STATE, STATE_AWAKE)
                    .putLong(KEY_SLEEP_START, 0L)
                    .putBoolean(KEY_AUTO_DETECTED, true)
                    .putLong(KEY_LAST_ACTIVITY, now)
                    .apply()
                emitSnapshot()
                refreshSensorWatch()
                onAutoWakeUpDetected(start, now)
            }
            return
        }

        // Handle overnight Android Doze case: phone was idle in Sleepy / Night Window for 45+ min
        // and user just unlocked in the morning — infer sleep start at lastActivityMillis & wake now!
        val idleMillis = now - snap.lastActivityMillis
        val wasWatching = snap.state == STATE_SLEEPY || isInNightWindow(snap.lastActivityMillis)
        val threshold = maxOf(snap.inactivityTimeoutMinutes * 60_000L, MIN_OVERNIGHT_DOZE_AUTO_LOG_MS)
        if (snap.autoSleepEnabled && snap.autoWakeUpEnabled && wasWatching && idleMillis >= threshold) {
            val inferredStart = snap.lastActivityMillis
            prefs.edit()
                .putString(KEY_STATE, STATE_AWAKE)
                .putLong(KEY_SLEEP_START, 0L)
                .putBoolean(KEY_AUTO_DETECTED, true)
                .putLong(KEY_LAST_ACTIVITY, now)
                .apply()
            emitSnapshot()
            refreshSensorWatch()
            onAutoWakeUpDetected(inferredStart, now)
            return
        }

        prefs.edit().putLong(KEY_LAST_ACTIVITY, now).apply()
        emitSnapshot()
    }

    private fun refreshSensorWatch() {
        val snap = readSnapshot()
        val shouldWatch = snap.autoSleepEnabled &&
            snap.state != STATE_ASLEEP &&
            (snap.state == STATE_SLEEPY || isInNightWindow())
        if (shouldWatch && !sensorRegistered && accelerometer != null) {
            runCatching {
                sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL)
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
            val now = System.currentTimeMillis()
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
