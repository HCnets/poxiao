package com.poxiao.app.ui.reactor

/**
 * 快照变化摘要：最近一次传播的轻量可读结果。
 *
 * 设计意图：
 * - 供黑板/控制壳/briefing 感知"最近发生了什么变化"
 * - 不是第二套黑板，不是第二套控制壳
 * - 进程内状态，不持久化
 * - 只读，由 [ChangePropagator] 写入，由消费方读取
 *
 * v1.26.0 Flux 阶段 D：深层控制壳感知。
 */
internal data class SnapshotChangeSummary(
    /** 最近一次变化涉及的域 */
    val changedDomains: Set<SnapshotChangeDomain>,
    /** 最近一次传播模式（增量 or 全量） */
    val loadMode: SnapshotLoadMode,
    /** 最近一次变化发生时间 */
    val occurredAt: Long,
    /** 变化描述 */
    val description: String,
) {
    /** 是否有域发生变化 */
    val hasChanges: Boolean get() = changedDomains.isNotEmpty()

    /** 变化域数量 */
    val changedDomainCount: Int get() = changedDomains.size

    /** 供 briefing 消费的短摘要文本 */
    val summaryText: String get() {
        if (changedDomains.isEmpty()) return ""
        val domainNames = changedDomains.map { it.name }.joinToString("、")
        val modeText = if (loadMode == SnapshotLoadMode.Incremental) "增量" else "全量"
        return "近期${modeText}更新：$domainNames"
    }
}
