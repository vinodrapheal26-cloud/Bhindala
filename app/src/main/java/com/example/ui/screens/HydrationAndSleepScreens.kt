package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.example.data.model.SleepRecord
import com.example.data.model.WaterEntry
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.CustomDrinkReminderDialog
import com.example.ui.components.DrinkReminderStatusCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ManualTime12HourStringField
import com.example.ui.components.PeriodRangeChips
import com.example.ui.components.RequirementSideBadge
import com.example.ui.components.SimpleBarChart
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BhindlaLightBlue
import com.example.ui.theme.BhindlaSkyAccent
import com.example.util.DateTimeUtils
import com.example.util.SmartSleepMonitor
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel

// --- WATER INTAKE TRACKER SCREEN ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaterTrackerScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var rangeTab by remember { mutableIntStateOf(0) }
    var showCustomBottle by remember { mutableStateOf(false) }
    var showTargetDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<WaterEntry?>(null) }
    val isHindi = uiState.profile?.language == "hi"

    val today = DateTimeUtils.todayDate()
    val targetMl = uiState.profile?.waterTargetMl ?: 2500L
    val todayMl = uiState.todayWaterMl
    val remainingMl = (targetMl - todayMl).coerceAtLeast(0L)
    val fillRatio = (todayMl.toFloat() / targetMl.coerceAtLeast(250L).toFloat()).coerceIn(0f, 1f)

    val filtered = remember(uiState.waterEntries, rangeTab) {
        when (rangeTab) {
            0 -> uiState.waterEntries.filter { it.recordDate == today }
            1 -> uiState.waterEntries.filter { it.recordDate >= DateTimeUtils.daysAgoDate(6) }
            else -> uiState.waterEntries.filter { it.recordDate.take(7) == today.take(7) }
        }
    }
    val last7 = DateTimeUtils.lastNDates(7)
    val chartVals = last7.map { d -> uiState.waterEntries.filter { it.recordDate == d }.sumOf { it.amountMl }.toFloat() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = strings.waterTracker,
                subtitle = "Separate from milk & synced in real time",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showTargetDialog = true }) {
                        Icon(Icons.Default.Tune, contentDescription = "Adjust water target")
                    }
                    IconButton(onClick = { showReminderDialog = true }) {
                        Icon(Icons.Default.Notifications, contentDescription = "Custom Water Reminder")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Visual Water Bottle Progress Card
            item {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = BhindlaLightBlue.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        WaterBottleCanvas(progress = fillRatio)
                        Spacer(Modifier.width(18.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val plan = uiState.dailyHealthPlan
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Today's Hydration", style = MaterialTheme.typography.labelMedium, color = BhindlaSkyAccent, fontWeight = FontWeight.Bold)
                                RequirementSideBadge(
                                    title = "Daily Req",
                                    requirementText = "${plan.recommendedWaterMl} ml",
                                    bodyMeta = "${plan.heightCm.toInt()}cm • ${plan.weightKg.toInt()}kg",
                                    accentColor = BhindlaSkyAccent
                                )
                            }
                            Text(
                                text = DateTimeUtils.formatMlAndLitres(todayMl),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Target: ${DateTimeUtils.formatMlAndLitres(targetMl)}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = if (remainingMl > 0L) "Remaining: ${DateTimeUtils.formatMlAndLitres(remainingMl)}" else "🎉 Daily target reached!",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (remainingMl == 0L) Color(0xFF059669) else BhindlaSkyAccent
                            )
                            OutlinedButton(
                                onClick = { showTargetDialog = true },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Adjust Target")
                            }
                        }
                    }
                }
            }

            // Custom Water Reminder Card (interval/fixed times, vibration strength, test alert)
            item {
                DrinkReminderStatusCard(
                    config = uiState.waterReminder,
                    isHindi = isHindi,
                    onToggleEnabled = { enabled ->
                        viewModel.toggleDrinkReminder(com.example.alarm.DrinkReminderType.WATER, enabled)
                    },
                    onOpenCustomize = { showReminderDialog = true }
                )
            }

            // One-Tap Bottle Buttons: 250 ml, 500 ml, 750 ml, 1000 ml (1 L), Custom
            item {
                Text("One-Tap Bottle Log", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        250L to "250 ml",
                        500L to "500 ml",
                        750L to "750 ml",
                        1000L to "1000 ml (1 L)"
                    ).forEach { (ml, lbl) ->
                        Button(
                            onClick = { viewModel.saveWater(null, ml, lbl) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BhindlaSkyAccent),
                            modifier = Modifier.testTag("water_bottle_$ml")
                        ) {
                            Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(lbl)
                        }
                    }
                    OutlinedButton(
                        onClick = { editing = null; showCustomBottle = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("water_custom_bottle")
                    ) {
                        Text("Custom Bottle")
                    }
                }
            }

            item { PeriodRangeChips(rangeTab, listOf("Daily", "Weekly", "Monthly")) { rangeTab = it } }

            if (rangeTab >= 1) {
                item {
                    Card(shape = RoundedCornerShape(20.dp)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("7-Day Water Intake (ml)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            SimpleBarChart(
                                labels = last7.map { DateTimeUtils.shortDayLabel(it) },
                                values = chartVals,
                                barColor = BhindlaSkyAccent,
                                targetValue = targetMl.toFloat()
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.WaterDrop,
                        title = "No water entries logged yet",
                        subtitle = "Tap a bottle size above to add water in one tap."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(DateTimeUtils.formatMlAndLitres(entry.amountMl), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${entry.bottleLabel} • ${entry.recordDate} at ${DateTimeUtils.formatTo12Hour(entry.entryTime)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(onClick = { editing = entry; showCustomBottle = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit water")
                                }
                                IconButton(onClick = { viewModel.deleteWater(entry.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete water", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }

    if (showCustomBottle) {
        var mlText by remember { mutableStateOf((editing?.amountMl ?: 350L).toString()) }
        var labelText by remember { mutableStateOf(editing?.bottleLabel ?: "Custom Bottle") }
        AlertDialog(
            onDismissRequest = { showCustomBottle = false },
            title = { Text(if (editing == null) "Custom Bottle Size" else "Edit Water Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = mlText, onValueChange = { mlText = it.filter(Char::isDigit) }, label = { Text("Amount (ml)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = labelText, onValueChange = { labelText = it }, label = { Text("Bottle Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val ml = mlText.toLongOrNull()?.coerceIn(1L, 10000L) ?: 250L
                    viewModel.saveWater(editing?.id, ml, labelText.ifBlank { "$ml ml" }, editing?.entryTime ?: DateTimeUtils.nowTime(), editing?.recordDate ?: today)
                    showCustomBottle = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCustomBottle = false }) { Text("Cancel") } }
        )
    }

    if (showTargetDialog) {
        var targetText by remember { mutableStateOf(targetMl.toString()) }
        AlertDialog(
            onDismissRequest = { showTargetDialog = false },
            title = { Text("Daily Water Target (ml)") },
            text = {
                OutlinedTextField(value = targetText, onValueChange = { targetText = it.filter(Char::isDigit) }, label = { Text("Target in ml (e.g., 2500 or 3000)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(onClick = {
                    val t = targetText.toLongOrNull()?.coerceIn(500L, 10000L) ?: 2500L
                    viewModel.updateWaterTarget(t)
                    showTargetDialog = false
                }) { Text("Update Target") }
            },
            dismissButton = { TextButton(onClick = { showTargetDialog = false }) { Text("Cancel") } }
        )
    }

    if (showReminderDialog) {
        CustomDrinkReminderDialog(
            initialConfig = uiState.waterReminder,
            isHindi = isHindi,
            onDismiss = { showReminderDialog = false },
            onSave = { updated ->
                viewModel.saveDrinkReminder(updated)
                showReminderDialog = false
            },
            onTestNotification = { preview ->
                viewModel.sendTestDrinkReminder(preview)
            }
        )
    }
}

@Composable
private fun WaterBottleCanvas(progress: Float) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "bottleFill"
    )
    Box(modifier = Modifier.size(width = 82.dp, height = 136.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val capW = size.width * 0.42f
            val capH = size.height * 0.12f
            val capLeft = (size.width - capW) / 2f
            // Bottle cap
            drawRoundRect(
                color = BhindlaSkyAccent,
                topLeft = Offset(capLeft, 0f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            // Bottle body
            val bodyTop = capH + 4.dp.toPx()
            val bodyH = size.height - bodyTop
            val bodyRectSize = Size(size.width, bodyH)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.7f),
                topLeft = Offset(0f, bodyTop),
                size = bodyRectSize,
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
            )
            // Liquid fill
            val fillH = (bodyH - 6.dp.toPx()) * animated
            if (fillH > 0f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF38BDF8), Color(0xFF0284C7))),
                    topLeft = Offset(3.dp.toPx(), bodyTop + bodyH - 3.dp.toPx() - fillH),
                    size = Size(size.width - 6.dp.toPx(), fillH),
                    cornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx())
                )
            }
            // Outline
            drawRoundRect(
                color = BhindlaSkyAccent,
                topLeft = Offset(0f, bodyTop),
                size = bodyRectSize,
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                style = Stroke(width = 2.5.dp.toPx())
            )
        }
        Text(
            text = "${(animated * 100).toInt()}%",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (animated > 0.5f) Color.White else BhindlaSkyAccent
        )
    }
}

// --- SLEEP TRACKER SCREEN ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTrackerScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var rangeTab by remember { mutableIntStateOf(0) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SleepRecord?>(null) }
    var showShareConsentDialog by remember { mutableStateOf(false) }
    var showAutoWindowDialog by remember { mutableStateOf(false) }
    var showActiveSleepStartDialog by remember { mutableStateOf(false) }
    var liveClockMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val smartSleep = uiState.smartSleep

    // Live 1-second tick while in Sleep Mode and 2-min continuous screen-on wake confirmation is counting down
    LaunchedEffect(smartSleep.state, smartSleep.pendingWakeCheckStartMillis) {
        if (smartSleep.state == SmartSleepMonitor.STATE_ASLEEP) {
            while (true) {
                liveClockMillis = System.currentTimeMillis()
                if (smartSleep.pendingWakeCheckStartMillis > 0L) {
                    val elapsed = liveClockMillis - smartSleep.pendingWakeCheckStartMillis
                    if (elapsed >= smartSleep.wakeConfirmMinutes * 60_000L) {
                        viewModel.evaluateSleepTransitionsNow()
                    }
                    delay(1_000L)
                } else {
                    delay(15_000L)
                }
            }
        }
    }
    val today = DateTimeUtils.todayDate()
    val filtered = remember(uiState.sleepRecords, rangeTab) {
        when (rangeTab) {
            0 -> uiState.sleepRecords.take(3)
            1 -> uiState.sleepRecords.filter { it.recordDate >= DateTimeUtils.daysAgoDate(6) }
            else -> uiState.sleepRecords.filter { it.recordDate.take(7) == today.take(7) }
        }
    }
    val avgMins = if (filtered.isNotEmpty()) filtered.map { it.durationMinutes }.average().toLong() else 0L
    val last7 = DateTimeUtils.lastNDates(7)
    val chartHours = last7.map { d ->
        (uiState.sleepRecords.firstOrNull { it.recordDate == d }?.durationMinutes ?: 0L) / 60f
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = strings.sleepTracker,
                subtitle = "Avg sleep: ${DateTimeUtils.formatDurationMinutes(avgMins)}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = {
                        viewModel.scheduleQuickReminder("sleep", "Bedtime Wind-Down 🌙", "Prepare for a restful night's sleep!", 60L)
                    }) {
                        Icon(Icons.Default.Notifications, contentDescription = "Sleep Reminder")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showEditor = true },
                modifier = Modifier.testTag("sleep_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Log Sleep")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. SMART SLEEP & WAKE-UP MODE (1-Tap, Zero Typing)
            item {
                val modeColor = when (smartSleep.state) {
                    SmartSleepMonitor.STATE_ASLEEP -> Color(0xFF4338CA)
                    SmartSleepMonitor.STATE_SLEEPY -> Color(0xFF7E22CE)
                    else -> Color(0xFFD97706)
                }
                val modeHeadline = when (smartSleep.state) {
                    SmartSleepMonitor.STATE_ASLEEP -> {
                        val startStr = if (smartSleep.sleepStartedMillis > 0L) {
                            DateTimeUtils.formatTimeFromMillis(smartSleep.sleepStartedMillis)
                        } else "--:--"
                        val autoStr = if (smartSleep.autoDetected) " • Auto-detected" else ""
                        "😴 Sleep Mode ON (since $startStr$autoStr)"
                    }
                    SmartSleepMonitor.STATE_SLEEPY -> "🥱 Feeling Sleepy (Auto-watch active)"
                    else -> "☀️ Awake Mode"
                }
                val elapsedText = if (smartSleep.state == SmartSleepMonitor.STATE_ASLEEP && smartSleep.sleepStartedMillis > 0L) {
                    val mins = ((liveClockMillis - smartSleep.sleepStartedMillis) / 60_000L).coerceAtLeast(0L)
                    "Elapsed: ${DateTimeUtils.formatDurationMinutes(mins)} • Phone must stay ON continuously for ${smartSleep.wakeConfirmMinutes} min to trigger Auto Wake-Up (quick time checks won't end sleep)."
                } else {
                    val windowSummary = if (smartSleep.bedtimeStartHour < 0) {
                        "Always active"
                    } else {
                        "${DateTimeUtils.formatHourMinute(smartSleep.bedtimeStartHour, smartSleep.bedtimeStartMinute)} → ${DateTimeUtils.formatHourMinute(smartSleep.bedtimeEndHour, smartSleep.bedtimeEndMinute)}"
                    }
                    "Auto Sleep window: $windowSummary • Tap Sleepy or Sleep Now anytime."
                }
                val wakeConfirmRemainingSec = if (
                    smartSleep.state == SmartSleepMonitor.STATE_ASLEEP &&
                    smartSleep.autoWakeUpEnabled &&
                    smartSleep.pendingWakeCheckStartMillis > 0L
                ) {
                    val targetMs = smartSleep.wakeConfirmMinutes * 60_000L
                    val elapsedMs = (liveClockMillis - smartSleep.pendingWakeCheckStartMillis).coerceAtLeast(0L)
                    ((targetMs - elapsedMs) / 1_000L).coerceAtLeast(0L)
                } else -1L

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = modeColor.copy(alpha = 0.12f)),
                    border = BorderStroke(1.2.dp, modeColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("smart_sleep_mode_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                    imageVector = if (smartSleep.state == SmartSleepMonitor.STATE_AWAKE) Icons.Default.WbSunny else Icons.Default.NightlightRound,
                                    contentDescription = null,
                                    tint = modeColor
                                )
                                Text(
                                    text = modeHeadline,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (smartSleep.state == SmartSleepMonitor.STATE_ASLEEP) {
                                TextButton(
                                    onClick = { showActiveSleepStartDialog = true },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("btn_edit_active_sleep_start")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Modify sleep start time", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit Time", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Text(
                            text = elapsedText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (wakeConfirmRemainingSec >= 0L) {
                            val remMin = wakeConfirmRemainingSec / 60L
                            val remSec = wakeConfirmRemainingSec % 60L
                            val remStr = if (remMin > 0L) "${remMin}m ${remSec}s" else "${remSec}s"
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF59E0B).copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth().testTag("wake_confirm_countdown_banner")
                            ) {
                                Text(
                                    text = "📱 Phone screen ON — Wake-Up Mode confirms in $remStr (lock screen to keep sleeping)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val sleepySelected = smartSleep.state == SmartSleepMonitor.STATE_SLEEPY
                            val asleepSelected = smartSleep.state == SmartSleepMonitor.STATE_ASLEEP
                            val awakeSelected = smartSleep.state == SmartSleepMonitor.STATE_AWAKE

                            Button(
                                onClick = { viewModel.setFeelingSleepy() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (sleepySelected) Color(0xFF7E22CE) else MaterialTheme.colorScheme.surface,
                                    contentColor = if (sleepySelected) Color.White else MaterialTheme.colorScheme.onSurface
                                ),
                                border = BorderStroke(1.dp, Color(0xFF7E22CE).copy(alpha = 0.5f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).testTag("sleep_screen_sleepy_btn")
                            ) {
                                Text("🥱 Sleepy", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                            }

                            Button(
                                onClick = { viewModel.startSleepMode() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (asleepSelected) Color(0xFF4338CA) else MaterialTheme.colorScheme.surface,
                                    contentColor = if (asleepSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                ),
                                border = BorderStroke(1.dp, Color(0xFF4338CA).copy(alpha = 0.5f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).testTag("sleep_screen_sleep_btn")
                            ) {
                                Text("😴 Sleep", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                            }

                            Button(
                                onClick = { viewModel.triggerWakeUpMode() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (!awakeSelected) Color(0xFFF59E0B) else MaterialTheme.colorScheme.surface,
                                    contentColor = if (!awakeSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                ),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).testTag("sleep_screen_wakeup_btn")
                            ) {
                                Text("☀️ Wake Up", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 2. SMART AUTO-DETECT & PRIVACY CONTROLS
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth().testTag("smart_sleep_settings_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Smart Auto-Sleep & Wake-Up (Lazy-Friendly)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Auto-Detect Doze-Off", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Turns on Sleep Mode automatically if phone stays screen-off or still during Sleepy / Night window.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = smartSleep.autoSleepEnabled,
                                onCheckedChange = { viewModel.setAutoSleepEnabled(it) },
                                modifier = Modifier.testTag("switch_auto_sleep")
                            )
                        }

                        if (smartSleep.autoSleepEnabled) {
                            Text(
                                text = "Stillness / Inactivity Timer:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(10, 15, 20, 30).forEach { mins ->
                                    FilterChip(
                                        selected = smartSleep.inactivityTimeoutMinutes == mins,
                                        onClick = { viewModel.setInactivityTimeoutMinutes(mins) },
                                        label = { Text("$mins min") }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Auto Sleep & Wake Window:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                TextButton(
                                    onClick = { showAutoWindowDialog = true },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("btn_modify_auto_sleep_window")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Modify auto sleep and wake time", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Modify Time", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }

                            Surface(
                                onClick = { showAutoWindowDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth().testTag("auto_sleep_window_summary_card")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (smartSleep.bedtimeStartHour < 0) {
                                        Text(
                                            text = "🌙 Always Watch Mode (24×7)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    } else {
                                        Column {
                                            Text(
                                                text = "🌙 Sleep Watch Starts",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = DateTimeUtils.formatHourMinute(smartSleep.bedtimeStartHour, smartSleep.bedtimeStartMinute),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text("→", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "☀️ Wake Window Ends",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = DateTimeUtils.formatHourMinute(smartSleep.bedtimeEndHour, smartSleep.bedtimeEndMinute),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    Triple("09:30 PM–06:30 AM", 21 to 30, 6 to 30),
                                    Triple("10:00 PM–07:00 AM", 22 to 0, 7 to 0),
                                    Triple("11:00 PM–08:00 AM", 23 to 0, 8 to 0),
                                    Triple("Always", -1 to 0, 0 to 0)
                                ).forEach { (lbl, startPair, endPair) ->
                                    val isSelected = smartSleep.bedtimeStartHour == startPair.first &&
                                        smartSleep.bedtimeStartMinute == startPair.second &&
                                        (startPair.first < 0 || (smartSleep.bedtimeEndHour == endPair.first && smartSleep.bedtimeEndMinute == endPair.second))
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { viewModel.setBedtimeWindow(startPair.first, startPair.second, endPair.first, endPair.second) },
                                        label = { Text(lbl) }
                                    )
                                }
                            }
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Auto Wake-Up Mode (2-Min Check)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Activates Wake-Up Mode only when phone stays ON continuously for ${smartSleep.wakeConfirmMinutes} min — quick night time checks won't break Sleep Mode.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = smartSleep.autoWakeUpEnabled,
                                onCheckedChange = { viewModel.setAutoWakeUpEnabled(it) },
                                modifier = Modifier.testTag("switch_auto_wakeup")
                            )
                        }

                        if (smartSleep.autoWakeUpEnabled) {
                            Text(
                                text = "Phone Screen-ON Time to Confirm Wake-Up:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1, 2, 3, 5).forEach { mins ->
                                    FilterChip(
                                        selected = smartSleep.wakeConfirmMinutes == mins,
                                        onClick = { viewModel.setWakeConfirmMinutes(mins) },
                                        label = { Text(if (mins == 2) "2 min (Best)" else "$mins min") },
                                        modifier = Modifier.testTag("wake_confirm_chip_$mins")
                                    )
                                }
                            }
                        }

                        HorizontalDivider()

                        // Strict Privacy-First Sharing Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text("Share Live Sleep/Wake Status", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    if (smartSleep.shareLiveSleepStatus) {
                                        "Shared with consent • Connected phone sees Sleepy / Sleeping / Awake status."
                                    } else {
                                        "Private by default • Hidden from connected phone until you turn this ON."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = smartSleep.shareLiveSleepStatus,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable) showShareConsentDialog = true
                                    else viewModel.setShareLiveSleepStatus(false)
                                },
                                modifier = Modifier.testTag("switch_share_live_sleep")
                            )
                        }

                        if (smartSleep.shareLiveSleepStatus) {
                            OutlinedButton(
                                onClick = { viewModel.setShareLiveSleepStatus(false) },
                                modifier = Modifier.fillMaxWidth().testTag("sleep_pause_sharing_btn")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pause Sharing Now (Private Mode)")
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Privacy Guarantee: 100% on-device detection using only screen lock/unlock & stillness. Bhindla NEVER reads messages, chats, other apps, camera, mic, or location.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                val plan = uiState.dailyHealthPlan
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Sleep Report",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                val latest = uiState.sleepRecords.firstOrNull()
                                if (latest != null) {
                                    Text(
                                        text = "Latest: ${DateTimeUtils.formatDurationMinutes(latest.durationMinutes)} (${DateTimeUtils.formatTo12Hour(latest.bedTime)} → ${DateTimeUtils.formatTo12Hour(latest.wakeTime)})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Quality: ${"★".repeat(latest.qualityRating.toInt())} (${latest.qualityRating}/5)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        TextButton(
                                            onClick = { editing = latest; showEditor = true },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                            modifier = Modifier.testTag("btn_edit_latest_sleep")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Modify latest sleep", modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("Modify", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Log bedtime & wake-up time to track sleep quality.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            RequirementSideBadge(
                                title = "Daily Req",
                                requirementText = plan.recommendedSleepHours,
                                bodyMeta = "${plan.heightCm.toInt()}cm • ${plan.weightKg.toInt()}kg",
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = plan.sleepTipEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = plan.sleepTipHi,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            item { PeriodRangeChips(rangeTab, listOf("Recent", "Weekly", "Monthly")) { rangeTab = it } }

            item {
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("7-Day Sleep Duration (hours)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        SimpleBarChart(
                            labels = last7.map { DateTimeUtils.shortDayLabel(it) },
                            values = chartHours,
                            barColor = Color(0xFF4F46E5),
                            targetValue = 8f,
                            unitSuffix = "h"
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Bedtime,
                        title = "No sleep records yet",
                        subtitle = "Tap + to log your sleeping time, waking time, and sleep quality."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { rec ->
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${rec.recordDate} • ${DateTimeUtils.formatDurationMinutes(rec.durationMinutes)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Bed: ${DateTimeUtils.formatTo12Hour(rec.bedTime)} → Wake: ${DateTimeUtils.formatTo12Hour(rec.wakeTime)} • Quality ${rec.qualityRating}/5", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (rec.notes.isNotBlank()) {
                                    Text(rec.notes, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Row {
                                IconButton(onClick = { editing = rec; showEditor = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit sleep")
                                }
                                IconButton(onClick = { viewModel.deleteSleep(rec.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete sleep", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        SleepEditorDialog(
            existing = editing,
            onDismiss = { showEditor = false },
            onSave = { bed, wake, rating, notes, date ->
                viewModel.saveSleep(editing?.id, bed, wake, rating, notes, date)
                showEditor = false
            }
        )
    }

    if (showAutoWindowDialog) {
        AutoSleepWindowDialog(
            initialStartHour = if (smartSleep.bedtimeStartHour < 0) 22 else smartSleep.bedtimeStartHour,
            initialStartMinute = smartSleep.bedtimeStartMinute,
            initialEndHour = smartSleep.bedtimeEndHour,
            initialEndMinute = smartSleep.bedtimeEndMinute,
            initiallyAlways = smartSleep.bedtimeStartHour < 0,
            onDismiss = { showAutoWindowDialog = false },
            onSave = { startH, startM, endH, endM ->
                viewModel.setBedtimeWindow(startH, startM, endH, endM)
                showAutoWindowDialog = false
            }
        )
    }

    if (showActiveSleepStartDialog) {
        ActiveSleepStartDialog(
            currentStartMillis = smartSleep.sleepStartedMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
            onDismiss = { showActiveSleepStartDialog = false },
            onSave = { newTime12 ->
                viewModel.updateActiveSleepStartTime(newTime12)
                showActiveSleepStartDialog = false
            }
        )
    }

    if (showShareConsentDialog) {
        AlertDialog(
            onDismissRequest = { showShareConsentDialog = false },
            title = { Text("Share Live Sleep Status?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "When enabled, your connected Bhindla Shared Space member can see:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("• Whether you are Awake, Feeling Sleepy, or in Sleep Mode", style = MaterialTheme.typography.bodySmall)
                    Text("• The time Sleep Mode started or ended", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    Text(
                        "Privacy Protection:\n• Never shares messages, chats, app activity, camera, mic, or location.\n• You can switch back to Private Mode anytime with 1 tap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setShareLiveSleepStatus(true)
                        showShareConsentDialog = false
                    },
                    modifier = Modifier.testTag("confirm_share_live_sleep_btn")
                ) {
                    Text("Allow Sharing")
                }
            },
            dismissButton = {
                TextButton(onClick = { showShareConsentDialog = false }) {
                    Text("Keep Private")
                }
            }
        )
    }
}

@Composable
private fun AutoSleepWindowDialog(
    initialStartHour: Int,
    initialStartMinute: Int,
    initialEndHour: Int,
    initialEndMinute: Int,
    initiallyAlways: Boolean,
    onDismiss: () -> Unit,
    onSave: (startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) -> Unit
) {
    var alwaysMode by remember { mutableStateOf(initiallyAlways) }
    var startTimeStr by remember {
        mutableStateOf(DateTimeUtils.formatHourMinute(initialStartHour, initialStartMinute))
    }
    var endTimeStr by remember {
        mutableStateOf(DateTimeUtils.formatHourMinute(initialEndHour, initialEndMinute))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modify Auto Sleep & Wake Time", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Set the night time after which phone stillness activates Sleep Mode automatically, and when the morning wake window ends.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Always Watch (24×7)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = alwaysMode,
                        onCheckedChange = { alwaysMode = it },
                        modifier = Modifier.testTag("switch_auto_window_always")
                    )
                }
                if (!alwaysMode) {
                    ManualTime12HourStringField(
                        label = "🌙 Night Sleep Start Time",
                        value = startTimeStr,
                        defaultHour24 = initialStartHour,
                        defaultMinute = initialStartMinute,
                        onValueChange = { startTimeStr = it },
                        testTagPrefix = "auto_sleep_start"
                    )
                    ManualTime12HourStringField(
                        label = "☀️ Morning Wake End Time",
                        value = endTimeStr,
                        defaultHour24 = initialEndHour,
                        defaultMinute = initialEndMinute,
                        onValueChange = { endTimeStr = it },
                        testTagPrefix = "auto_wake_end"
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (alwaysMode) {
                        onSave(-1, 0, 0, 0)
                    } else {
                        val sMins = DateTimeUtils.parseTimeMinutes(startTimeStr) ?: (initialStartHour * 60 + initialStartMinute)
                        val eMins = DateTimeUtils.parseTimeMinutes(endTimeStr) ?: (initialEndHour * 60 + initialEndMinute)
                        onSave(sMins / 60, sMins % 60, eMins / 60, eMins % 60)
                    }
                },
                modifier = Modifier.testTag("btn_save_auto_sleep_window")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ActiveSleepStartDialog(
    currentStartMillis: Long,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val initialStr = DateTimeUtils.formatTimeFromMillis(currentStartMillis)
    val initialMins = DateTimeUtils.parseTimeMinutes(initialStr) ?: (22 * 60)
    var sleepStartStr by remember { mutableStateOf(initialStr) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modify Sleep Start Time", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Adjust when your current Sleep Mode started so your sleep duration stays accurate.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ManualTime12HourStringField(
                    label = "😴 Fell Asleep At (12-Hour)",
                    value = sleepStartStr,
                    defaultHour24 = initialMins / 60,
                    defaultMinute = initialMins % 60,
                    onValueChange = { sleepStartStr = it },
                    testTagPrefix = "active_sleep_start"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(sleepStartStr) },
                modifier = Modifier.testTag("btn_save_active_sleep_start")
            ) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SleepEditorDialog(
    existing: SleepRecord?,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, String, String) -> Unit
) {
    var recordDate by remember { mutableStateOf(existing?.recordDate ?: DateTimeUtils.todayDate()) }
    var bedTime by remember { mutableStateOf(DateTimeUtils.formatTo12Hour(existing?.bedTime ?: "10:30 PM")) }
    var wakeTime by remember { mutableStateOf(DateTimeUtils.formatTo12Hour(existing?.wakeTime ?: "06:30 AM")) }
    var rating by remember { mutableLongStateOf(existing?.qualityRating ?: 4L) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    val previewMins = DateTimeUtils.calculateSleepMinutes(bedTime, wakeTime)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Log Sleep" else "Edit Sleep Record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = recordDate, onValueChange = { recordDate = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ManualTime12HourStringField(
                    label = "Bedtime (12-Hour)",
                    value = bedTime,
                    defaultHour24 = 22,
                    defaultMinute = 30,
                    onValueChange = { bedTime = it },
                    testTagPrefix = "sleep_bed"
                )
                ManualTime12HourStringField(
                    label = "Wake-Up Time (12-Hour)",
                    value = wakeTime,
                    defaultHour24 = 6,
                    defaultMinute = 30,
                    onValueChange = { wakeTime = it },
                    testTagPrefix = "sleep_wake"
                )
                Text("Calculated Duration: ${DateTimeUtils.formatDurationMinutes(previewMins)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Quality: ", style = MaterialTheme.typography.bodyMedium)
                    for (star in 1..5) {
                        IconButton(onClick = { rating = star.toLong() }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "$star stars",
                                tint = Color(0xFFF59E0B)
                            )
                        }
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Optional Sleep Notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                val safeDate = if (recordDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) recordDate else DateTimeUtils.todayDate()
                onSave(bedTime.ifBlank { "10:30 PM" }, wakeTime.ifBlank { "06:30 AM" }, rating, notes, safeDate)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
