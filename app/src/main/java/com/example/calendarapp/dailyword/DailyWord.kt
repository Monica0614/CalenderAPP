package com.example.calendarapp.dailyword

/**
 * 每日单词数据模型类
 * 
 * @property word 单词本身
 * @property phonetic 音标
 * @property meaning 中文含义
 * @property example 例句
 */
data class DailyWord(
    val word: String,
    val phonetic: String,
    val meaning: String,
    val example: String
)