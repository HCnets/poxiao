package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.model.ZhijingConfig
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 每日计划合成器（FSRS-6 版）。
 *
 * 60 分钟基线：新学 15 / 到期复习 30 / 刷题 15，并预留 10%–15% 缓冲。
 * 实际实现按比例缩放，保证总内容不超过 `总预算 × (1 - bufferRatio)`。
 *
 * 规则优先级：
 * 1. 到期复习是硬需求，先排；
 * 2. 到期积压超过每日预算 50% 时，新学归零，只清复习；
 * 3. 剩余预算给新卡，再给刷题/考前模拟；
 * 4. 预算极小或显式请求时，输出 5 分钟最低版（最多 2 项）；
 * 5. 同输入同输出：所有排序都有 cardId 兜底。
 *
 * 与 [ExamCountdownPlanner] 的分工：
 * - 倒排规划器负责"从今天到考前的整条路径"；
 * - 本合成器负责"今天只有 60（或 5）分钟，具体做哪些、各几分钟、为什么"。
 */
class DailyPlanComposer(
    private val scheduler: Fsrs6Scheduler = Fsrs6Scheduler(),
    private val config: ZhijingConfig = ZhijingConfig(),
) {

    data class CardInput(
        val card: KnowledgeCard,
        val state: MemoryState?,
        /** 考纲/真题权重：1.0 普通，1.5 高频，2.0 必考。 */
        val weight: Double = 1.0,
        /** 是否有可判分的题；没有就只排读卡/复习，不排刷题。 */
        val hasQuestions: Boolean = true,
    )

    data class Budget(
        val totalMinutes: Int = DEFAULT_TOTAL_MINUTES,
        val newShare: Double = 0.25,
        val reviewShare: Double = 0.50,
        val practiceShare: Double = 0.25,
        val bufferRatio: Double = DEFAULT_BUFFER_RATIO,
    ) {
        init {
            require(totalMinutes in 5..240) { "totalMinutes must be 5..240" }
            require(newShare in 0.0..1.0) { "newShare must be 0..1" }
            require(reviewShare in 0.0..1.0) { "reviewShare must be 0..1" }
            require(practiceShare in 0.0..1.0) { "practiceShare must be 0..1" }
            require(abs(newShare + reviewShare + practiceShare - 1.0) <= 1e-6) {
                "shares must sum to 1.0"
            }
            require(bufferRatio in 0.10..0.15) { "bufferRatio must be 0.10..0.15" }
        }

        val bufferMinutes: Int
            get() = max(1, (totalMinutes * bufferRatio).roundToInt())
                .coerceAtMost(max(1, totalMinutes - 1))

        val contentMinutes: Int
            get() = (totalMinutes - bufferMinutes).coerceAtLeast(1)

        val newBudget: Int
            get() = (contentMinutes * newShare).roundToInt()

        val reviewBudget: Int
            get() = (contentMinutes * reviewShare).roundToInt()

        val practiceBudget: Int
            get() = (contentMinutes - newBudget - reviewBudget).coerceAtLeast(0)
    }

    fun compose(
        today: LocalDate,
        target: ExamTarget? = null,
        cards: List<CardInput>,
        now: Long = System.currentTimeMillis(),
        availableMinutes: Int? = null,
        minimumMode: Boolean = false,
    ): DailyPlan {
        val requested = (availableMinutes ?: target?.dailyMinutes ?: DEFAULT_TOTAL_MINUTES)
            .coerceIn(5, 240)

        if (cards.isEmpty()) {
            return DailyPlan(
                date = today,
                items = emptyList(),
                totalMinutes = 0,
                overloaded = false,
                summary = "还没有知识卡。先在一页笔记里生成记忆卡。",
                bufferMinutes = requested,
                minimumMode = minimumMode,
            )
        }

        val budget = Budget(totalMinutes = requested)
        val daysUntilExam = target?.let { ChronoUnit.DAYS.between(today, it.examDate) }
            ?: Long.MAX_VALUE
        val due = cards
            .filter { it.state != null && it.state.reps > 0 && it.state.dueAt <= now }
            .sortedWith(
                compareByDescending<CardInput> { reviewPriority(it, now, daysUntilExam) }
                    .thenBy { it.card.id },
            )
        val dueMinutes = due.sumOf { estimateMinutes(it) }
        val backlogRatio = dueMinutes.toDouble() / requested.toDouble()

        if (minimumMode || requested <= MINIMUM_MODE_THRESHOLD) {
            return composeMinimum(
                today = today,
                due = due,
                allCards = cards,
                now = now,
                requested = requested,
                daysUntilExam = daysUntilExam,
                dueMinutes = dueMinutes,
                backlogRatio = backlogRatio,
            )
        }

        val newLearningEnabled = backlogRatio <= BACKLOG_NEW_LEARNING_CUTOFF
        val selectedReview = mutableListOf<CardInput>()
        val selectedNew = mutableListOf<CardInput>()
        val items = mutableListOf<PlanItem>()

        var reviewUsed = 0
        for (input in due) {
            val remaining = budget.reviewBudget - reviewUsed
            if (remaining <= 0) break
            val full = estimateMinutes(input)
            val minutes = when {
                full <= remaining -> full
                selectedReview.isEmpty() -> remaining
                else -> continue
            }
            items += reviewItem(today, input, minutes, now, daysUntilExam)
            selectedReview += input
            reviewUsed += minutes
        }

        var newUsed = 0
        if (newLearningEnabled) {
            val newCandidates = cards
                .filter { it.state == null || it.state.reps == 0 }
                .filter { input -> selectedReview.none { it.card.id == input.card.id } }
                .sortedWith(
                    compareByDescending<CardInput> { newPriority(it, daysUntilExam) }
                        .thenBy { it.card.id },
                )
            for (input in newCandidates) {
                val remaining = budget.newBudget - newUsed
                if (remaining <= 0) break
                val full = estimateMinutes(input)
                val minutes = when {
                    full <= remaining -> full
                    selectedNew.isEmpty() && selectedReview.isEmpty() -> remaining
                    else -> continue
                }
                items += newItem(today, input, minutes, daysUntilExam)
                selectedNew += input
                newUsed += minutes
            }
        }

        var practiceUsed = 0
        val practiceCandidates = (selectedReview + selectedNew)
            .filter { it.hasQuestions }
            .sortedWith(
                compareByDescending<CardInput> { practicePriority(it, daysUntilExam) }
                    .thenBy { it.card.id },
            )
        var practiceIndex = 0
        for (input in practiceCandidates) {
            if (practiceUsed >= budget.practiceBudget) break
            if (practiceIndex >= MAX_PRACTICE_ITEMS) break
            val remaining = budget.practiceBudget - practiceUsed
            val minutes = minOf(PRACTICE_SLICE_MINUTES, remaining)
            if (minutes < 1) break
            val kind = if (isExamSprint(daysUntilExam) && input.weight >= HIGH_WEIGHT) {
                PlanItemKind.EXAM_SIM
            } else {
                PlanItemKind.PRACTICE
            }
            items += PlanItem(
                id = "dp-${today}-practice-${practiceIndex}-${input.card.id}",
                planDate = today,
                cardId = input.card.id,
                questionId = null,
                kind = kind,
                minutes = minutes,
                priority = practicePriority(input, daysUntilExam),
                reason = if (kind == PlanItemKind.EXAM_SIM) {
                    "考前模拟：高频考点刷题"
                } else {
                    "刷题：巩固今天复习的卡"
                },
                status = PlanItemStatus.PENDING,
            )
            practiceUsed += minutes
            practiceIndex++
        }

        val deferred = (due.size - selectedReview.size).coerceAtLeast(0)
        val totalMinutes = reviewUsed + newUsed + practiceUsed
        val buffer = (requested - totalMinutes).coerceAtLeast(0)
        val overloaded = deferred > 0 || dueMinutes > requested

        return DailyPlan(
            date = today,
            items = items,
            totalMinutes = totalMinutes,
            overloaded = overloaded,
            summary = summaryOf(
                count = items.size,
                totalMinutes = totalMinutes,
                buffer = buffer,
                deferred = deferred,
                backlogRatio = backlogRatio,
                newLearningEnabled = newLearningEnabled,
            ),
            bufferMinutes = buffer,
            newMinutes = newUsed,
            reviewMinutes = reviewUsed,
            practiceMinutes = practiceUsed,
            backlogRatio = backlogRatio,
            minimumMode = false,
            deferredReviews = deferred,
        )
    }

    // ---------------------------------------------------------------------
    // 5 分钟最低版
    // ---------------------------------------------------------------------

    private fun composeMinimum(
        today: LocalDate,
        due: List<CardInput>,
        allCards: List<CardInput>,
        now: Long,
        requested: Int,
        daysUntilExam: Long,
        dueMinutes: Int,
        backlogRatio: Double,
    ): DailyPlan {
        val cap = min(requested, MINIMUM_SESSION_MINUTES)
        val items = mutableListOf<PlanItem>()
        val first = due.firstOrNull()
            ?: allCards.sortedWith(
                compareByDescending<CardInput> { newPriority(it, daysUntilExam) }
                    .thenBy { it.card.id },
            ).firstOrNull()

        if (first == null) {
            return DailyPlan(
                date = today,
                items = emptyList(),
                totalMinutes = 0,
                overloaded = false,
                summary = "5 分钟最低版：今天没有可安排的卡。",
                minimumMode = true,
            )
        }

        val hasDue = due.isNotEmpty()
        val second = if (hasDue) {
            due.drop(1).firstOrNull()
                ?: first.takeIf { cap > MINIMUM_REVIEW_MINUTES }
        } else {
            null
        }

        if (second != null && cap > MINIMUM_REVIEW_MINUTES) {
            val firstMinutes = MINIMUM_REVIEW_MINUTES
            val secondMinutes = cap - firstMinutes
            items += reviewItem(today, first, firstMinutes, now, daysUntilExam)
            items += PlanItem(
                id = "dp-${today}-minimum-practice-${second.card.id}",
                planDate = today,
                cardId = second.card.id,
                questionId = null,
                kind = PlanItemKind.PRACTICE,
                minutes = secondMinutes,
                priority = practicePriority(second, daysUntilExam),
                reason = "5 分钟最低版：再刷一道题保持手感",
                status = PlanItemStatus.PENDING,
            )
        } else {
            val minutes = cap.coerceAtLeast(1)
            items += if (hasDue) {
                reviewItem(today, first, minutes, now, daysUntilExam)
            } else {
                PlanItem(
                    id = "dp-${today}-minimum-practice-${first.card.id}",
                    planDate = today,
                    cardId = first.card.id,
                    questionId = null,
                    kind = PlanItemKind.PRACTICE,
                    minutes = minutes,
                    priority = practicePriority(first, daysUntilExam),
                    reason = "5 分钟最低版：先碰一张卡，别断节奏",
                    status = PlanItemStatus.PENDING,
                )
            }
        }

        val totalMinutes = items.sumOf { it.minutes }
        val newCard = !hasDue && (first.state == null || first.state.reps == 0)
        return DailyPlan(
            date = today,
            items = items,
            totalMinutes = totalMinutes,
            overloaded = dueMinutes > cap,
            summary = "5 分钟最低版：${items.size} 项 · 约 $totalMinutes 分钟",
            bufferMinutes = 0,
            newMinutes = if (newCard) totalMinutes else 0,
            reviewMinutes = if (hasDue) items.firstOrNull { it.kind == PlanItemKind.REVIEW }?.minutes ?: 0 else 0,
            practiceMinutes = when {
                newCard -> 0
                hasDue -> items.filter { it.kind != PlanItemKind.REVIEW }.sumOf { it.minutes }
                else -> totalMinutes
            },
            backlogRatio = backlogRatio,
            minimumMode = true,
            deferredReviews = (due.size - 1).coerceAtLeast(0),
        )
    }

    // ---------------------------------------------------------------------
    // 计划项与排序
    // ---------------------------------------------------------------------

    private fun reviewItem(
        today: LocalDate,
        input: CardInput,
        minutes: Int,
        now: Long,
        daysUntilExam: Long,
    ): PlanItem {
        val state = input.state
        val retention = state?.let { scheduler.retrievability(it, now) } ?: 0.0
        val overdueDays = state?.let { max(0L, now - it.dueAt) / Fsrs6Scheduler.DAY_MILLIS } ?: 0L
        return PlanItem(
            id = "dp-${today}-review-${input.card.id}",
            planDate = today,
            cardId = input.card.id,
            questionId = null,
            kind = PlanItemKind.REVIEW,
            minutes = minutes,
            priority = reviewPriority(input, now, daysUntilExam),
            reason = if (overdueDays > 0) {
                "到期复习：已逾期 $overdueDays 天，R=${pct(retention)}%"
            } else {
                "到期复习：R=${pct(retention)}%"
            },
            status = PlanItemStatus.PENDING,
        )
    }

    private fun newItem(
        today: LocalDate,
        input: CardInput,
        minutes: Int,
        daysUntilExam: Long,
    ): PlanItem = PlanItem(
        id = "dp-${today}-new-${input.card.id}",
        planDate = today,
        cardId = input.card.id,
        questionId = null,
        kind = PlanItemKind.PRACTICE,
        minutes = minutes,
        priority = newPriority(input, daysUntilExam),
        reason = "新卡：先建立第一遍记忆",
        status = PlanItemStatus.PENDING,
    )

    private fun reviewPriority(input: CardInput, now: Long, daysUntilExam: Long): Double {
        val retention = input.state?.let { scheduler.retrievability(it, now) } ?: 0.0
        val overdueDays = input.state?.let { max(0L, now - it.dueAt) } ?: 0L
        val overdueFactor = 1.0 + min(overdueDays.toDouble() / Fsrs6Scheduler.DAY_MILLIS, 30.0) / 30.0
        val importance = input.card.importance.coerceIn(1, 3).toDouble()
        val examBoost = when {
            daysUntilExam <= FINAL_WEEK_DAYS -> 1.5
            daysUntilExam <= SPRINT_DAYS -> 1.2
            else -> 1.0
        }
        return input.weight.coerceAtLeast(0.0) * importance *
            (1.0 - retention + 0.05) * overdueFactor * examBoost
    }

    private fun newPriority(input: CardInput, daysUntilExam: Long): Double {
        val importance = input.card.importance.coerceIn(1, 3).toDouble()
        val difficultyBoost = 1.0 + input.card.difficulty.coerceIn(1, 5) * 0.10
        val examBoost = if (daysUntilExam <= SPRINT_DAYS) 1.3 else 1.0
        return input.weight.coerceAtLeast(0.0) * importance * difficultyBoost * examBoost
    }

    private fun practicePriority(input: CardInput, daysUntilExam: Long): Double {
        val importance = input.card.importance.coerceIn(1, 3).toDouble()
        val sprintBonus = if (isExamSprint(daysUntilExam) && input.weight >= HIGH_WEIGHT) 1.5 else 1.0
        return input.weight.coerceAtLeast(0.0) * importance * sprintBonus
    }

    // ---------------------------------------------------------------------
    // 工具
    // ---------------------------------------------------------------------

    private fun estimateMinutes(input: CardInput): Int {
        val mastery = input.state?.mastery ?: 0.0
        val raw = 3.0 + 1.2 * input.card.difficulty + 4.0 * (1.0 - mastery.coerceIn(0.0, 1.0))
        return raw.roundToInt().coerceIn(config.minCardMinutes, config.maxCardMinutes)
    }

    private fun summaryOf(
        count: Int,
        totalMinutes: Int,
        buffer: Int,
        deferred: Int,
        backlogRatio: Double,
        newLearningEnabled: Boolean,
    ): String {
        if (count == 0) return "今天没有可安排的项，保持节奏即可。"
        val parts = mutableListOf("今日 $count 项", "约 $totalMinutes 分钟", "缓冲 $buffer 分钟")
        if (!newLearningEnabled) {
            parts += "积压 ${pct(backlogRatio)}%，新学暂停"
        }
        if (deferred > 0) {
            parts += "还有 $deferred 张到期卡顺延"
        }
        return parts.joinToString(" · ")
    }

    private fun isExamSprint(daysUntilExam: Long): Boolean =
        daysUntilExam in 0..FINAL_WEEK_DAYS

    private fun pct(value: Double): Int = (value.coerceIn(0.0, 1.0) * 100).roundToInt()

    companion object {
        const val DEFAULT_TOTAL_MINUTES: Int = 60
        const val DEFAULT_BUFFER_RATIO: Double = 0.12
        const val BACKLOG_NEW_LEARNING_CUTOFF: Double = 0.50
        const val MINIMUM_MODE_THRESHOLD: Int = 10
        const val MINIMUM_SESSION_MINUTES: Int = 5
        const val MINIMUM_REVIEW_MINUTES: Int = 3
        const val PRACTICE_SLICE_MINUTES: Int = 5
        const val MAX_PRACTICE_ITEMS: Int = 4
        const val HIGH_WEIGHT: Double = 1.5
        const val FINAL_WEEK_DAYS: Long = 7
        const val SPRINT_DAYS: Long = 42
    }
}
