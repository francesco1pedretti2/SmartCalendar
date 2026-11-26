package com.example

import com.example.data.DeviceCalendarExporter
import com.example.data.DeviceCalendarImporter
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class DeviceCalendarExporterTest {

    @Test
    fun computeProviderTiming_usesUtcExclusiveEndForAllDayAndLocalForTimed() {
        val birthday = CalendarEvent(
            id = "b1",
            title = "Compleanno di Luca",
            category = EventCategory.BIRTHDAY.name,
            startDate = "2026-11-24",
            endDate = "2026-11-24",
            allDay = true
        )
        val birthdayTiming = DeviceCalendarExporter.computeProviderTiming(
            birthday,
            TimeZone.getTimeZone("Europe/Rome")
        )
        assertTrue(birthdayTiming.allDay)
        assertEquals("UTC", birthdayTiming.timeZoneId)
        assertEquals(24L * 60L * 60L * 1000L, birthdayTiming.endMillis - birthdayTiming.beginMillis)

        val exam = CalendarEvent(
            id = "e1",
            title = "Verifica di Storia",
            category = EventCategory.EXAM.name,
            startDate = "2026-11-25",
            endDate = "2026-11-25",
            allDay = false,
            startTime = "09:15",
            endTime = "10:45"
        )
        val examTiming = DeviceCalendarExporter.computeProviderTiming(
            exam,
            TimeZone.getTimeZone("Europe/Rome")
        )
        assertFalse(examTiming.allDay)
        assertEquals("Europe/Rome", examTiming.timeZoneId)
        assertEquals(90L * 60L * 1000L, examTiming.endMillis - examTiming.beginMillis)
    }

    @Test
    fun buildIcsContent_roundTripsCleanlyWithDeviceCalendarImporter() {
        val events = listOf(
            CalendarEvent(
                id = "bday-1",
                title = "Compleanno di Elena",
                category = EventCategory.BIRTHDAY.name,
                startDate = "2026-12-03",
                endDate = "2026-12-03",
                allDay = true,
                notes = "Regalo pronto"
            ),
            CalendarEvent(
                id = "exam-1",
                title = "Verifica di Matematica; algebra, geometria",
                category = EventCategory.EXAM.name,
                startDate = "2026-12-05",
                endDate = "2026-12-05",
                allDay = false,
                startTime = "08:30",
                endTime = "10:00",
                notes = "Ripassare teoremi"
            )
        )

        val ics = DeviceCalendarExporter.buildIcsContent(events, timeZoneId = "Europe/Rome")
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("BEGIN:VEVENT"))
        assertTrue(ics.contains("DTSTART;VALUE=DATE:20261203"))
        assertTrue(ics.contains("DTEND;VALUE=DATE:20261204"))
        assertTrue(ics.contains("SUMMARY:Verifica di Matematica\\; algebra\\, geometria"))

        val reimported = DeviceCalendarImporter.parseIcsContent(ics)
        assertEquals(2, reimported.size)

        val first = reimported[0].draft
        assertEquals("Compleanno di Elena", first.title)
        assertEquals(EventCategory.BIRTHDAY, first.category)
        assertTrue(first.allDay)
        assertEquals(AppDate(2026, 12, 3), first.startDate)
        assertEquals(AppDate(2026, 12, 3), first.endDate)

        val second = reimported[1].draft
        assertEquals("Verifica di Matematica; algebra, geometria", second.title)
        assertEquals(EventCategory.EXAM, second.category)
        assertFalse(second.allDay)
        assertEquals(AppDate(2026, 12, 5), second.startDate)
        assertEquals(AppTime(8, 30), second.startTime)
        assertEquals(AppTime(10, 0), second.endTime)
    }
}
