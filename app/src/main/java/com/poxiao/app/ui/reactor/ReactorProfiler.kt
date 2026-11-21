package com.poxiao.app.ui.reactor

import android.util.Log
import com.poxiao.app.BuildConfig

/**
 * Reactor 轻量 profiling 工具。
 *
 * 设计意图：
 * - 为关键热源链路提供运行时耗时采集
 * - 仅在 Debug 构建中输出日志，Release 中零开销
 * - 不引入复杂 APM 框架，只做最小必要采集
 *
 * 使用方式：
 * ```
 * val result = ReactorProfiler.measure("generatePlan") {
 *     ReactorPlanningEngine.generatePlan(snapshot, goals)
 * }
 * ```
 */
internal object ReactorProfiler {

    private const val TAG = "ReactorProfiler"
    private const val SLOW_THRESHOLD_MS = 16L // 一帧时间

    /**
     * 测量一个代码块的执行耗时。
     * 超过 [SLOW_THRESHOLD_MS] 时输出 Warning 日志（仅 Debug 构建）。
     */
    inline fun <T> measure(label: String, block: () -> T): T {
        val start = System.nanoTime()
        val result = block()
        if (BuildConfig.DEBUG) {
            val elapsedMs = (System.nanoTime() - start) / 1_000_000.0
            if (elapsedMs > SLOW_THRESHOLD_MS) {
                Log.w(TAG, "$label: ${String.format("%.1f", elapsedMs)}ms (slow)")
            }
        }
        return result
    }

    /**
     * 测量并返回 Pair(result, elapsedMs)。
     * 用于需要记录耗时但不自动打日志的场景。
     * 注意：Release 下 elapsedMs 仍会计算（纳秒→毫秒转换开销极低），
     * 但不会输出日志。
     */
    inline fun <T> measureRaw(label: String, block: () -> T): Pair<T, Double> {
        val start = System.nanoTime()
        val result = block()
        val elapsedMs = (System.nanoTime() - start) / 1_000_000.0
        return result to elapsedMs
    }
}
