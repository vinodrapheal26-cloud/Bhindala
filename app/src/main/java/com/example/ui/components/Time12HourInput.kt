package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.DateTimeUtils

/**
 * Clean 12-hour manual time input like: [ 06 ] : [ 00 ] [ AM | PM ]
 * Works seamlessly with both Alarm (hour24, minute) and String-based time fields ("06:00 AM").
 */
@Composable
fun ManualTime12HourField(
    label: String,
    initialHour24: Int,
    initialMinute: Int,
    onTimeChanged: (hour24: Int, minute: Int, formatted12h: String) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "time12"
) {
    val initial = remember(initialHour24, initialMinute) {
        DateTimeUtils.from24Hour(initialHour24, initialMinute)
    }
    var hourText by remember(initialHour24) {
        mutableStateOf(initial.first.toString().padStart(2, '0'))
    }
    var minuteText by remember(initialMinute) {
        mutableStateOf(initial.second.toString().padStart(2, '0'))
    }
    var isPm by remember(initialHour24) {
        mutableStateOf(initial.third)
    }

    fun emit(hStr: String, mStr: String, pm: Boolean) {
        val h12 = (hStr.toIntOrNull() ?: 12).coerceIn(1, 12)
        val m = (mStr.toIntOrNull() ?: 0).coerceIn(0, 59)
        val (h24, safeM) = DateTimeUtils.to24Hour(h12, m, pm)
        onTimeChanged(h24, safeM, DateTimeUtils.to12HourString(h12, safeM, pm))
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = hourText,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(2)
                    hourText = digits
                    if (digits.isNotEmpty()) {
                        emit(digits, minuteText, isPm)
                    }
                },
                placeholder = { Text("06") },
                label = { Text("Hr") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("${testTagPrefix}_hour_input")
            )

            Text(
                text = ":",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = minuteText,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(2)
                    minuteText = digits
                    if (digits.isNotEmpty()) {
                        emit(hourText, digits, isPm)
                    }
                },
                placeholder = { Text("00") },
                label = { Text("Min") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("${testTagPrefix}_min_input")
            )

            // AM / PM segmented toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Surface(
                        onClick = {
                            isPm = false
                            emit(hourText, minuteText, false)
                        },
                        shape = RoundedCornerShape(11.dp),
                        color = if (!isPm) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier
                            .height(48.dp)
                            .width(48.dp)
                            .testTag("${testTagPrefix}_am_btn")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "AM",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (!isPm) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            isPm = true
                            emit(hourText, minuteText, true)
                        },
                        shape = RoundedCornerShape(11.dp),
                        color = if (isPm) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier
                            .height(48.dp)
                            .width(48.dp)
                            .testTag("${testTagPrefix}_pm_btn")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "PM",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isPm) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * String-backed convenience wrapper around [ManualTime12HourField].
 * Accepts either "HH:mm" or "hh:mm AM/PM" and returns formatted "hh:mm AM/PM".
 */
@Composable
fun ManualTime12HourStringField(
    label: String,
    value: String,
    defaultHour24: Int = 7,
    defaultMinute: Int = 0,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "time12"
) {
    val parsedMins = remember(value) { DateTimeUtils.parseTimeMinutes(value) }
    val initH24 = parsedMins?.div(60) ?: defaultHour24
    val initMin = parsedMins?.rem(60) ?: defaultMinute

    LaunchedEffect(Unit) {
        if (value.isNotBlank()) {
            val normalized = DateTimeUtils.formatTo12Hour(value)
            if (normalized != value) {
                onValueChange(normalized)
            }
        }
    }

    ManualTime12HourField(
        label = label,
        initialHour24 = initH24,
        initialMinute = initMin,
        onTimeChanged = { _, _, formatted12h -> onValueChange(formatted12h) },
        modifier = modifier,
        testTagPrefix = testTagPrefix
    )
}

/**
 * Compact side-by-side daily requirement badge driven by user's Height & Weight from Profile.
 */
@Composable
fun RequirementSideBadge(
    title: String,
    requirementText: String,
    bodyMeta: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = requirementText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = bodyMeta,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Local persistent storage for the user's editable daily quote inside Dashboard's "आज की प्रगति" card.
 */
object DailyQuoteStore {
    private const val PREFS_NAME = "bhindla_daily_quote_prefs"

    fun load(context: Context, userId: String): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "quote_${userId.ifBlank { "default" }}"
        return prefs.getString(key, "").orEmpty()
    }

    fun save(context: Context, userId: String, quote: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "quote_${userId.ifBlank { "default" }}"
        prefs.edit().putString(key, quote.trim()).apply()
    }
}
