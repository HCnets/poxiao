package com.poxiao.app.zhijing.domain.paper

/**
 * 真题库领域模型（D2）。
 *
 * 设计原则：
 * - 纯 Kotlin，不依赖 Android / Room / Compose，可直接在 JVM 单测中运行；
 * - 不复用 [com.poxiao.app.zhijing.domain.model.QuestionType]，真题题型更宽（计算/证明/简答）；
 * - 所有 id 都是稳定 String，时间统一 epoch millis；
 * - 枚举全部可安全持久化为 name，读回时由仓储层做容错回退。
 */

/** 真题卷的解析器版本。解析规则变更时递增，便于回溯与重跑。 */
const val PAPER_PARSER_VERSION: String = "paper-md-v1"

/** 真题题型。与笔记闯关的 [com.poxiao.app.zhijing.domain.model.QuestionType] 刻意分离。 */
enum class PaperQuestionType {
    CHOICE,
    MULTI_CHOICE,
    FILL,
    CALC,
    PROOF,
    SHORT,
    TRUE_FALSE,
    ;

    /** 客观题：可以自动判分。 */
    val isObjective: Boolean
        get() = when (this) {
            CHOICE, MULTI_CHOICE, FILL, TRUE_FALSE -> true
            CALC, PROOF, SHORT -> false
        }

    /** 主观题：必须人工判分。 */
    val requiresManualGrading: Boolean
        get() = !isObjective
}

/** 审核状态。AUTO_VERIFIED 只表示机器规则通过，不等于人工审核。 */
enum class ReviewStatus {
    AUTO_VERIFIED,
    NEEDS_REVIEW,
    APPROVED,
    REJECTED,
}

/** 试卷解析状态。 */
enum class ParseStatus {
    PENDING,
    PARSED,
    PARTIAL,
    FAILED,
    UNSUPPORTED,
}

/** 判分方式。 */
enum class GradingMode {
    AUTO,
    MANUAL,
}

/**
 * 真题来源白名单：公开 / 教师授权 / 自建仿真。
 * 与 [com.poxiao.app.zhijing.domain.model.SourceType] 同义但属于独立 bounded context，
 * 避免真题库被迫依赖学习引擎模型。
 */
enum class SourceType {
    PUBLIC,
    AUTHORIZED,
    SELF_BUILT,
}

/** 考试类型。 */
enum class ExamType {
    QUIZ,
    MIDTERM,
    FINAL,
    OTHER,
}

/** PDF 坐标框（左上右下），当前仅用于 PDF 文本层 spike。 */
data class BBox(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
) {
    init {
        require(right >= left) { "bbox right must be >= left" }
        require(bottom >= top) { "bbox bottom must be >= top" }
    }
}

/**
 * 一套真题。
 *
 * [fileHash] 是归一化后文本的 SHA-256，用作导入幂等键；
 * [parseStatus]/[parseError] 记录解析结果，便于"部分导入 + 人工修正"。
 */
data class Paper(
    val id: String,
    val title: String,
    val courseName: String,
    val year: Int? = null,
    val examType: ExamType = ExamType.OTHER,
    val sourceType: SourceType = SourceType.SELF_BUILT,
    val license: String = "",
    val sourceUrl: String = "",
    val fileHash: String? = null,
    val parseStatus: ParseStatus = ParseStatus.PENDING,
    val parseError: String? = null,
    val parserVersion: String = PAPER_PARSER_VERSION,
    val assetPath: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
) {
    init {
        require(id.isNotBlank()) { "paper id must not be blank" }
        require(title.isNotBlank()) { "paper title must not be blank" }
        require(courseName.isNotBlank()) { "courseName must not be blank" }
        require(year == null || year in 1980..2100) { "paper year out of range" }
        require(parserVersion.isNotBlank()) { "parserVersion must not be blank" }
    }
}

/**
 * 一道真题。
 *
 * - [number] 是卷内全局序号（1..N），用作唯一索引，跨题型也不会重复；
 * - [originalNumber] 保留原卷题号（每个题型段落通常从 1 开始）；
 * - [acceptedAnswers] 是"可接受答案"集合，用于客观题自动判分；
 * - [blankCount] 仅对填空题有意义，多空答案按顺序存在 acceptedAnswers 里；
 * - [cardId] 关联主库/知径知识卡，用于掌握度回灌；
 * - [duplicateOf] 指向首次出现的题目 id；
 * - [answerConfidence] 仅当答案由规则恢复时非空（ID 列不变，溯源同时写入 parseWarnings）；
 * - [headingPath] 题干所属的章/节标题路径，用于自动考点标注（不持久化）。
 */
data class PaperQuestion(
    val id: String,
    val paperId: String,
    val number: Int,
    val type: PaperQuestionType,
    val stem: String,
    val options: List<String> = emptyList(),
    val answer: String = "",
    val acceptedAnswers: List<String> = emptyList(),
    val blankCount: Int = 1,
    val explanation: String = "",
    val score: Double = 0.0,
    val section: String = "",
    val originalNumber: Int = number,
    val reviewStatus: ReviewStatus = ReviewStatus.NEEDS_REVIEW,
    val gradingMode: GradingMode = if (type.requiresManualGrading) GradingMode.MANUAL else GradingMode.AUTO,
    val parseWarnings: List<String> = emptyList(),
    val cardId: String? = null,
    val page: Int? = null,
    val bbox: BBox? = null,
    val verified: Boolean = false,
    val duplicateOf: String? = null,
    val difficulty: Int = 3,
    val createdAt: Long = System.currentTimeMillis(),
    val answerConfidence: Double? = null,
    val headingPath: List<String> = emptyList(),
) {
    init {
        require(id.isNotBlank()) { "question id must not be blank" }
        require(paperId.isNotBlank()) { "paperId must not be blank" }
        require(number >= 1) { "question number must be >= 1" }
        require(score >= 0.0) { "score must be >= 0" }
        require(blankCount >= 1) { "blankCount must be >= 1" }
        require(difficulty in 1..5) { "difficulty must be 1..5" }
        require(answerConfidence == null || answerConfidence in 0.0..1.0) {
            "answerConfidence must be 0..1"
        }
    }

    /** 客观题缺少答案时无法自动判分。 */
    val hasUsableAnswer: Boolean
        get() = answer.isNotBlank() || acceptedAnswers.any { it.isNotBlank() }

    /** 答案是否由规则恢复（仍需人工确认）。 */
    val isRecoveredAnswer: Boolean
        get() = answerConfidence != null ||
            parseWarnings.any {
                it.startsWith("answer_recovered") ||
                    it.startsWith("answer_confidence") ||
                    it.startsWith("answer_low_confidence")
            }
}

/** 考点标签（知识树节点）。[aliases] 用于规则匹配的同义词。 */
data class KnowledgeTag(
    val id: String,
    val courseName: String,
    val chapter: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val weight: Double = 1.0,
    val syllabusRef: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    init {
        require(id.isNotBlank()) { "tag id must not be blank" }
        require(name.isNotBlank()) { "tag name must not be blank" }
        require(weight > 0.0) { "tag weight must be > 0" }
    }
}

/**
 * 考点 ↔ 知识卡 的加权关联。
 *
 * [mastery] 允许两种来源：
 * - 预先算好的掌握度快照；
 * - 为空时由 CoverageAnalyzer 通过 masteryByCard 注入。
 */
data class TagCardLink(
    val tagId: String,
    val cardId: String,
    val weight: Double = 1.0,
    val mastery: Double? = null,
) {
    init {
        require(tagId.isNotBlank()) { "tagId must not be blank" }
        require(cardId.isNotBlank()) { "cardId must not be blank" }
        require(weight > 0.0) { "link weight must be > 0" }
        require(mastery == null || mastery in 0.0..1.0) { "mastery must be 0..1" }
    }
}

/** 题目 ↔ 考点 标注。 */
data class QuestionTag(
    val questionId: String,
    val tagId: String,
    val confidence: Double = 1.0,
    val source: String = "rule",
) {
    init {
        require(questionId.isNotBlank()) { "questionId must not be blank" }
        require(tagId.isNotBlank()) { "tagId must not be blank" }
        require(confidence in 0.0..1.0) { "confidence must be 0..1" }
    }
}

/** 组卷结果：题目 id 有序保存，便于复原与重考同一套卷。 */
data class MockPaper(
    val id: String,
    val title: String,
    val courseName: String,
    val questionIds: List<String>,
    val totalScore: Double,
    val durationMinutes: Int = 120,
    val seed: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
) {
    init {
        require(id.isNotBlank()) { "mock paper id must not be blank" }
        require(title.isNotBlank()) { "mock paper title must not be blank" }
        require(courseName.isNotBlank()) { "mock paper courseName must not be blank" }
        require(totalScore >= 0.0) { "totalScore must be >= 0" }
        require(durationMinutes in 5..600) { "durationMinutes must be 5..600" }
    }
}

/** 一次模拟作答。主观题先记为 manualPending，待人工给分。 */
data class MockAttempt(
    val id: String,
    val mockPaperId: String,
    val startedAt: Long,
    val submittedAt: Long? = null,
    val objectiveScore: Double = 0.0,
    val totalScore: Double = 0.0,
    val manualPending: Int = 0,
) {
    init {
        require(id.isNotBlank()) { "attempt id must not be blank" }
        require(mockPaperId.isNotBlank()) { "mockPaperId must not be blank" }
        require(objectiveScore >= 0.0) { "objectiveScore must be >= 0" }
        require(totalScore >= 0.0) { "totalScore must be >= 0" }
        require(manualPending >= 0) { "manualPending must be >= 0" }
    }
}

/** 单题作答。[correct] 为 null 表示待人工判分。 */
data class MockAnswer(
    val id: String,
    val attemptId: String,
    val questionId: String,
    val userAnswer: String,
    val awardedScore: Double = 0.0,
    val correct: Boolean? = null,
    val gradingMode: GradingMode = GradingMode.AUTO,
    val answeredAt: Long = System.currentTimeMillis(),
) {
    init {
        require(id.isNotBlank()) { "mock answer id must not be blank" }
        require(attemptId.isNotBlank()) { "attemptId must not be blank" }
        require(questionId.isNotBlank()) { "questionId must not be blank" }
        require(awardedScore >= 0.0) { "awardedScore must be >= 0" }
    }
}

/** 导入作业，用于 UI 展示进度与失败原因。 */
data class ImportJob(
    val id: String,
    val fileName: String,
    val sourcePath: String = "",
    val fileHash: String = "",
    val parserVersion: String = PAPER_PARSER_VERSION,
    val status: ParseStatus = ParseStatus.PENDING,
    val paperId: String? = null,
    val questionCount: Int = 0,
    val message: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null,
) {
    init {
        require(id.isNotBlank()) { "import job id must not be blank" }
        require(fileName.isNotBlank()) { "fileName must not be blank" }
        require(questionCount >= 0) { "questionCount must be >= 0" }
    }
}
