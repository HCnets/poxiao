package com.poxiao.app.zhijing.domain.paper

/**
 * 真题错题本（D2）。
 *
 * 持久化完全复用现有 `pap_mock_attempts` / `pap_mock_answers` 表：
 * - 一次错题重做 = 新建一条 [MockAttempt] + 一条 [MockAnswer]；
 * - "已订正"由"最后一次答错之后是否出现答对记录"推导，不新增列；
 * - 同一题可以反复重做，历史全部保留（每次重做使用新的 attemptId，避开唯一索引）。
 *
 * [WrongQuestionAggregator] 是纯函数，可在 JVM 单测中直接验证查询口径。
 */

enum class WrongQuestionStatus {
    /** 答错后尚未重做。 */
    OPEN,

    /** 已重做但仍未答对。 */
    REATTEMPTED,

    /** 最后一次答错之后已答对。 */
    CORRECTED,
}

data class WrongQuestion(
    val question: PaperQuestion,
    val courseName: String,
    val paperId: String,
    val wrongCount: Int,
    val lastWrongAt: Long,
    val lastUserAnswer: String,
    val status: WrongQuestionStatus = WrongQuestionStatus.OPEN,
    val reattemptedAt: Long? = null,
    val correctedAt: Long? = null,
) {
    init {
        require(courseName.isNotBlank()) { "courseName must not be blank" }
        require(wrongCount >= 1) { "wrongCount must be >= 1" }
        require(lastWrongAt > 0L) { "lastWrongAt must be positive" }
        require(reattemptedAt == null || reattemptedAt >= lastWrongAt) {
            "reattemptedAt must not precede lastWrongAt"
        }
    }

    val questionId: String
        get() = question.id

    val isOpen: Boolean
        get() = status == WrongQuestionStatus.OPEN

    val isCorrected: Boolean
        get() = status == WrongQuestionStatus.CORRECTED
}

/**
 * 错题本仓储。
 *
 * Room 实现见 `com.poxiao.app.zhijing.data.import.RoomWrongQuestionRepository`。
 */
interface WrongQuestionRepository {

    /** 记录一次作答（调用方负责先保证 mock paper 已存在）。 */
    suspend fun recordAttempt(attempt: MockAttempt, answers: List<MockAnswer>)

    /** 记录整份模拟卷结果（幂等 upsert mock paper / attempt / answers）。 */
    suspend fun recordMockResult(mockPaper: MockPaper, result: MockAttemptResult) {
        recordAttempt(result.attempt, result.answers)
    }

    /** 某课程的全部错题，按 OPEN → REATTEMPTED → CORRECTED、最近答错优先排序。 */
    suspend fun wrongQuestionsForCourse(courseName: String): List<WrongQuestion>

    /**
     * 标记一次重做。
     *
     * [correct] 为 null 表示主观题待人工判分；为 true 时若传入 awardedScore 为 0 则自动取题目满分。
     *
     * @return 新写入的重做记录；题目没有历史错题或原始 attempt 丢失时返回 null。
     */
    suspend fun markReattempted(
        questionId: String,
        userAnswer: String,
        correct: Boolean?,
        awardedScore: Double = 0.0,
        now: Long = System.currentTimeMillis(),
    ): MockAnswer?
}

/** 错题聚合（纯函数）。 */
object WrongQuestionAggregator {

    fun aggregate(
        courseName: String,
        questions: Map<String, PaperQuestion>,
        wrongAnswers: List<MockAnswer>,
        correctedAnswers: List<MockAnswer>,
    ): List<WrongQuestion> {
        if (wrongAnswers.isEmpty()) return emptyList()
        val wrongByQuestion = wrongAnswers
            .filter { it.correct == false }
            .groupBy { it.questionId }
        val correctByQuestion = correctedAnswers
            .filter { it.correct == true }
            .groupBy { it.questionId }

        val records = mutableListOf<WrongQuestion>()
        for ((questionId, wrongs) in wrongByQuestion) {
            val question = questions[questionId] ?: continue
            val orderedWrong = wrongs.sortedWith(
                compareByDescending<MockAnswer> { it.answeredAt }.thenByDescending { it.id },
            )
            val lastWrong = orderedWrong.first()
            val corrections = correctByQuestion[questionId].orEmpty()
                .filter { it.answeredAt > lastWrong.answeredAt }
                .sortedByDescending { it.answeredAt }
            val correctedAt = corrections.firstOrNull()?.answeredAt
            val reattemptedAt = correctedAt ?: if (orderedWrong.size >= 2) lastWrong.answeredAt else null
            val status = when {
                correctedAt != null -> WrongQuestionStatus.CORRECTED
                reattemptedAt != null -> WrongQuestionStatus.REATTEMPTED
                else -> WrongQuestionStatus.OPEN
            }
            records += WrongQuestion(
                question = question,
                courseName = courseName,
                paperId = question.paperId,
                wrongCount = orderedWrong.size,
                lastWrongAt = lastWrong.answeredAt,
                lastUserAnswer = lastWrong.userAnswer,
                status = status,
                reattemptedAt = reattemptedAt,
                correctedAt = correctedAt,
            )
        }
        return records.sortedWith(
            compareBy<WrongQuestion> { it.status.ordinal }
                .thenByDescending { it.lastWrongAt }
                .thenBy { it.questionId },
        )
    }
}
