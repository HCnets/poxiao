package com.poxiao.app.zhijing.ui.paper.tools

import android.content.Context
import org.json.JSONObject

/** 模拟卷草稿：按 mockPaperId 存 questionId -> userAnswer。 */
internal class MockDraftStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("mock_paper_drafts", Context.MODE_PRIVATE)

    fun load(mockPaperId: String): Map<String, String> {
        val raw = prefs.getString(mockPaperId, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { questionId ->
                    val answer = json.optString(questionId)
                    if (questionId.isNotBlank() && answer.isNotBlank()) put(questionId, answer)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun save(mockPaperId: String, answers: Map<String, String>) {
        val json = JSONObject()
        answers.forEach { (questionId, answer) ->
            if (questionId.isNotBlank() && answer.isNotBlank()) json.put(questionId, answer)
        }
        if (json.length() == 0) {
            prefs.edit().remove(mockPaperId).apply()
        } else {
            prefs.edit().putString(mockPaperId, json.toString()).apply()
        }
    }

    fun clear(mockPaperId: String) {
        prefs.edit().remove(mockPaperId).apply()
    }
}
