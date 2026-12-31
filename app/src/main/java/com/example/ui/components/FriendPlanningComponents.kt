package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CombinedCompletionStatus
import com.example.util.ThreeModeProgressSummary
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel

@Composable
fun ThreeModeSegmentedSelector(
    selectedMode: String, // "BOTH", "MY", "FRIEND", "COMMON"
    myLabel: String,
    friendLabel: String,
    commonLabel: String,
    onSelectMode: (String) -> Unit,
    modifier: Modifier = Modifier,
    showBothTab: Boolean = false,
    bothLabel: String = "Both"
) {
    val tabs = buildList {
        if (showBothTab) {
            add(Triple("BOTH", bothLabel, Icons.Default.Group))
        }
        add(Triple("MY", myLabel, Icons.Default.Person))
        add(Triple("FRIEND", friendLabel, Icons.Default.VerifiedUser))
        add(Triple("COMMON", commonLabel, Icons.Default.Group))
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEach { (key, label, icon) ->
                val selected = selectedMode == key
                Surface(
                    onClick = { onSelectMode(key) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    modifier = Modifier.weight(1f).testTag("mode_tab_$key")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (showBothTab) 4.dp else 6.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!showBothTab) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.size(4.dp))
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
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
fun FriendConnectionCard(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    compactWhenConnected: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val space = uiState.activeSpace
    val isConnected = uiState.isFriendConnected
    val myUid = uiState.profile?.userId.orEmpty()
    val friendName = uiState.friendDisplayName

    var joinCodeInput by remember { mutableStateOf("") }
    var showDisconnectDialog by remember { mutableStateOf(false) }

    if (isConnected && compactWhenConnected) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
            modifier = modifier.fillMaxWidth().testTag("friend_connected_banner")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF059669),
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Connected with $friendName",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Private 2-user connection • Real-time sync active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = { showDisconnectDialog = true },
                    modifier = Modifier.testTag("friend_disconnect_btn")
                ) {
                    Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Disconnect")
                }
            }
        }
    } else {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = modifier.fillMaxWidth().testTag("connect_with_friend_card")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isConnected) "Connected with $friendName" else "Connect with Friend",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Secure 2-user connection using individual Google accounts. No third user can access your shared schedule.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (space == null) {
                    Button(
                        onClick = { viewModel.createSharedSpace("Bhindla Friend Space") },
                        modifier = Modifier.fillMaxWidth().testTag("friend_generate_invite_btn")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Generate Invitation Code")
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isConnected) "2/2 Connected" else "Waiting for Friend to accept",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Code: ${space.inviteCode}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { clipboard.setText(AnnotatedString(space.inviteCode)) }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy invite code")
                                }
                                IconButton(
                                    onClick = {
                                        val shareText = "Join my Bhindla Shared Schedule! Open Bhindla → Daily Schedule → Friend tab and enter invite code: ${space.inviteCode} (BHINDLA:${space.inviteCode})"
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share Bhindla Invitation"))
                                    }
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share invitation link")
                                }
                                if (space.ownerId == myUid) {
                                    IconButton(onClick = { viewModel.regenerateInviteCode() }) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Regenerate code")
                                    }
                                }
                            }
                        }
                    }
                    if (isConnected) {
                        OutlinedButton(
                            onClick = { showDisconnectDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Disconnect Friend (Keeps Personal Data)")
                        }
                    }
                }

                if (!isConnected) {
                    HorizontalDivider()
                    Text(
                        text = "Have an invitation code or link from your friend?",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = joinCodeInput,
                            onValueChange = { joinCodeInput = it.uppercase().take(20) },
                            label = { Text("Enter Code or BHINDLA:CODE") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("friend_join_code_input")
                        )
                        Button(
                            onClick = {
                                if (joinCodeInput.isNotBlank()) {
                                    viewModel.joinSharedSpace(joinCodeInput)
                                    joinCodeInput = ""
                                }
                            },
                            modifier = Modifier.testTag("friend_join_accept_btn")
                        ) {
                            Text("Accept")
                        }
                    }
                }
            }
        }
    }

    if (showDisconnectDialog) {
        AlertDialog(
            onDismissRequest = { showDisconnectDialog = false },
            title = { Text("Disconnect from $friendName?") },
            text = {
                Text(
                    "Disconnecting stops sharing schedules and tasks between accounts. Your personal schedules, To-Do tasks, and goals will NOT be deleted, and you can reconnect anytime with a new code."
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.leaveSharedSpace()
                    showDisconnectDialog = false
                }) { Text("Disconnect") }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun CombinedStatusBadgesRow(
    myStatus: String,
    friendStatus: String,
    friendName: String,
    combinedStatus: CombinedCompletionStatus,
    modifier: Modifier = Modifier
) {
    val combinedColor = when (combinedStatus) {
        CombinedCompletionStatus.BOTH_COMPLETED -> Color(0xFF059669)
        CombinedCompletionStatus.ONE_COMPLETED -> Color(0xFF2563EB)
        CombinedCompletionStatus.ONE_SKIPPED -> Color(0xFFD97706)
        CombinedCompletionStatus.BOTH_PENDING -> MaterialTheme.colorScheme.outline
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusMicroChip(
                label = "You: ${formatStatusLabel(myStatus)}",
                isDone = myStatus == "COMPLETED",
                isSkipped = myStatus == "SKIPPED",
                modifier = Modifier.weight(1f)
            )
            StatusMicroChip(
                label = "${friendName.take(12)}: ${formatStatusLabel(friendStatus)}",
                isDone = friendStatus == "COMPLETED",
                isSkipped = friendStatus == "SKIPPED",
                modifier = Modifier.weight(1f)
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = combinedColor.copy(alpha = 0.14f)
        ) {
            Text(
                text = "Combined: ${combinedStatus.labelEn}",
                style = MaterialTheme.typography.labelSmall,
                color = combinedColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun StatusMicroChip(
    label: String,
    isDone: Boolean,
    isSkipped: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = when {
        isDone -> Color(0xFF059669).copy(alpha = 0.14f)
        isSkipped -> Color(0xFFD97706).copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        isDone -> Color(0xFF047857)
        isSkipped -> Color(0xFFB45309)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(10.dp), color = bg, modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun formatStatusLabel(raw: String): String = when (raw.uppercase()) {
    "COMPLETED" -> "Completed"
    "SKIPPED" -> "Skipped"
    "IN_PROGRESS" -> "In Progress"
    "MISSED" -> "Missed"
    else -> "Pending"
}

@Composable
fun PrivateHiddenNoteBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Read-only • Private notes hidden",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ThreeModeProgressDashboardSection(
    summary: ThreeModeProgressSummary,
    friendName: String,
    isFriendConnected: Boolean,
    onTapFriendName: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val emerald = Color(0xFF059669)
    val friendAccent = Color(0xFFE11D48)
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val fp = summary.friendProgress
    val cp = summary.commonProgress

    fun leadText(myVal: Int, frVal: Int): Pair<String, Color> {
        if (!isFriendConnected || fp == null) return "—" to neutral
        return when {
            myVal == 0 && frVal == 0 -> "—" to neutral
            myVal > frVal -> "You ↑" to emerald
            frVal > myVal -> "${friendName.take(7)} ↑" to friendAccent
            else -> "Tie =" to Color(0xFF0284C7)
        }
    }

    val tableRows = listOf(
        Triple("Overall Score", "${summary.myProgress.overallProgressPct}%", if (isFriendConnected && fp != null) "${fp.overallProgressPct}%" else "—") to
            leadText(summary.myProgress.overallProgressPct, fp?.overallProgressPct ?: 0),
        Triple("Today Schedule", "${summary.myProgress.todaySchedulesDone}/${summary.myProgress.todaySchedulesTotal}", if (isFriendConnected && fp != null) "${fp.todaySchedulesDone}/${fp.todaySchedulesTotal}" else "—") to
            leadText(summary.myProgress.todaySchedulesDone, fp?.todaySchedulesDone ?: 0),
        Triple("Today Tasks", "${summary.myProgress.todayTasksDone}/${summary.myProgress.todayTasksTotal}", if (isFriendConnected && fp != null) "${fp.todayTasksDone}/${fp.todayTasksTotal}" else "—") to
            leadText(summary.myProgress.todayTasksDone, fp?.todayTasksDone ?: 0),
        Triple("Weekly Goals", "${summary.myProgress.weeklyGoalsProgressPct}%", if (isFriendConnected && fp != null) "${fp.weeklyGoalsProgressPct}%" else "—") to
            leadText(summary.myProgress.weeklyGoalsProgressPct, fp?.weeklyGoalsProgressPct ?: 0),
        Triple("Monthly Goals", "${summary.myProgress.monthlyGoalsProgressPct}%", if (isFriendConnected && fp != null) "${fp.monthlyGoalsProgressPct}%" else "—") to
            leadText(summary.myProgress.monthlyGoalsProgressPct, fp?.monthlyGoalsProgressPct ?: 0),
        Triple("Common Done", "${cp.myCompletedCount}/${cp.totalSharedActivities}", if (isFriendConnected) "${cp.friendCompletedCount}/${cp.totalSharedActivities}" else "—") to
            leadText(cp.myCompletedCount, cp.friendCompletedCount)
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Planning Comparison Table & Friend View",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        // 1. Tappable Friend Name Entry (Tap name -> opens Friend's full separate activity details)
        if (isFriendConnected && fp != null && onTapFriendName != null) {
            Surface(
                onClick = onTapFriendName,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, friendAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().testTag("planning_tap_friend_name_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "👤 $friendName",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tap name to view everything $friendName did & didn't do →",
                            style = MaterialTheme.typography.labelSmall,
                            color = friendAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Surface(shape = RoundedCornerShape(50), color = friendAccent.copy(alpha = 0.14f)) {
                        Text(
                            text = "${fp.overallProgressPct}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = friendAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // 2. Clean Tabular Comparison Card (strictly separate columns!)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("planning_comparison_table_card")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Metric", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.30f))
                    Text("You", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(0.85f))
                    Text(
                        text = friendName.take(10),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isFriendConnected) friendAccent else neutral,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(0.95f)
                    )
                    Text("Lead", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.80f))
                }
                HorizontalDivider()
                tableRows.forEachIndexed { idx, (cols, lead) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(cols.first, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1.30f))
                        Text(cols.second, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.85f))
                        Text(cols.third, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.95f))
                        Text(
                            text = lead.first,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = lead.second,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.80f)
                        )
                    }
                    if (idx < tableRows.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    }
                }
            }
        }

        // 3. Common Progress Card (independent completion breakdown!)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().testTag("progress_common_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🤝 Common Progress", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${cp.totalSharedActivities} shared activities • ${cp.totalSharedGoals} shared goals",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${cp.overallSharedGoalProgressPct}%",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { cp.overallSharedGoalProgressPct / 100f },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${cp.bothCompleted}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = emerald)
                            Text("Both Done", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${cp.oneCompleted}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                            Text("One Done", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${cp.bothPending}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Both Pending", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
