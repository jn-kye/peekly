package com.peekly.app.domain.recurrence

import com.peekly.app.domain.model.ItemOccurrence
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.RecurrenceFrequency
import com.peekly.app.domain.model.RecurrenceRule
import com.peekly.app.domain.model.ScheduledInstance
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/**
 * Pure Kotlin projection engine that expands recurring [PlanItem] rules lazily
 * over a requested date range and merges sparse [ItemOccurrence] overrides.
 */
class RecurrenceProjector @Inject constructor() {

    fun project(
        items: List<PlanItem>,
        overrides: List<ItemOccurrence>,
        startDate: LocalDate,
        endDate: LocalDate
    ): List<ScheduledInstance> {
        if (endDate.isBefore(startDate)) return emptyList()

        val overridesByMaster = overrides.groupBy { it.masterItemId }
        val results = mutableListOf<ScheduledInstance>()

        for (item in items) {
            val anchorDate = item.scheduledDate ?: continue
            val rule = item.recurrenceRule

            if (rule == null) {
                if (!anchorDate.isBefore(startDate) && !anchorDate.isAfter(endDate)) {
                    results.add(
                        ScheduledInstance(
                            item = item,
                            occurrenceDate = anchorDate,
                            startTime = item.startTime,
                            durationMinutes = item.durationMinutes,
                            isCompleted = item.isCompleted,
                            isRecurringInstance = false
                        )
                    )
                }
                continue
            }

            val masterOverrides = overridesByMaster[item.id].orEmpty()
            val overrideByOriginalDate = masterOverrides.associateBy { it.originalDate }
            val processedOriginalDates = mutableSetOf<LocalDate>()

            val effectiveEnd = rule.endDate?.let { if (it.isBefore(endDate)) it else endDate } ?: endDate
            val effectiveStart = if (anchorDate.isAfter(startDate)) anchorDate else startDate

            if (!effectiveEnd.isBefore(effectiveStart)) {
                var cursor = effectiveStart
                while (!cursor.isAfter(effectiveEnd)) {
                    if (matchesRule(anchorDate, cursor, rule)) {
                        processedOriginalDates.add(cursor)
                        val override = overrideByOriginalDate[cursor]
                        if (override?.isSkipped != true) {
                            val targetDate = override?.overrideDate ?: cursor
                            if (!targetDate.isBefore(startDate) && !targetDate.isAfter(endDate)) {
                                results.add(
                                    ScheduledInstance(
                                        item = item,
                                        occurrenceDate = targetDate,
                                        startTime = override?.overrideStartTime ?: item.startTime,
                                        durationMinutes = override?.overrideDurationMinutes ?: item.durationMinutes,
                                        isCompleted = override?.isCompleted ?: false,
                                        isRecurringInstance = true
                                    )
                                )
                            }
                        }
                    }
                    cursor = cursor.plusDays(1)
                }
            }

            // Include occurrences whose original date lay outside [startDate, endDate]
            // (or beyond the base rule window) but were moved into [startDate, endDate].
            for (override in masterOverrides) {
                if (override.isSkipped) continue
                if (override.originalDate in processedOriginalDates) continue
                val movedDate = override.overrideDate ?: continue
                if (!movedDate.isBefore(startDate) && !movedDate.isAfter(endDate)) {
                    results.add(
                        ScheduledInstance(
                            item = item,
                            occurrenceDate = movedDate,
                            startTime = override.overrideStartTime ?: item.startTime,
                            durationMinutes = override.overrideDurationMinutes ?: item.durationMinutes,
                            isCompleted = override.isCompleted,
                            isRecurringInstance = true
                        )
                    )
                }
            }
        }

        return results.sortedWith(
            compareBy<ScheduledInstance> { it.occurrenceDate }
                .thenBy { it.startTime == null }
                .thenBy { it.startTime }
                .thenByDescending { it.item.priority.ordinal }
                .thenBy { it.item.id }
        )
    }

    private fun matchesRule(
        anchorDate: LocalDate,
        candidate: LocalDate,
        rule: RecurrenceRule
    ): Boolean {
        if (candidate.isBefore(anchorDate)) return false
        rule.endDate?.let { if (candidate.isAfter(it)) return false }

        return when (rule.frequency) {
            RecurrenceFrequency.DAILY -> true
            RecurrenceFrequency.DAYS_OF_WEEK -> {
                if (rule.daysOfWeek.isEmpty()) candidate.dayOfWeek == anchorDate.dayOfWeek
                else candidate.dayOfWeek in rule.daysOfWeek
            }
            RecurrenceFrequency.WEEKLY -> candidate.dayOfWeek == anchorDate.dayOfWeek
            RecurrenceFrequency.BIWEEKLY -> {
                val daysBetween = ChronoUnit.DAYS.between(anchorDate, candidate)
                daysBetween % 14L == 0L
            }
            RecurrenceFrequency.MONTHLY -> {
                val clampedDay = minOf(anchorDate.dayOfMonth, candidate.lengthOfMonth())
                candidate.dayOfMonth == clampedDay
            }
        }
    }
}
