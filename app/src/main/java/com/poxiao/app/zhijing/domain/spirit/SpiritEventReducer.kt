package com.poxiao.app.zhijing.domain.spirit

import com.poxiao.app.zhijing.domain.model.ReviewGrade

/**
 * 经验规则集中在这里，方便产品调参和单测锁定。
 *
 * 规则总览：
 * - AGAIN：0 XP（允许“完成复习但没学会”不产生经验）；
 * - HARD / GOOD / EASY：1 / 2 / 3 XP；
 * - 答对额外 +1 XP；
 * - 连续天数：每新增 1 天 +3 XP，3/7/14/30 天各发一次里程碑；
 * - 考试计划：5 XP 基础 + 每项 2 XP，单次上限 40 XP。
 */
object SpiritExperienceRules {

    const val REVIEW_HARD: Int = 1
    const val REVIEW_GOOD: Int = 2
    const val REVIEW_EASY: Int = 3
    const val CORRECT_BONUS: Int = 1

    const val STREAK_DAY: Int = 3

    const val EXAM_PLAN_BASE: Int = 5
    const val EXAM_PLAN_PER_ITEM: Int = 2
    const val EXAM_PLAN_MAX: Int = 40

    /** 连续天数里程碑：天数 to 一次性奖励。 */
    val STREAK_MILESTONES: List<Pair<Int, Int>> = listOf(
        3 to 5,
        7 to 10,
        14 to 20,
        30 to 40,
    )

    /** 一次复习带来的经验。AGAIN 永远为 0，即使上游错误地把 correct 置为 true。 */
    fun reviewXp(grade: ReviewGrade, correct: Boolean): Int {
        val base = when (grade) {
            ReviewGrade.AGAIN -> 0
            ReviewGrade.HARD -> REVIEW_HARD
            ReviewGrade.GOOD -> REVIEW_GOOD
            ReviewGrade.EASY -> REVIEW_EASY
        }
        if (grade == ReviewGrade.AGAIN) return 0
        return base + if (correct) CORRECT_BONUS else 0
    }

    /**
     * 连续天数经验。
     *
     * @param previousAwardedDays 历史已经发放过经验的最高连续天数
     * @param days 本次上报的连续天数
     */
    fun streakXp(previousAwardedDays: Int, days: Int): Int {
        val previous = previousAwardedDays.coerceAtLeast(0)
        val normalizedDays = days.coerceAtLeast(0)
        // 用 Long 计算，避免损坏的超大天数在 Int 乘法时溢出成负数。
        val deltaDays = (normalizedDays.toLong() - previous.toLong()).coerceAtLeast(0L)
        val perDay = deltaDays * STREAK_DAY
        val milestone = STREAK_MILESTONES
            .filter { (milestoneDay, _) -> milestoneDay > previous && milestoneDay <= normalizedDays }
            .sumOf { (_, bonus) -> bonus.toLong() }
        return (perDay + milestone)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
    }

    /** 一次考试计划完成的经验，带单次上限。 */
    fun examPlanXp(items: Int): Int {
        val safeItems = items.coerceAtLeast(0)
        val raw = EXAM_PLAN_BASE.toLong() + safeItems.toLong() * EXAM_PLAN_PER_ITEM
        return raw.coerceAtMost(EXAM_PLAN_MAX.toLong()).toInt().coerceAtLeast(0)
    }
}

/** 一次事件归约的完整结果：新账本 + 经验增量 + 可渲染状态。 */
data class SpiritReduction(
    val progress: SpiritProgress,
    val state: SpiritState,
    val experienceDelta: Int,
    /** 当本次归约跨过阶段阈值时的跃迁记录；否则为 null。 */
    val stageUp: SpiritStageUp? = null,
    /** 批量重放期间发生的全部跃迁，按事件顺序排列。 */
    val stageUps: List<SpiritStageUp> = emptyList(),
)

/**
 * 事件 → 经验增量 → 阶段/心情/建议。
 *
 * 这是灵宠成长层唯一的写入口：ViewModel 只上报真实事件，
 * 不直接修改 experience，也不直接调用 StateBuilder 生成“假成长”。
 */
class SpiritEventReducer(
    private val stateBuilder: SpiritStateBuilder = SpiritStateBuilder(),
    private val stagePlanner: SpiritStagePlanner = SpiritStagePlanner(),
) {

    fun reduce(
        progress: SpiritProgress,
        event: SpiritEvent,
        identitySeed: String = SpiritGenomePlanner.DEFAULT_IDENTITY_SEED,
    ): SpiritReduction {
        val current = progress.normalized()
        val fromStage = stagePlanner.plan(current.experience)
        val (next, delta) = when (event) {
            is SpiritEvent.ReviewCompleted -> applyReview(current, event)
            is SpiritEvent.StreakAdvanced -> applyStreak(current, event)
            is SpiritEvent.ExamPlanCompleted -> applyExamPlan(current, event)
        }
        val normalizedNext = next.copy(
            experience = (current.experience.toLong() + delta.toLong())
                .coerceIn(0L, Int.MAX_VALUE.toLong())
                .toInt(),
        )
        val newState = stateBuilder.build(normalizedNext, identitySeed)
        val stageUp = if (newState.stage > fromStage.stage) {
            SpiritStageUp(
                fromStage = fromStage.stage,
                toStage = newState.stage,
                fromStageName = fromStage.stageName,
                toStageName = newState.stageName,
                atMillis = event.atMillis.coerceAtLeast(0L),
            )
        } else {
            null
        }
        return SpiritReduction(
            progress = normalizedNext,
            state = newState,
            experienceDelta = delta,
            stageUp = stageUp,
            stageUps = listOfNotNull(stageUp),
        )
    }

    /** 批量重放，用于冷启动时从事件日志恢复账本。 */
    fun reduceAll(
        progress: SpiritProgress,
        events: List<SpiritEvent>,
        identitySeed: String = SpiritGenomePlanner.DEFAULT_IDENTITY_SEED,
    ): SpiritReduction {
        var current = progress.normalized()
        var totalDelta = 0
        var lastState: SpiritState? = null
        val stageUps = mutableListOf<SpiritStageUp>()
        events.forEach { event ->
            val reduction = reduce(current, event, identitySeed)
            current = reduction.progress
            totalDelta += reduction.experienceDelta
            lastState = reduction.state
            stageUps += reduction.stageUps
        }
        return SpiritReduction(
            progress = current,
            state = lastState ?: stateBuilder.build(current, identitySeed),
            experienceDelta = totalDelta,
            stageUp = stageUps.lastOrNull(),
            stageUps = stageUps,
        )
    }

    private fun applyReview(
        progress: SpiritProgress,
        event: SpiritEvent.ReviewCompleted,
    ): Pair<SpiritProgress, Int> {
        val delta = SpiritExperienceRules.reviewXp(event.grade, event.correct)
        val next = progress.copy(
            reviewsCompleted = progress.reviewsCompleted + 1,
            correctReviews = progress.correctReviews + if (event.correct) 1 else 0,
            incorrectReviews = progress.incorrectReviews + if (event.correct) 0 else 1,
            lastEventAt = mergeTimestamp(progress.lastEventAt, event.atMillis),
        )
        return next to delta
    }

    private fun applyStreak(
        progress: SpiritProgress,
        event: SpiritEvent.StreakAdvanced,
    ): Pair<SpiritProgress, Int> {
        val days = event.days.coerceAtLeast(0)
        val delta = SpiritExperienceRules.streakXp(progress.awardedStreakDays, days)
        val next = progress.copy(
            currentStreakDays = days,
            bestStreakDays = maxOf(progress.bestStreakDays, days),
            awardedStreakDays = maxOf(progress.awardedStreakDays, days),
            lastEventAt = mergeTimestamp(progress.lastEventAt, event.atMillis),
        )
        return next to delta
    }

    private fun applyExamPlan(
        progress: SpiritProgress,
        event: SpiritEvent.ExamPlanCompleted,
    ): Pair<SpiritProgress, Int> {
        val targetId = event.targetId
        val alreadyCompleted = targetId.isNotBlank() && targetId in progress.completedExamTargetIds
        if (alreadyCompleted) return progress to 0

        val items = event.items.coerceAtLeast(0)
        val delta = SpiritExperienceRules.examPlanXp(items)
        val updatedTargetIds = if (targetId.isBlank()) {
            progress.completedExamTargetIds
        } else {
            (progress.completedExamTargetIds + targetId).takeLast(MAX_REMEMBERED_TARGETS)
        }
        val next = progress.copy(
            examPlansCompleted = progress.examPlansCompleted + 1,
            planItemsCompleted = progress.planItemsCompleted + items,
            completedExamTargetIds = updatedTargetIds,
            lastEventAt = mergeTimestamp(progress.lastEventAt, event.atMillis),
        )
        return next to delta
    }

    private fun mergeTimestamp(previous: Long?, candidate: Long): Long? {
        val safeCandidate = candidate.coerceAtLeast(0L)
        if (safeCandidate == 0L) return previous
        return maxOf(previous ?: 0L, safeCandidate)
    }

    private companion object {
        const val MAX_REMEMBERED_TARGETS: Int = 50
    }
}
