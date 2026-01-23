package com.example.calendarapp

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

// 任务类型枚举
enum class TaskType : Serializable {
    WORK, STUDY, LIFE, ENTERTAIN
}

// 任务优先级枚举
enum class TaskPriority : Serializable {
    HIGH, MEDIUM, LOW
}

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: String,                      // 所属日期，如 "2025-10-18"
    val title: String,
    val description: String? = null,
    var isDone: Boolean = false,
    val type: TaskType = TaskType.LIFE,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val startTime: String = "09:00",        // 任务开始时间，如 "09:00"
    val endTime: String = "10:00",          // 任务结束时间，如 "10:00"
    val hasReminder: Boolean = false,       // 是否有提醒
    val reminderMinutes: Int = 0,           // 提前多少分钟提醒，0表示不提醒
    val reminderTime: String? = null        // 自定义提醒时间，格式为 "HH:mm"
) : Serializable
