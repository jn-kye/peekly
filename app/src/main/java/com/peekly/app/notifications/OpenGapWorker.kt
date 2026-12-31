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
import com.peekly.app.domain.repository.PlanRepository
import com.peekly.app.domain.voice.FreeSlotCalculator
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@HiltWorker
class OpenGapWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val planRepository: PlanRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val alarmScheduler: AlarmScheduler
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = userPreferencesRepository.preferences.first()
        alarmScheduler.scheduleOpenGapCheck(prefs)

        if (!prefs.openGapSuggestionsEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val now = LocalTime.now()
        val startCandidate = roundUpToNextQuarter(now)
        if (!startCandidate.isBefore(LocalTime.of(20, 0))) return Result.success()

        val today = LocalDate.now()
        val topBacklog = planRepository.observeBacklog().first().firstOrNull()
            ?: return Result.success()
        val todaySchedule = planRepository.observeSchedule(today, today).first()

        val freeWindow = FreeSlotCalculator.computeFreeWindows(
            startDate = today,
            daysCount = 1,
            instances = todaySchedule,
            externalEvents = emptyList(),
            dayStart = startCandidate,
            dayEnd = LocalTime.of(21, 0),
            minSlotMinutes = 60
        ).firstOrNull() ?: return Result.success()

        NotificationChannels.createChannels(applicationContext)
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
        val slotLabel = freeWindow.startTime.format(timeFmt)

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_ITEM_ID, topBacklog.id)
        }
        val contentPending = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID_OPEN_GAP,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val slotIntent = Intent(applicationContext, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_SLOT_BACKLOG_ITEM
            putExtra(ReminderReceiver.EXTRA_ITEM_ID, topBacklog.id)
            putExtra(ReminderReceiver.EXTRA_TITLE, topBacklog.title)
            putExtra(NotificationActionReceiver.EXTRA_SLOT_DATE, today.toString())
            putExtra(NotificationActionReceiver.EXTRA_SLOT_TIME, slotLabel)
        }
        val slotPending = PendingIntent.getBroadcast(
            applicationContext,
            NOTIFICATION_ID_OPEN_GAP + 10,
            slotIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(applicationContext, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DISMISS_NOTIFICATION
            putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, NOTIFICATION_ID_OPEN_GAP)
        }
        val dismissPending = PendingIntent.getBroadcast(
            applicationContext,
            NOTIFICATION_ID_OPEN_GAP + 20,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_SUGGESTIONS)
            .setSmallIcon(R.drawable.ic_stat_peekly)
            .setColor(ACCENT_COLOR)
            .setContentTitle("Free hour at $slotLabel")
            .setContentText("Slot \"${topBacklog.title}\" from your Backlog?")
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, "Slot at $slotLabel", slotPending)
            .addAction(0, "Not now", dismissPending)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID_OPEN_GAP, notification)
        return Result.success()
    }

    private fun roundUpToNextQuarter(time: LocalTime): LocalTime {
        val minute = time.minute
        val remainder = minute % 15
        val delta = if (remainder == 0) 15 else 15 - remainder
        val rounded = time.withSecond(0).withNano(0).plusMinutes(delta.toLong())
        return if (rounded.isBefore(time)) LocalTime.of(23, 59) else rounded
    }

    companion object {
        const val NOTIFICATION_ID_OPEN_GAP = 904
        const val NOTIFICATION_ID_SLOT_CONFIRM = 905
        private const val ACCENT_COLOR = 0xFF1464DC.toInt()
    }
}
