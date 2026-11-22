package com.poxiao.app.zhijing.domain.paper

/**
 * 真题库仓储接口。
 *
 * 领域层只依赖此接口；正式实现 [com.poxiao.app.zhijing.data.repository.RoomPaperRepository]
 * 使用 PaperDao，测试可用内存假实现。
 *
 * 所有写操作都假设调用方已通过质量闸门；仓储不做业务校验，只负责持久化与枚举容错。
 */
interface PaperRepository {

    // ---- 试卷 ----
    suspend fun upsertPaper(paper: Paper)
    suspend fun paper(id: String): Paper?
    suspend fun paperByHash(fileHash: String): Paper?
    suspend fun papers(courseName: String? = null): List<Paper>
    suspend fun updatePaperParseState(
        id: String,
        status: ParseStatus,
        error: String?,
        updatedAt: Long = System.currentTimeMillis(),
    )

    suspend fun deletePaper(id: String)

    // ---- 题目 ----
    suspend fun upsertQuestions(questions: List<PaperQuestion>)
    suspend fun questionsForPaper(paperId: String): List<PaperQuestion>
    suspend fun question(id: String): PaperQuestion?
    suspend fun updateQuestionReview(id: String, reviewStatus: ReviewStatus, verified: Boolean)
    suspend fun markDuplicate(questionId: String, duplicateOf: String?)

    // ---- 考点 / 标注 ----
    suspend fun upsertTags(tags: List<KnowledgeTag>)
    suspend fun tags(courseName: String? = null): List<KnowledgeTag>
    suspend fun tag(id: String): KnowledgeTag?
    suspend fun upsertTagCardLinks(links: List<TagCardLink>)
    suspend fun tagCardLinks(tagId: String): List<TagCardLink>
    suspend fun upsertQuestionTags(links: List<QuestionTag>)
    suspend fun questionTags(questionId: String): List<QuestionTag>
    suspend fun questionsForTag(tagId: String): List<PaperQuestion>

    // ---- 模拟卷 / 作答 ----
    suspend fun upsertMockPaper(mockPaper: MockPaper)
    suspend fun mockPaper(id: String): MockPaper?
    suspend fun mockPapers(courseName: String? = null): List<MockPaper>
    suspend fun upsertAttempt(attempt: MockAttempt)
    suspend fun upsertAnswers(answers: List<MockAnswer>)
    suspend fun answersFor(attemptId: String): List<MockAnswer>

    // ---- 导入作业 ----
    suspend fun recordImportJob(job: ImportJob)
    suspend fun importJobs(limit: Int = 50): List<ImportJob>

    /**
     * 一次导入的落库捷径：卷、题、标注、作业一起提交。
     * 默认实现只串行调用上面的原子方法，事务边界由实现类决定。
     */
    suspend fun saveImport(
        paper: Paper,
        questions: List<PaperQuestion>,
        questionTags: List<QuestionTag>,
        job: ImportJob,
    ) {
        upsertPaper(paper)
        if (questions.isNotEmpty()) upsertQuestions(questions)
        if (questionTags.isNotEmpty()) upsertQuestionTags(questionTags)
        recordImportJob(job)
    }
}
