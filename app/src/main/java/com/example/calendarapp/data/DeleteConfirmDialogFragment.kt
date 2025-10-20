package com.example.calendarapp.data

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.example.calendarapp.R
import com.example.calendarapp.Task

class DeleteConfirmDialogFragment : DialogFragment() {

    private var task: Task? = null
    private var onTaskDeleted: ((Task) -> Unit)? = null

    companion object {
        private const val ARG_TASK = "task"

        fun newInstance(task: Task, callback: (Task) -> Unit): DeleteConfirmDialogFragment {
            val fragment = DeleteConfirmDialogFragment()
            fragment.arguments = Bundle().apply { putSerializable(ARG_TASK, task) }
            fragment.onTaskDeleted = callback
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        task = arguments?.getSerializable(ARG_TASK) as? Task
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return activity?.let {
            val builder = AlertDialog.Builder(it)
            val inflater = requireActivity().layoutInflater
            val view = inflater.inflate(R.layout.dialog_delete_confirm, null)
            
            // 设置对话框标题
            builder.setTitle("确认删除")
            
            // 设置对话框消息
            val messageView = view.findViewById<TextView>(R.id.deleteMessage)
            messageView.text = "确定要删除任务 \"${task?.title}\" 吗？此操作不可撤销。"
            
            builder.setView(view)
                .setPositiveButton("删除") { _, _ ->
                    task?.let {
                        onTaskDeleted?.invoke(it)
                    }
                }
                .setNegativeButton("取消", null)
            
            builder.create()
        } ?: throw IllegalStateException("Activity cannot be null")
    }
}