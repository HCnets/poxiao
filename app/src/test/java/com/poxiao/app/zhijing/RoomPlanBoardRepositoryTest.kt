package com.poxiao.app.zhijing

import com.poxiao.app.schedule.AcademicCourseBlock
import com.poxiao.app.schedule.AcademicTerm
import com.poxiao.app.schedule.AcademicTimeSlot
import com.poxiao.app.schedule.AcademicWeek
import com.poxiao.app.schedule.AcademicWeekDay
import com.poxiao.app.schedule.AcademicWeekSchedule
import com.poxiao.app.zhijing.data.local.dao.PlanV2Dao
import com.poxiao.app.zhijing.data.local.entity.PlanItemV2Entity
import com.poxiao.app.zhijing.data.local.entity.PlanOverrideEntity
import com.poxiao.app.zhijing.data.repository.PlanV2Mapper
import com.poxiao.app.zhijing.data.repository.RoomPlanBoardRepository
import com.poxiao.app.zhijing.domain.algo.StudyGapCalculator
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.plan.BusyKind
import com.poxiao.app.zhijing.domain.plan.PeriodTable
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanOverride
import com.poxiao.app.zhijing.domain.plan.PlanSourceType
import com.poxiao.app.zhijing.domain.plan.PlanTargetInfo
import com.poxiao.app.zhijing.domain.plan.StudyPreferences
import com.poxiao.app.zhijing.integration.ScheduleBridge
import com.poxiao.app.zhijing.integration.ScheduleBridgeResult
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomPlanBoardRepositoryTest {

    private val anchor: LocalDate = LocalDate.of(2026, 3, 9) // Monday
    private val targetA = "target-a"
    private val targetB = "target-b"

    // ------------------------------------------------------------------
    // 映射 / 往返
    // ------------------------------------------------------------------

    @Test
    fun `entity and domain mapping is lossless and tolerant`() {
        val entity = itemEntity(
            id = "plan-$targetA-card-1",
            targetId = targetA,
            sourceId = "card-1",
            date = anchor,
            start = 19 * 60,
            minutes = 45,
            locked = true,
            sourceType = PlanSourceType.MANUAL,
            originDate = anchor.minusDays(2),
            sortKey = 7L,
            courseName = "高等数学",
            kind = PlanItemKind.PRACTICE,
            status = PlanItemStatus.DONE,
            reason = "老师要求",
            priority = 0.8,
        )
        val domain = PlanV2Mapper.toDomain(entity)
        val back = PlanV2Mapper.toEntity(domain)

        assertEquals(entity, back)
        assertEquals(PlanItemV2.stableId(targetA, "card-1"), domain.id)
        assertEquals(anchor.minusDays(2), domain.originDate)
        assertEquals(PlanSourceType.MANUAL, domain.sourceType)
        assertEquals(PlanItemKind.PRACTICE, domain.kind)
        assertEquals(PlanItemStatus.DONE, domain.status)

        val tolerant = PlanV2Mapper.toDomain(
            entity.copy(sourceType = "UNKNOWN", kind = "WHATEVER", status = "???"),
        )
        assertEquals(PlanSourceType.AUTO, tolerant.sourceType)
        assertEquals(PlanItemKind.REVIEW, tolerant.kind)
        assertEquals(PlanItemStatus.PENDING, tolerant.status)
    }

    @Test
    fun `load maps room rows to board data with default calendar and manual fallback`() = runBlocking {
        val dao = FakePlanV2Dao()
        dao.seedItem(itemEntity("plan-a-1", targetA, "card-1", anchor, 19 * 60, 30))
        dao.seedOverride(overrideEntity(targetA, "card-1", sequence = 1L))
        val repository = repository(dao)

        val data = repository.loadBoard(anchor, 7)

        assertEquals(anchor, data.today)
        assertEquals(7, data.dates.size)
        assertEquals(1, data.items.size)
        val item = data.items.single()
        assertEquals("plan-a-1", item.id)
        assertEquals(anchor, item.planDate)
        assertEquals(19 * 60, item.startMinute)
        assertEquals(1, data.overrides.size)
        assertEquals(1L, data.overrides.single().sequence)

        // 无课表时：不伪造课程，日历按锚点周边周一，偏好为手动作息默认值。
        assertTrue(data.courses.isEmpty())
        assertTrue(data.busyBlocksByDate.isEmpty())
        assertNotNull(data.scheduleFallbackReason)
        assertEquals(StudyPreferences(), data.preferences)
        assertEquals(anchor, data.calendar.firstDayOfTerm)
        assertEquals(PeriodTable.Default.all.size, data.periodTable.all.size)
    }

    @Test
    fun `save then reload preserves items overrides and audit flags`() = runBlocking {
        val dao = FakePlanV2Dao()
        val repository = repository(dao)
        val auto = item(targetA, "card-a", anchor, 18 * 60, 30)
        val manual = item(
            targetId = targetA,
            sourceId = "card-m",
            date = anchor.plusDays(1),
            start = 19 * 60,
            minutes = 45,
            sourceType = PlanSourceType.MANUAL,
        )
        val locked = item(
            targetId = targetB,
            sourceId = "card-l",
            date = anchor.plusDays(2),
            start = 20 * 60,
            minutes = 40,
            locked = true,
        )
        val done = item(
            targetId = targetB,
            sourceId = "card-d",
            date = anchor.plusDays(3),
            start = 21 * 60,
            minutes = 20,
            status = PlanItemStatus.DONE,
        )
        val active = moveOverride(targetA, "card-a", fromDay = 0, toDay = 1, sequence = 1L)
        val undone = moveOverride(targetB, "card-l", fromDay = 2, toDay = 3, sequence = 2L)
            .copy(undoneAt = 123_456L)
        val items = listOf(auto, manual, locked, done)
        val overrides = listOf(active, undone)

        repository.saveBoard(items, overrides)
        val reloaded = repository(dao, transactionRunner = passthrough()).loadBoard(anchor, 7)

        assertEquals(items.map { it.id }.toSet(), reloaded.items.map { it.id }.toSet())
        assertEquals(items.sortedBy { it.id }, reloaded.items.sortedBy { it.id })
        assertEquals(overrides.sortedBy { it.sequence }, reloaded.overrides.sortedBy { it.sequence })
        assertEquals(1, reloaded.overrides.count { it.isActive })
        assertEquals(123_456L, reloaded.overrides.first { !it.isActive }.undoneAt ?: -1L)
        assertEquals(0, dao.writesOutsideTransaction)
        assertTrue(dao.maxTransactionDepth >= 1)
    }

    @Test
    fun `save removes only auto unlocked pending stale items in range`() = runBlocking {
        val dao = FakePlanV2Dao()
        dao.seedItem(itemEntity("stale-auto", targetA, "c1", anchor, 8 * 60, 30))
        dao.seedItem(
            itemEntity(
                "stale-manual",
                targetA,
                "c2",
                anchor,
                9 * 60,
                30,
                sourceType = PlanSourceType.MANUAL,
            ),
        )
        dao.seedItem(itemEntity("stale-locked", targetA, "c3", anchor, 10 * 60, 30, locked = true))
        dao.seedItem(
            itemEntity(
                "stale-done",
                targetA,
                "c4",
                anchor,
                11 * 60,
                30,
                status = PlanItemStatus.DONE,
            ),
        )
        dao.seedItem(itemEntity("outside-range", targetA, "c5", anchor.plusDays(10), 8 * 60, 30))
        val kept = item(targetA, "keep", anchor, 19 * 60, 45)
        val repository = repository(dao)

        repository.saveBoard(listOf(kept), emptyList())

        assertNull(dao.items["stale-auto"])
        assertNotNull(dao.items["stale-manual"])
        assertNotNull(dao.items["stale-locked"])
        assertNotNull(dao.items["stale-done"])
        assertNotNull(dao.items["outside-range"])
        assertNotNull(dao.items[kept.id])

        // 重新加载仍然能看到被保护的 MANUAL / locked / DONE 项。
        val reloadedIds = repository.loadBoard(anchor, 7).items.map { it.id }.toSet()
        assertTrue("stale-manual" in reloadedIds)
        assertTrue("stale-locked" in reloadedIds)
        assertTrue("stale-done" in reloadedIds)
        assertTrue("stale-auto" !in reloadedIds)
        assertTrue("outside-range" !in reloadedIds)
    }

    @Test
    fun `multi exam range load returns every target in range with titles and exam dates`() = runBlocking {
        val dao = FakePlanV2Dao()
        dao.seedItem(itemEntity("plan-a-1", targetA, "card-a1", anchor, 18 * 60, 30))
        dao.seedItem(itemEntity("plan-b-1", targetB, "card-b1", anchor.plusDays(2), 19 * 60, 45))
        dao.seedItem(
            itemEntity("plan-c-1", "target-c", "card-c1", anchor.plusDays(10), 20 * 60, 30),
        )
        dao.seedOverride(overrideEntity(targetA, "card-a1", sequence = 1L))
        dao.seedOverride(overrideEntity(targetB, "card-b1", sequence = 2L))
        dao.seedOverride(overrideEntity("target-c", "card-c1", sequence = 3L))
        val targets = listOf(
            PlanTargetInfo(targetA, "高等数学期末", "高等数学", anchor.plusDays(20)),
            PlanTargetInfo(targetB, "大物补考", "大学物理", anchor.plusDays(24)),
        )
        val repository = repository(
            dao = dao,
            targetsProvider = { targets },
            cardTitlesProvider = { ids ->
                ids.associateWith { id -> if (id == "card-a1") "极限的计算" else "电磁感应" }
            },
        )

        val data = repository.loadBoard(anchor, 7)

        assertEquals(setOf("plan-a-1", "plan-b-1"), data.items.map { it.id }.toSet())
        assertTrue(data.items.none { it.targetId == "target-c" })
        assertEquals("高等数学期末", data.targetTitles[targetA])
        assertEquals("大学物理", data.targetCourseNames[targetB])
        assertEquals(anchor.plusDays(20), data.examDates[targetA])
        assertEquals(anchor.plusDays(24), data.examDates[targetB])
        assertEquals("极限的计算", data.titlesBySourceId["card-a1"])
        assertEquals("电磁感应", data.titlesBySourceId["card-b1"])
        assertEquals(listOf(1L, 2L), data.overrides.map { it.sequence })
        assertTrue(data.overrides.none { it.targetId == "target-c" })
        assertEquals("高等数学期末", data.targetLabel(targetA))
    }

    @Test
    fun `override audit survives repeated saves without duplication`() = runBlocking {
        val dao = FakePlanV2Dao()
        val repository = repository(dao)
        val planItem = item(targetA, "card-a", anchor, 18 * 60, 45)
        val first = moveOverride(targetA, "card-a", fromDay = 0, toDay = 1, sequence = 1L)
        val second = moveOverride(targetA, "card-a", fromDay = 1, toDay = 2, sequence = 2L)
            .copy(undoneAt = 999L)

        repository.saveBoard(listOf(planItem), listOf(first, second))
        val firstReload = repository.loadBoard(anchor, 7)
        assertEquals(2, firstReload.overrides.size)

        repository.saveBoard(firstReload.items, firstReload.overrides)
        repository.saveBoard(firstReload.items, firstReload.overrides)
        val secondReload = repository.loadBoard(anchor, 7)

        assertEquals(2, secondReload.overrides.size)
        assertEquals(listOf(1L, 2L), secondReload.overrides.map { it.sequence })
        assertTrue(secondReload.overrides.first().isActive)
        assertEquals(999L, secondReload.overrides.last().undoneAt ?: -1L)
    }

    // ------------------------------------------------------------------
    // 课表桥 / 空档
    // ------------------------------------------------------------------

    @Test
    fun `schedule bridge supplies courses busy blocks and real capacity`() = runBlocking {
        val dao = FakePlanV2Dao()
        val schedule = AcademicWeekSchedule(
            term = AcademicTerm("2025-2026", "2", "2026 春季", true),
            week = AcademicWeek(3, "第 3 周"),
            days = listOf(AcademicWeekDay(1, "周一", "03-09", "2026-03-09")),
            timeSlots = listOf(AcademicTimeSlot(3, "第 5-6 节", "14:00 - 15:45", 5, 6)),
            courses = listOf(
                AcademicCourseBlock("机器学习", "A309", "陈老师", 1, 3, 0xFF7FAF74),
            ),
        )
        val loadedResult = ScheduleBridge.fromSchedule(schedule)
        assertTrue(loadedResult is ScheduleBridgeResult.Loaded)

        val repository = repository(dao, scheduleProvider = { loadedResult })
        val data = repository.loadBoard(anchor, 7)

        assertNull(data.scheduleFallbackReason)
        assertEquals(1, data.courses.size)
        assertEquals("机器学习", data.courses.single().courseName)
        val busy = data.busyBlocksByDate[anchor].orEmpty().single()
        assertEquals(14 * 60, busy.startMinute)
        assertEquals(15 * 60 + 45, busy.endMinute)
        assertEquals(BusyKind.COURSE, busy.kind)
        assertEquals(LocalDate.of(2026, 2, 23), data.calendar.firstDayOfTerm)

        val withCourse = StudyGapCalculator(data.preferences)
            .dailyCapacityMinutes(anchor, data.busyBlocksByDate[anchor].orEmpty())
        val withoutCourse = StudyGapCalculator(data.preferences)
            .dailyCapacityMinutes(anchor, emptyList())
        assertTrue("course should reduce capacity", withCourse < withoutCourse)
    }

    @Test
    fun `manual fallback uses preferences and never fabricates courses`() = runBlocking {
        val dao = FakePlanV2Dao()
        val repository = repository(
            dao,
            scheduleProvider = {
                ScheduleBridgeResult.ManualFallbackNeeded(ScheduleBridge.NO_CACHE_REASON)
            },
        )

        val data = repository.loadBoard(anchor, 7)

        assertEquals(ScheduleBridge.NO_CACHE_REASON, data.scheduleFallbackReason)
        assertTrue(data.courses.isEmpty())
        assertTrue(data.busyBlocksByDate.isEmpty())
        assertEquals(StudyPreferences(), data.preferences)
        val capacity = StudyGapCalculator(data.preferences)
            .dailyCapacityMinutes(anchor, emptyList())
        assertTrue(capacity > 0)
    }

    // ------------------------------------------------------------------
    // 首次导入 / 事务
    // ------------------------------------------------------------------

    @Test
    fun `seed imports session snapshot only when database is empty`() = runBlocking {
        val dao = FakePlanV2Dao()
        var seedCalls = 0
        val seededItem = item(targetA, "session-card", anchor, 20 * 60, 30)
        val repository = repository(
            dao = dao,
            seedProvider = {
                seedCalls++
                listOf(seededItem)
            },
        )

        val first = repository.loadBoard(anchor, 7)
        val second = repository.loadBoard(anchor, 7)

        assertEquals(1, seedCalls)
        assertEquals(listOf(seededItem.id), first.items.map { it.id })
        assertEquals(listOf(seededItem.id), second.items.map { it.id })
        assertNotNull(dao.items[seededItem.id])
    }

    @Test
    fun `save writes inside transaction and propagates failures`() = runBlocking {
        val dao = FakePlanV2Dao()
        val repository = repository(dao)
        val planItem = item(targetA, "card-a", anchor, 18 * 60, 30)

        repository.saveBoard(listOf(planItem), emptyList())
        assertEquals(0, dao.writesOutsideTransaction)
        assertTrue(dao.maxTransactionDepth >= 1)

        val failing = RoomPlanBoardRepository(
            planDao = dao,
            transactionRunner = { throw IllegalStateException("tx boom") },
        )
        val failure = runCatching {
            failing.saveBoard(
                listOf(planItem.copy(startMinute = 20 * 60, endMinute = 20 * 60 + 30)),
                emptyList(),
            )
        }.exceptionOrNull()
        assertNotNull(failure)
        assertEquals("tx boom", failure?.message)
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private fun repository(
        dao: FakePlanV2Dao,
        targetsProvider: suspend () -> List<PlanTargetInfo> = { emptyList() },
        cardTitlesProvider: suspend (Set<String>) -> Map<String, String> = { emptyMap() },
        scheduleProvider: suspend () -> ScheduleBridgeResult = {
            ScheduleBridgeResult.ManualFallbackNeeded(ScheduleBridge.NO_CACHE_REASON)
        },
        seedProvider: suspend (List<LocalDate>) -> List<PlanItemV2> = { emptyList() },
        transactionRunner: suspend (suspend () -> Unit) -> Unit = { block ->
            dao.transactionDepth++
            dao.maxTransactionDepth = maxOf(dao.maxTransactionDepth, dao.transactionDepth)
            try {
                block()
            } finally {
                dao.transactionDepth--
            }
        },
    ): RoomPlanBoardRepository = RoomPlanBoardRepository(
        planDao = dao,
        targetsProvider = targetsProvider,
        cardTitlesProvider = cardTitlesProvider,
        scheduleProvider = scheduleProvider,
        seedProvider = seedProvider,
        transactionRunner = transactionRunner,
    )

    private fun passthrough(): suspend (suspend () -> Unit) -> Unit = { block -> block() }

    private fun item(
        targetId: String,
        sourceId: String,
        date: LocalDate,
        start: Int,
        minutes: Int,
        locked: Boolean = false,
        sourceType: PlanSourceType = PlanSourceType.AUTO,
        status: PlanItemStatus = PlanItemStatus.PENDING,
        kind: PlanItemKind = PlanItemKind.REVIEW,
        reason: String = "测试",
    ): PlanItemV2 = PlanItemV2.create(
        targetId = targetId,
        sourceId = sourceId,
        planDate = date,
        startMinute = start,
        minutes = minutes,
        locked = locked,
        sourceType = sourceType,
        originDate = date,
        sortKey = 1L,
        courseName = "课程",
        kind = kind,
        status = status,
        reason = reason,
        priority = 0.5,
    )

    private fun moveOverride(
        targetId: String,
        sourceId: String,
        fromDay: Long,
        toDay: Long,
        sequence: Long,
    ): PlanOverride = PlanOverride(
        targetId = targetId,
        sourceId = sourceId,
        fromDate = anchor.plusDays(fromDay),
        toDate = anchor.plusDays(toDay),
        fromStartMinute = 18 * 60,
        toStartMinute = 19 * 60,
        sequence = sequence,
    )

    private fun overrideEntity(
        targetId: String,
        sourceId: String,
        sequence: Long,
    ): PlanOverrideEntity = PlanOverrideEntity(
        targetId = targetId,
        sourceId = sourceId,
        fromDateEpochDay = anchor.toEpochDay(),
        toDateEpochDay = anchor.plusDays(1).toEpochDay(),
        fromStartMinute = 18 * 60,
        toStartMinute = 19 * 60,
        sequence = sequence,
        undoneAt = null,
    )

    private fun itemEntity(
        id: String,
        targetId: String,
        sourceId: String,
        date: LocalDate,
        start: Int,
        minutes: Int,
        locked: Boolean = false,
        sourceType: PlanSourceType = PlanSourceType.AUTO,
        originDate: LocalDate = date,
        sortKey: Long = 0L,
        courseName: String = "课程",
        kind: PlanItemKind = PlanItemKind.REVIEW,
        status: PlanItemStatus = PlanItemStatus.PENDING,
        reason: String = "测试",
        priority: Double = 0.5,
    ): PlanItemV2Entity = PlanItemV2Entity(
        id = id,
        targetId = targetId,
        sourceId = sourceId,
        planDateEpochDay = date.toEpochDay(),
        startMinute = start,
        endMinute = start + minutes,
        locked = locked,
        sourceType = sourceType.name,
        originDateEpochDay = originDate.toEpochDay(),
        sortKey = sortKey,
        courseName = courseName,
        kind = kind.name,
        status = status.name,
        reason = reason,
        priority = priority,
    )
}

/**
 * 纯内存 PlanV2Dao，语义与 SQL 保持一致：
 * - upsert 按主键 REPLACE；
 * - 批量删除只删传入 id；
 * - override 的 rowId 自增，便于检查重复审计。
 */
private class FakePlanV2Dao : PlanV2Dao {

    val items: MutableMap<String, PlanItemV2Entity> = linkedMapOf()
    val overrides: MutableList<PlanOverrideEntity> = mutableListOf()
    var transactionDepth: Int = 0
    var maxTransactionDepth: Int = 0
    var writesOutsideTransaction: Int = 0
    private var nextRowId: Long = 1L

    fun seedItem(item: PlanItemV2Entity) {
        items[item.id] = item
    }

    fun seedOverride(record: PlanOverrideEntity) {
        overrides += record.copy(rowId = nextRowId++)
    }

    private fun noteWrite() {
        if (transactionDepth == 0) writesOutsideTransaction++
    }

    override suspend fun upsertPlanItems(items: List<PlanItemV2Entity>) {
        noteWrite()
        items.forEach { this.items[it.id] = it }
    }

    override suspend fun upsertPlanItem(item: PlanItemV2Entity) {
        noteWrite()
        items[item.id] = item
    }

    override suspend fun deleteAutoByTargetDate(targetId: String, planDateEpochDay: Long): Int =
        deleteWhere {
            it.targetId == targetId &&
                it.planDateEpochDay == planDateEpochDay &&
                it.isAutoPending()
        }

    override suspend fun deleteAutoByTargetDates(
        targetId: String,
        planDateEpochDays: List<Long>,
    ): Int = deleteWhere {
        it.targetId == targetId &&
            it.planDateEpochDay in planDateEpochDays &&
            it.isAutoPending()
    }

    override suspend fun deleteAutoByTargetRange(
        targetId: String,
        fromEpochDay: Long,
        toEpochDay: Long,
    ): Int = deleteWhere {
        it.targetId == targetId &&
            it.planDateEpochDay in fromEpochDay..toEpochDay &&
            it.isAutoPending()
    }

    override suspend fun updateDateAndTime(
        id: String,
        planDateEpochDay: Long,
        startMinute: Int,
        endMinute: Int,
    ): Int {
        noteWrite()
        val existing = items[id] ?: return 0
        items[id] = existing.copy(
            planDateEpochDay = planDateEpochDay,
            startMinute = startMinute,
            endMinute = endMinute,
        )
        return 1
    }

    override suspend fun updateDate(id: String, planDateEpochDay: Long): Int {
        noteWrite()
        val existing = items[id] ?: return 0
        items[id] = existing.copy(planDateEpochDay = planDateEpochDay)
        return 1
    }

    override suspend fun updateLocked(id: String, locked: Boolean): Int {
        noteWrite()
        val existing = items[id] ?: return 0
        items[id] = existing.copy(locked = locked)
        return 1
    }

    override suspend fun updateStatus(id: String, status: String): Int {
        noteWrite()
        val existing = items[id] ?: return 0
        items[id] = existing.copy(status = status)
        return 1
    }

    override suspend fun planForTargetDate(
        targetId: String,
        planDateEpochDay: Long,
    ): List<PlanItemV2Entity> = items.values
        .filter { it.targetId == targetId && it.planDateEpochDay == planDateEpochDay }
        .sortedWith(compareBy({ it.startMinute }, { it.sortKey }, { it.id }))

    override suspend fun planForTargetRange(
        targetId: String,
        fromEpochDay: Long,
        toEpochDay: Long,
    ): List<PlanItemV2Entity> = items.values
        .filter {
            it.targetId == targetId && it.planDateEpochDay in fromEpochDay..toEpochDay
        }
        .sortedWith(
            compareBy({ it.planDateEpochDay }, { it.startMinute }, { it.sortKey }, { it.id }),
        )

    override suspend fun planForTarget(targetId: String): List<PlanItemV2Entity> = items.values
        .filter { it.targetId == targetId }
        .sortedWith(
            compareBy({ it.planDateEpochDay }, { it.startMinute }, { it.sortKey }, { it.id }),
        )

    override suspend fun planForDate(planDateEpochDay: Long): List<PlanItemV2Entity> = items.values
        .filter { it.planDateEpochDay == planDateEpochDay }
        .sortedWith(compareBy({ it.targetId }, { it.startMinute }, { it.sortKey }, { it.id }))

    override suspend fun planForRange(
        fromEpochDay: Long,
        toEpochDay: Long,
    ): List<PlanItemV2Entity> = items.values
        .filter { it.planDateEpochDay in fromEpochDay..toEpochDay }
        .sortedWith(
            compareBy(
                { it.planDateEpochDay },
                { it.targetId },
                { it.startMinute },
                { it.sortKey },
                { it.id },
            ),
        )

    override suspend fun planById(id: String): PlanItemV2Entity? = items[id]

    override suspend fun deleteById(id: String): Int {
        noteWrite()
        return if (items.remove(id) != null) 1 else 0
    }

    override suspend fun deleteByIds(ids: List<String>): Int {
        noteWrite()
        var deleted = 0
        ids.forEach { if (items.remove(it) != null) deleted++ }
        return deleted
    }

    override suspend fun deleteForTarget(targetId: String): Int = deleteWhere {
        it.targetId == targetId
    }

    override suspend fun allForExport(): List<PlanItemV2Entity> = items.values.sortedWith(
        compareBy(
            { it.planDateEpochDay },
            { it.targetId },
            { it.startMinute },
            { it.sortKey },
            { it.id },
        ),
    )

    override suspend fun clear() {
        noteWrite()
        items.clear()
    }

    override suspend fun insertOverride(record: PlanOverrideEntity): Long {
        noteWrite()
        val rowId = if (record.rowId == 0L) nextRowId++ else record.rowId
        overrides += record.copy(rowId = rowId)
        return rowId
    }

    override suspend fun insertOverrides(records: List<PlanOverrideEntity>): List<Long> =
        records.map { insertOverride(it) }

    override suspend fun overridesForTarget(targetId: String): List<PlanOverrideEntity> =
        overrides
            .filter { it.targetId == targetId }
            .sortedWith(compareBy({ it.sequence }, { it.rowId }))

    override suspend fun overridesForSource(
        targetId: String,
        sourceId: String,
    ): List<PlanOverrideEntity> = overrides
        .filter { it.targetId == targetId && it.sourceId == sourceId }
        .sortedWith(compareBy({ it.sequence }, { it.rowId }))

    override suspend fun overridesForTargets(
        targetIds: List<String>,
    ): List<PlanOverrideEntity> = overrides
        .filter { it.targetId in targetIds }
        .sortedWith(compareBy({ it.targetId }, { it.sequence }, { it.rowId }))

    override suspend fun activeOverrides(): List<PlanOverrideEntity> = overrides
        .filter { it.undoneAt == null }
        .sortedWith(compareBy({ it.targetId }, { it.sequence }))

    override suspend fun overrideById(rowId: Long): PlanOverrideEntity? =
        overrides.firstOrNull { it.rowId == rowId }

    override suspend fun markOverrideUndone(rowId: Long, undoneAt: Long): Int {
        noteWrite()
        val index = overrides.indexOfFirst { it.rowId == rowId }
        if (index < 0) return 0
        overrides[index] = overrides[index].copy(undoneAt = undoneAt)
        return 1
    }

    override suspend fun deleteOverride(rowId: Long): Int {
        noteWrite()
        return if (overrides.removeAll { it.rowId == rowId }) 1 else 0
    }

    override suspend fun deleteOverridesForTarget(targetId: String): Int {
        noteWrite()
        val before = overrides.size
        overrides.removeAll { it.targetId == targetId }
        return before - overrides.size
    }

    override suspend fun clearOverrides() {
        noteWrite()
        overrides.clear()
    }

    private fun deleteWhere(predicate: (PlanItemV2Entity) -> Boolean): Int {
        noteWrite()
        val ids = items.values.filter(predicate).map { it.id }
        ids.forEach { items.remove(it) }
        return ids.size
    }

    private fun PlanItemV2Entity.isAutoPending(): Boolean =
        sourceType == PlanSourceType.AUTO.name && !locked && status != PlanItemStatus.DONE.name
}
