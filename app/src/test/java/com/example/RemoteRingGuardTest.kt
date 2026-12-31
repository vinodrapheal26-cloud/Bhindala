package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.RemoteRingDeduper
import com.example.alarm.RemoteRingEligibility
import com.example.alarm.RemoteRingGuardPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemoteRingGuardTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        RemoteRingDeduper.clear(context)
        RemoteRingGuardPrefs.clearSession(context)
        RemoteRingGuardPrefs.setEnabled(context, true)
    }

    @Test
    fun eligibilityAcceptsFreshIncomingRingFromConnectedPhone() {
        val now = 1_700_000_000L
        val shouldRing = RemoteRingEligibility.shouldTrigger(
            status = "RINGING",
            senderDeviceId = "partner_phone_1",
            localDeviceId = "my_phone_1",
            targetUserId = "uid_me",
            currentUserId = "uid_me",
            createdAtSec = now - 5L,
            nowSec = now,
            alreadyHandled = false
        )
        assertTrue(shouldRing)
    }

    @Test
    fun eligibilityRejectsOwnDeviceEcho() {
        val now = 1_700_000_000L
        assertFalse(
            RemoteRingEligibility.shouldTrigger(
                status = "RINGING",
                senderDeviceId = "my_phone_1",
                localDeviceId = "my_phone_1",
                targetUserId = "",
                currentUserId = "uid_me",
                createdAtSec = now - 2L,
                nowSec = now,
                alreadyHandled = false
            )
        )
    }

    @Test
    fun eligibilityRejectsWrongTargetUser() {
        val now = 1_700_000_000L
        assertFalse(
            RemoteRingEligibility.shouldTrigger(
                status = "RINGING",
                senderDeviceId = "partner_phone",
                localDeviceId = "my_phone",
                targetUserId = "uid_someone_else",
                currentUserId = "uid_me",
                createdAtSec = now - 2L,
                nowSec = now,
                alreadyHandled = false
            )
        )
    }

    @Test
    fun eligibilityRejectsStaleRingAndStoppedStatusAndAlreadyHandled() {
        val now = 1_700_000_000L
        // Stale > 180s
        assertFalse(
            RemoteRingEligibility.shouldTrigger(
                status = "RINGING",
                senderDeviceId = "partner_phone",
                localDeviceId = "my_phone",
                targetUserId = "",
                currentUserId = "uid_me",
                createdAtSec = now - 240L,
                nowSec = now,
                alreadyHandled = false
            )
        )
        // Initial snapshot rejects 150s old ring (> 120s)
        assertFalse(
            RemoteRingEligibility.shouldTrigger(
                status = "RINGING",
                senderDeviceId = "partner_phone",
                localDeviceId = "my_phone",
                targetUserId = "",
                currentUserId = "uid_me",
                createdAtSec = now - 150L,
                nowSec = now,
                alreadyHandled = false,
                maxAgeSec = RemoteRingEligibility.INITIAL_SNAPSHOT_MAX_AGE_SEC
            )
        )
        // Stopped status
        assertFalse(
            RemoteRingEligibility.shouldTrigger(
                status = "STOPPED",
                senderDeviceId = "partner_phone",
                localDeviceId = "my_phone",
                targetUserId = "",
                currentUserId = "uid_me",
                createdAtSec = now - 2L,
                nowSec = now,
                alreadyHandled = false
            )
        )
        // Already handled
        assertFalse(
            RemoteRingEligibility.shouldTrigger(
                status = "RINGING",
                senderDeviceId = "partner_phone",
                localDeviceId = "my_phone",
                targetUserId = "",
                currentUserId = "uid_me",
                createdAtSec = now - 2L,
                nowSec = now,
                alreadyHandled = true
            )
        )
    }

    @Test
    fun deduperPersistsIdsAndPreventsDoubleRinging() {
        val nowMs = 1_700_000_000_000L
        assertTrue(RemoteRingDeduper.markAndCheckIfNew(context, "ring_abc_1", nowMs))
        assertFalse(RemoteRingDeduper.markAndCheckIfNew(context, "ring_abc_1", nowMs + 1_000L))
        assertTrue(RemoteRingDeduper.isHandled(context, "ring_abc_1", nowMs + 2_000L))
        // Different ring ID still passes
        assertTrue(RemoteRingDeduper.markAndCheckIfNew(context, "ring_abc_2", nowMs + 2_000L))
        // Expired after 24h retention
        val nextDayMs = nowMs + 25L * 60L * 60L * 1000L
        assertFalse(RemoteRingDeduper.isHandled(context, "ring_abc_1", nextDayMs))
        assertTrue(RemoteRingDeduper.markAndCheckIfNew(context, "ring_abc_1", nextDayMs))
    }

    @Test
    fun guardPrefsSavesLoadsAndClearsSessionContext() {
        // v3 event-only migration forces legacy guard_enabled=true to false (zero standby notice)
        context.getSharedPreferences("bhindla_ring_guard_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .putBoolean("guard_enabled", true)
            .commit()
        assertFalse(RemoteRingGuardPrefs.isEnabled(context))

        RemoteRingGuardPrefs.saveContext(
            context = context,
            userId = "uid_123",
            localDeviceId = "dev_abc",
            displayName = "Vinod",
            sharedSpaceId = "space_99",
            inviteCode = "BHINDL"
        )
        val loaded = RemoteRingGuardPrefs.loadContext(context)
        assertEquals("uid_123", loaded.userId)
        assertEquals("dev_abc", loaded.localDeviceId)
        assertEquals("Vinod", loaded.displayName)
        assertEquals("space_99", loaded.sharedSpaceId)
        assertEquals("BHINDL", loaded.inviteCode)

        // Explicit user opt-in/opt-out persists after migration
        RemoteRingGuardPrefs.setEnabled(context, true)
        assertTrue(RemoteRingGuardPrefs.isEnabled(context))
        RemoteRingGuardPrefs.setEnabled(context, false)
        assertFalse(RemoteRingGuardPrefs.isEnabled(context))

        RemoteRingGuardPrefs.clearSession(context)
        val cleared = RemoteRingGuardPrefs.loadContext(context)
        assertEquals("", cleared.userId)
        assertEquals("", cleared.sharedSpaceId)
        assertEquals("", cleared.inviteCode)
        assertEquals("dev_abc", cleared.localDeviceId)
    }

    @Test
    fun symmetricTwoWayEligibilityWorksForBothPhonesAndSameAccount() {
        val now = 1_700_000_000L
        // Phone A -> Phone B (Shared Space, different accounts)
        assertTrue(
            RemoteRingEligibility.shouldTrigger(
                status = "RINGING",
                senderDeviceId = "phone_a_dev",
                localDeviceId = "phone_b_dev",
                targetUserId = "uid_b",
                currentUserId = "uid_b",
                createdAtSec = now - 3L,
                nowSec = now,
                alreadyHandled = false
            )
        )
        // Phone A must not echo its own ring
        assertFalse(
            RemoteRingEligibility.shouldTrigger(
                status = "RINGING",
                senderDeviceId = "phone_a_dev",
                localDeviceId = "phone_a_dev",
                targetUserId = "",
                currentUserId = "uid_a",
                createdAtSec = now - 3L,
                nowSec = now,
                alreadyHandled = false
            )
        )
        // Phone B -> Phone A (reverse direction)
        assertTrue(
            RemoteRingEligibility.shouldTrigger(
                status = "RINGING",
                senderDeviceId = "phone_b_dev",
                localDeviceId = "phone_a_dev",
                targetUserId = "uid_a",
                currentUserId = "uid_a",
                createdAtSec = now - 3L,
                nowSec = now,
                alreadyHandled = false
            )
        )
        // Same account across two phones (phone_1 -> phone_2)
        assertTrue(
            RemoteRingEligibility.shouldTrigger(
                status = "RINGING",
                senderDeviceId = "same_acc_phone_1",
                localDeviceId = "same_acc_phone_2",
                targetUserId = "",
                currentUserId = "uid_shared",
                createdAtSec = now - 1L,
                nowSec = now,
                alreadyHandled = false
            )
        )
        assertFalse(
            RemoteRingEligibility.shouldTrigger(
                status = "RINGING",
                senderDeviceId = "same_acc_phone_1",
                localDeviceId = "same_acc_phone_1",
                targetUserId = "",
                currentUserId = "uid_shared",
                createdAtSec = now - 1L,
                nowSec = now,
                alreadyHandled = false
            )
        )
    }

    @Test
    fun fcmTokenDocIdSanitizesUnsafeCharacters() {
        val docId = com.example.alarm.RemoteRingPushRegistrar.buildTokenDocId(
            userId = "uid/123.abc",
            deviceId = "dev:xyz-456"
        )
        assertTrue(docId.matches(Regex("^[a-zA-Z0-9_\\-]+$")))
        assertEquals("uid123abc_devxyz-456", docId)
    }

    @Test
    fun ringGuardChannelIsMinimizedAndRemovesLegacyChannel() {
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        nm.createNotificationChannel(
            android.app.NotificationChannel(
                "bhindla_ring_guard",
                "Old Guard",
                android.app.NotificationManager.IMPORTANCE_LOW
            )
        )
        com.example.alarm.NotificationHelper.ensureChannels(context)
        assertEquals(null, nm.getNotificationChannel("bhindla_ring_guard"))
        val v2 = nm.getNotificationChannel(com.example.alarm.NotificationHelper.CHANNEL_RING_GUARD)
        assertEquals(android.app.NotificationManager.IMPORTANCE_MIN, v2.importance)
        assertFalse(v2.shouldVibrate())
    }
}
