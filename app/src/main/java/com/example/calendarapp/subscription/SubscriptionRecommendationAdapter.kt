package com.example.calendarapp.subscription

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.calendarapp.R
import com.example.calendarapp.data.CalendarSource as DataCalendarSource

/**
 * 订阅源推荐适配器
 */
class SubscriptionRecommendationAdapter(
    private val context: Context,
    private val onSubscribeClick: (DataCalendarSource) -> Unit
) : RecyclerView.Adapter<SubscriptionRecommendationAdapter.ViewHolder>() {

    private var recommendationSources: List<DataCalendarSource> = listOf()

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val colorIndicator: View = itemView.findViewById(R.id.colorIndicator)
        val sourceName: TextView = itemView.findViewById(R.id.sourceName)
        val sourceType: TextView = itemView.findViewById(R.id.sourceType)
        val sourceDescription: TextView = itemView.findViewById(R.id.sourceDescription)
        val subscribeButton: TextView = itemView.findViewById(R.id.subscribeButton)
        val previewUrl: TextView = itemView.findViewById(R.id.previewUrl)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_subscription_recommendation, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val source = recommendationSources[position]
        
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
        
        // 设置描述（根据类型设置默认描述）
        val description = when (source.type) {
            CalendarSourceType.HOLIDAYS -> "中国法定节假日和调休安排"
            CalendarSourceType.TRAFFIC_RESTRICT -> "北京市工作日机动车限行安排"
            CalendarSourceType.SPORTS_EVENTS -> "体育赛事安排"
            CalendarSourceType.TEAM_CALENDAR -> "团队共享日历"
            CalendarSourceType.SCHOOL_SCHEDULE -> "教务系统课表"
            CalendarSourceType.CUSTOM_ICS -> "自定义ICS日历"
            CalendarSourceType.WEB_CALENDAR -> "网络日历订阅"
            CalendarSourceType.DAILY_WORD -> "每日英语单词学习"
            else -> "自定义日历订阅"
        }
        holder.sourceDescription.text = description
        
        // 设置预览链接
        holder.previewUrl.text = "预览: ${source.url}"
        
        // 设置订阅按钮点击事件
        holder.subscribeButton.setOnClickListener {
            onSubscribeClick(source)
        }
    }

    override fun getItemCount(): Int = recommendationSources.size

    /**
     * 更新数据
     */
    fun updateData(newSources: List<DataCalendarSource>) {
        recommendationSources = newSources
        notifyDataSetChanged()
    }
}