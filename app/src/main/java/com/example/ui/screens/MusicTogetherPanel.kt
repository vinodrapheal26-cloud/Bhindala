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
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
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
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.example.music.SyncedYouTubePlaylist
import com.example.music.YOUTUBE_LIKED_PLAYLIST_ID
import com.example.music.YTM_HISTORY_URL
import com.example.music.YTM_LIBRARY_URL
import com.example.music.YTM_LIKED_URL
import com.example.music.YTM_PLAYLISTS_URL
import com.example.music.YTM_WATCH_LATER_URL
import com.example.music.YouTubeLibraryItem
import com.example.music.YouTubeMusicConnectedStage
import com.example.music.YouTubeMusicWebHost
import com.example.music.buildYouTubePlaylistUrl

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

private val LibraryAccent = Color(0xFF2563EB)

private enum class MusicStudioTab {
    VIDEO,
    MUSIC_FEEL,
    LIBRARY
}

/**
 * Full YouTube & Music Player Together Studio inside Divyadristhi:
 * - Connects to full YouTube (`m.youtube.com`) so EVERY video, song, remix & playlist is playable.
 * - Instant 1-tap toggle between **Video View**, **Music Feel Player View**, and **My Library** (synced same Gmail).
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
    onConnectOrSyncYouTubeLibrary: () -> Unit = {},
    onDisconnectYouTubeLibrary: () -> Unit = {},
    onOpenSyncedPlaylist: (String, String) -> Unit = { _, _ -> },
    onCloseSelectedPlaylist: () -> Unit = {},
    onPlayLibraryItem: (YouTubeLibraryItem) -> Unit = {},
    onOpenYouTubeSection: (String) -> Unit = {},
    onOpenYouTubePlaylist: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val canWebGoBack by YouTubeMusicWebHost.canGoBack.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var activeTab by rememberSaveable { mutableStateOf(MusicStudioTab.VIDEO) }

    // Hardware back returns from playlist drill-down -> Library -> Video, steps back inside YouTube browser, then exits studio cleanly
    BackHandler {
        when {
            activeTab == MusicStudioTab.LIBRARY && music.youTubeAccountSync.selectedPlaylistId != null -> {
                onCloseSelectedPlaylist()
            }
            activeTab != MusicStudioTab.VIDEO -> activeTab = MusicStudioTab.VIDEO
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
                                .background(
                                    when (activeTab) {
                                        MusicStudioTab.VIDEO -> StudioAccent
                                        MusicStudioTab.MUSIC_FEEL -> MusicFeelAccent
                                        MusicStudioTab.LIBRARY -> LibraryAccent
                                    }
                                )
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
                        if (activeTab != MusicStudioTab.VIDEO) activeTab = MusicStudioTab.VIDEO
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
                        activeTab = MusicStudioTab.VIDEO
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

            // Video <-> Music Feel <-> My Library Quick Switch Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = { activeTab = MusicStudioTab.VIDEO },
                    shape = RoundedCornerShape(50),
                    color = if (activeTab == MusicStudioTab.VIDEO) StudioAccent else StudioElevated,
                    border = BorderStroke(
                        1.dp,
                        if (activeTab == MusicStudioTab.VIDEO) StudioAccent else Color.White.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("music_mode_video_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.OndemandVideo,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isHindi) "वीडियो" else "Video",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = { activeTab = MusicStudioTab.MUSIC_FEEL },
                    shape = RoundedCornerShape(50),
                    color = if (activeTab == MusicStudioTab.MUSIC_FEEL) MusicFeelAccent else StudioElevated,
                    border = BorderStroke(
                        1.dp,
                        if (activeTab == MusicStudioTab.MUSIC_FEEL) MusicFeelAccent else Color.White.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("music_mode_feel_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Headphones,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isHindi) "म्यूज़िक फील" else "Music Feel",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = { activeTab = MusicStudioTab.LIBRARY },
                    shape = RoundedCornerShape(50),
                    color = if (activeTab == MusicStudioTab.LIBRARY) LibraryAccent else StudioElevated,
                    border = BorderStroke(
                        1.dp,
                        if (activeTab == MusicStudioTab.LIBRARY) LibraryAccent else Color.White.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("music_mode_library_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LibraryMusic,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isHindi) "लाइब्रेरी" else "My Library",
                            style = MaterialTheme.typography.labelMedium,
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

        // 3. Connected YouTube Stage (kept continuously attached so toggling tabs NEVER drops audio!)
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

            when (activeTab) {
                MusicStudioTab.MUSIC_FEEL -> {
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
                            activeTab = MusicStudioTab.VIDEO
                        },
                        onSwitchToVideo = { activeTab = MusicStudioTab.VIDEO },
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(2f)
                    )
                }

                MusicStudioTab.LIBRARY -> {
                    YouTubeConnectedLibraryStage(
                        music = music,
                        isHindi = isHindi,
                        onConnectOrSync = onConnectOrSyncYouTubeLibrary,
                        onDisconnect = onDisconnectYouTubeLibrary,
                        onOpenSyncedPlaylist = onOpenSyncedPlaylist,
                        onCloseSelectedPlaylist = onCloseSelectedPlaylist,
                        onPlayLibraryItem = { item ->
                            onPlayLibraryItem(item)
                            activeTab = MusicStudioTab.VIDEO
                        },
                        onOpenSection = { url ->
                            onOpenYouTubeSection(url)
                            activeTab = MusicStudioTab.VIDEO
                        },
                        onOpenRealYouTubeApp = {
                            runCatching {
                                val ytIntent = context.packageManager
                                    .getLaunchIntentForPackage("com.google.android.youtube")
                                if (ytIntent != null) {
                                    ytIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(ytIntent)
                                } else {
                                    val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(YTM_LIBRARY_URL))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(fallback)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(2f)
                    )
                }

                MusicStudioTab.VIDEO -> Unit
            }
        }
    }
}

private data class LibraryShortcutItem(
    val titleEn: String,
    val titleHi: String,
    val subtitleEn: String,
    val subtitleHi: String,
    val url: String,
    val icon: ImageVector,
    val accentColor: Color,
    val testTag: String
)

private val LIBRARY_SHORTCUTS = listOf(
    LibraryShortcutItem(
        titleEn = "My Playlists",
        titleHi = "मेरी प्लेलिस्ट",
        subtitleEn = "Saved in YouTube",
        subtitleHi = "YouTube से सेव्ड",
        url = YTM_PLAYLISTS_URL,
        icon = Icons.AutoMirrored.Filled.PlaylistPlay,
        accentColor = Color(0xFF3B82F6),
        testTag = "yt_section_playlists_btn"
    ),
    LibraryShortcutItem(
        titleEn = "Liked Songs",
        titleHi = "लाइक किए गाने",
        subtitleEn = "Your liked list",
        subtitleHi = "आपकी पसंद",
        url = YTM_LIKED_URL,
        icon = Icons.Default.Favorite,
        accentColor = Color(0xFFE11D48),
        testTag = "yt_section_liked_btn"
    ),
    LibraryShortcutItem(
        titleEn = "Watch Later",
        titleHi = "बाद में देखें",
        subtitleEn = "Saved queue",
        subtitleHi = "सेव की गई लिस्ट",
        url = YTM_WATCH_LATER_URL,
        icon = Icons.Default.WatchLater,
        accentColor = Color(0xFFF59E0B),
        testTag = "yt_section_watch_later_btn"
    ),
    LibraryShortcutItem(
        titleEn = "History",
        titleHi = "हिस्ट्री",
        subtitleEn = "Recently played",
        subtitleHi = "हाल ही में सुना",
        url = YTM_HISTORY_URL,
        icon = Icons.Default.History,
        accentColor = Color(0xFF10B981),
        testTag = "yt_section_history_btn"
    )
)

/**
 * Connected Real YouTube Library stage powered by the official YouTube Data API v3 +
 * incremental read-only OAuth (`youtube.readonly`) + offline Room caching.
 * Includes a drill-down view for any playlist and Liked Songs / Videos.
 */
@Composable
private fun YouTubeConnectedLibraryStage(
    music: MusicTogetherUiState,
    isHindi: Boolean,
    onConnectOrSync: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenSyncedPlaylist: (String, String) -> Unit,
    onCloseSelectedPlaylist: () -> Unit,
    onPlayLibraryItem: (YouTubeLibraryItem) -> Unit,
    onOpenSection: (String) -> Unit,
    onOpenRealYouTubeApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val syncState = music.youTubeAccountSync
    val playlists = music.syncedYouTubePlaylists
    val emailLabel = syncState.firebaseEmail.ifBlank {
        if (isHindi) "आपका Gmail अकाउंट" else "Your Gmail account"
    }
    val selectedId = syncState.selectedPlaylistId
    val hasAnyData = playlists.isNotEmpty() || syncState.likedItems.isNotEmpty()
    val isConnected = syncState.hasOAuthAccess && !syncState.needsReconnect

    Box(
        modifier = modifier
            .pointerInput(Unit) { }
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0E1322),
                        StudioBg,
                        Color(0xFF0B0E17)
                    )
                )
            )
    ) {
        if (selectedId != null) {
            YouTubePlaylistItemsDrillDown(
                playlistId = selectedId,
                title = syncState.selectedPlaylistTitle.ifBlank {
                    if (selectedId == YOUTUBE_LIKED_PLAYLIST_ID) {
                        if (isHindi) "लाइक किए गाने" else "Liked Songs & Videos"
                    } else {
                        if (isHindi) "YouTube प्लेलिस्ट" else "YouTube Playlist"
                    }
                },
                items = syncState.selectedPlaylistItems,
                isLoading = syncState.isLoadingItems,
                errorMessage = syncState.itemsErrorMessage,
                isUsingOfflineCache = syncState.isUsingOfflineCache,
                isHindi = isHindi,
                onBack = onCloseSelectedPlaylist,
                onRefresh = {
                    val label = syncState.selectedPlaylistTitle.ifBlank {
                        if (selectedId == YOUTUBE_LIKED_PLAYLIST_ID) "Liked Songs & Videos" else "YouTube Playlist"
                    }
                    onOpenSyncedPlaylist(selectedId, label)
                },
                onRetryOrConnect = {
                    val label = syncState.selectedPlaylistTitle.ifBlank {
                        if (selectedId == YOUTUBE_LIKED_PLAYLIST_ID) "Liked Songs & Videos" else "YouTube Playlist"
                    }
                    onOpenSyncedPlaylist(selectedId, label)
                },
                onOpenInYouTubeBrowser = {
                    val targetUrl = if (selectedId == YOUTUBE_LIKED_PLAYLIST_ID) {
                        YTM_LIKED_URL
                    } else {
                        buildYouTubePlaylistUrl(selectedId)
                    }
                    onOpenSection(targetUrl)
                },
                onPlayItem = onPlayLibraryItem,
                modifier = Modifier.fillMaxSize()
            )
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Official YouTube Data API v3 / Incremental OAuth Account Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF161B2A),
                border = BorderStroke(
                    1.dp,
                    when {
                        isConnected -> SyncGreen.copy(alpha = 0.45f)
                        syncState.isUsingOfflineCache -> Color(0xFFF59E0B).copy(alpha = 0.45f)
                        else -> Color.White.copy(alpha = 0.14f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally)
                    .testTag("yt_library_account_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (syncState.avatarUrl.startsWith("https://")) {
                            AsyncImage(
                                model = syncState.avatarUrl,
                                contentDescription = if (isHindi) "YouTube प्रोफाइल फोटो" else "YouTube profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(StudioElevated)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isConnected -> SyncGreen.copy(alpha = 0.18f)
                                            syncState.isUsingOfflineCache -> Color(0xFFF59E0B).copy(alpha = 0.18f)
                                            else -> LibraryAccent.copy(alpha = 0.2f)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    tint = when {
                                        isConnected -> SyncGreen
                                        syncState.isUsingOfflineCache -> Color(0xFFFBBF24)
                                        else -> Color(0xFF93C5FD)
                                    },
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = when {
                                        isConnected && isHindi -> "YouTube लाइब्रेरी कनेक्टेड"
                                        isConnected -> "YouTube Library Connected"
                                        syncState.needsReconnect && isHindi -> "फिर से कनेक्ट करें"
                                        syncState.needsReconnect -> "Reconnect YouTube"
                                        isHindi -> "YouTube लाइब्रेरी सिंक करें"
                                        else -> "Sync YouTube Library"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isConnected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = if (isHindi) "कनेक्टेड" else "Connected",
                                        tint = SyncGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = emailLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isConnected) Color(0xFF86EFAC) else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    isConnected && isHindi -> "रीड-ओनली YouTube API से प्लेलिस्ट व लाइक गाने सिंक होते हैं"
                                    isConnected -> "Read-only YouTube API syncs playlists & liked songs safely"
                                    syncState.isUsingOfflineCache && isHindi -> "ऑफ़लाइन सेव्ड कैश दिख रहा है — अपडेट करने के लिए कनेक्ट करें"
                                    syncState.isUsingOfflineCache -> "Showing offline Room cache — connect to refresh"
                                    isHindi -> "केवल लाइब्रेरी खोलने पर ही read-only अनुमति मांगी जाएगी"
                                    else -> "Requests read-only access only when you tap Connect"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Button(
                        onClick = onConnectOrSync,
                        enabled = !syncState.isSyncing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isConnected) LibraryAccent else StudioAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag(if (isConnected) "yt_sync_library_btn" else "yt_connect_account_btn")
                    ) {
                        if (syncState.isSyncing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isConnected) Icons.Default.Sync else Icons.Default.Link,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                syncState.isSyncing && isHindi -> "सिंक हो रहा है..."
                                syncState.isSyncing -> "Syncing..."
                                isConnected && isHindi -> "प्लेलिस्ट अभी सिंक करें"
                                isConnected -> "Sync Now"
                                syncState.needsReconnect && isHindi -> "YouTube से फिर कनेक्ट करें"
                                syncState.needsReconnect -> "Reconnect YouTube"
                                isHindi -> "YouTube लाइब्रेरी कनेक्ट करें"
                                else -> "Connect YouTube Library"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenRealYouTubeApp,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("yt_open_real_app_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "YouTube ऐप" else "YouTube App",
                                color = TextPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isConnected || syncState.signedIn || hasAnyData) {
                            OutlinedButton(
                                onClick = onDisconnect,
                                border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("yt_disconnect_account_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LinkOff,
                                    contentDescription = null,
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isHindi) "डिस्कनेक्ट" else "Disconnect",
                                    color = Color(0xFFFCA5A5),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 2. API Error / Quota / Permission Fallback / Offline Cache Banner
            val bannerMessage = syncState.errorMessage?.takeIf { it.isNotBlank() }
                ?: if (syncState.isUsingOfflineCache && !isConnected && hasAnyData) {
                    if (isHindi) "ऑफ़लाइन कैश दिख रहा है। ताज़ा प्लेलिस्ट के लिए YouTube कनेक्ट करें।"
                    else "Showing offline Room cache. Connect YouTube to refresh your library."
                } else null

            if (bannerMessage != null) {
                val isOfflineOnly = syncState.isUsingOfflineCache && !syncState.permissionDeniedFallback && syncState.errorMessage == null
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isOfflineOnly) Color(0xFF2B210E) else Color(0xFF2E1418),
                    border = BorderStroke(
                        1.dp,
                        if (isOfflineOnly) Color(0xFFF59E0B).copy(alpha = 0.6f) else Color(0xFFF87171).copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .align(Alignment.CenterHorizontally)
                        .testTag("yt_library_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isOfflineOnly) Icons.Default.CloudOff else Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = if (isOfflineOnly) Color(0xFFFBBF24) else Color(0xFFFCA5A5),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = bannerMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onConnectOrSync,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("yt_library_retry_btn")
                        ) {
                            Text(
                                text = if (isHindi) "पुनः प्रयास" else "Retry",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // 3. Quick Real YouTube App Synced Sections (2x2 Grid)
            Text(
                text = if (isHindi) "आपके YouTube सेक्शन" else "Your YouTube Sections",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LIBRARY_SHORTCUTS.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { item ->
                            val isLikedShortcut = item.url == YTM_LIKED_URL
                            val subtitleText = if (isLikedShortcut && syncState.likedItems.isNotEmpty()) {
                                if (isHindi) "${syncState.likedItems.size} सेव्ड गाने"
                                else "${syncState.likedItems.size} synced songs"
                            } else {
                                if (isHindi) item.subtitleHi else item.subtitleEn
                            }
                            Surface(
                                onClick = {
                                    if (isLikedShortcut) {
                                        onOpenSyncedPlaylist(
                                            YOUTUBE_LIKED_PLAYLIST_ID,
                                            if (isHindi) "लाइक किए गाने" else "Liked Songs & Videos"
                                        )
                                    } else {
                                        onOpenSection(item.url)
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = StudioElevated,
                                border = BorderStroke(1.dp, item.accentColor.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 68.dp)
                                    .testTag(item.testTag)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(item.accentColor.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = item.accentColor,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isHindi) item.titleHi else item.titleEn,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = subtitleText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Synced YouTube Playlists From Official API + Offline Room Cache
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isHindi) "सेव की गई प्लेलिस्ट" else "Saved YouTube Playlists",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary
                    )
                    if (syncState.isUsingOfflineCache && playlists.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFF59E0B).copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = if (isHindi) "ऑफ़लाइन" else "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFBBF24),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = "${playlists.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            if (playlists.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF141824),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .align(Alignment.CenterHorizontally)
                        .testTag("yt_library_empty_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = Color(0xFF60A5FA),
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = if (isHindi) "अभी कोई प्लेलिस्ट सिंक नहीं हुई"
                            else "No playlists synced yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (isHindi)
                                "1) ऊपर 'YouTube लाइब्रेरी कनेक्ट करें' दबाएं\n2) अपनी Gmail के लिए read-only YouTube अनुमति दें\n3) YouTube ऐप से Share → Bhindla चुनकर कोई भी गाना तुरंत चलाएं!"
                            else
                                "1) Tap 'Connect YouTube Library' above\n2) Grant read-only YouTube permission for your Gmail\n3) Or tap Share → Bhindla in the YouTube app to play any link directly!",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .align(Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    playlists.forEach { playlist ->
                        SyncedPlaylistRow(
                            playlist = playlist,
                            isHindi = isHindi,
                            onClick = { onOpenSyncedPlaylist(playlist.id, playlist.title) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun YouTubePlaylistItemsDrillDown(
    playlistId: String,
    title: String,
    items: List<YouTubeLibraryItem>,
    isLoading: Boolean,
    errorMessage: String?,
    isUsingOfflineCache: Boolean,
    isHindi: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetryOrConnect: () -> Unit,
    onOpenInYouTubeBrowser: () -> Unit,
    onPlayItem: (YouTubeLibraryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = StudioElevated,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("yt_playlist_items_back_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isHindi) "लाइब्रेरी पर वापस जाएं" else "Back to Library",
                        tint = TextPrimary
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isUsingOfflineCache && isHindi -> "${items.size} गाने • ऑफ़लाइन कैश"
                        isUsingOfflineCache -> "${items.size} items • Offline cache"
                        playlistId == YOUTUBE_LIKED_PLAYLIST_ID && isHindi -> "${items.size} लाइक किए गाने"
                        playlistId == YOUTUBE_LIKED_PLAYLIST_ID -> "${items.size} liked videos"
                        isHindi -> "${items.size} गाने / वीडियो"
                        else -> "${items.size} items"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUsingOfflineCache) Color(0xFFFBBF24) else TextSecondary
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("yt_playlist_items_refresh_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = if (isHindi) "रिफ्रेश करें" else "Refresh playlist items",
                    tint = TextPrimary
                )
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF2E1418),
                border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally)
                    .testTag("yt_playlist_items_error_banner")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = if (isHindi) "त्रुटि" else "Error",
                            tint = Color(0xFFFCA5A5),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRetryOrConnect,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("yt_playlist_items_retry_btn")
                        ) {
                            Text(
                                text = if (isHindi) "कनेक्ट / पुनः प्रयास" else "Retry / Connect",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenInYouTubeBrowser,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("yt_playlist_items_open_web_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = if (isHindi) "YouTube टैब में खोलें" else "Open in YouTube tab",
                                tint = TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "YouTube टैब" else "YouTube Tab",
                                color = TextPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (isLoading && items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = LibraryAccent)
            }
        } else if (items.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF141824),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = if (isHindi) "इस लिस्ट में अभी कोई गाना या वीडियो नहीं मिला।"
                    else "No playable videos found in this list yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEach { item ->
                    YouTubeLibraryItemRow(
                        item = item,
                        isHindi = isHindi,
                        onClick = { onPlayItem(item) }
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun YouTubeLibraryItemRow(
    item: YouTubeLibraryItem,
    isHindi: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = StudioElevated,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag("yt_library_item_${item.videoId}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (item.thumbnailUrl.startsWith("https://")) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 72.dp, height = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0E1118))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 72.dp, height = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioAccent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = Color(0xFFFDA4AF),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.channelTitle.ifBlank { "YouTube" },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = if (isHindi) "चलाएं" else "Play",
                tint = StudioAccent,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun SyncedPlaylistRow(
    playlist: SyncedYouTubePlaylist,
    isHindi: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = StudioElevated,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag("yt_synced_playlist_card_${playlist.id}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (playlist.thumbnailUrl.startsWith("https://")) {
                AsyncImage(
                    model = playlist.thumbnailUrl,
                    contentDescription = playlist.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E1118))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LibraryAccent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                        contentDescription = null,
                        tint = Color(0xFF93C5FD),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = playlist.subtitle.ifBlank {
                        if (isHindi) "YouTube प्लेलिस्ट • चलाने के लिए टैप करें"
                        else "YouTube Playlist • Tap to view songs"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = if (isHindi) "प्लेलिस्ट खोलें" else "Open playlist",
                tint = StudioAccent,
                modifier = Modifier.size(24.dp)
            )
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
