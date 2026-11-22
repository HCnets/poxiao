package com.poxiao.app.zhijing.plugin.api

import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.spirit.SpiritEvent
import com.poxiao.app.zhijing.domain.spirit.SpiritProgress
import com.poxiao.app.zhijing.domain.spirit.SpiritState

/** 一次事件归约的插件返回值。 */
data class SpiritUpdate(
    val state: SpiritState,
    val experienceDelta: Int,
)

/**
 * 晓灵成长门面：只暴露读取状态、上报真实事件、同步今日计划与重置。
 *
 * 经验规则仍在 domain.spirit.SpiritEventReducer；插件层不计算经验。
 */
interface SpiritPlugin {

    val identitySeed: String

    suspend fun loadProgress(): SpiritProgress

    suspend fun loadState(): SpiritState

    /** 上报任意真实事件。 */
    suspend fun onEvent(event: SpiritEvent): SpiritUpdate

    /** 复习完成事件快捷方法。 */
    suspend fun reviewCompleted(
        cardId: String,
        grade: ReviewGrade,
        correct: Boolean,
        atMillis: Long = System.currentTimeMillis(),
    ): SpiritUpdate

    /** 连续天数推进快捷方法。 */
    suspend fun streakAdvanced(
        days: Int,
        atMillis: Long = System.currentTimeMillis(),
    ): SpiritUpdate

    /** 考试计划完成快捷方法。 */
    suspend fun examPlanCompleted(
        targetId: String,
        items: Int,
        atMillis: Long = System.currentTimeMillis(),
    ): SpiritUpdate

    /** 只同步今日计划快照，不产生经验。 */
    suspend fun syncTodayPlan(totalItems: Int, doneItems: Int): SpiritState

    suspend fun reset()
}
