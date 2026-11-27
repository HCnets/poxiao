package com.poxiao.app.zhijing.domain.plan

import com.poxiao.app.schedule.AcademicCourseBlock
import java.time.LocalDate

/** 课程来源：教务缓存同步 / 用户手输回退。 */
enum class CourseSlotOrigin {
    SYNCED,
    MANUAL,
}

/**
 * 领域层的课程时间片。
 *
 * [AcademicCourseBlock] 只有 dayOfWeek + majorIndex，没有起止周、单双周、开学日，
 * 因此 D3 用 [TermCalendar] + [PeriodTable] 映射成真实日期与分钟；
 * 无法同步时用户可手输 [CourseSlot]（[origin] = MANUAL，或用 [once]）。
 *
 * 周次优先级：singleDate > weeks > startWeek..endWeek + parity。
 */
data class CourseSlot(
    val id: String,
    val courseName: String,
    val classroom: String = "",
    val teacher: String = "",
    /** ISO：周一=1，周日=7。 */
    val dayOfWeek: Int,
    /** 起始大节（AcademicCourseBlock.majorIndex）。 */
    val startPeriod: Int,
    /** 结束大节；单大节课时等于 startPeriod。 */
    val endPeriod: Int,
    val startWeek: Int = 1,
    val endWeek: Int = startWeek,
    val parity: WeekParity = WeekParity.ALL,
    /** 显式周集合；非 null 时忽略 startWeek/endWeek/parity。 */
    val weeks: Set<Int>? = null,
    /** 手输单次课程；非 null 时只在这一天生效。 */
    val singleDate: LocalDate? = null,
    val origin: CourseSlotOrigin = CourseSlotOrigin.MANUAL,
    /**
     * 手输具体开始/结束分钟；两者必须同时给出。
     * 非 null 时优先于 [PeriodTable]，用于教务节次缺失的回退。
     */
    val startMinute: Int? = null,
    val endMinute: Int? = null,
) {
    private val resolvedWeeks: Set<Int> = weeks
        ?: (startWeek..endWeek).filter { parity.matches(it) }.toSet()

    init {
        require(id.isNotBlank()) { "course slot id must not be blank" }
        require(courseName.isNotBlank()) { "courseName must not be blank" }
        require(dayOfWeek in 1..7) { "dayOfWeek must be 1..7" }
        require(startPeriod >= 1) { "startPeriod must be >= 1" }
        require(endPeriod >= startPeriod) { "endPeriod must be >= startPeriod" }
        require(startWeek >= 1) { "startWeek must be >= 1" }
        require(endWeek >= startWeek) { "endWeek must be >= startWeek" }
        if (weeks != null) {
            require(weeks.isNotEmpty()) { "weeks must not be empty" }
            require(weeks.all { it >= 1 }) { "weeks must be >= 1" }
        }
        require((startMinute == null) == (endMinute == null)) {
            "startMinute and endMinute must be provided together"
        }
        if (startMinute != null && endMinute != null) {
            require(startMinute in 0..1439) { "startMinute must be 0..1439" }
            require(endMinute in startMinute + 1..1440) {
                "endMinute must be startMinute+1..1440"
            }
        }
    }

    /** 该课程是否在 [date] 发生。节假日、非教学日一律不发生。 */
    fun occursOn(date: LocalDate, calendar: TermCalendar): Boolean {
        if (!calendar.isTeachingDay(date)) return false
        if (singleDate != null) return singleDate == date
        val week = calendar.effectiveWeekOf(date) ?: return false
        if (week !in resolvedWeeks) return false
        return date.dayOfWeek.value == dayOfWeek
    }

    /** 该课程在 [date] 的占用块；不发生或节次表缺失时返回 null。 */
    fun toBusyBlock(date: LocalDate, calendar: TermCalendar, periodTable: PeriodTable): BusyBlock? {
        if (!occursOn(date, calendar)) return null
        val explicitStart = startMinute
        val explicitEnd = endMinute
        val range = if (explicitStart != null && explicitEnd != null) {
            MinuteRange(explicitStart, explicitEnd)
        } else {
            periodTable.range(startPeriod, endPeriod)
        } ?: return null
        return BusyBlock(
            date = date,
            startMinute = range.startMinute,
            endMinute = range.endMinute,
            kind = BusyKind.COURSE,
            label = courseName,
        )
    }

    companion object {
        /** 把教务缓存的单个课程块映射为"第 weekIndex 周"的领域时间片。 */
        fun fromCourseBlock(
            block: AcademicCourseBlock,
            weekIndex: Int,
            origin: CourseSlotOrigin = CourseSlotOrigin.SYNCED,
        ): CourseSlot {
            require(weekIndex >= 1) { "weekIndex must be >= 1" }
            return CourseSlot(
                id = syncedId(block, weekIndex),
                courseName = block.courseName.ifBlank { "未命名课程" },
                classroom = block.classroom,
                teacher = block.teacher,
                dayOfWeek = block.dayOfWeek,
                startPeriod = block.majorIndex,
                endPeriod = block.majorIndex,
                startWeek = weekIndex,
                endWeek = weekIndex,
                parity = WeekParity.ALL,
                weeks = setOf(weekIndex),
                origin = origin,
            )
        }

        fun syncedId(block: AcademicCourseBlock, weekIndex: Int): String =
            "synced-$weekIndex-${block.dayOfWeek}-${block.majorIndex}-${block.courseName}"

        /** 手输周期课：例如"周三 3-4 节，1-16 周单周"。 */
        fun weekly(
            id: String,
            courseName: String,
            dayOfWeek: Int,
            startPeriod: Int,
            endPeriod: Int = startPeriod,
            startWeek: Int = 1,
            endWeek: Int = startWeek,
            parity: WeekParity = WeekParity.ALL,
            classroom: String = "",
            teacher: String = "",
        ): CourseSlot = CourseSlot(
            id = id,
            courseName = courseName,
            classroom = classroom,
            teacher = teacher,
            dayOfWeek = dayOfWeek,
            startPeriod = startPeriod,
            endPeriod = endPeriod,
            startWeek = startWeek,
            endWeek = endWeek,
            parity = parity,
            origin = CourseSlotOrigin.MANUAL,
        )

        /** 手输单次课/临时占用（如补课）。 */
        fun once(
            id: String,
            courseName: String,
            date: LocalDate,
            startPeriod: Int,
            endPeriod: Int = startPeriod,
            classroom: String = "",
            teacher: String = "",
        ): CourseSlot = CourseSlot(
            id = id,
            courseName = courseName,
            classroom = classroom,
            teacher = teacher,
            dayOfWeek = date.dayOfWeek.value,
            startPeriod = startPeriod,
            endPeriod = endPeriod,
            startWeek = 1,
            endWeek = 1,
            weeks = null,
            singleDate = date,
            origin = CourseSlotOrigin.MANUAL,
        )

        /** 手输具体时间的周期课（不知道节次表时的回退）。 */
        fun atTime(
            id: String,
            courseName: String,
            dayOfWeek: Int,
            startMinute: Int,
            endMinute: Int,
            startWeek: Int = 1,
            endWeek: Int = startWeek,
            parity: WeekParity = WeekParity.ALL,
            classroom: String = "",
            teacher: String = "",
        ): CourseSlot = CourseSlot(
            id = id,
            courseName = courseName,
            classroom = classroom,
            teacher = teacher,
            dayOfWeek = dayOfWeek,
            startPeriod = 1,
            endPeriod = 1,
            startWeek = startWeek,
            endWeek = endWeek,
            parity = parity,
            origin = CourseSlotOrigin.MANUAL,
            startMinute = startMinute,
            endMinute = endMinute,
        )
    }
}
