package com.poxiao.app.ui.rendercore

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Render Core Material Token System。
 *
 * 职责：
 * - 定义统一的材质 token，取代分散在各 surface 中的硬编码参数
 * - 让材质决策集中化，而非散落在 14 个 LiquidGlassSurface 参数中
 * - 为后续"真 Liquid Glass 材质系统"提供正式基座
 *
 * 设计原则：
 * - token 是声明性的：描述材质应该"是什么"，而非"怎么做"
 * - 渲染层（LiquidGlassSurface）负责将 token 翻译为实际 GPU 参数
 * - 不同 style preset 可以覆盖同一 token 的值，但 token 维度统一
 *
 * v1.29.0 Lens 阶段 D：真材质系统落地。
 */

/**
 * 材质 token 集：描述一个 glass surface 的材质属性。
 *
 * 这些 token 替代了之前散落在各处的：
 * - `blurRadius` (dp)
 * - `refractionHeight` / `refractionAmount` (dp)
 * - `highlightAlpha` (float)
 * - `tint` / `glowColor` / `borderColor` (Color)
 * - 以及各种 style preset 的 scale 乘数
 *
 * 现在 surface 只需声明自己的 [RenderSurfaceRole]，
 * 材质系统根据 role + style preset + budget 自动计算实际渲染参数。
 */
data class RenderMaterialTokens(
    /** 玻璃深度：控制 blur 半径的基础值。0 = 无模糊，10 = 最深模糊。 */
    val glassDepth: Int = 6,
    /** 玻璃霜度：控制表面微观纹理的粗糙度。0 = 完全光滑，10 = 最粗糙。 */
    val glassFrost: Int = 3,
    /** 边缘能量：控制边缘高光的强度。0 = 无高光，10 = 最强高光。 */
    val glassEdgeEnergy: Int = 5,
    /** 镜面反射：控制 specular highlight 的强度。0 = 无 specular，10 = 最强。 */
    val glassSpecular: Int = 4,
    /** 折射强度：控制 lens refraction 的量。0 = 无折射，10 = 最强折射。 */
    val glassRefraction: Int = 5,
    /** 噪点密度：控制表面噪点纹理的密度。0 = 无噪点，10 = 最密。 */
    val glassNoise: Int = 0,
    /** backdrop 采样模式。 */
    val glassBackdropMode: GlassBackdropMode = GlassBackdropMode.Standard,
    /** 运动响应：控制传感器 parallax 的响应强度。0 = 无响应，10 = 最强响应。 */
    val glassMotionResponse: Int = 5,
)

/**
 * Backdrop 采样模式。
 */
enum class GlassBackdropMode {
    /** 标准模式：完整 backdrop 效果（vibrancy + blur + lens）。 */
    Standard,
    /** 轻量模式：走轻量局部采样，关闭 vibrancy 和 lens。 */
    Lightweight,
    /** 无 backdrop：不使用任何 backdrop 效果。 */
    None,
}

/**
 * 材质 token 的 CompositionLocal。
 *
 * 所有 glass surface 通过此 Local 读取当前材质 token。
 * 在 [com.poxiao.app.ui.PoxiaoApp] 中根据 style preset 提供。
 */
val LocalMaterialTokens = staticCompositionLocalOf { RenderMaterialTokens() }

/**
 * 材质 profile：将 style preset + glass strength 映射为材质 token。
 *
 * 这是"真材质系统"的核心：不再让 surface 自己决定 blur/refraction，
 * 而是通过 profile 统一生成 token。
 */
object RenderMaterialProfile {

    /**
     * 根据 style preset 和 glass strength，生成材质 token。
     */
    internal fun from(
        stylePreset: com.poxiao.app.ui.LiquidGlassStylePreset,
        glassStrength: com.poxiao.app.ui.GlassStrengthPreset,
    ): RenderMaterialTokens {
        // 基础深度：由 style preset 的 blurScale 决定
        val baseDepth = when (stylePreset) {
            com.poxiao.app.ui.LiquidGlassStylePreset.Aura -> 7
            com.poxiao.app.ui.LiquidGlassStylePreset.Glacier -> 4
            com.poxiao.app.ui.LiquidGlassStylePreset.Obsidian -> 2
        }

        // 霜度：Aura 最霜，Glacier 中等，Obsidian 最光滑
        val frost = when (stylePreset) {
            com.poxiao.app.ui.LiquidGlassStylePreset.Aura -> 5
            com.poxiao.app.ui.LiquidGlassStylePreset.Glacier -> 3
            com.poxiao.app.ui.LiquidGlassStylePreset.Obsidian -> 1
        }

        // 边缘能量：Obsidian 最强，Glacier 中等，Aura 最弱
        val edgeEnergy = when (stylePreset) {
            com.poxiao.app.ui.LiquidGlassStylePreset.Aura -> 3
            com.poxiao.app.ui.LiquidGlassStylePreset.Glacier -> 4
            com.poxiao.app.ui.LiquidGlassStylePreset.Obsidian -> 8
        }

        // specular：Glacier 最强（冰晶感），Aura 中等，Obsidian 最弱
        val specular = when (stylePreset) {
            com.poxiao.app.ui.LiquidGlassStylePreset.Aura -> 4
            com.poxiao.app.ui.LiquidGlassStylePreset.Glacier -> 6
            com.poxiao.app.ui.LiquidGlassStylePreset.Obsidian -> 2
        }

        // 折射：Glacier 最强，Aura 中等，Obsidian 最弱
        val refraction = when (stylePreset) {
            com.poxiao.app.ui.LiquidGlassStylePreset.Aura -> 4
            com.poxiao.app.ui.LiquidGlassStylePreset.Glacier -> 6
            com.poxiao.app.ui.LiquidGlassStylePreset.Obsidian -> 1
        }

        // 运动响应：统一为中等（后续可由用户偏好控制）
        val motionResponse = 5

        // glassStrength 调整深度
        val strengthMultiplier = when (glassStrength) {
            com.poxiao.app.ui.GlassStrengthPreset.Crisp -> 0.85f
            com.poxiao.app.ui.GlassStrengthPreset.Balanced -> 1.0f
            com.poxiao.app.ui.GlassStrengthPreset.Lush -> 1.15f
        }

        // backdrop 模式：根据材质档案决定效果组合
        // - Aura（星辉雾晶）：完整玻璃效果（vibrancy + blur + lens）
        // - Glacier（冰川透镜）：轻量局部采样，关闭 vibrancy/lens，保留更硬朗的冷白材质层次
        // - Obsidian（深邃星瞳）：轻量局部采样，关闭 vibrancy/lens，保留暗色材质与边缘能量
        val backdropMode = when (stylePreset) {
            com.poxiao.app.ui.LiquidGlassStylePreset.Aura -> GlassBackdropMode.Standard
            com.poxiao.app.ui.LiquidGlassStylePreset.Glacier -> GlassBackdropMode.Lightweight
            com.poxiao.app.ui.LiquidGlassStylePreset.Obsidian -> GlassBackdropMode.Lightweight
        }

        // 噪点：Aura 最密（霜感），Glacier 中等，Obsidian 最少（暗黑光滑）
        val noise = when (stylePreset) {
            com.poxiao.app.ui.LiquidGlassStylePreset.Aura -> 4
            com.poxiao.app.ui.LiquidGlassStylePreset.Glacier -> 2
            com.poxiao.app.ui.LiquidGlassStylePreset.Obsidian -> 1
        }

        return RenderMaterialTokens(
            glassDepth = (baseDepth * strengthMultiplier).toInt().coerceIn(0, 10),
            glassFrost = frost,
            glassEdgeEnergy = edgeEnergy,
            glassSpecular = specular,
            glassRefraction = refraction,
            glassNoise = noise,
            glassBackdropMode = backdropMode,
            glassMotionResponse = motionResponse,
        )
    }
}
