package com.example.calendarapp

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.calendarapp.data.CalendarEvent
import java.text.SimpleDateFormat
import java.util.*

/**
 * DayViewAdapter - 日视图适配器
 *
 * 负责显示一天的时间轴和任务列表。
 * 每个小时作为一个条目，显示该小时内的任务。
 */
class DayViewAdapter(
    private val context: Context,
    private val selectedDate: String,
    private var tasks: List<Task>,
    private var events: List<CalendarEvent>,
    private val onTaskClick: (Task) -> Unit,
    private val onEventClick: (CalendarEvent) -> Unit
) : RecyclerView.Adapter<DayViewAdapter.HourViewHolder>() {

    // 一天的小时数（0-23）
    private val hours = 24

    /**
     * ViewHolder - 每个小时的视图持有者
     */
    class HourViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val hourText: TextView = view.findViewById(R.id.hourText)
        val hourTasksContainer: LinearLayout = view.findViewById(R.id.hourTasksContainer)
    }

    /**
     * 创建新的ViewHolder
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HourViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_hour, parent, false)
        return HourViewHolder(view)
    }

    /**
     * 绑定数据到ViewHolder
     */
    override fun onBindViewHolder(holder: HourViewHolder, position: Int) {
        val hour = position
        
        // 设置小时文本
        holder.hourText.text = String.format("%02d:00", hour)
        
        // 清空之前的任务视图
        holder.hourTasksContainer.removeAllViews()
        
        // 获取当前小时的任务
        val hourTasks = tasks.filter { task ->
            try {
                // 从任务时间字符串中提取小时
                val taskHour = task.startTime.split(":")[0].toInt()
                taskHour == hour
            } catch (e: Exception) {
                false
            }
        }
        
        // 获取当前小时的事件
        val hourEvents = events.filter { event: CalendarEvent ->
            try {
                val calendar = Calendar.getInstance()
                calendar.time = event.startTime
                calendar.get(Calendar.HOUR_OF_DAY) == hour
            } catch (e: Exception) {
                false
            }
        }
        
        // 合并任务和事件，按时间排序
        val allItems = mutableListOf<Any>()
        allItems.addAll(hourTasks)
        allItems.addAll(hourEvents)
        
        val sortedItems = allItems.sortedWith(compareBy { item ->
            when (item) {
                is Task -> {
                    // 解析任务的时间
                    val timeParts = item.startTime.split(":")
                    val hour = if (timeParts.isNotEmpty()) timeParts[0].toInt() else 0
                    val minute = if (timeParts.size > 1) timeParts[1].toInt() else 0
                    hour * 60 + minute
                }
                is CalendarEvent -> {
                    // 获取事件的时间
                    val calendar = Calendar.getInstance()
                    calendar.time = item.startTime
                    calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
                }
                else -> 0
            }
        })
        
        // 为每个项目创建视图并添加到容器中
        sortedItems.forEach { item ->
            when (item) {
                is Task -> {
                    val taskView = LayoutInflater.from(context)
                        .inflate(R.layout.item_day_task, holder.hourTasksContainer, false)
                    
                    // 设置任务标题
                    val titleView = taskView.findViewById<TextView>(R.id.dayTaskTitle)
                    titleView.text = item.title
                    
                    // 设置任务时间
                    val timeView = taskView.findViewById<TextView>(R.id.dayTaskTime)
                    timeView.text = "${item.startTime} - ${item.endTime}"
                    
                    // 设置任务类型指示器
                    val typeIndicator = taskView.findViewById<View>(R.id.dayTaskTypeIndicator)
                    val typeColor = when (item.type) {
                        TaskType.WORK -> R.color.task_work
                        TaskType.STUDY -> R.color.task_study
                        TaskType.LIFE -> R.color.task_life
                        TaskType.ENTERTAIN -> R.color.task_entertain
                    }
                    typeIndicator.setBackgroundColor(ContextCompat.getColor(context, typeColor))
                    
                    // 设置优先级标签
                    val priorityLabel = taskView.findViewById<TextView>(R.id.dayTaskPriorityLabel)
                    val (priorityColor, priorityText) = when (item.priority) {
                        TaskPriority.HIGH -> Pair(R.color.priority_high, "高")
                        TaskPriority.MEDIUM -> Pair(R.color.priority_medium, "中")
                        TaskPriority.LOW -> Pair(R.color.priority_low, "低")
                    }
                    priorityLabel.text = priorityText
                    priorityLabel.setBackgroundColor(ContextCompat.getColor(context, priorityColor))
                    
                    // 设置任务点击事件
                    taskView.setOnClickListener {
                        onTaskClick(item)
                    }
                    
                    // 添加到容器
                    holder.hourTasksContainer.addView(taskView)
                }
                is CalendarEvent -> {
                    val eventView = LayoutInflater.from(context)
                        .inflate(R.layout.item_day_task, holder.hourTasksContainer, false)
                    
                    // 设置事件标题
                    val titleView = eventView.findViewById<TextView>(R.id.dayTaskTitle)
                    titleView.text = item.title
                    
                    // 设置事件时间
                    val timeView = eventView.findViewById<TextView>(R.id.dayTaskTime)
                    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
                    val startTime = timeFormat.format(item.startTime)
                    val endTime = timeFormat.format(item.endTime)
                    timeView.text = "$startTime - $endTime"
                    
                    // 设置事件类型指示器（使用蓝色表示订阅事件）
                    val typeIndicator = eventView.findViewById<View>(R.id.dayTaskTypeIndicator)
                    typeIndicator.setBackgroundColor(ContextCompat.getColor(context, R.color.brand_blue))
                    
                    // 设置优先级标签（显示为"订阅"）
                    val priorityLabel = eventView.findViewById<TextView>(R.id.dayTaskPriorityLabel)
                    priorityLabel.text = "订阅"
                    priorityLabel.setBackgroundColor(ContextCompat.getColor(context, R.color.brand_blue))
                    
                    // 设置事件点击事件
                    eventView.setOnClickListener {
                        onEventClick(item)
                    }
                    
                    // 添加到容器
                    holder.hourTasksContainer.addView(eventView)
                }
            }
        }
    }

    /**
     * 获取项目数量
     */
    override fun getItemCount(): Int = hours

    /**
     * 更新任务列表
     */
    fun updateTasks(newTasks: List<Task>) {
        tasks = newTasks
        notifyDataSetChanged()
    }
    
    /**
     * 更新事件列表
     */
    fun updateEvents(newEvents: List<CalendarEvent>) {
        events = newEvents
        notifyDataSetChanged()
    }
    
    /**
     * 同时更新任务和事件列表
     */
    fun updateData(newTasks: List<Task>, newEvents: List<CalendarEvent>) {
        tasks = newTasks
        events = newEvents
        notifyDataSetChanged()
    }
}