package com.example.util

import com.example.data.model.DailySchedule
import com.example.data.model.GoalStatus
import com.example.data.model.MonthlyGoal
import com.example.data.model.TaskItem
import com.example.data.model.WeeklyGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalPlanningEngineTest {

    @Test
    fun calendarWeeksForMonth_handles4_5_and_6_weekMonths_andLeapYear() {
        // Explicit Monday-first (weekStartDay = 1): Feb 2021 starts on Mon Feb 1 and ends Sun Feb 28 -> exact 4 weeks
        val feb2021 = GoalPlanningEngine.calendarWeeksForMonth(2021, 2, weekStartDay = 1)
        assertEquals(4, feb2021.size)
        assertEquals("2021-02-01", feb2021.first().startDate)
        assertEquals("2021-02-28", feb2021.last().endDate)

        // Dec 2026 starts on Tue Dec 1 and ends Thu Dec 31 -> 5 weeks clamped to month boundaries
        val dec2026 = GoalPlanningEngine.calendarWeeksForMonth(2026, 12, weekStartDay = 1)
        assertEquals(5, dec2026.size)
        assertEquals("2026-12-01", dec2026[0].startDate)
        assertEquals("2026-12-06", dec2026[0].endDate)
        assertEquals("2026-12-07", dec2026[1].startDate)
        assertEquals("2026-12-31", dec2026.last().endDate)

        // Aug 2026 starts on Sat Aug 1 (2 days in week 1) and ends Mon Aug 31 -> 6 calendar weeks!
        val aug2026 = GoalPlanningEngine.calendarWeeksForMonth(2026, 8, weekStartDay = 1)
        assertEquals(6, aug2026.size)
        assertEquals("2026-08-01", aug2026.first().startDate)
        assertEquals("2026-08-02", aug2026.first().endDate)
        assertEquals("2026-08-31", aug2026.last().startDate)
        assertEquals("2026-08-31", aug2026.last().endDate)

        // Leap year Feb 2024 ends on Feb 29
        val feb2024 = GoalPlanningEngine.calendarWeeksForMonth(2024, 2, weekStartDay = 1)
        assertEquals("2024-02-29", feb2024.last().endDate)
    }

    @Test
    fun sundayFirstAndCustomWeekStartDay_alignsWeeksAndCalendarGrid() {
        // Default weekStartDay = 7 (Sunday..Saturday): Wed 2026-12-30 -> Sun 2026-12-27 .. Sat 2027-01-02
        val sunWeek = GoalPlanningEngine.weekDatesContaining("2026-12-30")
        assertEquals("2026-12-27", sunWeek.first())
        assertEquals("2027-01-02", sunWeek.last())
        assertEquals(listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"), GoalPlanningEngine.weekdayLabelsForStart(7))

        // Dec 2026 default Sunday-first grid: starts Sun 2026-11-29 (leading 2 days for Tue Dec 1)
        val decGrid = GoalPlanningEngine.monthCalendarGridDates(2026, 12)
        assertEquals(0, decGrid.size % 7)
        assertEquals("2026-11-29", decGrid.first().first)
        assertFalse(decGrid.first().second)
        assertEquals("2027-01-02", decGrid.last().first)

        // Custom Saturday-first (weekStartDay = 6): Wed 2026-12-30 -> Sat 2026-12-26 .. Fri 2027-01-01
        val satWeek = GoalPlanningEngine.weekDatesContaining("2026-12-30", weekStartDay = 6)
        assertEquals("2026-12-26", satWeek.first())
        assertEquals("2027-01-01", satWeek.last())
        assertEquals("Sat", GoalPlanningEngine.weekStartDayLabel(6))

        // Dec 2026 Sunday-first calendarWeeksForMonth: Tue Dec 1 .. Sat Dec 5 = Week 1
        val decSunWeeks = GoalPlanningEngine.calendarWeeksForMonth(2026, 12)
        assertEquals("2026-12-01", decSunWeeks[0].startDate)
        assertEquals("2026-12-05", decSunWeeks[0].endDate)
        assertEquals("2026-12-06", decSunWeeks[1].startDate)
    }

    @Test
    fun monthlyWeeklyDailyRollup_preventsDoubleCounting_andSupportsIndependentItems() {
        val monthly = MonthlyGoal(
            id = "mg1",
            title = "Complete Paper 1",
            targetYear = 2026,
            targetMonth = 12,
            startDate = "2026-12-01",
            endDate = "2026-12-31",
            targetValue = 4.0
        )
        val week1 = WeeklyGoal(
            id = "wg1",
            monthlyGoalId = "mg1",
            title = "Unit 1",
            targetYear = 2026,
            targetMonth = 12,
            weekIndex = 1,
            weekStartDate = "2026-12-01",
            weekEndDate = "2026-12-06",
            deadlineDate = "2026-12-06"
        )
        val week2 = WeeklyGoal(
            id = "wg2",
            monthlyGoalId = "mg1",
            title = "Unit 2",
            targetYear = 2026,
            targetMonth = 12,
            weekIndex = 2,
            weekStartDate = "2026-12-07",
            weekEndDate = "2026-12-13",
            deadlineDate = "2026-12-13"
        )
        val independentWeek = WeeklyGoal(
            id = "wg_ind",
            monthlyGoalId = "",
            title = "Independent Fitness Week",
            targetYear = 2026,
            targetMonth = 12,
            weekIndex = 1,
            weekStartDate = "2026-12-01",
            weekEndDate = "2026-12-06"
        )

        val tasks = listOf(
            // Both monthlyGoalId & weeklyGoalId set on same task -> MUST NOT be double-counted!
            TaskItem(id = "t1", title = "Read Topic 1", recordDate = "2026-12-02", status = "COMPLETED", monthlyGoalId = "mg1", weeklyGoalId = "wg1"),
            TaskItem(id = "t2", title = "Revise Topic 1", recordDate = "2026-12-03", status = "PENDING", monthlyGoalId = "mg1", weeklyGoalId = "wg1"),
            // Duplicate ID in list -> deduplicated
            TaskItem(id = "t1", title = "Read Topic 1", recordDate = "2026-12-02", status = "COMPLETED", monthlyGoalId = "mg1", weeklyGoalId = "wg1"),
            // Week 2 task completed
            TaskItem(id = "t3", title = "Finish Unit 2", recordDate = "2026-12-08", status = "COMPLETED", monthlyGoalId = "mg1", weeklyGoalId = "wg2"),
            // Independent task -> must not pollute mg1 or wg1
            TaskItem(id = "t_ind", title = "Buy Groceries", recordDate = "2026-12-02", status = "COMPLETED")
        )

        val w1Metrics = GoalPlanningEngine.computeWeeklyGoalMetrics(week1, tasks, "2026-12-04")
        assertTrue(w1Metrics.usesLinkedTasks)
        assertEquals(2, w1Metrics.linkedTasksCount)
        assertEquals(1, w1Metrics.completedTasksCount)
        assertEquals(1, w1Metrics.remainingTasksCount)
        assertEquals(50, w1Metrics.progressPercent)
        assertEquals(GoalStatus.IN_PROGRESS, w1Metrics.effectiveStatus)

        val w2Metrics = GoalPlanningEngine.computeWeeklyGoalMetrics(week2, tasks, "2026-12-08")
        assertEquals(100, w2Metrics.progressPercent)
        assertEquals(GoalStatus.COMPLETED, w2Metrics.effectiveStatus)

        // Independent weekly goal with no linked tasks falls back to manual progress
        val wIndMetrics = GoalPlanningEngine.computeWeeklyGoalMetrics(independentWeek.copy(targetValue = 2.0, completedValue = 1.0), tasks, "2026-12-04")
        assertFalse(wIndMetrics.usesLinkedTasks)
        assertEquals(50, wIndMetrics.progressPercent)

        // Monthly rollup: average of week1 (50%) and week2 (100%) = 75%, linkedTasksCount = 3 (no double count!)
        val mMetrics = GoalPlanningEngine.computeMonthlyGoalMetrics(monthly, listOf(week1, week2, independentWeek), tasks, "2026-12-08")
        assertTrue(mMetrics.usesChildRollup)
        assertEquals(2, mMetrics.linkedWeeklyGoalsCount)
        assertEquals(1, mMetrics.completedWeeklyGoalsCount)
        assertEquals(3, mMetrics.linkedTasksCount)
        assertEquals(2, mMetrics.completedTasksCount)
        assertEquals(75, mMetrics.progressPercent)
        assertEquals(GoalStatus.IN_PROGRESS, mMetrics.effectiveStatus)
    }

    @Test
    fun autoCarryForward_movesOnlyOverdueUnfinishedTasks_preservesMetadata_neverMovesCompletedOrSkipped() {
        val today = "2026-12-15"
        val tasks = listOf(
            TaskItem(
                id = "t_overdue",
                title = "Complete Unit 1 Notes",
                recordDate = "2026-12-14",
                deadlineDate = "2026-12-14",
                status = "PENDING",
                monthlyGoalId = "mg1",
                weeklyGoalId = "wg1"
            ),
            TaskItem(
                id = "t_done",
                title = "Already Finished",
                recordDate = "2026-12-13",
                status = "COMPLETED"
            ),
            TaskItem(
                id = "t_skipped",
                title = "Intentionally Skipped",
                recordDate = "2026-12-13",
                status = "SKIPPED"
            ),
            TaskItem(
                id = "t_today",
                title = "Scheduled Today",
                recordDate = "2026-12-15",
                status = "PENDING"
            ),
            TaskItem(
                id = "t_future",
                title = "Upcoming Task",
                recordDate = "2026-12-18",
                status = "PENDING"
            )
        )

        val plans = GoalPlanningEngine.planAutoCarryForward(tasks, today)
        assertEquals(1, plans.size)
        val plan = plans.first()
        assertEquals("t_overdue", plan.taskId)
        assertEquals("2026-12-14", plan.fromDate)
        assertEquals("2026-12-15", plan.toDate)
        assertEquals("2026-12-14", plan.preservedOriginalDate)
        assertEquals("2026-12-14", plan.preservedDeadlineDate)
        assertEquals(1L, plan.nextCarryForwardCount)
        assertEquals(listOf("2026-12-14 -> 2026-12-15 (Auto)"), plan.nextHistory)

        // Running carry-forward a second time after applying update produces 0 plans (no duplicates / no loop)
        val updatedTask = tasks.first().copy(
            recordDate = plan.toDate,
            originalRecordDate = plan.preservedOriginalDate,
            deadlineDate = plan.preservedDeadlineDate,
            carryForwardCount = plan.nextCarryForwardCount,
            carryForwardHistory = plan.nextHistory
        )
        assertTrue(GoalPlanningEngine.planAutoCarryForward(listOf(updatedTask), today).isEmpty())
    }

    @Test
    fun organizeTasks_and_filterTasks_supportAll5SectionsAnd6FilterDimensions() {
        val today = "2026-12-15"
        val tasks = listOf(
            TaskItem(id = "t1", title = "Today Study", recordDate = today, category = "STUDY", priority = "HIGH", status = "PENDING", monthlyGoalId = "mg1", weeklyGoalId = "wg1"),
            TaskItem(id = "t2", title = "Upcoming Health", recordDate = "2026-12-17", category = "HEALTH", priority = "LOW", status = "PENDING"),
            TaskItem(id = "t3", title = "Overdue Work", recordDate = "2026-12-12", category = "WORK", priority = "HIGH", status = "PENDING"),
            TaskItem(id = "t4", title = "Done Study", recordDate = today, category = "STUDY", priority = "MEDIUM", status = "COMPLETED", completedDate = today)
        )

        val sections = GoalPlanningEngine.organizeTasks(tasks, today)
        assertEquals(2, sections.todayTasks.size)
        assertEquals(1, sections.upcomingTasks.size)
        assertEquals(1, sections.overdueTasks.size)
        assertEquals(1, sections.completedTasks.size)
        assertEquals(2, sections.pendingTasks.size)

        val filtered = GoalPlanningEngine.filterTasks(
            tasks = tasks,
            criteria = TaskFilterCriteria(category = "STUDY", priority = "HIGH", monthlyGoalId = "mg1", weeklyGoalId = "wg1"),
            today = today
        )
        assertEquals(1, filtered.size)
        assertEquals("t1", filtered.first().id)
    }

    @Test
    fun scheduleOverlapDetection_andClassification_workAccurately() {
        val s1 = DailySchedule(id = "s1", title = "Study", recordDate = "2026-12-15", startTime = "10:00 AM", endTime = "11:30 AM", status = "PENDING")
        val s2 = DailySchedule(id = "s2", title = "Conflict Call", recordDate = "2026-12-15", startTime = "11:00 AM", endTime = "12:00 PM", status = "PENDING")
        val s3 = DailySchedule(id = "s3", title = "Lunch", recordDate = "2026-12-15", startTime = "02:00 PM", endTime = "03:00 PM", status = "COMPLETED")

        val overlaps = GoalPlanningEngine.detectScheduleOverlaps(listOf(s1, s2, s3))
        assertEquals(setOf("s1", "s2"), overlaps)

        assertEquals(ScheduleBucket.COMPLETED, GoalPlanningEngine.classifyScheduleItem(s3, "2026-12-15", "2026-12-15", 10 * 60))
        assertEquals(ScheduleBucket.UPCOMING, GoalPlanningEngine.classifyScheduleItem(s1, "2026-12-15", "2026-12-15", 10 * 60))
        assertEquals(ScheduleBucket.MISSED, GoalPlanningEngine.classifyScheduleItem(s1, "2026-12-15", "2026-12-15", 12 * 60))
    }

    @Test
    fun calendarSummary_and_dashboardSummary_aggregateAcrossAll4Tiers() {
        val today = "2026-12-15"
        val mg = MonthlyGoal(id = "mg1", title = "Dec Study", targetYear = 2026, targetMonth = 12, startDate = "2026-12-01", endDate = "2026-12-31")
        val wg = WeeklyGoal(id = "wg3", monthlyGoalId = "mg1", title = "Unit 3", targetYear = 2026, targetMonth = 12, weekIndex = 3, weekStartDate = "2026-12-14", weekEndDate = "2026-12-20", deadlineDate = "2026-12-15")
        val t = TaskItem(id = "t1", title = "Read Ch 3", recordDate = today, status = "COMPLETED", monthlyGoalId = "mg1", weeklyGoalId = "wg3")
        val s = DailySchedule(id = "s1", title = "Study Slot", recordDate = today, startTime = "10:00 AM", endTime = "11:00 AM", status = "COMPLETED", linkedTaskId = "t1", linkedTaskTitle = "Read Ch 3")

        val daySummary = GoalPlanningEngine.buildCalendarDaySummary(today, true, listOf(mg), listOf(wg), listOf(t), listOf(s), today)
        assertTrue(daySummary.hasGoals)
        assertTrue(daySummary.hasTasks)
        assertTrue(daySummary.hasSchedules)
        assertFalse(daySummary.hasOverdue)
        assertEquals(2, daySummary.completedItemsCount)

        val dash = GoalPlanningEngine.buildPlanningDashboardSummary(today, listOf(mg), listOf(wg), listOf(t), listOf(s))
        assertEquals(1, dash.todayCompletedTasks)
        assertEquals(1, dash.todayScheduleCompleted)
        assertEquals(1.0f, dash.thisWeekProgress, 0.001f)
        assertEquals(1.0f, dash.thisMonthProgress, 0.001f)
        assertEquals(1, dash.thisMonthCompletedGoals)
    }

    @Test
    fun threeModeFiltering_enforcesPrivateIsolation_andSeparatesPersonalFriendCommon() {
        val myUid = "alice"
        val friendUid = "bob"
        val ownSchedules = listOf(
            DailySchedule(id = "s_my_priv", userId = myUid, title = "My Private", recordDate = "2026-12-15", planningScope = "PERSONAL", privateOnly = true, sharingPermission = "PRIVATE"),
            DailySchedule(id = "s_my_pub", userId = myUid, title = "My Shared", recordDate = "2026-12-15", planningScope = "PERSONAL", privateOnly = false, sharingPermission = "SHARED"),
            DailySchedule(id = "s_common", userId = myUid, title = "Common Yoga", recordDate = "2026-12-15", planningScope = "COMMON", privateOnly = false, sharingPermission = "SHARED")
        )
        val sharedSchedules = listOf(
            DailySchedule(id = "s_friend_priv", userId = friendUid, title = "Friend Private", recordDate = "2026-12-15", planningScope = "PERSONAL", privateOnly = true, sharingPermission = "PRIVATE"),
            DailySchedule(id = "s_friend_pub", userId = friendUid, title = "Friend Shared", recordDate = "2026-12-15", planningScope = "PERSONAL", privateOnly = false, sharingPermission = "SHARED"),
            DailySchedule(id = "s_common_from_friend", userId = friendUid, title = "Common Study", recordDate = "2026-12-15", planningScope = "COMMON", privateOnly = false, sharingPermission = "SHARED")
        )

        val myList = GoalPlanningEngine.filterSchedulesByMode(ownSchedules, sharedSchedules, myUid, "MY")
        val friendList = GoalPlanningEngine.filterSchedulesByMode(ownSchedules, sharedSchedules, myUid, "FRIEND")
        val commonList = GoalPlanningEngine.filterSchedulesByMode(ownSchedules, sharedSchedules, myUid, "COMMON")

        assertEquals(listOf("s_my_priv", "s_my_pub"), myList.map { it.id })
        // Friend's privateOnly activity MUST NEVER appear in Friend mode!
        assertEquals(listOf("s_friend_pub"), friendList.map { it.id })
        assertEquals(listOf("s_common", "s_common_from_friend"), commonList.map { it.id })
    }

    @Test
    fun independentSharedCompletion_andCombinedStatuses_workWithoutCollision() {
        val myUid = "alice"
        val friendUid = "bob"
        assertEquals("SCHEDULE_s1_alice", GoalPlanningEngine.deterministicCompletionId("SCHEDULE", "s1", myUid))
        assertEquals("SCHEDULE_s1_bob", GoalPlanningEngine.deterministicCompletionId("SCHEDULE", "s1", friendUid))

        val records = listOf(
            com.example.data.model.SharedCompletionRecord(
                id = "SCHEDULE_s1_alice",
                userId = myUid,
                itemType = "SCHEDULE",
                itemId = "s1",
                status = "COMPLETED",
                progressValue = 1.0
            ),
            com.example.data.model.SharedCompletionRecord(
                id = "SCHEDULE_s1_bob",
                userId = friendUid,
                itemType = "SCHEDULE",
                itemId = "s1",
                status = "PENDING",
                progressValue = 0.0
            )
        )

        val myStat = GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", "s1", myUid, myUid, "PENDING", records)
        val friendStat = GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", "s1", friendUid, myUid, "PENDING", records)
        assertEquals("COMPLETED", myStat)
        assertEquals("PENDING", friendStat)

        assertEquals(com.example.data.model.CombinedCompletionStatus.ONE_COMPLETED, GoalPlanningEngine.computeCombinedStatus("COMPLETED", "PENDING"))
        assertEquals(com.example.data.model.CombinedCompletionStatus.BOTH_COMPLETED, GoalPlanningEngine.computeCombinedStatus("COMPLETED", "COMPLETED"))
        assertEquals(com.example.data.model.CombinedCompletionStatus.ONE_SKIPPED, GoalPlanningEngine.computeCombinedStatus("SKIPPED", "PENDING"))
        assertEquals(com.example.data.model.CombinedCompletionStatus.BOTH_PENDING, GoalPlanningEngine.computeCombinedStatus("PENDING", "PENDING"))
    }

    @Test
    fun crossModeConflictDetection_andThreeModeProgressDashboard_computeIndependently() {
        val today = "2026-12-15"
        val myUid = "alice"
        val friendUid = "bob"

        val mySched = DailySchedule(id = "s_my", userId = myUid, title = "Personal Reading", recordDate = today, startTime = "10:00 AM", endTime = "11:00 AM", status = "COMPLETED", planningScope = "PERSONAL")
        val friendSched = DailySchedule(id = "s_fr", userId = friendUid, title = "Friend Gym", recordDate = today, startTime = "06:00 PM", endTime = "07:00 PM", status = "PENDING", planningScope = "PERSONAL", sharingPermission = "SHARED")
        val commonSched = DailySchedule(id = "s_com", userId = myUid, title = "Common Study", recordDate = today, startTime = "10:30 AM", endTime = "11:30 AM", status = "PENDING", planningScope = "COMMON", sharingPermission = "SHARED")

        // Personal 10:00–11:00 overlaps Common 10:30–11:30
        val conflicts = GoalPlanningEngine.detectCrossModeConflicts(listOf(mySched), listOf(commonSched))
        assertEquals(setOf("s_my", "s_com"), conflicts)

        val completions = listOf(
            com.example.data.model.SharedCompletionRecord(id = "SCHEDULE_s_com_alice", userId = myUid, itemType = "SCHEDULE", itemId = "s_com", status = "COMPLETED", progressValue = 1.0),
            com.example.data.model.SharedCompletionRecord(id = "SCHEDULE_s_com_bob", userId = friendUid, itemType = "SCHEDULE", itemId = "s_com", status = "PENDING", progressValue = 0.0)
        )

        val summary = GoalPlanningEngine.buildThreeModeProgressSummary(
            today = today,
            myUid = myUid,
            myName = "Alice",
            friendUid = friendUid,
            friendName = "Bob",
            ownSchedules = listOf(mySched, commonSched),
            sharedSchedules = listOf(friendSched, commonSched),
            ownTasks = emptyList(),
            sharedTasks = emptyList(),
            ownMonthlyGoals = emptyList(),
            sharedMonthlyGoals = emptyList(),
            ownWeeklyGoals = emptyList(),
            sharedWeeklyGoals = emptyList(),
            completions = completions
        )

        // My personal: 1/1 = 100%
        assertEquals(1, summary.myProgress.todaySchedulesDone)
        assertEquals(1, summary.myProgress.todaySchedulesTotal)
        assertEquals(100, summary.myProgress.overallProgressPct)

        // Friend personal: 0/1 = 0% (strictly separate from My progress!)
        assertEquals(0, summary.friendProgress?.todaySchedulesDone)
        assertEquals(1, summary.friendProgress?.todaySchedulesTotal)
        assertEquals(0, summary.friendProgress?.overallProgressPct)

        // Common progress: 1 total shared activity; Alice completed (100%), Bob pending (0%), One Completed = 1
        assertEquals(1, summary.commonProgress.totalSharedActivities)
        assertEquals(1, summary.commonProgress.oneCompleted)
        assertEquals(0, summary.commonProgress.bothCompleted)
        assertEquals(100, summary.commonProgress.myCompletionPct)
        assertEquals(0, summary.commonProgress.friendCompletionPct)
    }

    @Test
    fun mergePersonalAndCommonChronological_sortsByTimeAndDeduplicates() {
        val personal = listOf(
            DailySchedule(id = "p1", userId = "alice", title = "Study", startTime = "06:00 PM", endTime = "07:00 PM", planningScope = "PERSONAL"),
            DailySchedule(id = "p2", userId = "alice", title = "Wake Up", startTime = "05:00 AM", endTime = "05:15 AM", planningScope = "PERSONAL")
        )
        val common = listOf(
            DailySchedule(id = "c1", userId = "bob", title = "Morning Walk", startTime = "06:30 AM", endTime = "07:00 AM", planningScope = "COMMON"),
            DailySchedule(id = "p1", userId = "alice", title = "Study", startTime = "06:00 PM", endTime = "07:00 PM", planningScope = "PERSONAL")
        )
        val merged = GoalPlanningEngine.mergePersonalAndCommonChronological(personal, common)
        assertEquals(listOf("p2", "c1", "p1"), merged.map { it.id })
    }

    @Test
    fun habitKindHeuristic_detectsQuitHabitsCleanly() {
        assertEquals(
            com.example.data.local.HabitKind.QUIT,
            com.example.data.local.HabitKind.fromTitleHeuristic("No Fast Food")
        )
        assertEquals(
            com.example.data.local.HabitKind.QUIT,
            com.example.data.local.HabitKind.fromTitleHeuristic("No Anger")
        )
        assertEquals(
            com.example.data.local.HabitKind.ROUTINE,
            com.example.data.local.HabitKind.fromTitleHeuristic("Morning Study")
        )
    }
}

