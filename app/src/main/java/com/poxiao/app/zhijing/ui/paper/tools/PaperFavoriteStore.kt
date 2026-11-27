package com.poxiao.app.zhijing.ui.paper.tools

import android.content.Context
import org.json.JSONObject

/**
 * 题库收藏：试卷与题目分开存，只存 id -> 收藏时间。
 * 不依赖 Room，不侵入试卷表；为此功能单独一层，避免污染 PaperDao。
 */
internal class PaperFavoriteStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("paper_favorites", Context.MODE_PRIVATE)

    fun paperFavorites(): Map<String, Long> = read(KEY_PAPERS)

    fun questionFavorites(): Map<String, Long> = read(KEY_QUESTIONS)

    fun isPaperFavorite(id: String): Boolean = paperFavorites().containsKey(id)

    fun isQuestionFavorite(id: String): Boolean = questionFavorites().containsKey(id)

    /** @return true 表示本次操作后处于收藏状态。 */
    fun togglePaper(id: String, now: Long = System.currentTimeMillis()): Boolean =
        toggle(KEY_PAPERS, id, now)

    /** @return true 表示本次操作后处于收藏状态。 */
    fun toggleQuestion(id: String, now: Long = System.currentTimeMillis()): Boolean =
        toggle(KEY_QUESTIONS, id, now)

    private fun toggle(key: String, id: String, now: Long): Boolean {
        if (id.isBlank()) return false
        val current = read(key).toMutableMap()
        val nowFavorite = if (current.containsKey(id)) {
            current.remove(id)
            false
        } else {
            current[id] = now
            true
        }
        write(key, current)
        return nowFavorite
    }

    private fun read(key: String): Map<String, Long> {
        val raw = prefs.getString(key, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { id ->
                    val at = json.optLong(id)
                    if (id.isNotBlank() && at > 0L) put(id, at)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun write(key: String, values: Map<String, Long>) {
        val json = JSONObject()
        values.forEach { (id, at) -> json.put(id, at) }
        prefs.edit().putString(key, json.toString()).apply()
    }

    private companion object {
        const val KEY_PAPERS = "favorite_papers_v1"
        const val KEY_QUESTIONS = "favorite_questions_v1"
    }
}
