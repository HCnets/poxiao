package com.poxiao.app.zhijing.domain.spirit

/**
 * 提醒 Planner：只把真实学习指标翻译成温和的一句提醒。
 *
 * 数据来源：
 * - [SpiritMetrics.dueToday]：今日计划中仍未完成的条目（由日课同步，不产生经验）；
 * - [SpiritMetrics.overdueReviews]：已经答错、值得回看的次数（真实复习计数）；
 * - [SpiritMetrics.currentStreakDays]：真实连续学习天数。
 *
 * 文案不出现“签到”“奖励”“XP”等虚构收益，避免灵宠与学习脱节。
 */
class SpiritReminderPlanner {

    fun plan(metrics: SpiritMetrics): SpiritReminder {
        return when {
            !metrics.hasActivity && metrics.dueToday == 0 -> SpiritReminder(
                kind = SpiritReminderKind.WAKE_UP,
                label = "轻声等你",
                detail = "晓灵还在蛋里打盹，完成一次真实复习它就会醒来。",
            )
            metrics.overdueReviews > 0 && metrics.accuracyPercent < 60 -> SpiritReminder(
                kind = SpiritReminderKind.OVERDUE_REVIEW,
                label = "慢慢补齐",
                detail = "有 ${metrics.overdueReviews} 次错题可以回看，一次一张卡就好。",
            )
            metrics.todayPlanTotal > 0 && metrics.todayPlanDone >= metrics.todayPlanTotal -> SpiritReminder(
                kind = SpiritReminderKind.PLAN_DONE,
                label = "今日圆满",
                detail = "今天的计划已经完成，剩下的时间留给自己。",
            )
            metrics.dueToday > 0 -> SpiritReminder(
                kind = SpiritReminderKind.DUE_TODAY,
                label = "今天有约",
                detail = "今天还有 ${metrics.dueToday} 项待完成，先做最小的一项也算前进。",
            )
            metrics.currentStreakDays >= 3 -> SpiritReminder(
                kind = SpiritReminderKind.KEEP_STREAK,
                label = "节奏正好",
                detail = "连续 ${metrics.currentStreakDays} 天了，今天保持一点点就很好。",
            )
            else -> SpiritReminder(
                kind = SpiritReminderKind.STEADY,
                label = "安静陪伴",
                detail = "学习记录正在积累，晓灵会继续陪着你。",
            )
        }
    }
}
