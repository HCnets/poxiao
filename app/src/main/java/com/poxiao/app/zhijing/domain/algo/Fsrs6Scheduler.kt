package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.model.CardPhase
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * FSRS-6 调度器。
 *
 * 与旧版 [FsrsScheduler]（FSRS-4.5 风格）的区别：
 * - 21 个权重，w[20] 是可学习的遗忘曲线衰减参数（旧版固定 -0.5）；
 * - 稳定性公式、难度线性阻尼、同日复习（short-term）全部对齐 FSRS-6；
 * - 不内置 1 分钟 / 10 分钟学习步骤：本产品以"天"为最小调度粒度，同日多刷由
 *   short-term 公式处理；
 * - 所有中间结果按 8 位小数取整，与 ts-fsrs 6.0.0 / py-fsrs 6.3.3 的输出一致。
 *
 * 公式来源（公开实现）：
 * - https://github.com/open-spaced-repetition/ts-fsrs (models/fsrs-6)
 * - https://github.com/open-spaced-repetition/py-fsrs (fsrs/scheduler.py)
 *
 * 关键公式（D=难度，S=稳定度，R=可提取概率，t=距上次复习天数）：
 * ```
 * decay  = -w[20]
 * factor = 0.9^(1/decay) - 1
 * R(t,S) = (1 + factor * t / S)^decay
 * I(S,r) = round(S / factor * (r^(1/decay) - 1))
 * ```
 * 默认参数下 R(S,S) = 0.9，因此目标保持率 0.9 时下次间隔约等于稳定度。
 */
class Fsrs6Scheduler(
    weights: DoubleArray = DEFAULT_WEIGHTS,
    /** 目标保持率：越高复习越频繁。默认 0.90，考前策略会按卡权重临时覆盖。 */
    val desiredRetention: Double = 0.90,
    /** 最大间隔（天）。默认 36500，避免 Long 溢出且符合官方默认。 */
    val maximumInterval: Int = DEFAULT_MAXIMUM_INTERVAL,
    /** 是否启用 FSRS-6 short-term 稳定性公式（同日/次日内的复习）。 */
    val enableShortTerm: Boolean = true,
    /**
     * 是否允许同日复习。false 时把不足 1 天的间隔按 1 天计算，
     * 防止一天内反复刷同一张卡把稳定度"刷"上去。
     */
    val allowSameDayReview: Boolean = true,
) {

    /** 防御性拷贝，避免外部数组被修改后影响已构造的调度器。 */
    val weights: DoubleArray = weights.copyOf()

    private val decay: Double
    private val factor: Double

    init {
        require(this.weights.size == WEIGHT_COUNT) {
            "FSRS-6 requires $WEIGHT_COUNT weights, got ${this.weights.size}"
        }
        require(desiredRetention in 0.50..0.99) { "desiredRetention must be 0.50..0.99" }
        require(maximumInterval in 1..MAXIMUM_INTERVAL_LIMIT) {
            "maximumInterval must be 1..$MAXIMUM_INTERVAL_LIMIT"
        }
        require(this.weights[20] in 0.10..0.80) { "w[20] (decay) must be 0.10..0.80" }
        decay = -this.weights[20]
        factor = round8(exp(ln(0.9) / decay) - 1.0)
        require(decay < 0.0) { "decay must be negative" }
        require(factor > 0.0 && factor.isFinite()) { "invalid FSRS-6 factor" }
    }

    // ---------------------------------------------------------------------
    // 对外调度 API
    // ---------------------------------------------------------------------

    /** 新卡第一次作答。 */
    fun initialState(
        cardId: String,
        grade: ReviewGrade,
        now: Long,
        masteryAfter: Double = initialMastery(grade),
    ): MemoryState = initialReview(cardId, grade, now, masteryAfter).state

    /** 新卡第一次作答，同时返回日志所需的 before/after 字段。 */
    fun initialReview(
        cardId: String,
        grade: ReviewGrade,
        now: Long,
        masteryAfter: Double = initialMastery(grade),
    ): ReviewOutcome {
        require(cardId.isNotBlank()) { "cardId must not be blank" }
        val g = grade.value
        val stability = clampStability(weights[g - 1])
        val difficulty = clampDifficulty(initialDifficultyRaw(grade))
        val scheduledDays = nextIntervalDays(stability, desiredRetention)
        val state = MemoryState(
            cardId = cardId,
            stability = stability,
            difficulty = difficulty,
            dueAt = now + scheduledDays * DAY_MILLIS,
            lastReviewAt = now,
            reps = 1,
            lapses = if (grade == ReviewGrade.AGAIN) 1 else 0,
            mastery = masteryAfter.coerceIn(0.0, 1.0),
            updatedAt = now,
            schedulerVersion = VERSION,
        )
        return ReviewOutcome(
            state = state,
            phaseBefore = CardPhase.NEW,
            phaseAfter = CardPhase.REVIEW,
            stabilityBefore = 0.0,
            difficultyBefore = 0.0,
            elapsedDays = 0.0,
            scheduledDays = scheduledDays,
            sameDay = false,
        )
    }

    /** 复习一张已有状态的卡。 */
    fun review(
        state: MemoryState,
        grade: ReviewGrade,
        now: Long,
        masteryAfter: Double = state.mastery,
    ): MemoryState = reviewDetailed(state, grade, now, masteryAfter).state

    /** 复习一张已有状态的卡，同时返回日志所需的 before/after 字段。 */
    fun reviewDetailed(
        state: MemoryState,
        grade: ReviewGrade,
        now: Long,
        masteryAfter: Double = state.mastery,
    ): ReviewOutcome {
        // 容错：某些导入数据可能留下 reps=0 的空状态，按新卡处理。
        if (state.lastReviewAt == null || state.reps <= 0) {
            return initialReview(state.cardId, grade, now, masteryAfter)
        }
        val phaseBefore = phaseOf(state)
        val rawElapsed = rawElapsedDays(state.lastReviewAt, now)
        val sameDay = rawElapsed < 1.0
        // 官方 FSRS-6 以"整天"为间隔：py-fsrs 用 timedelta.days，ts-fsrs 用 Math.floor。
        val elapsed = if (allowSameDayReview) floor(rawElapsed) else max(floor(rawElapsed), 1.0)
        val r = retrievabilityFrom(state.stability, elapsed)

        val newDifficulty = nextDifficulty(state.difficulty, grade)
        val newStability = when {
            sameDay && enableShortTerm && allowSameDayReview -> {
                nextShortTermStability(state.stability, grade)
            }

            grade == ReviewGrade.AGAIN -> {
                val afterFail = nextForgetStability(state.difficulty, state.stability, r)
                val floorStability = if (enableShortTerm && allowSameDayReview) {
                    state.stability / exp(weights[17] * weights[18])
                } else {
                    state.stability
                }
                round8(floorStability.coerceIn(MIN_STABILITY, afterFail))
            }

            else -> nextRecallStability(
                difficulty = state.difficulty,
                stability = state.stability,
                retrievability = r,
                grade = grade,
            )
        }.let(::clampStability)

        val scheduledDays = nextIntervalDays(newStability, desiredRetention)
        val nextState = state.copy(
            stability = newStability,
            difficulty = newDifficulty,
            dueAt = now + scheduledDays * DAY_MILLIS,
            lastReviewAt = now,
            reps = state.reps + 1,
            lapses = state.lapses + if (grade == ReviewGrade.AGAIN) 1 else 0,
            mastery = masteryAfter.coerceIn(0.0, 1.0),
            updatedAt = now,
            schedulerVersion = VERSION,
        )
        return ReviewOutcome(
            state = nextState,
            phaseBefore = phaseBefore,
            phaseAfter = if (grade == ReviewGrade.AGAIN && phaseBefore != CardPhase.NEW) {
                CardPhase.RELEARNING
            } else {
                CardPhase.REVIEW
            },
            stabilityBefore = state.stability,
            difficultyBefore = state.difficulty,
            elapsedDays = rawElapsed,
            scheduledDays = scheduledDays,
            sameDay = sameDay,
        )
    }

    // ---------------------------------------------------------------------
    // DSR 预测
    // ---------------------------------------------------------------------

    /**
     * 当前可提取概率 R。
     *
     * 注意：新卡（没有 lastReviewAt）返回 0.0，而不是 1.0。FSRS 的 R 是
     * "已学内容的保持概率"，没学过就是 0；考试规划器依赖这个语义。
     */
    fun retrievability(state: MemoryState, at: Long): Double {
        val last = state.lastReviewAt ?: return 0.0
        return retrievabilityFrom(state.stability, elapsedDays(last, at))
    }

    /** 由稳定度与间隔天数直接计算 R(t,S)。 */
    fun retrievabilityFrom(stability: Double, elapsedDays: Double): Double {
        if (stability <= 0.0 || !stability.isFinite()) return 0.0
        val t = max(0.0, elapsedDays)
        return round8((1.0 + factor * t / stability).pow(decay)).coerceIn(0.0, 1.0)
    }

    /** 按目标保持率计算下次间隔（天），至少 1 天，不超过 maximumInterval。 */
    fun nextIntervalDays(
        stability: Double,
        desiredRetention: Double = this.desiredRetention,
    ): Int {
        if (stability <= 0.0 || !stability.isFinite()) return 1
        val r = desiredRetention.coerceIn(0.50, 0.99)
        val raw = stability / factor * (r.pow(1.0 / decay) - 1.0)
        if (!raw.isFinite()) return maximumInterval
        if (raw >= maximumInterval.toDouble()) return maximumInterval
        if (raw <= 1.0) return 1
        return raw.roundToInt().coerceIn(1, maximumInterval)
    }

    /** 未来 N 天的保持率曲线，供证据页/考试规划展示。 */
    fun retentionCurve(state: MemoryState, days: Int, now: Long): List<Double> {
        val start = state.lastReviewAt?.let { elapsedDays(it, now) } ?: 0.0
        return (0..days).map { offset ->
            retrievabilityFrom(state.stability, start + offset)
        }
    }

    /** 是否与上次复习在同一天/24 小时内。 */
    fun isSameDay(state: MemoryState, now: Long): Boolean {
        val last = state.lastReviewAt ?: return false
        return rawElapsedDays(last, now) < 1.0
    }

    /** 复制一个只改变目标保持率的调度器，考前策略按卡使用。 */
    fun withDesiredRetention(retention: Double): Fsrs6Scheduler = Fsrs6Scheduler(
        weights = weights.copyOf(),
        desiredRetention = retention,
        maximumInterval = maximumInterval,
        enableShortTerm = enableShortTerm,
        allowSameDayReview = allowSameDayReview,
    )

    // ---------------------------------------------------------------------
    // FSRS-6 内部公式（与 ts-fsrs 6.0.0 逐项对齐）
    // ---------------------------------------------------------------------

    private fun initialDifficultyRaw(grade: ReviewGrade): Double =
        round8(weights[4] - exp(weights[5] * (grade.value - 1)) + 1.0)

    private fun nextDifficulty(difficulty: Double, grade: ReviewGrade): Double {
        val delta = -weights[6] * (grade.value - 3)
        val damped = round8(delta * (10.0 - difficulty) / 9.0)
        val reverted = round8(
            weights[7] * initialDifficultyRaw(ReviewGrade.EASY) +
                (1.0 - weights[7]) * (difficulty + damped),
        )
        return clampDifficulty(reverted)
    }

    private fun nextRecallStability(
        difficulty: Double,
        stability: Double,
        retrievability: Double,
        grade: ReviewGrade,
    ): Double {
        val hardPenalty = if (grade == ReviewGrade.HARD) weights[15] else 1.0
        val easyBonus = if (grade == ReviewGrade.EASY) weights[16] else 1.0
        val growth = exp(weights[8]) *
            (11.0 - difficulty) *
            stability.pow(-weights[9]) *
            (exp((1.0 - retrievability) * weights[10]) - 1.0) *
            hardPenalty *
            easyBonus
        return round8(clampStability(stability * (1.0 + growth)))
    }

    private fun nextForgetStability(
        difficulty: Double,
        stability: Double,
        retrievability: Double,
    ): Double {
        val raw = weights[11] *
            difficulty.pow(-weights[12]) *
            ((stability + 1.0).pow(weights[13]) - 1.0) *
            exp((1.0 - retrievability) * weights[14])
        return round8(clampStability(raw))
    }

    private fun nextShortTermStability(stability: Double, grade: ReviewGrade): Double {
        val increase = stability.pow(-weights[19]) *
            exp(weights[17] * (grade.value - 3 + weights[18]))
        val bounded = if (grade != ReviewGrade.AGAIN) max(increase, 1.0) else increase
        return round8(clampStability(stability * bounded))
    }

    private fun clampStability(value: Double): Double {
        if (!value.isFinite()) return MIN_STABILITY
        return value.coerceIn(MIN_STABILITY, MAX_STABILITY)
    }

    private fun clampDifficulty(value: Double): Double {
        if (!value.isFinite()) return MAX_DIFFICULTY
        return value.coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
    }

    /** FSRS 模型使用的整天数：官方实现按 24 小时向下取整。 */
    private fun elapsedDays(lastReviewAt: Long?, now: Long): Double =
        floor(rawElapsedDays(lastReviewAt, now))

    /** 审计/日志用的原始间隔（可含小数）。 */
    private fun rawElapsedDays(lastReviewAt: Long?, now: Long): Double {
        if (lastReviewAt == null) return 0.0
        return max(0.0, (now - lastReviewAt).toDouble() / DAY_MILLIS.toDouble())
    }

    private fun phaseOf(state: MemoryState): CardPhase =
        if (state.lastReviewAt == null || state.reps == 0) CardPhase.NEW else CardPhase.REVIEW

    /** 新卡第一次作答后的默认掌握度，与 [MasteryEstimator] 的初值保持一致。 */
    fun initialMastery(grade: ReviewGrade): Double = when (grade) {
        ReviewGrade.AGAIN -> 0.15
        ReviewGrade.HARD -> 0.25
        ReviewGrade.GOOD -> 0.35
        ReviewGrade.EASY -> 0.45
    }

    companion object {
        const val VERSION: String = "fsrs6-v1"

        /** 兼容命名：部分调用方用 SCHEDULER_VERSION 区分卡片状态来源。 */
        const val SCHEDULER_VERSION: String = VERSION

        const val WEIGHT_COUNT: Int = 21
        const val DAY_MILLIS: Long = 86_400_000L
        const val MIN_STABILITY: Double = 0.001
        const val MAX_STABILITY: Double = 36_500.0
        const val MIN_DIFFICULTY: Double = 1.0
        const val MAX_DIFFICULTY: Double = 10.0
        const val DEFAULT_MAXIMUM_INTERVAL: Int = 36_500
        const val MAXIMUM_INTERVAL_LIMIT: Int = 36_500

        /**
         * FSRS-6 官方默认权重（21 个）。
         * 来源：py-fsrs 6.3.3 DEFAULT_PARAMETERS / ts-fsrs 6.0.0 FSRS6_DEFAULT_WEIGHTS。
         */
        val DEFAULT_WEIGHTS: DoubleArray = doubleArrayOf(
            0.212, 1.2931, 2.3065, 8.2956, 6.4133,
            0.8334, 3.0194, 0.001, 1.8722, 0.1666,
            0.796, 1.4835, 0.0614, 0.2629, 1.6483,
            0.6014, 1.8729, 0.5425, 0.0912, 0.0658,
            0.1542,
        )
    }
}

/** 一次复习的完整结果，服务层据此写 ReviewLog，不必二次推导。 */
data class ReviewOutcome(
    val state: MemoryState,
    val phaseBefore: CardPhase,
    val phaseAfter: CardPhase,
    val stabilityBefore: Double,
    val difficultyBefore: Double,
    val elapsedDays: Double,
    val scheduledDays: Int,
    val sameDay: Boolean,
)

/** 与 ts-fsrs 的 roundTo(x, 8) 对齐；保留 8 位小数可让重放与黄金向量稳定到 1e-6。 */
private fun round8(value: Double): Double {
    if (!value.isFinite()) return value
    return Math.round(value * 100_000_000.0) / 100_000_000.0
}
