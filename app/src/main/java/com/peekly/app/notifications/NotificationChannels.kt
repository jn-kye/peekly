package com.peekly.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object NotificationChannels {
    const val CHANNEL_REMINDERS = "peekly_reminders"
    const val CHANNEL_BRIEFINGS = "peekly_briefings"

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

        manager.createNotificationChannel(reminders)
        manager.createNotificationChannel(briefings)
    }
}
