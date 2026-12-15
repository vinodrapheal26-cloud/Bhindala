package com.example.music

import com.example.data.model.MusicRoomRecord
import kotlin.math.abs

/**
 * Pure-Kotlin, zero-Android-dependency engine for Divyadristhi Music Together:
 * - Drift-compensated real-time playback synchronization between 2 phones
 * - Queue navigation & repeat modes (OFF, ONE, ALL)
 * - Compact RFC-8259 JSON encoding/decoding for Firestore queue storage
 * - Multi-source ad-free audio catalog JSON parsers (Audius, Radio Browser, Internet Archive)
 * - Direct audio URL validation & low-data bitrate calculations
 */
object MusicSyncEngine {

    const val DEFAULT_SYNC_TOLERANCE_MS = 2_200L
    const val MAX_QUEUE_SIZE = 40
    const val MAX_PLAYLIST_TRACKS = 100
    const val AUDIUS_APP_NAME = "Bhindla"

    /**
     * Computes the expected playback position at [nowEpochMs] given a room snapshot's
     * [basePositionMs], [updatedAtEpochMs], and [isPlaying] flag.
     */
    fun computeSyncedPositionMs(
        basePositionMs: Long,
        updatedAtEpochMs: Long,
        nowEpochMs: Long,
        isPlaying: Boolean,
        durationMs: Long,
        isLiveStream: Boolean
    ): Long {
        if (isLiveStream) return 0L
        val safeBase = basePositionMs.coerceAtLeast(0L)
        val elapsed = if (isPlaying && updatedAtEpochMs > 0L && nowEpochMs > updatedAtEpochMs) {
            (nowEpochMs - updatedAtEpochMs).coerceAtMost(3_600_000L) // cap runaway clock skew to 1h
        } else {
            0L
        }
        val target = safeBase + elapsed
        return if (durationMs > 0L) target.coerceIn(0L, durationMs) else target
    }

    /**
     * Returns true when local player drift exceeds [toleranceMs] so we seek smoothly
     * without constant jittery micro-seeks.
     */
    fun shouldSeekForSync(
        localPositionMs: Long,
        targetPositionMs: Long,
        isLiveStream: Boolean,
        toleranceMs: Long = DEFAULT_SYNC_TOLERANCE_MS
    ): Boolean {
        if (isLiveStream) return false
        return abs(localPositionMs - targetPositionMs) > toleranceMs
    }

    fun nextTrackIndex(currentIndex: Int, queueSize: Int, repeatMode: String): Int? {
        if (queueSize <= 0) return null
        return when (repeatMode.uppercase()) {
            "ONE" -> currentIndex.coerceIn(0, queueSize - 1)
            "ALL" -> (currentIndex + 1) % queueSize
            else -> if (currentIndex + 1 < queueSize) currentIndex + 1 else null
        }
    }

    fun previousTrackIndex(
        currentIndex: Int,
        currentPositionMs: Long,
        queueSize: Int,
        repeatMode: String
    ): Int? {
        if (queueSize <= 0) return null
        // If more than 4 seconds into song, restart current song first
        if (currentPositionMs > 4_000L) return currentIndex.coerceIn(0, queueSize - 1)
        return when {
            currentIndex > 0 -> currentIndex - 1
            repeatMode.equals("ALL", ignoreCase = true) -> queueSize - 1
            else -> 0
        }
    }

    fun cycleRepeatMode(current: String): String = when (current.uppercase()) {
        "ALL" -> "ONE"
        "ONE" -> "OFF"
        else -> "ALL"
    }

    /**
     * Estimates mobile data usage in MB per minute from audio bitrate.
     * Example: 64 kbps = 64 * 60 / 8 / 1024 = ~0.47 MB/min (vs ~15 MB/min for 720p video).
     */
    fun estimateDataMbPerMinute(bitrateKbps: Int, dataSaverEnabled: Boolean): Double {
        val effectiveKbps = when {
            bitrateKbps > 0 -> if (dataSaverEnabled) bitrateKbps.coerceAtMost(96) else bitrateKbps
            dataSaverEnabled -> 64
            else -> 128
        }
        return (effectiveKbps * 60.0) / 8.0 / 1024.0
    }

    fun formatDurationMs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, mins, secs)
        } else {
            "%d:%02d".format(mins, secs)
        }
    }

    /**
     * Validates a user-pasted direct audio URL or Audius web track URL.
     * Rejects unsafe schemes like javascript:, file:, content:, data:.
     */
    fun validateDirectAudioUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank() || trimmed.length > 1000) return null
        val lower = trimmed.lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return null
        if (lower.contains("javascript:") || lower.contains(" ") || lower.contains("\n")) return null
        val hostPart = trimmed.substringAfter("://").substringBefore("/")
        if (hostPart.isBlank() || !hostPart.contains(".")) return null
        return trimmed
    }

    fun extractTrackFromRoom(room: MusicRoomRecord): MusicTrack? {
        if (room.currentStreamUrl.isBlank() && room.currentTrackId.isBlank()) return null
        return MusicTrack(
            id = room.currentTrackId.ifBlank { "room_${room.id}" },
            title = room.currentTrackTitle.ifBlank { "Untitled Track" },
            artist = room.currentTrackArtist.ifBlank { "Unknown Artist" },
            artworkUrl = room.currentTrackArtworkUrl,
            streamUrl = room.currentStreamUrl,
            sourceType = MusicSourceType.fromCode(room.sourceType),
            durationSec = room.durationSec,
            bitrateKbps = room.bitrateKbps.toInt().coerceIn(0, 1024),
            liveStream = room.liveStream,
            addedByName = room.updatedByName,
            addedByUid = room.updatedByUid
        )
    }

    // --- PURE-KOTLIN JSON CODEC FOR SHARED QUEUE ---

    fun encodeQueue(tracks: List<MusicTrack>): String = encodeTrackList(tracks, MAX_QUEUE_SIZE)

    fun encodePlaylistTracks(tracks: List<MusicTrack>): String = encodeTrackList(tracks, MAX_PLAYLIST_TRACKS)

    private fun encodeTrackList(tracks: List<MusicTrack>, maxItems: Int): String {
        val limited = tracks.take(maxItems)
        val sb = StringBuilder(limited.size * 180 + 4)
        sb.append('[')
        limited.forEachIndexed { idx, t ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            sb.append("\"id\":\"").append(escapeJson(t.id.take(160))).append("\",")
            sb.append("\"title\":\"").append(escapeJson(t.title.take(180))).append("\",")
            sb.append("\"artist\":\"").append(escapeJson(t.artist.take(140))).append("\",")
            sb.append("\"artworkUrl\":\"").append(escapeJson(t.artworkUrl.take(500))).append("\",")
            sb.append("\"streamUrl\":\"").append(escapeJson(canonicalStreamRef(t).take(900))).append("\",")
            sb.append("\"sourceType\":\"").append(t.sourceType.code).append("\",")
            sb.append("\"durationSec\":").append(t.durationSec.coerceIn(0L, 86400L)).append(',')
            sb.append("\"bitrateKbps\":").append(t.bitrateKbps.coerceIn(0, 1024)).append(',')
            sb.append("\"liveStream\":").append(t.liveStream).append(',')
            sb.append("\"addedByName\":\"").append(escapeJson(t.addedByName.take(60))).append("\",")
            sb.append("\"addedByUid\":\"").append(escapeJson(t.addedByUid.take(128))).append("\"")
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun decodeQueue(json: String): List<MusicTrack> {
        val trimmed = json.trim()
        if (trimmed.length < 2 || !trimmed.startsWith("[")) return emptyList()
        val parsed = runCatching { MiniJsonParser(trimmed).parseValue() }.getOrNull() as? List<*>
            ?: return emptyList()
        return parsed.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val streamUrl = (obj["streamUrl"] as? String).orEmpty().trim()
            val title = (obj["title"] as? String).orEmpty().trim()
            if (streamUrl.isBlank() || title.isBlank()) return@mapNotNull null
            MusicTrack(
                id = (obj["id"] as? String).orEmpty().ifBlank { "tr_${streamUrl.hashCode()}" },
                title = title,
                artist = (obj["artist"] as? String).orEmpty().ifBlank { "Unknown Artist" },
                artworkUrl = (obj["artworkUrl"] as? String).orEmpty(),
                streamUrl = streamUrl,
                sourceType = MusicSourceType.fromCode(obj["sourceType"] as? String),
                durationSec = (obj["durationSec"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
                bitrateKbps = (obj["bitrateKbps"] as? Number)?.toInt()?.coerceIn(0, 1024) ?: 64,
                liveStream = (obj["liveStream"] as? Boolean) ?: false,
                addedByName = (obj["addedByName"] as? String).orEmpty(),
                addedByUid = (obj["addedByUid"] as? String).orEmpty()
            )
        }
    }

    // --- SPOTIFY-GRADE LIVE AUTOCOMPLETE & JIOSAAVN STUDIO CATALOG PARSERS ---

    /**
     * Parses Google/YouTube Music live autocomplete suggestions (`client=firefox` JSON array:
     * `["query", ["suggestion 1", "suggestion 2", ...]]`).
     */
    fun parseSuggestQueriesResponse(json: String): List<String> {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() as? List<*>
            ?: return emptyList()
        val suggestions = root.getOrNull(1) as? List<*> ?: return emptyList()
        return suggestions.mapNotNull { item ->
            when (item) {
                is String -> item.trim().takeIf { it.isNotBlank() }
                is List<*> -> (item.firstOrNull() as? String)?.trim()?.takeIf { it.isNotBlank() }
                else -> null
            }
        }.distinct().take(8)
    }

    /**
     * Parses JioSaavn `/api.php?__call=search.getResults` JSON into direct ad-free AAC/M4A studio tracks
     * (official Bollywood, Hindi, Punjabi, Regional, Bhajan & English songs with 500x500 album art).
     */
    fun parseJioSaavnSearchResponse(json: String, dataSaverEnabled: Boolean): List<MusicTrack> {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() as? Map<*, *>
            ?: return emptyList()
        val results = (root["results"] as? List<*>)
            ?: ((root["songs"] as? Map<*, *>)?.get("data") as? List<*>)
            ?: return emptyList()

        return results.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val id = (obj["id"] as? String).orEmpty().trim()
            val rawTitle = (obj["title"] as? String).orEmpty()
                .ifBlank { (obj["song"] as? String).orEmpty() }
            val title = decodeHtmlEntities(rawTitle).trim()
            if (id.isBlank() || title.isBlank()) return@mapNotNull null

            val moreInfo = obj["more_info"] as? Map<*, *>
            val encryptedUrl = (moreInfo?.get("encrypted_media_url") as? String)
                ?: (obj["encrypted_media_url"] as? String)
                ?: ""
            val directMediaUrl = decryptJioSaavnMediaUrl(encryptedUrl)
                ?: (obj["media_preview_url"] as? String)?.trim()?.takeIf { it.startsWith("https://") }
                ?: return@mapNotNull null

            val adaptedUrl = adaptSaavnBitrateUrl(directMediaUrl, dataSaverEnabled)
            val bitrateKbps = when {
                adaptedUrl.contains("_48.") -> 48
                adaptedUrl.contains("_96.") -> 96
                adaptedUrl.contains("_160.") -> 160
                adaptedUrl.contains("_320.") -> 320
                else -> if (dataSaverEnabled) 96 else 160
            }

            val artistMap = moreInfo?.get("artistMap") as? Map<*, *>
            val primaryArtists = (artistMap?.get("primary_artists") as? List<*>)
                ?.mapNotNull { (it as? Map<*, *>)?.get("name") as? String }
                ?.map { decodeHtmlEntities(it).trim() }
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.take(3)
                ?.joinToString(", ")
                .orEmpty()

            val fallbackArtist = decodeHtmlEntities(
                (obj["subtitle"] as? String).orEmpty()
                    .ifBlank { (moreInfo?.get("music") as? String).orEmpty() }
                    .ifBlank { (obj["primary_artists"] as? String).orEmpty() }
            ).substringBefore(" - ").trim()

            val artist = primaryArtists.ifBlank { fallbackArtist }.ifBlank { "Studio Artist" }
            val rawImg = (obj["image"] as? String).orEmpty().trim()
            val hdImg = rawImg
                .replace("http://", "https://")
                .replace("150x150", "500x500")
                .replace("50x50", "500x500")

            val durationSec = when (val d = moreInfo?.get("duration") ?: obj["duration"]) {
                is Number -> d.toLong().coerceAtLeast(0L)
                is String -> d.trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                else -> 0L
            }

            MusicTrack(
                id = "saavn_$id",
                title = title.take(180),
                artist = artist.take(140),
                artworkUrl = hdImg,
                streamUrl = adaptedUrl,
                sourceType = MusicSourceType.DIRECT_URL,
                durationSec = durationSec,
                bitrateKbps = bitrateKbps,
                liveStream = false
            )
        }.distinctBy { it.id }
    }

    /**
     * Decrypts JioSaavn's DES-ECB encrypted media URL into a direct HTTPS AAC/M4A CDN stream URL.
     * Pure-Kotlin Base64 decoder ensures API 24+ & pure JVM test compatibility.
     */
    fun decryptJioSaavnMediaUrl(encryptedBase64: String): String? {
        val clean = encryptedBase64.trim()
        if (clean.isBlank()) return null
        return runCatching {
            val cipherBytes = decodeBase64Pure(clean) ?: return null
            val keySpec = javax.crypto.spec.SecretKeySpec("38346591".toByteArray(Charsets.UTF_8), "DES")
            val cipher = javax.crypto.Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, keySpec)
            val decrypted = String(cipher.doFinal(cipherBytes), Charsets.UTF_8).trim()
            val httpsUrl = decrypted.replaceFirst("http://", "https://")
            httpsUrl.takeIf { it.startsWith("https://") }
        }.getOrNull()
    }

    /**
     * Switches JioSaavn CDN bitrate cleanly per device.
     * Uses `_96.mp4` (~0.70 MB/min) in Data Saver mode because `_96.mp4` is JioSaavn's canonical
     * universal stream (whereas `_48.mp4` returns HTTP 404 on many tracks), and `_160.mp4` in HD.
     */
    fun adaptSaavnBitrateUrl(url: String, dataSaverEnabled: Boolean): String {
        if (!url.contains("saavncdn.com", ignoreCase = true)) return url
        val targetSuffix = if (dataSaverEnabled) "_96.mp4" else "_160.mp4"
        return url.replace(Regex("_(48|96|160|320)\\.mp4", RegexOption.IGNORE_CASE), targetSuffix)
    }

    /**
     * Builds an ordered list of JioSaavn CDN bitrate fallback URLs so playback switches silently
     * if a specific bitrate variant returns 404 or stalls.
     */
    fun buildSaavnCandidateUrls(url: String, dataSaverEnabled: Boolean): List<Pair<String, Int>> {
        val clean = url.trim().replaceFirst("http://", "https://")
        if (!clean.contains("saavncdn.com", ignoreCase = true)) {
            return listOf(clean to if (dataSaverEnabled) 96 else 160)
        }
        val regex = Regex("_(48|96|160|320)\\.mp4", RegexOption.IGNORE_CASE)
        if (!regex.containsMatchIn(clean)) {
            return listOf(clean to if (dataSaverEnabled) 96 else 160)
        }
        val order = if (dataSaverEnabled) {
            listOf("_96.mp4" to 96, "_160.mp4" to 160, "_48.mp4" to 48)
        } else {
            listOf("_160.mp4" to 160, "_96.mp4" to 96, "_320.mp4" to 320)
        }
        val list = LinkedHashMap<String, Int>()
        order.forEach { (suffix, kbps) ->
            list[clean.replace(regex, suffix)] = kbps
        }
        // Always retain original URL as safety net
        val origKbps = when {
            clean.contains("_48.", ignoreCase = true) -> 48
            clean.contains("_160.", ignoreCase = true) -> 160
            clean.contains("_320.", ignoreCase = true) -> 320
            else -> 96
        }
        list.putIfAbsent(clean, origKbps)
        return list.entries.map { it.key to it.value }
    }

    /**
     * Parses community JioSaavn mirror JSON (`data.results[].downloadUrl[]`) as a fast backup studio catalog.
     */
    fun parseSaavnDevSearchResponse(json: String, dataSaverEnabled: Boolean): List<MusicTrack> {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() as? Map<*, *>
            ?: return emptyList()
        val data = root["data"] as? Map<*, *> ?: return emptyList()
        val results = data["results"] as? List<*> ?: return emptyList()
        return results.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val id = (obj["id"] as? String).orEmpty().trim()
            val title = decodeHtmlEntities((obj["name"] as? String).orEmpty()).trim()
            if (id.isBlank() || title.isBlank()) return@mapNotNull null

            val downloads = (obj["downloadUrl"] as? List<*>)?.mapNotNull { d ->
                val dm = d as? Map<*, *> ?: return@mapNotNull null
                val url = ((dm["url"] as? String) ?: (dm["link"] as? String)).orEmpty().trim()
                    .replaceFirst("http://", "https://")
                val qual = (dm["quality"] as? String).orEmpty().filter { it.isDigit() }.toIntOrNull() ?: 96
                if (url.startsWith("https://")) url to qual else null
            }.orEmpty()
            if (downloads.isEmpty()) return@mapNotNull null

            val chosen = if (dataSaverEnabled) {
                downloads.firstOrNull { it.second == 96 }
                    ?: downloads.firstOrNull { it.second == 160 }
                    ?: downloads.minByOrNull { it.second }
            } else {
                downloads.firstOrNull { it.second == 160 }
                    ?: downloads.firstOrNull { it.second == 320 }
                    ?: downloads.maxByOrNull { it.second }
            } ?: return@mapNotNull null

            val artistsObj = obj["artists"] as? Map<*, *>
            val primaryArtists = (artistsObj?.get("primary") as? List<*>)
                ?.mapNotNull { (it as? Map<*, *>)?.get("name") as? String }
                ?.map { decodeHtmlEntities(it).trim() }
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.take(3)
                ?.joinToString(", ")
                .orEmpty()
                .ifBlank { "Studio Artist" }

            val images = (obj["image"] as? List<*>)?.mapNotNull { im ->
                val m = im as? Map<*, *> ?: return@mapNotNull null
                ((m["url"] as? String) ?: (m["link"] as? String))?.trim()?.replaceFirst("http://", "https://")
            }.orEmpty()
            val artUrl = images.lastOrNull { it.startsWith("https://") }.orEmpty()

            val durationSec = when (val d = obj["duration"]) {
                is Number -> d.toLong().coerceAtLeast(0L)
                is String -> d.trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                else -> 0L
            }

            MusicTrack(
                id = "saavn_$id",
                title = title.take(180),
                artist = primaryArtists.take(140),
                artworkUrl = artUrl,
                streamUrl = chosen.first,
                sourceType = MusicSourceType.DIRECT_URL,
                durationSec = durationSec,
                bitrateKbps = chosen.second,
                liveStream = false
            )
        }.distinctBy { it.id }
    }

    /**
     * Detects YouTube-exclusive edits (slowed+reverb, lofi, remix, mashup, cover, live, 8D,
     * jukebox, acoustic, unplugged, etc.) so we NEVER substitute an unrelated studio original.
     */
    fun isRemixOrSpecialVersion(title: String): Boolean {
        val lower = title.lowercase()
        val keywords = listOf(
            "slowed", "reverb", "lofi", "lo-fi", "remix", "mashup",
            "cover", "unplugged", "8d", "bass boosted", "sped up",
            "nightcore", "karaoke", "instrumental", "dj ", " dj", "status",
            "jukebox", "nonstop", "non-stop", "medley", "acoustic", "live ",
            " live", "reprise", "female version", "male version", "ringtone",
            "piano", "guitar", "flute", "violin", "reaction", "shorts", "mash-up"
        )
        return keywords.any { lower.contains(it) }
    }

    private val TITLE_NOISE_REGEX = Regex(
        "\\b(official|video|audio|music|lyrical|lyric|lyrics|full|song|songs|4k|hd|uhd|mv|hd\\s*video|ft|feat|featuring|starring|new|latest|hit|hits|bollywood|t-series|tseries|sony|zee|yrf|tips|saregama|vevo|topic|records|presents|production|films|studio|original|motion|picture|soundtrack|ost)\\b",
        RegexOption.IGNORE_CASE
    )

    private val DASH_SPLIT_REGEX = Regex("\\s+[\\-–—:]\\s+")

    /**
     * Pure-Kotlin O(n) bracket stripper removing `(...)`, `[...]`, `{...}`, and `【...】`
     * without regex syntax hazards across Android ICU versions.
     */
    fun stripBracketedContent(raw: String): String {
        if (raw.isEmpty()) return raw
        val sb = StringBuilder(raw.length)
        var roundDepth = 0
        var squareDepth = 0
        var curlyDepth = 0
        var cjkDepth = 0
        for (ch in raw) {
            when (ch) {
                '(' -> { roundDepth++; sb.append(' ') }
                ')' -> if (roundDepth > 0) roundDepth-- else sb.append(' ')
                '[' -> { squareDepth++; sb.append(' ') }
                ']' -> if (squareDepth > 0) squareDepth-- else sb.append(' ')
                '{' -> { curlyDepth++; sb.append(' ') }
                '}' -> if (curlyDepth > 0) curlyDepth-- else sb.append(' ')
                '【' -> { cjkDepth++; sb.append(' ') }
                '】' -> if (cjkDepth > 0) cjkDepth-- else sb.append(' ')
                else -> if (roundDepth == 0 && squareDepth == 0 && curlyDepth == 0 && cjkDepth == 0) {
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    private fun normalizeTitleTokens(raw: String): List<String> =
        stripBracketedContent(raw.lowercase())
            .replace(TITLE_NOISE_REGEX, " ")
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }

    /**
     * Extracts candidate core song-title segments from a YouTube video title
     * (e.g. `"Kesariya - Official Video | Brahmastra | Ranbir, Alia"` -> `["kesariya"]`,
     * `"Arijit Singh - Tum Hi Ho | Aashiqui 2"` -> `["arijit singh", "tum hi ho", "arijit singh tum hi ho"]`).
     */
    private fun extractYouTubeTitleSegments(youtubeTitle: String): List<List<String>> {
        val beforePipe = stripBracketedContent(youtubeTitle)
            .substringBefore("|")
            .substringBefore("||")
            .substringBefore("//")
            .trim()
        val segments = mutableListOf<List<String>>()
        val dashParts = beforePipe.split(DASH_SPLIT_REGEX).map { it.trim() }.filter { it.isNotBlank() }
        dashParts.forEach { part ->
            val tokens = normalizeTitleTokens(part)
            if (tokens.isNotEmpty()) segments.add(tokens)
        }
        val wholeBeforePipe = normalizeTitleTokens(beforePipe)
        if (wholeBeforePipe.isNotEmpty() && segments.none { it == wholeBeforePipe }) {
            segments.add(wholeBeforePipe)
        }
        return segments
    }

    /**
     * Strict bidirectional title check between a YouTube track title and a Studio catalog title.
     * Prevents false-positive wrong songs such as `"Tum Se"` matching `"Tum Se Hi"`,
     * or `"Love"` matching `"Love Story"`.
     */
    fun isStrongTitleMatch(youtubeTitle: String, studioTitle: String): Boolean {
        val stTokens = normalizeTitleTokens(studioTitle)
        if (stTokens.isEmpty()) return false
        val ytSegments = extractYouTubeTitleSegments(youtubeTitle)
        if (ytSegments.isEmpty()) return false

        val stSet = stTokens.toSet()
        return ytSegments.any { segTokens ->
            val segSet = segTokens.toSet()
            // Never allow a single-word studio title to match a multi-word YouTube song name
            if (segSet.size >= 2 && stSet.size < 2) return@any false
            if (stSet.size >= 2 && segSet.size < 2) return@any false
            val overlap = stSet.count { it in segSet }
            if (overlap == 0) return@any false
            val studioCoverage = overlap.toDouble() / stSet.size.toDouble()
            val ytCoverage = overlap.toDouble() / segSet.size.toDouble()
            // Exact single-word match (e.g. "Kesariya" == "Kesariya") OR strict bidirectional multi-word match
            if (stSet.size == 1 && segSet.size == 1) {
                stTokens.first() == segTokens.first() && stTokens.first().length >= 3
            } else {
                studioCoverage >= 0.85 && ytCoverage >= 0.75
            }
        }
    }

    /**
     * Picks the strictly verified Studio track matching a YouTube track by:
     *  1. Rejecting all remixes/covers/lofi/live/jukeboxes (only exact YouTube video audio may play those).
     *  2. Requiring strict bidirectional title match ([isStrongTitleMatch]).
     *  3. Requiring duration compatibility (within 45s when both durations are known).
     *  4. For short 1-2 word titles, requiring artist/context confirmation (or distinctive single-word
     *     >= 6-char title with close duration) so two different songs sharing a short title NEVER swap!
     * Returns `null` if no candidate is a verified exact match (NEVER returns a random wrong song!).
     */
    fun findStrictStudioTrackMatch(
        youtubeTitle: String,
        youtubeArtist: String,
        youtubeDurationSec: Long,
        candidates: List<MusicTrack>
    ): MusicTrack? {
        if (youtubeTitle.isBlank() || candidates.isEmpty()) return null
        if (isRemixOrSpecialVersion(youtubeTitle)) return null

        val ytContextTokens = (normalizeTitleTokens(youtubeTitle) + normalizeTitleTokens(youtubeArtist))
            .filter { it !in setOf("youtube", "channel", "india", "hindi", "punjabi", "english") }
            .toSet()

        val verified = candidates.filter { cand ->
            if (!isStrongTitleMatch(youtubeTitle, cand.title)) return@filter false
            // Reject studio remixes/lofi/unplugged if the YouTube track wasn't one
            if (isRemixOrSpecialVersion(cand.title)) return@filter false
            val durDiff = if (youtubeDurationSec > 0L && cand.durationSec > 0L) {
                kotlin.math.abs(youtubeDurationSec - cand.durationSec)
            } else -1L
            // Duration sanity check: official music videos can have ~20-35s intro/outro vs studio audio,
            // but a >45s difference almost always indicates a completely different song or jukebox.
            if (durDiff >= 0L) {
                val maxAllowedDiff = maxOf(45L, (minOf(youtubeDurationSec, cand.durationSec) * 25L) / 100L).coerceAtMost(55L)
                if (durDiff > maxAllowedDiff) return@filter false
            }

            // Extra anti-wrong-song guard for short 1-2 word titles (e.g. "Dil", "Ishq", "Tera Naam"):
            // Require singer/composer/film context overlap OR a distinctive >=6-char exact word + close duration.
            val stTokens = normalizeTitleTokens(cand.title)
            val candArtistTokens = normalizeTitleTokens(cand.artist).toSet()
            val artistHits = candArtistTokens.count { it in ytContextTokens }
            if (stTokens.size <= 2 && artistHits == 0 && candArtistTokens.isNotEmpty()) {
                val isDistinctiveSingleWord = stTokens.size == 1 && stTokens.first().length >= 6
                val hasCloseDuration = durDiff in 0L..25L
                if (!(isDistinctiveSingleWord && (hasCloseDuration || durDiff < 0L))) {
                    return@filter false
                }
            }
            true
        }
        if (verified.isEmpty()) return null

        return verified.maxByOrNull { cand ->
            var score = 0
            val candArtistTokens = normalizeTitleTokens(cand.artist).toSet()
            val artistHits = candArtistTokens.count { it in ytContextTokens }
            score += artistHits * 30
            if (youtubeDurationSec > 0L && cand.durationSec > 0L) {
                val diff = kotlin.math.abs(youtubeDurationSec - cand.durationSec)
                score += (45 - diff.toInt().coerceAtMost(45))
            }
            val exactCore = extractYouTubeTitleSegments(youtubeTitle).any { seg ->
                seg == normalizeTitleTokens(cand.title)
            }
            if (exactCore) score += 50
            score
        }
    }

    fun cleanTitleForStudioQuery(rawTitle: String): String =
        stripBracketedContent(rawTitle)
            .substringBefore("|")
            .substringBefore("||")
            .replace(TITLE_NOISE_REGEX, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(70)

    fun decodeHtmlEntities(raw: String): String =
        raw.replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")

    private fun decodeBase64Pure(input: String): ByteArray? {
        val clean = input.filter { !it.isWhitespace() }
        if (clean.isEmpty() || clean.length % 4 != 0) return null
        val table = IntArray(128) { -1 }
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        chars.forEachIndexed { idx, c -> table[c.code] = idx }
        val padding = when {
            clean.endsWith("==") -> 2
            clean.endsWith("=") -> 1
            else -> 0
        }
        val out = ByteArray((clean.length / 4) * 3 - padding)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val c0 = clean[i].code.takeIf { it < 128 }?.let { table[it] } ?: return null
            val c1 = clean[i + 1].code.takeIf { it < 128 }?.let { table[it] } ?: return null
            val c2 = if (clean[i + 2] == '=') 0 else clean[i + 2].code.takeIf { it < 128 }?.let { table[it] } ?: return null
            val c3 = if (clean[i + 3] == '=') 0 else clean[i + 3].code.takeIf { it < 128 }?.let { table[it] } ?: return null
            if (c0 < 0 || c1 < 0 || c2 < 0 || c3 < 0) return null
            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIdx < out.size) out[outIdx++] = ((triple shr 16) and 0xFF).toByte()
            if (outIdx < out.size) out[outIdx++] = ((triple shr 8) and 0xFF).toByte()
            if (outIdx < out.size) out[outIdx++] = (triple and 0xFF).toByte()
            i += 4
        }
        return out
    }

    // --- YOUTUBE / YOUTUBE MUSIC ID, SEARCH & AUDIO-ONLY FORMAT PARSERS ---

    private val YT_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    private val YT_PLAYLIST_ID_REGEX = Regex("^[A-Za-z0-9_-]{10,80}$")

    data class ImportedYouTubePlaylist(
        val playlistId: String,
        val title: String,
        val tracks: List<MusicTrack>
    )

    /**
     * Extracts a valid YouTube / YouTube Music playlist ID from a playlist URL, watch URL with &list=,
     * share link, or a direct playlist ID (e.g., PL..., OLAK5uy_..., RDCLAK5uy_...).
     */
    fun extractYouTubePlaylistId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank() || trimmed.length > 1000) return null
        if (trimmed.contains("javascript:", ignoreCase = true) || trimmed.contains("\n")) return null

        // Check query param ?list= or &list=
        val listParam = Regex("[?&]list=([A-Za-z0-9_-]{10,80})").find(trimmed)?.groupValues?.getOrNull(1)
        if (listParam != null && YT_PLAYLIST_ID_REGEX.matches(listParam)) {
            return listParam
        }

        // Check raw playlist ID pasted directly
        val rawCandidate = trimmed.removePrefix("VL")
        val knownPrefixes = listOf("PL", "OLAK5uy_", "RDCLAK5uy_", "RD", "UU", "LL", "FL")
        if (YT_PLAYLIST_ID_REGEX.matches(rawCandidate) && knownPrefixes.any { rawCandidate.startsWith(it) }) {
            return rawCandidate
        }
        return null
    }

    /**
     * Extracts a valid 11-character YouTube video ID from yt://, youtube.com, music.youtube.com,
     * youtu.be, shorts, embed, or live URLs.
     */
    fun extractYouTubeVideoId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("yt://", ignoreCase = true)) {
            val candidate = trimmed.substring(5).substringBefore("?").substringBefore("&").substringBefore("/").trim()
            return candidate.takeIf { YT_ID_REGEX.matches(it) }
        }
        val lower = trimmed.lowercase()
        if (!lower.contains("youtube.com") && !lower.contains("youtu.be")) return null

        // Query param ?v= or &v=
        val vParam = Regex("[?&]v=([A-Za-z0-9_-]{11})").find(trimmed)?.groupValues?.getOrNull(1)
        if (vParam != null && YT_ID_REGEX.matches(vParam)) return vParam

        // Path forms: youtu.be/<id>, /shorts/<id>, /embed/<id>, /live/<id>
        val pathMatch = Regex("(?:youtu\\.be/|youtube\\.com/(?:shorts|embed|live)/)([A-Za-z0-9_-]{11})", RegexOption.IGNORE_CASE)
            .find(trimmed)?.groupValues?.getOrNull(1)
        return pathMatch?.takeIf { YT_ID_REGEX.matches(it) }
    }

    /**
     * Returns the permanent cross-device stream reference stored in Firestore (`yt://<videoId>` for
     * YouTube tracks so each phone resolves its own IP-matched fresh audio stream independently).
     */
    fun canonicalStreamRef(track: MusicTrack): String {
        val ytId = extractYouTubeVideoId(track.streamUrl)
            ?: track.id.removePrefix("yt_").takeIf { track.sourceType == MusicSourceType.YOUTUBE && YT_ID_REGEX.matches(it) }
        return if (ytId != null) "yt://$ytId" else track.streamUrl
    }

    fun parseDurationTextToSeconds(raw: String): Long {
        val clean = raw.trim()
        if (clean.isBlank()) return 0L
        val parts = clean.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60L + parts[1]).coerceAtLeast(0L)
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]).coerceAtLeast(0L)
            else -> 0L
        }
    }

    /**
     * Parses YouTube Music InnerTube `/youtubei/v1/search` (`WEB_REMIX`) JSON recursively.
     * Finds official songs, music videos, covers, remixes, and regional tracks.
     */
    fun parseYouTubeMusicSearchResponse(json: String): List<MusicTrack> {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() ?: return emptyList()
        val found = LinkedHashMap<String, MusicTrack>()

        fun walk(node: Any?) {
            when (node) {
                is Map<*, *> -> {
                    val renderer = node["musicResponsiveListItemRenderer"] as? Map<*, *>
                    if (renderer != null) {
                        extractTrackFromMusicRenderer(renderer)?.let { tr ->
                            found.putIfAbsent(tr.id, tr)
                        }
                    }
                    val card = node["musicCardShelfRenderer"] as? Map<*, *>
                    if (card != null) {
                        extractTrackFromMusicCardShelf(card)?.let { tr ->
                            found.putIfAbsent(tr.id, tr)
                        }
                    }
                    for (v in node.values) walk(v)
                }
                is List<*> -> {
                    for (item in node) walk(item)
                }
            }
        }
        walk(root)
        return found.values.toList()
    }

    private fun extractTrackFromMusicCardShelf(card: Map<*, *>): MusicTrack? {
        val videoId = findFirstVideoId(card) ?: return null
        val title = readTextRuns(card["title"]).trim()
        if (title.isBlank()) return null
        val subtitleRuns = readRunsList(card["subtitle"])
        val (artist, durationSec) = parseMusicSubtitleRuns(subtitleRuns)
        val thumb = extractBestThumbnail(card["thumbnail"]) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        return MusicTrack(
            id = "yt_$videoId",
            title = title.take(180),
            artist = artist.ifBlank { "YouTube Music" }.take(140),
            artworkUrl = thumb,
            streamUrl = "yt://$videoId",
            sourceType = MusicSourceType.YOUTUBE,
            durationSec = durationSec,
            bitrateKbps = 64,
            liveStream = false
        )
    }

    private fun extractTrackFromMusicRenderer(renderer: Map<*, *>): MusicTrack? {
        val playlistData = renderer["playlistItemData"] as? Map<*, *>
        val directId = (playlistData?.get("videoId") as? String)?.trim()?.takeIf { YT_ID_REGEX.matches(it) }
        val videoId = directId ?: findFirstVideoId(renderer) ?: return null

        val flexColumns = renderer["flexColumns"] as? List<*> ?: emptyList<Any?>()
        val col0Text = flexColumns.getOrNull(0)
            ?.let { (it as? Map<*, *>)?.get("musicResponsiveListItemFlexColumnRenderer") as? Map<*, *> }
            ?.let { readTextRuns(it["text"]) }
            .orEmpty().trim()
        if (col0Text.isBlank()) return null

        val col1Runs = flexColumns.getOrNull(1)
            ?.let { (it as? Map<*, *>)?.get("musicResponsiveListItemFlexColumnRenderer") as? Map<*, *> }
            ?.let { readRunsList(it["text"]) }
            ?: emptyList()
        val (artist, durationSec) = parseMusicSubtitleRuns(col1Runs)

        val thumb = extractBestThumbnail(renderer["thumbnail"]) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        return MusicTrack(
            id = "yt_$videoId",
            title = col0Text.take(180),
            artist = artist.ifBlank { "YouTube Music" }.take(140),
            artworkUrl = thumb,
            streamUrl = "yt://$videoId",
            sourceType = MusicSourceType.YOUTUBE,
            durationSec = durationSec,
            bitrateKbps = 64,
            liveStream = false
        )
    }

    private fun parseMusicSubtitleRuns(runs: List<String>): Pair<String, Long> {
        var durationSec = 0L
        val artistParts = mutableListOf<String>()
        for (raw in runs) {
            val token = raw.trim()
            if (token.isBlank() || token == "•" || token == "·" || token == "-" || token == "&") continue
            val lower = token.lowercase()
            if (lower in setOf("song", "video", "single", "album", "ep", "podcast", "episode")) continue
            if (lower.endsWith("plays") || lower.endsWith("views") || lower.endsWith("subscribers")) continue
            val parsedDur = parseDurationTextToSeconds(token)
            if (parsedDur > 0L && token.contains(":")) {
                durationSec = parsedDur
                continue
            }
            if (artistParts.size < 2) artistParts.add(token)
        }
        return artistParts.joinToString(", ") to durationSec
    }

    /**
     * Parses YouTube standard InnerTube `/youtubei/v1/search` (`WEB`) JSON recursively.
     * Captures all songs, remixes, slowed+reverb, live sessions, covers, and regional videos.
     */
    fun parseYouTubeWebSearchResponse(json: String): List<MusicTrack> {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() ?: return emptyList()
        val found = LinkedHashMap<String, MusicTrack>()

        fun walk(node: Any?) {
            when (node) {
                is Map<*, *> -> {
                    val vr = node["videoRenderer"] as? Map<*, *>
                    if (vr != null) {
                        val videoId = (vr["videoId"] as? String)?.trim()
                        if (videoId != null && YT_ID_REGEX.matches(videoId)) {
                            val title = readTextRuns(vr["title"]).trim()
                            if (title.isNotBlank()) {
                                val artist = readTextRuns(vr["ownerText"]).trim()
                                    .ifBlank { readTextRuns(vr["longBylineText"]).trim() }
                                    .ifBlank { readTextRuns(vr["shortBylineText"]).trim() }
                                    .ifBlank { "YouTube" }
                                val lengthText = readTextRuns(vr["lengthText"]).trim()
                                val durationSec = parseDurationTextToSeconds(lengthText)
                                val isLive = lengthText.isBlank() && hasLiveBadge(vr)
                                val thumb = extractBestThumbnail(vr["thumbnail"])
                                    ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                                found.putIfAbsent(
                                    "yt_$videoId",
                                    MusicTrack(
                                        id = "yt_$videoId",
                                        title = title.take(180),
                                        artist = artist.take(140),
                                        artworkUrl = thumb,
                                        streamUrl = "yt://$videoId",
                                        sourceType = MusicSourceType.YOUTUBE,
                                        durationSec = durationSec,
                                        bitrateKbps = 64,
                                        liveStream = isLive
                                    )
                                )
                            }
                        }
                    }
                    for (v in node.values) walk(v)
                }
                is List<*> -> {
                    for (item in node) walk(item)
                }
            }
        }
        walk(root)
        return found.values.toList()
    }

    fun parsePipedSearchResponse(json: String): List<MusicTrack> {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() as? Map<*, *>
            ?: return emptyList()
        val items = root["items"] as? List<*> ?: return emptyList()
        return items.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val urlPath = (obj["url"] as? String).orEmpty()
            val videoId = extractYouTubeVideoId("https://www.youtube.com$urlPath")
                ?: urlPath.substringAfter("v=").substringBefore("&").takeIf { YT_ID_REGEX.matches(it) }
                ?: return@mapNotNull null
            val title = (obj["title"] as? String).orEmpty().trim()
            if (title.isBlank()) return@mapNotNull null
            val artist = (obj["uploaderName"] as? String).orEmpty().trim().ifBlank { "YouTube" }
            val durationSec = (obj["duration"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
            val thumb = (obj["thumbnail"] as? String).orEmpty()
                .takeIf { it.startsWith("https://") }
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            MusicTrack(
                id = "yt_$videoId",
                title = title.take(180),
                artist = artist.take(140),
                artworkUrl = thumb,
                streamUrl = "yt://$videoId",
                sourceType = MusicSourceType.YOUTUBE,
                durationSec = durationSec,
                bitrateKbps = 64,
                liveStream = durationSec == 0L && ((obj["isShort"] as? Boolean) != true) && (obj["duration"] as? Number)?.toLong() == -1L
            )
        }.distinctBy { it.id }
    }

    fun parseInvidiousSearchResponse(json: String): List<MusicTrack> {
        val arr = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() as? List<*>
            ?: return emptyList()
        return arr.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val videoId = (obj["videoId"] as? String).orEmpty().trim()
            if (!YT_ID_REGEX.matches(videoId)) return@mapNotNull null
            val title = (obj["title"] as? String).orEmpty().trim()
            if (title.isBlank()) return@mapNotNull null
            val artist = (obj["author"] as? String).orEmpty().trim().ifBlank { "YouTube" }
            val durationSec = (obj["lengthSeconds"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
            val isLive = (obj["liveNow"] as? Boolean) ?: false
            MusicTrack(
                id = "yt_$videoId",
                title = title.take(180),
                artist = artist.take(140),
                artworkUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                streamUrl = "yt://$videoId",
                sourceType = MusicSourceType.YOUTUBE,
                durationSec = durationSec,
                bitrateKbps = 64,
                liveStream = isLive
            )
        }.distinctBy { it.id }
    }

    /**
     * Parses YouTube InnerTube `/youtubei/v1/browse` (`WEB`) or `ytInitialData` JSON for a playlist.
     * Supports both standard `playlistVideoRenderer` and `playlistPanelVideoRenderer` entries.
     */
    fun parseYouTubeWebPlaylistResponse(json: String, playlistId: String): ImportedYouTubePlaylist? {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() ?: return null
        var detectedTitle = ""
        val found = LinkedHashMap<String, MusicTrack>()

        fun considerTitle(candidate: String) {
            val clean = candidate.trim()
            if (detectedTitle.isBlank() && clean.isNotBlank() && !clean.equals("YouTube", ignoreCase = true)) {
                detectedTitle = clean.take(80)
            }
        }

        fun extractPlaylistItem(item: Map<*, *>) {
            val videoId = (item["videoId"] as? String)?.trim() ?: return
            if (!YT_ID_REGEX.matches(videoId)) return
            val isPlayable = (item["isPlayable"] as? Boolean) ?: true
            if (!isPlayable) return
            val title = readTextRuns(item["title"]).trim()
            if (title.isBlank() || title.equals("[Deleted video]", ignoreCase = true) || title.equals("[Private video]", ignoreCase = true)) {
                return
            }
            val artist = readTextRuns(item["shortBylineText"]).trim()
                .ifBlank { readTextRuns(item["longBylineText"]).trim() }
                .ifBlank { "YouTube" }
            val lenSec = (item["lengthSeconds"] as? String)?.toLongOrNull()
                ?: (item["lengthSeconds"] as? Number)?.toLong()
                ?: parseDurationTextToSeconds(readTextRuns(item["lengthText"]))
            val thumb = extractBestThumbnail(item["thumbnail"])
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            found.putIfAbsent(
                "yt_$videoId",
                MusicTrack(
                    id = "yt_$videoId",
                    title = title.take(180),
                    artist = artist.take(140),
                    artworkUrl = thumb,
                    streamUrl = "yt://$videoId",
                    sourceType = MusicSourceType.YOUTUBE,
                    durationSec = lenSec.coerceAtLeast(0L),
                    bitrateKbps = 64,
                    liveStream = false
                )
            )
        }

        fun walk(node: Any?) {
            when (node) {
                is Map<*, *> -> {
                    (node["playlistMetadataRenderer"] as? Map<*, *>)?.let {
                        considerTitle((it["title"] as? String).orEmpty())
                    }
                    (node["playlistHeaderRenderer"] as? Map<*, *>)?.let {
                        considerTitle(readTextRuns(it["title"]))
                    }
                    (node["pageHeaderViewModel"] as? Map<*, *>)?.let { ph ->
                        val titleObj = (ph["title"] as? Map<*, *>)?.get("dynamicTextViewModel") as? Map<*, *>
                        val content = ((titleObj?.get("text") as? Map<*, *>)?.get("content") as? String).orEmpty()
                        considerTitle(content)
                    }
                    (node["microformatDataRenderer"] as? Map<*, *>)?.let {
                        considerTitle((it["title"] as? String).orEmpty())
                    }
                    (node["playlistVideoRenderer"] as? Map<*, *>)?.let { extractPlaylistItem(it) }
                    (node["playlistPanelVideoRenderer"] as? Map<*, *>)?.let { extractPlaylistItem(it) }
                    for (v in node.values) walk(v)
                }
                is List<*> -> {
                    for (item in node) walk(item)
                }
            }
        }

        walk(root)
        if (found.isEmpty()) return null
        return ImportedYouTubePlaylist(
            playlistId = playlistId,
            title = detectedTitle.ifBlank { "YouTube Playlist" },
            tracks = found.values.take(MAX_PLAYLIST_TRACKS)
        )
    }

    /**
     * Parses YouTube Music InnerTube `/youtubei/v1/browse` (`WEB_REMIX`) JSON for YT Music playlists & albums.
     * Strictly prioritizes `musicPlaylistShelfRenderer` and skips `musicCarouselShelfRenderer`
     * so "Recommended / You might also like" songs are never mixed into the imported playlist.
     */
    fun parseYouTubeMusicPlaylistResponse(json: String, playlistId: String): ImportedYouTubePlaylist? {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() ?: return null
        var detectedTitle = ""
        val playlistShelfTracks = LinkedHashMap<String, MusicTrack>()
        val fallbackShelfTracks = LinkedHashMap<String, MusicTrack>()

        fun considerTitle(candidate: String) {
            val clean = candidate.trim()
            if (detectedTitle.isBlank() && clean.isNotBlank() && !clean.equals("YouTube Music", ignoreCase = true)) {
                detectedTitle = clean.take(80)
            }
        }

        fun collectRenderers(node: Any?, target: LinkedHashMap<String, MusicTrack>) {
            when (node) {
                is Map<*, *> -> {
                    (node["musicResponsiveListItemRenderer"] as? Map<*, *>)?.let { renderer ->
                        extractTrackFromMusicRenderer(renderer)?.let { tr ->
                            target.putIfAbsent(tr.id, tr)
                        }
                    }
                    for ((k, v) in node) {
                        if (k == "musicCarouselShelfRenderer") continue
                        collectRenderers(v, target)
                    }
                }
                is List<*> -> {
                    for (item in node) collectRenderers(item, target)
                }
            }
        }

        fun walk(node: Any?) {
            when (node) {
                is Map<*, *> -> {
                    (node["musicDetailHeaderRenderer"] as? Map<*, *>)?.let {
                        considerTitle(readTextRuns(it["title"]))
                    }
                    (node["musicResponsiveHeaderRenderer"] as? Map<*, *>)?.let {
                        considerTitle(readTextRuns(it["title"]))
                    }
                    (node["musicPlaylistShelfRenderer"] as? Map<*, *>)?.let { shelf ->
                        collectRenderers(shelf, playlistShelfTracks)
                    }
                    if (fallbackShelfTracks.isEmpty()) {
                        (node["musicShelfRenderer"] as? Map<*, *>)?.let { shelf ->
                            collectRenderers(shelf, fallbackShelfTracks)
                        }
                    }
                    for ((k, v) in node) {
                        if (k == "musicCarouselShelfRenderer") continue
                        walk(v)
                    }
                }
                is List<*> -> {
                    for (item in node) walk(item)
                }
            }
        }

        walk(root)
        val chosen = if (playlistShelfTracks.isNotEmpty()) playlistShelfTracks else fallbackShelfTracks
        if (chosen.isEmpty()) return null
        return ImportedYouTubePlaylist(
            playlistId = playlistId,
            title = detectedTitle.ifBlank { "YouTube Music Playlist" },
            tracks = chosen.values.take(MAX_PLAYLIST_TRACKS)
        )
    }

    /**
     * Parses Piped API `GET /playlists/{id}` JSON response.
     */
    fun parsePipedPlaylistResponse(json: String, playlistId: String): ImportedYouTubePlaylist? {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() as? Map<*, *> ?: return null
        val name = (root["name"] as? String).orEmpty().trim().ifBlank { "YouTube Playlist" }.take(80)
        val streams = root["relatedStreams"] as? List<*> ?: return null
        val tracks = streams.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val urlPath = (obj["url"] as? String).orEmpty()
            val videoId = extractYouTubeVideoId("https://www.youtube.com$urlPath")
                ?: urlPath.substringAfter("v=").substringBefore("&").takeIf { YT_ID_REGEX.matches(it) }
                ?: return@mapNotNull null
            val title = (obj["title"] as? String).orEmpty().trim()
            if (title.isBlank()) return@mapNotNull null
            val artist = (obj["uploaderName"] as? String).orEmpty().trim().ifBlank { "YouTube" }
            val durationSec = (obj["duration"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
            val thumb = (obj["thumbnail"] as? String).orEmpty()
                .takeIf { it.startsWith("https://") }
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            MusicTrack(
                id = "yt_$videoId",
                title = title.take(180),
                artist = artist.take(140),
                artworkUrl = thumb,
                streamUrl = "yt://$videoId",
                sourceType = MusicSourceType.YOUTUBE,
                durationSec = durationSec,
                bitrateKbps = 64,
                liveStream = false
            )
        }.distinctBy { it.id }.take(MAX_PLAYLIST_TRACKS)
        if (tracks.isEmpty()) return null
        return ImportedYouTubePlaylist(playlistId = playlistId, title = name, tracks = tracks)
    }

    /**
     * Parses Invidious API `GET /api/v1/playlists/{id}` JSON response.
     */
    fun parseInvidiousPlaylistResponse(json: String, playlistId: String): ImportedYouTubePlaylist? {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() as? Map<*, *> ?: return null
        val title = (root["title"] as? String).orEmpty().trim().ifBlank { "YouTube Playlist" }.take(80)
        val videos = root["videos"] as? List<*> ?: return null
        val tracks = videos.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val videoId = (obj["videoId"] as? String).orEmpty().trim()
            if (!YT_ID_REGEX.matches(videoId)) return@mapNotNull null
            val songTitle = (obj["title"] as? String).orEmpty().trim()
            if (songTitle.isBlank()) return@mapNotNull null
            val author = (obj["author"] as? String).orEmpty().trim().ifBlank { "YouTube" }
            val durSec = (obj["lengthSeconds"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
            MusicTrack(
                id = "yt_$videoId",
                title = songTitle.take(180),
                artist = author.take(140),
                artworkUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                streamUrl = "yt://$videoId",
                sourceType = MusicSourceType.YOUTUBE,
                durationSec = durSec,
                bitrateKbps = 64,
                liveStream = false
            )
        }.distinctBy { it.id }.take(MAX_PLAYLIST_TRACKS)
        if (tracks.isEmpty()) return null
        return ImportedYouTubePlaylist(playlistId = playlistId, title = title, tracks = tracks)
    }

    /**
     * Extracts the balanced `ytInitialData` JSON object from a YouTube playlist HTML page.
     */
    fun extractYtInitialDataJson(html: String): String? {
        val markers = listOf("var ytInitialData = ", "window[\"ytInitialData\"] = ", "ytInitialData = ")
        var startIdx = -1
        for (marker in markers) {
            val pos = html.indexOf(marker)
            if (pos >= 0) {
                val bracePos = html.indexOf('{', pos + marker.length)
                if (bracePos >= 0) {
                    startIdx = bracePos
                    break
                }
            }
        }
        if (startIdx < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in startIdx until html.length) {
            val ch = html[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return html.substring(startIdx, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    data class ResolvedYouTubeAudio(
        val streamUrl: String,
        val durationSec: Long,
        val bitrateKbps: Int,
        val mimeType: String,
        val userAgent: String,
        val liveStream: Boolean = false
    )

    /**
     * Selects the best audio-only stream from a YouTube InnerTube `/youtubei/v1/player` JSON response.
     * Strictly audio-only (zero video data downloaded!):
     * - Strongly prefers `audio/mp4` (M4A/AAC) for universal native Android MediaPlayer compatibility.
     * - Data Saver ON: picks compact 48-80 kbps audio (~0.36-0.55 MB/min).
     * - Data Saver OFF: picks crisp 128-160 kbps audio (~0.95 MB/min).
     */
    fun pickBestYouTubeAudioFormat(
        playerJson: String,
        dataSaverEnabled: Boolean,
        userAgent: String
    ): ResolvedYouTubeAudio? = pickYouTubeAudioCandidates(playerJson, dataSaverEnabled, userAgent).firstOrNull()

    /**
     * Extracts up to 3 ranked audio-only streams from an InnerTube `/youtubei/v1/player` response
     * so playback can immediately fall back if one format or CDN edge fails.
     */
    fun pickYouTubeAudioCandidates(
        playerJson: String,
        dataSaverEnabled: Boolean,
        userAgent: String
    ): List<ResolvedYouTubeAudio> {
        val root = runCatching { MiniJsonParser(playerJson).parseValue() }.getOrNull() as? Map<*, *>
            ?: return emptyList()
        val playability = root["playabilityStatus"] as? Map<*, *>
        val playStatus = (playability?.get("status") as? String).orEmpty()
        if (playStatus.isNotBlank() && !playStatus.equals("OK", ignoreCase = true)) {
            // Still check streamingData in case a preview/fallback stream exists, otherwise bail fast
            if (root["streamingData"] !is Map<*, *>) return emptyList()
        }
        val streamingData = root["streamingData"] as? Map<*, *> ?: return emptyList()
        val videoDetails = root["videoDetails"] as? Map<*, *>
        val detailDurationSec = (videoDetails?.get("lengthSeconds") as? String)?.toLongOrNull()
            ?: (videoDetails?.get("lengthSeconds") as? Number)?.toLong()
            ?: 0L
        val isLive = (videoDetails?.get("isLive") as? Boolean)
            ?: (videoDetails?.get("isLiveContent") as? Boolean == true && detailDurationSec == 0L)

        data class AudioCandidate(
            val url: String,
            val mimeType: String,
            val bitrateKbps: Int,
            val durationSec: Long,
            val isMp4: Boolean
        )

        val adaptive = streamingData["adaptiveFormats"] as? List<*> ?: emptyList<Any?>()
        val candidates = adaptive.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val url = (obj["url"] as? String).orEmpty().trim()
            if (!url.startsWith("https://")) return@mapNotNull null
            val mimeType = (obj["mimeType"] as? String).orEmpty().lowercase()
            if (!mimeType.startsWith("audio/")) return@mapNotNull null
            val rawBitrate = (obj["averageBitrate"] as? Number)?.toInt()
                ?: (obj["bitrate"] as? Number)?.toInt()
                ?: 64_000
            val kbps = (rawBitrate / 1000).coerceIn(24, 512)
            val approxMs = (obj["approxDurationMs"] as? String)?.toLongOrNull()
                ?: (obj["approxDurationMs"] as? Number)?.toLong()
                ?: 0L
            val durSec = if (approxMs > 0L) approxMs / 1000L else detailDurationSec
            AudioCandidate(
                url = url,
                mimeType = mimeType,
                bitrateKbps = kbps,
                durationSec = durSec,
                isMp4 = mimeType.contains("audio/mp4")
            )
        }

        val sorted = if (dataSaverEnabled) {
            candidates.sortedWith(
                compareBy<AudioCandidate> {
                    when {
                        it.isMp4 && it.bitrateKbps in 32..80 -> 0
                        it.isMp4 && it.bitrateKbps in 81..145 -> 1
                        !it.isMp4 && it.bitrateKbps in 32..80 -> 2
                        it.isMp4 -> 3
                        else -> 4
                    }
                }.thenBy { it.bitrateKbps }
            )
        } else {
            candidates.sortedWith(
                compareBy<AudioCandidate> {
                    when {
                        it.isMp4 && it.bitrateKbps in 96..192 -> 0
                        it.isMp4 -> 1
                        !it.isMp4 && it.bitrateKbps in 96..192 -> 2
                        else -> 3
                    }
                }.thenByDescending { it.bitrateKbps }
            )
        }

        val out = sorted.take(3).map { best ->
            ResolvedYouTubeAudio(
                streamUrl = best.url,
                durationSec = best.durationSec.coerceAtLeast(detailDurationSec),
                bitrateKbps = best.bitrateKbps,
                mimeType = best.mimeType,
                userAgent = userAgent,
                liveStream = isLive
            )
        }.toMutableList()

        // Last-resort exact-videoId fallback: if adaptiveFormats exposed no direct audio/ URL,
        // inspect streamingData.formats (muxed MP4) which MediaPlayer can play audio from directly.
        if (out.isEmpty()) {
            val muxed = streamingData["formats"] as? List<*> ?: emptyList<Any?>()
            muxed.mapNotNull { entry ->
                val obj = entry as? Map<*, *> ?: return@mapNotNull null
                val url = (obj["url"] as? String).orEmpty().trim()
                if (!url.startsWith("https://")) return@mapNotNull null
                val mimeType = (obj["mimeType"] as? String).orEmpty().lowercase()
                val rawBitrate = (obj["averageBitrate"] as? Number)?.toInt()
                    ?: (obj["bitrate"] as? Number)?.toInt()
                    ?: 128_000
                val kbps = (rawBitrate / 1000).coerceIn(32, 512)
                val approxMs = (obj["approxDurationMs"] as? String)?.toLongOrNull()
                    ?: (obj["approxDurationMs"] as? Number)?.toLong()
                    ?: 0L
                val durSec = if (approxMs > 0L) approxMs / 1000L else detailDurationSec
                ResolvedYouTubeAudio(
                    streamUrl = url,
                    durationSec = durSec.coerceAtLeast(detailDurationSec),
                    bitrateKbps = kbps,
                    mimeType = mimeType.ifBlank { "video/mp4" },
                    userAgent = userAgent,
                    liveStream = isLive
                )
            }.sortedBy { it.bitrateKbps }.take(2).forEach { out.add(it) }
        }

        // Append HLS fallback for live streams or iOS HLS-only responses
        val hlsUrl = (streamingData["hlsManifestUrl"] as? String).orEmpty().trim()
        if (hlsUrl.startsWith("https://")) {
            out.add(
                ResolvedYouTubeAudio(
                    streamUrl = hlsUrl,
                    durationSec = detailDurationSec,
                    bitrateKbps = if (dataSaverEnabled) 64 else 128,
                    mimeType = "application/x-mpegURL",
                    userAgent = userAgent,
                    liveStream = isLive || detailDurationSec == 0L
                )
            )
        }
        return out.distinctBy { it.streamUrl }
    }

    fun pickBestPipedAudioStream(
        streamsJson: String,
        dataSaverEnabled: Boolean
    ): ResolvedYouTubeAudio? = pickPipedAudioCandidates(streamsJson, dataSaverEnabled).firstOrNull()

    fun pickPipedAudioCandidates(
        streamsJson: String,
        dataSaverEnabled: Boolean
    ): List<ResolvedYouTubeAudio> {
        val root = runCatching { MiniJsonParser(streamsJson).parseValue() }.getOrNull() as? Map<*, *>
            ?: return emptyList()
        val durationSec = (root["duration"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        val isLive = (root["livestream"] as? Boolean) ?: false
        val audioStreams = root["audioStreams"] as? List<*> ?: emptyList<Any?>()

        data class Candidate(val url: String, val mime: String, val kbps: Int, val isMp4: Boolean)

        val candidates = audioStreams.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val url = (obj["url"] as? String).orEmpty().trim()
            if (!url.startsWith("https://")) return@mapNotNull null
            val mime = (obj["mimeType"] as? String).orEmpty().lowercase()
            val rawBitrate = (obj["bitrate"] as? Number)?.toInt() ?: 64_000
            val kbps = (if (rawBitrate > 1000) rawBitrate / 1000 else rawBitrate).coerceIn(24, 512)
            Candidate(url, mime.ifBlank { "audio/mp4" }, kbps, mime.contains("mp4") || mime.contains("m4a"))
        }

        val sorted = if (dataSaverEnabled) {
            candidates.sortedWith(
                compareBy<Candidate> {
                    when {
                        it.isMp4 && it.kbps in 32..80 -> 0
                        it.isMp4 && it.kbps in 81..145 -> 1
                        !it.isMp4 && it.kbps in 32..80 -> 2
                        it.isMp4 -> 3
                        else -> 4
                    }
                }.thenBy { it.kbps }
            )
        } else {
            candidates.sortedWith(
                compareBy<Candidate> { if (it.isMp4) 0 else 1 }
                    .thenByDescending { it.kbps }
            )
        }

        val out = sorted.take(3).map { best ->
            ResolvedYouTubeAudio(
                streamUrl = best.url,
                durationSec = durationSec,
                bitrateKbps = best.kbps,
                mimeType = best.mime,
                userAgent = "BhindlaMusic/1.0 (Android; AdFreeAudioOnly)",
                liveStream = isLive
            )
        }.toMutableList()

        val hls = (root["hls"] as? String).orEmpty().trim()
        if (hls.startsWith("https://")) {
            out.add(
                ResolvedYouTubeAudio(
                    streamUrl = hls,
                    durationSec = durationSec,
                    bitrateKbps = if (dataSaverEnabled) 64 else 128,
                    mimeType = "application/x-mpegURL",
                    userAgent = "BhindlaMusic/1.0 (Android; AdFreeAudioOnly)",
                    liveStream = true
                )
            )
        }
        return out.distinctBy { it.streamUrl }
    }

    fun pickBestInvidiousAudioStream(
        videoJson: String,
        dataSaverEnabled: Boolean
    ): ResolvedYouTubeAudio? = pickInvidiousAudioCandidates(videoJson, dataSaverEnabled).firstOrNull()

    fun pickInvidiousAudioCandidates(
        videoJson: String,
        dataSaverEnabled: Boolean
    ): List<ResolvedYouTubeAudio> {
        val root = runCatching { MiniJsonParser(videoJson).parseValue() }.getOrNull() as? Map<*, *>
            ?: return emptyList()
        val durationSec = (root["lengthSeconds"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        val isLive = (root["liveNow"] as? Boolean) ?: false
        val adaptive = root["adaptiveFormats"] as? List<*> ?: emptyList<Any?>()

        data class Candidate(val url: String, val mime: String, val kbps: Int, val isMp4: Boolean)

        val candidates = adaptive.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val url = (obj["url"] as? String).orEmpty().trim()
            if (!url.startsWith("https://")) return@mapNotNull null
            val mime = (obj["type"] as? String).orEmpty().lowercase()
            if (!mime.startsWith("audio/")) return@mapNotNull null
            val rawBitrate = when (val b = obj["bitrate"]) {
                is Number -> b.toInt()
                is String -> b.toIntOrNull() ?: 64_000
                else -> 64_000
            }
            val kbps = (if (rawBitrate > 1000) rawBitrate / 1000 else rawBitrate).coerceIn(24, 512)
            Candidate(url, mime, kbps, mime.contains("audio/mp4"))
        }

        val sorted = if (dataSaverEnabled) {
            candidates.sortedWith(
                compareBy<Candidate> {
                    when {
                        it.isMp4 && it.kbps in 32..80 -> 0
                        it.isMp4 && it.kbps in 81..145 -> 1
                        !it.isMp4 && it.kbps in 32..80 -> 2
                        it.isMp4 -> 3
                        else -> 4
                    }
                }.thenBy { it.kbps }
            )
        } else {
            candidates.sortedWith(
                compareBy<Candidate> { if (it.isMp4) 0 else 1 }
                    .thenByDescending { it.kbps }
            )
        }
        return sorted.take(3).map {
            ResolvedYouTubeAudio(
                streamUrl = it.url,
                durationSec = durationSec,
                bitrateKbps = it.kbps,
                mimeType = it.mime,
                userAgent = "BhindlaMusic/1.0 (Android; AdFreeAudioOnly)",
                liveStream = isLive
            )
        }.distinctBy { it.streamUrl }
    }

    private fun findFirstVideoId(node: Any?): String? {
        when (node) {
            is Map<*, *> -> {
                val direct = node["videoId"] as? String
                if (direct != null && YT_ID_REGEX.matches(direct.trim())) return direct.trim()
                for (v in node.values) {
                    val found = findFirstVideoId(v)
                    if (found != null) return found
                }
            }
            is List<*> -> {
                for (item in node) {
                    val found = findFirstVideoId(item)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun readTextRuns(node: Any?): String {
        val map = node as? Map<*, *> ?: return ""
        (map["simpleText"] as? String)?.let { if (it.isNotBlank()) return it }
        val runs = map["runs"] as? List<*> ?: return ""
        return runs.mapNotNull { (it as? Map<*, *>)?.get("text") as? String }.joinToString("")
    }

    private fun readRunsList(node: Any?): List<String> {
        val map = node as? Map<*, *> ?: return emptyList()
        val runs = map["runs"] as? List<*>
        if (runs != null) {
            return runs.mapNotNull { (it as? Map<*, *>)?.get("text") as? String }
        }
        return listOfNotNull(map["simpleText"] as? String)
    }

    private fun extractBestThumbnail(node: Any?): String? {
        val map = node as? Map<*, *> ?: return null
        val directList = map["thumbnails"] as? List<*>
        val nestedList = ((map["musicThumbnailRenderer"] as? Map<*, *>)?.get("thumbnail") as? Map<*, *>)?.get("thumbnails") as? List<*>
        val thumbs = directList ?: nestedList ?: return null
        return thumbs.reversed()
            .mapNotNull { (it as? Map<*, *>)?.get("url") as? String }
            .firstOrNull { it.startsWith("https://") }
    }

    private fun hasLiveBadge(vr: Map<*, *>): Boolean {
        val badges = vr["badges"] as? List<*> ?: return false
        return badges.any { b ->
            val renderer = (b as? Map<*, *>)?.get("metadataBadgeRenderer") as? Map<*, *>
            val label = (renderer?.get("label") as? String).orEmpty()
            val style = (renderer?.get("style") as? String).orEmpty()
            label.equals("LIVE", ignoreCase = true) || style.contains("LIVE", ignoreCase = true)
        }
    }

    // --- MULTI-SOURCE AD-FREE CATALOG PARSERS ---

    /**
     * Parses Audius REST API `/v1/tracks/search` or `/v1/tracks/trending` JSON response.
     */
    fun parseAudiusSearchResponse(json: String, apiHost: String = "https://api.audius.co"): List<MusicTrack> {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() as? Map<*, *>
            ?: return emptyList()
        val dataList = root["data"] as? List<*> ?: return emptyList()
        val cleanHost = apiHost.trimEnd('/')
        return dataList.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val id = (obj["id"] as? String).orEmpty().trim()
            val title = (obj["title"] as? String).orEmpty().trim()
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            val isStreamable = (obj["is_streamable"] as? Boolean) ?: true
            if (!isStreamable) return@mapNotNull null

            val userObj = obj["user"] as? Map<*, *>
            val artist = (userObj?.get("name") as? String).orEmpty().trim()
                .ifBlank { (userObj?.get("handle") as? String).orEmpty().trim() }
                .ifBlank { "Independent Artist" }

            val artObj = obj["artwork"] as? Map<*, *>
            val artworkUrl = (artObj?.get("150x150") as? String)
                ?: (artObj?.get("480x480") as? String)
                ?: ""

            val durationSec = (obj["duration"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
            val streamUrl = "$cleanHost/v1/tracks/$id/stream?app_name=$AUDIUS_APP_NAME"
            MusicTrack(
                id = "audius_$id",
                title = title,
                artist = artist,
                artworkUrl = artworkUrl,
                streamUrl = streamUrl,
                sourceType = MusicSourceType.AUDIUS,
                durationSec = durationSec,
                bitrateKbps = 96,
                liveStream = false
            )
        }
    }

    /**
     * Parses a single Audius track from `/v1/resolve?url=...`.
     */
    fun parseAudiusResolveResponse(json: String, apiHost: String = "https://api.audius.co"): MusicTrack? {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() as? Map<*, *>
            ?: return null
        val obj = root["data"] as? Map<*, *> ?: return null
        val id = (obj["id"] as? String).orEmpty().trim()
        val title = (obj["title"] as? String).orEmpty().trim()
        if (id.isBlank() || title.isBlank()) return null
        val userObj = obj["user"] as? Map<*, *>
        val artist = (userObj?.get("name") as? String).orEmpty().ifBlank { "Audius Artist" }
        val artObj = obj["artwork"] as? Map<*, *>
        val artworkUrl = (artObj?.get("150x150") as? String)
            ?: (artObj?.get("480x480") as? String)
            ?: ""
        val durationSec = (obj["duration"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        return MusicTrack(
            id = "audius_$id",
            title = title,
            artist = artist,
            artworkUrl = artworkUrl,
            streamUrl = "${apiHost.trimEnd('/')}/v1/tracks/$id/stream?app_name=$AUDIUS_APP_NAME",
            sourceType = MusicSourceType.AUDIUS,
            durationSec = durationSec,
            bitrateKbps = 96,
            liveStream = false
        )
    }

    /**
     * Parses Radio Browser `/json/stations/search` JSON response into live audio-only streams.
     * In Data Saver mode, prioritizes reliable low-bitrate HTTPS streams (<= 96 kbps).
     */
    fun parseRadioBrowserResponse(json: String, dataSaverEnabled: Boolean): List<MusicTrack> {
        val arr = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() as? List<*>
            ?: return emptyList()
        val parsed = arr.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val rawUrl = (obj["url_resolved"] as? String).orEmpty().trim()
                .ifBlank { (obj["url"] as? String).orEmpty().trim() }
            if (!rawUrl.startsWith("https://", ignoreCase = true)) return@mapNotNull null
            val lastCheckOk = (obj["lastcheckok"] as? Number)?.toInt() ?: 1
            if (lastCheckOk == 0) return@mapNotNull null

            val name = (obj["name"] as? String).orEmpty().trim().replace(Regex("\\s+"), " ")
            if (name.isBlank()) return@mapNotNull null

            val uuid = (obj["stationuuid"] as? String).orEmpty().trim()
                .ifBlank { "st_${rawUrl.hashCode()}" }
            val tags = (obj["tags"] as? String).orEmpty().split(",")
                .map { it.trim() }.filter { it.isNotBlank() }.take(3).joinToString(" • ")
            val country = (obj["country"] as? String).orEmpty().trim()
            val codec = (obj["codec"] as? String).orEmpty().trim().uppercase()
            val bitrate = (obj["bitrate"] as? Number)?.toInt()?.coerceIn(0, 512) ?: 64
            val favicon = (obj["favicon"] as? String).orEmpty().trim()
                .takeIf { it.startsWith("https://", ignoreCase = true) }.orEmpty()

            val artistLine = buildString {
                if (tags.isNotBlank()) append(tags)
                else if (country.isNotBlank()) append(country)
                else append("Live Radio")
                if (codec.isNotBlank()) append(" • ").append(codec)
            }

            MusicTrack(
                id = "radio_$uuid",
                title = name.take(140),
                artist = artistLine.take(120),
                artworkUrl = favicon,
                streamUrl = rawUrl,
                sourceType = MusicSourceType.RADIO,
                durationSec = 0L,
                bitrateKbps = if (bitrate > 0) bitrate else 64,
                liveStream = true
            )
        }.distinctBy { it.streamUrl }

        return if (dataSaverEnabled) {
            parsed.sortedWith(
                compareBy<MusicTrack> {
                    when {
                        it.bitrateKbps in 32..96 -> 0
                        it.bitrateKbps in 97..128 -> 1
                        else -> 2
                    }
                }.thenBy { it.bitrateKbps }
            )
        } else {
            parsed
        }
    }

    /**
     * Parses Internet Archive `/advancedsearch.php?output=json` response.
     * Uses `archive://<identifier>` stream placeholder resolved lazily on play.
     */
    fun parseArchiveSearchResponse(json: String): List<MusicTrack> {
        val root = runCatching { MiniJsonParser(json).parseValue() }.getOrNull() as? Map<*, *>
            ?: return emptyList()
        val response = root["response"] as? Map<*, *> ?: return emptyList()
        val docs = response["docs"] as? List<*> ?: return emptyList()
        return docs.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val identifier = (obj["identifier"] as? String).orEmpty().trim()
            val title = (obj["title"] as? String).orEmpty().trim()
            if (identifier.isBlank() || title.isBlank()) return@mapNotNull null
            val creatorRaw = obj["creator"]
            val artist = when (creatorRaw) {
                is String -> creatorRaw.trim()
                is List<*> -> creatorRaw.firstOrNull()?.toString().orEmpty().trim()
                else -> ""
            }.ifBlank { "Internet Archive" }

            MusicTrack(
                id = "archive_$identifier",
                title = title.take(160),
                artist = artist.take(120),
                artworkUrl = "https://archive.org/services/img/$identifier",
                streamUrl = "archive://$identifier",
                sourceType = MusicSourceType.ARCHIVE,
                durationSec = 0L,
                bitrateKbps = 64,
                liveStream = false
            )
        }
    }

    data class ResolvedArchiveAudio(
        val streamUrl: String,
        val durationSec: Long,
        val bitrateKbps: Int
    )

    /**
     * Picks the best compact playable MP3/OGG/M4A stream from Internet Archive `/metadata/{id}/files`.
     */
    fun pickBestArchiveAudioFile(
        filesJson: String,
        identifier: String,
        dataSaverEnabled: Boolean
    ): ResolvedArchiveAudio? {
        val root = runCatching { MiniJsonParser(filesJson).parseValue() }.getOrNull() as? Map<*, *>
            ?: return null
        val files = root["result"] as? List<*> ?: return null

        data class Candidate(
            val name: String,
            val format: String,
            val sizeBytes: Long,
            val lengthSec: Long
        )

        val candidates = files.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val name = (obj["name"] as? String).orEmpty().trim()
            if (name.isBlank()) return@mapNotNull null
            val lower = name.lowercase()
            if (!lower.endsWith(".mp3") && !lower.endsWith(".m4a") && !lower.endsWith(".ogg")) {
                return@mapNotNull null
            }
            if (lower.contains("_sample") || lower.startsWith("__")) return@mapNotNull null
            val format = (obj["format"] as? String).orEmpty()
            val sizeBytes = when (val s = obj["size"]) {
                is Number -> s.toLong()
                is String -> s.toLongOrNull() ?: 0L
                else -> 0L
            }
            val lengthSec = when (val l = obj["length"]) {
                is Number -> l.toLong()
                is String -> parseArchiveLengthSeconds(l)
                else -> 0L
            }
            Candidate(name, format, sizeBytes, lengthSec)
        }

        if (candidates.isEmpty()) return null
        val best = if (dataSaverEnabled) {
            candidates.sortedWith(
                compareBy<Candidate> {
                    when {
                        it.format.contains("64Kbps", ignoreCase = true) -> 0
                        it.name.endsWith(".ogg", ignoreCase = true) -> 1
                        it.format.contains("VBR MP3", ignoreCase = true) -> 2
                        it.name.endsWith(".mp3", ignoreCase = true) -> 3
                        else -> 4
                    }
                }.thenBy { if (it.sizeBytes > 0L) it.sizeBytes else Long.MAX_VALUE }
            ).first()
        } else {
            candidates.sortedWith(
                compareBy<Candidate> {
                    when {
                        it.format.contains("VBR MP3", ignoreCase = true) -> 0
                        it.name.endsWith(".mp3", ignoreCase = true) -> 1
                        it.name.endsWith(".m4a", ignoreCase = true) -> 2
                        else -> 3
                    }
                }
            ).first()
        }

        val encodedFile = percentEncodePath(best.name)
        val estimatedKbps = if (best.sizeBytes > 0L && best.lengthSec > 0L) {
            ((best.sizeBytes * 8L) / (best.lengthSec * 1000L)).toInt().coerceIn(32, 320)
        } else if (dataSaverEnabled) 64 else 128

        return ResolvedArchiveAudio(
            streamUrl = "https://archive.org/download/$identifier/$encodedFile",
            durationSec = best.lengthSec,
            bitrateKbps = estimatedKbps
        )
    }

    private fun parseArchiveLengthSeconds(raw: String): Long {
        val clean = raw.trim()
        clean.toDoubleOrNull()?.let { return it.toLong().coerceAtLeast(0L) }
        val parts = clean.split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60L + parts[1]
            3 -> parts[0] * 3600L + parts[1] * 60L + parts[2]
            else -> 0L
        }
    }

    private fun percentEncodePath(path: String): String =
        path.split("/").joinToString("/") { segment ->
            buildString(segment.length + 8) {
                for (ch in segment) {
                    if (ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '.' || ch == '~') {
                        append(ch)
                    } else {
                        for (b in ch.toString().toByteArray(Charsets.UTF_8)) {
                            append('%')
                            append("%02X".format(b.toInt() and 0xFF))
                        }
                    }
                }
            }
        }

    private fun escapeJson(raw: String): String {
        val sb = StringBuilder(raw.length + 8)
        for (ch in raw) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) sb.append(' ') else sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** Minimal RFC-8259 JSON parser (zero external/Android dependencies for pure JVM unit tests). */
    private class MiniJsonParser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWs()
            if (pos >= src.length) return null
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWs()
                if (pos >= src.length || src[pos] != '"') break
                val key = parseString()
                skipWs()
                if (pos >= src.length || src[pos] != ':') break
                pos++
                val value = parseValue()
                map[key] = value
                skipWs()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == '}') {
                    pos++
                    break
                } else {
                    break
                }
            }
            return map
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWs()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWs()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == ']') {
                    pos++
                    break
                } else {
                    break
                }
            }
            return list
        }

        private fun parseString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                if (c == '"') break
                if (c == '\\' && pos < src.length) {
                    when (val esc = src[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 <= src.length) {
                                val hex = src.substring(pos, pos + 4)
                                hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                pos += 4
                            }
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                false
            }
        }

        private fun parseNull(): Any? {
            if (src.startsWith("null", pos)) pos += 4
            return null
        }

        private fun parseNumber(): Number {
            val start = pos
            while (pos < src.length && src[pos] in "0123456789+-eE.") pos++
            val token = src.substring(start, pos)
            return if (token.contains('.') || token.contains('e', true)) {
                token.toDoubleOrNull() ?: 0.0
            } else {
                token.toLongOrNull() ?: 0L
            }
        }

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
