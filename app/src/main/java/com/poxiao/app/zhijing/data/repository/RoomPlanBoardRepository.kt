package com.poxiao.app.zhijing.data.repository

import androidx.room.withTransaction
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
import com.poxiao.app.zhijing.data.local.dao.PlanV2Dao
import com.poxiao.app.zhijing.data.local.entity.PlanItemV2Entity
import com.poxiao.app.zhijing.data.local.entity.PlanOverrideEntity
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.plan.PeriodTable
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanOverride
import com.poxiao.app.zhijing.domain.plan.PlanSourceType
import com.poxiao.app.zhijing.domain.plan.PlanTargetInfo
import com.poxiao.app.zhijing.domain.plan.StudyPreferences
import com.poxiao.app.zhijing.domain.plan.TermCalendar
import com.poxiao.app.zhijing.integration.ScheduleBridge
import com.poxiao.app.zhijing.integration.ScheduleBridgeResult
import com.poxiao.app.zhijing.ui.plan.PlanBoardData
import com.poxiao.app.zhijing.ui.plan.PlanBoardRepository
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * 计划看板的 Room 实现。
 *
 * 数据来源：
 * - 计划项：`zj_plan_v2`（[PlanV2Dao]）；
 * - 拖拽/移动审计：`zj_plan_overrides`；
 * - 目标/卡片标题：由装配方以只读 lambda 注入，不修改其它 DAO；
 * - 课表：由装配方以只读 lambda 注入（通常来自 [ScheduleBridge.loadCached]），
 *   没有课表时直接使用 [StudyPreferences] 的手动作息。
 *
 * 保存语义：
 * - 先按 id upsert 当前 7 天快照；
 * - 同一日期区间内、同一批目标中"已消失"的项，只删除 AUTO + 未锁定 + 未完成，
 *   MANUAL / locked / DONE 永不因保存缺失而被删除；
 * - override 对受影响目标做"整段替换"，避免重复插入；整个过程在一个事务内完成。
 *
 * 不发起任何网络请求，不修改数据库 schema。
 */
class RoomPlanBoardRepository(
    private val planDao: PlanV2Dao,
    private val targetsProvider: suspend () -> List<PlanTargetInfo> = { emptyList() },
    private val cardTitlesProvider: suspend (Set<String>) -> Map<String, String> = { emptyMap() },
    private val scheduleProvider: suspend () -> ScheduleBridgeResult = {
        ScheduleBridgeResult.ManualFallbackNeeded(ScheduleBridge.NO_CACHE_REASON)
    },
    private val preferencesProvider: () -> StudyPreferences = { StudyPreferences() },
    private val transactionRunner: suspend (suspend () -> Unit) -> Unit = { block -> block() },
    /** DB 里完全没有计划时，可用日课会话快照做一次导入；默认不导入。 */
    private val seedProvider: suspend (List<LocalDate>) -> List<PlanItemV2> = { emptyList() },
) : PlanBoardRepository {

    /** 最近一次 loadBoard 的日期范围；保存时用它清理区间内消失的自动项。 */
    private var lastBoardRange: LongRange? = null

    /** 最近一次 loadBoard 覆盖的目标；保存时一并清理这些目标在区间内的自动项。 */
    private var lastBoardTargetIds: Set<String> = emptySet()

    /** 日课快照只补一次；后续加载不重复调用 seedProvider。 */
    private var seedAttempted: Boolean = false

    override suspend fun loadBoard(anchorDate: LocalDate, dayCount: Int): PlanBoardData {
        val dates = boardDates(anchorDate, dayCount)
        val fromEpochDay = dates.first().toEpochDay()
        val toEpochDay = dates.last().toEpochDay()
        lastBoardRange = fromEpochDay..toEpochDay

        var entities = planDao.planForRange(fromEpochDay, toEpochDay)
        val seeds = if (!seedAttempted) {
            seedAttempted = true
            seedProvider(dates)
        } else {
            emptyList()
        }
        if (seeds.isNotEmpty()) {
            // 日课路径可能新增了日期（例如今天第一次生成），只补缺失项；
            // 已存在项（含用户拖拽/锁定）不覆盖。
            val existingIds = entities.map { it.id }.toSet()
            val missing = seeds.filter { it.id !in existingIds }
            if (missing.isNotEmpty()) {
                planDao.upsertPlanItems(missing.map { PlanV2Mapper.toEntity(it) })
                entities = planDao.planForRange(fromEpochDay, toEpochDay)
            }
        }

        val items = entities
            .map { PlanV2Mapper.toDomain(it) }
            .sortedWith(ITEM_ORDER)
        val targets = targetsProvider()
            .distinctBy { it.id }
            .sortedWith(
                compareBy<PlanTargetInfo> { it.examDate ?: LocalDate.MAX }
                    .thenBy { it.displayTitle }
                    .thenBy { it.id },
            )
        val targetById = targets.associateBy { it.id }
        val targetIds = (targets.map { it.id } + items.map { it.targetId })
            .distinct()
            .sorted()
        lastBoardTargetIds = targetIds.toSet()

        val overrides = if (targetIds.isEmpty()) {
            emptyList()
        } else {
            planDao.overridesForTargets(targetIds)
                .map { PlanV2Mapper.toDomain(it) }
                .distinctBy { it.targetId to it.sourceId to it.sequence }
                .sortedWith(OVERRIDE_ORDER)
        }

        val titleBySource = cardTitlesProvider(items.map { it.sourceId }.toSet())
        val targetTitles = targetIds.associateWith { targetId ->
            targetById[targetId]?.displayTitle
                ?: items.firstOrNull { it.targetId == targetId && it.courseName.isNotBlank() }
                    ?.courseName
                ?: targetId
        }
        val targetCourseNames = targetIds.associateWith { targetId ->
            targetById[targetId]?.displayCourseName
                ?: items.firstOrNull { it.targetId == targetId && it.courseName.isNotBlank() }
                    ?.courseName
                ?: ""
        }

        val fallbackCalendar = defaultCalendar(dates)
        val scheduleResult = runCatching { scheduleProvider() }
            .getOrElse {
                ScheduleBridgeResult.ManualFallbackNeeded(
                    "读取课表缓存失败，已按手动作息计算空档。",
                )
            }
        val schedule = ScheduleBridge.planContext(
            result = scheduleResult,
            dates = dates,
            fallbackCalendar = fallbackCalendar,
            fallbackPeriodTable = PeriodTable.Default,
        )

        return PlanBoardData(
            today = anchorDate,
            dates = dates,
            items = items,
            overrides = overrides,
            calendar = schedule.calendar,
            periodTable = schedule.periodTable,
            courses = schedule.courses,
            preferences = preferencesProvider(),
            examDates = targets.mapNotNull { target ->
                target.examDate?.let { target.id to it }
            }.toMap(),
            titlesBySourceId = titleBySource,
            targetTitles = targetTitles,
            targetCourseNames = targetCourseNames,
            busyBlocksByDate = schedule.busyBlocksByDate,
            scheduleFallbackReason = schedule.fallbackReason,
        )
    }

    override suspend fun saveBoard(items: List<PlanItemV2>, overrides: List<PlanOverride>) {
        val savedItems = items.distinctBy { it.id }
        val savedOverrides = overrides
            .distinctBy { it.targetId to it.sourceId to it.sequence }
            .sortedWith(OVERRIDE_ORDER)
        if (savedItems.isEmpty() && savedOverrides.isEmpty()) return

        val targetIds = (
            savedItems.map { it.targetId } +
                savedOverrides.map { it.targetId } +
                lastBoardTargetIds
            ).distinct()
            .sorted()
        val savedFrom = savedItems.minOfOrNull { it.planDate.toEpochDay() }
        val savedTo = savedItems.maxOfOrNull { it.planDate.toEpochDay() }
        val deleteRange = lastBoardRange ?: if (savedFrom != null && savedTo != null) {
            savedFrom..savedTo
        } else {
            null
        }

        transactionRunner {
            if (deleteRange != null) {
                val keepIds = savedItems.mapTo(mutableSetOf()) { it.id }
                val staleIds = planDao.planForRange(deleteRange.first, deleteRange.last)
                    .filter { entity ->
                        entity.targetId in targetIds &&
                            entity.id !in keepIds &&
                            entity.sourceType == PlanSourceType.AUTO.name &&
                            !entity.locked &&
                            entity.status != PlanItemStatus.DONE.name
                    }
                    .map { it.id }
                if (staleIds.isNotEmpty()) {
                    planDao.deleteByIds(staleIds)
                }
            }

            if (savedItems.isNotEmpty()) {
                planDao.upsertPlanItems(savedItems.map { PlanV2Mapper.toEntity(it) })
            }

            // override 是整段审计历史：按目标替换，避免同一条移动被重复落库。
            for (targetId in targetIds) {
                planDao.deleteOverridesForTarget(targetId)
            }
            if (savedOverrides.isNotEmpty()) {
                planDao.insertOverrides(savedOverrides.map { PlanV2Mapper.toEntity(it) })
            }
        }
    }

    override suspend fun deleteItem(id: String) {
        transactionRunner { planDao.deleteByIds(listOf(id)) }
    }

    companion object {
        private val ITEM_ORDER: Comparator<PlanItemV2> =
            compareBy<PlanItemV2> { it.planDate }
                .thenBy { it.startMinute }
                .thenBy { it.targetId }
                .thenBy { it.sortKey }
                .thenBy { it.id }

        private val OVERRIDE_ORDER: Comparator<PlanOverride> =
            compareBy<PlanOverride> { it.sequence }
                .thenBy { it.targetId }
                .thenBy { it.sourceId }

        private fun boardDates(anchorDate: LocalDate, dayCount: Int): List<LocalDate> {
            val days = dayCount.coerceIn(3, 14)
            return (0 until days).map { anchorDate.plusDays(it.toLong()) }
        }

        private fun defaultCalendar(dates: List<LocalDate>): TermCalendar {
            val first = dates.first()
            return TermCalendar(
                firstDayOfTerm = first.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                totalWeeks = 16,
            )
        }

        /**
         * 从 [ZhijingDatabase] 装配。
         *
         * 只读取 exam/card 表生成标题与考试日，不写入它们；
         * 事务使用 Room 的 `withTransaction`。
         */
        fun from(
            db: ZhijingDatabase,
            targetsProvider: suspend () -> List<PlanTargetInfo> = {
                db.examDao().targets().map { target ->
                    PlanTargetInfo(
                        id = target.id,
                        title = target.title,
                        courseName = target.courseName,
                        examDate = runCatching {
                            LocalDate.ofEpochDay(target.examDateEpochDay)
                        }.getOrNull(),
                        dailyMinutes = target.dailyMinutes,
                    )
                }
            },
            cardTitlesProvider: suspend (Set<String>) -> Map<String, String> = { sourceIds ->
                if (sourceIds.isEmpty()) {
                    emptyMap()
                } else {
                    db.cardDao().all()
                        .asSequence()
                        .filter { it.id in sourceIds }
                        .associate { it.id to it.title }
                }
            },
            scheduleProvider: suspend () -> ScheduleBridgeResult = {
                ScheduleBridgeResult.ManualFallbackNeeded(ScheduleBridge.NO_CACHE_REASON)
            },
            preferencesProvider: () -> StudyPreferences = { StudyPreferences() },
            seedProvider: suspend (List<LocalDate>) -> List<PlanItemV2> = { emptyList() },
        ): RoomPlanBoardRepository = RoomPlanBoardRepository(
            planDao = db.planV2Dao(),
            targetsProvider = targetsProvider,
            cardTitlesProvider = cardTitlesProvider,
            scheduleProvider = scheduleProvider,
            preferencesProvider = preferencesProvider,
            transactionRunner = { block -> db.withTransaction { block() } },
            seedProvider = seedProvider,
        )
    }
}

/** 领域模型 ↔ Room 实体的单向映射；枚举按 name 存储，读回容错。 */
object PlanV2Mapper {

    fun toEntity(item: PlanItemV2): PlanItemV2Entity = PlanItemV2Entity(
        id = item.id,
        targetId = item.targetId,
        sourceId = item.sourceId,
        planDateEpochDay = item.planDate.toEpochDay(),
        startMinute = item.startMinute,
        endMinute = item.endMinute,
        locked = item.locked,
        sourceType = item.sourceType.name,
        originDateEpochDay = item.originDate.toEpochDay(),
        sortKey = item.sortKey,
        courseName = item.courseName,
        kind = item.kind.name,
        status = item.status.name,
        reason = item.reason,
        priority = item.priority,
    )

    fun toDomain(entity: PlanItemV2Entity): PlanItemV2 = PlanItemV2(
        id = entity.id,
        targetId = entity.targetId,
        sourceId = entity.sourceId,
        planDate = LocalDate.ofEpochDay(entity.planDateEpochDay),
        startMinute = entity.startMinute,
        endMinute = entity.endMinute,
        locked = entity.locked,
        sourceType = parseSourceType(entity.sourceType),
        originDate = LocalDate.ofEpochDay(entity.originDateEpochDay),
        sortKey = entity.sortKey,
        courseName = entity.courseName,
        kind = parseKind(entity.kind),
        status = parseStatus(entity.status),
        reason = entity.reason,
        priority = entity.priority,
    )

    fun toEntity(override: PlanOverride): PlanOverrideEntity = PlanOverrideEntity(
        targetId = override.targetId,
        sourceId = override.sourceId,
        fromDateEpochDay = override.fromDate.toEpochDay(),
        toDateEpochDay = override.toDate.toEpochDay(),
        fromStartMinute = override.fromStartMinute,
        toStartMinute = override.toStartMinute,
        sequence = override.sequence,
        undoneAt = override.undoneAt,
    )

    fun toDomain(entity: PlanOverrideEntity): PlanOverride = PlanOverride(
        targetId = entity.targetId,
        sourceId = entity.sourceId,
        fromDate = LocalDate.ofEpochDay(entity.fromDateEpochDay),
        toDate = LocalDate.ofEpochDay(entity.toDateEpochDay),
        fromStartMinute = entity.fromStartMinute,
        toStartMinute = entity.toStartMinute,
        sequence = entity.sequence,
        undoneAt = entity.undoneAt,
    )

    private fun parseSourceType(raw: String): PlanSourceType =
        PlanSourceType.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: PlanSourceType.AUTO

    private fun parseKind(raw: String): PlanItemKind =
        PlanItemKind.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: PlanItemKind.REVIEW

    private fun parseStatus(raw: String): PlanItemStatus =
        PlanItemStatus.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: PlanItemStatus.PENDING
}
