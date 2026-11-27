package com.poxiao.app.zhijing.ui.paper.tools

import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType

internal data class QuestionSource(
    val courseName: String,
    val paperTitle: String,
    val year: Int?,
    val questionNumber: Int,
) {
    val shortLabel: String
        get() = buildList {
            if (courseName.isNotBlank()) add(courseName)
            year?.let { add("$it") }
            add("第 $questionNumber 题")
        }.joinToString(" ")

    val fullLabel: String
        get() = buildList {
            if (paperTitle.isNotBlank()) add(paperTitle) else if (courseName.isNotBlank()) add(courseName)
            year?.let { add("$it 年") }
            add("第 $questionNumber 题")
        }.joinToString(" · ")
}

internal data class QuestionMeta(
    val typeLabel: String,
    val difficulty: Int,
    val score: Double,
    val source: QuestionSource?,
) {
    val difficultyText: String get() = "难度 $difficulty/5"

    val scoreText: String
        get() = when {
            score <= 0.0 -> "分值未标注"
            score % 1.0 == 0.0 -> "${score.toInt()} 分"
            else -> String.format("%.1f 分", score)
        }
}

internal fun paperQuestionTypeLabel(type: PaperQuestionType): String = when (type) {
    PaperQuestionType.CHOICE -> "单选题"
    PaperQuestionType.MULTI_CHOICE -> "多选题"
    PaperQuestionType.FILL -> "填空题"
    PaperQuestionType.CALC -> "计算题"
    PaperQuestionType.PROOF -> "证明题"
    PaperQuestionType.SHORT -> "简答题"
    PaperQuestionType.TRUE_FALSE -> "判断题"
}

internal fun PaperQuestion.toQuestionMeta(paper: Paper?): QuestionMeta = QuestionMeta(
    typeLabel = paperQuestionTypeLabel(type),
    difficulty = difficulty.coerceIn(1, 5),
    score = score,
    source = paper?.let {
        QuestionSource(
            courseName = it.courseName,
            paperTitle = it.title,
            year = it.year,
            questionNumber = originalNumber,
        )
    },
)
