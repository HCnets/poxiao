package com.poxiao.app.ui.unified

import com.poxiao.app.ui.nexus.AgentAlert
import com.poxiao.app.ui.nexus.AgentBriefing
import com.poxiao.app.ui.nexus.AgentGoal
import com.poxiao.app.ui.nexus.AgentWeeklyReport
import com.poxiao.app.ui.nexus.StructuredActionPlan
import com.poxiao.app.ui.reactor.ReactorPlanningEngine
import com.poxiao.app.ui.workflow.WorkflowStatus
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 统一摘要引擎：从 [UnifiedDomainSnapshot] 生成全应用所需的各类摘要。
 *
 * 本引擎是全应用唯一的跨域摘要生成点。
 * 首页、指挥中心、分析页、导出中心、助手上下文都必须从这里消费摘要。
 * 不允许各页面自行计算跨域摘要。
 *
 * v1.22.0 Reactor: 主动层核心逻辑已正式迁入 ReactorPlanningEngine。
 * 本引擎现在委托 ReactorPlanningEngine 处理主动层，
 * 不再委托已降级为兼容层的 ProactiveAgentEngine。
 */
internal object UnifiedSummaryEngine {

    private val dateFormatter = DateTimeFormatter.ofPattern("M月d日")

    // ── 指挥中心摘要（委托 ReactorPlanningEngine，不再委托 ProactiveAgentEngine）──

    fun buildBriefing(snapshot: UnifiedDomainSnapshot, goals: List<AgentGoal>): AgentBriefing {
        return ReactorPlanningEngine.buildBriefing(snapshot, goals)
    }

    fun buildAlerts(snapshot: UnifiedDomainSnapshot): List<AgentAlert> {
        return ReactorPlanningEngine.buildAlerts(snapshot)
    }

    fun buildActionPlans(alerts: List<AgentAlert>, briefing: AgentBriefing): List<StructuredActionPlan> {
        return ReactorPlanningEngine.buildActionPlans(alerts, briefing)
    }

    fun buildWeeklyReport(
        snapshot: UnifiedDomainSnapshot,
        alerts: List<AgentAlert>,
    ): AgentWeeklyReport {
        return ReactorPlanningEngine.buildWeeklyReport(snapshot, alerts)
    }

    fun computeGoalCurrentValue(
        goal: AgentGoal,
        snapshot: UnifiedDomainSnapshot,
    ): Int {
        return ReactorPlanningEngine.computeGoalCurrentValue(goal, snapshot)
    }

    // ── 首页轻量摘要 ──

    /** 首页快照卡摘要：单条状态概览，不再多块并行 */
    fun buildHomeSnapshotSummary(snapshot: UnifiedDomainSnapshot): HomeSnapshotSummary {
        val today = LocalDate.now()
        val highPriority = snapshot.highPriorityTodo
        val urgentReview = snapshot.mostUrgentReview
        val activeWf = snapshot.activeWorkflows.firstOrNull { it.status == WorkflowStatus.Running }

        // 单条 headline：优先级 > 复习 > 工作流 > 默认
        val headline = when {
            highPriority != null -> "待办 ${snapshot.pendingTodoCount} 项，优先：${highPriority.title}"
            urgentReview != null -> "复习 ${snapshot.overdueReviewCount} 项逾期，${urgentReview.noteTitle} 最紧急"
            activeWf != null -> "工作流「${activeWf.intent.title}」执行中"
            snapshot.pendingTodoCount == 0 -> "待办清零，状态良好"
            else -> "待办 ${snapshot.pendingTodoCount} 项"
        }

        // 今日课表计数
        val todayCourseCount = snapshot.scheduleJson?.let { json ->
            runCatching {
                val week = json.optJSONObject("weekSchedule")
                val todayDow = today.dayOfWeek.value
                val courses = week?.optJSONArray("courses")
                courses?.let { arr ->
                    (0 until arr.length()).count { i ->
                        arr.optJSONObject(i)?.optInt("dayOfWeek") == todayDow
                    }
                } ?: 0
            }.getOrDefault(0)
        } ?: 0

        // 关键指标
        val stats = listOf(
            HomeSnapshotStat("待办", "${snapshot.pendingTodoCount}", "项"),
            HomeSnapshotStat("今日专注", "${snapshot.todayFocusMinutes}", "分钟"),
            HomeSnapshotStat("本周专注", "${snapshot.weekFocusMinutes}", "分钟"),
            HomeSnapshotStat("复习逾期", "${snapshot.overdueReviewCount}", "项"),
        )

        return HomeSnapshotSummary(
            date = today.format(dateFormatter),
            headline = headline,
            stats = stats,
            hasActiveWorkflow = activeWf != null,
            hasOverdueReview = snapshot.overdueReviewCount > 0,
            hasHighPriorityTodo = highPriority != null,
            todayCourseCount = todayCourseCount,
            activeWorkflowTitle = activeWf?.intent?.title,
            vocabStreakDays = snapshot.vocabStreakDays,
            urgentReviewTitle = urgentReview?.noteTitle,
        )
    }

    // ── 助手上下文摘要 ──

    /** 为 AI 助手生成上下文摘要，替代 AppSummaryProvider 的独立计算 */
    fun buildAssistantContext(snapshot: UnifiedDomainSnapshot): List<AssistantContextLine> {
        val lines = mutableListOf<AssistantContextLine>()

        // 待办
        if (snapshot.pendingTodoCount > 0) {
            val priority = snapshot.highPriorityTodo
            val body = if (priority != null) {
                "当前还有 ${snapshot.pendingTodoCount} 项待办，优先事项是${priority.title}。"
            } else {
                "当前还有 ${snapshot.pendingTodoCount} 项待办。"
            }
            lines.add(AssistantContextLine(id = "todo_pending", source = "待办", body = body, priority = 6))
        }

        // 专注
        if (snapshot.weekFocusMinutes > 0) {
            lines.add(AssistantContextLine(
                id = "focus_summary",
                source = "番茄钟",
                body = "本周累计专注 ${snapshot.weekFocusMinutes} 分钟。",
                priority = 3,
            ))
        }

        // 复习
        if (snapshot.overdueReviewCount > 0) {
            val urgent = snapshot.mostUrgentReview
            val body = if (urgent != null) {
                "当前有 ${snapshot.overdueReviewCount} 项复习逾期，最紧急的是《${urgent.noteTitle}》。"
            } else {
                "当前有 ${snapshot.overdueReviewCount} 项复习逾期。"
            }
            lines.add(AssistantContextLine(id = "review_overdue", source = "复习计划", body = body, priority = 7))
        }

        // 工作流
        val activeWf = snapshot.activeWorkflows.firstOrNull { it.status == WorkflowStatus.Running }
        if (activeWf != null) {
            lines.add(AssistantContextLine(
                id = "workflow_active",
                source = "工作流",
                body = "当前有工作流「${activeWf.intent.title}」执行中。",
                priority = 5,
            ))
        }

        return lines.sortedByDescending { it.priority }
    }

    // ── 导出摘要 ──

    /** 为导出中心生成各域摘要，替代 ExportCenterScreen 的独立计算 */
    fun buildExportSummary(snapshot: UnifiedDomainSnapshot): ExportDomainSummary {
        return ExportDomainSummary(
            todoPending = snapshot.pendingTodoCount,
            todoDone = snapshot.doneTodoCount,
            focusWeekMinutes = snapshot.weekFocusMinutes,
            focusTotalRecords = snapshot.focusRecords.size,
            reviewTotal = snapshot.reviewItems.size,
            reviewOverdue = snapshot.overdueReviewCount,
            reviewErrorProne = snapshot.reviewItems.count { it.errorProne },
            workflowActive = snapshot.activeWorkflowCount,
            workflowCompleted = snapshot.historyWorkflows.count { it.status == WorkflowStatus.Completed },
            vocabLearned = snapshot.learnedVocabCount,
            vocabStreak = snapshot.vocabStreakDays,
        )
    }

    /** 为导出中心生成各 bundle 的预计算数据，导出层只做 range/target 筛选和文本排版 */
    fun buildExportBundleData(snapshot: UnifiedDomainSnapshot): ExportBundleData {
        // 课表
        val scheduleCourses = mutableListOf<ExportScheduleCourseEntry>()
        snapshot.scheduleJson?.let { root ->
            val week = root.optJSONObject("weekSchedule")
            val courses = week?.optJSONArray("courses")
            if (courses != null) {
                val days = week.optJSONArray("days")
                val dayMap = mutableMapOf<Int, String>()
                if (days != null) {
                    for (i in 0 until days.length()) {
                        val day = days.optJSONObject(i) ?: continue
                        dayMap[day.optInt("weekDay")] = day.optString("label").orEmpty()
                    }
                }
                for (i in 0 until courses.length()) {
                    val c = courses.optJSONObject(i) ?: continue
                    scheduleCourses.add(
                        ExportScheduleCourseEntry(
                            courseName = c.optString("courseName").orEmpty(),
                            classroom = c.optString("classroom").orEmpty(),
                            majorIndex = c.optInt("majorIndex"),
                            dayOfWeek = c.optInt("dayOfWeek"),
                            dayLabel = dayMap[c.optInt("dayOfWeek")].orEmpty(),
                        )
                    )
                }
            }
        }
        val scheduleSummary = ExportScheduleSummary(
            courses = scheduleCourses,
            termName = snapshot.scheduleJson?.optJSONObject("weekSchedule")?.optJSONObject("term")?.optString("name").orEmpty(),
            weekTitle = snapshot.scheduleJson?.optJSONObject("weekSchedule")?.optJSONObject("week")?.optString("title").orEmpty(),
            todayCourseCount = runCatching {
                val todayDow = java.time.LocalDate.now().dayOfWeek.value
                scheduleCourses.count { it.dayOfWeek == todayDow }
            }.getOrDefault(0),
        )

        // 成绩
        val gradeEntries = mutableListOf<ExportGradeEntry>()
        var gradeExcellent = 0
        var gradeWarning = 0
        if (snapshot.gradeCacheRaw.isNotBlank()) {
            runCatching {
                val arr = org.json.JSONArray(snapshot.gradeCacheRaw)
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val title = item.optString("title").orEmpty()
                    val source = item.optString("source").orEmpty()
                    val desc = item.optString("description").orEmpty()
                    gradeEntries.add(ExportGradeEntry(title = title, source = source, description = desc))
                    if (desc.contains("优秀") || source.contains("优秀") || desc.contains("90")) gradeExcellent++
                    if (desc.contains("预警") || desc.contains("不及格") || source.contains("预警") || desc.contains("59")) gradeWarning++
                }
            }
        }
        val gradeSummary = ExportGradeSummary(
            entries = gradeEntries,
            excellent = gradeExcellent,
            warning = gradeWarning,
        )

        // 待办
        val todoEntries = snapshot.todoTasks.map { task ->
            ExportTodoEntry(
                title = task.title,
                listName = task.listName.ifBlank { "收集箱" },
                priority = task.priority.name,
                dueText = task.dueText,
                done = task.done,
                focusGoal = task.focusGoal,
            )
        }
        val highPriorityTitles = snapshot.todoTasks
            .filter { !it.done && it.priority.name == "High" }
            .map { it.title.ifBlank { "待命名任务" } }
        val todoSummary = ExportTodoSummary(
            entries = todoEntries,
            pending = snapshot.pendingTodoCount,
            done = snapshot.doneTodoCount,
            focusGoalCount = snapshot.todoTasks.count { it.focusGoal > 0 },
            highPriorityTitles = highPriorityTitles,
            noteCount = snapshot.noteCount,
        )

        // 专注
        val focusEntries = snapshot.focusRecords.map { record ->
            ExportFocusEntry(
                taskTitle = record.taskTitle.ifBlank { "未命名专注" },
                seconds = record.seconds,
                finishedAt = record.finishedAt,
            )
        }
        val perTask = linkedMapOf<String, Int>()
        snapshot.focusRecords.forEach { r ->
            val key = r.taskTitle.ifBlank { "未命名专注" }
            perTask[key] = (perTask[key] ?: 0) + r.seconds
        }
        val focusSummary = ExportFocusSummary(
            entries = focusEntries,
            totalMinutes = snapshot.focusRecords.sumOf { it.seconds } / 60,
            totalSessions = snapshot.focusRecords.size,
            perTaskMinutes = perTask.mapValues { it.value / 60 },
        )

        // 复习
        val reviewEntries = snapshot.reviewItems.map { item ->
            ExportReviewEntry(
                courseName = item.courseName,
                noteTitle = item.noteTitle,
                sourceTitle = item.sourceTitle,
                recommendedMinutes = item.recommendedMinutes,
                errorProne = item.errorProne,
                importance = item.importance.name,
                nextReviewAt = item.nextReviewAt,
                lastReviewedAt = item.lastReviewedAt,
                mastery = item.mastery,
            )
        }
        val topSources = snapshot.reviewItems
            .groupBy { "${it.courseName} · ${it.sourceTitle}" }
            .entries.sortedByDescending { it.value.size }.take(3)
            .map { ExportReviewSourceEntry(it.key, it.value.size) }
        val reviewSummary = ExportReviewSummary(
            entries = reviewEntries,
            errorProneCount = snapshot.reviewItems.count { it.errorProne },
            coreCount = snapshot.reviewItems.count { it.importance.name == "Core" },
            overdueCount = snapshot.overdueReviewCount,
            topSources = topSources,
        )

        // 学习综合
        val learningSummary = ExportLearningSummary(
            todayCourseCount = scheduleSummary.todayCourseCount,
            weekCourseCount = scheduleCourses.size,
            todoCount = snapshot.pendingTodoCount,
            focusWeekMinutes = snapshot.weekFocusMinutes,
            gradeCount = gradeEntries.size,
            noteCount = snapshot.noteCount,
            noteCourseCount = snapshot.noteCourseCount,
        )

        return ExportBundleData(
            schedule = scheduleSummary,
            grade = gradeSummary,
            todo = todoSummary,
            focus = focusSummary,
            review = reviewSummary,
            learning = learningSummary,
        )
    }
}

// ── 首页快照摘要模型 ──

data class HomeSnapshotSummary(
    val date: String,
    val headline: String,
    val stats: List<HomeSnapshotStat>,
    val hasActiveWorkflow: Boolean,
    val hasOverdueReview: Boolean,
    val hasHighPriorityTodo: Boolean,
    // v1.21.1 增强字段：提升信息密度，不越权
    val todayCourseCount: Int = 0,
    val activeWorkflowTitle: String? = null,
    val vocabStreakDays: Int = 0,
    val urgentReviewTitle: String? = null,
)

data class HomeSnapshotStat(
    val label: String,
    val value: String,
    val unit: String,
)

// ── 助手上下文模型 ──

data class AssistantContextLine(
    val id: String,
    val source: String,
    val body: String,
    val priority: Int,
)

// ── 导出摘要模型 ──

data class ExportDomainSummary(
    val todoPending: Int,
    val todoDone: Int,
    val focusWeekMinutes: Int,
    val focusTotalRecords: Int,
    val reviewTotal: Int,
    val reviewOverdue: Int,
    val reviewErrorProne: Int,
    val workflowActive: Int,
    val workflowCompleted: Int,
    val vocabLearned: Int,
    val vocabStreak: Int,
)

// ── 导出 Bundle 数据模型（由统一摘要引擎生成，导出层只做筛选和排版）──

data class ExportBundleData(
    val schedule: ExportScheduleSummary,
    val grade: ExportGradeSummary,
    val todo: ExportTodoSummary,
    val focus: ExportFocusSummary,
    val review: ExportReviewSummary,
    val learning: ExportLearningSummary,
)

data class ExportScheduleSummary(
    val courses: List<ExportScheduleCourseEntry>,
    val termName: String,
    val weekTitle: String,
    val todayCourseCount: Int,
)

data class ExportScheduleCourseEntry(
    val courseName: String,
    val classroom: String,
    val majorIndex: Int,
    val dayOfWeek: Int,
    val dayLabel: String,
)

data class ExportGradeSummary(
    val entries: List<ExportGradeEntry>,
    val excellent: Int,
    val warning: Int,
)

data class ExportGradeEntry(
    val title: String,
    val source: String,
    val description: String,
)

data class ExportTodoSummary(
    val entries: List<ExportTodoEntry>,
    val pending: Int,
    val done: Int,
    val focusGoalCount: Int,
    val highPriorityTitles: List<String>,
    val noteCount: Int,
)

data class ExportTodoEntry(
    val title: String,
    val listName: String,
    val priority: String,
    val dueText: String,
    val done: Boolean,
    val focusGoal: Int,
)

data class ExportFocusSummary(
    val entries: List<ExportFocusEntry>,
    val totalMinutes: Int,
    val totalSessions: Int,
    val perTaskMinutes: Map<String, Int>,
)

data class ExportFocusEntry(
    val taskTitle: String,
    val seconds: Int,
    val finishedAt: String,
)

data class ExportReviewSummary(
    val entries: List<ExportReviewEntry>,
    val errorProneCount: Int,
    val coreCount: Int,
    val overdueCount: Int,
    val topSources: List<ExportReviewSourceEntry>,
)

data class ExportReviewEntry(
    val courseName: String,
    val noteTitle: String,
    val sourceTitle: String,
    val recommendedMinutes: Int,
    val errorProne: Boolean,
    val importance: String,
    val nextReviewAt: Long,
    val lastReviewedAt: Long,
    val mastery: Float,
)

data class ExportReviewSourceEntry(
    val label: String,
    val count: Int,
)

data class ExportLearningSummary(
    val todayCourseCount: Int,
    val weekCourseCount: Int,
    val todoCount: Int,
    val focusWeekMinutes: Int,
    val gradeCount: Int,
    val noteCount: Int,
    val noteCourseCount: Int,
)
