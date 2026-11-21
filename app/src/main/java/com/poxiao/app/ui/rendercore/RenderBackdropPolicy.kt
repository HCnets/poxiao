package com.poxiao.app.ui.rendercore

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Render Core Backdrop 接入边界。
 *
 * 职责：
 * - 定义哪些 surface 合法使用 backdrop
 * - 定义 backdrop 的采样策略（共享 vs 独立）
 * - 为后续"共享 backdrop 采样"提供入口
 *
 * 设计原则：
 * - 不是 backdrop 引擎，只是策略声明
 * - 告诉 surface"你是否可以用 backdrop"以及"用哪种模式"
 * - 为后续阶段 D 的共享 backdrop 采样预留结构
 *
 * v1.29.0 Lens 阶段 C：最小可运行核心。
 */

/**
 * Backdrop 采样策略。
 */
enum class RenderBackdropPolicy(
    /** 是否允许使用 backdrop。 */
    val allowed: Boolean,
    /** 是否使用共享 backdrop 源（阶段 D 才会真正实现）。 */
    val useSharedSource: Boolean,
    /** 是否允许 vibrancy 效果。 */
    val allowVibrancy: Boolean,
    /** 是否允许 lens（refraction）效果。 */
    val allowLens: Boolean,
    /** 是否允许 blur 效果。 */
    val allowBlur: Boolean,
) {
    /**
     * 完整 backdrop：允许所有效果。
     * 用于当前活跃页面的 glass card。
     */
    Full(
        allowed = true,
        useSharedSource = false, // 阶段 D 才切换为 true
        allowVibrancy = true,
        allowLens = true,
        allowBlur = true,
    ),

    /**
     * 轻量 backdrop：仅 blur，无 vibrancy 和 lens。
     * 用于非关键 surface 或低预算场景。
     */
    Lightweight(
        allowed = true,
        useSharedSource = false,
        allowVibrancy = false,
        allowLens = false,
        allowBlur = true,
    ),

    /**
     * 无 backdrop：不使用任何 backdrop 效果。
     * 用于 app 退后台或窗口失焦。
     */
    None(
        allowed = false,
        useSharedSource = false,
        allowVibrancy = false,
        allowLens = false,
        allowBlur = false,
    ),
}

/**
 * Backdrop 策略的 CompositionLocal。
 *
 * 所有需要 backdrop 的 surface 通过此 Local 读取当前策略。
 * 在 [com.poxiao.app.ui.PoxiaoApp] 中根据 [RenderBudget] 提供。
 */
val LocalBackdropPolicy = staticCompositionLocalOf { RenderBackdropPolicy.Full }
