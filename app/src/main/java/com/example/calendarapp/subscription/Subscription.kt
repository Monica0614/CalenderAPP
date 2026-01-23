package com.example.calendarapp.subscription

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable
import java.util.*

/**
 * 订阅状态枚举
 */
enum class SubscriptionStatus : Serializable {
    ACTIVE,   // 活跃状态
    EXPIRED,  // 已过期
    CANCELED, // 已取消
    PENDING   // 待处理
}

/**
 * 订阅计划类型枚举
 */
enum class SubscriptionPlan : Serializable {
    FREE,        // 免费版
    MONTHLY,     // 月度订阅
    YEARLY,      // 年度订阅
    LIFETIME     // 终身订阅
}

/**
 * 订阅实体类
 */
@Entity(tableName = "subscriptions")
data class Subscription(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: String,                    // 用户ID
    val plan: SubscriptionPlan,            // 订阅计划
    val status: SubscriptionStatus,        // 订阅状态
    val startDate: Date,                    // 订阅开始日期
    val endDate: Date,                      // 订阅结束日期
    val autoRenew: Boolean = true,          // 是否自动续订
    val purchaseToken: String? = null,     // 购买令牌（用于验证）
    val originalTransactionId: String? = null, // 原始交易ID
    val lastUpdated: Date = Date()          // 最后更新时间
) : Serializable