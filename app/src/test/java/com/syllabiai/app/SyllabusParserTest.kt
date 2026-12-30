package com.syllabiai.app

import com.syllabiai.app.data.ai.LocalSyllabusFallbackParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyllabusParserTest {

    @Test
    fun parsesWeeksAndAssignmentsFromPlainTextSyllabus() {
        val syllabus = """
            CS 301: Operating Systems
            Week 1: Processes and Threads
            Week 2: CPU Scheduling and Synchronization
            Week 3: Virtual Memory and Paging
            Homework 1: Process Shell Implementation (20%) due Week 2
            Midterm Exam: Concurrency & Scheduling (30%) due Week 3
        """.trimIndent()

        val parsed = LocalSyllabusFallbackParser.parse(syllabus, "CS301.pdf")

        assertEquals("CS 301: Operating Systems", parsed.courseTitle)
        assertEquals("CS 301", parsed.courseCode)
        assertEquals(3, parsed.modules.size)
        assertEquals(1, parsed.modules[0].weekNumber)
        assertEquals("Processes and Threads", parsed.modules[0].title)
        assertEquals(2, parsed.assignments.size)
        assertEquals(20, parsed.assignments[0].weightPercent)
        assertTrue(parsed.assignments[0].dueDateLabel.contains("Week 2"))
    }
}
