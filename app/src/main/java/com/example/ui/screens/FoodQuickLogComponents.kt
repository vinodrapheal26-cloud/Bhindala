package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DailyMealNutritionSummary
import com.example.data.model.FoodCatalogItem
import com.example.data.model.FoodNutritionCodec
import com.example.data.model.FoodVisualGroup
import com.example.data.model.IndianFoodCatalog
import com.example.data.model.MealCategory
import com.example.ui.components.bestContrastOn
import kotlin.math.roundToInt

data class QuickLogSubmission(
    val item: FoodCatalogItem,
    val quantity: Double,
    val portionLabel: String,
    val calories: Int,
    val proteinG: Double,
    val sugarG: Double
)

@Composable
fun MealTickSelectorGrid(
    selectedMeal: MealCategory,
    summary: DailyMealNutritionSummary,
    isHindi: Boolean,
    onSelectMeal: (MealCategory) -> Unit
) {
    val meals = listOf(
        Triple(MealCategory.BREAKFAST, "🌅", summary.breakfastKcal),
        Triple(MealCategory.LUNCH, "☀️", summary.lunchKcal),
        Triple(MealCategory.EVENING_SNACKS, "🫖", summary.snacksKcal),
        Triple(MealCategory.DINNER, "🌙", summary.dinnerKcal)
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        meals.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { (meal, emoji, kcal) ->
                    val isSelected = selectedMeal == meal
                    val isLogged = meal in summary.loggedMeals
                    val containerColor = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        isLogged -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val contentColor = when {
                        isSelected -> containerColor.bestContrastOn()
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = containerColor),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectMeal(meal) }
                            .testTag("meal_tick_${meal.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = emoji, fontSize = 20.sp)
                                Column {
                                    Text(
                                        text = if (isHindi) meal.labelHi else meal.labelEn,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (kcal > 0) "$kcal kcal" else (if (isHindi) "टैप कर जोड़ें" else "Tap to log"),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = contentColor.copy(alpha = if (kcal > 0) 0.9f else 0.65f),
                                        maxLines = 1
                                    )
                                }
                            }
                            if (isLogged) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Logged",
                                    tint = if (isSelected) contentColor else Color(0xFF16A34A),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FoodCategoryTapGrid(
    selectedMeal: MealCategory,
    isHindi: Boolean,
    onTapGroup: (FoodVisualGroup) -> Unit,
    onAddCustomAny: () -> Unit = {}
) {
    val groups = remember(selectedMeal) { FoodVisualGroup.groupsForMeal(selectedMeal) }
    val columns = if (groups.size == 9) 3 else 4
    val mealSubtitle = when (selectedMeal) {
        MealCategory.BREAKFAST -> if (isHindi) {
            "रोटी, सब्ज़ी, दूध, ब्रेड + फल, प्रोटीन, सलाद, मिठाई"
        } else {
            "Roti, Sabji, Milk, Bread + Fruits, Protein, Salad & Sweet"
        }
        MealCategory.LUNCH -> if (isHindi) {
            "चावल, रोटी, दाल, सलाद, फल + सब्ज़ी, दूध, प्रोटीन, मिठाई"
        } else {
            "Chawal, Roti, Dal, Salad, Fruits + Sabji, Milk, Protein & Sweet"
        }
        MealCategory.EVENING_SNACKS -> if (isHindi) {
            "बिस्किट, नमकीन, मिठाई, मोमोज़, चाउमीन + अन्य आइटम जोड़ें"
        } else {
            "Biscuit, Namkeen, Sweet, Momos, Chowmein + Add Any Snack"
        }
        MealCategory.DINNER -> if (isHindi) {
            "रोटी, सब्ज़ी, दाल, दूध, मिठाई + चावल, सलाद, प्रोटीन, फल"
        } else {
            "Roti, Sabji, Dal, Milk, Sweet + Chawal, Salad, Protein & Fruits"
        }
        MealCategory.OTHER -> if (isHindi) {
            "कोई भी भोजन या स्नैक चुनें"
        } else {
            "Tap any food or snack category"
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) {
                            "${selectedMeal.labelHi} में क्या खाया? टैप करें"
                        } else {
                            "Tap to Add to ${selectedMeal.labelEn}"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = mealSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            groups.chunked(columns).forEach { rowGroups ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowGroups.forEach { group ->
                        val accent = Color(group.accentHex)
                        Surface(
                            onClick = { onTapGroup(group) },
                            shape = RoundedCornerShape(16.dp),
                            color = accent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("food_group_${group.key.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(text = group.emoji, fontSize = 24.sp)
                                Text(
                                    text = if (isHindi) group.labelHi else group.labelEn,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    repeat(columns - rowGroups.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            // Quick "Add Any Item (Auto Calorie)" action strip
            OutlinedButton(
                onClick = onAddCustomAny,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("food_quick_add_any_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isHindi) {
                        "कोई और चीज़ जोड़ें (ऑटो कैलोरी अपडेट होगी)"
                    } else {
                        "Add Any Other Item (Auto-Updates Calories)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Tap-to-count Roti / Chapati / Paratha / Rice Dialog:
 * Tap the big Roti icon 4 times for 4 Roti, 2 times for 2 Roti!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RotiTapCounterDialog(
    selectedMeal: MealCategory,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (QuickLogSubmission) -> Unit
) {
    var selectedItem by remember { mutableStateOf(IndianFoodCatalog.rotiItems.first()) }
    var tapCount by remember { mutableIntStateOf(2) }
    val kcal = (selectedItem.kcalPerUnit * tapCount).roundToInt()
    val proteinG = selectedItem.proteinPerUnit * tapCount
    val sugarG = selectedItem.sugarPerUnit * tapCount

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isHindi) "🫓 रोटी / पराठा चुनें (${selectedMeal.labelHi})" else "🫓 Tap Roti to Count (${selectedMeal.labelEn})",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IndianFoodCatalog.rotiItems.forEach { item ->
                        FilterChip(
                            selected = selectedItem.id == item.id,
                            onClick = { selectedItem = item },
                            label = {
                                Text(
                                    text = "${item.emoji} ${if (isHindi) item.nameHi else item.nameEn.substringBefore(" /")}",
                                    fontSize = 12.sp
                                )
                            }
                        )
                    }
                }

                // Giant tactile tap-to-count Roti button
                Surface(
                    onClick = { if (tapCount < 20) tapCount += 1 },
                    shape = CircleShape,
                    color = Color(0xFFD97706).copy(alpha = 0.16f),
                    border = BorderStroke(2.5.dp, Color(0xFFD97706)),
                    modifier = Modifier
                        .size(132.dp)
                        .testTag("roti_tap_icon_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = selectedItem.emoji, fontSize = 46.sp)
                            Text(
                                text = "$tapCount ${if (isHindi) selectedItem.unitLabelHi else selectedItem.unitLabelEn}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFB45309)
                            )
                            Text(
                                text = if (isHindi) "+1 के लिए टैप करें" else "Tap +1",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (tapCount > 1) tapCount -= 1 },
                        modifier = Modifier.testTag("roti_minus_btn")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease")
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "🔥 $kcal kcal",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "💪 ${"%.1f".format(proteinG)}g protein",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { if (tapCount < 20) tapCount += 1 },
                        modifier = Modifier.testTag("roti_plus_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Increase")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val label = "$tapCount ${if (isHindi) selectedItem.unitLabelHi else selectedItem.unitLabelEn}"
                    onConfirm(
                        QuickLogSubmission(
                            item = selectedItem,
                            quantity = tapCount.toDouble(),
                            portionLabel = label,
                            calories = kcal,
                            proteinG = proteinG,
                            sugarG = sugarG
                        )
                    )
                },
                modifier = Modifier.testTag("roti_confirm_btn")
            ) {
                Text(if (isHindi) "$tapCount जोड़ें ✓" else "Add $tapCount ✓")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isHindi) "रद्द करें" else "Cancel") }
        }
    )
}

/**
 * Tap-to-count Milk Glass Picker (always measured in Glasses inside Food Tracker).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MilkGlassPickerDialog(
    selectedMeal: MealCategory,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (QuickLogSubmission, Long) -> Unit
) {
    var selectedMilk by remember { mutableStateOf(IndianFoodCatalog.defaultMilkItems.first()) }
    var glasses by remember { mutableDoubleStateOf(1.0) }

    val mlTotal = (glasses * 250.0).roundToInt().toLong().coerceAtLeast(100L)
    val kcal = (selectedMilk.kcalPerUnit * glasses).roundToInt()
    val proteinG = selectedMilk.proteinPerUnit * glasses
    val sugarG = selectedMilk.sugarPerUnit * glasses

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isHindi) "🥛 दूध (गिलास के हिसाब से)" else "🥛 Milk by Glass (${selectedMeal.labelEn})",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IndianFoodCatalog.defaultMilkItems.forEach { item ->
                        FilterChip(
                            selected = selectedMilk.id == item.id,
                            onClick = { selectedMilk = item },
                            label = {
                                Text(
                                    text = "${item.emoji} ${if (isHindi) item.nameHi.substringBefore(" (") else item.nameEn.substringBefore(" (")}",
                                    fontSize = 12.sp
                                )
                            }
                        )
                    }
                }

                // Tap Glass icon to increment glasses!
                Surface(
                    onClick = { if (glasses < 8.0) glasses = (glasses + 0.5).coerceAtMost(8.0) },
                    shape = CircleShape,
                    color = Color(0xFF0284C7).copy(alpha = 0.14f),
                    border = BorderStroke(2.5.dp, Color(0xFF0284C7)),
                    modifier = Modifier
                        .size(124.dp)
                        .testTag("milk_glass_tap_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = selectedMilk.emoji, fontSize = 42.sp)
                            Text(
                                text = "${FoodNutritionCodec.formatQuantityLabel(glasses)} ${if (isHindi) "गिलास" else "Glass"}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0284C7)
                            )
                            Text(
                                text = "$mlTotal ml",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5, 1.0, 1.5, 2.0, 3.0).forEach { g ->
                        FilterChip(
                            selected = glasses == g,
                            onClick = { glasses = g },
                            label = { Text("${FoodNutritionCodec.formatQuantityLabel(g)} ${if (isHindi) "गिलास" else "Glass"}") }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Text("🔥 $kcal kcal", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("💪 ${"%.1f".format(proteinG)}g prot", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFF0D9488))
                        Text("🍬 ${"%.1f".format(sugarG)}g sugar", style = MaterialTheme.typography.labelLarge, color = Color(0xFF9333EA))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val label = "${FoodNutritionCodec.formatQuantityLabel(glasses)} ${if (isHindi) "गिलास" else "Glass"} ($mlTotal ml)"
                    onConfirm(
                        QuickLogSubmission(
                            item = selectedMilk,
                            quantity = glasses,
                            portionLabel = label,
                            calories = kcal,
                            proteinG = proteinG,
                            sugarG = sugarG
                        ),
                        mlTotal
                    )
                },
                modifier = Modifier.testTag("milk_glass_confirm_btn")
            ) {
                Text(if (isHindi) "दूध जोड़ें ✓" else "Add Milk ✓")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isHindi) "रद्द करें" else "Cancel") }
        }
    )
}

/**
 * Multi-select Visual Picture Card Picker for Sabji & Dal (Katori), Salad (Bowl),
 * Fruits (Half / Whole / Pieces / Bowl), Sweets (Calories + Sugar), and Protein!
 * Includes "+ Add Custom" option for Sabji, Fruits, Sweets, and Protein.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualFoodGroupPickerDialog(
    group: FoodVisualGroup,
    selectedMeal: MealCategory,
    items: List<FoodCatalogItem>,
    isHindi: Boolean,
    onAddCustomItem: (name: String, emoji: String, kcal: Double, protein: Double, sugar: Double) -> FoodCatalogItem,
    onDismiss: () -> Unit,
    onConfirmAll: (List<QuickLogSubmission>) -> Unit
) {
    val selectedQtyMap = remember(group) { mutableStateMapOf<String, Double>() }
    val selectedFruitUnitMap = remember(group) { mutableStateMapOf<String, String>() }
    var showAddCustom by remember { mutableStateOf(false) }

    val totalKcal = selectedQtyMap.entries.sumOf { (id, qty) ->
        val it = items.firstOrNull { x -> x.id == id } ?: return@sumOf 0
        (it.kcalPerUnit * qty).roundToInt()
    }
    val totalProtein = selectedQtyMap.entries.sumOf { (id, qty) ->
        val it = items.firstOrNull { x -> x.id == id } ?: return@sumOf 0.0
        it.proteinPerUnit * qty
    }
    val totalSugar = selectedQtyMap.entries.sumOf { (id, qty) ->
        val it = items.firstOrNull { x -> x.id == id } ?: return@sumOf 0.0
        it.sugarPerUnit * qty
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${group.emoji} ${if (isHindi) group.labelHi else group.labelEn} (${if (isHindi) selectedMeal.labelHi else selectedMeal.labelEn})",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when (group) {
                            FoodVisualGroup.SABJI -> if (isHindi) "सब्ज़ी चुनें व कटोरी की मात्रा तय करें" else "Pick sabjis & select Katori quantity"
                            FoodVisualGroup.DAL -> if (isHindi) "दाल चुनें व कटोरी तय करें" else "Pick dal & select Katori quantity"
                            FoodVisualGroup.RICE -> if (isHindi) "चावल / पुलाव चुनें व कटोरी/प्लेट तय करें" else "Pick rice & select Katori or Plate"
                            FoodVisualGroup.BREAD -> if (isHindi) "ब्रेड / सैंडविच चुनें व स्लाइस तय करें" else "Pick bread / sandwich & slice count"
                            FoodVisualGroup.FRUIT -> if (isHindi) "फल चुनें: आधा, पूरा या पीस" else "Pick fruits: Half, Whole, or Pieces"
                            FoodVisualGroup.SWEET -> if (isHindi) "मिठाई चुनें — कैलोरी व शुगर ऑटो कैलकुलेट" else "Pick sweets — auto Calories & Sugar"
                            FoodVisualGroup.BISCUIT -> if (isHindi) "बिस्किट चुनें व पीस की संख्या तय करें" else "Pick biscuits & select piece count"
                            FoodVisualGroup.NAMKEEN -> if (isHindi) "नमकीन / समोसा चुनें व मात्रा तय करें" else "Pick namkeen & select Katori or Pack"
                            FoodVisualGroup.MOMO -> if (isHindi) "मोमोज़ चुनें — हाफ/फुल प्लेट या पीस" else "Pick momos — Half/Full Plate or Pieces"
                            FoodVisualGroup.CHOWMEIN -> if (isHindi) "चाउमीन / नूडल्स चुनें — हाफ या फुल प्लेट" else "Pick chowmein / noodles — Half or Full Plate"
                            FoodVisualGroup.OTHER_SNACK -> if (isHindi) "कोई भी स्नैक चुनें या नया जोड़ें (ऑटो कैलोरी)" else "Pick snacks or Add New (auto-calculates calories)"
                            FoodVisualGroup.SALAD -> if (isHindi) "सलाद चुनें व कटोरी तय करें" else "Pick salad & select Bowl count"
                            else -> if (isHindi) "आइटम चुनें व मात्रा तय करें" else "Select items & quantity"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = { showAddCustom = true },
                    modifier = Modifier.testTag("add_custom_food_${group.key.lowercase()}")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(if (isHindi) "नया जोड़ें" else "Add New", fontSize = 12.sp)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items.chunked(2)) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { item ->
                                val qty = selectedQtyMap[item.id]
                                val isChecked = qty != null
                                val accent = Color(item.accentHex)
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isChecked) accent.copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    ),
                                    border = BorderStroke(
                                        width = if (isChecked) 1.6.dp else 0.8.dp,
                                        color = if (isChecked) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            if (isChecked) {
                                                selectedQtyMap.remove(item.id)
                                            } else {
                                                selectedQtyMap[item.id] = 1.0
                                            }
                                        }
                                        .testTag("food_item_${item.id}")
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (isChecked) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = accent,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .size(18.dp)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(text = item.emoji, fontSize = 26.sp)
                                            }
                                            Text(
                                                text = if (isHindi) item.nameHi else item.nameEn,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (group == FoodVisualGroup.SWEET) {
                                                    "${item.kcalPerUnit.toInt()} kcal • ${item.sugarPerUnit.toInt()}g sugar"
                                                } else if (group == FoodVisualGroup.PROTEIN) {
                                                    "${item.proteinPerUnit}g prot • ${item.kcalPerUnit.toInt()} kcal"
                                                } else {
                                                    "${item.kcalPerUnit.toInt()} kcal / ${if (isHindi) item.unitLabelHi else item.unitLabelEn}"
                                                },
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    // Portion & Quantity Controls for every selected item!
                    if (selectedQtyMap.isNotEmpty()) {
                        item {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = when (group) {
                                    FoodVisualGroup.SABJI -> if (isHindi) "कटोरी के हिसाब से मात्रा चुनें:" else "Select Quantity (Katori):"
                                    FoodVisualGroup.FRUIT -> if (isHindi) "कितना फल खाया चुनें (आधा / पूरा / पीस):" else "Select Portion (Half / Whole / Pieces):"
                                    FoodVisualGroup.SWEET -> if (isHindi) "कितनी मिठाई खाई चुनें:" else "Select Sweet Quantity:"
                                    else -> if (isHindi) "मात्रा चुनें:" else "Select Quantity:"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(selectedQtyMap.keys.toList()) { selId ->
                            val item = items.firstOrNull { it.id == selId } ?: return@items
                            val q = selectedQtyMap[selId] ?: 1.0
                            val itemKcal = (item.kcalPerUnit * q).roundToInt()
                            val itemSugar = item.sugarPerUnit * q

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${item.emoji} ${if (isHindi) item.nameHi else item.nameEn}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (group == FoodVisualGroup.SWEET) {
                                                "$itemKcal kcal • ${"%.1f".format(itemSugar)}g sugar"
                                            } else {
                                                "$itemKcal kcal"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(item.accentHex)
                                        )
                                    }

                                    val portionChoices: List<Pair<Double, String>> = when (group) {
                                        FoodVisualGroup.SABJI, FoodVisualGroup.DAL -> listOf(
                                            0.5 to (if (isHindi) "½ कटोरी" else "½ Katori"),
                                            1.0 to (if (isHindi) "1 कटोरी" else "1 Katori"),
                                            1.5 to (if (isHindi) "1½ कटोरी" else "1½ Katori"),
                                            2.0 to (if (isHindi) "2 कटोरी" else "2 Katori"),
                                            3.0 to (if (isHindi) "3 कटोरी" else "3 Katori")
                                        )
                                        FoodVisualGroup.RICE -> listOf(
                                            0.5 to (if (isHindi) "½ ${item.unitLabelHi}" else "½ ${item.unitLabelEn}"),
                                            1.0 to (if (isHindi) "1 ${item.unitLabelHi}" else "1 ${item.unitLabelEn}"),
                                            1.5 to (if (isHindi) "1½ ${item.unitLabelHi}" else "1½ ${item.unitLabelEn}"),
                                            2.0 to (if (isHindi) "2 ${item.unitLabelHi}" else "2 ${item.unitLabelEn}")
                                        )
                                        FoodVisualGroup.BREAD -> listOf(
                                            1.0 to (if (isHindi) "1 ${item.unitLabelHi}" else "1 ${item.unitLabelEn}"),
                                            2.0 to (if (isHindi) "2 ${item.unitLabelHi}" else "2 ${item.unitLabelEn}"),
                                            3.0 to (if (isHindi) "3 ${item.unitLabelHi}" else "3 ${item.unitLabelEn}"),
                                            4.0 to (if (isHindi) "4 ${item.unitLabelHi}" else "4 ${item.unitLabelEn}")
                                        )
                                        FoodVisualGroup.BISCUIT -> listOf(
                                            1.0 to (if (isHindi) "1 पीस" else "1 Pc"),
                                            2.0 to (if (isHindi) "2 पीस" else "2 Pcs"),
                                            3.0 to (if (isHindi) "3 पीस" else "3 Pcs"),
                                            4.0 to (if (isHindi) "4 पीस" else "4 Pcs"),
                                            6.0 to (if (isHindi) "6 पीस" else "6 Pcs")
                                        )
                                        FoodVisualGroup.MOMO, FoodVisualGroup.CHOWMEIN, FoodVisualGroup.OTHER_SNACK -> {
                                            if (item.unit == com.example.data.model.FoodUnit.PIECES) {
                                                listOf(
                                                    1.0 to (if (isHindi) "1 ${item.unitLabelHi}" else "1 ${item.unitLabelEn}"),
                                                    2.0 to (if (isHindi) "2 ${item.unitLabelHi}" else "2 ${item.unitLabelEn}"),
                                                    3.0 to (if (isHindi) "3 ${item.unitLabelHi}" else "3 ${item.unitLabelEn}"),
                                                    4.0 to (if (isHindi) "4 ${item.unitLabelHi}" else "4 ${item.unitLabelEn}")
                                                )
                                            } else {
                                                listOf(
                                                    0.5 to (if (isHindi) "½ हाफ ${item.unitLabelHi}" else "½ Half ${item.unitLabelEn}"),
                                                    1.0 to (if (isHindi) "1 फुल ${item.unitLabelHi}" else "1 Full ${item.unitLabelEn}"),
                                                    1.5 to (if (isHindi) "1½ ${item.unitLabelHi}" else "1½ ${item.unitLabelEn}"),
                                                    2.0 to (if (isHindi) "2 ${item.unitLabelHi}" else "2 ${item.unitLabelEn}")
                                                )
                                            }
                                        }
                                        FoodVisualGroup.FRUIT -> if (item.isWholeFruit) {
                                            listOf(
                                                0.5 to (if (isHindi) "½ आधा" else "½ Half"),
                                                1.0 to (if (isHindi) "1 पूरा" else "1 Whole"),
                                                2.0 to (if (isHindi) "2 पीस" else "2 Pieces"),
                                                3.0 to (if (isHindi) "3 पीस" else "3 Pieces")
                                            )
                                        } else {
                                            listOf(
                                                0.5 to (if (isHindi) "½ कटोरी" else "½ Bowl"),
                                                1.0 to (if (isHindi) "1 कटोरी" else "1 Bowl"),
                                                2.0 to (if (isHindi) "2 कटोरी" else "2 Bowls"),
                                                0.25 to (if (isHindi) "कुछ पीस" else "Few Pieces")
                                            )
                                        }
                                        FoodVisualGroup.SWEET -> listOf(
                                            0.5 to (if (isHindi) "½ ${item.unitLabelHi}" else "½ ${item.unitLabelEn}"),
                                            1.0 to (if (isHindi) "1 ${item.unitLabelHi}" else "1 ${item.unitLabelEn}"),
                                            2.0 to (if (isHindi) "2 ${item.unitLabelHi}" else "2 ${item.unitLabelEn}"),
                                            3.0 to (if (isHindi) "3 ${item.unitLabelHi}" else "3 ${item.unitLabelEn}")
                                        )
                                        else -> listOf(
                                            0.5 to (if (isHindi) "½ ${item.unitLabelHi}" else "½ ${item.unitLabelEn}"),
                                            1.0 to (if (isHindi) "1 ${item.unitLabelHi}" else "1 ${item.unitLabelEn}"),
                                            1.5 to (if (isHindi) "1½ ${item.unitLabelHi}" else "1½ ${item.unitLabelEn}"),
                                            2.0 to (if (isHindi) "2 ${item.unitLabelHi}" else "2 ${item.unitLabelEn}")
                                        )
                                    }

                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        portionChoices.forEach { (valQty, lbl) ->
                                            FilterChip(
                                                selected = q == valQty,
                                                onClick = {
                                                    selectedQtyMap[selId] = valQty
                                                    selectedFruitUnitMap[selId] = lbl
                                                },
                                                label = { Text(lbl, fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Totals Summary Strip
                if (selectedQtyMap.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "🔥 $totalKcal kcal",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "💪 ${"%.1f".format(totalProtein)}g protein",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "🍬 ${"%.1f".format(totalSugar)}g sugar",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF9333EA)
                                )
                            }
                            if (group == FoodVisualGroup.SWEET && totalSugar > 0.5) {
                                val tsp = totalSugar / 4.0
                                Text(
                                    text = if (isHindi) {
                                        "लगभग ${"%.1f".format(tsp)} चम्मच चीनी (WHO दैनिक सीमा ≤ 25g)"
                                    } else {
                                        "Approx. ${"%.1f".format(tsp)} tsp sugar (WHO daily limit ≤ 25g)"
                                    },
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF7E22CE)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedQtyMap.isNotEmpty(),
                onClick = {
                    val subs = selectedQtyMap.entries.mapNotNull { (id, qty) ->
                        val item = items.firstOrNull { it.id == id } ?: return@mapNotNull null
                        val portionLbl = selectedFruitUnitMap[id]
                            ?: "${FoodNutritionCodec.formatQuantityLabel(qty)} ${if (isHindi) item.unitLabelHi else item.unitLabelEn}"
                        QuickLogSubmission(
                            item = item,
                            quantity = qty,
                            portionLabel = portionLbl,
                            calories = (item.kcalPerUnit * qty).roundToInt(),
                            proteinG = item.proteinPerUnit * qty,
                            sugarG = item.sugarPerUnit * qty
                        )
                    }
                    onConfirmAll(subs)
                },
                modifier = Modifier.testTag("visual_food_confirm_btn")
            ) {
                Text(
                    if (isHindi) "${selectedQtyMap.size} आइटम जोड़ें ✓"
                    else "Add ${selectedQtyMap.size} Selected ✓"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isHindi) "रद्द करें" else "Cancel") }
        }
    )

    if (showAddCustom) {
        AddCustomCatalogItemDialog(
            group = group,
            isHindi = isHindi,
            onDismiss = { showAddCustom = false },
            onAdd = { name, emoji, kcal, protein, sugar ->
                val created = onAddCustomItem(name, emoji, kcal, protein, sugar)
                selectedQtyMap[created.id] = 1.0
                showAddCustom = false
            }
        )
    }
}

@Composable
fun AddCustomCatalogItemDialog(
    group: FoodVisualGroup,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onAdd: (name: String, emoji: String, kcal: Double, protein: Double, sugar: Double) -> Unit
) {
    val initialEst = remember(group) { IndianFoodCatalog.estimateNutritionForName("", group) }
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf(group.emoji) }
    var kcalText by remember { mutableStateOf(initialEst.kcal.roundToInt().toString()) }
    var proteinText by remember { mutableStateOf("%.1f".format(initialEst.proteinG)) }
    var sugarText by remember { mutableStateOf("%.1f".format(initialEst.sugarG)) }
    var manualOverride by remember { mutableStateOf(false) }
    val liveEstimate = remember(name, group) { IndianFoodCatalog.estimateNutritionForName(name, group) }

    val unitHint = when (group) {
        FoodVisualGroup.SABJI, FoodVisualGroup.DAL, FoodVisualGroup.RICE, FoodVisualGroup.NAMKEEN -> if (isHindi) "प्रति 1 कटोरी" else "per 1 Katori"
        FoodVisualGroup.BREAD -> if (isHindi) "प्रति 1 स्लाइस / सैंडविच" else "per 1 Slice / Sandwich"
        FoodVisualGroup.BISCUIT -> if (isHindi) "प्रति 1 पीस" else "per 1 Piece"
        FoodVisualGroup.MOMO, FoodVisualGroup.CHOWMEIN, FoodVisualGroup.OTHER_SNACK -> if (isHindi) "प्रति 1 प्लेट / सर्विंग" else "per 1 Plate / Serving"
        FoodVisualGroup.FRUIT -> if (isHindi) "प्रति 1 फल / कटोरी" else "per 1 Fruit / Bowl"
        FoodVisualGroup.SWEET -> if (isHindi) "प्रति 1 पीस / कटोरी" else "per 1 Piece / Bowl"
        else -> if (isHindi) "प्रति 1 सर्विंग" else "per 1 Serving"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isHindi) "नया ${group.labelHi} जोड़ें" else "Add Custom ${group.labelEn}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { if (it.length <= 4) emoji = it },
                        label = { Text("Icon") },
                        singleLine = true,
                        modifier = Modifier.width(72.dp)
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { typed ->
                            name = typed
                            if (!manualOverride) {
                                val est = IndianFoodCatalog.estimateNutritionForName(typed, group)
                                kcalText = est.kcal.roundToInt().toString()
                                proteinText = "%.1f".format(est.proteinG)
                                sugarText = "%.1f".format(est.sugarG)
                            }
                        },
                        label = { Text(if (isHindi) "नाम लिखें (जैसे समोसा, मैगी...)" else "Item Name (e.g. Samosa, Maggi...)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Live Auto-Calorie indicator strip
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) {
                                    "✨ ऑटो कैलोरी ($unitHint): ${liveEstimate.kcal.roundToInt()} kcal"
                                } else {
                                    "✨ Auto Calories ($unitHint): ${liveEstimate.kcal.roundToInt()} kcal"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (liveEstimate.matchedLabel != null) {
                                Text(
                                    text = if (isHindi) "मैच: ${liveEstimate.matchedLabel} • प्रोटीन ${"%.1f".format(liveEstimate.proteinG)}g"
                                    else "Matched: ${liveEstimate.matchedLabel} • Protein ${"%.1f".format(liveEstimate.proteinG)}g",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        if (manualOverride) {
                            TextButton(
                                onClick = {
                                    manualOverride = false
                                    kcalText = liveEstimate.kcal.roundToInt().toString()
                                    proteinText = "%.1f".format(liveEstimate.proteinG)
                                    sugarText = "%.1f".format(liveEstimate.sugarG)
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Auto", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kcalText,
                        onValueChange = {
                            manualOverride = true
                            kcalText = it.filter { ch -> ch.isDigit() || ch == '.' }
                        },
                        label = { Text("Calories") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = proteinText,
                        onValueChange = {
                            manualOverride = true
                            proteinText = it.filter { ch -> ch.isDigit() || ch == '.' }
                        },
                        label = { Text("Protein (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = sugarText,
                    onValueChange = {
                        manualOverride = true
                        sugarText = it.filter { ch -> ch.isDigit() || ch == '.' }
                    },
                    label = { Text(if (isHindi) "शुगर (ग्राम)" else "Sugar (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val est = IndianFoodCatalog.estimateNutritionForName(name, group)
                    onAdd(
                        name.trim(),
                        emoji.ifBlank { group.emoji },
                        kcalText.toDoubleOrNull() ?: est.kcal,
                        proteinText.toDoubleOrNull() ?: est.proteinG,
                        sugarText.toDoubleOrNull() ?: est.sugarG
                    )
                }
            ) {
                Text(if (isHindi) "सेव व चुनें ✓" else "Add & Select ✓")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isHindi) "रद्द करें" else "Cancel") }
        }
    )
}

/**
 * End-of-screen comprehensive Daily Calorie, Meal-wise, Fruit, Sweet/Sugar & Protein Breakdown Card.
 */
@Composable
fun DailyNutritionBreakdownCard(
    summary: DailyMealNutritionSummary,
    recommendedCalories: Int,
    recommendedProteinG: Int,
    isHindi: Boolean
) {
    val calProgress = if (recommendedCalories > 0) {
        (summary.totalCalories.toFloat() / recommendedCalories.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val sugarTsp = summary.totalSugarG / 4.0

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_calorie_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isHindi) "📊 आज का कुल कैलोरी व पोषण हिसाब" else "📊 Today's Calorie & Nutrition Summary",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isHindi) "नाश्ते से रात के भोजन + फल, दूध व मिठाई तक" else "Breakfast through Dinner + Fruits, Milk & Sweets",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Meal-by-meal breakdown rows
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MealSummaryRow("🌅", if (isHindi) "नाश्ता (Breakfast)" else "Breakfast", "${summary.breakfastKcal} kcal")
                MealSummaryRow("☀️", if (isHindi) "दोपहर का भोजन (Lunch)" else "Lunch", "${summary.lunchKcal} kcal")
                MealSummaryRow("🫖", if (isHindi) "शाम का नाश्ता (Snacks)" else "Evening Snacks", "${summary.snacksKcal} kcal")
                MealSummaryRow("🌙", if (isHindi) "रात का भोजन (Dinner)" else "Dinner", "${summary.dinnerKcal} kcal")
                if (summary.otherKcal > 0) {
                    MealSummaryRow("🍽️", if (isHindi) "अन्य भोजन" else "Other Meals", "${summary.otherKcal} kcal")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))

            // Dedicated highlight pills for Fruits, Sweets/Sugar, Milk & Protein
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniNutritionStatTile(
                    emoji = "🍎",
                    title = if (isHindi) "फल (Fruits)" else "Fruits",
                    value = "${summary.fruitKcal} kcal",
                    accent = Color(0xFFE11D48),
                    modifier = Modifier.weight(1f)
                )
                MiniNutritionStatTile(
                    emoji = "🍬",
                    title = if (isHindi) "शुगर (Sugar)" else "Total Sugar",
                    value = "${"%.1f".format(summary.totalSugarG)}g (${"%.1f".format(sugarTsp)} tsp)",
                    accent = Color(0xFF9333EA),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniNutritionStatTile(
                    emoji = "🥛",
                    title = if (isHindi) "दूध (Milk)" else "Milk Glasses",
                    value = "${FoodNutritionCodec.formatQuantityLabel(summary.milkGlasses)} ${if (isHindi) "गिलास" else "Glass"}",
                    accent = Color(0xFF0284C7),
                    modifier = Modifier.weight(1f)
                )
                MiniNutritionStatTile(
                    emoji = "💪",
                    title = if (isHindi) "प्रोटीन (Protein)" else "Protein",
                    value = "${"%.1f".format(summary.totalProteinG)}g / ${recommendedProteinG}g",
                    accent = Color(0xFF0D9488),
                    modifier = Modifier.weight(1f)
                )
            }

            if (summary.sweetKcal > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF9333EA).copy(alpha = 0.12f),
                    border = BorderStroke(0.8.dp, Color(0xFF9333EA).copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isHindi) {
                            "🍬 मिठाई से: ${summary.sweetKcal} kcal • ${"%.1f".format(summary.sweetSugarG)}g अतिरिक्त शुगर"
                        } else {
                            "🍬 From Sweets: ${summary.sweetKcal} kcal • ${"%.1f".format(summary.sweetSugarG)}g sweet sugar"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF7E22CE),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Grand Total Daily Calories Box
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
            ) {
                val onPrimaryBest = MaterialTheme.colorScheme.primary.bestContrastOn()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "🔥 आज की कुल कैलोरी" else "🔥 Total Daily Calories",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = onPrimaryBest
                        )
                        Text(
                            text = "${summary.totalCalories} / $recommendedCalories kcal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = onPrimaryBest
                        )
                    }
                    LinearProgressIndicator(
                        progress = { calProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = onPrimaryBest,
                        trackColor = onPrimaryBest.copy(alpha = 0.25f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MealSummaryRow(emoji: String, label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = emoji, fontSize = 16.sp)
            Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun MiniNutritionStatTile(
    emoji: String,
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "$emoji $title",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
