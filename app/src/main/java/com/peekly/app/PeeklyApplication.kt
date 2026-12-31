package com.peekly.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.notifications.AlarmScheduler
import com.peekly.app.notifications.NotificationChannels
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class PeeklyApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var alarmScheduler: AlarmScheduler

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createChannels(this)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            // Let Frame 1 cold start render smoothly before scheduling background work
            delay(1_200L)
            val prefs = userPreferencesRepository.preferences.first()
            alarmScheduler.scheduleDailyBriefings(prefs)
            alarmScheduler.scheduleLiveFocusSync(prefs)
            alarmScheduler.scheduleOpenGapCheck(prefs)
            alarmScheduler.scheduleWidgetMidnightRefresh()
            alarmScheduler.syncUpcomingReminders()
        }
    }
}
