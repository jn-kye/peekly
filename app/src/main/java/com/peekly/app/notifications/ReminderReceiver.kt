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
import com.peekly.app.R
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1L)
        if (itemId <= 0L) return
        val rawTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Upcoming item" }
        val timeLabel = intent.getStringExtra(EXTRA_TIME_LABEL).orEmpty()
        val occurrenceDate = intent.getStringExtra(EXTRA_OCCURRENCE_DATE)
        val isRecurring = intent.getBooleanExtra(EXTRA_IS_RECURRING, false)
        val offsetMinutes = intent.getIntExtra(EXTRA_OFFSET_MINUTES, 0)
        val durationMinutes = intent.getIntExtra(EXTRA_DURATION_MINUTES, 0)
        val categoryColor = intent.getIntExtra(EXTRA_CATEGORY_COLOR, DEFAULT_ACCENT_COLOR)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        NotificationChannels.createChannels(context)

        val displayTitle = if (offsetMinutes > 0 && timeLabel != "Snoozed") {
            "$rawTitle in $offsetMinutes min"
        } else {
            rawTitle
        }

        val parsedStart = runCatching { LocalTime.parse(timeLabel, TIME_FMT) }.getOrNull()
        val displayBody = when {
            parsedStart != null && durationMinutes > 0 -> {
                val end = parsedStart.plusMinutes(durationMinutes.toLong())
                "$timeLabel \u2013 ${end.format(TIME_FMT)}"
            }
            timeLabel.isNotBlank() -> timeLabel
            else -> "Starting soon"
        }

        val notifId = notificationIdFor(itemId)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_ITEM_ID, itemId)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_MARK_DONE
            putExtra(EXTRA_ITEM_ID, itemId)
            putExtra(EXTRA_OCCURRENCE_DATE, occurrenceDate)
            putExtra(EXTRA_IS_RECURRING, isRecurring)
            putExtra(EXTRA_NOTIFICATION_ID, notifId)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            notifId + 10_000,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_SNOOZE_15M
            putExtra(EXTRA_ITEM_ID, itemId)
            putExtra(EXTRA_TITLE, rawTitle)
            putExtra(EXTRA_OCCURRENCE_DATE, occurrenceDate)
            putExtra(EXTRA_IS_RECURRING, isRecurring)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            notifId + 20_000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_peekly)
            .setColor(categoryColor)
            .setContentTitle(displayTitle)
            .setContentText(displayBody)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, "Mark Done", donePending)
            .addAction(0, "Snooze 15m", snoozePending)

        if (!isRecurring && parsedStart != null) {
            val pushIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_PUSH_30M
                putExtra(EXTRA_ITEM_ID, itemId)
                putExtra(EXTRA_NOTIFICATION_ID, notifId)
            }
            val pushPending = PendingIntent.getBroadcast(
                context,
                notifId + 30_000,
                pushIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Push +30m", pushPending)
        }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }

    companion object {
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TIME_LABEL = "extra_time_label"
        const val EXTRA_OCCURRENCE_DATE = "extra_occurrence_date"
        const val EXTRA_IS_RECURRING = "extra_is_recurring"
        const val EXTRA_OFFSET_MINUTES = "extra_offset_minutes"
        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        const val EXTRA_CATEGORY_COLOR = "extra_category_color"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

        private const val DEFAULT_ACCENT_COLOR = 0xFF1464DC.toInt()
        private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")

        fun notificationIdFor(itemId: Long): Int = 1_000 + (itemId and 0x7FFF).toInt()
    }
}
