package com.poxiao.app.ui

import com.poxiao.app.data.FeedCard
import com.poxiao.app.notes.CourseNote
import com.poxiao.app.review.ReviewItem
import com.poxiao.app.review.ReviewPlannerStore
import com.poxiao.app.schedule.*
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.ui.theme.PoxiaoThemeState

internal fun buildHomeWelcomeSummary(
    nextCourse: com.poxiao.app.schedule.AcademicCourseBlock?,
    priorityTodo: TodoTask?,
    urgentReviewItem: ReviewItem?,
    boundTask: String,
    topFocusTask: FocusTaskStat?,
): HomeWelcomeSummary {
    return HomeWelcomeSummary(
        nextCourseSubtitle = nextCourse?.let {
            "${it.courseName} · ${it.classroom.ifBlank { "教室待补充" }}"
        } ?: "打开今日课程与考试周",
        priorityTodoTitle = priorityTodo?.title ?: "打开待办查看当前优先项",
        urgentReviewTitle = urgentReviewItem?.noteTitle ?: "查看今天应推进的复习项",
        pomodoroSubtitle = boundTask.ifBlank {
            topFocusTask?.let { "${it.minutes} 分钟累计" } ?: "开始一轮专注"
        },
    )
}

/** v1.31.0 Forge B3-FIX-03: 首页快速检索 CourseNote 统一搜索匹配 */
private fun CourseNote.matchesHomeSearch(keyword: String): Boolean {
    return courseName.contains(keyword, ignoreCase = true) ||
        title.contains(keyword, ignoreCase = true) ||
        content.contains(keyword, ignoreCase = true) ||
        tags.any { tag -> tag.contains(keyword, ignoreCase = true) } ||
        knowledgePoints.any { point -> point.contains(keyword, ignoreCase = true) } ||
        groupName.contains(keyword, ignoreCase = true) ||
        attachments.any { attachment -> attachment.displayName.contains(keyword, ignoreCase = true) || attachment.parsedTextPreview.contains(keyword, ignoreCase = true) }
}

internal fun buildHomeLocalSearchResults(
    searchQuery: String,
    cachedSchedule: AcademicUiState?,
    todoTasks: List<TodoTask>,
    buildingCandidates: List<String>,
    courseNotes: List<CourseNote>,
): List<HomeSearchResult> {
    if (searchQuery.isBlank()) return emptyList()
    val keyword = searchQuery.trim()
    return buildList {
        cachedSchedule?.weekSchedule?.courses
            ?.filter {
                it.courseName.contains(keyword, ignoreCase = true) ||
                    it.teacher.contains(keyword, ignoreCase = true) ||
                    it.classroom.contains(keyword, ignoreCase = true)
            }
            ?.distinctBy { "${it.courseName}_${it.classroom}_${it.teacher}_${it.dayOfWeek}_${it.majorIndex}" }
            ?.take(6)
            ?.forEach { course ->
                add(
                    HomeSearchResult(
                        id = "course_${course.courseName}_${course.dayOfWeek}_${course.majorIndex}",
                        category = HomeSearchCategory.Course,
                        title = course.courseName,
                        subtitle = course.teacher.ifBlank { "教师待补充" },
                        detail = course.classroom.ifBlank { "教室待补充" },
                    ),
                )
            }
        courseNotes.filter {
            it.matchesHomeSearch(keyword)
        }.take(6).forEach { note ->
            add(
                HomeSearchResult(
                    id = "note_${note.id}",
                    category = HomeSearchCategory.Note,
                    title = note.courseName,
                    subtitle = note.title,
                    detail = buildList {
                        if (note.groupName.isNotBlank()) add("分组：${note.groupName}")
                        addAll(note.tags.take(2))
                        if (note.attachments.isNotEmpty()) add("附件 ${note.attachments.size} 个")
                    }.joinToString(" · ").ifBlank { "课程笔记" },
                ),
            )
        }
        todoTasks.filter {
            it.title.contains(keyword, ignoreCase = true) ||
                it.note.contains(keyword, ignoreCase = true) ||
                it.tags.any { tag -> tag.contains(keyword, ignoreCase = true) }
        }.take(6).forEach { task ->
            add(
                HomeSearchResult(
                    id = "todo_${task.id}",
                    category = HomeSearchCategory.Todo,
                    title = task.title,
                    subtitle = task.listName,
                    detail = task.dueText,
                ),
            )
        }
        buildingCandidates.filter { it.contains(keyword, ignoreCase = true) }
            .take(6)
            .forEach { building ->
                add(
                    HomeSearchResult(
                        id = "building_$building",
                        category = HomeSearchCategory.Building,
                        title = building,
                        subtitle = "校园地图",
                        detail = "点击前往地图与导航",
                    ),
                )
            }
    }
}

internal fun buildHomeGradeSearchResults(
    searchQuery: String,
    liveCards: List<FeedCard>,
    cachedCards: List<FeedCard>,
): List<HomeSearchResult> {
    if (searchQuery.isBlank()) return emptyList()
    val keyword = searchQuery.trim()
    val liveMatches = liveCards.filter {
        it.title.contains(keyword, ignoreCase = true) ||
            it.description.contains(keyword, ignoreCase = true) ||
            it.source.contains(keyword, ignoreCase = true)
    }
    val fallbackMatches = cachedCards.filter {
        it.title.contains(keyword, ignoreCase = true) ||
            it.description.contains(keyword, ignoreCase = true) ||
            it.source.contains(keyword, ignoreCase = true)
    }
    return (if (liveMatches.isNotEmpty()) liveMatches else fallbackMatches).take(6).map { card ->
        HomeSearchResult(
            id = "grade_${card.id}",
            category = HomeSearchCategory.Grade,
            title = card.title,
            subtitle = card.source,
            detail = card.description,
        )
    }
}
