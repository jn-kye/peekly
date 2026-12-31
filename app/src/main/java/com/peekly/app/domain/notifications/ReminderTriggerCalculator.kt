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
    val triggerAt: LocalDateTime,
    val offsetMinutes: Int = 0,
    val durationMinutes: Int? = null,
    val categoryId: Long = 1L
)

data class ActiveBlockProgress(
    val instance: ScheduledInstance,
    val endTime: LocalTime,
    val totalMinutes: Int,
    val elapsedMinutes: Int,
    val remainingMinutes: Int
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
                        triggerAt = triggerAt,
                        offsetMinutes = offset,
                        durationMinutes = instance.durationMinutes,
                        categoryId = instance.item.categoryId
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

    fun findActiveBlock(
        instances: List<ScheduledInstance>,
        today: LocalDate,
        now: LocalTime
    ): ActiveBlockProgress? {
        val active = instances
            .asSequence()
            .filter { it.occurrenceDate == today && !it.isCompleted && it.startTime != null }
            .sortedBy { it.startTime }
            .firstOrNull { inst ->
                val start = inst.startTime!!
                val duration = (inst.durationMinutes ?: 60).coerceAtLeast(15)
                val end = safeEndTime(start, duration)
                !now.isBefore(start) && now.isBefore(end)
            } ?: return null

        val start = active.startTime!!
        val rawDuration = (active.durationMinutes ?: 60).coerceAtLeast(15)
        val end = safeEndTime(start, rawDuration)
        val total = Duration.between(start, end).toMinutes().toInt().coerceAtLeast(1)
        val elapsed = Duration.between(start, now).toMinutes().toInt().coerceIn(0, total)
        val remaining = (total - elapsed).coerceAtLeast(1)
        return ActiveBlockProgress(
            instance = active,
            endTime = end,
            totalMinutes = total,
            elapsedMinutes = elapsed,
            remainingMinutes = remaining
        )
    }

    private fun safeEndTime(start: LocalTime, durationMinutes: Int): LocalTime {
        val candidate = start.plusMinutes(durationMinutes.toLong())
        return if (!candidate.isAfter(start)) LocalTime.of(23, 59) else candidate
    }
}
