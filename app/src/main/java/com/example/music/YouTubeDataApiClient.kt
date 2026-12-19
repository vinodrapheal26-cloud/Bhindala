package com.example.music

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

const val YOUTUBE_READONLY_SCOPE = "https://www.googleapis.com/auth/youtube.readonly"
const val YOUTUBE_LIKED_PLAYLIST_ID = "LL"

sealed class YouTubeApiResult<out T> {
    data class Success<T>(val data: T) : YouTubeApiResult<T>()
    data class Unauthorized(val message: String) : YouTubeApiResult<Nothing>()
    data class Forbidden(val reason: String, val message: String) : YouTubeApiResult<Nothing>()
    data class NotFound(val message: String) : YouTubeApiResult<Nothing>()
    data class NetworkError(val message: String) : YouTubeApiResult<Nothing>()
    data class ApiError(val code: Int, val message: String) : YouTubeApiResult<Nothing>()
}

/**
 * Official YouTube Data API v3 REST client using incremental read-only OAuth bearer tokens.
 * - Never scrapes web pages or bypasses OAuth.
 * - Sends access token strictly in the `Authorization` header (never in URLs or logs).
 * - Uses pure-Kotlin JSON parsing so unit tests run cleanly on plain JVM.
 */
object YouTubeDataApiClient {
    private const val API_BASE = "https://www.googleapis.com/youtube/v3"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000
    private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024 // 2 MB cap
    private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

    suspend fun fetchUserPlaylists(accessToken: String): YouTubeApiResult<List<SyncedYouTubePlaylist>> {
        val url = "$API_BASE/playlists?part=snippet,contentDetails&mine=true&maxResults=50"
        return when (val resp = executeAuthorizedGet(url, accessToken)) {
            is YouTubeApiResult.Success -> YouTubeApiResult.Success(parsePlaylistsApiResponse(resp.data))
            is YouTubeApiResult.Unauthorized -> resp
            is YouTubeApiResult.Forbidden -> resp
            is YouTubeApiResult.NotFound -> resp
            is YouTubeApiResult.NetworkError -> resp
            is YouTubeApiResult.ApiError -> resp
        }
    }

    suspend fun fetchPlaylistItems(
        accessToken: String,
        playlistId: String
    ): YouTubeApiResult<List<YouTubeLibraryItem>> {
        val cleanId = playlistId.trim()
        if (!isValidYouTubePlaylistId(cleanId)) {
            return YouTubeApiResult.ApiError(400, "Invalid YouTube playlist ID.")
        }
        val encodedId = URLEncoder.encode(cleanId, "UTF-8").replace("+", "%20")
        val url = "$API_BASE/playlistItems?part=snippet,contentDetails&playlistId=$encodedId&maxResults=50"
        return when (val resp = executeAuthorizedGet(url, accessToken)) {
            is YouTubeApiResult.Success -> YouTubeApiResult.Success(parsePlaylistItemsApiResponse(resp.data))
            is YouTubeApiResult.Unauthorized -> resp
            is YouTubeApiResult.Forbidden -> resp
            is YouTubeApiResult.NotFound -> resp
            is YouTubeApiResult.NetworkError -> resp
            is YouTubeApiResult.ApiError -> resp
        }
    }

    suspend fun fetchLikedVideos(accessToken: String): YouTubeApiResult<List<YouTubeLibraryItem>> {
        val url = "$API_BASE/videos?part=snippet,contentDetails&myRating=like&maxResults=50"
        return when (val resp = executeAuthorizedGet(url, accessToken)) {
            is YouTubeApiResult.Success -> YouTubeApiResult.Success(parseLikedVideosApiResponse(resp.data))
            is YouTubeApiResult.Unauthorized -> resp
            is YouTubeApiResult.Forbidden -> resp
            is YouTubeApiResult.NotFound -> resp
            is YouTubeApiResult.NetworkError -> resp
            is YouTubeApiResult.ApiError -> resp
        }
    }

    private suspend fun executeAuthorizedGet(
        endpointUrl: String,
        accessToken: String
    ): YouTubeApiResult<String> = withContext(Dispatchers.IO) {
        val token = accessToken.trim()
        if (token.isBlank()) {
            return@withContext YouTubeApiResult.Unauthorized("YouTube authorization token is missing.")
        }
        var connection: HttpURLConnection? = null
        try {
            val url = URL(endpointUrl)
            if (url.protocol != "https" || !url.host.equals("www.googleapis.com", ignoreCase = true)) {
                return@withContext YouTubeApiResult.ApiError(400, "Blocked non-Google API endpoint.")
            }
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { readBoundedUtf8(it) }.orEmpty()

            when (code) {
                in 200..299 -> YouTubeApiResult.Success(body)
                401 -> YouTubeApiResult.Unauthorized(
                    parseApiErrorMessage(body).ifBlank { "YouTube access expired. Please reconnect." }
                )
                403 -> {
                    val reason = parseApiErrorReason(body)
                    val msg = parseApiErrorMessage(body)
                    YouTubeApiResult.Forbidden(
                        reason = reason,
                        message = friendlyForbiddenMessage(reason, msg)
                    )
                }
                404 -> YouTubeApiResult.NotFound(
                    parseApiErrorMessage(body).ifBlank { "Playlist not found or is private." }
                )
                else -> YouTubeApiResult.ApiError(
                    code = code,
                    message = parseApiErrorMessage(body).ifBlank { "YouTube API error (HTTP $code)." }
                )
            }
        } catch (e: java.io.IOException) {
            YouTubeApiResult.NetworkError("Network error while reaching YouTube API.")
        } catch (e: Exception) {
            YouTubeApiResult.ApiError(-1, e.message ?: "Unexpected YouTube API error.")
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    private fun readBoundedUtf8(input: java.io.InputStream): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_RESPONSE_BYTES) break
            out.write(buf, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    internal fun friendlyForbiddenMessage(reason: String, fallbackMessage: String): String = when {
        reason.equals("quotaExceeded", ignoreCase = true) ||
            reason.equals("dailyLimitExceeded", ignoreCase = true) ->
            "YouTube Data API daily quota reached. Showing cached library."
        reason.equals("accessNotConfigured", ignoreCase = true) ->
            "YouTube Data API v3 is not enabled yet in Google Cloud Console for this project."
        reason.equals("insufficientPermissions", ignoreCase = true) ||
            reason.equals("forbidden", ignoreCase = true) ->
            "YouTube read permission was not granted. Please grant access to sync your library."
        else -> fallbackMessage.ifBlank { "Access denied by YouTube Data API." }
    }

    internal fun parsePlaylistsApiResponse(json: String?): List<SyncedYouTubePlaylist> {
        val objects = extractTopLevelArrayObjects(json, "items")
        val seen = LinkedHashSet<String>()
        val results = ArrayList<SyncedYouTubePlaylist>()
        for (obj in objects) {
            val id = extractJsonString(obj, "id").trim()
            if (!isValidYouTubePlaylistId(id) || !seen.add(id)) continue
            val snippet = extractNestedObject(obj, "snippet")
            val contentDetails = extractNestedObject(obj, "contentDetails")
            val title = extractJsonString(snippet, "title").trim().take(120)
            if (title.isBlank()) continue
            val description = extractJsonString(snippet, "description").trim().take(160)
            val count = extractJsonInt(contentDetails, "itemCount").coerceAtLeast(0)
            val thumb = extractBestThumbnailUrl(snippet)
            val subtitle = when {
                count > 0 -> "$count videos"
                description.isNotBlank() -> description.lineSequence().firstOrNull().orEmpty().take(80)
                else -> "YouTube Playlist"
            }
            results.add(
                SyncedYouTubePlaylist(
                    id = id,
                    title = title,
                    thumbnailUrl = thumb,
                    subtitle = subtitle,
                    itemCount = count,
                    isLikedPlaylist = false
                )
            )
            if (results.size >= 50) break
        }
        return results
    }

    internal fun parsePlaylistItemsApiResponse(json: String?): List<YouTubeLibraryItem> {
        val objects = extractTopLevelArrayObjects(json, "items")
        val seen = LinkedHashSet<String>()
        val results = ArrayList<YouTubeLibraryItem>()
        for ((idx, obj) in objects.withIndex()) {
            val snippet = extractNestedObject(obj, "snippet")
            val contentDetails = extractNestedObject(obj, "contentDetails")
            val resourceId = extractNestedObject(snippet, "resourceId")
            val videoId = extractJsonString(contentDetails, "videoId")
                .ifBlank { extractJsonString(resourceId, "videoId") }
                .trim()
            if (!VIDEO_ID_REGEX.matches(videoId) || !seen.add(videoId)) continue
            val title = extractJsonString(snippet, "title").trim().take(140)
            if (title.isBlank() || title.equals("Deleted video", ignoreCase = true) || title.equals("Private video", ignoreCase = true)) {
                continue
            }
            val channel = extractJsonString(snippet, "videoOwnerChannelTitle")
                .ifBlank { extractJsonString(snippet, "channelTitle") }
                .trim()
                .take(80)
            val pos = extractJsonInt(snippet, "position", default = idx).coerceAtLeast(0)
            val thumb = extractBestThumbnailUrl(snippet)
                .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
            results.add(
                YouTubeLibraryItem(
                    videoId = videoId,
                    title = title,
                    channelTitle = channel.ifBlank { "YouTube" },
                    thumbnailUrl = thumb,
                    position = pos
                )
            )
        }
        return results.sortedBy { it.position }
    }

    internal fun parseLikedVideosApiResponse(json: String?): List<YouTubeLibraryItem> {
        val objects = extractTopLevelArrayObjects(json, "items")
        val seen = LinkedHashSet<String>()
        val results = ArrayList<YouTubeLibraryItem>()
        for ((idx, obj) in objects.withIndex()) {
            val videoId = extractJsonString(obj, "id").trim()
            if (!VIDEO_ID_REGEX.matches(videoId) || !seen.add(videoId)) continue
            val snippet = extractNestedObject(obj, "snippet")
            val title = extractJsonString(snippet, "title").trim().take(140)
            if (title.isBlank()) continue
            val channel = extractJsonString(snippet, "channelTitle").trim().take(80)
            val thumb = extractBestThumbnailUrl(snippet)
                .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
            results.add(
                YouTubeLibraryItem(
                    videoId = videoId,
                    title = title,
                    channelTitle = channel.ifBlank { "YouTube" },
                    thumbnailUrl = thumb,
                    position = idx
                )
            )
        }
        return results
    }

    internal fun parseApiErrorReason(json: String?): String {
        val errors = extractTopLevelArrayObjects(extractNestedObject(json.orEmpty(), "error"), "errors")
        if (errors.isEmpty()) return ""
        return extractJsonString(errors.first(), "reason").trim()
    }

    internal fun parseApiErrorMessage(json: String?): String {
        val errObj = extractNestedObject(json.orEmpty(), "error")
        return extractJsonString(errObj, "message").trim().take(180)
    }

    private fun extractBestThumbnailUrl(snippetObj: String): String {
        val thumbs = extractNestedObject(snippetObj, "thumbnails")
        if (thumbs.isBlank()) return ""
        val preferred = listOf("high", "medium", "default", "standard", "maxres")
        for (key in preferred) {
            val nested = extractNestedObject(thumbs, key)
            val url = sanitizeHttpsThumb(extractJsonString(nested, "url"))
            if (url.isNotBlank()) return url
        }
        return ""
    }

    private fun sanitizeHttpsThumb(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (!clean.startsWith("https://")) return ""
        val host = runCatching { URI(clean).host?.lowercase().orEmpty() }.getOrDefault("")
        return if (isAllowedYouTubeMusicHost(host)) clean else ""
    }

    private fun findKeyColonIndex(obj: String, key: String): Int {
        val marker = "\"$key\""
        var idx = 0
        var depth = 0
        var inStr = false
        var escaped = false
        while (idx < obj.length) {
            val ch = obj[idx]
            if (inStr) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inStr = false
                }
                idx++
                continue
            }
            when (ch) {
                '{' -> depth++
                '}' -> depth--
                '[' -> depth++
                ']' -> depth--
                '"' -> {
                    if (depth == 1 && obj.startsWith(marker, idx)) {
                        var j = idx + marker.length
                        while (j < obj.length && obj[j].isWhitespace()) j++
                        if (j < obj.length && obj[j] == ':') return j
                    }
                    inStr = true
                }
            }
            idx++
        }
        return -1
    }

    private fun extractNestedObject(obj: String, key: String): String {
        val colon = findKeyColonIndex(obj, key)
        if (colon < 0) return ""
        var i = colon + 1
        while (i < obj.length && obj[i].isWhitespace()) i++
        if (i >= obj.length || obj[i] != '{') return ""
        val end = findMatchingDelimiter(obj, i, '{', '}')
        return if (end > i) obj.substring(i, end + 1) else ""
    }

    private fun extractTopLevelArrayObjects(json: String?, arrayKey: String): List<String> {
        val raw = json?.trim().orEmpty()
        if (raw.isBlank() || !raw.startsWith("{")) return emptyList()
        val colon = findKeyColonIndex(raw, arrayKey)
        if (colon < 0) return emptyList()
        var i = colon + 1
        while (i < raw.length && raw[i].isWhitespace()) i++
        if (i >= raw.length || raw[i] != '[') return emptyList()
        val arrEnd = findMatchingDelimiter(raw, i, '[', ']')
        if (arrEnd <= i) return emptyList()

        val objects = ArrayList<String>()
        var cursor = i + 1
        var inStr = false
        var escaped = false
        while (cursor < arrEnd) {
            val ch = raw[cursor]
            if (inStr) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inStr = false
                }
                cursor++
                continue
            }
            when (ch) {
                '"' -> inStr = true
                '{' -> {
                    val objEnd = findMatchingDelimiter(raw, cursor, '{', '}')
                    if (objEnd <= cursor) break
                    objects.add(raw.substring(cursor, objEnd + 1))
                    cursor = objEnd
                }
            }
            cursor++
        }
        return objects
    }

    private fun findMatchingDelimiter(text: String, start: Int, open: Char, close: Char): Int {
        var depth = 0
        var inStr = false
        var escaped = false
        for (i in start until text.length) {
            val ch = text[i]
            if (inStr) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inStr = false
                }
                continue
            }
            when (ch) {
                '"' -> inStr = true
                open -> depth++
                close -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return -1
    }

    private fun extractJsonString(obj: String, key: String): String {
        val colon = findKeyColonIndex(obj, key)
        if (colon < 0) return ""
        var i = colon + 1
        while (i < obj.length && obj[i].isWhitespace()) i++
        if (i >= obj.length || obj[i] != '"') return ""
        i++
        val out = StringBuilder()
        while (i < obj.length) {
            val ch = obj[i]
            if (ch == '\\' && i + 1 < obj.length) {
                when (val next = obj[i + 1]) {
                    '"', '\\', '/' -> out.append(next)
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    't' -> out.append('\t')
                    'u' -> if (i + 5 < obj.length) {
                        obj.substring(i + 2, i + 6).toIntOrNull(16)?.let { out.append(it.toChar()) }
                        i += 4
                    }
                    else -> out.append(next)
                }
                i += 2
            } else if (ch == '"') {
                break
            } else {
                out.append(ch)
                i++
            }
        }
        return out.toString()
    }

    private fun extractJsonInt(obj: String, key: String, default: Int = 0): Int {
        val colon = findKeyColonIndex(obj, key)
        if (colon < 0) return default
        var i = colon + 1
        while (i < obj.length && obj[i].isWhitespace()) i++
        val start = i
        while (i < obj.length && (obj[i].isDigit() || (i == start && obj[i] == '-'))) i++
        if (i == start) return default
        return obj.substring(start, i).toIntOrNull() ?: default
    }
}
