package com.poxiao.app.ui.reactor

import com.poxiao.app.ui.nexus.AgentAlert
import com.poxiao.app.ui.nexus.AgentBriefing
import com.poxiao.app.ui.nexus.StructuredActionPlan

// ── Reactor 编排模式 ─────────────────────────────────────────────────

/**
 * Reactor 运行模式：决定当前编排策略。
 *
 * 设计意图：
 * - 正常推进时用 Normal
 * - 状态异常时动态切换到 Replan / Fallback / Sprint
 * - 模式选择完全基于 UnifiedDomainSnapshot 派生信号，不做主观猜测
 */
enum class ReactorMode(val label: String) {
    /** 正常推进：按既定优先级执行 */
    Normal("正常推进"),
    /** 动态重排：状态变化后重新排序 */
    Replan("动态重排"),
    /** 保底救火：严重异常时只做最关键的事 */
    Fallback("保底救火"),
    /** 战役冲刺：考试周等高压场景 */
    Sprint("战役冲刺"),
}

// ── 重排原因 ─────────────────────────────────────────────────────

/**
 * 触发重排的原因：来自真实状态信号，不做主观判断。
 */
sealed class ReactorReplanReason {
    abstract val description: String

    /** 待办积压明显升高 */
    data class TodoBacklogSurge(val count: Int) : ReactorReplanReason() {
        override val description get() = "待办积压升至 $count 项"
    }

    /** 复习逾期明显恶化 */
    data class ReviewOverdueWorsened(val overdueCount: Int) : ReactorReplanReason() {
        override val description get() = "复习逾期 $overdueCount 项"
    }

    /** 专注连续中断 */
    data class FocusGap(val daysSinceLastFocus: Int) : ReactorReplanReason() {
        override val description get() = "已 $daysSinceLastFocus 天未专注"
    }

    /** 活跃工作流卡住 */
    data class WorkflowStuck(val workflowTitle: String) : ReactorReplanReason() {
        override val description get() = "工作流「$workflowTitle」卡住"
    }

    /** 考试压力明显抬升 */
    data class ExamPressure(val examCount: Int) : ReactorReplanReason() {
        override val description get() = "考试压力升高，$examCount 项待处理"
    }

    /** 复习冲刺需求 */
    data class SprintNeeded(val reviewCount: Int) : ReactorReplanReason() {
        override val description get() = "复习冲刺需求，$reviewCount 项待复习"
    }

    /** 课程/考试密度升高：今日课次偏高或本周考试/作业事件集中 */
    data class CourseExamDensity(
        val todayCourseCount: Int,
        val highDensityDays: Int,
        val upcomingPressureEventCount: Int,
        val highPressureEventDays: Int,
    ) : ReactorReplanReason() {
        override val description get() = buildString {
            append("今日 $todayCourseCount 节课")
            if (upcomingPressureEventCount > 0) append("，近 7 天 $upcomingPressureEventCount 项考试/作业")
            if (highPressureEventDays > 0) append("，$highPressureEventDays 天多事件重叠")
        }
    }

    /** v1.30.0 Apex CI-05：校园空间建议 */
    data class CampusSpaceSuggestion(
        val suggestionText: String,
        val hasFocusSuggestion: Boolean,
        val hasDiningSuggestion: Boolean,
    ) : ReactorReplanReason() {
        override val description get() = suggestionText
    }
}

// ── 保底模式 ─────────────────────────────────────────────────────

/**
 * 保底救火模式下的执行策略。
 */
enum class ReactorFallbackMode(val label: String) {
    /** 只做最高优先级的一件事 */
    SingleFocus("聚焦一件事"),
    /** 只清逾期复习 */
    ClearOverdue("清理逾期"),
    /** 只推工作流 */
    PushWorkflow("推进工作流"),
    /** 只做待办 */
    ClearTodos("清理待办"),
}

// ── Reactor 编排阶段 ─────────────────────────────────────────────

/**
 * 编排计划中的一个阶段：对应一条可执行的动作。
 *
 * 设计意图：
 * - 映射回现有 StructuredActionPlan，不新建平行动作模型
 * - 支持排序和依赖
 */
data class ReactorStage(
    val id: String,
    val title: String,
    val description: String,
    val actionPlan: StructuredActionPlan,
    val priority: Int,
    val isBlocking: Boolean = false,
    val estimatedMinutes: Int? = null,
)

// ── Reactor 编排计划 ─────────────────────────────────────────────

/**
 * Reactor 编排计划：由 ReactorPlanningEngine 从 UnifiedDomainSnapshot 生成。
 *
 * 设计意图：
 * - 输出映射回现有 AgentBriefing + AgentAlert + StructuredActionPlan
 * - 不新建平行摘要模型
 * - 支持动态重排和保底救火
 */
data class ReactorPlan(
    val mode: ReactorMode,
    val briefing: AgentBriefing,
    val alerts: List<AgentAlert>,
    val stages: List<ReactorStage>,
    val replanReasons: List<ReactorReplanReason>,
    val fallbackMode: ReactorFallbackMode? = null,
    val sprintContext: SprintContext? = null,
)

// ── 冲刺上下文 ─────────────────────────────────────────────────────

/**
 * 战役冲刺模式下的上下文信息。
 */
data class SprintContext(
    val sprintTitle: String,
    val targetExamName: String? = null,
    val daysUntilExam: Int? = null,
    val recommendedReviewItems: List<String> = emptyList(),
    val recommendedFocusMinutes: Int = 0,
)
