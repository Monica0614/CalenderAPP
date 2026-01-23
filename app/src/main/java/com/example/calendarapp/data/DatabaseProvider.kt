package com.example.calendarapp.data

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {
    private var instance: AppDatabase? = null

    // 从版本 1 迁移到版本 2
    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // 添加 type 和 priority 列
            database.execSQL("ALTER TABLE tasks ADD COLUMN type TEXT NOT NULL DEFAULT 'LIFE'")
            database.execSQL("ALTER TABLE tasks ADD COLUMN priority TEXT NOT NULL DEFAULT 'MEDIUM'")
        }
    }

    // 从版本 2 迁移到版本 3
    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // 添加 startTime 和 endTime 列
            database.execSQL("ALTER TABLE tasks ADD COLUMN startTime TEXT NOT NULL DEFAULT '09:00'")
            database.execSQL("ALTER TABLE tasks ADD COLUMN endTime TEXT NOT NULL DEFAULT '10:00'")
        }
    }

    // 从版本 3 迁移到版本 4
    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // 创建 calendar_sources 表
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS calendar_sources (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    type TEXT NOT NULL,
                    url TEXT NOT NULL,
                    color INTEGER NOT NULL,
                    isVisible INTEGER NOT NULL DEFAULT 1,
                    syncStatus TEXT NOT NULL DEFAULT 'IDLE',
                    lastSyncTime INTEGER,
                    nextSyncTime INTEGER,
                    syncInterval INTEGER NOT NULL DEFAULT 360,
                    errorMessage TEXT,
                    eventCount INTEGER NOT NULL DEFAULT 0,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
            """.trimIndent())

            // 创建 calendar_events 表
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS calendar_events (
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
            database.execSQL("CREATE INDEX IF NOT EXISTS index_calendar_events_eventId ON calendar_events (eventId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_calendar_events_startTime ON calendar_events (startTime)")
        }
    }

    // 从版本 4 迁移到版本 5
    private val MIGRATION_4_5 = object : Migration(4, 5) {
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
    }

    fun getDatabase(context: Context): AppDatabase {
        return instance ?: synchronized(this) {
            // 如果需要重置数据库，先清除它
            if (needsDatabaseReset()) {
                clearDatabase(context)
            }
            
            val newInstance = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "calendar_tasks.db"
            )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5) // 添加迁移路径
            .fallbackToDestructiveMigration() // 允许在迁移失败时重建数据库
            .build()
            instance = newInstance
            newInstance
        }
    }
    
    // 清除数据库并重新创建
    fun clearDatabase(context: Context) {
        instance?.let {
            it.close()
        }
        context.deleteDatabase("calendar_tasks.db")
        instance = null
    }
    
    // 检查是否需要清除数据库
    private fun needsDatabaseReset(): Boolean {
        // 在实际应用中，这里可以检查版本或其他条件
        // 现在我们返回 false，以避免每次启动时清除数据库
        // 这样可以确保用户的任务和订阅数据能够持久保存
        return false
    }
}
