package com.example.alarm

import android.content.Context
import com.example.util.DateTimeUtils
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Persists custom Water & Milk reminder settings per user in SharedPreferences so
 * BroadcastReceivers and BootReceiver can read/reschedule instantaneously even when the app is closed.
 * Also maintains a lightweight queue of drinks logged directly from notification action buttons.
 */
object DrinkReminderPrefs {
    private const val META_PREFS = "bhindla_drink_reminders_meta"
    private const val KEY_ACTIVE_USER = "active_user_id"
    private const val KEY_PENDING_LOGS = "pending_drink_logs_json"

    private fun metaPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)

    private fun userPrefs(context: Context, userId: String) =
        context.applicationContext.getSharedPreferences(
            "bhindla_drink_reminders_${userId.ifBlank { "default" }}",
            Context.MODE_PRIVATE
        )

    fun setActiveUserId(context: Context, userId: String) {
        if (userId.isBlank()) return
        metaPrefs(context).edit().putString(KEY_ACTIVE_USER, userId).apply()
    }

    fun getActiveUserId(context: Context): String =
        metaPrefs(context).getString(KEY_ACTIVE_USER, "default").orEmpty().ifBlank { "default" }

    fun load(context: Context, userId: String, type: DrinkReminderType): DrinkReminderConfig {
        val p = userPrefs(context, userId)
        val prefix = type.key
        val defaults = DrinkReminderConfig.defaultFor(type)
        val storedSlots = DrinkReminderEngine.parseSlots(p.getString("${prefix}_fixed_times", null))
        return DrinkReminderConfig(
            type = type,
            enabled = p.getBoolean("${prefix}_enabled", defaults.enabled),
            mode = DrinkReminderMode.fromKey(p.getString("${prefix}_mode", defaults.mode.key)),
            intervalMinutes = p.getInt("${prefix}_interval_min", defaults.intervalMinutes),
            activeWindowEnabled = p.getBoolean("${prefix}_window_enabled", defaults.activeWindowEnabled),
            startHour = p.getInt("${prefix}_start_hour", defaults.startHour),
            startMinute = p.getInt("${prefix}_start_minute", defaults.startMinute),
            endHour = p.getInt("${prefix}_end_hour", defaults.endHour),
            endMinute = p.getInt("${prefix}_end_minute", defaults.endMinute),
            fixedTimes = storedSlots.ifEmpty { defaults.fixedTimes },
            repeatDaysCsv = p.getString("${prefix}_days_csv", defaults.repeatDaysCsv) ?: defaults.repeatDaysCsv,
            vibrationStrength = VibrationStrength.fromKey(p.getString("${prefix}_vibe_strength", defaults.vibrationStrength.key)),
            soundEnabled = p.getBoolean("${prefix}_sound_enabled", defaults.soundEnabled),
            snoozeMinutes = p.getInt("${prefix}_snooze_min", defaults.snoozeMinutes),
            quickLogAmountMl = p.getLong("${prefix}_quick_log_ml", defaults.quickLogAmountMl),
            customTitle = p.getString("${prefix}_title", "") ?: "",
            customMessage = p.getString("${prefix}_message", "") ?: "",
            nextTriggerAtMillis = p.getLong("${prefix}_next_trigger_ms", 0L),
            lastTriggeredAtMillis = p.getLong("${prefix}_last_trigger_ms", 0L)
        ).sanitized()
    }

    fun save(context: Context, userId: String, rawConfig: DrinkReminderConfig): DrinkReminderConfig {
        val config = rawConfig.sanitized()
        val prefix = config.type.key
        setActiveUserId(context, userId)
        userPrefs(context, userId).edit()
            .putBoolean("${prefix}_enabled", config.enabled)
            .putString("${prefix}_mode", config.mode.key)
            .putInt("${prefix}_interval_min", config.intervalMinutes)
            .putBoolean("${prefix}_window_enabled", config.activeWindowEnabled)
            .putInt("${prefix}_start_hour", config.startHour)
            .putInt("${prefix}_start_minute", config.startMinute)
            .putInt("${prefix}_end_hour", config.endHour)
            .putInt("${prefix}_end_minute", config.endMinute)
            .putString("${prefix}_fixed_times", DrinkReminderEngine.encodeSlots(config.fixedTimes))
            .putString("${prefix}_days_csv", config.repeatDaysCsv)
            .putString("${prefix}_vibe_strength", config.vibrationStrength.key)
            .putBoolean("${prefix}_sound_enabled", config.soundEnabled)
            .putInt("${prefix}_snooze_min", config.snoozeMinutes)
            .putLong("${prefix}_quick_log_ml", config.quickLogAmountMl)
            .putString("${prefix}_title", config.customTitle)
            .putString("${prefix}_message", config.customMessage)
            .putLong("${prefix}_next_trigger_ms", config.nextTriggerAtMillis)
            .putLong("${prefix}_last_trigger_ms", config.lastTriggeredAtMillis)
            .apply()
        return config
    }

    fun updateTimestamps(
        context: Context,
        userId: String,
        type: DrinkReminderType,
        nextTriggerAtMillis: Long? = null,
        lastTriggeredAtMillis: Long? = null
    ) {
        val prefix = type.key
        val editor = userPrefs(context, userId).edit()
        if (nextTriggerAtMillis != null) editor.putLong("${prefix}_next_trigger_ms", nextTriggerAtMillis)
        if (lastTriggeredAtMillis != null) editor.putLong("${prefix}_last_trigger_ms", lastTriggeredAtMillis)
        editor.apply()
    }

    fun enqueuePendingLog(
        context: Context,
        type: DrinkReminderType,
        amountMl: Long
    ): PendingDrinkLog {
        val item = PendingDrinkLog(
            id = UUID.randomUUID().toString(),
            type = type,
            amountMl = amountMl.coerceIn(50L, 2000L),
            entryTime = DateTimeUtils.nowTime(),
            recordDate = DateTimeUtils.todayDate(),
            createdAtMillis = System.currentTimeMillis()
        )
        val current = readPendingLogs(context).toMutableList()
        current.add(item)
        writePendingLogs(context, current.takeLast(50))
        return item
    }

    fun readPendingLogs(context: Context): List<PendingDrinkLog> {
        val raw = metaPrefs(context).getString(KEY_PENDING_LOGS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        PendingDrinkLog(
                            id = obj.optString("id"),
                            type = DrinkReminderType.fromKey(obj.optString("type")),
                            amountMl = obj.optLong("amountMl", 250L).coerceIn(50L, 2000L),
                            entryTime = obj.optString("entryTime", DateTimeUtils.nowTime()),
                            recordDate = obj.optString("recordDate", DateTimeUtils.todayDate()),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun drainPendingLogs(context: Context): List<PendingDrinkLog> {
        val items = readPendingLogs(context)
        if (items.isNotEmpty()) {
            metaPrefs(context).edit().remove(KEY_PENDING_LOGS).apply()
        }
        return items
    }

    private fun writePendingLogs(context: Context, items: List<PendingDrinkLog>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("type", item.type.key)
                    put("amountMl", item.amountMl)
                    put("entryTime", item.entryTime)
                    put("recordDate", item.recordDate)
                    put("createdAtMillis", item.createdAtMillis)
                }
            )
        }
        metaPrefs(context).edit().putString(KEY_PENDING_LOGS, arr.toString()).apply()
    }
}
