package com.example.calendarapp.dailyword

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * 每日单词管理器
 * 
 * 负责加载单词数据、计算每日单词、保存和获取每日单词状态
 */
class DailyWordManager(private val context: Context) {
    
    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences("daily_word_prefs", Context.MODE_PRIVATE)
    
    private val words: List<DailyWord> by lazy {
        loadWordsFromAssets()
    }
    
    // 当前显示的单词索引
    private var currentWordIndex: Int
        get() = sharedPreferences.getInt("current_word_index", -1)
        set(value) = sharedPreferences.edit().putInt("current_word_index", value).apply()
    
    /**
     * 从assets文件夹加载单词数据
     */
    private fun loadWordsFromAssets(): List<DailyWord> {
        val wordList = mutableListOf<DailyWord>()
        
        try {
            val jsonString = context.assets.open("daily_words.json").bufferedReader().use { it.readText() }
            val jsonArray = JSONArray(jsonString)
            
            for (i in 0 until jsonArray.length()) {
                val jsonObject = jsonArray.getJSONObject(i)
                val word = DailyWord(
                    word = jsonObject.getString("word"),
                    phonetic = jsonObject.getString("phonetic"),
                    meaning = jsonObject.getString("meaning"),
                    example = jsonObject.getString("example")
                )
                wordList.add(word)
            }
        } catch (e: IOException) {
            e.printStackTrace()
        }
        
        return wordList
    }
    
    /**
     * 获取今日单词
     * 使用基于日期的算法，确保每天显示不同的单词
     * 如果用户手动刷新，则显示下一个单词
     */
    fun getTodayWord(): DailyWord {
        if (words.isEmpty()) {
            // 如果没有加载到单词，返回默认单词
            return DailyWord(
                word = "focus",
                phonetic = "/ˈfoʊkəs/",
                meaning = "专注",
                example = "Focus on what matters."
            )
        }
        
        // 获取今天的日期
        val today = LocalDate.now()
        
        // 设置一个起始日期（例如2024-01-01）
        val startDate = LocalDate.of(2024, 1, 1)
        
        // 计算从起始日期到今天的天数差
        val daysBetween = ChronoUnit.DAYS.between(startDate, today)
        
        // 使用天数差对单词列表大小取模，得到今天应该显示的单词索引
        val dateBasedIndex = (daysBetween % words.size).toInt()
        
        // 如果当前没有设置单词索引或者不是今天，使用基于日期的索引
        val lastViewedDate = sharedPreferences.getString("last_viewed_date", "")
        val todayStr = today.format(DateTimeFormatter.ISO_DATE)
        
        val index = if (lastViewedDate == todayStr && currentWordIndex >= 0) {
            // 如果是今天并且已经有当前单词索引，使用当前索引
            currentWordIndex
        } else {
            // 否则使用基于日期的索引
            dateBasedIndex
        }
        
        return words[index]
    }
    
    /**
     * 获取下一个单词并更新当前单词索引
     * 这个方法用于刷新功能，获取下一个单词
     */
    fun getNextWord(): DailyWord {
        if (words.isEmpty()) {
            // 如果没有加载到单词，返回默认单词
            return DailyWord(
                word = "focus",
                phonetic = "/ˈfoʊkəs/",
                meaning = "专注",
                example = "Focus on what matters."
            )
        }
        
        // 获取当前单词索引，如果没有则使用基于日期的索引
        val currentIndex = if (currentWordIndex >= 0) {
            currentWordIndex
        } else {
            // 获取今天的日期
            val today = LocalDate.now()
            val startDate = LocalDate.of(2024, 1, 1)
            val daysBetween = ChronoUnit.DAYS.between(startDate, today)
            (daysBetween % words.size).toInt()
        }
        
        // 计算下一个单词的索引
        val nextIndex = (currentIndex + 1) % words.size
        
        // 更新当前单词索引
        currentWordIndex = nextIndex
        
        return words[nextIndex]
    }
    
    /**
     * 获取今日单词的字符串表示
     */
    fun getTodayWordString(): String {
        val word = getTodayWord()
        return "${word.word} - ${word.meaning}"
    }
    
    /**
     * 获取今日单词的详细信息
     */
    fun getTodayWordDetails(): String {
        val word = getTodayWord()
        return buildString {
            append("单词：${word.word}\n")
            append("音标：${word.phonetic}\n")
            append("含义：${word.meaning}\n")
            append("例句：${word.example}")
        }
    }
    
    /**
     * 检查今日单词是否已查看
     */
    fun isTodayWordViewed(): Boolean {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
        val lastViewedDate = sharedPreferences.getString("last_viewed_date", "")
        return today == lastViewedDate
    }
    
    /**
     * 标记今日单词为已查看
     */
    fun markTodayWordAsViewed() {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
        sharedPreferences.edit()
            .putString("last_viewed_date", today)
            .apply()
    }
    
    /**
     * 获取单词学习进度
     */
    fun getLearningProgress(): Int {
        return sharedPreferences.getInt("learning_progress", 0)
    }
    
    /**
     * 更新单词学习进度
     */
    fun updateLearningProgress() {
        val currentProgress = getLearningProgress()
        sharedPreferences.edit()
            .putInt("learning_progress", currentProgress + 1)
            .apply()
    }
    
    /**
     * 重置学习进度和查看状态
     * 这个方法用于刷新每日单词，清除之前的查看状态
     */
    fun resetLearningProgress() {
        sharedPreferences.edit()
            .putInt("learning_progress", 0)
            .remove("last_viewed_date")  // 清除最后查看日期，以便重新加载今日单词
            .apply()
    }
    
    /**
     * 获取所有单词
     */
    fun getAllWords(): List<DailyWord> {
        return words
    }
    
    /**
     * 根据索引获取单词
     */
    fun getWordByIndex(index: Int): DailyWord? {
        return if (index in words.indices) words[index] else null
    }
    
    /**
     * 搜索单词
     */
    fun searchWord(query: String): List<DailyWord> {
        return words.filter { 
            it.word.contains(query, ignoreCase = true) || 
            it.meaning.contains(query, ignoreCase = true) 
        }
    }
}