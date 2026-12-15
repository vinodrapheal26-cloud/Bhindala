package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

// --- ENUMS & SAFE LOOKUPS ---

enum class EmotionType(
    val emoji: String,
    val labelEn: String,
    val labelHi: String
) {
    HAPPY("😁", "Happy", "खुश"),
    SAD("😢", "Sad", "उदास"),
    ANGRY("😡", "Angry", "गुस्सा"),
    NARAJ("😊", "Naraj", "नाराज़"),
    STRESSED("😰", "Stressed", "तनावग्रस्त"),
    TIRED("😴", "Tired", "थका हुआ"),
    EXCITED("🤩", "Excited", "उत्साहित"),
    LONELY("🥺", "Lonely", "अकेला"),
    LOVED("❤️", "Loved", "प्यार महसूस"),
    RELAXED("😌", "Relaxed", "शांत / आराम");

    companion object {
        fun fromRaw(raw: String?): EmotionType {
            if (raw.equals("NORMAL", ignoreCase = true)) return NARAJ
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: RELAXED
        }
    }
}

enum class MealCategory(val labelEn: String, val labelHi: String) {
    BREAKFAST("Breakfast", "नाश्ता"),
    LUNCH("Lunch", "दोपहर का भोजन"),
    EVENING_SNACKS("Evening Snacks", "शाम का नाश्ता"),
    DINNER("Dinner", "रात का भोजन"),
    OTHER("Other Meals", "अन्य भोजन");

    companion object {
        fun fromRaw(raw: String?): MealCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class FoodUnit(val labelEn: String, val labelHi: String) {
    GRAMS("Grams", "ग्राम"),
    KILOGRAMS("Kilograms", "किलोग्राम"),
    PIECES("Pieces", "पीस"),
    BOWLS("Bowls", "कटोरी"),
    PLATES("Plates", "प्लेट"),
    CUPS("Cups", "कप"),
    MILLILITERS("Milliliters", "मिलीलीटर");

    companion object {
        fun fromRaw(raw: String?): FoodUnit =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GRAMS
    }
}

enum class TaskPriority(val labelEn: String, val labelHi: String) {
    HIGH("High", "उच्च"),
    MEDIUM("Medium", "मध्यम"),
    LOW("Low", "निम्न");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class ScheduleStatus(val labelEn: String, val labelHi: String) {
    PENDING("Pending", "बाकी"),
    COMPLETED("Completed", "पूर्ण"),
    SKIPPED("Skipped", "छोड़ा गया");

    companion object {
        fun fromRaw(raw: String?): ScheduleStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class TaskStatus(val labelEn: String, val labelHi: String) {
    PENDING("Pending", "बाकी"),
    COMPLETED("Completed", "पूर्ण"),
    MISSED("Missed", "चूक गया"),
    SKIPPED("Skipped", "छोड़ा गया");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class GoalCategory(val emoji: String, val labelEn: String, val labelHi: String) {
    STUDY("📚", "Study", "पढ़ाई"),
    HEALTH("💚", "Health", "स्वास्थ्य"),
    FITNESS("🏃", "Fitness", "फ़िटनेस"),
    PERSONAL("🌱", "Personal", "व्यक्तिगत"),
    WORK("💼", "Work", "काम"),
    FINANCIAL("💰", "Financial", "वित्तीय"),
    OTHER("✨", "Other", "अन्य");

    companion object {
        fun fromRaw(raw: String?): GoalCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class GoalStatus(val labelEn: String, val labelHi: String) {
    PENDING("Pending", "बाकी"),
    IN_PROGRESS("In Progress", "प्रगति पर"),
    COMPLETED("Completed", "पूर्ण"),
    OVERDUE("Overdue", "समय सीमा पार");

    companion object {
        fun fromRaw(raw: String?): GoalStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class PlanningScope(val labelEn: String, val labelHi: String) {
    PERSONAL("Personal", "व्यक्तिगत"),
    COMMON("Common", "साझा");

    companion object {
        fun fromRaw(raw: String?): PlanningScope =
            if (raw.equals("COMMON", ignoreCase = true)) COMMON else PERSONAL
    }
}

enum class CombinedCompletionStatus(val labelEn: String, val labelHi: String) {
    BOTH_COMPLETED("Both Completed", "दोनों ने पूर्ण किया"),
    ONE_COMPLETED("One Completed", "एक ने पूर्ण किया"),
    BOTH_PENDING("Both Pending", "दोनों का बाकी"),
    ONE_SKIPPED("One Skipped", "एक ने छोड़ा")
}

// --- NUTRITION DATABASE FOR PROTEIN ESTIMATION ---

data class ProteinFoodRef(
    val name: String,
    val nameHi: String,
    val category: String,
    val unit: String,
    val referenceAmount: Double,
    val proteinPerRefGrams: Double
) {
    fun estimateProtein(quantity: Double): Double {
        if (referenceAmount <= 0.0) return 0.0
        return ((quantity / referenceAmount) * proteinPerRefGrams)
    }
}

object NutritionDatabase {
    val proteinFoods = listOf(
        ProteinFoodRef("Milk (Cow/Toned)", "दूध", "Dairy", "ml", 100.0, 3.3),
        ProteinFoodRef("Curd / Dahi", "दही", "Dairy", "grams", 100.0, 3.5),
        ProteinFoodRef("Paneer (Cottage Cheese)", "पनीर", "Dairy", "grams", 100.0, 18.3),
        ProteinFoodRef("Greek Yogurt", "ग्रीक दही", "Dairy", "grams", 100.0, 10.0),
        ProteinFoodRef("Moong Dal (Cooked)", "मूंग दाल", "Pulses", "grams", 100.0, 7.0),
        ProteinFoodRef("Toor / Arhar Dal (Cooked)", "अरहर दाल", "Pulses", "grams", 100.0, 6.8),
        ProteinFoodRef("Chana / Chickpeas (Cooked)", "चना / छोले", "Pulses", "grams", 100.0, 8.9),
        ProteinFoodRef("Rajma (Cooked)", "राजमा", "Pulses", "grams", 100.0, 8.7),
        ProteinFoodRef("Sprouts (Moong)", "अंकुरित मूंग", "Pulses", "grams", 100.0, 8.0),
        ProteinFoodRef("Soya Chunks (Dry)", "सोया बड़ी", "Soy", "grams", 100.0, 52.0),
        ProteinFoodRef("Tofu", "टोफू", "Soy", "grams", 100.0, 8.2),
        ProteinFoodRef("Almonds", "बादाम", "Nuts", "grams", 100.0, 21.0),
        ProteinFoodRef("Peanuts (Roasted)", "मूंगफली", "Nuts", "grams", 100.0, 25.8),
        ProteinFoodRef("Walnuts", "अखरोट", "Nuts", "grams", 100.0, 15.2),
        ProteinFoodRef("Boiled Egg", "उबला अंडा", "Other", "pieces", 1.0, 6.3),
        ProteinFoodRef("Chicken Breast (Cooked)", "चिकन ब्रेस्ट", "Other", "grams", 100.0, 31.0),
        ProteinFoodRef("Fish (Cooked)", "मछली", "Other", "grams", 100.0, 22.0),
        ProteinFoodRef("Oats (Dry)", "ओट्स", "Grains", "grams", 100.0, 13.0),
        ProteinFoodRef("Protein Shake / Whey", "प्रोटीन शेक", "Supplement", "scoops", 1.0, 24.0),
        ProteinFoodRef("Custom Protein Food", "अन्य भोजन", "Other", "grams", 100.0, 10.0)
    )

    val periodSymptoms = listOf(
        "Cramps", "Fatigue", "Headache", "Bloating",
        "Mood Swings", "Backache", "Acne", "Tender Breasts",
        "Cravings", "Low Energy", "Nausea", "Insomnia"
    )
}

// --- FIRESTORE DATA MODELS (Strict @Keep, @IgnoreExtraProperties, @DocumentId, Defaults, No `is`-Booleans) ---

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Bhindla User",
    val email: String = "",
    val age: Long = 25L,
    val gender: String = "UNSPECIFIED",
    val heightCm: Double = 165.0,
    val weightKg: Double = 60.0,
    val photoUri: String? = null,
    val language: String = "en",
    val themeMode: String = "system",
    val waterTargetMl: Long = 2500L,
    val proteinTargetG: Long = 60L,
    val connectionMode: String = "separate",
    val activeSpaceId: String = "",
    val currentEmotion: String = "RELAXED",
    val customEmotionsJson: String = "",
    val showEmotionLabels: Boolean = true,
    val shareSchedule: Boolean = true,
    val shareTasks: Boolean = true,
    val shareFood: Boolean = true,
    val shareMilk: Boolean = true,
    val shareProtein: Boolean = true,
    val shareWater: Boolean = true,
    val shareSleep: Boolean = true,
    val shareEmotion: Boolean = true,
    val sharePeriod: Boolean = false,
    val notifySchedule: Boolean = true,
    val notifyTasks: Boolean = true,
    val notifyFood: Boolean = true,
    val notifyWater: Boolean = true,
    val notifyMilk: Boolean = true,
    val notifySleep: Boolean = true,
    val notifyAlarms: Boolean = true,
    val notifyPeriod: Boolean = true,
    val notifySharedUpdates: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedSpace(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String? = null,
    val name: String = "Bhindla Shared Space",
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SpaceMember(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val userId: String = "",
    val ownerId: String = "",
    val displayName: String = "",
    val gender: String = "UNSPECIFIED",
    val role: String = "member",
    val sharedViewerUids: List<String> = emptyList(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailySchedule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val title: String = "",
    val description: String = "",
    val startTime: String = "08:00",
    val endTime: String = "09:00",
    val status: String = "PENDING",
    val repeatDays: List<Long> = emptyList(),
    val reminderEnabled: Boolean = false,
    val linkedTaskId: String = "",
    val linkedTaskTitle: String = "",
    val planningScope: String = "PERSONAL",
    val category: String = "OTHER",
    val priority: String = "MEDIUM",
    val privateOnly: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val title: String = "",
    val description: String = "",
    val dueTime: String = "",
    val priority: String = "MEDIUM",
    val status: String = "PENDING",
    val category: String = "OTHER",
    val startDate: String = "",
    val deadlineDate: String = "",
    val reminderEnabled: Boolean = false,
    val monthlyGoalId: String = "",
    val weeklyGoalId: String = "",
    val originalRecordDate: String = "",
    val carryForwardCount: Long = 0L,
    val carryForwardHistory: List<String> = emptyList(),
    val completedDate: String = "",
    val planningScope: String = "PERSONAL",
    val privateOnly: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthlyGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "STUDY",
    val targetYear: Long = 2026L,
    val targetMonth: Long = 1L,
    val startDate: String = "",
    val endDate: String = "",
    val targetValue: Double = 1.0,
    val completedValue: Double = 0.0,
    val unitLabel: String = "units",
    val priority: String = "MEDIUM",
    val status: String = "PENDING",
    val reminderEnabled: Boolean = false,
    val planningScope: String = "PERSONAL",
    val privateOnly: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WeeklyGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val monthlyGoalId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "STUDY",
    val targetYear: Long = 2026L,
    val targetMonth: Long = 1L,
    val weekIndex: Long = 1L,
    val weekStartDate: String = "",
    val weekEndDate: String = "",
    val deadlineDate: String = "",
    val targetValue: Double = 1.0,
    val completedValue: Double = 0.0,
    val priority: String = "MEDIUM",
    val status: String = "PENDING",
    val reminderEnabled: Boolean = false,
    val planningScope: String = "PERSONAL",
    val privateOnly: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedCompletionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val itemType: String = "SCHEDULE", // SCHEDULE, TASK, MONTHLY_GOAL, WEEKLY_GOAL
    val itemId: String = "",
    val status: String = "PENDING", // PENDING, COMPLETED, SKIPPED, MISSED, IN_PROGRESS
    val completedDate: String = "",
    val progressValue: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FoodEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val category: String = "BREAKFAST",
    val foodName: String = "",
    val quantity: Double = 1.0,
    val unit: String = "BOWLS",
    val mealTime: String = "08:30",
    val notes: String = "",
    val photoUri: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MilkEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val amountMl: Long = 200L,
    val entryTime: String = "08:00",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProteinEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val foodName: String = "",
    val foodCategory: String = "Dairy",
    val quantity: Double = 100.0,
    val unit: String = "grams",
    val proteinGrams: Double = 0.0,
    val manualOverride: Boolean = false,
    val entryTime: String = "13:00",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WaterEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val amountMl: Long = 250L,
    val bottleLabel: String = "250 ml",
    val entryTime: String = "09:00",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SleepRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val bedTime: String = "22:30",
    val wakeTime: String = "06:30",
    val durationMinutes: Long = 480L,
    val qualityRating: Long = 4L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AlarmRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val label: String = "Morning Wake-Up",
    val hour: Long = 6L,
    val minute: Long = 30L,
    val enabled: Boolean = true,
    val repeatDays: List<Long> = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
    val soundUri: String = "",
    val soundName: String = "Default Alarm",
    val lastTriggeredAt: String = "",
    val lastStatus: String = "SCHEDULED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmotionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val emotion: String = "RELAXED",
    val moodColorHex: String = "",
    val moodEmoji: String = "",
    val moodLabel: String = "",
    val entryTime: String = "09:00",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PeriodRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val durationDays: Long = 5L,
    val cycleLengthDays: Long = 28L,
    val symptoms: List<String> = emptyList(),
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val category: String = "shared",
    val title: String = "",
    val message: String = "",
    val entryTime: String = "09:00",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteRingRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val senderDeviceId: String = "",
    val targetUserId: String = "",
    val message: String = "Remote Ring from Bhindla",
    val status: String = "RINGING",
    val bypassSilent: Boolean = true,
    val entryTime: String = "09:00",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SleepStatusRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val state: String = "AWAKE",
    val sleepStartTime: String = "",
    val wakeTime: String = "",
    val autoDetected: Boolean = false,
    val statusNote: String = "",
    val entryTime: String = "09:00",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchRoomRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val status: String = "IDLE", // IDLE, RINGING, ACTIVE, ENDED
    val hostUserId: String = "",
    val hostName: String = "",
    val guestUserId: String = "",
    val guestName: String = "",
    val mode: String = "VIDEO_CALL", // VIDEO_CALL, SCREEN_SHARE, MEDIA_SYNC
    val screenSharingByUid: String = "",
    val mediaUrl: String = "",
    val mediaTitle: String = "",
    val mediaPlaying: Boolean = false,
    val mediaPositionSec: Long = 0L,
    val offerSdp: String = "",
    val answerSdp: String = "",
    val offerVersion: Long = 0L,
    val callSessionId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchIceCandidateRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val roomId: String = "",
    val callSessionId: String = "",
    val senderRole: String = "CALLER", // CALLER, CALLEE
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- COLLEGE SYLLABUS & EXAM TRACKER ---

data class SyllabusSubUnit(
    val id: String = "",
    val title: String = "",
    val completed: Boolean = false
)

data class SyllabusUnit(
    val id: String = "",
    val title: String = "",
    val subUnits: List<SyllabusSubUnit> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class SyllabusSubjectRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val subjectName: String = "",
    val paperCode: String = "",
    val examDate: String = "", // YYYY-MM-DD optional
    val unitsJson: String = "[]", // JSON array of SyllabusUnit -> SyllabusSubUnit
    val totalSubUnits: Long = 0L,
    val completedSubUnits: Long = 0L,
    val sourceType: String = "MANUAL", // MANUAL, PHOTO, PDF
    val planningScope: String = "PERSONAL", // PERSONAL, COMMON
    val privateOnly: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- DIVYADRISTHI MUSIC TOGETHER (AD-FREE LOW-DATA SYNCED AUDIO) ---

@Keep
@IgnoreExtraProperties
data class MusicRoomRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val status: String = "IDLE", // IDLE, ACTIVE, ENDED
    val currentTrackId: String = "",
    val currentTrackTitle: String = "",
    val currentTrackArtist: String = "",
    val currentTrackArtworkUrl: String = "",
    val currentStreamUrl: String = "",
    val sourceType: String = "AUDIUS", // AUDIUS, RADIO, ARCHIVE, DIRECT_URL
    val bitrateKbps: Long = 64L,
    val durationSec: Long = 0L,
    val liveStream: Boolean = false,
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val positionUpdatedAtEpochMs: Long = 0L,
    val queueJson: String = "[]",
    val queueIndex: Long = 0L,
    val repeatMode: String = "ALL", // OFF, ONE, ALL
    val dataSaverEnabled: Boolean = true,
    val playbackVersion: Long = 0L,
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MusicPlaylistRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sharedSpaceId: String = "",
    val sharingPermission: String = "PRIVATE",
    val sharedViewerUids: List<String> = emptyList(),
    val recordDate: String = "",
    val playlistName: String = "",
    val emoji: String = "🎵",
    val isLikedPlaylist: Boolean = false,
    val tracksJson: String = "[]",
    val trackCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)


