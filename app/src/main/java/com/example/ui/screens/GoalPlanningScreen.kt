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
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Splitscreen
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.GoalCategory
import com.example.data.model.GoalStatus
import com.example.data.model.MonthlyGoal
import com.example.data.model.PlanningScope
import com.example.data.model.SyllabusSubjectRecord
import com.example.data.model.TaskStatus
import com.example.data.model.WeeklyGoal
import com.example.ui.components.BhindlaSegmentedTabs
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FriendConnectionCard
import com.example.ui.components.PrivateHiddenNoteBadge
import com.example.ui.components.ThreeModeProgressDashboardSection
import com.example.ui.components.ThreeModeSegmentedSelector
import com.example.util.DateTimeUtils
import com.example.util.GoalPlanningEngine
import com.example.util.MonthlyGoalMetrics
import com.example.util.ParsedSyllabusDraft
import com.example.util.PlanningViewMode
import com.example.util.SyllabusEngine
import com.example.util.WeeklyGoalMetrics
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel

@Composable
fun GoalPlanningScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onOpenTodo: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenFriendDetails: (() -> Unit)? = null
) {
    val today = DateTimeUtils.todayDate()
    val todayYm = remember(today) { GoalPlanningEngine.extractYearMonth(today) }
    val myUid = uiState.profile?.userId.orEmpty()
    val friendUid = uiState.friendUserId
    val friendName = uiState.friendDisplayName
    val isFriendConnected = uiState.isFriendConnected

    val isHindi = uiState.profile?.language == "hi"
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    val weekStartDay = uiState.planningSettings.weekStartDay.coerceIn(1, 7)
    var planningMode by remember { mutableStateOf(if (isFriendConnected) "COMMON" else "MY") } // MY, FRIEND, COMMON (unified shared+both)
    var userPickedPlanningMode by remember { mutableStateOf(false) }
    LaunchedEffect(isFriendConnected) {
        if (isFriendConnected && !userPickedPlanningMode) {
            planningMode = "COMMON"
        }
    }
    var filterYear by remember { mutableIntStateOf(todayYm.first) }
    var filterMonth by remember { mutableIntStateOf(todayYm.second) }
    var showAllHistory by remember { mutableStateOf(false) }
    var monthlyStatusFilter by remember { mutableStateOf("ALL") }
    var monthlyCategoryFilter by remember { mutableStateOf("ALL") }

    var weeklyParentFilter by remember { mutableStateOf("ALL") } // ALL, INDEPENDENT, or monthlyGoalId
    var weeklyCompletionFilter by remember { mutableStateOf("ALL") } // ALL, INCOMPLETE, COMPLETED

    var calendarSelectedDate by remember { mutableStateOf(today) }

    var showSettingsDialog by remember { mutableStateOf(false) }
    var showMonthlyEditor by remember { mutableStateOf(false) }
    var editingMonthly by remember { mutableStateOf<MonthlyGoal?>(null) }
    var dividingMonthly by remember { mutableStateOf<MonthlyGoal?>(null) }
    var deletingMonthly by remember { mutableStateOf<MonthlyGoal?>(null) }

    var showWeeklyEditor by remember { mutableStateOf(false) }
    var editingWeekly by remember { mutableStateOf<WeeklyGoal?>(null) }
    var preselectedMonthlyForWeekly by remember { mutableStateOf("") }
    var deletingWeekly by remember { mutableStateOf<WeeklyGoal?>(null) }

    var showTaskDialog by remember { mutableStateOf(false) }
    var taskPreselectedDate by remember { mutableStateOf(today) }
    var taskPreselectedMonthlyId by remember { mutableStateOf("") }
    var taskPreselectedWeeklyId by remember { mutableStateOf("") }

    var showScheduleDialog by remember { mutableStateOf(false) }
    var schedulePreselectedDate by remember { mutableStateOf(today) }

    var showSyllabusEditor by remember { mutableStateOf(false) }
    var editingSyllabus by remember { mutableStateOf<SyllabusSubjectRecord?>(null) }
    var scannedSyllabusDraft by remember { mutableStateOf<ParsedSyllabusDraft?>(null) }
    var scannedSyllabusDrafts by remember { mutableStateOf<List<ParsedSyllabusDraft>>(emptyList()) }
    var editingDraftIndex by remember { mutableStateOf<Int?>(null) }
    var deletingSyllabus by remember { mutableStateOf<SyllabusSubjectRecord?>(null) }

    // Personal-only data for My Overview cards (strictly never mixes Friend's data)
    val myPersonalMonthly = remember(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid) {
        GoalPlanningEngine.filterMonthlyGoalsByMode(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid, "MY")
    }
    val myPersonalWeekly = remember(uiState.weeklyGoals, uiState.sharedWeeklyGoals, myUid) {
        GoalPlanningEngine.filterWeeklyGoalsByMode(uiState.weeklyGoals, uiState.sharedWeeklyGoals, myUid, "MY")
    }
    val myPersonalTasks = remember(uiState.tasks, uiState.sharedTasks, myUid) {
        GoalPlanningEngine.filterTasksByMode(uiState.tasks, uiState.sharedTasks, myUid, "MY")
    }
    val myPersonalSchedules = remember(uiState.schedules, uiState.sharedSchedules, myUid) {
        GoalPlanningEngine.filterSchedulesByMode(uiState.schedules, uiState.sharedSchedules, myUid, "MY")
    }

    val dashboardSummary = remember(today, myPersonalMonthly, myPersonalWeekly, myPersonalTasks, myPersonalSchedules) {
        GoalPlanningEngine.buildPlanningDashboardSummary(
            today = today,
            monthlyGoals = myPersonalMonthly,
            weeklyGoals = myPersonalWeekly,
            tasks = myPersonalTasks,
            schedules = myPersonalSchedules
        )
    }

    val myName = uiState.profile?.displayName?.ifBlank { "You" } ?: "You"
    val threeModeSummary = remember(
        today, myUid, myName, friendUid, friendName,
        uiState.schedules, uiState.sharedSchedules,
        uiState.tasks, uiState.sharedTasks,
        uiState.monthlyGoals, uiState.sharedMonthlyGoals,
        uiState.weeklyGoals, uiState.sharedWeeklyGoals,
        uiState.sharedCompletions
    ) {
        GoalPlanningEngine.buildThreeModeProgressSummary(
            today = today,
            myUid = myUid,
            myName = myName,
            friendUid = friendUid,
            friendName = friendName,
            ownSchedules = uiState.schedules,
            sharedSchedules = uiState.sharedSchedules,
            ownTasks = uiState.tasks,
            sharedTasks = uiState.sharedTasks,
            ownMonthlyGoals = uiState.monthlyGoals,
            sharedMonthlyGoals = uiState.sharedMonthlyGoals,
            ownWeeklyGoals = uiState.weeklyGoals,
            sharedWeeklyGoals = uiState.sharedWeeklyGoals,
            completions = uiState.sharedCompletions
        )
    }

    // Mode-filtered datasets: COMMON unifies shared Common + You + Friend's visible items in one tab
    val effectiveFilterMode = if (planningMode == "COMMON" && isFriendConnected) "BOTH" else planningMode
    val modeMonthlyGoals = remember(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid, effectiveFilterMode) {
        GoalPlanningEngine.filterMonthlyGoalsByMode(uiState.monthlyGoals, uiState.sharedMonthlyGoals, myUid, effectiveFilterMode)
    }
    val modeWeeklyGoals = remember(uiState.weeklyGoals, uiState.sharedWeeklyGoals, myUid, effectiveFilterMode) {
        GoalPlanningEngine.filterWeeklyGoalsByMode(uiState.weeklyGoals, uiState.sharedWeeklyGoals, myUid, effectiveFilterMode)
    }
    val modeTasks = remember(uiState.tasks, uiState.sharedTasks, uiState.sharedCompletions, myUid, effectiveFilterMode) {
        val raw = GoalPlanningEngine.filterTasksByMode(uiState.tasks, uiState.sharedTasks, myUid, effectiveFilterMode)
        raw.map { t ->
            if (t.planningScope == "COMMON") {
                val myStatus = GoalPlanningEngine.resolveIndividualStatus(
                    itemType = "TASK",
                    itemId = t.id,
                    userId = myUid,
                    creatorUserId = t.userId,
                    creatorFallbackStatus = t.status,
                    completions = uiState.sharedCompletions
                )
                t.copy(status = myStatus)
            } else t
        }
    }
    val modeSchedules = remember(uiState.schedules, uiState.sharedSchedules, uiState.sharedCompletions, myUid, effectiveFilterMode) {
        val raw = GoalPlanningEngine.filterSchedulesByMode(uiState.schedules, uiState.sharedSchedules, myUid, effectiveFilterMode)
        raw.map { s ->
            if (s.planningScope == "COMMON") {
                val myStatus = GoalPlanningEngine.resolveIndividualStatus(
                    itemType = "SCHEDULE",
                    itemId = s.id,
                    userId = myUid,
                    creatorUserId = s.userId,
                    creatorFallbackStatus = s.status,
                    completions = uiState.sharedCompletions
                )
                s.copy(status = myStatus)
            } else s
        }
    }

    val monthlyMetrics = remember(modeMonthlyGoals, modeWeeklyGoals, modeTasks, uiState.sharedCompletions, myUid, planningMode, today) {
        modeMonthlyGoals.map { g ->
            val effectiveGoal = if (g.planningScope == "COMMON") {
                val myDone = GoalPlanningEngine.resolveIndividualProgressValue(
                    itemType = "MONTHLY_GOAL",
                    itemId = g.id,
                    userId = myUid,
                    creatorUserId = g.userId,
                    creatorFallbackValue = g.completedValue,
                    completions = uiState.sharedCompletions
                )
                val myStat = GoalPlanningEngine.resolveIndividualStatus(
                    itemType = "MONTHLY_GOAL",
                    itemId = g.id,
                    userId = myUid,
                    creatorUserId = g.userId,
                    creatorFallbackStatus = g.status,
                    completions = uiState.sharedCompletions
                )
                g.copy(completedValue = myDone, status = myStat)
            } else g
            GoalPlanningEngine.computeMonthlyGoalMetrics(effectiveGoal, modeWeeklyGoals, modeTasks, today)
        }
    }

    val filteredMonthlyMetrics = remember(monthlyMetrics, filterYear, filterMonth, showAllHistory, monthlyStatusFilter, monthlyCategoryFilter) {
        monthlyMetrics.filter { m ->
            val matchPeriod = showAllHistory || (m.goal.targetYear == filterYear.toLong() && m.goal.targetMonth == filterMonth.toLong())
            val matchStatus = monthlyStatusFilter == "ALL" || m.effectiveStatus.name == monthlyStatusFilter
            val matchCat = monthlyCategoryFilter == "ALL" || m.goal.category.equals(monthlyCategoryFilter, ignoreCase = true)
            matchPeriod && matchStatus && matchCat
        }
    }

    val monthWeeks = remember(filterYear, filterMonth, weekStartDay) {
        GoalPlanningEngine.calendarWeeksForMonth(filterYear, filterMonth, weekStartDay)
    }

    val weeklyMetricsForMonth = remember(modeWeeklyGoals, modeTasks, uiState.sharedCompletions, myUid, filterYear, filterMonth, weeklyParentFilter, weeklyCompletionFilter, today) {
        modeWeeklyGoals
            .filter { it.targetYear == filterYear.toLong() && it.targetMonth == filterMonth.toLong() }
            .map { g ->
                val effectiveGoal = if (g.planningScope == "COMMON") {
                    val myDone = GoalPlanningEngine.resolveIndividualProgressValue(
                        itemType = "WEEKLY_GOAL",
                        itemId = g.id,
                        userId = myUid,
                        creatorUserId = g.userId,
                        creatorFallbackValue = g.completedValue,
                        completions = uiState.sharedCompletions
                    )
                    val myStat = GoalPlanningEngine.resolveIndividualStatus(
                        itemType = "WEEKLY_GOAL",
                        itemId = g.id,
                        userId = myUid,
                        creatorUserId = g.userId,
                        creatorFallbackStatus = g.status,
                        completions = uiState.sharedCompletions
                    )
                    g.copy(completedValue = myDone, status = myStat)
                } else g
                GoalPlanningEngine.computeWeeklyGoalMetrics(effectiveGoal, modeTasks, today)
            }
            .filter { m ->
                val matchParent = when (weeklyParentFilter) {
                    "ALL" -> true
                    "INDEPENDENT" -> m.goal.monthlyGoalId.isBlank()
                    else -> m.goal.monthlyGoalId == weeklyParentFilter
                }
                val matchCompletion = when (weeklyCompletionFilter) {
                    "INCOMPLETE" -> m.effectiveStatus != GoalStatus.COMPLETED
                    "COMPLETED" -> m.effectiveStatus == GoalStatus.COMPLETED
                    else -> true
                }
                matchParent && matchCompletion
            }
    }

    val monthlyTitleById = remember(modeMonthlyGoals) {
        modeMonthlyGoals.associate { it.id to it.title }
    }

    val canAddInCurrentMode = planningMode == "BOTH" || planningMode == "MY" || (planningMode == "COMMON" && isFriendConnected)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = "Goals & Planning",
                subtitle = "Personal • Friend • Common Planning",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier.testTag("goal_planning_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Planning settings")
                    }
                }
            )
        },
        floatingActionButton = {
            if ((selectedTab == 1 || selectedTab == 2) && canAddInCurrentMode) {
                FloatingActionButton(
                    onClick = {
                        if (selectedTab == 1) {
                            editingMonthly = null
                            showMonthlyEditor = true
                        } else {
                            editingWeekly = null
                            preselectedMonthlyForWeekly = if (weeklyParentFilter != "ALL" && weeklyParentFilter != "INDEPENDENT") weeklyParentFilter else ""
                            showWeeklyEditor = true
                        }
                    },
                    modifier = Modifier.testTag(if (selectedTab == 1) "add_monthly_goal_fab" else "add_weekly_goal_fab")
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = if (selectedTab == 1) "Add monthly goal" else "Add weekly goal"
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BhindlaSegmentedTabs(
                    tabs = listOf(
                        if (isHindi) "ओवरव्यू" else "Overview",
                        if (isHindi) "मासिक" else "Monthly",
                        if (isHindi) "साप्ताहिक" else "Weekly",
                        if (isHindi) "कैलेंडर" else "Calendar",
                        if (isHindi) "सिलेबस" else "Syllabus"
                    ),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    testTagPrefix = "planning_tab"
                )
            }

            if (!uiState.carryForwardBannerMessage.isNullOrBlank()) {
                item {
                    CarryForwardBannerCard(
                        message = uiState.carryForwardBannerMessage,
                        onDismiss = { viewModel.dismissCarryForwardBanner() }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    // --- TAB 0: OVERVIEW PLANNING DASHBOARD ---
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
                                        Text("TODAY • ${GoalPlanningEngine.shortDateDisplay(today)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Text(
                                            text = "${dashboardSummary.todayCompletedTasks}/${dashboardSummary.todayTotalTasks} tasks • ${dashboardSummary.todayOverdueTasks} overdue • ${dashboardSummary.todayScheduleCompleted}/${dashboardSummary.todayScheduleTotal} schedule",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    val todayPct = if (dashboardSummary.todayTotalTasks > 0) {
                                        dashboardSummary.todayCompletedTasks.toFloat() / dashboardSummary.todayTotalTasks
                                    } else 0f
                                    CircularProgressRing(progress = todayPct, size = 60.dp, strokeWidth = 6.dp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(onClick = onOpenTodo, modifier = Modifier.weight(1f).testTag("overview_open_todo")) {
                                        Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("To-Do List")
                                    }
                                    OutlinedButton(onClick = onOpenSchedule, modifier = Modifier.weight(1f).testTag("overview_open_schedule")) {
                                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Schedule")
                                    }
                                }
                            }
                        }
                    }

                    // Prominent College Syllabus & Exam Tracker card right in Overview
                    item {
                        val overviewSyl = remember(
                            uiState.syllabusSubjects,
                            uiState.sharedSyllabusSubjects,
                            uiState.sharedCompletions,
                            today
                        ) {
                            SyllabusEngine.computeComparisonSummary(
                                allOwnSubjects = uiState.syllabusSubjects,
                                allSharedSubjects = uiState.sharedSyllabusSubjects,
                                myUserId = viewModel.currentUserId,
                                friendUserId = friendUid.orEmpty(),
                                sharedCompletions = uiState.sharedCompletions,
                                todayDate = today
                            )
                        }
                        Card(
                            onClick = { selectedTab = 4 },
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().testTag("overview_open_syllabus_card")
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
                                            text = if (isHindi) "📚 कॉलेज सिलेबस व एग्जाम ट्रैकर" else "📚 College Syllabus & Exam Tracker",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = if (isHindi) {
                                                "${overviewSyl.totalSubjectsForMe} विषय • आप ${overviewSyl.myOverallPercent}%" +
                                                    (if (isFriendConnected) " • $friendName ${overviewSyl.friendOverallPercent}%" else "") +
                                                    " • Photo/PDF अपलोड"
                                            } else {
                                                "${overviewSyl.totalSubjectsForMe} subjects • You ${overviewSyl.myOverallPercent}%" +
                                                    (if (isFriendConnected) " • $friendName ${overviewSyl.friendOverallPercent}%" else "") +
                                                    " • Photo/PDF Scan"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    Button(
                                        onClick = { selectedTab = 4 },
                                        modifier = Modifier.testTag("overview_open_syllabus_btn")
                                    ) {
                                        Text(if (isHindi) "खोलें" else "Open")
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { overviewSyl.myOverallPercent / 100f },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }

                    // Tabular Planning Comparison & Tappable Friend Name Entry
                    item {
                        ThreeModeProgressDashboardSection(
                            summary = threeModeSummary,
                            friendName = friendName,
                            isFriendConnected = isFriendConnected,
                            onTapFriendName = onOpenFriendDetails
                        )
                    }

                    item {
                        FriendConnectionCard(
                            uiState = uiState,
                            viewModel = viewModel,
                            compactWhenConnected = true
                        )
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "THIS WEEK • Week ${dashboardSummary.currentWeekSpan.weekIndex}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${dashboardSummary.currentWeekSpan.shortRangeLabel} • ${dashboardSummary.thisWeekRemainingTasks} remaining task(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${(dashboardSummary.thisWeekProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { dashboardSummary.thisWeekProgress },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                                )
                                if (dashboardSummary.thisWeekGoals.isEmpty()) {
                                    Text("No weekly targets set for this week yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    dashboardSummary.thisWeekGoals.take(4).forEach { wm ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("• ${wm.goal.title}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                            Text("${wm.progressPercent}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                                TextButton(onClick = { selectedTab = 2 }) { Text("Manage Weekly Goals →") }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "THIS MONTH • ${GoalPlanningEngine.monthDisplayName(dashboardSummary.currentYear, dashboardSummary.currentMonth)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${dashboardSummary.thisMonthCompletedGoals} completed • ${dashboardSummary.thisMonthPendingGoals} active/pending",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${(dashboardSummary.thisMonthProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { dashboardSummary.thisMonthProgress },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                                )
                                if (dashboardSummary.thisMonthGoals.isEmpty()) {
                                    Text("No monthly goals yet. Create one to break big targets into weekly steps.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    dashboardSummary.thisMonthGoals.take(4).forEach { mm ->
                                        val cat = GoalCategory.fromRaw(mm.goal.category)
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${cat.emoji} ${mm.goal.title}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                            Text("${mm.progressPercent}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { selectedTab = 1 }) { Text("Monthly Goals →") }
                                }
                            }
                        }
                    }

                    if (dashboardSummary.upcomingDeadlines.isNotEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Upcoming Deadlines", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    dashboardSummary.upcomingDeadlines.forEach { (dateIso, label) ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                            Text(GoalPlanningEngine.shortDateDisplay(dateIso), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // --- TAB 1: MONTHLY GOALS (PERSONAL / FRIEND / COMMON) ---
                    item {
                        ThreeModeSegmentedSelector(
                            selectedMode = planningMode,
                            myLabel = "My",
                            friendLabel = friendName.take(9),
                            commonLabel = "Common",
                            onSelectMode = {
                                userPickedPlanningMode = true
                                planningMode = it
                            }
                        )
                    }
                    if (planningMode == "FRIEND" || planningMode == "COMMON") {
                        item {
                            FriendConnectionCard(
                                uiState = uiState,
                                viewModel = viewModel,
                                compactWhenConnected = true
                            )
                        }
                    }
                    item {
                        MonthSelectorCard(
                            year = filterYear,
                            month = filterMonth,
                            showAllHistory = showAllHistory,
                            onPrev = {
                                showAllHistory = false
                                val (ny, nm) = GoalPlanningEngine.shiftMonth(filterYear, filterMonth, -1)
                                filterYear = ny; filterMonth = nm
                            },
                            onNext = {
                                showAllHistory = false
                                val (ny, nm) = GoalPlanningEngine.shiftMonth(filterYear, filterMonth, 1)
                                filterYear = ny; filterMonth = nm
                            },
                            onJumpToday = {
                                showAllHistory = false
                                filterYear = todayYm.first; filterMonth = todayYm.second
                            },
                            onToggleHistory = { showAllHistory = !showAllHistory }
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("ALL" to "All", "PENDING" to "Pending", "IN_PROGRESS" to "In Progress", "COMPLETED" to "Completed", "OVERDUE" to "Overdue").forEach { (k, lbl) ->
                                    FilterChip(selected = monthlyStatusFilter == k, onClick = { monthlyStatusFilter = k }, label = { Text(lbl) })
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(selected = monthlyCategoryFilter == "ALL", onClick = { monthlyCategoryFilter = "ALL" }, label = { Text("All Categories") })
                                GoalCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = monthlyCategoryFilter == cat.name,
                                        onClick = { monthlyCategoryFilter = cat.name },
                                        label = { Text("${cat.emoji} ${cat.labelEn}") }
                                    )
                                }
                            }
                        }
                    }

                    if (filteredMonthlyMetrics.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Flag,
                                title = when (planningMode) {
                                    "FRIEND" -> "No shared monthly goals from $friendName"
                                    "COMMON" -> "No common monthly goals yet"
                                    else -> "No monthly goals in this view"
                                },
                                subtitle = when (planningMode) {
                                    "FRIEND" -> "Friend's private goals stay hidden; shared personal monthly goals appear here read-only."
                                    "COMMON" -> if (isFriendConnected) "Tap + to create a shared monthly goal tracked independently by both of you." else "Connect with a friend above to create shared monthly goals."
                                    else -> "Tap + to create a monthly goal, set a custom deadline, and divide it into weekly targets."
                                }
                            )
                        }
                    } else {
                        items(filteredMonthlyMetrics, key = { it.goal.id }) { m ->
                            val isCommon = m.goal.planningScope == PlanningScope.COMMON.name
                            val isFriendPersonal = !isCommon && m.goal.userId.isNotBlank() && m.goal.userId != myUid
                            val isFriendReadOnly = planningMode == "FRIEND" || isFriendPersonal
                            val myCommonDone = if (isCommon) {
                                GoalPlanningEngine.resolveIndividualProgressValue(
                                    "MONTHLY_GOAL", m.goal.id, myUid, m.goal.userId, m.goal.completedValue, uiState.sharedCompletions
                                )
                            } else m.goal.completedValue
                            val friendCommonDone = if (isCommon && !friendUid.isNullOrBlank()) {
                                GoalPlanningEngine.resolveIndividualProgressValue(
                                    "MONTHLY_GOAL", m.goal.id, friendUid, m.goal.userId, 0.0, uiState.sharedCompletions
                                )
                            } else null

                            MonthlyGoalCard(
                                metrics = m,
                                readOnly = isFriendReadOnly,
                                canDelete = !isFriendReadOnly && m.goal.userId == myUid,
                                isCommon = isCommon,
                                friendName = friendName,
                                myCommonValue = myCommonDone,
                                friendCommonValue = friendCommonDone,
                                onDivideIntoWeeks = { dividingMonthly = m.goal },
                                onAddWeeklyGoal = {
                                    editingWeekly = null
                                    preselectedMonthlyForWeekly = m.goal.id
                                    filterYear = m.goal.targetYear.toInt()
                                    filterMonth = m.goal.targetMonth.toInt()
                                    showWeeklyEditor = true
                                },
                                onManualAdjust = { delta ->
                                    val base = if (isCommon) myCommonDone else m.goal.completedValue
                                    viewModel.updateMonthlyGoalManualProgress(m.goal, base + delta)
                                },
                                onEdit = { editingMonthly = m.goal; showMonthlyEditor = true },
                                onDelete = { deletingMonthly = m.goal }
                            )
                        }
                    }
                }

                2 -> {
                    // --- TAB 2: WEEKLY GOALS (PERSONAL / FRIEND / COMMON) ---
                    item {
                        ThreeModeSegmentedSelector(
                            selectedMode = planningMode,
                            myLabel = "My",
                            friendLabel = friendName.take(9),
                            commonLabel = "Common",
                            onSelectMode = {
                                userPickedPlanningMode = true
                                planningMode = it
                            }
                        )
                    }
                    if (planningMode == "FRIEND" || planningMode == "COMMON") {
                        item {
                            FriendConnectionCard(
                                uiState = uiState,
                                viewModel = viewModel,
                                compactWhenConnected = true
                            )
                        }
                    }
                    item {
                        MonthSelectorCard(
                            year = filterYear,
                            month = filterMonth,
                            showAllHistory = false,
                            showHistoryButton = false,
                            onPrev = {
                                val (ny, nm) = GoalPlanningEngine.shiftMonth(filterYear, filterMonth, -1)
                                filterYear = ny; filterMonth = nm
                            },
                            onNext = {
                                val (ny, nm) = GoalPlanningEngine.shiftMonth(filterYear, filterMonth, 1)
                                filterYear = ny; filterMonth = nm
                            },
                            onJumpToday = { filterYear = todayYm.first; filterMonth = todayYm.second },
                            onToggleHistory = {}
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(selected = weeklyParentFilter == "ALL", onClick = { weeklyParentFilter = "ALL" }, label = { Text("All Monthly Goals") })
                                FilterChip(selected = weeklyParentFilter == "INDEPENDENT", onClick = { weeklyParentFilter = "INDEPENDENT" }, label = { Text("Independent") })
                                modeMonthlyGoals
                                    .filter { it.targetYear == filterYear.toLong() && it.targetMonth == filterMonth.toLong() }
                                    .forEach { mg ->
                                        FilterChip(
                                            selected = weeklyParentFilter == mg.id,
                                            onClick = { weeklyParentFilter = mg.id },
                                            label = { Text(mg.title.take(18)) }
                                        )
                                    }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("ALL" to "All", "INCOMPLETE" to "Incomplete", "COMPLETED" to "Completed").forEach { (k, lbl) ->
                                    FilterChip(selected = weeklyCompletionFilter == k, onClick = { weeklyCompletionFilter = k }, label = { Text(lbl) })
                                }
                            }
                        }
                    }

                    monthWeeks.forEach { span ->
                        val weekItems = weeklyMetricsForMonth.filter { it.goal.weekIndex == span.weekIndex.toLong() }
                        item(key = "wk_hdr_${span.year}_${span.month}_${span.weekIndex}") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Week ${span.weekIndex} • ${span.shortRangeLabel}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "${weekItems.size} goal(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                        if (weekItems.isEmpty()) {
                            item(key = "wk_empty_${span.year}_${span.month}_${span.weekIndex}") {
                                Text(
                                    text = "No weekly goals assigned to Week ${span.weekIndex} yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                        } else {
                            items(weekItems, key = { it.goal.id }) { wm ->
                                val isCommon = wm.goal.planningScope == PlanningScope.COMMON.name
                                val isFriendPersonal = !isCommon && wm.goal.userId.isNotBlank() && wm.goal.userId != myUid
                                val isFriendReadOnly = planningMode == "FRIEND" || isFriendPersonal
                                val myCommonDone = if (isCommon) {
                                    GoalPlanningEngine.resolveIndividualProgressValue(
                                        "WEEKLY_GOAL", wm.goal.id, myUid, wm.goal.userId, wm.goal.completedValue, uiState.sharedCompletions
                                    )
                                } else wm.goal.completedValue
                                val friendCommonDone = if (isCommon && !friendUid.isNullOrBlank()) {
                                    GoalPlanningEngine.resolveIndividualProgressValue(
                                        "WEEKLY_GOAL", wm.goal.id, friendUid, wm.goal.userId, 0.0, uiState.sharedCompletions
                                    )
                                } else null

                                WeeklyGoalCard(
                                    metrics = wm,
                                    parentMonthlyTitle = monthlyTitleById[wm.goal.monthlyGoalId],
                                    readOnly = isFriendReadOnly,
                                    canDelete = !isFriendReadOnly && wm.goal.userId == myUid,
                                    isCommon = isCommon,
                                    friendName = friendName,
                                    myCommonValue = myCommonDone,
                                    friendCommonValue = friendCommonDone,
                                    onAddDailyTask = {
                                        taskPreselectedDate = if (today >= wm.goal.weekStartDate && today <= wm.goal.weekEndDate) today else wm.goal.weekStartDate.ifBlank { today }
                                        taskPreselectedMonthlyId = wm.goal.monthlyGoalId
                                        taskPreselectedWeeklyId = wm.goal.id
                                        showTaskDialog = true
                                    },
                                    onManualAdjust = { delta ->
                                        val base = if (isCommon) myCommonDone else wm.goal.completedValue
                                        viewModel.updateWeeklyGoalManualProgress(wm.goal, base + delta)
                                    },
                                    onEdit = { editingWeekly = wm.goal; showWeeklyEditor = true },
                                    onDelete = { deletingWeekly = wm.goal }
                                )
                            }
                        }
                    }
                }

                3 -> {
                    // --- TAB 3: UNIFIED SMART PLANNING CALENDAR (3 CLEAN PILLS: MY | FRIEND | COMMON) ---
                    item {
                        ThreeModeSegmentedSelector(
                            selectedMode = planningMode,
                            myLabel = "My",
                            friendLabel = friendName.take(9),
                            commonLabel = "Common",
                            onSelectMode = {
                                userPickedPlanningMode = true
                                planningMode = it
                            }
                        )
                    }
                    if (planningMode == "FRIEND" || planningMode == "COMMON") {
                        item {
                            FriendConnectionCard(
                                uiState = uiState,
                                viewModel = viewModel,
                                compactWhenConnected = true
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenSchedule,
                                modifier = Modifier.weight(1f).testTag("calendar_open_schedule_btn")
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(if (isHindi) "शेड्यूल / हैबिट शीट" else "Schedule & Habits")
                            }
                            OutlinedButton(
                                onClick = onOpenTodo,
                                modifier = Modifier.weight(1f).testTag("calendar_open_todo_btn")
                            ) {
                                Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(if (isHindi) "टू-डू लिस्ट" else "To-Do List")
                            }
                        }
                    }
                    item {
                        PlanningCalendarContent(
                            monthlyGoals = modeMonthlyGoals,
                            weeklyGoals = modeWeeklyGoals,
                            tasks = modeTasks,
                            schedules = modeSchedules,
                            selectedDate = calendarSelectedDate,
                            onSelectDate = { calendarSelectedDate = it },
                            onToggleTask = { viewModel.toggleTaskCompletion(it) },
                            onAddTaskForDate = { d ->
                                taskPreselectedDate = d
                                taskPreselectedMonthlyId = ""
                                taskPreselectedWeeklyId = ""
                                showTaskDialog = true
                            },
                            onAddScheduleForDate = { d ->
                                schedulePreselectedDate = d
                                showScheduleDialog = true
                            },
                            readOnly = planningMode == "FRIEND",
                            habitLogs = uiState.habitLogs,
                            routineVersions = uiState.routineVersions,
                            ownerUid = if (planningMode == "FRIEND") (uiState.friendUserId ?: myUid) else myUid,
                            myUid = myUid,
                            friendName = friendName,
                            showOwnerBadges = (planningMode == "COMMON" && isFriendConnected),
                            weekStartDay = weekStartDay,
                            onChangeWeekStartDay = { day ->
                                viewModel.updatePlanningSettings { it.copy(weekStartDay = day) }
                            }
                        )
                    }
                }

                4 -> {
                    // --- TAB 4: COLLEGE SYLLABUS & EXAM TRACKER (MY / FRIEND / COMMON) ---
                    val activeSyllabusMode = when (planningMode) {
                        "FRIEND" -> PlanningViewMode.FRIEND
                        "COMMON" -> PlanningViewMode.COMMON
                        else -> PlanningViewMode.MY
                    }
                    val syllabusList = SyllabusEngine.filterByViewMode(
                        allOwnSubjects = uiState.syllabusSubjects,
                        allSharedSubjects = uiState.sharedSyllabusSubjects,
                        myUserId = viewModel.currentUserId,
                        viewMode = activeSyllabusMode
                    )
                    val syllabusProgressList = syllabusList.map { subj ->
                        SyllabusEngine.computeSubjectProgress(
                            subject = subj,
                            myUserId = viewModel.currentUserId,
                            friendUserId = friendUid.orEmpty(),
                            sharedCompletions = uiState.sharedCompletions,
                            todayDate = today
                        )
                    }.sortedWith(
                        compareBy<com.example.util.SyllabusSubjectProgress> { it.daysUntilExam == null }
                            .thenBy { it.daysUntilExam ?: Int.MAX_VALUE }
                            .thenBy { it.subject.subjectName.lowercase() }
                    )

                    item {
                        ThreeModeSegmentedSelector(
                            selectedMode = if (planningMode == "BOTH") "MY" else planningMode,
                            myLabel = if (isHindi) "मेरा" else "My",
                            friendLabel = if (isHindi) "दोस्त" else "Friend",
                            commonLabel = if (isHindi) "कॉमन" else "Common",
                            onSelectMode = {
                                userPickedPlanningMode = true
                                planningMode = it
                            }
                        )
                    }
                    if (planningMode == "FRIEND" || planningMode == "COMMON") {
                        item {
                            FriendConnectionCard(
                                uiState = uiState,
                                viewModel = viewModel,
                                compactWhenConnected = true
                            )
                        }
                    }

                    if ((planningMode == "FRIEND" || planningMode == "COMMON") && !isFriendConnected) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.MenuBook,
                                title = if (planningMode == "FRIEND") {
                                    if (isHindi) "दोस्त का सिलेबस देखने के लिए जुड़ें" else "Connect to View Friend's Syllabus"
                                } else {
                                    if (isHindi) "कॉमन कॉलेज सिलेबस के लिए जुड़ें" else "Connect for Common College Syllabus"
                                },
                                subtitle = if (isHindi) {
                                    "ऊपर दिए गए Invite Code से अपने कॉलेज दोस्त को जोड़ें और साथ में सिलेबस व एग्जाम ट्रैक करें।"
                                } else {
                                    "Link with your college friend above to share common subjects and compare exam readiness side-by-side."
                                }
                            )
                        }
                    } else {
                        item {
                            CollegeSyllabusHeaderAndActions(
                                uiState = uiState,
                                viewModel = viewModel,
                                activeViewMode = activeSyllabusMode,
                                isHindi = isHindi,
                                onOpenEditorForDrafts = { drafts ->
                                    if (drafts.size == 1) {
                                        editingSyllabus = null
                                        editingDraftIndex = null
                                        scannedSyllabusDrafts = emptyList()
                                        scannedSyllabusDraft = drafts.first()
                                        showSyllabusEditor = true
                                    } else if (drafts.size > 1) {
                                        editingSyllabus = null
                                        editingDraftIndex = null
                                        scannedSyllabusDraft = null
                                        showSyllabusEditor = false
                                        scannedSyllabusDrafts = drafts
                                    }
                                },
                                onOpenManualAdd = {
                                    editingSyllabus = null
                                    editingDraftIndex = null
                                    scannedSyllabusDraft = null
                                    showSyllabusEditor = true
                                },
                                onOpenFriendComparison = {
                                    onOpenFriendDetails?.invoke()
                                }
                            )
                        }

                        if (syllabusProgressList.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.MenuBook,
                                    title = when (activeSyllabusMode) {
                                        PlanningViewMode.FRIEND -> if (isHindi) "$friendName का अभी कोई सिलेबस नहीं" else "No Syllabus from $friendName Yet"
                                        PlanningViewMode.COMMON -> if (isHindi) "अभी कोई कॉमन विषय नहीं" else "No Common Subjects Yet"
                                        PlanningViewMode.MY -> if (isHindi) "अपना पहला कॉलेज सिलेबस जोड़ें" else "Add Your First College Subject"
                                    },
                                    subtitle = if (activeSyllabusMode == PlanningViewMode.FRIEND) {
                                        if (isHindi) "जब $friendName अपना सिलेबस जोड़ेंगे, तो यहाँ लाइव दिखेगा।" else "Subjects shared by $friendName will appear here in real time."
                                    } else {
                                        if (isHindi) "सिलेबस की Photo या PDF अपलोड करें — AI अपने आप Subject → Unit → Sub-unit में बाँट देगा, जिसे आप ऑफ़लाइन भी टिक कर सकते हैं!" else "Upload a Syllabus Photo or PDF to auto-divide into Subject → Unit → Sub-unit, or add manually. Works completely offline!"
                                    }
                                )
                            }
                        } else {
                            items(syllabusProgressList, key = { "syl_${it.subject.id}" }) { progress ->
                                SyllabusSubjectCard(
                                    progress = progress,
                                    myUserId = viewModel.currentUserId,
                                    friendUserId = friendUid.orEmpty(),
                                    friendName = friendName,
                                    isFriendConnected = isFriendConnected,
                                    activeViewMode = activeSyllabusMode,
                                    sharedCompletions = uiState.sharedCompletions,
                                    isHindi = isHindi,
                                    onToggleSubUnit = { unitId, subUnitId, subTitle ->
                                        viewModel.toggleSyllabusSubUnit(
                                            subject = progress.subject,
                                            unitId = unitId,
                                            subUnitId = subUnitId,
                                            subUnitTitle = subTitle
                                        )
                                    },
                                    onEditSubject = {
                                        editingSyllabus = progress.subject
                                        scannedSyllabusDraft = null
                                        showSyllabusEditor = true
                                    },
                                    onDeleteSubject = {
                                        deletingSyllabus = progress.subject
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(76.dp)) }
        }
    }

    if (scannedSyllabusDrafts.isNotEmpty() && !showSyllabusEditor) {
        SyllabusMultiImportDialog(
            drafts = scannedSyllabusDrafts,
            defaultScope = if (planningMode == "COMMON" && isFriendConnected) PlanningScope.COMMON.name else PlanningScope.PERSONAL.name,
            isFriendConnected = isFriendConnected,
            isHindi = isHindi,
            onEditDraft = { idx ->
                val target = scannedSyllabusDrafts.getOrNull(idx) ?: return@SyllabusMultiImportDialog
                editingSyllabus = null
                editingDraftIndex = idx
                scannedSyllabusDraft = target
                showSyllabusEditor = true
            },
            onRemoveDraft = { idx ->
                val remaining = scannedSyllabusDrafts.filterIndexed { i, _ -> i != idx }
                scannedSyllabusDrafts = remaining
            },
            onAddDraft = {
                editingSyllabus = null
                editingDraftIndex = scannedSyllabusDrafts.size
                scannedSyllabusDraft = ParsedSyllabusDraft(
                    subjectName = "",
                    paperCode = "",
                    units = listOf(
                        com.example.data.model.SyllabusUnit(
                            id = "u1",
                            title = "Unit 1",
                            subUnits = listOf(com.example.data.model.SyllabusSubUnit(id = "u1_s1", title = "", completed = false))
                        )
                    ),
                    sourceType = scannedSyllabusDrafts.firstOrNull()?.sourceType ?: "PDF"
                )
                showSyllabusEditor = true
            },
            onDismiss = {
                scannedSyllabusDrafts = emptyList()
                editingDraftIndex = null
            },
            onImportSelected = { selected, scope, privateOnly ->
                viewModel.saveMultipleSyllabusSubjects(
                    drafts = selected,
                    planningScope = scope,
                    privateOnly = privateOnly
                )
                scannedSyllabusDrafts = emptyList()
                editingDraftIndex = null
            }
        )
    }

    if (showSyllabusEditor) {
        SyllabusSubjectEditorDialog(
            existingSubject = editingSyllabus,
            scannedDraft = scannedSyllabusDraft,
            defaultScope = if (planningMode == "COMMON" && isFriendConnected) PlanningScope.COMMON.name else PlanningScope.PERSONAL.name,
            isFriendConnected = isFriendConnected,
            isHindi = isHindi,
            onDismiss = {
                showSyllabusEditor = false
                editingSyllabus = null
                scannedSyllabusDraft = null
                editingDraftIndex = null
            },
            onSave = { existingId, subjectName, paperCode, examDate, units, sourceType, scope, privateOnly ->
                val batchIdx = editingDraftIndex
                if (batchIdx != null && scannedSyllabusDrafts.isNotEmpty()) {
                    val updatedDraft = ParsedSyllabusDraft(
                        subjectName = subjectName,
                        paperCode = paperCode,
                        units = units,
                        sourceType = sourceType
                    )
                    scannedSyllabusDrafts = if (batchIdx in scannedSyllabusDrafts.indices) {
                        scannedSyllabusDrafts.toMutableList().apply { this[batchIdx] = updatedDraft }
                    } else {
                        scannedSyllabusDrafts + updatedDraft
                    }
                    showSyllabusEditor = false
                    editingSyllabus = null
                    scannedSyllabusDraft = null
                    editingDraftIndex = null
                } else {
                    viewModel.saveSyllabusSubject(
                        existingId = existingId,
                        subjectName = subjectName,
                        paperCode = paperCode,
                        examDate = examDate,
                        units = units,
                        sourceType = sourceType,
                        planningScope = scope,
                        privateOnly = privateOnly,
                        isOwnDoc = editingSyllabus == null || editingSyllabus?.userId == viewModel.currentUserId
                    )
                    showSyllabusEditor = false
                    editingSyllabus = null
                    scannedSyllabusDraft = null
                    editingDraftIndex = null
                }
            }
        )
    }

    deletingSyllabus?.let { subj ->
        AlertDialog(
            onDismissRequest = { deletingSyllabus = null },
            title = { Text(if (isHindi) "विषय हटाएं?" else "Delete Subject?") },
            text = {
                Text(
                    if (isHindi) "\"${subj.subjectName}\" और इसकी सभी यूनिट्स हट जाएँगी।"
                    else "\"${subj.subjectName}\" and all its units/sub-units will be removed."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSyllabusSubject(subj.id)
                        deletingSyllabus = null
                    },
                    modifier = Modifier.testTag("confirm_delete_syllabus_btn")
                ) {
                    Text(if (isHindi) "हटाएं" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSyllabus = null }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    if (showSettingsDialog) {
        PlanningSettingsDialog(
            settings = uiState.planningSettings,
            onDismiss = { showSettingsDialog = false },
            onSave = { updated -> viewModel.updatePlanningSettings { updated } }
        )
    }

    if (showMonthlyEditor) {
        MonthlyGoalEditorDialog(
            existing = editingMonthly,
            defaultYear = filterYear,
            defaultMonth = filterMonth,
            defaultScope = if (planningMode == "COMMON" && isFriendConnected) PlanningScope.COMMON.name else PlanningScope.PERSONAL.name,
            canCreateCommon = isFriendConnected,
            onDismiss = { showMonthlyEditor = false },
            onSave = { title, desc, cat, y, m, start, end, target, done, unit, prio, rem, scope, privOnly ->
                viewModel.saveMonthlyGoal(
                    existingId = editingMonthly?.id,
                    title = title,
                    description = desc,
                    category = cat,
                    targetYear = y,
                    targetMonth = m,
                    startDate = start,
                    endDate = end,
                    targetValue = target,
                    completedValue = done,
                    unitLabel = unit,
                    priority = prio,
                    status = editingMonthly?.status ?: "PENDING",
                    reminderEnabled = rem,
                    planningScope = scope,
                    privateOnly = privOnly,
                    isOwnDoc = editingMonthly == null || editingMonthly?.userId == myUid
                )
                filterYear = y.toInt()
                filterMonth = m.toInt()
                showMonthlyEditor = false
            }
        )
    }

    dividingMonthly?.let { mg ->
        DivideMonthlyToWeeklyDialog(
            monthlyGoal = mg,
            onDismiss = { dividingMonthly = null },
            onConfirm = { entries ->
                viewModel.divideMonthlyGoalIntoWeeklyGoals(mg, entries)
                dividingMonthly = null
                filterYear = mg.targetYear.toInt()
                filterMonth = mg.targetMonth.toInt()
                weeklyParentFilter = mg.id
                selectedTab = 2
            }
        )
    }

    deletingMonthly?.let { mg ->
        AlertDialog(
            onDismissRequest = { deletingMonthly = null },
            title = { Text("Delete Monthly Goal?") },
            text = { Text("Delete '${mg.title}'? Any linked weekly goals and daily tasks will be safely kept as independent items.") },
            confirmButton = {
                Button(onClick = { viewModel.deleteMonthlyGoal(mg.id); deletingMonthly = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingMonthly = null }) { Text("Cancel") } }
        )
    }

    if (showWeeklyEditor) {
        WeeklyGoalEditorDialog(
            existing = editingWeekly,
            monthlyGoals = modeMonthlyGoals,
            defaultYear = filterYear,
            defaultMonth = filterMonth,
            preselectedMonthlyGoalId = preselectedMonthlyForWeekly,
            defaultScope = if (planningMode == "COMMON" && isFriendConnected) PlanningScope.COMMON.name else PlanningScope.PERSONAL.name,
            canCreateCommon = isFriendConnected,
            onDismiss = { showWeeklyEditor = false },
            onSave = { mId, title, desc, cat, y, m, wIdx, wStart, wEnd, deadline, target, done, prio, rem, scope, privOnly ->
                viewModel.saveWeeklyGoal(
                    existingId = editingWeekly?.id,
                    monthlyGoalId = mId,
                    title = title,
                    description = desc,
                    category = cat,
                    targetYear = y,
                    targetMonth = m,
                    weekIndex = wIdx,
                    weekStartDate = wStart,
                    weekEndDate = wEnd,
                    deadlineDate = deadline,
                    targetValue = target,
                    completedValue = done,
                    priority = prio,
                    status = editingWeekly?.status ?: "PENDING",
                    reminderEnabled = rem,
                    planningScope = scope,
                    privateOnly = privOnly,
                    isOwnDoc = editingWeekly == null || editingWeekly?.userId == myUid
                )
                showWeeklyEditor = false
            }
        )
    }

    deletingWeekly?.let { wg ->
        AlertDialog(
            onDismissRequest = { deletingWeekly = null },
            title = { Text("Delete Weekly Goal?") },
            text = { Text("Delete '${wg.title}'? Any linked daily tasks will remain safely in your To-Do List.") },
            confirmButton = {
                Button(onClick = { viewModel.deleteWeeklyGoal(wg.id); deletingWeekly = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingWeekly = null }) { Text("Cancel") } }
        )
    }

    if (showTaskDialog) {
        UpgradedTaskEditorDialog(
            existing = null,
            monthlyGoals = modeMonthlyGoals,
            weeklyGoals = modeWeeklyGoals,
            defaultDate = taskPreselectedDate,
            preselectedMonthlyGoalId = taskPreselectedMonthlyId,
            preselectedWeeklyGoalId = taskPreselectedWeeklyId,
            defaultScope = if (planningMode == "COMMON" && isFriendConnected) PlanningScope.COMMON.name else PlanningScope.PERSONAL.name,
            canCreateCommon = isFriendConnected,
            onDismiss = { showTaskDialog = false },
            onSave = { payload ->
                viewModel.saveTask(
                    existingId = null,
                    title = payload.title,
                    description = payload.description,
                    dueTime = payload.dueTime,
                    priority = payload.priority,
                    status = TaskStatus.PENDING.name,
                    recordDate = payload.recordDate,
                    category = payload.category,
                    startDate = payload.startDate,
                    deadlineDate = payload.deadlineDate,
                    reminderEnabled = payload.reminderEnabled,
                    monthlyGoalId = payload.monthlyGoalId,
                    weeklyGoalId = payload.weeklyGoalId,
                    planningScope = payload.planningScope,
                    privateOnly = payload.privateOnly
                )
                showTaskDialog = false
            }
        )
    }

    if (showScheduleDialog) {
        UpgradedScheduleEditorDialog(
            existing = null,
            availableTasks = modeTasks,
            defaultDate = schedulePreselectedDate,
            defaultScope = if (planningMode == "COMMON" && isFriendConnected) PlanningScope.COMMON.name else PlanningScope.PERSONAL.name,
            canCreateCommon = isFriendConnected,
            onDismiss = { showScheduleDialog = false },
            onSave = { payload ->
                viewModel.saveSchedule(
                    existingId = null,
                    title = payload.title,
                    description = payload.description,
                    startTime = payload.startTime,
                    endTime = payload.endTime,
                    status = "PENDING",
                    repeatDays = payload.repeatDays,
                    reminderEnabled = payload.reminderEnabled,
                    recordDate = payload.recordDate,
                    linkedTaskId = payload.linkedTaskId,
                    linkedTaskTitle = payload.linkedTaskTitle,
                    category = payload.category,
                    priority = payload.priority,
                    planningScope = payload.planningScope,
                    privateOnly = payload.privateOnly,
                    notifyChangeReason = payload.notifyChangeReason
                )
                showScheduleDialog = false
            }
        )
    }
}

@Composable
fun CarryForwardBannerCard(message: String, onDismiss: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().testTag("carry_forward_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss notification")
            }
        }
    }
}

@Composable
private fun MonthSelectorCard(
    year: Int,
    month: Int,
    showAllHistory: Boolean,
    showHistoryButton: Boolean = true,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onJumpToday: () -> Unit,
    onToggleHistory: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrev) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                }
                Text(
                    text = if (showAllHistory) "All Months (History)" else GoalPlanningEngine.monthDisplayName(year, month),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onNext) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !showAllHistory, onClick = onJumpToday, label = { Text("This Month") })
                if (showHistoryButton) {
                    FilterChip(selected = showAllHistory, onClick = onToggleHistory, label = { Text("Goal History") })
                }
            }
        }
    }
}

@Composable
private fun MonthlyGoalCard(
    metrics: MonthlyGoalMetrics,
    readOnly: Boolean = false,
    canDelete: Boolean = true,
    isCommon: Boolean = false,
    friendName: String = "Friend",
    myCommonValue: Double = metrics.goal.completedValue,
    friendCommonValue: Double? = null,
    onDivideIntoWeeks: () -> Unit,
    onAddWeeklyGoal: () -> Unit,
    onManualAdjust: (Double) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val g = metrics.goal
    val cat = GoalCategory.fromRaw(g.category)
    val statusColor = when (metrics.effectiveStatus) {
        GoalStatus.COMPLETED -> Color(0xFF059669)
        GoalStatus.OVERDUE -> MaterialTheme.colorScheme.error
        GoalStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primary
        GoalStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (metrics.effectiveStatus == GoalStatus.OVERDUE) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${cat.emoji} ${cat.labelEn}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (isCommon) {
                            Text("🤝 Common", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                        }
                        Surface(shape = RoundedCornerShape(50), color = statusColor.copy(alpha = 0.14f)) {
                            Text(metrics.effectiveStatus.labelEn, style = MaterialTheme.typography.labelSmall, color = statusColor, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                        Text(g.priority, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (readOnly) {
                        PrivateHiddenNoteBadge()
                    } else if (g.description.isNotBlank()) {
                        Text(g.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = "${GoalPlanningEngine.shortDateDisplay(g.startDate)} → ${GoalPlanningEngine.shortDateDisplay(g.endDate)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!readOnly) {
                    Row {
                        IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit monthly goal") }
                        if (canDelete) {
                            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete monthly goal", tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }

            if (isCommon) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "You: ${myCommonValue.toInt()}/${g.targetValue.toInt()} ${g.unitLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${friendName.take(12)}: ${(friendCommonValue ?: 0.0).toInt()}/${g.targetValue.toInt()} ${g.unitLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = if (metrics.usesChildRollup) {
                        "${metrics.completedWeeklyGoalsCount}/${metrics.linkedWeeklyGoalsCount} weekly • ${metrics.completedTasksCount}/${metrics.linkedTasksCount} tasks"
                    } else {
                        "${g.completedValue.toInt()} / ${g.targetValue.toInt()} ${g.unitLabel}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("${metrics.progressPercent}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            LinearProgressIndicator(
                progress = { metrics.progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
            )

            if (!readOnly) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = onDivideIntoWeeks) {
                        Icon(Icons.Default.Splitscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Divide into Weeks")
                    }
                    TextButton(onClick = onAddWeeklyGoal) { Text("+ Weekly") }
                    if (!metrics.usesChildRollup) {
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { onManualAdjust(-1.0) }) { Text("-1") }
                        TextButton(onClick = { onManualAdjust(1.0) }) { Text("+1") }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyGoalCard(
    metrics: WeeklyGoalMetrics,
    parentMonthlyTitle: String?,
    readOnly: Boolean = false,
    canDelete: Boolean = true,
    isCommon: Boolean = false,
    friendName: String = "Friend",
    myCommonValue: Double = metrics.goal.completedValue,
    friendCommonValue: Double? = null,
    onAddDailyTask: () -> Unit,
    onManualAdjust: (Double) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val g = metrics.goal
    val cat = GoalCategory.fromRaw(g.category)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${cat.emoji} ${cat.labelEn}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (isCommon) {
                            Text("🤝 Common", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                        }
                        Text(
                            text = if (!parentMonthlyTitle.isNullOrBlank()) "🔗 $parentMonthlyTitle" else "Independent",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Text(g.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (readOnly) {
                        PrivateHiddenNoteBadge()
                    }
                    Text(
                        text = "Due ${GoalPlanningEngine.shortDateDisplay(g.deadlineDate.ifBlank { g.weekEndDate })} • ${g.priority} • ${metrics.effectiveStatus.labelEn}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!readOnly) {
                    Row {
                        IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit weekly goal") }
                        if (canDelete) {
                            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete weekly goal", tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }

            if (isCommon) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "You: ${myCommonValue.toInt()}/${g.targetValue.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${friendName.take(12)}: ${(friendCommonValue ?: 0.0).toInt()}/${g.targetValue.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = if (metrics.usesLinkedTasks) {
                        "${metrics.completedTasksCount}/${metrics.linkedTasksCount} tasks done • ${metrics.remainingTasksCount} remaining"
                    } else {
                        "${g.completedValue.toInt()}/${g.targetValue.toInt()} manual target"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("${metrics.progressPercent}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            LinearProgressIndicator(
                progress = { metrics.progress },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50))
            )

            if (!readOnly) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = onAddDailyTask) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Add Daily Task")
                    }
                    if (!metrics.usesLinkedTasks) {
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { onManualAdjust(-1.0) }) { Text("-1") }
                        TextButton(onClick = { onManualAdjust(1.0) }) { Text("+1") }
                    }
                }
            }
        }
    }
}
