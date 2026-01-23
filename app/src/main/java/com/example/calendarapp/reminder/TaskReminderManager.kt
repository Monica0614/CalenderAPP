package com.example.calendarapp.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.calendarapp.MainActivity
import com.example.calendarapp.R
import com.example.calendarapp.Task
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 任务提醒管理器
 * 
 * 负责设置和取消任务提醒，以及显示提醒通知
 */
class TaskReminderManager(private val context: Context) {
    
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    
    /**
     * 检查是否具有设置精确闹钟的权限
     */
    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true // Android 12 以下版本不需要检查权限
        }
    }
    
    /**
     * 检查是否具有闹钟权限
     */
    fun hasAlarmPermission(): Boolean {
        // 对于 Android 12+ (API 31+)，需要检查 SCHEDULE_EXACT_ALARM 权限
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return alarmManager.canScheduleExactAlarms()
        }
        // 对于 Android 12 以下版本，默认有权限
        return true
    }
    
    /**
     * 检查是否具有通知权限
     */
    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return notificationManager.areNotificationsEnabled()
        }
        // Android 13 以下版本不需要运行时权限检查
        return true
    }
    
    /**
     * 获取当前Android版本信息
     */
    private fun getAndroidVersionInfo(): String {
        val sdkInt = Build.VERSION.SDK_INT
        val versionName = when {
            sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> "14 (Upside Down Cake)"
            sdkInt >= Build.VERSION_CODES.TIRAMISU -> "13 (Tiramisu)"
            sdkInt >= Build.VERSION_CODES.S -> "12 (Snow Cone)"
            sdkInt >= Build.VERSION_CODES.R -> "11 (Red Velvet Cake)"
            sdkInt >= Build.VERSION_CODES.Q -> "10 (Quince Tart)"
            sdkInt >= Build.VERSION_CODES.P -> "9 (Pie)"
            sdkInt >= Build.VERSION_CODES.O_MR1 -> "8.1 (Oreo)"
            sdkInt >= Build.VERSION_CODES.O -> "8.0 (Oreo)"
            sdkInt >= Build.VERSION_CODES.N_MR1 -> "7.1 (Nougat)"
            sdkInt >= Build.VERSION_CODES.N -> "7.0 (Nougat)"
            sdkInt >= Build.VERSION_CODES.M -> "6.0 (Marshmallow)"
            sdkInt >= Build.VERSION_CODES.LOLLIPOP_MR1 -> "5.1 (Lollipop)"
            sdkInt >= Build.VERSION_CODES.LOLLIPOP -> "5.0 (Lollipop)"
            sdkInt >= Build.VERSION_CODES.KITKAT -> "4.4 (KitKat)"
            else -> "4.3或更早版本"
        }
        return "Android $versionName (API $sdkInt)"
    }
    
    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "task_reminder_channel"
        private const val ALARM_NOTIFICATION_CHANNEL_ID = "alarm_reminder_channel"
        private const val NOTIFICATION_ID = 2001
        private const val ALARM_NOTIFICATION_ID = 3001
        private const val REQUEST_CODE_BASE = 2000
        
        // 提醒时间选项（分钟）
        val REMINDER_OPTIONS = mapOf(
            "不提醒" to 0,
            "提前5分钟" to 5,
            "提前10分钟" to 10,
            "提前15分钟" to 15,
            "提前30分钟" to 30,
            "提前1小时" to 60,
            "提前2小时" to 120,
            "提前1天" to 1440,
            "自定义时间" to -1  // -1表示自定义时间
        )
    }
    
    init {
        createNotificationChannel()
    }
    
    /**
     * 创建通知渠道（Android 8.0+需要）
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // 创建任务提醒通知渠道
            val taskReminderChannel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "任务提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "任务提醒通知"
                setShowBadge(true)
                enableLights(true)
                enableVibration(true)
                setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI, null)
            }
            
            // 创建闹钟提醒通知渠道
            val alarmReminderChannel = NotificationChannel(
                "alarm_reminder_channel",
                "闹钟提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "闹钟提醒通知"
                setShowBadge(true)
                enableLights(true)
                enableVibration(true)
                setSound(android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI, null)
                // 设置闹钟渠道的特殊属性
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 1000, 500, 1000, 500, 1000)
                // 设置为重要通知，确保在打盹模式下也能唤醒设备
                importance = NotificationManager.IMPORTANCE_HIGH
            }
            
            notificationManager.createNotificationChannel(taskReminderChannel)
            notificationManager.createNotificationChannel(alarmReminderChannel)
        }
    }
    
    /**
     * 设置任务提醒
     */
    fun setTaskReminder(task: Task): Boolean {
        android.util.Log.d("TaskReminderManager", "开始为任务 ${task.id} (${task.title}) 设置提醒")
        android.util.Log.d("TaskReminderManager", "当前系统: ${getAndroidVersionInfo()}")
        
        // 检查任务是否启用了提醒
        if (!task.hasReminder) {
            android.util.Log.d("TaskReminderManager", "任务 ${task.id} 没有启用提醒，取消现有提醒")
            cancelTaskReminder(task)
            return true
        }
        
        // 检查提醒设置是否有效
        if (task.reminderMinutes <= 0 && task.reminderTime == null) {
            android.util.Log.w("TaskReminderManager", "任务 ${task.id} 的提醒设置无效：reminderMinutes=${task.reminderMinutes}, reminderTime=${task.reminderTime}")
            cancelTaskReminder(task)
            return true
        }
        
        // 检查是否具有设置精确闹钟的权限
        if (!canScheduleExactAlarms()) {
            android.util.Log.w("TaskReminderManager", "没有设置精确闹钟的权限，无法为任务 ${task.id} 设置提醒")
            return false
        }
        
        // 计算提醒时间
        val reminderTime = calculateReminderTime(task)
        val currentTime = System.currentTimeMillis()
        
        // 检查提醒时间是否有效
        if (reminderTime <= currentTime) {
            android.util.Log.w("TaskReminderManager", "任务 ${task.id} 的提醒时间已过期，不设置提醒")
            return true
        }
        
        // 创建闹钟意图
        val alarmIntent = createAlarmIntent(task)
        
        try {
            // 根据Android版本使用不同的闹钟设置方法
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    // Android 12+ 使用 setExactAndAllowWhileIdle
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            reminderTime,
                            alarmIntent
                        )
                        android.util.Log.d("TaskReminderManager", "使用 setExactAndAllowWhileIdle 为任务 ${task.id} 设置闹钟提醒")
                    } else {
                        android.util.Log.w("TaskReminderManager", "Android 12+ 设备没有精确闹钟权限，无法为任务 ${task.id} 设置闹钟提醒")
                        return false
                    }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                    // Android 6.0-11 使用 setExactAndAllowWhileIdle
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminderTime,
                        alarmIntent
                    )
                    android.util.Log.d("TaskReminderManager", "使用 setExactAndAllowWhileIdle 为任务 ${task.id} 设置闹钟提醒")
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT -> {
                    // Android 4.4-5.1 使用 setExact
                    alarmManager.setExact(
                        AlarmManager.RTC_WAKEUP,
                        reminderTime,
                        alarmIntent
                    )
                    android.util.Log.d("TaskReminderManager", "使用 setExact 为任务 ${task.id} 设置闹钟提醒")
                }
                else -> {
                    // Android 4.3 及以下使用 set
                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        reminderTime,
                        alarmIntent
                    )
                    android.util.Log.d("TaskReminderManager", "使用 set 为任务 ${task.id} 设置闹钟提醒")
                }
            }
            
            // 格式化时间用于日志
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            android.util.Log.d("TaskReminderManager", "已为任务 ${task.id} (${task.title}) 设置闹钟提醒，提醒时间: ${dateFormat.format(Date(reminderTime))}")
            
            // 验证闹钟是否设置成功
            val alarmInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                try {
                    val alarmClock = alarmManager.nextAlarmClock
                    if (alarmClock != null) {
                        "下一个闹钟: ${dateFormat.format(Date(alarmClock.triggerTime))}"
                    } else {
                        "没有获取到下一个闹钟信息"
                    }
                } catch (e: Exception) {
                    "无法获取下一个闹钟信息: ${e.message}"
                }
            } else {
                "Android版本低于5.0，无法获取闹钟信息"
            }
            
            android.util.Log.d("TaskReminderManager", "闹钟设置验证: $alarmInfo")
            
            return true
        } catch (e: SecurityException) {
            android.util.Log.e("TaskReminderManager", "设置任务 ${task.id} 闹钟提醒时出现安全异常", e)
            e.printStackTrace()
            return false
        } catch (e: Exception) {
            android.util.Log.e("TaskReminderManager", "设置任务 ${task.id} 闹钟提醒时出现异常", e)
            e.printStackTrace()
            return false
        }
    }
    
    /**
     * 取消任务提醒
     */
    fun cancelTaskReminder(task: Task) {
        try {
            val intent = Intent(context, TaskReminderReceiver::class.java).apply {
                action = "TASK_REMINDER_${task.id}"
            }
            
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_BASE + task.id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            alarmManager.cancel(pendingIntent)
            android.util.Log.d("TaskReminderManager", "已取消任务 ${task.id} (${task.title}) 的提醒")
        } catch (e: Exception) {
            android.util.Log.e("TaskReminderManager", "取消任务 ${task.id} 提醒时出现异常", e)
            e.printStackTrace()
        }
    }
    
    /**
     * 计算提醒时间
     */
    private fun calculateReminderTime(task: Task): Long {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        
        try {
            val date = dateFormat.parse(task.date) ?: Date()
            val startTime = timeFormat.parse(task.startTime) ?: Date()
            
            val calendar = Calendar.getInstance().apply {
                time = date
                
                // 使用Calendar获取小时和分钟，避免使用已弃用的Date.hours和Date.minutes
                val startCalendar = Calendar.getInstance().apply {
                    time = startTime
                }
                
                set(Calendar.HOUR_OF_DAY, startCalendar.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, startCalendar.get(Calendar.MINUTE))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                
                // 如果有自定义提醒时间，使用自定义时间
                task.reminderTime?.let {
                    try {
                        val customTime = timeFormat.parse(it) ?: Date()
                        val customCalendar = Calendar.getInstance().apply {
                            time = customTime
                        }
                        
                        set(Calendar.HOUR_OF_DAY, customCalendar.get(Calendar.HOUR_OF_DAY))
                        set(Calendar.MINUTE, customCalendar.get(Calendar.MINUTE))
                        android.util.Log.d("TaskReminderManager", "任务 ${task.id} 使用自定义提醒时间: $it")
                    } catch (e: Exception) {
                        android.util.Log.e("TaskReminderManager", "解析任务 ${task.id} 的自定义提醒时间失败: $it", e)
                        // 如果解析失败，使用默认的提前分钟数
                        if (task.reminderMinutes > 0) {
                            add(Calendar.MINUTE, -task.reminderMinutes)
                        } else {
                            // 如果没有设置提醒分钟数，保持默认时间
                            android.util.Log.d("TaskReminderManager", "任务 ${task.id} 没有设置提醒分钟数，保持默认时间")
                        }
                    }
                } ?: run {
                    // 如果没有自定义时间，减去提醒分钟数
                    if (task.reminderMinutes > 0) {
                        add(Calendar.MINUTE, -task.reminderMinutes)
                        android.util.Log.d("TaskReminderManager", "任务 ${task.id} 使用提前 ${task.reminderMinutes} 分钟提醒")
                    }
                }
                
                // 检查提醒时间是否已经过去
                val currentTime = System.currentTimeMillis()
                if (timeInMillis <= currentTime) {
                    // 如果提醒时间已经过去，设置为明天的同一时间
                    add(Calendar.DAY_OF_MONTH, 1)
                    android.util.Log.d("TaskReminderManager", "任务 ${task.id} 的提醒时间已过去，调整为明天: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timeInMillis))}")
                }
            }
            
            val reminderTime = calendar.timeInMillis
            android.util.Log.d("TaskReminderManager", "任务 ${task.id} (${task.title}) 的提醒时间计算结果: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(reminderTime))}")
            
            return reminderTime
        } catch (e: Exception) {
            android.util.Log.e("TaskReminderManager", "计算任务 ${task.id} 的提醒时间时出错", e)
            // 如果计算失败，返回任务开始时间
            val fallbackTime: Long = try {
                val date = dateFormat.parse(task.date) ?: Date()
                val startTime = timeFormat.parse(task.startTime) ?: Date()
                
                Calendar.getInstance().apply {
                    time = date
                    val startCalendar = Calendar.getInstance().apply {
                        time = startTime
                    }
                    set(Calendar.HOUR_OF_DAY, startCalendar.get(Calendar.HOUR_OF_DAY))
                    set(Calendar.MINUTE, startCalendar.get(Calendar.MINUTE))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            } catch (e2: Exception) {
                android.util.Log.e("TaskReminderManager", "计算任务 ${task.id} 的备用时间也失败", e2)
                System.currentTimeMillis() + 60000 // 返回当前时间后1分钟作为最后的备用方案
            }
            
            android.util.Log.w("TaskReminderManager", "使用备用时间作为任务 ${task.id} 的提醒时间: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(fallbackTime))}")
            return fallbackTime
        }
    }
    
    /**
     * 创建闹钟意图
     */
    private fun createAlarmIntent(task: Task): PendingIntent {
        try {
            val intent = Intent(context, TaskReminderReceiver::class.java).apply {
                action = "TASK_REMINDER_${task.id}"
                putExtra("task_id", task.id)
                putExtra("task_title", task.title)
                putExtra("task_description", task.description)
                putExtra("task_date", task.date)
                putExtra("task_start_time", task.startTime)
            }
            
            return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_BASE + task.id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } catch (e: Exception) {
            android.util.Log.e("TaskReminderManager", "创建任务 ${task.id} 的闹钟意图时出现异常", e)
            throw e
        }
    }
    
    /**
     * 显示任务提醒通知
     */
    fun showTaskReminderNotification(
        taskId: Int,
        title: String,
        description: String?,
        date: String,
        startTime: String
    ) {
        try {
            android.util.Log.d("TaskReminderManager", "准备显示任务 $taskId ($title) 的提醒通知")
            
            // 检查通知权限
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (!notificationManager.areNotificationsEnabled()) {
                    android.util.Log.w("TaskReminderManager", "通知权限被禁用，无法显示任务 $taskId 的提醒通知")
                    return
                }
            }
            
            // 创建点击通知时的意图
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra("task_id", taskId)
                putExtra("open_task_detail", true)
            }
            
            val pendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_BASE + taskId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            // 创建通知
            val notificationBuilder = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("任务提醒")
                .setContentText(title)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // 在锁屏上显示
                
            // 添加大文本样式
            val bigText = if (description != null) {
                "$title\n时间: $date $startTime\n\n$description"
            } else {
                "$title\n时间: $date $startTime"
            }
            
            notificationBuilder.setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(bigText)
            )
            
            // 添加操作按钮
            val dismissIntent = Intent(context, TaskReminderReceiver::class.java).apply {
                action = "DISMISS_TASK_REMINDER_$taskId"
                putExtra("task_id", taskId)
            }
            
            val dismissPendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_BASE + taskId + 10000,
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            notificationBuilder.addAction(
                R.drawable.ic_check_circle,
                "忽略",
                dismissPendingIntent
            )
            
            // 设置通知声音和振动
            notificationBuilder.setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI)
            notificationBuilder.setVibrate(longArrayOf(0, 300, 200, 300))
            
            // 设置通知的优先级和重要性
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                notificationBuilder.setPriority(NotificationCompat.PRIORITY_HIGH)
            }
            
            // 显示通知
            val notification = notificationBuilder.build()
            notificationManager.notify(NOTIFICATION_ID + taskId, notification)
            
            // 记录通知显示时间
            val currentTime = System.currentTimeMillis()
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            android.util.Log.d("TaskReminderManager", "已显示任务 $taskId ($title) 的提醒通知，显示时间: ${dateFormat.format(Date(currentTime))}")
            
        } catch (e: SecurityException) {
            android.util.Log.e("TaskReminderManager", "显示任务 $taskId 提醒通知时出现安全异常，可能是权限问题", e)
            e.printStackTrace()
        } catch (e: Exception) {
            android.util.Log.e("TaskReminderManager", "显示任务 $taskId 提醒通知时出现异常", e)
            e.printStackTrace()
        }
    }
    
    /**
     * 显示闹钟提醒通知
     */
    fun showAlarmReminderNotification(
        taskId: Int,
        title: String,
        description: String?,
        date: String,
        startTime: String
    ) {
        try {
            android.util.Log.d("TaskReminderManager", "准备显示任务 $taskId ($title) 的闹钟提醒通知")
            
            // 检查通知权限
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (!notificationManager.areNotificationsEnabled()) {
                    android.util.Log.w("TaskReminderManager", "通知权限被禁用，无法显示任务 $taskId 的闹钟提醒通知")
                    return
                }
            }
            
            // 创建点击通知时的意图
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra("task_id", taskId)
                putExtra("open_task_detail", true)
            }
            
            val pendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_BASE + taskId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            // 创建闹钟通知
            val notificationBuilder = NotificationCompat.Builder(context, ALARM_NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("闹钟提醒")
                .setContentText(title)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // 在锁屏上显示
                .setSound(android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI)
                .setVibrate(longArrayOf(0, 1000, 500, 1000, 500, 1000)) // 闹钟振动模式
                .setOngoing(true) // 持续通知，直到用户关闭
                
            // 添加大文本样式
            val bigText = if (description != null) {
                "$title\n时间: $date $startTime\n\n$description"
            } else {
                "$title\n时间: $date $startTime"
            }
            
            notificationBuilder.setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(bigText)
            )
            
            // 添加操作按钮
            val dismissIntent = Intent(context, TaskReminderReceiver::class.java).apply {
                action = "DISMISS_ALARM_REMINDER_$taskId"
                putExtra("task_id", taskId)
            }
            
            val dismissPendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_BASE + taskId + 20000,
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            notificationBuilder.addAction(
                R.drawable.ic_check_circle,
                "关闭闹钟",
                dismissPendingIntent
            )
            
            // 设置通知的优先级和重要性
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                notificationBuilder.setPriority(NotificationCompat.PRIORITY_HIGH)
            }
            
            // 显示通知
            val notification = notificationBuilder.build()
            notificationManager.notify(ALARM_NOTIFICATION_ID + taskId, notification)
            
            // 记录通知显示时间
            val currentTime = System.currentTimeMillis()
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            android.util.Log.d("TaskReminderManager", "已显示任务 $taskId ($title) 的闹钟提醒通知，显示时间: ${dateFormat.format(Date(currentTime))}")
            
        } catch (e: SecurityException) {
            android.util.Log.e("TaskReminderManager", "显示任务 $taskId 闹钟提醒通知时出现安全异常，可能是权限问题", e)
            e.printStackTrace()
        } catch (e: Exception) {
            android.util.Log.e("TaskReminderManager", "显示任务 $taskId 闹钟提醒通知时出现异常", e)
            e.printStackTrace()
        }
    }
    
    /**
     * 取消闹钟提醒通知
     */
    fun cancelAlarmReminderNotification(taskId: Int) {
        try {
            notificationManager.cancel(ALARM_NOTIFICATION_ID + taskId)
            android.util.Log.d("TaskReminderManager", "已取消任务 $taskId 的闹钟提醒通知")
        } catch (e: Exception) {
            android.util.Log.e("TaskReminderManager", "取消任务 $taskId 闹钟提醒通知时出错", e)
            e.printStackTrace()
        }
    }
    
    /**
     * 取消所有任务提醒
     */
    fun cancelAllTaskReminders() {
        // 这里需要从数据库获取所有任务，然后逐个取消提醒
        // 由于这个方法可能需要在应用关闭时调用，所以需要谨慎处理
    }
    
    /**
     * 恢复所有任务提醒
     * 在应用启动时调用，为所有有提醒的任务重新设置提醒
     */
    fun restoreAllTaskReminders() {
        try {
            android.util.Log.d("TaskReminderManager", "开始恢复所有任务提醒")
            
            // 获取数据库实例
            val database = com.example.calendarapp.data.DatabaseProvider.getDatabase(context)
            val taskDao = database.taskDao()
            
            // 使用协程获取所有有提醒的任务
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val tasksWithReminder = taskDao.getAllTasksWithReminder()
                    android.util.Log.d("TaskReminderManager", "从数据库获取到 ${tasksWithReminder.size} 个有提醒的任务")
                    
                    var successCount = 0
                    var failCount = 0
                    
                    // 为每个任务重新设置提醒
                    tasksWithReminder.forEach { task ->
                        try {
                            if (task.hasReminder) {
                                setTaskReminder(task)
                                successCount++
                            }
                        } catch (e: Exception) {
                            android.util.Log.e("TaskReminderManager", "恢复任务 ${task.id} 提醒时出错", e)
                            failCount++
                        }
                    }
                    
                    android.util.Log.d("TaskReminderManager", "任务提醒恢复完成: 成功 $successCount 个，失败 $failCount 个")
                } catch (e: Exception) {
                    android.util.Log.e("TaskReminderManager", "恢复任务提醒时出错", e)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("TaskReminderManager", "恢复任务提醒时出错", e)
        }
    }
}