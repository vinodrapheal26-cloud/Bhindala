package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.EmotionType
import com.example.data.model.FoodUnit
import com.example.data.model.MealCategory
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SimpleBarChart
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BhindlaAmberAccent
import com.example.ui.theme.BhindlaMintAccent
import com.example.ui.theme.BhindlaPurple
import com.example.ui.theme.BhindlaRoseAccent
import com.example.ui.theme.BhindlaSkyAccent
import com.example.util.DateRangeFilter
import com.example.util.DateTimeUtils
import androidx.compose.ui.platform.LocalContext
import com.example.ui.components.BothProgressBadgeAvatar
import com.example.ui.components.BothProgressBadgePickerDialog
import com.example.ui.components.BothProgressBadgeStore
import com.example.util.SmartSleepMonitor
import com.example.viewmodel.BhindlaUiState

// --- TWO-PERSON MUTUAL PROGRESS & PARTNER MONITOR DASHBOARD ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonitorDashboardScreen(
    uiState: BhindlaUiState,
    currentUserId: String,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isHindi = uiState.profile?.language == "hi"
    var dateFilter by remember { mutableStateOf(DateRangeFilter.TODAY) }
    var customDate by remember { mutableStateOf(DateTimeUtils.todayDate()) }
    var viewMode by remember { mutableStateOf("COMPARE") } // COMPARE | PARTNER | ME
    var bothBadge by remember { mutableStateOf(BothProgressBadgeStore.load(context)) }
    var showBadgePicker by remember { mutableStateOf(false) }

    val activeSpace = uiState.activeSpace
    val spaceId = activeSpace?.id.orEmpty()
    val mySummary = uiState.myTodaySummary
    val partnerSummaries = uiState.partnerTodaySummaries
    val primaryPartner = uiState.primaryPartnerSummary
    val otherName = uiState.connectedPersonName

    fun <T> filterRecords(
        ownList: List<T>,
        sharedList: List<T>,
        spaceOf: (T) -> String,
        uidOf: (T) -> String,
        dateOf: (T) -> String,
        idOf: (T) -> String
    ): List<T> {
        val combined = when (viewMode) {
            "ME" -> ownList
            "PARTNER" -> sharedList.filter { (spaceId.isBlank() || spaceOf(it) == spaceId) && uidOf(it) != currentUserId }
            else -> (ownList + sharedList.filter { spaceId.isBlank() || spaceOf(it) == spaceId }).distinctBy(idOf)
        }
        return combined.filter { DateTimeUtils.matchesDateRange(dateOf(it), dateFilter, customDate) }
    }

    val schedules = filterRecords(uiState.schedules, uiState.sharedSchedules, { it.sharedSpaceId }, { it.userId }, { it.recordDate }, { it.id })
    val tasks = filterRecords(uiState.tasks, uiState.sharedTasks, { it.sharedSpaceId }, { it.userId }, { it.recordDate }, { it.id })
    val foods = filterRecords(uiState.foodEntries, uiState.sharedFood, { it.sharedSpaceId }, { it.userId }, { it.recordDate }, { it.id })
    val milk = filterRecords(uiState.milkEntries, uiState.sharedMilk, { it.sharedSpaceId }, { it.userId }, { it.recordDate }, { it.id })
    val protein = filterRecords(uiState.proteinEntries, uiState.sharedProtein, { it.sharedSpaceId }, { it.userId }, { it.recordDate }, { it.id })
    val water = filterRecords(uiState.waterEntries, uiState.sharedWater, { it.sharedSpaceId }, { it.userId }, { it.recordDate }, { it.id })
    val sleep = filterRecords(uiState.sleepRecords, uiState.sharedSleep, { it.sharedSpaceId }, { it.userId }, { it.recordDate }, { it.id })
    val emotions = filterRecords(uiState.emotions, uiState.sharedEmotions, { it.sharedSpaceId }, { it.userId }, { it.recordDate }, { it.id })
    val partnerPeriods = uiState.sharedPeriods.filter {
        (spaceId.isBlank() || it.sharedSpaceId == spaceId) &&
            it.userId != currentUserId &&
            DateTimeUtils.matchesDateRange(it.recordDate, dateFilter, customDate)
    }

    val completedTasks = tasks.count { it.status == "COMPLETED" }
    val pendingTasks = tasks.count { it.status == "PENDING" }
    val missedTasks = tasks.count { it.status == "MISSED" || (it.status == "PENDING" && it.recordDate < DateTimeUtils.todayDate()) }
    val totalWaterMl = water.sumOf { it.amountMl }
    val totalMilkMl = milk.sumOf { it.amountMl }
    val totalProteinG = protein.sumOf { it.proteinGrams }
    val latestSleep = sleep.firstOrNull()
    val latestEmotion = emotions.firstOrNull()
    val taskPct = if (tasks.isNotEmpty()) completedTasks.toFloat() / tasks.size else 0f
    val schedPct = if (schedules.isNotEmpty()) schedules.count { it.status == "COMPLETED" }.toFloat() / schedules.size else 0f
    val waterPct = (totalWaterMl / 2500f).coerceIn(0f, 1f)
    val monitorProgress = ((taskPct + schedPct + waterPct) / 3f).coerceIn(0f, 1f)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = if (isHindi) "दोनों की प्रगति" else "Both Progress",
                subtitle = activeSpace?.let { "${it.name} • ${strings.syncedRealtime}" }
                    ?: if (isHindi) "दो फ़ोन जोड़कर एक-दूसरे की प्रगति देखें" else "Link two phones to compare daily progress"
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeSpace == null) {
                item {
                    Card(shape = RoundedCornerShape(22.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
                            Text(
                                text = if (isHindi) "अभी दूसरा फ़ोन नहीं जुड़ा है" else "Connect Both Phones (Separate Profiles)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isHindi) {
                                    "दोनों लोग अपने अलग-अलग अकाउंट से लॉग-इन करके Invite Code से जुड़ें — फिर दोनों एक-दूसरे के आज के टास्क, पानी, खाना, नींद और मूड थीम लाइव देख सकेंगे।"
                                } else {
                                    "Sign in on each phone with separate accounts (Male / Female) and link via Invite Code in Settings — both of you can see each other's daily tasks, progress, and live mood theme!"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onOpenSettings, modifier = Modifier.testTag("monitor_open_settings_btn")) {
                                Text(if (isHindi) "दो-फ़ोन कनेक्शन सेटअप करें" else "Set Up Two-Phone Connection")
                            }
                        }
                    }
                }
            } else {
                // 3-Mode View Selector: Compare Both | Partner's Today | My Today
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BothProgressBadgeAvatar(
                                badge = bothBadge,
                                size = 40.dp,
                                showEditIndicator = true,
                                onClick = { showBadgePicker = true },
                                modifier = Modifier.testTag("monitor_both_badge_edit_btn")
                            )
                            Text(
                                text = if (isHindi) "फ़ोटो / इमोजी बदलने के लिए आइकन पर टैप करें" else "Tap icon to change custom photo or emoji",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = viewMode == "COMPARE",
                                onClick = { viewMode = "COMPARE" },
                                label = { Text("${bothBadge.emoji} " + if (isHindi) "दोनों की तुलना" else "Compare Both") },
                                modifier = Modifier.testTag("monitor_tab_compare")
                            )
                            FilterChip(
                                selected = viewMode == "PARTNER",
                                onClick = { viewMode = "PARTNER" },
                                label = {
                                    val pName = otherName?.take(14)
                                    Text(if (pName != null) "👤 $pName" else if (isHindi) "दूसरा सदस्य" else "Connected Member")
                                },
                                modifier = Modifier.testTag("monitor_tab_partner")
                            )
                            FilterChip(
                                selected = viewMode == "ME",
                                onClick = { viewMode = "ME" },
                                label = { Text(if (isHindi) "🙋 मेरी प्रगति" else "🙋 My Progress") },
                                modifier = Modifier.testTag("monitor_tab_me")
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                DateRangeFilter.TODAY to strings.today,
                                DateRangeFilter.YESTERDAY to strings.yesterday,
                                DateRangeFilter.THIS_WEEK to strings.thisWeek,
                                DateRangeFilter.THIS_MONTH to strings.thisMonth,
                                DateRangeFilter.CUSTOM to strings.customDate
                            ).forEach { (flt, lbl) ->
                                FilterChip(
                                    selected = dateFilter == flt,
                                    onClick = { dateFilter = flt },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                        if (dateFilter == DateRangeFilter.CUSTOM) {
                            OutlinedTextField(
                                value = customDate,
                                onValueChange = { customDate = it },
                                label = { Text("Custom Date (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Side-by-Side Two-Person Comparison Card (Always highlighted in COMPARE mode!)
                if (viewMode == "COMPARE") {
                    item {
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().testTag("monitor_both_comparison_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = if (isHindi) "आज का लाइव स्कोरकार्ड (दोनों)" else "Today's Side-by-Side Progress",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                                        Text(
                                            text = "${activeSpace.memberUids.size} Linked",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PersonProgressCompareColumn(
                                        summary = mySummary,
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        isHindi = isHindi,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (primaryPartner != null) {
                                        PersonProgressCompareColumn(
                                            summary = primaryPartner,
                                            accentColor = BhindlaRoseAccent,
                                            isHindi = isHindi,
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                BothProgressBadgeAvatar(
                                                    badge = bothBadge,
                                                    size = 44.dp
                                                )
                                                Text(
                                                    text = if (isHindi) "दूसरे फ़ोन का इंतज़ार" else "Waiting to Connect",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Invite Code:\n${activeSpace.inviteCode}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }

                                // If more than 1 partner is in the space, show additional partner cards cleanly
                                partnerSummaries.drop(1).forEach { extraPartner ->
                                    PersonProgressCompareColumn(
                                        summary = extraPartner,
                                        accentColor = BhindlaSkyAccent,
                                        isHindi = isHindi,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Single-person summary card when viewing PARTNER or ME tab
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = if (viewMode == "ME") {
                                                if (isHindi) "मेरा सारांश" else "My Progress Summary"
                                            } else {
                                                "${otherName ?: "Connected Member"} • Summary"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text("Tasks: ✅ $completedTasks done • ⏳ $pendingTasks pending • ❌ $missedTasks missed", style = MaterialTheme.typography.bodySmall)
                                    Text("Water: ${DateTimeUtils.formatMlAndLitres(totalWaterMl)} • Milk: $totalMilkMl ml", style = MaterialTheme.typography.bodySmall)
                                    Text("Protein: ${"%.1f".format(totalProteinG)}g • Food logs: ${foods.size}", style = MaterialTheme.typography.bodySmall)
                                    if (latestSleep != null) {
                                        Text("Sleep: ${DateTimeUtils.formatDurationMinutes(latestSleep.durationMinutes)} (Wake: ${DateTimeUtils.formatTo12Hour(latestSleep.wakeTime)})", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (latestEmotion != null) {
                                        val e = com.example.ui.theme.resolveMoodOption(latestEmotion.emotion, uiState.moodOptions)
                                        val emoji = latestEmotion.moodEmoji.ifBlank { e.emoji }
                                        val label = latestEmotion.moodLabel.ifBlank { e.labelEn }
                                        Text("Latest Mood: $emoji $label by ${latestEmotion.authorName} at ${DateTimeUtils.formatTo12Hour(latestEmotion.entryTime)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                                CircularProgressRing(progress = monitorProgress, size = 72.dp, strokeWidth = 7.dp)
                            }
                        }
                    }
                }

                // Live Sleep / Sleepy / Wake-Up Status (Strictly opt-in)
                item {
                    val liveStatuses = uiState.sharedSleepStatuses.filter { status ->
                        (spaceId.isBlank() || status.sharedSpaceId == spaceId) &&
                            (viewMode != "PARTNER" || status.userId != currentUserId)
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, BhindlaPurple.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth().testTag("monitor_live_sleep_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Live Sleep & Wake-Up Status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (liveStatuses.isEmpty()) {
                                Text(
                                    text = "🔒 Private by default — connected member's live Sleepy / Sleep Mode / Wake-Up status appears here only if they turn ON Live Sleep Sharing.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                liveStatuses.forEach { st ->
                                    val badge = when (st.state) {
                                        SmartSleepMonitor.STATE_ASLEEP -> {
                                            val auto = if (st.autoDetected) " (Auto-detected)" else ""
                                            "😴 ${st.authorName} is in Sleep Mode since ${DateTimeUtils.formatTo12Hour(st.sleepStartTime.ifBlank { st.entryTime })}$auto"
                                        }
                                        SmartSleepMonitor.STATE_SLEEPY -> "🥱 ${st.authorName} is feeling sleepy (${DateTimeUtils.formatTo12Hour(st.entryTime)})"
                                        else -> "☀️ ${st.authorName} is Awake (woke ${DateTimeUtils.formatTo12Hour(st.wakeTime.ifBlank { st.entryTime })})"
                                    }
                                    Text(badge, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    if (st.statusNote.isNotBlank()) {
                                        Text(
                                            text = "${st.statusNote} • ${DateTimeUtils.formatTimestamp(st.updatedAt ?: st.createdAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // MD Privacy Card (only shows female partner's MD if explicitly consented)
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, BhindlaRoseAccent.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = BhindlaRoseAccent)
                            Column {
                                Text("MD Privacy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (partnerPeriods.isEmpty()) {
                                    Text("Private by default — visible only if ${otherName ?: "the connected member"} explicitly consents to share MD updates.", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    val p = partnerPeriods.first()
                                    Text("Shared with consent by ${p.authorName}: Start ${p.startDate} (${p.durationDays}d)", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                // Tasks Breakdown (Clearly shows Completed ✅ vs Pending ⏳ for each person!)
                if (tasks.isNotEmpty()) {
                    item {
                        Text(
                            text = if (isHindi) "✅ आज के टास्क ($completedTasks पूर्ण / ${tasks.size} कुल)" else "✅ Tasks Breakdown ($completedTasks completed / ${tasks.size} total)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(tasks, key = { "mt_${it.id}" }) { t ->
                        val statusIcon = when (t.status) {
                            "COMPLETED" -> "✅ Completed"
                            "MISSED" -> "❌ Missed"
                            else -> "⏳ Pending"
                        }
                        val who = if (t.userId == currentUserId) "${t.authorName.ifBlank { mySummary.displayName }} (You)" else t.authorName.ifBlank { otherName ?: "Member" }
                        MonitorFeedCard(
                            title = t.title,
                            detail = "$statusIcon • Priority ${t.priority}" + if (t.description.isNotBlank()) "\n${t.description}" else "",
                            author = who,
                            timestamp = "${t.recordDate} • ${DateTimeUtils.formatTo12Hour(t.dueTime)} • ${DateTimeUtils.formatTimestamp(t.updatedAt ?: t.createdAt)}"
                        )
                    }
                }

                // Schedules
                if (schedules.isNotEmpty()) {
                    item {
                        val doneSched = schedules.count { it.status == "COMPLETED" }
                        Text("📅 Daily Schedule ($doneSched/${schedules.size} done)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    items(schedules, key = { "ms_${it.id}" }) { s ->
                        val statusIcon = if (s.status == "COMPLETED") "✅ Completed" else "⏳ ${s.status}"
                        val who = if (s.userId == currentUserId) "${s.authorName.ifBlank { mySummary.displayName }} (You)" else s.authorName.ifBlank { otherName ?: "Member" }
                        MonitorFeedCard(
                            title = "${s.title} (${DateTimeUtils.formatTo12Hour(s.startTime)}–${DateTimeUtils.formatTo12Hour(s.endTime)})",
                            detail = statusIcon,
                            author = who,
                            timestamp = "${s.recordDate} • ${DateTimeUtils.formatTimestamp(s.updatedAt ?: s.createdAt)}"
                        )
                    }
                }

                // Food Consumed
                if (foods.isNotEmpty()) {
                    item { Text("🍽️ Food Consumed (${foods.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    items(foods, key = { "mf_${it.id}" }) { f ->
                        val who = if (f.userId == currentUserId) "${f.authorName.ifBlank { mySummary.displayName }} (You)" else f.authorName.ifBlank { otherName ?: "Member" }
                        MonitorFeedCard(
                            title = "${f.foodName} (${f.quantity} ${FoodUnit.fromRaw(f.unit).labelEn})",
                            detail = MealCategory.fromRaw(f.category).labelEn,
                            author = who,
                            timestamp = "${f.recordDate} • ${DateTimeUtils.formatTo12Hour(f.mealTime)} • ${DateTimeUtils.formatTimestamp(f.updatedAt ?: f.createdAt)}"
                        )
                    }
                }

                // Water, Milk & Protein entries
                if (water.isNotEmpty() || milk.isNotEmpty() || protein.isNotEmpty()) {
                    item { Text("💧 Hydration, Milk & Protein Updates", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    items(water.take(8), key = { "mw_${it.id}" }) { w ->
                        val who = if (w.userId == currentUserId) "${w.authorName.ifBlank { mySummary.displayName }} (You)" else w.authorName.ifBlank { otherName ?: "Member" }
                        MonitorFeedCard(
                            title = "💧 Water: ${w.amountMl} ml (${w.bottleLabel})",
                            detail = "Hydration log",
                            author = who,
                            timestamp = "${w.recordDate} • ${DateTimeUtils.formatTo12Hour(w.entryTime)} • ${DateTimeUtils.formatTimestamp(w.createdAt)}"
                        )
                    }
                    items(milk.take(5), key = { "mm_${it.id}" }) { m ->
                        val who = if (m.userId == currentUserId) "${m.authorName.ifBlank { mySummary.displayName }} (You)" else m.authorName.ifBlank { otherName ?: "Member" }
                        MonitorFeedCard(
                            title = "🥛 Milk: ${m.amountMl} ml",
                            detail = m.notes.ifBlank { "Milk log" },
                            author = who,
                            timestamp = "${m.recordDate} • ${DateTimeUtils.formatTo12Hour(m.entryTime)} • ${DateTimeUtils.formatTimestamp(m.createdAt)}"
                        )
                    }
                    items(protein.take(5), key = { "mp_${it.id}" }) { p ->
                        val who = if (p.userId == currentUserId) "${p.authorName.ifBlank { mySummary.displayName }} (You)" else p.authorName.ifBlank { otherName ?: "Member" }
                        MonitorFeedCard(
                            title = "💪 ${p.foodName}: ~${"%.1f".format(p.proteinGrams)}g protein",
                            detail = "${p.quantity} ${p.unit}",
                            author = who,
                            timestamp = "${p.recordDate} • ${DateTimeUtils.formatTo12Hour(p.entryTime)} • ${DateTimeUtils.formatTimestamp(p.createdAt)}"
                        )
                    }
                }

                // Live Shared Notifications Feed
                if (uiState.sharedNotifications.isNotEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Text("Recent Real-Time Activity Alerts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    items(uiState.sharedNotifications.take(10), key = { "mn_${it.id}" }) { n ->
                        MonitorFeedCard(
                            title = n.title,
                            detail = n.message,
                            author = n.authorName,
                            timestamp = "${n.recordDate} • ${DateTimeUtils.formatTo12Hour(n.entryTime)}"
                        )
                    }
                }

                if (schedules.isEmpty() && tasks.isEmpty() && foods.isEmpty() && water.isEmpty() && milk.isEmpty() && protein.isEmpty() && sleep.isEmpty() && emotions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Group,
                            title = "No activities logged for this date filter yet",
                            subtitle = "Add a task, water, meal, or tap an emotion — both phones update in real time!"
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }

    if (showBadgePicker) {
        BothProgressBadgePickerDialog(
            current = bothBadge,
            isHindi = isHindi,
            onUpdated = { bothBadge = it },
            onDismiss = { showBadgePicker = false }
        )
    }
}

@Composable
private fun PersonProgressCompareColumn(
    summary: com.example.viewmodel.PersonDaySummary,
    accentColor: Color,
    isHindi: Boolean,
    modifier: Modifier = Modifier
) {
    val genderBadge = when (summary.gender) {
        "MALE" -> "👨 Male"
        "FEMALE" -> "👩 Female"
        else -> if (summary.isSelf) "🙋 You" else "👤 ${summary.displayName.take(10)}"
    }
    val pct = (summary.overallProgress * 100).toInt().coerceIn(0, 100)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = accentColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = genderBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Text(
                text = summary.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            CircularProgressRing(
                progress = summary.overallProgress,
                size = 64.dp,
                strokeWidth = 6.dp,
                progressColor = accentColor,
                centerLabel = "$pct%"
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "✅ Tasks: ${summary.tasksDone}/${summary.tasksTotal}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "📅 Sched: ${summary.schedulesDone}/${summary.schedulesTotal}",
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = "💧 Water: ${summary.waterMl}ml",
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = "🥛 ${summary.milkMl}ml • 💪 ${"%.0f".format(summary.proteinG)}g",
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = "🍽️ Meals: ${summary.foodCount} • 😴 ${if (summary.sleepMinutes > 0L) DateTimeUtils.formatDurationMinutes(summary.sleepMinutes) else "--"}",
                    style = MaterialTheme.typography.labelSmall
                )
                if (!summary.latestEmotionEmoji.isNullOrBlank()) {
                    Text(
                        text = "${summary.latestEmotionEmoji} ${summary.latestEmotionLabel.orEmpty()} (${DateTimeUtils.formatTo12Hour(summary.latestEmotionTime.orEmpty())})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
                if (!summary.liveSleepState.isNullOrBlank()) {
                    val liveLbl = when (summary.liveSleepState) {
                        SmartSleepMonitor.STATE_ASLEEP -> if (isHindi) "😴 सो रहे हैं" else "😴 Sleeping"
                        SmartSleepMonitor.STATE_SLEEPY -> if (isHindi) "🥱 नींद आ रही" else "🥱 Sleepy"
                        else -> if (isHindi) "☀️ जाग रहे हैं" else "☀️ Awake"
                    }
                    Text(
                        text = liveLbl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MonitorFeedCard(
    title: String,
    detail: String,
    author: String,
    timestamp: String
) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        text = author,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(timestamp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

// --- PROGRESS REPORTS & ANALYTICS SCREEN ---

@Composable
fun ProgressReportsScreen(
    uiState: BhindlaUiState,
    onBack: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val last7 = DateTimeUtils.lastNDates(7)
    val dayLabels = last7.map { DateTimeUtils.shortDayLabel(it) }

    val water7 = last7.map { d -> uiState.waterEntries.filter { it.recordDate == d }.sumOf { it.amountMl }.toFloat() }
    val milk7 = last7.map { d -> uiState.milkEntries.filter { it.recordDate == d }.sumOf { it.amountMl }.toFloat() }
    val protein7 = last7.map { d -> uiState.proteinEntries.filter { it.recordDate == d }.sumOf { it.proteinGrams }.toFloat() }
    val sleep7 = last7.map { d -> (uiState.sleepRecords.firstOrNull { it.recordDate == d }?.durationMinutes ?: 0L) / 60f }
    val taskPct7 = last7.map { d ->
        val dayTasks = uiState.tasks.filter { it.recordDate == d }
        if (dayTasks.isEmpty()) 0f else (dayTasks.count { it.status == "COMPLETED" } * 100f / dayTasks.size)
    }

    val moodCounts = uiState.emotions.groupingBy { it.emotion }.eachCount().entries.sortedByDescending { it.value }
    val mealCounts = uiState.foodEntries.groupingBy { it.category }.eachCount()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = strings.progressReports,
                subtitle = "7-Day & Monthly Wellness Analytics",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Overall Today & Weekly Rings
            item {
                Card(shape = RoundedCornerShape(22.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CircularProgressRing(progress = uiState.todayTaskProgress, size = 76.dp, progressColor = BhindlaPurple)
                            Text("Today Tasks", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CircularProgressRing(progress = uiState.todayScheduleProgress, size = 76.dp, progressColor = BhindlaMintAccent)
                            Text("Schedule", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CircularProgressRing(progress = uiState.overallDailyProgress, size = 76.dp, progressColor = BhindlaRoseAccent)
                            Text("Overall", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                ReportChartCard(
                    title = "Weekly Task Completion (%)",
                    subtitle = "Percentage of tasks completed each day",
                    labels = dayLabels,
                    values = taskPct7,
                    color = BhindlaPurple,
                    target = 100f,
                    suffix = "%"
                )
            }

            item {
                ReportChartCard(
                    title = "Daily Water Intake (ml)",
                    subtitle = "Goal line: ${uiState.profile?.waterTargetMl ?: 2500} ml",
                    labels = dayLabels,
                    values = water7,
                    color = BhindlaSkyAccent,
                    target = (uiState.profile?.waterTargetMl ?: 2500L).toFloat()
                )
            }

            item {
                ReportChartCard(
                    title = "Protein Intake (g)",
                    subtitle = "Goal line: ${uiState.profile?.proteinTargetG ?: 60} g (estimated)",
                    labels = dayLabels,
                    values = protein7,
                    color = BhindlaMintAccent,
                    target = (uiState.profile?.proteinTargetG ?: 60L).toFloat(),
                    suffix = "g"
                )
            }

            item {
                ReportChartCard(
                    title = "Milk Consumption (ml)",
                    subtitle = "7-day milk intake",
                    labels = dayLabels,
                    values = milk7,
                    color = Color(0xFF8B5CF6)
                )
            }

            item {
                ReportChartCard(
                    title = "Sleep Duration (hours)",
                    subtitle = "8-hour target line",
                    labels = dayLabels,
                    values = sleep7,
                    color = Color(0xFF4F46E5),
                    target = 8f,
                    suffix = "h"
                )
            }

            // Food History Breakdown
            item {
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Food Diary Breakdown (${uiState.foodEntries.size} entries)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        MealCategory.entries.forEach { cat ->
                            val c = mealCounts[cat.name] ?: 0
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(cat.labelEn, style = MaterialTheme.typography.bodyMedium)
                                Text("$c meals", style = MaterialTheme.typography.labelLarge, color = BhindlaAmberAccent)
                            }
                        }
                    }
                }
            }

            // Mood History Summary
            item {
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Mood History (${uiState.emotions.size} check-ins)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (moodCounts.isEmpty()) {
                            Text("Log emotions in the Emotion Tracker to view mood trends.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            moodCounts.take(6).forEach { (key, count) ->
                                val emo = com.example.ui.theme.resolveMoodOption(key, uiState.moodOptions)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${emo.emoji} ${emo.labelEn}", style = MaterialTheme.typography.bodyMedium)
                                    Text("$count times", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            // Period History Summary
            item {
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("MD Calendar History (${uiState.periods.size} cycles)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (uiState.periods.isEmpty()) {
                            Text("No cycles recorded yet. Period data stays private by default.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            val avgDur = uiState.periods.map { it.durationDays }.average()
                            val avgCyc = uiState.periods.map { it.cycleLengthDays }.average()
                            Text("Average period duration: ${"%.1f".format(avgDur)} days • Avg cycle: ${"%.1f".format(avgCyc)} days", style = MaterialTheme.typography.bodyMedium)
                            uiState.periods.take(3).forEach { p ->
                                Text("• ${p.startDate} (${p.durationDays} days)", style = MaterialTheme.typography.bodySmall, color = BhindlaRoseAccent)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(48.dp)) }
        }
    }
}

@Composable
private fun ReportChartCard(
    title: String,
    subtitle: String,
    labels: List<String>,
    values: List<Float>,
    color: Color,
    target: Float? = null,
    suffix: String = ""
) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            SimpleBarChart(
                labels = labels,
                values = values,
                barColor = color,
                targetValue = target,
                unitSuffix = suffix
            )
        }
    }
}
