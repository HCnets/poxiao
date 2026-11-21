package com.poxiao.app.ui.unified

import com.poxiao.app.review.ReviewItem
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.ui.FocusRecord
import com.poxiao.app.ui.ScheduleExtraEvent
import com.poxiao.app.ui.workflow.WorkflowExecution

/**
 * 统一领域快照：全应用唯一的状态数据源。
 *
 * 所有页面（首页、指挥中心、分析页、导出中心、助手上下文）
 * 必须从本快照读取数据，不允许各自重新加载 SharedPreferences。
 *
 * 由 [UnifiedSnapshotLoader.load] 一次性加载。
 */
internal data class UnifiedDomainSnapshot(
    val todoTasks: List<TodoTask>,
    val focusRecords: List<FocusRecord>,
    val reviewItems: List<ReviewItem>,
    val activeWorkflows: List<WorkflowExecution>,
    val historyWorkflows: List<WorkflowExecution>,
    val learnedVocabCount: Int,
    val vocabStreakDays: Int,
    val scheduleJson: org.json.JSONObject? = null,
    val scheduleEvents: List<ScheduleExtraEvent> = emptyList(),
    val gradeCacheRaw: String = "",
    val noteCount: Int = 0,
    val noteCourseCount: Int = 0,
) {
    // ── 派生统计（构造时一次性计算，避免重复解析）──

    val pendingTodoCount: Int = todoTasks.count { !it.done }
    val doneTodoCount: Int = todoTasks.count { it.done }
    val highPriorityTodo: TodoTask? = todoTasks.firstOrNull { !it.done && it.priority == com.poxiao.app.todo.TodoPriority.High }

    val weekFocusMinutes: Int
    val todayFocusMinutes: Int
    val daysSinceLastFocus: Int
    val overdueReviewCount: Int
    val mostUrgentReview: ReviewItem?
    val activeWorkflowCount: Int = activeWorkflows.count { it.status == com.poxiao.app.ui.workflow.WorkflowStatus.Running }

    init {
        val formatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        val now = System.currentTimeMillis()
        val today = java.time.LocalDate.now()
        val weekStart = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))

        var weekMinutes = 0
        var todayMinutes = 0
        var lastDate: java.time.LocalDate? = null

        for (record in focusRecords) {
            val date = runCatching { java.time.LocalDateTime.parse(record.finishedAt, formatter) }.getOrNull()?.toLocalDate()
            if (date != null) {
                if (!date.isBefore(weekStart)) weekMinutes += record.seconds / 60
                if (date == today) todayMinutes += record.seconds / 60
                if (lastDate == null || date.isAfter(lastDate)) lastDate = date
            }
        }

        weekFocusMinutes = weekMinutes
        todayFocusMinutes = todayMinutes
        val resolvedLastDate = lastDate
        daysSinceLastFocus = if (resolvedLastDate != null) today.toEpochDay().toInt() - resolvedLastDate.toEpochDay().toInt() else 999

        overdueReviewCount = reviewItems.count { it.nextReviewAt < now }
        mostUrgentReview = reviewItems.filter { it.nextReviewAt <= now }.minByOrNull { it.nextReviewAt }
    }
}
