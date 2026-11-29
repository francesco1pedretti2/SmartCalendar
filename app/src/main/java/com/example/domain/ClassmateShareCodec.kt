package com.example.domain

import com.example.data.FlashcardItem
import com.example.data.StudyNoteItem
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolLesson
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

sealed interface SharePackage {
    val summaryTitle: String
    val summarySubtitle: String

    data class Timetable(val lessons: List<SchoolLesson>) : SharePackage {
        override val summaryTitle: String
            get() = "Orario settimanale (${lessons.size} lezioni)"
        override val summarySubtitle: String
            get() = lessons.map { it.subject }.distinct().take(5).joinToString(", ")
    }

    data class Events(val drafts: List<ParsedEventDraft>) : SharePackage {
        override val summaryTitle: String
            get() = "${drafts.size} ${if (drafts.size == 1) "impegno" else "impegni"} da importare"
        override val summarySubtitle: String
            get() = drafts.take(4).joinToString(" · ") { "${it.startDate.formatItalianShort()}: ${it.title}" }
    }

    data class StudyNote(
        val subject: String,
        val title: String,
        val rawContent: String,
        val summaryPoints: List<String>,
        val flashcards: List<FlashcardItem>
    ) : SharePackage {
        override val summaryTitle: String
            get() = "Appunto: $title ($subject)"
        override val summarySubtitle: String
            get() = "${summaryPoints.size} punti chiave · ${flashcards.size} flashcard"
    }
}

object ClassmateShareCodec {

    const val PREFIX = "SC1:"
    private const val MAX_DECOMPRESSED_BYTES = 32 * 1024

    fun encodeTimetable(lessons: List<SchoolLesson>): String {
        val clean = SchoolLesson.normalizeAndSort(lessons).take(45)
        val raw = buildString {
            append("T\n")
            clean.forEach { l ->
                append(l.dayOfWeek).append('\t')
                append(esc(l.startTime)).append('\t')
                append(esc(l.endTime)).append('\t')
                append(esc(l.subject.take(45))).append('\t')
                append(esc(l.room.take(24))).append('\t')
                append(esc(l.materials.take(60))).append('\n')
            }
        }
        return PREFIX + compressAndBase64(raw)
    }

    fun encodeEvents(events: List<CalendarEvent>, limit: Int = 18): String {
        val sorted = events
            .filter { !it.completed }
            .sortedWith(compareBy<CalendarEvent> { it.startDate }.thenBy { it.startTime ?: "00:00" })
            .take(limit)
        val raw = buildString {
            append("E\n")
            sorted.forEach { ev ->
                append(esc(ev.title.take(80))).append('\t')
                append(ev.categoryEnum.name).append('\t')
                append(ev.startDate).append('\t')
                append(ev.endDate).append('\t')
                append(if (ev.allDay) "1" else "0").append('\t')
                append(esc(ev.startTime.orEmpty())).append('\t')
                append(esc(ev.endTime.orEmpty())).append('\t')
                append(esc(ev.subject.orEmpty().take(40))).append('\t')
                append(esc(ev.notes.orEmpty().take(120))).append('\n')
            }
        }
        return PREFIX + compressAndBase64(raw)
    }

    fun encodeStudyNote(note: StudyNoteItem): String {
        val raw = buildString {
            append("N\n")
            append(esc(note.subject.take(50))).append('\t')
            append(esc(note.title.take(100))).append('\t')
            append(esc(note.rawContent.take(800))).append('\n')
            note.summaryPoints.take(8).forEach { pt ->
                append("P\t").append(esc(pt.take(180))).append('\n')
            }
            note.flashcards.take(12).forEach { fc ->
                append("F\t").append(esc(fc.front.take(160))).append('\t').append(esc(fc.back.take(240))).append('\n')
            }
        }
        return PREFIX + compressAndBase64(raw)
    }

    fun extractTokenFromText(input: String): String? {
        val idx = input.indexOf(PREFIX)
        if (idx < 0) return null
        val tail = input.substring(idx)
        val endIdx = tail.indexOfFirst { it.isWhitespace() }
        return if (endIdx < 0) tail.trim() else tail.substring(0, endIdx).trim()
    }

    fun decode(rawInput: String): Result<SharePackage> = runCatching {
        val token = extractTokenFromText(rawInput)
            ?: throw IllegalArgumentException("Nessun codice SmartCalendar (SC1:...) trovato.")
        val encodedBody = token.removePrefix(PREFIX)
        val payload = decompressFromBase64(encodedBody)
        val lines = payload.lines().filter { it.isNotBlank() }
        val kind = lines.firstOrNull()?.trim()
            ?: throw IllegalArgumentException("Pacchetto vuoto o danneggiato.")

        when (kind) {
            "T" -> {
                val lessons = lines.drop(1).mapIndexedNotNull { idx, line ->
                    val cols = splitTabs(line)
                    if (cols.size < 4) return@mapIndexedNotNull null
                    val day = cols[0].toIntOrNull()?.coerceIn(1, 7) ?: return@mapIndexedNotNull null
                    val start = AppTime.parse(unesc(cols[1]))?.formatHHmm() ?: return@mapIndexedNotNull null
                    val end = AppTime.parse(unesc(cols[2]))?.formatHHmm() ?: return@mapIndexedNotNull null
                    val subject = unesc(cols[3]).trim()
                    if (subject.isBlank()) return@mapIndexedNotNull null
                    val room = unesc(cols.getOrNull(4).orEmpty())
                    val materials = unesc(cols.getOrNull(5).orEmpty())
                    SchoolLesson(
                        id = "qr_lsn_${day}_${start}_$idx",
                        dayOfWeek = day,
                        startTime = start,
                        endTime = end,
                        subject = subject,
                        room = room,
                        materials = materials
                    )
                }
                if (lessons.isEmpty()) throw IllegalArgumentException("Orario QR vuoto o non valido.")
                SharePackage.Timetable(SchoolLesson.normalizeAndSort(lessons))
            }
            "E" -> {
                val drafts = lines.drop(1).mapNotNull { line ->
                    val cols = splitTabs(line)
                    if (cols.size < 5) return@mapNotNull null
                    val title = unesc(cols[0]).trim()
                    if (title.isBlank()) return@mapNotNull null
                    val cat = EventCategory.fromRaw(cols[1])
                    val startDate = AppDate.parseIso(cols[2]) ?: return@mapNotNull null
                    val endDateRaw = AppDate.parseIso(cols[3]) ?: startDate
                    val endDate = if (endDateRaw >= startDate) endDateRaw else startDate
                    val allDay = cols[4] == "1"
                    val startTime = if (allDay) null else AppTime.parse(unesc(cols.getOrNull(5).orEmpty()))
                    val endTime = if (allDay) null else AppTime.parse(unesc(cols.getOrNull(6).orEmpty()))
                    val subject = unesc(cols.getOrNull(7).orEmpty()).takeIf { it.isNotBlank() }
                    val notes = unesc(cols.getOrNull(8).orEmpty())
                    ParsedEventDraft(
                        title = title,
                        category = cat,
                        startDate = startDate,
                        endDate = endDate,
                        allDay = allDay || cat == EventCategory.BIRTHDAY,
                        startTime = startTime,
                        endTime = endTime,
                        notes = notes,
                        subject = subject
                    )
                }
                if (drafts.isEmpty()) throw IllegalArgumentException("Nessun evento valido trovato nel codice.")
                SharePackage.Events(drafts)
            }
            "N" -> {
                val headerCols = splitTabs(lines.getOrNull(1).orEmpty())
                if (headerCols.size < 2) throw IllegalArgumentException("Appunto non valido.")
                val subject = unesc(headerCols[0]).ifBlank { "Generale" }
                val title = unesc(headerCols[1]).ifBlank { "Appunto condiviso" }
                val rawContent = unesc(headerCols.getOrNull(2).orEmpty())
                val points = mutableListOf<String>()
                val flashcards = mutableListOf<FlashcardItem>()
                lines.drop(2).forEachIndexed { idx, line ->
                    val cols = splitTabs(line)
                    when (cols.firstOrNull()) {
                        "P" -> {
                            val pt = unesc(cols.getOrNull(1).orEmpty()).trim()
                            if (pt.isNotBlank()) points += pt
                        }
                        "F" -> {
                            val front = unesc(cols.getOrNull(1).orEmpty()).trim()
                            val back = unesc(cols.getOrNull(2).orEmpty()).trim()
                            if (front.isNotBlank() && back.isNotBlank()) {
                                flashcards += FlashcardItem(
                                    id = "qr_fc_${System.currentTimeMillis()}_$idx",
                                    front = front,
                                    back = back,
                                    mastered = false
                                )
                            }
                        }
                    }
                }
                SharePackage.StudyNote(
                    subject = subject,
                    title = title,
                    rawContent = rawContent,
                    summaryPoints = points,
                    flashcards = flashcards
                )
            }
            else -> throw IllegalArgumentException("Formato codice non riconosciuto.")
        }
    }

    private fun compressAndBase64(text: String): String {
        val inputBytes = text.toByteArray(StandardCharsets.UTF_8)
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(inputBytes)
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) {
            val count = deflater.deflate(buf)
            if (count > 0) out.write(buf, 0, count)
        }
        deflater.end()
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    private fun decompressFromBase64(encoded: String): String {
        val compressed = Base64.getUrlDecoder().decode(encoded)
        val inflater = Inflater()
        inflater.setInput(compressed)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        try {
            var total = 0
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    total += count
                    if (total > MAX_DECOMPRESSED_BYTES) {
                        throw IllegalArgumentException("Pacchetto troppo grande.")
                    }
                    out.write(buf, 0, count)
                }
            }
        } finally {
            inflater.end()
        }
        return out.toString(StandardCharsets.UTF_8.name())
    }

    private fun esc(s: String): String = buildString(s.length) {
        s.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                '\r' -> Unit
                else -> append(ch)
            }
        }
    }

    private fun unesc(s: String): String = buildString(s.length) {
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    '\\' -> { append('\\'); i += 2 }
                    't' -> { append('\t'); i += 2 }
                    'n' -> { append('\n'); i += 2 }
                    else -> { append(ch); i += 1 }
                }
            } else {
                append(ch)
                i += 1
            }
        }
    }

    private fun splitTabs(line: String): List<String> = line.split('\t')
}
