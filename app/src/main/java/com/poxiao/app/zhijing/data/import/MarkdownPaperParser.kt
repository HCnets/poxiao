package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.domain.paper.ExamType
import com.poxiao.app.zhijing.domain.paper.SourceType

/**
 * Markdown / TXT 试卷解析入口。
 *
 * 流程：
 * 1. 归一化换行与空白；
 * 2. 抽取标题与元信息（课程/年份/类型/来源/许可/链接）；
 * 3. 识别页标记并过滤页眉页脚；
 * 4. 切出"参考答案"区；
 * 5. 题干交给 [QuestionSegmenter]，答案交给 [AnswerBinder]。
 *
 * 本解析器**不建题目对象**，只产出结构化中间结果，便于单测与后续人工修正。
 */

/** 试卷元信息。 */
data class PaperMeta(
    val title: String,
    val courseName: String,
    val year: Int?,
    val examType: ExamType,
    val sourceType: SourceType,
    val license: String,
    val sourceUrl: String,
    val warnings: List<String> = emptyList(),
)

/** 解析中间结果。 */
data class ParsedPaper(
    val meta: PaperMeta,
    val blocks: List<QuestionBlock>,
    val answers: List<AnswerEntry>,
    val answerSectionFound: Boolean,
    val warnings: List<String>,
    val pageCount: Int,
    /** 内容标题（章/节/小节），供无大纲时的自动考点归纳。 */
    val headings: List<PaperHeading> = emptyList(),
)

class MarkdownPaperParser {

    fun parse(text: String, fallbackTitle: String = DEFAULT_TITLE): ParsedPaper {
        val normalized = PaperMarkup.normalizeText(text)
        if (normalized.isBlank()) {
            return ParsedPaper(
                meta = PaperMeta(
                    title = safeTitle(fallbackTitle),
                    courseName = UNKNOWN_COURSE,
                    year = null,
                    examType = ExamType.OTHER,
                    sourceType = SourceType.SELF_BUILT,
                    license = "",
                    sourceUrl = "",
                    warnings = listOf("empty_text", "course_name_missing", "year_missing"),
                ),
                blocks = emptyList(),
                answers = emptyList(),
                answerSectionFound = false,
                warnings = listOf("empty_text", "no_questions", "answer_section_missing"),
                pageCount = 0,
            )
        }

        val (pageLines, pageCount) = buildPageLines(normalized)
        val (meta, contentLines) = extractMeta(pageLines, fallbackTitle)
        val answerHeadingIndex = contentLines.indexOfFirst { PaperMarkup.isAnswerHeading(it.text) }
        val answerSectionFound = answerHeadingIndex >= 0
        val bodyLines = if (answerSectionFound) {
            contentLines.subList(0, answerHeadingIndex)
        } else {
            contentLines
        }
        val answerLines = if (answerSectionFound) {
            contentLines.subList(answerHeadingIndex + 1, contentLines.size)
        } else {
            emptyList()
        }

        val segment = QuestionSegmenter().segment(bodyLines)
        val answers = AnswerBinder().parseEntries(answerLines)

        val warnings = buildList {
            addAll(meta.warnings)
            addAll(segment.warnings)
            if (!answerSectionFound) add("answer_section_missing")
            if (answers.isEmpty() && answerSectionFound) add("answer_entries_empty")
        }.distinct()

        return ParsedPaper(
            meta = meta,
            blocks = segment.blocks,
            answers = answers,
            answerSectionFound = answerSectionFound,
            warnings = warnings,
            pageCount = pageCount,
            headings = segment.headings,
        )
    }

    // ---------------------------------------------------------------------
    // 页处理
    // ---------------------------------------------------------------------

    private fun buildPageLines(text: String): Pair<List<PageLine>, Int> {
        val prepared = text.replace("\u000C", "\n[[PAGE]]\n")
        var page = 1
        val lines = mutableListOf<PageLine>()
        for (raw in prepared.split('\n')) {
            val marker = PaperMarkup.parsePageMarker(raw)
            if (marker != null) {
                page = marker.explicitPage ?: (page + 1)
                continue
            }
            if (PaperMarkup.isFooterLine(raw)) continue
            lines += PageLine(text = raw, page = page)
        }

        // 重复 3 次以上的短行视为页眉/页脚；题干、选项、段落标题不参与统计。
        val counts = lines
            .map { it.text.trim() }
            .filter { candidate ->
                candidate.length in 2..60 &&
                    !PaperMarkup.looksLikeStructuralLine(candidate) &&
                    !candidate.contains("？") &&
                    !candidate.contains("?") &&
                    !candidate.contains("____")
            }
            .groupingBy { it }
            .eachCount()
        val repeated = counts.filterValues { it >= 3 }.keys
        val filtered = if (repeated.isEmpty()) {
            lines
        } else {
            lines.filter { it.text.trim() !in repeated }
        }
        val maxPage = maxOf(page, filtered.maxOfOrNull { it.page } ?: page)
        return filtered to maxPage
    }

    // ---------------------------------------------------------------------
    // 元信息
    // ---------------------------------------------------------------------

    private fun extractMeta(lines: List<PageLine>, fallbackTitle: String): Pair<PaperMeta, List<PageLine>> {
        var title: String? = null
        var courseName: String? = null
        var year: Int? = null
        var examType: ExamType? = null
        var sourceType: SourceType? = null
        var license = ""
        var sourceUrl = ""
        val consumed = BooleanArray(lines.size)

        val limit = minOf(lines.size, 80)
        for (index in 0 until limit) {
            val raw = lines[index].text
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (PaperMarkup.isSectionHeading(line) ||
                PaperMarkup.isAnswerHeading(line) ||
                PaperMarkup.parseQuestionStart(line) != null
            ) {
                break
            }

            val metaMatch = META_LINE.matchEntire(line)
            if (metaMatch != null) {
                val key = metaMatch.groupValues[1]
                val value = metaMatch.groupValues[2].trim()
                consumed[index] = true
                when (key) {
                    "课程", "科目" -> courseName = cleanCourse(value)
                    "年份", "考试年份" -> year = YEAR.find(value)?.value?.toIntOrNull()
                    "学年", "学期" -> Unit
                    "类型", "考试类型" -> examType = examTypeOf(value)
                    "来源", "来源类型" -> sourceType = sourceTypeOf(value)
                    "来源链接", "链接", "网址", "URL" -> sourceUrl = value
                    "许可" -> {
                        val maybeSource = sourceTypeOf(value)
                        if (maybeSource != null) sourceType = maybeSource
                        license = value
                    }
                    "授权" -> {
                        val maybeSource = sourceTypeOf(value)
                        if (maybeSource != null) sourceType = maybeSource else license = value
                    }
                }
                continue
            }

            if (title == null && looksLikeTitle(line)) {
                title = cleanTitle(line)
                consumed[index] = true
            }
        }

        val remaining = lines.filterIndexed { index, _ -> !consumed[index] }
        val resolvedTitle = title ?: fallbackTitleOf(remaining, fallbackTitle)
        val resolvedCourse = courseName
            ?: COURSE_IN_TITLE.find(resolvedTitle)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
            ?: UNKNOWN_COURSE
        val resolvedYear = year ?: YEAR.find(resolvedTitle)?.value?.toIntOrNull()
        val resolvedType = examType ?: examTypeOf(resolvedTitle)

        val warnings = buildList {
            if (title == null) add("title_missing")
            if (resolvedCourse == UNKNOWN_COURSE) add("course_name_missing")
            if (resolvedYear == null) add("year_missing")
        }
        val meta = PaperMeta(
            title = resolvedTitle,
            courseName = resolvedCourse,
            year = resolvedYear,
            examType = resolvedType,
            sourceType = sourceType ?: SourceType.SELF_BUILT,
            license = license,
            sourceUrl = sourceUrl,
            warnings = warnings,
        )
        return meta to remaining
    }

    private fun looksLikeTitle(line: String): Boolean {
        // 一级标题才是试卷标题；`## 第一章 ...` 属于内容标题，不能被当作标题吞掉。
        if (TITLE_HEADING.matches(line.trim())) return true
        if (line.contains("试卷") && !line.contains("：") && !line.contains(":")) return true
        return false
    }

    private fun fallbackTitleOf(lines: List<PageLine>, fallbackTitle: String): String {
        val fromBody = lines.asSequence()
            .map { it.text.trim() }
            .firstOrNull { it.contains("试卷") && !it.contains("：") && !it.contains(":") }
        return cleanTitle(fromBody ?: fallbackTitle)
    }

    private fun cleanTitle(line: String): String {
        var text = line.trim().trimStart('#').trim()
        if (text.startsWith("**") && text.endsWith("**") && text.length >= 4) {
            text = text.removeSurrounding("**").trim()
        }
        return text.ifBlank { DEFAULT_TITLE }
    }

    private fun cleanCourse(value: String): String =
        value.trim().trim('《', '》').trim().ifBlank { UNKNOWN_COURSE }

    private fun safeTitle(fallback: String): String =
        cleanTitle(fallback)

    private fun examTypeOf(value: String): ExamType = when {
        value.contains("期中") -> ExamType.MIDTERM
        value.contains("期末") -> ExamType.FINAL
        value.contains("小测") || value.contains("随堂") || value.contains("测验") ||
            value.contains("月考") || value.contains("周测") -> ExamType.QUIZ
        else -> ExamType.OTHER
    }

    private fun sourceTypeOf(value: String): SourceType? = when {
        value.contains("授权") || value.contains("教师") -> SourceType.AUTHORIZED
        value.contains("公开") || value.contains("公共") || value.contains("网络") -> SourceType.PUBLIC
        value.contains("自建") || value.contains("自制") || value.contains("仿真") -> SourceType.SELF_BUILT
        else -> null
    }

    companion object {
        const val DEFAULT_TITLE: String = "未命名试卷"
        const val UNKNOWN_COURSE: String = "未分类"

        private val META_LINE = Regex(
            "^\\s*(?:[-*]\\s*)?(课程|科目|年份|考试年份|学年|学期|考试类型|类型|来源类型|来源链接|来源|许可|授权|链接|网址|URL)\\s*[:：]\\s*(.*)$",
            RegexOption.IGNORE_CASE,
        )
        private val YEAR = Regex("(?:19|20)\\d{2}")
        private val COURSE_IN_TITLE = Regex("《([^》]{1,40})》")
        private val TITLE_HEADING = Regex("^#\\s+\\S.*$")
    }
}
