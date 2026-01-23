package com.example.calendarapp
import android.graphics.Color
import android.view.View
import com.example.calendarapp.CalendarAdapter.DayItem
import android.os.Bundle
import android.util.Log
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
import java.text.SimpleDateFormat
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.example.calendarapp.utils.LunarCalendar
import com.example.calendarapp.utils.CalendarExporter

import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import com.example.calendarapp.data.AddTaskDialogFragment
import com.example.calendarapp.data.AppDatabase
import com.example.calendarapp.data.DatabaseProvider
import com.example.calendarapp.data.TaskDao
import com.example.calendarapp.data.CalendarEventDao
import com.example.calendarapp.data.CalendarEvent
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.view.GestureDetector
import android.view.MotionEvent
import android.content.Intent
import com.example.calendarapp.subscription.SubscriptionManagementActivity
import com.example.calendarapp.dailyword.DailyWordManager
import com.example.calendarapp.dailyword.DailyWordNotificationManager
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.calendarapp.subscription.CalendarSubscriptionManager
import com.example.calendarapp.subscription.CalendarSourceType
import com.example.calendarapp.reminder.TaskReminderManager

/**
 * MainActivity - 支持周视图和月视图切换的日历应用
 *
 *
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val REQUEST_CODE_SUBSCRIPTION_MANAGEMENT = 1001
    }
    
    /**
     * 检查用户是否订阅了节假日
     */
    private suspend fun isHolidaySubscribed(): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val subscriptionManager = CalendarSubscriptionManager(this@MainActivity)
                val sources = subscriptionManager.getAllSubscriptionSources()
                val holidaySource = sources.find { it.type == CalendarSourceType.HOLIDAYS }
                holidaySource != null && holidaySource.isVisible
            } catch (e: Exception) {
                Log.e("MainActivity", "检查节假日订阅状态时出错", e)
                false
            }
        }
    }
    
    /**
     * 创建节假日和调休日信息映射
     * 从 JSON 文件中读取节假日和调休日信息，并返回一个映射
     * key 为完整日期字符串（YYYY-MM-DD），value 为是否为工作日（true表示调休日，false表示节假日）
     * 只有在用户订阅了节假日时才返回数据，否则返回空映射
     */
    private suspend fun createHolidayWorkingDaysMap(): Map<String, Boolean> {
        val holidayWorkingDaysMap = mutableMapOf<String, Boolean>()
        
        // 检查用户是否订阅了节假日
        val subscribed = isHolidaySubscribed()
        if (!subscribed) {
            Log.d("MainActivity", "用户未订阅节假日，不显示节假日标记")
            return holidayWorkingDaysMap
        }
        
        try {
            // 读取 JSON 文件
            val inputStream = assets.open("holidays_2025_2026.json")
            val json = inputStream.bufferedReader().use { it.readText() }
            
            // 解析 JSON
            val jsonArray = org.json.JSONArray(json)
            
            // 遍历 JSON 数组
            for (i in 0 until jsonArray.length()) {
                val jsonObject = jsonArray.getJSONObject(i)
                val dateStr = jsonObject.getString("date")
                val isWorkingDay = jsonObject.getBoolean("isWorkingDay")
                
                // 使用完整日期字符串作为键
                holidayWorkingDaysMap[dateStr] = isWorkingDay
            }
            
            inputStream.close()
        } catch (e: Exception) {
            Log.e("MainActivity", "读取节假日信息时出错", e)
        }
        
        return holidayWorkingDaysMap
    }

    // ---------- 成员变量 ----------
    // RecyclerView：用于展示日格（7 列，代表一周的 7 天）
    private lateinit var recyclerView: RecyclerView


    // 日历 Adapter（显示每个格子的日期）
    private lateinit var calendarAdapter: CalendarAdapter
    private lateinit var dayViewAdapter: DayViewAdapter
    private lateinit var yearViewAdapter: YearViewAdapter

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
    private lateinit var dayViewButton: Button
    private lateinit var yearViewButton: Button
    
    // 视图初始化标志，用于防止在视图初始化完成前点击按钮
    private var isViewInitialized = false

    private lateinit var addTaskButton: FloatingActionButton

    private val eventDays: MutableSet<String> = mutableSetOf()

    private var selectedDate: String = "" // 保存点击的日期，例如 "2025-10-18"
    private var currentViewType: ViewType = ViewType.MONTH // 默认月视图

    private lateinit var taskDao: TaskDao
    private lateinit var calendarEventDao: CalendarEventDao
    private lateinit var gestureDetector: GestureDetector
    private lateinit var dailyWordManager: DailyWordManager
    private lateinit var dailyWordNotificationManager: DailyWordNotificationManager
    private lateinit var taskReminderManager: TaskReminderManager
    private lateinit var calendarExporter: CalendarExporter
    
    // 每日单词视图相关
    private lateinit var wordText: TextView
    private lateinit var phoneticText: TextView
    private lateinit var meaningText: TextView
    private lateinit var exampleText: TextView
    private lateinit var wordDateText: TextView
    private lateinit var refreshWordButton: ImageButton
    private lateinit var dailyWordLayout: View
    
    // 通知权限请求器
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            // 权限被授予，设置每日单词通知
            setupDailyWordNotification()
        } else {
            // 权限被拒绝，显示提示
            Toast.makeText(this, "需要通知权限才能接收每日单词提醒", Toast.LENGTH_LONG).show()
        }
    }
    
    // 精确闹钟权限请求器
    private val requestExactAlarmPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            // 权限被授予，恢复所有任务提醒
            android.util.Log.d("MainActivity", "精确闹钟权限已授予，恢复所有任务提醒")
            taskReminderManager.restoreAllTaskReminders()
        } else {
            // 权限被拒绝，显示提示并引导用户去系统设置
            android.util.Log.w("MainActivity", "精确闹钟权限被拒绝，无法设置任务提醒")
            showExactAlarmPermissionDialog()
        }
    }
    
    // 通知权限请求器
    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            // 权限被授予，可以显示通知
            android.util.Log.d("MainActivity", "通知权限已授予，可以显示闹钟提醒")
        } else {
            // 权限被拒绝，显示提示
            android.util.Log.w("MainActivity", "通知权限被拒绝，无法显示闹钟提醒")
            Toast.makeText(this, "需要通知权限才能显示闹钟提醒", Toast.LENGTH_LONG).show()
        }
    }
    
    /**
     * 显示精确闹钟权限对话框，引导用户去系统设置
     */
    private fun showExactAlarmPermissionDialog() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("需要精确闹钟权限")
            .setMessage("为了确保任务提醒能够准时触发，应用需要精确闹钟权限。请在系统设置中为应用开启此权限。")
            .setPositiveButton("去设置") { _, _ ->
                // 引导用户去系统设置
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val intent = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    startActivity(intent)
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }
    
    /**
     * 检查并请求所有必要的权限
     */
    private fun checkAndRequestAllPermissions() {
        // 检查是否具有设置精确闹钟的权限
        if (taskReminderManager.canScheduleExactAlarms()) {
            // 有权限，恢复所有任务提醒
            android.util.Log.d("MainActivity", "具有设置精确闹钟的权限，恢复所有任务提醒")
            taskReminderManager.restoreAllTaskReminders()
        } else {
            // 没有权限，请求权限
            android.util.Log.d("MainActivity", "没有设置精确闹钟的权限，请求权限")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                requestExactAlarmPermissionLauncher.launch(Manifest.permission.SCHEDULE_EXACT_ALARM)
            } else {
                // Android 12 以下版本，直接恢复提醒
                taskReminderManager.restoreAllTaskReminders()
            }
        }
        
        // 检查通知权限
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!taskReminderManager.hasNotificationPermission()) {
                android.util.Log.d("MainActivity", "没有通知权限，请求权限")
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // 视图类型枚举
    enum class ViewType {
        DAY, WEEK, MONTH, YEAR
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        Log.d("MainActivity", "主活动开始创建")
        
        // 设置默认选中的日期为当前日期
        val todayCalendar = Calendar.getInstance()
        selectedDate = String.format("%04d-%02d-%02d",
            todayCalendar.get(Calendar.YEAR),
            todayCalendar.get(Calendar.MONTH) + 1,
            todayCalendar.get(Calendar.DAY_OF_MONTH))
        
        Log.d("MainActivity", "选中日期设置为: $selectedDate")
        
        try {
            enableEdgeToEdge()
            setContentView(R.layout.activity_main)
            
            Log.d("MainActivity", "布局已设置")

            // Edge-to-Edge 适配 - 添加空值检查
            val mainView = findViewById<View>(R.id.main)
            if (mainView != null) {
                ViewCompat.setOnApplyWindowInsetsListener(mainView) { v, insets ->
                    val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                    v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
                    insets
                }
                Log.d("MainActivity", "Edge-to-Edge 已配置")
            } else {
                Log.e("MainActivity", "未找到主视图")
            }
            
            // 在后台线程初始化数据库和每日单词管理器
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val db = DatabaseProvider.getDatabase(this@MainActivity)
                    taskDao = db.taskDao()
                    calendarEventDao = db.calendarEventDao()
                    
                    // 初始化每日单词管理器
                    dailyWordManager = DailyWordManager(this@MainActivity)
                    
                    Log.d("MainActivity", "数据库和每日单词管理器已初始化")
                    
                    // 切换回主线程更新UI
                    withContext(Dispatchers.Main) {
                        initializeViews()
                        checkNotificationPermission()
                        
                        // 初始化任务提醒管理器
                        taskReminderManager = TaskReminderManager(this@MainActivity)
                        android.util.Log.d("MainActivity", "任务提醒管理器已初始化")
                        
                        // 检查所有必要的权限
                        checkAndRequestAllPermissions()
                        
                        // 初始化日历导出器
                        calendarExporter = CalendarExporter(this@MainActivity)
                    }
                } catch (e: Exception) {
                    Log.e("MainActivity", "初始化时出错", e)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, "初始化失败: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "创建主活动时出错", e)
            Toast.makeText(this, "初始化失败: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
    
    /**
     * 初始化视图
     */
    private fun initializeViews() {
        Log.d("MainActivity", "开始初始化视图")

        // 获取视图引用
        recyclerView = findViewById(R.id.calendarRecyclerView)
        val appBarLayout = findViewById<LinearLayout>(R.id.appBar)
        monthTitleText = findViewById(R.id.monthTitleText)
        prevMonthButton = findViewById(R.id.prevMonthButton)
        nextMonthButton = findViewById(R.id.nextMonthButton)
        weekViewButton = findViewById(R.id.weekViewButton)
        monthViewButton = findViewById(R.id.monthViewButton)
        dayViewButton = findViewById(R.id.dayViewButton)
        yearViewButton = findViewById(R.id.yearViewButton)
        
        // 初始化每日单词视图
        initializeDailyWordViews()

        // 初始化标题
        val currentPeriodText = getCurrentPeriodText()
        monthTitleText.text = currentPeriodText
        
        // 设置视图切换按钮点击事件
        dayViewButton.setOnClickListener {
            // 检查视图是否已初始化完成
            if (!isViewInitialized) {
                Log.d("MainActivity", "视图尚未初始化完成，忽略按钮点击")
                return@setOnClickListener
            }
            
            if (currentViewType != ViewType.DAY) {
                currentViewType = ViewType.DAY
                updateViewButtons()
                updateCalendar()
            }
        }
        
        weekViewButton.setOnClickListener {
            // 检查视图是否已初始化完成
            if (!isViewInitialized) {
                Log.d("MainActivity", "视图尚未初始化完成，忽略按钮点击")
                return@setOnClickListener
            }
            
            if (currentViewType != ViewType.WEEK) {
                currentViewType = ViewType.WEEK
                updateViewButtons()
                updateCalendar()
            }
        }
        
        monthViewButton.setOnClickListener {
            // 检查视图是否已初始化完成
            if (!isViewInitialized) {
                Log.d("MainActivity", "视图尚未初始化完成，忽略按钮点击")
                return@setOnClickListener
            }
            
            if (currentViewType != ViewType.MONTH) {
                currentViewType = ViewType.MONTH
                updateViewButtons()
                updateCalendar()
            }
        }
        
        yearViewButton.setOnClickListener {
            // 检查视图是否已初始化完成
            if (!isViewInitialized) {
                Log.d("MainActivity", "视图尚未初始化完成，忽略按钮点击")
                return@setOnClickListener
            }
            
            if (currentViewType != ViewType.YEAR) {
                currentViewType = ViewType.YEAR
                updateViewButtons()
                updateCalendar()
            }
        }
        
        // 设置更多选项按钮点击事件
        val moreOptionsButton = findViewById<ImageButton>(R.id.moreOptionsButton)
        moreOptionsButton.setOnClickListener { view ->
            showMoreOptionsMenu(view)
        }
        
        // 设置月份/周切换按钮点击事件
        prevMonthButton.setOnClickListener {
            // 检查视图是否已初始化完成
            if (!isViewInitialized) {
                Log.d("MainActivity", "视图尚未初始化完成，忽略按钮点击")
                return@setOnClickListener
            }
            
            when (currentViewType) {
                ViewType.DAY -> calendar.add(Calendar.DAY_OF_MONTH, -1)
                ViewType.WEEK -> calendar.add(Calendar.WEEK_OF_YEAR, -1)
                ViewType.MONTH -> calendar.add(Calendar.MONTH, -1)
                ViewType.YEAR -> calendar.add(Calendar.YEAR, -1)
            }
            updateCalendar()
        }
        
        nextMonthButton.setOnClickListener {
            // 检查视图是否已初始化完成
            if (!isViewInitialized) {
                Log.d("MainActivity", "视图尚未初始化完成，忽略按钮点击")
                return@setOnClickListener
            }
            
            when (currentViewType) {
                ViewType.DAY -> calendar.add(Calendar.DAY_OF_MONTH, 1)
                ViewType.WEEK -> calendar.add(Calendar.WEEK_OF_YEAR, 1)
                ViewType.MONTH -> calendar.add(Calendar.MONTH, 1)
                ViewType.YEAR -> calendar.add(Calendar.YEAR, 1)
            }
            updateCalendar()
        }
        
        // 初始化视图按钮状态
        updateViewButtons()
        
        // 设置手势检测器，用于左右滑动切换日期/周/月/年
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            private val SWIPE_THRESHOLD = 100
            private val SWIPE_VELOCITY_THRESHOLD = 100
            
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val diffX = e2.x - (e1?.x ?: 0f)
                if (Math.abs(diffX) > SWIPE_THRESHOLD && Math.abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                    if (diffX > 0) {
                        // 向右滑动，切换到上一个周期
                        when (currentViewType) {
                            ViewType.DAY -> calendar.add(Calendar.DAY_OF_MONTH, -1)
                            ViewType.WEEK -> calendar.add(Calendar.WEEK_OF_YEAR, -1)
                            ViewType.MONTH -> calendar.add(Calendar.MONTH, -1)
                            ViewType.YEAR -> calendar.add(Calendar.YEAR, -1)
                        }
                    } else {
                        // 向左滑动，切换到下一个周期
                        when (currentViewType) {
                            ViewType.DAY -> calendar.add(Calendar.DAY_OF_MONTH, 1)
                            ViewType.WEEK -> calendar.add(Calendar.WEEK_OF_YEAR, 1)
                            ViewType.MONTH -> calendar.add(Calendar.MONTH, 1)
                            ViewType.YEAR -> calendar.add(Calendar.YEAR, 1)
                        }
                    }
                    updateCalendar()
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
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        taskDateText.text = "${month}月${day}日任务"
        
        // 加载当前日期的任务
        lifecycleScope.launch {
            val tasks = taskDao.getTasksByDate(selectedDate)
            taskAdapter.updateData(tasks)
        }
        
        // 设置任务状态变更回调
        taskAdapter.setOnTaskCheckedChangeListener { task, _ ->
            lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    taskDao.updateTask(task)
                }
                // 重新加载任务列表以更新UI
                val tasks = taskDao.getTasksByDate(selectedDate)
                taskAdapter.updateData(tasks)
                
                // 根据当前视图类型更新事件标记
                when (currentViewType) {
                    ViewType.DAY -> {
                        // 日视图直接刷新任务列表
                        loadDayViewTasks()
                    }
                    ViewType.WEEK -> {
                        // 周视图更新事件标记
                        val year = calendar.get(Calendar.YEAR)
                        val month = calendar.get(Calendar.MONTH) + 1
                        loadEventDaysForWeek(year, month)
                    }
                    ViewType.MONTH -> {
                        // 月视图更新事件标记
                        val year = calendar.get(Calendar.YEAR)
                        val month = calendar.get(Calendar.MONTH) + 1
                        loadEventDaysForMonth(year, month)
                    }
                    ViewType.YEAR -> {
                        // 年视图更新事件标记
                        loadYearViewTasks()
                    }
                }
            }
        }

        // 设置任务编辑回调
        taskAdapter.setOnTaskEditClickListener { task ->
            val dialog = com.example.calendarapp.data.EditTaskDialogFragment.newInstance(task) { editedTask ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        taskDao.updateTask(editedTask)
                        
                        // 更新任务提醒
                        if (editedTask.hasReminder) {
                            android.util.Log.d("MainActivity", "为编辑的任务 ${editedTask.id} 设置提醒")
                            val success = taskReminderManager.setTaskReminder(editedTask)
                            if (!success) {
                                android.util.Log.w("MainActivity", "为编辑的任务 ${editedTask.id} 设置提醒失败")
                                // 如果没有权限，显示精确闹钟权限对话框
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    // 切换到主线程显示对话框
                                    withContext(Dispatchers.Main) {
                                        showExactAlarmPermissionDialog()
                                    }
                                }
                            }
                        } else {
                            android.util.Log.d("MainActivity", "取消编辑的任务 ${editedTask.id} 的提醒")
                            taskReminderManager.cancelTaskReminder(task)
                        }
                    }
                    val tasks = taskDao.getTasksByDate(selectedDate)
                    taskAdapter.updateData(tasks)
                    
                    // 根据当前视图类型更新事件标记
                    when (currentViewType) {
                        ViewType.DAY -> {
                            // 日视图直接刷新任务列表
                            loadDayViewTasks()
                        }
                        ViewType.WEEK -> {
                            // 周视图更新事件标记
                            val year = calendar.get(Calendar.YEAR)
                            val month = calendar.get(Calendar.MONTH) + 1
                            loadEventDaysForWeek(year, month)
                        }
                        ViewType.MONTH -> {
                            // 月视图更新事件标记
                            val year = calendar.get(Calendar.YEAR)
                            val month = calendar.get(Calendar.MONTH) + 1
                            loadEventDaysForMonth(year, month)
                        }
                        ViewType.YEAR -> {
                            // 年视图更新事件标记
                            loadYearViewTasks()
                        }
                    }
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
                        
                        // 取消任务提醒
                        if (taskToDelete.hasReminder) {
                            android.util.Log.d("MainActivity", "取消删除的任务 ${taskToDelete.id} 的提醒")
                            taskReminderManager.cancelTaskReminder(taskToDelete)
                        }
                    }
                    val tasks = taskDao.getTasksByDate(selectedDate)
                    taskAdapter.updateData(tasks)
                    
                    // 根据当前视图类型更新事件标记
                    when (currentViewType) {
                        ViewType.DAY -> {
                            // 日视图直接刷新任务列表
                            loadDayViewTasks()
                        }
                        ViewType.WEEK -> {
                            // 周视图更新事件标记
                            val year = calendar.get(Calendar.YEAR)
                            val month = calendar.get(Calendar.MONTH) + 1
                            loadEventDaysForWeek(year, month)
                        }
                        ViewType.MONTH -> {
                            // 月视图更新事件标记
                            val year = calendar.get(Calendar.YEAR)
                            val month = calendar.get(Calendar.MONTH) + 1
                            loadEventDaysForMonth(year, month)
                        }
                        ViewType.YEAR -> {
                            // 年视图更新事件标记
                            loadYearViewTasks()
                        }
                    }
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
                        
                        // 如果任务有提醒，设置提醒
                        if (newTask.hasReminder) {
                            android.util.Log.d("MainActivity", "为新添加的任务 ${newTask.id} 设置提醒")
                            val success = taskReminderManager.setTaskReminder(newTask)
                            if (!success) {
                                android.util.Log.w("MainActivity", "为新添加的任务 ${newTask.id} 设置提醒失败")
                                // 如果没有权限，显示精确闹钟权限对话框
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    // 切换到主线程显示对话框
                                    withContext(Dispatchers.Main) {
                                        showExactAlarmPermissionDialog()
                                    }
                                }
                            }
                        }
                    }
                    val tasks = taskDao.getTasksByDate(selectedDate)
                    taskAdapter.updateData(tasks)
                    
                    // 立即更新 eventDays 集合，确保小圆点显示
                    eventDays.add(selectedDate)
                    
                    // 根据当前视图类型更新事件标记
                    when (currentViewType) {
                        ViewType.DAY -> {
                            // 日视图直接刷新任务列表
                            loadDayViewTasks()
                        }
                        ViewType.WEEK -> {
                            // 周视图更新事件标记
                            val year = calendar.get(Calendar.YEAR)
                            val month = calendar.get(Calendar.MONTH) + 1
                            
                            // 立即更新日历适配器，确保小圆点显示
                            if (this@MainActivity::calendarAdapter.isInitialized) {
                                // 将字符串日期转换为整数日期集合
                                val eventDaysInt = eventDays.mapNotNull {
                                    try {
                                        it.split("-")[2].toInt()
                                    } catch (e: Exception) {
                                        null
                                    }
                                }.toSet()
                                
                                // 创建节假日和调休日信息映射
                                val holidayWorkingDaysMap = createHolidayWorkingDaysMap()
                                
                                // 更新适配器
                                calendarAdapter = CalendarAdapter(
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
                                    isWeekView = true,
                                    holidayWorkingDays = holidayWorkingDaysMap
                                )
                                recyclerView.adapter = calendarAdapter
                            }
                        }
                        ViewType.MONTH -> {
                            // 月视图更新事件标记
                            val year = calendar.get(Calendar.YEAR)
                            val month = calendar.get(Calendar.MONTH) + 1
                            
                            // 立即更新日历适配器，确保小圆点显示
                            if (this@MainActivity::calendarAdapter.isInitialized) {
                                // 将字符串日期转换为整数日期集合
                                val eventDaysInt = eventDays.mapNotNull {
                                    try {
                                        it.split("-")[2].toInt()
                                    } catch (e: Exception) {
                                        null
                                    }
                                }.toSet()
                                
                                // 创建节假日和调休日信息映射
                                val holidayWorkingDaysMap = createHolidayWorkingDaysMap()
                                
                                // 更新适配器
                                calendarAdapter = CalendarAdapter(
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
                                    isWeekView = false,
                                    holidayWorkingDays = holidayWorkingDaysMap
                                )
                                recyclerView.adapter = calendarAdapter
                            }
                        }
                        ViewType.YEAR -> {
                            // 年视图更新事件标记
                            loadYearViewTasks()
                        }
                    }
                }
            }
            dialog.show(supportFragmentManager, "AddTaskDialog")
        }
        
        // 视图初始化完成
        isViewInitialized = true
    }
    
    /**
     * 初始化每日单词视图
     */
    private fun initializeDailyWordViews() {
        // 获取每日单词视图引用
        wordText = findViewById(R.id.wordText)
        phoneticText = findViewById(R.id.phoneticText)
        meaningText = findViewById(R.id.meaningText)
        exampleText = findViewById(R.id.exampleText)
        wordDateText = findViewById(R.id.wordDateText)
        refreshWordButton = findViewById(R.id.refreshWordButton)
        dailyWordLayout = findViewById(R.id.dailyWordLayout)
        
        // 更新今日单词
        updateDailyWord()
        
        // 设置刷新按钮点击事件
        refreshWordButton.setOnClickListener {
            updateDailyWord(forceRefresh = true)
            Toast.makeText(this, "已更新今日单词", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * 更新每日单词
     * @param forceRefresh 是否强制刷新（获取下一个单词）
     */
    private fun updateDailyWord(forceRefresh: Boolean = false) {
        try {
            // 检查是否订阅了每日单词
            lifecycleScope.launch(Dispatchers.IO) {
                val subscriptionManager = CalendarSubscriptionManager(this@MainActivity)
                val sources = subscriptionManager.getAllSubscriptionSources()
                val dailyWordSource = sources.find { it.type == CalendarSourceType.DAILY_WORD }
                val dailyWordSubscribed = dailyWordSource != null && dailyWordSource.isVisible
                
                withContext(Dispatchers.Main) {
                    if (dailyWordSubscribed) {
                        val todayWord = if (forceRefresh) {
                            dailyWordManager.getNextWord()
                        } else {
                            dailyWordManager.getTodayWord()
                        }
                        
                        // 更新UI
                        wordText.text = todayWord.word
                        phoneticText.text = todayWord.phonetic
                        meaningText.text = todayWord.meaning
                        exampleText.text = todayWord.example
                        
                        // 更新日期文本
                        val currentDate = java.time.LocalDate.now()
                        val formatter = java.time.format.DateTimeFormatter.ofPattern("MM月dd日")
                        wordDateText.text = currentDate.format(formatter)
                        
                        // 标记为已查看
                        dailyWordManager.markTodayWordAsViewed()
                        
                        // 显示每日单词视图
                        dailyWordLayout.visibility = View.VISIBLE
                        
                        Log.d("MainActivity", "每日单词已更新: ${todayWord.word}")
                    } else {
                        // 隐藏每日单词视图
                        dailyWordLayout.visibility = View.GONE
                        Log.d("MainActivity", "用户未订阅每日单词，隐藏视图")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "更新每日单词时出错", e)
            Toast.makeText(this, "更新每日单词失败", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * 检查通知权限
     */
    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED -> {
                    // 权限已授予，设置每日单词通知
                    setupDailyWordNotification()
                }
                else -> {
                    // 请求权限
                    requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        } else {
            // Android 13以下版本，直接设置通知
            setupDailyWordNotification()
        }
    }
    
    /**
     * 设置每日单词通知
     */
    private fun setupDailyWordNotification() {
        try {
            dailyWordNotificationManager = DailyWordNotificationManager(this)
            dailyWordNotificationManager.scheduleDailyWordNotification()
            Log.d("MainActivity", "每日单词通知已设置")
        } catch (e: Exception) {
            Log.e("MainActivity", "设置每日单词通知时出错", e)
            Toast.makeText(this, "设置每日单词通知失败", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 更新视图按钮状态
     */
    private fun updateViewButtons() {
        // 重置所有按钮状态
        dayViewButton.setTextColor(Color.parseColor("#666666"))
        dayViewButton.setBackgroundColor(Color.TRANSPARENT)
        weekViewButton.setTextColor(Color.parseColor("#666666"))
        weekViewButton.setBackgroundColor(Color.TRANSPARENT)
        monthViewButton.setTextColor(Color.parseColor("#666666"))
        monthViewButton.setBackgroundColor(Color.TRANSPARENT)
        yearViewButton.setTextColor(Color.parseColor("#666666"))
        yearViewButton.setBackgroundColor(Color.TRANSPARENT)
        
        // 设置当前视图按钮为选中状态
        when (currentViewType) {
            ViewType.DAY -> {
                dayViewButton.setTextColor(Color.parseColor("#FFFFFF"))
                dayViewButton.setBackgroundResource(R.drawable.rounded_button)
            }
            ViewType.WEEK -> {
                weekViewButton.setTextColor(Color.parseColor("#FFFFFF"))
                weekViewButton.setBackgroundResource(R.drawable.rounded_button)
            }
            ViewType.MONTH -> {
                monthViewButton.setTextColor(Color.parseColor("#FFFFFF"))
                monthViewButton.setBackgroundResource(R.drawable.rounded_button)
            }
            ViewType.YEAR -> {
                yearViewButton.setTextColor(Color.parseColor("#FFFFFF"))
                yearViewButton.setBackgroundResource(R.drawable.rounded_button)
            }
        }
    }

    /**
     * 获取当前显示的年月或周范围文本
     */
    private fun getCurrentPeriodText(): String {
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        
        return when (currentViewType) {
            ViewType.DAY -> {
                // 日视图显示为 "年月日"
                "${year}年${month}月${day}日"
            }
            ViewType.WEEK -> {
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
            }
            ViewType.MONTH -> {
                // 月视图显示为 "年月"
                "${year}年${month}月"
            }
            ViewType.YEAR -> {
                // 年视图显示为 "年"
                "${year}年"
            }
        }
    }


    /**
     * updateCalendar()
     *
     * 刷新 UI：根据当前视图类型（日视图、周视图、月视图或年视图）生成相应的数据、更新标题，
     * 并创建 / 更新 adapter。
     */
    private fun updateCalendar() {
        // 更新标题栏文本
        monthTitleText.text = getCurrentPeriodText()
        
        // 根据视图类型显示或隐藏星期标题栏
        val weekHeader = findViewById<LinearLayout>(R.id.weekHeader)
        weekHeader.visibility = when (currentViewType) {
            ViewType.DAY, ViewType.YEAR -> View.GONE
            ViewType.WEEK, ViewType.MONTH -> View.VISIBLE
        }
        
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        
        // 根据视图类型更新UI
        when (currentViewType) {
            ViewType.DAY -> {
                // 设置日视图布局管理器
                recyclerView.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)
                
                // 初始化日视图适配器
                dayViewAdapter = DayViewAdapter(
                    this,
                    selectedDate,
                    emptyList(),
                    emptyList(),
                    onTaskClick = { task ->
                        // 处理任务点击事件
                        val dialog = com.example.calendarapp.data.EditTaskDialogFragment.newInstance(task) { editedTask ->
                            lifecycleScope.launch {
                                withContext(Dispatchers.IO) {
                                    taskDao.updateTask(editedTask)
                                }
                                val tasks = taskDao.getTasksByDate(selectedDate)
                                taskAdapter.updateData(tasks)
                                // 更新日视图
                                loadDayViewTasks()
                            }
                        }
                        dialog.show(supportFragmentManager, "EditTaskDialog")
                    },
                    onEventClick = { event: CalendarEvent ->
                        // 处理事件点击事件
                        Toast.makeText(this, "事件: ${event.title}", Toast.LENGTH_SHORT).show()
                    }
                )
                
                // 加载日视图任务
                loadDayViewTasks()
                
                // 把 adapter 设置给 RecyclerView
                recyclerView.adapter = dayViewAdapter
            }
            
            ViewType.WEEK -> {
                // 设置周视图布局管理器
                recyclerView.layoutManager = GridLayoutManager(this, 7)
                
                // 根据视图类型生成数据
                val days = generateWeekDays(calendar)
                
                // 创建一个初始适配器，确保RecyclerView有适配器
                calendarAdapter = CalendarAdapter(
                    days,
                    calendar,
                    onDayClick = { day ->
                        if (day > 0) {
                            selectedDate = "$year-$month-$day"
                            
                            // 检查taskDateText是否已初始化
                            if (this@MainActivity::taskDateText.isInitialized) {
                                taskDateText.text = "${month}月${day}日任务"
                            }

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
                            // 向左滑动，切换到下一周
                            calendar.add(Calendar.WEEK_OF_YEAR, 1)
                        } else {
                            // 向右滑动，切换到上一周
                            calendar.add(Calendar.WEEK_OF_YEAR, -1)
                        }
                        updateCalendar()
                    },
                    isWeekView = true,
                    holidayWorkingDays = emptyMap() // 临时设置为空映射，将在协程中更新
                )

                // 把 adapter 设置给 RecyclerView
                recyclerView.adapter = calendarAdapter
                
                // 在协程中加载 eventDays 和节假日信息，并更新适配器
                lifecycleScope.launch {
                    loadEventDaysForWeek(year, month)
                }
            }
            
            ViewType.MONTH -> {
                // 设置月视图布局管理器
                recyclerView.layoutManager = GridLayoutManager(this, 7)
                
                // 根据视图类型生成数据
                val days = generateMonthDays(calendar)
                
                // 创建一个初始适配器，确保RecyclerView有适配器
                calendarAdapter = CalendarAdapter(
                    days,
                    calendar,
                    onDayClick = { day ->
                        if (day > 0) {
                            selectedDate = "$year-$month-$day"
                            
                            // 检查taskDateText是否已初始化
                            if (this@MainActivity::taskDateText.isInitialized) {
                                taskDateText.text = "${month}月${day}日任务"
                            }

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
                            // 向左滑动，切换到下个月
                            calendar.add(Calendar.MONTH, 1)
                        } else {
                            // 向右滑动，切换到上个月
                            calendar.add(Calendar.MONTH, -1)
                        }
                        updateCalendar()
                    },
                    isWeekView = false,
                    holidayWorkingDays = emptyMap() // 临时设置为空映射，将在协程中更新
                )

                // 把 adapter 设置给 RecyclerView
                recyclerView.adapter = calendarAdapter
                
                // 在协程中加载 eventDays 和节假日信息，并更新适配器
                lifecycleScope.launch {
                    loadEventDaysForMonth(year, month)
                }
            }
            
            ViewType.YEAR -> {
                // 设置年视图布局管理器
                recyclerView.layoutManager = GridLayoutManager(this, 3)
                
                // 初始化年视图适配器
                yearViewAdapter = YearViewAdapter(
                    this,
                    year,
                    emptyList(),
                    onMonthClick = { month ->
                        // 点击月份，切换到月视图
                        currentViewType = ViewType.MONTH
                        calendar.set(Calendar.MONTH, month - 1)
                        updateViewButtons()
                        updateCalendar()
                    },
                    onDayClick = { dateStr ->
                        // 点击具体日期，切换到日视图
                        selectedDate = dateStr
                        currentViewType = ViewType.DAY
                        
                        // 解析日期字符串并设置日历
                        val dateParts = dateStr.split("-")
                        if (dateParts.size == 3) {
                            calendar.set(Calendar.YEAR, dateParts[0].toInt())
                            calendar.set(Calendar.MONTH, dateParts[1].toInt() - 1)
                            calendar.set(Calendar.DAY_OF_MONTH, dateParts[2].toInt())
                        }
                        
                        // 更新任务日期文本
                        val month = calendar.get(Calendar.MONTH) + 1
                        val day = calendar.get(Calendar.DAY_OF_MONTH)
                        
                        // 检查taskDateText是否已初始化
                        if (this@MainActivity::taskDateText.isInitialized) {
                            taskDateText.text = "${month}月${day}日任务"
                        }
                        
                        // 加载该日期的任务
                        lifecycleScope.launch {
                            val tasks = taskDao.getTasksByDate(selectedDate)
                            taskAdapter.updateData(tasks)
                        }
                        
                        updateViewButtons()
                        updateCalendar()
                    }
                )
                
                // 加载年视图任务
                loadYearViewTasks()
                
                // 把 adapter 设置给 RecyclerView
                recyclerView.adapter = yearViewAdapter
            }
        }
    }
    
    /**
     * 加载日视图任务
     */
    private fun loadDayViewTasks() {
        lifecycleScope.launch {
            val tasks = taskDao.getTasksByDate(selectedDate)
            val events = calendarEventDao.getEventsByDate(selectedDate)
            
            // 将任务和事件合并到一个列表中
            val allItems = mutableListOf<Any>()
            allItems.addAll(tasks)
            allItems.addAll(events)
            
            // 按时间排序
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
            
            // 使用updateData方法同时更新任务和事件
            val taskItems = sortedItems.filterIsInstance<Task>()
            val eventItems = sortedItems.filterIsInstance<CalendarEvent>()
            dayViewAdapter.updateData(taskItems, eventItems)
        }
    }
    
    /**
     * 加载年视图任务
     */
    private fun loadYearViewTasks() {
        lifecycleScope.launch {
            val year = calendar.get(Calendar.YEAR)
            val startDate = String.format("%04d-01-01", year)
            val endDate = String.format("%04d-12-31", year)
            
            val tasksThisYear = taskDao.getTasksBetween(startDate, endDate)
            val eventsThisYear = calendarEventDao.getEventsBetweenDates(startDate, endDate)
            
            // 更新年视图适配器，传递任务和日历事件
            yearViewAdapter.updateTasks(tasksThisYear, eventsThisYear)
        }
    }
    
    // 重写onTouchEvent方法，将触摸事件传递给GestureDetector
    override fun onTouchEvent(event: MotionEvent): Boolean {
        return if (gestureDetector.onTouchEvent(event)) {
            true
        } else {
            super.onTouchEvent(event)
        }
    }

    // 处理从订阅管理活动返回的结果
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        
        if (requestCode == REQUEST_CODE_SUBSCRIPTION_MANAGEMENT) {
            // 检查是否有刷新每日单词的请求
            val shouldRefreshDailyWord = if (data != null) {
                data.getBooleanExtra("refresh_daily_word", false)
            } else {
                false
            }
            
            if (shouldRefreshDailyWord) {
                // 强制刷新每日单词，清除缓存并重新加载
                lifecycleScope.launch(Dispatchers.IO) {
                    // 清除每日单词的查看状态，以便重新加载
                    dailyWordManager.resetLearningProgress()
                    
                    // 切换回主线程更新UI
                    withContext(Dispatchers.Main) {
                        updateDailyWord(forceRefresh = true)
                        Toast.makeText(this@MainActivity, "每日单词已刷新", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                // 普通更新每日单词视图
                updateDailyWord()
            }
            
            // 同时更新日历视图，以便节假日标记能够正确显示或隐藏
            updateCalendar()
        }
        
        // 检查精确闹钟权限是否有变化
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // 检查 taskReminderManager 是否已初始化
            if (this@MainActivity::taskReminderManager.isInitialized) {
                if (taskReminderManager.canScheduleExactAlarms()) {
                    android.util.Log.d("MainActivity", "精确闹钟权限已恢复，重新设置所有任务提醒")
                    taskReminderManager.restoreAllTaskReminders()
                }
            } else {
                // 如果 taskReminderManager 未初始化，则先初始化
                android.util.Log.d("MainActivity", "taskReminderManager 未初始化，正在初始化...")
                taskReminderManager = TaskReminderManager(this@MainActivity)
                
                // 初始化后检查权限并恢复提醒
                if (taskReminderManager.canScheduleExactAlarms()) {
                    android.util.Log.d("MainActivity", "精确闹钟权限已恢复，重新设置所有任务提醒")
                    taskReminderManager.restoreAllTaskReminders()
                }
            }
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
        // 如果 firstDayOfWeek == Calendar.SUNDAY（1），则 offset = 6（从周一开始，需要6个占位）
        // 如果 firstDayOfWeek == Calendar.MONDAY（2），则 offset = 0（从周一开始，不需要占位）
        // 如果 firstDayOfWeek == Calendar.TUESDAY（3），则 offset = 1（从周一开始，需要1个占位）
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

        // 计算当前需要的行数（每行7天）
        val totalCells = list.size
        val rowsNeeded = (totalCells + 6) / 7 // 向上取整计算需要的行数
        
        // 计算需要多少个后置占位，确保日历网格是完整的行
        val remainingCells = if (totalCells % 7 == 0) 0 else 7 - (totalCells % 7)
        
        // 添加下个月的日期作为后置占位，只填充到完整的一行
        if (remainingCells > 0) {
            val nextMonth = if (tmp.get(Calendar.MONTH) == 11) 0 else tmp.get(Calendar.MONTH) + 1
            val nextYear = if (tmp.get(Calendar.MONTH) == 11) tmp.get(Calendar.YEAR) + 1 else tmp.get(Calendar.YEAR)
            
            for (i in 1..remainingCells) {
                list.add(DayItem(i, false)) // 下个月开始日期
            }
        }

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

            // 查询数据库中该周范围的任务（只显示用户创建的任务，不显示节假日事件）
            val tasksThisWeek = taskDao.getTasksBetween(startDate, endDate)
            
            eventDays.clear()
            // 只添加任务日期，不添加节假日事件日期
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
            
            // 创建节假日和调休日信息映射（只有在用户订阅了节假日时才包含数据）
            val holidayWorkingDaysMap = createHolidayWorkingDaysMap()
            
            // 更新适配器的事件日期
            calendarAdapter = CalendarAdapter(
                generateWeekDays(calendar),
                calendar,
                onDayClick = { day ->
                    if (day > 0) {
                        selectedDate = "$year-$month-$day"
                        
                        // 检查taskDateText是否已初始化
                        if (this@MainActivity::taskDateText.isInitialized) {
                            taskDateText.text = "${month}月${day}日任务"
                        }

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
                isWeekView = true,
                holidayWorkingDays = holidayWorkingDaysMap
            )
            recyclerView.adapter = calendarAdapter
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

            // 查询数据库中该月范围的任务（只显示用户创建的任务，不显示节假日事件）
            val tasksThisMonth = taskDao.getTasksBetween(startDate, endDate)
            
            eventDays.clear()
            // 只添加任务日期，不添加节假日事件日期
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
            
            // 创建节假日和调休日信息映射（只有在用户订阅了节假日时才包含数据）
            val holidayWorkingDaysMap = createHolidayWorkingDaysMap()
            
            // 更新适配器的事件日期
            calendarAdapter = CalendarAdapter(
                generateMonthDays(calendar),
                calendar,
                onDayClick = { day ->
                    if (day > 0) {
                        selectedDate = "$year-$month-$day"
                        
                        // 检查taskDateText是否已初始化
                        if (this@MainActivity::taskDateText.isInitialized) {
                            taskDateText.text = "${month}月${day}日任务"
                        }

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
                isWeekView = false,
                holidayWorkingDays = holidayWorkingDaysMap
            )
            recyclerView.adapter = calendarAdapter
        }
    
    
    }
    
    /**
     * 导出日历事件
     */
    private fun exportCalendarEvents() {
        lifecycleScope.launch {
            try {
                // 使用事务获取所有任务和日历事件
                val (tasks, events) = withContext(Dispatchers.IO) {
                    val database = DatabaseProvider.getDatabase(this@MainActivity)
                    val tasksList = taskDao.getAllTasks()
                    val eventsList = calendarEventDao.getAllCalendarEvents()
                    Pair(tasksList, eventsList)
                }
                
                if (tasks.isEmpty() && events.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, "没有可导出的任务或日历事件", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                
                // 生成文件名（使用当前日期）
                val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
                val fileName = "calendar_all_${dateFormat.format(Date())}"
                
                // 导出并分享任务和事件
                val success = calendarExporter.exportAndShareTasksAndEvents(tasks, events, fileName, "我的日历任务和事件")
                
                if (!success) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, "导出失败，请重试", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "导出日历事件时出错", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "导出失败: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    
    /**
     * 显示导入日历对话框
     */
    private fun showImportCalendarDialog() {
        val importDialog = com.example.calendarapp.subscription.ImportCalendarDialogFragment.newInstance()
        importDialog.show(supportFragmentManager, "ImportCalendarDialog")
    }
    
    /**
     * 显示更多选项菜单
     */
    private fun showMoreOptionsMenu(view: View) {
        val popup = android.widget.PopupMenu(this, view)
        popup.menuInflater.inflate(R.menu.menu_main_options, popup.menu)
        
        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_subscription -> {
                    val intent = Intent(this, SubscriptionManagementActivity::class.java)
                    startActivityForResult(intent, REQUEST_CODE_SUBSCRIPTION_MANAGEMENT)
                    true
                }
                R.id.action_export -> {
                    exportCalendarEvents()
                    true
                }
                R.id.action_import -> {
                    showImportCalendarDialog()
                    true
                }
                else -> false
            }
        }
        
        popup.show()
    }
}
