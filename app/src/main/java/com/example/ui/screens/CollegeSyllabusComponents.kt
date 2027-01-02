package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SharedCompletionRecord
import com.example.data.model.SyllabusSubUnit
import com.example.data.model.SyllabusSubjectRecord
import com.example.data.model.SyllabusUnit
import com.example.ui.theme.BhindlaAmberAccent
import com.example.ui.theme.BhindlaMintAccent
import com.example.ui.theme.BhindlaPurple
import com.example.ui.theme.BhindlaRoseAccent
import com.example.ui.theme.BhindlaSkyAccent
import com.example.util.DateTimeUtils
import com.example.util.ParsedSyllabusDraft
import com.example.util.PlanningViewMode
import com.example.util.SyllabusAiParser
import com.example.util.SyllabusEngine
import com.example.util.SyllabusSubjectProgress
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel
import kotlinx.coroutines.launch

/**
 * Interactive College Syllabus & Exam Tracker section rendered inside GoalPlanningScreen Tab 4.
 * Supports:
 * - Photo / PDF upload -> AI digitalization into Subject -> Unit -> Sub-unit hierarchy
 * - Manual subject/unit/sub-unit creation & editing
 * - Tap-to-complete offline-first sub-unit checklist (saved in Room + synced to Firestore)
 * - My / Friend / Common 3-mode filtering with You % vs Friend % comparison
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollegeSyllabusHeaderAndActions(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    activeViewMode: PlanningViewMode,
    isHindi: Boolean,
    onOpenEditorForDrafts: (List<ParsedSyllabusDraft>) -> Unit,
    onOpenManualAdd: () -> Unit,
    onOpenFriendComparison: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isScanning by remember { mutableStateOf(false) }
    var scanStatusText by remember { mutableStateOf("") }
    var scanErrorText by remember { mutableStateOf<String?>(null) }

    val today = DateTimeUtils.todayDate()
    val myUid = viewModel.currentUserId
    val friendUid = uiState.friendUserId.orEmpty()
    val friendName = uiState.friendDisplayName

    val summary = remember(
        uiState.syllabusSubjects,
        uiState.sharedSyllabusSubjects,
        uiState.sharedCompletions,
        myUid,
        friendUid,
        today
    ) {
        SyllabusEngine.computeComparisonSummary(
            allOwnSubjects = uiState.syllabusSubjects,
            allSharedSubjects = uiState.sharedSyllabusSubjects,
            myUserId = myUid,
            friendUserId = friendUid,
            sharedCompletions = uiState.sharedCompletions,
            todayDate = today
        )
    }

    // Zero-permission Android Photo Picker (supports 1 or multiple syllabus pages at once!)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) {
            isScanning = true
            scanErrorText = null
            scanStatusText = if (isHindi) "सिलेबस फ़ोटो पढ़ा जा रहा है..." else "Scanning syllabus photo(s)..."
            scope.launch {
                val res = SyllabusAiParser.parseFromPhotoUris(context, uris) { msg ->
                    scanStatusText = msg
                }
                isScanning = false
                res.onSuccess { drafts ->
                    onOpenEditorForDrafts(drafts)
                }.onFailure { err ->
                    scanErrorText = err.localizedMessage
                        ?: if (isHindi) "फ़ोटो से सिलेबस स्कैन नहीं हो सका। कृपया साफ़ फ़ोटो चुनें।" else "Could not scan syllabus photo(s). Please try clearer images."
                }
            }
        }
    }

    // Zero-permission SAF PDF picker
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isScanning = true
            scanErrorText = null
            scanStatusText = if (isHindi) "सिलेबस PDF पढ़ा जा रहा है..." else "Scanning syllabus PDF..."
            scope.launch {
                val res = SyllabusAiParser.parseFromPdfUri(context, uri) { msg ->
                    scanStatusText = msg
                }
                isScanning = false
                res.onSuccess { drafts ->
                    onOpenEditorForDrafts(drafts)
                }.onFailure { err ->
                    scanErrorText = err.localizedMessage
                        ?: if (isHindi) "PDF से सिलेबस स्कैन नहीं हो सका।" else "Could not scan syllabus PDF."
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Summary + Side-by-Side Comparison Strip
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth().testTag("syllabus_summary_card")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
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
                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = if (isHindi) "कॉलेज सिलेबस व परीक्षा ट्रैकर" else "College Syllabus & Exam Tracker",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (isHindi) "ऑफ़लाइन तैयार • सब्जेक्ट → यूनिट → सब-यूनिट" else "Offline-ready • Subject → Unit → Sub-unit",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (uiState.isOnline) BhindlaMintAccent.copy(alpha = 0.16f) else BhindlaAmberAccent.copy(alpha = 0.18f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!uiState.isOnline) {
                                Icon(Icons.Default.CloudOff, contentDescription = null, modifier = Modifier.size(12.dp), tint = BhindlaAmberAccent)
                            }
                            Text(
                                text = if (!uiState.isOnline) {
                                    if (isHindi) "ऑफ़लाइन सेव" else "Offline Mode"
                                } else if (uiState.pendingSyncCount > 0) {
                                    "Syncing (${uiState.pendingSyncCount})"
                                } else {
                                    if (isHindi) "ऑफ़लाइन तैयार" else "Offline Ready"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.isOnline) BhindlaMintAccent else BhindlaAmberAccent
                            )
                        }
                    }
                }

                // You % vs Friend % comparison row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (isHindi) "आपका सिलेबस" else "You",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${summary.myOverallPercent}%",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${summary.myCompletedTopics}/${summary.myTotalTopics} topics • ${summary.totalSubjectsForMe} subj",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        onClick = { if (uiState.isFriendConnected) onOpenFriendComparison() },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, BhindlaRoseAccent.copy(alpha = 0.3f)),
                        modifier = Modifier.weight(1f).testTag("syllabus_friend_compare_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (uiState.isFriendConnected) friendName.take(14) else (if (isHindi) "दोस्त" else "Friend"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = BhindlaRoseAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (uiState.isFriendConnected) "${summary.friendOverallPercent}%" else "—",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = BhindlaRoseAccent
                            )
                            Text(
                                text = if (uiState.isFriendConnected) {
                                    "${summary.friendCompletedTopics}/${summary.friendTotalTopics} topics • Tap ↗"
                                } else {
                                    if (isHindi) "कनेक्ट नहीं" else "Not connected"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (summary.nearestExamDays != null && !summary.nearestExamSubject.isNullOrBlank()) {
                    val urgent = summary.nearestExamDays <= 7
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = (if (urgent) BhindlaRoseAccent else BhindlaPurple).copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = null,
                                tint = if (urgent) BhindlaRoseAccent else BhindlaPurple,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isHindi) {
                                    "अगली परीक्षा: ${summary.nearestExamSubject} (${SyllabusEngine.formatExamCountdownLabel(summary.nearestExamDays, true)})"
                                } else {
                                    "Next Exam: ${summary.nearestExamSubject} (${SyllabusEngine.formatExamCountdownLabel(summary.nearestExamDays, false)})"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (urgent) BhindlaRoseAccent else BhindlaPurple,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // AI Digitalizer Card: Upload Syllabus Photo / PDF or Add Manually (hidden in Friend read-only mode)
        if (activeViewMode != PlanningViewMode.FRIEND) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, BhindlaPurple.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth().testTag("syllabus_scanner_card")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BhindlaPurple, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = if (isHindi) "फ़ोटो या PDF से डिजिटल सिलेबस बनाएं" else "Scan Syllabus Photo or PDF",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isHindi) {
                                    "एक बार अपलोड करें → सब्जेक्ट, यूनिट और सब-यूनिट में बंट जाएगा और ऑफ़लाइन भी चलेगा"
                                } else {
                                    "Upload once → auto-splits into Subject → Unit → Sub-unit checklist saved offline"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isScanning) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BhindlaPurple.copy(alpha = 0.10f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp, color = BhindlaPurple)
                                Text(
                                    text = scanStatusText.ifBlank { "Scanning..." },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BhindlaPurple
                                )
                            }
                        }
                    }

                    if (!scanErrorText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = scanErrorText.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !isScanning,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BhindlaPurple),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("syllabus_scan_photo_btn")
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (isHindi) "फ़ोटो स्कैन" else "Scan Photo", maxLines = 1, fontSize = 12.sp)
                        }
                        Button(
                            enabled = !isScanning,
                            onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                            colors = ButtonDefaults.buttonColors(containerColor = BhindlaSkyAccent),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("syllabus_scan_pdf_btn")
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (isHindi) "PDF अपलोड" else "Upload PDF", maxLines = 1, fontSize = 12.sp)
                        }
                    }
                    OutlinedButton(
                        enabled = !isScanning,
                        onClick = onOpenManualAdd,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("syllabus_add_manual_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (activeViewMode == PlanningViewMode.COMMON) {
                                if (isHindi) "नया कॉमन सब्जेक्ट मैन्युअली जोड़ें" else "Add Common Subject Manually"
                            } else {
                                if (isHindi) "नया सब्जेक्ट मैन्युअली जोड़ें" else "Add Subject Manually"
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SyllabusSubjectCard(
    progress: SyllabusSubjectProgress,
    myUserId: String,
    friendUserId: String,
    friendName: String,
    isFriendConnected: Boolean,
    activeViewMode: PlanningViewMode,
    sharedCompletions: List<SharedCompletionRecord>,
    isHindi: Boolean,
    onToggleSubUnit: (unitId: String, subUnitId: String, subUnitTitle: String) -> Unit,
    onEditSubject: () -> Unit,
    onDeleteSubject: () -> Unit
) {
    val subject = progress.subject
    val isReadOnly = activeViewMode == PlanningViewMode.FRIEND
    val isCommon = subject.planningScope == "COMMON"
    val viewingUid = if (isReadOnly) friendUserId else myUserId
    val shownPct = if (isReadOnly) progress.friendPercent else progress.myPercent
    val shownDone = if (isReadOnly) progress.friendCompletedCount else progress.myCompletedCount

    var expandedSubject by remember(subject.id) { mutableStateOf(false) }
    val expandedUnits = remember(subject.id) { mutableStateMapOf<String, Boolean>() }

    val countdownText = SyllabusEngine.formatExamCountdownLabel(progress.daysUntilExam, isHindi)
    val countdownColor = when {
        progress.daysUntilExam == null -> MaterialTheme.colorScheme.onSurfaceVariant
        progress.daysUntilExam < 0 -> MaterialTheme.colorScheme.onSurfaceVariant
        progress.daysUntilExam <= 7 -> BhindlaRoseAccent
        progress.daysUntilExam <= 20 -> BhindlaAmberAccent
        else -> BhindlaMintAccent
    }
    val barColor = when {
        shownPct >= 80 -> BhindlaMintAccent
        shownPct >= 40 -> MaterialTheme.colorScheme.primary
        else -> BhindlaAmberAccent
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isCommon) BhindlaPurple.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("syllabus_subject_card_${subject.id}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row (click to expand/collapse units)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { expandedSubject = !expandedSubject }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = subject.subjectName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (subject.paperCode.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = subject.paperCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = countdownColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "📅 $countdownText" + if (subject.examDate.isNotBlank()) " (${subject.examDate})" else "",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = countdownColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (isCommon) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = BhindlaPurple.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "🤝 Common",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BhindlaPurple,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        } else if (subject.privateOnly) {
                            Text(
                                text = "🔒",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$shownPct%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = barColor
                    )
                    Icon(
                        imageVector = if (expandedSubject) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expandedSubject) "Collapse units" else "Expand units",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Subject Progress Bar + Topics count
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { shownPct / 100f },
                    color = barColor,
                    trackColor = barColor.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${progress.units.size} ${if (isHindi) "यूनिट" else "Units"} • $shownDone/${progress.totalSubUnits} ${if (isHindi) "टॉपिक पूर्ण" else "topics done"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val srcLabel = when (subject.sourceType) {
                        "PHOTO" -> "📷 Photo"
                        "PDF" -> "📄 PDF"
                        else -> "✏️ Manual"
                    }
                    Text(
                        text = srcLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Side-by-side You % vs Friend % bar on Common subjects
            if (isCommon && isFriendConnected) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${if (isHindi) "आप" else "You"}: ${progress.myPercent}% (${progress.myCompletedCount}/${progress.totalSubUnits})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${friendName.take(10)}: ${progress.friendPercent}% (${progress.friendCompletedCount}/${progress.totalSubUnits})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = BhindlaRoseAccent
                        )
                    }
                }
            }

            // Expandable Unit -> Sub-unit digital checklist
            AnimatedVisibility(visible = expandedSubject) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider()
                    if (progress.units.isEmpty()) {
                        Text(
                            text = if (isHindi) "अभी कोई यूनिट नहीं जोड़ी गई — एडिट करके जोड़ें।" else "No units yet — tap Edit to add units & sub-units.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        progress.units.forEachIndexed { uIdx, unit ->
                            val uProg = SyllabusEngine.computeUnitProgress(
                                subject = subject,
                                unit = unit,
                                viewingUserId = viewingUid,
                                sharedCompletions = sharedCompletions
                            )
                            val unitExpanded = expandedUnits[unit.id] ?: (uIdx == 0)

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { expandedUnits[unit.id] = !unitExpanded },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = unit.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${uProg.completed}/${uProg.total} (${uProg.percent}%)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (uProg.percent == 100) BhindlaMintAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = if (unitExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = "Toggle unit",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    LinearProgressIndicator(
                                        progress = { uProg.percent / 100f },
                                        color = if (uProg.percent == 100) BhindlaMintAccent else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50))
                                    )

                                    AnimatedVisibility(visible = unitExpanded) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            unit.subUnits.forEach { sub ->
                                                val isDone = if (isCommon) {
                                                    SyllabusEngine.isSubUnitCompletedForUser(subject, sub, viewingUid, sharedCompletions)
                                                } else {
                                                    sub.completed
                                                }
                                                val friendAlsoDone = isCommon && !isReadOnly && isFriendConnected &&
                                                    SyllabusEngine.isSubUnitCompletedForUser(subject, sub, friendUserId, sharedCompletions)

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            if (isDone) BhindlaMintAccent.copy(alpha = 0.10f)
                                                            else Color.Transparent
                                                        )
                                                        .clickable(enabled = !isReadOnly) {
                                                            onToggleSubUnit(unit.id, sub.id, sub.title)
                                                        }
                                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                                        .testTag("syllabus_subunit_${subject.id}_${sub.id}"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                        contentDescription = if (isDone) "Completed" else "Pending",
                                                        tint = if (isDone) BhindlaMintAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                    Text(
                                                        text = sub.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                                        color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (friendAlsoDone) {
                                                        Surface(
                                                            shape = RoundedCornerShape(50),
                                                            color = BhindlaRoseAccent.copy(alpha = 0.14f)
                                                        ) {
                                                            Text(
                                                                text = "${friendName.take(6)} ✓",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = BhindlaRoseAccent,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Action bar (Edit / Delete)
                    if (!isReadOnly) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onEditSubject,
                                modifier = Modifier.testTag("syllabus_edit_btn_${subject.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isHindi) "एडिट / यूनिट जोड़ें" else "Edit Units")
                            }
                            if (subject.userId == myUserId) {
                                TextButton(
                                    onClick = onDeleteSubject,
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.testTag("syllabus_delete_btn_${subject.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isHindi) "हटाएं" else "Delete")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Editable dialog for BOTH manually creating/editing a Subject AND reviewing an AI-scanned Photo/PDF syllabus
 * before saving offline to Room & syncing to Firestore.
 */
@Composable
fun SyllabusSubjectEditorDialog(
    existingSubject: SyllabusSubjectRecord?,
    scannedDraft: ParsedSyllabusDraft?,
    defaultScope: String,
    isFriendConnected: Boolean,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        subjectName: String,
        paperCode: String,
        examDate: String,
        units: List<SyllabusUnit>,
        sourceType: String,
        planningScope: String,
        privateOnly: Boolean
    ) -> Unit
) {
    val initialUnits = remember(existingSubject, scannedDraft) {
        when {
            scannedDraft != null -> scannedDraft.units
            existingSubject != null -> SyllabusEngine.decodeUnits(existingSubject.unitsJson)
            else -> listOf(
                SyllabusUnit(
                    id = "u1",
                    title = "Unit 1",
                    subUnits = listOf(SyllabusSubUnit(id = "u1_s1", title = "", completed = false))
                )
            )
        }
    }

    var subjectName by remember {
        mutableStateOf(scannedDraft?.subjectName ?: existingSubject?.subjectName.orEmpty())
    }
    var paperCode by remember {
        mutableStateOf(scannedDraft?.paperCode ?: existingSubject?.paperCode.orEmpty())
    }
    var examDate by remember {
        mutableStateOf(existingSubject?.examDate.orEmpty())
    }
    var planningScope by remember {
        mutableStateOf(existingSubject?.planningScope ?: defaultScope)
    }
    var privateOnly by remember {
        mutableStateOf(existingSubject?.privateOnly ?: false)
    }
    var units by remember { mutableStateOf(initialUnits) }

    val sourceType = scannedDraft?.sourceType ?: existingSubject?.sourceType ?: "MANUAL"
    val dateValid = examDate.isBlank() || Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(examDate.trim())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    scannedDraft != null -> if (isHindi) "स्कैन सिलेबस जांचें व सेव करें ✨" else "Review Scanned Syllabus ✨"
                    existingSubject != null -> if (isHindi) "सिलेबस एडिट करें" else "Edit College Syllabus"
                    else -> if (isHindi) "नया कॉलेज सब्जेक्ट जोड़ें" else "Add College Subject"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = subjectName,
                    onValueChange = { if (it.length <= 120) subjectName = it },
                    label = { Text(if (isHindi) "सब्जेक्ट / पेपर का नाम *" else "Subject / Paper Name *") },
                    placeholder = { Text("e.g., Data Structures / Physics Paper 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("syllabus_editor_name_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = paperCode,
                        onValueChange = { if (it.length <= 40) paperCode = it },
                        label = { Text(if (isHindi) "पेपर कोड" else "Paper Code") },
                        placeholder = { Text("CS-301") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = examDate,
                        onValueChange = { if (it.length <= 10) examDate = it },
                        label = { Text(if (isHindi) "परीक्षा तिथि" else "Exam Date") },
                        placeholder = { Text("YYYY-MM-DD") },
                        isError = !dateValid,
                        singleLine = true,
                        modifier = Modifier.weight(1.1f).testTag("syllabus_editor_exam_date_input")
                    )
                }

                // Scope selector (Personal vs Common) on creation
                if (existingSubject == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = planningScope == "PERSONAL",
                            onClick = { planningScope = "PERSONAL" },
                            label = { Text(if (isHindi) "👤 मेरा" else "👤 Personal") }
                        )
                        FilterChip(
                            selected = planningScope == "COMMON",
                            enabled = isFriendConnected,
                            onClick = {
                                planningScope = "COMMON"
                                privateOnly = false
                            },
                            label = { Text(if (isHindi) "🤝 कॉमन (दोनों)" else "🤝 Common (Both)") }
                        )
                    }
                }

                if (planningScope == "PERSONAL") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "केवल प्राइवेट रखें" else "Keep Private Only",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Switch(checked = privateOnly, onCheckedChange = { privateOnly = it })
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi) "यूनिट और सब-यूनिट (${units.size})" else "Units & Sub-units (${units.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = {
                            val nextIdx = units.size + 1
                            val newUid = "u${System.currentTimeMillis() % 10000}_$nextIdx"
                            units = units + SyllabusUnit(
                                id = newUid,
                                title = "Unit $nextIdx",
                                subUnits = listOf(SyllabusSubUnit(id = "${newUid}_s1", title = "", completed = false))
                            )
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(if (isHindi) "यूनिट" else "Add Unit")
                    }
                }

                units.forEachIndexed { uIdx, unit ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                OutlinedTextField(
                                    value = unit.title,
                                    onValueChange = { newTitle ->
                                        units = units.toMutableList().apply {
                                            this[uIdx] = unit.copy(title = newTitle.take(140))
                                        }
                                    },
                                    label = { Text("Unit ${uIdx + 1}") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (units.size > 1) {
                                    IconButton(
                                        onClick = {
                                            units = units.filterIndexed { idx, _ -> idx != uIdx }
                                        }
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove unit", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }

                            unit.subUnits.forEachIndexed { sIdx, sub ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = sub.title,
                                        onValueChange = { newSub ->
                                            val updatedSubs = unit.subUnits.toMutableList().apply {
                                                this[sIdx] = sub.copy(title = newSub.take(180))
                                            }
                                            units = units.toMutableList().apply {
                                                this[uIdx] = unit.copy(subUnits = updatedSubs)
                                            }
                                        },
                                        placeholder = { Text(if (isHindi) "सब-यूनिट / टॉपिक ${sIdx + 1}" else "Sub-unit / Topic ${sIdx + 1}") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (unit.subUnits.size > 1) {
                                        IconButton(
                                            onClick = {
                                                val updatedSubs = unit.subUnits.filterIndexed { idx, _ -> idx != sIdx }
                                                units = units.toMutableList().apply {
                                                    this[uIdx] = unit.copy(subUnits = updatedSubs)
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Remove topic", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }

                            TextButton(
                                onClick = {
                                    val newSid = "${unit.id}_s${unit.subUnits.size + 1}_${System.currentTimeMillis() % 1000}"
                                    val updatedSubs = unit.subUnits + SyllabusSubUnit(id = newSid, title = "", completed = false)
                                    units = units.toMutableList().apply {
                                        this[uIdx] = unit.copy(subUnits = updatedSubs)
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isHindi) "सब-यूनिट जोड़ें" else "Add Sub-unit", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = subjectName.isNotBlank() && dateValid,
                onClick = {
                    val cleanedUnits = units.mapIndexedNotNull { uIdx, u ->
                        val cleanedSubs = u.subUnits
                            .filter { it.title.isNotBlank() }
                            .mapIndexed { sIdx, s ->
                                s.copy(
                                    id = s.id.ifBlank { "${u.id.ifBlank { "u${uIdx + 1}" }}_s${sIdx + 1}" },
                                    title = s.title.trim()
                                )
                            }
                        if (u.title.isBlank() && cleanedSubs.isEmpty()) null
                        else u.copy(
                            id = u.id.ifBlank { "u${uIdx + 1}" },
                            title = u.title.trim().ifBlank { "Unit ${uIdx + 1}" },
                            subUnits = cleanedSubs.ifEmpty {
                                listOf(SyllabusSubUnit(id = "${u.id.ifBlank { "u${uIdx + 1}" }}_s1", title = u.title.trim().ifBlank { "Topic 1" }))
                            }
                        )
                    }
                    onSave(
                        existingSubject?.id,
                        subjectName.trim(),
                        paperCode.trim(),
                        examDate.trim(),
                        cleanedUnits,
                        sourceType,
                        planningScope,
                        privateOnly
                    )
                },
                modifier = Modifier.testTag("syllabus_editor_save_btn")
            ) {
                Text(if (isHindi) "ऑफ़लाइन सेव व सिंक करें" else "Save Offline & Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}

/**
 * Multi-subject review & import dialog shown whenever a scanned PDF or multi-page Photo batch
 * detects 2 or more distinct college subjects. Lets users toggle selection, expand units/topics,
 * edit/rename any subject & its units, remove unwanted subjects, add a subject, and import all
 * selected subjects as individual editable syllabus cards (identical to manual entries).
 */
@Composable
fun SyllabusMultiImportDialog(
    drafts: List<ParsedSyllabusDraft>,
    defaultScope: String,
    isFriendConnected: Boolean,
    isHindi: Boolean,
    onEditDraft: (Int) -> Unit,
    onRemoveDraft: (Int) -> Unit,
    onAddDraft: () -> Unit,
    onDismiss: () -> Unit,
    onImportSelected: (selected: List<ParsedSyllabusDraft>, planningScope: String, privateOnly: Boolean) -> Unit
) {
    val selectedFlags = remember(drafts.size) {
        mutableStateMapOf<Int, Boolean>().apply {
            drafts.indices.forEach { put(it, true) }
        }
    }
    val expandedFlags = remember { mutableStateMapOf<Int, Boolean>() }
    var planningScope by remember { mutableStateOf(defaultScope) }
    var privateOnly by remember { mutableStateOf(false) }

    val selectedCount = drafts.indices.count { selectedFlags[it] ?: true }
    val totalUnits = drafts.sumOf { it.units.size }
    val totalTopics = drafts.sumOf { d -> d.units.sumOf { it.subUnits.size } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isHindi) "${drafts.size} अलग-अलग सब्जेक्ट मिले ✨" else "${drafts.size} Subjects Detected ✨",
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (isHindi) {
                        "$totalUnits यूनिट • $totalTopics टॉपिक — इम्पोर्ट से पहले एडिट/हटाएँ"
                    } else {
                        "$totalUnits units • $totalTopics topics — review, edit or remove before saving"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Scope selector + Select All toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = planningScope == "PERSONAL",
                            onClick = { planningScope = "PERSONAL" },
                            label = { Text(if (isHindi) "👤 मेरा" else "👤 My") }
                        )
                        FilterChip(
                            selected = planningScope == "COMMON",
                            enabled = isFriendConnected,
                            onClick = {
                                planningScope = "COMMON"
                                privateOnly = false
                            },
                            label = { Text(if (isHindi) "🤝 कॉमन" else "🤝 Common") }
                        )
                    }
                    TextButton(
                        onClick = {
                            val nextVal = selectedCount < drafts.size
                            drafts.indices.forEach { selectedFlags[it] = nextVal }
                        }
                    ) {
                        Text(
                            text = if (selectedCount < drafts.size) {
                                if (isHindi) "सब चुनें" else "Select All"
                            } else {
                                if (isHindi) "सब हटाएं" else "Clear All"
                            },
                            fontSize = 12.sp
                        )
                    }
                }

                if (planningScope == "PERSONAL") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "केवल प्राइवेट रखें" else "Keep Private Only",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Switch(checked = privateOnly, onCheckedChange = { privateOnly = it })
                    }
                }

                HorizontalDivider()

                drafts.forEachIndexed { idx, draft ->
                    val isChecked = selectedFlags[idx] ?: true
                    val isExpanded = expandedFlags[idx] ?: false
                    val topicCount = draft.units.sumOf { it.subUnits.size }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isChecked) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isChecked) BhindlaPurple.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("multi_import_subject_$idx")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { selectedFlags[idx] = it }
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { expandedFlags[idx] = !isExpanded }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = draft.subjectName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            if (draft.paperCode.isNotBlank()) append("${draft.paperCode} • ")
                                            append("${draft.units.size} ${if (isHindi) "यूनिट" else "Units"} • $topicCount ${if (isHindi) "टॉपिक" else "topics"}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onEditDraft(idx) },
                                    modifier = Modifier.testTag("multi_import_edit_$idx")
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Edit subject",
                                        tint = BhindlaPurple,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveDraft(idx) },
                                    modifier = Modifier.testTag("multi_import_remove_$idx")
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Remove subject",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 8.dp, bottom = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    draft.units.forEach { u ->
                                        Text(
                                            text = "• ${u.title} (${u.subUnits.size})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (u.subUnits.isNotEmpty()) {
                                            Text(
                                                text = u.subUnits.joinToString(", ") { it.title },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(start = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onAddDraft,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isHindi) "एक और सब्जेक्ट जोड़ें" else "Add Another Subject")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedCount > 0,
                onClick = {
                    val chosen = drafts.filterIndexed { idx, _ -> selectedFlags[idx] ?: true }
                    onImportSelected(chosen, planningScope, privateOnly)
                },
                modifier = Modifier.testTag("multi_import_confirm_btn")
            ) {
                Text(
                    if (isHindi) "$selectedCount सब्जेक्ट सेव करें"
                    else "Import Selected ($selectedCount)"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}

