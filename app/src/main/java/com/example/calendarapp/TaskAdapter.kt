package com.example.calendarapp

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class TaskAdapter : RecyclerView.Adapter<TaskAdapter.TaskViewHolder>() {

    // 数据源初始化为空列表
    private var taskList: List<Task> = emptyList()
    private var onTaskCheckedChangeListener: ((Task, Boolean) -> Unit)? = null

    fun setOnTaskCheckedChangeListener(listener: (Task, Boolean) -> Unit) {
        onTaskCheckedChangeListener = listener
    }

    class TaskViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val titleView: TextView = itemView.findViewById(R.id.taskTitle)
        val descView: TextView = itemView.findViewById(R.id.taskDesc)
        val checkBox: CheckBox = itemView.findViewById(R.id.taskCheckBox)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_task, parent, false)
        return TaskViewHolder(view)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        val task = taskList[position]
        holder.titleView.text = task.title
        holder.descView.text = task.description ?: ""
        holder.checkBox.isChecked = task.isDone

        // 根据类型设置背景色
        val color = when (task.type) {
            TaskType.WORK -> Color.parseColor("#FF6B6B")       // 柔和红
            TaskType.STUDY -> Color.parseColor("#4D96FF")      // 明亮蓝
            TaskType.LIFE -> Color.parseColor("#4CAF50")       // 柔和绿
            TaskType.ENTERTAIN -> Color.parseColor("#FFB74D")  // 橙色
        }

        holder.itemView.setBackgroundColor(color)

        holder.checkBox.setOnCheckedChangeListener { _, isChecked ->
            task.isDone = isChecked
            onTaskCheckedChangeListener?.invoke(task, isChecked)
        }
    }

    override fun getItemCount(): Int = taskList.size

    /**
     * 更新任务列表数据
     * 这个方法从 Room 查询结果传入数据
     */
    fun updateData(newTasks: List<Task>) {
        taskList = newTasks
        notifyDataSetChanged()
    }
}
