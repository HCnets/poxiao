package com.poxiao.app.zhijing.domain.plan

import java.time.LocalDate

/** 日课/看板共用的首个时间片：未来日期从 09:00 起，今天从当前时间之后起。 */
object PlanTimeSlots {

    const val DEFAULT_START_MINUTE: Int = 9 * 60

    fun firstStartMinute(
        date: LocalDate,
        today: LocalDate,
        nowMinute: Int,
    ): Int {
        if (date != today) return DEFAULT_START_MINUTE
        val rounded = ((nowMinute.coerceIn(0, 24 * 60 - 1) + 9) / 10) * 10
        return maxOf(DEFAULT_START_MINUTE, rounded).coerceAtMost(23 * 60 - 5)
    }
}
