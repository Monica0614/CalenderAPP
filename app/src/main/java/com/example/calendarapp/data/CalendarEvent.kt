package com.example.calendarapp.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.calendarapp.data.CalendarSource
import java.util.Date

@Entity(
    tableName = "calendar_events",
    foreignKeys = [
        ForeignKey(
            entity = CalendarSource::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.NO_ACTION
        )
    ],
    indices = [
        Index(value = ["sourceId"])
    ]
)
data class CalendarEvent(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sourceId: Int,
    val eventId: String,
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val startTime: Date,
    val endTime: Date,
    val isAllDay: Boolean = false,
    val recurrenceRule: String? = null,
    val reminderMinutes: Int = 0,
    val organizer: String? = null,
    val url: String? = null,
    val isReadOnly: Boolean = false,
    val createdAt: Date = Date(),
    val updatedAt: Date = Date()
)