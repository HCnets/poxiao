package com.poxiao.app.zhijing.integration

import android.content.Context
import com.poxiao.app.todo.TodoPriority
import com.poxiao.app.todo.TodoQuadrant
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.ui.PomodoroMode
import com.poxiao.app.ui.PomodoroSession
import com.poxiao.app.ui.loadTodoTasks
import com.poxiao.app.ui.recordTodoFocusProgress
import com.poxiao.app.ui.savePomodoroSession
import com.poxiao.app.ui.saveTodoTasks
import com.poxiao.app.zhijing.data.ZhijingRuntime
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.service.ZhijingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * 日课 → 待办 / 番茄钟 桥。
 *
 * 复用现有模型，不新增第二套待办或番茄钟：
 * - 待办直接映射到 [com.poxiao.app.todo.TodoTask]（`todo_board` 的持久化模型）；
 * - 番茄钟参数先映射成不依赖 Android 的 [FocusLaunchParams]，
 *   再由 [toPomodoroSession] 落到现有 `PomodoroSession`。
 *
 * 为什么番茄钟不直接返回 PomodoroSession：该类型是 `internal`，
 * 桥接层保持公开 API 只暴露纯数据，页面通过 [saveFocusSession] 写入现有会话键，
 * 由 PomodoroScreen 恢复，从而不改动现有页面。
 */

/** 语义化别名：日课生成的待办草稿就是现有 [TodoTask]。 */
typealias TodoDraft = TodoTask

/** 每天最多从日课生成 3 条待办，避免把首页/待办页刷屏。 */
const val MAX_DAILY_TODOS: Int = 3

/** 日课待办的 id 前缀；完成回写靠它把待办还原成计划项 id。 */
internal const val TODO_ID_PREFIX: String = "zhijing-"

/** 现有 todo_board 的 SharedPreferences 文件名。 */
internal const val TODO_BOARD_PREFS: String = "todo_board"

/** 计划项 → 待办任务（纯函数）。 */
fun PlanItem.toTodoTask(today: LocalDate = LocalDate.now()): TodoTask {
    val label = planItemKindLabel(kind)
    val trimmedReason = reason.trim()
    val dueText = if (planDate == today) "今天" else planDate.format(shortDateFormatter)
    return TodoTask(
        id = "${TODO_ID_PREFIX}${id}",
        title = trimmedReason.take(MAX_TITLE_LENGTH).ifBlank { "$label · ${minutes} 分钟" },
        note = buildString {
            append("来自今日学习")
            append(" · ").append(planDate)
            append(" · ").append(minutes).append(" 分钟")
            if (trimmedReason.isNotEmpty()) append(" · ").append(trimmedReason)
        },
        quadrant = todoQuadrantOf(priority),
        priority = todoPriorityOf(priority),
        dueText = dueText,
        tags = listOf(TAG_ZHJING, label),
        listName = TODO_LIST_NAME,
        reminderText = "",
        repeatText = "不重复",
        subtasks = emptyList(),
        focusCount = 0,
        focusGoal = 1,
        done = status == PlanItemStatus.DONE,
    )
}

/** 需求签名：`PlanItem.toTodoDraft()`。 */
fun PlanItem.toTodoDraft(today: LocalDate = LocalDate.now()): TodoDraft = toTodoTask(today)

/**
 * 当天最多同步三件事：按现有 `DailyPlan` 的优先级排序后取前 [max] 项。
 *
 * 不在这里过滤 `DONE`：已完成的项仍占当天三个名额，避免再次同步时
 * 把第 4 项补进来，保证"一天最多 3 条日课待办"是硬上限。
 */
fun selectDailyFocusItems(plan: DailyPlan, max: Int = MAX_DAILY_TODOS): List<PlanItem> {
    require(max > 0) { "max must be > 0" }
    return plan.items
        .sortedWith(
            compareByDescending<PlanItem> { it.priority }
                .thenByDescending { it.minutes }
                .thenBy { it.id },
        )
        .take(max)
}

/** 当天三件事 → 待办草稿（纯函数）。 */
fun buildDailyTodoDrafts(
    plan: DailyPlan,
    today: LocalDate = LocalDate.now(),
    max: Int = MAX_DAILY_TODOS,
): List<TodoTask> = selectDailyFocusItems(plan, max).map { it.toTodoTask(today) }

/** 一次"日课 → 待办"同步的结果；[tasks] 是合并后的完整待办列表。 */
data class TodoFocusSyncResult(
    val tasks: List<TodoTask>,
    val selectedItems: List<PlanItem>,
    val createdCount: Int,
    val updatedCount: Int,
) {
    val changed: Boolean get() = createdCount > 0 || updatedCount > 0
}

/**
 * 纯函数：把当天最多 3 条日课并入现有待办。
 *
 * 幂等：同一天重复调用只更新同 id 任务，不会新增重复项；
 * 用户已勾选完成、已积累的专注轮次会被保留（见 [mergeTodoDraft]）。
 */
fun mergeDailyPlanTodos(
    existing: List<TodoTask>,
    plan: DailyPlan,
    today: LocalDate = LocalDate.now(),
    max: Int = MAX_DAILY_TODOS,
): TodoFocusSyncResult {
    val selected = selectDailyFocusItems(plan, max)
    var tasks = existing
    var created = 0
    var updated = 0
    selected.forEach { item ->
        val draft = item.toTodoTask(today)
        val alreadyExists = tasks.any { it.id == draft.id }
        tasks = mergeTodoDraft(tasks, draft)
        if (alreadyExists) updated++ else created++
    }
    return TodoFocusSyncResult(
        tasks = tasks,
        selectedItems = selected,
        createdCount = created,
        updatedCount = updated,
    )
}

/**
 * 生产入口：读取现有 `todo_board`，合并当天三件事后写回同一存储。
 * 不删除用户自己创建的任务，也不改动其他日期的日课任务。
 */
fun syncDailyPlanTodos(
    context: Context,
    plan: DailyPlan,
    today: LocalDate = LocalDate.now(),
    max: Int = MAX_DAILY_TODOS,
): TodoFocusSyncResult {
    val prefs = context.applicationContext
        .getSharedPreferences(TODO_BOARD_PREFS, Context.MODE_PRIVATE)
    val result = mergeDailyPlanTodos(loadTodoTasks(prefs), plan, today, max)
    if (result.changed) {
        saveTodoTasks(prefs, result.tasks)
    }
    return result
}

/**
 * 计划项 → 番茄钟启动参数（纯函数）。
 *
 * [boundTaskTitle] 应与待办的 `title` 一致：PomodoroScreen 按标题绑定任务，
 * 传空时自动使用 [toTodoTask] 生成的标题，保证"从日课启动"能回写到同一条待办。
 */
fun planItemToFocusSession(
    planItem: PlanItem,
    boundTaskTitle: String? = null,
    autoStart: Boolean = true,
): FocusLaunchParams {
    val seconds = planItem.minutes.coerceIn(1, MAX_PLAN_MINUTES) * 60
    val title = boundTaskTitle?.trim().orEmpty()
        .ifBlank { planItem.toTodoTask().title }
    return FocusLaunchParams(
        presetTitle = "${seconds / 60} 分钟",
        presetSeconds = seconds,
        leftSeconds = seconds,
        running = autoStart,
        boundTask = title,
        autoNext = true,
        sourceItemId = planItem.id,
        sourcePlanDate = planItem.planDate,
    )
}

/** 番茄钟启动参数：只含基础类型，可在 JVM 单测中直接断言。 */
data class FocusLaunchParams(
    val presetTitle: String,
    val presetSeconds: Int,
    val leftSeconds: Int,
    val running: Boolean,
    val boundTask: String,
    val autoNext: Boolean,
    val sourceItemId: String,
    val sourcePlanDate: LocalDate,
) {
    init {
        require(presetSeconds > 0) { "presetSeconds must be > 0" }
        require(leftSeconds in 0..presetSeconds) { "leftSeconds out of range" }
        require(sourceItemId.isNotBlank()) { "sourceItemId must not be blank" }
    }
}

/**
 * 把日课草稿并入现有待办列表。
 *
 * 按 id 去重（日课 id 稳定，重复点"加入待办"不会生成重复任务）；
 * 更新时保留用户侧状态：已完成标记、已积累的专注轮次、子任务进度。
 * 不读写 SharedPreferences，由调用方决定落盘时机。
 */
fun mergeTodoDraft(
    existing: List<TodoTask>,
    draft: TodoTask,
): List<TodoTask> {
    val index = existing.indexOfFirst { it.id == draft.id }
    if (index < 0) return existing + draft
    val old = existing[index]
    val merged = draft.copy(
        done = old.done || draft.done,
        focusCount = old.focusCount,
        focusGoal = maxOf(old.focusGoal, draft.focusGoal),
        subtasks = old.subtasks.ifEmpty { draft.subtasks },
    )
    return existing.toMutableList().also { it[index] = merged }
}

/**
 * 启动一条日课计划项的番茄钟：
 * 1. 先幂等写入/更新当天待办（供 PomodoroScreen 按标题绑定）；
 * 2. 再写入现有 `pomodoro_session` 存储键，下次进入番茄钟自动恢复。
 *
 * 不启动任何 Activity；页面跳转仍由调用方负责。
 */
suspend fun startFocusForPlanItem(
    context: Context,
    item: PlanItem,
    today: LocalDate = LocalDate.now(),
): Result<FocusStartResult> = runCatching {
    withContext(Dispatchers.IO) {
        val prefs = context.applicationContext
            .getSharedPreferences(TODO_BOARD_PREFS, Context.MODE_PRIVATE)
        val tasks = loadTodoTasks(prefs)
        val draft = item.toTodoTask(today)
        val merged = mergeTodoDraft(tasks, draft)
        if (merged != tasks) {
            saveTodoTasks(prefs, merged)
        }
        val task = merged.first { it.id == draft.id }
        val params = planItemToFocusSession(item, boundTaskTitle = task.title)
        saveFocusSession(context, params)
        FocusStartResult(task = task, todos = merged, params = params)
    }
}

/** 一次"开始专注"的落盘结果。 */
data class FocusStartResult(
    val task: TodoTask,
    val todos: List<TodoTask>,
    val params: FocusLaunchParams,
)

/** 从日课待办 id 还原计划项 id；非日课任务返回 null。 */
fun planItemIdFromTodoId(todoId: String): String? {
    if (!todoId.startsWith(TODO_ID_PREFIX)) return null
    return todoId.removePrefix(TODO_ID_PREFIX).takeIf { it.isNotBlank() }
}

/**
 * 完成回写：待办已完成时，把对应计划项标记为 `DONE`。
 *
 * - 只处理本桥生成的 `zhijing-` 任务，用户自己的待办不会被误改；
 * - 未完成、或找不到计划项时返回 `false`，不抛异常。
 */
suspend fun writeBackTodoCompletion(
    service: ZhijingService,
    todo: TodoTask,
): Result<Boolean> = runCatching {
    if (!todo.done) return@runCatching false
    val itemId = planItemIdFromTodoId(todo.id) ?: return@runCatching false
    service.markPlanItem(itemId, PlanItemStatus.DONE).getOrThrow()
    true
}

/** 生产入口：用日课运行时单例完成回写。 */
suspend fun writeBackTodoCompletion(
    context: Context,
    todo: TodoTask,
): Result<Boolean> = runCatching {
    writeBackTodoCompletion(ZhijingRuntime.service(context.applicationContext), todo).getOrThrow()
}

/**
 * 用户在待办页勾选完成某条日课任务后调用：
 * 先写回 `todo_board`，再把计划项标记完成。
 */
suspend fun completeTodoAndWriteBack(
    context: Context,
    todoId: String,
    service: ZhijingService = ZhijingRuntime.service(context.applicationContext),
): Result<Boolean> = runCatching {
    withContext(Dispatchers.IO) {
        val prefs = context.applicationContext
            .getSharedPreferences(TODO_BOARD_PREFS, Context.MODE_PRIVATE)
        val tasks = loadTodoTasks(prefs).toMutableList()
        val index = tasks.indexOfFirst { it.id == todoId }
        if (index < 0) return@withContext false
        val completed = tasks[index].copy(
            done = true,
            completedAt = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
        )
        tasks[index] = completed
        saveTodoTasks(prefs, tasks)
        writeBackTodoCompletion(service, completed).getOrThrow()
    }
}

/**
 * 一轮番茄结束后调用：沿用现有专注进度写回，达到目标时再把计划项标记完成。
 * 不重复发放 XP（gamification 由 PomodoroScreen 现有链路处理）。
 */
suspend fun completeFocusRound(
    context: Context,
    params: FocusLaunchParams,
    service: ZhijingService = ZhijingRuntime.service(context.applicationContext),
): Result<Boolean> = runCatching {
    withContext(Dispatchers.IO) {
        if (params.boundTask.isBlank()) return@withContext false
        val prefs = context.applicationContext
            .getSharedPreferences(TODO_BOARD_PREFS, Context.MODE_PRIVATE)
        recordTodoFocusProgress(context, prefs, params.boundTask)
        val updated = loadTodoTasks(prefs).firstOrNull { it.title == params.boundTask }
            ?: return@withContext false
        if (!updated.done) false else writeBackTodoCompletion(service, updated).getOrThrow()
    }
}

/** 映射到现有番茄钟会话模型；保持与 PomodoroScreen 默认值一致。 */
internal fun FocusLaunchParams.toPomodoroSession(): PomodoroSession = PomodoroSession(
    mode = PomodoroMode.Focus,
    presetTitle = presetTitle,
    presetSeconds = presetSeconds,
    leftSeconds = leftSeconds,
    running = running,
    autoNext = autoNext,
    strictMode = false,
    boundTask = boundTask,
    sound = "山风",
    ambientOn = false,
    focusMinutes = 125,
    cycles = 4,
    customMinutes = presetSeconds / 60,
    customSeconds = presetSeconds % 60,
    onlyPendingGoalTasks = true,
    sourceItemId = sourceItemId,
    sourcePlanDate = sourcePlanDate,
)

/**
 * 恢复路径：把已保存的番茄钟会话还原成启动参数。
 * 非日课会话（[PomodoroSession.sourceItemId] 为空）返回 null。
 */
internal fun PomodoroSession.toFocusLaunchParamsOrNull(): FocusLaunchParams? {
    if (sourceItemId.isBlank()) return null
    return FocusLaunchParams(
        presetTitle = presetTitle,
        presetSeconds = presetSeconds,
        leftSeconds = leftSeconds,
        running = running,
        boundTask = boundTask,
        autoNext = autoNext,
        sourceItemId = sourceItemId,
        sourcePlanDate = sourcePlanDate ?: LocalDate.now(),
    )
}

/**
 * 写入现有番茄钟会话键，不启动任何页面。
 * 用户下次进入 PomodoroScreen 时会按现有恢复逻辑载入本轮日课专注。
 */
internal suspend fun saveFocusSession(
    context: Context,
    params: FocusLaunchParams,
) = withContext(Dispatchers.IO) {
    val prefs = context.applicationContext
        .getSharedPreferences(FOCUS_SESSION_PREFS, Context.MODE_PRIVATE)
    savePomodoroSession(prefs, params.toPomodoroSession())
}

/** 低频/低优先级阈值；日课 priority 由 DailyPlanComposer 计算，>1.8 视为当天最紧急。 */
private const val HIGH_PRIORITY_THRESHOLD = 1.8
private const val MEDIUM_PRIORITY_THRESHOLD = 0.9

private const val MAX_PLAN_MINUTES = 120
private const val MAX_TITLE_LENGTH = 48
private const val TAG_ZHJING = "知径"
private const val TODO_LIST_NAME = "今日学习"

/** 现有番茄钟会话存储键。 */
internal const val FOCUS_SESSION_PREFS: String = "pomodoro_session"

private fun todoPriorityOf(priority: Double): TodoPriority = when {
    priority >= HIGH_PRIORITY_THRESHOLD -> TodoPriority.High
    priority >= MEDIUM_PRIORITY_THRESHOLD -> TodoPriority.Medium
    else -> TodoPriority.Low
}

private fun todoQuadrantOf(priority: Double): TodoQuadrant = when {
    priority >= HIGH_PRIORITY_THRESHOLD -> TodoQuadrant.ImportantUrgent
    priority >= MEDIUM_PRIORITY_THRESHOLD -> TodoQuadrant.ImportantNotUrgent
    else -> TodoQuadrant.Neither
}
