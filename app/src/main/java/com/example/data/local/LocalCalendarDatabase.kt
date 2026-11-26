package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LocalEventEntity::class,
        LocalScheduleEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class LocalCalendarDatabase : RoomDatabase() {
    abstract fun calendarDao(): LocalCalendarDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_events ADD COLUMN checklist TEXT")
                db.execSQL("ALTER TABLE local_events ADD COLUMN subject TEXT")
                db.execSQL("ALTER TABLE local_events ADD COLUMN grade REAL")
                db.execSQL("ALTER TABLE local_school_schedule ADD COLUMN weeklyTimetable TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE local_school_schedule ADD COLUMN subjectTargets TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE local_school_schedule ADD COLUMN eveningDigestEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE local_school_schedule ADD COLUMN eveningDigestHour INTEGER NOT NULL DEFAULT 20")
                db.execSQL("ALTER TABLE local_school_schedule ADD COLUMN eveningDigestMinute INTEGER NOT NULL DEFAULT 30")
            }
        }

        @Volatile
        private var INSTANCE: LocalCalendarDatabase? = null

        fun getInstance(context: Context): LocalCalendarDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalCalendarDatabase::class.java,
                    "smartcalendar_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
