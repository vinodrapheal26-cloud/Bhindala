package com.example.util

import com.example.data.model.CombinedCompletionStatus
import com.example.data.model.DailySchedule
import com.example.data.model.GoalStatus
import com.example.data.model.MonthlyGoal
import com.example.data.model.SharedCompletionRecord
import com.example.data.model.TaskItem
import com.example.data.model.WeeklyGoal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class CalendarWeekSpan(
    val year: Int,
    val month: Int,
    val weekIndex: Int,
    val startDate: String,
    val endDate: String,
    val shortRangeLabel: String
)

data class WeeklyGoalMetrics(
    val goal: WeeklyGoal,
    val progress: Float,
    val progressPercent: Int,
    val effectiveStatus: GoalStatus,
    val linkedTasksCount: Int,
    val completedTasksCount: Int,
    val remainingTasksCount: Int,
    val usesLinkedTasks: Boolean
)

data class MonthlyGoalMetrics(
    val goal: MonthlyGoal,
    val progress: Float,
    val progressPercent: Int,
    val effectiveStatus: GoalStatus,
    val linkedWeeklyGoalsCount: Int,
    val completedWeeklyGoalsCount: Int,
    val linkedTasksCount: Int,
    val completedTasksCount: Int,
    val usesChildRollup: Boolean
)

data class TaskSections(
    val todayTasks: List<TaskItem>,
    val upcomingTasks: List<TaskItem>,
    val completedTasks: List<TaskItem>,
    val pendingTasks: List<TaskItem>,
    val overdueTasks: List<TaskItem>
)

data class TaskFilterCriteria(
    val date: String = "",
    val category: String = "ALL",
    val priority: String = "ALL",
    val status: String = "ALL",
    val monthlyGoalId: String = "ALL",
    val weeklyGoalId: String = "ALL"
)

data class CarryForwardPlan(
    val taskId: String,
    val taskTitle: String,
    val fromDate: String,
    val toDate: String,
    val preservedOriginalDate: String,
    val preservedDeadlineDate: String,
    val nextCarryForwardCount: Long,
    val nextHistory: List<String>
)

enum class ScheduleBucket {
    UPCOMING,
    COMPLETED,
    MISSED
}

data class CalendarDaySummary(
    val date: String,
    val dayOfMonth: Int,
    val inSelectedMonth: Boolean,
    val tasks: List<TaskItem>,
    val schedules: List<DailySchedule>,
    val monthlyDeadlines: List<MonthlyGoal>,
    val weeklyDeadlines: List<WeeklyGoal>,
    val activeWeeklyGoals: List<WeeklyGoal>,
    val activeMonthlyGoals: List<MonthlyGoal>,
    val overdueTasksCount: Int,
    val completedItemsCount: Int
) {
    val hasGoals: Boolean get() = monthlyDeadlines.isNotEmpty() || weeklyDeadlines.isNotEmpty()
    val hasTasks: Boolean get() = tasks.isNotEmpty()
    val hasSchedules: Boolean get() = schedules.isNotEmpty()
    val hasOverdue: Boolean get() = overdueTasksCount > 0
}

data class PlanningDashboardSummary(
    val todayDate: String,
    val todayTotalTasks: Int,
    val todayCompletedTasks: Int,
    val todayPendingTasks: Int,
    val todayOverdueTasks: Int,
    val todayScheduleTotal: Int,
    val todayScheduleCompleted: Int,
    val currentWeekSpan: CalendarWeekSpan,
    val thisWeekGoals: List<WeeklyGoalMetrics>,
    val thisWeekProgress: Float,
    val thisWeekRemainingTasks: Int,
    val currentYear: Int,
    val currentMonth: Int,
    val thisMonthGoals: List<MonthlyGoalMetrics>,
    val thisMonthProgress: Float,
    val thisMonthCompletedGoals: Int,
    val thisMonthPendingGoals: Int,
    val upcomingDeadlines: List<Pair<String, String>>
)

data class PersonalProgressBlock(
    val displayName: String,
    val todaySchedulesDone: Int,
    val todaySchedulesTotal: Int,
    val todayTasksDone: Int,
    val todayTasksTotal: Int,
    val weeklyGoalsProgressPct: Int,
    val monthlyGoalsProgressPct: Int,
    val overallProgressPct: Int
)

data class CommonProgressBlock(
    val totalSharedActivities: Int,
    val bothCompleted: Int,
    val oneCompleted: Int,
    val bothPending: Int,
    val oneSkipped: Int,
    val myCompletedCount: Int,
    val friendCompletedCount: Int,
    val myCompletionPct: Int,
    val friendCompletionPct: Int,
    val totalSharedGoals: Int,
    val overallSharedGoalProgressPct: Int
)

data class ThreeModeProgressSummary(
    val myProgress: PersonalProgressBlock,
    val friendProgress: PersonalProgressBlock?,
    val commonProgress: CommonProgressBlock
)

object GoalPlanningEngine {

    private val isoDatePattern = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun isValidIsoDate(dateStr: String): Boolean {
        if (!isoDatePattern.matches(dateStr)) return false
        return parseCalendar(dateStr) != null
    }

    fun parseCalendar(dateStr: String): Calendar? {
        if (!isoDatePattern.matches(dateStr)) return null
        return try {
            val parts = dateStr.split("-")
            val y = parts[0].toInt()
            val m = parts[1].toInt()
            val d = parts[2].toInt()
            if (m !in 1..12 || d !in 1..31) return null
            val cal = Calendar.getInstance(Locale.US).apply {
                isLenient = false
                set(Calendar.YEAR, y)
                set(Calendar.MONTH, m - 1)
                set(Calendar.DAY_OF_MONTH, d)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            // Trigger strict calendar check (rejects e.g. 2026-02-30)
            cal.timeInMillis
            cal
        } catch (_: Exception) {
            null
        }
    }

    fun formatCalendar(cal: Calendar): String =
        String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )

    fun extractYearMonth(dateStr: String): Pair<Int, Int> {
        val cal = parseCalendar(dateStr) ?: Calendar.getInstance(Locale.US)
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun addDaysIso(dateStr: String, days: Int): String {
        val cal = parseCalendar(dateStr) ?: Calendar.getInstance(Locale.US)
        cal.add(Calendar.DAY_OF_YEAR, days)
        return formatCalendar(cal)
    }

    /**
     * Returns Mon=1 .. Sun=7 for a YYYY-MM-DD date string.
     */
    fun dayOfWeekOneToSeven(dateStr: String): Int {
        val cal = parseCalendar(dateStr) ?: Calendar.getInstance(Locale.US)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }

    fun shiftMonth(year: Int, month1To12: Int, deltaMonths: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance(Locale.US).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month1To12 - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun monthDisplayName(year: Int, month1To12: Int): String {
        val cal = Calendar.getInstance(Locale.US).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month1To12 - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
    }

    fun shortDateDisplay(dateStr: String): String {
        val cal = parseCalendar(dateStr) ?: return dateStr
        return SimpleDateFormat("dd MMM", Locale.ENGLISH).format(cal.time)
    }

    fun monthDateRange(year: Int, month1To12: Int): Pair<String, String> {
        val cal = Calendar.getInstance(Locale.US).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month1To12 - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val first = formatCalendar(cal)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, maxDay)
        val last = formatCalendar(cal)
        return first to last
    }

    /**
     * Calendar-accurate week spans for any month/year starting on [weekStartDay] (1=Mon..7=Sun, default Sunday=7).
     * Properly handles 4, 5, or 6 calendar weeks and mid-week month starts/ends.
     */
    fun calendarWeeksForMonth(year: Int, month1To12: Int, weekStartDay: Int = 7): List<CalendarWeekSpan> {
        val safeStart = weekStartDay.coerceIn(1, 7)
        val safeMonth = month1To12.coerceIn(1, 12)
        val firstCal = Calendar.getInstance(Locale.US).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, safeMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val maxDay = firstCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val spans = mutableListOf<CalendarWeekSpan>()

        var currentDay = 1
        var weekIdx = 1
        while (currentDay <= maxDay) {
            val startCal = (firstCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, currentDay) }
            val startDow = when (startCal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 1
                Calendar.TUESDAY -> 2
                Calendar.WEDNESDAY -> 3
                Calendar.THURSDAY -> 4
                Calendar.FRIDAY -> 5
                Calendar.SATURDAY -> 6
                else -> 7
            }
            val offsetFromWeekStart = (startDow - safeStart + 7) % 7
            val daysUntilWeekEnd = 6 - offsetFromWeekStart
            val endDay = minOf(maxDay, currentDay + daysUntilWeekEnd)
            val endCal = (firstCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, endDay) }
            val startIso = formatCalendar(startCal)
            val endIso = formatCalendar(endCal)
            val shortLabel = "${shortDateDisplay(startIso)} – ${shortDateDisplay(endIso)}"
            spans.add(
                CalendarWeekSpan(
                    year = year,
                    month = safeMonth,
                    weekIndex = weekIdx,
                    startDate = startIso,
                    endDate = endIso,
                    shortRangeLabel = shortLabel
                )
            )
            currentDay = endDay + 1
            weekIdx++
        }
        return spans
    }

    /**
     * Returns the 7 ISO dates for the calendar week containing [dateStr], starting on [weekStartDay] (1=Mon..7=Sun, default Sunday=7).
     */
    fun weekDatesContaining(dateStr: String, weekStartDay: Int = 7): List<String> {
        val safeStart = weekStartDay.coerceIn(1, 7)
        val dow = dayOfWeekOneToSeven(dateStr) // 1=Mon..7=Sun
        val offsetFromStart = -((dow - safeStart + 7) % 7)
        return (0..6).map { addDaysIso(dateStr, offsetFromStart + it) }
    }

    /**
     * Returns calendar cells (always multiples of 7: 28, 35, or 42 cells) aligned to [weekStartDay] (1=Mon..7=Sun, default Sunday=7).
     */
    fun monthCalendarGridDates(year: Int, month1To12: Int, weekStartDay: Int = 7): List<Pair<String, Boolean>> {
        val safeStart = weekStartDay.coerceIn(1, 7)
        val (firstIso, lastIso) = monthDateRange(year, month1To12)
        val firstDow = dayOfWeekOneToSeven(firstIso) // 1..7
        val leadingDays = (firstDow - safeStart + 7) % 7
        val lastDow = dayOfWeekOneToSeven(lastIso)
        val trailingDays = 6 - ((lastDow - safeStart + 7) % 7)
        val totalDaysInMonth = lastIso.takeLast(2).toIntOrNull() ?: 30

        val cells = mutableListOf<Pair<String, Boolean>>()
        for (i in leadingDays downTo 1) {
            cells.add(addDaysIso(firstIso, -i) to false)
        }
        for (d in 0 until totalDaysInMonth) {
            cells.add(addDaysIso(firstIso, d) to true)
        }
        for (i in 1..trailingDays) {
            cells.add(addDaysIso(lastIso, i) to false)
        }
        return cells
    }

    /**
     * Returns 3-letter weekday headers starting at [weekStartDay] (1=Mon..7=Sun).
     */
    fun weekdayLabelsForStart(weekStartDay: Int = 7): List<String> {
        val base = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val idx = (weekStartDay.coerceIn(1, 7) - 1)
        return (0..6).map { base[(idx + it) % 7] }
    }

    /**
     * Returns 1-letter weekday initials starting at [weekStartDay] (1=Mon..7=Sun).
     */
    fun weekdayInitialsForStart(weekStartDay: Int = 7): List<String> {
        val base = listOf("M", "T", "W", "T", "F", "S", "S")
        val idx = (weekStartDay.coerceIn(1, 7) - 1)
        return (0..6).map { base[(idx + it) % 7] }
    }

    /**
     * Short display name for a week start day (1=Mon..7=Sun).
     */
    fun weekStartDayLabel(weekStartDay: Int): String = when (weekStartDay.coerceIn(1, 7)) {
        1 -> "Mon"
        2 -> "Tue"
        3 -> "Wed"
        4 -> "Thu"
        5 -> "Fri"
        6 -> "Sat"
        else -> "Sun"
    }

    fun parseDateTimeToMillis(dateStr: String, timeStr: String, defaultHour: Int = 9, defaultMinute: Int = 0): Long? {
        val cal = parseCalendar(dateStr) ?: return null
        val mins = DateTimeUtils.parseTimeMinutes(timeStr)
        if (mins != null) {
            cal.set(Calendar.HOUR_OF_DAY, mins / 60)
            cal.set(Calendar.MINUTE, mins % 60)
        } else {
            cal.set(Calendar.HOUR_OF_DAY, defaultHour)
            cal.set(Calendar.MINUTE, defaultMinute)
        }
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    // --- SMART GOAL PROGRESS ROLLUP (ZERO DOUBLE COUNTING) ---

    fun computeWeeklyGoalMetrics(
        goal: WeeklyGoal,
        allTasks: List<TaskItem>,
        today: String
    ): WeeklyGoalMetrics {
        val linkedTasks = allTasks
            .filter { it.weeklyGoalId.isNotBlank() && it.weeklyGoalId == goal.id }
            .distinctBy { it.id }

        val usesLinked = linkedTasks.isNotEmpty()
        val completedTasks = linkedTasks.count { it.status == "COMPLETED" }
        val activeTasks = linkedTasks.filter { it.status != "SKIPPED" }
        val remainingTasks = activeTasks.count { it.status != "COMPLETED" }

        val progress = if (usesLinked) {
            if (activeTasks.isEmpty()) 1f
            else (completedTasks.toFloat() / activeTasks.size.toFloat()).coerceIn(0f, 1f)
        } else {
            (goal.completedValue / goal.targetValue.coerceAtLeast(0.1)).toFloat().coerceIn(0f, 1f)
        }

        val effectiveDeadline = goal.deadlineDate.ifBlank { goal.weekEndDate }
        val effectiveStatus = when {
            progress >= 0.999f || (!usesLinked && goal.status == "COMPLETED") -> GoalStatus.COMPLETED
            effectiveDeadline.isNotBlank() && effectiveDeadline < today -> GoalStatus.OVERDUE
            progress > 0f || goal.status == "IN_PROGRESS" -> GoalStatus.IN_PROGRESS
            else -> GoalStatus.PENDING
        }

        return WeeklyGoalMetrics(
            goal = goal,
            progress = progress,
            progressPercent = (progress * 100f).toInt().coerceIn(0, 100),
            effectiveStatus = effectiveStatus,
            linkedTasksCount = activeTasks.size,
            completedTasksCount = completedTasks,
            remainingTasksCount = remainingTasks,
            usesLinkedTasks = usesLinked
        )
    }

    fun computeMonthlyGoalMetrics(
        goal: MonthlyGoal,
        allWeeklyGoals: List<WeeklyGoal>,
        allTasks: List<TaskItem>,
        today: String
    ): MonthlyGoalMetrics {
        val linkedWeekly = allWeeklyGoals
            .filter { it.monthlyGoalId.isNotBlank() && it.monthlyGoalId == goal.id }
            .distinctBy { it.id }
        val weeklyIds = linkedWeekly.map { it.id }.toSet()

        val weeklyMetrics = linkedWeekly.map { computeWeeklyGoalMetrics(it, allTasks, today) }

        // Direct monthly tasks that are NOT already counted inside any linked weekly goal (prevents double counting!)
        val directTasks = allTasks
            .filter {
                it.monthlyGoalId.isNotBlank() &&
                    it.monthlyGoalId == goal.id &&
                    (it.weeklyGoalId.isBlank() || it.weeklyGoalId !in weeklyIds) &&
                    it.status != "SKIPPED"
            }
            .distinctBy { it.id }

        // Total distinct tasks under this monthly goal (for display badges, never double counted)
        val allDistinctTasksUnderMonthly = allTasks
            .filter {
                it.status != "SKIPPED" && (
                    (it.weeklyGoalId.isNotBlank() && it.weeklyGoalId in weeklyIds) ||
                        (it.monthlyGoalId.isNotBlank() && it.monthlyGoalId == goal.id)
                    )
            }
            .distinctBy { it.id }

        val usesChildRollup = weeklyMetrics.isNotEmpty() || directTasks.isNotEmpty()
        val progress = when {
            weeklyMetrics.isNotEmpty() -> {
                val weeklySum = weeklyMetrics.sumOf { it.progress.toDouble() }
                val directCompleted = directTasks.count { it.status == "COMPLETED" }.toDouble()
                val totalUnits = (weeklyMetrics.size + directTasks.size).coerceAtLeast(1)
                ((weeklySum + directCompleted) / totalUnits.toDouble()).toFloat().coerceIn(0f, 1f)
            }
            directTasks.isNotEmpty() -> {
                val done = directTasks.count { it.status == "COMPLETED" }
                (done.toFloat() / directTasks.size.toFloat()).coerceIn(0f, 1f)
            }
            else -> {
                (goal.completedValue / goal.targetValue.coerceAtLeast(0.1)).toFloat().coerceIn(0f, 1f)
            }
        }

        val effectiveStatus = when {
            progress >= 0.999f || (!usesChildRollup && goal.status == "COMPLETED") -> GoalStatus.COMPLETED
            goal.endDate.isNotBlank() && goal.endDate < today -> GoalStatus.OVERDUE
            progress > 0f || goal.status == "IN_PROGRESS" -> GoalStatus.IN_PROGRESS
            else -> GoalStatus.PENDING
        }

        return MonthlyGoalMetrics(
            goal = goal,
            progress = progress,
            progressPercent = (progress * 100f).toInt().coerceIn(0, 100),
            effectiveStatus = effectiveStatus,
            linkedWeeklyGoalsCount = weeklyMetrics.size,
            completedWeeklyGoalsCount = weeklyMetrics.count { it.effectiveStatus == GoalStatus.COMPLETED },
            linkedTasksCount = allDistinctTasksUnderMonthly.size,
            completedTasksCount = allDistinctTasksUnderMonthly.count { it.status == "COMPLETED" },
            usesChildRollup = usesChildRollup
        )
    }

    // --- TO-DO TASK ORGANIZATION, FILTERING & CARRY-FORWARD ---

    fun isTaskOverdue(task: TaskItem, today: String, nowMinutesOfDay: Int? = null): Boolean {
        if (task.status == "COMPLETED" || task.status == "SKIPPED") return false
        if (task.status == "MISSED") return true
        val isDateRange = isValidIsoDate(task.startDate.trim()) &&
            isValidIsoDate(task.deadlineDate.trim()) &&
            task.deadlineDate.trim() > task.startDate.trim()
        if (isDateRange) {
            val due = task.deadlineDate.trim()
            if (due < today) return true
            if (due == today && task.dueTime.isNotBlank() && nowMinutesOfDay != null) {
                val dueMins = DateTimeUtils.parseTimeMinutes(task.dueTime)
                if (dueMins != null && nowMinutesOfDay > dueMins) return true
            }
            return false
        }
        if (task.recordDate.isNotBlank() && task.recordDate < today) return true
        if (task.deadlineDate.isNotBlank() && task.deadlineDate < today) return true
        if (task.recordDate == today && task.dueTime.isNotBlank() && nowMinutesOfDay != null) {
            val dueMins = DateTimeUtils.parseTimeMinutes(task.dueTime)
            if (dueMins != null && nowMinutesOfDay > dueMins) return true
        }
        return false
    }

    fun effectiveTaskStatus(task: TaskItem, today: String, nowMinutesOfDay: Int? = null): String {
        if (task.status == "COMPLETED") return "COMPLETED"
        if (task.status == "SKIPPED") return "SKIPPED"
        if (isTaskOverdue(task, today, nowMinutesOfDay)) return "OVERDUE"
        return "PENDING"
    }

    fun organizeTasks(
        tasks: List<TaskItem>,
        today: String,
        nowMinutesOfDay: Int? = null
    ): TaskSections {
        val unique = tasks.distinctBy { it.id }
        val todayTasks = unique.filter { it.recordDate == today && it.status != "SKIPPED" }
            .sortedWith(compareBy({ it.status == "COMPLETED" }, { priorityOrder(it.priority) }, { it.dueTime }))
        val upcomingTasks = unique.filter { it.recordDate > today && it.status != "COMPLETED" && it.status != "SKIPPED" }
            .sortedWith(compareBy({ it.recordDate }, { priorityOrder(it.priority) }))
        val completedTasks = unique.filter { it.status == "COMPLETED" }
            .sortedByDescending { it.completedDate.ifBlank { it.recordDate } }
        val overdueTasks = unique.filter { isTaskOverdue(it, today, nowMinutesOfDay) }
            .sortedWith(compareBy({ it.recordDate }, { priorityOrder(it.priority) }))
        val pendingTasks = unique.filter {
            it.status != "COMPLETED" && it.status != "SKIPPED" && !isTaskOverdue(it, today, nowMinutesOfDay)
        }.sortedWith(compareBy({ it.recordDate }, { priorityOrder(it.priority) }))

        return TaskSections(
            todayTasks = todayTasks,
            upcomingTasks = upcomingTasks,
            completedTasks = completedTasks,
            pendingTasks = pendingTasks,
            overdueTasks = overdueTasks
        )
    }

    fun filterTasks(
        tasks: List<TaskItem>,
        criteria: TaskFilterCriteria,
        today: String,
        nowMinutesOfDay: Int? = null
    ): List<TaskItem> {
        return tasks.filter { t ->
            val matchDate = criteria.date.isBlank() || t.recordDate == criteria.date
            val matchCat = criteria.category == "ALL" || t.category.equals(criteria.category, ignoreCase = true)
            val matchPrio = criteria.priority == "ALL" || t.priority.equals(criteria.priority, ignoreCase = true)
            val matchStatus = when (criteria.status) {
                "ALL" -> true
                "OVERDUE" -> isTaskOverdue(t, today, nowMinutesOfDay)
                else -> effectiveTaskStatus(t, today, nowMinutesOfDay).equals(criteria.status, ignoreCase = true)
            }
            val matchMonthly = criteria.monthlyGoalId == "ALL" ||
                (criteria.monthlyGoalId == "INDEPENDENT" && t.monthlyGoalId.isBlank() && t.weeklyGoalId.isBlank()) ||
                t.monthlyGoalId == criteria.monthlyGoalId
            val matchWeekly = criteria.weeklyGoalId == "ALL" || t.weeklyGoalId == criteria.weeklyGoalId

            matchDate && matchCat && matchPrio && matchStatus && matchMonthly && matchWeekly
        }
    }

    /**
     * Builds deterministic carry-forward updates for unfinished overdue tasks when Auto Carry-Forward is enabled.
     * Rules:
     * - Never moves COMPLETED tasks.
     * - Never moves SKIPPED tasks.
     * - Never moves tasks already scheduled on or after [today].
     * - Preserves originalRecordDate and original deadlineDate.
     * - Appends audit trail history entry and prevents duplicate records (updates existing task ID in place).
     */
    fun planAutoCarryForward(tasks: List<TaskItem>, today: String): List<CarryForwardPlan> {
        return tasks
            .distinctBy { it.id }
            .filter { task ->
                task.id.isNotBlank() &&
                    task.status != "COMPLETED" &&
                    task.status != "SKIPPED" &&
                    task.recordDate.isNotBlank() &&
                    task.recordDate < today
            }
            .map { task ->
                buildCarryForwardPlan(task = task, targetDate = today, reasonLabel = "Auto")
            }
    }

    fun buildCarryForwardPlan(
        task: TaskItem,
        targetDate: String,
        reasonLabel: String
    ): CarryForwardPlan {
        val fromDate = task.recordDate.ifBlank { targetDate }
        val preservedOriginal = task.originalRecordDate.ifBlank { fromDate }
        val preservedDeadline = task.deadlineDate.ifBlank { preservedOriginal }
        val entry = "$fromDate -> $targetDate ($reasonLabel)"
        val nextHistory = (task.carryForwardHistory + entry).takeLast(20)
        return CarryForwardPlan(
            taskId = task.id,
            taskTitle = task.title,
            fromDate = fromDate,
            toDate = targetDate,
            preservedOriginalDate = preservedOriginal,
            preservedDeadlineDate = preservedDeadline,
            nextCarryForwardCount = task.carryForwardCount + 1L,
            nextHistory = nextHistory
        )
    }

    // --- SCHEDULE HELPERS & OVERLAP DETECTION ---

    fun schedulesForDate(schedules: List<DailySchedule>, dateStr: String): List<DailySchedule> {
        val dow = dayOfWeekOneToSeven(dateStr).toLong()
        return schedules
            .distinctBy { it.id }
            .filter { item ->
                item.recordDate == dateStr || item.repeatDays.contains(dow)
            }
            .sortedBy { DateTimeUtils.parseTimeMinutes(it.startTime) ?: 0 }
    }

    fun classifyScheduleItem(
        item: DailySchedule,
        dateStr: String,
        today: String,
        nowMinutesOfDay: Int
    ): ScheduleBucket {
        if (item.status == "COMPLETED") return ScheduleBucket.COMPLETED
        if (item.status == "SKIPPED") return ScheduleBucket.MISSED
        if (dateStr < today) return ScheduleBucket.MISSED
        if (dateStr > today) return ScheduleBucket.UPCOMING
        val endMin = DateTimeUtils.parseTimeMinutes(item.endTime) ?: return ScheduleBucket.UPCOMING
        return if (nowMinutesOfDay > endMin) ScheduleBucket.MISSED else ScheduleBucket.UPCOMING
    }

    /**
     * Returns IDs of schedule activities on the same date whose time intervals strictly overlap.
     */
    fun detectScheduleOverlaps(daySchedules: List<DailySchedule>): Set<String> {
        val active = daySchedules.filter { it.status != "SKIPPED" }
        val overlappingIds = mutableSetOf<String>()
        for (i in active.indices) {
            val a = active[i]
            val aStart = DateTimeUtils.parseTimeMinutes(a.startTime) ?: continue
            val aEnd = DateTimeUtils.parseTimeMinutes(a.endTime)?.takeIf { it > aStart } ?: (aStart + 30)
            for (j in (i + 1) until active.size) {
                val b = active[j]
                val bStart = DateTimeUtils.parseTimeMinutes(b.startTime) ?: continue
                val bEnd = DateTimeUtils.parseTimeMinutes(b.endTime)?.takeIf { it > bStart } ?: (bStart + 30)
                if (aStart < bEnd && bStart < aEnd) {
                    overlappingIds.add(a.id)
                    overlappingIds.add(b.id)
                }
            }
        }
        return overlappingIds
    }

    // --- CALENDAR & DASHBOARD AGGREGATION ---

    fun buildCalendarDaySummary(
        dateStr: String,
        inSelectedMonth: Boolean,
        monthlyGoals: List<MonthlyGoal>,
        weeklyGoals: List<WeeklyGoal>,
        tasks: List<TaskItem>,
        schedules: List<DailySchedule>,
        today: String
    ): CalendarDaySummary {
        val dayTasks = tasks.filter { it.recordDate == dateStr || it.deadlineDate == dateStr }
            .distinctBy { it.id }
        val daySchedules = schedulesForDate(schedules, dateStr)
        val monthlyDeadlines = monthlyGoals.filter { it.endDate == dateStr }
        val weeklyDeadlines = weeklyGoals.filter { it.deadlineDate == dateStr || it.weekEndDate == dateStr }
            .distinctBy { it.id }
        val activeWeekly = weeklyGoals.filter {
            it.weekStartDate.isNotBlank() && it.weekEndDate.isNotBlank() &&
                dateStr >= it.weekStartDate && dateStr <= it.weekEndDate
        }
        val activeMonthly = monthlyGoals.filter {
            it.startDate.isNotBlank() && it.endDate.isNotBlank() &&
                dateStr >= it.startDate && dateStr <= it.endDate
        }
        val overdueCount = dayTasks.count { isTaskOverdue(it, today) }
        val completedCount = dayTasks.count { it.status == "COMPLETED" } +
            daySchedules.count { it.status == "COMPLETED" }

        return CalendarDaySummary(
            date = dateStr,
            dayOfMonth = dateStr.takeLast(2).toIntOrNull() ?: 1,
            inSelectedMonth = inSelectedMonth,
            tasks = dayTasks,
            schedules = daySchedules,
            monthlyDeadlines = monthlyDeadlines,
            weeklyDeadlines = weeklyDeadlines,
            activeWeeklyGoals = activeWeekly,
            activeMonthlyGoals = activeMonthly,
            overdueTasksCount = overdueCount,
            completedItemsCount = completedCount
        )
    }

    fun buildPlanningDashboardSummary(
        today: String,
        monthlyGoals: List<MonthlyGoal>,
        weeklyGoals: List<WeeklyGoal>,
        tasks: List<TaskItem>,
        schedules: List<DailySchedule>
    ): PlanningDashboardSummary {
        val (year, month) = extractYearMonth(today)
        val weeks = calendarWeeksForMonth(year, month)
        val currentWeek = weeks.firstOrNull { today >= it.startDate && today <= it.endDate }
            ?: weeks.first()

        val sections = organizeTasks(tasks, today)
        val todayScheds = schedulesForDate(schedules, today)

        val thisWeekGoalModels = weeklyGoals.filter { w ->
            (w.weekStartDate.isNotBlank() && w.weekEndDate.isNotBlank() &&
                today >= w.weekStartDate && today <= w.weekEndDate) ||
                (w.targetYear == year.toLong() && w.targetMonth == month.toLong() && w.weekIndex == currentWeek.weekIndex.toLong())
        }.distinctBy { it.id }
        val thisWeekMetrics = thisWeekGoalModels.map { computeWeeklyGoalMetrics(it, tasks, today) }
        val thisWeekTasks = tasks.filter {
            it.status != "SKIPPED" &&
                it.recordDate >= currentWeek.startDate &&
                it.recordDate <= currentWeek.endDate
        }
        val thisWeekProgress = when {
            thisWeekMetrics.isNotEmpty() ->
                (thisWeekMetrics.sumOf { it.progress.toDouble() } / thisWeekMetrics.size).toFloat().coerceIn(0f, 1f)
            thisWeekTasks.isNotEmpty() ->
                (thisWeekTasks.count { it.status == "COMPLETED" }.toFloat() / thisWeekTasks.size).coerceIn(0f, 1f)
            else -> 0f
        }
        val thisWeekRemaining = thisWeekTasks.count { it.status != "COMPLETED" }

        val thisMonthGoalModels = monthlyGoals.filter {
            it.targetYear == year.toLong() && it.targetMonth == month.toLong()
        }
        val thisMonthMetrics = thisMonthGoalModels.map { computeMonthlyGoalMetrics(it, weeklyGoals, tasks, today) }
        val thisMonthProgress = if (thisMonthMetrics.isNotEmpty()) {
            (thisMonthMetrics.sumOf { it.progress.toDouble() } / thisMonthMetrics.size).toFloat().coerceIn(0f, 1f)
        } else 0f

        val deadlines = mutableListOf<Pair<String, String>>()
        monthlyGoals.filter { it.endDate >= today && it.status != "COMPLETED" }
            .forEach { deadlines.add(it.endDate to "🎯 ${it.title}") }
        weeklyGoals.filter {
            val dl = it.deadlineDate.ifBlank { it.weekEndDate }
            dl >= today && it.status != "COMPLETED"
        }.forEach {
            val dl = it.deadlineDate.ifBlank { it.weekEndDate }
            deadlines.add(dl to "📌 ${it.title}")
        }
        tasks.filter {
            val dl = it.deadlineDate.ifBlank { it.recordDate }
            dl >= today && it.status != "COMPLETED" && it.status != "SKIPPED"
        }.forEach {
            val dl = it.deadlineDate.ifBlank { it.recordDate }
            deadlines.add(dl to "✅ ${it.title}")
        }

        return PlanningDashboardSummary(
            todayDate = today,
            todayTotalTasks = sections.todayTasks.size,
            todayCompletedTasks = sections.todayTasks.count { it.status == "COMPLETED" },
            todayPendingTasks = sections.todayTasks.count { it.status != "COMPLETED" },
            todayOverdueTasks = sections.overdueTasks.size,
            todayScheduleTotal = todayScheds.size,
            todayScheduleCompleted = todayScheds.count { it.status == "COMPLETED" },
            currentWeekSpan = currentWeek,
            thisWeekGoals = thisWeekMetrics,
            thisWeekProgress = thisWeekProgress,
            thisWeekRemainingTasks = thisWeekRemaining,
            currentYear = year,
            currentMonth = month,
            thisMonthGoals = thisMonthMetrics,
            thisMonthProgress = thisMonthProgress,
            thisMonthCompletedGoals = thisMonthMetrics.count { it.effectiveStatus == GoalStatus.COMPLETED },
            thisMonthPendingGoals = thisMonthMetrics.count { it.effectiveStatus != GoalStatus.COMPLETED },
            upcomingDeadlines = deadlines.sortedBy { it.first }.take(6)
        )
    }

    private fun priorityOrder(priority: String): Int = when (priority.uppercase()) {
        "HIGH" -> 0
        "MEDIUM" -> 1
        else -> 2
    }

    // --- THREE-MODE (MY / FRIEND / COMMON) PLANNING, INDEPENDENT STATUS & CONFLICT ENGINE ---

    fun deterministicCompletionId(itemType: String, itemId: String, userId: String): String =
        "${itemType}_${itemId}_$userId"

    fun resolveIndividualStatus(
        itemType: String,
        itemId: String,
        userId: String,
        creatorUserId: String = "",
        creatorFallbackStatus: String = "PENDING",
        completions: List<SharedCompletionRecord>
    ): String {
        if (userId.isBlank() || itemId.isBlank()) return "PENDING"
        val rec = completions.firstOrNull {
            it.itemType == itemType && it.itemId == itemId && it.userId == userId
        }
        if (rec != null) return rec.status
        return if (userId == creatorUserId && creatorFallbackStatus in listOf("COMPLETED", "SKIPPED", "MISSED", "IN_PROGRESS")) {
            creatorFallbackStatus
        } else {
            "PENDING"
        }
    }

    fun resolveIndividualProgressValue(
        itemType: String,
        itemId: String,
        userId: String,
        creatorUserId: String = "",
        creatorFallbackValue: Double = 0.0,
        completions: List<SharedCompletionRecord>
    ): Double {
        if (userId.isBlank() || itemId.isBlank()) return 0.0
        val rec = completions.firstOrNull {
            it.itemType == itemType && it.itemId == itemId && it.userId == userId
        }
        if (rec != null) return rec.progressValue
        return if (userId == creatorUserId) creatorFallbackValue else 0.0
    }

    fun computeCombinedStatus(myStatus: String, friendStatus: String): CombinedCompletionStatus {
        val m = myStatus.uppercase()
        val f = friendStatus.uppercase()
        return when {
            m == "COMPLETED" && f == "COMPLETED" -> CombinedCompletionStatus.BOTH_COMPLETED
            m == "SKIPPED" || f == "SKIPPED" -> {
                if (m == "COMPLETED" || f == "COMPLETED") CombinedCompletionStatus.ONE_COMPLETED
                else CombinedCompletionStatus.ONE_SKIPPED
            }
            m == "COMPLETED" || f == "COMPLETED" -> CombinedCompletionStatus.ONE_COMPLETED
            else -> CombinedCompletionStatus.BOTH_PENDING
        }
    }

    fun filterSchedulesByMode(
        own: List<DailySchedule>,
        shared: List<DailySchedule>,
        myUid: String,
        mode: String // "BOTH", "MY", "FRIEND", "COMMON"
    ): List<DailySchedule> {
        val all = (own + shared).distinctBy { it.id }
        return when (mode.uppercase()) {
            "BOTH" -> (
                own +
                    shared.filter {
                        it.planningScope == "COMMON" ||
                            (it.userId.isNotBlank() && it.userId != myUid && !it.privateOnly)
                    }
                )
                .distinctBy { it.id }
                .sortedBy { DateTimeUtils.parseTimeMinutes(it.startTime) ?: 0 }
            "MY" -> own.filter { it.planningScope != "COMMON" }.distinctBy { it.id }
            "FRIEND" -> shared.filter {
                it.userId.isNotBlank() && it.userId != myUid && it.planningScope != "COMMON" && !it.privateOnly
            }.distinctBy { it.id }
            "COMMON" -> all.filter { it.planningScope == "COMMON" }
            else -> own.distinctBy { it.id }
        }
    }

    /**
     * Merges the user's own personal schedules with shared COMMON schedules,
     * sorted chronologically by start time so the user sees one unified daily timeline.
     */
    fun mergePersonalAndCommonChronological(
        ownPersonal: List<DailySchedule>,
        commonSchedules: List<DailySchedule>
    ): List<DailySchedule> {
        return (ownPersonal + commonSchedules)
            .distinctBy { it.id }
            .sortedWith(
                compareBy(
                    { DateTimeUtils.parseTimeMinutes(it.startTime) ?: Int.MAX_VALUE },
                    { it.title.lowercase() }
                )
            )
    }

    fun filterTasksByMode(
        own: List<TaskItem>,
        shared: List<TaskItem>,
        myUid: String,
        mode: String // "BOTH", "MY", "FRIEND", "COMMON"
    ): List<TaskItem> {
        val all = (own + shared).distinctBy { it.id }
        return when (mode.uppercase()) {
            "BOTH" -> (
                own +
                    shared.filter {
                        it.planningScope == "COMMON" ||
                            (it.userId.isNotBlank() && it.userId != myUid && !it.privateOnly)
                    }
                ).distinctBy { it.id }
            "MY" -> own.filter { it.planningScope != "COMMON" }.distinctBy { it.id }
            "FRIEND" -> shared.filter {
                it.userId.isNotBlank() && it.userId != myUid && it.planningScope != "COMMON" && !it.privateOnly
            }.distinctBy { it.id }
            "COMMON" -> all.filter { it.planningScope == "COMMON" }
            else -> own.distinctBy { it.id }
        }
    }

    fun filterMonthlyGoalsByMode(
        own: List<MonthlyGoal>,
        shared: List<MonthlyGoal>,
        myUid: String,
        mode: String
    ): List<MonthlyGoal> {
        val all = (own + shared).distinctBy { it.id }
        return when (mode.uppercase()) {
            "BOTH" -> (
                own +
                    shared.filter {
                        it.planningScope == "COMMON" ||
                            (it.userId.isNotBlank() && it.userId != myUid && !it.privateOnly)
                    }
                ).distinctBy { it.id }
            "MY" -> own.filter { it.planningScope != "COMMON" }.distinctBy { it.id }
            "FRIEND" -> shared.filter {
                it.userId.isNotBlank() && it.userId != myUid && it.planningScope != "COMMON" && !it.privateOnly
            }.distinctBy { it.id }
            "COMMON" -> all.filter { it.planningScope == "COMMON" }
            else -> own.distinctBy { it.id }
        }
    }

    fun filterWeeklyGoalsByMode(
        own: List<WeeklyGoal>,
        shared: List<WeeklyGoal>,
        myUid: String,
        mode: String
    ): List<WeeklyGoal> {
        val all = (own + shared).distinctBy { it.id }
        return when (mode.uppercase()) {
            "BOTH" -> (
                own +
                    shared.filter {
                        it.planningScope == "COMMON" ||
                            (it.userId.isNotBlank() && it.userId != myUid && !it.privateOnly)
                    }
                ).distinctBy { it.id }
            "MY" -> own.filter { it.planningScope != "COMMON" }.distinctBy { it.id }
            "FRIEND" -> shared.filter {
                it.userId.isNotBlank() && it.userId != myUid && it.planningScope != "COMMON" && !it.privateOnly
            }.distinctBy { it.id }
            "COMMON" -> all.filter { it.planningScope == "COMMON" }
            else -> own.distinctBy { it.id }
        }
    }

    /**
     * Detects overlaps between a user's personal schedule items and common schedule items on the same date.
     * Returns the set of IDs (from both personal and common lists) that conflict in time.
     */
    fun detectCrossModeConflicts(
        personalDaySchedules: List<DailySchedule>,
        commonDaySchedules: List<DailySchedule>
    ): Set<String> {
        val conflicts = mutableSetOf<String>()
        val activePersonal = personalDaySchedules.filter { it.status != "SKIPPED" }
        val activeCommon = commonDaySchedules.filter { it.status != "SKIPPED" }
        for (p in activePersonal) {
            val pStart = DateTimeUtils.parseTimeMinutes(p.startTime) ?: continue
            val pEnd = DateTimeUtils.parseTimeMinutes(p.endTime)?.takeIf { it > pStart } ?: (pStart + 30)
            for (c in activeCommon) {
                val cStart = DateTimeUtils.parseTimeMinutes(c.startTime) ?: continue
                val cEnd = DateTimeUtils.parseTimeMinutes(c.endTime)?.takeIf { it > cStart } ?: (cStart + 30)
                if (pStart < cEnd && cStart < pEnd) {
                    conflicts.add(p.id)
                    conflicts.add(c.id)
                }
            }
        }
        return conflicts
    }

    fun buildThreeModeProgressSummary(
        today: String,
        myUid: String,
        myName: String,
        friendUid: String?,
        friendName: String?,
        ownSchedules: List<DailySchedule>,
        sharedSchedules: List<DailySchedule>,
        ownTasks: List<TaskItem>,
        sharedTasks: List<TaskItem>,
        ownMonthlyGoals: List<MonthlyGoal>,
        sharedMonthlyGoals: List<MonthlyGoal>,
        ownWeeklyGoals: List<WeeklyGoal>,
        sharedWeeklyGoals: List<WeeklyGoal>,
        completions: List<SharedCompletionRecord>
    ): ThreeModeProgressSummary {
        // 1. My Personal Progress
        val myPersonalScheds = filterSchedulesByMode(ownSchedules, sharedSchedules, myUid, "MY")
        val myPersonalTasks = filterTasksByMode(ownTasks, sharedTasks, myUid, "MY")
        val myPersonalMonthly = filterMonthlyGoalsByMode(ownMonthlyGoals, sharedMonthlyGoals, myUid, "MY")
        val myPersonalWeekly = filterWeeklyGoalsByMode(ownWeeklyGoals, sharedWeeklyGoals, myUid, "MY")
        val myDash = buildPlanningDashboardSummary(today, myPersonalMonthly, myPersonalWeekly, myPersonalTasks, myPersonalScheds)
        val myBlock = buildPersonalBlock(myName.ifBlank { "You" }, myDash)

        // 2. Friend's Personal Progress (strictly separate, read-only)
        val friendBlock = if (!friendUid.isNullOrBlank()) {
            val fScheds = filterSchedulesByMode(ownSchedules, sharedSchedules, myUid, "FRIEND")
            val fTasks = filterTasksByMode(ownTasks, sharedTasks, myUid, "FRIEND")
            val fMonthly = filterMonthlyGoalsByMode(ownMonthlyGoals, sharedMonthlyGoals, myUid, "FRIEND")
            val fWeekly = filterWeeklyGoalsByMode(ownWeeklyGoals, sharedWeeklyGoals, myUid, "FRIEND")
            val fDash = buildPlanningDashboardSummary(today, fMonthly, fWeekly, fTasks, fScheds)
            buildPersonalBlock(friendName?.ifBlank { "Friend" } ?: "Friend", fDash)
        } else null

        // 3. Common Shared Progress (tracks each user's status independently!)
        val commonScheds = filterSchedulesByMode(ownSchedules, sharedSchedules, myUid, "COMMON")
        val commonTasks = filterTasksByMode(ownTasks, sharedTasks, myUid, "COMMON")
        val commonMonthly = filterMonthlyGoalsByMode(ownMonthlyGoals, sharedMonthlyGoals, myUid, "COMMON")
        val commonWeekly = filterWeeklyGoalsByMode(ownWeeklyGoals, sharedWeeklyGoals, myUid, "COMMON")

        var bothCompleted = 0
        var oneCompleted = 0
        var bothPending = 0
        var oneSkipped = 0
        var myCompletedCount = 0
        var friendCompletedCount = 0

        val totalCommonActivities = commonScheds.size + commonTasks.size
        for (s in commonScheds) {
            val mySt = resolveIndividualStatus("SCHEDULE", s.id, myUid, s.userId, s.status, completions)
            val frSt = if (!friendUid.isNullOrBlank()) {
                resolveIndividualStatus("SCHEDULE", s.id, friendUid, s.userId, s.status, completions)
            } else "PENDING"
            if (mySt == "COMPLETED") myCompletedCount++
            if (frSt == "COMPLETED") friendCompletedCount++
            when (computeCombinedStatus(mySt, frSt)) {
                CombinedCompletionStatus.BOTH_COMPLETED -> bothCompleted++
                CombinedCompletionStatus.ONE_COMPLETED -> oneCompleted++
                CombinedCompletionStatus.BOTH_PENDING -> bothPending++
                CombinedCompletionStatus.ONE_SKIPPED -> oneSkipped++
            }
        }
        for (t in commonTasks) {
            val mySt = resolveIndividualStatus("TASK", t.id, myUid, t.userId, t.status, completions)
            val frSt = if (!friendUid.isNullOrBlank()) {
                resolveIndividualStatus("TASK", t.id, friendUid, t.userId, t.status, completions)
            } else "PENDING"
            if (mySt == "COMPLETED") myCompletedCount++
            if (frSt == "COMPLETED") friendCompletedCount++
            when (computeCombinedStatus(mySt, frSt)) {
                CombinedCompletionStatus.BOTH_COMPLETED -> bothCompleted++
                CombinedCompletionStatus.ONE_COMPLETED -> oneCompleted++
                CombinedCompletionStatus.BOTH_PENDING -> bothPending++
                CombinedCompletionStatus.ONE_SKIPPED -> oneSkipped++
            }
        }

        val myCommonPct = if (totalCommonActivities == 0) 0 else ((myCompletedCount * 100) / totalCommonActivities).coerceIn(0, 100)
        val friendCommonPct = if (totalCommonActivities == 0) 0 else ((friendCompletedCount * 100) / totalCommonActivities).coerceIn(0, 100)

        // Common Goals overall progress (average across both users' independent completion on common monthly & weekly goals)
        val totalSharedGoals = commonMonthly.size + commonWeekly.size
        var sharedGoalSum = 0.0
        for (g in commonMonthly) {
            val target = g.targetValue.coerceAtLeast(0.1)
            val myVal = resolveIndividualProgressValue("MONTHLY_GOAL", g.id, myUid, g.userId, g.completedValue, completions)
            val myRatio = (myVal / target).coerceIn(0.0, 1.0)
            val frRatio = if (!friendUid.isNullOrBlank()) {
                val frVal = resolveIndividualProgressValue("MONTHLY_GOAL", g.id, friendUid, g.userId, g.completedValue, completions)
                (frVal / target).coerceIn(0.0, 1.0)
            } else myRatio
            sharedGoalSum += (myRatio + frRatio) / 2.0
        }
        for (w in commonWeekly) {
            val target = w.targetValue.coerceAtLeast(0.1)
            val myVal = resolveIndividualProgressValue("WEEKLY_GOAL", w.id, myUid, w.userId, w.completedValue, completions)
            val myRatio = (myVal / target).coerceIn(0.0, 1.0)
            val frRatio = if (!friendUid.isNullOrBlank()) {
                val frVal = resolveIndividualProgressValue("WEEKLY_GOAL", w.id, friendUid, w.userId, w.completedValue, completions)
                (frVal / target).coerceIn(0.0, 1.0)
            } else myRatio
            sharedGoalSum += (myRatio + frRatio) / 2.0
        }
        val overallSharedGoalPct = if (totalSharedGoals > 0) {
            ((sharedGoalSum / totalSharedGoals) * 100.0).toInt().coerceIn(0, 100)
        } else if (totalCommonActivities > 0) {
            ((myCommonPct + friendCommonPct) / 2).coerceIn(0, 100)
        } else 0

        return ThreeModeProgressSummary(
            myProgress = myBlock,
            friendProgress = friendBlock,
            commonProgress = CommonProgressBlock(
                totalSharedActivities = totalCommonActivities,
                bothCompleted = bothCompleted,
                oneCompleted = oneCompleted,
                bothPending = bothPending,
                oneSkipped = oneSkipped,
                myCompletedCount = myCompletedCount,
                friendCompletedCount = friendCompletedCount,
                myCompletionPct = myCommonPct,
                friendCompletionPct = friendCommonPct,
                totalSharedGoals = totalSharedGoals,
                overallSharedGoalProgressPct = overallSharedGoalPct
            )
        )
    }

    private fun buildPersonalBlock(name: String, dash: PlanningDashboardSummary): PersonalProgressBlock {
        val schedPct = if (dash.todayScheduleTotal == 0) 0f else dash.todayScheduleCompleted.toFloat() / dash.todayScheduleTotal
        val taskPct = if (dash.todayTotalTasks == 0) 0f else dash.todayCompletedTasks.toFloat() / dash.todayTotalTasks
        val weekPct = (dash.thisWeekProgress * 100f).toInt().coerceIn(0, 100)
        val monthPct = (dash.thisMonthProgress * 100f).toInt().coerceIn(0, 100)
        val components = buildList {
            if (dash.todayScheduleTotal > 0) add(schedPct)
            if (dash.todayTotalTasks > 0) add(taskPct)
            if (dash.thisWeekGoals.isNotEmpty()) add(dash.thisWeekProgress)
            if (dash.thisMonthGoals.isNotEmpty()) add(dash.thisMonthProgress)
        }
        val overallPct = if (components.isEmpty()) 0 else ((components.average() * 100.0).toInt().coerceIn(0, 100))
        return PersonalProgressBlock(
            displayName = name,
            todaySchedulesDone = dash.todayScheduleCompleted,
            todaySchedulesTotal = dash.todayScheduleTotal,
            todayTasksDone = dash.todayCompletedTasks,
            todayTasksTotal = dash.todayTotalTasks,
            weeklyGoalsProgressPct = weekPct,
            monthlyGoalsProgressPct = monthPct,
            overallProgressPct = overallPct
        )
    }
}
