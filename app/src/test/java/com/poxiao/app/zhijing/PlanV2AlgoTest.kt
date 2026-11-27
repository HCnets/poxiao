package com.poxiao.app.zhijing

import com.poxiao.app.schedule.AcademicCourseBlock
import com.poxiao.app.schedule.AcademicTerm
import com.poxiao.app.schedule.AcademicTimeSlot
import com.poxiao.app.schedule.AcademicWeek
import com.poxiao.app.schedule.AcademicWeekDay
import com.poxiao.app.schedule.AcademicWeekSchedule
import com.poxiao.app.zhijing.domain.algo.DynamicReplanner
import com.poxiao.app.zhijing.domain.algo.StudyGapCalculator
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.plan.BusyBlock
import com.poxiao.app.zhijing.domain.plan.BusyKind
import com.poxiao.app.zhijing.domain.plan.CourseSlot
import com.poxiao.app.zhijing.domain.plan.DailyWindow
import com.poxiao.app.zhijing.domain.plan.PeriodTable
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanSourceType
import com.poxiao.app.zhijing.domain.plan.ScheduleGapSource
import com.poxiao.app.zhijing.domain.plan.StudyPreferences
import com.poxiao.app.zhijing.domain.plan.TermCalendar
import com.poxiao.app.zhijing.domain.plan.WeekParity
import com.poxiao.app.zhijing.ui.plan.PlanBoardSnapshot
import com.poxiao.app.zhijing.ui.plan.SessionPlanBoardRepository
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanV2AlgoTest {

    private val start: LocalDate = LocalDate.of(2026, 3, 9) // Monday

    // ------------------------------------------------------------------
    // 空档折算：需求给定的 12 组
    // ------------------------------------------------------------------

    @Test
    fun `usable minutes matches twelve fixtures`() {
        val fixtures = listOf(
            0 to 0,
            14 to 14,
            15 to 15,
            45 to 45,
            54 to 45,
            55 to 45,
            60 to 45,
            65 to 55,
            109 to 90,
            110 to 90,
            120 to 100,
            240 to 200,
        )
        for ((input, expected) in fixtures) {
            assertEquals(
                "usableMinutes($input)",
                expected,
                StudyGapCalculator.usableMinutes(input),
            )
        }
    }

    // ------------------------------------------------------------------
    // 空档计算：合并 + 扣除
    // ------------------------------------------------------------------

    @Test
    fun `gaps subtract courses meals and merge overlaps`() {
        val preferences = StudyPreferences(
            wakeMinute = 8 * 60,
            sleepMinute = 22 * 60,
            mealWindows = listOf(DailyWindow(12 * 60, 13 * 60, "午餐")),
            maxDailyStudyMinutes = 1000,
        )
        val calculator = StudyGapCalculator(preferences)
        val busy = listOf(
            BusyBlock(start, 9 * 60, 10 * 60, BusyKind.COURSE, "课程 A"),
            BusyBlock(start, 9 * 60 + 30, 10 * 60 + 30, BusyKind.COURSE, "课程 B"),
            BusyBlock(start, 14 * 60, 15 * 60, BusyKind.FIXED_EVENT, "组会"),
        )
        val gaps = calculator.gaps(start, busy)
        assertEquals(
            listOf(480 to 540, 630 to 720, 780 to 840, 900 to 1320),
            gaps.map { it.startMinute to it.endMinute },
        )
        assertEquals(listOf(45, 80, 45, 350), gaps.map { it.usableMinutes })
        assertEquals(520, calculator.dailyCapacityMinutes(start, busy))
    }

    @Test
    fun `cross midnight busy block is split and deducted on both days`() {
        val preferences = StudyPreferences(
            wakeMinute = 0,
            sleepMinute = 1440,
            mealWindows = emptyList(),
            maxDailyStudyMinutes = 2000,
        )
        val calculator = StudyGapCalculator(preferences)
        val crossMidnight = BusyBlock(start, 23 * 60, 25 * 60, BusyKind.COURSE, "跨夜实验")

        val split = crossMidnight.splitAtMidnight()
        assertEquals(2, split.size)
        assertEquals(start, split[0].date)
        assertEquals(1380, split[0].startMinute)
        assertEquals(1440, split[0].endMinute)
        assertEquals(start.plusDays(1), split[1].date)
        assertEquals(0, split[1].startMinute)
        assertEquals(60, split[1].endMinute)

        val day1 = calculator.gaps(start, listOf(crossMidnight))
        assertEquals(1, day1.size)
        assertEquals(0, day1[0].startMinute)
        assertEquals(1380, day1[0].endMinute)

        val day2 = calculator.gaps(start.plusDays(1), listOf(crossMidnight))
        assertEquals(1, day2.size)
        assertEquals(60, day2[0].startMinute)
        assertEquals(1440, day2[0].endMinute)
    }

    // ------------------------------------------------------------------
    // 学期日历 / 单双周 / 节假日
    // ------------------------------------------------------------------

    @Test
    fun `term calendar handles weeks parity holidays and makeup days`() {
        val holiday = LocalDate.of(2026, 3, 11)
        val makeupSaturday = LocalDate.of(2026, 3, 14)
        val calendar = TermCalendar(
            firstDayOfTerm = start,
            totalWeeks = 16,
            holidays = setOf(holiday),
            makeupDays = mapOf(makeupSaturday to 1),
        )

        assertEquals(1, calendar.weekOf(start))
        assertEquals(2, calendar.weekOf(start.plusDays(7)))
        assertEquals(holiday, calendar.dateOf(1, 3))
        assertEquals(WeekParity.ODD, calendar.parityOf(1))
        assertEquals(WeekParity.EVEN, calendar.parityOf(2))
        assertFalse(calendar.isTeachingDay(holiday))
        assertTrue(calendar.isTeachingDay(makeupSaturday))
        assertEquals(1, calendar.effectiveWeekOf(makeupSaturday))

        val oddWeekCourse = CourseSlot.weekly(
            id = "c1",
            courseName = "数据结构",
            dayOfWeek = 1,
            startPeriod = 1,
            endPeriod = 2,
            startWeek = 1,
            endWeek = 4,
            parity = WeekParity.ODD,
        )
        assertTrue(oddWeekCourse.occursOn(start, calendar))
        assertFalse(oddWeekCourse.occursOn(start.plusDays(7), calendar))

        val holidayCourse = CourseSlot.weekly(
            id = "c2",
            courseName = "高等数学",
            dayOfWeek = 3,
            startPeriod = 1,
            endPeriod = 1,
            startWeek = 1,
            endWeek = 4,
        )
        assertFalse(holidayCourse.occursOn(holiday, calendar))
        assertTrue(holidayCourse.occursOn(start.plusDays(9), calendar)) // 第 2 周周三

        val once = CourseSlot.once(
            id = "c3",
            courseName = "补课",
            date = makeupSaturday,
            startPeriod = 3,
            endPeriod = 4,
        )
        assertTrue(once.occursOn(makeupSaturday, calendar))
        assertFalse(once.occursOn(start, calendar))
    }

    // ------------------------------------------------------------------
    // 课表桥
    // ------------------------------------------------------------------

    @Test
    fun `schedule bridge maps academic blocks to dates and minutes`() {
        val schedule = AcademicWeekSchedule(
            term = AcademicTerm("2025-2026", "2", "2026 春季", true),
            week = AcademicWeek(1, "第 1 周"),
            days = listOf(AcademicWeekDay(1, "周一", "03-09", "2026-03-09")),
            timeSlots = listOf(AcademicTimeSlot(1, "第 1-2 节", "08:30 - 10:15", 1, 2)),
            courses = listOf(
                AcademicCourseBlock("数据结构", "A101", "张老师", 1, 1, 0xFF4E8B68),
            ),
        )
        val calendar = TermCalendar(start, 16)
        val slots = ScheduleGapSource.courseSlots(schedule, calendar)
        assertEquals(1, slots.size)
        assertEquals("数据结构", slots.single().courseName)

        val periodTable = PeriodTable.fromSchedule(schedule)
        assertEquals(510, periodTable.range(1, 1)!!.startMinute)
        assertEquals(615, periodTable.range(1, 1)!!.endMinute)

        val busy = ScheduleGapSource.busyBlocks(slots, listOf(start), calendar, periodTable)
        assertEquals(1, busy.size)
        assertEquals(510, busy.single().startMinute)
        assertEquals(615, busy.single().endMinute)
        assertEquals(start, busy.single().date)

        val manual = CourseSlot.weekly(
            id = "manual-1",
            courseName = "手输课",
            dayOfWeek = 2,
            startPeriod = 3,
            endPeriod = 4,
        )
        assertEquals(3, manual.startPeriod)
        assertEquals(4, manual.endPeriod)

        val atTime = CourseSlot.atTime(
            id = "manual-2",
            courseName = "手输时间课",
            dayOfWeek = 2,
            startMinute = 600,
            endMinute = 690,
        )
        val atTimeBusy = atTime.toBusyBlock(start.plusDays(1), calendar, PeriodTable.Default)
        assertEquals(600, atTimeBusy!!.startMinute)
        assertEquals(690, atTimeBusy.endMinute)
    }

    // ------------------------------------------------------------------
    // 重排：due / learning 互斥
    // ------------------------------------------------------------------

    @Test
    fun `due and learning are mutually exclusive for the same card`() {
        val planner = DynamicReplanner()
        val candidates = listOf(
            DynamicReplanner.Candidate(
                targetId = "t1",
                cardId = "c1",
                courseName = "数据结构",
                minutes = 20,
                isDue = true,
                isNew = true,
                priority = 1.0,
                kind = PlanItemKind.REVIEW,
                reason = "due",
            ),
            DynamicReplanner.Candidate(
                targetId = "t1",
                cardId = "c1",
                courseName = "数据结构",
                minutes = 20,
                isDue = false,
                isNew = true,
                priority = 99.0,
                kind = PlanItemKind.PRACTICE,
                reason = "learning",
            ),
        )
        val request = DynamicReplanner.Request(
            startDate = start,
            endDate = start,
            capacities = listOf(DynamicReplanner.DayCapacity(start, 120)),
            candidates = candidates,
            examDates = mapOf("t1" to start.plusDays(5)),
        )
        val result = planner.replan(request)
        assertEquals(1, result.items.size)
        assertEquals(PlanItemKind.REVIEW, result.items.single().kind)
        assertEquals("due", result.items.single().reason)
    }

    // ------------------------------------------------------------------
    // replaceAutoPlan：只删 AUTO + 未锁定 + 未完成
    // ------------------------------------------------------------------

    @Test
    fun `replace auto plan keeps manual locked done and removes only auto pending`() {
        val planner = DynamicReplanner()

        fun item(
            source: String,
            locked: Boolean = false,
            sourceType: PlanSourceType = PlanSourceType.AUTO,
            status: PlanItemStatus = PlanItemStatus.PENDING,
        ): PlanItemV2 = PlanItemV2.create(
            targetId = "t",
            sourceId = source,
            planDate = start,
            startMinute = 480,
            minutes = 20,
            locked = locked,
            sourceType = sourceType,
            status = status,
        )

        val manual = item("m", sourceType = PlanSourceType.MANUAL)
        val locked = item("l", locked = true)
        val done = item("d", status = PlanItemStatus.DONE)
        val auto = item("a")
        val duplicateManual = item("m")
        val fresh = item("n")

        val replacement = planner.replaceAutoPlan(
            existing = listOf(manual, locked, done, auto),
            generated = listOf(duplicateManual, fresh),
        )

        assertEquals(listOf(auto.id), replacement.removedIds)
        assertEquals(
            setOf(manual.id, locked.id, done.id, fresh.id),
            replacement.items.map { it.id }.toSet(),
        )
        assertEquals(4, replacement.items.size)
    }

    // ------------------------------------------------------------------
    // 多考试：按 targetId 隔离，最近考试优先
    // ------------------------------------------------------------------

    @Test
    fun `multi exam replan isolates targets and prioritizes nearest exam`() {
        val planner = DynamicReplanner(maxCourseShare = 1.0)
        val dates = (0..4).map { start.plusDays(it.toLong()) }
        val capacities = dates.map { DynamicReplanner.DayCapacity(it, 60) }
        val candidates = listOf(
            DynamicReplanner.Candidate(
                targetId = "target-a",
                cardId = "a1",
                courseName = "数据结构",
                minutes = 60,
                priority = 1.0,
            ),
            DynamicReplanner.Candidate(
                targetId = "target-b",
                cardId = "b1",
                courseName = "操作系统",
                minutes = 60,
                priority = 100.0,
            ),
        )
        val request = DynamicReplanner.Request(
            startDate = start,
            endDate = dates.last(),
            capacities = capacities,
            candidates = candidates,
            examDates = mapOf(
                "target-a" to start.plusDays(3),
                "target-b" to start.plusDays(6),
            ),
        )
        val result = planner.replan(request)

        assertEquals(2, result.items.size)
        val a = result.items.first { it.targetId == "target-a" }
        val b = result.items.first { it.targetId == "target-b" }
        assertEquals(start, a.planDate)
        assertEquals(start.plusDays(1), b.planDate)
        assertTrue(a.planDate.isBefore(start.plusDays(3)))
        assertTrue(b.planDate.isBefore(start.plusDays(6)))
        assertTrue(a.id.contains("target-a"))
        assertTrue(b.id.contains("target-b"))
    }

    // ------------------------------------------------------------------
    // 配额：课程 50% / 新卡 40%，有界修复 + 兜底裁剪
    // ------------------------------------------------------------------

    @Test
    fun `course and new card quotas hold after bounded repair`() {
        val planner = DynamicReplanner()
        val dates = (0..2).map { start.plusDays(it.toLong()) }
        val candidates = (0 until 8).map { index ->
            DynamicReplanner.Candidate(
                targetId = "t1",
                cardId = "c$index",
                courseName = "数据结构",
                minutes = 10,
                isNew = true,
                priority = 1.0,
            )
        }
        val request = DynamicReplanner.Request(
            startDate = start,
            endDate = dates.last(),
            capacities = dates.map { DynamicReplanner.DayCapacity(it, 100) },
            candidates = candidates,
            examDates = mapOf("t1" to start.plusDays(6)),
        )
        val result = planner.replan(request)

        assertEquals(8, result.items.size)
        assertTrue(result.repairRounds in 0..3)
        val byDate = result.items.groupBy { it.planDate }
        for (date in dates) {
            val dayItems = byDate[date].orEmpty()
            val total = dayItems.sumOf { it.minutes }
            val course = dayItems.filter { it.courseName == "数据结构" }.sumOf { it.minutes }
            assertTrue("day $date total=$total", total <= 100)
            assertTrue("day $date course=$course", course <= 50)
        }
        val day1New = byDate[start].orEmpty().sumOf { it.minutes }
        assertEquals(40, day1New)
        assertEquals(4, result.movedItemIds.size)
    }

    // ------------------------------------------------------------------
    // 确定性
    // ------------------------------------------------------------------

    @Test
    fun `replan is deterministic for same and shuffled input`() {
        val planner = DynamicReplanner()
        val dates = (0..6).map { start.plusDays(it.toLong()) }
        val capacities = dates.map { DynamicReplanner.DayCapacity(it, 120) }
        val candidates = (0 until 30).map { index ->
            DynamicReplanner.Candidate(
                targetId = "t${index % 3}",
                cardId = "card-$index",
                courseName = "课程${index % 4}",
                minutes = 10,
                isDue = index % 11 == 0,
                isNew = index % 2 == 0,
                priority = ((index * 7) % 13).toDouble(),
                kind = if (index % 5 == 0) PlanItemKind.PRACTICE else PlanItemKind.REVIEW,
            )
        }
        val examDates = mapOf(
            "t0" to start.plusDays(10),
            "t1" to start.plusDays(12),
            "t2" to start.plusDays(14),
        )
        fun request(items: List<DynamicReplanner.Candidate>) = DynamicReplanner.Request(
            startDate = start,
            endDate = dates.last(),
            capacities = capacities,
            candidates = items,
            examDates = examDates,
        )

        val first = planner.replan(request(candidates))
        val second = planner.replan(request(candidates))
        val shuffled = planner.replan(request(candidates.reversed()))

        assertEquals(first.items, second.items)
        assertEquals(first.items, shuffled.items)
        assertEquals(first.overloadedDays, shuffled.overloadedDays)
        assertTrue(first.items.isNotEmpty())
    }

    @Test
    fun `snapshot plan keeps one stable row per card per day`() {
        val day1 = start
        val day2 = start.plusDays(1)
        fun item(date: LocalDate) = PlanItem(
            id = "plan-$date-card-1",
            planDate = date,
            cardId = "card-1",
            questionId = null,
            kind = PlanItemKind.REVIEW,
            minutes = 12,
            priority = 1.0,
            reason = "到期复习",
            status = PlanItemStatus.PENDING,
        )
        val snapshot = PlanBoardSnapshot(
            today = day1,
            targetId = "target-1",
            targetTitle = "数据结构期末",
            courseName = "数据结构",
            examDate = start.plusDays(7),
            dailyMinutes = 60,
            plan = listOf(
                DailyPlan(date = day1, items = listOf(item(day1)), totalMinutes = 12, overloaded = false),
                DailyPlan(date = day2, items = listOf(item(day2)), totalMinutes = 12, overloaded = false),
            ),
            titles = mapOf("card-1" to "线性表"),
        )

        val items = SessionPlanBoardRepository.itemsFromSnapshot(
            snapshot = snapshot,
            dates = listOf(day1, day2),
            nowMinute = 9 * 60,
        )

        assertEquals(2, items.size)
        assertNotEquals(items[0].id, items[1].id)
        assertEquals(9 * 60, items[0].startMinute)
        assertEquals(day1, items[0].planDate)
        assertEquals(day2, items[1].planDate)
    }

    // ------------------------------------------------------------------
    // 性能：500 卡 × 7 天 < 100ms（纯算法）
    // ------------------------------------------------------------------

    @Test
    fun `500 cards over 7 days replans under 100 milliseconds`() {
        val planner = DynamicReplanner()
        val dates = (0..6).map { start.plusDays(it.toLong()) }
        val capacities = dates.map { DynamicReplanner.DayCapacity(it, 180) }
        val candidates = (0 until 500).map { index ->
            DynamicReplanner.Candidate(
                targetId = "t1",
                cardId = "card-$index",
                courseName = "课程${index % 5}",
                minutes = 3,
                isNew = index % 2 == 0,
                priority = (500 - index).toDouble(),
            )
        }
        val request = DynamicReplanner.Request(
            startDate = start,
            endDate = dates.last(),
            capacities = capacities,
            candidates = candidates,
            examDates = mapOf("t1" to start.plusDays(10)),
        )

        repeat(2) { planner.replan(request) } // warm-up
        var bestMs = Double.MAX_VALUE
        var itemCount = 0
        repeat(3) {
            val startedAt = System.nanoTime()
            val result = planner.replan(request)
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000.0
            bestMs = minOf(bestMs, elapsedMs)
            itemCount = result.items.size
        }
        assertTrue("best replan took ${bestMs}ms", bestMs < 100.0)
        assertTrue("expected a meaningful plan, got $itemCount items", itemCount > 300)
    }
}
