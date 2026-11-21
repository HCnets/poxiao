package com.poxiao.app.ui

import android.content.SharedPreferences
import com.poxiao.app.security.SecurePrefs
import com.poxiao.app.ui.gamification.Achievement
import com.poxiao.app.ui.gamification.AchievementStore
import com.poxiao.app.ui.gamification.GamificationStore
import com.poxiao.app.ui.reactor.ChangePropagator
import com.poxiao.app.ui.reactor.SnapshotChangeDomain
import com.poxiao.app.ui.reactor.SnapshotChangeEvent
import com.poxiao.app.ui.rescue.RescueCourse
import com.poxiao.app.ui.rescue.RescueGuideStore
import com.poxiao.app.ui.vocab.VocabStore

/**
 * 首页特征操作辅助函数：收拢 Home 层对 feature stores 的典型读写调用。
 *
 * 设计意图：
 * - 将 HomeModuleRendererProvider / HomeModuleRenderer 等位置的直接 store 调用收拢为具名业务 helper
 * - 每个 helper 只做一次 store 操作，不引入新判断、新逻辑
 * - 调用时机、参数、返回值完全不变
 */

/**
 * 尝试解锁"美食探险家"成就。
 * 当用户推荐次数 >= 5 时调用，返回解锁的成就（如有）。
 */
internal fun tryUnlockFoodAdventurer(
    achievementStore: AchievementStore,
    recommendCount: Int,
): Achievement? {
    return if (recommendCount >= 5) {
        achievementStore.unlock("food_adventurer")
    } else {
        null
    }
}

/**
 * 记录词汇复习并奖励 XP。
 * 在用户完成一次词汇复习后调用，固定奖励 2 XP。
 */
internal fun recordVocabReviewXp(
    gamificationStore: GamificationStore,
) {
    gamificationStore.addXp(2)
}

/**
 * 绑定急救复习课程到专注任务。
 * 将救援课程名称写入 focusPrefs，供番茄钟读取。
 */
internal fun bindRescueFocusTask(
    focusPrefs: SharedPreferences,
    course: RescueCourse,
) {
    SecurePrefs.putString(focusPrefs, "bound_task_title_secure", "急救复习：${course.name}")
}

/**
 * 标记词汇单词为已复习。
 * @param quality 复习质量：1 = 不认识，4 = 认识
 */
internal fun markWordReviewed(
    context: android.content.Context,
    vocabStore: VocabStore,
    wordId: String,
    quality: Int,
) {
    vocabStore.markReview(wordId, quality)
    ChangePropagator.propagate(
        context,
        SnapshotChangeEvent(SnapshotChangeDomain.Vocab, System.currentTimeMillis(), "词汇复习：${if (quality < 3) "不认识" else "认识"}")
    )
}

/**
 * 记录急救课程查询。
 * 将课程 ID 写入最近查询记录，用于展示"最近查询"列表。
 */
internal fun recordRescueCourseQuery(
    rescueStore: RescueGuideStore,
    courseId: String,
) {
    rescueStore.recordQuery(courseId)
}
