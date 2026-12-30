package com.peekly.app.domain.repository

import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.ExternalCalendarEvent
import com.peekly.app.domain.model.Goal
import com.peekly.app.domain.model.GoalWithProgress
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.Priority
import com.peekly.app.domain.model.ScheduledInstance
import com.peekly.app.domain.model.Subtask
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

interface CategoryRepository {
    fun observeAll(): Flow<List<Category>>
    suspend fun getById(id: Long): Category?
    suspend fun upsert(category: Category): Long
    suspend fun delete(category: Category)
}

interface GoalRepository {
    fun observeActiveWithProgress(): Flow<List<GoalWithProgress>>
    fun observeArchived(): Flow<List<Goal>>
    suspend fun getById(id: Long): Goal?
    suspend fun upsert(goal: Goal): Long
    suspend fun setArchived(goalId: Long, archived: Boolean)
    suspend fun delete(goal: Goal)
}

interface PlanRepository {
    fun observeSchedule(startDate: LocalDate, endDate: LocalDate): Flow<List<ScheduledInstance>>
    fun observeBacklog(): Flow<List<PlanItem>>
    fun observeCarryOver(today: LocalDate): Flow<List<PlanItem>>
    fun observeById(id: Long): Flow<PlanItem?>
    fun observeSubtasks(parentItemId: Long): Flow<List<Subtask>>

    suspend fun upsertItem(item: PlanItem): Long
    suspend fun deleteItem(id: Long)
    suspend fun setItemCompleted(id: Long, completed: Boolean)
    suspend fun rescheduleItem(
        id: Long,
        date: LocalDate?,
        startTime: LocalTime? = null,
        durationMinutes: Int? = null
    )

    suspend fun setOccurrenceCompleted(
        masterItemId: Long,
        originalDate: LocalDate,
        completed: Boolean
    )

    suspend fun skipOccurrence(masterItemId: Long, originalDate: LocalDate)
    suspend fun rescheduleOccurrence(
        masterItemId: Long,
        originalDate: LocalDate,
        newDate: LocalDate,
        newStartTime: LocalTime? = null,
        newDurationMinutes: Int? = null
    )

    suspend fun upsertSubtask(subtask: Subtask): Long
    suspend fun setSubtaskCompleted(id: Long, completed: Boolean)
    suspend fun deleteSubtask(id: Long)
}

data class DeviceCalendar(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val colorArgb: Long
)

/**
 * Abstraction over read-only Android CalendarProvider (Phase 2) so external
 * calendar sources can be swapped or extended cleanly later.
 */
interface ExternalCalendarSource {
    suspend fun getAvailableCalendars(): List<DeviceCalendar>

    suspend fun getEvents(
        calendarIds: Set<Long>,
        startDateTime: LocalDateTime,
        endDateTime: LocalDateTime
    ): List<ExternalCalendarEvent>
}

/**
 * Abstraction over the structured JSON LLM client (Phase 4 Gemini free tier)
 * so providers or a future backend proxy can be swapped without touching domain/UI.
 */
interface LlmClient {
    suspend fun generateStructuredJson(
        systemPrompt: String,
        userPrompt: String,
        jsonSchema: String
    ): Result<String>
}

data class VoiceScheduleSuggestion(
    val title: String,
    val suggestedCategoryId: Long?,
    val suggestedPriority: Priority,
    val suggestedDate: LocalDate?,
    val suggestedStartTime: LocalTime?,
    val suggestedDurationMinutes: Int?,
    val deadline: LocalDateTime?,
    val confidenceNotes: String? = null
)

interface VoiceSchedulingEngine {
    suspend fun parseTranscript(
        transcript: String,
        categories: List<Category>,
        today: LocalDate
    ): Result<List<VoiceScheduleSuggestion>>
}
