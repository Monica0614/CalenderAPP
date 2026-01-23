package com.example.calendarapp.utils

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.calendarapp.data.CalendarEvent
import com.example.calendarapp.data.CalendarEventDao
import com.example.calendarapp.data.CalendarSource
import com.example.calendarapp.data.CalendarSourceDao
import com.example.calendarapp.subscription.CalendarSourceType
import com.example.calendarapp.subscription.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.fortuna.ical4j.data.CalendarBuilder
import net.fortuna.ical4j.model.Component
import net.fortuna.ical4j.model.ComponentList
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VEvent
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 日历事件导入工具类
 * 用于解析 .ics 文件并将事件导入到本地数据库
 */
class CalendarImporter(
    private val context: Context,
    private val calendarEventDao: CalendarEventDao,
    private val calendarSourceDao: CalendarSourceDao
) {
    companion object {
        private const val TAG = "CalendarImporter"
        private const val IMPORTED_SOURCE_NAME = "导入的日历"
        private const val DATE_FORMAT_ICAL = "yyyyMMdd'T'HHmmss"
        private const val DATE_FORMAT_ICAL_DATE = "yyyyMMdd"
    }

    /**
     * 导入日历事件
     * @param uri .ics 文件的 URI
     * @return 导入结果，包含成功和失败的事件数量
     */
    suspend fun importCalendarEvents(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        var successCount = 0
        var failureCount = 0
        val errorMessages = mutableListOf<String>()
        var inputStream: InputStream? = null

        try {
            // 获取输入流
            inputStream = context.contentResolver.openInputStream(uri)
            if (inputStream == null) {
                errorMessages.add("无法打开文件")
                return@withContext ImportResult(0, 1, errorMessages)
            }

            // 解析 .ics 文件
            val calendarBuilder = CalendarBuilder()
            val calendar = calendarBuilder.build(inputStream)

            // 创建或获取导入的日历源
            val calendarSource = getOrCreateImportedCalendarSource()

            // 遍历所有 VEVENT 组件
            @Suppress("UNCHECKED_CAST", "TYPE_INFERENCE_ONLY_INPUT_TYPES_WARNING")
            val components = calendar.getComponents<VEvent>(Component.VEVENT)
            val vEvents = mutableListOf<VEvent>()
            
            // 使用 Java 风格的迭代来避免 Kotlin 泛型类型推断问题
            @Suppress("UNCHECKED_CAST")
            val javaComponents = components as java.util.List<*>
            for (i in 0 until javaComponents.size) {
                val component = javaComponents[i]
                if (component is VEvent) {
                    vEvents.add(component)
                }
            }
            if (vEvents.isEmpty()) {
                errorMessages.add("文件中没有找到日历事件")
                return@withContext ImportResult(0, 0, errorMessages)
            }

            for (component in vEvents) {
                    try {
                        val calendarEvent = convertVEventToCalendarEvent(component, calendarSource.id)
                        
                        // 检查事件是否已存在
                        val existingEvent = calendarEventDao.getEventByEventId(calendarEvent.eventId)
                        if (existingEvent != null) {
                            // 如果事件已存在，跳过导入
                            Log.d(TAG, "事件已存在，跳过导入: ${calendarEvent.title}")
                            continue
                        }
                        
                        calendarEventDao.insertCalendarEvent(calendarEvent)
                        successCount++
                        Log.d(TAG, "成功导入事件: ${calendarEvent.title}")
                    } catch (e: Exception) {
                        Log.e(TAG, "解析事件失败: ${e.message}", e)
                        failureCount++
                        val eventTitle = try {
                            component.summary?.value ?: "无标题事件"
                        } catch (ex: Exception) {
                            "无法解析标题的事件"
                        }
                        errorMessages.add("事件 \"$eventTitle\" 解析失败: ${e.message}")
                    }
                }

            // 更新日历源的事件计数
            calendarSourceDao.updateEventCount(calendarSource.id.toInt(), successCount)
            
        } catch (e: Exception) {
            Log.e(TAG, "导入日历事件失败", e)
            failureCount++
            errorMessages.add("导入失败: ${e.message}")
        } finally {
            inputStream?.close()
        }

        ImportResult(successCount, failureCount, errorMessages)
    }

    /**
     * 获取或创建导入的日历源
     */
    private suspend fun getOrCreateImportedCalendarSource(): CalendarSource = withContext(Dispatchers.IO) {
        var calendarSource = calendarSourceDao.getCalendarSourceByName(IMPORTED_SOURCE_NAME)
        
        if (calendarSource == null) {
            calendarSource = CalendarSource(
                name = IMPORTED_SOURCE_NAME,
                type = CalendarSourceType.CUSTOM_ICS, // 使用自定义ICS类型
                url = "imported://local", // 本地导入的标识
                color = 0xFFFF5722.toInt(), // 橙色
                isVisible = true,
                syncStatus = SyncStatus.SUCCESS, // 导入完成后状态为成功
                lastSyncTime = Date() // 设置最后同步时间为当前时间
            )
            val sourceId = calendarSourceDao.insertCalendarSource(calendarSource)
            calendarSource = calendarSource.copy(id = sourceId)
        }
        
        calendarSource
    }

    /**
     * 将 VEvent 转换为 CalendarEvent
     */
    private fun convertVEventToCalendarEvent(vEvent: VEvent, sourceId: Long): CalendarEvent {
        try {
            // 获取事件标题
            val title = try {
                vEvent.summary?.value ?: "无标题事件"
            } catch (e: Exception) {
                Log.w(TAG, "无法获取事件标题，使用默认值", e)
                "无标题事件"
            }

            // 获取事件描述
            val description = try {
                vEvent.description?.value
            } catch (e: Exception) {
                Log.w(TAG, "无法获取事件描述", e)
                null
            }

            // 获取事件开始时间
            val startTime = try {
                parseDateTime(vEvent.startDate?.value)
            } catch (e: Exception) {
                Log.w(TAG, "无法解析事件开始时间，使用当前时间", e)
                Date()
            }

            // 获取事件结束时间
            val endTime = try {
                val parsedEndTime = parseDateTime(vEvent.endDate?.value)
                // 如果结束时间早于开始时间，则设置为开始时间后1小时
                if (parsedEndTime.before(startTime)) {
                    Date(startTime.time + 60 * 60 * 1000) // 1小时后
                } else {
                    parsedEndTime
                }
            } catch (e: Exception) {
                Log.w(TAG, "无法解析事件结束时间，设置为开始时间后1小时", e)
                Date(startTime.time + 60 * 60 * 1000) // 1小时后
            }

            // 获取事件位置
            val location = try {
                vEvent.location?.value
            } catch (e: Exception) {
                Log.w(TAG, "无法获取事件位置", e)
                null
            }

            // 检查是否为全天事件
            val isAllDay = try {
                vEvent.startDate?.value?.length == 8 // 格式为 yyyyMMdd
            } catch (e: Exception) {
                Log.w(TAG, "无法判断是否为全天事件，默认为否", e)
                false
            }

            // 生成事件ID
            val eventId = try {
                vEvent.uid?.value ?: "${title}_${System.currentTimeMillis()}"
            } catch (e: Exception) {
                Log.w(TAG, "无法获取事件UID，生成新的ID", e)
                "${title}_${System.currentTimeMillis()}"
            }

            return CalendarEvent(
                sourceId = sourceId.toInt(),
                eventId = eventId,
                title = title,
                description = description,
                location = location,
                startTime = startTime,
                endTime = endTime,
                isAllDay = isAllDay,
                isReadOnly = true // 导入的事件默认为只读
            )
        } catch (e: Exception) {
            Log.e(TAG, "转换 VEvent 到 CalendarEvent 时发生错误", e)
            throw e
        }
    }

    /**
     * 解析日期时间
     */
    private fun parseDateTime(dateTimeValue: String?): Date {
        if (dateTimeValue == null) {
            return Date()
        }

        return try {
            // 处理带有时区信息的日期时间
            val cleanDateTimeValue = if (dateTimeValue.endsWith("Z")) {
                dateTimeValue.substring(0, dateTimeValue.length - 1)
            } else {
                dateTimeValue
            }
            
            val format = if (cleanDateTimeValue.length == 8) {
                // 全天事件，格式为 yyyyMMdd
                SimpleDateFormat(DATE_FORMAT_ICAL_DATE, Locale.getDefault())
            } else {
                // 带时间的事件，格式为 yyyyMMdd'T'HHmmss
                SimpleDateFormat(DATE_FORMAT_ICAL, Locale.getDefault())
            }

            // 设置时区为 UTC
            format.timeZone = TimeZone.getTimeZone("UTC")
            format.parse(cleanDateTimeValue) ?: Date()
        } catch (e: Exception) {
            Log.e(TAG, "解析日期时间失败: $dateTimeValue", e)
            Date()
        }
    }

    /**
     * 导入结果数据类
     */
    data class ImportResult(
        val successCount: Int,
        val failureCount: Int,
        val errorMessages: List<String>
    ) {
        val totalCount: Int get() = successCount + failureCount
        val hasErrors: Boolean get() = failureCount > 0
    }
}