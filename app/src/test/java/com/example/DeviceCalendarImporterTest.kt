package com.example

import com.example.data.DeviceCalendarImporter
import com.example.domain.SmartEventParser
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DeviceCalendarImporterTest {

    @Test
    fun detectCategory_classifiesSchoolAndBirthdayEvents() {
        assertEquals(EventCategory.EXAM, SmartEventParser.detectCategory("Verifica di matematica"))
        assertEquals(EventCategory.EXAM, SmartEventParser.detectCategory("Interro di storia"))
        assertEquals(EventCategory.HOMEWORK, SmartEventParser.detectCategory("Compiti di inglese p. 42"))
        assertEquals(EventCategory.BIRTHDAY, SmartEventParser.detectCategory("Compleanno di Marco"))
        assertEquals(EventCategory.GENERAL, SmartEventParser.detectCategory("Allenamento basket"))
    }

    @Test
    fun parseIcsContent_parsesAllDayTimedFoldedNotesAndDuplicates() {
        val ics = """
            BEGIN:VCALENDAR
            VERSION:2.0
            PRODID:-//Samsung//Calendar//IT
            BEGIN:VEVENT
            UID:evt-1
            SUMMARY:Compleanno di Giulia
            DTSTART;VALUE=DATE:20260518
            DTEND;VALUE=DATE:20260519
            END:VEVENT
            BEGIN:VEVENT
            UID:evt-2
            SUMMARY:Verifica di Fisica su
             termodinamica
            DESCRIPTION:Portare calcolatrice\, righello\; quaderno
            LOCATION:Aula 3B
            DTSTART:20260520T090000
            DTEND:20260520T103000
            END:VEVENT
            BEGIN:VEVENT
            UID:evt-3
            SUMMARY:Compiti di Italiano
            DTSTART:20260521T150000Z
            DTEND:20260521T150000Z
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val existing = listOf(
            CalendarEvent(
                id = "existing-1",
                title = "Compleanno di Giulia",
                startDate = "2026-05-18",
                endDate = "2026-05-18",
                allDay = true,
                category = EventCategory.BIRTHDAY.name
            )
        )

        val candidates = DeviceCalendarImporter.parseIcsContent(ics, existing)
        assertEquals(3, candidates.size)

        // 1. All-day birthday (inclusive endDate) & duplicate detected
        val birthday = candidates[0]
        assertEquals("Compleanno di Giulia", birthday.draft.title)
        assertEquals(EventCategory.BIRTHDAY, birthday.draft.category)
        assertEquals(AppDate(2026, 5, 18), birthday.draft.startDate)
        assertEquals(AppDate(2026, 5, 18), birthday.draft.endDate)
        assertTrue(birthday.draft.allDay)
        assertTrue(birthday.isAlreadyInSmartCalendar)

        // 2. Folded local timed exam with unescaped description + location
        val exam = candidates[1]
        assertEquals("Verifica di Fisica sutermodinamica", exam.draft.title)
        assertEquals(EventCategory.EXAM, exam.draft.category)
        assertEquals(AppDate(2026, 5, 20), exam.draft.startDate)
        assertEquals(AppDate(2026, 5, 20), exam.draft.endDate)
        assertFalse(exam.draft.allDay)
        assertEquals(AppTime(9, 0), exam.draft.startTime)
        assertEquals(AppTime(10, 30), exam.draft.endTime)
        assertEquals("Luogo: Aula 3B\nPortare calcolatrice, righello; quaderno", exam.draft.notes)
        assertFalse(exam.isAlreadyInSmartCalendar)

        // 3. UTC Z zero-duration event converts to single timestamp (endTime = null)
        val homework = candidates[2]
        assertEquals("Compiti di Italiano", homework.draft.title)
        assertEquals(EventCategory.HOMEWORK, homework.draft.category)
        assertFalse(homework.draft.allDay)
        assertNull(homework.draft.endTime)
        assertFalse(homework.isAlreadyInSmartCalendar)
    }

    @Test
    fun buildDraftFromMillis_handlesUtcAllDayWithoutShiftingAndTimedEvents() {
        val originalTz = TimeZone.getDefault()
        try {
            // Negative UTC offset to confirm UTC all-day doesn't shift back to previous day
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))

            val utcStart = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(2026, Calendar.NOVEMBER, 10, 0, 0, 0)
            }.timeInMillis
            val utcEndExclusive = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(2026, Calendar.NOVEMBER, 11, 0, 0, 0)
            }.timeInMillis

            val allDayDraft = DeviceCalendarImporter.buildDraftFromMillis(
                rawTitle = "Gita scolastica",
                description = "",
                location = "Firenze",
                beginMillis = utcStart,
                endMillis = utcEndExclusive,
                providerAllDay = true
            )

            assertTrue(allDayDraft.allDay)
            assertEquals(AppDate(2026, 11, 10), allDayDraft.startDate)
            assertEquals(AppDate(2026, 11, 10), allDayDraft.endDate)
            assertNull(allDayDraft.startTime)
            assertEquals("Luogo: Firenze", allDayDraft.notes)

            // Multi-day all-day event (Nov 10 to Nov 13 exclusive -> Nov 10..12 inclusive)
            val utcMultiEnd = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(2026, Calendar.NOVEMBER, 13, 0, 0, 0)
            }.timeInMillis
            val multiDayDraft = DeviceCalendarImporter.buildDraftFromMillis(
                rawTitle = "Vacanze autunnali",
                description = "",
                location = "",
                beginMillis = utcStart,
                endMillis = utcMultiEnd,
                providerAllDay = true
            )
            assertEquals(AppDate(2026, 11, 10), multiDayDraft.startDate)
            assertEquals(AppDate(2026, 11, 12), multiDayDraft.endDate)

            // Timed local event
            val localStart = Calendar.getInstance().apply {
                clear()
                set(2026, Calendar.NOVEMBER, 14, 14, 30, 0)
            }.timeInMillis
            val localEnd = Calendar.getInstance().apply {
                clear()
                set(2026, Calendar.NOVEMBER, 14, 16, 0, 0)
            }.timeInMillis
            val timedDraft = DeviceCalendarImporter.buildDraftFromMillis(
                rawTitle = "Interrogazione di Biologia",
                description = "Capitolo 4",
                location = "",
                beginMillis = localStart,
                endMillis = localEnd,
                providerAllDay = false
            )
            assertFalse(timedDraft.allDay)
            assertEquals(EventCategory.EXAM, timedDraft.category)
            assertEquals(AppDate(2026, 11, 14), timedDraft.startDate)
            assertEquals(AppTime(14, 30), timedDraft.startTime)
            assertEquals(AppTime(16, 0), timedDraft.endTime)
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }
}
