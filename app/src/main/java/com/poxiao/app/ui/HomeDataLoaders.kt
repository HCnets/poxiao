package com.poxiao.app.ui

import android.content.SharedPreferences
import com.poxiao.app.data.AssistantContextSummary
import com.poxiao.app.data.FeedCard
import com.poxiao.app.schedule.*
import com.poxiao.app.todo.TodoTask
import org.json.JSONArray

private const val GradeCacheKey = "grade_cache_v1"

internal fun loadPrimaryScheduleState(
    primaryPrefs: SharedPreferences,
    fallbackPrefs: SharedPreferences,
): AcademicUiState? {
    return loadCachedScheduleUiState(primaryPrefs) ?: loadCachedScheduleUiState(fallbackPrefs)
}

internal fun loadPrimaryScheduleEvents(
    primaryPrefs: SharedPreferences,
    fallbackPrefs: SharedPreferences,
): List<ScheduleExtraEvent> {
    val primary = loadScheduleExtraEvents(primaryPrefs)
    return if (primary.isNotEmpty()) primary else loadScheduleExtraEvents(fallbackPrefs)
}

internal fun loadHomeGradeCache(
    prefs: SharedPreferences,
): List<FeedCard> {
    val raw = prefs.getString(GradeCacheKey, "").orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(
                    FeedCard(
                        id = item.optString("id"),
                        title = item.optString("title"),
                        source = item.optString("source"),
                        description = item.optString("description"),
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())
}

internal fun loadHomeInitialAcademicState(
    prefs: SharedPreferences,
    repository: AcademicRepository,
): AcademicUiState {
    val cached = loadCachedScheduleUiState(prefs)
    if (cached != null) {
        if (repository is AcademicScheduleRepository) {
            repository.restoreCachedState(cached)
        }
        // 返回缓存课表，但标记为缓存态：loggedIn = false, connectionState = Cached
        return cached.copy(
            loggedIn = false,
            connectionState = com.poxiao.app.schedule.ConnectionState.Cached,
            authExpired = false,
            status = if (cached.weekSchedule.courses.isEmpty()) {
                "当前周暂无课程安排。"
            } else {
                "已恢复上次缓存课表。"
            },
        )
    }
    // 已登录但无缓存：返回空状态而非示例课表，避免空周显示假数据
    val studentId = com.poxiao.app.security.SecurePrefs.getString(prefs, "student_id_secure", "student_id")
    if (studentId.isNotBlank()) {
        return AcademicUiState(
            loggedIn = false,
            connectionState = com.poxiao.app.schedule.ConnectionState.LoggedOut,
            studentId = studentId,
            status = "已登录教务，正在同步课表...",
        )
    }
    return AcademicUiState.preview()
}
