package com.poxiao.app.zhijing.plugin

import com.poxiao.app.zhijing.domain.paper.ImportJob
import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import com.poxiao.app.zhijing.domain.paper.MockAnswer
import com.poxiao.app.zhijing.domain.paper.MockAttempt
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperRepository
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.poxiao.app.zhijing.domain.paper.QuestionTag
import com.poxiao.app.zhijing.domain.paper.ReviewStatus
import com.poxiao.app.zhijing.domain.paper.TagCardLink

/** 插件测试用的内存真题仓储。 */
class FakePaperRepository : PaperRepository {

    val papers = linkedMapOf<String, Paper>()
    val questions = linkedMapOf<String, PaperQuestion>()
    val tags = linkedMapOf<String, KnowledgeTag>()
    val tagCardLinks = mutableListOf<TagCardLink>()
    val questionTags = mutableListOf<QuestionTag>()
    val mockPapers = linkedMapOf<String, MockPaper>()
    val attempts = linkedMapOf<String, MockAttempt>()
    val answers = mutableListOf<MockAnswer>()
    val jobs = mutableListOf<ImportJob>()

    override suspend fun upsertPaper(paper: Paper) {
        papers[paper.id] = paper
    }

    override suspend fun paper(id: String): Paper? = papers[id]

    override suspend fun paperByHash(fileHash: String): Paper? =
        papers.values.firstOrNull { it.fileHash == fileHash }

    override suspend fun papers(courseName: String?): List<Paper> =
        if (courseName == null) papers.values.toList()
        else papers.values.filter { it.courseName == courseName }

    override suspend fun updatePaperParseState(
        id: String,
        status: ParseStatus,
        error: String?,
        updatedAt: Long,
    ) {
        val current = papers[id] ?: return
        papers[id] = current.copy(
            parseStatus = status,
            parseError = error,
            updatedAt = updatedAt,
        )
    }

    override suspend fun deletePaper(id: String) {
        papers.remove(id)
        questions.entries.removeAll { it.value.paperId == id }
    }

    override suspend fun upsertQuestions(questions: List<PaperQuestion>) {
        questions.forEach { this.questions[it.id] = it }
    }

    override suspend fun questionsForPaper(paperId: String): List<PaperQuestion> =
        questions.values.filter { it.paperId == paperId }.sortedBy { it.number }

    override suspend fun question(id: String): PaperQuestion? = questions[id]

    override suspend fun updateQuestionReview(
        id: String,
        reviewStatus: ReviewStatus,
        verified: Boolean,
    ) {
        val current = questions[id] ?: return
        questions[id] = current.copy(reviewStatus = reviewStatus, verified = verified)
    }

    override suspend fun markDuplicate(questionId: String, duplicateOf: String?) {
        val current = questions[questionId] ?: return
        questions[questionId] = current.copy(duplicateOf = duplicateOf)
    }

    override suspend fun upsertTags(tags: List<KnowledgeTag>) {
        tags.forEach { this.tags[it.id] = it }
    }

    override suspend fun tags(courseName: String?): List<KnowledgeTag> =
        if (courseName == null) tags.values.toList()
        else tags.values.filter { it.courseName == courseName }

    override suspend fun tag(id: String): KnowledgeTag? = tags[id]

    override suspend fun upsertTagCardLinks(links: List<TagCardLink>) {
        tagCardLinks.removeAll { existing -> links.any { it.tagId == existing.tagId && it.cardId == existing.cardId } }
        tagCardLinks += links
    }

    override suspend fun tagCardLinks(tagId: String): List<TagCardLink> =
        tagCardLinks.filter { it.tagId == tagId }

    override suspend fun upsertQuestionTags(links: List<QuestionTag>) {
        questionTags.removeAll { existing ->
            links.any { it.questionId == existing.questionId && it.tagId == existing.tagId }
        }
        questionTags += links
    }

    override suspend fun questionTags(questionId: String): List<QuestionTag> =
        questionTags.filter { it.questionId == questionId }

    override suspend fun questionsForTag(tagId: String): List<PaperQuestion> {
        val ids = questionTags.filter { it.tagId == tagId }.map { it.questionId }.toSet()
        return questions.values.filter { it.id in ids }
    }

    override suspend fun upsertMockPaper(mockPaper: MockPaper) {
        mockPapers[mockPaper.id] = mockPaper
    }

    override suspend fun mockPaper(id: String): MockPaper? = mockPapers[id]

    override suspend fun mockPapers(courseName: String?): List<MockPaper> =
        if (courseName == null) mockPapers.values.toList()
        else mockPapers.values.filter { it.courseName == courseName }

    override suspend fun upsertAttempt(attempt: MockAttempt) {
        attempts[attempt.id] = attempt
    }

    override suspend fun upsertAnswers(answers: List<MockAnswer>) {
        this.answers += answers
    }

    override suspend fun answersFor(attemptId: String): List<MockAnswer> =
        answers.filter { it.attemptId == attemptId }

    override suspend fun recordImportJob(job: ImportJob) {
        jobs += job
    }

    override suspend fun importJobs(limit: Int): List<ImportJob> =
        jobs.sortedByDescending { it.createdAt }.take(limit)
}
