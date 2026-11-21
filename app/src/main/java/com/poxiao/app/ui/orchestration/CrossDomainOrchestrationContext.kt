package com.poxiao.app.ui.orchestration

import com.poxiao.app.campus.CampusIntelligenceSnapshot
import com.poxiao.app.ui.execution.ExecutionLoopStats
import com.poxiao.app.ui.nexus.AgentBriefing
import com.poxiao.app.ui.nexus.AgentGoal
import com.poxiao.app.ui.reactor.ReactorPlan
import com.poxiao.app.ui.reactor.SignalSnapshot

/**
 * 跨域编排上下文：轻量容器，聚合编排所需的多域输入。
 *
 * v1.30.0 Apex AG-01：不起新中枢，不起新快照，生命周期在本轮编排结束后终结。
 *
 * 字段分类规则：
 * - 只读输入（R）：来自既有系统的已消费结果，编排层不写回
 * - 编排期派生（D）：由编排层在组装阶段计算，用于驱动行动包生成
 *
 * 禁止事项：
 * - 不写回 [UnifiedDomainSnapshot]
 * - 不进入全局状态
 * - 不被持久化
 */
data class CrossDomainOrchestrationContext(
    // ── 只读输入 ──

    /** R: 标准信号快照（来自 DomainSignalMapper） */
    val signals: SignalSnapshot,
    /** R: Reactor 编排计划（来自 ReactorPlanningEngine.generatePlan） */
    val reactorPlan: ReactorPlan?,
    /** R: 执行闭环统计（来自 ExecutionLoopStats.compute） */
    val executionStats: ExecutionLoopStats?,
    /** R: 当前目标列表（来自 ProactiveAgentStore） */
    val goals: List<AgentGoal> = emptyList(),
    /** R: 今日简报（来自 ReactorPlanningEngine.buildBriefing） */
    val briefing: AgentBriefing? = null,
    /** R: CampusIntelligence 聚合快照（来自 CampusIntelligenceAggregator.aggregate） */
    val campusSnapshot: CampusIntelligenceSnapshot? = null,
    /** R: 学术日报预生成内容（来自 AcademicOutputAssembler.assembleDailyReport），为空时不生成学术行动 */
    val academicReportContent: String? = null,

    // ── 编排期派生 ──

    /** D: 编排策略标签（由编排层在 assemble 时计算） */
    val orchestrationStrategy: String = "balanced",
    /** D: 编排触发原因摘要 */
    val triggerReason: String = "",
) {
    companion object {
        /** 从既有输入构建上下文（纯工厂，无副作用）。 */
        fun of(
            signals: SignalSnapshot,
            reactorPlan: ReactorPlan? = null,
            executionStats: ExecutionLoopStats? = null,
            goals: List<AgentGoal> = emptyList(),
            briefing: AgentBriefing? = null,
            campusSnapshot: CampusIntelligenceSnapshot? = null,
            academicReportContent: String? = null,
        ): CrossDomainOrchestrationContext {
            val strategy = when {
                reactorPlan?.mode == com.poxiao.app.ui.reactor.ReactorMode.Fallback -> "fallback"
                reactorPlan?.mode == com.poxiao.app.ui.reactor.ReactorMode.Sprint -> "sprint"
                signals.hasAnyActiveSignal -> "signal_driven"
                campusSnapshot != null && campusSnapshot.suggestedActions.isNotEmpty() -> "campus_aware"
                academicReportContent != null -> "academic_ready"
                else -> "balanced"
            }
            val reason = buildString {
                if (signals.hasAnyActiveSignal) {
                    append("信号活跃")
                    if (signals.reviewPressure.isActive) append("·复习压力")
                    if (signals.todoBacklog.isActive) append("·待办积压")
                }
                if (campusSnapshot != null && campusSnapshot.suggestedActions.isNotEmpty()) {
                    if (isNotEmpty()) append("，")
                    append("校园建议")
                }
                if (academicReportContent != null) {
                    if (isNotEmpty()) append("，")
                    append("学术输出就绪")
                }
                if (isEmpty()) append("周期检查")
            }
            return CrossDomainOrchestrationContext(
                signals = signals,
                reactorPlan = reactorPlan,
                executionStats = executionStats,
                goals = goals,
                briefing = briefing,
                campusSnapshot = campusSnapshot,
                academicReportContent = academicReportContent,
                orchestrationStrategy = strategy,
                triggerReason = reason,
            )
        }
    }
}
