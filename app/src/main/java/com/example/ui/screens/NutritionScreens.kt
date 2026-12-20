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
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.CustomFoodCatalogStore
import com.example.data.model.FoodEntry
import com.example.data.model.FoodNutritionCodec
import com.example.data.model.FoodUnit
import com.example.data.model.FoodVisualGroup
import com.example.data.model.IndianFoodCatalog
import com.example.data.model.MealCategory
import com.example.data.model.MilkEntry
import com.example.data.model.NutritionDatabase
import com.example.data.model.ProteinEntry
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ManualTime12HourStringField
import com.example.ui.components.PeriodRangeChips
import com.example.ui.components.RequirementSideBadge
import com.example.ui.components.SimpleBarChart
import com.example.alarm.DrinkReminderType
import com.example.ui.components.CustomDrinkReminderDialog
import com.example.ui.components.DrinkReminderStatusCard
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BhindlaAmberAccent
import com.example.ui.theme.BhindlaMintAccent
import com.example.ui.theme.BhindlaPurple
import com.example.util.DateTimeUtils
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel
import java.io.File
import java.util.Calendar

// --- FOOD TRACKER SCREEN ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodTrackerScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isHindi = uiState.profile?.language == "hi"
    val today = DateTimeUtils.todayDate()

    val defaultMeal = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 11 -> MealCategory.BREAKFAST
            hour < 16 -> MealCategory.LUNCH
            hour < 19 -> MealCategory.EVENING_SNACKS
            else -> MealCategory.DINNER
        }
    }

    var activeMeal by remember { mutableStateOf(defaultMeal) }
    var listFilterCategory by remember { mutableStateOf("ALL") }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FoodEntry?>(null) }
    var activeQuickGroup by remember { mutableStateOf<FoodVisualGroup?>(null) }
    var showQuickAddAnyDialog by remember { mutableStateOf(false) }
    var showMilkReminderDialog by remember { mutableStateOf(false) }

    val customItems by remember { CustomFoodCatalogStore.observe(context) }.collectAsState()
    val summary = remember(uiState.foodEntries, today) {
        FoodNutritionCodec.summarizeDay(uiState.foodEntries, today)
    }

    val filtered = remember(uiState.foodEntries, listFilterCategory, today) {
        val todaysFirst = uiState.foodEntries.sortedByDescending { it.recordDate == today }
        if (listFilterCategory == "ALL") todaysFirst
        else todaysFirst.filter { it.category == listFilterCategory }
    }

    fun logQuickSubmission(sub: QuickLogSubmission, syncMilkMl: Long? = null) {
        val nowTime = DateTimeUtils.nowTime()
        val displayName = if (isHindi) sub.item.nameHi else sub.item.nameEn
        val encodedNotes = FoodNutritionCodec.buildNotes(
            group = sub.item.group,
            kcal = sub.calories,
            proteinG = sub.proteinG,
            sugarG = sub.sugarG,
            portionDesc = sub.portionLabel
        )
        viewModel.saveFood(
            existingId = null,
            category = activeMeal.name,
            foodName = displayName,
            quantity = sub.quantity,
            unit = sub.item.unit.name,
            mealTime = nowTime,
            notes = encodedNotes,
            photoUri = null,
            recordDate = today
        )
        if (syncMilkMl != null && syncMilkMl > 0L) {
            viewModel.saveMilk(
                existingId = null,
                amountMl = syncMilkMl,
                entryTime = nowTime,
                notes = "$displayName (${sub.portionLabel})",
                recordDate = today
            )
        }
        if (sub.item.group == FoodVisualGroup.PROTEIN && sub.proteinG > 0.0) {
            viewModel.saveProtein(
                existingId = null,
                foodName = displayName,
                foodCategory = "Food Tracker",
                quantity = sub.quantity,
                unit = sub.item.unitLabelEn,
                proteinGrams = sub.proteinG,
                manualOverride = false,
                entryTime = nowTime,
                recordDate = today
            )
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = if (isHindi) "भोजन, दूध, फल व पोषण" else "Food, Milk & Nutrition",
                subtitle = "${summary.totalCalories} kcal today • ${summary.loggedMeals.size} meals ticked",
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
                Icon(Icons.Default.Add, contentDescription = "Add custom food")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Height & Weight Daily Requirement + Live Calorie Progress Banner
            item {
                val plan = uiState.dailyHealthPlan
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("food_daily_plan_card")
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
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isHindi) "🍽️ आज की कैलोरी व दैनिक ज़रूरत" else "🍽️ Today's Calories & Daily Need",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "🔥 ${summary.totalCalories} kcal  •  💪 ${"%.0f".format(summary.totalProteinG)}g prot  •  🍬 ${"%.0f".format(summary.totalSugarG)}g sugar",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            RequirementSideBadge(
                                title = "Daily Req",
                                requirementText = "~${plan.recommendedCalories} kcal",
                                bodyMeta = "${plan.heightCm.toInt()}cm • ${plan.weightKg.toInt()}kg",
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                        Text(
                            text = if (isHindi) plan.dietTipHi else plan.dietTipEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f)
                        )
                    }
                }
            }

            // Custom Milk Reminder Card (accessible directly on "milk" / "food" screen)
            item {
                DrinkReminderStatusCard(
                    config = uiState.milkReminder,
                    isHindi = isHindi,
                    onToggleEnabled = { enabled ->
                        viewModel.toggleDrinkReminder(DrinkReminderType.MILK, enabled)
                    },
                    onOpenCustomize = { showMilkReminderDialog = true }
                )
            }

            // 2. Tickable Meal Cards: Breakfast, Lunch, Evening Snacks, Dinner
            item {
                Text(
                    text = if (isHindi) "1. भोजन का समय चुनें (Tick Status)" else "1. Select Meal (Breakfast / Lunch / Snacks / Dinner)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                MealTickSelectorGrid(
                    selectedMeal = activeMeal,
                    summary = summary,
                    isHindi = isHindi,
                    onSelectMeal = { meal -> activeMeal = meal }
                )
            }

            // 3. Visual Tap-to-Add Food Categories (Tailored per selected Meal)
            item {
                FoodCategoryTapGrid(
                    selectedMeal = activeMeal,
                    isHindi = isHindi,
                    onTapGroup = { group -> activeQuickGroup = group },
                    onAddCustomAny = { showQuickAddAnyDialog = true }
                )
            }

            // 4. Filter & Today's Logged Entries List
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isHindi) "आज के लॉग किए गए भोजन" else "Logged Meals & Items",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val primaryMeals = listOf(
                        MealCategory.BREAKFAST,
                        MealCategory.LUNCH,
                        MealCategory.EVENING_SNACKS,
                        MealCategory.DINNER
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = listFilterCategory == "ALL",
                            onClick = { listFilterCategory = "ALL" },
                            label = { Text(if (isHindi) "सभी" else "All") }
                        )
                        primaryMeals.forEach { cat ->
                            FilterChip(
                                selected = listFilterCategory == cat.name,
                                onClick = { listFilterCategory = cat.name },
                                label = { Text(if (isHindi) cat.labelHi else cat.labelEn) }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Restaurant,
                        title = if (isHindi) "अभी कोई भोजन लॉग नहीं हुआ" else "No food entries yet",
                        subtitle = if (isHindi) {
                            "ऊपर से Breakfast/Lunch/Snacks/Dinner चुनकर रोटी, सब्ज़ी, सलाद, दूध, फल या मिठाई टैप करके जोड़ें।"
                        } else {
                            "Pick a meal above and tap Roti, Sabji, Salad, Milk Glass, Protein, Fruits, or Sweets to log."
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    val cat = MealCategory.fromRaw(entry.category)
                    val unit = FoodUnit.fromRaw(entry.unit)
                    val parsed = remember(entry.id, entry.notes, entry.quantity) {
                        FoodNutritionCodec.parse(entry)
                    }
                    val badgeEmoji = parsed.group?.emoji ?: "🍽️"
                    val accent = parsed.group?.let { Color(it.accentHex) } ?: BhindlaAmberAccent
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
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = badgeEmoji, fontSize = 24.sp)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "${if (isHindi) cat.labelHi else cat.labelEn} • ${entry.recordDate} • ${DateTimeUtils.formatTo12Hour(entry.mealTime)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(entry.foodName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = accent.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = "🔥 ${parsed.calories} kcal",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (parsed.proteinG >= 0.5) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFF0D9488).copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = "💪 ${"%.1f".format(parsed.proteinG)}g",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF0D9488),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (parsed.sugarG >= 0.5) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFF9333EA).copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = "🍬 ${"%.1f".format(parsed.sugarG)}g sugar",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF9333EA),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${FoodNutritionCodec.formatQuantityLabel(entry.quantity)} ${if (isHindi) unit.labelHi else unit.labelEn}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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

            // 5. End-of-screen Complete Meal-wise + Fruit + Sweet/Sugar + Total Daily Calorie Summary Card
            item {
                DailyNutritionBreakdownCard(
                    summary = summary,
                    recommendedCalories = uiState.dailyHealthPlan.recommendedCalories,
                    recommendedProteinG = uiState.dailyHealthPlan.recommendedProteinG.toInt(),
                    isHindi = isHindi
                )
            }

            item { Spacer(Modifier.height(76.dp)) }
        }
    }

    // Active Visual Quick-Logger Dialogs
    when (val group = activeQuickGroup) {
        FoodVisualGroup.ROTI -> {
            RotiTapCounterDialog(
                selectedMeal = activeMeal,
                isHindi = isHindi,
                onDismiss = { activeQuickGroup = null },
                onConfirm = { sub ->
                    logQuickSubmission(sub)
                    activeQuickGroup = null
                }
            )
        }
        FoodVisualGroup.MILK -> {
            MilkGlassPickerDialog(
                selectedMeal = activeMeal,
                isHindi = isHindi,
                onDismiss = { activeQuickGroup = null },
                onConfirm = { sub, mlTotal ->
                    logQuickSubmission(sub, syncMilkMl = mlTotal)
                    activeQuickGroup = null
                }
            )
        }
        FoodVisualGroup.SABJI,
        FoodVisualGroup.DAL,
        FoodVisualGroup.RICE,
        FoodVisualGroup.BREAD,
        FoodVisualGroup.SALAD,
        FoodVisualGroup.PROTEIN,
        FoodVisualGroup.FRUIT,
        FoodVisualGroup.SWEET,
        FoodVisualGroup.BISCUIT,
        FoodVisualGroup.NAMKEEN,
        FoodVisualGroup.MOMO,
        FoodVisualGroup.CHOWMEIN,
        FoodVisualGroup.OTHER_SNACK -> {
            val baseList = remember(group) { IndianFoodCatalog.defaultItemsForGroup(group) }
            val combinedList = remember(baseList, customItems, group) {
                baseList + customItems.filter { it.group == group }
            }
            VisualFoodGroupPickerDialog(
                group = group,
                selectedMeal = activeMeal,
                items = combinedList,
                isHindi = isHindi,
                onAddCustomItem = { name, emoji, kcal, protein, sugar ->
                    CustomFoodCatalogStore.addCustomItem(
                        context = context,
                        group = group,
                        name = name,
                        emoji = emoji,
                        kcalPerUnit = kcal,
                        proteinPerUnit = protein,
                        sugarPerUnit = sugar
                    )
                },
                onDismiss = { activeQuickGroup = null },
                onConfirmAll = { submissions ->
                    submissions.forEach { logQuickSubmission(it) }
                    activeQuickGroup = null
                }
            )
        }
        null -> Unit
    }

    if (showMilkReminderDialog) {
        CustomDrinkReminderDialog(
            initialConfig = uiState.milkReminder,
            isHindi = isHindi,
            onDismiss = { showMilkReminderDialog = false },
            onSave = { updated ->
                viewModel.saveDrinkReminder(updated)
                showMilkReminderDialog = false
            },
            onTestNotification = { preview ->
                viewModel.sendTestDrinkReminder(preview)
            }
        )
    }

    if (showQuickAddAnyDialog) {
        val defaultGroupForMeal = when (activeMeal) {
            MealCategory.EVENING_SNACKS -> FoodVisualGroup.OTHER_SNACK
            MealCategory.BREAKFAST -> FoodVisualGroup.BREAD
            MealCategory.LUNCH -> FoodVisualGroup.SABJI
            MealCategory.DINNER -> FoodVisualGroup.SABJI
            MealCategory.OTHER -> FoodVisualGroup.OTHER_SNACK
        }
        AddCustomCatalogItemDialog(
            group = defaultGroupForMeal,
            isHindi = isHindi,
            onDismiss = { showQuickAddAnyDialog = false },
            onAdd = { name, emoji, kcal, protein, sugar ->
                val created = CustomFoodCatalogStore.addCustomItem(
                    context = context,
                    group = defaultGroupForMeal,
                    name = name,
                    emoji = emoji,
                    kcalPerUnit = kcal,
                    proteinPerUnit = protein,
                    sugarPerUnit = sugar
                )
                logQuickSubmission(
                    QuickLogSubmission(
                        item = created,
                        quantity = 1.0,
                        portionLabel = "1 ${if (isHindi) created.unitLabelHi else created.unitLabelEn}",
                        calories = kcal.toInt().coerceAtLeast(1),
                        proteinG = protein,
                        sugarG = sugar
                    )
                )
                showQuickAddAnyDialog = false
            }
        )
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
                    recordDate = editing?.recordDate ?: today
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
                    OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("Quantity") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if (foodName.isNotBlank()) {
                    item {
                        val q = qtyText.toDoubleOrNull()?.coerceAtLeast(0.1) ?: 1.0
                        val est = remember(foodName) {
                            IndianFoodCatalog.estimateNutritionForName(foodName, FoodVisualGroup.OTHER_SNACK)
                        }
                        val autoKcal = (est.kcal * q).toInt().coerceAtLeast(1)
                        val autoProt = est.proteinG * q
                        val autoSugar = est.sugarG * q
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "✨ Auto: 🔥 $autoKcal kcal • 💪 ${"%.1f".format(autoProt)}g protein • 🍬 ${"%.1f".format(autoSugar)}g sugar",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                item {
                    ManualTime12HourStringField(
                        label = "Meal Time (12-Hour)",
                        value = mealTime,
                        defaultHour24 = 13,
                        defaultMinute = 0,
                        onValueChange = { mealTime = it },
                        testTagPrefix = "food_meal_time"
                    )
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
                    val finalNotes = if (notes.contains("kcal", ignoreCase = true)) {
                        notes
                    } else {
                        val est = IndianFoodCatalog.estimateNutritionForName(foodName, FoodVisualGroup.OTHER_SNACK)
                        FoodNutritionCodec.buildNotes(
                            group = FoodVisualGroup.OTHER_SNACK,
                            kcal = (est.kcal * q).toInt().coerceAtLeast(1),
                            proteinG = est.proteinG * q,
                            sugarG = est.sugarG * q,
                            portionDesc = "${FoodNutritionCodec.formatQuantityLabel(q)} ${FoodUnit.fromRaw(unit).labelEn}",
                            extraNote = notes
                        )
                    }
                    onSave(category, foodName, q, unit, mealTime.ifBlank { DateTimeUtils.nowTime() }, finalNotes, photoPath)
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
    var showMilkReminderDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MilkEntry?>(null) }
    val isHindi = uiState.profile?.language == "hi"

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
                    IconButton(onClick = { showMilkReminderDialog = true }) {
                        Icon(Icons.Default.Notifications, contentDescription = "Custom Milk Reminder")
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
                DrinkReminderStatusCard(
                    config = uiState.milkReminder,
                    isHindi = isHindi,
                    onToggleEnabled = { enabled ->
                        viewModel.toggleDrinkReminder(DrinkReminderType.MILK, enabled)
                    },
                    onOpenCustomize = { showMilkReminderDialog = true }
                )
            }
            item {
                val plan = uiState.dailyHealthPlan
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = when (rangeTab) { 0 -> "Today's Milk Total"; 1 -> "This Week's Total"; else -> "This Month's Total" },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = DateTimeUtils.formatMlAndLitres(totalMl),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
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
                                Text("${entry.recordDate} • ${DateTimeUtils.formatTo12Hour(entry.entryTime)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

    if (showMilkReminderDialog) {
        CustomDrinkReminderDialog(
            initialConfig = uiState.milkReminder,
            isHindi = isHindi,
            onDismiss = { showMilkReminderDialog = false },
            onSave = { updated ->
                viewModel.saveDrinkReminder(updated)
                showMilkReminderDialog = false
            },
            onTestNotification = { preview ->
                viewModel.sendTestDrinkReminder(preview)
            }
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
                val plan = uiState.dailyHealthPlan
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Estimated Protein Intake", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${"%.1f".format(totalG)} g", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BhindlaMintAccent)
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
                                color = BhindlaMintAccent
                            )
                            Text("Daily Goal: ${targetG.toInt()}g (Recommended: ${plan.recommendedProteinG}g)", style = MaterialTheme.typography.labelSmall)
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
                                    text = "${entry.quantity} ${entry.unit} • ${entry.foodCategory} • ${entry.recordDate} • ${DateTimeUtils.formatTo12Hour(entry.entryTime)}",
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
