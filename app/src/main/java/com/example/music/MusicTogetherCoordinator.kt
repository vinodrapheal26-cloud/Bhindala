package com.example.music

import android.content.Context
import android.util.Log
import com.example.data.model.MusicRoomRecord
import com.example.data.model.SharedSpace
import com.example.data.model.UserProfile
import com.example.data.repository.BhindlaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates real-time two-phone synchronized YouTube & Music playback inside Divyadristhi:
 * - Connects directly to full YouTube (`https://m.youtube.com/`) via [YouTubeMusicWebHost].
 * - Supports all videos, songs, remixes, playlists with both Video view and Music Feel audio mode.
 * - Bidirectional real-time sync (video/song change, play, pause, seek, stop) via Firestore `musicRooms`.
 * - Screen-off & background-screen playback via [MusicTogetherForegroundService] mediaPlayback keep-alive.
 */
class MusicTogetherCoordinator(
    private val appContext: Context,
    private val repository: BhindlaRepository,
    private val currentUserId: String,
    private val scope: CoroutineScope,
    private val profileProvider: () -> UserProfile?,
    private val spaceProvider: () -> SharedSpace?,
    private val onFeedback: (String) -> Unit
) {
    companion object {
        private const val TAG = "MusicCoordinator"
    }

    private val _state = MutableStateFlow(MusicTogetherUiState(currentUserId = currentUserId))
    val state: StateFlow<MusicTogetherUiState> = _state.asStateFlow()

    private var roomObserverJob: Job? = null
    private var activeRoomId: String = ""
    private var lastAppliedPlaybackVersion: Long = 0L
    private var currentLoadedVideoId: String = ""
    private var webCommandSeq: Long = 0L
    private var suppressWebPublishUntilMs: Long = 0L
    private var lastWebKeepAlivePushMs: Long = 0L
    private var lastWebPublishedKey: String = ""
    private var isMusicScreenOpen: Boolean = false

    fun startObserving() {
        wireServiceTransportCallbacks()
        YouTubeMusicWebHost.onPlaybackEvent = { videoId, title, artist, artworkUrl, isPlaying, posMs, durMs, isMajor, ended ->
            onYouTubeMusicWebEvent(
                videoId = videoId,
                title = title,
                artist = artist,
                artworkUrl = artworkUrl,
                isPlaying = isPlaying,
                positionMs = posMs,
                durationMs = durMs,
                isMajorEvent = isMajor,
                ended = ended
            )
        }

        scope.launch {
            MusicTogetherForegroundService.playbackState.collect { snap ->
                _state.update { st ->
                    st.copy(isBackgroundServiceActive = snap.serviceRunning)
                }
            }
        }

        startRoomObserver()
    }

    private fun wireServiceTransportCallbacks() {
        MusicTogetherForegroundService.onTransportTogglePlayPause = { togglePlayPause() }
        MusicTogetherForegroundService.onTransportNext = { skipNext() }
        MusicTogetherForegroundService.onTransportPrev = { skipPrevious() }
        MusicTogetherForegroundService.onTransportSeekTo = { posMs -> seekTo(posMs) }
        MusicTogetherForegroundService.onTransportStop = { stopSession() }
        MusicTogetherForegroundService.onTrackCompleted = null
        MusicTogetherForegroundService.onPlaybackExhausted = null
    }

    fun setMusicScreenOpen(open: Boolean) {
        isMusicScreenOpen = open
        if (open) {
            refreshLinkedStatus()
            startRoomObserver()
        }
    }

    fun refreshLinkedStatus() {
        val space = spaceProvider()
        _state.update { it.copy(isLinkedWithFriend = space != null && space.memberUids.size >= 2) }
    }

    fun setAppForeground(inForeground: Boolean) {
        val st = _state.value
        val keepMusicAlive = st.isPlaying || st.isWebPlayerMode || st.isBackgroundServiceActive || st.activeRoom?.status == "ACTIVE"
        if (inForeground) {
            refreshLinkedStatus()
            startRoomObserver()
        } else if (!keepMusicAlive) {
            roomObserverJob?.cancel()
            roomObserverJob = null
        }
    }

    private fun extractTrackYouTubeId(track: MusicTrack): String? {
        MusicSyncEngine.extractYouTubeVideoId(track.streamUrl)?.let { return it }
        if (track.id.startsWith("yt_")) {
            val candidate = track.id.removePrefix("yt_")
            if (candidate.length == 11 && candidate.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
                return candidate
            }
        }
        return null
    }

    private fun issueWebCommand(
        videoId: String = "",
        shouldPlay: Boolean = false,
        positionMs: Long = 0L,
        seekRequested: Boolean = false,
        stopOnly: Boolean = false,
        skipDirection: Int = 0
    ) {
        webCommandSeq++
        if (!stopOnly && skipDirection == 0) {
            suppressWebPublishUntilMs = System.currentTimeMillis() + 2_400L
        }
        val cmd = MusicWebPlaybackCommand(
            commandId = webCommandSeq,
            videoId = videoId,
            shouldPlay = shouldPlay,
            positionMs = positionMs.coerceAtLeast(0L),
            seekRequested = seekRequested,
            stopOnly = stopOnly,
            skipDirection = skipDirection
        )
        _state.update { it.copy(webPlayerCommand = cmd) }
        YouTubeMusicWebHost.applyCommand(appContext, cmd)
    }

    private fun startWebYouTubePlayback(
        canonicalTrack: MusicTrack,
        videoId: String,
        startPosMs: Long,
        autoPlay: Boolean
    ) {
        currentLoadedVideoId = videoId
        val durMs = if (canonicalTrack.durationSec > 0L) canonicalTrack.durationSec * 1000L else 0L
        _state.update {
            it.copy(
                currentTrack = canonicalTrack,
                isWebPlayerMode = true,
                isPlaying = autoPlay,
                isBuffering = false,
                bufferingStatusText = null,
                currentPositionMs = startPosMs.coerceAtLeast(0L),
                durationMs = if (durMs > 0L) durMs else it.durationMs,
                playbackError = null
            )
        }
        issueWebCommand(
            videoId = videoId,
            shouldPlay = autoPlay,
            positionMs = startPosMs,
            seekRequested = startPosMs > 1_500L
        )
        MusicTogetherForegroundService.updateWebPlayerKeepAlive(
            context = appContext,
            trackId = canonicalTrack.id,
            title = canonicalTrack.title,
            artist = canonicalTrack.artist,
            isPlaying = autoPlay,
            positionMs = startPosMs,
            durationMs = durMs
        )
        lastWebKeepAlivePushMs = System.currentTimeMillis()
    }

    /**
     * Receives real-time playback updates from the connected YouTube WebView (`m.youtube.com`)
     * so videos and songs played sync live to the linked friend and keep the lock-screen
     * foreground service notification updated for screen-off and background-screen listening.
     */
    fun onYouTubeMusicWebEvent(
        videoId: String,
        title: String,
        artist: String,
        artworkUrl: String,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        isMajorEvent: Boolean,
        ended: Boolean
    ) {
        if (videoId.length != 11) return
        val myName = profileProvider()?.displayName?.ifBlank { "Member" } ?: "Member"
        val canonicalRef = "yt://$videoId"
        val existingTrack = _state.value.currentTrack?.takeIf {
            extractTrackYouTubeId(it) == videoId
        }
        val cleanTitle = title.trim().takeIf {
            it.isNotBlank() &&
                !it.equals("YouTube", ignoreCase = true) &&
                !it.equals("YouTube Music", ignoreCase = true)
        } ?: existingTrack?.title?.ifBlank { "YouTube Audio" } ?: "YouTube Audio"
        val cleanArtist = artist.trim().takeIf {
            it.isNotBlank() &&
                !it.equals("YouTube", ignoreCase = true) &&
                !it.equals("YouTube Music", ignoreCase = true)
        } ?: existingTrack?.artist?.ifBlank { "YouTube" } ?: "YouTube"
        val cleanArt = artworkUrl.trim().takeIf { it.startsWith("https://") }
            ?: existingTrack?.artworkUrl?.takeIf { it.startsWith("https://") }
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        val durSec = if (durationMs > 0L) (durationMs / 1000L) else (existingTrack?.durationSec ?: 0L)

        val liveTrack = MusicTrack(
            id = "yt_$videoId",
            title = cleanTitle,
            artist = cleanArtist,
            artworkUrl = cleanArt,
            streamUrl = canonicalRef,
            sourceType = MusicSourceType.YOUTUBE,
            durationSec = durSec,
            bitrateKbps = 128,
            liveStream = false,
            addedByName = existingTrack?.addedByName?.ifBlank { myName } ?: myName,
            addedByUid = existingTrack?.addedByUid?.ifBlank { currentUserId } ?: currentUserId
        )

        val prevTrackId = _state.value.currentTrack?.id
        val prevPlaying = _state.value.isPlaying
        val trackChanged = prevTrackId != liveTrack.id
        currentLoadedVideoId = videoId

        _state.update { st ->
            st.copy(
                currentTrack = liveTrack,
                queue = listOf(liveTrack),
                queueIndex = 0,
                isWebPlayerMode = true,
                isPlaying = isPlaying,
                isBuffering = false,
                bufferingStatusText = null,
                currentPositionMs = positionMs.coerceAtLeast(0L),
                durationMs = if (durationMs > 0L) durationMs else st.durationMs,
                playbackError = null
            )
        }

        val now = System.currentTimeMillis()
        val shouldPushService = trackChanged || prevPlaying != isPlaying || (now - lastWebKeepAlivePushMs) >= 4_000L
        if (shouldPushService && (isPlaying || _state.value.isBackgroundServiceActive)) {
            lastWebKeepAlivePushMs = now
            MusicTogetherForegroundService.updateWebPlayerKeepAlive(
                context = appContext,
                trackId = liveTrack.id,
                title = liveTrack.title,
                artist = liveTrack.artist,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs
            )
        }

        // Sync user-driven YouTube Music changes in real time to friend's phone
        if ((isMajorEvent || trackChanged) && !ended && now >= suppressWebPublishUntilMs) {
            val pubKey = "$videoId|$isPlaying|${positionMs / 2_000L}"
            if (pubKey != lastWebPublishedKey) {
                lastWebPublishedKey = pubKey
                publishRoomState(
                    status = "ACTIVE",
                    track = liveTrack,
                    playing = isPlaying,
                    positionMs = positionMs
                )
            }
        }
    }

    fun togglePlayPause() {
        val st = _state.value
        val track = st.currentTrack ?: return
        val ytVideoId = extractTrackYouTubeId(track) ?: return
        val nextPlaying = !st.isPlaying
        val posMs = st.currentPositionMs.coerceAtLeast(0L)

        _state.update { it.copy(isPlaying = nextPlaying, isWebPlayerMode = true) }
        issueWebCommand(
            videoId = ytVideoId,
            shouldPlay = nextPlaying,
            positionMs = posMs,
            seekRequested = false
        )
        MusicTogetherForegroundService.updateWebPlayerKeepAlive(
            context = appContext,
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            isPlaying = nextPlaying,
            positionMs = posMs,
            durationMs = st.durationMs
        )
        publishRoomState(
            status = "ACTIVE",
            track = track,
            playing = nextPlaying,
            positionMs = posMs
        )
    }

    fun seekTo(positionMs: Long) {
        val st = _state.value
        val track = st.currentTrack ?: return
        val ytVideoId = extractTrackYouTubeId(track) ?: return
        val safePos = if (st.durationMs > 0L) positionMs.coerceIn(0L, st.durationMs) else positionMs.coerceAtLeast(0L)

        _state.update { it.copy(currentPositionMs = safePos) }
        issueWebCommand(
            videoId = ytVideoId,
            shouldPlay = st.isPlaying,
            positionMs = safePos,
            seekRequested = true
        )
        MusicTogetherForegroundService.updateWebPlayerKeepAlive(
            context = appContext,
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            isPlaying = st.isPlaying,
            positionMs = safePos,
            durationMs = st.durationMs
        )
        publishRoomState(
            status = "ACTIVE",
            track = track,
            playing = st.isPlaying,
            positionMs = safePos
        )
    }

    fun skipNext() {
        if (!_state.value.isWebPlayerMode && _state.value.currentTrack == null) return
        issueWebCommand(skipDirection = +1)
    }

    fun skipPrevious() {
        if (!_state.value.isWebPlayerMode && _state.value.currentTrack == null) return
        issueWebCommand(skipDirection = -1)
    }

    fun searchYouTube(query: String) {
        YouTubeMusicWebHost.search(query)
    }

    /**
     * Joins an active YouTube session started by the linked friend at their exact live timestamp.
     */
    fun joinFriendActiveMusic() {
        val room = _state.value.activeRoom ?: return
        val track = MusicSyncEngine.extractTrackFromRoom(room) ?: return
        val videoId = extractTrackYouTubeId(track)
        if (videoId == null) {
            onFeedback("Ask your friend to play a song or video on YouTube")
            return
        }
        val durMs = track.durationSec * 1000L
        val targetPos = MusicSyncEngine.computeSyncedPositionMs(
            basePositionMs = room.positionMs,
            updatedAtEpochMs = room.positionUpdatedAtEpochMs,
            nowEpochMs = System.currentTimeMillis(),
            isPlaying = room.playing,
            durationMs = durMs,
            isLiveStream = false
        )
        val canonicalTrack = track.copy(
            id = "yt_$videoId",
            streamUrl = "yt://$videoId",
            sourceType = MusicSourceType.YOUTUBE,
            resolvedUserAgent = ""
        )
        startWebYouTubePlayback(
            canonicalTrack = canonicalTrack,
            videoId = videoId,
            startPosMs = targetPos,
            autoPlay = true
        )
    }

    fun stopSession() {
        currentLoadedVideoId = ""
        lastWebPublishedKey = ""
        issueWebCommand(stopOnly = true)
        MusicTogetherForegroundService.stop(appContext)

        val roomId = activeRoomId.ifBlank { _state.value.activeRoom?.id.orEmpty() }
        val nextVersion = maxOf(lastAppliedPlaybackVersion, _state.value.activeRoom?.playbackVersion ?: 0L) + 1L
        lastAppliedPlaybackVersion = nextVersion
        val myName = profileProvider()?.displayName?.ifBlank { "Member" } ?: "Member"

        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                bufferingStatusText = null,
                currentPositionMs = 0L,
                isBackgroundServiceActive = false,
                isWebPlayerMode = false,
                lastActionByName = myName,
                lastActionByUid = currentUserId
            )
        }

        if (roomId.isNotBlank()) {
            scope.launch {
                repository.updateMusicRoom(
                    roomId,
                    mapOf(
                        "status" to "ENDED",
                        "playing" to false,
                        "positionMs" to 0L,
                        "positionUpdatedAtEpochMs" to System.currentTimeMillis(),
                        "playbackVersion" to nextVersion,
                        "updatedByUid" to currentUserId,
                        "updatedByName" to myName
                    )
                )
            }
        }
    }

    fun dispose() {
        roomObserverJob?.cancel()
        roomObserverJob = null
        YouTubeMusicWebHost.onPlaybackEvent = null
        YouTubeMusicWebHost.destroy()
        MusicTogetherForegroundService.onTransportTogglePlayPause = null
        MusicTogetherForegroundService.onTransportNext = null
        MusicTogetherForegroundService.onTransportPrev = null
        MusicTogetherForegroundService.onTransportSeekTo = null
        MusicTogetherForegroundService.onTransportStop = null
        MusicTogetherForegroundService.onTrackCompleted = null
        MusicTogetherForegroundService.onPlaybackExhausted = null
        MusicTogetherForegroundService.stop(appContext)
    }

    private fun startRoomObserver() {
        if (roomObserverJob?.isActive == true) return
        roomObserverJob = scope.launch {
            combine(
                repository.observeOwnMusicRooms(currentUserId),
                repository.observeSharedMusicRooms(currentUserId)
            ) { own, shared ->
                val activeSpaceId = spaceProvider()?.id.orEmpty()
                (own + shared).distinctBy { it.id }
                    .filter { room ->
                        activeSpaceId.isBlank() ||
                            room.sharedSpaceId.isBlank() ||
                            room.sharedSpaceId == activeSpaceId
                    }
                    .sortedByDescending { it.updatedAt?.seconds ?: (System.currentTimeMillis() / 1000L) }
            }.catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Music room observer error: ${err.message}")
            }.collect { rooms ->
                val latest = rooms.firstOrNull { it.status == "ACTIVE" } ?: rooms.firstOrNull()
                applyRemoteRoomSnapshot(latest)
            }
        }
    }

    private fun applyRemoteRoomSnapshot(room: MusicRoomRecord?) {
        val space = spaceProvider()
        val isLinked = space != null && space.memberUids.size >= 2
        if (room == null) {
            _state.update { it.copy(activeRoom = null, isLinkedWithFriend = isLinked) }
            return
        }

        if (activeRoomId.isBlank() || room.status == "ACTIVE") {
            activeRoomId = room.id
        }

        val roomTrack = MusicSyncEngine.extractTrackFromRoom(room)
        val roomVideoId = roomTrack?.let { extractTrackYouTubeId(it) }
        val normalizedTrack = if (roomTrack != null && roomVideoId != null) {
            roomTrack.copy(
                id = "yt_$roomVideoId",
                streamUrl = "yt://$roomVideoId",
                sourceType = MusicSourceType.YOUTUBE,
                resolvedUserAgent = ""
            )
        } else {
            null
        }

        _state.update { st ->
            st.copy(
                activeRoom = room,
                isLinkedWithFriend = isLinked,
                currentTrack = normalizedTrack ?: st.currentTrack,
                lastActionByName = room.updatedByName,
                lastActionByUid = room.updatedByUid
            )
        }

        // Ignore duplicate versions or our own echoes
        if (room.playbackVersion <= lastAppliedPlaybackVersion) return
        lastAppliedPlaybackVersion = room.playbackVersion
        if (room.updatedByUid == currentUserId) return

        // Remote friend stopped playback
        if (room.status == "ENDED") {
            if (_state.value.isPlaying || _state.value.isBackgroundServiceActive || _state.value.isWebPlayerMode) {
                currentLoadedVideoId = ""
                issueWebCommand(stopOnly = true)
                MusicTogetherForegroundService.stop(appContext)
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isWebPlayerMode = false,
                        isBackgroundServiceActive = false
                    )
                }
                onFeedback("🎵 ${room.updatedByName.ifBlank { "Friend" }} stopped Music")
            }
            return
        }

        if (normalizedTrack == null || roomVideoId == null) return

        // Only auto-start audio if this phone is already inside YouTube Music or actively listening;
        // otherwise keep the Join Jam banner ready so audio doesn't start unexpectedly on other screens.
        val shouldAutoSyncLocally = isMusicScreenOpen || _state.value.isWebPlayerMode || _state.value.isPlaying
        if (!shouldAutoSyncLocally) return

        val now = System.currentTimeMillis()
        val durationMs = normalizedTrack.durationSec * 1000L
        val targetPos = MusicSyncEngine.computeSyncedPositionMs(
            basePositionMs = room.positionMs,
            updatedAtEpochMs = room.positionUpdatedAtEpochMs,
            nowEpochMs = now,
            isPlaying = room.playing,
            durationMs = durationMs,
            isLiveStream = false
        )

        val isDifferentTrack = currentLoadedVideoId != roomVideoId
        if (isDifferentTrack) {
            startWebYouTubePlayback(
                canonicalTrack = normalizedTrack,
                videoId = roomVideoId,
                startPosMs = targetPos,
                autoPlay = room.playing
            )
        } else {
            val shouldSeek = MusicSyncEngine.shouldSeekForSync(_state.value.currentPositionMs, targetPos, false)
            _state.update {
                it.copy(
                    isWebPlayerMode = true,
                    isPlaying = room.playing,
                    currentPositionMs = if (shouldSeek) targetPos else it.currentPositionMs
                )
            }
            issueWebCommand(
                videoId = roomVideoId,
                shouldPlay = room.playing,
                positionMs = targetPos,
                seekRequested = shouldSeek
            )
            MusicTogetherForegroundService.updateWebPlayerKeepAlive(
                context = appContext,
                trackId = normalizedTrack.id,
                title = normalizedTrack.title,
                artist = normalizedTrack.artist,
                isPlaying = room.playing,
                positionMs = targetPos,
                durationMs = durationMs
            )
        }
    }

    private fun canReuseRoom(existing: MusicRoomRecord?, space: SharedSpace?): Boolean {
        if (existing == null || existing.id.isBlank()) return false
        if (space == null) return existing.userId == currentUserId
        if (existing.sharedSpaceId != space.id) return false
        if (existing.sharingPermission != "SHARED") return false
        return space.memberUids.all { it in existing.sharedViewerUids }
    }

    private fun publishRoomState(
        status: String,
        track: MusicTrack,
        playing: Boolean,
        positionMs: Long
    ) {
        val profile = profileProvider()
        val space = spaceProvider()
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val nowEpoch = System.currentTimeMillis()
        val nextVersion = maxOf(lastAppliedPlaybackVersion, _state.value.activeRoom?.playbackVersion ?: 0L) + 1L
        lastAppliedPlaybackVersion = nextVersion

        val canonicalStream = MusicSyncEngine.canonicalStreamRef(track)
        val canonicalTrack = track.copy(streamUrl = canonicalStream, resolvedUserAgent = "")
        val encodedQueue = MusicSyncEngine.encodeQueue(listOf(canonicalTrack))
        _state.update {
            it.copy(
                currentTrack = canonicalTrack,
                queue = listOf(canonicalTrack),
                queueIndex = 0,
                lastActionByName = myName,
                lastActionByUid = currentUserId
            )
        }

        scope.launch {
            val reusable = _state.value.activeRoom?.takeIf { canReuseRoom(it, space) }
            if (reusable != null) {
                activeRoomId = reusable.id
                val res = repository.updateMusicRoom(
                    reusable.id,
                    mapOf(
                        "status" to status,
                        "currentTrackId" to canonicalTrack.id.take(160),
                        "currentTrackTitle" to canonicalTrack.title.take(200),
                        "currentTrackArtist" to canonicalTrack.artist.take(160),
                        "currentTrackArtworkUrl" to canonicalTrack.artworkUrl.take(600),
                        "currentStreamUrl" to canonicalStream.take(1000),
                        "sourceType" to MusicSourceType.YOUTUBE.code,
                        "bitrateKbps" to 128L,
                        "durationSec" to canonicalTrack.durationSec.coerceIn(0L, 86400L),
                        "liveStream" to false,
                        "playing" to playing,
                        "positionMs" to positionMs.coerceIn(0L, 86400000L),
                        "positionUpdatedAtEpochMs" to nowEpoch,
                        "queueJson" to encodedQueue,
                        "queueIndex" to 0L,
                        "repeatMode" to "ALL",
                        "dataSaverEnabled" to false,
                        "playbackVersion" to nextVersion,
                        "updatedByUid" to currentUserId,
                        "updatedByName" to myName
                    )
                )
                if (res.isFailure) {
                    Log.w(TAG, "updateMusicRoom failed: ${res.exceptionOrNull()?.message}")
                }
            } else {
                val freshId = repository.allocateMusicRoomId()
                activeRoomId = freshId
                val createRes = repository.createMusicRoom(
                    status = status,
                    currentTrackId = canonicalTrack.id,
                    currentTrackTitle = canonicalTrack.title,
                    currentTrackArtist = canonicalTrack.artist,
                    currentTrackArtworkUrl = canonicalTrack.artworkUrl,
                    currentStreamUrl = canonicalStream,
                    sourceType = MusicSourceType.YOUTUBE.code,
                    bitrateKbps = 128L,
                    durationSec = canonicalTrack.durationSec,
                    liveStream = false,
                    playing = playing,
                    positionMs = positionMs,
                    positionUpdatedAtEpochMs = nowEpoch,
                    queueJson = encodedQueue,
                    queueIndex = 0L,
                    repeatMode = "ALL",
                    dataSaverEnabled = false,
                    playbackVersion = nextVersion,
                    updatedByUid = currentUserId,
                    updatedByName = myName,
                    profile = profile,
                    space = space,
                    customDocId = freshId
                )
                createRes.onSuccess { activeRoomId = it }
                    .onFailure { Log.w(TAG, "createMusicRoom failed: ${it.message}") }
            }
        }
    }
}
