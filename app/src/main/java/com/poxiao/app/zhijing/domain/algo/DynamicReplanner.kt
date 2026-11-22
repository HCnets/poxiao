package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.plan.MinuteRange
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanSourceType
import java.time.LocalDate

/**
 * 动态重排器（纯算法，不依赖 Room / Android）。
 *
 * 约束：
 * 1. due 是硬约束，且 due 与 learning 互斥（同一卡到期后不再作为新卡学习排入）；
 * 2. 非 due 的自动项：单课程 ≤ [maxCourseShare]、新卡 ≤ [maxNewShare]，分母为当日容量；
 *    due / 锁定 / 手动项不受配额约束（但会占用剩余配额）；
 * 3. 多考试按 targetId 隔离；最近考试优先占用前排日期；
 * 4. 有界修复：每项最多移动 1 次、最多 [maxRepairRounds] 轮，固定排序保证确定性；
 * 5. replaceAutoPlan 只删 AUTO 且未锁定且未完成的项。
 *
 * 复杂度：设 C 为候选数、D 为日期数、W 为每日空档数。初次排程 O(D·C·W)；
 * 修复最多 3 轮，每轮 O(D·C·(W + log C))；整体对 500×7 规模为毫秒级。
 */
class DynamicReplanner(
    private val maxCourseShare: Double = 0.5,
    private val maxNewShare: Double = 0.4,
    private val maxRepairRounds: Int = 3,
    private val defaultDayStartMinute: Int = 8 * 60,
) {
    init {
        require(maxCourseShare in 0.0..1.0) { "maxCourseShare must be 0..1" }
        require(maxNewShare in 0.0..1.0) { "maxNewShare must be 0..1" }
        require(maxRepairRounds >= 0) { "maxRepairRounds must be >= 0" }
        require(defaultDayStartMinute in 0..1439) { "defaultDayStartMinute out of day" }
    }

    /** 一个待排的学习单元。same (targetId, cardId) 同时出现 due 与 learning 时 due 胜出。 */
    data class Candidate(
        val targetId: String,
        val cardId: String,
        val courseName: String,
        val minutes: Int,
        val isDue: Boolean = false,
        val isNew: Boolean = false,
        val priority: Double = 1.0,
        val kind: PlanItemKind = PlanItemKind.REVIEW,
        val reason: String = "",
    ) {
        init {
            require(targetId.isNotBlank()) { "targetId must not be blank" }
            require(cardId.isNotBlank()) { "cardId must not be blank" }
            require(minutes in 1..240) { "minutes must be 1..240" }
        }
    }

    /** 一天的容量。windows 为空时按 totalMinutes 生成一个默认窗口。 */
    data class DayCapacity(
        val date: LocalDate,
        val totalMinutes: Int,
        val windows: List<MinuteRange> = emptyList(),
    ) {
        init {
            require(totalMinutes >= 0) { "totalMinutes must be >= 0" }
        }

        /** 合并重叠窗口后的可用时间片。 */
        fun resolvedWindows(defaultStartMinute: Int = 8 * 60): List<MinuteRange> {
            if (windows.isNotEmpty()) {
                val sorted = windows.sortedBy { it.startMinute }
                val merged = mutableListOf<MinuteRange>()
                for (range in sorted) {
                    val last = merged.lastOrNull()
                    if (last != null && range.startMinute <= last.endMinute) {
                        if (range.endMinute > last.endMinute) {
                            merged[merged.lastIndex] = MinuteRange(last.startMinute, range.endMinute)
                        }
                    } else {
                        merged += range
                    }
                }
                return merged
            }
            if (totalMinutes <= 0) return emptyList()
            val start = if (totalMinutes <= 1440 - defaultStartMinute) {
                defaultStartMinute
            } else {
                (1440 - totalMinutes).coerceAtLeast(0)
            }
            val end = minOf(1440, start + totalMinutes)
            return if (end > start) listOf(MinuteRange(start, end)) else emptyList()
        }
    }

    data class Request(
        val startDate: LocalDate,
        val endDate: LocalDate,
        val capacities: List<DayCapacity>,
        val candidates: List<Candidate>,
        /** examDate 之前的日期才允许排该目标；缺省视为不受限。 */
        val examDates: Map<String, LocalDate> = emptyMap(),
        /** 已有计划：MANUAL / locked / DONE 会原样保留并占用容量。 */
        val existing: List<PlanItemV2> = emptyList(),
    ) {
        init {
            require(!endDate.isBefore(startDate)) { "endDate must not be before startDate" }
        }
    }

    data class ReplanResult(
        val items: List<PlanItemV2>,
        /** 被 replaceAutoPlan 语义删除的旧自动项 id。 */
        val removedIds: List<String>,
        val keptIds: List<String>,
        /** 因容量/配额未排入或被裁剪的候选 id（下一次重排会再尝试）。 */
        val deferredIds: List<String>,
        val overloadedDays: List<LocalDate>,
        val movedItemIds: List<String>,
        val repairRounds: Int,
    )

    data class Replacement(
        val items: List<PlanItemV2>,
        val removedIds: List<String>,
        val kept: List<PlanItemV2>,
    )

    fun replan(request: Request): ReplanResult {
        val capacityByDate = request.capacities
            .filter { !it.date.isBefore(request.startDate) && !it.date.isAfter(request.endDate) }
            .associateBy { it.date }
        val dates = capacityByDate.keys.sorted()
        val dayStates = LinkedHashMap<LocalDate, DayState>()
        dates.forEach { date -> dayStates[date] = DayState(capacityByDate.getValue(date)) }

        val kept = request.existing.filter { it.isFixedForReplan }.sortedWith(itemOrder)
        val keptIds = kept.map { it.id }.toSet()
        val keptKeys = kept.map { it.targetId to it.sourceId }.toSet()
        val removedIds = request.existing
            .filterNot { it.isFixedForReplan }
            .map { it.id }
            .distinct()
            .sorted()

        // 先登记固定项，它们占用的时间与容量不可被自动项覆盖。
        for (item in kept) {
            val day = dayStates[item.planDate] ?: continue
            reserveItem(day, item, isLearning = false, isNew = false)
        }
        dayStates.values.forEach { rebuildFreeSpans(it) }

        // due 与 learning 互斥：same target+card 只要有一份 due，learning 全部排除。
        val grouped = request.candidates.groupBy { it.targetId to it.cardId }
        val dueCandidates = grouped.values.mapNotNull { group ->
            val due = group.filter { it.isDue }
            due.minWithOrNull(dueOrder(request.examDates))
        }
        val dueKeys = dueCandidates.map { it.targetId to it.cardId }.toSet()
        val learningCandidates = grouped.values.mapNotNull { group ->
            val first = group.firstOrNull() ?: return@mapNotNull null
            if ((first.targetId to first.cardId) in dueKeys) null
            else group.minWithOrNull(candidateOrder)
        }

        val targetOrder = request.candidates
            .map { it.targetId }
            .distinct()
            .sortedWith(
                compareBy<String> { targetId -> request.examDates[targetId] ?: LocalDate.MAX }
                    .thenBy { it },
            )

        fun examAllows(targetId: String, date: LocalDate): Boolean {
            val examDate = request.examDates[targetId] ?: return true
            return date.isBefore(examDate)
        }

        val generatedIds = mutableSetOf<String>()
        val newIds = mutableSetOf<String>()
        var sortKey = 0L

        fun createItem(
            candidate: Candidate,
            day: DayState,
            range: MinuteRange,
            isDue: Boolean,
        ): PlanItemV2 {
            val item = PlanItemV2(
                id = PlanItemV2.stableId(candidate.targetId, candidate.cardId),
                targetId = candidate.targetId,
                sourceId = candidate.cardId,
                planDate = day.capacity.date,
                startMinute = range.startMinute,
                endMinute = range.endMinute,
                locked = false,
                sourceType = PlanSourceType.AUTO,
                originDate = day.capacity.date,
                sortKey = sortKey++,
                courseName = candidate.courseName,
                kind = candidate.kind,
                status = PlanItemStatus.PENDING,
                reason = candidate.reason,
                priority = candidate.priority,
            )
            generatedIds += item.id
            if (candidate.isNew) newIds += item.id
            reserveItem(day, item, isLearning = !isDue, isNew = candidate.isNew)
            if (isDue && day.usedMinutes > day.totalMinutes) day.overloaded = true
            return item
        }

        // 到期卡：硬约束，放到最早允许的日期；容量不够也排，并标记超载。
        for (candidate in dueCandidates.sortedWith(dueOrder(request.examDates))) {
            val key = candidate.targetId to candidate.cardId
            val id = PlanItemV2.stableId(candidate.targetId, candidate.cardId)
            if (id in keptIds || key in keptKeys) continue
            val date = dates.firstOrNull { examAllows(candidate.targetId, it) } ?: continue
            val day = dayStates.getValue(date)
            val range = allocateSpan(day, candidate.minutes) ?: fallbackSpan(day, candidate.minutes)
            createItem(candidate, day, range, isDue = true)
        }

        // 学习卡：按天填满；多考试时最近考试优先。
        for (date in dates) {
            val day = dayStates.getValue(date)
            for (targetId in targetOrder) {
                if (!examAllows(targetId, date)) continue
                val targetCandidates = learningCandidates
                    .filter { it.targetId == targetId }
                    .sortedWith(candidateOrder)
                for (candidate in targetCandidates) {
                    val key = candidate.targetId to candidate.cardId
                    val id = PlanItemV2.stableId(candidate.targetId, candidate.cardId)
                    if (id in generatedIds || id in keptIds || key in keptKeys) continue
                    if (day.usedMinutes + candidate.minutes > day.totalMinutes) continue
                    val range = allocateSpan(day, candidate.minutes) ?: continue
                    createItem(candidate, day, range, isDue = false)
                }
            }
        }

        // 有界修复：每项最多移动 1 次，最多 maxRepairRounds 轮。
        val movedIds = linkedSetOf<String>()
        var rounds = 0
        var movedAny = true
        var round = 0
        while (round < maxRepairRounds && movedAny) {
            round++
            rounds = round
            movedAny = false
            for (date in dates) {
                val day = dayStates.getValue(date)
                val capacityMoved = repairCapacity(day, dates, dayStates, request.examDates, movedIds)
                val newMoved = repairNewShare(day, dates, dayStates, request.examDates, movedIds)
                val courseMoved = repairCourseShare(day, dates, dayStates, request.examDates, movedIds)
                if (capacityMoved + newMoved + courseMoved > 0) movedAny = true
            }
        }

        // 兜底：把仍然超出容量/配额的自动学习项移出计划（deferred），
        // 保证 due/locked 之外的配额硬约束成立。
        for (date in dates) {
            trimDay(dayStates.getValue(date))
        }

        val generatedItems = dayStates.values.flatMap { day ->
            day.items.filter { it.id !in keptIds }
        }
        val allItems = (kept + generatedItems).distinctBy { it.id }.sortedWith(itemOrder)
        val outputIds = allItems.map { it.id }.toSet()
        val deferredIds = request.candidates
            .map { PlanItemV2.stableId(it.targetId, it.cardId) }
            .distinct()
            .filter { it !in outputIds }
            .sorted()
        val overloadedDays = dayStates.values
            .filter { it.overloaded || it.usedMinutes > it.totalMinutes }
            .map { it.capacity.date }
            .sorted()

        return ReplanResult(
            items = allItems,
            removedIds = removedIds,
            keptIds = kept.map { it.id }.sorted(),
            deferredIds = deferredIds,
            overloadedDays = overloadedDays,
            movedItemIds = movedIds.sorted(),
            repairRounds = rounds,
        )
    }

    /**
     * 只删 AUTO 且未锁定且未完成的旧项；保留 MANUAL / locked / DONE。
     * generated 中与保留项同 (targetId, sourceId) 的项会被去重丢弃。
     */
    fun replaceAutoPlan(
        existing: List<PlanItemV2>,
        generated: List<PlanItemV2>,
    ): Replacement {
        val kept = existing.filter { it.isFixedForReplan }.sortedWith(itemOrder)
        val keptIds = kept.map { it.id }.toSet()
        val keptKeys = kept.map { it.targetId to it.sourceId }.toSet()
        val removedIds = existing
            .filterNot { it.isFixedForReplan }
            .map { it.id }
            .distinct()
            .sorted()
        val added = generated
            .filter { it.id !in keptIds && (it.targetId to it.sourceId) !in keptKeys }
            .sortedWith(itemOrder)
        val merged = (kept + added).distinctBy { it.id }.sortedWith(itemOrder)
        return Replacement(items = merged, removedIds = removedIds, kept = kept)
    }

    // ---------------------------------------------------------------------
    // 内部状态与辅助
    // ---------------------------------------------------------------------

    private class DayState(val capacity: DayCapacity) {
        val date: LocalDate get() = capacity.date
        val totalMinutes: Int get() = capacity.totalMinutes

        var usedMinutes: Int = 0
        val courseMinutes: MutableMap<String, Int> = mutableMapOf()
        val learningCourseMinutes: MutableMap<String, Int> = mutableMapOf()
        var learningNewMinutes: Int = 0
        val newItemIds: MutableSet<String> = mutableSetOf()

        val items: MutableList<PlanItemV2> = mutableListOf()
        val learningItems: MutableList<PlanItemV2> = mutableListOf()
        var freeSpans: MutableList<MinuteRange> = mutableListOf()
        var overloaded: Boolean = false
    }

    private val itemOrder: Comparator<PlanItemV2> =
        compareBy<PlanItemV2> { it.planDate }
            .thenBy { it.startMinute }
            .thenBy { it.sortKey }
            .thenBy { it.id }

    private val candidateOrder: Comparator<Candidate> =
        compareByDescending<Candidate> { it.priority }
            .thenBy { it.isNew }
            .thenBy { it.courseName }
            .thenBy { it.cardId }

    private val moveOrder: Comparator<PlanItemV2> =
        compareBy<PlanItemV2> { it.priority }
            .thenByDescending { it.startMinute }
            .thenBy { it.id }

    private fun dueOrder(examDates: Map<String, LocalDate>): Comparator<Candidate> =
        compareBy<Candidate> { examDates[it.targetId] ?: LocalDate.MAX }
            .thenByDescending { it.priority }
            .thenBy { it.targetId }
            .thenBy { it.cardId }

    private fun reserveItem(
        day: DayState,
        item: PlanItemV2,
        isLearning: Boolean,
        isNew: Boolean,
    ) {
        if (day.items.any { it.id == item.id }) return
        day.items += item
        day.usedMinutes += item.minutes
        day.courseMinutes[item.courseName] =
            (day.courseMinutes[item.courseName] ?: 0) + item.minutes
        if (isLearning) {
            day.learningItems += item
            day.learningCourseMinutes[item.courseName] =
                (day.learningCourseMinutes[item.courseName] ?: 0) + item.minutes
            if (isNew) {
                day.learningNewMinutes += item.minutes
                day.newItemIds += item.id
            }
        }
    }

    private fun removeGeneratedItem(day: DayState, item: PlanItemV2) {
        if (!day.items.remove(item)) return
        day.usedMinutes -= item.minutes
        decrement(day.courseMinutes, item.courseName, item.minutes)
        if (day.learningItems.remove(item)) {
            decrement(day.learningCourseMinutes, item.courseName, item.minutes)
            if (day.newItemIds.remove(item.id)) {
                day.learningNewMinutes -= item.minutes
            }
        }
    }

    private fun decrement(map: MutableMap<String, Int>, key: String, value: Int) {
        val next = (map[key] ?: 0) - value
        if (next > 0) map[key] = next else map.remove(key)
    }

    private fun allocateSpan(day: DayState, minutes: Int): MinuteRange? {
        if (minutes <= 0) return null
        val index = day.freeSpans.indexOfFirst { it.minutes >= minutes }
        if (index < 0) return null
        val span = day.freeSpans.removeAt(index)
        val placed = MinuteRange(span.startMinute, span.startMinute + minutes)
        if (placed.endMinute < span.endMinute) {
            day.freeSpans.add(index, MinuteRange(placed.endMinute, span.endMinute))
        }
        return placed
    }

    private fun fallbackSpan(day: DayState, minutes: Int): MinuteRange {
        day.overloaded = true
        val start = (1440 - minutes).coerceIn(0, 1439)
        return MinuteRange(start, start + minutes)
    }

    private fun rebuildFreeSpans(day: DayState) {
        val windows = day.capacity.resolvedWindows(defaultDayStartMinute)
        val occupied = day.items.map { MinuteRange(it.startMinute, it.endMinute) }
        day.freeSpans = subtract(windows, occupied).toMutableList()
    }

    private fun subtract(
        windows: List<MinuteRange>,
        occupiedInput: List<MinuteRange>,
    ): List<MinuteRange> {
        val occupied = occupiedInput.sortedBy { it.startMinute }
        val result = mutableListOf<MinuteRange>()
        for (window in windows.sortedBy { it.startMinute }) {
            var cursor = window.startMinute
            for (block in occupied) {
                if (block.endMinute <= cursor) continue
                if (block.startMinute >= window.endMinute) break
                if (block.startMinute > cursor) {
                    result += MinuteRange(cursor, minOf(block.startMinute, window.endMinute))
                }
                cursor = maxOf(cursor, minOf(block.endMinute, window.endMinute))
                if (cursor >= window.endMinute) break
            }
            if (cursor < window.endMinute) {
                result += MinuteRange(cursor, window.endMinute)
            }
        }
        return result
    }

    private fun newQuota(day: DayState): Int =
        maxOf(0, (day.totalMinutes * maxNewShare).toInt())

    private fun courseQuota(day: DayState): Int =
        maxOf(0, (day.totalMinutes * maxCourseShare).toInt())

    private fun allowedLearningForCourse(day: DayState, course: String): Int {
        val learning = day.learningCourseMinutes[course] ?: 0
        val fixedAndDue = (day.courseMinutes[course] ?: 0) - learning
        return maxOf(0, courseQuota(day) - fixedAndDue)
    }

    private fun repairCapacity(
        day: DayState,
        dates: List<LocalDate>,
        dayStates: Map<LocalDate, DayState>,
        examDates: Map<String, LocalDate>,
        movedIds: MutableSet<String>,
    ): Int {
        if (day.usedMinutes <= day.totalMinutes) return 0
        var moved = 0
        val candidates = day.learningItems
            .filter { it.id !in movedIds }
            .sortedWith(moveOrder)
        for (item in candidates) {
            if (day.usedMinutes <= day.totalMinutes) break
            if (tryMove(item, day, dates, dayStates, examDates, movedIds)) moved++
        }
        return moved
    }

    private fun repairNewShare(
        day: DayState,
        dates: List<LocalDate>,
        dayStates: Map<LocalDate, DayState>,
        examDates: Map<String, LocalDate>,
        movedIds: MutableSet<String>,
    ): Int {
        val quota = newQuota(day)
        if (day.learningNewMinutes <= quota) return 0
        var moved = 0
        val candidates = day.learningItems
            .filter { it.id in day.newItemIds && it.id !in movedIds }
            .sortedWith(moveOrder)
        for (item in candidates) {
            if (day.learningNewMinutes <= quota) break
            if (tryMove(item, day, dates, dayStates, examDates, movedIds)) moved++
        }
        return moved
    }

    private fun repairCourseShare(
        day: DayState,
        dates: List<LocalDate>,
        dayStates: Map<LocalDate, DayState>,
        examDates: Map<String, LocalDate>,
        movedIds: MutableSet<String>,
    ): Int {
        if (day.learningCourseMinutes.isEmpty()) return 0
        var moved = 0
        val courses = day.learningCourseMinutes.keys.sorted()
        for (course in courses) {
            val allowed = allowedLearningForCourse(day, course)
            if ((day.learningCourseMinutes[course] ?: 0) <= allowed) continue
            val candidates = day.learningItems
                .filter { it.courseName == course && it.id !in movedIds }
                .sortedWith(moveOrder)
            for (item in candidates) {
                if ((day.learningCourseMinutes[course] ?: 0) <= allowed) break
                if (tryMove(item, day, dates, dayStates, examDates, movedIds)) moved++
            }
        }
        return moved
    }

    private fun tryMove(
        item: PlanItemV2,
        fromDay: DayState,
        dates: List<LocalDate>,
        dayStates: Map<LocalDate, DayState>,
        examDates: Map<String, LocalDate>,
        movedIds: MutableSet<String>,
    ): Boolean {
        if (item.id in movedIds) return false
        if (!fromDay.learningItems.any { it.id == item.id }) return false
        val fromIndex = dates.indexOf(fromDay.date)
        if (fromIndex < 0) return false

        for (index in fromIndex + 1 until dates.size) {
            val targetDate = dates[index]
            val examDate = examDates[item.targetId]
            if (examDate != null && !targetDate.isBefore(examDate)) continue
            val target = dayStates.getValue(targetDate)

            if (target.usedMinutes + item.minutes > target.totalMinutes) continue
            if (target.items.any { it.id == item.id }) continue
            val wasNew = item.id in fromDay.newItemIds
            if (wasNew && target.learningNewMinutes + item.minutes > newQuota(target)) {
                continue
            }
            val allowedCourse = allowedLearningForCourse(target, item.courseName)
            val usedCourse = target.learningCourseMinutes[item.courseName] ?: 0
            if (usedCourse + item.minutes > allowedCourse) continue

            val range = allocateSpan(target, item.minutes) ?: continue
            removeGeneratedItem(fromDay, item)
            val movedItem = item.copy(
                planDate = targetDate,
                startMinute = range.startMinute,
                endMinute = range.startMinute + item.minutes,
            )
            reserveItem(target, movedItem, isLearning = true, isNew = wasNew)
            movedIds += item.id
            rebuildFreeSpans(fromDay)
            rebuildFreeSpans(target)
            return true
        }
        return false
    }

    /**
     * 修复后仍有超配额项时直接移出计划（deferred）。
     * 只处理 AUTO 学习项；due / locked / MANUAL / DONE 不动。
     */
    private fun trimDay(day: DayState) {
        var changed = true
        while (changed) {
            changed = false

            if (day.usedMinutes > day.totalMinutes) {
                val item = day.learningItems.minWithOrNull(moveOrder) ?: break
                removeGeneratedItem(day, item)
                changed = true
                continue
            }

            val quota = newQuota(day)
            if (day.learningNewMinutes > quota) {
                val item = day.learningItems
                    .filter { it.id in day.newItemIds }
                    .minWithOrNull(moveOrder)
                    ?: break
                removeGeneratedItem(day, item)
                changed = true
                continue
            }

            val violatingCourse = day.learningCourseMinutes.keys.sorted().firstOrNull { course ->
                (day.learningCourseMinutes[course] ?: 0) > allowedLearningForCourse(day, course)
            }
            if (violatingCourse != null) {
                val item = day.learningItems
                    .filter { it.courseName == violatingCourse }
                    .minWithOrNull(moveOrder)
                    ?: break
                removeGeneratedItem(day, item)
                changed = true
            }
        }
        rebuildFreeSpans(day)
    }

    companion object {
        /** 把 [StudyGapCalculator.StudyGap] 转成重排容量；无空档返回 null。 */
        fun dayCapacityFrom(gaps: List<StudyGapCalculator.StudyGap>): DayCapacity? {
            val date = gaps.firstOrNull()?.date ?: return null
            return DayCapacity(
                date = date,
                totalMinutes = gaps.sumOf { it.usableMinutes },
                windows = gaps.map { MinuteRange(it.startMinute, it.endMinute) },
            )
        }

        fun dayCapacitiesFrom(
            gapsByDate: Map<LocalDate, List<StudyGapCalculator.StudyGap>>,
        ): List<DayCapacity> = gapsByDate.keys.sorted().mapNotNull { date ->
            dayCapacityFrom(gapsByDate.getValue(date))
        }
    }
}
