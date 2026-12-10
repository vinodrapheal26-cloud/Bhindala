package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.EmotionType
import com.example.data.model.FoodNutritionCodec
import com.example.ui.components.CircularProgressRing
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BhindlaMintAccent
import com.example.ui.theme.BhindlaRoseAccent
import com.example.ui.theme.DarkInk
import com.example.ui.theme.LightInk
import com.example.ui.theme.LocalBhindlaMoodColors
import com.example.ui.theme.LocalBhindlaMoodOptions
import com.example.ui.theme.resolveMoodOption
import com.example.util.DateTimeUtils
import com.example.util.SmartSleepMonitor
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import com.example.ui.components.BothProgressBadgeAvatar
import com.example.ui.components.BothProgressBadgePickerDialog
import com.example.ui.components.BothProgressBadgeStore
import com.example.ui.components.HeroCardPhotoContent
import com.example.ui.components.HeroCardSettingsStore
import com.example.ui.components.HeroPhotoCropDialog
import com.example.ui.components.HeroPhotoScaleMode
import com.example.ui.components.bestContrastOn
import java.io.File

data class DashboardModuleTile(
    val route: String,
    val title: String,
    val badgeText: String?,
    val icon: ImageVector,
    val emojiOverride: String? = null,
    val customPhotoPath: String? = null,
    val lightBg: Color,
    val darkBg: Color,
    val accentLight: Color,
    val accentDark: Color,
    val testTag: String
)

@Composable
fun DashboardScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val moodColors = LocalBhindlaMoodColors.current
    val moodOptions = LocalBhindlaMoodOptions.current
    val isDark = moodColors.isDark
    val isHindi = uiState.profile?.language == "hi"
    val today = DateTimeUtils.todayDate()
    val hasCustomMood = uiState.activeEmotion != "DEFAULT"
    val activeEmotion = if (hasCustomMood) resolveMoodOption(uiState.activeEmotion, moodOptions) else null
    val applyMoodTint = hasCustomMood
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var bothBadge by remember { mutableStateOf(BothProgressBadgeStore.load(context)) }
    var showBothBadgePicker by remember { mutableStateOf(false) }
    val heroSettings by remember(viewModel.currentUserId) {
        HeroCardSettingsStore.observe(context, viewModel.currentUserId)
    }.collectAsState()
    var pendingHeroPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var showHeroPhotoCropDialog by remember { mutableStateOf(false) }

    val heroPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingHeroPhotoUri = uri
            showHeroPhotoCropDialog = true
        }
    }

    val waterTarget = uiState.profile?.waterTargetMl ?: 2500L
    val waterRemaining = (waterTarget - uiState.todayWaterMl).coerceAtLeast(0L)
    val activeAlarms = uiState.alarms.filter { it.enabled }
    val pendingTasksToday = uiState.tasks.count { it.recordDate == today && it.status == "PENDING" }
    val overdueScheduleCount = uiState.schedules.count {
        it.recordDate == today && it.status == "PENDING" && DateTimeUtils.isTimePassedToday(it.recordDate, it.endTime)
    }
    val hasNotifications = overdueScheduleCount > 0 || uiState.sharedNotifications.isNotEmpty() || waterRemaining > 0L

    val progressPct = (uiState.overallDailyProgress * 100).toInt().coerceIn(0, 100)
    val devotionalBannerText = heroSettings.effectiveBannerText
    val heroDateAndDay = remember(today, isHindi) { DateTimeUtils.formattedHeroDateAndDay(isHindi) }

    val userGender = uiState.profile?.gender ?: "UNSPECIFIED"
    val isMale = userGender == "MALE"
    val partnerBanner = uiState.activePartnerThemeBanner
    val partnerSummary = uiState.primaryPartnerSummary
    val otherName = uiState.connectedPersonName
    val watchState = uiState.watchTogether

    // Tailored pastel module tiles: Female/Unspecified keeps MD in Slot 1; Male gets the connected person's progress in Slot 1!
    val firstTile = if (isMale) {
        DashboardModuleTile(
            route = "monitor",
            title = if (otherName != null) {
                "${otherName.take(12)}\n${if (isHindi) "प्रगति" else "Progress"}"
            } else {
                if (isHindi) "दोनों की\nप्रगति" else "Both\nProgress"
            },
            badgeText = partnerSummary?.let { "${(it.overallProgress * 100).toInt()}%" }
                ?: uiState.activeSpace?.let { "${it.memberUids.size} Linked" },
            icon = Icons.Default.Group,
            emojiOverride = if (bothBadge.hasValidPhoto) null else bothBadge.emoji,
            customPhotoPath = if (bothBadge.hasValidPhoto) bothBadge.photoPath else null,
            lightBg = Color(0xFFFFDCEB),
            darkBg = Color(0xFF3E1F30),
            accentLight = Color(0xFFE11D74),
            accentDark = Color(0xFFF9A8D4),
            testTag = "tile_partner"
        )
    } else {
        DashboardModuleTile(
            route = "period",
            title = "MD",
            badgeText = null,
            icon = Icons.Default.CalendarMonth,
            lightBg = Color(0xFFFFDCEB),
            darkBg = Color(0xFF3E1F30),
            accentLight = Color(0xFFE11D74),
            accentDark = Color(0xFFF9A8D4),
            testTag = "tile_period"
        )
    }

    val modules = listOf(
        firstTile,
        DashboardModuleTile(
            route = "schedule",
            title = if (isHindi) "दैनिक\nशेड्यूल" else "Daily\nSchedule",
            badgeText = if (uiState.schedules.isNotEmpty()) "${(uiState.todayScheduleProgress * 100).toInt()}%" else null,
            icon = Icons.Default.Schedule,
            lightBg = Color(0xFFDCEEFF),
            darkBg = Color(0xFF1A2C47),
            accentLight = Color(0xFF2563EB),
            accentDark = Color(0xFF93C5FD),
            testTag = "tile_schedule"
        ),
        DashboardModuleTile(
            route = "todo",
            title = if (isHindi) "कार्य\nसूची" else "To-Do\nList",
            badgeText = if (pendingTasksToday > 0) "$pendingTasksToday left" else null,
            icon = Icons.Default.Checklist,
            lightBg = Color(0xFFDDF9D5),
            darkBg = Color(0xFF1A3624),
            accentLight = Color(0xFF16A34A),
            accentDark = Color(0xFF86EFAC),
            testTag = "tile_todo"
        ),
        DashboardModuleTile(
            route = "food",
            title = if (isHindi) "भोजन,\nदूध व फल" else "Food &\nNutrition",
            badgeText = remember(uiState.foodEntries, today) {
                val kcal = FoodNutritionCodec.summarizeDay(uiState.foodEntries, today).totalCalories
                if (kcal > 0) "$kcal kcal" else null
            },
            icon = Icons.Default.Restaurant,
            lightBg = Color(0xFFFFE5CC),
            darkBg = Color(0xFF3E2614),
            accentLight = Color(0xFFEA580C),
            accentDark = Color(0xFFFDBA74),
            testTag = "tile_food"
        ),
        DashboardModuleTile(
            route = "water",
            title = if (isHindi) "पानी\nट्रैकर" else "Water\nTracker",
            badgeText = if (uiState.todayWaterMl > 0L) "${uiState.todayWaterMl}ml" else null,
            icon = Icons.Default.WaterDrop,
            lightBg = Color(0xFFD8ECFF),
            darkBg = Color(0xFF162E45),
            accentLight = Color(0xFF0284C7),
            accentDark = Color(0xFF7DD3FC),
            testTag = "tile_milk_protein_water"
        ),
        DashboardModuleTile(
            route = "sleep",
            title = if (isHindi) "नींद\nट्रैकर" else "Sleep\nTracker",
            badgeText = when (uiState.smartSleep.state) {
                SmartSleepMonitor.STATE_ASLEEP -> if (isHindi) "😴 सो रहे हैं" else "😴 Sleeping"
                SmartSleepMonitor.STATE_SLEEPY -> if (isHindi) "🥱 नींद आ रही" else "🥱 Sleepy"
                else -> null
            },
            icon = Icons.Default.Bedtime,
            lightBg = Color(0xFFEBE2FF),
            darkBg = Color(0xFF2B204A),
            accentLight = Color(0xFF6D28D9),
            accentDark = Color(0xFFC4B5FD),
            testTag = "tile_sleep"
        ),
        DashboardModuleTile(
            route = "alarm",
            title = if (isHindi) "वेक-अप\nअलार्म" else "Alarm",
            badgeText = activeAlarms.firstOrNull()?.let { DateTimeUtils.formatHourMinute(it.hour.toInt(), it.minute.toInt()) },
            icon = Icons.Default.Alarm,
            lightBg = Color(0xFFF1E4FF),
            darkBg = Color(0xFF34214D),
            accentLight = Color(0xFF7E22CE),
            accentDark = Color(0xFFD8B4FE),
            testTag = "tile_alarm"
        ),
        DashboardModuleTile(
            route = "emotion",
            title = if (isHindi) "भावना\nट्रैकर" else "Emotion\nTracker",
            badgeText = activeEmotion?.let { if (isHindi) it.labelHi else it.labelEn },
            icon = Icons.Default.Mood,
            emojiOverride = activeEmotion?.emoji ?: "😁",
            lightBg = Color(0xFFFFF3C4),
            darkBg = Color(0xFF3E3012),
            accentLight = Color(0xFFB45309),
            accentDark = Color(0xFFFCD34D),
            testTag = "tile_emotion"
        ),
        DashboardModuleTile(
            route = "reports",
            title = if (isHindi) "प्रगति\nरिपोर्ट" else "Progress\nReports",
            badgeText = null,
            icon = Icons.Default.BarChart,
            lightBg = Color(0xFFD9F7D6),
            darkBg = Color(0xFF173626),
            accentLight = Color(0xFF15803D),
            accentDark = Color(0xFF6EE7B7),
            testTag = "tile_reports"
        )
    )

    val divydristhiTile = DashboardModuleTile(
        route = "watch_together",
        title = if (isHindi) "दिव्यदृष्टि" else "Divyadristhi",
        badgeText = when {
            watchState.isIncomingCallFromOther -> if (isHindi) "📞 जुड़ें" else "📞 Join Live"
            watchState.isInCall -> if (isHindi) "🟢 लाइव" else "🟢 Live"
            else -> null
        },
        icon = Icons.Default.Videocam,
        emojiOverride = if (watchState.isIncomingCallFromOther || watchState.isInCall) "📹" else "✨",
        lightBg = if (watchState.isIncomingCallFromOther || watchState.isInCall) Color(0xFFD1FAE5) else Color(0xFFEDE9FE),
        darkBg = if (watchState.isIncomingCallFromOther || watchState.isInCall) Color(0xFF14382A) else Color(0xFF2B1D4A),
        accentLight = if (watchState.isIncomingCallFromOther || watchState.isInCall) Color(0xFF059669) else Color(0xFF7C3AED),
        accentDark = if (watchState.isIncomingCallFromOther || watchState.isInCall) Color(0xFF6EE7B7) else Color(0xFFC4B5FD),
        testTag = "tile_divydristhi"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Top Header Row: Circular Profile Pic + User Name + Chevron on Left; Notification & Settings Icons on Right
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .clickable { onNavigate("settings") }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val photoUri = uiState.profile?.photoUri
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!photoUri.isNullOrBlank()) {
                            val model: Any = if (photoUri.startsWith("/")) File(photoUri) else photoUri
                            AsyncImage(
                                model = model,
                                contentDescription = "User profile picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.ic_bhindla_logo),
                                contentDescription = "Bhindla profile logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val genderPrefix = when (userGender) {
                            "MALE" -> "👨 "
                            "FEMALE" -> "👩 "
                            else -> ""
                        }
                        Text(
                            text = genderPrefix + (uiState.profile?.displayName?.ifBlank { "भिंडला" } ?: "भिंडला"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("dashboard_user_name")
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Profile & settings",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box {
                        IconButton(
                            onClick = { showNotificationsDialog = true },
                            modifier = Modifier.testTag("dashboard_notification_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notifications",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (hasNotifications) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(BhindlaRoseAccent)
                            )
                        }
                    }
                    IconButton(
                        onClick = { onNavigate("settings") },
                        modifier = Modifier.testTag("dashboard_settings_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Quick 1-Tap Male / Female Profile Setup Strip (shown until user selects Male or Female)
        if (userGender == "UNSPECIFIED" && uiState.profile != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = moodColors.cardGlass,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_gender_setup_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "अपना प्रोफ़ाइल चुनें" else "Choose Your Profile",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isHindi) "Male/Female के हिसाब से प्लान व डैशबोर्ड" else "Tailors health plan & dashboard",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                onClick = { viewModel.updateGender("MALE") },
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFDCEEFF),
                                border = BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = 0.5f)),
                                modifier = Modifier.testTag("dashboard_pick_male_btn")
                            ) {
                                Text(
                                    text = "👨 Male",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E3A8A),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                onClick = { viewModel.updateGender("FEMALE") },
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFFFDCEB),
                                border = BorderStroke(1.dp, Color(0xFFDB2777).copy(alpha = 0.5f)),
                                modifier = Modifier.testTag("dashboard_pick_female_btn")
                            ) {
                                Text(
                                    text = "👩 Female",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF831843),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Offline-First Status Banner (shown automatically when internet is unavailable)
        if (!uiState.isOnline) {
            item {
                val peerCount = uiState.discoveredLocalPeers.size
                Surface(
                    onClick = { onNavigate("alarm") },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) Color(0xFF1E293B) else Color(0xFFE0F2FE),
                    border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_offline_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (isHindi) {
                                "✈️ ऑफ़लाइन मोड चालू • सभी ट्रैकर, अलार्म और स्लीप ऑफ़लाइन काम कर रहे हैं"
                            } else {
                                "✈️ Offline Mode Active • All trackers, alarms & sleep work offline"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFFBAE6FD) else Color(0xFF0369A1)
                        )
                        Text(
                            text = when {
                                peerCount > 0 -> if (isHindi) {
                                    "📶 $peerCount कनेक्टेड फ़ोन Wi-Fi/Hotspot पर मिला — बिना इंटरनेट रिंग बजाने के लिए टैप करें!"
                                } else {
                                    "📶 $peerCount connected phone ready on Wi-Fi/Hotspot — tap for zero-internet Ring!"
                                }
                                uiState.localIpAddress.isNotBlank() -> if (isHindi) {
                                    "📶 Wi-Fi/Hotspot चालू (${uiState.localIpAddress}) • ऑफ़लाइन डायरेक्ट रिंग उपलब्ध है • डेटा ऑनलाइन होते ही सिंक होगा"
                                } else {
                                    "📶 Local Wi-Fi/Hotspot active (${uiState.localIpAddress}) • Offline Ring ready • Auto-syncs when online"
                                }
                                else -> if (isHindi) {
                                    "डेटा सुरक्षित सेव हो रहा है। बिना इंटरनेट रिंग के लिए दोनों फ़ोन को एक ही Wi-Fi/Hotspot से जोड़ें।"
                                } else {
                                    "Data saves locally & auto-syncs later. Connect both phones to same Wi-Fi/Hotspot for offline Ring."
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E)
                        )
                    }
                }
            }
        }

        // Same-account warning banner if Option B active
        if (uiState.profile?.connectionMode == "same_account") {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFFF3CD),
                    border = BorderStroke(1.dp, Color(0xFFD97706)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFB45309))
                        Text(
                            text = strings.sameAccountWarning,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF78350F)
                        )
                    }
                }
            }
        }

        // 2. Soft Frosted Pastel "आज की प्रगति" Hero Progress Card (Exact original outer box size & universal high-contrast theme harmony)
        item {
            val scheme = MaterialTheme.colorScheme
            val heroPrimaryAccent = scheme.primary
            val heroSecondaryAccent = scheme.secondary
            val heroPillTextColor = heroPrimaryAccent.bestContrastOn()
            val heroChipSurface = scheme.surface.copy(alpha = if (isDark) 0.76f else 0.88f)
            val heroSubtleSurface = scheme.surface.copy(alpha = if (isDark) 0.56f else 0.74f)
            val heroHighContrastAccentText = lerp(
                scheme.onSurface,
                heroPrimaryAccent,
                if (isDark) 0.24f else 0.34f
            )
            val heroBorderColor = heroPrimaryAccent.copy(alpha = if (isDark) 0.38f else 0.26f)

            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
                border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    moodColors.cardGlass,
                                    scheme.primaryContainer.copy(alpha = if (applyMoodTint) 0.88f else 0.52f)
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // LEFT COLUMN: Blue (Date & Day) -> "आज की प्रगति" -> Progress Circle -> Pink (Emotion chip)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.width(114.dp)
                    ) {
                        // Blue zone: Date (dd/MM/yy) & Day with adaptive high-contrast pill backing
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = heroSubtleSurface,
                            border = BorderStroke(0.75.dp, heroBorderColor)
                        ) {
                            Text(
                                text = heroDateAndDay,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.2.sp,
                                color = heroHighContrastAccentText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .testTag("hero_date_day_label")
                            )
                        }

                        Text(
                            text = "आज की प्रगति",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                            maxLines = 1
                        )

                        CircularProgressRing(
                            progress = uiState.overallDailyProgress,
                            size = 84.dp,
                            strokeWidth = 9.dp,
                            trackColor = scheme.onSurface.copy(alpha = if (isDark) 0.18f else 0.12f),
                            progressColor = if (applyMoodTint) heroPrimaryAccent else BhindlaMintAccent,
                            centerLabel = "$progressPct%",
                            centerLabelColor = scheme.onSurface
                        )

                        // Pink zone: Emotion / Mood chip directly under the progress circle
                        Surface(
                            onClick = { onNavigate("emotion") },
                            shape = RoundedCornerShape(50),
                            color = heroChipSurface,
                            border = BorderStroke(1.dp, heroBorderColor),
                            modifier = Modifier.testTag("header_emotion_chip")
                        ) {
                            Text(
                                text = when {
                                    partnerBanner != null -> "${partnerBanner.emoji} ${partnerBanner.label}"
                                    activeEmotion != null -> "${activeEmotion.emoji} ${if (isHindi) activeEmotion.labelHi else activeEmotion.labelEn}"
                                    else -> if (isHindi) "😊 खुश" else "😊 Happy"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = heroHighContrastAccentText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // RIGHT COLUMN: Editable Devotional Pill ("Let's Go" spot) -> Red Square Photo Box -> Green Quote Zone
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Devotional / Custom Top Banner Pill (editable from Settings)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = heroPrimaryAccent,
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hero_devotional_banner")
                        ) {
                            Text(
                                text = devotionalBannerText,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = heroPillTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        // Red zone: Wide Horizontal Rounded Photo Box matching the devotional banner width with smart Auto-Fit
                        val photoBoxShape = RoundedCornerShape(18.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(photoBoxShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            scheme.surface.copy(alpha = if (isDark) 0.46f else 0.68f),
                                            scheme.secondaryContainer.copy(alpha = if (isDark) 0.42f else 0.56f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.25.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            scheme.onSurface.copy(alpha = if (isDark) 0.22f else 0.14f),
                                            heroPrimaryAccent.copy(alpha = if (isDark) 0.48f else 0.36f)
                                        )
                                    ),
                                    shape = photoBoxShape
                                )
                                .clickable {
                                    if (heroSettings.hasValidPhoto) {
                                        pendingHeroPhotoUri = null
                                        showHeroPhotoCropDialog = true
                                    } else {
                                        heroPhotoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                }
                                .testTag("hero_photo_square"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (heroSettings.hasValidPhoto) {
                                HeroCardPhotoContent(
                                    photoPath = heroSettings.photoPath,
                                    scaleMode = heroSettings.scaleMode,
                                    isHindi = isHindi,
                                    isDark = isDark
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(heroPrimaryAccent.copy(alpha = if (isDark) 0.24f else 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AddAPhoto,
                                            contentDescription = if (isHindi) "फ़ोटो जोड़ें" else "Add photo",
                                            tint = heroHighContrastAccentText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isHindi) "फ़ोटो जोड़ें" else "Add Photo",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.onSurface.copy(alpha = 0.82f),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Green zone: High-contrast display-only Daily Quote matching every mood color
                        val displayQuoteText = heroSettings.quoteText.ifBlank {
                            if (isHindi) "सकारात्मक विचार से हर दिन सुंदर बनता है।"
                            else "A calm mind makes every day brighter."
                        }
                        val safeFontSizeSp = HeroCardSettingsStore.effectiveDisplayFontSizeSp(heroSettings)
                        val quoteFontFamily = remember(heroSettings.fontKey) {
                            heroSettings.quoteFont.toFontFamily()
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = heroChipSurface,
                            border = BorderStroke(0.85.dp, heroBorderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hero_daily_quote_box")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height(22.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    heroPrimaryAccent,
                                                    heroSecondaryAccent
                                                )
                                            )
                                        )
                                )
                                Text(
                                    text = "“$displayQuoteText”",
                                    fontFamily = quoteFontFamily,
                                    fontSize = safeFontSizeSp.sp,
                                    lineHeight = (safeFontSizeSp + 4).sp,
                                    fontWeight = FontWeight.Medium,
                                    fontStyle = if (heroSettings.quoteText.isBlank()) FontStyle.Italic else FontStyle.Normal,
                                    color = scheme.onSurface.copy(
                                        alpha = if (heroSettings.quoteText.isBlank()) 0.78f else 0.96f
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Live / Incoming Divydristhi Call Alert Banner (only shown when a call is actively ringing or live)
        val isLiveIncoming = watchState.isIncomingCallFromOther
        val isLiveActive = watchState.isInCall
        if (isLiveIncoming || isLiveActive) {
            item {
                val watchTitle = when {
                    isLiveIncoming -> {
                        val caller = watchState.activeRoom?.hostName?.ifBlank { otherName ?: "Connected Phone" }
                            ?: otherName ?: "Connected Phone"
                        if (isHindi) "📞 $caller दिव्यदृष्टि पर बुला रहे हैं" else "📞 $caller is calling on Divydristhi"
                    }
                    else -> {
                        if (isHindi) "🟢 दिव्यदृष्टि लाइव कॉल चालू है" else "🟢 Divydristhi Live Call Active"
                    }
                }
                val watchSub = if (isLiveIncoming) {
                    if (isHindi) "जॉइन करें या कॉल कट करें • कैमरा व माइक आपकी अनुमति से ही ऑन होंगे"
                    else "Join or Cut call • Mic & camera stay private until joined"
                } else {
                    if (isHindi) "खोलने के लिए टैप करें या कॉल कट करें" else "Tap to open live stage or cut call"
                }

                Card(
                    onClick = { onNavigate("watch_together") },
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_watch_together_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF065F46), Color(0xFF047857), Color(0xFF0D9488))
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(Color.White.copy(alpha = 0.2f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = "📹", style = MaterialTheme.typography.titleLarge)
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = watchTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = watchSub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                onClick = {
                                    if (isLiveActive) {
                                        viewModel.watchCoordinator.endWatchParty()
                                    } else {
                                        watchState.activeRoom?.let { viewModel.watchCoordinator.declineIncomingCall(it) }
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFDC2626),
                                modifier = Modifier.testTag("dashboard_watch_cut_btn")
                            ) {
                                Text(
                                    text = if (isHindi) "कट" else "Cut",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF4ADE80)
                            ) {
                                Text(
                                    text = if (isLiveIncoming) {
                                        if (isHindi) "जुड़ें" else "Join"
                                    } else {
                                        if (isHindi) "खोलें" else "Open"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF052E16),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2A. Two-Person Live Progress Comparison Card ("You vs Partner Today")
        val linkedSpace = uiState.activeSpace
        if (linkedSpace != null) {
            item {
                val me = uiState.myTodaySummary
                val partner = uiState.primaryPartnerSummary
                val myPct = (me.overallProgress * 100).toInt().coerceIn(0, 100)
                val myBadge = when (me.gender) {
                    "MALE" -> "👨"
                    "FEMALE" -> "👩"
                    else -> "🙂"
                }

                Card(
                    onClick = { onNavigate("monitor") },
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_two_person_progress_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BothProgressBadgeAvatar(
                                badge = bothBadge,
                                size = 36.dp,
                                showEditIndicator = true,
                                onClick = { showBothBadgePicker = true },
                                modifier = Modifier.testTag("both_progress_badge_edit_btn")
                            )
                            val compareHeading = if (otherName != null) {
                                if (isHindi) "${me.displayName} और $otherName" else "${me.displayName} & $otherName"
                            } else {
                                if (isHindi) "दोनों की आज की प्रगति" else "Today's Progress (Both)"
                            }
                            Text(
                                text = compareHeading,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (isHindi) "पूरा देखें →" else "Full Compare →",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Me Mini Card
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "$myBadge ${me.displayName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$myPct% • ✅ ${me.tasksDone}/${me.tasksTotal} tasks",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "💧 ${me.waterMl}ml • ${me.latestEmotionEmoji ?: "✨"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Partner Mini Card
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (partner != null) {
                                    val pPct = (partner.overallProgress * 100).toInt().coerceIn(0, 100)
                                    val pBadge = when (partner.gender) {
                                        "MALE" -> "👨"
                                        "FEMALE" -> "👩"
                                        else -> "🙂"
                                    }
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "$pBadge ${partner.displayName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$pPct% • ✅ ${partner.tasksDone}/${partner.tasksTotal} tasks",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = BhindlaRoseAccent
                                        )
                                        Text(
                                            text = "💧 ${partner.waterMl}ml • ${partner.latestEmotionEmoji ?: "✨"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = if (isHindi) "🔗 दूसरा फ़ोन जोड़ें" else "🔗 Connect 2nd Phone",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Code: ${linkedSpace.inviteCode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (isHindi) "दूसरे फ़ोन में डालें" else "Enter on 2nd phone",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2B. 1-Tap Accessible Smart Sleep & Wake-Up Quick Strip (Zero typing, Privacy-Safe)
        item {
            val sleepSnap = uiState.smartSleep
            val partnerSleep = uiState.sharedSleepStatuses.firstOrNull { it.userId != viewModel.currentUserId }
            val sleepCardBg = when (sleepSnap.state) {
                SmartSleepMonitor.STATE_ASLEEP -> if (isDark) Color(0xFF1F1D3A) else Color(0xFFEDE9FE)
                SmartSleepMonitor.STATE_SLEEPY -> if (isDark) Color(0xFF2C2342) else Color(0xFFF3E8FF)
                else -> moodColors.cardGlass
            }
            val sleepAccent = when (sleepSnap.state) {
                SmartSleepMonitor.STATE_ASLEEP -> if (isDark) Color(0xFFA5B4FC) else Color(0xFF4338CA)
                SmartSleepMonitor.STATE_SLEEPY -> if (isDark) Color(0xFFD8B4FE) else Color(0xFF7E22CE)
                else -> MaterialTheme.colorScheme.primary
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = sleepCardBg),
                border = BorderStroke(1.2.dp, sleepAccent.copy(alpha = 0.38f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth().testTag("dashboard_smart_sleep_card")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val titleText = when (sleepSnap.state) {
                                SmartSleepMonitor.STATE_ASLEEP -> {
                                    val since = if (sleepSnap.sleepStartedMillis > 0L) {
                                        DateTimeUtils.formatTimeFromMillis(sleepSnap.sleepStartedMillis)
                                    } else ""
                                    val autoTag = if (sleepSnap.autoDetected) " (Auto)" else ""
                                    if (isHindi) "😴 स्लीप मोड चालू • $since$autoTag" else "😴 Sleep Mode ON • $since$autoTag"
                                }
                                SmartSleepMonitor.STATE_SLEEPY -> {
                                    if (isHindi) "🥱 नींद आ रही है • ${sleepSnap.inactivityTimeoutMinutes}m में ऑटो-स्लीप"
                                    else "🥱 Feeling Sleepy • Auto-sleep in ${sleepSnap.inactivityTimeoutMinutes}m"
                                }
                                else -> {
                                    if (isHindi) "🌙 झटपट स्लीप / वेक-अप मोड" else "🌙 Quick Sleep & Wake-Up"
                                }
                            }
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (sleepSnap.state == SmartSleepMonitor.STATE_ASLEEP) {
                                    val mins = if (sleepSnap.sleepStartedMillis > 0L) {
                                        ((System.currentTimeMillis() - sleepSnap.sleepStartedMillis) / 60_000L).coerceAtLeast(0L)
                                    } else 0L
                                    if (isHindi) "अभी तक: ${DateTimeUtils.formatDurationMinutes(mins)} • उठने पर 1-टैप सेव"
                                    else "Sleeping ${DateTimeUtils.formatDurationMinutes(mins)} • 1 tap logs sleep on wake-up"
                                } else {
                                    if (sleepSnap.autoSleepEnabled) {
                                        if (isHindi) "ऑन-डिवाइस ऑटो-डिटेक्ट चालू • प्राइवेट"
                                        else "On-device Auto-Detect ON • Tap if sleepy"
                                    } else {
                                        if (isHindi) "1-टैप में स्लीप या वेक-अप मोड चुनें"
                                        else "1-tap Sleepy, Sleep, or Wake-Up mode"
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            onClick = { onNavigate("sleep") },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, sleepAccent.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("dashboard_sleep_privacy_pill")
                        ) {
                            Text(
                                text = if (sleepSnap.shareLiveSleepStatus) "🟢 Shared" else "🔒 Private",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = sleepAccent,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (sleepSnap.state == SmartSleepMonitor.STATE_ASLEEP) {
                            Surface(
                                onClick = { viewModel.triggerWakeUpMode() },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFF59E0B),
                                modifier = Modifier.weight(1f).height(44.dp).testTag("dashboard_wake_up_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = if (isHindi) "☀️ उठ गए (Wake-Up Mode & Log)" else "☀️ Wake Up Now (Auto-Log)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        } else {
                            Surface(
                                onClick = { viewModel.setFeelingSleepy() },
                                shape = RoundedCornerShape(14.dp),
                                color = if (sleepSnap.state == SmartSleepMonitor.STATE_SLEEPY) {
                                    Color(0xFF7E22CE)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                                },
                                border = BorderStroke(1.dp, Color(0xFF7E22CE).copy(alpha = 0.45f)),
                                modifier = Modifier.weight(1f).height(42.dp).testTag("dashboard_sleepy_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = if (isHindi) "🥱 नींद आ रही" else "🥱 Sleepy",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (sleepSnap.state == SmartSleepMonitor.STATE_SLEEPY) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Surface(
                                onClick = { viewModel.startSleepMode() },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF4338CA),
                                modifier = Modifier.weight(1f).height(42.dp).testTag("dashboard_sleep_now_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = if (isHindi) "😴 सो गए (Sleep)" else "😴 Sleep Now",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                            if (sleepSnap.state == SmartSleepMonitor.STATE_SLEEPY) {
                                Surface(
                                    onClick = { viewModel.triggerWakeUpMode() },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                                    modifier = Modifier.height(42.dp).testTag("dashboard_awake_reset_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(
                                            text = "☀️",
                                            fontSize = 18.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Live Partner Sleep Status Pill (only visible if partner explicitly opted in)
                    if (partnerSleep != null) {
                        val partnerLabel = when (partnerSleep.state) {
                            SmartSleepMonitor.STATE_ASLEEP -> {
                                val autoTag = if (partnerSleep.autoDetected) " (Auto)" else ""
                                "😴 ${partnerSleep.authorName} • Sleeping since ${DateTimeUtils.formatTo12Hour(partnerSleep.sleepStartTime.ifBlank { partnerSleep.entryTime })}$autoTag"
                            }
                            SmartSleepMonitor.STATE_SLEEPY -> "🥱 ${partnerSleep.authorName} • Feeling sleepy (${DateTimeUtils.formatTo12Hour(partnerSleep.entryTime)})"
                            else -> "☀️ ${partnerSleep.authorName} • Awake (${DateTimeUtils.formatTo12Hour(partnerSleep.wakeTime.ifBlank { partnerSleep.entryTime })})"
                        }
                        Surface(
                            onClick = { onNavigate("monitor") },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().testTag("dashboard_partner_sleep_pill")
                        ) {
                            Text(
                                text = partnerLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. Pastel Rounded Module Grid (MD / Both Progress, Health Trackers, and Divydristhi)
        item {
            val rows = modules.chunked(3)
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        rowItems.forEach { tile ->
                            PastelSquareModuleCard(
                                tile = tile,
                                isDark = isDark,
                                hasCustomMood = applyMoodTint,
                                moodContainer = MaterialTheme.colorScheme.primaryContainer,
                                moodPrimary = MaterialTheme.colorScheme.primary,
                                onClick = { onNavigate(tile.route) },
                                onEditBadge = if (tile.testTag == "tile_partner") ({ showBothBadgePicker = true }) else null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Divyadristhi Wide Module Card (Clean name only — no Share Screen / YouTube text)
                PastelWideModuleCard(
                    tile = divydristhiTile,
                    subtitle = null,
                    isDark = isDark,
                    hasCustomMood = applyMoodTint,
                    moodContainer = MaterialTheme.colorScheme.primaryContainer,
                    moodPrimary = MaterialTheme.colorScheme.primary,
                    onClick = { onNavigate(divydristhiTile.route) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 4. Motivational Pill Banner ("♥ Stay Healthy & Happy ♥" matching Screen 2!)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = moodColors.cardGlass,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = BhindlaRoseAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isHindi) "स्वस्थ और खुश रहें" else "Stay Healthy & Happy",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text("Notifications & Reminders", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (overdueScheduleCount > 0) {
                        Text(
                            text = "• $overdueScheduleCount overdue schedule item(s) today",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (waterRemaining > 0L) {
                        Text(
                            text = "• $waterRemaining ml remaining to reach your daily water target",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (activeAlarms.isNotEmpty()) {
                        val next = activeAlarms.first()
                        Text(
                            text = "• Next wake-up alarm at ${DateTimeUtils.formatHourMinute(next.hour.toInt(), next.minute.toInt())}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (uiState.sharedNotifications.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Connected Phone Updates",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        uiState.sharedNotifications.take(4).forEach { n ->
                            Text(
                                text = "• ${n.authorName}: ${n.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (overdueScheduleCount == 0 && waterRemaining == 0L && activeAlarms.isEmpty()) {
                        Text(
                            text = "You're all caught up! No pending reminders right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showNotificationsDialog = false
                    onNavigate("monitor")
                }) {
                    Text("Open Shared Feed")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showBothBadgePicker) {
        BothProgressBadgePickerDialog(
            current = bothBadge,
            isHindi = isHindi,
            onUpdated = { bothBadge = it },
            onDismiss = { showBothBadgePicker = false }
        )
    }

    if (showHeroPhotoCropDialog) {
        HeroPhotoCropDialog(
            sourceUri = pendingHeroPhotoUri,
            existingFilePath = if (pendingHeroPhotoUri == null) heroSettings.photoPath else null,
            initialMode = if (pendingHeroPhotoUri != null) HeroPhotoScaleMode.AUTO_FIT else heroSettings.scaleMode,
            isHindi = isHindi,
            onPickAnother = {
                heroPhotoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onRemovePhoto = if (heroSettings.hasValidPhoto) {
                {
                    HeroCardSettingsStore.clearPhoto(context, viewModel.currentUserId)
                    pendingHeroPhotoUri = null
                    showHeroPhotoCropDialog = false
                }
            } else null,
            onSaved = { savedPath, scaleMode ->
                HeroCardSettingsStore.savePhoto(context, viewModel.currentUserId, savedPath, scaleMode)
                pendingHeroPhotoUri = null
                showHeroPhotoCropDialog = false
            },
            onDismiss = {
                pendingHeroPhotoUri = null
                showHeroPhotoCropDialog = false
            }
        )
    }
}

@Composable
private fun PastelSquareModuleCard(
    tile: DashboardModuleTile,
    isDark: Boolean,
    hasCustomMood: Boolean,
    moodContainer: Color,
    moodPrimary: Color,
    onClick: () -> Unit,
    onEditBadge: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val baseBg = if (isDark) tile.darkBg else tile.lightBg
    val baseAccent = if (isDark) tile.accentDark else tile.accentLight
    val bgColor = if (hasCustomMood) lerp(baseBg, moodContainer, if (isDark) 0.65f else 0.68f) else baseBg
    val accent = if (hasCustomMood) lerp(baseAccent, moodPrimary, 0.55f) else baseAccent
    val textColor = if (isDark) DarkInk else LightInk

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (hasCustomMood) moodPrimary.copy(alpha = if (isDark) 0.42f else 0.35f)
            else if (isDark) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.85f)
        ),
        modifier = modifier
            .height(114.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(tile.testTag)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (!tile.customPhotoPath.isNullOrBlank()) {
                    val photoModel: Any = if (tile.customPhotoPath.startsWith("/")) File(tile.customPhotoPath) else tile.customPhotoPath
                    AsyncImage(
                        model = photoModel,
                        contentDescription = tile.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, accent.copy(alpha = 0.7f), CircleShape)
                    )
                } else if (tile.emojiOverride != null) {
                    Text(
                        text = tile.emojiOverride,
                        fontSize = 30.sp
                    )
                } else {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = tile.title,
                        tint = accent,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    textAlign = TextAlign.Center,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!tile.badgeText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tile.badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onEditBadge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                        .clickable(onClick = onEditBadge)
                        .testTag("tile_partner_edit_badge_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Change icon or photo",
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PastelWideModuleCard(
    tile: DashboardModuleTile,
    subtitle: String?,
    isDark: Boolean,
    hasCustomMood: Boolean,
    moodContainer: Color,
    moodPrimary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val baseBg = if (isDark) tile.darkBg else tile.lightBg
    val baseAccent = if (isDark) tile.accentDark else tile.accentLight
    val bgColor = if (hasCustomMood) lerp(baseBg, moodContainer, if (isDark) 0.65f else 0.68f) else baseBg
    val accent = if (hasCustomMood) lerp(baseAccent, moodPrimary, 0.55f) else baseAccent
    val textColor = if (isDark) DarkInk else LightInk

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (hasCustomMood) moodPrimary.copy(alpha = if (isDark) 0.42f else 0.35f)
            else if (isDark) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.85f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(tile.testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .background(accent.copy(alpha = if (isDark) 0.22f else 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (tile.emojiOverride != null) {
                    Text(
                        text = tile.emojiOverride,
                        fontSize = 26.sp
                    )
                } else {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = tile.title,
                        tint = accent,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.78f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!tile.badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = if (isDark) 0.25f else 0.14f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = tile.badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

