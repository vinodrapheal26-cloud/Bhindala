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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.GoalSubtaskEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.RoutineVersionEntity
import com.example.data.model.DailySchedule
import com.example.data.model.MonthlyGoal
import com.example.data.model.SharedCompletionRecord
import com.example.util.DateTimeUtils
import com.example.util.GoalPlanningEngine
import com.example.util.HabitCellState
import com.example.util.SmartPlannerEngine

object PlannerPastels {
    @Composable
    fun sheetBg(): Color = if (isSystemInDarkTheme()) Color(0xFF1C1917) else Color(0xFFFFFCF9)
    @Composable
    fun peachHeaderTop(): Color = if (isSystemInDarkTheme()) Color(0xFF6B3A26) else Color(0xFFF3A67A)
    @Composable
    fun peachHeaderBottom(): Color = if (isSystemInDarkTheme()) Color(0xFF563020) else Color(0xFFF8BA94)
    @Composable
    fun peachStripe(): Color = if (isSystemInDarkTheme()) Color(0xFF2C201B) else Color(0xFFFDE6D4)
    @Composable
    fun peachBg(): Color = if (isSystemInDarkTheme()) Color(0xFF3A2920) else Color(0xFFFFF1E6)
    @Composable
    fun peachAccent(): Color = if (isSystemInDarkTheme()) Color(0xFFFFB58A) else Color(0xFFC2410C)
    @Composable
    fun peachHeaderText(): Color = if (isSystemInDarkTheme()) Color(0xFFFFEFE6) else Color(0xFF431407)
    @Composable
    fun gridLine(): Color = if (isSystemInDarkTheme()) Color(0xFF5C473C) else Color(0xFFC8A895)
    @Composable
    fun lavenderBg(): Color = if (isSystemInDarkTheme()) Color(0xFF2B243D) else Color(0xFFF0E9FF)
    @Composable
    fun lavenderAccent(): Color = if (isSystemInDarkTheme()) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
    @Composable
    fun blueBg(): Color = if (isSystemInDarkTheme()) Color(0xFF1E2D3E) else Color(0xFFE7F2FF)
    @Composable
    fun blueAccent(): Color = if (isSystemInDarkTheme()) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
    @Composable
    fun greenBg(): Color = if (isSystemInDarkTheme()) Color(0xFF1A3327) else Color(0xFFE3F9EC)
    @Composable
    fun greenAccent(): Color = if (isSystemInDarkTheme()) Color(0xFF6EE7B7) else Color(0xFF047857)
    @Composable
    fun coralBg(): Color = if (isSystemInDarkTheme()) Color(0xFF3C2022) else Color(0xFFFFE4E6)
    @Composable
    fun coralAccent(): Color = if (isSystemInDarkTheme()) Color(0xFFFCA5A5) else Color(0xFFDC2626)
    @Composable
    fun inkBlue(): Color = if (isSystemInDarkTheme()) Color(0xFF93C5FD) else Color(0xFF1E3A5F)
    @Composable
    fun altRowBg(): Color = if (isSystemInDarkTheme()) Color(0xFF24242A) else Color(0xFFFAF7F4)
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
    mode: String, // BOTH, MY, FRIEND, COMMON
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
    onEditMonthlyGoal: (MonthlyGoal) -> Unit = {}
) {
    val context = LocalContext.current
    val today = DateTimeUtils.todayDate()
    val dates = remember(selectedYear, selectedMonth) {
        SmartPlannerEngine.monthDates(selectedYear, selectedMonth)
    }
    val statsList = remember(schedules, versions, habitLogs, ownerUidForGrid, myUid, mode, selectedYear, selectedMonth, today) {
        schedules.map { s ->
            val targetOwner = when {
                mode == "BOTH" && s.planningScope != "COMMON" && s.userId.isNotBlank() && s.userId != myUid -> s.userId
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
    val sharedHorizontalScroll = rememberScrollState()
    val sheetBorder = PlannerPastels.gridLine()
    val headerTopBg = PlannerPastels.peachHeaderTop()
    val headerBottomBg = PlannerPastels.peachHeaderBottom()
    val headerText = PlannerPastels.peachHeaderText()
    val stripeBg = PlannerPastels.peachStripe()
    val paperBg = PlannerPastels.sheetBg()
    val colWidth = 34.dp
    val rowHeight = 44.dp
    val stickyWidth = 136.dp

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // === PAPER-STYLE ALTER-EGO MONTHLY HABIT TRACKER SHEET ===
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = paperBg),
            border = BorderStroke(1.2.dp, sheetBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth().testTag("habit_tracker_grid_card")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Sheet Top Title Bar: "MONTHLY HABIT TRACKER" + "MONTH: April 2027"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MONTHLY HABIT TRACKER",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (mode) {
                                "BOTH" -> "You + $friendName + Common • ${overall.completionPercent}% done"
                                "FRIEND" -> "$friendName's Habits (Read-Only)"
                                "COMMON" -> "🤝 Shared Habits • ${overall.completionPercent}% done"
                                else -> "${schedules.size} habits • ${overall.completionPercent}% done this month"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = PlannerPastels.peachAccent(),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val (ny, nm) = GoalPlanningEngine.shiftMonth(selectedYear, selectedMonth, -1)
                                onChangeMonth(ny, nm)
                            },
                            modifier = Modifier.testTag("habit_prev_month_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous month",
                                tint = PlannerPastels.peachAccent(),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Surface(
                            onClick = { showMonthYearPicker = true },
                            shape = RoundedCornerShape(10.dp),
                            color = PlannerPastels.peachBg(),
                            border = BorderStroke(1.dp, sheetBorder),
                            modifier = Modifier.testTag("habit_month_picker_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.CalendarMonth,
                                    contentDescription = "Select month and year",
                                    tint = PlannerPastels.peachAccent(),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "MONTH: ${GoalPlanningEngine.monthDisplayName(selectedYear, selectedMonth)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PlannerPastels.inkBlue(),
                                    maxLines = 1
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                val (ny, nm) = GoalPlanningEngine.shiftMonth(selectedYear, selectedMonth, 1)
                                onChangeMonth(ny, nm)
                            },
                            modifier = Modifier.testTag("habit_next_month_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next month",
                                tint = PlannerPastels.peachAccent(),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Quick Legend + Today + Add Routine Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState()).weight(1f)
                    ) {
                        HabitLegendPill("✓", PlannerPastels.greenBg(), PlannerPastels.greenAccent(), "Done")
                        HabitLegendPill("✕", PlannerPastels.coralBg(), PlannerPastels.coralAccent(), "Miss")
                        HabitLegendPill("", paperBg, sheetBorder, "Blank")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                val (ty, tm) = GoalPlanningEngine.extractYearMonth(today)
                                onChangeMonth(ty, tm)
                            },
                            modifier = Modifier.testTag("habit_today_month_btn")
                        ) {
                            Text("Today", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PlannerPastels.peachAccent())
                        }
                        if (!readOnly) {
                            Surface(
                                onClick = onAddRoutine,
                                shape = RoundedCornerShape(8.dp),
                                color = PlannerPastels.peachHeaderTop(),
                                border = BorderStroke(0.8.dp, sheetBorder),
                                modifier = Modifier.testTag("habit_quick_add_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add habit", tint = headerText, modifier = Modifier.size(14.dp))
                                    Text("Add", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = headerText)
                                }
                            }
                        }
                    }
                }

                // === ALTER-EGO STRIPED PEACH GRID ===
                if (schedules.isEmpty()) {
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
                                text = if (readOnly) "$friendName hasn't shared habits yet" else "No habits added yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (readOnly) "Ask your friend to add shared or common routines."
                                else "Add Wake Up, Exercise, Water, Study, Sleep, or Common routines to fill this sheet!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (!readOnly) {
                                Button(
                                    onClick = onAddRoutine,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PlannerPastels.peachAccent(),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("habit_empty_add_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Habit / Routine", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, sheetBorder, RoundedCornerShape(6.dp))
                            .clip(RoundedCornerShape(6.dp))
                    ) {
                        // Left Sticky Column: DAY: / HABIT / Habit Names
                        Column(modifier = Modifier.width(stickyWidth)) {
                            // Row 1: DAY:
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp)
                                    .background(headerTopBg)
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "DAY:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp,
                                    color = headerText
                                )
                            }
                            HorizontalDivider(color = sheetBorder, thickness = 0.9.dp)

                            // Row 2: HABIT
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .background(headerBottomBg)
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "HABIT",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp,
                                    color = headerText
                                )
                            }
                            HorizontalDivider(color = sheetBorder, thickness = 1.dp)

                            // Habit Rows
                            statsList.forEachIndexed { idx, rowStats ->
                                val baseSchedule = schedules[idx]
                                val isCommon = baseSchedule.planningScope == "COMMON"
                                val isFriendRow = baseSchedule.userId.isNotBlank() && baseSchedule.userId != myUid && !isCommon
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(rowHeight)
                                        .background(paperBg)
                                        .clickable(enabled = !readOnly && !isFriendRow) { onEditRoutine(baseSchedule) }
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (isCommon || mode == "BOTH") {
                                                val dotColor = when {
                                                    isCommon -> PlannerPastels.peachAccent()
                                                    isFriendRow -> PlannerPastels.lavenderAccent()
                                                    else -> PlannerPastels.blueAccent()
                                                }
                                                Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
                                            }
                                            Text(
                                                text = rowStats.title,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontStyle = FontStyle.Italic,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (rowStats.isCurrentlyActive) PlannerPastels.inkBlue()
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                            )
                                        }
                                        val ownerTag = when {
                                            isCommon -> "🤝"
                                            isFriendRow -> friendName.take(6)
                                            else -> ""
                                        }
                                        Text(
                                            text = buildString {
                                                append(DateTimeUtils.formatTo12Hour(rowStats.startTime).replace(" ", ""))
                                                if (ownerTag.isNotBlank()) append(" • $ownerTag")
                                                append(" • ${rowStats.completionPercent}%")
                                            },
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (idx < statsList.lastIndex) {
                                    HorizontalDivider(color = sheetBorder.copy(alpha = 0.7f), thickness = 0.7.dp)
                                }
                            }
                        }

                        // Solid vertical divider separating sticky HABIT column from date grid
                        Box(
                            modifier = Modifier
                                .width(1.2.dp)
                                .height((26 + 28 + 2 + statsList.size * 44).dp)
                                .background(sheetBorder)
                        )

                        // Horizontally Scrollable Columns 1..28/29/30/31 with Alternating Peach Vertical Stripes!
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(sharedHorizontalScroll)
                        ) {
                            // Row 1: Weekday Initials (T W T F S S M ...)
                            Row(modifier = Modifier.height(26.dp)) {
                                dates.forEachIndexed { colIdx, dateIso ->
                                    val wk = SmartPlannerEngine.weekdayInitialForIso(dateIso)
                                    val isToday = dateIso == today
                                    Box(
                                        modifier = Modifier
                                            .width(colWidth)
                                            .height(26.dp)
                                            .background(if (isToday) PlannerPastels.blueAccent() else headerTopBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = wk,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isToday) Color.White else headerText
                                        )
                                    }
                                    if (colIdx < dates.lastIndex) {
                                        Box(Modifier.width(0.7.dp).height(26.dp).background(sheetBorder.copy(alpha = 0.65f)))
                                    }
                                }
                            }
                            HorizontalDivider(color = sheetBorder, thickness = 0.9.dp)

                            // Row 2: Date Numbers (1 2 3 ... 31)
                            Row(modifier = Modifier.height(28.dp)) {
                                dates.forEachIndexed { colIdx, dateIso ->
                                    val dayNum = dateIso.substringAfterLast("-").toIntOrNull() ?: 1
                                    val isToday = dateIso == today
                                    Box(
                                        modifier = Modifier
                                            .width(colWidth)
                                            .height(28.dp)
                                            .background(if (isToday) PlannerPastels.blueAccent() else headerBottomBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            fontSize = 11.sp,
                                            fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Bold,
                                            color = if (isToday) Color.White else headerText
                                        )
                                    }
                                    if (colIdx < dates.lastIndex) {
                                        Box(Modifier.width(0.7.dp).height(28.dp).background(sheetBorder.copy(alpha = 0.65f)))
                                    }
                                }
                            }
                            HorizontalDivider(color = sheetBorder, thickness = 1.dp)

                            // Habit Check Rows with Alternating Vertical Peach Stripes
                            statsList.forEachIndexed { rowIdx, rowStats ->
                                val baseSchedule = schedules[rowIdx]
                                val isCommon = baseSchedule.planningScope == "COMMON"
                                val isFriendRow = baseSchedule.userId.isNotBlank() && baseSchedule.userId != myUid && !isCommon
                                val canEditRow = !readOnly && !isFriendRow

                                Row(modifier = Modifier.height(rowHeight)) {
                                    dates.forEachIndexed { colIdx, dateIso ->
                                        val cellState = rowStats.cellStatesByDate[dateIso] ?: HabitCellState.NOT_MARKED
                                        val isToday = dateIso == today
                                        val isActiveDay = rowStats.activeByDate[dateIso] ?: true
                                        // Match alterEgo alternating vertical stripes (even day index gets peach tint!)
                                        val columnBg = when {
                                            isToday -> PlannerPastels.blueBg().copy(alpha = 0.78f)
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
                                                .minimumInteractiveComponentSize()
                                                .width(colWidth)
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
                                                    fontSize = if (cellState == HabitCellState.COMPLETED) 15.sp else 13.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = symbolColor
                                                )
                                            }
                                        }
                                        if (colIdx < dates.lastIndex) {
                                            Box(
                                                Modifier
                                                    .width(0.7.dp)
                                                    .height(rowHeight)
                                                    .background(sheetBorder.copy(alpha = 0.65f))
                                            )
                                        }
                                    }
                                }
                                if (rowIdx < statsList.lastIndex) {
                                    HorizontalDivider(color = sheetBorder.copy(alpha = 0.7f), thickness = 0.7.dp)
                                }
                            }
                        }
                    }
                }

                // === ALTER-EGO LINED "GOALS" & "NOTES" SECTIONS RIGHT BELOW THE GRID ===
                BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    val sideBySide = maxWidth >= 560.dp
                    if (sideBySide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AlterEgoGoalsLinedSection(
                                goals = monthGoals,
                                subtasks = goalSubtasks,
                                readOnly = readOnly,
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
                                readOnly = readOnly,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            AlterEgoGoalsLinedSection(
                                goals = monthGoals,
                                subtasks = goalSubtasks,
                                readOnly = readOnly,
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
                                readOnly = readOnly,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // === COMPACT COLOURFUL OVERALL PROGRESS CARD ===
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PlannerPastels.lavenderBg()),
            border = BorderStroke(1.dp, PlannerPastels.lavenderAccent().copy(alpha = 0.25f)),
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
                            color = PlannerPastels.lavenderAccent()
                        )
                        Text(
                            text = "${schedules.size} habit(s) • ${dates.size} days",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${overall.completionPercent}%",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = PlannerPastels.lavenderAccent()
                    )
                }
                LinearProgressIndicator(
                    progress = { (overall.completionPercent / 100f).coerceIn(0f, 1f) },
                    color = PlannerPastels.lavenderAccent(),
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("✓ ${overall.totalCompleted} Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PlannerPastels.greenAccent())
                    Text("✕ ${overall.totalMissed} Missed", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PlannerPastels.coralAccent())
                    Text("${overall.totalUnmarked} Unmarked", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val (badgeBg, badgeFg, badgeLabel) = when {
                                        isCommon -> Triple(PlannerPastels.peachBg(), PlannerPastels.peachAccent(), "🤝 Common")
                                        isFriendRow -> Triple(PlannerPastels.lavenderBg(), PlannerPastels.lavenderAccent(), friendName.take(8))
                                        else -> Triple(PlannerPastels.blueBg(), PlannerPastels.blueAccent(), "You")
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
                                    if (!rowStats.isCurrentlyActive) {
                                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                                            Text("Paused", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = "${DateTimeUtils.formatTo12Hour(rowStats.startTime)} – ${DateTimeUtils.formatTo12Hour(rowStats.endTime)}" +
                                        if (routineVersionCount > 0) " • $routineVersionCount version(s)" else "",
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
                            Text("✓ ${rowStats.completedDays} done", style = MaterialTheme.typography.labelSmall, color = PlannerPastels.greenAccent(), fontWeight = FontWeight.SemiBold)
                            Text("✕ ${rowStats.missedDays} missed", style = MaterialTheme.typography.labelSmall, color = PlannerPastels.coralAccent(), fontWeight = FontWeight.SemiBold)
                            Text("${rowStats.unmarkedDays} blank", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${rowStats.totalTrackedDays}d", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }

                        if (isCommon && !friendUid.isNullOrBlank()) {
                            val myTodayStatus = GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", baseSchedule.id, myUid, baseSchedule.userId, baseSchedule.status, sharedCompletions)
                            val friendTodayStatus = GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", baseSchedule.id, friendUid, baseSchedule.userId, baseSchedule.status, sharedCompletions)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = RoundedCornerShape(50), color = PlannerPastels.blueBg()) {
                                    Text("You today: $myTodayStatus", style = MaterialTheme.typography.labelSmall, color = PlannerPastels.blueAccent(), modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                                Surface(shape = RoundedCornerShape(50), color = PlannerPastels.lavenderBg()) {
                                    Text("$friendName today: $friendTodayStatus", style = MaterialTheme.typography.labelSmall, color = PlannerPastels.lavenderAccent(), modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                        }

                        if (!readOnly && !isFriendRow) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                    .background(barColor)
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
                        color = PlannerPastels.peachAccent(),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
                            color = PlannerPastels.inkBlue(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$pct%",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (pct >= 100) PlannerPastels.greenAccent() else PlannerPastels.peachAccent()
                        )
                    } else {
                        Text(
                            text = if (i == 0 && goals.isEmpty()) "Tap + Goal to add a monthly goal..." else " ",
                            fontSize = 11.sp,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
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
                .background(PlannerPastels.peachStripe().copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                .border(0.7.dp, lineColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Column {
                // Decorative lined paper rules underneath editable notes field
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
                            color = PlannerPastels.inkBlue(),
                            fontSize = 12.sp,
                            lineHeight = 23.sp,
                            fontStyle = FontStyle.Italic
                        ),
                        cursorBrush = SolidColor(PlannerPastels.peachAccent()),
                        decorationBox = { inner ->
                            if (notesText.isBlank() && !readOnly) {
                                Text(
                                    text = "Write monthly reflections, reminders, or focus notes...",
                                    fontSize = 11.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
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
