package com.poxiao.app.ui.reactor

/**
 * 快照变化边界定义：v1.26.0 Flux 增量快照传播的前置条件占位。
 *
 * 设计意图：
 * - 定义"哪些域的变化可以被传播"的标准枚举
 * - 当前不实现增量传播，只提供代码锚点
 * - v1.26.0 Flux 可基于此枚举实现 SnapshotDelta / ChangePropagator
 *
 * 当前状态：仅定义枚举，无消费者。属于 Flux 前置条件预埋。
 */
internal enum class SnapshotChangeDomain {
    /** 待办域变化（新增/完成/删除/优先级变更） */
    Todo,
    /** 专注域变化（新增专注记录） */
    Focus,
    /** 复习域变化（新增/完成/掌握度变更） */
    Review,
    /** 工作流域变化（状态变更/步骤推进） */
    Workflow,
    /** 词汇域变化（新增/复习） */
    Vocab,
    /** 课表域变化（课表同步/事件变更） */
    Schedule,
}

/**
 * 快照变化描述：记录一次域变化的元数据。
 *
 * 当前不被任何消费方使用。v1.26.0 Flux 可基于此结构实现：
 * - SnapshotDelta：只重新计算变化域的派生值
 * - ChangePropagator：只通知关心变化域的消费方刷新
 *
 * 当前状态：仅定义数据结构，无消费者。属于 Flux 前置条件预埋。
 */
internal data class SnapshotChangeEvent(
    /** 发生变化的域 */
    val domain: SnapshotChangeDomain,
    /** 变化发生的时间戳 */
    val occurredAt: Long,
    /** 变化类型描述（用于日志和调试） */
    val description: String,
)
