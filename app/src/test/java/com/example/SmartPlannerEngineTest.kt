package com.example

import com.example.data.local.GoalSubtaskEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.RoutineVersionEntity
import com.example.data.model.DailySchedule
import com.example.data.model.MonthlyGoal
import com.example.data.model.TaskItem
import com.example.util.HabitCellState
import com.example.util.RoutineChangeEffectiveMode
import com.example.util.SmartCalendarFilter
import com.example.util.SmartPlannerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartPlannerEngineTest {

    @Test
    fun `monthDays handles 28 29 30 and 31 days accurately`() {
        assertEquals(28, SmartPlannerEngine.daysInMonth(2027, 2))
        assertEquals(29, SmartPlannerEngine.daysInMonth(2024, 2)) // leap year
        assertEquals(30, SmartPlannerEngine.daysInMonth(2027, 4))
        assertEquals(31, SmartPlannerEngine.daysInMonth(2027, 1))
        assertEquals(29, SmartPlannerEngine.monthDates(2024, 2).size)
        assertEquals("2024-02-29", SmartPlannerEngine.monthDates(2024, 2).last())
    }

    @Test
    fun `habit cell cycles strictly NOT_MARKED to COMPLETED to NOT_COMPLETED to NOT_MARKED`() {
        val s0 = HabitCellState.NOT_MARKED
        val s1 = s0.next()
        val s2 = s1.next()
        val s3 = s2.next()
        assertEquals(HabitCellState.COMPLETED, s1)
        assertEquals("✓", s1.symbol)
        assertEquals(HabitCellState.NOT_COMPLETED, s2)
        assertEquals("✕", s2.symbol)
        assertEquals(HabitCellState.NOT_MARKED, s3)
        assertEquals("–", s3.symbol)
    }

    @Test
    fun `monthly habit stats never auto mark blank dates as completed`() {
        val wakeUp = DailySchedule(
            id = "sched_wake",
            userId = "u1",
            title = "Wake Up 4 AM",
            startTime = "04:00 AM",
            endTime = "04:30 AM",
            recordDate = "2027-01-01",
            repeatDays = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)
        )
        val logs = listOf(
            HabitLogEntity("u1", "sched_wake", "2027-01-01", "COMPLETED"),
            HabitLogEntity("u1", "sched_wake", "2027-01-02", "COMPLETED"),
            HabitLogEntity("u1", "sched_wake", "2027-01-03", "NOT_COMPLETED")
        )
        val stats = SmartPlannerEngine.computeMonthlyHabitStats(
            schedule = wakeUp,
            versions = emptyList(),
            logsForOwner = logs,
            year = 2027,
            month = 1,
            referenceDateIso = "2027-01-10"
        )
        assertEquals(31, stats.totalTrackedDays)
        assertEquals(2, stats.completedDays)
        assertEquals(1, stats.missedDays)
        assertEquals(28, stats.unmarkedDays)
        assertEquals(6, stats.completionPercent)
    }

    @Test
    fun `routine timing change history preserves past records across effective date modes`() {
        val base = DailySchedule(
            id = "sched_1",
            userId = "u1",
            title = "Wake Up",
            startTime = "04:00 AM",
            endTime = "04:30 AM",
            recordDate = "2027-01-01",
            repeatDays = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)
        )
        val effDateNextMonth = SmartPlannerEngine.computeEffectiveDateForChange(
            mode = RoutineChangeEffectiveMode.FROM_NEXT_MONTH,
            todayIso = "2027-01-15",
            selectedDateIso = "2027-01-20",
            currentYear = 2027,
            currentMonth = 1
        )
        assertEquals("2027-02-01", effDateNextMonth)

        val versions = listOf(
            RoutineVersionEntity("v1", "sched_1", "u1", "2027-01-01", "Wake Up", "04:00 AM", "04:30 AM", "1,2,3,4,5,6,7", true, 100L),
            RoutineVersionEntity("v2", "sched_1", "u1", "2027-02-01", "Wake Up", "05:00 AM", "05:30 AM", "1,2,3,4,5,6,7", true, 200L)
        )
        assertEquals("04:00 AM", SmartPlannerEngine.resolveEffectiveRoutine(base, versions, "2027-01-25").startTime)
        assertEquals("05:00 AM", SmartPlannerEngine.resolveEffectiveRoutine(base, versions, "2027-02-01").startTime)
        assertEquals("05:00 AM", SmartPlannerEngine.resolveEffectiveRoutine(base, versions, "2027-02-14").startTime)
    }

    @Test
    fun `date range task spans calendar as ONE task and detects overdue accurately`() {
        val fileTask = TaskItem(
            id = "t_range_1",
            userId = "u1",
            title = "Complete College File",
            recordDate = "2027-01-03",
            startDate = "2027-01-03",
            deadlineDate = "2027-01-07",
            status = "PENDING"
        )
        assertTrue(SmartPlannerEngine.isDateRangeTask(fileTask))
        assertTrue(SmartPlannerEngine.isTaskActiveOnDate(fileTask, "2027-01-03"))
        assertTrue(SmartPlannerEngine.isTaskActiveOnDate(fileTask, "2027-01-05"))
        assertTrue(SmartPlannerEngine.isTaskActiveOnDate(fileTask, "2027-01-07"))
        assertFalse(SmartPlannerEngine.isTaskActiveOnDate(fileTask, "2027-01-08"))

        val sectionsOnDay5 = SmartPlannerEngine.classifyTodoSections(listOf(fileTask), today = "2027-01-05")
        assertEquals(1, sectionsOnDay5.dateRangeTasks.size)
        assertEquals(1, sectionsOnDay5.todayTasks.size)
        assertEquals(0, sectionsOnDay5.overdueTasks.size)

        val sectionsOnDay9 = SmartPlannerEngine.classifyTodoSections(listOf(fileTask), today = "2027-01-09")
        assertEquals(1, sectionsOnDay9.overdueTasks.size)
        assertEquals(0, sectionsOnDay9.completedTasks.size)
    }

    @Test
    fun `goal subtasks calculate percentage and completion accurately`() {
        val subtasks = listOf(
            GoalSubtaskEntity("s1", "g1", "u1", "Hindi File", true, 0),
            GoalSubtaskEntity("s2", "g1", "u1", "English File", true, 1),
            GoalSubtaskEntity("s3", "g1", "u1", "Practical File", false, 2),
            GoalSubtaskEntity("s4", "g1", "u1", "Final Checking", false, 3)
        )
        val pHalf = SmartPlannerEngine.buildGoalSubtaskProgress(subtasks)
        assertEquals(2, pHalf.completedCount)
        assertEquals(4, pHalf.totalCount)
        assertEquals(50, pHalf.progressPercent)
        assertFalse(pHalf.allCompleted)

        val allDone = subtasks.map { it.copy(completed = true) }
        val pFull = SmartPlannerEngine.buildGoalSubtaskProgress(allDone)
        assertEquals(100, pFull.progressPercent)
        assertTrue(pFull.allCompleted)
    }

    @Test
    fun `smart calendar applies filters and independent common user habit logs`() {
        val sched = DailySchedule(
            id = "sc1", userId = "u1", title = "Study", startTime = "06:00 PM", endTime = "08:00 PM",
            recordDate = "2027-01-01", repeatDays = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L), planningScope = "COMMON"
        )
        val doneTask = TaskItem(id = "t1", userId = "u1", title = "Done", recordDate = "2027-01-05", status = "COMPLETED")
        val pendingTask = TaskItem(id = "t2", userId = "u1", title = "Pending", recordDate = "2027-01-05", status = "PENDING")
        val goal = MonthlyGoal(id = "mg1", userId = "u1", title = "Finish Book", startDate = "2027-01-05", endDate = "2027-01-31")
        val userALogs = listOf(HabitLogEntity("userA", "sc1", "2027-01-05", "COMPLETED"))
        val userBLogs = listOf(HabitLogEntity("userB", "sc1", "2027-01-05", "NOT_COMPLETED"))

        val dayAllA = SmartPlannerEngine.buildSmartCalendarDay(
            "2027-01-05", true, listOf(sched), emptyList(), userALogs,
            listOf(doneTask, pendingTask), listOf(goal), emptyList(), "2027-01-05", SmartCalendarFilter.ALL
        )
        assertTrue(dayAllA.hasBlueSchedule)
        assertTrue(dayAllA.hasGreenCompleted)
        assertTrue(dayAllA.hasOrangePending)
        assertTrue(dayAllA.hasPurpleGoal)
        assertEquals(HabitCellState.COMPLETED, dayAllA.habitStatesByScheduleId["sc1"])

        val dayAllB = SmartPlannerEngine.buildSmartCalendarDay(
            "2027-01-05", true, listOf(sched), emptyList(), userBLogs,
            listOf(doneTask, pendingTask), listOf(goal), emptyList(), "2027-01-05", SmartCalendarFilter.ALL
        )
        assertEquals(HabitCellState.NOT_COMPLETED, dayAllB.habitStatesByScheduleId["sc1"])

        val dayCompletedOnly = SmartPlannerEngine.buildSmartCalendarDay(
            "2027-01-05", true, listOf(sched), emptyList(), userALogs,
            listOf(doneTask, pendingTask), listOf(goal), emptyList(), "2027-01-05", SmartCalendarFilter.COMPLETED
        )
        assertEquals(1, dayCompletedOnly.tasks.size)
        assertEquals("t1", dayCompletedOnly.tasks.first().id)

        val dayPendingOnly = SmartPlannerEngine.buildSmartCalendarDay(
            "2027-01-05", true, listOf(sched), emptyList(), userBLogs,
            listOf(doneTask, pendingTask), listOf(goal), emptyList(), "2027-01-05", SmartCalendarFilter.PENDING
        )
        assertEquals(1, dayPendingOnly.tasks.size)
        assertEquals("t2", dayPendingOnly.tasks.first().id)
    }

    @Test
    fun `filterSchedulesByMode BOTH merges own common and friend shared sorted chronologically`() {
        val myWake = DailySchedule(
            id = "s_my_wake", userId = "me", title = "Wake Up",
            startTime = "05:00 AM", endTime = "05:30 AM", planningScope = "PERSONAL", privateOnly = true
        )
        val myCommonStudy = DailySchedule(
            id = "s_common", userId = "me", title = "Common Study",
            startTime = "06:00 PM", endTime = "07:00 PM", planningScope = "COMMON"
        )
        val friendMorningRun = DailySchedule(
            id = "s_friend_run", userId = "friend", title = "Morning Run",
            startTime = "06:30 AM", endTime = "07:00 AM", planningScope = "PERSONAL", privateOnly = false
        )
        val friendSecret = DailySchedule(
            id = "s_friend_secret", userId = "friend", title = "Private Diary",
            startTime = "09:00 PM", endTime = "09:30 PM", planningScope = "PERSONAL", privateOnly = true
        )
        val friendCommonDup = myCommonStudy.copy(title = "Common Study Echo")

        val merged = com.example.util.GoalPlanningEngine.filterSchedulesByMode(
            own = listOf(myWake, myCommonStudy),
            shared = listOf(friendCommonDup, friendMorningRun, friendSecret),
            myUid = "me",
            mode = "BOTH"
        )

        assertEquals(listOf("s_my_wake", "s_friend_run", "s_common"), merged.map { it.id })
        assertEquals("Common Study", merged.first { it.id == "s_common" }.title)
        assertFalse(merged.any { it.id == "s_friend_secret" })
    }

    @Test
    fun `filterTasksByMode BOTH includes own common and friend shared while hiding friend private`() {
        val myTask = TaskItem(id = "t_my", userId = "me", title = "My Assignment", planningScope = "PERSONAL", privateOnly = true)
        val commonTask = TaskItem(id = "t_common", userId = "friend", title = "Shared Notes", planningScope = "COMMON")
        val friendShared = TaskItem(id = "t_f_pub", userId = "friend", title = "Friend Gym", planningScope = "PERSONAL", privateOnly = false)
        val friendPrivate = TaskItem(id = "t_f_priv", userId = "friend", title = "Friend Secret", planningScope = "PERSONAL", privateOnly = true)

        val merged = com.example.util.GoalPlanningEngine.filterTasksByMode(
            own = listOf(myTask),
            shared = listOf(commonTask, friendShared, friendPrivate),
            myUid = "me",
            mode = "BOTH"
        )

        assertEquals(setOf("t_my", "t_common", "t_f_pub"), merged.map { it.id }.toSet())
        assertFalse(merged.any { it.id == "t_f_priv" })
    }
}
