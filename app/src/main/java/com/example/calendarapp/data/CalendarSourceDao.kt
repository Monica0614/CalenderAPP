package com.example.calendarapp.data

import androidx.room.*
import com.example.calendarapp.data.CalendarSource
import com.example.calendarapp.subscription.SyncStatus
import java.util.Date

@Dao
interface CalendarSourceDao {

    @Query("SELECT * FROM calendar_sources ORDER BY createdAt DESC")
    suspend fun getAllCalendarSources(): List<CalendarSource>

    @Query("SELECT * FROM calendar_sources WHERE id = :id")
    suspend fun getCalendarSourceById(id: Int): CalendarSource?

    @Query("SELECT * FROM calendar_sources WHERE name = :name")
    suspend fun getCalendarSourceByName(name: String): CalendarSource?

    @Query("SELECT * FROM calendar_sources WHERE isVisible = 1")
    suspend fun getVisibleCalendarSources(): List<CalendarSource>

    @Query("SELECT * FROM calendar_sources WHERE type = :type")
    suspend fun getCalendarSourcesByType(type: com.example.calendarapp.subscription.CalendarSourceType): List<CalendarSource>

    @Insert
    suspend fun insertCalendarSource(calendarSource: CalendarSource): Long

    @Update
    suspend fun updateCalendarSource(calendarSource: CalendarSource)

    @Delete
    suspend fun deleteCalendarSource(calendarSource: CalendarSource)

    @Query("DELETE FROM calendar_sources WHERE id = :id")
    suspend fun deleteCalendarSourceById(id: Int)

    @Query("UPDATE calendar_sources SET syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: Int, status: SyncStatus)

    @Query("UPDATE calendar_sources SET lastSyncTime = :time, syncStatus = :status WHERE id = :id")
    suspend fun updateLastSyncTime(id: Int, time: java.util.Date, status: SyncStatus)

    @Query("UPDATE calendar_sources SET errorMessage = :message WHERE id = :id")
    suspend fun updateErrorMessage(id: Int, message: String?)

    @Query("UPDATE calendar_sources SET eventCount = :count WHERE id = :id")
    suspend fun updateEventCount(id: Int, count: Int)

    @Query("UPDATE calendar_sources SET isVisible = :visible WHERE id = :id")
    suspend fun updateVisibility(id: Int, visible: Boolean)

    @Query("UPDATE calendar_sources SET nextSyncTime = :nextSyncTime WHERE id = :id")
    suspend fun updateNextSyncTime(id: Int, nextSyncTime: Date)

    @Query("SELECT COUNT(*) FROM calendar_sources")
    suspend fun getCalendarSourcesCount(): Int
}