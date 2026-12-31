package com.peekly.app.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.peekly.app.R
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.model.PlanItemType
import com.peekly.app.domain.repository.PlanRepository
import com.peekly.app.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var planRepository: PlanRepository

    @Inject
    lateinit var alarmScheduler: AlarmScheduler

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val manager = NotificationManagerCompat.from(context)
                when (action) {
                    ACTION_DISMISS_NOTIFICATION -> {
                        val notifId = intent.getIntExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, -1)
                        if (notifId > 0) manager.cancel(notifId)
                    }
                    ACTION_MOVE_UNFINISHED_TO_TOMORROW -> {
                        val today = LocalDate.now()
                        val tomorrow = today.plusDays(1)
                        val movable = planRepository.observeSchedule(today, today).first()
                            .filter {
                                !it.isCompleted &&
                                    !it.isRecurringInstance &&
                                    it.item.type == PlanItemType.TASK
                            }
                        movable.forEach { inst ->
                            planRepository.rescheduleItem(
                                id = inst.item.id,
                                date = tomorrow,
                                startTime = inst.startTime,
                                durationMinutes = inst.durationMinutes
                            )
                        }
                        manager.cancel(DailyBriefingWorker.NOTIFICATION_ID_EVENING)
                        widgetUpdater.updateAll()
                    }
                    ACTION_MARK_DONE -> {
                        val itemId = intent.getLongExtra(ReminderReceiver.EXTRA_ITEM_ID, -1L)
                        if (itemId <= 0L) return@launch
                        val isRecurring = intent.getBooleanExtra(ReminderReceiver.EXTRA_IS_RECURRING, false)
                        val dateIso = intent.getStringExtra(ReminderReceiver.EXTRA_OCCURRENCE_DATE)
                        if (isRecurring && dateIso != null) {
                            planRepository.setOccurrenceCompleted(
                                masterItemId = itemId,
                                originalDate = LocalDate.parse(dateIso),
                                completed = true
                            )
                        } else {
                            planRepository.setItemCompleted(itemId, true)
                        }
                        val notifId = intent.getIntExtra(
                            ReminderReceiver.EXTRA_NOTIFICATION_ID,
                            ReminderReceiver.notificationIdFor(itemId)
                        )
                        manager.cancel(notifId)
                        manager.cancel(ReminderReceiver.notificationIdFor(itemId))
                        widgetUpdater.updateAll()
                        alarmScheduler.scheduleLiveFocusSync(userPreferencesRepository.preferences.first())
                    }
                    ACTION_SNOOZE_15M -> {
                        val itemId = intent.getLongExtra(ReminderReceiver.EXTRA_ITEM_ID, -1L)
                        if (itemId <= 0L) return@launch
                        val title = intent.getStringExtra(ReminderReceiver.EXTRA_TITLE).orEmpty()
                        val dateIso = intent.getStringExtra(ReminderReceiver.EXTRA_OCCURRENCE_DATE)
                        val isRecurring = intent.getBooleanExtra(ReminderReceiver.EXTRA_IS_RECURRING, false)
                        alarmScheduler.scheduleSnooze(
                            itemId = itemId,
                            title = title,
                            occurrenceDateIso = dateIso,
                            isRecurring = isRecurring,
                            delayMinutes = 15L
                        )
                        manager.cancel(ReminderReceiver.notificationIdFor(itemId))
                    }
                    ACTION_PUSH_30M -> {
                        val itemId = intent.getLongExtra(ReminderReceiver.EXTRA_ITEM_ID, -1L)
                        if (itemId <= 0L) return@launch
                        val item = planRepository.observeById(itemId).first()
                        val start = item?.startTime
                        if (item != null && start != null && item.recurrenceRule == null) {
                            val shifted = start.plusMinutes(30).let {
                                if (it.isBefore(start) || it.isAfter(MAX_PUSH_TIME)) MAX_PUSH_TIME else it
                            }
                            planRepository.rescheduleItem(
                                id = item.id,
                                date = item.scheduledDate,
                                startTime = shifted,
                                durationMinutes = item.durationMinutes
                            )
                            widgetUpdater.updateAll()
                            alarmScheduler.syncUpcomingReminders()
                        }
                        val notifId = intent.getIntExtra(
                            ReminderReceiver.EXTRA_NOTIFICATION_ID,
                            ReminderReceiver.notificationIdFor(itemId)
                        )
                        manager.cancel(notifId)
                    }
                    ACTION_EXTEND_15M -> {
                        val itemId = intent.getLongExtra(ReminderReceiver.EXTRA_ITEM_ID, -1L)
                        if (itemId <= 0L) return@launch
                        val item = planRepository.observeById(itemId).first()
                        if (item != null) {
                            val fallback = intent.getIntExtra(ReminderReceiver.EXTRA_DURATION_MINUTES, 60)
                            val updatedDuration = ((item.durationMinutes ?: fallback) + 15).coerceAtMost(480)
                            planRepository.rescheduleItem(
                                id = item.id,
                                date = item.scheduledDate,
                                startTime = item.startTime,
                                durationMinutes = updatedDuration
                            )
                            widgetUpdater.updateAll()
                            alarmScheduler.scheduleLiveFocusSync(userPreferencesRepository.preferences.first())
                        }
                    }
                    ACTION_SLOT_BACKLOG_ITEM -> {
                        val itemId = intent.getLongExtra(ReminderReceiver.EXTRA_ITEM_ID, -1L)
                        val slotDateIso = intent.getStringExtra(EXTRA_SLOT_DATE) ?: return@launch
                        val slotTimeIso = intent.getStringExtra(EXTRA_SLOT_TIME) ?: return@launch
                        val title = intent.getStringExtra(ReminderReceiver.EXTRA_TITLE).orEmpty()
                        if (itemId <= 0L) return@launch

                        planRepository.rescheduleItem(
                            id = itemId,
                            date = LocalDate.parse(slotDateIso),
                            startTime = LocalTime.parse(slotTimeIso),
                            durationMinutes = 60
                        )
                        manager.cancel(OpenGapWorker.NOTIFICATION_ID_OPEN_GAP)
                        widgetUpdater.updateAll()
                        alarmScheduler.syncUpcomingReminders()
                        postSlotConfirmation(context, manager, itemId, title, slotTimeIso)
                    }
                    ACTION_UNDO_SLOT -> {
                        val itemId = intent.getLongExtra(ReminderReceiver.EXTRA_ITEM_ID, -1L)
                        if (itemId <= 0L) return@launch
                        planRepository.rescheduleItem(
                            id = itemId,
                            date = null,
                            startTime = null,
                            durationMinutes = null
                        )
                        manager.cancel(OpenGapWorker.NOTIFICATION_ID_SLOT_CONFIRM)
                        widgetUpdater.updateAll()
                        alarmScheduler.syncUpcomingReminders()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postSlotConfirmation(
        context: Context,
        manager: NotificationManagerCompat,
        itemId: Long,
        title: String,
        slotTime: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val undoIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_UNDO_SLOT
            putExtra(ReminderReceiver.EXTRA_ITEM_ID, itemId)
        }
        val undoPending = PendingIntent.getBroadcast(
            context,
            OpenGapWorker.NOTIFICATION_ID_SLOT_CONFIRM + 10,
            undoIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val confirm = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_SUGGESTIONS)
            .setSmallIcon(R.drawable.ic_stat_peekly)
            .setColor(0xFF1E7F43.toInt())
            .setContentTitle("Slotted for $slotTime \u00B7 $title")
            .setContentText("Added to Today")
            .setAutoCancel(true)
            .setSilent(true)
            .addAction(0, "Undo", undoPending)
            .build()

        manager.notify(OpenGapWorker.NOTIFICATION_ID_SLOT_CONFIRM, confirm)
    }

    companion object {
        const val ACTION_MARK_DONE = "com.peekly.app.action.MARK_DONE"
        const val ACTION_SNOOZE_15M = "com.peekly.app.action.SNOOZE_15M"
        const val ACTION_PUSH_30M = "com.peekly.app.action.PUSH_30M"
        const val ACTION_EXTEND_15M = "com.peekly.app.action.EXTEND_15M"
        const val ACTION_MOVE_UNFINISHED_TO_TOMORROW = "com.peekly.app.action.MOVE_UNFINISHED_TO_TOMORROW"
        const val ACTION_SLOT_BACKLOG_ITEM = "com.peekly.app.action.SLOT_BACKLOG_ITEM"
        const val ACTION_UNDO_SLOT = "com.peekly.app.action.UNDO_SLOT"
        const val ACTION_DISMISS_NOTIFICATION = "com.peekly.app.action.DISMISS_NOTIFICATION"

        const val EXTRA_SLOT_DATE = "extra_slot_date"
        const val EXTRA_SLOT_TIME = "extra_slot_time"

        private val MAX_PUSH_TIME: LocalTime = LocalTime.of(23, 30)
    }
}
