package com.poxiao.app.zhijing.domain.paper

/**
 * 审核状态机（D2）。
 *
 * 状态语义：
 * - [ReviewStatus.AUTO_VERIFIED]：机器规则通过（**不等于人工审核**），可自动判分/组卷；
 * - [ReviewStatus.NEEDS_REVIEW]：需要人工确认，**不进入可自动判分池**；
 * - [ReviewStatus.APPROVED]：人工通过，`verified=true`；
 * - [ReviewStatus.REJECTED]：拒绝入库，**永不进入审核队列/组卷池**，只能显式 REOPEN 回到待审。
 *
 * 关键红线：
 * - 规则恢复的答案（`answer_recovered*` / `answer_confidence*`）不允许 AUTO_VERIFY；
 * - 客观题没有可用答案不允许 APPROVE/AUTO_VERIFY；
 * - 被去重标记的题不允许 AUTO_VERIFY；
 * - REJECTED 是"软终态"，任何自动流转都不可越过。
 */
enum class ReviewEvent {
    AUTO_VERIFY,
    REQUEST_REVIEW,
    APPROVE,
    REJECT,
    REOPEN,
}

data class ReviewTransition(
    val from: ReviewStatus,
    val event: ReviewEvent,
    val to: ReviewStatus,
    val applied: Boolean,
    val reason: String = "",
)

data class ReviewTransitionResult(
    val question: PaperQuestion,
    val transition: ReviewTransition,
    val warnings: List<String> = emptyList(),
) {
    val changed: Boolean
        get() = transition.applied && transition.from != transition.to
}

class ReviewStateMachine {

    fun transition(
        question: PaperQuestion,
        event: ReviewEvent,
        reason: String = "",
    ): ReviewTransitionResult {
        val from = question.reviewStatus
        val denied = { why: String ->
            ReviewTransitionResult(
                question = question,
                transition = ReviewTransition(
                    from = from,
                    event = event,
                    to = from,
                    applied = false,
                    reason = why.ifBlank { reason },
                ),
            )
        }

        return when (event) {
            ReviewEvent.AUTO_VERIFY -> when {
                from == ReviewStatus.REJECTED -> denied("rejected_requires_reopen")
                from == ReviewStatus.APPROVED -> denied("already_approved")
                question.duplicateOf != null -> denied("duplicate_question")
                !question.hasUsableAnswer -> denied("answer_missing")
                hasBlockingWarnings(question) -> denied("blocking_warning")
                else -> allowed(question, from, ReviewStatus.AUTO_VERIFIED, event, verified = true, reason)
            }

            ReviewEvent.REQUEST_REVIEW -> when (from) {
                ReviewStatus.REJECTED -> denied("rejected_requires_reopen")
                ReviewStatus.NEEDS_REVIEW -> denied("already_pending")
                else -> allowed(question, from, ReviewStatus.NEEDS_REVIEW, event, verified = false, reason)
            }

            ReviewEvent.APPROVE -> when {
                from == ReviewStatus.REJECTED -> denied("rejected_requires_reopen")
                !question.type.requiresManualGrading && !question.hasUsableAnswer -> denied("answer_missing")
                else -> {
                    val warnings = if (question.type.requiresManualGrading && !question.hasUsableAnswer) {
                        listOf("subjective_without_reference_answer")
                    } else {
                        emptyList()
                    }
                    allowed(
                        question = question,
                        from = from,
                        to = ReviewStatus.APPROVED,
                        event = event,
                        verified = true,
                        reason = reason,
                        warnings = warnings,
                    )
                }
            }

            ReviewEvent.REJECT -> when (from) {
                ReviewStatus.REJECTED -> denied("already_rejected")
                else -> allowed(question, from, ReviewStatus.REJECTED, event, verified = false, reason)
            }

            ReviewEvent.REOPEN -> when (from) {
                ReviewStatus.REJECTED -> allowed(
                    question,
                    from,
                    ReviewStatus.NEEDS_REVIEW,
                    event,
                    verified = false,
                    reason,
                )

                else -> denied("not_rejected")
            }
        }
    }

    private fun allowed(
        question: PaperQuestion,
        from: ReviewStatus,
        to: ReviewStatus,
        event: ReviewEvent,
        verified: Boolean,
        reason: String,
        warnings: List<String> = emptyList(),
    ): ReviewTransitionResult = ReviewTransitionResult(
        question = question.copy(reviewStatus = to, verified = verified),
        transition = ReviewTransition(
            from = from,
            event = event,
            to = to,
            applied = true,
            reason = reason,
        ),
        warnings = warnings,
    )

    private fun hasBlockingWarnings(question: PaperQuestion): Boolean =
        question.parseWarnings.any { warning ->
            BLOCKING_WARNING_PREFIXES.any { warning.startsWith(it) }
        }

    companion object {
        /** 这些告警意味着"机器不能自证"，必须人工复核。 */
        val BLOCKING_WARNING_PREFIXES: List<String> = listOf(
            "answer_recovered",
            "answer_low_confidence",
            "answer_confidence",
            "gate_sensitive_word",
            "gate_stem_missing",
            "gate_stem_too_short",
            "gate_options_less_than_two",
            "gate_duplicate",
        )
    }
}

/**
 * 审核队列策略：REJECTED 与 duplicate 永不进入队列。
 *
 * 与 [com.poxiao.app.zhijing.data.local.dao.PaperDao.reviewQueue] 的 SQL 过滤条件保持一致。
 */
object ReviewQueuePolicy {

    fun isQueued(question: PaperQuestion): Boolean =
        question.reviewStatus == ReviewStatus.NEEDS_REVIEW &&
            question.duplicateOf == null &&
            !question.verified

    fun pending(questions: List<PaperQuestion>, limit: Int = Int.MAX_VALUE): List<PaperQuestion> {
        if (limit <= 0) return emptyList()
        return questions.asSequence()
            .filter { isQueued(it) }
            .sortedWith(compareBy<PaperQuestion> { it.paperId }.thenBy { it.number }.thenBy { it.id })
            .take(limit)
            .toList()
    }

    fun rejected(questions: List<PaperQuestion>): List<PaperQuestion> =
        questions.filter { it.reviewStatus == ReviewStatus.REJECTED }
}
