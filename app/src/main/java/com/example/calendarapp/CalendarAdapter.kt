package com.example.calendarapp

import android.graphics.Color
import android.util.DisplayMetrics
import android.view.LayoutInflater
import android.view.View
import android.view.MotionEvent
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.AccelerateInterpolator
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.view.animation.LinearInterpolator


import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.*
import android.content.Context
import androidx.core.content.ContextCompat
import com.example.calendarapp.utils.LunarCalendar

/**
 * CalendarAdapter
 *
 * RecyclerView 的适配器（Adapter），负责将日期数据 days 显示到每个格子中。
 *
 * 主要功能：
 *  - 根据传入的 days 列表生成对应的日期格子。
 *  - 为"今天"添加高亮背景。
 *  - 支持点击事件（点击日期时调用回调 onDayClick）。
 *  - 支持周视图和月视图切换。
 */
class CalendarAdapter(
    private val days: List<DayItem> ,// 日期列表（月视图包含占位，周视图只有7天）
    private val currentCalendar: Calendar,      // 当前显示的月份/周，用于判断是否为今天
    private val onDayClick: (Int) -> Unit,      // 点击事件回调函数，参数是日期（1..31）onDayClick 是一个 函数，这个函数 接受一个 Int 参数（日期数字），并且 不返回任何值（Unit）。
    private var selectedPosition: Int = -1 ,// 当前选中格子
    private val eventDays: Set<Int> = emptySet(),  //  有事件的日期集合
    private val onSwipeListener: ((Boolean) -> Unit)? = null,  // 滑动事件回调，true表示向左滑动，false表示向右滑动
    private val isWeekView: Boolean = false,  // 是否为周视图，默认为false（月视图）
    private val holidayWorkingDays: Map<String, Boolean> = emptyMap() // 节假日和调休日信息，key为完整日期字符串（YYYY-MM-DD），value为是否为工作日（true表示调休日，false表示节假日）
) : RecyclerView.Adapter<CalendarAdapter.DayViewHolder>() {

    data class DayItem(
        val day: Int,        // 日期数字
        val isCurrentMonth: Boolean // 是否属于当前月份
    )
    init {
        val today = Calendar.getInstance()
        val sameMonth = today.get(Calendar.MONTH) == currentCalendar.get(Calendar.MONTH)
        val sameYear = today.get(Calendar.YEAR) == currentCalendar.get(Calendar.YEAR)
        if (sameMonth && sameYear) {
            val todayDay = today.get(Calendar.DAY_OF_MONTH)
            val pos = days.indexOfFirst { it.day == todayDay && it.isCurrentMonth }

            if (pos != -1) {
                selectedPosition = pos
                // 如果希望默认选中时也触发回调，可取消下面注释
                // onDayClick(todayDay)
            }
        }
    }
    /**
     * ViewHolder：用于保存每个格子（item）的视图引用。
     * 这里的布局是 item_day.xml，里面应该有一个 TextView（id = dayText）。
     */

    @SuppressLint("ClickableViewAccessibility")
    class DayViewHolder(view: View, private val context: Context, private val onSwipeListener: ((Boolean) -> Unit)?) : RecyclerView.ViewHolder(view) {
        val dayText: TextView = view.findViewById(R.id.dayText)
        val lunarText: TextView = view.findViewById(R.id.lunarText)  // 农历日期文本
        val eventDot: View = view.findViewById(R.id.eventDot)//小圆点
        val holidayMarker: TextView = view.findViewById(R.id.holidayMarker)//节假日标记

            val container: View = view.findViewById(R.id.dayContainer)      // 外层容器
            val border: View = view.findViewById(R.id.borderAnimView)       // 边框动画层
            
            private var startX = 0f
            private var startY = 0f
            
            init {
                // 为容器设置触摸监听器，用于检测滑动事件
                container.setOnTouchListener { v, event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = event.x
                            startY = event.y
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            val diffX = event.x - startX
                            val diffY = event.y - startY
                            
                            // 判断是否为水平滑动（水平滑动距离大于垂直滑动距离）
                            if (Math.abs(diffX) > Math.abs(diffY) && Math.abs(diffX) > 100) {
                                // 触发滑动回调
                                onSwipeListener?.invoke(diffX < 0) // diffX < 0 表示向左滑动
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                }
            }


    }

    /**
     * onCreateViewHolder()
     * 负责创建新的 ViewHolder。
     * 当 RecyclerView 需要新的一行时，会调用这里。
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayViewHolder {
        // 使用 LayoutInflater 从 XML 加载 item 布局（每个格子）
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_day, parent, false)

        // ---------- 动态计算单元格大小 ----------
        // 让日历在不同屏幕上都平均分为 7 列（对应一周 7 天）
        val metrics: DisplayMetrics = parent.context.resources.displayMetrics
        val screenWidth = metrics.widthPixels       // 屏幕总宽度（像素）
        val cellWidth = screenWidth / 7             // 每列宽度 = 总宽度 / 7
        view.layoutParams.width = cellWidth         // 设置格子宽度
        
        // 根据视图类型设置高度
        if (isWeekView) {
            // 周视图使用更大的高度，使显示更美观
            view.layoutParams.height = cellWidth * 3 / 2
        } else {
            // 月视图使用较小的高度，以显示更多行
            view.layoutParams.height = cellWidth * 4 / 3 // 高度略高于宽度，使显示更美观（比例 4:3）
        }

        return DayViewHolder(view, parent.context, onSwipeListener)
    }

    /**
     * onBindViewHolder()
     * 负责为每个位置绑定数据（即显示对应的日期数字、背景色、点击事件等）。
     */

    override fun onBindViewHolder(holder: DayViewHolder, position: Int) {
        val dayItem = days[position]           // days 改成 List<DayItem>
        val day = dayItem.day
        val isCurrentMonth = dayItem.isCurrentMonth

        with(holder) {
            // 设置日期文字
            dayText.text = day.toString()

            // 设置农历日期文字
            if (isCurrentMonth) {
                val calendar = Calendar.getInstance()
                calendar.set(Calendar.YEAR, currentCalendar.get(Calendar.YEAR))
                calendar.set(Calendar.MONTH, currentCalendar.get(Calendar.MONTH))
                calendar.set(Calendar.DAY_OF_MONTH, day)
                
                val lunarDate = LunarCalendar.getLunarDate(calendar)
                lunarText.text = lunarDate
                
                // 周末判断
                val dayOfWeek = position % 7
                
                // 农历文本颜色与日期文本颜色保持一致，使用colors.xml中定义的颜色
                lunarText.setTextColor(
                    if (dayOfWeek == 5 || dayOfWeek == 6) {
                        // 周末使用灰色
                        ContextCompat.getColor(holder.itemView.context, R.color.gray_medium)
                    } else {
                        // 平日使用深色
                        ContextCompat.getColor(holder.itemView.context, R.color.gray_dark)
                    }
                )
            } else {
                lunarText.text = ""
            }

            // 今天标记
            val today = Calendar.getInstance()
            val isToday = isCurrentMonth &&
                    today.get(Calendar.YEAR) == currentCalendar.get(Calendar.YEAR) &&
                    today.get(Calendar.MONTH) == currentCalendar.get(Calendar.MONTH) &&
                    today.get(Calendar.DAY_OF_MONTH) == day

            // 小圆点，只显示当前月份任务
            val hasTask = eventDays.contains(day) && isCurrentMonth
            eventDot.visibility = if (hasTask) View.VISIBLE else View.GONE
            
            // 节假日标记，只显示当前月份
            if (isCurrentMonth) {
                // 构建完整日期字符串（YYYY-MM-DD）
                val year = currentCalendar.get(Calendar.YEAR)
                val month = currentCalendar.get(Calendar.MONTH) + 1
                val dateStr = String.format("%04d-%02d-%02d", year, month, day)
                
                if (holidayWorkingDays.containsKey(dateStr)) {
                    val isWorkingDay = holidayWorkingDays[dateStr] ?: false
                    if (isWorkingDay) {
                        // 调休日，显示红色的"班"
                        holidayMarker.text = "班"
                        holidayMarker.setTextColor(Color.parseColor("#F44336")) // 红色
                    } else {
                        // 节假日，显示蓝色的"休"
                        holidayMarker.text = "休"
                        holidayMarker.setTextColor(Color.parseColor("#2196F3")) // 蓝色
                    }
                    holidayMarker.visibility = View.VISIBLE
                } else {
                    holidayMarker.visibility = View.GONE
                }
            } else {
                holidayMarker.visibility = View.GONE
            }

            // 周末判断
            val dayOfWeek = position % 7

            // 背景颜色，使用colors.xml中定义的颜色
            when {
                isToday -> container.setBackgroundColor(ContextCompat.getColor(holder.itemView.context, R.color.today_bg))               // 今天
                dayOfWeek == 5 || dayOfWeek == 6 -> container.setBackgroundColor(ContextCompat.getColor(holder.itemView.context, R.color.weekend_bg)) // 周末
                else -> container.setBackgroundColor(ContextCompat.getColor(holder.itemView.context, R.color.background))                  // 平日
            }

            // 文字颜色，使用colors.xml中定义的颜色
            dayText.setTextColor(
                if (!isCurrentMonth) ContextCompat.getColor(holder.itemView.context, R.color.text_disabled) // 非本月淡色
                else if (dayOfWeek == 5 || dayOfWeek == 6) ContextCompat.getColor(holder.itemView.context, R.color.gray_medium) // 周末
                else ContextCompat.getColor(holder.itemView.context, R.color.gray_dark) // 平日
            )

            // 点击事件，只允许本月日期被选中
            container.setOnClickListener {
                if (!isCurrentMonth) return@setOnClickListener

                if (selectedPosition != -1) notifyItemChanged(selectedPosition)
                selectedPosition = position
                notifyItemChanged(position)
                onDayClick(day)
            }

            // 缩放效果
            container.setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.animate().scaleX(0.95f).scaleY(0.95f)
                            .setDuration(80)
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f)
                            .setDuration(120)
                            .setInterpolator(OvershootInterpolator())
                            .start()
                    }
                }
                false
            }

            // 边框显示
            if (position == selectedPosition) {
                border.visibility = View.VISIBLE
                if (border is BorderProgressView) {
                    border.reset()
                    border.startAnimationWithJelly()
                }
            } else {
                if (border is BorderProgressView) {
                    border.reset()
                } else {
                    border.visibility = View.GONE
                }
            }
        }
    }

    // 辅助函数判断今天
    private fun isToday(day: Int): Boolean {
        val today = Calendar.getInstance()
        return today.get(Calendar.YEAR) == currentCalendar.get(Calendar.YEAR) &&
                today.get(Calendar.MONTH) == currentCalendar.get(Calendar.MONTH) &&
                today.get(Calendar.DAY_OF_MONTH) == day
    }

    /**
     * getItemCount()
     * 返回列表的总长度，也就是日历格子数（包含占位格）。
     */
    override fun getItemCount(): Int = days.size
}
