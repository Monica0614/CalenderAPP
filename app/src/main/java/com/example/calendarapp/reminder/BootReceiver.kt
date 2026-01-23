package com.example.calendarapp.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 设备启动接收器
 * 
 * 在设备重启后恢复所有任务提醒
 */
class BootReceiver : BroadcastReceiver() {
    
    companion object {
        private const val TAG = "BootReceiver"
    }
    
    override fun onReceive(context: Context, intent: Intent) {
        try {
            val action = intent.action
            Log.d(TAG, "接收到广播: $action")
            
            // 检查是否是设备启动事件
            if (action == "android.intent.action.BOOT_COMPLETED" ||
                action == "android.intent.action.QUICKBOOT_POWERON" ||
                action == "com.htc.intent.action.QUICKBOOT_POWERON") {
                
                Log.d(TAG, "设备启动完成，开始恢复任务提醒")
                
                // 延迟一段时间再恢复提醒，确保系统完全启动
                val delayMillis = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    // Android 12+ 可能需要更长的延迟
                    30000L // 30秒
                } else {
                    10000L // 10秒
                }
                
                // 使用协程延迟执行
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        kotlinx.coroutines.delay(delayMillis)
                        restoreTaskReminders(context)
                    } catch (e: Exception) {
                        Log.e(TAG, "延迟恢复任务提醒时出错", e)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "处理设备启动广播时出错", e)
            e.printStackTrace()
        }
    }
    
    /**
     * 恢复任务提醒
     */
    private fun restoreTaskReminders(context: Context) {
        try {
            Log.d(TAG, "开始恢复任务提醒")
            
            // 检查是否具有设置精确闹钟的权限
            val taskReminderManager = TaskReminderManager(context)
            if (taskReminderManager.canScheduleExactAlarms()) {
                Log.d(TAG, "具有设置精确闹钟的权限，恢复所有任务提醒")
                
                // 恢复所有任务提醒
                taskReminderManager.restoreAllTaskReminders()
                
                Log.d(TAG, "任务提醒恢复完成")
            } else {
                Log.w(TAG, "没有设置精确闹钟的权限，无法恢复任务提醒")
                
                // 对于 Android 12+ 设备，可以在这里添加引导用户去系统设置开启权限的逻辑
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Log.d(TAG, "Android 12+ 设备需要用户手动开启精确闹钟权限")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "恢复任务提醒时出错", e)
            e.printStackTrace()
        }
    }
}