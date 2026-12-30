package com.peekly.app.domain.notifications

import com.peekly.app.domain.model.ScheduledInstance
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class PlannedReminder(
    val itemId: Long,
    val title: String,
    val occurrenceDate: LocalDate,
    val isRecurring: Boolean,
    val eventTimeLabel: String,
    val triggerAt: LocalDateTime
)

object ReminderTriggerCalculator {

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun computeUpcomingReminders(
        instances: List<ScheduledInstance>,
        defaultOffsetMinutes: Int,
        now: LocalDateTime
    ): List<PlannedReminder> {
        val result = mutableListOf<PlannedReminder>()

        for (instance in instances) {
            if (instance.isCompleted) continue
            val offset = instance.item.reminderOffsetMinutes ?: defaultOffsetMinutes
            if (offset <= 0) continue

            val (eventDateTime, label) = when {
                instance.startTime != null -> {
                    val dt = LocalDateTime.of(instance.occurrenceDate, instance.startTime)
                    dt to instance.startTime.format(timeFormatter)
                }
                instance.item.deadline != null -> {
                    val dl = instance.item.deadline
                    dl to "Due ${dl.toLocalTime().format(timeFormatter)}"
                }
                else -> continue
            }

            val triggerAt = eventDateTime.minusMinutes(offset.toLong())
            if (triggerAt.isAfter(now)) {
                result.add(
                    PlannedReminder(
                        itemId = instance.item.id,
                        title = instance.item.title,
                        occurrenceDate = instance.occurrenceDate,
                        isRecurring = instance.isRecurringInstance,
                        eventTimeLabel = label,
                        triggerAt = triggerAt
                    )
                )
            }
        }

        return result.sortedWith(
            compareBy<PlannedReminder> { it.triggerAt }
                .thenBy { it.itemId }
        )
    }

    fun nextDailyTriggerDelayMillis(
        targetHour: Int,
        targetMinute: Int,
        now: LocalDateTime
    ): Long {
        val todayTarget = LocalDateTime.of(now.toLocalDate(), LocalTime.of(targetHour, targetMinute))
        val target = if (todayTarget.isAfter(now)) todayTarget else todayTarget.plusDays(1)
        return Duration.between(now, target).toMillis().coerceAtLeast(1_000L)
    }

    fun millisUntilNextMidnightBuffer(
        now: LocalDateTime,
        minuteOffset: Int = 2
    ): Long {
        val nextMidnight = LocalDateTime.of(
            now.toLocalDate().plusDays(1),
            LocalTime.of(0, minuteOffset.coerceIn(0, 59))
        )
        return Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L)
    }
}
