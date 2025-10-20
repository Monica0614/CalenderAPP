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
    val priority: TaskPriority = TaskPriority.MEDIUM
) : Serializable
