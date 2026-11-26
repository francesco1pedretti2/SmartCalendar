package com.example.data

import com.example.domain.ParsedEventDraft
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import kotlinx.coroutines.flow.Flow

interface CalendarDataSource {
    fun observeEvents(userId: String): Flow<List<CalendarEvent>>

    fun observeScheduleSettings(userId: String): Flow<SchoolScheduleSettings>

    suspend fun ensureDefaultSchedule(userId: String): Result<Unit>

    suspend fun addEvent(
        userId: String,
        title: String,
        category: EventCategory,
        startDate: String,
        endDate: String,
        allDay: Boolean,
        startTime: String?,
        endTime: String?,
        notes: String?,
        recurrenceLabel: String? = null,
        customAlerts: String? = null,
        attachments: String? = null,
        checklist: String? = null,
        subject: String? = null,
        grade: Double? = null
    ): Result<Unit>

    suspend fun addEventsBatch(
        userId: String,
        drafts: List<ParsedEventDraft>,
        customAlerts: String? = null
    ): Result<Unit>

    suspend fun updateEvent(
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
        recurrenceLabel: String? = null,
        customAlerts: String? = null,
        attachments: String? = null,
        checklist: String? = null,
        subject: String? = null,
        grade: Double? = null
    ): Result<Unit>

    suspend fun updateEventChecklist(
        userId: String,
        eventId: String,
        checklist: String?
    ): Result<Unit>

    suspend fun updateEventGrade(
        userId: String,
        eventId: String,
        subject: String?,
        grade: Double?
    ): Result<Unit>

    suspend fun toggleEventCompleted(
        userId: String,
        eventId: String,
        completed: Boolean
    ): Result<Unit>

    suspend fun markEventsCompletedBatch(
        userId: String,
        eventIds: Set<String>,
        completed: Boolean
    ): Result<Unit>

    suspend fun deleteEvent(userId: String, eventId: String): Result<Unit>

    suspend fun deleteEventsBatch(userId: String, eventIds: Set<String>): Result<Unit>

    suspend fun saveScheduleSettings(
        userId: String,
        settings: SchoolScheduleSettings
    ): Result<Unit>

    suspend fun markCheckInDone(userId: String, dateIso: String): Result<Unit>
}
