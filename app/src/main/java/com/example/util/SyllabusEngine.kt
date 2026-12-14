package com.example.util

import com.example.data.model.SharedCompletionRecord
import com.example.data.model.SyllabusSubUnit
import com.example.data.model.SyllabusSubjectRecord
import com.example.data.model.SyllabusUnit
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

enum class PlanningViewMode {
    MY,
    FRIEND,
    COMMON
}

data class SyllabusSubjectProgress(
    val subject: SyllabusSubjectRecord,
    val units: List<SyllabusUnit>,
    val totalSubUnits: Int,
    val myCompletedCount: Int,
    val myPercent: Int,
    val friendCompletedCount: Int,
    val friendPercent: Int,
    val daysUntilExam: Int? // null if no examDate set; negative if exam date passed
)

data class SyllabusUnitProgress(
    val unit: SyllabusUnit,
    val total: Int,
    val completed: Int,
    val percent: Int
)

data class SyllabusComparisonSummary(
    val totalSubjectsForMe: Int,
    val totalSubjectsForFriend: Int,
    val myTotalTopics: Int,
    val myCompletedTopics: Int,
    val myOverallPercent: Int,
    val friendTotalTopics: Int,
    val friendCompletedTopics: Int,
    val friendOverallPercent: Int,
    val nearestExamDays: Int?,
    val nearestExamSubject: String?
)

object SyllabusEngine {

    const val ITEM_TYPE_SYLLABUS_TOPIC = "SYLLABUS_TOPIC"

    /** Deterministic itemId used in SharedCompletions for Common syllabus sub-units. */
    fun topicCompletionItemId(subjectId: String, subUnitId: String): String {
        val cleanSubj = subjectId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(48)
        val cleanTopic = subUnitId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
        return "${cleanSubj}_${cleanTopic}"
    }

    private fun escapeJsonString(raw: String): String {
        val sb = StringBuilder(raw.length + 8)
        sb.append('"')
        for (ch in raw) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format(Locale.US, "\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    /** Encodes a list of SyllabusUnits into a compact JSON string safe for Firestore (<= 48KB) and Room. */
    fun encodeUnits(units: List<SyllabusUnit>): String {
        val sb = StringBuilder()
        sb.append('[')
        units.forEachIndexed { uIdx, unit ->
            if (uIdx > 0) sb.append(',')
            val uId = unit.id.trim().ifBlank { "u${uIdx + 1}" }.take(20)
            val uTitle = unit.title.trim().ifBlank { "Unit ${uIdx + 1}" }.take(140)
            sb.append("{\"id\":").append(escapeJsonString(uId))
            sb.append(",\"title\":").append(escapeJsonString(uTitle))
            sb.append(",\"subUnits\":[")
            unit.subUnits.forEachIndexed { sIdx, sub ->
                if (sIdx > 0) sb.append(',')
                val sId = sub.id.trim().ifBlank { "${uId}_s${sIdx + 1}" }.take(24)
                val sTitle = sub.title.trim().ifBlank { "Topic ${sIdx + 1}" }.take(180)
                sb.append("{\"id\":").append(escapeJsonString(sId))
                sb.append(",\"title\":").append(escapeJsonString(sTitle))
                sb.append(",\"completed\":").append(sub.completed)
                sb.append('}')
            }
            sb.append("]}")
        }
        sb.append(']')
        return sb.toString()
    }

    /** Decodes unitsJson cleanly using a lightweight zero-dependency JSON parser (safe on Android & pure JVM). */
    @Suppress("UNCHECKED_CAST")
    fun decodeUnits(unitsJson: String): List<SyllabusUnit> {
        if (unitsJson.isBlank()) return emptyList()
        return runCatching {
            val parsed = MiniJsonParser(unitsJson).parseValue() as? List<*> ?: return emptyList()
            val units = mutableListOf<SyllabusUnit>()
            parsed.forEachIndexed { i, item ->
                val uObj = item as? Map<*, *> ?: return@forEachIndexed
                val uId = (uObj["id"] as? String)?.ifBlank { "u${i + 1}" } ?: "u${i + 1}"
                val uTitle = (uObj["title"] as? String)?.ifBlank { "Unit ${i + 1}" } ?: "Unit ${i + 1}"
                val subsRaw = uObj["subUnits"] as? List<*> ?: emptyList<Any>()
                val subs = mutableListOf<SyllabusSubUnit>()
                subsRaw.forEachIndexed { j, subItem ->
                    val sObj = subItem as? Map<*, *> ?: return@forEachIndexed
                    val sId = (sObj["id"] as? String)?.ifBlank { "${uId}_s${j + 1}" } ?: "${uId}_s${j + 1}"
                    val sTitle = (sObj["title"] as? String)?.trim().orEmpty()
                    if (sTitle.isBlank()) return@forEachIndexed
                    val done = (sObj["completed"] as? Boolean) ?: false
                    subs.add(SyllabusSubUnit(id = sId, title = sTitle, completed = done))
                }
                units.add(SyllabusUnit(id = uId, title = uTitle, subUnits = subs))
            }
            units
        }.getOrDefault(emptyList())
    }

    private class MiniJsonParser(private val src: String) {
        private var pos = 0

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        fun parseValue(): Any? {
            skipWs()
            if (pos >= src.length) return null
            return when (src[pos]) {
                '[' -> parseArray()
                '{' -> parseObject()
                '"' -> parseString()
                't' -> {
                    pos += 4
                    true
                }
                'f' -> {
                    pos += 5
                    false
                }
                'n' -> {
                    pos += 4
                    null
                }
                else -> parseNumber()
            }
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = mutableListOf<Any?>()
            skipWs()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWs()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else {
                    if (pos < src.length && src[pos] == ']') pos++
                    break
                }
            }
            return list
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWs()
                val key = parseString()
                skipWs()
                if (pos < src.length && src[pos] == ':') pos++
                map[key] = parseValue()
                skipWs()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else {
                    if (pos < src.length && src[pos] == '}') pos++
                    break
                }
            }
            return map
        }

        private fun parseString(): String {
            pos++ // opening '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') break
                if (ch == '\\' && pos < src.length) {
                    when (val esc = src[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> if (pos + 4 <= src.length) {
                            val hex = src.substring(pos, pos + 4)
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            return sb.toString()
        }

        private fun parseNumber(): Number {
            val start = pos
            while (pos < src.length && (src[pos].isDigit() || src[pos] in "-+.eE")) pos++
            val raw = src.substring(start, pos)
            return raw.toLongOrNull() ?: raw.toDoubleOrNull() ?: 0
        }
    }

    fun countTotalSubUnits(units: List<SyllabusUnit>): Int = units.sumOf { it.subUnits.size }

    fun countCompletedSubUnits(units: List<SyllabusUnit>): Int =
        units.sumOf { u -> u.subUnits.count { it.completed } }

    /**
     * Resolves whether a specific sub-unit is completed for [targetUserId].
     * - For PERSONAL subjects: uses the sub-unit's own `completed` flag.
     * - For COMMON subjects: checks independent per-user [sharedCompletions] (`SYLLABUS_TOPIC`),
     *   falling back to the sub-unit flag only if [targetUserId] is the original author and no override exists.
     */
    fun isSubUnitCompletedForUser(
        subject: SyllabusSubjectRecord,
        subUnit: SyllabusSubUnit,
        targetUserId: String,
        sharedCompletions: List<SharedCompletionRecord>
    ): Boolean {
        if (subject.planningScope != "COMMON") {
            return subUnit.completed
        }
        if (targetUserId.isBlank()) return false
        val itemId = topicCompletionItemId(subject.id, subUnit.id)
        val record = sharedCompletions.firstOrNull {
            it.itemType == ITEM_TYPE_SYLLABUS_TOPIC &&
                it.itemId == itemId &&
                it.userId == targetUserId
        }
        return when {
            record != null -> record.status == "COMPLETED"
            targetUserId == subject.userId -> subUnit.completed
            else -> false
        }
    }

    fun toggleSubUnitInUnits(units: List<SyllabusUnit>, unitId: String, subUnitId: String): Pair<List<SyllabusUnit>, Boolean> {
        var newCompleted = false
        val updated = units.map { unit ->
            if (unit.id != unitId) unit
            else unit.copy(
                subUnits = unit.subUnits.map { sub ->
                    if (sub.id != subUnitId) sub
                    else {
                        newCompleted = !sub.completed
                        sub.copy(completed = newCompleted)
                    }
                }
            )
        }
        return updated to newCompleted
    }

    /** Calculates days remaining until [examDate] (YYYY-MM-DD) relative to [todayDate] (YYYY-MM-DD). */
    fun daysRemainingUntilExam(examDate: String, todayDate: String): Int? {
        val cleanExam = examDate.trim()
        if (cleanExam.length != 10) return null
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val examMs = sdf.parse(cleanExam)?.time ?: return null
            val todayMs = sdf.parse(todayDate.trim())?.time ?: return null
            ((examMs - todayMs) / 86_400_000.0).roundToInt()
        }.getOrNull()
    }

    fun formatExamCountdownLabel(daysRemaining: Int?, isHindi: Boolean): String {
        if (daysRemaining == null) return if (isHindi) "परीक्षा तिथि सेट नहीं" else "No exam date"
        return when {
            daysRemaining == 0 -> if (isHindi) "आज परीक्षा है! 🔥" else "Exam Today! 🔥"
            daysRemaining == 1 -> if (isHindi) "1 दिन बाकी" else "1 day left"
            daysRemaining > 1 -> if (isHindi) "$daysRemaining दिन बाकी" else "$daysRemaining days left"
            daysRemaining == -1 -> if (isHindi) "1 दिन पहले हो गई" else "1 day ago"
            else -> if (isHindi) "${-daysRemaining} दिन पहले" else "${-daysRemaining}d ago"
        }
    }

    fun computeSubjectProgress(
        subject: SyllabusSubjectRecord,
        myUserId: String,
        friendUserId: String,
        sharedCompletions: List<SharedCompletionRecord>,
        todayDate: String
    ): SyllabusSubjectProgress {
        val units = decodeUnits(subject.unitsJson)
        val total = countTotalSubUnits(units)
        val myDone = if (total == 0) 0 else units.sumOf { u ->
            u.subUnits.count { sub ->
                when {
                    subject.planningScope == "COMMON" ->
                        isSubUnitCompletedForUser(subject, sub, myUserId, sharedCompletions)
                    subject.userId == myUserId -> sub.completed
                    else -> false
                }
            }
        }
        val friendDone = if (total == 0 || friendUserId.isBlank()) 0 else units.sumOf { u ->
            u.subUnits.count { sub ->
                when {
                    subject.planningScope == "COMMON" ->
                        isSubUnitCompletedForUser(subject, sub, friendUserId, sharedCompletions)
                    subject.userId == friendUserId -> sub.completed
                    else -> false
                }
            }
        }
        val myPct = if (total > 0) ((myDone * 100f) / total).roundToInt().coerceIn(0, 100) else 0
        val friendPct = if (total > 0) ((friendDone * 100f) / total).roundToInt().coerceIn(0, 100) else 0
        val daysLeft = daysRemainingUntilExam(subject.examDate, todayDate)
        return SyllabusSubjectProgress(
            subject = subject,
            units = units,
            totalSubUnits = total,
            myCompletedCount = myDone,
            myPercent = myPct,
            friendCompletedCount = friendDone,
            friendPercent = friendPct,
            daysUntilExam = daysLeft
        )
    }

    fun computeUnitProgress(
        subject: SyllabusSubjectRecord,
        unit: SyllabusUnit,
        viewingUserId: String,
        sharedCompletions: List<SharedCompletionRecord>
    ): SyllabusUnitProgress {
        val total = unit.subUnits.size
        val done = unit.subUnits.count { sub ->
            if (subject.planningScope == "COMMON") {
                isSubUnitCompletedForUser(subject, sub, viewingUserId, sharedCompletions)
            } else {
                sub.completed
            }
        }
        val pct = if (total > 0) ((done * 100f) / total).roundToInt().coerceIn(0, 100) else 0
        return SyllabusUnitProgress(unit = unit, total = total, completed = done, percent = pct)
    }

    /** Filters syllabus subjects cleanly by the 3-mode system: MY / FRIEND / COMMON. */
    fun filterByViewMode(
        allOwnSubjects: List<SyllabusSubjectRecord>,
        allSharedSubjects: List<SyllabusSubjectRecord>,
        myUserId: String,
        viewMode: PlanningViewMode
    ): List<SyllabusSubjectRecord> {
        val merged = (allOwnSubjects + allSharedSubjects).distinctBy { it.id }
        val filtered = when (viewMode) {
            PlanningViewMode.MY -> merged.filter { it.userId == myUserId && it.planningScope != "COMMON" }
            PlanningViewMode.FRIEND -> merged.filter { it.userId != myUserId && it.planningScope != "COMMON" }
            PlanningViewMode.COMMON -> merged.filter { it.planningScope == "COMMON" }
        }
        return filtered.sortedWith(
            compareBy<SyllabusSubjectRecord>(
                { it.examDate.ifBlank { "9999-12-31" } },
                { it.subjectName.lowercase() }
            )
        )
    }

    /** Computes overall You % vs Friend % across each user's personal + common college syllabus subjects. */
    fun computeComparisonSummary(
        allOwnSubjects: List<SyllabusSubjectRecord>,
        allSharedSubjects: List<SyllabusSubjectRecord>,
        myUserId: String,
        friendUserId: String,
        sharedCompletions: List<SharedCompletionRecord>,
        todayDate: String
    ): SyllabusComparisonSummary {
        val merged = (allOwnSubjects + allSharedSubjects).distinctBy { it.id }
        val mySubjects = merged.filter { it.userId == myUserId || it.planningScope == "COMMON" }
        val friendSubjects = if (friendUserId.isBlank()) {
            emptyList()
        } else {
            merged.filter { it.userId == friendUserId || it.planningScope == "COMMON" }
        }

        var myTotal = 0
        var myDone = 0
        mySubjects.forEach { subj ->
            val p = computeSubjectProgress(subj, myUserId, friendUserId, sharedCompletions, todayDate)
            myTotal += p.totalSubUnits
            myDone += p.myCompletedCount
        }

        var friendTotal = 0
        var friendDone = 0
        friendSubjects.forEach { subj ->
            val p = computeSubjectProgress(subj, myUserId, friendUserId, sharedCompletions, todayDate)
            friendTotal += p.totalSubUnits
            friendDone += p.friendCompletedCount
        }

        val myPct = if (myTotal > 0) ((myDone * 100f) / myTotal).roundToInt().coerceIn(0, 100) else 0
        val friendPct = if (friendTotal > 0) ((friendDone * 100f) / friendTotal).roundToInt().coerceIn(0, 100) else 0

        val upcoming = mySubjects
            .mapNotNull { subj ->
                val d = daysRemainingUntilExam(subj.examDate, todayDate)
                if (d != null && d >= 0) subj.subjectName to d else null
            }
            .minByOrNull { it.second }

        return SyllabusComparisonSummary(
            totalSubjectsForMe = mySubjects.size,
            totalSubjectsForFriend = friendSubjects.size,
            myTotalTopics = myTotal,
            myCompletedTopics = myDone,
            myOverallPercent = myPct,
            friendTotalTopics = friendTotal,
            friendCompletedTopics = friendDone,
            friendOverallPercent = friendPct,
            nearestExamDays = upcoming?.second,
            nearestExamSubject = upcoming?.first
        )
    }
}
