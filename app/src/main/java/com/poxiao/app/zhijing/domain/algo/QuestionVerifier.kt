package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.model.QuestionType

/**
 * 题目校验器：所有题在入库/进入队列前必须通过。
 *
 * 校验目标不是"题目好不好"，而是"能不能被判分、能不能被追溯"：
 * - 答案非空且能在原文出处中找到；
 * - 填空题的答案不能出现在题干里；
 * - 选择题选项唯一、正确答案在选项中；
 * - 判断题答案只能是"正确/错误"；
 * - 题干/答案长度有界，避免超长或空壳题。
 *
 * 未通过校验的题一律丢弃，不做"先入库后修"。
 */
class QuestionVerifier {

    fun verify(question: Question, card: KnowledgeCard): Boolean {
        if (question.cardId != card.id) return false
        if (question.stem.isBlank() || question.answer.isBlank()) return false
        if (question.stem.length !in MIN_STEM..MAX_STEM) return false
        if (question.answer.length !in MIN_ANSWER..MAX_ANSWER) return false
        if (question.stem.contains("null", ignoreCase = true)) return false
        if (question.stem.contains("undefined", ignoreCase = true)) return false

        val excerpt = normalize(question.sourceExcerpt)
        val answer = normalize(question.answer)
        if (excerpt.isBlank()) return false

        return when (question.type) {
            QuestionType.CLOZE -> verifyCloze(question, excerpt, answer)
            QuestionType.SINGLE_CHOICE -> verifyChoice(question, excerpt, answer)
            QuestionType.TRUE_FALSE -> verifyTrueFalse(question, answer)
        }
    }

    fun verifyAll(questions: List<Question>, card: KnowledgeCard): List<Question> =
        questions.filter { verify(it, card) }.map { it.copy(verified = true) }

    private fun verifyCloze(question: Question, excerpt: String, answer: String): Boolean {
        if (question.stem.contains(answer)) return false
        if (!question.stem.contains(BLANK)) return false
        return excerpt.contains(answer)
    }

    private fun verifyChoice(question: Question, excerpt: String, answer: String): Boolean {
        if (question.options.size < 4) return false
        if (question.options.map { normalize(it) }.distinct().size != question.options.size) return false
        if (question.options.any { it.isBlank() }) return false
        if (question.options.none { normalize(it) == answer }) return false
        // 正确选项必须来自原文（summary 是 excerpt 的前缀）
        return excerpt.contains(answer)
    }

    private fun verifyTrueFalse(question: Question, answer: String): Boolean {
        if (answer !in setOf("正确", "错误")) return false
        // 判断题的题干必须包含一个可判断的陈述，而不是空壳
        return question.stem.length >= 8
    }

    private fun normalize(text: String): String =
        text.replace(Regex("[\\s，,。；;：:、（）()\\[\\]【】\"'“”‘’]"), "").trim()

    companion object {
        const val BLANK: String = "____"
        const val MIN_STEM: Int = 5
        const val MAX_STEM: Int = 400
        const val MIN_ANSWER: Int = 1
        const val MAX_ANSWER: Int = 160
    }
}
