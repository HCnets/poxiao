package com.poxiao.app.ui.orchestration

import android.content.Context
import android.content.SharedPreferences
import com.poxiao.app.data.AssistantSessionStore
import com.poxiao.app.ui.nexus.StructuredActionPlan
import com.poxiao.app.ui.nexus.StructuredActionType
import com.poxiao.app.ui.workflow.CanonicalAction
import com.poxiao.app.ui.workflow.WorkflowActionBridge

/**
 * 跨域编排协调器：组装行动包 → 委托既有执行链 → 收集本地结果。
 *
 * v1.30.0 Apex AG-03：不是第二套执行器、不是第二套工作流、不是第二套调度中心。
 *
 * 职责边界：
 * - 能做：结构化行动包组装、行动排序、委托 Bridge 执行、收集 Boolean 成败
 * - 不能做：直接写业务状态、自己执行业务动作、维护第二套任务状态机
 *
 * 执行链：plan → CanonicalAction → WorkflowActionBridge.executeCanonicalAction() → 本地成败收集
 */
object CrossDomainOrchestrationCoordinator {

    /**
     * 从跨域上下文推导结构化行动包列表（AG-02）。
     *
     * 规则：
     * - 基于 [CrossDomainOrchestrationContext] 中的信号/简报/统计
     * - 每个行动包映射到现有 [StructuredActionType]
     * - 不新定义平行动作 DSL
     */
    fun assembleActionPlans(context: CrossDomainOrchestrationContext): List<StructuredActionPlan> {
        val plans = mutableListOf<StructuredActionPlan>()
        var idCounter = 0

        // ── 信号驱动的行动 ──
        val signals = context.signals

        // 待办积压 → 创建待办 + 查看待办页
        if (signals.todoBacklog.isActive) {
            idCounter++
            plans += StructuredActionPlan(
                id = "orchestrate_todo_$idCounter",
                title = "处理待办积压（${signals.todoBacklog.pendingCount} 项）",
                description = "当前待办积压需要关注，建议优先处理高优先级任务。",
                actionType = StructuredActionType.OpenTodoPage,
                priority = 9,
            )
        }

        // 复习压力 → 查看复习页
        if (signals.reviewPressure.isActive) {
            idCounter++
            plans += StructuredActionPlan(
                id = "orchestrate_review_$idCounter",
                title = "复习压力处理（逾期 ${signals.reviewPressure.overdueCount} 项）",
                description = "复习项有逾期，建议进入复习计划处理。",
                actionType = StructuredActionType.OpenReviewPage,
                priority = 8,
            )
        }

        // 专注中断 → 开始专注
        if (signals.focusGap.isActive) {
            idCounter++
            plans += StructuredActionPlan(
                id = "orchestrate_focus_$idCounter",
                title = "恢复专注节奏（已 ${signals.focusGap.daysSinceLastFocus} 天未专注）",
                description = "长时间未专注，建议启动番茄钟恢复节奏。",
                actionType = StructuredActionType.StartFocus,
                priority = 7,
                payload = mapOf("duration" to "25"),
            )
        }

        // 工作流阻塞 → 查看工作流
        if (signals.workflowBlock.isActive) {
            idCounter++
            plans += StructuredActionPlan(
                id = "orchestrate_workflow_$idCounter",
                title = "工作流阻塞处理（${signals.workflowBlock.stuckCount} 个失败）",
                description = "存在失败的工作流，建议进入指挥中心处理。",
                actionType = StructuredActionType.OpenWorkflow,
                priority = 6,
            )
        }

        // ── 简报驱动的行动 ──
        if (context.briefing != null && context.briefing.suggestions.isNotEmpty()) {
            // 简报建议中如果有明确方向，生成对应行动
            for (suggestion in context.briefing.suggestions.take(2)) {
                idCounter++
                plans += StructuredActionPlan(
                    id = "orchestrate_suggestion_$idCounter",
                    title = suggestion.take(40),
                    description = suggestion,
                    actionType = StructuredActionType.CreateTodo,
                    priority = 5,
                    payload = mapOf("title" to suggestion.take(40)),
                )
            }
        }

        // ── 执行统计驱动的行动 ──
        context.executionStats?.let { stats ->
            if (stats.completionRate < 0.5f && stats.totalTodoCount > 0) {
                idCounter++
                plans += StructuredActionPlan(
                    id = "orchestrate_stats_$idCounter",
                    title = "完成率偏低（${(stats.completionRate * 100).toInt()}%）",
                    description = "当前任务完成率不足 50%，建议聚焦待办处理。",
                    actionType = StructuredActionType.OpenTodoPage,
                    priority = 4,
                )
            }
        }

        // ── CampusIntelligence 驱动的校园行动 ──
        context.campusSnapshot?.let { campus ->
        for (suggested in campus.suggestedActions) {
                idCounter++
                val (actionType, priority) = when (suggested.actionType) {
                    com.poxiao.app.campus.CampusActionType.OpenMap ->
                        StructuredActionType.OpenMap to 3
                    com.poxiao.app.campus.CampusActionType.OpenEmptyClassroom ->
                        StructuredActionType.OpenEmptyClassroom to 3
                    com.poxiao.app.campus.CampusActionType.OpenServices ->
                        StructuredActionType.OpenServices to 2
                    com.poxiao.app.campus.CampusActionType.OpenPomodoro ->
                        StructuredActionType.StartFocus to 2
                    com.poxiao.app.campus.CampusActionType.CreateTodoAndFocus -> {
                        // 复合动作：拆为创建待办（执行）+ 开始专注（执行，依赖待办成功）
                        // StartFocus 通过 dependsOnPlanId 精确指向配对的 CreateTodo
                        idCounter++
                        val todoId = "orchestrate_campus_todo_$idCounter"
                        plans += StructuredActionPlan(
                            id = todoId,
                            title = suggested.description.ifBlank { "去图书馆专注" },
                            description = suggested.description,
                            actionType = StructuredActionType.CreateTodo,
                            priority = 4,
                            payload = mapOf("title" to suggested.description.ifBlank { "去图书馆专注" }),
                        )
                        idCounter++
                        plans += StructuredActionPlan(
                            id = "orchestrate_campus_focus_$idCounter",
                            title = "开始专注—${suggested.description.ifBlank { "图书馆学习" }}",
                            description = "创建待办后启动番茄钟进入专注",
                            actionType = StructuredActionType.StartFocus,
                            priority = 4,
                            payload = mapOf(
                                "duration" to "25",
                                "task" to suggested.description.ifBlank { "图书馆学习" },
                                "dependsOnPlanId" to todoId,
                            ),
                        )
                        continue // 跳过下方单 action 追加
                    }
                }
                plans += StructuredActionPlan(
                    id = "orchestrate_campus_$idCounter",
                    title = suggested.label,
                    description = suggested.description,
                    actionType = actionType,
                    priority = priority,
                )
            }
        }

        // ── AcademicOutput 驱动的行动 ──
        if (context.academicReportContent != null) {
            idCounter++
            plans += StructuredActionPlan(
                id = "orchestrate_academic_$idCounter",
                title = "生成并查看学习日报",
                description = "基于今日执行数据生成学习日报文档并查看导出记录。",
                actionType = StructuredActionType.GenerateDocument,
                priority = 4,
                payload = mapOf(
                    "title" to "学习日报",
                    "content" to context.academicReportContent!!,
                ),
            )
            // 生成后可查看导出记录
            idCounter++
            plans += StructuredActionPlan(
                id = "orchestrate_export_$idCounter",
                title = "查看导出记录",
                description = "在学习日报生成后查看导出中心。",
                actionType = StructuredActionType.OpenExportCenter,
                priority = 3,
            )
        }

        return plans.sortedByDescending { it.priority }
    }

    /**
     * 将 [StructuredActionPlan] 转换为 [CanonicalAction]（AG-02 桥接）。
     *
     * 映射规则：基于 [StructuredActionType] → [CanonicalAction] 子类。
     * 不新定义平行动作 DSL。
     */
    fun planToCanonicalAction(plan: StructuredActionPlan): CanonicalAction? {
        return when (plan.actionType) {
            StructuredActionType.CreateTodo -> CanonicalAction.CreateTodo(
                id = plan.id,
                title = plan.payload["title"] ?: plan.title,
                priority = plan.payload["priority"] ?: "Medium",
            )
            StructuredActionType.StartFocus -> CanonicalAction.StartFocus(
                id = plan.id,
                duration = plan.payload["duration"]?.toIntOrNull() ?: 25,
                task = plan.payload["task"] ?: plan.title,
            )
            StructuredActionType.GenerateDocument -> {
                val content = plan.payload["content"] ?: return null
                val docTitle = plan.payload["title"] ?: "文档"
                CanonicalAction.GenerateDocument(
                    id = plan.id,
                    title = docTitle,
                    type = "Word",
                    content = content,
                )
            }
            // 以下均为导航型动作，由 UI 层处理
            StructuredActionType.OpenWorkflow -> null
            StructuredActionType.OpenTodoPage -> null
            StructuredActionType.OpenReviewPage -> null
            StructuredActionType.OpenVocabPage -> null
            StructuredActionType.OpenMap -> null
            StructuredActionType.OpenEmptyClassroom -> null
            StructuredActionType.OpenServices -> null
            StructuredActionType.OpenExportCenter -> null
        }
    }

    /**
     * 执行编排（AG-03）：分离导航型与执行型计划，导航型返回给 UI 消费真实回调，
     * 执行型通过 Bridge 真实执行并收集 Boolean 成败。
     *
     * 统计规则：
     * - 导航型计划 → 记入 [OrchestrationResult.navigationPlans]，不计入统计
     * - 执行型计划 → 通过 WorkflowActionBridge 真实执行，统计成败
     *
     * @param context 跨域编排上下文
     * @param plans 结构化行动包列表
     * @param androidContext Android Context
     * @param todoPrefs 待办 SharedPreferences
     * @param focusPrefs 专注 SharedPreferences
     * @param assistantStore 助手会话 Store
     * @param onOpenPomodoro 真实打开番茄钟回调（StartFocus 执行后触发）
     * @return [OrchestrationResult] 本地收集的执行结果
     */
    fun execute(
        context: CrossDomainOrchestrationContext,
        plans: List<StructuredActionPlan>,
        androidContext: Context,
        todoPrefs: SharedPreferences,
        focusPrefs: SharedPreferences,
        assistantStore: AssistantSessionStore,
        onOpenPomodoro: () -> Unit = {},
    ): OrchestrationResult {
        if (plans.isEmpty()) return OrchestrationResult.empty

        // 分离导航型与执行型计划
        val navigationTypes = setOf(
            StructuredActionType.OpenTodoPage,
            StructuredActionType.OpenReviewPage,
            StructuredActionType.OpenVocabPage,
            StructuredActionType.OpenWorkflow,
            StructuredActionType.OpenMap,
            StructuredActionType.OpenEmptyClassroom,
            StructuredActionType.OpenServices,
            StructuredActionType.OpenExportCenter,
        )
        val navigationPlans = plans.filter { it.actionType in navigationTypes }
        val executablePlans = plans.filter { it.actionType !in navigationTypes }

        var succeeded = 0
        var failed = 0
        val failedPlanIds = mutableListOf<String>()
        val failedTitles = mutableListOf<String>()
        // 执行成功的 plan id 集合，供 dependsOnPlanId 精确查找依赖是否成功
        val succeededPlanIds = mutableSetOf<String>()

        for (plan in executablePlans) {
            // 依赖阻断：如果当前 StartFocus 声明了 dependsOnPlanId，仅当对应计划成功时才执行
            val depId = plan.payload["dependsOnPlanId"]
            if (plan.actionType == StructuredActionType.StartFocus && depId != null) {
                if (depId !in succeededPlanIds) {
                    failed++
                    failedPlanIds += plan.id
                    failedTitles += plan.title
                    continue
                }
            }

            val action = planToCanonicalAction(plan)
            if (action == null) {
                failed++
                failedPlanIds += plan.id
                failedTitles += plan.title
                continue
            }

            // StartFocus 专用：执行后打开番茄钟
            val pomodoroCallback: () -> Unit = if (plan.actionType == StructuredActionType.StartFocus) {
                onOpenPomodoro
            } else {
                {}
            }

            val success = WorkflowActionBridge.executeCanonicalAction(
                action = action,
                context = androidContext,
                todoPrefs = todoPrefs,
                focusPrefs = focusPrefs,
                assistantStore = assistantStore,
                onOpenMap = {},
                onOpenPomodoro = pomodoroCallback,
                onShowOrderFoodDialog = {},
                onPromptChange = {},
            )
            if (success) {
                succeeded++
                succeededPlanIds += plan.id
            } else {
                failed++
                failedPlanIds += plan.id
                failedTitles += plan.title
            }
        }

        return OrchestrationResult(
            allPlans = plans,
            navigationPlans = navigationPlans,
            totalSteps = executablePlans.size,
            succeededSteps = succeeded,
            failedSteps = failed,
            failedPlanIds = failedPlanIds,
            errorSummary = if (failedTitles.isNotEmpty()) {
                "${failedTitles.size} 项行动未能执行：${failedTitles.joinToString("、")}"
            } else "",
            strategy = context.orchestrationStrategy,
            triggerReason = context.triggerReason,
        )
    }
}
