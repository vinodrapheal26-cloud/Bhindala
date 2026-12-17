package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.music.MusicSyncEngine
import com.example.music.MusicTogetherUiState
import com.example.music.YouTubeMusicConnectedStage
import com.example.music.YouTubeMusicWebHost

private val StudioBg = Color(0xFF08080C)
private val StudioHeaderSurface = Color(0xFF121218)
private val StudioElevated = Color(0xFF1E1E28)
private val StudioAccent = Color(0xFFFF0033)
private val MusicFeelAccent = Color(0xFFE11D48)
private val SyncGreen = Color(0xFF22C55E)
private val TextPrimary = Color(0xFFFFFFFF)
private val TextSecondary = Color(0xFFB4B4C0)

private data class QuickSearchMood(
    val labelEn: String,
    val labelHi: String,
    val query: String
)

private val QUICK_SEARCH_MOODS = listOf(
    QuickSearchMood("Trending Songs", "ट्रेंडिंग गाने", "trending hindi songs 2025"),
    QuickSearchMood("Bollywood Hits", "बॉलीवुड हिट्स", "top bollywood songs"),
    QuickSearchMood("Arijit Singh", "अरिजीत सिंह", "arijit singh best songs"),
    QuickSearchMood("Slowed & Lo-Fi", "लो-फ़ाई म्यूज़िक", "hindi slowed reverb lofi songs"),
    QuickSearchMood("Bhajan & Peace", "भजन व सुकून", "krishna bhajan peaceful")
)

/**
 * Full YouTube & Music Player Together Studio inside Divyadristhi:
 * - Connects to full YouTube (`m.youtube.com`) so EVERY video, song, remix & playlist is playable.
 * - Instant 1-tap toggle between **Video View** and **Music Feel Player View** without stopping audio.
 * - Real-time bidirectional two-phone sync + Lock-Screen / Back-Navigation keep-alive playback.
 */
@Composable
fun MusicTogetherStudioContent(
    music: MusicTogetherUiState,
    isLinked: Boolean,
    isHindi: Boolean,
    friendName: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onJoinFriendActiveMusic: () -> Unit,
    onStopSession: () -> Unit,
    onTogglePlayPause: () -> Unit = {},
    onSeekTo: (Long) -> Unit = {},
    onSkipNext: () -> Unit = {},
    onSkipPrevious: () -> Unit = {},
    onSearchQuery: (String) -> Unit = { YouTubeMusicWebHost.search(it) },
    modifier: Modifier = Modifier
) {
    val canWebGoBack by YouTubeMusicWebHost.canGoBack.collectAsStateWithLifecycle()
    var isMusicFeelMode by rememberSaveable { mutableStateOf(false) }

    // Hardware back returns from Music Feel -> Video, steps back inside YouTube browser, then exits studio cleanly
    BackHandler {
        when {
            isMusicFeelMode -> isMusicFeelMode = false
            YouTubeMusicWebHost.goBack() -> Unit
            else -> onBack()
        }
    }

    val initialVideoId = music.currentTrack?.let {
        MusicSyncEngine.extractYouTubeVideoId(it.streamUrl)
            ?: it.id.removePrefix("yt_").takeIf { id -> id.length == 11 }
    }.orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Sleek Top Studio Header + Mode Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioHeaderSurface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = StudioElevated,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("divya_music_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isHindi) "वापस जाएं" else "Back",
                            tint = TextPrimary
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .let { base ->
                            if (!isLinked) {
                                base
                                    .clickable(onClick = onOpenSettings)
                                    .testTag("music_link_friend_pill")
                            } else {
                                base
                            }
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (isMusicFeelMode) MusicFeelAccent else StudioAccent)
                        )
                        Text(
                            text = if (isHindi) "YouTube व म्यूज़िक" else "YouTube & Music",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isLinked) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(SyncGreen)
                            )
                            Text(
                                text = if (isHindi) "$friendName के साथ लाइव सिंक • स्क्रीन-ऑफ"
                                else "Live Sync with $friendName • Screen-Off",
                                style = MaterialTheme.typography.labelSmall,
                                color = SyncGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isHindi) "साथ सुनने के लिए फ़ोन लिंक करें"
                                else "Link friend in Settings to listen together",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Compact Browser Navigation Controls directly in Header
                IconButton(
                    onClick = {
                        if (isMusicFeelMode) isMusicFeelMode = false
                        YouTubeMusicWebHost.goBack()
                    },
                    enabled = canWebGoBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ytm_web_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = if (isHindi) "YouTube में पीछे जाएं" else "Back in YouTube",
                        tint = if (canWebGoBack) TextPrimary else TextPrimary.copy(alpha = 0.28f),
                        modifier = Modifier.size(26.dp)
                    )
                }

                IconButton(
                    onClick = {
                        isMusicFeelMode = false
                        YouTubeMusicWebHost.goHome()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ytm_web_home_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = if (isHindi) "YouTube होम" else "YouTube Home",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (music.isPlaying || music.isWebPlayerMode) {
                    IconButton(
                        onClick = onStopSession,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("music_stop_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = if (isHindi) "संगीत बंद करें" else "Stop Playback",
                            tint = Color(0xFFF87171),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = { YouTubeMusicWebHost.reload() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ytm_web_reload_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = if (isHindi) "रीलोड करें" else "Reload YouTube",
                            tint = TextPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            // Video <-> Music Feel Quick Switch Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { isMusicFeelMode = false },
                    shape = RoundedCornerShape(50),
                    color = if (!isMusicFeelMode) StudioAccent else StudioElevated,
                    border = BorderStroke(
                        1.dp,
                        if (!isMusicFeelMode) StudioAccent else Color.White.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("music_mode_video_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.OndemandVideo,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isHindi) "वीडियो व सर्च" else "YouTube Video",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = { isMusicFeelMode = true },
                    shape = RoundedCornerShape(50),
                    color = if (isMusicFeelMode) MusicFeelAccent else StudioElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isMusicFeelMode) MusicFeelAccent else Color.White.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("music_mode_feel_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Headphones,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isHindi) "म्यूज़िक प्लेयर फील" else "Music Feel",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. Friend Playing Live Jam Join Banner (shown when friend is listening and you haven't joined yet)
        if (music.isFriendCurrentlyPlaying && !music.isPlaying && music.currentTrack != null) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF10341E)),
                border = BorderStroke(1.dp, SyncGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("music_join_friend_banner_ytm")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = SyncGreen,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHindi) "${music.lastActionByName.ifBlank { friendName }} सुन रहे हैं"
                            else "${music.lastActionByName.ifBlank { friendName }} is listening now",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary
                        )
                        Text(
                            text = music.currentTrack.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA7F3D0),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onJoinFriendActiveMusic,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SyncGreen,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("music_join_friend_btn_ytm")
                    ) {
                        Text(
                            text = if (isHindi) "साथ सुनें" else "Join Jam",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // 3. Connected YouTube Stage (kept continuously attached so toggling Video <-> Music Feel NEVER drops audio!)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            YouTubeMusicConnectedStage(
                initialVideoId = initialVideoId,
                isHindi = isHindi,
                modifier = Modifier.fillMaxSize()
            )

            if (isMusicFeelMode) {
                MusicFeelPlayerStage(
                    music = music,
                    isLinked = isLinked,
                    isHindi = isHindi,
                    friendName = friendName,
                    onTogglePlayPause = onTogglePlayPause,
                    onSeekTo = onSeekTo,
                    onSkipNext = onSkipNext,
                    onSkipPrevious = onSkipPrevious,
                    onSearchAndOpenVideo = { q ->
                        onSearchQuery(q)
                        isMusicFeelMode = false
                    },
                    onSwitchToVideo = { isMusicFeelMode = false },
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(2f)
                )
            }
        }
    }
}

/**
 * Immersive Audio-Player Studio rendered over the live YouTube stage whenever the user selects
 * **Music Feel** mode. Audio stays live seamlessly through WebView + ForegroundService so users can
 * lock their phone screen or press Back and continue listening with real-time friend sync.
 */
@Composable
private fun MusicFeelPlayerStage(
    music: MusicTogetherUiState,
    isLinked: Boolean,
    isHindi: Boolean,
    friendName: String,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSearchAndOpenVideo: (String) -> Unit,
    onSwitchToVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var searchInput by rememberSaveable { mutableStateOf("") }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosMs by remember { mutableFloatStateOf(0f) }

    val pulseTransition = rememberInfiniteTransition(label = "music_feel_pulse")
    val barScale by pulseTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar_scale"
    )

    val track = music.currentTrack
    val totalMs = music.durationMs.coerceAtLeast(track?.durationSec?.times(1000L) ?: 0L)
    val displayPosMs = if (isScrubbing) scrubPosMs.toLong() else music.currentPositionMs.coerceAtLeast(0L)

    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF280B18),
                        Color(0xFF131320),
                        Color(0xFF07070B)
                    )
                )
            )
            // Consume pointer gestures so the live YouTube WebView underneath doesn't receive stray taps
            .pointerInput(Unit) { }
            .testTag("music_feel_stage"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Quick Search YouTube right from Music Feel View
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchInput,
                    onValueChange = { searchInput = it },
                    placeholder = {
                        Text(
                            text = if (isHindi) "गाना या वीडियो खोजें..." else "Search songs or videos on YouTube...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (searchInput.isNotBlank()) {
                                focusManager.clearFocus()
                                onSearchAndOpenVideo(searchInput)
                            }
                        }
                    ),
                    shape = RoundedCornerShape(50),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MusicFeelAccent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedContainerColor = Color(0xFF161622),
                        unfocusedContainerColor = Color(0xFF14141E),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("yt_music_feel_search_input")
                )
                Button(
                    onClick = {
                        if (searchInput.isNotBlank()) {
                            focusManager.clearFocus()
                            onSearchAndOpenVideo(searchInput)
                        } else {
                            onSwitchToVideo()
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MusicFeelAccent,
                        contentColor = TextPrimary
                    ),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("yt_music_feel_search_btn")
                ) {
                    Text(
                        text = if (isHindi) "खोजें" else "Search",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (track == null) {
                // Empty State — Invite user to pick any song/video from YouTube or tap quick genre chips
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = CircleShape,
                    color = MusicFeelAccent.copy(alpha = 0.18f),
                    border = BorderStroke(1.5.dp, MusicFeelAccent.copy(alpha = 0.55f)),
                    modifier = Modifier.size(116.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Headphones,
                            contentDescription = null,
                            tint = Color(0xFFFDA4AF),
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }
                Text(
                    text = if (isHindi) "हर गाना और वीडियो, म्यूज़िक फील के साथ"
                    else "Every YouTube Song & Video, Music Player Feel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isHindi) "YouTube से कोई भी गाना या वीडियो चलाएँ — स्क्रीन ऑफ करके या Back दबाकर भी सुनें।"
                    else "Pick any track or video from YouTube — keep listening cleanly with screen OFF or Back.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_SEARCH_MOODS.forEach { mood ->
                        FilterChip(
                            selected = false,
                            onClick = { onSearchAndOpenVideo(mood.query) },
                            label = {
                                Text(
                                    text = if (isHindi) mood.labelHi else mood.labelEn,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = StudioElevated,
                                labelColor = TextPrimary
                            )
                        )
                    }
                }
                Button(
                    onClick = onSwitchToVideo,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioAccent,
                        contentColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("music_feel_open_youtube_btn")
                ) {
                    Icon(Icons.Default.OndemandVideo, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "YouTube खोलें और गाना चुनें" else "Browse YouTube & Pick Video",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else {
                // Active Music Player Studio Card
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF14141D)),
                    border = BorderStroke(
                        1.5.dp,
                        if (music.isPlaying) MusicFeelAccent.copy(alpha = 0.7f * barScale)
                        else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .heightIn(max = 176.dp)
                        .aspectRatio(1.35f)
                        .shadow(14.dp, RoundedCornerShape(22.dp))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (track.artworkUrl.isNotBlank()) {
                            AsyncImage(
                                model = track.artworkUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF4C0519), Color(0xFF1E1B4B))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = Color(0xFFFDA4AF),
                                    modifier = Modifier.size(64.dp)
                                )
                            }
                        }

                        // Subtle live status pill at bottom-start of album cover
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (music.isPlaying) Icons.Default.GraphicEq else Icons.Default.Pause,
                                    contentDescription = null,
                                    tint = if (music.isPlaying) SyncGreen else TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (music.isPlaying) {
                                        if (isHindi) "म्यूज़िक मोड चालू" else "Music Mode Live"
                                    } else {
                                        if (isHindi) "रुका हुआ" else "Paused"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }

                // Track Title + Channel/Artist
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = track.artist.ifBlank { "YouTube" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                // Sync & Screen-Off Badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isLinked) SyncGreen.copy(alpha = 0.14f) else StudioElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isLinked) SyncGreen.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (isLinked) SyncGreen else Color(0xFFFDA4AF),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when {
                                isLinked && isHindi -> "$friendName के साथ सिंक • स्क्रीन-ऑफ व बैक चालू"
                                isLinked -> "Synced with $friendName • Screen-Off & Back Active"
                                isHindi -> "स्क्रीन-ऑफ व बैकग्राउंड ऑडियो चालू"
                                else -> "Screen-Off & Back Background Playback Active"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isLinked) Color(0xFF86EFAC) else TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Scrubbable Seek Bar + Timestamps
                Column(modifier = Modifier.fillMaxWidth()) {
                    val sliderMax = totalMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = displayPosMs.toFloat().coerceIn(0f, sliderMax),
                        onValueChange = { next ->
                            isScrubbing = true
                            scrubPosMs = next
                        },
                        onValueChangeFinished = {
                            val target = scrubPosMs.toLong()
                            isScrubbing = false
                            onSeekTo(target)
                        },
                        valueRange = 0f..sliderMax,
                        enabled = totalMs > 0L,
                        colors = SliderDefaults.colors(
                            thumbColor = MusicFeelAccent,
                            activeTrackColor = MusicFeelAccent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("music_feel_seek_slider")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = MusicSyncEngine.formatDurationMs(displayPosMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = MusicSyncEngine.formatDurationMs(totalMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                // Primary Audio Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("music_feel_prev_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = if (isHindi) "पिछला गाना" else "Previous",
                            tint = TextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            onSeekTo((music.currentPositionMs - 10_000L).coerceAtLeast(0L))
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("music_feel_rewind_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay10,
                            contentDescription = if (isHindi) "10 सेकंड पीछे" else "Rewind 10 seconds",
                            tint = TextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = MusicFeelAccent,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .size(68.dp)
                            .testTag("music_feel_play_pause_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (music.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (music.isPlaying) "Pause" else "Play",
                                tint = TextPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val nextPos = music.currentPositionMs + 10_000L
                            onSeekTo(if (totalMs > 0L) nextPos.coerceAtMost(totalMs) else nextPos)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("music_feel_forward_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Forward10,
                            contentDescription = if (isHindi) "10 सेकंड आगे" else "Forward 10 seconds",
                            tint = TextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("music_feel_next_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = if (isHindi) "अगला गाना" else "Next",
                            tint = TextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Quick Switch back to Video screen
                Surface(
                    onClick = onSwitchToVideo,
                    shape = RoundedCornerShape(50),
                    color = StudioElevated,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("music_feel_switch_video_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.OndemandVideo,
                            contentDescription = null,
                            tint = Color(0xFFFDA4AF),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isHindi) "YouTube वीडियो देखें / और गाना खोजें" else "Watch Video / Browse YouTube",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact persistent floating Music Mini-Player Bar shown across other app screens whenever
 * audio playback is running in the background after pressing Back.
 */
@Composable
fun GlobalMusicMiniPlayerBar(
    music: MusicTogetherUiState,
    isHindi: Boolean,
    onOpenMusicTogether: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = music.currentTrack ?: return
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF18181B)),
        border = BorderStroke(1.dp, MusicFeelAccent.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("global_music_mini_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenMusicTogether)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("global_music_mini_open_area"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioElevated),
                    contentAlignment = Alignment.Center
                ) {
                    if (track.artworkUrl.isNotBlank()) {
                        AsyncImage(
                            model = track.artworkUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = if (music.isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = MusicFeelAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (music.isPlaying) {
                            if (isHindi) "🎧 बैकग्राउंड में चालू • खोलने के लिए टैप करें"
                            else "🎧 Playing in Background • Tap to open"
                        } else {
                            if (isHindi) "⏸ संगीत रुका हुआ • खोलने के लिए टैप करें"
                            else "⏸ Paused • Tap to open"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (music.isPlaying) SyncGreen else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mini_music_play_pause_btn")
            ) {
                Icon(
                    imageVector = if (music.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (music.isPlaying) "Pause" else "Play",
                    tint = TextPrimary
                )
            }
            IconButton(
                onClick = onSkipNext,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mini_music_next_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Next",
                    tint = TextPrimary
                )
            }
            IconButton(
                onClick = onStop,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mini_music_stop_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Stop music",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
