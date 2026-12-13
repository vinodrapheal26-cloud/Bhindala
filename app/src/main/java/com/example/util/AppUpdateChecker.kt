package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class AppUpdateInfo(
    val latestTag: String,
    val latestVersionLabel: String,
    val currentVersionLabel: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val releasePageUrl: String,
    val apkSizeBytes: Long = 0L,
    val hasDirectApkAsset: Boolean = apkDownloadUrl.endsWith(".apk", ignoreCase = true)
)

sealed class AppUpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestTag: String?) : AppUpdateCheckResult()
    data class Failed(val reason: String) : AppUpdateCheckResult()
}

sealed class ApkInstallCompatibility {
    data object Compatible : ApkInstallCompatibility()
    data class PackageMismatch(val expectedPackage: String, val actualPackage: String) : ApkInstallCompatibility()
    data class DowngradeBlocked(val installedVersionCode: Long, val downloadedVersionCode: Long) : ApkInstallCompatibility()
    data class SignatureMismatch(
        val installedFingerprint: String,
        val downloadedFingerprint: String
    ) : ApkInstallCompatibility()
    data class UnreadableArchive(val reason: String) : ApkInstallCompatibility()
}

sealed class ApkDownloadState {
    data object Idle : ApkDownloadState()
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : ApkDownloadState() {
        val progressFraction: Float?
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }
    data class NeedsInstallPermission(val apkFile: File) : ApkDownloadState()
    data class ReadyToInstall(val apkFile: File) : ApkDownloadState()
    data class SignatureConflict(
        val installedFingerprint: String,
        val downloadedFingerprint: String
    ) : ApkDownloadState()
    data class Failed(val message: String) : ApkDownloadState()
}

/**
 * Checks GitHub Releases (vinodrapheal26-cloud/Bhindala) for newer Bhindla APK builds,
 * downloads the signed APK directly inside the app with live progress (no browser redirect),
 * validates the APK binary, package ID, version code, and signing certificate match,
 * and hands compatible APKs to Android's native Package Installer via FileProvider.
 */
object AppUpdateChecker {
    const val GITHUB_OWNER = "vinodrapheal26-cloud"
    const val GITHUB_REPO = "Bhindala"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    private const val UPDATES_CACHE_DIR = "updates"
    private const val MAX_REDIRECTS = 5
    private const val MIN_VALID_APK_BYTES = 100 * 1024L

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

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            val kb = (bytes / 1024.0).coerceAtLeast(1.0)
            String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun sha256Fingerprint(certBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        return digest.joinToString(":") { b -> String.format(Locale.US, "%02X", b) }
    }

    fun shortFingerprint(sha256: String): String {
        val clean = sha256.trim()
        if (clean.length <= 20) return clean
        return "${clean.take(11)}…${clean.takeLast(8)}"
    }

    fun doSigningDigestsMatch(installed: Set<String>, downloaded: Set<String>): Boolean {
        if (installed.isEmpty() || downloaded.isEmpty()) return false
        return installed.any { it in downloaded }
    }

    fun isCompatibleVersionUpgrade(installedVersionCode: Long, downloadedVersionCode: Long): Boolean {
        return downloadedVersionCode >= installedVersionCode
    }

    /**
     * Verifies a downloaded file starts with the ZIP/APK magic header (PK\x03\x04)
     * and meets a minimum size threshold so HTML error pages are rejected safely.
     */
    fun isValidApkZipHeader(file: File, minBytes: Long = MIN_VALID_APK_BYTES): Boolean {
        if (!file.exists() || !file.isFile || file.length() < minBytes) return false
        return runCatching {
            val header = ByteArray(4)
            val read = FileInputStream(file).use { it.read(header) }
            read == 4 &&
                header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun extractSigningDigests(pkgInfo: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            if (signingInfo != null) {
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
            } else {
                null
            }
        } else {
            pkgInfo.signatures
        }
        return signatures
            ?.mapNotNull { sig -> runCatching { sha256Fingerprint(sig.toByteArray()) }.getOrNull() }
            ?.toSet()
            ?: emptySet()
    }

    @Suppress("DEPRECATION")
    private fun extractLongVersionCode(pkgInfo: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            pkgInfo.versionCode.toLong()
        }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageInfoWithSignatures(context: Context): PackageInfo? {
        val pm = context.packageManager
        return runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    pm.getPackageInfo(
                        context.packageName,
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                    )
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                    pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                }
                else -> {
                    pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                }
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfoWithSignatures(context: Context, apkFile: File): PackageInfo? {
        val pm = context.packageManager
        return runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    pm.getPackageArchiveInfo(
                        apkFile.absolutePath,
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                    )
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                    pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
                }
                else -> {
                    pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
                }
            }
        }.getOrNull()
    }

    /**
     * Checks package ID, versionCode, and signing certificate SHA-256 BEFORE launching
     * Android's Package Installer so signature conflicts are caught cleanly with clear guidance
     * instead of failing inside Android's installer with "package conflicts with an existing package".
     */
    fun verifyApkCompatibility(context: Context, apkFile: File): ApkInstallCompatibility {
        if (!apkFile.exists() || !isValidApkZipHeader(apkFile)) {
            return ApkInstallCompatibility.UnreadableArchive("Downloaded APK is incomplete or corrupted.")
        }
        val archiveInfo = getArchivePackageInfoWithSignatures(context, apkFile)
            ?: return ApkInstallCompatibility.UnreadableArchive("Could not parse update APK package metadata.")

        val expectedPackage = context.packageName
        val actualPackage = archiveInfo.packageName.orEmpty()
        if (actualPackage != expectedPackage) {
            return ApkInstallCompatibility.PackageMismatch(
                expectedPackage = expectedPackage,
                actualPackage = actualPackage
            )
        }

        val installedInfo = getInstalledPackageInfoWithSignatures(context)
            ?: return ApkInstallCompatibility.Compatible

        val installedVersionCode = extractLongVersionCode(installedInfo)
        val downloadedVersionCode = extractLongVersionCode(archiveInfo)
        if (!isCompatibleVersionUpgrade(installedVersionCode, downloadedVersionCode)) {
            return ApkInstallCompatibility.DowngradeBlocked(
                installedVersionCode = installedVersionCode,
                downloadedVersionCode = downloadedVersionCode
            )
        }

        val installedDigests = extractSigningDigests(installedInfo)
        val downloadedDigests = extractSigningDigests(archiveInfo)
        if (installedDigests.isNotEmpty() && downloadedDigests.isNotEmpty() &&
            !doSigningDigestsMatch(installedDigests, downloadedDigests)
        ) {
            return ApkInstallCompatibility.SignatureMismatch(
                installedFingerprint = shortFingerprint(installedDigests.first()),
                downloadedFingerprint = shortFingerprint(downloadedDigests.first())
            )
        }

        return ApkInstallCompatibility.Compatible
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
            var apkSize = 0L
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val dl = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && dl.startsWith("https://")) {
                        apkUrl = dl
                        apkSize = asset.optLong("size", 0L)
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
                        releasePageUrl = htmlUrl,
                        apkSizeBytes = apkSize,
                        hasDirectApkAsset = apkUrl.isNotBlank()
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

    /**
     * Streams the update APK directly inside the app into cacheDir/updates/ with real-time progress.
     * Handles GitHub Releases HTTPS redirects cleanly and never opens a browser.
     */
    suspend fun downloadApkInApp(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!info.hasDirectApkAsset || !info.apkDownloadUrl.startsWith("https://")) {
            return@withContext Result.failure(
                IllegalStateException("APK file is not ready on this release yet. Please try again shortly.")
            )
        }

        val updatesDir = File(context.cacheDir, UPDATES_CACHE_DIR).apply { mkdirs() }
        val safeTag = info.latestTag.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "latest" }
        val finalFile = File(updatesDir, "bhindla-$safeTag.apk")
        val partFile = File(updatesDir, "bhindla-$safeTag.apk.part")

        // Reuse valid cached APK for this exact release if already downloaded
        if (isValidApkZipHeader(finalFile) && (info.apkSizeBytes <= 0L || finalFile.length() == info.apkSizeBytes)) {
            onProgress(finalFile.length(), finalFile.length())
            return@withContext Result.success(finalFile)
        }

        // Remove older cached APKs before downloading
        updatesDir.listFiles()?.forEach { existing ->
            runCatching { existing.delete() }
        }

        var conn: HttpURLConnection? = null
        try {
            var currentUrl = info.apkDownloadUrl
            var redirectCount = 0
            while (true) {
                currentCoroutineContext().ensureActive()
                conn?.disconnect()
                val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "Bhindla-Android/${BuildConfig.VERSION_NAME}")
                }
                conn = connection

                val status = connection.responseCode
                if (status in listOf(
                        HttpURLConnection.HTTP_MOVED_PERM,
                        HttpURLConnection.HTTP_MOVED_TEMP,
                        HttpURLConnection.HTTP_SEE_OTHER,
                        307,
                        308
                    )
                ) {
                    val location = connection.getHeaderField("Location")
                        ?: return@withContext Result.failure(IllegalStateException("Missing download redirect URL"))
                    if (!location.startsWith("https://")) {
                        return@withContext Result.failure(IllegalStateException("Blocked insecure redirect"))
                    }
                    redirectCount++
                    if (redirectCount > MAX_REDIRECTS) {
                        return@withContext Result.failure(IllegalStateException("Too many download redirects"))
                    }
                    currentUrl = location
                    continue
                }

                if (status !in 200..299) {
                    return@withContext Result.failure(IllegalStateException("Download failed (HTTP $status)"))
                }
                break
            }

            val activeConn = conn ?: return@withContext Result.failure(IllegalStateException("Connection failed"))
            val headerLength = activeConn.contentLengthLong
            val totalBytes = if (headerLength > 0L) headerLength else info.apkSizeBytes

            var downloaded = 0L
            var lastReportedBytes = 0L
            var lastReportedTime = 0L
            onProgress(0L, totalBytes)

            activeConn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (downloaded - lastReportedBytes >= 64 * 1024 || now - lastReportedTime >= 80L) {
                            lastReportedBytes = downloaded
                            lastReportedTime = now
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)

            if (!isValidApkZipHeader(partFile)) {
                runCatching { partFile.delete() }
                return@withContext Result.failure(
                    IllegalStateException("Downloaded file is incomplete or invalid. Please retry.")
                )
            }

            if (finalFile.exists()) {
                runCatching { finalFile.delete() }
            }
            val renamed = partFile.renameTo(finalFile)
            if (!renamed) {
                partFile.copyTo(finalFile, overwrite = true)
                runCatching { partFile.delete() }
            }

            Result.success(finalFile)
        } catch (e: kotlinx.coroutines.CancellationException) {
            runCatching { partFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            Result.failure(e)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownAppSourcesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun createAppDetailsSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Launches Android's native Package Installer sheet directly over Bhindla using FileProvider.
     */
    fun launchInAppApkInstall(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        return runCatching {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }

    /**
     * Deletes previously downloaded update APKs from app cache to keep storage clean.
     */
    suspend fun cleanupCachedApks(context: Context) = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, UPDATES_CACHE_DIR)
        if (updatesDir.exists() && updatesDir.isDirectory) {
            updatesDir.listFiles()?.forEach { file ->
                runCatching { file.delete() }
            }
        }
    }
}
