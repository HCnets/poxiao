package com.poxiao.app.zhijing.plugin.api

import com.poxiao.app.zhijing.domain.plan.BusyBlock
import com.poxiao.app.zhijing.domain.plan.CourseSlot
import com.poxiao.app.zhijing.domain.plan.PeriodTable
import com.poxiao.app.zhijing.domain.plan.TermCalendar
import java.time.LocalDate

/** 一门课的去重展示信息。 */
data class ClassCourse(
    val name: String,
    val classroom: String = "",
    val teacher: String = "",
)

/**
 * 课表快照。
 *
 * 教务缓存缺失时不抛错，而是返回 [fallbackReason] 非空的空快照，
 * 与现有 ScheduleBridgeResult.ManualFallbackNeeded 的降级语义一致。
 */
data class ClassSchedule(
    val slots: List<CourseSlot> = emptyList(),
    val busyBlocks: List<BusyBlock> = emptyList(),
    val calendar: TermCalendar? = null,
    val periodTable: PeriodTable = PeriodTable.Default,
    val dates: List<LocalDate> = emptyList(),
    val fallbackReason: String? = null,
) {
    val isAvailable: Boolean get() = fallbackReason == null

    val courseNames: List<String>
        get() = slots.map { it.courseName }.distinct().sorted()

    fun busyBlocksOn(date: LocalDate): List<BusyBlock> = busyBlocks.filter { it.date == date }

    fun slotsOn(date: LocalDate): List<CourseSlot> {
        val termCalendar = calendar ?: return emptyList()
        return slots.filter { it.occursOn(date, termCalendar) }
    }
}

/** 课表数据源端口；宿主用 ScheduleBridge 实现，单测可注入假数据。 */
fun interface ClassScheduleSource {
    suspend fun load(totalWeeksHint: Int?): ClassSchedule
}

/**
 * 班级/课表门面：只读教务缓存与课程空档，不发起网络请求。
 */
interface ClassPlugin {

    /** 读取课表快照；失败时返回带 fallbackReason 的空快照。 */
    suspend fun schedule(totalWeeksHint: Int? = null): ClassSchedule

    /** 从课表快照提取去重课程列表。 */
    suspend fun courses(totalWeeksHint: Int? = null): List<ClassCourse>
}
