package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.domain.paper.GradingMode
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.ReviewStatus

/**
 * 答案绑定。
 *
 * 匹配优先级：
 * 1. 题型段落一致 + 原卷题号一致；
 * 2. 无题型段落信息 + 题号一致；
 * 3. 仅题号一致（同一题号首次出现）。
 *
 * 结果策略：
 * - 单选题答案出现多个字母 → 自动升级为多选题并打警告；
 * - 多空填空按 `(1)/(2)`、`；/;/、` 或换行拆分，缺失空位保留空串并标 NEEDS_REVIEW；
 * - 判断题把 √/×/T/F/对/错 归一为 正确/错误；
 * - 答案缺失不丢弃题目，而是 reviewStatus = NEEDS_REVIEW，等待人工补录。
 */

/** 答案区里的一条答案。 */
data class AnswerEntry(
    val number: Int,
    val sectionTitle: String,
    val sectionType: PaperQuestionType?,
    val raw: String,
    val explanation: String,
    val page: Int,
)

/** 单题绑定中间结果。 */
data class BoundAnswer(
    val type: PaperQuestionType,
    val answer: String,
    val acceptedAnswers: List<String>,
    val blankCount: Int,
    val explanation: String,
    val warnings: List<String>,
)

data class BindResult(
    val questions: List<PaperQuestion>,
    val orphanAnswers: List<AnswerEntry>,
    val warnings: List<String>,
)

class AnswerBinder {

    // ---------------------------------------------------------------------
    // 答案区解析
    // ---------------------------------------------------------------------

    fun parseEntries(lines: List<PageLine>): List<AnswerEntry> {
        val entries = mutableListOf<AnswerEntry>()
        var sectionTitle = ""
        var sectionType: PaperQuestionType? = null
        var currentNumber = 0
        var currentRaw = StringBuilder()
        var currentExplanation = StringBuilder()
        var currentPage = 1
        var lastNumber = 0
        var parenTopLevel = false

        fun flush() {
            if (currentNumber > 0) {
                entries += AnswerEntry(
                    number = currentNumber,
                    sectionTitle = sectionTitle,
                    sectionType = sectionType,
                    raw = currentRaw.toString().trim(),
                    explanation = currentExplanation.toString().trim(),
                    page = currentPage,
                )
            }
            currentNumber = 0
            currentRaw = StringBuilder()
            currentExplanation = StringBuilder()
        }

        for (line in lines) {
            val trimmed = line.text.trim()
            if (trimmed.isEmpty()) {
                if (currentNumber > 0) currentRaw.append('\n')
                continue
            }
            if (PaperMarkup.isSectionHeading(trimmed)) {
                flush()
                sectionTitle = PaperMarkup.normalizeHeading(trimmed)
                sectionType = PaperMarkup.sectionTypeOf(sectionTitle)
                lastNumber = 0
                parenTopLevel = false
                continue
            }
            if (PaperMarkup.isAnswerHeading(trimmed)) {
                flush()
                continue
            }

            val start = parseAnswerStart(trimmed)
            if (start != null) {
                val isTopLevel = when {
                    currentNumber == 0 -> true
                    start.parenthesized -> parenTopLevel && start.number > lastNumber
                    else -> start.number > lastNumber
                }
                if (isTopLevel) {
                    flush()
                    currentNumber = start.number
                    currentPage = line.page
                    if (start.parenthesized && currentNumber == 1) parenTopLevel = true
                    if (!start.parenthesized) parenTopLevel = false
                    lastNumber = start.number
                    applyContent(start.rest, currentRaw, currentExplanation)
                    continue
                }
            }

            if (currentNumber > 0) {
                applyContent(trimmed, currentRaw, currentExplanation)
            }
        }
        flush()
        return entries
    }

    private data class AnswerStart(
        val number: Int,
        val rest: String,
        val parenthesized: Boolean,
    )

    private fun parseAnswerStart(line: String): AnswerStart? {
        ANSWER_PAREN.matchEntire(line)?.let { match ->
            return AnswerStart(
                number = match.groupValues[1].toIntOrNull() ?: return null,
                rest = match.groupValues[2],
                parenthesized = true,
            )
        }
        ANSWER_KEYWORD.matchEntire(line)?.let { match ->
            return AnswerStart(
                number = match.groupValues[1].toIntOrNull() ?: return null,
                rest = match.groupValues[2],
                parenthesized = false,
            )
        }
        ANSWER_DOT.matchEntire(line)?.let { match ->
            return AnswerStart(
                number = match.groupValues[1].toIntOrNull() ?: return null,
                rest = match.groupValues[2],
                parenthesized = false,
            )
        }
        return null
    }

    private fun applyContent(
        raw: String,
        answerBuffer: StringBuilder,
        explanationBuffer: StringBuilder,
    ) {
        var content = raw.trim()
        if (content.startsWith("【答案】")) {
            content = content.removePrefix("【答案】").trim()
        }
        val explanationMatch = EXPLANATION_PREFIX.find(content)
        if (explanationMatch != null) {
            val explanation = content.substring(explanationMatch.range.last + 1).trim()
            content = content.substring(0, explanationMatch.range.first).trim()
            if (explanation.isNotBlank()) {
                if (explanationBuffer.isNotEmpty()) explanationBuffer.append(' ')
                explanationBuffer.append(explanation)
            }
        }
        if (content.isNotBlank()) {
            if (answerBuffer.isNotEmpty()) answerBuffer.append('\n')
            answerBuffer.append(content)
        }
    }

    // ---------------------------------------------------------------------
    // 绑定
    // ---------------------------------------------------------------------

    fun bind(
        paperId: String,
        courseName: String,
        blocks: List<QuestionBlock>,
        entries: List<AnswerEntry>,
        now: Long = System.currentTimeMillis(),
    ): BindResult {
        val used = BooleanArray(entries.size)
        val warnings = mutableListOf<String>()
        val questions = blocks.mapIndexed { index, block ->
            val entryIndex = findEntryIndex(block, entries, used)
            if (entryIndex >= 0) used[entryIndex] = true
            val entry = if (entryIndex >= 0) entries[entryIndex] else null
            val rawAnswer = when {
                entry != null && entry.raw.isNotBlank() -> entry.raw
                block.inlineAnswer.isNotBlank() -> block.inlineAnswer
                else -> ""
            }
            val explanation = when {
                entry != null && entry.explanation.isNotBlank() -> entry.explanation
                block.explanation.isNotBlank() -> block.explanation
                else -> ""
            }
            val bound = buildBoundAnswer(block, rawAnswer, explanation)
            val globalNumber = index + 1
            PaperQuestion(
                id = questionId(paperId, globalNumber),
                paperId = paperId,
                number = globalNumber,
                originalNumber = block.number,
                type = bound.type,
                stem = block.stem,
                options = block.options,
                answer = bound.answer,
                acceptedAnswers = bound.acceptedAnswers,
                blankCount = bound.blankCount,
                explanation = bound.explanation,
                score = block.score,
                section = block.sectionTitle,
                reviewStatus = if (needsReview(bound)) ReviewStatus.NEEDS_REVIEW else ReviewStatus.AUTO_VERIFIED,
                gradingMode = if (bound.type.isObjective) GradingMode.AUTO else GradingMode.MANUAL,
                parseWarnings = (block.warnings + bound.warnings).distinct(),
                page = if (block.page > 0) block.page else null,
                verified = false,
                difficulty = 3,
                createdAt = now,
                headingPath = block.headingPath,
            )
        }

        val orphans = entries.filterIndexed { index, entry -> !used[index] && entry.raw.isNotBlank() }
        if (orphans.isNotEmpty()) warnings += "orphan_answers:${orphans.size}"
        val missing = questions.count { !it.hasUsableAnswer }
        if (missing > 0) warnings += "missing_answers:$missing"
        if (questions.isEmpty()) warnings += "no_questions"
        if (courseName.isBlank()) warnings += "course_name_missing"
        return BindResult(questions = questions, orphanAnswers = orphans, warnings = warnings)
    }

    private fun findEntryIndex(
        block: QuestionBlock,
        entries: List<AnswerEntry>,
        used: BooleanArray,
    ): Int {
        val exact = entries.indices.firstOrNull { index ->
            !used[index] &&
                entries[index].number == block.number &&
                entries[index].sectionType == block.type
        }
        if (exact != null) return exact
        val loose = entries.indices.firstOrNull { index ->
            !used[index] &&
                entries[index].number == block.number &&
                entries[index].sectionType == null
        }
        if (loose != null) return loose
        return entries.indices.firstOrNull { index ->
            !used[index] && entries[index].number == block.number
        } ?: -1
    }

    // ---------------------------------------------------------------------
    // 答案归一
    // ---------------------------------------------------------------------

    private fun buildBoundAnswer(
        block: QuestionBlock,
        rawAnswer: String,
        explanation: String,
    ): BoundAnswer {
        val warnings = mutableListOf<String>()
        val cleaned = PaperMarkup.normalizeAnswerContent(rawAnswer)
        if (cleaned.isBlank()) {
            return BoundAnswer(
                type = block.type,
                answer = "",
                acceptedAnswers = emptyList(),
                blankCount = block.blankCount,
                explanation = explanation,
                warnings = listOf("answer_missing"),
            )
        }

        var type = block.type
        var answer: String = ""
        var accepted: List<String> = emptyList()
        var blankCount = block.blankCount

        when (block.type) {
            PaperQuestionType.CHOICE, PaperQuestionType.MULTI_CHOICE -> {
                val letters = lettersOf(cleaned)
                if (block.type == PaperQuestionType.CHOICE && letters.size > 1) {
                    type = PaperQuestionType.MULTI_CHOICE
                    warnings += "upgraded_to_multi_choice"
                }
                answer = when {
                    letters.size >= 1 -> letters.joinToString("")
                    else -> {
                        val matched = block.options.indexOfFirst {
                            normalizeComparable(it) == normalizeComparable(cleaned)
                        }
                        if (matched >= 0) {
                            ('A' + matched).toString()
                        } else {
                            warnings += "answer_not_letter"
                            cleaned
                        }
                    }
                }
                if (block.type == PaperQuestionType.MULTI_CHOICE && letters.size == 1) {
                    warnings += "multi_choice_single_letter"
                }
                accepted = optionAcceptances(answer, block.options)
            }

            PaperQuestionType.TRUE_FALSE -> {
                var candidate = cleaned
                if (candidate.length == 1 && candidate[0].uppercaseChar() in 'A'..'H') {
                    val optionIndex = candidate[0].uppercaseChar() - 'A'
                    if (optionIndex in block.options.indices) {
                        candidate = block.options[optionIndex]
                    }
                }
                val normalized = normalizeTrueFalse(candidate)
                if (normalized == null) {
                    warnings += "true_false_unrecognized"
                    answer = cleaned
                    accepted = listOf(cleaned)
                } else {
                    answer = normalized
                    accepted = listOf(normalized) + TRUE_FALSE_VARIANTS[normalized].orEmpty()
                }
            }

            PaperQuestionType.FILL -> {
                val split = splitBlanks(cleaned, blankCount)
                if (split.numbered && split.parts.size > blankCount) {
                    blankCount = split.parts.size
                    warnings += "blank_count_from_answer"
                }
                if (split.parts.size > blankCount) {
                    warnings += "extra_blanks_ignored"
                }
                val padded = (0 until blankCount).map { split.parts.getOrElse(it) { "" } }
                val filled = padded.count { it.isNotBlank() }
                if (filled < blankCount) warnings += "blank_count_mismatch"
                if (blankCount <= 1 && padded.size == 1) {
                    answer = padded.first()
                    accepted = listOf(answer)
                } else {
                    answer = padded.joinToString("；")
                    accepted = padded
                }
            }

            PaperQuestionType.CALC, PaperQuestionType.PROOF, PaperQuestionType.SHORT -> {
                answer = cleaned
                accepted = listOf(cleaned)
            }
        }

        // 多空填空必须保留空位，否则自动判分无法按空对齐。
        val acceptedClean = if (type == PaperQuestionType.FILL && blankCount > 1) {
            accepted
        } else {
            accepted.filter { it.isNotBlank() }.distinct()
        }
        return BoundAnswer(
            type = type,
            answer = answer,
            acceptedAnswers = acceptedClean,
            blankCount = blankCount,
            explanation = explanation,
            warnings = warnings.distinct(),
        )
    }

    private fun needsReview(bound: BoundAnswer): Boolean {
        if (bound.type.requiresManualGrading) return true
        return bound.warnings.any { it in REVIEW_WARNINGS }
    }

    private fun optionAcceptances(answer: String, options: List<String>): List<String> {
        val out = mutableListOf(answer)
        for (letter in answer) {
            val index = letter - 'A'
            if (index in options.indices) {
                out += PaperMarkup.cleanOptionText(options[index])
            }
        }
        return out.filter { it.isNotBlank() }.distinct()
    }

    private data class BlankSplit(
        val parts: List<String>,
        val numbered: Boolean,
    )

    private fun splitBlanks(raw: String, expected: Int): BlankSplit {
        val marked = raw
            .replace(NUMBERED_MARK, MARK)
            .trim()
        val parts = mutableListOf<String>()
        if (marked.contains(MARK)) {
            for (part in marked.split(MARK)) {
                val cleaned = part.trim().trim('；', ';', '，', ',', '、', '|')
                if (cleaned.isNotEmpty()) parts += cleaned
            }
            if (parts.isNotEmpty()) {
                return BlankSplit(parts = parts, numbered = true)
            }
        }

        if (expected > 1) {
            val lines = marked.split('\n').map { it.trim() }.filter { it.isNotBlank() }
            if (lines.size >= 2) {
                return BlankSplit(parts = lines, numbered = false)
            }
            val separated = marked.split(SEPARATORS).map { it.trim() }.filter { it.isNotBlank() }
            if (separated.size >= 2) {
                return BlankSplit(parts = separated, numbered = false)
            }
        }
        return BlankSplit(parts = listOf(marked), numbered = false)
    }

    private fun lettersOf(raw: String): List<Char> {
        val text = raw.trim()
        if (!LETTER_ANSWER.matches(text)) return emptyList()
        return text.filter { it.isLetter() }
            .map { it.uppercaseChar() }
            .distinct()
            .sorted()
    }

    private fun normalizeComparable(text: String): String =
        text.lowercase().replace(Regex("[\\s\\p{P}\\p{S}]+"), "")

    private fun normalizeTrueFalse(raw: String): String? {
        val text = normalizeComparable(raw)
        return when {
            text in TRUE_SET -> "正确"
            text in FALSE_SET -> "错误"
            else -> null
        }
    }

    companion object {
        private val ANSWER_PAREN = Regex("^[（(]\\s*(\\d{1,3})\\s*[)）]\\s*(.*)$")
        private val ANSWER_KEYWORD = Regex("^(\\d{1,3})\\s*(?:【答案】|答案\\s*[:：])\\s*(.*)$")
        private val ANSWER_DOT = Regex("^(\\d{1,3})\\s*[.．、)）]\\s*(.*)$")
        private val EXPLANATION_PREFIX = Regex("(?:【解析】|解析\\s*[:：])")
        private val LETTER_ANSWER = Regex("^[A-Ha-h](?:[\\s,，、/]*[A-Ha-h])*$")
        private val NUMBERED_MARK = Regex("[（(]\\s*\\d+\\s*[)）]")
        private val SEPARATORS = Regex("[；;、|]")
        private const val MARK = "\u0001"

        private val REVIEW_WARNINGS = setOf(
            "answer_missing",
            "answer_not_letter",
            "true_false_unrecognized",
            "blank_count_mismatch",
            "upgraded_to_multi_choice",
            "multi_choice_single_letter",
        )

        private val TRUE_SET = setOf("正确", "对", "√", "✓", "t", "true", "是", "y", "yes")
        private val FALSE_SET = setOf("错误", "错", "×", "✗", "x", "f", "false", "否", "n", "no")
        private val TRUE_FALSE_VARIANTS = mapOf(
            "正确" to listOf("对", "√", "T", "True"),
            "错误" to listOf("错", "×", "F", "False"),
        )

        fun questionId(paperId: String, number: Int): String = "pq_${paperId}_$number"
    }
}
