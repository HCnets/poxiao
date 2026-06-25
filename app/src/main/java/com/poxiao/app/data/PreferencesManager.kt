// 版权所有 (c) 2026 南工破晓团队 | 仅供学术评审使用 | 未经授权禁止复制或商用

package com.poxiao.app.data

import android.content.Context
import android.content.SharedPreferences

/**
 * 全局 SharedPreferences 管理器。
 * App 启动时预打开所有 SP 文件，避免各页面重复 getSharedPreferences() 调用。
 */
object PreferencesManager {
    private lateinit var appContext: Context

    private val cache = mutableMapOf<String, SharedPreferences>()

    fun init(context: Context) {
        appContext = context.applicationContext
        ALL_SP_NAMES.forEach { name ->
            cache[name] = appContext.getSharedPreferences(name, Context.MODE_PRIVATE)
        }
    }

    fun get(name: String): SharedPreferences {
        return cache[name]
            ?: appContext.getSharedPreferences(name, Context.MODE_PRIVATE).also { cache[name] = it }
    }

    val ALL_SP_NAMES = listOf(
        "achievements", "assistant_bridge", "assistant_local_session", "assistant_permissions",
        "calculator_prefs", "campus_map_prefs", "campus_services_prefs", "course_notes",
        "export_center_prefs", "focus_bridge", "focus_records", "food_store",
        "gamification_state", "home_workbench", "notification_preferences", "pomodoro_session",
        "reminder_scheduler", "rescue_guide", "review_planner", "schedule_auth",
        "schedule_cache", "schedule_exam_week", "schedule_event_draft", "todo_board",
        "todo_draft", "ui_prefs", "vocab_store",
    )

    val scheduleAuth get() = get("schedule_auth")
    val todoBoard get() = get("todo_board")
    val focusBridge get() = get("focus_bridge")
    val focusRecords get() = get("focus_records")
    val scheduleCache get() = get("schedule_cache")
    val campusServices get() = get("campus_services_prefs")
    val assistantBridge get() = get("assistant_bridge")
    val gamificationState get() = get("gamification_state")
    val achievements get() = get("achievements")
    val scheduleExamWeek get() = get("schedule_exam_week")
    val uiPrefs get() = get("ui_prefs")
    val vocabStore get() = get("vocab_store")
    val foodStore get() = get("food_store")
    val rescueGuide get() = get("rescue_guide")
    val homeWorkbench get() = get("home_workbench")
    val pomodoroSession get() = get("pomodoro_session")
    val todoDraft get() = get("todo_draft")
    val campusMapPrefs get() = get("campus_map_prefs")
    val courseNotes get() = get("course_notes")
    val exportCenterPrefs get() = get("export_center_prefs")
    val reviewPlanner get() = get("review_planner")
    val reminderScheduler get() = get("reminder_scheduler")
    val notificationPreferences get() = get("notification_preferences")
    val assistantLocalSession get() = get("assistant_local_session")
    val assistantPermissions get() = get("assistant_permissions")
    val calculatorPrefs get() = get("calculator_prefs")
    val scheduleEventDraft get() = get("schedule_event_draft")
}
