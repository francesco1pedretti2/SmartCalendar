package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiEventParser
import com.example.data.UiPreferences
import com.example.data.local.LocalCalendarDatabase
import com.example.data.local.LocalCalendarRepository
import com.example.domain.StudyStatsCalculator
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.ui.theme.AppThemePreset
import com.example.widget.SmartCalendarWidgetProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Features3457Test {

    @Test
    fun studyStatsCalculatorComputesProgressNextExamAndWeeklyBars() {
        val today = AppDate(2026, 11, 18)
        val events = listOf(
            CalendarEvent(
                id = "1",
                title = "Verifica di Matematica",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-20",
                endDate = "2026-11-20",
                completed = false
            ),
            CalendarEvent(
                id = "2",
                title = "Compiti di Storia",
                category = EventCategory.HOMEWORK.name,
                startDate = "2026-11-18",
                endDate = "2026-11-18",
                completed = true
            ),
            CalendarEvent(
                id = "3",
                title = "Compiti di Inglese",
                category = EventCategory.HOMEWORK.name,
                startDate = "2026-11-18",
                endDate = "2026-11-18",
                completed = false
            ),
            CalendarEvent(
                id = "4",
                title = "Allenamento",
                category = EventCategory.GENERAL.name,
                startDate = "2026-11-18",
                endDate = "2026-11-18",
                completed = false
            )
        )

        val stats = StudyStatsCalculator.compute(events, today)
        assertEquals(3, stats.totalTrackedTasks)
        assertEquals(1, stats.completedTasks)
        assertEquals(2, stats.pendingTasks)
        assertEquals(1f / 3f, stats.completionRate, 0.01f)
        assertEquals(1, stats.upcomingExamsCount)
        assertEquals(1, stats.upcomingHomeworkCount)
        assertEquals("Verifica di Matematica", stats.nextExamTitle)
        assertEquals(2, stats.nextExamDaysUntil)
        assertEquals(7, stats.dailyWorkload7Days.size)
        // Today bar: Compiti di Inglese (pending) + Allenamento (pending) = 2
        assertEquals(1, stats.dailyWorkload7Days[0].homework)
        assertEquals(1, stats.dailyWorkload7Days[0].other)
        // +2 days bar: Verifica di Matematica = 1 exam
        assertEquals(1, stats.dailyWorkload7Days[2].exams)
    }

    @Test
    fun studyStatsSearchFiltersByTitleCategoryNotesAndDate() {
        val today = AppDate(2026, 11, 18)
        val events = listOf(
            CalendarEvent(
                id = "a",
                title = "Verifica di Latino",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-22",
                endDate = "2026-11-22",
                notes = "Versione su Cicerone"
            ),
            CalendarEvent(
                id = "b",
                title = "Compiti Fisica",
                category = EventCategory.HOMEWORK.name,
                startDate = "2026-11-19",
                endDate = "2026-11-19",
                completed = true
            )
        )

        val byNote = StudyStatsCalculator.filterEvents(events, "cicerone", today = today)
        assertEquals(listOf("a"), byNote.map { it.id })

        val onlyPending = StudyStatsCalculator.filterEvents(events, "", includeCompleted = false, today = today)
        assertEquals(listOf("a"), onlyPending.map { it.id })

        val byCat = StudyStatsCalculator.filterEvents(events, "", categoryFilter = EventCategory.HOMEWORK, today = today)
        assertEquals(listOf("b"), byCat.map { it.id })
    }

    @Test
    fun widgetReadsSelectedThemePresetColorsFromUiPreferences() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UiPreferences(context)
        prefs.setThemePreset(AppThemePreset.AURORA_VIOLET)
        val colors = UiPreferences.readWidgetThemeColors(context)
        assertEquals(0xFFC084FC.toInt(), colors.primaryArgb)
        assertEquals(0xFF6366F1.toInt(), colors.secondaryArgb)
    }

    @Test
    fun widgetInteractiveCompletionUpdatesRoomAndCacheInGuestMode() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = LocalCalendarDatabase.getInstance(context)
        val dao = db.calendarDao()
        dao.clearAllEventsForUser(LocalCalendarRepository.LOCAL_GUEST_USER_ID)

        val repo = LocalCalendarRepository(dao)
        val today = AppDate.today()
        repo.addEvent(
            userId = LocalCalendarRepository.LOCAL_GUEST_USER_ID,
            title = "Compiti di Biologia",
            category = EventCategory.HOMEWORK,
            startDate = today.toIsoString(),
            endDate = today.toIsoString(),
            allDay = true,
            startTime = null,
            endTime = null,
            notes = null
        )
        val created = dao.getEventsSnapshot(LocalCalendarRepository.LOCAL_GUEST_USER_ID).first()
        assertFalse(created.completed)

        SmartCalendarWidgetProvider.syncUserContext(
            context,
            userId = LocalCalendarRepository.LOCAL_GUEST_USER_ID,
            isGuestMode = true
        )
        SmartCalendarWidgetProvider.syncFromEvents(context, listOf(created.toModel()))
        val beforeItems = SmartCalendarWidgetProvider.loadCachedItems(context, today)
        assertEquals(1, beforeItems.size)
        assertEquals(created.id, beforeItems[0].eventId)

        SmartCalendarWidgetProvider.markEventCompletedFromWidget(context, created.id)

        val afterDb = dao.getEventById(LocalCalendarRepository.LOCAL_GUEST_USER_ID, created.id)
        assertTrue(afterDb?.completed == true)
        val afterItems = SmartCalendarWidgetProvider.loadCachedItems(context, today)
        assertTrue(afterItems.isEmpty())

        dao.clearAllEventsForUser(LocalCalendarRepository.LOCAL_GUEST_USER_ID)
    }

    @Test
    fun aiVisionBitmapScalingRespectsMaxDimension() {
        val large = Bitmap.createBitmap(2560, 1280, Bitmap.Config.ARGB_8888)
        val scaled = AiEventParser.scaleBitmapForVision(large, maxDim = 1280)
        assertEquals(1280, scaled.width)
        assertEquals(640, scaled.height)
    }
}
