package com.syllabiai.app.domain.model

import kotlinx.serialization.Serializable

enum class MaterialType {
    STUDY_GUIDE,
    CHEAT_SHEET,
    FLASHCARDS,
    PRACTICE_QUIZ
}

enum class MaterialStatus {
    PENDING,
    READY,
    FAILED
}

enum class AssignmentStatus {
    TODO,
    IN_PROGRESS,
    COMPLETED
}

enum class AssignmentSource {
    SYLLABUS,
    AI_PRACTICE
}

enum class ChatRole {
    USER,
    AI_SUPERVISOR
}

data class Course(
    val id: Long = 0,
    val title: String,
    val courseCode: String,
    val term: String,
    val summary: String,
    val accentColorHex: Long,
    val syllabusSourceName: String,
    val syllabusRawText: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class CourseModule(
    val id: Long = 0,
    val courseId: Long,
    val weekNumber: Int,
    val title: String,
    val summary: String,
    val learningObjectives: List<String>,
    val materials: List<StudyMaterial> = emptyList()
)

data class StudyMaterial(
    val id: Long = 0,
    val moduleId: Long,
    val type: MaterialType,
    val title: String,
    val contentMarkdown: String,
    val status: MaterialStatus = MaterialStatus.READY
)

data class Assignment(
    val id: Long = 0,
    val courseId: Long,
    val moduleId: Long? = null,
    val title: String,
    val description: String,
    val dueDateLabel: String,
    val weightPercent: Int? = null,
    val source: AssignmentSource = AssignmentSource.SYLLABUS,
    val status: AssignmentStatus = AssignmentStatus.TODO,
    val aiFeedback: String? = null
)

data class Announcement(
    val id: Long = 0,
    val courseId: Long,
    val title: String,
    val message: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class ChatMessage(
    val id: Long = 0,
    val courseId: Long,
    val role: ChatRole,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class CourseOverview(
    val course: Course,
    val moduleCount: Int,
    val totalAssignments: Int,
    val completedAssignments: Int,
    val nextDeadlineLabel: String?
)

data class CourseDetail(
    val course: Course,
    val modules: List<CourseModule>,
    val assignments: List<Assignment>,
    val announcements: List<Announcement>,
    val chatMessages: List<ChatMessage>
)

@Serializable
data class ParsedSyllabus(
    val courseTitle: String,
    val courseCode: String = "",
    val term: String = "Current Term",
    val courseSummary: String,
    val welcomeAnnouncement: String,
    val modules: List<ParsedModule>,
    val assignments: List<ParsedAssignment>
)

@Serializable
data class ParsedModule(
    val weekNumber: Int,
    val title: String,
    val summary: String,
    val learningObjectives: List<String> = emptyList(),
    val studyGuideMarkdown: String = ""
)

@Serializable
data class ParsedAssignment(
    val title: String,
    val description: String,
    val dueDateLabel: String,
    val weekNumber: Int? = null,
    val weightPercent: Int? = null
)
