package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.data.local.dao.PaperDao
import com.poxiao.app.zhijing.data.local.entity.MockAnswerEntity
import com.poxiao.app.zhijing.data.local.entity.MockAttemptEntity
import com.poxiao.app.zhijing.data.local.entity.MockPaperEntity
import com.poxiao.app.zhijing.data.repository.RoomPaperRepository
import com.poxiao.app.zhijing.domain.paper.GradingMode
import com.poxiao.app.zhijing.domain.paper.MockAnswer
import com.poxiao.app.zhijing.domain.paper.MockAttempt
import com.poxiao.app.zhijing.domain.paper.MockAttemptResult
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.WrongQuestion
import com.poxiao.app.zhijing.domain.paper.WrongQuestionAggregator
import com.poxiao.app.zhijing.domain.paper.WrongQuestionRepository

/**
 * 错题本 Room 实现（D2）。
 *
 * 复用现有 `pap_mock_papers` / `pap_mock_attempts` / `pap_mock_answers` 三张表，**不新增列**：
 * - 每次"重做"新建一条 attempt + 一条 answer，历史完整保留；
 * - `wrongQuestionsForCourse` 通过 `courseName -> mockPaper -> attempt -> answer` 联表，
 *   再由 [WrongQuestionAggregator] 推导 OPEN / REATTEMPTED / CORRECTED；
 * - 答对与答错的时间戳决定"是否已订正"，不修改旧记录。
 */
class RoomWrongQuestionRepository(
    private val dao: PaperDao,
) : WrongQuestionRepository {

    private val papers = RoomPaperRepository(dao)

    override suspend fun recordAttempt(attempt: MockAttempt, answers: List<MockAnswer>) {
        dao.upsertAttempt(attempt.toEntity())
        if (answers.isNotEmpty()) {
            dao.upsertMockAnswers(answers.map { it.toEntity() })
        }
    }

    override suspend fun recordMockResult(mockPaper: MockPaper, result: MockAttemptResult) {
        dao.upsertMockPaper(mockPaper.toEntity())
        recordAttempt(result.attempt, result.answers)
    }

    override suspend fun wrongQuestionsForCourse(courseName: String): List<WrongQuestion> {
        if (courseName.isBlank()) return emptyList()
        val wrong = dao.wrongAnswersForCourse(courseName).map { it.toDomain() }
        if (wrong.isEmpty()) return emptyList()
        val questionIds = wrong.map { it.questionId }.distinct()
        val questions = questionIds
            .mapNotNull { id -> papers.question(id) }
            .associateBy { it.id }
        val corrected = dao.correctedAnswersForCourse(courseName).map { it.toDomain() }
        return WrongQuestionAggregator.aggregate(
            courseName = courseName,
            questions = questions,
            wrongAnswers = wrong,
            correctedAnswers = corrected,
        )
    }

    override suspend fun markReattempted(
        questionId: String,
        userAnswer: String,
        correct: Boolean?,
        awardedScore: Double,
        now: Long,
    ): MockAnswer? {
        if (questionId.isBlank()) return null
        val latestWrong = dao.latestWrongAnswer(questionId) ?: return null
        val originalAttempt = dao.attempt(latestWrong.attemptId) ?: return null
        val question = papers.question(questionId)
        val manual = question == null || question.type.requiresManualGrading
        val score = when {
            awardedScore > 0.0 -> awardedScore
            correct == true && question != null -> question.score
            else -> 0.0
        }
        val suffix = when (correct) {
            true -> "c"
            false -> "w"
            null -> "m"
        }
        val attemptId = "reattempt_${questionId}_${now}_$suffix"
        val attempt = MockAttemptEntity(
            id = attemptId,
            mockPaperId = originalAttempt.mockPaperId,
            startedAt = now,
            submittedAt = now,
            objectiveScore = if (!manual && correct == true) score else 0.0,
            totalScore = if (!manual && correct == true) score else 0.0,
            manualPending = if (correct == null) 1 else 0,
        )
        val answer = MockAnswerEntity(
            id = "ma_$attemptId",
            attemptId = attemptId,
            questionId = questionId,
            userAnswer = userAnswer,
            awardedScore = score,
            correct = correct,
            gradingMode = if (manual) GradingMode.MANUAL.name else GradingMode.AUTO.name,
            answeredAt = now,
        )
        dao.upsertAttempt(attempt)
        dao.upsertMockAnswer(answer)
        return answer.toDomain()
    }
}

// ---------------------------------------------------------------------------
// Entity ↔ Domain（仅本仓储需要的字段，避免与 RoomPaperRepository 的私有映射耦合）
// ---------------------------------------------------------------------------

private fun MockAnswerEntity.toDomain(): MockAnswer = MockAnswer(
    id = id,
    attemptId = attemptId,
    questionId = questionId,
    userAnswer = userAnswer,
    awardedScore = awardedScore,
    correct = correct,
    gradingMode = runCatching { GradingMode.valueOf(gradingMode) }.getOrDefault(GradingMode.MANUAL),
    answeredAt = answeredAt,
)

private fun MockAnswer.toEntity(): MockAnswerEntity = MockAnswerEntity(
    id = id,
    attemptId = attemptId,
    questionId = questionId,
    userAnswer = userAnswer,
    awardedScore = awardedScore,
    correct = correct,
    gradingMode = gradingMode.name,
    answeredAt = answeredAt,
)

private fun MockAttempt.toEntity(): MockAttemptEntity = MockAttemptEntity(
    id = id,
    mockPaperId = mockPaperId,
    startedAt = startedAt,
    submittedAt = submittedAt,
    objectiveScore = objectiveScore,
    totalScore = totalScore,
    manualPending = manualPending,
)

private fun MockPaper.toEntity(): MockPaperEntity = MockPaperEntity(
    id = id,
    title = title,
    courseName = courseName,
    questionIdsJson = questionIds.joinToString(",", "[", "]") { quote(it) },
    totalScore = totalScore,
    durationMinutes = durationMinutes,
    seed = seed,
    createdAt = createdAt,
)

private fun quote(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
