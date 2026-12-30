package com.peekly.app.data.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.peekly.app.domain.model.ExternalCalendarEvent
import com.peekly.app.domain.repository.DeviceCalendar
import com.peekly.app.domain.repository.ExternalCalendarSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Read-only overlay over Android's [CalendarContract] so calendars already synced
 * on the device (Google, Outlook, etc.) appear as muted background busy blocks
 * without duplicating events into Room.
 */
@Singleton
class CalendarProviderDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) : ExternalCalendarSource {

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

    override suspend fun getAvailableCalendars(): List<DeviceCalendar> = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext emptyList()

        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.VISIBLE
        )

        val result = mutableListOf<DeviceCalendar>()
        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.ACCOUNT_NAME} ASC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val accountIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)

                while (cursor.moveToNext()) {
                    val rawColor = cursor.getInt(colorIdx)
                    result.add(
                        DeviceCalendar(
                            id = cursor.getLong(idIdx),
                            displayName = cursor.getString(nameIdx).orEmpty().ifBlank { "Calendar" },
                            accountName = cursor.getString(accountIdx).orEmpty(),
                            colorArgb = rawColor.toLong() and 0xFFFFFFFFL
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }
        result
    }

    override suspend fun getEvents(
        calendarIds: Set<Long>,
        startDateTime: LocalDateTime,
        endDateTime: LocalDateTime
    ): List<ExternalCalendarEvent> = withContext(Dispatchers.IO) {
        if (!hasPermission() || calendarIds.isEmpty()) return@withContext emptyList()

        val zone = ZoneId.systemDefault()
        val startMillis = startDateTime.atZone(zone).toInstant().toEpochMilli()
        val endMillis = endDateTime.atZone(zone).toInstant().toEpochMilli()

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startMillis)
        ContentUris.appendId(builder, endMillis)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DISPLAY_COLOR
        )

        val placeholders = calendarIds.joinToString(",") { "?" }
        val selection = "${CalendarContract.Instances.CALENDAR_ID} IN ($placeholders)"
        val selectionArgs = calendarIds.map { it.toString() }.toTypedArray()

        val events = mutableListOf<ExternalCalendarEvent>()
        try {
            context.contentResolver.query(
                builder.build(),
                projection,
                selection,
                selectionArgs,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val eventIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val calIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DISPLAY_COLOR)

                while (cursor.moveToNext()) {
                    val isAllDay = cursor.getInt(allDayIdx) == 1
                    val eventZone = if (isAllDay) ZoneId.of("UTC") else zone
                    val beginMs = cursor.getLong(beginIdx)
                    val endMs = cursor.getLong(endIdx)
                    val beginDt = Instant.ofEpochMilli(beginMs).atZone(eventZone).toLocalDateTime()
                    val endDt = Instant.ofEpochMilli(endMs).atZone(eventZone).toLocalDateTime()
                    val colorArgb = cursor.getInt(colorIdx).toLong() and 0xFFFFFFFFL

                    events.add(
                        ExternalCalendarEvent(
                            eventId = cursor.getLong(eventIdIdx),
                            calendarId = cursor.getLong(calIdIdx),
                            title = cursor.getString(titleIdx).orEmpty().ifBlank { "Busy" },
                            startDateTime = beginDt,
                            endDateTime = endDt,
                            isAllDay = isAllDay,
                            colorArgb = if (colorArgb == 0L) 0xFF8E8E93L else colorArgb
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }
        events
    }
}
