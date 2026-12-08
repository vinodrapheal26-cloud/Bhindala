package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.view.LayoutInflater
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel
import com.example.watch.WebRtcCallState
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import kotlin.math.roundToInt

private enum class WatchStageTab {
    SCREEN_SHARE,
    MEDIA_PLAYER,
    VIDEO_CALL
}

@Composable
fun WatchTogetherScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coordinator = viewModel.watchCoordinator
    val watch = uiState.watchTogether
    val activeRoom = watch.activeRoom
    val isHi = uiState.profile?.language == "hi"
    val myName = uiState.profile?.displayName?.ifBlank { if (isHi) "आप" else "You" } ?: "You"
    val otherName = uiState.connectedPersonName
        ?: activeRoom?.let { r ->
            if (r.hostUserId == viewModel.currentUserId) r.guestName.ifBlank { null } else r.hostName.ifBlank { null }
        }
        ?: if (isHi) "दूसरा फ़ोन" else "Connected Phone"

    val localFaceTrack by coordinator.localFaceTrack.collectAsStateWithLifecycle()
    val remoteFaceTrack by coordinator.remoteFaceTrack.collectAsStateWithLifecycle()
    val localScreenTrack by coordinator.localScreenTrack.collectAsStateWithLifecycle()
    val remoteScreenTrack by coordinator.remoteScreenTrack.collectAsStateWithLifecycle()

    val eglContextProvider: () -> EglBase.Context = remember(coordinator) {
        { coordinator.getEglContext() }
    }

    var selectedTab by remember {
        mutableStateOf(
            when (activeRoom?.mode) {
                "SCREEN_SHARE" -> WatchStageTab.SCREEN_SHARE
                "MEDIA_SYNC" -> WatchStageTab.MEDIA_PLAYER
                else -> WatchStageTab.SCREEN_SHARE
            }
        )
    }

    // Automatically focus Screen Share stage when remote person shares their screen
    LaunchedEffect(watch.hasRemoteScreenTrack, watch.localScreenSharing) {
        if (watch.hasRemoteScreenTrack || watch.localScreenSharing) {
            selectedTab = WatchStageTab.SCREEN_SHARE
        }
    }

    // Synced YouTube / Movie / Song URL input
    var urlInput by remember { mutableStateOf(activeRoom?.mediaUrl.orEmpty()) }
    var loadedWebUrl by remember { mutableStateOf(activeRoom?.mediaUrl.orEmpty()) }
    LaunchedEffect(activeRoom?.mediaUrl) {
        val synced = activeRoom?.mediaUrl.orEmpty()
        if (synced.isNotBlank() && synced != loadedWebUrl) {
            loadedWebUrl = synced
            urlInput = synced
            if (!watch.hasRemoteScreenTrack && !watch.localScreenSharing && activeRoom?.mode == "MEDIA_SYNC") {
                selectedTab = WatchStageTab.MEDIA_PLAYER
            }
        }
    }

    // WhatsApp-style floating draggable side PiP video bubble states
    var showSidePip by remember { mutableStateOf(true) }
    var pipCollapsed by remember { mutableStateOf(false) }
    var swapPipFaces by remember { mutableStateOf(false) }
    var pendingActionAfterPermissions by remember { mutableStateOf<(() -> Unit)?>(null) }

    val requiredCallPermissions = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    fun hasCallPermissions(): Boolean = requiredCallPermissions.all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            selectedTab = WatchStageTab.SCREEN_SHARE
            coordinator.startPhoneScreenShare(data)
        }
    }

    fun launchScreenSharePrompt() {
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mpm != null) {
            screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (audioOk) {
            val action = pendingActionAfterPermissions
            pendingActionAfterPermissions = null
            action?.invoke()
        } else {
            pendingActionAfterPermissions = null
        }
    }

    fun runWithCallPermissions(action: () -> Unit) {
        if (hasCallPermissions()) {
            action()
        } else {
            pendingActionAfterPermissions = action
            permissionsLauncher.launch(requiredCallPermissions)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0D0B1A), Color(0xFF16122B), Color(0xFF0A0914))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top Cinema Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("watch_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHi) "✨ दिव्यदृष्टि (Divydristhi)" else "✨ Divydristhi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when {
                        watch.callState == WebRtcCallState.CONNECTED ->
                            if (isHi) "🟢 $otherName के साथ लाइव जुड़े हैं" else "🟢 Live with $otherName"
                        watch.callState == WebRtcCallState.CONNECTING ->
                            if (isHi) "🟡 $otherName से जुड़ रहे हैं..." else "🟡 Connecting to $otherName..."
                        watch.isIncomingCallFromOther ->
                            if (isHi) "📞 ${activeRoom?.hostName?.ifBlank { otherName }} बुला रहे हैं!" else "📞 ${activeRoom?.hostName?.ifBlank { otherName }} is live — tap Join!"
                        else ->
                            if (isHi) "$otherName के साथ स्क्रीन, मूवी, YouTube और गाने" else "Share screen, YouTube, movies & talk with $otherName"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (watch.callState == WebRtcCallState.CONNECTED) Color(0xFF4ADE80) else Color(0xFFD1D5DB),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Quick Toggle Side Floating WhatsApp-Style Video Call View
                Surface(
                    onClick = {
                        if (!showSidePip) {
                            showSidePip = true
                            pipCollapsed = false
                        } else {
                            showSidePip = false
                        }
                    },
                    shape = RoundedCornerShape(50),
                    color = if (showSidePip) Color(0xFF16A34A).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, if (showSidePip) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier.testTag("watch_toggle_pip_top")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureInPictureAlt,
                            contentDescription = "Toggle side video call bubble",
                            tint = if (showSidePip) Color(0xFF4ADE80) else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isHi) "साइड वीडियो" else "Side Cam",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }

            // Mode Switcher Pills: Phone Screen Share | YouTube & Songs | Full Video Call
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StageModePill(
                    label = if (isHi) "📲 स्क्रीन शेयर" else "📲 Screen Share",
                    selected = selectedTab == WatchStageTab.SCREEN_SHARE,
                    onClick = { selectedTab = WatchStageTab.SCREEN_SHARE },
                    modifier = Modifier.weight(1f).testTag("watch_tab_screen")
                )
                StageModePill(
                    label = if (isHi) "🎬 YouTube / गाने" else "🎬 YouTube / Songs",
                    selected = selectedTab == WatchStageTab.MEDIA_PLAYER,
                    onClick = { selectedTab = WatchStageTab.MEDIA_PLAYER },
                    modifier = Modifier.weight(1f).testTag("watch_tab_media")
                )
                StageModePill(
                    label = if (isHi) "📹 वीडियो कॉल" else "📹 Video Call",
                    selected = selectedTab == WatchStageTab.VIDEO_CALL,
                    onClick = { selectedTab = WatchStageTab.VIDEO_CALL },
                    modifier = Modifier.weight(1f).testTag("watch_tab_video")
                )
            }

            // Incoming Call Banner when other person started a Watch Party
            AnimatedVisibility(visible = watch.isIncomingCallFromOther && activeRoom != null) {
                val room = activeRoom
                if (room != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF14532D),
                        border = BorderStroke(1.dp, Color(0xFF4ADE80)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = null,
                                tint = Color(0xFF4ADE80)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isHi) {
                                        "${room.hostName.ifBlank { otherName }} दिव्यदृष्टि पर लाइव हैं!"
                                    } else {
                                        "${room.hostName.ifBlank { otherName }} started Divydristhi!"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (room.screenSharingByUid.isNotBlank()) {
                                        if (isHi) "स्क्रीन शेयर + वीडियो कॉल देखने के लिए जुड़ें" else "Join to watch shared screen & talk live"
                                    } else {
                                        if (isHi) "साथ वीडियो देखने व बात करने के लिए जुड़ें" else "Join live video call & watch together"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFBBF7D0)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    onClick = { coordinator.declineIncomingCall(room) },
                                    shape = CircleShape,
                                    color = Color(0xFFDC2626),
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("watch_decline_incoming_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.CallEnd,
                                            contentDescription = "Cut incoming call",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        runWithCallPermissions {
                                            coordinator.joinIncomingWatchParty(room)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF22C55E),
                                        contentColor = Color(0xFF052E16)
                                    ),
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.testTag("watch_join_incoming_button")
                                ) {
                                    Text(
                                        text = if (isHi) "जुड़ें" else "Join",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // MAIN STAGE AREA + FLOATING WHATSAPP-STYLE SIDE VIDEO CALL OVERLAY
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                val stageWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
                val stageHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

                // 1. Main Content Stage
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF141126)),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    when (selectedTab) {
                        WatchStageTab.SCREEN_SHARE -> {
                            ScreenShareMainStage(
                                isHi = isHi,
                                otherName = otherName,
                                isInCall = watch.isInCall,
                                localScreenSharing = watch.localScreenSharing,
                                localScreenTrack = localScreenTrack,
                                remoteScreenTrack = remoteScreenTrack,
                                eglContextProvider = eglContextProvider,
                                onStartScreenShare = {
                                    runWithCallPermissions { launchScreenSharePrompt() }
                                },
                                onStopScreenShare = { coordinator.stopPhoneScreenShare() },
                                onStartVoiceVideoCall = {
                                    runWithCallPermissions {
                                        val incoming = activeRoom?.takeIf { watch.isIncomingCallFromOther }
                                        if (incoming != null) {
                                            coordinator.joinIncomingWatchParty(incoming)
                                        } else {
                                            coordinator.startWatchParty(mode = "VIDEO_CALL")
                                        }
                                    }
                                }
                            )
                        }

                        WatchStageTab.MEDIA_PLAYER -> {
                            MediaSyncMainStage(
                                isHi = isHi,
                                otherName = otherName,
                                urlInput = urlInput,
                                onUrlInputChange = { urlInput = it },
                                loadedUrl = loadedWebUrl,
                                isPlayingSynced = activeRoom?.mediaPlaying ?: false,
                                onLoadAndSync = { rawUrl, title ->
                                    val normalized = normalizeWatchUrl(rawUrl)
                                    urlInput = normalized
                                    loadedWebUrl = normalized
                                    coordinator.syncSharedMedia(
                                        mediaUrl = normalized,
                                        mediaTitle = title,
                                        playing = true,
                                        positionSec = 0L
                                    )
                                },
                                onToggleSyncedPlay = {
                                    val nextPlay = !(activeRoom?.mediaPlaying ?: false)
                                    coordinator.syncSharedMedia(
                                        mediaUrl = loadedWebUrl.ifBlank { urlInput },
                                        mediaTitle = activeRoom?.mediaTitle.orEmpty().ifBlank { "Divydristhi" },
                                        playing = nextPlay,
                                        positionSec = activeRoom?.mediaPositionSec ?: 0L
                                    )
                                }
                            )
                        }

                        WatchStageTab.VIDEO_CALL -> {
                            FullVideoCallStage(
                                isHi = isHi,
                                otherName = otherName,
                                myName = myName,
                                isInCall = watch.isInCall,
                                remoteFaceTrack = remoteFaceTrack,
                                localFaceTrack = if (watch.cameraEnabled) localFaceTrack else null,
                                isFrontCamera = watch.isFrontCamera,
                                eglContextProvider = eglContextProvider,
                                onStartCall = {
                                    runWithCallPermissions {
                                        val incoming = activeRoom?.takeIf { watch.isIncomingCallFromOther }
                                        if (incoming != null) {
                                            coordinator.joinIncomingWatchParty(incoming)
                                        } else {
                                            coordinator.startWatchParty(mode = "VIDEO_CALL")
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                // 2. WHATSAPP-STYLE FLOATING DRAGGABLE SIDE VIDEO CALL BUBBLE
                // Visible over Screen Share & YouTube/Movie/Song modes so both can see each other's faces!
                if (showSidePip && selectedTab != WatchStageTab.VIDEO_CALL) {
                    val bubbleWidthDp = if (pipCollapsed) 92.dp else 132.dp
                    val bubbleHeightDp = if (pipCollapsed) 44.dp else 238.dp
                    val bubbleWidthPx = with(LocalDensity.current) { bubbleWidthDp.toPx() }
                    val bubbleHeightPx = with(LocalDensity.current) { bubbleHeightDp.toPx() }

                    var offsetX by remember(stageWidthPx, pipCollapsed) {
                        mutableFloatStateOf((stageWidthPx - bubbleWidthPx - 18f).coerceAtLeast(12f))
                    }
                    var offsetY by remember(stageHeightPx, pipCollapsed) {
                        mutableFloatStateOf(20f)
                    }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                            .pointerInput(stageWidthPx, stageHeightPx, pipCollapsed) {
                                detectDragGestures(
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        offsetX = (offsetX + dragAmount.x)
                                            .coerceIn(8f, (stageWidthPx - bubbleWidthPx - 8f).coerceAtLeast(8f))
                                        offsetY = (offsetY + dragAmount.y)
                                            .coerceIn(8f, (stageHeightPx - bubbleHeightPx - 8f).coerceAtLeast(8f))
                                    },
                                    onDragEnd = {
                                        // Snap smoothly to nearest left/right side edge just like WhatsApp PiP!
                                        val snapRight = (stageWidthPx - bubbleWidthPx - 12f).coerceAtLeast(12f)
                                        offsetX = if (offsetX + bubbleWidthPx / 2f >= stageWidthPx / 2f) snapRight else 12f
                                    }
                                )
                            }
                            .testTag("whatsapp_side_video_pip")
                    ) {
                        if (pipCollapsed) {
                            Surface(
                                onClick = { pipCollapsed = false },
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF16A34A),
                                shadowElevation = 10.dp,
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Videocam,
                                        contentDescription = "Expand video call",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isHi) "चेहरा" else "Live",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        } else {
                            WhatsAppSideVideoPipCard(
                                isHi = isHi,
                                otherName = otherName,
                                myName = myName,
                                isInCall = watch.isInCall,
                                micEnabled = watch.micEnabled,
                                cameraEnabled = watch.cameraEnabled,
                                swapFaces = swapPipFaces,
                                remoteFaceTrack = remoteFaceTrack,
                                localFaceTrack = if (watch.cameraEnabled) localFaceTrack else null,
                                isFrontCamera = watch.isFrontCamera,
                                eglContextProvider = eglContextProvider,
                                onSwapFaces = { swapPipFaces = !swapPipFaces },
                                onCollapse = { pipCollapsed = true },
                                onCutCall = { coordinator.endWatchParty() },
                                onStartOrJoinCall = {
                                    runWithCallPermissions {
                                        val incoming = activeRoom?.takeIf { watch.isIncomingCallFromOther }
                                        if (incoming != null) {
                                            coordinator.joinIncomingWatchParty(incoming)
                                        } else {
                                            coordinator.startWatchParty(
                                                mode = if (selectedTab == WatchStageTab.MEDIA_PLAYER) "MEDIA_SYNC" else "VIDEO_CALL"
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // WHATSAPP-STYLE PRIVACY STATUS + FLOATING BOTTOM CALL CONTROL BAR
            Surface(
                color = Color(0xFF1B1633),
                tonalElevation = 8.dp,
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Privacy Guarantee Strip: Clearly shows hardware Mic & Camera state (both guaranteed OFF after call cut)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (watch.isInCall) Color.White.copy(alpha = 0.08f) else Color(0xFF064E3B).copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.dp,
                            if (watch.isInCall) Color.White.copy(alpha = 0.14f) else Color(0xFF34D399).copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watch_privacy_status_bar")
                    ) {
                        val privacyText = if (watch.isInCall) {
                            val micBadge = if (watch.micEnabled) {
                                if (isHi) "🎙️ माइक ON" else "🎙️ Mic ON"
                            } else {
                                if (isHi) "🔇 माइक म्यूट" else "🔇 Mic Muted"
                            }
                            val camBadge = if (watch.cameraEnabled) {
                                if (isHi) "📹 कैमरा ON" else "📹 Cam ON"
                            } else {
                                if (isHi) "🚫 कैमरा OFF" else "🚫 Cam OFF"
                            }
                            if (isHi) "$micBadge • $camBadge • कॉल कट करते ही दोनों OFF"
                            else "$micBadge • $camBadge • Cut turns both OFF"
                        } else {
                            if (isHi) "🔒 प्राइवेसी सुरक्षित • माइक OFF • कैमरा OFF • स्क्रीन OFF"
                            else "🔒 Privacy Safe • Mic OFF • Camera OFF • Screen OFF"
                        }
                        Text(
                            text = privacyText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (watch.isInCall) Color(0xFFE5E7EB) else Color(0xFF6EE7B7),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallControlCircle(
                            icon = if (watch.micEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                            label = when {
                                !watch.isInCall -> if (isHi) "माइक OFF" else "Mic OFF"
                                watch.micEnabled -> if (isHi) "माइक" else "Mic"
                                else -> if (isHi) "म्यूट" else "Muted"
                            },
                            active = watch.micEnabled,
                            activeColor = Color(0xFF2D2552),
                            inactiveColor = if (watch.isInCall) Color(0xFFB91C1C) else Color(0xFF334155),
                            onClick = { coordinator.toggleMic() },
                            testTag = "watch_mic_button"
                        )
                        CallControlCircle(
                            icon = if (watch.cameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                            label = when {
                                !watch.isInCall -> if (isHi) "कैम OFF" else "Cam OFF"
                                watch.cameraEnabled -> if (isHi) "कैमरा" else "Cam"
                                else -> if (isHi) "कैम बंद" else "Cam OFF"
                            },
                            active = watch.cameraEnabled,
                            activeColor = Color(0xFF2D2552),
                            inactiveColor = if (watch.isInCall) Color(0xFFB91C1C) else Color(0xFF334155),
                            onClick = { coordinator.toggleCamera() },
                            testTag = "watch_camera_button"
                        )
                        CallControlCircle(
                            icon = Icons.Default.Cameraswitch,
                            label = if (isHi) "फ्लिप" else "Flip",
                            active = watch.isInCall && watch.cameraEnabled,
                            activeColor = Color(0xFF2D2552),
                            inactiveColor = Color(0xFF334155),
                            onClick = { coordinator.switchCamera() },
                            testTag = "watch_flip_camera_button"
                        )
                        CallControlCircle(
                            icon = if (watch.speakerEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            label = if (isHi) "स्पीकर" else "Speaker",
                            active = watch.speakerEnabled,
                            activeColor = Color(0xFF2D2552),
                            inactiveColor = Color(0xFF475569),
                            onClick = { coordinator.toggleSpeaker() },
                            testTag = "watch_speaker_button"
                        )
                        CallControlCircle(
                            icon = if (watch.localScreenSharing) Icons.Default.StopScreenShare else Icons.Default.ScreenShare,
                            label = if (watch.localScreenSharing) {
                                if (isHi) "रोकें" else "Stop"
                            } else {
                                if (isHi) "स्क्रीन" else "Share"
                            },
                            active = !watch.localScreenSharing,
                            activeColor = Color(0xFF7C3AED),
                            inactiveColor = Color(0xFFEA580C),
                            onClick = {
                                if (watch.localScreenSharing) {
                                    coordinator.stopPhoneScreenShare()
                                } else {
                                    runWithCallPermissions { launchScreenSharePrompt() }
                                }
                            },
                            testTag = "watch_screen_share_button"
                        )

                        if (watch.isInCall) {
                            CallControlCircle(
                                icon = Icons.Default.CallEnd,
                                label = if (isHi) "कॉल कट" else "Cut Call",
                                active = false,
                                activeColor = Color(0xFFDC2626),
                                inactiveColor = Color(0xFFDC2626),
                                onClick = { coordinator.endWatchParty() },
                                testTag = "watch_end_call_button"
                            )
                        } else {
                            CallControlCircle(
                                icon = Icons.Default.Call,
                                label = if (isHi) "कॉल" else "Call",
                                active = true,
                                activeColor = Color(0xFF16A34A),
                                inactiveColor = Color(0xFF16A34A),
                                onClick = {
                                    runWithCallPermissions {
                                        val incoming = activeRoom?.takeIf { watch.isIncomingCallFromOther }
                                        if (incoming != null) {
                                            coordinator.joinIncomingWatchParty(incoming)
                                        } else {
                                            coordinator.startWatchParty(
                                                mode = when (selectedTab) {
                                                    WatchStageTab.SCREEN_SHARE -> "SCREEN_SHARE"
                                                    WatchStageTab.MEDIA_PLAYER -> "MEDIA_SYNC"
                                                    WatchStageTab.VIDEO_CALL -> "VIDEO_CALL"
                                                }
                                            )
                                        }
                                    }
                                },
                                testTag = "watch_start_call_button"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StageModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Color(0xFF7C3AED) else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            1.dp,
            if (selected) Color(0xFFC4B5FD) else Color.White.copy(alpha = 0.14f)
        ),
        modifier = modifier.height(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScreenShareMainStage(
    isHi: Boolean,
    otherName: String,
    isInCall: Boolean,
    localScreenSharing: Boolean,
    localScreenTrack: VideoTrack?,
    remoteScreenTrack: VideoTrack?,
    eglContextProvider: () -> EglBase.Context,
    onStartScreenShare: () -> Unit,
    onStopScreenShare: () -> Unit,
    onStartVoiceVideoCall: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            remoteScreenTrack != null -> {
                WebRtcVideoSurface(
                    videoTrack = remoteScreenTrack,
                    eglContextProvider = eglContextProvider,
                    mirror = false,
                    isOverlay = false,
                    scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FIT,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = if (isHi) "📺 $otherName की स्क्रीन लाइव" else "📺 Watching $otherName's Screen",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF4ADE80),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            localScreenSharing -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (localScreenTrack != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.62f)
                                .height(220.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black)
                        ) {
                            WebRtcVideoSurface(
                                videoTrack = localScreenTrack,
                                eglContextProvider = eglContextProvider,
                                mirror = false,
                                isOverlay = false,
                                scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FIT,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF16A34A).copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color(0xFF4ADE80))
                    ) {
                        Text(
                            text = if (isHi) "📡 आपकी स्क्रीन लाइव शेयर हो रही है" else "📡 Sharing Your Phone Screen Live",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4ADE80),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isHi) {
                            "अब अपने फ़ोन में YouTube, Movie, Spotify या कोई भी गाना चलाएं — $otherName लाइव देखेंगे और आपसे बात भी करेंगे!"
                        } else {
                            "Now open YouTube, Netflix, MX Player, Spotify or any Movie on your phone — $otherName sees your screen & talks with you live!"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = onStopScreenShare,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(48.dp).testTag("watch_stop_screen_big")
                    ) {
                        Icon(Icons.Default.StopScreenShare, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isHi) "स्क्रीन शेयर बंद करें" else "Stop Screen Share",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFFEC4899))),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ScreenShare,
                            contentDescription = "Screen Share",
                            tint = Color.White,
                            modifier = Modifier.size(42.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (isHi) {
                            "दिव्यदृष्टि • $otherName के साथ मूवी, YouTube और गाने"
                        } else {
                            "Divydristhi • Watch Movies, YouTube & Songs with $otherName"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isHi) {
                            "अपने फ़ोन की स्क्रीन शेयर करें, साथ में बात करें और साइड में WhatsApp जैसा वीडियो कॉल बबल देखें।"
                        } else {
                            "Share your phone screen live, talk over voice chat, and see each other's faces in the draggable WhatsApp-style side video bubble."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onStartScreenShare,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("watch_start_screen_share_big")
                    ) {
                        Icon(Icons.Default.ScreenShare, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isHi) "📲 फ़ोन की स्क्रीन शेयर करें" else "📲 Share My Phone Screen",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!isInCall) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onStartVoiceVideoCall,
                            border = BorderStroke(1.dp, Color(0xFF4ADE80)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("watch_start_call_secondary")
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = null, tint = Color(0xFF4ADE80))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isHi) "📹 $otherName को वीडियो कॉल करें" else "📹 Start Video Call with $otherName",
                                color = Color(0xFF4ADE80),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun MediaSyncMainStage(
    isHi: Boolean,
    otherName: String,
    urlInput: String,
    onUrlInputChange: (String) -> Unit,
    loadedUrl: String,
    isPlayingSynced: Boolean,
    onLoadAndSync: (String, String) -> Unit,
    onToggleSyncedPlay: () -> Unit
) {
    val effectiveUrl = normalizeWatchUrl(loadedUrl)

    Column(modifier = Modifier.fillMaxSize()) {
        // Synced Link Input & Quick Launchers
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1D1836))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = onUrlInputChange,
                    placeholder = {
                        Text(
                            text = if (isHi) "YouTube या मूवी लिंक पेस्ट करें..." else "Paste YouTube / Movie / Song link...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.5f)
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFA78BFA),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                        cursorColor = Color(0xFFA78BFA)
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            if (urlInput.isNotBlank()) {
                                onLoadAndSync(urlInput, "Synced Video")
                            }
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("watch_media_url_input")
                )
                FilledTonalButton(
                    onClick = {
                        if (urlInput.isNotBlank()) {
                            onLoadAndSync(urlInput, "Synced Video")
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.height(50.dp).testTag("watch_sync_url_button")
                ) {
                    Icon(Icons.Default.Sync, contentDescription = "Sync link", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isHi) "सिंक" else "Sync", fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickMediaChip(
                    icon = Icons.Default.LiveTv,
                    label = "YouTube",
                    onClick = { onLoadAndSync("https://m.youtube.com", "YouTube") }
                )
                QuickMediaChip(
                    icon = Icons.Default.MusicNote,
                    label = if (isHi) "गाने / Music" else "Songs",
                    onClick = { onLoadAndSync("https://music.youtube.com", "YouTube Music") }
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onToggleSyncedPlay,
                    shape = RoundedCornerShape(50),
                    color = if (isPlayingSynced) Color(0xFF16A34A) else Color(0xFF4C1D95),
                    modifier = Modifier.testTag("watch_sync_play_pause")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlayingSynced) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Sync play pause",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isPlayingSynced) {
                                if (isHi) "$otherName के साथ प्ले" else "Synced with $otherName"
                            } else {
                                if (isHi) "साथ चलाएं" else "Play Sync"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Embedded YouTube / Video / Song Cinema WebView
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    id = R.id.watch_together_webview
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val scheme = request?.url?.scheme?.lowercase().orEmpty()
                            return scheme != "http" && scheme != "https"
                        }
                    }
                    tag = effectiveUrl
                    loadUrl(effectiveUrl)
                }
            },
            update = { webView ->
                if (webView.tag != effectiveUrl) {
                    webView.tag = effectiveUrl
                    webView.loadUrl(effectiveUrl)
                }
            },
            onRelease = { webView ->
                runCatching {
                    webView.onPause()
                    webView.stopLoading()
                    webView.webChromeClient = null
                    webView.removeAllViews()
                    webView.destroy()
                }
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}

@Composable
private fun QuickMediaChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFFF472B6), modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun FullVideoCallStage(
    isHi: Boolean,
    otherName: String,
    myName: String,
    isInCall: Boolean,
    remoteFaceTrack: VideoTrack?,
    localFaceTrack: VideoTrack?,
    isFrontCamera: Boolean,
    eglContextProvider: () -> EglBase.Context,
    onStartCall: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (remoteFaceTrack != null) {
            WebRtcVideoSurface(
                videoTrack = remoteFaceTrack,
                eglContextProvider = eglContextProvider,
                mirror = false,
                isOverlay = false,
                scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FILL,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = "📹 $otherName",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .background(Color(0xFF2E1065), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = otherName.take(1).uppercase(),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE9D5FF)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = otherName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isInCall) {
                        if (isHi) "कॉल कनेक्ट हो रही है..." else "Connecting video call..."
                    } else {
                        if (isHi) "वीडियो कॉल शुरू करने के लिए नीचे टैप करें" else "Tap below to start a live face-to-face video call"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                if (!isInCall) {
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = onStartCall,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isHi) "$otherName को वीडियो कॉल करें" else "Video Call $otherName",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Local Self-Camera Mini Preview in Bottom-End Corner (WhatsApp style)
        if (localFaceTrack != null) {
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.85f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp)
                    .size(width = 104.dp, height = 148.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    WebRtcVideoSurface(
                        videoTrack = localFaceTrack,
                        eglContextProvider = eglContextProvider,
                        mirror = isFrontCamera,
                        isOverlay = true,
                        scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FILL,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp)
                    ) {
                        Text(
                            text = myName.take(10),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * WhatsApp-style Floating Draggable Side Video Call Card showing BOTH faces
 * (Primary face + Mini stacked self-face) while watching Screen Share, YouTube, Movies, or Songs!
 */
@Composable
private fun WhatsAppSideVideoPipCard(
    isHi: Boolean,
    otherName: String,
    myName: String,
    isInCall: Boolean,
    micEnabled: Boolean,
    cameraEnabled: Boolean,
    swapFaces: Boolean,
    remoteFaceTrack: VideoTrack?,
    localFaceTrack: VideoTrack?,
    isFrontCamera: Boolean,
    eglContextProvider: () -> EglBase.Context,
    onSwapFaces: () -> Unit,
    onCollapse: () -> Unit,
    onCutCall: () -> Unit,
    onStartOrJoinCall: () -> Unit
) {
    val primaryTrack = if (swapFaces) localFaceTrack else remoteFaceTrack
    val secondaryTrack = if (swapFaces) remoteFaceTrack else localFaceTrack
    val primaryMirror = swapFaces && isFrontCamera
    val secondaryMirror = !swapFaces && isFrontCamera
    val primaryLabel = if (swapFaces) myName else otherName
    val secondaryLabel = if (swapFaces) otherName else myName

    Column(
        modifier = Modifier
            .width(132.dp)
            .shadow(14.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF100D1F))
            .clickable {
                if (!isInCall) onStartOrJoinCall() else onSwapFaces()
            },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Primary Face Window (e.g., Other Person's Face)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(Color(0xFF1E1938))
        ) {
            if (primaryTrack != null) {
                WebRtcVideoSurface(
                    videoTrack = primaryTrack,
                    eglContextProvider = eglContextProvider,
                    mirror = primaryMirror,
                    isOverlay = true,
                    scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FILL,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(Color(0xFF7C3AED), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = primaryLabel.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isInCall) {
                            if (swapFaces && !cameraEnabled) {
                                if (isHi) "कैमरा OFF" else "Cam OFF"
                            } else {
                                if (isHi) "जुड़ रहे हैं..." else "Connecting..."
                            }
                        } else {
                            if (isHi) "कॉल के लिए टैप" else "Tap to Call"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isInCall && swapFaces && !cameraEnabled) Color(0xFFFCA5A5) else Color(0xFF4ADE80),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Top mini buttons: Swap faces + Quick Cut (when live) + Minimize bubble
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onSwapFaces,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = "Swap camera view",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                if (isInCall) {
                    Surface(
                        onClick = onCutCall,
                        shape = CircleShape,
                        color = Color(0xFFDC2626),
                        modifier = Modifier
                            .size(26.dp)
                            .testTag("pip_cut_call_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CallEnd,
                                contentDescription = "Cut video call",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                Surface(
                    onClick = onCollapse,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Minimize video bubble",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // Name Pill
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = primaryLabel.take(12),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        // Secondary Face Window (Your Face right below in dual-face side view!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                .background(Color(0xFF231D42))
        ) {
            if (secondaryTrack != null) {
                WebRtcVideoSurface(
                    videoTrack = secondaryTrack,
                    eglContextProvider = eglContextProvider,
                    mirror = secondaryMirror,
                    isOverlay = true,
                    scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FILL,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = when {
                            !isInCall -> if (isHi) "🔒 कैम/माइक OFF" else "🔒 Cam/Mic OFF"
                            !swapFaces && !cameraEnabled -> if (isHi) "🚫 कैमरा OFF" else "🚫 Cam OFF"
                            else -> "📹 $secondaryLabel"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!isInCall || (!swapFaces && !cameraEnabled)) Color(0xFFFCA5A5) else Color.White.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = secondaryLabel.take(10),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
                if (isInCall && !micEnabled) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFDC2626),
                        modifier = Modifier.size(18.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MicOff,
                                contentDescription = "Mic muted",
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlCircle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) activeColor else inactiveColor,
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
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1
        )
    }
}

@Composable
internal fun WebRtcVideoSurface(
    videoTrack: VideoTrack?,
    eglContextProvider: () -> EglBase.Context,
    mirror: Boolean,
    isOverlay: Boolean,
    scalingType: RendererCommon.ScalingType,
    modifier: Modifier = Modifier
) {
    if (videoTrack == null) return
    val eglContext = remember(eglContextProvider) { eglContextProvider() }
    var rendererRef by remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    var attachedTrack by remember { mutableStateOf<VideoTrack?>(null) }

    DisposableEffect(videoTrack, rendererRef) {
        val renderer = rendererRef
        if (renderer != null) {
            runCatching { videoTrack.addSink(renderer) }
            attachedTrack = videoTrack
        }
        onDispose {
            if (renderer != null) {
                runCatching { videoTrack.removeSink(renderer) }
            }
            if (attachedTrack == videoTrack) {
                attachedTrack = null
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            val inflated = runCatching {
                LayoutInflater.from(ctx).inflate(R.layout.view_webrtc_surface, null) as SurfaceViewRenderer
            }.getOrElse {
                SurfaceViewRenderer(ctx).apply { id = R.id.webrtc_video_surface }
            }
            inflated.apply {
                runCatching { init(eglContext, null) }
                setEnableHardwareScaler(!com.example.watch.WatchWebRtcManager.isRunningOnEmulator())
                setMirror(mirror)
                setScalingType(scalingType)
                setZOrderMediaOverlay(isOverlay)
                rendererRef = this
            }
        },
        update = { view ->
            view.setMirror(mirror)
            view.setScalingType(scalingType)
        },
        onRelease = { view ->
            runCatching { attachedTrack?.removeSink(view) }
            runCatching { videoTrack.removeSink(view) }
            attachedTrack = null
            runCatching { view.clearImage() }
            runCatching { view.release() }
            if (rendererRef === view) {
                rendererRef = null
            }
        },
        modifier = modifier
    )
}

private fun normalizeWatchUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return "https://m.youtube.com"
    val lower = trimmed.lowercase()
    // Block unsafe or non-web URI schemes
    if (lower.startsWith("javascript:") ||
        lower.startsWith("file:") ||
        lower.startsWith("content:") ||
        lower.startsWith("data:") ||
        lower.startsWith("intent:")
    ) {
        return "https://m.youtube.com"
    }
    val withScheme = if (lower.startsWith("http://") || lower.startsWith("https://")) {
        trimmed
    } else if (trimmed.contains("://")) {
        return "https://m.youtube.com"
    } else {
        "https://$trimmed"
    }
    // Keep YouTube mobile web URLs clean so full player & song playback work smoothly
    return when {
        withScheme.contains("youtu.be/", ignoreCase = true) -> {
            val id = withScheme.substringAfter("youtu.be/").substringBefore("?").substringBefore("/")
            if (id.isNotBlank()) "https://m.youtube.com/watch?v=$id" else withScheme
        }
        withScheme.contains("www.youtube.com/", ignoreCase = true) -> {
            withScheme.replace("www.youtube.com/", "m.youtube.com/", ignoreCase = true)
        }
        else -> withScheme
    }
}
