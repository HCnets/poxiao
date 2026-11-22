package com.poxiao.app.zhijing.ui.plan

import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.plan.CourseSlot
import com.poxiao.app.zhijing.domain.plan.PeriodTable
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanOverride
import com.poxiao.app.zhijing.domain.plan.PlanSourceType
import com.poxiao.app.zhijing.domain.plan.StudyPreferences
import com.poxiao.app.zhijing.domain.plan.TermCalendar
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * 内存演示实现：2 门课、7 天、20 条计划项。
 *
 * 种子只用于看板联调，不写入 Room：
 * - 高等数学 A：周一 / 周三第 1-2 节；
 * - 大学物理：周二 / 周四第 3-4 节；
 * - 第 2 天（anchor+1）故意排满 6 个 120 分钟真题块，方便演示超载弹窗；
 * - 含 1 条锁定、1 条手动固定、1 条已完成，用于验证重排保护。
 */
class InMemoryPlanBoardRepository : PlanBoardRepository {

    private var cached: PlanBoardData? = null
    private var storedItems: List<PlanItemV2>? = null
    private var storedOverrides: List<PlanOverride> = emptyList()

    override suspend fun loadBoard(anchorDate: LocalDate, dayCount: Int): PlanBoardData {
        val wantedDays = dayCount.coerceIn(3, 14)
        val current = cached
        if (current != null && current.today == anchorDate && current.dates.size == wantedDays) {
            return current.copy(
                items = storedItems ?: current.items,
                overrides = storedOverrides,
            )
        }
        val seeded = buildSeed(anchorDate, wantedDays)
        cached = seeded
        storedItems = seeded.items
        storedOverrides = seeded.overrides
        return seeded
    }

    override suspend fun saveBoard(items: List<PlanItemV2>, overrides: List<PlanOverride>) {
        storedItems = items.toList()
        storedOverrides = overrides.toList()
    }

    override suspend fun deleteItem(id: String) {
        storedItems = storedItems?.filterNot { it.id == id }
    }

    private fun buildSeed(anchor: LocalDate, dayCount: Int): PlanBoardData {
        val dates = (0 until dayCount).map { anchor.plusDays(it.toLong()) }
        val monday = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val calendar = TermCalendar(firstDayOfTerm = monday, totalWeeks = 16)
        val courses = listOf(
            CourseSlot.weekly(
                id = "course-math-mon",
                courseName = "高等数学 A",
                dayOfWeek = 1,
                startPeriod = 1,
                endPeriod = 2,
                startWeek = 1,
                endWeek = 16,
                classroom = "T2301",
                teacher = "王老师",
            ),
            CourseSlot.weekly(
                id = "course-math-wed",
                courseName = "高等数学 A",
                dayOfWeek = 3,
                startPeriod = 1,
                endPeriod = 2,
                startWeek = 1,
                endWeek = 16,
                classroom = "T2301",
                teacher = "王老师",
            ),
            CourseSlot.weekly(
                id = "course-physics-tue",
                courseName = "大学物理",
                dayOfWeek = 2,
                startPeriod = 3,
                endPeriod = 4,
                startWeek = 1,
                endWeek = 16,
                classroom = "G1102",
                teacher = "李老师",
            ),
            CourseSlot.weekly(
                id = "course-physics-thu",
                courseName = "大学物理",
                dayOfWeek = 4,
                startPeriod = 3,
                endPeriod = 4,
                startWeek = 1,
                endWeek = 16,
                classroom = "G1102",
                teacher = "李老师",
            ),
        )
        val specs = seedSpecs()
        val items = specs.mapIndexed { index, spec ->
            val date = dates[spec.dayIndex.coerceIn(0, dates.lastIndex)]
            PlanItemV2.create(
                targetId = spec.targetId,
                sourceId = spec.sourceId,
                planDate = date,
                startMinute = spec.startMinute,
                minutes = spec.minutes,
                locked = spec.locked,
                sourceType = if (spec.manual) PlanSourceType.MANUAL else PlanSourceType.AUTO,
                originDate = date,
                sortKey = index.toLong(),
                courseName = spec.courseName,
                kind = spec.kind,
                status = if (spec.done) PlanItemStatus.DONE else PlanItemStatus.PENDING,
                reason = spec.reason,
                priority = spec.priority,
            )
        }
        return PlanBoardData(
            today = anchor,
            dates = dates,
            items = items,
            overrides = emptyList(),
            calendar = calendar,
            periodTable = PeriodTable.Default,
            courses = courses,
            preferences = StudyPreferences(),
            examDates = mapOf(
                "target-math" to dates.last().plusDays(7),
                "target-physics" to dates.last().plusDays(10),
            ),
            titlesBySourceId = specs.associate { it.sourceId to it.title },
            targetTitles = mapOf(
                "target-math" to "高等数学 A · 期末",
                "target-physics" to "大学物理 · 期末",
            ),
            targetCourseNames = mapOf(
                "target-math" to "高等数学 A",
                "target-physics" to "大学物理",
            ),
        )
    }

    private fun seedSpecs(): List<SeedSpec> {
        val math = "target-math"
        val physics = "target-physics"
        return listOf(
            // 第 0 天：今天，3 项（其中 1 项锁定）。
            SeedSpec(math, "card-math-01", "高等数学 A", "极限的 ε-δ 定义", 0, 19 * 60, 45, reason = "到期复习 · 间隔 3 天", priority = 0.92),
            SeedSpec(math, "card-math-02", "高等数学 A", "多元函数可微性", 0, 20 * 60, 45, reason = "新学 · 先看定义", priority = 0.78),
            SeedSpec(math, "card-math-03", "高等数学 A", "向量值函数", 0, 21 * 60, 30, reason = "错题强化 · 3 处标记", priority = 0.55, locked = true),
            // 第 1 天：6 个 120 分钟真题块，故意超过当天空档容量。
            SeedSpec(math, "card-math-04", "高等数学 A", "高数真题卷一", 1, 8 * 60, 120, reason = "真题模拟 · 限时", priority = 0.95, kind = PlanItemKind.EXAM_SIM),
            SeedSpec(math, "card-math-05", "高等数学 A", "高数真题卷二", 1, 10 * 60 + 15, 120, reason = "真题模拟 · 限时", priority = 0.90, kind = PlanItemKind.EXAM_SIM),
            SeedSpec(math, "card-math-06", "高等数学 A", "高数真题卷三", 1, 14 * 60, 120, reason = "手动固定 · 老师要求", priority = 0.85, manual = true, kind = PlanItemKind.EXAM_SIM),
            SeedSpec(physics, "card-phys-01", "大学物理", "物理真题卷一", 1, 16 * 60 + 15, 120, reason = "真题模拟 · 电磁学", priority = 0.88, kind = PlanItemKind.EXAM_SIM),
            SeedSpec(physics, "card-phys-02", "大学物理", "物理真题卷二", 1, 19 * 60, 120, reason = "真题模拟 · 热学", priority = 0.80, kind = PlanItemKind.EXAM_SIM),
            SeedSpec(math, "card-math-07", "高等数学 A", "高数真题卷四", 1, 21 * 60 + 5, 120, reason = "真题模拟 · 限时", priority = 0.75, kind = PlanItemKind.EXAM_SIM),
            // 第 2 天：1 项已完成 + 1 项到期复习。
            SeedSpec(math, "card-math-08", "高等数学 A", "曲面积分", 2, 19 * 60, 45, reason = "已完成 · 错题 1 道", priority = 0.70, done = true),
            SeedSpec(physics, "card-phys-03", "大学物理", "常微分方程", 2, 20 * 60, 45, reason = "到期复习 · 间隔 5 天", priority = 0.72),
            // 第 3 天。
            SeedSpec(physics, "card-phys-04", "大学物理", "热力学第一定律", 3, 19 * 60, 45, reason = "新学 · 结合课件", priority = 0.68),
            SeedSpec(physics, "card-phys-05", "大学物理", "电磁感应", 3, 20 * 60, 45, reason = "到期复习 · 间隔 2 天", priority = 0.66),
            // 第 4 天。
            SeedSpec(math, "card-math-09", "高等数学 A", "泰勒展开", 4, 19 * 60, 45, reason = "新学 · 公式推导", priority = 0.64),
            SeedSpec(math, "card-math-10", "高等数学 A", "傅里叶级数", 4, 20 * 60, 30, reason = "错题强化", priority = 0.50),
            // 第 5 天。
            SeedSpec(physics, "card-phys-06", "大学物理", "概率密度函数", 5, 18 * 60, 45, reason = "到期复习", priority = 0.60),
            SeedSpec(math, "card-math-11", "高等数学 A", "随机变量期望", 5, 19 * 60, 45, reason = "新学", priority = 0.58),
            SeedSpec(math, "card-math-12", "高等数学 A", "大数定律", 5, 20 * 60, 30, reason = "错题强化", priority = 0.45),
            // 第 6 天。
            SeedSpec(physics, "card-phys-07", "大学物理", "复习错题本", 6, 19 * 60, 45, reason = "阶段复习 · 本周错题", priority = 0.52),
            SeedSpec(physics, "card-phys-08", "大学物理", "下周计划预习", 6, 20 * 60, 30, reason = "预习 · 轻量", priority = 0.40),
        )
    }

    private data class SeedSpec(
        val targetId: String,
        val sourceId: String,
        val courseName: String,
        val title: String,
        val dayIndex: Int,
        val startMinute: Int,
        val minutes: Int,
        val reason: String,
        val priority: Double,
        val locked: Boolean = false,
        val manual: Boolean = false,
        val done: Boolean = false,
        val kind: PlanItemKind = PlanItemKind.REVIEW,
    )
}
