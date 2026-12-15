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

    fun encodeQueue(tracks: List<MusicTrack>): String {
        val limited = tracks.take(MAX_QUEUE_SIZE)
        val sb = StringBuilder(limited.size * 180 + 4)
        sb.append('[')
        limited.forEachIndexed { idx, t ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            sb.append("\"id\":\"").append(escapeJson(t.id.take(160))).append("\",")
            sb.append("\"title\":\"").append(escapeJson(t.title.take(180))).append("\",")
            sb.append("\"artist\":\"").append(escapeJson(t.artist.take(140))).append("\",")
            sb.append("\"artworkUrl\":\"").append(escapeJson(t.artworkUrl.take(500))).append("\",")
            sb.append("\"streamUrl\":\"").append(escapeJson(t.streamUrl.take(900))).append("\",")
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
