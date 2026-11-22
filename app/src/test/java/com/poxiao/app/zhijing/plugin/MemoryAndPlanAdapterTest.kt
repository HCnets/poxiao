package com.poxiao.app.zhijing.plugin

import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.zhijing.plugin.adapters.MemoryPluginAdapter
import com.poxiao.app.zhijing.plugin.adapters.PlanPluginAdapter
import com.poxiao.app.zhijing.plugin.api.MemoryNote
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryAndPlanAdapterTest {

    private val today = LocalDate.of(2026, 11, 21)
    private val now = 1_920_000_000_000L
    private val examDate = today.plusDays(7)

    private val note = MemoryNote(
        id = "note-1",
        courseName = "数据结构",
        title = "第一章 绪论",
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
    fun `memory adapter generates cards questions and review outcome`() = runBlocking {
        val repo = FakeZhijingRepository()
        val service = ZhijingService(repo = repo, clock = { now })
        val adapter = MemoryPluginAdapter(serviceProvider = { service })

        val cards = adapter.generateFromNote(note).getOrThrow()

        assertTrue(cards.isNotEmpty())
        assertEquals(cards.size, adapter.cards().size)
        assertTrue(repo.questions.isNotEmpty())

        val target = service.createExamTarget(
            title = "数据结构期末",
            courseName = "数据结构",
            examDate = examDate,
            dailyMinutes = 60,
        ).getOrThrow()

        val questions = adapter.questionsForToday(target.id, today, limit = 20).getOrThrow()
        assertTrue(questions.isNotEmpty())

        val outcome = adapter.submitAnswer(
            questionId = questions.first().id,
            grade = ReviewGrade.GOOD,
            latencyMs = 3_000,
            now = now,
            today = today,
        ).getOrThrow()

        assertTrue(outcome.correct)
        assertTrue(outcome.mastery in 0.0..1.0)
        assertTrue(outcome.nextDueAt > now)
        assertTrue(outcome.feedback.isNotBlank())
        assertNotNull(repo.states[questions.first().cardId])
    }

    @Test
    fun `memory adapter maps evidence snapshot`() = runBlocking {
        val repo = FakeZhijingRepository()
        val service = ZhijingService(repo = repo, clock = { now })
        val adapter = MemoryPluginAdapter(serviceProvider = { service })
        adapter.generateFromNote(note).getOrThrow()
        val target = adapterTarget(service)

        val evidence = adapter.evidence(target.id, today).getOrThrow()

        assertEquals(target.id, evidence.target.id)
        assertEquals(target.id, evidence.coverage.examTargetId)
        assertTrue(evidence.averageMastery in 0.0..1.0)
        assertTrue(evidence.todayTotal >= 0)
    }

    @Test
    fun `plan adapter creates target builds path and mutates plan items`() = runBlocking {
        val repo = FakeZhijingRepository()
        val service = ZhijingService(repo = repo, clock = { now })
        val memory = MemoryPluginAdapter(serviceProvider = { service })
        val plan = PlanPluginAdapter(serviceProvider = { service })
        memory.generateFromNote(note).getOrThrow()

        val target = plan.createTarget(
            title = "数据结构期末",
            courseName = "数据结构",
            examDate = examDate,
            dailyMinutes = 60,
        ).getOrThrow()

        val path = plan.buildPath(target.id, today).getOrThrow()
        assertTrue(path.plans.isNotEmpty())
        assertTrue(path.totalItems > 0)
        assertEquals(target.id, path.target.id)

        val todayPlan = plan.todayPlan(target.id, today).getOrThrow()
        assertTrue(todayPlan.items.isNotEmpty())

        val item = todayPlan.items.first()
        val tomorrow = today.plusDays(1)
        plan.moveItem(item.id, tomorrow).getOrThrow()
        assertEquals(
            1,
            repo.plan.count { it.id == item.id && it.planDate == tomorrow },
        )

        plan.markItem(item.id, PlanItemStatus.DONE).getOrThrow()
        assertTrue(repo.plan.first { it.id == item.id }.status == PlanItemStatus.DONE)
    }

    private suspend fun adapterTarget(service: ZhijingService) = service.createExamTarget(
        title = "数据结构期末",
        courseName = "数据结构",
        examDate = examDate,
        dailyMinutes = 60,
    ).getOrThrow()
}
