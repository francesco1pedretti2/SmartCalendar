package com.example.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.AttachmentStorage
import com.example.model.CalendarEvent
import com.example.model.EventCategory

object EventShareHelper {

    fun formatSingleEvent(event: CalendarEvent): String = buildString {
        val badge = when (event.categoryEnum) {
            EventCategory.EXAM -> "Verifica / Interrogazione"
            EventCategory.HOMEWORK -> "Compito"
            EventCategory.BIRTHDAY -> "Compleanno"
            EventCategory.GENERAL -> "Evento"
        }
        append("$badge: ${event.title}")
        append("\nData: ")
        if (event.isMultiDay) {
            append("dal ${event.startAppDate.formatItalianShort()} al ${event.endAppDate.formatItalianShort()}")
        } else {
            append(event.startAppDate.formatItalianFull())
        }
        if (!event.allDay && event.startTime != null) {
            append("\nOrario: ")
            if (event.endTime != null) {
                append("${event.startTime} – ${event.endTime}")
            } else {
                append(event.startTime)
            }
        } else if (event.allDay) {
            append("\nDurata: Tutto il giorno")
        }
        if (!event.recurrenceLabel.isNullOrBlank()) {
            append("\nRipetizione: ${event.recurrenceLabel}")
        }
        if (!event.notes.isNullOrBlank()) {
            append("\nNote: ${event.notes}")
        }
        val atts = event.parsedAttachments()
        if (atts.isNotEmpty()) {
            append("\nAllegati: ${atts.joinToString(", ") { it.name }}")
        }
        append("\n— Condiviso da SmartCalendar")
    }

    fun formatMultipleEvents(events: List<CalendarEvent>): String {
        val sorted = events.sortedWith(
            compareBy<CalendarEvent> { it.startDate }
                .thenByDescending { it.allDay }
                .thenBy { it.startTime ?: "00:00" }
        )
        return buildString {
            append("Impegni SmartCalendar (${sorted.size}):\n")
            sorted.forEachIndexed { idx, ev ->
                append("\n${idx + 1}. [${ev.categoryEnum.labelItalian}] ${ev.title}")
                append(" — ")
                if (ev.isMultiDay) {
                    append("${ev.startAppDate.formatItalianShort()}–${ev.endAppDate.formatItalianShort()}")
                } else {
                    append(ev.startAppDate.formatItalianShort())
                }
                if (!ev.allDay && ev.startTime != null) {
                    if (ev.endTime != null) {
                        append(" (${ev.startTime}–${ev.endTime})")
                    } else {
                        append(" alle ${ev.startTime}")
                    }
                }
                if (!ev.notes.isNullOrBlank()) {
                    append("\n   Note: ${ev.notes}")
                }
            }
            append("\n\n— Condiviso da SmartCalendar")
        }
    }

    fun shareEvent(context: Context, event: CalendarEvent) {
        val text = formatSingleEvent(event)
        val attachmentUris = event.parsedAttachments()
            .mapNotNull { att ->
                val uri = AttachmentStorage.getShareableUri(context, att)
                if (uri != null) uri to att.mimeType else null
            }

        val shareIntent = when {
            attachmentUris.size == 1 -> {
                val (uri, mime) = attachmentUris.first()
                Intent(Intent.ACTION_SEND).apply {
                    type = mime.ifBlank { "*/*" }
                    putExtra(Intent.EXTRA_SUBJECT, event.title)
                    putExtra(Intent.EXTRA_TEXT, text)
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newRawUri(event.title, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            attachmentUris.size > 1 -> {
                val uris = ArrayList<Uri>(attachmentUris.map { it.first })
                val clip = ClipData.newRawUri(event.title, uris.first()).apply {
                    uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                }
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putExtra(Intent.EXTRA_SUBJECT, event.title)
                    putExtra(Intent.EXTRA_TEXT, text)
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    clipData = clip
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            else -> {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, event.title)
                    putExtra(Intent.EXTRA_TEXT, text)
                }
            }
        }

        val chooser = Intent.createChooser(shareIntent, "Condividi evento").apply {
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    fun shareEventsBatch(context: Context, events: List<CalendarEvent>) {
        if (events.isEmpty()) return
        if (events.size == 1) {
            shareEvent(context, events.first())
            return
        }
        val text = formatMultipleEvents(events)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Impegni SmartCalendar")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(shareIntent, "Condividi ${events.size} eventi").apply {
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }
}
