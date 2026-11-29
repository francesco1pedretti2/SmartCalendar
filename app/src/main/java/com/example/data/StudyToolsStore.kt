package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventAttachment
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

@Immutable
data class StudyFocusSession(
    val id: String,
    val subject: String,
    val eventId: String? = null,
    val eventTitle: String? = null,
    val durationMinutes: Int,
    val dateIso: String,
    val completedAtMillis: Long
)

@Immutable
data class FlashcardItem(
    val id: String,
    val front: String,
    val back: String,
    val mastered: Boolean = false,
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val nextReviewDateIso: String? = null
)

enum class AttendanceType(val labelItalian: String, val defaultMinutesMissed: Int) {
    ABSENCE("Assenza", 300),
    LATE_ENTRY("Ritardo", 30),
    EARLY_EXIT("Uscita anticipata", 60);

    companion object {
        fun fromRaw(raw: String?): AttendanceType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ABSENCE
    }
}

@Immutable
data class AttendanceRecord(
    val id: String,
    val type: AttendanceType,
    val dateIso: String,
    val minutesMissed: Int,
    val justified: Boolean = false,
    val note: String = "",
    val subject: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Immutable
data class AttendanceSummary(
    val absencesCount: Int,
    val lateEntriesCount: Int,
    val earlyExitsCount: Int,
    val pendingJustificationsCount: Int,
    val totalMinutesMissed: Int,
    val totalHoursMissed: Double,
    val annualSchoolHours: Int,
    val maxAllowedHours: Double,
    val missedAnnualPercent: Double,
    val usedBudgetPercent: Double,
    val remainingSafeHours: Double,
    val isWarning: Boolean,
    val isCritical: Boolean
)

@Immutable
data class StudyNoteItem(
    val id: String,
    val subject: String,
    val title: String,
    val rawContent: String,
    val summaryPoints: List<String>,
    val flashcards: List<FlashcardItem>,
    val updatedAtMillis: Long
)

@Immutable
data class FocusStatsSummary(
    val todayMinutes: Int,
    val weekMinutes: Int,
    val totalMinutes: Int,
    val totalSessions: Int,
    val minutesBySubject: List<Pair<String, Int>>
)

@Immutable
data class SubjectMaterialItem(
    val id: String,
    val subject: String,
    val title: String,
    val mimeType: String,
    val localPath: String,
    val sizeBytes: Long = 0L,
    val noteText: String = "",
    val addedAtMillis: Long = System.currentTimeMillis()
) {
    val isImage: Boolean
        get() = mimeType.startsWith("image/", ignoreCase = true)

    fun toAttachmentOrNull(): EventAttachment? =
        if (localPath.isBlank()) null
        else EventAttachment(
            id = id,
            name = title,
            mimeType = mimeType.ifBlank { "*/*" },
            localPath = localPath,
            sizeBytes = sizeBytes
        )
}

@Immutable
data class SubjectEventAttachmentRef(
    val eventId: String,
    val eventTitle: String,
    val eventDateIso: String,
    val attachment: EventAttachment
)

@Immutable
data class SubjectFolderSummary(
    val subject: String,
    val materials: List<SubjectMaterialItem>,
    val eventAttachments: List<SubjectEventAttachmentRef>,
    val notes: List<StudyNoteItem>,
    val upcomingEventsCount: Int,
    val examsCount: Int,
    val averageGrade: Double?
) {
    val totalItemsCount: Int
        get() = materials.size + eventAttachments.size + notes.size
}

class StudyToolsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private var activeUserId: String = ""
    private val _focusSessions = MutableStateFlow<List<StudyFocusSession>>(emptyList())
    val focusSessionsFlow: StateFlow<List<StudyFocusSession>> = _focusSessions.asStateFlow()

    private val _studyNotes = MutableStateFlow<List<StudyNoteItem>>(emptyList())
    val studyNotesFlow: StateFlow<List<StudyNoteItem>> = _studyNotes.asStateFlow()

    private val _subjectMaterials = MutableStateFlow<List<SubjectMaterialItem>>(emptyList())
    val subjectMaterialsFlow: StateFlow<List<SubjectMaterialItem>> = _subjectMaterials.asStateFlow()

    private val _attendanceRecords = MutableStateFlow<List<AttendanceRecord>>(emptyList())
    val attendanceRecordsFlow: StateFlow<List<AttendanceRecord>> = _attendanceRecords.asStateFlow()

    private val _annualSchoolHours = MutableStateFlow(DEFAULT_ANNUAL_SCHOOL_HOURS)
    val annualSchoolHoursFlow: StateFlow<Int> = _annualSchoolHours.asStateFlow()

    fun bindUser(userId: String) {
        if (activeUserId == userId &&
            _focusSessions.value.isNotEmpty() &&
            _studyNotes.value.isNotEmpty() &&
            _subjectMaterials.value.isNotEmpty() &&
            _attendanceRecords.value.isNotEmpty()
        ) {
            return
        }
        activeUserId = userId
        _focusSessions.value = decodeFocusSessions(prefs.getString(focusKey(userId), null))
        _studyNotes.value = decodeStudyNotes(prefs.getString(notesKey(userId), null))
        _subjectMaterials.value = decodeSubjectMaterials(prefs.getString(materialsKey(userId), null))
        _attendanceRecords.value = decodeAttendanceRecords(prefs.getString(attendanceKey(userId), null))
        _annualSchoolHours.value = prefs.getInt(annualHoursKey(userId), DEFAULT_ANNUAL_SCHOOL_HOURS)
            .coerceIn(500, 1400)
    }

    fun addFocusSession(userId: String, session: StudyFocusSession) {
        if (activeUserId != userId) bindUser(userId)
        val updated = (listOf(session) + _focusSessions.value)
            .distinctBy { it.id }
            .sortedByDescending { it.completedAtMillis }
            .take(MAX_FOCUS_SESSIONS)
        _focusSessions.value = updated
        prefs.edit().putString(focusKey(userId), encodeFocusSessions(updated)).apply()
    }

    fun deleteFocusSession(userId: String, sessionId: String) {
        if (activeUserId != userId) bindUser(userId)
        val updated = _focusSessions.value.filterNot { it.id == sessionId }
        _focusSessions.value = updated
        prefs.edit().putString(focusKey(userId), encodeFocusSessions(updated)).apply()
    }

    fun upsertStudyNote(userId: String, note: StudyNoteItem) {
        if (activeUserId != userId) bindUser(userId)
        val updated = (listOf(note) + _studyNotes.value.filterNot { it.id == note.id })
            .sortedByDescending { it.updatedAtMillis }
            .take(MAX_STUDY_NOTES)
        _studyNotes.value = updated
        prefs.edit().putString(notesKey(userId), encodeStudyNotes(updated)).apply()
    }

    fun deleteStudyNote(userId: String, noteId: String) {
        if (activeUserId != userId) bindUser(userId)
        val updated = _studyNotes.value.filterNot { it.id == noteId }
        _studyNotes.value = updated
        prefs.edit().putString(notesKey(userId), encodeStudyNotes(updated)).apply()
    }

    fun toggleFlashcardMastered(userId: String, noteId: String, cardId: String) {
        if (activeUserId != userId) bindUser(userId)
        val target = _studyNotes.value.firstOrNull { it.id == noteId } ?: return
        val updatedCards = target.flashcards.map { card ->
            if (card.id == cardId) card.copy(mastered = !card.mastered) else card
        }
        upsertStudyNote(
            userId = userId,
            note = target.copy(flashcards = updatedCards, updatedAtMillis = System.currentTimeMillis())
        )
    }

    fun updateFlashcardItem(userId: String, noteId: String, updatedCard: FlashcardItem) {
        if (activeUserId != userId) bindUser(userId)
        val target = _studyNotes.value.firstOrNull { it.id == noteId } ?: return
        val updatedCards = target.flashcards.map { card ->
            if (card.id == updatedCard.id) updatedCard else card
        }
        upsertStudyNote(
            userId = userId,
            note = target.copy(flashcards = updatedCards, updatedAtMillis = System.currentTimeMillis())
        )
    }

    fun addSubjectMaterial(userId: String, item: SubjectMaterialItem) {
        if (activeUserId != userId) bindUser(userId)
        val updated = (listOf(item) + _subjectMaterials.value.filterNot { it.id == item.id })
            .sortedByDescending { it.addedAtMillis }
            .take(MAX_SUBJECT_MATERIALS)
        _subjectMaterials.value = updated
        prefs.edit().putString(materialsKey(userId), encodeSubjectMaterials(updated)).apply()
    }

    fun deleteSubjectMaterial(userId: String, itemId: String) {
        if (activeUserId != userId) bindUser(userId)
        val updated = _subjectMaterials.value.filterNot { it.id == itemId }
        _subjectMaterials.value = updated
        prefs.edit().putString(materialsKey(userId), encodeSubjectMaterials(updated)).apply()
    }

    fun addAttendanceRecord(userId: String, record: AttendanceRecord) {
        addAttendanceRecordsBatch(userId, listOf(record))
    }

    fun addAttendanceRecordsBatch(userId: String, records: List<AttendanceRecord>) {
        if (records.isEmpty()) return
        if (activeUserId != userId) bindUser(userId)
        val incomingIds = records.mapTo(HashSet()) { it.id }
        val updated = (records + _attendanceRecords.value.filterNot { it.id in incomingIds })
            .sortedWith(
                compareByDescending<AttendanceRecord> { it.dateIso }
                    .thenByDescending { it.createdAtMillis }
            )
            .take(MAX_ATTENDANCE_RECORDS)
        _attendanceRecords.value = updated
        prefs.edit().putString(attendanceKey(userId), encodeAttendanceRecords(updated)).apply()
    }

    fun toggleAttendanceJustified(userId: String, recordId: String) {
        if (activeUserId != userId) bindUser(userId)
        val updated = _attendanceRecords.value.map { rec ->
            if (rec.id == recordId) rec.copy(justified = !rec.justified) else rec
        }
        _attendanceRecords.value = updated
        prefs.edit().putString(attendanceKey(userId), encodeAttendanceRecords(updated)).apply()
    }

    fun deleteAttendanceRecord(userId: String, recordId: String) {
        if (activeUserId != userId) bindUser(userId)
        val updated = _attendanceRecords.value.filterNot { it.id == recordId }
        _attendanceRecords.value = updated
        prefs.edit().putString(attendanceKey(userId), encodeAttendanceRecords(updated)).apply()
    }

    fun setAnnualSchoolHours(userId: String, hours: Int) {
        if (activeUserId != userId) bindUser(userId)
        val clean = hours.coerceIn(500, 1400)
        _annualSchoolHours.value = clean
        prefs.edit().putInt(annualHoursKey(userId), clean).apply()
    }

    companion object {
        private const val PREFS_NAME = "smartcalendar_study_tools"
        private const val MAX_FOCUS_SESSIONS = 150
        private const val MAX_STUDY_NOTES = 80
        private const val MAX_SUBJECT_MATERIALS = 160
        private const val MAX_ATTENDANCE_RECORDS = 260
        const val DEFAULT_ANNUAL_SCHOOL_HOURS = 990

        private fun focusKey(userId: String) = "focus_sessions_${userId.ifBlank { "default" }}"
        private fun notesKey(userId: String) = "study_notes_${userId.ifBlank { "default" }}"
        private fun materialsKey(userId: String) = "subject_materials_${userId.ifBlank { "default" }}"
        private fun attendanceKey(userId: String) = "attendance_records_${userId.ifBlank { "default" }}"
        private fun annualHoursKey(userId: String) = "annual_school_hours_${userId.ifBlank { "default" }}"

        fun buildSubjectFolders(
            knownSubjects: List<String>,
            materials: List<SubjectMaterialItem>,
            notes: List<StudyNoteItem>,
            events: List<CalendarEvent>,
            today: AppDate = AppDate.today()
        ): List<SubjectFolderSummary> {
            val canonicalByKey = LinkedHashMap<String, String>()
            fun registerSubject(raw: String?) {
                val clean = raw?.trim().orEmpty()
                if (clean.isBlank()) return
                val key = clean.lowercase(Locale.ITALIAN)
                if (key !in canonicalByKey) canonicalByKey[key] = clean
            }

            knownSubjects.forEach(::registerSubject)
            materials.forEach { registerSubject(it.subject) }
            notes.forEach { registerSubject(it.subject) }
            events.forEach { ev ->
                val sub = ev.subject?.takeIf { it.isNotBlank() } ?: return@forEach
                registerSubject(sub)
            }
            if (canonicalByKey.isEmpty()) {
                registerSubject("Generale")
            }

            val matBySub = materials.groupBy { it.subject.trim().lowercase(Locale.ITALIAN) }
            val notesBySub = notes.groupBy { it.subject.trim().lowercase(Locale.ITALIAN) }

            return canonicalByKey.entries.map { (key, displayName) ->
                val subEvents = events.filter { ev ->
                    ev.subject?.trim()?.lowercase(Locale.ITALIAN) == key
                }
                val attRefs = subEvents.flatMap { ev ->
                    ev.parsedAttachments().map { att ->
                        SubjectEventAttachmentRef(
                            eventId = ev.id,
                            eventTitle = ev.title,
                            eventDateIso = ev.startDate,
                            attachment = att
                        )
                    }
                }
                val grades = subEvents.mapNotNull { it.grade }
                val avgGrade = if (grades.isEmpty()) null else grades.average()
                val upcoming = subEvents.count { !it.completed && it.endAppDate >= today }
                val exams = subEvents.count { !it.completed && it.categoryEnum == EventCategory.EXAM && it.endAppDate >= today }

                SubjectFolderSummary(
                    subject = displayName,
                    materials = matBySub[key].orEmpty(),
                    eventAttachments = attRefs,
                    notes = notesBySub[key].orEmpty(),
                    upcomingEventsCount = upcoming,
                    examsCount = exams,
                    averageGrade = avgGrade
                )
            }.sortedWith(
                compareByDescending<SubjectFolderSummary> { it.totalItemsCount }
                    .thenByDescending { it.examsCount }
                    .thenBy { it.subject.lowercase(Locale.ITALIAN) }
            )
        }

        fun aggregateFocusStats(
            sessions: List<StudyFocusSession>,
            today: AppDate = AppDate.today()
        ): FocusStatsSummary {
            if (sessions.isEmpty()) {
                return FocusStatsSummary(
                    todayMinutes = 0,
                    weekMinutes = 0,
                    totalMinutes = 0,
                    totalSessions = 0,
                    minutesBySubject = emptyList()
                )
            }
            val weekCutoff = today.minusDays(6)
            val todayIso = today.toIsoString()
            var todayMins = 0
            var weekMins = 0
            var totalMins = 0
            val subjectTotals = LinkedHashMap<String, Int>()
            val canonicalSubject = HashMap<String, String>()

            sessions.forEach { s ->
                val mins = s.durationMinutes.coerceIn(1, 600)
                totalMins += mins
                if (s.dateIso == todayIso) {
                    todayMins += mins
                }
                val parsedDate = AppDate.parseIso(s.dateIso)
                if (parsedDate != null && parsedDate >= weekCutoff && parsedDate <= today) {
                    weekMins += mins
                }
                val cleanSub = s.subject.trim().ifBlank { "Studio Generale" }
                val key = cleanSub.lowercase()
                if (key !in canonicalSubject) canonicalSubject[key] = cleanSub
                subjectTotals[key] = (subjectTotals[key] ?: 0) + mins
            }

            val breakdown = subjectTotals.entries
                .map { (key, mins) -> (canonicalSubject[key] ?: key) to mins }
                .sortedByDescending { it.second }

            return FocusStatsSummary(
                todayMinutes = todayMins,
                weekMinutes = weekMins,
                totalMinutes = totalMins,
                totalSessions = sessions.size,
                minutesBySubject = breakdown
            )
        }

        fun encodeFocusSessions(sessions: List<StudyFocusSession>): String {
            val arr = JSONArray()
            sessions.take(MAX_FOCUS_SESSIONS).forEach { s ->
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("sub", s.subject.take(60))
                        if (!s.eventId.isNullOrBlank()) put("eid", s.eventId)
                        if (!s.eventTitle.isNullOrBlank()) put("et", s.eventTitle.take(120))
                        put("min", s.durationMinutes.coerceIn(1, 600))
                        put("d", s.dateIso)
                        put("ts", s.completedAtMillis)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeFocusSessions(raw: String?): List<StudyFocusSession> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val sub = obj.optString("sub").ifBlank { "Studio Generale" }
                        val mins = obj.optInt("min", 25).coerceIn(1, 600)
                        val dateIso = obj.optString("d").takeIf { AppDate.parseIso(it) != null }
                            ?: AppDate.today().toIsoString()
                        val ts = obj.optLong("ts", 0L)
                        val eid = obj.optString("eid").takeIf { it.isNotBlank() }
                        val et = obj.optString("et").takeIf { it.isNotBlank() }
                        add(
                            StudyFocusSession(
                                id = id,
                                subject = sub,
                                eventId = eid,
                                eventTitle = et,
                                durationMinutes = mins,
                                dateIso = dateIso,
                                completedAtMillis = ts
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun encodeStudyNotes(notes: List<StudyNoteItem>): String {
            val arr = JSONArray()
            notes.take(MAX_STUDY_NOTES).forEach { note ->
                arr.put(
                    JSONObject().apply {
                        put("id", note.id)
                        put("sub", note.subject.take(60))
                        put("t", note.title.take(120))
                        put("raw", note.rawContent.take(4000))
                        put("pts", JSONArray().apply {
                            note.summaryPoints.take(12).forEach { put(it.take(280)) }
                        })
                        put("cards", JSONArray().apply {
                            note.flashcards.take(20).forEach { c ->
                                put(
                                    JSONObject().apply {
                                        put("id", c.id)
                                        put("f", c.front.take(240))
                                        put("b", c.back.take(400))
                                        put("m", c.mastered)
                                        put("ef", c.easeFactor.coerceIn(1.3, 3.5))
                                        put("iv", c.intervalDays.coerceAtLeast(0))
                                        put("rep", c.repetitions.coerceAtLeast(0))
                                        if (!c.nextReviewDateIso.isNullOrBlank()) {
                                            put("due", c.nextReviewDateIso)
                                        }
                                    }
                                )
                            }
                        })
                        put("ts", note.updatedAtMillis)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeStudyNotes(raw: String?): List<StudyNoteItem> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val title = obj.optString("t").ifBlank { "Appunto" }
                        val subject = obj.optString("sub").ifBlank { "Generale" }
                        val rawContent = obj.optString("raw")
                        val ptsArr = obj.optJSONArray("pts")
                        val points = buildList {
                            if (ptsArr != null) {
                                for (p in 0 until ptsArr.length()) {
                                    val txt = ptsArr.optString(p).trim()
                                    if (txt.isNotBlank()) add(txt)
                                }
                            }
                        }
                        val cardsArr = obj.optJSONArray("cards")
                        val cards = buildList {
                            if (cardsArr != null) {
                                for (c in 0 until cardsArr.length()) {
                                    val cObj = cardsArr.optJSONObject(c) ?: continue
                                    val cId = cObj.optString("id").ifBlank { "fc_${id}_$c" }
                                    val front = cObj.optString("f").trim()
                                    val back = cObj.optString("b").trim()
                                    if (front.isNotBlank() && back.isNotBlank()) {
                                        val dueRaw = cObj.optString("due").trim().takeIf {
                                            it.isNotBlank() && !it.equals("null", ignoreCase = true) && AppDate.parseIso(it) != null
                                        }
                                        add(
                                            FlashcardItem(
                                                id = cId,
                                                front = front,
                                                back = back,
                                                mastered = cObj.optBoolean("m", false),
                                                easeFactor = cObj.optDouble("ef", 2.5).coerceIn(1.3, 3.5),
                                                intervalDays = cObj.optInt("iv", 0).coerceAtLeast(0),
                                                repetitions = cObj.optInt("rep", 0).coerceAtLeast(0),
                                                nextReviewDateIso = dueRaw
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        val ts = obj.optLong("ts", 0L)
                        add(
                            StudyNoteItem(
                                id = id,
                                subject = subject,
                                title = title,
                                rawContent = rawContent,
                                summaryPoints = points,
                                flashcards = cards,
                                updatedAtMillis = ts
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun encodeSubjectMaterials(items: List<SubjectMaterialItem>): String {
            val arr = JSONArray()
            items.take(MAX_SUBJECT_MATERIALS).forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("sub", m.subject.take(60))
                        put("t", m.title.take(120))
                        put("mime", m.mimeType.take(80))
                        put("p", m.localPath.take(200))
                        put("s", m.sizeBytes.coerceAtLeast(0L))
                        if (m.noteText.isNotBlank()) put("n", m.noteText.take(1500))
                        put("ts", m.addedAtMillis)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeSubjectMaterials(raw: String?): List<SubjectMaterialItem> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val subject = obj.optString("sub").ifBlank { "Generale" }
                        val title = obj.optString("t").ifBlank { "Materiale" }
                        val mime = obj.optString("mime").ifBlank { "text/plain" }
                        val path = obj.optString("p")
                        val size = obj.optLong("s", 0L).coerceAtLeast(0L)
                        val noteText = obj.optString("n")
                        val ts = obj.optLong("ts", 0L)
                        add(
                            SubjectMaterialItem(
                                id = id,
                                subject = subject,
                                title = title,
                                mimeType = mime,
                                localPath = path,
                                sizeBytes = size,
                                noteText = noteText,
                                addedAtMillis = ts
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun computeAttendanceSummary(
            records: List<AttendanceRecord>,
            annualSchoolHours: Int = DEFAULT_ANNUAL_SCHOOL_HOURS
        ): AttendanceSummary {
            val cleanAnnual = annualSchoolHours.coerceIn(500, 1400)
            val maxAllowed = cleanAnnual * 0.25
            val absencesCount = records.count { it.type == AttendanceType.ABSENCE }
            val lateCount = records.count { it.type == AttendanceType.LATE_ENTRY }
            val earlyCount = records.count { it.type == AttendanceType.EARLY_EXIT }
            val pendingCount = records.count { !it.justified }
            val totalMinutes = records.sumOf { it.minutesMissed.coerceIn(1, 600) }
            val totalHours = totalMinutes / 60.0
            val missedAnnualPct = (totalHours / cleanAnnual.toDouble()) * 100.0
            val usedBudgetPct = if (maxAllowed > 0.0) (totalHours / maxAllowed) * 100.0 else 0.0
            val remainingSafe = (maxAllowed - totalHours).coerceAtLeast(0.0)
            return AttendanceSummary(
                absencesCount = absencesCount,
                lateEntriesCount = lateCount,
                earlyExitsCount = earlyCount,
                pendingJustificationsCount = pendingCount,
                totalMinutesMissed = totalMinutes,
                totalHoursMissed = totalHours,
                annualSchoolHours = cleanAnnual,
                maxAllowedHours = maxAllowed,
                missedAnnualPercent = missedAnnualPct,
                usedBudgetPercent = usedBudgetPct,
                remainingSafeHours = remainingSafe,
                isWarning = missedAnnualPct >= 18.0 && missedAnnualPct < 23.0,
                isCritical = missedAnnualPct >= 23.0
            )
        }

        fun encodeAttendanceRecords(records: List<AttendanceRecord>): String {
            val arr = JSONArray()
            records.take(MAX_ATTENDANCE_RECORDS).forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("tp", r.type.name)
                        put("d", r.dateIso)
                        put("min", r.minutesMissed.coerceIn(1, 600))
                        put("j", r.justified)
                        if (r.note.isNotBlank()) put("n", r.note.take(200))
                        if (!r.subject.isNullOrBlank()) put("sub", r.subject.take(50))
                        put("ts", r.createdAtMillis)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeAttendanceRecords(raw: String?): List<AttendanceRecord> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val type = AttendanceType.fromRaw(obj.optString("tp"))
                        val dateIso = obj.optString("d").takeIf { AppDate.parseIso(it) != null }
                            ?: AppDate.today().toIsoString()
                        val mins = obj.optInt("min", type.defaultMinutesMissed).coerceIn(1, 600)
                        val justified = obj.optBoolean("j", false)
                        val note = obj.optString("n").trim()
                        val subject = obj.optString("sub").trim().takeIf {
                            it.isNotBlank() && !it.equals("null", ignoreCase = true)
                        }
                        val ts = obj.optLong("ts", 0L)
                        add(
                            AttendanceRecord(
                                id = id,
                                type = type,
                                dateIso = dateIso,
                                minutesMissed = mins,
                                justified = justified,
                                note = note,
                                subject = subject,
                                createdAtMillis = ts
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
