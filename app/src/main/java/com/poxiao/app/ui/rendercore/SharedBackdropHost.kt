package com.poxiao.app.ui.rendercore

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Render Core Backdrop 采样管线入口。
 *
 * 职责：
 * - 提供 Shared / Local / None 三种 backdrop 路径
 * - 让 surface 根据 source type 决定使用哪种 backdrop 采样方式
 *
 * 三种路径的真实行为：
 * - [BackdropSourceType.Shared]：使用全局共享 backdrop host，走完整 vibrancy + blur + lens 管线
 * - [BackdropSourceType.Local]：软件局部采样路径，走 scene recipe + drawWithCache 的局部采样与可降级复用
 * - [BackdropSourceType.None]：关闭所有 backdrop 效果，仅保留基本 tint
 *
 * v1.29.0 Lens 阶段 E：Local 路径改为安全的软件采样实现，规避原生 local host 兼容性风险。
 */

/**
 * Backdrop 源类型：定义 surface 从哪里获取 backdrop。
 *
 * 三种类型在 LiquidGlassSurface 中有不同的渲染路径。
 * - Shared：走原生共享 backdrop 采样管线
 * - Local：走软件局部采样与缓存复用
 * - None：无 backdrop
 */
enum class BackdropSourceType {
    /** 使用全局共享 backdrop host，走完整 vibrancy + blur + lens 管线。 */
    Shared,
    /** 软件局部采样路径，走 scene recipe + drawWithCache 复用，不走原生 local host。 */
    Local,
    /** 关闭所有 backdrop 效果，仅保留基本 tint。 */
    None,
}

/**
 * 共享 backdrop 的 CompositionLocal。
 *
 * 所有需要 backdrop 的 surface 通过此 Local 读取当前 backdrop 源类型。
 * 在 [com.poxiao.app.ui.PoxiaoApp] 中根据预算和策略提供。
 */
val LocalBackdropSource = staticCompositionLocalOf { BackdropSourceType.Shared }

/**
 * Backdrop 采样管线：提供统一的 backdrop 采样入口。
 *
 * 三种路径在 LiquidGlassSurface 中的真实行为：
 * - [Shared]：使用全局 backdrop 对象，调用 drawBackdrop 完整管线
 * - [Local]：使用软件局部采样与缓存复用，避免原生 local backdrop 崩溃风险
 * - [None]：跳过所有 backdrop 相关绘制
 */
object SharedBackdropHost {

    /**
     * 根据材质 token 的 backdrop 模式和预算，决定实际的 backdrop 源类型。
     *
     * 决策逻辑：
     * - 预算不允许 backdrop → None
     * - 材质模式为 None → None
     * - 材质模式为 Lightweight → Local（软件局部采样路径）
     * - 材质模式为 Standard → Shared（完整管线）
     */
    fun resolveSource(
        backdropMode: GlassBackdropMode,
        budget: RenderBudget,
    ): BackdropSourceType {
        if (!budget.allowBackdrop) {
            return BackdropSourceType.None
        }
        return when (backdropMode) {
            GlassBackdropMode.Standard -> BackdropSourceType.Shared
            GlassBackdropMode.Lightweight -> BackdropSourceType.Local
            GlassBackdropMode.None -> BackdropSourceType.None
        }
    }
}
