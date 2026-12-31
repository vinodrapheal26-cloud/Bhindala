package com.example.alarm

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.BhindlaDatabase
import com.example.util.DateTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val alarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: "alarm"
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL).orEmpty().ifBlank { "Bhindla Alarm" }
        val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI).orEmpty()
        val notifId = DateTimeUtils.stableRequestCode("notif_$alarmId")

        when (action) {
            AlarmScheduler.ACTION_TRIGGER_ALARM -> {
                NotificationHelper.ensureChannels(context)
                val fullScreenIntent = Intent(context, AlarmRingingActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                    putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
                    putExtra(AlarmScheduler.EXTRA_SOUND_URI, soundUri)
                }
                val fullScreenPending = PendingIntent.getActivity(
                    context,
                    notifId,
                    fullScreenIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val snoozePending = PendingIntent.getBroadcast(
                    context,
                    DateTimeUtils.stableRequestCode("snz_$alarmId"),
                    Intent(context, AlarmReceiver::class.java).apply {
                        this.action = AlarmScheduler.ACTION_SNOOZE_ALARM
                        putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                        putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
                        putExtra(AlarmScheduler.EXTRA_SOUND_URI, soundUri)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val dismissPending = PendingIntent.getBroadcast(
                    context,
                    DateTimeUtils.stableRequestCode("dsm_$alarmId"),
                    Intent(context, AlarmReceiver::class.java).apply {
                        this.action = AlarmScheduler.ACTION_DISMISS_ALARM
                        putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                        putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                if (NotificationHelper.getPermissionStatus(context).notificationsGranted) {
                    val notification = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ALARMS)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle("⏰ $label")
                        .setContentText("भिंडला (Bhindla) Wake-Up Alarm • ${DateTimeUtils.nowTime()}")
                        .setPriority(NotificationCompat.PRIORITY_MAX)
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setOngoing(true)
                        .setAutoCancel(false)
                        .setFullScreenIntent(fullScreenPending, true)
                        .addAction(0, "Snooze 10m", snoozePending)
                        .addAction(0, "Dismiss", dismissPending)
                        .build()
                    try {
                        NotificationManagerCompat.from(context).notify(notifId, notification)
                    } catch (_: SecurityException) {
                    }
                }

                try {
                    context.startActivity(fullScreenIntent)
                } catch (_: Exception) {
                    // Background start may be restricted; full-screen intent notification handles lockscreen
                }

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = BhindlaDatabase.getInstance(context).alarmDao()
                        dao.insertHistory(
                            AlarmHistoryEntity(
                                alarmId = alarmId,
                                label = label,
                                status = "TRIGGERED",
                                timestampLabel = "${DateTimeUtils.todayDate()} ${DateTimeUtils.nowTime()}"
                            )
                        )
                        // Reschedule next occurrence if repeating
                        val stored = dao.getAlarmById(alarmId.removeSuffix("_snooze"))
                        if (stored != null && stored.enabled && stored.repeatDaysCsv.isNotBlank()) {
                            AlarmScheduler.scheduleAlarm(context, stored)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            AlarmScheduler.ACTION_SNOOZE_ALARM -> {
                AlarmSoundPlayer.stop()
                NotificationManagerCompat.from(context).cancel(notifId)
                AlarmScheduler.scheduleSnooze(context, alarmId, label, soundUri, 10)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        BhindlaDatabase.getInstance(context).alarmDao().insertHistory(
                            AlarmHistoryEntity(
                                alarmId = alarmId,
                                label = label,
                                status = "SNOOZED (10m)",
                                timestampLabel = "${DateTimeUtils.todayDate()} ${DateTimeUtils.nowTime()}"
                            )
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            AlarmScheduler.ACTION_DISMISS_ALARM -> {
                val remoteRingId = intent.getStringExtra(AlarmScheduler.EXTRA_REMOTE_RING_ID)
                AlarmSoundPlayer.stop()
                NotificationManagerCompat.from(context).cancel(notifId)
                if (!remoteRingId.isNullOrBlank()) {
                    AlarmRingingActivity.finishActiveIfMatches(remoteRingId)
                    if (RemoteRingGuardPrefs.activeIncomingRingId.value == remoteRingId) {
                        RemoteRingGuardPrefs.setActiveIncomingRingId(null)
                    }
                    RemoteRingAcknowledger.markDismissed(context, remoteRingId)
                }
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        BhindlaDatabase.getInstance(context).alarmDao().insertHistory(
                            AlarmHistoryEntity(
                                alarmId = alarmId,
                                label = label,
                                status = "DISMISSED",
                                timestampLabel = "${DateTimeUtils.todayDate()} ${DateTimeUtils.nowTime()}"
                            )
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            AlarmScheduler.ACTION_REMINDER -> {
                val title = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_TITLE) ?: "Bhindla Reminder"
                val body = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_BODY) ?: "Time to check your routine"
                NotificationHelper.postReminderNotification(
                    context = context,
                    notificationId = notifId,
                    channelId = NotificationHelper.CHANNEL_REMINDERS,
                    title = title,
                    message = body
                )
            }

            DrinkReminderScheduler.ACTION_DRINK_REMINDER -> {
                val type = DrinkReminderType.fromKey(intent.getStringExtra(DrinkReminderScheduler.EXTRA_DRINK_TYPE))
                val userId = intent.getStringExtra(DrinkReminderScheduler.EXTRA_DRINK_USER_ID).orEmpty()
                val isSnooze = intent.getBooleanExtra(DrinkReminderScheduler.EXTRA_DRINK_IS_SNOOZE, false)
                val isHindi = context.resources.configuration.locales.get(0)?.language == "hi"
                DrinkReminderScheduler.handleReminderTriggered(
                    context = context,
                    userId = userId,
                    type = type,
                    isSnooze = isSnooze,
                    isHindi = isHindi
                )
            }

            DrinkReminderScheduler.ACTION_DRINK_LOG_NOW -> {
                val type = DrinkReminderType.fromKey(intent.getStringExtra(DrinkReminderScheduler.EXTRA_DRINK_TYPE))
                val amountMl = intent.getLongExtra(
                    DrinkReminderScheduler.EXTRA_DRINK_AMOUNT_ML,
                    type.defaultQuickLogMl
                ).coerceIn(50L, 2000L)
                runCatching {
                    NotificationManagerCompat.from(context).cancel(type.notifBaseId)
                    NotificationManagerCompat.from(context).cancel(type.notifBaseId + 50)
                }
                val liveCallback = DrinkReminderScheduler.onDrinkLoggedFromNotification
                val loggedItem = DrinkReminderPrefs.enqueuePendingLog(context, type, amountMl)
                if (liveCallback != null) {
                    // App process is alive — consume immediately into ViewModel / Repository
                    DrinkReminderPrefs.drainPendingLogs(context)
                    liveCallback(loggedItem)
                }
            }

            DrinkReminderScheduler.ACTION_DRINK_SNOOZE -> {
                val type = DrinkReminderType.fromKey(intent.getStringExtra(DrinkReminderScheduler.EXTRA_DRINK_TYPE))
                val userId = intent.getStringExtra(DrinkReminderScheduler.EXTRA_DRINK_USER_ID)
                    .orEmpty()
                    .ifBlank { DrinkReminderPrefs.getActiveUserId(context) }
                val snoozeMin = intent.getIntExtra(DrinkReminderScheduler.EXTRA_DRINK_SNOOZE_MIN, 15).coerceIn(5, 60)
                runCatching {
                    NotificationManagerCompat.from(context).cancel(type.notifBaseId)
                    NotificationManagerCompat.from(context).cancel(type.notifBaseId + 50)
                }
                DrinkReminderScheduler.scheduleSnooze(context, userId, type, snoozeMin)
            }
        }
    }
}
