package com.poxiao.app.ui.orchestration

import com.poxiao.app.ui.nexus.StructuredActionPlan

/**
 * 编排执行结果：记录跨域行动包执行后的本地摘要。
 *
 * v1.30.0 Apex AG-04：只收集本地结果，不伪造 Bridge 返回的复杂数据。
 *
 * 统计规则（v1.30.0-B-05r2）：
 * - [totalSteps] / [succeededSteps] / [failedSteps] 仅统计通过 Bridge 真实执行的动作
 * - [navigationPlans] 是导航型计划，不计入成败统计，由 UI 层消费真实回调
 * - [allPlans] 包含全部计划（执行 + 导航），仅用于展示
 *
 * 禁止事项：
 * - 不伪造 executeCanonicalAction 返回的结构化结果
 * - 不进 UnifiedDomainSnapshot
 * - 不被持久化
 */
data class OrchestrationResult(
    /** 全部计划（执行 + 导航），用于 UI 展示 */
    val allPlans: List<StructuredActionPlan>,
    /** 导航型计划（由 UI 层逐条消费真实回调），不计入统计 */
    val navigationPlans: List<StructuredActionPlan>,
    /** Bridge 真实执行的总步数（不含导航） */
    val totalSteps: Int,
    /** Bridge 真实执行的成功步数 */
    val succeededSteps: Int,
    /** Bridge 真实执行的失败步数 */
    val failedSteps: Int,
    /** 失败计划 id 列表（用于稳定标识匹配，避免同名 title 误判） */
    val failedPlanIds: List<String>,
    /** 错误摘要 */
    val errorSummary: String,
    /** 执行时间戳 */
    val executedAt: Long = System.currentTimeMillis(),
    /** 编排策略标签 */
    val strategy: String = "balanced",
    /** 触发原因 */
    val triggerReason: String = "",
) {
    /** 是否全部成功（仅计算 Bridge 执行的动作） */
    val isAllSucceeded: Boolean get() = failedSteps == 0 && totalSteps > 0

    /** 供 UI 展示的短摘要 */
    val summaryText: String
        get() {
            val navCount = navigationPlans.size
            val failedNames = allPlans.filter { it.id in failedPlanIds }.map { it.title }
            val execPart = when {
                totalSteps == 0 && navCount == 0 -> "无行动项"
                totalSteps == 0 -> "已规划 $navCount 项导航"
                isAllSucceeded -> "全部 $succeededSteps 步已完成"
                else -> "$succeededSteps/$totalSteps 步成功" +
                    if (failedNames.isNotEmpty()) "，${failedNames.joinToString("、")} 未完成" else ""
            }
            return if (navCount > 0 && totalSteps > 0) "$execPart · $navCount 项导航" else execPart
        }

    companion object {
        /** 空结果（用于未执行状态）。 */
        val empty = OrchestrationResult(
            allPlans = emptyList(),
            navigationPlans = emptyList(),
            totalSteps = 0,
            succeededSteps = 0,
            failedSteps = 0,
            failedPlanIds = emptyList(),
            errorSummary = "",
        )
    }
}
