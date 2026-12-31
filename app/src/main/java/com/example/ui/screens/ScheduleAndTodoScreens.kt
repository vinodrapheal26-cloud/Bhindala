package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.GoalPlanningPrefs
import com.example.data.local.HabitKind
import com.example.data.model.DailySchedule
import com.example.data.model.GoalCategory
import com.example.data.model.MonthlyGoal
import com.example.data.model.ScheduleStatus
import com.example.data.model.TaskItem
import com.example.data.model.TaskStatus
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.CombinedStatusBadgesRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FriendConnectionCard
import com.example.ui.components.PrivateHiddenNoteBadge
import com.example.ui.components.RequirementSideBadge
import com.example.ui.components.ThreeModeSegmentedSelector
import com.example.ui.i18n.LocalAppStrings
import com.example.util.DateTimeUtils
import com.example.util.GoalPlanningEngine
import com.example.util.ScheduleBucket
import com.example.util.SmartPlannerEngine
import com.example.util.TaskFilterCriteria
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel
import java.util.Calendar

@Composable
fun DailyScheduleScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: (() -> Unit)? = null,
    onOpenPlanning: (Int) -> Unit = {},
    onOpenTodo: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val today = DateTimeUtils.todayDate()
    val myUid = uiState.profile?.userId ?: viewModel.currentUserId
    val friendUid = uiState.friendUserId
    val friendName = uiState.friendDisplayName
    val isConnected = uiState.isFriendConnected

    val nowMinutes = remember {
        val c = Calendar.getInstance()
        c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    val weekStartDay = uiState.planningSettings.weekStartDay.coerceIn(1, 7)
    val context = LocalContext.current
    var habitKindsVersion by remember { mutableStateOf(0) }
    val habitKinds = remember(myUid, habitKindsVersion) {
        GoalPlanningPrefs.loadAllHabitKinds(context, myUid)
    }

    var scheduleMode by remember { mutableStateOf("MY") } // MY (Personal+Common time-sorted), FRIEND (Progress only), COMMON (Shared collab)
    var isEditMode by remember { mutableStateOf(false) } // Default clean View mode; separate Edit icon toggles editing!
    var scheduleSubTab by remember { mutableStateOf("HABIT_GRID") } // HABIT_GRID (Daily/Weekly/Monthly sheet), DAILY_LIST (Time slots), MONTHLY_GOALS
    var viewScope by remember { mutableStateOf("DAILY") } // DAILY, WEEKLY, MONTHLY
    var selectedDate by remember { mutableStateOf(today) }
    val initYm = remember { GoalPlanningEngine.extractYearMonth(today) }
    var trackerYear by remember { mutableStateOf(initYm.first) }
    var trackerMonth by remember { mutableStateOf(initYm.second) }
    var bucketFilter by remember { mutableStateOf("ALL") } // ALL, UPCOMING, COMPLETED, MISSED
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<DailySchedule?>(null) }
    var deletingSchedule by remember { mutableStateOf<DailySchedule?>(null) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<MonthlyGoal?>(null) }
    var deletingGoal by remember { mutableStateOf<MonthlyGoal?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val selectedWeekDates = remember(selectedDate, weekStartDay) { GoalPlanningEngine.weekDatesContaining(selectedDate, weekStartDay) }
    val selectedMonthRange = remember(selectedDate) {
        val (y, m) = GoalPlanningEngine.extractYearMonth(selectedDate)
        GoalPlanningEngine.monthDateRange(y, m)
    }

    val myPersonalAll = remember(uiState.schedules, uiState.sharedSchedules, myUid) {
        GoalPlanningEngine.filterSchedulesByMode(uiState.schedules, uiState.sharedSchedules, myUid, "MY")
    }
    val friendPersonalAll = remember(uiState.schedules, uiState.sharedSchedules, myUid) {
        GoalPlanningEngine.filterSchedulesByMode(uiState.schedules, uiState.sharedSchedules, myUid, "FRIEND")
    }
    val commonAll = remember(uiState.schedules, uiState.sharedSchedules, myUid) {
        GoalPlanningEngine.filterSchedulesByMode(uiState.schedules, uiState.sharedSchedules, myUid, "COMMON")
    }
    // Unified My Personal + Common schedule sorted chronologically by start time!
    val myPlusCommonSorted = remember(myPersonalAll, commonAll) {
        GoalPlanningEngine.mergePersonalAndCommonChronological(myPersonalAll, commonAll)
    }
    // Unified Common + You + Friend collaboration view
    val unifiedCommonAll = remember(uiState.schedules, uiState.sharedSchedules, myUid) {
        GoalPlanningEngine.filterSchedulesByMode(uiState.schedules, uiState.sharedSchedules, myUid, "BOTH")
    }

    val activeSource = when (scheduleMode) {
        "FRIEND" -> friendPersonalAll
        "COMMON" -> if (isConnected) unifiedCommonAll else commonAll
        else -> myPlusCommonSorted
    }

    val scopedItems = remember(activeSource, viewScope, selectedDate, selectedWeekDates, selectedMonthRange) {
        when (viewScope) {
            "DAILY" -> GoalPlanningEngine.schedulesForDate(activeSource, selectedDate)
            "WEEKLY" -> activeSource
                .filter { s ->
                    (s.recordDate >= selectedWeekDates.first() && s.recordDate <= selectedWeekDates.last()) ||
                        s.repeatDays.isNotEmpty()
                }
                .distinctBy { it.id }
                .sortedWith(compareBy({ it.recordDate }, { DateTimeUtils.parseTimeMinutes(it.startTime) ?: 0 }))
            else -> activeSource
                .filter { s ->
                    (s.recordDate >= selectedMonthRange.first && s.recordDate <= selectedMonthRange.second) ||
                        s.repeatDays.isNotEmpty()
                }
                .distinctBy { it.id }
                .sortedWith(compareBy({ it.recordDate }, { DateTimeUtils.parseTimeMinutes(it.startTime) ?: 0 }))
        }
    }

    // Internal overlap + Cross-mode conflict (My Personal vs Common Schedule on the same day!)
    val personalDayItems = remember(myPersonalAll, selectedDate) {
        GoalPlanningEngine.schedulesForDate(myPersonalAll, selectedDate)
    }
    val commonDayItems = remember(commonAll, selectedDate) {
        GoalPlanningEngine.schedulesForDate(commonAll, selectedDate)
    }
    val crossModeConflictIds = remember(personalDayItems, commonDayItems, viewScope) {
        if (viewScope == "DAILY") GoalPlanningEngine.detectCrossModeConflicts(personalDayItems, commonDayItems) else emptySet()
    }
    val overlappingIds = remember(scopedItems, viewScope, crossModeConflictIds, scheduleMode) {
        if (viewScope != "DAILY") emptySet()
        else {
            val internal = GoalPlanningEngine.detectScheduleOverlaps(scopedItems)
            if (scheduleMode == "MY" || scheduleMode == "COMMON") internal + crossModeConflictIds else internal
        }
    }

    fun effectiveStatusForDisplay(item: DailySchedule): String {
        return if (item.planningScope == "COMMON") {
            GoalPlanningEngine.resolveIndividualStatus(
                itemType = "SCHEDULE",
                itemId = item.id,
                userId = myUid,
                creatorUserId = item.userId,
                creatorFallbackStatus = item.status,
                completions = uiState.sharedCompletions
            )
        } else item.status
    }

    val filtered = remember(scopedItems, bucketFilter, selectedDate, today, nowMinutes, viewScope, scheduleMode, uiState.sharedCompletions) {
        if (bucketFilter == "ALL") scopedItems
        else scopedItems.filter { item ->
            val refDate = if (viewScope == "DAILY") selectedDate else item.recordDate.ifBlank { today }
            val effItem = if (item.planningScope == "COMMON") item.copy(status = effectiveStatusForDisplay(item)) else item
            GoalPlanningEngine.classifyScheduleItem(effItem, refDate, today, nowMinutes).name == bucketFilter
        }
    }

    val completedCount = scopedItems.count { effectiveStatusForDisplay(it) == "COMPLETED" }
    val upcomingCount = scopedItems.count {
        val refDate = if (viewScope == "DAILY") selectedDate else it.recordDate.ifBlank { today }
        val effItem = if (it.planningScope == "COMMON") it.copy(status = effectiveStatusForDisplay(it)) else it
        GoalPlanningEngine.classifyScheduleItem(effItem, refDate, today, nowMinutes) == ScheduleBucket.UPCOMING
    }
    val missedCount = scopedItems.count {
        val refDate = if (viewScope == "DAILY") selectedDate else it.recordDate.ifBlank { today }
        val effItem = if (it.planningScope == "COMMON") it.copy(status = effectiveStatusForDisplay(it)) else it
        GoalPlanningEngine.classifyScheduleItem(effItem, refDate, today, nowMinutes) == ScheduleBucket.MISSED
    }
    val completionPct = if (scopedItems.isNotEmpty()) completedCount.toFloat() / scopedItems.size else 0f

    val canShowFab = scheduleMode == "MY" || (scheduleMode == "COMMON" && isConnected)

    val modeMonthlyGoals = remember(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid, scheduleMode, isConnected) {
        val effMode = if (scheduleMode == "COMMON" && isConnected) "BOTH" else scheduleMode
        GoalPlanningEngine.filterMonthlyGoalsByMode(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid, effMode)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = strings.dailySchedule,
                subtitle = when (scheduleMode) {
                    "FRIEND" -> if (isConnected) "$friendName's Schedule (Read-Only)" else "Connect with Friend"
                    "COMMON" -> if (isConnected) "You & $friendName • ${scopedItems.size} scheduled" else "Common Schedule"
                    else -> "My Schedule • $completedCount/${scopedItems.size} completed"
                },
                onBack = onBack,
                actions = {
                    if (canShowFab) {
                        IconButton(
                            onClick = { editing = null; showDialog = true },
                            modifier = Modifier.testTag("schedule_top_add_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add schedule or habit")
                        }
                        IconButton(
                            onClick = { isEditMode = !isEditMode },
                            modifier = Modifier.testTag("schedule_edit_mode_toggle")
                        ) {
                            Icon(
                                imageVector = if (isEditMode) Icons.Default.Done else Icons.Default.Edit,
                                contentDescription = if (isEditMode) "Finish editing schedule" else "Edit schedule",
                                tint = if (isEditMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    IconButton(onClick = { showSettingsDialog = true }, modifier = Modifier.testTag("schedule_settings_btn")) {
                        Icon(Icons.Default.Settings, contentDescription = "Schedule & week start settings")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isEditMode && canShowFab) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth().testTag("schedule_edit_mode_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Edit Mode ON • Add, edit, pause or delete routines",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { isEditMode = false }) {
                                Text("Done", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            // Clean 3-Mode Schedule Selector: My | Friend | Common (My merges Personal + Common chronologically!)
            item {
                ThreeModeSegmentedSelector(
                    selectedMode = scheduleMode,
                    myLabel = "My",
                    friendLabel = friendName.take(9),
                    commonLabel = "Common",
                    onSelectMode = {
                        scheduleMode = it
                        if (it == "FRIEND") isEditMode = false
                        bucketFilter = "ALL"
                    }
                )
            }

            // Friend Connection Card on Friend & Common tabs
            if (scheduleMode == "FRIEND" || scheduleMode == "COMMON") {
                item {
                    FriendConnectionCard(
                        uiState = uiState,
                        viewModel = viewModel,
                        compactWhenConnected = true
                    )
                }
            }

            // If Friend/Common tab and not yet connected, show helpful empty guidance below the Connect card
            if ((scheduleMode == "FRIEND" || scheduleMode == "COMMON") && !isConnected) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Schedule,
                        title = if (scheduleMode == "FRIEND") "Connect to View Friend's Schedule" else "Connect to Start a Common Schedule",
                        subtitle = "Generate an invitation code above or enter your friend's code. Only two accounts can connect — your personal schedule always stays private."
                    )
                }
            } else {
                // Sub-tabs inside My Schedule: Habit Tracker | Daily List | Monthly Goals
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "HABIT_GRID" to "Sheet (D/W/M)",
                            "DAILY_LIST" to "Time Slots",
                            "MONTHLY_GOALS" to "Goals"
                        ).forEach { (key, lbl) ->
                            FilterChip(
                                selected = scheduleSubTab == key,
                                onClick = { scheduleSubTab = key },
                                label = { Text(lbl, fontWeight = FontWeight.SemiBold) },
                                modifier = Modifier.testTag("sched_subtab_$key")
                            )
                        }
                    }
                }

                if (scheduleSubTab == "HABIT_GRID") {
                    item {
                        MonthlyHabitTrackerSection(
                            schedules = activeSource,
                            versions = uiState.routineVersions,
                            habitLogs = uiState.habitLogs,
                            sharedCompletions = uiState.sharedCompletions,
                            ownerUidForGrid = if (scheduleMode == "FRIEND" && !friendUid.isNullOrBlank()) friendUid else myUid,
                            myUid = myUid,
                            friendUid = friendUid,
                            friendName = friendName,
                            mode = scheduleMode,
                            selectedYear = trackerYear,
                            selectedMonth = trackerMonth,
                            onChangeMonth = { y, m -> trackerYear = y; trackerMonth = m },
                            onToggleCell = { sched, dateIso -> viewModel.setHabitCellState(sched, dateIso) },
                            onEditRoutine = { editing = it; showDialog = true },
                            onToggleRoutineActive = { sched, act -> viewModel.toggleRoutineActive(sched, act) },
                            onDeleteRoutine = { deletingSchedule = it },
                            onAddRoutine = { editing = null; showDialog = true },
                            readOnly = scheduleMode == "FRIEND",
                            monthlyGoals = modeMonthlyGoals,
                            goalSubtasks = uiState.goalSubtasks,
                            onAddMonthlyGoal = { editingGoal = null; showGoalDialog = true },
                            onEditMonthlyGoal = { editingGoal = it; showGoalDialog = true },
                            weekStartDay = weekStartDay,
                            onChangeWeekStartDay = { day ->
                                viewModel.updatePlanningSettings { it.copy(weekStartDay = day) }
                            },
                            selectedDateOverride = selectedDate,
                            onSelectedDateChange = { selectedDate = it },
                            isEditMode = isEditMode,
                            habitKinds = habitKinds,
                            trackedHabits = uiState.trackedHabits,
                            trackedHabitMarks = uiState.trackedHabitMarks,
                            onSetTrackedHabitStatus = { habitId, dIso, status ->
                                viewModel.setTrackedHabitStatus(habitId, dIso, status)
                            },
                            onAddTrackedHabit = { title, kind, active ->
                                viewModel.saveTrackedHabit(existingId = null, title = title, kind = kind, active = active)
                            },
                            onUpdateTrackedHabit = { id, title, kind, active ->
                                viewModel.saveTrackedHabit(existingId = id, title = title, kind = kind, active = active)
                            },
                            onDeleteTrackedHabit = { id ->
                                viewModel.deleteTrackedHabit(id)
                            }
                        )
                    }
                } else if (scheduleSubTab == "MONTHLY_GOALS") {
                    item {
                        MonthlyGoalsTrackerSection(
                            goals = modeMonthlyGoals,
                            subtasks = uiState.goalSubtasks,
                            selectedYear = trackerYear,
                            selectedMonth = trackerMonth,
                            onChangeMonth = { y, m -> trackerYear = y; trackerMonth = m },
                            onAddGoal = { editingGoal = null; showGoalDialog = true },
                            onEditGoal = { editingGoal = it; showGoalDialog = true },
                            onDeleteGoal = { deletingGoal = it },
                            onAddSubtask = { g, title -> viewModel.addGoalSubtask(g, title) },
                            onToggleSubtask = { g, st -> viewModel.toggleGoalSubtask(g, st) },
                            onDeleteSubtask = { g, id -> viewModel.deleteGoalSubtask(g, id) },
                            onAdjustManualProgress = { g, valNum -> viewModel.updateMonthlyGoalManualProgress(g, valNum) },
                            readOnly = scheduleMode == "FRIEND",
                            sectionTitle = when (scheduleMode) {
                                "COMMON" -> if (isConnected) "Shared & Both Monthly Goals" else "Common Monthly Goals"
                                else -> "Monthly Goals"
                            }
                        )
                    }
                } else {
                // Mode-Aware Progress Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (scheduleMode) {
                                            "FRIEND" -> "$friendName's Timetable Progress"
                                            "COMMON" -> if (isConnected) "You & $friendName Today" else "Common Schedule Progress"
                                            else -> "My Timetable Progress"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "$completedCount completed • $upcomingCount upcoming • $missedCount missed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                                CircularProgressRing(progress = completionPct, size = 62.dp, strokeWidth = 7.dp)
                            }
                            if (scheduleMode == "COMMON") {
                                val myCount = scopedItems.count { it.planningScope != "COMMON" && (it.userId.isBlank() || it.userId == myUid) }
                                val friendCount = scopedItems.count { it.planningScope != "COMMON" && it.userId.isNotBlank() && it.userId != myUid }
                                val commonItems = scopedItems.filter { it.planningScope == "COMMON" }
                                val bothCommonDone = commonItems.count { item ->
                                    val m = GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", item.id, myUid, item.userId, item.status, uiState.sharedCompletions)
                                    val f = if (!friendUid.isNullOrBlank()) GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", item.id, friendUid, item.userId, item.status, uiState.sharedCompletions) else "PENDING"
                                    m == "COMPLETED" && f == "COMPLETED"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                                        Text(
                                            text = "You: $myCount",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                                        Text(
                                            text = "$friendName: $friendCount",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer) {
                                        Text(
                                            text = "Common: ${commonItems.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                if (commonItems.isNotEmpty()) {
                                    Text(
                                        text = "Both completed common: $bothCommonDone/${commonItems.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // Personalized Height/Weight Daily Fitness Plan Card (only in Edit Mode on My Schedule)
                if (scheduleMode == "MY" && isEditMode) {
                    item {
                        val plan = uiState.dailyHealthPlan
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().testTag("schedule_health_plan_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "🏃 Daily Fitness Plan",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = plan.exerciseTipEn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    RequirementSideBadge(
                                        title = "Daily Req",
                                        requirementText = "${plan.recommendedExerciseMin}m • ${plan.recommendedSteps}",
                                        bodyMeta = "${plan.heightCm.toInt()}cm • ${plan.weightKg.toInt()}kg",
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                                Text(
                                    text = plan.exerciseTipHi,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        val endMin = plan.recommendedExerciseMin.coerceIn(15, 59)
                                        viewModel.saveSchedule(
                                            existingId = null,
                                            title = "Daily Exercise (${plan.recommendedExerciseMin} min) & ${plan.recommendedSteps} Steps",
                                            description = plan.exerciseTipEn,
                                            startTime = "07:00 AM",
                                            endTime = DateTimeUtils.formatHourMinute(7, endMin),
                                            status = "PENDING",
                                            repeatDays = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
                                            reminderEnabled = true,
                                            recordDate = selectedDate,
                                            category = GoalCategory.FITNESS.name,
                                            planningScope = "PERSONAL"
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.fillMaxWidth().testTag("schedule_add_recommended_workout")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("+ Add Daily Workout to Schedule", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Daily / Weekly / Monthly Switcher + Date Navigator
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (k, lbl) ->
                                    FilterChip(
                                        selected = viewScope == k,
                                        onClick = { viewScope = k },
                                        label = { Text(lbl) },
                                        modifier = Modifier.testTag("sched_scope_$k")
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { selectedDate = today }) { Text("Today") }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = {
                                    selectedDate = when (viewScope) {
                                        "DAILY" -> GoalPlanningEngine.addDaysIso(selectedDate, -1)
                                        "WEEKLY" -> GoalPlanningEngine.addDaysIso(selectedDate, -7)
                                        else -> {
                                            val (y, m) = GoalPlanningEngine.extractYearMonth(selectedDate)
                                            val (ny, nm) = GoalPlanningEngine.shiftMonth(y, m, -1)
                                            GoalPlanningEngine.monthDateRange(ny, nm).first
                                        }
                                    }
                                }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous date") }

                                Text(
                                    text = when (viewScope) {
                                        "DAILY" -> "${GoalPlanningEngine.shortDateDisplay(selectedDate)} ($selectedDate)"
                                        "WEEKLY" -> "${GoalPlanningEngine.shortDateDisplay(selectedWeekDates.first())} – ${GoalPlanningEngine.shortDateDisplay(selectedWeekDates.last())}"
                                        else -> {
                                            val (y, m) = GoalPlanningEngine.extractYearMonth(selectedDate)
                                            GoalPlanningEngine.monthDisplayName(y, m)
                                        }
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )

                                IconButton(onClick = {
                                    selectedDate = when (viewScope) {
                                        "DAILY" -> GoalPlanningEngine.addDaysIso(selectedDate, 1)
                                        "WEEKLY" -> GoalPlanningEngine.addDaysIso(selectedDate, 7)
                                        else -> {
                                            val (y, m) = GoalPlanningEngine.extractYearMonth(selectedDate)
                                            val (ny, nm) = GoalPlanningEngine.shiftMonth(y, m, 1)
                                            GoalPlanningEngine.monthDateRange(ny, nm).first
                                        }
                                    }
                                }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next date") }
                            }

                            if (viewScope == "DAILY") {
                                val dayNames = remember(weekStartDay) { GoalPlanningEngine.weekdayLabelsForStart(weekStartDay) }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    selectedWeekDates.forEachIndexed { idx, iso ->
                                        val active = iso == selectedDate
                                        Surface(
                                            onClick = { selectedDate = iso },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                            ) {
                                                Text(dayNames[idx], style = MaterialTheme.typography.labelSmall, color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(iso.takeLast(2), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("ALL" to "All (${scopedItems.size})", "UPCOMING" to "Upcoming ($upcomingCount)", "COMPLETED" to "Completed ($completedCount)", "MISSED" to "Missed ($missedCount)").forEach { (k, lbl) ->
                                    FilterChip(selected = bucketFilter == k, onClick = { bucketFilter = k }, label = { Text(lbl) })
                                }
                            }
                        }
                    }
                }

                // Overlap / Cross-mode conflict warning banner
                val visibleConflicts = scopedItems.count { it.id in overlappingIds }
                if (visibleConflicts > 0) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                val hasCross = scopedItems.any { it.id in crossModeConflictIds }
                                Text(
                                    text = if (hasCross) {
                                        "Schedule conflict detected: $visibleConflicts slot(s) overlap between your Personal and Common schedule on $selectedDate."
                                    } else {
                                        "Time overlap detected on $visibleConflicts schedule slot(s) for $selectedDate."
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Schedule,
                            title = when (scheduleMode) {
                                "FRIEND" -> "No shared activities from $friendName"
                                "COMMON" -> "No schedules for this day yet"
                                else -> "No personal activities scheduled"
                            },
                            subtitle = when (scheduleMode) {
                                "FRIEND" -> "$friendName hasn't shared activities for this date range, or marked them private."
                                "COMMON" -> "Tap 'Add Common Activity' to plan together — both of your schedules show here."
                                else -> "Tap + to schedule time slots, optionally link an existing To-Do task, and set reminders."
                            }
                        )
                    }
                } else {
                    items(filtered, key = { "${scheduleMode}_${it.id}" }) { item ->
                        val refDate = if (viewScope == "DAILY") selectedDate else item.recordDate.ifBlank { today }
                        val myEffStatus = effectiveStatusForDisplay(item)
                        val bucket = GoalPlanningEngine.classifyScheduleItem(item.copy(status = myEffStatus), refDate, today, nowMinutes)
                        val isConflict = item.id in overlappingIds
                        val isCrossConflict = item.id in crossModeConflictIds
                        val cat = GoalCategory.fromRaw(item.category)

                        val isCommonItem = item.planningScope == "COMMON"
                        val isFriendPersonal = item.userId.isNotBlank() && item.userId != myUid && !isCommonItem
                        val habitKind = GoalPlanningPrefs.resolveHabitKind(habitKinds, item.id, item.title)

                        val friendCommonStatus = if (isCommonItem && !friendUid.isNullOrBlank()) {
                            GoalPlanningEngine.resolveIndividualStatus(
                                itemType = "SCHEDULE",
                                itemId = item.id,
                                userId = friendUid,
                                creatorUserId = item.userId,
                                creatorFallbackStatus = item.status,
                                completions = uiState.sharedCompletions
                            )
                        } else "PENDING"

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = when {
                                isConflict -> BorderStroke(1.2.dp, MaterialTheme.colorScheme.error)
                                bucket == ScheduleBucket.MISSED -> BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                                isCommonItem -> BorderStroke(1.dp, PlannerPastels.peachAccent().copy(alpha = 0.4f))
                                isFriendPersonal -> BorderStroke(1.dp, PlannerPastels.lavenderAccent().copy(alpha = 0.35f))
                                else -> null
                            }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.horizontalScroll(rememberScrollState())
                                        ) {
                                            if (!isFriendPersonal && habitKind == HabitKind.ROUTINE) {
                                                Text(
                                                    text = "${DateTimeUtils.formatTo12Hour(item.startTime)} – ${DateTimeUtils.formatTo12Hour(item.endTime)}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (viewScope != "DAILY") {
                                                Text(GoalPlanningEngine.shortDateDisplay(item.recordDate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (habitKind != HabitKind.ROUTINE) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = if (habitKind == HabitKind.QUIT) PlannerPastels.coralBg() else PlannerPastels.greenBg()
                                                ) {
                                                    Text(
                                                        text = habitKind.badgeEn,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (habitKind == HabitKind.QUIT) PlannerPastels.coralAccent() else PlannerPastels.greenAccent(),
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text("${cat.emoji} ${cat.labelEn}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                                            if (scheduleMode == "MY" || scheduleMode == "COMMON" || isCommonItem) {
                                                val (ownerBg, ownerFg, ownerLabel) = when {
                                                    isCommonItem -> Triple(PlannerPastels.peachBg(), PlannerPastels.peachAccent(), "🤝 Common")
                                                    isFriendPersonal -> Triple(PlannerPastels.lavenderBg(), PlannerPastels.lavenderAccent(), friendName.take(10))
                                                    else -> Triple(PlannerPastels.blueBg(), PlannerPastels.blueAccent(), "Personal")
                                                }
                                                Surface(shape = RoundedCornerShape(50), color = ownerBg) {
                                                    Text(
                                                        text = ownerLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ownerFg,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (item.privateOnly && !isFriendPersonal) {
                                                Icon(Icons.Default.Lock, contentDescription = "Strictly private", modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.outline)
                                            }
                                            if (bucket == ScheduleBucket.MISSED) {
                                                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.errorContainer) {
                                                    Text("MISSED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                                }
                                            }
                                            if (isConflict) {
                                                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)) {
                                                    Text(
                                                        text = if (isCrossConflict) "CONFLICTS WITH ${if (scheduleMode == "MY") "COMMON" else "PERSONAL"}" else "OVERLAP",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.error,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = if (myEffStatus == "COMPLETED") TextDecoration.LineThrough else null
                                        )

                                        // Privacy: NEVER expose friend's personal notes/description!
                                        if (isFriendPersonal) {
                                            PrivateHiddenNoteBadge()
                                        } else if (item.description.isNotBlank()) {
                                            Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }

                                        if (isCommonItem) {
                                            Text(
                                                text = "Created by ${if (item.userId == myUid) "You" else item.authorName.ifBlank { friendName }} • Priority: ${item.priority}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        if (item.linkedTaskId.isNotBlank() && !isFriendPersonal && !isCommonItem) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                                    Text(
                                                        text = "Linked Task: ${item.linkedTaskTitle.ifBlank { "To-Do Task" }}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Edit/Delete visible ONLY in dedicated Edit Mode!
                                    if (isEditMode && !isFriendPersonal && !isCommonItem) {
                                        Row {
                                            IconButton(onClick = { editing = item; showDialog = true }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit activity")
                                            }
                                            IconButton(onClick = { deletingSchedule = item }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete activity", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    } else if (isEditMode && isCommonItem) {
                                        Row {
                                            IconButton(onClick = { editing = item; showDialog = true }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit common activity")
                                            }
                                            if (item.userId == myUid) {
                                                IconButton(onClick = { deletingSchedule = item }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete common activity", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }

                                // Status display & controls by item ownership
                                when {
                                    isFriendPersonal -> {
                                        val statusLabel = ScheduleStatus.fromRaw(item.status).labelEn
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (item.status == "COMPLETED") PlannerPastels.greenBg() else MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = "$friendName's Status: $statusLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (item.status == "COMPLETED") PlannerPastels.greenAccent() else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    isCommonItem -> {
                                        val combined = GoalPlanningEngine.computeCombinedStatus(myEffStatus, friendCommonStatus)
                                        CombinedStatusBadgesRow(
                                            myStatus = myEffStatus,
                                            friendStatus = friendCommonStatus,
                                            friendName = friendName,
                                            combinedStatus = combined
                                        )
                                        Text(
                                            text = "Your Status (independent — never changes $friendName's status):",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ScheduleStatus.entries.forEach { st ->
                                                FilterChip(
                                                    selected = myEffStatus == st.name,
                                                    onClick = {
                                                        viewModel.setCommonItemStatus(
                                                            itemType = "SCHEDULE",
                                                            itemId = item.id,
                                                            itemTitle = item.title,
                                                            status = st.name,
                                                            recordDate = item.recordDate
                                                        )
                                                    },
                                                    label = { Text(st.labelEn) },
                                                    modifier = Modifier.testTag("common_sched_status_${item.id}_${st.name}")
                                                )
                                            }
                                        }
                                    }
                                    else -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ScheduleStatus.entries.forEach { st ->
                                                FilterChip(
                                                    selected = item.status == st.name,
                                                    onClick = {
                                                        viewModel.saveSchedule(
                                                            existingId = item.id,
                                                            title = item.title,
                                                            description = item.description,
                                                            startTime = item.startTime,
                                                            endTime = item.endTime,
                                                            status = st.name,
                                                            repeatDays = item.repeatDays,
                                                            reminderEnabled = item.reminderEnabled,
                                                            recordDate = item.recordDate,
                                                            linkedTaskId = item.linkedTaskId,
                                                            linkedTaskTitle = item.linkedTaskTitle,
                                                            planningScope = item.planningScope,
                                                            category = item.category,
                                                            priority = item.priority,
                                                            privateOnly = item.privateOnly,
                                                            isOwnDoc = true
                                                        )
                                                    },
                                                    label = { Text(st.labelEn) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Timeless Habits placed at the BOTTOM (last) after all timed schedule slots
                if (scheduleMode == "MY") {
                    item {
                        ScheduleTimelessHabitsCard(
                            habits = uiState.trackedHabits,
                            marks = uiState.trackedHabitMarks,
                            dateIso = selectedDate,
                            isEditMode = isEditMode,
                            isHindi = uiState.profile?.language == "hi",
                            onSetStatus = { habitId, dIso, status ->
                                viewModel.setTrackedHabitStatus(habitId, dIso, status)
                            },
                            onAddHabit = { title, kind, active ->
                                viewModel.saveTrackedHabit(existingId = null, title = title, kind = kind, active = active)
                            },
                            onUpdateHabit = { id, title, kind, active ->
                                viewModel.saveTrackedHabit(existingId = id, title = title, kind = kind, active = active)
                            },
                            onDeleteHabit = { id ->
                                viewModel.deleteTrackedHabit(id)
                            }
                        )
                    }
                }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showDialog) {
        val initialKind = editing?.let {
            GoalPlanningPrefs.resolveHabitKind(habitKinds, it.id, it.title)
        } ?: HabitKind.ROUTINE
        UpgradedScheduleEditorDialog(
            existing = editing,
            availableTasks = uiState.tasks.filter { it.planningScope != "COMMON" },
            defaultDate = selectedDate,
            defaultScope = if (scheduleMode == "COMMON") "COMMON" else "PERSONAL",
            canCreateCommon = isConnected,
            initialHabitKind = initialKind,
            onDismiss = { showDialog = false },
            onSave = { payload ->
                if (editing == null && payload.habitKind != HabitKind.ROUTINE) {
                    viewModel.saveTrackedHabit(
                        existingId = null,
                        title = payload.title,
                        kind = payload.habitKind,
                        active = true
                    )
                    if (scheduleMode == "FRIEND") scheduleMode = "MY"
                    showDialog = false
                    return@UpgradedScheduleEditorDialog
                }
                GoalPlanningPrefs.saveHabitKind(
                    context = context,
                    userId = myUid,
                    scheduleId = editing?.id,
                    title = payload.title,
                    kind = payload.habitKind
                )
                habitKindsVersion += 1
                viewModel.saveRoutineWithEffectiveDate(
                    existing = editing,
                    title = payload.title,
                    description = payload.description,
                    startTime = payload.startTime,
                    endTime = payload.endTime,
                    repeatDays = payload.repeatDays,
                    reminderEnabled = payload.reminderEnabled,
                    recordDate = payload.recordDate,
                    category = payload.category,
                    priority = payload.priority,
                    planningScope = payload.planningScope,
                    privateOnly = payload.privateOnly,
                    active = payload.active,
                    effectiveMode = payload.effectiveMode,
                    customEffectiveDate = payload.customEffectiveDate,
                    currentTrackerYear = trackerYear,
                    currentTrackerMonth = trackerMonth,
                    linkedTaskId = payload.linkedTaskId,
                    linkedTaskTitle = payload.linkedTaskTitle,
                    notifyChangeReason = payload.notifyChangeReason
                )
                if (payload.planningScope == "PERSONAL" && scheduleMode == "FRIEND") {
                    scheduleMode = "MY"
                }
                if (payload.recordDate.isNotBlank()) {
                    if (viewScope == "DAILY") selectedDate = payload.recordDate
                    val (sy, sm) = GoalPlanningEngine.extractYearMonth(payload.recordDate)
                    trackerYear = sy
                    trackerMonth = sm
                }
                bucketFilter = "ALL"
                showDialog = false
            }
        )
    }

    if (showGoalDialog) {
        MonthlyGoalEditorDialog(
            existing = editingGoal,
            defaultYear = trackerYear,
            defaultMonth = trackerMonth,
            defaultScope = if (scheduleMode == "COMMON") "COMMON" else "PERSONAL",
            canCreateCommon = isConnected,
            onDismiss = { showGoalDialog = false },
            onSave = { title, desc, cat, y, m, startD, endD, targetV, doneV, unit, prio, rem, scope, priv ->
                viewModel.saveMonthlyGoal(
                    existingId = editingGoal?.id,
                    title = title,
                    description = desc,
                    category = cat,
                    targetYear = y,
                    targetMonth = m,
                    startDate = startD,
                    endDate = endD,
                    targetValue = targetV,
                    completedValue = doneV,
                    unitLabel = unit,
                    priority = prio,
                    status = when {
                        doneV >= targetV -> "COMPLETED"
                        doneV > 0.0 -> "IN_PROGRESS"
                        else -> "PENDING"
                    },
                    reminderEnabled = rem,
                    planningScope = scope,
                    privateOnly = priv,
                    isOwnDoc = editingGoal == null || editingGoal?.userId == myUid
                )
                showGoalDialog = false
            }
        )
    }

    deletingGoal?.let { g ->
        AlertDialog(
            onDismissRequest = { deletingGoal = null },
            title = { Text("Delete Monthly Goal?") },
            text = { Text("Delete '${g.title}'? Its milestones will be removed, while linked tasks stay preserved.") },
            confirmButton = {
                Button(onClick = { viewModel.deleteMonthlyGoal(g.id); deletingGoal = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingGoal = null }) { Text("Cancel") } }
        )
    }

    deletingSchedule?.let { s ->
        AlertDialog(
            onDismissRequest = { deletingSchedule = null },
            title = { Text(if (s.planningScope == "COMMON") "Delete Common Activity?" else "Delete Schedule Activity?") },
            text = {
                Text(
                    if (s.planningScope == "COMMON") {
                        "Delete '${s.title}' from the Common Schedule for both users? Personal schedules remain untouched."
                    } else {
                        "Delete '${s.title}' from your Daily Schedule? Any linked To-Do task will remain untouched."
                    }
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.deleteSchedule(s.id); deletingSchedule = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingSchedule = null }) { Text("Cancel") } }
        )
    }

    if (showSettingsDialog) {
        PlanningSettingsDialog(
            settings = uiState.planningSettings,
            onDismiss = { showSettingsDialog = false },
            onSave = { updated -> viewModel.updatePlanningSettings { updated } }
        )
    }
}

// --- UPGRADED 3-MODE TO-DO LIST SCREEN (Personal | Friend | Common) ---

@Composable
fun TodoListScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit,
    onOpenPlanning: (Int) -> Unit = {},
    onOpenSchedule: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val today = DateTimeUtils.todayDate()
    val myUid = uiState.profile?.userId ?: viewModel.currentUserId
    val friendUid = uiState.friendUserId
    val friendName = uiState.friendDisplayName
    val isConnected = uiState.isFriendConnected

    val nowMinutes = remember {
        val c = Calendar.getInstance()
        c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    var todoMode by remember { mutableStateOf("MY") } // MY, FRIEND, COMMON
    var isTodoEditMode by remember { mutableStateOf(false) } // Default clean View mode; separate Edit icon toggles editing!
    var activeSection by remember { mutableStateOf("TODAY") } // TODAY, UPCOMING, DATE_RANGE, MONTHLY_GOALS, COMPLETED, OVERDUE, ALL
    var showFilters by remember { mutableStateOf(false) }
    var filterCriteria by remember { mutableStateOf(TaskFilterCriteria()) }
    val initYmTodo = remember { GoalPlanningEngine.extractYearMonth(today) }
    var goalYear by remember { mutableStateOf(initYmTodo.first) }
    var goalMonth by remember { mutableStateOf(initYmTodo.second) }

    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TaskItem?>(null) }
    var carryForwardTask by remember { mutableStateOf<TaskItem?>(null) }
    var historyTask by remember { mutableStateOf<TaskItem?>(null) }
    var deletingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showTodoGoalDialog by remember { mutableStateOf(false) }
    var editingTodoGoal by remember { mutableStateOf<MonthlyGoal?>(null) }
    var deletingTodoGoal by remember { mutableStateOf<MonthlyGoal?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val allMonthly = remember(uiState.monthlyGoals, uiState.sharedMonthlyGoals) {
        (uiState.monthlyGoals + uiState.sharedMonthlyGoals).distinctBy { it.id }
    }
    val allWeekly = remember(uiState.weeklyGoals, uiState.sharedWeeklyGoals) {
        (uiState.weeklyGoals + uiState.sharedWeeklyGoals).distinctBy { it.id }
    }
    val monthlyMap = remember(allMonthly) { allMonthly.associate { it.id to it.title } }
    val weeklyMap = remember(allWeekly) { allWeekly.associate { it.id to "W${it.weekIndex}: ${it.title}" } }

    val modeTasksRaw = remember(uiState.tasks, uiState.sharedTasks, myUid, todoMode) {
        GoalPlanningEngine.filterTasksByMode(uiState.tasks, uiState.sharedTasks, myUid, todoMode)
    }

    // For COMMON tasks, project each task with YOUR own independent status so sections/progress reflect YOUR completion!
    val modeTasksEffective = remember(modeTasksRaw, todoMode, myUid, uiState.sharedCompletions) {
        if (todoMode != "COMMON") modeTasksRaw
        else modeTasksRaw.map { t ->
            val myStatus = GoalPlanningEngine.resolveIndividualStatus(
                itemType = "TASK",
                itemId = t.id,
                userId = myUid,
                creatorUserId = t.userId,
                creatorFallbackStatus = t.status,
                completions = uiState.sharedCompletions
            )
            t.copy(status = myStatus)
        }
    }

    val sections = remember(modeTasksEffective, today, nowMinutes) {
        GoalPlanningEngine.organizeTasks(modeTasksEffective, today, nowMinutes)
    }
    val smartSections = remember(modeTasksEffective, today, nowMinutes) {
        SmartPlannerEngine.classifyTodoSections(modeTasksEffective, today, nowMinutes)
    }

    val sectionBaseList = remember(sections, smartSections, modeTasksEffective, activeSection) {
        when (activeSection) {
            "TODAY" -> smartSections.todayTasks
            "UPCOMING" -> smartSections.upcomingTasks
            "DATE_RANGE" -> smartSections.dateRangeTasks
            "OVERDUE" -> smartSections.overdueTasks
            "PENDING" -> sections.pendingTasks
            "COMPLETED" -> smartSections.completedTasks
            else -> modeTasksEffective
        }
    }

    val displayed = remember(sectionBaseList, filterCriteria, today, nowMinutes) {
        GoalPlanningEngine.filterTasks(sectionBaseList, filterCriteria, today, nowMinutes)
    }

    val todayDone = sections.todayTasks.count { it.status == "COMPLETED" }
    val todayPct = if (sections.todayTasks.isNotEmpty()) todayDone.toFloat() / sections.todayTasks.size else 0f
    val hasActiveFilters = filterCriteria != TaskFilterCriteria()
    val canShowFab = todoMode == "MY" || (todoMode == "COMMON" && isConnected)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = strings.todoList,
                subtitle = when (todoMode) {
                    "FRIEND" -> if (isConnected) "$friendName's Tasks (Read-Only)" else "Connect with Friend"
                    "COMMON" -> "Common Tasks • $todayDone/${sections.todayTasks.size} done by you"
                    else -> "$todayDone/${sections.todayTasks.size} today • ${sections.overdueTasks.size} overdue"
                },
                onBack = onBack,
                actions = {
                    if (canShowFab) {
                        IconButton(
                            onClick = { editing = null; showDialog = true },
                            modifier = Modifier.testTag("todo_top_add_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add task")
                        }
                        IconButton(
                            onClick = { isTodoEditMode = !isTodoEditMode },
                            modifier = Modifier.testTag("todo_edit_mode_toggle")
                        ) {
                            Icon(
                                imageVector = if (isTodoEditMode) Icons.Default.Done else Icons.Default.Edit,
                                contentDescription = if (isTodoEditMode) "Finish editing tasks" else "Edit tasks",
                                tint = if (isTodoEditMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    IconButton(onClick = { showFilters = !showFilters }, modifier = Modifier.testTag("todo_filter_toggle")) {
                        Icon(
                            Icons.Default.FilterList,
                            contentDescription = "Filter tasks",
                            tint = if (hasActiveFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = { showSettingsDialog = true }, modifier = Modifier.testTag("todo_settings_btn")) {
                        Icon(Icons.Default.Settings, contentDescription = "Carry-forward and reminder settings")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isTodoEditMode && canShowFab) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth().testTag("todo_edit_mode_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Edit Mode ON • Add, edit, reschedule or delete tasks",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { isTodoEditMode = false }) {
                                Text("Done", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            // 3-Mode Selector: Personal | Friend | Common
            item {
                ThreeModeSegmentedSelector(
                    selectedMode = todoMode,
                    myLabel = "Personal",
                    friendLabel = "Friend",
                    commonLabel = "Common",
                    onSelectMode = {
                        todoMode = it
                        if (it == "FRIEND") isTodoEditMode = false
                        activeSection = if (it == "MY") "TODAY" else "ALL"
                    }
                )
            }

            if (todoMode == "FRIEND" || todoMode == "COMMON") {
                item {
                    FriendConnectionCard(
                        uiState = uiState,
                        viewModel = viewModel,
                        compactWhenConnected = true
                    )
                }
            }

            if ((todoMode == "FRIEND" || todoMode == "COMMON") && !isConnected) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Checklist,
                        title = if (todoMode == "FRIEND") "Connect to View Friend's Tasks" else "Connect to Create Common Tasks",
                        subtitle = "Link with your friend above to share common tasks while keeping personal tasks private."
                    )
                }
            } else {
                if (todoMode == "MY" && !uiState.carryForwardBannerMessage.isNullOrBlank()) {
                    item {
                        CarryForwardBannerCard(
                            message = uiState.carryForwardBannerMessage,
                            onDismiss = { viewModel.dismissCarryForwardBanner() }
                        )
                    }
                }

                // Progress + Quick Navigation Hub Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = when (todoMode) {
                                        "FRIEND" -> "$friendName's Today Tasks"
                                        "COMMON" -> "🤝 Common Tasks Progress (You)"
                                        else -> "Today's Task Completion"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("${(todayPct * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(
                                progress = { todayPct },
                                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50))
                            )
                            Text(
                                text = "$todayDone of ${sections.todayTasks.size} completed today • ${sections.overdueTasks.size} overdue",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 6 Smart To-Do Sections: Today | Upcoming | Date Range | Monthly Goals | Completed | Overdue
                item {
                    val modeMonthlyCount = remember(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid, todoMode, goalYear, goalMonth) {
                        GoalPlanningEngine.filterMonthlyGoalsByMode(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid, todoMode)
                            .count { it.targetYear == goalYear.toLong() && it.targetMonth == goalMonth.toLong() }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "TODAY" to "Today (${smartSections.todayTasks.size})",
                            "UPCOMING" to "Upcoming (${smartSections.upcomingTasks.size})",
                            "DATE_RANGE" to "Date Range (${smartSections.dateRangeTasks.size})",
                            "MONTHLY_GOALS" to "Monthly Goals ($modeMonthlyCount)",
                            "COMPLETED" to "Completed (${smartSections.completedTasks.size})",
                            "OVERDUE" to "Overdue (${smartSections.overdueTasks.size})",
                            "ALL" to "All (${modeTasksEffective.size})"
                        ).forEach { (key, lbl) ->
                            FilterChip(
                                selected = activeSection == key,
                                onClick = { activeSection = key },
                                label = { Text(lbl) },
                                modifier = Modifier.testTag("todo_section_$key")
                            )
                        }
                    }
                }

                if (activeSection == "MONTHLY_GOALS") {
                    item {
                        val modeMonthlyGoals = remember(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid, todoMode) {
                            GoalPlanningEngine.filterMonthlyGoalsByMode(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid, todoMode)
                        }
                        MonthlyGoalsTrackerSection(
                            goals = modeMonthlyGoals,
                            subtasks = uiState.goalSubtasks,
                            selectedYear = goalYear,
                            selectedMonth = goalMonth,
                            onChangeMonth = { y, m -> goalYear = y; goalMonth = m },
                            onAddGoal = { editingTodoGoal = null; showTodoGoalDialog = true },
                            onEditGoal = { editingTodoGoal = it; showTodoGoalDialog = true },
                            onDeleteGoal = { deletingTodoGoal = it },
                            onAddSubtask = { g, title -> viewModel.addGoalSubtask(g, title) },
                            onToggleSubtask = { g, st -> viewModel.toggleGoalSubtask(g, st) },
                            onDeleteSubtask = { g, id -> viewModel.deleteGoalSubtask(g, id) },
                            onAdjustManualProgress = { g, valNum -> viewModel.updateMonthlyGoalManualProgress(g, valNum) },
                            readOnly = todoMode == "FRIEND",
                            sectionTitle = if (todoMode == "COMMON") "Common Monthly Goals" else "Monthly To-Do Goals"
                        )
                    }
                } else {

                // Collapsible Multi-Filter Panel
                if (showFilters) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Filter Tasks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (hasActiveFilters) {
                                        TextButton(onClick = { filterCriteria = TaskFilterCriteria() }) { Text("Clear All") }
                                    }
                                }
                                OutlinedTextField(
                                    value = filterCriteria.date,
                                    onValueChange = { filterCriteria = filterCriteria.copy(date = it) },
                                    label = { Text("By Date (YYYY-MM-DD, blank = any)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("By Category", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = filterCriteria.category == "ALL", onClick = { filterCriteria = filterCriteria.copy(category = "ALL") }, label = { Text("All") })
                                    GoalCategory.entries.forEach { cat ->
                                        FilterChip(
                                            selected = filterCriteria.category == cat.name,
                                            onClick = { filterCriteria = filterCriteria.copy(category = cat.name) },
                                            label = { Text("${cat.emoji} ${cat.labelEn}") }
                                        )
                                    }
                                }
                                Text("By Priority & Status", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("ALL" to "All Priority", "HIGH" to "High", "MEDIUM" to "Medium", "LOW" to "Low").forEach { (k, lbl) ->
                                        FilterChip(selected = filterCriteria.priority == k, onClick = { filterCriteria = filterCriteria.copy(priority = k) }, label = { Text(lbl) })
                                    }
                                    listOf("ALL" to "All Status", "PENDING" to "Pending", "COMPLETED" to "Done", "OVERDUE" to "Overdue", "SKIPPED" to "Skipped").forEach { (k, lbl) ->
                                        FilterChip(selected = filterCriteria.status == k, onClick = { filterCriteria = filterCriteria.copy(status = k) }, label = { Text(lbl) })
                                    }
                                }
                                if (allMonthly.isNotEmpty()) {
                                    Text("By Monthly Goal", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(selected = filterCriteria.monthlyGoalId == "ALL", onClick = { filterCriteria = filterCriteria.copy(monthlyGoalId = "ALL") }, label = { Text("All") })
                                        FilterChip(selected = filterCriteria.monthlyGoalId == "INDEPENDENT", onClick = { filterCriteria = filterCriteria.copy(monthlyGoalId = "INDEPENDENT") }, label = { Text("Independent") })
                                        allMonthly.forEach { mg ->
                                            FilterChip(
                                                selected = filterCriteria.monthlyGoalId == mg.id,
                                                onClick = { filterCriteria = filterCriteria.copy(monthlyGoalId = mg.id) },
                                                label = { Text(mg.title.take(18)) }
                                            )
                                        }
                                    }
                                }
                                if (allWeekly.isNotEmpty()) {
                                    Text("By Weekly Goal", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(selected = filterCriteria.weeklyGoalId == "ALL", onClick = { filterCriteria = filterCriteria.copy(weeklyGoalId = "ALL") }, label = { Text("All") })
                                        allWeekly.forEach { wg ->
                                            FilterChip(
                                                selected = filterCriteria.weeklyGoalId == wg.id,
                                                onClick = { filterCriteria = filterCriteria.copy(weeklyGoalId = wg.id) },
                                                label = { Text("W${wg.weekIndex}: ${wg.title.take(16)}") }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (displayed.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Checklist,
                            title = when (todoMode) {
                                "FRIEND" -> "No shared tasks from $friendName"
                                "COMMON" -> "No common tasks in this section"
                                else -> "No tasks in this section"
                            },
                            subtitle = when (todoMode) {
                                "FRIEND" -> "$friendName's private tasks stay hidden."
                                "COMMON" -> "Tap 'Add Common Task' to collaborate on tasks with independent completion tracking."
                                else -> "Tap + to add an independent task or link one to a Monthly/Weekly goal."
                            }
                        )
                    }
                } else {
                    items(displayed, key = { "${todoMode}_${it.id}" }) { task ->
                        val isOverdue = GoalPlanningEngine.isTaskOverdue(task, today, nowMinutes)
                        val cat = GoalCategory.fromRaw(task.category)
                        val priorityColor = when (task.priority) {
                            "HIGH" -> Color(0xFFDC2626)
                            "LOW" -> Color(0xFF059669)
                            else -> Color(0xFFD97706)
                        }
                        val parentLabel = weeklyMap[task.weeklyGoalId] ?: monthlyMap[task.monthlyGoalId]

                        val rawTask = modeTasksRaw.firstOrNull { it.id == task.id } ?: task
                        val friendCommonStatus = if (todoMode == "COMMON" && !friendUid.isNullOrBlank()) {
                            GoalPlanningEngine.resolveIndividualStatus(
                                itemType = "TASK",
                                itemId = task.id,
                                userId = friendUid,
                                creatorUserId = rawTask.userId,
                                creatorFallbackStatus = rawTask.status,
                                completions = uiState.sharedCompletions
                            )
                        } else "PENDING"

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = if (isOverdue) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (todoMode != "FRIEND") {
                                        IconButton(onClick = { viewModel.toggleTaskCompletion(rawTask) }) {
                                            Icon(
                                                imageVector = if (task.status == "COMPLETED") Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                contentDescription = "Toggle task completion",
                                                tint = if (task.status == "COMPLETED") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (task.status == "COMPLETED") Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (task.status == "COMPLETED") Color(0xFF059669) else MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.padding(top = 10.dp, start = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("${cat.emoji} ${cat.labelEn}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                            Surface(shape = RoundedCornerShape(50), color = priorityColor.copy(alpha = 0.14f)) {
                                                Text(task.priority, style = MaterialTheme.typography.labelSmall, color = priorityColor, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                            if (task.privateOnly && todoMode == "MY") {
                                                Icon(Icons.Default.Lock, contentDescription = "Strictly private", modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.outline)
                                            }
                                            if (isOverdue) {
                                                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.errorContainer) {
                                                    Text("OVERDUE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                }
                                            } else if (task.status == "SKIPPED") {
                                                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                                                    Text("SKIPPED", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                }
                                            }
                                            if (task.reminderEnabled && todoMode != "FRIEND") {
                                                Icon(Icons.Default.Notifications, contentDescription = "Reminder on", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = if (task.status == "COMPLETED") TextDecoration.LineThrough else null
                                        )
                                        if (todoMode == "FRIEND") {
                                            PrivateHiddenNoteBadge()
                                        } else if (task.description.isNotBlank()) {
                                            Text(task.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        val isRange = SmartPlannerEngine.isDateRangeTask(task)
                                        if (isRange) {
                                            Surface(shape = RoundedCornerShape(50), color = PlannerPastels.blueBg()) {
                                                Text(
                                                    text = "📅 ${SmartPlannerEngine.dateRangeLabel(task)} • Single Task",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PlannerPastels.blueAccent(),
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = (if (isRange) "Due ${task.deadlineDate}" else task.recordDate) +
                                                (if (task.dueTime.isNotBlank()) " • ${DateTimeUtils.formatTo12Hour(task.dueTime)}" else "") +
                                                (if (!isRange && task.deadlineDate.isNotBlank() && task.deadlineDate != task.recordDate) " • Due ${task.deadlineDate}" else "") +
                                                (if (task.status == "COMPLETED" && task.completedDate.isNotBlank()) " • Done ${task.completedDate}" else ""),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!parentLabel.isNullOrBlank()) {
                                            Text(
                                                text = "🎯 $parentLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                    if (isTodoEditMode && todoMode == "MY") {
                                        Column {
                                            IconButton(onClick = { editing = rawTask; showDialog = true }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit task")
                                            }
                                            IconButton(onClick = { deletingTask = rawTask }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete task", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    } else if (isTodoEditMode && todoMode == "COMMON") {
                                        Column {
                                            IconButton(onClick = { editing = rawTask; showDialog = true }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit common task")
                                            }
                                            if (rawTask.userId == myUid) {
                                                IconButton(onClick = { deletingTask = rawTask }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete common task", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }

                                if (todoMode == "COMMON") {
                                    val combined = GoalPlanningEngine.computeCombinedStatus(task.status, friendCommonStatus)
                                    CombinedStatusBadgesRow(
                                        myStatus = task.status,
                                        friendStatus = friendCommonStatus,
                                        friendName = friendName,
                                        combinedStatus = combined
                                    )
                                }

                                // Action Bar visible ONLY in dedicated Edit Mode
                                if (isTodoEditMode && todoMode != "FRIEND") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (todoMode == "MY" && task.status != "COMPLETED") {
                                            OutlinedButton(onClick = { carryForwardTask = rawTask }) {
                                                Icon(Icons.Default.Update, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.size(4.dp))
                                                Text(if (isOverdue) "Carry Forward" else "Reschedule")
                                            }
                                        }
                                        if (task.status != "COMPLETED" && task.status != "SKIPPED") {
                                            TextButton(onClick = { viewModel.markTaskSkipped(rawTask) }) {
                                                Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.size(2.dp))
                                                Text("Skip")
                                            }
                                        }
                                        TextButton(onClick = { historyTask = rawTask }) {
                                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.size(2.dp))
                                            Text(if (task.carryForwardCount > 0) "History (↪️ ${task.carryForwardCount})" else "History")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showDialog) {
        val scopeForDialog = if (editing != null) editing!!.planningScope else if (todoMode == "COMMON") "COMMON" else "PERSONAL"
        val scopedMonthly = if (scopeForDialog == "COMMON") {
            GoalPlanningEngine.filterMonthlyGoalsByMode(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid, "COMMON")
        } else {
            GoalPlanningEngine.filterMonthlyGoalsByMode(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid, "MY")
        }
        val scopedWeekly = if (scopeForDialog == "COMMON") {
            GoalPlanningEngine.filterWeeklyGoalsByMode(uiState.weeklyGoals, uiState.sharedWeeklyGoals, myUid, "COMMON")
        } else {
            GoalPlanningEngine.filterWeeklyGoalsByMode(uiState.weeklyGoals, uiState.sharedWeeklyGoals, myUid, "MY")
        }
        UpgradedTaskEditorDialog(
            existing = editing,
            monthlyGoals = scopedMonthly,
            weeklyGoals = scopedWeekly,
            defaultScope = if (todoMode == "COMMON") "COMMON" else "PERSONAL",
            canCreateCommon = isConnected,
            onDismiss = { showDialog = false },
            onSave = { payload ->
                val isCommonEdit = editing != null && editing?.planningScope == "COMMON"
                viewModel.saveTask(
                    existingId = editing?.id,
                    title = payload.title,
                    description = payload.description,
                    dueTime = payload.dueTime,
                    priority = payload.priority,
                    status = editing?.status ?: TaskStatus.PENDING.name,
                    recordDate = payload.recordDate,
                    category = payload.category,
                    startDate = payload.startDate,
                    deadlineDate = payload.deadlineDate,
                    reminderEnabled = payload.reminderEnabled,
                    monthlyGoalId = payload.monthlyGoalId,
                    weeklyGoalId = payload.weeklyGoalId,
                    originalRecordDate = editing?.originalRecordDate.orEmpty(),
                    carryForwardCount = editing?.carryForwardCount ?: 0L,
                    carryForwardHistory = editing?.carryForwardHistory.orEmpty(),
                    completedDate = editing?.completedDate.orEmpty(),
                    planningScope = payload.planningScope,
                    privateOnly = payload.privateOnly,
                    isOwnDoc = editing == null || editing?.userId == myUid,
                    notifyChangeReason = if (isCommonEdit) "updated common task \"${payload.title}\"" else null
                )
                // Auto-switch todo mode & section so newly saved Personal or Common task is immediately visible
                if (payload.planningScope == "COMMON" && todoMode != "COMMON") {
                    todoMode = "COMMON"
                    activeSection = "ALL"
                } else if (payload.planningScope == "PERSONAL" && todoMode != "MY") {
                    todoMode = "MY"
                    activeSection = "ALL"
                } else if (payload.recordDate.isNotBlank() && payload.recordDate != today && activeSection == "TODAY") {
                    activeSection = if (payload.recordDate > today) "UPCOMING" else "ALL"
                }
                showDialog = false
            }
        )
    }

    carryForwardTask?.let { t ->
        val linkedCount = uiState.schedules.count { it.linkedTaskId == t.id }
        OverdueCarryForwardDialog(
            task = t,
            linkedScheduleCount = linkedCount,
            onDismiss = { carryForwardTask = null },
            onMoveToDate = { targetDate, reason, updateLinked ->
                viewModel.rescheduleOrCarryForwardTask(t, targetDate, reason, updateLinked)
                carryForwardTask = null
            }
        )
    }

    historyTask?.let { t ->
        TaskHistoryDialog(
            task = t,
            parentMonthlyTitle = monthlyMap[t.monthlyGoalId],
            parentWeeklyTitle = weeklyMap[t.weeklyGoalId],
            onDismiss = { historyTask = null }
        )
    }

    deletingTask?.let { t ->
        AlertDialog(
            onDismissRequest = { deletingTask = null },
            title = { Text(if (t.planningScope == "COMMON") "Delete Common Task?" else "Delete Task?") },
            text = { Text("Delete '${t.title}'? Any linked Daily Schedule activities will be safely preserved.") },
            confirmButton = {
                Button(onClick = { viewModel.deleteTask(t.id); deletingTask = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingTask = null }) { Text("Cancel") } }
        )
    }

    if (showTodoGoalDialog) {
        MonthlyGoalEditorDialog(
            existing = editingTodoGoal,
            defaultYear = goalYear,
            defaultMonth = goalMonth,
            defaultScope = if (todoMode == "COMMON") "COMMON" else "PERSONAL",
            canCreateCommon = isConnected,
            onDismiss = { showTodoGoalDialog = false },
            onSave = { title, desc, cat, y, m, startD, endD, targetV, doneV, unit, prio, rem, scope, priv ->
                viewModel.saveMonthlyGoal(
                    existingId = editingTodoGoal?.id,
                    title = title,
                    description = desc,
                    category = cat,
                    targetYear = y,
                    targetMonth = m,
                    startDate = startD,
                    endDate = endD,
                    targetValue = targetV,
                    completedValue = doneV,
                    unitLabel = unit,
                    priority = prio,
                    status = when {
                        doneV >= targetV -> "COMPLETED"
                        doneV > 0.0 -> "IN_PROGRESS"
                        else -> "PENDING"
                    },
                    reminderEnabled = rem,
                    planningScope = scope,
                    privateOnly = priv,
                    isOwnDoc = editingTodoGoal == null || editingTodoGoal?.userId == myUid
                )
                showTodoGoalDialog = false
            }
        )
    }

    deletingTodoGoal?.let { g ->
        AlertDialog(
            onDismissRequest = { deletingTodoGoal = null },
            title = { Text("Delete Monthly Goal?") },
            text = { Text("Delete '${g.title}'? Its milestones will be removed, while linked tasks stay preserved.") },
            confirmButton = {
                Button(onClick = { viewModel.deleteMonthlyGoal(g.id); deletingTodoGoal = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingTodoGoal = null }) { Text("Cancel") } }
        )
    }

    if (showSettingsDialog) {
        PlanningSettingsDialog(
            settings = uiState.planningSettings,
            onDismiss = { showSettingsDialog = false },
            onSave = { updated -> viewModel.updatePlanningSettings { updated } }
        )
    }
}
