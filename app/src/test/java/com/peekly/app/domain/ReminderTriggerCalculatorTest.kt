package com.peekly.app.domain

import com.peekly.app.domain.model.PlanItem
import com.peekly.app.domain.model.ScheduledInstance
import com.peekly.app.domain.notifications.ReminderTriggerCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ReminderTriggerCalculatorTest {

    private val today = LocalDate.of(2026, 12, 26)
    private val now = LocalDateTime.of(today, LocalTime.of(8, 0))

    private fun instance(
        id: Long,
        startTime: LocalTime? = null,
        deadline: LocalDateTime? = null,
        reminderOffset: Int? = null,
        completed: Boolean = false
    ) = ScheduledInstance(
        item = PlanItem(
            id = id,
            title = "Item $id",
            categoryId = 1L,
            scheduledDate = today,
            startTime = startTime,
            deadline = deadline,
            reminderOffsetMinutes = reminderOffset,
            isCompleted = completed
        ),
        occurrenceDate = today,
        startTime = startTime,
        durationMinutes = if (startTime != null) 60 else null,
        isCompleted = completed,
        isRecurringInstance = false
    )

    @Test
    fun `applies default offset skips completed and filters past triggers`() {
        val items = listOf(
            instance(1, startTime = LocalTime.of(8, 5)), // trigger 07:55 -> past
            instance(2, startTime = LocalTime.of(9, 0)), // trigger 08:50 -> kept
            instance(3, startTime = LocalTime.of(10, 0), completed = true), // completed -> skip
            instance(4, startTime = LocalTime.of(11, 0), reminderOffset = 30), // trigger 10:30 -> kept
            instance(5, startTime = LocalTime.of(12, 0), reminderOffset = 0) // disabled -> skip
        )

        val result = ReminderTriggerCalculator.computeUpcomingReminders(
            instances = items,
            defaultOffsetMinutes = 10,
            now = now
        )

        assertEquals(listOf(2L, 4L), result.map { it.itemId })
        assertEquals(LocalDateTime.of(today, LocalTime.of(8, 50)), result[0].triggerAt)
        assertEquals("09:00", result[0].eventTimeLabel)
        assertEquals(LocalDateTime.of(today, LocalTime.of(10, 30)), result[1].triggerAt)
    }

    @Test
    fun `uses deadline when task has no start time`() {
        val dl = LocalDateTime.of(today, LocalTime.of(17, 0))
        val result = ReminderTriggerCalculator.computeUpcomingReminders(
            instances = listOf(instance(7, startTime = null, deadline = dl)),
            defaultOffsetMinutes = 15,
            now = now
        )
        assertEquals(1, result.size)
        assertEquals(LocalDateTime.of(today, LocalTime.of(16, 45)), result[0].triggerAt)
        assertTrue(result[0].eventTimeLabel.startsWith("Due"))
    }

    @Test
    fun `nextDailyTriggerDelayMillis rolls over to tomorrow when time passed`() {
        val sameDay = ReminderTriggerCalculator.nextDailyTriggerDelayMillis(
            targetHour = 9,
            targetMinute = 30,
            now = now
        )
        assertEquals(90 * 60 * 1_000L, sameDay)

        val nextDay = ReminderTriggerCalculator.nextDailyTriggerDelayMillis(
            targetHour = 7,
            targetMinute = 0,
            now = now
        )
        assertEquals(23 * 60 * 60 * 1_000L, nextDay)
    }

    @Test
    fun `millisUntilNextMidnightBuffer hits 00 02 next day`() {
        val delay = ReminderTriggerCalculator.millisUntilNextMidnightBuffer(
            now = LocalDateTime.of(today, LocalTime.of(23, 50)),
            minuteOffset = 2
        )
        assertEquals(12 * 60 * 1_000L, delay)
    }

    @Test
    fun `findActiveBlock returns exact elapsed and remaining minutes`() {
        val items = listOf(
            instance(10, startTime = LocalTime.of(9, 0)),
            instance(11, startTime = LocalTime.of(14, 0))
        )
        val active = ReminderTriggerCalculator.findActiveBlock(
            instances = items,
            today = today,
            now = LocalTime.of(9, 25)
        )
        assertEquals(10L, active?.instance?.item?.id)
        assertEquals(LocalTime.of(10, 0), active?.endTime)
        assertEquals(60, active?.totalMinutes)
        assertEquals(25, active?.elapsedMinutes)
        assertEquals(35, active?.remainingMinutes)
    }

    @Test
    fun `findActiveBlock returns null when completed or outside window`() {
        val items = listOf(
            instance(10, startTime = LocalTime.of(9, 0), completed = true),
            instance(11, startTime = LocalTime.of(14, 0))
        )
        val active = ReminderTriggerCalculator.findActiveBlock(
            instances = items,
            today = today,
            now = LocalTime.of(9, 25)
        )
        assertEquals(null, active)
    }
}
