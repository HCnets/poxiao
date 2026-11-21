package com.poxiao.app.ui.workflow

import com.poxiao.app.data.AssistantProviderType
import com.poxiao.app.ui.components.charts.ParsedAction

/**
 * 工作流解释器：将解析出的动作列表解释为工作流。
 *
 * 设计意图：
 * - 识别当前回复是单动作还是多动作
 * - 将一组动作解释为工作流步骤
 * - 根据上下文判断是否命中工作流模板
 * - 生成执行摘要、步骤状态和下一步建议
 *
 * 识别规则：
 * - 2 个及以上可执行动作 → 识别为工作流
 * - 命中首期模板（学习准备/考试冲刺/文档生产）→ 识别为工作流
 * - 仅 1 个动作 → 单步执行，不走工作流
 * - 0 个动作 → 普通聊天
 */
object WorkflowInterpreter {

    /**
     * 尝试将一组解析出的动作解释为工作流。
     *
     * @param actions 解析出的动作列表
     * @param originPrompt 用户原始输入
     * @param provider 来源 provider
     * @param conversationId 所属会话 ID
     * @return 如果识别为工作流，返回 WorkflowExecution；否则返回 null
     */
    fun interpret(
        actions: List<ParsedAction>,
        originPrompt: String,
        provider: AssistantProviderType,
        conversationId: String,
    ): WorkflowExecution? {
        if (actions.isEmpty()) return null

        val canonicalActions = actions.mapIndexed { index, parsed ->
            toCanonical(parsed, id = "step-$index")
        }

        // 单动作不走工作流
        if (canonicalActions.size < 2) return null

        val template = detectTemplate(originPrompt, canonicalActions)
        val steps = canonicalActions.mapIndexed { index, action ->
            WorkflowStep(
                id = "step-$index",
                title = action.displayName,
                action = action,
                status = if (index == 0) WorkflowStatus.Pending else WorkflowStatus.Pending,
            )
        }

        val intent = WorkflowIntent(
            id = "wf-${System.currentTimeMillis()}",
            title = template?.label ?: deriveTitle(originPrompt, canonicalActions),
            sourceProvider = provider,
            templateType = template,
            originPrompt = originPrompt,
        )

        return WorkflowExecution(
            workflowId = intent.id,
            intent = intent,
            steps = steps,
            status = WorkflowStatus.Pending,
            provider = provider,
            originConversationId = conversationId,
        )
    }

    /**
     * 将 ParsedAction 转换为 CanonicalAction。
     */
    fun toCanonical(action: ParsedAction, id: String = "action-${System.currentTimeMillis()}"): CanonicalAction {
        return when (action.type) {
            "remember" -> CanonicalAction.Remember(
                id = id,
                fact = action.payload.optString("fact", ""),
            )
            "create_todo" -> CanonicalAction.CreateTodo(
                id = id,
                title = action.payload.optString("title", "未命名任务"),
                priority = action.payload.optString("priority", "Medium"),
                course = action.payload.optString("course").takeIf { it.isNotBlank() },
            )
            "start_focus" -> CanonicalAction.StartFocus(
                id = id,
                duration = action.payload.optInt("duration", 25),
                task = action.payload.optString("task", action.payload.optString("title", "专注任务")),
                course = action.payload.optString("course").takeIf { it.isNotBlank() },
            )
            "generate_document" -> CanonicalAction.GenerateDocument(
                id = id,
                title = action.payload.optString("title", "未命名文档"),
                type = action.payload.optString("type", "Word"),
                content = action.payload.optString("content", action.payload.optString("markdown", "")),
            )
            "map_navigation" -> CanonicalAction.MapNavigation(
                id = id,
                destination = action.payload.optString("destination", action.payload.optString("buildingId", "")),
            )
            "order_food" -> CanonicalAction.OrderFood(
                id = id,
                restaurant = action.payload.optString("restaurant").takeIf { it.isNotBlank() },
                items = runCatching {
                    val arr = action.payload.optJSONArray("items")
                    (0 until (arr?.length() ?: 0)).mapNotNull { arr?.optString(it) }
                }.getOrDefault(emptyList()),
            )
            else -> CanonicalAction.Unknown(
                id = id,
                rawType = action.type,
                rawPayload = action.rawJson,
            )
        }
    }

    /**
     * 模板检测：根据用户输入和动作组合判断是否命中首期模板。
     */
    private fun detectTemplate(prompt: String, actions: List<CanonicalAction>): WorkflowTemplate? {
        val lower = prompt.lowercase()
        val actionTypes = actions.map { it::class }.toSet()

        // 学习准备型
        if (matchesStudyPreparation(lower, actionTypes)) {
            return WorkflowTemplate.StudyPreparation
        }

        // 考试冲刺型
        if (matchesExamSprint(lower, actionTypes)) {
            return WorkflowTemplate.ExamSprint
        }

        // 文档生产型
        if (matchesDocumentProduction(lower, actionTypes)) {
            return WorkflowTemplate.DocumentProduction
        }

        return null
    }

    private fun matchesStudyPreparation(prompt: String, actionTypes: Set<Any>): Boolean {
        val hasStudyKeyword = listOf("准备", "复习", "小测", "今晚", "明天", "安排").any { prompt.contains(it) }
        val hasRelevantAction = actionTypes.any {
            it == CanonicalAction.CreateTodo::class || it == CanonicalAction.StartFocus::class
        }
        return hasStudyKeyword && hasRelevantAction
    }

    private fun matchesExamSprint(prompt: String, actionTypes: Set<Any>): Boolean {
        val hasExamKeyword = listOf("考试", "冲刺", "考前", "模电", "高数", "48小时", "来不及", "挂科").any { prompt.contains(it) }
        val hasRelevantAction = actionTypes.any {
            it == CanonicalAction.CreateTodo::class || it == CanonicalAction.StartFocus::class
        }
        return hasExamKeyword && hasRelevantAction
    }

    private fun matchesDocumentProduction(prompt: String, actionTypes: Set<Any>): Boolean {
        val hasDocKeyword = listOf("汇报", "提纲", "文档", "初稿", "答辩", "报告", "整理").any { prompt.contains(it) }
        val hasDocAction = actionTypes.contains(CanonicalAction.GenerateDocument::class)
        return hasDocKeyword && hasDocAction
    }

    /**
     * 根据用户输入和动作组合推导工作流标题。
     */
    private fun deriveTitle(prompt: String, actions: List<CanonicalAction>): String {
        val firstAction = actions.firstOrNull()
        return when {
            prompt.length <= 20 -> prompt
            firstAction is CanonicalAction.CreateTodo -> "待办任务：${firstAction.title}"
            firstAction is CanonicalAction.StartFocus -> "专注任务：${firstAction.task}"
            firstAction is CanonicalAction.GenerateDocument -> "文档生成：${firstAction.title}"
            else -> "工作流任务"
        }
    }
}
