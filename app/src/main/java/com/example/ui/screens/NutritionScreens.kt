package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restaurant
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.FoodEntry
import com.example.data.model.FoodUnit
import com.example.data.model.MealCategory
import com.example.data.model.MilkEntry
import com.example.data.model.NutritionDatabase
import com.example.data.model.ProteinEntry
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PeriodRangeChips
import com.example.ui.components.SimpleBarChart
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BhindlaAmberAccent
import com.example.ui.theme.BhindlaMintAccent
import com.example.ui.theme.BhindlaPurple
import com.example.util.DateTimeUtils
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel
import java.io.File

// --- FOOD TRACKER SCREEN ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodTrackerScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedCategory by remember { mutableStateOf("ALL") }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FoodEntry?>(null) }

    val filtered = remember(uiState.foodEntries, selectedCategory) {
        if (selectedCategory == "ALL") uiState.foodEntries
        else uiState.foodEntries.filter { it.category == selectedCategory }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = strings.foodTracker,
                subtitle = "${uiState.foodEntries.count { it.recordDate == DateTimeUtils.todayDate() }} meals logged today",
                onBack = onBack,
                actions = {
                    IconButton(onClick = {
                        viewModel.scheduleQuickReminder("food", "Meal Reminder", "Don't forget to log your meal in Bhindla!", 60L)
                    }) {
                        Icon(Icons.Default.Notifications, contentDescription = "Food Reminder")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showEditor = true },
                modifier = Modifier.testTag("food_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add food")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val plan = uiState.dailyHealthPlan
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("food_daily_plan_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🍽️ Daily Healthy Diet Plan",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "~${plan.recommendedCalories} kcal/day",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "BMI ${plan.bmiFormatted} (${plan.bmiCategoryEn} / ${plan.bmiCategoryHi}) • Healthy weight: ${plan.healthyWeightMinKg}–${plan.healthyWeightMaxKg} kg",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = plan.dietTipEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = plan.dietTipHi,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            item {
                val primaryMeals = listOf(
                    MealCategory.BREAKFAST,
                    MealCategory.LUNCH,
                    MealCategory.EVENING_SNACKS,
                    MealCategory.DINNER
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedCategory == "ALL", onClick = { selectedCategory = "ALL" }, label = { Text("All") })
                    primaryMeals.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.name,
                            onClick = { selectedCategory = cat.name },
                            label = { Text(cat.labelEn) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Restaurant,
                        title = "No food entries yet",
                        subtitle = "Log Breakfast, Lunch, Evening Snacks, or Dinner with quantity, unit, notes, and optional photo."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    val cat = MealCategory.fromRaw(entry.category)
                    val unit = FoodUnit.fromRaw(entry.unit)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!entry.photoUri.isNullOrBlank()) {
                                val model: Any = if (entry.photoUri.startsWith("/")) File(entry.photoUri) else entry.photoUri
                                AsyncImage(
                                    model = model,
                                    contentDescription = entry.foodName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(BhindlaAmberAccent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Restaurant, contentDescription = null, tint = BhindlaAmberAccent)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${cat.labelEn} • ${entry.recordDate} ${entry.mealTime}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BhindlaAmberAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(entry.foodName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${entry.quantity} ${unit.labelEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (entry.notes.isNotBlank()) {
                                    Text(entry.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column {
                                IconButton(onClick = { editing = entry; showEditor = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit food")
                                }
                                IconButton(onClick = { viewModel.deleteFood(entry.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete food", tint = MaterialTheme.colorScheme.error)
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
        FoodEditorDialog(
            existing = editing,
            onDismiss = { showEditor = false },
            onSave = { cat, name, qty, unit, time, notes, photoPath ->
                viewModel.saveFood(
                    existingId = editing?.id,
                    category = cat,
                    foodName = name,
                    quantity = qty,
                    unit = unit,
                    mealTime = time,
                    notes = notes,
                    photoUri = photoPath,
                    recordDate = editing?.recordDate ?: DateTimeUtils.todayDate()
                )
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodEditorDialog(
    existing: FoodEntry?,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, String, String, String, String?) -> Unit
) {
    val context = LocalContext.current
    var category by remember { mutableStateOf(existing?.category ?: MealCategory.BREAKFAST.name) }
    var foodName by remember { mutableStateOf(existing?.foodName ?: "") }
    var qtyText by remember { mutableStateOf((existing?.quantity ?: 1.0).toString()) }
    var unit by remember { mutableStateOf(existing?.unit ?: FoodUnit.BOWLS.name) }
    var mealTime by remember { mutableStateOf(existing?.mealTime ?: DateTimeUtils.nowTime()) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var photoPath by remember { mutableStateOf(existing?.photoUri) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoPath = DateTimeUtils.copyPickedPhotoToInternal(context, uri, "food")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Log Food Entry" else "Edit Food Entry") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    val primaryMeals = listOf(
                        MealCategory.BREAKFAST,
                        MealCategory.LUNCH,
                        MealCategory.EVENING_SNACKS,
                        MealCategory.DINNER
                    )
                    Text("Meal Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        primaryMeals.forEach { cat ->
                            FilterChip(selected = category == cat.name, onClick = { category = cat.name }, label = { Text(cat.labelEn) })
                        }
                    }
                }
                item {
                    OutlinedTextField(value = foodName, onValueChange = { foodName = it }, label = { Text("Food Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("Quantity") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = mealTime, onValueChange = { mealTime = it }, label = { Text("Time (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Text("Measurement Unit", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FoodUnit.entries.forEach { u ->
                            FilterChip(selected = unit == u.name, onClick = { unit = u.name }, label = { Text(u.labelEn) })
                        }
                    }
                }
                item {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(if (photoPath == null) "Attach Food Photo" else "Photo Attached (Tap to Change)")
                    }
                }
                item {
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Optional Notes") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (foodName.isNotBlank()) {
                    val q = qtyText.toDoubleOrNull()?.coerceAtLeast(0.1) ?: 1.0
                    onSave(category, foodName, q, unit, mealTime.ifBlank { DateTimeUtils.nowTime() }, notes, photoPath)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// --- MILK TRACKER SCREEN ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MilkTrackerScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var rangeTab by remember { mutableIntStateOf(0) } // 0=Today, 1=Week, 2=Month
    var showCustomDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MilkEntry?>(null) }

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

    Scaffold(
        topBar = {
            BhindlaTopBar(
                title = strings.milkTracker,
                subtitle = "Kept separate from water intake",
                onBack = onBack,
                actions = {
                    IconButton(onClick = {
                        viewModel.scheduleQuickReminder("milk", "Milk Reminder", "Time for your milk glass!", 60L)
                    }) {
                        Icon(Icons.Default.Notifications, contentDescription = "Milk Reminder")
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
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = when (rangeTab) { 0 -> "Today's Milk Total"; 1 -> "This Week's Total"; else -> "This Month's Total" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = DateTimeUtils.formatMlAndLitres(totalMl),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Quick-add buttons: 100, 150, 200, 250, 500 ml + Custom
            item {
                Text("Quick Add Milk", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(100L, 150L, 200L, 250L, 500L).forEach { ml ->
                        Button(
                            onClick = { viewModel.saveMilk(null, ml) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("milk_quick_$ml")
                        ) {
                            Text("+ $ml ml")
                        }
                    }
                    OutlinedButton(
                        onClick = { editing = null; showCustomDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("milk_custom_button")
                    ) {
                        Text("Custom ml")
                    }
                }
            }

            item {
                PeriodRangeChips(rangeTab, listOf("Daily", "Weekly", "Monthly")) { rangeTab = it }
            }

            if (rangeTab >= 1) {
                item {
                    Card(shape = RoundedCornerShape(20.dp)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("7-Day Milk History (ml)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            SimpleBarChart(
                                labels = last7.map { DateTimeUtils.shortDayLabel(it) },
                                values = chartVals,
                                barColor = BhindlaPurple
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.LocalDrink,
                        title = "No milk logs for this period",
                        subtitle = "Tap any quick-add button above to record milk consumption."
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
                                Text("${entry.recordDate} • ${entry.entryTime}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (entry.notes.isNotBlank()) {
                                    Text(entry.notes, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Row {
                                IconButton(onClick = { editing = entry; showCustomDialog = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit milk")
                                }
                                IconButton(onClick = { viewModel.deleteMilk(entry.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete milk", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }

    if (showCustomDialog) {
        var mlText by remember { mutableStateOf((editing?.amountMl ?: 300L).toString()) }
        var notes by remember { mutableStateOf(editing?.notes ?: "") }
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text(if (editing == null) "Custom Milk Quantity" else "Edit Milk Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = mlText, onValueChange = { mlText = it.filter(Char::isDigit) }, label = { Text("Quantity (ml)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (e.g., Warm turmeric milk)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val ml = mlText.toLongOrNull()?.coerceIn(1L, 10000L) ?: 200L
                    viewModel.saveMilk(editing?.id, ml, editing?.entryTime ?: DateTimeUtils.nowTime(), notes, editing?.recordDate ?: today)
                    showCustomDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") } }
        )
    }
}

// --- PROTEIN TRACKER SCREEN ---

@Composable
fun ProteinTrackerScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var rangeTab by remember { mutableIntStateOf(0) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ProteinEntry?>(null) }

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

    Scaffold(
        topBar = {
            BhindlaTopBar(
                title = strings.proteinTracker,
                subtitle = "Today: ${"%.1f".format(uiState.todayProteinG)}g / ${targetG.toInt()}g",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showEditor = true },
                modifier = Modifier.testTag("protein_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Log Protein")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DisclaimerBanner(text = strings.nutritionDisclaimer)
            }
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Estimated Protein Intake", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${"%.1f".format(totalG)} g", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BhindlaMintAccent)
                        }
                        if (rangeTab == 0) {
                            LinearProgressIndicator(
                                progress = { (uiState.todayProteinG.toFloat() / targetG).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                                color = BhindlaMintAccent
                            )
                            Text("Daily Goal: ${targetG.toInt()}g (editable in Settings)", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            item { PeriodRangeChips(rangeTab, listOf("Daily", "Weekly", "Monthly")) { rangeTab = it } }
            if (rangeTab >= 1) {
                item {
                    Card(shape = RoundedCornerShape(20.dp)) {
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
                        subtitle = "Log paneer, dal, milk, curd, soya, nuts, or any food with automatic protein estimation and manual adjustment."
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.foodName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${entry.quantity} ${entry.unit} • ${entry.foodCategory} • ${entry.recordDate} ${entry.entryTime}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "~${"%.1f".format(entry.proteinGrams)} g protein${if (entry.manualOverride) " (manual)" else " (est.)"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BhindlaMintAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row {
                                IconButton(onClick = { editing = entry; showEditor = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit protein")
                                }
                                IconButton(onClick = { viewModel.deleteProtein(entry.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete protein", tint = MaterialTheme.colorScheme.error)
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
        ProteinEditorDialog(
            existing = editing,
            onDismiss = { showEditor = false },
            onSave = { name, cat, qty, unit, proteinG, manual ->
                viewModel.saveProtein(
                    existingId = editing?.id,
                    foodName = name,
                    foodCategory = cat,
                    quantity = qty,
                    unit = unit,
                    proteinGrams = proteinG,
                    manualOverride = manual,
                    entryTime = editing?.entryTime ?: DateTimeUtils.nowTime(),
                    recordDate = editing?.recordDate ?: today
                )
                showEditor = false
            }
        )
    }
}

@Composable
private fun ProteinEditorDialog(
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
                            Text("${itemRef.proteinPerRefGrams}g / ${itemRef.referenceAmount.toInt()}${itemRef.unit}", style = MaterialTheme.typography.labelSmall, color = BhindlaMintAccent)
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
