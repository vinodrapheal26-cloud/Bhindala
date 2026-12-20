package com.example

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.DailyTimeSlot
import com.example.alarm.DrinkReminderConfig
import com.example.alarm.DrinkReminderEngine
import com.example.alarm.DrinkReminderMode
import com.example.alarm.DrinkReminderPrefs
import com.example.alarm.DrinkReminderType
import com.example.alarm.NotificationHelper
import com.example.alarm.VibrationStrength
import com.example.ui.components.CustomDrinkReminderDialog
import com.example.ui.components.DrinkReminderStatusCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DrinkReminderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `hourly water reminder schedules exact next hour inside active daytime window`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 12, 10, 15, 0) // Tuesday 10:15 AM
            set(Calendar.MILLISECOND, 0)
        }
        val config = DrinkReminderConfig(
            type = DrinkReminderType.WATER,
            enabled = true,
            mode = DrinkReminderMode.INTERVAL,
            intervalMinutes = 60,
            activeWindowEnabled = true,
            startHour = 7,
            startMinute = 0,
            endHour = 22,
            endMinute = 30
        )
        val nextMs = DrinkReminderEngine.computeNextTriggerMillis(config, nowCal.timeInMillis)
        val nextCal = Calendar.getInstance().apply { timeInMillis = nextMs }
        assertEquals(Calendar.MAY, nextCal.get(Calendar.MONTH))
        assertEquals(12, nextCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(11, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, nextCal.get(Calendar.MINUTE))
    }

    @Test
    fun `hourly water reminder skips quiet night hours and rolls over to next morning start time`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 12, 22, 10, 0) // 10:10 PM -> +60m = 11:10 PM (past 22:30!)
            set(Calendar.MILLISECOND, 0)
        }
        val config = DrinkReminderConfig(
            type = DrinkReminderType.WATER,
            enabled = true,
            mode = DrinkReminderMode.INTERVAL,
            intervalMinutes = 60,
            activeWindowEnabled = true,
            startHour = 7,
            startMinute = 30,
            endHour = 22,
            endMinute = 30
        )
        val nextMs = DrinkReminderEngine.computeNextTriggerMillis(config, nowCal.timeInMillis)
        val nextCal = Calendar.getInstance().apply { timeInMillis = nextMs }
        assertEquals(13, nextCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, nextCal.get(Calendar.MINUTE))
    }

    @Test
    fun `fixed daily times for milk picks soonest upcoming slot and respects weekday filter`() {
        val satCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 16, 10, 0, 0) // Saturday 10:00 AM
            set(Calendar.MILLISECOND, 0)
        }
        val config = DrinkReminderConfig(
            type = DrinkReminderType.MILK,
            enabled = true,
            mode = DrinkReminderMode.FIXED_TIMES,
            fixedTimes = listOf(DailyTimeSlot(8, 30), DailyTimeSlot(21, 30)),
            repeatDaysCsv = "1,2,3,4,5" // Mon-Fri only
        )
        val nextMs = DrinkReminderEngine.computeNextTriggerMillis(config, satCal.timeInMillis)
        val nextCal = Calendar.getInstance().apply { timeInMillis = nextMs }
        assertEquals(Calendar.MONDAY, nextCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(18, nextCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, nextCal.get(Calendar.MINUTE))
    }

    @Test
    fun `disabled reminder returns 0 trigger time and distinct channel ids resolve per vibration profile`() {
        val disabled = DrinkReminderConfig(type = DrinkReminderType.WATER, enabled = false)
        assertEquals(0L, DrinkReminderEngine.computeNextTriggerMillis(disabled))

        assertEquals(
            "bhindla_water_strong_snd",
            NotificationHelper.resolveDrinkChannelId(DrinkReminderType.WATER, VibrationStrength.STRONG, soundEnabled = true)
        )
        assertEquals(
            "bhindla_milk_gentle_silent",
            NotificationHelper.resolveDrinkChannelId(DrinkReminderType.MILK, VibrationStrength.GENTLE, soundEnabled = false)
        )
        assertTrue(VibrationStrength.STRONG.pattern.size >= 4)
        assertTrue(VibrationStrength.OFF.pattern.isEmpty())
    }

    @Test
    fun `DrinkReminderPrefs persists custom water and milk settings and drains pending notification logs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val customWater = DrinkReminderConfig(
            type = DrinkReminderType.WATER,
            enabled = true,
            mode = DrinkReminderMode.INTERVAL,
            intervalMinutes = 60,
            vibrationStrength = VibrationStrength.STRONG,
            soundEnabled = true,
            quickLogAmountMl = 350L,
            customTitle = "Pani Piyo!",
            customMessage = "Har 1 ghante me 1 glass"
        )
        DrinkReminderPrefs.save(context, "user_test", customWater)
        val loaded = DrinkReminderPrefs.load(context, "user_test", DrinkReminderType.WATER)
        assertTrue(loaded.enabled)
        assertEquals(60, loaded.intervalMinutes)
        assertEquals(VibrationStrength.STRONG, loaded.vibrationStrength)
        assertEquals(350L, loaded.quickLogAmountMl)
        assertEquals("Pani Piyo!", loaded.customTitle)
        assertEquals("Har 1 ghante me 1 glass", loaded.customMessage)

        DrinkReminderPrefs.enqueuePendingLog(context, DrinkReminderType.WATER, 250L)
        DrinkReminderPrefs.enqueuePendingLog(context, DrinkReminderType.MILK, 200L)
        val drained = DrinkReminderPrefs.drainPendingLogs(context)
        assertEquals(2, drained.size)
        assertEquals(DrinkReminderType.WATER, drained[0].type)
        assertEquals(250L, drained[0].amountMl)
        assertEquals(DrinkReminderType.MILK, drained[1].type)
        assertEquals(200L, drained[1].amountMl)
        assertTrue(DrinkReminderPrefs.drainPendingLogs(context).isEmpty())
    }

    @Test
    fun `DrinkReminderStatusCard toggles cleanly and opens customization dialog`() {
        var toggledTo: Boolean? = null
        var customizeOpened = false
        val cfg = DrinkReminderConfig(
            type = DrinkReminderType.WATER,
            enabled = true,
            mode = DrinkReminderMode.INTERVAL,
            intervalMinutes = 60,
            vibrationStrength = VibrationStrength.MEDIUM
        )

        composeTestRule.setContent {
            MaterialTheme {
                DrinkReminderStatusCard(
                    config = cfg,
                    isHindi = false,
                    onToggleEnabled = { toggledTo = it },
                    onOpenCustomize = { customizeOpened = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("drink_reminder_card_water").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drink_reminder_switch_water").performClick()
        assertEquals(false, toggledTo)

        composeTestRule.onNodeWithTag("drink_reminder_customize_btn_water").performClick()
        assertTrue(customizeOpened)
    }

    @Test
    fun `CustomDrinkReminderDialog edits interval, vibration, custom text, tests alert, and saves`() {
        var savedConfig: DrinkReminderConfig? = null
        var testedConfig: DrinkReminderConfig? = null
        val initial = DrinkReminderConfig(
            type = DrinkReminderType.WATER,
            enabled = false,
            mode = DrinkReminderMode.INTERVAL,
            intervalMinutes = 120,
            vibrationStrength = VibrationStrength.GENTLE
        )

        composeTestRule.setContent {
            MaterialTheme {
                CustomDrinkReminderDialog(
                    initialConfig = initial,
                    isHindi = false,
                    onDismiss = {},
                    onSave = { savedConfig = it },
                    onTestNotification = { testedConfig = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("drink_interval_60").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("drink_vibe_STRONG").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("drink_custom_title_input").performScrollTo().performTextInput("Hydrate Now")
        composeTestRule.onNodeWithTag("drink_test_notification_btn").performClick()
        composeTestRule.onNodeWithTag("drink_save_reminder_btn").performClick()

        assertTrue(testedConfig != null)
        assertFalse(testedConfig!!.customTitle.isBlank())
        assertTrue(savedConfig != null)
        assertTrue(savedConfig!!.enabled)
        assertEquals(60, savedConfig!!.intervalMinutes)
        assertEquals(VibrationStrength.STRONG, savedConfig!!.vibrationStrength)
        assertEquals("Hydrate Now", savedConfig!!.customTitle)
    }
}
