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

class EditTaskDialogFragment : DialogFragment() {

    private var task: Task? = null
    private var onTaskEdited: ((Task) -> Unit)? = null

    companion object {
        private const val ARG_TASK = "task"

        fun newInstance(task: Task, callback: (Task) -> Unit): EditTaskDialogFragment {
            val fragment = EditTaskDialogFragment()
            fragment.arguments = Bundle().apply { putSerializable(ARG_TASK, task) }
            fragment.onTaskEdited = callback
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        task = arguments?.getSerializable(ARG_TASK) as? Task
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.setTitle("编辑任务")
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

        // 填充现有任务数据
        task?.let { task ->
            titleEditText.setText(task.title)
            task.description?.let { desc ->
                descEditText.setText(desc)
            }

            val typeText = when (task.type) {
                TaskType.WORK -> "工作"
                TaskType.STUDY -> "学习"
                TaskType.LIFE -> "生活"
                TaskType.ENTERTAIN -> "娱乐"
            }
            typeSpinner.setText(typeText, false)

            val priorityText = when (task.priority) {
                TaskPriority.HIGH -> "高"
                TaskPriority.MEDIUM -> "中"
                TaskPriority.LOW -> "低"
            }
            prioritySpinner.setText(priorityText, false)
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

            task?.let {
                val editedTask = it.copy(
                    title = title,
                    description = if (description.isEmpty()) null else description,
                    type = selectedType,
                    priority = selectedPriority
                )

                onTaskEdited?.invoke(editedTask)  // 回调给 Activity 或 Fragment 处理
                dismiss() // 关闭 Dialog
            }
        }

        cancelButton.setOnClickListener { dismiss() }

        return view
    }
}