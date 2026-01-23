package com.example.calendarapp.dailyword

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.calendarapp.MainActivity
import com.example.calendarapp.R

/**
 * 每日单词通知接收器
 * 
 * 接收闹钟广播并显示每日单词通知
 */
class DailyWordNotificationReceiver : BroadcastReceiver() {
    
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "DAILY_WORD_NOTIFICATION") {
            val word = intent.getStringExtra("word") ?: "focus"
            val meaning = intent.getStringExtra("meaning") ?: "专注"
            val example = intent.getStringExtra("example") ?: "Focus on what matters."
            
            showDailyWordNotification(context, word, meaning, example)
            
            // 重新设置第二天的通知
            val notificationManager = DailyWordNotificationManager(context)
            notificationManager.scheduleDailyWordNotification()
        }
    }
    
    /**
     * 显示每日单词通知
     */
    private fun showDailyWordNotification(context: Context, word: String, meaning: String, example: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        // 创建点击通知时的意图
        val appIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context,
            1001,
            appIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // 创建通知
        val notification = NotificationCompat.Builder(context, "daily_word_channel")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("今日必备单词")
            .setContentText("$word - $meaning")
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText("$word - $meaning\n\n$example"))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        
        // 显示通知
        notificationManager.notify(1001, notification)
    }
}