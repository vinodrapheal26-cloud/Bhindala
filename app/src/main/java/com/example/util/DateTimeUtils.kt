package com.example.util

import android.content.Context
import android.net.Uri
import com.google.firebase.Timestamp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class DateRangeFilter(val key: String) {
    TODAY("today"),
    YESTERDAY("yesterday"),
    THIS_WEEK("week"),
    THIS_MONTH("month"),
    CUSTOM("custom")
}

object DateTimeUtils {
    private val dateFmt get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val time12Fmt get() = SimpleDateFormat("hh:mm a", Locale.US)
    private val time24Fmt get() = SimpleDateFormat("HH:mm", Locale.US)
    private val displayDateFmt get() = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())
    private val timestampDisplayFmt get() = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)

    fun todayDate(): String = dateFmt.format(Date())

    fun nowTime(): String = time12Fmt.format(Date()).uppercase(Locale.US)

    fun formatDateFromMillis(millis: Long): String = dateFmt.format(Date(millis))

    fun formatTimeFromMillis(millis: Long): String = time12Fmt.format(Date(millis)).uppercase(Locale.US)

    fun formattedTodayHeader(): String = displayDateFmt.format(Date())

    /**
     * Formats today's date as "dd/MM/yy • Day" (Hindi day name when isHindi is true, else English).
     */
    fun formattedHeroDateAndDay(isHindi: Boolean): String {
        val now = Date()
        val datePart = SimpleDateFormat("dd/MM/yy", Locale.US).format(now)
        val cal = Calendar.getInstance().apply { time = now }
        val dayName = if (isHindi) {
            when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SUNDAY -> "रविवार"
                Calendar.MONDAY -> "सोमवार"
                Calendar.TUESDAY -> "मंगलवार"
                Calendar.WEDNESDAY -> "बुधवार"
                Calendar.THURSDAY -> "गुरुवार"
                Calendar.FRIDAY -> "शुक्रवार"
                Calendar.SATURDAY -> "शनिवार"
                else -> ""
            }
        } else {
            SimpleDateFormat("EEE", Locale.ENGLISH).format(now)
        }
        return "$datePart • $dayName"
    }

    fun yesterdayDate(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return dateFmt.format(cal.time)
    }

    fun daysAgoDate(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        return dateFmt.format(cal.time)
    }

    fun addDays(dateStr: String, days: Int): String {
        return try {
            val d = dateFmt.parse(dateStr) ?: return todayDate()
            val cal = Calendar.getInstance().apply {
                time = d
                add(Calendar.DAY_OF_YEAR, days)
            }
            dateFmt.format(cal.time)
        } catch (_: Exception) {
            todayDate()
        }
    }

    fun daysBetween(startDate: String, endDate: String): Int {
        return try {
            val d1 = dateFmt.parse(startDate) ?: return 1
            val d2 = dateFmt.parse(endDate) ?: return 1
            val diffMs = d2.time - d1.time
            (diffMs / (1000L * 60 * 60 * 24)).toInt()
        } catch (_: Exception) {
            1
        }
    }

    fun currentDayOfWeekOneToSeven(): Int {
        // Mon=1 .. Sun=7
        val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        return when (dow) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }

    fun calculateSleepMinutes(bedTime: String, wakeTime: String): Long {
        val bed = parseTimeMinutes(bedTime) ?: return 480L
        val wake = parseTimeMinutes(wakeTime) ?: return 480L
        val diff = if (wake >= bed) wake - bed else (24 * 60 - bed) + wake
        return diff.toLong().coerceIn(0L, 1440L)
    }

    fun formatDurationMinutes(minutes: Long): String {
        val h = minutes / 60
        val m = minutes % 60
        return "${h}h ${m}m"
    }

    fun formatMlAndLitres(ml: Long): String {
        val litres = ml / 1000.0
        return String.format(Locale.US, "%d ml (%.2f L)", ml, litres)
    }

    fun formatHourMinute(hour: Int, minute: Int): String {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val period = if (safeHour >= 12) "PM" else "AM"
        val h12 = when {
            safeHour == 0 -> 12
            safeHour > 12 -> safeHour - 12
            else -> safeHour
        }
        return String.format(Locale.US, "%02d:%02d %s", h12, safeMinute, period)
    }

    fun from24Hour(hour24: Int, minute: Int): Triple<Int, Int, Boolean> {
        val safeH = hour24.coerceIn(0, 23)
        val safeM = minute.coerceIn(0, 59)
        val isPm = safeH >= 12
        val h12 = when {
            safeH == 0 -> 12
            safeH > 12 -> safeH - 12
            else -> safeH
        }
        return Triple(h12, safeM, isPm)
    }

    fun to24Hour(hour12: Int, minute: Int, isPm: Boolean): Pair<Int, Int> {
        val safeH12 = hour12.coerceIn(1, 12)
        val safeM = minute.coerceIn(0, 59)
        val h24 = when {
            !isPm && safeH12 == 12 -> 0
            isPm && safeH12 == 12 -> 12
            isPm -> safeH12 + 12
            else -> safeH12
        }
        return h24 to safeM
    }

    fun to12HourString(hour12: Int, minute: Int, isPm: Boolean): String {
        val safeH12 = hour12.coerceIn(1, 12)
        val safeM = minute.coerceIn(0, 59)
        return String.format(Locale.US, "%02d:%02d %s", safeH12, safeM, if (isPm) "PM" else "AM")
    }

    fun to24HourString(hour12: Int, minute: Int, isPm: Boolean): String {
        val (h24, m) = to24Hour(hour12, minute, isPm)
        return String.format(Locale.US, "%02d:%02d", h24, m)
    }

    /**
     * Parses both 24-hour ("22:30", "06:00") and 12-hour ("06:00 AM", "10:30 PM", "6:05pm") strings
     * into minutes since midnight (0..1439).
     */
    fun parseTimeMinutes(raw: String): Int? {
        val cleaned = raw.trim().uppercase(Locale.US)
        if (cleaned.isBlank()) return null
        val isAm = cleaned.endsWith("AM")
        val isPm = cleaned.endsWith("PM")
        val timePart = when {
            isAm -> cleaned.removeSuffix("AM").trim()
            isPm -> cleaned.removeSuffix("PM").trim()
            else -> cleaned
        }
        val parts = timePart.split(":")
        if (parts.size != 2) return null
        val rawH = parts[0].trim().toIntOrNull() ?: return null
        val m = parts[1].trim().toIntOrNull() ?: return null
        if (m !in 0..59) return null
        val h24 = if (isAm || isPm) {
            if (rawH !in 1..12) return null
            to24Hour(rawH, m, isPm).first
        } else {
            if (rawH !in 0..23) return null
            rawH
        }
        return h24 * 60 + m
    }

    /**
     * Formats any stored time string ("22:30", "6:5", "06:00 AM") into clean 12-hour "06:00 AM" format.
     */
    fun formatTo12Hour(raw: String): String {
        if (raw.isBlank()) return ""
        val totalMin = parseTimeMinutes(raw) ?: return raw
        return formatHourMinute(totalMin / 60, totalMin % 60)
    }

    fun isTimePassedToday(recordDate: String, hhmm: String): Boolean {
        val today = todayDate()
        if (recordDate < today) return true
        if (recordDate > today) return false
        val targetMin = parseTimeMinutes(hhmm) ?: return false
        val nowMin = parseTimeMinutes(time24Fmt.format(Date())) ?: return false
        return nowMin > targetMin
    }

    fun matchesDateRange(recordDate: String, filter: DateRangeFilter, customDate: String): Boolean {
        val today = todayDate()
        return when (filter) {
            DateRangeFilter.TODAY -> recordDate == today
            DateRangeFilter.YESTERDAY -> recordDate == yesterdayDate()
            DateRangeFilter.THIS_WEEK -> recordDate >= daysAgoDate(6) && recordDate <= today
            DateRangeFilter.THIS_MONTH -> recordDate.length >= 7 && recordDate.substring(0, 7) == today.substring(0, 7)
            DateRangeFilter.CUSTOM -> recordDate == customDate
        }
    }

    fun formatTimestamp(ts: Timestamp?): String {
        val date = ts?.toDate() ?: return ""
        return timestampDisplayFmt.format(date)
    }

    fun lastNDates(n: Int): List<String> {
        return (n - 1 downTo 0).map { daysAgoDate(it) }
    }

    fun shortDayLabel(dateStr: String): String {
        return try {
            val d = dateFmt.parse(dateStr) ?: return dateStr.takeLast(2)
            SimpleDateFormat("EEE", Locale.getDefault()).format(d).take(3)
        } catch (_: Exception) {
            dateStr.takeLast(2)
        }
    }

    fun copyPickedPhotoToInternal(context: Context, uri: Uri, prefix: String): String? {
        return try {
            val dir = File(context.filesDir, "photos").apply { mkdirs() }
            val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun stableRequestCode(id: String): Int = abs(id.hashCode() and 0x7FFFFFFF)
}
