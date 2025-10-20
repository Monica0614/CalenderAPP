package com.example.calendarapp

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TaskBottomSheet : BottomSheetDialogFragment() {

    private lateinit var adapter: TaskAdapter
    private val tasks: MutableList<Task> = mutableListOf()
    private var date: String = ""

    // 回调接口：Activity 处理数据库插入并刷新日历
    var onTaskAdded: ((Task) -> Unit)? = null

    companion object {
        private const val ARG_DATE = "date"

        fun newInstance(date: String): TaskBottomSheet {
            val fragment = TaskBottomSheet()
            fragment.arguments = Bundle().apply { putString(ARG_DATE, date) }
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        date = arguments?.getString(ARG_DATE) ?: ""
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = BottomSheetDialog(requireContext())
        val view = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_tasks, null)
        dialog.setContentView(view)

        // 顶部显示日期
        val dateText: TextView = view.findViewById(R.id.dateText)
        dateText.text = date

        // RecyclerView 显示任务
        val recyclerView: RecyclerView = view.findViewById(R.id.taskRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(context)
        adapter = TaskAdapter()  // 无参构造
        recyclerView.adapter = adapter
        adapter.updateData(tasks) // 初始化显示列表

        // 点击添加任务按钮
        val addButton: Button = view.findViewById(R.id.addTaskButton)
        addButton.setOnClickListener {
            showAddTaskDialog()
        }

        return dialog
    }

    private fun showAddTaskDialog() {
        val inflater = LayoutInflater.from(context)
        val inputView = inflater.inflate(R.layout.dialog_add_task, null)
        val titleEdit = inputView.findViewById<EditText>(R.id.titleEditText)
        val descEdit = inputView.findViewById<EditText>(R.id.descEditText)
        val typeSpinner = inputView.findViewById<Spinner>(R.id.typeSpinner)

        // 设置 Spinner 选项
        val types = TaskType.values().map { it.name }
        val spinnerAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, types)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        typeSpinner.adapter = spinnerAdapter

        AlertDialog.Builder(requireContext())
            .setTitle("添加事务")
            .setView(inputView)
            .setPositiveButton("保存") { _, _ ->
                val title = titleEdit.text.toString()
                if (title.isNotEmpty()) {
                    val desc = descEdit.text.toString()
                    val type = TaskType.valueOf(typeSpinner.selectedItem.toString())
                    val newTask = Task(
                        title = title,
                        description = desc,
                        type = type,
                        date = date
                    )
                    // 先更新本地列表显示
                    tasks.add(newTask)
                    adapter.updateData(tasks)
                    // 回调给 Activity 插入数据库并刷新日历
                    onTaskAdded?.invoke(newTask)
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
