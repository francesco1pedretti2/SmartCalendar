package com.example

import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.example.notifications.ActiveNotificationRecord
import com.example.notifications.NotificationHelper
import com.example.notifications.SchoolReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationActionsTest {

    @Test
    fun buildAlarmSpecsAttachesEventIdOnlyToEventReminders() {
        val today = AppDate(2026, 11, 20)
        val examDate = AppDate(2026, 11, 25)
        val hwDate = AppDate(2026, 11, 23)
        val schedule = SchoolScheduleSettings.defaultForUser("u1")
        val events = listOf(
            CalendarEvent(
                id = "ev_exam_1",
                title = "Verifica Storia",
                category = EventCategory.EXAM.name,
                startDate = examDate.toIsoString(),
                endDate = examDate.toIsoString(),
                allDay = true
            ),
            CalendarEvent(
                id = "ev_hw_2",
                title = "Esercizi Inglese",
                category = EventCategory.HOMEWORK.name,
                startDate = hwDate.toIsoString(),
                endDate = hwDate.toIsoString(),
                allDay = true
            )
        )

        val specs = SchoolReminderScheduler.buildAlarmSpecs(
            events = events,
            schedule = schedule,
            now = today.toCalendar(8, 0).timeInMillis,
            today = today
        )

        val examSpecs = specs.filter { it.channelId == NotificationHelper.CHANNEL_EXAM }
        val hwSpecs = specs.filter { it.channelId == NotificationHelper.CHANNEL_HOMEWORK }
        val checkInSpecs = specs.filter { it.channelId == NotificationHelper.CHANNEL_CHECKIN }
        val digestSpecs = specs.filter { it.channelId == NotificationHelper.CHANNEL_DIGEST }

        assertTrue(examSpecs.isNotEmpty())
        assertTrue(examSpecs.all { it.eventId == "ev_exam_1" })
        assertTrue(hwSpecs.isNotEmpty())
        assertTrue(hwSpecs.all { it.eventId == "ev_hw_2" })
        assertTrue(checkInSpecs.all { it.eventId.isEmpty() })
        assertTrue(digestSpecs.all { it.eventId.isEmpty() })
    }

    @Test
    fun snoozeCompleteDismissAndAlarmRequestCodesAreAllDisjoint() {
        assertEquals(15L * 60L * 1000L, SchoolReminderScheduler.SNOOZE_DELAY_MILLIS)

        val sampleNotifIds = listOf(9001, 9002, 9003, 10000, 123456, 799999)
        sampleNotifIds.forEach { notifId ->
            val snoozeAction = NotificationHelper.snoozeActionRequestCode(notifId)
            val completeAction = NotificationHelper.completeActionRequestCode(notifId)
            val dismissAction = NotificationHelper.dismissActionRequestCode(notifId)
            val snoozeAlarm = SchoolReminderScheduler.snoozeAlarmRequestCode(notifId)

            val codes = setOf(notifId, snoozeAction, completeAction, dismissAction, snoozeAlarm)
            assertEquals(5, codes.size)
        }
    }

    @Test
    fun filterValidActiveNotificationsDropsExpiredAndDeduplicatesById() {
        val now = 1_700_000_000_000L
        val eightDaysAgo = now - (8L * 24L * 60L * 60L * 1000L)
        val records = listOf(
            ActiveNotificationRecord(101, NotificationHelper.CHANNEL_EXAM, "Old", "Expired", false, "", "e1", eightDaysAgo),
            ActiveNotificationRecord(102, NotificationHelper.CHANNEL_EXAM, "Verifica", "Domani", false, "2026-11-29", "e2", now - 60_000L),
            ActiveNotificationRecord(102, NotificationHelper.CHANNEL_EXAM, "Verifica Dup", "Domani", false, "2026-11-29", "e2", now - 30_000L),
            ActiveNotificationRecord(103, NotificationHelper.CHANNEL_HOMEWORK, "Compito", "Oggi", false, "2026-11-28", "e3", now - 10_000L)
        )

        val filtered = SchoolReminderScheduler.filterValidActiveNotifications(records, now)
        assertEquals(2, filtered.size)
        assertEquals(listOf(102, 103), filtered.map { it.notificationId })
    }
}
