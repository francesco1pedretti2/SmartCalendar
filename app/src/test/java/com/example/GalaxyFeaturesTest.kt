package com.example

import com.example.data.AppLockManager
import com.example.data.FlashcardItem
import com.example.data.StudyNoteItem
import com.example.data.StudyToolsStore
import com.example.data.SubjectMaterialItem
import com.example.domain.ClassmateShareCodec
import com.example.domain.SharePackage
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolLesson
import com.example.notifications.LiveNowBarManager
import com.example.widget.ExamCountdownWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class GalaxyFeaturesTest {

    @Test
    fun classmateShareCodec_roundtripsTimetable() {
        val lessons = listOf(
            SchoolLesson("l1", dayOfWeek = 1, startTime = "08:00", endTime = "09:00", subject = "Matematica", room = "Lab 2", materials = "Calcolatrice"),
            SchoolLesson("l2", dayOfWeek = 3, startTime = "10:15", endTime = "11:15", subject = "Inglese", room = "Aula 14", materials = "Workbook")
        )
        val encoded = ClassmateShareCodec.encodeTimetable(lessons)
        assertTrue(encoded.startsWith(ClassmateShareCodec.PREFIX))

        val decoded = ClassmateShareCodec.decode("Ciao! Ecco l'orario di classe:\n$encoded\nImportalo su SmartCalendar!").getOrThrow()
        assertTrue(decoded is SharePackage.Timetable)
        val pkg = decoded as SharePackage.Timetable
        assertEquals(2, pkg.lessons.size)
        assertEquals("Matematica", pkg.lessons[0].subject)
        assertEquals("Calcolatrice", pkg.lessons[0].materials)
        assertEquals("Inglese", pkg.lessons[1].subject)
    }

    @Test
    fun classmateShareCodec_roundtripsEventsAndStudyNote() {
        val events = listOf(
            CalendarEvent(
                id = "e1",
                title = "Verifica Fisica",
                category = EventCategory.EXAM.name,
                startDate = "2026-12-03",
                endDate = "2026-12-03",
                allDay = false,
                startTime = "09:00",
                endTime = "10:00",
                notes = "Moto rettilineo",
                subject = "Fisica"
            )
        )
        val eventsToken = ClassmateShareCodec.encodeEvents(events)
        val decodedEvents = ClassmateShareCodec.decode(eventsToken).getOrThrow() as SharePackage.Events
        assertEquals(1, decodedEvents.drafts.size)
        assertEquals("Verifica Fisica", decodedEvents.drafts[0].title)
        assertEquals(EventCategory.EXAM, decodedEvents.drafts[0].category)
        assertEquals("Fisica", decodedEvents.drafts[0].subject)

        val note = StudyNoteItem(
            id = "n1",
            subject = "Storia",
            title = "Rivoluzione Industriale",
            rawContent = "Macchina a vapore di Watt 1769",
            summaryPoints = listOf("Nata in Inghilterra", "Settore tessile"),
            flashcards = listOf(FlashcardItem("c1", "Chi perfezionò la macchina a vapore?", "James Watt")),
            updatedAtMillis = 1000L
        )
        val noteToken = ClassmateShareCodec.encodeStudyNote(note)
        val decodedNote = ClassmateShareCodec.decode(noteToken).getOrThrow() as SharePackage.StudyNote
        assertEquals("Storia", decodedNote.subject)
        assertEquals(2, decodedNote.summaryPoints.size)
        assertEquals(1, decodedNote.flashcards.size)
        assertEquals("James Watt", decodedNote.flashcards[0].back)
    }

    @Test
    fun appLockManager_pinHashVerifiesConstantTimeAndRejectsInvalid() {
        val salt = AppLockManager.generateSalt()
        val hash = AppLockManager.hashPin("4829", salt)
        assertTrue(AppLockManager.isValidPinFormat("4829"))
        assertFalse(AppLockManager.isValidPinFormat("482"))
        assertFalse(AppLockManager.isValidPinFormat("abcd"))
        assertTrue(AppLockManager.verifyPinConstantTime("4829", salt, hash))
        assertFalse(AppLockManager.verifyPinConstantTime("4820", salt, hash))
    }

    @Test
    fun studyToolsStore_buildSubjectFoldersAggregatesMaterialsNotesAndGrades() {
        val today = AppDate(2026, 11, 28)
        val materials = listOf(
            SubjectMaterialItem("m1", "Matematica", "Lavagna derivate.jpg", "image/jpeg", "/tmp/a.jpg")
        )
        val notes = listOf(
            StudyNoteItem("n1", "Matematica", "Formule limiti", "lim...", emptyList(), emptyList(), 100L)
        )
        val events = listOf(
            CalendarEvent(
                id = "ev1",
                title = "Verifica Analisi",
                category = EventCategory.EXAM.name,
                startDate = "2026-12-01",
                endDate = "2026-12-01",
                subject = "Matematica",
                grade = 8.5
            ),
            CalendarEvent(
                id = "ev2",
                title = "Verifica precedente",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-10",
                endDate = "2026-11-10",
                subject = "Matematica",
                grade = 7.5,
                completed = true
            )
        )

        val folders = StudyToolsStore.buildSubjectFolders(
            knownSubjects = listOf("Matematica", "Storia"),
            materials = materials,
            notes = notes,
            events = events,
            today = today
        )
        val math = folders.first { it.subject == "Matematica" }
        assertEquals(1, math.materials.size)
        assertEquals(1, math.notes.size)
        assertEquals(2, math.totalItemsCount)
        assertEquals(1, math.examsCount)
        assertEquals(8.0, math.averageGrade!!, 0.01)
    }

    @Test
    fun examCountdownAndLiveNowBar_computeExpectedSnapshots() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 30, 9, 15, 0) // Monday 09:15
            set(Calendar.MILLISECOND, 0)
        }
        val nowMillis = cal.timeInMillis

        val exam = CalendarEvent(
            id = "ex1",
            title = "Verifica Matematica",
            category = EventCategory.EXAM.name,
            startDate = "2026-12-02",
            endDate = "2026-12-02",
            allDay = true,
            subject = "Matematica"
        )
        val lessons = listOf(
            SchoolLesson("l1", dayOfWeek = 1, startTime = "09:00", endTime = "10:00", subject = "Fisica", room = "Lab A"),
            SchoolLesson("l2", dayOfWeek = 1, startTime = "10:00", endTime = "11:00", subject = "Storia", room = "Aula 3")
        )
        val snap = ExamCountdownWidgetProvider.computeCountdownSnapshot(listOf(exam), lessons, nowMillis)
        assertTrue(snap.hasExam)
        assertEquals("-2g", snap.daysBadge)
        assertTrue(snap.lessonTitle.contains("Fisica"))

        val lessonCandidate = LiveNowBarManager.buildCandidateForLesson(lessons[0], AppDate(2026, 11, 30), nowMillis)
        assertNotNull(lessonCandidate)
        assertEquals("Fisica", lessonCandidate!!.title)
        assertEquals(250, lessonCandidate.progressOutOf1000(nowMillis))

        val eventCandidate = LiveNowBarManager.buildCandidateForEvent(exam, nowMillis)
        assertNotNull(eventCandidate)
        assertEquals("-2g", eventCandidate!!.chipText)
    }

    @Test
    fun amoledBlackAppearance_usesPureBlackDeepBackgroundAndElevatedSurfaces() {
        val standard = com.example.ui.theme.AppAppearance(amoledBlackEnabled = false)
        val amoled = com.example.ui.theme.AppAppearance(amoledBlackEnabled = true)

        assertTrue(standard.backgroundDeep != androidx.compose.ui.graphics.Color(0xFF000000))
        assertEquals(androidx.compose.ui.graphics.Color(0xFF000000), amoled.backgroundDeep)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF050608), amoled.backgroundSurface)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0B0D12), amoled.backgroundElevated)
        assertEquals(standard.primaryAccent, amoled.primaryAccent)
    }
}
