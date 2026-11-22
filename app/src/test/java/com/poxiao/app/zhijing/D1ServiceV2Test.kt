package com.poxiao.app.zhijing

import com.poxiao.app.zhijing.domain.algo.ExamWindow
import com.poxiao.app.zhijing.domain.algo.Fsrs6Scheduler
import com.poxiao.app.zhijing.domain.model.AnswerRecord
import com.poxiao.app.zhijing.domain.model.AnswerStats
import com.poxiao.app.zhijing.domain.model.CardPhase
import com.poxiao.app.zhijing.domain.model.ExamPoint
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.model.QuestionType
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.model.ReviewLogStore
import com.poxiao.app.zhijing.domain.model.InMemoryReviewLogStore
import com.poxiao.app.zhijing.domain.repo.ZhijingRepository
import com.poxiao.app.zhijing.domain.service.ZhijingService
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** D1 服务层 V2 测试：只追加日志、FSRS-6 状态、考试计划、今日计划。 */
class D1ServiceV2Test {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 11, 21)
    private val now = today.atStartOfDay(zone).toInstant().toEpochMilli()
    private val day = Fsrs6Scheduler.DAY_MILLIS

    @Test
    fun `submitAnswerV2 appends review log and updates fsrs6 state`() = runBlocking {
        val repo = FakeRepo()
        val logStore: ReviewLogStore = InMemoryReviewLogStore()
        val service = ZhijingService(repo = repo, clock = { now }, reviewLogStore = logStore)
        val card = card("c1")
        val question = question("q1", card.id)
        repo.cards[card.id] = card
        repo.questions[question.id] = question

        val first = service.submitAnswerV2(
            questionId = question.id,
            grade = ReviewGrade.GOOD,
            latencyMs = 5_000,
            now = now,
            today = today,
        ).getOrThrow()

        assertEquals(Fsrs6Scheduler.VERSION, first.state.schedulerVersion)
        assertEquals(CardPhase.NEW, first.log.stateBefore)
        assertEquals(CardPhase.REVIEW, first.log.stateAfter)
        assertTrue(first.log.scheduledDays >= 1)
        assertFalse(first.log.sameDay)
        assertEquals(1, logStore.all().size)
        assertEquals(1, repo.answers.size)
        assertEquals(Fsrs6Scheduler.VERSION, repo.answers.first().schedulerVersion)
        assertEquals(first.state.stability, repo.states[card.id]!!.stability, 1e-9)

        val second = service.submitAnswerV2(
            questionId = question.id,
            grade = ReviewGrade.GOOD,
            latencyMs = 4_000,
            now = now + 60_000,
            today = today,
        ).getOrThrow()

        assertEquals(2, logStore.all().size)
        assertTrue("same-day repeat must be flagged", second.log.sameDay)
        assertEquals(CardPhase.REVIEW, second.log.stateBefore)
        assertEquals(first.state.stability, second.state.stability, 1e-9)
        assertEquals(2, repo.answers.size)
        assertTrue(repo.answers.all { it.schedulerVersion == Fsrs6Scheduler.VERSION })
    }

    @Test
    fun `todayPlanV2 persists composed plan and examPlan returns card priorities`() = runBlocking {
        val repo = FakeRepo()
        val service = ZhijingService(repo = repo, clock = { now })
        val dueCard = card("due-1")
        val newCard = card("new-1")
        repo.cards[dueCard.id] = dueCard
        repo.cards[newCard.id] = newCard
        repo.states[dueCard.id] = weakState(dueCard.id)

        val target = service.createExamTarget(
            title = "数据结构期末",
            courseName = "数据结构",
            examDate = today.plusDays(21),
            dailyMinutes = 60,
        ).getOrThrow()

        val plan = service.todayPlanV2(
            targetId = target.id,
            today = today,
            now = now,
            availableMinutes = 60,
            persist = true,
        ).getOrThrow()

        assertTrue(plan.items.isNotEmpty())
        assertTrue(plan.totalMinutes <= 60)
        assertTrue(repo.plan.any { it.planDate == today })
        assertNotNull(plan.summary)

        val exam = service.examPlan(target.id, now = now).getOrThrow()
        assertEquals(ExamWindow.SPRINT, exam.window)
        assertEquals(2, exam.cards.size)
        assertTrue(exam.projectedValue >= exam.baselineValue)
        assertTrue(exam.cards.any { it.action != com.poxiao.app.zhijing.domain.algo.ExamPlanner.ExamAction.HOLD })
    }

    @Test
    fun `loadPath preserves done status and buildPath resets it`() = runBlocking {
        val repo = FakeRepo()
        val service = ZhijingService(repo = repo, clock = { now })
        val card = card("done-card")
        repo.cards[card.id] = card
        val target = service.createExamTarget(
            title = "数据结构期末",
            courseName = "数据结构",
            examDate = today.plusDays(3),
            dailyMinutes = 60,
        ).getOrThrow()
        repo.plan += PlanItem(
            id = "plan-${today}-${card.id}",
            planDate = today,
            cardId = card.id,
            questionId = null,
            kind = PlanItemKind.PRACTICE,
            minutes = 12,
            priority = 5.0,
            reason = "新卡练习",
            status = PlanItemStatus.DONE,
        )

        val loaded = service.loadPath(target.id, today).getOrThrow()
        assertEquals(
            PlanItemStatus.DONE,
            loaded.plans.first { it.date == today }.items.single().status,
        )

        val rebuilt = service.buildPath(target.id, today).getOrThrow()
        assertTrue(
            rebuilt.plans.first { it.date == today }.items.none { it.status == PlanItemStatus.DONE },
        )
    }

    // ---------------------------------------------------------------------
    // Fake repository
    // ---------------------------------------------------------------------

    private class FakeRepo : ZhijingRepository {
        val cards = linkedMapOf<String, KnowledgeCard>()
        val questions = linkedMapOf<String, Question>()
        val states = linkedMapOf<String, MemoryState>()
        val answers = mutableListOf<AnswerRecord>()
        val targets = linkedMapOf<String, ExamTarget>()
        val points = mutableListOf<ExamPoint>()
        val plan = mutableListOf<PlanItem>()

        override suspend fun upsertCards(cards: List<KnowledgeCard>) {
            cards.forEach { this.cards[it.id] = it }
        }

        override suspend fun cardsForNote(noteId: String): List<KnowledgeCard> =
            cards.values.filter { it.noteId == noteId }

        override suspend fun allCards(): List<KnowledgeCard> = cards.values.toList()

        override suspend fun card(cardId: String): KnowledgeCard? = cards[cardId]

        override suspend fun deleteCardsForNote(noteId: String) {
            val ids = cards.values.filter { it.noteId == noteId }.map { it.id }.toSet()
            ids.forEach { cards.remove(it); states.remove(it) }
            questions.entries.removeAll { it.value.cardId in ids }
        }

        override suspend fun upsertQuestions(questions: List<Question>) {
            questions.forEach { this.questions[it.id] = it }
        }

        override suspend fun questionsForCard(cardId: String): List<Question> =
            questions.values.filter { it.cardId == cardId }

        override suspend fun question(questionId: String): Question? = questions[questionId]

        override suspend fun memoryState(cardId: String): MemoryState? = states[cardId]

        override suspend fun upsertMemoryState(state: MemoryState) {
            states[state.cardId] = state
        }

        override suspend fun memoryStates(): List<MemoryState> = states.values.toList()

        override suspend fun saveAnswer(record: AnswerRecord) {
            answers += record
        }

        override suspend fun answerStats(cardId: String): AnswerStats {
            val list = answers.filter { it.cardId == cardId }
            return AnswerStats(
                cardId = cardId,
                total = list.size,
                correct = list.count { it.correct },
                avgLatencyMs = if (list.isEmpty()) 0 else list.map { it.latencyMs }.average().toLong(),
                lastAnsweredAt = list.maxOfOrNull { it.answeredAt },
            )
        }

        override suspend fun recentAnswers(cardId: String, limit: Int): List<AnswerRecord> =
            answers.filter { it.cardId == cardId }.sortedByDescending { it.answeredAt }.take(limit)

        override suspend fun examTargets(): List<ExamTarget> = targets.values.toList()

        override suspend fun examTarget(id: String): ExamTarget? = targets[id]

        override suspend fun upsertExamTarget(target: ExamTarget) {
            targets[target.id] = target
        }

        override suspend fun deleteExamTarget(id: String) {
            targets.remove(id)
            points.removeAll { it.examTargetId == id }
        }

        override suspend fun examPoints(targetId: String): List<ExamPoint> =
            points.filter { it.examTargetId == targetId }

        override suspend fun upsertExamPoints(points: List<ExamPoint>) {
            this.points += points
        }

        override suspend fun replacePlan(dates: List<LocalDate>, items: List<PlanItem>) {
            plan.removeAll { it.planDate in dates }
            plan += items
        }

        override suspend fun planFor(date: LocalDate): List<PlanItem> =
            plan.filter { it.planDate == date }

        override suspend fun plansFrom(date: LocalDate): List<PlanItem> =
            plan.filter { it.planDate >= date }

        override suspend fun updatePlanItem(item: PlanItem) {
            val idx = plan.indexOfFirst { it.id == item.id }
            if (idx >= 0) plan[idx] = item
        }

        override suspend fun updatePlanDate(itemId: String, date: LocalDate) {
            val idx = plan.indexOfFirst { it.id == itemId }
            if (idx >= 0) plan[idx] = plan[idx].copy(planDate = date)
        }

        override suspend fun clearAll() {
            cards.clear(); questions.clear(); states.clear(); answers.clear()
            targets.clear(); points.clear(); plan.clear()
        }

        override suspend fun exportJson(): String = "{}"

        override suspend fun importJson(json: String) = Unit
    }

    private fun card(id: String, difficulty: Int = 3): KnowledgeCard = KnowledgeCard(
        id = id,
        noteId = "note-$id",
        courseName = "数据结构",
        chapter = "第一章",
        title = "知识点 $id",
        summary = "知识点 $id 是用于测试的定义。",
        sourceExcerpt = "知识点 $id 是用于测试的定义。",
        sourceStart = 0,
        sourceEnd = 20,
        importance = 2,
        difficulty = difficulty,
    )

    private fun question(id: String, cardId: String): Question = Question(
        id = id,
        cardId = cardId,
        type = QuestionType.CLOZE,
        stem = "____ 是后进先出的线性表。",
        answer = "栈",
        sourceExcerpt = "栈是后进先出的线性表。",
        verified = true,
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
}
