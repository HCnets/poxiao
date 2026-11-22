package com.poxiao.app.zhijing.ui.plan

import com.poxiao.app.zhijing.domain.plan.BusyBlock
import com.poxiao.app.zhijing.domain.plan.CourseSlot
import com.poxiao.app.zhijing.domain.plan.PeriodTable
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanOverride
import com.poxiao.app.zhijing.domain.plan.StudyPreferences
import com.poxiao.app.zhijing.domain.plan.TermCalendar
import java.time.LocalDate

/**
 * 计划看板的数据快照。
 *
 * 视图层只依赖这个接口，不直接依赖 ZhijingService / ZhijingDatabase。
 * 正式装配使用 `RoomPlanBoardRepository`：
 * - [items] 对应 zj_plan_v2；
 * - [overrides] 对应 zj_plan_overrides；
 * - [titlesBySourceId] 由知识卡/课程标题映射而来，看板不重复存业务标题。
 * [InMemoryPlanBoardRepository] 只保留为显式测试/演示回退。
 */
data class PlanBoardData(
    val today: LocalDate,
    val dates: List<LocalDate>,
    val items: List<PlanItemV2>,
    val overrides: List<PlanOverride> = emptyList(),
    val calendar: TermCalendar,
    val periodTable: PeriodTable = PeriodTable.Default,
    val courses: List<CourseSlot> = emptyList(),
    val preferences: StudyPreferences = StudyPreferences(),
    val examDates: Map<String, LocalDate> = emptyMap(),
    val titlesBySourceId: Map<String, String> = emptyMap(),
    /** 目标 id -> 目标标题（多考试分组/筛选）。 */
    val targetTitles: Map<String, String> = emptyMap(),
    /** 目标 id -> 课程名；卡片优先展示有值的一方。 */
    val targetCourseNames: Map<String, String> = emptyMap(),
    /**
     * 已换算到真实日期的课程占用块。
     *
     * 由课表桥生成时非空，容量直接使用这些块；
     * 为空时视图层回退到 [courses] + [TermCalendar] + [PeriodTable]。
     */
    val busyBlocksByDate: Map<LocalDate, List<BusyBlock>> = emptyMap(),
    /** 非空表示当前使用手动偏好/空课表，原因可直接展示。 */
    val scheduleFallbackReason: String? = null,
) {
    /** 某个目标展示名；缺失时回退到课程名或 id。 */
    fun targetLabel(targetId: String): String =
        targetTitles[targetId]?.takeIf { it.isNotBlank() }
            ?: targetCourseNames[targetId]?.takeIf { it.isNotBlank() }
            ?: targetId

    fun targetCourseName(targetId: String): String =
        targetCourseNames[targetId]?.takeIf { it.isNotBlank() } ?: ""
}

/** 计划看板仓储。实现方负责持久化计划项与拖拽审计记录。 */
interface PlanBoardRepository {

    /** 读取以 [anchorDate] 为第一天、共 [dayCount] 天的看板数据。 */
    suspend fun loadBoard(anchorDate: LocalDate, dayCount: Int = 7): PlanBoardData

    /** 覆盖保存当前计划项与 override 历史（演示实现直接存内存）。 */
    suspend fun saveBoard(items: List<PlanItemV2>, overrides: List<PlanOverride>)

    /** 删除单条计划项（手动任务/显式删除用）；默认实现由 saveBoard 处理。 */
    suspend fun deleteItem(id: String) {}
}
