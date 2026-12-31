package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.GoalSubtaskEntity
import com.example.data.model.GoalCategory
import com.example.data.model.MonthlyGoal
import com.example.ui.components.PrivateHiddenNoteBadge
import com.example.util.GoalPlanningEngine
import com.example.util.SmartPlannerEngine

/**
 * Shared Monthly Goals Tracker with interactive subtasks / milestones checklist.
 * Reused inside BOTH My Schedule (Part B) and My To-Do -> Monthly Goals (Part C).
 */
@Composable
fun MonthlyGoalsTrackerSection(
    goals: List<MonthlyGoal>,
    subtasks: List<GoalSubtaskEntity>,
    selectedYear: Int,
    selectedMonth: Int,
    onChangeMonth: (Int, Int) -> Unit,
    onAddGoal: () -> Unit,
    onEditGoal: (MonthlyGoal) -> Unit,
    onDeleteGoal: (MonthlyGoal) -> Unit,
    onAddSubtask: (MonthlyGoal, String) -> Unit,
    onToggleSubtask: (MonthlyGoal, GoalSubtaskEntity) -> Unit,
    onDeleteSubtask: (MonthlyGoal, String) -> Unit,
    onAdjustManualProgress: (MonthlyGoal, Double) -> Unit,
    readOnly: Boolean,
    sectionTitle: String = "Monthly Goals"
) {
    val monthGoals = remember(goals, selectedYear, selectedMonth) {
        goals.filter { it.targetYear == selectedYear.toLong() && it.targetMonth == selectedMonth.toLong() }
            .sortedBy { it.status == "COMPLETED" }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Month Switcher Header
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = PlannerPastels.lavenderBg()),
            border = BorderStroke(1.dp, PlannerPastels.lavenderAccent().copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = {
                    val (ny, nm) = GoalPlanningEngine.shiftMonth(selectedYear, selectedMonth, -1)
                    onChangeMonth(ny, nm)
                }) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous month goals",
                        tint = PlannerPastels.lavenderAccent()
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PlannerPastels.lavenderAccent()
                    )
                    Text(
                        text = GoalPlanningEngine.monthDisplayName(selectedYear, selectedMonth),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = {
                    val (ny, nm) = GoalPlanningEngine.shiftMonth(selectedYear, selectedMonth, 1)
                    onChangeMonth(ny, nm)
                }) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next month goals",
                        tint = PlannerPastels.lavenderAccent()
                    )
                }
            }
        }

        if (!readOnly) {
            Button(
                onClick = onAddGoal,
                modifier = Modifier.fillMaxWidth().testTag("monthly_goal_tracker_add_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Monthly Goal", fontWeight = FontWeight.Bold)
            }
        }

        if (monthGoals.isEmpty()) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Flag, contentDescription = null, tint = PlannerPastels.lavenderAccent(), modifier = Modifier.size(32.dp))
                    Text("No monthly goals for this month", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Break big goals (e.g., Complete English Book, College Files) into smaller milestones to track progress automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            monthGoals.forEach { goal ->
                val goalSubtasks = remember(subtasks, goal.id) {
                    subtasks.filter { it.goalId == goal.id }.sortedBy { it.orderIndex }
                }
                val subProgress = remember(goalSubtasks) {
                    SmartPlannerEngine.buildGoalSubtaskProgress(goalSubtasks)
                }
                val effectivePercent = if (goalSubtasks.isNotEmpty()) {
                    subProgress.progressPercent
                } else {
                    val target = goal.targetValue.coerceAtLeast(1.0)
                    ((goal.completedValue / target) * 100.0).toInt().coerceIn(0, 100)
                }
                val isCompleted = goal.status == "COMPLETED" || effectivePercent >= 100
                val cat = GoalCategory.fromRaw(goal.category)
                var newSubtaskTitle by remember(goal.id) { mutableStateOf("") }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCompleted) PlannerPastels.greenBg().copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isCompleted) PlannerPastels.greenAccent().copy(alpha = 0.35f)
                        else PlannerPastels.lavenderAccent().copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("monthly_goal_card_${goal.id}")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = RoundedCornerShape(50), color = PlannerPastels.lavenderBg()) {
                                        Text(
                                            text = "${cat.emoji} ${cat.labelEn}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PlannerPastels.lavenderAccent(),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (isCompleted) {
                                        Surface(shape = RoundedCornerShape(50), color = PlannerPastels.greenBg()) {
                                            Text(
                                                text = "COMPLETED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PlannerPastels.greenAccent(),
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = goal.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = if (isCompleted) TextDecoration.LineThrough else null
                                )
                                Text(
                                    text = "${GoalPlanningEngine.shortDateDisplay(goal.startDate)} → ${GoalPlanningEngine.shortDateDisplay(goal.endDate)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (readOnly) {
                                    PrivateHiddenNoteBadge()
                                } else if (goal.description.isNotBlank()) {
                                    Text(
                                        text = goal.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "$effectivePercent%",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isCompleted) PlannerPastels.greenAccent() else PlannerPastels.lavenderAccent()
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (effectivePercent / 100f).coerceIn(0f, 1f) },
                            color = if (isCompleted) PlannerPastels.greenAccent() else PlannerPastels.lavenderAccent(),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50))
                        )

                        // Subtasks / Milestones Checklist
                        if (goalSubtasks.isNotEmpty()) {
                            Text(
                                text = "Milestones (${subProgress.completedCount}/${subProgress.totalCount})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            goalSubtasks.forEach { st ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = { if (!readOnly) onToggleSubtask(goal, st) },
                                        enabled = !readOnly,
                                        modifier = Modifier.testTag("goal_subtask_toggle_${st.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (st.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = if (st.completed) "Mark milestone incomplete" else "Mark milestone completed",
                                            tint = if (st.completed) PlannerPastels.greenAccent() else MaterialTheme.colorScheme.outline
                                        )
                                    }
                                    Text(
                                        text = st.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        textDecoration = if (st.completed) TextDecoration.LineThrough else null,
                                        color = if (st.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!readOnly) {
                                        IconButton(
                                            onClick = { onDeleteSubtask(goal, st.id) },
                                            modifier = Modifier.testTag("goal_subtask_delete_${st.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Remove milestone",
                                                tint = MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Inline Add Milestone + Manual Adjust Controls
                        if (!readOnly) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newSubtaskTitle,
                                    onValueChange = { newSubtaskTitle = it },
                                    placeholder = { Text("Add milestone / subtask...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("goal_subtask_input_${goal.id}")
                                )
                                Button(
                                    onClick = {
                                        if (newSubtaskTitle.isNotBlank()) {
                                            onAddSubtask(goal, newSubtaskTitle)
                                            newSubtaskTitle = ""
                                        }
                                    },
                                    enabled = newSubtaskTitle.isNotBlank(),
                                    modifier = Modifier.testTag("goal_subtask_add_${goal.id}")
                                ) {
                                    Text("Add")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = {
                                        val step = (goal.targetValue.coerceAtLeast(1.0) * 0.1).coerceAtLeast(1.0)
                                        onAdjustManualProgress(goal, (goal.completedValue - step).coerceAtLeast(0.0))
                                    }) { Text("-10%") }
                                    OutlinedButton(onClick = {
                                        val target = goal.targetValue.coerceAtLeast(1.0)
                                        val step = (target * 0.1).coerceAtLeast(1.0)
                                        onAdjustManualProgress(goal, (goal.completedValue + step).coerceAtMost(target))
                                    }) { Text("+10%") }
                                }
                                Row {
                                    IconButton(onClick = { onEditGoal(goal) }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit monthly goal")
                                    }
                                    IconButton(onClick = { onDeleteGoal(goal) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete monthly goal", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
