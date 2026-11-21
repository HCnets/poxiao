package com.poxiao.app.notes.challenge

/**
 * v1.31.0 Forge B9: 闯关量化学习数据模型。
 *
 * 纯数据类 + 聚合逻辑，不依赖 Android / Room。
 */
data class NoteChallengeStats(
    val setId: String,
    val noteId: String,
    val title: String,
    val questionCount: Int,
    val answeredCount: Int,
    val correctCount: Int,
    val accuracy: Float,
    val lastAnsweredAt: Long,
)

data class NoteChallengeMistake(
    val questionId: String,
    val setId: String,
    val noteId: String,
    val stem: String,
    val answer: String,
    val userAnswer: String,
    val explanation: String,
    val answeredAt: Long,
)

data class NoteLearningInsight(
    val noteId: String,
    val courseName: String,
    val noteTitle: String,
    val challengeSetCount: Int,
    val totalQuestionCount: Int,
    val totalAnsweredCount: Int,
    val totalCorrectCount: Int,
    val accuracy: Float,
    val weakReason: String,
)

/** B9: 聚合工具 — 从原始数据构建统计和洞察 */
object NoteChallengeAnalytics {

    fun computeStats(
        setId: String,
        noteId: String,
        title: String,
        questionCount: Int,
        answeredCount: Int,
        correctCount: Int,
        lastAnsweredAt: Long,
    ): NoteChallengeStats {
        val accuracy = if (answeredCount > 0) correctCount.toFloat() / answeredCount else 0f
        return NoteChallengeStats(
            setId = setId,
            noteId = noteId,
            title = title,
            questionCount = questionCount,
            answeredCount = answeredCount,
            correctCount = correctCount,
            accuracy = accuracy,
            lastAnsweredAt = lastAnsweredAt,
        )
    }

    fun computeInsight(
        noteId: String,
        courseName: String,
        noteTitle: String,
        challengeSetCount: Int,
        totalQuestionCount: Int,
        totalAnsweredCount: Int,
        totalCorrectCount: Int,
    ): NoteLearningInsight {
        val accuracy = if (totalAnsweredCount > 0) totalCorrectCount.toFloat() / totalAnsweredCount else 0f
        val mistakeCount = totalAnsweredCount - totalCorrectCount
        val weakReason = when {
            totalAnsweredCount == 0 -> "未开始闯关"
            accuracy < 0.6f -> "正确率偏低"
            mistakeCount >= 3 -> "错题较多"
            else -> "掌握稳定"
        }
        return NoteLearningInsight(
            noteId = noteId,
            courseName = courseName,
            noteTitle = noteTitle,
            challengeSetCount = challengeSetCount,
            totalQuestionCount = totalQuestionCount,
            totalAnsweredCount = totalAnsweredCount,
            totalCorrectCount = totalCorrectCount,
            accuracy = accuracy,
            weakReason = weakReason,
        )
    }
}
