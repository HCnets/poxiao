package com.poxiao.app.zhijing.domain.plan

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** 单双周。手输课表时用来表达"1-16 周单周上课"这类规则。 */
enum class WeekParity {
    ALL,
    ODD,
    EVEN;

    fun matches(week: Int): Boolean = when (this) {
        ALL -> true
        ODD -> week % 2 == 1
        EVEN -> week % 2 == 0
    }
}

/**
 * 学期日历：把"第 n 周星期 k"换算成真实日期。
 *
 * 教务网关只返回周次矩阵（[com.poxiao.app.schedule.AcademicWeekSchedule]），
 * [com.poxiao.app.schedule.AcademicCourseBlock] 里并没有开学日、单双周、起止周，
 * 因此 D3 用本类在领域层做纯日期换算，不重写教务、不写缓存。
 *
 * @param firstDayOfTerm 第 1 周周一（开学日）
 * @param totalWeeks 学期总周数
 * @param holidays 法定节假日（当天不上课）
 * @param makeupDays 调休补课日 -> 补第几周的课
 */
data class TermCalendar(
    val firstDayOfTerm: LocalDate,
    val totalWeeks: Int,
    val holidays: Set<LocalDate> = emptySet(),
    val makeupDays: Map<LocalDate, Int> = emptyMap(),
) {
    init {
        require(totalWeeks in 1..60) { "totalWeeks must be 1..60" }
        require(makeupDays.values.all { it in 1..totalWeeks }) {
            "makeupDays values must be 1..$totalWeeks"
        }
    }

    /** 第 1 周周一；允许开学日不是周一时按所在周对齐。 */
    private val weekAnchor: LocalDate =
        firstDayOfTerm.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** 学期最后一天（第 totalWeeks 周周日）。 */
    val lastDay: LocalDate
        get() = weekAnchor.plusDays(totalWeeks.toLong() * 7L - 1L)

    /** 返回 1-based 周次；不在学期内返回 null。 */
    fun weekOf(date: LocalDate): Int? {
        if (date.isBefore(firstDayOfTerm) || date.isAfter(lastDay)) return null
        val days = date.toEpochDay() - weekAnchor.toEpochDay()
        return (days / 7L).toInt() + 1
    }

    /** 调休日按补课周计算；普通日期等同 [weekOf]。 */
    fun effectiveWeekOf(date: LocalDate): Int? = makeupDays[date] ?: weekOf(date)

    fun isInTerm(date: LocalDate): Boolean = weekOf(date) != null

    fun isHoliday(date: LocalDate): Boolean = date in holidays

    /** 是否是教学日：在学期内（或被调休补课）且不是节假日。 */
    fun isTeachingDay(date: LocalDate): Boolean {
        val week = effectiveWeekOf(date) ?: return false
        if (week !in 1..totalWeeks) return false
        val inTermRange = !date.isBefore(firstDayOfTerm) && !date.isAfter(lastDay)
        val makeup = date in makeupDays
        if (!inTermRange && !makeup) return false
        if (date in holidays && !makeup) return false
        return true
    }

    fun weekStart(week: Int): LocalDate {
        require(week in 1..totalWeeks) { "week out of range: $week" }
        return weekAnchor.plusWeeks((week - 1).toLong())
    }

    fun weekEnd(week: Int): LocalDate = weekStart(week).plusDays(6)

    /** 第 week 周的星期 dayOfWeek（ISO：周一=1，周日=7）。 */
    fun dateOf(week: Int, dayOfWeek: Int): LocalDate {
        require(dayOfWeek in 1..7) { "dayOfWeek must be 1..7" }
        return weekStart(week).plusDays((dayOfWeek - 1).toLong())
    }

    fun parityOf(week: Int): WeekParity = if (week % 2 == 1) WeekParity.ODD else WeekParity.EVEN

    fun dates(): List<LocalDate> {
        val result = mutableListOf<LocalDate>()
        var cursor = firstDayOfTerm
        while (!cursor.isAfter(lastDay)) {
            result += cursor
            cursor = cursor.plusDays(1)
        }
        return result
    }
}
