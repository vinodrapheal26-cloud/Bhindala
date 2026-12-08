package com.example.ui.screens

import android.content.Context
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NutritionDatabase
import com.example.data.model.PeriodRecord
import com.example.data.repository.BhindlaRepository
import com.example.ui.components.BhindlaMoodBackdrop
import com.example.ui.components.BhindlaSegmentedTabs
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.EstimatedDayYellow
import com.example.ui.theme.EstimatedDayYellowBorder
import com.example.ui.theme.EstimatedDayYellowSoft
import com.example.ui.theme.LightInk
import com.example.ui.theme.LocalBhindlaMoodColors
import com.example.ui.theme.OvulationDayPink
import com.example.ui.theme.OvulationPeakPink
import com.example.ui.theme.PeriodDayRed
import com.example.ui.theme.PeriodDayRedSoft
import com.example.util.DateTimeUtils
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private const val PREF_PERIOD_PREDICTION = "bhindla_period_predictions"

private fun loadSavedPredictionStart(context: Context, userId: String): String? {
    val prefs = context.getSharedPreferences(PREF_PERIOD_PREDICTION, Context.MODE_PRIVATE)
    return prefs.getString("custom_next_start_$userId", null)?.takeIf {
        it.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))
    }
}

private fun savePredictionStart(context: Context, userId: String, date: String?) {
    val prefs = context.getSharedPreferences(PREF_PERIOD_PREDICTION, Context.MODE_PRIVATE)
    prefs.edit().apply {
        if (date.isNullOrBlank()) remove("custom_next_start_$userId")
        else putString("custom_next_start_$userId", date)
    }.apply()
}

private fun formatPrettyDate(isoDate: String?): String {
    if (isoDate.isNullOrBlank()) return "Not logged yet"
    return runCatching {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val d = inFmt.parse(isoDate)
        if (d != null) outFmt.format(d) else isoDate
    }.getOrDefault(isoDate)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodTrackerScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val moodColors = LocalBhindlaMoodColors.current
    val today = DateTimeUtils.todayDate()
    val twoYearsAgo = remember { DateTimeUtils.daysAgoDate(730) }

    // Top 3 tabs matching Screen 3: Calendar | History | Settings
    var activeTab by remember { mutableIntStateOf(0) }
    // History filter toggle matching Screen 4: Last 2 Years | All History
    var historyRangeTab by remember { mutableIntStateOf(0) }

    // Calendar month navigation state
    val nowCal = remember { Calendar.getInstance() }
    var displayedYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var displayedMonth by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH)) }
    var selectedDate by remember { mutableStateOf(today) }

    // Dialog states
    var showEditor by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<PeriodRecord?>(null) }
    var prefillStartDate by remember { mutableStateOf<String?>(null) }
    var prefillEndDate by remember { mutableStateOf<String?>(null) }
    var showShareConsentDialog by remember { mutableStateOf(false) }
    var showEditEstimateDialog by remember { mutableStateOf(false) }
    var pendingConfirmOverwrite by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingOverwriteMessage by remember { mutableStateOf("") }

    var customEstimatedStart by remember(viewModel.currentUserId) {
        mutableStateOf(loadSavedPredictionStart(context, viewModel.currentUserId))
    }

    val allRecords = remember(uiState.periods) {
        uiState.periods.sortedByDescending { it.startDate }
    }
    val twoYearHistory = remember(allRecords, twoYearsAgo) {
        allRecords.filter { it.startDate >= twoYearsAgo }
    }

    val computedGaps = remember(allRecords) {
        val asc = allRecords.sortedBy { it.startDate }
        buildList {
            for (i in 1 until asc.size) {
                val gap = DateTimeUtils.daysBetween(asc[i - 1].startDate, asc[i].startDate).toInt()
                if (gap in 15..65) add(gap)
            }
        }
    }
    val avgCycle = remember(computedGaps, allRecords) {
        when {
            computedGaps.isNotEmpty() -> computedGaps.average().toInt().coerceIn(18, 60)
            allRecords.isNotEmpty() -> allRecords.map { it.cycleLengthDays }.average().toInt().coerceIn(18, 60)
            else -> 28
        }
    }
    val avgDuration = remember(allRecords) {
        if (allRecords.isNotEmpty()) allRecords.map { it.durationDays }.average().toInt().coerceIn(1, 14)
        else 5
    }
    val latestRecord = allRecords.firstOrNull()
    val autoEstimatedStart = latestRecord?.let { DateTimeUtils.addDays(it.startDate, avgCycle) }
    val activeEstimatedStart = customEstimatedStart ?: autoEstimatedStart
    val isManuallyEditedPrediction = customEstimatedStart != null
    val sharePeriodEnabled = uiState.profile?.sharePeriod == true

    val recordedDateMap = remember(allRecords) {
        buildMap {
            allRecords.forEach { rec ->
                val len = if (rec.endDate.isNotBlank() && rec.endDate >= rec.startDate) {
                    (DateTimeUtils.daysBetween(rec.startDate, rec.endDate).toInt() + 1).coerceIn(1, 20)
                } else {
                    rec.durationDays.toInt().coerceIn(1, 15)
                }
                for (i in 0 until len) {
                    put(DateTimeUtils.addDays(rec.startDate, i), rec)
                }
            }
        }
    }

    val predictedDatesSet = remember(activeEstimatedStart, avgCycle, avgDuration, recordedDateMap) {
        buildSet {
            if (activeEstimatedStart != null) {
                for (cycleIdx in 0 until 3) {
                    val cycleStart = DateTimeUtils.addDays(activeEstimatedStart, cycleIdx * avgCycle)
                    for (dayOffset in 0 until avgDuration) {
                        val dateKey = DateTimeUtils.addDays(cycleStart, dayOffset)
                        if (dateKey !in recordedDateMap) add(dateKey)
                    }
                }
            }
        }
    }

    // Approximate ovulation days (ovulation day = 14 days prior to estimated period, plus fertile window -2..+1) across predicted cycles
    val ovulationPeakDatesSet = remember(activeEstimatedStart, avgCycle, recordedDateMap, predictedDatesSet) {
        buildSet {
            if (activeEstimatedStart != null) {
                for (cycleIdx in 0 until 3) {
                    val cycleStart = DateTimeUtils.addDays(activeEstimatedStart, cycleIdx * avgCycle)
                    val ovPeak = DateTimeUtils.addDays(cycleStart, -14)
                    if (ovPeak !in recordedDateMap && ovPeak !in predictedDatesSet) add(ovPeak)
                }
            }
        }
    }
    val ovulationDatesSet = remember(activeEstimatedStart, avgCycle, recordedDateMap, predictedDatesSet) {
        buildSet {
            if (activeEstimatedStart != null) {
                for (cycleIdx in 0 until 3) {
                    val cycleStart = DateTimeUtils.addDays(activeEstimatedStart, cycleIdx * avgCycle)
                    val ovPeak = DateTimeUtils.addDays(cycleStart, -14)
                    for (offset in -2..1) {
                        val dateKey = DateTimeUtils.addDays(ovPeak, offset)
                        if (dateKey !in recordedDateMap && dateKey !in predictedDatesSet) add(dateKey)
                    }
                }
            }
        }
    }

    fun updateManualPrediction(newDate: String?) {
        customEstimatedStart = newDate
        savePredictionStart(context, viewModel.currentUserId, newDate)
    }

    fun shiftPredictionDays(delta: Int) {
        val base = activeEstimatedStart ?: today
        updateManualPrediction(DateTimeUtils.addDays(base, delta))
    }

    val tappedRecord = recordedDateMap[selectedDate]
    val tappedIsPredicted = selectedDate in predictedDatesSet
    val tappedIsOvulation = selectedDate in ovulationDatesSet
    val tappedIsOvulationPeak = selectedDate in ovulationPeakDatesSet

    BhindlaMoodBackdrop(showBottomLeaves = true) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BhindlaTopBar(
                    title = if (activeTab == 1) "MD History" else strings.periodTracker,
                    onBack = onBack,
                    actions = {
                        IconButton(
                            onClick = {
                                editingRecord = null
                                prefillStartDate = selectedDate
                                prefillEndDate = DateTimeUtils.addDays(selectedDate, (avgDuration - 1).coerceAtLeast(1))
                                showEditor = true
                            },
                            modifier = Modifier.testTag("period_add_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Log Period",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Top 3-Tab Pill Switcher (Calendar | History | Settings) matching Screen 3
                BhindlaSegmentedTabs(
                    tabs = listOf("Calendar", "History", "Settings"),
                    selectedIndex = activeTab,
                    onSelect = { activeTab = it },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    testTagPrefix = "period_tab"
                )

                when (activeTab) {
                    // TAB 0: CALENDAR (Screen 3)
                    0 -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                InteractivePeriodCalendarCard(
                                    year = displayedYear,
                                    monthZeroBased = displayedMonth,
                                    selectedDate = selectedDate,
                                    recordedDates = recordedDateMap.keys,
                                    predictedDates = predictedDatesSet,
                                    ovulationDates = ovulationDatesSet,
                                    ovulationPeakDates = ovulationPeakDatesSet,
                                    nextEstimatedStart = activeEstimatedStart,
                                    onPreviousMonth = {
                                        val c = Calendar.getInstance().apply {
                                            set(Calendar.YEAR, displayedYear)
                                            set(Calendar.MONTH, displayedMonth)
                                            set(Calendar.DAY_OF_MONTH, 1)
                                            add(Calendar.MONTH, -1)
                                        }
                                        displayedYear = c.get(Calendar.YEAR)
                                        displayedMonth = c.get(Calendar.MONTH)
                                    },
                                    onNextMonth = {
                                        val c = Calendar.getInstance().apply {
                                            set(Calendar.YEAR, displayedYear)
                                            set(Calendar.MONTH, displayedMonth)
                                            set(Calendar.DAY_OF_MONTH, 1)
                                            add(Calendar.MONTH, 1)
                                        }
                                        displayedYear = c.get(Calendar.YEAR)
                                        displayedMonth = c.get(Calendar.MONTH)
                                    },
                                    onJumpToday = {
                                        val c = Calendar.getInstance()
                                        displayedYear = c.get(Calendar.YEAR)
                                        displayedMonth = c.get(Calendar.MONTH)
                                        selectedDate = today
                                    },
                                    onDateSelected = { selectedDate = it }
                                )
                            }

                            // Selected Date Quick Actions Strip
                            item {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = moodColors.cardGlass,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Selected: ${formatPrettyDate(selectedDate)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = when {
                                                tappedRecord != null -> "Recorded actual period (${formatPrettyDate(tappedRecord.startDate)} – ${formatPrettyDate(tappedRecord.endDate.ifBlank { null })})"
                                                tappedIsOvulationPeak -> "Estimated peak ovulation day (estimate only)"
                                                tappedIsOvulation -> "Estimated ovulation window day (estimate only)"
                                                tappedIsPredicted -> "Estimated future period date (not yet recorded)"
                                                else -> "Tap a button below to log start, end, or shift estimate."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (tappedRecord != null) {
                                                Button(
                                                    onClick = {
                                                        editingRecord = tappedRecord
                                                        prefillStartDate = null
                                                        prefillEndDate = null
                                                        showEditor = true
                                                    },
                                                    shape = RoundedCornerShape(50),
                                                    modifier = Modifier.testTag("period_edit_selected_btn")
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Edit Recorded Period")
                                                }
                                            } else {
                                                Button(
                                                    onClick = {
                                                        editingRecord = null
                                                        prefillStartDate = selectedDate
                                                        prefillEndDate = DateTimeUtils.addDays(selectedDate, (avgDuration - 1).coerceAtLeast(1))
                                                        showEditor = true
                                                    },
                                                    shape = RoundedCornerShape(50),
                                                    modifier = Modifier.testTag("period_set_start_btn")
                                                ) {
                                                    Text(if (tappedIsPredicted) "Confirm Actual Start" else "Log Start Date")
                                                }
                                            }
                                            if (latestRecord != null && selectedDate >= latestRecord.startDate &&
                                                DateTimeUtils.daysBetween(latestRecord.startDate, selectedDate) in 0L..14L
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        pendingOverwriteMessage = "Update end date of period starting ${latestRecord.startDate} to $selectedDate?"
                                                        pendingConfirmOverwrite = {
                                                            viewModel.savePeriod(
                                                                existingId = latestRecord.id,
                                                                startDate = latestRecord.startDate,
                                                                endDate = selectedDate,
                                                                cycleLengthDays = latestRecord.cycleLengthDays,
                                                                symptoms = latestRecord.symptoms,
                                                                notes = latestRecord.notes
                                                            )
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(50),
                                                    modifier = Modifier.testTag("period_set_end_btn")
                                                ) {
                                                    Text("Set End Date")
                                                }
                                            }
                                            if (selectedDate > today && tappedRecord == null) {
                                                OutlinedButton(
                                                    onClick = { updateManualPrediction(selectedDate) },
                                                    shape = RoundedCornerShape(50),
                                                    modifier = Modifier.testTag("period_move_estimate_here_btn")
                                                ) {
                                                    Text("Move Estimate Here")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Bottom "Next Period (Estimated)" Card + Full-Width "Edit Date" Pill Button (Screen 3!)
                            item {
                                Card(
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (moodColors.isDark) MaterialTheme.colorScheme.surface else EstimatedDayYellowSoft
                                    ),
                                    border = BorderStroke(1.dp, EstimatedDayYellowBorder.copy(alpha = 0.45f)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(50.dp)
                                                        .clip(CircleShape)
                                                        .background(EstimatedDayYellow.copy(alpha = 0.45f))
                                                        .border(1.dp, EstimatedDayYellowBorder.copy(alpha = 0.6f), CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.WaterDrop,
                                                        contentDescription = null,
                                                        tint = if (moodColors.isDark) EstimatedDayYellow else EstimatedDayYellowBorder,
                                                        modifier = Modifier.size(30.dp)
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = "Next Period (Estimated)",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = formatPrettyDate(activeEstimatedStart),
                                                        style = MaterialTheme.typography.titleLarge,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                            Row {
                                                if (isManuallyEditedPrediction) {
                                                    IconButton(onClick = { updateManualPrediction(null) }) {
                                                        Icon(
                                                            imageVector = Icons.Default.Refresh,
                                                            contentDescription = "Reset estimate",
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                                IconButton(
                                                    onClick = { showEditEstimateDialog = true },
                                                    modifier = Modifier.testTag("period_edit_estimate_icon")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Edit,
                                                        contentDescription = "Edit estimated date",
                                                        tint = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }

                                        Text(
                                            text = "Cycle Length: $avgCycle days  |  Period Duration: $avgDuration days",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { shiftPredictionDays(-1) },
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier.weight(1f).testTag("period_shift_back_btn")
                                            ) {
                                                Text("-1 Day")
                                            }
                                            OutlinedButton(
                                                onClick = { shiftPredictionDays(1) },
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier.weight(1f).testTag("period_shift_forward_btn")
                                            ) {
                                                Text("+1 Day")
                                            }
                                        }

                                        Button(
                                            onClick = { showEditEstimateDialog = true },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("period_edit_estimate_btn")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Edit Date", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            item { Spacer(Modifier.height(16.dp)) }
                        }
                    }

                    // TAB 1: HISTORY (Screen 4 — Last 2 Years | All History)
                    1 -> {
                        val displayList = if (historyRangeTab == 0) twoYearHistory else allRecords
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                BhindlaSegmentedTabs(
                                    tabs = listOf("Last 2 Years", "All History"),
                                    selectedIndex = historyRangeTab,
                                    onSelect = { historyRangeTab = it },
                                    testTagPrefix = "period_history_range"
                                )
                            }

                            if (displayList.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Default.CalendarMonth,
                                        title = "No period history yet",
                                        subtitle = "Tap + above or select a date in the Calendar tab to record your cycle."
                                    )
                                }
                            } else {
                                items(displayList, key = { it.id }) { rec ->
                                    val idxInDesc = allRecords.indexOfFirst { it.id == rec.id }
                                    val prevOlder = allRecords.getOrNull(idxInDesc + 1)
                                    val actualCycleLen = if (prevOlder != null) {
                                        DateTimeUtils.daysBetween(prevOlder.startDate, rec.startDate).coerceIn(1, 90).toLong()
                                    } else rec.cycleLengthDays

                                    Card(
                                        shape = RoundedCornerShape(20.dp),
                                        colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable {
                                                editingRecord = rec
                                                prefillStartDate = null
                                                prefillEndDate = null
                                                showEditor = true
                                            }
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .clip(CircleShape)
                                                            .background(PeriodDayRedSoft),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.WaterDrop,
                                                            contentDescription = null,
                                                            tint = PeriodDayRed,
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                    }
                                                    Column {
                                                        Text(
                                                            text = "${formatPrettyDate(rec.startDate)} – ${if (rec.endDate.isBlank()) "Ongoing" else formatPrettyDate(rec.endDate)}",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = "(${rec.durationDays} days • Cycle: $actualCycleLen days)",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(onClick = {
                                                        pendingOverwriteMessage = "Delete historical period record (${rec.startDate})? This cannot be undone."
                                                        pendingConfirmOverwrite = { viewModel.deletePeriod(rec.id) }
                                                    }) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Delete cycle",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                        contentDescription = "Edit cycle",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (rec.symptoms.isNotEmpty()) {
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    rec.symptoms.forEach { sym ->
                                                        Surface(
                                                            shape = RoundedCornerShape(50),
                                                            color = MaterialTheme.colorScheme.primaryContainer
                                                        ) {
                                                            Text(
                                                                text = sym,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Estimated Next Period Summary Card (Matching Screen 4 Bottom)
                            item {
                                Card(
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CalendarMonth,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(30.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Estimated Next Period",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                                Text(
                                                    text = formatPrettyDate(activeEstimatedStart),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = { showEditEstimateDialog = true },
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "Edit",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            item {
                                DisclaimerBanner(
                                    text = strings.periodDisclaimer
                                )
                            }

                            item { Spacer(Modifier.height(16.dp)) }
                        }
                    }

                    // TAB 2: SETTINGS (Privacy, Explicit Consent, Optional Reminders)
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Lock, contentDescription = null, tint = PeriodDayRed)
                                            Column {
                                                Text(
                                                    text = if (sharePeriodEnabled) "Period Sharing Enabled" else "Private by Default",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Connected member can view period history only with your explicit consent.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = sharePeriodEnabled,
                                            onCheckedChange = { enable ->
                                                if (enable) showShareConsentDialog = true
                                                else viewModel.updateSharingPref("sharePeriod", BhindlaRepository.COL_PERIODS, false)
                                            },
                                            modifier = Modifier.testTag("period_share_switch")
                                        )
                                    }
                                }
                            }

                            item {
                                Card(
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Cycle Summary & Optional Reminder",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Average Cycle Length: $avgCycle days\nAverage Duration: $avgDuration days\nRecorded Cycles (2 Years): ${twoYearHistory.size}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(
                                            onClick = {
                                                viewModel.scheduleQuickReminder(
                                                    category = "period",
                                                    title = "Period Reminder",
                                                    body = activeEstimatedStart?.let { "Estimated next period around ${formatPrettyDate(it)} (estimate only)" }
                                                        ?: "Log your cycle dates in Bhindla",
                                                    delayMinutes = 60L
                                                )
                                            },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Schedule Optional Reminder")
                                        }
                                    }
                                }
                            }

                            item {
                                DisclaimerBanner(text = strings.periodDisclaimer)
                            }
                        }
                    }
                }
            }
        }
    }

    // Explicit Consent Dialog for Period Sharing
    if (showShareConsentDialog) {
        AlertDialog(
            onDismissRequest = { showShareConsentDialog = false },
            title = { Text("Explicit Period Sharing Consent") },
            text = {
                Text("Period records are private by default. By enabling sharing, connected members in your active Bhindla Shared Space will be able to view your logged period dates and symptoms. You can revoke this anytime.")
            },
            confirmButton = {
                Button(onClick = {
                    showShareConsentDialog = false
                    viewModel.updateSharingPref("sharePeriod", BhindlaRepository.COL_PERIODS, true)
                }) { Text("I Consent to Share") }
            },
            dismissButton = { TextButton(onClick = { showShareConsentDialog = false }) { Text(strings.cancel) } }
        )
    }

    // Confirmation Dialog before overwriting or deleting actual historical records
    if (pendingConfirmOverwrite != null) {
        AlertDialog(
            onDismissRequest = { pendingConfirmOverwrite = null },
            title = { Text("Confirm Historical Record Change", fontWeight = FontWeight.Bold) },
            text = { Text(pendingOverwriteMessage) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmOverwrite?.invoke()
                        pendingConfirmOverwrite = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PeriodDayRed)
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmOverwrite = null }) { Text("Cancel") }
            }
        )
    }

    // Edit Estimated Prediction Date Dialog
    if (showEditEstimateDialog) {
        var estInput by remember { mutableStateOf(activeEstimatedStart ?: DateTimeUtils.addDays(today, 28)) }
        AlertDialog(
            onDismissRequest = { showEditEstimateDialog = false },
            title = { Text("Edit Estimated Next Period", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Adjust your predicted start date forward or backward. This saves as an estimate only and will never overwrite actual history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = estInput,
                        onValueChange = { estInput = it },
                        label = { Text("Estimated Start (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (estInput.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                        updateManualPrediction(estInput)
                    }
                    showEditEstimateDialog = false
                }) { Text("Save Estimate") }
            },
            dismissButton = {
                TextButton(onClick = { showEditEstimateDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Add / Edit Actual Period Dialog
    if (showEditor) {
        PeriodEditorDialog(
            existing = editingRecord,
            initialStart = prefillStartDate,
            initialEnd = prefillEndDate,
            defaultCycleLen = avgCycle.toLong(),
            onDismiss = { showEditor = false },
            onSave = { start, end, cycleLen, symptoms, notes ->
                val targetExisting = editingRecord
                if (targetExisting != null) {
                    showEditor = false
                    pendingOverwriteMessage = "Save changes to your actual historical period record (${targetExisting.startDate} → $start)?"
                    pendingConfirmOverwrite = {
                        viewModel.savePeriod(targetExisting.id, start, end, cycleLen, symptoms, notes)
                    }
                } else {
                    viewModel.savePeriod(null, start, end, cycleLen, symptoms, notes)
                    val est = customEstimatedStart
                    if (est != null && start >= est) {
                        updateManualPrediction(null)
                    }
                    showEditor = false
                }
            }
        )
    }
}

@Composable
private fun InteractivePeriodCalendarCard(
    year: Int,
    monthZeroBased: Int,
    selectedDate: String,
    recordedDates: Set<String>,
    predictedDates: Set<String>,
    ovulationDates: Set<String>,
    ovulationPeakDates: Set<String>,
    nextEstimatedStart: String?,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToday: () -> Unit,
    onDateSelected: (String) -> Unit
) {
    val moodColors = LocalBhindlaMoodColors.current
    val cal = remember(year, monthZeroBased) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val monthTitle = remember(year, monthZeroBased) {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }
    val monthOneBased = monthZeroBased + 1
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val leadingBlanks = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
    val today = DateTimeUtils.todayDate()
    val isCurrentMonth = today.startsWith(String.format(Locale.US, "%04d-%02d", year, monthOneBased))

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = moodColors.cardGlass),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPreviousMonth, modifier = Modifier.testTag("period_prev_month_btn")) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", tint = MaterialTheme.colorScheme.onSurface)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!isCurrentMonth) {
                        Text(
                            text = "Tap for Today",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { onJumpToday() }
                        )
                    }
                }
                IconButton(onClick = onNextMonth, modifier = Modifier.testTag("period_next_month_btn")) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", tint = MaterialTheme.colorScheme.onSurface)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            val cells = List(leadingBlanks) { null } + (1..daysInMonth).toList()
            cells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    for (i in 0 until 7) {
                        val day = week.getOrNull(i)
                        if (day == null) {
                            Spacer(modifier = Modifier.weight(1f).height(44.dp))
                        } else {
                            val dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, monthOneBased, day)
                            val isRecorded = dateKey in recordedDates
                            val isPredicted = !isRecorded && dateKey in predictedDates
                            val isOvulation = !isRecorded && !isPredicted && dateKey in ovulationDates
                            val isOvulationPeak = isOvulation && dateKey in ovulationPeakDates
                            val isEstStart = dateKey == nextEstimatedStart
                            val isSelected = dateKey == selectedDate
                            val isToday = dateKey == today

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .clickable { onDateSelected(dateKey) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isRecorded -> PeriodDayRed
                                                    isOvulation -> OvulationDayPink
                                                    isPredicted -> EstimatedDayYellow
                                                    isToday -> MaterialTheme.colorScheme.surfaceVariant
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .then(
                                                when {
                                                    isSelected -> Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                                    isOvulationPeak -> Modifier.border(1.5.dp, OvulationPeakPink, CircleShape)
                                                    isPredicted -> Modifier.border(1.dp, EstimatedDayYellowBorder, CircleShape)
                                                    else -> Modifier
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$day",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isRecorded || isOvulation || isPredicted || isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = when {
                                                isRecorded -> Color.White
                                                isOvulation -> LightInk
                                                isPredicted -> LightInk
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                    if (isEstStart) {
                                        Text(
                                            text = "♥",
                                            fontSize = 8.sp,
                                            lineHeight = 8.sp,
                                            color = EstimatedDayYellowBorder
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legend Row (Red = Period Days | Pink = Ovulation Days | Yellow = Estimated)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(PeriodDayRed, "Period Days")
                LegendDot(OvulationDayPink, "Ovulation Days", borderColor = OvulationPeakPink)
                LegendDot(EstimatedDayYellow, "Estimated", borderColor = EstimatedDayYellowBorder)
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String, borderColor: Color? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(color)
                .then(
                    if (borderColor != null) Modifier.border(1.dp, borderColor, CircleShape)
                    else Modifier
                )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodEditorDialog(
    existing: PeriodRecord?,
    initialStart: String?,
    initialEnd: String?,
    defaultCycleLen: Long,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, List<String>, String) -> Unit
) {
    var startDate by remember { mutableStateOf(existing?.startDate ?: initialStart ?: DateTimeUtils.todayDate()) }
    var endDate by remember { mutableStateOf(existing?.endDate ?: initialEnd ?: DateTimeUtils.addDays(startDate, 4)) }
    var cycleLenText by remember { mutableStateOf((existing?.cycleLengthDays ?: defaultCycleLen).toString()) }
    var selectedSymptoms by remember { mutableStateOf(existing?.symptoms?.toSet() ?: emptySet()) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Record Actual Period" else "Edit Period Record") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("Start Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text("End Date (YYYY-MM-DD, optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = cycleLenText,
                        onValueChange = { cycleLenText = it.filter(Char::isDigit) },
                        label = { Text("Cycle Length (days — irregular allowed)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("Symptoms", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NutritionDatabase.periodSymptoms.forEach { sym ->
                            FilterChip(
                                selected = sym in selectedSymptoms,
                                onClick = {
                                    selectedSymptoms = if (sym in selectedSymptoms) selectedSymptoms - sym else selectedSymptoms + sym
                                },
                                label = { Text(sym) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Personal Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val safeStart = if (startDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) startDate else DateTimeUtils.todayDate()
                val safeEnd = if (endDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) endDate else ""
                val safeCycle = cycleLenText.toLongOrNull()?.coerceIn(15L, 65L) ?: 28L
                onSave(safeStart, safeEnd, safeCycle, selectedSymptoms.toList(), notes)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
