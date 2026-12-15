package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.music.MusicDownloadManager
import com.example.music.MusicPlaylist
import com.example.music.MusicSyncEngine
import com.example.music.MusicTogetherUiState
import com.example.music.MusicTrack

private val LibBg = Color(0xFF121212)
private val LibSurface = Color(0xFF181818)
private val LibElevated = Color(0xFF282828)
private val LibGreen = Color(0xFF1DB954)
private val LibTextPrimary = Color(0xFFFFFFFF)
private val LibTextSecondary = Color(0xFFB3B3B3)

internal sealed class MusicLibraryDestination {
    data object Home : MusicLibraryDestination()
    data object LikedSongs : MusicLibraryDestination()
    data object Downloads : MusicLibraryDestination()
    data class PlaylistDetail(val playlistId: String) : MusicLibraryDestination()
}

/**
 * Renders the Spotify-style Library tab (Liked Songs, Offline Downloads, and Custom Playlists)
 * cleanly inside the main Music Together LazyColumn.
 */
internal fun LazyListScope.spotifyLibraryItems(
    music: MusicTogetherUiState,
    destination: MusicLibraryDestination,
    libraryFilter: Int, // 0 = All, 1 = Playlists, 2 = Downloads
    isHindi: Boolean,
    friendName: String,
    onSelectFilter: (Int) -> Unit,
    onNavigate: (MusicLibraryDestination) -> Unit,
    onOpenCreatePlaylist: () -> Unit,
    onPlayTrackNow: (MusicTrack) -> Unit,
    onPlayPlaylist: (List<MusicTrack>, Int) -> Unit,
    onToggleLikeTrack: (MusicTrack) -> Unit,
    onDownloadTrack: (MusicTrack) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onOpenAddToPlaylist: (MusicTrack) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit
) {
    when (destination) {
        is MusicLibraryDestination.Home -> {
            // Filter chips + Create Playlist button
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onOpenCreatePlaylist,
                        shape = RoundedCornerShape(50),
                        color = LibGreen,
                        modifier = Modifier.testTag("music_create_playlist_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = "Create playlist",
                                tint = Color.Black,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isHindi) "नई प्लेलिस्ट" else "New Playlist",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.Black
                            )
                        }
                    }

                    val filters = listOf(
                        0 to (if (isHindi) "सभी" else "All"),
                        1 to (if (isHindi) "प्लेलिस्ट" else "Playlists"),
                        2 to (if (isHindi) "डाउनलोड" else "Downloads")
                    )
                    filters.forEach { (idx, label) ->
                        val active = libraryFilter == idx
                        Surface(
                            onClick = { onSelectFilter(idx) },
                            shape = RoundedCornerShape(50),
                            color = if (active) Color.White else LibElevated,
                            modifier = Modifier.testTag("music_lib_filter_$idx")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.Black else LibTextPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // 1. Iconic Spotify Liked Songs Card
            if (libraryFilter == 0 || libraryFilter == 1) {
                item {
                    Card(
                        onClick = { onNavigate(MusicLibraryDestination.LikedSongs) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = LibSurface),
                        border = BorderStroke(1.dp, Color(0xFF7C3AED).copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("music_liked_songs_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF450AF5), Color(0xFF8E2DE2), Color(0xFFC4EFD9))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Favorite,
                                    contentDescription = "Liked Songs",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isHindi) "पसंदीदा गाने (Liked Songs)" else "Liked Songs",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = LibTextPrimary
                                )
                                Text(
                                    text = if (isHindi) "${music.likedTracks.size} गाने • प्राइवेट कलेक्शन"
                                    else "${music.likedTracks.size} songs • Synced to your account",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LibTextSecondary
                                )
                            }
                            if (music.likedTracks.isNotEmpty()) {
                                Surface(
                                    onClick = { onPlayPlaylist(music.likedTracks, 0) },
                                    shape = CircleShape,
                                    color = LibGreen,
                                    modifier = Modifier.size(42.dp).testTag("music_liked_quick_play_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = "Play Liked Songs",
                                            tint = Color.Black,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Offline Downloads Card (0 KB data, works without internet)
            if (libraryFilter == 0 || libraryFilter == 2) {
                item {
                    val totalSizeText = MusicDownloadManager.formatBytesReadable(music.totalDownloadedBytes)
                    Card(
                        onClick = { onNavigate(MusicLibraryDestination.Downloads) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = LibSurface),
                        border = BorderStroke(1.dp, LibGreen.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("music_downloads_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF0F766E), Color(0xFF1DB954))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.DownloadDone,
                                    contentDescription = "Offline Downloads",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isHindi) "ऑफ़लाइन डाउनलोड्स" else "Offline Downloads",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = LibTextPrimary
                                )
                                Text(
                                    text = if (music.downloadedTracks.isEmpty()) {
                                        if (isHindi) "बिना इंटरनेट सुनने के लिए गाने डाउनलोड करें"
                                        else "Download songs to play 100% offline • 0 Data"
                                    } else {
                                        if (isHindi) "${music.downloadedTracks.size} गाने • $totalSizeText • बिना नेट चलेगा"
                                        else "${music.downloadedTracks.size} songs • $totalSizeText • 0 Data"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (music.downloadedTracks.isNotEmpty()) LibGreen else LibTextSecondary
                                )
                            }
                            if (music.downloadedTracks.isNotEmpty()) {
                                Surface(
                                    onClick = {
                                        onPlayPlaylist(music.downloadedTracks.map { it.track }, 0)
                                    },
                                    shape = CircleShape,
                                    color = LibGreen,
                                    modifier = Modifier.size(42.dp).testTag("music_downloads_quick_play_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = "Play Downloads",
                                            tint = Color.Black,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Custom Playlists Section
            if (libraryFilter == 0 || libraryFilter == 1) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "आपकी प्लेलिस्ट (${music.customPlaylists.size})"
                            else "Your Playlists (${music.customPlaylists.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = LibTextPrimary
                        )
                    }
                }

                if (music.customPlaylists.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = LibSurface,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp, horizontal = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("🎧", fontSize = 30.sp)
                                Text(
                                    text = if (isHindi) "अभी कोई कस्टम प्लेलिस्ट नहीं है"
                                    else "Create your first playlist",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LibTextPrimary
                                )
                                Text(
                                    text = if (isHindi) "पढ़ाई, नाइट ड्राइव या दोस्त के साथ शेयर करने के लिए अपनी प्लेलिस्ट बनाएं।"
                                    else "Make playlists for late-night study, road trips, or share one with $friendName.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LibTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onOpenCreatePlaylist,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = LibGreen,
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (isHindi) "+ प्लेलिस्ट बनाएं" else "+ Create Playlist",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        music.customPlaylists,
                        key = { _, pl -> "pl_${pl.id}" }
                    ) { idx, playlist ->
                        SpotifyPlaylistListCard(
                            playlist = playlist,
                            isHindi = isHindi,
                            friendName = friendName,
                            onOpen = { onNavigate(MusicLibraryDestination.PlaylistDetail(playlist.id)) },
                            onQuickPlay = { onPlayPlaylist(playlist.tracks, 0) },
                            modifier = Modifier.testTag("music_playlist_card_$idx")
                        )
                    }
                }
            }
        }

        is MusicLibraryDestination.LikedSongs -> {
            item {
                SpotifyCollectionHeroHeader(
                    title = if (isHindi) "पसंदीदा गाने" else "Liked Songs",
                    subtitle = if (isHindi) "${music.likedTracks.size} गाने • टैप करें और साथ सुनें"
                    else "${music.likedTracks.size} songs • Tap any song to play together",
                    emoji = "💚",
                    gradientColors = listOf(Color(0xFF450AF5), Color(0xFF6D28D9), LibSurface),
                    canPlay = music.likedTracks.isNotEmpty(),
                    canDelete = false,
                    onBack = { onNavigate(MusicLibraryDestination.Home) },
                    onPlayAll = { onPlayPlaylist(music.likedTracks, 0) },
                    onDeleteCollection = {}
                )
            }
            if (music.likedTracks.isEmpty()) {
                item {
                    SpotifyEmptyCollectionNotice(
                        emoji = "💚",
                        title = if (isHindi) "कोई पसंदीदा गाना नहीं" else "No Liked Songs yet",
                        subtitle = if (isHindi) "किसी भी गाने पर ❤️ दबाएं और यहाँ सेव करें।"
                        else "Tap the heart icon on any song to save it here."
                    )
                }
            } else {
                itemsIndexed(music.likedTracks, key = { idx, tr -> "lk_${tr.id}_$idx" }) { idx, track ->
                    val isCurrent = music.currentTrack?.id == track.id
                    SpotifyLibraryTrackRow(
                        track = track,
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && music.isPlaying,
                        isBuffering = isCurrent && music.isBuffering,
                        isLiked = true,
                        isDownloaded = music.isTrackDownloaded(track.id),
                        downloadProgress = music.downloadProgressFor(track.id),
                        extraSubtitle = null,
                        isHindi = isHindi,
                        onPlay = { onPlayPlaylist(music.likedTracks, idx) },
                        onToggleLike = { onToggleLikeTrack(track) },
                        onDownloadOrDelete = {
                            if (music.isTrackDownloaded(track.id)) onDeleteDownload(track.id)
                            else onDownloadTrack(track)
                        },
                        onAddToPlaylist = { onOpenAddToPlaylist(track) },
                        onRemove = null,
                        modifier = Modifier.testTag("music_liked_row_$idx")
                    )
                }
            }
        }

        is MusicLibraryDestination.Downloads -> {
            val totalSize = MusicDownloadManager.formatBytesReadable(music.totalDownloadedBytes)
            item {
                SpotifyCollectionHeroHeader(
                    title = if (isHindi) "ऑफ़लाइन डाउनलोड्स" else "Offline Downloads",
                    subtitle = if (isHindi) "${music.downloadedTracks.size} गाने • $totalSize • 0 KB डेटा"
                    else "${music.downloadedTracks.size} songs • $totalSize • 100% Offline Ready",
                    emoji = "📥",
                    gradientColors = listOf(Color(0xFF0F766E), Color(0xFF14532D), LibSurface),
                    canPlay = music.downloadedTracks.isNotEmpty(),
                    canDelete = false,
                    onBack = { onNavigate(MusicLibraryDestination.Home) },
                    onPlayAll = { onPlayPlaylist(music.downloadedTracks.map { it.track }, 0) },
                    onDeleteCollection = {}
                )
            }
            if (music.downloadedTracks.isEmpty()) {
                item {
                    SpotifyEmptyCollectionNotice(
                        emoji = "⬇️",
                        title = if (isHindi) "कोई डाउनलोड किया गाना नहीं" else "No offline songs yet",
                        subtitle = if (isHindi) "गाने के पास डाउनलोड आइकन दबाएं — फिर बिना इंटरनेट भी चलेगा!"
                        else "Tap the download button on any song to listen without internet or mobile data."
                    )
                }
            } else {
                val allTracks = music.downloadedTracks.map { it.track }
                itemsIndexed(music.downloadedTracks, key = { _, dl -> "dl_${dl.track.id}" }) { idx, dl ->
                    val isCurrent = music.currentTrack?.id == dl.track.id
                    val sizeText = MusicDownloadManager.formatBytesReadable(dl.fileSizeBytes)
                    SpotifyLibraryTrackRow(
                        track = dl.track,
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && music.isPlaying,
                        isBuffering = isCurrent && music.isBuffering,
                        isLiked = music.isTrackLiked(dl.track.id),
                        isDownloaded = true,
                        downloadProgress = null,
                        extraSubtitle = "Offline • $sizeText",
                        isHindi = isHindi,
                        onPlay = { onPlayPlaylist(allTracks, idx) },
                        onToggleLike = { onToggleLikeTrack(dl.track) },
                        onDownloadOrDelete = { onDeleteDownload(dl.track.id) },
                        onAddToPlaylist = { onOpenAddToPlaylist(dl.track) },
                        onRemove = { onDeleteDownload(dl.track.id) },
                        modifier = Modifier.testTag("music_download_row_$idx")
                    )
                }
            }
        }

        is MusicLibraryDestination.PlaylistDetail -> {
            val playlist = music.customPlaylists.firstOrNull { it.id == destination.playlistId }
            if (playlist == null) {
                item {
                    SpotifyEmptyCollectionNotice(
                        emoji = "🎵",
                        title = if (isHindi) "प्लेलिस्ट नहीं मिली" else "Playlist not found",
                        subtitle = if (isHindi) "वापस लाइब्रेरी पर जाएं।" else "Return to your library."
                    )
                }
            } else {
                val isOwner = playlist.ownerUid == music.currentUserId || playlist.ownerUid.isBlank()
                item {
                    SpotifyCollectionHeroHeader(
                        title = playlist.name,
                        subtitle = buildString {
                            append("${playlist.tracks.size} ")
                            append(if (isHindi) "गाने" else "songs")
                            if (playlist.isSharedWithFriend) {
                                append(if (isHindi) " • $friendName के साथ साझा" else " • Shared with $friendName")
                            }
                        },
                        emoji = playlist.emoji,
                        gradientColors = listOf(Color(0xFF1E3A8A), Color(0xFF1F2937), LibSurface),
                        canPlay = playlist.tracks.isNotEmpty(),
                        canDelete = isOwner,
                        onBack = { onNavigate(MusicLibraryDestination.Home) },
                        onPlayAll = { onPlayPlaylist(playlist.tracks, 0) },
                        onDeleteCollection = {
                            onDeletePlaylist(playlist.id)
                            onNavigate(MusicLibraryDestination.Home)
                        }
                    )
                }
                if (playlist.tracks.isEmpty()) {
                    item {
                        SpotifyEmptyCollectionNotice(
                            emoji = playlist.emoji,
                            title = if (isHindi) "प्लेलिस्ट खाली है" else "This playlist is empty",
                            subtitle = if (isHindi) "गाने खोजें और किसी भी गाने पर '+' प्लेलिस्ट आइकन दबाकर यहाँ जोड़ें।"
                            else "Search any song and tap the playlist icon to add songs here."
                        )
                    }
                } else {
                    itemsIndexed(playlist.tracks, key = { idx, tr -> "pld_${tr.id}_$idx" }) { idx, track ->
                        val isCurrent = music.currentTrack?.id == track.id
                        SpotifyLibraryTrackRow(
                            track = track,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && music.isPlaying,
                            isBuffering = isCurrent && music.isBuffering,
                            isLiked = music.isTrackLiked(track.id),
                            isDownloaded = music.isTrackDownloaded(track.id),
                            downloadProgress = music.downloadProgressFor(track.id),
                            extraSubtitle = null,
                            isHindi = isHindi,
                            onPlay = { onPlayPlaylist(playlist.tracks, idx) },
                            onToggleLike = { onToggleLikeTrack(track) },
                            onDownloadOrDelete = {
                                if (music.isTrackDownloaded(track.id)) onDeleteDownload(track.id)
                                else onDownloadTrack(track)
                            },
                            onAddToPlaylist = { onOpenAddToPlaylist(track) },
                            onRemove = { onRemoveTrackFromPlaylist(playlist.id, track.id) },
                            modifier = Modifier.testTag("music_playlist_track_row_$idx")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyPlaylistListCard(
    playlist: MusicPlaylist,
    isHindi: Boolean,
    friendName: String,
    onOpen: () -> Unit,
    onQuickPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = LibSurface),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(LibElevated),
                contentAlignment = Alignment.Center
            ) {
                val firstArt = playlist.tracks.firstOrNull()?.artworkUrl.orEmpty()
                if (firstArt.isNotBlank()) {
                    AsyncImage(
                        model = firstArt,
                        contentDescription = playlist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(playlist.emoji, fontSize = 24.sp)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${playlist.emoji} ${playlist.name}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = LibTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isHindi) "${playlist.tracks.size} गाने" else "${playlist.tracks.size} songs",
                        style = MaterialTheme.typography.labelSmall,
                        color = LibTextSecondary
                    )
                    if (playlist.isSharedWithFriend) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = LibGreen.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = if (isHindi) "साझा • $friendName" else "Shared • $friendName",
                                style = MaterialTheme.typography.labelSmall,
                                color = LibGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            if (playlist.tracks.isNotEmpty()) {
                IconButton(
                    onClick = onQuickPlay,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Play ${playlist.name}",
                        tint = LibGreen,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotifyCollectionHeroHeader(
    title: String,
    subtitle: String,
    emoji: String,
    gradientColors: List<Color>,
    canPlay: Boolean,
    canDelete: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onDeleteCollection: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(gradientColors))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.35f),
                    modifier = Modifier.size(40.dp).testTag("music_library_detail_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Library",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (canDelete) {
                    IconButton(
                        onClick = onDeleteCollection,
                        modifier = Modifier.size(40.dp).testTag("music_playlist_delete_btn")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete playlist",
                            tint = Color(0xFFFCA5A5)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "$emoji $title",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Surface(
                    onClick = onPlayAll,
                    enabled = canPlay,
                    shape = CircleShape,
                    color = if (canPlay) LibGreen else LibElevated,
                    modifier = Modifier.size(50.dp).testTag("music_library_play_all_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "Play all",
                            tint = if (canPlay) Color.Black else LibTextSecondary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyEmptyCollectionNotice(
    emoji: String,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(emoji, fontSize = 36.sp)
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = LibTextPrimary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = LibTextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SpotifyLibraryTrackRow(
    track: MusicTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isLiked: Boolean,
    isDownloaded: Boolean,
    downloadProgress: Int?,
    extraSubtitle: String?,
    isHindi: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onDownloadOrDelete: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isCurrent) LibElevated else LibSurface)
            .clickable(onClick = onPlay)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(LibElevated),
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
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = LibTextSecondary)
            }
            if (isBuffering) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LibGreen, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                }
            } else if (isPlaying) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = "Playing", tint = LibGreen, modifier = Modifier.size(22.dp))
                }
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if (isCurrent) LibGreen else LibTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isDownloaded) {
                    Icon(
                        Icons.Default.OfflinePin,
                        contentDescription = "Offline ready",
                        tint = LibGreen,
                        modifier = Modifier.size(13.dp)
                    )
                }
                val durStr = if (track.durationSec > 0L) " • ${MusicSyncEngine.formatDurationMs(track.durationSec * 1000L)}" else ""
                Text(
                    text = when {
                        downloadProgress != null -> if (isHindi) "डाउनलोड हो रहा है $downloadProgress%..." else "Downloading $downloadProgress%..."
                        !extraSubtitle.isNullOrBlank() -> "${track.artist} • $extraSubtitle"
                        else -> "${track.artist}$durStr"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (downloadProgress != null || isDownloaded) LibGreen else LibTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(onClick = onToggleLike, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (isLiked) "Unlike song" else "Like song",
                tint = if (isLiked) LibGreen else LibTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        if (onRemove != null) {
            IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Remove",
                    tint = LibTextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        } else {
            SpotifyDownloadMiniButton(
                isDownloaded = isDownloaded,
                downloadProgress = downloadProgress,
                isLive = track.liveStream,
                onClick = onDownloadOrDelete
            )
            IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.PlaylistAdd,
                    contentDescription = "Add to playlist",
                    tint = LibTextSecondary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
internal fun SpotifyDownloadMiniButton(
    isDownloaded: Boolean,
    downloadProgress: Int?,
    isLive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isLive) return
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp)
    ) {
        when {
            downloadProgress != null -> {
                CircularProgressIndicator(
                    progress = { (downloadProgress / 100f).coerceIn(0.05f, 1f) },
                    color = LibGreen,
                    trackColor = Color.White.copy(alpha = 0.2f),
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(20.dp)
                )
            }
            isDownloaded -> {
                Icon(
                    Icons.Default.DownloadDone,
                    contentDescription = "Downloaded offline",
                    tint = LibGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
            else -> {
                Icon(
                    Icons.Default.Download,
                    contentDescription = "Download offline",
                    tint = LibTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun CreatePlaylistDialog(
    isLinked: Boolean,
    isHindi: Boolean,
    friendName: String,
    initialTrackTitle: String?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, emoji: String, sharedWithFriend: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf("🎵") }
    var shareWithFriend by remember { mutableStateOf(isLinked) }
    val emojis = listOf("🎵", "❤️", "🔥", "📚", "🌙", "🎧", "🚗", "🙏", "💜", "🎉")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LibSurface,
        titleContentColor = LibTextPrimary,
        textContentColor = LibTextSecondary,
        modifier = Modifier.testTag("music_create_playlist_dialog"),
        title = {
            Text(
                text = if (isHindi) "नई प्लेलिस्ट बनाएं" else "Create Playlist",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!initialTrackTitle.isNullOrBlank()) {
                    Text(
                        text = if (isHindi) "गाना जोड़ा जाएगा: $initialTrackTitle"
                        else "Will add: $initialTrackTitle",
                        style = MaterialTheme.typography.labelSmall,
                        color = LibGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    placeholder = {
                        Text(
                            if (isHindi) "जैसे: स्टडी वाइब्स, नाइट चिल..." else "e.g. Late Night Study, Road Trip...",
                            color = LibTextSecondary
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = LibElevated,
                        unfocusedContainerColor = LibElevated,
                        focusedTextColor = LibTextPrimary,
                        unfocusedTextColor = LibTextPrimary,
                        focusedBorderColor = LibGreen,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                        cursorColor = LibGreen
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("music_playlist_name_input")
                )

                Text(
                    text = if (isHindi) "आइकन चुनें" else "Choose icon",
                    style = MaterialTheme.typography.labelMedium,
                    color = LibTextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    emojis.forEach { em ->
                        val active = em == selectedEmoji
                        Surface(
                            onClick = { selectedEmoji = em },
                            shape = CircleShape,
                            color = if (active) LibGreen.copy(alpha = 0.28f) else LibElevated,
                            border = if (active) BorderStroke(1.5.dp, LibGreen) else null,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(em, fontSize = 18.sp)
                            }
                        }
                    }
                }

                if (isLinked) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "$friendName के साथ शेयर करें" else "Share with $friendName",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = LibTextPrimary
                            )
                            Text(
                                text = if (isHindi) "दोनों इस प्लेलिस्ट में गाने जोड़ पाएंगे"
                                else "Both of you can view & add songs together",
                                style = MaterialTheme.typography.labelSmall,
                                color = LibTextSecondary
                            )
                        }
                        Switch(
                            checked = shareWithFriend,
                            onCheckedChange = { shareWithFriend = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = LibGreen
                            ),
                            modifier = Modifier.testTag("music_playlist_share_switch")
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel", color = LibTextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isNotBlank()) {
                        onConfirm(name.trim(), selectedEmoji, shareWithFriend)
                    }
                },
                enabled = name.trim().isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = LibGreen, contentColor = Color.Black),
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("music_playlist_confirm_create_btn")
            ) {
                Text(if (isHindi) "बनाएं" else "Create", fontWeight = FontWeight.ExtraBold)
            }
        }
    )
}

@Composable
internal fun AddToPlaylistDialog(
    track: MusicTrack,
    isLiked: Boolean,
    isDownloaded: Boolean,
    customPlaylists: List<MusicPlaylist>,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleLike: () -> Unit,
    onDownload: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onCreateNewWithTrack: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LibSurface,
        titleContentColor = LibTextPrimary,
        textContentColor = LibTextSecondary,
        modifier = Modifier.testTag("music_add_to_playlist_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(LibElevated),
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
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = LibGreen)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = LibTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = LibTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Quick Actions Row (Queue + Like + Download)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onAddToQueue()
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = LibTextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isHindi) "कतार" else "Queue", color = LibTextPrimary, fontSize = 12.sp)
                    }
                    if (!track.liveStream) {
                        OutlinedButton(
                            onClick = {
                                onDownload()
                                onDismiss()
                            },
                            border = BorderStroke(1.dp, if (isDownloaded) LibGreen else Color.White.copy(alpha = 0.18f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                if (isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                                contentDescription = null,
                                tint = if (isDownloaded) LibGreen else LibTextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (isDownloaded) (if (isHindi) "सेव्ड" else "Saved") else (if (isHindi) "डाउनलोड" else "Save"),
                                color = if (isDownloaded) LibGreen else LibTextPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Liked Songs toggle row
                Surface(
                    onClick = {
                        onToggleLike()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = LibElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isLiked) LibGreen else LibTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isLiked) {
                                if (isHindi) "पसंदीदा गानों में सेव है" else "In Liked Songs"
                            } else {
                                if (isHindi) "पसंदीदा गानों में जोड़ें" else "Add to Liked Songs"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isLiked) LibGreen else LibTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (isLiked) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = LibGreen, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Create New Playlist CTA
                Button(
                    onClick = onCreateNewWithTrack,
                    colors = ButtonDefaults.buttonColors(containerColor = LibGreen, contentColor = Color.Black),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().testTag("music_add_dialog_new_playlist_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (isHindi) "नई प्लेलिस्ट बनाकर जोड़ें" else "New Playlist",
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (customPlaylists.isNotEmpty()) {
                    Text(
                        text = if (isHindi) "आपकी प्लेलिस्ट" else "Your Playlists",
                        style = MaterialTheme.typography.labelMedium,
                        color = LibTextSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    customPlaylists.take(6).forEachIndexed { idx, pl ->
                        val alreadyIn = pl.tracks.any { it.id == track.id }
                        Surface(
                            onClick = {
                                onSelectPlaylist(pl.id)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = LibElevated,
                            modifier = Modifier.fillMaxWidth().testTag("music_add_to_pl_$idx")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(pl.emoji, fontSize = 18.sp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pl.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = LibTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pl.tracks.size} ${if (isHindi) "गाने" else "songs"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LibTextSecondary
                                    )
                                }
                                Icon(
                                    imageVector = if (alreadyIn) Icons.Default.Check else Icons.Default.Add,
                                    contentDescription = null,
                                    tint = if (alreadyIn) LibGreen else LibTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "बंद करें" else "Close", color = LibTextSecondary)
            }
        }
    )
}

@Composable
internal fun ImportYouTubePlaylistDialog(
    isImporting: Boolean,
    errorMessage: String?,
    isLinked: Boolean,
    isHindi: Boolean,
    friendName: String,
    onDismiss: () -> Unit,
    onImport: (url: String, customName: String, emoji: String, sharedWithFriend: Boolean) -> Unit
) {
    var playlistUrl by remember { mutableStateOf("") }
    var customName by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf("📺") }
    var shareWithFriend by remember { mutableStateOf(isLinked) }
    val emojis = listOf("📺", "🎵", "🔥", "❤️", "📚", "🌙", "🎧", "🚗", "💜", "🎉")
    val detectedPlaylistId = remember(playlistUrl) {
        MusicSyncEngine.extractYouTubePlaylistId(playlistUrl)
    }

    AlertDialog(
        onDismissRequest = { if (!isImporting) onDismiss() },
        containerColor = LibSurface,
        titleContentColor = LibTextPrimary,
        textContentColor = LibTextSecondary,
        modifier = Modifier.testTag("music_import_yt_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFDC2626), Color(0xFF991B1B))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "YouTube प्लेलिस्ट इम्पोर्ट करें" else "Import YouTube Playlist",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = LibTextPrimary
                    )
                    Text(
                        text = if (isHindi) "सारे गाने अपने आप प्लेलिस्ट में जुड़ जाएंगे"
                        else "All songs will be imported into a Bhindla playlist",
                        style = MaterialTheme.typography.labelSmall,
                        color = LibTextSecondary
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                OutlinedTextField(
                    value = playlistUrl,
                    onValueChange = { if (it.length <= 400) playlistUrl = it },
                    enabled = !isImporting,
                    label = {
                        Text(
                            if (isHindi) "YouTube प्लेलिस्ट लिंक" else "YouTube Playlist Link",
                            color = LibTextSecondary
                        )
                    },
                    placeholder = {
                        Text(
                            "https://youtube.com/playlist?list=PL...",
                            color = LibTextSecondary.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Link,
                            contentDescription = null,
                            tint = if (detectedPlaylistId != null) LibGreen else Color(0xFFEF4444)
                        )
                    },
                    trailingIcon = {
                        if (playlistUrl.isNotBlank() && !isImporting) {
                            IconButton(
                                onClick = { playlistUrl = "" },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear link",
                                    tint = LibTextSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = LibElevated,
                        unfocusedContainerColor = LibElevated,
                        focusedTextColor = LibTextPrimary,
                        unfocusedTextColor = LibTextPrimary,
                        focusedBorderColor = if (detectedPlaylistId != null) LibGreen else Color(0xFFEF4444),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        cursorColor = LibGreen
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("music_import_yt_url_input")
                )

                if (detectedPlaylistId != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = LibGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isHindi) "प्लेलिस्ट लिंक पहचान लिया गया • इम्पोर्ट के लिए तैयार"
                            else "Playlist link detected • Ready to import",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = LibGreen
                        )
                    }
                } else {
                    Text(
                        text = if (isHindi) "YouTube या YouTube Music की किसी भी Public / Unlisted प्लेलिस्ट का शेयर लिंक पेस्ट करें।"
                        else "Paste any public or unlisted YouTube / YouTube Music playlist URL.",
                        style = MaterialTheme.typography.labelSmall,
                        color = LibTextSecondary
                    )
                }

                OutlinedTextField(
                    value = customName,
                    onValueChange = { if (it.length <= 60) customName = it },
                    enabled = !isImporting,
                    label = {
                        Text(
                            if (isHindi) "प्लेलिस्ट का नाम (वैकल्पिक)" else "Playlist Name (optional)",
                            color = LibTextSecondary
                        )
                    },
                    placeholder = {
                        Text(
                            if (isHindi) "खाली छोड़ने पर YouTube नाम अपने आप आएगा"
                            else "Auto-detect from YouTube if left blank",
                            color = LibTextSecondary.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = LibElevated,
                        unfocusedContainerColor = LibElevated,
                        focusedTextColor = LibTextPrimary,
                        unfocusedTextColor = LibTextPrimary,
                        focusedBorderColor = LibGreen,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                        cursorColor = LibGreen
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("music_import_yt_name_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    emojis.forEach { em ->
                        val active = em == selectedEmoji
                        Surface(
                            onClick = { if (!isImporting) selectedEmoji = em },
                            shape = CircleShape,
                            color = if (active) LibGreen.copy(alpha = 0.28f) else LibElevated,
                            border = if (active) BorderStroke(1.5.dp, LibGreen) else null,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(em, fontSize = 18.sp)
                            }
                        }
                    }
                }

                if (isLinked) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "$friendName के साथ शेयर करें" else "Share with $friendName",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = LibTextPrimary
                            )
                            Text(
                                text = if (isHindi) "दोनों इस इम्पोर्ट की गई प्लेलिस्ट के गाने सुन पाएंगे"
                                else "Both of you can play all imported songs together",
                                style = MaterialTheme.typography.labelSmall,
                                color = LibTextSecondary
                            )
                        }
                        Switch(
                            checked = shareWithFriend,
                            enabled = !isImporting,
                            onCheckedChange = { shareWithFriend = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = LibGreen
                            ),
                            modifier = Modifier.testTag("music_import_yt_share_switch")
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF450A0A),
                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("music_import_yt_error_banner")
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFCA5A5),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isImporting
            ) {
                Text(if (isHindi) "रद्द करें" else "Cancel", color = LibTextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (playlistUrl.trim().isNotBlank() && !isImporting) {
                        onImport(playlistUrl.trim(), customName.trim(), selectedEmoji, shareWithFriend)
                    }
                },
                enabled = playlistUrl.trim().isNotBlank() && !isImporting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LibGreen,
                    contentColor = Color.Black,
                    disabledContainerColor = LibElevated,
                    disabledContentColor = LibTextSecondary
                ),
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("music_import_yt_confirm_btn")
            ) {
                if (isImporting) {
                    CircularProgressIndicator(
                        color = LibGreen,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isHindi) "ला रहे हैं..." else "Importing...",
                        fontWeight = FontWeight.ExtraBold,
                        color = LibTextPrimary
                    )
                } else {
                    Text(
                        if (isHindi) "इम्पोर्ट करें" else "Import Playlist",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    )
}
