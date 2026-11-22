package com.poxiao.app.zhijing.paper

import com.poxiao.app.zhijing.data.import.GateAction
import com.poxiao.app.zhijing.data.import.ImportRequest
import com.poxiao.app.zhijing.data.import.PaperImporter
import com.poxiao.app.zhijing.domain.paper.AnswerRecoveryMethod
import com.poxiao.app.zhijing.domain.paper.AnswerRecoveryRequest
import com.poxiao.app.zhijing.domain.paper.AnswerRecoveryResult
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.ReviewStatus
import com.poxiao.app.zhijing.domain.paper.RuleBasedAnswerRecoveryGateway
import com.poxiao.app.zhijing.domain.paper.SafeArithmeticEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswerRecoveryTest {

    private val gateway = RuleBasedAnswerRecoveryGateway()

    @Test
    fun `answer label recovers choice with high confidence`() {
        val question = PaperTestFixtures.question(
            id = "q1",
            stem = "1. 下列关于栈的说法正确的是（ ） 答案：C",
            options = listOf("甲", "乙", "丙", "丁"),
            answer = "",
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
        )
        val result = gateway.recover(AnswerRecoveryRequest(question))
        assertNotNull(result.primary)
        val primary = result.primary!!
        assertEquals("C", primary.answer)
        assertEquals(AnswerRecoveryMethod.ANSWER_LABEL, primary.method)
        assertTrue(primary.confidence >= AnswerRecoveryResult.HIGH_CONFIDENCE)
        assertNotNull(result.applied)
    }

    @Test
    fun `parenthesized mark recovers choice and stays in review range`() {
        val question = PaperTestFixtures.question(
            id = "q2",
            stem = "1. 栈的插入操作在何处进行？（ B ）",
            options = listOf("栈底", "栈顶", "任意位置"),
            answer = "",
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
        )
        val result = gateway.recover(AnswerRecoveryRequest(question))
        assertEquals("B", result.primary?.answer)
        assertEquals(AnswerRecoveryMethod.PARENTHESIZED_MARK, result.primary?.method)
        assertTrue(result.primary!!.confidence in 0.6..0.85)
        assertTrue(result.primary!!.confidence < 0.9)
    }

    @Test
    fun `single marked option recovers choice`() {
        val question = PaperTestFixtures.question(
            id = "q3",
            stem = "1. 下列哪个是后进先出的结构？",
            options = listOf("栈顶 √", "队列"),
            answer = "",
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
        )
        val result = gateway.recover(AnswerRecoveryRequest(question))
        assertEquals("A", result.primary?.answer)
        assertEquals(AnswerRecoveryMethod.OPTION_MARK, result.primary?.method)
        assertTrue(result.primary!!.confidence >= 0.7)
    }

    @Test
    fun `true false mark is normalized`() {
        val question = PaperTestFixtures.question(
            id = "q4",
            stem = "1. 队列是一种先进后出的线性表。（ × ）",
            type = PaperQuestionType.TRUE_FALSE,
            options = listOf("正确", "错误"),
            answer = "",
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
        )
        val result = gateway.recover(AnswerRecoveryRequest(question))
        assertEquals("错误", result.primary?.answer)
        assertTrue(result.primary!!.acceptedAnswers.contains("×"))
    }

    @Test
    fun `arithmetic fill answer is evaluated and verified`() {
        val question = PaperTestFixtures.question(
            id = "q5",
            stem = "1. 计算：12 × (3 + 4) = ____",
            type = PaperQuestionType.FILL,
            answer = "",
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
        )
        val result = gateway.recover(AnswerRecoveryRequest(question))
        assertEquals("84", result.primary?.answer)
        assertEquals(AnswerRecoveryMethod.ARITHMETIC, result.primary?.method)
        assertTrue(result.primary!!.arithmeticVerified)
        assertTrue(result.primary!!.confidence >= 0.95)
    }

    @Test
    fun `low confidence blank paren is not applied`() {
        val question = PaperTestFixtures.question(
            id = "q6",
            stem = "1. 栈的插入端是____（栈顶）",
            type = PaperQuestionType.FILL,
            answer = "",
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
        )
        val result = gateway.recover(AnswerRecoveryRequest(question))
        assertNotNull(result.primary)
        assertNull(result.applied)
        assertTrue(result.warnings.any { it.startsWith("low_confidence") })
    }

    @Test
    fun `subjective question is never recovered`() {
        val question = PaperTestFixtures.question(
            id = "q7",
            stem = "1. 证明二叉树的叶子结点数等于度为二的结点数加一 答案：显然",
            type = PaperQuestionType.PROOF,
            answer = "",
        )
        val result = gateway.recover(AnswerRecoveryRequest(question))
        assertNull(result.primary)
        assertTrue(result.warnings.contains("subjective_no_recovery"))
    }

    @Test
    fun `safe evaluator handles precedence percent and rejects code`() {
        assertEquals(84.0, SafeArithmeticEvaluator.evaluate("12*(3+4)")!!, 1e-9)
        assertEquals(2.0, SafeArithmeticEvaluator.evaluate("2^3-6")!!, 1e-9)
        assertEquals(0.5, SafeArithmeticEvaluator.evaluate("50%")!!, 1e-9)
        assertEquals(-5.0, SafeArithmeticEvaluator.evaluate("-2-3")!!, 1e-9)
        assertNull(SafeArithmeticEvaluator.evaluate("1/0"))
        assertNull(SafeArithmeticEvaluator.evaluate("System.exit(0)"))
        assertNull(SafeArithmeticEvaluator.evaluate("__import__('os')"))
        assertNull(SafeArithmeticEvaluator.evaluate("2+"))
        assertEquals("84", SafeArithmeticEvaluator.format(84.0))
    }

    @Test
    fun `importer applies recovered answer but never verifies it`() {
        val text = """
            # 恢复测试试卷
            - 课程：数据结构

            ## 一、选择题（每题2分，共2分）

            1. 栈的插入操作在何处进行？（ B ）（2分）
            A. 栈底
            B. 栈顶
        """.trimIndent()
        val result = PaperImporter().importMarkdown(
            ImportRequest(text = text, fileName = "recover.md", now = PaperTestFixtures.FIXED_NOW),
        )
        assertEquals(1, result.questions.size)
        val question = result.questions.first()
        assertEquals("B", question.answer)
        assertEquals(ReviewStatus.NEEDS_REVIEW, question.reviewStatus)
        assertFalse(question.verified)
        assertNotNull(question.answerConfidence)
        assertTrue(question.parseWarnings.any { it.startsWith("answer_recovered") })
        assertTrue(question.parseWarnings.any { it.startsWith("answer_confidence=") })
        assertTrue(result.recoveredAnswers.containsKey(question.id))
        val report = result.qualityReports.first { it.questionId == question.id }
        assertEquals(GateAction.REVIEW, report.action)
        assertTrue(report.issues.any { it.code == "answer_recovered" })
        assertFalse(question.verified)
    }

    @Test
    fun `importer leaves unanswered question in review queue`() {
        val text = """
            # 缺答案测试试卷
            - 课程：数据结构

            ## 一、选择题（每题2分，共2分）

            1. 下列关于栈的基本操作的说法，哪一项是正确的？（2分）
            A. 只能在栈底插入
            B. 只能在栈顶插入和删除
        """.trimIndent()
        val result = PaperImporter().importMarkdown(
            ImportRequest(text = text, fileName = "missing.md", now = PaperTestFixtures.FIXED_NOW),
        )
        val question = result.questions.first()
        assertEquals("", question.answer)
        assertEquals(ReviewStatus.NEEDS_REVIEW, question.reviewStatus)
        assertTrue(result.reviewQueue.any { it.id == question.id })
    }
}
