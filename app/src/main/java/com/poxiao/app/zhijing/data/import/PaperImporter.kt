package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.domain.paper.AnswerRecoveryGateway
import com.poxiao.app.zhijing.domain.paper.AnswerRecoveryRequest
import com.poxiao.app.zhijing.domain.paper.GradingMode
import com.poxiao.app.zhijing.domain.paper.ImportJob
import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import com.poxiao.app.zhijing.domain.paper.PAPER_PARSER_VERSION
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.poxiao.app.zhijing.domain.paper.QuestionTag
import com.poxiao.app.zhijing.domain.paper.ReviewQueuePolicy
import com.poxiao.app.zhijing.domain.paper.RecoveredAnswer
import com.poxiao.app.zhijing.domain.paper.ReviewStatus
import com.poxiao.app.zhijing.domain.paper.RuleBasedAnswerRecoveryGateway
import com.poxiao.app.zhijing.domain.paper.SourceType
import java.util.Locale

/**
 * 真题导入管线（D2 全量）。
 *
 * 文本 → 元信息/切分/答案绑定 → **规则答案恢复** → 质量闸门 → 去重 → **自动考点归纳** → Paper + ImportJob。
 *
 * 设计约束：
 * - Markdown/TXT/PDF 文本层/DOCX/OCR 全部走本地规则，不联网；
 * - 结果确定性：同一份文本 + 同一 now 产生同一组 id 与同一份报告；
 * - 恢复的答案永远 `verified=false` 且 `reviewStatus=NEEDS_REVIEW`，不允许静默通过；
 * - 导入不直接写库，由 [com.poxiao.app.zhijing.domain.paper.PaperRepository]
 *   或 [PaperImportService] 的存储端口持久化。
 */

data class ImportRequest(
    val text: String,
    val fileName: String,
    val assetPath: String = "",
    val sourceType: SourceType? = null,
    val license: String = "",
    val sourceUrl: String = "",
    val syllabus: List<KnowledgeTag> = emptyList(),
    val now: Long = System.currentTimeMillis(),
    /** 原文件字节 SHA-256；为空时回退为文本哈希。 */
    val sourceFileHash: String = "",
    /** 来源类型标签：markdown/text/pdf/docx/image。 */
    val sourceKind: String = "markdown",
    /** 是否使用了 OCR（写入导入作业消息与告警）。 */
    val usedOcr: Boolean = false,
    /** 来源读取阶段的告警（编码、页数、OCR 等）。 */
    val sourceWarnings: List<String> = emptyList(),
    /** 大纲存在但无命中时，是否用自动归纳兜底。 */
    val autoTagFallback: Boolean = true,
    /**
     * 无大纲/大纲未命中时是否自动归纳考点。
     *
     * 默认 false：保持旧调用方（UI 直接 saveImport）只拿到大纲标签，避免
     * questionTags 引用未持久化的自动标签而触发外键错误。
     * 完整导入请使用 [PaperImportService]，它会打开该开关并先落标签。
     */
    val autoTag: Boolean = false,
)

data class ImportResult(
    val paper: Paper,
    val questions: List<PaperQuestion>,
    val rejectedQuestions: List<PaperQuestion>,
    val questionTags: List<QuestionTag>,
    val tagMatches: Map<String, List<TagMatch>>,
    val duplicateOf: Map<String, String>,
    val qualityReports: List<QualityReport>,
    val importJob: ImportJob,
    val warnings: List<String>,
    /** 本次导入使用的全部考点（大纲 + 自动派生），供持久化。 */
    val tags: List<KnowledgeTag> = emptyList(),
    /** 待人工审核队列；REJECTED 与 duplicate 永不进入。 */
    val reviewQueue: List<PaperQuestion> = emptyList(),
    /** 识别出的内容标题（章/节）。 */
    val headings: List<PaperHeading> = emptyList(),
    /** 被规则恢复答案的题目 → 置信度。 */
    val recoveredAnswers: Map<String, Double> = emptyMap(),
) {
    val queuedQuestionCount: Int
        get() = reviewQueue.size
}

class PaperImporter(
    private val parser: MarkdownPaperParser = MarkdownPaperParser(),
    private val binder: AnswerBinder = AnswerBinder(),
    private val tagger: PaperTagger = PaperTagger(),
    private val deduplicator: PaperDeduplicator = PaperDeduplicator(),
    private val qualityGate: PaperQualityGate = PaperQualityGate(),
    private val recoveryGateway: AnswerRecoveryGateway = RuleBasedAnswerRecoveryGateway(),
    private val autoTagger: AutoTagDeriver = AutoTagDeriver(tagger),
) {

    fun importMarkdown(request: ImportRequest): ImportResult {
        val normalized = PaperMarkup.normalizeText(request.text)
        val textHash = Sha256.hex(normalized)
        val parsed = parser.parse(normalized, fallbackTitle = titleFromFileName(request.fileName))
        val paperId = "paper_${textHash.take(16)}"

        val bound = binder.bind(
            paperId = paperId,
            courseName = parsed.meta.courseName,
            blocks = parsed.blocks,
            entries = parsed.answers,
            now = request.now,
        )
        val recovery = recoverAnswers(bound.questions, parsed.meta.courseName)
        val gate = qualityGate.evaluateAll(recovery.questions)
        val dedup = deduplicator.analyze(gate.kept)
        val questions = gate.kept.map { question ->
            val originalId = dedup.duplicateOf[question.id] ?: return@map question
            question.copy(
                duplicateOf = originalId,
                reviewStatus = ReviewStatus.NEEDS_REVIEW,
                verified = false,
                parseWarnings = (question.parseWarnings + "duplicate").distinct(),
            )
        }

        val tagging = resolveTagging(
            request = request,
            questions = questions,
            courseName = parsed.meta.courseName,
            headings = parsed.headings,
        )
        val questionTags = tagging.matches.flatMap { (questionId, matches) ->
            matches.map { match ->
                QuestionTag(
                    questionId = questionId,
                    tagId = match.tagId,
                    confidence = match.confidence,
                    source = match.source,
                )
            }
        }

        val warnings = buildList {
            addAll(request.sourceWarnings)
            addAll(parsed.warnings)
            addAll(bound.warnings)
            addAll(recovery.warnings)
            addAll(tagging.warnings)
            if (request.usedOcr) add("ocr_used")
            if (gate.rejected.isNotEmpty()) add("rejected_questions:${gate.rejected.size}")
            if (dedup.duplicateOf.isNotEmpty()) add("duplicate_questions:${dedup.duplicateOf.size}")
            if (questions.isEmpty()) add("no_questions")
        }.distinct()

        val parseStatus = when {
            questions.isEmpty() -> ParseStatus.FAILED
            gate.rejected.isNotEmpty() || warnings.any { it.startsWith("rejected_questions") } -> ParseStatus.PARTIAL
            else -> ParseStatus.PARSED
        }

        val paper = Paper(
            id = paperId,
            title = parsed.meta.title,
            courseName = parsed.meta.courseName,
            year = parsed.meta.year,
            examType = parsed.meta.examType,
            sourceType = request.sourceType ?: parsed.meta.sourceType,
            license = request.license.ifBlank { parsed.meta.license },
            sourceUrl = request.sourceUrl.ifBlank { parsed.meta.sourceUrl },
            fileHash = textHash,
            parseStatus = parseStatus,
            parseError = warnings.takeIf { it.isNotEmpty() }?.joinToString("; "),
            parserVersion = PAPER_PARSER_VERSION,
            assetPath = request.assetPath,
            createdAt = request.now,
            updatedAt = request.now,
        )

        val importJob = ImportJob(
            id = "job_${textHash.take(12)}_${request.now}",
            fileName = request.fileName.ifBlank { "imported.md" },
            sourcePath = request.assetPath,
            fileHash = request.sourceFileHash.ifBlank { textHash },
            parserVersion = PAPER_PARSER_VERSION,
            status = parseStatus,
            paperId = paperId,
            questionCount = questions.size,
            message = buildString {
                append(request.sourceKind)
                if (request.usedOcr) append("|ocr")
                if (warnings.isNotEmpty()) append("|").append(warnings.joinToString("; "))
            },
            createdAt = request.now,
            finishedAt = request.now,
        )

        return ImportResult(
            paper = paper,
            questions = questions,
            rejectedQuestions = gate.rejected,
            questionTags = questionTags,
            tagMatches = tagging.matches,
            duplicateOf = dedup.duplicateOf,
            qualityReports = gate.reports,
            importJob = importJob,
            warnings = warnings,
            tags = tagging.tags,
            reviewQueue = ReviewQueuePolicy.pending(questions),
            headings = parsed.headings,
            recoveredAnswers = recovery.confidences,
        )
    }

    /**
     * 统一来源入口：把 [PaperSourceReader] 的输出交给主流程。
     * 文本中的分页标记、`##` 标题由解析器继续处理。
     */
    fun importSource(
        document: PaperSourceDocument,
        request: ImportRequest,
    ): ImportResult = importMarkdown(
        request.copy(
            text = document.text,
            fileName = request.fileName.ifBlank { document.fileName },
            assetPath = request.assetPath.ifBlank { document.fileName },
            sourceFileHash = document.sha256,
            sourceKind = document.kind.name.lowercase(),
            usedOcr = document.usedOcr,
            sourceWarnings = (request.sourceWarnings + document.warnings).distinct(),
        ),
    )

    /**
     * PDF 文本层入口（保留旧签名）。
     * 失败（加密/损坏/扫描件/超限）返回 null，调用方应改用 [PaperSourceReader] 获取明确错误码。
     */
    fun importPdf(
        bytes: ByteArray,
        extractor: PdfTextLayerExtractor,
        request: ImportRequest,
    ): ImportResult? {
        val extracted = extractor.extract(bytes)
        if (extracted.status != ParseStatus.PARSED || extracted.pages.isEmpty()) return null
        return importMarkdown(
            request.copy(
                text = extracted.toMarkdown(),
                sourceFileHash = Sha256.hex(bytes),
                sourceKind = "pdf",
            ),
        )
    }

    // ---------------------------------------------------------------------
    // 答案恢复
    // ---------------------------------------------------------------------

    private data class RecoveryOutcome(
        val questions: List<PaperQuestion>,
        val confidences: Map<String, Double>,
        val warnings: List<String>,
    )

    private fun recoverAnswers(
        questions: List<PaperQuestion>,
        courseName: String,
    ): RecoveryOutcome {
        val confidences = LinkedHashMap<String, Double>()
        val warnings = mutableListOf<String>()
        var recovered = 0
        val updated = questions.map { question ->
            if (question.hasUsableAnswer || !question.type.isObjective) return@map question
            val result = recoveryGateway.recover(
                AnswerRecoveryRequest(question = question, courseName = courseName),
            )
            val applied = result.applied
            if (applied == null) {
                if (result.primary != null) {
                    warnings += "answer_low_confidence:${question.id}"
                    return@map question.copy(
                        reviewStatus = ReviewStatus.NEEDS_REVIEW,
                        verified = false,
                        parseWarnings = (question.parseWarnings + "answer_low_confidence").distinct(),
                    )
                }
                return@map question
            }
            recovered++
            confidences[question.id] = applied.confidence
            warnings += "answer_recovered:${question.id}:${applied.method.name.lowercase()}"
            applyRecoveredAnswer(question, applied)
        }
        if (recovered > 0) warnings += "recovered_answers:$recovered"
        return RecoveryOutcome(updated, confidences, warnings.distinct())
    }

    private fun applyRecoveredAnswer(
        question: PaperQuestion,
        recovered: RecoveredAnswer,
    ): PaperQuestion {
        var type = question.type
        if (type == PaperQuestionType.CHOICE &&
            recovered.answer.length > 1 &&
            recovered.answer.all { it in 'A'..'H' }
        ) {
            type = PaperQuestionType.MULTI_CHOICE
        }
        val accepted = when (type) {
            PaperQuestionType.CHOICE, PaperQuestionType.MULTI_CHOICE -> buildList {
                add(recovered.answer)
                for (letter in recovered.answer) {
                    question.options.getOrNull(letter - 'A')?.let { add(PaperMarkup.cleanOptionText(it)) }
                }
            }.filter { it.isNotBlank() }.distinct()

            else -> recovered.acceptedAnswers.ifEmpty { listOf(recovered.answer) }
                .filter { it.isNotBlank() }
                .distinct()
        }
        val warnings = buildList {
            addAll(question.parseWarnings)
            add("answer_recovered:${recovered.method.name.lowercase()}")
            add("answer_confidence=${formatConfidence(recovered.confidence)}")
            if (recovered.arithmeticVerified) add("answer_arithmetic_verified")
            if (recovered.rationale.isNotBlank()) {
                add("answer_recovery_note:${recovered.rationale.take(80)}")
            }
        }.distinct()
        return question.copy(
            type = type,
            answer = recovered.answer,
            acceptedAnswers = accepted,
            answerConfidence = recovered.confidence,
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            verified = false,
            gradingMode = if (type.requiresManualGrading) GradingMode.MANUAL else GradingMode.AUTO,
            parseWarnings = warnings,
        )
    }

    // ---------------------------------------------------------------------
    // 考点标注
    // ---------------------------------------------------------------------

    private data class TaggingOutcome(
        val tags: List<KnowledgeTag>,
        val matches: Map<String, List<TagMatch>>,
        val warnings: List<String>,
    )

    private fun resolveTagging(
        request: ImportRequest,
        questions: List<PaperQuestion>,
        courseName: String,
        headings: List<PaperHeading>,
    ): TaggingOutcome {
        val syllabusMatches = tagger.tag(questions, courseName, request.syllabus)
        val shouldAutoTag = request.autoTag &&
            (request.syllabus.isEmpty() ||
                (syllabusMatches.isEmpty() && request.autoTagFallback))
        if (!shouldAutoTag) {
            return TaggingOutcome(
                tags = request.syllabus,
                matches = syllabusMatches,
                warnings = if (syllabusMatches.isEmpty()) listOf("no_tag_matches") else emptyList(),
            )
        }
        val auto = autoTagger.derive(
            questions = questions,
            courseName = courseName,
            headings = headings,
            syllabus = request.syllabus,
            now = request.now,
        )
        // 大纲未被命中时自动兜底：保留原大纲标签，再叠加派生标签，避免持久化丢数据。
        val mergedTags = (request.syllabus + auto.tags)
            .distinctBy { it.id }
            .sortedWith(compareBy<KnowledgeTag> { it.chapter }.thenBy { it.name })
        return TaggingOutcome(
            tags = mergedTags,
            matches = auto.matches,
            warnings = auto.warnings + if (request.syllabus.isNotEmpty()) listOf("auto_tag_fallback") else emptyList(),
        )
    }

    // ---------------------------------------------------------------------
    // 工具
    // ---------------------------------------------------------------------

    private fun titleFromFileName(fileName: String): String {
        val trimmed = fileName.trim()
        if (trimmed.isBlank()) return MarkdownPaperParser.DEFAULT_TITLE
        return trimmed
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .removeSuffix(".md")
            .removeSuffix(".markdown")
            .removeSuffix(".txt")
            .removeSuffix(".pdf")
            .removeSuffix(".docx")
            .removeSuffix(".png")
            .removeSuffix(".jpg")
            .removeSuffix(".jpeg")
            .removeSuffix(".webp")
            .ifBlank { MarkdownPaperParser.DEFAULT_TITLE }
    }

    private fun formatConfidence(value: Double): String =
        String.format(Locale.US, "%.2f", value)
}
