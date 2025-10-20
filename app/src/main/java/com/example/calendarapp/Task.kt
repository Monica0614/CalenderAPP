package com.example.calendarapp

import androidx.room.Entity
import androidx.room.PrimaryKey

// 枚举类保持不变
enum class TaskType {
    WORK, STUDY, LIFE, ENTERTAIN
}

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: String,                      // 所属日期，如 "2025-10-18"
    val title: String,
    val description: String? = null,
    var isDone: Boolean = false,
    val type: TaskType = TaskType.LIFE
)
