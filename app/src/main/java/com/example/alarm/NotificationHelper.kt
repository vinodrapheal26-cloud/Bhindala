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
import android.media.AudioManager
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
    val ignoringBatteryOptimizations: Boolean,
    val fullScreenIntentGranted: Boolean = true
) {
    val isFullyReliable: Boolean
        get() = notificationsGranted && exactAlarmGranted && fullScreenIntentGranted
}

object NotificationHelper {
    const val CHANNEL_ALARMS = "bhindla_wake_alarms"
    const val CHANNEL_REMINDERS = "bhindla_daily_reminders"
    const val CHANNEL_SHARED = "bhindla_shared_updates"
    const val CHANNEL_CALLS = "bhindla_divyadrishti_calls"
    const val CHANNEL_RING_GUARD = "bhindla_ring_guard_v2"
    private const val LEGACY_CHANNEL_RING_GUARD = "bhindla_ring_guard"
    const val INCOMING_CALL_NOTIFICATION_ID = 9402

    fun resolveDrinkChannelId(
        type: DrinkReminderType,
        vibrationStrength: VibrationStrength,
        soundEnabled: Boolean
    ): String {
        val vibePart = vibrationStrength.key.lowercase()
        val soundPart = if (soundEnabled) "snd" else "silent"
        return "bhindla_${type.key}_${vibePart}_${soundPart}"
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return

            val alarmSound = runCatching {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }.getOrNull()

            val ringSound = runCatching {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }.getOrNull()

            val notifSound = runCatching {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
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

            val callChannel = NotificationChannel(
                CHANNEL_CALLS,
                "Divyadrishti Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming Divyadrishti video and audio calls"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 900, 700, 900)
                if (ringSound != null) {
                    runCatching {
                        setSound(
                            ringSound,
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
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

            val ringGuardChannel = NotificationChannel(
                CHANNEL_RING_GUARD,
                "Ring Standby (Can Hide)",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Silent standby indicator for background remote rings. You can hide this channel without turning off loud Ring Alerts."
                enableVibration(false)
                enableLights(false)
                setSound(null, null)
                setShowBadge(false)
                lockscreenVisibility = NotificationCompat.VISIBILITY_SECRET
            }

            runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_RING_GUARD) }

            val channels = mutableListOf(alarmChannel, callChannel, reminderChannel, sharedChannel, ringGuardChannel)

            // Register dedicated Water & Milk channels for each vibration + sound profile
            // (Android 8+ channel vibration patterns are immutable after creation).
            val notifAudioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            DrinkReminderType.entries.forEach { type ->
                val baseLabel = if (type == DrinkReminderType.WATER) "Water Reminders" else "Milk Reminders"
                VibrationStrength.entries.forEach { strength ->
                    listOf(true, false).forEach { soundOn ->
                        val chId = resolveDrinkChannelId(type, strength, soundOn)
                        val name = buildString {
                            append(baseLabel)
                            append(" (")
                            append(if (strength == VibrationStrength.OFF) "No Vibe" else "Vibe ${strength.labelEn}")
                            if (!soundOn) append(", Silent")
                            append(")")
                        }
                        val importance = if (soundOn || strength != VibrationStrength.OFF) {
                            NotificationManager.IMPORTANCE_HIGH
                        } else {
                            NotificationManager.IMPORTANCE_LOW
                        }
                        channels.add(
                            NotificationChannel(chId, name, importance).apply {
                                description = "Custom $baseLabel with ${strength.labelEn.lowercase()} vibration"
                                if (strength != VibrationStrength.OFF) {
                                    enableVibration(true)
                                    vibrationPattern = strength.pattern
                                } else {
                                    enableVibration(false)
                                }
                                if (soundOn && notifSound != null) {
                                    runCatching { setSound(notifSound, notifAudioAttrs) }
                                } else {
                                    setSound(null, null)
                                }
                                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                            }
                        )
                    }
                }
            }

            manager.createNotificationChannels(channels)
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

        val fullScreenGranted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true
            } else {
                true
            }
        }.getOrDefault(true)

        return AlarmPermissionStatus(
            notificationsGranted = notificationsGranted,
            exactAlarmGranted = exactAlarmGranted,
            ignoringBatteryOptimizations = ignoringBattery,
            fullScreenIntentGranted = fullScreenGranted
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
            .setSmallIcon(R.drawable.ic_notif_bhindla)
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

    fun postIncomingCallNotification(
        context: Context,
        callerName: String,
        isHindi: Boolean = false
    ) {
        ensureChannels(context)
        if (!getPermissionStatus(context).notificationsGranted) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_route", "watch_together")
        }
        val contentPending = PendingIntent.getActivity(
            context,
            INCOMING_CALL_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isHindi) "📞 $callerName दिव्यदृष्टि कॉल कर रहे हैं" else "📞 $callerName is calling on Divyadristhi"
        val body = if (isHindi) "कॉल उठाने के लिए टैप करें (वीडियो / ऑडियो)" else "Tap to answer Video or Audio call"

        val ringerMode = runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)

        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_notif_bhindla)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSilent(ringerMode == AudioManager.RINGER_MODE_SILENT)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(INCOMING_CALL_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }

    fun cancelIncomingCallNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(INCOMING_CALL_NOTIFICATION_ID)
        }
    }
}
