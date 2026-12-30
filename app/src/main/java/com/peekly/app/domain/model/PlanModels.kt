package com.peekly.app.domain.model

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class Category(
    val id: Long = 0L,
    val name: String,
    val colorArgb: Long,
    val iconKey: String,
    val sortOrder: Int = 0,
    val isDefault: Boolean = false
)

data class Goal(
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val categoryId: Long,
    val targetDate: LocalDate? = null,
    val isArchived: Boolean = false,
    val createdAt: LocalDateTime = LocalDateTime.now()
)

data class GoalWithProgress(
    val goal: Goal,
    val totalTasks: Int,
    val completedTasks: Int
) {
    val progress: Float
        get() = if (totalTasks <= 0) 0f else (completedTasks.toFloat() / totalTasks.toFloat()).coerceIn(0f, 1f)
}

enum class PlanItemType {
    TASK,
    EVENT
}

enum class Priority {
    LOW,
    MEDIUM,
    HIGH,
    URGENT
}

@Serializable
enum class RecurrenceFrequency {
    DAILY,
    DAYS_OF_WEEK,
    WEEKLY,
    BIWEEKLY,
    MONTHLY
}

@Serializable
data class RecurrenceRule(
    val frequency: RecurrenceFrequency,
    val daysOfWeek: Set<DayOfWeek> = emptySet(),
    val endDateIso: String? = null
) {
    val endDate: LocalDate?
        get() = endDateIso?.let { LocalDate.parse(it) }
}

data class Subtask(
    val id: Long = 0L,
    val parentItemId: Long,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0
)

data class PlanItem(
    val id: Long = 0L,
    val type: PlanItemType = PlanItemType.TASK,
    val title: String,
    val notes: String = "",
    val categoryId: Long,
    val goalId: Long? = null,
    val priority: Priority = Priority.MEDIUM,
    val scheduledDate: LocalDate? = null,
    val startTime: LocalTime? = null,
    val durationMinutes: Int? = null,
    val deadline: LocalDateTime? = null,
    val isCompleted: Boolean = false,
    val completedAt: LocalDateTime? = null,
    val recurrenceRule: RecurrenceRule? = null,
    val reminderOffsetMinutes: Int? = null,
    val createdAt: LocalDateTime = LocalDateTime.now(),
    val updatedAt: LocalDateTime = LocalDateTime.now(),
    val subtasks: List<Subtask> = emptyList()
)

data class ItemOccurrence(
    val id: Long = 0L,
    val masterItemId: Long,
    val originalDate: LocalDate,
    val overrideDate: LocalDate? = null,
    val overrideStartTime: LocalTime? = null,
    val overrideDurationMinutes: Int? = null,
    val isCompleted: Boolean = false,
    val isSkipped: Boolean = false
)

data class ScheduledInstance(
    val item: PlanItem,
    val occurrenceDate: LocalDate,
    val startTime: LocalTime?,
    val durationMinutes: Int?,
    val isCompleted: Boolean,
    val isRecurringInstance: Boolean
)

data class ExternalCalendarEvent(
    val eventId: Long,
    val calendarId: Long,
    val title: String,
    val startDateTime: LocalDateTime,
    val endDateTime: LocalDateTime,
    val isAllDay: Boolean,
    val colorArgb: Long
)
