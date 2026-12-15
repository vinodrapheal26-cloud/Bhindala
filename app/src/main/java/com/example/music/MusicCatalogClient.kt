package com.example.music

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Multi-source, 100% ad-free, audio-only music catalog & stream resolver.
 * Uses open public audio APIs (no API keys, no video downloads, low data):
 *  - Audius Discovery API (full-length songs, remixes, lo-fi, indie, Bollywood covers, English)
 *  - Radio Browser API (40,000+ live Bollywood, Hindi, Punjabi, Lo-Fi, Bhajan & Global radio streams)
 *  - Internet Archive Audio API (full public audio tracks, classical, devotional, podcasts)
 *  - Direct HTTPS Audio Stream URLs & Audius share links
 */
class MusicCatalogClient {

    companion object {
        private const val TAG = "MusicCatalogClient"
        private const val USER_AGENT = "BhindlaMusic/1.0 (Android; AdFreeAudioOnly)"
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 9_000

        private val AUDIUS_HOSTS = listOf(
            "https://api.audius.co",
            "https://discoveryprovider.audius.co"
        )

        private val RADIO_HOSTS = listOf(
            "https://de1.api.radio-browser.info",
            "https://fr1.api.radio-browser.info",
            "https://at1.api.radio-browser.info"
        )
    }

    suspend fun loadCategory(
        category: MusicCategory,
        dataSaverEnabled: Boolean
    ): List<MusicTrack> = withContext(Dispatchers.IO) {
        coroutineScope {
            when (category) {
                MusicCategory.TRENDING -> {
                    val audiusDef = async { fetchAudiusTrending() }
                    val radioDef = async { fetchRadioByTag("bollywood", limit = 8, dataSaverEnabled) }
                    (audiusDef.await().take(14) + radioDef.await().take(6)).distinctBy { it.streamUrl }
                }
                MusicCategory.BOLLYWOOD -> {
                    val radioBollywood = async { fetchRadioByTag("bollywood", limit = 10, dataSaverEnabled) }
                    val radioHindi = async { fetchRadioByLanguage("hindi", limit = 8, dataSaverEnabled) }
                    val audiusHindi = async { fetchAudiusSearch("bollywood hindi", limit = 12) }
                    val archiveHindi = async { fetchArchiveSearch("hindi songs bollywood", limit = 6) }
                    (audiusHindi.await() + radioBollywood.await() + radioHindi.await() + archiveHindi.await())
                        .distinctBy { it.streamUrl }
                        .take(28)
                }
                MusicCategory.LOFI_STUDY -> {
                    val audiusLofi = async { fetchAudiusSearch("lofi study beats", limit = 14) }
                    val radioLofi = async { fetchRadioByTag("lofi", limit = 8, dataSaverEnabled) }
                    (audiusLofi.await() + radioLofi.await()).distinctBy { it.streamUrl }.take(24)
                }
                MusicCategory.LIVE_RADIO -> {
                    val bollywood = async { fetchRadioByTag("bollywood", limit = 10, dataSaverEnabled) }
                    val chill = async { fetchRadioByTag("chillout", limit = 8, dataSaverEnabled) }
                    val punjabi = async { fetchRadioByTag("punjabi", limit = 6, dataSaverEnabled) }
                    val pop = async { fetchRadioByTag("pop", limit = 6, dataSaverEnabled) }
                    (bollywood.await() + punjabi.await() + chill.await() + pop.await())
                        .distinctBy { it.streamUrl }
                        .take(28)
                }
                MusicCategory.DEVOTIONAL -> {
                    val radioBhajan = async { fetchRadioByTag("devotional", limit = 8, dataSaverEnabled) }
                    val radioMeditation = async { fetchRadioByTag("meditation", limit = 6, dataSaverEnabled) }
                    val audiusCalm = async { fetchAudiusSearch("bhajan flute meditation calm", limit = 10) }
                    val archiveBhajan = async { fetchArchiveSearch("bhajan krishna shiva flute", limit = 8) }
                    (radioBhajan.await() + audiusCalm.await() + archiveBhajan.await() + radioMeditation.await())
                        .distinctBy { it.streamUrl }
                        .take(24)
                }
                MusicCategory.ENGLISH -> {
                    val audiusPop = async { fetchAudiusSearch("english pop acoustic chill", limit = 14) }
                    val radioPop = async { fetchRadioByTag("english", limit = 8, dataSaverEnabled) }
                    (audiusPop.await() + radioPop.await()).distinctBy { it.streamUrl }.take(24)
                }
                MusicCategory.DIRECT_LINK -> emptyList()
            }
        }
    }

    suspend fun searchAllSources(
        rawQuery: String,
        dataSaverEnabled: Boolean
    ): List<MusicTrack> = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.isBlank()) return@withContext emptyList()
        coroutineScope {
            val audiusDef = async { fetchAudiusSearch(query, limit = 14) }
            val radioDef = async { fetchRadioByName(query, limit = 8, dataSaverEnabled) }
            val archiveDef = async { fetchArchiveSearch(query, limit = 8) }
            (audiusDef.await() + radioDef.await() + archiveDef.await())
                .distinctBy { it.streamUrl }
                .take(30)
        }
    }

    /**
     * Resolves any track (Audius, Radio Browser, Internet Archive `archive://`, or Direct Link)
     * into a ready-to-play HTTPS audio stream URL, following HTTP 301/302 redirects cleanly.
     */
    suspend fun resolvePlayableTrack(
        track: MusicTrack,
        dataSaverEnabled: Boolean
    ): Result<MusicTrack> = withContext(Dispatchers.IO) {
        runCatching {
            val workingTrack = when {
                track.sourceType == MusicSourceType.ARCHIVE && track.streamUrl.startsWith("archive://") -> {
                    val identifier = track.streamUrl.removePrefix("archive://").trim()
                    val filesJson = httpGet("https://archive.org/metadata/$identifier/files")
                        ?: throw IllegalStateException("Could not load audio file metadata from Archive")
                    val resolved = MusicSyncEngine.pickBestArchiveAudioFile(filesJson, identifier, dataSaverEnabled)
                        ?: throw IllegalStateException("No playable MP3/OGG stream found in this item")
                    track.copy(
                        streamUrl = resolved.streamUrl,
                        durationSec = if (resolved.durationSec > 0L) resolved.durationSec else track.durationSec,
                        bitrateKbps = resolved.bitrateKbps
                    )
                }
                track.streamUrl.contains("audius.co/", ignoreCase = true) &&
                    !track.streamUrl.contains("/stream") -> {
                    val resolved = resolveAudiusWebUrl(track.streamUrl)
                        ?: throw IllegalStateException("Could not resolve Audius link")
                    resolved.copy(
                        addedByName = track.addedByName,
                        addedByUid = track.addedByUid
                    )
                }
                else -> track
            }

            if (workingTrack.liveStream) {
                // Live radio streams are continuous; only follow quick redirect if needed without reading body
                val finalUrl = resolveRedirectsIfPossible(workingTrack.streamUrl)
                workingTrack.copy(streamUrl = finalUrl)
            } else {
                val finalUrl = resolveRedirectsIfPossible(workingTrack.streamUrl)
                workingTrack.copy(streamUrl = finalUrl)
            }
        }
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

    private fun fetchAudiusTrending(): List<MusicTrack> {
        for (host in AUDIUS_HOSTS) {
            val json = httpGet("$host/v1/tracks/trending?time=week&app_name=${MusicSyncEngine.AUDIUS_APP_NAME}")
            if (!json.isNullOrBlank()) {
                val parsed = MusicSyncEngine.parseAudiusSearchResponse(json, host)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        return emptyList()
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

    private fun fetchRadioByTag(tag: String, limit: Int, dataSaverEnabled: Boolean): List<MusicTrack> {
        val encoded = URLEncoder.encode(tag.lowercase(), "UTF-8")
        val maxBitrateParam = if (dataSaverEnabled) "&bitrateMax=128" else ""
        for (host in RADIO_HOSTS) {
            val json = httpGet(
                "$host/json/stations/search?tag=$encoded&limit=$limit&order=votes&reverse=true&hidebroken=true$maxBitrateParam"
            )
            if (!json.isNullOrBlank()) {
                val parsed = MusicSyncEngine.parseRadioBrowserResponse(json, dataSaverEnabled)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        return emptyList()
    }

    private fun fetchRadioByLanguage(language: String, limit: Int, dataSaverEnabled: Boolean): List<MusicTrack> {
        val encoded = URLEncoder.encode(language.lowercase(), "UTF-8")
        val maxBitrateParam = if (dataSaverEnabled) "&bitrateMax=128" else ""
        for (host in RADIO_HOSTS) {
            val json = httpGet(
                "$host/json/stations/search?language=$encoded&limit=$limit&order=votes&reverse=true&hidebroken=true$maxBitrateParam"
            )
            if (!json.isNullOrBlank()) {
                val parsed = MusicSyncEngine.parseRadioBrowserResponse(json, dataSaverEnabled)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        return emptyList()
    }

    private fun fetchRadioByName(query: String, limit: Int, dataSaverEnabled: Boolean): List<MusicTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        for (host in RADIO_HOSTS) {
            val json = httpGet(
                "$host/json/stations/search?name=$encoded&limit=$limit&order=votes&reverse=true&hidebroken=true"
            )
            if (!json.isNullOrBlank()) {
                val parsed = MusicSyncEngine.parseRadioBrowserResponse(json, dataSaverEnabled)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        return emptyList()
    }

    private fun fetchArchiveSearch(query: String, limit: Int): List<MusicTrack> {
        val cleanTerms = query.replace(Regex("[^\\p{L}\\p{N}\\s]"), " ").trim()
        if (cleanTerms.isBlank()) return emptyList()
        val lucene = "mediatype:audio AND ($cleanTerms)"
        val encoded = URLEncoder.encode(lucene, "UTF-8")
        val url = "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier&fl[]=title&fl[]=creator&sort[]=downloads+desc&rows=$limit&output=json"
        val json = httpGet(url) ?: return emptyList()
        return MusicSyncEngine.parseArchiveSearchResponse(json)
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                Log.w(TAG, "HTTP $code for $urlStr")
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "GET failed for $urlStr: ${e.message}")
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
                    setRequestProperty("User-Agent", USER_AGENT)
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
}
