package com.poxiao.app.data.local.repository

import com.poxiao.app.data.local.dao.NoteChallengeDao
import com.poxiao.app.data.local.entity.NoteChallengeProgressEntity
import com.poxiao.app.data.local.entity.NoteChallengeQuestionEntity
import com.poxiao.app.data.local.entity.NoteChallengeSetEntity
import com.poxiao.app.notes.CourseNote
import com.poxiao.app.notes.challenge.NoteChallengeAnalytics
import com.poxiao.app.notes.challenge.NoteChallengeMistake
import com.poxiao.app.notes.challenge.NoteChallengeStats
import com.poxiao.app.notes.challenge.NoteLearningInsight
import com.poxiao.app.notes.challenge.NoteChallengeGenerator
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * B7 本地确定性闯关仓库。
 *
 * 与 B0 ForgeNoteRepository（AI 闯关）共存，互不干扰。
 */
class NoteChallengeRepository(
    private val noteChallengeDao: NoteChallengeDao,
) {

    /**
     * 为笔记生成闯关集。
     * @return setId 成功时返回 set ID，空笔记返回 null
     */
    suspend fun generateChallengeSetFromNote(
        note: CourseNote,
        parsedText: String = "",
    ): String? {
        if (note.content.isBlank() && note.knowledgePoints.isEmpty()) return null

        val setId = UUID.randomUUID().toString()
        val questions = NoteChallengeGenerator.generateQuestions(note, setId, parsedText)
        if (questions.isEmpty()) return null

        val set = NoteChallengeSetEntity(
            id = setId,
            sourceNoteId = note.id,
            title = note.title.ifBlank { note.courseName.ifBlank { "闯关练习" } },
            courseName = note.courseName,
            questionCount = questions.size,
        )
        noteChallengeDao.insertSet(set)
        noteChallengeDao.insertQuestions(questions)
        return setId
    }

    /** 获取笔记的所有闯关集 */
    fun getChallengeSetsForNote(noteId: String): Flow<List<NoteChallengeSetEntity>> {
        return noteChallengeDao.getSetsByNoteId(noteId)
    }

    /** 获取闯关集下所有题目 */
    suspend fun getQuestions(setId: String): List<NoteChallengeQuestionEntity> {
        return noteChallengeDao.getQuestionsBySetId(setId)
    }

    /** 获取闯关集题目（Flow 版本） */
    fun getQuestionsFlow(setId: String): Flow<List<NoteChallengeQuestionEntity>> {
        return noteChallengeDao.getQuestionsBySetIdFlow(setId)
    }

    /** 提交答案 */
    suspend fun submitAnswer(
        setId: String,
        questionId: String,
        userAnswer: String,
        elapsedMs: Long = 0L,
    ): NoteChallengeProgressEntity {
        val questions = noteChallengeDao.getQuestionsBySetId(setId)
        val question = questions.find { it.id == questionId }
        val isCorrect = question != null &&
            question.answer.trim().equals(userAnswer.trim(), ignoreCase = true)

        val progress = NoteChallengeProgressEntity(
            id = UUID.randomUUID().toString(),
            setId = setId,
            questionId = questionId,
            userAnswer = userAnswer,
            isCorrect = isCorrect,
            elapsedMs = elapsedMs,
        )
        noteChallengeDao.insertProgress(progress)
        return progress
    }

    /** 获取闯关集统计 */
    suspend fun getSetStats(setId: String): ChallengeSetStats {
        val set = noteChallengeDao.getSetById(setId)
        val total = noteChallengeDao.getTotalProgressCountBySetId(setId)
        val correct = noteChallengeDao.getCorrectCountBySetId(setId)
        return ChallengeSetStats(
            setId = setId,
            title = set?.title ?: "",
            totalQuestions = set?.questionCount ?: 0,
            answeredCount = total,
            correctCount = correct,
        )
    }

    /** 获取笔记的闯关集数量 */
    suspend fun getSetCountForNote(noteId: String): Int {
        return noteChallengeDao.getSetCountByNoteId(noteId)
    }

    // ── v1.31.0 Forge B8: 补充方法 ──

    /** 获取笔记最新的闯关集 */
    suspend fun getLatestChallengeSetForNote(noteId: String): NoteChallengeSetEntity? {
        return noteChallengeDao.getLatestSetByNoteId(noteId)
    }

    /** 获取闯关集及其题目 */
    suspend fun getSetWithQuestions(setId: String): Pair<NoteChallengeSetEntity?, List<NoteChallengeQuestionEntity>> {
        val set = noteChallengeDao.getSetById(setId)
        val questions = noteChallengeDao.getQuestionsBySetId(setId)
        return Pair(set, questions)
    }

    /** 获取闯关集的答题进度 */
    suspend fun getProgressForSet(setId: String): List<NoteChallengeProgressEntity> {
        return noteChallengeDao.getProgressBySetId(setId)
    }

    /** 获取闯关集详细统计（含答题进度列表） */
    suspend fun getStatsForSet(setId: String): ChallengeSetDetailedStats {
        val set = noteChallengeDao.getSetById(setId)
        val totalProgress = noteChallengeDao.getTotalProgressCountBySetId(setId)
        val correct = noteChallengeDao.getCorrectCountBySetId(setId)
        val totalQuestions = set?.questionCount ?: 0
        return ChallengeSetDetailedStats(
            setId = setId,
            title = set?.title ?: "",
            totalQuestions = totalQuestions,
            answeredCount = totalProgress,
            correctCount = correct,
            accuracy = if (totalProgress > 0) (correct.toFloat() / totalProgress * 100) else 0f,
        )
    }

    /**
     * B8 宽松判分：简答题使用关键词匹配，其余题型继续精确匹配。
     */
    suspend fun submitAnswerLenient(
        setId: String,
        questionId: String,
        userAnswer: String,
        elapsedMs: Long = 0L,
    ): NoteChallengeProgressEntity {
        val questions = noteChallengeDao.getQuestionsBySetId(setId)
        val question = questions.find { it.id == questionId }
        val isCorrect = if (question == null) {
            false
        } else if (userAnswer.isBlank()) {
            false
        } else if (question.type == "short_answer") {
            val ans = question.answer.trim().lowercase()
            val ua = userAnswer.trim().lowercase()
            ans.contains(ua) || ua.contains(ans)
        } else {
            question.answer.trim().equals(userAnswer.trim(), ignoreCase = true)
        }

        val progress = NoteChallengeProgressEntity(
            id = UUID.randomUUID().toString(),
            setId = setId,
            questionId = questionId,
            userAnswer = userAnswer,
            isCorrect = isCorrect,
            elapsedMs = elapsedMs,
        )
        noteChallengeDao.insertProgress(progress)
        return progress
    }

    // ── v1.31.0 Forge B9: 量化统计 ──

    /** 获取某笔记下的所有闯关集统计 */
    suspend fun getStatsForNote(noteId: String): List<NoteChallengeStats> {
        val sets = noteChallengeDao.getSetsByNoteIdList(noteId)
        return sets.map { set ->
            val totalAnswered = noteChallengeDao.getTotalProgressCountBySetId(set.id)
            val correct = noteChallengeDao.getCorrectCountBySetId(set.id)
            val progressList = noteChallengeDao.getProgressBySetId(set.id)
            val lastAt = progressList.maxOfOrNull { it.answeredAt } ?: 0L
            NoteChallengeAnalytics.computeStats(
                setId = set.id,
                noteId = noteId,
                title = set.title,
                questionCount = set.questionCount,
                answeredCount = totalAnswered,
                correctCount = correct,
                lastAnsweredAt = lastAt,
            )
        }
    }

    /** 获取某笔记下的所有错题 */
    suspend fun getMistakesForNote(noteId: String): List<NoteChallengeMistake> {
        val progressList = noteChallengeDao.getProgressByNoteId(noteId)
        val wrong = progressList.filter { !it.isCorrect }
        if (wrong.isEmpty()) return emptyList()
        val sets = noteChallengeDao.getAllSetsList().associateBy { it.id }
        return wrong.mapNotNull { p ->
            val set = sets[p.setId] ?: return@mapNotNull null
            val questions = noteChallengeDao.getQuestionsBySetId(p.setId)
            val q = questions.find { it.id == p.questionId } ?: return@mapNotNull null
            NoteChallengeMistake(
                questionId = p.questionId,
                setId = p.setId,
                noteId = noteId,
                stem = q.stem,
                answer = q.answer,
                userAnswer = p.userAnswer,
                explanation = q.explanation,
                answeredAt = p.answeredAt,
            )
        }
    }

    /** 获取多篇笔记的学习洞察 */
    suspend fun getLearningInsightsForNotes(notes: List<CourseNote>): List<NoteLearningInsight> {
        return notes.map { note ->
            val sets = noteChallengeDao.getSetsByNoteIdList(note.id)
            val totalQ = sets.sumOf { it.questionCount }
            var totalAnswered = 0
            var totalCorrect = 0
            sets.forEach { set ->
                totalAnswered += noteChallengeDao.getTotalProgressCountBySetId(set.id)
                totalCorrect += noteChallengeDao.getCorrectCountBySetId(set.id)
            }
            NoteChallengeAnalytics.computeInsight(
                noteId = note.id,
                courseName = note.courseName,
                noteTitle = note.title,
                challengeSetCount = sets.size,
                totalQuestionCount = totalQ,
                totalAnsweredCount = totalAnswered,
                totalCorrectCount = totalCorrect,
            )
        }
    }

    /** 获取最近 N 套闯关统计 */
    suspend fun getRecentChallengeStats(limit: Int = 5): List<NoteChallengeStats> {
        val sets = noteChallengeDao.getRecentSets(limit)
        return sets.map { set ->
            val totalAnswered = noteChallengeDao.getTotalProgressCountBySetId(set.id)
            val correct = noteChallengeDao.getCorrectCountBySetId(set.id)
            val progressList = noteChallengeDao.getProgressBySetId(set.id)
            val lastAt = progressList.maxOfOrNull { it.answeredAt } ?: 0L
            NoteChallengeAnalytics.computeStats(
                setId = set.id,
                noteId = set.sourceNoteId,
                title = set.title,
                questionCount = set.questionCount,
                answeredCount = totalAnswered,
                correctCount = correct,
                lastAnsweredAt = lastAt,
            )
        }
    }
}

data class ChallengeSetStats(
    val setId: String,
    val title: String,
    val totalQuestions: Int,
    val answeredCount: Int,
    val correctCount: Int,
)

/** B8: 含正确率的详细统计 */
data class ChallengeSetDetailedStats(
    val setId: String,
    val title: String,
    val totalQuestions: Int,
    val answeredCount: Int,
    val correctCount: Int,
    val accuracy: Float,
)
