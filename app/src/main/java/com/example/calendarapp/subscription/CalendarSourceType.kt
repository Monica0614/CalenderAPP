package com.example.calendarapp.subscription

/**
 * 日历源类型枚举
 */
enum class CalendarSourceType {
    /**
     * 本地日历
     */
    LOCAL,
    
    /**
     * 节假日日历
     */
    HOLIDAYS,
    
    /**
     * 车辆限行日历
     */
    TRAFFIC,
    
    /**
     * 车辆限行日历（详细）
     */
    TRAFFIC_RESTRICT,
    
    /**
     * 体育赛事日历
     */
    SPORTS,
    
    /**
     * 体育赛事日历（详细）
     */
    SPORTS_EVENTS,
    
    /**
     * 团队日历
     */
    TEAM,
    
    /**
     * 团队日历（详细）
     */
    TEAM_CALENDAR,
    
    /**
     * 教务系统日历
     */
    SCHOOL,
    
    /**
     * 教务系统日历（详细）
     */
    SCHOOL_SCHEDULE,
    
    /**
     * 自定义日历（ICS格式）
     */
    CUSTOM_ICS,
    
    /**
     * 自定义日历（JSON格式）
     */
    CUSTOM_JSON,
    
    /**
     * 网络日历
     */
    WEB_CALENDAR,
    
    /**
     * 每日单词
     */
    DAILY_WORD
}