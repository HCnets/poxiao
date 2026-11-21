package com.poxiao.app.ui.nexus

/**
 * 主动式 Agent 指挥中心基础模型。
 *
 * 设计原则：
 * - 字段克制，不过度预埋
 * - 能支撑当前五条能力线：目标、简报、风险、周报、行动卡
 * - 不与 WorkflowExecution 平行重复
 */

// ── 目标 ──────────────────────────────────────────────────────────────

/** 目标类型 */
enum class AgentGoalType(val label: String) {
    WeeklyFocusMinutes("周专注时长"),
    ReviewProgress("复习推进"),
    VocabProgress("单词推进"),
}

/** 单个目标定义 */
data class AgentGoal(
    val id: String,
    val type: AgentGoalType,
    val title: String,
    val targetValue: Int,
    val currentValue: Int = 0,
    val unit: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val progress: Float get() = if (targetValue <= 0) 0f else currentValue.toFloat() / targetValue
    val isAchieved get() = currentValue >= targetValue
    val deviation get() = targetValue - currentValue
    val deviationLabel: String
        get() = if (isAchieved) "已达成" else "差 $deviation $unit"
}

// ── 简报 ──────────────────────────────────────────────────────────────

/** 今日简报 */
data class AgentBriefing(
    val date: String,
    val todoSummary: String,
    val focusSummary: String,
    val reviewSummary: String,
    val workflowSummary: String,
    val suggestions: List<String>,
    /** v1.25.0：黑板中枢提供的主域摘要 headline，可空 */
    val headline: String? = null,
    /** v1.26.0：最近一次快照变化摘要，供 briefing 消费方感知，可空 */
    val lastChangeSummary: String? = null,
)

// ── 风险 ──────────────────────────────────────────────────────────────

/** 风险等级 */
enum class AgentAlertLevel(val label: String, val priority: Int) {
    Warning("预警", 1),
    Critical("严重", 2),
}

/** 单条风险 */
data class AgentAlert(
    val id: String,
    val level: AgentAlertLevel,
    val title: String,
    val description: String,
    val suggestedAction: String? = null,
    val targetPage: String? = null,
)

// ── 周报 ──────────────────────────────────────────────────────────────

/** 周报摘要 */
data class AgentWeeklyReport(
    val weekLabel: String,
    /** 累计已完成待办总数（TodoTask 无完成时间字段，无法筛选本周完成） */
    val totalCompletedTodos: Int,
    val totalFocusMinutes: Int,
    val completedWorkflows: Int,
    val vocabWordsReviewed: Int,
    val risks: List<AgentAlert>,
    val nextWeekSuggestions: List<String>,
)

// ── 结构化行动卡 ──────────────────────────────────────────────────────

/** 行动卡类型 */
enum class StructuredActionType(val label: String) {
    CreateTodo("创建待办"),
    StartFocus("开始专注"),
    GenerateDocument("生成文档"),
    OpenWorkflow("进入工作流"),
    OpenTodoPage("查看待办"),
    OpenReviewPage("查看复习"),
    OpenVocabPage("查看单词"),
    OpenMap("查看地图"),
    OpenEmptyClassroom("查看空教室"),
    OpenServices("校园服务"),
    OpenExportCenter("查看导出记录"),
}

/** 结构化行动卡：主动层输出的可执行建议 */
data class StructuredActionPlan(
    val id: String,
    val title: String,
    val description: String,
    val actionType: StructuredActionType,
    val priority: Int = 0,
    val payload: Map<String, String> = emptyMap(),
)
