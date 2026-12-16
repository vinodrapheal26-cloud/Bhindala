package com.example.watch

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpSender
import org.webrtc.RtpTransceiver
import org.webrtc.ScreenCapturerAndroid
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SoftwareVideoDecoderFactory
import org.webrtc.SoftwareVideoEncoderFactory
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule

enum class WebRtcCallState {
    IDLE,
    CONNECTING,
    CONNECTED,
    FAILED
}

data class WatchWebRtcSnapshot(
    val callState: WebRtcCallState = WebRtcCallState.IDLE,
    val micEnabled: Boolean = false,
    val cameraEnabled: Boolean = false,
    val isFrontCamera: Boolean = true,
    val speakerEnabled: Boolean = true,
    val localScreenSharing: Boolean = false,
    val hasLocalFaceTrack: Boolean = false,
    val hasRemoteFaceTrack: Boolean = false,
    val hasRemoteScreenTrack: Boolean = false,
    val statusDetail: String = ""
)

/**
 * Real Peer-to-Peer WebRTC engine supporting:
 * 1) Live Echo-Cancelled Voice Call (AudioTrack + Android 12+ setCommunicationDevice routing)
 * 2) Live Face Camera Video Call (Camera2 + Camera1 fallback, landscape capture for OEM reliability)
 * 3) Simultaneous Phone Screen Sharing (ScreenCapturerAndroid + MediaProjection)
 *
 * Uses Google/Cloudflare/Metered STUN + multi-port TURN relays and Firestore signaling.
 */
class WatchWebRtcManager(
    private val appContext: Context,
    private val onLocalIceCandidate: (sdpMid: String, sdpMLineIndex: Int, candidate: String) -> Unit,
    private val onLocalOfferReady: (sdp: String) -> Unit,
    private val onLocalAnswerReady: (sdp: String) -> Unit,
    private val onScreenShareStoppedExternally: () -> Unit
) {
    companion object {
        private const val TAG = "WatchWebRtcManager"
        private const val FACE_STREAM_ID = "bhindla_face_stream"
        private const val SCREEN_STREAM_ID = "bhindla_screen_stream"
        private const val FACE_TRACK_ID = "bhindla_face_video"
        private const val SCREEN_TRACK_ID = "bhindla_screen_video"
        private const val AUDIO_TRACK_ID = "bhindla_voice_audio"
        private const val CAM_WIDTH = 640
        private const val CAM_HEIGHT = 480
        private const val CAM_FPS = 30
        private const val CAM_FALLBACK_FPS = 15

        fun isRunningOnEmulator(): Boolean {
            val fp = Build.FINGERPRINT.lowercase()
            val model = Build.MODEL.lowercase()
            val hw = Build.HARDWARE.lowercase()
            val product = Build.PRODUCT.lowercase()
            return fp.contains("generic") || fp.contains("emulator") ||
                model.contains("emulator") || model.contains("android sdk built for") ||
                hw.contains("goldfish") || hw.contains("ranchu") ||
                product.contains("sdk_gphone") || product.contains("emulator")
        }
    }

    private var eglBase: EglBase? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null

    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var remoteAudioTrack: AudioTrack? = null

    private var cameraCapturer: CameraVideoCapturer? = null
    private var cameraTextureHelper: SurfaceTextureHelper? = null
    private var faceVideoSource: VideoSource? = null
    private var _localFaceTrack = MutableStateFlow<VideoTrack?>(null)
    val localFaceTrack: StateFlow<VideoTrack?> = _localFaceTrack.asStateFlow()

    private var screenCapturer: VideoCapturer? = null
    private var screenTextureHelper: SurfaceTextureHelper? = null
    private var screenVideoSource: VideoSource? = null
    private var screenSender: RtpSender? = null
    private var _localScreenTrack = MutableStateFlow<VideoTrack?>(null)
    val localScreenTrack: StateFlow<VideoTrack?> = _localScreenTrack.asStateFlow()

    private val _remoteFaceTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteFaceTrack: StateFlow<VideoTrack?> = _remoteFaceTrack.asStateFlow()

    private val _remoteScreenTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteScreenTrack: StateFlow<VideoTrack?> = _remoteScreenTrack.asStateFlow()

    private val _snapshot = MutableStateFlow(WatchWebRtcSnapshot())
    val snapshot: StateFlow<WatchWebRtcSnapshot> = _snapshot.asStateFlow()

    private val pendingRemoteIce = mutableListOf<IceCandidate>()
    private var remoteDescriptionSet = false
    private var previousAudioMode: Int? = null
    private var previousSpeakerState: Boolean? = null
    private var activeAudioFocusRequest: AudioFocusRequest? = null

    @Synchronized
    private fun ensureEglInitialized(): EglBase {
        eglBase?.let { return it }
        val egl = runCatching {
            EglBase.create(null, EglBase.CONFIG_PLAIN)
        }.getOrElse { err ->
            Log.w(TAG, "CONFIG_PLAIN EGL creation failed, falling back to default EglBase: ${err.message}")
            EglBase.create()
        }
        eglBase = egl
        return egl
    }

    fun getEglContext(): EglBase.Context {
        return ensureEglInitialized().eglBaseContext
    }

    @Synchronized
    private fun ensureFactoryInitialized() {
        if (peerConnectionFactory != null) return
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(appContext)
                .setEnableInternalTracer(false)
                .createInitializationOptions()
        )
        val hwAec = JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported()
        val hwNs = JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported()
        val adm = JavaAudioDeviceModule.builder(appContext)
            .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            .setAudioFormat(AudioFormat.ENCODING_PCM_16BIT)
            .setUseHardwareAcousticEchoCanceler(hwAec)
            .setUseHardwareNoiseSuppressor(hwNs)
            .setAudioRecordErrorCallback(object : JavaAudioDeviceModule.AudioRecordErrorCallback {
                override fun onWebRtcAudioRecordInitError(errorMessage: String?) {
                    Log.w(TAG, "AudioRecordInitError: $errorMessage")
                }

                override fun onWebRtcAudioRecordStartError(
                    errorCode: JavaAudioDeviceModule.AudioRecordStartErrorCode?,
                    errorMessage: String?
                ) {
                    Log.w(TAG, "AudioRecordStartError($errorCode): $errorMessage")
                }

                override fun onWebRtcAudioRecordError(errorMessage: String?) {
                    Log.w(TAG, "AudioRecordError: $errorMessage")
                }
            })
            .setAudioTrackErrorCallback(object : JavaAudioDeviceModule.AudioTrackErrorCallback {
                override fun onWebRtcAudioTrackInitError(errorMessage: String?) {
                    Log.w(TAG, "AudioTrackInitError: $errorMessage")
                }

                override fun onWebRtcAudioTrackStartError(
                    errorCode: JavaAudioDeviceModule.AudioTrackStartErrorCode?,
                    errorMessage: String?
                ) {
                    Log.w(TAG, "AudioTrackStartError($errorCode): $errorMessage")
                }

                override fun onWebRtcAudioTrackError(errorMessage: String?) {
                    Log.w(TAG, "AudioTrackError: $errorMessage")
                }
            })
            .createAudioDeviceModule()
        adm.setSpeakerMute(false)
        adm.setMicrophoneMute(true)
        audioDeviceModule = adm
        val emulator = isRunningOnEmulator()
        val encoderFactory = if (emulator) {
            SoftwareVideoEncoderFactory()
        } else {
            DefaultVideoEncoderFactory(ensureEglInitialized().eglBaseContext, true, true)
        }
        val decoderFactory = if (emulator) {
            SoftwareVideoDecoderFactory()
        } else {
            DefaultVideoDecoderFactory(ensureEglInitialized().eglBaseContext)
        }
        peerConnectionFactory = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
    }

    private fun startCameraCaptureSafe(capturer: CameraVideoCapturer) {
        val primary = runCatching {
            capturer.startCapture(CAM_WIDTH, CAM_HEIGHT, CAM_FPS)
        }
        if (primary.isFailure) {
            Log.w(TAG, "Primary camera capture 640x480@30 failed, retrying 640x480@15: ${primary.exceptionOrNull()?.message}")
            capturer.startCapture(CAM_WIDTH, CAM_HEIGHT, CAM_FALLBACK_FPS)
        }
    }

    fun startLocalMedia(enableVideo: Boolean = true, enableAudio: Boolean = true) {
        ensureFactoryInitialized()
        configureCallAudio(speakerOn = _snapshot.value.speakerEnabled)

        val factory = peerConnectionFactory ?: return

        var audioReady = localAudioTrack != null && _snapshot.value.micEnabled
        if (enableAudio && localAudioTrack == null) {
            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            }
            val aSrc = factory.createAudioSource(audioConstraints)
            val aTrack = factory.createAudioTrack(AUDIO_TRACK_ID, aSrc)
            aTrack.setEnabled(true)
            runCatching {
                audioDeviceModule?.setSpeakerMute(false)
                audioDeviceModule?.setMicrophoneMute(false)
            }
            audioSource = aSrc
            localAudioTrack = aTrack
            audioReady = true
        } else if (localAudioTrack != null) {
            localAudioTrack?.setEnabled(enableAudio)
            runCatching {
                audioDeviceModule?.setSpeakerMute(false)
                audioDeviceModule?.setMicrophoneMute(!enableAudio)
            }
            audioReady = enableAudio
        }

        var videoReady = _localFaceTrack.value != null && _snapshot.value.cameraEnabled
        if (enableVideo && _localFaceTrack.value == null) {
            videoReady = tryOpenLocalCamera(factory, preferFront = _snapshot.value.isFrontCamera)
        }
        updateSnapshot {
            it.copy(
                micEnabled = audioReady,
                cameraEnabled = videoReady,
                hasLocalFaceTrack = _localFaceTrack.value != null
            )
        }
    }

    private fun tryOpenLocalCamera(factory: PeerConnectionFactory, preferFront: Boolean): Boolean {
        val candidates = buildCameraCapturerCandidates(preferFront)
        for (capturer in candidates) {
            var helper: SurfaceTextureHelper? = null
            var vSrc: VideoSource? = null
            val ok = runCatching {
                helper = SurfaceTextureHelper.create("BhindlaCamThread", ensureEglInitialized().eglBaseContext)
                vSrc = factory.createVideoSource(capturer.isScreencast)
                capturer.initialize(helper, appContext, vSrc!!.capturerObserver)
                startCameraCaptureSafe(capturer)
                val vTrack = factory.createVideoTrack(FACE_TRACK_ID, vSrc)
                vTrack.setEnabled(true)
                cameraCapturer = capturer
                cameraTextureHelper = helper
                faceVideoSource = vSrc
                _localFaceTrack.value = vTrack
                true
            }.onFailure { err ->
                Log.w(TAG, "Camera candidate failed, trying fallback if available: ${err.message}")
                runCatching { capturer.stopCapture() }
                runCatching { capturer.dispose() }
                runCatching { vSrc?.dispose() }
                runCatching { helper?.dispose() }
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    fun preparePeerConnection(isCaller: Boolean) {
        ensureFactoryInitialized()
        closePeerConnectionOnly()
        remoteDescriptionSet = false
        pendingRemoteIce.clear()

        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun3.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun4.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.relay.metered.ca:80").createIceServer(),
            PeerConnection.IceServer.builder("turn:global.relay.metered.ca:80")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:global.relay.metered.ca:443")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:global.relay.metered.ca:443?transport=tcp")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turns:global.relay.metered.ca:443?transport=tcp")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:80")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443?transport=tcp")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer()
        )
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
            tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.ENABLED
            iceCandidatePoolSize = 4
        }

        val pc = peerConnectionFactory?.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                when (newState) {
                    PeerConnection.PeerConnectionState.CONNECTED -> {
                        reapplyCallAudioRouting()
                        updateSnapshot {
                            it.copy(
                                callState = WebRtcCallState.CONNECTED,
                                statusDetail = "Live Connected"
                            )
                        }
                    }
                    PeerConnection.PeerConnectionState.CONNECTING -> {
                        updateSnapshot {
                            if (it.callState == WebRtcCallState.CONNECTED) it
                            else it.copy(
                                callState = WebRtcCallState.CONNECTING,
                                statusDetail = "Connecting video & voice..."
                            )
                        }
                    }
                    PeerConnection.PeerConnectionState.FAILED -> {
                        updateSnapshot {
                            it.copy(
                                callState = WebRtcCallState.FAILED,
                                statusDetail = "Connection lost — tap Reconnect"
                            )
                        }
                    }
                    PeerConnection.PeerConnectionState.DISCONNECTED -> {
                        updateSnapshot {
                            it.copy(statusDetail = "Reconnecting...")
                        }
                    }
                    else -> Unit
                }
            }

            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                when (newState) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> {
                        reapplyCallAudioRouting()
                        updateSnapshot {
                            it.copy(
                                callState = WebRtcCallState.CONNECTED,
                                statusDetail = "Live Connected"
                            )
                        }
                    }
                    PeerConnection.IceConnectionState.CHECKING -> {
                        updateSnapshot {
                            it.copy(
                                callState = WebRtcCallState.CONNECTING,
                                statusDetail = "Connecting video & voice..."
                            )
                        }
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        updateSnapshot {
                            it.copy(
                                callState = WebRtcCallState.FAILED,
                                statusDetail = "Connection lost — tap Reconnect"
                            )
                        }
                    }
                    PeerConnection.IceConnectionState.DISCONNECTED -> {
                        updateSnapshot {
                            it.copy(statusDetail = "Reconnecting...")
                        }
                    }
                    else -> Unit
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit

            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null) {
                    onLocalIceCandidate(
                        candidate.sdpMid.orEmpty(),
                        candidate.sdpMLineIndex,
                        candidate.sdp
                    )
                }
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onAddStream(stream: MediaStream?) = Unit
            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(dc: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit

            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track() ?: return
                when (track) {
                    is AudioTrack -> {
                        runCatching {
                            track.setEnabled(true)
                            track.setVolume(2.0)
                        }
                        remoteAudioTrack = track
                        reapplyCallAudioRouting()
                    }
                    is VideoTrack -> {
                        track.setEnabled(true)
                        val isScreenStream = streams?.any { it.id.contains("screen", ignoreCase = true) } == true ||
                            track.id().contains("screen", ignoreCase = true)
                        if (isScreenStream) {
                            _remoteScreenTrack.value = track
                        } else if (_remoteFaceTrack.value == null || _remoteFaceTrack.value?.id() == track.id()) {
                            _remoteFaceTrack.value = track
                        } else {
                            // Second simultaneous video track is the remote phone screen share
                            _remoteScreenTrack.value = track
                        }
                        updateSnapshot {
                            it.copy(
                                hasRemoteFaceTrack = _remoteFaceTrack.value != null,
                                hasRemoteScreenTrack = _remoteScreenTrack.value != null
                            )
                        }
                    }
                }
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track() ?: return
                when (track) {
                    is AudioTrack -> {
                        runCatching {
                            track.setEnabled(true)
                            track.setVolume(2.0)
                        }
                        remoteAudioTrack = track
                        reapplyCallAudioRouting()
                    }
                    is VideoTrack -> {
                        track.setEnabled(true)
                        val isScreen = track.id().contains("screen", ignoreCase = true)
                        if (isScreen) {
                            _remoteScreenTrack.value = track
                        } else if (_remoteFaceTrack.value == null || _remoteFaceTrack.value?.id() == track.id()) {
                            _remoteFaceTrack.value = track
                        } else if (_remoteScreenTrack.value == null) {
                            _remoteScreenTrack.value = track
                        }
                        updateSnapshot {
                            it.copy(
                                hasRemoteFaceTrack = _remoteFaceTrack.value != null,
                                hasRemoteScreenTrack = _remoteScreenTrack.value != null
                            )
                        }
                    }
                }
            }
        })

        peerConnection = pc
        if (pc != null) {
            val audioTrack = localAudioTrack
            if (audioTrack != null) {
                pc.addTrack(audioTrack, listOf(FACE_STREAM_ID))
            } else {
                // Ensure Unified Plan SDP always negotiates receiving remote voice even if local mic failed
                runCatching {
                    pc.addTransceiver(
                        MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO,
                        RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY)
                    )
                }
            }

            val faceTrack = _localFaceTrack.value
            if (faceTrack != null) {
                pc.addTrack(faceTrack, listOf(FACE_STREAM_ID))
            } else {
                // Ensure Unified Plan SDP always negotiates receiving remote face video even in audio-only start
                runCatching {
                    pc.addTransceiver(
                        MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
                        RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY)
                    )
                }
            }

            _localScreenTrack.value?.let {
                screenSender = pc.addTrack(it, listOf(SCREEN_STREAM_ID))
            }
            updateSnapshot {
                it.copy(
                    callState = WebRtcCallState.CONNECTING,
                    statusDetail = if (isCaller) "Calling & waiting to join..." else "Joining live call..."
                )
            }
        }
    }

    fun createAndPublishOffer(iceRestart: Boolean = false) {
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
            if (iceRestart) {
                mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
            }
        }
        pc.createOffer(object : SimpleSdpObserver("createOffer") {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null) return
                pc.setLocalDescription(object : SimpleSdpObserver("setLocalOffer") {
                    override fun onSetSuccess() {
                        onLocalOfferReady(desc.description)
                    }
                }, desc)
            }
        }, constraints)
    }

    fun handleRemoteOfferAndCreateAnswer(offerSdp: String) {
        val pc = peerConnection ?: return
        val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteOffer") {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                drainPendingIceCandidates()
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                }
                pc.createAnswer(object : SimpleSdpObserver("createAnswer") {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null) return
                        pc.setLocalDescription(object : SimpleSdpObserver("setLocalAnswer") {
                            override fun onSetSuccess() {
                                onLocalAnswerReady(desc.description)
                            }
                        }, desc)
                    }
                }, constraints)
            }
        }, remoteDesc)
    }

    fun handleRemoteAnswer(answerSdp: String) {
        val pc = peerConnection ?: return
        if (pc.signalingState() == PeerConnection.SignalingState.STABLE) return
        val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteAnswer") {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                drainPendingIceCandidates()
            }
        }, remoteDesc)
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidateSdp: String) {
        val candidate = IceCandidate(sdpMid, sdpMLineIndex, candidateSdp)
        if (!remoteDescriptionSet || peerConnection == null) {
            synchronized(pendingRemoteIce) {
                pendingRemoteIce.add(candidate)
            }
        } else {
            runCatching { peerConnection?.addIceCandidate(candidate) }
        }
    }

    private fun drainPendingIceCandidates() {
        val toAdd = synchronized(pendingRemoteIce) {
            val copy = pendingRemoteIce.toList()
            pendingRemoteIce.clear()
            copy
        }
        toAdd.forEach { candidate ->
            runCatching { peerConnection?.addIceCandidate(candidate) }
        }
    }

    fun startScreenShare(mediaProjectionData: Intent, triggerRenegotiation: Boolean = true): Boolean {
        ensureFactoryInitialized()
        stopScreenShareInternal(renegotiate = false)
        val factory = peerConnectionFactory ?: return false
        val egl = ensureEglInitialized()

        return try {
            val callback = object : MediaProjection.Callback() {
                override fun onStop() {
                    stopScreenShareInternal(renegotiate = true)
                    onScreenShareStoppedExternally()
                }
            }
            val capturer = ScreenCapturerAndroid(mediaProjectionData, callback)
            val helper = SurfaceTextureHelper.create("BhindlaScreenThread", egl.eglBaseContext)
            val src = factory.createVideoSource(true)
            capturer.initialize(helper, appContext, src.capturerObserver)
            capturer.startCapture(720, 1280, 18)
            val track = factory.createVideoTrack(SCREEN_TRACK_ID, src)
            track.setEnabled(true)

            screenCapturer = capturer
            screenTextureHelper = helper
            screenVideoSource = src
            _localScreenTrack.value = track

            val pc = peerConnection
            if (pc != null) {
                screenSender = pc.addTrack(track, listOf(SCREEN_STREAM_ID))
                if (triggerRenegotiation) {
                    createAndPublishOffer()
                }
            }

            updateSnapshot {
                it.copy(
                    localScreenSharing = true,
                    statusDetail = "Sharing phone screen live"
                )
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start ScreenCapturerAndroid", e)
            stopScreenShareInternal(renegotiate = false)
            false
        }
    }

    fun stopScreenShare(renegotiate: Boolean = true) {
        stopScreenShareInternal(renegotiate)
    }

    private fun stopScreenShareInternal(renegotiate: Boolean) {
        val pc = peerConnection
        val sender = screenSender
        screenSender = null
        if (pc != null && sender != null) {
            runCatching { pc.removeTrack(sender) }
        }
        runCatching { screenCapturer?.stopCapture() }
        runCatching { screenCapturer?.dispose() }
        screenCapturer = null
        runCatching { _localScreenTrack.value?.dispose() }
        _localScreenTrack.value = null
        runCatching { screenVideoSource?.dispose() }
        screenVideoSource = null
        runCatching { screenTextureHelper?.dispose() }
        screenTextureHelper = null

        WatchTogetherForegroundService.stop(appContext)
        updateSnapshot { it.copy(localScreenSharing = false) }

        if (renegotiate && pc != null) {
            createAndPublishOffer()
        }
    }

    fun clearRemoteScreenTrack() {
        _remoteScreenTrack.value = null
        updateSnapshot { it.copy(hasRemoteScreenTrack = false) }
    }

    fun toggleMic(): Boolean {
        val track = localAudioTrack
        if (track == null) {
            runCatching { audioDeviceModule?.setMicrophoneMute(true) }
            updateSnapshot { it.copy(micEnabled = false) }
            return false
        }
        val next = !_snapshot.value.micEnabled
        track.setEnabled(next)
        runCatching { audioDeviceModule?.setMicrophoneMute(!next) }
        updateSnapshot { it.copy(micEnabled = next) }
        return next
    }

    fun toggleCamera(): Boolean {
        val track = _localFaceTrack.value
        val capturer = cameraCapturer
        if (track == null || capturer == null) {
            // If call started audio-only or camera failed earlier, enable camera track now and renegotiate
            val factory = peerConnectionFactory
            if (factory != null) {
                val started = tryOpenLocalCamera(factory, preferFront = _snapshot.value.isFrontCamera)
                if (started) {
                    _localFaceTrack.value?.let { vTrack ->
                        peerConnection?.addTrack(vTrack, listOf(FACE_STREAM_ID))
                        if (peerConnection != null) createAndPublishOffer()
                    }
                }
                updateSnapshot { it.copy(cameraEnabled = started, hasLocalFaceTrack = started) }
                return started
            }
            updateSnapshot { it.copy(cameraEnabled = false) }
            return false
        }
        val next = !_snapshot.value.cameraEnabled
        if (!next) {
            // Privacy-first: disable video track AND stop camera hardware sensor so Android's green camera dot turns OFF
            track.setEnabled(false)
            runCatching { capturer.stopCapture() }
        } else {
            runCatching { startCameraCaptureSafe(capturer) }
            track.setEnabled(true)
        }
        updateSnapshot { it.copy(cameraEnabled = next) }
        return next
    }

    fun switchCamera() {
        if (!_snapshot.value.cameraEnabled) return
        val capturer = cameraCapturer ?: return
        capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFront: Boolean) {
                updateSnapshot { it.copy(isFrontCamera = isFront) }
            }

            override fun onCameraSwitchError(errorDescription: String?) {
                Log.w(TAG, "Camera switch failed: $errorDescription")
            }
        })
    }

    fun toggleSpeaker(): Boolean {
        val next = !_snapshot.value.speakerEnabled
        if (peerConnection != null) {
            configureCallAudio(speakerOn = next)
        }
        updateSnapshot { it.copy(speakerEnabled = next) }
        return next
    }

    fun endCallAndReleaseMedia() {
        // Detach exposed tracks first so UI SurfaceViewRenderers remove sinks before native GL resources dispose
        val localFace = _localFaceTrack.value
        _localFaceTrack.value = null
        _localScreenTrack.value = null
        _remoteFaceTrack.value = null
        _remoteScreenTrack.value = null

        // Immediately mute hardware mic & disable all local tracks before tearing down peer connection
        runCatching { audioDeviceModule?.setMicrophoneMute(true) }
        runCatching { localAudioTrack?.setEnabled(false) }
        runCatching { localFace?.setEnabled(false) }

        stopScreenShareInternal(renegotiate = false)
        closePeerConnectionOnly()

        runCatching { cameraCapturer?.stopCapture() }
        runCatching { cameraCapturer?.dispose() }
        cameraCapturer = null
        runCatching { localFace?.dispose() }
        runCatching { faceVideoSource?.dispose() }
        faceVideoSource = null
        runCatching { cameraTextureHelper?.dispose() }
        cameraTextureHelper = null

        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null

        restoreAudio()
        WatchTogetherForegroundService.stop(appContext)

        // Strictly guarantee BOTH mic and camera are OFF after call cut (WhatsApp-style privacy)
        _snapshot.value = WatchWebRtcSnapshot(
            callState = WebRtcCallState.IDLE,
            micEnabled = false,
            cameraEnabled = false,
            localScreenSharing = false
        )
    }

    fun disposeAll() {
        endCallAndReleaseMedia()
        runCatching { peerConnectionFactory?.dispose() }
        peerConnectionFactory = null
        runCatching { audioDeviceModule?.release() }
        audioDeviceModule = null
        runCatching { eglBase?.release() }
        eglBase = null
    }

    private fun closePeerConnectionOnly() {
        remoteDescriptionSet = false
        synchronized(pendingRemoteIce) { pendingRemoteIce.clear() }
        screenSender = null
        remoteAudioTrack = null
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
        _remoteFaceTrack.value = null
        _remoteScreenTrack.value = null
    }

    private fun buildCameraCapturerCandidates(preferFront: Boolean): List<CameraVideoCapturer> {
        val result = mutableListOf<CameraVideoCapturer>()
        val enumerators = mutableListOf<CameraEnumerator>()
        runCatching {
            if (Camera2Enumerator.isSupported(appContext)) {
                enumerators.add(Camera2Enumerator(appContext))
            }
        }
        runCatching {
            enumerators.add(Camera1Enumerator(true))
        }
        for (enumerator in enumerators) {
            runCatching {
                val devices = enumerator.deviceNames
                val preferred = devices.firstOrNull {
                    if (preferFront) enumerator.isFrontFacing(it) else enumerator.isBackFacing(it)
                } ?: devices.firstOrNull()
                if (preferred != null) {
                    enumerator.createCapturer(preferred, null)?.let { result.add(it) }
                }
            }
        }
        return result
    }

    private var mediaPlaybackQualityActive = false

    fun reapplyCallAudioRouting() {
        val snap = _snapshot.value
        configureCallAudio(speakerOn = snap.speakerEnabled)
        runCatching {
            audioDeviceModule?.setSpeakerMute(false)
            audioDeviceModule?.setMicrophoneMute(!snap.micEnabled)
            localAudioTrack?.setEnabled(snap.micEnabled)
            remoteAudioTrack?.setEnabled(true)
            remoteAudioTrack?.setVolume(2.0)
        }
    }

    @Suppress("DEPRECATION")
    fun setMediaPlaybackQualityMode(isMediaSyncActive: Boolean) {
        if (mediaPlaybackQualityActive == isMediaSyncActive) return
        mediaPlaybackQualityActive = isMediaSyncActive
        if (peerConnection != null) {
            configureCallAudio(speakerOn = _snapshot.value.speakerEnabled)
        }
    }

    @Suppress("DEPRECATION")
    private fun configureCallAudio(speakerOn: Boolean) {
        runCatching {
            val am = appContext.getSystemService(AudioManager::class.java) ?: return
            if (previousAudioMode == null) {
                previousAudioMode = am.mode
                previousSpeakerState = am.isSpeakerphoneOn
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activeAudioFocusRequest == null) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(
                        if (mediaPlaybackQualityActive) AudioAttributes.USAGE_MEDIA
                        else AudioAttributes.USAGE_VOICE_COMMUNICATION
                    )
                    .setContentType(
                        if (mediaPlaybackQualityActive) AudioAttributes.CONTENT_TYPE_MOVIE
                        else AudioAttributes.CONTENT_TYPE_SPEECH
                    )
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attrs)
                    .setWillPauseWhenDucked(false)
                    .build()
                am.requestAudioFocus(req)
                activeAudioFocusRequest = req
            }
            // When YouTube Watch Together is active, keep MODE_NORMAL so Android plays YouTube
            // at full native stereo HD audio quality instead of narrowband voice-call DSP.
            am.mode = if (mediaPlaybackQualityActive) {
                AudioManager.MODE_NORMAL
            } else {
                AudioManager.MODE_IN_COMMUNICATION
            }
            val effectiveSpeaker = if (mediaPlaybackQualityActive) true else speakerOn
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = am.availableCommunicationDevices
                val preferredDevice = if (effectiveSpeaker) {
                    devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                        ?: devices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                        }
                } else {
                    devices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                    } ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                        ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                }
                if (preferredDevice != null) {
                    runCatching { am.setCommunicationDevice(preferredDevice) }
                }
            }
            am.isSpeakerphoneOn = effectiveSpeaker
        }
    }

    @Suppress("DEPRECATION")
    private fun restoreAudio() {
        mediaPlaybackQualityActive = false
        runCatching {
            val am = appContext.getSystemService(AudioManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { am.clearCommunicationDevice() }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeAudioFocusRequest?.let { req ->
                    runCatching { am.abandonAudioFocusRequest(req) }
                }
                activeAudioFocusRequest = null
            }
            previousAudioMode?.let { am.mode = it }
            previousSpeakerState?.let { am.isSpeakerphoneOn = it }
            previousAudioMode = null
            previousSpeakerState = null
        }
    }

    private fun updateSnapshot(transform: (WatchWebRtcSnapshot) -> WatchWebRtcSnapshot) {
        _snapshot.value = transform(_snapshot.value)
    }

    private open class SimpleSdpObserver(private val label: String) : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) {
            Log.w(TAG, "$label createFailure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.w(TAG, "$label setFailure: $error")
        }
    }
}
