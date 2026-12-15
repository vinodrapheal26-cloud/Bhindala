package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.music.MusicCategory
import com.example.music.MusicSyncEngine
import com.example.music.MusicTogetherUiState
import com.example.music.MusicTrack
import com.example.music.YouTubeMusicConnectedStage
import java.util.Locale

private val SpotifyBg = Color(0xFF121212)
private val SpotifySurface = Color(0xFF181818)
private val SpotifyElevated = Color(0xFF282828)
private val SpotifyGreen = Color(0xFF1DB954)
private val SpotifyTextPrimary = Color(0xFFFFFFFF)
private val SpotifyTextSecondary = Color(0xFFB3B3B3)

/**
 * Authentic Spotify-inspired, ad-free, low-data, screen-off Music Together Studio inside Divyadristhi.
 * Search any song instantly (just like Spotify — no links needed!), browse colorful mood playlists,
 * manage a live shared queue, and tap the docked Now Playing bar for the full-screen Spotify player.
 */
@Composable
fun MusicTogetherStudioContent(
    music: MusicTogetherUiState,
    isLinked: Boolean,
    isHindi: Boolean,
    friendName: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onEnsureCatalogLoaded: () -> Unit,
    onSelectCategory: (MusicCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String?) -> Unit,
    onPlayTrackNow: (MusicTrack) -> Unit,
    onAddToQueue: (MusicTrack) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleDataSaver: () -> Unit,
    onJoinFriendActiveMusic: () -> Unit,
    onStopSession: () -> Unit,
    onToggleLikeTrack: (MusicTrack) -> Unit = {},
    onDownloadTrack: (MusicTrack) -> Unit = {},
    onDeleteDownload: (String) -> Unit = {},
    onCreatePlaylist: (name: String, emoji: String, sharedWithFriend: Boolean, initialTrack: MusicTrack?) -> Unit = { _, _, _, _ -> },
    onDeletePlaylist: (String) -> Unit = {},
    onAddTrackToPlaylist: (playlistId: String, track: MusicTrack) -> Unit = { _, _ -> },
    onRemoveTrackFromPlaylist: (playlistId: String, trackId: String) -> Unit = { _, _ -> },
    onPlayPlaylist: (tracks: List<MusicTrack>, startIndex: Int) -> Unit = { _, _ -> },
    onImportYouTubePlaylist: (url: String, customName: String, emoji: String, sharedWithFriend: Boolean, onImported: (String) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onClearPlaylistImportError: () -> Unit = {},
    onYouTubeMusicWebEvent: (
        videoId: String,
        title: String,
        artist: String,
        artworkUrl: String,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        isMajorEvent: Boolean,
        ended: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    // 0 = YouTube Music (Live Connected), 1 = Search, 2 = Explore, 3 = Library (Liked + Downloads + Playlists), 4 = Shared Queue
    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    var isFullPlayerExpanded by rememberSaveable { mutableStateOf(false) }
    var libraryDest by remember { mutableStateOf<MusicLibraryDestination>(MusicLibraryDestination.Home) }
    var libraryFilter by rememberSaveable { mutableIntStateOf(0) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showImportYouTubeDialog by remember { mutableStateOf(false) }
    var createPlaylistInitialTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var playlistPickerTrack by remember { mutableStateOf<MusicTrack?>(null) }

    LaunchedEffect(Unit) {
        onEnsureCatalogLoaded()
    }

    BackHandler(enabled = isFullPlayerExpanded) {
        isFullPlayerExpanded = false
    }

    BackHandler(enabled = !isFullPlayerExpanded && activeTab == 3 && libraryDest !is MusicLibraryDestination.Home) {
        libraryDest = MusicLibraryDestination.Home
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SpotifyBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Main Music Studio Layout stays mounted even when Full Player opens so YouTube Music audio NEVER stops!
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Clean Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = SpotifyElevated,
                    modifier = Modifier.size(48.dp).testTag("divya_music_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = SpotifyTextPrimary
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (activeTab) {
                            0 -> "YouTube Music"
                            1 -> if (isHindi) "संगीत खोजें" else "Search Music"
                            2 -> if (isHindi) music.selectedCategory.labelHi else music.selectedCategory.labelEn
                            3 -> if (isHindi) "आपकी लाइब्रेरी" else "Your Library"
                            else -> if (isHindi) "साझा कतार" else "Shared Queue"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = SpotifyTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isLinked) SpotifyGreen else Color(0xFFFF0033))
                        )
                        Text(
                            text = if (isLinked) {
                                if (isHindi) "YouTube Music • $friendName के साथ लाइव सिंक"
                                else "YouTube Music • Live Sync with $friendName"
                            } else {
                                if (isHindi) "YouTube Music कनेक्टेड • स्क्रीन-ऑफ रेडी"
                                else "YouTube Music Connected • Screen-Off Ready"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLinked) SpotifyGreen else SpotifyTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Low Data Saver Toggle Pill
                Surface(
                    onClick = onToggleDataSaver,
                    shape = RoundedCornerShape(50),
                    color = if (music.dataSaverEnabled) SpotifyGreen.copy(alpha = 0.18f) else SpotifyElevated,
                    border = BorderStroke(
                        1.dp,
                        if (music.dataSaverEnabled) SpotifyGreen else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.testTag("music_data_saver_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Data saver mode",
                            tint = if (music.dataSaverEnabled) SpotifyGreen else SpotifyTextPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        val mbStr = String.format(Locale.US, "%.2f", music.estimatedMbPerMin)
                        Text(
                            text = if (music.dataSaverEnabled) "~${mbStr}M" else "HD",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = SpotifyTextPrimary
                        )
                    }
                }
            }

            // Friend Playing Live Jam Join Banner on YouTube Music tab
            if (activeTab == 0 && music.isFriendCurrentlyPlaying && !music.isPlaying && !music.isBuffering && music.currentTrack != null) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF143D22)),
                    border = BorderStroke(1.dp, SpotifyGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("music_join_friend_banner_ytm")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = SpotifyGreen,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "${music.lastActionByName.ifBlank { friendName }} गाना सुन रहे हैं"
                                else "${music.lastActionByName.ifBlank { friendName }} is listening now",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = SpotifyTextPrimary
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
                                containerColor = SpotifyGreen,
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

            // 2. Main Content Stage: Persistent Connected YouTube Music WebView underneath + Tab Overlay
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Always mounted so switching to Search / Explore / Library / Queue never stops YouTube Music!
                YouTubeMusicConnectedStage(
                    command = music.webPlayerCommand,
                    currentTrack = music.currentTrack,
                    isCurrentLiked = music.currentTrack?.let { music.isTrackLiked(it.id) } ?: false,
                    isLinked = isLinked,
                    isHindi = isHindi,
                    friendName = friendName,
                    isVisible = activeTab == 0 && !isFullPlayerExpanded,
                    onPlaybackEvent = onYouTubeMusicWebEvent,
                    onToggleLikeCurrent = { music.currentTrack?.let(onToggleLikeTrack) },
                    onAddCurrentToPlaylist = { music.currentTrack?.let { playlistPickerTrack = it } },
                    onAddCurrentToQueue = { music.currentTrack?.let(onAddToQueue) },
                    modifier = Modifier.fillMaxSize()
                )

                if (activeTab != 0) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(SpotifyBg)
                            .testTag("music_studio_list"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    // Friend Playing Live Jam Join Banner
                    if (music.isFriendCurrentlyPlaying && !music.isPlaying && !music.isBuffering && music.currentTrack != null) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF143D22)),
                                border = BorderStroke(1.dp, SpotifyGreen),
                                modifier = Modifier.fillMaxWidth().testTag("music_join_friend_banner")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        tint = SpotifyGreen,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isHindi) "${music.lastActionByName.ifBlank { friendName }} गाना सुन रहे हैं"
                                            else "${music.lastActionByName.ifBlank { friendName }} is listening now",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = SpotifyTextPrimary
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
                                            containerColor = SpotifyGreen,
                                            contentColor = Color.Black
                                        ),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.testTag("music_join_friend_btn")
                                    ) {
                                        Text(
                                            text = if (isHindi) "साथ सुनें" else "Join Jam",
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Subtle Link-Phone Pill when Solo
                    if (!isLinked) {
                        item {
                            Surface(
                                onClick = onOpenSettings,
                                shape = RoundedCornerShape(12.dp),
                                color = SpotifySurface,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                modifier = Modifier.fillMaxWidth().testTag("music_link_friend_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Link, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = if (isHindi) "दोस्त के साथ एक साथ सुनने के लिए Settings में फ़ोन लिंक करें"
                                        else "Link your friend in Settings to listen together in real-time Jam",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SpotifyTextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    when (activeTab) {
                        1 -> {
                            // --- SPOTIFY SEARCH TAB ---
                            // Iconic High-Contrast Spotify Pill Search Bar
                            item {
                                OutlinedTextField(
                                    value = music.searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    placeholder = {
                                        Text(
                                            text = if (isHindi) "कौन सा गाना या गायक सुनना है?"
                                            else "What do you want to listen to?",
                                            color = Color(0xFF535353),
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Search,
                                            contentDescription = "Search",
                                            tint = Color(0xFF121212)
                                        )
                                    },
                                    trailingIcon = {
                                        if (music.searchQuery.isNotBlank()) {
                                            IconButton(
                                                onClick = { onSearchQueryChange("") },
                                                modifier = Modifier.testTag("music_search_clear_btn")
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Clear search",
                                                    tint = Color(0xFF121212)
                                                )
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { onSearchSubmit(null) }),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White,
                                        focusedTextColor = Color(0xFF121212),
                                        unfocusedTextColor = Color(0xFF121212),
                                        focusedBorderColor = SpotifyGreen,
                                        unfocusedBorderColor = Color.Transparent,
                                        cursorColor = Color(0xFF121212)
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("music_search_input")
                                )
                            }

                            if (music.searchQuery.isNotBlank()) {
                                // Live Autocomplete Suggestions (Spotify / YouTube Music instant chips)
                                if (music.searchSuggestions.isNotEmpty()) {
                                    item {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            music.searchSuggestions.forEachIndexed { idx, suggestion ->
                                                Surface(
                                                    onClick = { onSearchSubmit(suggestion) },
                                                    shape = RoundedCornerShape(50),
                                                    color = SpotifyElevated,
                                                    modifier = Modifier.testTag("music_suggestion_$idx")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.NorthWest,
                                                            contentDescription = null,
                                                            tint = SpotifyTextSecondary,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = suggestion,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = SpotifyTextPrimary,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (music.isSearching && music.searchResults.isEmpty()) {
                                    items(6) { idx ->
                                        SpotifyTrackShimmerRow(
                                            modifier = Modifier.testTag("music_search_shimmer_$idx")
                                        )
                                    }
                                } else if (!music.searchError.isNullOrBlank() && music.searchResults.isEmpty()) {
                                    item {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = music.searchError,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = SpotifyTextSecondary,
                                                textAlign = TextAlign.Center
                                            )
                                            OutlinedButton(
                                                onClick = { onSearchSubmit(null) },
                                                border = BorderStroke(1.dp, SpotifyGreen)
                                            ) {
                                                Text(if (isHindi) "फिर से खोजें" else "Try Again", color = SpotifyTextPrimary)
                                            }
                                        }
                                    }
                                } else {
                                    if (music.isSearching) {
                                        item {
                                            LinearProgressIndicator(
                                                color = SpotifyGreen,
                                                trackColor = SpotifyElevated,
                                                modifier = Modifier.fillMaxWidth().height(2.dp)
                                            )
                                        }
                                    }
                                    itemsIndexed(music.searchResults, key = { idx, tr -> "sr_${tr.id}_$idx" }) { idx, track ->
                                        val isCurrent = music.currentTrack?.id == track.id
                                        SpotifyTrackRow(
                                            track = track,
                                            isCurrent = isCurrent,
                                            isPlaying = isCurrent && music.isPlaying,
                                            isBuffering = isCurrent && music.isBuffering,
                                            isLiked = music.isTrackLiked(track.id),
                                            isDownloaded = music.isTrackDownloaded(track.id),
                                            downloadProgress = music.downloadProgressFor(track.id),
                                            isHindi = isHindi,
                                            onPlayNow = { onPlayTrackNow(track) },
                                            onToggleLike = { onToggleLikeTrack(track) },
                                            onDownload = {
                                                if (music.isTrackDownloaded(track.id)) onDeleteDownload(track.id)
                                                else onDownloadTrack(track)
                                            },
                                            onOpenPlaylistPicker = { playlistPickerTrack = track },
                                            modifier = Modifier.testTag("music_result_row_$idx")
                                        )
                                    }
                                }
                            } else {
                                // Empty Search -> Recent Searches + Iconic Spotify 2-Column Browse Mood Grid!
                                if (music.recentSearches.isNotEmpty()) {
                                    item {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = if (isHindi) "हाल की खोजें" else "Recent searches",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = SpotifyTextPrimary
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                music.recentSearches.forEachIndexed { idx, recent ->
                                                    Surface(
                                                        onClick = { onSearchSubmit(recent) },
                                                        shape = RoundedCornerShape(50),
                                                        color = SpotifyElevated,
                                                        modifier = Modifier.testTag("music_recent_$idx")
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Default.History,
                                                                contentDescription = null,
                                                                tint = SpotifyTextSecondary,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                            Text(
                                                                text = recent,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = SpotifyTextPrimary
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Quick Popular Searches Chips (1-tap Spotify discovery)
                                item {
                                    val quickArtists = listOf("Arijit Singh", "Diljit Dosanjh", "Shreya Ghoshal", "Atif Aslam", "Hindi Lofi", "Pritam")
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        quickArtists.forEach { artist ->
                                            Surface(
                                                onClick = { onSearchSubmit(artist) },
                                                shape = RoundedCornerShape(50),
                                                color = SpotifySurface,
                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                                            ) {
                                                Text(
                                                    text = artist,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = SpotifyTextPrimary,
                                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                item {
                                    Text(
                                        text = if (isHindi) "सब कुछ ब्राउज़ करें" else "Browse all",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = SpotifyTextPrimary,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }

                                // 2-Column Colorful Spotify Genre Tiles
                                val categoryPairs = MusicCategory.entries.chunked(2)
                                itemsIndexed(categoryPairs) { _, pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        pair.forEach { cat ->
                                            SpotifyBrowseTile(
                                                category = cat,
                                                isHindi = isHindi,
                                                onClick = {
                                                    onSelectCategory(cat)
                                                    activeTab = 2
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("music_cat_${cat.id.lowercase()}")
                                            )
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }

                                // Dedicated YouTube Playlist Link Importer right after English Pop!
                                item {
                                    SpotifyImportYouTubePlaylistCard(
                                        isHindi = isHindi,
                                        onClick = {
                                            onClearPlaylistImportError()
                                            showImportYouTubeDialog = true
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("music_import_yt_playlist_tile")
                                    )
                                }

                                // Quick Popular Tracks right below Browse All so user can tap-and-play immediately
                                if (music.homeTracks.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = if (isHindi) "लोकप्रिय गाने • टैप करके साथ सुनें" else "Popular right now",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = SpotifyTextPrimary,
                                            modifier = Modifier.padding(top = 8.dp)
                                        )
                                    }
                                    itemsIndexed(music.homeTracks.take(10), key = { idx, tr -> "pop_${tr.id}_$idx" }) { idx, track ->
                                        val isCurrent = music.currentTrack?.id == track.id
                                        SpotifyTrackRow(
                                            track = track,
                                            isCurrent = isCurrent,
                                            isPlaying = isCurrent && music.isPlaying,
                                            isBuffering = isCurrent && music.isBuffering,
                                            isLiked = music.isTrackLiked(track.id),
                                            isDownloaded = music.isTrackDownloaded(track.id),
                                            downloadProgress = music.downloadProgressFor(track.id),
                                            isHindi = isHindi,
                                            onPlayNow = { onPlayTrackNow(track) },
                                            onToggleLike = { onToggleLikeTrack(track) },
                                            onDownload = {
                                                if (music.isTrackDownloaded(track.id)) onDeleteDownload(track.id)
                                                else onDownloadTrack(track)
                                            },
                                            onOpenPlaylistPicker = { playlistPickerTrack = track },
                                            modifier = Modifier.testTag("music_popular_row_$idx")
                                        )
                                    }
                                }
                            }
                        }

                        2 -> {
                            // --- SPOTIFY PLAYLIST / EXPLORE TAB ---
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MusicCategory.entries.forEach { cat ->
                                        val selected = music.selectedCategory == cat
                                        Surface(
                                            onClick = { onSelectCategory(cat) },
                                            shape = RoundedCornerShape(50),
                                            color = if (selected) SpotifyGreen else SpotifyElevated
                                        ) {
                                            Text(
                                                text = "${cat.emoji} ${if (isHindi) cat.labelHi else cat.labelEn}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) Color.Black else SpotifyTextPrimary,
                                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                    // Matching Import YouTube Playlist chip right after English Pop
                                    Surface(
                                        onClick = {
                                            onClearPlaylistImportError()
                                            showImportYouTubeDialog = true
                                        },
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xFFDC2626),
                                        modifier = Modifier.testTag("music_explore_import_yt_chip")
                                    ) {
                                        Text(
                                            text = if (isHindi) "📺 YT प्लेलिस्ट लाएं" else "📺 Import YT Playlist",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }

                            // Spotify Playlist Hero Card with big Green Play Button
                            item {
                                val catColor = Color(music.selectedCategory.cardColorHex)
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(catColor, catColor.copy(alpha = 0.55f), SpotifySurface)
                                                )
                                            )
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${music.selectedCategory.emoji} ${if (isHindi) music.selectedCategory.labelHi else music.selectedCategory.labelEn}",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = if (isHindi) "YouTube Music कनेक्टेड • स्क्रीन ऑफ में भी चलेगा"
                                                else "YouTube Music Connected • Screen-Off • Synced with $friendName",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.85f)
                                            )
                                        }
                                        val firstTrack = music.homeTracks.firstOrNull()
                                        Surface(
                                            onClick = { if (firstTrack != null) onPlayTrackNow(firstTrack) },
                                            enabled = firstTrack != null,
                                            shape = CircleShape,
                                            color = SpotifyGreen,
                                            modifier = Modifier.size(52.dp).testTag("music_playlist_play_all_btn")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Default.PlayArrow,
                                                    contentDescription = "Play playlist",
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (music.isLoadingHome) {
                                items(6) { idx ->
                                    SpotifyTrackShimmerRow(
                                        modifier = Modifier.testTag("music_home_shimmer_$idx")
                                    )
                                }
                            } else {
                                itemsIndexed(music.homeTracks, key = { idx, tr -> "hm_${tr.id}_$idx" }) { idx, track ->
                                    val isCurrent = music.currentTrack?.id == track.id
                                    SpotifyTrackRow(
                                        track = track,
                                        isCurrent = isCurrent,
                                        isPlaying = isCurrent && music.isPlaying,
                                        isBuffering = isCurrent && music.isBuffering,
                                        isLiked = music.isTrackLiked(track.id),
                                        isDownloaded = music.isTrackDownloaded(track.id),
                                        downloadProgress = music.downloadProgressFor(track.id),
                                        isHindi = isHindi,
                                        onPlayNow = { onPlayTrackNow(track) },
                                        onToggleLike = { onToggleLikeTrack(track) },
                                        onDownload = {
                                            if (music.isTrackDownloaded(track.id)) onDeleteDownload(track.id)
                                            else onDownloadTrack(track)
                                        },
                                        onOpenPlaylistPicker = { playlistPickerTrack = track },
                                        modifier = Modifier.testTag("music_home_row_$idx")
                                    )
                                }
                            }
                        }

                        3 -> {
                            // --- SPOTIFY LIBRARY TAB (LIKED SONGS + OFFLINE DOWNLOADS + CUSTOM PLAYLISTS) ---
                            spotifyLibraryItems(
                                music = music,
                                destination = libraryDest,
                                libraryFilter = libraryFilter,
                                isHindi = isHindi,
                                friendName = friendName,
                                onSelectFilter = { libraryFilter = it },
                                onNavigate = { libraryDest = it },
                                onOpenCreatePlaylist = {
                                    createPlaylistInitialTrack = null
                                    showCreatePlaylistDialog = true
                                },
                                onPlayTrackNow = onPlayTrackNow,
                                onPlayPlaylist = onPlayPlaylist,
                                onToggleLikeTrack = onToggleLikeTrack,
                                onDownloadTrack = onDownloadTrack,
                                onDeleteDownload = onDeleteDownload,
                                onOpenAddToPlaylist = { playlistPickerTrack = it },
                                onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                                onDeletePlaylist = onDeletePlaylist
                            )
                        }

                        else -> {
                            // --- SHARED QUEUE TAB ---
                            if (music.queue.isEmpty()) {
                                item {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.QueueMusic,
                                            contentDescription = null,
                                            tint = SpotifyGreen,
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Text(
                                            text = if (isHindi) "साझा कतार खाली है" else "Your Shared Queue is empty",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = SpotifyTextPrimary
                                        )
                                        Text(
                                            text = if (isHindi) "कोई भी गाना सर्च करें और प्ले करें या + से कतार में जोड़ें।"
                                            else "Search any song and tap to play or tap + to queue it for both of you.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SpotifyTextSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                        Button(
                                            onClick = { activeTab = 0 },
                                            colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(if (isHindi) "YouTube Music खोलें" else "Open YouTube Music", fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                            } else {
                                itemsIndexed(music.queue, key = { idx, tr -> "q_${tr.id}_$idx" }) { idx, track ->
                                    val isCurrent = idx == music.queueIndex
                                    Surface(
                                        onClick = { onPlayQueueIndex(idx) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isCurrent) SpotifyElevated else SpotifySurface,
                                        modifier = Modifier.fillMaxWidth().testTag("music_queue_row_$idx")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = if (isCurrent) "▶" else "${idx + 1}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isCurrent) SpotifyGreen else SpotifyTextSecondary,
                                                modifier = Modifier.width(22.dp),
                                                textAlign = TextAlign.Center
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = track.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isCurrent) SpotifyGreen else SpotifyTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val sub = if (track.addedByName.isNotBlank()) {
                                                    "${track.artist} • ${if (isHindi) "जोड़ा: " else "by "}${track.addedByName}"
                                                } else track.artist
                                                Text(
                                                    text = sub,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SpotifyTextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = { onRemoveFromQueue(idx) },
                                                modifier = Modifier.size(44.dp).testTag("music_queue_remove_$idx")
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Remove from queue",
                                                    tint = SpotifyTextSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(10.dp)) }
                }
                }
            }

            // 3. Docked Now Playing Bar (tap anywhere to expand full Spotify Player!)
            if (music.currentTrack != null) {
                SpotifyDockedNowPlayingBar(
                    music = music,
                    isHindi = isHindi,
                    friendName = friendName,
                    onExpandPlayer = { isFullPlayerExpanded = true },
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext
                )
            }

            // 4. Bottom Navigation Strip (YT Music | Search | Explore | Library | Queue)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0B0B0B))
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SpotifyBottomTabItem(
                    icon = Icons.Default.PlayCircle,
                    label = "YT Music",
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier.weight(1f).testTag("music_tab_ytm")
                )
                SpotifyBottomTabItem(
                    icon = Icons.Default.Search,
                    label = if (isHindi) "खोजें" else "Search",
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    modifier = Modifier.weight(1f).testTag("music_tab_browse")
                )
                SpotifyBottomTabItem(
                    icon = Icons.Default.Home,
                    label = if (isHindi) "एक्सप्लोर" else "Explore",
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    modifier = Modifier.weight(1f).testTag("music_tab_playlists")
                )
                SpotifyBottomTabItem(
                    icon = Icons.Default.LibraryMusic,
                    label = if (isHindi) "लाइब्रेरी" else "Library",
                    selected = activeTab == 3,
                    onClick = {
                        if (activeTab == 3) libraryDest = MusicLibraryDestination.Home
                        activeTab = 3
                    },
                    modifier = Modifier.weight(1f).testTag("music_tab_library")
                )
                SpotifyBottomTabItem(
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    label = if (isHindi) "कतार (${music.queue.size})" else "Queue (${music.queue.size})",
                    selected = activeTab == 4,
                    onClick = { activeTab = 4 },
                    modifier = Modifier.weight(1f).testTag("music_tab_queue")
                )
            }
        }

        // Full-Screen Player Overlay (renders ON TOP without unmounting YouTube Music WebView!)
        if (isFullPlayerExpanded && music.currentTrack != null) {
            SpotifyFullPlayerScreen(
                music = music,
                isLinked = isLinked,
                isHindi = isHindi,
                friendName = friendName,
                onCollapse = { isFullPlayerExpanded = false },
                onToggleDataSaver = onToggleDataSaver,
                onTogglePlayPause = onTogglePlayPause,
                onSeekTo = onSeekTo,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
                onCycleRepeat = onCycleRepeat,
                onToggleLike = { onToggleLikeTrack(music.currentTrack) },
                onDownloadOrDelete = {
                    if (music.isTrackDownloaded(music.currentTrack.id)) onDeleteDownload(music.currentTrack.id)
                    else onDownloadTrack(music.currentTrack)
                },
                onOpenAddToPlaylist = { playlistPickerTrack = music.currentTrack },
                onStopSession = {
                    isFullPlayerExpanded = false
                    onStopSession()
                }
            )
        }

        // Create Custom Playlist Dialog
        if (showCreatePlaylistDialog) {
            CreatePlaylistDialog(
                isLinked = isLinked,
                isHindi = isHindi,
                friendName = friendName,
                initialTrackTitle = createPlaylistInitialTrack?.title,
                onDismiss = {
                    showCreatePlaylistDialog = false
                    createPlaylistInitialTrack = null
                },
                onConfirm = { name, emoji, shared ->
                    onCreatePlaylist(name, emoji, shared, createPlaylistInitialTrack)
                    showCreatePlaylistDialog = false
                    createPlaylistInitialTrack = null
                }
            )
        }

        // Import YouTube Playlist Dialog
        if (showImportYouTubeDialog) {
            ImportYouTubePlaylistDialog(
                isImporting = music.isImportingPlaylist,
                errorMessage = music.playlistImportError,
                isLinked = isLinked,
                isHindi = isHindi,
                friendName = friendName,
                onDismiss = {
                    showImportYouTubeDialog = false
                    onClearPlaylistImportError()
                },
                onImport = { url, customName, emoji, shared ->
                    onImportYouTubePlaylist(url, customName, emoji, shared) { newPlaylistId ->
                        showImportYouTubeDialog = false
                        activeTab = 3
                        libraryDest = MusicLibraryDestination.PlaylistDetail(newPlaylistId)
                    }
                }
            )
        }

        // Add Song to Playlist / Queue / Downloads Dialog
        playlistPickerTrack?.let { selectedTrack ->
            AddToPlaylistDialog(
                track = selectedTrack,
                isLiked = music.isTrackLiked(selectedTrack.id),
                isDownloaded = music.isTrackDownloaded(selectedTrack.id),
                customPlaylists = music.customPlaylists,
                isHindi = isHindi,
                onDismiss = { playlistPickerTrack = null },
                onAddToQueue = { onAddToQueue(selectedTrack) },
                onToggleLike = { onToggleLikeTrack(selectedTrack) },
                onDownload = { onDownloadTrack(selectedTrack) },
                onSelectPlaylist = { plId -> onAddTrackToPlaylist(plId, selectedTrack) },
                onCreateNewWithTrack = {
                    createPlaylistInitialTrack = selectedTrack
                    playlistPickerTrack = null
                    showCreatePlaylistDialog = true
                }
            )
        }
    }
}

@Composable
private fun SpotifyImportYouTubePlaylistCard(
    isHindi: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF991B1B),
        border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFDC2626), Color(0xFF991B1B), Color(0xFF450A0A))
                    )
                )
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                    contentDescription = if (isHindi) "YouTube प्लेलिस्ट इम्पोर्ट करें" else "Import YouTube Playlist",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isHindi) "YouTube प्लेलिस्ट इम्पोर्ट करें" else "Import YouTube Playlist",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isHindi) "YouTube लिंक पेस्ट करें — सारे गाने प्लेलिस्ट बनकर आ जाएंगे"
                    else "Paste any YouTube / YT Music link — all songs become a playlist",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = null,
                        tint = Color(0xFFB91C1C),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isHindi) "लिंक डालें" else "Paste",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFB91C1C)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotifyBrowseTile(
    category: MusicCategory,
    isHindi: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val baseColor = Color(category.cardColorHex)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = baseColor,
        modifier = modifier.height(84.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(baseColor, baseColor.copy(alpha = 0.72f))
                    )
                )
                .padding(12.dp)
        ) {
            Text(
                text = if (isHindi) category.labelHi else category.labelEn,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.TopStart).padding(end = 28.dp)
            )
            Text(
                text = category.emoji,
                fontSize = 26.sp,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
private fun SpotifyTrackShimmerRow(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "spotify_shimmer")
    val translateX by transition.animateFloat(
        initialValue = -220f,
        targetValue = 720f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF232323),
            Color(0xFF333333),
            Color(0xFF232323)
        ),
        start = Offset(translateX, 0f),
        end = Offset(translateX + 240f, 80f)
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(shimmerBrush)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(shimmerBrush)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(11.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(shimmerBrush)
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(shimmerBrush)
        )
    }
}

@Composable
private fun SpotifyTrackRow(
    track: MusicTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    isLiked: Boolean = false,
    isDownloaded: Boolean = false,
    downloadProgress: Int? = null,
    isHindi: Boolean,
    onPlayNow: () -> Unit,
    onToggleLike: () -> Unit,
    onDownload: () -> Unit,
    onOpenPlaylistPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isCurrent) SpotifyElevated else Color.Transparent)
            .clickable(onClick = onPlayNow)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(SpotifyElevated),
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
                    Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = SpotifyTextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
            if (isBuffering) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = SpotifyGreen,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else if (isPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = "Playing",
                        tint = SpotifyGreen,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if (isCurrent) SpotifyGreen else SpotifyTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val durPart = if (track.durationSec > 0L) {
                " • ${MusicSyncEngine.formatDurationMs(track.durationSec * 1000L)}"
            } else ""
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isDownloaded) {
                    Icon(
                        Icons.Default.OfflinePin,
                        contentDescription = "Offline ready",
                        tint = SpotifyGreen,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = when {
                        downloadProgress != null -> if (isHindi) "डाउनलोड $downloadProgress%..." else "Downloading $downloadProgress%..."
                        isBuffering -> if (isHindi) "गाना कनेक्ट हो रहा है..." else "Connecting audio..."
                        else -> "${track.artist}$durPart"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isBuffering || downloadProgress != null) SpotifyGreen else SpotifyTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onToggleLike,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isLiked) "Unlike song" else "Like song",
                    tint = if (isLiked) SpotifyGreen else SpotifyTextSecondary,
                    modifier = Modifier.size(21.dp)
                )
            }
            if (downloadProgress != null) {
                SpotifyDownloadMiniButton(
                    isDownloaded = isDownloaded,
                    downloadProgress = downloadProgress,
                    isLive = track.liveStream,
                    onClick = onDownload
                )
            } else {
                IconButton(
                    onClick = onOpenPlaylistPicker,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isDownloaded) Icons.Default.DownloadDone else Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = if (isHindi) "प्लेलिस्ट, डाउनलोड या कतार" else "Playlist, download or queue",
                        tint = if (isDownloaded) SpotifyGreen else SpotifyTextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotifyDockedNowPlayingBar(
    music: MusicTogetherUiState,
    isHindi: Boolean,
    friendName: String,
    onExpandPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    val track = music.currentTrack ?: return
    val durMs = music.durationMs.coerceAtLeast(track.durationSec * 1000L)
    val progress = if (durMs > 0L) (music.currentPositionMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f

    Card(
        onClick = onExpandPlayer,
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = SpotifyElevated),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("music_now_playing_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(SpotifySurface),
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
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = SpotifyGreen)
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = SpotifyTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (music.isBuffering) {
                            music.bufferingStatusText
                                ?: if (isHindi) "ऑडियो कनेक्ट हो रहा है..." else "Connecting audio..."
                        } else if (music.isTrackDownloaded(track.id)) {
                            "${track.artist} • Offline Ready"
                        } else {
                            "${track.artist} • ${music.lastActionByName.ifBlank { friendName }}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SpotifyGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(48.dp).testTag("music_play_pause_btn")
                ) {
                    if (music.isBuffering) {
                        CircularProgressIndicator(
                            color = SpotifyGreen,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (music.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (music.isPlaying) "Pause" else "Play",
                            tint = SpotifyTextPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                if (music.queue.size > 1) {
                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier.size(48.dp).testTag("music_next_btn")
                    ) {
                        Icon(
                            Icons.Default.SkipNext,
                            contentDescription = "Next song",
                            tint = SpotifyTextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            if (music.isBuffering) {
                LinearProgressIndicator(
                    color = SpotifyGreen,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth().height(2.5.dp)
                )
            } else {
                LinearProgressIndicator(
                    progress = { progress },
                    color = SpotifyGreen,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth().height(2.5.dp)
                )
            }
        }
    }
}

@Composable
private fun SpotifyFullPlayerScreen(
    music: MusicTogetherUiState,
    isLinked: Boolean,
    isHindi: Boolean,
    friendName: String,
    onCollapse: () -> Unit,
    onToggleDataSaver: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onDownloadOrDelete: () -> Unit,
    onOpenAddToPlaylist: () -> Unit,
    onStopSession: () -> Unit
) {
    val track = music.currentTrack ?: return
    val isLiked = music.isTrackLiked(track.id)
    val isDownloaded = music.isTrackDownloaded(track.id)
    val downloadProgress = music.downloadProgressFor(track.id)
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val durMs = music.durationMs.coerceAtLeast(track.durationSec * 1000L)
    val safeFraction = if (durMs > 0L) (music.currentPositionMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f
    val shownFraction = if (isDraggingSlider) dragFraction else safeFraction
    val shownPosMs = if (isDraggingSlider && durMs > 0L) (dragFraction * durMs).toLong() else music.currentPositionMs

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1F3A2A), Color(0xFF121212), Color(0xFF0A0A0A))
                )
            )
            .padding(horizontal = 22.dp, vertical = 10.dp)
            .testTag("music_full_player"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onCollapse,
                modifier = Modifier.size(48.dp).testTag("music_full_collapse_btn")
            ) {
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = "Minimize player",
                    tint = SpotifyTextPrimary,
                    modifier = Modifier.size(32.dp)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isLinked) {
                        if (isHindi) "साथ में लाइव जैम" else "PLAYING TOGETHER"
                    } else {
                        if (isHindi) "अभी चल रहा है" else "NOW PLAYING"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = SpotifyTextSecondary
                )
                Text(
                    text = if (isLinked) friendName else "Divyadristhi Music",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = SpotifyGreen
                )
            }
            Surface(
                onClick = onToggleDataSaver,
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.12f),
                modifier = Modifier.testTag("music_full_data_saver_btn")
            ) {
                Text(
                    text = if (music.dataSaverEnabled) "⚡ Low" else "HD",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (music.dataSaverEnabled) SpotifyGreen else SpotifyTextPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Responsive Square Spotify Album Art (never clips controls on compact/split screens)
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(vertical = 8.dp)
                .sizeIn(minWidth = 110.dp, minHeight = 110.dp, maxWidth = 280.dp, maxHeight = 280.dp)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(SpotifyElevated),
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
                    Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = SpotifyGreen,
                    modifier = Modifier.size(72.dp)
                )
            }
        }

        // Title, Artist, Like / Download / Playlist Actions & Transport Controls
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = SpotifyTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = SpotifyTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier.size(48.dp).testTag("music_full_like_btn")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isLiked) "Unlike song" else "Like song",
                        tint = if (isLiked) SpotifyGreen else SpotifyTextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                if (!track.liveStream) {
                    SpotifyDownloadMiniButton(
                        isDownloaded = isDownloaded,
                        downloadProgress = downloadProgress,
                        isLive = false,
                        onClick = onDownloadOrDelete,
                        modifier = Modifier.testTag("music_full_download_btn")
                    )
                }

                IconButton(
                    onClick = onOpenAddToPlaylist,
                    modifier = Modifier.size(48.dp).testTag("music_full_add_playlist_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = "Add to playlist",
                        tint = SpotifyTextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            if (music.isBuffering) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = SpotifyGreen,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = music.bufferingStatusText
                            ?: if (isHindi) "तेज़ ऑडियो स्ट्रीम कनेक्ट हो रही है..." else "Connecting fast audio stream...",
                        style = MaterialTheme.typography.labelSmall,
                        color = SpotifyGreen
                    )
                }
            } else if (!music.playbackError.isNullOrBlank()) {
                Text(
                    text = music.playbackError,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFCA5A5)
                )
            }

            // Spotify Seek Slider
            Column {
                Slider(
                    value = shownFraction,
                    onValueChange = { frac ->
                        isDraggingSlider = true
                        dragFraction = frac
                    },
                    onValueChangeFinished = {
                        isDraggingSlider = false
                        if (durMs > 0L) onSeekTo((dragFraction * durMs).toLong())
                    },
                    enabled = durMs > 0L && !track.liveStream,
                    colors = SliderDefaults.colors(
                        thumbColor = SpotifyTextPrimary,
                        activeTrackColor = SpotifyTextPrimary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("music_seek_slider")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = MusicSyncEngine.formatDurationMs(shownPosMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = SpotifyTextSecondary
                    )
                    Text(
                        text = if (durMs > 0L) MusicSyncEngine.formatDurationMs(durMs) else "--:--",
                        style = MaterialTheme.typography.labelSmall,
                        color = SpotifyTextSecondary
                    )
                }
            }

            // Transport Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.size(48.dp).testTag("music_repeat_btn")
                ) {
                    Icon(
                        imageVector = if (music.repeatMode == "ONE") Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat ${music.repeatMode}",
                        tint = if (music.repeatMode == "OFF") SpotifyTextSecondary else SpotifyGreen
                    )
                }
                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.size(52.dp).testTag("music_prev_btn")
                ) {
                    Icon(
                        Icons.Default.SkipPrevious,
                        contentDescription = "Previous",
                        tint = SpotifyTextPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }
                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = SpotifyTextPrimary,
                    modifier = Modifier.size(66.dp).testTag("music_full_play_pause_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (music.isBuffering) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (music.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (music.isPlaying) "Pause" else "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onSkipNext,
                    enabled = music.queue.size > 1,
                    modifier = Modifier.size(52.dp).testTag("music_full_next_btn")
                ) {
                    Icon(
                        Icons.Default.SkipNext,
                        contentDescription = "Next",
                        tint = if (music.queue.size > 1) SpotifyTextPrimary else SpotifyTextSecondary.copy(alpha = 0.4f),
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(
                    onClick = onStopSession,
                    modifier = Modifier.size(48.dp).testTag("music_stop_btn")
                ) {
                    Icon(
                        Icons.Default.Stop,
                        contentDescription = "Stop session",
                        tint = Color(0xFFF87171)
                    )
                }
            }

            // Assurance Strip
            val mbStr = String.format(Locale.US, "%.2f", music.estimatedMbPerMin)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi) "🌙 स्क्रीन ऑफ में भी चलेगा • 🎵 YouTube Music"
                        else "🌙 Screen-Off Ready • 🎵 YouTube Music",
                        style = MaterialTheme.typography.labelSmall,
                        color = SpotifyTextSecondary
                    )
                    Text(
                        text = "~$mbStr MB/min",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = SpotifyGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotifyBottomTabItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) SpotifyTextPrimary else SpotifyTextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) SpotifyTextPrimary else SpotifyTextSecondary,
            maxLines = 1
        )
    }
}

/**
 * Compact Spotify-styled persistent floating mini-player bar shown across other app screens whenever
 * Divyadristhi Music Together is actively running in the background.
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
        colors = CardDefaults.cardColors(containerColor = SpotifyElevated),
        border = BorderStroke(1.dp, SpotifyGreen.copy(alpha = 0.65f)),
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
            horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                        .background(SpotifySurface),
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
                            tint = SpotifyGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = SpotifyTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            music.isBuffering -> music.bufferingStatusText
                                ?: if (isHindi) "ऑडियो कनेक्ट हो रहा है..." else "Connecting audio..."
                            music.isPlaying -> if (isHindi) "🟢 साथ में संगीत चालू • टैप करें" else "🟢 Live Jam Playing • Tap to open"
                            else -> if (isHindi) "⏸ रुका हुआ • टैप करें" else "⏸ Paused • Tap to open"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SpotifyGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.size(48.dp).testTag("mini_music_play_pause_btn")
            ) {
                if (music.isBuffering) {
                    CircularProgressIndicator(
                        color = SpotifyGreen,
                        strokeWidth = 2.2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (music.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (music.isPlaying) "Pause" else "Play",
                        tint = SpotifyTextPrimary
                    )
                }
            }
            if (music.queue.size > 1) {
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.size(48.dp).testTag("mini_music_next_btn")
                ) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = SpotifyTextPrimary)
                }
            }
            IconButton(
                onClick = onStop,
                modifier = Modifier.size(48.dp).testTag("mini_music_stop_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Stop music", tint = SpotifyTextSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}
