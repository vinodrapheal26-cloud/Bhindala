package com.example.music

import com.example.data.model.MusicRoomRecord

enum class MusicSourceType(val code: String) {
    AUDIUS("AUDIUS"),
    RADIO("RADIO"),
    ARCHIVE("ARCHIVE"),
    DIRECT_URL("DIRECT_URL");

    companion object {
        fun fromCode(code: String?): MusicSourceType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AUDIUS
    }
}

enum class MusicCategory(val id: String, val labelEn: String, val labelHi: String, val emoji: String) {
    TRENDING("TRENDING", "Trending", "ट्रेंडिंग", "🔥"),
    BOLLYWOOD("BOLLYWOOD", "Bollywood", "बॉलीवुड", "🎬"),
    LOFI_STUDY("LOFI_STUDY", "Lo-Fi Study", "स्टडी लो-फ़ाई", "📚"),
    LIVE_RADIO("LIVE_RADIO", "Live Radio", "लाइव रेडियो", "📻"),
    DEVOTIONAL("DEVOTIONAL", "Bhajan & Calm", "भजन व शांत", "🙏"),
    ENGLISH("ENGLISH", "English Hits", "इंग्लिश हिट्स", "🌍"),
    DIRECT_LINK("DIRECT_LINK", "Audio Link", "ऑडियो लिंक", "🔗")
}

data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String = "",
    val streamUrl: String,
    val sourceType: MusicSourceType = MusicSourceType.AUDIUS,
    val durationSec: Long = 0L,
    val bitrateKbps: Int = 64,
    val liveStream: Boolean = false,
    val addedByName: String = "",
    val addedByUid: String = ""
)

data class MusicTogetherUiState(
    val activeRoom: MusicRoomRecord? = null,
    val currentUserId: String = "",
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val queueIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: String = "ALL", // OFF, ONE, ALL
    val dataSaverEnabled: Boolean = true,
    val lastActionByName: String = "",
    val lastActionByUid: String = "",
    val isBackgroundServiceActive: Boolean = false,
    val selectedCategory: MusicCategory = MusicCategory.BOLLYWOOD,
    val searchQuery: String = "",
    val searchResults: List<MusicTrack> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val playbackError: String? = null,
    val isLinkedWithFriend: Boolean = false
) {
    val hasActiveMusic: Boolean
        get() = currentTrack != null && (isPlaying || isBuffering || activeRoom?.status == "ACTIVE")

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
}
