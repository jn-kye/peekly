package com.peekly.app.domain.voice

import com.peekly.app.domain.model.ExternalCalendarEvent
import com.peekly.app.domain.model.ScheduledInstance
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class FreeWindow(
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime
)

object FreeSlotCalculator {

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val dateFormatter = DateTimeFormatter.ofPattern("EEE yyyy-MM-dd")

    fun computeFreeWindows(
        startDate: LocalDate,
        daysCount: Int = 7,
        instances: List<ScheduledInstance>,
        externalEvents: List<ExternalCalendarEvent>,
        dayStart: LocalTime = LocalTime.of(8, 0),
        dayEnd: LocalTime = LocalTime.of(22, 0),
        minSlotMinutes: Int = 30
    ): List<FreeWindow> {
        val results = mutableListOf<FreeWindow>()

        for (offset in 0 until daysCount) {
            val date = startDate.plusDays(offset.toLong())
            val busy = mutableListOf<Pair<LocalTime, LocalTime>>()

            instances
                .filter { it.occurrenceDate == date && !it.isCompleted && it.startTime != null }
                .forEach { inst ->
                    val start = inst.startTime!!
                    val dur = (inst.durationMinutes ?: 60).coerceAtLeast(15)
                    val end = start.plusMinutes(dur.toLong()).let {
                        if (it.isBefore(start)) LocalTime.of(23, 59) else it
                    }
                    busy.add(clampRange(start, end, dayStart, dayEnd) ?: return@forEach)
                }

            externalEvents
                .filter { !it.isAllDay }
                .forEach { ext ->
                    val evStartDate = ext.startDateTime.toLocalDate()
                    val evEndDate = ext.endDateTime.toLocalDate()
                    if (date.isBefore(evStartDate) || date.isAfter(evEndDate)) return@forEach
                    val start = if (evStartDate.isBefore(date)) dayStart else ext.startDateTime.toLocalTime()
                    val end = if (evEndDate.isAfter(date)) dayEnd else ext.endDateTime.toLocalTime()
                    busy.add(clampRange(start, end, dayStart, dayEnd) ?: return@forEach)
                }

            // Merge overlapping busy intervals
            val merged = mutableListOf<Pair<LocalTime, LocalTime>>()
            busy.sortedBy { it.first }.forEach { range ->
                if (merged.isEmpty() || range.first.isAfter(merged.last().second)) {
                    merged.add(range)
                } else {
                    val last = merged.removeAt(merged.lastIndex)
                    val extendedEnd = if (range.second.isAfter(last.second)) range.second else last.second
                    merged.add(last.first to extendedEnd)
                }
            }

            var cursor = dayStart
            for ((busyStart, busyEnd) in merged) {
                if (busyStart.isAfter(cursor)) {
                    val gapMin = Duration.between(cursor, busyStart).toMinutes()
                    if (gapMin >= minSlotMinutes) {
                        results.add(FreeWindow(date, cursor, busyStart))
                    }
                }
                if (busyEnd.isAfter(cursor)) cursor = busyEnd
            }
            if (dayEnd.isAfter(cursor)) {
                val gapMin = Duration.between(cursor, dayEnd).toMinutes()
                if (gapMin >= minSlotMinutes) {
                    results.add(FreeWindow(date, cursor, dayEnd))
                }
            }
        }

        return results
    }

    fun formatForPrompt(windows: List<FreeWindow>): String {
        if (windows.isEmpty()) return "No open windows found."
        return windows.groupBy { it.date }.entries
            .sortedBy { it.key }
            .joinToString("\n") { (date, dayWindows) ->
                val ranges = dayWindows.joinToString(", ") {
                    "${it.startTime.format(timeFormatter)}-${it.endTime.format(timeFormatter)}"
                }
                "${date.format(dateFormatter)}: $ranges"
            }
    }

    private fun clampRange(
        start: LocalTime,
        end: LocalTime,
        min: LocalTime,
        max: LocalTime
    ): Pair<LocalTime, LocalTime>? {
        val clampedStart = if (start.isBefore(min)) min else start
        val clampedEnd = if (end.isAfter(max)) max else end
        return if (clampedEnd.isAfter(clampedStart)) clampedStart to clampedEnd else null
    }
}
