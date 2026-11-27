package com.poxiao.app.zhijing.ui.plan

import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanOverride
import com.poxiao.app.zhijing.domain.plan.PlanSourceType
import com.poxiao.app.zhijing.domain.plan.PlanTimeSlots
import com.poxiao.app.zhijing.domain.plan.StudyPreferences
import com.poxiao.app.zhijing.domain.plan.TermCalendar
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * 真实日课数据的看板仓储：把 [PlanBoardSession] 中的 7 天路径转换为 [PlanItemV2]。
 *
 * 拖拽/锁定仍保存在内存（当次会话有效）；没有日课快照时退回演示种子，
 * 保证首次进入看板不会出现空白页。
 */
class SessionPlanBoardRepository(
    private val fallback: PlanBoardRepository = InMemoryPlanBoardRepository(),
) : PlanBoardRepository {

    private var storedItems: List<PlanItemV2>? = null
    private var storedOverrides: List<PlanOverride> = emptyList()

    override suspend fun loadBoard(anchorDate: LocalDate, dayCount: Int): PlanBoardData {
        val snapshot = PlanBoardSession.snapshot ?: return fallback.loadBoard(anchorDate, dayCount)
        val dates = (0 until dayCount).map { anchorDate.plusDays(it.toLong()) }
        val items = storedItems ?: itemsFromSnapshot(snapshot, dates)
        val monday = dates.first().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return PlanBoardData(
            today = snapshot.today,
            dates = dates,
            items = items,
            overrides = storedOverrides,
            calendar = TermCalendar(firstDayOfTerm = monday, totalWeeks = 16),
            courses = emptyList(),
            preferences = StudyPreferences(
                maxDailyStudyMinutes = snapshot.dailyMinutes.coerceAtLeast(10),
            ),
            examDates = mapOf(snapshot.targetId to snapshot.examDate),
            titlesBySourceId = snapshot.titles,
            targetTitles = mapOf(snapshot.targetId to snapshot.targetTitle),
            targetCourseNames = mapOf(snapshot.targetId to snapshot.courseName),
            scheduleFallbackReason = "当前使用今日学习会话数据，未接入课表空档。",
        )
    }

    override suspend fun saveBoard(items: List<PlanItemV2>, overrides: List<PlanOverride>) {
        storedItems = items.toList()
        storedOverrides = overrides.toList()
    }

    override suspend fun deleteItem(id: String) {
        storedItems = storedItems?.filterNot { it.id == id }
    }

    companion object {
        /**
         * 把日课页的 7 天路径转换成 [PlanItemV2]。
         *
         * 公开为 companion 函数，供 Room 仓储在数据库为空时做一次导入，
         * 保证首次进入看板不会因为切换到持久化而白屏。
         */
        fun itemsFromSnapshot(
            snapshot: PlanBoardSnapshot,
            dates: List<LocalDate>,
            nowMinute: Int = LocalTime.now().let { it.hour * 60 + it.minute },
        ): List<PlanItemV2> {
            val dateIndex = dates.withIndex().associate { (index, date) -> date to index }
            return snapshot.plan
                .sortedBy { it.date }
                .flatMap { day ->
                    var cursor = PlanTimeSlots.firstStartMinute(day.date, snapshot.today, nowMinute)
                    day.items.mapIndexedNotNull { index, item ->
                        val dayOrder = dateIndex[day.date] ?: return@mapIndexedNotNull null
                        val minutes = item.minutes.coerceIn(5, 120)
                        val start = cursor.coerceAtMost(23 * 60 - minutes)
                        cursor = start + minutes + 10
                        PlanItemV2(
                            // 同一张卡可能在 7 天路径里多次出现；id 必须带原始日期，
                            // 否则 Room 主键会把不同日期的任务合并成一条。
                            id = PlanItemV2.stableId(snapshot.targetId, "${item.cardId}@${day.date}"),
                            targetId = snapshot.targetId,
                            sourceId = item.cardId,
                            planDate = day.date,
                            startMinute = start,
                            endMinute = start + minutes,
                            sourceType = PlanSourceType.AUTO,
                            originDate = day.date,
                            sortKey = dayOrder.toLong() * 100 + index,
                            courseName = snapshot.courseName,
                            kind = item.kind,
                            status = item.status,
                            reason = item.reason,
                            priority = item.priority,
                        )
                    }
                }
        }
    }
}
