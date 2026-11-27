package com.poxiao.app.zhijing.ui.paper.wrong

import android.content.Context
import com.poxiao.app.data.local.AppDatabase
import com.poxiao.app.notes.CourseNoteStore
import com.poxiao.app.zhijing.data.import.RoomWrongQuestionRepository
import com.poxiao.app.zhijing.data.local.dao.PaperDao
import com.poxiao.app.zhijing.data.repository.RoomPaperRepository
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.MockPaperBuilder
import com.poxiao.app.zhijing.domain.paper.MockPaperRequest
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.poxiao.app.zhijing.domain.paper.WrongQuestion
import com.poxiao.app.zhijing.domain.paper.WrongQuestionStatus
import com.poxiao.app.zhijing.ui.paper.tools.QuestionMeta
import com.poxiao.app.zhijing.ui.paper.tools.toQuestionMeta
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

internal enum class WrongSource(val label: String) {
    PAPER("模拟卷/真题"),
    NOTE("笔记练习"),
}

internal data class WrongReviewItem(
    val wrong: WrongQuestion,
    val paper: Paper?,
    val source: WrongSource = WrongSource.PAPER,
    val tags: List<String> = emptyList(),
    val noteWrongId: String? = null,
) {
    val meta: QuestionMeta get() = wrong.question.toQuestionMeta(paper)
    val isCorrected: Boolean get() = wrong.status == WrongQuestionStatus.CORRECTED
}

internal data class WrongReviewSummary(
    val total: Int,
    val pending: Int,
    val corrected: Int,
    val completionPercent: Int,
    val accuracyPercent: Int,
    val todayCount: Int,
)

internal data class WrongCourseSlice(val name: String, val count: Int, val percent: Int)

internal data class WrongTagSlice(val name: String, val count: Int, val accuracy: Int)

internal data class WrongTrendPoint(val label: String, val accuracy: Int)

internal data class WrongReviewStats(
    val summary: WrongReviewSummary,
    val courseSlices: List<WrongCourseSlice>,
    val pointSlices: List<Pair<String, Int>>,
    val weakTags: List<WrongTagSlice>,
    val trend: List<WrongTrendPoint>,
)

/**
 * 错题回炉数据层。
 *
 * 统一两个来源：
 * - 真题/模拟卷：pap_mock_answers + WrongQuestionAggregator；
 * - 笔记练习：challenge_wrong_questions + challenge_questions。
 *
 * 笔记练习错题会映射成"合成 Paper + PaperQuestion"的只读视图，
 * 进入统一列表/练习/详情；重练答对时只把 challenge_wrong_questions.resolved 置 1，
 * 不回写不存在的 pap_questions，避免污染真题表。
 */
internal class WrongReviewRepository(
    context: Context,
    private val dao: PaperDao,
) {
    private val paperRepository = RoomPaperRepository(dao)
    private val wrongRepository = RoomWrongQuestionRepository(dao)
    private val challengeDao = AppDatabase.getInstance(context.applicationContext).challengeDao()
    private val noteStore = CourseNoteStore(context)
    private val mockBuilder = MockPaperBuilder()
    private val practiceLog = context.applicationContext.getSharedPreferences("wrong_practice_log", Context.MODE_PRIVATE)

    suspend fun items(): List<WrongReviewItem> {
        val paperItems = paperItems()
        return (paperItems + noteItems())
            .sortedWith(
                compareBy<WrongReviewItem> { if (it.isCorrected) 1 else 0 }
                    .thenByDescending { it.wrong.lastWrongAt }
                    .thenByDescending { it.wrong.wrongCount },
            )
    }

    private suspend fun paperItems(): List<WrongReviewItem> {
        val papers = paperRepository.papers(null)
        val mockPapers = runCatching { dao.mockPapers() }.getOrDefault(emptyList())
        val courses = (papers.map { it.courseName } + mockPapers.map { it.courseName })
            .filter { it.isNotBlank() }
            .distinct()
        if (courses.isEmpty()) return emptyList()
        val paperById = papers.associateBy { it.id }
        val all = courses.flatMap { course ->
            runCatching { wrongRepository.wrongQuestionsForCourse(course) }.getOrDefault(emptyList())
        }
        return all
            .distinctBy { it.questionId }
            .map { wrong ->
                val tags = runCatching {
                    dao.questionTagRows(wrong.questionId).map { it.tagName }.distinct()
                }.getOrDefault(emptyList())
                WrongReviewItem(
                    wrong = wrong,
                    paper = paperById[wrong.paperId] ?: paperRepository.paper(wrong.paperId),
                    source = WrongSource.PAPER,
                    tags = tags,
                )
            }
    }

    private suspend fun noteItems(): List<WrongReviewItem> {
        val notes = runCatching { noteStore.loadNotes().filter { !it.isDeleted }.associateBy { it.id } }
            .getOrDefault(emptyMap())
        val wrongs = runCatching { challengeDao.getAllWrongQuestions() }.getOrDefault(emptyList())
        return wrongs.mapIndexedNotNull { index, wrong ->
            val note = notes[wrong.noteId] ?: return@mapIndexedNotNull null
            val question = runCatching { challengeDao.getQuestionById(wrong.questionId) }.getOrNull()
                ?: return@mapIndexedNotNull null
            val type = when (question.type.lowercase()) {
                "single_choice", "choice" -> PaperQuestionType.CHOICE
                "multi_choice" -> PaperQuestionType.MULTI_CHOICE
                "true_false", "judge" -> PaperQuestionType.TRUE_FALSE
                "fill", "cloze", "blank" -> PaperQuestionType.FILL
                else -> PaperQuestionType.SHORT
            }
            val paper = Paper(
                id = "note:${note.id}",
                title = "笔记练习 · ${note.title}",
                courseName = note.courseName.ifBlank { "课程笔记" },
                parseStatus = ParseStatus.PARSED,
            )
            val questionModel = PaperQuestion(
                id = wrong.questionId,
                paperId = paper.id,
                number = index + 1,
                type = type,
                stem = question.stem,
                options = parseJsonList(question.optionsJson),
                answer = question.answer.ifBlank { wrong.correctAnswer },
                acceptedAnswers = parseJsonList(question.acceptableAnswersJson),
                explanation = question.explanation.ifBlank { wrong.explanation },
                score = 0.0,
                difficulty = 3,
                verified = true,
            )
            val wrongModel = WrongQuestion(
                question = questionModel,
                courseName = paper.courseName,
                paperId = paper.id,
                wrongCount = 1,
                lastWrongAt = wrong.createdAt.coerceAtLeast(1L),
                lastUserAnswer = wrong.userAnswer,
                status = if (wrong.resolved) WrongQuestionStatus.CORRECTED else WrongQuestionStatus.OPEN,
                correctedAt = if (wrong.resolved) wrong.createdAt else null,
            )
            WrongReviewItem(
                wrong = wrongModel,
                paper = paper,
                source = WrongSource.NOTE,
                tags = note.knowledgePoints.take(4).ifEmpty { listOf("笔记练习") },
                noteWrongId = wrong.id,
            )
        }
    }

    suspend fun summary(itemsArg: List<WrongReviewItem>? = null): WrongReviewSummary {
        val items = itemsArg ?: items()
        val pending = items.count { !it.isCorrected }
        val corrected = items.size - pending
        val graded = dao.allMockAnswers().filter { it.correct != null }
        val paperAccuracy = if (graded.isEmpty()) {
            0
        } else {
            (graded.count { it.correct == true } * 100.0 / graded.size).roundToInt()
        }
        val noteItems = items.filter { it.source == WrongSource.NOTE }
        val paperItems = items.filter { it.source == WrongSource.PAPER }
        val noteAccuracy = if (noteItems.isEmpty()) {
            0
        } else {
            noteItems.count { it.isCorrected } * 100 / noteItems.size
        }
        val accuracy = if (items.isEmpty()) {
            0
        } else {
            (paperAccuracy * paperItems.size + noteAccuracy * noteItems.size) / items.size
        }
        val today = LocalDate.now()
        val todayCount = items.count { item ->
            val date = Instant.ofEpochMilli(item.wrong.lastWrongAt).atZone(ZoneId.systemDefault()).toLocalDate()
            date == today && !item.isCorrected
        }
        return WrongReviewSummary(
            total = items.size,
            pending = pending,
            corrected = corrected,
            completionPercent = if (items.isEmpty()) 0 else corrected * 100 / items.size,
            accuracyPercent = accuracy,
            todayCount = todayCount,
        )
    }

    suspend fun stats(itemsArg: List<WrongReviewItem>? = null): WrongReviewStats {
        val items = itemsArg ?: items()
        val summary = summary(items)
        val courseSlices = items
            .groupBy { it.wrong.courseName.ifBlank { "未标注课程" } }
            .map { (name, group) ->
                WrongCourseSlice(
                    name = name,
                    count = group.size,
                    percent = if (items.isEmpty()) 0 else group.size * 100 / items.size,
                )
            }
            .sortedByDescending { it.count }

        val pointCounts = mutableMapOf<String, Int>()
        items.forEach { item ->
            item.tags.forEach { name -> pointCounts[name] = (pointCounts[name] ?: 0) + 1 }
        }
        val pointSlices = pointCounts.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        val weakStats = mutableMapOf<String, IntArray>() // corrected, total
        items.forEach { item ->
            item.tags.forEach { name ->
                val stat = weakStats.getOrPut(name) { IntArray(2) }
                stat[1] += 1
                if (item.isCorrected) stat[0] += 1
            }
        }
        val weakTags = weakStats.entries
            .filter { it.value[1] > 0 }
            .sortedWith(compareBy<Map.Entry<String, IntArray>> { it.value[0] * 100 / it.value[1] }.thenByDescending { it.value[1] })
            .take(3)
            .map {
                WrongTagSlice(
                    name = it.key,
                    count = it.value[1],
                    accuracy = it.value[0] * 100 / it.value[1],
                )
            }

        val graded = dao.allMockAnswers().filter { it.correct != null }
        val today = LocalDate.now()
        val formatter = DateTimeFormatter.ofPattern("M/d")
        val trend = (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            val dayAnswers = graded.filter {
                Instant.ofEpochMilli(it.answeredAt).atZone(ZoneId.systemDefault()).toLocalDate() == day
            }
            val accuracy = if (dayAnswers.isEmpty()) 0 else {
                (dayAnswers.count { it.correct == true } * 100.0 / dayAnswers.size).roundToInt()
            }
            WrongTrendPoint(day.format(formatter), accuracy)
        }

        return WrongReviewStats(summary, courseSlices, pointSlices, weakTags, trend)
    }

    suspend fun markReattempted(
        item: WrongReviewItem,
        userAnswer: String,
        correct: Boolean?,
    ): Boolean {
        if (item.source == WrongSource.NOTE) {
            val id = item.noteWrongId ?: return false
            return if (correct == true) {
                val resolved = runCatching { challengeDao.resolveWrongQuestion(id) }.isSuccess
                if (resolved) recordCorrection(item.wrong.questionId)
                resolved
            } else {
                true
            }
        }
        val result = wrongRepository.markReattempted(
            questionId = item.wrong.questionId,
            userAnswer = userAnswer,
            correct = correct,
            awardedScore = if (correct == true) item.wrong.question.score else 0.0,
        )
        if (result != null && correct == true) recordCorrection(item.wrong.questionId)
        return result != null
    }

    /** 记录一次“答对订正”，用于学习日报/数据按天统计。 */
    fun recordCorrection(questionId: String, at: Long = System.currentTimeMillis()) {
        val day = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        val array = runCatching { JSONArray(practiceLog.getString(KEY, "[]")) }.getOrElse { JSONArray() }
        array.put(JSONObject().put("id", questionId).put("day", day))
        val trimmed = if (array.length() > 600) {
            JSONArray().also { target -> for (i in array.length() - 600 until array.length()) target.put(array.opt(i)) }
        } else {
            array
        }
        practiceLog.edit().putString(KEY, trimmed.toString()).apply()
    }

    /** 已记录的订正日期；同一天同一题只算一次。 */
    fun correctionDays(): List<LocalDate> {
        val array = runCatching { JSONArray(practiceLog.getString(KEY, "[]")) }.getOrElse { JSONArray() }
        val days = mutableSetOf<String>()
        for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            row.optString("id").takeIf { it.isNotBlank() }?.let { id ->
                row.optString("day").takeIf { it.isNotBlank() }?.let { day -> days += "$day|$id" }
            }
        }
        return days.mapNotNull { token -> runCatching { LocalDate.parse(token.substringBefore('|')) }.getOrNull() }
    }

    suspend fun buildWrongMock(
        items: List<WrongReviewItem>,
        questionCount: Int,
        durationMinutes: Int,
    ): MockPaper? {
        val paperItems = items.filter { it.source == WrongSource.PAPER }
        val questions = paperItems.map { it.wrong.question }.distinctBy { it.id }
        if (questions.isEmpty()) return null
        val papers = paperItems.mapNotNull { it.paper }.distinctBy { it.id }
        val result = mockBuilder.build(
            request = MockPaperRequest(
                title = "错题回炉卷",
                courseName = "错题",
                questionCount = questionCount.coerceIn(1, questions.size),
                durationMinutes = durationMinutes.coerceIn(5, 600),
                seed = MockPaperBuilder.DEFAULT_SEED,
                includeAllCourses = true,
            ),
            papers = papers,
            questions = questions,
        )
        if (result.questions.isEmpty()) return null
        paperRepository.upsertMockPaper(result.mockPaper)
        return result.mockPaper
    }

    fun masteryPercent(item: WrongReviewItem): Int {
        val base = when (item.wrong.status) {
            WrongQuestionStatus.CORRECTED -> 85
            WrongQuestionStatus.REATTEMPTED -> 60
            WrongQuestionStatus.OPEN -> 35
        }
        return (base - (item.wrong.wrongCount - 1).coerceAtLeast(0) * 4).coerceIn(20, 95)
    }

    fun priority(item: WrongReviewItem): Double {
        val q = item.wrong.question
        return item.wrong.wrongCount * 2.0 +
            q.difficulty * 1.5 +
            (q.score.coerceAtLeast(0.0) / 10.0) +
            (if (item.isCorrected) 0.0 else 10.0)
    }
}

internal class WrongReasonStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("wrong_reasons", Context.MODE_PRIVATE)

    fun reason(questionId: String): String {
        val raw = prefs.getString(KEY, null) ?: return DEFAULT
        return runCatching { JSONObject(raw).optString(questionId, DEFAULT) }.getOrDefault(DEFAULT)
    }

    fun save(questionId: String, reason: String) {
        val raw = prefs.getString(KEY, null)
        val json = runCatching { JSONObject(raw.orEmpty()) }.getOrElse { JSONObject() }
        json.put(questionId, reason)
        prefs.edit().putString(KEY, json.toString()).apply()
    }

    companion object {
        val OPTIONS = listOf("概念不清", "计算错", "审题错", "未作答", "其他")
        const val DEFAULT = "未标注"
        private const val KEY = "reasons_v1"
    }
}

private const val KEY = "events_v1"

private fun parseJsonList(raw: String): List<String> = runCatching {
    val array = JSONArray(raw)
    buildList {
        for (i in 0 until array.length()) {
            array.optString(i).takeIf { it.isNotBlank() }?.let(::add)
        }
    }
}.getOrDefault(emptyList())

internal fun WrongReviewItem.dateLabel(): String =
    Instant.ofEpochMilli(wrong.lastWrongAt).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
