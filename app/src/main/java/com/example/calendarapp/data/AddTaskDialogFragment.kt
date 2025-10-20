package com.example.calendarapp.data

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.DialogFragment
import com.example.calendarapp.R
import com.example.calendarapp.Task
import com.example.calendarapp.TaskType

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

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.dialog_add_task, container, false)

        val titleEditText = view.findViewById<EditText>(R.id.titleEditText)
        val descEditText = view.findViewById<EditText>(R.id.descEditText)
        val typeSpinner = view.findViewById<Spinner>(R.id.typeSpinner)
        val saveButton = view.findViewById<Button>(R.id.saveButton)
        val cancelButton = view.findViewById<Button>(R.id.cancelButton)

        // 初始化 Spinner：直接从 TaskType 枚举生成
        val types = TaskType.values().map { it.name }
        typeSpinner.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, types)

        saveButton.setOnClickListener {
            val title = titleEditText.text.toString().trim()
            if (title.isEmpty()) {
                Toast.makeText(requireContext(), "标题不能为空", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val description = descEditText.text.toString().trim()
            val selectedType = TaskType.valueOf(typeSpinner.selectedItem.toString())

            val newTask = Task(
                date = selectedDate,
                title = title,
                description = if (description.isEmpty()) null else description,
                type = selectedType
            )

            onTaskAdded?.invoke(newTask)  // 回调给 Activity 或 Fragment 处理
            dismiss() // 关闭 Dialog
        }

        cancelButton.setOnClickListener { dismiss() }

        return view
    }
}
