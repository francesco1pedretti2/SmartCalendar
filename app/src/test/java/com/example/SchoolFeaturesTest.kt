package com.example

import com.example.domain.SmartEventParser
import com.example.domain.StudyStatsCalculator
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolLesson
import com.example.model.SchoolScheduleSettings
import com.example.widget.SmartCalendarWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchoolFeaturesTest {

    @Test
    fun detectSubjectExtractsItalianSubjectsAccurately() {
        assertEquals(
            "Matematica",
            SmartEventParser.detectSubject("Verifica di Matematica sui limiti", EventCategory.EXAM)
        )
        assertEquals(
            "Storia",
            SmartEventParser.detectSubject("Compiti di storia pag 45", EventCategory.HOMEWORK)
        )
        assertEquals(
            "Inglese",
            SmartEventParser.detectSubject("Interrogazione inglese", EventCategory.EXAM)
        )
        assertNull(
            SmartEventParser.detectSubject("Compleanno di Marco", EventCategory.BIRTHDAY)
        )
    }

    @Test
    fun formatItalianGradeHandlesWholeHalfPlusAndMinus() {
        assertEquals("7", CalendarEvent.formatItalianGrade(7.0))
        assertEquals("7.5", CalendarEvent.formatItalianGrade(7.5))
        assertEquals("7+", CalendarEvent.formatItalianGrade(7.25))
        assertEquals("8-", CalendarEvent.formatItalianGrade(7.75))
        assertEquals("10", CalendarEvent.formatItalianGrade(12.0))
        assertEquals("1", CalendarEvent.formatItalianGrade(0.0))
    }

    @Test
    fun schoolLessonNormalizeAndSortOrdersChronologically() {
        val unsorted = listOf(
            SchoolLesson(id = "2", dayOfWeek = 3, startTime = "10:15", endTime = "11:15", subject = " Storia "),
            SchoolLesson(id = "1", dayOfWeek = 1, startTime = "09:15", endTime = "10:15", subject = "Italiano"),
            SchoolLesson(id = "0", dayOfWeek = 1, startTime = "08:15", endTime = "09:15", subject = "Matematica")
        )
        val sorted = SchoolLesson.normalizeAndSort(unsorted)
        assertEquals(3, sorted.size)
        assertEquals("Matematica", sorted[0].subject)
        assertEquals("Italiano", sorted[1].subject)
        assertEquals("Storia", sorted[2].subject)
    }

    @Test
    fun gradesOverviewComputesOverallAverageAndExactNextNeededGrade() {
        val schedule = SchoolScheduleSettings.defaultForUser("u1")
        val events = listOf(
            CalendarEvent(
                id = "e1",
                title = "Verifica Algebra",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-10",
                endDate = "2026-11-10",
                subject = "Matematica",
                grade = 6.0
            ),
            CalendarEvent(
                id = "e2",
                title = "Verifica Geometria",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-15",
                endDate = "2026-11-15",
                subject = "Matematica",
                grade = 7.0
            ),
            CalendarEvent(
                id = "e3",
                title = "Tema",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-16",
                endDate = "2026-11-16",
                subject = "Italiano",
                grade = 8.0
            )
        )
        val overview = StudyStatsCalculator.computeGradesOverview(events, schedule, defaultTarget = 7.0)
        assertEquals(3, overview.totalGradedCount)
        assertEquals(7.0, overview.overallAverage!!, 0.001)
        val math = overview.subjectSummaries.first { it.subject == "Matematica" }
        assertEquals(6.5, math.average, 0.001)
        // To raise (6+7)/2 = 6.5 up to 7.0 on 3rd grade: 7*3 - 13 = 8.0
        assertEquals(8.0, math.neededNextGrade!!, 0.001)
        assertTrue(math.statusMessage.contains("8"))
    }

    @Test
    fun widgetExamCountdownSelectsNearestUncompletedExam() {
        val today = AppDate(2026, 11, 18)
        val events = listOf(
            CalendarEvent(
                id = "past_done",
                title = "Verifica Fisica",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-19",
                endDate = "2026-11-19",
                completed = true
            ),
            CalendarEvent(
                id = "later",
                title = "Verifica Storia",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-25",
                endDate = "2026-11-25",
                completed = false
            ),
            CalendarEvent(
                id = "sooner",
                title = "Verifica Matematica",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-21",
                endDate = "2026-11-21",
                completed = false
            )
        )
        val label = SmartCalendarWidgetProvider.computeNextExamCountdownLabel(events, today)
        assertEquals("Verifica tra 3g · Verifica Matematica", label)
    }

    @Test
    fun weeklyRecurrenceRespectsChosenSingleOrMultipleWeekdays() {
        val thursday = AppDate(2026, 11, 26)
        assertEquals(4, thursday.dayOfWeek())

        val mondayOnly = SmartEventParser.generateRecurrenceDates(
            startDate = thursday,
            recurrenceType = com.example.domain.RecurrenceType.WEEKLY,
            weekdays = listOf(1),
            count = 3
        )
        assertEquals(
            listOf(
                AppDate(2026, 11, 30),
                AppDate(2026, 12, 7),
                AppDate(2026, 12, 14)
            ),
            mondayOnly
        )

        val monWed = SmartEventParser.generateRecurrenceDates(
            startDate = thursday,
            recurrenceType = com.example.domain.RecurrenceType.WEEKLY,
            weekdays = listOf(1, 3),
            count = 4
        )
        assertEquals(
            listOf(
                AppDate(2026, 11, 30),
                AppDate(2026, 12, 2),
                AppDate(2026, 12, 7),
                AppDate(2026, 12, 9)
            ),
            monWed
        )
    }
}
