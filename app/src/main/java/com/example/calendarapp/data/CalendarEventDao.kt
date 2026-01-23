package com.example.calendarapp.data

import androidx.room.*
import com.example.calendarapp.data.CalendarEvent
import java.util.*

@Dao
interface CalendarEventDao {

    @Query("SELECT * FROM calendar_events ORDER BY startTime ASC")
    suspend fun getAllCalendarEvents(): List<CalendarEvent>

    @Query("SELECT * FROM calendar_events WHERE id = :id")
    suspend fun getCalendarEventById(id: Int): CalendarEvent?

    @Query("SELECT * FROM calendar_events WHERE sourceId = :sourceId")
    suspend fun getEventsBySourceId(sourceId: Int): List<CalendarEvent>

    @Query("SELECT * FROM calendar_events WHERE eventId = :eventId")
    suspend fun getEventByEventId(eventId: String): CalendarEvent?

    @Query("SELECT * FROM calendar_events WHERE strftime('%Y-%m-%d', startTime / 1000, 'unixepoch') = :date")
    suspend fun getEventsByDate(date: String): List<CalendarEvent>

    @Query("SELECT * FROM calendar_events WHERE strftime('%Y-%m-%d', startTime / 1000, 'unixepoch') BETWEEN :startDate AND :endDate")
    suspend fun getEventsBetweenDates(startDate: String, endDate: String): List<CalendarEvent>

    @Query("SELECT * FROM calendar_events WHERE sourceId IN (SELECT id FROM calendar_sources WHERE isVisible = 1)")
    suspend fun getEventsFromVisibleSources(): List<CalendarEvent>

    @Insert
    suspend fun insertCalendarEvent(calendarEvent: CalendarEvent): Long

    @Insert
    suspend fun insertCalendarEvents(calendarEvents: List<CalendarEvent>): List<Long>

    @Update
    suspend fun updateCalendarEvent(calendarEvent: CalendarEvent)

    @Delete
    suspend fun deleteCalendarEvent(calendarEvent: CalendarEvent)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun deleteCalendarEventById(id: Int)

    @Query("DELETE FROM calendar_events WHERE sourceId = :sourceId")
    suspend fun deleteEventsBySourceId(sourceId: Int)

    @Query("DELETE FROM calendar_events WHERE sourceId = :sourceId AND eventId NOT IN (:eventIds)")
    suspend fun deleteEventsNotInList(sourceId: Int, eventIds: List<String>)

    @Query("SELECT COUNT(*) FROM calendar_events WHERE sourceId = :sourceId")
    suspend fun getEventCountBySourceId(sourceId: Int): Int

    @Query("SELECT DISTINCT strftime('%Y-%m-%d', startTime / 1000, 'unixepoch') as date FROM calendar_events WHERE sourceId = :sourceId")
    suspend fun getEventDatesBySourceId(sourceId: Int): List<String>

    @Query("SELECT * FROM calendar_events WHERE title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%'")
    suspend fun searchEvents(query: String): List<CalendarEvent>

    @Query("SELECT * FROM calendar_events WHERE sourceId IN (SELECT id FROM calendar_sources WHERE isVisible = 1) AND strftime('%Y-%m-%d', startTime / 1000, 'unixepoch') BETWEEN :startDate AND :endDate")
    suspend fun getEventsFromVisibleSourcesBetweenDates(startDate: String, endDate: String): List<CalendarEvent>
}