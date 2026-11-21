package com.poxiao.app.ui.reactor

import android.content.Context
import com.poxiao.app.ui.unified.UnifiedDomainSnapshot
import com.poxiao.app.ui.unified.UnifiedSnapshotLoader

/**
 * 变化传播器：将域写入事件转化为快照刷新动作。
 *
 * 职责边界：
 * - 接收 [SnapshotChangeEvent]（由真实写入点产生）
 * - 转换为 [SnapshotDelta]
 * - 调用 [UnifiedSnapshotLoader.loadWithDelta] 执行增量或全量刷新
 * - 传播后留下 [lastChangeSummary] 供非 UI 规划链（如 ReactorPlanningEngine）读取
 *
 * 不是总线、不是订阅中心、不是第二套中枢。
 * 只是"变化事件 → 快照刷新"的轻量传播器。
 *
 * v1.26.0 Flux 阶段 C：首批写入点接入。
 * v1.26.0 Flux 阶段 D：传播后留下可读变化摘要。
 * v1.27.0 Mesh 阶段 C：确认保持非 UI、线程安全核心形态。
 * v1.28.0 Ripple 阶段 B：保持 @Volatile 核心形态，不引入 Compose 依赖。
 */
internal object ChangePropagator {

    /**
     * 最近一次传播的变化摘要。
     * 进程内状态，不持久化。由 [propagate] 写入，由非 UI 消费方只读访问。
     * 使用 @Volatile 保证跨线程可见性，不依赖 Compose 状态机制。
     */
    @Volatile
    var lastChangeSummary: SnapshotChangeSummary? = null
        private set

    /**
     * 传播单个域变化事件。
     */
    fun propagate(context: Context, event: SnapshotChangeEvent): UnifiedDomainSnapshot {
        return propagate(context, listOf(event))
    }

    /**
     * 传播多个域变化事件。
     *
     * 多个事件合并为一个 delta，由 [SnapshotDelta.fromEvents] 决定走增量还是全量。
     * 传播后更新 [lastChangeSummary]。
     */
    fun propagate(context: Context, events: List<SnapshotChangeEvent>): UnifiedDomainSnapshot {
        val delta = SnapshotDelta.fromEvents(events)
        val snapshot = UnifiedSnapshotLoader.loadWithDelta(context, delta)

        lastChangeSummary = SnapshotChangeSummary(
            changedDomains = delta.changedDomains,
            loadMode = delta.loadMode,
            occurredAt = delta.occurredAt,
            description = delta.description,
        )

        return snapshot
    }
}
