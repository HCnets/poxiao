package com.poxiao.app.zhijing.spirit

import com.poxiao.app.zhijing.domain.spirit.SpiritStagePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiritStagePlannerTest {

    private val planner = SpiritStagePlanner()

    @Test
    fun `eight stage thresholds match v2 design`() {
        val cases = listOf(
            0 to 0,
            23 to 0,
            24 to 1,
            59 to 1,
            60 to 2,
            119 to 2,
            120 to 3,
            219 to 3,
            220 to 4,
            359 to 4,
            360 to 5,
            539 to 5,
            540 to 6,
            759 to 6,
            760 to 7,
            5_000 to 7,
        )
        cases.forEach { (experience, expectedStage) ->
            assertEquals(
                "experience=$experience",
                expectedStage,
                planner.plan(experience).stage,
            )
        }
    }

    @Test
    fun `negative experience is treated as zero`() {
        val state = planner.plan(-100)
        assertEquals(0, state.stage)
        assertEquals("初醒蛋", state.stageName)
        assertEquals(0, state.stageProgressPercent)
        assertFalse(state.evolutionReady)
    }

    @Test
    fun `stage names are the eight expected names`() {
        assertEquals(
            listOf(
                "初醒蛋",
                "幼灵期",
                "伴读期",
                "同行期",
                "进阶期",
                "守护期",
                "星辉期",
                "传说期",
            ),
            SpiritStagePlanner.STAGE_NAMES,
        )
        assertEquals(SpiritStagePlanner.MAX_STAGE, SpiritStagePlanner.STAGE_NAMES.lastIndex)
    }

    @Test
    fun `stage progress stays within its own span`() {
        val mid = planner.plan(42)
        assertEquals(1, mid.stage)
        assertEquals(50, mid.stageProgressPercent)
        assertEquals(24, mid.currentFloor)
        assertEquals(60, mid.nextFloor ?: -1)

        val last = planner.plan(760)
        assertEquals(7, last.stage)
        assertEquals(100, last.stageProgressPercent)
        assertFalse(last.evolutionReady)
        assertTrue(last.isMaxStage)
        assertNull(last.nextFloor)

        (0..1_000).forEach { experience ->
            val state = planner.plan(experience)
            assertTrue(
                "progress out of range at $experience",
                state.stageProgressPercent in 0..100,
            )
        }
    }

    @Test
    fun `evolution becomes ready at eighty five percent of the span`() {
        // 初醒蛋阶段跨度 24：20 XP = 83%，21 XP = 87%。
        assertFalse(planner.plan(20).evolutionReady)
        assertTrue(planner.plan(21).evolutionReady)
        assertEquals(83, planner.plan(20).stageProgressPercent)
        assertEquals(87, planner.plan(21).stageProgressPercent)
    }

    @Test
    fun `every stage has a non blank feedback`() {
        listOf(0, 24, 60, 120, 220, 360, 540, 760).forEach { experience ->
            assertTrue(planner.plan(experience).evolutionFeedback.isNotBlank())
        }
    }
}
