package com.example.calendarapp.reminder

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.calendarapp.Task

/**
 * 任务提醒接收器
 *
 * 接收闹钟广播并显示任务提醒通知
 */
class TaskReminderReceiver : BroadcastReceiver() {
    
    companion object {
        private const val TAG = "TaskReminderReceiver"
    }
    
    override fun onReceive(context: Context, intent: Intent) {
        try {
            val action = intent.action ?: run {
                Log.e(TAG, "接收到的广播没有action")
                return
            }
            
            Log.d(TAG, "接收到广播: $action")
            
            // 检查设备是否处于打盹模式
            val isDeviceIdle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val powerManager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                powerManager?.isDeviceIdleMode ?: false
            } else {
                false
            }
            
            Log.d(TAG, "设备是否处于打盹模式: $isDeviceIdle")
            
            if (action.startsWith("TASK_REMINDER_")) {
                // 处理任务提醒
                val taskId = intent.getIntExtra("task_id", -1)
                val title = intent.getStringExtra("task_title") ?: "任务提醒"
                val description = intent.getStringExtra("task_description")
                val date = intent.getStringExtra("task_date") ?: ""
                val startTime = intent.getStringExtra("task_start_time") ?: ""
                
                Log.d(TAG, "处理任务提醒: ID=$taskId, 标题=$title, 日期=$date, 时间=$startTime")
                
                if (taskId != -1) {
                    // 检查通知权限
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        if (!notificationManager.areNotificationsEnabled()) {
                            Log.w(TAG, "通知权限被禁用，无法显示任务 $taskId 的提醒通知")
                            return
                        }
                    }
                    
                    // 显示闹钟提醒通知
                    showAlarmReminderNotification(context, taskId, title, description, date, startTime)
                } else {
                    Log.w(TAG, "任务ID无效，无法显示提醒通知")
                }
            } else if (action.startsWith("DISMISS_TASK_REMINDER_")) {
                // 处理忽略提醒
                val taskId = intent.getIntExtra("task_id", -1)
                Log.d(TAG, "忽略任务提醒: ID=$taskId")
                
                if (taskId != -1) {
                    dismissTaskReminderNotification(context, taskId)
                } else {
                    Log.w(TAG, "任务ID无效，无法忽略提醒通知")
                }
            } else if (action.startsWith("DISMISS_ALARM_REMINDER_")) {
                // 处理忽略闹钟提醒
                val taskId = intent.getIntExtra("task_id", -1)
                Log.d(TAG, "忽略闹钟提醒: ID=$taskId")
                
                if (taskId != -1) {
                    dismissAlarmReminderNotification(context, taskId)
                } else {
                    Log.w(TAG, "任务ID无效，无法忽略闹钟提醒通知")
                }
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "处理广播时出现安全异常，可能是权限问题", e)
            e.printStackTrace()
        } catch (e: Exception) {
            Log.e(TAG, "处理广播时出现异常", e)
            e.printStackTrace()
        }
    }
    
    /**
     * 显示任务提醒通知
     */
    private fun showTaskReminderNotification(
        context: Context,
        taskId: Int,
        title: String,
        description: String?,
        date: String,
        startTime: String
    ) {
        try {
            Log.d(TAG, "准备显示任务提醒通知: ID=$taskId, 标题=$title, 日期=$date, 时间=$startTime")
            
            // 检查通知权限
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (!notificationManager.areNotificationsEnabled()) {
                    Log.w(TAG, "通知权限被禁用，无法显示任务 $taskId 的提醒通知")
                    return
                }
            }
            
            // 检查设备是否处于打盹模式
            val isDeviceIdle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val powerManager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                powerManager?.isDeviceIdleMode ?: false
            } else {
                false
            }
            
            if (isDeviceIdle) {
                Log.d(TAG, "设备处于打盹模式，尝试使用高优先级显示通知")
            }
            
            val reminderManager = TaskReminderManager(context)
            reminderManager.showTaskReminderNotification(taskId, title, description, date, startTime)
            
            Log.d(TAG, "任务提醒通知已显示: ID=$taskId, 标题=$title")
            
            // 记录通知显示时间，用于调试
            val currentTime = System.currentTimeMillis()
            val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
            Log.d(TAG, "通知显示时间: ${dateFormat.format(java.util.Date(currentTime))}")
            
        } catch (e: SecurityException) {
            Log.e(TAG, "显示任务提醒通知时出现安全异常，可能是权限问题: ID=$taskId, 标题=$title", e)
            e.printStackTrace()
        } catch (e: Exception) {
            Log.e(TAG, "显示任务提醒通知时出错: ID=$taskId, 标题=$title", e)
            e.printStackTrace()
        }
    }
    
    /**
     * 显示闹钟提醒通知
     */
    private fun showAlarmReminderNotification(
        context: Context,
        taskId: Int,
        title: String,
        description: String?,
        date: String,
        startTime: String
    ) {
        try {
            Log.d(TAG, "准备显示闹钟提醒通知: ID=$taskId, 标题=$title, 日期=$date, 时间=$startTime")
            
            // 检查通知权限
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (!notificationManager.areNotificationsEnabled()) {
                    Log.w(TAG, "通知权限被禁用，无法显示任务 $taskId 的闹钟提醒通知")
                    return
                }
            }
            
            // 检查设备是否处于打盹模式
            val isDeviceIdle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val powerManager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                powerManager?.isDeviceIdleMode ?: false
            } else {
                false
            }
            
            if (isDeviceIdle) {
                Log.d(TAG, "设备处于打盹模式，尝试使用高优先级显示闹钟通知")
            }
            
            val reminderManager = TaskReminderManager(context)
            reminderManager.showAlarmReminderNotification(taskId, title, description, date, startTime)
            
            Log.d(TAG, "闹钟提醒通知已显示: ID=$taskId, 标题=$title")
            
            // 记录通知显示时间，用于调试
            val currentTime = System.currentTimeMillis()
            val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
            Log.d(TAG, "闹钟通知显示时间: ${dateFormat.format(java.util.Date(currentTime))}")
            
        } catch (e: SecurityException) {
            Log.e(TAG, "显示闹钟提醒通知时出现安全异常，可能是权限问题: ID=$taskId, 标题=$title", e)
            e.printStackTrace()
        } catch (e: Exception) {
            Log.e(TAG, "显示闹钟提醒通知时出错: ID=$taskId, 标题=$title", e)
            e.printStackTrace()
        }
    }
    
    /**
     * 忽略任务提醒通知
     */
    private fun dismissTaskReminderNotification(context: Context, taskId: Int) {
        try {
            Log.d(TAG, "准备忽略任务提醒通知: ID=$taskId")
            
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(2001 + taskId) // 2001是基础通知ID，加上任务ID作为唯一标识
            Log.d(TAG, "任务提醒通知已忽略: ID=$taskId")
        } catch (e: Exception) {
            Log.e(TAG, "忽略任务提醒通知时出错: ID=$taskId", e)
            e.printStackTrace()
        }
    }
    
    /**
     * 忽略闹钟提醒通知
     */
    private fun dismissAlarmReminderNotification(context: Context, taskId: Int) {
        try {
            Log.d(TAG, "准备忽略闹钟提醒通知: ID=$taskId")
            
            val reminderManager = TaskReminderManager(context)
            reminderManager.cancelAlarmReminderNotification(taskId)
            
            Log.d(TAG, "闹钟提醒通知已忽略: ID=$taskId")
        } catch (e: Exception) {
            Log.e(TAG, "忽略闹钟提醒通知时出错: ID=$taskId", e)
            e.printStackTrace()
        }
    }
}