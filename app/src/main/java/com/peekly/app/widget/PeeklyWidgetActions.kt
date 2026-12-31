package com.peekly.app.widget

import android.content.Context
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

object PeeklyWidgetKeys {
    val SelectedDayOffsetPrefKey = intPreferencesKey("widget_selected_day_offset")

    val DayOffsetParam = ActionParameters.Key<Int>("day_offset")
    val ItemIdParam = ActionParameters.Key<Long>("item_id")
    val IsRecurringParam = ActionParameters.Key<Boolean>("is_recurring")
    val OccurrenceDateParam = ActionParameters.Key<String>("occurrence_date")
    val NextCompletedParam = ActionParameters.Key<Boolean>("next_completed")
}

/**
 * Switches the active day inside the Glance widget in-place with rapid-tap coalescing
 * so overlapping taps never stall the launcher or pile up duplicate IPC redraws.
 */
class SelectWidgetDayAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val targetOffset = (parameters[PeeklyWidgetKeys.DayOffsetParam] ?: return).coerceIn(0, 6)
        WidgetSnapshotCache.recordPendingDay(glanceId, targetOffset)

        WidgetSnapshotCache.daySwitchMutex.withLock {
            val latest = WidgetSnapshotCache.latestPendingDay(glanceId) ?: targetOffset
            if (latest != targetOffset) return@withLock

            var changed = false
            updateAppWidgetState(
                context = context,
                definition = PreferencesGlanceStateDefinition,
                glanceId = glanceId
            ) { prefs ->
                val current = prefs[PeeklyWidgetKeys.SelectedDayOffsetPrefKey] ?: 0
                if (current == latest) {
                    prefs
                } else {
                    changed = true
                    prefs.toMutablePreferences().apply {
                        this[PeeklyWidgetKeys.SelectedDayOffsetPrefKey] = latest
                    }
                }
            }

            if (changed) {
                PeeklyGlanceWidget().update(context, glanceId)
            }
        }
    }
}

/**
 * Marks a task complete/incomplete directly from the widget list.
 * ScheduleSyncCoordinator handles background alarm sync and coalesced widget refresh.
 */
class ToggleWidgetTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val itemId = parameters[PeeklyWidgetKeys.ItemIdParam] ?: return
        val isRecurring = parameters[PeeklyWidgetKeys.IsRecurringParam] ?: false
        val dateIso = parameters[PeeklyWidgetKeys.OccurrenceDateParam]
        val nextCompleted = parameters[PeeklyWidgetKeys.NextCompletedParam] ?: true

        WidgetSnapshotCache.invalidate()
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            PeeklyWidgetEntryPoint::class.java
        )
        val planRepo = entryPoint.planRepository()
        if (isRecurring && dateIso != null) {
            planRepo.setOccurrenceCompleted(
                masterItemId = itemId,
                originalDate = LocalDate.parse(dateIso),
                completed = nextCompleted
            )
        } else {
            planRepo.setItemCompleted(itemId, nextCompleted)
        }
        PeeklyGlanceWidget().update(context, glanceId)
    }
}
