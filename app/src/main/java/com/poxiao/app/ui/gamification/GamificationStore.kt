package com.poxiao.app.ui.gamification

import android.content.SharedPreferences
import com.poxiao.app.todo.TodoQuadrant
import com.poxiao.app.todo.TodoTask
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val PREFS_KEY = "gamification_state"
private val DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE

data class GamificationState(
    val xp: Int = 0,
    val level: Int = 1,
    val totalTasksCompleted: Int = 0,
    val totalFocusSessions: Int = 0,
    val currentStreak: Int = 0,
    val lastCompletionDate: String = "",
)

data class LevelUpResult(
    val leveledUp: Boolean,
    val newLevel: Int,
    val newLevelName: String,
    val xpGained: Int,
)

data class RealmInfo(
    val level: Int,
    val name: String,
    val xpRequired: Int,
)

object GamificationRealms {
    val realms = listOf(
        RealmInfo(1, "练气期", 0),
        RealmInfo(2, "筑基期", 100),
        RealmInfo(3, "金丹期", 300),
        RealmInfo(4, "元婴期", 600),
        RealmInfo(5, "化神期", 1000),
        RealmInfo(6, "合体期", 1500),
        RealmInfo(7, "大乘期", 2200),
        RealmInfo(8, "渡劫期", 3000),
        RealmInfo(9, "仙人", 4000),
        RealmInfo(10, "大罗金仙", 5500),
    )

    fun nameForLevel(level: Int): String =
        realms.lastOrNull { it.level <= level }?.name ?: realms.first().name

    fun xpForNextLevel(currentLevel: Int): Int =
        realms.firstOrNull { it.level > currentLevel }?.xpRequired
            ?: realms.last().xpRequired

    fun xpForCurrentLevel(currentLevel: Int): Int =
        realms.lastOrNull { it.level <= currentLevel }?.xpRequired ?: 0

    fun progressInLevel(state: GamificationState): Float {
        val currentBase = xpForCurrentLevel(state.level)
        val nextTarget = xpForNextLevel(state.level)
        val range = nextTarget - currentBase
        if (range <= 0) return 1f
        return ((state.xp - currentBase).toFloat() / range).coerceIn(0f, 1f)
    }
}

class GamificationStore private constructor(private val prefs: SharedPreferences) {

    private val _state = MutableStateFlow(load())
    val state: StateFlow<GamificationState> = _state.asStateFlow()

    private fun load(): GamificationState {
        val raw = prefs.getString(PREFS_KEY, null) ?: return GamificationState()
        if (raw.isBlank()) return GamificationState()
        return runCatching {
            val obj = JSONObject(raw)
            GamificationState(
                xp = obj.optInt("xp", 0),
                level = obj.optInt("level", 1),
                totalTasksCompleted = obj.optInt("totalTasksCompleted", 0),
                totalFocusSessions = obj.optInt("totalFocusSessions", 0),
                currentStreak = obj.optInt("currentStreak", 0),
                lastCompletionDate = obj.optString("lastCompletionDate", ""),
            )
        }.getOrElse { GamificationState() }
    }

    private fun save(state: GamificationState) {
        val obj = JSONObject().apply {
            put("xp", state.xp)
            put("level", state.level)
            put("totalTasksCompleted", state.totalTasksCompleted)
            put("totalFocusSessions", state.totalFocusSessions)
            put("currentStreak", state.currentStreak)
            put("lastCompletionDate", state.lastCompletionDate)
        }
        prefs.edit().putString(PREFS_KEY, obj.toString()).apply()
        _state.value = state
    }

    fun addXp(amount: Int): LevelUpResult {
        val old = _state.value
        val today = LocalDate.now().format(DATE_FMT)
        val newStreak = if (old.lastCompletionDate == today) {
            old.currentStreak
        } else {
            val yesterday = LocalDate.now().minusDays(1).format(DATE_FMT)
            if (old.lastCompletionDate == yesterday) old.currentStreak + 1 else 1
        }
        val newXp = old.xp + amount
        var newLevel = old.level
        while (newLevel < GamificationRealms.realms.last().level &&
            newXp >= GamificationRealms.xpForNextLevel(newLevel)
        ) {
            newLevel++
        }
        val leveledUp = newLevel > old.level
        val newState = old.copy(
            xp = newXp,
            level = newLevel,
            totalTasksCompleted = old.totalTasksCompleted + 1,
            currentStreak = newStreak,
            lastCompletionDate = today,
        )
        save(newState)
        return LevelUpResult(
            leveledUp = leveledUp,
            newLevel = newLevel,
            newLevelName = GamificationRealms.nameForLevel(newLevel),
            xpGained = amount,
        )
    }

    fun addFocusXp(amount: Int): LevelUpResult {
        val old = _state.value
        val today = LocalDate.now().format(DATE_FMT)
        val newStreak = if (old.lastCompletionDate == today) {
            old.currentStreak
        } else {
            val yesterday = LocalDate.now().minusDays(1).format(DATE_FMT)
            if (old.lastCompletionDate == yesterday) old.currentStreak + 1 else 1
        }
        val newXp = old.xp + amount
        var newLevel = old.level
        while (newLevel < GamificationRealms.realms.last().level &&
            newXp >= GamificationRealms.xpForNextLevel(newLevel)
        ) {
            newLevel++
        }
        val leveledUp = newLevel > old.level
        val newState = old.copy(
            xp = newXp,
            level = newLevel,
            totalFocusSessions = old.totalFocusSessions + 1,
            currentStreak = newStreak,
            lastCompletionDate = today,
        )
        save(newState)
        return LevelUpResult(
            leveledUp = leveledUp,
            newLevel = newLevel,
            newLevelName = GamificationRealms.nameForLevel(newLevel),
            xpGained = amount,
        )
    }

    companion object {
        @Volatile
        private var instance: GamificationStore? = null

        fun getInstance(prefs: SharedPreferences): GamificationStore {
            return instance ?: synchronized(this) {
                instance ?: GamificationStore(prefs).also { instance = it }
            }
        }
    }
}

fun xpForTask(task: TodoTask): Int {
    val base = when (task.quadrant) {
        TodoQuadrant.ImportantUrgent -> 20
        TodoQuadrant.ImportantNotUrgent -> 15
        TodoQuadrant.UrgentNotImportant -> 10
        TodoQuadrant.Neither -> 5
    }
    return base
}

fun xpForFocusSession(): Int = 15

fun streakBonus(streak: Int): Int = (streak * 2).coerceAtMost(10)
