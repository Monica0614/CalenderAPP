package com.example.calendarapp.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.content.ContentValues
import android.os.Build
import com.example.calendarapp.data.CalendarEvent
import com.example.calendarapp.Task
import com.example.calendarapp.TaskPriority
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.GZIPOutputStream

/**
 * 日历事件导出工具类
 * 支持将日历事件导出为iCalendar格式(.ics文件)
 */
class CalendarExporter(private val context: Context) {

    companion object {
        private const val MIME_TYPE = "text/calendar"
        private const val FILE_EXTENSION = ".ics"
        
        // iCalendar格式所需的日期格式
        private val dateFormat = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        private val dateTimeFormat = SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.getDefault())
        private val utcFormat = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.getDefault())
        
        init {
            // 设置UTC时区
            utcFormat.timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    /**
     * 将单个日历事件转换为iCalendar格式字符串
     */
    private fun convertEventToICS(event: CalendarEvent): String {
        val uid = "${event.eventId}@calendarapp"
        val dtStart = if (event.isAllDay) {
            "DTSTART;VALUE=DATE:${dateFormat.format(event.startTime)}"
        } else {
            "DTSTART:${dateTimeFormat.format(event.startTime)}"
        }
        
        val dtEnd = if (event.isAllDay) {
            "DTEND;VALUE=DATE:${dateFormat.format(event.endTime)}"
        } else {
            "DTEND:${dateTimeFormat.format(event.endTime)}"
        }
        
        val dtStamp = "DTSTAMP:${utcFormat.format(Date())}"
        
        val description = event.description?.replace("\n", "\\n") ?: ""
        val location = event.location?.replace(",", "\\,") ?: ""
        val organizer = event.organizer ?: ""
        
        return buildString {
            appendLine("BEGIN:VEVENT")
            appendLine("UID:$uid")
            appendLine(dtStart)
            appendLine(dtEnd)
            appendLine(dtStamp)
            appendLine("SUMMARY:${event.title.replace(",", "\\,")}")
            if (description.isNotEmpty()) {
                appendLine("DESCRIPTION:$description")
            }
            if (location.isNotEmpty()) {
                appendLine("LOCATION:$location")
            }
            if (organizer.isNotEmpty()) {
                appendLine("ORGANIZER:$organizer")
            }
            if (event.isAllDay) {
                appendLine("TRANSP:TRANSPARENT")
            } else {
                appendLine("TRANSP:OPAQUE")
            }
            appendLine("END:VEVENT")
        }
    }


    /**
     * 将任务转换为iCalendar格式字符串
     */
    private fun convertTaskToICS(task: Task): String {
        // 解析任务的日期和时间
        val dateParts = task.date.split("-")
        val year = dateParts[0].toInt()
        val month = dateParts[1].toInt() - 1 // 月份从0开始
        val day = dateParts[2].toInt()
        
        // 解析开始和结束时间
        val startHour = task.startTime.split(":")[0].toInt()
        val startMinute = task.startTime.split(":")[1].toInt()
        val endHour = task.endTime.split(":")[0].toInt()
        val endMinute = task.endTime.split(":")[1].toInt()
        
        // 创建开始和结束日期对象
        val startCalendar = Calendar.getInstance()
        startCalendar.set(year, month, day, startHour, startMinute)
        
        val endCalendar = Calendar.getInstance()
        endCalendar.set(year, month, day, endHour, endMinute)
        
        val uid = "task_${task.id}@calendarapp"
        val dtStart = "DTSTART:${dateTimeFormat.format(startCalendar.time)}"
        val dtEnd = "DTEND:${dateTimeFormat.format(endCalendar.time)}"
        val dtStamp = "DTSTAMP:${utcFormat.format(Date())}"
        
        val description = task.description?.replace("\n", "\\n") ?: ""
        
        return buildString {
            appendLine("BEGIN:VEVENT")
            appendLine("UID:$uid")
            appendLine(dtStart)
            appendLine(dtEnd)
            appendLine(dtStamp)
            appendLine("SUMMARY:${task.title.replace(",", "\\,")}")
            if (description.isNotEmpty()) {
                appendLine("DESCRIPTION:$description")
            }
            // 添加任务类型和优先级作为自定义属性
            appendLine("CATEGORIES:${task.type.name}")
            appendLine("PRIORITY:${when(task.priority) {
                TaskPriority.HIGH -> "1"
                TaskPriority.MEDIUM -> "5"
                TaskPriority.LOW -> "9"
                else -> "5" // 默认中等优先级
            }}")
            appendLine("STATUS:${if(task.isDone) "COMPLETED" else "NEEDS-ACTION"}")
            appendLine("END:VEVENT")
        }
    }

    /**
     * 将日历事件列表导出为iCalendar格式文件
     * @param events 日历事件列表
     * @param fileName 导出的文件名（不包含扩展名）
     * @return 导出的文件URI，如果导出失败则返回null
     */
    fun exportEventsToICS(
        events: List<CalendarEvent>,
        fileName: String = "calendar_events"
    ): Uri? {
        return try {
            // 创建iCalendar内容
            val icsContent = buildString {
                appendLine("BEGIN:VCALENDAR")
                appendLine("VERSION:2.0")
                appendLine("PRODID:-//CalendarApp//CN")
                appendLine("CALSCALE:GREGORIAN")
                appendLine("METHOD:PUBLISH")
                
                // 添加所有事件
                events.forEach { event ->
                    append(convertEventToICS(event))
                }
                
                appendLine("END:VCALENDAR")
            }
            
            // 使用更可靠的方法创建文件
            createFileUri(fileName, icsContent.toByteArray())
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }


    /**
     * 将任务列表导出为iCalendar格式文件
     * @param tasks 任务列表
     * @param fileName 导出的文件名（不包含扩展名）
     * @return 导出的文件URI，如果导出失败则返回null
     */
    fun exportTasksToICS(
        tasks: List<Task>,
        fileName: String = "calendar_tasks"
    ): Uri? {
        return try {
            // 创建iCalendar内容
            val icsContent = buildString {
                appendLine("BEGIN:VCALENDAR")
                appendLine("VERSION:2.0")
                appendLine("PRODID:-//CalendarApp//CN")
                appendLine("CALSCALE:GREGORIAN")
                appendLine("METHOD:PUBLISH")
                
                // 添加所有任务
                tasks.forEach { task ->
                    append(convertTaskToICS(task))
                }
                
                appendLine("END:VCALENDAR")
            }
            
            // 使用更可靠的方法创建文件
            createFileUri(fileName, icsContent.toByteArray())
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * 将任务和日历事件列表合并导出为iCalendar格式文件
     * @param tasks 任务列表
     * @param events 日历事件列表
     * @param fileName 导出的文件名（不包含扩展名）
     * @return 导出的文件URI，如果导出失败则返回null
     */
    fun exportTasksAndEventsToICS(
        tasks: List<Task>,
        events: List<CalendarEvent>,
        fileName: String = "calendar_all"
    ): Uri? {
        return try {
            // 创建iCalendar内容
            val icsContent = buildString {
                appendLine("BEGIN:VCALENDAR")
                appendLine("VERSION:2.0")
                appendLine("PRODID:-//CalendarApp//CN")
                appendLine("CALSCALE:GREGORIAN")
                appendLine("METHOD:PUBLISH")
                
                // 添加所有任务
                tasks.forEach { task ->
                    append(convertTaskToICS(task))
                }
                
                // 添加所有事件
                events.forEach { event ->
                    append(convertEventToICS(event))
                }
                
                appendLine("END:VCALENDAR")
            }
            
            // 使用更可靠的方法创建文件
            createFileUri(fileName, icsContent.toByteArray())
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * 导出并分享任务
     * @param tasks 任务列表
     * @param fileName 导出的文件名（不包含扩展名）
     * @param title 分享标题
     * @return 是否成功导出并分享
     */
    fun exportAndShareTasks(
        tasks: List<Task>,
        fileName: String = "calendar_tasks",
        title: String = "日历任务"
    ): Boolean {
        val fileUri = exportTasksToICS(tasks, fileName)
        return if (fileUri != null) {
            shareICSFile(fileUri, title)
            true
        } else {
            false
        }
    }

    /**
     * 导出并分享任务和日历事件
     * @param tasks 任务列表
     * @param events 日历事件列表
     * @param fileName 导出的文件名（不包含扩展名）
     * @param title 分享标题
     * @return 是否成功导出并分享
     */
    fun exportAndShareTasksAndEvents(
        tasks: List<Task>,
        events: List<CalendarEvent>,
        fileName: String = "calendar_all",
        title: String = "日历任务和事件"
    ): Boolean {
        val fileUri = exportTasksAndEventsToICS(tasks, events, fileName)
        return if (fileUri != null) {
            shareICSFile(fileUri, title)
            true
        } else {
            false
        }
    }

    /**
     * 创建文件URI，使用更可靠的方法来处理文件创建和权限
     * @param fileName 文件名（不包含扩展名）
     * @param content 文件内容
     * @return 文件URI，如果创建失败则返回null
     */
    private fun createFileUri(fileName: String, content: ByteArray): Uri? {
        return try {
            // 对于Android 10及以上版本，使用MediaStore创建文件
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "$fileName$FILE_EXTENSION")
                    put(MediaStore.MediaColumns.MIME_TYPE, MIME_TYPE)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS)
                }
                
                val uri = context.contentResolver.insert(
                    MediaStore.Files.getContentUri("external"),
                    contentValues
                )
                
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        outputStream.write(content)
                    }
                    return uri
                }
            }
            
            // 对于Android 10以下版本，使用传统方法
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) {
                downloadsDir.mkdirs()
            }
            
            val file = File(downloadsDir, "$fileName$FILE_EXTENSION")
            FileOutputStream(file).use { outputStream ->
                outputStream.write(content)
            }
            
            Uri.fromFile(file)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * 分享iCalendar文件
     * @param fileUri iCalendar文件的URI
     * @param title 分享标题
     */
    fun shareICSFile(fileUri: Uri, title: String = "日历事件") {
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_STREAM, fileUri)
            type = MIME_TYPE
            putExtra(Intent.EXTRA_SUBJECT, title)
            
            // 添加权限，使接收方可以读取此URI
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            
            // 对于Android 7.0及以上版本，需要添加FLAG_GRANT_WRITE_URI_PERMISSION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                flags = flags or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            }
        }
        
        // 创建选择器，让用户选择分享方式
        val chooser = Intent.createChooser(shareIntent, "分享日历事件")
        
        // 确保有应用可以处理此意图
        if (shareIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(chooser)
        } else {
            // 如果没有应用可以处理此意图，显示提示
            android.widget.Toast.makeText(context, "没有找到可以处理此文件的应用", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 导出并分享日历事件
     * @param events 日历事件列表
     * @param fileName 导出的文件名（不包含扩展名）
     * @param title 分享标题
     * @return 是否成功导出并分享
     */
    fun exportAndShareEvents(
        events: List<CalendarEvent>,
        fileName: String = "calendar_events",
        title: String = "日历事件"
    ): Boolean {
        val fileUri = exportEventsToICS(events, fileName)
        return if (fileUri != null) {
            shareICSFile(fileUri, title)
            true
        } else {
            false
        }
    }

}