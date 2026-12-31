package com.peekly.app.ui.weekly

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.model.Category
import com.peekly.app.domain.model.ExternalCalendarEvent
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.ScheduledInstance
import com.peekly.app.domain.repository.CategoryRepository
import com.peekly.app.domain.repository.ExternalCalendarSource
import com.peekly.app.domain.repository.PlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

enum class WeekViewMode {
    THREE_DAY,
    SEVEN_DAY
}

@Immutable
data class WeekUiState(
    val today: LocalDate = LocalDate.now(),
    val anchorDate: LocalDate = LocalDate.now(),
    val viewMode: WeekViewMode = WeekViewMode.THREE_DAY,
    val visibleDays: List<LocalDate> = (0L..2L).map { LocalDate.now().plusDays(it) },
    val instancesByDay: Map<LocalDate, List<ScheduledInstance>> = emptyMap(),
    val externalEventsByDay: Map<LocalDate, List<ExternalCalendarEvent>> = emptyMap(),
    val backlogItems: List<PlanItem> = emptyList(),
    val categoriesById: Map<Long, Category> = emptyMap()
)

private data class WindowSpec(
    val anchorDate: LocalDate,
    val viewMode: WeekViewMode,
    val visibleDays: List<LocalDate>
) {
    val startDate: LocalDate get() = visibleDays.first()
    val endDate: LocalDate get() = visibleDays.last()
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WeekViewModel @Inject constructor(
    private val planRepository: PlanRepository,
    categoryRepository: CategoryRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val externalCalendarSource: ExternalCalendarSource
) : ViewModel() {

    private val today: LocalDate = LocalDate.now()
    private val anchorDate = MutableStateFlow(today)
    private val viewMode = MutableStateFlow(WeekViewMode.THREE_DAY)
    private val refreshTick = MutableStateFlow(0)

    private val windowSpec = combine(anchorDate, viewMode) { anchor, mode ->
        val days = when (mode) {
            WeekViewMode.THREE_DAY -> (0L..2L).map { anchor.plusDays(it) }
            WeekViewMode.SEVEN_DAY -> {
                val weekStart = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                (0L..6L).map { weekStart.plusDays(it) }
            }
        }
        WindowSpec(anchorDate = anchor, viewMode = mode, visibleDays = days)
    }.distinctUntilChanged()

    private val scheduleFlow = windowSpec.flatMapLatest { spec ->
        planRepository.observeSchedule(spec.startDate, spec.endDate)
    }

    private val externalEventsFlow = MutableStateFlow<List<ExternalCalendarEvent>>(emptyList())

    init {
        viewModelScope.launch {
            combine(
                windowSpec,
                userPreferencesRepository.preferences
                    .map { it.calendarOverlayEnabled to it.selectedCalendarIds }
                    .distinctUntilChanged(),
                refreshTick
            ) { spec, (enabled, ids), _ ->
                Triple(spec, enabled, ids)
            }.collect { (spec, enabled, ids) ->
                externalEventsFlow.value = if (enabled && ids.isNotEmpty()) {
                    externalCalendarSource.getEvents(
                        calendarIds = ids,
                        startDateTime = spec.startDate.atStartOfDay(),
                        endDateTime = spec.endDate.plusDays(1).atStartOfDay()
                    )
                } else {
                    emptyList()
                }
            }
        }
    }

    val uiState: StateFlow<WeekUiState> = combine(
        windowSpec,
        scheduleFlow,
        externalEventsFlow,
        planRepository.observeBacklog(),
        categoryRepository.observeAll()
    ) { spec, instances, extEvents, backlog, categories ->
        val extByDay = mutableMapOf<LocalDate, MutableList<ExternalCalendarEvent>>()
        for (ev in extEvents) {
            val evStartDate = ev.startDateTime.toLocalDate()
            val evEndDate = ev.endDateTime.toLocalDate()
            for (day in spec.visibleDays) {
                val overlaps = if (ev.isAllDay) {
                    !day.isBefore(evStartDate) && day.isBefore(evEndDate.coerceAtLeast(evStartDate.plusDays(1)))
                } else {
                    !day.isBefore(evStartDate) && !day.isAfter(evEndDate) &&
                        !(day == evEndDate && ev.endDateTime.toLocalTime() == LocalTime.MIDNIGHT && evEndDate.isAfter(evStartDate))
                }
                if (overlaps) {
                    extByDay.getOrPut(day) { mutableListOf() }.add(ev)
                }
            }
        }

        WeekUiState(
            today = today,
            anchorDate = spec.anchorDate,
            viewMode = spec.viewMode,
            visibleDays = spec.visibleDays,
            instancesByDay = instances.groupBy { it.occurrenceDate },
            externalEventsByDay = extByDay,
            backlogItems = backlog,
            categoriesById = categories.associateBy { it.id }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WeekUiState(today = today, anchorDate = today)
    )

    fun setViewMode(mode: WeekViewMode) {
        viewMode.value = mode
    }

    fun shiftWindow(direction: Int) {
        val step = if (viewMode.value == WeekViewMode.THREE_DAY) 3L else 7L
        anchorDate.value = anchorDate.value.plusDays(step * direction)
    }

    fun jumpToToday() {
        anchorDate.value = today
    }

    fun focusDayInThreeDay(day: LocalDate) {
        anchorDate.value = day
        viewMode.value = WeekViewMode.THREE_DAY
    }

    fun refreshExternalCalendars() {
        refreshTick.value += 1
    }

    fun scheduleBacklogItem(
        itemId: Long,
        date: LocalDate,
        startTime: LocalTime?,
        durationMinutes: Int? = if (startTime != null) 60 else null
    ) {
        viewModelScope.launch {
            planRepository.rescheduleItem(
                id = itemId,
                date = date,
                startTime = startTime,
                durationMinutes = durationMinutes
            )
        }
    }

    fun moveInstance(
        instance: ScheduledInstance,
        newDate: LocalDate,
        newStartTime: LocalTime?,
        newDurationMinutes: Int? = instance.durationMinutes ?: 60
    ) {
        viewModelScope.launch {
            if (instance.isRecurringInstance) {
                planRepository.rescheduleOccurrence(
                    masterItemId = instance.item.id,
                    originalDate = instance.occurrenceDate,
                    newDate = newDate,
                    newStartTime = newStartTime,
                    newDurationMinutes = newDurationMinutes
                )
            } else {
                planRepository.rescheduleItem(
                    id = instance.item.id,
                    date = newDate,
                    startTime = newStartTime,
                    durationMinutes = newDurationMinutes
                )
            }
        }
    }

    fun resizeInstance(
        instance: ScheduledInstance,
        newDurationMinutes: Int
    ) {
        viewModelScope.launch {
            if (instance.isRecurringInstance) {
                planRepository.rescheduleOccurrence(
                    masterItemId = instance.item.id,
                    originalDate = instance.occurrenceDate,
                    newDate = instance.occurrenceDate,
                    newStartTime = instance.startTime,
                    newDurationMinutes = newDurationMinutes
                )
            } else {
                planRepository.rescheduleItem(
                    id = instance.item.id,
                    date = instance.occurrenceDate,
                    startTime = instance.startTime,
                    durationMinutes = newDurationMinutes
                )
            }
        }
    }

    fun unscheduleToBacklog(itemId: Long) {
        viewModelScope.launch {
            planRepository.rescheduleItem(
                id = itemId,
                date = null,
                startTime = null,
                durationMinutes = null
            )
        }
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
                planRepository.setItemCompleted(instance.item.id, !instance.isCompleted)
            }
        }
    }
}
