package com.poxiao.app.zhijing.domain.plan

import java.time.LocalDate

/** 不可用于学习的占用类型。 */
enum class BusyKind {
    COURSE,
    SLEEP,
    MEAL,
    FIXED_EVENT,
    MANUAL,
}

/**
 * 一天的占用块，半开区间 [startMinute, endMinute)。
 *
 * endMinute 允许大于 1440，表示跨午夜；计算空档前必须调用
 * [splitAtMidnight] 拆成按自然日的块。
 */
data class BusyBlock(
    val date: LocalDate,
    val startMinute: Int,
    val endMinute: Int,
    val kind: BusyKind = BusyKind.COURSE,
    val label: String = "",
) {
    init {
        require(startMinute in 0..1439) { "startMinute must be 0..1439, was $startMinute" }
        require(endMinute in startMinute + 1..2880) {
            "endMinute must be startMinute+1..2880, was $endMinute"
        }
    }

    val minutes: Int get() = endMinute - startMinute

    /**
     * 跨午夜拆分：23:00-01:00 -> 当天 [23:00,24:00) + 次日 [00:00,01:00)。
     * 未跨午夜时原样返回单元素列表。
     */
    fun splitAtMidnight(): List<BusyBlock> {
        if (endMinute <= 1440) return listOf(this)
        val result = mutableListOf(this.copy(endMinute = 1440))
        var cursorDate = date.plusDays(1)
        var remaining = endMinute - 1440
        while (remaining > 0) {
            val chunk = minOf(1440, remaining)
            result += BusyBlock(
                date = cursorDate,
                startMinute = 0,
                endMinute = chunk,
                kind = kind,
                label = label,
            )
            remaining -= chunk
            cursorDate = cursorDate.plusDays(1)
        }
        return result
    }
}
