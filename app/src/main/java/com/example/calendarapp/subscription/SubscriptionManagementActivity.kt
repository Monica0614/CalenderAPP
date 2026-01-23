package com.example.calendarapp.subscription

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.calendarapp.R
import com.example.calendarapp.data.CalendarSource as DataCalendarSource
import com.example.calendarapp.data.CalendarSourceDao
import com.example.calendarapp.data.CalendarEventDao
import com.example.calendarapp.data.DatabaseProvider
import kotlinx.coroutines.launch

/**
 * 订阅管理Activity
 */
class SubscriptionManagementActivity : AppCompatActivity() {

    private lateinit var toolbar: Toolbar
    private lateinit var mySubscriptionSourcesRecyclerView: RecyclerView
    private lateinit var recommendedSourcesRecyclerView: RecyclerView
    private lateinit var emptyStateLayout: View
    private lateinit var addSubscriptionButton: View

    private lateinit var calendarSourceDao: CalendarSourceDao
    private lateinit var calendarEventDao: CalendarEventDao
    private lateinit var subscriptionManager: CalendarSubscriptionManager

    private lateinit var subscriptionSourceAdapter: SubscriptionSourceAdapter
    private lateinit var subscriptionRecommendationAdapter: SubscriptionRecommendationAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_subscription_management)

        // 初始化数据库
        val database = DatabaseProvider.getDatabase(this)
        calendarSourceDao = database.calendarSourceDao()
        calendarEventDao = database.calendarEventDao()

        // 初始化订阅管理器
        subscriptionManager = CalendarSubscriptionManager(this)

        // 初始化视图
        toolbar = findViewById(R.id.toolbar)
        mySubscriptionSourcesRecyclerView = findViewById(R.id.mySubscriptionSourcesRecyclerView)
        recommendedSourcesRecyclerView = findViewById(R.id.recommendedSourcesRecyclerView)
        emptyStateLayout = findViewById(R.id.emptyStateLayout)
        addSubscriptionButton = findViewById(R.id.addSubscriptionButton)

        // 设置工具栏
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "日历订阅"

        // 设置RecyclerView
        mySubscriptionSourcesRecyclerView.layoutManager = LinearLayoutManager(this)
        recommendedSourcesRecyclerView.layoutManager = LinearLayoutManager(this)

        // 初始化适配器
        subscriptionSourceAdapter = SubscriptionSourceAdapter(
            context = this,
            calendarSourceDao = calendarSourceDao,
            calendarEventDao = calendarEventDao,
            onSyncClick = { source ->
                lifecycleScope.launch {
                    val success = subscriptionManager.syncSubscriptionSource(source.id.toInt())
                    if (success) {
                        Toast.makeText(this@SubscriptionManagementActivity, "同步成功", Toast.LENGTH_SHORT).show()
                        loadSubscriptionSources()
                    } else {
                        Toast.makeText(this@SubscriptionManagementActivity, "同步失败", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDeleteClick = { source ->
                lifecycleScope.launch {
                    subscriptionManager.deleteSubscriptionSource(source.id.toInt())
                    Toast.makeText(this@SubscriptionManagementActivity, "删除成功", Toast.LENGTH_SHORT).show()
                    loadSubscriptionSources()
                }
            },
            onVisibilityChange = { source, isVisible ->
                lifecycleScope.launch {
                    subscriptionManager.updateSubscriptionSourceVisibility(source.id.toInt(), isVisible)
                    loadSubscriptionSources()
                }
            }
        )

        subscriptionRecommendationAdapter = SubscriptionRecommendationAdapter(
            context = this,
            onSubscribeClick = { source ->
                // 直接添加订阅源，不显示对话框
                lifecycleScope.launch {
                    try {
                        val sourceId = subscriptionManager.addSubscriptionSource(source.name, source.type, source.url, source.color)
                        Log.d("SubscriptionMgmt", "直接添加订阅源返回ID: $sourceId")
                        if (sourceId > 0) {
                            Toast.makeText(this@SubscriptionManagementActivity, "成功添加: ${source.name}", Toast.LENGTH_SHORT).show()
                            loadSubscriptionSources()
                            
                            // 自动同步新添加的订阅源
                            val syncResult = subscriptionManager.syncSubscriptionSource(sourceId.toInt())
                            Log.d("SubscriptionMgmt", "同步订阅源返回结果: $syncResult")
                            
                            // 如果是每日单词类型，设置返回结果，通知MainActivity刷新每日单词
                            if (source.type == CalendarSourceType.DAILY_WORD) {
                                val resultIntent = Intent()
                                resultIntent.putExtra("refresh_daily_word", true)
                                setResult(RESULT_OK, resultIntent)
                                Toast.makeText(this@SubscriptionManagementActivity, "每日单词功能已启用，返回后将刷新单词", Toast.LENGTH_LONG).show()
                            }
                        } else {
                            // 检查是否是因为重复订阅导致的失败
                            val existingSources = subscriptionManager.getAllSubscriptionSources()
                            val duplicateSource = existingSources.find { it.type == source.type }
                            
                            if (duplicateSource != null) {
                                val typeName = when (source.type) {
                                    CalendarSourceType.HOLIDAYS -> "节假日"
                                    CalendarSourceType.TRAFFIC_RESTRICT -> "车辆限行"
                                    CalendarSourceType.SPORTS_EVENTS -> "体育赛事"
                                    CalendarSourceType.TEAM_CALENDAR -> "团队日历"
                                    CalendarSourceType.SCHOOL_SCHEDULE -> "教务系统"
                                    CalendarSourceType.CUSTOM_ICS -> "自定义ICS"
                                    CalendarSourceType.WEB_CALENDAR -> "网络日历"
                                    CalendarSourceType.DAILY_WORD -> "每日单词"
                                    else -> "自定义日历"
                                }
                                
                                // 如果是每日单词类型，并且已存在的订阅源不可见，则提示用户
                                if (source.type == CalendarSourceType.DAILY_WORD && !duplicateSource.isVisible) {
                                    Toast.makeText(this@SubscriptionManagementActivity, "已启用每日单词功能", Toast.LENGTH_SHORT).show()
                                    // 更新订阅源为可见状态
                                    subscriptionManager.updateSubscriptionSourceVisibility(duplicateSource.id.toInt(), true)
                                    loadSubscriptionSources()
                                    
                                    // 设置返回结果，通知MainActivity刷新每日单词
                                    val resultIntent = Intent()
                                    resultIntent.putExtra("refresh_daily_word", true)
                                    setResult(RESULT_OK, resultIntent)
                                } else {
                                    Toast.makeText(this@SubscriptionManagementActivity, "已存在相同类型的订阅源: ${duplicateSource.name} ($typeName)", Toast.LENGTH_LONG).show()
                                }
                            } else {
                                Toast.makeText(this@SubscriptionManagementActivity, "添加失败: sourceId <= 0", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("SubscriptionMgmt", "直接添加订阅源时出错", e)
                        Toast.makeText(this@SubscriptionManagementActivity, "添加失败: ${e.message}", Toast.LENGTH_SHORT).show()
                        e.printStackTrace()
                    }
                }
            }
        )

        mySubscriptionSourcesRecyclerView.adapter = subscriptionSourceAdapter
        recommendedSourcesRecyclerView.adapter = subscriptionRecommendationAdapter

        // 设置添加按钮点击事件
        addSubscriptionButton.setOnClickListener {
            showAddSubscriptionSourceDialog()
        }

        // 加载数据
        loadSubscriptionSources()
        loadRecommendedSources()
        
        // 启动自动同步
        subscriptionManager.startAutoSync()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_subscription_management, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                finish()
                true
            }
            R.id.action_sync_all -> {
                syncAllSubscriptionSources()
                true
            }
            R.id.action_import_calendar -> {
                showImportCalendarDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    /**
     * 加载订阅源
     */
    private fun loadSubscriptionSources() {
        lifecycleScope.launch {
            try {
                val sources = subscriptionManager.getAllSubscriptionSources()
                Log.d("SubscriptionMgmt", "已加载 ${sources.size} 个订阅源")
                // 转换为 subscription.CalendarSource 类型
                val convertedSources = sources.map {
                    CalendarSource(
                        id = it.id.toInt(),
                        name = it.name,
                        type = it.type,
                        url = it.url,
                        color = it.color,
                        isVisible = it.isVisible,
                        syncStatus = it.syncStatus,
                        lastSyncTime = it.lastSyncTime,
                        nextSyncTime = it.nextSyncTime,
                        syncInterval = it.syncInterval,
                        errorMessage = it.errorMessage,
                        eventCount = it.eventCount,
                        createdAt = it.createdAt,
                        updatedAt = it.updatedAt
                    )
                }
                subscriptionSourceAdapter.updateData(convertedSources)
                
                // 显示或隐藏空状态
                if (sources.isEmpty()) {
                    emptyStateLayout.visibility = View.VISIBLE
                    Log.d("SubscriptionMgmt", "显示空状态")
                } else {
                    emptyStateLayout.visibility = View.GONE
                    Log.d("SubscriptionMgmt", "隐藏空状态")
                }
            } catch (e: Exception) {
                Log.e("SubscriptionMgmt", "加载订阅源时出错", e)
                Toast.makeText(this@SubscriptionManagementActivity, "加载订阅源失败: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * 加载推荐订阅源
     */
    private fun loadRecommendedSources() {
        val recommendedSources = subscriptionManager.commonSubscriptionSources
        // 直接传递 DataCalendarSource 类型的列表
        subscriptionRecommendationAdapter.updateData(recommendedSources)
    }

    /**
     * 显示添加订阅源对话框
     */
    private fun showAddSubscriptionSourceDialog(
        name: String = "",
        type: CalendarSourceType = CalendarSourceType.HOLIDAYS,
        url: String = "",
        color: Int = ContextCompat.getColor(this, R.color.brand_blue)
    ) {
        val dialog = AddSubscriptionSourceDialogFragment.newInstance()
        dialog.setOnSubscriptionSourceAddedListener(object : AddSubscriptionSourceDialogFragment.OnSubscriptionSourceAddedListener {
            override fun onSubscriptionSourceAdded(name: String, type: CalendarSourceType, url: String, color: Int, syncInterval: Int) {
                Log.d("SubscriptionMgmt", "添加订阅源被调用，参数: 名称=$name, 类型=$type, URL=$url, 颜色=$color, 同步间隔=$syncInterval")
                lifecycleScope.launch {
                    try {
                        val sourceId = subscriptionManager.addSubscriptionSource(name, type, url, color)
                        Log.d("SubscriptionMgmt", "添加订阅源返回ID: $sourceId")
                        if (sourceId > 0) {
                            Toast.makeText(this@SubscriptionManagementActivity, "添加成功，ID: $sourceId", Toast.LENGTH_SHORT).show()
                            loadSubscriptionSources()
                            
                            // 自动同步新添加的订阅源
                            val syncResult = subscriptionManager.syncSubscriptionSource(sourceId.toInt())
                            Log.d("SubscriptionMgmt", "同步订阅源返回结果: $syncResult")
                        } else {
                            // 检查是否是因为重复订阅导致的失败
                            val existingSources = subscriptionManager.getAllSubscriptionSources()
                            val duplicateSource = existingSources.find { it.type == type }
                            
                            if (duplicateSource != null) {
                                val typeName = when (type) {
                                    CalendarSourceType.HOLIDAYS -> "节假日"
                                    CalendarSourceType.TRAFFIC_RESTRICT -> "车辆限行"
                                    CalendarSourceType.SPORTS_EVENTS -> "体育赛事"
                                    CalendarSourceType.TEAM_CALENDAR -> "团队日历"
                                    CalendarSourceType.SCHOOL_SCHEDULE -> "教务系统"
                                    CalendarSourceType.CUSTOM_ICS -> "自定义ICS"
                                    CalendarSourceType.WEB_CALENDAR -> "网络日历"
                                    CalendarSourceType.DAILY_WORD -> "每日单词"
                                    else -> "自定义日历"
                                }
                                Toast.makeText(this@SubscriptionManagementActivity, "已存在相同类型的订阅源: ${duplicateSource.name} ($typeName)", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(this@SubscriptionManagementActivity, "添加失败: sourceId <= 0", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("SubscriptionMgmt", "添加订阅源时出错", e)
                        Toast.makeText(this@SubscriptionManagementActivity, "添加失败: ${e.message}", Toast.LENGTH_SHORT).show()
                        e.printStackTrace()
                    }
                }
            }
        })
        
        // 总是设置预设值到对话框中，确保预定义订阅源信息能正确显示
        val args = Bundle()
        args.putString("name", name)
        args.putString("url", url)
        // 添加类型和颜色到参数中
        args.putSerializable("type", type)
        args.putInt("color", color)
        dialog.arguments = args
        
        dialog.show(supportFragmentManager, "AddSubscriptionSourceDialog")
    }

    /**
     * 显示导入日历对话框
     */
    private fun showImportCalendarDialog() {
        val dialog = ImportCalendarDialogFragment.newInstance()
        dialog.show(supportFragmentManager, "ImportCalendarDialog")
    }

    /**
     * 同步所有订阅源
     */
    private fun syncAllSubscriptionSources() {
        lifecycleScope.launch {
            val sources = subscriptionManager.getAllSubscriptionSources()
            if (sources.isEmpty()) {
                Toast.makeText(this@SubscriptionManagementActivity, "没有订阅源需要同步", Toast.LENGTH_SHORT).show()
                return@launch
            }
            
            Toast.makeText(this@SubscriptionManagementActivity, "开始同步所有订阅源", Toast.LENGTH_SHORT).show()
            
            var successCount = 0
            var failureCount = 0
            
            sources.forEach { source ->
                val success = subscriptionManager.syncSubscriptionSource(source.id.toInt())
                if (success) {
                    successCount++
                } else {
                    failureCount++
                }
            }
            
            loadSubscriptionSources()
            
            val message = "同步完成: 成功 $successCount 个, 失败 $failureCount 个"
            Toast.makeText(this@SubscriptionManagementActivity, message, Toast.LENGTH_LONG).show()
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // 停止自动同步
        subscriptionManager.stopAutoSync()
    }
}