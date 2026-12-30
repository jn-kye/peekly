package com.peekly.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.peekly.app.data.local.dao.ItemOccurrenceDao
import com.peekly.app.data.local.dao.PlanItemDao
import com.peekly.app.data.mapper.toDomain
import com.peekly.app.data.preferences.UserPreferences
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.notifications.PlannedReminder
import com.peekly.app.domain.notifications.ReminderTriggerCalculator
import com.peekly.app.domain.recurrence.RecurrenceProjector
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules exact alarms via [AlarmManager] (gracefully degrading when exact-alarm
 * access is revoked) and WorkManager daily briefings / midnight widget rollover.
 * Reads DAOs directly instead of PlanRepository to guarantee zero Hilt cycles.
 */
@Singleton
class AlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val planItemDao: PlanItemDao,
    private val itemOccurrenceDao: ItemOccurrenceDao,
    private val recurrenceProjector: RecurrenceProjector,
    private val userPreferencesRepository: UserPreferencesRepository
) {
    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    suspend fun syncUpcomingReminders() {
        val prefs = userPreferencesRepository.preferences.first()
        val today = LocalDate.now()
        val endDate = today.plusDays(2)

        val nonRecurring = planItemDao.observeNonRecurringInRange(today, endDate).first()
        val recurring = planItemDao.observeAllRecurring().first()
        val overrides = itemOccurrenceDao.observeInRange(today, endDate).first()

        val instances = recurrenceProjector.project(
            items = (nonRecurring + recurring).map { it.toDomain() },
            overrides = overrides.map { it.toDomain() },
            startDate = today,
            endDate = endDate
        )

        val reminders = ReminderTriggerCalculator.computeUpcomingReminders(
            instances = instances,
            defaultOffsetMinutes = prefs.defaultReminderOffsetMinutes,
            now = LocalDateTime.now()
        )

        reminders.take(MAX_SCHEDULED_ALARMS).forEach { scheduleReminder(it) }
    }

    fun scheduleReminder(reminder: PlannedReminder) {
        val triggerMillis = reminder.triggerAt
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_ITEM_ID, reminder.itemId)
            putExtra(ReminderReceiver.EXTRA_TITLE, reminder.title)
            putExtra(ReminderReceiver.EXTRA_TIME_LABEL, reminder.eventTimeLabel)
            putExtra(ReminderReceiver.EXTRA_OCCURRENCE_DATE, reminder.occurrenceDate.toString())
            putExtra(ReminderReceiver.EXTRA_IS_RECURRING, reminder.isRecurring)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeForItem(reminder.itemId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setExactOrFallback(triggerMillis, pendingIntent)
    }

    fun scheduleSnooze(
        itemId: Long,
        title: String,
        occurrenceDateIso: String?,
        isRecurring: Boolean,
        delayMinutes: Long = 15L
    ) {
        val triggerMillis = System.currentTimeMillis() + delayMinutes * 60_000L
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_ITEM_ID, itemId)
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_TIME_LABEL, "Snoozed")
            putExtra(ReminderReceiver.EXTRA_OCCURRENCE_DATE, occurrenceDateIso)
            putExtra(ReminderReceiver.EXTRA_IS_RECURRING, isRecurring)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeForItem(itemId) + 100_000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setExactOrFallback(triggerMillis, pendingIntent)
    }

    fun cancelReminder(itemId: Long) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeForItem(itemId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    suspend fun cancelAllAlarmsAndNotifications() {
        val existingItems = planItemDao.getAllOnce()
        val intent = Intent(context, ReminderReceiver::class.java)
        existingItems.forEach { item ->
            cancelReminder(item.id)
            val snoozeIntent = PendingIntent.getBroadcast(
                context,
                requestCodeForItem(item.id) + 100_000,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (snoozeIntent != null) {
                alarmManager.cancel(snoozeIntent)
                snoozeIntent.cancel()
            }
        }
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(WORK_MORNING_BRIEFING)
        wm.cancelUniqueWork(WORK_EVENING_REVIEW)
        NotificationManagerCompat.from(context).cancelAll()
    }

    fun scheduleDailyBriefings(prefs: UserPreferences) {
        val wm = WorkManager.getInstance(context)
        val now = LocalDateTime.now()

        if (prefs.morningBriefingEnabled) {
            val delayMs = ReminderTriggerCalculator.nextDailyTriggerDelayMillis(
                prefs.morningBriefingHour,
                prefs.morningBriefingMinute,
                now
            )
            val request = OneTimeWorkRequestBuilder<DailyBriefingWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    Data.Builder().putBoolean(DailyBriefingWorker.KEY_IS_MORNING, true).build()
                )
                .build()
            wm.enqueueUniqueWork(WORK_MORNING_BRIEFING, ExistingWorkPolicy.REPLACE, request)
        } else {
            wm.cancelUniqueWork(WORK_MORNING_BRIEFING)
        }

        if (prefs.eveningReviewEnabled) {
            val delayMs = ReminderTriggerCalculator.nextDailyTriggerDelayMillis(
                prefs.eveningReviewHour,
                prefs.eveningReviewMinute,
                now
            )
            val request = OneTimeWorkRequestBuilder<DailyBriefingWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    Data.Builder().putBoolean(DailyBriefingWorker.KEY_IS_MORNING, false).build()
                )
                .build()
            wm.enqueueUniqueWork(WORK_EVENING_REVIEW, ExistingWorkPolicy.REPLACE, request)
        } else {
            wm.cancelUniqueWork(WORK_EVENING_REVIEW)
        }
    }

    fun scheduleWidgetMidnightRefresh() {
        val delayMs = ReminderTriggerCalculator.millisUntilNextMidnightBuffer(LocalDateTime.now())
        val request = OneTimeWorkRequestBuilder<WidgetMidnightRefreshWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_MIDNIGHT_WIDGET_REFRESH,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun setExactOrFallback(triggerMillis: Long, pendingIntent: PendingIntent) {
        try {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
        }
    }

    private fun requestCodeForItem(itemId: Long): Int = (itemId and 0x7FFF).toInt()

    companion object {
        private const val MAX_SCHEDULED_ALARMS = 24
        const val WORK_MORNING_BRIEFING = "peekly_morning_briefing"
        const val WORK_EVENING_REVIEW = "peekly_evening_review"
        const val WORK_MIDNIGHT_WIDGET_REFRESH = "peekly_midnight_widget_refresh"
    }
}
