package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.data.local.BhindlaDatabase
import com.example.data.local.CachedAlarmEntity
import com.example.util.DateTimeUtils
import java.util.Calendar

data class AlarmScheduleOutcome(
    val scheduled: Boolean,
    val exact: Boolean,
    val triggerAtMillis: Long,
    val message: String
)

object AlarmScheduler {
    const val ACTION_TRIGGER_ALARM = "com.example.bhindla.ACTION_TRIGGER_ALARM"
    const val ACTION_SNOOZE_ALARM = "com.example.bhindla.ACTION_SNOOZE_ALARM"
    const val ACTION_DISMISS_ALARM = "com.example.bhindla.ACTION_DISMISS_ALARM"
    const val ACTION_REMINDER = "com.example.bhindla.ACTION_REMINDER"

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_ALARM_LABEL = "extra_alarm_label"
    const val EXTRA_SOUND_URI = "extra_sound_uri"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
    const val EXTRA_REMINDER_BODY = "extra_reminder_body"
    const val EXTRA_REMINDER_CATEGORY = "extra_reminder_category"
    const val EXTRA_IS_REMOTE_RING = "extra_is_remote_ring"
    const val EXTRA_REMOTE_RING_ID = "extra_remote_ring_id"
    const val EXTRA_SENDER_NAME = "extra_sender_name"
    const val EXTRA_FORCE_MAX_VOLUME = "extra_force_max_volume"

    fun triggerRemoteRing(
        context: Context,
        ringId: String,
        senderName: String,
        message: String,
        forceMaxVolume: Boolean = true
    ) {
        val appCtx = context.applicationContext
        val alarmKey = "remote_$ringId"
        val notifId = DateTimeUtils.stableRequestCode("notif_$alarmKey")
        val cleanSender = senderName.ifBlank { "Connected Member" }
        val cleanMsg = message.ifBlank { "Remote Ring from Bhindla" }

        runCatching {
            val pm = appCtx.getSystemService(android.os.PowerManager::class.java)
            pm?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "bhindla:remote_ring_trigger")?.apply {
                setReferenceCounted(false)
                acquire(20_000L)
            }
        }

        NotificationHelper.ensureChannels(appCtx)
        // Start loud USAGE_ALARM sound + vibration immediately (bypasses phone Silent/Vibrate mode)
        AlarmSoundPlayer.start(
            context = appCtx,
            soundUriString = "",
            forceMaxAlarmVolume = forceMaxVolume,
            sessionKey = alarmKey
        )

        val fullScreenIntent = Intent(appCtx, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ALARM_ID, alarmKey)
            putExtra(EXTRA_ALARM_LABEL, cleanMsg)
            putExtra(EXTRA_SOUND_URI, "")
            putExtra(EXTRA_IS_REMOTE_RING, true)
            putExtra(EXTRA_REMOTE_RING_ID, ringId)
            putExtra(EXTRA_SENDER_NAME, cleanSender)
            putExtra(EXTRA_FORCE_MAX_VOLUME, forceMaxVolume)
        }
        val fullScreenPending = PendingIntent.getActivity(
            appCtx,
            notifId,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissPending = PendingIntent.getBroadcast(
            appCtx,
            DateTimeUtils.stableRequestCode("dsm_$alarmKey"),
            Intent(appCtx, AlarmReceiver::class.java).apply {
                action = ACTION_DISMISS_ALARM
                putExtra(EXTRA_ALARM_ID, alarmKey)
                putExtra(EXTRA_ALARM_LABEL, "Remote Ring ($cleanSender)")
                putExtra(EXTRA_REMOTE_RING_ID, ringId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (NotificationHelper.getPermissionStatus(appCtx).notificationsGranted) {
            val notification = NotificationCompat.Builder(appCtx, NotificationHelper.CHANNEL_ALARMS)
                .setSmallIcon(R.drawable.ic_notif_bhindla)
                .setContentTitle("🔔 Ring from $cleanSender")
                .setContentText(cleanMsg)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setAutoCancel(false)
                .setContentIntent(fullScreenPending)
                .setFullScreenIntent(fullScreenPending, true)
                .addAction(0, "Stop Ring", dismissPending)
                .build()
            try {
                NotificationManagerCompat.from(appCtx).notify(notifId, notification)
            } catch (_: SecurityException) {
            }
        }

        try {
            appCtx.startActivity(fullScreenIntent)
        } catch (_: Exception) {
            // Full-screen notification + AlarmSoundPlayer still ring loudly in background
        }
    }

    fun testAlarmNow(
        context: Context,
        alarmId: String,
        label: String,
        soundUri: String
    ) {
        val appCtx = context.applicationContext
        val testKey = "test_${alarmId}_${System.currentTimeMillis()}"
        NotificationHelper.ensureChannels(appCtx)
        AlarmSoundPlayer.start(
            context = appCtx,
            soundUriString = soundUri,
            forceMaxAlarmVolume = true,
            sessionKey = testKey
        )
        val fullScreenIntent = Intent(appCtx, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ALARM_ID, testKey)
            putExtra(EXTRA_ALARM_LABEL, label.ifBlank { "Alarm Test" })
            putExtra(EXTRA_SOUND_URI, soundUri)
            putExtra(EXTRA_IS_REMOTE_RING, false)
            putExtra(EXTRA_FORCE_MAX_VOLUME, true)
        }
        runCatching { appCtx.startActivity(fullScreenIntent) }
    }

    fun stopRemoteRing(context: Context, ringId: String) {
        val appCtx = context.applicationContext
        val alarmKey = "remote_$ringId"
        val notifId = DateTimeUtils.stableRequestCode("notif_$alarmKey")
        AlarmSoundPlayer.stopIfMatches(alarmKey)
        try {
            NotificationManagerCompat.from(appCtx).cancel(notifId)
        } catch (_: Exception) {
        }
        AlarmRingingActivity.finishActiveIfMatches(ringId)
    }

    fun scheduleAlarm(context: Context, alarm: CachedAlarmEntity): AlarmScheduleOutcome {
        if (!alarm.enabled) {
            cancelAlarm(context, alarm.id)
            return AlarmScheduleOutcome(false, false, 0L, "Alarm disabled")
        }

        val status = NotificationHelper.getPermissionStatus(context)
        val alarmManager = context.getSystemService(AlarmManager::class.java)
            ?: return AlarmScheduleOutcome(false, false, 0L, "AlarmManager unavailable")

        val triggerAt = computeNextTriggerMillis(alarm.hour, alarm.minute, parseDays(alarm.repeatDaysCsv))
        val pendingIntent = buildAlarmPendingIntent(context, alarm.id, alarm.label, alarm.soundUri)

        return try {
            if (status.exactAlarmGranted) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    DateTimeUtils.stableRequestCode("show_${alarm.id}"),
                    Intent(context, com.example.MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val clockInfo = AlarmManager.AlarmClockInfo(triggerAt, showIntent)
                alarmManager.setAlarmClock(clockInfo, pendingIntent)
                val note = if (status.notificationsGranted) {
                    "Exact wake-up alarm scheduled"
                } else {
                    "Scheduled, but notification permission is disabled — grant Notifications so it can alert reliably."
                }
                AlarmScheduleOutcome(true, true, triggerAt, note)
            } else {
                // Honest fallback: never falsely claim exact delivery when permission is missing
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                AlarmScheduleOutcome(
                    scheduled = true,
                    exact = false,
                    triggerAtMillis = triggerAt,
                    message = "Inexact fallback scheduled: grant Exact Alarm permission in Settings for exact wake-up timing."
                )
            }
        } catch (e: SecurityException) {
            AlarmScheduleOutcome(
                scheduled = false,
                exact = false,
                triggerAtMillis = triggerAt,
                message = "Exact alarm permission required before this alarm can ring reliably."
            )
        }
    }

    fun scheduleSnooze(context: Context, alarmId: String, label: String, soundUri: String, minutes: Int = 10) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        val pi = buildAlarmPendingIntent(context, "${alarmId}_snooze", "$label (Snoozed)", soundUri)
        val status = NotificationHelper.getPermissionStatus(context)
        try {
            if (status.exactAlarmGranted) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancelAlarm(context: Context, alarmId: String) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = buildAlarmPendingIntent(context, alarmId, "", "")
        alarmManager.cancel(pi)
        pi.cancel()
    }

    fun scheduleReminder(
        context: Context,
        reminderKey: String,
        category: String,
        title: String,
        body: String,
        delayMinutes: Long
    ) {
        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
        scheduleReminderAtMillis(context, reminderKey, category, title, body, triggerAt)
    }

    fun scheduleReminderAtMillis(
        context: Context,
        reminderKey: String,
        category: String,
        title: String,
        body: String,
        triggerAtMillis: Long
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val now = System.currentTimeMillis()
        if (triggerAtMillis <= now + 5_000L) return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra(EXTRA_ALARM_ID, reminderKey)
            putExtra(EXTRA_REMINDER_CATEGORY, category)
            putExtra(EXTRA_REMINDER_TITLE, title)
            putExtra(EXTRA_REMINDER_BODY, body)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            DateTimeUtils.stableRequestCode("rem_$reminderKey"),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val status = NotificationHelper.getPermissionStatus(context)
        try {
            if (status.exactAlarmGranted) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    fun cancelReminder(context: Context, reminderKey: String) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra(EXTRA_ALARM_ID, reminderKey)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            DateTimeUtils.stableRequestCode("rem_$reminderKey"),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
        pi.cancel()
    }

    fun scheduleDailyPlanningReminder(
        context: Context,
        hour: Int,
        minute: Int,
        enabled: Boolean
    ) {
        val key = "daily_planning_checkin"
        if (!enabled) {
            cancelReminder(context, key)
            return
        }
        val triggerAt = computeNextTriggerMillis(hour.coerceIn(0, 23), minute.coerceIn(0, 59), emptyList())
        scheduleReminderAtMillis(
            context = context,
            reminderKey = key,
            category = "planning",
            title = "भिंडला • Daily Goal Planning",
            body = "Review today's tasks, weekly targets, and daily timetable.",
            triggerAtMillis = triggerAt
        )
    }

    suspend fun rescheduleAllEnabledFromRoom(context: Context) {
        val dao = BhindlaDatabase.getInstance(context).alarmDao()
        val enabled = dao.getAllEnabledAlarms()
        enabled.forEach { scheduleAlarm(context, it) }
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        alarmId: String,
        label: String,
        soundUri: String
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_ALARM
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_ALARM_LABEL, label)
            putExtra(EXTRA_SOUND_URI, soundUri)
        }
        return PendingIntent.getBroadcast(
            context,
            DateTimeUtils.stableRequestCode("alarm_$alarmId"),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun computeNextTriggerMillis(hour: Int, minute: Int, repeatDays: List<Int>): Long {
        val now = Calendar.getInstance()
        val candidate = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (repeatDays.isEmpty()) {
            if (!candidate.after(now)) {
                candidate.add(Calendar.DAY_OF_YEAR, 1)
            }
            return candidate.timeInMillis
        }

        // Find soonest matching day (Mon=1 .. Sun=7)
        for (offset in 0..7) {
            val check = Calendar.getInstance().apply {
                timeInMillis = candidate.timeInMillis
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dow = when (check.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 1
                Calendar.TUESDAY -> 2
                Calendar.WEDNESDAY -> 3
                Calendar.THURSDAY -> 4
                Calendar.FRIDAY -> 5
                Calendar.SATURDAY -> 6
                else -> 7
            }
            if (dow in repeatDays && check.after(now)) {
                return check.timeInMillis
            }
        }
        candidate.add(Calendar.DAY_OF_YEAR, 1)
        return candidate.timeInMillis
    }

    private fun parseDays(csv: String): List<Int> =
        csv.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }
}
