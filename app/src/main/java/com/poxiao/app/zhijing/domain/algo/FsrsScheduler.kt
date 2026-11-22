package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.model.ZhijingConfig
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * FSRS 风格的间隔重复调度器（FSRS-4.5 公式，默认参数）。
 *
 * 为什么不用固定艾宾浩斯 1/2/4/7/15/30：
 * - 固定曲线不区分"这张卡对你难不难"；
 * - 不能与考试日期耦合；
 * - 无法解释"为什么今天复习这张"。
 *
 * 本实现保留 FSRS 的 DSR 三参数：
 * - D（difficulty）：1..10，越大越难；
 * - S（stability）：记忆稳定度（天），越大越不易忘；
 * - R（retrievability）：当前可提取概率。
 *
 * 公式来源：FSRS-4.5 公开公式；默认权重为社区默认值，后续可用真实作答日志拟合。
 * 说明：这是"FSRS 风格"的工程实现，不宣称与官方库逐位一致；测试验证的是单调性与边界，
 * 不是某个魔法数字。
 */
class FsrsScheduler(
    private val weights: DoubleArray = DEFAULT_WEIGHTS,
) {
    init {
        require(weights.size == 19) { "FSRS weights must have 19 elements, got ${weights.size}" }
    }

    /** 新卡第一次作答后的初始状态。 */
    fun initialState(
        cardId: String,
        grade: ReviewGrade,
        now: Long,
        config: ZhijingConfig = ZhijingConfig(),
        masteryAfter: Double = initialMastery(grade),
    ): MemoryState {
        require(cardId.isNotBlank()) { "cardId must not be blank" }
        val g = grade.value
        val stability = max(0.1, weights[g - 1])
        val difficulty = (weights[4] - exp(weights[5] * (g - 1)) + 1.0).coerceIn(1.0, 10.0)
        val intervalDays = nextIntervalDays(stability, config.desiredRetention)
        return MemoryState(
            cardId = cardId,
            stability = stability,
            difficulty = difficulty,
            dueAt = now + intervalDays * DAY_MILLIS,
            lastReviewAt = now,
            reps = 1,
            lapses = if (grade == ReviewGrade.AGAIN) 1 else 0,
            mastery = masteryAfter.coerceIn(0.0, 1.0),
            updatedAt = now,
            schedulerVersion = SCHEDULER_VERSION,
        )
    }

    /**
     * 复习一张已有状态的卡。
     *
     * @param masteryAfter 由 [MasteryEstimator] 计算出的新掌握度；不传则保持原值。
     */
    fun review(
        state: MemoryState,
        grade: ReviewGrade,
        now: Long,
        config: ZhijingConfig = ZhijingConfig(),
        masteryAfter: Double = state.mastery,
    ): MemoryState {
        val elapsedDays = elapsedDays(state.lastReviewAt, now)
        val retrievability = retrievability(state.stability, elapsedDays)
        val newDifficulty = nextDifficulty(state.difficulty, grade)
        val newStability = if (grade == ReviewGrade.AGAIN) {
            stabilityAfterForget(state.stability, newDifficulty, retrievability)
        } else {
            stabilityAfterRecall(state.stability, newDifficulty, retrievability, grade)
        }.coerceIn(0.1, MAX_STABILITY)

        val intervalDays = nextIntervalDays(newStability, config.desiredRetention)
        return state.copy(
            stability = newStability,
            difficulty = newDifficulty,
            dueAt = now + intervalDays * DAY_MILLIS,
            lastReviewAt = now,
            reps = state.reps + 1,
            lapses = state.lapses + if (grade == ReviewGrade.AGAIN) 1 else 0,
            mastery = masteryAfter.coerceIn(0.0, 1.0),
            updatedAt = now,
            schedulerVersion = SCHEDULER_VERSION,
        )
    }

    /** 当前可提取概率 R；新卡（无上次复习）返回 1.0。 */
    fun retrievability(state: MemoryState, now: Long): Double =
        retrievability(state.stability, elapsedDays(state.lastReviewAt, now))

    /** 按目标保持率计算下次间隔（天），限制在 1..365。 */
    fun nextIntervalDays(stability: Double, desiredRetention: Double): Int {
        val r = desiredRetention.coerceIn(0.70, 0.99)
        val days = (stability / FACTOR) * (r.pow(1.0 / DECAY) - 1.0)
        return days.roundToInt().coerceIn(1, MAX_INTERVAL_DAYS)
    }

    /** 供证据页展示：按当前状态预测未来 N 天的保持率曲线。 */
    fun retentionCurve(state: MemoryState, days: Int, now: Long): List<Double> {
        val elapsed = elapsedDays(state.lastReviewAt, now)
        return (0..days).map { offset ->
            retrievability(state.stability, elapsed + offset)
        }
    }

    // ---- 内部公式 ----

    private fun rawRetrievability(elapsedDays: Double, stability: Double): Double {
        if (stability <= 0.0) return 1.0
        val t = max(0.0, elapsedDays)
        return (1.0 + FACTOR * t / stability).pow(DECAY)
    }

    private fun retrievability(stability: Double, elapsedDays: Double): Double =
        rawRetrievability(elapsedDays, stability).coerceIn(0.0, 1.0)

    private fun nextDifficulty(difficulty: Double, grade: ReviewGrade): Double {
        val delta = -weights[6] * (grade.value - 3)
        val raw = difficulty + delta
        // 均值回归到 D0(EASY)，防止难度一路漂移
        val d0Easy = (weights[4] - exp(weights[5] * 3) + 1.0).coerceIn(1.0, 10.0)
        val reverted = weights[7] * d0Easy + (1 - weights[7]) * raw
        return reverted.coerceIn(1.0, 10.0)
    }

    private fun stabilityAfterRecall(
        stability: Double,
        difficulty: Double,
        retrievability: Double,
        grade: ReviewGrade,
    ): Double {
        val hardPenalty = if (grade == ReviewGrade.HARD) weights[15] else 1.0
        val easyBonus = if (grade == ReviewGrade.EASY) weights[16] else 1.0
        val growth = exp(weights[8]) *
            (11.0 - difficulty) *
            stability.pow(-weights[9]) *
            (exp(weights[10] * (1.0 - retrievability)) - 1.0) *
            hardPenalty *
            easyBonus
        return stability * (1.0 + growth)
    }

    private fun stabilityAfterForget(
        stability: Double,
        difficulty: Double,
        retrievability: Double,
    ): Double {
        return weights[11] *
            difficulty.pow(-weights[12]) *
            ((stability + 1.0).pow(weights[13]) - 1.0) *
            exp(weights[14] * (1.0 - retrievability))
    }

    private fun elapsedDays(lastReviewAt: Long?, now: Long): Double {
        if (lastReviewAt == null) return 0.0
        return max(0.0, (now - lastReviewAt).toDouble() / DAY_MILLIS)
    }

    private fun initialMastery(grade: ReviewGrade): Double = when (grade) {
        ReviewGrade.AGAIN -> 0.15
        ReviewGrade.HARD -> 0.25
        ReviewGrade.GOOD -> 0.35
        ReviewGrade.EASY -> 0.45
    }

    companion object {
        const val DAY_MILLIS: Long = 86_400_000L
        const val MAX_INTERVAL_DAYS: Int = 365
        const val MAX_STABILITY: Double = 36_500.0
        /** 旧版调度器生成的状态标记，避免与 FSRS-6 状态混淆。 */
        const val SCHEDULER_VERSION: String = "fsrs45-v1"
        /** FSRS 的衰减常量：R(t,S) = (1 + F·t/S)^(-0.5)。 */
        const val DECAY: Double = -0.5
        /** F = 19/81，使 R(S,S) ≈ 0.9。 */
        val FACTOR: Double = 19.0 / 81.0

        /**
         * FSRS-4.5 社区默认权重（19 个）。
         * 这些值是冷启动参数；产品化后应基于真实日志拟合。
         */
        val DEFAULT_WEIGHTS: DoubleArray = doubleArrayOf(
            0.4872, 1.4003, 3.7145, 13.8206, 5.1618,
            1.2298, 0.8975, 0.0310, 1.6474, 0.1367,
            1.0461, 2.1072, 0.0793, 0.3246, 1.5870,
            0.2272, 2.8755, 0.0039, 0.6935,
        )
    }
}
