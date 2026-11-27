package com.poxiao.app.zhijing.ui.plan

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
import com.poxiao.app.zhijing.data.repository.RoomPlanBoardRepository
import com.poxiao.app.zhijing.domain.algo.DynamicReplanner
import com.poxiao.app.zhijing.domain.algo.StudyGapCalculator
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.plan.BusyBlock
import com.poxiao.app.zhijing.domain.plan.PlanDiff
import com.poxiao.app.zhijing.domain.plan.PlanDragAction
import com.poxiao.app.zhijing.domain.plan.PlanDragEvent
import com.poxiao.app.zhijing.domain.plan.PlanDragReducer
import com.poxiao.app.zhijing.domain.plan.PlanDragResult
import com.poxiao.app.zhijing.domain.plan.PlanDragSnapshot
import com.poxiao.app.zhijing.domain.plan.PlanDragState
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanOverride
import com.poxiao.app.zhijing.domain.plan.PlanSourceType
import com.poxiao.app.zhijing.integration.ScheduleBridge
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 日签：一天的计划量与可用空档。 */
data class PlanBoardDay(
    val date: LocalDate,
    val plannedMinutes: Int,
    val capacityMinutes: Int,
    val itemCount: Int,
) {
    val overloaded: Boolean get() = plannedMinutes > capacityMinutes

    val overflowMinutes: Int get() = (plannedMinutes - capacityMinutes).coerceAtLeast(0)

    val remainingMinutes: Int get() = (capacityMinutes - plannedMinutes).coerceAtLeast(0)
}

/** 看板上的考试目标（多考试分组/筛选）。 */
data class PlanBoardTarget(
    val id: String,
    val title: String,
    val courseName: String,
    val examDate: LocalDate?,
    val plannedMinutes: Int,
    val itemCount: Int,
)

/** 待确认的超载移动。 */
data class PlanBoardOverload(
    val itemId: String,
    val itemTitle: String,
    val targetDate: LocalDate,
    val targetStartMinute: Int,
    val overflowMinutes: Int,
)

/** 超载弹窗的三个选择。 */
enum class OverloadChoice {
    /** 顺延目标日优先级最低的计划项到其他日期，再执行移动。 */
    POSTPONE_LOWEST,

    /** 给目标日追加 10 分钟容量，再执行移动。 */
    EXTEND_TEN_MINUTES,

    /** 取消本次移动。 */
    CANCEL,
}

data class PlanBoardUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    /** 7 个日签。 */
    val days: List<PlanBoardDay> = emptyList(),
    /** 当前选中日的计划项，按开始时间排序。 */
    val items: List<PlanItemV2> = emptyList(),
    /** 每日可用学习分钟（空档折算，含用户加时）。 */
    val capacityByDate: Map<LocalDate, Int> = emptyMap(),
    /** 每日已排分钟，便于外部做其他展示。 */
    val plannedByDate: Map<LocalDate, Int> = emptyMap(),
    val weekPlannedMinutes: Int = 0,
    val weekCapacityMinutes: Int = 0,
    val weekOverloadMinutes: Int = 0,
    val titlesByItemId: Map<String, String> = emptyMap(),
    /** 多考试：全部目标与筛选状态。null 表示“全部”。 */
    val targets: List<PlanBoardTarget> = emptyList(),
    val selectedTargetId: String? = null,
    /** 计划项 id -> 目标展示名，用于卡片副标题。 */
    val targetLabelsByItemId: Map<String, String> = emptyMap(),
    /** 最近一次重排/保存的差异；“本次调整”卡片。 */
    val diff: PlanDiff? = null,
    /** 非空表示未读到课表，正在用手动作息计算空档。 */
    val scheduleFallbackReason: String? = null,
    /** 非空时展示超载弹窗。 */
    val overload: PlanBoardOverload? = null,
    val canUndo: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

/**
 * 计划看板 ViewModel。
 *
 * 默认装配（[factory]）使用 Room 持久化仓储 [RoomPlanBoardRepository]：
 * `zj_plan_v2` 计划项 + `zj_plan_overrides` 审计 + 课表缓存空档。
 * [InMemoryPlanBoardRepository] 只作为显式测试/演示回退，由调用方主动传入。
 *
 * 移动/锁定/撤销全部走 [PlanDragReducer]；重排走
 * [StudyGapCalculator] + [DynamicReplanner]，不依赖 ZhijingService。
 */
class PlanBoardViewModel(
    private val repository: PlanBoardRepository,
    private val reducer: PlanDragReducer = PlanDragReducer(),
    private val replanner: DynamicReplanner = DynamicReplanner(),
) : ViewModel() {

    private val _state = MutableStateFlow(PlanBoardUiState())
    val state: StateFlow<PlanBoardUiState> = _state.asStateFlow()

    private var board: PlanBoardData? = null
    private var allItems: List<PlanItemV2> = emptyList()
    private var overrides: List<PlanOverride> = emptyList()
    private val capacityBonusByDate = mutableMapOf<LocalDate, Int>()
    private var capacityByDate: Map<LocalDate, Int> = emptyMap()
    private var pendingOverload: PlanBoardOverload? = null
    private val manualTitles = mutableMapOf<String, String>()
    private var selectedTargetId: String? = null
    private var diffBaseline: List<PlanItemV2> = emptyList()
    private var loadJob: Job? = null
    private var messageJob: Job? = null

    private val dateFormatter = DateTimeFormatter.ofPattern("MM-dd")

    private val itemOrder = compareBy<PlanItemV2>(
        { it.planDate },
        { it.startMinute },
        { it.sortKey },
        { it.id },
    )

    init {
        load()
    }

    // ---------------------------------------------------------------------
    // Actions
    // ---------------------------------------------------------------------

    fun load() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            messageJob?.cancel()
            _state.update { it.copy(loading = true, error = null, message = null) }
            runCatching { repository.loadBoard(LocalDate.now()) }
                .onSuccess { data ->
                    board = data
                    allItems = data.items.sortedWith(itemOrder)
                    overrides = data.overrides
                    capacityBonusByDate.clear()
                    capacityByDate = computeCapacity(data)
                    pendingOverload = null
                    selectedTargetId = null
                    diffBaseline = allItems
                    publish(
                        selectedDate = data.today,
                        message = null,
                        error = null,
                        loading = false,
                        refreshing = false,
                        overload = null,
                        diff = null,
                    )
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            error = "计划加载失败：${error.message ?: "未知错误"}",
                        )
                    }
                }
        }
    }

    fun selectDay(date: LocalDate) {
        val data = board ?: return
        if (date !in data.dates) return
        publish(selectedDate = date)
    }

    /**
     * 多考试筛选：null 表示全部目标。
     *
     * 只影响列表展示；日容量、超载判断与顺延仍按所有目标共享的同一份容量计算。
     */
    fun selectTarget(targetId: String?) {
        val data = board ?: return
        if (targetId != null && targetId !in data.targetTitles && targetId !in data.targetCourseNames &&
            allItems.none { it.targetId == targetId }
        ) {
            return
        }
        selectedTargetId = targetId
        publish()
    }

    /**
     * 把计划项移到目标日；targetStartMinute 为空时保持原开始时间。
     * 目标日超载时进入待确认状态，由 [confirmOverload] 三选一。
     */
    fun moveToDay(itemId: String, targetDate: LocalDate, targetStartMinute: Int? = null) {
        val data = board ?: return
        if (_state.value.loading || _state.value.refreshing) return
        if (targetDate !in data.dates) return

        val item = allItems.firstOrNull { it.id == itemId }
        if (item == null) {
            announce("计划项不存在")
            return
        }
        if (item.locked) {
            announce("已锁定的计划项不能移动")
            return
        }
        if (item.planDate == targetDate &&
            (targetStartMinute == null || targetStartMinute == item.startMinute)
        ) {
            announce("位置没有变化")
            return
        }

        val result = reducer.reduce(
            state = PlanDragState.Idle,
            action = PlanDragAction.MoveToDay(itemId, targetDate, targetStartMinute),
            snapshot = snapshot(),
        )

        val overloadEvent = result.events
            .filterIsInstance<PlanDragEvent.OverloadDetected>()
            .firstOrNull()
        if (overloadEvent != null) {
            val pending = overloadEvent.pending
            val info = PlanBoardOverload(
                itemId = pending.itemId,
                itemTitle = titleOf(item),
                targetDate = pending.toDate,
                targetStartMinute = pending.toStartMinute,
                overflowMinutes = overloadEvent.overflowMinutes,
            )
            pendingOverload = info
            publish(overload = info, message = null)
            return
        }

        val preview = result.events
            .filterIsInstance<PlanDragEvent.MovePreviewed>()
            .firstOrNull()
        if (preview != null && result.state is PlanDragState.DropConfirm) {
            val confirmed = reducer.reduce(
                state = result.state,
                action = PlanDragAction.ConfirmDrop,
                snapshot = result.snapshot,
            )
            applyMoveResult(confirmed, "已移到 ${dateLabel(preview.pending.toDate)}")
            return
        }

        val rejection = result.events
            .filterIsInstance<PlanDragEvent.Rejected>()
            .firstOrNull()
        announce(rejection?.reason ?: "无法移动")
    }

    /** 手动任务：进入当前选中日，来源标记 MANUAL，保存后立即可拖拽。 */
    fun addManualItem(
        title: String,
        courseName: String,
        date: LocalDate,
        startMinute: Int,
        minutes: Int,
        kind: PlanItemKind,
        linkedCardTitle: String = "",
    ) {
        val data = board ?: return
        val cleanTitle = title.trim().ifBlank { return }
        if (cleanTitle.length > 30) return
        val safeMinutes = minutes.coerceIn(15, 120)
        val safeStart = startMinute.coerceIn(0, 1440 - safeMinutes)
        val id = "manual_${System.currentTimeMillis()}"
        val targetId = selectedTargetId
            ?: data.examDates.keys.firstOrNull()
            ?: "manual"
        val sourceId = "manual_source_$id"
        manualTitles[sourceId] = cleanTitle
        val item = PlanItemV2(
            id = id,
            targetId = targetId,
            sourceId = sourceId,
            planDate = date,
            startMinute = safeStart,
            endMinute = safeStart + safeMinutes,
            sourceType = PlanSourceType.MANUAL,
            originDate = date,
            sortKey = (allItems.filter { it.planDate == date }.maxOfOrNull { it.sortKey } ?: 0L) + 1,
            courseName = courseName.ifBlank { "手动任务" },
            kind = kind,
            status = PlanItemStatus.PENDING,
            reason = linkedCardTitle.takeIf { it.isNotBlank() }
                ?.let { "关联知识卡：$it" }
                ?: "手动添加",
            priority = 1.0,
        )
        allItems = (allItems + item).sortedWith(itemOrder)
        publish(selectedDate = date, message = "已添加「$cleanTitle」")
        persist()
    }

    fun deleteItem(itemId: String) {
        val item = allItems.firstOrNull { it.id == itemId } ?: return
        if (item.locked) {
            publish(message = "任务已锁定，先取消锁定再删除")
            return
        }
        val title = titleOf(item)
        allItems = allItems.filterNot { it.id == itemId }
        manualTitles.remove(item.sourceId)
        viewModelScope.launch {
            runCatching { repository.deleteItem(itemId) }
                .onFailure { error -> publish(error = "删除失败：${error.message ?: "未知错误"}") }
        }
        publish(message = "已删除「$title」")
        persist()
    }

    fun lock(itemId: String, locked: Boolean = true) {
        if (_state.value.loading || _state.value.refreshing) return
        val item = allItems.firstOrNull { it.id == itemId }
        if (item == null) {
            announce("计划项不存在")
            return
        }
        if (!locked) {
            allItems = allItems
                .map { if (it.id == itemId) it.copy(locked = false) else it }
                .sortedWith(itemOrder)
            announce("已取消锁定", selectDate = item.planDate)
            persist()
            return
        }

        val result = reducer.reduce(
            state = PlanDragState.Idle,
            action = PlanDragAction.Lock(itemId),
            snapshot = snapshot(),
        )
        val lockedEvent = result.events
            .filterIsInstance<PlanDragEvent.ItemLocked>()
            .firstOrNull()
        if (lockedEvent == null) {
            val rejection = result.events
                .filterIsInstance<PlanDragEvent.Rejected>()
                .firstOrNull()
            announce(rejection?.reason ?: "无法锁定")
            return
        }
        allItems = result.snapshot.items.values.sortedWith(itemOrder)
        overrides = result.snapshot.overrides
        announce("已锁定「${titleOf(item)}」", selectDate = item.planDate)
        persist()
    }

    fun undo() {
        if (_state.value.loading || _state.value.refreshing) return
        val result = reducer.reduce(
            state = PlanDragState.Idle,
            action = PlanDragAction.Undo,
            snapshot = snapshot(),
        )
        val undone = result.events
            .filterIsInstance<PlanDragEvent.MoveUndone>()
            .firstOrNull()
        if (undone == null) {
            val rejection = result.events
                .filterIsInstance<PlanDragEvent.Rejected>()
                .firstOrNull()
            announce(rejection?.reason ?: "没有可撤销的移动")
            return
        }
        allItems = result.snapshot.items.values.sortedWith(itemOrder)
        overrides = result.snapshot.overrides
        pendingOverload = null
        announce("已撤销上一步", selectDate = undone.item.planDate)
        persist()
    }

    fun confirmOverload(choice: OverloadChoice) {
        val pending = pendingOverload
        if (pending == null) {
            publish(overload = null, message = null)
            return
        }
        when (choice) {
            OverloadChoice.CANCEL -> {
                pendingOverload = null
                publish(overload = null, message = "已取消移动")
            }
            OverloadChoice.EXTEND_TEN_MINUTES -> extendAndMove(pending)
            OverloadChoice.POSTPONE_LOWEST -> postponeLowestAndMove(pending)
        }
    }

    /** 按课程空档重排：固定项保留，其余项按优先级重新分配。 */
    fun refresh() {
        val data = board ?: return
        if (_state.value.loading || _state.value.refreshing) return
        viewModelScope.launch {
            messageJob?.cancel()
            pendingOverload = null
            publish(refreshing = true, error = null, message = null, overload = null)
            val before = allItems
            runCatching { replan(data) }
                .onSuccess { result ->
                    val replanned = result.items.sortedWith(itemOrder)
                    val newCapacity = computeCapacity(data)
                    val diff = PlanDiff.compute(
                        before = before,
                        after = replanned,
                        capacityByDate = newCapacity,
                        reason = "按空档重排",
                        deferredCount = result.deferredIds.size,
                    )
                    allItems = replanned
                    capacityByDate = newCapacity
                    pendingOverload = null
                    val message = buildString {
                        append("已按空档重排 ${result.items.size} 项")
                        if (result.deferredIds.isNotEmpty()) {
                            append("，顺延 ${result.deferredIds.size} 项")
                        }
                        if (result.overloadedDays.isNotEmpty()) {
                            append("，${result.overloadedDays.size} 天仍超载")
                        }
                    }
                    persist(diff)
                    announce(message, refreshing = false)
                }
                .onFailure { error ->
                    publish(
                        refreshing = false,
                        error = "重排失败：${error.message ?: "未知错误"}",
                    )
                }
        }
    }

    fun clearMessage() {
        messageJob?.cancel()
        publish(message = null)
    }

    fun clearError() {
        publish(error = null)
    }

    fun clearDiff() {
        publish(diff = null)
    }

    // ---------------------------------------------------------------------
    // Internal
    // ---------------------------------------------------------------------

    private fun replan(data: PlanBoardData): DynamicReplanner.ReplanResult {
        val calculator = StudyGapCalculator(data.preferences)
        val gapsByDate = data.dates.associateWith { date ->
            calculator.gaps(date, busyBlocksFor(data, date))
        }
        val capacities = DynamicReplanner.dayCapacitiesFrom(gapsByDate).map { capacity ->
            val bonus = capacityBonusByDate[capacity.date] ?: 0
            if (bonus > 0) {
                capacity.copy(totalMinutes = capacity.totalMinutes + bonus)
            } else {
                capacity
            }
        }
        val candidates = allItems
            .filter { it.status != PlanItemStatus.SKIPPED }
            .map { item ->
                DynamicReplanner.Candidate(
                    targetId = item.targetId,
                    cardId = item.sourceId,
                    courseName = item.courseName.ifBlank { "复习" },
                    minutes = item.minutes,
                    isDue = item.reason.contains("到期"),
                    isNew = item.kind == PlanItemKind.REVIEW &&
                        !item.reason.contains("到期"),
                    priority = item.priority,
                    kind = item.kind,
                    reason = item.reason,
                )
            }
        return replanner.replan(
            DynamicReplanner.Request(
                startDate = data.dates.first(),
                endDate = data.dates.last(),
                capacities = capacities,
                candidates = candidates,
                examDates = data.examDates,
                existing = allItems,
            ),
        )
    }

    private fun computeCapacity(data: PlanBoardData): Map<LocalDate, Int> {
        val calculator = StudyGapCalculator(data.preferences)
        return data.dates.associateWith { date ->
            calculator.dailyCapacityMinutes(date, busyBlocksFor(data, date)) +
                (capacityBonusByDate[date] ?: 0)
        }
    }

    /**
     * 有课表时直接用已经换算好的占用块；否则回退到手输课程 + 学期日历。
     * 两种路径最终都交给 [StudyGapCalculator]，与重排算法保持同一套口径。
     */
    private fun busyBlocksFor(data: PlanBoardData, date: LocalDate): List<BusyBlock> {
        val fromSchedule = data.busyBlocksByDate[date]
        if (!fromSchedule.isNullOrEmpty()) return fromSchedule
        return data.courses.mapNotNull {
            it.toBusyBlock(date, data.calendar, data.periodTable)
        }
    }

    private fun applyMoveResult(result: PlanDragResult, message: String) {
        val rejection = result.events
            .filterIsInstance<PlanDragEvent.Rejected>()
            .firstOrNull()
        if (rejection != null) {
            announce(rejection.reason)
            return
        }
        val moved = result.events
            .filterIsInstance<PlanDragEvent.ItemMoved>()
            .firstOrNull()
        allItems = result.snapshot.items.values.sortedWith(itemOrder)
        overrides = result.snapshot.overrides
        pendingOverload = null
        announce(message, selectDate = moved?.item?.planDate)
        persist()
    }

    private fun extendAndMove(pending: PlanBoardOverload) {
        val data = board
        val moving = allItems.firstOrNull { it.id == pending.itemId }
        if (data == null || moving == null) {
            pendingOverload = null
            publish(overload = null, message = "计划项不存在")
            return
        }
        capacityBonusByDate[pending.targetDate] =
            (capacityBonusByDate[pending.targetDate] ?: 0) + 10
        capacityByDate = computeCapacity(data)
        moveItemDirect(moving, pending.targetDate, pending.targetStartMinute)
        pendingOverload = null
        announce(
            "已为 ${dateLabel(pending.targetDate)} 加时 10 分钟，并移入「${pending.itemTitle}」",
            selectDate = pending.targetDate,
        )
        persist()
    }

    private fun postponeLowestAndMove(pending: PlanBoardOverload) {
        val data = board
        val moving = allItems.firstOrNull { it.id == pending.itemId }
        if (data == null || moving == null) {
            pendingOverload = null
            publish(overload = null, message = "计划项不存在")
            return
        }
        val targetDate = pending.targetDate
        val capacity = capacityByDate[targetDate] ?: 0
        val usedOnTarget = allItems
            .filter { it.planDate == targetDate && it.status != PlanItemStatus.SKIPPED }
            .sumOf { it.minutes }
        var overflow = usedOnTarget + moving.minutes - capacity
        if (overflow <= 0) {
            moveItemDirect(moving, targetDate, pending.targetStartMinute)
            pendingOverload = null
            announce("已移入「${pending.itemTitle}」", selectDate = targetDate)
            persist()
            return
        }

        val victims = allItems
            .filter {
                it.planDate == targetDate &&
                    it.id != moving.id &&
                    it.status != PlanItemStatus.SKIPPED &&
                    it.status != PlanItemStatus.DONE &&
                    !it.locked
            }
            .sortedWith(
                compareBy<PlanItemV2> { it.priority }
                    .thenByDescending { it.startMinute }
                    .thenBy { it.id },
            )

        var postponed = 0
        for (victim in victims) {
            if (overflow <= 0) break
            val nextDate = nextDateFor(victim, targetDate, data.dates) ?: break
            moveItemDirect(victim, nextDate, victim.startMinute)
            overflow -= victim.minutes
            postponed++
        }
        moveItemDirect(moving, targetDate, pending.targetStartMinute)
        pendingOverload = null
        val extra = if (postponed > 0) "，并顺延 $postponed 项" else ""
        announce(
            "已移入「${pending.itemTitle}」$extra",
            selectDate = targetDate,
        )
        persist()
    }

    private fun nextDateFor(
        item: PlanItemV2,
        from: LocalDate,
        dates: List<LocalDate>,
    ): LocalDate? {
        val ordered = dates.filter { it.isAfter(from) } + dates.filter { it.isBefore(from) }
        for (date in ordered) {
            val used = allItems
                .filter { it.planDate == date && it.status != PlanItemStatus.SKIPPED }
                .sumOf { it.minutes }
            if (used + item.minutes <= (capacityByDate[date] ?: 0)) return date
        }
        return ordered.firstOrNull()
    }

    /** 直接写入一条移动及其 override；调用方负责 announce/persist。 */
    private fun moveItemDirect(
        item: PlanItemV2,
        targetDate: LocalDate,
        targetStartMinute: Int?,
    ) {
        val start = (targetStartMinute ?: item.startMinute)
            .coerceIn(0, 1440 - item.minutes)
        val moved = item.copy(
            planDate = targetDate,
            startMinute = start,
            endMinute = start + item.minutes,
        )
        val override = PlanOverride(
            targetId = item.targetId,
            sourceId = item.sourceId,
            fromDate = item.planDate,
            toDate = targetDate,
            fromStartMinute = item.startMinute,
            toStartMinute = start,
            sequence = nextSequence(),
        )
        allItems = (allItems.filterNot { it.id == item.id } + moved).sortedWith(itemOrder)
        overrides = overrides + override
    }

    private fun nextSequence(): Long = (overrides.maxOfOrNull { it.sequence } ?: 0L) + 1L

    private fun snapshot(): PlanDragSnapshot = PlanDragSnapshot(
        items = allItems.associateBy { it.id },
        capacityByDate = capacityByDate,
        overrides = overrides,
        nowMillis = System.currentTimeMillis(),
    )

    /**
     * 保存当前快照，并在同一时刻产出“本次调整”差异。
     *
     * [diffOverride] 用于重排：重排结果包含 deferred 数，不能只靠前后列表推断；
     * 其余拖拽/锁定路径自动按 [diffBaseline] 对比。
     */
    private fun persist(diffOverride: PlanDiff? = null) {
        val items = allItems
        val records = overrides
        val diff = diffOverride ?: PlanDiff.compute(
            before = diffBaseline,
            after = items,
            capacityByDate = capacityByDate,
            reason = "保存调整",
        )
        diffBaseline = items
        publish(diff = diff)
        viewModelScope.launch {
            runCatching { repository.saveBoard(items, records) }
                .onFailure { error ->
                    publish(error = "保存失败：${error.message ?: "未知错误"}")
                }
        }
    }

    private fun publish(
        selectedDate: LocalDate = _state.value.selectedDate,
        message: String? = _state.value.message,
        error: String? = _state.value.error,
        loading: Boolean = _state.value.loading,
        refreshing: Boolean = _state.value.refreshing,
        overload: PlanBoardOverload? = _state.value.overload,
        diff: PlanDiff? = _state.value.diff,
    ) {
        val data = board ?: return
        val plannedByDate = data.dates.associateWith { date -> plannedMinutesOn(date) }
        val days = data.dates.map { date ->
            PlanBoardDay(
                date = date,
                plannedMinutes = plannedByDate[date] ?: 0,
                capacityMinutes = capacityByDate[date] ?: 0,
                itemCount = allItems.count {
                    it.planDate == date && it.status != PlanItemStatus.SKIPPED
                },
            )
        }
        val selected = when {
            selectedDate in data.dates -> selectedDate
            data.today in data.dates -> data.today
            else -> data.dates.first()
        }
        val titles = allItems.mapNotNull { item ->
            val title = data.titlesBySourceId[item.sourceId] ?: manualTitles[item.sourceId]
            if (title.isNullOrBlank()) null else item.id to title
        }.toMap()
        val targetLabels = allItems.associate { item ->
            item.id to data.targetLabel(item.targetId)
        }
        val targets = buildTargets(data)
        val validTarget = when {
            selectedTargetId == null -> null
            targets.any { it.id == selectedTargetId } -> selectedTargetId
            else -> null
        }
        if (validTarget != selectedTargetId) {
            selectedTargetId = validTarget
        }
        val dayItems = allItems
            .filter { item ->
                (validTarget == null || item.targetId == validTarget) &&
                    item.planDate == selected &&
                    item.status != PlanItemStatus.SKIPPED
            }
            .sortedWith(itemOrder)
        val weekPlanned = plannedByDate.values.sum()
        val weekCapacity = capacityByDate.values.sum()
        val weekOverload = days.sumOf { it.overflowMinutes }

        _state.update {
            it.copy(
                loading = loading,
                refreshing = refreshing,
                today = data.today,
                selectedDate = selected,
                days = days,
                items = dayItems,
                capacityByDate = capacityByDate,
                plannedByDate = plannedByDate,
                weekPlannedMinutes = weekPlanned,
                weekCapacityMinutes = weekCapacity,
                weekOverloadMinutes = weekOverload,
                titlesByItemId = titles,
                targets = targets,
                selectedTargetId = validTarget,
                targetLabelsByItemId = targetLabels,
                diff = diff,
                scheduleFallbackReason = data.scheduleFallbackReason,
                overload = overload,
                canUndo = overrides.any { record -> record.undoneAt == null },
                error = error,
                message = message,
            )
        }
    }

    /** 多考试目标列表：按考试日、标题排序；容量仍是全目标共享。 */
    private fun buildTargets(data: PlanBoardData): List<PlanBoardTarget> {
        val ids = (
            data.targetTitles.keys +
                data.targetCourseNames.keys +
                data.examDates.keys +
                allItems.map { it.targetId }
            ).distinct()
        return ids.map { targetId ->
            val targetItems = allItems.filter {
                it.targetId == targetId && it.status != PlanItemStatus.SKIPPED
            }
            PlanBoardTarget(
                id = targetId,
                title = data.targetLabel(targetId),
                courseName = data.targetCourseName(targetId),
                examDate = data.examDates[targetId],
                plannedMinutes = targetItems.sumOf { it.minutes },
                itemCount = targetItems.size,
            )
        }.sortedWith(
            compareBy<PlanBoardTarget> { it.examDate ?: LocalDate.MAX }
                .thenBy { it.title }
                .thenBy { it.id },
        )
    }

    private fun announce(
        text: String,
        selectDate: LocalDate? = null,
        refreshing: Boolean = _state.value.refreshing,
    ) {
        publish(
            selectedDate = selectDate ?: _state.value.selectedDate,
            message = text,
            refreshing = refreshing,
        )
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(MESSAGE_MILLIS)
            if (_state.value.message == text) {
                publish(message = null)
            }
        }
    }

    private fun plannedMinutesOn(date: LocalDate): Int = allItems
        .filter { it.planDate == date && it.status != PlanItemStatus.SKIPPED }
        .sumOf { it.minutes }

    private fun titleOf(item: PlanItemV2): String {
        val data = board
        val mapped = data?.titlesBySourceId?.get(item.sourceId) ?: manualTitles[item.sourceId]
        return mapped?.takeIf { it.isNotBlank() }
            ?: item.courseName.takeIf { it.isNotBlank() }
            ?: "计划项"
    }

    private fun dateLabel(date: LocalDate): String = date.format(dateFormatter)

    companion object {
        private const val MESSAGE_MILLIS = 5_000L

        /**
         * 应用默认装配：Room 持久化 + 课表缓存空档。
         *
         * [PlanBoardScreen] 默认使用本工厂，因此正式入口不再落到内存种子。
         * 测试/演示要使用内存仓储时，显式构造 `PlanBoardViewModel(InMemoryPlanBoardRepository())`。
         */
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return viewModelFactory {
                initializer {
                    PlanBoardViewModel(defaultRepository(appContext))
                }
            }
        }

        /** 构造 Room 仓储；课表只读缓存，数据库为空时导入一次日课会话快照。 */
        fun defaultRepository(context: Context): PlanBoardRepository {
            val appContext = context.applicationContext
            val db = ZhijingDatabase.get(appContext)
            return RoomPlanBoardRepository.from(
                db = db,
                scheduleProvider = {
                    withContext(Dispatchers.IO) {
                        ScheduleBridge.loadCached(appContext)
                    }
                },
                seedProvider = { dates ->
                    PlanBoardSession.snapshot?.let { snapshot ->
                        SessionPlanBoardRepository.itemsFromSnapshot(snapshot, dates)
                    }.orEmpty()
                },
            )
        }
    }
}
