package com.example.data.local

import android.content.Context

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
}
