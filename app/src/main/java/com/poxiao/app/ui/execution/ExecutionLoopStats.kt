package com.poxiao.app.ui.execution

import com.poxiao.app.todo.TodoTask
import com.poxiao.app.ui.FocusRecord
import com.poxiao.app.ui.gamification.AchievementStore
import com.poxiao.app.ui.gamification.GamificationStore

/**
 * 执行闭环派生聚合态。
 *
 * 职责：
 * - 聚合 Todo / Focus / Achievement / Gamification 四个域的派生指标
 * - 供复盘展示使用
 *
 * 设计原则：
 * - 不进入 UnifiedDomainSnapshot
 * - 不是全局状态容器，只是派生计算
 * - 每次访问时重新计算，不做缓存
 *
 * v1.30.0 Apex ExecutionLoop EL-01。
 */
data class ExecutionLoopStats(
    /** 已完成任务数。来源：TodoTask.done == true。 */
    val completedTodoCount: Int,
    /** 总待办数。来源：所有 TodoTask。 */
    val totalTodoCount: Int,
    /** 历史总专注分钟数。来源：FocusRecord.seconds。 */
    val totalFocusMinutes: Int,
    /** 累计专注轮次。来源：FocusRecord 条目数。 */
    val totalFocusSessions: Int,
    /** 已解锁成就数。来源：AchievementStore 已解锁。 */
    val unlockedAchievementCount: Int,
    /** 成就总数。来源：AchievementStore 全部。 */
    val totalAchievementCount: Int,
    /** 当前等级。来源：GamificationStore。 */
    val currentLevel: Int,
    /** 当前等级名称。来源：GamificationStore。 */
    val currentLevelName: String,
    /** 当前 XP。来源：GamificationStore。 */
    val currentXp: Int,
    /** 当前连续天数。来源：GamificationStore。 */
    val currentStreak: Int,
) {
    /** 完成率。 */
    val completionRate: Float get() = if (totalTodoCount <= 0) 0f else completedTodoCount.toFloat() / totalTodoCount
    /** 成就解锁率。 */
    val achievementRate: Float get() = if (totalAchievementCount <= 0) 0f else unlockedAchievementCount.toFloat() / totalAchievementCount

    companion object {
        /**
         * 从既有域数据计算派生聚合态。
         * 每次调用重新计算，不做缓存。
         */
        internal fun compute(
            todoTasks: List<TodoTask>,
            focusRecords: List<FocusRecord>,
            achievementStore: AchievementStore,
            gamificationStore: GamificationStore,
        ): ExecutionLoopStats {
            val gamificationState = gamificationStore.state.value
            val achievementList = achievementStore.allWithStatus()
            val totalAchievements = achievementList.size
            val unlockedAchievements = achievementList.count { it.second }

            return ExecutionLoopStats(
                completedTodoCount = todoTasks.count { it.done },
                totalTodoCount = todoTasks.size,
                totalFocusMinutes = focusRecords.sumOf { it.seconds } / 60,
                totalFocusSessions = focusRecords.size,
                unlockedAchievementCount = unlockedAchievements,
                totalAchievementCount = totalAchievements,
                currentLevel = gamificationState.level,
                currentLevelName = com.poxiao.app.ui.gamification.GamificationRealms.nameForLevel(gamificationState.level),
                currentXp = gamificationState.xp,
                currentStreak = gamificationState.currentStreak,
            )
        }
    }
}
