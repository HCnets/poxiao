package com.poxiao.app.ui

import android.content.SharedPreferences
import org.json.JSONObject
import java.time.LocalDate

private const val PomodoroSessionKey = "pomodoro_session_v1"

internal fun loadPomodoroSession(prefs: SharedPreferences): PomodoroSession? {
    val raw = prefs.getString(PomodoroSessionKey, "").orEmpty()
    if (raw.isBlank()) return null
    return runCatching {
        val item = JSONObject(raw)
        val originalRunning = item.optBoolean("running")
        val savedAt = item.optLong("savedAt")
        val savedLeft = item.optInt("leftSeconds")
        val elapsedSeconds = if (originalRunning && savedAt > 0L) {
            ((System.currentTimeMillis() - savedAt) / 1000L).toInt().coerceAtLeast(0)
        } else {
            0
        }
        val restoredLeft = (savedLeft - elapsedSeconds).coerceAtLeast(0)
        PomodoroSession(
            mode = runCatching { PomodoroMode.valueOf(item.optString("mode", PomodoroMode.Focus.name)) }
                .getOrDefault(PomodoroMode.Focus),
            presetTitle = item.optString("presetTitle", "25 分钟"),
            presetSeconds = item.optInt("presetSeconds", 25 * 60).coerceAtLeast(1),
            leftSeconds = restoredLeft,
            running = originalRunning && restoredLeft > 0,
            autoNext = item.optBoolean("autoNext", true),
            strictMode = item.optBoolean("strictMode"),
            boundTask = item.optString("boundTask"),
            sound = item.optString("sound", "山风"),
            ambientOn = item.optBoolean("ambientOn"),
            focusMinutes = item.optInt("focusMinutes", 125),
            cycles = item.optInt("cycles", 4),
            customMinutes = item.optInt("customMinutes", 25),
            customSeconds = item.optInt("customSeconds"),
            onlyPendingGoalTasks = item.optBoolean("onlyPendingGoalTasks", true),
            taskReminder = item.optBoolean("taskReminder", true),
            markTaskDone = item.optBoolean("markTaskDone", true),
            screenOn = item.optBoolean("screenOn"),
            sourceItemId = item.optString("sourceItemId"),
            sourcePlanDate = item.optString("sourcePlanDate")
                .takeIf { it.isNotBlank() }
                ?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() },
        )
    }.getOrNull()
}

internal fun savePomodoroSession(
    prefs: SharedPreferences,
    session: PomodoroSession,
) {
    // PomodoroScreen 自身保存时不会回填日课溯源字段；同一绑定任务下沿用旧溯源，
    // 避免普通保存把"从日课启动"的信息冲掉。切换任务时按新会话处理。
    val preservedSource = if (session.sourceItemId.isNotBlank()) {
        session.sourceItemId to session.sourcePlanDate
    } else {
        runCatching {
            val previous = JSONObject(prefs.getString(PomodoroSessionKey, "").orEmpty())
            val sameTask = previous.optString("boundTask") == session.boundTask
            if (sameTask) {
                previous.optString("sourceItemId") to previous.optString("sourcePlanDate")
                    .takeIf { it.isNotBlank() }
                    ?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
            } else {
                "" to null
            }
        }.getOrDefault("" to null)
    }
    prefs.edit()
        .putString(
            PomodoroSessionKey,
            JSONObject().apply {
                put("mode", session.mode.name)
                put("presetTitle", session.presetTitle)
                put("presetSeconds", session.presetSeconds)
                put("leftSeconds", session.leftSeconds)
                put("running", session.running)
                put("autoNext", session.autoNext)
                put("strictMode", session.strictMode)
                put("boundTask", session.boundTask)
                put("sound", session.sound)
                put("ambientOn", session.ambientOn)
                put("focusMinutes", session.focusMinutes)
                put("cycles", session.cycles)
                put("customMinutes", session.customMinutes)
                put("customSeconds", session.customSeconds)
                put("onlyPendingGoalTasks", session.onlyPendingGoalTasks)
                put("taskReminder", session.taskReminder)
                put("markTaskDone", session.markTaskDone)
                put("screenOn", session.screenOn)
                put("sourceItemId", preservedSource.first)
                put("sourcePlanDate", preservedSource.second?.toString().orEmpty())
                put("savedAt", System.currentTimeMillis())
            }.toString(),
        )
        .apply()
}

/**
 * 放弃恢复时清理已保存的 Pomodoro 会话。
 * 调用时机：用户点击"重置"或主动关闭中断恢复提示。
 */
internal fun clearPomodoroSession(prefs: SharedPreferences) {
    prefs.edit().remove(PomodoroSessionKey).apply()
}
