package com.peekly.app.data.repository

import com.peekly.app.data.local.dao.CategoryDao
import com.peekly.app.data.local.dao.GoalDao
import com.peekly.app.data.local.dao.ItemOccurrenceDao
import com.peekly.app.data.local.dao.PlanItemDao
import com.peekly.app.data.local.dao.SubtaskDao
import com.peekly.app.data.local.entity.ItemOccurrenceEntity
import com.peekly.app.data.mapper.toDomain
import com.peekly.app.data.mapper.toEntity
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.Goal
import com.peekly.app.domain.model.GoalWithProgress
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.ScheduledInstance
import com.peekly.app.domain.model.Subtask
import com.peekly.app.domain.recurrence.RecurrenceProjector
import com.peekly.app.domain.repository.CategoryRepository
import com.peekly.app.domain.repository.GoalRepository
import com.peekly.app.domain.repository.PlanRepository
import com.peekly.app.notifications.ScheduleSyncCoordinator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val categoryDao: CategoryDao
) : CategoryRepository {

    override fun observeAll(): Flow<List<Category>> =
        categoryDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getById(id: Long): Category? =
        categoryDao.getById(id)?.toDomain()

    override suspend fun upsert(category: Category): Long =
        categoryDao.upsert(category.toEntity())

    override suspend fun delete(category: Category) {
        categoryDao.delete(category.toEntity())
    }
}

@Singleton
class GoalRepositoryImpl @Inject constructor(
    private val goalDao: GoalDao
) : GoalRepository {

    override fun observeActiveWithProgress(): Flow<List<GoalWithProgress>> =
        goalDao.observeActiveWithProgress().map { rows -> rows.map { it.toDomain() } }

    override fun observeArchived(): Flow<List<Goal>> =
        goalDao.observeArchived().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getById(id: Long): Goal? =
        goalDao.getById(id)?.toDomain()

    override suspend fun upsert(goal: Goal): Long =
        goalDao.upsert(goal.toEntity())

    override suspend fun setArchived(goalId: Long, archived: Boolean) {
        goalDao.setArchived(goalId, archived)
    }

    override suspend fun delete(goal: Goal) {
        goalDao.delete(goal.toEntity())
    }
}

@Singleton
class PlanRepositoryImpl @Inject constructor(
    private val planItemDao: PlanItemDao,
    private val subtaskDao: SubtaskDao,
    private val itemOccurrenceDao: ItemOccurrenceDao,
    private val recurrenceProjector: RecurrenceProjector,
    private val syncCoordinator: ScheduleSyncCoordinator
) : PlanRepository {

    override fun observeSchedule(
        startDate: LocalDate,
        endDate: LocalDate
    ): Flow<List<ScheduledInstance>> = combine(
        planItemDao.observeNonRecurringInRange(startDate, endDate),
        planItemDao.observeAllRecurring(),
        itemOccurrenceDao.observeInRange(startDate, endDate)
    ) { nonRecurring, recurring, overrides ->
        val allItems = (nonRecurring + recurring).map { it.toDomain() }
        val domainOverrides = overrides.map { it.toDomain() }
        recurrenceProjector.project(
            items = allItems,
            overrides = domainOverrides,
            startDate = startDate,
            endDate = endDate
        )
    }

    override fun observeBacklog(): Flow<List<PlanItem>> =
        planItemDao.observeBacklog().map { rows -> rows.map { it.toDomain() } }

    override fun observeCarryOver(today: LocalDate): Flow<List<PlanItem>> =
        planItemDao.observeCarryOver(today).map { rows -> rows.map { it.toDomain() } }

    override fun observeById(id: Long): Flow<PlanItem?> = combine(
        planItemDao.observeById(id),
        subtaskDao.observeForItem(id)
    ) { itemEntity, subtaskEntities ->
        itemEntity?.toDomain(subtasks = subtaskEntities.map { it.toDomain() })
    }

    override fun observeSubtasks(parentItemId: Long): Flow<List<Subtask>> =
        subtaskDao.observeForItem(parentItemId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun upsertItem(item: PlanItem): Long {
        val now = LocalDateTime.now()
        val entity = item.toEntity().copy(
            createdAt = if (item.id == 0L) now else item.createdAt,
            updatedAt = now
        )
        val rowId = planItemDao.upsert(entity)
        syncCoordinator.onScheduleChanged()
        return rowId
    }

    override suspend fun deleteItem(id: Long) {
        planItemDao.deleteById(id)
        syncCoordinator.onScheduleChanged()
    }

    override suspend fun setItemCompleted(id: Long, completed: Boolean) {
        val now = LocalDateTime.now()
        planItemDao.updateCompletion(
            id = id,
            completed = completed,
            completedAt = if (completed) now else null,
            updatedAt = now
        )
        syncCoordinator.onScheduleChanged()
    }

    override suspend fun rescheduleItem(
        id: Long,
        date: LocalDate?,
        startTime: LocalTime?,
        durationMinutes: Int?
    ) {
        planItemDao.reschedule(
            id = id,
            date = date,
            startTime = startTime,
            durationMinutes = durationMinutes,
            updatedAt = LocalDateTime.now()
        )
        syncCoordinator.onScheduleChanged()
    }

    override suspend fun setOccurrenceCompleted(
        masterItemId: Long,
        originalDate: LocalDate,
        completed: Boolean
    ) {
        val existing = itemOccurrenceDao.getForMasterAndDate(masterItemId, originalDate)
        val updated = existing?.copy(isCompleted = completed)
            ?: ItemOccurrenceEntity(
                masterItemId = masterItemId,
                originalDate = originalDate,
                isCompleted = completed
            )
        itemOccurrenceDao.upsert(updated)
        syncCoordinator.onScheduleChanged()
    }

    override suspend fun skipOccurrence(masterItemId: Long, originalDate: LocalDate) {
        val existing = itemOccurrenceDao.getForMasterAndDate(masterItemId, originalDate)
        val updated = existing?.copy(isSkipped = true)
            ?: ItemOccurrenceEntity(
                masterItemId = masterItemId,
                originalDate = originalDate,
                isSkipped = true
            )
        itemOccurrenceDao.upsert(updated)
        syncCoordinator.onScheduleChanged()
    }

    override suspend fun rescheduleOccurrence(
        masterItemId: Long,
        originalDate: LocalDate,
        newDate: LocalDate,
        newStartTime: LocalTime?,
        newDurationMinutes: Int?
    ) {
        val existing = itemOccurrenceDao.getForMasterAndDate(masterItemId, originalDate)
        val updated = existing?.copy(
            overrideDate = newDate,
            overrideStartTime = newStartTime ?: existing.overrideStartTime,
            overrideDurationMinutes = newDurationMinutes ?: existing.overrideDurationMinutes,
            isSkipped = false
        ) ?: ItemOccurrenceEntity(
            masterItemId = masterItemId,
            originalDate = originalDate,
            overrideDate = newDate,
            overrideStartTime = newStartTime,
            overrideDurationMinutes = newDurationMinutes
        )
        itemOccurrenceDao.upsert(updated)
        syncCoordinator.onScheduleChanged()
    }

    override suspend fun upsertSubtask(subtask: Subtask): Long =
        subtaskDao.upsert(subtask.toEntity())

    override suspend fun setSubtaskCompleted(id: Long, completed: Boolean) {
        subtaskDao.setCompleted(id, completed)
    }

    override suspend fun deleteSubtask(id: Long) {
        subtaskDao.deleteById(id)
    }
}
