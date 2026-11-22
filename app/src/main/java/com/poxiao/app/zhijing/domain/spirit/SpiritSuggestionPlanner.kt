package com.poxiao.app.zhijing.domain.spirit

/**
 * 建议 Planner：把真实学习指标翻译成“下一步做什么”。
 *
 * 文案只描述已经发生的事实（还有几项、错了几次、连续几天），
 * 不承诺虚构奖励，避免灵宠变成与学习脱节的签到系统。
 */
class SpiritSuggestionPlanner {

    fun plan(metrics: SpiritMetrics): SpiritSuggestion {
        val remainingToday = metrics.todayPlanRemaining
        return when {
            metrics.reviewsCompleted == 0 -> {
                SpiritSuggestion(
                    headline = "完成今天的第一张卡，先把晓灵唤醒。",
                    growthReason = "晓灵只从真实复习里获得经验，第一条答题记录最重要。",
                    actionLabel = "开始今日复习",
                    actionTarget = SpiritActionTarget.START_REVIEW,
                )
            }
            metrics.incorrectReviews > 0 && metrics.accuracyPercent < 60 -> {
                SpiritSuggestion(
                    headline = "先复盘错题，再开新一轮。",
                    growthReason = "最近的错误率偏高，回看薄弱卡是当前收益最高的一步。",
                    actionLabel = "复习错题",
                    actionTarget = SpiritActionTarget.REVIEW_MISTAKES,
                )
            }
            remainingToday > 0 -> {
                SpiritSuggestion(
                    headline = "今天还有 $remainingToday 项，做完晓灵就能再长一点。",
                    growthReason = "今日计划尚未完成，继续推进可以直接转化为成长经验。",
                    actionLabel = "继续今日计划",
                    actionTarget = SpiritActionTarget.CONTINUE_TODAY_PLAN,
                )
            }
            metrics.currentStreakDays >= 3 -> {
                SpiritSuggestion(
                    headline = "连续 ${metrics.currentStreakDays} 天了，保持住节奏。",
                    growthReason = "连续学习是晓灵最看重的成长证据。",
                    actionLabel = "查看成长进度",
                    actionTarget = SpiritActionTarget.VIEW_PROGRESS,
                )
            }
            metrics.examPlansCompleted > 0 -> {
                SpiritSuggestion(
                    headline = "看看学习战报，继续推进下一步。",
                    growthReason = "复习与考试计划已经形成真实成长轨迹。",
                    actionLabel = "查看学习战报",
                    actionTarget = SpiritActionTarget.VIEW_PROGRESS,
                )
            }
            else -> {
                SpiritSuggestion(
                    headline = "再完成一张卡，晓灵会更精神。",
                    growthReason = "每一次真实作答都会留下成长记录。",
                    actionLabel = "继续复习",
                    actionTarget = SpiritActionTarget.CONTINUE_REVIEW,
                )
            }
        }
    }
}
