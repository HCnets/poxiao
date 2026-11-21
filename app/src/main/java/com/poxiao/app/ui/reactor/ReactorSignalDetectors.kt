package com.poxiao.app.ui.reactor

import com.poxiao.app.ui.unified.UnifiedDomainSnapshot

/**
 * Reactor 信号检测器。
 *
 * 提供两个入口：
 * - [detectReplanReasons]：从原始快照检测（兼容入口）
 * - [detectReplanReasonsFromSignals]：从标准信号检测（v1.24.0 正式入口）
 *
 * 判定阈值在本检测器中定义，不在信号模型中。
 * 信号模型只携带元数据，判定逻辑由消费方负责。
 */
internal object ReactorSignalDetectors {

    // ── 判定阈值 ──
    // 这些阈值定义"什么信号值触发什么重排原因"，属于消费方逻辑，不属于信号模型。

    /** 高重要度近到期项数 >= 此值 → ExamPressure */
    private const val EXAM_PRESSURE_THRESHOLD = 3

    /** 近 7 天到期项数 >= 此值 → SprintNeeded */
    private const val SPRINT_NEEDED_THRESHOLD = 5

    /**
     * 从原始快照检测重排原因（兼容入口）。
     * v1.24.0 起由 [detectReplanReasonsFromSignals] 替代。
     */
    fun detectReplanReasons(snapshot: UnifiedDomainSnapshot): List<ReactorReplanReason> {
        val signals = DomainSignalMapper.map(snapshot)
        return detectReplanReasonsFromSignals(signals)
    }

    /**
     * 从标准信号检测重排原因（v1.24.0 正式入口）。
     *
     * 读取 [SignalSnapshot] 中的元数据字段，由本检测器定义触发阈值。
     * v1.25.0 标准化后，判定逻辑从信号模型移入本检测器。
     */
    fun detectReplanReasonsFromSignals(signals: SignalSnapshot): List<ReactorReplanReason> {
        val reasons = mutableListOf<ReactorReplanReason>()

        // 待办积压
        if (signals.todoBacklog.isActive) {
            reasons.add(ReactorReplanReason.TodoBacklogSurge(signals.todoBacklog.pendingCount))
        }

        // 复习逾期
        if (signals.reviewPressure.overdueCount >= 5) {
            reasons.add(ReactorReplanReason.ReviewOverdueWorsened(signals.reviewPressure.overdueCount))
        }

        // 专注中断
        if (signals.focusGap.isActive) {
            reasons.add(ReactorReplanReason.FocusGap(signals.focusGap.daysSinceLastFocus))
        }

        // 工作流阻塞
        signals.workflowBlock.stuckWorkflowTitles.forEach { title ->
            reasons.add(ReactorReplanReason.WorkflowStuck(title))
        }

        // 考试压力：高重要度近到期项数 >= 阈值
        if (signals.reviewPressure.highImportanceNearDueCount >= EXAM_PRESSURE_THRESHOLD) {
            reasons.add(ReactorReplanReason.ExamPressure(signals.reviewPressure.highImportanceNearDueCount))
        }

        // 冲刺需求：近 7 天到期项数 >= 阈值
        if (signals.reviewPressure.nearDueThisWeekCount >= SPRINT_NEEDED_THRESHOLD) {
            reasons.add(ReactorReplanReason.SprintNeeded(signals.reviewPressure.nearDueThisWeekCount))
        }

        // 课程/考试密度
        if (signals.courseExamDensity.isActive) {
            reasons.add(
                ReactorReplanReason.CourseExamDensity(
                    todayCourseCount = signals.courseExamDensity.todayCourseCount,
                    highDensityDays = signals.courseExamDensity.highDensityDays,
                    upcomingPressureEventCount = signals.courseExamDensity.upcomingPressureEventCount,
                    highPressureEventDays = signals.courseExamDensity.highPressureEventDays,
                )
            )
        }

        // v1.30.0 Apex CI-05：校园空间信号检测
        if (signals.campusSpace.isActive) {
            reasons.add(
                ReactorReplanReason.CampusSpaceSuggestion(
                    suggestionText = signals.campusSpace.suggestionText,
                    hasFocusSuggestion = signals.campusSpace.hasFocusSuggestion,
                    hasDiningSuggestion = signals.campusSpace.hasDiningSuggestion,
                )
            )
        }

        return reasons
    }
}
