package com.example.calendarapp.subscription

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Switch
import androidx.recyclerview.widget.RecyclerView
import com.example.calendarapp.R
import com.example.calendarapp.data.CalendarEventDao
import com.example.calendarapp.data.CalendarSourceDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

/**
 * 订阅源列表适配器
 */
class SubscriptionSourceAdapter(
    private val context: Context,
    private val calendarSourceDao: CalendarSourceDao,
    private val calendarEventDao: CalendarEventDao,
    private val onSyncClick: (CalendarSource) -> Unit,
    private val onDeleteClick: (CalendarSource) -> Unit,
    private val onVisibilityChange: (CalendarSource, Boolean) -> Unit
) : RecyclerView.Adapter<SubscriptionSourceAdapter.ViewHolder>() {

    private var subscriptionSources: List<CalendarSource> = listOf()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val colorIndicator: View = itemView.findViewById(R.id.colorIndicator)
        val sourceName: TextView = itemView.findViewById(R.id.sourceName)
        val sourceType: TextView = itemView.findViewById(R.id.sourceType)
        val sourceUrl: TextView = itemView.findViewById(R.id.sourceUrl)
        val syncStatusIcon: ImageView = itemView.findViewById(R.id.syncStatusIcon)
        val eventCount: TextView = itemView.findViewById(R.id.eventCount)
        val lastSyncTime: TextView = itemView.findViewById(R.id.lastSyncTime)
        val errorMessage: TextView = itemView.findViewById(R.id.errorMessage)
        val visibilitySwitch: Switch = itemView.findViewById(R.id.visibilitySwitch)
        val syncButton: ImageButton = itemView.findViewById(R.id.syncButton)
        val deleteButton: ImageButton = itemView.findViewById(R.id.deleteButton)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_subscription_source, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val source = subscriptionSources[position]
        
        // 设置颜色指示器
        holder.colorIndicator.setBackgroundColor(source.color)
        
        // 设置名称
        holder.sourceName.text = source.name
        
        // 设置类型
        holder.sourceType.text = when (source.type) {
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
        
        // 设置URL
        holder.sourceUrl.text = source.url
        
        // 设置同步状态图标
        when (source.syncStatus) {
            SyncStatus.SYNCING -> {
                holder.syncStatusIcon.setImageResource(R.drawable.ic_sync)
                // 可以添加旋转动画
            }
            SyncStatus.SUCCESS -> {
                holder.syncStatusIcon.setImageResource(R.drawable.ic_check_circle)
                holder.syncStatusIcon.setColorFilter(context.getColor(R.color.subscription_team))
            }
            SyncStatus.FAILED -> {
                holder.syncStatusIcon.setImageResource(R.drawable.ic_error)
                holder.syncStatusIcon.setColorFilter(context.getColor(R.color.error_red))
            }
            else -> {
                holder.syncStatusIcon.setImageResource(R.drawable.ic_sync)
                holder.syncStatusIcon.setColorFilter(context.getColor(R.color.text_secondary))
            }
        }
        
        // 设置事件数量
        holder.eventCount.text = "${source.eventCount}个事件"
        
        // 设置最后同步时间
        source.lastSyncTime?.let {
            holder.lastSyncTime.text = "最后同步: ${dateFormat.format(it)}"
        } ?: run {
            holder.lastSyncTime.text = "尚未同步"
        }
        
        // 设置错误信息
        source.errorMessage?.let {
            holder.errorMessage.text = "同步失败: $it"
            holder.errorMessage.visibility = View.VISIBLE
        } ?: run {
            holder.errorMessage.visibility = View.GONE
        }
        
        // 设置可见性开关
        holder.visibilitySwitch.isChecked = source.isVisible
        holder.visibilitySwitch.setOnCheckedChangeListener { _, isChecked ->
            onVisibilityChange(source, isChecked)
        }
        
        // 设置同步按钮点击事件
        holder.syncButton.setOnClickListener {
            onSyncClick(source)
        }
        
        // 设置删除按钮点击事件
        holder.deleteButton.setOnClickListener {
            onDeleteClick(source)
        }
    }

    override fun getItemCount(): Int = subscriptionSources.size

    /**
     * 更新数据
     */
    fun updateData(newSources: List<CalendarSource>) {
        subscriptionSources = newSources
        notifyDataSetChanged()
    }
}