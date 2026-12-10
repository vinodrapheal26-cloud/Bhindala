package com.example.watch

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.model.SharedSpace
import com.example.data.model.UserProfile
import com.example.data.model.WatchIceCandidateRecord
import com.example.data.model.WatchRoomRecord
import com.example.data.repository.BhindlaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.VideoTrack
import java.util.UUID

data class WatchTogetherUiState(
    val activeRoom: WatchRoomRecord? = null,
    val callState: WebRtcCallState = WebRtcCallState.IDLE,
    val localRole: String = "", // "CALLER", "CALLEE", or ""
    val micEnabled: Boolean = false,
    val cameraEnabled: Boolean = false,
    val isFrontCamera: Boolean = true,
    val speakerEnabled: Boolean = true,
    val localScreenSharing: Boolean = false,
    val hasLocalFaceTrack: Boolean = false,
    val hasRemoteFaceTrack: Boolean = false,
    val hasRemoteScreenTrack: Boolean = false,
    val statusDetail: String = "",
    val lastError: String? = null
) {
    val isInCall: Boolean
        get() = callState == WebRtcCallState.CONNECTING || callState == WebRtcCallState.CONNECTED

    val isIncomingCallFromOther: Boolean
        get() {
            val room = activeRoom ?: return false
            return (room.status == "RINGING" || room.status == "ACTIVE") &&
                !isInCall &&
                room.offerSdp.isNotBlank()
        }
}

/**
 * Coordinates real-time Watch Together rooms, synchronized YouTube/Movie/Song playback,
 * Firestore WebRTC signaling (SDP Offer/Answer + Renegotiation + ICE candidates),
 * and Android 14+ MediaProjection screen sharing.
 */
class WatchTogetherCoordinator(
    private val appContext: Context,
    private val repository: BhindlaRepository,
    private val currentUserId: String,
    private val scope: CoroutineScope,
    private val profileProvider: () -> UserProfile?,
    private val spaceProvider: () -> SharedSpace?,
    private val onFeedback: (String) -> Unit
) {
    companion object {
        private const val TAG = "WatchCoordinator"
    }

    private val _state = MutableStateFlow(WatchTogetherUiState())
    val state: StateFlow<WatchTogetherUiState> = _state.asStateFlow()

    private val processedIceIds = LinkedHashSet<String>()
    private var activeRoomId: String = ""
    private var activeSessionId: String = ""
    private var lastAppliedOfferVersion: Long = 0L
    private var lastAppliedAnswerSdp: String = ""
    private var pendingModeOnOffer: String = "VIDEO_CALL"
    private var pendingMediaUrl: String = ""
    private var pendingMediaTitle: String = ""
    private var latestIceRecords: List<WatchIceCandidateRecord> = emptyList()

    private val webRtc: WatchWebRtcManager = WatchWebRtcManager(
        appContext = appContext,
        onLocalIceCandidate = { sdpMid, sdpMLineIndex, candidate ->
            publishLocalIceCandidate(sdpMid, sdpMLineIndex, candidate)
        },
        onLocalOfferReady = { sdp ->
            publishLocalOfferSdp(sdp)
        },
        onLocalAnswerReady = { sdp ->
            publishLocalAnswerSdp(sdp)
        },
        onScreenShareStoppedExternally = {
            scope.launch {
                val roomId = activeRoomId
                if (roomId.isNotBlank()) {
                    repository.updateWatchRoom(
                        roomId,
                        mapOf(
                            "screenSharingByUid" to "",
                            "mode" to if (_state.value.activeRoom?.mediaUrl.orEmpty().isNotBlank()) "MEDIA_SYNC" else "VIDEO_CALL"
                        )
                    )
                }
                onFeedback("Screen sharing stopped")
            }
        }
    )

    val localFaceTrack: StateFlow<VideoTrack?> = webRtc.localFaceTrack
    val remoteFaceTrack: StateFlow<VideoTrack?> = webRtc.remoteFaceTrack
    val localScreenTrack: StateFlow<VideoTrack?> = webRtc.localScreenTrack
    val remoteScreenTrack: StateFlow<VideoTrack?> = webRtc.remoteScreenTrack

    fun getEglContext(): EglBase.Context = webRtc.getEglContext()

    fun startObserving() {
        WatchTogetherForegroundService.onStopActionClicked = {
            stopPhoneScreenShare()
        }

        scope.launch {
            webRtc.snapshot.collect { snap ->
                _state.update {
                    it.copy(
                        callState = snap.callState,
                        micEnabled = snap.micEnabled,
                        cameraEnabled = snap.cameraEnabled,
                        isFrontCamera = snap.isFrontCamera,
                        speakerEnabled = snap.speakerEnabled,
                        localScreenSharing = snap.localScreenSharing,
                        hasLocalFaceTrack = snap.hasLocalFaceTrack,
                        hasRemoteFaceTrack = snap.hasRemoteFaceTrack,
                        hasRemoteScreenTrack = snap.hasRemoteScreenTrack,
                        statusDetail = snap.statusDetail
                    )
                }
            }
        }

        scope.launch {
            combine(
                repository.observeOwnWatchRooms(currentUserId),
                repository.observeSharedWatchRooms(currentUserId)
            ) { own, shared ->
                (own + shared).distinctBy { it.id }
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }.catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Watch room observer error: ${err.message}")
            }.collect { rooms ->
                val latest = rooms.firstOrNull { it.status != "ENDED" } ?: rooms.firstOrNull()
                handleRoomSnapshot(latest)
            }
        }

        scope.launch {
            combine(
                repository.observeOwnWatchIce(currentUserId),
                repository.observeSharedWatchIce(currentUserId)
            ) { own, shared ->
                (own + shared).distinctBy { it.id }
            }.catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Watch ICE observer error: ${err.message}")
            }.collect { candidates ->
                latestIceRecords = candidates
                processIncomingIceCandidates(candidates)
            }
        }
    }

    private fun handleRoomSnapshot(room: WatchRoomRecord?) {
        _state.update { it.copy(activeRoom = room) }
        if (room == null) return

        val st = _state.value
        val hasAnyActiveMedia = st.isInCall || st.localScreenSharing || st.micEnabled || st.cameraEnabled
        if (room.status == "ENDED" && hasAnyActiveMedia && (room.id == activeRoomId || activeRoomId.isBlank())) {
            webRtc.endCallAndReleaseMedia()
            resetLocalSignalingState()
            onFeedback("Divydristhi call cut • Mic & Camera OFF")
            return
        }

        // If remote side stopped screen sharing, clear stale remote screen track cleanly
        if (room.screenSharingByUid.isBlank() && st.hasRemoteScreenTrack) {
            webRtc.clearRemoteScreenTrack()
        }

        // Automatically switch audio routing to native stereo HD quality during YouTube watch-together
        webRtc.setMediaPlaybackQualityMode(room.mode == "MEDIA_SYNC" && st.isInCall)

        if (!st.isInCall) return
        if (room.id != activeRoomId || room.callSessionId != activeSessionId) return

        // Handle renegotiation offers (e.g., either side starts/stops phone screen share mid-call)
        val offerFromRemote = room.offerSdp.isNotBlank() &&
            room.offerVersion > lastAppliedOfferVersion &&
            room.hostUserId != currentUserId
        if (offerFromRemote) {
            lastAppliedOfferVersion = room.offerVersion
            lastAppliedAnswerSdp = ""
            webRtc.handleRemoteOfferAndCreateAnswer(room.offerSdp)
            return
        }

        // Handle answer SDP when we sent the latest offer
        val answerReady = room.answerSdp.isNotBlank() &&
            room.answerSdp != lastAppliedAnswerSdp &&
            room.hostUserId == currentUserId
        if (answerReady) {
            lastAppliedAnswerSdp = room.answerSdp
            webRtc.handleRemoteAnswer(room.answerSdp)
        }
    }

    private fun processIncomingIceCandidates(candidates: List<WatchIceCandidateRecord>) {
        val role = _state.value.localRole
        val sessionId = activeSessionId
        if (role.isBlank() || sessionId.isBlank()) return
        val wantedRemoteRole = if (role == "CALLER") "CALLEE" else "CALLER"

        candidates.forEach { rec ->
            if (rec.callSessionId == sessionId &&
                rec.senderRole == wantedRemoteRole &&
                rec.id.isNotBlank() &&
                !processedIceIds.contains(rec.id)
            ) {
                processedIceIds.add(rec.id)
                webRtc.addRemoteIceCandidate(
                    sdpMid = rec.sdpMid,
                    sdpMLineIndex = rec.sdpMLineIndex.toInt(),
                    candidateSdp = rec.candidate
                )
            }
        }
    }

    fun startWatchParty(
        mode: String = "VIDEO_CALL",
        mediaUrl: String = "",
        mediaTitle: String = "",
        enableVideo: Boolean = true
    ) {
        val sessionId = "sess_${UUID.randomUUID().toString().take(12)}"
        activeSessionId = sessionId
        activeRoomId = _state.value.activeRoom?.id.orEmpty()
        processedIceIds.clear()
        lastAppliedOfferVersion = 1L
        lastAppliedAnswerSdp = ""
        pendingModeOnOffer = mode
        pendingMediaUrl = mediaUrl.ifBlank { _state.value.activeRoom?.mediaUrl.orEmpty() }
        pendingMediaTitle = mediaTitle.ifBlank { _state.value.activeRoom?.mediaTitle.orEmpty() }

        _state.update { it.copy(localRole = "CALLER", lastError = null) }
        webRtc.startLocalMedia(enableVideo = enableVideo, enableAudio = true)
        webRtc.preparePeerConnection(isCaller = true)
        webRtc.createAndPublishOffer()
    }

    fun joinIncomingWatchParty(room: WatchRoomRecord, enableVideo: Boolean = true) {
        if (room.offerSdp.isBlank()) {
            startWatchParty(mode = room.mode, mediaUrl = room.mediaUrl, mediaTitle = room.mediaTitle, enableVideo = enableVideo)
            return
        }
        activeRoomId = room.id
        activeSessionId = room.callSessionId.ifBlank { "sess_${UUID.randomUUID().toString().take(12)}" }
        processedIceIds.clear()
        lastAppliedOfferVersion = room.offerVersion
        lastAppliedAnswerSdp = ""

        _state.update { it.copy(localRole = "CALLEE", lastError = null) }
        webRtc.startLocalMedia(enableVideo = enableVideo, enableAudio = true)
        webRtc.preparePeerConnection(isCaller = false)
        webRtc.handleRemoteOfferAndCreateAnswer(room.offerSdp)
        processIncomingIceCandidates(latestIceRecords)
    }

    fun startPhoneScreenShare(mediaProjectionData: Intent) {
        scope.launch {
            // Android 14+ requirement: foreground service with FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION MUST be active first
            WatchTogetherForegroundService.start(appContext)
            var waitedMs = 0
            while (!WatchTogetherForegroundService.isForegroundActive.value && waitedMs < 3_000) {
                delay(50L)
                waitedMs += 50
            }
            if (!WatchTogetherForegroundService.isForegroundActive.value) {
                _state.update { it.copy(lastError = "Could not start screen share notification service.") }
                onFeedback("Grant Notification permission to share your phone screen")
                return@launch
            }

            val alreadyInCall = _state.value.isInCall
            if (!alreadyInCall) {
                val sessionId = "sess_${UUID.randomUUID().toString().take(12)}"
                activeSessionId = sessionId
                activeRoomId = _state.value.activeRoom?.id.orEmpty()
                processedIceIds.clear()
                lastAppliedOfferVersion = 1L
                lastAppliedAnswerSdp = ""
                pendingModeOnOffer = "SCREEN_SHARE"
                pendingMediaUrl = _state.value.activeRoom?.mediaUrl.orEmpty()
                pendingMediaTitle = _state.value.activeRoom?.mediaTitle.orEmpty()

                _state.update { it.copy(localRole = "CALLER", lastError = null) }
                webRtc.startLocalMedia(enableVideo = true, enableAudio = true)
                webRtc.preparePeerConnection(isCaller = true)
                val ok = webRtc.startScreenShare(mediaProjectionData, triggerRenegotiation = false)
                if (!ok) {
                    WatchTogetherForegroundService.stop(appContext)
                    onFeedback("Unable to start phone screen capture")
                    return@launch
                }
                webRtc.createAndPublishOffer()
                onFeedback("📡 Sharing phone screen + Face Video Call live!")
            } else {
                pendingModeOnOffer = "SCREEN_SHARE"
                val ok = webRtc.startScreenShare(mediaProjectionData, triggerRenegotiation = true)
                if (ok) {
                    onFeedback("📡 Sharing your phone screen now!")
                } else {
                    WatchTogetherForegroundService.stop(appContext)
                    onFeedback("Unable to start phone screen capture")
                }
            }
        }
    }

    fun stopPhoneScreenShare() {
        val wasSharing = _state.value.localScreenSharing
        if (!wasSharing) {
            WatchTogetherForegroundService.stop(appContext)
            return
        }
        pendingModeOnOffer = if (_state.value.activeRoom?.mediaUrl.orEmpty().isNotBlank()) "MEDIA_SYNC" else "VIDEO_CALL"
        webRtc.stopScreenShare(renegotiate = _state.value.isInCall)
        scope.launch {
            val roomId = activeRoomId
            if (roomId.isNotBlank()) {
                repository.updateWatchRoom(
                    roomId,
                    mapOf(
                        "screenSharingByUid" to "",
                        "mode" to pendingModeOnOffer
                    )
                )
            }
        }
        onFeedback("Screen sharing stopped")
    }

    fun syncSharedMedia(
        mediaUrl: String,
        mediaTitle: String,
        playing: Boolean,
        positionSec: Long = 0L
    ) {
        val cleanUrl = mediaUrl.trim().take(1000)
        val cleanTitle = mediaTitle.trim().ifBlank { "Divydristhi" }.take(160)
        scope.launch {
            val existing = _state.value.activeRoom
            if (existing != null) {
                repository.updateWatchRoom(
                    existing.id,
                    mapOf(
                        "mediaUrl" to cleanUrl,
                        "mediaTitle" to cleanTitle,
                        "mediaPlaying" to playing,
                        "mediaPositionSec" to positionSec.coerceIn(0L, 86400L),
                        "mode" to if (_state.value.localScreenSharing) "SCREEN_SHARE" else "MEDIA_SYNC",
                        "status" to if (existing.status == "ENDED" || existing.status == "IDLE") "ACTIVE" else existing.status
                    )
                )
            } else {
                val profile = profileProvider()
                val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
                val res = repository.createWatchRoom(
                    status = "ACTIVE",
                    hostUserId = currentUserId,
                    hostName = myName,
                    guestUserId = "",
                    guestName = "",
                    mode = "MEDIA_SYNC",
                    screenSharingByUid = "",
                    mediaUrl = cleanUrl,
                    mediaTitle = cleanTitle,
                    mediaPlaying = playing,
                    mediaPositionSec = positionSec,
                    offerSdp = "",
                    answerSdp = "",
                    offerVersion = 0L,
                    callSessionId = activeSessionId.ifBlank { "media_${System.currentTimeMillis()}" },
                    profile = profile,
                    space = spaceProvider()
                )
                res.onSuccess { activeRoomId = it }
            }
        }
    }

    fun openYouTubeTogether(url: String = "https://m.youtube.com") {
        val cleanUrl = url.trim().ifBlank { "https://m.youtube.com" }
        webRtc.setMediaPlaybackQualityMode(true)
        syncSharedMedia(
            mediaUrl = cleanUrl,
            mediaTitle = "YouTube",
            playing = true,
            positionSec = 0L
        )
    }

    fun exitYouTubeTogether() {
        webRtc.setMediaPlaybackQualityMode(false)
        scope.launch {
            val roomId = activeRoomId.ifBlank { _state.value.activeRoom?.id.orEmpty() }
            if (roomId.isNotBlank()) {
                repository.updateWatchRoom(
                    roomId,
                    mapOf(
                        "mode" to if (_state.value.localScreenSharing) "SCREEN_SHARE" else "VIDEO_CALL",
                        "mediaPlaying" to false
                    )
                )
            }
        }
    }

    fun toggleMic() {
        if (!_state.value.isInCall) {
            onFeedback("Mic is OFF (no active call)")
            return
        }
        val on = webRtc.toggleMic()
        onFeedback(if (on) "🎙️ Mic ON" else "🔇 Mic Muted")
    }

    fun toggleCamera() {
        if (!_state.value.isInCall) {
            onFeedback("Camera is OFF (no active call)")
            return
        }
        val on = webRtc.toggleCamera()
        onFeedback(if (on) "📹 Camera ON" else "🚫 Camera OFF")
    }

    fun switchCamera() {
        if (!_state.value.isInCall || !_state.value.cameraEnabled) return
        webRtc.switchCamera()
    }

    fun toggleSpeaker() = webRtc.toggleSpeaker()

    fun declineIncomingCall(room: WatchRoomRecord) {
        webRtc.endCallAndReleaseMedia()
        resetLocalSignalingState()
        scope.launch {
            if (room.id.isNotBlank()) {
                repository.updateWatchRoom(
                    room.id,
                    mapOf(
                        "status" to "ENDED",
                        "screenSharingByUid" to "",
                        "offerSdp" to "",
                        "answerSdp" to ""
                    )
                )
            }
        }
        onFeedback("Call cut • Mic & Camera OFF")
    }

    fun endWatchParty() {
        val roomToEnd = activeRoomId.ifBlank { _state.value.activeRoom?.id.orEmpty() }
        val sessionToClean = activeSessionId
        webRtc.endCallAndReleaseMedia()
        resetLocalSignalingState()
        scope.launch {
            if (roomToEnd.isNotBlank()) {
                repository.updateWatchRoom(
                    roomToEnd,
                    mapOf(
                        "status" to "ENDED",
                        "screenSharingByUid" to "",
                        "offerSdp" to "",
                        "answerSdp" to ""
                    )
                )
            }
            if (sessionToClean.isNotBlank()) {
                latestIceRecords.filter { it.callSessionId == sessionToClean }.forEach { rec ->
                    repository.deleteWatchIceCandidate(rec.id)
                }
            }
        }
        onFeedback("Call cut • Mic, Camera & Screen OFF")
    }

    fun dispose() {
        WatchTogetherForegroundService.onStopActionClicked = null
        webRtc.disposeAll()
    }

    private fun publishLocalOfferSdp(sdp: String) {
        scope.launch {
            val profile = profileProvider()
            val space = spaceProvider()
            val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
            val existing = _state.value.activeRoom
            val sharingUid = if (webRtc.snapshot.value.localScreenSharing) currentUserId else ""

            if (existing != null) {
                val nextVersion = maxOf(existing.offerVersion + 1L, lastAppliedOfferVersion + 1L)
                lastAppliedOfferVersion = nextVersion
                lastAppliedAnswerSdp = ""
                activeRoomId = existing.id
                repository.updateWatchRoom(
                    existing.id,
                    mapOf(
                        "status" to if (existing.status == "ACTIVE" && existing.callSessionId == activeSessionId) "ACTIVE" else "RINGING",
                        "hostUserId" to currentUserId,
                        "hostName" to myName,
                        "mode" to pendingModeOnOffer,
                        "screenSharingByUid" to sharingUid,
                        "mediaUrl" to pendingMediaUrl.ifBlank { existing.mediaUrl },
                        "mediaTitle" to pendingMediaTitle.ifBlank { existing.mediaTitle },
                        "offerSdp" to sdp,
                        "answerSdp" to "",
                        "offerVersion" to nextVersion,
                        "callSessionId" to activeSessionId
                    )
                )
            } else {
                lastAppliedOfferVersion = 1L
                val res = repository.createWatchRoom(
                    status = "RINGING",
                    hostUserId = currentUserId,
                    hostName = myName,
                    guestUserId = "",
                    guestName = "",
                    mode = pendingModeOnOffer,
                    screenSharingByUid = sharingUid,
                    mediaUrl = pendingMediaUrl,
                    mediaTitle = pendingMediaTitle,
                    mediaPlaying = false,
                    mediaPositionSec = 0L,
                    offerSdp = sdp,
                    answerSdp = "",
                    offerVersion = 1L,
                    callSessionId = activeSessionId,
                    profile = profile,
                    space = space
                )
                res.onSuccess { newId ->
                    activeRoomId = newId
                }.onFailure { err ->
                    _state.update { it.copy(lastError = err.message ?: "Failed to create Watch Room") }
                }
            }
        }
    }

    private fun publishLocalAnswerSdp(sdp: String) {
        scope.launch {
            val roomId = activeRoomId.ifBlank { _state.value.activeRoom?.id.orEmpty() }
            if (roomId.isBlank()) return@launch
            val myName = profileProvider()?.displayName?.ifBlank { "Member" } ?: "Member"
            lastAppliedAnswerSdp = sdp
            repository.updateWatchRoom(
                roomId,
                mapOf(
                    "status" to "ACTIVE",
                    "guestUserId" to currentUserId,
                    "guestName" to myName,
                    "answerSdp" to sdp
                )
            )
        }
    }

    private fun publishLocalIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        scope.launch {
            val roomId = activeRoomId.ifBlank { _state.value.activeRoom?.id.orEmpty() }
            val sessionId = activeSessionId
            val role = _state.value.localRole
            if (roomId.isBlank() || sessionId.isBlank() || role.isBlank()) return@launch
            repository.addWatchIceCandidate(
                roomId = roomId,
                callSessionId = sessionId,
                senderRole = role,
                sdpMid = sdpMid,
                sdpMLineIndex = sdpMLineIndex,
                candidate = candidate,
                profile = profileProvider(),
                space = spaceProvider()
            )
        }
    }

    private fun resetLocalSignalingState() {
        activeSessionId = ""
        lastAppliedOfferVersion = 0L
        lastAppliedAnswerSdp = ""
        processedIceIds.clear()
        _state.update { it.copy(localRole = "", lastError = null) }
    }
}
