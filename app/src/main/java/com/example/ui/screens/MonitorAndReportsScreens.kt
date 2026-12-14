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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EmotionType
import com.example.data.model.FoodUnit
import com.example.data.model.GoalCategory
import com.example.data.model.MealCategory
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.BothProgressBadgeAvatar
import com.example.ui.components.BothProgressBadgePickerDialog
import com.example.ui.components.BothProgressBadgeStore
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PrivateHiddenNoteBadge
import com.example.ui.components.SimpleBarChart
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BhindlaAmberAccent
import com.example.util.SyllabusEngine
import com.example.util.SyllabusSubjectProgress
import com.example.ui.theme.BhindlaMintAccent
import com.example.ui.theme.BhindlaPurple
import com.example.ui.theme.BhindlaRoseAccent
import com.example.ui.theme.BhindlaSkyAccent
import com.example.util.DateRangeFilter
import com.example.util.DateTimeUtils
import com.example.util.GoalPlanningEngine
import com.example.util.SmartSleepMonitor
import com.example.viewmodel.BhindlaUiState

// --- TWO-PERSON SEPARATE PROGRESS & TABULAR COMPARISON DASHBOARD ---

private data class ComparisonTableRow(
    val metric: String,
    val myValue: String,
    val friendValue: String,
    val statusBadge: String,
    val statusColor: Color
)

private fun normalizeMonitorMode(raw: String): String = when (raw.uppercase()) {
    "FRIEND", "PARTNER" -> "FRIEND"
    "ME", "MY" -> "ME"
    else -> "COMPARE"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonitorDashboardScreen(
    uiState: BhindlaUiState,
    currentUserId: String,
    onOpenSettings: () -> Unit,
    initialMode: String = "COMPARE",
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isHindi = uiState.profile?.language == "hi"
    val today = DateTimeUtils.todayDate()
    var dateFilter by remember { mutableStateOf(DateRangeFilter.TODAY) }
    var customDate by remember { mutableStateOf(today) }
    var viewMode by remember(initialMode) { mutableStateOf(normalizeMonitorMode(initialMode)) } // COMPARE | FRIEND | ME
    var statusFilter by remember { mutableStateOf("ALL") } // ALL | COMPLETED | PENDING
    var bothBadge by remember { mutableStateOf(BothProgressBadgeStore.load(context)) }
    var showBadgePicker by remember { mutableStateOf(false) }

    val activeSpace = uiState.activeSpace
    val spaceId = activeSpace?.id.orEmpty()
    val mySummary = uiState.myTodaySummary
    val primaryFriend = uiState.primaryPartnerSummary
    val friendUid = uiState.friendUserId.orEmpty()
    val friendName = uiState.friendDisplayName.ifBlank { uiState.connectedPersonName ?: (if (isHindi) "दोस्त" else "Friend") }
    val myName = uiState.profile?.displayName?.ifBlank { if (isHindi) "आप" else "You" } ?: (if (isHindi) "आप" else "You")
    val isFriendConnected = uiState.isFriendConnected
    val primaryAccent = MaterialTheme.colorScheme.primary

    // STRICT SEPARATION: My records (never mixed with friend's records)
    val mySchedules = remember(uiState.schedules, dateFilter, customDate) {
        uiState.schedules
            .filter { it.planningScope != "COMMON" && DateTimeUtils.matchesDateRange(it.recordDate, dateFilter, customDate) }
            .sortedBy { it.startTime }
    }
    val myTasks = remember(uiState.tasks, dateFilter, customDate) {
        uiState.tasks
            .filter { it.planningScope != "COMMON" && DateTimeUtils.matchesDateRange(it.recordDate, dateFilter, customDate) }
    }
    val myFoods = remember(uiState.foodEntries, dateFilter, customDate) {
        uiState.foodEntries.filter { DateTimeUtils.matchesDateRange(it.recordDate, dateFilter, customDate) }
    }
    val myWater = remember(uiState.waterEntries, dateFilter, customDate) {
        uiState.waterEntries.filter { DateTimeUtils.matchesDateRange(it.recordDate, dateFilter, customDate) }
    }
    val myMilk = remember(uiState.milkEntries, dateFilter, customDate) {
        uiState.milkEntries.filter { DateTimeUtils.matchesDateRange(it.recordDate, dateFilter, customDate) }
    }
    val myProtein = remember(uiState.proteinEntries, dateFilter, customDate) {
        uiState.proteinEntries.filter { DateTimeUtils.matchesDateRange(it.recordDate, dateFilter, customDate) }
    }
    val mySleep = remember(uiState.sleepRecords, dateFilter, customDate) {
        uiState.sleepRecords.filter { DateTimeUtils.matchesDateRange(it.recordDate, dateFilter, customDate) }
    }
    val myEmotions = remember(uiState.emotions, dateFilter, customDate) {
        uiState.emotions.filter { DateTimeUtils.matchesDateRange(it.recordDate, dateFilter, customDate) }
    }

    // STRICT SEPARATION: Friend's records only (never mixed with my records)
    fun <T> friendOnly(list: List<T>, spaceOf: (T) -> String, uidOf: (T) -> String, dateOf: (T) -> String): List<T> {
        return list.filter {
            (spaceId.isBlank() || spaceOf(it) == spaceId) &&
                uidOf(it) != currentUserId &&
                DateTimeUtils.matchesDateRange(dateOf(it), dateFilter, customDate)
        }
    }

    val friendSchedules = remember(uiState.sharedSchedules, spaceId, currentUserId, dateFilter, customDate) {
        friendOnly(uiState.sharedSchedules, { it.sharedSpaceId }, { it.userId }, { it.recordDate })
            .filter { it.planningScope != "COMMON" }
            .sortedBy { it.startTime }
    }
    val friendTasks = remember(uiState.sharedTasks, spaceId, currentUserId, dateFilter, customDate) {
        friendOnly(uiState.sharedTasks, { it.sharedSpaceId }, { it.userId }, { it.recordDate })
            .filter { it.planningScope != "COMMON" }
    }
    val friendFoods = remember(uiState.sharedFood, spaceId, currentUserId, dateFilter, customDate) {
        friendOnly(uiState.sharedFood, { it.sharedSpaceId }, { it.userId }, { it.recordDate })
    }
    val friendWater = remember(uiState.sharedWater, spaceId, currentUserId, dateFilter, customDate) {
        friendOnly(uiState.sharedWater, { it.sharedSpaceId }, { it.userId }, { it.recordDate })
    }
    val friendMilk = remember(uiState.sharedMilk, spaceId, currentUserId, dateFilter, customDate) {
        friendOnly(uiState.sharedMilk, { it.sharedSpaceId }, { it.userId }, { it.recordDate })
    }
    val friendProtein = remember(uiState.sharedProtein, spaceId, currentUserId, dateFilter, customDate) {
        friendOnly(uiState.sharedProtein, { it.sharedSpaceId }, { it.userId }, { it.recordDate })
    }
    val friendSleep = remember(uiState.sharedSleep, spaceId, currentUserId, dateFilter, customDate) {
        friendOnly(uiState.sharedSleep, { it.sharedSpaceId }, { it.userId }, { it.recordDate })
    }
    val friendEmotions = remember(uiState.sharedEmotions, spaceId, currentUserId, dateFilter, customDate) {
        friendOnly(uiState.sharedEmotions, { it.sharedSpaceId }, { it.userId }, { it.recordDate })
    }
    val friendPeriods = remember(uiState.sharedPeriods, spaceId, currentUserId, dateFilter, customDate) {
        friendOnly(uiState.sharedPeriods, { it.sharedSpaceId }, { it.userId }, { it.recordDate })
    }

    // Common schedules & tasks in selected date range with independent completion per user
    val commonSchedules = remember(uiState.schedules, uiState.sharedSchedules, dateFilter, customDate) {
        GoalPlanningEngine.filterSchedulesByMode(uiState.schedules, uiState.sharedSchedules, currentUserId, "COMMON")
            .filter { DateTimeUtils.matchesDateRange(it.recordDate, dateFilter, customDate) }
            .sortedBy { it.startTime }
    }
    val commonTasks = remember(uiState.tasks, uiState.sharedTasks, dateFilter, customDate) {
        GoalPlanningEngine.filterTasksByMode(uiState.tasks, uiState.sharedTasks, currentUserId, "COMMON")
            .filter { DateTimeUtils.matchesDateRange(it.recordDate, dateFilter, customDate) }
    }
    val myCommonDone = remember(commonSchedules, commonTasks, uiState.sharedCompletions, currentUserId) {
        val sd = commonSchedules.count { s ->
            GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", s.id, currentUserId, s.userId, s.status, uiState.sharedCompletions) == "COMPLETED"
        }
        val td = commonTasks.count { t ->
            GoalPlanningEngine.resolveIndividualStatus("TASK", t.id, currentUserId, t.userId, t.status, uiState.sharedCompletions) == "COMPLETED"
        }
        sd + td
    }
    val friendCommonDone = remember(commonSchedules, commonTasks, uiState.sharedCompletions, friendUid) {
        if (friendUid.isBlank()) 0 else {
            val sd = commonSchedules.count { s ->
                GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", s.id, friendUid, s.userId, s.status, uiState.sharedCompletions) == "COMPLETED"
            }
            val td = commonTasks.count { t ->
                GoalPlanningEngine.resolveIndividualStatus("TASK", t.id, friendUid, t.userId, t.status, uiState.sharedCompletions) == "COMPLETED"
            }
            sd + td
        }
    }
    val totalCommonCount = commonSchedules.size + commonTasks.size

    // Goal progress metrics (strictly separate per user)
    val threeModeSummary = remember(
        today, currentUserId, myName, friendUid, friendName,
        uiState.schedules, uiState.sharedSchedules,
        uiState.tasks, uiState.sharedTasks,
        uiState.monthlyGoals, uiState.sharedMonthlyGoals,
        uiState.weeklyGoals, uiState.sharedWeeklyGoals,
        uiState.sharedCompletions
    ) {
        GoalPlanningEngine.buildThreeModeProgressSummary(
            today = today,
            myUid = currentUserId,
            myName = myName,
            friendUid = friendUid,
            friendName = friendName,
            ownSchedules = uiState.schedules,
            sharedSchedules = uiState.sharedSchedules,
            ownTasks = uiState.tasks,
            sharedTasks = uiState.sharedTasks,
            ownMonthlyGoals = uiState.monthlyGoals,
            sharedMonthlyGoals = uiState.sharedMonthlyGoals,
            ownWeeklyGoals = uiState.weeklyGoals,
            sharedWeeklyGoals = uiState.sharedWeeklyGoals,
            completions = uiState.sharedCompletions
        )
    }

    val myPersonalMonthly = remember(uiState.monthlyGoals, uiState.sharedMonthlyGoals, currentUserId) {
        GoalPlanningEngine.filterMonthlyGoalsByMode(uiState.monthlyGoals, uiState.sharedMonthlyGoals, currentUserId, "MY")
    }
    val myPersonalWeekly = remember(uiState.weeklyGoals, uiState.sharedWeeklyGoals, currentUserId) {
        GoalPlanningEngine.filterWeeklyGoalsByMode(uiState.weeklyGoals, uiState.sharedWeeklyGoals, currentUserId, "MY")
    }
    val friendPersonalMonthly = remember(uiState.monthlyGoals, uiState.sharedMonthlyGoals, currentUserId) {
        GoalPlanningEngine.filterMonthlyGoalsByMode(uiState.monthlyGoals, uiState.sharedMonthlyGoals, currentUserId, "FRIEND")
    }
    val friendPersonalWeekly = remember(uiState.weeklyGoals, uiState.sharedWeeklyGoals, currentUserId) {
        GoalPlanningEngine.filterWeeklyGoalsByMode(uiState.weeklyGoals, uiState.sharedWeeklyGoals, currentUserId, "FRIEND")
    }

    // Aggregates for comparison table (strictly separate!)
    val mySchedDone = mySchedules.count { it.status == "COMPLETED" }
    val frSchedDone = friendSchedules.count { it.status == "COMPLETED" }
    val myTaskDone = myTasks.count { it.status == "COMPLETED" }
    val frTaskDone = friendTasks.count { it.status == "COMPLETED" }
    val myWaterMl = myWater.sumOf { it.amountMl }
    val frWaterMl = friendWater.sumOf { it.amountMl }
    val myMilkMl = myMilk.sumOf { it.amountMl }
    val frMilkMl = friendMilk.sumOf { it.amountMl }
    val myProteinG = myProtein.sumOf { it.proteinGrams }
    val frProteinG = friendProtein.sumOf { it.proteinGrams }
    val mySleepMins = mySleep.firstOrNull()?.durationMinutes ?: 0L
    val frSleepMins = friendSleep.firstOrNull()?.durationMinutes ?: 0L

    val myOverallPct = remember(mySchedDone, mySchedules.size, myTaskDone, myTasks.size, myWaterMl) {
        val parts = mutableListOf<Float>()
        if (mySchedules.isNotEmpty()) parts += mySchedDone.toFloat() / mySchedules.size
        if (myTasks.isNotEmpty()) parts += myTaskDone.toFloat() / myTasks.size
        parts += (myWaterMl / 2500f).coerceIn(0f, 1f)
        ((parts.average().toFloat()) * 100f).toInt().coerceIn(0, 100)
    }
    val frOverallPct = remember(frSchedDone, friendSchedules.size, frTaskDone, friendTasks.size, frWaterMl, isFriendConnected) {
        if (!isFriendConnected) 0 else {
            val parts = mutableListOf<Float>()
            if (friendSchedules.isNotEmpty()) parts += frSchedDone.toFloat() / friendSchedules.size
            if (friendTasks.isNotEmpty()) parts += frTaskDone.toFloat() / friendTasks.size
            parts += (frWaterMl / 2500f).coerceIn(0f, 1f)
            ((parts.average().toFloat()) * 100f).toInt().coerceIn(0, 100)
        }
    }

    val myLatestMood = myEmotions.firstOrNull()?.let { em ->
        val opt = com.example.ui.theme.resolveMoodOption(em.emotion, uiState.moodOptions)
        "${em.moodEmoji.ifBlank { opt.emoji }} ${em.moodLabel.ifBlank { opt.labelEn }}"
    } ?: "—"
    val frLatestMood = friendEmotions.firstOrNull()?.let { em ->
        val opt = com.example.ui.theme.resolveMoodOption(em.emotion, uiState.moodOptions)
        "${em.moodEmoji.ifBlank { opt.emoji }} ${em.moodLabel.ifBlank { opt.labelEn }}"
    } ?: "—"

    val emerald = Color(0xFF059669)
    val rose = BhindlaRoseAccent
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant

    fun leadBadge(myScore: Double, frScore: Double, bothZeroLabel: String = "—"): Pair<String, Color> {
        if (!isFriendConnected) return "—" to neutral
        if (myScore <= 0.0 && frScore <= 0.0) return bothZeroLabel to neutral
        return when {
            myScore > frScore + 0.001 -> (if (isHindi) "आप ↑" else "You ↑") to emerald
            frScore > myScore + 0.001 -> "${friendName.take(7)} ↑" to rose
            else -> (if (isHindi) "बराबर =" else "Tie =") to BhindlaSkyAccent
        }
    }

    val syllabusSummary = remember(
        uiState.syllabusSubjects, uiState.sharedSyllabusSubjects, uiState.sharedCompletions,
        currentUserId, friendUid, today
    ) {
        SyllabusEngine.computeComparisonSummary(
            allOwnSubjects = uiState.syllabusSubjects,
            allSharedSubjects = uiState.sharedSyllabusSubjects,
            myUserId = currentUserId,
            friendUserId = friendUid,
            sharedCompletions = uiState.sharedCompletions,
            todayDate = today
        )
    }

    val allMergedSyllabusProgress = remember(
        uiState.syllabusSubjects, uiState.sharedSyllabusSubjects, uiState.sharedCompletions,
        currentUserId, friendUid, today
    ) {
        (uiState.syllabusSubjects + uiState.sharedSyllabusSubjects)
            .distinctBy { it.id }
            .map { subj ->
                SyllabusEngine.computeSubjectProgress(
                    subject = subj,
                    myUserId = currentUserId,
                    friendUserId = friendUid,
                    sharedCompletions = uiState.sharedCompletions,
                    todayDate = today
                )
            }
            .sortedWith(
                compareBy<SyllabusSubjectProgress> { it.daysUntilExam == null }
                    .thenBy { it.daysUntilExam ?: Int.MAX_VALUE }
                    .thenBy { it.subject.subjectName.lowercase() }
            )
    }

    val comparisonRows = remember(
        myOverallPct, frOverallPct, mySchedDone, mySchedules.size, frSchedDone, friendSchedules.size,
        myTaskDone, myTasks.size, frTaskDone, friendTasks.size, myCommonDone, friendCommonDone, totalCommonCount,
        threeModeSummary, syllabusSummary, myWaterMl, frWaterMl, myMilkMl, frMilkMl, myProteinG, frProteinG,
        myFoods.size, friendFoods.size, mySleepMins, frSleepMins, myLatestMood, frLatestMood,
        isFriendConnected, isHindi, friendName
    ) {
        val mySchedPct = if (mySchedules.isNotEmpty()) mySchedDone.toDouble() / mySchedules.size else -1.0
        val frSchedPct = if (friendSchedules.isNotEmpty()) frSchedDone.toDouble() / friendSchedules.size else -1.0
        val myTaskPct = if (myTasks.isNotEmpty()) myTaskDone.toDouble() / myTasks.size else -1.0
        val frTaskPct = if (friendTasks.isNotEmpty()) frTaskDone.toDouble() / friendTasks.size else -1.0
        val frWeeklyPct = threeModeSummary.friendProgress?.weeklyGoalsProgressPct ?: 0
        val frMonthlyPct = threeModeSummary.friendProgress?.monthlyGoalsProgressPct ?: 0

        listOf(
            leadBadge(myOverallPct.toDouble(), frOverallPct.toDouble()).let { (b, c) ->
                ComparisonTableRow(
                    metric = if (isHindi) "कुल स्कोर" else "Overall Score",
                    myValue = "$myOverallPct%",
                    friendValue = if (isFriendConnected) "$frOverallPct%" else "—",
                    statusBadge = b,
                    statusColor = c
                )
            },
            leadBadge(mySchedPct.coerceAtLeast(0.0), frSchedPct.coerceAtLeast(0.0)).let { (b, c) ->
                ComparisonTableRow(
                    metric = if (isHindi) "दैनिक शेड्यूल" else "Daily Schedule",
                    myValue = "$mySchedDone/${mySchedules.size}",
                    friendValue = if (isFriendConnected) "$frSchedDone/${friendSchedules.size}" else "—",
                    statusBadge = if (mySchedules.isEmpty() && friendSchedules.isEmpty()) "—" else b,
                    statusColor = if (mySchedules.isEmpty() && friendSchedules.isEmpty()) neutral else c
                )
            },
            leadBadge(myTaskPct.coerceAtLeast(0.0), frTaskPct.coerceAtLeast(0.0)).let { (b, c) ->
                ComparisonTableRow(
                    metric = if (isHindi) "टू-डू टास्क" else "To-Do Tasks",
                    myValue = "$myTaskDone/${myTasks.size}",
                    friendValue = if (isFriendConnected) "$frTaskDone/${friendTasks.size}" else "—",
                    statusBadge = if (myTasks.isEmpty() && friendTasks.isEmpty()) "—" else b,
                    statusColor = if (myTasks.isEmpty() && friendTasks.isEmpty()) neutral else c
                )
            },
            leadBadge(myCommonDone.toDouble(), friendCommonDone.toDouble()).let { (b, c) ->
                ComparisonTableRow(
                    metric = if (isHindi) "कॉमन गतिविधि" else "Common Items",
                    myValue = "$myCommonDone/$totalCommonCount",
                    friendValue = if (isFriendConnected) "$friendCommonDone/$totalCommonCount" else "—",
                    statusBadge = if (totalCommonCount == 0) "—" else if (myCommonDone == totalCommonCount && friendCommonDone == totalCommonCount) "Both ✓" else b,
                    statusColor = if (totalCommonCount == 0) neutral else if (myCommonDone == totalCommonCount && friendCommonDone == totalCommonCount) emerald else c
                )
            },
            leadBadge(threeModeSummary.myProgress.weeklyGoalsProgressPct.toDouble(), frWeeklyPct.toDouble()).let { (b, c) ->
                ComparisonTableRow(
                    metric = if (isHindi) "साप्ताहिक लक्ष्य" else "Weekly Goals",
                    myValue = "${threeModeSummary.myProgress.weeklyGoalsProgressPct}%",
                    friendValue = if (isFriendConnected) "$frWeeklyPct%" else "—",
                    statusBadge = b,
                    statusColor = c
                )
            },
            leadBadge(threeModeSummary.myProgress.monthlyGoalsProgressPct.toDouble(), frMonthlyPct.toDouble()).let { (b, c) ->
                ComparisonTableRow(
                    metric = if (isHindi) "मासिक लक्ष्य" else "Monthly Goals",
                    myValue = "${threeModeSummary.myProgress.monthlyGoalsProgressPct}%",
                    friendValue = if (isFriendConnected) "$frMonthlyPct%" else "—",
                    statusBadge = b,
                    statusColor = c
                )
            },
            leadBadge(syllabusSummary.myOverallPercent.toDouble(), syllabusSummary.friendOverallPercent.toDouble()).let { (b, c) ->
                val noSyllabus = syllabusSummary.myTotalTopics == 0 && syllabusSummary.friendTotalTopics == 0
                ComparisonTableRow(
                    metric = if (isHindi) "📚 कॉलेज सिलेबस" else "📚 College Syllabus",
                    myValue = if (syllabusSummary.myTotalTopics > 0) "${syllabusSummary.myOverallPercent}%" else "—",
                    friendValue = if (isFriendConnected && syllabusSummary.friendTotalTopics > 0) "${syllabusSummary.friendOverallPercent}%" else "—",
                    statusBadge = if (noSyllabus) "—" else b,
                    statusColor = if (noSyllabus) neutral else c
                )
            },
            leadBadge(myWaterMl.toDouble(), frWaterMl.toDouble()).let { (b, c) ->
                ComparisonTableRow(
                    metric = if (isHindi) "पानी (Water)" else "Water Intake",
                    myValue = "${myWaterMl}ml",
                    friendValue = if (isFriendConnected) "${frWaterMl}ml" else "—",
                    statusBadge = b,
                    statusColor = c
                )
            },
            leadBadge(myProteinG + myMilkMl / 100.0, frProteinG + frMilkMl / 100.0).let { (b, c) ->
                ComparisonTableRow(
                    metric = if (isHindi) "दूध व प्रोटीन" else "Milk & Protein",
                    myValue = "${myMilkMl}ml / ${"%.0f".format(myProteinG)}g",
                    friendValue = if (isFriendConnected) "${frMilkMl}ml / ${"%.0f".format(frProteinG)}g" else "—",
                    statusBadge = b,
                    statusColor = c
                )
            },
            leadBadge(myFoods.size.toDouble(), friendFoods.size.toDouble()).let { (b, c) ->
                ComparisonTableRow(
                    metric = if (isHindi) "भोजन लॉग" else "Meals Logged",
                    myValue = "${myFoods.size}",
                    friendValue = if (isFriendConnected) "${friendFoods.size}" else "—",
                    statusBadge = b,
                    statusColor = c
                )
            },
            leadBadge(mySleepMins.toDouble(), frSleepMins.toDouble()).let { (b, c) ->
                ComparisonTableRow(
                    metric = if (isHindi) "नींद (Sleep)" else "Sleep Logged",
                    myValue = if (mySleepMins > 0L) DateTimeUtils.formatDurationMinutes(mySleepMins) else "—",
                    friendValue = if (isFriendConnected && frSleepMins > 0L) DateTimeUtils.formatDurationMinutes(frSleepMins) else "—",
                    statusBadge = b,
                    statusColor = c
                )
            },
            ComparisonTableRow(
                metric = if (isHindi) "मूड (Mood)" else "Current Mood",
                myValue = myLatestMood,
                friendValue = if (isFriendConnected) frLatestMood else "—",
                statusBadge = if (myLatestMood != "—" || frLatestMood != "—") "Live" else "—",
                statusColor = BhindlaPurple
            )
        )
    }

    val dateFilterLabel = when (dateFilter) {
        DateRangeFilter.TODAY -> strings.today
        DateRangeFilter.YESTERDAY -> strings.yesterday
        DateRangeFilter.THIS_WEEK -> strings.thisWeek
        DateRangeFilter.THIS_MONTH -> strings.thisMonth
        DateRangeFilter.CUSTOM -> customDate
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = when (viewMode) {
                    "FRIEND" -> friendName
                    "ME" -> if (isHindi) "मेरी प्रगति" else "My Details"
                    else -> if (isHindi) "प्रगति व तुलना" else "Comparison & Activity"
                },
                subtitle = when (viewMode) {
                    "FRIEND" -> if (isHindi) "$friendName की सारी गतिविधि (किया / बाकी)" else "$friendName's complete done & pending breakdown"
                    "ME" -> if (isHindi) "आपकी अलग व्यक्तिगत गतिविधि" else "Your separate personal activity breakdown"
                    else -> activeSpace?.let { "${it.name} • ${strings.syncedRealtime}" }
                        ?: if (isHindi) "दो फ़ोन जोड़कर अलग प्रगति व तुलना तालिका देखें" else "Link two phones for tabular comparison & separate profiles"
                },
                onBack = onBack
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
                                text = if (isHindi) "अभी दोस्त का फ़ोन नहीं जुड़ा है" else "Connect Both Phones (Separate Profiles)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isHindi) {
                                    "दोनों लोग अपने अलग-अलग अकाउंट से लॉग-इन करके Invite Code से जुड़ें — फिर आप अलग-अलग प्रगति और प्रोफेशनल तुलना तालिका देख सकेंगे।"
                                } else {
                                    "Sign in on each phone with separate Google accounts and link via Invite Code in Settings — view each person's complete activity separately and compare in a structured table."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onOpenSettings, modifier = Modifier.testTag("monitor_open_settings_btn")) {
                                Text(if (isHindi) "दोस्त का फ़ोन जोड़ें" else "Set Up Two-Phone Connection")
                            }
                        }
                    }
                }
            } else {
                // 3-Mode Crisp Segmented Selector: Comparison Table | [Friend Name] | My Details
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                text = if (isHindi) "नाम पर टैप करके केवल उसी व्यक्ति की पूरी गतिविधि देखें" else "Tap a person's name to inspect their full activity separately",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val modeTabs = listOf(
                                    Triple("COMPARE", if (isHindi) "तुलना तालिका" else "Compare Table", Icons.Default.TableChart),
                                    Triple("FRIEND", friendName.take(12), Icons.Default.Person),
                                    Triple("ME", if (isHindi) "मेरी प्रगति" else "My Details", Icons.Default.CheckCircle)
                                )
                                modeTabs.forEach { (key, label, icon) ->
                                    val selected = viewMode == key
                                    val tag = when (key) {
                                        "COMPARE" -> "monitor_tab_compare"
                                        "FRIEND" -> "monitor_tab_partner"
                                        else -> "monitor_tab_me"
                                    }
                                    Surface(
                                        onClick = { viewMode = key },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        modifier = Modifier.weight(1f).testTag(tag)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.size(4.dp))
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

                // =========================================================================
                // MODE 1: PROFESSIONAL TABULAR COMPARISON (NO MIXED ACTIVITY FEED!)
                // =========================================================================
                if (viewMode == "COMPARE") {
                    item {
                        ProfessionalComparisonTableCard(
                            title = if (isHindi) "प्रोफेशनल तुलना तालिका" else "Performance Comparison Table",
                            periodLabel = dateFilterLabel,
                            linkedCount = activeSpace.memberUids.size,
                            myColumnLabel = if (isHindi) "आप" else "You",
                            friendColumnLabel = friendName,
                            isFriendConnected = isFriendConnected,
                            rows = comparisonRows,
                            isHindi = isHindi,
                            onTapMyColumn = { viewMode = "ME" },
                            onTapFriendColumn = { viewMode = "FRIEND" }
                        )
                    }

                    // Subject-by-Subject College Syllabus Comparison (You % vs Friend %)
                    if (allMergedSyllabusProgress.isNotEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth().testTag("monitor_syllabus_comparison_card")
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
                                        Text(
                                            text = if (isHindi) "📚 विषयवार कॉलेज सिलेबस तुलना" else "📚 Subject-Wise Syllabus Comparison",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${syllabusSummary.myOverallPercent}% vs ${if (isFriendConnected) "${syllabusSummary.friendOverallPercent}%" else "—"}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    allMergedSyllabusProgress.forEach { sp ->
                                        val isCommonSubj = sp.subject.planningScope == "COMMON"
                                        val belongsToMe = isCommonSubj || sp.subject.userId == currentUserId
                                        val belongsToFriend = isCommonSubj || sp.subject.userId != currentUserId
                                        val examText = SyllabusEngine.formatExamCountdownLabel(sp.daysUntilExam, isHindi)
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = sp.subject.subjectName + if (isCommonSubj) " 🤝" else "",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (examText.isNotBlank()) {
                                                        Text(
                                                            text = examText,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if ((sp.daysUntilExam ?: 99) <= 10) BhindlaRoseAccent else MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    if (belongsToMe) {
                                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                            Text(
                                                                text = "${if (isHindi) "आप" else "You"}: ${sp.myPercent}% (${sp.myCompletedCount}/${sp.totalSubUnits})",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = emerald
                                                            )
                                                            LinearProgressIndicator(
                                                                progress = { sp.myPercent / 100f },
                                                                color = emerald,
                                                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50))
                                                            )
                                                        }
                                                    }
                                                    if (isFriendConnected && belongsToFriend) {
                                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                            Text(
                                                                text = "${friendName.take(10)}: ${sp.friendPercent}% (${sp.friendCompletedCount}/${sp.totalSubUnits})",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = BhindlaRoseAccent
                                                            )
                                                            LinearProgressIndicator(
                                                                progress = { sp.friendPercent / 100f },
                                                                color = BhindlaRoseAccent,
                                                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50))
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

                    // Separate tappable profile entry cards below table (strictly unmixed!)
                    item {
                        Text(
                            text = if (isHindi) "पूरी गतिविधि देखने के लिए नाम पर टैप करें" else "Tap a Name to Inspect Full Activity",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (isFriendConnected) {
                        item {
                            val frDoneTotal = frSchedDone + frTaskDone
                            val frPendingTotal = (friendSchedules.size - frSchedDone) + (friendTasks.size - frTaskDone)
                            PersonInspectCard(
                                name = friendName,
                                subtitle = if (isHindi) {
                                    "✅ $frDoneTotal पूर्ण • ⏳ $frPendingTotal बाकी • 💧 ${frWaterMl}ml • 🍽️ ${friendFoods.size} भोजन"
                                } else {
                                    "✅ $frDoneTotal done • ⏳ $frPendingTotal pending • 💧 ${frWaterMl}ml • 🍽️ ${friendFoods.size} meals"
                                },
                                actionHint = if (isHindi) "नाम पर टैप करें — क्या किया, क्या नहीं सब देखें" else "Tap to view everything $friendName did & didn't do",
                                progressPct = frOverallPct,
                                accentColor = BhindlaRoseAccent,
                                badgeEmoji = when (primaryFriend?.gender) {
                                    "MALE" -> "👨"
                                    "FEMALE" -> "👩"
                                    else -> "👤"
                                },
                                onClick = { viewMode = "FRIEND" },
                                modifier = Modifier.testTag("monitor_open_friend_details_card")
                            )
                        }
                    } else {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    BothProgressBadgeAvatar(badge = bothBadge, size = 44.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (isHindi) "दोस्त के जुड़ने का इंतज़ार" else "Waiting for Friend to Connect",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Invite Code: ${activeSpace.inviteCode}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Button(onClick = onOpenSettings) {
                                        Text(if (isHindi) "जोड़ें" else "Link")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        val myDoneTotal = mySchedDone + myTaskDone
                        val myPendingTotal = (mySchedules.size - mySchedDone) + (myTasks.size - myTaskDone)
                        PersonInspectCard(
                            name = "$myName (${if (isHindi) "आप" else "You"})",
                            subtitle = if (isHindi) {
                                "✅ $myDoneTotal पूर्ण • ⏳ $myPendingTotal बाकी • 💧 ${myWaterMl}ml • 🍽️ ${myFoods.size} भोजन"
                            } else {
                                "✅ $myDoneTotal done • ⏳ $myPendingTotal pending • 💧 ${myWaterMl}ml • 🍽️ ${myFoods.size} meals"
                            },
                            actionHint = if (isHindi) "अपनी पूरी व्यक्तिगत रिपोर्ट देखें" else "Tap to inspect your personal activity details",
                            progressPct = myOverallPct,
                            accentColor = MaterialTheme.colorScheme.primary,
                            badgeEmoji = "🙋",
                            onClick = { viewMode = "ME" },
                            modifier = Modifier.testTag("monitor_open_my_details_card")
                        )
                    }
                }

                // =========================================================================
                // MODE 2 & 3: STRICTLY SINGLE-PERSON BREAKDOWN (FRIEND OR ME)
                // =========================================================================
                if (viewMode == "FRIEND" || viewMode == "ME") {
                    val isViewingFriend = viewMode == "FRIEND"
                    val personDisplayName = if (isViewingFriend) friendName else myName
                    val personSchedules = if (isViewingFriend) friendSchedules else mySchedules
                    val personTasks = if (isViewingFriend) friendTasks else myTasks
                    val personFoods = if (isViewingFriend) friendFoods else myFoods
                    val personWater = if (isViewingFriend) friendWater else myWater
                    val personMilk = if (isViewingFriend) friendMilk else myMilk
                    val personProtein = if (isViewingFriend) friendProtein else myProtein
                    val personSleep = if (isViewingFriend) friendSleep else mySleep
                    val personEmotions = if (isViewingFriend) friendEmotions else myEmotions
                    val personMonthlyGoals = if (isViewingFriend) friendPersonalMonthly else myPersonalMonthly
                    val personWeeklyGoals = if (isViewingFriend) friendPersonalWeekly else myPersonalWeekly
                    val personWaterMl = if (isViewingFriend) frWaterMl else myWaterMl
                    val personMilkMl = if (isViewingFriend) frMilkMl else myMilkMl
                    val personProteinG = if (isViewingFriend) frProteinG else myProteinG
                    val personOverallPct = if (isViewingFriend) frOverallPct else myOverallPct
                    val personTargetUid = if (isViewingFriend) friendUid else currentUserId
                    val accent = if (isViewingFriend) BhindlaRoseAccent else primaryAccent

                    val doneTasksCount = personTasks.count { it.status == "COMPLETED" }
                    val missedTasksCount = personTasks.count {
                        it.status == "MISSED" || (it.status == "PENDING" && it.recordDate < today)
                    }
                    val pendingTasksCount = (personTasks.size - doneTasksCount - missedTasksCount).coerceAtLeast(0)
                    val doneSchedCount = personSchedules.count { it.status == "COMPLETED" }
                    val skippedSchedCount = personSchedules.count { it.status == "SKIPPED" }
                    val pendingSchedCount = (personSchedules.size - doneSchedCount - skippedSchedCount).coerceAtLeast(0)

                    val filteredSchedules = personSchedules.filter {
                        when (statusFilter) {
                            "COMPLETED" -> it.status == "COMPLETED"
                            "PENDING" -> it.status != "COMPLETED"
                            else -> true
                        }
                    }
                    val filteredTasks = personTasks.filter {
                        when (statusFilter) {
                            "COMPLETED" -> it.status == "COMPLETED"
                            "PENDING" -> it.status != "COMPLETED"
                            else -> true
                        }
                    }

                    // Single-Person Executive Summary Card
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.38f)),
                            modifier = Modifier.fillMaxWidth().testTag(if (isViewingFriend) "friend_detail_summary_card" else "my_detail_summary_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
                                            Text(
                                                text = if (isViewingFriend) {
                                                    if (isHindi) "$personDisplayName की पूरी रिपोर्ट" else "$personDisplayName's Full Activity"
                                                } else {
                                                    if (isHindi) "मेरी व्यक्तिगत रिपोर्ट" else "My Personal Activity"
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = if (isHindi) "अवधि: $dateFilterLabel" else "Period: $dateFilterLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isViewingFriend) {
                                            PrivateHiddenNoteBadge()
                                        }
                                    }
                                    CircularProgressRing(
                                        progress = personOverallPct / 100f,
                                        size = 70.dp,
                                        strokeWidth = 7.dp,
                                        progressColor = accent,
                                        centerLabel = "$personOverallPct%"
                                    )
                                }

                                // Clear Done vs Pending vs Missed/Skipped stat row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SingleStatPill(
                                        value = "${doneSchedCount + doneTasksCount}",
                                        label = if (isHindi) "✅ किया" else "✅ Done",
                                        color = emerald,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SingleStatPill(
                                        value = "${pendingSchedCount + pendingTasksCount}",
                                        label = if (isHindi) "⏳ बाकी" else "⏳ Pending",
                                        color = BhindlaAmberAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SingleStatPill(
                                        value = "${missedTasksCount + skippedSchedCount}",
                                        label = if (isHindi) "❌ छूटा" else "❌ Missed",
                                        color = BhindlaRoseAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Nutrition / Sleep / Mood quick strip
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "💧 Water: ${DateTimeUtils.formatMlAndLitres(personWaterMl)} • 🥛 Milk: ${personMilkMl}ml • 💪 Protein: ${"%.1f".format(personProteinG)}g",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        val sleepTxt = personSleep.firstOrNull()?.let {
                                            "${DateTimeUtils.formatDurationMinutes(it.durationMinutes)} (Wake ${DateTimeUtils.formatTo12Hour(it.wakeTime)})"
                                        } ?: if (isHindi) "लॉग नहीं हुआ" else "Not logged"
                                        val moodTxt = personEmotions.firstOrNull()?.let { em ->
                                            val opt = com.example.ui.theme.resolveMoodOption(em.emotion, uiState.moodOptions)
                                            "${em.moodEmoji.ifBlank { opt.emoji }} ${em.moodLabel.ifBlank { opt.labelEn }} (${DateTimeUtils.formatTo12Hour(em.entryTime)})"
                                        } ?: if (isHindi) "लॉग नहीं हुआ" else "Not logged"
                                        Text(
                                            text = "🍽️ Meals: ${personFoods.size} • 😴 Sleep: $sleepTxt",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        Text(
                                            text = "🎭 Mood: $moodTxt",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accent
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Status filter chips: All | Completed ✅ | Pending / Not Done ⏳
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = statusFilter == "ALL",
                                onClick = { statusFilter = "ALL" },
                                label = { Text(if (isHindi) "सभी (All)" else "All") }
                            )
                            FilterChip(
                                selected = statusFilter == "COMPLETED",
                                onClick = { statusFilter = "COMPLETED" },
                                label = { Text(if (isHindi) "✅ क्या किया" else "✅ Done") }
                            )
                            FilterChip(
                                selected = statusFilter == "PENDING",
                                onClick = { statusFilter = "PENDING" },
                                label = { Text(if (isHindi) "⏳ क्या नहीं किया" else "⏳ Not Done / Pending") }
                            )
                        }
                    }

                    // Live Sleep Status (strictly filtered to the selected person only!)
                    item {
                        val personLiveStatuses = uiState.sharedSleepStatuses.filter { st ->
                            (spaceId.isBlank() || st.sharedSpaceId == spaceId) &&
                                (if (isViewingFriend) st.userId != currentUserId else st.userId == currentUserId)
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, BhindlaPurple.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().testTag("monitor_live_sleep_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isHindi) "लाइव नींद स्थिति ($personDisplayName)" else "Live Sleep Status ($personDisplayName)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (personLiveStatuses.isEmpty()) {
                                    Text(
                                        text = if (isViewingFriend) {
                                            "🔒 Private by default — visible only when $personDisplayName enables Live Sleep Sharing."
                                        } else {
                                            "No live sleep status shared yet."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    personLiveStatuses.forEach { st ->
                                        val badge = when (st.state) {
                                            SmartSleepMonitor.STATE_ASLEEP -> {
                                                val auto = if (st.autoDetected) " (Auto)" else ""
                                                "😴 Sleeping since ${DateTimeUtils.formatTo12Hour(st.sleepStartTime.ifBlank { st.entryTime })}$auto"
                                            }
                                            SmartSleepMonitor.STATE_SLEEPY -> "🥱 Feeling sleepy (${DateTimeUtils.formatTo12Hour(st.entryTime)})"
                                            else -> "☀️ Awake (woke ${DateTimeUtils.formatTo12Hour(st.wakeTime.ifBlank { st.entryTime })})"
                                        }
                                        Text(badge, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    // MD Privacy card (only in Friend tab if consented)
                    if (isViewingFriend) {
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
                                        if (friendPeriods.isEmpty()) {
                                            Text("Private by default — visible only if $personDisplayName explicitly consents to share MD updates.", style = MaterialTheme.typography.bodySmall)
                                        } else {
                                            val p = friendPeriods.first()
                                            Text("Shared with consent: Start ${p.startDate} (${p.durationDays}d)", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1. Daily Schedule Breakdown
                    item {
                        SectionHeaderRow(
                            title = if (isHindi) "📅 दैनिक शेड्यूल" else "📅 Daily Schedule",
                            badge = "$doneSchedCount/${personSchedules.size} ${if (isHindi) "पूर्ण" else "done"}"
                        )
                    }
                    if (filteredSchedules.isEmpty()) {
                        item {
                            QuietEmptyNote(
                                text = if (personSchedules.isEmpty()) {
                                    if (isHindi) "इस अवधि में कोई शेड्यूल नहीं मिला" else "No schedules logged in this period"
                                } else {
                                    if (isHindi) "इस फ़िल्टर में कोई शेड्यूल नहीं" else "No schedules match this status filter"
                                }
                            )
                        }
                    } else {
                        items(filteredSchedules, key = { "ps_${it.id}" }) { s ->
                            val (statusLabel, statusCol) = when (s.status) {
                                "COMPLETED" -> (if (isHindi) "✅ पूर्ण" else "✅ Done") to emerald
                                "SKIPPED" -> (if (isHindi) "⏭️ छोड़ा" else "⏭️ Skipped") to BhindlaAmberAccent
                                else -> (if (isHindi) "⏳ बाकी" else "⏳ Pending") to BhindlaRoseAccent
                            }
                            ActivityStatusCard(
                                title = s.title,
                                subtitle = "${DateTimeUtils.formatTo12Hour(s.startTime)} – ${DateTimeUtils.formatTo12Hour(s.endTime)} • ${s.recordDate}",
                                note = if (isViewingFriend) "" else s.description,
                                statusLabel = statusLabel,
                                statusColor = statusCol
                            )
                        }
                    }

                    // 2. To-Do Tasks Breakdown
                    item {
                        SectionHeaderRow(
                            title = if (isHindi) "✅ टू-डू टास्क" else "✅ To-Do Tasks",
                            badge = "$doneTasksCount/${personTasks.size} ${if (isHindi) "पूर्ण" else "done"}"
                        )
                    }
                    if (filteredTasks.isEmpty()) {
                        item {
                            QuietEmptyNote(
                                text = if (personTasks.isEmpty()) {
                                    if (isHindi) "इस अवधि में कोई टास्क नहीं मिला" else "No tasks logged in this period"
                                } else {
                                    if (isHindi) "इस फ़िल्टर में कोई टास्क नहीं" else "No tasks match this status filter"
                                }
                            )
                        }
                    } else {
                        items(filteredTasks, key = { "pt_${it.id}" }) { t ->
                            val isOverdue = t.status == "PENDING" && t.recordDate < today
                            val (statusLabel, statusCol) = when {
                                t.status == "COMPLETED" -> (if (isHindi) "✅ पूर्ण" else "✅ Done") to emerald
                                t.status == "MISSED" || isOverdue -> (if (isHindi) "❌ छूटा" else "❌ Missed") to BhindlaRoseAccent
                                else -> (if (isHindi) "⏳ बाकी" else "⏳ Pending") to BhindlaAmberAccent
                            }
                            ActivityStatusCard(
                                title = t.title,
                                subtitle = "Priority ${t.priority} • ${t.recordDate}" + if (t.dueTime.isNotBlank()) " • ${DateTimeUtils.formatTo12Hour(t.dueTime)}" else "",
                                note = if (isViewingFriend) "" else t.description,
                                statusLabel = statusLabel,
                                statusColor = statusCol
                            )
                        }
                    }

                    // 3. Common Activities (Strictly THIS person's individual status!)
                    if (totalCommonCount > 0 && personTargetUid.isNotBlank()) {
                        val commonRowsForPerson = buildList {
                            commonSchedules.forEach { s ->
                                val st = GoalPlanningEngine.resolveIndividualStatus("SCHEDULE", s.id, personTargetUid, s.userId, s.status, uiState.sharedCompletions)
                                add(Triple("cs_${s.id}", "${s.title} (${DateTimeUtils.formatTo12Hour(s.startTime)})", st))
                            }
                            commonTasks.forEach { t ->
                                val st = GoalPlanningEngine.resolveIndividualStatus("TASK", t.id, personTargetUid, t.userId, t.status, uiState.sharedCompletions)
                                add(Triple("ct_${t.id}", t.title, st))
                            }
                        }.filter { (_, _, st) ->
                            when (statusFilter) {
                                "COMPLETED" -> st == "COMPLETED"
                                "PENDING" -> st != "COMPLETED"
                                else -> true
                            }
                        }
                        item {
                            val personCommonDone = if (isViewingFriend) friendCommonDone else myCommonDone
                            SectionHeaderRow(
                                title = if (isHindi) "🤝 कॉमन गतिविधि ($personDisplayName)" else "🤝 Common Activities ($personDisplayName)",
                                badge = "$personCommonDone/$totalCommonCount ${if (isHindi) "पूर्ण" else "done"}"
                            )
                        }
                        if (commonRowsForPerson.isEmpty()) {
                            item {
                                QuietEmptyNote(if (isHindi) "इस फ़िल्टर में कोई कॉमन गतिविधि नहीं" else "No common activities match this filter")
                            }
                        } else {
                            items(commonRowsForPerson, key = { it.first }) { (_, label, st) ->
                                val (statusLabel, statusCol) = when (st) {
                                    "COMPLETED" -> (if (isHindi) "✅ पूर्ण" else "✅ Done") to emerald
                                    "SKIPPED" -> (if (isHindi) "⏭️ छोड़ा" else "⏭️ Skipped") to BhindlaAmberAccent
                                    else -> (if (isHindi) "⏳ बाकी" else "⏳ Pending") to BhindlaRoseAccent
                                }
                                ActivityStatusCard(
                                    title = label,
                                    subtitle = if (isHindi) "साझा कॉमन गतिविधि" else "Shared common activity",
                                    note = "",
                                    statusLabel = statusLabel,
                                    statusColor = statusCol
                                )
                            }
                        }
                    }

                    // 4. Monthly & Weekly Goals
                    if (personMonthlyGoals.isNotEmpty() || personWeeklyGoals.isNotEmpty()) {
                        item {
                            SectionHeaderRow(
                                title = if (isHindi) "🎯 लक्ष्य प्रगति (Goals)" else "🎯 Goals Progress",
                                badge = "${personMonthlyGoals.size}M • ${personWeeklyGoals.size}W"
                            )
                        }
                        items(personMonthlyGoals.take(6), key = { "pmg_${it.id}" }) { mg ->
                            val metrics = GoalPlanningEngine.computeMonthlyGoalMetrics(mg, personWeeklyGoals, personTasks, today)
                            val cat = GoalCategory.fromRaw(mg.category)
                            GoalMiniStatusCard(
                                title = "${cat.emoji} ${mg.title}",
                                subtitle = "Monthly • ${GoalPlanningEngine.monthDisplayName(mg.targetYear.toInt(), mg.targetMonth.toInt())}",
                                progressPct = metrics.progressPercent,
                                accentColor = accent
                            )
                        }
                        items(personWeeklyGoals.take(6), key = { "pwg_${it.id}" }) { wg ->
                            val metrics = GoalPlanningEngine.computeWeeklyGoalMetrics(wg, personTasks, today)
                            GoalMiniStatusCard(
                                title = "📌 ${wg.title}",
                                subtitle = "Weekly • ${wg.weekStartDate} to ${wg.weekEndDate}",
                                progressPct = metrics.progressPercent,
                                accentColor = BhindlaSkyAccent
                            )
                        }
                    }

                    // 4B. College Syllabus Subject Progress (Strictly for selected person!)
                    val personSyllabus = allMergedSyllabusProgress.filter { sp ->
                        sp.subject.planningScope == "COMMON" ||
                            (if (isViewingFriend) sp.subject.userId != currentUserId else sp.subject.userId == currentUserId)
                    }
                    if (personSyllabus.isNotEmpty()) {
                        item {
                            val avgPct = if (isViewingFriend) syllabusSummary.friendOverallPercent else syllabusSummary.myOverallPercent
                            SectionHeaderRow(
                                title = if (isHindi) "📚 कॉलेज सिलेबस ($personDisplayName)" else "📚 College Syllabus ($personDisplayName)",
                                badge = "$avgPct% • ${personSyllabus.size} ${if (isHindi) "विषय" else "subjects"}"
                            )
                        }
                        items(personSyllabus, key = { "psyl_${it.subject.id}" }) { sp ->
                            val pct = if (isViewingFriend) sp.friendPercent else sp.myPercent
                            val done = if (isViewingFriend) sp.friendCompletedCount else sp.myCompletedCount
                            val examLbl = SyllabusEngine.formatExamCountdownLabel(sp.daysUntilExam, isHindi)
                            val scopeSuffix = if (sp.subject.planningScope == "COMMON") {
                                " • 🤝 You ${sp.myPercent}% vs ${friendName.take(8)} ${sp.friendPercent}%"
                            } else ""
                            GoalMiniStatusCard(
                                title = "📖 ${sp.subject.subjectName}" + if (sp.subject.paperCode.isNotBlank()) " (${sp.subject.paperCode})" else "",
                                subtitle = "$done/${sp.totalSubUnits} sub-units" +
                                    (if (examLbl.isNotBlank()) " • $examLbl" else "") +
                                    scopeSuffix,
                                progressPct = pct,
                                accentColor = accent
                            )
                        }
                    }

                    // 5. Nutrition & Hydration Logs
                    if (statusFilter != "PENDING") {
                        item {
                            SectionHeaderRow(
                                title = if (isHindi) "🍽️ भोजन व हाइड्रेशन" else "🍽️ Meals, Water & Nutrition",
                                badge = "${personFoods.size} ${if (isHindi) "भोजन" else "meals"} • ${personWaterMl}ml"
                            )
                        }
                        if (personFoods.isEmpty() && personWater.isEmpty() && personMilk.isEmpty() && personProtein.isEmpty()) {
                            item {
                                QuietEmptyNote(
                                    text = if (isHindi) "अभी कोई भोजन, पानी, दूध या प्रोटीन लॉग नहीं किया गया" else "No food, water, milk, or protein logged yet"
                                )
                            }
                        } else {
                            items(personFoods.take(8), key = { "pf_${it.id}" }) { f ->
                                ActivityStatusCard(
                                    title = "🍽️ ${f.foodName} (${f.quantity} ${FoodUnit.fromRaw(f.unit).labelEn})",
                                    subtitle = "${MealCategory.fromRaw(f.category).labelEn} • ${DateTimeUtils.formatTo12Hour(f.mealTime)} • ${f.recordDate}",
                                    note = "",
                                    statusLabel = if (isHindi) "लॉग" else "Logged",
                                    statusColor = emerald
                                )
                            }
                            items(personWater.take(6), key = { "pw_${it.id}" }) { w ->
                                ActivityStatusCard(
                                    title = "💧 ${w.amountMl} ml (${w.bottleLabel})",
                                    subtitle = "${DateTimeUtils.formatTo12Hour(w.entryTime)} • ${w.recordDate}",
                                    note = "",
                                    statusLabel = "Water",
                                    statusColor = BhindlaSkyAccent
                                )
                            }
                            items(personMilk.take(4), key = { "pm_${it.id}" }) { m ->
                                ActivityStatusCard(
                                    title = "🥛 Milk: ${m.amountMl} ml",
                                    subtitle = "${DateTimeUtils.formatTo12Hour(m.entryTime)} • ${m.recordDate}",
                                    note = if (isViewingFriend) "" else m.notes,
                                    statusLabel = "Milk",
                                    statusColor = BhindlaAmberAccent
                                )
                            }
                            items(personProtein.take(4), key = { "pp_${it.id}" }) { p ->
                                ActivityStatusCard(
                                    title = "💪 ${p.foodName}: ~${"%.1f".format(p.proteinGrams)}g",
                                    subtitle = "${p.quantity} ${p.unit} • ${DateTimeUtils.formatTo12Hour(p.entryTime)}",
                                    note = "",
                                    statusLabel = "Protein",
                                    statusColor = BhindlaMintAccent
                                )
                            }
                        }
                    }

                    if (personSchedules.isEmpty() && personTasks.isEmpty() && personFoods.isEmpty() && personWater.isEmpty() && personMilk.isEmpty() && personProtein.isEmpty() && personSleep.isEmpty() && personEmotions.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Person,
                                title = if (isHindi) "$personDisplayName की कोई गतिविधि नहीं मिली" else "No activity logged by $personDisplayName yet",
                                subtitle = if (isHindi) "जैसे ही वे टास्क, शेड्यूल, पानी या भोजन लॉग करेंगे, यहाँ अलग से दिखेगा।" else "Once tasks, schedules, meals, or water are logged for this period, they appear here."
                            )
                        }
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
private fun ProfessionalComparisonTableCard(
    title: String,
    periodLabel: String,
    linkedCount: Int,
    myColumnLabel: String,
    friendColumnLabel: String,
    isFriendConnected: Boolean,
    rows: List<ComparisonTableRow>,
    isHindi: Boolean,
    onTapMyColumn: () -> Unit,
    onTapFriendColumn: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().testTag("monitor_comparison_table_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = periodLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                    Text(
                        text = "$linkedCount/2",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            // Table Column Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isHindi) "मापदंड" else "Metric",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1.30f)
                )
                Box(
                    modifier = Modifier
                        .weight(0.92f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onTapMyColumn() }
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = myColumnLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(0.94f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isFriendConnected) BhindlaRoseAccent.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable(enabled = isFriendConnected) { onTapFriendColumn() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("comparison_table_friend_header"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = friendColumnLabel.take(10),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isFriendConnected) BhindlaRoseAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (isHindi) "स्थिति" else "Lead",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.84f)
                )
            }

            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Data Rows (Zebra-striped for professional ledger readability)
            rows.forEachIndexed { index, row ->
                val rowBg = if (index % 2 == 0) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.metric,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1.30f)
                    )
                    Text(
                        text = row.myValue,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(0.92f)
                    )
                    Text(
                        text = row.friendValue,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(0.94f)
                    )
                    Box(
                        modifier = Modifier.weight(0.84f),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = row.statusColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = row.statusBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = row.statusColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (index < rows.lastIndex) {
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }

            // Table Footer Note
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isHindi) {
                        "टिप: ऊपर '${friendColumnLabel.take(12)}' के नाम पर टैप करें ताकि उनकी सारी गतिविधि अलग से देख सकें।"
                    } else {
                        "Tip: Tap '${friendColumnLabel.take(14)}' in the table header or card below to inspect their full activity."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun PersonInspectCard(
    name: String,
    subtitle: String,
    actionHint: String,
    progressPct: Int,
    accentColor: Color,
    badgeEmoji: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressRing(
                progress = progressPct / 100f,
                size = 54.dp,
                strokeWidth = 5.dp,
                progressColor = accentColor,
                centerLabel = "$progressPct%"
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "$badgeEmoji $name",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = actionHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open $name details",
                tint = accentColor
            )
        }
    }
}

@Composable
private fun SingleStatPill(
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun SectionHeaderRow(title: String, badge: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun QuietEmptyNote(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun ActivityStatusCard(
    title: String,
    subtitle: String,
    note: String,
    statusLabel: String,
    statusColor: Color
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (note.isNotBlank()) {
                    Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.size(8.dp))
            Surface(shape = RoundedCornerShape(50), color = statusColor.copy(alpha = 0.14f)) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun GoalMiniStatusCard(
    title: String,
    subtitle: String,
    progressPct: Int,
    accentColor: Color
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = "$progressPct%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
            }
            LinearProgressIndicator(
                progress = { progressPct / 100f },
                color = accentColor,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
            )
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
