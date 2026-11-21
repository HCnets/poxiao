package com.poxiao.app.ui.study

import com.poxiao.app.review.ReviewItem
import com.poxiao.app.ui.ScheduleExtraEvent
import com.poxiao.app.ui.isAcademicPressureEvent
import com.poxiao.app.ui.reactor.CourseExamDensitySignal
import com.poxiao.app.ui.reactor.ReviewPressureSignal
import com.poxiao.app.ui.unified.UnifiedDomainSnapshot
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 考试/作业条目，用于作战板列表渲染。
 */
data class ExamItem(
    val title: String,
    val date: String,
    val type: String,
    val daysRemaining: Long,
    val riskLevel: Int,
)

/**
 * 复习风险条目，用于作战板列表渲染。
 */
data class ReviewRiskItem(
    val noteTitle: String,
    val daysOverdue: Long,
    val mastery: Float,
)

/**
 * 考试作战计划模型。
 *
 * 由 [buildExamBattlePlan] 从既有域数据派生，不进入 UnifiedDomainSnapshot。
 *
 * v1.30.0 Apex StudyBattle SB-01。
 */
internal data class ExamBattlePlan(
    /** 今日课程数。来源：CourseExamDensitySignal.todayCourseCount。 */
    val todayCourseCount: Int,
    /** 高密度天数（日课程数 >= 4）。来源：CourseExamDensitySignal.highDensityDays。 */
    val highDensityDays: Int,
    /** 近 7 天考试/作业数。来源：CourseExamDensitySignal.upcomingPressureEventCount。 */
    val upcomingPressureEventCount: Int,
    /** 高压力事件重叠天数。来源：CourseExamDensitySignal.highPressureEventDays。 */
    val highPressureEventDays: Int,
    /** 逾期复习数。来源：ReviewPressureSignal.overdueCount。 */
    val overdueReviewCount: Int,
    /** 今日待办数。来源：pendingTodoCount。 */
    val pendingTodoCount: Int,
    /** 总体风险等级。0=低, 1=中, 2=高。 */
    val riskLevel: Int,
    /** 今日作战建议。 */
    val todayBattlePlan: String,
    /** 近期考试/作业列表。来源：scheduleEvents 中过滤 type 为考试/作业的事件。 */
    val examItems: List<ExamItem> = emptyList(),
    /** 逾期复习风险列表。来源：reviewItems 中 overdue 的项。 */
    val reviewRiskItems: List<ReviewRiskItem> = emptyList(),
) {
    companion object {
        /**
         * 从 UnifiedDomainSnapshot 派生 ExamBattlePlan。
         * 每次调用重新计算，不做缓存。
         */
        internal fun build(
            snapshot: UnifiedDomainSnapshot,
        ): ExamBattlePlan {
            val signals = com.poxiao.app.ui.reactor.DomainSignalMapper.map(snapshot)
            val densitySignal = signals.courseExamDensity
            val reviewSignal = signals.reviewPressure

            val riskLevel = when {
                densitySignal.upcomingPressureEventCount >= 5 || reviewSignal.overdueCount >= 10 -> 2
                densitySignal.highDensityDays >= 3 || reviewSignal.overdueCount >= 5 -> 1
                else -> 0
            }

            val today = LocalDate.now()

            // 从 scheduleEvents 中提取考试/作业条目
            val examItems = snapshot.scheduleEvents
                .filter { event -> event.isAcademicPressureEvent() }
                .mapNotNull { event ->
                    val eventDate = runCatching { LocalDate.parse(event.date) }.getOrNull() ?: return@mapNotNull null
                    val daysRemaining = ChronoUnit.DAYS.between(today, eventDate)
                    if (daysRemaining < 0) return@mapNotNull null // 已过期的不展示
                    val itemRisk = when {
                        event.type == "考试" && daysRemaining <= 3 -> 2
                        event.type == "考试" && daysRemaining <= 7 -> 1
                        daysRemaining <= 3 -> 1
                        else -> 0
                    }
                    ExamItem(
                        title = event.title,
                        date = event.date,
                        type = event.type,
                        daysRemaining = daysRemaining,
                        riskLevel = itemRisk,
                    )
                }
                .sortedBy { it.daysRemaining }

            // 从 reviewItems 中提取逾期复习项
            val todayStart = today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            val reviewRiskItems = snapshot.reviewItems
                .filter { it.nextReviewAt < todayStart && it.reviewCount > 0 }
                .map { item ->
                    val overdueDays = ChronoUnit.DAYS.between(
                        java.time.Instant.ofEpochMilli(item.nextReviewAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate(),
                        today,
                    )
                    ReviewRiskItem(
                        noteTitle = item.noteTitle,
                        daysOverdue = overdueDays,
                        mastery = item.mastery,
                    )
                }
                .sortedByDescending { it.daysOverdue }
                .take(5)

            val battlePlan = buildString {
                if (examItems.isNotEmpty()) {
                    val nearestExam = examItems.first()
                    append("最近考试：${nearestExam.title}（${nearestExam.daysRemaining} 天后）")
                } else if (densitySignal.todayCourseCount > 0) {
                    append("今日 ${densitySignal.todayCourseCount} 节课")
                }
                if (densitySignal.upcomingPressureEventCount > 0 && examItems.isNotEmpty()) {
                    append("，近 7 天 ${densitySignal.upcomingPressureEventCount} 项考试/作业")
                }
                if (reviewRiskItems.isNotEmpty()) {
                    if (isNotEmpty()) append("，")
                    append("${reviewRiskItems.size} 项复习逾期")
                }
                if (isEmpty()) append("今日暂无密集学业压力")
            }

            return ExamBattlePlan(
                todayCourseCount = densitySignal.todayCourseCount,
                highDensityDays = densitySignal.highDensityDays,
                upcomingPressureEventCount = densitySignal.upcomingPressureEventCount,
                highPressureEventDays = densitySignal.highPressureEventDays,
                overdueReviewCount = reviewSignal.overdueCount,
                pendingTodoCount = snapshot.pendingTodoCount,
                riskLevel = riskLevel,
                todayBattlePlan = battlePlan,
                examItems = examItems,
                reviewRiskItems = reviewRiskItems,
            )
        }
    }
}
