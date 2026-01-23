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
import com.example.calendarapp.Task
import java.util.*

/**
 * YearViewAdapter - 年视图适配器
 *
 * 负责显示一年的月份网格，每个月份显示为一个卡片，包含该月的日期和事件标记。
 */
class YearViewAdapter(
    private val context: Context,
    private val year: Int,
    private val tasks: List<Task>,
    private val calendarEvents: List<com.example.calendarapp.data.CalendarEvent> = emptyList(),
    private val onMonthClick: (Int) -> Unit,  // 点击月份的回调，参数是月份（1-12）
    private val onDayClick: (String) -> Unit   // 点击具体日期的回调，参数是日期字符串（如 "2025-10-18"）
) : RecyclerView.Adapter<YearViewAdapter.MonthViewHolder>() {

    // 用于存储当前的任务和日历事件
    private var currentTasks = tasks
    private var currentCalendarEvents = calendarEvents

    // 一年的月份数（1-12）
    private val months = 12

    /**
     * ViewHolder - 每个月的视图持有者
     */
    class MonthViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val monthTitle: TextView = view.findViewById(R.id.monthTitle)
        val monthDaysGrid: LinearLayout = view.findViewById(R.id.monthDaysGrid)
        val eventCountText: TextView = view.findViewById(R.id.eventCountText)
    }

    /**
     * 创建新的ViewHolder
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MonthViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_month, parent, false)
        return MonthViewHolder(view)
    }

    /**
     * 绑定数据到ViewHolder
     */
    override fun onBindViewHolder(holder: MonthViewHolder, position: Int) {
        val month = position + 1  // 月份从1开始
        
        // 设置月份标题
        val monthNames = arrayOf("1月", "2月", "3月", "4月", "5月", "6月", "7月", "8月", "9月", "10月", "11月", "12月")
        holder.monthTitle.text = monthNames[position]
        
        // 清空之前的日期网格
        holder.monthDaysGrid.removeAllViews()
        
        // 获取该月的任务
        val monthTasks = currentTasks.filter { task ->
            try {
                val taskYear = task.date.split("-")[0].toInt()
                val taskMonth = task.date.split("-")[1].toInt()
                taskYear == year && taskMonth == month
            } catch (e: Exception) {
                false
            }
        }
        
        // 获取该月的日历事件
        val monthEvents = currentCalendarEvents.filter { event ->
            try {
                val eventYear = event.startTime.toString().split("-")[0].toInt()
                val eventMonth = event.startTime.toString().split("-")[1].toInt()
                eventYear == year && eventMonth == month
            } catch (e: Exception) {
                false
            }
        }
        
        // 更新事件计数（包括任务和日历事件）
        val totalEventCount = monthTasks.size + monthEvents.size
        holder.eventCountText.text = "${totalEventCount} 个事件"
        
        // 生成该月的日期网格
        generateMonthDaysGrid(holder.monthDaysGrid, month, monthTasks, monthEvents)
        
        // 设置月份点击事件
        holder.itemView.setOnClickListener {
            onMonthClick(month)
        }
    }

    /**
     * 生成月份的日期网格
     */
    private fun generateMonthDaysGrid(container: LinearLayout, month: Int, monthTasks: List<Task>, monthEvents: List<com.example.calendarapp.data.CalendarEvent>) {
        val calendar = Calendar.getInstance()
        calendar.set(year, month - 1, 1)  // 月份从0开始
        
        // 获取该月第一天是星期几
        val firstDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        
        // 计算需要的前置空白数
        val offset = if (firstDayOfWeek == Calendar.SUNDAY) 6 else firstDayOfWeek - 2
        
        // 获取该月的最大天数
        val maxDay = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        
        // 创建日期网格的行
        var currentRow: LinearLayout? = null
        var dayCount = 0
        
        // 添加前置空白
        for (i in 0 until offset) {
            if (currentRow == null || dayCount % 7 == 0) {
                currentRow = createNewRow(container)
                dayCount = 0
            }
            
            val blankView = LayoutInflater.from(context)
                .inflate(R.layout.item_month_day, currentRow, false)
            currentRow.addView(blankView)
            dayCount++
        }
        
        // 添加日期
        for (day in 1..maxDay) {
            if (currentRow == null || dayCount % 7 == 0) {
                currentRow = createNewRow(container)
                dayCount = 0
            }
            
            val dayView = LayoutInflater.from(context)
                .inflate(R.layout.item_month_day, currentRow, false)
            
            // 设置日期文本
            val dayText = dayView.findViewById<TextView>(R.id.monthDayText)
            dayText.text = day.toString()
            
            // 检查该日期是否有任务或日历事件
            val dateStr = String.format("%04d-%02d-%02d", year, month, day)
            val hasTask = monthTasks.any { it.date == dateStr }
            
            // 检查该日期是否有日历事件
            val hasEvent = try {
                val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                val targetDate = dateFormat.parse(dateStr)
                
                monthEvents.any { event ->
                    try {
                        val eventDate = event.startTime
                        dateFormat.format(eventDate) == dateStr
                    } catch (e: Exception) {
                        false
                    }
                }
            } catch (e: Exception) {
                false
            }
            
            // 显示事件标记（如果有任务或日历事件）
            val eventDot = dayView.findViewById<View>(R.id.monthDayEventDot)
            eventDot.visibility = if (hasTask || hasEvent) View.VISIBLE else View.GONE
            
            // 设置日期点击事件
            dayView.setOnClickListener {
                onDayClick(dateStr)
            }
            
            // 设置今天的高亮
            val today = Calendar.getInstance()
            if (today.get(Calendar.YEAR) == year && 
                today.get(Calendar.MONTH) + 1 == month && 
                today.get(Calendar.DAY_OF_MONTH) == day) {
                dayText.setTextColor(ContextCompat.getColor(context, R.color.brand_blue))
                dayText.text = "$day"
            }
            
            currentRow.addView(dayView)
            dayCount++
        }
    }

    /**
     * 创建新的行
     */
    private fun createNewRow(container: LinearLayout): LinearLayout {
        val row = LinearLayout(context)
        row.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        row.orientation = LinearLayout.HORIZONTAL
        container.addView(row)
        return row
    }

    /**
     * 获取项目数量
     */
    override fun getItemCount(): Int = months

    /**
     * 更新任务列表
     */
    fun updateTasks(newTasks: List<Task>, newEvents: List<com.example.calendarapp.data.CalendarEvent> = emptyList()) {
        currentTasks = newTasks
        currentCalendarEvents = newEvents
        notifyDataSetChanged()
    }
}