package com.poxiao.app.zhijing.plugin

import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.spirit.SpiritEvent
import com.poxiao.app.zhijing.domain.spirit.SpiritEventReducer
import com.poxiao.app.zhijing.domain.spirit.SpiritGateway
import com.poxiao.app.zhijing.domain.spirit.SpiritProgress
import com.poxiao.app.zhijing.domain.spirit.SpiritReduction
import com.poxiao.app.zhijing.domain.spirit.SpiritState
import com.poxiao.app.zhijing.domain.spirit.SpiritStateBuilder
import com.poxiao.app.zhijing.plugin.adapters.SpiritPluginAdapter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiritPluginAdapterTest {

    private class FakeSpiritGateway : SpiritGateway {

        override val identitySeed: String = "test-seed"
        private val reducer = SpiritEventReducer()
        private val stateBuilder = SpiritStateBuilder()
        private var progress = SpiritProgress()

        override suspend fun loadProgress(): SpiritProgress = progress

        override suspend fun loadState(): SpiritState = stateBuilder.build(progress, identitySeed)

        override suspend fun onEvent(event: SpiritEvent): SpiritReduction {
            val reduction = reducer.reduce(progress, event, identitySeed)
            progress = reduction.progress
            return reduction
        }

        override suspend fun onEvents(events: List<SpiritEvent>): SpiritReduction {
            val reduction = reducer.reduceAll(progress, events, identitySeed)
            progress = reduction.progress
            return reduction
        }

        override suspend fun syncTodayPlan(totalItems: Int, doneItems: Int): SpiritState {
            progress = progress.withTodayPlan(totalItems, doneItems)
            return stateBuilder.build(progress, identitySeed)
        }

        override suspend fun reset() {
            progress = SpiritProgress()
        }
    }

    @Test
    fun `review event maps reduction and syncs today plan`() = runBlocking {
        val gateway = FakeSpiritGateway()
        val adapter = SpiritPluginAdapter(gatewayProvider = { gateway })

        assertEquals("test-seed", adapter.identitySeed)

        val update = adapter.reviewCompleted(
            cardId = "card-1",
            grade = ReviewGrade.GOOD,
            correct = true,
            atMillis = 1_000L,
        )

        assertTrue(update.experienceDelta > 0)
        assertEquals(1, update.state.metrics.reviewsCompleted)
        assertEquals(update.experienceDelta, adapter.loadProgress().experience)

        val synced = adapter.syncTodayPlan(totalItems = 5, doneItems = 2)
        assertEquals(5, synced.metrics.todayPlanTotal)
        assertEquals(2, synced.metrics.todayPlanDone)
        assertEquals(3, synced.metrics.todayPlanRemaining)
    }

    @Test
    fun `reset clears progress`() = runBlocking {
        val gateway = FakeSpiritGateway()
        val adapter = SpiritPluginAdapter(gatewayProvider = { gateway })
        adapter.reviewCompleted(
            cardId = "card-1",
            grade = ReviewGrade.EASY,
            correct = true,
            atMillis = 1_000L,
        )
        assertTrue(adapter.loadProgress().experience > 0)

        adapter.reset()

        assertEquals(0, adapter.loadProgress().experience)
    }
}
