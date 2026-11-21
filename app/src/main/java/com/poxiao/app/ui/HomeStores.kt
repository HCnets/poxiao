package com.poxiao.app.ui

import com.poxiao.app.data.PreferencesManager
import com.poxiao.app.ui.food.FoodStore
import com.poxiao.app.ui.gamification.AchievementStore
import com.poxiao.app.ui.gamification.GamificationStore
import com.poxiao.app.ui.rescue.RescueGuideStore
import com.poxiao.app.ui.vocab.VocabStore

/**
 * 首页相关 Store 集合：收拢 Home 层对 PreferencesManager 的直接依赖。
 *
 * 设计意图：
 * - 将 HomeStateAssembler 中分散的 PreferencesManager.xxx 引用收拢到单一入口
 * - 每个 Store 的创建逻辑完全不变，只做边界收口
 * - 不改变任何 key、默认值、存储格式
 */
internal data class HomeFeatureStores(
    val foodStore: FoodStore,
    val achievementStore: AchievementStore,
    val gamificationStore: GamificationStore,
    val rescueStore: RescueGuideStore,
    val vocabStore: VocabStore,
)

internal fun createHomeFeatureStores(): HomeFeatureStores {
    val foodStore = FoodStore(PreferencesManager.foodStore)
    val achievementStore = AchievementStore.getInstance(PreferencesManager.achievements)
    val gamificationStore = GamificationStore.getInstance(PreferencesManager.gamificationState)
    val rescueStore = RescueGuideStore.getInstance(PreferencesManager.rescueGuide)
    val vocabStore = VocabStore.getInstance(PreferencesManager.vocabStore)
    return HomeFeatureStores(
        foodStore = foodStore,
        achievementStore = achievementStore,
        gamificationStore = gamificationStore,
        rescueStore = rescueStore,
        vocabStore = vocabStore,
    )
}
