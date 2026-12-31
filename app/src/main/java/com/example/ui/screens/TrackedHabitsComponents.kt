package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.GoalPlanningPrefs
import com.example.data.local.HabitKind
import com.example.data.local.TrackedHabit
import com.example.ui.components.ManualTime12HourStringField
import com.example.util.DateTimeUtils

private val quickHabitPresets = listOf(
    "No Fast Food" to HabitKind.QUIT,
    "No Anger" to HabitKind.QUIT,
    "Drink Water" to HabitKind.BUILD,
    "Read 10 Pages" to HabitKind.BUILD
)

/**
 * Dialog for adding or editing a Habit (no time) or adding a Routine (with Start/End time).
 * Shows strictly 2 options when adding: Routine | Habit.
 */
@Composable
fun TrackedHabitEditorDialog(
    existing: TrackedHabit?,
    isHindi: Boolean = false,
    allowRoutineCreation: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (title: String, kind: HabitKind, active: Boolean) -> Unit,
    onSaveRoutine: ((title: String, startTime: String, endTime: String) -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val canPickRoutine = existing == null && allowRoutineCreation && onSaveRoutine != null
    var isRoutineMode by remember(existing?.id, canPickRoutine) { mutableStateOf(false) }
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var startTime by remember(existing?.id) { mutableStateOf("04:00 AM") }
    var endTime by remember(existing?.id) { mutableStateOf("05:00 AM") }
    var active by remember(existing?.id) { mutableStateOf(existing?.active ?: true) }
    var showError by remember { mutableStateOf(false) }

    val resolvedHabitKind = remember(title, existing?.kind) {
        if (title.isNotBlank()) {
            HabitKind.fromTitleHeuristic(title).let {
                if (it == HabitKind.QUIT) HabitKind.QUIT else HabitKind.BUILD
            }
        } else {
            existing?.kind?.takeIf { it != HabitKind.ROUTINE } ?: HabitKind.BUILD
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    existing != null && isHindi -> "आदत संपादित करें"
                    existing != null -> "Edit Habit"
                    isRoutineMode && isHindi -> "नया Routine जोड़ें"
                    isRoutineMode -> "Add Routine"
                    isHindi -> "नई Habit जोड़ें"
                    else -> "Add Habit"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (canPickRoutine) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isRoutineMode,
                            onClick = { isRoutineMode = true; showError = false },
                            label = { Text(if (isHindi) "Routine (समय के साथ)" else "Routine") },
                            modifier = Modifier.testTag("habit_dialog_mode_routine")
                        )
                        FilterChip(
                            selected = !isRoutineMode,
                            onClick = { isRoutineMode = false; showError = false },
                            label = { Text(if (isHindi) "Habit (बिना समय)" else "Habit") },
                            modifier = Modifier.testTag("habit_dialog_mode_habit")
                        )
                    }
                }

                Text(
                    text = if (isRoutineMode) {
                        if (isHindi) "समय वाला दैनिक काम (जैसे सुबह 4 बजे उठना)।"
                        else "Timed daily routine (Start Time & End Time)."
                    } else {
                        if (isHindi) "बिना समय के — Schedule के नीचे HABITS में तारीख़ अनुसार ✓ / ✕ दिखेगा।"
                        else "No time slot — appears at the bottom of Schedule under HABITS with date-wise ✓ / ✕."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        showError = false
                    },
                    label = {
                        Text(
                            if (isRoutineMode) {
                                if (isHindi) "Routine का नाम *" else "Routine Name *"
                            } else {
                                if (isHindi) "Habit का नाम *" else "Habit Name *"
                            }
                        )
                    },
                    placeholder = {
                        Text(
                            if (isRoutineMode) "e.g. Wake Up 4 AM, Exercise"
                            else "e.g. No Fast Food, No Anger, Read 10 Pages"
                        )
                    },
                    singleLine = true,
                    isError = showError,
                    supportingText = if (showError) {
                        { Text(if (isHindi) "नाम लिखें" else "Please enter a name") }
                    } else null,
                    modifier = Modifier.fillMaxWidth().testTag("habit_dialog_title_input")
                )

                if (isRoutineMode) {
                    ManualTime12HourStringField(
                        label = if (isHindi) "शुरू समय (Start Time)" else "Start Time (12-Hour)",
                        value = startTime,
                        defaultHour24 = 4,
                        defaultMinute = 0,
                        onValueChange = { startTime = it },
                        testTagPrefix = "settings_routine_start"
                    )
                    ManualTime12HourStringField(
                        label = if (isHindi) "समाप्त समय (End Time)" else "End Time (12-Hour)",
                        value = endTime,
                        defaultHour24 = 5,
                        defaultMinute = 0,
                        onValueChange = { endTime = it },
                        testTagPrefix = "settings_routine_end"
                    )
                } else {
                    if (existing == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickHabitPresets.forEach { (presetTitle, _) ->
                                FilterChip(
                                    selected = title.equals(presetTitle, ignoreCase = true),
                                    onClick = {
                                        title = presetTitle
                                        showError = false
                                    },
                                    label = { Text(presetTitle, fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "Schedule में दिखाएँ" else "Show in Schedule",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (active) {
                                    if (isHindi) "सक्रिय (Schedule में दिखेगी)" else "Active — visible with ✓ / ✕"
                                } else {
                                    if (isHindi) "पॉज़ की गई (छिपी रहेगी)" else "Paused — hidden from Schedule"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = active,
                            onCheckedChange = { active = it },
                            modifier = Modifier.testTag("habit_dialog_active_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = title.trim()
                    if (clean.isEmpty()) {
                        showError = true
                    } else if (isRoutineMode && onSaveRoutine != null) {
                        val s = DateTimeUtils.formatTo12Hour(startTime.ifBlank { "04:00 AM" })
                        val e = DateTimeUtils.formatTo12Hour(endTime.ifBlank { "05:00 AM" })
                        onSaveRoutine(clean, s, e)
                    } else {
                        onSave(clean, resolvedHabitKind, active)
                    }
                },
                modifier = Modifier.testTag("habit_dialog_save_btn")
            ) {
                Text(if (isHindi) "सेव करें" else "Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (existing != null && onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("habit_dialog_delete_btn")
                    ) {
                        Text(
                            text = if (isHindi) "हटाएँ" else "Delete",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        }
    )
}

/**
 * Dedicated Habits management card placed inside Settings -> Habits.
 * Lets users add, edit, toggle active/paused, or delete timeless habits.
 */
@Composable
fun SettingsHabitsManagerCard(
    habits: List<TrackedHabit>,
    isHindi: Boolean,
    onAddHabit: (title: String, kind: HabitKind, active: Boolean) -> Unit,
    onUpdateHabit: (id: String, title: String, kind: HabitKind, active: Boolean) -> Unit,
    onToggleActive: (id: String, active: Boolean) -> Unit,
    onDeleteHabit: (id: String) -> Unit,
    onAddRoutine: ((title: String, startTime: String, endTime: String) -> Unit)? = null
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<TrackedHabit?>(null) }

    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth().testTag("settings_habits_manager_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.TrackChanges,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (isHindi) "Habits (बिना समय के)" else "Habits (No Time Slot)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isHindi) {
                                "Schedule में केवल ✓ Tick और ✕ Cross के साथ दिखती हैं"
                            } else {
                                "Shown in Schedule with ✓ Tick & ✕ Cross only"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = { editingHabit = null; showEditor = true },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("settings_add_habit_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isHindi) "जोड़ें" else "Add")
                }
            }

            // One-tap quick presets not yet added
            val existingTitles = remember(habits) { habits.map { it.title.trim().lowercase() }.toSet() }
            val availablePresets = quickHabitPresets.filter { it.first.lowercase() !in existingTitles }
            if (availablePresets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isHindi) "जल्दी जोड़ें:" else "Quick add:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availablePresets.forEach { (presetTitle, presetKind) ->
                            OutlinedButton(
                                onClick = { onAddHabit(presetTitle, presetKind, true) },
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(presetTitle, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            if (habits.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isHindi) {
                            "अभी कोई Habit नहीं जुड़ी है। ऊपर से 'जोड़ें' या कोई सुझाव दबाएँ।"
                        } else {
                            "No habits yet. Tap 'Add' or a quick suggestion above."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    habits.forEach { habit ->
                        val isQuit = habit.kind == HabitKind.QUIT
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (habit.active) 0.45f else 0.25f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().testTag("settings_habit_row_${habit.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = habit.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (habit.active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (isQuit) PlannerPastels.coralBg() else PlannerPastels.greenBg()
                                        ) {
                                            Text(
                                                text = habit.kind.badgeEn,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isQuit) PlannerPastels.coralAccent() else PlannerPastels.greenAccent(),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = if (isQuit) "✓ Avoided • ✕ Slipped" else "✓ Done • ✕ Miss",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = habit.active,
                                    onCheckedChange = { onToggleActive(habit.id, it) }
                                )
                                IconButton(
                                    onClick = { editingHabit = habit; showEditor = true },
                                    modifier = Modifier.testTag("settings_edit_habit_${habit.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Edit ${habit.title}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteHabit(habit.id) },
                                    modifier = Modifier.testTag("settings_delete_habit_${habit.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete ${habit.title}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        val current = editingHabit
        TrackedHabitEditorDialog(
            existing = current,
            isHindi = isHindi,
            allowRoutineCreation = onAddRoutine != null,
            onDismiss = { showEditor = false },
            onSave = { title, kind, active ->
                if (current == null) {
                    onAddHabit(title, kind, active)
                } else {
                    onUpdateHabit(current.id, title, kind, active)
                }
                showEditor = false
            },
            onSaveRoutine = if (onAddRoutine != null) {
                { title, start, end ->
                    onAddRoutine(title, start, end)
                    showEditor = false
                }
            } else null,
            onDelete = if (current != null) {
                {
                    onDeleteHabit(current.id)
                    showEditor = false
                }
            } else null
        )
    }
}

/**
 * Clean card rendered inside DailyScheduleScreen (My tab).
 * Displays active timeless habits with NO time text — ONLY ✓ Tick and ✕ Cross buttons,
 * plus an Edit button to add/modify habits directly.
 */
@Composable
fun ScheduleTimelessHabitsCard(
    habits: List<TrackedHabit>,
    marks: Map<String, String>,
    dateIso: String,
    isEditMode: Boolean,
    isHindi: Boolean,
    onSetStatus: (habitId: String, dateIso: String, status: String) -> Unit,
    onAddHabit: (title: String, kind: HabitKind, active: Boolean) -> Unit,
    onUpdateHabit: (id: String, title: String, kind: HabitKind, active: Boolean) -> Unit,
    onDeleteHabit: (id: String) -> Unit
) {
    val activeHabits = remember(habits) { habits.filter { it.active } }
    var showEditor by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<TrackedHabit?>(null) }
    var inlineManage by remember { mutableStateOf(false) }
    val showEditActions = isEditMode || inlineManage

    val doneCount = remember(activeHabits, marks, dateIso) {
        activeHabits.count { marks[GoalPlanningPrefs.trackedHabitMarkKey(it.id, dateIso)] == "COMPLETED" }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth().testTag("schedule_timeless_habits_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.TrackChanges,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (isHindi) "Habits • $doneCount/${activeHabits.size}" else "Habits • $doneCount/${activeHabits.size}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isHindi) "बिना समय • केवल ✓ / ✕" else "No time • Tick (✓) or Cross (✕)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { editingHabit = null; showEditor = true },
                        modifier = Modifier.testTag("schedule_add_habit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add habit",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { inlineManage = !inlineManage },
                        modifier = Modifier.testTag("schedule_edit_habits_toggle")
                    ) {
                        Icon(
                            imageVector = if (inlineManage) Icons.Default.Check else Icons.Default.Edit,
                            contentDescription = if (inlineManage) "Done editing habits" else "Edit habits",
                            tint = if (inlineManage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (activeHabits.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isHindi) {
                            "कोई सक्रिय Habit नहीं। Settings → Habits या ऊपर + से जोड़ें।"
                        } else {
                            "No habits yet. Add from Settings → Habits or tap + above."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            } else {
                activeHabits.forEach { habit ->
                    val status = marks[GoalPlanningPrefs.trackedHabitMarkKey(habit.id, dateIso)]
                    val isTicked = status == "COMPLETED"
                    val isCrossed = status == "NOT_COMPLETED"
                    val isQuit = habit.kind == HabitKind.QUIT

                    val rowBg = when {
                        isTicked -> PlannerPastels.greenBg().copy(alpha = 0.48f)
                        isCrossed -> PlannerPastels.coralBg().copy(alpha = 0.48f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = rowBg,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("schedule_habit_row_${habit.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = habit.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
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

                            if (showEditActions) {
                                IconButton(
                                    onClick = { editingHabit = habit; showEditor = true },
                                    modifier = Modifier.testTag("schedule_edit_habit_${habit.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit ${habit.title}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            // Tick button (✓) — full 48.dp touch target
                            IconButton(
                                onClick = { onSetStatus(habit.id, dateIso, "COMPLETED") },
                                modifier = Modifier.testTag("schedule_habit_tick_${habit.id}_$dateIso")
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
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Mark ${habit.title} ${habit.kind.doneLabel}",
                                        tint = if (isTicked) MaterialTheme.colorScheme.surface else PlannerPastels.greenAccent(),
                                        modifier = Modifier.padding(6.dp)
                                    )
                                }
                            }

                            // Cross button (✕) — full 48.dp touch target
                            IconButton(
                                onClick = { onSetStatus(habit.id, dateIso, "NOT_COMPLETED") },
                                modifier = Modifier.testTag("schedule_habit_cross_${habit.id}_$dateIso")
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
                                        imageVector = Icons.Default.Close,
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
            Spacer(Modifier.height(0.dp))
        }
    }

    if (showEditor) {
        val current = editingHabit
        TrackedHabitEditorDialog(
            existing = current,
            isHindi = isHindi,
            onDismiss = { showEditor = false },
            onSave = { title, kind, active ->
                if (current == null) {
                    onAddHabit(title, kind, active)
                } else {
                    onUpdateHabit(current.id, title, kind, active)
                }
                showEditor = false
            },
            onDelete = if (current != null) {
                {
                    onDeleteHabit(current.id)
                    showEditor = false
                }
            } else null
        )
    }
}
