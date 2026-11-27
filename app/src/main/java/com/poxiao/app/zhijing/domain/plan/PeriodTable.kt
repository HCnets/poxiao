package com.poxiao.app.zhijing.domain.plan

import com.poxiao.app.schedule.AcademicTimeSlot
import com.poxiao.app.schedule.AcademicWeekSchedule

/**
 * 一天内的半开区间 [startMinute, endMinute)。
 * 与 [com.poxiao.app.schedule.AcademicTimeSlot] 的"节次号"相互独立。
 */
data class MinuteRange(
    val startMinute: Int,
    val endMinute: Int,
) {
    init {
        require(startMinute in 0..1439) { "startMinute must be 0..1439, was $startMinute" }
        require(endMinute in startMinute + 1..1440) {
            "endMinute must be startMinute+1..1440, was $endMinute"
        }
    }

    val minutes: Int get() = endMinute - startMinute

    fun overlaps(other: MinuteRange): Boolean =
        startMinute < other.endMinute && other.startMinute < endMinute

    fun contains(minute: Int): Boolean = minute in startMinute until endMinute
}

/** 教务"大节"的时间片。majorIndex 对应 AcademicCourseBlock.majorIndex。 */
data class PeriodSlot(
    val majorIndex: Int,
    val label: String,
    val startMinute: Int,
    val endMinute: Int,
) {
    init {
        require(majorIndex >= 1) { "majorIndex must be >= 1" }
        require(startMinute in 0..1439) { "startMinute out of day" }
        require(endMinute in startMinute + 1..1440) { "endMinute out of day" }
    }

    val range: MinuteRange get() = MinuteRange(startMinute, endMinute)
    val minutes: Int get() = endMinute - startMinute
}

/**
 * 节次时间表：把 majorIndex 映射到分钟。
 *
 * 默认使用 HITSZ 常见大节时间；真实学期应优先用
 * [fromTimeSlots] / [fromSchedule] 从教务缓存里的 timeRange 解析。
 */
class PeriodTable(
    slots: List<PeriodSlot>,
) {
    private val byIndex: Map<Int, PeriodSlot> =
        slots.sortedBy { it.majorIndex }.associateBy { it.majorIndex }

    init {
        require(slots.isNotEmpty()) { "period table must not be empty" }
        require(byIndex.size == slots.size) { "duplicate majorIndex in period table" }
    }

    val all: List<PeriodSlot> get() = byIndex.values.toList()

    fun slot(majorIndex: Int): PeriodSlot? = byIndex[majorIndex]

    /** 起始大节到结束大节覆盖的时间范围；缺失节次会被跳过。 */
    fun range(startPeriod: Int, endPeriod: Int): MinuteRange? {
        if (endPeriod < startPeriod) return null
        val matched = (startPeriod..endPeriod).mapNotNull { byIndex[it] }
        if (matched.isEmpty()) return null
        val start = matched.minOf { it.startMinute }
        val end = matched.maxOf { it.endMinute }
        return if (end > start) MinuteRange(start, end) else null
    }

    fun minutes(startPeriod: Int, endPeriod: Int): Int = range(startPeriod, endPeriod)?.minutes ?: 0

    companion object {
        /** HITSZ 2025-2026 春季默认节次（与 AcademicSchedulePreview 保持一致）。 */
        val Default: PeriodTable = PeriodTable(
            listOf(
                PeriodSlot(1, "第 1-2 节", 8 * 60 + 30, 10 * 60 + 15),
                PeriodSlot(2, "第 3-4 节", 10 * 60 + 30, 12 * 60 + 15),
                PeriodSlot(3, "第 5-6 节", 14 * 60, 15 * 60 + 45),
                PeriodSlot(4, "第 7-8 节", 16 * 60, 17 * 60 + 45),
                PeriodSlot(5, "第 9-10 节", 18 * 60 + 45, 20 * 60 + 30),
            ),
        )

        fun fromTimeSlots(slots: List<AcademicTimeSlot>): PeriodTable {
            val parsed = slots.mapNotNull { slot ->
                val range = parseRange(slot.timeRange) ?: return@mapNotNull null
                PeriodSlot(
                    majorIndex = slot.majorIndex,
                    label = slot.label,
                    startMinute = range.first,
                    endMinute = range.second,
                )
            }.sortedBy { it.majorIndex }
            return if (parsed.isEmpty()) Default else PeriodTable(parsed)
        }

        fun fromSchedule(schedule: AcademicWeekSchedule): PeriodTable = fromTimeSlots(schedule.timeSlots)

        /** "08:30" -> 510；支持 "24:00" -> 1440。 */
        fun parseMinute(text: String): Int? {
            val match = Regex("""(\d{1,2}):(\d{2})""").find(text.trim()) ?: return null
            val hour = match.groupValues[1].toIntOrNull() ?: return null
            val minute = match.groupValues[2].toIntOrNull() ?: return null
            if (hour !in 0..24 || minute !in 0..59) return null
            val total = hour * 60 + minute
            return total.takeIf { it in 0..1440 }
        }

        /** "08:30 - 10:15" -> 510 to 615。 */
        fun parseRange(text: String): Pair<Int, Int>? {
            val match = Regex("""(\d{1,2}):(\d{2})\s*[-~—－]\s*(\d{1,2}):(\d{2})""")
                .find(text.trim()) ?: return null
            val startHour = match.groupValues[1].toIntOrNull() ?: return null
            val startMinute = match.groupValues[2].toIntOrNull() ?: return null
            val endHour = match.groupValues[3].toIntOrNull() ?: return null
            val endMinute = match.groupValues[4].toIntOrNull() ?: return null
            if (startHour !in 0..24 || endHour !in 0..24) return null
            if (startMinute !in 0..59 || endMinute !in 0..59) return null
            val start = startHour * 60 + startMinute
            val end = endHour * 60 + endMinute
            return if (end > start && end <= 1440) start to end else null
        }
    }
}
