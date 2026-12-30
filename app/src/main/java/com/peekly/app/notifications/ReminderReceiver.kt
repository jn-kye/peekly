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
import com.peekly.app.MainActivity

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1L)
        if (itemId <= 0L) return
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Upcoming item" }
        val timeLabel = intent.getStringExtra(EXTRA_TIME_LABEL).orEmpty()
        val occurrenceDate = intent.getStringExtra(EXTRA_OCCURRENCE_DATE)
        val isRecurring = intent.getBooleanExtra(EXTRA_IS_RECURRING, false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        NotificationChannels.createChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_ITEM_ID, itemId)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notificationIdFor(itemId),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_MARK_DONE
            putExtra(EXTRA_ITEM_ID, itemId)
            putExtra(EXTRA_OCCURRENCE_DATE, occurrenceDate)
            putExtra(EXTRA_IS_RECURRING, isRecurring)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            notificationIdFor(itemId) + 10_000,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_SNOOZE_15M
            putExtra(EXTRA_ITEM_ID, itemId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_OCCURRENCE_DATE, occurrenceDate)
            putExtra(EXTRA_IS_RECURRING, isRecurring)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            notificationIdFor(itemId) + 20_000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_REMINDERS)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(timeLabel.ifBlank { "Starting soon" })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, "Done", donePending)
            .addAction(0, "Snooze 15m", snoozePending)
            .build()

        NotificationManagerCompat.from(context).notify(notificationIdFor(itemId), notification)
    }

    companion object {
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TIME_LABEL = "extra_time_label"
        const val EXTRA_OCCURRENCE_DATE = "extra_occurrence_date"
        const val EXTRA_IS_RECURRING = "extra_is_recurring"

        fun notificationIdFor(itemId: Long): Int = 1_000 + (itemId and 0x7FFF).toInt()
    }
}
