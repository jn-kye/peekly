package com.peekly.app.domain

import com.peekly.app.domain.model.ItemOccurrence
import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.Priority
import com.peekly.app.domain.model.RecurrenceFrequency
import com.peekly.app.domain.model.RecurrenceRule
import com.peekly.app.domain.recurrence.RecurrenceProjector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class RecurrenceProjectorTest {

    private val projector = RecurrenceProjector()

    private fun task(
        id: Long,
        title: String = "Task $id",
        date: LocalDate?,
        startTime: LocalTime? = null,
        durationMinutes: Int? = null,
        priority: Priority = Priority.MEDIUM,
        isCompleted: Boolean = false,
        rule: RecurrenceRule? = null
    ) = PlanItem(
        id = id,
        title = title,
        categoryId = 1L,
        priority = priority,
        scheduledDate = date,
        startTime = startTime,
        durationMinutes = durationMinutes,
        isCompleted = isCompleted,
        recurrenceRule = rule
    )

    @Test
    fun `non-recurring items filter strictly to requested range`() {
        val start = LocalDate.of(2026, 12, 26)
        val end = LocalDate.of(2026, 12, 28)

        val items = listOf(
            task(1, date = start.minusDays(1)),
            task(2, date = start),
            task(3, date = end),
            task(4, date = end.plusDays(1)),
            task(5, date = null) // backlog
        )

        val result = projector.project(items, emptyList(), start, end)
        assertEquals(listOf(2L, 3L), result.map { it.item.id })
        assertTrue(result.none { it.isRecurringInstance })
    }

    @Test
    fun `daily recurrence respects endDate cutoff`() {
        val start = LocalDate.of(2026, 12, 26)
        val item = task(
            id = 10,
            date = start,
            rule = RecurrenceRule(
                frequency = RecurrenceFrequency.DAILY,
                endDateIso = "2026-12-28"
            )
        )

        val result = projector.project(
            items = listOf(item),
            overrides = emptyList(),
            startDate = start,
            endDate = LocalDate.of(2026, 12, 31)
        )

        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 26),
                LocalDate.of(2026, 12, 27),
                LocalDate.of(2026, 12, 28)
            ),
            result.map { it.occurrenceDate }
        )
        assertTrue(result.all { it.isRecurringInstance })
    }

    @Test
    fun `days of week recurrence projects matching weekdays only`() {
        // 2026-12-21 is Monday
        val monday = LocalDate.of(2026, 12, 21)
        val item = task(
            id = 11,
            date = monday,
            rule = RecurrenceRule(
                frequency = RecurrenceFrequency.DAYS_OF_WEEK,
                daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
            )
        )

        val result = projector.project(
            items = listOf(item),
            overrides = emptyList(),
            startDate = monday,
            endDate = monday.plusDays(6)
        )

        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 21),
                LocalDate.of(2026, 12, 23),
                LocalDate.of(2026, 12, 25)
            ),
            result.map { it.occurrenceDate }
        )
    }

    @Test
    fun `weekly and biweekly recurrence project accurately`() {
        val anchor = LocalDate.of(2026, 12, 1)
        val weekly = task(
            id = 12,
            date = anchor,
            rule = RecurrenceRule(frequency = RecurrenceFrequency.WEEKLY)
        )
        val biweekly = task(
            id = 13,
            date = anchor,
            rule = RecurrenceRule(frequency = RecurrenceFrequency.BIWEEKLY)
        )

        val result = projector.project(
            items = listOf(weekly, biweekly),
            overrides = emptyList(),
            startDate = anchor,
            endDate = LocalDate.of(2026, 12, 29)
        )

        val weeklyDates = result.filter { it.item.id == 12L }.map { it.occurrenceDate }
        val biweeklyDates = result.filter { it.item.id == 13L }.map { it.occurrenceDate }

        assertEquals(5, weeklyDates.size)
        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2026, 12, 29)
            ),
            biweeklyDates
        )
    }

    @Test
    fun `monthly recurrence clamps end-of-month dates for shorter months`() {
        val anchor = LocalDate.of(2027, 1, 31)
        val monthly = task(
            id = 14,
            date = anchor,
            rule = RecurrenceRule(frequency = RecurrenceFrequency.MONTHLY)
        )

        val result = projector.project(
            items = listOf(monthly),
            overrides = emptyList(),
            startDate = LocalDate.of(2027, 1, 1),
            endDate = LocalDate.of(2027, 4, 30)
        )

        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 31),
                LocalDate.of(2027, 2, 28),
                LocalDate.of(2027, 3, 31),
                LocalDate.of(2027, 4, 30)
            ),
            result.map { it.occurrenceDate }
        )
    }

    @Test
    fun `occurrence overrides handle skip completion reschedule and moved-in dates`() {
        val start = LocalDate.of(2026, 12, 26)
        val end = LocalDate.of(2026, 12, 29)
        val daily = task(
            id = 20,
            date = LocalDate.of(2026, 12, 20),
            startTime = LocalTime.of(9, 0),
            durationMinutes = 60,
            rule = RecurrenceRule(frequency = RecurrenceFrequency.DAILY)
        )

        val overrides = listOf(
            // Skip Dec 26
            ItemOccurrence(
                masterItemId = 20,
                originalDate = LocalDate.of(2026, 12, 26),
                isSkipped = true
            ),
            // Complete Dec 27 with custom time & duration
            ItemOccurrence(
                masterItemId = 20,
                originalDate = LocalDate.of(2026, 12, 27),
                overrideStartTime = LocalTime.of(11, 30),
                overrideDurationMinutes = 90,
                isCompleted = true
            ),
            // Move Dec 25 (outside range) into Dec 28
            ItemOccurrence(
                masterItemId = 20,
                originalDate = LocalDate.of(2026, 12, 25),
                overrideDate = LocalDate.of(2026, 12, 28),
                overrideStartTime = LocalTime.of(15, 0)
            ),
            // Move Dec 29 outside range (Jan 2)
            ItemOccurrence(
                masterItemId = 20,
                originalDate = LocalDate.of(2026, 12, 29),
                overrideDate = LocalDate.of(2027, 1, 2)
            )
        )

        val result = projector.project(listOf(daily), overrides, start, end)

        assertEquals(3, result.size)

        val dec27 = result[0]
        assertEquals(LocalDate.of(2026, 12, 27), dec27.occurrenceDate)
        assertEquals(LocalTime.of(11, 30), dec27.startTime)
        assertEquals(90, dec27.durationMinutes)
        assertTrue(dec27.isCompleted)

        val dec28Original = result[1]
        assertEquals(LocalDate.of(2026, 12, 28), dec28Original.occurrenceDate)
        assertEquals(LocalTime.of(9, 0), dec28Original.startTime)
        assertFalse(dec28Original.isCompleted)

        val dec28Moved = result[2]
        assertEquals(LocalDate.of(2026, 12, 28), dec28Moved.occurrenceDate)
        assertEquals(LocalTime.of(15, 0), dec28Moved.startTime)
    }

    @Test
    fun `results sort deterministically by date time priority and id`() {
        val day = LocalDate.of(2026, 12, 26)
        val items = listOf(
            task(1, date = day, startTime = null, priority = Priority.LOW),
            task(2, date = day, startTime = null, priority = Priority.URGENT),
            task(3, date = day, startTime = LocalTime.of(14, 0), priority = Priority.LOW),
            task(4, date = day, startTime = LocalTime.of(9, 0), priority = Priority.HIGH),
            task(5, date = day, startTime = LocalTime.of(9, 0), priority = Priority.MEDIUM)
        )

        val result = projector.project(items, emptyList(), day, day)
        assertEquals(listOf(4L, 5L, 3L, 2L, 1L), result.map { it.item.id })
    }
}
