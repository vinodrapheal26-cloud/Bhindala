package com.example.data.local

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class TrackedHabit(
    val id: String,
    val title: String,
    val kind: HabitKind = HabitKind.BUILD,
    val active: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class GoalPlanningSettings(
    val autoCarryForwardEnabled: Boolean = false,
    val autoCompleteTaskFromSchedule: Boolean = false,
    val taskRemindersEnabled: Boolean = true,
    val scheduleRemindersEnabled: Boolean = true,
    val goalDeadlineRemindersEnabled: Boolean = true,
    val overdueAlertsEnabled: Boolean = true,
    val dailyPlanningReminderEnabled: Boolean = false,
    val dailyPlanningReminderHour: Int = 8,
    val dailyPlanningReminderMinute: Int = 0,
    val friendActivityAlertsEnabled: Boolean = true,
    val commonScheduleAlertsEnabled: Boolean = true,
    val commonTaskAlertsEnabled: Boolean = true,
    val weeklyProgressSummaryEnabled: Boolean = false,
    val lastAutoCarryForwardDate: String = "",
    val lastOverdueNotifiedDate: String = "",
    val weekStartDay: Int = 7 // 1=Mon .. 7=Sun (default Sunday)
)

object GoalPlanningPrefs {
    private fun prefs(context: Context, userId: String) =
        context.applicationContext.getSharedPreferences(
            "bhindla_goal_planning_${userId.ifBlank { "default" }}",
            Context.MODE_PRIVATE
        )

    fun load(context: Context, userId: String): GoalPlanningSettings {
        val p = prefs(context, userId)
        return GoalPlanningSettings(
            autoCarryForwardEnabled = p.getBoolean("auto_carry_forward", false),
            autoCompleteTaskFromSchedule = p.getBoolean("auto_complete_task_from_schedule", false),
            taskRemindersEnabled = p.getBoolean("task_reminders", true),
            scheduleRemindersEnabled = p.getBoolean("schedule_reminders", true),
            goalDeadlineRemindersEnabled = p.getBoolean("goal_deadline_reminders", true),
            overdueAlertsEnabled = p.getBoolean("overdue_alerts", true),
            dailyPlanningReminderEnabled = p.getBoolean("daily_planning_reminder", false),
            dailyPlanningReminderHour = p.getInt("daily_planning_hour", 8).coerceIn(0, 23),
            dailyPlanningReminderMinute = p.getInt("daily_planning_minute", 0).coerceIn(0, 59),
            friendActivityAlertsEnabled = p.getBoolean("friend_activity_alerts", true),
            commonScheduleAlertsEnabled = p.getBoolean("common_schedule_alerts", true),
            commonTaskAlertsEnabled = p.getBoolean("common_task_alerts", true),
            weeklyProgressSummaryEnabled = p.getBoolean("weekly_progress_summary", false),
            lastAutoCarryForwardDate = p.getString("last_auto_cf_date", "") ?: "",
            lastOverdueNotifiedDate = p.getString("last_overdue_notif_date", "") ?: "",
            weekStartDay = p.getInt("week_start_day", 7).coerceIn(1, 7)
        )
    }

    fun save(context: Context, userId: String, settings: GoalPlanningSettings) {
        prefs(context, userId).edit()
            .putBoolean("auto_carry_forward", settings.autoCarryForwardEnabled)
            .putBoolean("auto_complete_task_from_schedule", settings.autoCompleteTaskFromSchedule)
            .putBoolean("task_reminders", settings.taskRemindersEnabled)
            .putBoolean("schedule_reminders", settings.scheduleRemindersEnabled)
            .putBoolean("goal_deadline_reminders", settings.goalDeadlineRemindersEnabled)
            .putBoolean("overdue_alerts", settings.overdueAlertsEnabled)
            .putBoolean("daily_planning_reminder", settings.dailyPlanningReminderEnabled)
            .putInt("daily_planning_hour", settings.dailyPlanningReminderHour.coerceIn(0, 23))
            .putInt("daily_planning_minute", settings.dailyPlanningReminderMinute.coerceIn(0, 59))
            .putBoolean("friend_activity_alerts", settings.friendActivityAlertsEnabled)
            .putBoolean("common_schedule_alerts", settings.commonScheduleAlertsEnabled)
            .putBoolean("common_task_alerts", settings.commonTaskAlertsEnabled)
            .putBoolean("weekly_progress_summary", settings.weeklyProgressSummaryEnabled)
            .putString("last_auto_cf_date", settings.lastAutoCarryForwardDate)
            .putString("last_overdue_notif_date", settings.lastOverdueNotifiedDate)
            .putInt("week_start_day", settings.weekStartDay.coerceIn(1, 7))
            .apply()
    }

    private fun habitPrefs(context: Context, userId: String) =
        context.applicationContext.getSharedPreferences(
            "bhindla_habit_kinds_${userId.ifBlank { "default" }}",
            Context.MODE_PRIVATE
        )

    private fun titleKey(title: String): String =
        "t_" + title.trim().lowercase().replace(Regex("\\s+"), "_")

    fun saveHabitKind(
        context: Context,
        userId: String,
        scheduleId: String?,
        title: String,
        kind: HabitKind
    ) {
        val editor = habitPrefs(context, userId).edit()
        if (!scheduleId.isNullOrBlank()) {
            editor.putString("id_$scheduleId", kind.name)
        }
        if (title.isNotBlank()) {
            editor.putString(titleKey(title), kind.name)
        }
        editor.apply()
    }

    fun getHabitKind(
        context: Context,
        userId: String,
        scheduleId: String,
        title: String
    ): HabitKind {
        val p = habitPrefs(context, userId)
        val rawById = if (scheduleId.isNotBlank()) p.getString("id_$scheduleId", null) else null
        val rawByTitle = if (title.isNotBlank()) p.getString(titleKey(title), null) else null
        return HabitKind.fromRaw(rawById ?: rawByTitle)
    }

    fun loadAllHabitKinds(context: Context, userId: String): Map<String, HabitKind> {
        val all = habitPrefs(context, userId).all
        return buildMap {
            all.forEach { (k, v) ->
                val raw = v as? String ?: return@forEach
                put(k, HabitKind.fromRaw(raw))
            }
        }
    }

    fun resolveHabitKind(
        map: Map<String, HabitKind>,
        scheduleId: String,
        title: String
    ): HabitKind {
        map["id_$scheduleId"]?.let { return it }
        if (title.isNotBlank()) {
            map[titleKey(title)]?.let { return it }
        }
        return HabitKind.fromTitleHeuristic(title)
    }

    // --- Timeless Habits (managed in Settings, shown in Schedule without time, Tick/Cross only) ---

    private fun trackedHabitsPrefs(context: Context, userId: String) =
        context.applicationContext.getSharedPreferences(
            "bhindla_tracked_habits_${userId.ifBlank { "default" }}",
            Context.MODE_PRIVATE
        )

    fun trackedHabitMarkKey(habitId: String, dateIso: String): String = "${habitId}_$dateIso"

    fun loadTrackedHabits(context: Context, userId: String): List<TrackedHabit> {
        val raw = trackedHabitsPrefs(context, userId).getString("habits_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val title = obj.optString("title").trim()
                    if (id.isNotEmpty() && title.isNotEmpty()) {
                        add(
                            TrackedHabit(
                                id = id,
                                title = title,
                                kind = HabitKind.fromRaw(obj.optString("kind")),
                                active = obj.optBoolean("active", true),
                                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveTrackedHabits(context: Context, userId: String, habits: List<TrackedHabit>) {
        val arr = JSONArray()
        habits.forEach { h ->
            arr.put(
                JSONObject()
                    .put("id", h.id)
                    .put("title", h.title.trim())
                    .put("kind", h.kind.name)
                    .put("active", h.active)
                    .put("createdAtMillis", h.createdAtMillis)
            )
        }
        trackedHabitsPrefs(context, userId).edit()
            .putString("habits_json", arr.toString())
            .apply()
    }

    fun loadTrackedHabitMarks(context: Context, userId: String): Map<String, String> {
        val raw = trackedHabitsPrefs(context, userId).getString("marks_json", null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k)
                    if (v == "COMPLETED" || v == "NOT_COMPLETED") {
                        put(k, v)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveTrackedHabitMarks(context: Context, userId: String, marks: Map<String, String>) {
        val obj = JSONObject()
        marks.forEach { (k, v) ->
            if (v == "COMPLETED" || v == "NOT_COMPLETED") {
                obj.put(k, v)
            }
        }
        trackedHabitsPrefs(context, userId).edit()
            .putString("marks_json", obj.toString())
            .apply()
    }
}

enum class HabitKind(
    val labelEn: String,
    val badgeEn: String,
    val doneLabel: String,
    val missLabel: String,
    val shortHint: String
) {
    ROUTINE(
        labelEn = "Routine",
        badgeEn = "Routine",
        doneLabel = "Done",
        missLabel = "Miss",
        shortHint = "Regular time-slot activity"
    ),
    BUILD(
        labelEn = "Build Habit",
        badgeEn = "Build",
        doneLabel = "Done",
        missLabel = "Miss",
        shortHint = "Good habit to build (✓ = Done today, ✕ = Missed)"
    ),
    QUIT(
        labelEn = "Quit Habit",
        badgeEn = "Quit",
        doneLabel = "Avoided",
        missLabel = "Slipped",
        shortHint = "Habit to quit (✓ = Didn't do it today, ✕ = Slipped today)"
    );

    companion object {
        fun fromRaw(raw: String?): HabitKind =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ROUTINE

        fun fromTitleHeuristic(title: String): HabitKind {
            val lower = title.trim().lowercase()
            return if (
                lower.startsWith("no ") ||
                lower.startsWith("avoid ") ||
                lower.startsWith("quit ") ||
                lower.contains("no fast food") ||
                lower.contains("no anger") ||
                lower.contains("gussa nhi") ||
                lower.contains("gussa nahi") ||
                lower.contains("chhor") ||
                lower.contains("junk food")
            ) {
                QUIT
            } else {
                ROUTINE
            }
        }
    }
}

