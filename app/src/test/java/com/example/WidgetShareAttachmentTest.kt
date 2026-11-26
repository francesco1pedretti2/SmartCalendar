package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventAttachment
import com.example.model.EventCategory
import com.example.ui.EventShareHelper
import com.example.widget.SmartCalendarWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetShareAttachmentTest {

    @Test
    fun attachmentEncodeDecodeAndSizeFormattingWork() {
        val items = listOf(
            EventAttachment(
                id = "a1",
                name = "appunti_storia.pdf",
                mimeType = "application/pdf",
                localPath = "a1_appunti_storia.pdf",
                sizeBytes = 2048L
            ),
            EventAttachment(
                id = "a2",
                name = "lavagna.jpg",
                mimeType = "image/jpeg",
                localPath = "a2_lavagna.jpg",
                sizeBytes = 1572864L
            )
        )
        assertFalse(items[0].isImage)
        assertTrue(items[1].isImage)
        assertEquals("2 KB", items[0].formattedSize())
        assertEquals("1.5 MB", items[1].formattedSize())

        val encoded = EventAttachment.encodeList(items)
        assertNotNull(encoded)
        val decoded = EventAttachment.decodeList(encoded)
        assertEquals(items, decoded)

        assertNull(EventAttachment.encodeList(emptyList()))
        assertEquals(emptyList<EventAttachment>(), EventAttachment.decodeList(null))
    }

    @Test
    fun shareHelperFormatsSingleAndMultipleEventsChronologically() {
        val attJson = EventAttachment.encodeList(
            listOf(EventAttachment("id1", "scheda.pdf", "application/pdf", "id1_scheda.pdf", 512L))
        )
        val fixedEvent = CalendarEvent(
            id = "e1",
            title = "Dentista",
            category = EventCategory.GENERAL.name,
            startDate = "2026-11-24",
            endDate = "2026-11-24",
            allDay = false,
            startTime = "17:00",
            endTime = null,
            notes = "Portare tessera",
            attachments = attJson
        )
        val singleText = EventShareHelper.formatSingleEvent(fixedEvent)
        assertTrue(singleText.contains("Dentista"))
        assertTrue(singleText.contains("Orario: 17:00"))
        assertFalse(singleText.contains("18:00"))
        assertTrue(singleText.contains("scheda.pdf"))
        assertTrue(singleText.contains("Portare tessera"))

        val earlier = CalendarEvent(
            id = "e2",
            title = "Verifica di Latino",
            category = EventCategory.EXAM.name,
            startDate = "2026-11-20",
            endDate = "2026-11-20",
            allDay = false,
            startTime = "09:00",
            endTime = "10:00"
        )
        val multiText = EventShareHelper.formatMultipleEvents(listOf(fixedEvent, earlier))
        val idxEarlier = multiText.indexOf("Verifica di Latino")
        val idxLater = multiText.indexOf("Dentista")
        assertTrue(idxEarlier in 0 until idxLater)
        assertTrue(multiText.contains("09:00–10:00"))
        assertTrue(multiText.contains("alle 17:00"))
    }

    @Test
    fun widgetUpcomingItemsExcludeCompletedAndPastAndSortChronologically() {
        val today = AppDate(2026, 11, 18)
        val events = listOf(
            CalendarEvent(
                id = "past",
                title = "Evento passato",
                startDate = "2026-11-17",
                endDate = "2026-11-17",
                allDay = true
            ),
            CalendarEvent(
                id = "done",
                title = "Compito completato",
                category = EventCategory.HOMEWORK.name,
                startDate = "2026-11-18",
                endDate = "2026-11-18",
                allDay = true,
                completed = true
            ),
            CalendarEvent(
                id = "later",
                title = "Interrogazione Filosofia",
                category = EventCategory.EXAM.name,
                startDate = "2026-11-19",
                endDate = "2026-11-19",
                allDay = false,
                startTime = "10:00"
            ),
            CalendarEvent(
                id = "todayEv",
                title = "Allenamento",
                category = EventCategory.GENERAL.name,
                startDate = "2026-11-18",
                endDate = "2026-11-18",
                allDay = false,
                startTime = "17:30"
            )
        )

        val upcoming = SmartCalendarWidgetProvider.buildUpcomingItems(events, today)
        assertEquals(2, upcoming.size)
        assertEquals("Allenamento", upcoming[0].title)
        assertTrue(upcoming[0].subtitle.startsWith("Oggi · Ore 17:30"))
        assertEquals("Interrogazione Filosofia", upcoming[1].title)
        assertTrue(upcoming[1].subtitle.startsWith("Domani · Ore 10:00"))
    }

    @Test
    fun widgetCachedItemsRecomputeLabelsWhenDayChanges() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val baseToday = AppDate.today()
        val nextDay = baseToday.plusDays(1)
        val events = listOf(
            CalendarEvent(
                id = "d_today",
                title = "Evento di ieri",
                category = EventCategory.GENERAL.name,
                startDate = baseToday.toIsoString(),
                endDate = baseToday.toIsoString(),
                allDay = true
            ),
            CalendarEvent(
                id = "d_next",
                title = "Verifica di domani",
                category = EventCategory.EXAM.name,
                startDate = nextDay.toIsoString(),
                endDate = nextDay.toIsoString(),
                allDay = false,
                startTime = "09:00"
            )
        )

        SmartCalendarWidgetProvider.syncFromEvents(context, events)

        val itemsOnBase = SmartCalendarWidgetProvider.loadCachedItems(context, baseToday)
        assertTrue(itemsOnBase.any { it.title == "Evento di ieri" && it.subtitle.startsWith("Oggi ·") })
        val examOnBase = itemsOnBase.first { it.title == "Verifica di domani" }
        assertTrue(examOnBase.subtitle.startsWith("Domani · Ore 09:00"))

        val itemsOnNextDay = SmartCalendarWidgetProvider.loadCachedItems(context, nextDay)
        assertFalse(itemsOnNextDay.any { it.title == "Evento di ieri" })
        val examOnNextDay = itemsOnNextDay.first { it.title == "Verifica di domani" }
        assertTrue(examOnNextDay.subtitle.startsWith("Oggi · Ore 09:00"))
    }
}
