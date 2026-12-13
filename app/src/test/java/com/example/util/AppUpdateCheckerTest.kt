package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppUpdateCheckerTest {

    @Test
    fun parseVersionSegments_handlesVPrefixAndSuffixes() {
        assertEquals(listOf(1, 0, 5), AppUpdateChecker.parseVersionSegments("v1.0.5"))
        assertEquals(listOf(2, 1, 0), AppUpdateChecker.parseVersionSegments("V2.1.0-beta"))
        assertEquals(listOf(1, 0), AppUpdateChecker.parseVersionSegments("1.0"))
    }

    @Test
    fun isNewerVersion_detectsNewerBuildCorrectly() {
        assertTrue(AppUpdateChecker.isNewerVersion("v1.0.2", "1.0.1", 1))
        assertTrue(AppUpdateChecker.isNewerVersion("v1.0.10", "1.0.2", 2))
        assertTrue(AppUpdateChecker.isNewerVersion("v1.1.0", "1.0.99", 99))
        assertTrue(AppUpdateChecker.isNewerVersion("v2.0", "1.9.9", 9))
    }

    @Test
    fun isNewerVersion_returnsFalseForSameOrOlderBuild() {
        assertFalse(AppUpdateChecker.isNewerVersion("v1.0.1", "1.0.1", 1))
        assertFalse(AppUpdateChecker.isNewerVersion("v1.0.2", "1.0.5", 5))
        assertFalse(AppUpdateChecker.isNewerVersion("v1.0", "1.0.0", 1))
        assertFalse(AppUpdateChecker.isNewerVersion("", "1.0.1", 1))
    }

    @Test
    fun formatBytes_formatsKbAndMbCleanly() {
        assertEquals("0 KB", AppUpdateChecker.formatBytes(0L))
        assertEquals("512 KB", AppUpdateChecker.formatBytes(512 * 1024L))
        assertEquals("9.0 MB", AppUpdateChecker.formatBytes(9L * 1024L * 1024L))
    }

    @Test
    fun downloadProgressFraction_computesClampedProgressAndNullWhenUnknown() {
        assertNull(ApkDownloadState.Downloading(1024L, 0L).progressFraction)
        assertEquals(0.5f, ApkDownloadState.Downloading(500L, 1000L).progressFraction!!, 0.001f)
        assertEquals(1.0f, ApkDownloadState.Downloading(1500L, 1000L).progressFraction!!, 0.001f)
    }

    @Test
    fun signingDigestMatching_detectsConsistentVsConflictingKeys() {
        val fpA = AppUpdateChecker.sha256Fingerprint("key-a".toByteArray())
        val fpB = AppUpdateChecker.sha256Fingerprint("key-b".toByteArray())
        assertTrue(fpA.contains(":"))
        assertTrue(AppUpdateChecker.doSigningDigestsMatch(setOf(fpA), setOf(fpA)))
        assertFalse(AppUpdateChecker.doSigningDigestsMatch(setOf(fpA), setOf(fpB)))
        assertFalse(AppUpdateChecker.doSigningDigestsMatch(emptySet(), setOf(fpA)))
        assertTrue(AppUpdateChecker.shortFingerprint(fpA).contains("…"))
    }

    @Test
    fun versionUpgradeCompatibility_blocksDowngrades() {
        assertTrue(AppUpdateChecker.isCompatibleVersionUpgrade(installedVersionCode = 5L, downloadedVersionCode = 6L))
        assertTrue(AppUpdateChecker.isCompatibleVersionUpgrade(installedVersionCode = 5L, downloadedVersionCode = 5L))
        assertFalse(AppUpdateChecker.isCompatibleVersionUpgrade(installedVersionCode = 6L, downloadedVersionCode = 5L))
    }

    @Test
    fun isValidApkZipHeader_acceptsZipHeaderAndRejectsHtml() {
        val validTemp = File.createTempFile("valid_apk_test", ".apk")
        val htmlTemp = File.createTempFile("html_error_test", ".apk")
        try {
            val apkBytes = ByteArray(1024)
            apkBytes[0] = 0x50
            apkBytes[1] = 0x4B
            apkBytes[2] = 0x03
            apkBytes[3] = 0x04
            validTemp.writeBytes(apkBytes)
            assertTrue(AppUpdateChecker.isValidApkZipHeader(validTemp, minBytes = 100L))
            assertFalse(AppUpdateChecker.isValidApkZipHeader(validTemp, minBytes = 2048L))

            htmlTemp.writeText("<!DOCTYPE html><html><body>404 Not Found</body></html>")
            assertFalse(AppUpdateChecker.isValidApkZipHeader(htmlTemp, minBytes = 10L))
        } finally {
            validTemp.delete()
            htmlTemp.delete()
        }
    }
}
