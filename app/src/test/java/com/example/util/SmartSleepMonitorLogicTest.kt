package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartSleepMonitorLogicTest {

    @Test
    fun `night window respects custom hour and minute wrap-around`() {
        // Custom window: 10:30 PM (22:30) -> 07:15 AM (07:15)
        assertFalse(isMinuteInNightWindow(22 * 60 + 29, 22, 30, 7, 15))
        assertTrue(isMinuteInNightWindow(22 * 60 + 30, 22, 30, 7, 15))
        assertTrue(isMinuteInNightWindow(2 * 60 + 0, 22, 30, 7, 15))
        assertTrue(isMinuteInNightWindow(7 * 60 + 14, 22, 30, 7, 15))
        assertFalse(isMinuteInNightWindow(7 * 60 + 15, 22, 30, 7, 15))
        assertFalse(isMinuteInNightWindow(14 * 60 + 0, 22, 30, 7, 15))
    }

    @Test
    fun `always watch mode returns true for all minutes`() {
        assertTrue(isMinuteInNightWindow(12 * 60, -1, 0, 0, 0))
        assertTrue(isMinuteInNightWindow(0, -1, 0, 0, 0))
    }

    @Test
    fun `quick midnight time check under 2 minutes does NOT trigger wake up and cancels on screen off`() {
        val sleepStart = 1_000_000L
        val checkTime = sleepStart + 3L * 60L * 60_000L // 3 hours asleep
        val twoMinMs = 2L * 60_000L

        // 1. User wakes phone at 2:10 AM -> starts pending 2-min check, stays asleep
        val step1 = evaluateWakeCheckDecision(
            nowMillis = checkTime,
            sleepStartedMillis = sleepStart,
            pendingWakeStartMillis = 0L,
            isScreenInteractive = true,
            autoWakeUpEnabled = true,
            minSleepForAutoWakeMillis = SmartSleepMonitor.MIN_SLEEP_FOR_AUTO_WAKE_MS,
            wakeConfirmMillis = twoMinMs
        )
        assertEquals(WakeCheckDecision.StartPending(checkTime), step1)

        // 2. 90 seconds later, screen still ON -> still waiting, NOT awake yet
        val step2 = evaluateWakeCheckDecision(
            nowMillis = checkTime + 90_000L,
            sleepStartedMillis = sleepStart,
            pendingWakeStartMillis = checkTime,
            isScreenInteractive = true,
            autoWakeUpEnabled = true,
            minSleepForAutoWakeMillis = SmartSleepMonitor.MIN_SLEEP_FOR_AUTO_WAKE_MS,
            wakeConfirmMillis = twoMinMs
        )
        assertEquals(WakeCheckDecision.NoChange, step2)

        // 3. 100 seconds later, user turns screen OFF -> cancels pending wake check, sleep continues!
        val step3 = evaluateWakeCheckDecision(
            nowMillis = checkTime + 100_000L,
            sleepStartedMillis = sleepStart,
            pendingWakeStartMillis = checkTime,
            isScreenInteractive = false,
            autoWakeUpEnabled = true,
            minSleepForAutoWakeMillis = SmartSleepMonitor.MIN_SLEEP_FOR_AUTO_WAKE_MS,
            wakeConfirmMillis = twoMinMs
        )
        assertEquals(WakeCheckDecision.CancelPending, step3)
    }

    @Test
    fun `continuous 2 minutes screen on confirms auto wake up at exact wake start time`() {
        val sleepStart = 1_000_000L
        val wakePickUp = sleepStart + 7L * 60L * 60_000L // 7 hours asleep
        val twoMinMs = 2L * 60_000L

        // At 1m 59s -> still NoChange
        val before2Min = evaluateWakeCheckDecision(
            nowMillis = wakePickUp + twoMinMs - 1_000L,
            sleepStartedMillis = sleepStart,
            pendingWakeStartMillis = wakePickUp,
            isScreenInteractive = true,
            autoWakeUpEnabled = true,
            minSleepForAutoWakeMillis = SmartSleepMonitor.MIN_SLEEP_FOR_AUTO_WAKE_MS,
            wakeConfirmMillis = twoMinMs
        )
        assertEquals(WakeCheckDecision.NoChange, before2Min)

        // At exact 2m 00s -> ConfirmWakeUp at wakePickUp!
        val at2Min = evaluateWakeCheckDecision(
            nowMillis = wakePickUp + twoMinMs,
            sleepStartedMillis = sleepStart,
            pendingWakeStartMillis = wakePickUp,
            isScreenInteractive = true,
            autoWakeUpEnabled = true,
            minSleepForAutoWakeMillis = SmartSleepMonitor.MIN_SLEEP_FOR_AUTO_WAKE_MS,
            wakeConfirmMillis = twoMinMs
        )
        assertEquals(WakeCheckDecision.ConfirmWakeUp(wakePickUp), at2Min)
    }

    @Test
    fun `minimum sleep duration guard prevents immediate auto wake right after entering sleep mode`() {
        val sleepStart = 1_000_000L
        val threeMinLater = sleepStart + 3L * 60_000L
        val decision = evaluateWakeCheckDecision(
            nowMillis = threeMinLater,
            sleepStartedMillis = sleepStart,
            pendingWakeStartMillis = 0L,
            isScreenInteractive = true,
            autoWakeUpEnabled = true,
            minSleepForAutoWakeMillis = SmartSleepMonitor.MIN_SLEEP_FOR_AUTO_WAKE_MS,
            wakeConfirmMillis = 2L * 60_000L
        )
        assertEquals(WakeCheckDecision.NoChange, decision)
    }
}
