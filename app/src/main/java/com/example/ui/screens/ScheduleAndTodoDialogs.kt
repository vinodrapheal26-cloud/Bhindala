package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.GoalPlanningSettings
import com.example.data.local.HabitKind
import com.example.data.model.DailySchedule
import com.example.data.model.GoalCategory
import com.example.data.model.MonthlyGoal
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.WeeklyGoal
import com.example.ui.components.ManualTime12HourStringField
import com.example.ui.components.RepeatDaysSelector
import com.example.util.DateTimeUtils
import com.example.util.GoalPlanningEngine
import com.example.util.RoutineChangeEffectiveMode

data class TaskEditorPayload(
    val title: String,
    val description: String,
    val category: String,
    val recordDate: String,
    val startDate: String,
    val deadlineDate: String,
    val dueTime: String,
    val priority: String,
    val reminderEnabled: Boolean,
    val monthlyGoalId: String,
    val weeklyGoalId: String,
    val planningScope: String = "PERSONAL",
    val privateOnly: Boolean = false
)

data class ScheduleEditorPayload(
    val title: String,
    val description: String,
    val recordDate: String,
    val startTime: String,
    val endTime: String,
    val repeatDays: List<Long>,
    val reminderEnabled: Boolean,
    val linkedTaskId: String,
    val linkedTaskTitle: String,
    val category: String = "OTHER",
    val priority: String = "MEDIUM",
    val planningScope: String = "PERSONAL",
    val privateOnly: Boolean = false,
    val notifyChangeReason: String? = null,
    val active: Boolean = true,
    val effectiveMode: RoutineChangeEffectiveMode = RoutineChangeEffectiveMode.FROM_TODAY,
    val customEffectiveDate: String = DateTimeUtils.todayDate(),
    val habitKind: HabitKind = HabitKind.ROUTINE
)

@Composable
fun UpgradedTaskEditorDialog(
    existing: TaskItem?,
    monthlyGoals: List<MonthlyGoal>,
    weeklyGoals: List<WeeklyGoal>,
    defaultDate: String = DateTimeUtils.todayDate(),
    preselectedMonthlyGoalId: String = "",
    preselectedWeeklyGoalId: String = "",
    defaultScope: String = "PERSONAL",
    canCreateCommon: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (TaskEditorPayload) -> Unit
) {
    val initialWeeklyId = existing?.weeklyGoalId ?: preselectedWeeklyGoalId
    val resolvedInitialMonthlyId = existing?.monthlyGoalId?.ifBlank { null }
        ?: preselectedMonthlyGoalId.ifBlank { null }
        ?: weeklyGoals.firstOrNull { it.id == initialWeeklyId }?.monthlyGoalId.orEmpty()

    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember {
        mutableStateOf(
            existing?.category?.ifBlank { null }
                ?: weeklyGoals.firstOrNull { it.id == initialWeeklyId }?.category?.ifBlank { null }
                ?: monthlyGoals.firstOrNull { it.id == resolvedInitialMonthlyId }?.category?.ifBlank { null }
                ?: GoalCategory.OTHER.name
        )
    }
    var recordDate by remember { mutableStateOf(existing?.recordDate?.ifBlank { defaultDate } ?: defaultDate) }
    var startDate by remember { mutableStateOf(existing?.startDate ?: "") }
    var deadlineDate by remember { mutableStateOf(existing?.deadlineDate ?: "") }
    var dueTime by remember { mutableStateOf(DateTimeUtils.formatTo12Hour(existing?.dueTime?.ifBlank { "06:00 PM" } ?: "06:00 PM")) }
    var priority by remember { mutableStateOf(existing?.priority ?: TaskPriority.MEDIUM.name) }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: false) }
    var planningScope by remember { mutableStateOf(existing?.planningScope?.ifBlank { defaultScope } ?: defaultScope) }
    var privateOnly by remember { mutableStateOf(existing?.privateOnly ?: false) }
    var selectedMonthlyId by remember { mutableStateOf(resolvedInitialMonthlyId) }
    var selectedWeeklyId by remember { mutableStateOf(initialWeeklyId) }

    var showMonthlyMenu by remember { mutableStateOf(false) }
    var showWeeklyMenu by remember { mutableStateOf(false) }
    var isDateRangeMode by remember {
        mutableStateOf(
            existing != null &&
                existing.startDate.isNotBlank() &&
                existing.deadlineDate.isNotBlank() &&
                existing.deadlineDate > existing.startDate
        )
    }

    val availableWeeklyGoals = remember(weeklyGoals, selectedMonthlyId) {
        if (selectedMonthlyId.isBlank()) weeklyGoals
        else weeklyGoals.filter { it.monthlyGoalId == selectedMonthlyId || it.monthlyGoalId.isBlank() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    existing == null && planningScope == "COMMON" -> "Add Common Task"
                    existing != null && planningScope == "COMMON" -> "Edit Common Task"
                    existing == null -> "Add Daily Task"
                    else -> "Edit Daily Task"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing == null && canCreateCommon) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = planningScope == "PERSONAL",
                            onClick = { planningScope = "PERSONAL" },
                            label = { Text("Personal Task") }
                        )
                        FilterChip(
                            selected = planningScope == "COMMON",
                            onClick = { planningScope = "COMMON"; privateOnly = false },
                            label = { Text("🤝 Common Task") }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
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

                Text("Task Type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isDateRangeMode,
                        onClick = { isDateRangeMode = false },
                        label = { Text("Single Day") },
                        modifier = Modifier.testTag("task_type_single")
                    )
                    FilterChip(
                        selected = isDateRangeMode,
                        onClick = {
                            isDateRangeMode = true
                            if (startDate.isBlank()) startDate = recordDate
                            if (deadlineDate.isBlank() || deadlineDate <= startDate) {
                                deadlineDate = GoalPlanningEngine.addDaysIso(startDate.ifBlank { recordDate }, 4)
                            }
                        },
                        label = { Text("Date Range (Single Task)") },
                        modifier = Modifier.testTag("task_type_range")
                    )
                }

                if (!isDateRangeMode) {
                    OutlinedTextField(
                        value = recordDate,
                        onValueChange = { recordDate = it },
                        label = { Text("Task Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val today = DateTimeUtils.todayDate()
                        FilterChip(selected = recordDate == today, onClick = { recordDate = today }, label = { Text("Today") })
                        val tmrw = GoalPlanningEngine.addDaysIso(today, 1)
                        FilterChip(selected = recordDate == tmrw, onClick = { recordDate = tmrw }, label = { Text("Tomorrow") })
                        val nextWk = GoalPlanningEngine.addDaysIso(today, 7)
                        FilterChip(selected = recordDate == nextWk, onClick = { recordDate = nextWk }, label = { Text("+7 Days") })
                    }
                    OutlinedTextField(
                        value = deadlineDate,
                        onValueChange = { deadlineDate = it },
                        label = { Text("Optional Deadline (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = startDate,
                            onValueChange = {
                                startDate = it
                                if (GoalPlanningEngine.isValidIsoDate(it.trim())) recordDate = it.trim()
                            },
                            label = { Text("Start Date *") },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("task_start_date_input")
                        )
                        OutlinedTextField(
                            value = deadlineDate,
                            onValueChange = { deadlineDate = it },
                            label = { Text("Due Date *") },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("task_deadline_date_input")
                        )
                    }
                    Text(
                        text = "One task appears across every date from Start to Due. Completing it once completes the entire task.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                ManualTime12HourStringField(
                    label = "Due Time (12-Hour)",
                    value = dueTime,
                    defaultHour24 = 18,
                    defaultMinute = 0,
                    onValueChange = { dueTime = it },
                    testTagPrefix = "task_due"
                )

                Text("Priority", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p.name,
                            onClick = { priority = p.name },
                            label = { Text(p.labelEn) }
                        )
                    }
                }

                HorizontalDivider()
                Text(
                    text = "Goal Linking (Optional — keep Independent if standalone)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                // Parent Monthly Goal Selector
                Column {
                    val monthlyName = monthlyGoals.firstOrNull { it.id == selectedMonthlyId }?.title
                        ?: "Independent (No Monthly Goal)"
                    OutlinedButton(
                        onClick = { showMonthlyMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Monthly: $monthlyName", maxLines = 1)
                    }
                    DropdownMenu(expanded = showMonthlyMenu, onDismissRequest = { showMonthlyMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Independent (No Monthly Goal)") },
                            onClick = {
                                selectedMonthlyId = ""
                                showMonthlyMenu = false
                            }
                        )
                        monthlyGoals.forEach { mg ->
                            DropdownMenuItem(
                                text = { Text("${GoalCategory.fromRaw(mg.category).emoji} ${mg.title}") },
                                onClick = {
                                    selectedMonthlyId = mg.id
                                    if (selectedWeeklyId.isNotBlank()) {
                                        val w = weeklyGoals.firstOrNull { it.id == selectedWeeklyId }
                                        if (w != null && w.monthlyGoalId.isNotBlank() && w.monthlyGoalId != mg.id) {
                                            selectedWeeklyId = ""
                                        }
                                    }
                                    showMonthlyMenu = false
                                }
                            )
                        }
                    }
                }

                // Parent Weekly Goal Selector
                Column {
                    val weeklyObj = weeklyGoals.firstOrNull { it.id == selectedWeeklyId }
                    val weeklyName = if (weeklyObj != null) {
                        "W${weeklyObj.weekIndex}: ${weeklyObj.title}"
                    } else "None (Not linked to a Weekly Goal)"
                    OutlinedButton(
                        onClick = { showWeeklyMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Weekly: $weeklyName", maxLines = 1)
                    }
                    DropdownMenu(expanded = showWeeklyMenu, onDismissRequest = { showWeeklyMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("None (Not linked to a Weekly Goal)") },
                            onClick = {
                                selectedWeeklyId = ""
                                showWeeklyMenu = false
                            }
                        )
                        availableWeeklyGoals.forEach { wg ->
                            DropdownMenuItem(
                                text = { Text("Week ${wg.weekIndex} (${GoalPlanningEngine.shortDateDisplay(wg.weekStartDate)}): ${wg.title}") },
                                onClick = {
                                    selectedWeeklyId = wg.id
                                    if (wg.monthlyGoalId.isNotBlank()) {
                                        selectedMonthlyId = wg.monthlyGoalId
                                    }
                                    showWeeklyMenu = false
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Task Reminder", style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
                if (planningScope == "PERSONAL") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Keep Strictly Private", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Never show this task on Friend's view", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = privateOnly, onCheckedChange = { privateOnly = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val safeRecord = if (GoalPlanningEngine.isValidIsoDate(recordDate.trim())) recordDate.trim() else defaultDate
                        val safeStart = if (GoalPlanningEngine.isValidIsoDate(startDate.trim())) startDate.trim() else ""
                        val safeDeadline = if (GoalPlanningEngine.isValidIsoDate(deadlineDate.trim())) deadlineDate.trim() else ""
                        onSave(
                            TaskEditorPayload(
                                title = title.trim(),
                                description = description.trim(),
                                category = category,
                                recordDate = safeRecord,
                                startDate = safeStart,
                                deadlineDate = safeDeadline,
                                dueTime = dueTime.ifBlank { "06:00 PM" },
                                priority = priority,
                                reminderEnabled = reminderEnabled,
                                monthlyGoalId = selectedMonthlyId,
                                weeklyGoalId = selectedWeeklyId,
                                planningScope = planningScope,
                                privateOnly = if (planningScope == "COMMON") false else privateOnly
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("task_save_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun OverdueCarryForwardDialog(
    task: TaskItem,
    linkedScheduleCount: Int,
    onDismiss: () -> Unit,
    onMoveToDate: (targetDate: String, reason: String, alsoUpdateLinkedSchedules: Boolean) -> Unit
) {
    val today = DateTimeUtils.todayDate()
    val tomorrow = GoalPlanningEngine.addDaysIso(today, 1)
    val nextWeek = GoalPlanningEngine.addDaysIso(today, 7)
    var showCustomDate by remember { mutableStateOf(false) }
    var customDate by remember { mutableStateOf(tomorrow) }
    var updateLinkedSchedules by remember { mutableStateOf(linkedScheduleCount > 0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reschedule / Carry Forward", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Scheduled: ${task.recordDate}" +
                                (if (task.originalRecordDate.isNotBlank() && task.originalRecordDate != task.recordDate)
                                    " • Original: ${task.originalRecordDate}" else "") +
                                (if (task.deadlineDate.isNotBlank()) " • Deadline: ${task.deadlineDate}" else ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (linkedScheduleCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = updateLinkedSchedules,
                            onCheckedChange = { updateLinkedSchedules = it }
                        )
                        Text(
                            text = "Also update $linkedScheduleCount linked Daily Schedule item(s)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Button(
                    onClick = { onMoveToDate(today, "Moved to Today", updateLinkedSchedules) },
                    modifier = Modifier.fillMaxWidth().testTag("cf_move_today")
                ) {
                    Text("Move to Today ($today)")
                }
                Button(
                    onClick = { onMoveToDate(tomorrow, "Moved to Tomorrow", updateLinkedSchedules) },
                    modifier = Modifier.fillMaxWidth().testTag("cf_move_tomorrow")
                ) {
                    Text("1. Move to Tomorrow ($tomorrow)")
                }
                OutlinedButton(
                    onClick = { showCustomDate = !showCustomDate },
                    modifier = Modifier.fillMaxWidth().testTag("cf_select_another_date")
                ) {
                    Text("2. Select Another Date")
                }
                if (showCustomDate) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customDate,
                            onValueChange = { customDate = it },
                            label = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (GoalPlanningEngine.isValidIsoDate(customDate.trim())) {
                                    onMoveToDate(customDate.trim(), "Manual Date", updateLinkedSchedules)
                                }
                            }
                        ) { Text("Move") }
                    }
                }
                OutlinedButton(
                    onClick = { onMoveToDate(nextWeek, "Moved to Next Week", updateLinkedSchedules) },
                    modifier = Modifier.fillMaxWidth().testTag("cf_move_next_week")
                ) {
                    Text("3. Move to Next Week ($nextWeek)")
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().testTag("cf_keep_overdue")
                ) {
                    Text("4. Keep in Overdue Tasks")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("5. Cancel") }
        }
    )
}

@Composable
fun TaskHistoryDialog(
    task: TaskItem,
    parentMonthlyTitle: String?,
    parentWeeklyTitle: String?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.History, contentDescription = null) },
        title = { Text("Task History", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Current Scheduled Date: ${task.recordDate}", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Original Date: ${task.originalRecordDate.ifBlank { task.recordDate }}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (task.deadlineDate.isNotBlank()) {
                    Text("Original Deadline: ${task.deadlineDate}", style = MaterialTheme.typography.bodySmall)
                }
                if (task.completedDate.isNotBlank()) {
                    Text("Completed On: ${task.completedDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (!parentMonthlyTitle.isNullOrBlank()) {
                    Text("Monthly Goal: $parentMonthlyTitle", style = MaterialTheme.typography.bodySmall)
                }
                if (!parentWeeklyTitle.isNullOrBlank()) {
                    Text("Weekly Goal: $parentWeeklyTitle", style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
                Text(
                    text = "Carry-Forward Log (${task.carryForwardCount} move(s))",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                if (task.carryForwardHistory.isEmpty()) {
                    Text(
                        text = "No date changes recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    task.carryForwardHistory.forEach { entry ->
                        Text("• $entry", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun UpgradedScheduleEditorDialog(
    existing: DailySchedule?,
    availableTasks: List<TaskItem>,
    defaultDate: String = DateTimeUtils.todayDate(),
    defaultScope: String = "PERSONAL",
    canCreateCommon: Boolean = false,
    initialHabitKind: HabitKind = HabitKind.ROUTINE,
    onDismiss: () -> Unit,
    onSave: (ScheduleEditorPayload) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(existing?.category?.ifBlank { GoalCategory.OTHER.name } ?: GoalCategory.OTHER.name) }
    var priority by remember { mutableStateOf(existing?.priority?.ifBlank { TaskPriority.MEDIUM.name } ?: TaskPriority.MEDIUM.name) }
    var habitKind by remember { mutableStateOf(initialHabitKind) }
    var recordDate by remember { mutableStateOf(existing?.recordDate?.ifBlank { defaultDate } ?: defaultDate) }
    var startTime by remember { mutableStateOf(DateTimeUtils.formatTo12Hour(existing?.startTime ?: "07:00 AM")) }
    var endTime by remember { mutableStateOf(DateTimeUtils.formatTo12Hour(existing?.endTime ?: "08:00 AM")) }
    var repeatDays by remember {
        mutableStateOf(
            existing?.repeatDays?.toSet() ?: emptySet()
        )
    }
    var reminder by remember { mutableStateOf(existing?.reminderEnabled ?: true) }
    var planningScope by remember { mutableStateOf(existing?.planningScope?.ifBlank { defaultScope } ?: defaultScope) }
    var privateOnly by remember { mutableStateOf(existing?.privateOnly ?: false) }
    var linkedTaskId by remember { mutableStateOf(existing?.linkedTaskId ?: "") }
    var linkedTaskTitle by remember { mutableStateOf(existing?.linkedTaskTitle ?: "") }
    var active by remember { mutableStateOf(true) }
    var effectiveMode by remember { mutableStateOf(RoutineChangeEffectiveMode.FROM_TODAY) }
    var customEffectiveDate by remember { mutableStateOf(defaultDate) }
    var showTaskPicker by remember { mutableStateOf(false) }
    var pendingCommonChangeConfirm by remember { mutableStateOf<ScheduleEditorPayload?>(null) }

    val linkableTasks = remember(availableTasks) {
        availableTasks.filter { it.status != "SKIPPED" }.sortedBy { it.status == "COMPLETED" }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    existing == null && planningScope == "COMMON" -> "Add Common Activity"
                    existing != null && planningScope == "COMMON" -> "Edit Common Activity"
                    existing == null -> "Add Schedule Activity"
                    else -> "Edit Schedule Activity"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing == null && canCreateCommon) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = planningScope == "PERSONAL",
                            onClick = { planningScope = "PERSONAL" },
                            label = { Text("My Schedule") }
                        )
                        FilterChip(
                            selected = planningScope == "COMMON",
                            onClick = { planningScope = "COMMON"; privateOnly = false },
                            label = { Text("🤝 Common Schedule") }
                        )
                    }
                }

                // Link Existing To-Do Task (NO duplicate task created!)
                if (planningScope == "PERSONAL") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Link Existing To-Do Task (Optional)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (linkedTaskId.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "🔗 ${linkedTaskTitle.ifBlank { "Linked Task" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { linkedTaskId = ""; linkedTaskTitle = "" }) {
                                        Icon(Icons.Default.LinkOff, contentDescription = "Unlink task", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("Unlink")
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { showTaskPicker = true },
                                    modifier = Modifier.fillMaxWidth().testTag("schedule_link_task_button")
                                ) {
                                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Link Existing To-Do Task")
                                }
                            }
                            DropdownMenu(expanded = showTaskPicker, onDismissRequest = { showTaskPicker = false }) {
                                if (linkableTasks.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No existing To-Do tasks available") },
                                        onClick = { showTaskPicker = false }
                                    )
                                } else {
                                    linkableTasks.take(25).forEach { t ->
                                        DropdownMenuItem(
                                            text = { Text("${t.title} (${t.recordDate})") },
                                            onClick = {
                                                linkedTaskId = t.id
                                                linkedTaskTitle = t.title
                                                if (title.isBlank()) title = t.title
                                                if (description.isBlank() && t.description.isNotBlank()) description = t.description
                                                showTaskPicker = false
                                            }
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Linking connects this time slot without creating a duplicate task.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Activity / Habit Type: Regular Routine | Build Good Habit | Quit Bad Habit
                // Activity Type: Strictly 2 options — Routine (with time) | Habit (NO time)
                val isHabitSelected = habitKind != HabitKind.ROUTINE
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Type",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !isHabitSelected,
                                onClick = {
                                    habitKind = HabitKind.ROUTINE
                                },
                                label = { Text("Routine") },
                                modifier = Modifier.testTag("habit_kind_ROUTINE")
                            )
                            FilterChip(
                                selected = isHabitSelected,
                                onClick = {
                                    habitKind = HabitKind.fromTitleHeuristic(title).let {
                                        if (it == HabitKind.QUIT) HabitKind.QUIT else HabitKind.BUILD
                                    }
                                    if (repeatDays.isEmpty()) {
                                        repeatDays = setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)
                                    }
                                },
                                label = { Text("Habit") },
                                modifier = Modifier.testTag("habit_kind_HABIT")
                            )
                        }
                        Text(
                            text = if (isHabitSelected) {
                                "No time slot — appears at the bottom of Schedule under HABITS with date-wise ✓ / ✕."
                            } else {
                                "Regular timed routine (Start Time & End Time)."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isHabitSelected) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("No Fast Food", "No Anger", "Drink Water", "Read 10 Pages").forEach { preset ->
                                    FilterChip(
                                        selected = title == preset,
                                        onClick = {
                                            title = preset
                                            habitKind = HabitKind.fromTitleHeuristic(preset).let {
                                                if (it == HabitKind.QUIT) HabitKind.QUIT else HabitKind.BUILD
                                            }
                                        },
                                        label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (isHabitSelected) {
                            habitKind = HabitKind.fromTitleHeuristic(it).let { h ->
                                if (h == HabitKind.QUIT) HabitKind.QUIT else HabitKind.BUILD
                            }
                        }
                    },
                    label = {
                        Text(
                            if (isHabitSelected) "Habit Name * (e.g. No Fast Food, Read 10 Pages)"
                            else "Routine / Activity Name *"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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
                Text("Priority", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p.name,
                            onClick = { priority = p.name },
                            label = { Text(p.labelEn) }
                        )
                    }
                }
                OutlinedTextField(
                    value = recordDate,
                    onValueChange = { recordDate = it },
                    label = { Text("Start Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isHabitSelected) {
                    ManualTime12HourStringField(
                        label = "Start Time (12-Hour)",
                        value = startTime,
                        defaultHour24 = 7,
                        defaultMinute = 0,
                        onValueChange = { startTime = it },
                        testTagPrefix = "sched_start"
                    )
                    ManualTime12HourStringField(
                        label = "End Time (12-Hour)",
                        value = endTime,
                        defaultHour24 = 8,
                        defaultMinute = 0,
                        onValueChange = { endTime = it },
                        testTagPrefix = "sched_end"
                    )
                }
                Text("Repeat Weekly Days (optional — empty = specific date only)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                RepeatDaysSelector(
                    selectedDays = repeatDays,
                    onToggleDay = { d -> repeatDays = if (d in repeatDays) repeatDays - d else repeatDays + d }
                )
                if (!isHabitSelected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(if (planningScope == "COMMON") "Shared Reminder" else "Notification Reminder", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(checked = reminder, onCheckedChange = { reminder = it })
                    }
                }
                if (planningScope == "PERSONAL") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Keep Strictly Private", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Hide this activity from Friend's view", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = privateOnly, onCheckedChange = { privateOnly = it })
                    }
                }
                if (existing != null) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Active Routine", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Disable temporarily without losing history", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = active,
                            onCheckedChange = { active = it },
                            modifier = Modifier.testTag("schedule_active_switch")
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PlannerPastels.peachBg(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Routine Change History",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = PlannerPastels.peachAccent()
                            )
                            Text(
                                text = "Previous completion records are never overwritten. Choose when this change takes effect:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            RoutineChangeEffectiveMode.entries.forEach { modeOption ->
                                FilterChip(
                                    selected = effectiveMode == modeOption,
                                    onClick = { effectiveMode = modeOption },
                                    label = { Text(modeOption.labelEn, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.fillMaxWidth().testTag("routine_eff_${modeOption.name}")
                                )
                            }
                            if (effectiveMode == RoutineChangeEffectiveMode.FROM_SELECTED_DATE) {
                                OutlinedTextField(
                                    value = customEffectiveDate,
                                    onValueChange = { customEffectiveDate = it },
                                    label = { Text("Effective From (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val safeDate = if (GoalPlanningEngine.isValidIsoDate(recordDate.trim())) recordDate.trim() else defaultDate
                        val safeStart = startTime.ifBlank { "07:00 AM" }
                        val safeEnd = endTime.ifBlank { "08:00 AM" }
                        val safeEffective = if (GoalPlanningEngine.isValidIsoDate(customEffectiveDate.trim())) {
                            customEffectiveDate.trim()
                        } else DateTimeUtils.todayDate()
                        val finalHabitKind = if (habitKind != HabitKind.ROUTINE) {
                            HabitKind.fromTitleHeuristic(title.trim()).let {
                                if (it == HabitKind.QUIT) HabitKind.QUIT else HabitKind.BUILD
                            }
                        } else HabitKind.ROUTINE
                        val payload = ScheduleEditorPayload(
                            title = title.trim(),
                            description = description.trim(),
                            recordDate = safeDate,
                            startTime = safeStart,
                            endTime = safeEnd,
                            repeatDays = repeatDays.sorted(),
                            reminderEnabled = if (finalHabitKind != HabitKind.ROUTINE) false else reminder,
                            linkedTaskId = linkedTaskId,
                            linkedTaskTitle = linkedTaskTitle,
                            category = category,
                            priority = priority,
                            planningScope = planningScope,
                            privateOnly = if (planningScope == "COMMON") false else privateOnly,
                            active = active,
                            effectiveMode = effectiveMode,
                            customEffectiveDate = safeEffective,
                            habitKind = finalHabitKind
                        )
                        val isMajorCommonChange = existing != null &&
                            existing.planningScope == "COMMON" &&
                            (existing.recordDate != safeDate ||
                                DateTimeUtils.formatTo12Hour(existing.startTime) != safeStart ||
                                DateTimeUtils.formatTo12Hour(existing.endTime) != safeEnd)
                        if (isMajorCommonChange) {
                            pendingCommonChangeConfirm = payload.copy(
                                notifyChangeReason = "updated \"${title.trim()}\" to $safeDate ($safeStart–$safeEnd)"
                            )
                        } else {
                            val minorReason = if (existing != null && existing.planningScope == "COMMON") {
                                "updated \"${title.trim()}\""
                            } else null
                            onSave(payload.copy(notifyChangeReason = minorReason))
                        }
                    }
                },
                modifier = Modifier.testTag("schedule_save_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    pendingCommonChangeConfirm?.let { confirmedPayload ->
        AlertDialog(
            onDismissRequest = { pendingCommonChangeConfirm = null },
            title = { Text("Update Common Schedule Timing?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "You changed the date or time of '${confirmedPayload.title}' to ${confirmedPayload.recordDate} (${confirmedPayload.startTime}–${confirmedPayload.endTime}). This updates the Common Schedule for both users and notifies your friend. Personal schedules are never modified."
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSave(confirmedPayload)
                    pendingCommonChangeConfirm = null
                }) { Text("Confirm & Notify") }
            },
            dismissButton = {
                TextButton(onClick = { pendingCommonChangeConfirm = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun PlanningSettingsDialog(
    settings: GoalPlanningSettings,
    onDismiss: () -> Unit,
    onSave: (GoalPlanningSettings) -> Unit
) {
    var autoCarry by remember(settings) { mutableStateOf(settings.autoCarryForwardEnabled) }
    var autoCompleteLinked by remember(settings) { mutableStateOf(settings.autoCompleteTaskFromSchedule) }
    var taskRem by remember(settings) { mutableStateOf(settings.taskRemindersEnabled) }
    var schedRem by remember(settings) { mutableStateOf(settings.scheduleRemindersEnabled) }
    var goalRem by remember(settings) { mutableStateOf(settings.goalDeadlineRemindersEnabled) }
    var overdueRem by remember(settings) { mutableStateOf(settings.overdueAlertsEnabled) }
    var dailyPlanRem by remember(settings) { mutableStateOf(settings.dailyPlanningReminderEnabled) }
    var dailyPlanHour by remember(settings) { mutableIntStateOf(settings.dailyPlanningReminderHour) }
    var dailyPlanMin by remember(settings) { mutableIntStateOf(settings.dailyPlanningReminderMinute) }
    var friendAlerts by remember(settings) { mutableStateOf(settings.friendActivityAlertsEnabled) }
    var commonSchedAlerts by remember(settings) { mutableStateOf(settings.commonScheduleAlertsEnabled) }
    var commonTaskAlerts by remember(settings) { mutableStateOf(settings.commonTaskAlertsEnabled) }
    var weeklySummary by remember(settings) { mutableStateOf(settings.weeklyProgressSummaryEnabled) }
    var weekStartDay by remember(settings) { mutableIntStateOf(settings.weekStartDay.coerceIn(1, 7)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Planning & Shared Alerts", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlanningSettingToggleRow(
                    title = "Automatically move unfinished tasks to the next day",
                    subtitle = "Moves overdue pending personal tasks to today while keeping original date, deadline, and history.",
                    checked = autoCarry,
                    onCheckedChange = { autoCarry = it }
                )
                PlanningSettingToggleRow(
                    title = "Auto-complete linked To-Do task from Daily Schedule",
                    subtitle = "Optional: When a linked personal schedule slot is marked Completed, mark its To-Do task Completed too.",
                    checked = autoCompleteLinked,
                    onCheckedChange = { autoCompleteLinked = it }
                )
                HorizontalDivider()
                Text("Week Start Day", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Weekly schedule & calendar will start on ${GoalPlanningEngine.weekStartDayLabel(weekStartDay)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(7 to "Sun", 1 to "Mon", 6 to "Sat", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri").forEach { (dayNum, lbl) ->
                        FilterChip(
                            selected = weekStartDay == dayNum,
                            onClick = { weekStartDay = dayNum },
                            label = { Text(lbl) },
                            modifier = Modifier.testTag("week_start_day_$dayNum")
                        )
                    }
                }
                HorizontalDivider()
                Text("My Personal Reminders (Local Only)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                PlanningSettingToggleRow("My Schedule reminders", "Notify at my personal schedule start times", schedRem) { schedRem = it }
                PlanningSettingToggleRow("My Task reminders", "Notify at my task due times", taskRem) { taskRem = it }
                PlanningSettingToggleRow("Goal deadline alerts", "Notify on Monthly & Weekly target deadlines", goalRem) { goalRem = it }
                PlanningSettingToggleRow("Overdue task alerts", "Notify when overdue tasks need attention", overdueRem) { overdueRem = it }
                PlanningSettingToggleRow(
                    title = "Daily planning reminder",
                    subtitle = "Daily check-in at ${DateTimeUtils.formatHourMinute(dailyPlanHour, dailyPlanMin)}",
                    checked = dailyPlanRem,
                    onCheckedChange = { dailyPlanRem = it }
                )
                if (dailyPlanRem) {
                    val timeStr = DateTimeUtils.formatHourMinute(dailyPlanHour, dailyPlanMin)
                    ManualTime12HourStringField(
                        label = "Daily Planning Reminder Time",
                        value = timeStr,
                        defaultHour24 = dailyPlanHour,
                        defaultMinute = dailyPlanMin,
                        onValueChange = { updated ->
                            val mins = DateTimeUtils.parseTimeMinutes(updated)
                            if (mins != null) {
                                dailyPlanHour = mins / 60
                                dailyPlanMin = mins % 60
                            }
                        },
                        testTagPrefix = "daily_plan_rem"
                    )
                }
                HorizontalDivider()
                Text("Friend & Common Alerts (Per-User)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                PlanningSettingToggleRow("Common Schedule reminders & updates", "Notify on upcoming common activities & timing edits", commonSchedAlerts) { commonSchedAlerts = it }
                PlanningSettingToggleRow("Common Task & Goal alerts", "Notify when new common tasks or goals are added", commonTaskAlerts) { commonTaskAlerts = it }
                PlanningSettingToggleRow("Friend's shared activity alerts", "Optional alerts when your friend shares updates", friendAlerts) { friendAlerts = it }
                PlanningSettingToggleRow("Weekly shared progress summary", "Weekly summary of personal & common completion", weeklySummary) { weeklySummary = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        settings.copy(
                            autoCarryForwardEnabled = autoCarry,
                            autoCompleteTaskFromSchedule = autoCompleteLinked,
                            taskRemindersEnabled = taskRem,
                            scheduleRemindersEnabled = schedRem,
                            goalDeadlineRemindersEnabled = goalRem,
                            overdueAlertsEnabled = overdueRem,
                            dailyPlanningReminderEnabled = dailyPlanRem,
                            dailyPlanningReminderHour = dailyPlanHour,
                            dailyPlanningReminderMinute = dailyPlanMin,
                            friendActivityAlertsEnabled = friendAlerts,
                            commonScheduleAlertsEnabled = commonSchedAlerts,
                            commonTaskAlertsEnabled = commonTaskAlerts,
                            weeklyProgressSummaryEnabled = weeklySummary,
                            weekStartDay = weekStartDay
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("planning_settings_save")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PlanningSettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
