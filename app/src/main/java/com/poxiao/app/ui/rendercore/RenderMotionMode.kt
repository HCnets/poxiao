package com.poxiao.app.ui.rendercore

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Render Core Motion Source 边界收编。
 *
 * 职责：
 * - 定义当前渲染上下文允许的动态模式
 * - 为所有动态源（传感器、动画、交互反馈）提供统一 gate
 * - 组件不再各自决定是否开启动态，而是读取 [LocalMotionMode]
 *
 * 设计原则：
 * - 不是动画引擎，只是 gate：告诉组件"当前是否允许动态"
 * - 组件根据 gate 决定是否创建无限动画、是否读取传感器
 * - 通过 CompositionLocal 传递
 *
 * v1.29.0 Lens 阶段 C：最小可运行核心。
 */

/**
 * 动态模式：定义当前允许的动态源类型。
 */
enum class RenderMotionMode(
    /** 是否允许无限动画（glow、shimmer、orbit 等）。 */
    val allowInfiniteAnimations: Boolean,
    /** 是否允许传感器驱动的视差（陀螺仪/重力）。 */
    val allowSensorParallax: Boolean,
    /** 是否允许装饰性动画（呼吸、漂浮等）。 */
    val allowDecorativeAnimations: Boolean,
    /** 是否允许交互反馈动画（按压缩放等）。 */
    val allowInteractionAnimations: Boolean,
) {
    /**
     * 完整动态：允许所有动态源。
     * 用于当前活跃页面。
     */
    Full(
        allowInfiniteAnimations = true,
        allowSensorParallax = true,
        allowDecorativeAnimations = true,
        allowInteractionAnimations = true,
    ),

    /**
     * 交互优先：仅允许交互反馈动画，装饰性动画关闭。
     * 用于非当前页但仍需响应交互的场景。
     */
    InteractionOnly(
        allowInfiniteAnimations = false,
        allowSensorParallax = false,
        allowDecorativeAnimations = false,
        allowInteractionAnimations = true,
    ),

    /**
     * 静态模式：所有动态源关闭。
     * 用于非当前页或低预算场景。
     */
    Static(
        allowInfiniteAnimations = false,
        allowSensorParallax = false,
        allowDecorativeAnimations = false,
        allowInteractionAnimations = false,
    ),
}

/**
 * 动态模式的 CompositionLocal。
 *
 * 所有需要动态效果的组件通过此 Local 读取当前允许的动态模式。
 * 在 [com.poxiao.app.ui.PoxiaoApp] 中根据 [RenderBudget] 提供。
 */
val LocalMotionMode = staticCompositionLocalOf { RenderMotionMode.Full }
