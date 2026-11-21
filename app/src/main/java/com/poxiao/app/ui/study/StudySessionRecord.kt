package com.poxiao.app.ui.study

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * 学习会话记录。
 *
 * 轻量持久化结构，用于沉淀复习/学习行为。
 * 不起新中心，仅作为派生记录。
 *
 * v1.30.0 Apex StudyBattle SB-03。
 */
data class StudySessionRecord(
    val courseName: String,
    val type: String, // "review", "focus", "vocab"
    val durationMinutes: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

private const val StudySessionsKey = "study_sessions"

internal fun loadStudySessions(prefs: SharedPreferences): List<StudySessionRecord> {
    val raw = prefs.getString(StudySessionsKey, null) ?: return emptyList()
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                add(StudySessionRecord(
                    courseName = item.optString("courseName", ""),
                    type = item.optString("type", ""),
                    durationMinutes = item.optInt("durationMinutes"),
                    createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                ))
            }
        }
    }.getOrElse { emptyList() }
}

internal fun saveStudySession(prefs: SharedPreferences, session: StudySessionRecord) {
    val sessions = loadStudySessions(prefs).toMutableList()
    sessions.add(0, session)
    val arr = JSONArray()
    sessions.take(50).forEach { s ->
        arr.put(JSONObject().apply {
            put("courseName", s.courseName)
            put("type", s.type)
            put("durationMinutes", s.durationMinutes)
            put("createdAt", s.createdAt)
        })
    }
    prefs.edit().putString(StudySessionsKey, arr.toString()).apply()
}
