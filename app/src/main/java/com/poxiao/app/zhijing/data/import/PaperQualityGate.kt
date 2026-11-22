package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.domain.paper.GradingMode
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.ReviewStatus
import java.util.Locale

/**
 * 质量闸门。
 *
 * 硬拒绝（REJECT）：
 * - 敏感词：小抄 / 答案售卖 / 代写 / 代考 / 包过 等（学术诚信与合规红线）；
 * - 客观题干可见字符 < 10；
 * - 选择题/多选题选项数 < 2。
 *
 * 转人工（REVIEW）：
 * - 客观题答案缺失（保留题目，标 NEEDS_REVIEW，可手录答案）；
 * - 规则恢复的答案（answer_recovered / answer_confidence）**永远**需要人工确认；
 * - 主观题（计算/证明/简答）一律需要人工确认参考答案；
 * - 主观题 gradingMode 必须是 MANUAL，否则自动纠正；
 * - 已被去重标记 duplicateOf 的题。
 *
 * 只告警不阻断（ACCEPT 但降级）：
 * - 分值缺失：允许入库，难度降为 2，仍可组卷（按默认分值）。
 *
 * 通过（ACCEPT）的题才允许 `verified = true` 进入自动组卷池。
 */

enum class GateAction { ACCEPT, REVIEW, REJECT }

enum class QualitySeverity { WARN, ERROR }

data class QualityIssue(
    val code: String,
    val message: String,
    val severity: QualitySeverity = QualitySeverity.WARN,
)

data class QualityReport(
    val questionId: String,
    val action: GateAction,
    val issues: List<QualityIssue>,
    val sanitized: PaperQuestion,
)

data class QualityGateResult(
    val accepted: List<PaperQuestion>,
    val needsReview: List<PaperQuestion>,
    val rejected: List<PaperQuestion>,
    val reports: List<QualityReport>,
) {
    /** 保留在题库里的题（通过 + 待人工）。 */
    val kept: List<PaperQuestion>
        get() = accepted + needsReview
}

class PaperQualityGate(
    private val sensitiveWords: Set<String> = DEFAULT_SENSITIVE_WORDS,
    private val minStemLength: Int = 10,
) {

    fun evaluate(question: PaperQuestion): QualityReport {
        val issues = mutableListOf<QualityIssue>()
        var sanitized = question

        val text = buildString {
            append(question.stem).append(' ')
            if (question.options.isNotEmpty()) append(question.options.joinToString(" ")).append(' ')
            append(question.answer).append(' ')
            append(question.explanation)
        }.lowercase()
        val hitWords = sensitiveWords.filter { text.contains(it.lowercase()) }
        if (hitWords.isNotEmpty()) {
            issues += QualityIssue(
                code = "sensitive_word",
                message = "命中敏感词：${hitWords.joinToString("、")}",
                severity = QualitySeverity.ERROR,
            )
        }

        if (PaperMarkup.visibleLength(question.stem) < minStemLength) {
            val code = if (question.stem.isBlank()) "stem_missing" else "stem_too_short"
            issues += QualityIssue(
                code = code,
                message = if (question.stem.isBlank()) {
                    "题干为空"
                } else {
                    "题干可见字符少于 $minStemLength"
                },
                severity = QualitySeverity.ERROR,
            )
        }

        if ((question.type == PaperQuestionType.CHOICE || question.type == PaperQuestionType.MULTI_CHOICE) &&
            question.options.size < 2
        ) {
            issues += QualityIssue(
                code = "options_less_than_two",
                message = "选择题选项数少于 2",
                severity = QualitySeverity.ERROR,
            )
        }

        if (question.score <= 0.0) {
            issues += QualityIssue(
                code = "score_missing",
                message = "分值缺失，难度降级为 2",
                severity = QualitySeverity.WARN,
            )
            sanitized = sanitized.copy(difficulty = minOf(sanitized.difficulty, 2))
        }

        if (question.isRecoveredAnswer) {
            val recoveredCode = if (question.hasUsableAnswer) {
                "answer_recovered"
            } else {
                "answer_recovery_low_confidence"
            }
            val confidence = question.answerConfidence
                ?: RECOVERY_CONFIDENCE.find(
                    question.parseWarnings.firstOrNull { it.startsWith("answer_confidence=") }.orEmpty(),
                )?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            issues += QualityIssue(
                code = recoveredCode,
                message = if (confidence == null) {
                    "答案由规则恢复，需人工确认"
                } else {
                    "答案由规则恢复（置信度 ${String.format(Locale.US, "%.2f", confidence)}），需人工确认"
                },
                severity = QualitySeverity.WARN,
            )
            if (confidence != null && confidence < 0.75) {
                issues += QualityIssue(
                    code = "answer_confidence_low",
                    message = "恢复答案置信度偏低",
                    severity = QualitySeverity.WARN,
                )
            }
            sanitized = sanitized.copy(verified = false)
        }

        if (!question.hasUsableAnswer) {
            issues += QualityIssue(
                code = "answer_missing",
                message = "答案缺失，需人工补录",
                severity = QualitySeverity.WARN,
            )
        }

        if (question.type.requiresManualGrading && question.gradingMode != GradingMode.MANUAL) {
            issues += QualityIssue(
                code = "grading_mode_corrected",
                message = "主观题判分方式纠正为 MANUAL",
                severity = QualitySeverity.WARN,
            )
            sanitized = sanitized.copy(gradingMode = GradingMode.MANUAL)
        }

        if (question.type.requiresManualGrading) {
            issues += QualityIssue(
                code = "subjective_requires_review",
                message = "主观题需要人工确认参考答案",
                severity = QualitySeverity.WARN,
            )
        }

        if (question.blankCount < 1) {
            issues += QualityIssue(
                code = "blank_count_normalized",
                message = "空格数纠正为 1",
                severity = QualitySeverity.WARN,
            )
            sanitized = sanitized.copy(blankCount = 1)
        }

        if (question.duplicateOf != null) {
            issues += QualityIssue(
                code = "duplicate",
                message = "与 ${question.duplicateOf} 重复",
                severity = QualitySeverity.WARN,
            )
        }

        val hasError = issues.any { it.severity == QualitySeverity.ERROR }
        val needsReview = issues.any {
            it.code in REVIEW_CODES
        }
        val action = when {
            hasError -> GateAction.REJECT
            needsReview -> GateAction.REVIEW
            else -> GateAction.ACCEPT
        }

        val reviewStatus = when (action) {
            GateAction.ACCEPT -> when (sanitized.reviewStatus) {
                ReviewStatus.APPROVED -> ReviewStatus.APPROVED
                else -> ReviewStatus.AUTO_VERIFIED
            }
            GateAction.REVIEW -> ReviewStatus.NEEDS_REVIEW
            GateAction.REJECT -> ReviewStatus.REJECTED
        }
        val gateWarnings = issues.map { "gate_${it.code}" }
        sanitized = sanitized.copy(
            reviewStatus = reviewStatus,
            verified = action == GateAction.ACCEPT,
            parseWarnings = (sanitized.parseWarnings + gateWarnings).distinct(),
        )
        return QualityReport(
            questionId = question.id,
            action = action,
            issues = issues,
            sanitized = sanitized,
        )
    }

    fun evaluateAll(questions: List<PaperQuestion>): QualityGateResult {
        val accepted = mutableListOf<PaperQuestion>()
        val needsReview = mutableListOf<PaperQuestion>()
        val rejected = mutableListOf<PaperQuestion>()
        val reports = mutableListOf<QualityReport>()
        for (question in questions) {
            val report = evaluate(question)
            reports += report
            when (report.action) {
                GateAction.ACCEPT -> accepted += report.sanitized
                GateAction.REVIEW -> needsReview += report.sanitized
                GateAction.REJECT -> rejected += report.sanitized
            }
        }
        return QualityGateResult(
            accepted = accepted,
            needsReview = needsReview,
            rejected = rejected,
            reports = reports,
        )
    }

    companion object {
        val DEFAULT_SENSITIVE_WORDS: Set<String> = setOf(
            "小抄",
            "答案售卖",
            "售卖答案",
            "出售答案",
            "代写",
            "代考",
            "枪手",
            "包过",
            "真题出售",
        )

        private val REVIEW_CODES = setOf(
            "answer_missing",
            "answer_recovered",
            "answer_recovery_low_confidence",
            "answer_confidence_low",
            "grading_mode_corrected",
            "subjective_requires_review",
            "blank_count_normalized",
            "duplicate",
        )

        private val RECOVERY_CONFIDENCE = Regex("answer_confidence=([0-9.]+)")
    }
}
