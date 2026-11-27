package com.poxiao.app.zhijing.ui.paper

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.poxiao.app.zhijing.data.import.ImportRequest
import com.poxiao.app.zhijing.data.import.ImportSource
import com.poxiao.app.zhijing.data.import.PaperImportOutcome
import com.poxiao.app.zhijing.data.import.PaperImportService
import com.poxiao.app.zhijing.data.import.PaperImportStore
import com.poxiao.app.zhijing.data.ZhijingRuntime
import com.poxiao.app.zhijing.domain.paper.CoverageAnalyzer
import com.poxiao.app.zhijing.domain.paper.CoverageReport
import com.poxiao.app.zhijing.domain.paper.ImportJob
import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.MockPaperBuilder
import com.poxiao.app.zhijing.domain.paper.MockPaperRequest
import com.poxiao.app.zhijing.domain.paper.MockAttempt
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperRepository
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.poxiao.app.zhijing.domain.paper.QuestionGrade
import com.poxiao.app.zhijing.domain.paper.QuestionTag
import com.poxiao.app.zhijing.domain.paper.TagCardLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val MAX_IMPORT_BYTES = 52 * 1024 * 1024

/**
 * 真题库列表项：把「卷 + 题数 + 考点覆盖」压成 UI 直接可用的模型。
 */
data class PaperListEntry(
    val paper: Paper,
    val questionCount: Int,
    val coveredTagCount: Int,
    val totalTagCount: Int,
    val totalScore: Double = 0.0,
) {
    /** 考点覆盖率 0..1；没有考点大纲时为 0。 */
    val coverage: Double
        get() = if (totalTagCount <= 0) 0.0 else coveredTagCount.toDouble() / totalTagCount

    val coverageLabel: String
        get() = if (totalTagCount <= 0) "未标注考点" else "$coveredTagCount/$totalTagCount 考点"
}

enum class PaperImportQueueStatus { PENDING, RUNNING, DONE, FAILED }

data class PaperImportQueueItem(
    val fileName: String,
    val status: PaperImportQueueStatus = PaperImportQueueStatus.PENDING,
    val questionCount: Int = 0,
    val message: String = "",
)

data class PaperUiState(
    // 列表
    val loading: Boolean = true,
    val error: String? = null,
    val message: String? = null,
    val papers: List<PaperListEntry> = emptyList(),

    // 原卷详情
    val selectedPaper: Paper? = null,
    val detailPaperId: String? = null,
    val questions: List<PaperQuestion> = emptyList(),
    val questionTagNames: Map<String, List<String>> = emptyMap(),
    val detailLoading: Boolean = false,
    val detailError: String? = null,

    // 覆盖分析
    val coverageBuilding: Boolean = false,
    val coverageError: String? = null,
    val coveragePaperId: String? = null,
    val coveragePaper: Paper? = null,
    val coverage: CoverageReport? = null,

    // 示例卷导入
    val importing: Boolean = false,
    val job: ImportJob? = null,
    val importError: String? = null,
    val importQueue: List<PaperImportQueueItem> = emptyList(),

    // 模拟组卷
    val mockBuilding: Boolean = false,
    val mockError: String? = null,
    val mockPaper: MockPaper? = null,
    val mockPapers: List<MockPaper> = emptyList(),

    // 模拟作答
    val mockLoading: Boolean = false,
    val mockActivePaper: MockPaper? = null,
    val mockQuestions: List<PaperQuestion> = emptyList(),
    val mockUserAnswers: Map<String, String> = emptyMap(),
    val mockGrades: Map<String, QuestionGrade> = emptyMap(),
    val mockAttempt: MockAttempt? = null,
    val mockFinished: Boolean = false,
)

/**
 * 真题库 ViewModel。
 *
 * 只做编排：读资产 → 调导入管线 → 落库 → 刷新列表；
 * 读卷/题/考点 → 调 CoverageAnalyzer 或 MockPaperBuilder。
 * 所有业务算法仍在 domain 层，本类不重复实现。
 */
class PaperViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PaperRepository = PaperUiRuntime.repository(application)
    private val importService: PaperImportService = PaperUiRuntime.importService(application)
    private val importStore: PaperImportStore = PaperUiRuntime.importStore(application)
    private val wrongQuestionRepository = PaperUiRuntime.wrongQuestionRepository(application)
    private val coverageAnalyzer = CoverageAnalyzer()
    private val mockPaperBuilder = MockPaperBuilder()

    private val _state = MutableStateFlow(PaperUiState())
    val state: StateFlow<PaperUiState> = _state.asStateFlow()

    // ---------------------------------------------------------------------
    // 列表
    // ---------------------------------------------------------------------

    fun loadPapers() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val outcome = withContext(Dispatchers.IO) {
                runCatching { buildPaperEntries() to repository.mockPapers() }
            }
            outcome.onSuccess { (entries, mocks) ->
                _state.update { it.copy(loading = false, papers = entries, mockPapers = mocks) }
            }.onFailure { throwable ->
                _state.update {
                    it.copy(
                        loading = false,
                        error = "加载真题库失败：${throwable.uiText()}",
                    )
                }
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    // ---------------------------------------------------------------------
    // 示例卷导入
    // ---------------------------------------------------------------------

    fun importSample() {
        if (_state.value.importing) return
        _state.update {
            it.copy(
                importing = true,
                job = null,
                importError = null,
                message = null,
            )
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { performSampleImport() }
            }
            outcome.onSuccess { summary ->
                _state.update {
                    it.copy(
                        importing = false,
                        job = summary.job,
                        importError = summary.error,
                        message = summary.message,
                    )
                }
                loadPapers()
            }.onFailure { throwable ->
                _state.update {
                    it.copy(
                        importing = false,
                        importError = "导入失败：${throwable.uiText()}",
                    )
                }
            }
        }
    }

    fun clearImportFeedback() {
        _state.update { it.copy(job = null, importError = null) }
    }

    /** 单文件导入，保留给旧入口。 */
    fun importFile(uri: Uri) {
        importFiles(listOf(uri))
    }

    /** 多文件顺序导入：先排队，再逐个解析、落库、刷新列表。 */
    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty() || _state.value.importing) return
        val initial = uris.map { uri -> PaperImportQueueItem(displayName(uri)) }
        _state.update {
            it.copy(
                importing = true,
                job = null,
                importError = null,
                message = null,
                importQueue = initial,
            )
        }
        viewModelScope.launch {
            var importedAny = false
            for ((index, uri) in uris.withIndex()) {
                _state.update { current ->
                    current.copy(
                        importQueue = current.importQueue.mapIndexed { i, item ->
                            if (i == index) item.copy(status = PaperImportQueueStatus.RUNNING) else item
                        },
                    )
                }
                val outcome = withContext(Dispatchers.IO) {
                    runCatching { performFileImport(uri) }
                }
                outcome.onSuccess { summary ->
                    importedAny = true
                    _state.update { current ->
                        current.copy(
                            job = summary.job,
                            importError = summary.error,
                            message = summary.message,
                            importQueue = current.importQueue.mapIndexed { i, item ->
                                if (i == index) {
                                    item.copy(
                                        status = if (summary.error == null) {
                                            PaperImportQueueStatus.DONE
                                        } else {
                                            PaperImportQueueStatus.FAILED
                                        },
                                        questionCount = summary.job.questionCount,
                                        message = summary.error ?: summary.message,
                                    )
                                } else {
                                    item
                                }
                            },
                        )
                    }
                }.onFailure { throwable ->
                    _state.update { current ->
                        current.copy(
                            importQueue = current.importQueue.mapIndexed { i, item ->
                                if (i == index) {
                                    item.copy(
                                        status = PaperImportQueueStatus.FAILED,
                                        message = throwable.uiText(),
                                    )
                                } else {
                                    item
                                }
                            },
                        )
                    }
                }
            }
            _state.update { it.copy(importing = false) }
            if (importedAny) {
                runCatching { ZhijingRuntime.examWeightSync(getApplication()).syncAll() }
            }
            loadPapers()
        }
    }

    private fun displayName(uri: Uri): String =
        getApplication<Application>().contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: "导入的试卷"

    private suspend fun performFileImport(uri: Uri): SampleImportSummary {
        val resolver = getApplication<Application>().contentResolver
        val fileName = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }?.takeIf { it.isNotBlank() } ?: "导入的试卷.md"

        val bytes = resolver.openInputStream(uri)?.use { input ->
            val buffer = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(chunk)
                if (read < 0) break
                total += read
                require(total <= MAX_IMPORT_BYTES) { "文件超过 50 MB，请拆分后再导入。" }
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        } ?: throw IllegalStateException("无法读取这个文件。")

        require(bytes.isNotEmpty()) { "文件是空的。" }
        val now = System.currentTimeMillis()
        val outcome = importService.import(
            source = ImportSource(
                fileName = fileName,
                bytes = bytes,
                mimeType = resolver.getType(uri),
                assetPath = uri.toString(),
            ),
            request = ImportRequest(
                text = "",
                fileName = fileName,
                assetPath = uri.toString(),
                now = now,
                autoTag = true,
            ),
            store = importStore,
            now = now,
        )
        if (outcome is PaperImportOutcome.Imported) {
            runCatching { ZhijingRuntime.examWeightSync(getApplication()).syncAll() }
        }
        return outcome.toSummary(fileName)
    }

    private suspend fun performSampleImport(): SampleImportSummary {
        val bytes = getApplication<Application>().assets
            .open(PaperSampleSyllabus.ASSET_PATH)
            .use { it.readBytes() }
        val now = System.currentTimeMillis()
        val outcome = importService.import(
            source = ImportSource(
                fileName = PaperSampleSyllabus.FILE_NAME,
                bytes = bytes,
                mimeType = "text/markdown",
                assetPath = "assets/${PaperSampleSyllabus.ASSET_PATH}",
            ),
            request = ImportRequest(
                text = "",
                fileName = PaperSampleSyllabus.FILE_NAME,
                assetPath = "assets/${PaperSampleSyllabus.ASSET_PATH}",
                syllabus = PaperSampleSyllabus.tags(now),
                now = now,
                autoTag = true,
            ),
            store = importStore,
            now = now,
        )
        if (outcome is PaperImportOutcome.Imported) {
            runCatching { ZhijingRuntime.examWeightSync(getApplication()).syncAll() }
        }
        return outcome.toSummary(PaperSampleSyllabus.FILE_NAME)
    }

    private fun PaperImportOutcome.toSummary(fileName: String): SampleImportSummary = when (this) {
        is PaperImportOutcome.Imported -> {
            val result = result
            SampleImportSummary(
                job = result.importJob,
                message = "已导入「${result.paper.title}」：${result.questions.size} 题。",
                error = if (result.questions.isEmpty()) {
                    result.warnings.joinToString("；").ifBlank { "未解析出题目" }
                } else {
                    null
                },
            )
        }
        is PaperImportOutcome.Duplicate -> SampleImportSummary(
            job = existingJob ?: ImportJob(
                id = existingPaperId ?: "duplicate",
                fileName = fileName,
                status = ParseStatus.PARSED,
            ),
            message = "这份试卷已经导入过，未重复写入。",
            error = null,
        )
        is PaperImportOutcome.Failed -> SampleImportSummary(
            job = job,
            message = "「$fileName」导入失败。",
            error = error.message,
        )
    }

    // ---------------------------------------------------------------------
    // 原卷详情
    // ---------------------------------------------------------------------

    fun selectPaper(paperId: String) {
        if (paperId.isBlank()) return
        _state.update { current ->
            val known = current.papers.firstOrNull { it.paper.id == paperId }?.paper
                ?: current.selectedPaper?.takeIf { it.id == paperId }
            current.copy(
                selectedPaper = known,
                detailPaperId = paperId,
                questions = emptyList(),
                questionTagNames = emptyMap(),
                detailLoading = true,
                detailError = null,
                message = null,
                mockBuilding = false,
                mockError = null,
                mockPaper = null,
            )
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { loadPaperDetail(paperId) }
            }
            outcome.onSuccess { snapshot ->
                _state.update { current ->
                    if (current.detailPaperId != paperId) {
                        current
                    } else {
                        current.copy(
                            selectedPaper = snapshot.paper,
                            questions = snapshot.questions,
                            questionTagNames = snapshot.tagNames,
                            detailLoading = false,
                            detailError = null,
                        )
                    }
                }
            }.onFailure { throwable ->
                _state.update { current ->
                    if (current.detailPaperId != paperId) {
                        current
                    } else {
                        current.copy(
                            detailLoading = false,
                            detailError = "加载原卷失败：${throwable.uiText()}",
                        )
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // 覆盖分析
    // ---------------------------------------------------------------------

    fun buildCoverage(paperId: String) {
        if (paperId.isBlank()) return
        if (_state.value.coverageBuilding && _state.value.coveragePaperId == paperId) return
        _state.update {
            it.copy(
                coverageBuilding = true,
                coverageError = null,
                coverage = null,
                coveragePaperId = paperId,
            )
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { loadCoverage(paperId) }
            }
            outcome.onSuccess { snapshot ->
                _state.update { current ->
                    if (current.coveragePaperId != paperId) {
                        current
                    } else {
                        current.copy(
                            coverageBuilding = false,
                            coverage = snapshot.report,
                            coveragePaper = snapshot.paper,
                            coverageError = null,
                        )
                    }
                }
            }.onFailure { throwable ->
                _state.update { current ->
                    if (current.coveragePaperId != paperId) {
                        current
                    } else {
                        current.copy(
                            coverageBuilding = false,
                            coverageError = "统计覆盖失败：${throwable.uiText()}",
                        )
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // 模拟组卷
    // ---------------------------------------------------------------------

    fun startMock() {
        val paper = _state.value.selectedPaper
        if (paper == null) {
            _state.update { it.copy(mockError = "请先选择一套真题") }
            return
        }
        if (_state.value.mockBuilding) return
        _state.update {
            it.copy(
                mockBuilding = true,
                mockError = null,
                mockPaper = null,
                message = null,
            )
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { buildMockPaper(paper) }
            }
            outcome.onSuccess { mockPaper ->
                _state.update { current ->
                    if (current.selectedPaper?.id != paper.id) {
                        current
                    } else {
                        current.copy(
                            mockBuilding = false,
                            mockPaper = mockPaper,
                            message = "已生成模拟卷：${mockPaper.questionIds.size} 题，" +
                                "共 ${formatScore(mockPaper.totalScore)} 分。",
                        )
                    }
                }
            }.onFailure { throwable ->
                _state.update { current ->
                    if (current.selectedPaper?.id != paper.id) {
                        current
                    } else {
                        current.copy(
                            mockBuilding = false,
                            mockError = "组卷失败：${throwable.uiText()}",
                        )
                    }
                }
            }
        }
    }

    fun clearMockFeedback() {
        _state.update { it.copy(mockError = null, mockPaper = null) }
    }

    /**
     * 从整个真题库（或指定课程）组一套模拟卷。
     *
     * 与详情页的 [startMock] 不同：这里跨多套试卷抽题，考点出现频次参与权重，
     * 组卷成功后由页面消费 [PaperUiState.mockPaper] 并跳转到作答页。
     */
    fun buildLibraryMock(
        courseName: String?,
        questionCount: Int = 20,
        durationMinutes: Int = 90,
        shuffle: Boolean = false,
    ) {
        if (_state.value.mockBuilding) return
        val entries = _state.value.papers
        if (entries.isEmpty()) {
            _state.update { it.copy(mockError = "真题库还没有试卷，先导入一套真题") }
            return
        }
        _state.update {
            it.copy(
                mockBuilding = true,
                mockError = null,
                mockPaper = null,
                message = null,
            )
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    buildMockFromPapers(
                        papers = entries.map { it.paper },
                        courseName = courseName,
                        questionCount = questionCount,
                        durationMinutes = durationMinutes,
                        shuffle = shuffle,
                    )
                }
            }
            outcome.onSuccess { mockPaper ->
                val mocks = withContext(Dispatchers.IO) {
                    runCatching { repository.mockPapers() }.getOrDefault(_state.value.mockPapers)
                }
                _state.update {
                    it.copy(
                        mockBuilding = false,
                        mockPaper = mockPaper,
                        mockPapers = mocks,
                        message = "已生成模拟卷：${mockPaper.questionIds.size} 题，" +
                            "共 ${formatScore(mockPaper.totalScore)} 分。",
                    )
                }
            }.onFailure { throwable ->
                _state.update {
                    it.copy(
                        mockBuilding = false,
                        mockError = "组卷失败：${throwable.uiText()}",
                    )
                }
            }
        }
    }

    /** 页面跳转成功后清掉一次性组卷结果，避免返回时重复跳转。 */
    fun consumeBuiltMock() {
        _state.update { it.copy(mockPaper = null) }
    }

    // ---------------------------------------------------------------------
    // 模拟作答
    // ---------------------------------------------------------------------

    fun openMockPaper(mockPaperId: String) {
        _state.update {
            it.copy(
                mockLoading = true,
                mockError = null,
                mockActivePaper = null,
                mockQuestions = emptyList(),
                mockUserAnswers = emptyMap(),
                mockGrades = emptyMap(),
                mockAttempt = null,
                mockFinished = false,
            )
        }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val mock = repository.mockPaper(mockPaperId)
                        ?: throw IllegalStateException("模拟卷不存在或已被删除。")
                    val questions = mock.questionIds.mapNotNull { id -> repository.question(id) }
                    mock to questions
                }
            }
            outcome.onSuccess { (mock, questions) ->
                _state.update {
                    it.copy(
                        mockLoading = false,
                        mockActivePaper = mock,
                        mockQuestions = questions,
                        mockError = if (questions.isEmpty()) "这份模拟卷没有可用题目。" else null,
                    )
                }
            }.onFailure { throwable ->
                _state.update {
                    it.copy(mockLoading = false, mockError = "加载模拟卷失败：${throwable.uiText()}")
                }
            }
        }
    }

    /** 恢复本机草稿；只写入内存答案，不判分。 */
    fun restoreMockDraft(answers: Map<String, String>) {
        if (answers.isEmpty()) return
        _state.update { it.copy(mockUserAnswers = it.mockUserAnswers + answers) }
    }

    /** 模拟考中只保存草稿，不判分；交卷时统一 gradeAttempt。 */
    fun saveMockDraft(questionId: String, userAnswer: String) {
        _state.update {
            it.copy(mockUserAnswers = it.mockUserAnswers + (questionId to userAnswer))
        }
    }

    fun submitMockAnswer(questionId: String, userAnswer: String) {
        val current = _state.value
        val question = current.mockQuestions.firstOrNull { it.id == questionId } ?: return
        val grade = mockPaperBuilder.gradeAnswer(question, userAnswer)
        _state.update {
            it.copy(
                mockUserAnswers = it.mockUserAnswers + (questionId to userAnswer),
                mockGrades = it.mockGrades + (questionId to grade),
            )
        }
    }

    fun finishMockPaper() {
        val current = _state.value
        val mock = current.mockActivePaper ?: return
        if (current.mockBuilding) return
        _state.update { it.copy(mockBuilding = true, mockError = null) }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val result = mockPaperBuilder.gradeAttempt(
                        mockPaper = mock,
                        questions = current.mockQuestions,
                        userAnswers = current.mockUserAnswers,
                        attemptId = "mock_attempt_${mock.id}_${System.currentTimeMillis()}",
                    )
                    repository.upsertAttempt(result.attempt)
                    repository.upsertAnswers(result.answers)
                    runCatching {
                        wrongQuestionRepository.recordAttempt(result.attempt, result.answers)
                    }
                    result
                }
            }
            outcome.onSuccess { result ->
                _state.update {
                    it.copy(
                        mockBuilding = false,
                        mockFinished = true,
                        mockAttempt = result.attempt,
                        mockGrades = result.grades.associateBy { grade -> grade.questionId },
                    )
                }
            }.onFailure { throwable ->
                _state.update {
                    it.copy(mockBuilding = false, mockError = "计分失败：${throwable.uiText()}")
                }
            }
        }
    }

    fun closeMockPaper() {
        _state.update {
            it.copy(
                mockActivePaper = null,
                mockQuestions = emptyList(),
                mockUserAnswers = emptyMap(),
                mockGrades = emptyMap(),
                mockAttempt = null,
                mockFinished = false,
                mockLoading = false,
                mockError = null,
            )
        }
    }

    // ---------------------------------------------------------------------
    // 数据装载
    // ---------------------------------------------------------------------

    private suspend fun buildPaperEntries(): List<PaperListEntry> {
        val papers = repository.papers()
        val tagsByCourse = HashMap<String, List<KnowledgeTag>>()
        return papers.map { paper ->
            val questions = repository.questionsForPaper(paper.id)
            val tags = tagsByCourse[paper.courseName]
                ?: repository.tags(paper.courseName).also { tagsByCourse[paper.courseName] = it }
            val tagIds = tags.mapTo(HashSet()) { it.id }
            val coveredTagIds = LinkedHashSet<String>()
            if (tagIds.isNotEmpty()) {
                for (question in questions) {
                    for (link in repository.questionTags(question.id)) {
                        if (link.tagId in tagIds) coveredTagIds += link.tagId
                    }
                }
            }
            PaperListEntry(
                paper = paper,
                questionCount = questions.size,
                coveredTagCount = coveredTagIds.size,
                totalTagCount = tagIds.size,
                totalScore = questions.sumOf { it.score },
            )
        }
    }

    private suspend fun loadPaperDetail(paperId: String): PaperDetailSnapshot {
        val paper = repository.paper(paperId)
            ?: error("试卷不存在或已被删除")
        val questions = repository.questionsForPaper(paperId)
        val tagNamesById = repository.tags(paper.courseName).associate { it.id to it.name }
        val tagNamesByQuestion = LinkedHashMap<String, List<String>>()
        for (question in questions) {
            val names = repository.questionTags(question.id)
                .mapNotNull { link -> tagNamesById[link.tagId] }
                .distinct()
            if (names.isNotEmpty()) tagNamesByQuestion[question.id] = names
        }
        return PaperDetailSnapshot(
            paper = paper,
            questions = questions,
            tagNames = tagNamesByQuestion,
        )
    }

    private suspend fun loadCoverage(paperId: String): CoverageSnapshot {
        val paper = repository.paper(paperId)
            ?: error("试卷不存在或已被删除")
        val questions = repository.questionsForPaper(paperId)
        val tags = repository.tags(paper.courseName)
        val questionTags = ArrayList<QuestionTag>()
        for (question in questions) {
            questionTags += repository.questionTags(question.id)
        }
        val cardLinks = ArrayList<TagCardLink>()
        for (tag in tags) {
            cardLinks += repository.tagCardLinks(tag.id)
        }
        val report = coverageAnalyzer.analyze(
            papers = listOf(paper),
            questions = questions,
            tags = tags,
            questionTags = questionTags,
            cardLinks = cardLinks,
            courseName = paper.courseName,
        )
        return CoverageSnapshot(paper = paper, report = report)
    }

    private suspend fun buildMockPaper(paper: Paper): MockPaper {
        val questions = repository.questionsForPaper(paper.id)
        if (questions.isEmpty()) error("这套卷还没有题目，无法组卷")
        val questionTags = ArrayList<QuestionTag>()
        for (question in questions) {
            questionTags += repository.questionTags(question.id)
        }
        val result = mockPaperBuilder.build(
            request = MockPaperRequest(
                title = "${paper.courseName} 模拟卷",
                courseName = paper.courseName,
                questionCount = minOf(20, questions.size),
                durationMinutes = 90,
                seed = MockPaperBuilder.DEFAULT_SEED,
            ),
            papers = listOf(paper),
            questions = questions,
            questionTags = questionTags,
        )
        if (result.questions.isEmpty()) {
            val detail = result.warnings.joinToString("；")
                .ifBlank { "题目可能缺少答案或全部为重复题" }
            error("没有可用于组卷的题目：$detail")
        }
        repository.upsertMockPaper(result.mockPaper)
        return result.mockPaper
    }

    private suspend fun buildMockFromPapers(
        papers: List<Paper>,
        courseName: String?,
        questionCount: Int,
        durationMinutes: Int,
        shuffle: Boolean,
    ): MockPaper {
        val scopedPapers = if (courseName.isNullOrBlank()) {
            papers
        } else {
            papers.filter { it.courseName == courseName }
        }
        if (scopedPapers.isEmpty()) error("这个课程下还没有可组卷的真题")

        val questions = ArrayList<PaperQuestion>()
        val questionTags = ArrayList<QuestionTag>()
        for (paper in scopedPapers) {
            val paperQuestions = repository.questionsForPaper(paper.id)
            questions += paperQuestions
            for (question in paperQuestions) {
                questionTags += repository.questionTags(question.id)
            }
        }
        if (questions.isEmpty()) error("所选试卷还没有题目，无法组卷")

        // 一个考点在多套卷里反复出现，说明它更值得被抽中；频次作为弱权重叠加。
        val tagWeights = questionTags
            .groupingBy { it.tagId }
            .eachCount()
            .mapValues { (_, count) -> 1.0 + (count - 1).coerceAtMost(4) * 0.25 }
        val tags = repository.tags(courseName?.takeIf { it.isNotBlank() })
        val title = if (courseName.isNullOrBlank()) "综合模拟卷" else "${courseName} 模拟卷"
        val result = mockPaperBuilder.build(
            request = MockPaperRequest(
                title = title,
                courseName = courseName?.takeIf { it.isNotBlank() } ?: "综合",
                questionCount = questionCount.coerceIn(1, questions.size),
                durationMinutes = durationMinutes.coerceAtLeast(1),
                tagWeights = tagWeights,
                seed = MockPaperBuilder.DEFAULT_SEED,
                includeAllCourses = courseName.isNullOrBlank(),
                shuffle = shuffle,
            ),
            papers = scopedPapers,
            questions = questions,
            questionTags = questionTags,
            tags = tags,
        )
        if (result.questions.isEmpty()) {
            val detail = result.warnings.joinToString("；")
                .ifBlank { "题目可能缺少答案或全部为重复题" }
            error("没有可用于组卷的题目：$detail")
        }
        repository.upsertMockPaper(result.mockPaper)
        return result.mockPaper
    }

    // ---------------------------------------------------------------------

    private data class SampleImportSummary(
        val job: ImportJob,
        val message: String,
        val error: String?,
    )

    private data class PaperDetailSnapshot(
        val paper: Paper,
        val questions: List<PaperQuestion>,
        val tagNames: Map<String, List<String>>,
    )

    private data class CoverageSnapshot(
        val paper: Paper,
        val report: CoverageReport,
    )

    private fun Throwable.uiText(): String =
        message?.takeIf { it.isNotBlank() } ?: "未知错误"

    private fun formatScore(value: Double): String {
        val rounded = (value * 10).roundToInt() / 10.0
        return if (rounded == rounded.toInt().toDouble()) {
            rounded.toInt().toString()
        } else {
            rounded.toString()
        }
    }
}

/**
 * 示例卷配套的本地考点大纲。
 *
 * 导入管线只做规则匹配，不内置大纲；这里按 2024 数据结构示例卷的章节和
 * 常见同义词建 24 个考点，让覆盖分析开箱即有内容（含少量示例卷未覆盖的
 * 考点，便于展示薄弱项）。后续接入正式大纲时，只需把真实 [KnowledgeTag]
 * 传给 PaperImporter，本对象可整体移除。
 */
internal object PaperSampleSyllabus {

    const val ASSET_PATH: String = "paper_md_01.md"
    const val FILE_NAME: String = "paper_md_01.md"
    const val COURSE_NAME: String = "数据结构"

    fun tags(now: Long = System.currentTimeMillis()): List<KnowledgeTag> = listOf(
        tag("tag_ds_linear_list", "第一章 线性表", "线性表", listOf("顺序表", "链表", "顺序存储", "链式存储"), now),
        tag("tag_ds_seq_list", "第一章 线性表", "顺序表", listOf("顺序存储", "数组", "随机访问"), now),
        tag("tag_ds_linked_list", "第一章 线性表", "链表", listOf("链式存储", "单链表", "指针"), now),
        tag("tag_ds_stack", "第二章 栈与队列", "栈", listOf("顺序栈", "栈顶", "入栈", "出栈", "后进先出"), now),
        tag("tag_ds_queue", "第二章 栈与队列", "队列", listOf("队头", "队尾", "先进先出", "循环队列"), now),
        tag("tag_ds_circular_queue", "第二章 栈与队列", "循环队列", listOf("队满", "队空", "模运算"), now),
        tag(
            "tag_ds_binary_tree",
            "第三章 树与二叉树",
            "二叉树",
            listOf("叶子结点", "中序遍历", "前序遍历", "后序遍历"),
            now,
        ),
        tag(
            "tag_ds_tree_traversal",
            "第三章 树与二叉树",
            "二叉树遍历",
            listOf("中序遍历", "前序遍历", "后序遍历", "层序遍历", "遍历顺序"),
            now,
        ),
        tag("tag_ds_complete_tree", "第三章 树与二叉树", "完全二叉树", listOf("满二叉树", "结点总数", "树的高度"), now),
        tag("tag_ds_bst", "第三章 树与二叉树", "二叉排序树", listOf("二叉搜索树", "平衡二叉树", "AVL"), now),
        tag("tag_ds_graph", "第四章 图", "图", listOf("顶点", "有向图", "无向图", "完全图"), now),
        tag("tag_ds_graph_storage", "第四章 图", "图的存储", listOf("邻接矩阵", "邻接表", "十字链表"), now),
        tag("tag_ds_shortest_path", "第四章 图", "最短路径", listOf("Dijkstra", "源点", "松弛", "路径长度"), now),
        tag("tag_ds_topological", "第四章 图", "拓扑排序", listOf("AOV", "AOE", "入度", "关键路径"), now),
        tag("tag_ds_search", "第五章 查找", "查找", listOf("折半查找", "二分查找", "有序表", "关键字"), now),
        tag("tag_ds_btree", "第五章 查找", "B 树", listOf("B+ 树", "B-树", "多路平衡查找树"), now),
        tag(
            "tag_ds_hash",
            "第五章 查找",
            "散列表",
            listOf("散列", "哈希", "冲突", "开放定址法", "链地址法", "装填因子"),
            now,
        ),
        tag(
            "tag_ds_sort",
            "第六章 排序",
            "排序",
            listOf("快速排序", "冒泡排序", "归并排序", "插入排序", "排序算法"),
            now,
        ),
        tag("tag_ds_sort_stability", "第六章 排序", "排序稳定性", listOf("稳定", "不稳定", "稳定性"), now),
        tag("tag_ds_heap", "第六章 排序", "堆", listOf("大根堆", "小根堆", "优先队列", "堆排序"), now),
        tag("tag_ds_complexity", "第六章 排序", "时间复杂度", listOf("平均情况", "O(n log n)", "O(n^2)"), now),
        tag("tag_ds_recursion", "第七章 算法设计与分析", "递归", listOf("递归出口", "递归终止条件", "栈溢出", "迭代", "阶乘"), now),
        tag(
            "tag_ds_dp",
            "第七章 算法设计与分析",
            "动态规划",
            listOf("最优子结构", "重叠子问题", "状态转移方程", "0-1 背包", "背包问题"),
            now,
        ),
        tag("tag_ds_divide_conquer", "第七章 算法设计与分析", "分治法", listOf("分治", "子问题", "独立子问题"), now),
    )

    private fun tag(
        id: String,
        chapter: String,
        name: String,
        aliases: List<String>,
        now: Long,
    ): KnowledgeTag = KnowledgeTag(
        id = id,
        courseName = COURSE_NAME,
        chapter = chapter,
        name = name,
        aliases = aliases,
        weight = 1.0,
        createdAt = now,
    )
}
