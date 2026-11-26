package com.example.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

enum class EventCategory(
    val labelItalian: String,
    val reminderSummary: String
) {
    GENERAL("Evento", "Promemoria prima dell'inizio"),
    BIRTHDAY("Compleanno", "Tutto il giorno · Avviso la mattina"),
    HOMEWORK("Compito", "Avviso almeno 1 giorno prima"),
    EXAM("Verifica", "Avvisi 7g, 3g e 1g prima");

    companion object {
        fun fromRaw(raw: String?): EventCategory =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

sealed interface EventAlertRule {
    data class DaysBefore(val days: Int, val time: AppTime) : EventAlertRule
    data class MinutesBefore(val minutes: Int) : EventAlertRule
    data class ExactDateTime(val date: AppDate, val time: AppTime) : EventAlertRule

    fun encode(): String = when (this) {
        is DaysBefore -> "d:${days.coerceIn(0, MAX_DAYS_BEFORE)}@${time.formatHHmm()}"
        is MinutesBefore -> "m:${minutes.coerceIn(0, MAX_MINUTES_BEFORE)}"
        is ExactDateTime -> "at:${date.toIsoString()}@${time.formatHHmm()}"
    }

    fun formatItalian(): String = when (this) {
        is DaysBefore -> {
            val dayLabel = when (days) {
                0 -> "Stesso giorno"
                1 -> "1 giorno prima"
                else -> "$days giorni prima"
            }
            "$dayLabel · ${time.formatHHmm()}"
        }
        is MinutesBefore -> SchoolScheduleSettings.formatTimedMinutesLong(minutes.toLong())
        is ExactDateTime -> "${date.formatItalianShort()} · ${time.formatHHmm()}"
    }

    companion object {
        const val MAX_DAYS_BEFORE = 365
        const val MAX_MINUTES_BEFORE = 365 * 1440 // 525,600 minutes (365 days)
        const val DEFAULT_MAX_ENCODED_LENGTH = 16000
        const val EVENT_MAX_ENCODED_LENGTH = 1500

        fun encodeList(
            rules: List<EventAlertRule>?,
            maxLength: Int = DEFAULT_MAX_ENCODED_LENGTH
        ): String? {
            if (rules == null) return null
            if (rules.isEmpty()) return "NONE"
            val sb = StringBuilder()
            for (rule in rules) {
                val token = rule.encode()
                val needed = if (sb.isEmpty()) token.length else token.length + 1
                if (sb.length + needed > maxLength) break
                if (sb.isNotEmpty()) sb.append('|')
                sb.append(token)
            }
            return if (sb.isEmpty()) "NONE" else sb.toString()
        }

        fun decodeList(raw: String?): List<EventAlertRule>? {
            if (raw.isNullOrBlank()) return null
            if (raw == "NONE") return emptyList()
            return raw.split("|").mapNotNull { token ->
                val trimmed = token.trim()
                when {
                    trimmed.startsWith("d:") -> {
                        val body = trimmed.removePrefix("d:")
                        val parts = body.split("@")
                        val days = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, MAX_DAYS_BEFORE)
                            ?: return@mapNotNull null
                        val time = AppTime.parse(parts.getOrNull(1)) ?: AppTime(8, 30)
                        DaysBefore(days, time)
                    }
                    trimmed.startsWith("m:") -> {
                        val mins = trimmed.removePrefix("m:").toIntOrNull()?.coerceIn(0, MAX_MINUTES_BEFORE)
                            ?: return@mapNotNull null
                        MinutesBefore(mins)
                    }
                    trimmed.startsWith("at:") -> {
                        val body = trimmed.removePrefix("at:")
                        val parts = body.split("@")
                        val date = parts.getOrNull(0)?.let(AppDate::parseIso) ?: return@mapNotNull null
                        val time = AppTime.parse(parts.getOrNull(1)) ?: return@mapNotNull null
                        ExactDateTime(date, time)
                    }
                    else -> null
                }
            }
        }
    }
}

@Immutable
data class EventAttachment(
    val id: String,
    val name: String,
    val mimeType: String,
    val localPath: String,
    val sizeBytes: Long = 0L
) {
    val isImage: Boolean
        get() = mimeType.startsWith("image/", ignoreCase = true)

    fun formattedSize(): String = when {
        sizeBytes <= 0L -> ""
        sizeBytes < 1024L -> "$sizeBytes B"
        sizeBytes < 1024L * 1024L -> "${(sizeBytes / 1024L).coerceAtLeast(1L)} KB"
        else -> String.format("%.1f MB", sizeBytes / (1024f * 1024f))
    }

    companion object {
        fun encodeList(items: List<EventAttachment>): String? {
            if (items.isEmpty()) return null
            val arr = JSONArray()
            items.take(6).forEach { att ->
                arr.put(
                    JSONObject().apply {
                        put("id", att.id.take(40))
                        put("n", att.name.take(80))
                        put("m", att.mimeType.take(80))
                        put("p", att.localPath.take(140))
                        put("s", att.sizeBytes.coerceAtLeast(0L))
                    }
                )
            }
            return arr.toString().take(1500)
        }

        fun decodeList(raw: String?): List<EventAttachment> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = obj.optString("n").ifBlank { "Allegato" }
                        val mime = obj.optString("m").ifBlank { "*/*" }
                        val path = obj.optString("p").takeIf { it.isNotBlank() } ?: continue
                        val size = obj.optLong("s", 0L).coerceAtLeast(0L)
                        add(EventAttachment(id = id, name = name, mimeType = mime, localPath = path, sizeBytes = size))
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Immutable
data class ChecklistItem(
    val id: String,
    val text: String,
    val done: Boolean = false
) {
    companion object {
        const val MAX_ENCODED_LENGTH = 2000

        fun encodeList(items: List<ChecklistItem>): String? {
            val clean = items.mapNotNull { item ->
                val t = item.text.trim().take(120)
                if (t.isBlank()) null else item.copy(text = t)
            }.take(20)
            if (clean.isEmpty()) return null
            val arr = JSONArray()
            for (item in clean) {
                arr.put(
                    JSONObject().apply {
                        put("i", item.id.take(24))
                        put("t", item.text)
                        put("d", item.done)
                    }
                )
            }
            val raw = arr.toString()
            if (raw.length <= MAX_ENCODED_LENGTH) return raw
            // Trim items from end until within Firestore bound
            val trimmed = JSONArray()
            for (i in 0 until arr.length()) {
                val candidate = JSONArray()
                for (j in 0..i) candidate.put(arr.getJSONObject(j))
                if (candidate.toString().length > MAX_ENCODED_LENGTH) break
                trimmed.put(arr.getJSONObject(i))
            }
            return if (trimmed.length() == 0) null else trimmed.toString()
        }

        fun decodeList(raw: String?): List<ChecklistItem> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val text = obj.optString("t").trim().takeIf { it.isNotBlank() } ?: continue
                        val id = obj.optString("i").ifBlank { "chk_$i" }
                        val done = obj.optBoolean("d", false)
                        add(ChecklistItem(id = id, text = text, done = done))
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Immutable
data class SchoolLesson(
    val id: String,
    val dayOfWeek: Int, // 1=Lun .. 7=Dom
    val startTime: String,
    val endTime: String,
    val subject: String,
    val room: String = "",
    val materials: String = ""
) {
    companion object {
        const val MAX_ENCODED_LENGTH = 16000

        fun normalizeAndSort(lessons: List<SchoolLesson>): List<SchoolLesson> =
            lessons.mapNotNull { l ->
                val cleanSub = l.subject.trim().take(50)
                if (cleanSub.isBlank()) return@mapNotNull null
                val startNorm = AppTime.parse(l.startTime)?.formatHHmm() ?: "08:15"
                val endNorm = AppTime.parse(l.endTime)?.formatHHmm()
                    ?: (AppTime.parse(startNorm)?.plusMinutes(55)?.formatHHmm() ?: "09:10")
                l.copy(
                    id = l.id.ifBlank { "lsn_${l.dayOfWeek}_${startNorm}_${cleanSub.hashCode()}" }.take(32),
                    dayOfWeek = l.dayOfWeek.coerceIn(1, 7),
                    startTime = startNorm,
                    endTime = endNorm,
                    subject = cleanSub,
                    room = l.room.trim().take(30),
                    materials = l.materials.trim().take(100)
                )
            }.sortedWith(
                compareBy<SchoolLesson> { it.dayOfWeek }
                    .thenBy { it.startTime }
                    .thenBy { it.subject }
            )

        fun encodeList(lessons: List<SchoolLesson>): String {
            val sorted = normalizeAndSort(lessons).take(90)
            if (sorted.isEmpty()) return ""
            val arr = JSONArray()
            for (l in sorted) {
                arr.put(
                    JSONObject().apply {
                        put("id", l.id)
                        put("d", l.dayOfWeek)
                        put("s", l.startTime)
                        put("e", l.endTime)
                        put("sub", l.subject)
                        if (l.room.isNotBlank()) put("r", l.room)
                        if (l.materials.isNotBlank()) put("m", l.materials)
                    }
                )
            }
            val raw = arr.toString()
            if (raw.length <= MAX_ENCODED_LENGTH) return raw
            val trimmed = JSONArray()
            for (i in 0 until arr.length()) {
                val probe = JSONArray()
                for (j in 0..i) probe.put(arr.getJSONObject(j))
                if (probe.toString().length > MAX_ENCODED_LENGTH) break
                trimmed.put(arr.getJSONObject(i))
            }
            return if (trimmed.length() == 0) "" else trimmed.toString()
        }

        fun decodeList(raw: String?): List<SchoolLesson> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                val parsed = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val sub = obj.optString("sub").trim().takeIf { it.isNotBlank() } ?: continue
                        val day = obj.optInt("d", 1).coerceIn(1, 7)
                        val start = obj.optString("s", "08:15")
                        val end = obj.optString("e", "09:15")
                        add(
                            SchoolLesson(
                                id = obj.optString("id").ifBlank { "lsn_${day}_$i" },
                                dayOfWeek = day,
                                startTime = start,
                                endTime = end,
                                subject = sub,
                                room = obj.optString("r", ""),
                                materials = obj.optString("m", "")
                            )
                        )
                    }
                }
                normalizeAndSort(parsed)
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Immutable
data class SubjectTarget(
    val subject: String,
    val targetAverage: Double
) {
    companion object {
        const val MAX_ENCODED_LENGTH = 4000

        fun encodeList(targets: List<SubjectTarget>): String {
            val clean = targets.mapNotNull { t ->
                val cleanSub = t.subject.trim().take(50)
                if (cleanSub.isBlank()) null
                else SubjectTarget(cleanSub, ((t.targetAverage.coerceIn(1.0, 10.0)) * 20.0).toInt() / 20.0)
            }.distinctBy { it.subject.lowercase() }.sortedBy { it.subject }
            if (clean.isEmpty()) return ""
            val arr = JSONArray()
            clean.take(40).forEach { t ->
                arr.put(
                    JSONObject().apply {
                        put("s", t.subject)
                        put("t", t.targetAverage)
                    }
                )
            }
            return arr.toString().take(MAX_ENCODED_LENGTH)
        }

        fun decodeList(raw: String?): List<SubjectTarget> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val sub = obj.optString("s").trim().takeIf { it.isNotBlank() } ?: continue
                        val target = obj.optDouble("t", 7.0).coerceIn(1.0, 10.0)
                        add(SubjectTarget(subject = sub, targetAverage = target))
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class CalendarEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = EventCategory.GENERAL.name,
    val startDate: String = AppDate.today().toIsoString(),
    val endDate: String = AppDate.today().toIsoString(),
    val allDay: Boolean = false,
    val startTime: String? = null,
    val endTime: String? = null,
    val notes: String? = null,
    val completed: Boolean = false,
    val recurrenceLabel: String? = null,
    val customAlerts: String? = null,
    val attachments: String? = null,
    val checklist: String? = null,
    val subject: String? = null,
    val grade: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: EventCategory
        get() = EventCategory.fromRaw(category)

    val startAppDate: AppDate
        get() = AppDate.parseIso(startDate) ?: AppDate.today()

    val endAppDate: AppDate
        get() = AppDate.parseIso(endDate) ?: startAppDate

    val startAppTime: AppTime?
        get() = AppTime.parse(startTime)

    val endAppTime: AppTime?
        get() = AppTime.parse(endTime)

    val isMultiDay: Boolean
        get() = endAppDate > startAppDate

    val durationDays: Int
        get() = (AppDate.daysBetween(startAppDate, endAppDate) + 1).coerceAtLeast(1)

    val durationMinutes: Int
        get() {
            val s = startAppTime
            val e = endAppTime
            return if (!allDay && s != null && e != null) {
                AppTime.durationMinutes(s, e)
            } else {
                0
            }
        }

    fun occursOn(date: AppDate): Boolean =
        date >= startAppDate && date <= endAppDate

    fun customAlertRules(): List<EventAlertRule>? =
        EventAlertRule.decodeList(customAlerts)

    fun parsedAttachments(): List<EventAttachment> =
        EventAttachment.decodeList(attachments)

    fun parsedChecklist(): List<ChecklistItem> =
        ChecklistItem.decodeList(checklist)

    fun checklistProgress(): Pair<Int, Int> {
        val items = parsedChecklist()
        return items.count { it.done } to items.size
    }

    fun effectiveSubject(): String? =
        subject?.trim()?.takeIf { it.isNotBlank() }

    fun formattedGrade(): String? = grade?.let { formatItalianGrade(it) }

    fun effectiveAlertSummary(schedule: SchoolScheduleSettings): String {
        val custom = customAlertRules()
        return when {
            custom == null -> schedule.reminderSummaryFor(categoryEnum, allDay = allDay)
            custom.isEmpty() -> "Avvisi disattivati per questo evento"
            else -> "Avvisi: ${custom.joinToString(" · ") { it.formatItalian() }}"
        }
    }

    companion object {
        fun formatItalianGrade(value: Double): String {
            val clamped = value.coerceIn(1.0, 10.0)
            val roundedQuarter = kotlin.math.round(clamped * 4.0) / 4.0
            val whole = roundedQuarter.toInt()
            val frac = roundedQuarter - whole
            return when {
                kotlin.math.abs(frac) < 0.01 -> "$whole"
                kotlin.math.abs(frac - 0.5) < 0.01 -> "${whole}.5"
                kotlin.math.abs(frac - 0.25) < 0.01 -> "$whole+"
                kotlin.math.abs(frac - 0.75) < 0.01 -> "${(whole + 1).coerceAtMost(10)}-"
                else -> String.format(java.util.Locale.US, "%.2f", clamped).trimEnd('0').trimEnd('.')
            }
        }
    }
}

@Immutable
data class DaySchedule(
    val dayOfWeek: Int, // 1=Mon..7=Sun
    val enabled: Boolean,
    val startTime: String,
    val endTime: String
)

@Keep
@Immutable
@IgnoreExtraProperties
data class SchoolScheduleSettings(
    @DocumentId val id: String = SCHOOL_SCHEDULE_DOC_ID,
    val userId: String = "",
    val monEnabled: Boolean = true,
    val monStart: String = "08:15",
    val monEnd: String = "13:20",
    val tueEnabled: Boolean = true,
    val tueStart: String = "08:15",
    val tueEnd: String = "14:15",
    val wedEnabled: Boolean = true,
    val wedStart: String = "08:15",
    val wedEnd: String = "14:15",
    val thuEnabled: Boolean = true,
    val thuStart: String = "08:15",
    val thuEnd: String = "13:20",
    val friEnabled: Boolean = true,
    val friStart: String = "08:15",
    val friEnd: String = "12:15",
    val satEnabled: Boolean = false,
    val satStart: String = "08:15",
    val satEnd: String = "12:15",
    val sunEnabled: Boolean = false,
    val sunStart: String = "08:15",
    val sunEnd: String = "12:15",
    val dailyCheckInEnabled: Boolean = true,
    val lastCheckInDate: String = "",
    val reminderHour: Long = 15L,
    val reminderMinute: Long = 30L,
    val examNotifyDays: String = "7,3,1",
    val examNotifyHour: Long = 15L,
    val examNotifyMinute: Long = 30L,
    val homeworkNotifyDays: String = "1",
    val homeworkNotifyHour: Long = 15L,
    val homeworkNotifyMinute: Long = 30L,
    val birthdayNotifyDays: String = "0",
    val birthdayNotifyHour: Long = 8L,
    val birthdayNotifyMinute: Long = 30L,
    val generalNotifyDays: String = "0",
    val generalNotifyHour: Long = 8L,
    val generalNotifyMinute: Long = 30L,
    val generalTimedMinutesBefore: Long = 30L,
    val examAlertRules: String = "",
    val homeworkAlertRules: String = "",
    val birthdayAlertRules: String = "",
    val generalDateAlertRules: String = "",
    val generalTimedAlertRules: String = "",
    val skippedSchoolDates: String = "",
    val weeklyTimetable: String = "",
    val subjectTargets: String = "",
    val eveningDigestEnabled: Boolean = true,
    val eveningDigestHour: Long = 20L,
    val eveningDigestMinute: Long = 30L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun allDays(): List<DaySchedule> = (1..7).map { daySchedule(it) }

    fun daySchedule(dayOfWeek: Int): DaySchedule = when (dayOfWeek) {
        1 -> DaySchedule(1, monEnabled, monStart, monEnd)
        2 -> DaySchedule(2, tueEnabled, tueStart, tueEnd)
        3 -> DaySchedule(3, wedEnabled, wedStart, wedEnd)
        4 -> DaySchedule(4, thuEnabled, thuStart, thuEnd)
        5 -> DaySchedule(5, friEnabled, friStart, friEnd)
        6 -> DaySchedule(6, satEnabled, satStart, satEnd)
        7 -> DaySchedule(7, sunEnabled, sunStart, sunEnd)
        else -> DaySchedule(1, monEnabled, monStart, monEnd)
    }

    fun skippedSchoolDatesList(): List<AppDate> = parseIsoDatesList(skippedSchoolDates)

    fun isSchoolSkippedOn(date: AppDate): Boolean =
        skippedSchoolDatesList().any { it == date }

    fun effectiveDaySchedule(date: AppDate): DaySchedule {
        val base = daySchedule(date.dayOfWeek())
        return if (isSchoolSkippedOn(date)) base.copy(enabled = false) else base
    }

    fun shouldSendCheckInOn(date: AppDate): Boolean =
        dailyCheckInEnabled && effectiveDaySchedule(date).enabled

    fun parsedLessons(): List<SchoolLesson> =
        SchoolLesson.decodeList(weeklyTimetable)

    fun lessonsForDay(dayOfWeek: Int): List<SchoolLesson> =
        parsedLessons().filter { it.dayOfWeek == dayOfWeek }

    fun withWeeklyLessons(
        lessons: List<SchoolLesson>,
        syncSchoolHoursFromLessons: Boolean = false
    ): SchoolScheduleSettings {
        val normalized = SchoolLesson.normalizeAndSort(lessons)
        var updated = copy(weeklyTimetable = SchoolLesson.encodeList(normalized))
        if (syncSchoolHoursFromLessons && normalized.isNotEmpty()) {
            val byDay = normalized.groupBy { it.dayOfWeek }
            (1..7).forEach { dow ->
                val dayLessons = byDay[dow]
                if (!dayLessons.isNullOrEmpty()) {
                    val earliest = dayLessons.minOf { it.startTime }
                    val latest = dayLessons.maxOf { it.endTime }
                    updated = updated.withDaySchedule(
                        DaySchedule(dayOfWeek = dow, enabled = true, startTime = earliest, endTime = latest)
                    )
                }
            }
        }
        return updated
    }

    fun tomorrowBackpackItems(
        tomorrowDate: AppDate,
        eventsForTomorrow: List<CalendarEvent>
    ): List<String> {
        val items = mutableListOf<String>()
        if (!isSchoolSkippedOn(tomorrowDate)) {
            lessonsForDay(tomorrowDate.dayOfWeek()).forEach { lesson ->
                val label = if (lesson.materials.isNotBlank()) {
                    "${lesson.subject} (${lesson.materials})"
                } else {
                    lesson.subject
                }
                if (label !in items) items.add(label)
            }
        }
        eventsForTomorrow
            .filter { !it.completed && (it.categoryEnum == EventCategory.HOMEWORK || it.categoryEnum == EventCategory.EXAM) }
            .forEach { ev ->
                val prefix = if (ev.categoryEnum == EventCategory.EXAM) "Verifica" else "Compiti"
                val tag = "$prefix: ${ev.title}"
                if (tag !in items) items.add(tag)
            }
        return items
    }

    fun parsedSubjectTargets(): List<SubjectTarget> =
        SubjectTarget.decodeList(subjectTargets)

    fun targetForSubject(subject: String, defaultTarget: Double = 7.0): Double =
        parsedSubjectTargets()
            .firstOrNull { it.subject.equals(subject.trim(), ignoreCase = true) }
            ?.targetAverage ?: defaultTarget

    fun withSubjectTarget(subject: String, target: Double): SchoolScheduleSettings {
        val clean = subject.trim().take(50)
        if (clean.isBlank()) return this
        val current = parsedSubjectTargets()
            .filterNot { it.subject.equals(clean, ignoreCase = true) }
        val updated = current + SubjectTarget(clean, target.coerceIn(1.0, 10.0))
        return copy(subjectTargets = SubjectTarget.encodeList(updated))
    }

    fun knownSubjects(events: List<CalendarEvent>): List<String> {
        val seen = LinkedHashMap<String, String>()
        parsedLessons().forEach { l ->
            val key = l.subject.trim().lowercase()
            if (key.isNotBlank() && key !in seen) seen[key] = l.subject.trim()
        }
        parsedSubjectTargets().forEach { t ->
            val key = t.subject.trim().lowercase()
            if (key.isNotBlank() && key !in seen) seen[key] = t.subject.trim()
        }
        events.forEach { ev ->
            val sub = ev.effectiveSubject() ?: return@forEach
            val key = sub.lowercase()
            if (key !in seen) seen[key] = sub
        }
        return seen.values.sorted()
    }

    fun withSkippedSchoolDates(
        dates: Collection<AppDate>,
        today: AppDate = AppDate.today()
    ): SchoolScheduleSettings {
        val cutoff = today.minusDays(7)
        val formatted = formatIsoDatesList(dates.filter { it >= cutoff })
        return copy(skippedSchoolDates = formatted)
    }

    fun addSkippedSchoolRange(
        startDate: AppDate,
        endDate: AppDate,
        today: AppDate = AppDate.today()
    ): SchoolScheduleSettings {
        val existing = skippedSchoolDatesList().toMutableSet()
        val span = AppDate.daysBetween(startDate, endDate).coerceIn(0, 29)
        for (i in 0..span) {
            existing.add(startDate.plusDays(i))
        }
        return withSkippedSchoolDates(existing, today)
    }

    fun removeSkippedSchoolDate(
        date: AppDate,
        today: AppDate = AppDate.today()
    ): SchoolScheduleSettings {
        val remaining = skippedSchoolDatesList().filterNot { it == date }
        return withSkippedSchoolDates(remaining, today)
    }

    fun withDaySchedule(day: DaySchedule): SchoolScheduleSettings = when (day.dayOfWeek) {
        1 -> copy(monEnabled = day.enabled, monStart = day.startTime, monEnd = day.endTime)
        2 -> copy(tueEnabled = day.enabled, tueStart = day.startTime, tueEnd = day.endTime)
        3 -> copy(wedEnabled = day.enabled, wedStart = day.startTime, wedEnd = day.endTime)
        4 -> copy(thuEnabled = day.enabled, thuStart = day.startTime, thuEnd = day.endTime)
        5 -> copy(friEnabled = day.enabled, friStart = day.startTime, friEnd = day.endTime)
        6 -> copy(satEnabled = day.enabled, satStart = day.startTime, satEnd = day.endTime)
        7 -> copy(sunEnabled = day.enabled, sunStart = day.startTime, sunEnd = day.endTime)
        else -> this
    }

    fun examNotifyDaysList(): List<Int> = parseDaysList(examNotifyDays)
    fun homeworkNotifyDaysList(): List<Int> = parseDaysList(homeworkNotifyDays)
    fun birthdayNotifyDaysList(): List<Int> = parseDaysList(birthdayNotifyDays)
    fun generalNotifyDaysList(): List<Int> = parseDaysList(generalNotifyDays)

    fun daysListFor(category: EventCategory): List<Int> = when (category) {
        EventCategory.EXAM -> examNotifyDaysList()
        EventCategory.HOMEWORK -> homeworkNotifyDaysList()
        EventCategory.BIRTHDAY -> birthdayNotifyDaysList()
        EventCategory.GENERAL -> generalNotifyDaysList()
    }

    fun notifyTimeFor(category: EventCategory): AppTime = when (category) {
        EventCategory.EXAM -> AppTime(examNotifyHour.toInt().coerceIn(0, 23), examNotifyMinute.toInt().coerceIn(0, 59))
        EventCategory.HOMEWORK -> AppTime(homeworkNotifyHour.toInt().coerceIn(0, 23), homeworkNotifyMinute.toInt().coerceIn(0, 59))
        EventCategory.BIRTHDAY -> AppTime(birthdayNotifyHour.toInt().coerceIn(0, 23), birthdayNotifyMinute.toInt().coerceIn(0, 59))
        EventCategory.GENERAL -> AppTime(generalNotifyHour.toInt().coerceIn(0, 23), generalNotifyMinute.toInt().coerceIn(0, 59))
    }

    fun rawDateAlertRulesFor(category: EventCategory): String = when (category) {
        EventCategory.EXAM -> examAlertRules
        EventCategory.HOMEWORK -> homeworkAlertRules
        EventCategory.BIRTHDAY -> birthdayAlertRules
        EventCategory.GENERAL -> generalDateAlertRules
    }

    fun effectiveDateAlertRules(category: EventCategory): List<EventAlertRule.DaysBefore> {
        val raw = rawDateAlertRulesFor(category)
        if (raw.isNotBlank()) {
            val decoded = EventAlertRule.decodeList(raw).orEmpty()
                .filterIsInstance<EventAlertRule.DaysBefore>()
            return normalizeDateRules(decoded)
        }
        val legacyTime = notifyTimeFor(category)
        return normalizeDateRules(daysListFor(category).map { EventAlertRule.DaysBefore(it, legacyTime) })
    }

    fun effectiveTimedAlertRules(): List<EventAlertRule.MinutesBefore> {
        if (generalTimedAlertRules.isNotBlank()) {
            val decoded = EventAlertRule.decodeList(generalTimedAlertRules).orEmpty()
                .filterIsInstance<EventAlertRule.MinutesBefore>()
            return normalizeTimedRules(decoded)
        }
        return if (generalTimedMinutesBefore >= 0L) {
            listOf(EventAlertRule.MinutesBefore(generalTimedMinutesBefore.toInt().coerceIn(0, EventAlertRule.MAX_MINUTES_BEFORE)))
        } else {
            emptyList()
        }
    }

    fun effectiveAlertRulesFor(category: EventCategory, allDay: Boolean): List<EventAlertRule> =
        if (category == EventCategory.GENERAL && !allDay) {
            effectiveTimedAlertRules()
        } else {
            effectiveDateAlertRules(category)
        }

    fun withDateAlertRules(
        category: EventCategory,
        rules: List<EventAlertRule.DaysBefore>
    ): SchoolScheduleSettings {
        val normalized = normalizeDateRules(rules)
        val encoded = EventAlertRule.encodeList(normalized, EventAlertRule.DEFAULT_MAX_ENCODED_LENGTH) ?: "NONE"
        val legacyDays = formatDaysList(normalized.map { it.days })
        val firstTime = normalized.firstOrNull()?.time ?: notifyTimeFor(category)
        val h = firstTime.hour.toLong().coerceIn(0L, 23L)
        val m = firstTime.minute.toLong().coerceIn(0L, 59L)
        return when (category) {
            EventCategory.EXAM -> copy(
                examAlertRules = encoded,
                examNotifyDays = legacyDays,
                examNotifyHour = h,
                examNotifyMinute = m,
                reminderHour = h,
                reminderMinute = m
            )
            EventCategory.HOMEWORK -> copy(
                homeworkAlertRules = encoded,
                homeworkNotifyDays = legacyDays,
                homeworkNotifyHour = h,
                homeworkNotifyMinute = m
            )
            EventCategory.BIRTHDAY -> copy(
                birthdayAlertRules = encoded,
                birthdayNotifyDays = legacyDays,
                birthdayNotifyHour = h,
                birthdayNotifyMinute = m
            )
            EventCategory.GENERAL -> copy(
                generalDateAlertRules = encoded,
                generalNotifyDays = legacyDays,
                generalNotifyHour = h,
                generalNotifyMinute = m
            )
        }
    }

    fun withTimedAlertRules(rules: List<EventAlertRule.MinutesBefore>): SchoolScheduleSettings {
        val normalized = normalizeTimedRules(rules)
        val encoded = EventAlertRule.encodeList(normalized, EventAlertRule.DEFAULT_MAX_ENCODED_LENGTH) ?: "NONE"
        val legacyMins = normalized.firstOrNull()?.minutes?.toLong()?.coerceIn(0L, 1440L)
            ?: if (normalized.isEmpty()) -1L else 1440L
        return copy(
            generalTimedAlertRules = encoded,
            generalTimedMinutesBefore = legacyMins
        )
    }

    fun addDateAlertRule(
        category: EventCategory,
        days: Int,
        time: AppTime
    ): SchoolScheduleSettings {
        val clean = EventAlertRule.DaysBefore(days.coerceIn(0, EventAlertRule.MAX_DAYS_BEFORE), time)
        val current = effectiveDateAlertRules(category)
        return withDateAlertRules(category, current + clean)
    }

    fun updateDateAlertRuleAt(
        category: EventCategory,
        index: Int,
        days: Int,
        time: AppTime
    ): SchoolScheduleSettings {
        val current = effectiveDateAlertRules(category).toMutableList()
        if (index !in current.indices) return this
        current[index] = EventAlertRule.DaysBefore(days.coerceIn(0, EventAlertRule.MAX_DAYS_BEFORE), time)
        return withDateAlertRules(category, current)
    }

    fun removeDateAlertRuleAt(
        category: EventCategory,
        index: Int
    ): SchoolScheduleSettings {
        val current = effectiveDateAlertRules(category)
        if (index !in current.indices) return this
        return withDateAlertRules(category, current.filterIndexed { i, _ -> i != index })
    }

    fun addTimedAlertRule(minutes: Int): SchoolScheduleSettings {
        val clean = EventAlertRule.MinutesBefore(minutes.coerceIn(0, EventAlertRule.MAX_MINUTES_BEFORE))
        return withTimedAlertRules(effectiveTimedAlertRules() + clean)
    }

    fun updateTimedAlertRuleAt(index: Int, minutes: Int): SchoolScheduleSettings {
        val current = effectiveTimedAlertRules().toMutableList()
        if (index !in current.indices) return this
        current[index] = EventAlertRule.MinutesBefore(minutes.coerceIn(0, EventAlertRule.MAX_MINUTES_BEFORE))
        return withTimedAlertRules(current)
    }

    fun removeTimedAlertRuleAt(index: Int): SchoolScheduleSettings {
        val current = effectiveTimedAlertRules()
        if (index !in current.indices) return this
        return withTimedAlertRules(current.filterIndexed { i, _ -> i != index })
    }

    fun withCategoryDays(category: EventCategory, daysRaw: String): SchoolScheduleSettings {
        val updated = when (category) {
            EventCategory.EXAM -> copy(examNotifyDays = daysRaw)
            EventCategory.HOMEWORK -> copy(homeworkNotifyDays = daysRaw)
            EventCategory.BIRTHDAY -> copy(birthdayNotifyDays = daysRaw)
            EventCategory.GENERAL -> copy(generalNotifyDays = daysRaw)
        }
        return if (rawDateAlertRulesFor(category).isBlank()) {
            updated
        } else {
            val defaultTime = notifyTimeFor(category)
            val newRules = parseDaysList(daysRaw).map { EventAlertRule.DaysBefore(it, defaultTime) }
            updated.withDateAlertRules(category, newRules)
        }
    }

    fun withCategoryTime(category: EventCategory, hour: Int, minute: Int): SchoolScheduleSettings {
        val h = hour.toLong().coerceIn(0L, 23L)
        val m = minute.toLong().coerceIn(0L, 59L)
        val newTime = AppTime(h.toInt(), m.toInt())
        val base = when (category) {
            EventCategory.EXAM -> copy(examNotifyHour = h, examNotifyMinute = m, reminderHour = h, reminderMinute = m)
            EventCategory.HOMEWORK -> copy(homeworkNotifyHour = h, homeworkNotifyMinute = m)
            EventCategory.BIRTHDAY -> copy(birthdayNotifyHour = h, birthdayNotifyMinute = m)
            EventCategory.GENERAL -> copy(generalNotifyHour = h, generalNotifyMinute = m)
        }
        return if (rawDateAlertRulesFor(category).isBlank()) {
            base
        } else {
            val updatedRules = effectiveDateAlertRules(category).map { it.copy(time = newTime) }
            base.withDateAlertRules(category, updatedRules)
        }
    }

    fun toggleCategoryDay(category: EventCategory, dayOffset: Int): SchoolScheduleSettings {
        if (rawDateAlertRulesFor(category).isBlank() && dayOffset in 0..30) {
            val current = daysListFor(category).toMutableSet()
            if (dayOffset in current) current.remove(dayOffset) else current.add(dayOffset)
            return withCategoryDays(category, formatDaysList(current))
        }
        val cleanDay = dayOffset.coerceIn(0, EventAlertRule.MAX_DAYS_BEFORE)
        val current = effectiveDateAlertRules(category)
        return if (current.any { it.days == cleanDay }) {
            withDateAlertRules(category, current.filterNot { it.days == cleanDay })
        } else {
            addDateAlertRule(category, cleanDay, notifyTimeFor(category))
        }
    }

    fun clearCategoryDays(category: EventCategory): SchoolScheduleSettings =
        withDateAlertRules(category, emptyList())

    fun resetNotificationDefaults(): SchoolScheduleSettings = copy(
        reminderHour = 15L,
        reminderMinute = 30L,
        examNotifyDays = "7,3,1",
        examNotifyHour = 15L,
        examNotifyMinute = 30L,
        homeworkNotifyDays = "1",
        homeworkNotifyHour = 15L,
        homeworkNotifyMinute = 30L,
        birthdayNotifyDays = "0",
        birthdayNotifyHour = 8L,
        birthdayNotifyMinute = 30L,
        generalNotifyDays = "0",
        generalNotifyHour = 8L,
        generalNotifyMinute = 30L,
        generalTimedMinutesBefore = 30L,
        examAlertRules = "",
        homeworkAlertRules = "",
        birthdayAlertRules = "",
        generalDateAlertRules = "",
        generalTimedAlertRules = ""
    )

    fun timedSummaryShortForPill(): String {
        val rules = effectiveTimedAlertRules()
        return when (rules.size) {
            0 -> "Off"
            1 -> {
                val mins = rules.first().minutes.toLong()
                if (mins == 0L) "Esatta" else formatTimedMinutesShort(mins).removePrefix("-")
            }
            else -> "${rules.size} avvisi"
        }
    }

    fun reminderSummaryFor(category: EventCategory, allDay: Boolean? = null): String {
        val dateRules = effectiveDateAlertRules(category)
        val dateSummary = formatDateRulesSummary(dateRules)
        val timedRules = effectiveTimedAlertRules()
        val timedSummary = formatTimedRulesSummary(timedRules)

        return when (category) {
            EventCategory.EXAM -> if (dateRules.isEmpty()) "Avvisi verifiche disattivati" else "Avvisi: $dateSummary"
            EventCategory.HOMEWORK -> if (dateRules.isEmpty()) "Avvisi compiti disattivati" else "Avvisi: $dateSummary"
            EventCategory.BIRTHDAY -> if (dateRules.isEmpty()) "Avvisi compleanni disattivati" else "Compleanno: $dateSummary"
            EventCategory.GENERAL -> when (allDay) {
                true -> if (dateRules.isEmpty()) "Date intere: disattivato" else "Date: $dateSummary"
                false -> "Con orario: $timedSummary"
                null -> {
                    val datePart = if (dateRules.isEmpty()) "Date: off" else "Date: $dateSummary"
                    "$datePart · Orario: $timedSummary"
                }
            }
        }
    }

    companion object {
        const val SCHOOL_SCHEDULE_DOC_ID = "school_schedule"

        fun defaultForUser(userId: String): SchoolScheduleSettings =
            SchoolScheduleSettings(userId = userId)

        fun normalizeDateRules(rules: List<EventAlertRule.DaysBefore>): List<EventAlertRule.DaysBefore> =
            rules.map { it.copy(days = it.days.coerceIn(0, EventAlertRule.MAX_DAYS_BEFORE)) }
                .distinctBy { it.days to it.time.toTotalMinutes() }
                .sortedWith(
                    compareByDescending<EventAlertRule.DaysBefore> { it.days }
                        .thenBy { it.time.toTotalMinutes() }
                )

        fun normalizeTimedRules(rules: List<EventAlertRule.MinutesBefore>): List<EventAlertRule.MinutesBefore> =
            rules.map { it.copy(minutes = it.minutes.coerceIn(0, EventAlertRule.MAX_MINUTES_BEFORE)) }
                .distinctBy { it.minutes }
                .sortedByDescending { it.minutes }

        fun formatDateRulesSummary(rules: List<EventAlertRule.DaysBefore>): String {
            if (rules.isEmpty()) return "Disattivato"
            val distinctTimes = rules.map { it.time.formatHHmm() }.distinct()
            return if (distinctTimes.size == 1) {
                val daysList = rules.map { it.days }.distinct()
                val shown = daysList.take(4).joinToString(", ") { formatDayOffsetShort(it) }
                val extra = if (daysList.size > 4) " (+${daysList.size - 4})" else ""
                "$shown$extra · alle ${distinctTimes.first()}"
            } else {
                val shown = rules.take(3).joinToString(", ") {
                    "${formatDayOffsetShort(it.days)} ${it.time.formatHHmm()}"
                }
                val extra = if (rules.size > 3) " (+${rules.size - 3})" else ""
                "$shown$extra"
            }
        }

        fun formatTimedRulesSummary(rules: List<EventAlertRule.MinutesBefore>): String {
            if (rules.isEmpty()) return "disattivato"
            val shown = rules.take(3).joinToString(", ") { formatTimedMinutesShort(it.minutes.toLong()) }
            val extra = if (rules.size > 3) " (+${rules.size - 3})" else ""
            return "$shown$extra"
        }

        fun parseDaysList(raw: String): List<Int> {
            if (raw.isBlank()) return emptyList()
            return raw.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 0..30 }
                .distinct()
                .sortedDescending()
        }

        fun formatDaysList(days: Collection<Int>): String =
            days.filter { it in 0..30 }
                .distinct()
                .sortedDescending()
                .joinToString(",")

        fun formatDayOffsetShort(offset: Int): String = when (offset) {
            0 -> "stesso giorno"
            1 -> "-1g"
            else -> "-${offset}g"
        }

        fun formatTimedMinutesShort(minutesBefore: Long): String = when {
            minutesBefore < 0L -> "disattivato"
            minutesBefore == 0L -> "all'ora esatta"
            minutesBefore < 60L -> "-${minutesBefore} min"
            minutesBefore % 1440L == 0L -> {
                val days = minutesBefore / 1440L
                if (days == 1L) "-1 giorno" else "-$days giorni"
            }
            minutesBefore > 1440L -> {
                val days = minutesBefore / 1440L
                val rem = minutesBefore % 1440L
                val hours = rem / 60L
                val mins = rem % 60L
                buildString {
                    append("-${days}g")
                    if (hours > 0L) append(" ${hours}h")
                    if (mins > 0L) append(" ${mins}m")
                }
            }
            minutesBefore % 60L == 0L -> {
                val hours = minutesBefore / 60L
                if (hours == 1L) "-1 ora" else "-$hours ore"
            }
            else -> {
                val hours = minutesBefore / 60L
                val mins = minutesBefore % 60L
                "-${hours}h ${mins}m"
            }
        }

        fun formatTimedMinutesLong(minutesBefore: Long): String = when {
            minutesBefore < 0L -> "Disattivato"
            minutesBefore == 0L -> "All'ora esatta"
            minutesBefore < 60L -> "$minutesBefore min prima"
            minutesBefore % 1440L == 0L -> {
                val days = minutesBefore / 1440L
                if (days == 1L) "1 giorno prima" else "$days giorni prima"
            }
            minutesBefore > 1440L -> {
                val days = minutesBefore / 1440L
                val rem = minutesBefore % 1440L
                val hours = rem / 60L
                val mins = rem % 60L
                buildString {
                    append("${days}g")
                    if (hours > 0L) append(" ${hours}h")
                    if (mins > 0L) append(" ${mins}m")
                    append(" prima")
                }
            }
            minutesBefore % 60L == 0L -> {
                val hours = minutesBefore / 60L
                if (hours == 1L) "1 ora prima" else "$hours ore prima"
            }
            else -> "${minutesBefore / 60L}h ${minutesBefore % 60L}m prima"
        }

        fun parseIsoDatesList(raw: String): List<AppDate> {
            if (raw.isBlank()) return emptyList()
            return raw.split(",")
                .mapNotNull { AppDate.parseIso(it.trim()) }
                .distinct()
                .sorted()
                .take(30)
        }

        fun formatIsoDatesList(dates: Collection<AppDate>): String =
            dates.distinct()
                .sorted()
                .take(30)
                .joinToString(",") { it.toIsoString() }
                .take(350)
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
