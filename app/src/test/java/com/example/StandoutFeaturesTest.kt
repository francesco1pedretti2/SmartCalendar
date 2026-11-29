package com.example

import com.example.domain.ProfessionalToolsEngine
import com.example.domain.StressLevel
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StandoutFeaturesTest {

    @Test
    fun computeStressRadar14Days_flagsRedDayAndProposesHomeworkRebalance() {
        val today = AppDate(2026, 11, 23) // Monday
        val heavyDay = today.plusDays(4) // Friday 2026-11-27
        val schedule = SchoolScheduleSettings.defaultForUser("student_1")

        val events = listOf(
            CalendarEvent(
                id = "ex_1",
                title = "Verifica di Matematica",
                category = EventCategory.EXAM.name,
                startDate = heavyDay.toIsoString(),
                endDate = heavyDay.toIsoString(),
                allDay = true
            ),
            CalendarEvent(
                id = "ex_2",
                title = "Interrogazione di Storia",
                category = EventCategory.EXAM.name,
                startDate = heavyDay.toIsoString(),
                endDate = heavyDay.toIsoString(),
                allDay = true
            ),
            CalendarEvent(
                id = "hw_1",
                title = "Esercizi di Fisica",
                category = EventCategory.HOMEWORK.name,
                startDate = heavyDay.toIsoString(),
                endDate = heavyDay.toIsoString(),
                allDay = true,
                subject = "Fisica"
            ),
            CalendarEvent(
                id = "hw_2",
                title = "Riassunto Italiano",
                category = EventCategory.HOMEWORK.name,
                startDate = heavyDay.toIsoString(),
                endDate = heavyDay.toIsoString(),
                allDay = true,
                subject = "Italiano"
            )
        )

        val report = ProfessionalToolsEngine.computeStressRadar14Days(
            today = today,
            events = events,
            schedule = schedule
        )

        assertEquals(14, report.days.size)
        assertEquals(StressLevel.RED, report.week1Level)
        assertEquals(StressLevel.GREEN, report.week2Level)
        assertEquals(1, report.redDaysCount)
        assertEquals(heavyDay, report.peakDay?.date)
        assertTrue(report.suggestedMoves.isNotEmpty())
        report.suggestedMoves.forEach { move ->
            assertEquals(heavyDay, move.fromDate)
            assertTrue(move.toDate != heavyDay)
            assertNotNull(move.suggestedStartTime)
        }
    }

    @Test
    fun pickNextBellSprintTarget_fallsBackToNearestExamWhenNoTimetable() {
        val today = AppDate(2026, 11, 23)
        val schedule = SchoolScheduleSettings.defaultForUser("student_1")
        val events = listOf(
            CalendarEvent(
                id = "ev_far",
                title = "Verifica di Chimica",
                category = EventCategory.EXAM.name,
                startDate = today.plusDays(6).toIsoString(),
                endDate = today.plusDays(6).toIsoString(),
                allDay = true,
                subject = "Chimica"
            ),
            CalendarEvent(
                id = "ev_near",
                title = "Interrogazione di Storia",
                category = EventCategory.EXAM.name,
                startDate = today.plusDays(2).toIsoString(),
                endDate = today.plusDays(2).toIsoString(),
                allDay = true,
                subject = "Storia"
            )
        )

        val target = ProfessionalToolsEngine.pickNextBellSprintTarget(
            events = events,
            schedule = schedule,
            today = today,
            currentHour = 16,
            currentMinute = 0
        )

        assertEquals("Storia", target.subject)
        assertEquals("Verifica tra 2 gg", target.reasonLabel)
    }

    @Test
    fun findLightestRecoverySlot_selectsDayWithFewestCommitments() {
        val today = AppDate(2026, 11, 23)
        val schedule = SchoolScheduleSettings.defaultForUser("student_1")
        // Fill days 0..5 except day 3 (2026-11-26)
        val events = listOf(0, 1, 2, 4, 5, 6).flatMapIndexed { idx, offset ->
            val d = today.plusDays(offset).toIsoString()
            listOf(
                CalendarEvent(
                    id = "busy_a_$idx",
                    title = "Impegno A",
                    category = EventCategory.HOMEWORK.name,
                    startDate = d,
                    endDate = d,
                    allDay = true
                ),
                CalendarEvent(
                    id = "busy_b_$idx",
                    title = "Impegno B",
                    category = EventCategory.HOMEWORK.name,
                    startDate = d,
                    endDate = d,
                    allDay = true
                )
            )
        }

        val slot = ProfessionalToolsEngine.findLightestRecoverySlot(
            today = today,
            events = events,
            schedule = schedule,
            durationMinutes = 45
        )

        assertNotNull(slot)
        assertEquals(today.plusDays(3), slot?.date)
        assertTrue((slot?.startTime?.hour ?: 0) >= 14)
    }

    @Test
    fun whatIfSimulation_computesNeededGradeForTarget() {
        val sim = ProfessionalToolsEngine.simulateGrades(
            currentGrades = listOf(5.5, 6.0),
            hypotheticalGrades = listOf(8.0),
            targetAverage = 7.0,
            remainingTestsCount = 1
        )
        // Average with simulated 8.0 is (5.5 + 6.0 + 8.0) / 3 = 6.5
        assertEquals(6.5, sim.resultingAverage ?: 0.0, 0.01)
        // To reach 7.0 on 4th test: 4*7.0 - 19.5 = 8.5
        assertEquals(8.5, sim.neededAverageOnRemaining ?: 0.0, 0.01)
    }
}
