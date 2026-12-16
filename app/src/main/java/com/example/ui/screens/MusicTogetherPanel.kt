package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.music.MusicSyncEngine
import com.example.music.MusicTogetherUiState
import com.example.music.YouTubeMusicConnectedStage
import com.example.music.YouTubeMusicWebHost

private val YtmBg = Color(0xFF030303)
private val YtmHeaderSurface = Color(0xFF121212)
private val YtmElevated = Color(0xFF212121)
private val YtmRed = Color(0xFFFF0033)
private val SyncGreen = Color(0xFF22C55E)
private val YtmTextPrimary = Color(0xFFFFFFFF)
private val YtmTextSecondary = Color(0xFFB3B3B3)

/**
 * Pure, distraction-free YouTube Music Together screen inside Divyadristhi:
 * - Only YouTube Music (`music.youtube.com`) with full access to all songs, playlists, search & mixes.
 * - Real-time bidirectional sync with linked friend + one-tap Join Jam banner.
 * - Screen-off & background-screen playback keep-alive with clean top navigation controls.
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
    modifier: Modifier = Modifier
) {
    val canWebGoBack by YouTubeMusicWebHost.canGoBack.collectAsStateWithLifecycle()

    // Hardware back navigates inside YouTube Music first, then exits cleanly
    BackHandler {
        if (!YouTubeMusicWebHost.goBack()) {
            onBack()
        }
    }

    val initialVideoId = music.currentTrack?.let {
        MusicSyncEngine.extractYouTubeVideoId(it.streamUrl)
            ?: it.id.removePrefix("yt_").takeIf { id -> id.length == 11 }
    }.orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(YtmBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Sleek Single-Row YouTube Music Header (maximizes full-screen YouTube Music space)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(YtmHeaderSurface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = YtmElevated,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("divya_music_back_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isHindi) "वापस जाएं" else "Back",
                        tint = YtmTextPrimary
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
                            .background(YtmRed)
                    )
                    Text(
                        text = "YouTube Music",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = YtmTextPrimary,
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
                            tint = YtmTextSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isHindi) "साथ सुनने के लिए फ़ोन लिंक करें"
                            else "Link friend in Settings to listen together",
                            style = MaterialTheme.typography.labelSmall,
                            color = YtmTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Compact Browser Controls directly in Header
            IconButton(
                onClick = { YouTubeMusicWebHost.goBack() },
                enabled = canWebGoBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("ytm_web_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = if (isHindi) "YouTube Music में पीछे जाएं" else "Back in YouTube Music",
                    tint = if (canWebGoBack) YtmTextPrimary else YtmTextPrimary.copy(alpha = 0.28f),
                    modifier = Modifier.size(26.dp)
                )
            }

            IconButton(
                onClick = { YouTubeMusicWebHost.goHome() },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("ytm_web_home_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = if (isHindi) "YouTube Music होम" else "YouTube Music Home",
                    tint = YtmTextPrimary,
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
                        contentDescription = if (isHindi) "संगीत बंद करें" else "Stop Music",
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
                        contentDescription = if (isHindi) "रीलोड करें" else "Reload YouTube Music",
                        tint = YtmTextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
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
                            text = if (isHindi) "${music.lastActionByName.ifBlank { friendName }} गाना सुन रहे हैं"
                            else "${music.lastActionByName.ifBlank { friendName }} is listening now",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = YtmTextPrimary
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

        // 3. Full-Screen Connected YouTube Music Stage (100% of remaining viewport)
        YouTubeMusicConnectedStage(
            initialVideoId = initialVideoId,
            isHindi = isHindi,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}

/**
 * Compact persistent floating YouTube Music mini-player bar shown across other app screens
 * whenever YouTube Music Together is actively playing in the background.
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
        border = BorderStroke(1.dp, YtmRed.copy(alpha = 0.65f)),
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
                        .background(YtmElevated),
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
                            tint = YtmRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = YtmTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (music.isPlaying) {
                            if (isHindi) "🔴 YouTube Music चालू • खोलने के लिए टैप करें"
                            else "🔴 YouTube Music Playing • Tap to open"
                        } else {
                            if (isHindi) "⏸ YouTube Music रुका हुआ • टैप करें"
                            else "⏸ YouTube Music Paused • Tap to open"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (music.isPlaying) SyncGreen else YtmTextSecondary,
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
                    tint = YtmTextPrimary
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
                    tint = YtmTextPrimary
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
                    tint = YtmTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
