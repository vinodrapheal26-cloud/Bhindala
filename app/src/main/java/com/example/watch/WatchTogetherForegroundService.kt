package com.example.watch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android 14+ (API 34-36) compliant Foreground Service with `foregroundServiceType="mediaProjection"`.
 * Must be promoted to foreground BEFORE calling MediaProjectionManager.getMediaProjection().
 */
class WatchTogetherForegroundService : Service() {

    companion object {
        private const val CHANNEL_ID = "bhindla_watch_screen_share"
        private const val NOTIFICATION_ID = 47895
        const val ACTION_START = "com.example.bhindla.ACTION_START_SCREEN_SHARE"
        const val ACTION_STOP = "com.example.bhindla.ACTION_STOP_SCREEN_SHARE"

        private val _isForegroundActive = MutableStateFlow(false)
        val isForegroundActive: StateFlow<Boolean> = _isForegroundActive.asStateFlow()

        @Volatile
        var onStopActionClicked: (() -> Unit)? = null

        fun start(context: Context) {
            val intent = Intent(context, WatchTogetherForegroundService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            _isForegroundActive.value = false
            runCatching {
                context.stopService(Intent(context, WatchTogetherForegroundService::class.java))
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            _isForegroundActive.value = false
            onStopActionClicked?.invoke()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureChannel()
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            _isForegroundActive.value = true
        } catch (_: Exception) {
            _isForegroundActive.value = false
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        _isForegroundActive.value = false
        runCatching { onStopActionClicked?.invoke() }
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        _isForegroundActive.value = false
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Divydristhi Screen Share",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Active while sharing your phone screen in Divydristhi"
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, WatchTogetherForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            NOTIFICATION_ID + 1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("✨ दिव्यदृष्टि (Divydristhi) Active")
            .setContentText("Sharing your phone screen • Tap Stop to end")
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "Stop Sharing", stopPending)
            .build()
    }
}
