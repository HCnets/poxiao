package com.poxiao.app.zhijing.plugin.api

import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import java.time.LocalDate

/** 从今天到考前的完整路径。 */
data class PlanPath(
    val target: ExamTarget,
    val plans: List<DailyPlan>,
    val totalItems: Int,
    val overloadedDays: List<LocalDate>,
)

/**
 * 计划门面：考试目标、倒排路径、今日计划、拖拽移动与完成状态。
 *
 * 不暴露 ZhijingService.PathResult 等具体服务嵌套类型。
 */
interface PlanPlugin {

    suspend fun targets(): Result<List<ExamTarget>>

    suspend fun createTarget(
        title: String,
        courseName: String,
        examDate: LocalDate,
        dailyMinutes: Int = 20,
        sourceEventId: String? = null,
    ): Result<ExamTarget>

    suspend fun deleteTarget(targetId: String): Result<Unit>

    /** 生成并落库从 today 到考前的计划。 */
    suspend fun buildPath(
        targetId: String,
        today: LocalDate = LocalDate.now(),
    ): Result<PlanPath>

    /** 今日队列；优先读已落库计划，没有则现场生成。 */
    suspend fun todayPlan(
        targetId: String,
        today: LocalDate = LocalDate.now(),
    ): Result<DailyPlan>

    /** 把一条计划项移到另一天。 */
    suspend fun moveItem(itemId: String, toDate: LocalDate): Result<Unit>

    /** 标记计划项完成/跳过。 */
    suspend fun markItem(itemId: String, status: PlanItemStatus): Result<Unit>
}
