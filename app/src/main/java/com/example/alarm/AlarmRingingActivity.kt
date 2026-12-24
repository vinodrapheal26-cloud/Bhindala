package com.example.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.BhindlaDatabase
import com.example.data.repository.BhindlaRepository
import com.example.ui.theme.BhindlaTheme
import com.example.util.DateTimeUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.lang.ref.WeakReference

object RemoteRingAcknowledger {
    fun markDismissed(context: Context, ringId: String?) {
        if (ringId.isNullOrBlank() || ringId.startsWith("local_test") || ringId.startsWith("lan_")) return
        if (Firebase.auth.currentUser == null) return
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val db = FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
                db.collection(BhindlaRepository.COL_REMOTE_RINGS)
                    .document(ringId)
                    .update(
                        mapOf(
                            "status" to "DISMISSED",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }
        }
    }
}

object AlarmSoundPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var activeSessionKey: String? = null
    private var savedAlarmVolume: Int? = null
    private var savedAudioManager: AudioManager? = null

    @Synchronized
    fun start(
        context: Context,
        soundUriString: String,
        forceMaxAlarmVolume: Boolean = false,
        sessionKey: String? = null
    ) {
        if (sessionKey != null && sessionKey == activeSessionKey && (mediaPlayer?.isPlaying == true || ringtone?.isPlaying == true)) {
            return
        }
        stop()
        val appCtx = context.applicationContext
        activeSessionKey = sessionKey

        // Boost STREAM_ALARM volume so connected phone rings loudly even if phone is Silent or alarm volume is low
        if (forceMaxAlarmVolume) {
            runCatching {
                val am = appCtx.getSystemService(AudioManager::class.java)
                if (am != null) {
                    val currentVol = am.getStreamVolume(AudioManager.STREAM_ALARM)
                    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                    val targetVol = maxVol.coerceAtLeast(1)
                    if (currentVol < targetVol) {
                        savedAudioManager = am
                        savedAlarmVolume = currentVol
                        am.setStreamVolume(AudioManager.STREAM_ALARM, targetVol, 0)
                    }
                }
            }
        }

        val uri = if (soundUriString.isNotBlank()) {
            Uri.parse(soundUriString)
        } else {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }

        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        var startedMediaPlayer = false
        if (uri != null) {
            try {
                val mp = MediaPlayer().apply {
                    setDataSource(appCtx, uri)
                    setAudioAttributes(alarmAttrs)
                    runCatching { setWakeMode(appCtx, android.os.PowerManager.PARTIAL_WAKE_LOCK) }
                    isLooping = true
                    setVolume(1.0f, 1.0f)
                    prepare()
                    start()
                }
                mediaPlayer = mp
                startedMediaPlayer = true
            } catch (_: Exception) {
                runCatching { mediaPlayer?.release() }
                mediaPlayer = null
            }
        }

        if (!startedMediaPlayer && uri != null) {
            try {
                val rt = RingtoneManager.getRingtone(appCtx, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    rt?.isLooping = true
                }
                rt?.audioAttributes = alarmAttrs
                rt?.play()
                ringtone = rt
            } catch (_: Exception) {
            }
        }

        // Strong looping alarm vibration (USAGE_ALARM so it vibrates even in Silent mode)
        try {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                appCtx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appCtx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val pattern = longArrayOf(0, 700, 350, 700, 500)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val vibAttrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vib?.vibrate(VibrationEffect.createWaveform(pattern, 0), vibAttrs)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                @Suppress("DEPRECATION")
                vib?.vibrate(VibrationEffect.createWaveform(pattern, 0), alarmAttrs)
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(pattern, 0)
            }
            vibrator = vib
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun stop() {
        activeSessionKey = null
        try {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        } catch (_: Exception) {
        }
        mediaPlayer = null
        try {
            ringtone?.stop()
        } catch (_: Exception) {
        }
        ringtone = null
        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
        vibrator = null
        val prevVol = savedAlarmVolume
        val am = savedAudioManager
        savedAlarmVolume = null
        savedAudioManager = null
        if (prevVol != null && am != null) {
            runCatching { am.setStreamVolume(AudioManager.STREAM_ALARM, prevVol, 0) }
        }
    }
}

class AlarmRingingActivity : ComponentActivity() {
    private var currentRemoteRingId: String = ""

    companion object {
        @Volatile
        private var activeRef: WeakReference<AlarmRingingActivity>? = null

        fun finishActiveIfMatches(ringId: String?) {
            val act = activeRef?.get() ?: return
            if (ringId.isNullOrBlank() || act.currentRemoteRingId == ringId) {
                act.runOnUiThread {
                    if (!act.isFinishing && !act.isDestroyed) {
                        act.finish()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val alarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: "alarm"
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL).orEmpty().ifBlank { "Bhindla Wake-Up" }
        val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI).orEmpty()
        val isRemoteRing = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_REMOTE_RING, false)
        val remoteRingId = intent.getStringExtra(AlarmScheduler.EXTRA_REMOTE_RING_ID).orEmpty()
        val senderName = intent.getStringExtra(AlarmScheduler.EXTRA_SENDER_NAME).orEmpty().ifBlank { "Connected Phone" }
        val forceMaxVolume = intent.getBooleanExtra(AlarmScheduler.EXTRA_FORCE_MAX_VOLUME, isRemoteRing)
        val notifId = DateTimeUtils.stableRequestCode("notif_$alarmId")

        currentRemoteRingId = remoteRingId
        activeRef = WeakReference(this)

        AlarmSoundPlayer.start(
            context = this,
            soundUriString = soundUri,
            forceMaxAlarmVolume = forceMaxVolume,
            sessionKey = alarmId
        )

        setContent {
            BhindlaTheme(themeMode = "dark", activeEmotion = if (isRemoteRing) "ANGRY" else "EXCITED") {
                val pulse by rememberInfiniteTransition(label = "alarmPulse").animateFloat(
                    initialValue = 0.92f,
                    targetValue = 1.12f,
                    animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
                    label = "scale"
                )
                val bgGradient = if (isRemoteRing) {
                    listOf(Color(0xFF4C0519), Color(0xFF9F1239), Color(0xFF1F0A14))
                } else {
                    listOf(Color(0xFF28164F), Color(0xFF532888), Color(0xFF1A1033))
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(bgGradient))
                        .safeDrawingPadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        if (isRemoteRing) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "🔔 REMOTE RING • SILENT BYPASS",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFFDE047),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(130.dp)
                                .scale(pulse)
                                .background(Color.White.copy(alpha = 0.18f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isRemoteRing) Icons.Default.NotificationsActive else Icons.Default.Alarm,
                                contentDescription = if (isRemoteRing) "Remote ring active" else "Alarm ringing",
                                tint = if (isRemoteRing) Color(0xFFFDE047) else Color(0xFFFFD6E7),
                                modifier = Modifier.size(68.dp)
                            )
                        }

                        Text(
                            text = DateTimeUtils.nowTime(),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )

                        if (isRemoteRing) {
                            Text(
                                text = "From: $senderName",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFE4E6),
                                textAlign = TextAlign.Center
                            )
                        }

                        Text(
                            text = label,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = if (isRemoteRing) {
                                "भिंडला (Bhindla) Connected Phone Ring"
                            } else {
                                "भिंडला (Bhindla) Wake-Up Alarm"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        if (isRemoteRing) {
                            Button(
                                onClick = {
                                    AlarmSoundPlayer.stop()
                                    NotificationManagerCompat.from(this@AlarmRingingActivity).cancel(notifId)
                                    RemoteRingAcknowledger.markDismissed(this@AlarmRingingActivity, remoteRingId)
                                    logAlarmAction(alarmId, "Remote Ring ($senderName): $label", "DISMISSED")
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(62.dp)
                                    .testTag("remote_ring_dismiss_button"),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFFACC15),
                                    contentColor = Color(0xFF1B1429)
                                )
                            ) {
                                Icon(Icons.Default.NotificationsOff, contentDescription = null)
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    text = "Stop Ring / Dismiss",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        AlarmSoundPlayer.stop()
                                        NotificationManagerCompat.from(this@AlarmRingingActivity).cancel(notifId)
                                        AlarmScheduler.scheduleSnooze(this@AlarmRingingActivity, alarmId, label, soundUri, 10)
                                        logAlarmAction(alarmId, label, "SNOOZED (10m)")
                                        finish()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(56.dp)
                                        .testTag("alarm_snooze_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                ) {
                                    Icon(Icons.Default.Snooze, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text("Snooze 10m")
                                }
                                Button(
                                    onClick = {
                                        AlarmSoundPlayer.stop()
                                        NotificationManagerCompat.from(this@AlarmRingingActivity).cancel(notifId)
                                        logAlarmAction(alarmId, label, "DISMISSED")
                                        finish()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(56.dp)
                                        .testTag("alarm_dismiss_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE95793))
                                ) {
                                    Icon(Icons.Default.NotificationsOff, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun logAlarmAction(alarmId: String, label: String, status: String) {
        CoroutineScope(Dispatchers.IO).launch {
            BhindlaDatabase.getInstance(applicationContext).alarmDao().insertHistory(
                AlarmHistoryEntity(
                    alarmId = alarmId,
                    label = label,
                    status = status,
                    timestampLabel = "${DateTimeUtils.todayDate()} ${DateTimeUtils.nowTime()}"
                )
            )
        }
    }

    override fun onDestroy() {
        if (activeRef?.get() === this) {
            activeRef = null
        }
        AlarmSoundPlayer.stop()
        super.onDestroy()
    }
}
