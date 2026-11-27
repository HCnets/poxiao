package com.poxiao.app.zhijing.domain.plan

import com.poxiao.app.schedule.AcademicWeekSchedule
import java.time.LocalDate

/**
 * 课表 → 空档数据桥。
 *
 * 只读教务缓存（[AcademicWeekSchedule]），不发起网络请求、不改写缓存。
 * 把 AcademicCourseBlock 的 dayOfWeek/majorIndex 通过 [TermCalendar] 和
 * [PeriodTable] 映射成真实日期与分钟；映射失败时用户可用
 * [CourseSlot.weekly] / [CourseSlot.once] 手输回退。
 */
object ScheduleGapSource {

    /**
     * 把一周课表映射为领域课程片。
     *
     * 教务按周拉取，因此每个课程块只标记为"当前周"发生；
     * 多周缓存请多次调用后用 id 去重合并。
     */
    fun courseSlots(
        schedule: AcademicWeekSchedule,
        calendar: TermCalendar,
    ): List<CourseSlot> {
        val fallbackWeek = schedule.week.index.coerceIn(1, calendar.totalWeeks)
        return schedule.days.flatMap { day ->
            val date = parseDate(day.fullDate)
                ?: calendar.dateOf(fallbackWeek, day.weekDay.coerceIn(1, 7))
            val week = calendar.effectiveWeekOf(date) ?: fallbackWeek
            schedule.courses
                .filter { it.dayOfWeek == day.weekDay }
                .map { block -> CourseSlot.fromCourseBlock(block, week) }
        }.distinctBy { it.id }
    }

    /** 一周课表在真实日期上的占用块。 */
    fun busyBlocks(
        schedule: AcademicWeekSchedule,
        calendar: TermCalendar,
        periodTable: PeriodTable = PeriodTable.fromSchedule(schedule),
    ): List<BusyBlock> {
        val slots = courseSlots(schedule, calendar)
        val dates = schedule.days.mapNotNull { parseDate(it.fullDate) }.ifEmpty {
            val week = schedule.week.index.coerceIn(1, calendar.totalWeeks)
            (1..7).map { calendar.dateOf(week, it) }
        }
        return busyBlocks(slots, dates, calendar, periodTable)
    }

    /** 任意课程片在给定日期集合上的占用块（按日期、开始时间排序）。 */
    fun busyBlocks(
        slots: List<CourseSlot>,
        dates: Iterable<LocalDate>,
        calendar: TermCalendar,
        periodTable: PeriodTable,
    ): List<BusyBlock> = dates.distinct().sorted().flatMap { date ->
        slots.mapNotNull { slot -> slot.toBusyBlock(date, calendar, periodTable) }
    }.sortedWith(compareBy({ it.date }, { it.startMinute }, { it.endMinute }))

    fun busyByDate(
        slots: List<CourseSlot>,
        dates: Iterable<LocalDate>,
        calendar: TermCalendar,
        periodTable: PeriodTable,
    ): Map<LocalDate, List<BusyBlock>> =
        busyBlocks(slots, dates, calendar, periodTable).groupBy { it.date }

    private fun parseDate(text: String): LocalDate? {
        if (text.isBlank()) return null
        return runCatching { LocalDate.parse(text.trim()) }.getOrNull()
    }
}
