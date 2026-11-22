package com.poxiao.app.zhijing

import com.poxiao.app.zhijing.domain.algo.DailyPlanComposer
import com.poxiao.app.zhijing.domain.algo.ExamModePolicy
import com.poxiao.app.zhijing.domain.algo.ExamPlanner
import com.poxiao.app.zhijing.domain.algo.ExamWindow
import com.poxiao.app.zhijing.domain.algo.Fsrs6Scheduler
import com.poxiao.app.zhijing.domain.algo.ReviewLogReplayer
import com.poxiao.app.zhijing.domain.algo.ReviewOutcome
import com.poxiao.app.zhijing.domain.model.CardPhase
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.model.ReviewLog
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D1 日课主线核心算法测试。
 *
 * 黄金向量来源（不是凭感觉）：
 * - py-fsrs 6.3.3 tests/test_basic.py 的 FSRS-6 公开测试；
 * - ts-fsrs 6.0.0 models/fsrs-6 的 FSRS6Model.forward（enableShortTerm=true/false）；
 * - 两组实现交叉验证后，取 ts-fsrs 8 位小数输出作为期望值。
 */
class D1CoreAlgoTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 11, 21)
    private val now = today.atStartOfDay(zone).toInstant().toEpochMilli()
    private val day = Fsrs6Scheduler.DAY_MILLIS
    private val hour = 3_600_000L

    // ---------------------------------------------------------------------
    // 1. FSRS-6 黄金向量
    // ---------------------------------------------------------------------

    @Test
    fun `fsrs6 matches official initial stability and difficulty vectors`() {
        val scheduler = Fsrs6Scheduler()

        val again = scheduler.initialState("c", ReviewGrade.AGAIN, now)
        assertClose(0.212, again.stability)
        assertClose(6.4133, again.difficulty)

        val hard = scheduler.initialState("c", ReviewGrade.HARD, now)
        assertClose(1.2931, hard.stability)
        assertClose(5.11217071, hard.difficulty)

        val good = scheduler.initialState("c", ReviewGrade.GOOD, now)
        assertClose(2.3065, good.stability)
        assertClose(2.11810397, good.difficulty)
        assertEquals(now + 2 * day, good.dueAt)

        val easy = scheduler.initialState("c", ReviewGrade.EASY, now)
        assertClose(8.2956, easy.stability)
        assertClose(1.0, easy.difficulty)
        assertEquals(now + 8 * day, easy.dueAt)
    }

    @Test
    fun `fsrs6 long term golden sequence matches ts fsrs 6_0_0`() {
        val scheduler = Fsrs6Scheduler()
        var state = scheduler.initialState("card-golden", ReviewGrade.GOOD, now)
        assertClose(2.3065, state.stability)
        assertClose(2.11810397, state.difficulty)

        // deltaT = 1
        state = scheduler.review(state, ReviewGrade.GOOD, now + day)
        assertClose(7.31530068, state.stability)
        assertClose(2.11121424, state.difficulty)

        // deltaT = 3
        state = scheduler.review(state, ReviewGrade.GOOD, now + 4 * day)
        assertClose(19.83347414, state.stability)
        assertClose(2.1043314, state.difficulty)

        // deltaT = 8, Again
        state = scheduler.review(state, ReviewGrade.AGAIN, now + 12 * day)
        assertClose(1.88059471, state.stability)
        assertClose(7.38997579, state.difficulty)
        assertEquals(1, state.lapses)

        // deltaT = 21, Good
        state = scheduler.review(state, ReviewGrade.GOOD, now + 33 * day)
        assertClose(13.3202632, state.stability)
        assertClose(7.37781418, state.difficulty)
    }

    @Test
    fun `fsrs6 same day short term sequence matches official vectors`() {
        val scheduler = Fsrs6Scheduler()
        var state = scheduler.initialState("card-same-day", ReviewGrade.GOOD, now)
        assertClose(2.3065, state.stability)

        val good = scheduler.reviewDetailed(state, ReviewGrade.GOOD, now + hour)
        assertTrue(good.sameDay)
        assertClose(2.3065, good.state.stability)
        state = good.state

        val hard = scheduler.reviewDetailed(state, ReviewGrade.HARD, now + 2 * hour)
        assertTrue(hard.sameDay)
        assertClose(2.3065, hard.state.stability)
        assertClose(4.74828477, hard.state.difficulty)
        state = hard.state

        val easy = scheduler.reviewDetailed(state, ReviewGrade.EASY, now + 3 * hour)
        assertClose(3.94605407, easy.state.stability)
        assertClose(2.97863464, easy.state.difficulty)
        state = easy.state

        val again = scheduler.reviewDetailed(state, ReviewGrade.AGAIN, now + 4 * hour)
        assertClose(1.28000936, again.state.stability)
        assertClose(7.67735332, again.state.difficulty)
        assertEquals(CardPhase.RELEARNING, again.phaseAfter)
    }

    @Test
    fun `fsrs6 without short term uses long term formula on same day`() {
        val scheduler = Fsrs6Scheduler(enableShortTerm = false)
        val initial = scheduler.initialState("c", ReviewGrade.GOOD, now)
        val again = scheduler.review(initial, ReviewGrade.AGAIN, now + hour)
        assertClose(0.52337685, again.stability)
    }

    // ---------------------------------------------------------------------
    // 2. 日志重放一致
    // ---------------------------------------------------------------------

    @Test
    fun `review log replay reproduces direct scheduling within 1e-6`() {
        val scheduler = Fsrs6Scheduler()
        val cardId = "card-replay"
        val grades = listOf(
            ReviewGrade.GOOD,
            ReviewGrade.GOOD,
            ReviewGrade.HARD,
            ReviewGrade.GOOD,
            ReviewGrade.AGAIN,
            ReviewGrade.EASY,
        )
        val offsets = longArrayOf(0, 1, 3, 8, 21, 40)

        var outcome: ReviewOutcome = scheduler.initialReview(cardId, grades[0], now)
        val logs = mutableListOf(logOf(outcome, grades[0], now, 0))
        for (i in 1 until grades.size) {
            val at = now + offsets[i] * day
            outcome = scheduler.reviewDetailed(outcome.state, grades[i], at)
            logs += logOf(outcome, grades[i], at, i)
        }
        val direct = outcome.state

        val replayed = ReviewLogReplayer(scheduler).replayDetailed(cardId, logs.reversed())
        assertFalse(replayed.versionMismatch)
        assertEquals(grades.size, replayed.logsApplied)
        assertClose(direct.stability, replayed.state.stability)
        assertClose(direct.difficulty, replayed.state.difficulty)
        assertEquals(direct.dueAt, replayed.state.dueAt)
        assertEquals(direct.reps, replayed.state.reps)
        assertEquals(direct.lapses, replayed.state.lapses)
    }

    // ---------------------------------------------------------------------
    // 3. 考试规划：覆盖优于基线
    // ---------------------------------------------------------------------

    @Test
    fun `exam planner projected coverage and value beat doing nothing`() {
        val examDate = today.plusDays(21)
        val cards = (1..6).map { i ->
            val c = card("c$i", difficulty = 5)
            ExamPlanner.CardInput(
                card = c,
                state = weakState(c.id),
                weight = if (i <= 3) 2.0 else 1.0,
            )
        }
        val plan = ExamPlanner().plan(
            examDate = examDate,
            cards = cards,
            now = now,
            dailyMinutes = 60,
            coverageThreshold = 0.90,
        )

        assertEquals(ExamWindow.SPRINT, plan.window)
        assertTrue("projected coverage should improve", plan.projectedCoverage > plan.baselineCoverage)
        assertTrue("projected value should improve", plan.projectedValue > plan.baselineValue)
        assertTrue("at least one card needs action", plan.cards.any { it.action != ExamPlanner.ExamAction.HOLD })
        assertTrue("today queue should not be empty", plan.todayQueue.isNotEmpty())
        assertTrue(plan.projectedCoverage >= 0.99)
    }

    @Test
    fun `exam mode policy follows sprint final week and post exam targets`() {
        val policy = ExamModePolicy()
        assertEquals(ExamWindow.NORMAL, policy.window(60))
        assertEquals(ExamWindow.SPRINT, policy.window(35))
        assertEquals(ExamWindow.FINAL_WEEK, policy.window(5))
        assertEquals(ExamWindow.PAST, policy.window(-1))

        val sprintHigh = policy.retention(2.0, 35)
        val sprintLow = policy.retention(1.0, 35)
        assertClose(0.94, sprintHigh)
        assertClose(0.85, sprintLow)
        assertTrue("high sprint retention must be 0.93..0.95", sprintHigh in 0.93..0.95)

        assertClose(0.95, policy.retention(2.0, 5))
        assertClose(0.90, policy.retention(1.0, 5))
        assertTrue(policy.coverageFirst(5))
        assertFalse(policy.coverageFirst(35))
        assertClose(0.90, policy.retention(2.0, -1))
    }

    // ---------------------------------------------------------------------
    // 4. 每日计划：基线 / 5 分钟 / 积压
    // ---------------------------------------------------------------------

    @Test
    fun `daily plan uses sixty minute baseline with buffer`() {
        val due = DailyPlanComposer.CardInput(card("due-1"), weakState("due-1"))
        val new = DailyPlanComposer.CardInput(card("new-1"), state = null)
        val later = DailyPlanComposer.CardInput(
            card("later-1"),
            state = strongState("later-1", dueAt = now + 5 * day),
        )
        val target = ExamTarget(
            id = "exam-1",
            title = "数据结构期末",
            courseName = "数据结构",
            examDate = today.plusDays(10),
            dailyMinutes = 60,
        )
        val plan = DailyPlanComposer().compose(
            today = today,
            target = target,
            cards = listOf(due, new, later),
            now = now,
            availableMinutes = 60,
        )

        assertTrue(plan.totalMinutes <= 60)
        assertTrue("buffer should be at least 10%", plan.bufferMinutes >= 6)
        assertTrue("review minutes", plan.reviewMinutes > 0)
        assertTrue("new minutes", plan.newMinutes > 0)
        assertTrue("practice minutes", plan.practiceMinutes > 0)
        assertEquals(60 - plan.totalMinutes, plan.bufferMinutes)
    }

    @Test
    fun `five minute mode returns at most two items and no more than five minutes`() {
        val due = DailyPlanComposer.CardInput(card("due-1", difficulty = 5), weakState("due-1"))
        val plan = DailyPlanComposer().compose(
            today = today,
            target = null,
            cards = listOf(due),
            now = now,
            availableMinutes = 5,
        )

        assertTrue(plan.minimumMode)
        assertTrue(plan.totalMinutes in 1..5)
        assertTrue(plan.items.isNotEmpty())
        assertTrue(plan.items.size <= 2)
        assertEquals(PlanItemKind.REVIEW, plan.items.first().kind)
        assertEquals(5, plan.totalMinutes)
    }

    @Test
    fun `backlog above fifty percent disables new learning`() {
        val weakCards = (1..10).map { i ->
            DailyPlanComposer.CardInput(card("due-$i", difficulty = 5), weakState("due-$i"))
        }
        val newCard = DailyPlanComposer.CardInput(card("brand-new"), state = null)
        val target = ExamTarget(
            id = "exam-1",
            title = "数据结构期末",
            courseName = "数据结构",
            examDate = today.plusDays(10),
            dailyMinutes = 60,
        )
        val plan = DailyPlanComposer().compose(
            today = today,
            target = target,
            cards = weakCards + newCard,
            now = now,
            availableMinutes = 60,
        )

        assertTrue("backlog ratio should exceed 0.5", plan.backlogRatio > 0.5)
        assertTrue("overloaded", plan.overloaded)
        assertTrue("new card must be paused", plan.items.none { it.cardId == "brand-new" })
        assertTrue("deferred due cards", plan.deferredReviews > 0)
        assertEquals(0, plan.newMinutes)
    }

    // ---------------------------------------------------------------------
    // 5. 边界
    // ---------------------------------------------------------------------

    @Test
    fun `empty cards and passed exam produce empty plans without crash`() {
        val composerPlan = DailyPlanComposer().compose(
            today = today,
            target = null,
            cards = emptyList(),
            now = now,
        )
        assertTrue(composerPlan.items.isEmpty())
        assertEquals(0, composerPlan.totalMinutes)

        val noCards = ExamPlanner().plan(
            examDate = today.plusDays(10),
            cards = emptyList(),
            now = now,
        )
        assertTrue(noCards.cards.isEmpty())
        assertEquals(0, noCards.todayMinutes)

        val passed = ExamPlanner().plan(
            examDate = today.minusDays(1),
            cards = listOf(ExamPlanner.CardInput(card("c1"), weakState("c1"))),
            now = now,
        )
        assertEquals(ExamWindow.PAST, passed.window)
        assertTrue(passed.cards.isEmpty())
        assertClose(0.0, passed.baselineValue)
        assertNotNull(passed.todayQueue)
    }

    // ---------------------------------------------------------------------
    // 工具
    // ---------------------------------------------------------------------

    private fun assertClose(expected: Double, actual: Double, eps: Double = 1e-6) {
        assertEquals(expected, actual, eps)
    }

    private fun logOf(
        outcome: ReviewOutcome,
        grade: ReviewGrade,
        at: Long,
        index: Int,
    ): ReviewLog = ReviewLog(
        id = "log-$index",
        cardId = outcome.state.cardId,
        rating = grade.value,
        stateBefore = outcome.phaseBefore,
        stabilityBefore = outcome.stabilityBefore,
        difficultyBefore = outcome.difficultyBefore,
        elapsedDays = outcome.elapsedDays,
        scheduledDays = outcome.scheduledDays,
        stateAfter = outcome.phaseAfter,
        stabilityAfter = outcome.state.stability,
        difficultyAfter = outcome.state.difficulty,
        schedulerVersion = Fsrs6Scheduler.VERSION,
        reviewedAt = at,
        latencyMs = 1_000,
        sameDay = outcome.sameDay,
    )

    private fun weakState(cardId: String): MemoryState = MemoryState(
        cardId = cardId,
        stability = 1.0,
        difficulty = 5.0,
        dueAt = now - day,
        lastReviewAt = now - 2 * day,
        reps = 3,
        lapses = 1,
        mastery = 0.2,
        updatedAt = now - 2 * day,
        schedulerVersion = Fsrs6Scheduler.VERSION,
    )

    private fun strongState(cardId: String, dueAt: Long): MemoryState = MemoryState(
        cardId = cardId,
        stability = 30.0,
        difficulty = 3.0,
        dueAt = dueAt,
        lastReviewAt = now - day,
        reps = 5,
        lapses = 0,
        mastery = 0.8,
        updatedAt = now - day,
        schedulerVersion = Fsrs6Scheduler.VERSION,
    )

    private fun card(
        id: String,
        difficulty: Int = 3,
        importance: Int = 2,
    ): KnowledgeCard = KnowledgeCard(
        id = id,
        noteId = "note-$id",
        courseName = "数据结构",
        chapter = "第一章",
        title = "知识点 $id",
        summary = "知识点 $id 是用于测试的定义。",
        sourceExcerpt = "知识点 $id 是用于测试的定义。",
        sourceStart = 0,
        sourceEnd = 20,
        importance = importance,
        difficulty = difficulty,
    )
}
