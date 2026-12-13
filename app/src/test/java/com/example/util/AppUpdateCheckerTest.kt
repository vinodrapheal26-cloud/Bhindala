package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
