package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.NotificationHelper
import com.example.data.model.AlarmRecord
import com.example.ui.components.BhindlaMoodBackdrop
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ManualTime12HourField
import com.example.ui.components.PeriodRangeChips
import com.example.ui.components.RepeatDaysSelector
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.DarkInk
import com.example.ui.theme.LightInk
import com.example.ui.theme.LocalBhindlaMoodColors
import com.example.ui.theme.MoodColorPresets
import com.example.ui.theme.MoodOption
import com.example.ui.theme.PeriodDayRed
import com.example.ui.theme.PeriodDayRedSoft
import com.example.ui.theme.QuickMoodEmojis
import com.example.ui.theme.paletteFromHex
import com.example.ui.theme.parseColorHexOrDefault
import com.example.ui.theme.resolveEmotionPalette
import com.example.ui.theme.resolveMoodOption
import com.example.util.DateTimeUtils
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel

// --- WAKE-UP ALARM SCREEN ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlarmScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val moodColors = LocalBhindlaMoodColors.current
    val isHindi = uiState.profile?.language == "hi"
    var permStatus by remember { mutableStateOf(NotificationHelper.getPermissionStatus(context)) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AlarmRecord?>(null) }

    // Remote Ring state
    var ringMessage by remember { mutableStateOf("📞 Phone Uthao!") }
    var selectedTargetUid by remember { mutableStateOf("") }
    var showManualIpBox by remember { mutableStateOf(false) }
    var manualIpInput by remember(uiState.savedManualPeerIp) { mutableStateOf(uiState.savedManualPeerIp) }
    val otherMembers = remember(uiState.members, viewModel.currentUserId) {
        uiState.members.filter { it.userId != viewModel.currentUserId && it.active }
    }
    val activeSentRing = uiState.activeSentRing
    val activeOutgoingRingId = activeSentRing?.id ?: uiState.activeOfflineRingId
    val latestRing = uiState.latestRemoteRing
    val localPeers = uiState.discoveredLocalPeers
    val quickRingPresets = remember(isHindi) {
        if (isHindi) {
            listOf("📞 फ़ोन उठाओ!", "⏰ उठ जाओ!", "🚨 ज़रूरी कॉल करो", "💊 दवाई का समय")
        } else {
            listOf("📞 Phone Uthao!", "⏰ Uth Jao!", "🚨 Urgent — Call Me", "💊 Medicine Time")
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permStatus = NotificationHelper.getPermissionStatus(context)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permStatus = NotificationHelper.getPermissionStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = strings.wakeUpAlarm,
                subtitle = if (permStatus.isFullyReliable) "Exact Alarm & Remote Ring Ready" else "Permissions needed for reliable alarms",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showEditor = true },
                modifier = Modifier.testTag("alarm_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add alarm")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // SEPARATE REMOTE RING SYSTEM CARD (Bypasses Silent Mode on Connected Phone!)
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (moodColors.isDark) Color(0xFF35141C) else Color(0xFFFFF1F2)
                    ),
                    border = BorderStroke(1.5.dp, PeriodDayRed.copy(alpha = 0.55f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (moodColors.isDark) PeriodDayRed.copy(alpha = 0.35f) else PeriodDayRedSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = "Remote Ring",
                                    tint = if (moodColors.isDark) Color(0xFFFCA5A5) else PeriodDayRed,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isHindi) "कनेक्टेड फ़ोन पर रिंग बजाएँ" else "Ring Connected Phone",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isHindi) {
                                        "दूसरा फ़ोन साइलेंट पर हो तब भी तेज़ अलार्म रिंग और वाइब्रेशन बजेगा।"
                                    } else {
                                        "Silent Bypass: Rings loudly with vibration on the connected app even if the phone is on Silent."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Connection target status / selector
                        if (otherMembers.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedTargetUid.isBlank(),
                                    onClick = { selectedTargetUid = "" },
                                    label = { Text(if (isHindi) "सभी कनेक्टेड" else "All Connected") },
                                    leadingIcon = {
                                        Icon(Icons.Default.PhoneInTalk, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                                otherMembers.forEach { member ->
                                    FilterChip(
                                        selected = selectedTargetUid == member.userId,
                                        onClick = { selectedTargetUid = member.userId },
                                        label = { Text(member.displayName) }
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (uiState.activeSpace != null) {
                                        "Shared Space: ${uiState.activeSpace?.name} • Also rings any second phone logged into your account."
                                    } else {
                                        "Connected Device Mode: Works with a second phone on the same account or after linking in Bhindla Shared Space."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Quick ring alert presets
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickRingPresets.forEach { preset ->
                                FilterChip(
                                    selected = ringMessage == preset,
                                    onClick = { ringMessage = preset },
                                    label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = ringMessage,
                            onValueChange = { ringMessage = it.take(160) },
                            label = { Text(if (isHindi) "रिंग संदेश (वैकल्पिक)" else "Ring Alert Message") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("remote_ring_message_input")
                        )

                        // Offline Direct Ring (Zero-Internet Wi-Fi / Hotspot) Status & Controls
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (uiState.isOnline) {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                            } else {
                                if (moodColors.isDark) Color(0xFF1E293B) else Color(0xFFE0F2FE)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (localPeers.isNotEmpty()) Color(0xFF16A34A).copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("offline_direct_ring_status_box")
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        val connHeadline = when {
                                            uiState.isOnline && localPeers.isNotEmpty() ->
                                                "🟢 Online + 📶 Offline Wi-Fi Direct Ready (${localPeers.size} nearby)"
                                            uiState.isOnline ->
                                                "🟢 Online Cloud Ready • Offline Wi-Fi/Hotspot Standby"
                                            localPeers.isNotEmpty() ->
                                                "📶 Offline Direct Ready! ${localPeers.size} phone found"
                                            uiState.localIpAddress.isNotBlank() ->
                                                "📶 Offline Wi-Fi/Hotspot Ready (No Internet Needed)"
                                            else ->
                                                "✈️ Offline • Connect same Wi-Fi or Hotspot for zero-internet ring"
                                        }
                                        Text(
                                            text = connHeadline,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val detailLine = buildString {
                                            if (localPeers.isNotEmpty()) {
                                                append("Nearby: ${localPeers.joinToString { "${it.displayName} (${it.ipAddress})" }}")
                                            } else if (uiState.localIpAddress.isNotBlank()) {
                                                append("This Phone IP: ${uiState.localIpAddress}")
                                                if (uiState.savedManualPeerIp.isNotBlank()) {
                                                    append(" • Target IP: ${uiState.savedManualPeerIp}")
                                                }
                                            } else {
                                                append("Tip: Turn on Mobile Hotspot on 1 phone & connect other phone's Wi-Fi.")
                                            }
                                        }
                                        Text(
                                            text = detailLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.refreshOfflinePeers() },
                                        modifier = Modifier.testTag("offline_ring_refresh_peers_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Scan nearby phones",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (uiState.localIpAddress.isNotBlank()) "My Local IP: ${uiState.localIpAddress}" else "Local IP: Not on Wi-Fi/Hotspot",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(
                                        onClick = { showManualIpBox = !showManualIpBox },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text(
                                            text = if (showManualIpBox) "Hide Direct IP" else "Direct IP (Optional)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                if (showManualIpBox) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = manualIpInput,
                                            onValueChange = { manualIpInput = it.take(45) },
                                            label = { Text("Other Phone Local IP (e.g. 192.168.43.1)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("offline_ring_manual_ip_input")
                                        )
                                        Button(
                                            onClick = { viewModel.saveManualPeerIp(manualIpInput) },
                                            modifier = Modifier.testTag("offline_ring_save_ip_btn")
                                        ) {
                                            Text("Save")
                                        }
                                    }
                                }
                            }
                        }

                        // Event-Only Silent Push Mode (Default: NO standby notification, NO idle battery drain)
                        val pushReady = uiState.fcmTokenSynced && permStatus.notificationsGranted && permStatus.fullScreenIntentGranted
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (pushReady || (uiState.remoteRingGuardEnabled && permStatus.notificationsGranted)) {
                                if (moodColors.isDark) Color(0xFF0F2F24) else Color(0xFFECFDF5)
                            } else {
                                if (moodColors.isDark) Color(0xFF1F2433) else Color(0xFFF8FAFC)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (pushReady) Color(0xFF10B981).copy(alpha = 0.55f)
                                else if (uiState.fcmTokenSynced) Color(0xFF10B981).copy(alpha = 0.35f)
                                else Color(0xFFD97706).copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("remote_ring_guard_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (isHindi) {
                                                "Silent Push रिंग (कोई Standby नोटिफ़िकेशन नहीं)"
                                            } else {
                                                "Silent Push Ring (No Standby Notice)"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (uiState.fcmTokenSynced) {
                                                Color(0xFF10B981).copy(alpha = if (moodColors.isDark) 0.22f else 0.14f)
                                            } else {
                                                Color(0xFFD97706).copy(alpha = if (moodColors.isDark) 0.22f else 0.14f)
                                            },
                                            modifier = Modifier.testTag("ring_push_status_badge")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (uiState.fcmTokenSynced) Color(0xFF10B981)
                                                            else Color(0xFFD97706)
                                                        )
                                                )
                                                Text(
                                                    text = if (uiState.fcmTokenSynced) {
                                                        if (isHindi) "Push Token सिंक है" else "Push Token Synced"
                                                    } else {
                                                        if (isHindi) "Token सिंक हो रहा है..." else "Syncing Token..."
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (uiState.fcmTokenSynced) {
                                                        if (moodColors.isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                                                    } else {
                                                        if (moodColors.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.refreshRemoteRingPushStatus() },
                                        modifier = Modifier.testTag("ring_push_refresh_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = if (isHindi) "Push Token रिफ्रेश करें" else "Refresh push token status",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Text(
                                    text = if (isHindi) {
                                        "रिंग केवल तभी चालू होती है जब कोई Ring दबाए — बाकी समय पूरी तरह बंद, न Standby नोटिफ़िकेशन, न बैटरी खर्च। दोनों बंद/लॉक फ़ोन को इंटरनेट से जगाने के लिए एक बार functions/index.js को Firebase (gen-lang-client-0573655508) पर deploy करें।"
                                    } else {
                                        "Activates only when someone presses Ring — zero standby banner and minimal battery use. To wake closed or locked phones over the internet on both devices, deploy functions/index.js once to Firebase (gen-lang-client-0573655508)."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (
                                    (!permStatus.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ||
                                    (!permStatus.fullScreenIntentGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (!permStatus.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            OutlinedButton(
                                                onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("ring_guard_notif_btn")
                                            ) {
                                                Text(
                                                    text = if (isHindi) "Notification चालू करें" else "Allow Notifications",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                        if (!permStatus.fullScreenIntentGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                                                data = Uri.parse("package:${context.packageName}")
                                                            }
                                                        )
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("ring_guard_fullscreen_btn")
                                            ) {
                                                Text(
                                                    text = if (isHindi) "Full-Screen चालू करें" else "Allow Full-Screen",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isHindi) {
                                                "Offline Wi-Fi Standby (नोटिफ़िकेशन दिखेगा)"
                                            } else {
                                                "Offline Wi-Fi Standby (Shows Notice)"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (uiState.remoteRingGuardEnabled) {
                                                if (isHindi) "चालू • Android एक छोटा Standby बैनर दिखाता है।"
                                                else "ON • Android shows a small standby banner."
                                            } else {
                                                if (isHindi) "बंद (Recommended) • केवल Push व खुले ऐप से रिंग।"
                                                else "OFF (Recommended) • Zero standby notification."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = uiState.remoteRingGuardEnabled,
                                        onCheckedChange = { viewModel.toggleRemoteRingGuard(it) },
                                        modifier = Modifier.testTag("remote_ring_guard_toggle")
                                    )
                                }

                                if (uiState.remoteRingGuardEnabled) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (!permStatus.ignoringBatteryOptimizations) {
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                                        )
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("ring_guard_battery_btn")
                                            ) {
                                                Text(
                                                    text = if (isHindi) "Battery: Unrestricted" else "Unrestricted Battery",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                                putExtra(Settings.EXTRA_CHANNEL_ID, NotificationHelper.CHANNEL_RING_GUARD)
                                                            }
                                                        )
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("ring_guard_hide_notif_btn")
                                            ) {
                                                Text(
                                                    text = if (isHindi) "Standby Banner छुपाएँ" else "Hide Standby Notice",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (isHindi) {
                                            "टिप: 'Standby Banner छुपाएँ' से सिर्फ़ 'Ring Standby' नोटिफ़िकेशन बंद करें — तेज़ रिंग काम करती रहेगी।"
                                        } else {
                                            "Tip: Turn off only the 'Ring Standby' channel to hide the banner while keeping loud offline rings working."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Primary RING / STOP Button (Works BOTH Online via Cloud AND Offline via Wi-Fi/Hotspot!)
                        if (activeOutgoingRingId != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = PeriodDayRed.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = PeriodDayRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isHindi) {
                                            "कनेक्टेड फ़ोन पर रिंग बज रही है..."
                                        } else {
                                            val modeTag = if (uiState.isOnline) "Cloud/Wi-Fi" else "Offline Wi-Fi/Hotspot"
                                            "Ringing on connected phone ($modeTag)..."
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (moodColors.isDark) Color(0xFFFCA5A5) else PeriodDayRed
                                    )
                                }
                            }
                            Button(
                                onClick = { viewModel.stopSentRemoteRing(activeOutgoingRingId) },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1B1429),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("remote_ring_stop_btn")
                            ) {
                                Icon(Icons.Default.NotificationsOff, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isHindi) "रिंग बंद करें (STOP RING)" else "STOP CONNECTED RING",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        } else {
                            Button(
                                onClick = {
                                    viewModel.sendRemoteRing(
                                        targetUserId = selectedTargetUid,
                                        message = ringMessage,
                                        bypassSilent = true
                                    )
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PeriodDayRed,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("remote_ring_send_btn")
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (isHindi) {
                                        if (uiState.isOnline) "कनेक्टेड फ़ोन बजाएँ (Silent Bypass)" else "ऑफ़लाइन रिंग बजाएँ (Wi-Fi / Hotspot)"
                                    } else {
                                        if (uiState.isOnline) "RING CONNECTED PHONE" else "RING OFFLINE (Wi-Fi / Hotspot)"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        // Local Test Silent-Bypass Sound Button
                        OutlinedButton(
                            onClick = { viewModel.testSilentBypassRingLocally(ringMessage) },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, PeriodDayRed.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("remote_ring_test_local_btn")
                        ) {
                            Icon(
                                Icons.Default.VolumeUp,
                                contentDescription = null,
                                tint = if (moodColors.isDark) Color(0xFFFCA5A5) else PeriodDayRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isHindi) "इस फ़ोन पर साइलेंट-बायपास रिंग टेस्ट करें" else "Test Loud Silent-Bypass Ring Here",
                                color = if (moodColors.isDark) Color(0xFFFCA5A5) else PeriodDayRed,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (latestRing != null) {
                            val statusText = when (latestRing.status) {
                                "RINGING" -> "Ringing now"
                                "DISMISSED" -> "Dismissed on connected phone"
                                "STOPPED" -> "Stopped by sender"
                                else -> latestRing.status
                            }
                            Text(
                                text = "Last Ring: ${DateTimeUtils.formatTo12Hour(latestRing.entryTime)} • ${latestRing.authorName} — \"${latestRing.message}\" ($statusText)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = if (isHindi) "वेक-अप अलार्म" else "Scheduled Wake-Up Alarms",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Honest Alarm Reliability & Permissions Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (permStatus.isFullyReliable) {
                            Color(0xFFD1FAE5).copy(alpha = 0.65f)
                        } else {
                            Color(0xFFFFF3CD)
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (permStatus.isFullyReliable) Color(0xFF059669) else Color(0xFFD97706)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (permStatus.isFullyReliable) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (permStatus.isFullyReliable) Color(0xFF059669) else Color(0xFFB45309)
                            )
                            Text(
                                text = if (permStatus.isFullyReliable) "Alarm Permissions Ready" else "Action Needed for Reliable Alarms",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (permStatus.isFullyReliable) Color(0xFF065F46) else Color(0xFF78350F)
                            )
                        }
                        Text(
                            text = strings.alarmReliabilityNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (permStatus.isFullyReliable) Color(0xFF065F46) else Color(0xFF78350F)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!permStatus.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Button(onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                    Text("Allow Notifications")
                                }
                            }
                            if (!permStatus.exactAlarmGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Button(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        })
                                    }
                                }) {
                                    Text("Allow Exact Alarm")
                                }
                            }
                            if (!permStatus.fullScreenIntentGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                Button(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        })
                                    }
                                }) {
                                    Text("Allow Full-Screen")
                                }
                            }
                            if (!permStatus.ignoringBatteryOptimizations) {
                                OutlinedButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                    }
                                }) {
                                    Text("Battery Settings")
                                }
                            }
                        }
                        TextButton(onClick = { permStatus = NotificationHelper.getPermissionStatus(context) }) {
                            Text("Refresh Permission Status")
                        }
                    }
                }
            }

            if (uiState.alarms.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Alarm,
                        title = "No wake-up alarms set",
                        subtitle = "Tap + to create alarms with repeat days, custom ringtones, snooze, and automatic reboot rescheduling."
                    )
                }
            } else {
                items(uiState.alarms, key = { it.id }) { alarm ->
                    val repeatLabel = when {
                        alarm.repeatDays.size == 7 -> "Daily"
                        alarm.repeatDays.isEmpty() -> "One-time"
                        else -> alarm.repeatDays.map { d ->
                            listOf("", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").getOrElse(d.toInt()) { "" }
                        }.joinToString(", ")
                    }
                    Card(shape = RoundedCornerShape(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = DateTimeUtils.formatHourMinute(alarm.hour.toInt(), alarm.minute.toInt()),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(alarm.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "$repeatLabel • 🎵 ${alarm.soundName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Switch(
                                    checked = alarm.enabled,
                                    onCheckedChange = { newEnabled ->
                                        viewModel.saveAlarm(
                                            existingId = alarm.id,
                                            label = alarm.label,
                                            hour = alarm.hour.toInt(),
                                            minute = alarm.minute.toInt(),
                                            enabled = newEnabled,
                                            repeatDays = alarm.repeatDays,
                                            soundUri = alarm.soundUri,
                                            soundName = alarm.soundName
                                        )
                                    }
                                )
                                Row {
                                    IconButton(
                                        onClick = {
                                            com.example.alarm.AlarmScheduler.testAlarmNow(
                                                context = context,
                                                alarmId = alarm.id,
                                                label = alarm.label,
                                                soundUri = alarm.soundUri
                                            )
                                        },
                                        modifier = Modifier.testTag("alarm_test_btn_${alarm.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VolumeUp,
                                            contentDescription = "Test alarm ring",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { editing = alarm; showEditor = true }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit alarm")
                                    }
                                    IconButton(onClick = { viewModel.deleteAlarm(alarm.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete alarm", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.alarmHistory.isNotEmpty()) {
                item {
                    Text("Alarm History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                items(uiState.alarmHistory.take(10), key = { it.id }) { h ->
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(h.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(h.timestampLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(h.status, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        AlarmEditorDialog(
            existing = editing,
            onDismiss = { showEditor = false },
            onSave = { label, hour, minute, repeatDays, soundUri, soundName ->
                viewModel.saveAlarm(
                    existingId = editing?.id,
                    label = label,
                    hour = hour,
                    minute = minute,
                    enabled = true,
                    repeatDays = repeatDays,
                    soundUri = soundUri,
                    soundName = soundName
                )
                showEditor = false
            }
        )
    }
}

@Composable
private fun AlarmEditorDialog(
    existing: AlarmRecord?,
    onDismiss: () -> Unit,
    onSave: (String, Int, Int, List<Long>, String, String) -> Unit
) {
    val context = LocalContext.current
    var label by remember { mutableStateOf(existing?.label ?: "Morning Wake-Up") }
    var selectedHour24 by remember { mutableIntStateOf(existing?.hour?.toInt() ?: 6) }
    var selectedMinute by remember { mutableIntStateOf(existing?.minute?.toInt() ?: 0) }
    var repeatDays by remember { mutableStateOf(existing?.repeatDays?.toSet() ?: setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)) }
    var soundUri by remember { mutableStateOf(existing?.soundUri ?: "") }
    var soundName by remember { mutableStateOf(existing?.soundName ?: "Default Alarm") }

    val ringtonePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val picked: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (picked != null) {
                soundUri = picked.toString()
                soundName = RingtoneManager.getRingtone(context, picked)?.getTitle(context) ?: "Custom Alarm Sound"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Set Wake-Up Alarm" else "Edit Alarm", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Alarm Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ManualTime12HourField(
                    label = "Alarm Time (12-Hour, e.g. 06 : 00 AM)",
                    initialHour24 = selectedHour24,
                    initialMinute = selectedMinute,
                    onTimeChanged = { h24, min, _ ->
                        selectedHour24 = h24
                        selectedMinute = min
                    },
                    testTagPrefix = "alarm_time12"
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "⏰ Selected: ${DateTimeUtils.formatHourMinute(selectedHour24, selectedMinute)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Repeat Days", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = {
                        repeatDays = if (repeatDays.size == 7) emptySet() else setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)
                    }) {
                        Text(if (repeatDays.size == 7) "Clear" else "Daily")
                    }
                }
                RepeatDaysSelector(
                    selectedDays = repeatDays,
                    onToggleDay = { d -> repeatDays = if (d in repeatDays) repeatDays - d else repeatDays + d }
                )
                OutlinedButton(
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Alarm Sound")
                            if (soundUri.isNotBlank()) {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(soundUri))
                            }
                        }
                        runCatching { ringtonePicker.launch(intent) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Sound: $soundName")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        label.ifBlank { "Wake-Up Alarm" },
                        selectedHour24.coerceIn(0, 23),
                        selectedMinute.coerceIn(0, 59),
                        repeatDays.sorted(),
                        soundUri,
                        soundName
                    )
                },
                modifier = Modifier.testTag("alarm_save_btn")
            ) { Text("Save Alarm") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// --- EMOTION TRACKER SCREEN WITH DYNAMIC CUSTOM MOODS, COLORS & TEXT TOGGLE ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmotionTrackerScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit
) {
    val moodColors = LocalBhindlaMoodColors.current
    val isDark = moodColors.isDark
    val isHindi = uiState.profile?.language == "hi"
    val moodOptions = uiState.moodOptions
    val showLabels = uiState.showEmotionLabels

    var selectedEmotionKey by remember(uiState.activeEmotion, moodOptions) {
        mutableStateOf(
            if (uiState.activeEmotion == "DEFAULT") "HAPPY"
            else resolveMoodOption(uiState.activeEmotion, moodOptions).key
        )
    }
    val selectedMood = resolveMoodOption(selectedEmotionKey, moodOptions)

    var noteText by remember { mutableStateOf("") }
    var rangeTab by remember { mutableIntStateOf(0) }
    var editMode by remember { mutableStateOf(false) }
    var showMoodEditor by remember { mutableStateOf(false) }
    var editingMood by remember { mutableStateOf<MoodOption?>(null) }

    val today = DateTimeUtils.todayDate()
    val filtered = remember(uiState.emotions, rangeTab) {
        when (rangeTab) {
            0 -> uiState.emotions.filter { it.recordDate == today }
            1 -> uiState.emotions.filter { it.recordDate >= DateTimeUtils.daysAgoDate(6) }
            else -> uiState.emotions.filter { it.recordDate.take(7) == today.take(7) }
        }
    }

    BhindlaMoodBackdrop(showBottomLeaves = true) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BhindlaTopBar(
                    title = if (isHindi) "मेरा मूड" else "My Emotion",
                    onBack = onBack,
                    actions = {
                        IconButton(
                            onClick = { editingMood = null; showMoodEditor = true },
                            modifier = Modifier.testTag("emotion_topbar_add_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add new emotion")
                        }
                        IconButton(
                            onClick = { editMode = !editMode },
                            modifier = Modifier.testTag("emotion_topbar_edit_btn")
                        ) {
                            Icon(
                                imageVector = if (editMode) Icons.Default.Done else Icons.Default.Edit,
                                contentDescription = if (editMode) "Done editing emotions" else "Modify emotions",
                                tint = if (editMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                            )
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
                // Header prompt banner
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = moodColors.cardGlass,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (editMode) {
                                    if (isHindi) "किसी भी मूड पर टैप करके बदलें" else "Tap any emotion to edit name, emoji or color"
                                } else {
                                    if (isHindi) "आज आप कैसा महसूस कर रहे हैं?" else "How are you feeling today?"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            val otherName = uiState.connectedPersonName
                            Text(
                                text = if (isHindi) {
                                    if (otherName != null) {
                                        "किसी भी मूड पर टैप करें — आपके और $otherName दोनों के फ़ोन की थीम तुरंत बदल जाएगी!"
                                    } else {
                                        "किसी भी मूड पर टैप करें — दोनों कनेक्टेड फ़ोन की थीम तुरंत बदल जाएगी!"
                                    }
                                } else {
                                    if (otherName != null) {
                                        "Tap any mood — both your & ${otherName}'s app theme updates instantly!"
                                    } else {
                                        "Tap any mood — both connected phones' app theme updates instantly!"
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            val partnerBanner = uiState.activePartnerThemeBanner
                            val latestPartner = uiState.latestPartnerEmotion
                            if (partnerBanner != null) {
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = if (isHindi) {
                                            "🎨 ${partnerBanner.fromName} का मूड थीम लागू: ${partnerBanner.emoji} ${partnerBanner.label}"
                                        } else {
                                            "🎨 Synced from ${partnerBanner.fromName}: ${partnerBanner.emoji} ${partnerBanner.label}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            } else if (latestPartner != null) {
                                val resolved = resolveMoodOption(latestPartner.emotion, moodOptions)
                                val pEmoji = latestPartner.moodEmoji.ifBlank { resolved.emoji }
                                val pLabel = latestPartner.moodLabel.ifBlank { resolved.labelEn }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "💑 ${latestPartner.authorName}: $pEmoji $pLabel (${DateTimeUtils.formatTo12Hour(latestPartner.entryTime)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Quick Controls Bar: Add Emotion | Modify Emotions | Show/Hide Mood Text
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = { editingMood = null; showMoodEditor = true },
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f).testTag("emotion_add_custom_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isHindi) "नया मूड जोड़ें" else "Add Emotion",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Surface(
                                    onClick = { editMode = !editMode },
                                    shape = RoundedCornerShape(50),
                                    color = if (editMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(
                                        1.dp,
                                        if (editMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier.weight(1f).testTag("emotion_modify_toggle_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = if (editMode) Icons.Default.Done else Icons.Default.Edit,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (editMode) {
                                                if (isHindi) "बदलाव पूरा" else "Done Editing"
                                            } else {
                                                if (isHindi) "मूड बदलें" else "Modify Moods"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // Show / Hide Text Toggle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.setShowEmotionLabels(!showLabels) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("emotion_toggle_text_row"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showLabels) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isHindi) {
                                            if (showLabels) "मूड टेक्स्ट: चालू (हटाने के लिए टैप करें)" else "मूड टेक्स्ट: बंद (दिखाने के लिए टैप करें)"
                                        } else {
                                            if (showLabels) "Show Emotion Text: ON" else "Show Emotion Text: OFF (Emoji Only)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Switch(
                                    checked = showLabels,
                                    onCheckedChange = { viewModel.setShowEmotionLabels(it) },
                                    modifier = Modifier.testTag("emotion_toggle_text_switch")
                                )
                            }

                            // Live Partner Theme Sync Toggle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.setSyncPartnerMoodTheme(!uiState.syncPartnerMoodTheme) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("emotion_partner_theme_sync_row"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    val syncTargetName = uiState.connectedPersonName
                                    Text(
                                        text = if (isHindi) {
                                            if (syncTargetName != null) "🎨 $syncTargetName का मूड थीम सिंक (Live)"
                                            else "🎨 लाइव मूड थीम सिंक"
                                        } else {
                                            if (syncTargetName != null) "🎨 Sync Theme with $syncTargetName (Live)"
                                            else "🎨 Live Mood Theme Sync"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isHindi) {
                                            if (syncTargetName != null) "$syncTargetName जिस मूड पर टैप करें, आपके फ़ोन में वही थीम लग जाएगी"
                                            else "दूसरा व्यक्ति जिस मूड पर टैप करे, आपके फ़ोन में वही थीम लग जाएगी"
                                        } else {
                                            if (syncTargetName != null) "When $syncTargetName taps an emotion, your phone switches to that theme"
                                            else "When the other connected phone taps an emotion, your theme updates"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = uiState.syncPartnerMoodTheme,
                                    onCheckedChange = { viewModel.setSyncPartnerMoodTheme(it) },
                                    modifier = Modifier.testTag("emotion_partner_theme_sync_switch")
                                )
                            }
                        }
                    }
                }

                // Dynamic 3-Column Mood Grid (Built-in + User-Added Custom Emotions!)
                item {
                    val rows = moodOptions.chunked(3)
                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        rows.forEach { rowMoods ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(11.dp)
                            ) {
                                rowMoods.forEach { mood ->
                                    MoodGridTile(
                                        mood = mood,
                                        isSelected = selectedMood.key.equals(mood.key, ignoreCase = true),
                                        isDark = isDark,
                                        isHindi = isHindi,
                                        showLabel = showLabels,
                                        editMode = editMode,
                                        onClick = {
                                            if (editMode) {
                                                editingMood = mood
                                                showMoodEditor = true
                                            } else {
                                                selectedEmotionKey = mood.key
                                                viewModel.tapEmotionAndSyncPartner(mood.key)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - rowMoods.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Optional Note Input + Full-Width "✓ Save Mood" Pill Button
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            placeholder = {
                                Text(
                                    text = if (isHindi) "नोट जोड़ें (वैकल्पिक)..." else "Add a note (optional)...",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            shape = RoundedCornerShape(18.dp),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(moodColors.cardGlass, RoundedCornerShape(18.dp))
                        )

                        Button(
                            onClick = {
                                viewModel.saveEmotion(selectedMood.key, noteText)
                                noteText = ""
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("emotion_save_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            val saveName = if (showLabels) {
                                " (${if (isHindi) selectedMood.labelHi else selectedMood.labelEn})"
                            } else {
                                " ${selectedMood.emoji}"
                            }
                            Text(
                                text = if (isHindi) "मूड सहेजें$saveName" else "Save Mood$saveName",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                item { PeriodRangeChips(rangeTab, listOf("Today", "Weekly", "Monthly")) { rangeTab = it } }

                if (filtered.isNotEmpty()) {
                    item {
                        val counts = filtered.groupingBy { it.emotion }.eachCount().entries.sortedByDescending { it.value }
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Mood Trend Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                counts.take(6).forEach { (emoKey, count) ->
                                    val emo = resolveMoodOption(emoKey, moodOptions)
                                    val pal = resolveEmotionPalette(emoKey, moodOptions)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val rowText = if (showLabels) "${emo.emoji} ${if (isHindi) emo.labelHi else emo.labelEn}" else emo.emoji
                                        Text(rowText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (isDark) pal.containerDark else pal.containerLight
                                        ) {
                                            Text(
                                                text = "$count check-ins",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isDark) pal.primaryDark else pal.primary,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                items(filtered, key = { it.id }) { rec ->
                    val emo = resolveMoodOption(rec.emotion, moodOptions)
                    val pal = resolveEmotionPalette(rec.emotion, moodOptions)
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isDark) pal.containerDark else pal.containerLight),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(emo.emoji, fontSize = 22.sp)
                                }
                                Column {
                                    if (showLabels) {
                                        Text(
                                            text = if (isHindi) emo.labelHi else emo.labelEn,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text("${rec.recordDate} • ${DateTimeUtils.formatTo12Hour(rec.entryTime)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (rec.notes.isNotBlank()) Text(rec.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                            IconButton(onClick = { viewModel.deleteEmotion(rec.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete mood", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(36.dp)) }
            }
        }
    }

    if (showMoodEditor) {
        MoodEditorDialog(
            existing = editingMood,
            isDark = isDark,
            onDismiss = { showMoodEditor = false },
            onSave = { label, emoji, colorHex ->
                viewModel.saveMoodOption(editingMood?.key, label, emoji, colorHex)
                showMoodEditor = false
            },
            onDelete = editingMood?.takeIf { it.isCustom }?.let { custom ->
                {
                    viewModel.deleteCustomMood(custom.key)
                    showMoodEditor = false
                }
            },
            onResetDefault = editingMood?.takeIf { !it.isCustom }?.let { builtIn ->
                {
                    viewModel.resetMoodToDefault(builtIn.key)
                    showMoodEditor = false
                }
            }
        )
    }
}

@Composable
private fun MoodGridTile(
    mood: MoodOption,
    isSelected: Boolean,
    isDark: Boolean,
    isHindi: Boolean,
    showLabel: Boolean,
    editMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = paletteFromHex(mood.colorHex)
    val tileBg = if (isDark) pal.containerDark else pal.containerLight
    val labelColor = if (isDark) DarkInk else LightInk

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = tileBg),
        border = BorderStroke(
            width = if (isSelected || editMode) 2.2.dp else 1.2.dp,
            color = when {
                editMode -> pal.primary
                isSelected -> MaterialTheme.colorScheme.primary
                else -> Color.White.copy(alpha = 0.78f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 1.dp),
        modifier = modifier
            .height(104.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("emotion_card_${mood.key.lowercase()}")
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            if (editMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(pal.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit ${mood.labelEn}",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            } else if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = mood.emoji,
                    fontSize = if (showLabel) 34.sp else 44.sp
                )
                if (showLabel) {
                    Text(
                        text = if (isHindi) mood.labelHi else mood.labelEn,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoodEditorDialog(
    existing: MoodOption?,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
    onDelete: (() -> Unit)?,
    onResetDefault: (() -> Unit)?
) {
    var label by remember(existing) { mutableStateOf(existing?.labelEn ?: "") }
    var emoji by remember(existing) { mutableStateOf(existing?.emoji ?: "🌸") }
    var selectedHex by remember(existing) { mutableStateOf(existing?.colorHex ?: MoodColorPresets[1].hex) }

    val previewPalette = paletteFromHex(selectedHex)
    val previewBg = if (isDark) previewPalette.containerDark else previewPalette.containerLight
    val previewPrimary = if (isDark) previewPalette.primaryDark else previewPalette.primary
    val previewInk = if (isDark) DarkInk else LightInk

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "Add New Emotion & Color" else "Modify Emotion & Color",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Theme Preview Pill
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = previewBg,
                    border = BorderStroke(2.dp, previewPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(emoji.ifBlank { "✨" }, fontSize = 32.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label.ifBlank { "Emotion Preview" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = previewInk
                            )
                            Text(
                                text = "Live app theme color preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = previewPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { if (it.length <= 28) label = it },
                    label = { Text("Emotion Name (e.g., Peaceful, Shy)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mood_editor_name_input")
                )

                OutlinedTextField(
                    value = emoji,
                    onValueChange = { if (it.length <= 8) emoji = it },
                    label = { Text("Emoji (type or pick below)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mood_editor_emoji_input")
                )

                Text(
                    text = "Quick Pick Emoji",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickMoodEmojis.forEach { item ->
                        val picked = emoji == item
                        Surface(
                            onClick = { emoji = item },
                            shape = RoundedCornerShape(12.dp),
                            color = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (picked) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                        ) {
                            Text(
                                text = item,
                                fontSize = 22.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "Choose Theme Color",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MoodColorPresets.forEach { preset ->
                        val swatchColor = parseColorHexOrDefault(preset.hex)
                        val isPicked = selectedHex.equals(preset.hex, ignoreCase = true)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedHex = preset.hex }
                                .padding(2.dp)
                                .testTag("mood_color_${preset.name.lowercase().replace(' ', '_')}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (isPicked) 3.dp else 1.dp,
                                        color = if (isPicked) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.7f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isPicked) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = preset.name,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = preset.name,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.fillMaxWidth().testTag("mood_editor_delete_btn")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Custom Emotion", color = MaterialTheme.colorScheme.error)
                    }
                } else if (onResetDefault != null) {
                    OutlinedButton(
                        onClick = onResetDefault,
                        modifier = Modifier.fillMaxWidth().testTag("mood_editor_reset_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset to Default")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeName = label.trim().ifBlank { existing?.labelEn ?: "My Mood" }
                    val safeEmoji = emoji.trim().ifBlank { "✨" }
                    onSave(safeName, safeEmoji, selectedHex)
                },
                modifier = Modifier.testTag("mood_editor_save_btn")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
