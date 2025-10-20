package com.example.calendarapp
import android.graphics.Color
import com.example.calendarapp.CalendarAdapter.DayItem
import android.os.Bundle
import android.widget.ImageButton
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.*
import com.google.android.material.floatingactionbutton.FloatingActionButton

import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import com.example.calendarapp.data.AddTaskDialogFragment
import com.example.calendarapp.data.AppDatabase
import com.example.calendarapp.data.DatabaseProvider
import com.example.calendarapp.data.TaskDao
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.view.GestureDetector
import android.view.MotionEvent

/**
 * MainActivity - 支持周视图和月视图切换的日历应用
 *
 *
 */
class MainActivity : AppCompatActivity() {

    // ---------- 成员变量 ----------
    // RecyclerView：用于展示日格（7 列，代表一周的 7 天）
    private lateinit var recyclerView: RecyclerView


    // 日历 Adapter（显示每个格子的日期）
    private lateinit var adapter: CalendarAdapter

    // Calendar 对象用于操作日期（例如切换月份）——使用 java.util.Calendar
    // 注意：Calendar 的月份是从 0 开始的（0 = 一月，11 = 十二月）
    private val calendar: Calendar = Calendar.getInstance()
    private lateinit var taskRecyclerView: RecyclerView
    private lateinit var taskAdapter: TaskAdapter
    private lateinit var taskDateText: TextView
    private lateinit var monthTitleText: TextView
    private lateinit var prevMonthButton: ImageButton
    private lateinit var nextMonthButton: ImageButton
    private lateinit var weekViewButton: Button
    private lateinit var monthViewButton: Button

    private lateinit var addTaskButton: FloatingActionButton

    private val eventDays: MutableSet<String> = mutableSetOf()

    private var selectedDate: String = "" // 保存点击的日期，例如 "2025-10-18"
    private var isWeekView: Boolean = false // false表示月视图，true表示周视图

    private lateinit var taskDao: TaskDao
    private lateinit var gestureDetector: GestureDetector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 获取 Room 数据库实例
        val db = DatabaseProvider.getDatabase(this)
        taskDao = db.taskDao()

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        
        // 设置默认选中的日期为当前日期
        val todayCalendar = Calendar.getInstance()
        selectedDate = String.format("%04d-%02d-%02d",
            todayCalendar.get(Calendar.YEAR),
            todayCalendar.get(Calendar.MONTH) + 1,
            todayCalendar.get(Calendar.DAY_OF_MONTH))

        // Edge-to-Edge 适配
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // 获取视图引用
        recyclerView = findViewById(R.id.calendarRecyclerView)
        val appBarLayout = findViewById<LinearLayout>(R.id.appBar)
        monthTitleText = findViewById(R.id.monthTitleText)
        prevMonthButton = findViewById(R.id.prevMonthButton)
        nextMonthButton = findViewById(R.id.nextMonthButton)
        weekViewButton = findViewById(R.id.weekViewButton)
        monthViewButton = findViewById(R.id.monthViewButton)

        // 初始化标题
        val currentPeriodText = getCurrentPeriodText()
        monthTitleText.text = currentPeriodText
        
        // 设置视图切换按钮点击事件
        weekViewButton.setOnClickListener {
            if (!isWeekView) {
                isWeekView = true
                updateViewButtons()
                updateCalendar()
            }
        }
        
        monthViewButton.setOnClickListener {
            if (isWeekView) {
                isWeekView = false
                updateViewButtons()
                updateCalendar()
            }
        }
        
        // 设置月份/周切换按钮点击事件
        prevMonthButton.setOnClickListener {
            if (isWeekView) {
                calendar.add(Calendar.WEEK_OF_YEAR, -1)
            } else {
                calendar.add(Calendar.MONTH, -1)
            }
            updateCalendar()
        }
        
        nextMonthButton.setOnClickListener {
            if (isWeekView) {
                calendar.add(Calendar.WEEK_OF_YEAR, 1)
            } else {
                calendar.add(Calendar.MONTH, 1)
            }
            updateCalendar()
        }
        
        // 初始化视图按钮状态
        updateViewButtons()
        
        // 设置手势检测器，用于左右滑动切换月份/周
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            private val SWIPE_THRESHOLD = 100
            private val SWIPE_VELOCITY_THRESHOLD = 100
            
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val diffX = e2.x - (e1?.x ?: 0f)
                if (Math.abs(diffX) > SWIPE_THRESHOLD && Math.abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                    if (diffX > 0) {
                        // 向右滑动，切换到上一个周期
                        if (isWeekView) {
                            calendar.add(Calendar.WEEK_OF_YEAR, -1)
                        } else {
                            calendar.add(Calendar.MONTH, -1)
                        }
                        updateCalendar()
                    } else {
                        // 向左滑动，切换到下一个周期
                        if (isWeekView) {
                            calendar.add(Calendar.WEEK_OF_YEAR, 1)
                        } else {
                            calendar.add(Calendar.MONTH, 1)
                        }
                        updateCalendar()
                    }
                    return true
                }
                return false
            }
        })
        
        recyclerView.layoutManager = GridLayoutManager(this, 7)
        updateCalendar()

        // 任务列表部分
        taskRecyclerView = findViewById(R.id.taskRecyclerView)
        taskDateText = findViewById(R.id.taskDateText)
        val addTaskButton = findViewById<FloatingActionButton>(R.id.addTaskButton)

        taskRecyclerView.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)
        taskAdapter = TaskAdapter()
        taskRecyclerView.adapter = taskAdapter
        
        // 设置任务日期文本并加载当前日期的任务
        val month = todayCalendar.get(Calendar.MONTH) + 1
        val day = todayCalendar.get(Calendar.DAY_OF_MONTH)
        taskDateText.text = "${month}月${day}日任务"
        
        // 加载当前日期的任务
        lifecycleScope.launch {
            val tasks = taskDao.getTasksByDate(selectedDate)
            taskAdapter.updateData(tasks)
        }
        
        // 设置任务状态变更回调
        taskAdapter.setOnTaskCheckedChangeListener { task, isChecked ->
            lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    taskDao.updateTask(task)
                }
                // 重新加载任务列表以更新UI
                val tasks = taskDao.getTasksByDate(selectedDate)
                taskAdapter.updateData(tasks)
            }
        }

        // 设置任务编辑回调
        taskAdapter.setOnTaskEditClickListener { task ->
            val dialog = com.example.calendarapp.data.EditTaskDialogFragment.newInstance(task) { editedTask ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        taskDao.updateTask(editedTask)
                    }
                    val tasks = taskDao.getTasksByDate(selectedDate)
                    taskAdapter.updateData(tasks)
                }
            }
            dialog.show(supportFragmentManager, "EditTaskDialog")
        }

        // 设置任务删除回调
        taskAdapter.setOnTaskDeleteClickListener { task ->
            val dialog = com.example.calendarapp.data.DeleteConfirmDialogFragment.newInstance(task) { taskToDelete ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        taskDao.deleteTask(taskToDelete)
                    }
                    val tasks = taskDao.getTasksByDate(selectedDate)
                    taskAdapter.updateData(tasks)
                    
                    // 更新日历上的事件标记
                    val year = calendar.get(Calendar.YEAR)
                    val month = calendar.get(Calendar.MONTH) + 1
                    loadEventDaysForMonth(year, month)
                }
            }
            dialog.show(supportFragmentManager, "DeleteConfirmDialog")
        }

        // 添加任务按钮逻辑
        addTaskButton.setOnClickListener {
            if (selectedDate.isEmpty()) {
                Toast.makeText(this, "请先选择日期", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val dialog = AddTaskDialogFragment.newInstance(selectedDate) { newTask ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        taskDao.insertTask(newTask)
                    }
                    val tasks = taskDao.getTasksByDate(selectedDate)
                    taskAdapter.updateData(tasks)
                    
                    // 更新日历上的事件标记
                    val year = calendar.get(Calendar.YEAR)
                    val month = calendar.get(Calendar.MONTH) + 1
                    loadEventDaysForMonth(year, month)
                }
            }
            dialog.show(supportFragmentManager, "AddTaskDialog")
        }
    }

    /**
     * 更新视图按钮状态
     */
    private fun updateViewButtons() {
        if (isWeekView) {
            weekViewButton.setTextColor(Color.parseColor("#FFFFFF"))
            weekViewButton.setBackgroundResource(R.drawable.rounded_button)
            monthViewButton.setTextColor(Color.parseColor("#666666"))
            monthViewButton.setBackgroundColor(Color.TRANSPARENT)
        } else {
            weekViewButton.setTextColor(Color.parseColor("#666666"))
            weekViewButton.setBackgroundColor(Color.TRANSPARENT)
            monthViewButton.setTextColor(Color.parseColor("#FFFFFF"))
            monthViewButton.setBackgroundResource(R.drawable.rounded_button)
        }
    }

    /**
     * 获取当前显示的年月或周范围文本
     */
    private fun getCurrentPeriodText(): String {
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        
        return if (isWeekView) {
            // 获取当前周的第一天和最后一天
            val firstDayOfWeek = calendar.clone() as Calendar
            firstDayOfWeek.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            
            val lastDayOfWeek = calendar.clone() as Calendar
            lastDayOfWeek.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            
            // 如果跨月，显示为 "月日-月日"
            if (firstDayOfWeek.get(Calendar.MONTH) + 1 != lastDayOfWeek.get(Calendar.MONTH) + 1) {
                "${firstDayOfWeek.get(Calendar.MONTH) + 1}月${firstDayOfWeek.get(Calendar.DAY_OF_MONTH)}日-${lastDayOfWeek.get(Calendar.MONTH) + 1}月${lastDayOfWeek.get(Calendar.DAY_OF_MONTH)}日"
            } else {
                // 同一月内，显示为 "月日-月日"
                "${month}月${firstDayOfWeek.get(Calendar.DAY_OF_MONTH)}日-${lastDayOfWeek.get(Calendar.DAY_OF_MONTH)}日"
            }
        } else {
            // 月视图显示为 "年月"
            "${year}年${month}月"
        }
    }


    /**
     * updateCalendar()
     *
     * 刷新 UI：根据当前视图类型（周视图或月视图）生成相应的天数数据、更新标题，
     * 并创建 / 更新 adapter。
     */
    private fun updateCalendar() {
        // 更新标题栏文本
        monthTitleText.text = getCurrentPeriodText()
        
        // 根据视图类型生成数据
        val days = if (isWeekView) {
            generateWeekDays(calendar)
        } else {
            generateMonthDays(calendar)
        }

        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        
        // 先加载 eventDays
        lifecycleScope.launch {
            if (isWeekView) {
                loadEventDaysForWeek(year, month)
            } else {
                loadEventDaysForMonth(year, month)
            }
        }
        
        adapter = CalendarAdapter(
            days,
            calendar,
            onDayClick = { day ->
                if (day > 0) {
                    selectedDate = "$year-$month-$day"
                    taskDateText.text = "${month}月${day}日任务"

                    // 从数据库读取该日期任务并刷新 Adapter
                    lifecycleScope.launch {
                        val tasks = taskDao.getTasksByDate(selectedDate)
                        taskAdapter.updateData(tasks)
                    }
                }
            },
            eventDays = eventDays.mapNotNull {
                try {
                    it.split("-")[2].toInt()
                } catch (e: Exception) {
                    null
                }
            }.toSet(),
            onSwipeListener = { isLeftSwipe ->
                // 处理滑动事件
                if (isLeftSwipe) {
                    // 向左滑动，切换到下一个周期
                    if (isWeekView) {
                        calendar.add(Calendar.WEEK_OF_YEAR, 1)
                    } else {
                        calendar.add(Calendar.MONTH, 1)
                    }
                } else {
                    // 向右滑动，切换到上一个周期
                    if (isWeekView) {
                        calendar.add(Calendar.WEEK_OF_YEAR, -1)
                    } else {
                        calendar.add(Calendar.MONTH, -1)
                    }
                }
                updateCalendar()
            },
            isWeekView = isWeekView
        )

        // 把 adapter 设置给 RecyclerView
        recyclerView.adapter = adapter
    }
    
    // 重写onTouchEvent方法，将触摸事件传递给GestureDetector
    override fun onTouchEvent(event: MotionEvent): Boolean {
        return if (gestureDetector.onTouchEvent(event)) {
            true
        } else {
            super.onTouchEvent(event)
        }
    }

    /**
     * generateWeekDays(src: Calendar): List<DayItem>
     *
     * 返回一个整数列表，表示当前周的7天日期。
     * 规则：
     *  - 从周一开始，到周日结束
     *  - 如果日期不属于当前月份，isCurrentMonth设为false
     *
     * 例如：如果当前是2025年10月第3周，结果可能类似：
     * [DayItem(13, true), DayItem(14, true), ..., DayItem(19, true)]
     */
    private fun generateWeekDays(src: Calendar): List<DayItem> {
        val list = mutableListOf<DayItem>()
        // clone 出一个临时 Calendar，避免直接修改传入的 src
        val tmp = src.clone() as Calendar
        
        // 获取当前月份，用于判断日期是否属于当前月
        val currentMonth = tmp.get(Calendar.MONTH)
        val currentYear = tmp.get(Calendar.YEAR)
        
        // 设置为本周的第一天（周一）
        tmp.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        
        // 生成一周的日期（7天）
        for (i in 0..6) {
            val day = tmp.get(Calendar.DAY_OF_MONTH)
            val month = tmp.get(Calendar.MONTH)
            val year = tmp.get(Calendar.YEAR)
            
            // 判断是否属于当前月份
            val isCurrentMonth = (year == currentYear && month == currentMonth)
            
            list.add(DayItem(day, isCurrentMonth))
            
            // 移到下一天
            tmp.add(Calendar.DAY_OF_MONTH, 1)
        }
        
        return list
    }

    /**
     * generateMonthDays(src: Calendar): List<DayItem>
     *
     * 返回一个整数列表，长度为该月在日历网格中占据的格子数（包括前置/后置占位）。
     * 规则：
     *  - 0 表示占位（没有具体日期），用于对齐星期（例如某月 1 号是周三，那么周日、周一、周二三个格子为 0）
     *  - 1..maxDay 表示该月真实的日期
     *
     * 例如：如果某月 1 号是周三，且有 31 天，结果可能类似：
     * [0,0,1,2,3,4,5,6,...,31]
     */
    private fun generateMonthDays(src: Calendar): List<DayItem> {
        val list = mutableListOf<DayItem>()
        // clone 出一个临时 Calendar，避免直接修改传入的 src（因为 Calendar 是可变对象）
        val tmp = src.clone() as Calendar

        // 把日期设置为该月的第一天，方便计算该月第一天是星期几
        tmp.set(Calendar.DAY_OF_MONTH, 1)

        // 注意：Calendar 的星期值是从 1 开始：
        //  Calendar.SUNDAY = 1, Calendar.MONDAY = 2, ..., Calendar.SATURDAY = 7
        val firstDayOfWeek = tmp.get(Calendar.DAY_OF_WEEK)

        // offset 表示该月第 1 天在日历网格中需要多少个占位（0）
        // 如果 firstDayOfWeek == Calendar.SUNDAY（1），则 offset = 0（从周日开始，不需要占位）
        // 如果 firstDayOfWeek == Calendar.MONDAY（2），则 offset = 1（在第一格之前放一个占位，使得 1 号落在周一列）
        val offset = if (firstDayOfWeek == Calendar.SUNDAY) 6 else firstDayOfWeek - 2

        // 前置占位填充（这里用上个月的日期替代 0 占位）
        if (offset > 0) {
            val prevMonth = if (tmp.get(Calendar.MONTH) == 0) 11 else tmp.get(Calendar.MONTH) - 1
            val prevYear = if (tmp.get(Calendar.MONTH) == 0) tmp.get(Calendar.YEAR) - 1 else tmp.get(Calendar.YEAR)
            val prevCal = Calendar.getInstance()
            prevCal.set(prevYear, prevMonth, 1)
            val maxPrevDay = prevCal.getActualMaximum(Calendar.DAY_OF_MONTH)

            for (i in offset downTo 1) {
                list.add(DayItem(maxPrevDay - i + 1, false)) // 上个月尾部日期
            }
        }

        // 获取该月的最大天数，例如 28/29/30/31
        val maxDay = tmp.getActualMaximum(Calendar.DAY_OF_MONTH)

        // 把真实日期（1..maxDay）加入列表
        for (d in 1..maxDay) list.add(DayItem(d, true))



        return list
    }
    private fun loadEventDaysForWeek(year: Int, month: Int) {
        lifecycleScope.launch {
            // 获取当前周的第一天（周一）和最后一天（周日）
            val firstDayOfWeek = calendar.clone() as Calendar
            firstDayOfWeek.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            
            val lastDayOfWeek = calendar.clone() as Calendar
            lastDayOfWeek.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            
            // 格式化日期字符串
            val startYear = firstDayOfWeek.get(Calendar.YEAR)
            val startMonth = firstDayOfWeek.get(Calendar.MONTH) + 1
            val startDay = firstDayOfWeek.get(Calendar.DAY_OF_MONTH)
            val startDate = String.format("%04d-%02d-%02d", startYear, startMonth, startDay)
            
            val endYear = lastDayOfWeek.get(Calendar.YEAR)
            val endMonth = lastDayOfWeek.get(Calendar.MONTH) + 1
            val endDay = lastDayOfWeek.get(Calendar.DAY_OF_MONTH)
            val endDate = String.format("%04d-%02d-%02d", endYear, endMonth, endDay)

            // 查询数据库中该周范围的任务
            val tasksThisWeek = taskDao.getTasksBetween(startDate, endDate)
            eventDays.clear()
            tasksThisWeek.forEach { task ->
                eventDays.add(task.date)
            }

            // 将字符串日期转换为整数日期集合
            val eventDaysInt = eventDays.mapNotNull {
                try {
                    it.split("-")[2].toInt()
                } catch (e: Exception) {
                    null
                }
            }.toSet()
            
            // 更新适配器的事件日期
            adapter = CalendarAdapter(
                generateWeekDays(calendar),
                calendar,
                onDayClick = { day ->
                    if (day > 0) {
                        selectedDate = "$year-$month-$day"
                        taskDateText.text = "${month}月${day}日任务"

                        // 从数据库读取该日期任务并刷新 Adapter
                        lifecycleScope.launch {
                            val tasks = taskDao.getTasksByDate(selectedDate)
                            taskAdapter.updateData(tasks)
                        }
                    }
                },
                eventDays = eventDaysInt,
                onSwipeListener = { isLeftSwipe ->
                    // 处理滑动事件
                    if (isLeftSwipe) {
                        // 向左滑动，切换到下一周
                        calendar.add(Calendar.WEEK_OF_YEAR, 1)
                    } else {
                        // 向右滑动，切换到上一周
                        calendar.add(Calendar.WEEK_OF_YEAR, -1)
                    }
                    updateCalendar()
                },
                isWeekView = true
            )
            recyclerView.adapter = adapter
        }
    }

    private fun loadEventDaysForMonth(year: Int, month: Int) {
        lifecycleScope.launch {
            // 获取该月 1 日和最后一天的日期
            val startDate = String.format("%04d-%02d-01", year, month)
            val cal = Calendar.getInstance()
            cal.set(year, month - 1, 1)
            val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val endDate = String.format("%04d-%02d-%02d", year, month, lastDay)

            // 查询数据库中该范围的任务（假设 TaskDAO 能提供按范围查询的方法）
            val tasksThisMonth = taskDao.getTasksBetween(startDate, endDate)
            eventDays.clear()
            tasksThisMonth.forEach { task ->
                eventDays.add(task.date)
            }

            // 更新日历
            // 将字符串日期转换为整数日期集合
            val eventDaysInt = eventDays.mapNotNull {
                try {
                    it.split("-")[2].toInt()
                } catch (e: Exception) {
                    null
                }
            }.toSet()
            
            // 更新适配器的事件日期
            adapter = CalendarAdapter(
                generateMonthDays(calendar),
                calendar,
                onDayClick = { day ->
                    if (day > 0) {
                        selectedDate = "$year-$month-$day"
                        taskDateText.text = "${month}月${day}日任务"

                        // 从数据库读取该日期任务并刷新 Adapter
                        lifecycleScope.launch {
                            val tasks = taskDao.getTasksByDate(selectedDate)
                            taskAdapter.updateData(tasks)
                        }
                    }
                },
                eventDays = eventDaysInt,
                onSwipeListener = { isLeftSwipe ->
                    // 处理滑动事件
                    if (isLeftSwipe) {
                        // 向左滑动，切换到下个月
                        calendar.add(Calendar.MONTH, 1)
                    } else {
                        // 向右滑动，切换到上个月
                        calendar.add(Calendar.MONTH, -1)
                    }
                    updateCalendar()
                },
                isWeekView = false
            )
            recyclerView.adapter = adapter
        }
    }


}
