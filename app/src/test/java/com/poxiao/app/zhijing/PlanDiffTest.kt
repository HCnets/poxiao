package com.poxiao.app.zhijing

import com.poxiao.app.zhijing.domain.algo.DynamicReplanner
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.plan.PlanDiff
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanSourceType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanDiffTest {

    private val start: LocalDate = LocalDate.of(2026, 3, 9)

    @Test
    fun `diff classifies moved added removed kept and overloaded days`() {
        val before = listOf(
            item("a", start, 8 * 60, 30, reason = "到期复习"),
            item("b", start, 9 * 60, 45, reason = "新学"),
            item("c", start, 10 * 60, 20, reason = "错题"),
        )
        val after = listOf(
            item("a", start.plusDays(1), 8 * 60, 30, reason = "到期复习"),
            item("b", start, 9 * 60, 45, reason = "新学"),
            item("d", start, 11 * 60, 15, reason = "顺延"),
        )

        val diff = PlanDiff.compute(
            before = before,
            after = after,
            capacityByDate = mapOf(start to 60, start.plusDays(1) to 20),
            reason = "按空档重排",
        )

        assertEquals(1, diff.movedItemCount)
        assertEquals(30, diff.movedMinutes)
        val moved = diff.moved.single()
        assertEquals("a", moved.sourceId)
        assertEquals(start, moved.fromDate)
        assertEquals(start.plusDays(1), moved.toDate)
        assertEquals("到期复习", moved.reason)

        assertEquals(1, diff.addedItemCount)
        assertEquals(15, diff.addedMinutes)
        assertEquals(1, diff.removedItemCount)
        assertEquals(20, diff.removedMinutes)
        assertEquals(1, diff.keptItemCount)
        assertEquals(45, diff.keptMinutes)
        assertTrue(diff.hasChanges)
        assertEquals("按空档重排", diff.reason)

        val overloaded = diff.overloadedDays.single()
        assertEquals(start.plusDays(1), overloaded.date)
        assertEquals(30, overloaded.plannedMinutes)
        assertEquals(20, overloaded.capacityMinutes)
        assertEquals(10, overloaded.overflowMinutes)
    }

    @Test
    fun `diff is deterministic under shuffled input`() {
        val before = (0 until 200).map { index ->
            item(
                sourceId = "card-$index",
                date = start.plusDays((index % 7).toLong()),
                startMinute = 8 * 60 + (index % 20) * 10,
                minutes = 10,
                reason = "原因-${index % 4}",
            )
        }
        val after = before.mapIndexed { index, item ->
            if (index % 5 == 0) item.copy(planDate = start.plusDays(6)) else item
        } + (200 until 220).map { index ->
            item("card-$index", start.plusDays((index % 7).toLong()), 20 * 60, 15)
        }
        val capacity = (0..6).associate { start.plusDays(it.toLong()) to 120 }

        val baseline = PlanDiff.compute(before, after, capacity)
        val random = java.util.Random(42L)
        repeat(5) {
            val shuffledBefore = before.shuffled(random)
            val shuffledAfter = after.shuffled(random)
            assertEquals(
                baseline,
                PlanDiff.compute(shuffledBefore, shuffledAfter, capacity),
            )
        }
        assertEquals(200, baseline.movedItemCount + baseline.keptItemCount)
        assertEquals(20, baseline.addedItemCount)
    }

    @Test
    fun `unchanged plan produces empty diff`() {
        val items = (0 until 5).map { index ->
            item("card-$index", start.plusDays(index.toLong()), 9 * 60, 30)
        }

        val diff = PlanDiff.compute(
            before = items,
            after = items.reversed(),
            capacityByDate = (0..4).associate { start.plusDays(it.toLong()) to 60 },
        )

        assertFalse(diff.hasChanges)
        assertTrue(diff.isEmpty)
        assertTrue(diff.moved.isEmpty())
        assertEquals(5, diff.keptItemCount)
        assertEquals(150, diff.keptMinutes)
    }

    @Test
    fun `skipped items do not count as overload`() {
        val after = listOf(
            item("a", start, 8 * 60, 60),
            item("b", start, 9 * 60, 60, status = PlanItemStatus.SKIPPED),
        )

        val diff = PlanDiff.compute(
            before = emptyList(),
            after = after,
            capacityByDate = mapOf(start to 60),
        )

        assertTrue(diff.overloadedDays.isEmpty())
        assertEquals(2, diff.addedItemCount)
        assertEquals(120, diff.addedMinutes)
    }

    @Test
    fun `500 card replan with diff stays under generous jvm bound`() {
        val replanner = DynamicReplanner()
        val dates = (0..6).map { start.plusDays(it.toLong()) }
        val capacities = dates.map { DynamicReplanner.DayCapacity(it, 180) }
        val candidates = (0 until 500).map { index ->
            DynamicReplanner.Candidate(
                targetId = "target-${index % 3}",
                cardId = "card-$index",
                courseName = "课程${index % 5}",
                minutes = 3,
                isNew = index % 2 == 0,
                priority = (500 - index).toDouble(),
                reason = "本次调整",
            )
        }
        val request = DynamicReplanner.Request(
            startDate = start,
            endDate = dates.last(),
            capacities = capacities,
            candidates = candidates,
            examDates = mapOf(
                "target-0" to start.plusDays(10),
                "target-1" to start.plusDays(12),
                "target-2" to start.plusDays(14),
            ),
        )

        // warm-up
        repeat(2) { replanner.replan(request) }

        var bestMs = Double.MAX_VALUE
        var lastDiff: PlanDiff? = null
        repeat(3) {
            val startedAt = System.nanoTime()
            val result = replanner.replan(request)
            val diff = PlanDiff.compute(
                before = emptyList(),
                after = result.items,
                capacityByDate = dates.associateWith { 180 },
                reason = "按空档重排",
                deferredCount = result.deferredIds.size,
            )
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000.0
            bestMs = minOf(bestMs, elapsedMs)
            lastDiff = diff
        }

        assertTrue("best 500-card replan+diff took ${bestMs}ms", bestMs < 3_000.0)
        val diff = requireNotNull(lastDiff)
        assertTrue(diff.addedItemCount > 300)
        assertTrue(diff.hasChanges)
        assertEquals(0, diff.movedItemCount)
    }

    private fun item(
        sourceId: String,
        date: LocalDate,
        startMinute: Int,
        minutes: Int,
        reason: String = "测试",
        status: PlanItemStatus = PlanItemStatus.PENDING,
    ): PlanItemV2 = PlanItemV2.create(
        targetId = "target-1",
        sourceId = sourceId,
        planDate = date,
        startMinute = startMinute,
        minutes = minutes,
        sourceType = PlanSourceType.AUTO,
        originDate = date,
        sortKey = 0L,
        courseName = "高等数学",
        status = status,
        reason = reason,
        priority = 0.5,
    )
}
