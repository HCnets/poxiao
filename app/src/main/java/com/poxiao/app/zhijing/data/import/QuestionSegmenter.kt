package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.domain.paper.PaperQuestionType

/**
 * 试卷文本切分。
 *
 * 支持的版式（11/23 范围）：
 * - 题型段落：`一、选择题（每题2分，共20分）`、`第二部分 填空题`；
 * - 题号：`1.`、`1、`、`1)`、`(1)`；
 * - 选项：`A.` / `A、` / `A)` / `A 内容`，支持选项折行；
 * - 分值：题干尾部 `（2分）`，或段落标题里的“每题 X 分”；
 * - 跨页：页标记被移除后，未遇到新题号的内容自动并入当前题，并打 `cross_page_merged` 警告；
 * - 页眉页脚：`第 3 页 共 8 页`、`Page 3 of 8`、`- 3 -` 等。
 *
 * 切分器只负责"结构"，答案绑定由 [AnswerBinder] 负责。
 */

/** 带页码的一行文本。 */
data class PageLine(
    val text: String,
    val page: Int,
)

/** 页标记；[explicitPage] 为 null 表示"下一页"（如分页符）。 */
data class PageMarker(
    val explicitPage: Int?,
)

/** 内容标题（章/节/小节），用于自动考点归纳；题型段落标题不在此列。 */
data class PaperHeading(
    val level: Int,
    val text: String,
    val page: Int = 1,
) {
    init {
        require(level in 1..6) { "heading level must be 1..6" }
        require(text.isNotBlank()) { "heading text must not be blank" }
    }
}

/** 题号起点。 */
data class QuestionStart(
    val number: Int,
    val rest: String,
    val parenthesized: Boolean,
)

/** 选项起点。 */
data class OptionStart(
    val letter: Char,
    val text: String,
)

/** 题干内嵌答案。 */
data class InlineAnswer(
    val answer: String,
    val explanation: String,
)

/** 切分后的原始题目块。 */
data class QuestionBlock(
    val number: Int,
    val type: PaperQuestionType,
    val sectionTitle: String,
    val stem: String,
    val options: List<String>,
    val score: Double,
    val blankCount: Int,
    val page: Int,
    val inlineAnswer: String,
    val explanation: String,
    val warnings: List<String>,
    /** 当前题所处的章/节标题路径（从外到内）。 */
    val headingPath: List<String> = emptyList(),
)

data class SegmentResult(
    val blocks: List<QuestionBlock>,
    val warnings: List<String>,
    /** 全文识别出的内容标题，供自动考点归纳使用。 */
    val headings: List<PaperHeading> = emptyList(),
)

class QuestionSegmenter {

    fun segment(lines: List<PageLine>): SegmentResult {
        val blocks = mutableListOf<QuestionBlock>()
        val warnings = mutableListOf<String>()
        val headings = mutableListOf<PaperHeading>()
        val headingStack = mutableListOf<PaperHeading>()

        var sectionTitle = ""
        var sectionType: PaperQuestionType? = null
        var sectionScore = 0.0
        var lastNumberInSection = 0
        var current: BlockBuilder? = null

        fun flush() {
            current?.let { blocks += it.build(sectionScore) }
            current = null
        }

        for (line in lines) {
            val raw = line.text
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                current?.let { builder ->
                    if (builder.stemLines.isNotEmpty() && builder.stemLines.last().isNotEmpty()) {
                        builder.stemLines += ""
                    }
                }
                continue
            }

            if (PaperMarkup.isSectionHeading(trimmed)) {
                flush()
                sectionTitle = PaperMarkup.normalizeHeading(trimmed)
                sectionType = PaperMarkup.sectionTypeOf(sectionTitle)
                sectionScore = PaperMarkup.parseSectionScore(sectionTitle)
                lastNumberInSection = 0
                if (sectionType == null) warnings += "unknown_section:$sectionTitle"
                continue
            }

            val heading = PaperMarkup.parseContentHeading(trimmed, line.page)
            if (heading != null) {
                flush()
                while (headingStack.isNotEmpty() && headingStack.last().level >= heading.level) {
                    headingStack.removeAt(headingStack.lastIndex)
                }
                headingStack += heading
                headings += heading
                continue
            }

            // "考点：xxx" 是题目元信息，不能被当成上一个选项的折行。
            if (PaperMarkup.isExplicitPointLine(trimmed)) {
                val builder = current
                if (builder != null) {
                    builder.stemLines += trimmed
                    continue
                }
            }
            // DOCX 表格行同样不能并进上一个选项。
            if (PaperMarkup.isTableRow(trimmed)) {
                val builder = current
                if (builder != null) {
                    builder.stemLines += trimmed
                    continue
                }
            }

            val inline = PaperMarkup.parseInlineAnswer(trimmed)
            if (inline != null) {
                val builder = current
                if (builder != null) {
                    builder.inlineAnswer = inline.answer
                    if (inline.explanation.isNotBlank()) builder.inlineExplanation = inline.explanation
                    builder.warnings += "inline_answer"
                    continue
                }
            }
            val inlineExplanation = PaperMarkup.parseInlineExplanation(trimmed)
            if (inlineExplanation != null) {
                val builder = current
                if (builder != null) {
                    builder.inlineExplanation = inlineExplanation
                    continue
                }
            }

            val start = PaperMarkup.parseQuestionStart(trimmed)
            if (start != null && shouldStartNew(start, current, lastNumberInSection)) {
                flush()
                current = BlockBuilder(
                    number = start.number,
                    sectionTitle = sectionTitle,
                    sectionType = sectionType,
                    page = line.page,
                    headingPath = headingStack.map { it.text },
                )
                if (start.rest.isNotBlank()) current?.stemLines?.add(start.rest)
                lastNumberInSection = start.number
                continue
            }

            val builder = current ?: continue
            val option = PaperMarkup.parseOption(trimmed)
            val optionsAllowed = builder.sectionType == PaperQuestionType.CHOICE ||
                builder.sectionType == PaperQuestionType.MULTI_CHOICE ||
                (builder.sectionType == null && (builder.options.isNotEmpty() || option?.letter == 'A'))
            if (option != null && optionsAllowed) {
                builder.options += PaperMarkup.cleanOptionText(option.text)
                builder.sawOption = true
                if (builder.sectionType == null) builder.warnings += "type_inferred_from_options"
                if (line.page != builder.lastContentPage) {
                    builder.pageMerged = true
                    builder.lastContentPage = line.page
                }
                continue
            }
            if (builder.sawOption && optionsAllowed && !PaperMarkup.looksLikeStructuralLine(trimmed)) {
                // 选项折行：并入上一个选项。
                if (builder.options.isNotEmpty()) {
                    builder.options[builder.options.lastIndex] =
                        joinText(builder.options.last(), trimmed)
                }
                if (line.page != builder.lastContentPage) {
                    builder.pageMerged = true
                    builder.lastContentPage = line.page
                }
                continue
            }

            builder.stemLines += trimmed
            if (line.page != builder.lastContentPage) {
                builder.pageMerged = true
                builder.lastContentPage = line.page
            }
        }
        flush()

        if (blocks.isEmpty()) warnings += "no_questions"
        if (blocks.any { it.warnings.contains("cross_page_merged") }) warnings += "cross_page_merged_present"
        return SegmentResult(blocks = blocks, warnings = warnings, headings = headings)
    }

    private fun shouldStartNew(
        start: QuestionStart,
        current: BlockBuilder?,
        lastNumberInSection: Int,
    ): Boolean {
        if (current == null) return true
        if (lastNumberInSection == 0) return true
        return if (start.parenthesized) {
            start.number == lastNumberInSection + 1
        } else {
            start.number > lastNumberInSection
        }
    }

    private fun joinText(left: String, right: String): String {
        if (left.isBlank()) return right.trim()
        if (right.isBlank()) return left
        val l = left.trimEnd()
        val joiner = if (l.lastOrNull()?.isLetterOrDigit() == true || right.first().isLetterOrDigit()) " " else ""
        return l + joiner + right.trim()
    }

    private data class BlockBuilder(
        val number: Int,
        val sectionTitle: String,
        val sectionType: PaperQuestionType?,
        val page: Int,
        val headingPath: List<String> = emptyList(),
    ) {
        val stemLines = mutableListOf<String>()
        val options = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        var inlineAnswer: String = ""
        var inlineExplanation: String = ""
        var sawOption: Boolean = false
        var pageMerged: Boolean = false
        var lastContentPage: Int = page

        fun build(sectionDefaultScore: Double): QuestionBlock {
            val joined = stemLines
                .joinToString("\n") { it.trimEnd() }
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
            val (stemWithoutScore, inlineScore) = PaperMarkup.extractTrailingScore(joined)
            val stem = stemWithoutScore.trim()
            val optionsClean = options
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val type = sectionType ?: inferType(stem, optionsClean)
            val blanks = PaperMarkup.countBlanks(stem)
            val blankCount = if (type == PaperQuestionType.FILL) maxOf(1, blanks) else 1
            val score = inlineScore ?: sectionDefaultScore
            val blockWarnings = warnings.toMutableList()
            if (pageMerged) blockWarnings += "cross_page_merged"
            if (stem.isBlank()) blockWarnings += "empty_stem"
            if (PaperMarkup.visibleLength(stem) < 10) blockWarnings += "stem_too_short"
            if ((type == PaperQuestionType.CHOICE || type == PaperQuestionType.MULTI_CHOICE) && optionsClean.size < 2) {
                blockWarnings += "options_less_than_two"
            }
            if (type.requiresManualGrading) blockWarnings += "subjective"
            if (inlineScore == null && sectionDefaultScore <= 0.0) blockWarnings += "score_missing"
            return QuestionBlock(
                number = number,
                type = type,
                sectionTitle = sectionTitle,
                stem = stem,
                options = optionsClean,
                score = score,
                blankCount = blankCount,
                page = page,
                inlineAnswer = inlineAnswer,
                explanation = inlineExplanation,
                warnings = blockWarnings.distinct(),
                headingPath = headingPath,
            )
        }

        private fun inferType(stem: String, options: List<String>): PaperQuestionType = when {
            options.size >= 2 -> PaperQuestionType.CHOICE
            PaperMarkup.countBlanks(stem) >= 1 -> PaperQuestionType.FILL
            stem.contains("判断") || stem.startsWith("正确") || stem.startsWith("错误") ->
                PaperQuestionType.TRUE_FALSE
            else -> PaperQuestionType.SHORT
        }
    }
}

/**
 * 试卷文本规则集合。解析器、切分器、答案绑定器共用，避免三份正则漂移。
 */
object PaperMarkup {

    private val SCORE_TRAILING = Regex("[（(]\\s*(\\d+(?:\\.\\d+)?)\\s*分\\s*[)）]\\s*$")
    private val SCORE_ANY = Regex("[（(]\\s*(\\d+(?:\\.\\d+)?)\\s*分\\s*[)）]")
    private val PER_QUESTION_SCORE = Regex("每\\s*(?:小)?题\\s*(\\d+(?:\\.\\d+)?)\\s*分")
    private val TOTAL_SCORE = Regex("共\\s*(\\d+(?:\\.\\d+)?)\\s*分")
    private val TOTAL_QUESTION_COUNT = Regex("共\\s*(\\d+)\\s*(?:小)?题")
    private val CHINESE_SECTION = Regex("^([一二三四五六七八九十]+)\\s*[、.．]\\s*(.*)$")
    private val PART_SECTION = Regex("^第\\s*[一二三四五六七八九十]+\\s*部分\\s*[、.．:：]?\\s*(.*)$")
    private val MARKDOWN_HEADING = Regex("^(#{1,6})\\s+(.+?)\\s*#*\\s*$")
    private val PLAIN_CHAPTER_HEADING = Regex(
        "^第\\s*[一二三四五六七八九十百零〇\\d]{1,4}\\s*[章篇]\\s*[、.．:：]?\\s*([^，。；：、？！,.;:?!]{1,24})$",
    )
    private val SENTENCE_PUNCTUATION = Regex("[，。；：、？！,.;:?!]")
    private val EXPLICIT_POINT_LINE = Regex("^(?:考点|知识点|考查点)\\s*[:：]\\s*.+$")
    private val ANSWER_HEADING = Regex(
        "^(?:参考答案|答案|参考解答|评分标准|答案解析)(?:与解析|及解析|与评分标准|及评分标准)?$|^answers?$",
        RegexOption.IGNORE_CASE,
    )
    private val QUESTION_DOT = Regex("^(\\d{1,3})\\s*[.．]\\s*(?!\\d)(.*)$")
    private val QUESTION_ENUM = Regex("^(\\d{1,3})\\s*[、]\\s*(.*)$")
    private val QUESTION_PAREN = Regex("^(\\d{1,3})\\s*[)）]\\s*(.*)$")
    private val QUESTION_PAREN_CN = Regex("^[（(]\\s*(\\d{1,3})\\s*[)）]\\s*(.*)$")
    private val OPTION_DOT = Regex("^([A-Ha-h])\\s*[.、．)）:：]\\s*(.*)$")
    private val OPTION_SPACE = Regex("^([A-Ha-h])\\s+(.+)$")
    private val INLINE_ANSWER = Regex(
        "^(?:【答案】|答案\\s*[:：]|参考答案\\s*[:：]|(?:reference\\s+)?answer\\s*[:：])\\s*(.*)$",
        RegexOption.IGNORE_CASE,
    )
    private val INLINE_EXPLANATION = Regex(
        "^(?:【解析】|解析\\s*[:：]|explanation\\s*[:：])\\s*(.*)$",
        RegexOption.IGNORE_CASE,
    )
    private val EXPLANATION_SPLIT = Regex(
        "(?:【解析】|解析\\s*[:：]|explanation\\s*[:：])",
        RegexOption.IGNORE_CASE,
    )
    private val BLANK = Regex("_{2,}")
    private val EMPTY_PAREN = Regex("[（(]\\s*[)）]")
    private val OPTION_PREFIX = Regex("^\\s*[A-Ha-h]\\s*[.、．)）:：]\\s*")
    private val MARKDOWN_EMPHASIS = Regex("^\\*+|\\*+$")
    private val PAGE_MARKERS = listOf(
        Regex("^\\[\\[PAGE\\]\\]$"),
        Regex("^<!--\\s*page\\s*:?\\s*(\\d+)?\\s*-->$", RegexOption.IGNORE_CASE),
        Regex("^-{2,}\\s*第\\s*(\\d+)\\s*页\\s*-{2,}$"),
        Regex("^=+\\s*第\\s*(\\d+)\\s*页\\s*=+$"),
        Regex("^\\[\\s*第\\s*(\\d+)\\s*页\\s*\\]$"),
        Regex("^第\\s*(\\d+)\\s*页(?:\\s*[（(]?\\s*共\\s*\\d+\\s*页\\s*[)）]?)?$"),
        Regex("^page\\s*(\\d+)(?:\\s*(?:of|/)\\s*\\d+)?$", RegexOption.IGNORE_CASE),
        Regex("^-{1,2}\\s*(\\d{1,3})\\s*-{1,2}$"),
    )
    private val FOOTER_LINES = listOf(
        Regex("^共\\s*\\d+\\s*页\\s*$"),
        Regex("^[（(]?共\\s*\\d+\\s*页[)）]?\\s*$"),
        Regex("^.{0,48}第\\s*\\d+\\s*页\\s*[（(]?\\s*共\\s*\\d+\\s*页\\s*[)）]?\\s*$"),
    )

    /** 统一换行、全角空格与多余空白。 */
    fun normalizeText(raw: String): String {
        return raw
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00A0', ' ')
            .replace('\u3000', ' ')
            .replace('\t', ' ')
            .replace(Regex("[ ]+\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    /** 去掉 markdown 标题符号、加粗、尾部冒号，得到干净标题。 */
    fun normalizeHeading(line: String): String {
        var text = line.trim()
        text = text.trimStart('#').trim()
        if (text.startsWith("**") && text.endsWith("**") && text.length >= 4) {
            text = text.removeSurrounding("**").trim()
        }
        text = MARKDOWN_EMPHASIS.replace(text, "").trim()
        text = text.trimEnd('：', ':')
        return text.trim()
    }

    /** 是否为"一、选择题"这类题型段落标题。 */
    fun isSectionHeading(line: String): Boolean {
        val heading = normalizeHeading(line)
        if (heading.isEmpty()) return false
        val isNumbered = CHINESE_SECTION.matches(heading) || PART_SECTION.matches(heading)
        if (!isNumbered) return false
        return sectionTypeOf(heading) != null
    }

    /** 从标题中识别题型；识别不出返回 null。 */
    fun sectionTypeOf(heading: String): PaperQuestionType? {
        val h = normalizeHeading(heading).replace(" ", "")
        if (h.isEmpty()) return null
        return when {
            h.contains("多选") || h.contains("多项选择") -> PaperQuestionType.MULTI_CHOICE
            h.contains("单项选择") || h.contains("选择") -> PaperQuestionType.CHOICE
            h.contains("判断") || h.contains("辨析") -> PaperQuestionType.TRUE_FALSE
            h.contains("填空") -> PaperQuestionType.FILL
            h.contains("证明") -> PaperQuestionType.PROOF
            h.contains("计算") || h.contains("分析") || h.contains("设计") -> PaperQuestionType.CALC
            h.contains("简答") || h.contains("论述") || h.contains("问答") || h.contains("综合") ->
                PaperQuestionType.SHORT
            else -> null
        }
    }

    /** 标题里的默认单题分值：优先"每题 X 分"，再回退"共 X 分 / 共 Y 题"。 */
    fun parseSectionScore(heading: String): Double {
        PER_QUESTION_SCORE.find(heading)?.let { match ->
            return match.groupValues[1].toDoubleOrNull() ?: 0.0
        }
        val total = TOTAL_SCORE.find(heading)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val count = TOTAL_QUESTION_COUNT.find(heading)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return if (total != null && count != null && count > 0) total / count else 0.0
    }

    /** 是否为答案区标题。 */
    fun isAnswerHeading(line: String): Boolean {
        val heading = normalizeHeading(line)
        return ANSWER_HEADING.matches(heading)
    }

    /**
     * 识别内容标题（章/节/小节）。
     *
     * 支持：
     * - Markdown：`# 第一章 线性表`、`## 1.2 栈和队列`；
     * - 纯文本章节行：`第二章 栈和队列`（要求整行短、无句读）。
     *
     * 题型段落标题（`一、选择题`）与答案区标题（`参考答案`）不算内容标题。
     */
    fun parseContentHeading(line: String, page: Int = 1): PaperHeading? {
        val text = line.trim()
        if (text.isEmpty()) return null
        val markdown = MARKDOWN_HEADING.matchEntire(text)
        if (markdown != null) {
            val level = markdown.groupValues[1].length
            val heading = normalizeHeading(markdown.groupValues[2])
            if (!isUsableContentHeading(heading)) return null
            return PaperHeading(level = level, text = heading, page = page)
        }
        if (SENTENCE_PUNCTUATION.containsMatchIn(text)) return null
        val plain = PLAIN_CHAPTER_HEADING.matchEntire(text) ?: return null
        val heading = normalizeHeading(text)
        if (!isUsableContentHeading(heading)) return null
        return PaperHeading(level = 2, text = heading, page = page)
    }

    private fun isUsableContentHeading(heading: String): Boolean {
        if (heading.isBlank() || heading.length > 40) return false
        if (isSectionHeading(heading) || isAnswerHeading(heading)) return false
        if (heading in IGNORED_HEADINGS) return false
        return true
    }

    /** 是否为"考点：xxx"这类题目元信息行。 */
    fun isExplicitPointLine(line: String): Boolean = EXPLICIT_POINT_LINE.matches(line.trim())

    /** 是否为表格行（DOCX 表格被摊平后使用 ` | ` 分隔单元格）。 */
    fun isTableRow(line: String): Boolean {
        val text = line.trim()
        return text.contains(" | ") && text.count { it == '|' } >= 1
    }

    fun parsePageMarker(line: String): PageMarker? {
        val text = line.trim()
        if (text.isEmpty()) return null
        for ((index, pattern) in PAGE_MARKERS.withIndex()) {
            val match = pattern.matchEntire(text) ?: continue
            if (index == 0) return PageMarker(null)
            val explicit = match.groupValues.getOrNull(1)?.toIntOrNull()
            return PageMarker(explicit)
        }
        return null
    }

    fun isFooterLine(line: String): Boolean {
        val text = line.trim()
        if (text.isEmpty()) return false
        return FOOTER_LINES.any { it.matches(text) }
    }

    fun parseQuestionStart(line: String): QuestionStart? {
        val text = line.trim()
        QUESTION_PAREN_CN.matchEntire(text)?.let { match ->
            return QuestionStart(
                number = match.groupValues[1].toIntOrNull() ?: return null,
                rest = match.groupValues[2].trim(),
                parenthesized = true,
            )
        }
        QUESTION_DOT.matchEntire(text)?.let { match ->
            return QuestionStart(
                number = match.groupValues[1].toIntOrNull() ?: return null,
                rest = match.groupValues[2].trim(),
                parenthesized = false,
            )
        }
        QUESTION_ENUM.matchEntire(text)?.let { match ->
            return QuestionStart(
                number = match.groupValues[1].toIntOrNull() ?: return null,
                rest = match.groupValues[2].trim(),
                parenthesized = false,
            )
        }
        QUESTION_PAREN.matchEntire(text)?.let { match ->
            return QuestionStart(
                number = match.groupValues[1].toIntOrNull() ?: return null,
                rest = match.groupValues[2].trim(),
                parenthesized = false,
            )
        }
        return null
    }

    fun parseOption(line: String): OptionStart? {
        val text = line.trim()
        OPTION_DOT.matchEntire(text)?.let { match ->
            return OptionStart(
                letter = match.groupValues[1].uppercase().first(),
                text = match.groupValues[2].trim(),
            )
        }
        OPTION_SPACE.matchEntire(text)?.let { match ->
            return OptionStart(
                letter = match.groupValues[1].uppercase().first(),
                text = match.groupValues[2].trim(),
            )
        }
        return null
    }

    fun parseInlineAnswer(line: String): InlineAnswer? {
        val text = line.trim()
        val match = INLINE_ANSWER.matchEntire(text) ?: return null
        var content = match.groupValues[1].trim()
        var explanation = ""
        val split = EXPLANATION_SPLIT.find(content)
        if (split != null) {
            explanation = content.substring(split.range.last + 1).trim()
            content = content.substring(0, split.range.first).trim()
        }
        return InlineAnswer(
            answer = normalizeAnswerContent(content),
            explanation = explanation.trim().trim('：', ':'),
        )
    }

    fun parseInlineExplanation(line: String): String? {
        val text = line.trim()
        val match = INLINE_EXPLANATION.matchEntire(text) ?: return null
        return match.groupValues[1].trim().trim('：', ':')
    }

    /** 清洗答案文本：去前缀、去尾部分值。 */
    fun normalizeAnswerContent(raw: String): String {
        var text = raw.trim()
        text = text.removePrefix("【答案】").trim()
        text = Regex("^答案\\s*[:：]\\s*").replace(text, "")
        text = Regex("^答\\s*[:：]\\s*").replace(text, "")
        text = Regex("^(?:reference\\s+)?answer\\s*[:：]\\s*", RegexOption.IGNORE_CASE)
            .replace(text, "")
        text = SCORE_TRAILING.replace(text, "").trim()
        return text.trim()
    }

    /** 去掉题干尾部的分值标记，返回 (题干, 分值)。 */
    fun extractTrailingScore(text: String): Pair<String, Double?> {
        val match = SCORE_TRAILING.find(text) ?: return text to null
        val score = match.groupValues[1].toDoubleOrNull()
        return text.removeRange(match.range).trim() to score
    }

    /** 题干中所有分值标记（用于答案清洗等兼容场景）。 */
    fun findAnyScore(text: String): Double? =
        SCORE_ANY.find(text)?.groupValues?.getOrNull(1)?.toDoubleOrNull()

    fun cleanOptionText(raw: String): String {
        var text = raw.trim()
        text = text.removeSurrounding("**").trim()
        text = OPTION_PREFIX.replace(text, "")
        return text.trim()
    }

    fun optionDisplay(letter: Char, optionText: String): String {
        val cleaned = cleanOptionText(optionText)
        return "$letter. $cleaned"
    }

    fun countBlanks(stem: String): Int {
        val underscores = BLANK.findAll(stem).count()
        val emptyParens = EMPTY_PAREN.findAll(stem).count()
        return underscores + emptyParens
    }

    /** 可见字符长度（不含空白）。 */
    fun visibleLength(text: String): Int = text.count { !it.isWhitespace() }

    /** 是否像结构行，用于阻止"选项折行"误吞下一题/下一段。 */
    fun looksLikeStructuralLine(line: String): Boolean {
        val text = line.trim()
        if (text.isEmpty()) return true
        if (isSectionHeading(text)) return true
        if (isAnswerHeading(text)) return true
        if (parseQuestionStart(text) != null) return true
        if (parseOption(text) != null) return true
        if (isFooterLine(text)) return true
        return false
    }

    private val IGNORED_HEADINGS = setOf(
        "试卷",
        "试题",
        "题目",
        "考试试卷",
        "参考答案",
        "答案",
        "目录",
        "附录",
    )
}
