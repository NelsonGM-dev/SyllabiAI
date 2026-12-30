package com.syllabiai.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.syllabiai.app.data.local.entity.AnnouncementEntity
import com.syllabiai.app.data.local.entity.AssignmentEntity
import com.syllabiai.app.data.local.entity.ChatMessageEntity
import com.syllabiai.app.data.local.entity.CourseEntity
import com.syllabiai.app.data.local.entity.ModuleEntity
import com.syllabiai.app.data.local.entity.StudyMaterialEntity
import com.syllabiai.app.domain.model.AssignmentStatus
import com.syllabiai.app.domain.model.MaterialStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY createdAt DESC")
    fun observeCourses(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE id = :courseId")
    fun observeCourse(courseId: Long): Flow<CourseEntity?>

    @Query("SELECT * FROM courses WHERE id = :courseId")
    suspend fun getCourseById(courseId: Long): CourseEntity?

    @Query("SELECT * FROM modules WHERE courseId = :courseId ORDER BY weekNumber ASC, id ASC")
    fun observeModulesForCourse(courseId: Long): Flow<List<ModuleEntity>>

    @Query("SELECT * FROM study_materials WHERE moduleId IN (:moduleIds) ORDER BY id ASC")
    fun observeMaterialsForModules(moduleIds: List<Long>): Flow<List<StudyMaterialEntity>>

    @Query("SELECT * FROM study_materials WHERE id = :materialId")
    suspend fun getMaterialById(materialId: Long): StudyMaterialEntity?

    @Query("SELECT * FROM assignments ORDER BY id ASC")
    fun observeAllAssignments(): Flow<List<AssignmentEntity>>

    @Query("SELECT * FROM assignments WHERE courseId = :courseId ORDER BY id ASC")
    fun observeAssignmentsForCourse(courseId: Long): Flow<List<AssignmentEntity>>

    @Query("SELECT * FROM modules ORDER BY weekNumber ASC")
    fun observeAllModules(): Flow<List<ModuleEntity>>

    @Query("SELECT * FROM announcements WHERE courseId = :courseId ORDER BY createdAt DESC")
    fun observeAnnouncementsForCourse(courseId: Long): Flow<List<AnnouncementEntity>>

    @Query("SELECT * FROM chat_messages WHERE courseId = :courseId ORDER BY createdAt ASC")
    fun observeChatMessagesForCourse(courseId: Long): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: CourseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModule(module: ModuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaterials(materials: List<StudyMaterialEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaterial(material: StudyMaterialEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssignments(assignments: List<AssignmentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnouncement(announcement: AnnouncementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessageEntity): Long

    @Query("UPDATE assignments SET status = :status WHERE id = :assignmentId")
    suspend fun updateAssignmentStatus(assignmentId: Long, status: AssignmentStatus)

    @Query("UPDATE study_materials SET contentMarkdown = :markdown, status = :status WHERE id = :materialId")
    suspend fun updateMaterialContent(materialId: Long, markdown: String, status: MaterialStatus)

    @Query("DELETE FROM courses WHERE id = :courseId")
    suspend fun deleteCourse(courseId: Long)
}
