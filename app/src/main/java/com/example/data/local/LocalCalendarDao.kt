package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalCalendarDao {

    @Query(
        "SELECT * FROM local_events WHERE userId = :userId " +
            "ORDER BY startDate ASC, COALESCE(startTime, '00:00') ASC, createdAtMillis ASC"
    )
    fun observeEvents(userId: String): Flow<List<LocalEventEntity>>

    @Query(
        "SELECT * FROM local_events WHERE userId = :userId " +
            "ORDER BY startDate ASC, COALESCE(startTime, '00:00') ASC"
    )
    suspend fun getEventsSnapshot(userId: String): List<LocalEventEntity>

    @Query("SELECT * FROM local_events WHERE userId = :userId AND id = :eventId LIMIT 1")
    suspend fun getEventById(userId: String, eventId: String): LocalEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: LocalEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvents(events: List<LocalEventEntity>)

    @Query("UPDATE local_events SET completed = :completed, updatedAtMillis = :updatedAt WHERE userId = :userId AND id = :eventId")
    suspend fun updateCompleted(userId: String, eventId: String, completed: Boolean, updatedAt: Long)

    @Query("UPDATE local_events SET checklist = :checklist, updatedAtMillis = :updatedAt WHERE userId = :userId AND id = :eventId")
    suspend fun updateChecklist(userId: String, eventId: String, checklist: String?, updatedAt: Long)

    @Query("UPDATE local_events SET subject = :subject, grade = :grade, updatedAtMillis = :updatedAt WHERE userId = :userId AND id = :eventId")
    suspend fun updateGrade(userId: String, eventId: String, subject: String?, grade: Double?, updatedAt: Long)

    @Transaction
    suspend fun updateCompletedBatch(userId: String, eventIds: List<String>, completed: Boolean, updatedAt: Long) {
        eventIds.chunked(100).forEach { chunk ->
            updateCompletedChunk(userId, chunk, completed, updatedAt)
        }
    }

    @Query("UPDATE local_events SET completed = :completed, updatedAtMillis = :updatedAt WHERE userId = :userId AND id IN (:ids)")
    suspend fun updateCompletedChunk(userId: String, ids: List<String>, completed: Boolean, updatedAt: Long)

    @Query("DELETE FROM local_events WHERE userId = :userId AND id = :eventId")
    suspend fun deleteEvent(userId: String, eventId: String)

    @Transaction
    suspend fun deleteEventsBatch(userId: String, eventIds: List<String>) {
        eventIds.chunked(100).forEach { chunk ->
            deleteEventsChunk(userId, chunk)
        }
    }

    @Query("DELETE FROM local_events WHERE userId = :userId AND id IN (:ids)")
    suspend fun deleteEventsChunk(userId: String, ids: List<String>)

    @Query("DELETE FROM local_events WHERE userId = :userId")
    suspend fun clearAllEventsForUser(userId: String)

    @Query("SELECT * FROM local_school_schedule WHERE userId = :userId LIMIT 1")
    fun observeSchedule(userId: String): Flow<LocalScheduleEntity?>

    @Query("SELECT * FROM local_school_schedule WHERE userId = :userId LIMIT 1")
    suspend fun getScheduleSnapshot(userId: String): LocalScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(schedule: LocalScheduleEntity)

    @Query("DELETE FROM local_school_schedule WHERE userId = :userId")
    suspend fun clearScheduleForUser(userId: String)
}
