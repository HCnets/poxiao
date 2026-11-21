package com.poxiao.app.ui.reactor

import com.poxiao.app.ui.nexus.AgentAlert
import com.poxiao.app.ui.nexus.AgentBriefing
import com.poxiao.app.ui.nexus.AgentGoal
import com.poxiao.app.ui.nexus.AgentGoalType
import com.poxiao.app.ui.nexus.AgentWeeklyReport
import com.poxiao.app.ui.nexus.StructuredActionPlan
import com.poxiao.app.ui.nexus.StructuredActionType
import com.poxiao.app.ui.unified.UnifiedDomainSnapshot
import com.poxiao.app.ui.workflow.WorkflowExecution
import com.poxiao.app.ui.workflow.WorkflowStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/**
 * Reactor 编排引擎：从 UnifiedDomainSnapshot 生成动态编排计划。
 *
 * 职责边界：
 * - 本对象只做编排调度，不内联信号检测和阶段构建逻辑
 * - 信号检测委托给 [ReactorSignalDetectors]
 * - 阶段构建委托给 [ReactorStageBuilders]
 * - 简报/预警/周报/行动卡/目标计算保留为本对象的直接实现（它们是摘要层的直接消费者）
 */
internal object ReactorPlanningEngine {

    private val dateFormatter = DateTimeFormatter.ofPattern("M月d日")
    private val weekFormatter = DateTimeFormatter.ofPattern("M月d日")

    // ═══════════════════════════════════════════════════════════════
    // 主入口：生成编排计划
    // ═══════════════════════════════════════════════════════════════

    /**
     * 兼容入口：从原始快照生成编排计划。
     *
     * v1.24.0 起内部委托给 [generatePlanFromSignals]，
     * 先通过 [DomainSignalMapper] 派生信号，再走信号化主链。
     */
    fun generatePlan(
        snapshot: UnifiedDomainSnapshot,
        goals: List<AgentGoal>,
    ): ReactorPlan {
        val signals = DomainSignalMapper.map(snapshot)
        return generatePlanFromSignals(signals, snapshot, goals)
    }

    /**
     * 信号化正式入口：从 [SignalSnapshot] 生成编排计划。
     *
     * v1.24.0 正式主链，v1.25.0 引入黑板中枢 + 控制壳：
     * 1. 构建 [SignalBlackboard]（黑板中枢层）
     * 2. 通过 [ControlShell] 生成 [ControlledSignals]（控制壳层）
     * 3. 信号检测委托给 [ReactorSignalDetectors.detectReplanReasonsFromSignals]
     * 4. 简报/预警/周报/行动卡保留为本对象的直接实现
     *
     * 黑板 + 控制壳在此路径中被真实构建和消费。
     */
    fun generatePlanFromSignals(
        signals: SignalSnapshot,
        snapshot: UnifiedDomainSnapshot,
        goals: List<AgentGoal>,
    ): ReactorPlan {
        return ReactorProfiler.measure("generatePlanFromSignals") {
            // ── 黑板中枢层：聚合标准信号 ──
            val blackboard = SignalBlackboard.from(signals)

            // ── 控制壳层：信号抑制与优先级收敛 ──
            val controlled = ControlShell.process(blackboard)

            // ── 简报：从黑板读取主域摘要 + 从 snapshot 读取结构数据 ──
            val briefing = buildBriefing(snapshot, goals, blackboard)

            // ── 预警：从 snapshot 生成，受控制壳抑制 ──
            val rawAlerts = buildAlerts(snapshot, controlled)

            // v1.30.0 Apex SB-05：Reactor 消费考试密度/学业压力信号，生成 StudyBattle 提醒
            val alertsWithCourseExam = if (signals.courseExamDensity.isActive) {
                val suppressed = controlled?.suppressedSignals?.toSet() ?: emptySet()
                val ceLevel = when (signals.courseExamDensity.severity) {
                    SignalSeverity.Critical -> com.poxiao.app.ui.nexus.AgentAlertLevel.Critical
                    else -> com.poxiao.app.ui.nexus.AgentAlertLevel.Warning
                }
                if (ceLevel != com.poxiao.app.ui.nexus.AgentAlertLevel.Warning || "courseExamDensity" !in suppressed) {
                    rawAlerts + com.poxiao.app.ui.nexus.AgentAlert(
                        id = "alert_course_exam_density",
                        level = ceLevel,
                        title = "考试/课程压力",
                        description = "今日 ${signals.courseExamDensity.todayCourseCount} 节课，本周高密度 ${signals.courseExamDensity.highDensityDays} 天，未来 7 天 ${signals.courseExamDensity.upcomingPressureEventCount} 项事件",
                        suggestedAction = "前往作战板查看备考建议",
                        targetPage = "WorkflowCenterScreen",
                    )
                } else {
                    rawAlerts
                }
            } else {
                rawAlerts
            }

            // v1.30.0 Apex CI-05：Reactor 消费校园空间信号，生成空间建议预警
            val alerts = if (signals.campusSpace.isActive) {
                val suppressed = controlled?.suppressedSignals?.toSet() ?: emptySet()
                if ("campusSpace" !in suppressed) {
                    alertsWithCourseExam + com.poxiao.app.ui.nexus.AgentAlert(
                        id = "alert_campus_space",
                        level = com.poxiao.app.ui.nexus.AgentAlertLevel.Warning,
                        title = "校园空间建议",
                        description = signals.campusSpace.suggestionText,
                        suggestedAction = "查看校园地图或服务",
                        targetPage = "WorkflowCenterScreen",
                    )
                } else {
                    alertsWithCourseExam
                }
            } else {
                alertsWithCourseExam
            }

            // ── 信号检测：从标准信号检测重排原因 ──
            val replanReasons = ReactorSignalDetectors.detectReplanReasonsFromSignals(signals)

            val mode = ReactorStageBuilders.selectMode(snapshot, replanReasons)
            val fallbackMode = if (mode == ReactorMode.Fallback) ReactorStageBuilders.selectFallbackMode(snapshot) else null
            val sprintContext = if (mode == ReactorMode.Sprint) ReactorStageBuilders.buildSprintContext(snapshot, replanReasons) else null

            val stages = when (mode) {
                ReactorMode.Normal -> ReactorStageBuilders.buildNormalStages(snapshot, alerts, briefing.suggestions)

                ReactorMode.Replan -> ReactorStageBuilders.buildReplanStages(snapshot, alerts, briefing.suggestions, replanReasons)

                ReactorMode.Fallback -> ReactorStageBuilders.buildFallbackStages(snapshot, fallbackMode!!)
                ReactorMode.Sprint -> ReactorStageBuilders.buildSprintStages(snapshot, sprintContext!!)
            }

            ReactorPlan(
                mode = mode,
                briefing = briefing,
                alerts = alerts,
                stages = stages,
                replanReasons = replanReasons,
                fallbackMode = fallbackMode,
                sprintContext = sprintContext,
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // 今日简报生成
    // ═══════════════════════════════════════════════════════════════

    /**
     * 今日简报生成（兼容入口）。
     * v1.25.0 起由 [buildBriefing] 带 blackboard 参数的重载替代。
     */
    fun buildBriefing(
        snapshot: UnifiedDomainSnapshot,
        goals: List<AgentGoal>,
    ): AgentBriefing {
        return buildBriefing(snapshot, goals, null)
    }

    /**
     * 今日简报生成（黑板感知入口）。
     *
     * v1.25.0：当 blackboard 非空时，headline 优先使用黑板的 primaryDomainSummary。
     * v1.26.0：读取 [ChangePropagator.lastChangeSummary]，将最近变化摘要附加到简报。
     * 这是"感知"而非"夺权"——briefing 只读取变化信息，不据此改变编排决策。
     */
    fun buildBriefing(
        snapshot: UnifiedDomainSnapshot,
        goals: List<AgentGoal>,
        blackboard: SignalBlackboard?,
    ): AgentBriefing {
        val today = LocalDate.now()
        val todoSummary = buildTodoSummary(snapshot.todoTasks)
        val focusSummary = buildFocusSummary(snapshot.weekFocusMinutes, goals)
        val reviewSummary = buildReviewSummary(snapshot.reviewItems)
        val workflowSummary = buildWorkflowSummary(snapshot.activeWorkflows)
        val suggestions = buildSuggestions(snapshot.todoTasks, snapshot.reviewItems, goals, snapshot.activeWorkflows)

        // v1.30.0 Apex SB-05 + CI-05：Reactor 消费考试密度/校园空间信号，生成学习建议
        val enrichedSuggestions = if (blackboard?.signals != null) {
            val extra = mutableListOf<String>()
            if (blackboard.signals.courseExamDensity.isActive) {
                extra.add("今日课业繁重，建议优先安排专注时间")
            }
            if (blackboard.signals.reviewPressure.overdueCount >= 3) {
                extra.add("复习积压 ${blackboard.signals.reviewPressure.overdueCount} 项，建议制定冲刺计划")
            }
            if (blackboard.signals.campusSpace.isActive) {
                extra.add(blackboard.signals.campusSpace.suggestionText)
            }
            suggestions + extra.take(3)
        } else {
            suggestions
        }

        // v1.25.0：黑板 headline
        val headline = if (blackboard != null && blackboard.highestSeverity != SignalSeverity.None) {
            "${blackboard.primaryDomainName}：${blackboard.primaryDomainSummary}"
        } else {
            null
        }

        // v1.26.0：读取最近一次快照变化摘要（感知，不改变编排决策）
        val changeSummary = ChangePropagator.lastChangeSummary
        val lastChangeText = changeSummary?.summaryText?.takeIf { it.isNotBlank() }

        return AgentBriefing(
            date = today.format(dateFormatter),
            todoSummary = todoSummary,
            focusSummary = focusSummary,
            reviewSummary = reviewSummary,
            workflowSummary = workflowSummary,
            suggestions = enrichedSuggestions,
            headline = headline,
            lastChangeSummary = lastChangeText,
        )
    }

    private fun buildTodoSummary(todos: List<com.poxiao.app.todo.TodoTask>): String {
        val pending = todos.count { !it.done }
        val highPriority = todos.firstOrNull { !it.done && it.priority == com.poxiao.app.todo.TodoPriority.High }
        return when {
            pending == 0 -> "待办清零，状态良好"
            highPriority != null -> "待办 $pending 项，优先：${highPriority.title}"
            else -> "待办 $pending 项"
        }
    }

    private fun buildFocusSummary(weekMinutes: Int, goals: List<AgentGoal>): String {
        val focusGoal = goals.firstOrNull { it.type == AgentGoalType.WeeklyFocusMinutes }
        return when {
            focusGoal == null -> "本周专注 $weekMinutes 分钟"
            weekMinutes >= focusGoal.targetValue -> "周专注 $weekMinutes 分钟，已达成目标"
            else -> "周专注 $weekMinutes 分钟，差 ${focusGoal.targetValue - weekMinutes} 分钟达标"
        }
    }

    private fun buildReviewSummary(reviewItems: List<com.poxiao.app.review.ReviewItem>): String {
        val now = System.currentTimeMillis()
        val pending = reviewItems.filter { it.nextReviewAt <= now }
        val urgent = pending.minByOrNull { it.nextReviewAt }
        return when {
            pending.isEmpty() -> "复习无积压"
            urgent != null -> "复习 ${pending.size} 项，${urgent.noteTitle} 最紧急"
            else -> "复习 ${pending.size} 项待处理"
        }
    }

    private fun buildWorkflowSummary(workflows: List<WorkflowExecution>): String {
        val active = workflows.count { it.status == WorkflowStatus.Running }
        val waitingForUser = workflows.count {
            it.status == WorkflowStatus.Running && it.currentStep?.status == WorkflowStatus.Pending
        }
        return when {
            active > 0 && waitingForUser > 0 -> "工作流 $active 个执行中，$waitingForUser 个等待操作"
            active > 0 -> "工作流 $active 个执行中"
            else -> "无活跃工作流"
        }
    }

    private fun buildSuggestions(
        todos: List<com.poxiao.app.todo.TodoTask>,
        reviewItems: List<com.poxiao.app.review.ReviewItem>,
        goals: List<AgentGoal>,
        workflows: List<WorkflowExecution>,
    ): List<String> {
        val suggestions = mutableListOf<String>()

        val highPriority = todos.firstOrNull { !it.done && it.priority == com.poxiao.app.todo.TodoPriority.High }
        if (highPriority != null) {
            suggestions.add("高优先待办「${highPriority.title}」建议优先处理")
        }

        val now = System.currentTimeMillis()
        val urgentReview = reviewItems.filter { it.nextReviewAt <= now }.minByOrNull { it.nextReviewAt }
        if (urgentReview != null) {
            suggestions.add("${urgentReview.noteTitle} 复习窗口即将到期")
        }

        val focusGoal = goals.firstOrNull { it.type == AgentGoalType.WeeklyFocusMinutes }
        if (focusGoal != null && !focusGoal.isAchieved) {
            suggestions.add("周专注目标还差 ${focusGoal.deviation} 分钟")
        }

        val activeWf = workflows.firstOrNull { it.status == WorkflowStatus.Running }
        if (activeWf != null) {
            suggestions.add("工作流「${activeWf.intent.title}」第 ${activeWf.currentStepIndex + 1} 步待执行")
        }

        return suggestions.take(3)
    }

    // ═══════════════════════════════════════════════════════════════
    // 风险预警生成
    // ═══════════════════════════════════════════════════════════════

    /**
     * 风险预警生成（兼容入口）。
     * v1.25.0 起由 [buildAlerts] 带 controlled 参数的重载替代。
     */
    fun buildAlerts(snapshot: UnifiedDomainSnapshot): List<AgentAlert> {
        return buildAlerts(snapshot, null)
    }

    /**
     * 风险预警生成（控制壳感知入口）。
     *
     * v1.25.0：suppression 只屏蔽 Warning 级预警，不屏蔽 Critical 级预警。
     * 即使某域被控制壳抑制，如果该域的预警自身是 Critical 级别，仍然直通。
     */
    fun buildAlerts(snapshot: UnifiedDomainSnapshot, controlled: ControlledSignals?): List<AgentAlert> {
        val alerts = mutableListOf<AgentAlert>()
        val suppressed = controlled?.suppressedSignals?.toSet() ?: emptySet()

        // 待办积压预警
        val pendingCount = snapshot.pendingTodoCount
        if (pendingCount >= 10) {
            val level = if (pendingCount >= 20) com.poxiao.app.ui.nexus.AgentAlertLevel.Critical else com.poxiao.app.ui.nexus.AgentAlertLevel.Warning
            if (level == com.poxiao.app.ui.nexus.AgentAlertLevel.Critical || "todoBacklog" !in suppressed) {
                alerts.add(
                    AgentAlert(
                        id = "alert_todo_backlog",
                        level = level,
                        title = "待办积压",
                        description = "当前有 $pendingCount 项待办未完成",
                        suggestedAction = "前往待办页处理高优先任务",
                        targetPage = "TodoScreen",
                    )
                )
            }
        }

        // 专注中断预警
        val daysSinceLastFocus = snapshot.daysSinceLastFocus
        if (daysSinceLastFocus >= 2) {
            val level = if (daysSinceLastFocus >= 3) com.poxiao.app.ui.nexus.AgentAlertLevel.Critical else com.poxiao.app.ui.nexus.AgentAlertLevel.Warning
            if (level == com.poxiao.app.ui.nexus.AgentAlertLevel.Critical || "focusGap" !in suppressed) {
                alerts.add(
                    AgentAlert(
                        id = "alert_focus_gap",
                        level = level,
                        title = "专注中断",
                        description = "已 ${daysSinceLastFocus} 天未专注",
                        suggestedAction = "开始一个番茄钟",
                        targetPage = "PomodoroScreen",
                    )
                )
            }
        }

        // 复习积压预警
        val now = System.currentTimeMillis()
        val overdueReviews = snapshot.reviewItems.filter { it.nextReviewAt < now }
        if (overdueReviews.isNotEmpty()) {
            val mostOverdue = overdueReviews.minByOrNull { it.nextReviewAt }!!
            val overdueDays = ((now - mostOverdue.nextReviewAt) / 86400000L).toInt()
            if (overdueDays >= 1) {
                val level = if (overdueDays >= 3) com.poxiao.app.ui.nexus.AgentAlertLevel.Critical else com.poxiao.app.ui.nexus.AgentAlertLevel.Warning
                if (level == com.poxiao.app.ui.nexus.AgentAlertLevel.Critical || "reviewPressure" !in suppressed) {
                    alerts.add(
                        AgentAlert(
                            id = "alert_review_overdue",
                            level = level,
                            title = "复习积压",
                            description = "${mostOverdue.noteTitle} 已逾期 $overdueDays 天",
                            suggestedAction = "前往复习计划处理逾期项",
                            targetPage = "ReviewPlannerScreen",
                        )
                    )
                }
            }
        }

        return alerts.sortedByDescending { it.level.priority }
    }

    // ═══════════════════════════════════════════════════════════════
    // 周报生成
    // ═══════════════════════════════════════════════════════════════

    fun buildWeeklyReport(
        snapshot: UnifiedDomainSnapshot,
        alerts: List<AgentAlert>,
    ): AgentWeeklyReport {
        val today = LocalDate.now()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekEnd = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        val weekLabel = "${weekStart.format(weekFormatter)} - ${weekEnd.format(weekFormatter)}"

        val totalCompletedTodos = snapshot.todoTasks.count { it.done }
        val totalFocusMinutes = snapshot.weekFocusMinutes
        val weekStartMillis = weekStart.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val completedWorkflows = snapshot.historyWorkflows.count {
            it.status == WorkflowStatus.Completed && it.updatedAt >= weekStartMillis
        }

        val risks = mutableListOf<String>()
        if (totalFocusMinutes < 300) risks.add("本周专注不足，建议增加专注时长")
        if (alerts.isNotEmpty()) risks.add("当前有 ${alerts.size} 项风险预警未处理")
        if (completedWorkflows == 0) risks.add("本周未完成任何工作流")

        return AgentWeeklyReport(
            weekLabel = weekLabel,
            totalCompletedTodos = totalCompletedTodos,
            totalFocusMinutes = totalFocusMinutes,
            completedWorkflows = completedWorkflows,
            vocabWordsReviewed = snapshot.learnedVocabCount,
            risks = alerts,
            nextWeekSuggestions = risks.take(3),
        )
    }

    // ═══════════════════════════════════════════════════════════════
    // 目标值计算
    // ═══════════════════════════════════════════════════════════════

    fun computeGoalCurrentValue(
        goal: AgentGoal,
        snapshot: UnifiedDomainSnapshot,
    ): Int {
        return when (goal.type) {
            AgentGoalType.WeeklyFocusMinutes -> snapshot.weekFocusMinutes
            AgentGoalType.ReviewProgress -> {
                snapshot.reviewItems.count { it.stageIndex > 0 || it.reviewCount > 0 }
            }
            AgentGoalType.VocabProgress -> snapshot.learnedVocabCount
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // 行动卡生成
    // ═══════════════════════════════════════════════════════════════

    fun buildActionPlans(
        alerts: List<AgentAlert>,
        briefing: AgentBriefing,
    ): List<StructuredActionPlan> {
        val plans = mutableListOf<StructuredActionPlan>()

        alerts.forEach { alert ->
            when {
                alert.id.contains("todo") -> plans.add(
                    StructuredActionPlan(
                        id = "action_todo_${alert.id}",
                        title = "前往待办页处理积压",
                        description = alert.description,
                        actionType = StructuredActionType.OpenTodoPage,
                        priority = alert.level.priority,
                    )
                )
                alert.id.contains("focus") -> plans.add(
                    StructuredActionPlan(
                        id = "action_focus_${alert.id}",
                        title = "开始专注",
                        description = alert.description,
                        actionType = StructuredActionType.StartFocus,
                        priority = alert.level.priority,
                        payload = mapOf("duration" to "25", "task" to "日常专注"),
                    )
                )
                alert.id.contains("review") -> plans.add(
                    StructuredActionPlan(
                        id = "action_review_${alert.id}",
                        title = "前往复习计划处理逾期",
                        description = alert.description,
                        actionType = StructuredActionType.OpenReviewPage,
                        priority = alert.level.priority,
                    )
                )
            }
        }

        briefing.suggestions.forEachIndexed { index, suggestion ->
            if (plans.size >= 5) return@forEachIndexed
            val classified = classifySuggestionToAction(index, suggestion)
            if (classified != null) plans.add(classified)
        }

        return plans.sortedByDescending { it.priority }
    }

    private fun classifySuggestionToAction(index: Int, suggestion: String): StructuredActionPlan? {
        return when {
            suggestion.contains("高优先待办") -> StructuredActionPlan(
                id = "action_suggestion_$index",
                title = "前往待办页处理高优先任务",
                description = suggestion,
                actionType = StructuredActionType.OpenTodoPage,
                priority = 1,
            )
            suggestion.contains("复习窗口") || suggestion.contains("复习") -> StructuredActionPlan(
                id = "action_suggestion_$index",
                title = "前往复习计划",
                description = suggestion,
                actionType = StructuredActionType.OpenReviewPage,
                priority = 1,
            )
            suggestion.contains("专注目标") -> StructuredActionPlan(
                id = "action_suggestion_$index",
                title = "开始专注",
                description = suggestion,
                actionType = StructuredActionType.StartFocus,
                priority = 0,
                payload = mapOf("duration" to "25", "task" to "目标冲刺"),
            )
            suggestion.contains("工作流") -> null
            else -> null
        }
    }
}
