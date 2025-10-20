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

    fun getDatabase(context: Context): AppDatabase {
        return instance ?: synchronized(this) {
            val newInstance = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "calendar_tasks.db"
            )
            .addMigrations(MIGRATION_1_2) // 添加迁移路径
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
}
