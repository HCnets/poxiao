package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.model.AnswerStats
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.model.ZhijingConfig
import kotlin.math.min

/**
 * 掌握度估计器。
 *
 * 目标：给用户一个"我到底掌握没有"的可解释数字，而不是黑盒打分。
 *
 * 对外展示的掌握度 = 0.6 × 行为掌握度 + 0.4 × 历史正确率（样本 ≥ 5 时）。
 * 行为掌握度按每次作答增量更新：
 * - 答错：M' = M × 0.85（遗忘打击）；
 * - 答对：M' = M + (1 - M) × rate，rate 按 HARD/GOOD/EASY 取 0.06/0.10/0.14；
 * - 反应明显快于期望：额外 +0.02（上限 1.0）。
 *
 * 这不是心理测量学意义上的"能力值"，而是学习行为的产品化表达；文案必须写"估计"，
 * 不能写"测评"或"诊断"。
 */
class MasteryEstimator(
    private val config: ZhijingConfig = ZhijingConfig(),
) {

    /** 初始掌握度：新卡第一次作答后。 */
    fun initial(grade: ReviewGrade): Double = when (grade) {
        ReviewGrade.AGAIN -> 0.15
        ReviewGrade.HARD -> 0.25
        ReviewGrade.GOOD -> 0.35
        ReviewGrade.EASY -> 0.45
    }

    /** 单次作答后的增量更新。 */
    fun update(
        current: Double,
        grade: ReviewGrade,
        latencyMs: Long,
        expectedLatencyMs: Long,
    ): Double {
        val base = current.coerceIn(0.0, 1.0)
        val next = if (grade == ReviewGrade.AGAIN) {
            base * FORGET_PENALTY
        } else {
            val rate = when (grade) {
                ReviewGrade.HARD -> 0.06
                ReviewGrade.GOOD -> 0.10
                ReviewGrade.EASY -> 0.14
                ReviewGrade.AGAIN -> 0.0
            }
            base + (1.0 - base) * rate
        }
        val speedBonus = if (grade != ReviewGrade.AGAIN &&
            expectedLatencyMs > 0 &&
            latencyMs in 1..(expectedLatencyMs * 3 / 5)
        ) {
            0.02
        } else {
            0.0
        }
        return (next + speedBonus).coerceIn(0.0, 1.0)
    }

    /**
     * 对外展示值：行为掌握度与历史正确率融合。
     * 样本 < 5 时只看行为掌握度，避免"蒙对一次就 100%"。
     */
    fun display(current: Double, stats: AnswerStats): Double {
        val base = current.coerceIn(0.0, 1.0)
        if (stats.total < MIN_SAMPLES_FOR_ACCURACY) return base
        val blended = BEHAVIOR_WEIGHT * base + ACCURACY_WEIGHT * stats.accuracy
        return blended.coerceIn(0.0, 1.0)
    }

    /** 是否达到"可上考场"的阈值。 */
    fun isMastered(current: Double, stats: AnswerStats): Boolean =
        display(current, stats) >= config.masteryThreshold

    /**
     * 由一组作答记录重算掌握度（用于数据迁移/修复）。
     * 按时间顺序回放，避免依赖历史中间值。
     */
    fun replay(records: List<ReplayRecord>): Double {
        var mastery = 0.0
        for (r in records.sortedBy { it.answeredAt }) {
            mastery = if (mastery == 0.0) {
                initial(r.grade)
            } else {
                update(mastery, r.grade, r.latencyMs, r.expectedLatencyMs)
            }
        }
        return mastery
    }

    /** 期望作答时长：按难度与题干长度估算，单位毫秒。 */
    fun expectedLatencyMs(difficulty: Int, stemLength: Int): Long {
        val base = 12_000L
        val difficultyFactor = 1.0 + (difficulty.coerceIn(1, 5) - 3) * 0.18
        val lengthFactor = 1.0 + (stemLength.coerceIn(0, 300) / 300.0) * 0.35
        return (base * difficultyFactor * lengthFactor).toLong().coerceAtLeast(3_000L)
    }

    /** 由记忆状态与统计生成证据快照的展示值。 */
    fun evidenceValue(state: MemoryState, stats: AnswerStats): Double =
        display(state.mastery, stats)

    data class ReplayRecord(
        val grade: ReviewGrade,
        val latencyMs: Long,
        val expectedLatencyMs: Long,
        val answeredAt: Long,
    )

    companion object {
        const val FORGET_PENALTY: Double = 0.85
        const val MIN_SAMPLES_FOR_ACCURACY: Int = 5
        const val BEHAVIOR_WEIGHT: Double = 0.6
        const val ACCURACY_WEIGHT: Double = 0.4
    }
}
