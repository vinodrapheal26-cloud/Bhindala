package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.HabitLogEntity
import com.example.data.local.RoutineVersionEntity
import com.example.data.model.DailySchedule
import com.example.data.model.SharedCompletionRecord
import com.example.util.DateTimeUtils
import com.example.util.GoalPlanningEngine
import com.example.util.HabitCellState
import com.example.util.SmartPlannerEngine

object PlannerPastels {
    @Composable
    fun peachBg(): Color = if (isSystemInDarkTheme()) Color(0xFF3A2920) else Color(0xFFFFF1E6)
    @Composable
    fun peachAccent(): Color = if (isSystemInDarkTheme()) Color(0xFFFFB58A) else Color(0xFFC2410C)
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
    fun greenAccent(): Color = if (isSystemInDarkTheme()) Color(0xFF6EE7B7) else Color(0xFF15803D)
    @Composable
    fun coralBg(): Color = if (isSystemInDarkTheme()) Color(0xFF3C2022) else Color(0xFFFFE4E6)
    @Composable
    fun coralAccent(): Color = if (isSystemInDarkTheme()) Color(0xFFFCA5A5) else Color(0xFFDC2626)
    @Composable
    fun altRowBg(): Color = if (isSystemInDarkTheme()) Color(0xFF24242A) else Color(0xFFFAF7F4)
}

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
    mode: String, // MY, FRIEND, COMMON
    selectedYear: Int,
    selectedMonth: Int,
    onChangeMonth: (Int, Int) -> Unit,
    onToggleCell: (DailySchedule, String) -> Unit,
    onEditRoutine: (DailySchedule) -> Unit,
    onToggleRoutineActive: (DailySchedule, Boolean) -> Unit,
    onDeleteRoutine: (DailySchedule) -> Unit,
    onAddRoutine: () -> Unit,
    readOnly: Boolean
) {
    val today = DateTimeUtils.todayDate()
    val dates = remember(selectedYear, selectedMonth) {
        SmartPlannerEngine.monthDates(selectedYear, selectedMonth)
    }
    val ownerLogs = remember(habitLogs, ownerUidForGrid) {
        habitLogs.filter { it.ownerUid == ownerUidForGrid }
    }
    val statsList = remember(schedules, versions, ownerLogs, selectedYear, selectedMonth, today) {
        schedules.map { s ->
            SmartPlannerEngine.computeMonthlyHabitStats(
                schedule = s,
                versions = versions,
                logsForOwner = ownerLogs,
                year = selectedYear,
                month = selectedMonth,
                referenceDateIso = today
            )
        }
    }
    val overall = remember(statsList) {
        SmartPlannerEngine.computeOverallMonthHabitProgress(statsList)
    }

    var showMonthYearPicker by remember { mutableStateOf(false) }
    val sharedHorizontalScroll = rememberScrollState()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Month & Year Navigation Bar
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = PlannerPastels.peachBg()),
            border = BorderStroke(1.dp, PlannerPastels.peachAccent().copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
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
                        tint = PlannerPastels.peachAccent()
                    )
                }

                Surface(
                    onClick = { showMonthYearPicker = true },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier.testTag("habit_month_picker_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = "Select month and year",
                            tint = PlannerPastels.peachAccent(),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = GoalPlanningEngine.monthDisplayName(selectedYear, selectedMonth),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            val (ty, tm) = GoalPlanningEngine.extractYearMonth(today)
                            onChangeMonth(ty, tm)
                        },
                        modifier = Modifier.testTag("habit_today_month_btn")
                    ) {
                        Text("Today", fontWeight = FontWeight.Bold, color = PlannerPastels.peachAccent())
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
                            tint = PlannerPastels.peachAccent()
                        )
                    }
                }
            }
        }

        // Overall Monthly Routine Progress Summary
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = PlannerPastels.lavenderBg()),
            border = BorderStroke(1.dp, PlannerPastels.lavenderAccent().copy(alpha = 0.22f)),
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
                            text = "Monthly Routine Progress",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PlannerPastels.lavenderAccent()
                        )
                        Text(
                            text = "${schedules.size} habit(s) • ${dates.size} days in month",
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
                    modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "✓ ${overall.totalCompleted} Done",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PlannerPastels.greenAccent()
                    )
                    Text(
                        "✕ ${overall.totalMissed} Missed",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PlannerPastels.coralAccent()
                    )
                    Text(
                        "– ${overall.totalUnmarked} Unmarked",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Empty State or Paper-Style Sticky-Column Monthly Habit Grid
        if (schedules.isEmpty()) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("No routines yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (readOnly) "$friendName hasn't shared any routines yet."
                        else "Add daily habits like Wake Up 4 AM, Exercise, Breakfast, College, Study, or Sleep to track every day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (!readOnly) {
                        Button(onClick = onAddRoutine, modifier = Modifier.testTag("habit_empty_add_btn")) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Routine")
                        }
                    }
                }
            }
        } else {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth().testTag("habit_tracker_grid_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Legend bar + Add button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PlannerPastels.blueBg())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Tap cell:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PlannerPastels.blueAccent())
                            HabitLegendPill("✓", PlannerPastels.greenBg(), PlannerPastels.greenAccent(), "Done")
                            HabitLegendPill("✕", PlannerPastels.coralBg(), PlannerPastels.coralAccent(), "Miss")
                            HabitLegendPill("–", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Blank")
                        }
                    }

                    // Sticky left column + shared horizontally scrollable date matrix
                    Row(modifier = Modifier.fillMaxWidth()) {
                        // Left Sticky Routine Name Column
                        Column(
                            modifier = Modifier
                                .width(136.dp)
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .background(PlannerPastels.peachBg().copy(alpha = 0.7f))
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "Daily Routine",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PlannerPastels.peachAccent(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            statsList.forEachIndexed { idx, rowStats ->
                                val rowBg = if (idx % 2 == 1) PlannerPastels.altRowBg() else MaterialTheme.colorScheme.surface
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .background(rowBg)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Column {
                                        Text(
                                            text = rowStats.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (rowStats.isCurrentlyActive) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                        )
                                        Text(
                                            text = "${DateTimeUtils.formatTo12Hour(rowStats.startTime)} • ${rowStats.completionPercent}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = if (rowStats.isCurrentlyActive) PlannerPastels.blueAccent()
                                            else MaterialTheme.colorScheme.outline,
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (idx < statsList.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                }
                            }
                        }

                        // Subtle vertical divider between sticky name column and dates
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height((48 + statsList.size * 50).dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        )

                        // Horizontally Scrollable Dates 1..28/29/30/31
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(sharedHorizontalScroll)
                        ) {
                            // Header row with day number + weekday initial
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .background(PlannerPastels.peachBg().copy(alpha = 0.55f)),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                dates.forEach { dateIso ->
                                    val dayNum = dateIso.substringAfterLast("-").toIntOrNull() ?: 1
                                    val wk = SmartPlannerEngine.weekdayInitialForIso(dateIso)
                                    val isToday = dateIso == today
                                    Column(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(48.dp)
                                            .background(if (isToday) PlannerPastels.blueBg() else Color.Transparent),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = wk,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = if (isToday) PlannerPastels.blueAccent() else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "$dayNum",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Bold,
                                            color = if (isToday) PlannerPastels.blueAccent() else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            // Data rows
                            statsList.forEachIndexed { idx, rowStats ->
                                val baseSchedule = schedules[idx]
                                val rowBg = if (idx % 2 == 1) PlannerPastels.altRowBg() else MaterialTheme.colorScheme.surface
                                Row(
                                    modifier = Modifier
                                        .height(50.dp)
                                        .background(rowBg),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    dates.forEach { dateIso ->
                                        val cellState = rowStats.cellStatesByDate[dateIso] ?: HabitCellState.NOT_MARKED
                                        val isToday = dateIso == today
                                        val isActiveDay = rowStats.activeByDate[dateIso] ?: true
                                        val (bg, fg) = when (cellState) {
                                            HabitCellState.COMPLETED -> PlannerPastels.greenBg() to PlannerPastels.greenAccent()
                                            HabitCellState.NOT_COMPLETED -> PlannerPastels.coralBg() to PlannerPastels.coralAccent()
                                            HabitCellState.NOT_MARKED ->
                                                if (isToday) PlannerPastels.blueBg().copy(alpha = 0.5f) to MaterialTheme.colorScheme.onSurfaceVariant
                                                else Color.Transparent to MaterialTheme.colorScheme.outline
                                        }
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .width(42.dp)
                                                .height(50.dp)
                                                .then(
                                                    if (!readOnly && isActiveDay) {
                                                        Modifier.clickable { onToggleCell(baseSchedule, dateIso) }
                                                    } else Modifier
                                                )
                                                .testTag("habit_cell_${baseSchedule.id}_${dateIso}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .background(bg),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (isActiveDay) cellState.symbol else "·",
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = fg
                                                )
                                            }
                                        }
                                    }
                                }
                                if (idx < statsList.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                }
                            }
                        }
                    }
                }
            }

            // Per-Routine Progress Breakdown Cards (completed / missed / unmarked / % / change history)
            Text(
                text = "Routine Progress Breakdown",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
            statsList.forEachIndexed { idx, rowStats ->
                val baseSchedule = schedules[idx]
                val routineVersionCount = versions.count { it.scheduleId == baseSchedule.id }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    if (!rowStats.isCurrentlyActive) {
                                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                                            Text("Paused", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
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
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("✓ ${rowStats.completedDays} done", style = MaterialTheme.typography.labelSmall, color = PlannerPastels.greenAccent(), fontWeight = FontWeight.SemiBold)
                            Text("✕ ${rowStats.missedDays} missed", style = MaterialTheme.typography.labelSmall, color = PlannerPastels.coralAccent(), fontWeight = FontWeight.SemiBold)
                            Text("– ${rowStats.unmarkedDays} unmarked", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${rowStats.totalTrackedDays}d", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }

                        if (mode == "COMMON" && !friendUid.isNullOrBlank()) {
                            val myTodayStatus = GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", baseSchedule.id, myUid, baseSchedule.userId, baseSchedule.status, sharedCompletions)
                            val friendTodayStatus = GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", baseSchedule.id, friendUid, baseSchedule.userId, baseSchedule.status, sharedCompletions)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = RoundedCornerShape(50), color = PlannerPastels.blueBg()) {
                                    Text(
                                        text = "You today: $myTodayStatus",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PlannerPastels.blueAccent(),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(shape = RoundedCornerShape(50), color = PlannerPastels.lavenderBg()) {
                                    Text(
                                        text = "$friendName today: $friendTodayStatus",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PlannerPastels.lavenderAccent(),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        if (!readOnly) {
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
                                if (mode == "MY" || baseSchedule.userId == myUid) {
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
private fun HabitLegendPill(symbol: String, bg: Color, fg: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier = Modifier.size(18.dp).clip(CircleShape).background(bg),
            contentAlignment = Alignment.Center
        ) {
            Text(symbol, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = fg)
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
