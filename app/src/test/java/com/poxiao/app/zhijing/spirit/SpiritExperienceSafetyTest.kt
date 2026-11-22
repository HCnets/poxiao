package com.poxiao.app.zhijing.spirit

import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.spirit.SpiritEvent
import com.poxiao.app.zhijing.domain.spirit.SpiritEventReducer
import com.poxiao.app.zhijing.domain.spirit.SpiritExperienceRules
import com.poxiao.app.zhijing.domain.spirit.SpiritProgress
import com.poxiao.app.zhijing.domain.spirit.SpiritStateBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiritExperienceSafetyTest {

    private val reducer = SpiritEventReducer()

    @Test
    fun `every experience rule is non-negative even with corrupted inputs`() {
        ReviewGrade.entries.forEach { grade ->
            listOf(true, false).forEach { correct ->
                assertTrue(
                    "reviewXp($grade, $correct)",
                    SpiritExperienceRules.reviewXp(grade, correct) >= 0,
                )
            }
        }
        assertEquals(0, SpiritExperienceRules.streakXp(previousAwardedDays = 5, days = -10))
        assertEquals(0, SpiritExperienceRules.streakXp(previousAwardedDays = -5, days = 0))
        assertTrue(SpiritExperienceRules.streakXp(previousAwardedDays = -5, days = 3) >= 0)
        assertTrue(SpiritExperienceRules.examPlanXp(items = -10) >= 0)
        assertTrue(SpiritExperienceRules.examPlanXp(items = 0) >= 0)
        assertTrue(SpiritExperienceRules.examPlanXp(items = 10_000) <= SpiritExperienceRules.EXAM_PLAN_MAX)

        // 损坏的超大整数不能让经验溢出成负数。
        assertTrue(SpiritExperienceRules.streakXp(0, Int.MAX_VALUE) > 0)
        assertEquals(0, SpiritExperienceRules.streakXp(Int.MAX_VALUE, Int.MAX_VALUE))
        assertEquals(SpiritExperienceRules.EXAM_PLAN_MAX, SpiritExperienceRules.examPlanXp(Int.MAX_VALUE))
    }

    @Test
    fun `extreme event input cannot overflow experience negative`() {
        val reduction = reducer.reduce(
            SpiritProgress(experience = Int.MAX_VALUE - 1),
            SpiritEvent.ExamPlanCompleted(targetId = "exam-max", items = Int.MAX_VALUE),
        )
        assertEquals(Int.MAX_VALUE, reduction.progress.experience)
        assertTrue(reduction.progress.experience >= 0)
        assertEquals(SpiritExperienceRules.EXAM_PLAN_MAX, reduction.experienceDelta)
    }

    @Test
    fun `corrupted negative experience is normalized before adding new xp`() {
        val reduction = reducer.reduce(
            SpiritProgress(experience = -500),
            SpiritEvent.ReviewCompleted("card-1", ReviewGrade.GOOD, correct = true),
        )

        assertTrue(reduction.progress.experience >= 0)
        assertEquals(SpiritExperienceRules.REVIEW_GOOD + SpiritExperienceRules.CORRECT_BONUS, reduction.progress.experience)
        assertEquals(0, reduction.state.stage)
        assertTrue(reduction.state.experience >= 0)
    }

    @Test
    fun `state built from corrupted ledger never exposes negative xp`() {
        val state = SpiritStateBuilder().build(SpiritProgress(experience = Int.MIN_VALUE))
        assertEquals(0, state.experience)
        assertEquals(0, state.stage)
        assertEquals(0, state.stageProgressPercent)
    }

    @Test
    fun `experience never decreases under any event sequence`() {
        val events = listOf(
            SpiritEvent.ReviewCompleted("card-1", ReviewGrade.AGAIN, correct = false),
            SpiritEvent.ReviewCompleted("card-2", ReviewGrade.HARD, correct = false),
            SpiritEvent.ReviewCompleted("card-3", ReviewGrade.GOOD, correct = true),
            SpiritEvent.ReviewCompleted("card-4", ReviewGrade.EASY, correct = true),
            SpiritEvent.StreakAdvanced(days = 5),
            SpiritEvent.StreakAdvanced(days = 5),
            SpiritEvent.StreakAdvanced(days = 2),
            SpiritEvent.ExamPlanCompleted("exam-1", items = 10),
            SpiritEvent.ExamPlanCompleted("exam-1", items = 10),
            SpiritEvent.ExamPlanCompleted("exam-2", items = 100),
        )

        var progress = SpiritProgress()
        events.forEach { event ->
            val before = progress.experience
            val reduction = reducer.reduce(progress, event)
            assertTrue(
                "delta must be non-negative for $event",
                reduction.experienceDelta >= 0,
            )
            assertTrue(
                "experience must not decrease for $event",
                reduction.progress.experience >= before,
            )
            assertEquals(before + reduction.experienceDelta, reduction.progress.experience)
            progress = reduction.progress
        }
    }
}
