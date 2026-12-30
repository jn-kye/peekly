package com.peekly.app.widget

import android.content.Context
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import dagger.hilt.android.EntryPointAccessors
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
 * Switches the active day inside the Glance widget in-place without launching the app.
 */
class SelectWidgetDayAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val offset = parameters[PeeklyWidgetKeys.DayOffsetParam] ?: return
        updateAppWidgetState(
            context = context,
            definition = PreferencesGlanceStateDefinition,
            glanceId = glanceId
        ) { prefs ->
            prefs.toMutablePreferences().apply {
                this[PeeklyWidgetKeys.SelectedDayOffsetPrefKey] = offset.coerceIn(0, 6)
            }
        }
        PeeklyGlanceWidget().update(context, glanceId)
    }
}

/**
 * Marks a task complete/incomplete directly from the widget list and syncs alarms.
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
        entryPoint.alarmScheduler().syncUpcomingReminders()
        PeeklyGlanceWidget().update(context, glanceId)
    }
}
