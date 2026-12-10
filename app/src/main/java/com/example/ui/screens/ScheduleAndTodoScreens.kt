package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.model.DailySchedule
import com.example.data.model.ScheduleStatus
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ManualTime12HourStringField
import com.example.ui.components.RepeatDaysSelector
import com.example.ui.components.RequirementSideBadge
import com.example.ui.i18n.LocalAppStrings
import com.example.util.DateTimeUtils
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel

@Composable
fun DailyScheduleScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    var selectedDay by remember { mutableIntStateOf(DateTimeUtils.currentDayOfWeekOneToSeven()) }
    var showWeeklyAll by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<DailySchedule?>(null) }

    val today = DateTimeUtils.todayDate()
    val filtered = remember(uiState.schedules, selectedDay, showWeeklyAll) {
        if (showWeeklyAll) uiState.schedules
        else uiState.schedules.filter { item ->
            (selectedDay == DateTimeUtils.currentDayOfWeekOneToSeven() && item.recordDate == today) ||
                item.repeatDays.contains(selectedDay.toLong())
        }
    }
    val completedCount = filtered.count { it.status == "COMPLETED" }
    val completionPct = if (filtered.isNotEmpty()) completedCount.toFloat() / filtered.size else 0f

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = strings.dailySchedule,
                subtitle = "$completedCount / ${filtered.size} completed",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showDialog = true },
                modifier = Modifier.testTag("schedule_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add schedule activity")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Completion Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Timetable Progress",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "$completedCount completed • ${filtered.count { it.status == "PENDING" }} pending • ${filtered.count { it.status == "SKIPPED" }} skipped",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        CircularProgressRing(progress = completionPct, size = 66.dp, strokeWidth = 7.dp)
                    }
                }
            }

            // Personalized Height/Weight Daily Exercise & Steps Requirement Card (BMI kept inside Profile)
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
                                    recordDate = today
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

            // Day of week selector + All Weekly toggle
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showWeeklyAll,
                            onClick = { showWeeklyAll = false },
                            label = { Text("By Day") }
                        )
                        FilterChip(
                            selected = showWeeklyAll,
                            onClick = { showWeeklyAll = true },
                            label = { Text("Full Weekly Schedule") }
                        )
                    }
                    if (!showWeeklyAll) {
                        val days = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            days.forEach { (num, lbl) ->
                                val active = selectedDay == num
                                Surface(
                                    onClick = { selectedDay = num },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Schedule,
                        title = "No activities scheduled",
                        subtitle = "Tap + to build your daily timetable with times, repeat days, and reminders."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val isOverdue = item.status == "PENDING" && DateTimeUtils.isTimePassedToday(item.recordDate, item.endTime)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = if (isOverdue) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${DateTimeUtils.formatTo12Hour(item.startTime)} – ${DateTimeUtils.formatTo12Hour(item.endTime)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (isOverdue) {
                                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.errorContainer) {
                                                Text(
                                                    text = strings.overdue,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = if (item.status == "COMPLETED") TextDecoration.LineThrough else null
                                    )
                                    if (item.description.isNotBlank()) {
                                        Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row {
                                    IconButton(onClick = { editing = item; showDialog = true }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit activity")
                                    }
                                    IconButton(onClick = { viewModel.deleteSchedule(item.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete activity", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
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
                                                recordDate = item.recordDate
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
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showDialog) {
        ScheduleEditorDialog(
            existing = editing,
            onDismiss = { showDialog = false },
            onSave = { title, desc, start, end, repeatDays, reminder ->
                viewModel.saveSchedule(
                    existingId = editing?.id,
                    title = title,
                    description = desc,
                    startTime = start,
                    endTime = end,
                    status = editing?.status ?: "PENDING",
                    repeatDays = repeatDays,
                    reminderEnabled = reminder,
                    recordDate = editing?.recordDate ?: DateTimeUtils.todayDate()
                )
                showDialog = false
            }
        )
    }
}

@Composable
private fun ScheduleEditorDialog(
    existing: DailySchedule?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, List<Long>, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var startTime by remember { mutableStateOf(DateTimeUtils.formatTo12Hour(existing?.startTime ?: "07:00 AM")) }
    var endTime by remember { mutableStateOf(DateTimeUtils.formatTo12Hour(existing?.endTime ?: "08:00 AM")) }
    var repeatDays by remember { mutableStateOf(existing?.repeatDays?.toSet() ?: setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)) }
    var reminder by remember { mutableStateOf(existing?.reminderEnabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Schedule Activity" else "Edit Activity") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Activity Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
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
                Text("Repeat Days", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                RepeatDaysSelector(
                    selectedDays = repeatDays,
                    onToggleDay = { d -> repeatDays = if (d in repeatDays) repeatDays - d else repeatDays + d }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Notification Reminder", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = reminder, onCheckedChange = { reminder = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            title,
                            description,
                            startTime.ifBlank { "07:00 AM" },
                            endTime.ifBlank { "08:00 AM" },
                            repeatDays.sorted(),
                            reminder
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// --- TO-DO LIST SCREEN ---

@Composable
fun TodoListScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var statusFilter by remember { mutableStateOf("ALL") }
    var scopeFilter by remember { mutableStateOf("DAILY") } // DAILY or WEEKLY
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TaskItem?>(null) }

    val today = DateTimeUtils.todayDate()
    val weekStart = DateTimeUtils.daysAgoDate(6)

    val scopedTasks = remember(uiState.tasks, scopeFilter) {
        if (scopeFilter == "DAILY") uiState.tasks.filter { it.recordDate == today }
        else uiState.tasks.filter { it.recordDate >= weekStart }
    }

    fun effectiveStatus(t: TaskItem): String {
        if (t.status == "COMPLETED") return "COMPLETED"
        if (t.status == "MISSED") return "MISSED"
        if (t.dueTime.isNotBlank() && DateTimeUtils.isTimePassedToday(t.recordDate, t.dueTime)) return "MISSED"
        if (t.recordDate < today) return "MISSED"
        return "PENDING"
    }

    val displayed = scopedTasks.filter {
        statusFilter == "ALL" || effectiveStatus(it) == statusFilter
    }
    val completedCount = scopedTasks.count { it.status == "COMPLETED" }
    val completionPct = if (scopedTasks.isNotEmpty()) completedCount.toFloat() / scopedTasks.size else 0f

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = strings.todoList,
                subtitle = "${(completionPct * 100).toInt()}% completed",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showDialog = true },
                modifier = Modifier.testTag("todo_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add task")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Task Completion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${(completionPct * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        LinearProgressIndicator(
                            progress = { completionPct },
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50))
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = scopeFilter == "DAILY", onClick = { scopeFilter = "DAILY" }, label = { Text("Today") })
                            FilterChip(selected = scopeFilter == "WEEKLY", onClick = { scopeFilter = "WEEKLY" }, label = { Text("7-Day History") })
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL" to "All", "PENDING" to "Pending", "COMPLETED" to "Done", "MISSED" to "Missed").forEach { (key, lbl) ->
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { statusFilter = key },
                            label = { Text(lbl) }
                        )
                    }
                }
            }

            if (displayed.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Checklist,
                        title = "No tasks in this view",
                        subtitle = "Tap + to add tasks with High, Medium, or Low priority."
                    )
                }
            } else {
                items(displayed, key = { it.id }) { task ->
                    val effStatus = effectiveStatus(task)
                    val priorityColor = when (task.priority) {
                        "HIGH" -> Color(0xFFDC2626)
                        "LOW" -> Color(0xFF059669)
                        else -> Color(0xFFD97706)
                    }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val nextStatus = if (task.status == "COMPLETED") "PENDING" else "COMPLETED"
                                    viewModel.saveTask(
                                        existingId = task.id,
                                        title = task.title,
                                        description = task.description,
                                        dueTime = task.dueTime,
                                        priority = task.priority,
                                        status = nextStatus,
                                        recordDate = task.recordDate
                                    )
                                }
                            ) {
                                Icon(
                                    imageVector = if (task.status == "COMPLETED") Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = "Toggle complete",
                                    tint = if (task.status == "COMPLETED") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = RoundedCornerShape(50), color = priorityColor.copy(alpha = 0.14f)) {
                                        Text(
                                            text = task.priority,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = priorityColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (effStatus == "MISSED") {
                                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.errorContainer) {
                                            Text(
                                                text = "MISSED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (task.dueTime.isNotBlank()) {
                                        Text("${task.recordDate} • ${DateTimeUtils.formatTo12Hour(task.dueTime)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (task.status == "COMPLETED") TextDecoration.LineThrough else null
                                )
                                if (task.description.isNotBlank()) {
                                    Text(task.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { editing = task; showDialog = true }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit task")
                            }
                            IconButton(onClick = { viewModel.deleteTask(task.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete task", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showDialog) {
        TaskEditorDialog(
            existing = editing,
            onDismiss = { showDialog = false },
            onSave = { title, desc, date, time, priority ->
                viewModel.saveTask(
                    existingId = editing?.id,
                    title = title,
                    description = desc,
                    dueTime = time,
                    priority = priority,
                    status = editing?.status ?: TaskStatus.PENDING.name,
                    recordDate = date
                )
                showDialog = false
            }
        )
    }
}

@Composable
private fun TaskEditorDialog(
    existing: TaskItem?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var recordDate by remember { mutableStateOf(existing?.recordDate ?: DateTimeUtils.todayDate()) }
    var dueTime by remember { mutableStateOf(DateTimeUtils.formatTo12Hour(existing?.dueTime ?: "06:00 PM")) }
    var priority by remember { mutableStateOf(existing?.priority ?: TaskPriority.MEDIUM.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Task" else "Edit Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = recordDate, onValueChange = { recordDate = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank()) {
                    val safeDate = if (recordDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) recordDate else DateTimeUtils.todayDate()
                    onSave(title, description, safeDate, dueTime.ifBlank { "06:00 PM" }, priority)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
