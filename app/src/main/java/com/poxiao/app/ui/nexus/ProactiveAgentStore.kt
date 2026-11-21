package com.poxiao.app.ui.nexus

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * 主动式 Agent 存储：管理目标、周报的持久化。
 *
 * 设计原则：
 * - SharedPreferences 持久化，与现有存储风格一致
 * - 不引入 Room / 数据库
 * - 目标数量保持克制，首期仅支持 3 类
 */
class ProactiveAgentStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("proactive_agent", Context.MODE_PRIVATE)

    // ── Goals ──────────────────────────────────────────────────────

    fun loadGoals(): List<AgentGoal> {
        val raw = prefs.getString(KEY_GOALS, null) ?: return defaultGoals()
        if (raw.isBlank()) return defaultGoals()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                runCatching { deserializeGoal(arr.getJSONObject(i)) }.getOrNull()
            }
        }.getOrDefault(defaultGoals())
    }

    fun saveGoals(goals: List<AgentGoal>) {
        val arr = JSONArray()
        goals.forEach { arr.put(serializeGoal(it)) }
        prefs.edit().putString(KEY_GOALS, arr.toString()).apply()
    }

    private fun defaultGoals(): List<AgentGoal> = listOf(
        AgentGoal(
            id = "goal_weekly_focus",
            type = AgentGoalType.WeeklyFocusMinutes,
            title = "周专注时长",
            targetValue = 300,
            unit = "分钟",
        ),
        AgentGoal(
            id = "goal_review_progress",
            type = AgentGoalType.ReviewProgress,
            title = "复习推进",
            targetValue = 10,
            unit = "项",
        ),
        AgentGoal(
            id = "goal_vocab_progress",
            type = AgentGoalType.VocabProgress,
            title = "单词推进",
            targetValue = 50,
            unit = "词",
        ),
    )

    // ── Weekly Reports ─────────────────────────────────────────────

    fun saveWeeklyReport(report: AgentWeeklyReport) {
        val arr = loadWeeklyReports().toMutableList()
        arr.add(0, report)
        // 最多保留 4 周
        val trimmed = arr.take(4)
        val jsonArr = JSONArray()
        trimmed.forEach { jsonArr.put(serializeWeeklyReport(it)) }
        prefs.edit().putString(KEY_WEEKLY_REPORTS, jsonArr.toString()).apply()
    }

    fun loadWeeklyReports(): List<AgentWeeklyReport> {
        val raw = prefs.getString(KEY_WEEKLY_REPORTS, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                runCatching { deserializeWeeklyReport(arr.getJSONObject(i)) }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    // ── Serialization ──────────────────────────────────────────────

    private fun serializeGoal(goal: AgentGoal): JSONObject = JSONObject().apply {
        put("id", goal.id)
        put("type", goal.type.name)
        put("title", goal.title)
        put("targetValue", goal.targetValue)
        put("currentValue", goal.currentValue)
        put("unit", goal.unit)
        put("createdAt", goal.createdAt)
    }

    private fun deserializeGoal(obj: JSONObject): AgentGoal = AgentGoal(
        id = obj.optString("id", ""),
        type = runCatching { AgentGoalType.valueOf(obj.optString("type", "")) }
            .getOrDefault(AgentGoalType.WeeklyFocusMinutes),
        title = obj.optString("title", ""),
        targetValue = obj.optInt("targetValue", 0),
        currentValue = obj.optInt("currentValue", 0),
        unit = obj.optString("unit", ""),
        createdAt = obj.optLong("createdAt", 0L),
    )

    private fun serializeWeeklyReport(report: AgentWeeklyReport): JSONObject = JSONObject().apply {
        put("weekLabel", report.weekLabel)
        put("totalCompletedTodos", report.totalCompletedTodos)
        put("totalFocusMinutes", report.totalFocusMinutes)
        put("completedWorkflows", report.completedWorkflows)
        put("vocabWordsReviewed", report.vocabWordsReviewed)
        put("risks", JSONArray().apply {
            report.risks.forEach { risk ->
                put(JSONObject().apply {
                    put("id", risk.id)
                    put("level", risk.level.name)
                    put("title", risk.title)
                    put("description", risk.description)
                    put("suggestedAction", risk.suggestedAction ?: "")
                    put("targetPage", risk.targetPage ?: "")
                })
            }
        })
        put("nextWeekSuggestions", JSONArray().apply {
            report.nextWeekSuggestions.forEach { put(it) }
        })
    }

    private fun deserializeWeeklyReport(obj: JSONObject): AgentWeeklyReport {
        val risksArr = obj.optJSONArray("risks") ?: JSONArray()
        val risks = (0 until risksArr.length()).mapNotNull { i ->
            runCatching {
                val r = risksArr.getJSONObject(i)
                AgentAlert(
                    id = r.optString("id", ""),
                    level = runCatching { AgentAlertLevel.valueOf(r.optString("level", "Warning")) }
                        .getOrDefault(AgentAlertLevel.Warning),
                    title = r.optString("title", ""),
                    description = r.optString("description", ""),
                    suggestedAction = r.optString("suggestedAction").takeIf { it.isNotBlank() },
                    targetPage = r.optString("targetPage").takeIf { it.isNotBlank() },
                )
            }.getOrNull()
        }
        val suggestionsArr = obj.optJSONArray("nextWeekSuggestions") ?: JSONArray()
        val suggestions = (0 until suggestionsArr.length()).mapNotNull { i ->
            suggestionsArr.optString(i).takeIf { it.isNotBlank() }
        }
        return AgentWeeklyReport(
            weekLabel = obj.optString("weekLabel", ""),
            totalCompletedTodos = obj.optInt("totalCompletedTodos", obj.optInt("completedTodos", 0)),
            totalFocusMinutes = obj.optInt("totalFocusMinutes", 0),
            completedWorkflows = obj.optInt("completedWorkflows", 0),
            vocabWordsReviewed = obj.optInt("vocabWordsReviewed", 0),
            risks = risks,
            nextWeekSuggestions = suggestions,
        )
    }

    companion object {
        private const val KEY_GOALS = "agent_goals_v1"
        private const val KEY_WEEKLY_REPORTS = "agent_weekly_reports_v1"

        @Volatile
        private var instance: ProactiveAgentStore? = null

        fun getInstance(context: Context): ProactiveAgentStore {
            return instance ?: synchronized(this) {
                instance ?: ProactiveAgentStore(context).also { instance = it }
            }
        }
    }
}
