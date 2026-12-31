package com.example.util

import com.example.data.local.GoalSubtaskEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.RoutineVersionEntity
import com.example.data.model.DailySchedule
import com.example.data.model.MonthlyGoal
import com.example.data.model.TaskItem
import com.example.data.model.WeeklyGoal
import java.util.Calendar
import java.util.Locale

enum class HabitCellState(val raw: String, val symbol: String, val labelEn: String, val labelHi: String) {
    NOT_MARKED("NOT_MARKED", "–", "Not Marked", "चिह्नित नहीं"),
    COMPLETED("COMPLETED", "✓", "Completed", "पूर्ण"),
    NOT_COMPLETED("NOT_COMPLETED", "✕", "Not Completed", "अपूर्ण");

    fun next(): HabitCellState = when (this) {
        NOT_MARKED -> COMPLETED
        COMPLETED -> NOT_COMPLETED
        NOT_COMPLETED -> NOT_MARKED
    }

    companion object {
        fun fromRaw(raw: String?): HabitCellState = when (raw?.trim()?.uppercase(Locale.US)) {
            "COMPLETED", "DONE" -> COMPLETED
            "NOT_COMPLETED", "MISSED", "SKIPPED" -> NOT_COMPLETED
            else -> NOT_MARKED
        }
    }
}

enum class RoutineChangeEffectiveMode(val labelEn: String, val labelHi: String) {
    FROM_TODAY("Apply changes from today", "आज से लागू करें"),
    FROM_SELECTED_DATE("Apply changes from selected date", "चुनी गई तारीख से लागू करें"),
    FROM_NEXT_MONTH("Apply changes from next month", "अगले महीने से लागू करें")
}

enum class SmartCalendarFilter(val labelEn: String, val labelHi: String) {
    ALL("All", "सभी"),
    SCHEDULE("Schedule", "शेड्यूल"),
    TODO("To-Do", "टू-डू"),
    COMPLETED("Completed", "पूर्ण"),
    PENDING("Pending", "बाकी")
}

data class EffectiveRoutine(
    val scheduleId: String,
    val title: String,
    val startTime: String,
    val endTime: String,
    val repeatDays: List<Long>,
    val active: Boolean,
    val versionId: String?,
    val effectiveFromDate: String
)

data class HabitMonthStats(
    val scheduleId: String,
    val title: String,
    val startTime: String,
    val endTime: String,
    val completedDays: Int,
    val missedDays: Int,
    val unmarkedDays: Int,
    val totalTrackedDays: Int,
    val completionPercent: Int,
    val cellStatesByDate: Map<String, HabitCellState>,
    val activeByDate: Map<String, Boolean>,
    val isCurrentlyActive: Boolean
)

data class OverallHabitProgress(
    val totalCompleted: Int,
    val totalMissed: Int,
    val totalUnmarked: Int,
    val totalSlots: Int,
    val completionPercent: Int,
    val activeRoutineCount: Int
)

data class SmartTodoSections(
    val todayTasks: List<TaskItem>,
    val upcomingTasks: List<TaskItem>,
    val dateRangeTasks: List<TaskItem>,
    val completedTasks: List<TaskItem>,
    val overdueTasks: List<TaskItem>,
    val allTasks: List<TaskItem>
)

data class GoalSubtaskProgress(
    val completedCount: Int,
    val totalCount: Int,
    val progressPercent: Int,
    val allCompleted: Boolean
)

data class SmartCalendarDayItem(
    val dateIso: String,
    val dayOfMonth: Int,
    val inMonth: Boolean,
    val schedules: List<DailySchedule>,
    val habitStatesByScheduleId: Map<String, HabitCellState>,
    val tasks: List<TaskItem>,
    val monthlyGoals: List<MonthlyGoal>,
    val weeklyGoals: List<WeeklyGoal>,
    val hasBlueSchedule: Boolean,
    val hasGreenCompleted: Boolean,
    val hasOrangePending: Boolean,
    val hasPurpleGoal: Boolean,
    val hasRedOverdue: Boolean
)

object SmartPlannerEngine {
    // Unified Smart Calendar color tokens (used consistently in legend, dots, and day cards)
    const val COLOR_SCHEDULE_BLUE: Long = 0xFF2563EB
    const val COLOR_COMPLETED_GREEN: Long = 0xFF16A34A
    const val COLOR_PENDING_ORANGE: Long = 0xFFEA580C
    const val COLOR_GOAL_PURPLE: Long = 0xFF7C3AED
    const val COLOR_OVERDUE_RED: Long = 0xFFDC2626

    fun daysInMonth(year: Int, month: Int): Int {
        val safeMonth = month.coerceIn(1, 12)
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, safeMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun monthDates(year: Int, month: Int): List<String> {
        val safeMonth = month.coerceIn(1, 12)
        val count = daysInMonth(year, safeMonth)
        return (1..count).map { day ->
            String.format(Locale.US, "%04d-%02d-%02d", year, safeMonth, day)
        }
    }

    fun dayOfWeekOneToSeven(dateIso: String): Int {
        val parts = dateIso.split("-")
        if (parts.size != 3) return 1
        val y = parts[0].toIntOrNull() ?: return 1
        val m = parts[1].toIntOrNull() ?: return 1
        val d = parts[2].toIntOrNull() ?: return 1
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, (m - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, d.coerceIn(1, 31))
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    fun weekdayInitialForIso(dateIso: String): String {
        return when (dayOfWeekOneToSeven(dateIso)) {
            1 -> "M"
            2 -> "T"
            3 -> "W"
            4 -> "T"
            5 -> "F"
            6 -> "S"
            7 -> "S"
            else -> ""
        }
    }

    fun computeEffectiveDateForChange(
        mode: RoutineChangeEffectiveMode,
        todayIso: String,
        selectedDateIso: String,
        currentYear: Int,
        currentMonth: Int
    ): String {
        return when (mode) {
            RoutineChangeEffectiveMode.FROM_TODAY -> todayIso
            RoutineChangeEffectiveMode.FROM_SELECTED_DATE ->
                if (GoalPlanningEngine.isValidIsoDate(selectedDateIso)) selectedDateIso else todayIso
            RoutineChangeEffectiveMode.FROM_NEXT_MONTH -> {
                val (ny, nm) = GoalPlanningEngine.shiftMonth(currentYear, currentMonth, 1)
                String.format(Locale.US, "%04d-%02d-01", ny, nm)
            }
        }
    }

    fun repeatDaysFromCsv(csv: String): List<Long> {
        if (csv.isBlank()) return emptyList()
        return csv.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it in 1L..7L }
            .distinct()
            .sorted()
    }

    fun repeatDaysToCsv(days: List<Long>): String {
        return days.filter { it in 1L..7L }.distinct().sorted().joinToString(",")
    }

    /**
     * Resolves the effective routine definition on a specific [dateIso], preserving past versions.
     * Picks the version with the greatest effectiveFromDate <= dateIso (tie-breaking on latest createdAtMillis).
     */
    fun resolveEffectiveRoutine(
        base: DailySchedule,
        versions: List<RoutineVersionEntity>,
        dateIso: String
    ): EffectiveRoutine {
        val matchingVersions = versions
            .filter { it.scheduleId == base.id }
            .sortedWith(compareBy<RoutineVersionEntity> { it.effectiveFromDate }.thenBy { it.createdAtMillis })

        val effectiveVersion = matchingVersions.lastOrNull { it.effectiveFromDate <= dateIso }
        return if (effectiveVersion != null) {
            EffectiveRoutine(
                scheduleId = base.id,
                title = effectiveVersion.title.ifBlank { base.title },
                startTime = effectiveVersion.startTime.ifBlank { base.startTime },
                endTime = effectiveVersion.endTime.ifBlank { base.endTime },
                repeatDays = if (effectiveVersion.repeatDaysCsv.isNotBlank()) {
                    repeatDaysFromCsv(effectiveVersion.repeatDaysCsv)
                } else base.repeatDays,
                active = effectiveVersion.active,
                versionId = effectiveVersion.id,
                effectiveFromDate = effectiveVersion.effectiveFromDate
            )
        } else {
            EffectiveRoutine(
                scheduleId = base.id,
                title = base.title,
                startTime = base.startTime,
                endTime = base.endTime,
                repeatDays = base.repeatDays,
                active = true,
                versionId = null,
                effectiveFromDate = base.recordDate
            )
        }
    }

    /**
     * Checks whether a routine is scheduled to be tracked on [dateIso] based on repeat days and active flag.
     * If repeatDays is empty, a routine in the monthly habit tracker is treated as applicable only on its recordDate
     * OR every day from startDate onwards when it's explicitly created as a daily habit.
     */
    fun isRoutineApplicableOnDate(
        base: DailySchedule,
        effective: EffectiveRoutine,
        dateIso: String
    ): Boolean {
        if (!effective.active) return false
        val startDate = base.recordDate.takeIf { GoalPlanningEngine.isValidIsoDate(it) }
        // If there are historical logs before startDate or versions, allow viewing; otherwise respect repeat days
        val dow = dayOfWeekOneToSeven(dateIso).toLong()
        return if (effective.repeatDays.isNotEmpty()) {
            effective.repeatDays.contains(dow) && (startDate == null || dateIso >= startDate)
        } else {
            // One-time routine without repeatDays applies on its own recordDate
            startDate == null || dateIso == startDate
        }
    }

    /**
     * Computes monthly habit-tracker row stats for one routine.
     * Strictly NEVER auto-marks any unmarked date as completed.
     */
    fun computeMonthlyHabitStats(
        schedule: DailySchedule,
        versions: List<RoutineVersionEntity>,
        logsForOwner: List<HabitLogEntity>,
        year: Int,
        month: Int,
        referenceDateIso: String = DateTimeUtils.todayDate()
    ): HabitMonthStats {
        val dates = monthDates(year, month)
        val logsMap = logsForOwner
            .filter { it.scheduleId == schedule.id }
            .associateBy { it.dateIso }

        var completed = 0
        var missed = 0
        var unmarked = 0
        val cellStates = LinkedHashMap<String, HabitCellState>(dates.size)
        val activeMap = LinkedHashMap<String, Boolean>(dates.size)

        for (d in dates) {
            val eff = resolveEffectiveRoutine(schedule, versions, d)
            val explicit = logsMap[d]?.let { HabitCellState.fromRaw(it.status) }
            val state = explicit ?: HabitCellState.NOT_MARKED
            cellStates[d] = state
            activeMap[d] = eff.active
            when (state) {
                HabitCellState.COMPLETED -> completed++
                HabitCellState.NOT_COMPLETED -> missed++
                HabitCellState.NOT_MARKED -> unmarked++
            }
        }

        val totalTracked = dates.size
        val pct = if (totalTracked > 0) ((completed * 100.0) / totalTracked).toInt().coerceIn(0, 100) else 0
        val refEff = resolveEffectiveRoutine(schedule, versions, referenceDateIso)

        return HabitMonthStats(
            scheduleId = schedule.id,
            title = refEff.title,
            startTime = refEff.startTime,
            endTime = refEff.endTime,
            completedDays = completed,
            missedDays = missed,
            unmarkedDays = unmarked,
            totalTrackedDays = totalTracked,
            completionPercent = pct,
            cellStatesByDate = cellStates,
            activeByDate = activeMap,
            isCurrentlyActive = refEff.active
        )
    }

    fun computeOverallMonthHabitProgress(statsList: List<HabitMonthStats>): OverallHabitProgress {
        if (statsList.isEmpty()) {
            return OverallHabitProgress(0, 0, 0, 0, 0, 0)
        }
        val completed = statsList.sumOf { it.completedDays }
        val missed = statsList.sumOf { it.missedDays }
        val unmarked = statsList.sumOf { it.unmarkedDays }
        val total = completed + missed + unmarked
        val pct = if (total > 0) ((completed * 100.0) / total).toInt().coerceIn(0, 100) else 0
        return OverallHabitProgress(
            totalCompleted = completed,
            totalMissed = missed,
            totalUnmarked = unmarked,
            totalSlots = total,
            completionPercent = pct,
            activeRoutineCount = statsList.count { it.isCurrentlyActive }
        )
    }

    fun isDateRangeTask(task: TaskItem): Boolean {
        val start = task.startDate.trim()
        val end = task.deadlineDate.trim()
        return GoalPlanningEngine.isValidIsoDate(start) &&
            GoalPlanningEngine.isValidIsoDate(end) &&
            end > start
    }

    /**
     * Checks if a single task should be visible on [dateIso].
     * A Date Range task is ONE task that spans inclusively from startDate to deadlineDate.
     */
    fun isTaskActiveOnDate(task: TaskItem, dateIso: String): Boolean {
        if (!GoalPlanningEngine.isValidIsoDate(dateIso)) return false
        if (isDateRangeTask(task)) {
            return dateIso >= task.startDate.trim() && dateIso <= task.deadlineDate.trim()
        }
        return task.recordDate == dateIso ||
            (task.deadlineDate.isNotBlank() && task.deadlineDate == dateIso)
    }

    fun classifyTodoSections(
        tasks: List<TaskItem>,
        today: String,
        nowMinutes: Int = 12 * 60
    ): SmartTodoSections {
        val sorted = tasks.distinctBy { it.id }.sortedWith(
            compareBy<TaskItem>(
                { it.status == "COMPLETED" },
                { it.recordDate.ifBlank { "9999-12-31" } },
                {
                    when (it.priority.uppercase(Locale.US)) {
                        "HIGH" -> 0
                        "MEDIUM" -> 1
                        else -> 2
                    }
                }
            )
        )
        val completed = sorted.filter { it.status == "COMPLETED" }
        val overdue = sorted.filter {
            it.status != "COMPLETED" && it.status != "SKIPPED" &&
                GoalPlanningEngine.isTaskOverdue(it, today, nowMinutes)
        }
        val dateRange = sorted.filter { isDateRangeTask(it) }
        val todayList = sorted.filter {
            it.status != "COMPLETED" && it.status != "SKIPPED" &&
                isTaskActiveOnDate(it, today)
        }
        val upcoming = sorted.filter {
            it.status != "COMPLETED" && it.status != "SKIPPED" &&
                !GoalPlanningEngine.isTaskOverdue(it, today, nowMinutes) &&
                (if (isDateRangeTask(it)) it.startDate > today else it.recordDate > today)
        }
        return SmartTodoSections(
            todayTasks = todayList,
            upcomingTasks = upcoming,
            dateRangeTasks = dateRange,
            completedTasks = completed,
            overdueTasks = overdue,
            allTasks = sorted
        )
    }

    fun buildGoalSubtaskProgress(subtasks: List<GoalSubtaskEntity>): GoalSubtaskProgress {
        if (subtasks.isEmpty()) {
            return GoalSubtaskProgress(0, 0, 0, false)
        }
        val done = subtasks.count { it.completed }
        val total = subtasks.size
        val pct = ((done * 100.0) / total).toInt().coerceIn(0, 100)
        return GoalSubtaskProgress(
            completedCount = done,
            totalCount = total,
            progressPercent = pct,
            allCompleted = done == total
        )
    }

    fun buildSmartCalendarDay(
        dateIso: String,
        inMonth: Boolean,
        schedules: List<DailySchedule>,
        versions: List<RoutineVersionEntity>,
        habitLogsForOwner: List<HabitLogEntity>,
        tasks: List<TaskItem>,
        monthlyGoals: List<MonthlyGoal>,
        weeklyGoals: List<WeeklyGoal>,
        today: String,
        filter: SmartCalendarFilter = SmartCalendarFilter.ALL
    ): SmartCalendarDayItem {
        val daySchedulesAll = schedules.filter { s ->
            val eff = resolveEffectiveRoutine(s, versions, dateIso)
            isRoutineApplicableOnDate(s, eff, dateIso)
        }.map { s ->
            val eff = resolveEffectiveRoutine(s, versions, dateIso)
            s.copy(title = eff.title, startTime = eff.startTime, endTime = eff.endTime, repeatDays = eff.repeatDays)
        }.sortedBy { DateTimeUtils.parseTimeMinutes(it.startTime) ?: 0 }

        val habitMap = habitLogsForOwner
            .filter { it.dateIso == dateIso }
            .associate { it.scheduleId to HabitCellState.fromRaw(it.status) }

        val dayTasksAll = tasks.filter { isTaskActiveOnDate(it, dateIso) }
            .distinctBy { it.id }

        val dayMonthlyGoals = monthlyGoals.filter { mg ->
            mg.endDate == dateIso || mg.startDate == dateIso
        }
        val dayWeeklyGoals = weeklyGoals.filter { wg ->
            wg.deadlineDate == dateIso || wg.weekStartDate == dateIso
        }

        val filteredSchedules = when (filter) {
            SmartCalendarFilter.ALL, SmartCalendarFilter.SCHEDULE -> daySchedulesAll
            SmartCalendarFilter.COMPLETED -> daySchedulesAll.filter {
                habitMap[it.id] == HabitCellState.COMPLETED || it.status == "COMPLETED"
            }
            SmartCalendarFilter.PENDING -> daySchedulesAll.filter {
                habitMap[it.id] != HabitCellState.COMPLETED && it.status != "COMPLETED"
            }
            SmartCalendarFilter.TODO -> emptyList()
        }

        val filteredTasks = when (filter) {
            SmartCalendarFilter.ALL, SmartCalendarFilter.TODO -> dayTasksAll
            SmartCalendarFilter.COMPLETED -> dayTasksAll.filter { it.status == "COMPLETED" }
            SmartCalendarFilter.PENDING -> dayTasksAll.filter { it.status != "COMPLETED" && it.status != "SKIPPED" }
            SmartCalendarFilter.SCHEDULE -> emptyList()
        }

        val filteredMonthlyGoals = when (filter) {
            SmartCalendarFilter.ALL -> dayMonthlyGoals
            SmartCalendarFilter.COMPLETED -> dayMonthlyGoals.filter { it.status == "COMPLETED" }
            SmartCalendarFilter.PENDING -> dayMonthlyGoals.filter { it.status != "COMPLETED" }
            SmartCalendarFilter.SCHEDULE, SmartCalendarFilter.TODO -> emptyList()
        }

        val hasCompletedTask = filteredTasks.any { it.status == "COMPLETED" }
        val hasOverdueTask = filteredTasks.any {
            it.status != "COMPLETED" && it.status != "SKIPPED" && GoalPlanningEngine.isTaskOverdue(it, today)
        }
        val hasPendingTask = filteredTasks.any {
            it.status != "COMPLETED" && it.status != "SKIPPED" && !GoalPlanningEngine.isTaskOverdue(it, today)
        }

        val dayNum = dateIso.substringAfterLast("-").toIntOrNull() ?: 1
        return SmartCalendarDayItem(
            dateIso = dateIso,
            dayOfMonth = dayNum,
            inMonth = inMonth,
            schedules = filteredSchedules,
            habitStatesByScheduleId = habitMap,
            tasks = filteredTasks,
            monthlyGoals = filteredMonthlyGoals,
            weeklyGoals = if (filter == SmartCalendarFilter.ALL) dayWeeklyGoals else emptyList(),
            hasBlueSchedule = filteredSchedules.isNotEmpty(),
            hasGreenCompleted = hasCompletedTask,
            hasOrangePending = hasPendingTask,
            hasPurpleGoal = filteredMonthlyGoals.isNotEmpty() || (filter == SmartCalendarFilter.ALL && dayWeeklyGoals.isNotEmpty()),
            hasRedOverdue = hasOverdueTask
        )
    }

    /**
     * Quick helper for date-range span display label (e.g., "03 Jan → 07 Jan").
     */
    fun dateRangeLabel(task: TaskItem): String {
        return if (isDateRangeTask(task)) {
            "${GoalPlanningEngine.shortDateDisplay(task.startDate)} → ${GoalPlanningEngine.shortDateDisplay(task.deadlineDate)}"
        } else {
            GoalPlanningEngine.shortDateDisplay(task.recordDate)
        }
    }
}
