package com.poxiao.app.ui.workflow

import android.content.Context
import android.content.SharedPreferences
import com.poxiao.app.data.AssistantSessionStore
import com.poxiao.app.ui.components.charts.ParsedAction
import com.poxiao.app.ui.executeAssistantAction
import org.json.JSONObject

/**
 * 工作流动作桥接层：将 CanonicalAction 安全映射回现有执行器可理解的动作形式。
 *
 * 设计意图：
 * - 工作流步骤执行必须复用现有 executeAssistantAction 链路
 * - 不允许再造第二套执行器
 * - CanonicalAction -> ParsedAction 的逆向映射
 */
object WorkflowActionBridge {

    /**
     * 将 CanonicalAction 转换为 ParsedAction，复用现有执行链。
     */
    fun canonicalToParsed(action: CanonicalAction): ParsedAction? {
        return when (action) {
            is CanonicalAction.Remember -> ParsedAction(
                type = "remember",
                rawJson = """{"fact":"${action.fact}"}""",
                payload = JSONObject().apply { put("fact", action.fact) },
            )
            is CanonicalAction.CreateTodo -> ParsedAction(
                type = "create_todo",
                rawJson = """{"title":"${action.title}","priority":"${action.priority}"}""",
                payload = JSONObject().apply {
                    put("title", action.title)
                    put("priority", action.priority)
                    action.course?.let { put("course", it) }
                },
            )
            is CanonicalAction.StartFocus -> ParsedAction(
                type = "start_focus",
                rawJson = """{"duration":${action.duration},"task":"${action.task}"}""",
                payload = JSONObject().apply {
                    put("duration", action.duration)
                    put("task", action.task)
                    action.course?.let { put("course", it) }
                },
            )
            is CanonicalAction.GenerateDocument -> ParsedAction(
                type = "generate_document",
                rawJson = """{"title":"${action.title}","type":"${action.type}","content":"${action.content.replace("\"", "\\\"")}"}""",
                payload = JSONObject().apply {
                    put("title", action.title)
                    put("type", action.type)
                    put("content", action.content)
                },
            )
            is CanonicalAction.MapNavigation -> ParsedAction(
                type = "map_navigation",
                rawJson = """{"destination":"${action.destination}"}""",
                payload = JSONObject().apply {
                    put("destination", action.destination)
                    put("buildingId", action.destination)
                },
            )
            is CanonicalAction.OrderFood -> {
                val itemsArray = org.json.JSONArray()
                action.items.forEach { itemsArray.put(it) }
                ParsedAction(
                    type = "order_food",
                    rawJson = """{"restaurant":"${action.restaurant ?: ""}"}""",
                    payload = JSONObject().apply {
                        action.restaurant?.let { put("restaurant", it) }
                        put("items", itemsArray)
                    },
                )
            }
            is CanonicalAction.Unknown -> null
        }
    }

    /**
     * 执行一个 CanonicalAction，复用现有 executeAssistantAction 链路。
     *
     * @return true 如果执行成功，false 如果是 Unknown 动作或执行失败
     */
    fun executeCanonicalAction(
        action: CanonicalAction,
        context: Context,
        todoPrefs: SharedPreferences,
        focusPrefs: SharedPreferences,
        assistantStore: AssistantSessionStore,
        onOpenMap: () -> Unit,
        onOpenPomodoro: () -> Unit,
        onShowOrderFoodDialog: () -> Unit,
        onPromptChange: (String) -> Unit,
    ): Boolean {
        val parsed = canonicalToParsed(action) ?: return false
        return try {
            executeAssistantAction(
                action = parsed,
                context = context,
                todoPrefs = todoPrefs,
                focusPrefs = focusPrefs,
                assistantStore = assistantStore,
                onOpenMap = onOpenMap,
                onOpenPomodoro = onOpenPomodoro,
                onShowOrderFoodDialog = onShowOrderFoodDialog,
                onPromptChange = onPromptChange,
            )
            true
        } catch (_: Exception) {
            false
        }
    }
}
