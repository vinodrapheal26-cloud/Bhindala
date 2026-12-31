package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.HabitLogEntity
import com.example.data.local.RoutineVersionEntity
import com.example.data.model.DailySchedule
import com.example.data.model.GoalCategory
import com.example.data.model.MonthlyGoal
import com.example.data.model.PlanningScope
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.WeeklyGoal
import com.example.ui.components.PrivateHiddenNoteBadge
import com.example.util.CalendarWeekSpan
import com.example.util.DateTimeUtils
import com.example.util.GoalPlanningEngine
import com.example.util.HabitCellState
import com.example.util.SmartCalendarFilter
import com.example.util.SmartPlannerEngine

@Composable
fun PlanningCalendarContent(
    monthlyGoals: List<MonthlyGoal>,
    weeklyGoals: List<WeeklyGoal>,
    tasks: List<TaskItem>,
    schedules: List<DailySchedule>,
    selectedDate: String,
    onSelectDate: (String) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onAddTaskForDate: (String) -> Unit,
    onAddScheduleForDate: (String) -> Unit,
    readOnly: Boolean = false,
    habitLogs: List<HabitLogEntity> = emptyList(),
    routineVersions: List<RoutineVersionEntity> = emptyList(),
    ownerUid: String = "",
    myUid: String = "",
    friendName: String = "Friend",
    showOwnerBadges: Boolean = false,
    weekStartDay: Int = 7,
    onChangeWeekStartDay: ((Int) -> Unit)? = null
) {
    val today = DateTimeUtils.todayDate()
    val initYm = remember(selectedDate) { GoalPlanningEngine.extractYearMonth(selectedDate) }
    var viewMode by remember { mutableStateOf("MONTH") } // MONTH, WEEK, DAY
    var calYear by remember { mutableIntStateOf(initYm.first) }
    var calMonth by remember { mutableIntStateOf(initYm.second) }
    var calFilter by remember { mutableStateOf(SmartCalendarFilter.ALL) }
    var showWeekStartMenu by remember { mutableStateOf(false) }

    val ownerHabitLogs = remember(habitLogs, ownerUid) {
        if (ownerUid.isBlank()) habitLogs else habitLogs.filter { it.ownerUid == ownerUid }
    }

    val smartDay = remember(selectedDate, monthlyGoals, weeklyGoals, tasks, schedules, ownerHabitLogs, routineVersions, today, calFilter) {
        SmartPlannerEngine.buildSmartCalendarDay(
            dateIso = selectedDate,
            inMonth = true,
            schedules = schedules,
            versions = routineVersions,
            habitLogsForOwner = ownerHabitLogs,
            tasks = tasks,
            monthlyGoals = monthlyGoals,
            weeklyGoals = weeklyGoals,
            today = today,
            filter = calFilter
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // View mode switcher + Today jump
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("MONTH" to "Month", "WEEK" to "Week", "DAY" to "Day").forEach { (key, lbl) ->
                    FilterChip(
                        selected = viewMode == key,
                        onClick = { viewMode = key },
                        label = { Text(lbl) },
                        modifier = Modifier.testTag("cal_mode_$key")
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onChangeWeekStartDay != null) {
                    Box {
                        Surface(
                            onClick = { showWeekStartMenu = true },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.testTag("cal_week_start_chip")
                        ) {
                            Text(
                                text = "${GoalPlanningEngine.weekStartDayLabel(weekStartDay)} ▾",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showWeekStartMenu,
                            onDismissRequest = { showWeekStartMenu = false }
                        ) {
                            listOf(7 to "Sunday (Sun–Sat)", 1 to "Monday (Mon–Sun)", 6 to "Saturday (Sat–Fri)", 2 to "Tuesday", 3 to "Wednesday", 4 to "Thursday", 5 to "Friday").forEach { (dayNum, lbl) ->
                                DropdownMenuItem(
                                    text = { Text(lbl, fontWeight = if (dayNum == weekStartDay) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = {
                                        onChangeWeekStartDay(dayNum)
                                        showWeekStartMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = {
                    val (ty, tm) = GoalPlanningEngine.extractYearMonth(today)
                    calYear = ty
                    calMonth = tm
                    onSelectDate(today)
                }) {
                    Text("Today", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Unified Smart Calendar Filter Bar: All | Schedule | To-Do | Completed | Pending
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SmartCalendarFilter.entries.forEach { f ->
                FilterChip(
                    selected = calFilter == f,
                    onClick = { calFilter = f },
                    label = { Text(f.labelEn) },
                    modifier = Modifier.testTag("cal_filter_${f.name}")
                )
            }
        }

        if (viewMode == "MONTH") {
            val gridCells = remember(calYear, calMonth, weekStartDay) {
                GoalPlanningEngine.monthCalendarGridDates(calYear, calMonth, weekStartDay)
            }
            val dayHeaders = remember(weekStartDay) {
                GoalPlanningEngine.weekdayLabelsForStart(weekStartDay)
            }
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                val (ny, nm) = GoalPlanningEngine.shiftMonth(calYear, calMonth, -1)
                                calYear = ny; calMonth = nm
                            }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Text(
                                text = GoalPlanningEngine.monthDisplayName(calYear, calMonth),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            IconButton(onClick = {
                                val (ny, nm) = GoalPlanningEngine.shiftMonth(calYear, calMonth, 1)
                                calYear = ny; calMonth = nm
                            }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        dayHeaders.forEach { dayLbl ->
                            Text(
                                text = dayLbl,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    gridCells.chunked(7).forEach { weekRow ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            weekRow.forEach { (isoDate, inMonth) ->
                                val cellDay = remember(isoDate, monthlyGoals, weeklyGoals, tasks, schedules, ownerHabitLogs, routineVersions, calFilter) {
                                    SmartPlannerEngine.buildSmartCalendarDay(
                                        dateIso = isoDate,
                                        inMonth = inMonth,
                                        schedules = schedules,
                                        versions = routineVersions,
                                        habitLogsForOwner = ownerHabitLogs,
                                        tasks = tasks,
                                        monthlyGoals = monthlyGoals,
                                        weeklyGoals = weeklyGoals,
                                        today = today,
                                        filter = calFilter
                                    )
                                }
                                val isSelected = isoDate == selectedDate
                                val isToday = isoDate == today
                                Surface(
                                    onClick = { onSelectDate(isoDate) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        else -> Color.Transparent
                                    },
                                    border = if (isToday && !isSelected) BorderStroke(1.3.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(2.dp)
                                    ) {
                                        Text(
                                            text = "${cellDay.dayOfMonth}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                !inMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            if (cellDay.hasBlueSchedule) {
                                                Box(Modifier.size(5.dp).clip(CircleShape).background(Color(SmartPlannerEngine.COLOR_SCHEDULE_BLUE)))
                                            }
                                            if (cellDay.hasGreenCompleted) {
                                                Box(Modifier.size(5.dp).clip(CircleShape).background(Color(SmartPlannerEngine.COLOR_COMPLETED_GREEN)))
                                            }
                                            if (cellDay.hasOrangePending) {
                                                Box(Modifier.size(5.dp).clip(CircleShape).background(Color(SmartPlannerEngine.COLOR_PENDING_ORANGE)))
                                            }
                                            if (cellDay.hasPurpleGoal) {
                                                Box(Modifier.size(5.dp).clip(CircleShape).background(Color(SmartPlannerEngine.COLOR_GOAL_PURPLE)))
                                            }
                                            if (cellDay.hasRedOverdue) {
                                                Box(Modifier.size(5.dp).clip(CircleShape).background(Color(SmartPlannerEngine.COLOR_OVERDUE_RED)))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Exact Smart Calendar Color Legend
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CalendarLegendDot(Color(SmartPlannerEngine.COLOR_SCHEDULE_BLUE), "Schedule")
                        CalendarLegendDot(Color(SmartPlannerEngine.COLOR_COMPLETED_GREEN), "Completed")
                        CalendarLegendDot(Color(SmartPlannerEngine.COLOR_PENDING_ORANGE), "Pending")
                        CalendarLegendDot(Color(SmartPlannerEngine.COLOR_GOAL_PURPLE), "Goals")
                        CalendarLegendDot(Color(SmartPlannerEngine.COLOR_OVERDUE_RED), "Overdue")
                    }
                }
            }
        } else if (viewMode == "WEEK") {
            val weekDates = remember(selectedDate, weekStartDay) { GoalPlanningEngine.weekDatesContaining(selectedDate, weekStartDay) }
            val weekInitials = remember(weekStartDay) { GoalPlanningEngine.weekdayInitialsForStart(weekStartDay) }
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onSelectDate(GoalPlanningEngine.addDaysIso(selectedDate, -7)) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous week")
                        }
                        Text(
                            text = "${GoalPlanningEngine.shortDateDisplay(weekDates.first())} – ${GoalPlanningEngine.shortDateDisplay(weekDates.last())}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { onSelectDate(GoalPlanningEngine.addDaysIso(selectedDate, 7)) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next week")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        weekDates.forEachIndexed { idx, iso ->
                            val active = iso == selectedDate
                            Surface(
                                onClick = { onSelectDate(iso) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    Text(weekInitials[idx], style = MaterialTheme.typography.labelSmall, color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(iso.takeLast(2), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // DAY navigator
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onSelectDate(GoalPlanningEngine.addDaysIso(selectedDate, -1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
                    }
                    Text(
                        text = "${GoalPlanningEngine.shortDateDisplay(selectedDate)} ($selectedDate)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { onSelectDate(GoalPlanningEngine.addDaysIso(selectedDate, 1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
                    }
                }
            }
        }

        // Selected Day Unified Detail Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Plan for ${GoalPlanningEngine.shortDateDisplay(selectedDate)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${smartDay.tasks.size} task(s) • ${smartDay.schedules.size} routine(s) • ${smartDay.monthlyGoals.size + smartDay.weeklyGoals.size} goal(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!readOnly) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { onAddTaskForDate(selectedDate) }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text("Task")
                            }
                            OutlinedButton(onClick = { onAddScheduleForDate(selectedDate) }) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text("Slot")
                            }
                        }
                    }
                }
                if (readOnly) {
                    PrivateHiddenNoteBadge()
                }

                if (smartDay.monthlyGoals.isNotEmpty() || smartDay.weeklyGoals.isNotEmpty()) {
                    Text(
                        "🎯 Monthly & Weekly Goals",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(SmartPlannerEngine.COLOR_GOAL_PURPLE)
                    )
                    smartDay.monthlyGoals.forEach { mg ->
                        Text(
                            "• ${mg.title} (${GoalCategory.fromRaw(mg.category).labelEn})",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(SmartPlannerEngine.COLOR_GOAL_PURPLE)
                        )
                    }
                    smartDay.weeklyGoals.forEach { wg ->
                        val metrics = GoalPlanningEngine.computeWeeklyGoalMetrics(wg, tasks, today)
                        Text("• W${wg.weekIndex}: ${wg.title} — ${metrics.progressPercent}%", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Text(
                    "📋 To-Do Tasks (${smartDay.tasks.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (smartDay.tasks.isEmpty()) {
                    Text("No tasks match '${calFilter.labelEn}' on $selectedDate.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    smartDay.tasks.forEach { t ->
                        val isOverdue = t.status != "COMPLETED" && t.status != "SKIPPED" && GoalPlanningEngine.isTaskOverdue(t, today)
                        val isFriendTask = myUid.isNotBlank() && t.userId.isNotBlank() && t.userId != myUid && t.planningScope != "COMMON"
                        val isCommonTask = t.planningScope == "COMMON"
                        val tint = when {
                            t.status == "COMPLETED" -> Color(SmartPlannerEngine.COLOR_COMPLETED_GREEN)
                            isOverdue -> Color(SmartPlannerEngine.COLOR_OVERDUE_RED)
                            else -> Color(SmartPlannerEngine.COLOR_PENDING_ORANGE)
                        }
                        val isSpan = SmartPlannerEngine.isDateRangeTask(t)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (!readOnly && !isFriendTask) Modifier.clickable { onToggleTask(t) } else Modifier)
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (t.status == "COMPLETED") Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = "Toggle task",
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = t.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (t.status == "COMPLETED") TextDecoration.LineThrough else null,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (showOwnerBadges || isCommonTask) {
                                        val (bg, fg, lbl) = when {
                                            isCommonTask -> Triple(PlannerPastels.peachBg(), PlannerPastels.peachAccent(), "🤝 Common")
                                            isFriendTask -> Triple(PlannerPastels.lavenderBg(), PlannerPastels.lavenderAccent(), friendName.take(8))
                                            else -> Triple(PlannerPastels.blueBg(), PlannerPastels.blueAccent(), "You")
                                        }
                                        Surface(shape = RoundedCornerShape(50), color = bg) {
                                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = if (isSpan) "Range: ${SmartPlannerEngine.dateRangeLabel(t)}"
                                    else if (t.dueTime.isNotBlank()) DateTimeUtils.formatTo12Hour(t.dueTime) else "Single Day Task",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tint
                                )
                            }
                            if (isOverdue) {
                                Text("OVERDUE", style = MaterialTheme.typography.labelSmall, color = Color(SmartPlannerEngine.COLOR_OVERDUE_RED), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Text(
                    "⏰ Daily Schedule & Habits (${smartDay.schedules.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(SmartPlannerEngine.COLOR_SCHEDULE_BLUE)
                )
                if (smartDay.schedules.isEmpty()) {
                    Text("No schedule activities on $selectedDate.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    smartDay.schedules.forEach { s ->
                        val habitState = smartDay.habitStatesByScheduleId[s.id] ?: HabitCellState.NOT_MARKED
                        val isCommonSched = s.planningScope == "COMMON"
                        val isFriendSched = myUid.isNotBlank() && s.userId.isNotBlank() && s.userId != myUid && !isCommonSched
                        val (chipBg, chipFg) = when (habitState) {
                            HabitCellState.COMPLETED -> PlannerPastels.greenBg() to PlannerPastels.greenAccent()
                            HabitCellState.NOT_COMPLETED -> PlannerPastels.coralBg() to PlannerPastels.coralAccent()
                            HabitCellState.NOT_MARKED -> PlannerPastels.blueBg() to PlannerPastels.blueAccent()
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "${DateTimeUtils.formatTo12Hour(s.startTime)} • ${s.title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (showOwnerBadges || isCommonSched) {
                                        val (bg, fg, lbl) = when {
                                            isCommonSched -> Triple(PlannerPastels.peachBg(), PlannerPastels.peachAccent(), "🤝 Common")
                                            isFriendSched -> Triple(PlannerPastels.lavenderBg(), PlannerPastels.lavenderAccent(), friendName.take(8))
                                            else -> Triple(PlannerPastels.blueBg(), PlannerPastels.blueAccent(), "You")
                                        }
                                        Surface(shape = RoundedCornerShape(50), color = bg) {
                                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                        }
                                    }
                                }
                                if (s.linkedTaskTitle.isNotBlank() && !isFriendSched) {
                                    Text("🔗 ${s.linkedTaskTitle}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Surface(shape = RoundedCornerShape(50), color = chipBg) {
                                Text(
                                    text = "${habitState.symbol} ${habitState.labelEn}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chipFg,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MonthlyGoalEditorDialog(
    existing: MonthlyGoal?,
    defaultYear: Int,
    defaultMonth: Int,
    defaultScope: String = PlanningScope.PERSONAL.name,
    canCreateCommon: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (
        title: String, description: String, category: String,
        targetYear: Long, targetMonth: Long, startDate: String, endDate: String,
        targetValue: Double, completedValue: Double, unitLabel: String,
        priority: String, reminderEnabled: Boolean,
        planningScope: String, privateOnly: Boolean
    ) -> Unit
) {
    var year by remember { mutableIntStateOf(existing?.targetYear?.toInt() ?: defaultYear) }
    var month by remember { mutableIntStateOf(existing?.targetMonth?.toInt() ?: defaultMonth) }
    val defaultRange = remember(year, month) { GoalPlanningEngine.monthDateRange(year, month) }

    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: GoalCategory.STUDY.name) }
    var startDate by remember { mutableStateOf(existing?.startDate?.ifBlank { defaultRange.first } ?: defaultRange.first) }
    var endDate by remember { mutableStateOf(existing?.endDate?.ifBlank { defaultRange.second } ?: defaultRange.second) }
    var targetValueText by remember { mutableStateOf((existing?.targetValue ?: 4.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }) }
    var completedValueText by remember { mutableStateOf((existing?.completedValue ?: 0.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }) }
    var unitLabel by remember { mutableStateOf(existing?.unitLabel?.ifBlank { "units" } ?: "units") }
    var priority by remember { mutableStateOf(existing?.priority ?: TaskPriority.HIGH.name) }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: true) }
    var planningScope by remember { mutableStateOf(existing?.planningScope?.ifBlank { defaultScope } ?: defaultScope) }
    var privateOnly by remember { mutableStateOf(existing?.privateOnly ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    existing == null && planningScope == PlanningScope.COMMON.name -> "Create Common Monthly Goal"
                    existing == null -> "Create Monthly Goal"
                    planningScope == PlanningScope.COMMON.name -> "Edit Common Monthly Goal"
                    else -> "Edit Monthly Goal"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        val (ny, nm) = GoalPlanningEngine.shiftMonth(year, month, -1)
                        year = ny; month = nm
                        val r = GoalPlanningEngine.monthDateRange(ny, nm)
                        startDate = r.first; endDate = r.second
                    }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month") }
                    Text(GoalPlanningEngine.monthDisplayName(year, month), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    IconButton(onClick = {
                        val (ny, nm) = GoalPlanningEngine.shiftMonth(year, month, 1)
                        year = ny; month = nm
                        val r = GoalPlanningEngine.monthDateRange(ny, nm)
                        startDate = r.first; endDate = r.second
                    }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month") }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Goal Title * (e.g. Complete Paper 1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("monthly_goal_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description / Notes") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GoalCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat.name,
                            onClick = { category = cat.name },
                            label = { Text("${cat.emoji} ${cat.labelEn}") }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("Start Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text("Custom Deadline") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = targetValueText,
                        onValueChange = { targetValueText = it },
                        label = { Text("Target") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = completedValueText,
                        onValueChange = { completedValueText = it },
                        label = { Text("Done") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitLabel,
                        onValueChange = { unitLabel = it },
                        label = { Text("Unit") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(selected = priority == p.name, onClick = { priority = p.name }, label = { Text(p.labelEn) })
                    }
                }

                if (existing == null && canCreateCommon) {
                    Text("Goal Visibility", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = planningScope == PlanningScope.PERSONAL.name,
                            onClick = { planningScope = PlanningScope.PERSONAL.name },
                            label = { Text("Personal") }
                        )
                        FilterChip(
                            selected = planningScope == PlanningScope.COMMON.name,
                            onClick = {
                                planningScope = PlanningScope.COMMON.name
                                privateOnly = false
                            },
                            label = { Text("🤝 Common (Both)") }
                        )
                    }
                }
                if (planningScope == PlanningScope.PERSONAL.name) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Keep Strictly Private", style = MaterialTheme.typography.bodyMedium)
                            Text("Hide this goal from Friend's view", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = privateOnly, onCheckedChange = { privateOnly = it })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Deadline Reminder", style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val range = GoalPlanningEngine.monthDateRange(year, month)
                        val safeStart = if (GoalPlanningEngine.isValidIsoDate(startDate.trim())) startDate.trim() else range.first
                        val safeEnd = if (GoalPlanningEngine.isValidIsoDate(endDate.trim())) endDate.trim() else range.second
                        val target = (targetValueText.toDoubleOrNull() ?: 1.0).coerceAtLeast(1.0)
                        val done = (completedValueText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, target)
                        onSave(
                            title.trim(), description.trim(), category,
                            year.toLong(), month.toLong(), safeStart, safeEnd,
                            target, done, unitLabel.trim().ifBlank { "units" },
                            priority, reminderEnabled,
                            planningScope, if (planningScope == PlanningScope.COMMON.name) false else privateOnly
                        )
                    }
                },
                modifier = Modifier.testTag("monthly_goal_save_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun DivideMonthlyToWeeklyDialog(
    monthlyGoal: MonthlyGoal,
    onDismiss: () -> Unit,
    onConfirm: (List<Pair<CalendarWeekSpan, String>>) -> Unit
) {
    val weeks = remember(monthlyGoal.targetYear, monthlyGoal.targetMonth) {
        GoalPlanningEngine.calendarWeeksForMonth(monthlyGoal.targetYear.toInt(), monthlyGoal.targetMonth.toInt())
    }
    val inputs = remember(monthlyGoal.id, weeks) {
        mutableStateMapOf<Int, String>().apply {
            weeks.forEach { span ->
                put(span.weekIndex, "Week ${span.weekIndex}: ${monthlyGoal.title} (Part ${span.weekIndex})")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Divide into Weekly Goals", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${monthlyGoal.title} • ${GoalPlanningEngine.monthDisplayName(monthlyGoal.targetYear.toInt(), monthlyGoal.targetMonth.toInt())} (${weeks.size} calendar weeks)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Leave any week blank to skip it. Dates follow exact calendar weeks.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                weeks.forEach { span ->
                    OutlinedTextField(
                        value = inputs[span.weekIndex].orEmpty(),
                        onValueChange = { inputs[span.weekIndex] = it },
                        label = { Text("Week ${span.weekIndex} (${span.shortRangeLabel})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entries = weeks.mapNotNull { span ->
                        val txt = inputs[span.weekIndex]?.trim().orEmpty()
                        if (txt.isNotBlank()) span to txt else null
                    }
                    if (entries.isNotEmpty()) onConfirm(entries)
                },
                modifier = Modifier.testTag("divide_confirm_button")
            ) { Text("Create Weekly Goals") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun WeeklyGoalEditorDialog(
    existing: WeeklyGoal?,
    monthlyGoals: List<MonthlyGoal>,
    defaultYear: Int,
    defaultMonth: Int,
    preselectedMonthlyGoalId: String = "",
    defaultScope: String = PlanningScope.PERSONAL.name,
    canCreateCommon: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (
        monthlyGoalId: String, title: String, description: String, category: String,
        targetYear: Long, targetMonth: Long, weekIndex: Long,
        weekStartDate: String, weekEndDate: String, deadlineDate: String,
        targetValue: Double, completedValue: Double, priority: String, reminderEnabled: Boolean,
        planningScope: String, privateOnly: Boolean
    ) -> Unit
) {
    var year by remember { mutableIntStateOf(existing?.targetYear?.toInt() ?: defaultYear) }
    var month by remember { mutableIntStateOf(existing?.targetMonth?.toInt() ?: defaultMonth) }
    val weeks = remember(year, month) { GoalPlanningEngine.calendarWeeksForMonth(year, month) }

    var selectedWeekIdx by remember(year, month) {
        mutableIntStateOf((existing?.weekIndex?.toInt() ?: 1).coerceIn(1, weeks.size))
    }
    val selectedSpan = weeks.firstOrNull { it.weekIndex == selectedWeekIdx } ?: weeks.first()

    var selectedMonthlyId by remember { mutableStateOf(existing?.monthlyGoalId ?: preselectedMonthlyGoalId) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember {
        mutableStateOf(
            existing?.category?.ifBlank { null }
                ?: monthlyGoals.firstOrNull { it.id == selectedMonthlyId }?.category
                ?: GoalCategory.STUDY.name
        )
    }
    var deadlineDate by remember(selectedSpan) {
        mutableStateOf(
            if (existing != null && existing.weekIndex.toInt() == selectedWeekIdx && existing.deadlineDate.isNotBlank())
                existing.deadlineDate
            else selectedSpan.endDate
        )
    }
    var targetValText by remember { mutableStateOf((existing?.targetValue ?: 1.0).toInt().coerceAtLeast(1).toString()) }
    var priority by remember { mutableStateOf(existing?.priority ?: TaskPriority.MEDIUM.name) }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: false) }
    var planningScope by remember { mutableStateOf(existing?.planningScope?.ifBlank { defaultScope } ?: defaultScope) }
    var privateOnly by remember { mutableStateOf(existing?.privateOnly ?: false) }
    var showParentMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    existing == null && planningScope == PlanningScope.COMMON.name -> "Add Common Weekly Goal"
                    existing == null -> "Add Weekly Goal"
                    planningScope == PlanningScope.COMMON.name -> "Edit Common Weekly Goal"
                    else -> "Edit Weekly Goal"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        val (ny, nm) = GoalPlanningEngine.shiftMonth(year, month, -1)
                        year = ny; month = nm; selectedWeekIdx = 1
                    }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month") }
                    Text(GoalPlanningEngine.monthDisplayName(year, month), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    IconButton(onClick = {
                        val (ny, nm) = GoalPlanningEngine.shiftMonth(year, month, 1)
                        year = ny; month = nm; selectedWeekIdx = 1
                    }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month") }
                }

                Text("Calendar Week (${weeks.size} weeks in month)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    weeks.forEach { span ->
                        FilterChip(
                            selected = selectedWeekIdx == span.weekIndex,
                            onClick = {
                                selectedWeekIdx = span.weekIndex
                                deadlineDate = span.endDate
                            },
                            label = { Text("W${span.weekIndex}: ${span.shortRangeLabel}") }
                        )
                    }
                }

                // Parent Monthly Goal picker
                Column {
                    val parentTitle = monthlyGoals.firstOrNull { it.id == selectedMonthlyId }?.title
                        ?: "Independent Weekly Goal"
                    OutlinedButton(onClick = { showParentMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Monthly Goal: $parentTitle", maxLines = 1)
                    }
                    DropdownMenu(expanded = showParentMenu, onDismissRequest = { showParentMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Independent (No Monthly Goal)") },
                            onClick = { selectedMonthlyId = ""; showParentMenu = false }
                        )
                        monthlyGoals.forEach { mg ->
                            DropdownMenuItem(
                                text = { Text("${GoalCategory.fromRaw(mg.category).emoji} ${mg.title}") },
                                onClick = {
                                    selectedMonthlyId = mg.id
                                    category = mg.category
                                    showParentMenu = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Weekly Goal Title * (e.g. Complete Unit 1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("weekly_goal_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = deadlineDate,
                        onValueChange = { deadlineDate = it },
                        label = { Text("Deadline") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = targetValText,
                        onValueChange = { targetValText = it },
                        label = { Text("Target") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GoalCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat.name,
                            onClick = { category = cat.name },
                            label = { Text("${cat.emoji} ${cat.labelEn}") }
                        )
                    }
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(selected = priority == p.name, onClick = { priority = p.name }, label = { Text(p.labelEn) })
                    }
                }

                if (existing == null && canCreateCommon) {
                    Text("Goal Visibility", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = planningScope == PlanningScope.PERSONAL.name,
                            onClick = { planningScope = PlanningScope.PERSONAL.name },
                            label = { Text("Personal") }
                        )
                        FilterChip(
                            selected = planningScope == PlanningScope.COMMON.name,
                            onClick = {
                                planningScope = PlanningScope.COMMON.name
                                privateOnly = false
                            },
                            label = { Text("🤝 Common (Both)") }
                        )
                    }
                }
                if (planningScope == PlanningScope.PERSONAL.name) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Keep Strictly Private", style = MaterialTheme.typography.bodyMedium)
                            Text("Hide this weekly target from Friend's view", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = privateOnly, onCheckedChange = { privateOnly = it })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Deadline Reminder", style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val safeDeadline = if (GoalPlanningEngine.isValidIsoDate(deadlineDate.trim())) deadlineDate.trim() else selectedSpan.endDate
                        val targetVal = (targetValText.toDoubleOrNull() ?: 1.0).coerceAtLeast(1.0)
                        onSave(
                            selectedMonthlyId, title.trim(), description.trim(), category,
                            year.toLong(), month.toLong(), selectedSpan.weekIndex.toLong(),
                            selectedSpan.startDate, selectedSpan.endDate, safeDeadline,
                            targetVal, existing?.completedValue ?: 0.0, priority, reminderEnabled,
                            planningScope, if (planningScope == PlanningScope.COMMON.name) false else privateOnly
                        )
                    }
                },
                modifier = Modifier.testTag("weekly_goal_save_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
