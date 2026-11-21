package com.poxiao.app.zhijing

import com.poxiao.app.zhijing.domain.algo.ExamCountdownPlanner
import com.poxiao.app.zhijing.domain.algo.FsrsScheduler
import com.poxiao.app.zhijing.domain.algo.KnowledgeCardExtractor
import com.poxiao.app.zhijing.domain.algo.MasteryEstimator
import com.poxiao.app.zhijing.domain.algo.QuestionFactory
import com.poxiao.app.zhijing.domain.algo.QuestionVerifier
import com.poxiao.app.zhijing.domain.model.AnswerStats
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.QuestionType
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.model.ZhijingConfig
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainAlgoTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 11, 21)
    private val day = 86_400_000L
    private val now = today.atStartOfDay(zone).toInstant().toEpochMilli()

    // ---- FSRS ----

    @Test
    fun `good grade creates a state with future due and positive stability`() {
        val scheduler = FsrsScheduler()
        val state = scheduler.initialState("card-1", ReviewGrade.GOOD, now)
        assertTrue(state.stability > 0)
        assertTrue(state.dueAt > now)
        assertTrue(state.mastery in 0.0..1.0)
        assertEquals(1, state.reps)
        assertEquals(0, state.lapses)
    }

    @Test
    fun `good review increases stability and again increases lapses`() {
        val scheduler = FsrsScheduler()
        val initial = scheduler.initialState("card-1", ReviewGrade.GOOD, now)
        val good = scheduler.review(initial, ReviewGrade.GOOD, now + day, ZhijingConfig())
        assertTrue("good review should grow stability", good.stability > initial.stability)
        assertEquals(0, good.lapses)

        val again = scheduler.review(initial, ReviewGrade.AGAIN, now + day, ZhijingConfig())
        assertEquals(1, again.lapses)
        assertTrue("again should not increase stability", again.stability <= initial.stability + 1e-9)
    }

    @Test
    fun `interval at ninety percent retention is close to stability`() {
        val scheduler = FsrsScheduler()
        val interval = scheduler.nextIntervalDays(stability = 10.0, desiredRetention = 0.9)
        assertTrue("interval=$interval", interval in 9..11)
    }

    @Test
    fun `retention curve is monotonically decreasing`() {
        val scheduler = FsrsScheduler()
        val state = scheduler.initialState("card-1", ReviewGrade.GOOD, now)
        val curve = scheduler.retentionCurve(state, 30, now)
        assertEquals(31, curve.size)
        for (i in 1 until curve.size) {
            assertTrue("curve must not increase at $i", curve[i] <= curve[i - 1] + 1e-9)
        }
        assertTrue(curve.first() in 0.8..1.0)
    }

    // ---- Mastery ----

    @Test
    fun `mastery goes up on correct and down on again`() {
        val estimator = MasteryEstimator()
        val up = estimator.update(0.5, ReviewGrade.GOOD, latencyMs = 5_000, expectedLatencyMs = 10_000)
        val down = estimator.update(0.5, ReviewGrade.AGAIN, latencyMs = 5_000, expectedLatencyMs = 10_000)
        assertTrue(up > 0.5)
        assertTrue(down < 0.5)
        assertTrue(up in 0.0..1.0)
        assertTrue(down in 0.0..1.0)
    }

    @Test
    fun `display blends accuracy only after five samples`() {
        val estimator = MasteryEstimator()
        val few = AnswerStats("c", total = 3, correct = 3, avgLatencyMs = 5_000, lastAnsweredAt = now)
        val many = AnswerStats("c", total = 10, correct = 8, avgLatencyMs = 5_000, lastAnsweredAt = now)
        assertEquals(0.5, estimator.display(0.5, few), 1e-9)
        assertEquals(0.6 * 0.5 + 0.4 * 0.8, estimator.display(0.5, many), 1e-9)
    }

    // ---- Planner ----

    private fun card(id: String, course: String = "数据结构", difficulty: Int = 3): KnowledgeCard =
        KnowledgeCard(
            id = id,
            noteId = "note-$id",
            courseName = course,
            chapter = "第一章",
            title = "知识点$id",
            summary = "知识点$id 是用于测试的示例定义。",
            sourceExcerpt = "知识点$id 是用于测试的示例定义。",
            sourceStart = 0,
            sourceEnd = 20,
            importance = 2,
            difficulty = difficulty,
        )

    @Test
    fun `planner covers every day until exam`() {
        val planner = ExamCountdownPlanner(zone = ZoneId.of("Asia/Shanghai"))
        val target = ExamTarget(
            id = "exam-1",
            title = "数据结构期末",
            courseName = "数据结构",
            examDate = today.plusDays(7),
            dailyMinutes = 60,
        )
        val cards = (1..6).map {
            ExamCountdownPlanner.PlannerCard(card("c$it"), state = null)
        }
        val result = planner.plan(today, target, cards, now)
        assertEquals(7, result.plans.size)
        assertEquals(today, result.plans.first().date)
        assertEquals(today.plusDays(6), result.plans.last().date)
        assertTrue(result.totalItems > 0)
    }

    @Test
    fun `due cards are hard constraint and can mark overloaded`() {
        val planner = ExamCountdownPlanner(zone = ZoneId.of("Asia/Shanghai"))
        val target = ExamTarget(
            id = "exam-1",
            title = "数据结构期末",
            courseName = "数据结构",
            examDate = today.plusDays(7),
            dailyMinutes = 20,
        )
        val dueCards = (1..4).map { i ->
            val c = card("d$i", difficulty = 5)
            ExamCountdownPlanner.PlannerCard(
                card = c,
                state = com.poxiao.app.zhijing.domain.model.MemoryState(
                    cardId = c.id,
                    stability = 1.0,
                    difficulty = 5.0,
                    dueAt = now - day,
                    lastReviewAt = now - 2 * day,
                    reps = 2,
                    lapses = 1,
                    mastery = 0.3,
                    updatedAt = now - 2 * day,
                ),
            )
        }
        val result = planner.plan(today, target, dueCards, now)
        val first = result.plans.first()
        assertEquals(4, first.items.size)
        assertTrue("capacity 16, four cards should overload", first.overloaded)
        assertTrue(result.overloadedDays.contains(first.date))
    }

    @Test
    fun `planner is deterministic for the same input`() {
        val planner = ExamCountdownPlanner(zone = ZoneId.of("Asia/Shanghai"))
        val target = ExamTarget(
            id = "exam-1",
            title = "数据结构期末",
            courseName = "数据结构",
            examDate = today.plusDays(7),
            dailyMinutes = 60,
        )
        val cards = (1..8).map { ExamCountdownPlanner.PlannerCard(card("c$it"), state = null) }
        val a = planner.plan(today, target, cards, now)
        val b = planner.plan(today, target, cards, now)
        assertEquals(a.plans.flatMap { it.items }.map { it.id }, b.plans.flatMap { it.items }.map { it.id })
    }

    // ---- Extractor ----

    @Test
    fun `extractor finds definition cards and keeps source excerpt`() {
        val extractor = KnowledgeCardExtractor()
        val content = """
            # 数据结构
            栈是一种后进先出的线性表，只允许在表尾插入和删除。
            队列是指先进先出的线性表，允许在表尾插入、表头删除。
            二叉树是每个节点最多有两个子节点的树结构。
            图的存储结构包括邻接矩阵和邻接表，邻接矩阵适合稠密图。
            散列表的冲突处理方法包括开放定址法和链地址法。
            排序算法的时间复杂度是衡量算法效率的重要指标。
        """.trimIndent()
        val cards = extractor.extract(
            KnowledgeCardExtractor.NoteInput(
                noteId = "note-1",
                courseName = "数据结构",
                noteTitle = "第一章",
                content = content,
            ),
        )
        assertTrue(cards.isNotEmpty())
        assertTrue(cards.any { it.title.contains("栈") })
        assertTrue(cards.all { content.contains(it.sourceExcerpt) })
        assertTrue(cards.any { it.importance >= 2 })
    }

    @Test
    fun `extractor returns empty for blank content`() {
        val extractor = KnowledgeCardExtractor()
        val cards = extractor.extract(
            KnowledgeCardExtractor.NoteInput("n", "c", "t", "   \n  "),
        )
        assertTrue(cards.isEmpty())
    }

    // ---- Questions ----

    @Test
    fun `factory produces verifiable cloze choice and true false`() {
        val factory = QuestionFactory(QuestionVerifier())
        val target = card("c1")
        val siblings = listOf(
            card("c2").copy(title = "队列", summary = "队列是先进先出的线性表。"),
            card("c3").copy(title = "二叉树", summary = "二叉树是每个节点最多有两个子节点的树。"),
            card("c4").copy(title = "图", summary = "图由顶点和边组成。"),
        )
        val questions = factory.generate(target, siblings, now)
        assertTrue(questions.isNotEmpty())
        assertTrue(questions.all { it.verified })

        val cloze = questions.firstOrNull { it.type == QuestionType.CLOZE }
        assertTrue("cloze should exist", cloze != null)
        assertFalse(cloze!!.stem.contains(cloze.answer))
        assertTrue(cloze.stem.contains("____"))

        val choice = questions.firstOrNull { it.type == QuestionType.SINGLE_CHOICE }
        assertTrue("choice should exist", choice != null)
        assertEquals(4, choice!!.options.size)
        assertTrue(choice.answer in choice.options)
        assertEquals(choice.options.size, choice.options.distinct().size)
    }

    @Test
    fun `verifier rejects answer not in source`() {
        val verifier = QuestionVerifier()
        val target = card("c1")
        val bad = com.poxiao.app.zhijing.domain.model.Question(
            id = "q",
            cardId = target.id,
            type = QuestionType.CLOZE,
            stem = "____ 是一个不存在的概念",
            answer = "不存在的答案",
            sourceExcerpt = target.sourceExcerpt,
            verified = false,
        )
        assertFalse(verifier.verify(bad, target))
    }
}
