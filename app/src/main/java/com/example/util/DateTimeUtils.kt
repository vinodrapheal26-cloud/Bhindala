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
    private val timeFmt get() = SimpleDateFormat("HH:mm", Locale.US)
    private val displayDateFmt get() = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())
    private val timestampDisplayFmt get() = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

    fun todayDate(): String = dateFmt.format(Date())

    fun nowTime(): String = timeFmt.format(Date())

    fun formatDateFromMillis(millis: Long): String = dateFmt.format(Date(millis))

    fun formatTimeFromMillis(millis: Long): String = timeFmt.format(Date(millis))

    fun formattedTodayHeader(): String = displayDateFmt.format(Date())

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
        return if (ml >= 1000) {
            String.format(Locale.US, "%d ml (%.2f L)", ml, litres)
        } else {
            String.format(Locale.US, "%d ml (%.2f L)", ml, litres)
        }
    }

    fun formatHourMinute(hour: Int, minute: Int): String {
        val period = if (hour >= 12) "PM" else "AM"
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format(Locale.US, "%02d:%02d %s", h12, minute, period)
    }

    fun parseTimeMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun isTimePassedToday(recordDate: String, hhmm: String): Boolean {
        val today = todayDate()
        if (recordDate < today) return true
        if (recordDate > today) return false
        val targetMin = parseTimeMinutes(hhmm) ?: return false
        val nowMin = parseTimeMinutes(nowTime()) ?: return false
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
