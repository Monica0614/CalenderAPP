package com.example.calendarapp.utils

import androidx.room.TypeConverter
import com.example.calendarapp.TaskType

class Converters {
    @TypeConverter
    fun fromTaskType(type: TaskType): String = type.name

    @TypeConverter
    fun toTaskType(value: String): TaskType = TaskType.valueOf(value)
}
