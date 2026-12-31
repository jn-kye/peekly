package com.peekly.app.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.peekly.app.MainActivity
import com.peekly.app.R
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.notifications.ReminderTriggerCalculator
import com.peekly.app.domain.repository.CategoryRepository
import com.peekly.app.domain.repository.PlanRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@HiltWorker
class LiveFocusWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val planRepository: PlanRepository,
    private val categoryRepository: CategoryRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val alarmScheduler: AlarmScheduler
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val manager = NotificationManagerCompat.from(applicationContext)
        val prefs = userPreferencesRepository.preferences.first()
        if (!prefs.liveFocusNotificationEnabled) {
            manager.cancel(NOTIFICATION_ID_LIVE_FOCUS)
            return Result.success()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val today = LocalDate.now()
        val now = LocalTime.now()
        val todaySchedule = planRepository.observeSchedule(today, today).first()
        val active = ReminderTriggerCalculator.findActiveBlock(todaySchedule, today, now)

        if (active == null) {
            manager.cancel(NOTIFICATION_ID_LIVE_FOCUS)
            val nextStart = todaySchedule
                .filter { !it.isCompleted && it.startTime != null && it.startTime.isAfter(now) }
                .minByOrNull { it.startTime!! }
                ?.startTime
            if (nextStart != null) {
                val minsUntil = Duration.between(now, nextStart).toMinutes().coerceAtLeast(1L)
                alarmScheduler.scheduleLiveFocusDelay(minsUntil)
            }
            return Result.success()
        }

        NotificationChannels.createChannels(applicationContext)
        val catColor = categoryRepository.observeAll().first()
            .firstOrNull { it.id == active.instance.item.categoryId }
            ?.colorArgb?.toInt()
            ?: DEFAULT_ACCENT_COLOR

        val itemId = active.instance.item.id
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_ITEM_ID, itemId)
        }
        val contentPending = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID_LIVE_FOCUS,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(applicationContext, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_MARK_DONE
            putExtra(ReminderReceiver.EXTRA_ITEM_ID, itemId)
            putExtra(ReminderReceiver.EXTRA_OCCURRENCE_DATE, active.instance.occurrenceDate.toString())
            putExtra(ReminderReceiver.EXTRA_IS_RECURRING, active.instance.isRecurringInstance)
            putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, NOTIFICATION_ID_LIVE_FOCUS)
        }
        val donePending = PendingIntent.getBroadcast(
            applicationContext,
            NOTIFICATION_ID_LIVE_FOCUS + 10,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val extendIntent = Intent(applicationContext, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_EXTEND_15M
            putExtra(ReminderReceiver.EXTRA_ITEM_ID, itemId)
            putExtra(ReminderReceiver.EXTRA_DURATION_MINUTES, active.totalMinutes)
        }
        val extendPending = PendingIntent.getBroadcast(
            applicationContext,
            NOTIFICATION_ID_LIVE_FOCUS + 20,
            extendIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_LIVE_FOCUS)
            .setSmallIcon(R.drawable.ic_stat_peekly)
            .setColor(catColor)
            .setContentTitle("Now \u00B7 ${active.instance.item.title}")
            .setContentText("${active.remainingMinutes} min left \u00B7 ends at ${active.endTime.format(timeFmt)}")
            .setProgress(active.totalMinutes, active.elapsedMinutes, false)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPending)
            .addAction(0, "Mark Done", donePending)
            .addAction(0, "+15m", extendPending)
            .build()

        manager.notify(NOTIFICATION_ID_LIVE_FOCUS, notification)
        alarmScheduler.scheduleLiveFocusDelay(5L)
        return Result.success()
    }

    companion object {
        const val NOTIFICATION_ID_LIVE_FOCUS = 903
        private const val DEFAULT_ACCENT_COLOR = 0xFF1464DC.toInt()
    }
}
