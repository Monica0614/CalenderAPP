package com.example.calendarapp.data

import android.app.Dialog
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
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import android.widget.ArrayAdapter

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
        val saveButton = view.findViewById<Button>(R.id.saveButton)
        val cancelButton = view.findViewById<Button>(R.id.cancelButton)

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

        saveButton.setOnClickListener {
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
                priority = selectedPriority
            )

            onTaskAdded?.invoke(newTask)  // 回调给 Activity 或 Fragment 处理
            dismiss() // 关闭 Dialog
        }

        cancelButton.setOnClickListener { dismiss() }

        return view
    }
}
