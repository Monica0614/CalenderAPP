package com.example.calendarapp.subscription

import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.util.Log
import com.example.calendarapp.data.AppDatabase
import com.example.calendarapp.data.CalendarEventDao
import com.example.calendarapp.data.CalendarSourceDao
import com.example.calendarapp.data.DatabaseProvider
import com.example.calendarapp.data.CalendarEvent
import com.example.calendarapp.utils.CalendarImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import java.util.regex.Pattern
import java.util.concurrent.TimeUnit

/**
 * 日历订阅管理器类
 * 负责处理iCalendar格式解析和订阅源同步
 */
class CalendarSubscriptionManager(private val context: Context) {

    private val TAG = "CalendarSubscriptionManager"
    private val database: AppDatabase by lazy { DatabaseProvider.getDatabase(context) }
    private val calendarSourceDao: CalendarSourceDao by lazy { database.calendarSourceDao() }
    private val calendarEventDao: CalendarEventDao by lazy { database.calendarEventDao() }
    
    // 日历导入器
    private val calendarImporter: CalendarImporter by lazy { CalendarImporter(context, calendarEventDao, calendarSourceDao) }
    
    // 同步工作器
    private var syncWorker: SyncWorker? = null

    /**
     * 常见订阅源列表
     */
    val commonSubscriptionSources = listOf(
        com.example.calendarapp.data.CalendarSource(
            id = -1, // 使用负ID表示这是推荐源，不是实际数据库中的源
            name = "中国法定节假日",
            type = CalendarSourceType.HOLIDAYS,
            url = "file:///android_asset/holidays_2025_2026.json",
            color = Color.RED,
            syncStatus = SyncStatus.IDLE,
            lastSyncTime = Date()
        ),
        com.example.calendarapp.data.CalendarSource(
            id = -2, // 使用负ID表示这是推荐源，不是实际数据库中的源
            name = "每日单词",
            type = CalendarSourceType.DAILY_WORD,
            url = "file:///android_asset/daily_words.json",
            color = Color.BLUE,
            syncStatus = SyncStatus.IDLE,
            lastSyncTime = Date()
        )
    )

    /**
     * 添加订阅源
     */
    suspend fun addSubscriptionSource(
        name: String,
        type: CalendarSourceType,
        url: String,
        color: Int = Color.BLUE
    ): Long = withContext(Dispatchers.IO) {
        // 检查是否已经存在相同类型的订阅源
        val existingSources = calendarSourceDao.getAllCalendarSources()
        val duplicateSource = existingSources.find { it.type == type }
        
        if (duplicateSource != null) {
            Log.d(TAG, "已存在相同类型的订阅源: ${duplicateSource.name} (类型: $type)")
            
            // 如果是每日单词类型，并且已存在的订阅源不可见，则更新它为可见
            if (type == CalendarSourceType.DAILY_WORD && !duplicateSource.isVisible) {
                calendarSourceDao.updateVisibility(duplicateSource.id.toInt(), true)
                Log.d(TAG, "已更新每日单词订阅源为可见状态")
                return@withContext duplicateSource.id.toInt().toLong()
            }
            
            return@withContext -1L // 返回-1表示添加失败
        }
        
        val calendarSource = com.example.calendarapp.data.CalendarSource(
            name = name,
            type = type,
            url = url,
            color = color,
            syncStatus = SyncStatus.IDLE,
            lastSyncTime = Date(),
            syncInterval = 360 // 默认6小时同步一次
        )
        val id = calendarSourceDao.insertCalendarSource(calendarSource)
        Log.d(TAG, "已添加订阅源: $name，ID: $id")
        id
    }

    /**
     * 同步订阅源
     */
    suspend fun syncSubscriptionSource(sourceId: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            val source = calendarSourceDao.getCalendarSourceById(sourceId)
            if (source == null) {
                Log.e(TAG, "未找到订阅源: $sourceId")
                return@withContext false
            }

            // 更新同步状态为同步中
            calendarSourceDao.updateSyncStatus(sourceId, SyncStatus.SYNCING)

            // 下载并解析日历数据
            val events = when {
                source.url.endsWith(".json") -> parseJsonCalendar(source.url, sourceId, source.type)
                source.url.endsWith(".ics") || source.url.startsWith("webcal://") -> parseICalendar(source.url, sourceId)
                else -> {
                    Log.e(TAG, "不支持的日历格式: ${source.url}")
                    emptyList()
                }
            }

            if (events.isNotEmpty()) {
                // 删除该订阅源的旧事件
                calendarEventDao.deleteEventsBySourceId(sourceId)

                // 插入新事件
                calendarEventDao.insertCalendarEvents(events)

                // 计算下次同步时间
                val currentTime = Date()
                val calendar = Calendar.getInstance()
                calendar.time = currentTime
                calendar.add(Calendar.MINUTE, source.syncInterval)
                val nextSyncTime = calendar.time

                // 更新订阅源信息
                calendarSourceDao.updateLastSyncTime(sourceId, currentTime, SyncStatus.SUCCESS)
                calendarSourceDao.updateEventCount(sourceId, events.size)
                calendarSourceDao.updateErrorMessage(sourceId, null)
                calendarSourceDao.updateNextSyncTime(sourceId, nextSyncTime)

                Log.d(TAG, "已同步 ${events.size} 个事件，来源: ${source.name}")
                true
            } else {
                calendarSourceDao.updateLastSyncTime(sourceId, Date(), SyncStatus.FAILED)
                calendarSourceDao.updateErrorMessage(sourceId, "No events found")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error syncing subscription source: $sourceId", e)
            calendarSourceDao.updateLastSyncTime(sourceId, Date(), SyncStatus.FAILED)
            calendarSourceDao.updateErrorMessage(sourceId, e.message)
            false
        }
    }

    /**
     * 解析JSON格式的日历数据
     */
    private fun parseJsonCalendar(url: String, sourceId: Int, sourceType: CalendarSourceType): List<CalendarEvent> {
        val events = mutableListOf<CalendarEvent>()
        
        try {
            val jsonContent = if (url.startsWith("file:///android_asset/")) {
                // 从本地assets文件读取
                val assetPath = url.substring("file:///android_asset/".length)
                val inputStream = context.assets.open(assetPath)
                val size = inputStream.available()
                val buffer = ByteArray(size)
                inputStream.read(buffer)
                inputStream.close()
                String(buffer, Charsets.UTF_8)
            } else {
                // 从网络下载
                downloadContent(url)
            }
            
            val jsonArray = org.json.JSONArray(jsonContent)
            
            for (i in 0 until jsonArray.length()) {
                val jsonObject = jsonArray.getJSONObject(i)
                val event = if (sourceType == CalendarSourceType.DAILY_WORD) {
                    parseDailyWordEvent(jsonObject, sourceId)
                } else {
                    parseJsonEvent(jsonObject, sourceId)
                }
                if (event != null) {
                    events.add(event)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing JSON calendar: $url", e)
        }
        
        return events
    }

    /**
     * 解析单个JSON事件
     */
    private fun parseJsonEvent(jsonObject: JSONObject, sourceId: Int): CalendarEvent? {
        return try {
            val name = jsonObject.getString("name")
            val date = jsonObject.getString("date")
            val isHoliday = jsonObject.optBoolean("isHoliday", false)
            
            // 解析日期
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val eventDate = dateFormat.parse(date)
            
            if (eventDate != null) {
                // 设置时间为全天
                val calendar = Calendar.getInstance()
                calendar.time = eventDate
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                
                val startTime = calendar.time
                
                // 结束时间为同一天的23:59:59
                calendar.set(Calendar.HOUR_OF_DAY, 23)
                calendar.set(Calendar.MINUTE, 59)
                calendar.set(Calendar.SECOND, 59)
                val endTime = calendar.time
                
                CalendarEvent(
                    sourceId = sourceId,
                    eventId = "${sourceId}_${date}_${name}",
                    title = name,
                    description = if (isHoliday) "法定节假日" else "工作日",
                    startTime = startTime,
                    endTime = endTime,
                    isAllDay = true
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing JSON event", e)
            null
        }
    }
    
    /**
     * 解析每日单词事件
     */
    private fun parseDailyWordEvent(jsonObject: JSONObject, sourceId: Int): CalendarEvent? {
        return try {
            val word = jsonObject.getString("word")
            val phonetic = jsonObject.getString("phonetic")
            val meaning = jsonObject.getString("meaning")
            val example = jsonObject.getString("example")
            
            // 使用当前日期作为事件日期
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            
            val startTime = calendar.time
            
            // 结束时间为同一天的23:59:59
            calendar.set(Calendar.HOUR_OF_DAY, 23)
            calendar.set(Calendar.MINUTE, 59)
            calendar.set(Calendar.SECOND, 59)
            val endTime = calendar.time
            
            // 创建描述，包含单词信息
            val description = "音标: $phonetic\n含义: $meaning\n例句: $example"
            
            CalendarEvent(
                sourceId = sourceId,
                eventId = "${sourceId}_dailyword_${word}",
                title = word,
                description = description,
                startTime = startTime,
                endTime = endTime,
                isAllDay = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing daily word event", e)
            null
        }
    }

    /**
     * 解析iCalendar格式的数据
     */
    private fun parseICalendar(url: String, sourceId: Int): List<CalendarEvent> {
        val events = mutableListOf<CalendarEvent>()
        
        try {
            val icsContent = downloadContent(url)
            val lines = icsContent.split("\n".toRegex()).toMutableList()
            
            var currentEvent: MutableMap<String, String>? = null
            var inEvent = false
            
            for (line in lines) {
                val trimmedLine = line.trim()
                
                when {
                    trimmedLine.startsWith("BEGIN:VEVENT") -> {
                        inEvent = true
                        currentEvent = mutableMapOf()
                    }
                    trimmedLine.startsWith("END:VEVENT") -> {
                        if (inEvent && currentEvent != null) {
                            val event = parseICSEvent(currentEvent, sourceId)
                            if (event != null) {
                                events.add(event)
                            }
                        }
                        inEvent = false
                        currentEvent = null
                    }
                    inEvent && currentEvent != null && trimmedLine.contains(":") -> {
                        val parts = trimmedLine.split(":".toRegex(), limit = 2)
                        if (parts.size == 2) {
                            val key = parts[0]
                            var value = parts[1]
                            
                            // 处理折叠行（以空格或制表符开头的行是前一行的延续）
                            var nextLineIndex = lines.indexOf(line) + 1
                            while (nextLineIndex < lines.size && 
                                (lines[nextLineIndex].startsWith(" ") || lines[nextLineIndex].startsWith("\t"))) {
                                value += lines[nextLineIndex].trim()
                                nextLineIndex++
                            }
                            
                            currentEvent[key] = value
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing iCalendar: $url", e)
        }
        
        return events
    }

    /**
     * 解析单个ICS事件
     */
    private fun parseICSEvent(eventData: MutableMap<String, String>, sourceId: Int): CalendarEvent? {
        return try {
            val uid = eventData["UID"] ?: UUID.randomUUID().toString()
            val summary = eventData["SUMMARY"] ?: "无标题事件"
            val description = eventData["DESCRIPTION"]
            val location = eventData["LOCATION"]
            
            // 解析日期时间
            val dtStart = parseDateTime(eventData["DTSTART"], eventData["DTSTART;VALUE=DATE"])
            val dtEnd = parseDateTime(eventData["DTEND"], eventData["DTEND;VALUE=DATE"])
            
            if (dtStart == null || dtEnd == null) {
                Log.e(TAG, "Invalid event dates: $eventData")
                return null
            }
            
            // 检查是否为全天事件
            val isAllDay = eventData.containsKey("DTSTART;VALUE=DATE") || 
                          eventData["DTSTART"]?.matches(Regex("\\d{8}")) == true
            
            CalendarEvent(
                sourceId = sourceId,
                eventId = "${sourceId}_${uid}",
                title = summary,
                description = description,
                location = location,
                startTime = dtStart,
                endTime = dtEnd,
                isAllDay = isAllDay,
                recurrenceRule = eventData["RRULE"],
                reminderMinutes = parseReminderMinutes(eventData["BEGIN:VALARM"]),
                organizer = eventData["ORGANIZER"],
                url = eventData["URL"]
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing ICS event", e)
            null
        }
    }

    /**
     * 解析日期时间
     */
    private fun parseDateTime(dateTimeStr: String?, dateOnlyStr: String?): Date? {
        val str = dateTimeStr ?: dateOnlyStr
        if (str == null) return null
        
        return try {
            when {
                // 格式：20231225 (YYYYMMDD)
                str.matches(Regex("\\d{8}")) -> {
                    val dateFormat = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
                    dateFormat.timeZone = TimeZone.getTimeZone("UTC")
                    val date = dateFormat.parse(str)
                    
                    if (date != null) {
                        // 设置时间为当天的开始
                        val calendar = Calendar.getInstance()
                        calendar.time = date
                        calendar.set(Calendar.HOUR_OF_DAY, 0)
                        calendar.set(Calendar.MINUTE, 0)
                        calendar.set(Calendar.SECOND, 0)
                        calendar.set(Calendar.MILLISECOND, 0)
                        calendar.time
                    } else {
                        null
                    }
                }
                // 格式：20231225T100000Z (YYYYMMDDTHHMMSSZ)
                str.matches(Regex("\\d{8}T\\d{6}Z")) -> {
                    val dateFormat = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.getDefault())
                    dateFormat.timeZone = TimeZone.getTimeZone("UTC")
                    dateFormat.parse(str)
                }
                // 格式：2023-12-25 (YYYY-MM-DD)
                str.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) -> {
                    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    val date = dateFormat.parse(str)
                    
                    if (date != null) {
                        // 设置时间为当天的开始
                        val calendar = Calendar.getInstance()
                        calendar.time = date
                        calendar.set(Calendar.HOUR_OF_DAY, 0)
                        calendar.set(Calendar.MINUTE, 0)
                        calendar.set(Calendar.SECOND, 0)
                        calendar.set(Calendar.MILLISECOND, 0)
                        calendar.time
                    } else {
                        null
                    }
                }
                else -> null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing date time: $str", e)
            null
        }
    }

    /**
     * 解析提醒分钟数
     */
    private fun parseReminderMinutes(alarmStr: String?): Int {
        if (alarmStr == null) return 0
        
        return try {
            // 简单解析，实际可能需要更复杂的逻辑
            val pattern = Pattern.compile("-PT(\\d+)M")
            val matcher = pattern.matcher(alarmStr)
            if (matcher.find()) {
                val group = matcher.group(1)
                if (group != null) {
                    group.toInt()
                } else {
                    0
                }
            } else {
                0
            }
        } catch (e: Exception) {
            0
        }
    }

    /**
     * 下载内容
     */
    private fun downloadContent(urlString: String): String {
        val url = if (urlString.startsWith("webcal://")) {
            URL(urlString.replace("webcal://", "https://"))
        } else {
            URL(urlString)
        }
        
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 10000
        connection.readTimeout = 30000
        
        try {
            val inputStream = connection.inputStream
            val reader = BufferedReader(InputStreamReader(inputStream))
            val content = reader.readText()
            reader.close()
            inputStream.close()
            return content
        } finally {
            connection.disconnect()
        }
    }

    /**
     * 获取所有订阅源
     */
    suspend fun getAllSubscriptionSources(): List<com.example.calendarapp.data.CalendarSource> = withContext(Dispatchers.IO) {
        calendarSourceDao.getAllCalendarSources()
    }

    /**
     * 删除订阅源
     */
    suspend fun deleteSubscriptionSource(sourceId: Int) = withContext(Dispatchers.IO) {
        calendarSourceDao.deleteCalendarSourceById(sourceId)
        calendarEventDao.deleteEventsBySourceId(sourceId)
    }

    /**
     * 更新订阅源可见性
     */
    suspend fun updateSubscriptionSourceVisibility(sourceId: Int, isVisible: Boolean) = withContext(Dispatchers.IO) {
        calendarSourceDao.updateVisibility(sourceId, isVisible)
    }
    
    /**
     * 启动自动同步
     */
    fun startAutoSync() {
        if (syncWorker == null) {
            syncWorker = SyncWorker()
            syncWorker?.startWorker()
        }
    }
    
    /**
     * 停止自动同步
     */
    fun stopAutoSync() {
        syncWorker?.stopWorker()
        syncWorker = null
    }
    
    /**
     * 同步工作器类
     */
    inner class SyncWorker : Thread() {
        private var isRunning = false
        
        fun startWorker() {
            isRunning = true
            super.start()
        }
        
        fun stopWorker() {
            isRunning = false
            super.interrupt()
        }
        
        override fun run() {
            while (isRunning) {
                try {
                    // 使用协程调用挂起函数
                    kotlinx.coroutines.runBlocking {
                        // 检查需要同步的订阅源
                        val sources = getAllSubscriptionSources()
                        val currentTime = Date()
                        
                        sources.forEach { source ->
                            // 检查是否需要同步
                            if (source.nextSyncTime != null && currentTime.after(source.nextSyncTime)) {
                                syncSubscriptionSource(source.id.toInt())
                            }
                        }
                    }
                    
                    // 每分钟检查一次
                    TimeUnit.MINUTES.sleep(1)
                } catch (e: InterruptedException) {
                    // 线程被中断，退出循环
                    isRunning = false
                } catch (e: Exception) {
                    Log.e(TAG, "Error in auto sync", e)
                }
            }
        }
    }
}