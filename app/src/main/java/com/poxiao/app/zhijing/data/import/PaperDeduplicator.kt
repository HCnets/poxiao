package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperTextNormalizer

/**
 * 题面去重：SimHash 64 位 + 数字归一化。
 *
 * 判定规则：
 * - 先把文本归一化（全角转半角、小写、去空白/标点/符号、连续数字替换为 `#`），
 *   因此"2023 年第 1 题"和"２０２４年第 2 题"会被视作同构；
 * - 64 位 SimHash 汉明距离 ≤ [hammingThreshold]（默认 3）判为重复；
 * - 归一化后长度不足 [minStemLength] 的短题，只接受完全相同，避免哈希碰撞误杀；
 * - 每个重复簇选出"答案最完整"的题作为 canonical：有答案 > 接受答案更多 > verified > 高分 > 题号小；
 * - 其余题写入 `duplicateOf = canonicalId`，链接保留，不物理删除；
 * - 结果是 `duplicateId -> originalId`，[analyze] 同时返回簇级别的相似度与判定原因。
 *
 * 本类不访问数据库：调用方拿到映射后写回 `duplicateOf`。
 */

/** 单题指纹。 */
data class QuestionFingerprint(
    val normalized: String,
    val simHash: Long,
    val tokenCount: Int,
)

/** 一个重复簇。[similarity] 为簇内与 canonical 的最低相似度。 */
data class DuplicateCluster(
    val canonicalId: String,
    val duplicateIds: List<String>,
    val normalizedStem: String,
    val similarity: Double,
    val reason: String,
)

data class DedupAnalysis(
    val duplicateOf: Map<String, String>,
    val clusters: List<DuplicateCluster>,
) {
    val duplicateIds: Set<String>
        get() = duplicateOf.keys

    fun isDuplicate(questionId: String): Boolean = duplicateOf.containsKey(questionId)
}

class PaperDeduplicator(
    private val hammingThreshold: Int = 3,
    private val minStemLength: Int = 10,
) {

    fun markDuplicates(questions: List<PaperQuestion>): Map<String, String> =
        analyze(questions).duplicateOf

    fun analyze(questions: List<PaperQuestion>): DedupAnalysis {
        if (questions.size < 2) return DedupAnalysis(emptyMap(), emptyList())
        val ordered = questions.sortedWith(
            compareBy<PaperQuestion> { it.paperId }
                .thenBy { it.number }
                .thenBy { it.id },
        )

        val clusters = mutableListOf<MutableCluster>()
        for (question in ordered) {
            val normalized = normalizeForHash(question.stem)
            if (normalized.length < minStemLength) continue
            val hash = simHashNormalized(normalized)
            val target = clusters.firstOrNull { cluster ->
                if (normalized == cluster.normalized) {
                    true
                } else {
                    hamming(hash, cluster.hash) <= hammingThreshold
                }
            }
            if (target != null) {
                target.members += ClusterMember(question, hash, exact = normalized == target.normalized)
            } else {
                clusters += MutableCluster(normalized, hash, mutableListOf(ClusterMember(question, hash, exact = true)))
            }
        }

        val duplicateOf = LinkedHashMap<String, String>()
        val summary = mutableListOf<DuplicateCluster>()
        for (cluster in clusters) {
            if (cluster.members.size < 2) continue
            val canonical = cluster.members.minWithOrNull(CANONICAL_ORDER)?.question
                ?: cluster.members.first().question
            val duplicateIds = cluster.members
                .map { it.question.id }
                .filter { it != canonical.id }
            if (duplicateIds.isEmpty()) continue
            for (id in duplicateIds) duplicateOf[id] = canonical.id
            val minSimilarity = cluster.members
                .filter { it.question.id != canonical.id }
                .minOfOrNull { member ->
                    if (member.exact) 1.0 else 1.0 - hamming(member.hash, cluster.hash) / 64.0
                } ?: 1.0
            val allExact = cluster.members.all { it.exact }
            summary += DuplicateCluster(
                canonicalId = canonical.id,
                duplicateIds = duplicateIds,
                normalizedStem = cluster.normalized,
                similarity = (minSimilarity * 1000.0).toInt() / 1000.0,
                reason = if (allExact) "same_normalized_text" else "simhash_distance<=$hammingThreshold",
            )
        }
        return DedupAnalysis(duplicateOf = duplicateOf, clusters = summary)
    }

    fun isDuplicate(a: String, b: String): Boolean {
        val left = normalizeForHash(a)
        val right = normalizeForHash(b)
        if (left == right) return true
        if (left.length < minStemLength || right.length < minStemLength) return false
        return hamming(simHashNormalized(left), simHashNormalized(right)) <= hammingThreshold
    }

    fun fingerprint(text: String): QuestionFingerprint {
        val normalized = normalizeForHash(text)
        return QuestionFingerprint(
            normalized = normalized,
            simHash = simHashNormalized(normalized),
            tokenCount = tokens(normalized).size,
        )
    }

    fun simHash(text: String): Long = simHashNormalized(normalizeForHash(text))

    /** 全角归一 + 小写 + 去空白/标点/符号，连续数字归一为 `#`。 */
    fun normalizeForHash(text: String): String = PaperTextNormalizer.dedupKey(text)

    fun hamming(left: Long, right: Long): Int = (left xor right).countOneBits()

    private data class ClusterMember(
        val question: PaperQuestion,
        val hash: Long,
        val exact: Boolean,
    )

    private class MutableCluster(
        val normalized: String,
        val hash: Long,
        val members: MutableList<ClusterMember>,
    )

    private fun simHashNormalized(normalized: String): Long {
        if (normalized.isEmpty()) return 0L
        val frequencies = LinkedHashMap<String, Int>()
        for (token in tokens(normalized)) {
            frequencies[token] = (frequencies[token] ?: 0) + 1
        }
        if (frequencies.isEmpty()) return 0L
        val vector = IntArray(64)
        for ((token, weight) in frequencies) {
            val hash = hash64(token)
            for (bit in 0 until 64) {
                if (((hash ushr bit) and 1L) == 1L) {
                    vector[bit] += weight
                } else {
                    vector[bit] -= weight
                }
            }
        }
        var result = 0L
        for (bit in 0 until 64) {
            if (vector[bit] > 0) result = result or (1L shl bit)
        }
        return result
    }

    private fun tokens(normalized: String): List<String> {
        val out = mutableListOf<String>()
        for (match in CJK_RUN.findAll(normalized)) {
            val run = match.value
            if (run.length == 1) {
                out += run
            } else {
                for (index in 0 until run.length - 1) {
                    out += run.substring(index, index + 2)
                }
            }
        }
        for (match in WORD_RUN.findAll(normalized)) {
            out += match.value
        }
        if (out.isEmpty()) out += normalized
        return out
    }

    private fun hash64(token: String): Long {
        var hash = FNV_OFFSET
        for (char in token) {
            hash = hash xor char.code.toLong()
            hash *= FNV_PRIME
        }
        return hash
    }

    companion object {
        private const val FNV_OFFSET: Long = -3750763034362895579L // 0xcbf29ce484222325
        private const val FNV_PRIME: Long = 1099511628211L // 0x100000001b3
        private val CJK_RUN = Regex("[\\u4e00-\\u9fff]+")
        private val WORD_RUN = Regex("[a-z#]{2,}")

        /**
         * canonical 选择顺序：答案完整者优先，其次 verified / 高分 / 题号小 / id 小。
         * 该顺序保证"合并后保留答案最完整的一份"。
         */
        private val CANONICAL_ORDER: Comparator<ClusterMember> = Comparator { left, right ->
            val a = left.question
            val b = right.question
            var result = b.hasUsableAnswer.compareTo(a.hasUsableAnswer)
            if (result == 0) {
                result = b.acceptedAnswers.count { it.isNotBlank() }
                    .compareTo(a.acceptedAnswers.count { it.isNotBlank() })
            }
            if (result == 0) result = b.verified.compareTo(a.verified)
            if (result == 0) result = b.score.compareTo(a.score)
            if (result == 0) result = a.number.compareTo(b.number)
            if (result == 0) result = a.id.compareTo(b.id)
            result
        }
    }
}
