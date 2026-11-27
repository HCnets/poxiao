package com.poxiao.app.zhijing.integration

import android.content.Context
import com.poxiao.app.schedule.AcademicRepository
import com.poxiao.app.schedule.AcademicUiState
import com.poxiao.app.schedule.AcademicWeekSchedule
import com.poxiao.app.ui.loadCachedScheduleUiState
import com.poxiao.app.ui.loadCachedScheduleWeek
import com.poxiao.app.zhijing.domain.algo.StudyGapCalculator
import com.poxiao.app.zhijing.domain.plan.BusyBlock
import com.poxiao.app.zhijing.domain.plan.CourseSlot
import com.poxiao.app.zhijing.domain.plan.PeriodTable
import com.poxiao.app.zhijing.domain.plan.ScheduleGapSource
import com.poxiao.app.zhijing.domain.plan.StudyPreferences
import com.poxiao.app.zhijing.domain.plan.TermCalendar
import java.time.LocalDate

/**
 * 课表 → 日课 桥。
 *
 * 设计约束：
 * - **只读**现有教务缓存，不调用 [com.poxiao.app.schedule.AcademicScheduleGateway]，不发起任何网络请求；
 * - 不写缓存、不改现有课表页面；
 * - 缓存缺失或无法换算日期时显式返回 [ScheduleBridgeResult.ManualFallbackNeeded]，
 *   让 UI 引导用户手输 [CourseSlot]（与 D3 的手输回退一致）。
 *
 * 真正的"周次/节次 → 真实日期与分钟"换算复用 [ScheduleGapSource]、
 * [TermCalendar] 与 [PeriodTable]，本类只负责取数、合并与降级。
 */
sealed interface ScheduleBridgeResult {
    /** 已换算成领域模型的时间片与占用块；缓存缺失时为空列表。 */
    val slots: List<CourseSlot>
    val busyBlocks: List<BusyBlock>

    data class Loaded(
        override val slots: List<CourseSlot>,
        override val busyBlocks: List<BusyBlock>,
        val calendar: TermCalendar,
        val periodTable: PeriodTable,
        /** 缓存覆盖到的真实日期（升序去重）。 */
        val dates: List<LocalDate>,
    ) : ScheduleBridgeResult {
        fun busyBlocksOn(date: LocalDate): List<BusyBlock> =
            busyBlocks.filter { it.date == date }

        fun slotsOn(date: LocalDate): List<CourseSlot> =
            slots.filter { it.occursOn(date, calendar) }
    }

    /** 无可用缓存：空的领域数据 + 可展示的降级原因。 */
    data class ManualFallbackNeeded(
        val reason: String,
        override val slots: List<CourseSlot> = emptyList(),
        override val busyBlocks: List<BusyBlock> = emptyList(),
    ) : ScheduleBridgeResult
}

/**
 * 计划看板可直接消费的课表上下文。
 *
 * - [courses]/[busyBlocksByDate] 来自教务缓存；
 * - [fallbackReason] 非空表示没有可用课表，容量只扣睡眠/用餐/固定事件（手动偏好）；
 * - [capacityByDate]/[gapsByDate] 复用 [StudyGapCalculator]，与重排算法使用同一套空档口径。
 *
 * 纯数据类，不访问网络、不写缓存，可在 JVM 单测中直接构造。
 */
data class PlanScheduleContext(
    val calendar: TermCalendar,
    val periodTable: PeriodTable,
    val courses: List<CourseSlot>,
    val dates: List<LocalDate>,
    val busyBlocksByDate: Map<LocalDate, List<BusyBlock>>,
    val fallbackReason: String? = null,
) {
    val usingManualFallback: Boolean get() = fallbackReason != null

    fun busyBlocksOn(date: LocalDate): List<BusyBlock> = busyBlocksByDate[date].orEmpty()

    fun gapsByDate(
        preferences: StudyPreferences = StudyPreferences(),
    ): Map<LocalDate, List<StudyGapCalculator.StudyGap>> {
        val calculator = StudyGapCalculator(preferences)
        return calculator.gaps(dates, busyBlocksByDate.values.flatten())
    }

    fun capacityByDate(
        preferences: StudyPreferences = StudyPreferences(),
    ): Map<LocalDate, Int> = gapsByDate(preferences).mapValues { (_, gaps) ->
        gaps.sumOf { it.usableMinutes }
    }
}

object ScheduleBridge {

    /** 现有课表缓存使用的 SharedPreferences 文件名（HomeDependencies 中同一常量）。 */
    const val SCHEDULE_CACHE_PREFS: String = "schedule_cache"

    const val NO_CACHE_REASON: String = "没有可用的课表缓存，请先连接教务系统或手动录入课程。"

    const val MISSING_DATE_REASON: String = "课表缓存缺少日期信息，无法换算到具体日期，请手动录入课程。"

    /**
     * 从现有 [AcademicRepository] 的内存状态读取课表（只读 `StateFlow.value`，不触发刷新）。
     * 未登录且无缓存时返回 [ScheduleBridgeResult.ManualFallbackNeeded]。
     */
    fun fromRepository(
        repository: AcademicRepository,
        totalWeeksHint: Int? = null,
    ): ScheduleBridgeResult = fromCachedState(repository.observeUiState().value, totalWeeksHint)

    /** 从已恢复的缓存 UI 状态转换；纯函数，可在单测里直接构造 [AcademicUiState]。 */
    fun fromCachedState(
        state: AcademicUiState?,
        totalWeeksHint: Int? = null,
    ): ScheduleBridgeResult {
        if (state == null) {
            return ScheduleBridgeResult.ManualFallbackNeeded(NO_CACHE_REASON)
        }
        val schedules = listOf(state.weekSchedule).filter { it.courses.isNotEmpty() }
        if (schedules.isEmpty()) {
            return ScheduleBridgeResult.ManualFallbackNeeded(NO_CACHE_REASON)
        }
        val hint = totalWeeksHint ?: state.weeks.size.takeIf { it > 0 }
        return fromSchedules(schedules, hint)
    }

    /** 单个教务周课表 → 领域模型；无课程时返回降级结果。 */
    fun fromSchedule(
        schedule: AcademicWeekSchedule,
        totalWeeksHint: Int? = null,
    ): ScheduleBridgeResult = fromSchedules(listOf(schedule), totalWeeksHint)

    /**
     * 多个（或单周）教务周课表 → 领域模型。
     *
     * 同一个 [CourseSlot] 的 id 由"周次 + 星期 + 大节 + 课程名"决定，
     * 因此多周缓存合并时会自动去重；日期的并集交给 [ScheduleGapSource.busyBlocks] 计算占用块。
     */
    fun fromSchedules(
        schedules: List<AcademicWeekSchedule>,
        totalWeeksHint: Int? = null,
    ): ScheduleBridgeResult {
        val usable = schedules.filter { it.courses.isNotEmpty() }
        if (usable.isEmpty()) {
            return ScheduleBridgeResult.ManualFallbackNeeded(NO_CACHE_REASON)
        }
        val calendar = inferCalendar(usable, totalWeeksHint)
            ?: return ScheduleBridgeResult.ManualFallbackNeeded(MISSING_DATE_REASON)

        val periodTable = usable
            .asSequence()
            .filter { it.timeSlots.isNotEmpty() }
            .map { PeriodTable.fromSchedule(it) }
            .firstOrNull()
            ?: PeriodTable.Default

        val slots = usable
            .flatMap { ScheduleGapSource.courseSlots(it, calendar) }
            .distinctBy { it.id }

        val dates = usable
            .flatMap { scheduleDates(it, calendar) }
            .distinct()
            .sorted()

        val busyBlocks = ScheduleGapSource.busyBlocks(slots, dates, calendar, periodTable)

        return ScheduleBridgeResult.Loaded(
            slots = slots,
            busyBlocks = busyBlocks,
            calendar = calendar,
            periodTable = periodTable,
            dates = dates,
        )
    }

    /**
     * 读取真实课表缓存并转换。
     *
     * 读取顺序：
     * 1. `schedule_cache_v1`（当前展示周，[loadCachedScheduleUiState]）；
     * 2. 按学期/周索引缓存的单周课表（[loadCachedScheduleWeek]），用于跨周合并。
     *
     * 不访问网络；没有缓存时返回 [ScheduleBridgeResult.ManualFallbackNeeded]。
     */
    fun loadCached(
        context: Context,
        totalWeeksHint: Int? = null,
    ): ScheduleBridgeResult {
        val prefs = context.applicationContext
            .getSharedPreferences(SCHEDULE_CACHE_PREFS, Context.MODE_PRIVATE)
        val state = loadCachedScheduleUiState(prefs)
            ?: return ScheduleBridgeResult.ManualFallbackNeeded(NO_CACHE_REASON)

        val cachedWeeks = runCatching {
            state.weeks.mapNotNull { week ->
                loadCachedScheduleWeek(prefs, state.currentTerm, week)
            }
        }.getOrDefault(emptyList())

        val schedules = (listOf(state.weekSchedule) + cachedWeeks)
            .filter { it.courses.isNotEmpty() }
            .distinctBy { "${it.term.year}-${it.term.term}-${it.week.index}" }

        val hint = totalWeeksHint ?: maxOf(
            state.weeks.size,
            schedules.maxOfOrNull { it.week.index } ?: 1,
        )
        return fromSchedules(schedules, hint)
    }

    /**
     * 把桥接结果转换成计划看板上下文。
     *
     * 有课表：只保留 [dates] 范围内的课程占用块，容量按真实课表计算；
     * 无课表：返回空的 courses/busyBlocks 与 [ScheduleBridgeResult.ManualFallbackNeeded.reason]，
     * 由调用方使用 [StudyPreferences] 的手动作息继续算空档。
     */
    fun planContext(
        result: ScheduleBridgeResult,
        dates: List<LocalDate>,
        fallbackCalendar: TermCalendar,
        fallbackPeriodTable: PeriodTable = PeriodTable.Default,
    ): PlanScheduleContext {
        val wanted = dates.distinct().sorted()
        return when (result) {
            is ScheduleBridgeResult.Loaded -> {
                val busyByDate = result.busyBlocks
                    .filter { it.date in wanted }
                    .groupBy { it.date }
                    .mapValues { (_, blocks) ->
                        blocks.sortedWith(compareBy({ it.startMinute }, { it.endMinute }, { it.label }))
                    }
                PlanScheduleContext(
                    calendar = result.calendar,
                    periodTable = result.periodTable,
                    courses = result.slots,
                    dates = wanted,
                    busyBlocksByDate = busyByDate,
                    fallbackReason = null,
                )
            }
            is ScheduleBridgeResult.ManualFallbackNeeded -> PlanScheduleContext(
                calendar = fallbackCalendar,
                periodTable = fallbackPeriodTable,
                courses = emptyList(),
                dates = wanted,
                busyBlocksByDate = emptyMap(),
                fallbackReason = result.reason,
            )
        }
    }

    /** 从现有仓储的内存状态直接生成看板上下文（仍为只读，不触发网络）。 */
    fun planContextFromRepository(
        repository: AcademicRepository,
        dates: List<LocalDate>,
        fallbackCalendar: TermCalendar,
        fallbackPeriodTable: PeriodTable = PeriodTable.Default,
        totalWeeksHint: Int? = null,
    ): PlanScheduleContext = planContext(
        result = fromRepository(repository, totalWeeksHint),
        dates = dates,
        fallbackCalendar = fallbackCalendar,
        fallbackPeriodTable = fallbackPeriodTable,
    )

    /**
     * 从缓存里的"周次 + 星期 + fullDate"反推学期日历。
     *
     * 教务只给周次矩阵，不存开学日；这里用任一周的 fullDate 减到周一，
     * 再按 `week.index` 倒推第 1 周周一。所有候选取最早的一天，避免个别脏数据把学期推后。
     */
    fun inferCalendar(
        schedules: List<AcademicWeekSchedule>,
        totalWeeksHint: Int? = null,
    ): TermCalendar? {
        val anchors = schedules.mapNotNull { schedule ->
            val weekIndex = schedule.week.index.takeIf { it in 1..60 } ?: return@mapNotNull null
            val monday = schedule.days.firstNotNullOfOrNull { day ->
                parseDate(day.fullDate)?.minusDays((day.weekDay.coerceIn(1, 7) - 1).toLong())
            } ?: return@mapNotNull null
            monday.minusWeeks((weekIndex - 1).toLong())
        }
        if (anchors.isEmpty()) return null

        val firstDay = anchors.minOrNull() ?: return null
        val maxWeek = schedules.maxOfOrNull { it.week.index }?.coerceIn(1, 60) ?: 1
        val totalWeeks = (totalWeeksHint ?: maxWeek).coerceIn(maxWeek, 60)
        return TermCalendar(firstDayOfTerm = firstDay, totalWeeks = totalWeeks)
    }

    private fun scheduleDates(schedule: AcademicWeekSchedule, calendar: TermCalendar): List<LocalDate> {
        val parsed = schedule.days.mapNotNull { parseDate(it.fullDate) }
        if (parsed.isNotEmpty()) return parsed
        val week = schedule.week.index.coerceIn(1, calendar.totalWeeks)
        return (1..7).map { calendar.dateOf(week, it) }
    }

    private fun parseDate(text: String): LocalDate? {
        if (text.isBlank()) return null
        return runCatching { LocalDate.parse(text.trim()) }.getOrNull()
    }
}
