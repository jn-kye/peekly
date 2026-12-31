package com.peekly.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object NotificationChannels {
    const val CHANNEL_REMINDERS = "peekly_reminders"
    const val CHANNEL_BRIEFINGS = "peekly_briefings"
    const val CHANNEL_LIVE_FOCUS = "peekly_live_focus"
    const val CHANNEL_SUGGESTIONS = "peekly_suggestions"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val reminders = NotificationChannel(
            CHANNEL_REMINDERS,
            "Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Upcoming time blocks and deadlines"
        }

        val briefings = NotificationChannel(
            CHANNEL_BRIEFINGS,
            "Daily briefings",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Morning plan and evening check-in summaries"
        }

        val liveFocus = NotificationChannel(
            CHANNEL_LIVE_FOCUS,
            "Active block progress",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Ongoing silent progress for your current time block"
            setShowBadge(false)
        }

        val suggestions = NotificationChannel(
            CHANNEL_SUGGESTIONS,
            "Open-gap nudges",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Midday suggestions to slot unscheduled backlog tasks"
        }

        manager.createNotificationChannel(reminders)
        manager.createNotificationChannel(briefings)
        manager.createNotificationChannel(liveFocus)
        manager.createNotificationChannel(suggestions)
    }
}
