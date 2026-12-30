package com.syllabiai.app.data.repository

import com.syllabiai.app.data.ai.AiCourseService
import com.syllabiai.app.data.local.dao.CourseDao
import com.syllabiai.app.data.local.entity.AnnouncementEntity
import com.syllabiai.app.data.local.entity.AssignmentEntity
import com.syllabiai.app.data.local.entity.ChatMessageEntity
import com.syllabiai.app.data.local.entity.CourseEntity
import com.syllabiai.app.data.local.entity.ModuleEntity
import com.syllabiai.app.data.local.entity.StudyMaterialEntity
import com.syllabiai.app.domain.model.Announcement
import com.syllabiai.app.domain.model.Assignment
import com.syllabiai.app.domain.model.AssignmentSource
import com.syllabiai.app.domain.model.AssignmentStatus
import com.syllabiai.app.domain.model.ChatMessage
import com.syllabiai.app.domain.model.ChatRole
import com.syllabiai.app.domain.model.Course
import com.syllabiai.app.domain.model.CourseDetail
import com.syllabiai.app.domain.model.CourseModule
import com.syllabiai.app.domain.model.CourseOverview
import com.syllabiai.app.domain.model.MaterialStatus
import com.syllabiai.app.domain.model.MaterialType
import com.syllabiai.app.domain.model.ParsedSyllabus
import com.syllabiai.app.domain.model.StudyMaterial
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CourseRepository @Inject constructor(
    private val courseDao: CourseDao,
    private val aiCourseService: AiCourseService,
    private val json: Json
) {
    private val coursePalette = listOf(
        0xFF1A73E8L, // Classroom Blue
        0xFF1E8E3EL, // Emerald Green
        0xFF9334E6L, // Deep Purple
        0xFFE37400L, // Warm Amber
        0xFF00838FL  // Teal
    )

    fun observeCourseOverviews(): Flow<List<CourseOverview>> {
        return combine(
            courseDao.observeCourses(),
            courseDao.observeAllModules(),
            courseDao.observeAllAssignments()
        ) { courses, modules, assignments ->
            courses.map { courseEntity ->
                val courseModules = modules.filter { it.courseId == courseEntity.id }
                val courseAssignments = assignments.filter { it.courseId == courseEntity.id }
                val completed = courseAssignments.count { it.status == AssignmentStatus.COMPLETED }
                val nextDue = courseAssignments.firstOrNull { it.status != AssignmentStatus.COMPLETED }?.dueDateLabel
                CourseOverview(
                    course = courseEntity.toDomain(),
                    moduleCount = courseModules.size,
                    totalAssignments = courseAssignments.size,
                    completedAssignments = completed,
                    nextDeadlineLabel = nextDue
                )
            }
        }
    }

    fun observeAllAssignmentsWithCourse(): Flow<List<Pair<Assignment, Course?>>> {
        return combine(
            courseDao.observeAllAssignments(),
            courseDao.observeCourses()
        ) { assignments, courses ->
            val courseMap = courses.associateBy { it.id }
            assignments.map { entity ->
                entity.toDomain() to courseMap[entity.courseId]?.toDomain()
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeCourseDetail(courseId: Long): Flow<CourseDetail?> {
        val modulesWithMaterialsFlow = courseDao.observeModulesForCourse(courseId)
            .flatMapLatest { moduleEntities ->
                if (moduleEntities.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    val ids = moduleEntities.map { it.id }
                    courseDao.observeMaterialsForModules(ids).map { materialEntities ->
                        val grouped = materialEntities.groupBy { it.moduleId }
                        moduleEntities.map { moduleEntity ->
                            moduleEntity.toDomain(
                                materials = grouped[moduleEntity.id].orEmpty().map { it.toDomain() }
                            )
                        }
                    }
                }
            }

        return combine(
            courseDao.observeCourse(courseId),
            modulesWithMaterialsFlow,
            courseDao.observeAssignmentsForCourse(courseId),
            courseDao.observeAnnouncementsForCourse(courseId),
            courseDao.observeChatMessagesForCourse(courseId)
        ) { course, modules, assignments, announcements, chatMessages ->
            course?.let {
                CourseDetail(
                    course = it.toDomain(),
                    modules = modules,
                    assignments = assignments.map { a -> a.toDomain() },
                    announcements = announcements.map { ann -> ann.toDomain() },
                    chatMessages = chatMessages.map { msg -> msg.toDomain() }
                )
            }
        }
    }

    suspend fun parseSyllabusPreview(rawText: String, sourceName: String): Result<ParsedSyllabus> =
        aiCourseService.parseSyllabus(rawText, sourceName)

    suspend fun saveParsedCourse(
        parsed: ParsedSyllabus,
        rawText: String,
        sourceName: String
    ): Long {
        val existingCount = courseDao.observeCourses().first().size
        val accent = coursePalette[existingCount % coursePalette.size]
        val courseId = courseDao.insertCourse(
            CourseEntity(
                title = parsed.courseTitle,
                courseCode = parsed.courseCode.ifBlank { "COURSE" },
                term = parsed.term,
                summary = parsed.courseSummary,
                accentColorHex = accent,
                syllabusSourceName = sourceName,
                syllabusRawText = rawText,
                createdAt = System.currentTimeMillis()
            )
        )

        val weekToModuleId = mutableMapOf<Int, Long>()
        parsed.modules.forEach { module ->
            val moduleId = courseDao.insertModule(
                ModuleEntity(
                    courseId = courseId,
                    weekNumber = module.weekNumber,
                    title = module.title,
                    summary = module.summary,
                    learningObjectivesJson = json.encodeToString(module.learningObjectives)
                )
            )
            weekToModuleId[module.weekNumber] = moduleId

            if (module.studyGuideMarkdown.isNotBlank()) {
                courseDao.insertMaterial(
                    StudyMaterialEntity(
                        moduleId = moduleId,
                        type = MaterialType.STUDY_GUIDE,
                        title = "Week ${module.weekNumber} Study Guide",
                        contentMarkdown = module.studyGuideMarkdown,
                        status = MaterialStatus.READY
                    )
                )
            }
        }

        val assignmentEntities = parsed.assignments.map { assignment ->
            AssignmentEntity(
                courseId = courseId,
                moduleId = assignment.weekNumber?.let { weekToModuleId[it] },
                title = assignment.title,
                description = assignment.description,
                dueDateLabel = assignment.dueDateLabel,
                weightPercent = assignment.weightPercent,
                source = AssignmentSource.SYLLABUS,
                status = AssignmentStatus.TODO,
                aiFeedback = null
            )
        }
        if (assignmentEntities.isNotEmpty()) {
            courseDao.insertAssignments(assignmentEntities)
        }

        courseDao.insertAnnouncement(
            AnnouncementEntity(
                courseId = courseId,
                title = "Welcome from your AI Course Supervisor",
                message = parsed.welcomeAnnouncement,
                createdAt = System.currentTimeMillis()
            )
        )

        courseDao.insertChatMessage(
            ChatMessageEntity(
                courseId = courseId,
                role = ChatRole.AI_SUPERVISOR,
                content = "Hi! I'm your AI supervisor for ${parsed.courseTitle}. Ask me to explain any week's topic, summarize readings, or help you prepare for upcoming deadlines.",
                createdAt = System.currentTimeMillis()
            )
        )

        return courseId
    }

    suspend fun toggleAssignmentComplete(assignment: Assignment) {
        val nextStatus = if (assignment.status == AssignmentStatus.COMPLETED) {
            AssignmentStatus.TODO
        } else {
            AssignmentStatus.COMPLETED
        }
        courseDao.updateAssignmentStatus(assignment.id, nextStatus)
    }

    suspend fun generateOrRefreshStudyGuide(course: Course, module: CourseModule): Result<String> {
        val existingGuide = module.materials.firstOrNull { it.type == MaterialType.STUDY_GUIDE }
        val result = aiCourseService.generateStudyGuide(course, module)
        result.onSuccess { markdown ->
            if (existingGuide != null) {
                courseDao.updateMaterialContent(existingGuide.id, markdown, MaterialStatus.READY)
            } else {
                courseDao.insertMaterial(
                    StudyMaterialEntity(
                        moduleId = module.id,
                        type = MaterialType.STUDY_GUIDE,
                        title = "Week ${module.weekNumber} Study Guide",
                        contentMarkdown = markdown,
                        status = MaterialStatus.READY
                    )
                )
            }
        }
        return result
    }

    suspend fun sendTutorMessage(
        course: Course,
        modules: List<CourseModule>,
        history: List<ChatMessage>,
        userQuestion: String
    ): Result<Unit> {
        val trimmed = userQuestion.trim()
        if (trimmed.isBlank()) return Result.success(Unit)

        courseDao.insertChatMessage(
            ChatMessageEntity(
                courseId = course.id,
                role = ChatRole.USER,
                content = trimmed,
                createdAt = System.currentTimeMillis()
            )
        )

        return aiCourseService.askCourseTutor(course, modules, history, trimmed).map { reply ->
            courseDao.insertChatMessage(
                ChatMessageEntity(
                    courseId = course.id,
                    role = ChatRole.AI_SUPERVISOR,
                    content = reply,
                    createdAt = System.currentTimeMillis()
                )
            )
            Unit
        }
    }

    suspend fun deleteCourse(courseId: Long) {
        courseDao.deleteCourse(courseId)
    }

    private fun CourseEntity.toDomain() = Course(
        id = id,
        title = title,
        courseCode = courseCode,
        term = term,
        summary = summary,
        accentColorHex = accentColorHex,
        syllabusSourceName = syllabusSourceName,
        syllabusRawText = syllabusRawText,
        createdAt = createdAt
    )

    private fun ModuleEntity.toDomain(materials: List<StudyMaterial>): CourseModule {
        val objectives = runCatching {
            json.decodeFromString<List<String>>(learningObjectivesJson)
        }.getOrDefault(emptyList())
        return CourseModule(
            id = id,
            courseId = courseId,
            weekNumber = weekNumber,
            title = title,
            summary = summary,
            learningObjectives = objectives,
            materials = materials
        )
    }

    private fun StudyMaterialEntity.toDomain() = StudyMaterial(
        id = id,
        moduleId = moduleId,
        type = type,
        title = title,
        contentMarkdown = contentMarkdown,
        status = status
    )

    private fun AssignmentEntity.toDomain() = Assignment(
        id = id,
        courseId = courseId,
        moduleId = moduleId,
        title = title,
        description = description,
        dueDateLabel = dueDateLabel,
        weightPercent = weightPercent,
        source = source,
        status = status,
        aiFeedback = aiFeedback
    )

    private fun AnnouncementEntity.toDomain() = Announcement(
        id = id,
        courseId = courseId,
        title = title,
        message = message,
        createdAt = createdAt
    )

    private fun ChatMessageEntity.toDomain() = ChatMessage(
        id = id,
        courseId = courseId,
        role = role,
        content = content,
        createdAt = createdAt
    )
}
