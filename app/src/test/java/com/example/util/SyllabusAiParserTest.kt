package com.example.util

import com.example.data.model.SyllabusSubUnit
import com.example.data.model.SyllabusUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SyllabusAiParserTest {

    @Test
    fun parseStructuredJsonList_detectsMultipleSubjectsWithSeparateUnits() {
        val multiJson = """
            {
              "subjects": [
                {
                  "subjectName": "Data Structures",
                  "paperCode": "CS-301",
                  "units": [
                    { "title": "Unit 1: Arrays & Lists", "subUnits": ["Arrays", "Linked Lists", "Stacks"] },
                    { "title": "Unit 2: Trees", "subUnits": ["Binary Trees", "BST"] }
                  ]
                },
                {
                  "subjectName": "Discrete Mathematics",
                  "paperCode": "MA-302",
                  "units": [
                    { "title": "Unit 1: Sets & Logic", "subUnits": ["Propositional Logic", "Sets & Relations"] },
                    { "title": "Unit 2: Graph Theory", "subUnits": ["Paths & Cycles"] }
                  ]
                }
              ]
            }
        """.trimIndent()

        val drafts = SyllabusAiParser.parseStructuredJsonList(multiJson, sourceType = "PDF")
        assertEquals(2, drafts.size)

        assertEquals("Data Structures", drafts[0].subjectName)
        assertEquals("CS-301", drafts[0].paperCode)
        assertEquals("PDF", drafts[0].sourceType)
        assertEquals(2, drafts[0].units.size)
        assertEquals(3, drafts[0].units[0].subUnits.size)
        assertEquals("Linked Lists", drafts[0].units[0].subUnits[1].title)

        assertEquals("Discrete Mathematics", drafts[1].subjectName)
        assertEquals("MA-302", drafts[1].paperCode)
        assertEquals(2, drafts[1].units.size)
        assertEquals("Paths & Cycles", drafts[1].units[1].subUnits[0].title)
    }

    @Test
    fun parseStructuredJsonList_supportsLegacySingleSubjectFormat() {
        val singleJson = """
            {
              "subjectName": "Physics Paper 1",
              "paperCode": "PHY-101",
              "units": [
                { "title": "Unit 1: Mechanics", "subUnits": ["Newton's Laws", "Energy"] }
              ]
            }
        """.trimIndent()

        val drafts = SyllabusAiParser.parseStructuredJsonList(singleJson, sourceType = "PHOTO")
        assertEquals(1, drafts.size)
        assertEquals("Physics Paper 1", drafts[0].subjectName)
        assertEquals("PHY-101", drafts[0].paperCode)
        assertEquals("PHOTO", drafts[0].sourceType)
        assertEquals(2, drafts[0].units[0].subUnits.size)
    }

    @Test
    fun mergeSubjectDrafts_combinesSplitPdfBatchesWithoutDuplicatingUnits() {
        val batch1 = ParsedSyllabusDraft(
            subjectName = "Operating Systems",
            paperCode = "CS-401",
            units = listOf(
                SyllabusUnit("u1", "Unit 1: Processes", listOf(SyllabusSubUnit("u1_s1", "Scheduling")))
            ),
            sourceType = "PDF"
        )
        val batch2 = ParsedSyllabusDraft(
            subjectName = "Operating Systems",
            paperCode = "CS-401",
            units = listOf(
                SyllabusUnit("u1", "Unit 1: Processes", listOf(SyllabusSubUnit("u1_s1", "Scheduling"))),
                SyllabusUnit("u2", "Unit 2: Memory", listOf(SyllabusSubUnit("u2_s1", "Paging")))
            ),
            sourceType = "PDF"
        )
        val batchOther = ParsedSyllabusDraft(
            subjectName = "DBMS",
            paperCode = "CS-402",
            units = listOf(
                SyllabusUnit("u1", "Unit 1: ER Model", listOf(SyllabusSubUnit("u1_s1", "Entities")))
            ),
            sourceType = "PDF"
        )

        val merged = SyllabusAiParser.mergeSubjectDrafts(listOf(batch1, batch2, batchOther))
        assertEquals(2, merged.size)
        val os = merged.first { it.paperCode == "CS-401" }
        assertEquals(2, os.units.size)
        assertTrue(os.units.any { it.title == "Unit 1: Processes" })
        assertTrue(os.units.any { it.title == "Unit 2: Memory" })
        assertEquals("u2_s1", os.units[1].subUnits[0].id)
    }
}
