package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarm.AlarmScheduler
import com.example.alarm.DrinkReminderConfig
import com.example.alarm.DrinkReminderPrefs
import com.example.alarm.DrinkReminderScheduler
import com.example.alarm.DrinkReminderType
import com.example.alarm.LocalRingPeer
import com.example.alarm.NotificationHelper
import com.example.alarm.OfflineDirectRingHub
import com.example.alarm.OfflineDirectRingManager
import com.example.alarm.PendingDrinkLog
import com.example.alarm.RemoteRingDeduper
import com.example.alarm.RemoteRingEligibility
import com.example.alarm.RemoteRingGuardPrefs
import com.example.alarm.RemoteRingListenerService
import com.example.alarm.RemoteRingPushRegistrar
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.DashboardModulePrefs
import com.example.data.local.DashboardModuleVisibility
import com.example.data.local.GoalPlanningPrefs
import com.example.data.local.GoalPlanningSettings
import com.example.data.local.GoalSubtaskEntity
import com.example.data.local.HabitKind
import com.example.data.local.HabitLogEntity
import com.example.data.local.RoutineVersionEntity
import com.example.data.local.TrackedHabit
import com.example.data.model.AlarmRecord
import com.example.data.model.DailySchedule
import com.example.data.model.EmotionRecord
import com.example.data.model.FoodEntry
import com.example.data.model.MilkEntry
import com.example.data.model.MonthlyGoal
import com.example.data.model.NotificationRecord
import com.example.data.model.PeriodRecord
import com.example.data.model.ProteinEntry
import com.example.data.model.RemoteRingRecord
import com.example.data.model.SharedCompletionRecord
import com.example.data.model.SharedSpace
import com.example.data.model.SleepRecord
import com.example.data.model.SleepStatusRecord
import com.example.data.model.SpaceMember
import com.example.data.model.SyllabusSubjectRecord
import com.example.data.model.SyllabusUnit
import com.example.data.model.TaskItem
import com.example.data.model.UserProfile
import com.example.data.model.WaterEntry
import com.example.data.model.WeeklyGoal
import com.example.data.repository.BhindlaRepository
import com.example.ui.theme.MoodOption
import com.example.ui.theme.defaultMoodOptions
import com.example.ui.theme.mergeMoodOptionsFromJson
import com.example.ui.theme.resolveMoodOption
import com.example.ui.theme.serializeMoodOptions
import com.example.util.DailyHealthPlan
import com.example.util.DateTimeUtils
import com.example.util.GoalPlanningEngine
import com.example.util.HealthRecommendationEngine
import com.example.util.HabitCellState
import com.example.util.NetworkMonitor
import com.example.util.RoutineChangeEffectiveMode
import com.example.util.SmartPlannerEngine
import com.example.util.SmartSleepMonitor
import com.example.util.SmartSleepSnapshot
import com.example.util.SyllabusEngine
import com.example.music.MusicTogetherCoordinator
import com.example.music.MusicTogetherUiState
import com.example.watch.WatchTogetherCoordinator
import com.example.watch.WatchTogetherUiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class SyncedThemeBanner(
    val emotionKey: String,
    val colorHex: String,
    val emoji: String,
    val label: String,
    val fromName: String,
    val timestampMillis: Long,
    val isFromPartner: Boolean
)

data class PersonDaySummary(
    val userId: String,
    val displayName: String,
    val gender: String,
    val isSelf: Boolean,
    val tasksDone: Int,
    val tasksTotal: Int,
    val schedulesDone: Int,
    val schedulesTotal: Int,
    val waterMl: Long,
    val waterTargetMl: Long,
    val milkMl: Long,
    val proteinG: Double,
    val proteinTargetG: Long,
    val foodCount: Int,
    val sleepMinutes: Long,
    val latestEmotionKey: String?,
    val latestEmotionEmoji: String?,
    val latestEmotionLabel: String?,
    val latestEmotionTime: String?,
    val liveSleepState: String?,
    val overallProgress: Float
)

data class BhindlaUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val profile: UserProfile? = null,
    val spaces: List<SharedSpace> = emptyList(),
    val members: List<SpaceMember> = emptyList(),
    // Personal records
    val schedules: List<DailySchedule> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val monthlyGoals: List<MonthlyGoal> = emptyList(),
    val weeklyGoals: List<WeeklyGoal> = emptyList(),
    val syllabusSubjects: List<SyllabusSubjectRecord> = emptyList(),
    val foodEntries: List<FoodEntry> = emptyList(),
    val milkEntries: List<MilkEntry> = emptyList(),
    val proteinEntries: List<ProteinEntry> = emptyList(),
    val waterEntries: List<WaterEntry> = emptyList(),
    val sleepRecords: List<SleepRecord> = emptyList(),
    val alarms: List<AlarmRecord> = emptyList(),
    val alarmHistory: List<AlarmHistoryEntity> = emptyList(),
    val emotions: List<EmotionRecord> = emptyList(),
    val periods: List<PeriodRecord> = emptyList(),
    // Shared space records (for Admin / Monitor Dashboard)
    val sharedSchedules: List<DailySchedule> = emptyList(),
    val sharedTasks: List<TaskItem> = emptyList(),
    val sharedMonthlyGoals: List<MonthlyGoal> = emptyList(),
    val sharedWeeklyGoals: List<WeeklyGoal> = emptyList(),
    val sharedSyllabusSubjects: List<SyllabusSubjectRecord> = emptyList(),
    val sharedCompletions: List<SharedCompletionRecord> = emptyList(),
    val sharedFood: List<FoodEntry> = emptyList(),
    val sharedMilk: List<MilkEntry> = emptyList(),
    val sharedProtein: List<ProteinEntry> = emptyList(),
    val sharedWater: List<WaterEntry> = emptyList(),
    val sharedSleep: List<SleepRecord> = emptyList(),
    val sharedEmotions: List<EmotionRecord> = emptyList(),
    val sharedPeriods: List<PeriodRecord> = emptyList(),
    val sharedNotifications: List<NotificationRecord> = emptyList(),
    val remoteRings: List<RemoteRingRecord> = emptyList(),
    val localDeviceId: String = "",
    val offlineCachedCount: Int = 0,
    val pendingSyncCount: Int = 0,
    val previewEmotion: String? = null,
    val savedMoodPreference: String = "DEFAULT",
    val moodOptions: List<MoodOption> = defaultMoodOptions(),
    val showEmotionLabels: Boolean = true,
    // Real-time Partner Emotion Theme Sync (Online Firestore + Offline Wi-Fi/Hotspot)
    val syncPartnerMoodTheme: Boolean = true,
    val lastLocalMoodTapMillis: Long = 0L,
    val offlinePartnerMoodSync: SyncedThemeBanner? = null,
    // Smart Sleep & Wake-Up Mode (100% on-device detection, private by default)
    val smartSleep: SmartSleepSnapshot = SmartSleepSnapshot(),
    val sharedSleepStatuses: List<SleepStatusRecord> = emptyList(),
    // Offline-First & Zero-Internet Wi-Fi/Hotspot Direct Ring State
    val isOnline: Boolean = true,
    val localIpAddress: String = "",
    val discoveredLocalPeers: List<LocalRingPeer> = emptyList(),
    val savedManualPeerIp: String = "",
    val activeOfflineRingId: String? = null,
    // Watch Together + Screen Share + Live WhatsApp-Style Video Call
    val watchTogether: WatchTogetherUiState = WatchTogetherUiState(),
    // Divyadristhi Music Together (Ad-Free Low-Data Synced Background Audio)
    val musicTogether: MusicTogetherUiState = MusicTogetherUiState(),
    // Goal Planning, Carry-Forward & Reminder Settings
    val planningSettings: GoalPlanningSettings = GoalPlanningSettings(),
    val carryForwardBannerMessage: String? = null,
    // Home Module Visibility Preferences (Health, Sleep & Alarms toggles)
    val dashboardModules: DashboardModuleVisibility = DashboardModuleVisibility(),
    // Custom Water & Milk Notification Reminders
    val waterReminder: DrinkReminderConfig = DrinkReminderConfig.defaultFor(DrinkReminderType.WATER),
    val milkReminder: DrinkReminderConfig = DrinkReminderConfig.defaultFor(DrinkReminderType.MILK),
    // Background Remote Ring: Event-Only Silent FCM Push (default, zero notification) + optional Wi-Fi standby
    val remoteRingGuardEnabled: Boolean = false,
    val remoteRingGuardRunning: Boolean = false,
    val fcmTokenReady: Boolean = false,
    val fcmTokenSynced: Boolean = false,
    // Smart Personal Planner (offline-first Room streams for habit grid, timing history & goal subtasks)
    val habitLogs: List<HabitLogEntity> = emptyList(),
    val routineVersions: List<RoutineVersionEntity> = emptyList(),
    val goalSubtasks: List<GoalSubtaskEntity> = emptyList(),
    // Timeless Habits (configured in Settings, shown in Schedule with Tick/Cross only)
    val trackedHabits: List<TrackedHabit> = emptyList(),
    val trackedHabitMarks: Map<String, String> = emptyMap()
) {
    val activeSpace: SharedSpace?
        get() = spaces.firstOrNull { it.id == profile?.activeSpaceId } ?: spaces.firstOrNull()

    val activeSentRing: RemoteRingRecord?
        get() {
            val nowSec = System.currentTimeMillis() / 1000L
            return remoteRings.firstOrNull { ring ->
                ring.status == "RINGING" &&
                    ring.senderDeviceId == localDeviceId &&
                    (ring.createdAt == null || (nowSec - ring.createdAt.seconds) <= 180L)
            }
        }

    val latestRemoteRing: RemoteRingRecord?
        get() = remoteRings.firstOrNull()

    val latestPartnerEmotion: EmotionRecord?
        get() {
            val myUid = profile?.userId.orEmpty()
            return sharedEmotions
                .filter { it.userId.isNotBlank() && it.userId != myUid }
                .maxByOrNull { it.createdAt?.toDate()?.time ?: 0L }
        }

    val activePartnerThemeBanner: SyncedThemeBanner?
        get() {
            if (!syncPartnerMoodTheme) return null
            val ownLatestMillis = maxOf(
                lastLocalMoodTapMillis,
                emotions.maxOfOrNull { it.createdAt?.toDate()?.time ?: 0L } ?: 0L
            )
            val cloudCandidate = latestPartnerEmotion?.let { rec ->
                val ts = rec.createdAt?.toDate()?.time ?: 0L
                if (ts > ownLatestMillis) {
                    val resolved = resolveMoodOption(rec.emotion, moodOptions)
                    SyncedThemeBanner(
                        emotionKey = rec.emotion,
                        colorHex = rec.moodColorHex.ifBlank { resolved.colorHex },
                        emoji = rec.moodEmoji.ifBlank { resolved.emoji },
                        label = rec.moodLabel.ifBlank { resolved.labelEn },
                        fromName = rec.authorName.ifBlank { connectedPersonName ?: "Connected Member" },
                        timestampMillis = ts,
                        isFromPartner = true
                    )
                } else null
            }
            val offlineCandidate = offlinePartnerMoodSync?.takeIf { it.timestampMillis > ownLatestMillis }
            return listOfNotNull(cloudCandidate, offlineCandidate).maxByOrNull { it.timestampMillis }
        }

    val activeEmotion: String
        get() {
            activePartnerThemeBanner?.let { return it.emotionKey }
            return when {
                !previewEmotion.isNullOrBlank() -> previewEmotion
                emotions.isNotEmpty() -> profile?.currentEmotion
                    ?: emotions.maxByOrNull { it.createdAt?.seconds ?: 0L }?.emotion
                    ?: savedMoodPreference
                savedMoodPreference != "DEFAULT" -> savedMoodPreference
                else -> "DEFAULT"
            }
        }

    val activeMoodOverrideHex: String?
        get() = activePartnerThemeBanner?.colorHex?.takeIf { it.isNotBlank() }

    val todayWaterMl: Long
        get() = waterEntries.filter { it.recordDate == DateTimeUtils.todayDate() }.sumOf { it.amountMl }

    val todayMilkMl: Long
        get() = milkEntries.filter { it.recordDate == DateTimeUtils.todayDate() }.sumOf { it.amountMl }

    val todayProteinG: Double
        get() = proteinEntries.filter { it.recordDate == DateTimeUtils.todayDate() }.sumOf { it.proteinGrams }

    val todayScheduleProgress: Float
        get() {
            val today = schedules.filter {
                it.recordDate == DateTimeUtils.todayDate() ||
                    it.repeatDays.contains(DateTimeUtils.currentDayOfWeekOneToSeven().toLong())
            }
            if (today.isEmpty()) return 0f
            return today.count { it.status == "COMPLETED" }.toFloat() / today.size
        }

    val todayTaskProgress: Float
        get() {
            val today = tasks.filter { it.recordDate == DateTimeUtils.todayDate() }
            if (today.isEmpty()) return 0f
            return today.count { it.status == "COMPLETED" }.toFloat() / today.size
        }

    val dailyHealthPlan: DailyHealthPlan
        get() = HealthRecommendationEngine.calculate(
            heightCm = profile?.heightCm ?: 165.0,
            weightKg = profile?.weightKg ?: 60.0,
            age = profile?.age ?: 25L,
            gender = profile?.gender ?: "UNSPECIFIED"
        )

    val overallDailyProgress: Float
        get() {
            val targetWater = (profile?.waterTargetMl ?: dailyHealthPlan.recommendedWaterMl).coerceAtLeast(250L).toFloat()
            val waterPct = (todayWaterMl / targetWater).coerceIn(0f, 1f)
            val targetProtein = (profile?.proteinTargetG ?: dailyHealthPlan.recommendedProteinG).coerceAtLeast(10L).toFloat()
            val proteinPct = (todayProteinG.toFloat() / targetProtein).coerceIn(0f, 1f)
            val sleepToday = sleepRecords.firstOrNull { it.recordDate == DateTimeUtils.todayDate() }
            val sleepPct = ((sleepToday?.durationMinutes ?: 0L) / 480f).coerceIn(0f, 1f)
            return ((todayScheduleProgress + todayTaskProgress + waterPct + proteinPct + sleepPct) / 5f).coerceIn(0f, 1f)
        }

    val myTodaySummary: PersonDaySummary
        get() {
            val today = DateTimeUtils.todayDate()
            val dow = DateTimeUtils.currentDayOfWeekOneToSeven().toLong()
            val todayTasks = tasks.filter { it.recordDate == today }
            val todayScheds = schedules.filter { it.recordDate == today || it.repeatDays.contains(dow) }
            val sleepToday = sleepRecords.firstOrNull { it.recordDate == today }
            val latestEmo = emotions.firstOrNull()
            val resolvedEmo = latestEmo?.let { resolveMoodOption(it.emotion, moodOptions) }
            return PersonDaySummary(
                userId = profile?.userId.orEmpty(),
                displayName = profile?.displayName?.ifBlank { "You" } ?: "You",
                gender = profile?.gender ?: "UNSPECIFIED",
                isSelf = true,
                tasksDone = todayTasks.count { it.status == "COMPLETED" },
                tasksTotal = todayTasks.size,
                schedulesDone = todayScheds.count { it.status == "COMPLETED" },
                schedulesTotal = todayScheds.size,
                waterMl = todayWaterMl,
                waterTargetMl = profile?.waterTargetMl ?: dailyHealthPlan.recommendedWaterMl,
                milkMl = todayMilkMl,
                proteinG = todayProteinG,
                proteinTargetG = profile?.proteinTargetG ?: dailyHealthPlan.recommendedProteinG,
                foodCount = foodEntries.count { it.recordDate == today },
                sleepMinutes = sleepToday?.durationMinutes ?: 0L,
                latestEmotionKey = latestEmo?.emotion,
                latestEmotionEmoji = latestEmo?.moodEmoji?.ifBlank { resolvedEmo?.emoji } ?: resolvedEmo?.emoji,
                latestEmotionLabel = latestEmo?.moodLabel?.ifBlank { resolvedEmo?.labelEn } ?: resolvedEmo?.labelEn,
                latestEmotionTime = latestEmo?.entryTime,
                liveSleepState = smartSleep.state,
                overallProgress = overallDailyProgress
            )
        }

    val partnerTodaySummaries: List<PersonDaySummary>
        get() {
            val myUid = profile?.userId.orEmpty()
            val today = DateTimeUtils.todayDate()
            val dow = DateTimeUtils.currentDayOfWeekOneToSeven().toLong()

            val partnerIds = linkedSetOf<String>()
            members.filter { it.userId.isNotBlank() && it.userId != myUid }.forEach { partnerIds.add(it.userId) }
            sharedTasks.filter { it.userId.isNotBlank() && it.userId != myUid }.forEach { partnerIds.add(it.userId) }
            sharedSchedules.filter { it.userId.isNotBlank() && it.userId != myUid }.forEach { partnerIds.add(it.userId) }
            sharedWater.filter { it.userId.isNotBlank() && it.userId != myUid }.forEach { partnerIds.add(it.userId) }
            sharedFood.filter { it.userId.isNotBlank() && it.userId != myUid }.forEach { partnerIds.add(it.userId) }
            sharedMilk.filter { it.userId.isNotBlank() && it.userId != myUid }.forEach { partnerIds.add(it.userId) }
            sharedProtein.filter { it.userId.isNotBlank() && it.userId != myUid }.forEach { partnerIds.add(it.userId) }
            sharedSleep.filter { it.userId.isNotBlank() && it.userId != myUid }.forEach { partnerIds.add(it.userId) }
            sharedEmotions.filter { it.userId.isNotBlank() && it.userId != myUid }.forEach { partnerIds.add(it.userId) }

            return partnerIds.map { uid ->
                val member = members.firstOrNull { it.userId == uid }
                val pTasks = sharedTasks.filter { it.userId == uid && it.recordDate == today }
                val pScheds = sharedSchedules.filter { it.userId == uid && (it.recordDate == today || it.repeatDays.contains(dow)) }
                val pWater = sharedWater.filter { it.userId == uid && it.recordDate == today }.sumOf { it.amountMl }
                val pMilk = sharedMilk.filter { it.userId == uid && it.recordDate == today }.sumOf { it.amountMl }
                val pProtein = sharedProtein.filter { it.userId == uid && it.recordDate == today }.sumOf { it.proteinGrams }
                val pFood = sharedFood.count { it.userId == uid && it.recordDate == today }
                val pSleep = sharedSleep.firstOrNull { it.userId == uid && it.recordDate == today }
                val pEmo = sharedEmotions.firstOrNull { it.userId == uid }
                val pLiveSleep = sharedSleepStatuses.firstOrNull { it.userId == uid }
                val fallbackName = member?.displayName?.takeIf { it.isNotBlank() }
                    ?: activeSpace?.takeIf { it.ownerId == uid }?.ownerName?.takeIf { it.isNotBlank() }
                    ?: pTasks.firstOrNull()?.authorName?.takeIf { it.isNotBlank() }
                    ?: pScheds.firstOrNull()?.authorName?.takeIf { it.isNotBlank() }
                    ?: pEmo?.authorName?.takeIf { it.isNotBlank() }
                    ?: sharedWater.firstOrNull { it.userId == uid }?.authorName?.takeIf { it.isNotBlank() }
                    ?: "Connected Member"
                val gender = member?.gender ?: "UNSPECIFIED"
                val defaultWaterTarget = if (gender == "MALE") 2800L else 2300L
                val defaultProteinTarget = if (gender == "MALE") 70L else 55L
                val schedPct = if (pScheds.isEmpty()) 0f else pScheds.count { it.status == "COMPLETED" }.toFloat() / pScheds.size
                val taskPct = if (pTasks.isEmpty()) 0f else pTasks.count { it.status == "COMPLETED" }.toFloat() / pTasks.size
                val waterPct = (pWater.toFloat() / defaultWaterTarget.toFloat()).coerceIn(0f, 1f)
                val proteinPct = (pProtein.toFloat() / defaultProteinTarget.toFloat()).coerceIn(0f, 1f)
                val sleepPct = ((pSleep?.durationMinutes ?: 0L) / 480f).coerceIn(0f, 1f)
                val overall = ((schedPct + taskPct + waterPct + proteinPct + sleepPct) / 5f).coerceIn(0f, 1f)
                val resolvedEmo = pEmo?.let { resolveMoodOption(it.emotion, moodOptions) }

                PersonDaySummary(
                    userId = uid,
                    displayName = fallbackName.ifBlank { "Connected Member" },
                    gender = gender,
                    isSelf = false,
                    tasksDone = pTasks.count { it.status == "COMPLETED" },
                    tasksTotal = pTasks.size,
                    schedulesDone = pScheds.count { it.status == "COMPLETED" },
                    schedulesTotal = pScheds.size,
                    waterMl = pWater,
                    waterTargetMl = defaultWaterTarget,
                    milkMl = pMilk,
                    proteinG = pProtein,
                    proteinTargetG = defaultProteinTarget,
                    foodCount = pFood,
                    sleepMinutes = pSleep?.durationMinutes ?: 0L,
                    latestEmotionKey = pEmo?.emotion,
                    latestEmotionEmoji = pEmo?.moodEmoji?.ifBlank { resolvedEmo?.emoji } ?: resolvedEmo?.emoji,
                    latestEmotionLabel = pEmo?.moodLabel?.ifBlank { resolvedEmo?.labelEn } ?: resolvedEmo?.labelEn,
                    latestEmotionTime = pEmo?.entryTime,
                    liveSleepState = pLiveSleep?.state,
                    overallProgress = overall
                )
            }
        }

    val primaryPartnerSummary: PersonDaySummary?
        get() = partnerTodaySummaries.firstOrNull()

    val connectedPersonName: String?
        get() {
            val myUid = profile?.userId.orEmpty()
            val fromSummary = primaryPartnerSummary?.displayName
                ?.takeIf { it.isNotBlank() && it != "Connected Member" }
            if (!fromSummary.isNullOrBlank()) return fromSummary
            val fromMembers = members.firstOrNull { it.userId.isNotBlank() && it.userId != myUid }
                ?.displayName?.takeIf { it.isNotBlank() }
            if (!fromMembers.isNullOrBlank()) return fromMembers
            val space = activeSpace
            if (space != null && space.ownerId != myUid && !space.ownerName.isNullOrBlank()) {
                return space.ownerName
            }
            return discoveredLocalPeers.firstOrNull()?.displayName?.takeIf { it.isNotBlank() }
        }

    val friendUserId: String?
        get() {
            val myUid = profile?.userId.orEmpty()
            val fromMember = members.firstOrNull { it.userId.isNotBlank() && it.userId != myUid }?.userId
            if (!fromMember.isNullOrBlank()) return fromMember
            val fromSpace = activeSpace?.memberUids?.firstOrNull { it.isNotBlank() && it != myUid }
            if (!fromSpace.isNullOrBlank()) return fromSpace
            return sharedSchedules.firstOrNull { it.userId.isNotBlank() && it.userId != myUid }?.userId
                ?: sharedTasks.firstOrNull { it.userId.isNotBlank() && it.userId != myUid }?.userId
        }

    val isFriendConnected: Boolean
        get() = activeSpace != null && ((activeSpace?.memberUids?.size ?: 0) >= 2 || !friendUserId.isNullOrBlank())

    val friendDisplayName: String
        get() = connectedPersonName?.takeIf { it.isNotBlank() } ?: "Friend"
}

class BhindlaViewModel(
    private val repository: BhindlaRepository,
    val currentUserId: String,
    private val preferredConnectionMode: String,
    private val appContext: Context,
    val isPreviewMode: Boolean = false
) : ViewModel() {

    private val _uiState = MutableStateFlow(BhindlaUiState())
    val uiState: StateFlow<BhindlaUiState> = _uiState.asStateFlow()

    private val seenSharedNotifIds = mutableSetOf<String>()
    private var initialSharedNotifsLoaded = false

    private val seenPartnerEmotionIds = mutableSetOf<String>()
    private var initialSharedEmotionsLoaded = false

    private val handledRemoteRingIds = mutableSetOf<String>()
    private var initialRemoteRingsLoaded = false
    private var activeIncomingRemoteRingId: String? = null
    private var carryForwardEvaluationInFlight = false

    private val moodPrefs by lazy {
        appContext.getSharedPreferences("bhindla_mood_prefs", Context.MODE_PRIVATE)
    }

    private val localDeviceId: String by lazy {
        val prefs = appContext.getSharedPreferences("bhindla_device_prefs", Context.MODE_PRIVATE)
        val existing = prefs.getString("device_id", null)
        if (!existing.isNullOrBlank()) existing
        else {
            val fresh = UUID.randomUUID().toString().take(36)
            prefs.edit().putString("device_id", fresh).apply()
            fresh
        }
    }

    private val networkMonitor: NetworkMonitor by lazy {
        NetworkMonitor(appContext)
    }

    private val vmHubOwner = "bhindla_viewmodel_${System.identityHashCode(this)}"

    private val offlineDirectRingManager: OfflineDirectRingManager by lazy {
        OfflineDirectRingHub.ensureManager(
            context = appContext,
            userId = currentUserId,
            localDeviceId = localDeviceId
        )
    }

    private val smartSleepMonitor: SmartSleepMonitor by lazy {
        SmartSleepMonitor(
            appContext = appContext,
            onStateSnapshotChanged = { snap ->
                _uiState.update { it.copy(smartSleep = snap) }
            },
            onAutoSleepDetected = { approxStartMillis ->
                handleAutoSleepDetected(approxStartMillis)
            },
            onAutoWakeUpDetected = { sleepStartMillis, wakeMillis ->
                handleAutoWakeUpDetected(sleepStartMillis, wakeMillis)
            }
        )
    }

    val watchCoordinator: WatchTogetherCoordinator by lazy {
        WatchTogetherCoordinator(
            appContext = appContext,
            repository = repository,
            currentUserId = currentUserId,
            scope = viewModelScope,
            profileProvider = { _uiState.value.profile },
            spaceProvider = { _uiState.value.activeSpace },
            onFeedback = { msg ->
                _uiState.update { it.copy(snackbarMessage = msg) }
            }
        )
    }

    val musicCoordinator: MusicTogetherCoordinator by lazy {
        MusicTogetherCoordinator(
            appContext = appContext,
            repository = repository,
            currentUserId = currentUserId,
            scope = viewModelScope,
            profileProvider = { _uiState.value.profile },
            spaceProvider = { _uiState.value.activeSpace },
            onFeedback = { msg ->
                _uiState.update { it.copy(snackbarMessage = msg) }
            }
        )
    }

    private val foregroundCollectorJobs = mutableListOf<Job>()
    private var smartSleepTickerJob: Job? = null
    private var isAppInForeground = true

    init {
        val savedMood = runCatching { moodPrefs.getString("active_mood", "DEFAULT") ?: "DEFAULT" }.getOrDefault("DEFAULT")
        val savedCustomJson = runCatching { moodPrefs.getString("custom_emotions_json", "") }.getOrDefault("")
        val savedShowLabels = runCatching { moodPrefs.getBoolean("show_emotion_labels", true) }.getOrDefault(true)
        val savedSyncPartnerTheme = runCatching { moodPrefs.getBoolean("sync_partner_mood_theme", true) }.getOrDefault(true)
        val savedPlanningSettings = runCatching {
            GoalPlanningPrefs.load(appContext, currentUserId)
        }.getOrDefault(GoalPlanningSettings())
        val savedModules = runCatching {
            DashboardModulePrefs.load(appContext, currentUserId)
        }.getOrDefault(DashboardModuleVisibility())
        val savedWaterReminder = runCatching {
            DrinkReminderPrefs.load(appContext, currentUserId, DrinkReminderType.WATER)
        }.getOrDefault(DrinkReminderConfig.defaultFor(DrinkReminderType.WATER))
        val savedMilkReminder = runCatching {
            DrinkReminderPrefs.load(appContext, currentUserId, DrinkReminderType.MILK)
        }.getOrDefault(DrinkReminderConfig.defaultFor(DrinkReminderType.MILK))
        val savedTrackedHabits = runCatching {
            GoalPlanningPrefs.loadTrackedHabits(appContext, currentUserId)
        }.getOrDefault(emptyList())
        val savedTrackedHabitMarks = runCatching {
            GoalPlanningPrefs.loadTrackedHabitMarks(appContext, currentUserId)
        }.getOrDefault(emptyMap())
        runCatching { DrinkReminderPrefs.setActiveUserId(appContext, currentUserId) }
        _uiState.update {
            it.copy(
                localDeviceId = localDeviceId,
                savedMoodPreference = savedMood,
                moodOptions = mergeMoodOptionsFromJson(savedCustomJson),
                showEmotionLabels = savedShowLabels,
                syncPartnerMoodTheme = savedSyncPartnerTheme,
                smartSleep = runCatching { smartSleepMonitor.readSnapshot() }.getOrDefault(SmartSleepSnapshot()),
                isOnline = runCatching { networkMonitor.isOnline.value }.getOrDefault(true),
                localIpAddress = runCatching { networkMonitor.localIpAddress.value }.getOrDefault(""),
                savedManualPeerIp = runCatching { offlineDirectRingManager.savedManualIp.value }.getOrDefault(""),
                planningSettings = savedPlanningSettings,
                dashboardModules = savedModules,
                waterReminder = savedWaterReminder,
                milkReminder = savedMilkReminder,
                remoteRingGuardEnabled = RemoteRingGuardPrefs.isEnabled(appContext),
                remoteRingGuardRunning = RemoteRingGuardPrefs.serviceRunning.value,
                fcmTokenReady = RemoteRingGuardPrefs.getFcmToken(appContext).isNotBlank(),
                fcmTokenSynced = RemoteRingGuardPrefs.isFcmTokenSynced(appContext),
                trackedHabits = savedTrackedHabits,
                trackedHabitMarks = savedTrackedHabitMarks
            )
        }
        runCatching { NotificationHelper.ensureChannels(appContext) }
        if (isPreviewMode) {
            seedPreviewModeData()
        } else {
        runCatching { DrinkReminderScheduler.rescheduleAllEnabled(appContext) }
        DrinkReminderScheduler.onDrinkLoggedFromNotification = { pending ->
            handlePendingDrinkLog(pending)
        }
        runCatching {
            DrinkReminderPrefs.drainPendingLogs(appContext).forEach { pending ->
                handlePendingDrinkLog(pending)
            }
        }
        runCatching {
            if (savedPlanningSettings.dailyPlanningReminderEnabled) {
                AlarmScheduler.scheduleDailyPlanningReminder(
                    appContext,
                    savedPlanningSettings.dailyPlanningReminderHour,
                    savedPlanningSettings.dailyPlanningReminderMinute,
                    true
                )
            }
        }
        runCatching { networkMonitor.start() }
        runCatching {
            RemoteRingGuardPrefs.saveContext(
                context = appContext,
                userId = currentUserId,
                localDeviceId = localDeviceId,
                displayName = _uiState.value.profile?.displayName ?: "Bhindla User",
                sharedSpaceId = _uiState.value.activeSpace?.id.orEmpty(),
                inviteCode = _uiState.value.activeSpace?.inviteCode.orEmpty()
            )
            OfflineDirectRingHub.onMoodSyncReceived = { emotionKey, moodColorHex, moodEmoji, moodLabel, senderName ->
                if (_uiState.value.syncPartnerMoodTheme) {
                    val resolved = resolveMoodOption(emotionKey, _uiState.value.moodOptions)
                    val finalEmoji = moodEmoji.ifBlank { resolved.emoji }
                    val finalLabel = moodLabel.ifBlank { resolved.labelEn }
                    val finalHex = moodColorHex.ifBlank { resolved.colorHex }
                    val nowMs = System.currentTimeMillis()
                    _uiState.update {
                        it.copy(
                            previewEmotion = null,
                            offlinePartnerMoodSync = SyncedThemeBanner(
                                emotionKey = emotionKey,
                                colorHex = finalHex,
                                emoji = finalEmoji,
                                label = finalLabel,
                                fromName = senderName,
                                timestampMillis = nowMs,
                                isFromPartner = true
                            ),
                            snackbarMessage = "🎨 $senderName tapped $finalEmoji $finalLabel — Theme synced!"
                        )
                    }
                }
            }
            OfflineDirectRingHub.retain(vmHubOwner, appContext, currentUserId, localDeviceId)
            // Stop any previously auto-started foreground standby service so NO persistent notification shows by default.
            if (RemoteRingGuardPrefs.isEnabled(appContext)) {
                RemoteRingListenerService.startIfEnabled(appContext)
            } else {
                RemoteRingListenerService.stop(appContext)
            }
            RemoteRingPushRegistrar.syncTokenIfSignedIn(appContext)
        }
        runCatching { smartSleepMonitor.start() }
        viewModelScope.launch {
            runCatching { repository.ensureUserProfile(preferredConnectionMode) }
                .onFailure { Log.w("BhindlaVM", "ensureUserProfile failed: ${it.message}") }
            if (NetworkMonitor.isOnlineNow(appContext)) {
                runCatching { repository.flushPendingSyncQueue(currentUserId) }
            }
        }
        startOfflineMonitors()
        startLocalRoomCollectors()
        startCollectors()
        startSmartSleepTicker()
        runCatching { watchCoordinator.startObserving() }
            .onFailure { Log.w("BhindlaVM", "watchCoordinator startObserving failed: ${it.message}") }
        viewModelScope.launch {
            watchCoordinator.state.collect { watchState ->
                _uiState.update { it.copy(watchTogether = watchState) }
            }
        }
        runCatching { musicCoordinator.startObserving() }
            .onFailure { Log.w("BhindlaVM", "musicCoordinator startObserving failed: ${it.message}") }
        viewModelScope.launch {
            musicCoordinator.state.collect { musicState ->
                _uiState.update { it.copy(musicTogether = musicState) }
            }
        }
        }
    }

    private fun seedPreviewModeData() {
        val today = DateTimeUtils.todayDate()
        val (year, month) = GoalPlanningEngine.extractYearMonth(today)
        val prevDay1 = GoalPlanningEngine.addDaysIso(today, -1)
        val prevDay2 = GoalPlanningEngine.addDaysIso(today, -2)
        val prevDay3 = GoalPlanningEngine.addDaysIso(today, -3)
        val sampleSchedules = listOf(
            DailySchedule(
                id = "prev_wake",
                userId = currentUserId,
                authorName = "Preview User",
                recordDate = today,
                title = "Wake Up & Hydrate",
                description = "Drink warm water after waking up",
                startTime = "05:30 AM",
                endTime = "06:00 AM",
                status = "COMPLETED",
                repeatDays = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
                planningScope = "PERSONAL",
                category = "HEALTH"
            ),
            DailySchedule(
                id = "prev_common_walk",
                userId = currentUserId,
                authorName = "Preview User",
                recordDate = today,
                title = "Morning Walk (Common)",
                description = "Shared daily walk target",
                startTime = "06:30 AM",
                endTime = "07:15 AM",
                status = "PENDING",
                repeatDays = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
                planningScope = "COMMON",
                category = "FITNESS"
            ),
            DailySchedule(
                id = "prev_study",
                userId = currentUserId,
                authorName = "Preview User",
                recordDate = today,
                title = "Focus Study Session",
                description = "Revise key notes & practice",
                startTime = "06:00 PM",
                endTime = "07:30 PM",
                status = "PENDING",
                repeatDays = listOf(1L, 2L, 3L, 4L, 5L, 6L),
                planningScope = "PERSONAL",
                category = "STUDY"
            )
        )
        GoalPlanningPrefs.saveHabitKind(appContext, currentUserId, "prev_wake", "Wake Up & Hydrate", HabitKind.ROUTINE)
        val sampleLogs = listOf(
            HabitLogEntity(currentUserId, "prev_wake", today, "COMPLETED"),
            HabitLogEntity(currentUserId, "prev_wake", prevDay1, "COMPLETED"),
            HabitLogEntity(currentUserId, "prev_wake", prevDay2, "COMPLETED"),
            HabitLogEntity(currentUserId, "prev_common_walk", prevDay1, "COMPLETED"),
            HabitLogEntity(currentUserId, "prev_common_walk", prevDay2, "NOT_COMPLETED"),
            HabitLogEntity(currentUserId, "prev_study", prevDay1, "COMPLETED"),
            HabitLogEntity(currentUserId, "prev_study", prevDay3, "COMPLETED")
        )
        val sampleTasks = listOf(
            TaskItem(
                id = "prev_t1",
                userId = currentUserId,
                authorName = "Preview User",
                recordDate = today,
                title = "Complete English Assignment",
                description = "Finish chapters 3 & 4 notes",
                dueTime = "05:00 PM",
                priority = "HIGH",
                status = "PENDING",
                category = "STUDY",
                planningScope = "PERSONAL"
            ),
            TaskItem(
                id = "prev_t2",
                userId = currentUserId,
                authorName = "Preview User",
                recordDate = today,
                title = "Buy Fresh Fruits & Milk",
                dueTime = "07:00 PM",
                priority = "MEDIUM",
                status = "COMPLETED",
                category = "HEALTH",
                planningScope = "PERSONAL",
                completedDate = today
            )
        )
        val sampleGoals = listOf(
            MonthlyGoal(
                id = "prev_g1",
                userId = currentUserId,
                authorName = "Preview User",
                recordDate = today,
                title = "Finish English Book",
                category = "STUDY",
                targetYear = year.toLong(),
                targetMonth = month.toLong(),
                startDate = GoalPlanningEngine.monthDateRange(year, month).first,
                endDate = GoalPlanningEngine.monthDateRange(year, month).second,
                targetValue = 100.0,
                completedValue = 45.0,
                unitLabel = "%",
                priority = "HIGH",
                status = "IN_PROGRESS",
                planningScope = "PERSONAL"
            )
        )
        val previewTrackedHabits = _uiState.value.trackedHabits.ifEmpty {
            listOf(
                TrackedHabit(id = "habit_no_fastfood", title = "No Fast Food", kind = HabitKind.QUIT, active = true),
                TrackedHabit(id = "habit_no_anger", title = "No Anger", kind = HabitKind.QUIT, active = true),
                TrackedHabit(id = "habit_read_pages", title = "Read 10 Pages", kind = HabitKind.BUILD, active = true)
            )
        }
        val previewHabitMarks = _uiState.value.trackedHabitMarks.ifEmpty {
            mapOf(
                GoalPlanningPrefs.trackedHabitMarkKey("habit_no_fastfood", prevDay1) to "COMPLETED",
                GoalPlanningPrefs.trackedHabitMarkKey("habit_no_fastfood", prevDay2) to "NOT_COMPLETED",
                GoalPlanningPrefs.trackedHabitMarkKey("habit_no_anger", today) to "COMPLETED",
                GoalPlanningPrefs.trackedHabitMarkKey("habit_read_pages", prevDay1) to "COMPLETED"
            )
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                profile = UserProfile(
                    id = currentUserId,
                    userId = currentUserId,
                    displayName = "Preview User",
                    email = "preview@local.mode",
                    language = "en",
                    themeMode = "system"
                ),
                schedules = sampleSchedules,
                habitLogs = sampleLogs,
                tasks = sampleTasks,
                monthlyGoals = sampleGoals,
                trackedHabits = previewTrackedHabits,
                trackedHabitMarks = previewHabitMarks,
                isOnline = true
            )
        }
    }

    /**
     * Lifecycle-aware battery saver called from MainActivity ON_START / ON_STOP.
     * Pauses Firestore listeners and background polling when app is backgrounded (keeping active calls & music intact),
     * and resumes + flushes pending offline writes on foreground return.
     */
    fun onAppForegroundChanged(inForeground: Boolean) {
        if (isAppInForeground == inForeground) return
        isAppInForeground = inForeground
        if (isPreviewMode) return
        runCatching { smartSleepMonitor.setAppForeground(inForeground) }
        runCatching { watchCoordinator.setAppForeground(inForeground) }
        runCatching { musicCoordinator.setAppForeground(inForeground) }
        runCatching { OfflineDirectRingHub.setLowPowerMode(!inForeground) }
        if (inForeground) {
            if (foregroundCollectorJobs.isEmpty()) {
                startCollectors()
            }
            startSmartSleepTicker()
            smartSleepMonitor.evaluateAutoTransitions()
            if (NetworkMonitor.isOnlineNow(appContext)) {
                viewModelScope.launch {
                    val flushed = runCatching { repository.flushPendingSyncQueue(currentUserId) }.getOrDefault(0)
                    if (flushed > 0) {
                        Log.i("BhindlaVM", "Auto-synced $flushed offline queued items on resume")
                    }
                }
            }
        } else {
            stopForegroundCollectors()
            smartSleepTickerJob?.cancel()
            smartSleepTickerJob = null
        }
    }

    private fun stopForegroundCollectors() {
        foregroundCollectorJobs.forEach { it.cancel() }
        foregroundCollectorJobs.clear()
    }

    private fun startLocalRoomCollectors() {
        // Lightweight local SQLite Room flows stay fast & zero-network even when completely offline
        viewModelScope.launch {
            repository.observeLocalAlarmHistory().catch { }.collect { list ->
                _uiState.update { it.copy(alarmHistory = list) }
            }
        }
        viewModelScope.launch {
            repository.observeOfflineCachedCount(currentUserId).catch { }.collect { cnt ->
                _uiState.update { it.copy(offlineCachedCount = cnt) }
            }
        }
        viewModelScope.launch {
            repository.observePendingSyncCount(currentUserId).catch { }.collect { cnt ->
                _uiState.update { it.copy(pendingSyncCount = cnt) }
            }
        }
        viewModelScope.launch {
            repository.observeLocalCachedSyllabus(currentUserId).catch { }.collect { cached ->
                val ownLocal = cached.filter { it.userId == currentUserId }
                val sharedLocal = cached.filter { it.userId != currentUserId || it.planningScope == "COMMON" }
                _uiState.update { state ->
                    // Merge Room offline subjects so offline creations/edits render instantaneously
                    val mergedOwn = (ownLocal + state.syllabusSubjects).distinctBy { it.id }
                    val mergedShared = (sharedLocal + state.sharedSyllabusSubjects).distinctBy { it.id }
                    state.copy(
                        syllabusSubjects = mergedOwn,
                        sharedSyllabusSubjects = mergedShared
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.observeAllHabitLogs().catch { }.collect { logs ->
                _uiState.update { it.copy(habitLogs = logs) }
            }
        }
        viewModelScope.launch {
            repository.observeAllRoutineVersions().catch { }.collect { versions ->
                _uiState.update { it.copy(routineVersions = versions) }
            }
        }
        viewModelScope.launch {
            repository.observeAllGoalSubtasks().catch { }.collect { subtasks ->
                _uiState.update { it.copy(goalSubtasks = subtasks) }
            }
        }
    }

    private fun startOfflineMonitors() {
        viewModelScope.launch {
            var wasOnline = networkMonitor.isOnline.value
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
                if (online && !wasOnline) {
                    // Connectivity returned: silently flush Room pending sync queue & retry FCM token upload
                    RemoteRingPushRegistrar.syncTokenIfSignedIn(appContext)
                    val flushed = runCatching { repository.flushPendingSyncQueue(currentUserId) }.getOrDefault(0)
                    if (flushed > 0) {
                        _uiState.update {
                            it.copy(snackbarMessage = "☁️ Synced $flushed offline update${if (flushed > 1) "s" else ""}")
                        }
                    }
                }
                wasOnline = online
            }
        }
        viewModelScope.launch {
            networkMonitor.localIpAddress.collect { ip ->
                _uiState.update { it.copy(localIpAddress = ip) }
            }
        }
        viewModelScope.launch {
            offlineDirectRingManager.discoveredPeers.collect { peers ->
                _uiState.update { it.copy(discoveredLocalPeers = peers) }
            }
        }
        viewModelScope.launch {
            offlineDirectRingManager.savedManualIp.collect { ip ->
                _uiState.update { it.copy(savedManualPeerIp = ip) }
            }
        }
        viewModelScope.launch {
            RemoteRingGuardPrefs.serviceRunning.collect { running ->
                _uiState.update {
                    it.copy(
                        remoteRingGuardRunning = running,
                        remoteRingGuardEnabled = RemoteRingGuardPrefs.isEnabled(appContext)
                    )
                }
            }
        }
        viewModelScope.launch {
            RemoteRingGuardPrefs.fcmTokenReady.collect { ready ->
                _uiState.update { it.copy(fcmTokenReady = ready) }
            }
        }
        viewModelScope.launch {
            RemoteRingGuardPrefs.fcmTokenSynced.collect { synced ->
                _uiState.update { it.copy(fcmTokenSynced = synced) }
            }
        }
    }

    private var lastSyncedFcmSpaceId: String? = null

    private fun updateOfflinePairingContext() {
        val state = _uiState.value
        val name = state.profile?.displayName ?: "Bhindla User"
        val space = state.activeSpace
        val spaceId = space?.id.orEmpty()
        RemoteRingGuardPrefs.saveContext(
            context = appContext,
            userId = currentUserId,
            localDeviceId = localDeviceId,
            displayName = name,
            sharedSpaceId = spaceId,
            inviteCode = space?.inviteCode.orEmpty()
        )
        offlineDirectRingManager.updatePairingContext(
            name = name,
            spaceId = spaceId,
            spaceInviteCode = space?.inviteCode.orEmpty()
        )
        RemoteRingListenerService.refreshContextIfRunning(appContext)
        if (lastSyncedFcmSpaceId != spaceId) {
            lastSyncedFcmSpaceId = spaceId
            RemoteRingPushRegistrar.uploadTokenIfPossible(appContext)
        }
    }

    private fun startSmartSleepTicker() {
        smartSleepTickerJob?.cancel()
        smartSleepTickerJob = viewModelScope.launch {
            while (isAppInForeground) {
                delay(30_000L)
                smartSleepMonitor.evaluateAutoTransitions()
            }
        }
    }

    fun evaluateSleepTransitionsNow() {
        smartSleepMonitor.evaluateAutoTransitions()
    }

    override fun onCleared() {
        stopForegroundCollectors()
        DrinkReminderScheduler.onDrinkLoggedFromNotification = null
        smartSleepTickerJob?.cancel()
        smartSleepMonitor.stop()
        watchCoordinator.dispose()
        musicCoordinator.dispose()
        OfflineDirectRingHub.onMoodSyncReceived = null
        OfflineDirectRingHub.release(vmHubOwner)
        networkMonitor.stop()
        super.onCleared()
    }

    fun selectPreviewEmotion(emotion: String) {
        moodPrefs.edit().putString("active_mood", emotion).apply()
        _uiState.update {
            it.copy(
                previewEmotion = emotion,
                savedMoodPreference = emotion,
                lastLocalMoodTapMillis = System.currentTimeMillis(),
                offlinePartnerMoodSync = null
            )
        }
    }

    fun setSyncPartnerMoodTheme(enabled: Boolean) {
        moodPrefs.edit().putBoolean("sync_partner_mood_theme", enabled).apply()
        val otherName = _uiState.value.connectedPersonName
        _uiState.update {
            it.copy(
                syncPartnerMoodTheme = enabled,
                snackbarMessage = if (enabled) {
                    if (otherName != null) {
                        "🎨 Live Theme Sync ON — ${otherName}'s tapped emotion updates your theme!"
                    } else {
                        "🎨 Live Theme Sync ON — connected phone's tapped emotion updates your theme!"
                    }
                } else {
                    "Live Mood Theme Sync OFF — keeping your own theme"
                }
            )
        }
    }

    fun tapEmotionAndSyncPartner(emotion: String, notes: String = "") {
        val nowMs = System.currentTimeMillis()
        val stateBefore = _uiState.value
        val mood = resolveMoodOption(emotion, stateBefore.moodOptions)
        val displayLabel = "${mood.emoji} ${mood.labelEn}"
        moodPrefs.edit().putString("active_mood", emotion).apply()
        _uiState.update {
            it.copy(
                previewEmotion = emotion,
                savedMoodPreference = emotion,
                lastLocalMoodTapMillis = nowMs,
                offlinePartnerMoodSync = null
            )
        }
        viewModelScope.launch {
            // 1. Send instant offline LAN/Hotspot mood sync packet (works with zero internet!)
            offlineDirectRingManager.sendOfflineMoodSync(
                emotionKey = emotion,
                moodColorHex = mood.colorHex,
                moodEmoji = mood.emoji,
                moodLabel = mood.labelEn
            )
            // 2. Persist to Firestore so other connected phone updates in real time anywhere
            val state = _uiState.value
            val res = repository.saveEmotion(
                emotion = emotion,
                notes = notes,
                recordDate = DateTimeUtils.todayDate(),
                profile = state.profile,
                space = state.activeSpace,
                displayLabel = displayLabel,
                moodColorHex = mood.colorHex,
                moodEmoji = mood.emoji,
                moodLabel = mood.labelEn
            )
            val partnerLinked = state.activeSpace != null && (state.profile?.shareEmotion != false)
            val otherName = state.connectedPersonName
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        snackbarMessage = if (partnerLinked) {
                            if (otherName != null) {
                                "🎨 $displayLabel — Theme synced to ${otherName}'s phone!"
                            } else {
                                "🎨 $displayLabel — Theme synced to connected phone!"
                            }
                        } else {
                            "🎨 Theme updated: $displayLabel"
                        }
                    )
                }
            } else {
                postFeedback(res, "Theme updated: $displayLabel")
            }
        }
    }

    fun setShowEmotionLabels(show: Boolean) {
        moodPrefs.edit().putBoolean("show_emotion_labels", show).apply()
        _uiState.update { it.copy(showEmotionLabels = show) }
        viewModelScope.launch {
            repository.updateUserProfileFields(mapOf("showEmotionLabels" to show))
        }
    }

    fun saveMoodOption(
        existingKey: String?,
        label: String,
        emoji: String,
        colorHex: String
    ) {
        val cleanLabel = label.trim().take(28).ifBlank { "Mood" }
        val cleanEmoji = emoji.trim().take(8).ifBlank { "✨" }
        val cleanHex = colorHex.trim().ifBlank { "#6B3FA0" }
        val current = _uiState.value.moodOptions.toMutableList()
        val targetKey: String

        if (existingKey.isNullOrBlank()) {
            val slug = cleanLabel.uppercase().replace(Regex("[^A-Z0-9]+"), "_").trim('_').take(16)
            targetKey = "CUSTOM_${slug.ifBlank { "MOOD" }}_${System.currentTimeMillis() % 100000}"
            current.add(
                MoodOption(
                    key = targetKey,
                    emoji = cleanEmoji,
                    labelEn = cleanLabel,
                    labelHi = cleanLabel,
                    colorHex = cleanHex,
                    isCustom = true
                )
            )
        } else {
            targetKey = existingKey.uppercase()
            val idx = current.indexOfFirst { it.key.equals(targetKey, ignoreCase = true) }
            if (idx >= 0) {
                val old = current[idx]
                current[idx] = old.copy(
                    emoji = cleanEmoji,
                    labelEn = cleanLabel,
                    labelHi = cleanLabel,
                    colorHex = cleanHex
                )
            }
        }

        persistMoodOptions(current)
        selectPreviewEmotion(targetKey)
        _uiState.update { it.copy(snackbarMessage = "Saved emotion: $cleanEmoji $cleanLabel") }
    }

    fun deleteCustomMood(key: String) {
        val current = _uiState.value.moodOptions
        val target = current.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: return
        if (!target.isCustom) return
        val updated = current.filterNot { it.key.equals(key, ignoreCase = true) }
        persistMoodOptions(updated)
        if (_uiState.value.activeEmotion.equals(key, ignoreCase = true)) {
            selectPreviewEmotion("HAPPY")
        }
        _uiState.update { it.copy(snackbarMessage = "Deleted emotion: ${target.labelEn}") }
    }

    fun resetMoodToDefault(key: String) {
        val def = defaultMoodOptions().firstOrNull { it.key.equals(key, ignoreCase = true) } ?: return
        val updated = _uiState.value.moodOptions.map { if (it.key.equals(key, ignoreCase = true)) def else it }
        persistMoodOptions(updated)
        _uiState.update { it.copy(snackbarMessage = "Reset ${def.labelEn} to default") }
    }

    private fun persistMoodOptions(options: List<MoodOption>) {
        val json = serializeMoodOptions(options)
        moodPrefs.edit().putString("custom_emotions_json", json).apply()
        _uiState.update { it.copy(moodOptions = options) }
        viewModelScope.launch {
            repository.updateUserProfileFields(mapOf("customEmotionsJson" to json))
        }
    }

    private fun <T> collectSafe(
        flow: Flow<T>,
        label: String,
        onValue: (T) -> Unit
    ) {
        val job = viewModelScope.launch {
            flow.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w("BhindlaVM", "Error observing $label", root)
                val isOfflineTransient = !NetworkMonitor.isOnlineNow(appContext) ||
                    firestoreError?.code == FirebaseFirestoreException.Code.UNAVAILABLE
                if (isOfflineTransient) {
                    // Offline-first: never disturb user with network error popups when offline
                    _uiState.update { it.copy(isLoading = false) }
                } else {
                    _uiState.update { it.copy(isLoading = false, errorMessage = root.message ?: "Failed to load $label") }
                }
            }.collect { value ->
                onValue(value)
            }
        }
        foregroundCollectorJobs.add(job)
    }

    private fun startCollectors() {
        stopForegroundCollectors()
        collectSafe(repository.observeUserProfile(currentUserId), "profile") { p ->
            _uiState.update { state ->
                val remoteJson = p?.customEmotionsJson.orEmpty()
                val syncedOptions = if (remoteJson.isNotBlank()) {
                    moodPrefs.edit().putString("custom_emotions_json", remoteJson).apply()
                    mergeMoodOptionsFromJson(remoteJson)
                } else {
                    state.moodOptions
                }
                state.copy(
                    isLoading = false,
                    profile = p,
                    moodOptions = syncedOptions
                )
            }
            updateOfflinePairingContext()
        }
        collectSafe(repository.observeSharedSpaces(currentUserId), "spaces") { spaces ->
            _uiState.update { it.copy(spaces = spaces) }
            updateOfflinePairingContext()
            spaces.firstOrNull()?.let { space ->
                viewModelScope.launch { repository.syncMemberRosterViewers(space) }
            }
        }
        collectSafe(repository.observeMembers(currentUserId), "members") { members ->
            _uiState.update { it.copy(members = members) }
        }

        // Personal collections
        collectSafe(repository.observeOwnSchedules(currentUserId), "schedules") { list ->
            _uiState.update { it.copy(schedules = list.sortedBy { s -> DateTimeUtils.parseTimeMinutes(s.startTime) ?: 0 }) }
        }
        collectSafe(repository.observeOwnTasks(currentUserId), "tasks") { list ->
            val sorted = list.sortedByDescending { t -> t.createdAt?.seconds ?: 0L }
            _uiState.update { it.copy(tasks = sorted) }
            evaluateAutoCarryForwardAndOverdueAlerts(sorted)
        }
        collectSafe(repository.observeOwnMonthlyGoals(currentUserId), "monthlyGoals") { list ->
            _uiState.update {
                it.copy(
                    monthlyGoals = list.sortedWith(
                        compareByDescending<MonthlyGoal> { g -> g.targetYear }
                            .thenByDescending { g -> g.targetMonth }
                            .thenBy { g -> g.endDate }
                    )
                )
            }
        }
        collectSafe(repository.observeOwnWeeklyGoals(currentUserId), "weeklyGoals") { list ->
            _uiState.update {
                it.copy(
                    weeklyGoals = list.sortedWith(
                        compareBy<WeeklyGoal> { g -> g.targetYear }
                            .thenBy { g -> g.targetMonth }
                            .thenBy { g -> g.weekIndex }
                            .thenBy { g -> g.weekStartDate }
                    )
                )
            }
        }
        collectSafe(repository.observeOwnFood(currentUserId), "food") { list ->
            _uiState.update { it.copy(foodEntries = list.sortedByDescending { f -> f.createdAt?.seconds ?: 0L }) }
        }
        collectSafe(repository.observeOwnMilk(currentUserId), "milk") { list ->
            _uiState.update { it.copy(milkEntries = list.sortedByDescending { m -> m.createdAt?.seconds ?: 0L }) }
        }
        collectSafe(repository.observeOwnProtein(currentUserId), "protein") { list ->
            _uiState.update { it.copy(proteinEntries = list.sortedByDescending { p -> p.createdAt?.seconds ?: 0L }) }
        }
        collectSafe(repository.observeOwnWater(currentUserId), "water") { list ->
            _uiState.update { it.copy(waterEntries = list.sortedByDescending { w -> w.createdAt?.seconds ?: 0L }) }
        }
        collectSafe(repository.observeOwnSleep(currentUserId), "sleep") { list ->
            _uiState.update { it.copy(sleepRecords = list.sortedByDescending { s -> s.recordDate }) }
        }
        collectSafe(repository.observeOwnAlarms(currentUserId), "alarms") { list ->
            _uiState.update { it.copy(alarms = list.sortedWith(compareBy({ a -> a.hour }, { a -> a.minute }))) }
            viewModelScope.launch { repository.syncAlarmsToRoom(list) }
        }
        collectSafe(repository.observeOwnEmotions(currentUserId), "emotions") { list ->
            _uiState.update { it.copy(emotions = list.sortedByDescending { e -> e.createdAt?.seconds ?: 0L }) }
        }
        collectSafe(repository.observeOwnPeriods(currentUserId), "periods") { list ->
            _uiState.update { it.copy(periods = list.sortedByDescending { p -> p.startDate }) }
        }

        // College Syllabus (own + mirrored to Room for 100% offline access)
        collectSafe(repository.observeOwnSyllabus(currentUserId), "syllabusSubjects") { list ->
            _uiState.update { it.copy(syllabusSubjects = list) }
            viewModelScope.launch { repository.mirrorSyllabusToRoom(list) }
        }
        collectSafe(repository.observeSharedSyllabus(currentUserId), "sharedSyllabusSubjects") { list ->
            _uiState.update { it.copy(sharedSyllabusSubjects = list) }
            viewModelScope.launch { repository.mirrorSyllabusToRoom(list) }
        }

        // Shared collections (Monitor / Admin Dashboard)
        collectSafe(repository.observeSharedSchedules(currentUserId), "sharedSchedules") { list ->
            _uiState.update { it.copy(sharedSchedules = list.sortedBy { s -> s.startTime }) }
        }
        collectSafe(repository.observeSharedTasks(currentUserId), "sharedTasks") { list ->
            _uiState.update { it.copy(sharedTasks = list.sortedByDescending { t -> t.createdAt?.seconds ?: 0L }) }
        }
        collectSafe(repository.observeSharedMonthlyGoals(currentUserId), "sharedMonthlyGoals") { list ->
            _uiState.update { it.copy(sharedMonthlyGoals = list) }
        }
        collectSafe(repository.observeSharedWeeklyGoals(currentUserId), "sharedWeeklyGoals") { list ->
            _uiState.update { it.copy(sharedWeeklyGoals = list) }
        }
        val mergedSharedCompletionsFlow = combine(
            repository.observeOwnSharedCompletions(currentUserId),
            repository.observeSharedCompletions(currentUserId)
        ) { own, shared ->
            (own + shared).distinctBy { it.id }
        }
        collectSafe(mergedSharedCompletionsFlow, "sharedCompletions") { list ->
            _uiState.update { it.copy(sharedCompletions = list) }
        }
        collectSafe(repository.observeSharedFood(currentUserId), "sharedFood") { list ->
            _uiState.update { it.copy(sharedFood = list.sortedByDescending { f -> f.createdAt?.seconds ?: 0L }) }
        }
        collectSafe(repository.observeSharedMilk(currentUserId), "sharedMilk") { list ->
            _uiState.update { it.copy(sharedMilk = list.sortedByDescending { m -> m.createdAt?.seconds ?: 0L }) }
        }
        collectSafe(repository.observeSharedProtein(currentUserId), "sharedProtein") { list ->
            _uiState.update { it.copy(sharedProtein = list.sortedByDescending { p -> p.createdAt?.seconds ?: 0L }) }
        }
        collectSafe(repository.observeSharedWater(currentUserId), "sharedWater") { list ->
            _uiState.update { it.copy(sharedWater = list.sortedByDescending { w -> w.createdAt?.seconds ?: 0L }) }
        }
        collectSafe(repository.observeSharedSleep(currentUserId), "sharedSleep") { list ->
            _uiState.update { it.copy(sharedSleep = list.sortedByDescending { s -> s.recordDate }) }
        }
        collectSafe(repository.observeSharedEmotions(currentUserId), "sharedEmotions") { list ->
            val sorted = list.sortedByDescending { e -> e.createdAt?.toDate()?.time ?: 0L }
            _uiState.update { it.copy(sharedEmotions = sorted) }
            val partnerRecords = sorted.filter { it.userId.isNotBlank() && it.userId != currentUserId }
            if (!initialSharedEmotionsLoaded) {
                partnerRecords.forEach { seenPartnerEmotionIds.add(it.id) }
                initialSharedEmotionsLoaded = true
            } else {
                val newestPartner = partnerRecords.firstOrNull { it.id !in seenPartnerEmotionIds }
                partnerRecords.forEach { seenPartnerEmotionIds.add(it.id) }
                if (newestPartner != null && _uiState.value.syncPartnerMoodTheme) {
                    val resolved = resolveMoodOption(newestPartner.emotion, _uiState.value.moodOptions)
                    val emoji = newestPartner.moodEmoji.ifBlank { resolved.emoji }
                    val label = newestPartner.moodLabel.ifBlank { resolved.labelEn }
                    val sender = newestPartner.authorName.ifBlank { _uiState.value.connectedPersonName ?: "Connected Member" }
                    _uiState.update {
                        it.copy(
                            previewEmotion = null,
                            snackbarMessage = "🎨 $sender tapped $emoji $label — Your app theme synced!"
                        )
                    }
                }
            }
        }
        collectSafe(repository.observeSharedPeriods(currentUserId), "sharedPeriods") { list ->
            _uiState.update { it.copy(sharedPeriods = list.sortedByDescending { p -> p.startDate }) }
        }
        collectSafe(repository.observeSharedSleepStatuses(currentUserId), "sharedSleepStatuses") { list ->
            _uiState.update { it.copy(sharedSleepStatuses = list.sortedByDescending { s -> s.updatedAt?.seconds ?: 0L }) }
        }
        collectSafe(repository.observeSharedNotifications(currentUserId), "sharedNotifications") { list ->
            val sorted = list.sortedByDescending { n -> n.createdAt?.seconds ?: 0L }
            _uiState.update { it.copy(sharedNotifications = sorted) }
            if (!initialSharedNotifsLoaded) {
                sorted.forEach { seenSharedNotifIds.add(it.id) }
                initialSharedNotifsLoaded = true
            } else {
                val globalSharedEnabled = _uiState.value.profile?.notifySharedUpdates != false
                val planPrefs = _uiState.value.planningSettings
                sorted.filter { it.id !in seenSharedNotifIds && it.userId != currentUserId }.forEach { n ->
                    seenSharedNotifIds.add(n.id)
                    val categoryAllowed = when (n.category) {
                        "common_schedule" -> planPrefs.commonScheduleAlertsEnabled
                        "common_tasks" -> planPrefs.commonTaskAlertsEnabled
                        "friend_activity" -> planPrefs.friendActivityAlertsEnabled
                        else -> true
                    }
                    if (globalSharedEnabled && categoryAllowed) {
                        NotificationHelper.postReminderNotification(
                            context = appContext,
                            notificationId = DateTimeUtils.stableRequestCode("shared_${n.id}"),
                            channelId = NotificationHelper.CHANNEL_SHARED,
                            title = "भिंडला • ${n.title}",
                            message = n.message
                        )
                    }
                }
            }
        }

        // Real-time Remote Ring listener (works across BOTH Shared Space members AND Same-Account second phone)
        val mergedRemoteRingsFlow = combine(
            repository.observeOwnRemoteRings(currentUserId),
            repository.observeSharedRemoteRings(currentUserId)
        ) { own, shared ->
            (own + shared)
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
        }

        collectSafe(mergedRemoteRingsFlow, "remoteRings") { list ->
            _uiState.update { it.copy(remoteRings = list) }
            val nowSec = System.currentTimeMillis() / 1000L

            // If this phone is currently ringing for an incoming remote ring and sender stopped it, silence immediately
            val activeId = activeIncomingRemoteRingId ?: RemoteRingGuardPrefs.activeIncomingRingId.value
            if (activeId != null) {
                val updated = list.firstOrNull { it.id == activeId }
                if (updated == null || updated.status != "RINGING") {
                    AlarmScheduler.stopRemoteRing(appContext, activeId)
                    if (activeIncomingRemoteRingId == activeId) activeIncomingRemoteRingId = null
                    if (RemoteRingGuardPrefs.activeIncomingRingId.value == activeId) {
                        RemoteRingGuardPrefs.setActiveIncomingRingId(null)
                    }
                }
            }

            if (!initialRemoteRingsLoaded) {
                initialRemoteRingsLoaded = true
                // Ignore stale historical rings on launch; only ring if a brand-new incoming ring (< 30s) is actively ringing
                list.forEach { ring ->
                    val alreadyHandled = ring.id in handledRemoteRingIds || RemoteRingDeduper.isHandled(appContext, ring.id)
                    val isFreshIncoming = RemoteRingEligibility.shouldTrigger(
                        status = ring.status,
                        senderDeviceId = ring.senderDeviceId,
                        localDeviceId = localDeviceId,
                        targetUserId = ring.targetUserId,
                        currentUserId = currentUserId,
                        createdAtSec = ring.createdAt?.seconds,
                        nowSec = nowSec,
                        alreadyHandled = alreadyHandled,
                        maxAgeSec = RemoteRingEligibility.INITIAL_SNAPSHOT_MAX_AGE_SEC
                    )
                    if (isFreshIncoming) {
                        handledRemoteRingIds.add(ring.id)
                        if (RemoteRingDeduper.markAndCheckIfNew(appContext, ring.id)) {
                            activeIncomingRemoteRingId = ring.id
                            AlarmScheduler.triggerRemoteRing(
                                context = appContext,
                                ringId = ring.id,
                                senderName = ring.authorName,
                                message = ring.message,
                                forceMaxVolume = ring.bypassSilent
                            )
                        }
                    } else {
                        handledRemoteRingIds.add(ring.id)
                        RemoteRingDeduper.markHandled(appContext, ring.id)
                    }
                }
            } else {
                list.firstOrNull { ring ->
                    val alreadyHandled = ring.id in handledRemoteRingIds || RemoteRingDeduper.isHandled(appContext, ring.id)
                    RemoteRingEligibility.shouldTrigger(
                        status = ring.status,
                        senderDeviceId = ring.senderDeviceId,
                        localDeviceId = localDeviceId,
                        targetUserId = ring.targetUserId,
                        currentUserId = currentUserId,
                        createdAtSec = ring.createdAt?.seconds,
                        nowSec = nowSec,
                        alreadyHandled = alreadyHandled,
                        maxAgeSec = RemoteRingEligibility.LIVE_EVENT_MAX_AGE_SEC
                    )
                }?.let { incoming ->
                    handledRemoteRingIds.add(incoming.id)
                    if (RemoteRingDeduper.markAndCheckIfNew(appContext, incoming.id)) {
                        activeIncomingRemoteRingId = incoming.id
                        AlarmScheduler.triggerRemoteRing(
                            context = appContext,
                            ringId = incoming.id,
                            senderName = incoming.authorName,
                            message = incoming.message,
                            forceMaxVolume = incoming.bypassSilent
                        )
                    }
                }
            }
        }
    }

    fun clearSnackbar() = _uiState.update { it.copy(snackbarMessage = null, errorMessage = null) }

    private fun postFeedback(result: Result<*>, successMsg: String) {
        if (result.isSuccess) {
            _uiState.update { it.copy(snackbarMessage = successMsg) }
        } else if (!NetworkMonitor.isOnlineNow(appContext)) {
            _uiState.update { it.copy(snackbarMessage = "$successMsg (Offline • queued to sync)") }
        } else {
            _uiState.update { it.copy(snackbarMessage = result.exceptionOrNull()?.localizedMessage ?: "Action failed") }
        }
    }

    // --- PROFILE & SETTINGS ACTIONS ---

    fun updateGender(gender: String) {
        val safeGender = when (gender.trim().uppercase()) {
            "MALE" -> "MALE"
            "FEMALE" -> "FEMALE"
            else -> "UNSPECIFIED"
        }
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.updateUserProfileFields(mapOf("gender" to safeGender))
            state.activeSpace?.id?.let { spaceId ->
                repository.syncOwnMemberProfile(
                    spaceId = spaceId,
                    displayName = state.profile?.displayName ?: "Bhindla User",
                    gender = safeGender
                )
            }
            val label = when (safeGender) {
                "MALE" -> "👨 Male profile mode active"
                "FEMALE" -> "👩 Female profile mode active"
                else -> "Gender preference updated"
            }
            postFeedback(res, label)
        }
    }

    fun updateProfile(
        displayName: String,
        age: Long,
        heightCm: Double,
        weightKg: Double,
        photoUri: String?,
        waterTargetMl: Long,
        proteinTargetG: Long,
        gender: String = _uiState.value.profile?.gender ?: "UNSPECIFIED"
    ) {
        val safeGender = when (gender.trim().uppercase()) {
            "MALE" -> "MALE"
            "FEMALE" -> "FEMALE"
            else -> "UNSPECIFIED"
        }
        val cleanName = displayName.trim().ifBlank { "Bhindla User" }.take(80)
        viewModelScope.launch {
            val res = repository.updateUserProfileFields(
                mapOf(
                    "displayName" to cleanName,
                    "age" to age.coerceIn(1L, 120L),
                    "gender" to safeGender,
                    "heightCm" to heightCm.coerceIn(50.0, 260.0),
                    "weightKg" to weightKg.coerceIn(15.0, 300.0),
                    "photoUri" to photoUri,
                    "waterTargetMl" to waterTargetMl.coerceIn(500L, 10000L),
                    "proteinTargetG" to proteinTargetG.coerceIn(15L, 400L)
                )
            )
            _uiState.value.activeSpace?.id?.let { spaceId ->
                repository.syncOwnMemberProfile(spaceId, cleanName, safeGender)
            }
            postFeedback(res, "Profile & daily health targets saved")
        }
    }

    fun updateLanguage(lang: String) {
        viewModelScope.launch {
            val res = repository.updateUserProfileFields(mapOf("language" to lang))
            postFeedback(res, if (lang == "hi") "भाषा हिन्दी चुनी गई" else "Language set to English")
        }
    }

    fun updateThemeMode(mode: String) {
        viewModelScope.launch {
            repository.updateUserProfileFields(mapOf("themeMode" to mode))
        }
    }

    fun updateConnectionMode(mode: String) {
        viewModelScope.launch {
            val res = repository.updateUserProfileFields(mapOf("connectionMode" to mode))
            postFeedback(res, if (mode == "same_account") "Same-Account mode active" else "Separate Accounts mode active")
        }
    }

    fun updateNotificationPref(field: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.updateUserProfileFields(mapOf(field to enabled))
        }
    }

    fun updateSharingPref(profileField: String, collectionName: String, enabled: Boolean) {
        viewModelScope.launch {
            val res = repository.updateCategorySharingPermission(
                profileField = profileField,
                collectionName = collectionName,
                enabled = enabled,
                space = _uiState.value.activeSpace
            )
            postFeedback(res, if (enabled) "Sharing enabled for category" else "Set to private & revoked")
        }
    }

    // --- SHARED SPACE ACTIONS ---

    fun createSharedSpace(name: String) {
        viewModelScope.launch {
            val ownerName = _uiState.value.profile?.displayName ?: "Owner"
            val ownerGender = _uiState.value.profile?.gender ?: "UNSPECIFIED"
            val res = repository.createSharedSpace(name, ownerName, ownerGender)
            postFeedback(res, "Bhindla Shared Space created!")
        }
    }

    fun joinSharedSpace(code: String) {
        viewModelScope.launch {
            val name = _uiState.value.profile?.displayName ?: "Member"
            val gender = _uiState.value.profile?.gender ?: "UNSPECIFIED"
            val res = repository.joinSharedSpaceByCode(code, name, gender)
            postFeedback(res, "Joined ${res.getOrNull() ?: "Shared Space"}!")
        }
    }

    fun regenerateInviteCode() {
        val space = _uiState.value.activeSpace ?: return
        viewModelScope.launch {
            val res = repository.regenerateInviteCode(space)
            postFeedback(res, "New invite code generated: ${res.getOrNull().orEmpty()}")
        }
    }

    fun removeMember(targetUid: String) {
        val space = _uiState.value.activeSpace ?: return
        viewModelScope.launch {
            val res = repository.removeMember(space, targetUid)
            postFeedback(res, "Member removed & sharing access revoked")
        }
    }

    fun leaveSharedSpace() {
        val space = _uiState.value.activeSpace ?: return
        viewModelScope.launch {
            val res = repository.leaveSharedSpace(space)
            postFeedback(res, "Disconnected from Shared Space")
        }
    }

    // --- GOAL PLANNING, CARRY-FORWARD & REMINDER ACTIONS ---

    fun dismissCarryForwardBanner() {
        _uiState.update { it.copy(carryForwardBannerMessage = null) }
    }

    fun updatePlanningSettings(transform: (GoalPlanningSettings) -> GoalPlanningSettings) {
        val current = _uiState.value.planningSettings
        val updated = transform(current)
        GoalPlanningPrefs.save(appContext, currentUserId, updated)
        _uiState.update { it.copy(planningSettings = updated) }
        runCatching {
            AlarmScheduler.scheduleDailyPlanningReminder(
                context = appContext,
                hour = updated.dailyPlanningReminderHour,
                minute = updated.dailyPlanningReminderMinute,
                enabled = updated.dailyPlanningReminderEnabled
            )
        }
        if (updated.autoCarryForwardEnabled && !current.autoCarryForwardEnabled) {
            evaluateAutoCarryForwardAndOverdueAlerts(_uiState.value.tasks, forceCheck = true)
        }
    }

    // --- TIMELESS HABITS (Settings -> Habits; shown in Schedule without time, Tick/Cross only) ---

    fun saveTrackedHabit(
        existingId: String?,
        title: String,
        kind: HabitKind,
        active: Boolean = true
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val safeKind = if (kind == HabitKind.ROUTINE) HabitKind.BUILD else kind
        val current = _uiState.value.trackedHabits
        val updated = if (!existingId.isNullOrBlank() && current.any { it.id == existingId }) {
            current.map { h ->
                if (h.id == existingId) h.copy(title = cleanTitle, kind = safeKind, active = active) else h
            }
        } else {
            val newId = "habit_${System.currentTimeMillis()}_${current.size}"
            current + TrackedHabit(
                id = newId,
                title = cleanTitle,
                kind = safeKind,
                active = active
            )
        }
        GoalPlanningPrefs.saveTrackedHabits(appContext, currentUserId, updated)
        _uiState.update {
            it.copy(
                trackedHabits = updated,
                snackbarMessage = if (existingId.isNullOrBlank()) "Habit added" else "Habit updated"
            )
        }
    }

    fun toggleTrackedHabitActive(habitId: String, active: Boolean) {
        val updated = _uiState.value.trackedHabits.map { h ->
            if (h.id == habitId) h.copy(active = active) else h
        }
        GoalPlanningPrefs.saveTrackedHabits(appContext, currentUserId, updated)
        _uiState.update { it.copy(trackedHabits = updated) }
    }

    fun deleteTrackedHabit(habitId: String) {
        val updatedHabits = _uiState.value.trackedHabits.filterNot { it.id == habitId }
        val updatedMarks = _uiState.value.trackedHabitMarks.filterKeys { !it.startsWith("${habitId}_") }
        GoalPlanningPrefs.saveTrackedHabits(appContext, currentUserId, updatedHabits)
        GoalPlanningPrefs.saveTrackedHabitMarks(appContext, currentUserId, updatedMarks)
        _uiState.update {
            it.copy(
                trackedHabits = updatedHabits,
                trackedHabitMarks = updatedMarks,
                snackbarMessage = "Habit deleted"
            )
        }
    }

    /**
     * Marks a timeless habit as COMPLETED (✓) or NOT_COMPLETED (✕) for [dateIso].
     * Tapping the already selected mark clears it back to unmarked.
     */
    fun setTrackedHabitStatus(habitId: String, dateIso: String, targetStatus: String) {
        if (targetStatus != "COMPLETED" && targetStatus != "NOT_COMPLETED") return
        val key = GoalPlanningPrefs.trackedHabitMarkKey(habitId, dateIso)
        val current = _uiState.value.trackedHabitMarks.toMutableMap()
        if (current[key] == targetStatus) {
            current.remove(key)
        } else {
            current[key] = targetStatus
        }
        GoalPlanningPrefs.saveTrackedHabitMarks(appContext, currentUserId, current)
        _uiState.update { it.copy(trackedHabitMarks = current) }
    }

    private fun evaluateAutoCarryForwardAndOverdueAlerts(tasks: List<TaskItem>, forceCheck: Boolean = false) {
        if (tasks.isEmpty() || carryForwardEvaluationInFlight) return
        val today = DateTimeUtils.todayDate()
        val settings = _uiState.value.planningSettings

        if (settings.autoCarryForwardEnabled) {
            val personalTasks = tasks.filter { it.planningScope != "COMMON" }
            val plans = GoalPlanningEngine.planAutoCarryForward(personalTasks, today)
            if (plans.isNotEmpty() && (forceCheck || settings.lastAutoCarryForwardDate != today)) {
                carryForwardEvaluationInFlight = true
                viewModelScope.launch {
                    try {
                        var movedCount = 0
                        for (plan in plans) {
                            val res = repository.carryForwardTaskUpdate(
                                taskId = plan.taskId,
                                newRecordDate = plan.toDate,
                                originalRecordDate = plan.preservedOriginalDate,
                                deadlineDate = plan.preservedDeadlineDate,
                                carryForwardCount = plan.nextCarryForwardCount,
                                carryForwardHistory = plan.nextHistory,
                                newStatus = "PENDING"
                            )
                            if (res.isSuccess) movedCount++
                        }
                        if (movedCount > 0) {
                            val updatedSettings = _uiState.value.planningSettings.copy(lastAutoCarryForwardDate = today)
                            GoalPlanningPrefs.save(appContext, currentUserId, updatedSettings)
                            val banner = if (movedCount == 1) {
                                "↪️ 1 unfinished task automatically carried forward to today ($today)."
                            } else {
                                "↪️ $movedCount unfinished tasks automatically carried forward to today ($today)."
                            }
                            _uiState.update {
                                it.copy(
                                    planningSettings = updatedSettings,
                                    carryForwardBannerMessage = banner
                                )
                            }
                            if (updatedSettings.overdueAlertsEnabled && _uiState.value.profile?.notifyTasks != false) {
                                NotificationHelper.postReminderNotification(
                                    context = appContext,
                                    notificationId = DateTimeUtils.stableRequestCode("cf_$today"),
                                    channelId = NotificationHelper.CHANNEL_REMINDERS,
                                    title = "भिंडला • Tasks Carried Forward",
                                    message = banner
                                )
                            }
                        }
                    } finally {
                        carryForwardEvaluationInFlight = false
                    }
                }
            }
        } else if (settings.overdueAlertsEnabled && settings.lastOverdueNotifiedDate != today) {
            val overdue = GoalPlanningEngine.organizeTasks(tasks, today).overdueTasks
            if (overdue.isNotEmpty() && _uiState.value.profile?.notifyTasks != false) {
                val updatedSettings = settings.copy(lastOverdueNotifiedDate = today)
                GoalPlanningPrefs.save(appContext, currentUserId, updatedSettings)
                _uiState.update { it.copy(planningSettings = updatedSettings) }
                NotificationHelper.postReminderNotification(
                    context = appContext,
                    notificationId = DateTimeUtils.stableRequestCode("overdue_$today"),
                    channelId = NotificationHelper.CHANNEL_REMINDERS,
                    title = "भिंडला • ${overdue.size} Overdue Task(s)",
                    message = "Tap to reschedule, carry forward, or complete overdue tasks."
                )
            }
        }
    }

    fun setCommonItemStatus(
        itemType: String,
        itemId: String,
        itemTitle: String,
        status: String,
        recordDate: String = DateTimeUtils.todayDate(),
        progressValue: Double = 0.0
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.upsertSharedCompletion(
                itemType = itemType,
                itemId = itemId,
                status = status,
                recordDate = recordDate,
                progressValue = progressValue,
                profile = state.profile,
                space = state.activeSpace,
                itemTitle = itemTitle
            )
            val label = when (status.uppercase()) {
                "COMPLETED" -> "Marked \"$itemTitle\" completed for you"
                "SKIPPED" -> "Marked \"$itemTitle\" skipped for you"
                "IN_PROGRESS" -> "Updated your progress on \"$itemTitle\""
                else -> "Marked \"$itemTitle\" pending for you"
            }
            postFeedback(res, label)
        }
    }

    fun saveMonthlyGoal(
        existingId: String?,
        title: String,
        description: String,
        category: String,
        targetYear: Long,
        targetMonth: Long,
        startDate: String,
        endDate: String,
        targetValue: Double,
        completedValue: Double,
        unitLabel: String = "units",
        priority: String = "MEDIUM",
        status: String = "PENDING",
        reminderEnabled: Boolean = false,
        planningScope: String = "PERSONAL",
        privateOnly: Boolean = false,
        isOwnDoc: Boolean = true
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.saveMonthlyGoal(
                existingId = existingId,
                title = title,
                description = description,
                category = category,
                targetYear = targetYear,
                targetMonth = targetMonth,
                startDate = startDate,
                endDate = endDate,
                targetValue = targetValue,
                completedValue = completedValue,
                unitLabel = unitLabel,
                priority = priority,
                status = status,
                reminderEnabled = reminderEnabled,
                profile = state.profile,
                space = state.activeSpace,
                planningScope = planningScope,
                privateOnly = privateOnly,
                isOwnDoc = isOwnDoc
            )
            val savedId = res.getOrNull()
            if (res.isSuccess && !savedId.isNullOrBlank()) {
                val remKey = "mgoal_$savedId"
                if (reminderEnabled && state.planningSettings.goalDeadlineRemindersEnabled) {
                    val triggerMs = GoalPlanningEngine.parseDateTimeToMillis(endDate, "09:00 AM", 9, 0)
                    if (triggerMs != null) {
                        AlarmScheduler.scheduleReminderAtMillis(
                            context = appContext,
                            reminderKey = remKey,
                            category = "goal_deadline",
                            title = "🎯 Monthly Goal Deadline: ${title.trim()}",
                            body = "Deadline today ($endDate). Check your progress in Bhindla.",
                            triggerAtMillis = triggerMs
                        )
                    }
                } else {
                    AlarmScheduler.cancelReminder(appContext, remKey)
                }
            }
            postFeedback(
                res,
                if (planningScope == "COMMON") {
                    if (existingId.isNullOrBlank()) "Common monthly goal created" else "Common monthly goal updated"
                } else {
                    if (existingId.isNullOrBlank()) "Monthly goal created" else "Monthly goal updated"
                }
            )
        }
    }

    fun updateMonthlyGoalManualProgress(goal: MonthlyGoal, newCompletedValue: Double) {
        val clamped = newCompletedValue.coerceIn(0.0, goal.targetValue.coerceAtLeast(1.0))
        val nextStatus = when {
            clamped >= goal.targetValue -> "COMPLETED"
            clamped > 0.0 -> "IN_PROGRESS"
            else -> "PENDING"
        }
        if (goal.planningScope == "COMMON") {
            setCommonItemStatus(
                itemType = "MONTHLY_GOAL",
                itemId = goal.id,
                itemTitle = goal.title,
                status = nextStatus,
                recordDate = goal.startDate.ifBlank { DateTimeUtils.todayDate() },
                progressValue = clamped
            )
            return
        }
        saveMonthlyGoal(
            existingId = goal.id,
            title = goal.title,
            description = goal.description,
            category = goal.category,
            targetYear = goal.targetYear,
            targetMonth = goal.targetMonth,
            startDate = goal.startDate,
            endDate = goal.endDate,
            targetValue = goal.targetValue,
            completedValue = clamped,
            unitLabel = goal.unitLabel,
            priority = goal.priority,
            status = nextStatus,
            reminderEnabled = goal.reminderEnabled,
            planningScope = goal.planningScope,
            privateOnly = goal.privateOnly,
            isOwnDoc = goal.userId == currentUserId
        )
    }

    fun deleteMonthlyGoal(goalId: String) {
        viewModelScope.launch {
            val state = _uiState.value
            val childWeeklyIds = state.weeklyGoals.filter { it.monthlyGoalId == goalId }.map { it.id }
            val childTaskIds = state.tasks.filter { it.monthlyGoalId == goalId }.map { it.id }
            AlarmScheduler.cancelReminder(appContext, "mgoal_$goalId")
            val res = repository.deleteMonthlyGoalWithUnlink(goalId, childWeeklyIds, childTaskIds)
            if (res.isSuccess) {
                repository.deleteGoalSubtasksForGoal(goalId)
            }
            postFeedback(res, "Monthly goal deleted (linked weekly goals & tasks preserved)")
        }
    }

    // --- SMART PLANNER: MONTHLY HABIT TRACKER, ROUTINE CHANGE HISTORY & GOAL SUBTASKS ---

    fun setHabitCellState(
        schedule: DailySchedule,
        dateIso: String,
        explicitStatus: HabitCellState? = null
    ) {
        viewModelScope.launch {
            val ownerUid = currentUserId
            val existing = _uiState.value.habitLogs.firstOrNull {
                it.ownerUid == ownerUid && it.scheduleId == schedule.id && it.dateIso == dateIso
            }
            val current = HabitCellState.fromRaw(existing?.status)
            val next = explicitStatus ?: current.next()
            val entry = HabitLogEntity(
                ownerUid = ownerUid,
                scheduleId = schedule.id,
                dateIso = dateIso,
                status = next.raw,
                updatedAtMillis = System.currentTimeMillis()
            )
            if (isPreviewMode) {
                _uiState.update { st ->
                    val filtered = st.habitLogs.filterNot {
                        it.ownerUid == ownerUid && it.scheduleId == schedule.id && it.dateIso == dateIso
                    }
                    st.copy(habitLogs = filtered + entry)
                }
                return@launch
            }
            repository.upsertHabitLog(entry)
            // Keep today's Common schedule completion synced independently per user via sharedCompletions
            if (schedule.planningScope == "COMMON" && dateIso == DateTimeUtils.todayDate()) {
                val sharedStatus = when (next) {
                    HabitCellState.COMPLETED -> "COMPLETED"
                    HabitCellState.NOT_COMPLETED -> "SKIPPED"
                    HabitCellState.NOT_MARKED -> "PENDING"
                }
                setCommonItemStatus(
                    itemType = "SCHEDULE",
                    itemId = schedule.id,
                    itemTitle = schedule.title,
                    status = sharedStatus,
                    recordDate = dateIso
                )
            }
        }
    }

    fun saveRoutineWithEffectiveDate(
        existing: DailySchedule?,
        title: String,
        description: String,
        startTime: String,
        endTime: String,
        repeatDays: List<Long>,
        reminderEnabled: Boolean,
        recordDate: String,
        category: String,
        priority: String,
        planningScope: String,
        privateOnly: Boolean,
        active: Boolean = true,
        effectiveMode: RoutineChangeEffectiveMode = RoutineChangeEffectiveMode.FROM_TODAY,
        customEffectiveDate: String = DateTimeUtils.todayDate(),
        currentTrackerYear: Int = DateTimeUtils.todayDate().take(4).toIntOrNull() ?: 2026,
        currentTrackerMonth: Int = DateTimeUtils.todayDate().substring(5, 7).toIntOrNull() ?: 1,
        linkedTaskId: String = "",
        linkedTaskTitle: String = "",
        notifyChangeReason: String? = null
    ) {
        val today = DateTimeUtils.todayDate()
        val effectiveDate = SmartPlannerEngine.computeEffectiveDateForChange(
            mode = effectiveMode,
            todayIso = today,
            selectedDateIso = customEffectiveDate,
            currentYear = currentTrackerYear,
            currentMonth = currentTrackerMonth
        )
        if (existing == null) {
            saveSchedule(
                existingId = null,
                title = title,
                description = description,
                startTime = startTime,
                endTime = endTime,
                status = "PENDING",
                repeatDays = repeatDays,
                reminderEnabled = reminderEnabled,
                recordDate = recordDate,
                linkedTaskId = linkedTaskId,
                linkedTaskTitle = linkedTaskTitle,
                planningScope = planningScope,
                category = category,
                priority = priority,
                privateOnly = privateOnly,
                isOwnDoc = true,
                notifyChangeReason = notifyChangeReason
            )
            return
        }

        viewModelScope.launch {
            val existingVersions = repository.getRoutineVersions(existing.id)
            // Preserve the old routine snapshot from its original start date if no baseline version exists yet
            if (existingVersions.isEmpty() && effectiveDate > existing.recordDate) {
                repository.upsertRoutineVersion(
                    RoutineVersionEntity(
                        id = "rv_base_${existing.id}",
                        scheduleId = existing.id,
                        userId = existing.userId.ifBlank { currentUserId },
                        effectiveFromDate = existing.recordDate.ifBlank { "2020-01-01" },
                        title = existing.title,
                        startTime = existing.startTime,
                        endTime = existing.endTime,
                        repeatDaysCsv = SmartPlannerEngine.repeatDaysToCsv(existing.repeatDays),
                        active = true,
                        createdAtMillis = System.currentTimeMillis() - 10L
                    )
                )
            }
            // Insert new effective-dated version without overwriting historical records
            repository.upsertRoutineVersion(
                RoutineVersionEntity(
                    id = "rv_${UUID.randomUUID().toString().take(12)}",
                    scheduleId = existing.id,
                    userId = currentUserId,
                    effectiveFromDate = effectiveDate,
                    title = title.trim(),
                    startTime = startTime,
                    endTime = endTime,
                    repeatDaysCsv = SmartPlannerEngine.repeatDaysToCsv(repeatDays),
                    active = active,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            // If change takes effect today or earlier, also update base schedule document immediately
            if (effectiveDate <= today) {
                saveSchedule(
                    existingId = existing.id,
                    title = title,
                    description = description,
                    startTime = startTime,
                    endTime = endTime,
                    status = existing.status,
                    repeatDays = repeatDays,
                    reminderEnabled = reminderEnabled && active,
                    recordDate = existing.recordDate.ifBlank { recordDate },
                    linkedTaskId = linkedTaskId,
                    linkedTaskTitle = linkedTaskTitle,
                    planningScope = planningScope,
                    category = category,
                    priority = priority,
                    privateOnly = privateOnly,
                    isOwnDoc = existing.userId == currentUserId,
                    notifyChangeReason = notifyChangeReason
                )
            } else {
                _uiState.update {
                    it.copy(snackbarMessage = "Scheduled '${title.trim()}' change from $effectiveDate (past records preserved)")
                }
            }
        }
    }

    fun toggleRoutineActive(schedule: DailySchedule, active: Boolean) {
        saveRoutineWithEffectiveDate(
            existing = schedule,
            title = schedule.title,
            description = schedule.description,
            startTime = schedule.startTime,
            endTime = schedule.endTime,
            repeatDays = schedule.repeatDays,
            reminderEnabled = schedule.reminderEnabled && active,
            recordDate = schedule.recordDate,
            category = schedule.category,
            priority = schedule.priority,
            planningScope = schedule.planningScope,
            privateOnly = schedule.privateOnly,
            active = active,
            effectiveMode = RoutineChangeEffectiveMode.FROM_TODAY,
            linkedTaskId = schedule.linkedTaskId,
            linkedTaskTitle = schedule.linkedTaskTitle
        )
    }

    fun addGoalSubtask(goal: MonthlyGoal, rawTitle: String) {
        val clean = rawTitle.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val currentList = repository.getGoalSubtasks(goal.id)
            val newSubtask = GoalSubtaskEntity(
                id = "sub_${UUID.randomUUID().toString().take(12)}",
                goalId = goal.id,
                goalOwnerUid = currentUserId,
                title = clean,
                completed = false,
                orderIndex = (currentList.maxOfOrNull { it.orderIndex } ?: -1) + 1,
                updatedAtMillis = System.currentTimeMillis()
            )
            repository.upsertGoalSubtask(newSubtask)
            syncGoalProgressFromSubtasks(goal, currentList + newSubtask)
        }
    }

    fun toggleGoalSubtask(goal: MonthlyGoal, subtask: GoalSubtaskEntity) {
        viewModelScope.launch {
            val updated = subtask.copy(
                completed = !subtask.completed,
                updatedAtMillis = System.currentTimeMillis()
            )
            repository.upsertGoalSubtask(updated)
            val all = repository.getGoalSubtasks(goal.id).map {
                if (it.id == updated.id) updated else it
            }
            syncGoalProgressFromSubtasks(goal, all)
        }
    }

    fun deleteGoalSubtask(goal: MonthlyGoal, subtaskId: String) {
        viewModelScope.launch {
            repository.deleteGoalSubtask(subtaskId)
            val remaining = repository.getGoalSubtasks(goal.id).filterNot { it.id == subtaskId }
            if (remaining.isNotEmpty()) {
                syncGoalProgressFromSubtasks(goal, remaining)
            }
        }
    }

    private fun syncGoalProgressFromSubtasks(goal: MonthlyGoal, subtasks: List<GoalSubtaskEntity>) {
        if (subtasks.isEmpty()) return
        val progress = SmartPlannerEngine.buildGoalSubtaskProgress(subtasks)
        val nextStatus = when {
            progress.allCompleted -> "COMPLETED"
            progress.completedCount > 0 -> "IN_PROGRESS"
            else -> "PENDING"
        }
        if (goal.planningScope == "COMMON") {
            setCommonItemStatus(
                itemType = "MONTHLY_GOAL",
                itemId = goal.id,
                itemTitle = goal.title,
                status = nextStatus,
                recordDate = goal.startDate.ifBlank { DateTimeUtils.todayDate() },
                progressValue = progress.progressPercent.toDouble()
            )
        } else {
            saveMonthlyGoal(
                existingId = goal.id,
                title = goal.title,
                description = goal.description,
                category = goal.category,
                targetYear = goal.targetYear,
                targetMonth = goal.targetMonth,
                startDate = goal.startDate,
                endDate = goal.endDate,
                targetValue = 100.0,
                completedValue = progress.progressPercent.toDouble(),
                unitLabel = "%",
                priority = goal.priority,
                status = nextStatus,
                reminderEnabled = goal.reminderEnabled,
                planningScope = goal.planningScope,
                privateOnly = goal.privateOnly,
                isOwnDoc = goal.userId == currentUserId
            )
        }
    }

    fun saveWeeklyGoal(
        existingId: String?,
        monthlyGoalId: String,
        title: String,
        description: String,
        category: String,
        targetYear: Long,
        targetMonth: Long,
        weekIndex: Long,
        weekStartDate: String,
        weekEndDate: String,
        deadlineDate: String,
        targetValue: Double = 1.0,
        completedValue: Double = 0.0,
        priority: String = "MEDIUM",
        status: String = "PENDING",
        reminderEnabled: Boolean = false,
        planningScope: String = "PERSONAL",
        privateOnly: Boolean = false,
        isOwnDoc: Boolean = true
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.saveWeeklyGoal(
                existingId = existingId,
                monthlyGoalId = monthlyGoalId,
                title = title,
                description = description,
                category = category,
                targetYear = targetYear,
                targetMonth = targetMonth,
                weekIndex = weekIndex,
                weekStartDate = weekStartDate,
                weekEndDate = weekEndDate,
                deadlineDate = deadlineDate,
                targetValue = targetValue,
                completedValue = completedValue,
                priority = priority,
                status = status,
                reminderEnabled = reminderEnabled,
                profile = state.profile,
                space = state.activeSpace,
                planningScope = planningScope,
                privateOnly = privateOnly,
                isOwnDoc = isOwnDoc
            )
            val savedId = res.getOrNull()
            if (res.isSuccess && !savedId.isNullOrBlank()) {
                val remKey = "wgoal_$savedId"
                if (reminderEnabled && state.planningSettings.goalDeadlineRemindersEnabled) {
                    val triggerMs = GoalPlanningEngine.parseDateTimeToMillis(deadlineDate.ifBlank { weekEndDate }, "09:00 AM", 9, 0)
                    if (triggerMs != null) {
                        AlarmScheduler.scheduleReminderAtMillis(
                            context = appContext,
                            reminderKey = remKey,
                            category = "goal_deadline",
                            title = "📌 Weekly Target Due: ${title.trim()}",
                            body = "Week $weekIndex target due on ${deadlineDate.ifBlank { weekEndDate }}.",
                            triggerAtMillis = triggerMs
                        )
                    }
                } else {
                    AlarmScheduler.cancelReminder(appContext, remKey)
                }
            }
            postFeedback(
                res,
                if (planningScope == "COMMON") {
                    if (existingId.isNullOrBlank()) "Common weekly goal added" else "Common weekly goal updated"
                } else {
                    if (existingId.isNullOrBlank()) "Weekly goal added" else "Weekly goal updated"
                }
            )
        }
    }

    fun updateWeeklyGoalManualProgress(goal: WeeklyGoal, newCompletedValue: Double) {
        val clamped = newCompletedValue.coerceIn(0.0, goal.targetValue.coerceAtLeast(1.0))
        val nextStatus = when {
            clamped >= goal.targetValue -> "COMPLETED"
            clamped > 0.0 -> "IN_PROGRESS"
            else -> "PENDING"
        }
        if (goal.planningScope == "COMMON") {
            setCommonItemStatus(
                itemType = "WEEKLY_GOAL",
                itemId = goal.id,
                itemTitle = goal.title,
                status = nextStatus,
                recordDate = goal.weekStartDate.ifBlank { DateTimeUtils.todayDate() },
                progressValue = clamped
            )
            return
        }
        saveWeeklyGoal(
            existingId = goal.id,
            monthlyGoalId = goal.monthlyGoalId,
            title = goal.title,
            description = goal.description,
            category = goal.category,
            targetYear = goal.targetYear,
            targetMonth = goal.targetMonth,
            weekIndex = goal.weekIndex,
            weekStartDate = goal.weekStartDate,
            weekEndDate = goal.weekEndDate,
            deadlineDate = goal.deadlineDate,
            targetValue = goal.targetValue,
            completedValue = clamped,
            priority = goal.priority,
            status = nextStatus,
            reminderEnabled = goal.reminderEnabled,
            planningScope = goal.planningScope,
            privateOnly = goal.privateOnly,
            isOwnDoc = goal.userId == currentUserId
        )
    }

    fun divideMonthlyGoalIntoWeeklyGoals(
        monthlyGoal: MonthlyGoal,
        weekEntries: List<Pair<com.example.util.CalendarWeekSpan, String>>
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            var created = 0
            for ((span, rawTitle) in weekEntries) {
                val cleanTitle = rawTitle.trim()
                if (cleanTitle.isBlank()) continue
                val res = repository.saveWeeklyGoal(
                    existingId = null,
                    monthlyGoalId = monthlyGoal.id,
                    title = cleanTitle,
                    description = "Part of ${monthlyGoal.title}",
                    category = monthlyGoal.category,
                    targetYear = span.year.toLong(),
                    targetMonth = span.month.toLong(),
                    weekIndex = span.weekIndex.toLong(),
                    weekStartDate = span.startDate,
                    weekEndDate = span.endDate,
                    deadlineDate = span.endDate,
                    targetValue = 1.0,
                    completedValue = 0.0,
                    priority = monthlyGoal.priority,
                    status = "PENDING",
                    reminderEnabled = monthlyGoal.reminderEnabled,
                    profile = state.profile,
                    space = state.activeSpace,
                    planningScope = monthlyGoal.planningScope,
                    privateOnly = monthlyGoal.privateOnly
                )
                if (res.isSuccess) created++
            }
            if (created > 0) {
                _uiState.update { it.copy(snackbarMessage = "Created $created weekly goal(s) under ${monthlyGoal.title}") }
            }
        }
    }

    fun deleteWeeklyGoal(goalId: String) {
        viewModelScope.launch {
            val state = _uiState.value
            val childTaskIds = state.tasks.filter { it.weeklyGoalId == goalId }.map { it.id }
            AlarmScheduler.cancelReminder(appContext, "wgoal_$goalId")
            val res = repository.deleteWeeklyGoalWithUnlink(goalId, childTaskIds)
            postFeedback(res, "Weekly goal deleted (linked daily tasks preserved)")
        }
    }

    // --- TRACKER CRUD ACTIONS ---

    fun saveSchedule(
        existingId: String?,
        title: String,
        description: String,
        startTime: String,
        endTime: String,
        status: String,
        repeatDays: List<Long>,
        reminderEnabled: Boolean,
        recordDate: String = DateTimeUtils.todayDate(),
        linkedTaskId: String = "",
        linkedTaskTitle: String = "",
        planningScope: String = "PERSONAL",
        category: String = "OTHER",
        priority: String = "MEDIUM",
        privateOnly: Boolean = false,
        isOwnDoc: Boolean = true,
        notifyChangeReason: String? = null
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            if (isPreviewMode) {
                val localId = existingId ?: "prev_s_${UUID.randomUUID().toString().take(8)}"
                val item = DailySchedule(
                    id = localId,
                    userId = currentUserId,
                    authorName = "Preview User",
                    recordDate = if (GoalPlanningEngine.isValidIsoDate(recordDate.trim())) recordDate.trim() else DateTimeUtils.todayDate(),
                    title = title.trim().ifBlank { "Activity" }.take(120),
                    description = description.trim().take(500),
                    startTime = DateTimeUtils.formatTo12Hour(startTime.ifBlank { "07:00 AM" }),
                    endTime = DateTimeUtils.formatTo12Hour(endTime.ifBlank { "08:00 AM" }),
                    status = if (status in listOf("PENDING", "COMPLETED", "SKIPPED")) status else "PENDING",
                    repeatDays = repeatDays.filter { it in 1L..7L }.distinct().sorted(),
                    reminderEnabled = reminderEnabled,
                    linkedTaskId = linkedTaskId.trim(),
                    linkedTaskTitle = linkedTaskTitle.trim(),
                    planningScope = if (planningScope == "COMMON") "COMMON" else "PERSONAL",
                    category = category,
                    priority = priority,
                    privateOnly = if (planningScope == "COMMON") false else privateOnly
                )
                _uiState.update { st ->
                    val next = (st.schedules.filterNot { it.id == localId } + item)
                        .sortedBy { s -> DateTimeUtils.parseTimeMinutes(s.startTime) ?: 0 }
                    st.copy(schedules = next, snackbarMessage = "Saved in Preview Mode (local only)")
                }
                return@launch
            }
            val res = repository.saveSchedule(
                existingId = existingId,
                title = title,
                description = description,
                startTime = startTime,
                endTime = endTime,
                status = status,
                repeatDays = repeatDays,
                reminderEnabled = reminderEnabled,
                recordDate = recordDate,
                profile = state.profile,
                space = state.activeSpace,
                linkedTaskId = linkedTaskId,
                linkedTaskTitle = linkedTaskTitle,
                planningScope = planningScope,
                category = category,
                priority = priority,
                privateOnly = privateOnly,
                isOwnDoc = isOwnDoc,
                notifyChangeReason = notifyChangeReason
            )
            val savedId = res.getOrNull()
            if (res.isSuccess && !savedId.isNullOrBlank()) {
                val optimistic = DailySchedule(
                    id = savedId,
                    userId = if (isOwnDoc) currentUserId else (state.sharedSchedules.firstOrNull { it.id == savedId }?.userId ?: currentUserId),
                    authorName = state.profile?.displayName?.ifBlank { "Member" } ?: "Member",
                    sharedSpaceId = if (planningScope == "COMMON" || (!privateOnly && (state.profile?.shareSchedule ?: true))) state.activeSpace?.id.orEmpty() else "",
                    sharingPermission = if ((planningScope == "COMMON" || (!privateOnly && (state.profile?.shareSchedule ?: true))) && (state.activeSpace?.memberUids?.isNotEmpty() == true)) "SHARED" else "PRIVATE",
                    sharedViewerUids = if (planningScope == "COMMON" || (!privateOnly && (state.profile?.shareSchedule ?: true))) state.activeSpace?.memberUids?.distinct()?.take(2).orEmpty() else emptyList(),
                    recordDate = if (GoalPlanningEngine.isValidIsoDate(recordDate.trim())) recordDate.trim() else DateTimeUtils.todayDate(),
                    title = title.trim().ifBlank { "Activity" }.take(120),
                    description = description.trim().take(500),
                    startTime = DateTimeUtils.formatTo12Hour(startTime.ifBlank { "07:00 AM" }),
                    endTime = DateTimeUtils.formatTo12Hour(endTime.ifBlank { "08:00 AM" }),
                    status = if (status in listOf("PENDING", "COMPLETED", "SKIPPED")) status else "PENDING",
                    repeatDays = repeatDays.filter { it in 1L..7L }.distinct().sorted(),
                    reminderEnabled = reminderEnabled,
                    linkedTaskId = linkedTaskId.trim(),
                    linkedTaskTitle = linkedTaskTitle.trim(),
                    planningScope = if (planningScope == "COMMON") "COMMON" else "PERSONAL",
                    category = category,
                    priority = priority,
                    privateOnly = if (planningScope == "COMMON") false else privateOnly
                )
                _uiState.update { st ->
                    if (isOwnDoc) {
                        val nextOwn = (st.schedules.filterNot { it.id == savedId } + optimistic)
                            .sortedBy { s -> DateTimeUtils.parseTimeMinutes(s.startTime) ?: 0 }
                        st.copy(schedules = nextOwn)
                    } else {
                        val nextShared = (st.sharedSchedules.filterNot { it.id == savedId } + optimistic)
                            .sortedBy { s -> DateTimeUtils.parseTimeMinutes(s.startTime) ?: 0 }
                        st.copy(sharedSchedules = nextShared)
                    }
                }
                val remKey = "sched_$savedId"
                val allowReminder = if (planningScope == "COMMON") {
                    state.planningSettings.commonScheduleAlertsEnabled
                } else {
                    state.planningSettings.scheduleRemindersEnabled && state.profile?.notifySchedule != false
                }
                if (reminderEnabled && allowReminder && status != "COMPLETED") {
                    val triggerMs = GoalPlanningEngine.parseDateTimeToMillis(recordDate, startTime, 8, 0)
                    if (triggerMs != null) {
                        val prefix = if (planningScope == "COMMON") "🤝 Common Schedule" else "⏰ Schedule"
                        AlarmScheduler.scheduleReminderAtMillis(
                            context = appContext,
                            reminderKey = remKey,
                            category = if (planningScope == "COMMON") "common_schedule" else "schedule",
                            title = "$prefix: ${title.trim()}",
                            body = "${DateTimeUtils.formatTo12Hour(startTime)} – ${DateTimeUtils.formatTo12Hour(endTime)}",
                            triggerAtMillis = triggerMs
                        )
                    }
                } else {
                    AlarmScheduler.cancelReminder(appContext, remKey)
                }

                // Opt-in setting: optionally auto-complete linked personal To-Do task when personal schedule completes
                if (planningScope != "COMMON" && status == "COMPLETED" && linkedTaskId.isNotBlank() && state.planningSettings.autoCompleteTaskFromSchedule) {
                    val linkedTask = state.tasks.firstOrNull { it.id == linkedTaskId }
                    if (linkedTask != null && linkedTask.status != "COMPLETED") {
                        repository.saveTask(
                            existingId = linkedTask.id,
                            title = linkedTask.title,
                            description = linkedTask.description,
                            dueTime = linkedTask.dueTime,
                            priority = linkedTask.priority,
                            status = "COMPLETED",
                            recordDate = linkedTask.recordDate,
                            profile = state.profile,
                            space = state.activeSpace,
                            category = linkedTask.category,
                            startDate = linkedTask.startDate,
                            deadlineDate = linkedTask.deadlineDate,
                            reminderEnabled = linkedTask.reminderEnabled,
                            monthlyGoalId = linkedTask.monthlyGoalId,
                            weeklyGoalId = linkedTask.weeklyGoalId,
                            originalRecordDate = linkedTask.originalRecordDate,
                            carryForwardCount = linkedTask.carryForwardCount,
                            carryForwardHistory = linkedTask.carryForwardHistory,
                            completedDate = DateTimeUtils.todayDate(),
                            planningScope = linkedTask.planningScope,
                            privateOnly = linkedTask.privateOnly,
                            isOwnDoc = linkedTask.userId == currentUserId
                        )
                    }
                }
            }
            postFeedback(
                res,
                if (planningScope == "COMMON") {
                    if (existingId.isNullOrBlank()) "Common activity added for both users" else "Common activity updated"
                } else {
                    "Schedule saved"
                }
            )
        }
    }

    fun deleteSchedule(id: String) {
        if (isPreviewMode) {
            _uiState.update { st ->
                st.copy(
                    schedules = st.schedules.filterNot { it.id == id },
                    habitLogs = st.habitLogs.filterNot { it.scheduleId == id },
                    snackbarMessage = "Deleted in Preview Mode"
                )
            }
            return
        }
        AlarmScheduler.cancelReminder(appContext, "sched_$id")
        viewModelScope.launch {
            repository.deleteHabitLogsForSchedule(id)
            repository.deleteRoutineVersionsForSchedule(id)
        }
        deleteFrom(BhindlaRepository.COL_SCHEDULES, id, "Activity deleted")
    }

    fun saveTask(
        existingId: String?,
        title: String,
        description: String,
        dueTime: String,
        priority: String,
        status: String,
        recordDate: String = DateTimeUtils.todayDate(),
        category: String = "OTHER",
        startDate: String = "",
        deadlineDate: String = "",
        reminderEnabled: Boolean = false,
        monthlyGoalId: String = "",
        weeklyGoalId: String = "",
        originalRecordDate: String = "",
        carryForwardCount: Long = 0L,
        carryForwardHistory: List<String> = emptyList(),
        completedDate: String = "",
        planningScope: String = "PERSONAL",
        privateOnly: Boolean = false,
        isOwnDoc: Boolean = true,
        notifyChangeReason: String? = null
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            if (isPreviewMode) {
                val localId = existingId ?: "prev_t_${UUID.randomUUID().toString().take(8)}"
                val item = TaskItem(
                    id = localId,
                    userId = currentUserId,
                    authorName = "Preview User",
                    recordDate = if (GoalPlanningEngine.isValidIsoDate(recordDate.trim())) recordDate.trim() else DateTimeUtils.todayDate(),
                    title = title.trim().ifBlank { "Task" }.take(120),
                    description = description.trim().take(500),
                    dueTime = dueTime.ifBlank { "06:00 PM" },
                    priority = priority,
                    status = status,
                    category = category,
                    startDate = startDate,
                    deadlineDate = deadlineDate,
                    reminderEnabled = reminderEnabled,
                    monthlyGoalId = monthlyGoalId,
                    weeklyGoalId = weeklyGoalId,
                    originalRecordDate = originalRecordDate,
                    carryForwardCount = carryForwardCount,
                    carryForwardHistory = carryForwardHistory,
                    completedDate = if (status == "COMPLETED") DateTimeUtils.todayDate() else completedDate,
                    planningScope = if (planningScope == "COMMON") "COMMON" else "PERSONAL",
                    privateOnly = if (planningScope == "COMMON") false else privateOnly
                )
                _uiState.update { st ->
                    st.copy(
                        tasks = st.tasks.filterNot { it.id == localId } + item,
                        snackbarMessage = "Saved in Preview Mode (local only)"
                    )
                }
                return@launch
            }
            val resolvedMonthlyId = if (monthlyGoalId.isNotBlank()) monthlyGoalId
            else if (weeklyGoalId.isNotBlank()) {
                (state.weeklyGoals + state.sharedWeeklyGoals).firstOrNull { it.id == weeklyGoalId }?.monthlyGoalId.orEmpty()
            } else ""
            val res = repository.saveTask(
                existingId = existingId,
                title = title,
                description = description,
                dueTime = dueTime,
                priority = priority,
                status = status,
                recordDate = recordDate,
                profile = state.profile,
                space = state.activeSpace,
                category = category,
                startDate = startDate,
                deadlineDate = deadlineDate,
                reminderEnabled = reminderEnabled,
                monthlyGoalId = resolvedMonthlyId,
                weeklyGoalId = weeklyGoalId,
                originalRecordDate = originalRecordDate,
                carryForwardCount = carryForwardCount,
                carryForwardHistory = carryForwardHistory,
                completedDate = completedDate,
                planningScope = planningScope,
                privateOnly = privateOnly,
                isOwnDoc = isOwnDoc,
                notifyChangeReason = notifyChangeReason
            )
            val savedId = res.getOrNull()
            if (res.isSuccess && !savedId.isNullOrBlank()) {
                val safeRecDate = if (GoalPlanningEngine.isValidIsoDate(recordDate.trim())) recordDate.trim() else DateTimeUtils.todayDate()
                val optimisticTask = TaskItem(
                    id = savedId,
                    userId = if (isOwnDoc) currentUserId else (state.sharedTasks.firstOrNull { it.id == savedId }?.userId ?: currentUserId),
                    authorName = state.profile?.displayName?.ifBlank { "Member" } ?: "Member",
                    sharedSpaceId = if (planningScope == "COMMON" || (!privateOnly && (state.profile?.shareTasks ?: true))) state.activeSpace?.id.orEmpty() else "",
                    sharingPermission = if ((planningScope == "COMMON" || (!privateOnly && (state.profile?.shareTasks ?: true))) && (state.activeSpace?.memberUids?.isNotEmpty() == true)) "SHARED" else "PRIVATE",
                    sharedViewerUids = if (planningScope == "COMMON" || (!privateOnly && (state.profile?.shareTasks ?: true))) state.activeSpace?.memberUids?.distinct()?.take(2).orEmpty() else emptyList(),
                    recordDate = safeRecDate,
                    title = title.trim().ifBlank { "Task" }.take(120),
                    description = description.trim().take(500),
                    dueTime = dueTime.trim().take(10),
                    priority = priority,
                    status = if (status in listOf("PENDING", "COMPLETED", "MISSED", "SKIPPED")) status else "PENDING",
                    category = category,
                    startDate = startDate.trim(),
                    deadlineDate = deadlineDate.trim().ifBlank { safeRecDate },
                    reminderEnabled = reminderEnabled,
                    monthlyGoalId = resolvedMonthlyId,
                    weeklyGoalId = weeklyGoalId,
                    originalRecordDate = originalRecordDate.ifBlank { safeRecDate },
                    carryForwardCount = carryForwardCount,
                    carryForwardHistory = carryForwardHistory,
                    completedDate = if (status == "COMPLETED") completedDate.ifBlank { DateTimeUtils.todayDate() } else "",
                    planningScope = if (planningScope == "COMMON") "COMMON" else "PERSONAL",
                    privateOnly = if (planningScope == "COMMON") false else privateOnly
                )
                _uiState.update { st ->
                    if (isOwnDoc) {
                        st.copy(tasks = listOf(optimisticTask) + st.tasks.filterNot { it.id == savedId })
                    } else {
                        st.copy(sharedTasks = listOf(optimisticTask) + st.sharedTasks.filterNot { it.id == savedId })
                    }
                }
                val remKey = "task_$savedId"
                val allowReminder = if (planningScope == "COMMON") {
                    state.planningSettings.commonTaskAlertsEnabled
                } else {
                    state.planningSettings.taskRemindersEnabled && state.profile?.notifyTasks != false
                }
                if (reminderEnabled && status != "COMPLETED" && status != "SKIPPED" && allowReminder) {
                    val triggerMs = GoalPlanningEngine.parseDateTimeToMillis(recordDate, dueTime, 18, 0)
                    if (triggerMs != null) {
                        val prefix = if (planningScope == "COMMON") "🤝 Common Task" else "✅ Task Reminder"
                        AlarmScheduler.scheduleReminderAtMillis(
                            context = appContext,
                            reminderKey = remKey,
                            category = if (planningScope == "COMMON") "common_tasks" else "task",
                            title = "$prefix: ${title.trim()}",
                            body = if (dueTime.isNotBlank()) "Due at ${DateTimeUtils.formatTo12Hour(dueTime)}" else "Scheduled for $recordDate",
                            triggerAtMillis = triggerMs
                        )
                    }
                } else {
                    AlarmScheduler.cancelReminder(appContext, remKey)
                }
            }
            postFeedback(
                res,
                if (planningScope == "COMMON") {
                    if (existingId.isNullOrBlank()) "Common task created" else "Common task updated"
                } else {
                    if (existingId.isNullOrBlank()) "Task saved" else "Task updated"
                }
            )
        }
    }

    fun toggleTaskCompletion(task: TaskItem) {
        if (task.planningScope == "COMMON") {
            val myCurrent = GoalPlanningEngine.resolveIndividualStatus(
                itemType = "TASK",
                itemId = task.id,
                userId = currentUserId,
                creatorUserId = task.userId,
                creatorFallbackStatus = task.status,
                completions = _uiState.value.sharedCompletions
            )
            val nextStatus = if (myCurrent == "COMPLETED") "PENDING" else "COMPLETED"
            setCommonItemStatus(
                itemType = "TASK",
                itemId = task.id,
                itemTitle = task.title,
                status = nextStatus,
                recordDate = task.recordDate
            )
            return
        }
        val nextStatus = if (task.status == "COMPLETED") "PENDING" else "COMPLETED"
        saveTask(
            existingId = task.id,
            title = task.title,
            description = task.description,
            dueTime = task.dueTime,
            priority = task.priority,
            status = nextStatus,
            recordDate = task.recordDate,
            category = task.category,
            startDate = task.startDate,
            deadlineDate = task.deadlineDate,
            reminderEnabled = task.reminderEnabled,
            monthlyGoalId = task.monthlyGoalId,
            weeklyGoalId = task.weeklyGoalId,
            originalRecordDate = task.originalRecordDate,
            carryForwardCount = task.carryForwardCount,
            carryForwardHistory = task.carryForwardHistory,
            completedDate = if (nextStatus == "COMPLETED") DateTimeUtils.todayDate() else "",
            planningScope = task.planningScope,
            privateOnly = task.privateOnly,
            isOwnDoc = task.userId == currentUserId
        )
    }

    fun markTaskSkipped(task: TaskItem) {
        if (task.planningScope == "COMMON") {
            setCommonItemStatus(
                itemType = "TASK",
                itemId = task.id,
                itemTitle = task.title,
                status = "SKIPPED",
                recordDate = task.recordDate
            )
            return
        }
        saveTask(
            existingId = task.id,
            title = task.title,
            description = task.description,
            dueTime = task.dueTime,
            priority = task.priority,
            status = "SKIPPED",
            recordDate = task.recordDate,
            category = task.category,
            startDate = task.startDate,
            deadlineDate = task.deadlineDate,
            reminderEnabled = false,
            monthlyGoalId = task.monthlyGoalId,
            weeklyGoalId = task.weeklyGoalId,
            originalRecordDate = task.originalRecordDate,
            carryForwardCount = task.carryForwardCount,
            carryForwardHistory = task.carryForwardHistory,
            completedDate = "",
            planningScope = task.planningScope,
            privateOnly = task.privateOnly,
            isOwnDoc = task.userId == currentUserId
        )
    }

    fun rescheduleOrCarryForwardTask(
        task: TaskItem,
        newDate: String,
        reasonLabel: String,
        alsoUpdateLinkedSchedules: Boolean
    ) {
        viewModelScope.launch {
            val plan = GoalPlanningEngine.buildCarryForwardPlan(task, newDate, reasonLabel)
            val res = repository.carryForwardTaskUpdate(
                taskId = plan.taskId,
                newRecordDate = plan.toDate,
                originalRecordDate = plan.preservedOriginalDate,
                deadlineDate = plan.preservedDeadlineDate,
                carryForwardCount = plan.nextCarryForwardCount,
                carryForwardHistory = plan.nextHistory,
                newStatus = "PENDING"
            )
            if (res.isSuccess && alsoUpdateLinkedSchedules) {
                val linkedIds = _uiState.value.schedules
                    .filter { it.linkedTaskId == task.id }
                    .map { it.id }
                if (linkedIds.isNotEmpty()) {
                    repository.updateScheduleDates(linkedIds, newDate)
                }
            }
            if (res.isSuccess) {
                val extra = if (alsoUpdateLinkedSchedules) " & linked schedule updated" else ""
                _uiState.update {
                    it.copy(snackbarMessage = "↪️ Moved '${task.title}' to $newDate$extra")
                }
            } else {
                postFeedback(res, "Rescheduled task")
            }
        }
    }

    fun deleteTask(id: String) {
        if (isPreviewMode) {
            _uiState.update { st ->
                st.copy(
                    tasks = st.tasks.filterNot { it.id == id },
                    snackbarMessage = "Deleted in Preview Mode"
                )
            }
            return
        }
        viewModelScope.launch {
            val linkedScheduleIds = _uiState.value.schedules
                .filter { it.linkedTaskId == id }
                .map { it.id }
            AlarmScheduler.cancelReminder(appContext, "task_$id")
            val res = repository.deleteTaskWithUnlink(id, linkedScheduleIds)
            postFeedback(res, "Task deleted")
        }
    }

    fun saveFood(
        existingId: String?, category: String, foodName: String, quantity: Double,
        unit: String, mealTime: String, notes: String, photoUri: String?,
        recordDate: String = DateTimeUtils.todayDate()
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.saveFood(
                existingId, category, foodName, quantity, unit, mealTime, notes,
                photoUri, recordDate, state.profile, state.activeSpace
            )
            postFeedback(res, "Food entry saved")
        }
    }

    fun deleteFood(id: String) = deleteFrom(BhindlaRepository.COL_FOOD, id, "Food entry deleted")

    fun saveMilk(
        existingId: String?, amountMl: Long, entryTime: String = DateTimeUtils.nowTime(),
        notes: String = "", recordDate: String = DateTimeUtils.todayDate()
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.saveMilk(
                existingId, amountMl, entryTime, notes, recordDate, state.profile, state.activeSpace
            )
            postFeedback(res, "+$amountMl ml milk saved")
        }
    }

    fun deleteMilk(id: String) = deleteFrom(BhindlaRepository.COL_MILK, id, "Milk entry deleted")

    fun saveProtein(
        existingId: String?, foodName: String, foodCategory: String, quantity: Double,
        unit: String, proteinGrams: Double, manualOverride: Boolean,
        entryTime: String = DateTimeUtils.nowTime(), recordDate: String = DateTimeUtils.todayDate()
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.saveProtein(
                existingId, foodName, foodCategory, quantity, unit, proteinGrams,
                manualOverride, entryTime, recordDate, state.profile, state.activeSpace
            )
            postFeedback(res, "Protein logged (${"%.1f".format(proteinGrams)} g)")
        }
    }

    fun deleteProtein(id: String) = deleteFrom(BhindlaRepository.COL_PROTEIN, id, "Protein entry deleted")

    fun saveWater(
        existingId: String?, amountMl: Long, bottleLabel: String,
        entryTime: String = DateTimeUtils.nowTime(), recordDate: String = DateTimeUtils.todayDate()
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.saveWater(
                existingId, amountMl, bottleLabel, entryTime, recordDate, state.profile, state.activeSpace
            )
            postFeedback(res, "+$amountMl ml water added")
        }
    }

    fun deleteWater(id: String) = deleteFrom(BhindlaRepository.COL_WATER, id, "Water record deleted")

    fun updateWaterTarget(targetMl: Long) {
        viewModelScope.launch {
            val res = repository.updateUserProfileFields(mapOf("waterTargetMl" to targetMl.coerceIn(500L, 10000L)))
            postFeedback(res, "Water target set to $targetMl ml")
        }
    }

    fun updateProteinTarget(targetG: Long) {
        viewModelScope.launch {
            val res = repository.updateUserProfileFields(mapOf("proteinTargetG" to targetG.coerceIn(15L, 400L)))
            postFeedback(res, "Protein target set to $targetG g")
        }
    }

    fun scheduleQuickReminder(category: String, title: String, body: String, delayMinutes: Long) {
        AlarmScheduler.scheduleReminder(appContext, "${category}_$delayMinutes", category, title, body, delayMinutes)
        _uiState.update { it.copy(snackbarMessage = "Reminder set in $delayMinutes min") }
    }

    fun saveDrinkReminder(rawConfig: DrinkReminderConfig) {
        val outcome = DrinkReminderScheduler.applyAndSchedule(appContext, currentUserId, rawConfig)
        val reloaded = DrinkReminderPrefs.load(appContext, currentUserId, rawConfig.type)
        _uiState.update { st ->
            when (rawConfig.type) {
                DrinkReminderType.WATER -> st.copy(waterReminder = reloaded, snackbarMessage = outcome.message)
                DrinkReminderType.MILK -> st.copy(milkReminder = reloaded, snackbarMessage = outcome.message)
            }
        }
    }

    fun toggleDrinkReminder(type: DrinkReminderType, enabled: Boolean) {
        val current = if (type == DrinkReminderType.WATER) _uiState.value.waterReminder else _uiState.value.milkReminder
        saveDrinkReminder(current.copy(enabled = enabled))
    }

    fun sendTestDrinkReminder(config: DrinkReminderConfig) {
        val isHindi = _uiState.value.profile?.language == "hi"
        val posted = DrinkReminderScheduler.sendTestNotification(appContext, config, isHindi)
        val msg = if (posted) {
            if (isHindi) "टेस्ट नोटिफिकेशन भेज दिया गया! वाइब्रेशन चेक करें।"
            else "Test notification sent! Check vibration & preview."
        } else {
            if (isHindi) "पहले Notifications अनुमति (Allow) चालू करें।"
            else "Enable Notification permission to preview alerts."
        }
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    private fun handlePendingDrinkLog(item: PendingDrinkLog) {
        when (item.type) {
            DrinkReminderType.WATER -> saveWater(
                existingId = null,
                amountMl = item.amountMl,
                bottleLabel = "${item.amountMl} ml (Reminder)",
                entryTime = item.entryTime,
                recordDate = item.recordDate
            )
            DrinkReminderType.MILK -> saveMilk(
                existingId = null,
                amountMl = item.amountMl,
                entryTime = item.entryTime,
                notes = "Logged from reminder",
                recordDate = item.recordDate
            )
        }
    }

    fun saveSleep(
        existingId: String?, bedTime: String, wakeTime: String, qualityRating: Long,
        notes: String, recordDate: String = DateTimeUtils.todayDate()
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.saveSleep(
                existingId, bedTime, wakeTime, qualityRating, notes, recordDate, state.profile, state.activeSpace
            )
            postFeedback(res, "Sleep record saved")
        }
    }

    fun deleteSleep(id: String) = deleteFrom(BhindlaRepository.COL_SLEEP, id, "Sleep record deleted")

    // --- SMART SLEEP MODE & WAKE-UP MODE (1-TAP + PRIVACY-SAFE AUTO-DETECT) ---

    fun setFeelingSleepy(note: String = "Feeling sleepy") {
        smartSleepMonitor.setStateManual(SmartSleepMonitor.STATE_SLEEPY, autoDetected = false)
        syncSleepStatusToCloud(
            state = SmartSleepMonitor.STATE_SLEEPY,
            sleepStartTime = "",
            wakeTime = "",
            autoDetected = false,
            statusNote = note,
            emitPartnerNotification = true
        )
        _uiState.update {
            it.copy(
                snackbarMessage = "🥱 Sleepy Mode ON — auto-switches to Sleep after ${it.smartSleep.inactivityTimeoutMinutes}m stillness"
            )
        }
    }

    fun startSleepMode(note: String = "Good night 😴") {
        val now = System.currentTimeMillis()
        val startHhmm = DateTimeUtils.formatTimeFromMillis(now)
        smartSleepMonitor.setStateManual(SmartSleepMonitor.STATE_ASLEEP, sleepStartMillis = now, autoDetected = false)
        syncSleepStatusToCloud(
            state = SmartSleepMonitor.STATE_ASLEEP,
            sleepStartTime = startHhmm,
            wakeTime = "",
            autoDetected = false,
            statusNote = note,
            emitPartnerNotification = true
        )
        _uiState.update { it.copy(snackbarMessage = "😴 Sleep Mode ON since $startHhmm — Sweet dreams!") }
    }

    fun triggerWakeUpMode(note: String = "") {
        val now = System.currentTimeMillis()
        val snap = smartSleepMonitor.readSnapshot()
        val wasAsleep = snap.state == SmartSleepMonitor.STATE_ASLEEP && snap.sleepStartedMillis > 0L
        val startMillis = snap.sleepStartedMillis
        smartSleepMonitor.setStateManual(SmartSleepMonitor.STATE_AWAKE, sleepStartMillis = 0L, autoDetected = false)
        completeWakeUpAndLog(
            wasAsleep = wasAsleep,
            sleepStartMillis = startMillis,
            wakeMillis = now,
            autoDetected = false,
            customNote = note
        )
    }

    private fun handleAutoSleepDetected(approxSleepStartMillis: Long) {
        val startHhmm = DateTimeUtils.formatTimeFromMillis(approxSleepStartMillis)
        syncSleepStatusToCloud(
            state = SmartSleepMonitor.STATE_ASLEEP,
            sleepStartTime = startHhmm,
            wakeTime = "",
            autoDetected = true,
            statusNote = "Auto-detected sleep (phone still since $startHhmm)",
            emitPartnerNotification = true
        )
    }

    private fun handleAutoWakeUpDetected(sleepStartMillis: Long, wakeMillis: Long) {
        completeWakeUpAndLog(
            wasAsleep = sleepStartMillis > 0L,
            sleepStartMillis = sleepStartMillis,
            wakeMillis = wakeMillis,
            autoDetected = true,
            customNote = ""
        )
    }

    private fun completeWakeUpAndLog(
        wasAsleep: Boolean,
        sleepStartMillis: Long,
        wakeMillis: Long,
        autoDetected: Boolean,
        customNote: String
    ) {
        val wakeHhmm = DateTimeUtils.formatTimeFromMillis(wakeMillis)
        val sleptMinutes = if (wasAsleep && sleepStartMillis > 0L && wakeMillis > sleepStartMillis) {
            ((wakeMillis - sleepStartMillis) / 60_000L).coerceIn(0L, 1440L)
        } else 0L

        val bedHhmm = if (wasAsleep && sleepStartMillis > 0L) {
            DateTimeUtils.formatTimeFromMillis(sleepStartMillis)
        } else ""

        val summaryNote = when {
            customNote.isNotBlank() -> customNote
            sleptMinutes >= 5L -> {
                val durStr = DateTimeUtils.formatDurationMinutes(sleptMinutes)
                if (autoDetected) "Auto wake-up • Slept $durStr ($bedHhmm → $wakeHhmm)"
                else "Woke up at $wakeHhmm • Slept $durStr"
            }
            else -> "Awake since $wakeHhmm"
        }

        syncSleepStatusToCloud(
            state = SmartSleepMonitor.STATE_AWAKE,
            sleepStartTime = bedHhmm,
            wakeTime = wakeHhmm,
            autoDetected = autoDetected,
            statusNote = summaryNote,
            emitPartnerNotification = true
        )

        if (sleptMinutes >= 5L) {
            val durStr = DateTimeUtils.formatDurationMinutes(sleptMinutes)
            val recordNote = if (autoDetected) {
                "Auto-logged by Smart Sleep & Wake-Up Mode"
            } else {
                "Logged via 1-Tap Sleep & Wake-Up Mode"
            }
            viewModelScope.launch {
                val state = _uiState.value
                repository.saveSleep(
                    existingId = null,
                    bedTime = bedHhmm,
                    wakeTime = wakeHhmm,
                    qualityRating = if (sleptMinutes >= 360L) 4L else 3L,
                    notes = recordNote,
                    recordDate = DateTimeUtils.formatDateFromMillis(wakeMillis),
                    profile = state.profile,
                    space = state.activeSpace
                )
            }
            if (autoDetected && _uiState.value.profile?.notifySleep != false) {
                NotificationHelper.postReminderNotification(
                    context = appContext,
                    notificationId = DateTimeUtils.stableRequestCode("auto_wake_$wakeHhmm"),
                    channelId = NotificationHelper.CHANNEL_REMINDERS,
                    title = "☀️ Good Morning! Wake-Up Mode",
                    message = "Sleep auto-logged: $durStr ($bedHhmm → $wakeHhmm)"
                )
            }
            _uiState.update {
                it.copy(snackbarMessage = "☀️ Good Morning! Sleep auto-logged: $durStr ($bedHhmm → $wakeHhmm)")
            }
        } else {
            _uiState.update { it.copy(snackbarMessage = "☀️ Wake-Up Mode ON ($wakeHhmm)") }
        }
    }

    fun setAutoSleepEnabled(enabled: Boolean) {
        smartSleepMonitor.setAutoSleepEnabled(enabled)
        _uiState.update {
            it.copy(snackbarMessage = if (enabled) "Auto-Sleep detection ON (on-device)" else "Auto-Sleep detection paused")
        }
    }

    fun setAutoWakeUpEnabled(enabled: Boolean) {
        smartSleepMonitor.setAutoWakeUpEnabled(enabled)
        _uiState.update {
            it.copy(snackbarMessage = if (enabled) "Auto Wake-Up & auto-log ON" else "Auto Wake-Up turned OFF")
        }
    }

    fun setInactivityTimeoutMinutes(minutes: Int) {
        smartSleepMonitor.setInactivityTimeoutMinutes(minutes)
        _uiState.update { it.copy(snackbarMessage = "Auto-Sleep inactivity timer set to $minutes min") }
    }

    fun setWakeConfirmMinutes(minutes: Int) {
        smartSleepMonitor.setWakeConfirmMinutes(minutes)
        _uiState.update {
            it.copy(snackbarMessage = "Auto Wake-Up confirms after $minutes min continuous screen-on")
        }
    }

    fun setBedtimeWindow(startHour: Int, startMinute: Int = 0, endHour: Int, endMinute: Int = 0) {
        smartSleepMonitor.setBedtimeWindow(startHour, startMinute, endHour, endMinute)
        val label = if (startHour < 0) {
            "Always active"
        } else {
            "${DateTimeUtils.formatHourMinute(startHour, startMinute)} – ${DateTimeUtils.formatHourMinute(endHour, endMinute)}"
        }
        _uiState.update { it.copy(snackbarMessage = "Auto Sleep/Wake window: $label") }
    }

    fun updateActiveSleepStartTime(timeText: String) {
        val totalMins = DateTimeUtils.parseTimeMinutes(timeText) ?: return
        val h24 = totalMins / 60
        val min = totalMins % 60
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            set(java.util.Calendar.HOUR_OF_DAY, h24)
            set(java.util.Calendar.MINUTE, min)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            // If chosen time is ahead of current clock (e.g., it's 1:30 AM and user edits sleep start to 10:45 PM),
            // interpret it as last night (previous day).
            if (timeInMillis > now + 5 * 60_000L) {
                add(java.util.Calendar.DAY_OF_YEAR, -1)
            }
        }
        val newStart = cal.timeInMillis
        val formatted = DateTimeUtils.formatTimeFromMillis(newStart)
        smartSleepMonitor.updateActiveSleepStartMillis(newStart)
        syncSleepStatusToCloud(
            state = SmartSleepMonitor.STATE_ASLEEP,
            sleepStartTime = formatted,
            wakeTime = "",
            autoDetected = false,
            statusNote = "Sleep start updated to $formatted",
            emitPartnerNotification = false
        )
        _uiState.update { it.copy(snackbarMessage = "😴 Sleep start time updated to $formatted") }
    }

    fun setShareLiveSleepStatus(enabled: Boolean) {
        smartSleepMonitor.setShareLiveSleepStatus(enabled)
        val snap = smartSleepMonitor.readSnapshot()
        val startHhmm = if (snap.sleepStartedMillis > 0L) DateTimeUtils.formatTimeFromMillis(snap.sleepStartedMillis) else ""
        syncSleepStatusToCloud(
            state = snap.state,
            sleepStartTime = startHhmm,
            wakeTime = if (snap.state == SmartSleepMonitor.STATE_AWAKE) DateTimeUtils.nowTime() else "",
            autoDetected = snap.autoDetected,
            statusNote = if (enabled) "Live Sleep status shared with consent" else "Private mode",
            emitPartnerNotification = false
        )
        _uiState.update {
            it.copy(
                snackbarMessage = if (enabled) {
                    "Live Sleep/Wake status sharing enabled"
                } else {
                    "🔒 Private Mode ON — live sleep status hidden immediately"
                }
            )
        }
    }

    private fun syncSleepStatusToCloud(
        state: String,
        sleepStartTime: String,
        wakeTime: String,
        autoDetected: Boolean,
        statusNote: String,
        emitPartnerNotification: Boolean
    ) {
        viewModelScope.launch {
            val ui = _uiState.value
            repository.upsertSleepStatus(
                state = state,
                sleepStartTime = sleepStartTime,
                wakeTime = wakeTime,
                autoDetected = autoDetected,
                statusNote = statusNote,
                shareLiveStatus = ui.smartSleep.shareLiveSleepStatus,
                profile = ui.profile,
                space = ui.activeSpace,
                emitPartnerNotification = emitPartnerNotification
            )
        }
    }

    fun saveAlarm(
        existingId: String?, label: String, hour: Int, minute: Int,
        enabled: Boolean, repeatDays: List<Long>, soundUri: String, soundName: String
    ) {
        if (isPreviewMode) {
            val id = existingId?.takeIf { it.isNotBlank() } ?: "prev_alarm_${System.currentTimeMillis()}"
            val cleanLabel = label.trim().ifBlank { "Wake-Up Alarm" }.take(100)
            val record = com.example.data.model.AlarmRecord(
                id = id,
                userId = currentUserId,
                label = cleanLabel,
                hour = hour.coerceIn(0, 23).toLong(),
                minute = minute.coerceIn(0, 59).toLong(),
                enabled = enabled,
                repeatDays = repeatDays.take(7),
                soundUri = soundUri,
                soundName = soundName.ifBlank { "Default Alarm" }
            )
            _uiState.update { st ->
                val updated = if (existingId.isNullOrBlank()) st.alarms + record
                else st.alarms.map { if (it.id == id) record else it }
                st.copy(alarms = updated)
            }
            val entity = com.example.data.local.CachedAlarmEntity(
                id = id,
                userId = currentUserId,
                label = cleanLabel,
                hour = hour.coerceIn(0, 23),
                minute = minute.coerceIn(0, 59),
                enabled = enabled,
                repeatDaysCsv = repeatDays.take(7).joinToString(","),
                soundUri = soundUri,
                soundName = soundName.ifBlank { "Default Alarm" }
            )
            val outcome = AlarmScheduler.scheduleAlarm(appContext, entity)
            _uiState.update { it.copy(snackbarMessage = outcome.message) }
            return
        }
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.saveAlarm(
                existingId, label, hour, minute, enabled, repeatDays, soundUri, soundName,
                state.profile, state.activeSpace
            )
            postFeedback(res, res.getOrNull() ?: "Alarm saved")
        }
    }

    fun deleteAlarm(id: String) {
        if (isPreviewMode) {
            AlarmScheduler.cancelAlarm(appContext, id)
            _uiState.update { st ->
                st.copy(
                    alarms = st.alarms.filterNot { it.id == id },
                    snackbarMessage = "Alarm deleted"
                )
            }
            return
        }
        deleteFrom(BhindlaRepository.COL_ALARMS, id, "Alarm deleted")
    }

    fun sendRemoteRing(targetUserId: String, message: String, bypassSilent: Boolean = true) {
        if (isPreviewMode) {
            val sender = _uiState.value.profile?.displayName ?: "Bhindla Preview"
            AlarmScheduler.triggerRemoteRing(
                context = appContext,
                ringId = "local_test_${System.currentTimeMillis()}",
                senderName = sender,
                message = message.trim().ifBlank { "Remote Ring Preview Test" },
                forceMaxVolume = bypassSilent
            )
            _uiState.update {
                it.copy(snackbarMessage = "🔔 Preview Mode: Rang this phone locally (Sign in to ring a connected friend's phone).")
            }
            return
        }
        viewModelScope.launch {
            val state = _uiState.value
            val cleanMsg = message.trim().ifBlank { "Remote Ring from Bhindla" }.take(160)
            val ringId = "ring_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"

            // 1. ALWAYS fire Offline Direct Ring over Local Wi-Fi / Mobile Hotspot (zero internet needed!)
            val lanOutcome = offlineDirectRingManager.sendOfflineRing(
                ringId = ringId,
                message = cleanMsg,
                bypassSilent = bypassSilent
            )

            // 2. Also send via Cloud Firestore (offline-safe: delivers online across cities, or queues locally)
            val cloudRes = repository.sendRemoteRing(
                senderDeviceId = localDeviceId,
                targetUserId = targetUserId,
                message = cleanMsg,
                bypassSilent = bypassSilent,
                profile = state.profile,
                space = state.activeSpace,
                customRingId = ringId
            )

            if (lanOutcome.deliveredViaLocalNetwork) {
                _uiState.update { it.copy(activeOfflineRingId = ringId) }
            }

            val online = state.isOnline
            val feedback = when {
                online && lanOutcome.peerCountReached > 0 ->
                    "🔔 Ringing via Cloud & Local Wi-Fi (${lanOutcome.peerCountReached} nearby) — Silent Bypass ON!"
                online && cloudRes.isSuccess ->
                    if (state.activeSpace != null) "🔔 Ringing connected app (Silent Bypass ON)!"
                    else "🔔 Remote ring sent to your connected device!"
                !online && lanOutcome.deliveredViaLocalNetwork ->
                    if (lanOutcome.peerCountReached > 0) {
                        "📶 Offline Direct Ring sent to ${lanOutcome.peerCountReached} connected phone via Wi-Fi/Hotspot!"
                    } else {
                        "📶 Offline Wi-Fi/Hotspot Ring broadcasted! Ensure the connected phone is on the same Wi-Fi/Hotspot with Ring Guard ON."
                    }
                else ->
                    "✈️ Offline: Ring queued for reconnect. For instant zero-internet ring, connect both phones on same Wi-Fi or Hotspot."
            }
            _uiState.update { it.copy(snackbarMessage = feedback) }
        }
    }

    fun stopSentRemoteRing(ringId: String) {
        viewModelScope.launch {
            offlineDirectRingManager.sendOfflineStop(ringId)
            _uiState.update { it.copy(activeOfflineRingId = null) }
            val res = repository.updateRemoteRingStatus(ringId, "STOPPED")
            postFeedback(res, "Stopped connected ring")
        }
    }

    fun saveManualPeerIp(ip: String) {
        offlineDirectRingManager.saveManualPeerIp(ip)
        offlineDirectRingManager.pingLocalPeersNow()
        _uiState.update {
            it.copy(
                snackbarMessage = if (ip.isBlank()) "Cleared manual local IP" else "Saved Offline Direct Ring IP: ${ip.trim()}"
            )
        }
    }

    fun refreshOfflinePeers() {
        networkMonitor.refreshState()
        offlineDirectRingManager.pingLocalPeersNow()
        _uiState.update { it.copy(snackbarMessage = "Scanning local Wi-Fi / Hotspot for connected Bhindla phones...") }
    }

    fun testSilentBypassRingLocally(message: String) {
        val sender = _uiState.value.profile?.displayName ?: "Bhindla"
        AlarmScheduler.triggerRemoteRing(
            context = appContext,
            ringId = "local_test_${System.currentTimeMillis()}",
            senderName = sender,
            message = message.trim().ifBlank { "Silent-Bypass Ring Test" },
            forceMaxVolume = true
        )
    }

    fun refreshRemoteRingPushStatus() {
        updateOfflinePairingContext()
        RemoteRingPushRegistrar.syncTokenIfSignedIn(appContext)
        _uiState.update {
            it.copy(snackbarMessage = "Checking push registration for this phone...")
        }
    }

    fun toggleRemoteRingGuard(enabled: Boolean) {
        RemoteRingGuardPrefs.setEnabled(appContext, enabled)
        if (enabled) {
            updateOfflinePairingContext()
            RemoteRingListenerService.startIfEnabled(appContext)
        } else {
            RemoteRingListenerService.stop(appContext)
        }
        _uiState.update {
            it.copy(
                remoteRingGuardEnabled = enabled,
                remoteRingGuardRunning = RemoteRingGuardPrefs.serviceRunning.value,
                snackbarMessage = if (enabled) {
                    "Offline Wi-Fi Standby ON — shows a small standby banner"
                } else {
                    "Standby notification OFF — Event-Only Silent Push active"
                }
            )
        }
    }

    fun saveEmotion(emotion: String, notes: String) {
        tapEmotionAndSyncPartner(emotion = emotion, notes = notes)
    }

    fun deleteEmotion(id: String) = deleteFrom(BhindlaRepository.COL_EMOTIONS, id, "Mood entry deleted")

    fun savePeriod(
        existingId: String?, startDate: String, endDate: String,
        cycleLengthDays: Long, symptoms: List<String>, notes: String
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.savePeriod(
                existingId, startDate, endDate, cycleLengthDays, symptoms, notes,
                state.profile, state.activeSpace
            )
            postFeedback(res, "Period cycle saved")
        }
    }

    fun deletePeriod(id: String) = deleteFrom(BhindlaRepository.COL_PERIODS, id, "Period record deleted")

    private fun deleteFrom(collection: String, id: String, msg: String) {
        viewModelScope.launch {
            val res = repository.deleteDoc(collection, id)
            postFeedback(res, msg)
        }
    }

    // --- COLLEGE SYLLABUS & EXAM TRACKER ACTIONS ---

    fun saveSyllabusSubject(
        existingId: String?,
        subjectName: String,
        paperCode: String,
        examDate: String,
        units: List<SyllabusUnit>,
        sourceType: String = "MANUAL",
        planningScope: String = "PERSONAL",
        privateOnly: Boolean = false,
        isOwnDoc: Boolean = true
    ) {
        if (isPreviewMode) {
            val id = existingId?.takeIf { it.isNotBlank() } ?: "prev_syl_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
            val record = SyllabusSubjectRecord(
                id = id,
                userId = currentUserId,
                authorName = "Preview User",
                recordDate = DateTimeUtils.todayDate(),
                subjectName = subjectName.trim().ifBlank { "Untitled Subject" }.take(120),
                paperCode = paperCode.trim().take(40),
                examDate = examDate.trim().take(10),
                unitsJson = SyllabusEngine.encodeUnits(units),
                totalSubUnits = SyllabusEngine.countTotalSubUnits(units).toLong(),
                completedSubUnits = SyllabusEngine.countCompletedSubUnits(units).toLong(),
                sourceType = sourceType,
                planningScope = planningScope,
                privateOnly = privateOnly
            )
            _uiState.update { st ->
                val updated = if (existingId.isNullOrBlank()) st.syllabusSubjects + record
                else st.syllabusSubjects.map { if (it.id == id) record else it }
                st.copy(
                    syllabusSubjects = updated,
                    snackbarMessage = if (existingId.isNullOrBlank()) "📚 Syllabus saved: ${record.subjectName}" else "📚 Syllabus updated: ${record.subjectName}"
                )
            }
            return
        }
        viewModelScope.launch {
            val state = _uiState.value
            val res = repository.saveSyllabusSubject(
                existingId = existingId,
                subjectName = subjectName,
                paperCode = paperCode,
                examDate = examDate,
                units = units,
                sourceType = sourceType,
                profile = state.profile,
                space = state.activeSpace,
                planningScope = planningScope,
                privateOnly = privateOnly,
                isOwnDoc = isOwnDoc
            )
            val offlineSuffix = if (!NetworkMonitor.isOnlineNow(appContext)) " (Saved offline)" else ""
            val msg = if (existingId.isNullOrBlank()) {
                "📚 Syllabus saved: ${subjectName.trim()}$offlineSuffix"
            } else {
                "📚 Syllabus updated: ${subjectName.trim()}$offlineSuffix"
            }
            postFeedback(res, msg)
        }
    }

    fun saveMultipleSyllabusSubjects(
        drafts: List<com.example.util.ParsedSyllabusDraft>,
        planningScope: String = "PERSONAL",
        privateOnly: Boolean = false
    ) {
        if (drafts.isEmpty()) return
        if (isPreviewMode) {
            val newRecords = drafts.mapIndexed { idx, draft ->
                SyllabusSubjectRecord(
                    id = "prev_syl_${System.currentTimeMillis()}_${idx}_${UUID.randomUUID().toString().take(4)}",
                    userId = currentUserId,
                    authorName = "Preview User",
                    recordDate = DateTimeUtils.todayDate(),
                    subjectName = draft.subjectName.trim().ifBlank { "Subject ${idx + 1}" }.take(120),
                    paperCode = draft.paperCode.trim().take(40),
                    examDate = "",
                    unitsJson = SyllabusEngine.encodeUnits(draft.units),
                    totalSubUnits = SyllabusEngine.countTotalSubUnits(draft.units).toLong(),
                    completedSubUnits = SyllabusEngine.countCompletedSubUnits(draft.units).toLong(),
                    sourceType = draft.sourceType,
                    planningScope = planningScope,
                    privateOnly = privateOnly
                )
            }
            _uiState.update { st ->
                st.copy(
                    syllabusSubjects = st.syllabusSubjects + newRecords,
                    snackbarMessage = "📚 Imported ${newRecords.size} subjects with all units!"
                )
            }
            return
        }
        viewModelScope.launch {
            val state = _uiState.value
            var savedCount = 0
            var lastError: String? = null
            drafts.forEach { draft ->
                val res = repository.saveSyllabusSubject(
                    existingId = null,
                    subjectName = draft.subjectName,
                    paperCode = draft.paperCode,
                    examDate = "",
                    units = draft.units,
                    sourceType = draft.sourceType,
                    profile = state.profile,
                    space = state.activeSpace,
                    planningScope = planningScope,
                    privateOnly = privateOnly,
                    isOwnDoc = true
                )
                if (res.isSuccess) savedCount++ else lastError = res.exceptionOrNull()?.localizedMessage
            }
            val offlineSuffix = if (!NetworkMonitor.isOnlineNow(appContext)) " (Saved offline)" else ""
            val msg = if (savedCount == drafts.size) {
                "📚 Imported $savedCount subjects with all units$offlineSuffix"
            } else if (savedCount > 0) {
                "📚 Imported $savedCount/${drafts.size} subjects (${lastError ?: "some failed"})"
            } else {
                lastError ?: "Failed to import syllabus subjects"
            }
            _uiState.update { it.copy(snackbarMessage = msg) }
        }
    }

    /**
     * Toggles a single sub-unit completion immediately offline & online:
     * - PERSONAL subject: updates unitsJson directly in Room & Firestore.
     * - COMMON subject: records independent per-user completion via SharedCompletions (SYLLABUS_TOPIC)
     *   so You % and Friend % track separately without overwriting each other!
     */
    fun toggleSyllabusSubUnit(
        subject: SyllabusSubjectRecord,
        unitId: String,
        subUnitId: String,
        subUnitTitle: String
    ) {
        val state = _uiState.value
        if (subject.planningScope == "COMMON") {
            val units = SyllabusEngine.decodeUnits(subject.unitsJson)
            val subUnit = units.firstOrNull { it.id == unitId }?.subUnits?.firstOrNull { it.id == subUnitId } ?: return
            val currentlyDone = SyllabusEngine.isSubUnitCompletedForUser(
                subject = subject,
                subUnit = subUnit,
                targetUserId = currentUserId,
                sharedCompletions = state.sharedCompletions
            )
            val nextStatus = if (currentlyDone) "PENDING" else "COMPLETED"
            val itemId = SyllabusEngine.topicCompletionItemId(subject.id, subUnitId)
            setCommonItemStatus(
                itemType = SyllabusEngine.ITEM_TYPE_SYLLABUS_TOPIC,
                itemId = itemId,
                itemTitle = "${subject.subjectName}: $subUnitTitle",
                status = nextStatus,
                recordDate = DateTimeUtils.todayDate(),
                progressValue = if (nextStatus == "COMPLETED") 1.0 else 0.0
            )
            return
        }

        // Personal subject: toggle inside unitsJson (strictly offline-first in Room + Firestore)
        val units = SyllabusEngine.decodeUnits(subject.unitsJson)
        val (updatedUnits, nowDone) = SyllabusEngine.toggleSubUnitInUnits(units, unitId, subUnitId)
        val encoded = SyllabusEngine.encodeUnits(updatedUnits)
        val updatedLocal = subject.copy(
            unitsJson = encoded,
            totalSubUnits = SyllabusEngine.countTotalSubUnits(updatedUnits).toLong(),
            completedSubUnits = SyllabusEngine.countCompletedSubUnits(updatedUnits).toLong()
        )
        // Optimistic immediate UI update for crisp zero-latency offline feel
        _uiState.update { st ->
            st.copy(
                syllabusSubjects = st.syllabusSubjects.map { if (it.id == subject.id) updatedLocal else it }
            )
        }
        if (isPreviewMode) {
            val label = if (nowDone) "✅ Completed: $subUnitTitle" else "↩️ Marked pending: $subUnitTitle"
            _uiState.update { it.copy(snackbarMessage = label) }
            return
        }
        viewModelScope.launch {
            val res = repository.saveSyllabusSubject(
                existingId = subject.id,
                subjectName = subject.subjectName,
                paperCode = subject.paperCode,
                examDate = subject.examDate,
                units = updatedUnits,
                sourceType = subject.sourceType,
                profile = state.profile,
                space = state.activeSpace,
                planningScope = subject.planningScope,
                privateOnly = subject.privateOnly,
                isOwnDoc = subject.userId == currentUserId
            )
            val label = if (nowDone) "✅ Completed: $subUnitTitle" else "↩️ Marked pending: $subUnitTitle"
            postFeedback(res, label)
        }
    }

    fun deleteSyllabusSubject(subjectId: String) {
        if (isPreviewMode) {
            _uiState.update { st ->
                st.copy(
                    syllabusSubjects = st.syllabusSubjects.filterNot { it.id == subjectId },
                    snackbarMessage = "Syllabus subject removed"
                )
            }
            return
        }
        viewModelScope.launch {
            val res = repository.deleteSyllabusSubject(subjectId)
            postFeedback(res, "Syllabus subject removed")
        }
    }

    // --- SETTINGS MODULE VISIBILITY & STORAGE CLEANUP ---

    fun updateDashboardModules(transform: (DashboardModuleVisibility) -> DashboardModuleVisibility) {
        val updated = DashboardModulePrefs.update(appContext, currentUserId, transform)
        _uiState.update { it.copy(dashboardModules = updated) }
    }

    fun clearOfflineCache() {
        viewModelScope.launch {
            runCatching { repository.clearLocalOfflineCache(currentUserId) }
            runCatching { com.example.util.AppUpdateChecker.cleanupCachedApks(appContext) }
            _uiState.update { it.copy(snackbarMessage = "🧹 Temporary cache cleared (offline syllabus preserved)") }
        }
    }

    fun syncOfflineQueueNow() {
        viewModelScope.launch {
            if (!NetworkMonitor.isOnlineNow(appContext)) {
                _uiState.update { it.copy(snackbarMessage = "Offline — queued items will sync automatically when internet returns") }
                return@launch
            }
            val count = runCatching { repository.flushPendingSyncQueue(currentUserId) }.getOrDefault(0)
            _uiState.update {
                it.copy(
                    snackbarMessage = if (count > 0) "☁️ Synced $count queued offline item(s)"
                    else "✅ All offline changes are already synced"
                )
            }
        }
    }

    fun exportUserData(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val res = repository.buildExportJson()
            if (res.isSuccess) {
                onReady(res.getOrThrow())
            } else {
                _uiState.update { it.copy(snackbarMessage = "Export failed: ${res.exceptionOrNull()?.localizedMessage}") }
            }
        }
    }

    fun deleteAccount(onComplete: () -> Unit) {
        viewModelScope.launch {
            val res = repository.deleteAccountAndData(_uiState.value.activeSpace)
            if (res.isSuccess) {
                onComplete()
            } else {
                _uiState.update {
                    it.copy(
                        snackbarMessage = res.exceptionOrNull()?.localizedMessage
                            ?: "Please sign out and sign in again before deleting your account."
                    )
                }
            }
        }
    }
}
