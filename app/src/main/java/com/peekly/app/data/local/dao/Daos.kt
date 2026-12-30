package com.peekly.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.peekly.app.data.local.entity.CategoryEntity
import com.peekly.app.data.local.entity.GoalEntity
import com.peekly.app.data.local.entity.ItemOccurrenceEntity
import com.peekly.app.data.local.entity.PlanItemEntity
import com.peekly.app.data.local.entity.SubtaskEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class GoalProgressRow(
    @Embedded val goal: GoalEntity,
    val totalTasks: Int,
    val completedTasks: Int
)

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CategoryEntity?

    @Upsert
    suspend fun upsert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface GoalDao {
    @Query(
        """
        SELECT g.*,
               COUNT(p.id) AS totalTasks,
               COALESCE(SUM(CASE WHEN p.isCompleted = 1 THEN 1 ELSE 0 END), 0) AS completedTasks
        FROM goals g
        LEFT JOIN plan_items p ON p.goalId = g.id AND p.type = 'TASK'
        WHERE g.isArchived = 0
        GROUP BY g.id
        ORDER BY g.targetDate IS NULL, g.targetDate ASC, g.createdAt DESC
        """
    )
    fun observeActiveWithProgress(): Flow<List<GoalProgressRow>>

    @Query("SELECT * FROM goals WHERE isArchived = 1 ORDER BY createdAt DESC")
    fun observeArchived(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals ORDER BY id ASC")
    suspend fun getAllOnce(): List<GoalEntity>

    @Query("SELECT * FROM goals WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): GoalEntity?

    @Upsert
    suspend fun upsert(goal: GoalEntity): Long

    @Query("UPDATE goals SET isArchived = :archived WHERE id = :goalId")
    suspend fun setArchived(goalId: Long, archived: Boolean)

    @Delete
    suspend fun delete(goal: GoalEntity)

    @Query("DELETE FROM goals")
    suspend fun deleteAll()
}

@Dao
interface PlanItemDao {
    @Query(
        """
        SELECT * FROM plan_items
        WHERE scheduledDate IS NULL AND isCompleted = 0
        ORDER BY deadline IS NULL, deadline ASC, priority DESC, createdAt DESC
        """
    )
    fun observeBacklog(): Flow<List<PlanItemEntity>>

    @Query(
        """
        SELECT * FROM plan_items
        WHERE type = 'TASK'
          AND recurrenceRule IS NULL
          AND isCompleted = 0
          AND scheduledDate IS NOT NULL
          AND scheduledDate < :today
        ORDER BY scheduledDate ASC, priority DESC, id ASC
        """
    )
    fun observeCarryOver(today: LocalDate): Flow<List<PlanItemEntity>>

    @Query(
        """
        SELECT * FROM plan_items
        WHERE recurrenceRule IS NULL
          AND scheduledDate IS NOT NULL
          AND scheduledDate BETWEEN :startDate AND :endDate
        ORDER BY scheduledDate ASC, startTime IS NULL, startTime ASC, priority DESC
        """
    )
    fun observeNonRecurringInRange(
        startDate: LocalDate,
        endDate: LocalDate
    ): Flow<List<PlanItemEntity>>

    @Query("SELECT * FROM plan_items WHERE recurrenceRule IS NOT NULL")
    fun observeAllRecurring(): Flow<List<PlanItemEntity>>

    @Query("SELECT * FROM plan_items ORDER BY id ASC")
    suspend fun getAllOnce(): List<PlanItemEntity>

    @Query("SELECT * FROM plan_items WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<PlanItemEntity?>

    @Upsert
    suspend fun upsert(item: PlanItemEntity): Long

    @Query(
        """
        UPDATE plan_items
        SET isCompleted = :completed,
            completedAt = :completedAt,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateCompletion(
        id: Long,
        completed: Boolean,
        completedAt: LocalDateTime?,
        updatedAt: LocalDateTime
    )

    @Query(
        """
        UPDATE plan_items
        SET scheduledDate = :date,
            startTime = :startTime,
            durationMinutes = :durationMinutes,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun reschedule(
        id: Long,
        date: LocalDate?,
        startTime: LocalTime?,
        durationMinutes: Int?,
        updatedAt: LocalDateTime
    )

    @Query("DELETE FROM plan_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM plan_items")
    suspend fun deleteAll()
}

@Dao
interface SubtaskDao {
    @Query("SELECT * FROM subtasks WHERE parentItemId = :parentItemId ORDER BY sortOrder ASC, id ASC")
    fun observeForItem(parentItemId: Long): Flow<List<SubtaskEntity>>

    @Query("SELECT * FROM subtasks ORDER BY id ASC")
    suspend fun getAllOnce(): List<SubtaskEntity>

    @Upsert
    suspend fun upsert(subtask: SubtaskEntity): Long

    @Query("UPDATE subtasks SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM subtasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM subtasks")
    suspend fun deleteAll()
}

@Dao
interface ItemOccurrenceDao {
    @Query(
        """
        SELECT * FROM item_occurrences
        WHERE originalDate BETWEEN :startDate AND :endDate
           OR (overrideDate IS NOT NULL AND overrideDate BETWEEN :startDate AND :endDate)
        """
    )
    fun observeInRange(
        startDate: LocalDate,
        endDate: LocalDate
    ): Flow<List<ItemOccurrenceEntity>>

    @Query("SELECT * FROM item_occurrences WHERE masterItemId = :masterItemId")
    fun observeForMaster(masterItemId: Long): Flow<List<ItemOccurrenceEntity>>

    @Query("SELECT * FROM item_occurrences ORDER BY id ASC")
    suspend fun getAllOnce(): List<ItemOccurrenceEntity>

    @Query(
        """
        SELECT * FROM item_occurrences
        WHERE masterItemId = :masterItemId AND originalDate = :originalDate
        LIMIT 1
        """
    )
    suspend fun getForMasterAndDate(
        masterItemId: Long,
        originalDate: LocalDate
    ): ItemOccurrenceEntity?

    @Upsert
    suspend fun upsert(occurrence: ItemOccurrenceEntity): Long

    @Delete
    suspend fun delete(occurrence: ItemOccurrenceEntity)

    @Query("DELETE FROM item_occurrences")
    suspend fun deleteAll()
}
