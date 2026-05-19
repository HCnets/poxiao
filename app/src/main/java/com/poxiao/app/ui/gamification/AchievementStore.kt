package com.poxiao.app.ui.gamification

import android.content.SharedPreferences
import org.json.JSONArray

private const val PREFS_KEY = "unlocked_achievements"

class AchievementStore private constructor(private val prefs: SharedPreferences) {

    private val unlocked: MutableSet<String> by lazy {
        loadUnlocked().toMutableSet()
    }

    private fun loadUnlocked(): Set<String> {
        val raw = prefs.getString(PREFS_KEY, null) ?: return emptySet()
        if (raw.isBlank()) return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf(String::isNotBlank)?.let(::add)
                }
            }
        }.getOrElse { emptySet() }
    }

    private fun save() {
        val arr = JSONArray()
        unlocked.forEach { arr.put(it) }
        prefs.edit().putString(PREFS_KEY, arr.toString()).apply()
    }

    fun isUnlocked(id: String): Boolean = id in unlocked

    fun unlock(id: String): Achievement? {
        if (id in unlocked) return null
        val achievement = Achievements.byId(id) ?: return null
        unlocked.add(id)
        save()
        return achievement
    }

    fun allWithStatus(): List<Pair<Achievement, Boolean>> =
        Achievements.all.map { it to (it.id in unlocked) }

    fun unlockedCount(): Int = unlocked.size

    companion object {
        @Volatile
        private var instance: AchievementStore? = null

        fun getInstance(prefs: SharedPreferences): AchievementStore {
            return instance ?: synchronized(this) {
                instance ?: AchievementStore(prefs).also { instance = it }
            }
        }
    }
}
