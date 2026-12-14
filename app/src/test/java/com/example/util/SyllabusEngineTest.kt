package com.example.util

import com.example.data.model.SharedCompletionRecord
import com.example.data.model.SyllabusSubUnit
import com.example.data.model.SyllabusSubjectRecord
import com.example.data.model.SyllabusUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyllabusEngineTest {

    private fun sampleUnits(): List<SyllabusUnit> = listOf(
        SyllabusUnit(
            id = "u1",
            title = "Unit 1: Linear Algebra",
            subUnits = listOf(
                SyllabusSubUnit(id = "u1_s1", title = "Matrices & Rank", completed = true),
                SyllabusSubUnit(id = "u1_s2", title = "Eigenvalues", completed = false)
            )
        ),
        SyllabusUnit(
            id = "u2",
            title = "Unit 2: Calculus",
            subUnits = listOf(
                SyllabusSubUnit(id = "u2_s1", title = "Partial Derivatives", completed = false),
                SyllabusSubUnit(id = "u2_s2", title = "Multiple Integrals", completed = false)
            )
        )
    )

    @Test
    fun encodeAndDecodeUnits_preservesHierarchyAndCompletion() {
        val original = sampleUnits()
        val json = SyllabusEngine.encodeUnits(original)
        val decoded = SyllabusEngine.decodeUnits(json)

        assertEquals(2, decoded.size)
        assertEquals("Unit 1: Linear Algebra", decoded[0].title)
        assertEquals(2, decoded[0].subUnits.size)
        assertTrue(decoded[0].subUnits[0].completed)
        assertFalse(decoded[0].subUnits[1].completed)
        assertEquals("Multiple Integrals", decoded[1].subUnits[1].title)
    }

    @Test
    fun daysRemainingUntilExam_computesCorrectPositiveZeroNegativeAndBlank() {
        assertEquals(10, SyllabusEngine.daysRemainingUntilExam("2026-05-20", "2026-05-10"))
        assertEquals(0, SyllabusEngine.daysRemainingUntilExam("2026-05-10", "2026-05-10"))
        assertEquals(-3, SyllabusEngine.daysRemainingUntilExam("2026-05-07", "2026-05-10"))
        assertNull(SyllabusEngine.daysRemainingUntilExam("", "2026-05-10"))
    }

    @Test
    fun toggleSubUnitInUnits_togglesOnlyTargetedSubUnit() {
        val units = sampleUnits()
        val (updated, nowCompleted) = SyllabusEngine.toggleSubUnitInUnits(units, "u1", "u1_s2")
        assertTrue(nowCompleted)
        assertTrue(updated[0].subUnits[0].completed)
        assertTrue(updated[0].subUnits[1].completed)
        assertFalse(updated[1].subUnits[0].completed)
    }

    @Test
    fun commonSubject_tracksIndependentYouVsFriendCompletion() {
        val units = sampleUnits().map { u ->
            u.copy(subUnits = u.subUnits.map { it.copy(completed = false) })
        }
        val commonSubject = SyllabusSubjectRecord(
            id = "subj_os",
            userId = "user_me",
            subjectName = "Operating Systems",
            paperCode = "CS301",
            examDate = "2026-06-01",
            unitsJson = SyllabusEngine.encodeUnits(units),
            planningScope = "COMMON"
        )

        val completions = listOf(
            // Me completed 3 out of 4 topics -> 75%
            SharedCompletionRecord(
                id = "c1",
                userId = "user_me",
                itemType = "SYLLABUS_TOPIC",
                itemId = SyllabusEngine.topicCompletionItemId("subj_os", "u1_s1"),
                status = "COMPLETED"
            ),
            SharedCompletionRecord(
                id = "c2",
                userId = "user_me",
                itemType = "SYLLABUS_TOPIC",
                itemId = SyllabusEngine.topicCompletionItemId("subj_os", "u1_s2"),
                status = "COMPLETED"
            ),
            SharedCompletionRecord(
                id = "c3",
                userId = "user_me",
                itemType = "SYLLABUS_TOPIC",
                itemId = SyllabusEngine.topicCompletionItemId("subj_os", "u2_s1"),
                status = "COMPLETED"
            ),
            // Friend completed 1 out of 4 topics -> 25%
            SharedCompletionRecord(
                id = "c4",
                userId = "user_friend",
                itemType = "SYLLABUS_TOPIC",
                itemId = SyllabusEngine.topicCompletionItemId("subj_os", "u1_s1"),
                status = "COMPLETED"
            )
        )

        val progress = SyllabusEngine.computeSubjectProgress(
            subject = commonSubject,
            myUserId = "user_me",
            friendUserId = "user_friend",
            sharedCompletions = completions,
            todayDate = "2026-05-20"
        )

        assertEquals(4, progress.totalSubUnits)
        assertEquals(3, progress.myCompletedCount)
        assertEquals(75, progress.myPercent)
        assertEquals(1, progress.friendCompletedCount)
        assertEquals(25, progress.friendPercent)
        assertEquals(12, progress.daysUntilExam)
    }

    @Test
    fun filterByViewMode_separatesMyFriendAndCommonCleanly() {
        val myPersonal = SyllabusSubjectRecord(id = "s1", userId = "me", subjectName = "Physics", planningScope = "PERSONAL")
        val friendPersonal = SyllabusSubjectRecord(id = "s2", userId = "fr", subjectName = "Chemistry", planningScope = "PERSONAL")
        val commonSubj = SyllabusSubjectRecord(id = "s3", userId = "me", subjectName = "DSA", planningScope = "COMMON")

        val myList = SyllabusEngine.filterByViewMode(listOf(myPersonal, commonSubj), listOf(friendPersonal, commonSubj), "me", PlanningViewMode.MY)
        val friendList = SyllabusEngine.filterByViewMode(listOf(myPersonal, commonSubj), listOf(friendPersonal, commonSubj), "me", PlanningViewMode.FRIEND)
        val commonList = SyllabusEngine.filterByViewMode(listOf(myPersonal, commonSubj), listOf(friendPersonal, commonSubj), "me", PlanningViewMode.COMMON)

        assertEquals(listOf("s1"), myList.map { it.id })
        assertEquals(listOf("s2"), friendList.map { it.id })
        assertEquals(listOf("s3"), commonList.map { it.id })
    }
}
