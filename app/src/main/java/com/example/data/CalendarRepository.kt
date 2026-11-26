package com.example.data

import com.example.domain.ParsedEventDraft
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CalendarRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : CalendarDataSource {
    private fun requireAuthenticatedUser(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Accedi con Google per sincronizzare il calendario.")
        check(uid == expectedUserId) { "Account cambiato durante l'operazione." }
        return uid
    }

    override fun observeEvents(userId: String): Flow<List<CalendarEvent>> {
        val path = "users/$userId/events"
        return db.collection("users")
            .document(userId)
            .collection("events")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CalendarEvent::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(compareBy<CalendarEvent> { it.startDate }.thenBy { it.startTime ?: "00:00" })
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    }

    override fun observeScheduleSettings(userId: String): Flow<SchoolScheduleSettings> {
        val path = "users/$userId/settings/${SchoolScheduleSettings.SCHOOL_SCHEDULE_DOC_ID}"
        return db.collection("users")
            .document(userId)
            .collection("settings")
            .document(SchoolScheduleSettings.SCHOOL_SCHEDULE_DOC_ID)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        SchoolScheduleSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: SchoolScheduleSettings.defaultForUser(userId)
                } else {
                    SchoolScheduleSettings.defaultForUser(userId)
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, path)
                }
                throw error
            }
    }

    override suspend fun ensureDefaultSchedule(userId: String): Result<Unit> {
        val docRef = db.collection("users")
            .document(userId)
            .collection("settings")
            .document(SchoolScheduleSettings.SCHOOL_SCHEDULE_DOC_ID)
        return try {
            val uid = requireAuthenticatedUser(userId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val defaults = SchoolScheduleSettings.defaultForUser(uid)
                docRef.set(scheduleCreatePayload(uid, defaults)).await()
            } else if (snap.get("createdAt") == null || snap.getString("userId") != uid) {
                val repair = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (snap.getString("userId") != uid) repair["userId"] = uid
                if (snap.get("createdAt") == null) repair["createdAt"] = FieldValue.serverTimestamp()
                docRef.update(repair).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun addEvent(
        userId: String,
        title: String,
        category: EventCategory,
        startDate: String,
        endDate: String,
        allDay: Boolean,
        startTime: String?,
        endTime: String?,
        notes: String?,
        recurrenceLabel: String?,
        customAlerts: String?,
        attachments: String?,
        checklist: String?,
        subject: String?,
        grade: Double?
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isBlank()) {
            return Result.failure(IllegalArgumentException("Il titolo dell'evento non può essere vuoto."))
        }
        val docRef = db.collection("users").document(userId).collection("events").document()
        return try {
            val uid = requireAuthenticatedUser(userId)
            val payload = buildCreatePayload(
                uid = uid,
                title = cleanTitle,
                category = category,
                startDate = startDate,
                endDate = endDate,
                allDay = allDay,
                startTime = startTime,
                endTime = endTime,
                notes = notes,
                recurrenceLabel = recurrenceLabel,
                customAlerts = customAlerts,
                attachments = attachments,
                checklist = checklist,
                subject = subject,
                grade = grade
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun addEventsBatch(
        userId: String,
        drafts: List<ParsedEventDraft>,
        customAlerts: String?
    ): Result<Unit> {
        if (drafts.isEmpty()) return Result.success(Unit)
        val colRef = db.collection("users").document(userId).collection("events")
        return try {
            val uid = requireAuthenticatedUser(userId)
            drafts.take(1200).chunked(400).forEach { chunk ->
                val batch = db.batch()
                var hasOps = false
                chunk.forEach { draft ->
                    val cleanTitle = draft.title.trim().take(120)
                    if (cleanTitle.isNotBlank()) {
                        val docRef = colRef.document()
                        val payload = buildCreatePayload(
                            uid = uid,
                            title = cleanTitle,
                            category = draft.category,
                            startDate = draft.startDate.toIsoString(),
                            endDate = draft.endDate.toIsoString(),
                            allDay = draft.allDay,
                            startTime = draft.startTime?.formatHHmm(),
                            endTime = draft.endTime?.formatHHmm(),
                            notes = draft.notes,
                            recurrenceLabel = draft.recurrenceLabel,
                            customAlerts = if (draft.turnsOffSchoolForDay && customAlerts == null) "NONE" else customAlerts,
                            attachments = draft.attachments,
                            checklist = draft.checklist,
                            subject = draft.subject
                        )
                        batch.set(docRef, payload)
                        hasOps = true
                    }
                }
                if (hasOps) {
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/events")
            Result.failure(e)
        }
    }

    private fun buildCreatePayload(
        uid: String,
        title: String,
        category: EventCategory,
        startDate: String,
        endDate: String,
        allDay: Boolean,
        startTime: String?,
        endTime: String?,
        notes: String?,
        recurrenceLabel: String?,
        customAlerts: String?,
        attachments: String? = null,
        checklist: String? = null,
        subject: String? = null,
        grade: Double? = null
    ): Map<String, Any> {
        val cleanNotes = notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
        val cleanRecurrence = recurrenceLabel?.trim()?.take(60)?.takeIf { it.isNotEmpty() }
        val cleanCustomAlerts = customAlerts?.trim()?.take(1500)?.takeIf { it.isNotEmpty() }
        val cleanAttachments = attachments?.trim()?.take(1500)?.takeIf { it.isNotEmpty() }
        val cleanChecklist = checklist?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }
        val cleanSubject = subject?.trim()?.take(50)?.takeIf { it.isNotEmpty() }
        val cleanGrade = grade?.coerceIn(1.0, 10.0)
        val payload = mutableMapOf<String, Any>(
            "userId" to uid,
            "title" to title,
            "category" to category.name,
            "startDate" to startDate,
            "endDate" to if (endDate >= startDate) endDate else startDate,
            "allDay" to allDay,
            "completed" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!allDay && !startTime.isNullOrBlank()) {
            payload["startTime"] = startTime
        }
        if (!allDay && !endTime.isNullOrBlank()) {
            payload["endTime"] = endTime
        }
        if (cleanNotes != null) {
            payload["notes"] = cleanNotes
        }
        if (cleanRecurrence != null) {
            payload["recurrenceLabel"] = cleanRecurrence
        }
        if (cleanCustomAlerts != null) {
            payload["customAlerts"] = cleanCustomAlerts
        }
        if (cleanAttachments != null) {
            payload["attachments"] = cleanAttachments
        }
        if (cleanChecklist != null) {
            payload["checklist"] = cleanChecklist
        }
        if (cleanSubject != null) {
            payload["subject"] = cleanSubject
        }
        if (cleanGrade != null) {
            payload["grade"] = cleanGrade
        }
        return payload
    }

    override suspend fun updateEvent(
        userId: String,
        eventId: String,
        title: String,
        category: EventCategory,
        startDate: String,
        endDate: String,
        allDay: Boolean,
        startTime: String?,
        endTime: String?,
        notes: String?,
        completed: Boolean,
        recurrenceLabel: String?,
        customAlerts: String?,
        attachments: String?,
        checklist: String?,
        subject: String?,
        grade: Double?
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isBlank() || eventId.isBlank()) {
            return Result.failure(IllegalArgumentException("Dati evento non validi."))
        }
        val cleanNotes = notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
        val cleanRecurrence = recurrenceLabel?.trim()?.take(60)?.takeIf { it.isNotEmpty() }
        val cleanCustomAlerts = customAlerts?.trim()?.take(1500)?.takeIf { it.isNotEmpty() }
        val cleanAttachments = attachments?.trim()?.take(1500)?.takeIf { it.isNotEmpty() }
        val cleanChecklist = checklist?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }
        val cleanSubject = subject?.trim()?.take(50)?.takeIf { it.isNotEmpty() }
        val cleanGrade = grade?.coerceIn(1.0, 10.0)
        val docRef = db.collection("users").document(userId).collection("events").document(eventId)
        return try {
            requireAuthenticatedUser(userId)
            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "category" to category.name,
                "startDate" to startDate,
                "endDate" to if (endDate >= startDate) endDate else startDate,
                "allDay" to allDay,
                "completed" to completed,
                "startTime" to if (!allDay && !startTime.isNullOrBlank()) startTime else FieldValue.delete(),
                "endTime" to if (!allDay && !endTime.isNullOrBlank()) endTime else FieldValue.delete(),
                "notes" to (cleanNotes ?: FieldValue.delete()),
                "recurrenceLabel" to (cleanRecurrence ?: FieldValue.delete()),
                "customAlerts" to (cleanCustomAlerts ?: FieldValue.delete()),
                "attachments" to (cleanAttachments ?: FieldValue.delete()),
                "checklist" to (cleanChecklist ?: FieldValue.delete()),
                "subject" to (cleanSubject ?: FieldValue.delete()),
                "grade" to (cleanGrade ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updateEventChecklist(
        userId: String,
        eventId: String,
        checklist: String?
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId).collection("events").document(eventId)
        return try {
            requireAuthenticatedUser(userId)
            require(eventId.isNotBlank())
            val cleanChecklist = checklist?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }
            docRef.update(
                mapOf(
                    "checklist" to (cleanChecklist ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updateEventGrade(
        userId: String,
        eventId: String,
        subject: String?,
        grade: Double?
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId).collection("events").document(eventId)
        return try {
            requireAuthenticatedUser(userId)
            require(eventId.isNotBlank())
            val cleanSubject = subject?.trim()?.take(50)?.takeIf { it.isNotEmpty() }
            val cleanGrade = grade?.coerceIn(1.0, 10.0)
            docRef.update(
                mapOf(
                    "subject" to (cleanSubject ?: FieldValue.delete()),
                    "grade" to (cleanGrade ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun toggleEventCompleted(
        userId: String,
        eventId: String,
        completed: Boolean
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId).collection("events").document(eventId)
        return try {
            requireAuthenticatedUser(userId)
            require(eventId.isNotBlank())
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun markEventsCompletedBatch(
        userId: String,
        eventIds: Set<String>,
        completed: Boolean
    ): Result<Unit> {
        val validIds = eventIds.filter { it.isNotBlank() }
        if (validIds.isEmpty()) return Result.success(Unit)
        val colRef = db.collection("users").document(userId).collection("events")
        return try {
            requireAuthenticatedUser(userId)
            validIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.update(
                        colRef.document(id),
                        mapOf(
                            "completed" to completed,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/events")
            Result.failure(e)
        }
    }

    override suspend fun deleteEvent(userId: String, eventId: String): Result<Unit> {
        val docRef = db.collection("users").document(userId).collection("events").document(eventId)
        return try {
            requireAuthenticatedUser(userId)
            require(eventId.isNotBlank())
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun deleteEventsBatch(userId: String, eventIds: Set<String>): Result<Unit> {
        val validIds = eventIds.filter { it.isNotBlank() }
        if (validIds.isEmpty()) return Result.success(Unit)
        val colRef = db.collection("users").document(userId).collection("events")
        return try {
            requireAuthenticatedUser(userId)
            validIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.delete(colRef.document(id))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/events")
            Result.failure(e)
        }
    }

    override suspend fun saveScheduleSettings(
        userId: String,
        settings: SchoolScheduleSettings
    ): Result<Unit> {
        val docRef = db.collection("users")
            .document(userId)
            .collection("settings")
            .document(SchoolScheduleSettings.SCHOOL_SCHEDULE_DOC_ID)
        return try {
            val uid = requireAuthenticatedUser(userId)
            try {
                docRef.update(scheduleUpdatePayload(settings)).await()
            } catch (e: FirebaseFirestoreException) {
                when (e.code) {
                    FirebaseFirestoreException.Code.NOT_FOUND -> {
                        docRef.set(scheduleCreatePayload(uid, settings)).await()
                    }
                    FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                        // Heal legacy school_schedule docs missing createdAt/userId or recreate if absent
                        val snap = runCatching { docRef.get().await() }.getOrNull()
                        if (snap == null || !snap.exists()) {
                            docRef.set(scheduleCreatePayload(uid, settings)).await()
                        } else if (snap.get("createdAt") == null || snap.getString("userId").isNullOrBlank()) {
                            val healed = scheduleUpdatePayload(settings).toMutableMap()
                            if (snap.getString("userId").isNullOrBlank()) healed["userId"] = uid
                            if (snap.get("createdAt") == null) healed["createdAt"] = FieldValue.serverTimestamp()
                            docRef.update(healed).await()
                        } else {
                            throw e
                        }
                    }
                    else -> throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun markCheckInDone(userId: String, dateIso: String): Result<Unit> {
        val docRef = db.collection("users")
            .document(userId)
            .collection("settings")
            .document(SchoolScheduleSettings.SCHOOL_SCHEDULE_DOC_ID)
        return try {
            val uid = requireAuthenticatedUser(userId)
            try {
                docRef.update(
                    mapOf(
                        "lastCheckInDate" to dateIso.take(10),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (notFound: FirebaseFirestoreException) {
                if (notFound.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    val defaults = SchoolScheduleSettings.defaultForUser(uid).copy(
                        lastCheckInDate = dateIso.take(10)
                    )
                    docRef.set(scheduleCreatePayload(uid, defaults)).await()
                } else {
                    throw notFound
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    private fun scheduleCreatePayload(
        uid: String,
        s: SchoolScheduleSettings
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "monEnabled" to s.monEnabled, "monStart" to s.monStart, "monEnd" to s.monEnd,
        "tueEnabled" to s.tueEnabled, "tueStart" to s.tueStart, "tueEnd" to s.tueEnd,
        "wedEnabled" to s.wedEnabled, "wedStart" to s.wedStart, "wedEnd" to s.wedEnd,
        "thuEnabled" to s.thuEnabled, "thuStart" to s.thuStart, "thuEnd" to s.thuEnd,
        "friEnabled" to s.friEnabled, "friStart" to s.friStart, "friEnd" to s.friEnd,
        "satEnabled" to s.satEnabled, "satStart" to s.satStart, "satEnd" to s.satEnd,
        "sunEnabled" to s.sunEnabled, "sunStart" to s.sunStart, "sunEnd" to s.sunEnd,
        "dailyCheckInEnabled" to s.dailyCheckInEnabled,
        "lastCheckInDate" to s.lastCheckInDate.take(10),
        "reminderHour" to s.reminderHour.coerceIn(0L, 23L),
        "reminderMinute" to s.reminderMinute.coerceIn(0L, 59L),
        "examNotifyDays" to SchoolScheduleSettings.formatDaysList(s.examNotifyDaysList()),
        "examNotifyHour" to s.examNotifyHour.coerceIn(0L, 23L),
        "examNotifyMinute" to s.examNotifyMinute.coerceIn(0L, 59L),
        "homeworkNotifyDays" to SchoolScheduleSettings.formatDaysList(s.homeworkNotifyDaysList()),
        "homeworkNotifyHour" to s.homeworkNotifyHour.coerceIn(0L, 23L),
        "homeworkNotifyMinute" to s.homeworkNotifyMinute.coerceIn(0L, 59L),
        "birthdayNotifyDays" to SchoolScheduleSettings.formatDaysList(s.birthdayNotifyDaysList()),
        "birthdayNotifyHour" to s.birthdayNotifyHour.coerceIn(0L, 23L),
        "birthdayNotifyMinute" to s.birthdayNotifyMinute.coerceIn(0L, 59L),
        "generalNotifyDays" to SchoolScheduleSettings.formatDaysList(s.generalNotifyDaysList()),
        "generalNotifyHour" to s.generalNotifyHour.coerceIn(0L, 23L),
        "generalNotifyMinute" to s.generalNotifyMinute.coerceIn(0L, 59L),
        "generalTimedMinutesBefore" to s.generalTimedMinutesBefore.coerceIn(-1L, 1440L),
        "examAlertRules" to s.examAlertRules.trim().take(16000),
        "homeworkAlertRules" to s.homeworkAlertRules.trim().take(16000),
        "birthdayAlertRules" to s.birthdayAlertRules.trim().take(16000),
        "generalDateAlertRules" to s.generalDateAlertRules.trim().take(16000),
        "generalTimedAlertRules" to s.generalTimedAlertRules.trim().take(16000),
        "skippedSchoolDates" to SchoolScheduleSettings.formatIsoDatesList(s.skippedSchoolDatesList()),
        "weeklyTimetable" to s.weeklyTimetable.trim().take(16000),
        "subjectTargets" to s.subjectTargets.trim().take(4000),
        "eveningDigestEnabled" to s.eveningDigestEnabled,
        "eveningDigestHour" to s.eveningDigestHour.coerceIn(0L, 23L),
        "eveningDigestMinute" to s.eveningDigestMinute.coerceIn(0L, 59L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun scheduleUpdatePayload(s: SchoolScheduleSettings): Map<String, Any> = mapOf(
        "monEnabled" to s.monEnabled, "monStart" to s.monStart, "monEnd" to s.monEnd,
        "tueEnabled" to s.tueEnabled, "tueStart" to s.tueStart, "tueEnd" to s.tueEnd,
        "wedEnabled" to s.wedEnabled, "wedStart" to s.wedStart, "wedEnd" to s.wedEnd,
        "thuEnabled" to s.thuEnabled, "thuStart" to s.thuStart, "thuEnd" to s.thuEnd,
        "friEnabled" to s.friEnabled, "friStart" to s.friStart, "friEnd" to s.friEnd,
        "satEnabled" to s.satEnabled, "satStart" to s.satStart, "satEnd" to s.satEnd,
        "sunEnabled" to s.sunEnabled, "sunStart" to s.sunStart, "sunEnd" to s.sunEnd,
        "dailyCheckInEnabled" to s.dailyCheckInEnabled,
        "lastCheckInDate" to s.lastCheckInDate.take(10),
        "reminderHour" to s.reminderHour.coerceIn(0L, 23L),
        "reminderMinute" to s.reminderMinute.coerceIn(0L, 59L),
        "examNotifyDays" to SchoolScheduleSettings.formatDaysList(s.examNotifyDaysList()),
        "examNotifyHour" to s.examNotifyHour.coerceIn(0L, 23L),
        "examNotifyMinute" to s.examNotifyMinute.coerceIn(0L, 59L),
        "homeworkNotifyDays" to SchoolScheduleSettings.formatDaysList(s.homeworkNotifyDaysList()),
        "homeworkNotifyHour" to s.homeworkNotifyHour.coerceIn(0L, 23L),
        "homeworkNotifyMinute" to s.homeworkNotifyMinute.coerceIn(0L, 59L),
        "birthdayNotifyDays" to SchoolScheduleSettings.formatDaysList(s.birthdayNotifyDaysList()),
        "birthdayNotifyHour" to s.birthdayNotifyHour.coerceIn(0L, 23L),
        "birthdayNotifyMinute" to s.birthdayNotifyMinute.coerceIn(0L, 59L),
        "generalNotifyDays" to SchoolScheduleSettings.formatDaysList(s.generalNotifyDaysList()),
        "generalNotifyHour" to s.generalNotifyHour.coerceIn(0L, 23L),
        "generalNotifyMinute" to s.generalNotifyMinute.coerceIn(0L, 59L),
        "generalTimedMinutesBefore" to s.generalTimedMinutesBefore.coerceIn(-1L, 1440L),
        "examAlertRules" to s.examAlertRules.trim().take(16000),
        "homeworkAlertRules" to s.homeworkAlertRules.trim().take(16000),
        "birthdayAlertRules" to s.birthdayAlertRules.trim().take(16000),
        "generalDateAlertRules" to s.generalDateAlertRules.trim().take(16000),
        "generalTimedAlertRules" to s.generalTimedAlertRules.trim().take(16000),
        "skippedSchoolDates" to SchoolScheduleSettings.formatIsoDatesList(s.skippedSchoolDatesList()),
        "weeklyTimetable" to s.weeklyTimetable.trim().take(16000),
        "subjectTargets" to s.subjectTargets.trim().take(4000),
        "eveningDigestEnabled" to s.eveningDigestEnabled,
        "eveningDigestHour" to s.eveningDigestHour.coerceIn(0L, 23L),
        "eveningDigestMinute" to s.eveningDigestMinute.coerceIn(0L, 59L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
