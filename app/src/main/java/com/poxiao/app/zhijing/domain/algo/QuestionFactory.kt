package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.model.QuestionType
import kotlin.random.Random

/**
 * 规则式题目工厂。
 *
 * 三类题：
 * - CLOZE：从定义句里挖掉被定义项，答案就是被挖掉的词；
 * - TRUE_FALSE：正确项用原卡，错误项用同课程兄弟卡的标题替换；
 * - SINGLE_CHOICE：正确项是本卡摘要，干扰项取同课程兄弟卡摘要。
 *
 * 设计约束：
 * - 只用卡片自带的原文与摘要，不调用模型，零幻觉；
 * - 所有题必须通过 [QuestionVerifier]；
 * - 随机只用于选项顺序，种子由 card.id 决定，同一张卡每次生成顺序一致。
 */
class QuestionFactory(
    private val verifier: QuestionVerifier = QuestionVerifier(),
) {

    fun generate(
        card: KnowledgeCard,
        siblings: List<KnowledgeCard> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): List<Question> {
        val questions = buildList {
            cloze(card, now)?.let { add(it) }
            addAll(trueFalse(card, siblings, now))
            singleChoice(card, siblings, now)?.let { add(it) }
        }
        return verifier.verifyAll(questions, card)
    }

    fun generateFor(
        cards: List<KnowledgeCard>,
        now: Long = System.currentTimeMillis(),
    ): Map<String, List<Question>> {
        val byCourse = cards.groupBy { it.courseName }
        return cards.associate { card ->
            val siblings = byCourse[card.courseName].orEmpty().filter { it.id != card.id }
            card.id to generate(card, siblings, now)
        }
    }

    private fun cloze(card: KnowledgeCard, now: Long): Question? {
        val excerpt = card.sourceExcerpt.trim()
        val definition = DEFINITION_PATTERN.find(excerpt)
        val term = definition?.groupValues?.getOrNull(1)?.trim()
            ?.trim('，', ',', '。', '：', ':', '“', '”')
            ?.takeIf { it.length in 1..30 && it.lastOrNull() !in BAD_TERM_ENDINGS }
        val target = when {
            term != null && excerpt.contains(term) -> term
            card.title.length in 2..30 && excerpt.contains(card.title) -> card.title
            else -> null
        } ?: return null

        val stem = excerpt.replaceFirst(target, QuestionVerifier.BLANK)
        if (stem == excerpt) return null
        if (stem.length > QuestionVerifier.MAX_STEM) return null
        return Question(
            id = idOf(card, QuestionType.CLOZE),
            cardId = card.id,
            type = QuestionType.CLOZE,
            stem = stem,
            answer = target,
            explanation = "出处：$excerpt",
            sourceExcerpt = excerpt,
            difficulty = card.difficulty,
            generator = "rule-cloze-v1",
            createdAt = now,
        )
    }

    private fun trueFalse(
        card: KnowledgeCard,
        siblings: List<KnowledgeCard>,
        now: Long,
    ): List<Question> {
        val out = mutableListOf<Question>()
        val trueStem = "「${card.title}」：${card.summary}"
        out += Question(
            id = idOf(card, QuestionType.TRUE_FALSE, 0),
            cardId = card.id,
            type = QuestionType.TRUE_FALSE,
            stem = trueStem,
            answer = "正确",
            options = listOf("正确", "错误"),
            explanation = "出处：${card.sourceExcerpt}",
            sourceExcerpt = card.sourceExcerpt,
            difficulty = card.difficulty,
            generator = "rule-tf-v1",
            createdAt = now,
        )
        val sibling = siblings
            .asSequence()
            .filter { it.title != card.title && it.summary != card.summary }
            .filter { it.title.length in 2..30 && !card.summary.contains(it.title) }
            .sortedBy { it.id }
            .firstOrNull()
        if (sibling != null) {
            out += Question(
                id = idOf(card, QuestionType.TRUE_FALSE, 1),
                cardId = card.id,
                type = QuestionType.TRUE_FALSE,
                stem = "「${sibling.title}」：${card.summary}",
                answer = "错误",
                options = listOf("正确", "错误"),
                explanation = "这句话描述的是「${card.title}」，不是「${sibling.title}」。",
                sourceExcerpt = card.sourceExcerpt,
                difficulty = card.difficulty,
                generator = "rule-tf-v1",
                createdAt = now,
            )
        }
        return out
    }

    private fun singleChoice(
        card: KnowledgeCard,
        siblings: List<KnowledgeCard>,
        now: Long,
    ): Question? {
        val distractors = siblings
            .asSequence()
            .filter { it.summary.isNotBlank() && it.summary != card.summary }
            .map { it.summary.trim() }
            .distinct()
            .sorted()
            .take(3)
            .toList()
        if (distractors.size < 3) return null
        val options = (distractors + card.summary.trim()).shuffled(Random(card.id.hashCode()))
        return Question(
            id = idOf(card, QuestionType.SINGLE_CHOICE),
            cardId = card.id,
            type = QuestionType.SINGLE_CHOICE,
            stem = "以下哪一项最符合「${card.title}」？",
            answer = card.summary.trim(),
            options = options,
            explanation = "出处：${card.sourceExcerpt}",
            sourceExcerpt = card.sourceExcerpt,
            difficulty = card.difficulty,
            generator = "rule-choice-v1",
            createdAt = now,
        )
    }

    private fun idOf(card: KnowledgeCard, type: QuestionType, index: Int = 0): String =
        "zq_${card.id}_${type.name.lowercase()}_$index"

    companion object {
        private val BAD_TERM_ENDINGS = setOf('这', '那', '就', '而', '只', '但', '总', '还', '也', '都', '不', '很', '更')
        private val DEFINITION_PATTERN = Regex(
            "(.{1,30}?)(是指|指的是|定义为|称为|叫做|是)(.{6,180})",
        )
    }
}
