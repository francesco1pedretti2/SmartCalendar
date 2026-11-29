package com.example

import com.example.data.StudyFocusSession
import com.example.data.StudyToolsStore
import com.example.domain.ProfessionalToolsEngine
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfessionalToolsTest {

    @Test
    fun findTimeConflictsDetectsEventOverlapSchoolWindowAndRespectsExclusions() {
        val date = AppDate(2026, 11, 23) // Monday (dayOfWeek = 1)
        val schedule = SchoolScheduleSettings.defaultForUser("u1")
        val existing = listOf(
            CalendarEvent(
                id = "ev1",
                title = "Ripetizioni Inglese",
                category = EventCategory.GENERAL.name,
                startDate = "2026-11-23",
                endDate = "2026-11-23",
                allDay = false,
                startTime = "16:00",
                endTime = "17:00"
            ),
            CalendarEvent(
                id = "ev_done",
                title = "Compito completato",
                category = EventCategory.HOMEWORK.name,
                startDate = "2026-11-23",
                endDate = "2026-11-23",
                allDay = false,
                startTime = "16:15",
                endTime = "16:45",
                completed = true
            )
        )

        // Overlaps with ev1, ignores completed event
        val afternoonConflicts = ProfessionalToolsEngine.findTimeConflicts(
            date = date,
            startTime = AppTime(16, 30),
            endTime = AppTime(17, 30),
            excludeEventId = null,
            events = existing,
            schedule = schedule
        )
        assertEquals(1, afternoonConflicts.size)
        assertEquals("Ripetizioni Inglese", afternoonConflicts.first().title)
        assertFalse(afternoonConflicts.first().isSchoolLesson)

        // Editing ev1 itself should not conflict with itself
        val selfExcluded = ProfessionalToolsEngine.findTimeConflicts(
            date = date,
            startTime = AppTime(16, 30),
            endTime = AppTime(17, 30),
            excludeEventId = "ev1",
            events = existing,
            schedule = schedule
        )
        assertTrue(selfExcluded.isEmpty())

        // Morning overlaps with default school window
        val morningConflicts = ProfessionalToolsEngine.findTimeConflicts(
            date = date,
            startTime = AppTime(9, 15),
            endTime = AppTime(10, 15),
            excludeEventId = null,
            events = existing,
            schedule = schedule
        )
        assertEquals(1, morningConflicts.size)
        assertTrue(morningConflicts.first().isSchoolLesson)

        // Skipped school day clears school window conflict
        val skippedSchedule = schedule.addSkippedSchoolRange(date, date, today = date)
        val afterSkip = ProfessionalToolsEngine.findTimeConflicts(
            date = date,
            startTime = AppTime(9, 15),
            endTime = AppTime(10, 15),
            excludeEventId = null,
            events = existing,
            schedule = skippedSchedule
        )
        assertTrue(afterSkip.isEmpty())
    }

    @Test
    fun suggestFreeSlotsAndPreExamSlotsAvoidBusyIntervals() {
        val today = AppDate(2026, 11, 23) // Monday
        val examDate = AppDate(2026, 11, 27) // Friday
        val schedule = SchoolScheduleSettings.defaultForUser("u1")
        val events = listOf(
            CalendarEvent(
                id = "busy1",
                title = "Allenamento",
                category = EventCategory.GENERAL.name,
                startDate = "2026-11-23",
                endDate = "2026-11-23",
                allDay = false,
                startTime = "14:00",
                endTime = "16:30"
            )
        )

        val freeToday = ProfessionalToolsEngine.suggestFreeSlots(
            date = today,
            durationMinutes = 60,
            events = events,
            schedule = schedule,
            maxSuggestions = 3
        )
        assertTrue(freeToday.isNotEmpty())
        assertTrue(freeToday.first().startTime.toTotalMinutes() >= 16 * 60 + 30)

        val preExamSlots = ProfessionalToolsEngine.computePreExamFreeSlots(
            examDate = examDate,
            today = today,
            sessionMinutes = 45,
            maxSessions = 3,
            events = events,
            schedule = schedule
        )
        assertEquals(3, preExamSlots.size)
        assertTrue(preExamSlots.all { it.date < examDate })
        assertEquals(examDate.minusDays(1), preExamSlots.last().date)
    }

    @Test
    fun analyzeWeeklyOverloadDetectsHeavyExamWeek() {
        val monday = AppDate(2026, 11, 23)
        val heavyEvents = listOf(
            CalendarEvent(
                id = "e1",
                title = "Verifica Matematica",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-23",
                endDate = "2026-11-23"
            ),
            CalendarEvent(
                id = "e2",
                title = "Verifica Storia",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-25",
                endDate = "2026-11-25"
            ),
            CalendarEvent(
                id = "e3",
                title = "Verifica Fisica",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-27",
                endDate = "2026-11-27"
            )
        )
        val warning = ProfessionalToolsEngine.analyzeWeeklyOverload(monday, heavyEvents)
        assertNotNull(warning)
        assertTrue(warning!!.isOverloaded)
        assertEquals(3, warning.examsCount)

        val lightEvents = listOf(
            CalendarEvent(
                id = "e4",
                title = "Compiti Latino",
                category = EventCategory.HOMEWORK.name,
                startDate = "2026-11-24",
                endDate = "2026-11-24"
            )
        )
        assertNull(ProfessionalToolsEngine.analyzeWeeklyOverload(monday, lightEvents))
    }

    @Test
    fun simulateGradesComputesResultingAndNeededGradesAcrossRemainingTests() {
        val simSingle = ProfessionalToolsEngine.simulateGrades(
            currentGrades = listOf(6.0, 7.0),
            hypotheticalGrades = emptyList(),
            targetAverage = 7.0,
            remainingTestsCount = 1
        )
        assertEquals(6.5, simSingle.currentAverage!!, 0.001)
        assertFalse(simSingle.targetMet)
        assertEquals(8.0, simSingle.neededAverageOnRemaining!!, 0.001)

        val simWithHypothetical = ProfessionalToolsEngine.simulateGrades(
            currentGrades = listOf(6.0, 7.0),
            hypotheticalGrades = listOf(8.0),
            targetAverage = 7.0,
            remainingTestsCount = 2
        )
        assertEquals(7.0, simWithHypothetical.resultingAverage!!, 0.001)
        assertTrue(simWithHypothetical.targetMet)

        val simTwoRemaining = ProfessionalToolsEngine.simulateGrades(
            currentGrades = listOf(5.0, 6.0),
            hypotheticalGrades = emptyList(),
            targetAverage = 6.5,
            remainingTestsCount = 2
        )
        // (5+6 + 2*x)/4 = 6.5 => 11 + 2x = 26 => x = 7.5
        assertEquals(7.5, simTwoRemaining.neededAverageOnRemaining!!, 0.001)
    }

    @Test
    fun aggregateFocusStatsSummarizesTodayWeekAndBySubject() {
        val today = AppDate(2026, 11, 23)
        val sessions = listOf(
            StudyFocusSession("s1", "Matematica", "ev1", "Verifica Limiti", 25, "2026-11-23", 1000L),
            StudyFocusSession("s2", "matematica", null, null, 50, "2026-11-20", 900L),
            StudyFocusSession("s3", "Storia", null, null, 15, "2026-11-01", 800L)
        )

        val stats = StudyToolsStore.aggregateFocusStats(sessions, today)
        assertEquals(25, stats.todayMinutes)
        assertEquals(75, stats.weekMinutes)
        assertEquals(90, stats.totalMinutes)
        assertEquals(3, stats.totalSessions)
        assertEquals("Matematica", stats.minutesBySubject.first().first)
        assertEquals(75, stats.minutesBySubject.first().second)
        assertEquals("Storia", stats.minutesBySubject[1].first)
        assertEquals(15, stats.minutesBySubject[1].second)

        assertTrue(StudyToolsStore.decodeFocusSessions(null).isEmpty())
        assertTrue(StudyToolsStore.decodeStudyNotes("").isEmpty())
    }
}
