package com.poxiao.app.ui.rendercore

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Render Core 中央渲染预算决策点。
 *
 * 职责：
 * - 为当前渲染上下文提供统一的"预算决策"入口
 * - 回答：是否允许高代价 backdrop、是否允许动画增强、是否允许传感器动态、是否应降级
 * - 所有 glass surface 和动画组件通过 [LocalRenderBudget] 读取决策
 *
 * 设计原则：
 * - 不是策略引擎，只是决策点：读取当前 UI 环境状态，输出明确的渲染模式
 * - 不持有状态，不产生副作用
 * - 通过 CompositionLocal 传递，所有组件可读取
 *
 * v1.29.0 Lens 阶段 C：最小可运行核心。
 */
object RenderBudgetGovernor {

    /**
     * 根据当前渲染上下文，计算出渲染预算。
     *
     * 此函数读取真实运行时状态，不再使用默认参数。
     * - [isWindowFocused]：真实窗口焦点状态，由调用方从 [LocalWindowInfo] 读取
     * - [isAppForeground]：真实 app 前后台状态，由调用方从生命周期监听获取
     *
     * 注意：此函数只负责 window/app 级别的预算。
     * 页面级 active 由 [LocalPageActive] + [RenderBudget.asPageBudget] 处理。
     */
    @Composable
    @ReadOnlyComposable
    fun computeBudget(
        isWindowFocused: Boolean,
        isAppForeground: Boolean,
    ): RenderBudget {
        // 窗口失焦或 app 退后台：最低预算，所有高代价路径关闭
        if (!isWindowFocused || !isAppForeground) {
            return RenderBudget.Suspended
        }

        // 窗口聚焦 + app 前台：完整预算（页面级降级由 LocalPageActive 处理）
        return RenderBudget.Full
    }
}

/**
 * 渲染预算等级。
 *
 * 从高到低：
 * - [Full]：允许所有高代价路径（backdrop、动画、传感器）
 * - [Static]：仅静态材质，不开启动态资源
 * - [Suspended]：最低预算，所有高代价路径关闭
 */
enum class RenderBudget(
    val allowBackdrop: Boolean,
    val allowMotion: Boolean,
    val allowAnimations: Boolean,
    val allowSensorParallax: Boolean,
    val renderMode: RenderMode,
) {
    /** 完整预算：允许所有高代价路径。 */
    Full(
        allowBackdrop = true,
        allowMotion = true,
        allowAnimations = true,
        allowSensorParallax = true,
        renderMode = RenderMode.High,
    ),

    /** 静态模式：仅静态材质，不开启动态资源。用于非当前页。 */
    Static(
        allowBackdrop = true,
        allowMotion = false,
        allowAnimations = false,
        allowSensorParallax = false,
        renderMode = RenderMode.Static,
    ),

    /** 暂停模式：所有高代价路径关闭。用于 app 退后台或窗口失焦。 */
    Suspended(
        allowBackdrop = false,
        allowMotion = false,
        allowAnimations = false,
        allowSensorParallax = false,
        renderMode = RenderMode.Suspended,
    );

    /**
     * 将页面级活跃状态合并到预算中。
     *
     * 如果页面不活跃，Full 降级为 Static（保留 backdrop 但关闭动态资源）。
     * 如果预算已经是 Static 或 Suspended，保持不变。
     */
    fun asPageBudget(isPageActive: Boolean): RenderBudget {
        if (!isPageActive && this == Full) {
            return Static
        }
        return this
    }
}

/**
 * 渲染模式。
 */
enum class RenderMode {
    /** 高质量渲染：允许所有效果。 */
    High,

    /** 静态渲染：仅静态材质，无动态效果。 */
    Static,

    /** 暂停渲染：所有效果关闭。 */
    Suspended,
}

/**
 * 渲染预算的 CompositionLocal。
 *
 * 所有 glass surface 和动画组件通过此 Local 读取当前渲染预算。
 * 在 [com.poxiao.app.ui.PoxiaoApp] 中通过 [RenderBudgetGovernor.computeBudget] 提供。
 */
val LocalRenderBudget = staticCompositionLocalOf { RenderBudget.Full }

/**
 * 页面级活跃状态。
 *
 * 由页面壳层（如 PoxiaoSectionHost）提供。
 * 组件通过此 Local 结合 [LocalRenderBudget] 判断当前页面是否活跃。
 */
val LocalPageActive = staticCompositionLocalOf { true }
