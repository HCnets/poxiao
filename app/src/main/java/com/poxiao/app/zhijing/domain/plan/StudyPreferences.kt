package com.poxiao.app.zhijing.domain.plan

import java.time.LocalDate

/** 每天固定时间窗（用餐、固定事件等），半开区间 [startMinute, endMinute)。 */
data class DailyWindow(
    val startMinute: Int,
    val endMinute: Int,
    val label: String = "",
) {
    init {
        require(startMinute in 0..1439) { "startMinute must be 0..1439" }
        require(endMinute in startMinute + 1..2880) {
            "endMinute must be startMinute+1..2880 (cross-midnight allowed)"
        }
    }

    val minutes: Int get() = endMinute - startMinute

    fun toBusyBlock(date: LocalDate, kind: BusyKind): BusyBlock = BusyBlock(
        date = date,
        startMinute = startMinute,
        endMinute = endMinute,
        kind = kind,
        label = label,
    )
}

/**
 * 学习偏好：决定"哪些时间不可用"以及"空档如何折算成可用分钟"。
 *
 * 睡眠 + 用餐 + 固定事件会与课程一起从一天中扣除。
 * 睡眠支持跨午夜：例如 02:00 睡、08:00 起，睡眠块是 02:00-08:00。
 */
data class StudyPreferences(
    val wakeMinute: Int = 7 * 60,
    val sleepMinute: Int = 23 * 60,
    val mealWindows: List<DailyWindow> = DEFAULT_MEALS,
    val fixedDailyWindows: List<DailyWindow> = emptyList(),
    /** 每日学习上限；空档折算后会再按此上限截断。默认不额外限制（按实际空闲算）。 */
    val maxDailyStudyMinutes: Int = 1440,
    /** 一个学习块的时长。 */
    val blockMinutes: Int = 45,
    /** 两个学习块之间的休息。 */
    val breakMinutes: Int = 10,
    /** 允许的最小学习块；不足则丢弃该空档。 */
    val minBlockMinutes: Int = 10,
) {
    init {
        require(wakeMinute in 0..1439) { "wakeMinute must be 0..1439" }
        require(sleepMinute in 0..1440) { "sleepMinute must be 0..1440" }
        require(wakeMinute != sleepMinute) { "wakeMinute must differ from sleepMinute" }
        require(maxDailyStudyMinutes >= 0) { "maxDailyStudyMinutes must be >= 0" }
        require(blockMinutes in 10..180) { "blockMinutes must be 10..180" }
        require(breakMinutes in 0..60) { "breakMinutes must be 0..60" }
        require(minBlockMinutes in 1..blockMinutes) {
            "minBlockMinutes must be 1..blockMinutes"
        }
    }

    /**
     * 当天睡眠占用。
     * - 常规作息（07:00 起、23:00 睡）：[00:00,07:00) + [23:00,24:00)
     * - 跨午夜作息（08:00 起、02:00 睡）：[02:00,08:00)
     * - 全天清醒（00:00 起、24:00 睡）：空
     */
    fun sleepBlocks(date: LocalDate): List<BusyBlock> {
        if (wakeMinute > sleepMinute) {
            return listOf(
                BusyBlock(date, sleepMinute, wakeMinute, BusyKind.SLEEP, "睡眠"),
            )
        }
        val result = mutableListOf<BusyBlock>()
        if (wakeMinute > 0) {
            result += BusyBlock(date, 0, wakeMinute, BusyKind.SLEEP, "睡眠")
        }
        if (sleepMinute < 1440) {
            result += BusyBlock(date, sleepMinute, 1440, BusyKind.SLEEP, "睡眠")
        }
        return result
    }

    fun mealBlocks(date: LocalDate): List<BusyBlock> =
        mealWindows.map { it.toBusyBlock(date, BusyKind.MEAL) }

    fun fixedBlocks(date: LocalDate): List<BusyBlock> =
        fixedDailyWindows.map { it.toBusyBlock(date, BusyKind.FIXED_EVENT) }

    /** 一天的固定占用（睡眠 + 用餐 + 固定事件）。 */
    fun builtInBusyBlocks(date: LocalDate): List<BusyBlock> =
        sleepBlocks(date) + mealBlocks(date) + fixedBlocks(date)

    companion object {
        val DEFAULT_MEALS: List<DailyWindow> = listOf(
            DailyWindow(11 * 60 + 30, 13 * 60, "午餐"),
            DailyWindow(17 * 60 + 30, 18 * 60 + 30, "晚餐"),
        )
    }
}
