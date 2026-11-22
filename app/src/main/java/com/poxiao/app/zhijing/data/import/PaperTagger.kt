package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import kotlin.math.exp

/**
 * 考点标注（规则版）。
 *
 * 11/23 范围：
 * - 只做本地规则匹配，不联网、不调用模型；
 * - 课程大纲（509 个知识文件）由调用方转成 [KnowledgeTag] 列表传入；
 * - 匹配字段：题干 + 选项 + 解析（不含题型段落，避免"选择题"这种词污染）；
 * - 命中多个同义词按次数累计，输出 topK，confidence 用饱和函数归一到 0..1。
 *
 * [PaperTagLlm] 只保留接口，网络实现由后续批次补充；不得在导入主流程里同步阻塞。
 */

data class TagMatch(
    val tagId: String,
    val tagName: String,
    val confidence: Double,
    val matchedKeywords: List<String>,
    val score: Double,
    /** 标注来源：rule / auto_heading / auto_term。 */
    val source: String = "rule",
)

interface PaperTagLlm {
    fun suggest(request: TagSuggestionRequest): List<TagSuggestion>
}

data class TagSuggestionRequest(
    val courseName: String,
    val stem: String,
    val candidateTagNames: List<String>,
)

data class TagSuggestion(
    val tagName: String,
    val confidence: Double,
)

/** 占位实现：不发网络请求，返回空建议。 */
object NoopPaperTagLlm : PaperTagLlm {
    override fun suggest(request: TagSuggestionRequest): List<TagSuggestion> = emptyList()
}

class PaperTagger {

    fun tag(
        questions: List<PaperQuestion>,
        courseName: String,
        syllabus: List<KnowledgeTag>,
        topK: Int = 3,
        minConfidence: Double = 0.15,
    ): Map<String, List<TagMatch>> {
        if (questions.isEmpty() || syllabus.isEmpty()) return emptyMap()
        val candidates = syllabus.filter { tag ->
            tag.courseName.isBlank() || tag.courseName == courseName
        }
        return match(questions, courseName, candidates, topK, minConfidence)
    }

    /**
     * 用给定候选标签匹配题目。
     *
     * 供 [tag]（大纲标签）与 [AutoTagDeriver]（自动派生标签）共用，避免两套评分逻辑漂移。
     */
    fun match(
        questions: List<PaperQuestion>,
        courseName: String,
        candidates: List<KnowledgeTag>,
        topK: Int = 3,
        minConfidence: Double = 0.15,
        source: String = "rule",
    ): Map<String, List<TagMatch>> {
        if (questions.isEmpty() || candidates.isEmpty() || topK <= 0) return emptyMap()
        val filtered = candidates.filter { tag ->
            tag.courseName.isBlank() || tag.courseName == courseName
        }
        if (filtered.isEmpty()) return emptyMap()

        val result = LinkedHashMap<String, List<TagMatch>>()
        for (question in questions) {
            val text = buildSearchText(question).lowercase()
            if (text.isBlank()) continue
            val matches = filtered.mapNotNull { tag -> scoreTag(tag, text, source) }
                .filter { it.confidence >= minConfidence }
                .sortedWith(
                    compareByDescending<TagMatch> { it.confidence }
                        .thenByDescending { it.matchedKeywords.size }
                        .thenBy { it.tagId },
                )
                .take(topK)
            if (matches.isNotEmpty()) result[question.id] = matches
        }
        return result
    }

    private fun buildSearchText(question: PaperQuestion): String {
        val builder = StringBuilder(question.stem)
        if (question.options.isNotEmpty()) {
            builder.append(' ')
            builder.append(question.options.joinToString(" "))
        }
        if (question.explanation.isNotBlank()) {
            builder.append(' ')
            builder.append(question.explanation)
        }
        return builder.toString()
    }

    private fun scoreTag(tag: KnowledgeTag, text: String, source: String): TagMatch? {
        val keywords = (listOf(tag.name) + tag.aliases)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (keywords.isEmpty()) return null

        var score = 0.0
        val hits = mutableListOf<String>()
        for (keyword in keywords) {
            val normalized = keyword.lowercase()
            val count = countOccurrences(text, normalized)
            if (count <= 0) continue
            hits += keyword
            val lengthFactor = if (normalized.length <= 1) 0.8 else 1.0 + minOf(normalized.length, 8) * 0.15
            score += count * lengthFactor
        }
        if (score <= 0.0) return null
        val weighted = score * tag.weight
        return TagMatch(
            tagId = tag.id,
            tagName = tag.name,
            confidence = confidenceOf(weighted),
            matchedKeywords = hits,
            score = weighted,
            source = source,
        )
    }

    private fun countOccurrences(text: String, keyword: String): Int {
        if (keyword.isEmpty()) return 0
        var count = 0
        var index = text.indexOf(keyword)
        while (index >= 0) {
            count++
            index = text.indexOf(keyword, index + keyword.length)
        }
        return count
    }

    private fun confidenceOf(score: Double): Double {
        val value = 1.0 - exp(-score / 4.0)
        return value.coerceIn(0.0, 1.0)
    }
}

/** 课程大纲装载接口：509 个知识文件由调用方解析后转成标签。 */
fun interface SyllabusSource {
    fun load(courseName: String): List<KnowledgeTag>
}

/** 内存大纲：用于测试与种子数据。 */
class InMemorySyllabusSource(
    private val tags: List<KnowledgeTag>,
) : SyllabusSource {
    override fun load(courseName: String): List<KnowledgeTag> =
        tags.filter { it.courseName.isBlank() || it.courseName == courseName }
}
