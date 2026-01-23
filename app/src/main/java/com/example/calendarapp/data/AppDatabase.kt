package com.example.calendarapp.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.calendarapp.Task
import com.example.calendarapp.data.CalendarSource
import com.example.calendarapp.data.CalendarEvent
import com.example.calendarapp.utils.Converters

@Database(entities = [Task::class, CalendarSource::class, CalendarEvent::class], version = 8, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun calendarSourceDao(): CalendarSourceDao
    abstract fun calendarEventDao(): CalendarEventDao

    companion object {
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // 删除旧的表
                database.execSQL("DROP TABLE IF EXISTS calendar_events")
                
                // 创建新的表
                database.execSQL("""
                    CREATE TABLE calendar_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sourceId INTEGER NOT NULL,
                        eventId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT,
                        location TEXT,
                        startTime INTEGER NOT NULL,
                        endTime INTEGER NOT NULL,
                        isAllDay INTEGER NOT NULL DEFAULT 0,
                        recurrenceRule TEXT,
                        recurrenceExceptionDates TEXT,
                        reminderMinutes INTEGER NOT NULL DEFAULT 0,
                        organizer TEXT,
                        attendees TEXT,
                        categories TEXT,
                        url TEXT,
                        color INTEGER,
                        isReadOnly INTEGER NOT NULL DEFAULT 1,
                        lastModified INTEGER,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY (sourceId) REFERENCES calendar_sources (id) ON DELETE CASCADE
                    )
                """.trimIndent())
                
                // 创建索引
                database.execSQL("CREATE INDEX IF NOT EXISTS index_calendar_events_sourceId ON calendar_events (sourceId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_calendar_events_startTime ON calendar_events (startTime)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_calendar_events_eventId ON calendar_events (eventId)")
            }
            
            val MIGRATION_5_6 = object : Migration(5, 6) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    // 为tasks表添加提醒相关字段
                    database.execSQL("ALTER TABLE tasks ADD COLUMN hasReminder INTEGER NOT NULL DEFAULT 0")
                    database.execSQL("ALTER TABLE tasks ADD COLUMN reminderMinutes INTEGER NOT NULL DEFAULT 0")
                    database.execSQL("ALTER TABLE tasks ADD COLUMN reminderTime TEXT")
                }
            }
        }
    }
}
