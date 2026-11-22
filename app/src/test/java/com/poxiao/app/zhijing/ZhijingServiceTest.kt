package com.poxiao.app.zhijing

import com.poxiao.app.zhijing.domain.algo.KnowledgeCardExtractor
import com.poxiao.app.zhijing.domain.model.AnswerRecord
import com.poxiao.app.zhijing.domain.model.AnswerStats
import com.poxiao.app.zhijing.domain.model.ExamPoint
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.model.SourceType
import com.poxiao.app.zhijing.domain.repo.ZhijingRepository
import com.poxiao.app.zhijing.domain.service.ZhijingService
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZhijingServiceTest {

    private val today = LocalDate.of(2026, 11, 21)
    private val now = 1_920_000_000_000L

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

    private fun service(repo: FakeRepo): ZhijingService = ZhijingService(
        repo = repo,
        clock = { now },
    )

    private val note = KnowledgeCardExtractor.NoteInput(
        noteId = "note-1",
        courseName = "数据结构",
        noteTitle = "第一章 绪论",
        content = """
            # 数据结构
            栈是一种后进先出的线性表，只允许在表尾插入和删除。
            队列是指先进先出的线性表，允许在表尾插入、表头删除。
            二叉树是每个节点最多有两个子节点的树结构。
            图的存储结构包括邻接矩阵和邻接表，邻接矩阵适合稠密图。
            散列表的冲突处理方法包括开放定址法和链地址法。
            排序算法的时间复杂度是衡量算法效率的重要指标。
        """.trimIndent(),
    )

    @Test
    fun `end to end from note to evidence`() = runBlocking {
        val repo = FakeRepo()
        val service = service(repo)

        val cards = service.generateFromNote(note).getOrThrow()
        assertTrue("should extract cards", cards.isNotEmpty())
        assertTrue("should generate questions", repo.questions.isNotEmpty())

        val target = service.createExamTarget(
            title = "数据结构期末",
            courseName = "数据结构",
            examDate = today.plusDays(7),
            dailyMinutes = 60,
        ).getOrThrow()
        assertNotNull(repo.targets[target.id])

        val path = service.buildPath(target.id, today).getOrThrow()
        assertEquals(7, path.plans.size)
        assertTrue(path.totalItems > 0)
        assertTrue(repo.plan.isNotEmpty())

        val todayPlan = service.todayPlan(target.id, today).getOrThrow()
        assertTrue(todayPlan.items.isNotEmpty())

        val question = repo.questions.values.first()
        val submitted = service.submitAnswer(question.id, ReviewGrade.GOOD, 5_000, now, today).getOrThrow()
        assertTrue(submitted.correct)
        assertTrue(submitted.masteryDisplay > 0.0)
        assertNotNull(repo.states[question.cardId])

        val evidence = service.evidence(target.id, today).getOrThrow()
        assertEquals(0, evidence.coverage.totalPoints)
        assertTrue(evidence.averageMastery in 0.0..1.0)
        assertTrue(evidence.todayDone + evidence.todayTotal >= 0)
    }

    @Test
    fun `again marks incorrect and increments lapses`() = runBlocking {
        val repo = FakeRepo()
        val service = service(repo)
        service.generateFromNote(note).getOrThrow()
        val question = repo.questions.values.first()

        val first = service.submitAnswer(question.id, ReviewGrade.AGAIN, 8_000, now, today).getOrThrow()
        assertFalse(first.correct)
        assertEquals(1, first.state.lapses)

        val second = service.submitAnswer(question.id, ReviewGrade.GOOD, 4_000, now + 60_000, today).getOrThrow()
        assertTrue(second.correct)
        assertEquals(1, second.state.lapses)
    }

    @Test
    fun `exam points contribute to coverage denominator`() = runBlocking {
        val repo = FakeRepo()
        val service = service(repo)
        val cards = service.generateFromNote(note).getOrThrow()
        val target = service.createExamTarget(
            title = "数据结构期末",
            courseName = "数据结构",
            examDate = today.plusDays(7),
        ).getOrThrow()
        repo.upsertExamPoints(
            listOf(
                ExamPoint(
                    id = "p1",
                    examTargetId = target.id,
                    year = 2025,
                    courseName = "数据结构",
                    cardId = cards.first().id,
                    weight = 1.5,
                    sourceType = SourceType.SELF_BUILT,
                    sourceRef = "模拟卷 A",
                ),
            ),
        )
        val evidence = service.evidence(target.id, today).getOrThrow()
        assertEquals(1, evidence.coverage.totalPoints)
        assertEquals(0, evidence.coverage.coveredPoints)
    }
}
