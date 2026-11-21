package com.poxiao.app.ui.reactor

import com.poxiao.app.ui.nexus.AgentAlert
import com.poxiao.app.ui.nexus.StructuredActionPlan
import com.poxiao.app.ui.nexus.StructuredActionType
import com.poxiao.app.ui.unified.UnifiedDomainSnapshot
import com.poxiao.app.ui.workflow.WorkflowStatus

/**
 * Reactor 阶段构建器：根据模式和上下文生成作战序列。
 *
 * 从 ReactorPlanningEngine.extract: selectMode, selectFallbackMode, buildSprintContext,
 * buildNormalStages, buildReplanStages, buildFallbackStages, buildSprintStages。
 * 纯函数，无状态，无副作用。
 */
internal object ReactorStageBuilders {

    fun selectMode(
        snapshot: UnifiedDomainSnapshot,
        replanReasons: List<ReactorReplanReason>,
    ): ReactorMode {
        val criticalReasons = replanReasons.filter {
            it is ReactorReplanReason.TodoBacklogSurge && it.count >= 20 ||
                it is ReactorReplanReason.ReviewOverdueWorsened && it.overdueCount >= 10 ||
                it is ReactorReplanReason.FocusGap && it.daysSinceLastFocus >= 7
        }

        if (criticalReasons.isNotEmpty()) {
            return ReactorMode.Fallback
        }

        val hasExamPressure = replanReasons.any { it is ReactorReplanReason.ExamPressure }
        val hasSprintNeeded = replanReasons.any { it is ReactorReplanReason.SprintNeeded }
        val hasCourseExamDensity = replanReasons.any { it is ReactorReplanReason.CourseExamDensity }
        if (hasExamPressure || hasSprintNeeded || hasCourseExamDensity) {
            return ReactorMode.Sprint
        }

        if (replanReasons.isNotEmpty()) {
            return ReactorMode.Replan
        }

        return ReactorMode.Normal
    }

    fun selectFallbackMode(snapshot: UnifiedDomainSnapshot): ReactorFallbackMode {
        val overdueCount = snapshot.overdueReviewCount
        val pendingCount = snapshot.pendingTodoCount
        val activeWf = snapshot.activeWorkflows.count { it.status == WorkflowStatus.Running }

        return when {
            overdueCount >= 10 -> ReactorFallbackMode.ClearOverdue
            pendingCount >= 20 -> ReactorFallbackMode.ClearTodos
            activeWf > 0 -> ReactorFallbackMode.PushWorkflow
            else -> ReactorFallbackMode.SingleFocus
        }
    }

    fun buildSprintContext(snapshot: UnifiedDomainSnapshot, replanReasons: List<ReactorReplanReason>): SprintContext {
        val now = System.currentTimeMillis()
        val threeDaysMillis = 3L * 24 * 60 * 60 * 1000
        val sevenDaysMillis = 7L * 24 * 60 * 60 * 1000

        val examPressureItems = snapshot.reviewItems
            .filter { item ->
                val isHighImportance = item.importance.name == "Core" || item.importance.name == "Important"
                val isNearDue = item.nextReviewAt <= now + threeDaysMillis
                isHighImportance && isNearDue
            }
            .sortedBy { it.nextReviewAt }
            .take(5)

        val sprintItems = if (examPressureItems.isNotEmpty()) {
            examPressureItems
        } else {
            snapshot.reviewItems
                .filter { it.nextReviewAt > now && it.nextReviewAt <= now + sevenDaysMillis }
                .sortedBy { it.nextReviewAt }
                .take(5)
        }

        val sprintTitle = when {
            replanReasons.any { it is ReactorReplanReason.ExamPressure } -> "考试冲刺"
            replanReasons.any {
                it is ReactorReplanReason.CourseExamDensity && it.upcomingPressureEventCount > 0
            } -> "课程/考试冲刺"
            replanReasons.any { it is ReactorReplanReason.CourseExamDensity } -> "课程冲刺"
            else -> "复习冲刺"
        }

        return SprintContext(
            sprintTitle = sprintTitle,
            recommendedReviewItems = sprintItems.map { it.noteTitle },
            recommendedFocusMinutes = 120,
        )
    }

    // ── 正常推进 ──

    fun buildNormalStages(
        snapshot: UnifiedDomainSnapshot,
        alerts: List<AgentAlert>,
        suggestions: List<String>,
    ): List<ReactorStage> {
        val stages = mutableListOf<ReactorStage>()

        val highPriorityTodo = snapshot.highPriorityTodo
        if (highPriorityTodo != null) {
            stages.add(
                ReactorStage(
                    id = "normal_todo_priority",
                    title = "处理高优先待办",
                    description = highPriorityTodo.title,
                    actionPlan = StructuredActionPlan(
                        id = "reactor_todo_${highPriorityTodo.id}",
                        title = "前往待办页：${highPriorityTodo.title}",
                        description = "高优先待办",
                        actionType = StructuredActionType.OpenTodoPage,
                        priority = 1,
                    ),
                    priority = 1,
                    isBlocking = false,
                )
            )
        }

        val urgentReview = snapshot.mostUrgentReview
        if (urgentReview != null) {
            stages.add(
                ReactorStage(
                    id = "normal_review_overdue",
                    title = "处理逾期复习",
                    description = urgentReview.noteTitle,
                    actionPlan = StructuredActionPlan(
                        id = "reactor_review_${urgentReview.id}",
                        title = "前往复习计划：${urgentReview.noteTitle}",
                        description = "复习冲刺",
                        actionType = StructuredActionType.OpenReviewPage,
                        priority = 2,
                    ),
                    priority = 2,
                    isBlocking = false,
                )
            )
        }

        val activeWf = snapshot.activeWorkflows.firstOrNull { it.status == WorkflowStatus.Running }
        if (activeWf != null) {
            stages.add(
                ReactorStage(
                    id = "normal_workflow_push",
                    title = "推进工作流",
                    description = activeWf.intent.title,
                    actionPlan = StructuredActionPlan(
                        id = "reactor_wf_${activeWf.workflowId}",
                        title = activeWf.intent.title,
                        description = "工作流推进",
                        actionType = StructuredActionType.OpenWorkflow,
                        priority = 3,
                    ),
                    priority = 3,
                    isBlocking = false,
                )
            )
        }

        val weekFocus = snapshot.weekFocusMinutes
        if (weekFocus < 150) {
            stages.add(
                ReactorStage(
                    id = "normal_focus_start",
                    title = "开始专注",
                    description = "本周专注 $weekFocus 分钟，建议补充",
                    actionPlan = StructuredActionPlan(
                        id = "reactor_focus_start",
                        title = "开始专注",
                        description = "番茄钟专注",
                        actionType = StructuredActionType.StartFocus,
                        priority = 4,
                        payload = mapOf("duration" to "25", "task" to "日常专注"),
                    ),
                    priority = 4,
                    isBlocking = false,
                )
            )
        }

        return stages.sortedBy { it.priority }
    }

    // ── 动态重排 ──

    fun buildReplanStages(
        snapshot: UnifiedDomainSnapshot,
        alerts: List<AgentAlert>,
        suggestions: List<String>,
        replanReasons: List<ReactorReplanReason>,
    ): List<ReactorStage> {
        val stages = mutableListOf<ReactorStage>()

        replanReasons.forEach { reason ->
            when (reason) {
                is ReactorReplanReason.TodoBacklogSurge -> {
                    val highPriority = snapshot.highPriorityTodo
                    if (highPriority != null) {
                        stages.add(
                            ReactorStage(
                                id = "replan_todo_backlog",
                                title = "前往待办页清理积压",
                                description = highPriority.title,
                                actionPlan = StructuredActionPlan(
                                    id = "reactor_replan_todo_${highPriority.id}",
                                    title = "前往待办页：${highPriority.title}",
                                    description = "积压清理",
                                    actionType = StructuredActionType.OpenTodoPage,
                                    priority = 1,
                                ),
                                priority = 1,
                                isBlocking = true,
                            )
                        )
                    }
                }
                is ReactorReplanReason.ReviewOverdueWorsened -> {
                    val urgentReview = snapshot.mostUrgentReview
                    if (urgentReview != null) {
                        stages.add(
                            ReactorStage(
                                id = "replan_review_overdue",
                                title = "前往复习计划清理逾期",
                                description = urgentReview.noteTitle,
                                actionPlan = StructuredActionPlan(
                                    id = "reactor_replan_review_${urgentReview.id}",
                                    title = "前往复习计划：${urgentReview.noteTitle}",
                                    description = "复习冲刺",
                                    actionType = StructuredActionType.OpenReviewPage,
                                    priority = 2,
                                ),
                                priority = 2,
                                isBlocking = true,
                            )
                        )
                    }
                }
                is ReactorReplanReason.FocusGap -> {
                    stages.add(
                        ReactorStage(
                            id = "replan_focus_gap",
                            title = "恢复专注",
                            description = "已 ${reason.daysSinceLastFocus} 天未专注",
                            actionPlan = StructuredActionPlan(
                                id = "reactor_replan_focus",
                                title = "开始专注",
                                description = "恢复专注",
                                actionType = StructuredActionType.StartFocus,
                                priority = 3,
                                payload = mapOf("duration" to "25", "task" to "恢复专注"),
                            ),
                            priority = 3,
                            isBlocking = false,
                        )
                    )
                }
                is ReactorReplanReason.WorkflowStuck -> {
                    stages.add(
                        ReactorStage(
                            id = "replan_workflow_stuck",
                            title = "处理卡住的工作流",
                            description = reason.workflowTitle,
                            actionPlan = StructuredActionPlan(
                                id = "reactor_replan_wf",
                                title = reason.workflowTitle,
                                description = "工作流推进",
                                actionType = StructuredActionType.OpenWorkflow,
                                priority = 4,
                            ),
                            priority = 4,
                            isBlocking = false,
                        )
                    )
                }
                is ReactorReplanReason.ExamPressure -> {
                    stages.add(
                        ReactorStage(
                            id = "replan_exam_pressure",
                            title = "前往复习计划冲刺",
                            description = "${reason.examCount} 项待处理",
                            actionPlan = StructuredActionPlan(
                                id = "reactor_replan_exam",
                                title = "前往复习计划冲刺",
                                description = "复习冲刺",
                                actionType = StructuredActionType.OpenReviewPage,
                                priority = 2,
                            ),
                            priority = 2,
                            isBlocking = true,
                        )
                    )
                }
                is ReactorReplanReason.SprintNeeded -> {
                    stages.add(
                        ReactorStage(
                            id = "replan_sprint",
                            title = "前往复习计划冲刺",
                            description = "${reason.reviewCount} 项待复习",
                            actionPlan = StructuredActionPlan(
                                id = "reactor_replan_sprint",
                                title = "前往复习计划冲刺",
                                description = "复习冲刺",
                                actionType = StructuredActionType.OpenReviewPage,
                                priority = 1,
                            ),
                            priority = 1,
                            isBlocking = true,
                        )
                    )
                }
                is ReactorReplanReason.CourseExamDensity -> {
                    val detail = buildString {
                        append("今日 ${reason.todayCourseCount} 节课")
                        if (reason.upcomingPressureEventCount > 0) append("，近 7 天 ${reason.upcomingPressureEventCount} 项考试/作业")
                        if (reason.highPressureEventDays > 0) append("，${reason.highPressureEventDays} 天多事件重叠")
                    }
                    stages.add(
                        ReactorStage(
                            id = "replan_course_density",
                            title = "课程/考试密集，调整计划",
                            description = detail,
                            actionPlan = StructuredActionPlan(
                                id = "reactor_replan_density",
                                title = "查看课表调整计划",
                                description = "课程/考试密度调整",
                                actionType = StructuredActionType.OpenReviewPage,
                                priority = 2,
                            ),
                            priority = 2,
                            isBlocking = false,
                        )
                    )
                }
                is ReactorReplanReason.CampusSpaceSuggestion -> {
                    stages.add(
                        ReactorStage(
                            id = "replan_campus_space",
                            title = "校园空间建议",
                            description = reason.suggestionText,
                            actionPlan = StructuredActionPlan(
                                id = "reactor_replan_campus",
                                title = "查看校园地图",
                                description = "校园空间",
                                actionType = StructuredActionType.OpenReviewPage,
                                priority = 5,
                            ),
                            priority = 5,
                            isBlocking = false,
                        )
                    )
                }
            }
        }

        return stages.sortedBy { it.priority }
    }

    // ── 保底救火 ──

    fun buildFallbackStages(
        snapshot: UnifiedDomainSnapshot,
        fallbackMode: ReactorFallbackMode,
    ): List<ReactorStage> {
        val stages = mutableListOf<ReactorStage>()

        when (fallbackMode) {
            ReactorFallbackMode.SingleFocus -> {
                val highPriority = snapshot.highPriorityTodo
                if (highPriority != null) {
                    stages.add(
                        ReactorStage(
                            id = "fallback_single_todo",
                            title = "聚焦一件事",
                            description = highPriority.title,
                            actionPlan = StructuredActionPlan(
                                id = "reactor_fallback_todo",
                                title = "前往待办页：${highPriority.title}",
                                description = "聚焦一件事",
                                actionType = StructuredActionType.OpenTodoPage,
                                priority = 1,
                            ),
                            priority = 1,
                            isBlocking = true,
                        )
                    )
                }
            }
            ReactorFallbackMode.ClearOverdue -> {
                val urgentReview = snapshot.mostUrgentReview
                if (urgentReview != null) {
                    stages.add(
                        ReactorStage(
                            id = "fallback_clear_overdue",
                            title = "清理逾期复习",
                            description = urgentReview.noteTitle,
                            actionPlan = StructuredActionPlan(
                                id = "reactor_fallback_review",
                                title = "前往复习计划：${urgentReview.noteTitle}",
                                description = "清理逾期",
                                actionType = StructuredActionType.OpenReviewPage,
                                priority = 1,
                            ),
                            priority = 1,
                            isBlocking = true,
                        )
                    )
                }
            }
            ReactorFallbackMode.PushWorkflow -> {
                val activeWf = snapshot.activeWorkflows.firstOrNull { it.status == WorkflowStatus.Running }
                if (activeWf != null) {
                    stages.add(
                        ReactorStage(
                            id = "fallback_push_workflow",
                            title = "推进工作流",
                            description = activeWf.intent.title,
                            actionPlan = StructuredActionPlan(
                                id = "reactor_fallback_wf",
                                title = activeWf.intent.title,
                                description = "工作流推进",
                                actionType = StructuredActionType.OpenWorkflow,
                                priority = 1,
                            ),
                            priority = 1,
                            isBlocking = true,
                        )
                    )
                }
            }
            ReactorFallbackMode.ClearTodos -> {
                val highPriority = snapshot.highPriorityTodo
                if (highPriority != null) {
                    stages.add(
                        ReactorStage(
                            id = "fallback_clear_todos",
                            title = "前往待办页清理",
                            description = highPriority.title,
                            actionPlan = StructuredActionPlan(
                                id = "reactor_fallback_clear",
                                title = "前往待办页：${highPriority.title}",
                                description = "清理待办",
                                actionType = StructuredActionType.OpenTodoPage,
                                priority = 1,
                            ),
                            priority = 1,
                            isBlocking = true,
                        )
                    )
                }
            }
        }

        return stages
    }

    // ── 战役冲刺 ──

    fun buildSprintStages(
        snapshot: UnifiedDomainSnapshot,
        sprintContext: SprintContext,
    ): List<ReactorStage> {
        val stages = mutableListOf<ReactorStage>()

        val sprintItems = sprintContext.recommendedReviewItems
        val stageTitle: String
        val stageDescription: String
        val stagePlanTitle: String
        if (sprintItems.isNotEmpty()) {
            stageTitle = "${sprintContext.sprintTitle}：${sprintItems.first()}"
            stageDescription = "${sprintContext.sprintTitle}，本轮锁定 ${sprintItems.size} 项，首项：${sprintItems.first()}"
            stagePlanTitle = "前往复习计划：${sprintItems.first()}"
        } else {
            val fallback = snapshot.mostUrgentReview
            stageTitle = "前往复习计划冲刺"
            stageDescription = fallback?.noteTitle ?: "复习冲刺"
            stagePlanTitle = "前往复习计划：${fallback?.noteTitle ?: "复习冲刺"}"
        }
        stages.add(
            ReactorStage(
                id = "sprint_review",
                title = stageTitle,
                description = stageDescription,
                actionPlan = StructuredActionPlan(
                    id = "reactor_sprint_review",
                    title = stagePlanTitle,
                    description = "复习冲刺",
                    actionType = StructuredActionType.OpenReviewPage,
                    priority = 1,
                ),
                priority = 1,
                isBlocking = true,
                estimatedMinutes = 30,
            )
        )

        stages.add(
            ReactorStage(
                id = "sprint_focus",
                title = "专注冲刺",
                description = "建议专注 ${sprintContext.recommendedFocusMinutes} 分钟",
                actionPlan = StructuredActionPlan(
                    id = "reactor_sprint_focus",
                    title = "专注冲刺",
                    description = "番茄钟专注",
                    actionType = StructuredActionType.StartFocus,
                    priority = 2,
                    payload = mapOf("duration" to "25", "task" to sprintContext.sprintTitle),
                ),
                priority = 2,
                isBlocking = false,
                estimatedMinutes = sprintContext.recommendedFocusMinutes,
            )
        )

        val highPriority = snapshot.highPriorityTodo
        if (highPriority != null) {
            stages.add(
                ReactorStage(
                    id = "sprint_todo",
                    title = "处理关键待办",
                    description = highPriority.title,
                    actionPlan = StructuredActionPlan(
                        id = "reactor_sprint_todo",
                        title = "前往待办页：${highPriority.title}",
                        description = "关键待办",
                        actionType = StructuredActionType.OpenTodoPage,
                        priority = 3,
                    ),
                    priority = 3,
                    isBlocking = false,
                )
            )
        }

        return stages.sortedBy { it.priority }
    }
}
