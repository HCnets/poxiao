package com.poxiao.app.zhijing.domain.plan

import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import java.time.LocalDate

/**
 * 一次重排/保存前后的计划差异。
 *
 * 纯不可变数据，不依赖 Room / Compose：
 * - [moved] 只记录 id 不变且日期或开始分钟发生变化的项；
 * - [added]/[removed] 记录稳定 id 的增删；
 * - [keptMinutes] 是位置未变项的分钟数；
 * - [overloadedDays] 用保存后的计划与当日容量比较；
 * - 所有列表按固定顺序排序，同一输入（即使顺序打乱）必得同一结果。
 *
 * 每次 replan / save 都产出一份，UI 用它渲染“本次调整”卡片。
 */
data class PlanDiff(
    val moved: List<MovedItem> = emptyList(),
    val addedItemCount: Int = 0,
    val addedMinutes: Int = 0,
    val removedItemCount: Int = 0,
    val removedMinutes: Int = 0,
    val keptItemCount: Int = 0,
    val keptMinutes: Int = 0,
    val overloadedDays: List<OverloadedDay> = emptyList(),
    /** 因容量/配额未排入、留待下次重排的候选数。 */
    val deferredCount: Int = 0,
    /** 触发本次差异的操作说明（例如“按空档重排”）。 */
    val reason: String = "",
) {
    /** 被移动的计划项。 */
    data class MovedItem(
        val itemId: String,
        val targetId: String,
        val sourceId: String,
        val courseName: String,
        val fromDate: LocalDate,
        val toDate: LocalDate,
        val fromStartMinute: Int,
        val toStartMinute: Int,
        val minutes: Int,
        val reason: String,
    ) {
        init {
            require(itemId.isNotBlank()) { "itemId must not be blank" }
            require(minutes > 0) { "minutes must be > 0" }
        }
    }

    /** 保存后仍超出容量的日期。 */
    data class OverloadedDay(
        val date: LocalDate,
        val plannedMinutes: Int,
        val capacityMinutes: Int,
    ) {
        val overflowMinutes: Int get() = (plannedMinutes - capacityMinutes).coerceAtLeast(0)
    }

    val movedMinutes: Int get() = moved.sumOf { it.minutes }

    val movedItemCount: Int get() = moved.size

    val hasChanges: Boolean
        get() = moved.isNotEmpty() ||
            addedItemCount > 0 ||
            removedItemCount > 0 ||
            deferredCount > 0

    val isEmpty: Boolean
        get() = !hasChanges && overloadedDays.isEmpty()

    companion object {
        /**
         * 计算 [before] -> [after] 的差异。
         *
         * @param capacityByDate 保存后的每日容量；为空时不做超载判断。
         * @param reason 操作说明，写入 [PlanDiff.reason]。
         * @param deferredCount 重排未排入的候选数。
         */
        fun compute(
            before: List<PlanItemV2>,
            after: List<PlanItemV2>,
            capacityByDate: Map<LocalDate, Int> = emptyMap(),
            reason: String = "",
            deferredCount: Int = 0,
        ): PlanDiff {
            val beforeById = before.associateBy { it.id }
            val afterById = after.associateBy { it.id }

            val moved = afterById.values.mapNotNull { item ->
                val previous = beforeById[item.id] ?: return@mapNotNull null
                if (previous.planDate == item.planDate &&
                    previous.startMinute == item.startMinute
                ) {
                    return@mapNotNull null
                }
                MovedItem(
                    itemId = item.id,
                    targetId = item.targetId,
                    sourceId = item.sourceId,
                    courseName = item.courseName,
                    fromDate = previous.planDate,
                    toDate = item.planDate,
                    fromStartMinute = previous.startMinute,
                    toStartMinute = item.startMinute,
                    minutes = item.minutes,
                    reason = item.reason.ifBlank { "按空档重新安排" },
                )
            }.sortedWith(
                compareBy<MovedItem> { it.fromDate }
                    .thenBy { it.fromStartMinute }
                    .thenBy { it.itemId },
            )
            val movedIds = moved.mapTo(mutableSetOf()) { it.itemId }

            val added = afterById.values.filter { it.id !in beforeById }
            val removed = beforeById.values.filter { it.id !in afterById }
            val kept = afterById.values.filter {
                it.id in beforeById && it.id !in movedIds
            }

            val plannedByDate = after
                .filter { it.status != PlanItemStatus.SKIPPED }
                .groupBy { it.planDate }
                .mapValues { (_, items) -> items.sumOf { it.minutes } }
            val overloadedDays = capacityByDate.keys
                .sorted()
                .mapNotNull { date ->
                    val planned = plannedByDate[date] ?: 0
                    val capacity = capacityByDate.getValue(date)
                    if (planned <= capacity) {
                        null
                    } else {
                        OverloadedDay(
                            date = date,
                            plannedMinutes = planned,
                            capacityMinutes = capacity,
                        )
                    }
                }

            return PlanDiff(
                moved = moved,
                addedItemCount = added.size,
                addedMinutes = added.sumOf { it.minutes },
                removedItemCount = removed.size,
                removedMinutes = removed.sumOf { it.minutes },
                keptItemCount = kept.size,
                keptMinutes = kept.sumOf { it.minutes },
                overloadedDays = overloadedDays,
                deferredCount = deferredCount,
                reason = reason,
            )
        }

        /** 完全无变化时用于“保存后仍产出一份差异”的显式结果。 */
        fun unchanged(reason: String = ""): PlanDiff = PlanDiff(reason = reason)
    }
}
