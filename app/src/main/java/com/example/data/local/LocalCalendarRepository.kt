package com.example.data.local

import com.example.data.CalendarDataSource
import com.example.data.CalendarRepository
import com.example.domain.ParsedEventDraft
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

class LocalCalendarRepository(
    private val dao: LocalCalendarDao
) : CalendarDataSource {

    override fun observeEvents(userId: String): Flow<List<CalendarEvent>> =
        dao.observeEvents(userId).map { entities ->
            entities.map { it.toModel() }
        }

    override fun observeScheduleSettings(userId: String): Flow<SchoolScheduleSettings> =
        dao.observeSchedule(userId).map { entity ->
            entity?.toModel() ?: SchoolScheduleSettings.defaultForUser(userId)
        }

    override suspend fun ensureDefaultSchedule(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existing = dao.getScheduleSnapshot(userId)
            if (existing == null) {
                val defaults = SchoolScheduleSettings.defaultForUser(userId)
                dao.upsertSchedule(
                    LocalScheduleEntity.fromModel(userId, defaults, System.currentTimeMillis())
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Il titolo dell'evento non può essere vuoto."))
        }
        try {
            val now = System.currentTimeMillis()
            val entity = LocalEventEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                title = cleanTitle,
                category = category.name,
                startDate = startDate,
                endDate = if (endDate >= startDate) endDate else startDate,
                allDay = allDay,
                startTime = if (!allDay && !startTime.isNullOrBlank()) startTime else null,
                endTime = if (!allDay && !endTime.isNullOrBlank()) endTime else null,
                notes = notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                completed = false,
                recurrenceLabel = recurrenceLabel?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
                customAlerts = customAlerts?.trim()?.take(1500)?.takeIf { it.isNotEmpty() },
                attachments = attachments?.trim()?.take(1500)?.takeIf { it.isNotEmpty() },
                checklist = checklist?.trim()?.take(2000)?.takeIf { it.isNotEmpty() },
                subject = subject?.trim()?.take(50)?.takeIf { it.isNotEmpty() },
                grade = grade?.coerceIn(1.0, 10.0),
                createdAtMillis = now,
                updatedAtMillis = now
            )
            dao.upsertEvent(entity)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addEventsBatch(
        userId: String,
        drafts: List<ParsedEventDraft>,
        customAlerts: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (drafts.isEmpty()) return@withContext Result.success(Unit)
        try {
            val baseNow = System.currentTimeMillis()
            val entities = drafts.take(1200).mapIndexedNotNull { idx, draft ->
                val cleanTitle = draft.title.trim().take(120)
                if (cleanTitle.isBlank()) return@mapIndexedNotNull null
                val startIso = draft.startDate.toIsoString()
                val endIso = draft.endDate.toIsoString()
                val alerts = if (draft.turnsOffSchoolForDay && customAlerts == null) "NONE" else customAlerts
                LocalEventEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    title = cleanTitle,
                    category = draft.category.name,
                    startDate = startIso,
                    endDate = if (endIso >= startIso) endIso else startIso,
                    allDay = draft.allDay,
                    startTime = if (!draft.allDay) draft.startTime?.formatHHmm() else null,
                    endTime = if (!draft.allDay) draft.endTime?.formatHHmm() else null,
                    notes = draft.notes.trim().take(500).takeIf { it.isNotEmpty() },
                    completed = false,
                    recurrenceLabel = draft.recurrenceLabel?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
                    customAlerts = alerts?.trim()?.take(1500)?.takeIf { it.isNotEmpty() },
                    attachments = draft.attachments?.trim()?.take(1500)?.takeIf { it.isNotEmpty() },
                    checklist = draft.checklist?.trim()?.take(2000)?.takeIf { it.isNotEmpty() },
                    subject = draft.subject?.trim()?.take(50)?.takeIf { it.isNotEmpty() },
                    createdAtMillis = baseNow + idx,
                    updatedAtMillis = baseNow + idx
                )
            }
            if (entities.isNotEmpty()) {
                entities.chunked(400).forEach { chunk ->
                    dao.upsertEvents(chunk)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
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
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isBlank() || eventId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Dati evento non validi."))
        }
        try {
            val existing = dao.getEventById(userId, eventId)
            val now = System.currentTimeMillis()
            val updated = LocalEventEntity(
                id = eventId,
                userId = userId,
                title = cleanTitle,
                category = category.name,
                startDate = startDate,
                endDate = if (endDate >= startDate) endDate else startDate,
                allDay = allDay,
                startTime = if (!allDay && !startTime.isNullOrBlank()) startTime else null,
                endTime = if (!allDay && !endTime.isNullOrBlank()) endTime else null,
                notes = notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                completed = completed,
                recurrenceLabel = recurrenceLabel?.trim()?.take(60)?.takeIf { it.isNotEmpty() }
                    ?: existing?.recurrenceLabel,
                customAlerts = customAlerts?.trim()?.take(1500)?.takeIf { it.isNotEmpty() },
                attachments = attachments?.trim()?.take(1500)?.takeIf { it.isNotEmpty() },
                checklist = checklist?.trim()?.take(2000)?.takeIf { it.isNotEmpty() },
                subject = subject?.trim()?.take(50)?.takeIf { it.isNotEmpty() },
                grade = grade?.coerceIn(1.0, 10.0),
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
            dao.upsertEvent(updated)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateEventChecklist(
        userId: String,
        eventId: String,
        checklist: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (eventId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ID evento non valido."))
        }
        try {
            val clean = checklist?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }
            dao.updateChecklist(userId, eventId, clean, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateEventGrade(
        userId: String,
        eventId: String,
        subject: String?,
        grade: Double?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (eventId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ID evento non valido."))
        }
        try {
            val cleanSub = subject?.trim()?.take(50)?.takeIf { it.isNotEmpty() }
            val cleanGrade = grade?.coerceIn(1.0, 10.0)
            dao.updateGrade(userId, eventId, cleanSub, cleanGrade, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun toggleEventCompleted(
        userId: String,
        eventId: String,
        completed: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (eventId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ID evento non valido."))
        }
        try {
            dao.updateCompleted(userId, eventId, completed, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun markEventsCompletedBatch(
        userId: String,
        eventIds: Set<String>,
        completed: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val validIds = eventIds.filter { it.isNotBlank() }
        if (validIds.isEmpty()) return@withContext Result.success(Unit)
        try {
            dao.updateCompletedBatch(userId, validIds, completed, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteEvent(userId: String, eventId: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (eventId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ID evento non valido."))
        }
        try {
            dao.deleteEvent(userId, eventId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteEventsBatch(userId: String, eventIds: Set<String>): Result<Unit> = withContext(Dispatchers.IO) {
        val validIds = eventIds.filter { it.isNotBlank() }
        if (validIds.isEmpty()) return@withContext Result.success(Unit)
        try {
            dao.deleteEventsBatch(userId, validIds)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveScheduleSettings(
        userId: String,
        settings: SchoolScheduleSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            dao.upsertSchedule(
                LocalScheduleEntity.fromModel(userId, settings, System.currentTimeMillis())
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun markCheckInDone(userId: String, dateIso: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val current = dao.getScheduleSnapshot(userId)?.toModel()
                ?: SchoolScheduleSettings.defaultForUser(userId)
            val updated = current.copy(lastCheckInDate = dateIso.take(10))
            dao.upsertSchedule(
                LocalScheduleEntity.fromModel(userId, updated, System.currentTimeMillis())
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * When a user in local guest mode signs into a Google account from Settings,
     * safely copy any local events into their Firestore account and clear local staging rows.
     */
    suspend fun migrateLocalGuestDataToCloud(
        cloudRepository: CalendarRepository,
        cloudUserId: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val localEvents = dao.getEventsSnapshot(LOCAL_GUEST_USER_ID)
            var migrated = 0
            if (localEvents.isNotEmpty()) {
                val simpleEvents = mutableListOf<LocalEventEntity>()
                val richEvents = mutableListOf<LocalEventEntity>()
                localEvents.forEach { ev ->
                    if (ev.checklist != null || ev.grade != null || ev.customAlerts != null || ev.attachments != null || ev.completed) {
                        richEvents.add(ev)
                    } else {
                        simpleEvents.add(ev)
                    }
                }
                if (simpleEvents.isNotEmpty()) {
                    val drafts = simpleEvents.map { ev ->
                        val model = ev.toModel()
                        ParsedEventDraft(
                            title = model.title,
                            category = model.categoryEnum,
                            startDate = model.startAppDate,
                            endDate = model.endAppDate,
                            allDay = model.allDay,
                            startTime = model.startAppTime,
                            endTime = model.endAppTime,
                            notes = model.notes.orEmpty(),
                            recurrenceLabel = model.recurrenceLabel,
                            subject = model.subject
                        )
                    }
                    val batchRes = cloudRepository.addEventsBatch(cloudUserId, drafts)
                    if (batchRes.isFailure) {
                        return@withContext Result.failure(batchRes.exceptionOrNull() ?: IllegalStateException("Migrazione fallita"))
                    }
                }
                richEvents.forEach { ev ->
                    val addRes = cloudRepository.addEvent(
                        userId = cloudUserId,
                        title = ev.title,
                        category = EventCategory.fromRaw(ev.category),
                        startDate = ev.startDate,
                        endDate = ev.endDate,
                        allDay = ev.allDay,
                        startTime = ev.startTime,
                        endTime = ev.endTime,
                        notes = ev.notes,
                        recurrenceLabel = ev.recurrenceLabel,
                        customAlerts = ev.customAlerts,
                        attachments = ev.attachments,
                        checklist = ev.checklist,
                        subject = ev.subject,
                        grade = ev.grade
                    )
                    if (addRes.isFailure) {
                        return@withContext Result.failure(addRes.exceptionOrNull() ?: IllegalStateException("Migrazione fallita"))
                    }
                }
                migrated = localEvents.size
                dao.clearAllEventsForUser(LOCAL_GUEST_USER_ID)
            }
            val localSched = dao.getScheduleSnapshot(LOCAL_GUEST_USER_ID)
            if (localSched != null) {
                cloudRepository.saveScheduleSettings(cloudUserId, localSched.toModel().copy(userId = cloudUserId))
                dao.clearScheduleForUser(LOCAL_GUEST_USER_ID)
            }
            Result.success(migrated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val LOCAL_GUEST_USER_ID = "local_guest"
    }
}
