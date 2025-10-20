package com.example.calendarapp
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
import androidx.room.Room.databaseBuilder
import com.example.calendarapp.data.AddTaskDialogFragment
import com.example.calendarapp.data.AppDatabase
import com.example.calendarapp.data.TaskDao
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.view.GestureDetector
import android.view.MotionEvent

/**
 * MainActivity - 一个简单的月视图日历示例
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

    private lateinit var addTaskButton: FloatingActionButton

    private val eventDays: MutableSet<String> = mutableSetOf()

    private var selectedDate: String = "" // 保存点击的日期，例如 "2025-10-18"

    private lateinit var taskDao: TaskDao
    private lateinit var gestureDetector: GestureDetector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 获取 Room 数据库实例
        val db = databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "calendar_db"
        ).build()
        taskDao = db.taskDao()

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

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

        // 初始化月份标题
        val currentMonthText = getCurrentMonthText()
        monthTitleText.text = currentMonthText
        
        // 设置月份切换按钮点击事件
        prevMonthButton.setOnClickListener {
            calendar.add(Calendar.MONTH, -1)
            updateCalendar()
        }
        
        nextMonthButton.setOnClickListener {
            calendar.add(Calendar.MONTH, 1)
            updateCalendar()
        }
        
        // 设置手势检测器，用于左右滑动切换月份
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            private val SWIPE_THRESHOLD = 100
            private val SWIPE_VELOCITY_THRESHOLD = 100
            
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val diffX = e2.x - (e1?.x ?: 0f)
                if (Math.abs(diffX) > SWIPE_THRESHOLD && Math.abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                    if (diffX > 0) {
                        // 向右滑动，切换到上个月
                        calendar.add(Calendar.MONTH, -1)
                        updateCalendar()
                    } else {
                        // 向左滑动，切换到下个月
                        calendar.add(Calendar.MONTH, 1)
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
        
        // 设置任务状态变更回调
        taskAdapter.setOnTaskCheckedChangeListener { task, isChecked ->
            lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    taskDao.updateTask(task)
                }
            }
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
     * 获取当前显示的年月，例如 "2025年10月"
     */
    private fun getCurrentMonthText(): String {
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        return "${year}年${month}月"
    }


    /**
     * updateCalendar()
     *
     * 刷新 UI：生成当前 calendar 指定月份的天数数据、更新标题（年月），
     * 并创建 / 更新 adapter（其中设置了点击事件回调，示例里弹出 Toast）。
     */
    private fun updateCalendar() {
        // 生成当前 calendar 指定月份的 days 数据（包含占位 0）
        val days = generateMonthDays(calendar)

        // 更新标题栏文本（注意 Calendar.MONTH 从 0 开始，所以显示时要 +1）
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val currentMonthText = "${year}年${month}月"
        monthTitleText.text = currentMonthText
        
        // 先加载 eventDays
        lifecycleScope.launch {
            loadEventDaysForMonth(year, month)
        }
        adapter = CalendarAdapter(
            days,
            calendar,
            onDayClick = { day ->
                if (day > 0) {
                    selectedDate = "$year-$month-$day"
                    taskDateText.text = "${month}月${day}日任务"

                    // TODO: 从数据库读取该日期任务并刷新 Adapter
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
                    // 向左滑动，切换到下个月
                    calendar.add(Calendar.MONTH, 1)
                } else {
                    // 向右滑动，切换到上个月
                    calendar.add(Calendar.MONTH, -1)
                }
                updateCalendar()
            }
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
     * generateMonthDays(src: Calendar): List<Int>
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
                }
            )
            recyclerView.adapter = adapter
        }
    }


}
