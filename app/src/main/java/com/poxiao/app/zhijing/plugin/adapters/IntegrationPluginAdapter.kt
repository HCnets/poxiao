package com.poxiao.app.zhijing.plugin.adapters

import com.poxiao.app.todo.TodoTask
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.zhijing.integration.HomeBridge
import com.poxiao.app.zhijing.integration.ReportBridge
import com.poxiao.app.zhijing.integration.planItemToFocusSession
import com.poxiao.app.zhijing.integration.toTodoTask
import com.poxiao.app.zhijing.plugin.api.EvidenceSnapshot
import com.poxiao.app.zhijing.plugin.api.FocusLaunch
import com.poxiao.app.zhijing.plugin.api.IntegrationPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginContext
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginIds
import java.time.LocalDate

/**
 * [IntegrationPlugin] 的默认适配器。
 *
 * 首页/日报/待办/专注逻辑直接调用现有纯函数桥接：
 * [HomeBridge]、[ReportBridge] 以及 TodoFocusBridge 的顶层扩展函数；
 * 本类只做插件 DTO ↔ 具体服务结果类型的转换。
 */
class IntegrationPluginAdapter(
    private val examWeightSync: suspend (String?) -> Int = { 0 },
) : IntegrationPlugin, ZhijingPlugin {

    override val id: String = ZhijingPluginIds.INTEGRATION
    override val version: String = ZhijingPluginIds.defaultVersion
    override val dependencies: Set<String> = ZhijingPluginIds.dependencies.getValue(id)

    override suspend fun initialize(context: ZhijingPluginContext) = Unit

    override fun dispose() = Unit

    override fun todayThreeThings(plan: DailyPlan): List<String> =
        HomeBridge.buildTodayThreeThings(plan)

    override fun homeSummary(evidence: EvidenceSnapshot, today: LocalDate): String =
        HomeBridge.buildHomeSummary(evidence.toServiceEvidence(), today)

    override fun reportMarkdown(today: DailyPlan?, evidence: EvidenceSnapshot?): String =
        ReportBridge.buildMarkdown(today, evidence?.toServiceEvidence())

    override fun todoDraft(item: PlanItem, today: LocalDate): TodoTask =
        item.toTodoTask(today)

    override fun focusLaunch(
        item: PlanItem,
        boundTaskTitle: String?,
        autoStart: Boolean,
    ): FocusLaunch {
        val params = planItemToFocusSession(
            planItem = item,
            boundTaskTitle = boundTaskTitle,
            autoStart = autoStart,
        )
        return FocusLaunch(
            presetTitle = params.presetTitle,
            presetSeconds = params.presetSeconds,
            leftSeconds = params.leftSeconds,
            running = params.running,
            boundTask = params.boundTask,
            autoNext = params.autoNext,
            sourceItemId = params.sourceItemId,
            sourcePlanDate = params.sourcePlanDate,
        )
    }

    override suspend fun syncExamWeights(courseName: String?): Result<Int> = runCatching {
        examWeightSync(courseName?.trim()?.takeIf { it.isNotEmpty() })
    }
}

private fun EvidenceSnapshot.toServiceEvidence(): ZhijingService.EvidenceResult =
    ZhijingService.EvidenceResult(
        target = target,
        cards = cards,
        coverage = coverage,
        averageMastery = averageMastery,
        todayDone = todayDone,
        todayTotal = todayTotal,
        streakDays = streakDays,
    )
