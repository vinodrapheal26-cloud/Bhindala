package com.example.music

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Spotify-grade multi-catalog audio-only music search & stream resolver (0 ads, low mobile data).
 *
 * Combines:
 *  1. Official Studio Music Catalog (JioSaavn API — Bollywood, Hindi, Punjabi, Bhajan, Regional & English
 *     with 500x500 album art and ultra-reliable 48kbps/160kbps direct AAC/M4A CDN streams).
 *  2. Full YouTube Music & YouTube Search (InnerTube + Piped/Invidious fallback — every official song,
 *     remix, slowed+reverb, mashup, cover, indie, and international track on YouTube).
 *  3. Live Instant Search Autocomplete Suggestions (Spotify-style search-as-you-type).
 *
 * No URL pasting required — users just type any song or artist name and tap to play synced on both phones!
 */
class MusicCatalogClient {

    companion object {
        private const val TAG = "MusicCatalogClient"
        private const val DEFAULT_USER_AGENT = "BhindlaMusic/1.0 (Android; AdFreeAudioOnly)"
        private const val WEB_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
        private const val ANDROID_VR_USER_AGENT =
            "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        private const val IOS_USER_AGENT =
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
        private const val ANDROID_MUSIC_USER_AGENT =
            "com.google.android.apps.youtube.music/7.29.52 (Linux; U; Android 14; en_US; Pixel 8)"

        private const val CONNECT_TIMEOUT_MS = 7_000
        private const val READ_TIMEOUT_MS = 8_000

        private const val YTM_SONGS_FILTER_PARAMS = "EgWKAQIIAWoMEAMQBBAJEAoQBRAV"

        private val PIPED_HOSTS = listOf(
            "https://pipedapi.kavin.rocks",
            "https://pipedapi.adminforge.de",
            "https://api.piped.private.coffee"
        )

        private val INVIDIOUS_HOSTS = listOf(
            "https://inv.nadeko.net",
            "https://invidious.nerdvpn.de",
            "https://yewtu.be"
        )

        private val AUDIUS_HOSTS = listOf(
            "https://api.audius.co",
            "https://discoveryprovider.audius.co"
        )
    }

    /**
     * Fetches instant Spotify-style autocomplete suggestions as the user types.
     */
    suspend fun fetchSearchSuggestions(rawQuery: String): List<String> = withContext(Dispatchers.IO) {
        val q = rawQuery.trim()
        if (q.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(q, "UTF-8")
        val url = "https://suggestqueries-clients6.google.com/complete/search?client=firefox&ds=yt&hl=en&gl=IN&q=$encoded"
        val json = httpGet(url, WEB_USER_AGENT) ?: return@withContext emptyList()
        MusicSyncEngine.parseSuggestQueriesResponse(json)
    }

    /**
     * Loads curated Spotify-style playlist tracks for any Home mood/genre card.
     */
    suspend fun loadCategory(
        category: MusicCategory,
        dataSaverEnabled: Boolean
    ): List<MusicTrack> = withContext(Dispatchers.IO) {
        searchAllSources(category.searchSeed, dataSaverEnabled)
    }

    /**
     * Searches Studio Catalog (JioSaavn) + YouTube Music + YouTube Web in parallel so literally
     * every song (Bollywood, Hindi, Punjabi, English, Lo-Fi, Slowed+Reverb, Remixes, Bhajans) shows up!
     */
    suspend fun searchAllSources(
        rawQuery: String,
        dataSaverEnabled: Boolean
    ): List<MusicTrack> = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.isBlank()) return@withContext emptyList()

        // Gracefully still support if someone happens to paste a YouTube link in Search
        val pastedVideoId = MusicSyncEngine.extractYouTubeVideoId(query)
        if (pastedVideoId != null) {
            return@withContext listOf(buildYouTubeTrackFromVideoId(pastedVideoId))
        }

        coroutineScope {
            val saavnDef = async { fetchJioSaavnSearch(query, limit = 16, dataSaverEnabled = dataSaverEnabled) }
            val ytMusicSongsDef = async { fetchYouTubeMusicSearch(query, songsOnly = true) }
            val ytMusicAllDef = async { fetchYouTubeMusicSearch(query, songsOnly = false) }
            val ytWebDef = async { fetchYouTubeWebSearch(query) }

            val saavnTracks = saavnDef.await()
            val ytTracks = (ytMusicSongsDef.await() + ytMusicAllDef.await() + ytWebDef.await())
                .distinctBy { it.id }

            val mergedPrimary = interleaveAndDedupe(saavnTracks, ytTracks, max = 35)
            if (mergedPrimary.size >= 8) {
                return@coroutineScope mergedPrimary
            }

            // Fallback to Piped / Invidious (YouTube mirrors) + Audius if primary returned sparse results
            val pipedDef = async { fetchPipedSearch(query) }
            val invidiousDef = async { fetchInvidiousSearch(query) }
            val audiusDef = async { fetchAudiusSearch(query, limit = 8) }

            interleaveAndDedupe(
                saavnTracks,
                (ytTracks + pipedDef.await() + invidiousDef.await() + audiusDef.await()).distinctBy { it.id },
                max = 35
            )
        }
    }

    /**
     * Interleaves studio tracks and YouTube Music tracks so the user gets both rock-solid official
     * studio songs AND YouTube exclusives/remixes/slowed versions without exact-title duplicates.
     */
    private fun interleaveAndDedupe(
        studioTracks: List<MusicTrack>,
        youtubeTracks: List<MusicTrack>,
        max: Int
    ): List<MusicTrack> {
        val result = ArrayList<MusicTrack>(max)
        val seenIds = HashSet<String>()
        val seenTitleKeys = HashSet<String>()

        fun titleKey(t: MusicTrack): String =
            t.title.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "").take(26)

        fun tryAdd(track: MusicTrack, dedupeTitle: Boolean) {
            if (result.size >= max) return
            if (!seenIds.add(track.id)) return
            val tk = titleKey(track)
            if (dedupeTitle && tk.length >= 6 && tk in seenTitleKeys) return
            if (tk.length >= 6) seenTitleKeys.add(tk)
            result.add(track)
        }

        // Top 3 official studio matches first for instant ultra-reliable playback, then interleave YouTube Music!
        studioTracks.take(3).forEach { tryAdd(it, dedupeTitle = false) }
        var sIdx = 3
        var yIdx = 0
        while (result.size < max && (sIdx < studioTracks.size || yIdx < youtubeTracks.size)) {
            if (yIdx < youtubeTracks.size) {
                tryAdd(youtubeTracks[yIdx++], dedupeTitle = true)
            }
            if (yIdx < youtubeTracks.size) {
                tryAdd(youtubeTracks[yIdx++], dedupeTitle = true)
            }
            if (sIdx < studioTracks.size) {
                tryAdd(studioTracks[sIdx++], dedupeTitle = true)
            }
        }
        return result
    }

    suspend fun buildYouTubeTrackFromVideoId(
        videoId: String,
        customTitle: String = "",
        addedByName: String = "",
        addedByUid: String = ""
    ): MusicTrack = withContext(Dispatchers.IO) {
        var resolvedTitle = customTitle.trim()
        var resolvedArtist = "YouTube Music"
        if (resolvedTitle.isBlank()) {
            val oembedUrl = "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$videoId&format=json"
            val json = httpGet(oembedUrl, WEB_USER_AGENT)
            if (!json.isNullOrBlank()) {
                val parsedTitle = Regex("\"title\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json)?.groupValues?.getOrNull(1)
                val parsedAuthor = Regex("\"author_name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json)?.groupValues?.getOrNull(1)
                if (!parsedTitle.isNullOrBlank()) resolvedTitle = unescapeSimpleJsonString(parsedTitle)
                if (!parsedAuthor.isNullOrBlank()) resolvedArtist = unescapeSimpleJsonString(parsedAuthor)
            }
        }
        MusicTrack(
            id = "yt_$videoId",
            title = resolvedTitle.ifBlank { "YouTube Track ($videoId)" }.take(180),
            artist = resolvedArtist.take(140),
            artworkUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            streamUrl = "yt://$videoId",
            sourceType = MusicSourceType.YOUTUBE,
            durationSec = 0L,
            bitrateKbps = 64,
            liveStream = false,
            addedByName = addedByName,
            addedByUid = addedByUid
        )
    }

    /**
     * Resolves any track (JioSaavn AAC, `yt://<videoId>`, Audius, Archive, or Direct URL)
     * into a ready-to-play HTTPS audio-only stream URL matched to THIS device's Data Saver mode.
     *
     * Bonus resilience: if a YouTube video stream is temporarily rate-limited on a carrier network,
     * automatically falls back to matching studio audio for the same song title so playback NEVER breaks!
     */
    suspend fun resolvePlayableTrack(
        track: MusicTrack,
        dataSaverEnabled: Boolean
    ): Result<MusicTrack> = withContext(Dispatchers.IO) {
        runCatching {
            // 1. JioSaavn direct AAC stream — adapt bitrate cleanly per device (_48.mp4 vs _160.mp4)
            if (track.streamUrl.contains("saavncdn.com", ignoreCase = true)) {
                val adapted = MusicSyncEngine.adaptSaavnBitrateUrl(track.streamUrl, dataSaverEnabled)
                return@runCatching track.copy(
                    streamUrl = adapted,
                    bitrateKbps = if (dataSaverEnabled) 48 else 160,
                    resolvedUserAgent = WEB_USER_AGENT
                )
            }

            // 2. YouTube / YouTube Music track (`yt://<videoId>`)
            val ytVideoId = MusicSyncEngine.extractYouTubeVideoId(track.streamUrl)
                ?: if (track.sourceType == MusicSourceType.YOUTUBE) {
                    track.id.removePrefix("yt_").takeIf { it.length == 11 }
                } else null

            if (ytVideoId != null) {
                val resolvedAudio = resolveYouTubeAudioStream(ytVideoId, dataSaverEnabled)
                if (resolvedAudio != null) {
                    return@runCatching track.copy(
                        id = "yt_$ytVideoId",
                        streamUrl = resolvedAudio.streamUrl,
                        sourceType = MusicSourceType.YOUTUBE,
                        durationSec = if (resolvedAudio.durationSec > 0L) resolvedAudio.durationSec else track.durationSec,
                        bitrateKbps = resolvedAudio.bitrateKbps,
                        liveStream = resolvedAudio.liveStream,
                        resolvedUserAgent = resolvedAudio.userAgent
                    )
                }
                // Automatic studio fallback if YouTube blocked stream extraction for this video on user's carrier!
                val fallbackStudio = fetchJioSaavnSearch(track.title, limit = 3, dataSaverEnabled = dataSaverEnabled)
                    .firstOrNull()
                if (fallbackStudio != null) {
                    return@runCatching track.copy(
                        streamUrl = fallbackStudio.streamUrl,
                        durationSec = if (fallbackStudio.durationSec > 0L) fallbackStudio.durationSec else track.durationSec,
                        bitrateKbps = fallbackStudio.bitrateKbps,
                        liveStream = false,
                        resolvedUserAgent = WEB_USER_AGENT
                    )
                }
                throw IllegalStateException("Could not load audio stream right now. Try another song.")
            }

            // 3. Archive / Audius / Direct stream
            val workingTrack = when {
                track.sourceType == MusicSourceType.ARCHIVE && track.streamUrl.startsWith("archive://") -> {
                    val identifier = track.streamUrl.removePrefix("archive://").trim()
                    val filesJson = httpGet("https://archive.org/metadata/$identifier/files")
                        ?: throw IllegalStateException("Could not load audio metadata")
                    val resolved = MusicSyncEngine.pickBestArchiveAudioFile(filesJson, identifier, dataSaverEnabled)
                        ?: throw IllegalStateException("No playable audio found")
                    track.copy(
                        streamUrl = resolved.streamUrl,
                        durationSec = if (resolved.durationSec > 0L) resolved.durationSec else track.durationSec,
                        bitrateKbps = resolved.bitrateKbps
                    )
                }
                track.streamUrl.contains("audius.co/", ignoreCase = true) &&
                    !track.streamUrl.contains("/stream") -> {
                    resolveAudiusWebUrl(track.streamUrl)?.copy(
                        addedByName = track.addedByName,
                        addedByUid = track.addedByUid
                    ) ?: throw IllegalStateException("Could not resolve audio link")
                }
                else -> track
            }

            val finalUrl = resolveRedirectsIfPossible(workingTrack.streamUrl)
            workingTrack.copy(streamUrl = finalUrl)
        }
    }

    // --- JIOSAAVN STUDIO SEARCH ---

    private fun fetchJioSaavnSearch(
        query: String,
        limit: Int,
        dataSaverEnabled: Boolean
    ): List<MusicTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://www.jiosaavn.com/api.php?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&n=$limit&p=1&q=$encoded"
        val json = httpGet(url, WEB_USER_AGENT) ?: return emptyList()
        return MusicSyncEngine.parseJioSaavnSearchResponse(json, dataSaverEnabled)
    }

    // --- YOUTUBE / YOUTUBE MUSIC SEARCH & AUDIO-ONLY EXTRACTION ---

    private fun fetchYouTubeMusicSearch(query: String, songsOnly: Boolean): List<MusicTrack> {
        val escapedQ = escapeJsonValue(query)
        val paramsField = if (songsOnly) ""","params":"$YTM_SONGS_FILTER_PARAMS"""" else ""
        val body = """
            {
              "context": {
                "client": {
                  "clientName": "WEB_REMIX",
                  "clientVersion": "1.20250310.01.00",
                  "hl": "en",
                  "gl": "IN"
                }
              },
              "query": "$escapedQ"$paramsField
            }
        """.trimIndent()
        val json = httpPostJson(
            urlStr = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false",
            jsonBody = body,
            headers = mapOf(
                "User-Agent" to WEB_USER_AGENT,
                "Origin" to "https://music.youtube.com",
                "Referer" to "https://music.youtube.com/",
                "X-YouTube-Client-Name" to "67",
                "X-YouTube-Client-Version" to "1.20250310.01.00"
            )
        ) ?: return emptyList()
        return MusicSyncEngine.parseYouTubeMusicSearchResponse(json)
    }

    private fun fetchYouTubeWebSearch(query: String): List<MusicTrack> {
        val escapedQ = escapeJsonValue(query)
        val body = """
            {
              "context": {
                "client": {
                  "clientName": "WEB",
                  "clientVersion": "2.20250310.01.00",
                  "hl": "en",
                  "gl": "IN"
                }
              },
              "query": "$escapedQ"
            }
        """.trimIndent()
        val json = httpPostJson(
            urlStr = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false",
            jsonBody = body,
            headers = mapOf(
                "User-Agent" to WEB_USER_AGENT,
                "Origin" to "https://www.youtube.com",
                "Referer" to "https://www.youtube.com/",
                "X-YouTube-Client-Name" to "1",
                "X-YouTube-Client-Version" to "2.20250310.01.00"
            )
        ) ?: return emptyList()
        return MusicSyncEngine.parseYouTubeWebSearchResponse(json)
    }

    private fun fetchPipedSearch(query: String): List<MusicTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        for (host in PIPED_HOSTS) {
            val json = httpGet("$host/search?q=$encoded&filter=music_songs", DEFAULT_USER_AGENT)
                ?: httpGet("$host/search?q=$encoded&filter=videos", DEFAULT_USER_AGENT)
            if (!json.isNullOrBlank()) {
                val parsed = MusicSyncEngine.parsePipedSearchResponse(json)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        return emptyList()
    }

    private fun fetchInvidiousSearch(query: String): List<MusicTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        for (host in INVIDIOUS_HOSTS) {
            val json = httpGet("$host/api/v1/search?q=$encoded&type=video", DEFAULT_USER_AGENT)
            if (!json.isNullOrBlank()) {
                val parsed = MusicSyncEngine.parseInvidiousSearchResponse(json)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        return emptyList()
    }

    private fun resolveYouTubeAudioStream(
        videoId: String,
        dataSaverEnabled: Boolean
    ): MusicSyncEngine.ResolvedYouTubeAudio? {
        // Strategy 1: InnerTube ANDROID_VR
        val vrBody = """
            {
              "context": {
                "client": {
                  "clientName": "ANDROID_VR",
                  "clientVersion": "1.60.19",
                  "deviceMake": "Oculus",
                  "deviceModel": "Quest 3",
                  "osName": "Android",
                  "osVersion": "12L",
                  "androidSdkVersion": 32,
                  "hl": "en",
                  "gl": "IN"
                }
              },
              "videoId": "$videoId",
              "contentCheckOk": true,
              "racyCheckOk": true
            }
        """.trimIndent()
        tryInnerTubePlayer(
            urlStr = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            body = vrBody,
            userAgent = ANDROID_VR_USER_AGENT,
            clientNameHeader = "28",
            clientVersionHeader = "1.60.19",
            dataSaverEnabled = dataSaverEnabled
        )?.let { return it }

        // Strategy 2: InnerTube IOS
        val iosBody = """
            {
              "context": {
                "client": {
                  "clientName": "IOS",
                  "clientVersion": "20.10.4",
                  "deviceMake": "Apple",
                  "deviceModel": "iPhone16,2",
                  "osName": "iPhone",
                  "osVersion": "18.3.2.22D82",
                  "hl": "en",
                  "gl": "IN"
                }
              },
              "videoId": "$videoId",
              "contentCheckOk": true,
              "racyCheckOk": true
            }
        """.trimIndent()
        tryInnerTubePlayer(
            urlStr = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            body = iosBody,
            userAgent = IOS_USER_AGENT,
            clientNameHeader = "5",
            clientVersionHeader = "20.10.4",
            dataSaverEnabled = dataSaverEnabled
        )?.let { return it }

        // Strategy 3: InnerTube ANDROID_MUSIC
        val musicBody = """
            {
              "context": {
                "client": {
                  "clientName": "ANDROID_MUSIC",
                  "clientVersion": "7.29.52",
                  "osName": "Android",
                  "osVersion": "14",
                  "androidSdkVersion": 34,
                  "hl": "en",
                  "gl": "IN"
                }
              },
              "videoId": "$videoId",
              "contentCheckOk": true,
              "racyCheckOk": true
            }
        """.trimIndent()
        tryInnerTubePlayer(
            urlStr = "https://music.youtube.com/youtubei/v1/player?prettyPrint=false",
            body = musicBody,
            userAgent = ANDROID_MUSIC_USER_AGENT,
            clientNameHeader = "21",
            clientVersionHeader = "7.29.52",
            dataSaverEnabled = dataSaverEnabled
        )?.let { return it }

        // Strategy 4: InnerTube TVHTML5_SIMPLY_EMBEDDED_PLAYER
        val tvEmbedBody = """
            {
              "context": {
                "client": {
                  "clientName": "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                  "clientVersion": "2.0",
                  "hl": "en",
                  "gl": "IN"
                },
                "thirdParty": {
                  "embedUrl": "https://www.youtube.com"
                }
              },
              "videoId": "$videoId",
              "contentCheckOk": true,
              "racyCheckOk": true
            }
        """.trimIndent()
        tryInnerTubePlayer(
            urlStr = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            body = tvEmbedBody,
            userAgent = WEB_USER_AGENT,
            clientNameHeader = "85",
            clientVersionHeader = "2.0",
            dataSaverEnabled = dataSaverEnabled
        )?.let { return it }

        // Strategy 5: Piped fallback
        for (host in PIPED_HOSTS) {
            val json = httpGet("$host/streams/$videoId", DEFAULT_USER_AGENT)
            if (!json.isNullOrBlank()) {
                MusicSyncEngine.pickBestPipedAudioStream(json, dataSaverEnabled)?.let { return it }
            }
        }

        // Strategy 6: Invidious fallback
        for (host in INVIDIOUS_HOSTS) {
            val json = httpGet("$host/api/v1/videos/$videoId", DEFAULT_USER_AGENT)
            if (!json.isNullOrBlank()) {
                MusicSyncEngine.pickBestInvidiousAudioStream(json, dataSaverEnabled)?.let { return it }
            }
        }

        return null
    }

    private fun tryInnerTubePlayer(
        urlStr: String,
        body: String,
        userAgent: String,
        clientNameHeader: String,
        clientVersionHeader: String,
        dataSaverEnabled: Boolean
    ): MusicSyncEngine.ResolvedYouTubeAudio? {
        val json = httpPostJson(
            urlStr = urlStr,
            jsonBody = body,
            headers = mapOf(
                "User-Agent" to userAgent,
                "Origin" to "https://www.youtube.com",
                "X-YouTube-Client-Name" to clientNameHeader,
                "X-YouTube-Client-Version" to clientVersionHeader
            )
        ) ?: return null
        return MusicSyncEngine.pickBestYouTubeAudioFormat(json, dataSaverEnabled, userAgent)
    }

    private fun resolveAudiusWebUrl(webUrl: String): MusicTrack? {
        val encoded = URLEncoder.encode(webUrl, "UTF-8")
        for (host in AUDIUS_HOSTS) {
            val json = httpGet("$host/v1/resolve?url=$encoded&app_name=${MusicSyncEngine.AUDIUS_APP_NAME}")
            if (!json.isNullOrBlank()) {
                val parsed = MusicSyncEngine.parseAudiusResolveResponse(json, host)
                if (parsed != null) return parsed
            }
        }
        return null
    }

    private fun fetchAudiusSearch(query: String, limit: Int): List<MusicTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        for (host in AUDIUS_HOSTS) {
            val json = httpGet("$host/v1/tracks/search?query=$encoded&app_name=${MusicSyncEngine.AUDIUS_APP_NAME}")
            if (!json.isNullOrBlank()) {
                val parsed = MusicSyncEngine.parseAudiusSearchResponse(json, host)
                if (parsed.isNotEmpty()) return parsed.take(limit)
            }
        }
        return emptyList()
    }

    // --- HTTP HELPERS ---

    private fun httpGet(urlStr: String, userAgent: String = DEFAULT_USER_AGENT): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Language", "en-IN,en;q=0.9,hi;q=0.8")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                Log.w(TAG, "GET HTTP $code for $urlStr")
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "GET failed for $urlStr: ${e.message}")
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun httpPostJson(
        urlStr: String,
        jsonBody: String,
        headers: Map<String, String>
    ): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Language", "en-IN,en;q=0.9,hi;q=0.8")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
                writer.flush()
            }
            val code = conn.responseCode
            if (code in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                Log.w(TAG, "POST HTTP $code for $urlStr")
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "POST failed for $urlStr: ${e.message}")
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun resolveRedirectsIfPossible(startUrl: String): String {
        var currentUrl = startUrl
        for (hop in 0 until 5) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 5_000
                    readTimeout = 5_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", DEFAULT_USER_AGENT)
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location") ?: break
                    currentUrl = URL(URL(currentUrl), loc).toString()
                } else {
                    break
                }
            } catch (_: Exception) {
                break
            } finally {
                runCatching { conn?.disconnect() }
            }
        }
        return currentUrl
    }

    private fun escapeJsonValue(raw: String): String {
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

    private fun unescapeSimpleJsonString(raw: String): String =
        raw.replace("\\\"", "\"")
            .replace("\\\\", "\\")
            .replace("\\/", "/")
            .replace("\\n", " ")
            .trim()
}
