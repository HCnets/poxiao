package com.poxiao.app.zhijing.paper

import com.poxiao.app.zhijing.data.import.GateAction
import com.poxiao.app.zhijing.data.import.PaperDeduplicator
import com.poxiao.app.zhijing.data.import.PaperQualityGate
import com.poxiao.app.zhijing.domain.paper.GradingMode
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.PaperTextNormalizer
import com.poxiao.app.zhijing.domain.paper.ReviewEvent
import com.poxiao.app.zhijing.domain.paper.ReviewQueuePolicy
import com.poxiao.app.zhijing.domain.paper.ReviewStateMachine
import com.poxiao.app.zhijing.domain.paper.ReviewStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DedupAndReviewWorkflowTest {

    @Test
    fun `dedup normalizes full width digits whitespace and punctuation`() {
        val dedup = PaperDeduplicator()
        val first = "已知线性表长度为 10，求第 3 个元素的位置"
        val second = "已知 线性表 长度为２０，求第５个元素的位置。"
        assertTrue(dedup.isDuplicate(first, second))
        assertEquals(
            PaperTextNormalizer.dedupKey(first),
            PaperTextNormalizer.dedupKey(second),
        )
        assertFalse(dedup.isDuplicate(first, "简述快速排序的基本思想并分析其平均时间复杂度"))
    }

    @Test
    fun `duplicate cluster keeps the answer complete question as canonical`() {
        val dedup = PaperDeduplicator()
        val withoutAnswer = PaperTestFixtures.question(
            id = "q_no_answer",
            stem = "已知线性表长度为 10，求第 3 个元素的位置并说明理由",
            number = 1,
            answer = "",
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
        )
        val withAnswer = PaperTestFixtures.question(
            id = "q_with_answer",
            stem = "已知线性表长度为 20，求第 5 个元素的位置并说明理由",
            number = 2,
            answer = "第 5 个元素",
            acceptedAnswers = listOf("第 5 个元素", "5"),
            reviewStatus = ReviewStatus.AUTO_VERIFIED,
            verified = true,
        )
        val unrelated = PaperTestFixtures.question(
            id = "q_unrelated",
            stem = "简述快速排序的基本思想并分析平均时间复杂度",
            number = 3,
        )
        val analysis = dedup.analyze(listOf(withoutAnswer, withAnswer, unrelated))
        assertEquals("q_with_answer", analysis.duplicateOf["q_no_answer"])
        assertEquals(1, analysis.clusters.size)
        assertEquals("q_with_answer", analysis.clusters.first().canonicalId)
        assertEquals(listOf("q_no_answer"), analysis.clusters.first().duplicateIds)
        assertTrue(analysis.clusters.first().similarity > 0.9)
    }

    @Test
    fun `dedup keeps duplicate links instead of deleting`() {
        val dedup = PaperDeduplicator()
        val a = PaperTestFixtures.question(id = "a", stem = "在散列表中，装填因子越大冲突越频繁吗", number = 1)
        val b = PaperTestFixtures.question(id = "b", stem = "在散列表中，装填因子越大冲突越频繁吗", number = 2)
        val analysis = dedup.analyze(listOf(a, b))
        assertEquals("a", analysis.duplicateOf["b"])
        assertEquals(setOf("b"), analysis.duplicateIds)
        assertTrue(analysis.isDuplicate("b"))
    }

    @Test
    fun `review state machine forbids auto verify for recovered answers`() {
        val machine = ReviewStateMachine()
        val recovered = PaperTestFixtures.question(
            id = "q",
            stem = "栈的插入操作在何处进行？",
            options = listOf("栈底", "栈顶"),
            answer = "B",
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
            parseWarnings = listOf("answer_recovered:parenthesized_mark", "answer_confidence=0.76"),
        )
        val denied = machine.transition(recovered, ReviewEvent.AUTO_VERIFY)
        assertFalse(denied.transition.applied)
        assertEquals("blocking_warning", denied.transition.reason)
        assertEquals(ReviewStatus.NEEDS_REVIEW, denied.question.reviewStatus)

        val approved = machine.transition(recovered, ReviewEvent.APPROVE)
        assertTrue(approved.transition.applied)
        assertEquals(ReviewStatus.APPROVED, approved.question.reviewStatus)
        assertTrue(approved.question.verified)
    }

    @Test
    fun `review state machine enforces answer requirement and rejection terminal state`() {
        val machine = ReviewStateMachine()
        val missingAnswer = PaperTestFixtures.question(
            id = "missing",
            stem = "下列关于栈的说法哪项正确",
            options = listOf("甲", "乙"),
            answer = "",
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
        )
        assertEquals(
            "answer_missing",
            machine.transition(missingAnswer, ReviewEvent.AUTO_VERIFY).transition.reason,
        )
        assertEquals(
            "answer_missing",
            machine.transition(missingAnswer, ReviewEvent.APPROVE).transition.reason,
        )

        val answered = missingAnswer.copy(answer = "A")
        val rejected = machine.transition(answered, ReviewEvent.REJECT)
        assertEquals(ReviewStatus.REJECTED, rejected.question.reviewStatus)
        assertFalse(rejected.question.verified)
        assertFalse(machine.transition(rejected.question, ReviewEvent.AUTO_VERIFY).transition.applied)
        assertFalse(machine.transition(rejected.question, ReviewEvent.APPROVE).transition.applied)
        val reopened = machine.transition(rejected.question, ReviewEvent.REOPEN)
        assertTrue(reopened.transition.applied)
        assertEquals(ReviewStatus.NEEDS_REVIEW, reopened.question.reviewStatus)
    }

    @Test
    fun `review queue excludes rejected duplicates and verified questions`() {
        val pending = PaperTestFixtures.question(
            id = "pending",
            stem = "待审题目",
            answer = "A",
            options = listOf("甲", "乙"),
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
        )
        val rejected = pending.copy(id = "rejected", reviewStatus = ReviewStatus.REJECTED)
        val duplicate = pending.copy(id = "duplicate", duplicateOf = "pending")
        val verified = pending.copy(id = "verified", reviewStatus = ReviewStatus.APPROVED, verified = true)
        val queue = ReviewQueuePolicy.pending(listOf(rejected, duplicate, verified, pending))
        assertEquals(listOf("pending"), queue.map { it.id })
        assertTrue(ReviewQueuePolicy.isQueued(pending))
        assertFalse(ReviewQueuePolicy.isQueued(rejected))
        assertFalse(ReviewQueuePolicy.isQueued(duplicate))
        assertFalse(ReviewQueuePolicy.isQueued(verified))
    }

    @Test
    fun `quality gate reports missing score and downgrades difficulty`() {
        val gate = PaperQualityGate()
        val question = PaperTestFixtures.question(
            id = "no-score",
            stem = "下列关于线性表的说法哪项正确",
            options = listOf("甲", "乙"),
            answer = "A",
            score = 0.0,
        )
        val report = gate.evaluate(question)
        assertTrue(report.issues.any { it.code == "score_missing" })
        assertEquals(2, report.sanitized.difficulty)
    }

    @Test
    fun `quality gate rejects blank stem and keeps recovered answers in review`() {
        val gate = PaperQualityGate()
        val blankStem = PaperTestFixtures.question(
            id = "blank",
            stem = "",
            options = listOf("甲", "乙"),
            answer = "A",
        )
        val blankReport = gate.evaluate(blankStem)
        assertEquals(GateAction.REJECT, blankReport.action)
        assertTrue(blankReport.issues.any { it.code == "stem_missing" })

        val recovered = PaperTestFixtures.question(
            id = "recovered",
            stem = "栈的插入操作在何处进行？",
            options = listOf("栈底", "栈顶"),
            answer = "B",
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
            parseWarnings = listOf("answer_recovered:option_mark", "answer_confidence=0.72"),
        )
        val recoveredReport = gate.evaluate(recovered)
        assertEquals(GateAction.REVIEW, recoveredReport.action)
        assertFalse(recoveredReport.sanitized.verified)
        assertTrue(recoveredReport.issues.any { it.code == "answer_recovered" })
        assertTrue(recoveredReport.issues.any { it.code == "answer_confidence_low" })
    }

    @Test
    fun `manual grading mode is corrected for subjective questions`() {
        val gate = PaperQualityGate()
        val subjective = PaperTestFixtures.question(
            id = "calc",
            stem = "分析快速排序在最好情况下的递归深度",
            type = PaperQuestionType.CALC,
            options = emptyList(),
            answer = "O(log n)",
            score = 10.0,
        ).copy(gradingMode = GradingMode.AUTO)
        val report = gate.evaluate(subjective)
        assertEquals(GradingMode.MANUAL, report.sanitized.gradingMode)
        assertEquals(GateAction.REVIEW, report.action)
    }
}
