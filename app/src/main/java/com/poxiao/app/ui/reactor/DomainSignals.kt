package com.poxiao.app.ui.reactor

/**
 * 标准域信号模型：各域的标准化信号契约。
 *
 * 设计原则：
 * - 每个信号代表一个域的健康度/压力状态
 * - 信号只携带元数据（事实），不内嵌判定逻辑（判断由消费方负责）
 * - 信号必须是不可变的、可比较的
 * - [isActive] 统一语义：severity != None
 * - 由 [DomainSignalMapper] 从 [UnifiedDomainSnapshot] 派生
 *
 * v1.25.0 标准化：
 * - 移除信号内嵌的阈值判定（hasExamPressure / hasSprintNeed），判定逻辑回归消费方
 * - 补齐跨域共享所需的摘要字段（doneCount / totalReviewCount / todayFocusMinutes / pendingWorkflowCount）
 * - 统一 isActive 语义
 * - SignalSnapshot 注释更新为正式主链口径
 */

// ═══════════════════════════════════════════════════════════════
// 待办域信号
// ═══════════════════════════════════════════════════════════════

/**
 * 待办积压信号：反映待办域的整体压力状态。
 *
 * 元数据：
 * - [pendingCount]：未完成待办数
 * - [doneCount]：已完成待办数（跨域摘要共享）
 * - [highPriorityTitle]：当前最高优先级待办标题（可空）
 * - [severity]：基于 pendingCount 的严重度
 *
 * 严重度规则：pendingCount >= 10 → Warning，>= 20 → Critical
 *
 * 当前消费方：Reactor（TodoBacklogSurge）、首页摘要
 * 预留消费方：周报、导出中心
 */
data class TodoBacklogSignal(
    val pendingCount: Int,
    val doneCount: Int,
    val highPriorityTitle: String?,
    val severity: SignalSeverity,
) {
    val isActive: Boolean get() = severity != SignalSeverity.None
}

// ═══════════════════════════════════════════════════════════════
// 复习域信号
// ═══════════════════════════════════════════════════════════════

/**
 * 复习压力信号：反映复习域的整体压力状态。
 *
 * 元数据：
 * - [overdueCount]：逾期复习项数
 * - [highImportanceNearDueCount]：高重要度（Core/Important）且 3 天内到期的项数
 * - [nearDueThisWeekCount]：7 天内到期（不含已逾期）的项数
 * - [totalReviewCount]：复习项总数（跨域摘要共享）
 * - [mostUrgentTitle]：最紧急复习项标题（可空）
 * - [severity]：基于 overdueCount / highImportanceNearDue / nearDueThisWeek 的严重度
 *
 * 严重度规则：
 * - overdueCount >= 10 → Critical
 * - overdueCount >= 5 或 highImportanceNearDue >= 3 → Warning
 * - nearDueThisWeek >= 5 → Warning
 *
 * 注意：信号只携带元数据，不内嵌判定逻辑。
 * 旧版 hasExamPressure / hasSprintNeed 已移除，判定逻辑回归消费方（ReactorSignalDetectors）。
 *
 * 当前消费方：Reactor（ReviewOverdueWorsened / ExamPressure / SprintNeeded）、首页摘要
 * 预留消费方：周报、导出中心、学习分析
 */
data class ReviewPressureSignal(
    val overdueCount: Int,
    val highImportanceNearDueCount: Int,
    val nearDueThisWeekCount: Int,
    val totalReviewCount: Int,
    val mostUrgentTitle: String?,
    val severity: SignalSeverity,
) {
    val isActive: Boolean get() = severity != SignalSeverity.None
}

// ═══════════════════════════════════════════════════════════════
// 工作流域信号
// ═══════════════════════════════════════════════════════════════

/**
 * 工作流阻塞信号：反映工作流域的健康状态。
 *
 * 元数据：
 * - [stuckWorkflowTitles]：失败工作流的标题列表
 * - [activeWorkflowCount]：活跃工作流数（跨域摘要共享）
 * - [pendingWorkflowCount]：活跃工作流中当前步骤处于 Pending 的数量（跨域摘要共享）
 * - [severity]：有失败工作流 → Warning
 *
 * 当前消费方：Reactor（WorkflowStuck）
 * 预留消费方：首页摘要、周报
 */
data class WorkflowBlockSignal(
    val stuckWorkflowTitles: List<String>,
    val activeWorkflowCount: Int,
    val pendingWorkflowCount: Int,
    val severity: SignalSeverity,
) {
    val isActive: Boolean get() = severity != SignalSeverity.None
    val stuckCount: Int get() = stuckWorkflowTitles.size
}

// ═══════════════════════════════════════════════════════════════
// 专注域信号
// ═══════════════════════════════════════════════════════════════

/**
 * 专注中断信号：反映专注域的连续性状态。
 *
 * 元数据：
 * - [daysSinceLastFocus]：距上次专注的天数
 * - [weekFocusMinutes]：本周专注分钟数（跨域摘要共享）
 * - [todayFocusMinutes]：今日专注分钟数（跨域摘要共享）
 * - [severity]：daysSinceLastFocus >= 3 → Warning，>= 7 → Critical
 *
 * 当前消费方：Reactor（FocusGap）
 * 预留消费方：首页摘要、周报、学习分析
 */
data class FocusGapSignal(
    val daysSinceLastFocus: Int,
    val weekFocusMinutes: Int,
    val todayFocusMinutes: Int,
    val severity: SignalSeverity,
) {
    val isActive: Boolean get() = severity != SignalSeverity.None
}

// ═══════════════════════════════════════════════════════════════
// 课程/考试密度信号
// ═══════════════════════════════════════════════════════════════

/**
 * 课程/考试密度信号：反映课表和考试事件的压力状态。
 *
 * 元数据：
 * - [todayCourseCount]：今日课次数
 * - [highDensityDays]：本周高密度天数（>= 4 节课/天）
 * - [upcomingPressureEventCount]：未来 7 天内考试/作业/复习事件数
 * - [highPressureEventDays]：未来 7 天内多事件重叠天数（>= 2 事件/天）
 * - [severity]：课程密度或事件密度任一触发 → Warning
 *
 * 触发规则：
 * - 今日 >= 4 节课 或 本周 >= 3 天高密度 → 课程密度触发
 * - 未来 7 天 >= 5 项事件 或 >= 2 天重叠 → 事件密度触发
 *
 * 当前消费方：Reactor（CourseExamDensity）
 * 预留消费方：首页摘要、课表页
 */
data class CourseExamDensitySignal(
    val todayCourseCount: Int,
    val highDensityDays: Int,
    val upcomingPressureEventCount: Int,
    val highPressureEventDays: Int,
    val severity: SignalSeverity,
) {
    val isActive: Boolean get() = severity != SignalSeverity.None
}

// ═══════════════════════════════════════════════════════════════
// 校园空间信号
// ═══════════════════════════════════════════════════════════════

/**
 * 校园空间信号：反映校园空间的活动状态和建议。
 *
 * v1.30.0 Apex CI-05：Reactor 消费校园空间信号生成空间建议。
 *
 * 元数据：
 * - [suggestionText]：当前时段的空间建议文本
 * - [hasHeatPoint]：当前是否有活跃热点（高热度地点）
 * - [hasFocusSuggestion]：当前是否该去专注/自习
 * - [hasDiningSuggestion]：当前是否该去用餐
 * - [severity]：取决于是否有高热度建议
 *
 * 数据来源：CampusHeatCalculator（纯时间派生，不调用外部 API）
 * 消费方：Reactor（buildBriefing / buildAlerts）
 */
data class CampusSpaceSignal(
    val suggestionText: String,
    val hasHeatPoint: Boolean,
    val hasFocusSuggestion: Boolean,
    val hasDiningSuggestion: Boolean,
    val severity: SignalSeverity,
) {
    val isActive: Boolean get() = severity != SignalSeverity.None
}

// ═══════════════════════════════════════════════════════════════
// 聚合信号快照
// ═══════════════════════════════════════════════════════════════

/**
 * 标准信号快照：从 [UnifiedDomainSnapshot] 一次性派生的全部标准信号。
 *
 * v1.24.0 起成为 Reactor 现行主链的正式输入。
 * v1.25.0 标准化后，各信号字段已补齐跨域共享所需的摘要元数据。
 *
 * 消费方：
 * - ReactorPlanningEngine.generatePlanFromSignals（编排主链）
 * - 未来：首页摘要、周报、导出中心、学习分析
 */
data class SignalSnapshot(
    val todoBacklog: TodoBacklogSignal,
    val reviewPressure: ReviewPressureSignal,
    val workflowBlock: WorkflowBlockSignal,
    val focusGap: FocusGapSignal,
    val courseExamDensity: CourseExamDensitySignal,
    val campusSpace: CampusSpaceSignal,
) {
    val hasAnyActiveSignal: Boolean get() =
        todoBacklog.isActive || reviewPressure.isActive || workflowBlock.isActive ||
            focusGap.isActive || courseExamDensity.isActive || campusSpace.isActive
}

// ═══════════════════════════════════════════════════════════════
// 信号严重度
// ═══════════════════════════════════════════════════════════════

/**
 * 信号严重度：统一的三级严重度。
 *
 * - [None]：无信号，域状态正常
 * - [Warning]：需要关注，建议调整计划
 * - [Critical]：需要立即处理，建议进入保底/冲刺模式
 *
 * 语义一致性：所有 5 类信号的 isActive 统一为 severity != None。
 */
enum class SignalSeverity {
    None,
    Warning,
    Critical,
}
