package com.example.calendarapp.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.calendarapp.subscription.CalendarSource as SubscriptionCalendarSource
import com.example.calendarapp.subscription.CalendarSourceType
import com.example.calendarapp.subscription.SyncStatus
import java.io.Serializable
import java.util.*

/**
 * 日历源实体类
 *
 * 表示一个日历数据源，可以是本地日历、订阅日历或导入的日历
 */
@Entity(tableName = "calendar_sources")
data class CalendarSource(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    
    /**
     * 日历源名称
     */
    val name: String,
    
    /**
     * 日历源类型
     */
    val type: CalendarSourceType,
    
    /**
     * 日历源URL或文件路径
     */
    val url: String,
    
    /**
     * 日历源颜色
     */
    val color: Int,
    
    /**
     * 日历源是否可见
     */
    val isVisible: Boolean = true,
    
    /**
     * 同步状态
     */
    val syncStatus: SyncStatus = SyncStatus.IDLE,
    
    /**
     * 同步间隔（分钟）
     */
    val syncInterval: Int = 360,
    
    /**
     * 最后同步时间
     */
    val lastSyncTime: Date? = null,
    
    /**
     * 下次同步时间
     */
    val nextSyncTime: Date? = null,
    
    /**
     * 错误消息
     */
    val errorMessage: String? = null,
    
    /**
     * 事件数量
     */
    val eventCount: Int = 0,
    
    /**
     * 创建时间
     */
    val createdAt: Date = Date(),
    
    /**
     * 更新时间
     */
    val updatedAt: Date = Date()
) : Serializable