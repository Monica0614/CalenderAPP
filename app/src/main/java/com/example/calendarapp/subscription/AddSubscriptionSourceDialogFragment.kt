package com.example.calendarapp.subscription

import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.RadioButton
import android.widget.Spinner
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import com.example.calendarapp.R
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.*

/**
 * 添加订阅源对话框
 */
class AddSubscriptionSourceDialogFragment : DialogFragment() {

    private var listener: OnSubscriptionSourceAddedListener? = null

    interface OnSubscriptionSourceAddedListener {
        fun onSubscriptionSourceAdded(name: String, type: CalendarSourceType, url: String, color: Int, syncInterval: Int)
    }

    fun setOnSubscriptionSourceAddedListener(listener: OnSubscriptionSourceAddedListener) {
        this.listener = listener
    }

    // 预定义的订阅源列表
    private val predefinedSources = listOf(
        CalendarSource(
            id = -1, // 使用负ID表示这是推荐源，不是实际数据库中的源
            name = "中国法定节假日",
            type = CalendarSourceType.HOLIDAYS,
            url = "file:///android_asset/holidays_2025_2026.json",
            color = Color.RED,
            isVisible = true,
            syncStatus = SyncStatus.IDLE,
            lastSyncTime = Date(),
            syncInterval = 360
        ),
        CalendarSource(
            id = -2, // 使用负ID表示这是推荐源，不是实际数据库中的源
            name = "每日单词",
            type = CalendarSourceType.DAILY_WORD,
            url = "file:///android_asset/daily_words.json",
            color = Color.BLUE,
            isVisible = true,
            syncStatus = SyncStatus.IDLE,
            lastSyncTime = Date(),
            syncInterval = 360
        )
    )

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = AlertDialog.Builder(requireActivity())
        val inflater = requireActivity().layoutInflater
        val view = inflater.inflate(R.layout.dialog_add_subscription_source, null)

        // 初始化视图
        val nameEditText = view.findViewById<TextInputEditText>(R.id.nameEditText)
        val typeSpinner = view.findViewById<AutoCompleteTextView>(R.id.typeSpinner)
        val urlEditText = view.findViewById<TextInputEditText>(R.id.urlEditText)
        
        // 检查是否有预设参数
        var presetType: CalendarSourceType? = null
        var presetColor = Color.BLUE
        
        arguments?.let { args ->
            val name = args.getString("name", "")
            val url = args.getString("url", "")
            presetType = args.getSerializable("type") as? CalendarSourceType
            presetColor = args.getInt("color", Color.BLUE)
            
            // 设置预设值
            if (name.isNotEmpty()) {
                nameEditText.setText(name)
            }
            if (url.isNotEmpty()) {
                urlEditText.setText(url)
            }
        }
        
        // 预定义订阅源选择器
        val predefinedSourceSpinner = view.findViewById<Spinner>(R.id.predefinedSourceSpinner)
        
        // 颜色选择
        val colorRed = view.findViewById<RadioButton>(R.id.colorRed)
        val colorBlue = view.findViewById<RadioButton>(R.id.colorBlue)
        val colorGreen = view.findViewById<RadioButton>(R.id.colorGreen)
        val colorPurple = view.findViewById<RadioButton>(R.id.colorPurple)
        val colorOrange = view.findViewById<RadioButton>(R.id.colorOrange)
        
        // 同步间隔
        val syncIntervalSpinner = view.findViewById<Spinner>(R.id.syncIntervalSpinner)
        
        // 按钮
        val cancelButton = view.findViewById<Button>(R.id.cancelButton)
        val addButton = view.findViewById<Button>(R.id.addButton)

        // 设置预定义订阅源选择器
        val sourceNames = arrayOf("选择预定义订阅源") + predefinedSources.map { it.name }.toTypedArray()
        val sourceAdapter = ArrayAdapter<String>(requireContext(), android.R.layout.simple_spinner_item, sourceNames)
        sourceAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        predefinedSourceSpinner.adapter = sourceAdapter

        // 设置类型选择器
        val types = arrayOf("节假日", "车辆限行", "体育赛事", "团队日历", "教务系统", "自定义ICS", "网络日历", "每日单词")
        val typeAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, types)
        typeSpinner.setAdapter(typeAdapter)
        
        // 设置预设类型
        presetType?.let { type ->
            val typeText = when (type) {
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
            typeSpinner.setText(typeText, false)
        } ?: run {
            // 如果没有预设类型，检查是否有预定义订阅源被选中
            if (predefinedSourceSpinner.selectedItemPosition > 0) {
                // 如果有选中的预定义订阅源，使用其类型
                val selectedSource = predefinedSources[predefinedSourceSpinner.selectedItemPosition]
                val typeText = when (selectedSource.type) {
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
                typeSpinner.setText(typeText, false)
            } else {
                // 如果没有选中的预定义订阅源，使用默认的第一个类型
                typeSpinner.setText(types[0], false)
            }
        }

        // 设置同步间隔选择器
        val syncIntervals = arrayOf("30分钟", "1小时", "3小时", "6小时", "12小时", "24小时")
        val syncIntervalAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, syncIntervals)
        syncIntervalAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        syncIntervalSpinner.adapter = syncIntervalAdapter
        syncIntervalSpinner.setSelection(2) // 默认3小时

        // 设置默认颜色
        when (presetColor) {
            Color.RED -> colorRed.isChecked = true
            Color.BLUE -> colorBlue.isChecked = true
            Color.GREEN -> colorGreen.isChecked = true
            Color.parseColor("#9C27B0") -> colorPurple.isChecked = true
            Color.parseColor("#FF9800") -> colorOrange.isChecked = true
            else -> colorBlue.isChecked = true
        }

        // 预定义订阅源选择事件
        predefinedSourceSpinner.setOnItemSelectedListener(object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                // 如果选择了第一个选项（提示文本），则不执行任何操作
                if (position == 0) {
                    return
                }
                
                val selectedSource = predefinedSources[position - 1] // 减去1因为第一个选项是提示文本
                nameEditText.setText(selectedSource.name)
                
                // 根据类型设置正确的文本
                val typeText = when (selectedSource.type) {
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
                typeSpinner.setText(typeText, false)
                urlEditText.setText(selectedSource.url)
                
                // 设置对应的颜色
                when (selectedSource.color) {
                    Color.RED -> colorRed.isChecked = true
                    Color.BLUE -> colorBlue.isChecked = true
                    Color.GREEN -> colorGreen.isChecked = true
                    Color.parseColor("#9C27B0") -> colorPurple.isChecked = true
                    Color.parseColor("#FF9800") -> colorOrange.isChecked = true
                    else -> colorBlue.isChecked = true
                }
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {
                // 不做任何操作
            }
        })

        builder.setView(view)
            .setTitle("添加订阅源")
            .setNegativeButton(null, null)
            .setPositiveButton(null, null)

        val dialog = builder.create()

        // 设置取消按钮点击事件
        cancelButton.setOnClickListener {
            dialog.dismiss()
        }

        // 设置添加按钮点击事件
        addButton.setOnClickListener {
            val name = nameEditText.text.toString().trim()
            val typeText = typeSpinner.text.toString()
            val url = urlEditText.text.toString().trim()

            // 验证输入
            if (name.isEmpty()) {
                Toast.makeText(context, "请输入订阅源名称", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (url.isEmpty()) {
                Toast.makeText(context, "请输入订阅源URL", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 获取类型
            val type = when (typeText) {
                "节假日" -> CalendarSourceType.HOLIDAYS
                "车辆限行" -> CalendarSourceType.TRAFFIC_RESTRICT
                "体育赛事" -> CalendarSourceType.SPORTS_EVENTS
                "团队日历" -> CalendarSourceType.TEAM_CALENDAR
                "教务系统" -> CalendarSourceType.SCHOOL_SCHEDULE
                "自定义ICS" -> CalendarSourceType.CUSTOM_ICS
                "网络日历" -> CalendarSourceType.WEB_CALENDAR
                "每日单词" -> CalendarSourceType.DAILY_WORD
                else -> CalendarSourceType.CUSTOM_ICS
            }

            // 获取颜色
            val color = when {
                colorRed.isChecked -> Color.RED
                colorBlue.isChecked -> Color.BLUE
                colorGreen.isChecked -> Color.GREEN
                colorPurple.isChecked -> Color.parseColor("#9C27B0")
                colorOrange.isChecked -> Color.parseColor("#FF9800")
                else -> Color.BLUE
            }

            // 获取同步间隔
            val syncInterval = when (syncIntervalSpinner.selectedItemPosition) {
                0 -> 30
                1 -> 60
                2 -> 180
                3 -> 360
                4 -> 720
                5 -> 1440
                else -> 360
            }

            // 通知监听器
            listener?.onSubscriptionSourceAdded(name, type, url, color, syncInterval)
            
            dialog.dismiss()
        }

        return dialog
    }

    companion object {
        fun newInstance(): AddSubscriptionSourceDialogFragment {
            return AddSubscriptionSourceDialogFragment()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // 检查是否有预设参数
        arguments?.let { args ->
            val name = args.getString("name", "")
            val url = args.getString("url", "")
            val type = args.getSerializable("type") as? CalendarSourceType
            val color = args.getInt("color", Color.BLUE)
            
            // 保存预设值，在onCreateDialog中使用
            if (name.isNotEmpty() || url.isNotEmpty()) {
                // 这些值将在onCreateDialog中使用
            }
        }
    }
}