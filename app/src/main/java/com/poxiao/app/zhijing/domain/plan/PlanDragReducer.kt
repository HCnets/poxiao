package com.poxiao.app.zhijing.domain.plan

import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import java.time.LocalDate

/**
 * 拖拽状态机（纯逻辑，不含 Compose）。
 *
 * 典型流转：
 * Idle -> StartDrag -> Dragging -> Hover -> MoveToDay
 *      -> DropConfirm --ConfirmDrop--> Idle
 *      -> Overloaded --ConfirmOverload--> Idle
 *
 * MoveToDay 只计算并预览落点，不直接改数据；确认后再输出 ItemMoved 事件，
 * 由 UI 层持久化 [PlanDragResult.snapshot] 并调用 DAO。
 */
sealed interface PlanDragState {
    data object Idle : PlanDragState

    data class Dragging(
        val itemId: String,
        val fromDate: LocalDate,
        val fromStartMinute: Int,
    ) : PlanDragState

    data class Hover(
        val itemId: String,
        val fromDate: LocalDate,
        val fromStartMinute: Int,
        val targetDate: LocalDate,
        val targetStartMinute: Int?,
    ) : PlanDragState

    data class DropConfirm(val pending: PendingDrop) : PlanDragState

    data class Overloaded(
        val pending: PendingDrop,
        val overflowMinutes: Int,
    ) : PlanDragState
}

/** 待确认的移动。 */
data class PendingDrop(
    val itemId: String,
    val targetId: String,
    val sourceId: String,
    val fromDate: LocalDate,
    val fromStartMinute: Int,
    val toDate: LocalDate,
    val toStartMinute: Int,
    val minutes: Int,
    val overloaded: Boolean,
)

sealed interface PlanDragAction {
    data class StartDrag(val itemId: String) : PlanDragAction

    data class Hover(
        val targetDate: LocalDate,
        val targetStartMinute: Int? = null,
    ) : PlanDragAction

    data class MoveToDay(
        val itemId: String,
        val targetDate: LocalDate,
        val targetStartMinute: Int? = null,
    ) : PlanDragAction

    data class Lock(val itemId: String) : PlanDragAction

    data object Undo : PlanDragAction

    data object ConfirmOverload : PlanDragAction

    /** 普通落点确认（与 ConfirmOverload 区分，避免误确认超载）。 */
    data object ConfirmDrop : PlanDragAction

    data object Cancel : PlanDragAction
}

sealed interface PlanDragEvent {
    data class DragStarted(val itemId: String) : PlanDragEvent

    data class HoverChanged(
        val itemId: String,
        val targetDate: LocalDate,
        val targetStartMinute: Int?,
    ) : PlanDragEvent

    data class MovePreviewed(val pending: PendingDrop) : PlanDragEvent

    data class OverloadDetected(
        val pending: PendingDrop,
        val overflowMinutes: Int,
    ) : PlanDragEvent

    data class ItemMoved(
        val item: PlanItemV2,
        val override: PlanOverride,
        val overloaded: Boolean,
    ) : PlanDragEvent

    data class ItemLocked(val item: PlanItemV2) : PlanDragEvent

    data class MoveUndone(val item: PlanItemV2, val override: PlanOverride) : PlanDragEvent

    data class Rejected(val reason: String) : PlanDragEvent

    data object Cancelled : PlanDragEvent
}

/**
 * reducer 的快照：包含当前所有计划项、每日容量与历史 override。
 * UI 只读这个快照渲染；reducer 返回新快照，UI 再落库。
 */
data class PlanDragSnapshot(
    val items: Map<String, PlanItemV2> = emptyMap(),
    val capacityByDate: Map<LocalDate, Int> = emptyMap(),
    val overrides: List<PlanOverride> = emptyList(),
    val nowMillis: Long = 0L,
)

data class PlanDragResult(
    val state: PlanDragState,
    val events: List<PlanDragEvent>,
    val snapshot: PlanDragSnapshot,
)

class PlanDragReducer {

    fun reduce(
        state: PlanDragState,
        action: PlanDragAction,
        snapshot: PlanDragSnapshot,
    ): PlanDragResult = when (action) {
        is PlanDragAction.StartDrag -> startDrag(state, action, snapshot)
        is PlanDragAction.Hover -> hover(state, action, snapshot)
        is PlanDragAction.MoveToDay -> moveToDay(action, snapshot)
        is PlanDragAction.Lock -> lock(action, snapshot)
        PlanDragAction.Undo -> undo(snapshot)
        PlanDragAction.ConfirmOverload -> confirm(state, snapshot, allowOverload = true)
        PlanDragAction.ConfirmDrop -> confirm(state, snapshot, allowOverload = false)
        PlanDragAction.Cancel -> PlanDragResult(
            state = PlanDragState.Idle,
            events = listOf(PlanDragEvent.Cancelled),
            snapshot = snapshot,
        )
    }

    private fun startDrag(
        state: PlanDragState,
        action: PlanDragAction.StartDrag,
        snapshot: PlanDragSnapshot,
    ): PlanDragResult {
        val item = snapshot.items[action.itemId]
            ?: return rejected(state, snapshot, "计划项不存在")
        if (item.locked) return rejected(state, snapshot, "已锁定的计划项不能拖动")
        if (item.status == PlanItemStatus.DONE) {
            return rejected(state, snapshot, "已完成的计划项不能拖动")
        }
        return PlanDragResult(
            state = PlanDragState.Dragging(
                itemId = item.id,
                fromDate = item.planDate,
                fromStartMinute = item.startMinute,
            ),
            events = listOf(PlanDragEvent.DragStarted(item.id)),
            snapshot = snapshot,
        )
    }

    private fun hover(
        state: PlanDragState,
        action: PlanDragAction.Hover,
        snapshot: PlanDragSnapshot,
    ): PlanDragResult {
        val itemId = when (state) {
            is PlanDragState.Dragging -> state.itemId
            is PlanDragState.Hover -> state.itemId
            else -> return rejected(state, snapshot, "请先开始拖拽")
        }
        val item = snapshot.items[itemId]
            ?: return rejected(state, snapshot, "计划项不存在")
        return PlanDragResult(
            state = PlanDragState.Hover(
                itemId = item.id,
                fromDate = item.planDate,
                fromStartMinute = item.startMinute,
                targetDate = action.targetDate,
                targetStartMinute = action.targetStartMinute,
            ),
            events = listOf(
                PlanDragEvent.HoverChanged(
                    itemId = item.id,
                    targetDate = action.targetDate,
                    targetStartMinute = action.targetStartMinute,
                ),
            ),
            snapshot = snapshot,
        )
    }

    private fun moveToDay(
        action: PlanDragAction.MoveToDay,
        snapshot: PlanDragSnapshot,
    ): PlanDragResult {
        val item = snapshot.items[action.itemId]
            ?: return rejected(PlanDragState.Idle, snapshot, "计划项不存在")
        if (item.locked) return rejected(PlanDragState.Idle, snapshot, "已锁定的计划项不能移动")
        if (item.status == PlanItemStatus.DONE) {
            return rejected(PlanDragState.Idle, snapshot, "已完成的计划项不能移动")
        }
        if (item.status == PlanItemStatus.SKIPPED) {
            return rejected(PlanDragState.Idle, snapshot, "已跳过的计划项不能移动")
        }

        val targetStart = action.targetStartMinute ?: item.startMinute
        if (targetStart !in 0..(1440 - item.minutes)) {
            return rejected(PlanDragState.Idle, snapshot, "目标开始时间超出当天")
        }
        if (action.targetDate == item.planDate && targetStart == item.startMinute) {
            return rejected(PlanDragState.Idle, snapshot, "位置没有变化")
        }
        // 容量未知时按"足够大"处理，避免 UI 尚未加载容量就完全无法拖动。
        val capacity = snapshot.capacityByDate[action.targetDate] ?: Int.MAX_VALUE

        val usedOnTarget = snapshot.items.values
            .filter { it.planDate == action.targetDate && it.id != item.id && it.status != PlanItemStatus.SKIPPED }
            .sumOf { it.minutes }
        val overflow = usedOnTarget + item.minutes - capacity
        val overloaded = overflow > 0

        val pending = PendingDrop(
            itemId = item.id,
            targetId = item.targetId,
            sourceId = item.sourceId,
            fromDate = item.planDate,
            fromStartMinute = item.startMinute,
            toDate = action.targetDate,
            toStartMinute = targetStart,
            minutes = item.minutes,
            overloaded = overloaded,
        )

        return if (overloaded) {
            PlanDragResult(
                state = PlanDragState.Overloaded(pending, overflow),
                events = listOf(PlanDragEvent.OverloadDetected(pending, overflow)),
                snapshot = snapshot,
            )
        } else {
            PlanDragResult(
                state = PlanDragState.DropConfirm(pending),
                events = listOf(PlanDragEvent.MovePreviewed(pending)),
                snapshot = snapshot,
            )
        }
    }

    private fun confirm(
        state: PlanDragState,
        snapshot: PlanDragSnapshot,
        allowOverload: Boolean,
    ): PlanDragResult {
        val pending = when (state) {
            is PlanDragState.DropConfirm -> {
                if (allowOverload) return rejected(state, snapshot, "当前没有超载需要确认")
                state.pending
            }
            is PlanDragState.Overloaded -> {
                if (!allowOverload) return rejected(state, snapshot, "目标日超载，请使用 ConfirmOverload")
                state.pending
            }
            else -> return rejected(state, snapshot, "没有待确认的移动")
        }
        val item = snapshot.items[pending.itemId]
            ?: return rejected(state, snapshot, "计划项不存在")

        val moved = item.copy(
            planDate = pending.toDate,
            startMinute = pending.toStartMinute,
            endMinute = pending.toStartMinute + pending.minutes,
        )
        val sequence = (snapshot.overrides.maxOfOrNull { it.sequence } ?: 0L) + 1L
        val override = PlanOverride(
            targetId = item.targetId,
            sourceId = item.sourceId,
            fromDate = pending.fromDate,
            toDate = pending.toDate,
            fromStartMinute = pending.fromStartMinute,
            toStartMinute = pending.toStartMinute,
            sequence = sequence,
            undoneAt = null,
        )
        val newSnapshot = snapshot.copy(
            items = snapshot.items + (moved.id to moved),
            overrides = snapshot.overrides + override,
        )
        return PlanDragResult(
            state = PlanDragState.Idle,
            events = listOf(
                PlanDragEvent.ItemMoved(
                    item = moved,
                    override = override,
                    overloaded = pending.overloaded,
                ),
            ),
            snapshot = newSnapshot,
        )
    }

    private fun lock(
        action: PlanDragAction.Lock,
        snapshot: PlanDragSnapshot,
    ): PlanDragResult {
        val item = snapshot.items[action.itemId]
            ?: return rejected(PlanDragState.Idle, snapshot, "计划项不存在")
        if (item.locked) {
            return PlanDragResult(
                state = PlanDragState.Idle,
                events = listOf(PlanDragEvent.ItemLocked(item)),
                snapshot = snapshot,
            )
        }
        val locked = item.copy(locked = true)
        return PlanDragResult(
            state = PlanDragState.Idle,
            events = listOf(PlanDragEvent.ItemLocked(locked)),
            snapshot = snapshot.copy(items = snapshot.items + (locked.id to locked)),
        )
    }

    private fun undo(snapshot: PlanDragSnapshot): PlanDragResult {
        val active = snapshot.overrides
            .filter { it.undoneAt == null }
            .sortedByDescending { it.sequence }
        for (override in active) {
            val item = snapshot.items[override.planItemId] ?: continue
            val minutes = item.minutes
            val restoredStart = override.fromStartMinute.coerceIn(0, 1440 - minutes)
            val restored = item.copy(
                planDate = override.fromDate,
                startMinute = restoredStart,
                endMinute = restoredStart + minutes,
            )
            val undone = override.copy(undoneAt = snapshot.nowMillis)
            val overrides = snapshot.overrides.toMutableList()
            val index = overrides.indexOfFirst {
                it.sequence == override.sequence &&
                    it.targetId == override.targetId &&
                    it.sourceId == override.sourceId &&
                    it.undoneAt == null
            }
            if (index >= 0) overrides[index] = undone
            return PlanDragResult(
                state = PlanDragState.Idle,
                events = listOf(PlanDragEvent.MoveUndone(restored, undone)),
                snapshot = snapshot.copy(
                    items = snapshot.items + (restored.id to restored),
                    overrides = overrides,
                ),
            )
        }
        return rejected(PlanDragState.Idle, snapshot, "没有可撤销的移动")
    }

    private fun rejected(
        state: PlanDragState,
        snapshot: PlanDragSnapshot,
        reason: String,
    ): PlanDragResult = PlanDragResult(
        state = state,
        events = listOf(PlanDragEvent.Rejected(reason)),
        snapshot = snapshot,
    )
}
