package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.plan.BusyBlock
import com.poxiao.app.zhijing.domain.plan.MinuteRange
import com.poxiao.app.zhijing.domain.plan.StudyPreferences
import java.time.LocalDate

/**
 * 学习空档计算器。
 *
 * 规则：
 * - 所有区间都是半开区间 [start, end)；
 * - 睡眠、用餐、固定事件、课程都会被扣除；
 * - 重叠占用先合并，相邻占用也视为连续；
 * - 跨午夜占用先拆成两天，再分别计算；
 * - 空档按 45 分钟学习块 + 10 分钟休息折算，允许最后一个 >=10 分钟的短块；
 * - 每日总量受 [StudyPreferences.maxDailyStudyMinutes] 截断。
 *
 * 本类不依赖 Android，可在 JVM 单测中直接跑。
 */
class StudyGapCalculator(
    private val preferences: StudyPreferences = StudyPreferences(),
) {

    /**
     * 一个可学习空档。
     * [startMinute]/[endMinute] 是原始空闲区间；
     * [usableMinutes] 是扣掉块间休息、可能被每日上限截断后的真实可排分钟。
     */
    data class StudyGap(
        val date: LocalDate,
        val startMinute: Int,
        val endMinute: Int,
        val usableMinutes: Int,
    ) {
        init {
            require(startMinute in 0..1439) { "startMinute out of day" }
            require(endMinute in startMinute + 1..1440) { "endMinute out of day" }
            require(usableMinutes in 0..(endMinute - startMinute)) {
                "usableMinutes must be 0..raw minutes"
            }
        }

        val minutes: Int get() = endMinute - startMinute

        val range: MinuteRange get() = MinuteRange(startMinute, endMinute)
    }

    /** 计算一天的空档（已折算 usableMinutes）。 */
    fun gaps(date: LocalDate, busyBlocks: List<BusyBlock>): List<StudyGap> {
        val freeRanges = freeRanges(date, busyBlocks)
        var remainingCap = preferences.maxDailyStudyMinutes
        val result = mutableListOf<StudyGap>()
        for (span in freeRanges) {
            if (span.minutes < preferences.minBlockMinutes) continue
            val rawUsable = usableMinutes(span.minutes)
            val usable = minOf(rawUsable, remainingCap)
            if (usable <= 0) continue
            remainingCap -= usable
            result += StudyGap(
                date = date,
                startMinute = span.startMinute,
                endMinute = span.endMinute,
                usableMinutes = usable,
            )
        }
        return result
    }

    /** 多天空档，key 为日期，保持日期升序。 */
    fun gaps(
        dates: Iterable<LocalDate>,
        busyBlocks: List<BusyBlock>,
    ): Map<LocalDate, List<StudyGap>> {
        val split = busyBlocks.flatMap { it.splitAtMidnight() }
        val byDate = split.groupBy { it.date }
        return dates.distinct().sorted().associateWith { date ->
            gaps(date, byDate[date].orEmpty())
        }
    }

    /** [gaps] 的语义化别名。 */
    fun calculate(date: LocalDate, busyBlocks: List<BusyBlock>): List<StudyGap> =
        gaps(date, busyBlocks)

    fun calculate(
        dates: Iterable<LocalDate>,
        busyBlocks: List<BusyBlock>,
    ): Map<LocalDate, List<StudyGap>> = gaps(dates, busyBlocks)

    /** 一天扣完课程/睡眠/用餐/固定事件后的原始空闲区间。 */
    fun freeRanges(date: LocalDate, busyBlocks: List<BusyBlock>): List<MinuteRange> {
        val effective = buildList {
            addAll(busyBlocks)
            addAll(preferences.builtInBusyBlocks(date))
        }.flatMap { it.splitAtMidnight() }
            .filter { it.date == date }
            .mapNotNull { clipToDay(it) }
            .sortedWith(compareBy({ it.startMinute }, { it.endMinute }))

        val merged = mutableListOf<BusyBlock>()
        for (block in effective) {
            val last = merged.lastOrNull()
            if (last != null && block.startMinute <= last.endMinute) {
                if (block.endMinute > last.endMinute) {
                    merged[merged.lastIndex] = last.copy(endMinute = block.endMinute)
                }
            } else {
                merged += block
            }
        }

        val result = mutableListOf<MinuteRange>()
        var cursor = 0
        for (block in merged) {
            if (block.startMinute > cursor) {
                result += MinuteRange(cursor, block.startMinute)
            }
            cursor = maxOf(cursor, block.endMinute)
        }
        if (cursor < 1440) {
            result += MinuteRange(cursor, 1440)
        }
        return result
    }

    /** 一天的总可用分钟。 */
    fun dailyCapacityMinutes(date: LocalDate, busyBlocks: List<BusyBlock>): Int =
        gaps(date, busyBlocks).sumOf { it.usableMinutes }

    fun dailyCapacity(
        dates: Iterable<LocalDate>,
        busyBlocks: List<BusyBlock>,
    ): Map<LocalDate, Int> = gaps(dates, busyBlocks).mapValues { (_, gaps) ->
        gaps.sumOf { it.usableMinutes }
    }

    private fun clipToDay(block: BusyBlock): BusyBlock? {
        val start = block.startMinute.coerceIn(0, 1440)
        val end = block.endMinute.coerceIn(0, 1440)
        return if (end > start) block.copy(startMinute = start, endMinute = end) else null
    }

    /** 使用当前偏好计算一个连续空档的可用分钟。 */
    fun usableMinutes(availableMinutes: Int): Int = usableMinutes(
        availableMinutes = availableMinutes,
        blockMinutes = preferences.blockMinutes,
        breakMinutes = preferences.breakMinutes,
        minBlockMinutes = preferences.minBlockMinutes,
    )

    companion object {
        /**
         * 45 分钟学习 + 10 分钟休息，最后一块至少 10 分钟。
         *
         * 基准用例（L -> usable）：
         * 0->0, 14->14, 15->15, 45->45, 54->45, 55->45, 60->45,
         * 65->55, 109->90, 110->90, 120->100, 240->200。
         */
        @JvmOverloads
        fun usableMinutes(
            availableMinutes: Int,
            blockMinutes: Int = 45,
            breakMinutes: Int = 10,
            minBlockMinutes: Int = 10,
        ): Int {
            require(blockMinutes > 0) { "blockMinutes must be > 0" }
            require(breakMinutes >= 0) { "breakMinutes must be >= 0" }
            require(minBlockMinutes in 1..blockMinutes) {
                "minBlockMinutes must be 1..blockMinutes"
            }
            if (availableMinutes <= 0) return 0
            if (availableMinutes < blockMinutes) {
                return if (availableMinutes >= minBlockMinutes) availableMinutes else 0
            }

            var usable = blockMinutes
            var remaining = availableMinutes - blockMinutes
            while (remaining >= breakMinutes + minBlockMinutes) {
                val chunk = minOf(blockMinutes, remaining - breakMinutes)
                if (chunk < minBlockMinutes) break
                usable += chunk
                remaining -= breakMinutes + chunk
            }
            return usable
        }
    }
}
