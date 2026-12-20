package com.example.ui.components

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.alarm.DailyTimeSlot
import com.example.alarm.DrinkReminderConfig
import com.example.alarm.DrinkReminderEngine
import com.example.alarm.DrinkReminderMode
import com.example.alarm.DrinkReminderScheduler
import com.example.alarm.DrinkReminderType
import com.example.alarm.NotificationHelper
import com.example.alarm.VibrationStrength
import com.example.ui.theme.BhindlaSkyAccent

private val MilkAmberAccent = Color(0xFFD97706)

@Composable
fun DrinkReminderStatusCard(
    config: DrinkReminderConfig,
    isHindi: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onOpenCustomize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isWater = config.type == DrinkReminderType.WATER
    val accent = if (isWater) BhindlaSkyAccent else MilkAmberAccent
    val icon = if (isWater) Icons.Default.WaterDrop else Icons.Default.LocalDrink
    val title = when {
        isWater && isHindi -> "पानी रिमाइंडर (कस्टम अलर्ट)"
        isWater -> "Custom Water Reminder"
        isHindi -> "दूध रिमाइंडर (कस्टम अलर्ट)"
        else -> "Custom Milk Reminder"
    }
    val summary = DrinkReminderEngine.formatCompactSummary(config, isHindi)
    val nextLabel = if (config.enabled && config.nextTriggerAtMillis > 0L) {
        DrinkReminderEngine.formatNextTriggerLabel(config.nextTriggerAtMillis, isHindi = isHindi)
    } else null

    Card(
        onClick = onOpenCustomize,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (config.enabled) {
                accent.copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            }
        ),
        border = BorderStroke(
            width = if (config.enabled) 1.5.dp else 1.dp,
            color = if (config.enabled) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("drink_reminder_card_${config.type.key}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (config.enabled) 0.22f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (config.enabled) Icons.Default.NotificationsActive else icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (config.enabled) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        ) {
                            Text(
                                text = if (config.enabled) (if (isHindi) "चालू" else "ON") else (if (isHindi) "बंद" else "OFF"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (config.enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = config.enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("drink_reminder_switch_${config.type.key}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (config.enabled) Icons.Default.Schedule else Icons.Default.NotificationsOff,
                        contentDescription = null,
                        tint = if (config.enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (nextLabel != null) {
                            if (isHindi) "अगला: $nextLabel" else "Next: $nextLabel"
                        } else {
                            if (isHindi) "वाइब्रेशन + समय + मैसेज सेट करें" else "Customize time, vibration & message"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (config.enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                TextButton(
                    onClick = onOpenCustomize,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("drink_reminder_customize_btn_${config.type.key}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isHindi) "सेटिंग" else "Customize",
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomDrinkReminderDialog(
    initialConfig: DrinkReminderConfig,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onSave: (DrinkReminderConfig) -> Unit,
    onTestNotification: (DrinkReminderConfig) -> Unit
) {
    val context = LocalContext.current
    val isWater = initialConfig.type == DrinkReminderType.WATER
    val accent = if (isWater) BhindlaSkyAccent else MilkAmberAccent

    var draft by remember(initialConfig) { mutableStateOf(initialConfig) }
    var customIntervalText by remember(initialConfig) { mutableStateOf(initialConfig.intervalMinutes.toString()) }
    var showCustomIntervalInput by remember {
        val presets = if (isWater) DrinkReminderEngine.WATER_INTERVAL_PRESETS else DrinkReminderEngine.MILK_INTERVAL_PRESETS
        mutableStateOf(initialConfig.intervalMinutes !in presets)
    }
    var permStatus by remember { mutableStateOf(NotificationHelper.getPermissionStatus(context)) }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permStatus = NotificationHelper.getPermissionStatus(context)
    }

    fun requestNotifPermissionIfNeeded() {
        permStatus = NotificationHelper.getPermissionStatus(context)
        if (!permStatus.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionRequestedOnce) {
            permissionRequestedOnce = true
            runCatching { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    fun openTimePicker(initialHour: Int, initialMinute: Int, onPicked: (Int, Int) -> Unit) {
        TimePickerDialog(
            context,
            { _, h, m -> onPicked(h, m) },
            initialHour.coerceIn(0, 23),
            initialMinute.coerceIn(0, 59),
            false
        ).show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .testTag("drink_reminder_dialog_${draft.type.key}")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(accent.copy(alpha = 0.12f))
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isWater) Icons.Default.WaterDrop else Icons.Default.LocalDrink,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isWater && isHindi -> "कस्टम पानी रिमाइंडर"
                                isWater -> "Custom Water Reminder"
                                isHindi -> "कस्टम दूध रिमाइंडर"
                                else -> "Custom Milk Reminder"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isHindi) "नोटिफिकेशन, वाइब्रेशन और टाइम सेट करें"
                            else "Schedule, vibration strength & custom alert",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = draft.enabled,
                        onCheckedChange = { checked ->
                            if (checked) requestNotifPermissionIfNeeded()
                            draft = draft.copy(enabled = checked)
                        },
                        modifier = Modifier.testTag("drink_dialog_enable_switch")
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isHindi) "बंद करें" else "Close"
                        )
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Permission Status Banner
                    if (!permStatus.notificationsGranted || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !permStatus.exactAlarmGranted)) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = if (!permStatus.notificationsGranted) {
                                            if (isHindi) "नोटिफिकेशन अनुमति बंद है — अलर्ट पाने के लिए Allow करें।"
                                            else "Notification permission is off — allow it to receive reminders."
                                        } else {
                                            if (isHindi) "बिल्कुल सही समय पर रिमाइंडर के लिए Exact Alarm अनुमति दें।"
                                            else "Enable Exact Alarms for pinpoint hourly reminder timing."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!permStatus.notificationsGranted) {
                                        Button(
                                            onClick = {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                    runCatching { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                                                } else {
                                                    runCatching {
                                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                        }
                                                        context.startActivity(intent)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(if (isHindi) "Allow करें" else "Allow Notifications")
                                        }
                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                        data = Uri.parse("package:${context.packageName}")
                                                    }
                                                    context.startActivity(intent)
                                                }
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isHindi) "Exact Alarm सेटिंग" else "Exact Alarm Settings")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1. Schedule Mode Selector
                    SectionHeader(
                        icon = Icons.Default.Schedule,
                        title = if (isHindi) "रिमाइंडर मोड" else "Schedule Mode",
                        accent = accent
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DrinkReminderMode.entries.forEach { mode ->
                            val selected = draft.mode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { draft = draft.copy(mode = mode, enabled = true) },
                                label = {
                                    Text(
                                        text = if (isHindi) mode.labelHi else mode.labelEn,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent.copy(alpha = 0.2f),
                                    selectedLabelColor = accent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("drink_mode_${mode.key}")
                            )
                        }
                    }

                    // 2. Mode-Specific Configuration
                    if (draft.mode == DrinkReminderMode.INTERVAL) {
                        val presets = if (isWater) {
                            DrinkReminderEngine.WATER_INTERVAL_PRESETS
                        } else {
                            DrinkReminderEngine.MILK_INTERVAL_PRESETS
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isHindi) "कितने समय बाद याद दिलाएं?" else "Repeat every",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                presets.forEach { min ->
                                    val selected = !showCustomIntervalInput && draft.intervalMinutes == min
                                    val chipLabel = when {
                                        min % 60 == 0 -> "${min / 60} hr"
                                        min == 90 -> "1.5 hr"
                                        else -> "${min} min"
                                    }
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            showCustomIntervalInput = false
                                            customIntervalText = min.toString()
                                            draft = draft.copy(intervalMinutes = min, enabled = true)
                                        },
                                        label = { Text(chipLabel, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accent,
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("drink_interval_$min")
                                    )
                                }
                                FilterChip(
                                    selected = showCustomIntervalInput,
                                    onClick = { showCustomIntervalInput = true },
                                    label = { Text(if (isHindi) "कस्टम" else "Custom", fontWeight = FontWeight.Bold) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("drink_interval_custom_chip")
                                )
                            }

                            AnimatedVisibility(visible = showCustomIntervalInput) {
                                OutlinedTextField(
                                    value = customIntervalText,
                                    onValueChange = { raw ->
                                        val digits = raw.filter(Char::isDigit).take(3)
                                        customIntervalText = digits
                                        digits.toIntOrNull()?.let { parsed ->
                                            draft = draft.copy(intervalMinutes = parsed.coerceIn(15, 720))
                                        }
                                    },
                                    label = {
                                        Text(
                                            if (isHindi) "कस्टम मिनट (15 से 720)"
                                            else "Custom interval in minutes (15–720)"
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    supportingText = {
                                        Text(DrinkReminderEngine.formatIntervalLabel(draft.intervalMinutes, isHindi))
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("drink_interval_custom_input")
                                )
                            }

                            // Active Daytime Window (Quiet Hours)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isHindi) "केवल दिन के समय अलर्ट (रात शांत)"
                                                else "Active daytime window (quiet night)",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (isHindi) "नींद के समय नोटिफिकेशन नहीं आएगा"
                                                else "Skips reminders during sleeping hours",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = draft.activeWindowEnabled,
                                            onCheckedChange = { draft = draft.copy(activeWindowEnabled = it) }
                                        )
                                    }
                                    if (draft.activeWindowEnabled) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    openTimePicker(draft.startHour, draft.startMinute) { h, m ->
                                                        draft = draft.copy(startHour = h, startMinute = m)
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("drink_window_start_btn")
                                            ) {
                                                Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "${if (isHindi) "शुरू" else "From"} ${DailyTimeSlot(draft.startHour, draft.startMinute).format12Hour()}",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    openTimePicker(draft.endHour, draft.endMinute) { h, m ->
                                                        draft = draft.copy(endHour = h, endMinute = m)
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("drink_window_end_btn")
                                            ) {
                                                Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "${if (isHindi) "बंद" else "To"} ${DailyTimeSlot(draft.endHour, draft.endMinute).format12Hour()}",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // FIXED DAILY TIMES
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isHindi) "दैनिक समय सूची (${draft.fixedTimes.size})"
                                    else "Daily reminder times (${draft.fixedTimes.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Button(
                                    onClick = {
                                        openTimePicker(if (isWater) 10 else 20, 0) { h, m ->
                                            val updated = (draft.fixedTimes + DailyTimeSlot(h, m))
                                                .distinctBy { it.minutesOfDay }
                                                .sorted()
                                                .take(12)
                                            draft = draft.copy(fixedTimes = updated, enabled = true)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("drink_add_fixed_time_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isHindi) "समय जोड़ें" else "Add Time")
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                draft.fixedTimes.sorted().forEach { slot ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = accent.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 12.dp, end = 2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AccessTime,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = slot.format12Hour(),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (draft.fixedTimes.size > 1) {
                                                IconButton(
                                                    onClick = {
                                                        draft = draft.copy(
                                                            fixedTimes = draft.fixedTimes.filterNot { it.minutesOfDay == slot.minutesOfDay }
                                                        )
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = if (isHindi) "हटाएं" else "Remove ${slot.format12Hour()}",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            } else {
                                                Spacer(Modifier.width(10.dp).height(48.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))

                    // 3. Repeat Days
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isHindi) "किन दिनों में?" else "Repeat days",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = DrinkReminderEngine.formatDaysSummary(draft.repeatDaysCsv, isHindi),
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val dayLabels = if (isHindi) listOf("सो", "मं", "बु", "गु", "शु", "श", "र")
                        else listOf("M", "T", "W", "T", "F", "S", "S")
                        val selectedDays = draft.repeatDaysSet()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (1..7).forEach { day ->
                                val isSelected = day in selectedDays
                                Surface(
                                    onClick = {
                                        val next = if (isSelected && selectedDays.size > 1) {
                                            selectedDays - day
                                        } else {
                                            selectedDays + day
                                        }
                                        draft = draft.copy(repeatDaysCsv = next.sorted().joinToString(","))
                                    },
                                    shape = CircleShape,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("drink_day_$day")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = dayLabels[day - 1],
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))

                    // 4. Vibration Strength & Sound
                    SectionHeader(
                        icon = Icons.Default.Vibration,
                        title = if (isHindi) "वाइब्रेशन और साउंड" else "Vibration & Sound",
                        accent = accent
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VibrationStrength.entries.forEach { strength ->
                            val selected = draft.vibrationStrength == strength
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    draft = draft.copy(vibrationStrength = strength)
                                    if (strength != VibrationStrength.OFF) {
                                        DrinkReminderScheduler.triggerVibrationPattern(context, strength)
                                    }
                                },
                                label = {
                                    Text(
                                        text = if (isHindi) strength.labelHi else strength.labelEn,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("drink_vibe_${strength.key}")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (draft.soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = null,
                                tint = if (draft.soundEnabled) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (isHindi) "नोटिफिकेशन साउंड" else "Notification Sound",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = draft.soundEnabled,
                                onCheckedChange = { draft = draft.copy(soundEnabled = it) },
                                modifier = Modifier.testTag("drink_sound_switch")
                            )
                        }
                    }

                    // 5. Quick-Log Amount & Snooze Duration
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isHindi) "नोटिफिकेशन बटन मात्रा (Quick Log)" else "One-tap notification log amount",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        val mlPresets = if (isWater) {
                            DrinkReminderEngine.WATER_QUICK_LOG_PRESETS
                        } else {
                            DrinkReminderEngine.MILK_QUICK_LOG_PRESETS
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            mlPresets.forEach { ml ->
                                FilterChip(
                                    selected = draft.quickLogAmountMl == ml,
                                    onClick = { draft = draft.copy(quickLogAmountMl = ml) },
                                    label = { Text("$ml ml", fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        Text(
                            text = if (isHindi) "स्नूज़ समय" else "Snooze duration",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15, 30).forEach { min ->
                                FilterChip(
                                    selected = draft.snoozeMinutes == min,
                                    onClick = { draft = draft.copy(snoozeMinutes = min) },
                                    label = { Text("${min}m", fontWeight = FontWeight.Bold) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))

                    // 6. Custom Notification Title & Message
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isHindi) "कस्टम नोटिफिकेशन मैसेज" else "Custom Notification Text",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = draft.customTitle,
                            onValueChange = { draft = draft.copy(customTitle = it.take(80)) },
                            label = {
                                Text(if (isHindi) "टाइटल (खाली रखें = डिफ़ॉल्ट)" else "Title (blank = default)")
                            },
                            placeholder = { Text(if (isHindi) draft.type.defaultTitleHi else draft.type.defaultTitleEn) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drink_custom_title_input")
                        )
                        OutlinedTextField(
                            value = draft.customMessage,
                            onValueChange = { draft = draft.copy(customMessage = it.take(200)) },
                            label = {
                                Text(if (isHindi) "मैसेज (खाली रखें = डिफ़ॉल्ट)" else "Message (blank = default)")
                            },
                            placeholder = { Text(if (isHindi) draft.type.defaultMessageHi else draft.type.defaultMessageEn) },
                            maxLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drink_custom_message_input")
                        )
                    }

                    // 7. Live Preview Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isHindi) "लाइव प्रीव्यू" else "Notification Preview",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                            Text(
                                text = draft.resolvedTitle(isHindi),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = draft.resolvedMessage(isHindi),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (isHindi) "[✓ पी लिया (+${draft.quickLogAmountMl} ml)]   [${draft.snoozeMinutes} मि बाद]"
                                else "[✓ Logged (+${draft.quickLogAmountMl} ml)]   [Snooze ${draft.snoozeMinutes}m]",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                    }
                }

                // Sticky Footer Actions
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            requestNotifPermissionIfNeeded()
                            onTestNotification(draft.sanitized())
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("drink_test_notification_btn")
                    ) {
                        Icon(Icons.Default.Vibration, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isHindi) "टेस्ट करें" else "Test Alert",
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            if (draft.enabled) requestNotifPermissionIfNeeded()
                            onSave(draft.sanitized())
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("drink_save_reminder_btn")
                    ) {
                        Text(
                            text = if (isHindi) "सेव व लागू करें" else "Save Reminder",
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
