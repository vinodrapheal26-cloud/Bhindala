package com.example.music

import android.content.Context
import android.util.Log
import coil.Coil
import coil.request.ImageRequest
import com.example.data.local.CachedMusicPlaylistEntity
import com.example.data.local.DownloadedTrackEntity
import com.example.data.model.MusicPlaylistRecord
import com.example.data.model.MusicRoomRecord
import com.example.data.model.SharedSpace
import com.example.data.model.UserProfile
import com.example.data.repository.BhindlaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates real-time two-phone synchronized Music Together inside Divyadristhi:
 * - Instant optimistic playback start (0ms UI response, 1-2s audio start via parallel racing & cache).
 * - Automatic background pre-fetching of top search/playlist streams, album art, and next queue song.
 * - Silent automatic backup stream failover on any playback error.
 * - Real-time drift-compensated sync via Firestore `musicRooms` & screen-off foreground service.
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

    private val catalogClient = MusicCatalogClient()
    private val downloadManager = MusicDownloadManager(appContext)
    private val _state = MutableStateFlow(MusicTogetherUiState(currentUserId = currentUserId))
    val state: StateFlow<MusicTogetherUiState> = _state.asStateFlow()

    private val likedPlaylistDocId: String = "liked_$currentUserId"

    private var roomObserverJob: Job? = null
    private var playlistObserverJob: Job? = null
    private var localPlaylistJob: Job? = null
    private var downloadObserverJob: Job? = null
    private var searchJob: Job? = null
    private var suggestionJob: Job? = null
    private var homeLoadJob: Job? = null
    private var resolvePlayJob: Job? = null
    private var prefetchJob: Job? = null
    private var nextPreloadJob: Job? = null
    private var playlistImportJob: Job? = null

    private var activeRoomId: String = ""
    private var lastAppliedPlaybackVersion: Long = 0L
    private var currentLoadedTrackKey: String = ""
    private var initialCategoryLoaded: Boolean = false
    private var lastAutoRetriedTrackId: String = ""
    private var webCommandSeq: Long = 0L
    private var suppressWebPublishUntilMs: Long = 0L
    private var lastWebKeepAlivePushMs: Long = 0L
    private var lastWebPublishedKey: String = ""
    private var lastWebEndedVideoId: String = ""

    fun startObserving() {
        wireServiceTransportCallbacks()

        scope.launch {
            MusicTogetherForegroundService.playbackState.collect { snap ->
                _state.update { st ->
                    if (st.isWebPlayerMode && snap.isWebKeepAlive) {
                        st.copy(isBackgroundServiceActive = snap.serviceRunning)
                    } else if (st.isWebPlayerMode && !snap.serviceRunning) {
                        st.copy(isBackgroundServiceActive = false)
                    } else {
                        st.copy(
                            isPlaying = snap.isPlaying,
                            isBuffering = snap.isBuffering,
                            bufferingStatusText = snap.bufferingStatus,
                            currentPositionMs = if (snap.isPrepared || snap.isPlaying) snap.positionMs else st.currentPositionMs,
                            durationMs = if (snap.durationMs > 0L) snap.durationMs else st.durationMs,
                            isBackgroundServiceActive = snap.serviceRunning,
                            playbackError = snap.errorMessage
                        )
                    }
                }
            }
        }

        scope.launch {
            downloadManager.downloadingProgress.collect { progressMap ->
                _state.update { it.copy(downloadingProgress = progressMap) }
            }
        }

        startLocalLibraryObservers()
        startRoomObserver()
        startPlaylistObserver()
    }

    private fun wireServiceTransportCallbacks() {
        MusicTogetherForegroundService.onTransportTogglePlayPause = { togglePlayPause() }
        MusicTogetherForegroundService.onTransportNext = { skipNext() }
        MusicTogetherForegroundService.onTransportPrev = { skipPrevious() }
        MusicTogetherForegroundService.onTransportSeekTo = { posMs -> seekTo(posMs) }
        MusicTogetherForegroundService.onTransportStop = { stopSession() }
        MusicTogetherForegroundService.onTrackCompleted = { handleLocalTrackCompleted() }
        MusicTogetherForegroundService.onPlaybackExhausted = { failedTrackId ->
            handleStreamExhaustedRecovery(failedTrackId)
        }
    }

    fun setAppForeground(inForeground: Boolean) {
        val st = _state.value
        val keepMusicAlive = st.isPlaying || st.isBuffering || st.isBackgroundServiceActive || st.activeRoom?.status == "ACTIVE"
        if (inForeground) {
            startRoomObserver()
            startPlaylistObserver()
        } else {
            playlistObserverJob?.cancel()
            playlistObserverJob = null
            if (!keepMusicAlive) {
                roomObserverJob?.cancel()
                roomObserverJob = null
            }
        }
    }

    fun ensureCatalogLoaded() {
        val space = spaceProvider()
        _state.update { it.copy(isLinkedWithFriend = space != null && space.memberUids.size >= 2) }
        if (!initialCategoryLoaded && _state.value.homeTracks.isEmpty()) {
            initialCategoryLoaded = true
            selectCategory(_state.value.selectedCategory)
        }
    }

    fun selectCategory(category: MusicCategory) {
        _state.update {
            it.copy(
                selectedCategory = category,
                searchError = null,
                isLoadingHome = true
            )
        }
        homeLoadJob?.cancel()
        homeLoadJob = scope.launch {
            try {
                val dataSaver = _state.value.dataSaverEnabled
                val results = catalogClient.loadCategory(
                    category = category,
                    dataSaverEnabled = dataSaver,
                    onPartialResults = { partial ->
                        if (_state.value.selectedCategory == category && partial.isNotEmpty()) {
                            _state.update { it.copy(homeTracks = partial, isLoadingHome = false) }
                        }
                    }
                )
                _state.update {
                    it.copy(
                        homeTracks = results,
                        isLoadingHome = false,
                        searchError = if (results.isEmpty()) "Could not load songs right now. Check internet or try searching." else null
                    )
                }
                if (results.isNotEmpty()) {
                    schedulePrefetchForList(results)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoadingHome = false,
                        searchError = e.message ?: "Failed to load songs"
                    )
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
        val trimmed = query.trim()
        suggestionJob?.cancel()
        if (trimmed.isBlank()) {
            searchJob?.cancel()
            _state.update {
                it.copy(
                    searchSuggestions = emptyList(),
                    searchResults = emptyList(),
                    isSearching = false,
                    searchError = null
                )
            }
            return
        }

        if (trimmed.length >= 2) {
            suggestionJob = scope.launch {
                delay(150L)
                val suggestions = runCatching { catalogClient.fetchSearchSuggestions(trimmed) }.getOrDefault(emptyList())
                if (_state.value.searchQuery.trim() == trimmed) {
                    _state.update { it.copy(searchSuggestions = suggestions) }
                }
            }
            searchJob?.cancel()
            searchJob = scope.launch {
                delay(280L)
                executeSearchInternal(trimmed, saveToRecent = false)
            }
        }
    }

    fun searchMusic(queryOverride: String? = null) {
        val q = (queryOverride ?: _state.value.searchQuery).trim()
        suggestionJob?.cancel()
        if (q.isBlank()) {
            _state.update { it.copy(searchSuggestions = emptyList(), searchResults = emptyList(), isSearching = false) }
            return
        }
        _state.update { it.copy(searchQuery = q, searchSuggestions = emptyList()) }
        searchJob?.cancel()
        searchJob = scope.launch {
            executeSearchInternal(q, saveToRecent = true)
        }
    }

    private suspend fun executeSearchInternal(query: String, saveToRecent: Boolean) {
        _state.update { st ->
            val updatedRecent = if (saveToRecent) {
                (listOf(query) + st.recentSearches.filterNot { it.equals(query, ignoreCase = true) }).take(6)
            } else st.recentSearches
            st.copy(
                isSearching = true,
                searchError = null,
                recentSearches = updatedRecent
            )
        }
        try {
            val results = catalogClient.searchAllSources(
                rawQuery = query,
                dataSaverEnabled = _state.value.dataSaverEnabled,
                onPartialResults = { partial ->
                    if (_state.value.searchQuery.trim().equals(query, ignoreCase = true) && partial.isNotEmpty()) {
                        _state.update { it.copy(searchResults = partial) }
                    }
                }
            )
            if (_state.value.searchQuery.trim().equals(query, ignoreCase = true)) {
                _state.update {
                    it.copy(
                        searchResults = results,
                        isSearching = false,
                        searchError = if (results.isEmpty()) "No songs found for \"$query\". Try another song or singer name." else null
                    )
                }
                if (results.isNotEmpty()) {
                    schedulePrefetchForList(results)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isSearching = false,
                    searchError = e.message ?: "Search failed"
                )
            }
        }
    }

    /**
     * Silently pre-fetches top search/playlist audio streams AND album art in the background
     * so tapping any song plays near-instantly!
     */
    private fun schedulePrefetchForList(tracks: List<MusicTrack>) {
        // Warm Coil album art cache for top 8 tracks
        runCatching {
            val loader = Coil.imageLoader(appContext)
            tracks.take(8).forEach { tr ->
                if (tr.artworkUrl.startsWith("https://")) {
                    loader.enqueue(
                        ImageRequest.Builder(appContext)
                            .data(tr.artworkUrl)
                            .size(256)
                            .build()
                    )
                }
            }
        }

        // Pre-resolve audio streams for top 5 tracks in parallel
        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            runCatching {
                catalogClient.prefetchTracks(
                    tracks = tracks,
                    dataSaverEnabled = _state.value.dataSaverEnabled,
                    maxCount = 5
                )
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Background prefetch skipped: ${err.message}")
            }
        }
    }

    /**
     * Pre-resolves and pre-buffers the next track in the shared queue so skip/auto-advance is instant!
     */
    private fun scheduleNextQueuePreload(queue: List<MusicTrack>, currentIndex: Int, repeatMode: String) {
        val nextIdx = MusicSyncEngine.nextTrackIndex(currentIndex, queue.size, repeatMode) ?: return
        if (nextIdx == currentIndex) return
        val nextTrack = queue.getOrNull(nextIdx) ?: return
        if (nextTrack.liveStream) return

        nextPreloadJob?.cancel()
        nextPreloadJob = scope.launch {
            delay(1_200L) // Wait briefly so current song's initial buffer gets 100% bandwidth priority
            val res = resolveBundleOrOfflineLocal(nextTrack, _state.value.dataSaverEnabled)
            res.onSuccess { bundle ->
                MusicTogetherForegroundService.preloadNextTrack(appContext, bundle.track)
            }
        }
    }

    /**
     * Checks local offline downloads first (0ms start, 0 KB data, works in Airplane Mode!),
     * then falls back to high-speed parallel online resolution.
     */
    private suspend fun resolveBundleOrOfflineLocal(
        track: MusicTrack,
        dataSaverEnabled: Boolean,
        bypassCache: Boolean = false
    ): Result<ResolvedPlayableBundle> {
        val memHit = _state.value.downloadedTracks.firstOrNull { it.track.id == track.id }
        val localPath = memHit?.localFilePath
            ?: repository.getDownloadedTrack(track.id)?.localFilePath
        if (!localPath.isNullOrBlank() && downloadManager.hasValidLocalFile(localPath)) {
            val localTrack = track.copy(
                streamUrl = localPath,
                liveStream = false,
                resolvedUserAgent = ""
            )
            return Result.success(
                ResolvedPlayableBundle(
                    track = localTrack,
                    candidates = listOf(
                        PlayableAudioCandidate(
                            streamUrl = localPath,
                            userAgent = "",
                            bitrateKbps = track.bitrateKbps.coerceAtLeast(64),
                            liveStream = false,
                            sourceLabel = "Offline"
                        )
                    )
                )
            )
        }
        return catalogClient.resolvePlayableBundle(track, dataSaverEnabled, bypassCache)
    }

    fun playDirectAudioLink(rawUrl: String, customTitle: String) {
        val myName = profileProvider()?.displayName?.ifBlank { "Friend" } ?: "Friend"
        val ytVideoId = MusicSyncEngine.extractYouTubeVideoId(rawUrl)
        if (ytVideoId != null) {
            _state.update { it.copy(isBuffering = true, bufferingStatusText = "Loading track...", playbackError = null) }
            resolvePlayJob?.cancel()
            resolvePlayJob = scope.launch {
                val track = catalogClient.buildYouTubeTrackFromVideoId(
                    videoId = ytVideoId,
                    customTitle = customTitle,
                    addedByName = myName,
                    addedByUid = currentUserId
                )
                playTrackNow(track)
            }
            return
        }

        val validUrl = MusicSyncEngine.validateDirectAudioUrl(rawUrl)
        if (validUrl == null) {
            onFeedback("Please paste a valid https:// audio stream URL")
            return
        }
        val isAudiusWeb = validUrl.contains("audius.co/", ignoreCase = true)
        val guessedTitle = customTitle.trim().ifBlank {
            validUrl.substringAfterLast("/").substringBefore("?").ifBlank { "Shared Audio Stream" }
        }.take(160)
        val track = MusicTrack(
            id = "link_${validUrl.hashCode()}",
            title = guessedTitle,
            artist = if (isAudiusWeb) "Audius Link" else "Direct Audio Stream",
            streamUrl = validUrl,
            sourceType = if (isAudiusWeb) MusicSourceType.AUDIUS else MusicSourceType.DIRECT_URL,
            durationSec = 0L,
            bitrateKbps = if (_state.value.dataSaverEnabled) 64 else 128,
            liveStream = validUrl.endsWith(".m3u8", ignoreCase = true),
            addedByName = myName,
            addedByUid = currentUserId
        )
        playTrackNow(track)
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

    private suspend fun hasLocalOfflineFile(trackId: String): Boolean {
        val memHit = _state.value.downloadedTracks.firstOrNull { it.track.id == trackId }
        val localPath = memHit?.localFilePath
            ?: repository.getDownloadedTrack(trackId)?.localFilePath
        return !localPath.isNullOrBlank() && downloadManager.hasValidLocalFile(localPath)
    }

    private fun issueWebCommand(
        videoId: String = "",
        shouldPlay: Boolean = false,
        positionMs: Long = 0L,
        seekRequested: Boolean = false,
        stopOnly: Boolean = false
    ) {
        webCommandSeq++
        if (!stopOnly) {
            suppressWebPublishUntilMs = System.currentTimeMillis() + 2_400L
        }
        _state.update { st ->
            st.copy(
                webPlayerCommand = MusicWebPlaybackCommand(
                    commandId = webCommandSeq,
                    videoId = videoId,
                    shouldPlay = shouldPlay,
                    positionMs = positionMs.coerceAtLeast(0L),
                    seekRequested = seekRequested,
                    stopOnly = stopOnly
                )
            )
        }
    }

    private fun startWebYouTubePlayback(
        canonicalTrack: MusicTrack,
        videoId: String,
        startPosMs: Long,
        autoPlay: Boolean
    ) {
        currentLoadedTrackKey = MusicSyncEngine.canonicalStreamRef(canonicalTrack)
        lastWebEndedVideoId = ""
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
     * Receives real-time playback updates from the connected YouTube Music WebView (`music.youtube.com`)
     * so songs tapped directly inside YouTube Music sync live to the linked friend, update the docked
     * player & lock-screen notification, and auto-advance the shared queue.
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
            it.isNotBlank() && !it.equals("YouTube Music", ignoreCase = true)
        } ?: existingTrack?.title?.ifBlank { "YouTube Music" } ?: "YouTube Music"
        val cleanArtist = artist.trim().takeIf {
            it.isNotBlank() && !it.equals("YouTube Music", ignoreCase = true)
        } ?: existingTrack?.artist?.ifBlank { "YouTube Music" } ?: "YouTube Music"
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
            bitrateKbps = if (_state.value.dataSaverEnabled) 64 else 128,
            liveStream = false,
            addedByName = existingTrack?.addedByName?.ifBlank { myName } ?: myName,
            addedByUid = existingTrack?.addedByUid?.ifBlank { currentUserId } ?: currentUserId
        )

        val prevTrackId = _state.value.currentTrack?.id
        val prevPlaying = _state.value.isPlaying
        val trackChanged = prevTrackId != liveTrack.id
        currentLoadedTrackKey = canonicalRef

        val updatedQueue = _state.value.queue.toMutableList()
        var targetIdx = _state.value.queueIndex
        val existingIdx = updatedQueue.indexOfFirst { it.id == liveTrack.id }
        if (existingIdx >= 0) {
            updatedQueue[existingIdx] = liveTrack
            targetIdx = existingIdx
        } else if (trackChanged && (isPlaying || isMajorEvent)) {
            updatedQueue.add(0, liveTrack)
            if (updatedQueue.size > MusicSyncEngine.MAX_QUEUE_SIZE) {
                updatedQueue.removeAt(updatedQueue.lastIndex)
            }
            targetIdx = 0
        }

        _state.update { st ->
            st.copy(
                currentTrack = liveTrack,
                queue = if (updatedQueue.isNotEmpty()) updatedQueue else st.queue,
                queueIndex = targetIdx.coerceIn(0, (updatedQueue.size - 1).coerceAtLeast(0)),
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

        if (ended && lastWebEndedVideoId != videoId) {
            lastWebEndedVideoId = videoId
            if (_state.value.queue.size > 1 || _state.value.repeatMode == "ONE") {
                handleLocalTrackCompleted()
                return
            }
        } else if (!ended && isPlaying) {
            lastWebEndedVideoId = ""
        }

        // Sync user-driven YouTube Music changes in real time to friend's phone
        if (isMajorEvent && now >= suppressWebPublishUntilMs) {
            val pubKey = "$videoId|$isPlaying|${positionMs / 2_000L}"
            if (pubKey != lastWebPublishedKey) {
                lastWebPublishedKey = pubKey
                publishRoomState(
                    status = "ACTIVE",
                    track = liveTrack,
                    queue = updatedQueue.ifEmpty { listOf(liveTrack) },
                    queueIndex = targetIdx.coerceAtLeast(0),
                    playing = isPlaying,
                    positionMs = positionMs
                )
            }
        }
    }

    fun playTrackNow(track: MusicTrack) {
        val myName = profileProvider()?.displayName?.ifBlank { "Member" } ?: "Member"
        val canonicalRef = MusicSyncEngine.canonicalStreamRef(track)
        val taggedTrack = track.copy(
            streamUrl = canonicalRef,
            addedByName = track.addedByName.ifBlank { myName },
            addedByUid = track.addedByUid.ifBlank { currentUserId }
        )
        lastAutoRetriedTrackId = ""

        val ytVideoId = extractTrackYouTubeId(taggedTrack)

        // Optimistic 0ms UI update so the docked player appears IMMEDIATELY!
        _state.update {
            it.copy(
                currentTrack = taggedTrack,
                isBuffering = ytVideoId == null,
                bufferingStatusText = if (ytVideoId != null) "Opening on YouTube Music..." else "Connecting audio...",
                isPlaying = ytVideoId != null,
                currentPositionMs = 0L,
                durationMs = if (taggedTrack.durationSec > 0L) taggedTrack.durationSec * 1000L else 0L,
                playbackError = null
            )
        }

        resolvePlayJob?.cancel()
        resolvePlayJob = scope.launch {
            val isOfflineReady = hasLocalOfflineFile(taggedTrack.id)
            if (ytVideoId != null && !isOfflineReady) {
                val currentQueue = _state.value.queue.toMutableList()
                val existingIdx = currentQueue.indexOfFirst { it.id == taggedTrack.id }
                val targetIdx = if (existingIdx >= 0) {
                    currentQueue[existingIdx] = taggedTrack
                    existingIdx
                } else {
                    currentQueue.add(0, taggedTrack)
                    if (currentQueue.size > MusicSyncEngine.MAX_QUEUE_SIZE) {
                        currentQueue.removeAt(currentQueue.lastIndex)
                    }
                    0
                }
                startWebYouTubePlayback(
                    canonicalTrack = taggedTrack,
                    videoId = ytVideoId,
                    startPosMs = 0L,
                    autoPlay = true
                )
                publishRoomState(
                    status = "ACTIVE",
                    track = taggedTrack,
                    queue = currentQueue,
                    queueIndex = targetIdx,
                    playing = true,
                    positionMs = 0L
                )
                return@launch
            }

            // Offline local track or direct non-YouTube audio stream -> native MediaPlayer (pause WebView first!)
            issueWebCommand(stopOnly = true)
            val resolvedRes = try {
                resolveBundleOrOfflineLocal(taggedTrack, _state.value.dataSaverEnabled)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
            if (_state.value.currentTrack?.id != taggedTrack.id) return@launch
            val bundle = resolvedRes.getOrElse { err ->
                _state.update {
                    it.copy(
                        isBuffering = false,
                        bufferingStatusText = null,
                        playbackError = err.message ?: "Could not load stream"
                    )
                }
                onFeedback(err.message ?: "Unable to load this track right now")
                return@launch
            }
            val resolved = bundle.track
            val canonicalTrack = resolved.copy(
                streamUrl = MusicSyncEngine.canonicalStreamRef(taggedTrack),
                resolvedUserAgent = ""
            )
            val currentQueue = _state.value.queue.toMutableList()
            val existingIdx = currentQueue.indexOfFirst { it.id == canonicalTrack.id }
            val targetIdx = if (existingIdx >= 0) {
                currentQueue[existingIdx] = canonicalTrack
                existingIdx
            } else {
                currentQueue.add(0, canonicalTrack)
                if (currentQueue.size > MusicSyncEngine.MAX_QUEUE_SIZE) {
                    currentQueue.removeAt(currentQueue.lastIndex)
                }
                0
            }

            startLocalPlayback(
                canonicalTrack = canonicalTrack,
                bundle = bundle,
                startPosMs = 0L,
                autoPlay = true
            )
            publishRoomState(
                status = "ACTIVE",
                track = canonicalTrack,
                queue = currentQueue,
                queueIndex = targetIdx,
                playing = true,
                positionMs = 0L
            )
            scheduleNextQueuePreload(currentQueue, targetIdx, _state.value.repeatMode)
        }
    }

    fun addToQueue(track: MusicTrack) {
        val myName = profileProvider()?.displayName?.ifBlank { "Member" } ?: "Member"
        val tagged = track.copy(
            streamUrl = MusicSyncEngine.canonicalStreamRef(track),
            addedByName = myName,
            addedByUid = currentUserId
        )
        val currentQueue = _state.value.queue.toMutableList()
        if (currentQueue.any { it.id == tagged.id }) {
            onFeedback("Already in shared queue")
            return
        }
        if (currentQueue.size >= MusicSyncEngine.MAX_QUEUE_SIZE) {
            onFeedback("Queue is full (${MusicSyncEngine.MAX_QUEUE_SIZE} songs max)")
            return
        }
        currentQueue.add(tagged)
        val curTrack = _state.value.currentTrack
        if (curTrack == null) {
            playTrackNow(tagged)
            return
        }
        val curIdx = _state.value.queueIndex.coerceIn(0, currentQueue.lastIndex)
        _state.update { it.copy(queue = currentQueue) }
        publishRoomState(
            status = "ACTIVE",
            track = curTrack,
            queue = currentQueue,
            queueIndex = curIdx,
            playing = _state.value.isPlaying,
            positionMs = _state.value.currentPositionMs
        )
        scheduleNextQueuePreload(currentQueue, curIdx, _state.value.repeatMode)
        onFeedback("➕ Added \"${tagged.title.take(30)}\" to shared queue")
    }

    fun removeFromQueue(index: Int) {
        val currentQueue = _state.value.queue.toMutableList()
        if (index !in currentQueue.indices) return
        val wasCurrent = index == _state.value.queueIndex
        currentQueue.removeAt(index)
        if (currentQueue.isEmpty()) {
            stopSession()
            return
        }
        val newIndex = when {
            index < _state.value.queueIndex -> (_state.value.queueIndex - 1).coerceAtLeast(0)
            else -> _state.value.queueIndex.coerceIn(0, currentQueue.lastIndex)
        }
        val nextTrack = currentQueue[newIndex]
        if (wasCurrent) {
            playQueueIndex(newIndex, customQueue = currentQueue)
        } else {
            _state.update { it.copy(queue = currentQueue, queueIndex = newIndex) }
            publishRoomState(
                status = "ACTIVE",
                track = _state.value.currentTrack ?: nextTrack,
                queue = currentQueue,
                queueIndex = newIndex,
                playing = _state.value.isPlaying,
                positionMs = _state.value.currentPositionMs
            )
            scheduleNextQueuePreload(currentQueue, newIndex, _state.value.repeatMode)
        }
    }

    fun playQueueIndex(index: Int, customQueue: List<MusicTrack>? = null) {
        val q = customQueue ?: _state.value.queue
        if (index !in q.indices) return
        val chosen = q[index]
        lastAutoRetriedTrackId = ""
        val ytVideoId = extractTrackYouTubeId(chosen)

        // Optimistic 0ms UI update
        _state.update {
            it.copy(
                currentTrack = chosen,
                queue = q,
                queueIndex = index,
                isBuffering = ytVideoId == null,
                bufferingStatusText = if (ytVideoId != null) "Playing on YouTube Music..." else "Loading next song...",
                isPlaying = ytVideoId != null,
                currentPositionMs = 0L,
                durationMs = if (chosen.durationSec > 0L) chosen.durationSec * 1000L else 0L,
                playbackError = null
            )
        }

        resolvePlayJob?.cancel()
        resolvePlayJob = scope.launch {
            val isOfflineReady = hasLocalOfflineFile(chosen.id)
            if (ytVideoId != null && !isOfflineReady) {
                val canonicalTrack = chosen.copy(
                    streamUrl = MusicSyncEngine.canonicalStreamRef(chosen),
                    resolvedUserAgent = ""
                )
                val updatedQueue = q.toMutableList().apply { this[index] = canonicalTrack }
                startWebYouTubePlayback(
                    canonicalTrack = canonicalTrack,
                    videoId = ytVideoId,
                    startPosMs = 0L,
                    autoPlay = true
                )
                publishRoomState(
                    status = "ACTIVE",
                    track = canonicalTrack,
                    queue = updatedQueue,
                    queueIndex = index,
                    playing = true,
                    positionMs = 0L
                )
                return@launch
            }

            issueWebCommand(stopOnly = true)
            val resolvedRes = try {
                resolveBundleOrOfflineLocal(chosen, _state.value.dataSaverEnabled)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
            if (_state.value.currentTrack?.id != chosen.id) return@launch
            val bundle = resolvedRes.getOrElse { err ->
                _state.update {
                    it.copy(
                        isBuffering = false,
                        bufferingStatusText = null,
                        playbackError = err.message ?: "Could not load stream"
                    )
                }
                onFeedback(err.message ?: "Unable to load this track")
                return@launch
            }
            val resolved = bundle.track
            val canonicalTrack = resolved.copy(
                streamUrl = MusicSyncEngine.canonicalStreamRef(chosen),
                resolvedUserAgent = ""
            )
            val updatedQueue = q.toMutableList().apply { this[index] = canonicalTrack }
            startLocalPlayback(
                canonicalTrack = canonicalTrack,
                bundle = bundle,
                startPosMs = 0L,
                autoPlay = true
            )
            publishRoomState(
                status = "ACTIVE",
                track = canonicalTrack,
                queue = updatedQueue,
                queueIndex = index,
                playing = true,
                positionMs = 0L
            )
            scheduleNextQueuePreload(updatedQueue, index, _state.value.repeatMode)
        }
    }

    /**
     * Silent auto-recovery if all URLs in a cached/initial stream bundle failed in MediaPlayer:
     * invalidates cache for this track and resolves a fresh backup stream (once per track)
     * without showing an error dialog to the user!
     */
    private fun handleStreamExhaustedRecovery(failedTrackId: String) {
        val current = _state.value.currentTrack ?: return
        if (current.id != failedTrackId) return
        if (lastAutoRetriedTrackId == failedTrackId) {
            _state.update {
                it.copy(
                    isBuffering = false,
                    bufferingStatusText = null,
                    isPlaying = false,
                    playbackError = "Unable to stream this song right now. Try another song."
                )
            }
            return
        }
        lastAutoRetriedTrackId = failedTrackId
        val dataSaver = _state.value.dataSaverEnabled
        catalogClient.invalidateTrackCache(current, dataSaver)

        resolvePlayJob?.cancel()
        resolvePlayJob = scope.launch {
            val freshBundle = catalogClient.resolvePlayableBundle(current, dataSaver, bypassCache = true)
            freshBundle.onSuccess { bundle ->
                val targetPos = _state.value.currentPositionMs.coerceAtLeast(0L)
                startLocalPlayback(
                    canonicalTrack = current,
                    bundle = bundle,
                    startPosMs = targetPos,
                    autoPlay = true
                )
            }.onFailure {
                _state.update {
                    it.copy(
                        isBuffering = false,
                        bufferingStatusText = null,
                        isPlaying = false,
                        playbackError = "Unable to stream this song right now. Try another song."
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        val st = _state.value
        val track = st.currentTrack ?: st.queue.getOrNull(st.queueIndex) ?: return
        val nextPlaying = !st.isPlaying
        val posMs = if (track.liveStream) 0L else st.currentPositionMs
        val canonicalKey = MusicSyncEngine.canonicalStreamRef(track)
        val ytVideoId = extractTrackYouTubeId(track)

        if (st.isWebPlayerMode && ytVideoId != null) {
            _state.update { it.copy(isPlaying = nextPlaying) }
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
        } else if (nextPlaying) {
            if (currentLoadedTrackKey == canonicalKey && st.isBackgroundServiceActive && !st.isBuffering) {
                MusicTogetherForegroundService.sendResume(appContext)
            } else {
                resolveAndStartLocalPlayback(track = track, basePosMs = posMs, updatedAtEpochMs = 0L, autoPlay = true)
            }
        } else {
            MusicTogetherForegroundService.sendPause(appContext)
        }

        publishRoomState(
            status = "ACTIVE",
            track = track,
            queue = st.queue.ifEmpty { listOf(track) },
            queueIndex = st.queueIndex.coerceAtLeast(0),
            playing = nextPlaying,
            positionMs = posMs
        )
    }

    fun seekTo(positionMs: Long) {
        val st = _state.value
        val track = st.currentTrack ?: return
        if (track.liveStream) return
        val safePos = if (st.durationMs > 0L) positionMs.coerceIn(0L, st.durationMs) else positionMs.coerceAtLeast(0L)
        val ytVideoId = extractTrackYouTubeId(track)
        if (st.isWebPlayerMode && ytVideoId != null) {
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
        } else {
            MusicTogetherForegroundService.sendSeek(appContext, safePos)
        }
        _state.update { it.copy(currentPositionMs = safePos) }
        publishRoomState(
            status = "ACTIVE",
            track = track,
            queue = st.queue.ifEmpty { listOf(track) },
            queueIndex = st.queueIndex.coerceAtLeast(0),
            playing = st.isPlaying,
            positionMs = safePos
        )
    }

    fun skipNext() {
        val st = _state.value
        val nextIdx = MusicSyncEngine.nextTrackIndex(st.queueIndex, st.queue.size, st.repeatMode)
        if (nextIdx != null) {
            playQueueIndex(nextIdx)
        } else {
            onFeedback("End of shared queue")
        }
    }

    fun skipPrevious() {
        val st = _state.value
        val prevIdx = MusicSyncEngine.previousTrackIndex(
            currentIndex = st.queueIndex,
            currentPositionMs = st.currentPositionMs,
            queueSize = st.queue.size,
            repeatMode = st.repeatMode
        ) ?: return
        if (prevIdx == st.queueIndex && st.currentPositionMs > 4_000L) {
            seekTo(0L)
        } else {
            playQueueIndex(prevIdx)
        }
    }

    fun cycleRepeatMode() {
        val st = _state.value
        val nextMode = MusicSyncEngine.cycleRepeatMode(st.repeatMode)
        _state.update { it.copy(repeatMode = nextMode) }
        val track = st.currentTrack
        if (track != null) {
            publishRoomState(
                status = "ACTIVE",
                track = track,
                queue = st.queue.ifEmpty { listOf(track) },
                queueIndex = st.queueIndex.coerceAtLeast(0),
                playing = st.isPlaying,
                positionMs = st.currentPositionMs,
                repeatModeOverride = nextMode
            )
            scheduleNextQueuePreload(st.queue, st.queueIndex, nextMode)
        }
    }

    fun toggleDataSaver() {
        val st = _state.value
        val nextSaver = !st.dataSaverEnabled
        _state.update { it.copy(dataSaverEnabled = nextSaver) }
        val track = st.currentTrack
        if (track != null) {
            publishRoomState(
                status = "ACTIVE",
                track = track,
                queue = st.queue.ifEmpty { listOf(track) },
                queueIndex = st.queueIndex.coerceAtLeast(0),
                playing = st.isPlaying,
                positionMs = st.currentPositionMs,
                dataSaverOverride = nextSaver
            )
        }
        onFeedback(
            if (nextSaver) "⚡ Data Saver ON (Audio-only low bitrate • ~0.60 MB/min)"
            else "🎧 Standard HD Audio ON (~1.1 MB/min)"
        )
    }

    /**
     * Joins an already-active shared music session started by friend, resolving the stream locally
     * for this phone's network and syncing to their exact drift-compensated timestamp.
     */
    fun joinFriendActiveMusic() {
        val room = _state.value.activeRoom ?: return
        val track = MusicSyncEngine.extractTrackFromRoom(room) ?: return
        resolveAndStartLocalPlayback(
            track = track,
            basePosMs = room.positionMs,
            updatedAtEpochMs = room.positionUpdatedAtEpochMs,
            autoPlay = room.playing
        )
    }

    fun stopSession() {
        resolvePlayJob?.cancel()
        nextPreloadJob?.cancel()
        currentLoadedTrackKey = ""
        lastAutoRetriedTrackId = ""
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

    // --- LIKED SONGS, CUSTOM PLAYLISTS & OFFLINE DOWNLOADS ---

    fun toggleLikeTrack(track: MusicTrack) {
        val canonical = track.copy(
            streamUrl = MusicSyncEngine.canonicalStreamRef(track),
            resolvedUserAgent = ""
        )
        val currentLiked = _state.value.likedTracks.toMutableList()
        val alreadyLiked = currentLiked.any { it.id == canonical.id }
        if (alreadyLiked) {
            currentLiked.removeAll { it.id == canonical.id }
        } else {
            currentLiked.add(0, canonical)
            while (currentLiked.size > MusicSyncEngine.MAX_PLAYLIST_TRACKS) {
                currentLiked.removeAt(currentLiked.lastIndex)
            }
        }
        val updated = currentLiked.toList()
        _state.update { it.copy(likedTracks = updated) }
        onFeedback(
            if (alreadyLiked) "Removed from Liked Songs"
            else "💚 Saved to Liked Songs"
        )
        scope.launch {
            repository.upsertMusicPlaylist(
                playlistId = likedPlaylistDocId,
                playlistName = "Liked Songs",
                emoji = "💚",
                isLikedPlaylist = true,
                sharedWithFriend = false,
                tracksJson = MusicSyncEngine.encodePlaylistTracks(updated),
                trackCount = updated.size,
                profile = profileProvider(),
                space = null
            )
        }
    }

    fun createPlaylist(
        name: String,
        emoji: String,
        sharedWithFriend: Boolean,
        initialTrack: MusicTrack? = null
    ) {
        val cleanName = name.trim().take(80)
        if (cleanName.isBlank()) {
            onFeedback("Please enter a playlist name")
            return
        }
        val cleanEmoji = emoji.trim().ifBlank { "🎵" }.take(12)
        val space = spaceProvider()
        val canShare = sharedWithFriend && space != null && space.memberUids.isNotEmpty()
        val newId = repository.allocateMusicPlaylistId()
        val initialTracks = if (initialTrack != null) {
            listOf(
                initialTrack.copy(
                    streamUrl = MusicSyncEngine.canonicalStreamRef(initialTrack),
                    resolvedUserAgent = ""
                )
            )
        } else {
            emptyList()
        }
        val myName = profileProvider()?.displayName?.ifBlank { "You" } ?: "You"
        val optimistic = MusicPlaylist(
            id = newId,
            name = cleanName,
            emoji = cleanEmoji,
            tracks = initialTracks,
            isLikedPlaylist = false,
            isSharedWithFriend = canShare,
            ownerUid = currentUserId,
            ownerName = myName
        )
        _state.update { st ->
            st.copy(customPlaylists = listOf(optimistic) + st.customPlaylists.filterNot { it.id == newId })
        }
        onFeedback(
            if (initialTrack != null) "$cleanEmoji Created \"$cleanName\" & added song"
            else "$cleanEmoji Playlist \"$cleanName\" created"
        )
        scope.launch {
            repository.upsertMusicPlaylist(
                playlistId = newId,
                playlistName = cleanName,
                emoji = cleanEmoji,
                isLikedPlaylist = false,
                sharedWithFriend = canShare,
                tracksJson = MusicSyncEngine.encodePlaylistTracks(initialTracks),
                trackCount = initialTracks.size,
                profile = profileProvider(),
                space = space
            )
        }
    }

    fun clearPlaylistImportError() {
        _state.update { it.copy(playlistImportError = null) }
    }

    /**
     * Imports a public YouTube or YouTube Music playlist link/ID into a real custom Bhindla playlist
     * (saved offline-first to Room + synced to Firestore, optionally shared with linked friend).
     */
    fun importYouTubePlaylist(
        rawUrl: String,
        customNameOverride: String = "",
        emoji: String = "📺",
        sharedWithFriend: Boolean = true,
        onImported: (String) -> Unit = {}
    ) {
        val trimmedUrl = rawUrl.trim()
        if (trimmedUrl.isBlank()) {
            _state.update { it.copy(playlistImportError = "Please paste a YouTube playlist link first.") }
            return
        }
        val playlistId = MusicSyncEngine.extractYouTubePlaylistId(trimmedUrl)
        if (playlistId == null) {
            _state.update {
                it.copy(
                    playlistImportError = "Invalid YouTube playlist link. Paste a URL containing ?list=... or a YouTube playlist ID."
                )
            }
            return
        }

        _state.update { it.copy(isImportingPlaylist = true, playlistImportError = null) }
        playlistImportJob?.cancel()
        playlistImportJob = scope.launch {
            val result = catalogClient.fetchYouTubePlaylist(trimmedUrl)
            result.onFailure { err ->
                val msg = err.message ?: "Could not import this YouTube playlist. Make sure it is public or unlisted."
                _state.update { it.copy(isImportingPlaylist = false, playlistImportError = msg) }
                onFeedback(msg)
            }.onSuccess { imported ->
                val cleanName = customNameOverride.trim()
                    .ifBlank { imported.title.trim().ifBlank { "YouTube Playlist" } }
                    .take(80)
                val cleanEmoji = emoji.trim().ifBlank { "📺" }.take(12)
                val space = spaceProvider()
                val canShare = sharedWithFriend && space != null && space.memberUids.isNotEmpty()
                val newId = repository.allocateMusicPlaylistId()
                val myName = profileProvider()?.displayName?.ifBlank { "You" } ?: "You"

                val canonicalTracks = imported.tracks
                    .take(MusicSyncEngine.MAX_PLAYLIST_TRACKS)
                    .map { tr ->
                        tr.copy(
                            streamUrl = MusicSyncEngine.canonicalStreamRef(tr),
                            addedByName = myName,
                            addedByUid = currentUserId,
                            resolvedUserAgent = ""
                        )
                    }

                val optimistic = MusicPlaylist(
                    id = newId,
                    name = cleanName,
                    emoji = cleanEmoji,
                    tracks = canonicalTracks,
                    isLikedPlaylist = false,
                    isSharedWithFriend = canShare,
                    ownerUid = currentUserId,
                    ownerName = myName
                )

                _state.update { st ->
                    st.copy(
                        customPlaylists = listOf(optimistic) + st.customPlaylists.filterNot { it.id == newId },
                        isImportingPlaylist = false,
                        playlistImportError = null
                    )
                }

                // Persist offline-first to Room + Firestore so both friends can play immediately
                repository.upsertMusicPlaylist(
                    playlistId = newId,
                    playlistName = cleanName,
                    emoji = cleanEmoji,
                    isLikedPlaylist = false,
                    sharedWithFriend = canShare,
                    tracksJson = MusicSyncEngine.encodePlaylistTracks(canonicalTracks),
                    trackCount = canonicalTracks.size,
                    profile = profileProvider(),
                    space = space
                )

                // Pre-warm audio streams & artwork for top songs in the newly imported playlist
                schedulePrefetchForList(canonicalTracks)
                onFeedback("$cleanEmoji Imported \"$cleanName\" (${canonicalTracks.size} songs)")
                onImported(newId)
            }
        }
    }

    fun addTrackToPlaylist(playlistId: String, track: MusicTrack) {
        val target = _state.value.customPlaylists.firstOrNull { it.id == playlistId } ?: return
        val canonical = track.copy(
            streamUrl = MusicSyncEngine.canonicalStreamRef(track),
            resolvedUserAgent = ""
        )
        if (target.tracks.any { it.id == canonical.id }) {
            onFeedback("Already in \"${target.name}\"")
            return
        }
        if (target.tracks.size >= MusicSyncEngine.MAX_PLAYLIST_TRACKS) {
            onFeedback("Playlist limit reached (${MusicSyncEngine.MAX_PLAYLIST_TRACKS} songs)")
            return
        }
        val updatedTracks = listOf(canonical) + target.tracks
        val updatedPlaylist = target.copy(tracks = updatedTracks)
        _state.update { st ->
            st.copy(customPlaylists = st.customPlaylists.map { if (it.id == playlistId) updatedPlaylist else it })
        }
        onFeedback("${target.emoji} Added to \"${target.name}\"")
        scope.launch {
            repository.updateMusicPlaylistTracks(
                playlistId = playlistId,
                tracksJson = MusicSyncEngine.encodePlaylistTracks(updatedTracks),
                trackCount = updatedTracks.size
            )
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        if (playlistId == likedPlaylistDocId) {
            val updated = _state.value.likedTracks.filterNot { it.id == trackId }
            _state.update { it.copy(likedTracks = updated) }
            scope.launch {
                repository.upsertMusicPlaylist(
                    playlistId = likedPlaylistDocId,
                    playlistName = "Liked Songs",
                    emoji = "💚",
                    isLikedPlaylist = true,
                    sharedWithFriend = false,
                    tracksJson = MusicSyncEngine.encodePlaylistTracks(updated),
                    trackCount = updated.size,
                    profile = profileProvider(),
                    space = null
                )
            }
            return
        }
        val target = _state.value.customPlaylists.firstOrNull { it.id == playlistId } ?: return
        val updatedTracks = target.tracks.filterNot { it.id == trackId }
        val updatedPlaylist = target.copy(tracks = updatedTracks)
        _state.update { st ->
            st.copy(customPlaylists = st.customPlaylists.map { if (it.id == playlistId) updatedPlaylist else it })
        }
        scope.launch {
            repository.updateMusicPlaylistTracks(
                playlistId = playlistId,
                tracksJson = MusicSyncEngine.encodePlaylistTracks(updatedTracks),
                trackCount = updatedTracks.size
            )
        }
    }

    fun deletePlaylist(playlistId: String) {
        val target = _state.value.customPlaylists.firstOrNull { it.id == playlistId } ?: return
        if (target.isLikedPlaylist || target.ownerUid != currentUserId) {
            onFeedback("Only the playlist creator can delete it")
            return
        }
        _state.update { st ->
            st.copy(customPlaylists = st.customPlaylists.filterNot { it.id == playlistId })
        }
        onFeedback("Deleted playlist \"${target.name}\"")
        scope.launch {
            repository.deleteMusicPlaylist(playlistId)
        }
    }

    fun playPlaylist(tracks: List<MusicTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) {
            onFeedback("No songs in this playlist yet")
            return
        }
        val safeStart = startIndex.coerceIn(0, tracks.lastIndex)
        val (window, adjustedIndex) = if (tracks.size <= MusicSyncEngine.MAX_QUEUE_SIZE) {
            tracks to safeStart
        } else {
            val windowStart = if (safeStart < MusicSyncEngine.MAX_QUEUE_SIZE) {
                0
            } else {
                (safeStart - 5).coerceAtMost(tracks.size - MusicSyncEngine.MAX_QUEUE_SIZE).coerceAtLeast(0)
            }
            val sliced = tracks.subList(
                windowStart,
                (windowStart + MusicSyncEngine.MAX_QUEUE_SIZE).coerceAtMost(tracks.size)
            )
            sliced to (safeStart - windowStart)
        }
        val limited = window.map { tr ->
            tr.copy(streamUrl = MusicSyncEngine.canonicalStreamRef(tr), resolvedUserAgent = "")
        }
        playQueueIndex(adjustedIndex, customQueue = limited)
    }

    fun downloadTrack(track: MusicTrack) {
        if (track.liveStream) {
            onFeedback("Live radio streams can't be downloaded")
            return
        }
        if (_state.value.isTrackDownloaded(track.id)) {
            onFeedback("Already downloaded for offline listening")
            return
        }
        if (_state.value.downloadingProgress.containsKey(track.id)) {
            onFeedback("Downloading \"${track.title.take(28)}\"...")
            return
        }
        onFeedback("⬇️ Downloading \"${track.title.take(28)}\"...")
        scope.launch {
            val res = downloadManager.downloadTrack(
                track = track,
                userId = currentUserId,
                dataSaverEnabled = _state.value.dataSaverEnabled,
                catalogClient = catalogClient
            )
            res.onSuccess { entity ->
                repository.saveDownloadedTrack(entity)
                val mb = MusicDownloadManager.formatBytesReadable(entity.fileSizeBytes)
                onFeedback("✅ Downloaded \"${entity.title.take(26)}\" ($mb) • Offline Ready")
            }.onFailure { err ->
                onFeedback(err.message ?: "Download failed. Please try again.")
            }
        }
    }

    fun deleteDownloadedTrack(trackId: String) {
        val existing = _state.value.downloadedTracks.firstOrNull { it.track.id == trackId }
        scope.launch {
            if (existing != null) {
                downloadManager.deleteLocalAudioFile(existing.localFilePath)
            } else {
                repository.getDownloadedTrack(trackId)?.let {
                    downloadManager.deleteLocalAudioFile(it.localFilePath)
                }
            }
            repository.deleteDownloadedTrackMeta(trackId)
            onFeedback("Removed offline download")
        }
    }

    fun dispose() {
        roomObserverJob?.cancel()
        roomObserverJob = null
        playlistObserverJob?.cancel()
        playlistObserverJob = null
        localPlaylistJob?.cancel()
        localPlaylistJob = null
        downloadObserverJob?.cancel()
        downloadObserverJob = null
        searchJob?.cancel()
        suggestionJob?.cancel()
        homeLoadJob?.cancel()
        resolvePlayJob?.cancel()
        prefetchJob?.cancel()
        nextPreloadJob?.cancel()
        playlistImportJob?.cancel()
        MusicTogetherForegroundService.onTransportTogglePlayPause = null
        MusicTogetherForegroundService.onTransportNext = null
        MusicTogetherForegroundService.onTransportPrev = null
        MusicTogetherForegroundService.onTransportSeekTo = null
        MusicTogetherForegroundService.onTransportStop = null
        MusicTogetherForegroundService.onTrackCompleted = null
        MusicTogetherForegroundService.onPlaybackExhausted = null
        MusicTogetherForegroundService.stop(appContext)
    }

    private fun handleLocalTrackCompleted() {
        val st = _state.value
        val nextIdx = MusicSyncEngine.nextTrackIndex(st.queueIndex, st.queue.size, st.repeatMode)
        if (nextIdx != null) {
            playQueueIndex(nextIdx)
        } else {
            val track = st.currentTrack ?: return
            publishRoomState(
                status = "ACTIVE",
                track = track,
                queue = st.queue.ifEmpty { listOf(track) },
                queueIndex = st.queueIndex,
                playing = false,
                positionMs = 0L
            )
        }
    }

    private fun resolveAndStartLocalPlayback(
        track: MusicTrack,
        basePosMs: Long,
        updatedAtEpochMs: Long,
        autoPlay: Boolean
    ) {
        val canonicalTrack = track.copy(streamUrl = MusicSyncEngine.canonicalStreamRef(track), resolvedUserAgent = "")
        lastAutoRetriedTrackId = ""
        val ytVideoId = extractTrackYouTubeId(canonicalTrack)

        _state.update {
            it.copy(
                currentTrack = canonicalTrack,
                isBuffering = ytVideoId == null,
                bufferingStatusText = if (ytVideoId != null) "Syncing YouTube Music..." else "Syncing stream...",
                playbackError = null
            )
        }
        resolvePlayJob?.cancel()
        resolvePlayJob = scope.launch {
            val isOfflineReady = hasLocalOfflineFile(canonicalTrack.id)
            if (ytVideoId != null && !isOfflineReady) {
                val durMs = canonicalTrack.durationSec * 1000L
                val targetPos = if (updatedAtEpochMs > 0L) {
                    MusicSyncEngine.computeSyncedPositionMs(
                        basePositionMs = basePosMs,
                        updatedAtEpochMs = updatedAtEpochMs,
                        nowEpochMs = System.currentTimeMillis(),
                        isPlaying = autoPlay,
                        durationMs = durMs,
                        isLiveStream = false
                    )
                } else {
                    basePosMs.coerceAtLeast(0L)
                }
                startWebYouTubePlayback(
                    canonicalTrack = canonicalTrack,
                    videoId = ytVideoId,
                    startPosMs = targetPos,
                    autoPlay = autoPlay
                )
                return@launch
            }

            issueWebCommand(stopOnly = true)
            val resolvedRes = try {
                resolveBundleOrOfflineLocal(canonicalTrack, _state.value.dataSaverEnabled)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
            if (_state.value.currentTrack?.id != canonicalTrack.id) return@launch
            val bundle = resolvedRes.getOrElse { err ->
                _state.update {
                    it.copy(
                        isBuffering = false,
                        bufferingStatusText = null,
                        playbackError = err.message ?: "Could not resolve audio stream"
                    )
                }
                onFeedback(err.message ?: "Unable to load audio stream")
                return@launch
            }
            val resolved = bundle.track
            // Compute synced position AFTER stream resolution completes so resolution latency is compensated!
            val durMs = resolved.durationSec.coerceAtLeast(canonicalTrack.durationSec) * 1000L
            val targetPos = if (updatedAtEpochMs > 0L) {
                MusicSyncEngine.computeSyncedPositionMs(
                    basePositionMs = basePosMs,
                    updatedAtEpochMs = updatedAtEpochMs,
                    nowEpochMs = System.currentTimeMillis(),
                    isPlaying = autoPlay,
                    durationMs = durMs,
                    isLiveStream = resolved.liveStream
                )
            } else {
                basePosMs.coerceAtLeast(0L)
            }
            val updatedCanonical = canonicalTrack.copy(
                durationSec = if (resolved.durationSec > 0L) resolved.durationSec else canonicalTrack.durationSec,
                bitrateKbps = resolved.bitrateKbps,
                liveStream = resolved.liveStream
            )
            startLocalPlayback(
                canonicalTrack = updatedCanonical,
                bundle = bundle,
                startPosMs = targetPos,
                autoPlay = autoPlay
            )
            val st = _state.value
            scheduleNextQueuePreload(st.queue, st.queueIndex, st.repeatMode)
        }
    }

    private fun startLocalPlayback(
        canonicalTrack: MusicTrack,
        bundle: ResolvedPlayableBundle,
        startPosMs: Long,
        autoPlay: Boolean
    ) {
        val playableTrack = bundle.track
        currentLoadedTrackKey = MusicSyncEngine.canonicalStreamRef(canonicalTrack)
        _state.update {
            it.copy(
                currentTrack = canonicalTrack,
                isWebPlayerMode = false,
                durationMs = if (playableTrack.durationSec > 0L) playableTrack.durationSec * 1000L else it.durationMs,
                currentPositionMs = startPosMs,
                playbackError = null
            )
        }
        MusicTogetherForegroundService.playTrack(
            context = appContext,
            track = playableTrack,
            startPositionMs = startPosMs,
            autoPlay = autoPlay,
            fallbackCandidates = bundle.candidates.drop(1)
        )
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

    private fun startLocalLibraryObservers() {
        if (localPlaylistJob?.isActive != true) {
            localPlaylistJob = scope.launch {
                repository.observeLocalMusicPlaylists(currentUserId)
                    .catch { err ->
                        if (err is CancellationException) throw err
                        Log.w(TAG, "Local playlist observer error: ${err.message}")
                    }
                    .collect { entities ->
                        applyPlaylistEntities(entities)
                    }
            }
        }
        if (downloadObserverJob?.isActive != true) {
            downloadObserverJob = scope.launch {
                repository.observeDownloadedTracks(currentUserId)
                    .catch { err ->
                        if (err is CancellationException) throw err
                        Log.w(TAG, "Download observer error: ${err.message}")
                    }
                    .collect { rows ->
                        val valid = rows.mapNotNull { row ->
                            if (!downloadManager.hasValidLocalFile(row.localFilePath)) return@mapNotNull null
                            row.toUiDownloadedTrack()
                        }
                        _state.update { it.copy(downloadedTracks = valid) }
                    }
            }
        }
    }

    private fun startPlaylistObserver() {
        if (playlistObserverJob?.isActive == true) return
        playlistObserverJob = scope.launch {
            combine(
                repository.observeOwnMusicPlaylists(currentUserId),
                repository.observeSharedMusicPlaylists(currentUserId)
            ) { own, shared ->
                (own + shared).distinctBy { it.id }
            }.catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Firestore playlist observer error: ${err.message}")
            }.collect { records ->
                if (records.isNotEmpty()) {
                    repository.mirrorMusicPlaylistsToRoom(records)
                    applyPlaylistRecords(records)
                }
            }
        }
    }

    private fun applyPlaylistEntities(entities: List<CachedMusicPlaylistEntity>) {
        val likedEntity = entities.firstOrNull { it.id == likedPlaylistDocId || (it.isLikedPlaylist && it.userId == currentUserId) }
        val liked = likedEntity?.let { MusicSyncEngine.decodeQueue(it.tracksJson) } ?: _state.value.likedTracks
        val custom = entities
            .filter { !it.isLikedPlaylist }
            .map { ent ->
                MusicPlaylist(
                    id = ent.id,
                    name = ent.playlistName.ifBlank { "My Playlist" },
                    emoji = ent.emoji.ifBlank { "🎵" },
                    tracks = MusicSyncEngine.decodeQueue(ent.tracksJson),
                    isLikedPlaylist = false,
                    isSharedWithFriend = ent.sharingPermission == "SHARED",
                    ownerUid = ent.userId,
                    ownerName = ent.authorName
                )
            }
        _state.update { it.copy(likedTracks = liked, customPlaylists = custom) }
    }

    private fun applyPlaylistRecords(records: List<MusicPlaylistRecord>) {
        val likedRec = records.firstOrNull { it.id == likedPlaylistDocId || (it.isLikedPlaylist && it.userId == currentUserId) }
        val liked = likedRec?.let { MusicSyncEngine.decodeQueue(it.tracksJson) }
        val custom = records
            .filter { !it.isLikedPlaylist }
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            .map { rec ->
                MusicPlaylist(
                    id = rec.id,
                    name = rec.playlistName.ifBlank { "My Playlist" },
                    emoji = rec.emoji.ifBlank { "🎵" },
                    tracks = MusicSyncEngine.decodeQueue(rec.tracksJson),
                    isLikedPlaylist = false,
                    isSharedWithFriend = rec.sharingPermission == "SHARED",
                    ownerUid = rec.userId,
                    ownerName = rec.authorName
                )
            }
        _state.update { st ->
            st.copy(
                likedTracks = liked ?: st.likedTracks,
                customPlaylists = custom
            )
        }
    }

    private fun DownloadedTrackEntity.toUiDownloadedTrack(): DownloadedMusicTrack =
        DownloadedMusicTrack(
            track = MusicTrack(
                id = trackId,
                title = title,
                artist = artist,
                artworkUrl = artworkUrl,
                streamUrl = canonicalStreamRef,
                sourceType = MusicSourceType.fromCode(sourceType),
                durationSec = durationSec,
                bitrateKbps = bitrateKbps,
                liveStream = false
            ),
            localFilePath = localFilePath,
            fileSizeBytes = fileSizeBytes,
            downloadedAtMillis = downloadedAtMillis
        )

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

        val decodedQueue = MusicSyncEngine.decodeQueue(room.queueJson)
        val roomTrack = MusicSyncEngine.extractTrackFromRoom(room)
        val safeQueueIndex = room.queueIndex.toInt().coerceIn(0, (decodedQueue.size - 1).coerceAtLeast(0))

        _state.update { st ->
            st.copy(
                activeRoom = room,
                isLinkedWithFriend = isLinked,
                queue = if (decodedQueue.isNotEmpty()) decodedQueue else st.queue,
                queueIndex = safeQueueIndex,
                currentTrack = roomTrack ?: st.currentTrack,
                repeatMode = room.repeatMode.ifBlank { st.repeatMode },
                dataSaverEnabled = room.dataSaverEnabled,
                lastActionByName = room.updatedByName,
                lastActionByUid = room.updatedByUid
            )
        }

        // Ignore duplicate versions or our own echoes
        if (room.playbackVersion <= lastAppliedPlaybackVersion) return
        lastAppliedPlaybackVersion = room.playbackVersion
        if (room.updatedByUid == currentUserId) return

        // Remote friend changed playback state!
        if (room.status == "ENDED") {
            if (_state.value.isPlaying || _state.value.isBackgroundServiceActive || _state.value.isWebPlayerMode) {
                currentLoadedTrackKey = ""
                issueWebCommand(stopOnly = true)
                MusicTogetherForegroundService.stop(appContext)
                _state.update { it.copy(isPlaying = false, isWebPlayerMode = false, isBackgroundServiceActive = false) }
                onFeedback("🎵 ${room.updatedByName.ifBlank { "Friend" }} stopped Music Together")
            }
            return
        }

        if (roomTrack == null || roomTrack.streamUrl.isBlank()) return
        val now = System.currentTimeMillis()
        val durationMs = roomTrack.durationSec * 1000L
        val targetPos = MusicSyncEngine.computeSyncedPositionMs(
            basePositionMs = room.positionMs,
            updatedAtEpochMs = room.positionUpdatedAtEpochMs,
            nowEpochMs = now,
            isPlaying = room.playing,
            durationMs = durationMs,
            isLiveStream = roomTrack.liveStream
        )

        val canonicalKey = MusicSyncEngine.canonicalStreamRef(roomTrack)
        val isDifferentTrack = currentLoadedTrackKey != canonicalKey
        if (isDifferentTrack) {
            resolveAndStartLocalPlayback(
                track = roomTrack,
                basePosMs = room.positionMs,
                updatedAtEpochMs = room.positionUpdatedAtEpochMs,
                autoPlay = room.playing
            )
        } else if (_state.value.isWebPlayerMode) {
            val ytVideoId = extractTrackYouTubeId(roomTrack)
            if (ytVideoId != null) {
                val shouldSeek = !roomTrack.liveStream &&
                    MusicSyncEngine.shouldSeekForSync(_state.value.currentPositionMs, targetPos, false)
                _state.update {
                    it.copy(
                        isPlaying = room.playing,
                        currentPositionMs = if (shouldSeek) targetPos else it.currentPositionMs
                    )
                }
                issueWebCommand(
                    videoId = ytVideoId,
                    shouldPlay = room.playing,
                    positionMs = targetPos,
                    seekRequested = shouldSeek
                )
                MusicTogetherForegroundService.updateWebPlayerKeepAlive(
                    context = appContext,
                    trackId = roomTrack.id,
                    title = roomTrack.title,
                    artist = roomTrack.artist,
                    isPlaying = room.playing,
                    positionMs = targetPos,
                    durationMs = durationMs
                )
            }
        } else {
            val localSnap = MusicTogetherForegroundService.playbackState.value
            if (!roomTrack.liveStream && MusicSyncEngine.shouldSeekForSync(localSnap.positionMs, targetPos, false)) {
                MusicTogetherForegroundService.sendSeek(appContext, targetPos)
            }
            if (room.playing && !localSnap.isPlaying) {
                if (localSnap.serviceRunning) {
                    MusicTogetherForegroundService.sendResume(appContext)
                } else {
                    resolveAndStartLocalPlayback(
                        track = roomTrack,
                        basePosMs = room.positionMs,
                        updatedAtEpochMs = room.positionUpdatedAtEpochMs,
                        autoPlay = true
                    )
                }
            } else if (!room.playing && localSnap.isPlaying) {
                MusicTogetherForegroundService.sendPause(appContext)
            }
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
        queue: List<MusicTrack>,
        queueIndex: Int,
        playing: Boolean,
        positionMs: Long,
        repeatModeOverride: String? = null,
        dataSaverOverride: Boolean? = null
    ) {
        val profile = profileProvider()
        val space = spaceProvider()
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val nowEpoch = System.currentTimeMillis()
        val safeRepeat = repeatModeOverride ?: _state.value.repeatMode
        val safeDataSaver = dataSaverOverride ?: _state.value.dataSaverEnabled
        val nextVersion = maxOf(lastAppliedPlaybackVersion, _state.value.activeRoom?.playbackVersion ?: 0L) + 1L
        lastAppliedPlaybackVersion = nextVersion

        val canonicalStream = MusicSyncEngine.canonicalStreamRef(track)
        val encodedQueue = MusicSyncEngine.encodeQueue(queue)
        val canonicalTrack = track.copy(streamUrl = canonicalStream, resolvedUserAgent = "")
        _state.update {
            it.copy(
                currentTrack = canonicalTrack,
                queue = queue,
                queueIndex = queueIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
                repeatMode = safeRepeat,
                dataSaverEnabled = safeDataSaver,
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
                        "sourceType" to canonicalTrack.sourceType.code,
                        "bitrateKbps" to canonicalTrack.bitrateKbps.toLong().coerceIn(0L, 1024L),
                        "durationSec" to canonicalTrack.durationSec.coerceIn(0L, 86400L),
                        "liveStream" to canonicalTrack.liveStream,
                        "playing" to playing,
                        "positionMs" to positionMs.coerceIn(0L, 86400000L),
                        "positionUpdatedAtEpochMs" to nowEpoch,
                        "queueJson" to encodedQueue,
                        "queueIndex" to queueIndex.toLong().coerceIn(0L, 500L),
                        "repeatMode" to safeRepeat,
                        "dataSaverEnabled" to safeDataSaver,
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
                    sourceType = canonicalTrack.sourceType.code,
                    bitrateKbps = canonicalTrack.bitrateKbps.toLong(),
                    durationSec = canonicalTrack.durationSec,
                    liveStream = canonicalTrack.liveStream,
                    playing = playing,
                    positionMs = positionMs,
                    positionUpdatedAtEpochMs = nowEpoch,
                    queueJson = encodedQueue,
                    queueIndex = queueIndex.toLong(),
                    repeatMode = safeRepeat,
                    dataSaverEnabled = safeDataSaver,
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
