package com.example.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MusicPlaybackSnapshot(
    val trackId: String = "",
    val streamUrl: String = "",
    val title: String = "",
    val artist: String = "",
    val liveStream: Boolean = false,
    val isPrepared: Boolean = false,
    val isBuffering: Boolean = false,
    val bufferingStatus: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val serviceRunning: Boolean = false,
    val isWebKeepAlive: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Android 14+ (API 34-36) compliant Foreground Service (`foregroundServiceType="mediaPlayback"`).
 * Enables instant, uninterrupted ad-free audio playback even when the screen is OFF:
 *  - Multi-candidate automatic silent failover + 6s prepare watchdog (never stalls on dead edges!)
 *  - Standby MediaPlayer next-song pre-buffering for near-instant (<100ms) track transitions
 *  - MediaSession + MediaStyle lock-screen / Bluetooth / earphone controls (Prev, Play/Pause, Next, Stop)
 *  - AudioFocus + ACTION_AUDIO_BECOMING_NOISY (auto-pauses when earphones unplug)
 *  - Strict battery hygiene: WakeLock, WifiLock, and standby players are released immediately on pause/stop.
 */
class MusicTogetherForegroundService : Service() {

    companion object {
        private const val TAG = "MusicTogetherSvc"
        private const val CHANNEL_ID = "bhindla_music_together_playback"
        private const val NOTIFICATION_ID = 47899
        private const val USER_AGENT = "BhindlaMusic/1.0 (Android; AdFreeAudioOnly)"
        private const val PREPARE_WATCHDOG_MS = 6_500L

        const val ACTION_PLAY_TRACK = "com.example.bhindla.MUSIC_PLAY_TRACK"
        const val ACTION_KEEP_ALIVE_WEB_PLAYER = "com.example.bhindla.MUSIC_KEEP_ALIVE_WEB"
        const val ACTION_PRELOAD_NEXT = "com.example.bhindla.MUSIC_PRELOAD_NEXT"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.bhindla.MUSIC_TOGGLE_PLAY_PAUSE"
        const val ACTION_PAUSE = "com.example.bhindla.MUSIC_PAUSE"
        const val ACTION_RESUME = "com.example.bhindla.MUSIC_RESUME"
        const val ACTION_SEEK = "com.example.bhindla.MUSIC_SEEK"
        const val ACTION_NEXT = "com.example.bhindla.MUSIC_NEXT"
        const val ACTION_PREV = "com.example.bhindla.MUSIC_PREV"
        const val ACTION_STOP = "com.example.bhindla.MUSIC_STOP"

        const val EXTRA_TRACK_ID = "extra_track_id"
        const val EXTRA_STREAM_URL = "extra_stream_url"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_ARTIST = "extra_artist"
        const val EXTRA_LIVE_STREAM = "extra_live_stream"
        const val EXTRA_START_POS_MS = "extra_start_pos_ms"
        const val EXTRA_AUTO_PLAY = "extra_auto_play"
        const val EXTRA_DURATION_SEC = "extra_duration_sec"
        const val EXTRA_DURATION_MS = "extra_duration_ms"
        const val EXTRA_SEEK_POS_MS = "extra_seek_pos_ms"
        const val EXTRA_USER_AGENT = "extra_user_agent"
        const val EXTRA_FALLBACK_URLS = "extra_fallback_urls"
        const val EXTRA_FALLBACK_USER_AGENTS = "extra_fallback_user_agents"

        private val _playbackState = MutableStateFlow(MusicPlaybackSnapshot())
        val playbackState: StateFlow<MusicPlaybackSnapshot> = _playbackState.asStateFlow()

        @Volatile
        var onTransportTogglePlayPause: (() -> Unit)? = null

        @Volatile
        var onTransportNext: (() -> Unit)? = null

        @Volatile
        var onTransportPrev: (() -> Unit)? = null

        @Volatile
        var onTransportSeekTo: ((Long) -> Unit)? = null

        @Volatile
        var onTransportStop: (() -> Unit)? = null

        @Volatile
        var onTrackCompleted: (() -> Unit)? = null

        @Volatile
        var onPlaybackExhausted: ((String) -> Unit)? = null

        fun playTrack(
            context: Context,
            track: MusicTrack,
            startPositionMs: Long,
            autoPlay: Boolean,
            fallbackCandidates: List<PlayableAudioCandidate> = emptyList()
        ) {
            val backupUrls = ArrayList<String>()
            val backupAgents = ArrayList<String>()
            fallbackCandidates
                .filter { it.streamUrl.isNotBlank() && it.streamUrl != track.streamUrl }
                .distinctBy { it.streamUrl }
                .take(5)
                .forEach { cand ->
                    backupUrls.add(cand.streamUrl)
                    backupAgents.add(cand.userAgent.ifBlank { USER_AGENT })
                }

            val intent = Intent(context, MusicTogetherForegroundService::class.java).apply {
                action = ACTION_PLAY_TRACK
                putExtra(EXTRA_TRACK_ID, track.id)
                putExtra(EXTRA_STREAM_URL, track.streamUrl)
                putExtra(EXTRA_TITLE, track.title)
                putExtra(EXTRA_ARTIST, track.artist)
                putExtra(EXTRA_LIVE_STREAM, track.liveStream)
                putExtra(EXTRA_START_POS_MS, startPositionMs.coerceAtLeast(0L))
                putExtra(EXTRA_AUTO_PLAY, autoPlay)
                putExtra(EXTRA_DURATION_SEC, track.durationSec.coerceAtLeast(0L))
                putExtra(EXTRA_USER_AGENT, track.resolvedUserAgent)
                putStringArrayListExtra(EXTRA_FALLBACK_URLS, backupUrls)
                putStringArrayListExtra(EXTRA_FALLBACK_USER_AGENTS, backupAgents)
            }
            val started = runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.recoverCatching {
                context.startService(intent)
            }
            if (started.isFailure) {
                Log.w(TAG, "Unable to start foreground music service: ${started.exceptionOrNull()?.message}")
                _playbackState.update {
                    it.copy(
                        isBuffering = false,
                        bufferingStatus = null,
                        isPlaying = false,
                        errorMessage = "Please keep the app open while starting playback."
                    )
                }
            }
        }

        /**
         * Silently pre-buffers the next track in the shared queue when the service is already active.
         */
        fun preloadNextTrack(
            context: Context,
            track: MusicTrack
        ) {
            if (!_playbackState.value.serviceRunning) return
            if (track.liveStream || track.streamUrl.isBlank()) return
            val intent = Intent(context, MusicTogetherForegroundService::class.java).apply {
                action = ACTION_PRELOAD_NEXT
                putExtra(EXTRA_TRACK_ID, track.id)
                putExtra(EXTRA_STREAM_URL, track.streamUrl)
                putExtra(EXTRA_DURATION_SEC, track.durationSec.coerceAtLeast(0L))
                putExtra(EXTRA_USER_AGENT, track.resolvedUserAgent)
            }
            runCatching { context.startService(intent) }
        }

        fun sendPause(context: Context) {
            if (!_playbackState.value.serviceRunning) return
            val intent = Intent(context, MusicTogetherForegroundService::class.java).apply {
                action = ACTION_PAUSE
            }
            runCatching { context.startService(intent) }
        }

        fun sendResume(context: Context) {
            val intent = Intent(context, MusicTogetherForegroundService::class.java).apply {
                action = ACTION_RESUME
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun sendSeek(context: Context, positionMs: Long) {
            if (!_playbackState.value.serviceRunning) return
            val intent = Intent(context, MusicTogetherForegroundService::class.java).apply {
                action = ACTION_SEEK
                putExtra(EXTRA_SEEK_POS_MS, positionMs.coerceAtLeast(0L))
            }
            runCatching { context.startService(intent) }
        }

        fun updateWebPlayerKeepAlive(
            context: Context,
            trackId: String,
            title: String,
            artist: String,
            isPlaying: Boolean,
            positionMs: Long,
            durationMs: Long
        ) {
            val intent = Intent(context, MusicTogetherForegroundService::class.java).apply {
                action = ACTION_KEEP_ALIVE_WEB_PLAYER
                putExtra(EXTRA_TRACK_ID, trackId)
                putExtra(EXTRA_TITLE, title.ifBlank { "YouTube Audio" })
                putExtra(EXTRA_ARTIST, artist.ifBlank { "Bhindla Music" })
                putExtra(EXTRA_AUTO_PLAY, isPlaying)
                putExtra(EXTRA_START_POS_MS, positionMs.coerceAtLeast(0L))
                putExtra(EXTRA_DURATION_MS, durationMs.coerceAtLeast(0L))
            }
            val started = runCatching {
                if (isPlaying || !_playbackState.value.serviceRunning) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            }.recoverCatching {
                context.startService(intent)
            }
            if (started.isFailure) {
                Log.w(TAG, "Web keep-alive service start skipped: ${started.exceptionOrNull()?.message}")
            }
        }

        fun stop(context: Context) {
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    bufferingStatus = null,
                    serviceRunning = false,
                    isWebKeepAlive = false
                )
            }
            runCatching {
                context.stopService(Intent(context, MusicTogetherForegroundService::class.java))
            }
        }
    }

    private data class CandidateEndpoint(val url: String, val userAgent: String)

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var mediaSession: MediaSession? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var noisyReceiverRegistered = false

    // Active playback state & silent failover queue
    private var currentTrackId: String = ""
    private var currentTitle: String = ""
    private var currentArtist: String = ""
    private var pendingSeekMs: Long = 0L
    private var pendingAutoPlay: Boolean = true
    private var isPrepared: Boolean = false
    private var currentIsLive: Boolean = false
    private var knownDurationMs: Long = 0L
    private var attemptGeneration: Long = 0L
    private val remainingFallbacks = ArrayDeque<CandidateEndpoint>()

    // Standby pre-buffered next track player for <100ms queue transitions
    private var preloadedPlayer: MediaPlayer? = null
    private var preloadedTrackId: String = ""
    private var preloadedStreamUrl: String = ""
    private var preloadedPrepared: Boolean = false
    private var preloadedDurationMs: Long = 0L

    private val prepareWatchdog = Runnable {
        if (!isPrepared) {
            Log.w(TAG, "Stream prepare watchdog timed out after ${PREPARE_WATCHDOG_MS}ms — switching to backup")
            advanceToNextFallbackOrFail(reason = "timeout")
        }
    }

    private val positionTicker = object : Runnable {
        override fun run() {
            val mp = mediaPlayer
            if (mp != null && isPrepared) {
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                val pos = if (currentIsLive) 0L else runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                val dur = if (currentIsLive) 0L else runCatching { mp.duration.toLong() }.getOrDefault(knownDurationMs)
                    .let { if (it > 0L) it else knownDurationMs }
                _playbackState.update {
                    it.copy(
                        isPlaying = playing,
                        positionMs = pos.coerceAtLeast(0L),
                        durationMs = dur.coerceAtLeast(0L)
                    )
                }
                updateMediaSessionPlaybackState(playing = playing, buffering = false, positionMs = pos)
                if (playing) {
                    mainHandler.postDelayed(this, 1_000L)
                }
            }
        }
    }

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                Log.i(TAG, "Audio output changed (headphones unplugged) — pausing playback")
                if (_playbackState.value.isPlaying) {
                    onTransportTogglePlayPause?.invoke() ?: pauseInternal()
                }
            }
        }
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                pauseInternal()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        ensureChannel()
        initMediaSession()
        registerNoisyReceiver()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ""
        when (action) {
            ACTION_STOP -> {
                onTransportStop?.invoke()
                shutdownPlaybackAndStop()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PLAY_PAUSE -> {
                onTransportTogglePlayPause?.invoke() ?: run {
                    if (_playbackState.value.isPlaying) pauseInternal() else resumeInternal()
                }
                return START_NOT_STICKY
            }
            ACTION_NEXT -> {
                onTransportNext?.invoke()
                return START_NOT_STICKY
            }
            ACTION_PREV -> {
                onTransportPrev?.invoke()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                pauseInternal()
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                promoteForegroundSafe()
                resumeInternal()
                return START_NOT_STICKY
            }
            ACTION_SEEK -> {
                val targetMs = (intent?.getLongExtra(EXTRA_SEEK_POS_MS, 0L) ?: 0L).coerceAtLeast(0L)
                onTransportSeekTo?.invoke(targetMs) ?: seekInternal(targetMs)
                return START_NOT_STICKY
            }
            ACTION_PRELOAD_NEXT -> {
                val nextId = intent?.getStringExtra(EXTRA_TRACK_ID).orEmpty()
                val nextUrl = intent?.getStringExtra(EXTRA_STREAM_URL).orEmpty()
                val nextDurSec = (intent?.getLongExtra(EXTRA_DURATION_SEC, 0L) ?: 0L).coerceAtLeast(0L)
                val nextUa = intent?.getStringExtra(EXTRA_USER_AGENT).orEmpty().ifBlank { USER_AGENT }
                if (nextId.isNotBlank() && nextUrl.isNotBlank() && nextId != currentTrackId) {
                    preloadNextInternal(nextId, nextUrl, nextDurSec * 1000L, nextUa)
                }
                return START_NOT_STICKY
            }
            ACTION_KEEP_ALIVE_WEB_PLAYER -> {
                val trackId = intent?.getStringExtra(EXTRA_TRACK_ID).orEmpty()
                val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "YouTube Audio" }
                val artist = intent?.getStringExtra(EXTRA_ARTIST).orEmpty().ifBlank { "Bhindla Music" }
                val isPlaying = intent?.getBooleanExtra(EXTRA_AUTO_PLAY, false) ?: false
                val posMs = (intent?.getLongExtra(EXTRA_START_POS_MS, 0L) ?: 0L).coerceAtLeast(0L)
                val durMs = (intent?.getLongExtra(EXTRA_DURATION_MS, 0L) ?: 0L).coerceAtLeast(0L)

                // Release any native MediaPlayer so native audio and YouTube Music WebView never double-play
                cancelPrepareWatchdog()
                stopPositionTicker()
                remainingFallbacks.clear()
                releasePlayerOnly()

                currentTrackId = trackId
                currentTitle = title
                currentArtist = artist
                currentIsLive = false
                knownDurationMs = durMs

                promoteForegroundSafe(title = title, artist = artist, isPlaying = isPlaying, isBuffering = false)
                if (isPlaying) {
                    acquireActiveLocks()
                } else {
                    releaseActiveLocks()
                }
                _playbackState.update {
                    it.copy(
                        trackId = trackId,
                        streamUrl = if (trackId.startsWith("yt_")) "yt://${trackId.removePrefix("yt_")}" else it.streamUrl,
                        title = title,
                        artist = artist,
                        liveStream = false,
                        isPrepared = true,
                        isBuffering = false,
                        bufferingStatus = null,
                        isPlaying = isPlaying,
                        positionMs = posMs,
                        durationMs = durMs,
                        serviceRunning = true,
                        isWebKeepAlive = true,
                        errorMessage = null
                    )
                }
                updateMediaSessionMetadata(title = title, artist = artist, durationMs = durMs)
                updateMediaSessionPlaybackState(playing = isPlaying, buffering = false, positionMs = posMs)
                refreshNotification()
                return START_NOT_STICKY
            }
            ACTION_PLAY_TRACK -> {
                val trackId = intent?.getStringExtra(EXTRA_TRACK_ID).orEmpty()
                val streamUrl = intent?.getStringExtra(EXTRA_STREAM_URL).orEmpty()
                val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Music Together" }
                val artist = intent?.getStringExtra(EXTRA_ARTIST).orEmpty().ifBlank { "Divyadristhi" }
                val live = intent?.getBooleanExtra(EXTRA_LIVE_STREAM, false) ?: false
                val startPosMs = (intent?.getLongExtra(EXTRA_START_POS_MS, 0L) ?: 0L).coerceAtLeast(0L)
                val autoPlay = intent?.getBooleanExtra(EXTRA_AUTO_PLAY, true) ?: true
                val durationSec = (intent?.getLongExtra(EXTRA_DURATION_SEC, 0L) ?: 0L).coerceAtLeast(0L)
                val userAgent = intent?.getStringExtra(EXTRA_USER_AGENT).orEmpty().ifBlank { USER_AGENT }
                val fallbackUrls = intent?.getStringArrayListExtra(EXTRA_FALLBACK_URLS).orEmpty()
                val fallbackAgents = intent?.getStringArrayListExtra(EXTRA_FALLBACK_USER_AGENTS).orEmpty()

                if (streamUrl.isBlank()) {
                    _playbackState.update { it.copy(errorMessage = "Audio stream URL is empty") }
                    return START_NOT_STICKY
                }

                val endpoints = ArrayDeque<CandidateEndpoint>()
                endpoints.add(CandidateEndpoint(streamUrl, userAgent))
                fallbackUrls.forEachIndexed { idx, fUrl ->
                    if (fUrl.isNotBlank() && fUrl != streamUrl) {
                        val fUa = fallbackAgents.getOrNull(idx).orEmpty().ifBlank { USER_AGENT }
                        endpoints.add(CandidateEndpoint(fUrl, fUa))
                    }
                }

                _playbackState.update { it.copy(isWebKeepAlive = false) }
                promoteForegroundSafe(title = title, artist = artist, isPlaying = autoPlay, isBuffering = true)
                prepareAndPlayWithFallbacks(
                    trackId = trackId,
                    endpoints = endpoints,
                    title = title,
                    artist = artist,
                    liveStream = live,
                    startPositionMs = startPosMs,
                    autoPlay = autoPlay,
                    durationMs = durationSec * 1000L
                )
                return START_NOT_STICKY
            }
            else -> {
                promoteForegroundSafe()
                return START_NOT_STICKY
            }
        }
    }

    private fun preloadNextInternal(
        trackId: String,
        streamUrl: String,
        durationMs: Long,
        userAgent: String
    ) {
        if (trackId == preloadedTrackId && streamUrl == preloadedStreamUrl && preloadedPlayer != null) {
            return
        }
        releasePreloadedPlayer()
        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            val cleanLocalPath = extractLocalFilePath(streamUrl)
            if (cleanLocalPath != null) {
                mp.setDataSource(cleanLocalPath)
            } else {
                mp.setDataSource(applicationContext, Uri.parse(streamUrl), mapOf("User-Agent" to userAgent))
            }
            mp.setOnPreparedListener {
                if (preloadedPlayer === mp) {
                    preloadedPrepared = true
                    val actual = runCatching { mp.duration.toLong() }.getOrDefault(durationMs)
                    preloadedDurationMs = if (actual > 0L) actual else durationMs
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                if (preloadedPlayer === mp) {
                    releasePreloadedPlayer()
                }
                true
            }
            preloadedPlayer = mp
            preloadedTrackId = trackId
            preloadedStreamUrl = streamUrl
            preloadedPrepared = false
            preloadedDurationMs = durationMs
            mp.prepareAsync()
        } catch (e: Exception) {
            Log.w(TAG, "Preload next skipped: ${e.message}")
            releasePreloadedPlayer()
        }
    }

    private fun prepareAndPlayWithFallbacks(
        trackId: String,
        endpoints: ArrayDeque<CandidateEndpoint>,
        title: String,
        artist: String,
        liveStream: Boolean,
        startPositionMs: Long,
        autoPlay: Boolean,
        durationMs: Long
    ) {
        cancelPrepareWatchdog()
        stopPositionTicker()
        attemptGeneration++
        currentTrackId = trackId
        currentTitle = title
        currentArtist = artist
        currentIsLive = liveStream
        pendingSeekMs = if (liveStream) 0L else startPositionMs
        pendingAutoPlay = autoPlay
        knownDurationMs = durationMs
        remainingFallbacks.clear()
        remainingFallbacks.addAll(endpoints)

        // Instant zero-buffer swap if this exact song was already pre-buffered in standby!
        val standby = preloadedPlayer
        if (standby != null && preloadedPrepared && preloadedTrackId == trackId && !liveStream) {
            val standbyUrl = preloadedStreamUrl
            val standbyDur = preloadedDurationMs.coerceAtLeast(durationMs)
            preloadedPlayer = null
            preloadedTrackId = ""
            preloadedStreamUrl = ""
            preloadedPrepared = false
            preloadedDurationMs = 0L

            releasePlayerOnly()
            mediaPlayer = standby
            isPrepared = true
            knownDurationMs = standbyDur
            attachActiveListeners(standby, attemptGeneration, title, artist, liveStream, standbyUrl)
            if (pendingSeekMs > 1_000L && (standbyDur <= 0L || pendingSeekMs < standbyDur - 1_500L)) {
                runCatching { seekPlayerCompat(standby, pendingSeekMs) }
            }
            onPlayerReadyInternal(standby, title, artist, liveStream, standbyDur, standbyUrl)
            return
        }

        // Not matching standby; clear stale standby so we don't hold unused sockets
        if (preloadedTrackId == trackId) {
            releasePreloadedPlayer()
        }

        val first = remainingFallbacks.removeFirstOrNull() ?: return
        startCandidateEndpoint(first, isBackupSwitch = false)
    }

    private fun startCandidateEndpoint(
        endpoint: CandidateEndpoint,
        isBackupSwitch: Boolean
    ) {
        cancelPrepareWatchdog()
        stopPositionTicker()
        releasePlayerOnly()
        isPrepared = false

        val gen = attemptGeneration
        val localFilePath = extractLocalFilePath(endpoint.url)
        val statusMsg = when {
            localFilePath != null -> "Playing offline..."
            isBackupSwitch -> "Switching to fast backup..."
            else -> "Connecting audio..."
        }
        _playbackState.update {
            it.copy(
                trackId = currentTrackId,
                streamUrl = endpoint.url,
                title = currentTitle,
                artist = currentArtist,
                liveStream = currentIsLive,
                isPrepared = false,
                isBuffering = true,
                bufferingStatus = statusMsg,
                isPlaying = false,
                positionMs = pendingSeekMs,
                durationMs = knownDurationMs,
                serviceRunning = true,
                errorMessage = null
            )
        }
        updateMediaSessionMetadata(
            title = currentTitle,
            artist = currentArtist,
            durationMs = if (currentIsLive) -1L else knownDurationMs
        )
        updateMediaSessionPlaybackState(playing = false, buffering = true, positionMs = pendingSeekMs)
        refreshNotification()

        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            if (localFilePath != null) {
                mp.setDataSource(localFilePath)
            } else {
                val headers = mapOf(
                    "User-Agent" to endpoint.userAgent.ifBlank { USER_AGENT },
                    "Accept" to "*/*"
                )
                mp.setDataSource(applicationContext, Uri.parse(endpoint.url), headers)
            }

            mp.setOnPreparedListener { preparedPlayer ->
                if (gen != attemptGeneration || mediaPlayer !== preparedPlayer) return@setOnPreparedListener
                cancelPrepareWatchdog()
                isPrepared = true
                val actualDur = if (currentIsLive) 0L else runCatching { preparedPlayer.duration.toLong() }
                    .getOrDefault(knownDurationMs)
                    .let { if (it > 0L) it else knownDurationMs }
                knownDurationMs = actualDur
                if (!currentIsLive && pendingSeekMs > 1_000L && (actualDur <= 0L || pendingSeekMs < actualDur - 1_500L)) {
                    seekPlayerCompat(preparedPlayer, pendingSeekMs)
                }
                onPlayerReadyInternal(preparedPlayer, currentTitle, currentArtist, currentIsLive, actualDur, endpoint.url)
            }

            attachActiveListeners(mp, gen, currentTitle, currentArtist, currentIsLive, endpoint.url)
            mediaPlayer = mp
            mainHandler.postDelayed(prepareWatchdog, PREPARE_WATCHDOG_MS)
            mp.prepareAsync()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start candidate ${endpoint.url}: ${e.message}")
            advanceToNextFallbackOrFail(reason = e.message ?: "init_error")
        }
    }

    private fun attachActiveListeners(
        mp: MediaPlayer,
        gen: Long,
        title: String,
        artist: String,
        liveStream: Boolean,
        streamUrl: String
    ) {
        mp.setOnInfoListener { _, what, _ ->
            if (gen != attemptGeneration) return@setOnInfoListener false
            when (what) {
                MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                    _playbackState.update { it.copy(isBuffering = true, bufferingStatus = "Buffering...") }
                    updateMediaSessionPlaybackState(
                        playing = _playbackState.value.isPlaying,
                        buffering = true,
                        positionMs = _playbackState.value.positionMs
                    )
                    refreshNotification()
                }
                MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                    _playbackState.update { it.copy(isBuffering = false, bufferingStatus = null) }
                    refreshNotification()
                }
            }
            false
        }

        mp.setOnCompletionListener {
            if (gen != attemptGeneration) return@setOnCompletionListener
            stopPositionTicker()
            releaseActiveLocks()
            _playbackState.update { it.copy(isPlaying = false, isBuffering = false, bufferingStatus = null) }
            updateMediaSessionPlaybackState(playing = false, buffering = false, positionMs = _playbackState.value.durationMs)
            refreshNotification()
            if (!liveStream) {
                onTrackCompleted?.invoke()
            }
        }

        mp.setOnErrorListener { _, what, extra ->
            if (gen != attemptGeneration) return@setOnErrorListener true
            Log.w(TAG, "MediaPlayer error what=$what extra=$extra for $streamUrl — trying silent backup")
            advanceToNextFallbackOrFail(reason = "what=$what extra=$extra")
            true
        }
    }

    private fun onPlayerReadyInternal(
        preparedPlayer: MediaPlayer,
        title: String,
        artist: String,
        liveStream: Boolean,
        actualDur: Long,
        streamUrl: String
    ) {
        if (pendingAutoPlay && requestAudioFocus()) {
            acquireActiveLocks()
            preparedPlayer.start()
            _playbackState.update {
                it.copy(
                    trackId = currentTrackId,
                    streamUrl = streamUrl,
                    title = title,
                    artist = artist,
                    liveStream = liveStream,
                    isPrepared = true,
                    isBuffering = false,
                    bufferingStatus = null,
                    isPlaying = true,
                    durationMs = actualDur,
                    positionMs = pendingSeekMs,
                    serviceRunning = true,
                    errorMessage = null
                )
            }
            updateMediaSessionMetadata(title = title, artist = artist, durationMs = if (liveStream) -1L else actualDur)
            updateMediaSessionPlaybackState(playing = true, buffering = false, positionMs = pendingSeekMs)
            startPositionTicker()
        } else {
            releaseActiveLocks()
            _playbackState.update {
                it.copy(
                    trackId = currentTrackId,
                    streamUrl = streamUrl,
                    title = title,
                    artist = artist,
                    liveStream = liveStream,
                    isPrepared = true,
                    isBuffering = false,
                    bufferingStatus = null,
                    isPlaying = false,
                    durationMs = actualDur,
                    positionMs = pendingSeekMs,
                    serviceRunning = true,
                    errorMessage = null
                )
            }
            updateMediaSessionPlaybackState(playing = false, buffering = false, positionMs = pendingSeekMs)
        }
        refreshNotification()
    }

    private fun advanceToNextFallbackOrFail(reason: String) {
        cancelPrepareWatchdog()
        stopPositionTicker()
        releasePlayerOnly()
        isPrepared = false

        val nextEndpoint = remainingFallbacks.removeFirstOrNull()
        if (nextEndpoint != null) {
            Log.i(TAG, "Silently switching to backup stream (${remainingFallbacks.size} remaining) after $reason")
            startCandidateEndpoint(nextEndpoint, isBackupSwitch = true)
            return
        }

        // All URLs in this bundle exhausted — let coordinator silently attempt a fresh uncached recovery first!
        releaseActiveLocks()
        val failedTrackId = currentTrackId
        val callback = onPlaybackExhausted
        if (callback != null && failedTrackId.isNotBlank()) {
            _playbackState.update {
                it.copy(
                    isPrepared = false,
                    isBuffering = true,
                    bufferingStatus = "Finding alternate stream...",
                    isPlaying = false,
                    errorMessage = null
                )
            }
            callback.invoke(failedTrackId)
            return
        }

        _playbackState.update {
            it.copy(
                isPrepared = false,
                isBuffering = false,
                bufferingStatus = null,
                isPlaying = false,
                errorMessage = "Audio stream temporarily unavailable. Try another song."
            )
        }
        updateMediaSessionPlaybackState(playing = false, buffering = false, positionMs = 0L)
        refreshNotification()
    }

    private fun pauseInternal() {
        pendingAutoPlay = false
        cancelPrepareWatchdog()
        stopPositionTicker()
        runCatching {
            if (isPrepared && mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
        releaseActiveLocks()
        val pos = if (currentIsLive) 0L else runCatching { mediaPlayer?.currentPosition?.toLong() }.getOrNull()
            ?: _playbackState.value.positionMs
        _playbackState.update {
            it.copy(isPlaying = false, isBuffering = false, bufferingStatus = null, positionMs = pos.coerceAtLeast(0L))
        }
        updateMediaSessionPlaybackState(playing = false, buffering = false, positionMs = pos)
        refreshNotification()
    }

    private fun resumeInternal() {
        pendingAutoPlay = true
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            if (requestAudioFocus()) {
                acquireActiveLocks()
                runCatching { mp.start() }
                val pos = if (currentIsLive) 0L else runCatching { mp.currentPosition.toLong() }.getOrDefault(_playbackState.value.positionMs)
                _playbackState.update {
                    it.copy(
                        isPlaying = true,
                        isBuffering = false,
                        bufferingStatus = null,
                        positionMs = pos.coerceAtLeast(0L),
                        errorMessage = null
                    )
                }
                updateMediaSessionPlaybackState(playing = true, buffering = false, positionMs = pos)
                startPositionTicker()
                refreshNotification()
            }
        }
    }

    private fun seekInternal(targetMs: Long) {
        if (currentIsLive) return
        pendingSeekMs = targetMs
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            runCatching { seekPlayerCompat(mp, targetMs) }
        }
        _playbackState.update { it.copy(positionMs = targetMs) }
        updateMediaSessionPlaybackState(playing = _playbackState.value.isPlaying, buffering = _playbackState.value.isBuffering, positionMs = targetMs)
    }

    private fun seekPlayerCompat(mp: MediaPlayer, positionMs: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            mp.seekTo(positionMs, MediaPlayer.SEEK_CLOSEST)
        } else {
            mp.seekTo(positionMs.toInt())
        }
    }

    private fun cancelPrepareWatchdog() {
        mainHandler.removeCallbacks(prepareWatchdog)
    }

    private fun startPositionTicker() {
        mainHandler.removeCallbacks(positionTicker)
        mainHandler.postDelayed(positionTicker, 1_000L)
    }

    private fun stopPositionTicker() {
        mainHandler.removeCallbacks(positionTicker)
    }

    private fun requestAudioFocus(): Boolean {
        val am = audioManager ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
            audioFocusRequest = req
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { runCatching { am.abandonAudioFocusRequest(it) } }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(audioFocusListener) }
        }
    }

    private fun extractLocalFilePath(url: String): String? {
        val trimmed = url.trim()
        return when {
            trimmed.startsWith("/") -> trimmed
            trimmed.startsWith("file://", ignoreCase = true) -> trimmed.removePrefix("file://")
            else -> null
        }
    }

    private fun acquireActiveLocks() {
        runCatching {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Bhindla:MusicTogetherWakeLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(4 * 60 * 60 * 1000L) // safety cap 4h
            }
        }
        // Only hold WifiLock when streaming over network; skip for 100% offline local files to save battery!
        if (extractLocalFilePath(_playbackState.value.streamUrl) != null) return
        runCatching {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm?.createWifiLock(mode, "Bhindla:MusicTogetherWifiLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }
    }

    private fun releaseActiveLocks() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
    }

    private fun initMediaSession() {
        mediaSession = MediaSession(this, "BhindlaMusicTogether").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    onTransportTogglePlayPause?.invoke() ?: resumeInternal()
                }

                override fun onPause() {
                    onTransportTogglePlayPause?.invoke() ?: pauseInternal()
                }

                override fun onSkipToNext() {
                    onTransportNext?.invoke()
                }

                override fun onSkipToPrevious() {
                    onTransportPrev?.invoke()
                }

                override fun onSeekTo(pos: Long) {
                    onTransportSeekTo?.invoke(pos) ?: seekInternal(pos)
                }

                override fun onStop() {
                    onTransportStop?.invoke()
                    shutdownPlaybackAndStop()
                }
            })
            isActive = true
        }
    }

    private fun updateMediaSessionMetadata(title: String, artist: String, durationMs: Long) {
        val meta = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs)
            .build()
        runCatching { mediaSession?.setMetadata(meta) }
    }

    private fun updateMediaSessionPlaybackState(playing: Boolean, buffering: Boolean, positionMs: Long) {
        val stateCode = when {
            buffering -> PlaybackState.STATE_BUFFERING
            playing -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_STOP
        val state = PlaybackState.Builder()
            .setActions(actions)
            .setState(stateCode, positionMs, if (playing) 1.0f else 0.0f)
            .build()
        runCatching { mediaSession?.setPlaybackState(state) }
    }

    private fun promoteForegroundSafe(
        title: String = _playbackState.value.title.ifBlank { "Music Together" },
        artist: String = _playbackState.value.artist.ifBlank { "Divyadristhi" },
        isPlaying: Boolean = _playbackState.value.isPlaying,
        isBuffering: Boolean = _playbackState.value.isBuffering
    ) {
        val notif = buildMediaNotification(title, artist, isPlaying, isBuffering)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notif)
            }
            _playbackState.update { it.copy(serviceRunning = true) }
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed: ${e.message}")
            _playbackState.update { it.copy(serviceRunning = false) }
        }
    }

    private fun refreshNotification() {
        val snap = _playbackState.value
        if (!snap.serviceRunning) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            nm.notify(
                NOTIFICATION_ID,
                buildMediaNotification(
                    title = snap.title.ifBlank { "Music Together" },
                    artist = snap.artist.ifBlank { "Divyadristhi" },
                    isPlaying = snap.isPlaying,
                    isBuffering = snap.isBuffering
                )
            )
        }
    }

    private fun buildMediaNotification(
        title: String,
        artist: String,
        isPlaying: Boolean,
        isBuffering: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_route", "watch_together_music")
        }
        val openPending = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun serviceAction(actionName: String, reqCode: Int): PendingIntent {
            val i = Intent(this, MusicTogetherForegroundService::class.java).apply { action = actionName }
            return PendingIntent.getService(
                this,
                reqCode,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val subtitle = when {
            isBuffering -> _playbackState.value.bufferingStatus ?: "Buffering audio • Low Data"
            isPlaying -> "$artist • 🎵 Synced (Screen-Off Ready)"
            else -> "$artist • Paused"
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openPending)
            .setOngoing(isPlaying || isBuffering)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_previous,
                    "Previous",
                    serviceAction(ACTION_PREV, NOTIFICATION_ID + 1)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                    if (isPlaying) "Pause" else "Play",
                    serviceAction(ACTION_TOGGLE_PLAY_PAUSE, NOTIFICATION_ID + 2)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_next,
                    "Next",
                    serviceAction(ACTION_NEXT, NOTIFICATION_ID + 3)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Stop",
                    serviceAction(ACTION_STOP, NOTIFICATION_ID + 4)
                ).build()
            )

        val style = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { style.setMediaSession(it) }
        builder.setStyle(style)

        return builder.build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Divyadristhi Music Together",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Lock-screen & background audio controls for Music Together"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(becomingNoisyReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(becomingNoisyReceiver, filter)
            }
            noisyReceiverRegistered = true
        }
    }

    private fun releasePlayerOnly() {
        isPrepared = false
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    private fun releasePreloadedPlayer() {
        preloadedPrepared = false
        preloadedTrackId = ""
        preloadedStreamUrl = ""
        preloadedDurationMs = 0L
        val mp = preloadedPlayer
        preloadedPlayer = null
        if (mp != null) {
            runCatching { mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    private fun shutdownPlaybackAndStop() {
        cancelPrepareWatchdog()
        stopPositionTicker()
        remainingFallbacks.clear()
        releasePlayerOnly()
        releasePreloadedPlayer()
        releaseActiveLocks()
        abandonAudioFocus()
        _playbackState.update {
            it.copy(
                isPrepared = false,
                isBuffering = false,
                bufferingStatus = null,
                isPlaying = false,
                serviceRunning = false
            )
        }
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onDestroy() {
        cancelPrepareWatchdog()
        stopPositionTicker()
        remainingFallbacks.clear()
        releasePlayerOnly()
        releasePreloadedPlayer()
        releaseActiveLocks()
        abandonAudioFocus()
        if (noisyReceiverRegistered) {
            runCatching { unregisterReceiver(becomingNoisyReceiver) }
            noisyReceiverRegistered = false
        }
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
        _playbackState.update {
            it.copy(
                isPrepared = false,
                isBuffering = false,
                bufferingStatus = null,
                isPlaying = false,
                serviceRunning = false
            )
        }
        super.onDestroy()
    }
}
