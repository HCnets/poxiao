package com.poxiao.app.zhijing.spirit

import com.poxiao.app.zhijing.domain.spirit.SpiritActionTarget
import com.poxiao.app.zhijing.domain.spirit.SpiritAssetCatalog
import com.poxiao.app.zhijing.domain.spirit.SpiritProgress
import com.poxiao.app.zhijing.domain.spirit.SpiritStateBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiritStateBuilderTest {

    private val builder = SpiritStateBuilder()

    @Test
    fun `fresh spirit starts as a level one egg with no experience`() {
        val state = builder.build(SpiritProgress())

        assertEquals("晓灵", state.name)
        assertEquals(1, state.level)
        assertEquals(0, state.experience)
        assertEquals(0, state.stage)
        assertEquals("初醒蛋", state.stageName)
        assertEquals(0, state.stageProgressPercent)
        assertEquals(0, state.energy)
        assertEquals(12, state.maxEnergy)
        assertEquals(0, state.bond)
        assertEquals(10, state.maxBond)
        assertEquals("等待唤醒", state.moodLabel)
        assertEquals(SpiritActionTarget.START_REVIEW, state.primaryActionTarget)
        assertEquals("dawnfox", state.genome.familyKey)
        assertEquals("dawnfox_stage_0_egg", state.spriteName)
        assertTrue(state.visualSeed.contains("stage:0"))
        assertTrue(state.assetKey.contains("stage_0"))
    }

    @Test
    fun `metrics alone never create experience`() {
        val state = builder.build(
            SpiritProgress(
                // 只有计数，没有 reducer 写入的 experience。
                reviewsCompleted = 100,
                correctReviews = 90,
                currentStreakDays = 20,
                examPlansCompleted = 3,
            ),
        )
        assertEquals(0, state.experience)
        assertEquals(0, state.stage)
        assertEquals(0, state.stageProgressPercent)
    }

    @Test
    fun `experience drives level stage energy and bond bounds`() {
        val progress = SpiritProgress(
            experience = 120,
            reviewsCompleted = 10,
            correctReviews = 8,
            currentStreakDays = 3,
            bestStreakDays = 3,
            awardedStreakDays = 3,
            examPlansCompleted = 1,
        )
        val state = builder.build(progress)

        assertEquals(7, state.level) // 1 + 120 / 20
        assertEquals(3, state.stage)
        assertEquals("同行期", state.stageName)
        assertEquals(12 + 3 * 6, state.maxEnergy)
        assertEquals(10 + 3 * 8, state.maxBond)
        assertEquals(state.maxEnergy, state.energy) // 原始能量 37，被上限夹住
        assertEquals(23, state.bond) // 10 + 8 + 3 + 2
        assertTrue(state.energy in 0..state.maxEnergy)
        assertTrue(state.bond in 0..state.maxBond)
    }

    @Test
    fun `completed today plan makes the spirit happy`() {
        val state = builder.build(
            SpiritProgress(
                reviewsCompleted = 2,
                correctReviews = 2,
                todayPlanTotal = 5,
                todayPlanDone = 5,
            ),
        )
        assertEquals("今日圆满", state.moodLabel)
    }

    @Test
    fun `remaining today plan becomes the next suggestion`() {
        val state = builder.build(
            SpiritProgress(
                reviewsCompleted = 3,
                correctReviews = 3,
                todayPlanTotal = 4,
                todayPlanDone = 1,
            ),
        )
        assertEquals(SpiritActionTarget.CONTINUE_TODAY_PLAN, state.primaryActionTarget)
        assertTrue(state.suggestion.contains("3"))
    }

    @Test
    fun `same seed produces identical state`() {
        val progress = SpiritProgress(experience = 60, reviewsCompleted = 5, correctReviews = 4)
        val first = builder.build(progress, identitySeed = "seed-a")
        val second = builder.build(progress, identitySeed = "seed-a")

        assertEquals(first, second)
        assertEquals(first.visualSeed, second.visualSeed)
        assertEquals(first.assetKey, second.assetKey)
    }

    @Test
    fun `different seeds produce different visual identities`() {
        val progress = SpiritProgress(experience = 60, reviewsCompleted = 5, correctReviews = 4)
        val first = builder.build(progress, identitySeed = "seed-a")
        val second = builder.build(progress, identitySeed = "seed-b")

        assertNotEquals(first.visualSeed, second.visualSeed)
        assertNotEquals(first.identitySeed, second.identitySeed)
        assertNotEquals(first.genome, second.genome)
    }

    @Test
    fun `sprite names cover all eight dawnfox stages`() {
        val expected = listOf(
            "dawnfox_stage_0_egg",
            "dawnfox_stage_1_tiny",
            "dawnfox_stage_2_studyling",
            "dawnfox_stage_3_partner",
            "dawnfox_stage_4_advanced",
            "dawnfox_stage_5_guardian",
            "dawnfox_stage_6_starlit",
            "dawnfox_stage_7_mythic",
        )
        expected.forEachIndexed { stage, name ->
            assertEquals(name, SpiritAssetCatalog.spriteName("dawnfox", stage))
        }
        assertEquals("dawnfox_stage_7_mythic", SpiritAssetCatalog.spriteName("dawnfox", 99))
        assertEquals("bookcat_stage_2", SpiritAssetCatalog.spriteName("bookcat", 2))
    }

    @Test
    fun `today plan snapshot is clamped`() {
        val overDone = SpiritProgress().withTodayPlan(total = 3, done = 9)
        assertEquals(3, overDone.todayPlanTotal)
        assertEquals(3, overDone.todayPlanDone)

        val negative = SpiritProgress().withTodayPlan(total = -2, done = 2)
        assertEquals(0, negative.todayPlanTotal)
        assertEquals(0, negative.todayPlanDone)
    }

    @Test
    fun `corrupted negative progress is normalized`() {
        val state = builder.build(
            SpiritProgress(
                experience = -50,
                todayPlanTotal = -3,
                todayPlanDone = 5,
            ),
        )
        assertEquals(0, state.experience)
        assertEquals(0, state.stage)
        assertEquals(0, state.metrics.todayPlanTotal)
        assertEquals(0, state.metrics.todayPlanDone)
    }
}
