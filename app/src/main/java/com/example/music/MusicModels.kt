package com.example.music

import com.example.data.model.MusicRoomRecord

enum class MusicSourceType(val code: String) {
    YOUTUBE("YOUTUBE"),
    AUDIUS("AUDIUS"),
    RADIO("RADIO"),
    ARCHIVE("ARCHIVE"),
    DIRECT_URL("DIRECT_URL");

    companion object {
        fun fromCode(code: String?): MusicSourceType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: YOUTUBE
    }
}

enum class MusicCategory(
    val id: String,
    val labelEn: String,
    val labelHi: String,
    val emoji: String,
    val cardColorHex: Long,
    val searchSeed: String
) {
    BOLLYWOOD("BOLLYWOOD", "Bollywood Hits", "बॉलीवुड हिट्स", "🎬", 0xFFE13300, "top bollywood hindi songs"),
    TRENDING("TRENDING", "Trending India", "ट्रेंडिंग इंडिया", "🔥", 0xFF1E3264, "trending india hindi songs 2025"),
    ARIJIT_ROMANCE("ARIJIT_ROMANCE", "Romance & Arijit", "रोमांटिक व अरिजीत", "💜", 0xFF8D67AB, "arijit singh romantic hindi songs"),
    PUNJABI("PUNJABI", "Punjabi Beats", "पंजाबी बीट्स", "🥁", 0xFFBA5D07, "top punjabi songs diljit shubh"),
    LOFI_STUDY("LOFI_STUDY", "Lo-Fi Study", "स्टडी लो-फ़ाई", "📚", 0xFF0D73EC, "hindi lofi chill study beats slowed"),
    RETRO_90S("RETRO_90S", "90s Evergreen", "90s सदाबहार", "📻", 0xFFAF2896, "90s bollywood evergreen hits"),
    DEVOTIONAL("DEVOTIONAL", "Bhajan & Calm", "भजन व शांत", "🙏", 0xFF148A08, "peaceful hindi bhajan krishna shiva"),
    ENGLISH("ENGLISH", "English Pop", "इंग्लिश पॉप", "🌍", 0xFF503750, "top english pop acoustic hits")
}

data class PlayableAudioCandidate(
    val streamUrl: String,
    val userAgent: String = "",
    val bitrateKbps: Int = 96,
    val liveStream: Boolean = false,
    val sourceLabel: String = ""
)

data class ResolvedPlayableBundle(
    val track: MusicTrack,
    val candidates: List<PlayableAudioCandidate>
) {
    val primary: PlayableAudioCandidate?
        get() = candidates.firstOrNull()
}

data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String = "",
    val streamUrl: String,
    val sourceType: MusicSourceType = MusicSourceType.YOUTUBE,
    val durationSec: Long = 0L,
    val bitrateKbps: Int = 64,
    val liveStream: Boolean = false,
    val addedByName: String = "",
    val addedByUid: String = "",
    val resolvedUserAgent: String = ""
)

data class MusicPlaylist(
    val id: String,
    val name: String,
    val emoji: String = "🎵",
    val tracks: List<MusicTrack> = emptyList(),
    val isLikedPlaylist: Boolean = false,
    val isSharedWithFriend: Boolean = false,
    val ownerUid: String = "",
    val ownerName: String = ""
)

data class DownloadedMusicTrack(
    val track: MusicTrack,
    val localFilePath: String,
    val fileSizeBytes: Long,
    val downloadedAtMillis: Long
)

data class MusicWebPlaybackCommand(
    val commandId: Long = 0L,
    val videoId: String = "",
    val shouldPlay: Boolean = false,
    val positionMs: Long = 0L,
    val seekRequested: Boolean = false,
    val stopOnly: Boolean = false,
    val skipDirection: Int = 0
)

data class SyncedYouTubePlaylist(
    val id: String,
    val title: String,
    val thumbnailUrl: String = "",
    val subtitle: String = "",
    val itemCount: Int = 0,
    val isLikedPlaylist: Boolean = false
)

data class YouTubeLibraryItem(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val thumbnailUrl: String = "",
    val position: Int = 0
)

data class YouTubeAccountSyncState(
    val signedIn: Boolean = false,
    val hasOAuthAccess: Boolean = false,
    val accountName: String = "",
    val avatarUrl: String = "",
    val firebaseEmail: String = "",
    val lastSyncedAtMs: Long = 0L,
    val isSyncing: Boolean = false,
    val isUsingOfflineCache: Boolean = false,
    val needsReconnect: Boolean = false,
    val errorMessage: String? = null,
    val permissionDeniedFallback: Boolean = false,
    val likedItems: List<YouTubeLibraryItem> = emptyList(),
    val selectedPlaylistId: String? = null,
    val selectedPlaylistTitle: String = "",
    val selectedPlaylistItems: List<YouTubeLibraryItem> = emptyList(),
    val isLoadingItems: Boolean = false,
    val itemsErrorMessage: String? = null
)

data class MusicTogetherUiState(
    val activeRoom: MusicRoomRecord? = null,
    val currentUserId: String = "",
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val queueIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val bufferingStatusText: String? = null,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: String = "ALL", // OFF, ONE, ALL
    val dataSaverEnabled: Boolean = true,
    val lastActionByName: String = "",
    val lastActionByUid: String = "",
    val isBackgroundServiceActive: Boolean = false,
    val isWebPlayerMode: Boolean = false,
    val webPlayerCommand: MusicWebPlaybackCommand = MusicWebPlaybackCommand(),
    val selectedCategory: MusicCategory = MusicCategory.BOLLYWOOD,
    val searchQuery: String = "",
    val searchSuggestions: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val searchResults: List<MusicTrack> = emptyList(),
    val homeTracks: List<MusicTrack> = emptyList(),
    val isSearching: Boolean = false,
    val isLoadingHome: Boolean = false,
    val searchError: String? = null,
    val playbackError: String? = null,
    val isLinkedWithFriend: Boolean = false,
    val likedTracks: List<MusicTrack> = emptyList(),
    val customPlaylists: List<MusicPlaylist> = emptyList(),
    val downloadedTracks: List<DownloadedMusicTrack> = emptyList(),
    val downloadingProgress: Map<String, Int> = emptyMap(),
    val isImportingPlaylist: Boolean = false,
    val playlistImportError: String? = null,
    val youTubeAccountSync: YouTubeAccountSyncState = YouTubeAccountSyncState(),
    val syncedYouTubePlaylists: List<SyncedYouTubePlaylist> = emptyList()
) {
    val hasActiveMusic: Boolean
        get() = currentTrack != null && (isPlaying || isBuffering || isWebPlayerMode || activeRoom?.status == "ACTIVE")

    val estimatedMbPerMin: Double
        get() = MusicSyncEngine.estimateDataMbPerMinute(
            bitrateKbps = currentTrack?.bitrateKbps ?: if (dataSaverEnabled) 64 else 128,
            dataSaverEnabled = dataSaverEnabled
        )

    val isFriendCurrentlyPlaying: Boolean
        get() {
            val room = activeRoom ?: return false
            return room.status == "ACTIVE" &&
                room.currentStreamUrl.isNotBlank() &&
                room.updatedByUid.isNotBlank() &&
                room.updatedByUid != currentUserId
        }

    val totalDownloadedBytes: Long
        get() = downloadedTracks.sumOf { it.fileSizeBytes }

    fun isTrackLiked(trackId: String): Boolean = likedTracks.any { it.id == trackId }

    fun isTrackDownloaded(trackId: String): Boolean = downloadedTracks.any { it.track.id == trackId }

    fun downloadProgressFor(trackId: String): Int? = downloadingProgress[trackId]
}
