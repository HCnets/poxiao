package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

/** 考试所处的时间窗口。 */
enum class ExamWindow {
    /** 距考试 > 6 周：常规节奏，目标保持率 0.90。 */
    NORMAL,

    /** 距考试 8–42 天：冲刺期，高权重 0.94、低权重 0.85。 */
    SPRINT,

    /** 距考试 ≤7 天：覆盖优先，尽量把所有考点拉过阈值。 */
    FINAL_WEEK,

    /** 考试已过：回到 0.90，不再为考试加码。 */
    PAST,
}

/**
 * 考前模式策略。
 *
 * 只影响考试规划器内部的"单卡目标保持率"和排序，不修改全局 [ZhijingConfig]，
 * 因此不会影响普通复习队列。
 *
 * 默认策略（可按产品需要注入覆盖）：
 * - 常规：0.90；
 * - 考前 4–6 周：高权重（≥1.5）0.94，低权重 0.85；
 * - 最后一周：高权重 0.95，低权重 0.90，覆盖度优先；
 * - 考后：0.90。
 */
data class ExamModePolicy(
    val normalRetention: Double = 0.90,
    val highWeightRetention: Double = 0.94,
    val lowWeightRetention: Double = 0.85,
    val finalWeekHighRetention: Double = 0.95,
    val finalWeekLowRetention: Double = 0.90,
    /** 权重 ≥ 该值视为高频/必考考点。 */
    val highWeightThreshold: Double = 1.5,
    /** 考前多少天进入冲刺期。默认 42 天（6 周）。 */
    val sprintStartDays: Int = 42,
    /** 考前多少天进入最后一周覆盖优先。 */
    val finalWeekDays: Int = 7,
    val coverageThreshold: Double = 0.90,
    val postExamRetention: Double = 0.90,
) {
    init {
        require(normalRetention in 0.50..0.99) { "normalRetention must be 0.50..0.99" }
        require(highWeightRetention in 0.93..0.95) { "highWeightRetention must be 0.93..0.95" }
        require(lowWeightRetention in 0.80..0.90) { "lowWeightRetention must be 0.80..0.90" }
        require(finalWeekHighRetention in 0.93..0.99) { "finalWeekHighRetention must be 0.93..0.99" }
        require(finalWeekLowRetention in 0.80..0.95) { "finalWeekLowRetention must be 0.80..0.95" }
        require(highWeightThreshold in 1.0..3.0) { "highWeightThreshold must be 1.0..3.0" }
        require(sprintStartDays in finalWeekDays..90) { "sprintStartDays must be >= finalWeekDays" }
        require(finalWeekDays in 0..14) { "finalWeekDays must be 0..14" }
        require(coverageThreshold in 0.50..0.99) { "coverageThreshold must be 0.50..0.99" }
        require(postExamRetention in 0.50..0.99) { "postExamRetention must be 0.50..0.99" }
    }

    fun window(daysUntilExam: Int): ExamWindow = when {
        daysUntilExam < 0 -> ExamWindow.PAST
        daysUntilExam <= finalWeekDays -> ExamWindow.FINAL_WEEK
        daysUntilExam <= sprintStartDays -> ExamWindow.SPRINT
        else -> ExamWindow.NORMAL
    }

    /** 单卡目标保持率；权重与剩余天数共同决定。 */
    fun retention(weight: Double, daysUntilExam: Int): Double = when (window(daysUntilExam)) {
        ExamWindow.PAST -> postExamRetention
        ExamWindow.FINAL_WEEK -> if (weight >= highWeightThreshold) {
            finalWeekHighRetention
        } else {
            finalWeekLowRetention
        }

        ExamWindow.SPRINT -> if (weight >= highWeightThreshold) {
            highWeightRetention
        } else {
            lowWeightRetention
        }

        ExamWindow.NORMAL -> normalRetention
    }

    /** 最后一周是否以"过线覆盖"而不是"平均保持率"为第一目标。 */
    fun coverageFirst(daysUntilExam: Int): Boolean =
        window(daysUntilExam) == ExamWindow.FINAL_WEEK
}

/**
 * 考试规划器（FSRS-6 版）。
 *
 * 输入：
 * - 考试日 T；
 * - 每张卡的考纲权重 v_i；
 * - 每张卡当前的 MemoryState；
 * - 每日预算（仅用于挑出"今天先做哪些"）。
 *
 * 目标函数：
 * - 期望得分 `Σ v_i · R_i(T)`；
 * - 或加权覆盖率 `Σ v_i · 1[R_i(T) ≥ θ] / Σ v_i`。
 *
 * 输出每张卡的：
 * - 当前预测 R_i(T) 与执行建议复习后的 projected R_i(T)；
 * - 建议动作：新学 / 今天复习 / 提前复习 / 保持；
 * - 优先级、预计次数、理由、预计分钟。
 *
 * 说明：规划器假设建议复习按 Good 通过，才能给出"上限"；实际用户答错会由
 * 每日调度重新收敛。它不会偷偷修改全局参数，冲刺保持率只存在于 [ExamModePolicy]。
 */
class ExamPlanner(
    private val scheduler: Fsrs6Scheduler = Fsrs6Scheduler(),
    private val policy: ExamModePolicy = ExamModePolicy(),
) {

    enum class ExamAction {
        /** 还没有记忆状态，需要新学。 */
        START_NEW,

        /** 今天就应该复习（到期 / 最后一周覆盖优先）。 */
        REVIEW_NOW,

        /** 按原计划会错过考前目标，建议提前。 */
        ADVANCE,

        /** 已达标，保持即可。 */
        HOLD,
    }

    data class CardInput(
        val card: KnowledgeCard,
        /** null 表示新卡。 */
        val state: MemoryState?,
        /** 考纲权重：1.0 普通，1.5 高频，2.0 必考。 */
        val weight: Double = 1.0,
    )

    data class CardPlan(
        val cardId: String,
        val title: String,
        val weight: Double,
        /** 不做任何额外复习时，考试日的 R。 */
        val predictedRetention: Double,
        /** 按建议复习后，考试日的 R。 */
        val projectedRetention: Double,
        val targetRetention: Double,
        val action: ExamAction,
        val priority: Double,
        val recommendedReviewAt: Long?,
        val reviewsBeforeExam: Int,
        val minutes: Int,
        val reason: String,
    )

    data class Plan(
        val examDate: LocalDate,
        val daysUntilExam: Int,
        val window: ExamWindow,
        val cards: List<CardPlan>,
        /** 不干预时的加权期望保持率之和。 */
        val baselineValue: Double,
        /** 执行建议后的加权期望保持率之和。 */
        val projectedValue: Double,
        /** 理论最大值 Σ v_i。 */
        val maxValue: Double,
        /** 不干预时的加权覆盖率。 */
        val baselineCoverage: Double,
        /** 执行建议后的加权覆盖率。 */
        val projectedCoverage: Double,
        val todayQueue: List<String>,
        val todayMinutes: Int,
        val coverageThreshold: Double,
    )

    fun plan(
        examDate: LocalDate,
        cards: List<CardInput>,
        now: Long = System.currentTimeMillis(),
        dailyMinutes: Int = 60,
        coverageThreshold: Double = policy.coverageThreshold,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Plan {
        require(dailyMinutes >= 5) { "dailyMinutes must be >= 5" }
        require(coverageThreshold in 0.50..0.99) { "coverageThreshold must be 0.50..0.99" }

        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val daysUntilExam = ChronoUnit.DAYS.between(today, examDate).toInt()
        val window = policy.window(daysUntilExam)
        val weightSum = cards.sumOf { it.weight.coerceAtLeast(0.0) }

        if (cards.isEmpty() || window == ExamWindow.PAST) {
            return Plan(
                examDate = examDate,
                daysUntilExam = daysUntilExam,
                window = window,
                cards = emptyList(),
                baselineValue = 0.0,
                projectedValue = 0.0,
                maxValue = if (cards.isEmpty()) 0.0 else weightSum,
                baselineCoverage = 0.0,
                projectedCoverage = 0.0,
                todayQueue = emptyList(),
                todayMinutes = 0,
                coverageThreshold = coverageThreshold,
            )
        }

        val examAt = examDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val coverageFirst = policy.coverageFirst(daysUntilExam)

        val cardPlans = cards.map { input ->
            val target = policy.retention(input.weight, daysUntilExam)
            val simulated = simulate(
                input = input,
                targetRetention = target,
                now = now,
                examAt = examAt,
                coverageFirst = coverageFirst,
                coverageThreshold = coverageThreshold,
            )
            val dueNow = input.state?.dueAt?.let { it <= now } == true
            val action = when {
                input.state == null -> ExamAction.START_NEW
                coverageFirst && simulated.baselineRetention < coverageThreshold -> ExamAction.REVIEW_NOW
                simulated.baselineRetention < target && dueNow -> ExamAction.REVIEW_NOW
                simulated.baselineRetention < target -> ExamAction.ADVANCE
                dueNow -> ExamAction.REVIEW_NOW
                else -> ExamAction.HOLD
            }
            val recommendedAt = if (action == ExamAction.HOLD) {
                null
            } else {
                simulated.firstReviewAt ?: now
            }
            val minutes = if (action == ExamAction.HOLD) 0 else estimateMinutes(input)
            val priority = priorityOf(
                input = input,
                baselineRetention = simulated.baselineRetention,
                targetRetention = target,
                coverageThreshold = coverageThreshold,
                window = window,
                dueNow = dueNow,
            )
            CardPlan(
                cardId = input.card.id,
                title = input.card.title,
                weight = input.weight.coerceAtLeast(0.0),
                predictedRetention = simulated.baselineRetention,
                projectedRetention = simulated.projectedRetention,
                targetRetention = target,
                action = action,
                priority = priority,
                recommendedReviewAt = recommendedAt,
                reviewsBeforeExam = simulated.reviews,
                minutes = minutes,
                reason = reasonOf(
                    input = input,
                    action = action,
                    simulated = simulated,
                    target = target,
                    coverageFirst = coverageFirst,
                    coverageThreshold = coverageThreshold,
                ),
            )
        }.sortedWith(
            compareByDescending<CardPlan> { it.priority }
                .thenByDescending { it.weight }
                .thenBy { it.cardId },
        )

        val baselineValue = cardPlans.sumOf { it.weight * it.predictedRetention }
        val projectedValue = cardPlans.sumOf { it.weight * it.projectedRetention }
        val baselineCoverage = weightedCoverage(cardPlans, coverageThreshold) { it.predictedRetention }
        val projectedCoverage = weightedCoverage(cardPlans, coverageThreshold) { it.projectedRetention }

        val endOfToday = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        var todayMinutes = 0
        val todayQueue = mutableListOf<String>()
        for (card in cardPlans) {
            if (card.action == ExamAction.HOLD) continue
            val at = card.recommendedReviewAt ?: continue
            if (at > endOfToday) continue
            val minutes = card.minutes.coerceAtLeast(1)
            if (todayMinutes + minutes > dailyMinutes && todayQueue.isNotEmpty()) continue
            todayQueue += card.cardId
            todayMinutes += minutes
            if (todayMinutes >= dailyMinutes) break
        }

        return Plan(
            examDate = examDate,
            daysUntilExam = daysUntilExam,
            window = window,
            cards = cardPlans,
            baselineValue = baselineValue,
            projectedValue = projectedValue,
            maxValue = weightSum,
            baselineCoverage = baselineCoverage,
            projectedCoverage = projectedCoverage,
            todayQueue = todayQueue,
            todayMinutes = todayMinutes,
            coverageThreshold = coverageThreshold,
        )
    }

    // ---------------------------------------------------------------------
    // 模拟
    // ---------------------------------------------------------------------

    private data class Simulated(
        val baselineRetention: Double,
        val projectedRetention: Double,
        val reviews: Int,
        val firstReviewAt: Long?,
    )

    private fun simulate(
        input: CardInput,
        targetRetention: Double,
        now: Long,
        examAt: Long,
        coverageFirst: Boolean,
        coverageThreshold: Double,
    ): Simulated {
        val baseline = input.state?.let { scheduler.retrievability(it, examAt) } ?: 0.0

        if (examAt <= now) {
            return Simulated(baseline, baseline, reviews = 0, firstReviewAt = null)
        }

        val retentionScheduler = scheduler.withDesiredRetention(targetRetention)
        var current: MemoryState
        var reviews = 0
        var firstReviewAt: Long? = null

        if (input.state == null || input.state.lastReviewAt == null) {
            current = retentionScheduler.initialReview(
                cardId = input.card.id,
                grade = ReviewGrade.GOOD,
                now = now,
                masteryAfter = input.state?.mastery ?: 0.0,
            ).state
            reviews = 1
            firstReviewAt = now
        } else {
            current = input.state
            val dueNow = current.dueAt <= now
            val needsReview = baseline < targetRetention ||
                dueNow ||
                (coverageFirst && baseline < coverageThreshold)
            if (needsReview) {
                current = retentionScheduler.reviewDetailed(
                    state = current,
                    grade = ReviewGrade.GOOD,
                    now = now,
                    masteryAfter = current.mastery,
                ).state
                reviews = 1
                firstReviewAt = now
            }
        }

        var guard = 0
        if (reviews > 0) {
            while (current.dueAt < examAt && reviews < MAX_SIMULATED_REVIEWS && guard++ < MAX_SIMULATED_REVIEWS) {
                current = retentionScheduler.reviewDetailed(
                    state = current,
                    grade = ReviewGrade.GOOD,
                    now = current.dueAt,
                    masteryAfter = current.mastery,
                ).state
                reviews++
            }
        }

        var projected = scheduler.retrievability(current, examAt)
        var cramGuard = 0
        while (projected < targetRetention &&
            reviews > 0 &&
            cramGuard++ < MAX_CRAM_ROUNDS &&
            reviews < MAX_SIMULATED_REVIEWS
        ) {
            val interval = retentionScheduler.nextIntervalDays(current.stability, targetRetention)
            val latest = examAt - interval * Fsrs6Scheduler.DAY_MILLIS
            val last = current.lastReviewAt ?: Long.MIN_VALUE
            if (latest <= now || latest <= last) break
            current = retentionScheduler.reviewDetailed(
                state = current,
                grade = ReviewGrade.GOOD,
                now = latest,
                masteryAfter = current.mastery,
            ).state
            reviews++
            projected = scheduler.retrievability(current, examAt)
        }

        return Simulated(
            baselineRetention = baseline.coerceIn(0.0, 1.0),
            projectedRetention = projected.coerceIn(0.0, 1.0),
            reviews = reviews,
            firstReviewAt = firstReviewAt,
        )
    }

    // ---------------------------------------------------------------------
    // 排序与文案
    // ---------------------------------------------------------------------

    private fun priorityOf(
        input: CardInput,
        baselineRetention: Double,
        targetRetention: Double,
        coverageThreshold: Double,
        window: ExamWindow,
        dueNow: Boolean,
    ): Double {
        val gap = max(0.0, targetRetention - baselineRetention)
        val coverageGap = if (baselineRetention < coverageThreshold) 1.0 else 0.0
        val windowFactor = when (window) {
            ExamWindow.FINAL_WEEK -> 2.0
            ExamWindow.SPRINT -> 1.4
            ExamWindow.NORMAL -> 1.0
            ExamWindow.PAST -> 0.5
        }
        val dueFactor = if (dueNow) 1.3 else 1.0
        return input.weight.coerceAtLeast(0.0) *
            (0.20 + gap + 0.50 * coverageGap) *
            windowFactor *
            dueFactor
    }

    private fun reasonOf(
        input: CardInput,
        action: ExamAction,
        simulated: Simulated,
        target: Double,
        coverageFirst: Boolean,
        coverageThreshold: Double,
    ): String {
        val predicted = pct(simulated.baselineRetention)
        val projected = pct(simulated.projectedRetention)
        val targetText = pct(target)
        return when (action) {
            ExamAction.START_NEW -> "新卡：考前需要先建立第一遍记忆，预计 ${simulated.reviews} 次复习"
            ExamAction.REVIEW_NOW -> when {
                coverageFirst && simulated.baselineRetention < coverageThreshold ->
                    "最后一周覆盖优先：考试日 R=$predicted%，低于过线阈值 ${pct(coverageThreshold)}%"

                input.state?.dueAt?.let { it <= (simulated.firstReviewAt ?: Long.MAX_VALUE) } == true ->
                    "已到期：考试日 R=$predicted%，今天复习可提到 $projected%"

                else -> "今天复习：考试日 R=$predicted%，目标 $targetText%"
            }

            ExamAction.ADVANCE ->
                "提前复习：按原到期日考试日 R 只有 $predicted%，今天先拉一次到 $projected%"

            ExamAction.HOLD ->
                "保持：考试日 R=$predicted% 已达标（目标 $targetText%），不必提前"
        }
    }

    private fun estimateMinutes(input: CardInput): Int {
        val mastery = input.state?.mastery ?: 0.0
        val raw = 3.0 + 1.2 * input.card.difficulty + 4.0 * (1.0 - mastery.coerceIn(0.0, 1.0))
        return raw.roundToInt().coerceIn(3, 15)
    }

    private fun weightedCoverage(
        cards: List<CardPlan>,
        threshold: Double,
        retention: (CardPlan) -> Double,
    ): Double {
        val total = cards.sumOf { it.weight }
        if (total <= 0.0) return 0.0
        val covered = cards.sumOf { if (retention(it) >= threshold) it.weight else 0.0 }
        return covered / total
    }

    private fun pct(value: Double): Int = (value.coerceIn(0.0, 1.0) * 100).roundToInt()

    companion object {
        const val MAX_SIMULATED_REVIEWS: Int = 64
        const val MAX_CRAM_ROUNDS: Int = 3
    }
}
