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
import androidx.compose.material.icons.filled.Close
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
import java.util.Locale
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
                                text = "💪 ${String.format(Locale.US, "%.1f", proteinG)}g protein",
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

                // Tap Glass icon to increment glasses (with - / + stepper like Roti!)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (glasses > 0.5) glasses = (glasses - 0.5).coerceAtLeast(0.5) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("milk_glass_minus_btn")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease")
                    }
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
                                Text(text = selectedMilk.emoji, fontSize = 40.sp)
                                Text(
                                    text = "${FoodNutritionCodec.formatQuantityLabel(glasses)} ${if (isHindi) selectedMilk.unitLabelHi else selectedMilk.unitLabelEn}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0284C7)
                                )
                                Text(
                                    text = if (isHindi) "+½ टैप • $mlTotal ml" else "Tap +½ • $mlTotal ml",
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { if (glasses < 8.0) glasses = (glasses + 0.5).coerceAtMost(8.0) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("milk_glass_plus_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Increase")
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5, 1.0, 1.5, 2.0, 3.0).forEach { g ->
                        FilterChip(
                            selected = glasses == g,
                            onClick = { glasses = g },
                            label = { Text("${FoodNutritionCodec.formatQuantityLabel(g)} ${if (isHindi) selectedMilk.unitLabelHi else selectedMilk.unitLabelEn}") }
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
                        Text("💪 ${String.format(Locale.US, "%.1f", proteinG)}g prot", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFF0D9488))
                        Text("🍬 ${String.format(Locale.US, "%.1f", sugarG)}g sugar", style = MaterialTheme.typography.labelLarge, color = Color(0xFF9333EA))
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

private fun naturalTapStepForItem(item: FoodCatalogItem): Double {
    return when {
        item.unit == com.example.data.model.FoodUnit.PIECES -> 1.0
        item.group == FoodVisualGroup.BISCUIT || item.group == FoodVisualGroup.BREAD -> 1.0
        item.group == FoodVisualGroup.FRUIT && item.isWholeFruit -> 1.0
        item.unit == com.example.data.model.FoodUnit.PLATES -> 0.5
        item.unit == com.example.data.model.FoodUnit.BOWLS -> 0.5
        item.unit == com.example.data.model.FoodUnit.CUPS -> 0.5
        else -> 1.0
    }
}

private fun formatPortionForItem(item: FoodCatalogItem, qty: Double, isHindi: Boolean): String {
    val qLabel = FoodNutritionCodec.formatQuantityLabel(qty)
    val unitLbl = if (isHindi) item.unitLabelHi else item.unitLabelEn
    return when {
        item.group == FoodVisualGroup.MOMO || item.group == FoodVisualGroup.CHOWMEIN -> {
            if (item.unit == com.example.data.model.FoodUnit.PLATES) {
                when (qty) {
                    0.5 -> if (isHindi) "½ हाफ प्लेट" else "½ Half Plate"
                    1.0 -> if (isHindi) "1 फुल प्लेट" else "1 Full Plate"
                    else -> "$qLabel $unitLbl"
                }
            } else {
                "$qLabel $unitLbl"
            }
        }
        item.group == FoodVisualGroup.FRUIT && item.isWholeFruit -> {
            when (qty) {
                0.5 -> if (isHindi) "½ आधा" else "½ Half"
                1.0 -> if (isHindi) "1 पूरा" else "1 Whole"
                else -> "$qLabel ${if (isHindi) "पीस" else "Pcs"}"
            }
        }
        else -> "$qLabel $unitLbl"
    }
}

private fun quickPortionChoicesForItem(
    group: FoodVisualGroup,
    item: FoodCatalogItem,
    isHindi: Boolean
): List<Pair<Double, String>> {
    return when (group) {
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
}

/**
 * Tap-to-Count Visual Food Picker for ALL Food Groups (Sabji, Dal, Chawal, Bread, Salad,
 * Fruits, Sweet, Protein, Biscuit, Namkeen, Momos, Chowmein & More):
 * - Tap any item card once to select (1 Bowl/Plate/Piece/Slice), tap again to count up (+1)!
 * - Focused Roti-style circular tap-to-count banner at the top adjusts by natural unit
 *   (Katori/Bowl, Half/Full Plate, Piece, Slice, Pack, Whole Fruit) with quick chips & -/+ controls.
 * - Inline - / + stepper right on every selected card + multi-select support & live totals.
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
    val selectedCustomLabelMap = remember(group) { mutableStateMapOf<String, String>() }
    var focusedItemId by remember(group) { mutableStateOf<String?>(null) }
    var showAddCustom by remember { mutableStateOf(false) }

    fun incrementItem(item: FoodCatalogItem, delta: Double) {
        val current = selectedQtyMap[item.id] ?: 0.0
        val next = (current + delta).coerceAtMost(20.0)
        selectedQtyMap[item.id] = next
        selectedCustomLabelMap.remove(item.id)
        focusedItemId = item.id
    }

    fun decrementItem(item: FoodCatalogItem, delta: Double) {
        val current = selectedQtyMap[item.id] ?: return
        val next = current - delta
        if (next <= 0.01) {
            selectedQtyMap.remove(item.id)
            selectedCustomLabelMap.remove(item.id)
            if (focusedItemId == item.id) {
                focusedItemId = selectedQtyMap.keys.lastOrNull()
            }
        } else {
            selectedQtyMap[item.id] = next
            selectedCustomLabelMap.remove(item.id)
            focusedItemId = item.id
        }
    }

    val activeItem = remember(focusedItemId, items, selectedQtyMap.keys.toList()) {
        val id = focusedItemId ?: selectedQtyMap.keys.lastOrNull()
        items.firstOrNull { it.id == id }
    }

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
                        text = if (isHindi) {
                            "आइटम पर बार-बार टैप करें (कटोरी / प्लेट / पीस जोड़ने के लिए)"
                        } else {
                            "Tap any item repeatedly to count (Bowl / Plate / Piece)"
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
                // Active Item Roti-Style Big Tap Counter Card (appears immediately when any item is tapped!)
                if (activeItem != null) {
                    val activeQty = selectedQtyMap[activeItem.id] ?: 1.0
                    val activeAccent = Color(activeItem.accentHex)
                    val tapStep = naturalTapStepForItem(activeItem)
                    val stepText = FoodNutritionCodec.formatQuantityLabel(tapStep)
                    val unitLbl = if (isHindi) activeItem.unitLabelHi else activeItem.unitLabelEn
                    val activePortionText = selectedCustomLabelMap[activeItem.id]
                        ?: formatPortionForItem(activeItem, activeQty, isHindi)
                    val activeKcal = (activeItem.kcalPerUnit * activeQty).roundToInt()
                    val activeSugar = activeItem.sugarPerUnit * activeQty

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = activeAccent.copy(alpha = 0.12f),
                        border = BorderStroke(1.4.dp, activeAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("active_food_tap_counter")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${activeItem.emoji} ${if (isHindi) activeItem.nameHi else activeItem.nameEn}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (group == FoodVisualGroup.SWEET) {
                                            "🔥 $activeKcal kcal • 🍬 ${String.format(Locale.US, "%.1f", activeSugar)}g sugar"
                                        } else {
                                            "🔥 $activeKcal kcal • 💪 ${String.format(Locale.US, "%.1f", activeItem.proteinPerUnit * activeQty)}g prot"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = activeAccent
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        selectedQtyMap.remove(activeItem.id)
                                        selectedCustomLabelMap.remove(activeItem.id)
                                        focusedItemId = selectedQtyMap.keys.lastOrNull()
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = if (isHindi) "हटाएं" else "Remove item",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            // Tactile Roti-style circular tap-to-count control with - and + buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { decrementItem(activeItem, tapStep) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("active_food_minus_btn")
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Decrease", modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Surface(
                                    onClick = { incrementItem(activeItem, 1.0) },
                                    shape = CircleShape,
                                    color = activeAccent.copy(alpha = 0.18f),
                                    border = BorderStroke(2.dp, activeAccent),
                                    modifier = Modifier
                                        .size(86.dp)
                                        .testTag("active_food_tap_circle")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(text = activeItem.emoji, fontSize = 26.sp)
                                            Text(
                                                text = activePortionText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = activeAccent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                            Text(
                                                text = if (isHindi) "+1 टैप" else "Tap +1",
                                                fontSize = 9.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                OutlinedButton(
                                    onClick = { incrementItem(activeItem, tapStep) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("active_food_plus_btn")
                                ) {
                                    Text("+$stepText", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }

                            // Quick natural portion chips (½ Katori / 1 Katori / ½ Half Plate / 1 Full Plate / Pieces etc.)
                            val quickChoices = quickPortionChoicesForItem(group, activeItem, isHindi)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                quickChoices.forEach { (valQty, lbl) ->
                                    FilterChip(
                                        selected = activeQty == valQty,
                                        onClick = {
                                            selectedQtyMap[activeItem.id] = valQty
                                            selectedCustomLabelMap[activeItem.id] = lbl
                                        },
                                        label = { Text(lbl, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Visual Food Item Grid — Tap any card to add & count up (+1 Katori / Plate / Piece / Slice)!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (activeItem != null) 225.dp else 350.dp),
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
                                val isFocused = focusedItemId == item.id
                                val accent = Color(item.accentHex)
                                val step = naturalTapStepForItem(item)
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = when {
                                            isFocused -> accent.copy(alpha = 0.22f)
                                            isChecked -> accent.copy(alpha = 0.14f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        }
                                    ),
                                    border = BorderStroke(
                                        width = if (isFocused) 2.dp else if (isChecked) 1.4.dp else 0.8.dp,
                                        color = if (isChecked) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            // Roti-style tap-to-count: 1st tap adds 1 unit, further taps increment by +1!
                                            incrementItem(item, 1.0)
                                        }
                                        .testTag("food_item_${item.id}")
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (isChecked && qty != null) {
                                            Surface(
                                                shape = RoundedCornerShape(bottomStart = 10.dp, topEnd = 16.dp),
                                                color = accent,
                                                modifier = Modifier.align(Alignment.TopEnd)
                                            ) {
                                                Text(
                                                    text = "${FoodNutritionCodec.formatQuantityLabel(qty)}×",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = accent.bestContrastOn(),
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 9.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(text = item.emoji, fontSize = 24.sp)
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

                                            // Inline - / qty / + bar right inside every selected card!
                                            if (isChecked && qty != null) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 3.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        onClick = { decrementItem(item, step) },
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.surface,
                                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                                                        modifier = Modifier
                                                            .size(26.dp)
                                                            .testTag("food_item_minus_${item.id}")
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                Icons.Default.Remove,
                                                                contentDescription = "Decrease",
                                                                tint = accent,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = formatPortionForItem(item, qty, isHindi),
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = accent,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .padding(horizontal = 3.dp)
                                                    )
                                                    Surface(
                                                        onClick = { incrementItem(item, step) },
                                                        shape = CircleShape,
                                                        color = accent,
                                                        modifier = Modifier
                                                            .size(26.dp)
                                                            .testTag("food_item_plus_${item.id}")
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                Icons.Default.Add,
                                                                contentDescription = "Increase",
                                                                tint = accent.bestContrastOn(),
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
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
                                    text = "💪 ${String.format(Locale.US, "%.1f", totalProtein)}g protein",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "🍬 ${String.format(Locale.US, "%.1f", totalSugar)}g sugar",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF9333EA)
                                )
                            }
                            if (group == FoodVisualGroup.SWEET && totalSugar > 0.5) {
                                val tsp = totalSugar / 4.0
                                Text(
                                    text = if (isHindi) {
                                        "लगभग ${String.format(Locale.US, "%.1f", tsp)} चम्मच चीनी (WHO दैनिक सीमा ≤ 25g)"
                                    } else {
                                        "Approx. ${String.format(Locale.US, "%.1f", tsp)} tsp sugar (WHO daily limit ≤ 25g)"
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
                        val portionLbl = selectedCustomLabelMap[id]
                            ?: formatPortionForItem(item, qty, isHindi)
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
                focusedItemId = created.id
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
