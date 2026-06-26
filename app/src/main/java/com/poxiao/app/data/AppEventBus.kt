package com.poxiao.app.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * 全局事件总线 —— 让 AI Action 能驱动多页面联动刷新。
 *
 * ## 设计原则
 * - 一次性事件（不持久化，消费后即丢弃）
 * - 类型安全（sealed interface）
 * - 线程安全（SharedFlow + extraBufferCapacity）
 * - 无 SharedPreferences 耦合（纯内存事件）
 *
 * ## 使用方式
 * ```kotlin
 * // 发送事件
 * AppEventBus.emit(AppEvent.TodoCreated("高数复习", "urgent"))
 *
 * // 消费事件（在 Composable 中）
 * LaunchedEffect(Unit) {
 *     AppEventBus.events.collect { event ->
 *         when (event) {
 *             is AppEvent.TodoCreated -> { /* 更新 UI */ }
 *             ...
 *         }
 *     }
 * }
 * ```
 */
object AppEventBus {

    private val _events = MutableSharedFlow<AppEvent>(
        replay = 0,
        extraBufferCapacity = 16,
    )
    val events: SharedFlow<AppEvent> = _events.asSharedFlow()

    suspend fun emit(event: AppEvent) {
        _events.emit(event)
    }

    /**
     * 非挂起版本，可在任意位置调用。
     */
    fun tryEmit(event: AppEvent) {
        _events.tryEmit(event)
    }
}

/**
 * 全局应用事件类型。
 * 每个事件对应一个 AI Action 或用户操作触发的跨页面联动。
 */
sealed interface AppEvent {

    // ── 待办相关 ──

    /** AI 创建了新待办 */
    data class TodoCreated(
        val title: String,
        val priority: String = "Medium",
    ) : AppEvent

    // ── 番茄钟相关 ──

    /** AI 启动了番茄钟 */
    data class FocusStarted(
        val duration: Int = 25,
        val task: String = "",
    ) : AppEvent

    /** 专注记录已持久化（一轮专注结束并保存后触发） */
    data class FocusRecordSaved(
        val taskTitle: String,
        val seconds: Int,
    ) : AppEvent

    // ── 课表相关 ──

    /** AI 标记了课表时段 */
    data class ScheduleHighlighted(
        val dayOfWeek: Int,     // 1-7
        val startHour: Int,
        val endHour: Int,
        val label: String = "",
    ) : AppEvent

    // ── 修仙相关 ──

    /** AI 预览了 XP 奖励 */
    data class XpPreview(
        val amount: Int,
        val reason: String = "",
    ) : AppEvent

    // ── 文档相关 ──

    /** AI 触发了文档生成 */
    data class DocumentGenerated(
        val title: String,
        val type: String = "Word",  // Word / PPT
        val filePath: String = "",
    ) : AppEvent

    // ── 记忆相关 ──

    /** AI 写入了长期记忆 */
    data class MemorySaved(
        val fact: String,
    ) : AppEvent

    // ── 通用 ──

    /** AI 完成了一个复合操作（多步骤） */
    data class CompoundActionCompleted(
        val summary: String,
        val actionCount: Int,
    ) : AppEvent

    // ── 场景引擎相关 ──

    /** 场景剧本引擎触发了 AI 工作流 */
    data class SceneTriggered(
        val sceneLabel: String,
        val ruleId: String,
    ) : AppEvent
}
