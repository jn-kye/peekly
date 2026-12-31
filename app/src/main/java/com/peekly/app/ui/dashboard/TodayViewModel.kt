package com.peekly.app.ui.dashboard

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.ExternalCalendarEvent
import com.peekly.app.domain.model.GoalWithProgress
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.ScheduledInstance
import com.peekly.app.domain.repository.CategoryRepository
import com.peekly.app.domain.repository.ExternalCalendarSource
import com.peekly.app.domain.repository.GoalRepository
import com.peekly.app.domain.repository.PlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

@Immutable
data class TodayUiState(
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val weekDays: List<LocalDate> = emptyList(),
    val greeting: String = "Good morning",
    val isDaytime: Boolean = LocalTime.now().hour in 5..17,
    val carryOverItems: List<PlanItem> = emptyList(),
    val todayTimedBlocks: List<ScheduledInstance> = emptyList(),
    val todayFlexibleTasks: List<ScheduledInstance> = emptyList(),
    val todayExternalEvents: List<ExternalCalendarEvent> = emptyList(),
    val tomorrowItems: List<ScheduledInstance> = emptyList(),
    val categoriesById: Map<Long, Category> = emptyMap(),
    val allCategories: List<Category> = emptyList(),
    val goals: List<GoalWithProgress> = emptyList()
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val planRepository: PlanRepository,
    categoryRepository: CategoryRepository,
    goalRepository: GoalRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val externalCalendarSource: ExternalCalendarSource
) : ViewModel() {

    private val today: LocalDate = LocalDate.now()
    private val tomorrow: LocalDate = today.plusDays(1)
    private val weekStart: LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    private val weekEnd: LocalDate = weekStart.plusDays(6)
    private val weekDays: List<LocalDate> = (0L..6L).map { weekStart.plusDays(it) }
    private val rangeStart: LocalDate = minOf(weekStart, today)
    private val rangeEnd: LocalDate = maxOf(weekEnd, tomorrow)

    private val selectedDate = MutableStateFlow(today)
    private val externalEvents = MutableStateFlow<List<ExternalCalendarEvent>>(emptyList())

    init {
        viewModelScope.launch {
            userPreferencesRepository.preferences
                .map { it.calendarOverlayEnabled to it.selectedCalendarIds }
                .distinctUntilChanged()
                .collect { (enabled, ids) ->
                    externalEvents.value = if (enabled && ids.isNotEmpty()) {
                        externalCalendarSource.getEvents(
                            calendarIds = ids,
                            startDateTime = rangeStart.atStartOfDay(),
                            endDateTime = rangeEnd.plusDays(1).atStartOfDay()
                        )
                    } else {
                        emptyList()
                    }
                }
        }
    }

    private val userNameFlow = userPreferencesRepository.preferences
        .map { it.userName }
        .distinctUntilChanged()

    private val scheduleContextFlow = combine(
        planRepository.observeSchedule(rangeStart, rangeEnd),
        planRepository.observeCarryOver(today),
        externalEvents,
        selectedDate,
        userNameFlow
    ) { schedule, carryOver, extEvents, activeDate, userName ->
        ScheduleContext(schedule, carryOver, extEvents, activeDate, userName)
    }

    val uiState: StateFlow<TodayUiState> = combine(
        scheduleContextFlow,
        categoryRepository.observeAll(),
        goalRepository.observeActiveWithProgress()
    ) { ctx, categories, goals ->
        val dayInstances = ctx.schedule.filter { it.occurrenceDate == ctx.selectedDate }
        val dayExternalEvents = ctx.externalEvents.filter { ev ->
            val evStart = ev.startDateTime.toLocalDate()
            val evEnd = ev.endDateTime.toLocalDate()
            !ctx.selectedDate.isBefore(evStart) &&
                if (ev.isAllDay) ctx.selectedDate.isBefore(evEnd) else !ctx.selectedDate.isAfter(evEnd)
        }
        val tomorrowInstances = ctx.schedule.filter { it.occurrenceDate == tomorrow }
        val now = LocalTime.now()

        TodayUiState(
            isLoading = false,
            today = today,
            selectedDate = ctx.selectedDate,
            weekDays = weekDays,
            greeting = greetingFor(now, ctx.userName),
            isDaytime = now.hour in 5..17,
            carryOverItems = ctx.carryOver,
            todayTimedBlocks = dayInstances.filter { it.startTime != null },
            todayFlexibleTasks = dayInstances.filter { it.startTime == null },
            todayExternalEvents = dayExternalEvents,
            tomorrowItems = tomorrowInstances,
            categoriesById = categories.associateBy { it.id },
            allCategories = categories,
            goals = goals
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(
            isLoading = true,
            today = today,
            selectedDate = today,
            weekDays = weekDays,
            greeting = greetingFor(LocalTime.now(), ""),
            isDaytime = LocalTime.now().hour in 5..17
        )
    )

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun toggleInstanceComplete(instance: ScheduledInstance) {
        viewModelScope.launch {
            if (instance.isRecurringInstance) {
                planRepository.setOccurrenceCompleted(
                    masterItemId = instance.item.id,
                    originalDate = instance.occurrenceDate,
                    completed = !instance.isCompleted
                )
            } else {
                planRepository.setItemCompleted(
                    id = instance.item.id,
                    completed = !instance.isCompleted
                )
            }
        }
    }

    fun moveCarryOverToToday(itemId: Long) {
        viewModelScope.launch {
            planRepository.rescheduleItem(itemId, date = today)
        }
    }

    fun moveCarryOverToTomorrow(itemId: Long) {
        viewModelScope.launch {
            planRepository.rescheduleItem(itemId, date = tomorrow)
        }
    }

    fun moveCarryOverToBacklog(itemId: Long) {
        viewModelScope.launch {
            planRepository.rescheduleItem(itemId, date = null, startTime = null, durationMinutes = null)
        }
    }

    private fun greetingFor(time: LocalTime, name: String): String {
        val cleaned = name.trim()
        return if (cleaned.isNotEmpty()) {
            when {
                time.hour < 12 -> "Morning, $cleaned"
                time.hour < 18 -> "Afternoon, $cleaned"
                else -> "Evening, $cleaned"
            }
        } else {
            when {
                time.hour < 12 -> "Good morning"
                time.hour < 18 -> "Good afternoon"
                else -> "Good evening"
            }
        }
    }

    private data class ScheduleContext(
        val schedule: List<ScheduledInstance>,
        val carryOver: List<PlanItem>,
        val externalEvents: List<ExternalCalendarEvent>,
        val selectedDate: LocalDate,
        val userName: String
    )
}
