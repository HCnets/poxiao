package com.poxiao.app.ui

import java.time.LocalDate

internal data class PomodoroSession(
    val mode: PomodoroMode,
    val presetTitle: String,
    val presetSeconds: Int,
    val leftSeconds: Int,
    val running: Boolean,
    val autoNext: Boolean,
    val strictMode: Boolean,
    val boundTask: String,
    val sound: String,
    val ambientOn: Boolean,
    val focusMinutes: Int,
    val cycles: Int,
    val customMinutes: Int,
    val customSeconds: Int,
    val onlyPendingGoalTasks: Boolean,
    val taskReminder: Boolean = true,
    val markTaskDone: Boolean = true,
    val screenOn: Boolean = false,
    /**
     * 本轮专注来自哪一条日课计划项；空字符串表示不是从日课启动。
     * 只做溯源与完成回写，不影响原有番茄钟行为。
     */
    val sourceItemId: String = "",
    /** 计划项所属日期；旧会话为 null。 */
    val sourcePlanDate: LocalDate? = null,
)
