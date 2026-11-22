package com.poxiao.app.zhijing.spirit

import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.spirit.SpiritEvent
import com.poxiao.app.zhijing.domain.spirit.SpiritEventReducer
import com.poxiao.app.zhijing.domain.spirit.SpiritProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiritEvolutionTest {

    private val reducer = SpiritEventReducer()

    @Test
    fun `stage up is emitted exactly once on the crossing event`() {
        val start = SpiritProgress(experience = 23)
        val crossing = reducer.reduce(
            start,
            SpiritEvent.ReviewCompleted(
                cardId = "card-1",
                grade = ReviewGrade.HARD,
                correct = true,
                atMillis = 123L,
            ),
        )

        assertEquals(25, crossing.progress.experience)
        assertEquals(1, crossing.state.stage)
        assertEquals(1, crossing.stageUps.size)
        val stageUp = requireNotNull(crossing.stageUp)
        assertEquals(0, stageUp.fromStage)
        assertEquals(1, stageUp.toStage)
        assertEquals("初醒蛋", stageUp.fromStageName)
        assertEquals("幼灵期", stageUp.toStageName)
        assertEquals(123L, stageUp.atMillis)
        assertTrue(stageUp.feedback.contains("幼灵期"))

        val after = reducer.reduce(
            crossing.progress,
            SpiritEvent.ReviewCompleted(
                cardId = "card-2",
                grade = ReviewGrade.GOOD,
                correct = true,
            ),
        )
        assertEquals(1, after.state.stage)
        assertNull(after.stageUp)
        assertTrue(after.stageUps.isEmpty())
    }

    @Test
    fun `duplicate real events cannot emit a stage up`() {
        val progress = SpiritProgress(
            experience = 23,
            completedExamTargetIds = listOf("exam-1"),
        )
        val duplicate = reducer.reduce(
            progress,
            SpiritEvent.ExamPlanCompleted(targetId = "exam-1", items = 4),
        )
        assertEquals(0, duplicate.experienceDelta)
        assertEquals(23, duplicate.progress.experience)
        assertEquals(0, duplicate.state.stage)
        assertNull(duplicate.stageUp)
        assertTrue(duplicate.stageUps.isEmpty())
    }

    @Test
    fun `no events means no stage up`() {
        val reduction = reducer.reduceAll(SpiritProgress(experience = 760), emptyList())
        assertEquals(7, reduction.state.stage)
        assertNull(reduction.stageUp)
        assertTrue(reduction.stageUps.isEmpty())
        assertEquals(0, reduction.experienceDelta)
    }

    @Test
    fun `batch replay records each threshold crossing in order`() {
        val events = listOf(
            SpiritEvent.StreakAdvanced(days = 7, atMillis = 10L),
            SpiritEvent.ExamPlanCompleted(targetId = "exam-1", items = 100, atMillis = 20L),
        )
        val reduction = reducer.reduceAll(SpiritProgress(), events)

        // 36 XP -> 幼灵期；再 +40 XP -> 伴读期。
        assertEquals(76, reduction.progress.experience)
        assertEquals(2, reduction.state.stage)
        assertEquals(2, reduction.stageUps.size)
        assertEquals(listOf(0 to 1, 1 to 2), reduction.stageUps.map { it.fromStage to it.toStage })
        assertEquals(reduction.stageUps.last(), reduction.stageUp)
        assertEquals(listOf(10L, 20L), reduction.stageUps.map { it.atMillis })
    }

    @Test
    fun `streak without crossing does not emit and later crossing emits only once`() {
        val first = reducer.reduce(SpiritProgress(), SpiritEvent.StreakAdvanced(days = 3))
        assertEquals(14, first.progress.experience)
        assertEquals(0, first.state.stage)
        assertNull(first.stageUp)

        val repeated = reducer.reduce(first.progress, SpiritEvent.StreakAdvanced(days = 3))
        assertEquals(0, repeated.experienceDelta)
        assertNull(repeated.stageUp)

        val crossed = reducer.reduce(repeated.progress, SpiritEvent.StreakAdvanced(days = 7))
        assertEquals(36, crossed.progress.experience)
        assertEquals(1, crossed.state.stage)
        assertEquals(1, crossed.stageUps.size)
        val crossedStageUp = requireNotNull(crossed.stageUp)
        assertEquals(0, crossedStageUp.fromStage)
        assertEquals(1, crossedStageUp.toStage)

        val stillSame = reducer.reduce(crossed.progress, SpiritEvent.StreakAdvanced(days = 7))
        assertNull(stillSame.stageUp)
        assertTrue(stillSame.stageUps.isEmpty())
    }
}
