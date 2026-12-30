package com.peekly.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.peekly.app.domain.repository.PlanRepository
import com.peekly.app.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var planRepository: PlanRepository

    @Inject
    lateinit var alarmScheduler: AlarmScheduler

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    override fun onReceive(context: Context, intent: Intent) {
        val itemId = intent.getLongExtra(ReminderReceiver.EXTRA_ITEM_ID, -1L)
        if (itemId <= 0L) return

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                when (intent.action) {
                    ACTION_MARK_DONE -> {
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
                        widgetUpdater.updateAll()
                    }
                    ACTION_SNOOZE_15M -> {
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
                    }
                }
                NotificationManagerCompat.from(context)
                    .cancel(ReminderReceiver.notificationIdFor(itemId))
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_DONE = "com.peekly.app.action.MARK_DONE"
        const val ACTION_SNOOZE_15M = "com.peekly.app.action.SNOOZE_15M"
    }
}
