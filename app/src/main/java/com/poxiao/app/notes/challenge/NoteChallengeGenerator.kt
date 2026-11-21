package com.poxiao.app.notes.challenge

import com.poxiao.app.notes.CourseNote
import com.poxiao.app.data.local.entity.NoteChallengeQuestionEntity
import java.util.UUID

/**
 * 本地确定性题目生成器。
 *
 * v1.31.0 Forge B7：
 * - 从 knowledgePoints 生成填空题
 * - 从 Markdown 标题生成章节理解题
 * - 从任务列表生成复盘题
 * - 从长句生成简答题
 * - 最多 12 题，去重，不产生空题干/空答案
 */
object NoteChallengeGenerator {

    private const val MAX_QUESTIONS = 12

    /**
     * 为一篇笔记生成题目。
     * @param note 笔记
     * @param setId 闯关集 ID
     * @param parsedText 可选附件抽取文本
     * @return 题目列表
     */
    fun generateQuestions(
        note: CourseNote,
        setId: String,
        parsedText: String = "",
    ): List<NoteChallengeQuestionEntity> {
        val content = note.content
        val knowledgePoints = note.knowledgePoints
        val tags = note.tags
        val textSource = if (parsedText.isNotBlank()) "$content\n$parsedText" else content

        if (content.isBlank() && knowledgePoints.isEmpty()) return emptyList()

        val questions = mutableListOf<NoteChallengeQuestionEntity>()
        val usedStems = mutableSetOf<String>()

        // 1. 从 knowledgePoints 生成填空题
        knowledgePoints.forEach { kp ->
            if (questions.size >= MAX_QUESTIONS) return@forEach
            val stem = "请解释：$kp"
            if (stem !in usedStems && kp.isNotBlank()) {
                usedStems.add(stem)
                questions.add(
                    NoteChallengeQuestionEntity(
                        id = UUID.randomUUID().toString(),
                        setId = setId,
                        sourceNoteId = note.id,
                        type = "fill_blank",
                        stem = stem,
                        answer = kp,
                        difficulty = 1,
                    )
                )
            }
        }

        // 2. 从 Markdown 标题生成章节理解题
        val headings = content.lines()
            .map { it.trim() }
            .filter { it.startsWith("#") }
            .map { it.replace(Regex("^#+\\s*"), "").trim() }
            .filter { it.isNotBlank() }
            .distinct()

        headings.forEach { heading ->
            if (questions.size >= MAX_QUESTIONS) return@forEach
            val stem = "「$heading」这一部分的核心内容是什么？"
            if (stem !in usedStems) {
                usedStems.add(stem)
                questions.add(
                    NoteChallengeQuestionEntity(
                        id = UUID.randomUUID().toString(),
                        setId = setId,
                        sourceNoteId = note.id,
                        type = "reading",
                        stem = stem,
                        answer = heading,
                        explanation = "请结合笔记中「$heading」部分的正文内容回答。",
                        difficulty = 2,
                    )
                )
            }
        }

        // 3. 从任务列表生成复盘题
        val taskItems = content.lines()
            .map { it.trim() }
            .filter { it.startsWith("- [") || it.startsWith("- ") }
            .map { it.replace(Regex("^- \\[[xX 　]\\]\\s*"), "").trim() }
            .map { it.replace(Regex("^-\\s+"), "").trim() }
            .filter { it.isNotBlank() }

        taskItems.forEach { item ->
            if (questions.size >= MAX_QUESTIONS) return@forEach
            val stem = "任务/要点对应的学习动作是什么？"
            val answer = if (item.length > 80) item.take(80) else item
            if (stem !in usedStems) {
                usedStems.add(stem)
                questions.add(
                    NoteChallengeQuestionEntity(
                        id = UUID.randomUUID().toString(),
                        setId = setId,
                        sourceNoteId = note.id,
                        type = "review",
                        stem = stem,
                        answer = answer,
                        difficulty = 1,
                    )
                )
            }
        }

        // 4. 从正文长句生成简答题
        val sentences = textSource
            .split(Regex("[。！？.!?\\n]"))
            .map { it.trim() }
            .filter { it.length in 20..80 && !it.startsWith("#") && !it.startsWith("-") }
            .distinct()

        sentences.forEach { sentence ->
            if (questions.size >= MAX_QUESTIONS) return@forEach
            val halfLen = sentence.length / 2
            val prefix = sentence.take(halfLen).trimEnd()
            val stem = "根据笔记回答：$prefix……"
            if (stem !in usedStems) {
                usedStems.add(stem)
                questions.add(
                    NoteChallengeQuestionEntity(
                        id = UUID.randomUUID().toString(),
                        setId = setId,
                        sourceNoteId = note.id,
                        type = "short_answer",
                        stem = stem,
                        answer = sentence,
                        difficulty = 3,
                    )
                )
            }
        }

        return questions
    }
}
