package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MilkEntry
import com.example.data.model.NutritionDatabase
import com.example.data.model.ProteinEntry
import com.example.data.model.WaterEntry
import com.example.alarm.DrinkReminderType
import com.example.ui.components.BhindlaMoodBackdrop
import com.example.ui.components.BhindlaSegmentedTabs
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.CustomDrinkReminderDialog
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.DrinkReminderStatusCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PeriodRangeChips
import com.example.ui.components.RequirementSideBadge
import com.example.ui.components.SimpleBarChart
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BhindlaMintAccent
import com.example.ui.theme.BhindlaSkyAccent
import com.example.ui.theme.LocalBhindlaMoodColors
import com.example.util.DateTimeUtils
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel
import java.util.Locale

@Composable
fun MilkProteinWaterScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    initialTab: Int = 0, // 0 = Water, 1 = Milk, 2 = Protein
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }

    // Water state
    var waterRange by remember { mutableIntStateOf(0) }
    var showCustomBottle by remember { mutableStateOf(false) }
    var showWaterTargetDialog by remember { mutableStateOf(false) }
    var editingWater by remember { mutableStateOf<WaterEntry?>(null) }

    // Milk state
    var milkRange by remember { mutableIntStateOf(0) }
    var showMilkDialog by remember { mutableStateOf(false) }
    var editingMilk by remember { mutableStateOf<MilkEntry?>(null) }
    var activeReminderDialogType by remember { mutableStateOf<DrinkReminderType?>(null) }
    val isHindi = uiState.profile?.language == "hi"

    // Protein state
    var proteinRange by remember { mutableIntStateOf(0) }
    var showProteinEditor by remember { mutableStateOf(false) }
    var editingProtein by remember { mutableStateOf<ProteinEntry?>(null) }

    val today = DateTimeUtils.todayDate()
    val waterTargetMl = uiState.profile?.waterTargetMl ?: 2500L

    BhindlaMoodBackdrop(showBottomLeaves = true) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BhindlaTopBar(
                    title = "Health Tracker",
                    subtitle = when (selectedTab) {
                        0 -> "Water • Stored separately"
                        1 -> "Milk • Stored separately"
                        else -> "Protein • Stored separately"
                    },
                    onBack = onBack,
                    actions = {
                        if (selectedTab == 0) {
                            IconButton(onClick = { showWaterTargetDialog = true }) {
                                Icon(Icons.Default.Tune, contentDescription = "Adjust water target")
                            }
                        }
                        IconButton(onClick = {
                            when (selectedTab) {
                                0 -> activeReminderDialogType = DrinkReminderType.WATER
                                1 -> activeReminderDialogType = DrinkReminderType.MILK
                                else -> viewModel.scheduleQuickReminder("food", "Protein Reminder", "Log your protein-rich food in Bhindla!", 60L)
                            }
                        }) {
                            Icon(Icons.Default.Notifications, contentDescription = "Custom Reminder")
                        }
                    }
                )
            },
            floatingActionButton = {
                if (selectedTab == 2) {
                    FloatingActionButton(
                        onClick = { editingProtein = null; showProteinEditor = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("protein_add_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Protein")
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Clean pill tab switcher matching Screen 5: Water | Milk | Protein
                BhindlaSegmentedTabs(
                    tabs = listOf("💧 Water", "🥛 Milk", "💪 Protein"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    testTagPrefix = "health_tab"
                )

                when (selectedTab) {
                    0 -> WaterTabBody(
                        uiState = uiState,
                        isHindi = isHindi,
                        rangeTab = waterRange,
                        onRangeChange = { waterRange = it },
                        onQuickBottle = { ml, label -> viewModel.saveWater(null, ml, label) },
                        onOpenCustomBottle = { editingWater = null; showCustomBottle = true },
                        onOpenTargetDialog = { showWaterTargetDialog = true },
                        onOpenReminderDialog = { activeReminderDialogType = DrinkReminderType.WATER },
                        onToggleReminder = { viewModel.toggleDrinkReminder(DrinkReminderType.WATER, it) },
                        onApplyRecommendedWater = { viewModel.updateWaterTarget(it) },
                        onEdit = { editingWater = it; showCustomBottle = true },
                        onDelete = { viewModel.deleteWater(it) }
                    )
                    1 -> MilkTabBody(
                        uiState = uiState,
                        isHindi = isHindi,
                        rangeTab = milkRange,
                        onRangeChange = { milkRange = it },
                        onQuickAdd = { ml -> viewModel.saveMilk(null, ml) },
                        onOpenCustom = { editingMilk = null; showMilkDialog = true },
                        onOpenReminderDialog = { activeReminderDialogType = DrinkReminderType.MILK },
                        onToggleReminder = { viewModel.toggleDrinkReminder(DrinkReminderType.MILK, it) },
                        onEdit = { editingMilk = it; showMilkDialog = true },
                        onDelete = { viewModel.deleteMilk(it) }
                    )
                    else -> ProteinTabBody(
                        uiState = uiState,
                        rangeTab = proteinRange,
                        onRangeChange = { proteinRange = it },
                        onApplyRecommendedProtein = { viewModel.updateProteinTarget(it) },
                        onEdit = { editingProtein = it; showProteinEditor = true },
                        onDelete = { viewModel.deleteProtein(it) }
                    )
                }
            }
        }
    }

    if (showProteinEditor) {
        CombinedProteinEditorDialog(
            existing = editingProtein,
            onDismiss = { showProteinEditor = false },
            onSave = { name, cat, qty, unit, proteinG, manual ->
                viewModel.saveProtein(
                    existingId = editingProtein?.id,
                    foodName = name,
                    foodCategory = cat,
                    quantity = qty,
                    unit = unit,
                    proteinGrams = proteinG,
                    manualOverride = manual,
                    entryTime = editingProtein?.entryTime ?: DateTimeUtils.nowTime(),
                    recordDate = editingProtein?.recordDate ?: today
                )
                showProteinEditor = false
            }
        )
    }

    if (showMilkDialog) {
        var mlText by remember { mutableStateOf((editingMilk?.amountMl ?: 300L).toString()) }
        var notes by remember { mutableStateOf(editingMilk?.notes ?: "") }
        AlertDialog(
            onDismissRequest = { showMilkDialog = false },
            title = { Text(if (editingMilk == null) "Custom Milk Quantity" else "Edit Milk Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = mlText,
                        onValueChange = { mlText = it.filter(Char::isDigit) },
                        label = { Text("Quantity (ml)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (e.g., Warm turmeric milk)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val ml = mlText.toLongOrNull()?.coerceIn(1L, 10000L) ?: 200L
                    viewModel.saveMilk(editingMilk?.id, ml, editingMilk?.entryTime ?: DateTimeUtils.nowTime(), notes, editingMilk?.recordDate ?: today)
                    showMilkDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showMilkDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showCustomBottle) {
        var mlText by remember { mutableStateOf((editingWater?.amountMl ?: 350L).toString()) }
        var labelText by remember { mutableStateOf(editingWater?.bottleLabel ?: "Custom Bottle") }
        AlertDialog(
            onDismissRequest = { showCustomBottle = false },
            title = { Text(if (editingWater == null) "Custom Bottle Size" else "Edit Water Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = mlText,
                        onValueChange = { mlText = it.filter(Char::isDigit) },
                        label = { Text("Amount (ml)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { labelText = it },
                        label = { Text("Bottle Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val ml = mlText.toLongOrNull()?.coerceIn(1L, 10000L) ?: 250L
                    viewModel.saveWater(editingWater?.id, ml, labelText.ifBlank { "$ml ml" }, editingWater?.entryTime ?: DateTimeUtils.nowTime(), editingWater?.recordDate ?: today)
                    showCustomBottle = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCustomBottle = false }) { Text(strings.cancel) } }
        )
    }

    if (showWaterTargetDialog) {
        var targetText by remember { mutableStateOf(waterTargetMl.toString()) }
        AlertDialog(
            onDismissRequest = { showWaterTargetDialog = false },
            title = { Text("Daily Water Target (ml)") },
            text = {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter(Char::isDigit) },
                    label = { Text("Target in ml (e.g., 2500 or 3000)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val t = targetText.toLongOrNull()?.coerceIn(500L, 10000L) ?: 2500L
                    viewModel.updateWaterTarget(t)
                    showWaterTargetDialog = false
                }) { Text("Update Target") }
            },
            dismissButton = { TextButton(onClick = { showWaterTargetDialog = false }) { Text(strings.cancel) } }
        )
    }

    activeReminderDialogType?.let { reminderType ->
        val config = if (reminderType == DrinkReminderType.WATER) uiState.waterReminder else uiState.milkReminder
        CustomDrinkReminderDialog(
            initialConfig = config,
            isHindi = isHindi,
            onDismiss = { activeReminderDialogType = null },
            onSave = { updated ->
                viewModel.saveDrinkReminder(updated)
                activeReminderDialogType = null
            },
            onTestNotification = { preview ->
                viewModel.sendTestDrinkReminder(preview)
            }
        )
    }
}

@Composable
private fun WaterTabBody(
    uiState: BhindlaUiState,
    isHindi: Boolean,
    rangeTab: Int,
    onRangeChange: (Int) -> Unit,
    onQuickBottle: (Long, String) -> Unit,
    onOpenCustomBottle: () -> Unit,
    onOpenTargetDialog: () -> Unit,
    onOpenReminderDialog: () -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onApplyRecommendedWater: (Long) -> Unit,
    onEdit: (WaterEntry) -> Unit,
    onDelete: (String) -> Unit
) {
    val moodColors = LocalBhindlaMoodColors.current
    val plan = uiState.dailyHealthPlan
    val today = DateTimeUtils.todayDate()
    val targetMl = uiState.profile?.waterTargetMl ?: 2500L
    val todayMl = uiState.todayWaterMl
    val fillRatio = (todayMl.toFloat() / targetMl.coerceAtLeast(250L).toFloat()).coerceIn(0f, 1f)
    val pctDone = (fillRatio * 100).toInt().coerceIn(0, 100)
    val todayLitres = String.format(Locale.US, "%.2f", todayMl / 1000.0)
    val targetLitres = String.format(Locale.US, "%.1f", targetMl / 1000.0)

    var selectedBottleMl by remember { mutableLongStateOf(250L) }
    var selectedBottleLabel by remember { mutableStateOf("250 ml") }

    val filtered = remember(uiState.waterEntries, rangeTab) {
        when (rangeTab) {
            0 -> uiState.waterEntries.filter { it.recordDate == today }
            1 -> uiState.waterEntries.filter { it.recordDate >= DateTimeUtils.daysAgoDate(6) }
            else -> uiState.waterEntries.filter { it.recordDate.take(7) == today.take(7) }
        }
    }
    val last7 = DateTimeUtils.lastNDates(7)
    val chartVals = last7.map { d -> uiState.waterEntries.filter { it.recordDate == d }.sumOf { it.amountMl }.toFloat() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Side-by-Side Cute Water Bottle (with Heart!) + Gradient Circular Ring (Matching Screen 5!)
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    HeartWaterBottleCanvas(progress = fillRatio)
                    Spacer(Modifier.width(12.dp))
                    WaterGradientProgressRing(
                        progress = fillRatio,
                        mlText = "$todayMl ml",
                        litresText = "($todayLitres L)",
                        targetText = "/ $targetLitres L Target",
                        onClickTarget = onOpenTargetDialog
                    )
                }
            }
        }

        // Custom Water Reminder Card
        item {
            DrinkReminderStatusCard(
                config = uiState.waterReminder,
                isHindi = isHindi,
                onToggleEnabled = onToggleReminder,
                onOpenCustomize = onOpenReminderDialog
            )
        }

        // Personalized Height/Weight Water Recommendation Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "💧 Recommended: ${plan.recommendedWaterMl} ml (${plan.recommendedWaterGlasses} glasses)/day",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        if (targetMl != plan.recommendedWaterMl) {
                            Surface(
                                onClick = { onApplyRecommendedWater(plan.recommendedWaterMl) },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("water_apply_recommended_goal")
                            ) {
                                Text(
                                    text = "Set Goal",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = plan.waterTipEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = plan.waterTipHi,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // 5 Rounded Bottle Selection Cards (250ml, 500ml, 750ml, 1L, + Custom) matching Screen 5!
        item {
            val presets = listOf(
                250L to "250ml",
                500L to "500ml",
                750L to "750ml",
                1000L to "1L"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (ml, shortLabel) ->
                    val isSelected = selectedBottleMl == ml
                    Surface(
                        onClick = {
                            selectedBottleMl = ml
                            selectedBottleLabel = shortLabel
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else moodColors.cardGlass,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(74.dp)
                            .testTag("water_bottle_$ml")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.WaterDrop,
                                contentDescription = shortLabel,
                                tint = BhindlaSkyAccent,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Surface(
                    onClick = onOpenCustomBottle,
                    shape = RoundedCornerShape(16.dp),
                    color = moodColors.cardGlass,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(74.dp)
                        .testTag("water_custom_bottle")
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Custom",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Custom",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Warm Golden Progress Banner ("🏆 Good! You are X% done today!") matching Screen 5
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (moodColors.isDark) Color(0xFF3E3012) else Color(0xFFFFF2C6),
                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (pctDone >= 100) "🏆 Amazing! You reached 100% of your water goal!"
                    else "🏆 Good! You are $pctDone% done today!",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (moodColors.isDark) Color(0xFFFDE68A) else Color(0xFF5A3700),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp)
                )
            }
        }

        // Full-Width Primary "Add Water" Pill Button matching Screen 5!
        item {
            Button(
                onClick = { onQuickBottle(selectedBottleMl, selectedBottleLabel) },
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("water_add_primary_btn")
            ) {
                Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Add Water ($selectedBottleLabel)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Today's Summary Card (matching Screen 5 bottom card)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Today's Summary",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$todayMl ml  •  $todayLitres L",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    RequirementSideBadge(
                        title = "Daily Req",
                        requirementText = "${plan.recommendedWaterMl} ml",
                        bodyMeta = "${plan.heightCm.toInt()}cm • ${plan.weightKg.toInt()}kg",
                        accentColor = BhindlaSkyAccent
                    )
                    TextButton(onClick = onOpenTargetDialog) {
                        Text("Goal")
                    }
                }
            }
        }

        item { PeriodRangeChips(rangeTab, listOf("Daily", "Weekly", "Monthly"), onRangeChange) }

        if (rangeTab >= 1) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass)
                ) {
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
                    subtitle = "Select a bottle size and tap Add Water above."
                )
            }
        } else {
            items(filtered, key = { it.id }) { entry ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass)
                ) {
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
                            IconButton(onClick = { onEdit(entry) }) { Icon(Icons.Default.Edit, contentDescription = "Edit water") }
                            IconButton(onClick = { onDelete(entry.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete water", tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(36.dp)) }
    }
}

@Composable
private fun HeartWaterBottleCanvas(progress: Float) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "heartBottleFill"
    )
    Box(modifier = Modifier.size(width = 88.dp, height = 148.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Bottle Cap
            val capW = w * 0.42f
            val capH = h * 0.11f
            val capLeft = (w - capW) / 2f
            drawRoundRect(
                color = Color(0xFF1D4ED8),
                topLeft = Offset(capLeft, 0f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            // Bottle Neck
            val neckW = w * 0.56f
            val neckH = h * 0.08f
            drawRoundRect(
                color = Color(0xFF93C5FD),
                topLeft = Offset((w - neckW) / 2f, capH - 2.dp.toPx()),
                size = Size(neckW, neckH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            // Bottle Body
            val bodyTop = capH + neckH - 4.dp.toPx()
            val bodyH = h - bodyTop
            drawRoundRect(
                color = Color(0xFFE0F2FE),
                topLeft = Offset(0f, bodyTop),
                size = Size(w, bodyH),
                cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
            )
            // Animated water fill
            val fillH = ((bodyH - 8.dp.toPx()) * animated.coerceAtLeast(0.18f))
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF60A5FA), Color(0xFF2563EB))),
                topLeft = Offset(4.dp.toPx(), bodyTop + bodyH - 4.dp.toPx() - fillH),
                size = Size(w - 8.dp.toPx(), fillH),
                cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
            )
            // Bottle glossy outline
            drawRoundRect(
                color = Color(0xFF2563EB),
                topLeft = Offset(0f, bodyTop),
                size = Size(w, bodyH),
                cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                style = Stroke(width = 2.5.dp.toPx())
            )
            // Cute white heart in the center of the water bottle (matching Screen 5!)
            val cx = w / 2f
            val cy = bodyTop + bodyH * 0.54f
            val r = 11.dp.toPx()
            val heartPath = Path().apply {
                moveTo(cx, cy + r * 0.85f)
                cubicTo(cx - r * 1.4f, cy + r * 0.1f, cx - r * 1.2f, cy - r * 0.9f, cx, cy - r * 0.25f)
                cubicTo(cx + r * 1.2f, cy - r * 0.9f, cx + r * 1.4f, cy + r * 0.1f, cx, cy + r * 0.85f)
                close()
            }
            drawPath(heartPath, color = Color.White.copy(alpha = 0.92f))
        }
    }
}

@Composable
private fun WaterGradientProgressRing(
    progress: Float,
    mlText: String,
    litresText: String,
    targetText: String,
    onClickTarget: () -> Unit
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "waterGradRing"
    )
    Box(
        modifier = Modifier
            .size(152.dp)
            .clickable(onClick = onClickTarget),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = Color(0xFFD6E9FF),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFF4ADE80),
                        Color(0xFF38BDF8),
                        Color(0xFF60A5FA),
                        Color(0xFF4ADE80)
                    )
                ),
                startAngle = -90f,
                sweepAngle = 360f * animated.coerceAtLeast(0.03f),
                useCenter = false,
                style = stroke
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = mlText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = litresText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = targetText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MilkTabBody(
    uiState: BhindlaUiState,
    isHindi: Boolean,
    rangeTab: Int,
    onRangeChange: (Int) -> Unit,
    onQuickAdd: (Long) -> Unit,
    onOpenCustom: () -> Unit,
    onOpenReminderDialog: () -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onEdit: (MilkEntry) -> Unit,
    onDelete: (String) -> Unit
) {
    val moodColors = LocalBhindlaMoodColors.current
    val today = DateTimeUtils.todayDate()
    val filtered = remember(uiState.milkEntries, rangeTab) {
        when (rangeTab) {
            0 -> uiState.milkEntries.filter { it.recordDate == today }
            1 -> uiState.milkEntries.filter { it.recordDate >= DateTimeUtils.daysAgoDate(6) }
            else -> uiState.milkEntries.filter { it.recordDate.take(7) == today.take(7) }
        }
    }
    val totalMl = filtered.sumOf { it.amountMl }
    val last7 = DateTimeUtils.lastNDates(7)
    val chartVals = last7.map { d -> uiState.milkEntries.filter { it.recordDate == d }.sumOf { it.amountMl }.toFloat() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val plan = uiState.dailyHealthPlan
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = when (rangeTab) { 0 -> "Today's Milk Total"; 1 -> "This Week's Milk"; else -> "This Month's Milk" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = DateTimeUtils.formatMlAndLitres(totalMl),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    RequirementSideBadge(
                        title = "Daily Req",
                        requirementText = "${plan.recommendedMilkMl} ml",
                        bodyMeta = "${plan.heightCm.toInt()}cm • ${plan.weightKg.toInt()}kg"
                    )
                }
            }
        }
        item {
            DrinkReminderStatusCard(
                config = uiState.milkReminder,
                isHindi = isHindi,
                onToggleEnabled = onToggleReminder,
                onOpenCustomize = onOpenReminderDialog
            )
        }
        item {
            val plan = uiState.dailyHealthPlan
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "🥛 Daily Milk Plan (${plan.heightCm.toInt()} cm • ${plan.weightKg.toInt()} kg): ${plan.recommendedMilkMl} ml/day",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = plan.milkTipEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = plan.milkTipHi,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }
        item {
            Text("Quick Add Milk", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(100L, 150L, 200L, 250L, 500L).forEach { ml ->
                    Button(
                        onClick = { onQuickAdd(ml) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("milk_quick_$ml")
                    ) {
                        Text("+ $ml ml")
                    }
                }
                OutlinedButton(
                    onClick = onOpenCustom,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("milk_custom_button")
                ) {
                    Text("Custom ml")
                }
            }
        }
        item { PeriodRangeChips(rangeTab, listOf("Daily", "Weekly", "Monthly"), onRangeChange) }
        if (rangeTab >= 1) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("7-Day Milk History (ml)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        SimpleBarChart(
                            labels = last7.map { DateTimeUtils.shortDayLabel(it) },
                            values = chartVals,
                            barColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.LocalDrink,
                    title = "No milk logs yet",
                    subtitle = "Tap 100 ml, 150 ml, 200 ml, 250 ml, 500 ml, or Custom to log milk."
                )
            }
        } else {
            items(filtered, key = { it.id }) { entry ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(DateTimeUtils.formatMlAndLitres(entry.amountMl), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${entry.recordDate} • ${DateTimeUtils.formatTo12Hour(entry.entryTime)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (entry.notes.isNotBlank()) Text(entry.notes, style = MaterialTheme.typography.bodySmall)
                        }
                        Row {
                            IconButton(onClick = { onEdit(entry) }) { Icon(Icons.Default.Edit, contentDescription = "Edit milk") }
                            IconButton(onClick = { onDelete(entry.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete milk", tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(48.dp)) }
    }
}

@Composable
private fun ProteinTabBody(
    uiState: BhindlaUiState,
    rangeTab: Int,
    onRangeChange: (Int) -> Unit,
    onApplyRecommendedProtein: (Long) -> Unit,
    onEdit: (ProteinEntry) -> Unit,
    onDelete: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val moodColors = LocalBhindlaMoodColors.current
    val plan = uiState.dailyHealthPlan
    val today = DateTimeUtils.todayDate()
    val targetG = (uiState.profile?.proteinTargetG ?: 60L).toFloat()
    val filtered = remember(uiState.proteinEntries, rangeTab) {
        when (rangeTab) {
            0 -> uiState.proteinEntries.filter { it.recordDate == today }
            1 -> uiState.proteinEntries.filter { it.recordDate >= DateTimeUtils.daysAgoDate(6) }
            else -> uiState.proteinEntries.filter { it.recordDate.take(7) == today.take(7) }
        }
    }
    val totalG = filtered.sumOf { it.proteinGrams }
    val last7 = DateTimeUtils.lastNDates(7)
    val chartVals = last7.map { d -> uiState.proteinEntries.filter { it.recordDate == d }.sumOf { it.proteinGrams }.toFloat() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { DisclaimerBanner(text = strings.nutritionDisclaimer) }
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Protein Intake", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("${"%.1f".format(totalG)} g", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        }
                        RequirementSideBadge(
                            title = "Daily Req",
                            requirementText = "${plan.recommendedProteinG} g/day",
                            bodyMeta = "${plan.heightCm.toInt()}cm • ${plan.weightKg.toInt()}kg",
                            accentColor = BhindlaMintAccent
                        )
                    }
                    if (rangeTab == 0) {
                        LinearProgressIndicator(
                            progress = { (uiState.todayProteinG.toFloat() / targetG).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text("Daily Goal: ${targetG.toInt()}g (manual corrections supported)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "💪 Recommended: ~${plan.recommendedProteinG} g/day (${plan.weightKg.toInt()} kg)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        if (targetG.toLong() != plan.recommendedProteinG) {
                            Surface(
                                onClick = { onApplyRecommendedProtein(plan.recommendedProteinG) },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("protein_apply_recommended_goal")
                            ) {
                                Text(
                                    text = "Set ${plan.recommendedProteinG}g",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = plan.proteinTipEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = plan.proteinTipHi,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }
        item { PeriodRangeChips(rangeTab, listOf("Daily", "Weekly", "Monthly"), onRangeChange) }
        if (rangeTab >= 1) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("7-Day Protein Trend (g)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        SimpleBarChart(
                            labels = last7.map { DateTimeUtils.shortDayLabel(it) },
                            values = chartVals,
                            barColor = BhindlaMintAccent,
                            targetValue = targetG,
                            unitSuffix = "g"
                        )
                    }
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.FitnessCenter,
                    title = "No protein entries yet",
                    subtitle = "Tap + to record paneer, pulses, milk, curd, soya, nuts, or any protein-rich food."
                )
            }
        } else {
            items(filtered, key = { it.id }) { entry ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.foodName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${entry.quantity} ${entry.unit} • ${entry.recordDate} • ${DateTimeUtils.formatTo12Hour(entry.entryTime)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "~${"%.1f".format(entry.proteinGrams)} g protein${if (entry.manualOverride) " (manual)" else " (est.)"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row {
                            IconButton(onClick = { onEdit(entry) }) { Icon(Icons.Default.Edit, contentDescription = "Edit protein") }
                            IconButton(onClick = { onDelete(entry.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete protein", tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun CombinedProteinEditorDialog(
    existing: ProteinEntry?,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, String, Double, Boolean) -> Unit
) {
    var selectedRef by remember { mutableStateOf(NutritionDatabase.proteinFoods.first()) }
    var foodName by remember { mutableStateOf(existing?.foodName ?: selectedRef.name) }
    var category by remember { mutableStateOf(existing?.foodCategory ?: selectedRef.category) }
    var unit by remember { mutableStateOf(existing?.unit ?: selectedRef.unit) }
    var qtyText by remember { mutableStateOf((existing?.quantity ?: selectedRef.referenceAmount).toString()) }
    var manualProteinText by remember {
        mutableStateOf(
            if (existing != null) "%.1f".format(existing.proteinGrams)
            else "%.1f".format(selectedRef.proteinPerRefGrams)
        )
    }
    var manualOverride by remember { mutableStateOf(existing?.manualOverride ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Log Protein Food" else "Edit Protein Entry") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text("Pick from Nutrition Reference:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                items(NutritionDatabase.proteinFoods.take(12)) { itemRef ->
                    val isSel = foodName == itemRef.name
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = if (isSel) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedRef = itemRef
                                foodName = itemRef.name
                                category = itemRef.category
                                unit = itemRef.unit
                                qtyText = itemRef.referenceAmount.toString()
                                manualProteinText = "%.1f".format(itemRef.proteinPerRefGrams)
                                manualOverride = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${itemRef.name} (${itemRef.category})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text("${itemRef.proteinPerRefGrams}g / ${itemRef.referenceAmount.toInt()}${itemRef.unit}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                item {
                    OutlinedTextField(value = foodName, onValueChange = { foodName = it }, label = { Text("Food Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = {
                                qtyText = it
                                val q = it.toDoubleOrNull()
                                if (q != null && !manualOverride) {
                                    manualProteinText = "%.1f".format(selectedRef.estimateProtein(q))
                                }
                            },
                            label = { Text("Qty ($unit)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = manualProteinText,
                            onValueChange = {
                                manualProteinText = it
                                manualOverride = true
                            },
                            label = { Text("Protein (g)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val q = qtyText.toDoubleOrNull()?.coerceAtLeast(0.1) ?: 100.0
                val p = manualProteinText.toDoubleOrNull()?.coerceIn(0.0, 1000.0) ?: 0.0
                onSave(foodName.ifBlank { "Protein Food" }, category, q, unit, p, manualOverride)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
