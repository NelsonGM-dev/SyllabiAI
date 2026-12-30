package com.syllabiai.app.data.ai

import com.syllabiai.app.domain.model.ChatMessage
import com.syllabiai.app.domain.model.Course
import com.syllabiai.app.domain.model.CourseModule
import com.syllabiai.app.domain.model.ParsedSyllabus

interface AiCourseService {
    suspend fun parseSyllabus(
        rawSyllabusText: String,
        sourceName: String
    ): Result<ParsedSyllabus>

    suspend fun generateStudyGuide(
        course: Course,
        module: CourseModule
    ): Result<String>

    suspend fun askCourseTutor(
        course: Course,
        modules: List<CourseModule>,
        history: List<ChatMessage>,
        question: String
    ): Result<String>
}
