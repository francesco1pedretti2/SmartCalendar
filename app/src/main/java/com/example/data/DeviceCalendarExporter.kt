package com.example.data

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DeviceExportResult(
    val exportedCount: Int,
    val skippedDuplicates: Int
)

internal data class ProviderEventTiming(
    val beginMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val timeZoneId: String
)

object DeviceCalendarExporter {

    fun hasWriteCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun loadWritableCalendars(context: Context): Result<List<DeviceCalendarSource>> =
        withContext(Dispatchers.IO) {
            if (!hasWriteCalendarPermission(context)) {
                return@withContext Result.failure(
                    SecurityException("Permesso scrittura calendario non concesso.")
                )
            }
            try {
                val projection = arrayOf(
                    CalendarContract.Calendars._ID,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                    CalendarContract.Calendars.ACCOUNT_NAME,
                    CalendarContract.Calendars.ACCOUNT_TYPE,
                    CalendarContract.Calendars.CALENDAR_COLOR,
                    CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
                    CalendarContract.Calendars.VISIBLE
                )
                val calendars = mutableListOf<DeviceCalendarSource>()
                context.contentResolver.query(
                    CalendarContract.Calendars.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${CalendarContract.Calendars.IS_PRIMARY} DESC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                    val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                    val accNameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                    val accTypeIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_TYPE)
                    val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)
                    val accessIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL)
                    val visibleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.VISIBLE)

                    while (cursor.moveToNext()) {
                        val visible = cursor.getInt(visibleIdx) != 0
                        val accessLevel = cursor.getInt(accessIdx)
                        if (!visible || accessLevel < CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) {
                            continue
                        }
                        val id = cursor.getLong(idIdx)
                        val displayName = cursor.getString(nameIdx).orEmpty().ifBlank { "Calendario $id" }
                        val accountName = cursor.getString(accNameIdx).orEmpty()
                        val accountType = cursor.getString(accTypeIdx).orEmpty()
                        val colorInt = cursor.getInt(colorIdx)
                        val isSamsung = DeviceCalendarImporter.isSamsungAccountOrCalendar(
                            displayName,
                            accountName,
                            accountType
                        )
                        calendars.add(
                            DeviceCalendarSource(
                                id = id,
                                displayName = displayName,
                                accountName = accountName,
                                accountType = accountType,
                                colorInt = colorInt,
                                isSamsung = isSamsung
                            )
                        )
                    }
                }
                Result.success(calendars.sortedByDescending { it.isSamsung })
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun exportEventsToDeviceCalendar(
        context: Context,
        calendarId: Long,
        events: List<CalendarEvent>,
        skipDuplicates: Boolean = true
    ): Result<DeviceExportResult> = withContext(Dispatchers.IO) {
        if (!hasWriteCalendarPermission(context)) {
            return@withContext Result.failure(
                SecurityException("Permesso scrittura calendario non concesso.")
            )
        }
        if (events.isEmpty()) {
            return@withContext Result.success(DeviceExportResult(0, 0))
        }
        try {
            val existingFingerprints = if (skipDuplicates) {
                loadCalendarEventFingerprints(context, calendarId)
            } else {
                emptySet()
            }

            var exported = 0
            var skipped = 0
            val resolver = context.contentResolver

            events.forEach { ev ->
                val fp = fingerprint(ev.title, ev.startAppDate)
                if (skipDuplicates && fp in existingFingerprints) {
                    skipped++
                    return@forEach
                }

                val timing = computeProviderTiming(ev)
                val description = buildExportDescription(ev)
                val values = ContentValues().apply {
                    put(CalendarContract.Events.CALENDAR_ID, calendarId)
                    put(CalendarContract.Events.TITLE, ev.title.trim().take(120))
                    put(CalendarContract.Events.DESCRIPTION, description)
                    put(CalendarContract.Events.DTSTART, timing.beginMillis)
                    put(CalendarContract.Events.DTEND, timing.endMillis)
                    put(CalendarContract.Events.ALL_DAY, if (timing.allDay) 1 else 0)
                    put(CalendarContract.Events.EVENT_TIMEZONE, timing.timeZoneId)
                    put(CalendarContract.Events.HAS_ALARM, 1)
                }

                val insertedUri = resolver.insert(CalendarContract.Events.CONTENT_URI, values)
                if (insertedUri != null) {
                    exported++
                    val eventId = runCatching { ContentUris.parseId(insertedUri) }.getOrNull()
                    if (eventId != null && eventId > 0L) {
                        val reminderMinutes = when (ev.categoryEnum) {
                            EventCategory.EXAM -> 1440 // 1 giorno prima
                            EventCategory.HOMEWORK -> 720 // 12 ore prima
                            EventCategory.BIRTHDAY -> 0
                            EventCategory.GENERAL -> if (ev.allDay) 0 else 30
                        }
                        runCatching {
                            val reminderValues = ContentValues().apply {
                                put(CalendarContract.Reminders.EVENT_ID, eventId)
                                put(CalendarContract.Reminders.MINUTES, reminderMinutes)
                                put(
                                    CalendarContract.Reminders.METHOD,
                                    CalendarContract.Reminders.METHOD_ALERT
                                )
                            }
                            resolver.insert(CalendarContract.Reminders.CONTENT_URI, reminderValues)
                        }
                    }
                }
            }

            Result.success(DeviceExportResult(exportedCount = exported, skippedDuplicates = skipped))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun computeProviderTiming(
        event: CalendarEvent,
        localTimeZone: TimeZone = TimeZone.getDefault()
    ): ProviderEventTiming {
        val isAllDay = event.allDay || event.categoryEnum == EventCategory.BIRTHDAY
        val startDate = event.startAppDate
        val endDate = if (event.endAppDate >= startDate) event.endAppDate else startDate

        if (isAllDay) {
            val utc = TimeZone.getTimeZone("UTC")
            val startCal = Calendar.getInstance(utc).apply {
                clear()
                set(startDate.year, startDate.month - 1, startDate.day, 0, 0, 0)
            }
            val exclusiveEndDate = endDate.plusDays(1)
            val endCal = Calendar.getInstance(utc).apply {
                clear()
                set(exclusiveEndDate.year, exclusiveEndDate.month - 1, exclusiveEndDate.day, 0, 0, 0)
            }
            return ProviderEventTiming(
                beginMillis = startCal.timeInMillis,
                endMillis = endCal.timeInMillis,
                allDay = true,
                timeZoneId = "UTC"
            )
        }

        val startTime = AppTime.parse(event.startTime) ?: AppTime(9, 0)
        val endTimeParsed = AppTime.parse(event.endTime)
        val startCal = Calendar.getInstance(localTimeZone).apply {
            clear()
            set(startDate.year, startDate.month - 1, startDate.day, startTime.hour, startTime.minute, 0)
        }
        val effectiveEndTime = when {
            endTimeParsed != null && (endDate > startDate || endTimeParsed > startTime) -> endTimeParsed
            else -> startTime
        }
        val endCal = Calendar.getInstance(localTimeZone).apply {
            clear()
            set(endDate.year, endDate.month - 1, endDate.day, effectiveEndTime.hour, effectiveEndTime.minute, 0)
        }
        return ProviderEventTiming(
            beginMillis = startCal.timeInMillis,
            endMillis = endCal.timeInMillis.coerceAtLeast(startCal.timeInMillis),
            allDay = false,
            timeZoneId = localTimeZone.id
        )
    }

    fun buildIcsContent(
        events: List<CalendarEvent>,
        timeZoneId: String = TimeZone.getDefault().id
    ): String {
        val stampFormat = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val nowStamp = stampFormat.format(Date())

        return buildString {
            append("BEGIN:VCALENDAR\r\n")
            append("VERSION:2.0\r\n")
            append("PRODID:-//SmartCalendar//Android//IT\r\n")
            append("CALSCALE:GREGORIAN\r\n")
            append("METHOD:PUBLISH\r\n")

            events.forEachIndexed { idx, ev ->
                val isAllDay = ev.allDay || ev.categoryEnum == EventCategory.BIRTHDAY
                val startDate = ev.startAppDate
                val endDate = if (ev.endAppDate >= startDate) ev.endAppDate else startDate
                val uid = "${ev.id.ifBlank { "ev-$idx" }}-${startDate.toIsoString()}@smartcalendar.app"

                append("BEGIN:VEVENT\r\n")
                append("UID:$uid\r\n")
                append("DTSTAMP:$nowStamp\r\n")

                if (isAllDay) {
                    val exclusiveEnd = endDate.plusDays(1)
                    append("DTSTART;VALUE=DATE:${formatIcsDate(startDate)}\r\n")
                    append("DTEND;VALUE=DATE:${formatIcsDate(exclusiveEnd)}\r\n")
                } else {
                    val startTime = AppTime.parse(ev.startTime) ?: AppTime(9, 0)
                    val endTime = AppTime.parse(ev.endTime)
                        ?.takeIf { endDate > startDate || it > startTime }
                        ?: startTime
                    append("DTSTART;TZID=$timeZoneId:${formatIcsDateTime(startDate, startTime)}\r\n")
                    append("DTEND;TZID=$timeZoneId:${formatIcsDateTime(endDate, endTime)}\r\n")
                }

                append("SUMMARY:${escapeIcsText(ev.title)}\r\n")
                append("CATEGORIES:${escapeIcsText(ev.categoryEnum.labelItalian)}\r\n")
                val desc = buildExportDescription(ev)
                if (desc.isNotBlank()) {
                    append("DESCRIPTION:${escapeIcsText(desc)}\r\n")
                }
                append("END:VEVENT\r\n")
            }

            append("END:VCALENDAR\r\n")
        }
    }

    suspend fun saveIcsToUri(
        context: Context,
        uri: Uri,
        events: List<CalendarEvent>
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val content = buildIcsContent(events)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: return@withContext Result.failure(
                IllegalStateException("Impossibile scrivere il file .ics.")
            )
            Result.success(events.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openIcsInCalendarApp(context: Context, events: List<CalendarEvent>): Result<Unit> {
        if (events.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nessun evento selezionato."))
        }
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "smartcalendar_eventi.ics")
            outFile.writeText(buildIcsContent(events), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/calendar")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            val chooser = Intent.createChooser(viewIntent, "Apri in Samsung Calendar").apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            if (viewIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(chooser)
            } else {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/calendar"
                    putExtra(Intent.EXTRA_SUBJECT, "Eventi SmartCalendar")
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(
                    Intent.createChooser(sendIntent, "Esporta .ics in calendario").apply {
                        if (context !is android.app.Activity) {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun insertSingleEventViaIntent(context: Context, event: CalendarEvent) {
        val timing = computeProviderTiming(event)
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, event.title)
            putExtra(CalendarContract.Events.DESCRIPTION, buildExportDescription(event))
            putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, timing.allDay)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, timing.beginMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, timing.endMillis)
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        val chooser = Intent.createChooser(intent, "Aggiungi a Samsung Calendar").apply {
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    private fun loadCalendarEventFingerprints(context: Context, calendarId: Long): Set<String> {
        val fingerprints = mutableSetOf<String>()
        val projection = arrayOf(
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.ALL_DAY
        )
        runCatching {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                "${CalendarContract.Events.CALENDAR_ID} = ? AND ${CalendarContract.Events.DELETED} != 1",
                arrayOf(calendarId.toString()),
                null
            )?.use { cursor ->
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.TITLE)
                val dtStartIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTSTART)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.ALL_DAY)
                while (cursor.moveToNext()) {
                    val title = cursor.getString(titleIdx)?.trim().orEmpty()
                    if (title.isBlank()) continue
                    val dtStart = cursor.getLong(dtStartIdx)
                    val allDay = cursor.getInt(allDayIdx) != 0
                    val tz = if (allDay) TimeZone.getTimeZone("UTC") else TimeZone.getDefault()
                    val cal = Calendar.getInstance(tz).apply { timeInMillis = dtStart }
                    val date = AppDate(
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH) + 1,
                        cal.get(Calendar.DAY_OF_MONTH)
                    )
                    fingerprints.add(fingerprint(title, date))
                }
            }
        }
        return fingerprints
    }

    private fun buildExportDescription(event: CalendarEvent): String = buildList {
        add("[${event.categoryEnum.labelItalian}]")
        if (!event.recurrenceLabel.isNullOrBlank()) {
            add("Ripetizione: ${event.recurrenceLabel}")
        }
        if (!event.notes.isNullOrBlank()) {
            add(event.notes.trim())
        }
        add("Esportato da SmartCalendar")
    }.joinToString("\n")

    private fun fingerprint(title: String, date: AppDate): String =
        "${title.trim().lowercase(Locale.ITALIAN)}|${date.toIsoString()}"

    private fun formatIcsDate(date: AppDate): String =
        String.format(Locale.US, "%04d%02d%02d", date.year, date.month, date.day)

    private fun formatIcsDateTime(date: AppDate, time: AppTime): String =
        String.format(
            Locale.US,
            "%04d%02d%02dT%02d%02d00",
            date.year,
            date.month,
            date.day,
            time.hour,
            time.minute
        )

    private fun escapeIcsText(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")
}
