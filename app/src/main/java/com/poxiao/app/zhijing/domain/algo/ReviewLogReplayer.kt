package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.model.CardState
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.model.ReviewLog

/**
 * 复习日志重放器。
 *
 * 用途：
 * - 校验 MemoryState 是否被正确写回（日志是事实源）；
 * - 参数升级后，用同一串日志重新计算"如果一直用新参数会是什么状态"；
 * - 数据修复：MemoryState 丢失时从日志恢复。
 *
 * 重放规则：
 * - 只取 cardId 相同的日志，按 reviewedAt 稳定排序（同一毫秒保留存储追加顺序，
 *   不按 UUID 重排）；
 * - 第一条按新卡初始公式，之后按 FSRS-6 复习公式；
 * - 不读取日志里的 stabilityAfter/difficultyAfter（避免"用答案验证答案"），
 *   而是用 rating + reviewedAt 重新计算；
 * - 若日志版本与当前调度器版本不同，仍按当前参数重放，并在结果里标记 mismatch。
 */
class ReviewLogReplayer(
    private val scheduler: Fsrs6Scheduler = Fsrs6Scheduler(),
) {

    data class ReplayResult(
        val state: CardState,
        val logsApplied: Int,
        val versionMismatch: Boolean,
        val logs: List<ReviewLog>,
    )

    fun replay(cardId: String, logs: List<ReviewLog>): CardState =
        replayDetailed(cardId, logs).state

    fun replayDetailed(cardId: String, logs: List<ReviewLog>): ReplayResult {
        require(cardId.isNotBlank()) { "cardId must not be blank" }
        val relevant = logs
            .filter { it.cardId == cardId }
            .sortedBy { it.reviewedAt }

        if (relevant.isEmpty()) {
            return ReplayResult(
                state = CardState.empty(cardId),
                logsApplied = 0,
                versionMismatch = false,
                logs = emptyList(),
            )
        }

        var state: MemoryState? = null
        var versionMismatch = false

        for (log in relevant) {
            if (log.schedulerVersion != Fsrs6Scheduler.VERSION) {
                versionMismatch = true
            }
            val grade = ReviewGrade.from(log.rating)
            val current = state
            state = if (current == null) {
                scheduler.initialReview(
                    cardId = cardId,
                    grade = grade,
                    now = log.reviewedAt,
                    masteryAfter = 0.0,
                ).state
            } else {
                scheduler.reviewDetailed(
                    state = current,
                    grade = grade,
                    now = log.reviewedAt,
                    masteryAfter = 0.0,
                ).state
            }
        }

        val finalState = requireNotNull(state)
        return ReplayResult(
            state = CardState(
                cardId = cardId,
                stability = finalState.stability,
                difficulty = finalState.difficulty,
                dueAt = finalState.dueAt,
                lastReviewAt = finalState.lastReviewAt,
                reps = finalState.reps,
                lapses = finalState.lapses,
                schedulerVersion = Fsrs6Scheduler.VERSION,
            ),
            logsApplied = relevant.size,
            versionMismatch = versionMismatch,
            logs = relevant,
        )
    }
}
