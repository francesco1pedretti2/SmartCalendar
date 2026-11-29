package com.example.domain

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.StudyFocusSession
import com.example.data.StudyToolsStore
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.SchoolScheduleSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

enum class PdfReportType(
    val titleItalian: String,
    val subtitleItalian: String,
    val suggestedFileName: String
) {
    GRADES_REPORT(
        titleItalian = "Pagella e Medie",
        subtitleItalian = "Riepilogo voti, medie per materia, obiettivi e ore Focus",
        suggestedFileName = "smartcalendar_pagella_medie.pdf"
    ),
    TIMETABLE_REPORT(
        titleItalian = "Orario Settimanale e Zaino",
        subtitleItalian = "Lezioni giorno per giorno, orari e materiali richiesti",
        suggestedFileName = "smartcalendar_orario_scolastico.pdf"
    ),
    EVENTS_REPORT(
        titleItalian = "Agenda Impegni e Verifiche",
        subtitleItalian = "Prossime verifiche, compiti ed eventi in programma",
        suggestedFileName = "smartcalendar_agenda_impegni.pdf"
    )
}

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 38f
    private const val MARGIN_TOP = 42f
    private const val MARGIN_BOTTOM = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_H * 2)

    suspend fun generateReportFile(
        context: Context,
        type: PdfReportType,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        focusSessions: List<StudyFocusSession>,
        today: AppDate
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportsDir, type.suggestedFileName)
            val doc = buildPdfDocument(type, events, schedule, focusSessions, today)
            try {
                FileOutputStream(outFile).use { stream ->
                    doc.writeTo(stream)
                }
            } finally {
                doc.close()
            }
            outFile
        }
    }

    suspend fun writeReportToUri(
        context: Context,
        uri: Uri,
        type: PdfReportType,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        focusSessions: List<StudyFocusSession>,
        today: AppDate
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = buildPdfDocument(type, events, schedule, focusSessions, today)
            try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    doc.writeTo(stream)
                } ?: throw IllegalStateException("Impossibile scrivere sul file selezionato.")
            } finally {
                doc.close()
            }
        }
    }

    fun sharePdfFile(context: Context, file: File, reportTitle: String): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            setType("application/pdf")
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "SmartCalendar · $reportTitle")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Condividi Report PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun buildPdfDocument(
        type: PdfReportType,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        focusSessions: List<StudyFocusSession>,
        today: AppDate
    ): PdfDocument {
        val doc = PdfDocument()
        val writer = PdfPageWriter(doc, type.titleItalian, today)

        when (type) {
            PdfReportType.GRADES_REPORT -> writeGradesSection(writer, events, schedule, focusSessions, today)
            PdfReportType.TIMETABLE_REPORT -> writeTimetableSection(writer, schedule)
            PdfReportType.EVENTS_REPORT -> writeEventsSection(writer, events, today)
        }

        writer.finish()
        return doc
    }

    private fun writeGradesSection(
        writer: PdfPageWriter,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        focusSessions: List<StudyFocusSession>,
        today: AppDate
    ) {
        val overview = StudyStatsCalculator.computeGradesOverview(events, schedule)
        val focusStats = StudyToolsStore.aggregateFocusStats(focusSessions, today)

        val overallText = overview.overallAverage?.let {
            String.format(Locale.ITALIAN, "%.2f", it)
        } ?: "—"
        writer.drawSummaryBox(
            headline = "Media Generale: $overallText",
            subline = "${overview.totalGradedCount} voti registrati · ${overview.subjectSummaries.size} materie · ${focusStats.totalMinutes} min di studio Focus"
        )

        if (overview.subjectSummaries.isEmpty()) {
            writer.drawParagraph("Nessun voto registrato finora. Aggiungi i voti dalle verifiche in SmartCalendar.")
            return
        }

        writer.drawSectionHeading("Medie per Materia e Obiettivi")
        overview.subjectSummaries.forEach { summary ->
            val avgStr = String.format(Locale.ITALIAN, "%.2f", summary.average)
            val targetStr = CalendarEvent.formatItalianGrade(summary.targetAverage)
            val votesLine = summary.gradedEvents.joinToString(", ") { ev ->
                val g = ev.formattedGrade().orEmpty()
                "$g (${ev.startAppDate.formatItalianShort()})"
            }
            writer.drawCardBlock(
                title = "${summary.subject} · Media $avgStr (Obiettivo $targetStr)",
                line1 = summary.statusMessage,
                line2 = "Voti: $votesLine",
                accentHex = if (summary.average >= summary.targetAverage) "#00897B" else "#D84315"
            )
        }

        if (focusStats.minutesBySubject.isNotEmpty()) {
            writer.drawSectionHeading("Ore di Studio Focus per Materia")
            focusStats.minutesBySubject.forEach { (subject, mins) ->
                val hours = mins / 60
                val rem = mins % 60
                val fmt = if (hours > 0) "${hours}h ${rem}m" else "${mins} min"
                writer.drawBullet("$subject: $fmt")
            }
        }
    }

    private fun writeTimetableSection(
        writer: PdfPageWriter,
        schedule: SchoolScheduleSettings
    ) {
        val lessons = schedule.parsedLessons()
        val enabledDays = schedule.allDays().count { it.enabled }
        writer.drawSummaryBox(
            headline = "Orario Settimanale (${lessons.size} lezioni)",
            subline = "$enabledDays giorni scolastici attivi · Notifica check-in ore ${String.format("%02d:%02d", schedule.reminderHour, schedule.reminderMinute)}"
        )

        val dayNames = mapOf(
            1 to "Lunedì",
            2 to "Martedì",
            3 to "Mercoledì",
            4 to "Giovedì",
            5 to "Venerdì",
            6 to "Sabato",
            7 to "Domenica"
        )

        (1..7).forEach { dow ->
            val daySched = schedule.daySchedule(dow)
            val dayLessons = lessons.filter { it.dayOfWeek == dow }
            if (!daySched.enabled && dayLessons.isEmpty()) return@forEach

            val dayTitle = dayNames[dow].orEmpty()
            val windowInfo = if (daySched.enabled) "${daySched.startTime} – ${daySched.endTime}" else "Giorno libero"
            writer.drawSectionHeading("$dayTitle ($windowInfo)")

            if (dayLessons.isEmpty()) {
                writer.drawParagraph("Nessuna materia specifica configurata per questo giorno.")
            } else {
                dayLessons.forEach { l ->
                    val roomStr = if (l.room.isNotBlank()) " · Aula ${l.room}" else ""
                    val matStr = if (l.materials.isNotBlank()) " · Zaino: ${l.materials}" else ""
                    writer.drawCardBlock(
                        title = "${l.startTime}–${l.endTime} · ${l.subject}",
                        line1 = "Orario lezione$roomStr",
                        line2 = matStr.removePrefix(" · ").ifBlank { "Materiale standard" },
                        accentHex = "#1E88E5"
                    )
                }
            }
        }
    }

    private fun writeEventsSection(
        writer: PdfPageWriter,
        events: List<CalendarEvent>,
        today: AppDate
    ) {
        val upcoming = events.filter { !it.completed && it.endAppDate >= today }
            .sortedWith(
                compareBy<CalendarEvent> { it.startDate }
                    .thenByDescending { it.allDay }
                    .thenBy { it.startTime ?: "00:00" }
            )
        val examsCount = upcoming.count { it.categoryEnum == com.example.model.EventCategory.EXAM }
        val homeworkCount = upcoming.count { it.categoryEnum == com.example.model.EventCategory.HOMEWORK }

        writer.drawSummaryBox(
            headline = "Agenda Prossimi Impegni (${upcoming.size})",
            subline = "$examsCount verifiche · $homeworkCount compiti · Aggiornato al ${today.formatItalianFull()}"
        )

        if (upcoming.isEmpty()) {
            writer.drawParagraph("Nessun evento o compito imminente in calendario.")
            return
        }

        val grouped = upcoming.groupBy { it.startAppDate }
        grouped.forEach { (date, dayEvents) ->
            writer.drawSectionHeading(date.formatItalianFull())
            dayEvents.forEach { ev ->
                val timeStr = when {
                    ev.isMultiDay -> "Dal ${ev.startAppDate.formatItalianShort()} al ${ev.endAppDate.formatItalianShort()}"
                    ev.allDay -> "Tutto il giorno"
                    ev.startTime != null && ev.endTime != null -> "${ev.startTime} – ${ev.endTime}"
                    ev.startTime != null -> "Ore ${ev.startTime}"
                    else -> "Tutto il giorno"
                }
                val sub = ev.effectiveSubject()?.let { " · $it" }.orEmpty()
                val notesStr = ev.notes?.trim()?.take(110).orEmpty()
                val accent = when (ev.categoryEnum) {
                    com.example.model.EventCategory.EXAM -> "#E53935"
                    com.example.model.EventCategory.HOMEWORK -> "#FB8C00"
                    com.example.model.EventCategory.BIRTHDAY -> "#EC407A"
                    com.example.model.EventCategory.GENERAL -> "#1E88E5"
                }
                writer.drawCardBlock(
                    title = "${ev.categoryEnum.labelItalian.uppercase()}$sub · ${ev.title}",
                    line1 = timeStr,
                    line2 = notesStr.ifBlank { ev.effectiveAlertSummary(SchoolScheduleSettings()) },
                    accentHex = accent
                )
            }
        }
    }

    private class PdfPageWriter(
        private val doc: PdfDocument,
        private val reportTitle: String,
        private val today: AppDate
    ) {
        private var pageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        private var canvas: android.graphics.Canvas? = null
        private var cursorY = MARGIN_TOP

        private val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.FILL
        }
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val summaryBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EFF6FF")
            style = Paint.Style.FILL
        }
        private val summaryBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3B82F6")
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }
        private val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        private val cardTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val accentStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        init {
            startNewPage()
        }

        private fun startNewPage() {
            finishCurrentPage()
            pageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = doc.startPage(pageInfo)
            currentPage = page
            val c = page.canvas
            canvas = c

            // Top dark branded header bar
            c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 66f, headerBgPaint)
            c.drawText("SmartCalendar · $reportTitle", MARGIN_H, 32f, titlePaint)
            c.drawText("Generato il ${today.formatItalianFull()} · Pagina $pageNumber", MARGIN_H, 50f, subtitlePaint)
            cursorY = 86f
        }

        private fun finishCurrentPage() {
            val page = currentPage ?: return
            val c = canvas
            if (c != null) {
                c.drawText(
                    "SmartCalendar Report · Uso personale",
                    MARGIN_H,
                    PAGE_HEIGHT - 20f,
                    mutedPaint
                )
            }
            doc.finishPage(page)
            currentPage = null
            canvas = null
        }

        private fun ensureSpace(heightNeeded: Float) {
            if (cursorY + heightNeeded > PAGE_HEIGHT - MARGIN_BOTTOM) {
                startNewPage()
            }
        }

        fun drawSummaryBox(headline: String, subline: String) {
            val boxH = 48f
            ensureSpace(boxH + 12f)
            val c = canvas ?: return
            val left = MARGIN_H
            val right = PAGE_WIDTH - MARGIN_H
            val top = cursorY
            val bottom = top + boxH
            c.drawRoundRect(left, top, right, bottom, 8f, 8f, summaryBgPaint)
            c.drawRoundRect(left, top, right, bottom, 8f, 8f, summaryBorderPaint)
            c.drawText(ellipsize(headline, 78), left + 12f, top + 20f, cardTitlePaint)
            c.drawText(ellipsize(subline, 92), left + 12f, top + 36f, bodyPaint)
            cursorY = bottom + 14f
        }

        fun drawSectionHeading(text: String) {
            ensureSpace(26f)
            val c = canvas ?: return
            c.drawText(ellipsize(text, 75), MARGIN_H, cursorY + 14f, sectionPaint)
            cursorY += 24f
        }

        fun drawParagraph(text: String) {
            ensureSpace(20f)
            val c = canvas ?: return
            c.drawText(ellipsize(text, 95), MARGIN_H, cursorY + 11f, bodyPaint)
            cursorY += 18f
        }

        fun drawBullet(text: String) {
            ensureSpace(16f)
            val c = canvas ?: return
            c.drawText("• ${ellipsize(text, 92)}", MARGIN_H + 6f, cursorY + 11f, bodyPaint)
            cursorY += 16f
        }

        fun drawCardBlock(title: String, line1: String, line2: String, accentHex: String) {
            val cardH = 52f
            ensureSpace(cardH + 8f)
            val c = canvas ?: return
            val left = MARGIN_H
            val right = PAGE_WIDTH - MARGIN_H
            val top = cursorY
            val bottom = top + cardH
            c.drawRoundRect(left, top, right, bottom, 6f, 6f, cardBgPaint)
            c.drawRoundRect(left, top, right, bottom, 6f, 6f, cardBorderPaint)
            accentStripePaint.color = runCatching { Color.parseColor(accentHex) }.getOrDefault(Color.BLUE)
            c.drawRoundRect(left, top, left + 4f, bottom, 4f, 4f, accentStripePaint)

            c.drawText(ellipsize(title, 76), left + 12f, top + 16f, cardTitlePaint)
            c.drawText(ellipsize(line1, 88), left + 12f, top + 31f, bodyPaint)
            c.drawText(ellipsize(line2, 92), left + 12f, top + 44f, mutedPaint)
            cursorY = bottom + 8f
        }

        fun finish() {
            finishCurrentPage()
        }

        private fun ellipsize(raw: String, maxChars: Int): String {
            val clean = raw.replace('\n', ' ').trim()
            return if (clean.length <= maxChars) clean else clean.take(maxChars - 1) + "…"
        }
    }
}
