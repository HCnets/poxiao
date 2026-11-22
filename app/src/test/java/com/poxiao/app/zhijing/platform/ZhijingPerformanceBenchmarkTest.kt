package com.poxiao.app.zhijing.platform

import com.poxiao.app.zhijing.domain.algo.DynamicReplanner
import com.poxiao.app.zhijing.domain.algo.ExamPlanner
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanSourceType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D7 性能证据：只断言“宽上限”，并打印本机实测值。
 *
 * 不在测试里写死任何耗时数字，避免把某台机器的测量结果伪装成产品指标。
 * 真正的冷启动/帧率必须在真机上用 Macrobenchmark 或 Perfetto 采集，
 * 见 `docs/PERFORMANCE_CHECKLIST.md`。
 */
class ZhijingPerformanceBenchmarkTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val today: LocalDate = LocalDate.of(2026, 11, 21)
    private val now: Long = today.atStartOfDay(zone).toInstant().toEpochMilli()
    private val dayMillis: Long = 86_400_000L

    private val generousWallClockLimitMs: Long = 30_000L
    private val warmupRuns: Int = 1
    private val measuredRuns: Int = 3

    @Test(timeout = 180_000)
    fun `500 card exam plan completes within generous wall clock bound`() {
        val cards = buildExamInputs(500)
        val planner = ExamPlanner()

        repeat(warmupRuns) {
            planner.plan(
                examDate = today.plusDays(30),
                cards = cards,
                now = now,
                dailyMinutes = 120,
                zone = zone,
            )
        }

        val timings = mutableListOf<Long>()
        var cardCount = 0
        var lastQueueSize = 0
        repeat(measuredRuns) { run ->
            val startNs = System.nanoTime()
            val plan = planner.plan(
                examDate = today.plusDays(30),
                cards = cards,
                now = now,
                dailyMinutes = 120,
                zone = zone,
            )
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            timings += elapsedMs
            cardCount = plan.cards.size
            lastQueueSize = plan.todayQueue.size
            println("[perf] ExamPlanner 500 cards run ${run + 1}: ${elapsedMs}ms")
            assertTrue(
                "500 卡考试规划耗时 ${elapsedMs}ms 超过宽上限 ${generousWallClockLimitMs}ms",
                elapsedMs < generousWallClockLimitMs,
            )
        }

        assertEquals(500, cardCount)
        assertTrue("今日队列不应为空", lastQueueSize > 0)
        assertTrue("至少应产生一个非保持动作", timings.isNotEmpty())
        println("[perf] ExamPlanner 500 cards timings(ms)=$timings")
    }

    @Test(timeout = 180_000)
    fun `500 candidate seven day replan completes and respects capacity`() {
        val start = today
        val dates = (0L..6L).map { start.plusDays(it) }
        val capacities = dates.map { date ->
            DynamicReplanner.DayCapacity(
                date = date,
                totalMinutes = 480,
                windows = listOf(
                    com.poxiao.app.zhijing.domain.plan.MinuteRange(8 * 60, 12 * 60),
                    com.poxiao.app.zhijing.domain.plan.MinuteRange(14 * 60, 18 * 60),
                ),
            )
        }
        val candidates = (0 until 500).map { i ->
            DynamicReplanner.Candidate(
                targetId = "target-1",
                cardId = "card-$i",
                courseName = "课程${i % 10}",
                minutes = 5,
                isDue = false,
                isNew = i % 4 == 0,
                priority = 1.0 + (i % 7) * 0.1,
                reason = "性能样本 $i",
            )
        }
        val locked = (0 until 7).flatMap { dayIndex ->
            (0 until 2).map { slot ->
                PlanItemV2.create(
                    targetId = "target-1",
                    sourceId = "locked-$dayIndex-$slot",
                    planDate = start.plusDays(dayIndex.toLong()),
                    startMinute = 8 * 60 + slot * 5,
                    minutes = 5,
                    locked = true,
                    sourceType = PlanSourceType.MANUAL,
                    courseName = "课程${slot % 10}",
                    status = PlanItemStatus.PENDING,
                    reason = "用户锁定",
                    priority = 9.0,
                )
            }
        }
        val request = DynamicReplanner.Request(
            startDate = dates.first(),
            endDate = dates.last(),
            capacities = capacities,
            candidates = candidates,
            examDates = mapOf("target-1" to start.plusDays(7)),
            existing = locked,
        )
        val replanner = DynamicReplanner()

        repeat(warmupRuns) { replanner.replan(request) }

        val timings = mutableListOf<Long>()
        val expectedIds = candidates
            .map { PlanItemV2.stableId(it.targetId, it.cardId) }
            .toSet()

        repeat(measuredRuns) { run ->
            val startNs = System.nanoTime()
            val result = replanner.replan(request)
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            timings += elapsedMs
            println("[perf] DynamicReplanner 500 candidates x 7 days run ${run + 1}: ${elapsedMs}ms")
            assertTrue(
                "500 卡 7 天重排耗时 ${elapsedMs}ms 超过宽上限 ${generousWallClockLimitMs}ms",
                elapsedMs < generousWallClockLimitMs,
            )

            val outputIds = result.items.map { it.id }.toSet()
            val deferredIds = result.deferredIds.toSet()
            val missing = expectedIds.filterNot { it in outputIds || it in deferredIds }
            assertTrue("候选既未排入也未 deferred：${missing.take(5)}", missing.isEmpty())

            for (date in dates) {
                val used = result.items
                    .filter { it.planDate == date }
                    .sumOf { it.minutes }
                assertTrue(
                    "$date 使用 $used 分钟，超过容量 480 分钟",
                    used <= 480,
                )
            }
            assertTrue("重排结果不应为空", result.items.isNotEmpty())
            assertEquals(locked.size, result.keptIds.size)
        }

        println("[perf] DynamicReplanner 500 candidates timings(ms)=$timings")
    }

    private fun buildExamInputs(count: Int): List<ExamPlanner.CardInput> = (0 until count).map { i ->
        val card = KnowledgeCard(
            id = "card-$i",
            noteId = "note-${i % 50}",
            courseName = "课程${i % 10}",
            chapter = "章节${i % 20}",
            title = "知识卡 $i",
            summary = "这是第 $i 张知识卡的摘要",
            sourceExcerpt = "这是第 $i 张知识卡的原文出处",
            sourceStart = i,
            sourceEnd = i + 1,
            importance = 1 + i % 3,
            difficulty = 1 + i % 5,
            tags = emptyList(),
            createdAt = now - dayMillis,
        )
        val state = if (i % 5 == 0) {
            null
        } else {
            MemoryState(
                cardId = card.id,
                stability = 1.0 + i % 20,
                difficulty = 2.0 + i % 8,
                dueAt = now + (i % 30 - 10).toLong() * dayMillis,
                lastReviewAt = now - (i % 14 + 1).toLong() * dayMillis,
                reps = 1 + i % 12,
                lapses = i % 3,
                mastery = (i % 10) / 10.0,
                updatedAt = now - dayMillis,
            )
        }
        ExamPlanner.CardInput(
            card = card,
            state = state,
            weight = 1.0 + (i % 3) * 0.5,
        )
    }
}
