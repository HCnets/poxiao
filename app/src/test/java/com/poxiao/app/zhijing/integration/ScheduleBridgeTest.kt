package com.poxiao.app.zhijing.integration

import com.poxiao.app.schedule.AcademicUiState
import com.poxiao.app.schedule.AcademicCourseBlock
import com.poxiao.app.schedule.AcademicTerm
import com.poxiao.app.schedule.AcademicTimeSlot
import com.poxiao.app.schedule.AcademicWeek
import com.poxiao.app.schedule.AcademicWeekDay
import com.poxiao.app.schedule.AcademicWeekSchedule
import com.poxiao.app.zhijing.domain.plan.BusyKind
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleBridgeTest {

    private val term = AcademicTerm("2025-2026", "2", "2026 春季", true)
    private val week = AcademicWeek(3, "第 3 周")

    @Test
    fun `empty cache returns empty data plus manual fallback`() {
        val result = ScheduleBridge.fromSchedules(emptyList())

        assertTrue(result is ScheduleBridgeResult.ManualFallbackNeeded)
        assertTrue(result.slots.isEmpty())
        assertTrue(result.busyBlocks.isEmpty())
        val fallback = result as ScheduleBridgeResult.ManualFallbackNeeded
        assertEquals(ScheduleBridge.NO_CACHE_REASON, fallback.reason)
    }

    @Test
    fun `null or empty cached state asks for manual input`() {
        val nullState = ScheduleBridge.fromCachedState(null)
        val emptyState = ScheduleBridge.fromCachedState(AcademicUiState())

        assertTrue(nullState is ScheduleBridgeResult.ManualFallbackNeeded)
        assertTrue(emptyState is ScheduleBridgeResult.ManualFallbackNeeded)
        assertEquals(
            ScheduleBridge.NO_CACHE_REASON,
            (nullState as ScheduleBridgeResult.ManualFallbackNeeded).reason,
        )
        assertEquals(
            ScheduleBridge.NO_CACHE_REASON,
            (emptyState as ScheduleBridgeResult.ManualFallbackNeeded).reason,
        )
    }

    @Test
    fun `synced week maps to course slot and busy block`() {
        val result = ScheduleBridge.fromSchedules(listOf(schedule()))

        assertTrue(result is ScheduleBridgeResult.Loaded)
        val loaded = result as ScheduleBridgeResult.Loaded
        val slot = loaded.slots.single()
        assertEquals("机器学习", slot.courseName)
        assertEquals(1, slot.dayOfWeek)
        assertEquals(3, slot.startPeriod)
        assertEquals(setOf(3), slot.weeks)
        assertEquals(LocalDate.of(2026, 2, 23), loaded.calendar.firstDayOfTerm)

        val busy = loaded.busyBlocksOn(LocalDate.of(2026, 3, 9)).single()
        assertEquals(14 * 60, busy.startMinute)
        assertEquals(15 * 60 + 45, busy.endMinute)
        assertEquals(BusyKind.COURSE, busy.kind)
        assertEquals("机器学习", busy.label)
    }

    @Test
    fun `week schedule without dates cannot be mapped`() {
        val noDates = schedule().copy(days = emptyList())

        val result = ScheduleBridge.fromSchedules(listOf(noDates))

        assertTrue(result is ScheduleBridgeResult.ManualFallbackNeeded)
        assertEquals(
            ScheduleBridge.MISSING_DATE_REASON,
            (result as ScheduleBridgeResult.ManualFallbackNeeded).reason,
        )
        assertTrue(result.slots.isEmpty())
        assertTrue(result.busyBlocks.isEmpty())
    }

    private fun schedule(): AcademicWeekSchedule = AcademicWeekSchedule(
        term = term,
        week = week,
        days = listOf(AcademicWeekDay(1, "周一", "03-09", "2026-03-09")),
        timeSlots = listOf(
            AcademicTimeSlot(1, "第 1-2 节", "08:30 - 10:15", 1, 2),
            AcademicTimeSlot(3, "第 5-6 节", "14:00 - 15:45", 5, 6),
        ),
        courses = listOf(
            AcademicCourseBlock("机器学习", "A309", "陈老师", 1, 3, 0xFF7FAF74),
        ),
    )
}
