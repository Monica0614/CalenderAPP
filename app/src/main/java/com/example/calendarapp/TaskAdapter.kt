package com.example.calendarapp

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.checkbox.MaterialCheckBox

class TaskAdapter : RecyclerView.Adapter<TaskAdapter.TaskViewHolder>() {

    // 数据源初始化为空列表
    private var taskList: List<Task> = emptyList()
    private var onTaskCheckedChangeListener: ((Task, Boolean) -> Unit)? = null
    private var onTaskEditClickListener: ((Task) -> Unit)? = null
    private var onTaskDeleteClickListener: ((Task) -> Unit)? = null

    fun setOnTaskCheckedChangeListener(listener: (Task, Boolean) -> Unit) {
        onTaskCheckedChangeListener = listener
    }

    fun setOnTaskEditClickListener(listener: (Task) -> Unit) {
        onTaskEditClickListener = listener
    }

    fun setOnTaskDeleteClickListener(listener: (Task) -> Unit) {
        onTaskDeleteClickListener = listener
    }

    class TaskViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val titleView: TextView = itemView.findViewById(R.id.taskTitle)
        val descView: TextView = itemView.findViewById(R.id.taskDesc)
        val checkBox: MaterialCheckBox = itemView.findViewById(R.id.taskCheckBox)
        val typeIndicator: View = itemView.findViewById(R.id.typeIndicator)
        val typeLabel: TextView = itemView.findViewById(R.id.taskTypeLabel)
        val priorityLabel: TextView = itemView.findViewById(R.id.taskPriorityLabel)
        val editButton: ImageButton = itemView.findViewById(R.id.editTaskButton)
        val deleteButton: ImageButton = itemView.findViewById(R.id.deleteTaskButton)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_task, parent, false)
        return TaskViewHolder(view)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        val task = taskList[position]
        val context = holder.itemView.context
        
        holder.titleView.text = task.title
        
        // 设置描述文本，仅在存在描述时显示
        if (task.description.isNullOrEmpty()) {
            holder.descView.visibility = View.GONE
        } else {
            holder.descView.visibility = View.VISIBLE
            holder.descView.text = task.description
        }
        
        holder.checkBox.isChecked = task.isDone

        // 根据任务完成状态设置文本样式
        if (task.isDone) {
            holder.titleView.setTextColor(ContextCompat.getColor(context, R.color.text_disabled))
            holder.titleView.paintFlags = holder.titleView.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
            if (holder.descView.visibility == View.VISIBLE) {
                holder.descView.setTextColor(ContextCompat.getColor(context, R.color.text_disabled))
                holder.descView.paintFlags = holder.descView.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
            }
        } else {
            holder.titleView.setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            holder.titleView.paintFlags = holder.titleView.paintFlags and android.graphics.Paint.STRIKE_THRU_TEXT_FLAG.inv()
            if (holder.descView.visibility == View.VISIBLE) {
                holder.descView.setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                holder.descView.paintFlags = holder.descView.paintFlags and android.graphics.Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
        }

        // 根据类型设置指示器颜色和标签
        val (typeColorRes, typeText) = when (task.type) {
            TaskType.WORK -> Pair(R.color.task_work, "工作")       // 商业蓝
            TaskType.STUDY -> Pair(R.color.task_study, "学习")    // 青色
            TaskType.LIFE -> Pair(R.color.task_life, "生活")     // 绿色
            TaskType.ENTERTAIN -> Pair(R.color.task_entertain, "娱乐") // 橙色
        }
        holder.typeIndicator.setBackgroundColor(ContextCompat.getColor(context, typeColorRes))
        holder.typeLabel.text = typeText
        holder.typeLabel.setBackgroundColor(ContextCompat.getColor(context, typeColorRes))

        // 根据优先级设置标签
        val (priorityColorRes, priorityText) = when (task.priority) {
            TaskPriority.HIGH -> Pair(R.color.priority_high, "高")    // 红色
            TaskPriority.MEDIUM -> Pair(R.color.priority_medium, "中") // 黄色
            TaskPriority.LOW -> Pair(R.color.priority_low, "低")    // 绿色
        }
        holder.priorityLabel.text = priorityText
        holder.priorityLabel.setBackgroundColor(ContextCompat.getColor(context, priorityColorRes))

        holder.checkBox.setOnClickListener {
            val isChecked = !task.isDone
            task.isDone = isChecked
            onTaskCheckedChangeListener?.invoke(task, isChecked)
            // 刷新当前项以更新UI状态
            notifyItemChanged(position)
        }

        // 设置编辑按钮点击事件
        holder.editButton.setOnClickListener {
            // 添加点击动画效果
            val animation = AnimationUtils.loadAnimation(holder.itemView.context, R.anim.task_item_click_animation)
            holder.editButton.startAnimation(animation)
            
            onTaskEditClickListener?.invoke(task)
        }

        // 设置删除按钮点击事件
        holder.deleteButton.setOnClickListener {
            // 添加点击动画效果
            val animation = AnimationUtils.loadAnimation(holder.itemView.context, R.anim.task_item_click_animation)
            holder.deleteButton.startAnimation(animation)
            
            onTaskDeleteClickListener?.invoke(task)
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
