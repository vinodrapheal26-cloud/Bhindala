package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.GoalPlanningPrefs
import com.example.data.local.GoalSubtaskEntity
import com.example.data.local.HabitKind
import com.example.data.local.HabitLogEntity
import com.example.data.local.RoutineVersionEntity
import com.example.data.local.TrackedHabit
import com.example.data.model.DailySchedule
import com.example.data.model.MonthlyGoal
import com.example.data.model.SharedCompletionRecord
import com.example.util.DateTimeUtils
import com.example.util.GoalPlanningEngine
import com.example.util.HabitCellState
import com.example.util.HabitMonthStats
import com.example.util.SmartPlannerEngine

/**
 * Theme-adaptive planner palette derived directly from MaterialTheme.colorScheme
 * so the calendar & habit tracker seamlessly match every light, dark, and mood theme.
 */
object PlannerPastels {
    @Composable
    fun sheetBg(): Color = MaterialTheme.colorScheme.surface
    @Composable
    fun peachHeaderTop(): Color = MaterialTheme.colorScheme.primary
    @Composable
    fun peachHeaderBottom(): Color = MaterialTheme.colorScheme.primaryContainer
    @Composable
    fun peachStripe(): Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isSystemInDarkTheme()) 0.34f else 0.42f)
    @Composable
    fun peachBg(): Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isSystemInDarkTheme()) 0.48f else 0.65f)
    @Composable
    fun peachAccent(): Color = MaterialTheme.colorScheme.primary
    @Composable
    fun peachHeaderText(): Color = MaterialTheme.colorScheme.onPrimary
    @Composable
    fun headerSubText(): Color = MaterialTheme.colorScheme.onPrimaryContainer
    @Composable
    fun gridLine(): Color = MaterialTheme.colorScheme.outline.copy(alpha = if (isSystemInDarkTheme()) 0.55f else 0.42f)
    @Composable
    fun lavenderBg(): Color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isSystemInDarkTheme()) 0.48f else 0.7f)
    @Composable
    fun lavenderAccent(): Color = MaterialTheme.colorScheme.secondary
    @Composable
    fun blueBg(): Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isSystemInDarkTheme()) 0.46f else 0.68f)
    @Composable
    fun blueAccent(): Color = MaterialTheme.colorScheme.primary
    @Composable
    fun greenBg(): Color = if (isSystemInDarkTheme()) Color(0xFF133827) else Color(0xFFDCFCE7)
    @Composable
    fun greenAccent(): Color = if (isSystemInDarkTheme()) Color(0xFF6EE7B7) else Color(0xFF15803D)
    @Composable
    fun coralBg(): Color = if (isSystemInDarkTheme()) Color(0xFF431A1D) else Color(0xFFFEE2E2)
    @Composable
    fun coralAccent(): Color = if (isSystemInDarkTheme()) Color(0xFFFCA5A5) else Color(0xFFDC2626)
    @Composable
    fun inkBlue(): Color = MaterialTheme.colorScheme.onSurface
    @Composable
    fun altRowBg(): Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
}

private fun monthlyNotesKey(uid: String, year: Int, month: Int): String =
    "notes_${uid.ifBlank { "default" }}_${year}_${month.toString().padStart(2, '0')}"

@Composable
fun MonthlyHabitTrackerSection(
    schedules: List<DailySchedule>,
    versions: List<RoutineVersionEntity>,
    habitLogs: List<HabitLogEntity>,
    sharedCompletions: List<SharedCompletionRecord>,
    ownerUidForGrid: String,
    myUid: String,
    friendUid: String?,
    friendName: String,
    mode: String, // MY, FRIEND, COMMON (unified shared & both view)
    selectedYear: Int,
    selectedMonth: Int,
    onChangeMonth: (Int, Int) -> Unit,
    onToggleCell: (DailySchedule, String) -> Unit,
    onEditRoutine: (DailySchedule) -> Unit,
    onToggleRoutineActive: (DailySchedule, Boolean) -> Unit,
    onDeleteRoutine: (DailySchedule) -> Unit,
    onAddRoutine: () -> Unit,
    readOnly: Boolean,
    monthlyGoals: List<MonthlyGoal> = emptyList(),
    goalSubtasks: List<GoalSubtaskEntity> = emptyList(),
    onAddMonthlyGoal: () -> Unit = {},
    onEditMonthlyGoal: (MonthlyGoal) -> Unit = {},
    weekStartDay: Int = 7, // Default Sunday (7)
    onChangeWeekStartDay: ((Int) -> Unit)? = null,
    initialViewMode: String = "MONTHLY",
    selectedDateOverride: String? = null,
    onSelectedDateChange: ((String) -> Unit)? = null,
    isEditMode: Boolean = false,
    habitKinds: Map<String, HabitKind> = emptyMap(),
    trackedHabits: List<TrackedHabit> = emptyList(),
    trackedHabitMarks: Map<String, String> = emptyMap(),
    onSetTrackedHabitStatus: (habitId: String, dateIso: String, targetStatus: String) -> Unit = { _, _, _ -> },
    onAddTrackedHabit: (title: String, kind: HabitKind, active: Boolean) -> Unit = { _, _, _ -> },
    onUpdateTrackedHabit: (id: String, title: String, kind: HabitKind, active: Boolean) -> Unit = { _, _, _, _ -> },
    onDeleteTrackedHabit: (id: String) -> Unit = {}
) {
    val context = LocalContext.current
    val today = DateTimeUtils.todayDate()
    var viewMode by remember { mutableStateOf(initialViewMode) } // DAILY, WEEKLY, MONTHLY
    var focusDate by remember { mutableStateOf(selectedDateOverride ?: today) }
    LaunchedEffect(selectedDateOverride) {
        if (!selectedDateOverride.isNullOrBlank()) {
            focusDate = selectedDateOverride
        }
    }
    fun updateFocusDate(iso: String) {
        focusDate = iso
        onSelectedDateChange?.invoke(iso)
        val (fy, fm) = GoalPlanningEngine.extractYearMonth(iso)
        if (fy != selectedYear || fm != selectedMonth) {
            onChangeMonth(fy, fm)
        }
    }

    val dates = remember(selectedYear, selectedMonth) {
        SmartPlannerEngine.monthDates(selectedYear, selectedMonth)
    }
    val weekDates = remember(focusDate, weekStartDay) {
        GoalPlanningEngine.weekDatesContaining(focusDate, weekStartDay)
    }
    // Compute stats for each row using the correct owner logs (personal friend rows use friend's logs)
    val statsList = remember(schedules, versions, habitLogs, ownerUidForGrid, myUid, mode, selectedYear, selectedMonth, today) {
        schedules.map { s ->
            val targetOwner = when {
                mode == "COMMON" && s.planningScope != "COMMON" && s.userId.isNotBlank() && s.userId != myUid -> s.userId
                mode == "FRIEND" && !friendUid.isNullOrBlank() -> friendUid
                else -> ownerUidForGrid
            }
            val logsForRow = habitLogs.filter { it.ownerUid == targetOwner }
            SmartPlannerEngine.computeMonthlyHabitStats(
                schedule = s,
                versions = versions,
                logsForOwner = logsForRow,
                year = selectedYear,
                month = selectedMonth,
                referenceDateIso = today
            )
        }
    }
    // Build a lookup of dateIso -> HabitCellState for Weekly/Daily dates that might spill across adjacent months
    fun cellStateForDate(schedule: DailySchedule, rowIdx: Int, dateIso: String): HabitCellState {
        val inCurrentMonth = statsList.getOrNull(rowIdx)?.cellStatesByDate?.get(dateIso)
        if (inCurrentMonth != null) return inCurrentMonth
        val targetOwner = when {
            mode == "COMMON" && schedule.planningScope != "COMMON" && schedule.userId.isNotBlank() && schedule.userId != myUid -> schedule.userId
            mode == "FRIEND" && !friendUid.isNullOrBlank() -> friendUid
            else -> ownerUidForGrid
        }
        val raw = habitLogs.firstOrNull {
            it.ownerUid == targetOwner && it.scheduleId == schedule.id && it.dateIso == dateIso
        }?.status
        return HabitCellState.fromRaw(raw)
    }

    val overall = remember(statsList) {
        SmartPlannerEngine.computeOverallMonthHabitProgress(statsList)
    }
    val monthGoals = remember(monthlyGoals, selectedYear, selectedMonth) {
        monthlyGoals.filter {
            it.targetYear == selectedYear.toLong() && it.targetMonth == selectedMonth.toLong()
        }
    }

    val notesPrefs = remember(context) {
        context.getSharedPreferences("bhindla_monthly_notes", Context.MODE_PRIVATE)
    }
    val noteKey = remember(ownerUidForGrid, selectedYear, selectedMonth) {
        monthlyNotesKey(ownerUidForGrid, selectedYear, selectedMonth)
    }
    var monthlyNotesText by remember(noteKey) {
        mutableStateOf(notesPrefs.getString(noteKey, "") ?: "")
    }
    LaunchedEffect(noteKey) {
        monthlyNotesText = notesPrefs.getString(noteKey, "") ?: ""
    }

    var showMonthYearPicker by remember { mutableStateOf(false) }
    var showWeekStartMenu by remember { mutableStateOf(false) }
    var quickMarkTarget by remember { mutableStateOf<DailySchedule?>(null) }
    var quickMarkHabit by remember { mutableStateOf<TrackedHabit?>(null) }
    var showHabitEditor by remember { mutableStateOf(false) }
    var editingTrackedHabit by remember { mutableStateOf<TrackedHabit?>(null) }

    val activeTrackedHabits = remember(trackedHabits, mode, readOnly) {
        if (mode == "MY" && !readOnly) trackedHabits.filter { it.active } else emptyList()
    }
    fun cycleTrackedHabitCell(habitId: String, dateIso: String) {
        val current = trackedHabitMarks[GoalPlanningPrefs.trackedHabitMarkKey(habitId, dateIso)]
        when (current) {
            null -> onSetTrackedHabitStatus(habitId, dateIso, "COMPLETED")
            "COMPLETED" -> onSetTrackedHabitStatus(habitId, dateIso, "NOT_COMPLETED")
            "NOT_COMPLETED" -> onSetTrackedHabitStatus(habitId, dateIso, "NOT_COMPLETED") // clears back to unmarked
        }
    }

    val sheetBorder = PlannerPastels.gridLine()
    val headerTopBg = PlannerPastels.peachHeaderTop()
    val headerTopText = PlannerPastels.peachHeaderText()
    val headerBottomBg = PlannerPastels.peachHeaderBottom()
    val headerBottomText = PlannerPastels.headerSubText()
    val stripeBg = PlannerPastels.peachStripe()
    val paperBg = PlannerPastels.sheetBg()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // === THEME-MATCHED ALTER-EGO PLANNER SHEET (DAILY | WEEKLY | MONTHLY — ZERO HORIZONTAL SCROLL) ===
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = paperBg),
            border = BorderStroke(1.2.dp, sheetBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth().testTag("habit_tracker_grid_card")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header: Title + Subtitle + Add Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (viewMode) {
                                "DAILY" -> "DAILY SCHEDULE"
                                "WEEKLY" -> "WEEKLY TRACKER"
                                else -> "MONTHLY HABIT TRACKER"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (mode) {
                                "FRIEND" -> "$friendName (Read-Only)"
                                "COMMON" -> "You & $friendName • ${overall.completionPercent}% this month"
                                else -> "${schedules.size} routine(s)${if (activeTrackedHabits.isNotEmpty()) " + ${activeTrackedHabits.size} habit(s)" else ""} • ${overall.completionPercent}% this month"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!readOnly && isEditMode) {
                        Surface(
                            onClick = onAddRoutine,
                            shape = RoundedCornerShape(10.dp),
                            color = headerTopBg,
                            modifier = Modifier.testTag("habit_quick_add_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add habit", tint = headerTopText, modifier = Modifier.size(15.dp))
                                Text("Add", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = headerTopText)
                            }
                        }
                    }
                }

                // Clean View Mode Switcher: Daily | Weekly | Monthly + Today
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (key, lbl) ->
                                val selected = viewMode == key
                                Surface(
                                    onClick = { viewMode = key },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (selected) headerTopBg else Color.Transparent,
                                    modifier = Modifier.weight(1f).testTag("tracker_mode_$key")
                                ) {
                                    Text(
                                        text = lbl,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) headerTopText else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    TextButton(
                        onClick = { updateFocusDate(today) },
                        modifier = Modifier.testTag("habit_today_month_btn")
                    ) {
                        Text("Today", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }

                // Period Navigator (Day / Week / Month) + Optional Week Start Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            when (viewMode) {
                                "DAILY" -> updateFocusDate(GoalPlanningEngine.addDaysIso(focusDate, -1))
                                "WEEKLY" -> updateFocusDate(GoalPlanningEngine.addDaysIso(focusDate, -7))
                                else -> {
                                    val (ny, nm) = GoalPlanningEngine.shiftMonth(selectedYear, selectedMonth, -1)
                                    onChangeMonth(ny, nm)
                                }
                            }
                        },
                        modifier = Modifier.testTag("habit_prev_month_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Surface(
                        onClick = { if (viewMode == "MONTHLY") showMonthYearPicker = true },
                        shape = RoundedCornerShape(10.dp),
                        color = PlannerPastels.peachBg(),
                        border = BorderStroke(0.8.dp, sheetBorder),
                        modifier = Modifier.testTag("habit_month_picker_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Default.CalendarMonth,
                                contentDescription = "Select period",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when (viewMode) {
                                    "DAILY" -> "${GoalPlanningEngine.shortDateDisplay(focusDate)} (${SmartPlannerEngine.weekdayInitialForIso(focusDate)})"
                                    "WEEKLY" -> "${GoalPlanningEngine.shortDateDisplay(weekDates.first())} – ${GoalPlanningEngine.shortDateDisplay(weekDates.last())}"
                                    else -> GoalPlanningEngine.monthDisplayName(selectedYear, selectedMonth)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            when (viewMode) {
                                "DAILY" -> updateFocusDate(GoalPlanningEngine.addDaysIso(focusDate, 1))
                                "WEEKLY" -> updateFocusDate(GoalPlanningEngine.addDaysIso(focusDate, 7))
                                else -> {
                                    val (ny, nm) = GoalPlanningEngine.shiftMonth(selectedYear, selectedMonth, 1)
                                    onChangeMonth(ny, nm)
                                }
                            }
                        },
                        modifier = Modifier.testTag("habit_next_month_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Compact Legend + Week Start selector (in Weekly view)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HabitLegendPill("✓", PlannerPastels.greenBg(), PlannerPastels.greenAccent(), "Done")
                        HabitLegendPill("✕", PlannerPastels.coralBg(), PlannerPastels.coralAccent(), "Miss")
                        HabitLegendPill("", paperBg, sheetBorder, "Blank")
                    }
                    if (viewMode == "WEEKLY" && onChangeWeekStartDay != null) {
                        Box {
                            Surface(
                                onClick = { showWeekStartMenu = true },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.testTag("week_start_picker_chip")
                            ) {
                                Text(
                                    text = "Start: ${GoalPlanningEngine.weekStartDayLabel(weekStartDay)} ▾",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showWeekStartMenu,
                                onDismissRequest = { showWeekStartMenu = false }
                            ) {
                                listOf(7 to "Sunday (Sun–Sat)", 1 to "Monday (Mon–Sun)", 6 to "Saturday (Sat–Fri)", 2 to "Tuesday", 3 to "Wednesday", 4 to "Thursday", 5 to "Friday").forEach { (dayNum, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label, fontWeight = if (dayNum == weekStartDay) FontWeight.Bold else FontWeight.Normal) },
                                        onClick = {
                                            onChangeWeekStartDay(dayNum)
                                            showWeekStartMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    } else if (viewMode == "MONTHLY" && schedules.isNotEmpty()) {
                        Text(
                            text = "Tap name for big grid",
                            fontSize = 9.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontStyle = FontStyle.Italic
                        )
                    }
                }

                // === EMPTY STATE (only when BOTH timed schedules AND timeless habits are empty) ===
                if (schedules.isEmpty() && activeTrackedHabits.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, sheetBorder, RoundedCornerShape(10.dp))
                            .background(stripeBg.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (readOnly) "$friendName hasn't shared habits yet" else "No routines or habits added yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (readOnly) "Ask your friend to share routines or add Common habits together."
                                else "Add timed routines (Wake Up, Exercise, Study) or timeless habits (Settings → Habits) to fill this sheet!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (!readOnly) {
                                Button(
                                    onClick = onAddRoutine,
                                    modifier = Modifier.testTag("habit_empty_add_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Routine", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    when (viewMode) {
                        "DAILY" -> {
                            DailyHabitChecklistBody(
                                schedules = schedules,
                                statsList = statsList,
                                focusDate = focusDate,
                                myUid = myUid,
                                friendName = friendName,
                                mode = mode,
                                readOnly = readOnly,
                                isEditMode = isEditMode,
                                habitKinds = habitKinds,
                                cellStateProvider = { sched, idx -> cellStateForDate(sched, idx, focusDate) },
                                onToggleCell = onToggleCell,
                                onEditRoutine = onEditRoutine,
                                trackedHabits = activeTrackedHabits,
                                trackedHabitMarks = trackedHabitMarks,
                                onSetTrackedHabitStatus = onSetTrackedHabitStatus,
                                onEditTrackedHabit = { h -> editingTrackedHabit = h; showHabitEditor = true },
                                onAddTrackedHabit = { editingTrackedHabit = null; showHabitEditor = true }
                            )
                        }
                        "WEEKLY" -> {
                            WeeklyHabitFitSheet(
                                schedules = schedules,
                                statsList = statsList,
                                weekDates = weekDates,
                                today = today,
                                myUid = myUid,
                                friendName = friendName,
                                mode = mode,
                                readOnly = readOnly,
                                habitKinds = habitKinds,
                                headerTopBg = headerTopBg,
                                headerTopText = headerTopText,
                                headerBottomBg = headerBottomBg,
                                headerBottomText = headerBottomText,
                                stripeBg = stripeBg,
                                paperBg = paperBg,
                                sheetBorder = sheetBorder,
                                cellStateProvider = { sched, idx, dateIso -> cellStateForDate(sched, idx, dateIso) },
                                onToggleCell = onToggleCell,
                                onTapName = { sched -> quickMarkTarget = sched },
                                trackedHabits = activeTrackedHabits,
                                trackedHabitMarks = trackedHabitMarks,
                                onCycleTrackedHabitCell = { hId, dIso -> cycleTrackedHabitCell(hId, dIso) },
                                onTapTrackedHabitName = { h -> quickMarkHabit = h }
                            )
                        }
                        else -> {
                            // MONTHLY — FULL 28/29/30/31 DAYS VISIBLE ON ONE SCREEN, ZERO HORIZONTAL SCROLL!
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val wideScreen = maxWidth >= 580.dp
                                val chunks = if (wideScreen) {
                                    listOf(dates)
                                } else {
                                    val splitAt = (dates.size + 1) / 2 // 16 + 15 (for 31d), 15 + 15 (for 30d), 14 + 14 (for 28d)
                                    listOf(dates.take(splitAt), dates.drop(splitAt))
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    chunks.forEachIndexed { chunkIdx, chunkDates ->
                                        val firstDayLabel = chunkDates.firstOrNull()?.substringAfterLast("-")?.toIntOrNull() ?: 1
                                        val lastDayLabel = chunkDates.lastOrNull()?.substringAfterLast("-")?.toIntOrNull() ?: chunkDates.size
                                        MonthlyHabitFitBlock(
                                            blockLabel = if (chunks.size > 1) "Days $firstDayLabel–$lastDayLabel" else "HABIT",
                                            schedules = schedules,
                                            statsList = statsList,
                                            blockDates = chunkDates,
                                            today = today,
                                            myUid = myUid,
                                            friendName = friendName,
                                            mode = mode,
                                            readOnly = readOnly,
                                            isWide = wideScreen,
                                            habitKinds = habitKinds,
                                            headerTopBg = headerTopBg,
                                            headerTopText = headerTopText,
                                            headerBottomBg = headerBottomBg,
                                            headerBottomText = headerBottomText,
                                            stripeBg = stripeBg,
                                            paperBg = paperBg,
                                            sheetBorder = sheetBorder,
                                            onToggleCell = onToggleCell,
                                            onTapName = { sched -> quickMarkTarget = sched },
                                            trackedHabits = activeTrackedHabits,
                                            trackedHabitMarks = trackedHabitMarks,
                                            onCycleTrackedHabitCell = { hId, dIso -> cycleTrackedHabitCell(hId, dIso) },
                                            onTapTrackedHabitName = { h -> quickMarkHabit = h }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // === THEME-MATCHED LINED "GOALS" & "NOTES" SECTIONS (Hidden on Friend progress-only view) ===
                if (!readOnly) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        val sideBySide = maxWidth >= 560.dp
                        if (sideBySide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AlterEgoGoalsLinedSection(
                                    goals = monthGoals,
                                    subtasks = goalSubtasks,
                                    readOnly = !isEditMode,
                                    onAddGoal = onAddMonthlyGoal,
                                    onEditGoal = onEditMonthlyGoal,
                                    modifier = Modifier.weight(1f)
                                )
                                AlterEgoNotesLinedSection(
                                    notesText = monthlyNotesText,
                                    onNotesChanged = { next ->
                                        monthlyNotesText = next
                                        notesPrefs.edit().putString(noteKey, next).apply()
                                    },
                                    readOnly = false,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                AlterEgoGoalsLinedSection(
                                    goals = monthGoals,
                                    subtasks = goalSubtasks,
                                    readOnly = !isEditMode,
                                    onAddGoal = onAddMonthlyGoal,
                                    onEditGoal = onEditMonthlyGoal,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                AlterEgoNotesLinedSection(
                                    notesText = monthlyNotesText,
                                    onNotesChanged = { next ->
                                        monthlyNotesText = next
                                        notesPrefs.edit().putString(noteKey, next).apply()
                                    },
                                    readOnly = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // === COMPACT THEME-MATCHED MONTHLY PROGRESS SUMMARY ===
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PlannerPastels.lavenderBg()),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("habit_overall_progress_card")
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
                            text = "Monthly Progress Summary",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "${schedules.size} habit(s) • ${dates.size} days",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                        )
                    }
                    Text(
                        text = "${overall.completionPercent}%",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { (overall.completionPercent / 100f).coerceIn(0f, 1f) },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("✓ ${overall.totalCompleted} Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PlannerPastels.greenAccent())
                    Text("✕ ${overall.totalMissed} Missed", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PlannerPastels.coralAccent())
                    Text("${overall.totalUnmarked} Unmarked", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
                }
            }
        }

        // === PER-ROUTINE PROGRESS BREAKDOWN CARDS ===
        if (schedules.isNotEmpty()) {
            Text(
                text = "Routine Progress Breakdown",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp)
            )
            statsList.forEachIndexed { idx, rowStats ->
                val baseSchedule = schedules[idx]
                val isCommon = baseSchedule.planningScope == "COMMON"
                val isFriendRow = baseSchedule.userId.isNotBlank() && baseSchedule.userId != myUid && !isCommon
                val habitKind = GoalPlanningPrefs.resolveHabitKind(habitKinds, baseSchedule.id, baseSchedule.title)
                val routineVersionCount = versions.count { it.scheduleId == baseSchedule.id }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = rowStats.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    val (badgeBg, badgeFg, badgeLabel) = when {
                                        isCommon -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, "Common")
                                        isFriendRow -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, friendName.take(8))
                                        else -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, "Personal")
                                    }
                                    Surface(shape = RoundedCornerShape(50), color = badgeBg) {
                                        Text(
                                            badgeLabel,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeFg,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (habitKind != HabitKind.ROUTINE) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (habitKind == HabitKind.QUIT) PlannerPastels.coralBg() else PlannerPastels.greenBg()
                                        ) {
                                            Text(
                                                habitKind.badgeEn,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (habitKind == HabitKind.QUIT) PlannerPastels.coralAccent() else PlannerPastels.greenAccent(),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (!rowStats.isCurrentlyActive) {
                                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                                            Text("Paused", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = if (readOnly) {
                                        "${rowStats.completedDays}/${rowStats.totalTrackedDays} days ${habitKind.doneLabel.lowercase()}"
                                    } else {
                                        "${DateTimeUtils.formatTo12Hour(rowStats.startTime)} – ${DateTimeUtils.formatTo12Hour(rowStats.endTime)}" +
                                            if (routineVersionCount > 0) " • $routineVersionCount version(s)" else ""
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${rowStats.completionPercent}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = PlannerPastels.greenAccent()
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (rowStats.completionPercent / 100f).coerceIn(0f, 1f) },
                            color = PlannerPastels.greenAccent(),
                            trackColor = PlannerPastels.greenBg(),
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50))
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("✓ ${rowStats.completedDays} ${habitKind.doneLabel.lowercase()}", style = MaterialTheme.typography.labelSmall, color = PlannerPastels.greenAccent(), fontWeight = FontWeight.SemiBold)
                            Text("✕ ${rowStats.missedDays} ${habitKind.missLabel.lowercase()}", style = MaterialTheme.typography.labelSmall, color = PlannerPastels.coralAccent(), fontWeight = FontWeight.SemiBold)
                            Text("${rowStats.unmarkedDays} blank", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${rowStats.totalTrackedDays}d", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }

                        if (isCommon && !friendUid.isNullOrBlank()) {
                            val myTodayStatus = GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", baseSchedule.id, myUid, baseSchedule.userId, baseSchedule.status, sharedCompletions)
                            val friendTodayStatus = GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", baseSchedule.id, friendUid, baseSchedule.userId, baseSchedule.status, sharedCompletions)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Text("You today: $myTodayStatus", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                                    Text("$friendName today: $friendTodayStatus", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                        }

                        if (!readOnly && !isFriendRow && isEditMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { quickMarkTarget = baseSchedule }) {
                                    Text("Mark Days")
                                }
                                TextButton(onClick = { onToggleRoutineActive(baseSchedule, !rowStats.isCurrentlyActive) }) {
                                    Icon(
                                        if (rowStats.isCurrentlyActive) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (rowStats.isCurrentlyActive) "Disable" else "Enable")
                                }
                                IconButton(onClick = { onEditRoutine(baseSchedule) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit routine & timing history")
                                }
                                if (baseSchedule.userId == myUid || mode == "MY") {
                                    IconButton(onClick = { onDeleteRoutine(baseSchedule) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete routine", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Big-touch Month Quick-Mark Dialog when tapping any habit name
    quickMarkTarget?.let { target ->
        val rowIdx = schedules.indexOfFirst { it.id == target.id }
        val rowStats = statsList.getOrNull(rowIdx)
        val isCommon = target.planningScope == "COMMON"
        val isFriendRow = target.userId.isNotBlank() && target.userId != myUid && !isCommon
        val canEditRow = !readOnly && !isFriendRow
        val kind = GoalPlanningPrefs.resolveHabitKind(habitKinds, target.id, target.title)
        HabitQuickMarkMonthDialog(
            schedule = target,
            year = selectedYear,
            month = selectedMonth,
            weekStartDay = weekStartDay,
            today = today,
            cellStates = rowStats?.cellStatesByDate.orEmpty(),
            canEdit = canEditRow,
            isEditMode = isEditMode,
            habitKind = kind,
            onToggleDate = { dateIso -> onToggleCell(target, dateIso) },
            onEditRoutine = {
                quickMarkTarget = null
                onEditRoutine(target)
            },
            onDismiss = { quickMarkTarget = null }
        )
    }

    quickMarkHabit?.let { habit ->
        TrackedHabitQuickMarkMonthDialog(
            habit = habit,
            year = selectedYear,
            month = selectedMonth,
            weekStartDay = weekStartDay,
            today = today,
            marks = trackedHabitMarks,
            onToggleDate = { dateIso -> cycleTrackedHabitCell(habit.id, dateIso) },
            onEditHabit = {
                quickMarkHabit = null
                editingTrackedHabit = habit
                showHabitEditor = true
            },
            onDismiss = { quickMarkHabit = null }
        )
    }

    if (showHabitEditor) {
        val current = editingTrackedHabit
        TrackedHabitEditorDialog(
            existing = current,
            isHindi = false,
            onDismiss = { showHabitEditor = false },
            onSave = { title, kind, active ->
                if (current == null) {
                    onAddTrackedHabit(title, kind, active)
                } else {
                    onUpdateTrackedHabit(current.id, title, kind, active)
                }
                showHabitEditor = false
            },
            onDelete = if (current != null) {
                {
                    onDeleteTrackedHabit(current.id)
                    showHabitEditor = false
                }
            } else null
        )
    }

    if (showMonthYearPicker) {
        MonthYearPickerDialog(
            initialYear = selectedYear,
            initialMonth = selectedMonth,
            onDismiss = { showMonthYearPicker = false },
            onConfirm = { y, m ->
                onChangeMonth(y, m)
                showMonthYearPicker = false
            }
        )
    }
}

/**
 * Single-day comfortable checklist view inside the tracker card.
 */
@Composable
private fun DailyHabitChecklistBody(
    schedules: List<DailySchedule>,
    statsList: List<HabitMonthStats>,
    focusDate: String,
    myUid: String,
    friendName: String,
    mode: String,
    readOnly: Boolean,
    isEditMode: Boolean,
    habitKinds: Map<String, HabitKind>,
    cellStateProvider: (DailySchedule, Int) -> HabitCellState,
    onToggleCell: (DailySchedule, String) -> Unit,
    onEditRoutine: (DailySchedule) -> Unit,
    trackedHabits: List<TrackedHabit> = emptyList(),
    trackedHabitMarks: Map<String, String> = emptyMap(),
    onSetTrackedHabitStatus: (String, String, String) -> Unit = { _, _, _ -> },
    onEditTrackedHabit: (TrackedHabit) -> Unit = {},
    onAddTrackedHabit: () -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        schedules.forEachIndexed { idx, sched ->
            val stats = statsList.getOrNull(idx)
            val isCommon = sched.planningScope == "COMMON"
            val isFriendRow = sched.userId.isNotBlank() && sched.userId != myUid && !isCommon
            val canEdit = !readOnly && !isFriendRow
            val habitKind = GoalPlanningPrefs.resolveHabitKind(habitKinds, sched.id, sched.title)
            val state = cellStateProvider(sched, idx)

            val (cardBg, accent, statusSymbol, statusLabel) = when (state) {
                HabitCellState.COMPLETED -> Quad(PlannerPastels.greenBg().copy(alpha = 0.55f), PlannerPastels.greenAccent(), "✓", habitKind.doneLabel)
                HabitCellState.NOT_COMPLETED -> Quad(PlannerPastels.coralBg().copy(alpha = 0.55f), PlannerPastels.coralAccent(), "✕", habitKind.missLabel)
                HabitCellState.NOT_MARKED -> Quad(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), MaterialTheme.colorScheme.primary, "–", if (readOnly) "Not yet" else "Tap")
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cardBg,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .then(if (canEdit && isEditMode) Modifier.clickable { onEditRoutine(sched) } else Modifier)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stats?.title ?: sched.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (habitKind != HabitKind.ROUTINE) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (habitKind == HabitKind.QUIT) PlannerPastels.coralBg() else PlannerPastels.greenBg()
                                ) {
                                    Text(
                                        habitKind.badgeEn,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (habitKind == HabitKind.QUIT) PlannerPastels.coralAccent() else PlannerPastels.greenAccent(),
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (isCommon || mode == "COMMON" || mode == "MY") {
                                val badgeLabel = when {
                                    isCommon -> "Common"
                                    isFriendRow -> friendName.take(7)
                                    else -> "Personal"
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isCommon) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        badgeLabel,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCommon) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = when {
                                readOnly -> "Progress: ${stats?.completionPercent ?: 0}% this month"
                                habitKind != HabitKind.ROUTINE -> "${habitKind.labelEn} • ${stats?.completionPercent ?: 0}% this month"
                                else -> "${DateTimeUtils.formatTo12Hour(stats?.startTime ?: sched.startTime)} – ${DateTimeUtils.formatTo12Hour(stats?.endTime ?: sched.endTime)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        onClick = { if (canEdit) onToggleCell(sched, focusDate) },
                        enabled = canEdit,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("daily_habit_toggle_${sched.id}_$focusDate")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(statusSymbol, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = accent)
                            Text(statusLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent)
                        }
                    }
                }
            }
        }

        // === TIMELESS HABITS SECTION (NO TIME • ONLY ✓ TICK / ✕ CROSS) ===
        if (trackedHabits.isNotEmpty() || (mode == "MY" && !readOnly && isEditMode)) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HABITS",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "No time • Tick (✓) or Cross (✕) for date",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                    )
                }
                if (!readOnly && isEditMode) {
                    IconButton(onClick = onAddTrackedHabit, modifier = Modifier.testTag("sheet_daily_add_habit_btn")) {
                        Icon(Icons.Default.Add, contentDescription = "Add habit", tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
            trackedHabits.forEach { habit ->
                val status = trackedHabitMarks[GoalPlanningPrefs.trackedHabitMarkKey(habit.id, focusDate)]
                val isTicked = status == "COMPLETED"
                val isCrossed = status == "NOT_COMPLETED"
                val isQuit = habit.kind == HabitKind.QUIT
                val rowBg = when {
                    isTicked -> PlannerPastels.greenBg().copy(alpha = 0.55f)
                    isCrossed -> PlannerPastels.coralBg().copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = rowBg,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().testTag("sheet_daily_habit_row_${habit.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .then(if (!readOnly && isEditMode) Modifier.clickable { onEditTrackedHabit(habit) } else Modifier),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = habit.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isQuit) PlannerPastels.coralBg() else PlannerPastels.greenBg()
                            ) {
                                Text(
                                    text = when {
                                        isTicked -> "${habit.kind.badgeEn} • ${habit.kind.doneLabel}"
                                        isCrossed -> "${habit.kind.badgeEn} • ${habit.kind.missLabel}"
                                        else -> habit.kind.badgeEn
                                    },
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isQuit) PlannerPastels.coralAccent() else PlannerPastels.greenAccent(),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (!readOnly && isEditMode) {
                            IconButton(
                                onClick = { onEditTrackedHabit(habit) },
                                modifier = Modifier.testTag("sheet_daily_edit_habit_${habit.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit ${habit.title}", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        IconButton(
                            onClick = { onSetTrackedHabitStatus(habit.id, focusDate, "COMPLETED") },
                            modifier = Modifier.testTag("sheet_daily_habit_tick_${habit.id}_$focusDate")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isTicked) PlannerPastels.greenAccent() else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.2.dp,
                                    if (isTicked) PlannerPastels.greenAccent() else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Mark ${habit.title} ${habit.kind.doneLabel}",
                                    tint = if (isTicked) MaterialTheme.colorScheme.surface else PlannerPastels.greenAccent(),
                                    modifier = Modifier.padding(6.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onSetTrackedHabitStatus(habit.id, focusDate, "NOT_COMPLETED") },
                            modifier = Modifier.testTag("sheet_daily_habit_cross_${habit.id}_$focusDate")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCrossed) PlannerPastels.coralAccent() else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.2.dp,
                                    if (isCrossed) PlannerPastels.coralAccent() else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Mark ${habit.title} ${habit.kind.missLabel}",
                                    tint = if (isCrossed) MaterialTheme.colorScheme.surface else PlannerPastels.coralAccent(),
                                    modifier = Modifier.padding(6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/**
 * Full 7-day alterEgo-style weekly sheet — fits 100% on ONE phone screen with ZERO horizontal scroll!
 */
@Composable
private fun WeeklyHabitFitSheet(
    schedules: List<DailySchedule>,
    statsList: List<HabitMonthStats>,
    weekDates: List<String>,
    today: String,
    myUid: String,
    friendName: String,
    mode: String,
    readOnly: Boolean,
    habitKinds: Map<String, HabitKind> = emptyMap(),
    headerTopBg: Color,
    headerTopText: Color,
    headerBottomBg: Color,
    headerBottomText: Color,
    stripeBg: Color,
    paperBg: Color,
    sheetBorder: Color,
    cellStateProvider: (DailySchedule, Int, String) -> HabitCellState,
    onToggleCell: (DailySchedule, String) -> Unit,
    onTapName: (DailySchedule) -> Unit,
    trackedHabits: List<TrackedHabit> = emptyList(),
    trackedHabitMarks: Map<String, String> = emptyMap(),
    onCycleTrackedHabitCell: (String, String) -> Unit = { _, _ -> },
    onTapTrackedHabitName: (TrackedHabit) -> Unit = {}
) {
    val rowHeight = 46.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sheetBorder, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
    ) {
        // Header Row 1: DAY: | S M T W T F S
        Row(modifier = Modifier.fillMaxWidth().height(24.dp)) {
            Box(
                modifier = Modifier
                    .weight(1.9f)
                    .height(24.dp)
                    .background(headerTopBg)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text("DAY:", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = headerTopText)
            }
            Box(Modifier.width(1.dp).height(24.dp).background(sheetBorder))
            weekDates.forEachIndexed { idx, dateIso ->
                val isToday = dateIso == today
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(24.dp)
                        .background(if (isToday) MaterialTheme.colorScheme.tertiary else headerTopBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = SmartPlannerEngine.weekdayInitialForIso(dateIso),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isToday) MaterialTheme.colorScheme.onTertiary else headerTopText
                    )
                }
                if (idx < weekDates.lastIndex) Box(Modifier.width(0.6.dp).height(24.dp).background(sheetBorder.copy(alpha = 0.6f)))
            }
        }
        HorizontalDivider(color = sheetBorder, thickness = 0.8.dp)

        // Header Row 2: HABIT | dates
        Row(modifier = Modifier.fillMaxWidth().height(26.dp)) {
            Box(
                modifier = Modifier
                    .weight(1.9f)
                    .height(26.dp)
                    .background(headerBottomBg)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text("HABIT / TASK", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = headerBottomText, maxLines = 1)
            }
            Box(Modifier.width(1.dp).height(26.dp).background(sheetBorder))
            weekDates.forEachIndexed { idx, dateIso ->
                val isToday = dateIso == today
                val dayNum = dateIso.substringAfterLast("-").toIntOrNull() ?: 1
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                        .background(if (isToday) MaterialTheme.colorScheme.tertiary else headerBottomBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$dayNum",
                        fontSize = 10.5.sp,
                        fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Bold,
                        color = if (isToday) MaterialTheme.colorScheme.onTertiary else headerBottomText
                    )
                }
                if (idx < weekDates.lastIndex) Box(Modifier.width(0.6.dp).height(26.dp).background(sheetBorder.copy(alpha = 0.6f)))
            }
        }
        HorizontalDivider(color = sheetBorder, thickness = 0.9.dp)

        // Rows
        schedules.forEachIndexed { rowIdx, baseSchedule ->
            val stats = statsList.getOrNull(rowIdx)
            val isCommon = baseSchedule.planningScope == "COMMON"
            val isFriendRow = baseSchedule.userId.isNotBlank() && baseSchedule.userId != myUid && !isCommon
            val canEditRow = !readOnly && !isFriendRow

            Row(modifier = Modifier.fillMaxWidth().height(rowHeight)) {
                Box(
                    modifier = Modifier
                        .weight(1.9f)
                        .height(rowHeight)
                        .background(paperBg)
                        .clickable { onTapName(baseSchedule) }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column {
                        Text(
                            text = stats?.title ?: baseSchedule.title,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val habitKind = GoalPlanningPrefs.resolveHabitKind(habitKinds, baseSchedule.id, baseSchedule.title)
                        val tag = when {
                            habitKind == HabitKind.QUIT -> "Quit"
                            habitKind == HabitKind.BUILD -> "Build"
                            isCommon -> "Common"
                            isFriendRow -> friendName.take(6)
                            mode == "COMMON" -> "You"
                            else -> ""
                        }
                        Text(
                            text = buildString {
                                if (!readOnly && habitKind == HabitKind.ROUTINE) {
                                    append(DateTimeUtils.formatTo12Hour(stats?.startTime ?: baseSchedule.startTime).replace(" ", ""))
                                    if (tag.isNotBlank()) append(" • ")
                                }
                                append(tag.ifBlank { "${stats?.completionPercent ?: 0}%" })
                            },
                            fontSize = 8.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(Modifier.width(1.dp).height(rowHeight).background(sheetBorder))
                weekDates.forEachIndexed { colIdx, dateIso ->
                    val cellState = cellStateProvider(baseSchedule, rowIdx, dateIso)
                    val isToday = dateIso == today
                    val colBg = when {
                        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        colIdx % 2 == 1 -> stripeBg
                        else -> paperBg
                    }
                    val symbol = when (cellState) {
                        HabitCellState.COMPLETED -> "✓"
                        HabitCellState.NOT_COMPLETED -> "✕"
                        HabitCellState.NOT_MARKED -> ""
                    }
                    val symColor = when (cellState) {
                        HabitCellState.COMPLETED -> PlannerPastels.greenAccent()
                        HabitCellState.NOT_COMPLETED -> PlannerPastels.coralAccent()
                        HabitCellState.NOT_MARKED -> MaterialTheme.colorScheme.outline
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(rowHeight)
                            .background(colBg)
                            .then(if (canEditRow) Modifier.clickable { onToggleCell(baseSchedule, dateIso) } else Modifier)
                            .testTag("weekly_cell_${baseSchedule.id}_$dateIso"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (symbol.isNotEmpty()) {
                            Text(symbol, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = symColor)
                        }
                    }
                    if (colIdx < weekDates.lastIndex) Box(Modifier.width(0.6.dp).height(rowHeight).background(sheetBorder.copy(alpha = 0.6f)))
                }
            }
            if (rowIdx < schedules.lastIndex) HorizontalDivider(color = sheetBorder.copy(alpha = 0.65f), thickness = 0.7.dp)
        }

        // === BOTTOM "HABITS" SECTION IN WEEKLY SHEET (NO TIME • SAME 7 DATE COLUMNS) ===
        if (trackedHabits.isNotEmpty()) {
            if (schedules.isNotEmpty()) {
                HorizontalDivider(color = sheetBorder, thickness = 1.dp)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "HABITS  (No time • ✓ / ✕)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            HorizontalDivider(color = sheetBorder.copy(alpha = 0.8f), thickness = 0.7.dp)

            trackedHabits.forEachIndexed { hIdx, habit ->
                val isQuit = habit.kind == HabitKind.QUIT
                val hRowHeight = 40.dp
                Row(modifier = Modifier.fillMaxWidth().height(hRowHeight)) {
                    Box(
                        modifier = Modifier
                            .weight(1.9f)
                            .height(hRowHeight)
                            .background(paperBg)
                            .clickable { onTapTrackedHabitName(habit) }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Column {
                            Text(
                                text = habit.title,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = habit.kind.badgeEn,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isQuit) PlannerPastels.coralAccent() else PlannerPastels.greenAccent(),
                                maxLines = 1
                            )
                        }
                    }
                    Box(Modifier.width(1.dp).height(hRowHeight).background(sheetBorder))
                    weekDates.forEachIndexed { colIdx, dateIso ->
                        val rawMark = trackedHabitMarks[GoalPlanningPrefs.trackedHabitMarkKey(habit.id, dateIso)]
                        val isToday = dateIso == today
                        val colBg = when {
                            isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            colIdx % 2 == 1 -> stripeBg
                            else -> paperBg
                        }
                        val symbol = when (rawMark) {
                            "COMPLETED" -> "✓"
                            "NOT_COMPLETED" -> "✕"
                            else -> ""
                        }
                        val symColor = when (rawMark) {
                            "COMPLETED" -> PlannerPastels.greenAccent()
                            "NOT_COMPLETED" -> PlannerPastels.coralAccent()
                            else -> MaterialTheme.colorScheme.outline
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(hRowHeight)
                                .background(colBg)
                                .then(if (!readOnly) Modifier.clickable { onCycleTrackedHabitCell(habit.id, dateIso) } else Modifier)
                                .testTag("weekly_tracked_habit_${habit.id}_$dateIso"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (symbol.isNotEmpty()) {
                                Text(symbol, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = symColor)
                            }
                        }
                        if (colIdx < weekDates.lastIndex) {
                            Box(Modifier.width(0.6.dp).height(hRowHeight).background(sheetBorder.copy(alpha = 0.6f)))
                        }
                    }
                }
                if (hIdx < trackedHabits.lastIndex) {
                    HorizontalDivider(color = sheetBorder.copy(alpha = 0.65f), thickness = 0.7.dp)
                }
            }
        }
    }
}

/**
 * Fit-to-screen alterEgo monthly habit block (ZERO horizontal scroll!).
 * On portrait phones, two halves (Days 1–16 & 17–31) stack inside the same card.
 * On wide screens/tablets, all 28–31 days render in a single continuous row.
 */
@Composable
private fun MonthlyHabitFitBlock(
    blockLabel: String,
    schedules: List<DailySchedule>,
    statsList: List<HabitMonthStats>,
    blockDates: List<String>,
    today: String,
    myUid: String,
    friendName: String,
    mode: String,
    readOnly: Boolean,
    isWide: Boolean,
    habitKinds: Map<String, HabitKind> = emptyMap(),
    headerTopBg: Color,
    headerTopText: Color,
    headerBottomBg: Color,
    headerBottomText: Color,
    stripeBg: Color,
    paperBg: Color,
    sheetBorder: Color,
    onToggleCell: (DailySchedule, String) -> Unit,
    onTapName: (DailySchedule) -> Unit,
    trackedHabits: List<TrackedHabit> = emptyList(),
    trackedHabitMarks: Map<String, String> = emptyMap(),
    onCycleTrackedHabitCell: (String, String) -> Unit = { _, _ -> },
    onTapTrackedHabitName: (TrackedHabit) -> Unit = {}
) {
    val nameWeight = if (isWide) 6.5f else 4.2f
    val rowHeight: Dp = if (isWide) 38.dp else 34.dp
    val dayFont = if (isWide) 9.sp else 7.5.sp
    val numFont = if (isWide) 9.5.sp else 8.sp
    val markFont = if (isWide) 12.sp else 10.5.sp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sheetBorder, RoundedCornerShape(7.dp))
            .clip(RoundedCornerShape(7.dp))
    ) {
        // Row 1: DAY: | weekday initials
        Row(modifier = Modifier.fillMaxWidth().height(20.dp)) {
            Box(
                modifier = Modifier
                    .weight(nameWeight)
                    .height(20.dp)
                    .background(headerTopBg)
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text("DAY:", fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, color = headerTopText, maxLines = 1)
            }
            Box(Modifier.width(0.8.dp).height(20.dp).background(sheetBorder))
            blockDates.forEachIndexed { idx, dateIso ->
                val isToday = dateIso == today
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(20.dp)
                        .background(if (isToday) MaterialTheme.colorScheme.tertiary else headerTopBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = SmartPlannerEngine.weekdayInitialForIso(dateIso),
                        fontSize = dayFont,
                        fontWeight = FontWeight.Bold,
                        color = if (isToday) MaterialTheme.colorScheme.onTertiary else headerTopText,
                        maxLines = 1
                    )
                }
                if (idx < blockDates.lastIndex) Box(Modifier.width(0.5.dp).height(20.dp).background(sheetBorder.copy(alpha = 0.55f)))
            }
        }
        HorizontalDivider(color = sheetBorder, thickness = 0.7.dp)

        // Row 2: Days range label | date numbers
        Row(modifier = Modifier.fillMaxWidth().height(22.dp)) {
            Box(
                modifier = Modifier
                    .weight(nameWeight)
                    .height(22.dp)
                    .background(headerBottomBg)
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(blockLabel, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, color = headerBottomText, maxLines = 1)
            }
            Box(Modifier.width(0.8.dp).height(22.dp).background(sheetBorder))
            blockDates.forEachIndexed { idx, dateIso ->
                val dayNum = dateIso.substringAfterLast("-").toIntOrNull() ?: 1
                val isToday = dateIso == today
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp)
                        .background(if (isToday) MaterialTheme.colorScheme.tertiary else headerBottomBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$dayNum",
                        fontSize = numFont,
                        fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Bold,
                        color = if (isToday) MaterialTheme.colorScheme.onTertiary else headerBottomText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                if (idx < blockDates.lastIndex) Box(Modifier.width(0.5.dp).height(22.dp).background(sheetBorder.copy(alpha = 0.55f)))
            }
        }
        HorizontalDivider(color = sheetBorder, thickness = 0.8.dp)

        // Habit Rows
        schedules.forEachIndexed { rowIdx, baseSchedule ->
            val rowStats = statsList.getOrNull(rowIdx)
            val isCommon = baseSchedule.planningScope == "COMMON"
            val isFriendRow = baseSchedule.userId.isNotBlank() && baseSchedule.userId != myUid && !isCommon
            val canEditRow = !readOnly && !isFriendRow

            Row(modifier = Modifier.fillMaxWidth().height(rowHeight)) {
                Box(
                    modifier = Modifier
                        .weight(nameWeight)
                        .height(rowHeight)
                        .background(paperBg)
                        .clickable { onTapName(baseSchedule) }
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (isCommon || mode == "COMMON") {
                                val dotColor = when {
                                    isCommon -> MaterialTheme.colorScheme.primary
                                    isFriendRow -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.tertiary
                                }
                                Box(Modifier.size(5.dp).clip(CircleShape).background(dotColor))
                            }
                            Text(
                                text = rowStats?.title ?: baseSchedule.title,
                                fontSize = if (isWide) 10.5.sp else 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (rowStats?.isCurrentlyActive != false) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val habitKind = GoalPlanningPrefs.resolveHabitKind(habitKinds, baseSchedule.id, baseSchedule.title)
                        if (mode == "COMMON" || mode == "MY" || habitKind != HabitKind.ROUTINE || isWide) {
                            Text(
                                text = when {
                                    habitKind == HabitKind.QUIT -> "Quit • ${rowStats?.completionPercent ?: 0}%"
                                    habitKind == HabitKind.BUILD -> "Build • ${rowStats?.completionPercent ?: 0}%"
                                    isCommon -> "Common • ${rowStats?.completionPercent ?: 0}%"
                                    isFriendRow -> "${friendName.take(6)} • ${rowStats?.completionPercent ?: 0}%"
                                    else -> "Personal • ${rowStats?.completionPercent ?: 0}%"
                                },
                                fontSize = 7.2.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Box(Modifier.width(0.8.dp).height(rowHeight).background(sheetBorder))

                blockDates.forEachIndexed { colIdx, dateIso ->
                    val cellState = rowStats?.cellStatesByDate?.get(dateIso) ?: HabitCellState.NOT_MARKED
                    val isToday = dateIso == today
                    val isActiveDay = rowStats?.activeByDate?.get(dateIso) ?: true
                    val columnBg = when {
                        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        colIdx % 2 == 1 -> stripeBg
                        else -> paperBg
                    }
                    val symbol = when {
                        !isActiveDay -> "·"
                        cellState == HabitCellState.COMPLETED -> "✓"
                        cellState == HabitCellState.NOT_COMPLETED -> "✕"
                        else -> ""
                    }
                    val symbolColor = when (cellState) {
                        HabitCellState.COMPLETED -> PlannerPastels.greenAccent()
                        HabitCellState.NOT_COMPLETED -> PlannerPastels.coralAccent()
                        HabitCellState.NOT_MARKED -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(rowHeight)
                            .background(columnBg)
                            .then(
                                if (canEditRow && isActiveDay) {
                                    Modifier.clickable { onToggleCell(baseSchedule, dateIso) }
                                } else Modifier
                            )
                            .testTag("habit_cell_${baseSchedule.id}_${dateIso}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (symbol.isNotEmpty()) {
                            Text(
                                text = symbol,
                                fontSize = markFont,
                                fontWeight = FontWeight.ExtraBold,
                                color = symbolColor,
                                maxLines = 1
                            )
                        }
                    }
                    if (colIdx < blockDates.lastIndex) {
                        Box(Modifier.width(0.5.dp).height(rowHeight).background(sheetBorder.copy(alpha = 0.55f)))
                    }
                }
            }
            if (rowIdx < schedules.lastIndex) {
                HorizontalDivider(color = sheetBorder.copy(alpha = 0.65f), thickness = 0.6.dp)
            }
        }

        // === BOTTOM "HABITS" SECTION IN MONTHLY SHEET (NO TIME • SAME DATE COLUMNS) ===
        if (trackedHabits.isNotEmpty()) {
            if (schedules.isNotEmpty()) {
                HorizontalDivider(color = sheetBorder, thickness = 1.dp)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "HABITS  (No time • ✓ / ✕)",
                    fontSize = if (isWide) 9.5.sp else 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            HorizontalDivider(color = sheetBorder.copy(alpha = 0.8f), thickness = 0.6.dp)

            trackedHabits.forEachIndexed { hIdx, habit ->
                val isQuit = habit.kind == HabitKind.QUIT
                val hRowHeight: Dp = if (isWide) 34.dp else 30.dp
                Row(modifier = Modifier.fillMaxWidth().height(hRowHeight)) {
                    Box(
                        modifier = Modifier
                            .weight(nameWeight)
                            .height(hRowHeight)
                            .background(paperBg)
                            .clickable { onTapTrackedHabitName(habit) }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Column {
                            Text(
                                text = habit.title,
                                fontSize = if (isWide) 10.sp else 8.8.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = habit.kind.badgeEn,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isQuit) PlannerPastels.coralAccent() else PlannerPastels.greenAccent(),
                                maxLines = 1
                            )
                        }
                    }
                    Box(Modifier.width(0.8.dp).height(hRowHeight).background(sheetBorder))

                    blockDates.forEachIndexed { colIdx, dateIso ->
                        val rawMark = trackedHabitMarks[GoalPlanningPrefs.trackedHabitMarkKey(habit.id, dateIso)]
                        val isToday = dateIso == today
                        val columnBg = when {
                            isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            colIdx % 2 == 1 -> stripeBg
                            else -> paperBg
                        }
                        val symbol = when (rawMark) {
                            "COMPLETED" -> "✓"
                            "NOT_COMPLETED" -> "✕"
                            else -> ""
                        }
                        val symbolColor = when (rawMark) {
                            "COMPLETED" -> PlannerPastels.greenAccent()
                            "NOT_COMPLETED" -> PlannerPastels.coralAccent()
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(hRowHeight)
                                .background(columnBg)
                                .then(if (!readOnly) Modifier.clickable { onCycleTrackedHabitCell(habit.id, dateIso) } else Modifier)
                                .testTag("monthly_tracked_habit_${habit.id}_$dateIso"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (symbol.isNotEmpty()) {
                                Text(
                                    text = symbol,
                                    fontSize = markFont,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = symbolColor,
                                    maxLines = 1
                                )
                            }
                        }
                        if (colIdx < blockDates.lastIndex) {
                            Box(Modifier.width(0.5.dp).height(hRowHeight).background(sheetBorder.copy(alpha = 0.55f)))
                        }
                    }
                }
                if (hIdx < trackedHabits.lastIndex) {
                    HorizontalDivider(color = sheetBorder.copy(alpha = 0.65f), thickness = 0.6.dp)
                }
            }
        }
    }
}

/**
 * Large comfortable 48dp-touch-target month grid dialog for effortless marking of any habit/routine.
 */
@Composable
private fun HabitQuickMarkMonthDialog(
    schedule: DailySchedule,
    year: Int,
    month: Int,
    weekStartDay: Int,
    today: String,
    cellStates: Map<String, HabitCellState>,
    canEdit: Boolean,
    isEditMode: Boolean = false,
    habitKind: HabitKind = HabitKind.ROUTINE,
    onToggleDate: (String) -> Unit,
    onEditRoutine: () -> Unit,
    onDismiss: () -> Unit
) {
    val grid = remember(year, month, weekStartDay) {
        GoalPlanningEngine.monthCalendarGridDates(year, month, weekStartDay)
    }
    val dayHeaders = remember(weekStartDay) {
        GoalPlanningEngine.weekdayInitialsForStart(weekStartDay)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(schedule.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = if (habitKind != HabitKind.ROUTINE) {
                        "${GoalPlanningEngine.monthDisplayName(year, month)} • ${habitKind.labelEn}"
                    } else {
                        "${GoalPlanningEngine.monthDisplayName(year, month)} • ${DateTimeUtils.formatTo12Hour(schedule.startTime)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (canEdit) "Tap any date to cycle: Blank → ✓ ${habitKind.doneLabel} → ✕ ${habitKind.missLabel}" else "Read-only progress view",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    dayHeaders.forEach { d ->
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                grid.chunked(7).forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        week.forEach { (iso, inMonth) ->
                            val st = cellStates[iso] ?: HabitCellState.NOT_MARKED
                            val dayNum = iso.substringAfterLast("-").toIntOrNull() ?: 1
                            val isToday = iso == today
                            val bg = when {
                                !inMonth -> Color.Transparent
                                st == HabitCellState.COMPLETED -> PlannerPastels.greenBg()
                                st == HabitCellState.NOT_COMPLETED -> PlannerPastels.coralBg()
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            }
                            val fg = when {
                                !inMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                st == HabitCellState.COMPLETED -> PlannerPastels.greenAccent()
                                st == HabitCellState.NOT_COMPLETED -> PlannerPastels.coralAccent()
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Surface(
                                onClick = { if (canEdit && inMonth) onToggleDate(iso) },
                                enabled = canEdit && inMonth,
                                shape = RoundedCornerShape(10.dp),
                                color = bg,
                                border = if (isToday && inMonth) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    Text("$dayNum", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = fg)
                                    Text(
                                        text = when (st) {
                                            HabitCellState.COMPLETED -> "✓"
                                            HabitCellState.NOT_COMPLETED -> "✕"
                                            HabitCellState.NOT_MARKED -> "·"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = {
            if (canEdit && isEditMode) {
                OutlinedButton(onClick = onEditRoutine) { Text("Edit Routine") }
            }
        }
    )
}

/**
 * Month calendar quick-mark & edit dialog for a timeless Habit (no time slot, date-wise Tick/Cross only).
 */
@Composable
private fun TrackedHabitQuickMarkMonthDialog(
    habit: TrackedHabit,
    year: Int,
    month: Int,
    weekStartDay: Int,
    today: String,
    marks: Map<String, String>,
    onToggleDate: (String) -> Unit,
    onEditHabit: () -> Unit,
    onDismiss: () -> Unit
) {
    val grid = remember(year, month, weekStartDay) {
        GoalPlanningEngine.monthCalendarGridDates(year, month, weekStartDay)
    }
    val dayHeaders = remember(weekStartDay) {
        GoalPlanningEngine.weekdayInitialsForStart(weekStartDay)
    }
    val isQuit = habit.kind == HabitKind.QUIT
    val inMonthDates = remember(grid) { grid.filter { it.second }.map { it.first } }
    val doneCount = remember(inMonthDates, marks, habit.id) {
        inMonthDates.count { marks[GoalPlanningPrefs.trackedHabitMarkKey(habit.id, it)] == "COMPLETED" }
    }
    val missCount = remember(inMonthDates, marks, habit.id) {
        inMonthDates.count { marks[GoalPlanningPrefs.trackedHabitMarkKey(habit.id, it)] == "NOT_COMPLETED" }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(habit.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${GoalPlanningEngine.monthDisplayName(year, month)} • ${habit.kind.labelEn} (No Time)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isQuit) PlannerPastels.coralAccent() else PlannerPastels.greenAccent(),
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Tap any date to cycle: ✓ ${habit.kind.doneLabel} ($doneCount) → ✕ ${habit.kind.missLabel} ($missCount) → Blank",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    dayHeaders.forEach { lbl ->
                        Text(
                            text = lbl,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                grid.chunked(7).forEach { weekRow ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        weekRow.forEach { (iso, inMonth) ->
                            val dayNum = iso.substringAfterLast("-").toIntOrNull() ?: 1
                            val rawMark = if (inMonth) marks[GoalPlanningPrefs.trackedHabitMarkKey(habit.id, iso)] else null
                            val isToday = iso == today
                            val bg = when {
                                !inMonth -> Color.Transparent
                                rawMark == "COMPLETED" -> PlannerPastels.greenBg()
                                rawMark == "NOT_COMPLETED" -> PlannerPastels.coralBg()
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            }
                            val fg = when {
                                !inMonth -> Color.Transparent
                                rawMark == "COMPLETED" -> PlannerPastels.greenAccent()
                                rawMark == "NOT_COMPLETED" -> PlannerPastels.coralAccent()
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Surface(
                                onClick = { if (inMonth) onToggleDate(iso) },
                                enabled = inMonth,
                                shape = RoundedCornerShape(10.dp),
                                color = bg,
                                border = if (isToday && inMonth) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                if (inMonth) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    ) {
                                        Text("$dayNum", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = fg)
                                        Text(
                                            text = when (rawMark) {
                                                "COMPLETED" -> "✓"
                                                "NOT_COMPLETED" -> "✕"
                                                else -> "·"
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = fg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = {
            OutlinedButton(onClick = onEditHabit, modifier = Modifier.testTag("tracked_habit_dialog_edit_btn")) {
                Text("Edit Habit")
            }
        }
    )
}

@Composable
private fun AlterEgoGoalsLinedSection(
    goals: List<MonthlyGoal>,
    subtasks: List<GoalSubtaskEntity>,
    readOnly: Boolean,
    onAddGoal: () -> Unit,
    onEditGoal: (MonthlyGoal) -> Unit,
    modifier: Modifier = Modifier
) {
    val barColor = PlannerPastels.peachHeaderTop()
    val lineColor = PlannerPastels.gridLine()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "GOALS",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.7.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(barColor.copy(alpha = 0.75f))
            )
            if (!readOnly) {
                Surface(
                    onClick = onAddGoal,
                    shape = RoundedCornerShape(6.dp),
                    color = PlannerPastels.peachBg(),
                    border = BorderStroke(0.7.dp, lineColor),
                    modifier = Modifier.testTag("sheet_add_goal_btn")
                ) {
                    Text(
                        "+ Goal",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }
        val rows = maxOf(4, goals.size)
        for (i in 0 until rows) {
            val goal = goals.getOrNull(i)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (goal != null && !readOnly) Modifier.clickable { onEditGoal(goal) } else Modifier
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (goal != null) {
                        val goalSubs = subtasks.filter { it.goalId == goal.id }
                        val pct = if (goalSubs.isNotEmpty()) {
                            SmartPlannerEngine.buildGoalSubtaskProgress(goalSubs).progressPercent
                        } else {
                            ((goal.completedValue / goal.targetValue.coerceAtLeast(0.1)) * 100.0).toInt().coerceIn(0, 100)
                        }
                        Text(
                            text = goal.title,
                            fontSize = 11.5.sp,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$pct%",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (pct >= 100) PlannerPastels.greenAccent() else MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            text = if (i == 0 && goals.isEmpty()) "Tap + Goal to add a monthly goal..." else " ",
                            fontSize = 11.sp,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }
                HorizontalDivider(color = lineColor.copy(alpha = 0.7f), thickness = 0.8.dp)
            }
        }
    }
}

@Composable
private fun AlterEgoNotesLinedSection(
    notesText: String,
    onNotesChanged: (String) -> Unit,
    readOnly: Boolean,
    modifier: Modifier = Modifier
) {
    val barColor = PlannerPastels.peachHeaderBottom()
    val lineColor = PlannerPastels.gridLine()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "NOTES",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.7.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(barColor)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(PlannerPastels.peachStripe().copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .border(0.7.dp, lineColor.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                    repeat(4) {
                        Spacer(Modifier.height(1.dp))
                        HorizontalDivider(color = lineColor.copy(alpha = 0.55f), thickness = 0.7.dp)
                    }
                }
                BasicTextField(
                    value = notesText,
                    onValueChange = { if (!readOnly) onNotesChanged(it) },
                    enabled = !readOnly,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        lineHeight = 23.sp,
                        fontStyle = FontStyle.Italic
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        if (notesText.isBlank() && !readOnly) {
                            Text(
                                text = "Write monthly reflections, reminders, or focus notes...",
                                fontSize = 11.sp,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                        .testTag("habit_monthly_notes_input")
                )
            }
        }
    }
}

@Composable
private fun HabitLegendPill(symbol: String, bg: Color, fg: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(bg)
                .border(0.7.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (symbol.isNotEmpty()) {
                Text(symbol, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = fg)
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MonthYearPickerDialog(
    initialYear: Int,
    initialMonth: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var year by remember { mutableIntStateOf(initialYear) }
    var month by remember { mutableIntStateOf(initialMonth) }
    val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Month & Year", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { year -= 1 }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year")
                    }
                    Text("$year", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { year += 1 }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year")
                    }
                }
                monthNames.chunked(3).forEachIndexed { rowIdx, rowMonths ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowMonths.forEachIndexed { colIdx, label ->
                            val mNum = rowIdx * 3 + colIdx + 1
                            FilterChip(
                                selected = month == mNum,
                                onClick = { month = mNum },
                                label = { Text(label, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(year, month) }) { Text("Open") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
