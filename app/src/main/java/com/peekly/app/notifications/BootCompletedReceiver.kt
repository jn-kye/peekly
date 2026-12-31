package com.peekly.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject
    lateinit var alarmScheduler: AlarmScheduler

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                NotificationChannels.createChannels(context)
                val prefs = userPreferencesRepository.preferences.first()
                alarmScheduler.syncUpcomingReminders()
                alarmScheduler.scheduleDailyBriefings(prefs)
                alarmScheduler.scheduleLiveFocusSync(prefs)
                alarmScheduler.scheduleOpenGapCheck(prefs)
                alarmScheduler.scheduleWidgetMidnightRefresh()
                widgetUpdater.updateAll()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
