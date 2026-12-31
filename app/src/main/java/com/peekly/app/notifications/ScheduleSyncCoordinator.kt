package com.peekly.app.notifications

import com.peekly.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Triggers Glance widget refreshes and exact alarm rescheduling whenever
 * tasks or events are mutated in Room.
 */
@Singleton
class ScheduleSyncCoordinator @Inject constructor(
    private val widgetUpdater: WidgetUpdater,
    private val alarmScheduler: AlarmScheduler
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun onScheduleChanged() {
        scope.launch {
            runCatching { widgetUpdater.updateAll() }
            runCatching { alarmScheduler.syncUpcomingReminders() }
            runCatching { alarmScheduler.refreshLiveFocusIfEnabled() }
        }
    }
}
