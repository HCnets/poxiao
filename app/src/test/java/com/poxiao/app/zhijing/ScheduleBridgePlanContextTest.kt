package com.poxiao.app.zhijing

import com.poxiao.app.schedule.AcademicRepository
import com.poxiao.app.schedule.AcademicUiState
import com.poxiao.app.schedule.AcademicCourseBlock
import com.poxiao.app.schedule.AcademicTerm
import com.poxiao.app.schedule.AcademicTimeSlot
import com.poxiao.app.schedule.AcademicWeek
import com.poxiao.app.schedule.AcademicWeekDay
import com.poxiao.app.schedule.AcademicWeekSchedule
import com.poxiao.app.zhijing.domain.algo.StudyGapCalculator
import com.poxiao.app.zhijing.domain.plan.DailyWindow
import com.poxiao.app.zhijing.domain.plan.PeriodTable
import com.poxiao.app.zhijing.domain.plan.StudyPreferences
import com.poxiao.app.zhijing.domain.plan.TermCalendar
import com.poxiao.app.zhijing.integration.PlanScheduleContext
import com.poxiao.app.zhijing.integration.ScheduleBridge
import com.poxiao.app.zhijing.integration.ScheduleBridgeResult
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleBridgePlanContextTest {

    private val anchor: LocalDate = LocalDate.of(2026, 3, 9)
    private val fallbackCalendar: TermCalendar = TermCalendar(anchor, 16)

    @Test
    fun `cached schedule produces courses busy blocks and gap capacity`() {
        val state = AcademicUiState(
            weekSchedule = schedule(),
            weeks = (1..16).map { AcademicWeek(it, "第 $it 周") },
            currentWeek = AcademicWeek(3, "第 3 周"),
        )
        val result = ScheduleBridge.fromCachedState(state)
        assertTrue(result is ScheduleBridgeResult.Loaded)

        val context = ScheduleBridge.planContext(
            result = result,
            dates = listOf(anchor, anchor.plusDays(1)),
            fallbackCalendar = fallbackCalendar,
            fallbackPeriodTable = PeriodTable.Default,
        )

        assertFalse(context.usingManualFallback)
        assertTrue(context.fallbackReason == null)
        assertEquals(1, context.courses.size)
        assertEquals("机器学习", context.courses.single().courseName)
        assertEquals(1, context.busyBlocksOn(anchor).size)
        assertTrue(context.busyBlocksOn(anchor.plusDays(1)).isEmpty())
        assertEquals(14 * 60, context.busyBlocksOn(anchor).single().startMinute)
        assertEquals(15 * 60 + 45, context.busyBlocksOn(anchor).single().endMinute)

        val preferences = StudyPreferences()
        val calculator = StudyGapCalculator(preferences)
        val expectedWithCourse = calculator.dailyCapacityMinutes(
            anchor,
            context.busyBlocksOn(anchor),
        )
        val expectedWithoutCourse = calculator.dailyCapacityMinutes(anchor.plusDays(1), emptyList())
        assertEquals(expectedWithCourse, context.capacityByDate(preferences)[anchor])
        assertEquals(
            expectedWithoutCourse,
            context.capacityByDate(preferences)[anchor.plusDays(1)],
        )
        assertTrue(expectedWithCourse < expectedWithoutCourse)
    }

    @Test
    fun `manual fallback returns empty schedule and uses manual preferences`() {
        val result = ScheduleBridge.fromCachedState(null)
        assertTrue(result is ScheduleBridgeResult.ManualFallbackNeeded)

        val context = ScheduleBridge.planContext(
            result = result,
            dates = listOf(anchor),
            fallbackCalendar = fallbackCalendar,
            fallbackPeriodTable = PeriodTable.Default,
        )

        assertTrue(context.usingManualFallback)
        assertEquals(ScheduleBridge.NO_CACHE_REASON, context.fallbackReason)
        assertTrue(context.courses.isEmpty())
        assertTrue(context.busyBlocksOn(anchor).isEmpty())

        val custom = StudyPreferences(
            wakeMinute = 9 * 60,
            sleepMinute = 22 * 60,
            mealWindows = listOf(DailyWindow(12 * 60, 13 * 60, "午餐")),
            fixedDailyWindows = listOf(DailyWindow(18 * 60, 19 * 60, "运动")),
        )
        val capacity = context.capacityByDate(custom).getValue(anchor)
        val expected = StudyGapCalculator(custom).dailyCapacityMinutes(anchor, emptyList())
        assertEquals(expected, capacity)
        assertTrue(capacity > 0)
    }

    @Test
    fun `repository state flow feeds the same plan context without network`() {
        val state = AcademicUiState(
            weekSchedule = schedule(),
            weeks = (1..16).map { AcademicWeek(it, "第 $it 周") },
            connectionState = com.poxiao.app.schedule.ConnectionState.Cached,
        )
        val repository = FakeAcademicRepository(state)

        val context = ScheduleBridge.planContextFromRepository(
            repository = repository,
            dates = listOf(anchor),
            fallbackCalendar = fallbackCalendar,
        )

        assertFalse(context.usingManualFallback)
        assertEquals(1, context.busyBlocksOn(anchor).size)
        assertEquals("机器学习", context.courses.single().courseName)
        // 读取缓存状态不应触发任何仓储副作用。
        assertEquals(0, repository.loginCalls + repository.refreshCalls)
    }

    @Test
    fun `plan context ignores busy blocks outside requested dates`() {
        val state = AcademicUiState(
            weekSchedule = schedule(),
            weeks = (1..16).map { AcademicWeek(it, "第 $it 周") },
        )
        val loaded = ScheduleBridge.fromCachedState(state) as ScheduleBridgeResult.Loaded

        val context: PlanScheduleContext = ScheduleBridge.planContext(
            result = loaded,
            dates = listOf(anchor.plusDays(3)),
            fallbackCalendar = fallbackCalendar,
        )

        assertTrue(context.busyBlocksOn(anchor.plusDays(3)).isEmpty())
        assertNotNull(context.calendar)
        assertEquals(1, context.periodTable.all.size)
    }

    private fun schedule(): AcademicWeekSchedule = AcademicWeekSchedule(
        term = AcademicTerm("2025-2026", "2", "2026 春季", true),
        week = AcademicWeek(3, "第 3 周"),
        days = listOf(AcademicWeekDay(1, "周一", "03-09", "2026-03-09")),
        timeSlots = listOf(AcademicTimeSlot(3, "第 5-6 节", "14:00 - 15:45", 5, 6)),
        courses = listOf(
            AcademicCourseBlock("机器学习", "A309", "陈老师", 1, 3, 0xFF7FAF74),
        ),
    )
}

/** 只暴露缓存状态流；任何会触发网络/写缓存的方法都只计数。 */
private class FakeAcademicRepository(initial: AcademicUiState) : AcademicRepository {
    private val state = MutableStateFlow(initial)
    var loginCalls: Int = 0
    var refreshCalls: Int = 0

    override fun observeUiState(): StateFlow<AcademicUiState> = state

    override suspend fun login(studentId: String, password: String) {
        loginCalls++
    }

    override suspend fun refresh() {
        refreshCalls++
    }

    override suspend fun selectTerm(term: AcademicTerm) = Unit

    override suspend fun selectWeek(week: AcademicWeek) = Unit

    override suspend fun selectDate(date: String) = Unit

    override fun logout() = Unit

    override suspend fun syncToCloud() = Unit

    override suspend fun importFromCloud() = Unit
}
