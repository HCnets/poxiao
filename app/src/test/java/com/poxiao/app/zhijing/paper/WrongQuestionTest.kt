package com.poxiao.app.zhijing.paper

import com.poxiao.app.zhijing.domain.paper.GradingMode
import com.poxiao.app.zhijing.domain.paper.MockAnswer
import com.poxiao.app.zhijing.domain.paper.MockAttempt
import com.poxiao.app.zhijing.domain.paper.MockAttemptResult
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.WrongQuestion
import com.poxiao.app.zhijing.domain.paper.WrongQuestionAggregator
import com.poxiao.app.zhijing.domain.paper.WrongQuestionRepository
import com.poxiao.app.zhijing.domain.paper.WrongQuestionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WrongQuestionTest {

    private val q1 = PaperTestFixtures.question(
        id = "q1",
        stem = "栈的插入端是哪里",
        answer = "B",
        options = listOf("栈底", "栈顶"),
    )
    private val q2 = PaperTestFixtures.question(
        id = "q2",
        stem = "队列的删除端是哪里",
        answer = "A",
        options = listOf("队头", "队尾"),
    )
    private val q3 = PaperTestFixtures.question(
        id = "q3",
        stem = "线性表的顺序存储是否支持随机访问",
        answer = "A",
        options = listOf("支持", "不支持"),
    )

    @Test
    fun `aggregate derives open reattempted and corrected from answers`() {
        val questions = mapOf(q1.id to q1, q2.id to q2, q3.id to q3)
        val wrong = listOf(
            answer("a1", "q1", correct = false, at = 100),
            answer("a2", "q1", correct = true, at = 300),
            answer("a3", "q2", correct = false, at = 100),
            answer("a4", "q2", correct = false, at = 200),
            answer("a5", "q3", correct = false, at = 150),
        )
        val records = WrongQuestionAggregator.aggregate("数据结构", questions, wrong, wrong)
        assertEquals(3, records.size)
        assertEquals(listOf("q3", "q2", "q1"), records.map { it.questionId })

        val q3Record = records.first { it.questionId == "q3" }
        assertEquals(WrongQuestionStatus.OPEN, q3Record.status)
        assertNull(q3Record.reattemptedAt)
        assertEquals(1, q3Record.wrongCount)

        val q2Record = records.first { it.questionId == "q2" }
        assertEquals(WrongQuestionStatus.REATTEMPTED, q2Record.status)
        assertEquals(2, q2Record.wrongCount)
        assertEquals(200L, q2Record.reattemptedAt)

        val q1Record = records.first { it.questionId == "q1" }
        assertEquals(WrongQuestionStatus.CORRECTED, q1Record.status)
        assertEquals(300L, q1Record.correctedAt)
        assertEquals("B", q1Record.question.answer)
    }

    @Test
    fun `aggregate ignores corrections before the last wrong answer and skips unknown questions`() {
        val questions = mapOf(q1.id to q1)
        val wrong = listOf(
            answer("w1", "q1", correct = false, at = 200),
            answer("w2", "ghost", correct = false, at = 150),
        )
        val corrected = listOf(answer("c1", "q1", correct = true, at = 100))
        val records = WrongQuestionAggregator.aggregate("数据结构", questions, wrong, corrected)
        assertEquals(1, records.size)
        assertEquals(WrongQuestionStatus.OPEN, records.first().status)
    }

    @Test
    fun `repository query and reattempt loop closes the wrong question`() = kotlinx.coroutines.runBlocking {
        val repository = InMemoryWrongQuestionRepository()
        repository.questions += listOf(q1, q2).associateBy { it.id }
        repository.recordAttempt(
            MockAttempt(
                id = "attempt_1",
                mockPaperId = "mock_1",
                startedAt = 100,
                submittedAt = 100,
                objectiveScore = 0.0,
                totalScore = 0.0,
            ),
            listOf(
                answer("a1", "q1", correct = false, at = 100),
                answer("a2", "q2", correct = false, at = 100),
            ),
        )
        val initial = repository.wrongQuestionsForCourse("数据结构")
        assertEquals(2, initial.size)
        assertTrue(initial.all { it.status == WrongQuestionStatus.OPEN })
        assertEquals("A", initial.first { it.questionId == "q2" }.lastUserAnswer)

        val reattempt = repository.markReattempted(
            questionId = "q1",
            userAnswer = "B",
            correct = true,
            awardedScore = 5.0,
            now = 400,
        )
        assertNotNull(reattempt)
        val after = repository.wrongQuestionsForCourse("数据结构")
        val q1Record = after.first { it.questionId == "q1" }
        assertEquals(WrongQuestionStatus.CORRECTED, q1Record.status)
        assertEquals(400L, q1Record.correctedAt)
        assertEquals(1, q1Record.wrongCount)
        val q2Record = after.first { it.questionId == "q2" }
        assertEquals(WrongQuestionStatus.OPEN, q2Record.status)
    }

    @Test
    fun `mark reattempted without history returns null`() = kotlinx.coroutines.runBlocking {
        val repository = InMemoryWrongQuestionRepository()
        assertNull(
            repository.markReattempted(
                questionId = "missing",
                userAnswer = "A",
                correct = true,
                now = 100,
            ),
        )
    }

    private fun answer(
        id: String,
        questionId: String,
        correct: Boolean,
        at: Long,
        userAnswer: String = "A",
        attemptId: String = "attempt_1",
    ): MockAnswer = MockAnswer(
        id = id,
        attemptId = attemptId,
        questionId = questionId,
        userAnswer = userAnswer,
        awardedScore = if (correct) 5.0 else 0.0,
        correct = correct,
        gradingMode = GradingMode.AUTO,
        answeredAt = at,
    )

    /**
     * 内存实现，等价于 RoomWrongQuestionRepository 的查询口径，用于 JVM 测试。
     */
    private class InMemoryWrongQuestionRepository : WrongQuestionRepository {
        val questions = mutableMapOf<String, PaperQuestion>()
        private val attempts = mutableMapOf<String, MockAttempt>()
        private val answers = mutableListOf<MockAnswer>()

        override suspend fun recordAttempt(attempt: MockAttempt, answers: List<MockAnswer>) {
            attempts[attempt.id] = attempt
            this.answers += answers
        }

        override suspend fun recordMockResult(mockPaper: MockPaper, result: MockAttemptResult) {
            recordAttempt(result.attempt, result.answers)
        }

        override suspend fun wrongQuestionsForCourse(courseName: String): List<WrongQuestion> =
            WrongQuestionAggregator.aggregate(
                courseName = courseName,
                questions = questions,
                wrongAnswers = answers,
                correctedAnswers = answers,
            )

        override suspend fun markReattempted(
            questionId: String,
            userAnswer: String,
            correct: Boolean?,
            awardedScore: Double,
            now: Long,
        ): MockAnswer? {
            val latestWrong = answers
                .filter { it.questionId == questionId && it.correct == false }
                .maxByOrNull { it.answeredAt } ?: return null
            val original = attempts[latestWrong.attemptId] ?: return null
            val attemptId = "reattempt_${questionId}_${now}"
            val attempt = MockAttempt(
                id = attemptId,
                mockPaperId = original.mockPaperId,
                startedAt = now,
                submittedAt = now,
                objectiveScore = if (correct == true) awardedScore else 0.0,
                totalScore = if (correct == true) awardedScore else 0.0,
                manualPending = if (correct == null) 1 else 0,
            )
            val answer = MockAnswer(
                id = "ma_$attemptId",
                attemptId = attemptId,
                questionId = questionId,
                userAnswer = userAnswer,
                awardedScore = awardedScore,
                correct = correct,
                gradingMode = if (correct == null) GradingMode.MANUAL else GradingMode.AUTO,
                answeredAt = now,
            )
            recordAttempt(attempt, listOf(answer))
            return answer
        }
    }
}
