package com.poxiao.app.ui

import android.content.Context
import android.content.SharedPreferences
import com.poxiao.app.data.AssistantSessionStore
import com.poxiao.app.review.ReviewItem
import com.poxiao.app.security.SecurePrefs
import com.poxiao.app.todo.TodoPriority
import com.poxiao.app.todo.TodoQuadrant
import com.poxiao.app.todo.TodoTask

/**
 * Assistant Action 执行器：负责将解析出的 ParsedAction 路由到具体副作用。
 *
 * 设计意图：
 * - 将 HomeScreen 中 50+ 行的 handleAssistantAction lambda 下沉为独立可测试函数
 * - Action 名称、payload 结构、行为语义完全不变
 * - 为后续 Assistant Action 协议化预留边界
 */
internal fun executeAssistantAction(
    action: com.poxiao.app.ui.components.charts.ParsedAction,
    context: Context,
    todoPrefs: SharedPreferences,
    focusPrefs: SharedPreferences,
    assistantStore: AssistantSessionStore,
    onOpenMap: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onShowOrderFoodDialog: () -> Unit,
    onPromptChange: (String) -> Unit,
) {
    when (action.type) {
        "map_navigation" -> {
            val buildingId = action.payload.optString("buildingId", "")
            if (buildingId.isNotBlank()) {
                onOpenMap()
            }
        }
        "create_todo" -> {
            val title = action.payload.optString("title", "未命名任务")
            val priority = action.payload.optString("priority", "Medium")
            val newTasks = loadTodoTasks(todoPrefs).toMutableList()
            newTasks.add(0, TodoTask(
                id = "todo-${System.currentTimeMillis()}",
                title = title,
                note = "由智能体助手添加",
                priority = when(priority) {
                    "High" -> TodoPriority.High
                    "Medium" -> TodoPriority.Medium
                    else -> TodoPriority.Low
                },
                quadrant = TodoQuadrant.ImportantNotUrgent,
                dueText = "尽快完成",
                listName = "收集箱"
            ))
            saveTodoTasks(todoPrefs, newTasks)
            publishTodoCreated(title, priority)
            val activity = context as? android.app.Activity
            activity?.runOnUiThread {
                android.widget.Toast.makeText(context, "已添加待办：$title", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
        "start_focus" -> {
            val title = action.payload.optString("task", action.payload.optString("title", "专注任务"))
            if (title.isNotBlank()) {
                SecurePrefs.putString(focusPrefs, "bound_task_title_secure", title)
            }
            val duration = action.payload.optInt("duration", 25)
            publishFocusStarted(duration, title)
            onOpenPomodoro()
        }
        "generate_document" -> {
            val docTitle = action.payload.optString("title", "未命名文档")
            val docType = action.payload.optString("type", "Word/PPT")
            val docContent = action.payload.optString("content", "").ifBlank { "暂无内容，请在提示词中附带详细内容" }
            val activity = context as? android.app.Activity
            activity?.runOnUiThread {
                android.widget.Toast.makeText(context, "正在生成 $docType: $docTitle", android.widget.Toast.LENGTH_SHORT).show()
                try {
                    val exportDir = java.io.File(context.cacheDir, "exports")
                    val isPptx = docType.contains("PPT", ignoreCase = true) || docType.contains("ppt", ignoreCase = true)
                    val outputFile = if (isPptx) {
                        com.poxiao.app.ui.document.NativeDocumentGenerator.generatePptx(docTitle, docContent, exportDir)
                    } else {
                        com.poxiao.app.ui.document.NativeDocumentGenerator.generateDocx(docTitle, docContent, exportDir)
                    }
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        outputFile
                    )
                    val mimeType = if (isPptx) {
                        "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                    } else {
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    }
                    val viewIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, mimeType)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    publishDocumentGenerated(docTitle, docType, outputFile.absolutePath)
                    context.startActivity(android.content.Intent.createChooser(viewIntent, "打开文档"))
                } catch (e: Exception) {
                    android.widget.Toast.makeText(context, "生成失败: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        "remember" -> {
            val fact = action.payload.optString("fact", "")
            if (fact.isNotBlank()) {
                assistantStore.addCoreMemory(fact)
                publishMemorySaved(fact)
                val activity = context as? android.app.Activity
                activity?.runOnUiThread {
                    android.widget.Toast.makeText(context, "已为你记住：$fact", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        "forget" -> {
            val fact = action.payload.optString("fact", "")
            if (fact.isNotBlank()) {
                assistantStore.removeCoreMemory(fact)
                val activity = context as? android.app.Activity
                activity?.runOnUiThread {
                    android.widget.Toast.makeText(context, "已遗忘：$fact", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        "order_food" -> {
            onShowOrderFoodDialog()
            // 工作流中心场景下 dialog 可能无法弹出，提供 toast 兜底反馈
            val activity = context as? android.app.Activity
            activity?.runOnUiThread {
                android.widget.Toast.makeText(context, "已触发点餐动作", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
}
