package com.example.calendarapp.utils

import androidx.room.TypeConverter
import com.example.calendarapp.TaskPriority
import com.example.calendarapp.TaskType
import com.example.calendarapp.subscription.CalendarSourceType
import com.example.calendarapp.subscription.SyncStatus
import java.util.Date

class Converters {
    @TypeConverter
    fun fromTaskType(type: TaskType): String = type.name

    @TypeConverter
    fun toTaskType(value: String): TaskType = TaskType.valueOf(value)

    @TypeConverter
    fun fromTaskPriority(priority: TaskPriority): String = priority.name

    @TypeConverter
    fun toTaskPriority(value: String): TaskPriority = TaskPriority.valueOf(value)

    @TypeConverter
    fun fromCalendarSourceType(type: CalendarSourceType): String = type.name

    @TypeConverter
    fun toCalendarSourceType(value: String): CalendarSourceType = CalendarSourceType.valueOf(value)

    @TypeConverter
    fun fromSyncStatus(status: SyncStatus): String = status.name

    @TypeConverter
    fun toSyncStatus(value: String): SyncStatus = SyncStatus.valueOf(value)

    @TypeConverter
    fun fromDate(date: Date?): Long? = date?.time

    @TypeConverter
    fun toDate(timestamp: Long?): Date? = timestamp?.let { Date(it) }

    @TypeConverter
    fun fromStringList(list: List<String>?): String? = list?.joinToString(",")

    @TypeConverter
    fun toStringList(value: String?): List<String>? = value?.split(",")?.toList()

    @TypeConverter
    fun fromDateList(list: List<Date>?): String? = list?.joinToString(",") { it.time.toString() }

    @TypeConverter
    fun toDateList(value: String?): List<Date>? = value?.split(",")?.map { Date(it.toLong()) }?.toList()
}
