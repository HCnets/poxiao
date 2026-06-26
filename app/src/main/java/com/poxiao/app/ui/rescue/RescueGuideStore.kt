package com.poxiao.app.ui.rescue

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

private const val RECENT_KEY = "rescue_recent_ids"
private const val RECENT_LIMIT = 5

class RescueGuideStore(private val prefs: SharedPreferences) {

    private val recentIds: MutableList<String> by lazy {
        loadRecent().toMutableList()
    }

    private val _recentCoursesFlow = MutableStateFlow<List<RescueCourse>>(emptyList())
    val recentCoursesFlow: StateFlow<List<RescueCourse>> = _recentCoursesFlow.asStateFlow()

    init {
        // 初始化时同步一次
        _recentCoursesFlow.value = buildRecentCourses()
    }

    private fun loadRecent(): List<String> {
        val raw = prefs.getString(RECENT_KEY, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf(String::isNotBlank)?.let(::add)
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun saveRecent() {
        val arr = JSONArray()
        recentIds.takeLast(RECENT_LIMIT).forEach { arr.put(it) }
        prefs.edit().putString(RECENT_KEY, arr.toString()).apply()
    }

    fun recordQuery(courseId: String) {
        recentIds.remove(courseId)
        recentIds.add(courseId)
        if (recentIds.size > RECENT_LIMIT) {
            repeat(recentIds.size - RECENT_LIMIT) { recentIds.removeAt(0) }
        }
        saveRecent()
        _recentCoursesFlow.value = buildRecentCourses()
    }

    fun recentCourses(): List<RescueCourse> = buildRecentCourses()

    private fun buildRecentCourses(): List<RescueCourse> =
        recentIds.reversed().mapNotNull { RescueCourseSeed.byId(it) }

    companion object {
        @Volatile
        private var instance: RescueGuideStore? = null

        fun getInstance(prefs: SharedPreferences): RescueGuideStore {
            return instance ?: synchronized(this) {
                instance ?: RescueGuideStore(prefs).also { instance = it }
            }
        }
    }
}
