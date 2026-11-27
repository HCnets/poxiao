package com.poxiao.app.insights.study

import android.content.Context
import com.poxiao.app.data.local.AppDatabase
import com.poxiao.app.notes.CourseNoteStore
import com.poxiao.app.review.ReviewItem
import com.poxiao.app.review.ReviewPlannerStore
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.ui.FocusRecord
import com.poxiao.app.ui.loadFocusRecords
import com.poxiao.app.ui.loadTodoTasks
import com.poxiao.app.zhijing.data.local.dao.PaperDao
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
import com.poxiao.app.zhijing.ui.paper.wrong.WrongReviewItem
import com.poxiao.app.zhijing.ui.paper.wrong.WrongReviewRepository
import com.poxiao.app.zhijing.ui.paper.wrong.WrongReviewStats
import com.poxiao.app.zhijing.ui.paper.wrong.WrongSource
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt
import org.json.JSONArray

internal data class StudyDayStat(
    val date: LocalDate,
    val focusMinutes: Int,
    val tasksDone: Int,
    val wrongCorrected: Int,
    val focusSessions: Int = 0,
) {
    val studyMinutes: Int get() = focusMinutes
}

internal data class StudyTaskRow(
    val id: String,
    val title: String,
    val course: String,
    val minutes: Int,
    val done: Boolean,
)

internal data class StudyPaperRef(
    val id: String,
    val title: String,
    val subtitle: String,
    val isMock: Boolean,
)

internal data class StudyWrongSample(
    val questionId: String,
    val typeLabel: String,
    val sourceLabel: String,
    val stem: String,
    val options: List<String>,
    val correctAnswer: String,
    val userAnswer: String,
    val explanation: String,
    val paperId: String,
    val isNote: Boolean,
    val isMockPaper: Boolean = false,
)

internal data class StudyWeakPointModel(
    val name: String,
    val course: String,
    val wrongCount: Int,
    val masteryPercent: Int,
    val lastWrongAt: Long,
    val questionCount: Int,
    val paperCount: Int,
    val mockCount: Int,
    val correctedSiblings: Int,
    val sample: StudyWrongSample? = null,
) {
    val lastWrongLabel: String
        get() = if (lastWrongAt <= 0L) {
            "暂无记录"
        } else {
            Instant.ofEpochMilli(lastWrongAt).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("M月d日"))
        }
}

internal data class StudyCourseModel(
    val name: String,
    val minutes: Int,
    val focusCount: Int,
    val tasksDone: Int,
    val wrongCount: Int,
    val masteryPercent: Int,
    val paperCount: Int,
    val mockCount: Int,
    val weeklyMinutes: List<Int>,
    val weakPoints: List<StudyWeakPointModel>,
    val papers: List<StudyPaperRef> = emptyList(),
    val knowledgeTotal: Int = 0,
    val knowledgeMastered: Int = 0,
    val knowledgeLearning: Int = 0,
    val knowledgeUnmastered: Int = 0,
)

internal data class StudySnapshot(
    val today: StudyDayStat,
    val yesterday: StudyDayStat,
    val days: List<StudyDayStat>,
    val monthDays: List<StudyDayStat>,
    val termWeeks: List<StudyDayStat>,
    val weekFocusMinutes: Int,
    val previousWeekFocusMinutes: Int,
    val previousWeekFocusSessions: Int,
    val previousWeekTasksDone: Int,
    val previousWeekWrongCorrected: Int,
    val weekStudyDays: Int,
    val weekWrongCorrected: Int,
    val tasks: List<StudyTaskRow>,
    val courses: List<StudyCourseModel>,
    val weakPoints: List<StudyWeakPointModel>,
    val masteryPercent: Int,
    val accuracyPercent: Int,
    val streakDays: Int,
    val totalFocusMinutes: Int,
    val totalFocusSessions: Int,
    val taskTotal: Int,
    val taskDone: Int,
) {
    val taskCompletionPercent: Int
        get() = if (taskTotal == 0) 0 else (taskDone * 100.0 / taskTotal).roundToInt()
}

/**
 * 学习日报/学习数据的唯一聚合层。
 *
 * 只读现有 Store：专注记录、待办、复习计划、课程笔记、错题回炉。
 * 页面不直接读 SharedPreferences，避免每个页面各算一套口径。
 */
private val GENERIC_COURSES = setOf("综合", "Data", "错题", "未标注课程", "其他", "")

internal class StudyInsightRepository(
    context: Context,
    private val paperDao: PaperDao = ZhijingDatabase.get(context.applicationContext).paperDao(),
) {
    private val appContext = context.applicationContext
    private val todoPrefs = appContext.getSharedPreferences("todo_board", Context.MODE_PRIVATE)
    private val focusPrefs = appContext.getSharedPreferences("focus_records", Context.MODE_PRIVATE)
    private val noteStore = CourseNoteStore(appContext)
    private val reviewStore = ReviewPlannerStore(appContext)
    private val wrongRepository = WrongReviewRepository(appContext, paperDao)

    suspend fun load(): StudySnapshot {
        val today = LocalDate.now()
        val focus = loadFocusRecords(focusPrefs)
        val tasks = loadTodoTasks(todoPrefs)
        val reviews = reviewStore.loadItems()
        val notes = noteStore.loadNotes()
        val wrongItems = runCatching { wrongRepository.items() }.getOrDefault(emptyList())
        val wrongStats = runCatching { wrongRepository.stats(wrongItems) }.getOrNull()
        val correctionDays = runCatching { wrongRepository.correctionDays() }.getOrDefault(emptyList())
        val papers = runCatching { paperDao.papers() }.getOrDefault(emptyList())
        val mockPapers = runCatching { paperDao.mockPapers() }.getOrDefault(emptyList())
        val paperQuestionCounts = papers.associate { paper ->
            paper.id to runCatching { paperDao.questionCount(paper.id) }.getOrDefault(0)
        }
        val mockQuestionCounts = mockPapers.associate { mock ->
            mock.id to runCatching { JSONArray(mock.questionIdsJson).length() }.getOrDefault(0)
        }

        val focusByDay = focus.groupBy { record -> parseDay(record.finishedAt) }
        val tasksByDay = tasks
            .filter { it.done && it.completedAt.isNotBlank() }
            .groupBy { parseDay(it.completedAt) }
        val correctionsByDay = correctionDays.groupingBy { it }.eachCount()
        val wrongByDay = wrongItems.groupBy { dayOfMillis(it.wrong.lastWrongAt) }

        fun dayStat(date: LocalDate): StudyDayStat {
            val records = focusByDay[date].orEmpty()
            return StudyDayStat(
                date = date,
                focusMinutes = records.sumOf { it.seconds / 60 },
                tasksDone = tasksByDay[date].orEmpty().size,
                wrongCorrected = correctionsByDay[date] ?: 0,
                focusSessions = records.size,
            )
        }

        val days = (6 downTo 0).map { offset -> dayStat(today.minusDays(offset.toLong())) }
        val monthDays = (29 downTo 0).map { offset -> dayStat(today.minusDays(offset.toLong())) }
        val todayStat = days.last()
        val yesterdayStat = dayStat(today.minusDays(1))
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekDays = (0..6).map { offset -> dayStat(weekStart.plusDays(offset.toLong())) }
        val weekFocusMinutes = weekDays.sumOf { it.focusMinutes }
        val previousWeekDays = (-7..-1).map { offset -> dayStat(today.plusDays(offset.toLong())) }
        val termWeeks = (15 downTo 0).map { weeksAgo ->
            val start = weekStart.minusWeeks(weeksAgo.toLong())
            val week = (0..6).map { offset -> dayStat(start.plusDays(offset.toLong())) }
            StudyDayStat(
                date = start,
                focusMinutes = week.sumOf { it.focusMinutes },
                tasksDone = week.sumOf { it.tasksDone },
                wrongCorrected = week.sumOf { it.wrongCorrected },
                focusSessions = week.sumOf { it.focusSessions },
            )
        }

        val initialCourseNames = (reviews.map { it.courseName } +
            wrongItems.map { it.wrong.courseName } +
            notes.map { it.courseName })
            .filter { it.isNotBlank() && it !in GENERIC_COURSES }
            .distinct()
        val courseNames = (initialCourseNames + tasks.map { matchCourse(it, initialCourseNames) })
            .filter { it.isNotBlank() && it != "其他" }.distinct()

        val weakPoints = buildWeakPoints(wrongItems, initialCourseNames)
        val courses = buildCourses(
            names = courseNames,
            focus = focus,
            tasks = tasks,
            reviews = reviews,
            wrongItems = wrongItems,
            papers = papers,
            mockPapers = mockPapers,
            paperQuestionCounts = paperQuestionCounts,
            mockQuestionCounts = mockQuestionCounts,
            weakPoints = weakPoints,
            today = today,
        )
        val totalFocusMinutes = focus.sumOf { it.seconds / 60 }
        val mastery = if (reviews.isNotEmpty()) {
            (reviews.map { it.mastery.toDouble() }.average() * 100).roundToInt().coerceIn(0, 100)
        } else {
            wrongStats?.summary?.accuracyPercent ?: 0
        }
        val activityDays = (
            focusByDay.keys.filterNotNull() +
                tasksByDay.keys.filterNotNull() +
                correctionDays +
                wrongItems.map { dayOfMillis(it.wrong.lastWrongAt) }
            ).filter { !it.isAfter(today) }.toSet()

        return StudySnapshot(
            today = todayStat,
            yesterday = yesterdayStat,
            days = days,
            weekFocusMinutes = weekFocusMinutes,
            weekStudyDays = weekDays.count { it.focusMinutes > 0 || it.tasksDone > 0 || it.wrongCorrected > 0 },
            weekWrongCorrected = weekDays.sumOf { it.wrongCorrected },
            previousWeekFocusMinutes = previousWeekDays.sumOf { it.focusMinutes },
            previousWeekFocusSessions = previousWeekDays.sumOf { it.focusSessions },
            previousWeekTasksDone = previousWeekDays.sumOf { it.tasksDone },
            previousWeekWrongCorrected = previousWeekDays.sumOf { it.wrongCorrected },
            monthDays = monthDays,
            termWeeks = termWeeks,
            tasks = buildTodayTasks(tasks, focus, reviews, notes),
            courses = courses,
            weakPoints = weakPoints,
            masteryPercent = mastery,
            accuracyPercent = wrongStats?.summary?.accuracyPercent ?: 0,
            streakDays = streak(activityDays, today),
            totalFocusMinutes = totalFocusMinutes,
            totalFocusSessions = focus.size,
            taskTotal = tasks.size,
            taskDone = tasks.count { it.done },
        )
    }

    private fun buildTodayTasks(
        tasks: List<TodoTask>,
        focus: List<FocusRecord>,
        reviews: List<ReviewItem>,
        notes: List<com.poxiao.app.notes.CourseNote>,
    ): List<StudyTaskRow> {
        val coursePool = (reviews.map { it.courseName } + notes.map { it.courseName }).filter { it.isNotBlank() }.distinct()
        val ordered = tasks.sortedWith(
            compareByDescending<TodoTask> { it.pinned }
                .thenBy { it.priority.ordinal }
                .thenBy { it.done },
        )
        return ordered.take(3).map { task ->
            val course = matchCourse(task, coursePool)
            val focusedMinutes = focus
                .filter { it.taskTitle.isNotBlank() && (task.title.contains(it.taskTitle) || it.taskTitle.contains(task.title)) }
                .sumOf { it.seconds / 60 }
            val minutes = if (focusedMinutes > 0) focusedMinutes else (task.focusGoal * 25).coerceAtLeast(25)
            StudyTaskRow(
                id = task.id,
                title = task.title,
                course = course.ifBlank { task.listName }.let { if (it.contains("日课")) "今日学习" else it }.ifBlank { "今日任务" },
                minutes = minutes,
                done = task.done,
            )
        }
    }

    private fun buildCourses(
        names: List<String>,
        focus: List<FocusRecord>,
        tasks: List<TodoTask>,
        reviews: List<ReviewItem>,
        wrongItems: List<WrongReviewItem>,
        papers: List<com.poxiao.app.zhijing.data.local.entity.PaperEntity>,
        mockPapers: List<com.poxiao.app.zhijing.data.local.entity.MockPaperEntity>,
        paperQuestionCounts: Map<String, Int>,
        mockQuestionCounts: Map<String, Int>,
        weakPoints: List<StudyWeakPointModel>,
        today: LocalDate,
    ): List<StudyCourseModel> {
        if (names.isEmpty()) return emptyList()
        val weekStarts = (3 downTo 0).map { weeksAgo ->
            today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(weeksAgo.toLong())
        }
        val result = names.map { name ->
            val courseFocus = if (names.size == 1) {
                focus
            } else {
                focus.filter { record ->
                    record.taskTitle.contains(name) || tasks.any { it.title == record.taskTitle && matchCourse(it, names) == name }
                }
            }
            val courseReviews = reviews.filter { it.courseName == name }
            val courseWrongs = wrongItems.filter { courseFor(it, names) == name }
            val correct = courseWrongs.count { it.isCorrected }
            val mastery = when {
                courseReviews.isNotEmpty() -> (courseReviews.map { it.mastery.toDouble() }.average() * 100).roundToInt()
                courseWrongs.isNotEmpty() -> (45 + correct * 45 / courseWrongs.size).coerceIn(30, 95)
                else -> 0
            }
            val courseWeakPoints = weakPoints.filter { it.course == name }.take(3)
            StudyCourseModel(
                name = name,
                minutes = courseFocus.sumOf { it.seconds / 60 },
                focusCount = courseFocus.size,
                tasksDone = tasks.count { it.done && matchCourse(it, names) == name },
                wrongCount = courseWrongs.size,
                masteryPercent = mastery.coerceIn(0, 100),
                paperCount = papers.count { it.courseName == name },
                mockCount = mockPapers.count { it.courseName == name },
                weeklyMinutes = weekStarts.map { start ->
                    courseFocus.filter { record ->
                        val day = parseDay(record.finishedAt) ?: return@filter false
                        !day.isBefore(start) && day.isBefore(start.plusWeeks(1))
                    }.sumOf { it.seconds / 60 }
                },
                weakPoints = courseWeakPoints,
                papers = buildList {
                    papers.filter { it.courseName == name || it.title.contains(name) }.take(3).forEach { paper ->
                        add(
                            StudyPaperRef(
                                id = paper.id,
                                title = paper.title,
                                subtitle = "${paper.year ?: ""} 年 · ${paperQuestionCounts[paper.id] ?: 0} 题",
                                isMock = false,
                            ),
                        )
                    }
                    mockPapers.filter { it.courseName == name || it.title.contains(name) }.take(3).forEach { mock ->
                        add(
                            StudyPaperRef(
                                id = mock.id,
                                title = mock.title,
                                subtitle = "模拟练习 · ${mockQuestionCounts[mock.id] ?: 0} 题",
                                isMock = true,
                            ),
                        )
                    }
                },
                knowledgeTotal = if (courseReviews.isNotEmpty()) courseReviews.size else courseWeakPoints.size,
                knowledgeMastered = if (courseReviews.isNotEmpty()) {
                    courseReviews.count { it.mastery >= 0.8f }
                } else {
                    courseWeakPoints.count { it.masteryPercent >= 60 }
                },
                knowledgeLearning = if (courseReviews.isNotEmpty()) {
                    courseReviews.count { it.mastery >= 0.5f && it.mastery < 0.8f }
                } else {
                    courseWeakPoints.count { it.masteryPercent in 40..59 }
                },
                knowledgeUnmastered = if (courseReviews.isNotEmpty()) {
                    courseReviews.count { it.mastery < 0.5f }
                } else {
                    courseWeakPoints.count { it.masteryPercent < 40 }
                },
            )
        }.sortedWith(compareByDescending<StudyCourseModel> { it.minutes }.thenByDescending { it.wrongCount })
        val totalMinutes = focus.sumOf { it.seconds / 60 }
        val assignedMinutes = result.sumOf { it.minutes }
        val remainder = (totalMinutes - assignedMinutes).coerceAtLeast(0)
        return if (remainder > 0) {
            (result + StudyCourseModel(
                name = "其他",
                minutes = remainder,
                focusCount = 0,
                tasksDone = 0,
                wrongCount = 0,
                masteryPercent = 0,
                paperCount = 0,
                mockCount = 0,
                weeklyMinutes = List(4) { 0 },
                weakPoints = emptyList(),
            )).sortedWith(compareByDescending<StudyCourseModel> { it.minutes })
        } else {
            result
        }
    }

    private fun buildWeakPoints(items: List<WrongReviewItem>, knownCourses: List<String>): List<StudyWeakPointModel> {
        return items
            .flatMap { item -> item.tags.distinct().map { tag -> tag to item } }
            .groupBy({ it.first }, { it.second })
            .map { (tag, group) ->
                val distinctItems = group.distinctBy { it.wrong.questionId }
                val mastery = distinctItems.map { wrongRepository.masteryPercent(it) }.average().roundToInt()
                StudyWeakPointModel(
                    name = tag,
                    course = courseFor(
                        distinctItems.groupingBy { courseFor(it, knownCourses) }.eachCount().maxByOrNull { it.value }?.key.orEmpty(),
                        knownCourses,
                    ),
                    wrongCount = distinctItems.sumOf { it.wrong.wrongCount.coerceAtLeast(1) },
                    masteryPercent = mastery.coerceIn(0, 100),
                    lastWrongAt = distinctItems.maxOfOrNull { it.wrong.lastWrongAt } ?: 0L,
                    questionCount = distinctItems.size,
                    paperCount = distinctItems.count { it.source == WrongSource.PAPER && !isMockPaper(it) },
                    mockCount = distinctItems.count { it.source == WrongSource.PAPER && isMockPaper(it) },
                    correctedSiblings = distinctItems.count { it.isCorrected },
                    sample = distinctItems
                        .sortedWith(compareByDescending<WrongReviewItem> { it.wrong.lastWrongAt }.thenByDescending { it.wrong.wrongCount })
                        .firstOrNull()
                        ?.let { item ->
                            StudyWrongSample(
                                questionId = item.wrong.questionId,
                                typeLabel = item.meta.typeLabel,
                                sourceLabel = if (item.source == WrongSource.NOTE) "笔记练习" else item.paper?.title.orEmpty().ifBlank { "真题/模拟卷" },
                                stem = item.wrong.question.stem,
                                options = item.wrong.question.options,
                                correctAnswer = item.wrong.question.answer,
                                userAnswer = item.wrong.lastUserAnswer,
                                explanation = item.wrong.question.explanation,
                                paperId = item.wrong.paperId,
                                isNote = item.source == WrongSource.NOTE,
                                isMockPaper = item.source == WrongSource.PAPER && isMockPaper(item),
                            )
                        },
                )
            }
            .sortedWith(compareByDescending<StudyWeakPointModel> { it.wrongCount }.thenBy { it.masteryPercent })
    }

    private fun isMockPaper(item: WrongReviewItem): Boolean {
        val title = item.paper?.title.orEmpty()
        return title.contains("模拟") || item.wrong.paperId.startsWith("mock", ignoreCase = true)
    }

    private fun courseFor(raw: String, knownCourses: List<String>): String {
        if (raw.isNotBlank() && raw !in GENERIC_COURSES) return raw
        return knownCourses.firstOrNull().orEmpty()
    }

    private fun courseFor(item: WrongReviewItem, knownCourses: List<String>): String {
        val raw = item.wrong.courseName
        if (raw.isNotBlank() && raw !in GENERIC_COURSES) return raw
        val title = item.paper?.title.orEmpty()
        return knownCourses.firstOrNull { title.contains(it) } ?: knownCourses.firstOrNull().orEmpty()
    }

    private fun matchCourse(task: TodoTask, courseNames: List<String>): String {
        val haystack = buildString {
            append(task.title).append(' ')
            append(task.note).append(' ')
            append(task.listName).append(' ')
            task.tags.forEach { append(it).append(' ') }
        }
        return courseNames.firstOrNull { it.isNotBlank() && haystack.contains(it) }.orEmpty()
    }

    private fun parseDay(raw: String): LocalDate? {
        if (raw.isBlank()) return null
        return runCatching { LocalDate.parse(raw.take(10)) }.getOrNull()
            ?: runCatching {
                LocalDateTime.parse(raw, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")).toLocalDate()
            }.getOrNull()
    }

    private fun dayOfMillis(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

    private fun streak(activityDays: Set<LocalDate>, today: LocalDate): Int {
        if (activityDays.isEmpty()) return 0
        var cursor = if (today in activityDays) today else today.minusDays(1)
        if (cursor !in activityDays) return 0
        var count = 0
        while (cursor in activityDays) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }
}
