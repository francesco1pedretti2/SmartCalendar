package com.example

import com.example.data.AttendanceRecord
import com.example.data.AttendanceType
import com.example.data.FlashcardItem
import com.example.data.StudyNoteItem
import com.example.data.StudyToolsStore
import com.example.domain.ProfessionalToolsEngine
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolLesson
import com.example.model.SchoolScheduleSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewUtilityFeaturesTest {

    @Test
    fun reviewFlashcardSm2_advancesIntervalsAndResetsOnRepeat() {
        val today = AppDate(2026, 11, 24)
        val initial = FlashcardItem(id = "fc1", front = "Q?", back = "A!")

        // Good (quality = 3) -> interval 1 day, reps 1
        val r1 = ProfessionalToolsEngine.reviewFlashcardSm2(initial, quality = 3, today = today)
        assertEquals(1, r1.repetitions)
        assertEquals(1, r1.intervalDays)
        assertEquals("2026-11-25", r1.nextReviewDateIso)
        assertFalse(r1.mastered)

        // Second Good -> interval 6 days, reps 2, mastered = true
        val r2 = ProfessionalToolsEngine.reviewFlashcardSm2(r1, quality = 3, today = today.plusDays(1))
        assertEquals(2, r2.repetitions)
        assertEquals(6, r2.intervalDays)
        assertTrue(r2.mastered)

        // Repeat (quality = 0) -> resets reps to 0 and due today
        val reset = ProfessionalToolsEngine.reviewFlashcardSm2(r2, quality = 0, today = today.plusDays(7))
        assertEquals(0, reset.repetitions)
        assertEquals(0, reset.intervalDays)
        assertEquals("2026-12-01", reset.nextReviewDateIso)
        assertFalse(reset.mastered)
    }

    @Test
    fun dueFlashcards_filtersOnlyCardsDueOnOrBeforeToday() {
        val today = AppDate(2026, 11, 24)
        val notes = listOf(
            StudyNoteItem(
                id = "n1",
                subject = "Fisica",
                title = "Dinamica",
                rawContent = "",
                summaryPoints = emptyList(),
                flashcards = listOf(
                    FlashcardItem(id = "due_new", front = "F1", back = "B1", nextReviewDateIso = null, mastered = false),
                    FlashcardItem(id = "due_past", front = "F2", back = "B2", nextReviewDateIso = "2026-11-22"),
                    FlashcardItem(id = "future", front = "F3", back = "B3", nextReviewDateIso = "2026-11-29", mastered = true)
                ),
                updatedAtMillis = 100L
            )
        )

        val due = ProfessionalToolsEngine.dueFlashcards(notes, today)
        assertEquals(2, due.size)
        assertTrue(due.any { it.card.id == "due_past" && it.overdueDays == 2 })
        assertTrue(due.any { it.card.id == "due_new" })
    }

    @Test
    fun detectCurrentSubjectForPhoto_detectsActiveAndJustFinishedLesson() {
        val lessons = listOf(
            SchoolLesson("l1", dayOfWeek = 1, startTime = "08:00", endTime = "09:00", subject = "Matematica"),
            SchoolLesson("l2", dayOfWeek = 1, startTime = "09:00", endTime = "10:00", subject = "Storia")
        )

        assertEquals(
            "Matematica",
            ProfessionalToolsEngine.detectCurrentSubjectFromLessons(lessons, isSchoolSkipped = false, 8, 35)
        )
        // Within 25m after Storia ends at 10:00
        assertEquals(
            "Storia",
            ProfessionalToolsEngine.detectCurrentSubjectFromLessons(lessons, isSchoolSkipped = false, 10, 15)
        )
        // Afternoon: no active lesson
        assertNull(
            ProfessionalToolsEngine.detectCurrentSubjectFromLessons(lessons, isSchoolSkipped = false, 16, 0)
        )
        // Skipped school day
        assertNull(
            ProfessionalToolsEngine.detectCurrentSubjectFromLessons(lessons, isSchoolSkipped = true, 8, 35)
        )
    }

    @Test
    fun matchCanonicalSubject_normalizesAbbreviationsToKnownSubjects() {
        val known = listOf("Matematica", "Lingua e Cultura Inglese", "Fisica", "Storia dell'Arte")
        assertEquals("Matematica", ProfessionalToolsEngine.matchCanonicalSubject("MAT", known))
        assertEquals("Lingua e Cultura Inglese", ProfessionalToolsEngine.matchCanonicalSubject("Lingua Inglese", known))
        assertEquals("Fisica", ProfessionalToolsEngine.matchCanonicalSubject("fis.", known))
        assertEquals("Storia dell'Arte", ProfessionalToolsEngine.matchCanonicalSubject("arte", known))
    }

    @Test
    fun computeInsufficientSubjectsRecoveryPlan_prioritizesSubSixSubjects() {
        val today = AppDate(2026, 11, 24)
        val termEnd = AppDate(2027, 1, 31)
        val schedule = SchoolScheduleSettings.defaultForUser("u1")
        val events = listOf(
            CalendarEvent("e1", "Scritto Mate", EventCategory.EXAM.name, "2026-11-10", "2026-11-10", subject = "Matematica", grade = 4.5),
            CalendarEvent("e2", "Orale Mate", EventCategory.EXAM.name, "2026-11-20", "2026-11-20", subject = "Matematica", grade = 5.0),
            CalendarEvent("e3", "Tema Ita", EventCategory.EXAM.name, "2026-11-18", "2026-11-18", subject = "Italiano", grade = 8.0)
        )

        val plan = ProfessionalToolsEngine.computeInsufficientSubjectsRecoveryPlan(
            events = events,
            schedule = schedule,
            termEndDate = termEnd,
            today = today
        )

        assertEquals(1, plan.items.size)
        val math = plan.items.first()
        assertEquals("Matematica", math.subject)
        assertEquals(4.75, math.currentAverage, 0.01)
        // Need 6.0 * 3 - (4.5 + 5.0) = 8.5
        assertEquals(8.5, math.neededNextGradeForPass ?: 0.0, 0.01)
        assertEquals(3, math.recommendedWeeklyHours)
        assertTrue(plan.daysRemaining > 60)
    }

    @Test
    fun computeAttendanceSummary_tracks25PercentCeilingAndJustifications() {
        val records = listOf(
            AttendanceRecord("a1", AttendanceType.ABSENCE, "2026-11-10", minutesMissed = 300, justified = true),
            AttendanceRecord("a2", AttendanceType.ABSENCE, "2026-11-15", minutesMissed = 300, justified = false),
            AttendanceRecord("a3", AttendanceType.LATE_ENTRY, "2026-11-20", minutesMissed = 60, justified = false)
        )
        // Total missed = 11 hours out of 990 annual (max allowed 247.5h)
        val summary = StudyToolsStore.computeAttendanceSummary(records, annualSchoolHours = 990)
        assertEquals(2, summary.absencesCount)
        assertEquals(1, summary.lateEntriesCount)
        assertEquals(2, summary.pendingJustificationsCount)
        assertEquals(11.0, summary.totalHoursMissed, 0.01)
        assertEquals(247.5, summary.maxAllowedHours, 0.01)
        assertFalse(summary.isWarning)
        assertFalse(summary.isCritical)
    }
}
