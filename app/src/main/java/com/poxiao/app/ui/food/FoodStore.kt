package com.poxiao.app.ui.food

import android.content.SharedPreferences
import org.json.JSONArray
import java.time.LocalDateTime

private const val PREFS_KEY = "food_recent_names"
private const val COUNT_KEY = "food_recommend_count"

class FoodStore(private val prefs: SharedPreferences) {

    private val recentNames: MutableList<String> by lazy {
        loadRecent().toMutableList()
    }
    var recommendCount: Int = prefs.getInt(COUNT_KEY, 0)
        private set

    private fun loadRecent(): List<String> {
        val raw = prefs.getString(PREFS_KEY, null) ?: return emptyList()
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
        recentNames.takeLast(RECENT_LIMIT).forEach { arr.put(it) }
        prefs.edit().putString(PREFS_KEY, arr.toString()).apply()
    }

    fun recommend(now: LocalDateTime = LocalDateTime.now()): FoodRecommendation {
        recommendCount++
        prefs.edit().putInt(COUNT_KEY, recommendCount).apply()
        val hour = now.hour
        val categories = CampusFoodData.categoriesForHour(hour)
        val candidates = CampusFoodData.foods
            .filter { it.category in categories && it.name !in recentNames }
            .ifEmpty { CampusFoodData.foods.filter { it.category in categories } }
        val picked = candidates.random()
        recentNames.add(picked.name)
        if (recentNames.size > RECENT_LIMIT) {
            repeat(recentNames.size - RECENT_LIMIT) { recentNames.removeAt(0) }
        }
        saveRecent()
        return FoodRecommendation(
            item = picked,
            reason = CampusFoodData.reasonForHour(hour),
        )
    }

    companion object {
        private const val RECENT_LIMIT = 5
    }
}
