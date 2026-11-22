package com.poxiao.app.zhijing.plugin.api

import com.poxiao.app.todo.TodoTask
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.PlanItem
import java.time.LocalDate

/** 番茄钟启动参数；刻意不复用 integration 包里的具体类型。 */
data class FocusLaunch(
    val presetTitle: String,
    val presetSeconds: Int,
    val leftSeconds: Int,
    val running: Boolean,
    val boundTask: String,
    val autoNext: Boolean,
    val sourceItemId: String,
    val sourcePlanDate: LocalDate,
)

/**
 * 跨模块整合门面：首页摘要、日报 Markdown、待办草稿、专注参数、真题权重同步。
 *
 * 所有文本/映射逻辑复用现有 HomeBridge / ReportBridge / TodoFocusBridge 的纯函数，
 * 适配器只做类型转换，不重写业务。
 */
interface IntegrationPlugin {

    /** 首页"今天只做三件事"，最多 3 条。 */
    fun todayThreeThings(plan: DailyPlan): List<String>

    /** 首页摘要文本；[evidence] 使用插件 DTO。 */
    fun homeSummary(
        evidence: EvidenceSnapshot,
        today: LocalDate = LocalDate.now(),
    ): String

    /** 日报 Markdown；两个数据源都可为空。 */
    fun reportMarkdown(
        today: DailyPlan?,
        evidence: EvidenceSnapshot?,
    ): String

    /** 计划项 → 现有待办模型（纯数据）。 */
    fun todoDraft(
        item: PlanItem,
        today: LocalDate = LocalDate.now(),
    ): TodoTask

    /** 计划项 → 番茄钟启动参数。 */
    fun focusLaunch(
        item: PlanItem,
        boundTaskTitle: String? = null,
        autoStart: Boolean = true,
    ): FocusLaunch

    /**
     * 把真题考点频次同步为考试目标的卡片权重。
     *
     * [courseName] 为空时同步全部课程。
     */
    suspend fun syncExamWeights(courseName: String? = null): Result<Int>
}
