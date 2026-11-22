package com.poxiao.app.zhijing.data.repository

import com.poxiao.app.zhijing.data.local.dao.PaperDao
import com.poxiao.app.zhijing.data.local.entity.ImportJobEntity
import com.poxiao.app.zhijing.data.local.entity.KnowledgeTagEntity
import com.poxiao.app.zhijing.data.local.entity.MockAnswerEntity
import com.poxiao.app.zhijing.data.local.entity.MockAttemptEntity
import com.poxiao.app.zhijing.data.local.entity.MockPaperEntity
import com.poxiao.app.zhijing.data.local.entity.PaperEntity
import com.poxiao.app.zhijing.data.local.entity.PaperQuestionEntity
import com.poxiao.app.zhijing.data.local.entity.QuestionTagEntity
import com.poxiao.app.zhijing.data.local.entity.TagCardLinkEntity
import com.poxiao.app.zhijing.domain.paper.BBox
import com.poxiao.app.zhijing.domain.paper.ExamType
import com.poxiao.app.zhijing.domain.paper.GradingMode
import com.poxiao.app.zhijing.domain.paper.ImportJob
import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import com.poxiao.app.zhijing.domain.paper.MockAnswer
import com.poxiao.app.zhijing.domain.paper.MockAttempt
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.PaperRepository
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.poxiao.app.zhijing.domain.paper.QuestionTag
import com.poxiao.app.zhijing.domain.paper.ReviewStatus
import com.poxiao.app.zhijing.domain.paper.SourceType
import com.poxiao.app.zhijing.domain.paper.TagCardLink
import org.json.JSONArray

/**
 * 真题库仓储的 Room 实现。
 *
 * - 构造只依赖 [PaperDao]，不直接持有 ZhijingDatabase，便于集成方注册后装配；
 * - 列表字段以 JSON 字符串存储，读回时容错；
 * - 枚举未知值回退到安全默认，避免版本升级导致启动崩溃。
 */
class RoomPaperRepository(
    private val dao: PaperDao,
) : PaperRepository {

    // ---- 试卷 ----

    override suspend fun upsertPaper(paper: Paper) {
        dao.upsertPaper(paper.toEntity())
    }

    override suspend fun paper(id: String): Paper? = dao.paper(id)?.toDomain()

    override suspend fun paperByHash(fileHash: String): Paper? =
        dao.paperByHash(fileHash)?.toDomain()

    override suspend fun papers(courseName: String?): List<Paper> {
        val rows = if (courseName == null) dao.papers() else dao.papersForCourse(courseName)
        return rows.map { it.toDomain() }
    }

    override suspend fun updatePaperParseState(
        id: String,
        status: ParseStatus,
        error: String?,
        updatedAt: Long,
    ) {
        dao.updateParseState(id = id, status = status.name, parseError = error, updatedAt = updatedAt)
    }

    override suspend fun deletePaper(id: String) {
        dao.deletePaper(id)
    }

    // ---- 题目 ----

    override suspend fun upsertQuestions(questions: List<PaperQuestion>) {
        if (questions.isEmpty()) return
        dao.upsertQuestions(questions.map { it.toEntity() })
    }

    override suspend fun questionsForPaper(paperId: String): List<PaperQuestion> =
        dao.questionsForPaper(paperId).map { it.toDomain() }

    override suspend fun question(id: String): PaperQuestion? = dao.question(id)?.toDomain()

    override suspend fun updateQuestionReview(
        id: String,
        reviewStatus: ReviewStatus,
        verified: Boolean,
    ) {
        dao.updateReview(id = id, reviewStatus = reviewStatus.name, verified = verified)
    }

    override suspend fun markDuplicate(questionId: String, duplicateOf: String?) {
        dao.updateDuplicate(questionId = questionId, duplicateOf = duplicateOf)
    }

    // ---- 考点 / 标注 ----

    override suspend fun upsertTags(tags: List<KnowledgeTag>) {
        if (tags.isEmpty()) return
        dao.upsertTags(tags.map { it.toEntity() })
    }

    override suspend fun tags(courseName: String?): List<KnowledgeTag> {
        val rows = if (courseName == null) dao.tags() else dao.tagsForCourse(courseName)
        return rows.map { it.toDomain() }
    }

    override suspend fun tag(id: String): KnowledgeTag? = dao.tag(id)?.toDomain()

    override suspend fun upsertTagCardLinks(links: List<TagCardLink>) {
        if (links.isEmpty()) return
        dao.upsertTagCardLinks(links.map { it.toEntity() })
    }

    override suspend fun tagCardLinks(tagId: String): List<TagCardLink> =
        dao.tagCardLinks(tagId).map { it.toDomain() }

    override suspend fun upsertQuestionTags(links: List<QuestionTag>) {
        if (links.isEmpty()) return
        dao.upsertQuestionTags(links.map { it.toEntity() })
    }

    override suspend fun questionTags(questionId: String): List<QuestionTag> =
        dao.questionTags(questionId).map { it.toDomain() }

    override suspend fun questionsForTag(tagId: String): List<PaperQuestion> =
        dao.questionsForTag(tagId).map { it.toDomain() }

    // ---- 模拟卷 / 作答 ----

    override suspend fun upsertMockPaper(mockPaper: MockPaper) {
        dao.upsertMockPaper(mockPaper.toEntity())
    }

    override suspend fun mockPaper(id: String): MockPaper? = dao.mockPaper(id)?.toDomain()

    override suspend fun mockPapers(courseName: String?): List<MockPaper> {
        val rows = if (courseName == null) {
            dao.mockPapers()
        } else {
            dao.mockPapersForCourse(courseName)
        }
        return rows.map { it.toDomain() }
    }

    override suspend fun upsertAttempt(attempt: MockAttempt) {
        dao.upsertAttempt(attempt.toEntity())
    }

    override suspend fun upsertAnswers(answers: List<MockAnswer>) {
        if (answers.isEmpty()) return
        dao.upsertMockAnswers(answers.map { it.toEntity() })
    }

    override suspend fun answersFor(attemptId: String): List<MockAnswer> =
        dao.answersFor(attemptId).map { it.toDomain() }

    // ---- 导入作业 ----

    override suspend fun recordImportJob(job: ImportJob) {
        dao.upsertImportJob(job.toEntity())
    }

    override suspend fun importJobs(limit: Int): List<ImportJob> =
        dao.recentImportJobs(limit.coerceAtLeast(1)).map { it.toDomain() }
}

// ---------------------------------------------------------------------------
// Entity ↔ Domain
// ---------------------------------------------------------------------------

private fun PaperEntity.toDomain(): Paper = Paper(
    id = id,
    title = title,
    courseName = courseName,
    year = year,
    examType = decodeEnum(examType, ExamType.OTHER),
    sourceType = decodeEnum(sourceType, SourceType.SELF_BUILT),
    license = license,
    sourceUrl = sourceUrl,
    fileHash = fileHash,
    parseStatus = decodeEnum(parseStatus, ParseStatus.FAILED),
    parseError = parseError,
    parserVersion = parserVersion,
    assetPath = assetPath,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun Paper.toEntity(): PaperEntity = PaperEntity(
    id = id,
    title = title,
    courseName = courseName,
    year = year,
    examType = examType.name,
    sourceType = sourceType.name,
    license = license,
    sourceUrl = sourceUrl,
    fileHash = fileHash,
    parseStatus = parseStatus.name,
    parseError = parseError,
    parserVersion = parserVersion,
    assetPath = assetPath,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun PaperQuestionEntity.toDomain(): PaperQuestion = PaperQuestion(
    id = id,
    paperId = paperId,
    number = number,
    originalNumber = originalNumber,
    type = decodeEnum(type, PaperQuestionType.SHORT),
    stem = stem,
    options = readStrings(optionsJson),
    answer = answer,
    acceptedAnswers = readStrings(acceptedAnswersJson, keepBlanks = true),
    blankCount = blankCount,
    explanation = explanation,
    score = score,
    section = section,
    reviewStatus = decodeEnum(reviewStatus, ReviewStatus.NEEDS_REVIEW),
    gradingMode = decodeEnum(gradingMode, GradingMode.MANUAL),
    parseWarnings = readStrings(parseWarningsJson),
    cardId = cardId,
    page = page,
    bbox = readBBox(bboxJson),
    verified = verified,
    duplicateOf = duplicateOf,
    difficulty = difficulty,
    createdAt = createdAt,
)

private fun PaperQuestion.toEntity(): PaperQuestionEntity = PaperQuestionEntity(
    id = id,
    paperId = paperId,
    number = number,
    originalNumber = originalNumber,
    type = type.name,
    stem = stem,
    optionsJson = writeStrings(options),
    answer = answer,
    acceptedAnswersJson = writeStrings(acceptedAnswers),
    blankCount = blankCount,
    explanation = explanation,
    score = score,
    section = section,
    reviewStatus = reviewStatus.name,
    gradingMode = gradingMode.name,
    parseWarningsJson = writeStrings(parseWarnings),
    cardId = cardId,
    page = page,
    bboxJson = writeBBox(bbox),
    verified = verified,
    duplicateOf = duplicateOf,
    difficulty = difficulty,
    createdAt = createdAt,
)

private fun KnowledgeTagEntity.toDomain(): KnowledgeTag = KnowledgeTag(
    id = id,
    courseName = courseName,
    chapter = chapter,
    name = name,
    aliases = readStrings(aliasesJson),
    weight = weight,
    syllabusRef = syllabusRef,
    createdAt = createdAt,
)

private fun KnowledgeTag.toEntity(): KnowledgeTagEntity = KnowledgeTagEntity(
    id = id,
    courseName = courseName,
    chapter = chapter,
    name = name,
    aliasesJson = writeStrings(aliases),
    weight = weight,
    syllabusRef = syllabusRef,
    createdAt = createdAt,
)

private fun TagCardLinkEntity.toDomain(): TagCardLink = TagCardLink(
    tagId = tagId,
    cardId = cardId,
    weight = weight,
    mastery = mastery,
)

private fun TagCardLink.toEntity(): TagCardLinkEntity = TagCardLinkEntity(
    tagId = tagId,
    cardId = cardId,
    weight = weight,
    mastery = mastery,
)

private fun QuestionTagEntity.toDomain(): QuestionTag = QuestionTag(
    questionId = questionId,
    tagId = tagId,
    confidence = confidence,
    source = source,
)

private fun QuestionTag.toEntity(): QuestionTagEntity = QuestionTagEntity(
    questionId = questionId,
    tagId = tagId,
    confidence = confidence,
    source = source,
)

private fun MockPaperEntity.toDomain(): MockPaper = MockPaper(
    id = id,
    title = title,
    courseName = courseName,
    questionIds = readStrings(questionIdsJson),
    totalScore = totalScore,
    durationMinutes = durationMinutes,
    seed = seed,
    createdAt = createdAt,
)

private fun MockPaper.toEntity(): MockPaperEntity = MockPaperEntity(
    id = id,
    title = title,
    courseName = courseName,
    questionIdsJson = writeStrings(questionIds),
    totalScore = totalScore,
    durationMinutes = durationMinutes,
    seed = seed,
    createdAt = createdAt,
)

private fun MockAttemptEntity.toDomain(): MockAttempt = MockAttempt(
    id = id,
    mockPaperId = mockPaperId,
    startedAt = startedAt,
    submittedAt = submittedAt,
    objectiveScore = objectiveScore,
    totalScore = totalScore,
    manualPending = manualPending,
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

private fun MockAnswerEntity.toDomain(): MockAnswer = MockAnswer(
    id = id,
    attemptId = attemptId,
    questionId = questionId,
    userAnswer = userAnswer,
    awardedScore = awardedScore,
    correct = correct,
    gradingMode = decodeEnum(gradingMode, GradingMode.MANUAL),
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

private fun ImportJobEntity.toDomain(): ImportJob = ImportJob(
    id = id,
    fileName = fileName,
    sourcePath = sourcePath,
    fileHash = fileHash,
    parserVersion = parserVersion,
    status = decodeEnum(status, ParseStatus.FAILED),
    paperId = paperId,
    questionCount = questionCount,
    message = message,
    createdAt = createdAt,
    finishedAt = finishedAt,
)

private fun ImportJob.toEntity(): ImportJobEntity = ImportJobEntity(
    id = id,
    fileName = fileName,
    sourcePath = sourcePath,
    fileHash = fileHash,
    parserVersion = parserVersion,
    status = status.name,
    paperId = paperId,
    questionCount = questionCount,
    message = message,
    createdAt = createdAt,
    finishedAt = finishedAt,
)

// ---------------------------------------------------------------------------
// JSON / 枚举辅助
// ---------------------------------------------------------------------------

private inline fun <reified T : Enum<T>> decodeEnum(value: String, fallback: T): T =
    runCatching { enumValueOf<T>(value) }.getOrDefault(fallback)

private fun writeStrings(values: List<String>): String {
    val array = JSONArray()
    for (value in values) array.put(value)
    return array.toString()
}

private fun readStrings(json: String, keepBlanks: Boolean = false): List<String> {
    if (json.isBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(json)
        (0 until array.length())
            .map { index -> array.optString(index, "") }
            .filter { keepBlanks || it.isNotBlank() }
    }.getOrDefault(emptyList())
}

private fun writeBBox(box: BBox?): String? {
    if (box == null) return null
    val array = JSONArray()
    array.put(box.left)
    array.put(box.top)
    array.put(box.right)
    array.put(box.bottom)
    return array.toString()
}

private fun readBBox(json: String?): BBox? {
    if (json.isNullOrBlank()) return null
    return runCatching {
        val array = JSONArray(json)
        if (array.length() < 4) return@runCatching null
        BBox(
            left = array.getDouble(0),
            top = array.getDouble(1),
            right = array.getDouble(2),
            bottom = array.getDouble(3),
        )
    }.getOrNull()
}
