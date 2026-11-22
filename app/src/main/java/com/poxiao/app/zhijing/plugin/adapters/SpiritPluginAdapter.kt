package com.poxiao.app.zhijing.plugin.adapters

import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.spirit.SpiritEvent
import com.poxiao.app.zhijing.domain.spirit.SpiritGateway
import com.poxiao.app.zhijing.domain.spirit.SpiritProgress
import com.poxiao.app.zhijing.domain.spirit.SpiritState
import com.poxiao.app.zhijing.plugin.api.SpiritPlugin
import com.poxiao.app.zhijing.plugin.api.SpiritUpdate
import com.poxiao.app.zhijing.plugin.api.ZhijingPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginContext
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginIds

/**
 * [SpiritPlugin] 的默认适配器，包装现有 [SpiritGateway]。
 *
 * 经验始终由网关内部的 SpiritEventReducer 计算；本类不写任何成长规则。
 */
class SpiritPluginAdapter(
    private val gatewayProvider: () -> SpiritGateway,
) : SpiritPlugin, ZhijingPlugin {

    private val gateway: SpiritGateway
        get() = gatewayProvider()

    override val id: String = ZhijingPluginIds.SPIRIT
    override val version: String = ZhijingPluginIds.defaultVersion
    override val dependencies: Set<String> = ZhijingPluginIds.dependencies.getValue(id)

    override val identitySeed: String
        get() = gateway.identitySeed

    override suspend fun initialize(context: ZhijingPluginContext) = Unit

    override fun dispose() = Unit

    override suspend fun loadProgress(): SpiritProgress = gateway.loadProgress()

    override suspend fun loadState(): SpiritState = gateway.loadState()

    override suspend fun onEvent(event: SpiritEvent): SpiritUpdate {
        val reduction = gateway.onEvent(event)
        return SpiritUpdate(
            state = reduction.state,
            experienceDelta = reduction.experienceDelta,
        )
    }

    override suspend fun reviewCompleted(
        cardId: String,
        grade: ReviewGrade,
        correct: Boolean,
        atMillis: Long,
    ): SpiritUpdate = onEvent(
        SpiritEvent.ReviewCompleted(
            cardId = cardId,
            grade = grade,
            correct = correct,
            atMillis = atMillis,
        ),
    )

    override suspend fun streakAdvanced(days: Int, atMillis: Long): SpiritUpdate =
        onEvent(SpiritEvent.StreakAdvanced(days = days, atMillis = atMillis))

    override suspend fun examPlanCompleted(
        targetId: String,
        items: Int,
        atMillis: Long,
    ): SpiritUpdate = onEvent(
        SpiritEvent.ExamPlanCompleted(
            targetId = targetId,
            items = items,
            atMillis = atMillis,
        ),
    )

    override suspend fun syncTodayPlan(totalItems: Int, doneItems: Int): SpiritState =
        gateway.syncTodayPlan(totalItems, doneItems)

    override suspend fun reset() {
        gateway.reset()
    }
}
