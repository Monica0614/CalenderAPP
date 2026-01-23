package com.example.calendarapp.data

import androidx.room.*
import com.example.calendarapp.Task


@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks WHERE date = :date")
    suspend fun getTasksByDate(date: String): List<Task>

    @Insert
    suspend fun insertTask(task: Task)

    @Update
    suspend fun updateTask(task: Task)

    @Delete
    suspend fun deleteTask(task: Task)

    @Query("SELECT * FROM tasks WHERE date BETWEEN :startDate AND :endDate")
    suspend fun getTasksBetween(startDate: String, endDate: String): List<Task>
    
    @Query("SELECT * FROM tasks WHERE hasReminder = 1")
    suspend fun getAllTasksWithReminder(): List<Task>
    
    @Query("SELECT * FROM tasks")
    suspend fun getAllTasks(): List<Task>
}
