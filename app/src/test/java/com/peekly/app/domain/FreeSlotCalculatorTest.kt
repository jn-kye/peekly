package com.peekly.app.domain

import com.peekly.app.domain.model.ExternalCalendarEvent
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.ScheduledInstance
import com.peekly.app.domain.voice.FreeSlotCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class FreeSlotCalculatorTest {

    private val day = LocalDate.of(2026, 12, 26)

    @Test
    fun `subtracts merged busy Peekly and external events from day window`() {
        val peekly = listOf(
            ScheduledInstance(
                item = PlanItem(id = 1, title = "CS", categoryId = 1, scheduledDate = day, startTime = LocalTime.of(9, 0), durationMinutes = 90),
                occurrenceDate = day,
                startTime = LocalTime.of(9, 0),
                durationMinutes = 90,
                isCompleted = false,
                isRecurringInstance = false
            ),
            // Completed task should not block free time
            ScheduledInstance(
                item = PlanItem(id = 2, title = "Done", categoryId = 1, scheduledDate = day, startTime = LocalTime.of(15, 0), durationMinutes = 60, isCompleted = true),
                occurrenceDate = day,
                startTime = LocalTime.of(15, 0),
                durationMinutes = 60,
                isCompleted = true,
                isRecurringInstance = false
            )
        )
        val ext = listOf(
            ExternalCalendarEvent(
                eventId = 10,
                calendarId = 1,
                title = "Lunch",
                startDateTime = LocalDateTime.of(day, LocalTime.of(10, 0)), // overlaps CS
                endDateTime = LocalDateTime.of(day, LocalTime.of(12, 0)),
                isAllDay = false,
                colorArgb = 0xFF888888
            )
        )

        val windows = FreeSlotCalculator.computeFreeWindows(
            startDate = day,
            daysCount = 1,
            instances = peekly,
            externalEvents = ext,
            dayStart = LocalTime.of(8, 0),
            dayEnd = LocalTime.of(18, 0),
            minSlotMinutes = 30
        )

        assertEquals(2, windows.size)
        assertEquals(LocalTime.of(8, 0), windows[0].startTime)
        assertEquals(LocalTime.of(9, 0), windows[0].endTime)
        assertEquals(LocalTime.of(12, 0), windows[1].startTime)
        assertEquals(LocalTime.of(18, 0), windows[1].endTime)

        val formatted = FreeSlotCalculator.formatForPrompt(windows)
        assertTrue(formatted.contains("08:00-09:00"))
        assertTrue(formatted.contains("12:00-18:00"))
    }
}
