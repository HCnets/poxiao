package com.poxiao.app.ui.reactor

/**
 * 快照增量模型：表达"哪些域发生变化"以及"走增量还是全量回退"。
 *
 * 设计原则：
 * - 域级 delta，不做字段级泛化
 * - 增量优先，必要时全量回退
 * - 与 [SnapshotChangeDomain] / [SnapshotChangeEvent] 对齐
 * - 不新增第二套快照系统
 *
 * v1.26.0 Flux 阶段 A：Delta 建模与回退边界。
 */

/**
 * 快照加载模式：决定本次加载走增量还是全量。
 *
 * - [Full]：全量加载（当前唯一实现路径）
 * - [Incremental]：增量加载（v1.26.0+ 实现）
 */
internal enum class SnapshotLoadMode {
    /** 全量加载：从所有 Store/SP 重新读取全部数据 */
    Full,
    /** 增量加载：只重新读取变化域的数据，合并到已有快照 */
    Incremental,
}

/**
 * 快照增量描述：一次快照变化的完整元数据。
 *
 * 由 [SnapshotChangeEvent] 推导而来，表达：
 * - 哪些域发生变化（[changedDomains]）
 * - 本次应该走增量还是全量（[loadMode]）
 * - 触发时间和来源描述
 *
 * 不可变，可安全共享。
 */
internal data class SnapshotDelta(
    /** 本次发生变化的域集合 */
    val changedDomains: Set<SnapshotChangeDomain>,
    /** 本次加载模式（增量 or 全量回退） */
    val loadMode: SnapshotLoadMode,
    /** delta 产生的时间戳 */
    val occurredAt: Long,
    /** 来源描述（用于日志和调试） */
    val description: String,
) {
    /** 是否有域发生变化 */
    val hasChanges: Boolean get() = changedDomains.isNotEmpty()

    /** 是否走增量路径 */
    val isIncremental: Boolean get() = loadMode == SnapshotLoadMode.Incremental

    /** 是否走全量回退路径 */
    val isFullReload: Boolean get() = loadMode == SnapshotLoadMode.Full

    companion object {
        /**
         * 从一组 [SnapshotChangeEvent] 推导出 [SnapshotDelta]。
         *
         * 推导规则：
         * - 收集所有变化域（去重）
         * - 如果变化域为空，走全量（安全默认）
         * - 如果变化域数量 >= 4（超过半数域），走全量回退（避免增量复杂度超过收益）
         * - 否则走增量
         */
        fun fromEvents(events: List<SnapshotChangeEvent>): SnapshotDelta {
            val domains = events.map { it.domain }.toSet()
            // occurredAt 取事件真实时间上界，而非组装 delta 的当前时间
            val occurredAt = events.maxOfOrNull { it.occurredAt } ?: System.currentTimeMillis()

            // 回退边界：变化域过多时全量回退
            val mode = when {
                domains.isEmpty() -> SnapshotLoadMode.Full
                domains.size >= FULL_RELOAD_THRESHOLD -> SnapshotLoadMode.Full
                else -> SnapshotLoadMode.Incremental
            }

            val description = if (mode == SnapshotLoadMode.Full) {
                "全量加载：${domains.size} 域变化，超过阈值或为空"
            } else {
                "增量加载：${domains.joinToString(", ") { it.name }}"
            }

            return SnapshotDelta(
                changedDomains = domains,
                loadMode = mode,
                occurredAt = occurredAt,
                description = description,
            )
        }

        /**
         * 创建一个强制全量的 delta。
         * 用于首次加载、缓存失效、或无法判断变化域的场景。
         */
        fun fullReload(reason: String): SnapshotDelta {
            return SnapshotDelta(
                changedDomains = emptySet(),
                loadMode = SnapshotLoadMode.Full,
                occurredAt = System.currentTimeMillis(),
                description = "全量加载：$reason",
            )
        }

        /**
         * 创建一个单域增量的 delta。
         * 用于已知只有某个域发生变化的场景。
         */
        fun singleDomain(domain: SnapshotChangeDomain, description: String): SnapshotDelta {
            return SnapshotDelta(
                changedDomains = setOf(domain),
                loadMode = SnapshotLoadMode.Incremental,
                occurredAt = System.currentTimeMillis(),
                description = description,
            )
        }

        /** 全量回退阈值：变化域数量 >= 此值时走全量 */
        private const val FULL_RELOAD_THRESHOLD = 4
    }
}
