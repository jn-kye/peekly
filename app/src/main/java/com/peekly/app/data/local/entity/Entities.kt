package com.peekly.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.peekly.app.domain.model.PlanItemType
import com.peekly.app.domain.model.Priority
import com.peekly.app.domain.model.RecurrenceRule
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val colorArgb: Long,
    val iconKey: String,
    val sortOrder: Int = 0,
    val isDefault: Boolean = false
)

@Entity(
    tableName = "goals",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("categoryId")]
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val categoryId: Long,
    val targetDate: LocalDate? = null,
    val isArchived: Boolean = false,
    val createdAt: LocalDateTime
)

@Entity(
    tableName = "plan_items",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("categoryId"),
        Index("goalId"),
        Index("scheduledDate")
    ]
)
data class PlanItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: PlanItemType,
    val title: String,
    val notes: String = "",
    val categoryId: Long,
    val goalId: Long? = null,
    val priority: Priority,
    val scheduledDate: LocalDate? = null,
    val startTime: LocalTime? = null,
    val durationMinutes: Int? = null,
    val deadline: LocalDateTime? = null,
    val isCompleted: Boolean = false,
    val completedAt: LocalDateTime? = null,
    val recurrenceRule: RecurrenceRule? = null,
    val reminderOffsetMinutes: Int? = null,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime
)

@Entity(
    tableName = "subtasks",
    foreignKeys = [
        ForeignKey(
            entity = PlanItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("parentItemId")]
)
data class SubtaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val parentItemId: Long,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "item_occurrences",
    foreignKeys = [
        ForeignKey(
            entity = PlanItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["masterItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["masterItemId", "originalDate"], unique = true),
        Index("originalDate"),
        Index("overrideDate")
    ]
)
data class ItemOccurrenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val masterItemId: Long,
    val originalDate: LocalDate,
    val overrideDate: LocalDate? = null,
    val overrideStartTime: LocalTime? = null,
    val overrideDurationMinutes: Int? = null,
    val isCompleted: Boolean = false,
    val isSkipped: Boolean = false
)
