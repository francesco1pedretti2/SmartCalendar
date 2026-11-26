package com.example.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.example.domain.ParsedEventDraft
import com.example.domain.SmartEventParser
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class DeviceCalendarSource(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val accountType: String,
    val colorInt: Int,
    val isSamsung: Boolean
)

data class ImportedCalendarCandidate(
    val key: String,
    val sourceLabel: String,
    val draft: ParsedEventDraft,
    val isAlreadyInSmartCalendar: Boolean
)

object DeviceCalendarImporter {

    fun hasCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

    suspend fun loadDeviceCalendars(context: Context): Result<List<DeviceCalendarSource>> =
        withContext(Dispatchers.IO) {
            if (!hasCalendarPermission(context)) {
                return@withContext Result.failure(
                    SecurityException("Permesso Calendario non concesso.")
                )
            }
            try {
                val projection = arrayOf(
                    CalendarContract.Calendars._ID,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                    CalendarContract.Calendars.ACCOUNT_NAME,
                    CalendarContract.Calendars.ACCOUNT_TYPE,
                    CalendarContract.Calendars.CALENDAR_COLOR,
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
                    val visibleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.VISIBLE)

                    while (cursor.moveToNext()) {
                        val visible = cursor.getInt(visibleIdx) != 0
                        if (!visible) continue
                        val id = cursor.getLong(idIdx)
                        val displayName = cursor.getString(nameIdx).orEmpty().ifBlank { "Calendario $id" }
                        val accountName = cursor.getString(accNameIdx).orEmpty()
                        val accountType = cursor.getString(accTypeIdx).orEmpty()
                        val colorInt = cursor.getInt(colorIdx)
                        val isSamsung = isSamsungAccountOrCalendar(displayName, accountName, accountType)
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

    suspend fun loadDeviceEvents(
        context: Context,
        selectedCalendarIds: Set<Long>,
        calendarNamesById: Map<Long, String>,
        existingEvents: List<CalendarEvent>,
        daysBack: Int = 7,
        daysAhead: Int = 180
    ): Result<List<ImportedCalendarCandidate>> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission(context)) {
            return@withContext Result.failure(
                SecurityException("Permesso Calendario non concesso.")
            )
        }
        if (selectedCalendarIds.isEmpty()) {
            return@withContext Result.success(emptyList())
        }
        try {
            val today = AppDate.today()
            val windowStartMillis = today.minusDays(daysBack).toCalendar(0, 0).timeInMillis
            val windowEndMillis = today.plusDays(daysAhead).toCalendar(23, 59).timeInMillis

            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, windowStartMillis)
            ContentUris.appendId(builder, windowEndMillis)

            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.CALENDAR_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.DESCRIPTION,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY
            )

            val existingFingerprints = buildExistingFingerprints(existingEvents)
            val candidates = linkedMapOf<String, ImportedCalendarCandidate>()

            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val eventIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val calIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val descIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DESCRIPTION)
                val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)

                while (cursor.moveToNext()) {
                    val calId = cursor.getLong(calIdIdx)
                    if (calId !in selectedCalendarIds) continue

                    val rawTitle = cursor.getString(titleIdx)?.trim().orEmpty()
                    if (rawTitle.isBlank()) continue

                    val eventId = cursor.getLong(eventIdIdx)
                    val beginMillis = cursor.getLong(beginIdx)
                    val endMillis = cursor.getLong(endIdx)
                    val isProviderAllDay = cursor.getInt(allDayIdx) != 0
                    val description = cursor.getString(descIdx)?.trim().orEmpty()
                    val location = cursor.getString(locIdx)?.trim().orEmpty()

                    val draft = buildDraftFromMillis(
                        rawTitle = rawTitle,
                        description = description,
                        location = location,
                        beginMillis = beginMillis,
                        endMillis = endMillis,
                        providerAllDay = isProviderAllDay
                    )

                    val fp = fingerprint(draft.title, draft.startDate)
                    val key = "${calId}_${eventId}_${draft.startDate.toIsoString()}_${draft.startTime?.formatHHmm() ?: "allday"}"
                    if (key !in candidates) {
                        candidates[key] = ImportedCalendarCandidate(
                            key = key,
                            sourceLabel = calendarNamesById[calId] ?: "Calendario",
                            draft = draft,
                            isAlreadyInSmartCalendar = fp in existingFingerprints
                        )
                    }
                }
            }

            Result.success(candidates.values.toList())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importFromIcsUri(
        context: Context,
        uri: Uri,
        existingEvents: List<CalendarEvent>
    ): Result<List<ImportedCalendarCandidate>> = withContext(Dispatchers.IO) {
        try {
            val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: return@withContext Result.failure(
                IllegalStateException("Impossibile leggere il file .ics selezionato.")
            )
            val parsed = parseIcsContent(content, existingEvents)
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseIcsContent(
        icsText: String,
        existingEvents: List<CalendarEvent> = emptyList()
    ): List<ImportedCalendarCandidate> {
        val unfolded = icsText
            .replace("\r\n ", "")
            .replace("\r\n\t", "")
            .replace("\n ", "")
            .replace("\n\t", "")

        val existingFingerprints = buildExistingFingerprints(existingEvents)
        val candidates = mutableListOf<ImportedCalendarCandidate>()
        var inEvent = false
        var summary = ""
        var description = ""
        var location = ""
        var dtStartRaw = ""
        var dtEndRaw = ""
        var uid = ""
        var index = 0

        unfolded.lineSequence().forEach { rawLine ->
            val line = rawLine.trimEnd('\r')
            when {
                line.equals("BEGIN:VEVENT", ignoreCase = true) -> {
                    inEvent = true
                    summary = ""
                    description = ""
                    location = ""
                    dtStartRaw = ""
                    dtEndRaw = ""
                    uid = ""
                }
                line.equals("END:VEVENT", ignoreCase = true) && inEvent -> {
                    inEvent = false
                    val cleanSummary = unescapeIcsText(summary).trim()
                    val startParsed = parseIcsDateTime(dtStartRaw)
                    if (cleanSummary.isNotBlank() && startParsed != null) {
                        val endParsed = parseIcsDateTime(dtEndRaw)
                        val category = SmartEventParser.detectCategory(cleanSummary)
                        val finalAllDay = category == EventCategory.BIRTHDAY || startParsed.allDay

                        val startDate = startParsed.date
                        val endDate = when {
                            endParsed == null -> startDate
                            startParsed.allDay && endParsed.date > startDate -> endParsed.date.minusDays(1)
                            endParsed.date >= startDate -> endParsed.date
                            else -> startDate
                        }

                        val startTime = if (finalAllDay) null else startParsed.time
                        val endTime = if (
                            !finalAllDay &&
                            startTime != null &&
                            endParsed != null &&
                            endParsed.date == startDate &&
                            endParsed.time != null &&
                            endParsed.time > startTime
                        ) {
                            endParsed.time
                        } else {
                            null
                        }

                        val notes = buildNotes(unescapeIcsText(description), unescapeIcsText(location))
                        val title = cleanSummary.take(120)
                        val draft = ParsedEventDraft(
                            title = title,
                            category = category,
                            startDate = startDate,
                            endDate = endDate,
                            allDay = finalAllDay,
                            startTime = startTime,
                            endTime = endTime,
                            notes = notes
                        )
                        val key = "ics_${uid.ifBlank { index.toString() }}_${startDate.toIsoString()}"
                        candidates.add(
                            ImportedCalendarCandidate(
                                key = key,
                                sourceLabel = "File .ics",
                                draft = draft,
                                isAlreadyInSmartCalendar = fingerprint(title, startDate) in existingFingerprints
                            )
                        )
                        index++
                    }
                }
                inEvent -> {
                    val colonIdx = line.indexOf(':')
                    if (colonIdx > 0) {
                        val propPart = line.substring(0, colonIdx)
                        val valuePart = line.substring(colonIdx + 1)
                        val propName = propPart.substringBefore(';').uppercase(Locale.US)
                        when (propName) {
                            "SUMMARY" -> summary = valuePart
                            "DESCRIPTION" -> description = valuePart
                            "LOCATION" -> location = valuePart
                            "DTSTART" -> dtStartRaw = line
                            "DTEND" -> dtEndRaw = line
                            "UID" -> uid = valuePart.trim()
                        }
                    }
                }
            }
        }

        return candidates.sortedWith(
            compareBy<ImportedCalendarCandidate> { it.draft.startDate }
                .thenBy { it.draft.startTime?.formatHHmm() ?: "00:00" }
        )
    }

    internal fun buildDraftFromMillis(
        rawTitle: String,
        description: String,
        location: String,
        beginMillis: Long,
        endMillis: Long,
        providerAllDay: Boolean
    ): ParsedEventDraft {
        val category = SmartEventParser.detectCategory(rawTitle)
        val finalAllDay = providerAllDay || category == EventCategory.BIRTHDAY

        val tz = if (providerAllDay) TimeZone.getTimeZone("UTC") else TimeZone.getDefault()
        val startCal = Calendar.getInstance(tz).apply { timeInMillis = beginMillis }
        val startDate = AppDate(
            year = startCal.get(Calendar.YEAR),
            month = startCal.get(Calendar.MONTH) + 1,
            day = startCal.get(Calendar.DAY_OF_MONTH)
        )

        val effectiveEndMillis = if (providerAllDay && endMillis > beginMillis) {
            endMillis - 1L
        } else {
            endMillis.coerceAtLeast(beginMillis)
        }
        val endCal = Calendar.getInstance(tz).apply { timeInMillis = effectiveEndMillis }
        val endDateRaw = AppDate(
            year = endCal.get(Calendar.YEAR),
            month = endCal.get(Calendar.MONTH) + 1,
            day = endCal.get(Calendar.DAY_OF_MONTH)
        )
        val endDate = if (endDateRaw >= startDate) endDateRaw else startDate

        val startTime = if (finalAllDay) {
            null
        } else {
            AppTime(startCal.get(Calendar.HOUR_OF_DAY), startCal.get(Calendar.MINUTE))
        }
        val endTime = if (!finalAllDay && endMillis > beginMillis && endDate == startDate) {
            val candidateEnd = AppTime(endCal.get(Calendar.HOUR_OF_DAY), endCal.get(Calendar.MINUTE))
            if (startTime != null && candidateEnd > startTime) candidateEnd else null
        } else {
            null
        }

        return ParsedEventDraft(
            title = rawTitle.trim().take(120),
            category = category,
            startDate = startDate,
            endDate = endDate,
            allDay = finalAllDay,
            startTime = startTime,
            endTime = endTime,
            notes = buildNotes(description, location)
        )
    }

    internal fun isSamsungAccountOrCalendar(
        displayName: String,
        accountName: String,
        accountType: String
    ): Boolean {
        val combined = "$displayName $accountName $accountType".lowercase(Locale.ITALIAN)
        return combined.contains("samsung") ||
            combined.contains("sec.") ||
            combined.contains("my phone") ||
            combined.contains("my calendar") ||
            combined.contains("mio telefono") ||
            combined.contains("calendario personal") ||
            accountType.equals("LOCAL", ignoreCase = true)
    }

    private fun buildExistingFingerprints(events: List<CalendarEvent>): Set<String> =
        events.map { fingerprint(it.title, it.startAppDate) }.toSet()

    private fun fingerprint(title: String, date: AppDate): String =
        "${title.trim().lowercase(Locale.ITALIAN)}|${date.toIsoString()}"

    private fun buildNotes(description: String, location: String): String {
        val parts = buildList {
            if (location.isNotBlank()) add("Luogo: $location")
            if (description.isNotBlank()) add(description)
        }
        return parts.joinToString("\n").take(500)
    }

    private data class IcsDateTime(
        val date: AppDate,
        val time: AppTime?,
        val allDay: Boolean
    )

    private fun parseIcsDateTime(rawLine: String): IcsDateTime? {
        if (rawLine.isBlank()) return null
        val colonIdx = rawLine.indexOf(':')
        if (colonIdx <= 0) return null
        val value = rawLine.substring(colonIdx + 1).trim()
        if (value.length < 8) return null

        val year = value.substring(0, 4).toIntOrNull() ?: return null
        val month = value.substring(4, 6).toIntOrNull() ?: return null
        val day = value.substring(6, 8).toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..AppDate.daysInMonth(year, month)) return null

        if (value.length == 8 || !value.contains('T')) {
            return IcsDateTime(date = AppDate(year, month, day), time = null, allDay = true)
        }

        val tIdx = value.indexOf('T')
        val timeDigits = value.substring(tIdx + 1).filter { it.isDigit() }
        if (timeDigits.length < 4) {
            return IcsDateTime(date = AppDate(year, month, day), time = null, allDay = true)
        }
        val hour = timeDigits.substring(0, 2).toIntOrNull()?.coerceIn(0, 23) ?: 0
        val minute = timeDigits.substring(2, 4).toIntOrNull()?.coerceIn(0, 59) ?: 0

        return if (value.endsWith("Z", ignoreCase = true)) {
            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
            }
            val localCal = Calendar.getInstance(TimeZone.getDefault()).apply {
                timeInMillis = utcCal.timeInMillis
            }
            IcsDateTime(
                date = AppDate(
                    localCal.get(Calendar.YEAR),
                    localCal.get(Calendar.MONTH) + 1,
                    localCal.get(Calendar.DAY_OF_MONTH)
                ),
                time = AppTime(
                    localCal.get(Calendar.HOUR_OF_DAY),
                    localCal.get(Calendar.MINUTE)
                ),
                allDay = false
            )
        } else {
            IcsDateTime(
                date = AppDate(year, month, day),
                time = AppTime(hour, minute),
                allDay = false
            )
        }
    }

    private fun unescapeIcsText(raw: String): String = raw
        .replace("\\n", "\n")
        .replace("\\N", "\n")
        .replace("\\,", ",")
        .replace("\\;", ";")
        .replace("\\\\", "\\")
}
