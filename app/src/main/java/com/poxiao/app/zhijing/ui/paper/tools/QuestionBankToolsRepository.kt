package com.poxiao.app.zhijing.ui.paper.tools

import com.poxiao.app.zhijing.data.local.dao.PaperDao
import com.poxiao.app.zhijing.data.repository.RoomPaperRepository
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

internal data class FavoritePaper(
    val paper: Paper,
    val questionCount: Int,
    val totalScore: Double,
)

internal data class FavoriteQuestion(
    val question: PaperQuestion,
    val paper: Paper?,
) {
    val meta: QuestionMeta get() = question.toQuestionMeta(paper)
}

internal enum class PracticeStatus(val label: String) {
    COMPLETED("已完成"),
    PENDING_MANUAL("待判分"),
    IN_PROGRESS("进行中"),
}

internal data class PracticeRecord(
    val attemptId: String,
    val mockPaperId: String,
    val title: String,
    val courseName: String,
    val startedAt: Long,
    val submittedAt: Long?,
    val score: Double,
    val maxScore: Double,
    val durationMinutes: Int,
    val status: PracticeStatus,
    val answeredCount: Int,
    val questionCount: Int,
) {
    val dateLabel: String get() = formatMillis(startedAt)

    val scoreText: String get() = when {
        status == PracticeStatus.IN_PROGRESS -> "-- 分"
        status == PracticeStatus.PENDING_MANUAL -> "-- 分"
        maxScore > 0.0 -> "${score.roundToInt()} / ${maxScore.roundToInt()} 分"
        else -> "${score.roundToInt()} 分"
    }
}

internal enum class PracticeRange(val label: String, val days: Long?) {
    Week("本周", 7),
    Month("本月", 30),
    All("全部", null),
}

internal data class ScorePoint(val label: String, val score: Double)

internal data class CourseSlice(val name: String, val count: Int, val percent: Int)

internal data class WeakTag(val name: String, val accuracy: Int, val attempts: Int)

internal data class PracticeReport(
    val totalCount: Int,
    val completedCount: Int,
    val pendingCount: Int,
    val inProgressCount: Int,
    val averageScore: Int,
    val correctRate: Int,
    val totalMinutes: Int,
    val recentScores: List<ScorePoint>,
    val courseDistribution: List<CourseSlice>,
    val weakTags: List<WeakTag>,
    val recentRecords: List<PracticeRecord>,
)

/**
 * 题库工具的只读数据层：收藏、练习记录、做题报告。
 *
 * UI 只依赖本类和 [PaperFavoriteStore]/[QuestionBankSettingsStore]，
 * 不直接摸 PaperDao / RoomPaperRepository。
 */
internal class QuestionBankToolsRepository(
    private val dao: PaperDao,
) {
    private val paperRepository = RoomPaperRepository(dao)

    suspend fun favoritePapers(ids: Set<String>): List<FavoritePaper> {
        if (ids.isEmpty()) return emptyList()
        return paperRepository.papers(null)
            .filter { it.id in ids }
            .map { paper ->
                FavoritePaper(
                    paper = paper,
                    questionCount = dao.questionCount(paper.id),
                    totalScore = dao.questionsForPaper(paper.id).sumOf { it.score },
                )
            }
    }

    suspend fun favoriteQuestions(ids: Set<String>): List<FavoriteQuestion> {
        if (ids.isEmpty()) return emptyList()
        return ids.mapNotNull { id ->
            val question = paperRepository.question(id) ?: return@mapNotNull null
            FavoriteQuestion(
                question = question,
                paper = paperRepository.paper(question.paperId),
            )
        }
    }

    suspend fun practiceRecords(): List<PracticeRecord> {
        val attempts = dao.allAttempts()
        if (attempts.isEmpty()) return emptyList()
        val mocks = dao.mockPapers().associateBy { it.id }
        val answersByAttempt = dao.allMockAnswers().groupBy { it.attemptId }
        return attempts.mapNotNull { attempt ->
            val mock = mocks[attempt.mockPaperId] ?: return@mapNotNull null
            val answers = answersByAttempt[attempt.id].orEmpty()
            val status = when {
                attempt.submittedAt == null -> PracticeStatus.IN_PROGRESS
                attempt.manualPending > 0 -> PracticeStatus.PENDING_MANUAL
                else -> PracticeStatus.COMPLETED
            }
            PracticeRecord(
                attemptId = attempt.id,
                mockPaperId = attempt.mockPaperId,
                title = mock.title,
                courseName = mock.courseName,
                startedAt = attempt.startedAt,
                submittedAt = attempt.submittedAt,
                score = attempt.totalScore,
                maxScore = mock.totalScore,
                durationMinutes = attempt.submittedAt
                    ?.let { ((it - attempt.startedAt) / 60_000L).toInt().coerceAtLeast(0) }
                    ?: 0,
                status = status,
                answeredCount = answers.count { it.userAnswer.isNotBlank() },
                questionCount = answers.size,
            )
        }.sortedByDescending { it.startedAt }
    }

    suspend fun practiceReport(
        range: PracticeRange,
        now: Long = System.currentTimeMillis(),
    ): PracticeReport {
        val allRecords = practiceRecords()
        val since = range.days?.let { now - it * 24L * 60L * 60L * 1000L }
        val records = if (since == null) allRecords else allRecords.filter { it.startedAt >= since }
        val attemptIds = records.map { it.attemptId }.toSet()
        val answers = dao.allMockAnswers().filter { it.attemptId in attemptIds }
        val graded = answers.filter { it.correct != null }
        val completed = records.filter { it.status == PracticeStatus.COMPLETED }
        val correctRate = if (graded.isEmpty()) {
            0
        } else {
            (graded.count { it.correct == true } * 100.0 / graded.size).roundToInt()
        }
        val averageScore = if (completed.isEmpty()) {
            0
        } else {
            completed.map { it.score }.average().roundToInt()
        }
        val recentScores = completed
            .sortedBy { it.submittedAt ?: it.startedAt }
            .takeLast(7)
            .map { ScorePoint(formatShortDate(it.submittedAt ?: it.startedAt), it.score) }
        val courseDistribution = records
            .groupBy { it.courseName.ifBlank { "未命名课程" } }
            .map { (name, items) ->
                CourseSlice(
                    name = name,
                    count = items.size,
                    percent = if (records.isEmpty()) 0 else items.size * 100 / records.size,
                )
            }
            .sortedByDescending { it.count }
        val weakTags = buildWeakTags(graded)
        return PracticeReport(
            totalCount = records.size,
            completedCount = completed.size,
            pendingCount = records.count { it.status == PracticeStatus.PENDING_MANUAL },
            inProgressCount = records.count { it.status == PracticeStatus.IN_PROGRESS },
            averageScore = averageScore,
            correctRate = correctRate,
            totalMinutes = completed.sumOf { it.durationMinutes },
            recentScores = recentScores,
            courseDistribution = courseDistribution,
            weakTags = weakTags,
            recentRecords = records.take(5),
        )
    }

    private suspend fun buildWeakTags(
        graded: List<com.poxiao.app.zhijing.data.local.entity.MockAnswerEntity>,
    ): List<WeakTag> {
        if (graded.isEmpty()) return emptyList()
        val tagNames = dao.tags().associate { it.id to it.name }
        if (tagNames.isEmpty()) return emptyList()
        val tagsByQuestion = dao.allQuestionTags().groupBy { it.questionId }
        data class Stat(var total: Int = 0, var correct: Int = 0)
        val stats = mutableMapOf<String, Stat>()
        graded.forEach { answer ->
            tagsByQuestion[answer.questionId].orEmpty().forEach { link ->
                if (!tagNames.containsKey(link.tagId)) return@forEach
                val stat = stats.getOrPut(link.tagId) { Stat() }
                stat.total += 1
                if (answer.correct == true) stat.correct += 1
            }
        }
        return stats.mapNotNull { (tagId, stat) ->
            val name = tagNames[tagId] ?: return@mapNotNull null
            if (stat.total <= 0) return@mapNotNull null
            WeakTag(
                name = name,
                accuracy = (stat.correct * 100.0 / stat.total).roundToInt(),
                attempts = stat.total,
            )
        }.sortedWith(compareBy<WeakTag> { it.accuracy }.thenByDescending { it.attempts }).take(3)
    }

    suspend fun paperTitle(paperId: String): String? = dao.paper(paperId)?.title
}

private val shortDateFormatter = DateTimeFormatter.ofPattern("M/d")
private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

internal fun formatMillis(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateTimeFormatter)

internal fun formatShortDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(shortDateFormatter)
