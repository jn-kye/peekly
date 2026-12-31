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
import com.peekly.app.domain.model.PlanItemType
import com.peekly.app.domain.repository.PlanRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter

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
        val isPreview = inputData.getBoolean(KEY_IS_PREVIEW, false)
        val prefs = userPreferencesRepository.preferences.first()

        if (!isPreview) {
            alarmScheduler.scheduleDailyBriefings(prefs)
            if (isMorning && !prefs.morningBriefingEnabled) return Result.success()
            if (!isMorning && !prefs.eveningReviewEnabled) return Result.success()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        NotificationChannels.createChannels(applicationContext)
        val name = prefs.userName.trim()
        val today = LocalDate.now()
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

        if (isMorning) {
            postMorningBriefing(name, today, timeFmt)
        } else {
            postEveningWindDown(name, today, timeFmt)
        }

        return Result.success()
    }

    private suspend fun postMorningBriefing(
        name: String,
        today: LocalDate,
        timeFmt: DateTimeFormatter
    ) {
        val pendingToday = planRepository.observeSchedule(today, today).first()
            .filter { !it.isCompleted }
            .sortedWith(compareBy({ it.startTime == null }, { it.startTime }))
        val carryOverCount = planRepository.observeCarryOver(today).first().size

        val count = pendingToday.size
        val countText = when (count) {
            0 -> "open day ahead"
            1 -> "1 block ahead"
            else -> "$count blocks ahead"
        }
        val title = if (name.isNotEmpty()) {
            "Morning, $name — $countText"
        } else {
            "Good morning — $countText"
        }

        val firstItem = pendingToday.firstOrNull()
        val collapsedText = if (firstItem != null) {
            val t = firstItem.startTime?.format(timeFmt)
            if (t != null) "First up $t · ${firstItem.item.title}" else firstItem.item.title
        } else {
            "Enjoy the open schedule today"
        }

        val inbox = NotificationCompat.InboxStyle().setBigContentTitle(title)
        if (pendingToday.isEmpty()) {
            inbox.addLine("No blocks scheduled yet today")
        } else {
            pendingToday.take(4).forEach { inst ->
                val timeLabel = inst.startTime?.format(timeFmt) ?: "Anytime"
                inbox.addLine("$timeLabel  ${inst.item.title}")
            }
            if (pendingToday.size > 4) {
                inbox.addLine("+${pendingToday.size - 4} more planned")
            }
        }
        inbox.setSummaryText(
            if (carryOverCount > 0) "$carryOverCount carried over from yesterday" else "Clear skies today"
        )

        val openPending = mainActivityPendingIntent(NOTIFICATION_ID_MORNING, quickAdd = false)
        val quickAddPending = mainActivityPendingIntent(NOTIFICATION_ID_MORNING + 10, quickAdd = true)

        val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_BRIEFINGS)
            .setSmallIcon(R.drawable.ic_stat_peekly)
            .setColor(MORNING_ACCENT_COLOR)
            .setContentTitle(title)
            .setContentText(collapsedText)
            .setStyle(inbox)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "Open Today", openPending)
            .addAction(0, "Quick Add", quickAddPending)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID_MORNING, notification)
    }

    private suspend fun postEveningWindDown(
        name: String,
        today: LocalDate,
        timeFmt: DateTimeFormatter
    ) {
        val todayAll = planRepository.observeSchedule(today, today).first()
        val doneCount = todayAll.count { it.isCompleted }
        val totalCount = todayAll.size
        val movableCount = todayAll.count {
            !it.isCompleted && !it.isRecurringInstance && it.item.type == PlanItemType.TASK
        }
        val leftCount = todayAll.count { !it.isCompleted }

        val tomorrow = today.plusDays(1)
        val tomorrowItems = planRepository.observeSchedule(tomorrow, tomorrow).first()
            .filter { !it.isCompleted }
            .sortedWith(compareBy({ it.startTime == null }, { it.startTime }))
        val firstTomorrowTime = tomorrowItems.firstOrNull { it.startTime != null }?.startTime?.format(timeFmt)

        val nameSuffix = if (name.isNotEmpty()) ", $name" else ""
        val title = if (totalCount > 0) {
            "$doneCount of $totalCount done today$nameSuffix"
        } else {
            "Evening wind-down$nameSuffix"
        }

        val body = buildString {
            when {
                tomorrowItems.isEmpty() -> append("Tomorrow is open")
                firstTomorrowTime != null -> append("Tomorrow starts at $firstTomorrowTime (${tomorrowItems.size} scheduled)")
                else -> append("Tomorrow: ${tomorrowItems.size} scheduled")
            }
            if (leftCount > 0) {
                val noun = if (leftCount == 1) "task" else "tasks"
                append(" · $leftCount $noun left over.")
            } else {
                append(".")
            }
        }

        val openPending = mainActivityPendingIntent(NOTIFICATION_ID_EVENING, quickAdd = false)
        val builder = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_BRIEFINGS)
            .setSmallIcon(R.drawable.ic_stat_peekly)
            .setColor(EVENING_ACCENT_COLOR)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openPending)

        if (movableCount > 0) {
            val moveIntent = Intent(applicationContext, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_MOVE_UNFINISHED_TO_TOMORROW
            }
            val movePending = PendingIntent.getBroadcast(
                applicationContext,
                NOTIFICATION_ID_EVENING + 20,
                moveIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Move to tomorrow", movePending)
        }
        builder.addAction(0, "Plan tomorrow", openPending)

        NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID_EVENING, builder.build())
    }

    private fun mainActivityPendingIntent(requestCode: Int, quickAdd: Boolean): PendingIntent {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (quickAdd) putExtra(MainActivity.EXTRA_OPEN_QUICK_ADD, true)
        }
        return PendingIntent.getActivity(
            applicationContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val KEY_IS_MORNING = "key_is_morning"
        const val KEY_IS_PREVIEW = "key_is_preview"
        const val NOTIFICATION_ID_MORNING = 901
        const val NOTIFICATION_ID_EVENING = 902
        private const val MORNING_ACCENT_COLOR = 0xFF1464DC.toInt()
        private const val EVENING_ACCENT_COLOR = 0xFF15386B.toInt()
    }
}
