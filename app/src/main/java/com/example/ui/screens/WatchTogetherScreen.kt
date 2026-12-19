package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.WatchRoomRecord
import com.example.music.MusicTogetherUiState
import com.example.music.YouTubeMusicBackgroundAudioHost
import com.example.music.YouTubeOAuthManager
import com.example.music.YouTubeOAuthOutcome
import kotlinx.coroutines.launch
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel
import com.example.watch.WatchTogetherCoordinator
import com.example.watch.WatchTogetherUiState
import com.example.watch.WebRtcCallState
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import kotlin.math.abs
import kotlin.math.roundToInt

private const val DEFAULT_YOUTUBE_URL = "https://m.youtube.com"
private const val MOBILE_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.6478.122 Mobile Safari/537.36"

private enum class PendingCallAction {
    NONE,
    START_VIDEO_CALL,
    START_AUDIO_CALL,
    JOIN_INCOMING_VIDEO,
    JOIN_INCOMING_AUDIO,
    ENABLE_CAMERA_MID_CALL,
    START_SCREEN_SHARE
}

private sealed class PendingYtAction {
    data object SyncLibrary : PendingYtAction()
    data class OpenPlaylist(val playlistId: String, val title: String) : PendingYtAction()
}

@Composable
fun WatchTogetherScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    openMusicInitially: Boolean = false
) {
    val context = LocalContext.current
    val coordinator = viewModel.watchCoordinator
    val musicCoordinator = viewModel.musicCoordinator
    val watch by coordinator.state.collectAsStateWithLifecycle()
    val music by musicCoordinator.state.collectAsStateWithLifecycle()
    val localFaceTrack by coordinator.localFaceTrack.collectAsStateWithLifecycle()
    val localScreenTrack by coordinator.localScreenTrack.collectAsStateWithLifecycle()
    val remoteFaceTrack by coordinator.remoteFaceTrack.collectAsStateWithLifecycle()
    val remoteScreenTrack by coordinator.remoteScreenTrack.collectAsStateWithLifecycle()

    val isHindi = uiState.profile?.language == "hi"
    val otherName = uiState.connectedPersonName ?: (if (isHindi) "दूसरा फ़ोन" else "Connected Phone")
    val isLinked = uiState.isFriendConnected

    var showMusicStudio by rememberSaveable(openMusicInitially) { mutableStateOf(openMusicInitially) }
    var askedNotifPerm by rememberSaveable { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf(PendingCallAction.NONE) }
    var pendingIncomingRoom by remember { mutableStateOf<WatchRoomRecord?>(null) }
    var pendingYtAction by remember { mutableStateOf<PendingYtAction?>(null) }
    val ytOAuthScope = rememberCoroutineScope()

    fun executeAuthorizedYtAction(action: PendingYtAction, token: String) {
        when (action) {
            PendingYtAction.SyncLibrary -> musicCoordinator.syncYouTubeLibraryWithToken(token)
            is PendingYtAction.OpenPlaylist -> {
                musicCoordinator.openSyncedPlaylistItems(action.playlistId, action.title, token)
            }
        }
    }

    val ytAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val action = pendingYtAction ?: PendingYtAction.SyncLibrary
        pendingYtAction = null
        if (result.resultCode == Activity.RESULT_OK) {
            when (val outcome = YouTubeOAuthManager.getAccessTokenFromIntent(context, result.data)) {
                is YouTubeOAuthOutcome.Authorized -> executeAuthorizedYtAction(action, outcome.accessToken)
                is YouTubeOAuthOutcome.NeedsResolution -> {
                    musicCoordinator.markYouTubePermissionFallback(
                        if (isHindi) "YouTube अनुमति पूरी नहीं हो सकी। आप YouTube से सीधे ब्राउज़ या शेयर कर सकते हैं।"
                        else "YouTube permission could not be completed. You can still browse or share from the YouTube app."
                    )
                }
                is YouTubeOAuthOutcome.Failed -> {
                    musicCoordinator.markYouTubePermissionFallback(outcome.message)
                }
            }
        } else {
            val nonOkMsg = if (result.data != null) {
                when (val outcome = YouTubeOAuthManager.getAccessTokenFromIntent(context, result.data)) {
                    is YouTubeOAuthOutcome.Failed -> outcome.message
                    else -> null
                }
            } else {
                null
            }
            musicCoordinator.markYouTubePermissionFallback(
                nonOkMsg ?: if (isHindi) {
                    "YouTube लाइब्रेरी की अनुमति रद्द कर दी गई। आप ऑफ़लाइन कैश या YouTube ब्राउज़र का उपयोग कर सकते हैं।"
                } else {
                    "YouTube library permission was declined. Showing cached items and YouTube browser fallback."
                }
            )
        }
    }

    fun requestYouTubeAccessAndRun(action: PendingYtAction) {
        val existingToken = musicCoordinator.activeOAuthAccessToken()
        if (!existingToken.isNullOrBlank()) {
            executeAuthorizedYtAction(action, existingToken)
            return
        }
        if (action is PendingYtAction.OpenPlaylist) {
            // Immediately display any Room-cached items while checking OAuth access
            musicCoordinator.openSyncedPlaylistItems(action.playlistId, action.title, accessToken = null)
        } else {
            musicCoordinator.setYouTubeLibrarySyncing(true)
        }
        val preferredEmail = music.youTubeAccountSync.firebaseEmail.ifBlank { null }
        ytOAuthScope.launch {
            when (val outcome = YouTubeOAuthManager.authorizeReadOnly(context, preferredEmail = preferredEmail)) {
                is YouTubeOAuthOutcome.Authorized -> executeAuthorizedYtAction(action, outcome.accessToken)
                is YouTubeOAuthOutcome.NeedsResolution -> {
                    pendingYtAction = action
                    val request = IntentSenderRequest.Builder(outcome.pendingIntent.intentSender).build()
                    val launched = runCatching { ytAuthLauncher.launch(request) }
                    if (launched.isFailure) {
                        pendingYtAction = null
                        musicCoordinator.markYouTubePermissionFallback(
                            if (isHindi) "YouTube अनुमति स्क्रीन नहीं खुल सकी।"
                            else "Unable to open Google permission dialog for YouTube."
                        )
                    }
                }
                is YouTubeOAuthOutcome.Failed -> {
                    musicCoordinator.markYouTubePermissionFallback(outcome.message)
                }
            }
        }
    }

    // Screen share & YouTube overlay states
    val activity = remember(context) { context.findActivity() }
    var showCallChrome by remember { mutableStateOf(true) }
    var showSidePeerVideo by remember { mutableStateOf(true) }
    var showYouTubeControls by remember { mutableStateOf(true) }
    var isScreenShareLandscape by remember { mutableStateOf(false) }
    var isHtmlFullscreenActive by remember { mutableStateOf(false) }
    var exitHtmlFullscreenCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val data = res.data
        if (res.resultCode == Activity.RESULT_OK && data != null) {
            coordinator.startPhoneScreenShare(data)
        }
    }

    fun launchMediaProjection() {
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        val intent = mpm?.createScreenCaptureIntent()
        if (intent != null) {
            runCatching { screenCaptureLauncher.launch(intent) }
        }
    }

    fun executeActionAfterPermission(action: PendingCallAction) {
        when (action) {
            PendingCallAction.START_VIDEO_CALL -> {
                coordinator.startWatchParty(mode = "VIDEO_CALL", enableVideo = true)
            }
            PendingCallAction.START_AUDIO_CALL -> {
                coordinator.startWatchParty(mode = "VIDEO_CALL", enableVideo = false)
            }
            PendingCallAction.JOIN_INCOMING_VIDEO -> {
                val room = pendingIncomingRoom ?: watch.activeRoom
                if (room != null) {
                    coordinator.joinIncomingWatchParty(room, enableVideo = true)
                }
            }
            PendingCallAction.JOIN_INCOMING_AUDIO -> {
                val room = pendingIncomingRoom ?: watch.activeRoom
                if (room != null) {
                    coordinator.joinIncomingWatchParty(room, enableVideo = false)
                }
            }
            PendingCallAction.ENABLE_CAMERA_MID_CALL -> {
                coordinator.toggleCamera()
            }
            PendingCallAction.START_SCREEN_SHARE -> {
                launchMediaProjection()
            }
            PendingCallAction.NONE -> Unit
        }
        pendingAction = PendingCallAction.NONE
        pendingIncomingRoom = null
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val act = pendingAction
        val micGranted = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val camGranted = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        when (act) {
            PendingCallAction.START_AUDIO_CALL, PendingCallAction.JOIN_INCOMING_AUDIO -> {
                if (micGranted) executeActionAfterPermission(act) else pendingAction = PendingCallAction.NONE
            }
            PendingCallAction.ENABLE_CAMERA_MID_CALL -> {
                if (camGranted) executeActionAfterPermission(act) else pendingAction = PendingCallAction.NONE
            }
            PendingCallAction.START_SCREEN_SHARE -> {
                executeActionAfterPermission(act)
            }
            else -> {
                if (micGranted) {
                    // Even if camera denied, allow call with audio
                    if (!camGranted && act == PendingCallAction.START_VIDEO_CALL) {
                        executeActionAfterPermission(PendingCallAction.START_AUDIO_CALL)
                    } else if (!camGranted && act == PendingCallAction.JOIN_INCOMING_VIDEO) {
                        executeActionAfterPermission(PendingCallAction.JOIN_INCOMING_AUDIO)
                    } else {
                        executeActionAfterPermission(act)
                    }
                } else {
                    pendingAction = PendingCallAction.NONE
                }
            }
        }
    }

    fun requestPermissionsAndRun(action: PendingCallAction, incoming: WatchRoomRecord? = null) {
        val needed = mutableListOf<String>()
        val requiresMic = action in setOf(
            PendingCallAction.START_VIDEO_CALL,
            PendingCallAction.START_AUDIO_CALL,
            PendingCallAction.JOIN_INCOMING_VIDEO,
            PendingCallAction.JOIN_INCOMING_AUDIO
        )
        val requiresCam = action in setOf(
            PendingCallAction.START_VIDEO_CALL,
            PendingCallAction.JOIN_INCOMING_VIDEO,
            PendingCallAction.ENABLE_CAMERA_MID_CALL
        )
        if (requiresMic && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            needed += Manifest.permission.RECORD_AUDIO
        }
        if (requiresCam && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            needed += Manifest.permission.CAMERA
        }
        if (action == PendingCallAction.START_SCREEN_SHARE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                needed += Manifest.permission.POST_NOTIFICATIONS
            }
        }
        pendingIncomingRoom = incoming
        if (needed.isEmpty()) {
            executeActionAfterPermission(action)
        } else {
            pendingAction = action
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    val activeRoom = watch.activeRoom
    val isYouTubeMode = watch.isInCall && activeRoom?.mode == "MEDIA_SYNC"
    val isScreenShareMode = watch.isInCall && (
        watch.hasRemoteScreenTrack ||
            watch.localScreenSharing ||
            activeRoom?.mode == "SCREEN_SHARE"
        )
    val isEffectiveLandscape = (isYouTubeMode && isHtmlFullscreenActive) ||
        (isScreenShareMode && isScreenShareLandscape)

    // When entering/exiting YouTube mode, initialize or clean up fullscreen & overlay state
    LaunchedEffect(isYouTubeMode) {
        if (isYouTubeMode) {
            showSidePeerVideo = true
            showYouTubeControls = true
        } else {
            isHtmlFullscreenActive = false
            exitHtmlFullscreenCallback = null
        }
    }

    // Reset Screen Share rotation whenever leaving Screen Share mode
    LaunchedEffect(isScreenShareMode) {
        if (!isScreenShareMode) {
            isScreenShareLandscape = false
        }
    }

    // Automatically rotate to horizontal landscape + hide system bars for YouTube native fullscreen OR Screen Share rotate
    LaunchedEffect(isEffectiveLandscape, isYouTubeMode, isHtmlFullscreenActive) {
        applyYouTubeOrientationAndBars(activity, landscape = isEffectiveLandscape)
        if (isYouTubeMode && isHtmlFullscreenActive) {
            showYouTubeControls = false
        }
    }

    // Keep screen awake ONLY while actively in a live Divyadrishti call (never when idle)
    DisposableEffect(activity, watch.isInCall) {
        if (watch.isInCall) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Always restore portrait orientation, system bars, and release unanswered call resources when leaving Divyadristhi
    DisposableEffect(activity) {
        onDispose {
            applyYouTubeOrientationAndBars(activity, landscape = false)
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            coordinator.onLeaveWatchScreen()
        }
    }

    BackHandler {
        when {
            showMusicStudio && !watch.isInCall -> {
                if (openMusicInitially) onBack() else showMusicStudio = false
            }
            isYouTubeMode && isHtmlFullscreenActive -> {
                exitHtmlFullscreenCallback?.invoke()
            }
            isScreenShareMode && isScreenShareLandscape -> {
                isScreenShareLandscape = false
            }
            isYouTubeMode -> coordinator.exitYouTubeTogether()
            else -> onBack()
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* optional for lock-screen controls; playback works either way */ }

    // Inform MusicTogetherCoordinator when the YouTube Music screen is visible
    DisposableEffect(showMusicStudio, watch.isInCall) {
        val visible = showMusicStudio && !watch.isInCall
        musicCoordinator.setMusicScreenOpen(visible)
        onDispose {
            if (visible) {
                musicCoordinator.setMusicScreenOpen(false)
            }
        }
    }

    // Request optional notification permission once on Android 13+ when entering YouTube Music so lock-screen controls appear
    LaunchedEffect(showMusicStudio) {
        if (showMusicStudio && !askedNotifPerm &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askedNotifPerm = true
            runCatching { notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    // Automatically pause YouTube Music if a live Video/Audio call starts so music never interferes with call audio
    LaunchedEffect(watch.isInCall) {
        if (watch.isInCall && music.isPlaying) {
            musicCoordinator.togglePlayPause()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090B14))
    ) {
        if (!watch.isInCall && showMusicStudio) {
            MusicTogetherStudioContent(
                music = music,
                isLinked = isLinked,
                isHindi = isHindi,
                friendName = otherName,
                onBack = {
                    if (openMusicInitially) onBack() else showMusicStudio = false
                },
                onOpenSettings = onOpenSettings,
                onJoinFriendActiveMusic = { musicCoordinator.joinFriendActiveMusic() },
                onStopSession = { musicCoordinator.stopSession() },
                onTogglePlayPause = { musicCoordinator.togglePlayPause() },
                onSeekTo = { posMs -> musicCoordinator.seekTo(posMs) },
                onSkipNext = { musicCoordinator.skipNext() },
                onSkipPrevious = { musicCoordinator.skipPrevious() },
                onSearchQuery = { query -> musicCoordinator.searchYouTube(query) },
                onConnectOrSyncYouTubeLibrary = {
                    requestYouTubeAccessAndRun(PendingYtAction.SyncLibrary)
                },
                onDisconnectYouTubeLibrary = {
                    musicCoordinator.disconnectYouTubeLibrary()
                },
                onOpenSyncedPlaylist = { playlistId, title ->
                    val existing = musicCoordinator.activeOAuthAccessToken()
                    if (!existing.isNullOrBlank()) {
                        musicCoordinator.openSyncedPlaylistItems(playlistId, title, existing)
                    } else {
                        requestYouTubeAccessAndRun(PendingYtAction.OpenPlaylist(playlistId, title))
                    }
                },
                onCloseSelectedPlaylist = {
                    musicCoordinator.closeSelectedPlaylist()
                },
                onPlayLibraryItem = { item ->
                    musicCoordinator.playLibraryItem(item)
                },
                onOpenYouTubeSection = { url -> musicCoordinator.openYouTubeSection(url) },
                onOpenYouTubePlaylist = { playlistId -> musicCoordinator.openYouTubePlaylist(playlistId) }
            )
        } else if (!watch.isInCall) {
            // Keep YouTube Music WebView attached to the Activity window while user is in Lobby so playback never drops
            if (music.isPlaying || music.isWebPlayerMode || music.isBackgroundServiceActive) {
                YouTubeMusicBackgroundAudioHost(
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
            // --- PRE-CALL LOBBY (Video Call / Audio Call / Music Together + Incoming Call Answer) ---
            DivyaDrishtiLobbyView(
                watch = watch,
                music = music,
                isLinked = isLinked,
                isHindi = isHindi,
                otherName = otherName,
                onBack = onBack,
                onOpenSettings = onOpenSettings,
                onMuteRing = { coordinator.muteCurrentRing() },
                onStartVideoCall = { requestPermissionsAndRun(PendingCallAction.START_VIDEO_CALL) },
                onStartAudioCall = { requestPermissionsAndRun(PendingCallAction.START_AUDIO_CALL) },
                onOpenMusicTogether = { showMusicStudio = true },
                onAnswerVideo = { room -> requestPermissionsAndRun(PendingCallAction.JOIN_INCOMING_VIDEO, room) },
                onAnswerAudio = { room -> requestPermissionsAndRun(PendingCallAction.JOIN_INCOMING_AUDIO, room) },
                onDeclineIncoming = { room -> coordinator.declineIncomingCall(room) }
            )
        } else {
            // --- ACTIVE CALL STAGE: Full-Screen YouTube | Full-Screen Screen Share | Live Video/Audio Call ---
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    isYouTubeMode -> {
                        FullScreenSyncedYouTubeStage(
                            activeRoom = activeRoom,
                            currentUserId = viewModel.currentUserId,
                            coordinator = coordinator,
                            onHtmlFullscreenChanged = { active ->
                                isHtmlFullscreenActive = active
                            },
                            onRegisterExitFullscreen = { cb ->
                                exitHtmlFullscreenCallback = cb
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    isScreenShareMode -> {
                        FullScreenShareStage(
                            eglContext = coordinator.getEglContext(),
                            remoteScreenTrack = remoteScreenTrack,
                            localScreenTrack = localScreenTrack,
                            localScreenSharing = watch.localScreenSharing,
                            isHindi = isHindi,
                            otherName = otherName,
                            onTapCanvas = { showCallChrome = !showCallChrome },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    else -> {
                        ActiveVideoAudioCallStage(
                            eglContext = coordinator.getEglContext(),
                            remoteFaceTrack = remoteFaceTrack,
                            localFaceTrack = localFaceTrack,
                            watch = watch,
                            isHindi = isHindi,
                            otherName = otherName,
                            onMuteRing = { coordinator.muteCurrentRing() },
                            onReconnect = { coordinator.reconnectActiveCall() },
                            onTapCanvas = { showCallChrome = !showCallChrome },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // --- SIDE FLOATING PEER VIDEO OVERLAY (for YouTube & Screen Share) ---
                // Shows the OTHER person's live camera ("usko meri dikhegi mujhe dusre ki") + Hide button ("htane ka option")
                if (isYouTubeMode || isScreenShareMode) {
                    if (showSidePeerVideo) {
                        DraggableSidePeerVideoCard(
                            eglContext = coordinator.getEglContext(),
                            remoteFaceTrack = remoteFaceTrack,
                            localFaceTrack = localFaceTrack,
                            otherName = otherName,
                            isHindi = isHindi,
                            onHide = { showSidePeerVideo = false },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        // Compact edge pill to restore the hidden side video anytime
                        Surface(
                            onClick = { showSidePeerVideo = true },
                            shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                            color = Color(0xDD111827),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .testTag("divya_show_side_video_pill")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = "Show peer video",
                                    tint = Color(0xFF4ADE80),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isHindi) "वीडियो" else "Video",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // --- FLOATING TOP STATUS BAR (Hidden automatically on tap during Full-Screen Screen Share / YouTube) ---
                val topBarVisible = if (isYouTubeMode) showYouTubeControls else showCallChrome
                AnimatedVisibility(
                    visible = topBarVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                ) {
                    ActiveCallTopOverlay(
                        watch = watch,
                        isYouTubeMode = isYouTubeMode,
                        isScreenShareMode = isScreenShareMode,
                        isScreenShareLandscape = isScreenShareLandscape,
                        otherName = otherName,
                        isHindi = isHindi,
                        onBack = {
                            when {
                                isYouTubeMode && isHtmlFullscreenActive -> exitHtmlFullscreenCallback?.invoke()
                                isScreenShareMode && isScreenShareLandscape -> isScreenShareLandscape = false
                                isYouTubeMode -> coordinator.exitYouTubeTogether()
                                else -> onBack()
                            }
                        },
                        onToggleScreenShareRotate = if (isScreenShareMode) ({ isScreenShareLandscape = !isScreenShareLandscape }) else null,
                        onToggleSpeaker = { coordinator.toggleSpeaker() }
                    )
                }

                // --- BOTTOM CALL CONTROL BAR (All options placed at the bottom: Mic, Camera, Screen Share, YouTube, Flip, Speaker, End Call) ---
                if (isYouTubeMode && !showYouTubeControls) {
                    // Ultra-minimal floating expand pill at bottom-left so YouTube is 100% unobstructed
                    Surface(
                        onClick = { showYouTubeControls = true },
                        shape = RoundedCornerShape(50),
                        color = Color(0xCC111827),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .navigationBarsPadding()
                            .padding(12.dp)
                            .testTag("divya_expand_yt_controls_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.ExpandLess, contentDescription = "Show call controls", tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isHindi) "कंट्रोल" else "Controls",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                } else {
                    AnimatedVisibility(
                        visible = if (isYouTubeMode) showYouTubeControls else showCallChrome,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        DivyaDrishtiBottomControlBar(
                            watch = watch,
                            isYouTubeMode = isYouTubeMode,
                            isScreenShareMode = isScreenShareMode,
                            isScreenShareLandscape = isScreenShareLandscape,
                            showSidePeerVideo = showSidePeerVideo,
                            isHindi = isHindi,
                            onToggleMic = { coordinator.toggleMic() },
                            onToggleCamera = {
                                if (!watch.hasLocalFaceTrack && !watch.cameraEnabled) {
                                    requestPermissionsAndRun(PendingCallAction.ENABLE_CAMERA_MID_CALL)
                                } else {
                                    coordinator.toggleCamera()
                                }
                            },
                            onToggleScreenShare = {
                                if (watch.localScreenSharing) {
                                    coordinator.stopPhoneScreenShare()
                                } else {
                                    requestPermissionsAndRun(PendingCallAction.START_SCREEN_SHARE)
                                }
                            },
                            onToggleYouTube = {
                                if (isYouTubeMode) {
                                    coordinator.exitYouTubeTogether()
                                } else {
                                    if (watch.localScreenSharing) {
                                        coordinator.stopPhoneScreenShare()
                                    }
                                    val savedUrl = activeRoom?.mediaUrl?.takeIf {
                                        it.contains("youtube.com", ignoreCase = true) || it.contains("youtu.be", ignoreCase = true)
                                    } ?: DEFAULT_YOUTUBE_URL
                                    coordinator.openYouTubeTogether(savedUrl)
                                }
                            },
                            onFlipCamera = { coordinator.switchCamera() },
                            onToggleSpeaker = { coordinator.toggleSpeaker() },
                            onToggleSidePeerVideo = { showSidePeerVideo = !showSidePeerVideo },
                            onToggleScreenShareRotate = if (isScreenShareMode) ({ isScreenShareLandscape = !isScreenShareLandscape }) else null,
                            onCollapseYouTubeControls = if (isYouTubeMode) ({ showYouTubeControls = false }) else null,
                            onEndCall = { coordinator.endWatchParty() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DivyaDrishtiLobbyView(
    watch: WatchTogetherUiState,
    music: MusicTogetherUiState,
    isLinked: Boolean,
    isHindi: Boolean,
    otherName: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onMuteRing: () -> Unit,
    onStartVideoCall: () -> Unit,
    onStartAudioCall: () -> Unit,
    onOpenMusicTogether: () -> Unit,
    onAnswerVideo: (WatchRoomRecord) -> Unit,
    onAnswerAudio: (WatchRoomRecord) -> Unit,
    onDeclineIncoming: (WatchRoomRecord) -> Unit
) {
    val incomingRoom = watch.activeRoom?.takeIf { watch.isIncomingCallFromOther }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF090B14))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header (Clean — phone ringtone runs automatically in background following device settings)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.12f),
                modifier = Modifier.size(48.dp).testTag("divya_back_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHindi) "दिव्यदृष्टि" else "Divyadristhi",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }

        // Incoming Call Card (with Video Answer, Audio Answer, Mute Ring, and Cut)
        if (incomingRoom != null) {
            val caller = incomingRoom.hostName.ifBlank { otherName }
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF064E3B)),
                border = BorderStroke(1.5.dp, Color(0xFF34D399)),
                modifier = Modifier.fillMaxWidth().testTag("divya_incoming_call_card")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "📞 $caller कॉल कर रहे हैं... 🔔" else "📞 $caller is calling... 🔔",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        if (watch.isRingingIncoming && !watch.ringMuted) {
                            Surface(
                                onClick = onMuteRing,
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier.size(40.dp).testTag("divya_mute_incoming_ring_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.NotificationsOff,
                                        contentDescription = "Mute Ringtone",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onAnswerVideo(incomingRoom) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E), contentColor = Color(0xFF052E16)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(52.dp).testTag("divya_answer_video_btn")
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (isHindi) "वीडियो" else "Video", fontWeight = FontWeight.ExtraBold)
                        }
                        Button(
                            onClick = { onAnswerAudio(incomingRoom) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF082F49)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(52.dp).testTag("divya_answer_audio_btn")
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (isHindi) "ऑडियो" else "Audio", fontWeight = FontWeight.ExtraBold)
                        }
                        Button(
                            onClick = { onDeclineIncoming(incomingRoom) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.height(52.dp).testTag("divya_decline_call_btn")
                        ) {
                            Icon(Icons.Default.CallEnd, contentDescription = "Decline call", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // Main Hero Lobby Card
        Spacer(Modifier.weight(0.4f))
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.08f)),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFFEC4899))),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("👁️‍🗨️", fontSize = 36.sp)
                }
                Text(
                    text = if (isHindi) "$otherName को कॉल करें" else "Call $otherName",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                if (!isLinked) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("divya_link_phone_btn")
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, tint = Color(0xFF38BDF8))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "पहले दूसरा फ़ोन कनेक्ट करें (Settings)" else "Link 2nd Phone in Settings",
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // TWO PRIMARY CALL OPTIONS: VIDEO CALL & AUDIO CALL
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onStartVideoCall,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF7C3AED),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .testTag("divya_start_video_call_btn")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = "Video Call", modifier = Modifier.size(22.dp))
                            Text(
                                text = if (isHindi) "वीडियो कॉल" else "Video Call",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Button(
                        onClick = onStartAudioCall,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF059669),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .testTag("divya_start_audio_call_btn")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "Audio Call", modifier = Modifier.size(22.dp))
                            Text(
                                text = if (isHindi) "ऑडियो कॉल" else "Audio Call",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                // THIRD PRIMARY OPTION: AD-FREE LOW-DATA SCREEN-OFF MUSIC TOGETHER
                Surface(
                    onClick = onOpenMusicTogether,
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    border = BorderStroke(
                        1.2.dp,
                        if (music.isPlaying || music.isFriendCurrentlyPlaying) Color(0xFF34D399) else Color(0xFFF472B6).copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("divya_open_music_together_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF831843), Color(0xFF581C87), Color(0xFF312E81))
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(Color.White.copy(alpha = 0.16f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = "Music Together",
                                tint = Color(0xFFFBCFE8),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (isHindi) "🎵 YouTube व म्यूज़िक (साथ सुनें)" else "🎵 YouTube & Music Together",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            val sub = when {
                                music.isPlaying && music.currentTrack != null ->
                                    "▶ ${music.currentTrack.title}"
                                music.isFriendCurrentlyPlaying && music.currentTrack != null ->
                                    if (isHindi) "🟢 ${music.lastActionByName.ifBlank { otherName }} सुन रहे: ${music.currentTrack.title}"
                                    else "🟢 ${music.lastActionByName.ifBlank { otherName }} playing: ${music.currentTrack.title}"
                                else ->
                                    if (isHindi) "सभी वीडियो व गाने • म्यूज़िक फील • स्क्रीन-ऑफ व बैक"
                                    else "All Videos & Songs • Music Feel • Screen-Off & Back"
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (music.isPlaying || music.isFriendCurrentlyPlaying) Color(0xFF6EE7B7) else Color(0xFFE2E8F0),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (music.isPlaying || music.isFriendCurrentlyPlaying) Color(0xFF34D399) else Color.White.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = if (music.isFriendCurrentlyPlaying && !music.isPlaying) {
                                    if (isHindi) "जुड़ें" else "Join"
                                } else {
                                    if (isHindi) "खोलें" else "Open"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (music.isPlaying || music.isFriendCurrentlyPlaying) Color(0xFF022C22) else Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                if (!watch.lastError.isNullOrBlank()) {
                    Text(
                        text = watch.lastError,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFCA5A5),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ActiveVideoAudioCallStage(
    eglContext: EglBase.Context,
    remoteFaceTrack: VideoTrack?,
    localFaceTrack: VideoTrack?,
    watch: WatchTogetherUiState,
    isHindi: Boolean,
    otherName: String,
    onMuteRing: () -> Unit,
    onReconnect: () -> Unit,
    onTapCanvas: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color(0xFF0A0D18))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapCanvas
            )
    ) {
        if (remoteFaceTrack != null) {
            WebRtcVideoSurface(
                track = remoteFaceTrack,
                eglContext = eglContext,
                mirror = false,
                scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FILL,
                zOrderMediaOverlay = false,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Audio Call or Waiting for Remote Video
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF0EA5E9))),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = otherName.take(1).uppercase(),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
                Text(
                    text = otherName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                val statusMsg = when {
                    watch.callState == WebRtcCallState.CONNECTED -> {
                        if (watch.cameraEnabled) {
                            if (isHindi) "🟢 कनेक्टेड • ऑडियो कॉल चालू" else "🟢 Connected • Audio Active"
                        } else {
                            if (isHindi) "🟢 ऑडियो कॉल कनेक्टेड" else "🟢 Audio Call Connected"
                        }
                    }
                    watch.isRingingOutgoing -> if (isHindi) "🔔 रिंग जा रही है..." else "🔔 Ringing..."
                    watch.callState == WebRtcCallState.CONNECTING -> if (isHindi) "📞 कॉल कनेक्ट हो रही है..." else "📞 Connecting call..."
                    watch.callState == WebRtcCallState.FAILED -> if (isHindi) "⚠️ कनेक्शन टूट गया" else "⚠️ Connection issue"
                    else -> watch.statusDetail.ifBlank { if (isHindi) "📞 कॉल चालू..." else "📞 Calling..." }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = statusMsg,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFA7F3D0),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (watch.isRingingOutgoing && !watch.ringMuted) {
                        OutlinedButton(
                            onClick = onMuteRing,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("divya_mute_outgoing_ring_btn")
                        ) {
                            Icon(Icons.Default.NotificationsOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isHindi) "रिंग म्यूट" else "Mute Ring", color = Color.White)
                        }
                    }
                    if (watch.callState == WebRtcCallState.FAILED || watch.callState == WebRtcCallState.CONNECTING) {
                        OutlinedButton(
                            onClick = onReconnect,
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                            modifier = Modifier.testTag("divya_reconnect_call_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isHindi) "फिर से जोड़ें" else "Reconnect", color = Color(0xFF38BDF8))
                        }
                    }
                }
            }
        }

        // Local Camera Self-View PiP in top-right during normal video call
        if (localFaceTrack != null && watch.cameraEnabled) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.55f)),
                shadowElevation = 8.dp,
                color = Color.Black,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 64.dp, end = 14.dp)
                    .width(106.dp)
                    .height(148.dp)
            ) {
                WebRtcVideoSurface(
                    track = localFaceTrack,
                    eglContext = eglContext,
                    mirror = watch.isFrontCamera,
                    scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FILL,
                    zOrderMediaOverlay = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun FullScreenShareStage(
    eglContext: EglBase.Context,
    remoteScreenTrack: VideoTrack?,
    localScreenTrack: VideoTrack?,
    localScreenSharing: Boolean,
    isHindi: Boolean,
    otherName: String,
    onTapCanvas: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapCanvas
            )
    ) {
        val activeScreenTrack = remoteScreenTrack ?: localScreenTrack
        if (activeScreenTrack != null) {
            WebRtcVideoSurface(
                track = activeScreenTrack,
                eglContext = eglContext,
                mirror = false,
                scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FIT,
                zOrderMediaOverlay = false,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.ScreenShare, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(56.dp))
                Text(
                    text = if (localScreenSharing) {
                        if (isHindi) "📡 आपकी स्क्रीन लाइव शेयर हो रही है" else "📡 Your Screen is Sharing Live"
                    } else {
                        if (isHindi) "📡 $otherName की स्क्रीन लोड हो रही है..." else "📡 Loading ${otherName}'s shared screen..."
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private class YouTubeSyncJsBridge(
    private val coordinator: WatchTogetherCoordinator,
    initialUrl: String
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var lastSyncedUrl: String = initialUrl

    @Volatile
    var lastLocalPushAt: Long = 0L

    @Volatile
    var lastRemoteApplyAt: Long = 0L

    @Volatile
    var onFullscreenStateChanged: ((Boolean) -> Unit)? = null

    @JavascriptInterface
    fun onFullscreenChanged(isFullscreen: Boolean) {
        mainHandler.post {
            onFullscreenStateChanged?.invoke(isFullscreen)
        }
    }

    @JavascriptInterface
    fun onUrlChanged(href: String?, title: String?) {
        val clean = href?.trim().orEmpty()
        if (clean.isBlank() || (!clean.contains("youtube.com", true) && !clean.contains("youtu.be", true))) return
        val now = System.currentTimeMillis()
        if (now - lastRemoteApplyAt < 1800L) return
        if (sameYouTubeTarget(clean, lastSyncedUrl)) return
        lastSyncedUrl = clean
        lastLocalPushAt = now
        val safeTitle = title?.removeSuffix(" - YouTube")?.trim().orEmpty().ifBlank { "YouTube" }
        coordinator.syncSharedMedia(
            mediaUrl = clean,
            mediaTitle = safeTitle,
            playing = true,
            positionSec = 0L
        )
    }

    @JavascriptInterface
    fun onPlaybackEvent(isPlaying: Boolean, positionSec: Double, href: String?, title: String?) {
        val now = System.currentTimeMillis()
        if (now - lastRemoteApplyAt < 1800L) return
        val cleanUrl = href?.trim().takeIf { !it.isNullOrBlank() } ?: lastSyncedUrl
        val safePos = positionSec.toLong().coerceIn(0L, 86400L)
        lastSyncedUrl = cleanUrl
        lastLocalPushAt = now
        val safeTitle = title?.removeSuffix(" - YouTube")?.trim().orEmpty().ifBlank { "YouTube" }
        coordinator.syncSharedMedia(
            mediaUrl = cleanUrl,
            mediaTitle = safeTitle,
            playing = isPlaying,
            positionSec = safePos
        )
    }
}

private fun attachYouTubeSyncBridge(webView: WebView, bridge: YouTubeSyncJsBridge) {
    webView.addJavascriptInterface(bridge, "BhindlaYtSync")
}

/**
 * Full-Screen Synchronized YouTube Stage:
 * - Both phones open the exact same YouTube video automatically via Firestore WatchRoom sync.
 * - Hardware-accelerated native mobile YouTube WebView for crisp YouTube-grade audio & video quality.
 * - Automatically rotates to horizontal landscape whenever the user taps YouTube's built-in fullscreen button,
 *   detecting both native WebChromeClient custom view AND HTML5/mobile SPA fullscreen transitions.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun FullScreenSyncedYouTubeStage(
    activeRoom: WatchRoomRecord?,
    currentUserId: String,
    coordinator: WatchTogetherCoordinator,
    onHtmlFullscreenChanged: (Boolean) -> Unit,
    onRegisterExitFullscreen: ((() -> Unit)?) -> Unit,
    modifier: Modifier = Modifier
) {
    val roomUrl = activeRoom?.mediaUrl?.takeIf { it.isNotBlank() } ?: DEFAULT_YOUTUBE_URL
    val roomPlaying = activeRoom?.mediaPlaying ?: true
    val roomPosSec = activeRoom?.mediaPositionSec ?: 0L

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var isJsFullscreenActive by remember { mutableStateOf(false) }
    var webViewInstanceKey by remember { mutableIntStateOf(0) }
    var rendererCrashCount by remember { mutableIntStateOf(0) }
    var rendererCrashed by remember { mutableStateOf(false) }

    val syncBridge: YouTubeSyncJsBridge = remember(coordinator) {
        YouTubeSyncJsBridge(coordinator = coordinator, initialUrl = roomUrl)
    }

    fun safelyDestroyWebView(wv: WebView?) {
        if (wv == null) return
        runCatching {
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.removeJavascriptInterface("BhindlaYtSync")
            wv.webChromeClient = null
            wv.stopLoading()
            wv.onPause()
            wv.removeAllViews()
            wv.destroy()
        }
    }

    LaunchedEffect(customFullscreenView, isJsFullscreenActive) {
        onHtmlFullscreenChanged(customFullscreenView != null || isJsFullscreenActive)
    }

    fun exitHtmlFullscreenInternal() {
        val cb = customViewCallback
        customFullscreenView = null
        customViewCallback = null
        isJsFullscreenActive = false
        runCatching { cb?.onCustomViewHidden() }
        webViewRef?.evaluateJavascript(
            """
            (function() {
                try {
                    if (document.fullscreenElement && document.exitFullscreen) {
                        document.exitFullscreen().catch(function(){});
                    } else if (document.webkitFullscreenElement && document.webkitExitFullscreen) {
                        document.webkitExitFullscreen();
                    } else {
                        var exitBtn = document.querySelector(
                            'button[aria-label*="Exit full screen"], button[aria-label*="exit full screen"], .fullscreen-icon[aria-pressed="true"]'
                        );
                        if (exitBtn) exitBtn.click();
                    }
                } catch (e) {}
            })();
            """.trimIndent(),
            null
        )
        onHtmlFullscreenChanged(false)
    }

    // Apply incoming remote YouTube URL + playback state from the other phone
    LaunchedEffect(roomUrl, roomPlaying, roomPosSec, webViewInstanceKey) {
        val wv = webViewRef ?: return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (now - syncBridge.lastLocalPushAt < 1400L) return@LaunchedEffect

        if (!sameYouTubeTarget(roomUrl, syncBridge.lastSyncedUrl)) {
            syncBridge.lastSyncedUrl = roomUrl
            syncBridge.lastRemoteApplyAt = now
            wv.loadUrl(roomUrl)
        } else {
            syncBridge.lastRemoteApplyAt = now
            val jsSync = """
                (function() {
                    var v = document.querySelector('video');
                    if (!v) return;
                    var target = $roomPosSec;
                    if (target > 0 && Math.abs((v.currentTime || 0) - target) > 2.5) {
                        v.currentTime = target;
                    }
                    if ($roomPlaying) {
                        if (v.paused) { v.play().catch(function(){}); }
                    } else {
                        if (!v.paused) { v.pause(); }
                    }
                })();
            """.trimIndent()
            wv.evaluateJavascript(jsSync, null)
        }
    }

    DisposableEffect(syncBridge) {
        syncBridge.onFullscreenStateChanged = { fs ->
            isJsFullscreenActive = fs
        }
        onRegisterExitFullscreen { exitHtmlFullscreenInternal() }
        onDispose {
            syncBridge.onFullscreenStateChanged = null
            onRegisterExitFullscreen(null)
            runCatching { customViewCallback?.onCustomViewHidden() }
            customFullscreenView = null
            customViewCallback = null
            isJsFullscreenActive = false
            onHtmlFullscreenChanged(false)
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        if (rendererCrashed) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = Color(0xFFF87171),
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "YouTube player restarted",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = {
                        rendererCrashCount = 0
                        rendererCrashed = false
                        webViewInstanceKey += 1
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("divya_yt_reload_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reload YouTube", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            key(webViewInstanceKey) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(android.graphics.Color.BLACK)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                            }
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                mediaPlaybackRequiresUserGesture = false
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                builtInZoomControls = false
                                displayZoomControls = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                userAgentString = MOBILE_CHROME_UA
                                cacheMode = WebSettings.LOAD_DEFAULT
                            }
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            attachYouTubeSyncBridge(this, syncBridge)

                            webChromeClient = object : WebChromeClient() {
                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    if (customFullscreenView != null && customViewCallback != callback) {
                                        runCatching { customViewCallback?.onCustomViewHidden() }
                                    }
                                    customFullscreenView = view
                                    customViewCallback = callback
                                }

                                override fun onHideCustomView() {
                                    customFullscreenView = null
                                    customViewCallback = null
                                    isJsFullscreenActive = false
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val urlStr = request?.url?.toString().orEmpty()
                                    if (urlStr.startsWith("http://") || urlStr.startsWith("https://")) {
                                        return false
                                    }
                                    return true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    view?.evaluateJavascript(YOUTUBE_SYNC_OBSERVER_JS, null)
                                    if (!url.isNullOrBlank()) {
                                        syncBridge.onUrlChanged(url, view?.title)
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?
                                ): Boolean {
                                    if (view == webViewRef) {
                                        webViewRef = null
                                    }
                                    customFullscreenView = null
                                    customViewCallback = null
                                    isJsFullscreenActive = false
                                    safelyDestroyWebView(view)
                                    if (rendererCrashCount < 2) {
                                        rendererCrashCount += 1
                                        webViewInstanceKey += 1
                                    } else {
                                        rendererCrashed = true
                                    }
                                    return true
                                }
                            }

                            loadUrl(syncBridge.lastSyncedUrl.ifBlank { roomUrl })
                            webViewRef = this
                        }
                    },
                    onRelease = { wv ->
                        if (webViewRef == wv) {
                            webViewRef = null
                        }
                        safelyDestroyWebView(wv)
                    }
                )
            }
        }

        // Native HTML5 Fullscreen Video Container (when user taps YouTube's built-in fullscreen icon)
        val activeFullscreenView = customFullscreenView
        if (activeFullscreenView != null) {
            key(activeFullscreenView) {
                AndroidView(
                    modifier = Modifier.fillMaxSize().background(Color.Black),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            setBackgroundColor(android.graphics.Color.BLACK)
                            (activeFullscreenView.parent as? ViewGroup)?.removeView(activeFullscreenView)
                            addView(
                                activeFullscreenView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    onRelease = { container ->
                        runCatching { container.removeAllViews() }
                    }
                )
            }
        }
    }
}

private fun extractYouTubeVideoId(url: String): String? {
    val clean = url.trim()
    Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(clean)?.groupValues?.getOrNull(1)?.let { return it }
    Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(clean)?.groupValues?.getOrNull(1)?.let { return it }
    Regex("/shorts/([A-Za-z0-9_-]{6,})").find(clean)?.groupValues?.getOrNull(1)?.let { return it }
    return null
}

private fun sameYouTubeTarget(a: String, b: String): Boolean {
    val idA = extractYouTubeVideoId(a)
    val idB = extractYouTubeVideoId(b)
    if (idA != null && idB != null) return idA == idB
    return a.trim().removeSuffix("/") == b.trim().removeSuffix("/")
}

private val YOUTUBE_SYNC_OBSERVER_JS = """
    (function() {
        if (window.__bhindlaYtObserverInstalled) return;
        window.__bhindlaYtObserverInstalled = true;
        var lastHref = location.href;
        var boundVideo = null;
        var lastPlayPush = 0;
        var lastFullscreen = false;

        function pushPlayback(v, playing) {
            var now = Date.now();
            if (now - lastPlayPush < 700) return;
            lastPlayPush = now;
            try {
                window.BhindlaYtSync.onPlaybackEvent(!!playing, v.currentTime || 0, location.href, document.title || 'YouTube');
            } catch (e) {}
        }

        function detectFullscreen() {
            if (document.fullscreenElement || document.webkitFullscreenElement) return true;
            var v = document.querySelector('video');
            if (v && v.webkitDisplayingFullscreen) return true;
            if (document.body && (document.body.classList.contains('fullscreen') || document.body.classList.contains('ytm-fullscreen'))) return true;
            if (document.querySelector('.ytp-fullscreen, ytm-watch[fullscreen], .player-size-fullscreen, #player-container-id.fullscreen')) return true;
            return false;
        }

        function checkFullscreen() {
            var nowFs = detectFullscreen();
            if (nowFs !== lastFullscreen) {
                lastFullscreen = nowFs;
                try {
                    window.BhindlaYtSync.onFullscreenChanged(!!nowFs);
                } catch (e) {}
            }
        }

        document.addEventListener('fullscreenchange', checkFullscreen);
        document.addEventListener('webkitfullscreenchange', checkFullscreen);

        function attachVideoListeners() {
            var v = document.querySelector('video');
            if (v && v !== boundVideo) {
                boundVideo = v;
                v.addEventListener('play', function() { pushPlayback(v, true); });
                v.addEventListener('pause', function() { pushPlayback(v, false); });
                v.addEventListener('seeked', function() { pushPlayback(v, !v.paused); });
                v.addEventListener('webkitbeginfullscreen', checkFullscreen);
                v.addEventListener('webkitendfullscreen', checkFullscreen);
            }
        }

        setInterval(function() {
            if (location.href !== lastHref) {
                lastHref = location.href;
                try {
                    window.BhindlaYtSync.onUrlChanged(location.href, document.title || 'YouTube');
                } catch (e) {}
            }
            attachVideoListeners();
            checkFullscreen();
        }, 500);
        attachVideoListeners();
        checkFullscreen();
    })();
""".trimIndent()

/**
 * Draggable Floating Side Peer Video Card (used on top of Full-Screen YouTube & Full-Screen Screen Share).
 * Always prioritizes showing the OTHER person's live camera ("usko meri dikhegi mujhe dusre ki")
 * with a crisp 1-tap Hide ('×') button ("ise htane ka bhi option rhega").
 */
@Composable
private fun DraggableSidePeerVideoCard(
    eglContext: EglBase.Context,
    remoteFaceTrack: VideoTrack?,
    localFaceTrack: VideoTrack?,
    otherName: String,
    isHindi: Boolean,
    onHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val isLandscape = maxWidth > maxHeight
        val cardWidthDp = if (isLandscape) 132.dp else 114.dp
        val cardHeightDp = if (isLandscape) 88.dp else 158.dp
        val maxW = with(density) { (maxWidth - cardWidthDp - 12.dp).toPx().coerceAtLeast(0f) }
        val bottomInsetDp = if (isLandscape) 18.dp else 110.dp
        val maxH = with(density) { (maxHeight - cardHeightDp - bottomInsetDp).toPx().coerceAtLeast(0f) }
        val minY = with(density) { (if (isLandscape) 12.dp else 64.dp).toPx() }
        val safeMaxY = maxH.coerceAtLeast(minY)

        var offsetX by remember(maxW, isLandscape) { mutableFloatStateOf(maxW) }
        var offsetY by remember(safeMaxY, isLandscape) {
            mutableFloatStateOf(if (isLandscape) minY else (safeMaxY * 0.35f).coerceAtLeast(minY))
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF111827),
            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.55f)),
            shadowElevation = 10.dp,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .width(cardWidthDp)
                .height(cardHeightDp)
                .pointerInput(maxW, safeMaxY, minY) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(8f, maxW.coerceAtLeast(8f))
                        offsetY = (offsetY + dragAmount.y).coerceIn(minY, safeMaxY)
                    }
                }
                .testTag("divya_side_peer_video_card")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (remoteFaceTrack != null) {
                    WebRtcVideoSurface(
                        track = remoteFaceTrack,
                        eglContext = eglContext,
                        mirror = false,
                        scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FILL,
                        zOrderMediaOverlay = true,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Other user's camera is off — show clean live audio avatar
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))))
                            .padding(if (isLandscape) 4.dp else 8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isLandscape) 30.dp else 44.dp)
                                .background(Color(0xFF6366F1), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = otherName.take(1).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (isLandscape) 14.sp else 18.sp
                            )
                        }
                        if (!isLandscape) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = otherName,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isHindi) "कैमरा बंद" else "Cam Off",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                // Name badge at bottom of side video
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = otherName,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 1-Tap Hide Side Video Button ("ise htane ka option")
                Surface(
                    onClick = onHide,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(28.dp)
                        .testTag("divya_hide_side_video_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Hide side video",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveCallTopOverlay(
    watch: WatchTogetherUiState,
    isYouTubeMode: Boolean,
    isScreenShareMode: Boolean,
    isScreenShareLandscape: Boolean,
    otherName: String,
    isHindi: Boolean,
    onBack: () -> Unit,
    onToggleScreenShareRotate: (() -> Unit)?,
    onToggleSpeaker: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent))
            )
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.52f),
            modifier = Modifier.size(44.dp).testTag("divya_active_back_btn")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.62f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            if (watch.callState == WebRtcCallState.CONNECTED) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                            CircleShape
                        )
                )
                val modeBadge = when {
                    isYouTubeMode -> if (isHindi) "YouTube सिंक • $otherName" else "YouTube Sync • $otherName"
                    isScreenShareMode -> if (isHindi) "फुल स्क्रीन शेयर • $otherName" else "Full Screen Share • $otherName"
                    else -> otherName
                }
                Text(
                    text = modeBadge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rotate option ONLY during Screen Share mode (YouTube rotates automatically on its own fullscreen button)
            if (onToggleScreenShareRotate != null) {
                Surface(
                    onClick = onToggleScreenShareRotate,
                    shape = CircleShape,
                    color = if (isScreenShareLandscape) Color(0xCC2563EB) else Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier.size(44.dp).testTag("divya_top_rotate_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isScreenShareLandscape) Icons.Default.FullscreenExit else Icons.Default.ScreenRotation,
                            contentDescription = if (isScreenShareLandscape) "Exit landscape screen share" else "Rotate screen share",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Surface(
                onClick = onToggleSpeaker,
                shape = CircleShape,
                color = if (watch.speakerEnabled) Color(0xCC2563EB) else Color.Black.copy(alpha = 0.52f),
                modifier = Modifier.size(44.dp).testTag("divya_top_speaker_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (watch.speakerEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Toggle speaker",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Unified Bottom Control Bar placed cleanly at the bottom of the screen once a call is active:
 * Mic | Camera | Screen Share | YouTube | Flip / Hide-Video | Speaker | End Call
 */
@Composable
private fun DivyaDrishtiBottomControlBar(
    watch: WatchTogetherUiState,
    isYouTubeMode: Boolean,
    isScreenShareMode: Boolean,
    isScreenShareLandscape: Boolean,
    showSidePeerVideo: Boolean,
    isHindi: Boolean,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onToggleYouTube: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleSidePeerVideo: () -> Unit,
    onToggleScreenShareRotate: (() -> Unit)?,
    onCollapseYouTubeControls: (() -> Unit)?,
    onEndCall: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = Color(0xE6111420),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("divya_bottom_control_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Optional collapse handle in YouTube mode (no extra rotate button; YouTube rotates automatically on fullscreen)
            if (onCollapseYouTubeControls != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi) "🎬 YouTube दोनों फ़ोन में सिंक है" else "🎬 YouTube synced on both phones",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF93C5FD),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 4.dp, end = 6.dp)
                    )
                    Surface(
                        onClick = onCollapseYouTubeControls,
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.testTag("divya_collapse_yt_controls_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.ExpandMore, contentDescription = "Hide bar", tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(if (isHindi) "छुपाएं" else "Hide", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (isScreenShareMode && onToggleScreenShareRotate != null) {
                // Dedicated Screen Share Rotate strip (only in Screen Share mode)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi) "📡 स्क्रीन शेयर लाइव है" else "📡 Screen Share is live",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF7DD3FC),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 4.dp, end = 6.dp)
                    )
                    Surface(
                        onClick = onToggleScreenShareRotate,
                        shape = RoundedCornerShape(50),
                        color = if (isScreenShareLandscape) Color(0xFF2563EB) else Color(0xFF1E3A8A),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.testTag("divya_screen_rotate_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isScreenShareLandscape) Icons.Default.FullscreenExit else Icons.Default.ScreenRotation,
                                contentDescription = "Rotate screen share",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isScreenShareLandscape) {
                                    if (isHindi) "सीधा करें" else "Portrait"
                                } else {
                                    if (isHindi) "रोटेट" else "Rotate"
                                },
                                fontSize = 11.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Primary Row: Screen Share + YouTube + Side Video toggle (in YT/Share) OR Flip + Speaker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomCallActionButton(
                    icon = if (watch.micEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                    label = if (watch.micEnabled) (if (isHindi) "माइक" else "Mic") else (if (isHindi) "म्यूट" else "Muted"),
                    active = watch.micEnabled,
                    activeBg = Color.White.copy(alpha = 0.18f),
                    inactiveBg = Color(0xFF374151),
                    onClick = onToggleMic,
                    testTag = "divya_ctrl_mic"
                )

                BottomCallActionButton(
                    icon = if (watch.cameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                    label = if (watch.cameraEnabled) (if (isHindi) "कैमरा" else "Cam") else (if (isHindi) "बंद" else "Off"),
                    active = watch.cameraEnabled,
                    activeBg = Color.White.copy(alpha = 0.18f),
                    inactiveBg = Color(0xFF374151),
                    onClick = onToggleCamera,
                    testTag = "divya_ctrl_cam"
                )

                BottomCallActionButton(
                    icon = if (watch.localScreenSharing) Icons.Default.StopScreenShare else Icons.Default.ScreenShare,
                    label = if (watch.localScreenSharing) (if (isHindi) "रोकें" else "Stop") else (if (isHindi) "स्क्रीन" else "Screen"),
                    active = watch.localScreenSharing,
                    activeBg = Color(0xFF0284C7),
                    inactiveBg = Color.White.copy(alpha = 0.16f),
                    onClick = onToggleScreenShare,
                    testTag = "divya_ctrl_screen_share"
                )

                BottomCallActionButton(
                    icon = Icons.Default.PlayCircle,
                    label = if (isYouTubeMode) (if (isHindi) "बंद YT" else "Exit YT") else "YouTube",
                    active = isYouTubeMode,
                    activeBg = Color(0xFFDC2626),
                    inactiveBg = Color(0xFFB91C1C).copy(alpha = 0.78f),
                    onClick = onToggleYouTube,
                    testTag = "divya_ctrl_youtube"
                )

                if (isYouTubeMode || isScreenShareMode) {
                    BottomCallActionButton(
                        icon = if (showSidePeerVideo) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        label = if (showSidePeerVideo) (if (isHindi) "हटाएं" else "Hide") else (if (isHindi) "वीडियो" else "Video"),
                        active = showSidePeerVideo,
                        activeBg = Color(0xFF7C3AED),
                        inactiveBg = Color(0xFF374151),
                        onClick = onToggleSidePeerVideo,
                        testTag = "divya_ctrl_side_video"
                    )
                } else if (watch.cameraEnabled) {
                    BottomCallActionButton(
                        icon = Icons.Default.Cameraswitch,
                        label = if (isHindi) "फ्लिप" else "Flip",
                        active = true,
                        activeBg = Color.White.copy(alpha = 0.16f),
                        inactiveBg = Color(0xFF374151),
                        onClick = onFlipCamera,
                        testTag = "divya_ctrl_flip"
                    )
                } else {
                    BottomCallActionButton(
                        icon = if (watch.speakerEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        label = if (watch.speakerEnabled) (if (isHindi) "स्पीकर" else "Spkr") else (if (isHindi) "ईयर" else "Ear"),
                        active = watch.speakerEnabled,
                        activeBg = Color.White.copy(alpha = 0.18f),
                        inactiveBg = Color(0xFF374151),
                        onClick = onToggleSpeaker,
                        testTag = "divya_ctrl_speaker"
                    )
                }

                BottomCallActionButton(
                    icon = Icons.Default.CallEnd,
                    label = if (isHindi) "कट" else "End",
                    active = true,
                    activeBg = Color(0xFFDC2626),
                    inactiveBg = Color(0xFFDC2626),
                    onClick = onEndCall,
                    testTag = "divya_ctrl_end_call"
                )
            }
        }
    }
}

@Composable
private fun BottomCallActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeBg: Color,
    inactiveBg: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) activeBg else inactiveBg,
            modifier = Modifier
                .size(48.dp)
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.88f),
            maxLines = 1
        )
    }
}

@Composable
private fun WebRtcVideoSurface(
    track: VideoTrack,
    eglContext: EglBase.Context,
    mirror: Boolean,
    scalingType: RendererCommon.ScalingType,
    zOrderMediaOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    key(track.id()) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                SurfaceViewRenderer(ctx).apply {
                    setZOrderMediaOverlay(zOrderMediaOverlay)
                    if (zOrderMediaOverlay) {
                        runCatching { holder.setFormat(android.graphics.PixelFormat.TRANSLUCENT) }
                    }
                    runCatching { init(eglContext, null) }
                    setMirror(mirror)
                    setScalingType(scalingType)
                    setEnableHardwareScaler(true)
                    runCatching { track.addSink(this) }
                    tag = track
                }
            },
            update = { r ->
                r.setMirror(mirror)
                r.setScalingType(scalingType)
                val previous = r.tag as? VideoTrack
                if (previous != track) {
                    runCatching { previous?.removeSink(r) }
                    runCatching { track.addSink(r) }
                    r.tag = track
                }
            },
            onRelease = { r ->
                val attached = r.tag as? VideoTrack
                runCatching { attached?.removeSink(r) }
                runCatching { track.removeSink(r) }
                r.tag = null
                runCatching { r.clearImage() }
                runCatching { r.release() }
            }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun applyYouTubeOrientationAndBars(activity: Activity?, landscape: Boolean) {
    if (activity == null) return
    runCatching {
        activity.requestedOrientation = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        if (landscape) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

