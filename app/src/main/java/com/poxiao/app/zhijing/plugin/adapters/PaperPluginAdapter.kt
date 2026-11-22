package com.poxiao.app.zhijing.plugin.adapters

import com.poxiao.app.zhijing.data.import.ImportRequest
import com.poxiao.app.zhijing.data.import.PaperImporter
import com.poxiao.app.zhijing.domain.paper.CoverageAnalyzer
import com.poxiao.app.zhijing.domain.paper.ImportJob
import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import com.poxiao.app.zhijing.domain.paper.MockAttemptResult
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.MockPaperBuilder
import com.poxiao.app.zhijing.domain.paper.MockPaperRequest
import com.poxiao.app.zhijing.domain.paper.MockPaperResult
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperRepository
import com.poxiao.app.zhijing.domain.paper.QuestionGrade
import com.poxiao.app.zhijing.plugin.api.MockPaperSession
import com.poxiao.app.zhijing.plugin.api.PaperCoverage
import com.poxiao.app.zhijing.plugin.api.PaperDetail
import com.poxiao.app.zhijing.plugin.api.PaperImportOutcome
import com.poxiao.app.zhijing.plugin.api.PaperPlugin
import com.poxiao.app.zhijing.plugin.api.PaperSummary
import com.poxiao.app.zhijing.plugin.api.ZhijingPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginContext
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginIds

/**
 * [PaperPlugin] 的默认适配器。
 *
 * 包装：
 * - [PaperRepository]：试卷/题目/考点/模拟卷/导入作业持久化；
 * - [PaperImporter]：Markdown 导入管线；
 * - [CoverageAnalyzer]：覆盖分析；
 * - [MockPaperBuilder]：组卷与判分。
 *
 * 只组合现有实现，不修改它们；不触达 Compose / ViewModel。
 */
class PaperPluginAdapter(
    private val repositoryProvider: () -> PaperRepository,
    private val importer: PaperImporter = PaperImporter(),
    private val coverageAnalyzer: CoverageAnalyzer = CoverageAnalyzer(),
    private val mockPaperBuilder: MockPaperBuilder = MockPaperBuilder(),
) : PaperPlugin, ZhijingPlugin {

    private val repository: PaperRepository
        get() = repositoryProvider()

    override val id: String = ZhijingPluginIds.PAPER
    override val version: String = ZhijingPluginIds.defaultVersion
    override val dependencies: Set<String> = ZhijingPluginIds.dependencies.getValue(id)

    override suspend fun initialize(context: ZhijingPluginContext) = Unit

    override fun dispose() = Unit

    override suspend fun papers(courseName: String?): Result<List<PaperSummary>> = runCatching {
        val papers = repository.papers(courseName?.takeIf { it.isNotBlank() })
        val tagsByCourse = HashMap<String, List<KnowledgeTag>>()
        papers.map { paper ->
            val questions = repository.questionsForPaper(paper.id)
            val tags = tagsByCourse[paper.courseName]
                ?: repository.tags(paper.courseName).also { tagsByCourse[paper.courseName] = it }
            val tagIds = tags.mapTo(HashSet()) { it.id }
            val covered = LinkedHashSet<String>()
            if (tagIds.isNotEmpty()) {
                for (question in questions) {
                    for (link in repository.questionTags(question.id)) {
                        if (link.tagId in tagIds) covered += link.tagId
                    }
                }
            }
            PaperSummary(
                paper = paper,
                questionCount = questions.size,
                coveredTagCount = covered.size,
                totalTagCount = tagIds.size,
            )
        }
    }

    override suspend fun paperDetail(paperId: String): Result<PaperDetail> = runCatching {
        val paper = repository.paper(paperId)
            ?: throw IllegalStateException("试卷不存在或已被删除")
        val questions = repository.questionsForPaper(paperId)
        val tagNamesById = repository.tags(paper.courseName).associate { it.id to it.name }
        val tagNamesByQuestion = LinkedHashMap<String, List<String>>()
        for (question in questions) {
            val names = repository.questionTags(question.id)
                .mapNotNull { link -> tagNamesById[link.tagId] }
                .distinct()
            if (names.isNotEmpty()) tagNamesByQuestion[question.id] = names
        }
        PaperDetail(
            paper = paper,
            questions = questions,
            tagNamesByQuestion = tagNamesByQuestion,
        )
    }

    override suspend fun coverage(paperId: String): Result<PaperCoverage> = runCatching {
        val paper = repository.paper(paperId)
            ?: throw IllegalStateException("试卷不存在或已被删除")
        val questions = repository.questionsForPaper(paperId)
        val tags = repository.tags(paper.courseName)
        val questionTags = questions.flatMap { repository.questionTags(it.id) }
        val cardLinks = tags.flatMap { repository.tagCardLinks(it.id) }
        val report = coverageAnalyzer.analyze(
            papers = listOf(paper),
            questions = questions,
            tags = tags,
            questionTags = questionTags,
            cardLinks = cardLinks,
            courseName = paper.courseName,
        )
        PaperCoverage(paper = paper, report = report)
    }

    override suspend fun mockPapers(courseName: String?): Result<List<MockPaper>> =
        runCatching { repository.mockPapers(courseName?.takeIf { it.isNotBlank() }) }

    override suspend fun buildMockPaper(
        paperId: String,
        questionCount: Int,
        durationMinutes: Int,
        seed: Long,
    ): Result<MockPaperResult> = runCatching {
        val paper = repository.paper(paperId)
            ?: throw IllegalStateException("试卷不存在或已被删除")
        val questions = repository.questionsForPaper(paperId)
        if (questions.isEmpty()) {
            throw IllegalStateException("这套卷还没有题目，无法组卷")
        }
        val questionTags = questions.flatMap { repository.questionTags(it.id) }
        val result = mockPaperBuilder.build(
            request = MockPaperRequest(
                title = "${paper.courseName} 模拟卷",
                courseName = paper.courseName,
                questionCount = questionCount.coerceAtLeast(1),
                durationMinutes = durationMinutes,
                seed = seed,
            ),
            papers = listOf(paper),
            questions = questions,
            questionTags = questionTags,
        )
        if (result.questions.isEmpty()) {
            val detail = result.warnings.joinToString("；")
                .ifBlank { "题目可能缺少答案或全部为重复题" }
            throw IllegalStateException("没有可用于组卷的题目：$detail")
        }
        repository.upsertMockPaper(result.mockPaper)
        result
    }

    override suspend fun loadMockPaper(mockPaperId: String): Result<MockPaperSession> = runCatching {
        val mockPaper = repository.mockPaper(mockPaperId)
            ?: throw IllegalStateException("模拟卷不存在或已被删除。")
        val questions = mockPaper.questionIds.mapNotNull { id -> repository.question(id) }
        MockPaperSession(mockPaper = mockPaper, questions = questions)
    }

    override fun gradeAnswer(question: PaperQuestion, userAnswer: String): QuestionGrade =
        mockPaperBuilder.gradeAnswer(question, userAnswer)

    override suspend fun finishMockPaper(
        mockPaperId: String,
        questions: List<PaperQuestion>,
        userAnswers: Map<String, String>,
        attemptId: String?,
        now: Long,
    ): Result<MockAttemptResult> = runCatching {
        val mockPaper = repository.mockPaper(mockPaperId)
            ?: throw IllegalStateException("模拟卷不存在或已被删除。")
        val resolvedAttemptId = attemptId?.takeIf { it.isNotBlank() }
            ?: "mock_attempt_${mockPaper.id}_$now"
        val result = mockPaperBuilder.gradeAttempt(
            mockPaper = mockPaper,
            questions = questions,
            userAnswers = userAnswers,
            attemptId = resolvedAttemptId,
            now = now,
        )
        repository.upsertAttempt(result.attempt)
        repository.upsertAnswers(result.answers)
        result
    }

    override suspend fun importMarkdown(
        text: String,
        fileName: String,
        assetPath: String,
        syllabus: List<KnowledgeTag>,
        now: Long,
    ): Result<PaperImportOutcome> = runCatching {
        require(text.isNotBlank()) { "文件是空的。" }
        val result = importer.importMarkdown(
            ImportRequest(
                text = text,
                fileName = fileName,
                assetPath = assetPath,
                syllabus = syllabus,
                now = now,
            ),
        )
        // 先写考点，再写题目标注，避免外键顺序问题。
        if (syllabus.isNotEmpty()) {
            repository.upsertTags(syllabus)
        }
        repository.saveImport(
            paper = result.paper,
            questions = result.questions,
            questionTags = result.questionTags,
            job = result.importJob,
        )
        PaperImportOutcome(
            job = result.importJob,
            paper = result.paper,
            questionCount = result.questions.size,
            warnings = result.warnings,
        )
    }

    override suspend fun importJobs(limit: Int): List<ImportJob> =
        runCatching { repository.importJobs(limit) }.getOrDefault(emptyList())
}
