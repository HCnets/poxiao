package com.poxiao.app.zhijing.spirit

import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.spirit.SpiritActionTarget
import com.poxiao.app.zhijing.domain.spirit.SpiritEvent
import com.poxiao.app.zhijing.domain.spirit.SpiritEventReducer
import com.poxiao.app.zhijing.domain.spirit.SpiritExperienceRules
import com.poxiao.app.zhijing.domain.spirit.SpiritProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiritEventReducerTest {

    private val reducer = SpiritEventReducer()

    @Test
    fun `again does not grant any experience`() {
        val reduction = reducer.reduce(
            SpiritProgress(),
            SpiritEvent.ReviewCompleted(
                cardId = "card-1",
                grade = ReviewGrade.AGAIN,
                correct = false,
            ),
        )

        assertEquals(0, reduction.experienceDelta)
        assertEquals(0, reduction.progress.experience)
        assertEquals(0, reduction.state.experience)
        assertEquals(1, reduction.progress.reviewsCompleted)
        assertEquals(0, reduction.progress.correctReviews)
        assertEquals(1, reduction.progress.incorrectReviews)
        assertEquals(0, reduction.state.stage)
    }

    @Test
    fun `again never grants experience even if upstream marks it correct`() {
        assertEquals(
            0,
            SpiritExperienceRules.reviewXp(ReviewGrade.AGAIN, correct = true),
        )
        val reduction = reducer.reduce(
            SpiritProgress(),
            SpiritEvent.ReviewCompleted("card-1", ReviewGrade.AGAIN, correct = true),
        )
        assertEquals(0, reduction.experienceDelta)
        assertEquals(0, reduction.progress.experience)
    }

    @Test
    fun `good grants positive experience`() {
        val reduction = reducer.reduce(
            SpiritProgress(),
            SpiritEvent.ReviewCompleted("card-1", ReviewGrade.GOOD, correct = true),
        )

        assertEquals(
            SpiritExperienceRules.REVIEW_GOOD + SpiritExperienceRules.CORRECT_BONUS,
            reduction.experienceDelta,
        )
        assertTrue(reduction.experienceDelta > 0)
        assertEquals(reduction.experienceDelta, reduction.progress.experience)
        assertEquals(reduction.experienceDelta, reduction.state.experience)
        assertEquals(1, reduction.progress.correctReviews)
        assertEquals(0, reduction.progress.incorrectReviews)
    }

    @Test
    fun `hard is positive but lower than good and easy`() {
        val hard = SpiritExperienceRules.reviewXp(ReviewGrade.HARD, correct = true)
        val good = SpiritExperienceRules.reviewXp(ReviewGrade.GOOD, correct = true)
        val easy = SpiritExperienceRules.reviewXp(ReviewGrade.EASY, correct = true)

        assertTrue(hard > 0)
        assertTrue(good > hard)
        assertTrue(easy > good)
    }

    @Test
    fun `wrong hard review only grants completion experience`() {
        val reduction = reducer.reduce(
            SpiritProgress(),
            SpiritEvent.ReviewCompleted("card-1", ReviewGrade.HARD, correct = false),
        )
        assertEquals(SpiritExperienceRules.REVIEW_HARD, reduction.experienceDelta)
    }

    @Test
    fun `eight good reviews unlock the first evolution`() {
        var progress = SpiritProgress()
        var stageAfterLast = 0
        var stageNameAfterLast = ""

        repeat(8) { index ->
            val reduction = reducer.reduce(
                progress,
                SpiritEvent.ReviewCompleted("card-$index", ReviewGrade.GOOD, correct = true),
            )
            progress = reduction.progress
            stageAfterLast = reduction.state.stage
            stageNameAfterLast = reduction.state.stageName
        }

        assertEquals(24, progress.experience)
        assertEquals(1, stageAfterLast)
        assertEquals("幼灵期", stageNameAfterLast)
    }

    @Test
    fun `streak grants experience once per new day`() {
        val first = reducer.reduce(SpiritProgress(), SpiritEvent.StreakAdvanced(days = 3))
        val expectedFirst = 3 * SpiritExperienceRules.STREAK_DAY + 5
        assertEquals(expectedFirst, first.experienceDelta)
        assertEquals(3, first.progress.currentStreakDays)
        assertEquals(3, first.progress.bestStreakDays)
        assertEquals(3, first.progress.awardedStreakDays)

        val repeated = reducer.reduce(first.progress, SpiritEvent.StreakAdvanced(days = 3))
        assertEquals(0, repeated.experienceDelta)
        assertEquals(first.progress.experience, repeated.progress.experience)

        val advanced = reducer.reduce(repeated.progress, SpiritEvent.StreakAdvanced(days = 4))
        assertEquals(SpiritExperienceRules.STREAK_DAY, advanced.experienceDelta)
        assertEquals(4, advanced.progress.bestStreakDays)
    }

    @Test
    fun `streak reset cannot farm experience by climbing again`() {
        val reached = reducer.reduce(SpiritProgress(), SpiritEvent.StreakAdvanced(days = 4))
        val reset = reducer.reduce(reached.progress, SpiritEvent.StreakAdvanced(days = 0))

        assertEquals(0, reset.experienceDelta)
        assertEquals(0, reset.progress.currentStreakDays)

        val climbedAgain = reducer.reduce(reset.progress, SpiritEvent.StreakAdvanced(days = 3))
        assertEquals(0, climbedAgain.experienceDelta)
        assertEquals(3, climbedAgain.progress.currentStreakDays)
    }

    @Test
    fun `exam plan completion is deduplicated by target id`() {
        val first = reducer.reduce(
            SpiritProgress(),
            SpiritEvent.ExamPlanCompleted(targetId = "exam-1", items = 4),
        )
        assertEquals(
            SpiritExperienceRules.EXAM_PLAN_BASE + 4 * SpiritExperienceRules.EXAM_PLAN_PER_ITEM,
            first.experienceDelta,
        )
        assertEquals(1, first.progress.examPlansCompleted)
        assertEquals(4, first.progress.planItemsCompleted)
        assertTrue(first.progress.completedExamTargetIds.contains("exam-1"))

        val repeated = reducer.reduce(
            first.progress,
            SpiritEvent.ExamPlanCompleted(targetId = "exam-1", items = 4),
        )
        assertEquals(0, repeated.experienceDelta)
        assertEquals(first.progress.experience, repeated.progress.experience)
        assertEquals(1, repeated.progress.examPlansCompleted)

        val another = reducer.reduce(
            repeated.progress,
            SpiritEvent.ExamPlanCompleted(targetId = "exam-2", items = 100),
        )
        assertEquals(SpiritExperienceRules.EXAM_PLAN_MAX, another.experienceDelta)
    }

    @Test
    fun `events drive mood and suggestion`() {
        val wrong = reducer.reduce(
            SpiritProgress(),
            SpiritEvent.ReviewCompleted("card-1", ReviewGrade.AGAIN, correct = false),
        )
        assertEquals("需要复盘", wrong.state.moodLabel)
        assertEquals(SpiritActionTarget.REVIEW_MISTAKES, wrong.state.primaryActionTarget)

        val good = reducer.reduce(
            SpiritProgress(),
            SpiritEvent.ReviewCompleted("card-1", ReviewGrade.GOOD, correct = true),
        )
        assertEquals("被鼓励中", good.state.moodLabel)
        assertEquals(SpiritActionTarget.CONTINUE_REVIEW, good.state.primaryActionTarget)
    }

    @Test
    fun `reduce all replays events and sums deltas`() {
        val events = listOf(
            SpiritEvent.ReviewCompleted("card-1", ReviewGrade.GOOD, correct = true),
            SpiritEvent.StreakAdvanced(days = 1),
        )
        val reduction = reducer.reduceAll(SpiritProgress(), events)

        assertEquals(6, reduction.experienceDelta)
        assertEquals(6, reduction.progress.experience)
        assertEquals(1, reduction.progress.reviewsCompleted)
        assertEquals(1, reduction.progress.currentStreakDays)
    }

    @Test
    fun `event timestamps keep the latest activity`() {
        val reduction = reducer.reduce(
            SpiritProgress(),
            SpiritEvent.ReviewCompleted(
                cardId = "card-1",
                grade = ReviewGrade.GOOD,
                correct = true,
                atMillis = 1_000L,
            ),
        )
        assertEquals(1_000L, reduction.progress.lastEventAt ?: 0L)

        val later = reducer.reduce(
            reduction.progress,
            SpiritEvent.StreakAdvanced(days = 1, atMillis = 2_000L),
        )
        assertEquals(2_000L, later.progress.lastEventAt ?: 0L)

        val older = reducer.reduce(
            later.progress,
            SpiritEvent.StreakAdvanced(days = 1, atMillis = 500L),
        )
        assertEquals(2_000L, older.progress.lastEventAt ?: 0L)
    }
}
