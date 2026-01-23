package com.example.calendarapp.subscription

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable
import java.util.*


/**
 * 同步状态枚举
 */
enum class SyncStatus : Serializable {
    IDLE,             // 空闲状态
    SYNCING,          // 同步中
    SUCCESS,          // 同步成功
    FAILED,           // 同步失败
    DISABLED,         // 已禁用
    NOT_SYNCED,       // 未同步
    NO_SYNC_NEEDED    // 不需要同步
}

/**
 * 日历订阅源实体类
 */
@Entity(tableName = "calendar_sources")
data class CalendarSource(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,                      // 订阅源名称
    val type: CalendarSourceType,          // 订阅源类型
    val url: String,                       // 订阅URL（支持webcal://和https://）
    val color: Int,                        // 日历颜色
    val isVisible: Boolean = true,        // 是否可见
    val syncStatus: SyncStatus = SyncStatus.IDLE, // 同步状态
    val lastSyncTime: Date? = null,        // 最后同步时间
    val nextSyncTime: Date? = null,        // 下次同步时间
    val syncInterval: Int = 360,           // 同步间隔（分钟，默认6小时）
    val errorMessage: String? = null,     // 错误信息
    val eventCount: Int = 0,               // 事件数量
    val createdAt: Date = Date(),          // 创建时间
    val updatedAt: Date = Date()           // 更新时间
) : Serializable