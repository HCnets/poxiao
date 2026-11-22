package com.poxiao.app.zhijing.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.poxiao.app.zhijing.data.local.entity.ImportJobEntity
import com.poxiao.app.zhijing.data.local.entity.KnowledgeTagEntity
import com.poxiao.app.zhijing.data.local.entity.MockAnswerEntity
import com.poxiao.app.zhijing.data.local.entity.MockAttemptEntity
import com.poxiao.app.zhijing.data.local.entity.MockPaperEntity
import com.poxiao.app.zhijing.data.local.entity.PaperEntity
import com.poxiao.app.zhijing.data.local.entity.PaperQuestionEntity
import com.poxiao.app.zhijing.data.local.entity.QuestionTagEntity
import com.poxiao.app.zhijing.data.local.entity.QuestionTagRow
import com.poxiao.app.zhijing.data.local.entity.TagCardLinkEntity

/**
 * 真题库 DAO（D2）。一库一 DAO，避免调用方在多个接口之间来回装配。
 *
 * 说明：
 * - 全部使用 @Upsert 而不是 REPLACE：REPLACE 会先删父行再插入，
 *   在 ON DELETE CASCADE 下会把整卷题目级联删掉；
 * - 需要跨表原子性的场景由仓储层调用方用 RoomDatabase.withTransaction 包裹；
 * - 本接口尚未注册进 ZhijingDatabase，注册由集成方完成。
 */
@Dao
interface PaperDao {

    // ---------------------------------------------------------------------
    // 试卷
    // ---------------------------------------------------------------------

    @Upsert
    suspend fun upsertPaper(paper: PaperEntity)

    @Upsert
    suspend fun upsertPapers(papers: List<PaperEntity>)

    @Query("SELECT * FROM pap_papers WHERE id = :id LIMIT 1")
    suspend fun paper(id: String): PaperEntity?

    @Query("SELECT * FROM pap_papers WHERE fileHash = :fileHash LIMIT 1")
    suspend fun paperByHash(fileHash: String): PaperEntity?

    @Query("SELECT * FROM pap_papers ORDER BY courseName, year DESC, createdAt DESC")
    suspend fun papers(): List<PaperEntity>

    @Query("SELECT * FROM pap_papers WHERE courseName = :courseName ORDER BY year DESC, createdAt DESC")
    suspend fun papersForCourse(courseName: String): List<PaperEntity>

    @Query("SELECT * FROM pap_papers WHERE parseStatus = :status ORDER BY createdAt")
    suspend fun papersWithStatus(status: String): List<PaperEntity>

    @Query(
        """
        UPDATE pap_papers
        SET parseStatus = :status, parseError = :parseError, updatedAt = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun updateParseState(
        id: String,
        status: String,
        parseError: String?,
        updatedAt: Long,
    )

    @Query("DELETE FROM pap_papers WHERE id = :id")
    suspend fun deletePaper(id: String)

    @Query("DELETE FROM pap_papers")
    suspend fun clearPapers()

    @Query("SELECT COUNT(*) FROM pap_papers")
    suspend fun paperCount(): Int

    // ---------------------------------------------------------------------
    // 题目
    // ---------------------------------------------------------------------

    @Upsert
    suspend fun upsertQuestion(question: PaperQuestionEntity)

    @Upsert
    suspend fun upsertQuestions(questions: List<PaperQuestionEntity>)

    @Query("SELECT * FROM pap_questions WHERE id = :id LIMIT 1")
    suspend fun question(id: String): PaperQuestionEntity?

    @Query("SELECT * FROM pap_questions WHERE paperId = :paperId ORDER BY number")
    suspend fun questionsForPaper(paperId: String): List<PaperQuestionEntity>

    /**
     * 待人工审核队列。
     *
     * REJECTED 与被去重标记（duplicateOf 非空）的题**永不**进入队列，
     * 与领域层 `ReviewQueuePolicy.isQueued` 保持一致。
     */
    @Query(
        """
        SELECT * FROM pap_questions
        WHERE reviewStatus <> 'REJECTED'
          AND duplicateOf IS NULL
          AND verified = 0
        ORDER BY paperId, number
        LIMIT :limit
        """,
    )
    suspend fun reviewQueue(limit: Int): List<PaperQuestionEntity>

    @Query(
        """
        SELECT * FROM pap_questions
        WHERE paperId = :paperId
          AND reviewStatus = 'NEEDS_REVIEW'
          AND duplicateOf IS NULL
        ORDER BY number
        """,
    )
    suspend fun pendingReviewForPaper(paperId: String): List<PaperQuestionEntity>

    @Query(
        """
        SELECT * FROM pap_questions
        WHERE paperId = :paperId AND type = :type
        ORDER BY number
        """,
    )
    suspend fun questionsForPaperByType(paperId: String, type: String): List<PaperQuestionEntity>

    @Query(
        """
        SELECT * FROM pap_questions
        WHERE paperId = :paperId AND number = :number
        LIMIT 1
        """,
    )
    suspend fun questionByNumber(paperId: String, number: Int): PaperQuestionEntity?

    @Query("SELECT * FROM pap_questions WHERE id IN (:ids) ORDER BY paperId, number")
    suspend fun questionsByIds(ids: List<String>): List<PaperQuestionEntity>

    @Query("SELECT * FROM pap_questions ORDER BY paperId, number")
    suspend fun allQuestions(): List<PaperQuestionEntity>

    @Query("SELECT COALESCE(MAX(number), 0) FROM pap_questions WHERE paperId = :paperId")
    suspend fun maxNumber(paperId: String): Int

    @Query("SELECT COUNT(*) FROM pap_questions WHERE paperId = :paperId")
    suspend fun questionCount(paperId: String): Int

    @Query("SELECT COUNT(*) FROM pap_questions WHERE paperId = :paperId AND answer = ''")
    suspend fun missingAnswerCount(paperId: String): Int

    @Query(
        """
        UPDATE pap_questions
        SET reviewStatus = :reviewStatus, verified = :verified
        WHERE id = :id
        """,
    )
    suspend fun updateReview(id: String, reviewStatus: String, verified: Boolean)

    @Query("UPDATE pap_questions SET duplicateOf = :duplicateOf WHERE id = :questionId")
    suspend fun updateDuplicate(questionId: String, duplicateOf: String?)

    @Query("DELETE FROM pap_questions WHERE paperId = :paperId")
    suspend fun deleteQuestionsForPaper(paperId: String)

    @Query("DELETE FROM pap_questions WHERE id = :id")
    suspend fun deleteQuestion(id: String)

    @Query("DELETE FROM pap_questions")
    suspend fun clearQuestions()

    // ---------------------------------------------------------------------
    // 考点与标注
    // ---------------------------------------------------------------------

    @Upsert
    suspend fun upsertTag(tag: KnowledgeTagEntity)

    @Upsert
    suspend fun upsertTags(tags: List<KnowledgeTagEntity>)

    @Query("SELECT * FROM pap_tags WHERE id = :id LIMIT 1")
    suspend fun tag(id: String): KnowledgeTagEntity?

    @Query("SELECT * FROM pap_tags ORDER BY courseName, chapter, name")
    suspend fun tags(): List<KnowledgeTagEntity>

    @Query("SELECT * FROM pap_tags WHERE courseName = :courseName ORDER BY chapter, name")
    suspend fun tagsForCourse(courseName: String): List<KnowledgeTagEntity>

    @Query("SELECT * FROM pap_tags WHERE courseName = :courseName AND name = :name LIMIT 1")
    suspend fun tagByName(courseName: String, name: String): KnowledgeTagEntity?

    @Query("DELETE FROM pap_tags WHERE id = :id")
    suspend fun deleteTag(id: String)

    @Query("DELETE FROM pap_tags")
    suspend fun clearTags()

    @Upsert
    suspend fun upsertTagCardLinks(links: List<TagCardLinkEntity>)

    @Upsert
    suspend fun upsertTagCardLink(link: TagCardLinkEntity)

    @Query("SELECT * FROM pap_tag_cards WHERE tagId = :tagId ORDER BY cardId")
    suspend fun tagCardLinks(tagId: String): List<TagCardLinkEntity>

    @Query("SELECT * FROM pap_tag_cards WHERE cardId = :cardId ORDER BY tagId")
    suspend fun tagCardLinksForCard(cardId: String): List<TagCardLinkEntity>

    @Query("SELECT * FROM pap_tag_cards ORDER BY tagId, cardId")
    suspend fun allTagCardLinks(): List<TagCardLinkEntity>

    @Query("DELETE FROM pap_tag_cards WHERE tagId = :tagId")
    suspend fun deleteTagCardLinks(tagId: String)

    @Query("DELETE FROM pap_tag_cards")
    suspend fun clearTagCardLinks()

    @Upsert
    suspend fun upsertQuestionTags(links: List<QuestionTagEntity>)

    @Upsert
    suspend fun upsertQuestionTag(link: QuestionTagEntity)

    @Query("SELECT * FROM pap_question_tags WHERE questionId = :questionId ORDER BY confidence DESC, tagId")
    suspend fun questionTags(questionId: String): List<QuestionTagEntity>

    @Query(
        """
        SELECT qt.questionId AS questionId,
               qt.tagId AS tagId,
               t.name AS tagName,
               qt.confidence AS confidence
        FROM pap_question_tags qt
        INNER JOIN pap_tags t ON t.id = qt.tagId
        WHERE qt.questionId = :questionId
        ORDER BY qt.confidence DESC, qt.tagId
        """,
    )
    suspend fun questionTagRows(questionId: String): List<QuestionTagRow>

    @Query(
        """
        SELECT q.* FROM pap_questions q
        INNER JOIN pap_question_tags qt ON qt.questionId = q.id
        WHERE qt.tagId = :tagId
        ORDER BY q.paperId, q.number
        """,
    )
    suspend fun questionsForTag(tagId: String): List<PaperQuestionEntity>

    @Query(
        """
        SELECT qt.* FROM pap_question_tags qt
        INNER JOIN pap_questions q ON q.id = qt.questionId
        WHERE q.paperId = :paperId
        ORDER BY q.number, qt.tagId
        """,
    )
    suspend fun questionTagsForPaper(paperId: String): List<QuestionTagEntity>

    @Query("SELECT * FROM pap_question_tags ORDER BY questionId, tagId")
    suspend fun allQuestionTags(): List<QuestionTagEntity>

    @Query("DELETE FROM pap_question_tags WHERE questionId = :questionId")
    suspend fun deleteQuestionTagsForQuestion(questionId: String)

    @Query("DELETE FROM pap_question_tags")
    suspend fun clearQuestionTags()

    // ---------------------------------------------------------------------
    // 模拟卷 / 作答
    // ---------------------------------------------------------------------

    @Upsert
    suspend fun upsertMockPaper(paper: MockPaperEntity)

    @Query("SELECT * FROM pap_mock_papers WHERE id = :id LIMIT 1")
    suspend fun mockPaper(id: String): MockPaperEntity?

    @Query("SELECT * FROM pap_mock_papers ORDER BY createdAt DESC")
    suspend fun mockPapers(): List<MockPaperEntity>

    @Query("SELECT * FROM pap_mock_papers WHERE courseName = :courseName ORDER BY createdAt DESC")
    suspend fun mockPapersForCourse(courseName: String): List<MockPaperEntity>

    @Query("DELETE FROM pap_mock_papers WHERE id = :id")
    suspend fun deleteMockPaper(id: String)

    @Query("DELETE FROM pap_mock_papers")
    suspend fun clearMockPapers()

    @Upsert
    suspend fun upsertAttempt(attempt: MockAttemptEntity)

    @Query("SELECT * FROM pap_mock_attempts WHERE id = :id LIMIT 1")
    suspend fun attempt(id: String): MockAttemptEntity?

    @Query("SELECT * FROM pap_mock_attempts WHERE mockPaperId = :mockPaperId ORDER BY startedAt DESC")
    suspend fun attemptsFor(mockPaperId: String): List<MockAttemptEntity>

    @Query("SELECT * FROM pap_mock_attempts ORDER BY startedAt DESC")
    suspend fun allAttempts(): List<MockAttemptEntity>

    @Query(
        """
        UPDATE pap_mock_attempts
        SET submittedAt = :submittedAt,
            objectiveScore = :objectiveScore,
            totalScore = :totalScore,
            manualPending = :manualPending
        WHERE id = :id
        """,
    )
    suspend fun updateAttemptResult(
        id: String,
        submittedAt: Long?,
        objectiveScore: Double,
        totalScore: Double,
        manualPending: Int,
    )

    @Query("DELETE FROM pap_mock_attempts WHERE id = :id")
    suspend fun deleteAttempt(id: String)

    @Query("DELETE FROM pap_mock_attempts")
    suspend fun clearAttempts()

    @Upsert
    suspend fun upsertMockAnswer(answer: MockAnswerEntity)

    @Upsert
    suspend fun upsertMockAnswers(answers: List<MockAnswerEntity>)

    @Query("SELECT * FROM pap_mock_answers WHERE attemptId = :attemptId ORDER BY questionId")
    suspend fun answersFor(attemptId: String): List<MockAnswerEntity>

    @Query("SELECT * FROM pap_mock_answers ORDER BY attemptId, questionId")
    suspend fun allMockAnswers(): List<MockAnswerEntity>

    @Query(
        """
        UPDATE pap_mock_answers
        SET awardedScore = :awardedScore, correct = :correct
        WHERE id = :id
        """,
    )
    suspend fun updateMockAnswerScore(id: String, awardedScore: Double, correct: Boolean?)

    @Query("SELECT * FROM pap_mock_answers WHERE questionId = :questionId AND correct = 0 ORDER BY answeredAt DESC LIMIT 1")
    suspend fun latestWrongAnswer(questionId: String): MockAnswerEntity?

    /**
     * 某课程的全部答错记录（按时间倒序）。
     *
     * 连接链：pap_mock_answers → pap_mock_attempts → pap_mock_papers.courseName。
     * `correct = 0` 只取客观题明确判错；主观题（correct = NULL）不进入错题本。
     */
    @Query(
        """
        SELECT a.* FROM pap_mock_answers a
        INNER JOIN pap_mock_attempts t ON t.id = a.attemptId
        INNER JOIN pap_mock_papers p ON p.id = t.mockPaperId
        WHERE p.courseName = :courseName AND a.correct = 0
        ORDER BY a.answeredAt DESC, a.id DESC
        """,
    )
    suspend fun wrongAnswersForCourse(courseName: String): List<MockAnswerEntity>

    /** 某课程的全部答对记录（用于判断错题是否已订正）。 */
    @Query(
        """
        SELECT a.* FROM pap_mock_answers a
        INNER JOIN pap_mock_attempts t ON t.id = a.attemptId
        INNER JOIN pap_mock_papers p ON p.id = t.mockPaperId
        WHERE p.courseName = :courseName AND a.correct = 1
        ORDER BY a.answeredAt DESC, a.id DESC
        """,
    )
    suspend fun correctedAnswersForCourse(courseName: String): List<MockAnswerEntity>

    @Query("DELETE FROM pap_mock_answers WHERE attemptId = :attemptId")
    suspend fun deleteAnswersForAttempt(attemptId: String)

    @Query("DELETE FROM pap_mock_answers")
    suspend fun clearMockAnswers()

    // ---------------------------------------------------------------------
    // 导入作业
    // ---------------------------------------------------------------------

    @Upsert
    suspend fun upsertImportJob(job: ImportJobEntity)

    @Query("SELECT * FROM pap_import_jobs WHERE id = :id LIMIT 1")
    suspend fun importJob(id: String): ImportJobEntity?

    /** 按原文件 SHA-256 查找最近一次导入作业，用于字节级幂等。 */
    @Query("SELECT * FROM pap_import_jobs WHERE fileHash = :fileHash ORDER BY createdAt DESC LIMIT 1")
    suspend fun importJobByHash(fileHash: String): ImportJobEntity?

    @Query("SELECT * FROM pap_import_jobs ORDER BY createdAt DESC LIMIT :limit")
    suspend fun recentImportJobs(limit: Int): List<ImportJobEntity>

    @Query("SELECT * FROM pap_import_jobs ORDER BY createdAt DESC")
    suspend fun allImportJobs(): List<ImportJobEntity>

    @Query(
        """
        UPDATE pap_import_jobs
        SET status = :status,
            paperId = :paperId,
            questionCount = :questionCount,
            message = :message,
            finishedAt = :finishedAt
        WHERE id = :id
        """,
    )
    suspend fun updateImportJob(
        id: String,
        status: String,
        paperId: String?,
        questionCount: Int,
        message: String,
        finishedAt: Long?,
    )

    @Query("DELETE FROM pap_import_jobs WHERE id = :id")
    suspend fun deleteImportJob(id: String)

    @Query("DELETE FROM pap_import_jobs")
    suspend fun clearImportJobs()
}
