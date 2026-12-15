package com.example.music

import android.content.Context
import android.util.Log
import com.example.data.local.DownloadedTrackEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Play-Policy compliant offline audio downloader for Music Together.
 * - Stores audio strictly inside app-private internal storage (`context.filesDir/music_downloads`).
 * - Requires ZERO Android storage permissions (no READ_EXTERNAL_STORAGE / WRITE_EXTERNAL_STORAGE).
 * - Uses atomic `.tmp` -> `.m4a` writes, multi-candidate failover, and live `0..100%` progress.
 */
class MusicDownloadManager(private val appContext: Context) {

    companion object {
        private const val TAG = "MusicDownloadMgr"
        private const val DOWNLOAD_DIR_NAME = "music_downloads"
        private const val DEFAULT_USER_AGENT = "BhindlaMusic/1.0 (Android; AdFreeAudioOnly)"
        private const val MIN_VALID_AUDIO_BYTES = 8_192L
        private const val MAX_AUDIO_FILE_BYTES = 45L * 1024L * 1024L // 45 MB safety cap per song

        fun safeFileNameForTrack(trackId: String): String {
            val cleaned = trackId.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(64)
            val suffix = trackId.hashCode().toUInt().toString(16)
            return if (cleaned.isNotBlank()) "${cleaned}_${suffix}.m4a" else "track_${suffix}.m4a"
        }

        fun formatBytesReadable(bytes: Long): String {
            val safe = bytes.coerceAtLeast(0L)
            return when {
                safe < 1024L -> "$safe B"
                safe < 1024L * 1024L -> String.format(Locale.US, "%.0f KB", safe / 1024.0)
                else -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            }
        }
    }

    private val _downloadingProgress = MutableStateFlow<Map<String, Int>>(emptyMap())
    val downloadingProgress: StateFlow<Map<String, Int>> = _downloadingProgress.asStateFlow()

    private fun downloadsDir(): File {
        val dir = File(appContext.filesDir, DOWNLOAD_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun hasValidLocalFile(localFilePath: String): Boolean {
        if (localFilePath.isBlank()) return false
        val file = File(localFilePath)
        return file.exists() && file.isFile && file.length() >= MIN_VALID_AUDIO_BYTES
    }

    suspend fun downloadTrack(
        track: MusicTrack,
        userId: String,
        dataSaverEnabled: Boolean,
        catalogClient: MusicCatalogClient
    ): Result<DownloadedTrackEntity> = withContext(Dispatchers.IO) {
        if (track.liveStream) {
            return@withContext Result.failure(IllegalArgumentException("Live radio streams cannot be downloaded offline."))
        }
        if (_downloadingProgress.value.containsKey(track.id)) {
            return@withContext Result.failure(IllegalStateException("Already downloading this song."))
        }

        _downloadingProgress.update { it + (track.id to 2) }
        try {
            val bundleRes = catalogClient.resolvePlayableBundle(track, dataSaverEnabled)
            val bundle = bundleRes.getOrElse { err ->
                return@withContext Result.failure(err)
            }

            // Pick downloadable direct audio candidates (skip HLS playlists)
            val directCandidates = bundle.candidates
                .filter { cand ->
                    val lower = cand.streamUrl.lowercase(Locale.US)
                    lower.startsWith("https://") && !lower.contains(".m3u8") && !lower.contains("manifest")
                }
                .ifEmpty {
                    listOf(
                        PlayableAudioCandidate(
                            streamUrl = bundle.track.streamUrl,
                            userAgent = bundle.track.resolvedUserAgent,
                            bitrateKbps = bundle.track.bitrateKbps,
                            liveStream = bundle.track.liveStream
                        )
                    ).filter { it.streamUrl.startsWith("https://") && !it.streamUrl.contains(".m3u8", ignoreCase = true) }
                }

            if (directCandidates.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("No downloadable audio stream available for this song."))
            }

            val destFile = File(downloadsDir(), safeFileNameForTrack(track.id))
            val tempFile = File(downloadsDir(), "${destFile.name}.tmp")
            var lastError: Exception? = null

            for (candidate in directCandidates) {
                if (tempFile.exists()) tempFile.delete()
                try {
                    val downloadedBytes = streamCandidateToFile(
                        trackId = track.id,
                        streamUrl = candidate.streamUrl,
                        userAgent = candidate.userAgent.ifBlank { DEFAULT_USER_AGENT },
                        tempFile = tempFile
                    )
                    if (downloadedBytes >= MIN_VALID_AUDIO_BYTES) {
                        if (destFile.exists()) destFile.delete()
                        val moved = tempFile.renameTo(destFile) || run {
                            tempFile.copyTo(destFile, overwrite = true)
                            tempFile.delete()
                            true
                        }
                        if (moved && destFile.exists() && destFile.length() >= MIN_VALID_AUDIO_BYTES) {
                            _downloadingProgress.update { it + (track.id to 100) }
                            val canonicalRef = MusicSyncEngine.canonicalStreamRef(track)
                            val entity = DownloadedTrackEntity(
                                trackId = track.id,
                                userId = userId,
                                title = track.title.take(180),
                                artist = track.artist.take(140),
                                artworkUrl = track.artworkUrl.take(500),
                                canonicalStreamRef = canonicalRef.take(900),
                                sourceType = track.sourceType.code,
                                durationSec = bundle.track.durationSec.coerceAtLeast(track.durationSec),
                                bitrateKbps = candidate.bitrateKbps.coerceAtLeast(48),
                                localFilePath = destFile.absolutePath,
                                fileSizeBytes = destFile.length(),
                                downloadedAtMillis = System.currentTimeMillis()
                            )
                            return@withContext Result.success(entity)
                        }
                    }
                } catch (e: CancellationException) {
                    if (tempFile.exists()) tempFile.delete()
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Candidate download failed (${candidate.sourceLabel}): ${e.message}")
                    lastError = e
                    if (tempFile.exists()) tempFile.delete()
                }
            }

            Result.failure(lastError ?: IllegalStateException("Download failed. Please try again."))
        } finally {
            _downloadingProgress.update { it - track.id }
        }
    }

    private fun streamCandidateToFile(
        trackId: String,
        streamUrl: String,
        userAgent: String,
        tempFile: File
    ): Long {
        val conn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", "*/*")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            val contentType = conn.contentType.orEmpty().lowercase(Locale.US)
            if (contentType.contains("text/html") || contentType.contains("application/json")) {
                throw IllegalStateException("Invalid audio content-type: $contentType")
            }
            val totalBytes = conn.contentLengthLong
            var downloaded = 0L
            var lastReportedPct = 2

            BufferedInputStream(conn.inputStream, 32 * 1024).use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded > MAX_AUDIO_FILE_BYTES) {
                            throw IllegalStateException("Audio file exceeded 45 MB limit")
                        }
                        val pct = if (totalBytes > 0L) {
                            ((downloaded * 97L) / totalBytes).toInt().coerceIn(3, 98)
                        } else {
                            // Smooth estimated progress when server uses chunked encoding
                            (10 + (downloaded / (64 * 1024L)).toInt() * 5).coerceIn(10, 92)
                        }
                        if (pct >= lastReportedPct + 3) {
                            lastReportedPct = pct
                            _downloadingProgress.update { it + (trackId to pct) }
                        }
                    }
                    output.flush()
                }
            }
            return downloaded
        } finally {
            conn.disconnect()
        }
    }

    suspend fun deleteLocalAudioFile(localFilePath: String) = withContext(Dispatchers.IO) {
        if (localFilePath.isBlank()) return@withContext
        runCatching {
            val file = File(localFilePath)
            if (file.exists()) file.delete()
        }
    }
}
