package com.poxiao.app.ui.reactor

/**
 * 黑板式信号中枢：各域标准信号的统一聚合面。
 *
 * 设计意图：
 * - 在 [SignalSnapshot] 之上建立统一聚合层
 * - 让上层消费者（Reactor、简报、预警）共享同一份信号理解，不再各自拼装
 * - 不可变、可比较、可被多个消费者安全共享
 * - 不绕过 WorkflowCenterScreen → snapshot → signal 的现行主链
 *
 * 层级关系：
 * - 原始标准信号层：[SignalSnapshot]（由 [DomainSignalMapper] 从快照派生）
 * - 黑板中枢层：[SignalBlackboard]（本对象，聚合 + 派生摘要）
 * - 控制壳层：[ControlShell]（信号抑制/优先级收敛）
 * - 消费方层：Reactor / 简报 / 预警（从黑板或控制壳读取）
 *
 * v1.25.0 Relay：黑板中枢正式成立。
 */
internal data class SignalBlackboard(
    /** 原始标准信号快照 */
    val signals: SignalSnapshot,
    /** 有活跃信号的域数量 */
    val activeSignalCount: Int,
    /** 全局最高严重度 */
    val highestSeverity: SignalSeverity,
    /** 当前最紧急的域信号名称（用于简报 headline） */
    val primaryDomainName: String,
    /** 当前最紧急域的摘要描述（用于简报 body） */
    val primaryDomainSummary: String,
) {
    companion object {
        /**
         * 从 [SignalSnapshot] 聚合生成黑板。
         * 纯函数，无副作用，每次调用结果一致。
         */
        fun from(signals: SignalSnapshot): SignalBlackboard {
            val activeCount = listOf(
                signals.todoBacklog.isActive,
                signals.reviewPressure.isActive,
                signals.workflowBlock.isActive,
                signals.focusGap.isActive,
                signals.courseExamDensity.isActive,
                signals.campusSpace.isActive,
            ).count { it }

            val highest = listOf(
                signals.todoBacklog.severity,
                signals.reviewPressure.severity,
                signals.workflowBlock.severity,
                signals.focusGap.severity,
                signals.courseExamDensity.severity,
                signals.campusSpace.severity,
            ).maxByOrNull { it.ordinal } ?: SignalSeverity.None

            val primary = determinePrimary(signals)

            return SignalBlackboard(
                signals = signals,
                activeSignalCount = activeCount,
                highestSeverity = highest,
                primaryDomainName = primary.first,
                primaryDomainSummary = primary.second,
            )
        }

        /**
         * 确定当前最紧急的域。
         * 优先级：Critical > Warning，同级内按域重要度排序（复习 > 待办 > 工作流 > 专注 > 课表 > 校园）。
         */
        private fun determinePrimary(signals: SignalSnapshot): Pair<String, String> {
            // Critical 级域优先
            if (signals.reviewPressure.severity == SignalSeverity.Critical) {
                return "复习压力" to "复习逾期 ${signals.reviewPressure.overdueCount} 项"
            }
            if (signals.todoBacklog.severity == SignalSeverity.Critical) {
                return "待办积压" to "待办 ${signals.todoBacklog.pendingCount} 项"
            }
            if (signals.focusGap.severity == SignalSeverity.Critical) {
                return "专注中断" to "已 ${signals.focusGap.daysSinceLastFocus} 天未专注"
            }

            // Warning 级域
            if (signals.reviewPressure.isActive) {
                return "复习压力" to "复习逾期 ${signals.reviewPressure.overdueCount} 项"
            }
            if (signals.todoBacklog.isActive) {
                return "待办积压" to "待办 ${signals.todoBacklog.pendingCount} 项"
            }
            if (signals.workflowBlock.isActive) {
                return "工作流阻塞" to "${signals.workflowBlock.stuckCount} 个工作流失败"
            }
            if (signals.focusGap.isActive) {
                return "专注中断" to "已 ${signals.focusGap.daysSinceLastFocus} 天未专注"
            }
            if (signals.courseExamDensity.isActive) {
                return "课程/考试密度" to "今日 ${signals.courseExamDensity.todayCourseCount} 节课"
            }
            if (signals.campusSpace.isActive) {
                return "校园空间" to signals.campusSpace.suggestionText
            }

            return "状态正常" to ""
        }
    }
}
