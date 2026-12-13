package com.example.watch

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class CallRingMode(
    val key: String,
    val labelEn: String,
    val labelHi: String
) {
    FOLLOW_SYSTEM("FOLLOW_SYSTEM", "Phone Setting", "फ़ोन सेटिंग"),
    PHONE_RING("PHONE_RING", "Phone Ringtone", "फ़ोन रिंगटोन"),
    SOFT_CHIME("SOFT_CHIME", "Soft Chime", "सॉफ्ट टोन"),
    VIBRATE_ONLY("VIBRATE_ONLY", "Vibrate Only", "केवल वाइब्रेट"),
    SILENT("SILENT", "Silent", "साइलेंट");

    companion object {
        fun fromKey(raw: String?): CallRingMode =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: FOLLOW_SYSTEM
    }
}

data class CallRingSettings(
    val ringMode: CallRingMode = CallRingMode.FOLLOW_SYSTEM,
    val vibrationEnabled: Boolean = true,
    val outgoingRingbackEnabled: Boolean = true
)

object CallRingSettingsStore {
    private const val PREFS_NAME = "bhindla_divyadrishti_ring_prefs"

    fun load(context: Context): CallRingSettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return CallRingSettings(
            ringMode = CallRingMode.fromKey(prefs.getString("ring_mode", CallRingMode.FOLLOW_SYSTEM.key)),
            vibrationEnabled = prefs.getBoolean("vibration_enabled", true),
            outgoingRingbackEnabled = prefs.getBoolean("outgoing_ringback_enabled", true)
        )
    }

    fun save(context: Context, settings: CallRingSettings) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("ring_mode", settings.ringMode.key)
            .putBoolean("vibration_enabled", settings.vibrationEnabled)
            .putBoolean("outgoing_ringback_enabled", settings.outgoingRingbackEnabled)
            .apply()
    }
}

/**
 * Hidden automatic phone-call ringer for Divyadrishti calls that strictly follows
 * the Android device's own ringer settings:
 * - Phone Silent / Do Not Disturb (Total Silence / Alarms Only): completely silent (no sound, no vibration).
 * - Phone Vibrate Mode: vibrate only (no ringtone audio).
 * - Phone Ring / Normal Mode: plays the phone's default ringtone at system ringtone volume
 *   (and vibrates only if the device's system "Vibrate when ringing" setting is enabled).
 */
class CallRingtoneManager(private val appContext: Context) {
    companion object {
        private const val TAG = "CallRingtoneManager"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _settings = MutableStateFlow(CallRingSettingsStore.load(appContext))
    val settings: StateFlow<CallRingSettings> = _settings.asStateFlow()

    private val _isRingingIncoming = MutableStateFlow(false)
    val isRingingIncoming: StateFlow<Boolean> = _isRingingIncoming.asStateFlow()

    private val _isRingingOutgoing = MutableStateFlow(false)
    val isRingingOutgoing: StateFlow<Boolean> = _isRingingOutgoing.asStateFlow()

    private val _ringMutedForCurrentCall = MutableStateFlow(false)
    val ringMutedForCurrentCall: StateFlow<Boolean> = _ringMutedForCurrentCall.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var fallbackRingtone: Ringtone? = null
    private var outgoingToneJob: Job? = null
    private var testPreviewJob: Job? = null
    private var toneGenerator: ToneGenerator? = null

    fun updateSettings(transform: (CallRingSettings) -> CallRingSettings): CallRingSettings {
        val next = transform(_settings.value)
        CallRingSettingsStore.save(appContext, next)
        _settings.value = next
        return next
    }

    private fun isSystemDndSilencingCalls(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false
        return runCatching {
            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val filter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
            filter == NotificationManager.INTERRUPTION_FILTER_NONE ||
                filter == NotificationManager.INTERRUPTION_FILTER_ALARMS
        }.getOrDefault(false)
    }

    private fun isSystemVibrateWhenRingingEnabled(): Boolean {
        return runCatching {
            Settings.System.getInt(appContext.contentResolver, "vibrate_when_ringing", 0) == 1
        }.getOrDefault(false)
    }

    private fun currentSystemRingerMode(): Int {
        return runCatching {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)
    }

    private fun currentRingStreamVolume(): Int {
        return runCatching {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.getStreamVolume(AudioManager.STREAM_RING) ?: 1
        }.getOrDefault(1)
    }

    @Synchronized
    fun startIncomingRing() {
        if (_isRingingIncoming.value) return
        stopOutgoingRingback()
        stopTestPreview()
        _ringMutedForCurrentCall.value = false

        // Strictly respect the phone's own Silent / Vibrate / Ring / DND settings
        if (isSystemDndSilencingCalls()) {
            _isRingingIncoming.value = false
            return
        }

        when (currentSystemRingerMode()) {
            AudioManager.RINGER_MODE_SILENT -> {
                // Phone is on Silent -> stay completely silent (no sound, no vibration)
                _isRingingIncoming.value = false
                return
            }
            AudioManager.RINGER_MODE_VIBRATE -> {
                // Phone is on Vibrate -> vibrate only, no ringtone sound
                _isRingingIncoming.value = true
                startCallVibration()
            }
            else -> {
                // Phone is on Ring / Normal -> play system default ringtone if ring volume > 0
                val ringVol = currentRingStreamVolume()
                val vibWhenRinging = isSystemVibrateWhenRingingEnabled()
                if (ringVol <= 0 && !vibWhenRinging) {
                    _isRingingIncoming.value = false
                    return
                }
                _isRingingIncoming.value = true
                if (ringVol > 0) {
                    playLoopingRingtone(useSoftChime = false)
                }
                if (vibWhenRinging) {
                    startCallVibration()
                }
            }
        }
    }

    @Synchronized
    fun startOutgoingRingback() {
        if (_isRingingOutgoing.value) return
        stopIncomingRing()
        stopTestPreview()
        _ringMutedForCurrentCall.value = false

        // Respect phone Silent / DND setting so outgoing ringback never plays when phone is Silent
        if (isSystemDndSilencingCalls() || currentSystemRingerMode() == AudioManager.RINGER_MODE_SILENT) {
            _isRingingOutgoing.value = false
            return
        }

        _isRingingOutgoing.value = true
        outgoingToneJob?.cancel()
        outgoingToneJob = scope.launch {
            val tg = runCatching {
                ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70)
            }.getOrElse {
                runCatching { ToneGenerator(AudioManager.STREAM_RING, 68) }.getOrNull()
            }
            toneGenerator = tg
            try {
                while (isActive && _isRingingOutgoing.value && !_ringMutedForCurrentCall.value) {
                    runCatching { tg?.startTone(ToneGenerator.TONE_SUP_RINGTONE, 1400) }
                    delay(1450L)
                    runCatching { tg?.stopTone() }
                    delay(2100L)
                }
            } finally {
                runCatching { tg?.stopTone() }
                runCatching { tg?.release() }
                if (toneGenerator === tg) toneGenerator = null
            }
        }
    }

    @Synchronized
    fun muteCurrentRing() {
        _ringMutedForCurrentCall.value = true
        stopAudioAndVibrationOnly()
    }

    @Synchronized
    fun testCurrentRingtone() {
        stopAll()
        if (isSystemDndSilencingCalls()) return
        when (currentSystemRingerMode()) {
            AudioManager.RINGER_MODE_SILENT -> return
            AudioManager.RINGER_MODE_VIBRATE -> startCallVibration()
            else -> {
                if (currentRingStreamVolume() > 0) {
                    playLoopingRingtone(useSoftChime = false)
                }
                if (isSystemVibrateWhenRingingEnabled()) {
                    startCallVibration()
                }
            }
        }
        testPreviewJob?.cancel()
        testPreviewJob = scope.launch {
            delay(3000L)
            stopAudioAndVibrationOnly()
        }
    }

    @Synchronized
    fun stopIncomingRing() {
        if (!_isRingingIncoming.value) return
        _isRingingIncoming.value = false
        _ringMutedForCurrentCall.value = false
        stopAudioAndVibrationOnly()
    }

    @Synchronized
    fun stopOutgoingRingback() {
        if (!_isRingingOutgoing.value && outgoingToneJob == null) return
        _isRingingOutgoing.value = false
        _ringMutedForCurrentCall.value = false
        outgoingToneJob?.cancel()
        outgoingToneJob = null
        runCatching { toneGenerator?.stopTone() }
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }

    @Synchronized
    fun stopAll() {
        stopTestPreview()
        _isRingingIncoming.value = false
        _isRingingOutgoing.value = false
        _ringMutedForCurrentCall.value = false
        outgoingToneJob?.cancel()
        outgoingToneJob = null
        stopAudioAndVibrationOnly()
    }

    private fun stopTestPreview() {
        testPreviewJob?.cancel()
        testPreviewJob = null
    }

    private fun playLoopingRingtone(useSoftChime: Boolean) {
        stopMediaOnly()
        val uri = runCatching {
            if (useSoftChime) {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            } else {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }
        }.getOrNull() ?: return

        val startedMediaPlayer = runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(appContext, uri)
                isLooping = true
                prepare()
                start()
            }
            mediaPlayer = mp
            true
        }.getOrElse { err ->
            Log.w(TAG, "MediaPlayer ringtone failed, trying Ringtone fallback: ${err.message}")
            false
        }

        if (!startedMediaPlayer) {
            runCatching {
                val rt = RingtoneManager.getRingtone(appContext, uri)
                if (rt != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        rt.isLooping = true
                    }
                    rt.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    rt.play()
                    fallbackRingtone = rt
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun startCallVibration() {
        runCatching {
            val pattern = longArrayOf(0L, 900L, 700L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                val vib = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib?.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    vib?.vibrate(pattern, 0)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun stopCallVibration() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator?.cancel()
            } else {
                (appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.cancel()
            }
        }
    }

    private fun stopMediaOnly() {
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
        runCatching { fallbackRingtone?.stop() }
        fallbackRingtone = null
    }

    private fun stopAudioAndVibrationOnly() {
        stopMediaOnly()
        stopCallVibration()
        runCatching { toneGenerator?.stopTone() }
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
