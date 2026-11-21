package com.poxiao.app.ui.reactor

/**
 * 信号控制壳：对黑板中的信号做轻量抑制、优先级收敛。
 *
 * 设计意图：
 * - 只做"信号层控制壳"，不做"编排层控制壳"
 * - 输出受控后的信号视图 [ControlledSignals]，不直接生成编排计划
 * - 不是第二个 Reactor，不是第二个摘要引擎
 *
 * 控制规则：
 * 1. **Critical 直通**：所有 Critical 域信号始终进入 effectiveSignals
 * 2. **Critical 压制 Warning**：存在 Critical 信号时，低优先级 Warning 域被抑制
 * 3. **Warning 无冲突保留**：无 Critical 时，所有 Warning 域保留
 * 4. **跨域优先级**：复习 > 待办 > 工作流 > 专注 > 课表
 *
 * v1.25.0 Relay：控制壳正式成立。
 */
internal object ControlShell {

    /**
     * 域重要度排序（数值越大越重要）。
     * 用于跨域信号冲突时的优先级收敛。
     */
    private val DOMAIN_PRIORITY = mapOf(
        "reviewPressure" to 5,
        "todoBacklog" to 4,
        "workflowBlock" to 3,
        "focusGap" to 2,
        "courseExamDensity" to 1,
        "campusSpace" to 0,
    )

    /**
     * 从 [SignalBlackboard] 生成受控信号视图。
     *
     * 控制逻辑：
     * 1. 收集所有活跃域信号
     * 2. 分离 Critical 和 Warning 信号
     * 3. 如果存在 Critical 信号：Critical 全部直通，Warning 中只保留最高优先级域
     * 4. 如果无 Critical 信号：所有 Warning 保留
     * 5. 输出 [ControlledSignals]：包含 effective 和 suppressed 列表
     */
    fun process(blackboard: SignalBlackboard): ControlledSignals {
        val signals = blackboard.signals

        data class TaggedSignal(
            val domainName: String,
            val severity: SignalSeverity,
            val priority: Int,
        )

        val criticalSignals = mutableListOf<TaggedSignal>()
        val warningSignals = mutableListOf<TaggedSignal>()

        // 收集活跃信号，按 severity 分组
        if (signals.todoBacklog.isActive) {
            val tagged = TaggedSignal("todoBacklog", signals.todoBacklog.severity, DOMAIN_PRIORITY["todoBacklog"]!!)
            if (tagged.severity == SignalSeverity.Critical) criticalSignals.add(tagged) else warningSignals.add(tagged)
        }
        if (signals.reviewPressure.isActive) {
            val tagged = TaggedSignal("reviewPressure", signals.reviewPressure.severity, DOMAIN_PRIORITY["reviewPressure"]!!)
            if (tagged.severity == SignalSeverity.Critical) criticalSignals.add(tagged) else warningSignals.add(tagged)
        }
        if (signals.workflowBlock.isActive) {
            val tagged = TaggedSignal("workflowBlock", signals.workflowBlock.severity, DOMAIN_PRIORITY["workflowBlock"]!!)
            if (tagged.severity == SignalSeverity.Critical) criticalSignals.add(tagged) else warningSignals.add(tagged)
        }
        if (signals.focusGap.isActive) {
            val tagged = TaggedSignal("focusGap", signals.focusGap.severity, DOMAIN_PRIORITY["focusGap"]!!)
            if (tagged.severity == SignalSeverity.Critical) criticalSignals.add(tagged) else warningSignals.add(tagged)
        }
        if (signals.courseExamDensity.isActive) {
            val tagged = TaggedSignal("courseExamDensity", signals.courseExamDensity.severity, DOMAIN_PRIORITY["courseExamDensity"]!!)
            if (tagged.severity == SignalSeverity.Critical) criticalSignals.add(tagged) else warningSignals.add(tagged)
        }
        if (signals.campusSpace.isActive) {
            val tagged = TaggedSignal("campusSpace", signals.campusSpace.severity, DOMAIN_PRIORITY["campusSpace"]!!)
            if (tagged.severity == SignalSeverity.Critical) criticalSignals.add(tagged) else warningSignals.add(tagged)
        }

        // 按优先级排序
        val sortedCritical = criticalSignals.sortedByDescending { it.priority }
        val sortedWarning = warningSignals.sortedByDescending { it.priority }

        // 控制逻辑
        val effective: List<TaggedSignal>
        val suppressed: List<TaggedSignal>

        if (sortedCritical.isNotEmpty()) {
            // 存在 Critical：Critical 全部直通，Warning 中只保留最高优先级域
            val keptWarning = sortedWarning.firstOrNull()?.let { listOf(it) }.orEmpty()
            val droppedWarning = if (sortedWarning.size > 1) sortedWarning.drop(1) else emptyList()
            effective = sortedCritical + keptWarning
            suppressed = droppedWarning
        } else {
            // 无 Critical：所有 Warning 保留
            effective = sortedWarning
            suppressed = emptyList()
        }

        val primary = effective.firstOrNull()

        return ControlledSignals(
            effectiveSignals = effective.map { it.domainName },
            suppressedSignals = suppressed.map { it.domainName },
            primaryDomainName = primary?.domainName,
            primarySeverity = primary?.severity ?: SignalSeverity.None,
            hasCriticalSignal = sortedCritical.isNotEmpty(),
        )
    }
}

/**
 * 受控信号视图：ControlShell 的输出。
 *
 * 消费方：
 * - Reactor：根据 [hasCriticalSignal] 决定是否进入 Fallback 模式
 * - 简报：根据 [primaryDomainName] 决定 headline 聚焦哪个域
 * - 预警：根据 [effectiveSignals] / [suppressedSignals] 决定哪些预警生效
 *
 * 不可变，可安全共享。
 */
internal data class ControlledSignals(
    /** 真正保留下来的有效域信号列表（按优先级排序） */
    val effectiveSignals: List<String>,
    /** 被抑制的域信号列表 */
    val suppressedSignals: List<String>,
    /** 最高优先级域名称 */
    val primaryDomainName: String?,
    /** 最高优先级域的严重度 */
    val primarySeverity: SignalSeverity,
    /** 是否存在 Critical 级信号 */
    val hasCriticalSignal: Boolean,
) {
    /** 有效信号数量 */
    val effectiveCount: Int get() = effectiveSignals.size
    /** 被抑制信号数量 */
    val suppressedCount: Int get() = suppressedSignals.size
}
