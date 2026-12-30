package com.peekly.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.peekly.app.data.local.PeeklyDatabase
import com.peekly.app.data.local.entity.CategoryEntity
import com.peekly.app.data.local.entity.GoalEntity
import com.peekly.app.data.local.entity.ItemOccurrenceEntity
import com.peekly.app.data.local.entity.PlanItemEntity
import com.peekly.app.data.local.entity.SubtaskEntity
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.model.PlanItemType
import com.peekly.app.domain.model.Priority
import com.peekly.app.domain.model.RecurrenceRule
import com.peekly.app.notifications.AlarmScheduler
import com.peekly.app.notifications.ScheduleSyncCoordinator
import com.peekly.app.widget.WidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class CategoryBackup(
    val id: Long,
    val name: String,
    val colorArgb: Long,
    val iconKey: String,
    val sortOrder: Int,
    val isDefault: Boolean
)

@Serializable
private data class GoalBackup(
    val id: Long,
    val title: String,
    val description: String,
    val categoryId: Long,
    val targetDate: String? = null,
    val isArchived: Boolean = false,
    val createdAt: String
)

@Serializable
private data class PlanItemBackup(
    val id: Long,
    val type: String,
    val title: String,
    val notes: String,
    val categoryId: Long,
    val goalId: Long? = null,
    val priority: String,
    val scheduledDate: String? = null,
    val startTime: String? = null,
    val durationMinutes: Int? = null,
    val deadline: String? = null,
    val isCompleted: Boolean = false,
    val completedAt: String? = null,
    val recurrenceRule: RecurrenceRule? = null,
    val reminderOffsetMinutes: Int? = null,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
private data class SubtaskBackup(
    val id: Long,
    val parentItemId: Long,
    val title: String,
    val isCompleted: Boolean,
    val sortOrder: Int
)

@Serializable
private data class OccurrenceBackup(
    val id: Long,
    val masterItemId: Long,
    val originalDate: String,
    val overrideDate: String? = null,
    val overrideStartTime: String? = null,
    val overrideDurationMinutes: Int? = null,
    val isCompleted: Boolean,
    val isSkipped: Boolean
)

@Serializable
private data class PeeklyBackupPayload(
    val version: Int = 1,
    val exportedAt: String,
    val categories: List<CategoryBackup>,
    val goals: List<GoalBackup>,
    val planItems: List<PlanItemBackup>,
    val subtasks: List<SubtaskBackup>,
    val occurrences: List<OccurrenceBackup>
)

@Singleton
class PeeklyBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: PeeklyDatabase,
    private val syncCoordinator: ScheduleSyncCoordinator,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val alarmScheduler: AlarmScheduler,
    private val widgetUpdater: WidgetUpdater
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val categories = database.categoryDao().getAllOnce().map {
                CategoryBackup(it.id, it.name, it.colorArgb, it.iconKey, it.sortOrder, it.isDefault)
            }
            val goals = database.goalDao().getAllOnce().map {
                GoalBackup(
                    it.id, it.title, it.description, it.categoryId,
                    it.targetDate?.toString(), it.isArchived, it.createdAt.toString()
                )
            }
            val items = database.planItemDao().getAllOnce().map {
                PlanItemBackup(
                    it.id, it.type.name, it.title, it.notes, it.categoryId, it.goalId,
                    it.priority.name, it.scheduledDate?.toString(), it.startTime?.toString(),
                    it.durationMinutes, it.deadline?.toString(), it.isCompleted,
                    it.completedAt?.toString(), it.recurrenceRule, it.reminderOffsetMinutes,
                    it.createdAt.toString(), it.updatedAt.toString()
                )
            }
            val subtasks = database.subtaskDao().getAllOnce().map {
                SubtaskBackup(it.id, it.parentItemId, it.title, it.isCompleted, it.sortOrder)
            }
            val occurrences = database.itemOccurrenceDao().getAllOnce().map {
                OccurrenceBackup(
                    it.id, it.masterItemId, it.originalDate.toString(),
                    it.overrideDate?.toString(), it.overrideStartTime?.toString(),
                    it.overrideDurationMinutes, it.isCompleted, it.isSkipped
                )
            }

            val payload = PeeklyBackupPayload(
                exportedAt = LocalDateTime.now().toString(),
                categories = categories,
                goals = goals,
                planItems = items,
                subtasks = subtasks,
                occurrences = occurrences
            )
            val encoded = json.encodeToString(payload)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(encoded.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open destination file")

            items.size
        }
    }

    suspend fun importFromUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: error("Unable to read backup file")
            val payload = json.decodeFromString<PeeklyBackupPayload>(raw)

            database.withTransaction {
                val catDao = database.categoryDao()
                val goalDao = database.goalDao()
                val itemDao = database.planItemDao()
                val subtaskDao = database.subtaskDao()
                val occDao = database.itemOccurrenceDao()

                payload.categories.forEach {
                    catDao.upsert(CategoryEntity(it.id, it.name, it.colorArgb, it.iconKey, it.sortOrder, it.isDefault))
                }
                payload.goals.forEach {
                    goalDao.upsert(
                        GoalEntity(
                            it.id, it.title, it.description, it.categoryId,
                            it.targetDate?.let(LocalDate::parse), it.isArchived,
                            LocalDateTime.parse(it.createdAt)
                        )
                    )
                }
                payload.planItems.forEach {
                    itemDao.upsert(
                        PlanItemEntity(
                            id = it.id,
                            type = PlanItemType.valueOf(it.type),
                            title = it.title,
                            notes = it.notes,
                            categoryId = it.categoryId,
                            goalId = it.goalId,
                            priority = Priority.valueOf(it.priority),
                            scheduledDate = it.scheduledDate?.let(LocalDate::parse),
                            startTime = it.startTime?.let(LocalTime::parse),
                            durationMinutes = it.durationMinutes,
                            deadline = it.deadline?.let(LocalDateTime::parse),
                            isCompleted = it.isCompleted,
                            completedAt = it.completedAt?.let(LocalDateTime::parse),
                            recurrenceRule = it.recurrenceRule,
                            reminderOffsetMinutes = it.reminderOffsetMinutes,
                            createdAt = LocalDateTime.parse(it.createdAt),
                            updatedAt = LocalDateTime.parse(it.updatedAt)
                        )
                    )
                }
                payload.subtasks.forEach {
                    subtaskDao.upsert(SubtaskEntity(it.id, it.parentItemId, it.title, it.isCompleted, it.sortOrder))
                }
                payload.occurrences.forEach {
                    occDao.upsert(
                        ItemOccurrenceEntity(
                            it.id, it.masterItemId, LocalDate.parse(it.originalDate),
                            it.overrideDate?.let(LocalDate::parse),
                            it.overrideStartTime?.let(LocalTime::parse),
                            it.overrideDurationMinutes, it.isCompleted, it.isSkipped
                        )
                    )
                }
            }

            syncCoordinator.onScheduleChanged()
            payload.planItems.size
        }
    }

    suspend fun deleteAllData(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            alarmScheduler.cancelAllAlarmsAndNotifications()

            database.withTransaction {
                database.itemOccurrenceDao().deleteAll()
                database.subtaskDao().deleteAll()
                database.planItemDao().deleteAll()
                database.goalDao().deleteAll()
                database.categoryDao().deleteAll()
                val defaults = PeeklyDatabase.defaultCategories().mapIndexed { index, cat ->
                    cat.copy(id = (index + 1).toLong())
                }
                database.categoryDao().insertAll(defaults)
            }

            userPreferencesRepository.clearAll()
            runCatching { widgetUpdater.updateAll() }
            Unit
        }
    }
}
