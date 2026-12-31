package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BhindlaMintAccent
import com.example.ui.theme.BhindlaPurple
import com.example.ui.theme.BhindlaSkyAccent
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel

enum class SettingsCategory(
    val id: String,
    val titleEn: String,
    val titleHi: String,
    val subtitleEn: String,
    val subtitleHi: String,
    val icon: ImageVector
) {
    PROFILE(
        id = "PROFILE",
        titleEn = "Profile & Friend Connection",
        titleHi = "प्रोफ़ाइल और दोस्त कनेक्शन",
        subtitleEn = "Avatar, name, friend invite code/QR, Hindi/English & theme",
        subtitleHi = "फ़ोटो, नाम, दोस्त कोड/QR, भाषा (हिन्दी/English) व थीम",
        icon = Icons.Default.Person
    ),
    HABITS(
        id = "HABITS",
        titleEn = "Habits (No Time • ✓ / ✕)",
        titleHi = "Habits (बिना समय • ✓ / ✕)",
        subtitleEn = "Add, edit or delete habits shown in Schedule without time",
        subtitleHi = "आदतें जोड़ें, एडिट या हटाएँ (Schedule में बिना समय दिखेंगी)",
        icon = Icons.Default.TrackChanges
    ),
    STUDY(
        id = "STUDY",
        titleEn = "Study & Divyadrishti Preferences",
        titleHi = "पढ़ाई और दिव्यदृष्टि सेटिंग्स",
        subtitleEn = "Call/ring behavior, study reminders, privacy & alerts",
        subtitleHi = "कॉल/रिंग, स्टडी रिमाइंडर, प्राइवेसी और नोटिफ़िकेशन",
        icon = Icons.Default.School
    ),
    HEALTH(
        id = "HEALTH",
        titleEn = "Health, Sleep & Alarms",
        titleHi = "हेल्थ, नींद और अलार्म",
        subtitleEn = "Smart Sleep, Home module toggles (hide unused cards)",
        subtitleHi = "स्मार्ट स्लीप, होम स्क्रीन मॉड्यूल ऑन/ऑफ़ (साफ़ होम)",
        icon = Icons.Default.Favorite
    ),
    UPDATES(
        id = "UPDATES",
        titleEn = "App Updates & Storage",
        titleHi = "ऐप अपडेट और स्टोरेज",
        subtitleEn = "In-app GitHub updates, offline cache, sync & account",
        subtitleHi = "इन-ऐप अपडेट, ऑफ़लाइन कैश, सिंक और अकाउंट कंट्रोल",
        icon = Icons.Default.Storage
    )
}

@Composable
fun SettingsCategoryQuickNavRow(
    expandedCategory: SettingsCategory?,
    isHindi: Boolean,
    onSelectCategory: (SettingsCategory) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(SettingsCategory.entries, key = { it.id }) { cat ->
            val selected = expandedCategory == cat
            val shortLabel = when (cat) {
                SettingsCategory.PROFILE -> if (isHindi) "प्रोफ़ाइल व दोस्त" else "Profile & Friend"
                SettingsCategory.HABITS -> if (isHindi) "Habits" else "Habits"
                SettingsCategory.STUDY -> if (isHindi) "स्टडी व कॉल" else "Study & Calls"
                SettingsCategory.HEALTH -> if (isHindi) "हेल्थ व नींद" else "Health & Sleep"
                SettingsCategory.UPDATES -> if (isHindi) "अपडेट व स्टोरेज" else "Updates & Storage"
            }
            FilterChip(
                selected = selected,
                onClick = { onSelectCategory(cat) },
                leadingIcon = {
                    Icon(
                        imageVector = cat.icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(shortLabel, maxLines = 1) },
                modifier = Modifier.testTag("settings_quick_chip_${cat.id.lowercase()}")
            )
        }
    }
}

@Composable
fun SettingsCategoryHeaderCard(
    category: SettingsCategory,
    expanded: Boolean,
    badgeText: String? = null,
    isHindi: Boolean,
    onToggle: () -> Unit
) {
    val accentColor = when (category) {
        SettingsCategory.PROFILE -> MaterialTheme.colorScheme.primary
        SettingsCategory.HABITS -> PlannerPastels.greenAccent()
        SettingsCategory.STUDY -> BhindlaPurple
        SettingsCategory.HEALTH -> BhindlaMintAccent
        SettingsCategory.UPDATES -> BhindlaSkyAccent
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (expanded) {
                accentColor.copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (expanded) 1.4.dp else 1.dp,
            color = if (expanded) accentColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_category_header_${category.id.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable { onToggle() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isHindi) category.titleHi else category.titleEn,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isHindi) category.subtitleHi else category.subtitleEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse section" else "Expand section",
                tint = accentColor
            )
        }
    }
}

@Composable
fun DivyadrishtiCallPrefsCard(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    isHindi: Boolean
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth().testTag("settings_divyadrishti_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Videocam, contentDescription = null, tint = BhindlaPurple)
                Text(
                    text = if (isHindi) "दिव्यदृष्टि कॉल व रिंग व्यवहार" else "Divyadrishti Call & Ring Behavior",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (isHindi) {
                    "कॉल खत्म होते ही या 45 सेकंड तक न उठने पर कैमरा, माइक और बैकग्राउंड सर्विस बैटरी बचाने के लिए तुरंत बंद हो जाती है।"
                } else {
                    "Camera, microphone, WebRTC tracks, and background service release immediately when a call ends, times out (45s), or you leave the call screen."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = {
                    viewModel.testSilentBypassRingLocally(
                        if (isHindi) "दिव्यदृष्टि टेस्ट रिंग — ऑडियो सही चल रहा है!"
                        else "Divyadrishti Test Ring — audio & alarm volume verified!"
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("settings_test_ring_btn")
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isHindi) "रिंग और साउंड टेस्ट करें" else "Test Incoming Ring & Sound")
            }
        }
    }
}

@Composable
fun HealthModulesAndSleepCard(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    isHindi: Boolean
) {
    val mods = uiState.dashboardModules
    val sleep = uiState.smartSleep
    val isMale = uiState.profile?.gender == "MALE"

    Card(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth().testTag("settings_health_modules_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (isHindi) "होम स्क्रीन मॉड्यूल (ऑन / ऑफ़)" else "Home Screen Module Visibility",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isHindi) {
                    "जिन मॉड्यूल्स का आप उपयोग नहीं करते उन्हें होम स्क्रीन से छुपा सकते हैं।"
                } else {
                    "Hide unused modules from the Home dashboard to keep your study workspace tidy."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(4.dp))

            ModuleToggleRow(
                label = if (isHindi) "🌙 स्मार्ट स्लीप व नींद ट्रैकर" else "🌙 Smart Sleep & Quick Sleep Card",
                checked = mods.showSmartSleep,
                tag = "toggle_module_smart_sleep"
            ) { enabled -> viewModel.updateDashboardModules { it.copy(showSmartSleep = enabled) } }

            ModuleToggleRow(
                label = if (isHindi) "💧 पानी ट्रैकर (Hydration)" else "💧 Hydration / Water Tracker",
                checked = mods.showHydration,
                tag = "toggle_module_hydration"
            ) { enabled -> viewModel.updateDashboardModules { it.copy(showHydration = enabled) } }

            ModuleToggleRow(
                label = if (isHindi) "🍽️ भोजन, दूध व प्रोटीन (Nutrition)" else "🍽️ Food, Milk & Nutrition",
                checked = mods.showNutrition,
                tag = "toggle_module_nutrition"
            ) { enabled -> viewModel.updateDashboardModules { it.copy(showNutrition = enabled) } }

            if (!isMale) {
                ModuleToggleRow(
                    label = if (isHindi) "🌸 पीरियड / MD ट्रैकर" else "🌸 Period / MD Tracker",
                    checked = mods.showPeriod,
                    tag = "toggle_module_period"
                ) { enabled -> viewModel.updateDashboardModules { it.copy(showPeriod = enabled) } }
            }

            ModuleToggleRow(
                label = if (isHindi) "😊 भावना / मूड ट्रैकर (Emotion)" else "😊 Emotion & Mood Tracker",
                checked = mods.showEmotion,
                tag = "toggle_module_emotion"
            ) { enabled -> viewModel.updateDashboardModules { it.copy(showEmotion = enabled) } }

            ModuleToggleRow(
                label = if (isHindi) "⏰ वेक-अप अलार्म" else "⏰ Wake-Up Alarms",
                checked = mods.showAlarms,
                tag = "toggle_module_alarms"
            ) { enabled -> viewModel.updateDashboardModules { it.copy(showAlarms = enabled) } }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Text(
                text = if (isHindi) "स्मार्ट स्लीप और बैटरी सेवर" else "Smart Sleep & Battery-Safe Detection",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (isHindi) {
                    "दिन में जब स्क्रीन ऑन होती है तो सेंसर बंद रहते हैं ताकि बैटरी न खर्च हो।"
                } else {
                    "Motion sensor automatically pauses during daytime screen-on use to save battery."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ModuleToggleRow(
                label = if (isHindi) "ऑटो-स्लीप डिटेक्शन (ऑन-डिवाइस)" else "Auto-Sleep Detection (On-Device)",
                checked = sleep.autoSleepEnabled,
                tag = "toggle_smart_sleep_auto"
            ) { viewModel.setAutoSleepEnabled(it) }

            ModuleToggleRow(
                label = if (isHindi) "ऑटो वेक-अप व लॉगिंग" else "Auto Wake-Up & Auto-Log",
                checked = sleep.autoWakeUpEnabled,
                tag = "toggle_smart_sleep_autowake"
            ) { viewModel.setAutoWakeUpEnabled(it) }

            ModuleToggleRow(
                label = if (isHindi) "दोस्त को लाइव स्लीप स्टेटस दिखाएं" else "Share Live Sleep Status with Friend",
                checked = sleep.shareLiveSleepStatus,
                tag = "toggle_smart_sleep_share"
            ) { viewModel.setShareLiveSleepStatus(it) }
        }
    }
}

@Composable
fun OfflineStorageAndSyncCard(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    isHindi: Boolean
) {
    val pending = uiState.pendingSyncCount
    Card(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth().testTag("settings_storage_sync_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (pending > 0) Icons.Default.CloudUpload else Icons.Default.CloudDone,
                        contentDescription = null,
                        tint = if (pending > 0) MaterialTheme.colorScheme.primary else BhindlaMintAccent
                    )
                    Text(
                        text = if (isHindi) "ऑफ़लाइन स्टोरेज व क्लाउड सिंक" else "Offline Storage & Sync Queue",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = if (isHindi) {
                    "ऑफ़लाइन कैश रिकॉर्ड: ${uiState.offlineCachedCount} • सिंक के लिए बाकी: $pending"
                } else {
                    "Offline Room cache entries: ${uiState.offlineCachedCount} • Pending cloud sync: $pending"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = if (isHindi) {
                    "इंटरनेट न होने पर भी सभी शेड्यूल, टू-डू, सिलेबस और हेल्थ लॉग तुरंत फ़ोन में सेव होते हैं और नेटवर्क आते ही अपने आप सिंक हो जाते हैं।"
                } else {
                    "All schedules, to-dos, syllabus items, and health logs save instantly offline and sync automatically when internet returns."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.syncOfflineQueueNow() },
                    modifier = Modifier.weight(1f).testTag("settings_sync_now_btn")
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isHindi) "अभी सिंक करें" else "Sync Now")
                }
                OutlinedButton(
                    onClick = { viewModel.clearOfflineCache() },
                    modifier = Modifier.weight(1f).testTag("settings_clear_cache_btn")
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isHindi) "कैश साफ़ करें" else "Clear Cache")
                }
            }
        }
    }
}

@Composable
private fun ModuleToggleRow(
    label: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
