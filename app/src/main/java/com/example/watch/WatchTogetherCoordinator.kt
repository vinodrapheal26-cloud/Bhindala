package com.example.watch

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.alarm.NotificationHelper
import com.example.data.model.SharedSpace
import com.example.data.model.UserProfile
import com.example.data.model.WatchIceCandidateRecord
import com.example.data.model.WatchRoomRecord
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
import org.webrtc.EglBase
import org.webrtc.VideoTrack
import java.util.UUID

data class WatchTogetherUiState(
    val activeRoom: WatchRoomRecord? = null,
    val currentUserId: String = "",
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
    val isRingingIncoming: Boolean = false,
    val isRingingOutgoing: Boolean = false,
    val ringMuted: Boolean = false,
    val ringSettings: CallRingSettings = CallRingSettings(),
    val statusDetail: String = "",
    val lastError: String? = null
) {
    val isInCall: Boolean
        get() = callState == WebRtcCallState.CONNECTING ||
            callState == WebRtcCallState.CONNECTED ||
            callState == WebRtcCallState.FAILED

    val isIncomingCallFromOther: Boolean
        get() {
            val room = activeRoom ?: return false
            if (isInCall) return false
            if (room.offerSdp.isBlank()) return false
            if (currentUserId.isNotBlank() && room.hostUserId == currentUserId) return false
            val isFresh = room.updatedAt == null ||
                ((System.currentTimeMillis() / 1000L) - room.updatedAt.seconds) <= 600L
            return (room.status == "RINGING" || (room.status == "ACTIVE" && room.guestUserId.isBlank())) && isFresh
        }
}

private data class PendingLocalIce(
    val sessionId: String,
    val role: String,
    val sdpMid: String,
    val sdpMLineIndex: Int,
    val candidate: String
)

/**
 * Coordinates real-time Divyadrishti rooms, synchronized YouTube/Media playback,
 * reliable Firestore WebRTC signaling (SDP Offer/Answer + Renegotiation + queued ICE candidates),
 * Android 14+ MediaProjection screen sharing, and phone-call-style ringing/vibration.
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
        private const val RING_TIMEOUT_MS = 45_000L
    }

    private val ringtoneManager = CallRingtoneManager(appContext)
    private var roomObserverJob: Job? = null
    private var iceObserverJob: Job? = null
    private var ringTimeoutJob: Job? = null
    private var iceWatchdogJob: Job? = null
    private var iceRestartAttemptedForSession: String = ""
    private var isAppInForeground: Boolean = true

    private val _state = MutableStateFlow(
        WatchTogetherUiState(
            currentUserId = currentUserId,
            ringSettings = ringtoneManager.settings.value
        )
    )
    val state: StateFlow<WatchTogetherUiState> = _state.asStateFlow()

    private val processedIceIds = LinkedHashSet<String>()
    private val pendingLocalIceQueue = mutableListOf<PendingLocalIce>()
    private var activeRoomId: String = ""
    private var activeSessionId: String = ""
    private var roomSignalingPublished: Boolean = false
    private var lastAppliedOfferVersion: Long = 0L
    private var lastAppliedAnswerSdp: String = ""
    private var pendingModeOnOffer: String = "VIDEO_CALL"
    private var pendingMediaUrl: String = ""
    private var pendingMediaTitle: String = ""
    private var latestIceRecords: List<WatchIceCandidateRecord> = emptyList()
    private var lastNotifiedIncomingSessionId: String = ""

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
            combine(
                ringtoneManager.settings,
                ringtoneManager.isRingingIncoming,
                ringtoneManager.isRingingOutgoing,
                ringtoneManager.ringMutedForCurrentCall
            ) { settings, incoming, outgoing, muted ->
                Triple(settings, incoming to outgoing, muted)
            }.collect { (settings, ringingPair, muted) ->
                _state.update {
                    it.copy(
                        ringSettings = settings,
                        isRingingIncoming = ringingPair.first,
                        isRingingOutgoing = ringingPair.second,
                        ringMuted = muted
                    )
                }
            }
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
                if (snap.callState == WebRtcCallState.CONNECTED) {
                    cancelRingTimeout()
                    cancelIceWatchdog()
                    ringtoneManager.stopAll()
                    NotificationHelper.cancelIncomingCallNotification(appContext)
                    webRtc.reapplyCallAudioRouting()
                } else if (snap.callState == WebRtcCallState.IDLE) {
                    cancelRingTimeout()
                    cancelIceWatchdog()
                    stopIceObserver()
                    ringtoneManager.stopAll()
                    NotificationHelper.cancelIncomingCallNotification(appContext)
                    WatchTogetherForegroundService.stop(appContext)
                }
            }
        }

        startRoomObserver()
    }

    /**
     * Lifecycle-aware battery optimization:
     * Pause idle watch-room Firestore listeners when app is backgrounded and no call/ring is active.
     * ICE candidate listeners ONLY run while an active call is connecting/live.
     */
    fun setAppForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
        val st = _state.value
        if (inForeground) {
            startRoomObserver()
            if (st.isInCall) startIceObserver()
        } else {
            val keepCallAlive = st.isInCall || st.isRingingIncoming || st.isRingingOutgoing || st.localScreenSharing
            if (!keepCallAlive) {
                roomObserverJob?.cancel()
                roomObserverJob = null
                stopIceObserver()
                WatchTogetherForegroundService.stop(appContext)
            }
        }
    }

    /**
     * Called when user navigates away from WatchTogetherScreen.
     * Immediately cleans up unanswered outgoing rings, failed call states, camera/mic, and service.
     */
    fun onLeaveWatchScreen() {
        val st = _state.value
        stopTestRingtone()
        val isUnansweredOrFailed = (st.callState == WebRtcCallState.CONNECTING && st.localRole == "CALLER") ||
            st.callState == WebRtcCallState.FAILED ||
            st.isRingingOutgoing
        if (isUnansweredOrFailed) {
            endWatchParty()
        } else if (!st.isInCall && !st.localScreenSharing) {
            WatchTogetherForegroundService.stop(appContext)
            stopIceObserver()
        }
    }

    private fun startRoomObserver() {
        if (roomObserverJob?.isActive == true) return
        roomObserverJob = scope.launch {
            combine(
                repository.observeOwnWatchRooms(currentUserId),
                repository.observeSharedWatchRooms(currentUserId)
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
                Log.w(TAG, "Watch room observer error: ${err.message}")
            }.collect { rooms ->
                val latest = when {
                    activeRoomId.isNotBlank() && _state.value.isInCall ->
                        rooms.firstOrNull { it.id == activeRoomId }
                            ?: rooms.firstOrNull { it.status != "ENDED" }
                            ?: rooms.firstOrNull()
                    else ->
                        rooms.firstOrNull { it.status == "RINGING" && it.hostUserId != currentUserId && it.offerSdp.isNotBlank() }
                            ?: rooms.firstOrNull { it.status != "ENDED" }
                            ?: rooms.firstOrNull()
                }
                handleRoomSnapshot(latest)
            }
        }
    }

    private fun startIceObserver() {
        if (iceObserverJob?.isActive == true) return
        iceObserverJob = scope.launch {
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

    private fun stopIceObserver() {
        iceObserverJob?.cancel()
        iceObserverJob = null
        latestIceRecords = emptyList()
    }

    private fun startRingTimeout() {
        cancelRingTimeout()
        ringTimeoutJob = scope.launch {
            delay(RING_TIMEOUT_MS)
            val st = _state.value
            if (st.callState != WebRtcCallState.CONNECTED && (st.isInCall || st.isRingingOutgoing)) {
                Log.i(TAG, "Divyadrishti call ring timed out after ${RING_TIMEOUT_MS}ms — releasing media & service")
                endWatchParty()
                val isHindi = profileProvider()?.language == "hi"
                onFeedback(
                    if (isHindi) "कॉल का जवाब नहीं मिला — कैमरा और माइक बंद कर दिए गए"
                    else "No answer (45s timeout) — Camera, Mic & Call released"
                )
            }
        }
    }

    private fun cancelRingTimeout() {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = null
    }

    private fun startIceRestartWatchdog(sessionId: String) {
        if (sessionId.isBlank() || iceRestartAttemptedForSession == sessionId) return
        cancelIceWatchdog()
        iceWatchdogJob = scope.launch {
            delay(8_000L)
            val st = _state.value
            if (activeSessionId == sessionId &&
                st.localRole == "CALLER" &&
                st.callState == WebRtcCallState.CONNECTING &&
                iceRestartAttemptedForSession != sessionId
            ) {
                iceRestartAttemptedForSession = sessionId
                Log.i(TAG, "Call still CONNECTING 8s after answer — triggering automatic ICE restart")
                webRtc.reapplyCallAudioRouting()
                webRtc.createAndPublishOffer(iceRestart = true)
            }
        }
    }

    private fun cancelIceWatchdog() {
        iceWatchdogJob?.cancel()
        iceWatchdogJob = null
    }

    fun updateRingSettings(transform: (CallRingSettings) -> CallRingSettings) {
        ringtoneManager.updateSettings(transform)
    }

    fun muteCurrentRing() {
        ringtoneManager.muteCurrentRing()
        NotificationHelper.cancelIncomingCallNotification(appContext)
    }

    fun testRingtone() {
        ringtoneManager.testCurrentRingtone()
    }

    fun stopTestRingtone() {
        if (!_state.value.isIncomingCallFromOther && !_state.value.isRingingOutgoing) {
            ringtoneManager.stopAll()
        }
    }

    private fun handleRoomSnapshot(room: WatchRoomRecord?) {
        _state.update { it.copy(activeRoom = room, currentUserId = currentUserId) }
        val st = _state.value

        if (room == null) {
            if (!st.isInCall) {
                ringtoneManager.stopIncomingRing()
                NotificationHelper.cancelIncomingCallNotification(appContext)
            }
            return
        }

        // Manage phone-call-style incoming ring when friend is calling us
        if (st.isIncomingCallFromOther) {
            if (room.callSessionId != lastNotifiedIncomingSessionId) {
                lastNotifiedIncomingSessionId = room.callSessionId
                val caller = room.hostName.ifBlank { "Friend" }
                val isHindi = profileProvider()?.language == "hi"
                NotificationHelper.postIncomingCallNotification(appContext, caller, isHindi)
            }
            if (!ringtoneManager.ringMutedForCurrentCall.value) {
                ringtoneManager.startIncomingRing()
            }
        } else {
            ringtoneManager.stopIncomingRing()
            NotificationHelper.cancelIncomingCallNotification(appContext)
            if (room.status == "ENDED") {
                lastNotifiedIncomingSessionId = ""
            }
        }

        val hasAnyActiveMedia = st.isInCall || st.localScreenSharing || st.micEnabled || st.cameraEnabled
        val isEndedForCurrentSession = room.status == "ENDED" &&
            (room.id == activeRoomId || activeRoomId.isBlank()) &&
            (activeSessionId.isBlank() || (roomSignalingPublished && (room.callSessionId.isBlank() || room.callSessionId == activeSessionId)))
        if (isEndedForCurrentSession && hasAnyActiveMedia) {
            cancelRingTimeout()
            cancelIceWatchdog()
            stopIceObserver()
            ringtoneManager.stopAll()
            WatchTogetherForegroundService.stop(appContext)
            webRtc.endCallAndReleaseMedia()
            resetLocalSignalingState()
            onFeedback("Divydristhi call cut • Mic & Camera OFF")
            return
        }

        // Stop outgoing ringback the moment friend answers (status becomes ACTIVE or answerSdp arrives)
        if (st.localRole == "CALLER" && room.id == activeRoomId && room.callSessionId == activeSessionId) {
            if (room.status == "ACTIVE" || room.answerSdp.isNotBlank()) {
                cancelRingTimeout()
                ringtoneManager.stopOutgoingRingback()
                webRtc.reapplyCallAudioRouting()
            }
        }

        // If remote side stopped screen sharing, clear stale remote screen track cleanly
        if (room.screenSharingByUid.isBlank() && st.hasRemoteScreenTrack) {
            webRtc.clearRemoteScreenTrack()
        }

        // Automatically switch audio routing to native stereo HD quality during YouTube watch-together
        webRtc.setMediaPlaybackQualityMode(room.mode == "MEDIA_SYNC" && st.isInCall)

        if (!st.isInCall) return
        if (room.id != activeRoomId || room.callSessionId != activeSessionId) return

        // Handle renegotiation offers (e.g., either side starts/stops phone screen share mid-call or ICE restart)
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
            ringtoneManager.stopOutgoingRingback()
            webRtc.reapplyCallAudioRouting()
            webRtc.handleRemoteAnswer(room.answerSdp)
            processIncomingIceCandidates(latestIceRecords)
            startIceRestartWatchdog(activeSessionId)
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

    private fun canReuseRoom(existing: WatchRoomRecord?, space: SharedSpace?): Boolean {
        if (existing == null || space == null) return false
        if (existing.id.isBlank()) return false
        if (existing.sharedSpaceId != space.id) return false
        if (existing.sharingPermission != "SHARED") return false
        return space.memberUids.all { it in existing.sharedViewerUids }
    }

    fun startWatchParty(
        mode: String = "VIDEO_CALL",
        mediaUrl: String = "",
        mediaTitle: String = "",
        enableVideo: Boolean = true
    ) {
        val space = spaceProvider()
        if (space == null || space.memberUids.size < 2) {
            val isHindi = profileProvider()?.language == "hi"
            val msg = if (isHindi) {
                "पहले Settings या Daily Schedule से दोस्त का फ़ोन कनेक्ट करें, फिर कॉल करें।"
            } else {
                "Connect your friend's phone first (2/2 linked) before calling on Divyadristhi."
            }
            _state.update { it.copy(lastError = msg) }
            onFeedback(msg)
            return
        }

        val sessionId = "sess_${UUID.randomUUID().toString().take(12)}"
        val reusable = _state.value.activeRoom?.takeIf { canReuseRoom(it, space) }
        activeSessionId = sessionId
        activeRoomId = reusable?.id ?: repository.allocateWatchRoomId()
        roomSignalingPublished = false
        synchronized(pendingLocalIceQueue) { pendingLocalIceQueue.clear() }
        processedIceIds.clear()
        lastAppliedOfferVersion = (reusable?.offerVersion ?: 0L) + 1L
        lastAppliedAnswerSdp = ""
        pendingModeOnOffer = mode
        pendingMediaUrl = mediaUrl.ifBlank { reusable?.mediaUrl.orEmpty() }
        pendingMediaTitle = mediaTitle.ifBlank { reusable?.mediaTitle.orEmpty() }

        _state.update { it.copy(localRole = "CALLER", lastError = null) }
        startIceObserver()
        startRingTimeout()
        ringtoneManager.startOutgoingRingback()
        webRtc.startLocalMedia(enableVideo = enableVideo, enableAudio = true)
        webRtc.preparePeerConnection(isCaller = true)
        webRtc.createAndPublishOffer()
    }

    fun joinIncomingWatchParty(room: WatchRoomRecord, enableVideo: Boolean = true) {
        cancelRingTimeout()
        ringtoneManager.stopAll()
        NotificationHelper.cancelIncomingCallNotification(appContext)
        if (room.offerSdp.isBlank()) {
            startWatchParty(mode = room.mode, mediaUrl = room.mediaUrl, mediaTitle = room.mediaTitle, enableVideo = enableVideo)
            return
        }
        activeRoomId = room.id
        activeSessionId = room.callSessionId.ifBlank { "sess_${UUID.randomUUID().toString().take(12)}" }
        roomSignalingPublished = true
        synchronized(pendingLocalIceQueue) { pendingLocalIceQueue.clear() }
        processedIceIds.clear()
        lastAppliedOfferVersion = room.offerVersion
        lastAppliedAnswerSdp = ""

        _state.update { it.copy(localRole = "CALLEE", lastError = null) }
        startIceObserver()
        webRtc.startLocalMedia(enableVideo = enableVideo, enableAudio = true)
        webRtc.preparePeerConnection(isCaller = false)
        webRtc.handleRemoteOfferAndCreateAnswer(room.offerSdp)
        processIncomingIceCandidates(latestIceRecords)
    }

    fun reconnectActiveCall() {
        val st = _state.value
        if (!st.isInCall) return
        if (st.localRole == "CALLER") {
            webRtc.createAndPublishOffer(iceRestart = true)
            onFeedback("Reconnecting Divyadristhi call...")
        } else {
            val room = st.activeRoom
            if (room != null && room.offerSdp.isNotBlank() && room.hostUserId != currentUserId) {
                joinIncomingWatchParty(room, enableVideo = st.cameraEnabled)
                onFeedback("Reconnecting Divyadristhi call...")
            } else {
                startWatchParty(enableVideo = st.cameraEnabled)
            }
        }
    }

    fun startPhoneScreenShare(mediaProjectionData: Intent) {
        scope.launch {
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
                val space = spaceProvider()
                val reusable = _state.value.activeRoom?.takeIf { canReuseRoom(it, space) }
                val sessionId = "sess_${UUID.randomUUID().toString().take(12)}"
                activeSessionId = sessionId
                activeRoomId = reusable?.id ?: repository.allocateWatchRoomId()
                roomSignalingPublished = false
                synchronized(pendingLocalIceQueue) { pendingLocalIceQueue.clear() }
                processedIceIds.clear()
                lastAppliedOfferVersion = (reusable?.offerVersion ?: 0L) + 1L
                lastAppliedAnswerSdp = ""
                pendingModeOnOffer = "SCREEN_SHARE"
                pendingMediaUrl = reusable?.mediaUrl.orEmpty()
                pendingMediaTitle = reusable?.mediaTitle.orEmpty()

                _state.update { it.copy(localRole = "CALLER", lastError = null) }
                startIceObserver()
                startRingTimeout()
                ringtoneManager.startOutgoingRingback()
                webRtc.startLocalMedia(enableVideo = true, enableAudio = true)
                webRtc.preparePeerConnection(isCaller = true)
                val ok = webRtc.startScreenShare(mediaProjectionData, triggerRenegotiation = false)
                if (!ok) {
                    cancelRingTimeout()
                    stopIceObserver()
                    ringtoneManager.stopAll()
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
            val space = spaceProvider()
            val existing = _state.value.activeRoom?.takeIf { canReuseRoom(it, space) || it.id == activeRoomId }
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
                    space = space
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
        cancelRingTimeout()
        stopIceObserver()
        ringtoneManager.stopAll()
        NotificationHelper.cancelIncomingCallNotification(appContext)
        WatchTogetherForegroundService.stop(appContext)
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
        cancelRingTimeout()
        ringtoneManager.stopAll()
        NotificationHelper.cancelIncomingCallNotification(appContext)
        WatchTogetherForegroundService.stop(appContext)
        val roomToEnd = activeRoomId.ifBlank { _state.value.activeRoom?.id.orEmpty() }
        val sessionToClean = activeSessionId
        val iceToClean = latestIceRecords.filter { it.callSessionId == sessionToClean }
        stopIceObserver()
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
                iceToClean.forEach { rec ->
                    repository.deleteWatchIceCandidate(rec.id)
                }
            }
        }
        onFeedback("Call cut • Mic, Camera & Screen OFF")
    }

    fun dispose() {
        cancelRingTimeout()
        roomObserverJob?.cancel()
        roomObserverJob = null
        stopIceObserver()
        WatchTogetherForegroundService.onStopActionClicked = null
        WatchTogetherForegroundService.stop(appContext)
        ringtoneManager.stopAll()
        NotificationHelper.cancelIncomingCallNotification(appContext)
        webRtc.disposeAll()
    }

    private fun publishLocalOfferSdp(sdp: String) {
        scope.launch {
            val profile = profileProvider()
            val space = spaceProvider()
            val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
            val existing = _state.value.activeRoom?.takeIf { canReuseRoom(it, space) }
            val sharingUid = if (webRtc.snapshot.value.localScreenSharing) currentUserId else ""

            var publishedOk = false

            if (existing != null && (activeRoomId.isBlank() || existing.id == activeRoomId)) {
                val nextVersion = maxOf(existing.offerVersion + 1L, lastAppliedOfferVersion)
                lastAppliedOfferVersion = nextVersion
                lastAppliedAnswerSdp = ""
                activeRoomId = existing.id
                val updateRes = repository.updateWatchRoom(
                    existing.id,
                    mapOf(
                        "status" to if (existing.status == "ACTIVE" && existing.callSessionId == activeSessionId) "ACTIVE" else "RINGING",
                        "hostUserId" to currentUserId,
                        "hostName" to myName,
                        "guestUserId" to if (existing.callSessionId == activeSessionId) existing.guestUserId else "",
                        "guestName" to if (existing.callSessionId == activeSessionId) existing.guestName else "",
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
                if (updateRes.isSuccess) {
                    publishedOk = true
                } else {
                    Log.w(TAG, "Reused room update failed, falling back to fresh watch room: ${updateRes.exceptionOrNull()?.message}")
                }
            }

            if (!publishedOk) {
                val freshRoomId = activeRoomId.ifBlank { repository.allocateWatchRoomId() }
                activeRoomId = freshRoomId
                lastAppliedOfferVersion = 1L
                val createRes = repository.createWatchRoom(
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
                    space = space,
                    customDocId = freshRoomId
                )
                createRes.onSuccess { newId ->
                    activeRoomId = newId
                    publishedOk = true
                }.onFailure { err ->
                    ringtoneManager.stopAll()
                    val msg = err.message ?: "Failed to connect Divyadristhi room"
                    _state.update { it.copy(lastError = msg) }
                    onFeedback(msg)
                }
            }

            if (publishedOk) {
                roomSignalingPublished = true
                flushPendingLocalIceCandidates()
                // Re-check latest snapshot in case friend already answered while offer write resolved
                _state.value.activeRoom?.let { latest ->
                    if (latest.id == activeRoomId &&
                        latest.callSessionId == activeSessionId &&
                        latest.answerSdp.isNotBlank() &&
                        latest.answerSdp != lastAppliedAnswerSdp
                    ) {
                        lastAppliedAnswerSdp = latest.answerSdp
                        ringtoneManager.stopOutgoingRingback()
                        webRtc.reapplyCallAudioRouting()
                        webRtc.handleRemoteAnswer(latest.answerSdp)
                        processIncomingIceCandidates(latestIceRecords)
                        startIceRestartWatchdog(activeSessionId)
                    }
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
            val res = repository.updateWatchRoom(
                roomId,
                mapOf(
                    "status" to "ACTIVE",
                    "guestUserId" to currentUserId,
                    "guestName" to myName,
                    "answerSdp" to sdp
                )
            )
            res.onSuccess {
                roomSignalingPublished = true
                flushPendingLocalIceCandidates()
            }.onFailure { err ->
                val msg = err.message ?: "Failed to answer Divyadristhi call"
                _state.update { it.copy(lastError = msg) }
                onFeedback(msg)
            }
        }
    }

    private fun publishLocalIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        val sessionId = activeSessionId
        val role = _state.value.localRole
        if (sessionId.isBlank() || role.isBlank() || candidate.isBlank()) return

        if (!roomSignalingPublished || activeRoomId.isBlank()) {
            synchronized(pendingLocalIceQueue) {
                pendingLocalIceQueue.add(
                    PendingLocalIce(
                        sessionId = sessionId,
                        role = role,
                        sdpMid = sdpMid,
                        sdpMLineIndex = sdpMLineIndex,
                        candidate = candidate
                    )
                )
            }
            return
        }

        val roomId = activeRoomId
        scope.launch {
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

    private fun flushPendingLocalIceCandidates() {
        val roomId = activeRoomId
        val sessionId = activeSessionId
        if (roomId.isBlank() || sessionId.isBlank()) return
        val queued = synchronized(pendingLocalIceQueue) {
            val copy = pendingLocalIceQueue.filter { it.sessionId == sessionId }
            pendingLocalIceQueue.clear()
            copy
        }
        if (queued.isEmpty()) return
        scope.launch {
            val profile = profileProvider()
            val space = spaceProvider()
            queued.forEach { item ->
                repository.addWatchIceCandidate(
                    roomId = roomId,
                    callSessionId = item.sessionId,
                    senderRole = item.role,
                    sdpMid = item.sdpMid,
                    sdpMLineIndex = item.sdpMLineIndex,
                    candidate = item.candidate,
                    profile = profile,
                    space = space
                )
            }
        }
    }

    private fun resetLocalSignalingState() {
        cancelIceWatchdog()
        activeSessionId = ""
        iceRestartAttemptedForSession = ""
        roomSignalingPublished = false
        synchronized(pendingLocalIceQueue) { pendingLocalIceQueue.clear() }
        lastAppliedOfferVersion = 0L
        lastAppliedAnswerSdp = ""
        processedIceIds.clear()
        _state.update { it.copy(localRole = "", lastError = null) }
    }
}
