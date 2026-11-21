package com.poxiao.app.ui.workflow

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import com.poxiao.app.data.AssistantSessionStore
import com.poxiao.app.data.AssistantProviderType
import org.json.JSONArray
import org.json.JSONObject

/**
 * 工作流执行存储：管理当前活跃工作流和历史记录。
 *
 * 设计意图：
 * - 首期内存态管理活跃工作流
 * - SharedPreferences 持久化历史记录
 * - 不引入 Room / 数据库，与现有存储风格一致
 */
class WorkflowExecutionStore(context: Context) {

    private val prefs = context.getSharedPreferences("workflow_executions", Context.MODE_PRIVATE)

    /** 当前活跃的工作流列表（内存态） */
    private val _activeWorkflows = mutableStateListOf<WorkflowExecution>()
    val activeWorkflows: List<WorkflowExecution> get() = _activeWorkflows

    /** 历史工作流列表（内存态，启动时从 prefs 加载） */
    private val _historyWorkflows = mutableStateListOf<WorkflowExecution>()
    val historyWorkflows: List<WorkflowExecution> get() = _historyWorkflows

    init {
        _historyWorkflows.addAll(loadHistory())
    }

    fun startWorkflow(execution: WorkflowExecution) {
        // 自动将第一个步骤设为 Running
        val updatedSteps = execution.steps.mapIndexed { index, step ->
            if (index == 0) step.copy(status = WorkflowStatus.Running) else step
        }
        val started = execution.copy(
            steps = updatedSteps,
            status = WorkflowStatus.Running,
            updatedAt = System.currentTimeMillis(),
        )
        _activeWorkflows.add(started)
    }

    /**
     * 启动工作流并自动执行第一步。
     *
     * 设计意图：
     * - 让工作流一创建就接住用户，而不是让用户手动点"继续"
     * - 只自动执行第一步，后续步骤仍保留人工 Continue
     * - 第一步执行失败时工作流仍正常创建，用户可在工作流中心重试
     */
    fun startWorkflowAndExecuteFirstStep(
        execution: WorkflowExecution,
        context: Context,
        todoPrefs: SharedPreferences,
        focusPrefs: SharedPreferences,
        assistantStore: AssistantSessionStore,
        onOpenMap: () -> Unit,
        onOpenPomodoro: () -> Unit,
        onShowOrderFoodDialog: () -> Unit,
        onPromptChange: (String) -> Unit,
    ) {
        // 1. 启动工作流（第一步已标记为 Running）
        startWorkflow(execution)

        // 2. 立即执行第一步
        val workflowId = execution.workflowId
        executeCurrentStep(
            workflowId = workflowId,
            context = context,
            todoPrefs = todoPrefs,
            focusPrefs = focusPrefs,
            assistantStore = assistantStore,
            onOpenMap = onOpenMap,
            onOpenPomodoro = onOpenPomodoro,
            onShowOrderFoodDialog = onShowOrderFoodDialog,
            onPromptChange = onPromptChange,
        )
    }

    fun updateStepStatus(
        workflowId: String,
        stepId: String,
        status: WorkflowStatus,
        resultPreview: String? = null,
    ) {
        val wfIndex = _activeWorkflows.indexOfFirst { it.workflowId == workflowId }
        if (wfIndex < 0) return

        val wf = _activeWorkflows[wfIndex]
        val updatedSteps = wf.steps.map { step ->
            if (step.id == stepId) {
                step.copy(status = status, resultPreview = resultPreview)
            } else step
        }
        val nextStepIndex = updatedSteps.indexOfFirst { it.status == WorkflowStatus.Pending }
            .coerceAtLeast(updatedSteps.size - 1)
        val allDone = updatedSteps.all { it.status == WorkflowStatus.Completed || it.status == WorkflowStatus.Skipped }
        val anyFailed = updatedSteps.any { it.status == WorkflowStatus.Failed }

        val updatedWf = wf.copy(
            steps = updatedSteps,
            currentStepIndex = nextStepIndex,
            status = when {
                allDone -> WorkflowStatus.Completed
                anyFailed -> WorkflowStatus.Failed
                else -> WorkflowStatus.Running
            },
            updatedAt = System.currentTimeMillis(),
        )
        _activeWorkflows[wfIndex] = updatedWf

        // 如果工作流结束，移到历史
        if (updatedWf.isTerminal) {
            _activeWorkflows.removeAt(wfIndex)
            _historyWorkflows.add(0, updatedWf)
            saveHistory()
        }
    }

    /**
     * 执行当前步骤：将当前 Pending 步骤置为 Running，执行真实动作，然后更新状态。
     *
     * @return 执行是否成功
     */
    fun executeCurrentStep(
        workflowId: String,
        context: Context,
        todoPrefs: SharedPreferences,
        focusPrefs: SharedPreferences,
        assistantStore: AssistantSessionStore,
        onOpenMap: () -> Unit,
        onOpenPomodoro: () -> Unit,
        onShowOrderFoodDialog: () -> Unit,
        onPromptChange: (String) -> Unit,
    ): Boolean {
        val wf = _activeWorkflows.firstOrNull { it.workflowId == workflowId } ?: return false
        val currentStep = wf.currentStep ?: return false
        if (currentStep.status != WorkflowStatus.Pending && currentStep.status != WorkflowStatus.Running) return false

        // 标记为 Running
        updateStepStatus(workflowId, currentStep.id, WorkflowStatus.Running)

        // 执行真实动作
        val success = WorkflowActionBridge.executeCanonicalAction(
            action = currentStep.action,
            context = context,
            todoPrefs = todoPrefs,
            focusPrefs = focusPrefs,
            assistantStore = assistantStore,
            onOpenMap = onOpenMap,
            onOpenPomodoro = onOpenPomodoro,
            onShowOrderFoodDialog = onShowOrderFoodDialog,
            onPromptChange = onPromptChange,
        )

        // 更新结果
        if (success) {
            updateStepStatus(
                workflowId, currentStep.id, WorkflowStatus.Completed,
                resultPreview = "已完成",
            )
            // 自动将下一个 Pending 步骤设为 Running
            autoAdvanceToNextPending(workflowId)
        } else {
            updateStepStatus(
                workflowId, currentStep.id, WorkflowStatus.Failed,
                resultPreview = "执行失败",
            )
        }
        return success
    }

    /**
     * 跳过当前步骤：将当前步骤置为 Skipped，自动推进到下一步。
     */
    fun skipCurrentStep(workflowId: String) {
        val wf = _activeWorkflows.firstOrNull { it.workflowId == workflowId } ?: return
        val currentStep = wf.currentStep ?: return
        if (currentStep.status != WorkflowStatus.Pending && currentStep.status != WorkflowStatus.Running) return

        updateStepStatus(workflowId, currentStep.id, WorkflowStatus.Skipped, resultPreview = "已跳过")
        autoAdvanceToNextPending(workflowId)
    }

    /**
     * 重试当前步骤：将当前 Failed 步骤重置为 Pending 并重新执行。
     */
    fun retryCurrentStep(
        workflowId: String,
        context: Context,
        todoPrefs: SharedPreferences,
        focusPrefs: SharedPreferences,
        assistantStore: AssistantSessionStore,
        onOpenMap: () -> Unit,
        onOpenPomodoro: () -> Unit,
        onShowOrderFoodDialog: () -> Unit,
        onPromptChange: (String) -> Unit,
    ): Boolean {
        val wf = _activeWorkflows.firstOrNull { it.workflowId == workflowId } ?: return false
        val currentStep = wf.currentStep ?: return false
        if (currentStep.status != WorkflowStatus.Failed) return false

        // 重置为 Pending
        updateStepStatus(workflowId, currentStep.id, WorkflowStatus.Pending, resultPreview = null)

        // 重新执行
        return executeCurrentStep(
            workflowId, context, todoPrefs, focusPrefs, assistantStore,
            onOpenMap, onOpenPomodoro, onShowOrderFoodDialog, onPromptChange,
        )
    }

    /**
     * 自动推进到下一个 Pending 步骤。
     * 如果所有步骤都已完成/跳过，工作流变为 Completed。
     */
    private fun autoAdvanceToNextPending(workflowId: String) {
        val wfIndex = _activeWorkflows.indexOfFirst { it.workflowId == workflowId }
        if (wfIndex < 0) return

        val wf = _activeWorkflows[wfIndex]
        val allDone = wf.steps.all { it.status == WorkflowStatus.Completed || it.status == WorkflowStatus.Skipped }
        if (allDone) return // updateStepStatus 会处理完成逻辑

        // 找到下一个 Pending 步骤并设为 Running
        val nextPendingIndex = wf.steps.indexOfFirst { it.status == WorkflowStatus.Pending }
        if (nextPendingIndex >= 0) {
            val updatedSteps = wf.steps.toMutableList()
            updatedSteps[nextPendingIndex] = updatedSteps[nextPendingIndex].copy(status = WorkflowStatus.Running)
            val updatedWf = wf.copy(
                steps = updatedSteps,
                currentStepIndex = nextPendingIndex,
                updatedAt = System.currentTimeMillis(),
            )
            _activeWorkflows[wfIndex] = updatedWf
        }
    }

    fun getWorkflow(workflowId: String): WorkflowExecution? {
        return _activeWorkflows.firstOrNull { it.workflowId == workflowId }
            ?: _historyWorkflows.firstOrNull { it.workflowId == workflowId }
    }

    fun clearHistory() {
        _historyWorkflows.clear()
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    // ── Persistence ──────────────────────────────────────────────────

    private fun saveHistory() {
        val arr = JSONArray()
        _historyWorkflows.take(20).forEach { wf ->
            arr.put(serializeWorkflow(wf))
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    private fun loadHistory(): List<WorkflowExecution> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                runCatching { deserializeWorkflow(arr.getJSONObject(i)) }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val KEY_HISTORY = "workflow_history_v1"

        @Volatile
        private var instance: WorkflowExecutionStore? = null

        fun getInstance(context: Context): WorkflowExecutionStore {
            return instance ?: synchronized(this) {
                instance ?: WorkflowExecutionStore(context).also { instance = it }
            }
        }

        private fun serializeWorkflow(wf: WorkflowExecution): JSONObject = JSONObject().apply {
            put("workflowId", wf.workflowId)
            put("title", wf.intent.title)
            put("templateType", wf.intent.templateType?.name ?: "")
            put("originPrompt", wf.intent.originPrompt)
            put("provider", wf.provider.name)
            put("status", wf.status.name)
            put("currentStepIndex", wf.currentStepIndex)
            put("startedAt", wf.startedAt)
            put("updatedAt", wf.updatedAt)
            put("conversationId", wf.originConversationId)
            put("steps", JSONArray().apply {
                wf.steps.forEach { step ->
                    put(JSONObject().apply {
                        put("id", step.id)
                        put("title", step.title)
                        put("status", step.status.name)
                        put("summary", step.summary)
                        put("resultPreview", step.resultPreview ?: "")
                        // 保存 action 类型和关键字段，用于反序列化恢复
                        put("actionType", step.action::class.simpleName ?: "Unknown")
                        put("actionId", step.action.id)
                        put("actionPayload", serializeActionPayload(step.action))
                    })
                }
            })
        }

        /**
         * 序列化 CanonicalAction 的关键字段，用于反序列化时恢复。
         */
        private fun serializeActionPayload(action: CanonicalAction): JSONObject = JSONObject().apply {
            when (action) {
                is CanonicalAction.Remember -> put("fact", action.fact)
                is CanonicalAction.CreateTodo -> {
                    put("title", action.title)
                    put("priority", action.priority)
                    action.course?.let { put("course", it) }
                }
                is CanonicalAction.StartFocus -> {
                    put("duration", action.duration)
                    put("task", action.task)
                    action.course?.let { put("course", it) }
                }
                is CanonicalAction.GenerateDocument -> {
                    put("title", action.title)
                    put("type", action.type)
                    put("content", action.content)
                }
                is CanonicalAction.MapNavigation -> put("destination", action.destination)
                is CanonicalAction.OrderFood -> {
                    action.restaurant?.let { put("restaurant", it) }
                    val arr = JSONArray()
                    action.items.forEach { arr.put(it) }
                    put("items", arr)
                }
                is CanonicalAction.Unknown -> {
                    put("rawType", action.rawType)
                    put("rawPayload", action.rawPayload)
                }
            }
        }

        private fun deserializeWorkflow(obj: JSONObject): WorkflowExecution {
            val stepsArr = obj.optJSONArray("steps") ?: JSONArray()
            val steps = (0 until stepsArr.length()).map { i ->
                val s = stepsArr.getJSONObject(i)
                val actionType = s.optString("actionType", "Unknown")
                val actionId = s.optString("id", "step-$i")
                val actionPayload = s.optJSONObject("actionPayload")
                val action = deserializeAction(actionType, actionId, actionPayload)

                WorkflowStep(
                    id = actionId,
                    title = s.optString("title", ""),
                    action = action,
                    status = runCatching { WorkflowStatus.valueOf(s.optString("status", "Pending")) }
                        .getOrDefault(WorkflowStatus.Pending),
                    summary = s.optString("summary", ""),
                    resultPreview = s.optString("resultPreview").takeIf { it.isNotBlank() },
                )
            }

            val templateType = obj.optString("templateType").takeIf { it.isNotBlank() }?.let {
                runCatching { WorkflowTemplate.valueOf(it) }.getOrNull()
            }

            return WorkflowExecution(
                workflowId = obj.optString("workflowId", ""),
                intent = WorkflowIntent(
                    id = obj.optString("workflowId", ""),
                    title = obj.optString("title", ""),
                    sourceProvider = runCatching {
                        AssistantProviderType.valueOf(obj.optString("provider", "SPARK"))
                    }.getOrDefault(AssistantProviderType.SPARK),
                    templateType = templateType,
                    originPrompt = obj.optString("originPrompt", ""),
                ),
                steps = steps,
                status = runCatching { WorkflowStatus.valueOf(obj.optString("status", "Pending")) }
                    .getOrDefault(WorkflowStatus.Pending),
                currentStepIndex = obj.optInt("currentStepIndex", 0),
                startedAt = obj.optLong("startedAt", 0L),
                updatedAt = obj.optLong("updatedAt", 0L),
                provider = runCatching {
                    AssistantProviderType.valueOf(obj.optString("provider", "SPARK"))
                }.getOrDefault(AssistantProviderType.SPARK),
                originConversationId = obj.optString("conversationId", ""),
            )
        }

        /**
         * 反序列化 CanonicalAction，恢复基础 action 类型。
         */
        private fun deserializeAction(actionType: String, id: String, payload: JSONObject?): CanonicalAction {
            val p = payload ?: JSONObject()
            return when (actionType) {
                "Remember" -> CanonicalAction.Remember(id = id, fact = p.optString("fact", ""))
                "CreateTodo" -> CanonicalAction.CreateTodo(
                    id = id,
                    title = p.optString("title", "未命名任务"),
                    priority = p.optString("priority", "Medium"),
                    course = p.optString("course").takeIf { it.isNotBlank() },
                )
                "StartFocus" -> CanonicalAction.StartFocus(
                    id = id,
                    duration = p.optInt("duration", 25),
                    task = p.optString("task", "专注任务"),
                    course = p.optString("course").takeIf { it.isNotBlank() },
                )
                "GenerateDocument" -> CanonicalAction.GenerateDocument(
                    id = id,
                    title = p.optString("title", "未命名文档"),
                    type = p.optString("type", "Word"),
                    content = p.optString("content", ""),
                )
                "MapNavigation" -> CanonicalAction.MapNavigation(
                    id = id,
                    destination = p.optString("destination", ""),
                )
                "OrderFood" -> CanonicalAction.OrderFood(
                    id = id,
                    restaurant = p.optString("restaurant").takeIf { it.isNotBlank() },
                    items = runCatching {
                        val arr = p.optJSONArray("items")
                        (0 until (arr?.length() ?: 0)).mapNotNull { arr?.optString(it) }
                    }.getOrDefault(emptyList()),
                )
                else -> CanonicalAction.Unknown(
                    id = id,
                    rawType = p.optString("rawType", actionType),
                    rawPayload = p.optString("rawPayload", ""),
                )
            }
        }
    }
}
