package com.syllabiai.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.syllabiai.app.domain.model.AssignmentSource
import com.syllabiai.app.domain.model.AssignmentStatus
import com.syllabiai.app.domain.model.ChatRole
import com.syllabiai.app.domain.model.MaterialStatus
import com.syllabiai.app.domain.model.MaterialType

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val courseCode: String,
    val term: String,
    val summary: String,
    val accentColorHex: Long,
    val syllabusSourceName: String,
    val syllabusRawText: String,
    val createdAt: Long
)

@Entity(
    tableName = "modules",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId")]
)
data class ModuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val weekNumber: Int,
    val title: String,
    val summary: String,
    val learningObjectivesJson: String
)

@Entity(
    tableName = "study_materials",
    foreignKeys = [
        ForeignKey(
            entity = ModuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["moduleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("moduleId")]
)
data class StudyMaterialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val moduleId: Long,
    val type: MaterialType,
    val title: String,
    val contentMarkdown: String,
    val status: MaterialStatus
)

@Entity(
    tableName = "assignments",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId"), Index("moduleId")]
)
data class AssignmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val moduleId: Long?,
    val title: String,
    val description: String,
    val dueDateLabel: String,
    val weightPercent: Int?,
    val source: AssignmentSource,
    val status: AssignmentStatus,
    val aiFeedback: String?
)

@Entity(
    tableName = "announcements",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId")]
)
data class AnnouncementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val title: String,
    val message: String,
    val createdAt: Long
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val role: ChatRole,
    val content: String,
    val createdAt: Long
)
