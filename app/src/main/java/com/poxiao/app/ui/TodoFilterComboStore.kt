package com.poxiao.app.ui

import android.content.SharedPreferences

internal enum class TodoQuickCombo(val key: String, val title: String) {
    Today("today", "今天的任务"),
    Overdue("overdue", "逾期任务"),
    InProgress("in_progress", "进行中的任务"),
    NotStarted("not_started", "尚未开始"),
}

internal val DefaultTodoQuickCombos: Set<String> =
    TodoQuickCombo.entries.map { it.key }.toSet()

internal fun loadTodoQuickCombos(prefs: SharedPreferences): Set<String> {
    val raw = prefs.getString("quick_combos", null) ?: return DefaultTodoQuickCombos
    return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
}

internal fun saveTodoQuickCombos(prefs: SharedPreferences, keys: Set<String>) {
    prefs.edit().putString("quick_combos", keys.joinToString(",")).apply()
}
