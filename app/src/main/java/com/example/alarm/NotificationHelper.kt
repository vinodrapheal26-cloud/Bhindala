package com.example.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

data class AlarmPermissionStatus(
    val notificationsGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean
) {
    val isFullyReliable: Boolean
        get() = notificationsGranted && exactAlarmGranted
}

object NotificationHelper {
    const val CHANNEL_ALARMS = "bhindla_wake_alarms"
    const val CHANNEL_REMINDERS = "bhindla_daily_reminders"
    const val CHANNEL_SHARED = "bhindla_shared_updates"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return

            val alarmSound = runCatching {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }.getOrNull()

            val alarmChannel = NotificationChannel(
                CHANNEL_ALARMS,
                "Wake-Up Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High-priority wake-up alarms for Bhindla"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 300, 600)
                if (alarmSound != null) {
                    runCatching {
                        setSound(
                            alarmSound,
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                    }
                }
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Health & Routine Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Reminders for water, milk, food, schedule, sleep, tasks, and period"
            }

            val sharedChannel = NotificationChannel(
                CHANNEL_SHARED,
                "Shared Space Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Real-time notifications when a connected member logs an update"
            }

            manager.createNotificationChannels(listOf(alarmChannel, reminderChannel, sharedChannel))
        }
    }

    fun getPermissionStatus(context: Context): AlarmPermissionStatus {
        val notificationsGranted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }.getOrDefault(false)

        val exactAlarmGranted = runCatching {
            val alarmManager = context.getSystemService(AlarmManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager?.canScheduleExactAlarms() == true
            } else {
                true
            }
        }.getOrDefault(false)

        val ignoringBattery = runCatching {
            val pm = context.getSystemService(PowerManager::class.java)
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        }.getOrDefault(false)

        return AlarmPermissionStatus(
            notificationsGranted = notificationsGranted,
            exactAlarmGranted = exactAlarmGranted,
            ignoringBatteryOptimizations = ignoringBattery
        )
    }

    fun postReminderNotification(
        context: Context,
        notificationId: Int,
        channelId: String,
        title: String,
        message: String
    ) {
        ensureChannels(context)
        if (!getPermissionStatus(context).notificationsGranted) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked between check and notify
        }
    }
}
