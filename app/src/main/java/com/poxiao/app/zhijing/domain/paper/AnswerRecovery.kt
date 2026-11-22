package com.poxiao.app.zhijing.domain.paper

import java.util.Locale

/**
 * 答案恢复（D2）。
 *
 * 当试卷没有独立的"参考答案"区、或答案区缺项时，用确定性规则从题干/选项里恢复答案：
 * - `答案：C` / `【答案】C` / `正确答案：...`；
 * - 题干括号标记：`（ B ）`、`（√）`；
 * - 选项标记：`A. 栈顶 √`、`B. ...【正确】`；
 * - 填空：`____（栈顶）`（低置信）；
 * - 算术：`12×(3+4)=____`（用 [SafeArithmeticEvaluator] 求值，高置信）。
 *
 * 约束：
 * - 只处理客观题；主观题一律返回空结果；
 * - 返回值带 confidence 与 method，调用方必须按阈值决定是否写入；
 * - **即使置信度为 0.98，也不允许直接 verified=true**：恢复答案必须进入人工复核；
 * - 不联网。接口 [AnswerRecoveryGateway] 预留给未来的 LLM / SymPy 实现，本地实现是确定性的。
 */

/** 答案恢复方法，持久化时写入 parseWarnings 作为溯源信息。 */
enum class AnswerRecoveryMethod {
    SOURCE_SECTION,
    ANSWER_LABEL,
    PARENTHESIZED_MARK,
    OPTION_MARK,
    TRUE_FALSE_MARK,
    BLANK_PAREN,
    ARITHMETIC,
    NONE,
}

/** 一个恢复候选。 */
data class RecoveredAnswer(
    val answer: String,
    val acceptedAnswers: List<String> = emptyList(),
    val confidence: Double,
    val method: AnswerRecoveryMethod,
    val rationale: String = "",
    val arithmeticVerified: Boolean = false,
) {
    init {
        require(answer.isNotBlank()) { "recovered answer must not be blank" }
        require(confidence in 0.0..1.0) { "confidence must be 0..1" }
    }
}

/** 恢复请求；[sectionAnswer] 允许调用方追加来自答案区的候选。 */
data class AnswerRecoveryRequest(
    val question: PaperQuestion,
    val courseName: String = "",
    val sectionAnswer: String = "",
)

/** 恢复结果。[primary] 是最高置信候选，[alternatives] 保留其余候选便于人工核对。 */
data class AnswerRecoveryResult(
    val primary: RecoveredAnswer? = null,
    val alternatives: List<RecoveredAnswer> = emptyList(),
    val warnings: List<String> = emptyList(),
) {
    /** 达到自动写入阈值（仍需人工复核）的候选。 */
    val applied: RecoveredAnswer?
        get() = primary?.takeIf { it.confidence >= MIN_APPLY_CONFIDENCE }

    companion object {
        const val MIN_APPLY_CONFIDENCE: Double = 0.6
        const val HIGH_CONFIDENCE: Double = 0.9
    }
}

/**
 * 可注入的答案恢复网关。
 *
 * 未来的 LLM / SymPy 实现只需实现此接口；本地默认实现见 [RuleBasedAnswerRecoveryGateway]。
 */
fun interface AnswerRecoveryGateway {
    fun recover(request: AnswerRecoveryRequest): AnswerRecoveryResult
}

/**
 * 本地确定性答案恢复实现。
 *
 * 所有规则按"显式答案标记 → 括号标记 → 选项标记 → 算术 → 填空括号"排序，
 * 同一答案去重后取最高置信度；出现两个互相冲突的高置信候选时降低置信度并打警告。
 */
class RuleBasedAnswerRecoveryGateway(
    private val minConfidence: Double = AnswerRecoveryResult.MIN_APPLY_CONFIDENCE,
) : AnswerRecoveryGateway {

    override fun recover(request: AnswerRecoveryRequest): AnswerRecoveryResult {
        val question = request.question
        if (!question.type.isObjective) {
            return AnswerRecoveryResult(warnings = listOf("subjective_no_recovery"))
        }
        val stem = PaperTextNormalizer.stripScoreMarkers(question.stem)
        if (stem.isBlank()) {
            return AnswerRecoveryResult(warnings = listOf("empty_stem_no_recovery"))
        }

        val candidates = mutableListOf<RecoveredAnswer>()
        val warnings = mutableListOf<String>()

        if (request.sectionAnswer.isNotBlank()) {
            normalizedAnswer(question, request.sectionAnswer, 0.9, AnswerRecoveryMethod.SOURCE_SECTION)
                ?.let(candidates::add)
        }

        // 1. 显式答案标记
        for (match in ANSWER_LABEL.findAll(stem)) {
            val raw = match.groupValues[1].trim()
            normalizedAnswer(question, raw, 0.95, AnswerRecoveryMethod.ANSWER_LABEL)?.let(candidates::add)
        }

        // 2. 算术等式
        arithmeticCandidate(question, stem)?.let(candidates::add)

        // 3. 判断题括号标记 / 选项标记
        if (question.type == PaperQuestionType.TRUE_FALSE) {
            TRUE_FALSE_MARK.find(stem)?.let { match ->
                normalizedAnswer(
                    question,
                    match.groupValues[1],
                    0.84,
                    AnswerRecoveryMethod.TRUE_FALSE_MARK,
                )?.let(candidates::add)
            }
            optionMarkedAnswer(question, trueFalse = true)?.let(candidates::add)
        }

        // 4. 选择题括号标记（排除空括号与分值）
        if (question.type == PaperQuestionType.CHOICE || question.type == PaperQuestionType.MULTI_CHOICE) {
            for (match in PARENTHESIZED_LETTER.findAll(stem)) {
                normalizedAnswer(
                    question,
                    match.groupValues[1],
                    0.76,
                    AnswerRecoveryMethod.PARENTHESIZED_MARK,
                )?.let(candidates::add)
            }
            optionMarkedAnswer(question, trueFalse = false)?.let(candidates::add)
        }

        // 5. 填空：____（答案）
        if (question.type == PaperQuestionType.FILL) {
            for (match in BLANK_PAREN.findAll(stem)) {
                normalizedAnswer(
                    question,
                    match.groupValues[1],
                    0.55,
                    AnswerRecoveryMethod.BLANK_PAREN,
                )?.let(candidates::add)
            }
        }

        val verified = verifyArithmetic(question, stem, candidates)
        if (verified.isNotEmpty()) {
            warnings += "arithmetic_verified:${verified.size}"
        }

        val distinct = dedupe(candidates)
        if (distinct.isEmpty()) {
            return AnswerRecoveryResult(warnings = (warnings + "no_recovery_signal").distinct())
        }
        val sorted = distinct.sortedWith(
            compareByDescending<RecoveredAnswer> { it.confidence }
                .thenBy { it.method.ordinal }
                .thenBy { it.answer },
        )
        val primary = sorted.first()
        val runnerUp = sorted.getOrNull(1)
        if (runnerUp != null &&
            primary.confidence - runnerUp.confidence < 0.08 &&
            PaperTextNormalizer.answerKey(primary.answer) != PaperTextNormalizer.answerKey(runnerUp.answer)
        ) {
            warnings += "ambiguous_recovery"
        }
        if (primary.confidence < minConfidence) {
            warnings += "low_confidence:${formatConfidence(primary.confidence)}"
        }
        return AnswerRecoveryResult(
            primary = primary,
            alternatives = sorted.drop(1),
            warnings = warnings.distinct(),
        )
    }

    // ---------------------------------------------------------------------
    // 规则实现
    // ---------------------------------------------------------------------

    private fun normalizedAnswer(
        question: PaperQuestion,
        raw: String,
        confidence: Double,
        method: AnswerRecoveryMethod,
    ): RecoveredAnswer? {
        var text = raw.trim()
            .trim('。', '，', '；', ';', '、', ':', '：', '）', ')', '】', ']')
            .trim()
        if (text.isEmpty()) return null
        text = PaperTextNormalizer.stripScoreMarkers(text).trim()
        if (text.isEmpty()) return null
        if (text in GENERIC_PLACEHOLDERS) return null

        return when (question.type) {
            PaperQuestionType.CHOICE, PaperQuestionType.MULTI_CHOICE -> {
                val letters = lettersOf(text)
                when {
                    letters.isNotEmpty() -> {
                        val inRange = question.options.isEmpty() ||
                            letters.all { it - 'A' in question.options.indices }
                        if (!inRange) return null
                        var adjusted = confidence
                        val warnings = mutableListOf<String>()
                        if (question.type == PaperQuestionType.CHOICE && letters.length > 1) {
                            adjusted *= 0.7
                            warnings += "multi_letter_for_single_choice"
                        }
                        if (question.type == PaperQuestionType.MULTI_CHOICE && letters.length == 1) {
                            adjusted *= 0.75
                            warnings += "single_letter_for_multi_choice"
                        }
                        RecoveredAnswer(
                            answer = letters,
                            acceptedAnswers = optionAcceptances(question, letters),
                            confidence = clamp(adjusted),
                            method = method,
                            rationale = warnings.joinToString(";"),
                        )
                    }

                    else -> {
                        val index = question.options.indexOfFirst {
                            PaperTextNormalizer.answersEquivalent(it, text)
                        }
                        if (index < 0) return null
                        val letter = ('A' + index).toString()
                        RecoveredAnswer(
                            answer = letter,
                            acceptedAnswers = listOf(letter) + PaperTextNormalizer.toHalfWidth(text),
                            confidence = clamp(confidence * 0.85),
                            method = method,
                            rationale = "matched_option_text",
                        )
                    }
                }
            }

            PaperQuestionType.TRUE_FALSE -> {
                val normalized = normalizeTrueFalse(text) ?: return null
                RecoveredAnswer(
                    answer = normalized,
                    acceptedAnswers = listOf(normalized) + TRUE_FALSE_VARIANTS[normalized].orEmpty(),
                    confidence = clamp(confidence),
                    method = method,
                )
            }

            PaperQuestionType.FILL -> {
                val parts = splitBlanks(text, question.blankCount)
                if (parts.isEmpty()) return null
                if (question.blankCount > 1 && parts.size < question.blankCount) {
                    return null
                }
                val answer = if (parts.size <= 1) parts.first() else parts.joinToString("；")
                RecoveredAnswer(
                    answer = answer,
                    acceptedAnswers = if (parts.size <= 1) listOf(answer) else parts,
                    confidence = clamp(if (parts.size > 1) confidence * 0.92 else confidence),
                    method = method,
                )
            }

            else -> null
        }
    }

    private fun arithmeticCandidate(question: PaperQuestion, stem: String): RecoveredAnswer? {
        if (question.type != PaperQuestionType.FILL) return null
        for (match in ARITHMETIC_EQUATION.findAll(stem)) {
            val expression = match.groupValues[1]
            val value = SafeArithmeticEvaluator.evaluate(expression) ?: continue
            val text = SafeArithmeticEvaluator.format(value)
            if (text.isBlank()) continue
            return RecoveredAnswer(
                answer = text,
                acceptedAnswers = listOf(text, PaperTextNormalizer.toHalfWidth(expression).replace(" ", "")),
                confidence = 0.96,
                method = AnswerRecoveryMethod.ARITHMETIC,
                rationale = "${PaperTextNormalizer.toHalfWidth(expression)}=$text",
                arithmeticVerified = true,
            )
        }
        return null
    }

    /** 对候选做算术复核：候选数值与题干等式一致时抬升置信度并标记 verified。 */
    private fun verifyArithmetic(
        question: PaperQuestion,
        stem: String,
        candidates: MutableList<RecoveredAnswer>,
    ): List<RecoveredAnswer> {
        if (question.type != PaperQuestionType.FILL) return emptyList()
        val expected = ARITHMETIC_EQUATION.findAll(stem).mapNotNull { match ->
            SafeArithmeticEvaluator.evaluate(match.groupValues[1])
        }.firstOrNull() ?: return emptyList()

        val verified = mutableListOf<RecoveredAnswer>()
        for (index in candidates.indices) {
            val candidate = candidates[index]
            val numeric = PaperTextNormalizer.canonicalNumber(candidate.answer)?.toDoubleOrNull()
            val matches = when {
                numeric != null -> SafeArithmeticEvaluator.nearlyEqual(numeric, expected)
                else -> SafeArithmeticEvaluator.evaluate(candidate.answer)
                    ?.let { SafeArithmeticEvaluator.nearlyEqual(it, expected) } ?: false
            }
            if (matches) {
                val upgraded = candidate.copy(
                    confidence = clamp(maxOf(candidate.confidence, 0.9)),
                    arithmeticVerified = true,
                    rationale = candidate.rationale.ifBlank { "arithmetic_verified" },
                )
                candidates[index] = upgraded
                verified += upgraded
            }
        }
        return verified
    }

    private fun optionMarkedAnswer(question: PaperQuestion, trueFalse: Boolean): RecoveredAnswer? {
        if (question.options.size < 2) return null
        val marked = question.options.mapIndexedNotNull { index, option ->
            if (OPTION_MARK.containsMatchIn(option)) index else null
        }
        if (marked.size != 1) return null
        val index = marked.first()
        val letter = ('A' + index).toString()
        return if (trueFalse) {
            val normalized = normalizeTrueFalse(cleanOptionText(question.options[index])) ?: return null
            RecoveredAnswer(
                answer = normalized,
                acceptedAnswers = listOf(normalized) + TRUE_FALSE_VARIANTS[normalized].orEmpty(),
                confidence = 0.74,
                method = AnswerRecoveryMethod.OPTION_MARK,
                rationale = "option_marked:$letter",
            )
        } else {
            RecoveredAnswer(
                answer = letter,
                acceptedAnswers = optionAcceptances(question, letter),
                confidence = 0.72,
                method = AnswerRecoveryMethod.OPTION_MARK,
                rationale = "option_marked:$letter",
            )
        }
    }

    private fun optionAcceptances(question: PaperQuestion, letters: String): List<String> {
        val out = mutableListOf(letters)
        for (letter in letters) {
            question.options.getOrNull(letter - 'A')?.let { option ->
                out += cleanOptionText(option)
            }
        }
        return out.filter { it.isNotBlank() }.distinct()
    }

    /** 去掉选项字母前缀与 Markdown 加粗（领域层不依赖 data.import）。 */
    private fun cleanOptionText(raw: String): String {
        var text = raw.trim()
        text = text.removeSurrounding("**").trim()
        text = OPTION_TEXT_PREFIX.replace(text, "")
        return text.trim()
    }

    private fun lettersOf(raw: String): String {
        val text = raw.trim().replace(Regex("[\\s,，、/]"), "")
        if (!LETTERS.matches(text)) return ""
        return text.filter { it.isLetter() }
            .map { it.uppercaseChar() }
            .distinct()
            .sorted()
            .joinToString("")
    }

    private fun normalizeTrueFalse(raw: String): String? {
        // 不能复用 answerKey：×/√ 属于符号类，会被 \p{S} 删除。
        val key = PaperTextNormalizer.toHalfWidth(raw)
            .trim()
            .lowercase()
            .replace(Regex("[\\s\\p{P}]+"), "")
        return when (key) {
            in TRUE_SET -> "正确"
            in FALSE_SET -> "错误"
            else -> null
        }
    }

    private fun splitBlanks(raw: String, expected: Int): List<String> {
        val numbered = raw.replace(NUMBERED_MARK, MARK).trim()
        if (numbered.contains(MARK)) {
            val parts = numbered.split(MARK)
                .map { it.trim().trim('；', ';', '，', ',', '、', '|') }
                .filter { it.isNotEmpty() }
            if (parts.isNotEmpty()) return parts
        }
        if (expected > 1) {
            val lines = raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size >= 2) return lines
            val separated = raw.split(SEPARATORS).map { it.trim() }.filter { it.isNotEmpty() }
            if (separated.size >= 2) return separated
        }
        val single = raw.trim()
        return if (single.isEmpty()) emptyList() else listOf(single)
    }

    private fun dedupe(candidates: List<RecoveredAnswer>): List<RecoveredAnswer> {
        val byKey = LinkedHashMap<String, RecoveredAnswer>()
        for (candidate in candidates) {
            val key = PaperTextNormalizer.answerKey(candidate.answer)
            if (key.isEmpty()) continue
            val existing = byKey[key]
            if (existing == null || candidate.confidence > existing.confidence) {
                byKey[key] = candidate
            }
        }
        return byKey.values.toList()
    }

    private fun clamp(value: Double): Double = value.coerceIn(0.0, 0.98)

    private fun formatConfidence(value: Double): String =
        String.format(Locale.US, "%.2f", value)

    companion object {
        private val ANSWER_LABEL = Regex(
            "(?:【答案】|参考答案\\s*[:：]|正确答案\\s*[:：]|答案\\s*[:：]|(?:reference\\s+)?answer\\s*[:：])\\s*([^\\n（(]{1,60})",
            RegexOption.IGNORE_CASE,
        )
        private val ARITHMETIC_EQUATION = Regex(
            "([0-9０-９.．+\\-−*/×÷^()（）\\s]*[0-9０-９)）])\\s*=\\s*(?:_{2,}|[（(]\\s*[)）])",
        )
        private val PARENTHESIZED_LETTER = Regex("[（(]\\s*([A-Ha-h](?:\\s*[,，、/]\\s*[A-Ha-h]){0,5})\\s*[)）]")
        private val TRUE_FALSE_MARK = Regex(
            "[（(]\\s*(√|✓|×|✗|对|错|正确|错误|[TtFf]|true|false)\\s*[)）]",
            RegexOption.IGNORE_CASE,
        )
        private val BLANK_PAREN = Regex("_{2,}\\s*[（(]\\s*([^）)]{1,30})\\s*[)）]")
        private val OPTION_MARK = Regex(
            "(?:[（(]\\s*(?:√|✓|对|正确|答案)\\s*[)）]|(?:√|✓|【正确】|【答案】)\\s*$)",
        )
        private val LETTERS = Regex("^[A-Ha-h](?:[A-Ha-h])*$")
        private val OPTION_TEXT_PREFIX = Regex("^\\s*[A-Ha-h]\\s*[.、．)）:：]\\s*")
        private val NUMBERED_MARK = Regex("[（(]\\s*\\d+\\s*[)）]")
        private val SEPARATORS = Regex("[；;、|]")
        private const val MARK = "\u0001"

        private val GENERIC_PLACEHOLDERS = setOf(
            "略",
            "无",
            "同上",
            "略。",
            "此处略",
            "见解析",
            "略见解析",
        )

        private val TRUE_SET = setOf("正确", "对", "√", "✓", "t", "true", "是", "y", "yes")
        private val FALSE_SET = setOf("错误", "错", "×", "✗", "x", "f", "false", "否", "n", "no")
        private val TRUE_FALSE_VARIANTS = mapOf(
            "正确" to listOf("对", "√", "T", "True"),
            "错误" to listOf("错", "×", "F", "False"),
        )
    }
}
