package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import kotlin.math.max
import kotlin.math.min

/**
 * 规则式知识卡抽取器。
 *
 * 为什么先规则、后 LLM：
 * - 规则可离线、零成本、零幻觉、可单测；
 * - 每张卡都能回指原文，满足"出处可追溯"；
 * - LLM 只作为后续增强（改写标题/生成干扰项），且必须过 [QuestionVerifier]。
 *
 * 抽取策略：
 * 1. 规范化文本，按行与句号/分号切句；
 * 2. 识别定义句、定理/公式句、步骤/方法句、结论句；
 * 3. 打分、去重、取前 N（5–12）；
 * 4. 每张卡保留原文区间，供 UI 回跳与题目校验。
 */
class KnowledgeCardExtractor {

    data class NoteInput(
        val noteId: String,
        val courseName: String,
        val noteTitle: String,
        val content: String,
        val chapter: String? = null,
    )

    fun extract(note: NoteInput, now: Long = System.currentTimeMillis()): List<KnowledgeCard> {
        val text = normalize(note.content)
        if (text.isBlank()) return emptyList()

        val sentences = splitSentences(text)
        if (sentences.isEmpty()) return emptyList()

        val candidates = sentences
            .mapNotNull { toCandidate(it, text) }
            .sortedWith(compareByDescending<SentenceCandidate> { it.score }
                .thenBy { it.start })
            .fold(mutableListOf<SentenceCandidate>()) { acc, candidate ->
                if (acc.none { similarity(it.normalized, candidate.normalized) >= DUP_THRESHOLD }) {
                    acc += candidate
                }
                acc
            }

        if (candidates.isEmpty()) return emptyList()

        val targetCount = (sentences.size / 8).coerceIn(MIN_CARDS, MAX_CARDS)
        return candidates.take(targetCount).mapIndexed { index, c ->
            KnowledgeCard(
                id = stableId(note.noteId, index, c.start),
                noteId = note.noteId,
                courseName = note.courseName,
                chapter = note.chapter ?: c.heading,
                title = c.title,
                summary = c.text.take(SUMMARY_LIMIT),
                sourceExcerpt = c.text,
                sourceStart = c.start,
                sourceEnd = c.end,
                importance = c.importance,
                difficulty = c.difficulty,
                tags = c.tags,
                createdAt = now,
            )
        }
    }

    /** 调试用：返回每个句子及其候选分数，便于定位抽取问题。 */
    fun debugExplain(content: String): List<String> {
        val text = normalize(content)
        return splitSentences(text).map { sentence ->
            val c = toCandidate(sentence, text)
            "TEXT=${sentence.text.take(40)} | SCORE=${c?.score} | TERM=${c?.title}"
        }
    }

    /** 规范化：统一换行、去不可见字符、压缩空行。 */
    fun normalize(raw: String): String {
        return raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00A0', ' ')
            .replace('\u3000', ' ')
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    // ---- 内部实现 ----

    private data class Sentence(
        val text: String,
        val start: Int,
        val end: Int,
        val heading: String?,
    )

    private data class SentenceCandidate(
        val text: String,
        val normalized: String,
        val title: String,
        val start: Int,
        val end: Int,
        val score: Double,
        val importance: Int,
        val difficulty: Int,
        val tags: List<String>,
        val heading: String?,
    )

    private fun splitSentences(text: String): List<Sentence> {
        val result = mutableListOf<Sentence>()
        var currentHeading: String? = null
        var lineStart = 0
        for (line in text.split('\n')) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                lineStart += line.length + 1
                continue
            }
            val heading = headingOf(trimmed)
            if (heading != null) {
                currentHeading = heading
                val offset = lineStart + line.indexOf(trimmed).coerceAtLeast(0)
                if (trimmed.length in 2..80) {
                    result += Sentence(trimmed, offset, offset + trimmed.length, heading)
                }
                lineStart += line.length + 1
                continue
            }
            val base = lineStart
            for (m in SENTENCE_PATTERN.findAll(line)) {
                val raw = m.value.trim()
                if (raw.isEmpty()) continue
                val rawStart = base + m.range.first
                // 去掉前导空白
                val leading = m.value.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                val start = rawStart + leading
                for (chunk in splitLongSentence(raw)) {
                    val chunkStart = start + raw.indexOf(chunk).coerceAtLeast(0)
                    val clean = chunk.trim()
                    if (clean.length >= 6) {
                        result += Sentence(clean, chunkStart, chunkStart + clean.length, currentHeading)
                    }
                }
            }
            lineStart += line.length + 1
        }
        return result
    }

    private fun splitLongSentence(raw: String): List<String> {
        if (raw.length <= MAX_SENTENCE_LENGTH) return listOf(raw)
        return raw.split('，', '；', ';', ',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private fun headingOf(line: String): String? {
        val patterns = listOf(
            Regex("^#{1,6}\\s*(.+)$"),
            Regex("^第[一二三四五六七八九十百]+[章节讲]\\s*(.*)$"),
            Regex("^[一二三四五六七八九十]+[、.]\\s*(.+)$"),
            Regex("^\\d+(\\.\\d+)*[、.]?\\s*(.+)$"),
        )
        for (p in patterns) {
            val m = p.find(line) ?: continue
            val title = m.groupValues.last().trim()
            if (title.length in 1..60) return title
        }
        return null
    }

    /** 标题优先取第一个逗号前的完整短语，避免把句子截成半个词。 */
    private fun shortTitle(text: String): String {
        val clean = text.trim().trimEnd('。', '；', ';')
        val firstClause = clean.split('，', ',', '；', ';').firstOrNull()?.trim().orEmpty()
        val base = firstClause.takeIf { it.length in 4..24 } ?: clean
        return if (base.length <= 24) {
            base
        } else {
            base.take(24).trimEnd('、', '，', ',') + "…"
        }
    }

    private fun toCandidate(sentence: Sentence, fullText: String): SentenceCandidate? {
        val text = sentence.text.trim().trimEnd('。', '；', ';', '，', ',')
        if (text.length < MIN_SENTENCE_LENGTH) return null

        val definition = DEFINITION_PATTERN.find(text)
        val isHeading = headingOf(sentence.text) != null
        val keywords = KEYWORDS.filter { text.contains(it) }
        var score = 0.0
        if (definition != null) score += 3.0
        if (isHeading) score -= 1.0
        score += min(3, keywords.size).toDouble()
        if (text.length in 16..160) score += 1.0
        if (NUMBER_PATTERN.containsMatchIn(text)) score += 0.8
        if (PENALTY_PATTERN.containsMatchIn(text)) score -= 1.5
        if (text.length > 220) score -= 0.8
        if (score <= 0.0) return null

        val term = definition?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.length in 1..30 && it.lastOrNull() !in BAD_TERM_ENDINGS }
            ?.trim('，', ',', '。', '：', ':')
        val title = when {
            term != null -> shortTitle(term)
            isHeading -> shortTitle(headingOf(sentence.text) ?: text)
            else -> shortTitle(text)
        }.ifBlank { text.take(12) }

        val importance = when {
            definition != null -> 3
            keywords.any { it in HARD_KEYWORDS } -> 3
            keywords.isNotEmpty() -> 2
            else -> 1
        }
        val difficulty = when {
            text.length > 160 || NUMBER_PATTERN.containsMatchIn(text) -> 4
            text.length < 40 -> 2
            else -> 3
        }
        val tags = (keywords + listOfNotNull(sentence.heading)).distinct().take(4)

        return SentenceCandidate(
            text = text,
            normalized = normalizeForCompare(text),
            title = title,
            start = sentence.start,
            end = min(fullText.length, sentence.start + text.length),
            score = score,
            importance = importance,
            difficulty = difficulty,
            tags = tags,
            heading = sentence.heading,
        )
    }

    private fun normalizeForCompare(text: String): String =
        text.lowercase().replace(Regex("[\\s，,。；;：:、（）()\\[\\]【】]"), "")

    /** 字符二元组 Jaccard 相似度，用于去重。 */
    private fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.length < 2 || b.length < 2) return 0.0
        val sa = bigrams(a)
        val sb = bigrams(b)
        if (sa.isEmpty() || sb.isEmpty()) return 0.0
        val inter = sa.intersect(sb).size.toDouble()
        val union = sa.union(sb).size.toDouble()
        return if (union == 0.0) 0.0 else inter / union
    }

    private fun bigrams(s: String): Set<String> {
        val out = HashSet<String>()
        for (i in 0 until s.length - 1) out += s.substring(i, i + 2)
        return out
    }

    private fun stableId(noteId: String, index: Int, start: Int): String {
        val raw = "$noteId#$index#$start"
        return "zc_" + raw.hashCode().toUInt().toString(16)
    }

    companion object {
        const val MIN_CARDS: Int = 5
        const val MAX_CARDS: Int = 12
        const val MIN_SENTENCE_LENGTH: Int = 10
        const val MAX_SENTENCE_LENGTH: Int = 220
        const val SUMMARY_LIMIT: Int = 140
        const val DUP_THRESHOLD: Double = 0.82

        private val SENTENCE_PATTERN = Regex("[^。！？；\n]+[。！？；]?")
        private val DEFINITION_PATTERN = Regex(
            "^(.{1,30}?)(是指|指的是|定义为|称为|叫做|是)(.{6,180})$",
        )
        private val NUMBER_PATTERN = Regex("[0-9０-９=+\\-*/^√∫∑<>≤≥%]")
        private val PENALTY_PATTERN = Regex("^(例如|比如|如图|见表|如下|我们|本章|上一节|下一节)")

        private val KEYWORDS = listOf(
            "定义", "概念", "原理", "定理", "公式", "性质", "特点", "区别", "步骤",
            "方法", "作用", "条件", "结论", "注意", "证明", "推论", "分类", "结构",
        )
        private val HARD_KEYWORDS = setOf("定理", "公式", "证明", "推论", "原理")
        private val BAD_TERM_ENDINGS = setOf('这', '那', '就', '而', '只', '但', '总', '还', '也', '都', '不', '很', '更')
    }
}
