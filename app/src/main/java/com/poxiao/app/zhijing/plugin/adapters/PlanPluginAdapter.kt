package com.poxiao.app.zhijing.plugin.adapters

import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.zhijing.plugin.api.PlanPath
import com.poxiao.app.zhijing.plugin.api.PlanPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginContext
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginIds
import java.time.LocalDate

/**
 * [PlanPlugin] 的默认适配器，包装 [ZhijingService]。
 *
 * 只把 PathResult 转成 [PlanPath]，不复制倒排/FSRS 逻辑。
 */
class PlanPluginAdapter(
    private val serviceProvider: () -> ZhijingService,
) : PlanPlugin, ZhijingPlugin {

    private val service: ZhijingService
        get() = serviceProvider()

    override val id: String = ZhijingPluginIds.PLAN
    override val version: String = ZhijingPluginIds.defaultVersion
    override val dependencies: Set<String> = ZhijingPluginIds.dependencies.getValue(id)

    override suspend fun initialize(context: ZhijingPluginContext) = Unit

    override fun dispose() = Unit

    override suspend fun targets(): Result<List<ExamTarget>> = service.listExamTargets()

    override suspend fun createTarget(
        title: String,
        courseName: String,
        examDate: LocalDate,
        dailyMinutes: Int,
        sourceEventId: String?,
    ): Result<ExamTarget> = service.createExamTarget(
        title = title,
        courseName = courseName,
        examDate = examDate,
        dailyMinutes = dailyMinutes,
        sourceEventId = sourceEventId,
    )

    override suspend fun deleteTarget(targetId: String): Result<Unit> =
        service.deleteExamTarget(targetId)

    override suspend fun buildPath(
        targetId: String,
        today: LocalDate,
    ): Result<PlanPath> = service.buildPath(targetId, today).map { path ->
        PlanPath(
            target = path.target,
            plans = path.plans,
            totalItems = path.totalItems,
            overloadedDays = path.overloadedDays,
        )
    }

    override suspend fun todayPlan(
        targetId: String,
        today: LocalDate,
    ): Result<DailyPlan> = service.todayPlan(targetId, today)

    override suspend fun moveItem(itemId: String, toDate: LocalDate): Result<Unit> =
        service.movePlanItem(itemId, toDate)

    override suspend fun markItem(itemId: String, status: PlanItemStatus): Result<Unit> =
        service.markPlanItem(itemId, status)
}
