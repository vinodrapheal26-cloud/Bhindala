package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val latestTag: String,
    val latestVersionLabel: String,
    val currentVersionLabel: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val releasePageUrl: String
)

sealed class AppUpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestTag: String?) : AppUpdateCheckResult()
    data class Failed(val reason: String) : AppUpdateCheckResult()
}

/**
 * Checks the free public GitHub Releases API for newer Bhindla APK builds
 * published automatically by GitHub Actions from vinodrapheal26-cloud/Bhindala.
 * Uses only standard HTTPS + browser/system download Intent (no restricted install permissions).
 */
object AppUpdateChecker {
    const val GITHUB_OWNER = "vinodrapheal26-cloud"
    const val GITHUB_REPO = "Bhindala"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    /**
     * Parses version strings such as "v1.0.5", "1.2", "v2.0.1-beta" into integer segments.
     */
    fun parseVersionSegments(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split(".")
            .mapNotNull { part -> part.filter { it.isDigit() }.toIntOrNull() }
    }

    /**
     * Returns true when [remoteTag] represents a strictly newer version than the installed build.
     */
    fun isNewerVersion(
        remoteTag: String,
        currentVersionName: String,
        currentVersionCode: Int
    ): Boolean {
        val remote = parseVersionSegments(remoteTag)
        val local = parseVersionSegments(currentVersionName)
        if (remote.isEmpty()) return false
        if (local.isNotEmpty()) {
            val maxLen = maxOf(remote.size, local.size)
            for (i in 0 until maxLen) {
                val r = remote.getOrElse(i) { 0 }
                val l = local.getOrElse(i) { 0 }
                if (r != l) return r > l
            }
            return false
        }
        val remoteTrailing = remote.lastOrNull() ?: return false
        return remoteTrailing > currentVersionCode
    }

    suspend fun checkForUpdate(
        currentVersionName: String = BuildConfig.VERSION_NAME,
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Bhindla-Android/$currentVersionName")
            }

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                // No GitHub release published yet or repository is private
                return@withContext AppUpdateCheckResult.UpToDate(
                    currentVersion = currentVersionName,
                    latestTag = null
                )
            }
            if (code !in 200..299) {
                return@withContext AppUpdateCheckResult.Failed("GitHub HTTP $code")
            }

            val bodyText = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(bodyText)
            val tagName = json.optString("tag_name", "").trim()
            if (tagName.isBlank()) {
                return@withContext AppUpdateCheckResult.UpToDate(currentVersionName, null)
            }

            val releaseTitle = json.optString("name", "").ifBlank { "Bhindla $tagName" }
            val releaseNotes = json.optString("body", "").trim()
            val htmlUrl = json.optString("html_url", RELEASES_PAGE_URL).ifBlank { RELEASES_PAGE_URL }

            var apkUrl = ""
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val dl = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && dl.startsWith("https://")) {
                        apkUrl = dl
                        break
                    }
                }
            }

            if (isNewerVersion(tagName, currentVersionName, currentVersionCode)) {
                val normalizedRemote = tagName.removePrefix("v").removePrefix("V")
                AppUpdateCheckResult.UpdateAvailable(
                    AppUpdateInfo(
                        latestTag = tagName,
                        latestVersionLabel = "v$normalizedRemote",
                        currentVersionLabel = "v${currentVersionName.removePrefix("v").removePrefix("V")}",
                        releaseTitle = releaseTitle,
                        releaseNotes = releaseNotes,
                        apkDownloadUrl = apkUrl.ifBlank { htmlUrl },
                        releasePageUrl = htmlUrl
                    )
                )
            } else {
                AppUpdateCheckResult.UpToDate(
                    currentVersion = currentVersionName,
                    latestTag = tagName
                )
            }
        } catch (e: Exception) {
            AppUpdateCheckResult.Failed(e.localizedMessage ?: "Network unavailable")
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    fun openUpdateDownload(context: Context, info: AppUpdateInfo): Boolean {
        val targetUrl = info.apkDownloadUrl.ifBlank { info.releasePageUrl }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(info.releasePageUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }
}
