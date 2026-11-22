package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperTextNormalizer
import com.poxiao.app.zhijing.domain.paper.QuestionTag
import java.security.MessageDigest

/**
 * 无大纲时的自动考点归纳（D2）。
 *
 * 当用户自己上传试卷、没有课程大纲时，从三个确定性来源派生考点：
 * 1. **内容标题**（`## 第一章 线性表`、`## 1.2 栈和队列`、纯文本 `第二章 栈和队列`）→ 章节级标签；
 * 2. **题干/选项中的重复术语**（CJK 2–4 gram + 英文词，按文档频率筛选并做子串归并）→ 主题标签；
 * 3. **显式考点行**（`考点：线性表`）→ 高置信标签。
 *
 * 产出：
 * - 稳定的 [KnowledgeTag] id（course + name 的 SHA-256 前缀），重复导入不会产生新 id；
 * - aliases 包含标题原文/去空格变体，供后续匹配；
 * - [QuestionTag] 的 `source` 明确记录 `auto_heading` / `auto_term` / `auto_explicit` / `syllabus`；
 * - 结构匹配（题目位于某章标题下）即使题干没有出现考点词，也会以 0.58–0.68 的置信度标注，
 *   保证"结构良好的用户文件"覆盖不为空。
 */
data class AutoTagResult(
    val tags: List<KnowledgeTag>,
    val matches: Map<String, List<TagMatch>>,
    val questionTags: List<QuestionTag>,
    val warnings: List<String> = emptyList(),
) {
    val tagCount: Int
        get() = tags.size

    val taggedQuestionCount: Int
        get() = matches.size
}

class AutoTagDeriver(
    private val tagger: PaperTagger = PaperTagger(),
    private val maxHeadingTags: Int = 16,
    private val maxTermTags: Int = 16,
    private val minTermDocumentFrequency: Int = 2,
    private val topK: Int = 3,
) {

    fun derive(
        questions: List<PaperQuestion>,
        courseName: String,
        headings: List<PaperHeading> = emptyList(),
        syllabus: List<KnowledgeTag> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): AutoTagResult {
        if (questions.isEmpty()) {
            return AutoTagResult(emptyList(), emptyMap(), emptyList(), listOf("auto_tag_no_questions"))
        }
        val resolvedCourse = courseName.ifBlank { UNKNOWN_COURSE }
        val derived = LinkedHashMap<String, DerivedTag>()
        val warnings = mutableListOf<String>()

        deriveHeadingTags(headings, resolvedCourse, now, derived)
        deriveTermTags(questions, resolvedCourse, now, derived)

        // 显式"考点：xxx"行最高优先
        deriveExplicitPoints(questions, resolvedCourse, now, derived)

        val syllabusIndex = buildSyllabusIndex(syllabus, resolvedCourse)
        val merged = mergeWithSyllabus(derived, syllabusIndex)
        if (merged.isEmpty()) {
            warnings += "auto_tag_empty"
            return AutoTagResult(emptyList(), emptyMap(), emptyList(), warnings)
        }

        val tags = merged.map { it.tag }
            .distinctBy { it.id }
            .sortedWith(compareBy<KnowledgeTag> { it.chapter }.thenBy { it.name })
        val provenance = merged.associate { it.tag.id to it.source }
        val structural = structuralMatches(questions, merged)

        val textMatches = tagger.match(
            questions = questions,
            courseName = resolvedCourse,
            candidates = tags,
            topK = topK,
            minConfidence = 0.16,
            source = "auto_term",
        ).mapValues { (_, matches) ->
            matches.map { match ->
                match.copy(source = provenance[match.tagId] ?: "auto_term")
            }
        }

        val mergedMatches = LinkedHashMap<String, List<TagMatch>>()
        for (question in questions) {
            val byTag = LinkedHashMap<String, TagMatch>()
            val candidates = structural[question.id].orEmpty() + textMatches[question.id].orEmpty()
            for (candidate in candidates) {
                if (candidate.tagId !in provenance) continue
                val existing = byTag[candidate.tagId]
                if (existing == null ||
                    candidate.confidence > existing.confidence ||
                    (candidate.confidence == existing.confidence && existing.source != "auto_heading")
                ) {
                    byTag[candidate.tagId] = candidate
                }
            }
            if (byTag.isNotEmpty()) {
                mergedMatches[question.id] = byTag.values
                    .sortedWith(
                        compareByDescending<TagMatch> { it.confidence }
                            .thenByDescending { it.matchedKeywords.size }
                            .thenBy { it.tagId },
                    )
                    .take(topK)
            }
        }

        val questionTags = mergedMatches.flatMap { (questionId, matches) ->
            matches.map { match ->
                QuestionTag(
                    questionId = questionId,
                    tagId = match.tagId,
                    confidence = match.confidence.coerceIn(0.0, 1.0),
                    source = match.source,
                )
            }
        }
        warnings += "auto_tags:${tags.size}"
        warnings += "auto_tagged_questions:${mergedMatches.size}"
        val untagged = questions.size - mergedMatches.size
        if (untagged > 0) warnings += "auto_untagged_questions:$untagged"
        return AutoTagResult(
            tags = tags,
            matches = mergedMatches,
            questionTags = questionTags,
            warnings = warnings,
        )
    }

    // ---------------------------------------------------------------------
    // 标题标签
    // ---------------------------------------------------------------------

    private fun deriveHeadingTags(
        headings: List<PaperHeading>,
        courseName: String,
        now: Long,
        out: MutableMap<String, DerivedTag>,
    ) {
        val stack = mutableListOf<PaperHeading>()
        for (heading in headings) {
            while (stack.isNotEmpty() && stack.last().level >= heading.level) {
                stack.removeAt(stack.lastIndex)
            }
            stack += heading
            val name = cleanHeadingName(heading.text)
            if (!isUsableTagName(name)) continue
            val chapterHeading = stack.lastOrNull { it.level <= 2 } ?: heading
            val chapter = PaperMarkup.normalizeHeading(chapterHeading.text)
                .take(40)
                .ifBlank { AUTO_CHAPTER }
            val key = PaperTextNormalizer.comparisonKey(name)
            val structuralKeys = setOf(
                PaperTextNormalizer.comparisonKey(heading.text),
                key,
            ).filter { it.isNotEmpty() }.toSet()
            val existing = out[key]
            if (existing != null) {
                out[key] = existing.copy(structuralKeys = existing.structuralKeys + structuralKeys)
                continue
            }
            if (out.size >= maxHeadingTags) continue
            val tag = KnowledgeTag(
                id = stableTagId(courseName, name),
                courseName = courseName,
                chapter = chapter,
                name = name,
                aliases = headingAliases(heading.text, name),
                weight = 1.0 + (4 - heading.level.coerceIn(1, 4)) * 0.15,
                syllabusRef = "auto:heading:${heading.page}",
                createdAt = now,
            )
            out[key] = DerivedTag(
                tag = tag,
                source = "auto_heading",
                structuralKeys = structuralKeys,
                order = out.size,
            )
        }
    }

    // ---------------------------------------------------------------------
    // 术语标签
    // ---------------------------------------------------------------------

    private fun deriveTermTags(
        questions: List<PaperQuestion>,
        courseName: String,
        now: Long,
        out: MutableMap<String, DerivedTag>,
    ) {
        if (out.size >= maxHeadingTags + maxTermTags) return
        val documentFrequency = LinkedHashMap<String, Int>()
        val display = LinkedHashMap<String, String>()
        for (question in questions) {
            val text = buildQuestionText(question)
            val grams = ngrams(text)
            for (gram in grams) {
                val key = PaperTextNormalizer.comparisonKey(gram)
                if (key.isEmpty()) continue
                documentFrequency[key] = (documentFrequency[key] ?: 0) + 1
                display.putIfAbsent(key, gram)
            }
        }
        val candidates = documentFrequency.mapNotNull { (key, df) ->
            val term = display[key] ?: return@mapNotNull null
            if (df < minTermDocumentFrequency) return@mapNotNull null
            if (!isUsableTerm(term)) return@mapNotNull null
            TermCandidate(term = term, key = key, documentFrequency = df)
        }.sortedWith(
            compareByDescending<TermCandidate> { it.term.length }
                .thenByDescending { it.documentFrequency }
                .thenBy { it.key },
        )
        val selected = mutableListOf<TermCandidate>()
        for (candidate in candidates) {
            if (selected.any { it.term.contains(candidate.term) }) continue
            selected += candidate
            if (selected.size >= maxTermTags) break
        }
        for (candidate in selected) {
            if (out.containsKey(candidate.key)) continue
            if (out.size >= maxHeadingTags + maxTermTags) break
            val tag = KnowledgeTag(
                id = stableTagId(courseName, candidate.term),
                courseName = courseName,
                chapter = AUTO_CHAPTER,
                name = candidate.term,
                aliases = listOf(candidate.term.lowercase())
                    .filter { it != candidate.term }
                    .distinct(),
                weight = 1.0 + minOf(candidate.documentFrequency, 6) * 0.1,
                syllabusRef = "auto:term:df=${candidate.documentFrequency}",
                createdAt = now,
            )
            out[candidate.key] = DerivedTag(
                tag = tag,
                source = "auto_term",
                structuralKeys = emptySet(),
                order = out.size,
            )
        }
    }

    // ---------------------------------------------------------------------
    // 显式考点行
    // ---------------------------------------------------------------------

    private fun deriveExplicitPoints(
        questions: List<PaperQuestion>,
        courseName: String,
        now: Long,
        out: MutableMap<String, DerivedTag>,
    ) {
        for (question in questions) {
            for (match in EXPLICIT_POINT.findAll(question.stem)) {
                val name = match.groupValues[1].trim()
                    .trim('。', '，', '；', ';', '：', ':', '、')
                if (!isUsableTagName(name)) continue
                val key = PaperTextNormalizer.comparisonKey(name)
                if (out.containsKey(key)) {
                    val existing = out.getValue(key)
                    out[key] = existing.copy(source = "auto_explicit")
                    continue
                }
                if (out.size >= maxHeadingTags + maxTermTags) return
                val tag = KnowledgeTag(
                    id = stableTagId(courseName, name),
                    courseName = courseName,
                    chapter = AUTO_CHAPTER,
                    name = name,
                    aliases = emptyList(),
                    weight = 1.3,
                    syllabusRef = "auto:explicit",
                    createdAt = now,
                )
                out[key] = DerivedTag(
                    tag = tag,
                    source = "auto_explicit",
                    structuralKeys = setOf(key),
                    order = out.size,
                )
            }
        }
    }

    // ---------------------------------------------------------------------
    // 大纲合并 / 结构匹配
    // ---------------------------------------------------------------------

    private fun buildSyllabusIndex(
        syllabus: List<KnowledgeTag>,
        courseName: String,
    ): Map<String, KnowledgeTag> {
        if (syllabus.isEmpty()) return emptyMap()
        val index = LinkedHashMap<String, KnowledgeTag>()
        for (tag in syllabus) {
            if (tag.courseName.isNotBlank() && tag.courseName != courseName) continue
            index.putIfAbsent(PaperTextNormalizer.comparisonKey(tag.name), tag)
            for (alias in tag.aliases) {
                index.putIfAbsent(PaperTextNormalizer.comparisonKey(alias), tag)
            }
        }
        return index
    }

    private fun mergeWithSyllabus(
        derived: Map<String, DerivedTag>,
        syllabusIndex: Map<String, KnowledgeTag>,
    ): List<DerivedTag> {
        val merged = LinkedHashMap<String, DerivedTag>()
        for ((key, item) in derived) {
            val syllabusTag = syllabusIndex[key]
                ?: syllabusIndex[PaperTextNormalizer.comparisonKey(item.tag.name)]
            if (syllabusTag != null) {
                merged.putIfAbsent(
                    syllabusTag.id,
                    item.copy(
                        tag = syllabusTag,
                        source = if (item.source == "auto_heading") "syllabus" else item.source,
                        structuralKeys = item.structuralKeys + PaperTextNormalizer.comparisonKey(item.tag.name),
                    ),
                )
            } else {
                merged.putIfAbsent(item.tag.id, item)
            }
        }
        return merged.values.sortedBy { it.order }
    }

    private fun structuralMatches(
        questions: List<PaperQuestion>,
        tags: List<DerivedTag>,
    ): Map<String, List<TagMatch>> {
        val keyToTag = LinkedHashMap<String, DerivedTag>()
        for (item in tags) {
            for (key in item.structuralKeys) {
                keyToTag.putIfAbsent(key, item)
            }
        }
        if (keyToTag.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, List<TagMatch>>()
        for (question in questions) {
            if (question.headingPath.isEmpty()) continue
            val byTag = LinkedHashMap<String, TagMatch>()
            for ((depth, heading) in question.headingPath.withIndex()) {
                val item = keyToTag[PaperTextNormalizer.comparisonKey(heading)] ?: continue
                val confidence = if (depth == question.headingPath.lastIndex) 0.68 else 0.58
                val match = TagMatch(
                    tagId = item.tag.id,
                    tagName = item.tag.name,
                    confidence = confidence,
                    matchedKeywords = listOf(heading),
                    score = confidence,
                    source = "auto_heading",
                )
                val existing = byTag[item.tag.id]
                if (existing == null || match.confidence > existing.confidence) {
                    byTag[item.tag.id] = match
                }
            }
            if (byTag.isNotEmpty()) result[question.id] = byTag.values.toList()
        }
        return result
    }

    // ---------------------------------------------------------------------
    // 文本工具
    // ---------------------------------------------------------------------

    private fun buildQuestionText(question: PaperQuestion): String = buildString {
        append(question.stem)
        if (question.options.isNotEmpty()) {
            append(' ')
            append(question.options.joinToString(" "))
        }
    }

    private fun ngrams(text: String): Set<String> {
        val normalized = PaperTextNormalizer.toHalfWidth(text)
        val out = LinkedHashSet<String>()
        for (run in CJK_RUN.findAll(normalized)) {
            val value = run.value
            if (value.length < 2) continue
            val max = minOf(4, value.length)
            for (size in 2..max) {
                for (start in 0..value.length - size) {
                    out += value.substring(start, start + size)
                }
            }
        }
        for (word in ASCII_WORD.findAll(normalized)) {
            if (word.value.length >= 3) out += word.value.lowercase()
        }
        return out
    }

    private fun isUsableTerm(term: String): Boolean {
        if (term.length !in 2..10) return false
        if (term.all { it.isDigit() }) return false
        if (term.any { it in BAD_BOUNDARIES }) return false
        if (term in STOP_TERMS) return false
        if (STOP_FRAGMENTS.any { term.contains(it) }) return false
        return true
    }

    private fun isUsableTagName(name: String): Boolean {
        if (name.length !in 2..24) return false
        if (name in STOP_TERMS) return false
        if (name.contains("试卷") || name.contains("答案") || name.contains("题号")) return false
        if (name.all { it.isDigit() || it.isWhitespace() }) return false
        return true
    }

    private fun cleanHeadingName(raw: String): String {
        var text = PaperMarkup.normalizeHeading(raw)
        text = CHAPTER_PREFIX.replace(text, "")
        text = NUMBER_PREFIX.replace(text, "")
        text = PAREN_PREFIX.replace(text, "")
        text = text.trim(' ', '、', '，', '。', '：', ':', '-', '—')
        return text
    }

    private fun headingAliases(raw: String, name: String): List<String> {
        val normalizedRaw = PaperMarkup.normalizeHeading(raw).take(40)
        val noSpace = name.replace(" ", "")
        return buildList {
            if (normalizedRaw != name) add(normalizedRaw)
            if (noSpace != name) add(noSpace)
        }.filter { it.isNotBlank() && it != name }.distinct()
    }

    private fun stableTagId(courseName: String, name: String): String {
        val raw = "${courseName.trim()}|${PaperTextNormalizer.comparisonKey(name)}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val builder = StringBuilder(12)
        for (index in 0 until 6) {
            builder.append(HEX[(digest[index].toInt() ushr 4) and 0x0F])
            builder.append(HEX[digest[index].toInt() and 0x0F])
        }
        return "tag_auto_$builder"
    }

    private data class DerivedTag(
        val tag: KnowledgeTag,
        val source: String,
        val structuralKeys: Set<String>,
        val order: Int,
    )

    private data class TermCandidate(
        val term: String,
        val key: String,
        val documentFrequency: Int,
    )

    companion object {
        const val AUTO_CHAPTER: String = "自动归纳"
        private const val UNKNOWN_COURSE = "未分类"
        private val HEX = "0123456789abcdef".toCharArray()
        private val CJK_RUN = Regex("[\\u4e00-\\u9fff]+")
        private val ASCII_WORD = Regex("[A-Za-z][A-Za-z0-9_+-]{2,}")
        private val CHAPTER_PREFIX = Regex("^第\\s*[一二三四五六七八九十百零〇\\d]{1,4}\\s*[章篇单元]\\s*")
        private val NUMBER_PREFIX = Regex("^\\d+(?:\\.\\d+)*\\s*[、.．:：]?\\s*")
        private val PAREN_PREFIX = Regex("^[（(][^)）]{1,6}[)）]\\s*")
        private val EXPLICIT_POINT = Regex("(?:考点|知识点|考查点)\\s*[:：]\\s*([^\\n，。；;]{1,24})")

        private val BAD_BOUNDARIES = setOf(
            '的', '了', '和', '与', '在', '是', '有', '为', '把', '被', '从', '到', '对',
            '中', '上', '下', '时', '得', '地', '着', '过', '并', '就', '都', '而', '及',
            '其', '之', '或', '且', '等', '个', '种', '项', '者',
        )

        private val STOP_TERMS = setOf(
            "下列", "以下", "关于", "说法", "正确", "错误", "选项", "答案", "分值",
            "题目", "试卷", "考试", "课程", "已知", "求解", "计算", "分析", "说明",
            "简述", "选择", "填空", "判断", "证明", "的是", "哪些", "哪个", "哪一",
            "什么", "如何", "为什么", "是否", "可以", "应该", "属于", "包括", "主要",
            "基本", "一般", "通常", "描述", "叙述", "含义", "概念", "定义", "特点",
            "性质", "方法", "过程", "结果", "问题", "要求", "给出", "写出", "画出",
            "理由", "其中", "然后", "此时", "如果", "因为", "所以", "因此", "例如",
            "如图", "表格", "公式", "上述", "该项", "一项", "两项", "三项", "四项",
            "选择题", "填空题", "判断题", "计算题", "证明题", "简答题", "算法设计",
            "时间复杂度", "空间复杂度", "单项选择题", "多项选择题",
        )

        private val STOP_FRAGMENTS = listOf(
            "下列", "以下", "关于", "说法", "正确", "错误", "选项", "答案", "分值",
            "什么", "哪一", "哪些", "的是", "可以", "应该", "是否", "通常", "一般",
            "基本", "主要", "如图", "上述", "此时",
        )
    }
}
