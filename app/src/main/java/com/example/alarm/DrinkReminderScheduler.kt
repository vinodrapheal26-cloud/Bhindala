package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.util.DateTimeUtils

/**
 * Schedules, cancels, snoozes, tests, and fires custom Water & Milk reminder notifications
 * with configurable vibration strength, sound, active windows, and interactive actions
 * ("✓ +250 ml Logged" and "Snooze 15m").
 */
object DrinkReminderScheduler {
    const val ACTION_DRINK_REMINDER = "com.example.bhindla.ACTION_DRINK_REMINDER"
    const val ACTION_DRINK_LOG_NOW = "com.example.bhindla.ACTION_DRINK_LOG_NOW"
    const val ACTION_DRINK_SNOOZE = "com.example.bhindla.ACTION_DRINK_SNOOZE"

    const val EXTRA_DRINK_TYPE = "extra_drink_type"
    const val EXTRA_DRINK_USER_ID = "extra_drink_user_id"
    const val EXTRA_DRINK_AMOUNT_ML = "extra_drink_amount_ml"
    const val EXTRA_DRINK_SNOOZE_MIN = "extra_drink_snooze_min"
    const val EXTRA_DRINK_IS_SNOOZE = "extra_drink_is_snooze"

    /** Optional live callback wired by BhindlaViewModel so quick-logs save immediately while app is open. */
    @Volatile
    var onDrinkLoggedFromNotification: ((PendingDrinkLog) -> Unit)? = null

    fun applyAndSchedule(
        context: Context,
        userId: String,
        rawConfig: DrinkReminderConfig
    ): DrinkReminderScheduleOutcome {
        val appCtx = context.applicationContext
        val config = rawConfig.sanitized()
        NotificationHelper.ensureChannels(appCtx)

        if (!config.enabled) {
            cancel(appCtx, config.type)
            DrinkReminderPrefs.save(appCtx, userId, config.copy(nextTriggerAtMillis = 0L))
            return DrinkReminderScheduleOutcome(
                scheduled = false,
                exact = false,
                triggerAtMillis = 0L,
                message = "${config.type.key.replaceFirstChar(Char::uppercase)} reminder turned off"
            )
        }

        val triggerAt = DrinkReminderEngine.computeNextTriggerMillis(config)
        val saved = DrinkReminderPrefs.save(appCtx, userId, config.copy(nextTriggerAtMillis = triggerAt))
        return scheduleAtMillis(appCtx, userId, saved, triggerAt, isSnooze = false)
    }

    fun scheduleAtMillis(
        context: Context,
        userId: String,
        config: DrinkReminderConfig,
        triggerAtMillis: Long,
        isSnooze: Boolean
    ): DrinkReminderScheduleOutcome {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(AlarmManager::class.java)
            ?: return DrinkReminderScheduleOutcome(false, false, 0L, "AlarmManager unavailable")

        val safeTrigger = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 30_000L)
        val pi = buildPendingIntent(appCtx, config.type, userId, isSnooze)
        val status = NotificationHelper.getPermissionStatus(appCtx)

        return try {
            val exact = if (status.exactAlarmGranted) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                true
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                false
            }
            if (!isSnooze) {
                DrinkReminderPrefs.updateTimestamps(appCtx, userId, config.type, nextTriggerAtMillis = safeTrigger)
            }
            val nextLabel = DrinkReminderEngine.formatNextTriggerLabel(safeTrigger)
            val msg = when {
                !status.notificationsGranted ->
                    "Saved for $nextLabel — enable Notifications permission to receive alerts."
                exact ->
                    "Reminder active • Next: $nextLabel"
                else ->
                    "Scheduled for $nextLabel (enable Exact Alarms for pinpoint timing)."
            }
            DrinkReminderScheduleOutcome(scheduled = true, exact = exact, triggerAtMillis = safeTrigger, message = msg)
        } catch (_: SecurityException) {
            runCatching { alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi) }
            DrinkReminderScheduleOutcome(
                scheduled = true,
                exact = false,
                triggerAtMillis = safeTrigger,
                message = "Inexact reminder scheduled for ${DrinkReminderEngine.formatNextTriggerLabel(safeTrigger)}."
            )
        }
    }

    fun cancel(context: Context, type: DrinkReminderType) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(AlarmManager::class.java) ?: return
        listOf(false, true).forEach { isSnooze ->
            val pi = buildPendingIntent(appCtx, type, "", isSnooze)
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun scheduleSnooze(
        context: Context,
        userId: String,
        type: DrinkReminderType,
        snoozeMinutes: Int
    ) {
        val appCtx = context.applicationContext
        val config = DrinkReminderPrefs.load(appCtx, userId, type)
        val safeMinutes = snoozeMinutes.coerceIn(5, 60)
        val triggerAt = System.currentTimeMillis() + safeMinutes * 60_000L
        scheduleAtMillis(appCtx, userId, config, triggerAt, isSnooze = true)
    }

    fun rescheduleAllEnabled(context: Context) {
        val appCtx = context.applicationContext
        val userId = DrinkReminderPrefs.getActiveUserId(appCtx)
        DrinkReminderType.entries.forEach { type ->
            val config = DrinkReminderPrefs.load(appCtx, userId, type)
            if (config.enabled) {
                val next = DrinkReminderEngine.computeNextTriggerMillis(config)
                scheduleAtMillis(appCtx, userId, config, next, isSnooze = false)
            } else {
                cancel(appCtx, type)
            }
        }
    }

    fun sendTestNotification(
        context: Context,
        config: DrinkReminderConfig,
        isHindi: Boolean
    ): Boolean {
        val appCtx = context.applicationContext
        val clean = config.sanitized()
        NotificationHelper.ensureChannels(appCtx)
        val posted = postDrinkNotification(
            context = appCtx,
            userId = DrinkReminderPrefs.getActiveUserId(appCtx),
            config = clean,
            isHindi = isHindi,
            isTest = true
        )
        // Always trigger tactile preview vibration even if the channel was previously configured differently
        if (clean.vibrationEnabled) {
            triggerVibrationPattern(appCtx, clean.vibrationStrength)
        }
        return posted
    }

    fun handleReminderTriggered(
        context: Context,
        userId: String,
        type: DrinkReminderType,
        isSnooze: Boolean,
        isHindi: Boolean = false
    ) {
        val appCtx = context.applicationContext
        val effectiveUser = userId.ifBlank { DrinkReminderPrefs.getActiveUserId(appCtx) }
        val config = DrinkReminderPrefs.load(appCtx, effectiveUser, type)
        if (!config.enabled && !isSnooze) return

        val now = System.currentTimeMillis()
        postDrinkNotification(appCtx, effectiveUser, config, isHindi = isHindi, isTest = false)
        if (config.vibrationEnabled) {
            triggerVibrationPattern(appCtx, config.vibrationStrength)
        }

        if (!isSnooze && config.enabled) {
            val next = DrinkReminderEngine.computeNextTriggerMillis(config, nowMillis = now)
            DrinkReminderPrefs.updateTimestamps(
                appCtx,
                effectiveUser,
                type,
                nextTriggerAtMillis = next,
                lastTriggeredAtMillis = now
            )
            scheduleAtMillis(appCtx, effectiveUser, config, next, isSnooze = false)
        } else {
            DrinkReminderPrefs.updateTimestamps(
                appCtx,
                effectiveUser,
                type,
                lastTriggeredAtMillis = now
            )
        }
    }

    fun postDrinkNotification(
        context: Context,
        userId: String,
        config: DrinkReminderConfig,
        isHindi: Boolean,
        isTest: Boolean = false
    ): Boolean {
        val appCtx = context.applicationContext
        NotificationHelper.ensureChannels(appCtx)
        if (!NotificationHelper.getPermissionStatus(appCtx).notificationsGranted) return false

        val notifId = if (isTest) config.type.notifBaseId + 50 else config.type.notifBaseId
        val channelId = NotificationHelper.resolveDrinkChannelId(
            type = config.type,
            vibrationStrength = config.vibrationStrength,
            soundEnabled = config.soundEnabled
        )

        val openIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_route", config.type.route)
        }
        val contentPending = PendingIntent.getActivity(
            appCtx,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val logActionIntent = Intent(appCtx, AlarmReceiver::class.java).apply {
            action = ACTION_DRINK_LOG_NOW
            putExtra(EXTRA_DRINK_TYPE, config.type.key)
            putExtra(EXTRA_DRINK_USER_ID, userId)
            putExtra(EXTRA_DRINK_AMOUNT_ML, config.quickLogAmountMl)
        }
        val logPending = PendingIntent.getBroadcast(
            appCtx,
            DateTimeUtils.stableRequestCode("drink_log_${config.type.key}"),
            logActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeActionIntent = Intent(appCtx, AlarmReceiver::class.java).apply {
            action = ACTION_DRINK_SNOOZE
            putExtra(EXTRA_DRINK_TYPE, config.type.key)
            putExtra(EXTRA_DRINK_USER_ID, userId)
            putExtra(EXTRA_DRINK_SNOOZE_MIN, config.snoozeMinutes)
        }
        val snoozePending = PendingIntent.getBroadcast(
            appCtx,
            DateTimeUtils.stableRequestCode("drink_snooze_${config.type.key}"),
            snoozeActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val titlePrefix = if (isTest) "[Test] " else ""
        val title = titlePrefix + config.resolvedTitle(isHindi)
        val body = config.resolvedMessage(isHindi)
        val accentColor = if (config.type == DrinkReminderType.WATER) 0xFF0284C7.toInt() else 0xFFD97706.toInt()

        val logLabel = if (isHindi) "✓ पी लिया (+${config.quickLogAmountMl} ml)" else "✓ Logged (+${config.quickLogAmountMl} ml)"
        val snoozeLabel = if (isHindi) "${config.snoozeMinutes} मि बाद" else "Snooze ${config.snoozeMinutes}m"

        val builder = NotificationCompat.Builder(appCtx, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setColor(accentColor)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, logLabel, logPending)
            .addAction(0, snoozeLabel, snoozePending)

        if (config.vibrationEnabled) {
            builder.setVibrate(config.vibrationStrength.pattern)
        } else {
            builder.setVibrate(longArrayOf(0L))
        }
        if (!config.soundEnabled) {
            builder.setSound(null)
        }

        return try {
            NotificationManagerCompat.from(appCtx).notify(notifId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun triggerVibrationPattern(context: Context, strength: VibrationStrength) {
        if (strength == VibrationStrength.OFF || strength.pattern.isEmpty()) return
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(strength.pattern, -1)
                vibrator.vibrate(effect)
            } else {
                vibrator.vibrate(strength.pattern, -1)
            }
        }
    }

    private fun buildPendingIntent(
        context: Context,
        type: DrinkReminderType,
        userId: String,
        isSnooze: Boolean
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_DRINK_REMINDER
            putExtra(EXTRA_DRINK_TYPE, type.key)
            putExtra(EXTRA_DRINK_USER_ID, userId)
            putExtra(EXTRA_DRINK_IS_SNOOZE, isSnooze)
        }
        val key = if (isSnooze) "drink_snz_${type.key}" else "drink_rem_${type.key}"
        return PendingIntent.getBroadcast(
            context,
            DateTimeUtils.stableRequestCode(key),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
