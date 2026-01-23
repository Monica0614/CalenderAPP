package com.example.calendarapp.subscription

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.example.calendarapp.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

// 使用简单的ViewModel而不是使用viewModels委托
class ImportCalendarViewModel : androidx.lifecycle.ViewModel() {
    
    private val _importResult = androidx.lifecycle.MutableLiveData<ImportResult>()
    val importResult: androidx.lifecycle.LiveData<ImportResult> = _importResult
    
    fun importCalendar(context: Context, fileUri: Uri) {
        _importResult.value = ImportResult.Loading
        
        // 使用协程进行导入操作
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            try {
                val database = com.example.calendarapp.data.DatabaseProvider.getDatabase(context)
                val calendarImporter = com.example.calendarapp.utils.CalendarImporter(
                    context = context,
                    calendarEventDao = database.calendarEventDao(),
                    calendarSourceDao = database.calendarSourceDao()
                )
                val result = calendarImporter.importCalendarEvents(fileUri)
                _importResult.value = ImportResult.Success(result.successCount, result.failureCount, result.errorMessages)
            } catch (e: Exception) {
                _importResult.value = ImportResult.Error(e.message ?: "未知错误")
            }
        }
    }
    
    sealed class ImportResult {
        object Loading : ImportResult()
        data class Success(val successCount: Int, val failureCount: Int, val errorMessages: List<String>) : ImportResult()
        data class Error(val message: String) : ImportResult()
    }
}

/**
 * 导入日历对话框片段
 */
class ImportCalendarDialogFragment : DialogFragment() {

    // 使用简单的视图引用而不是数据绑定
    private var rootView: View? = null
    private var viewModel: ImportCalendarViewModel? = null
    private var selectedFileUri: Uri? = null
    
    // 视图引用
    private var spinnerSourceType: android.widget.AutoCompleteTextView? = null
    private var buttonSelectFile: android.widget.Button? = null
    private var buttonImport: android.widget.Button? = null
    private var buttonCancel: android.widget.Button? = null
    private var editTextSourceName: android.widget.EditText? = null
    private var textViewSelectedFile: android.widget.TextView? = null
    
    companion object {
        private const val TAG = "ImportCalendarDialog"
        private const val REQUEST_CODE_PICK_FILE = 1001
        
        fun newInstance() = ImportCalendarDialogFragment()
    }
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        rootView = inflater.inflate(R.layout.dialog_import_calendar, container, false)
        
        // 初始化视图引用
        spinnerSourceType = rootView?.findViewById(R.id.spinnerSourceType)
        buttonSelectFile = rootView?.findViewById(R.id.buttonSelectFile)
        buttonImport = rootView?.findViewById(R.id.buttonImport)
        buttonCancel = rootView?.findViewById(R.id.buttonCancel)
        editTextSourceName = rootView?.findViewById(R.id.editTextSourceName)
        textViewSelectedFile = rootView?.findViewById(R.id.textViewSelectedFile)
        
        return rootView!!
    }
    
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        return dialog
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupUI()
        observeViewModel()
    }
    
    private fun setupUI() {
        // 创建ViewModel实例
        viewModel = ImportCalendarViewModel()
        
        // 隐藏日历源类型和名称输入字段，因为导入时使用固定的源
        spinnerSourceType?.visibility = View.GONE
        editTextSourceName?.visibility = View.GONE
        
        // 设置按钮点击事件
        buttonSelectFile?.setOnClickListener {
            openFilePicker()
        }
        
        buttonImport?.setOnClickListener {
            importCalendar()
        }
        
        buttonCancel?.setOnClickListener {
            dismiss()
        }
        
        // 初始状态下禁用导入按钮
        buttonImport?.isEnabled = false
    }
    
    private fun observeViewModel() {
        viewModel?.importResult?.observe(viewLifecycleOwner) { result ->
            when (result) {
                is ImportCalendarViewModel.ImportResult.Success -> {
                    val message = if (result.failureCount > 0) {
                        "成功导入 ${result.successCount} 个事件，失败 ${result.failureCount} 个事件"
                    } else {
                        "成功导入 ${result.successCount} 个事件"
                    }
                    
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                    
                    // 如果有错误，显示错误详情
                    if (result.errorMessages.isNotEmpty()) {
                        val errorMessage = result.errorMessages.joinToString("\n")
                        MaterialAlertDialogBuilder(requireContext())
                            .setTitle("导入详情")
                            .setMessage(message + "\n\n错误详情：\n" + errorMessage)
                            .setPositiveButton("确定") { dialog, _ ->
                                dialog.dismiss()
                            }
                            .show()
                    } else {
                        dismiss()
                    }
                }
                is ImportCalendarViewModel.ImportResult.Error -> {
                    Toast.makeText(
                        requireContext(),
                        "导入失败: ${result.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
                ImportCalendarViewModel.ImportResult.Loading -> {
                    // 显示加载状态
                    buttonImport?.isEnabled = false
                    buttonImport?.text = "导入中..."
                }
            }
        }
    }
    
    private fun openFilePicker() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "text/calendar"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        
        startActivityForResult(
            Intent.createChooser(intent, "选择日历文件 (.ics)"),
            REQUEST_CODE_PICK_FILE
        )
    }
    
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        
        if (requestCode == REQUEST_CODE_PICK_FILE && resultCode == android.app.Activity.RESULT_OK) {
            data?.data?.let { uri ->
                selectedFileUri = uri
                textViewSelectedFile?.text = getFileName(uri)
                buttonImport?.isEnabled = true
            }
        }
    }
    
    private fun getFileName(uri: Uri): String {
        var fileName = "未知文件"
        
        // 尝试从URI中获取文件名
        val cursor = requireContext().contentResolver.query(
            uri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )
        
        cursor?.use {
            if (it.moveToFirst()) {
                val displayNameIndex = it.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                if (displayNameIndex != -1) {
                    fileName = it.getString(displayNameIndex)
                }
            }
        }
        
        return fileName
    }
    
    private fun importCalendar() {
        val fileUri = selectedFileUri
        if (fileUri == null) {
            Toast.makeText(requireContext(), "请先选择文件", Toast.LENGTH_SHORT).show()
            return
        }
        
        // 调用ViewModel导入日历
        viewModel?.importCalendar(requireContext(), fileUri)
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        // 清理视图引用
        rootView = null
        spinnerSourceType = null
        buttonSelectFile = null
        buttonImport = null
        buttonCancel = null
        editTextSourceName = null
        textViewSelectedFile = null
    }
}