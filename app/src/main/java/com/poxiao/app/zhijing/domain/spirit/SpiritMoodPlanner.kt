package com.poxiao.app.zhijing.domain.spirit

/**
 * 心情 Planner：把真实学习指标翻译成一句可读的心情 + 原因。
 *
 * 只读 [SpiritMetrics]，不产生经验、不修改账本。
 * 判断顺序从“刚出生”到“稳定成长”，保证任何指标组合都有确定输出。
 * 所有文案只描述已经发生的事实（今日待办、错题次数、连续天数），
 * 不承诺签到奖励或虚构经验。
 */
class SpiritMoodPlanner {

    fun plan(metrics: SpiritMetrics): SpiritMood {
        return when {
            !metrics.hasActivity && metrics.dueToday == 0 -> {
                SpiritMood(
                    label = "等待唤醒",
                    reason = "晓灵还在蛋里打盹，完成一次真实复习它就会醒过来。",
                )
            }
            !metrics.hasActivity -> {
                SpiritMood(
                    label = "准备探索",
                    reason = "今天的计划已经在等你了，晓灵想看你完成第一张卡。",
                )
            }
            metrics.overdueReviews > 0 && metrics.accuracyPercent < 60 -> {
                SpiritMood(
                    label = "需要复盘",
                    reason = "还有 ${metrics.overdueReviews} 次错题可以回看，慢慢补上就好。",
                )
            }
            metrics.todayPlanTotal > 0 && metrics.todayPlanDone >= metrics.todayPlanTotal -> {
                SpiritMood(
                    label = "今日圆满",
                    reason = "今天的计划已经全部完成，晓灵很满足。",
                )
            }
            metrics.dueToday > 0 -> {
                SpiritMood(
                    label = "等你开工",
                    reason = "今天还有 ${metrics.dueToday} 项待完成，先挑最小的一项开始。",
                )
            }
            metrics.currentStreakDays >= 3 && metrics.accuracyPercent >= 70 -> {
                SpiritMood(
                    label = "成长很快",
                    reason = "稳定正确率和连续学习正在推动晓灵成长。",
                )
            }
            metrics.correctReviews > 0 -> {
                SpiritMood(
                    label = "被鼓励中",
                    reason = "真实作答给了晓灵能量，它会继续陪你推进。",
                )
            }
            else -> {
                SpiritMood(
                    label = "稳定陪伴",
                    reason = "学习记录正在积累，晓灵会继续陪着你。",
                )
            }
        }
    }
}
