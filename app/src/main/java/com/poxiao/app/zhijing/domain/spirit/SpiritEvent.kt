package com.poxiao.app.zhijing.domain.spirit

import com.poxiao.app.zhijing.domain.model.ReviewGrade

/**
 * 真实学习事件：晓灵经验的唯一来源。
 *
 * 约束：
 * - 没有“签到”“打开页面”“喂食”这类事件，避免凭空发 XP；
 * - [atMillis] 可选，仅用于记录最近活动时间，不参与经验计算；
 * - 所有归约都是纯函数，同一个账本 + 同一个事件永远得到同一个结果。
 */
sealed interface SpiritEvent {

    val atMillis: Long

    /**
     * 完成一次复习。
     *
     * @param cardId 知识卡 id，用于未来按卡片统计薄弱点
     * @param grade 用户给出的掌握反馈
     * @param correct 是否答对（由评分策略决定，AGAIN 视为未答对）
     */
    data class ReviewCompleted(
        val cardId: String,
        val grade: ReviewGrade,
        val correct: Boolean,
        override val atMillis: Long = 0L,
    ) : SpiritEvent

    /**
     * 连续学习天数推进。
     *
     * 幂等：重复上报同一天/更低天数不会重复发经验；
     * 只有超过“历史已发放最高天数”的部分才会折算经验。
     */
    data class StreakAdvanced(
        val days: Int,
        override val atMillis: Long = 0L,
    ) : SpiritEvent

    /**
     * 完成一次考试计划（例如今日计划项全部完成、考前模拟完成）。
     *
     * 同一个 [targetId] 只发一次经验，由账本中的完成列表去重。
     */
    data class ExamPlanCompleted(
        val targetId: String,
        val items: Int,
        override val atMillis: Long = 0L,
    ) : SpiritEvent
}
