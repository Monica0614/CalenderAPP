package com.example.calendarapp.dailyword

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
import java.util.*

/**
 * 每日单词通知管理器
 * 
 * 负责设置每日单词的本地通知，每天固定时间推送
 */
class DailyWordNotificationManager(private val context: Context) {
    
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    
    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "daily_word_channel"
        private const val NOTIFICATION_ID = 1001
        private const val REQUEST_CODE = 1001
        private const val DAILY_WORD_NOTIFICATION_HOUR = 8 // 早上8点
        private const val DAILY_WORD_NOTIFICATION_MINUTE = 0
    }
    
    init {
        createNotificationChannel()
    }
    
    /**
     * 创建通知渠道（Android 8.0+需要）
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "每日单词",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "每日推送一个英语单词，帮助学习英语"
                setShowBadge(true)
                enableLights(true)
                enableVibration(true)
            }
            
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    /**
     * 设置每日单词通知
     */
    fun scheduleDailyWordNotification() {
        // 创建一个意图，用于点击通知时打开应用
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context, 
            REQUEST_CODE, 
            intent, 
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // 获取今日单词
        val dailyWordManager = DailyWordManager(context)
        val todayWord = dailyWordManager.getTodayWord()
        
        // 创建通知
        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("今日必备单词")
            .setContentText("${todayWord.word} - ${todayWord.meaning}")
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText("${todayWord.word} - ${todayWord.meaning}\n\n${todayWord.example}"))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        
        // 设置每日定时通知
        val calendar = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, DAILY_WORD_NOTIFICATION_HOUR)
            set(Calendar.MINUTE, DAILY_WORD_NOTIFICATION_MINUTE)
            set(Calendar.SECOND, 0)
            
            // 如果设置的时间已经过去，则设置为明天
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        
        // 创建精确的重复闹钟
        val alarmIntent = createAlarmIntent(todayWord)
        
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    alarmIntent
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    alarmIntent
                )
            } else {
                alarmManager.setRepeating(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    AlarmManager.INTERVAL_DAY,
                    alarmIntent
                )
            }
            
            // 立即显示一次通知（用于测试）
            showImmediateNotification(todayWord)
            
        } catch (e: SecurityException) {
            // 在某些设备上可能需要权限
            e.printStackTrace()
        }
    }
    
    /**
     * 创建闹钟意图
     */
    private fun createAlarmIntent(todayWord: DailyWord): PendingIntent {
        val intent = Intent(context, DailyWordNotificationReceiver::class.java).apply {
            action = "DAILY_WORD_NOTIFICATION"
            putExtra("word", todayWord.word)
            putExtra("meaning", todayWord.meaning)
            putExtra("example", todayWord.example)
        }
        
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
    
    /**
     * 立即显示通知（用于测试）
     */
    fun showImmediateNotification(todayWord: DailyWord? = null) {
        val word = todayWord ?: DailyWordManager(context).getTodayWord()
        
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("今日必备单词")
            .setContentText("${word.word} - ${word.meaning}")
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText("${word.word} - ${word.meaning}\n\n${word.example}"))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        
        notificationManager.notify(NOTIFICATION_ID, notification)
    }
    
    /**
     * 取消每日单词通知
     */
    fun cancelDailyWordNotification() {
        val intent = Intent(context, DailyWordNotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        alarmManager.cancel(pendingIntent)
        notificationManager.cancel(NOTIFICATION_ID)
    }
}