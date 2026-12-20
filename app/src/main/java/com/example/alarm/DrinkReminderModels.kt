package com.example.alarm

import java.util.Calendar
import java.util.Locale

enum class DrinkReminderType(
    val key: String,
    val route: String,
    val notifBaseId: Int,
    val defaultQuickLogMl: Long,
    val defaultTitleEn: String,
    val defaultTitleHi: String,
    val defaultMessageEn: String,
    val defaultMessageHi: String
) {
    WATER(
        key = "water",
        route = "water",
        notifBaseId = 7101,
        defaultQuickLogMl = 250L,
        defaultTitleEn = "💧 Time to Drink Water!",
        defaultTitleHi = "💧 पानी पीने का समय!",
        defaultMessageEn = "Take a refreshing glass of water to stay hydrated & energized.",
        defaultMessageHi = "एक गिलास पानी पी लीजिए — शरीर को हाइड्रेटेड रखें!"
    ),
    MILK(
        key = "milk",
        route = "milk",
        notifBaseId = 7201,
        defaultQuickLogMl = 200L,
        defaultTitleEn = "🥛 Time for Your Milk!",
        defaultTitleHi = "🥛 दूध पीने का समय!",
        defaultMessageEn = "Enjoy your warm or chilled glass of milk for daily calcium & protein.",
        defaultMessageHi = "अपना दूध का गिलास पी लीजिए — सेहत और ताकत के लिए!"
    );

    companion object {
        fun fromKey(key: String?): DrinkReminderType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: WATER
    }
}

enum class DrinkReminderMode(val key: String, val labelEn: String, val labelHi: String) {
    INTERVAL("INTERVAL", "Repeat Interval", "हर कुछ समय में"),
    FIXED_TIMES("FIXED_TIMES", "Daily Fixed Times", "तय समय पर");

    companion object {
        fun fromKey(key: String?): DrinkReminderMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: INTERVAL
    }
}

enum class VibrationStrength(
    val key: String,
    val labelEn: String,
    val labelHi: String,
    val pattern: LongArray
) {
    OFF("OFF", "Off", "बंद", longArrayOf()),
    GENTLE("GENTLE", "Gentle", "हल्का", longArrayOf(0L, 180L, 120L, 180L)),
    MEDIUM("MEDIUM", "Medium", "सामान्य", longArrayOf(0L, 380L, 180L, 380L)),
    STRONG("STRONG", "Strong", "तेज़", longArrayOf(0L, 650L, 200L, 650L, 200L, 450L));

    companion object {
        fun fromKey(key: String?): VibrationStrength =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: MEDIUM
    }
}

data class DailyTimeSlot(
    val hour: Int,
    val minute: Int
) : Comparable<DailyTimeSlot> {
    val safeHour: Int get() = hour.coerceIn(0, 23)
    val safeMinute: Int get() = minute.coerceIn(0, 59)
    val minutesOfDay: Int get() = safeHour * 60 + safeMinute

    override fun compareTo(other: DailyTimeSlot): Int = minutesOfDay.compareTo(other.minutesOfDay)

    fun toStorageToken(): String = String.format(Locale.US, "%02d:%02d", safeHour, safeMinute)

    fun format12Hour(): String {
        val h12 = when (val m = safeHour % 12) {
            0 -> 12
            else -> m
        }
        val amPm = if (safeHour < 12) "AM" else "PM"
        return String.format(Locale.US, "%d:%02d %s", h12, safeMinute, amPm)
    }

    companion object {
        fun fromToken(raw: String): DailyTimeSlot? {
            val parts = raw.trim().split(":")
            if (parts.size != 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return DailyTimeSlot(h, m)
        }
    }
}

data class DrinkReminderConfig(
    val type: DrinkReminderType,
    val enabled: Boolean = false,
    val mode: DrinkReminderMode = if (type == DrinkReminderType.WATER) DrinkReminderMode.INTERVAL else DrinkReminderMode.FIXED_TIMES,
    val intervalMinutes: Int = if (type == DrinkReminderType.WATER) 60 else 240,
    val activeWindowEnabled: Boolean = true,
    val startHour: Int = if (type == DrinkReminderType.WATER) 7 else 7,
    val startMinute: Int = 0,
    val endHour: Int = if (type == DrinkReminderType.WATER) 22 else 22,
    val endMinute: Int = 30,
    val fixedTimes: List<DailyTimeSlot> = if (type == DrinkReminderType.WATER) {
        listOf(
            DailyTimeSlot(8, 0),
            DailyTimeSlot(11, 0),
            DailyTimeSlot(14, 0),
            DailyTimeSlot(17, 0),
            DailyTimeSlot(20, 0)
        )
    } else {
        listOf(
            DailyTimeSlot(8, 30),
            DailyTimeSlot(21, 30)
        )
    },
    val repeatDaysCsv: String = "1,2,3,4,5,6,7", // 1=Mon .. 7=Sun
    val vibrationStrength: VibrationStrength = VibrationStrength.MEDIUM,
    val soundEnabled: Boolean = true,
    val snoozeMinutes: Int = 15,
    val quickLogAmountMl: Long = type.defaultQuickLogMl,
    val customTitle: String = "",
    val customMessage: String = "",
    val nextTriggerAtMillis: Long = 0L,
    val lastTriggeredAtMillis: Long = 0L
) {
    val vibrationEnabled: Boolean get() = vibrationStrength != VibrationStrength.OFF

    fun resolvedTitle(isHindi: Boolean): String =
        customTitle.trim().ifBlank { if (isHindi) type.defaultTitleHi else type.defaultTitleEn }

    fun resolvedMessage(isHindi: Boolean): String =
        customMessage.trim().ifBlank { if (isHindi) type.defaultMessageHi else type.defaultMessageEn }

    fun repeatDaysSet(): Set<Int> = DrinkReminderEngine.parseRepeatDays(repeatDaysCsv)

    fun sanitized(): DrinkReminderConfig {
        val cleanInterval = intervalMinutes.coerceIn(15, 720)
        val cleanSnooze = snoozeMinutes.coerceIn(5, 60)
        val cleanMl = quickLogAmountMl.coerceIn(50L, 2000L)
        val cleanDays = repeatDaysSet().sorted().joinToString(",").ifBlank { "1,2,3,4,5,6,7" }
        val cleanSlots = fixedTimes
            .map { DailyTimeSlot(it.safeHour, it.safeMinute) }
            .distinctBy { it.minutesOfDay }
            .sorted()
            .take(12)
            .ifEmpty { defaultFor(type).fixedTimes }
        return copy(
            intervalMinutes = cleanInterval,
            startHour = startHour.coerceIn(0, 23),
            startMinute = startMinute.coerceIn(0, 59),
            endHour = endHour.coerceIn(0, 23),
            endMinute = endMinute.coerceIn(0, 59),
            fixedTimes = cleanSlots,
            repeatDaysCsv = cleanDays,
            snoozeMinutes = cleanSnooze,
            quickLogAmountMl = cleanMl,
            customTitle = customTitle.trim().take(80),
            customMessage = customMessage.trim().take(200)
        )
    }

    companion object {
        fun defaultFor(type: DrinkReminderType): DrinkReminderConfig = DrinkReminderConfig(type = type)
    }
}

data class PendingDrinkLog(
    val id: String,
    val type: DrinkReminderType,
    val amountMl: Long,
    val entryTime: String,
    val recordDate: String,
    val createdAtMillis: Long
)

data class DrinkReminderScheduleOutcome(
    val scheduled: Boolean,
    val exact: Boolean,
    val triggerAtMillis: Long,
    val message: String
)

/**
 * Pure Kotlin scheduling & formatting engine for custom Water & Milk reminders.
 * Handles hourly/custom repeat intervals, active daytime windows (night quiet hours),
 * fixed daily times, weekday filters, and human-readable summaries.
 */
object DrinkReminderEngine {
    val WATER_INTERVAL_PRESETS = listOf(30, 45, 60, 90, 120, 180)
    val MILK_INTERVAL_PRESETS = listOf(60, 120, 180, 240, 360, 480)
    val WATER_QUICK_LOG_PRESETS = listOf(150L, 200L, 250L, 350L, 500L, 750L)
    val MILK_QUICK_LOG_PRESETS = listOf(100L, 150L, 200L, 250L, 300L, 500L)

    fun parseRepeatDays(csv: String): Set<Int> {
        val parsed = csv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
        return parsed.ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }
    }

    fun encodeSlots(slots: List<DailyTimeSlot>): String =
        slots.distinctBy { it.minutesOfDay }.sorted().joinToString(",") { it.toStorageToken() }

    fun parseSlots(csv: String?): List<DailyTimeSlot> {
        if (csv.isNullOrBlank()) return emptyList()
        return csv.split(",")
            .mapNotNull { DailyTimeSlot.fromToken(it) }
            .distinctBy { it.minutesOfDay }
            .sorted()
    }

    /** Monday=1 .. Sunday=7 matching existing Bhindla alarm convention. */
    fun calendarDayToIso(dayOfWeek: Int): Int = when (dayOfWeek) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        else -> 7
    }

    fun isInsideActiveWindow(
        minuteOfDay: Int,
        startMin: Int,
        endMin: Int,
        windowEnabled: Boolean
    ): Boolean {
        if (!windowEnabled || startMin == endMin) return true
        return if (startMin < endMin) {
            minuteOfDay in startMin..endMin
        } else {
            // Midnight-spanning window (e.g. 20:00 -> 06:00)
            minuteOfDay >= startMin || minuteOfDay <= endMin
        }
    }

    /**
     * Computes the next valid trigger timestamp strictly after `nowMillis`.
     * Returns 0L when disabled.
     */
    fun computeNextTriggerMillis(
        rawConfig: DrinkReminderConfig,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val config = rawConfig.sanitized()
        if (!config.enabled) return 0L

        val days = config.repeatDaysSet()
        return when (config.mode) {
            DrinkReminderMode.FIXED_TIMES -> computeNextFixedSlotMillis(config, days, nowMillis)
            DrinkReminderMode.INTERVAL -> computeNextIntervalMillis(config, days, nowMillis)
        }
    }

    private fun computeNextIntervalMillis(
        config: DrinkReminderConfig,
        days: Set<Int>,
        nowMillis: Long
    ): Long {
        val intervalMs = config.intervalMinutes.coerceAtLeast(15) * 60_000L
        val startMin = config.startHour * 60 + config.startMinute
        val endMin = config.endHour * 60 + config.endMinute

        // Start searching from now + interval (rounded cleanly to the minute with :00 seconds)
        val candidate = Calendar.getInstance().apply {
            timeInMillis = nowMillis + intervalMs
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Guarantee at least 60s in the future so rounding never fires immediately
        if (candidate.timeInMillis <= nowMillis + 30_000L) {
            candidate.add(Calendar.MINUTE, 1)
        }

        // Fast-forward up to 14 days if outside active window or excluded weekday
        repeat(20) {
            val isoDay = calendarDayToIso(candidate.get(Calendar.DAY_OF_WEEK))
            val minuteOfDay = candidate.get(Calendar.HOUR_OF_DAY) * 60 + candidate.get(Calendar.MINUTE)
            val dayAllowed = isoDay in days
            val timeAllowed = isInsideActiveWindow(minuteOfDay, startMin, endMin, config.activeWindowEnabled)

            if (dayAllowed && timeAllowed) {
                return candidate.timeInMillis
            }

            if (!dayAllowed) {
                // Move to startHour:startMinute (or 00:00 if 24x7) of next day
                candidate.add(Calendar.DAY_OF_YEAR, 1)
                if (config.activeWindowEnabled) {
                    candidate.set(Calendar.HOUR_OF_DAY, config.startHour)
                    candidate.set(Calendar.MINUTE, config.startMinute)
                } else {
                    candidate.set(Calendar.HOUR_OF_DAY, 0)
                    candidate.set(Calendar.MINUTE, 0)
                }
                candidate.set(Calendar.SECOND, 0)
                candidate.set(Calendar.MILLISECOND, 0)
            } else {
                // Same day, outside active window
                if (startMin < endMin) {
                    if (minuteOfDay < startMin) {
                        candidate.set(Calendar.HOUR_OF_DAY, config.startHour)
                        candidate.set(Calendar.MINUTE, config.startMinute)
                    } else {
                        candidate.add(Calendar.DAY_OF_YEAR, 1)
                        candidate.set(Calendar.HOUR_OF_DAY, config.startHour)
                        candidate.set(Calendar.MINUTE, config.startMinute)
                    }
                } else {
                    // Midnight-spanning window: gap is between endMin..startMin
                    candidate.set(Calendar.HOUR_OF_DAY, config.startHour)
                    candidate.set(Calendar.MINUTE, config.startMinute)
                }
                candidate.set(Calendar.SECOND, 0)
                candidate.set(Calendar.MILLISECOND, 0)
            }
        }
        return nowMillis + intervalMs
    }

    private fun computeNextFixedSlotMillis(
        config: DrinkReminderConfig,
        days: Set<Int>,
        nowMillis: Long
    ): Long {
        val slots = config.fixedTimes.sorted()
        val base = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        for (dayOffset in 0..8) {
            val dayCal = Calendar.getInstance().apply {
                timeInMillis = base.timeInMillis
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val isoDay = calendarDayToIso(dayCal.get(Calendar.DAY_OF_WEEK))
            if (isoDay !in days) continue
            for (slot in slots) {
                val candidate = Calendar.getInstance().apply {
                    timeInMillis = dayCal.timeInMillis
                    set(Calendar.HOUR_OF_DAY, slot.safeHour)
                    set(Calendar.MINUTE, slot.safeMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (candidate.timeInMillis > nowMillis + 15_000L) {
                    return candidate.timeInMillis
                }
            }
        }
        return nowMillis + 24 * 60 * 60_000L
    }

    fun formatIntervalLabel(minutes: Int, isHindi: Boolean): String {
        val clean = minutes.coerceAtLeast(1)
        return when {
            clean % 60 == 0 -> {
                val hrs = clean / 60
                if (isHindi) "हर $hrs घंटे" else if (hrs == 1) "Every 1 hour" else "Every $hrs hours"
            }
            clean > 60 -> {
                val hrs = clean / 60
                val rem = clean % 60
                if (isHindi) "हर $hrs घं $rem मि" else "Every ${hrs}h ${rem}m"
            }
            else -> if (isHindi) "हर $clean मिनट" else "Every $clean min"
        }
    }

    fun formatCompactSummary(config: DrinkReminderConfig, isHindi: Boolean): String {
        if (!config.enabled) {
            return if (isHindi) "बंद है • सेट करने के लिए टैप करें" else "Off • Tap to set custom reminder"
        }
        val vibePart = if (config.vibrationEnabled) {
            if (isHindi) " • वाइब्रेशन ${config.vibrationStrength.labelHi}" else " • Vibrate (${config.vibrationStrength.labelEn})"
        } else {
            if (isHindi) " • बिना वाइब्रेशन" else " • Silent vibe"
        }
        val schedulePart = when (config.mode) {
            DrinkReminderMode.INTERVAL -> {
                val interval = formatIntervalLabel(config.intervalMinutes, isHindi)
                if (config.activeWindowEnabled) {
                    val start = DailyTimeSlot(config.startHour, config.startMinute).format12Hour()
                    val end = DailyTimeSlot(config.endHour, config.endMinute).format12Hour()
                    "$interval ($start–$end)"
                } else {
                    if (isHindi) "$interval (24×7)" else "$interval (24×7)"
                }
            }
            DrinkReminderMode.FIXED_TIMES -> {
                val preview = config.fixedTimes.take(3).joinToString(", ") { it.format12Hour() }
                val extra = if (config.fixedTimes.size > 3) " +${config.fixedTimes.size - 3}" else ""
                preview + extra
            }
        }
        return schedulePart + vibePart
    }

    fun formatNextTriggerLabel(triggerAtMillis: Long, nowMillis: Long = System.currentTimeMillis(), isHindi: Boolean = false): String {
        if (triggerAtMillis <= 0L) return if (isHindi) "सेट नहीं है" else "Not scheduled"
        val target = Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
        val today = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val tomorrow = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }
        val timeText = DailyTimeSlot(target.get(Calendar.HOUR_OF_DAY), target.get(Calendar.MINUTE)).format12Hour()
        val sameDay = target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
        val isTomorrow = target.get(Calendar.YEAR) == tomorrow.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == tomorrow.get(Calendar.DAY_OF_YEAR)

        val diffMin = ((triggerAtMillis - nowMillis) / 60_000L).coerceAtLeast(1L)
        val inLabel = when {
            diffMin < 60L -> if (isHindi) "$diffMin मिनट बाद" else "in ${diffMin}m"
            diffMin < 24 * 60L -> {
                val h = diffMin / 60L
                val m = diffMin % 60L
                if (m == 0L) {
                    if (isHindi) "$h घंटे बाद" else "in ${h}h"
                } else {
                    if (isHindi) "$h घं $m मि बाद" else "in ${h}h ${m}m"
                }
            }
            else -> ""
        }
        val dayLabel = when {
            sameDay -> if (isHindi) "आज $timeText" else "Today $timeText"
            isTomorrow -> if (isHindi) "कल $timeText" else "Tomorrow $timeText"
            else -> {
                val dayName = target.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.US) ?: ""
                "$dayName $timeText"
            }
        }
        return if (inLabel.isNotBlank()) "$dayLabel ($inLabel)" else dayLabel
    }

    fun formatDaysSummary(csv: String, isHindi: Boolean): String {
        val days = parseRepeatDays(csv)
        if (days.size == 7) return if (isHindi) "रोज़ाना" else "Every day"
        if (days == setOf(1, 2, 3, 4, 5)) return if (isHindi) "सोम–शुक्र" else "Weekdays"
        if (days == setOf(6, 7)) return if (isHindi) "शनि–रवि" else "Weekends"
        val labels = if (isHindi) listOf("सोम", "मंग", "बुध", "गुरु", "शुक्र", "शनि", "रवि")
        else listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        return days.sorted().joinToString(", ") { labels[(it - 1).coerceIn(0, 6)] }
    }
}
