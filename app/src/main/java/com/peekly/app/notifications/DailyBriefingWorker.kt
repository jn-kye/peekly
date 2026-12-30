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
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.repository.PlanRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.LocalDate

@HiltWorker
class DailyBriefingWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val planRepository: PlanRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val alarmScheduler: AlarmScheduler
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val isMorning = inputData.getBoolean(KEY_IS_MORNING, true)
        val prefs = userPreferencesRepository.preferences.first()

        // Re-schedule next day's briefing immediately
        alarmScheduler.scheduleDailyBriefings(prefs)

        if (isMorning && !prefs.morningBriefingEnabled) return Result.success()
        if (!isMorning && !prefs.eveningReviewEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val today = LocalDate.now()
        val (title, body, notificationId) = if (isMorning) {
            val todayItems = planRepository.observeSchedule(today, today).first()
                .filter { !it.isCompleted }
            val carryOverCount = planRepository.observeCarryOver(today).first().size
            val summary = buildString {
                append("${todayItems.size} planned")
                if (carryOverCount > 0) append(" · $carryOverCount carry-over")
            }
            Triple("Today at a glance", summary, 901)
        } else {
            val tomorrow = today.plusDays(1)
            val tomorrowCount = planRepository.observeSchedule(tomorrow, tomorrow).first().size
            val leftToday = planRepository.observeSchedule(today, today).first()
                .count { !it.isCompleted }
            val summary = buildString {
                append("Tomorrow: $tomorrowCount planned")
                if (leftToday > 0) append(" · $leftToday left today")
            }
            Triple("Evening check-in", summary, 902)
        }

        NotificationChannels.createChannels(applicationContext)
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPending = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_BRIEFINGS)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
        return Result.success()
    }

    companion object {
        const val KEY_IS_MORNING = "key_is_morning"
    }
}
