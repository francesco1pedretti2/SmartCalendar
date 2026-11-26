package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.UiPreferences
import com.example.data.local.LocalCalendarDatabase
import com.example.data.local.LocalCalendarRepository
import com.example.domain.ParsedEventDraft
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.example.notifications.SchoolReminderScheduler
import com.example.ui.CalendarViewMode
import com.example.ui.CalendarViewModel
import com.example.ui.ImportExportTab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalAndNavigationTest {

    private lateinit var context: Context
    private lateinit var database: LocalCalendarDatabase
    private lateinit var repository: LocalCalendarRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("smartcalendar_ui_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        database = Room.inMemoryDatabaseBuilder(context, LocalCalendarDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LocalCalendarRepository(database.calendarDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun localGuestRepositorySupportsFullCrudAndScheduleWithoutGoogleAccount() = runBlocking {
        val guestId = LocalCalendarRepository.LOCAL_GUEST_USER_ID
        repository.ensureDefaultSchedule(guestId)

        val addRes = repository.addEventsBatch(
            userId = guestId,
            drafts = listOf(
                ParsedEventDraft(
                    title = "Verifica di Fisica",
                    category = EventCategory.EXAM,
                    startDate = AppDate(2026, 5, 18),
                    endDate = AppDate(2026, 5, 18),
                    allDay = false,
                    startTime = AppTime(9, 30),
                    endTime = AppTime(10, 30),
                    notes = "Capitoli 4-6"
                ),
                ParsedEventDraft(
                    title = "A casa da scuola",
                    category = EventCategory.GENERAL,
                    startDate = AppDate(2026, 5, 19),
                    endDate = AppDate(2026, 5, 19),
                    allDay = true,
                    startTime = null,
                    endTime = null,
                    turnsOffSchoolForDay = true
                )
            )
        )
        assertTrue(addRes.isSuccess)

        val events = repository.observeEvents(guestId).first()
        assertEquals(2, events.size)
        val exam = events.first { it.title == "Verifica di Fisica" }
        assertEquals(EventCategory.EXAM, exam.categoryEnum)
        assertEquals("09:30", exam.startTime)

        repository.toggleEventCompleted(guestId, exam.id, true)
        val updatedEvents = repository.observeEvents(guestId).first()
        assertTrue(updatedEvents.first { it.id == exam.id }.completed)

        val updatedSchedule = SchoolScheduleSettings.defaultForUser(guestId)
            .addSkippedSchoolRange(AppDate(2026, 5, 19), AppDate(2026, 5, 19), AppDate(2026, 5, 18))
        repository.saveScheduleSettings(guestId, updatedSchedule)
        val loadedSchedule = repository.observeScheduleSettings(guestId).first()
        assertTrue(loadedSchedule.isSchoolSkippedOn(AppDate(2026, 5, 19)))

        repository.markCheckInDone(guestId, "2026-05-18")
        assertEquals("2026-05-18", repository.observeScheduleSettings(guestId).first().lastCheckInDate)

        repository.deleteEventsBatch(guestId, setOf(exam.id))
        assertEquals(1, repository.observeEvents(guestId).first().size)
    }

    @Test
    fun guestModePreferencePersistsAcrossInstances() {
        val prefs1 = UiPreferences(context)
        assertFalse(prefs1.guestModeFlow.value)

        prefs1.setGuestMode(true)
        assertTrue(prefs1.guestModeFlow.value)

        val prefs2 = UiPreferences(context)
        assertTrue(prefs2.guestModeFlow.value)

        prefs2.setGuestMode(false)
        assertFalse(UiPreferences(context).guestModeFlow.value)
    }

    @Test
    fun viewModelPeriodDirectionAndUnifiedImportExportSheetWorkCorrectly() {
        val fixedToday = AppDate(2026, 3, 15)
        val vm = CalendarViewModel(
            repository = repository,
            scheduler = SchoolReminderScheduler(context),
            currentUserId = LocalCalendarRepository.LOCAL_GUEST_USER_ID,
            uiPreferences = UiPreferences(context),
            todayProvider = { fixedToday },
            enableMidnightTicker = false,
            isOnlineProvider = { false }
        )

        assertEquals(2026 to 3, vm.visibleMonth.value)

        // Swipe right -> previous month (direction = -1)
        vm.previousPeriod()
        assertEquals(-1, vm.periodNavDirection.value)
        assertEquals(2026 to 2, vm.visibleMonth.value)

        // Swipe left -> next month (direction = +1)
        vm.nextPeriod()
        assertEquals(1, vm.periodNavDirection.value)
        assertEquals(2026 to 3, vm.visibleMonth.value)

        // Day timeline swipe navigation
        vm.setCalendarViewMode(CalendarViewMode.DAY_TIMELINE)
        vm.previousPeriod()
        assertEquals(-1, vm.periodNavDirection.value)
        assertEquals(AppDate(2026, 3, 14), vm.selectedDate.value)

        vm.nextPeriod()
        assertEquals(1, vm.periodNavDirection.value)
        assertEquals(AppDate(2026, 3, 15), vm.selectedDate.value)

        // Unified Import / Export sheet state
        assertNull(vm.importExportTab.value)
        vm.openImportExportSheet(ImportExportTab.EXPORT, setOf("ev1", "ev2"))
        assertEquals(ImportExportTab.EXPORT, vm.importExportTab.value)
        assertEquals(setOf("ev1", "ev2"), vm.exportPreselectedIds.value)

        vm.hideImportExportSheet()
        assertNull(vm.importExportTab.value)
        assertNull(vm.exportPreselectedIds.value)
    }

    @Test
    fun scheduleSettingsSupportsManyCustomPreAlertsAndLegacyDaysList() = runBlocking {
        val guestId = LocalCalendarRepository.LOCAL_GUEST_USER_ID
        val base = SchoolScheduleSettings.defaultForUser(guestId)
        val manyDays = listOf(30, 28, 25, 21, 18, 14, 12, 10, 7, 5, 4, 3, 2, 1, 0)
        var updated = base.withDateAlertRules(
            EventCategory.EXAM,
            manyDays.map { com.example.model.EventAlertRule.DaysBefore(it, AppTime(16, 15)) }
        )
        updated = updated.addDateAlertRule(EventCategory.EXAM, 90, AppTime(8, 0))
        updated = updated.withTimedAlertRules(
            listOf(0, 10, 15, 30, 45, 60, 120, 1440, 2880).map {
                com.example.model.EventAlertRule.MinutesBefore(it)
            }
        )

        repository.saveScheduleSettings(guestId, updated)
        val loaded = repository.observeScheduleSettings(guestId).first()

        assertTrue(loaded.examNotifyDays.length > 30)
        assertEquals(16, loaded.effectiveDateAlertRules(EventCategory.EXAM).size)
        assertTrue(loaded.effectiveDateAlertRules(EventCategory.EXAM).any { it.days == 90 && it.time == AppTime(8, 0) })
        assertEquals(9, loaded.effectiveTimedAlertRules().size)
    }
}
