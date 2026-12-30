package com.syllabiai.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.syllabiai.app.data.local.dao.CourseDao
import com.syllabiai.app.data.local.entity.AnnouncementEntity
import com.syllabiai.app.data.local.entity.AssignmentEntity
import com.syllabiai.app.data.local.entity.ChatMessageEntity
import com.syllabiai.app.data.local.entity.CourseEntity
import com.syllabiai.app.data.local.entity.ModuleEntity
import com.syllabiai.app.data.local.entity.StudyMaterialEntity
import com.syllabiai.app.domain.model.AssignmentSource
import com.syllabiai.app.domain.model.AssignmentStatus
import com.syllabiai.app.domain.model.ChatRole
import com.syllabiai.app.domain.model.MaterialStatus
import com.syllabiai.app.domain.model.MaterialType

class SyllabiTypeConverters {
    @TypeConverter
    fun fromMaterialType(value: MaterialType): String = value.name

    @TypeConverter
    fun toMaterialType(value: String): MaterialType = MaterialType.valueOf(value)

    @TypeConverter
    fun fromMaterialStatus(value: MaterialStatus): String = value.name

    @TypeConverter
    fun toMaterialStatus(value: String): MaterialStatus = MaterialStatus.valueOf(value)

    @TypeConverter
    fun fromAssignmentStatus(value: AssignmentStatus): String = value.name

    @TypeConverter
    fun toAssignmentStatus(value: String): AssignmentStatus = AssignmentStatus.valueOf(value)

    @TypeConverter
    fun fromAssignmentSource(value: AssignmentSource): String = value.name

    @TypeConverter
    fun toAssignmentSource(value: String): AssignmentSource = AssignmentSource.valueOf(value)

    @TypeConverter
    fun fromChatRole(value: ChatRole): String = value.name

    @TypeConverter
    fun toChatRole(value: String): ChatRole = ChatRole.valueOf(value)
}

@Database(
    entities = [
        CourseEntity::class,
        ModuleEntity::class,
        StudyMaterialEntity::class,
        AssignmentEntity::class,
        AnnouncementEntity::class,
        ChatMessageEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(SyllabiTypeConverters::class)
abstract class SyllabiDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
}
