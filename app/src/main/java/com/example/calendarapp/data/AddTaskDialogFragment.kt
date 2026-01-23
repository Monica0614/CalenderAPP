package com.example.calendarapp.data

import android.app.Dialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.DialogFragment
import com.example.calendarapp.R
import com.example.calendarapp.Task
import com.example.calendarapp.TaskType
import com.example.calendarapp.TaskPriority
import com.example.calendarapp.reminder.TaskReminderManager
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import android.widget.ArrayAdapter
import java.util.*

class AddTaskDialogFragment : DialogFragment() {

    private var selectedDate: String = ""
    private var onTaskAdded: ((Task) -> Unit)? = null

    companion object {
        fun newInstance(date: String, callback: (Task) -> Unit): AddTaskDialogFragment {
            val fragment = AddTaskDialogFragment()
            fragment.arguments = Bundle().apply { putString("date", date) }
            fragment.onTaskAdded = callback
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedDate = arguments?.getString("date") ?: ""
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.setTitle("添加新任务")
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.dialog_add_task, container, false)

        val titleEditText = view.findViewById<TextInputEditText>(R.id.titleEditText)
        val descEditText = view.findViewById<TextInputEditText>(R.id.descEditText)
        val typeSpinner = view.findViewById<AutoCompleteTextView>(R.id.typeSpinner)
        val prioritySpinner = view.findViewById<AutoCompleteTextView>(R.id.prioritySpinner)
        val startTimeButton = view.findViewById<Button>(R.id.startTimeButton)
        val saveButton = view.findViewById<Button>(R.id.saveButton)
        val cancelButton = view.findViewById<Button>(R.id.cancelButton)
        
        // 提醒相关控件
        val reminderSwitch = view.findViewById<Switch>(R.id.reminderSwitch)
        val reminderOptionsLayout = view.findViewById<LinearLayout>(R.id.reminderOptionsLayout)
        val reminderTimeSpinner = view.findViewById<AutoCompleteTextView>(R.id.reminderTimeSpinner)
        val customReminderLayout = view.findViewById<LinearLayout>(R.id.customReminderLayout)
        val customReminderTimeButton = view.findViewById<Button>(R.id.customReminderTimeButton)
        
        // 任务时间相关变量
        var startTime = "09:00"  // 默认开始时间
        
        // 提醒相关变量
        var hasReminder = false
        var reminderMinutes = 0
        var customReminderTime: String? = null

        // 初始化任务类型下拉菜单
        val taskTypes = TaskType.values().map {
            when (it) {
                TaskType.WORK -> "工作"
                TaskType.STUDY -> "学习"
                TaskType.LIFE -> "生活"
                TaskType.ENTERTAIN -> "娱乐"
            }
        }
        val typeAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, taskTypes)
        typeSpinner.setAdapter(typeAdapter)
        if (taskTypes.isNotEmpty()) {
            typeSpinner.setText(taskTypes[0], false)
        }

        // 初始化优先级下拉菜单
        val priorities = TaskPriority.values().map {
            when (it) {
                TaskPriority.HIGH -> "高"
                TaskPriority.MEDIUM -> "中"
                TaskPriority.LOW -> "低"
            }
        }
        val priorityAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, priorities)
        prioritySpinner.setAdapter(priorityAdapter)
        if (priorities.isNotEmpty()) {
            prioritySpinner.setText(priorities[1], false) // 默认选中"中"
        }
        
        // 初始化提醒时间下拉菜单
        val reminderOptions = TaskReminderManager.REMINDER_OPTIONS.keys.toList()
        val reminderAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, reminderOptions)
        reminderTimeSpinner.setAdapter(reminderAdapter)
        if (reminderOptions.isNotEmpty()) {
            reminderTimeSpinner.setText(reminderOptions[0], false) // 默认选中"不提醒"
        }
        
        // 提醒开关监听
        reminderSwitch.setOnCheckedChangeListener { _, isChecked ->
            hasReminder = isChecked
            reminderOptionsLayout.visibility = if (isChecked) View.VISIBLE else View.GONE
        }
        
        // 提醒时间选择监听
        reminderTimeSpinner.setOnItemClickListener { _, _, position, _ ->
            val selectedOption = reminderOptions[position]
            reminderMinutes = TaskReminderManager.REMINDER_OPTIONS[selectedOption] ?: 0
            
            // 如果选择了"自定义时间"，显示自定义时间选择按钮
            if (selectedOption == "自定义时间") {
                customReminderLayout.visibility = View.VISIBLE
            } else {
                customReminderLayout.visibility = View.GONE
                customReminderTime = null
            }
        }
        
        // 任务开始时间按钮点击监听
        startTimeButton.setOnClickListener {
            // 禁用按钮音效
            startTimeButton.isSoundEffectsEnabled = false
            
            val calendar = Calendar.getInstance()
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            val minute = calendar.get(Calendar.MINUTE)
            
            TimePickerDialog(
                requireContext(),
                { _, selectedHour, selectedMinute ->
                    startTime = String.format("%02d:%02d", selectedHour, selectedMinute)
                    startTimeButton.text = startTime
                },
                hour,
                minute,
                true
            ).show()
        }
        
        // 自定义提醒时间按钮点击监听
        customReminderTimeButton.setOnClickListener {
            // 禁用按钮音效
            customReminderTimeButton.isSoundEffectsEnabled = false
            
            val calendar = Calendar.getInstance()
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            val minute = calendar.get(Calendar.MINUTE)
            
            TimePickerDialog(
                requireContext(),
                { _, selectedHour, selectedMinute ->
                    customReminderTime = String.format("%02d:%02d", selectedHour, selectedMinute)
                    customReminderTimeButton.text = customReminderTime
                },
                hour,
                minute,
                true
            ).show()
        }

        saveButton.setOnClickListener {
            // 禁用按钮音效
            saveButton.isSoundEffectsEnabled = false
            
            val title = titleEditText.text.toString().trim()
            if (title.isEmpty()) {
                Toast.makeText(requireContext(), "标题不能为空", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val description = descEditText.text.toString().trim()
            val selectedTypeText = typeSpinner.text.toString()
            val selectedPriorityText = prioritySpinner.text.toString()

            // 将显示文本转换为枚举值
            val selectedType = when (selectedTypeText) {
                "工作" -> TaskType.WORK
                "学习" -> TaskType.STUDY
                "生活" -> TaskType.LIFE
                "娱乐" -> TaskType.ENTERTAIN
                else -> TaskType.LIFE
            }

            val selectedPriority = when (selectedPriorityText) {
                "高" -> TaskPriority.HIGH
                "中" -> TaskPriority.MEDIUM
                "低" -> TaskPriority.LOW
                else -> TaskPriority.MEDIUM
            }

            val newTask = Task(
                date = selectedDate,
                title = title,
                description = if (description.isEmpty()) null else description,
                type = selectedType,
                priority = selectedPriority,
                startTime = startTime,
                hasReminder = hasReminder,
                reminderMinutes = if (hasReminder) reminderMinutes else 0,
                reminderTime = customReminderTime
            )

            android.util.Log.d("AddTaskDialogFragment", "创建新任务: 标题=$title, 有提醒=$hasReminder, 提前分钟数=$reminderMinutes, 自定义时间=$customReminderTime")
            onTaskAdded?.invoke(newTask)  // 回调给 Activity 或 Fragment 处理
            // 使用 postDelayed 确保 dismiss 在回调执行后调用
            view.postDelayed({
                try {
                    dismiss()
                } catch (e: Exception) {
                    android.util.Log.e("AddTaskDialogFragment", "关闭对话框时出错", e)
                }
            }, 100)
        }

        cancelButton.setOnClickListener {
            // 禁用按钮音效
            cancelButton.isSoundEffectsEnabled = false
            dismiss()
        }

        return view
    }
}
