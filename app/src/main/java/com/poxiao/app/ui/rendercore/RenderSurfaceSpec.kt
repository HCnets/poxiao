package com.poxiao.app.ui.rendercore

/**
 * Render Core Surface 声明与角色定义。
 *
 * 职责：
 * - 定义 surface 的角色和所需的渲染能力
 * - 让 surface 不再私有硬编码高代价参数，而是通过统一声明获取
 * - 为后续"共享 backdrop 采样"和"材质 token 系统"提供入口
 *
 * 设计原则：
 * - 每个 glass surface 声明自己的 [RenderSurfaceRole]
 * - [RenderBudgetGovernor] 根据角色和预算决定实际渲染参数
 * - 不直接控制渲染，只是声明意图
 *
 * v1.29.0 Lens 阶段 C：最小可运行核心。
 */

/**
 * Surface 角色：声明 surface 在渲染体系中的位置和能力需求。
 *
 * 每个角色对应一组默认的渲染参数，可被 [RenderBudgetGovernor] 根据预算覆盖。
 */
enum class RenderSurfaceRole(
    /** 是否需要 backdrop 采样（blur + refraction）。 */
    val needsBackdrop: Boolean,
    /** 是否需要传感器驱动的视差。 */
    val needsSensorParallax: Boolean,
    /** 是否需要动态动画（glow、shimmer 等）。 */
    val needsDynamicEffects: Boolean,
    /** 默认 blur 半径（dp），可被预算覆盖。 */
    val defaultBlurRadiusDp: Int,
    /** 默认 refraction 高度（dp）。 */
    val defaultRefractionHeightDp: Int,
    /** 默认 refraction 量（dp）。 */
    val defaultRefractionAmountDp: Int,
) {
    /**
     * 全功能 glass card：需要所有效果。
     * 用于首页核心模块卡片、Pomodoro 主 surface。
     */
    GlassCard(
        needsBackdrop = true,
        needsSensorParallax = true,
        needsDynamicEffects = false,
        defaultBlurRadiusDp = 8,
        defaultRefractionHeightDp = 8,
        defaultRefractionAmountDp = 10,
    ),

    /**
     * Dock 外层：需要 backdrop，但不需要传感器视差。
     */
    DockBar(
        needsBackdrop = true,
        needsSensorParallax = false,
        needsDynamicEffects = false,
        defaultBlurRadiusDp = 14,
        defaultRefractionHeightDp = 10,
        defaultRefractionAmountDp = 12,
    ),

    /**
     * Dock 选择 pill：需要 backdrop，支持动态效果。
     */
    DockPill(
        needsBackdrop = true,
        needsSensorParallax = false,
        needsDynamicEffects = true,
        defaultBlurRadiusDp = 12,
        defaultRefractionHeightDp = 8,
        defaultRefractionAmountDp = 12,
    ),

    /**
     * 侧边栏面板：需要 backdrop，高 blur。
     */
    SidePanel(
        needsBackdrop = true,
        needsSensorParallax = false,
        needsDynamicEffects = false,
        defaultBlurRadiusDp = 32,
        defaultRefractionHeightDp = 16,
        defaultRefractionAmountDp = 24,
    ),

    /**
     * 轻量装饰 surface：不需要 backdrop，仅基本 tint。
     * 用于非关键装饰元素。
     */
    Decorative(
        needsBackdrop = false,
        needsSensorParallax = false,
        needsDynamicEffects = false,
        defaultBlurRadiusDp = 0,
        defaultRefractionHeightDp = 0,
        defaultRefractionAmountDp = 0,
    ),
}

/**
 * Surface 渲染配置：由 [RenderSurfaceRole] + [RenderBudget] 共同决定。
 *
 * 这是 surface 实际使用的渲染参数，而非硬编码值。
 */
data class RenderSurfaceConfig(
    /** 是否启用 backdrop 采样。 */
    val enableBackdrop: Boolean,
    /** 是否启用传感器视差。 */
    val enableSensorParallax: Boolean,
    /** 是否启用动态效果。 */
    val enableDynamicEffects: Boolean,
    /** 实际 blur 半径（dp）。 */
    val blurRadiusDp: Int,
    /** 实际 refraction 高度（dp）。 */
    val refractionHeightDp: Int,
    /** 实际 refraction 量（dp）。 */
    val refractionAmountDp: Int,
) {
    companion object {
        /**
         * 根据角色和预算，计算实际渲染配置。
         */
        fun from(role: RenderSurfaceRole, budget: RenderBudget): RenderSurfaceConfig {
            return RenderSurfaceConfig(
                enableBackdrop = role.needsBackdrop && budget.allowBackdrop,
                enableSensorParallax = role.needsSensorParallax && budget.allowSensorParallax,
                enableDynamicEffects = role.needsDynamicEffects && budget.allowMotion,
                blurRadiusDp = if (budget.allowBackdrop) role.defaultBlurRadiusDp else 0,
                refractionHeightDp = if (budget.allowBackdrop) role.defaultRefractionHeightDp else 0,
                refractionAmountDp = if (budget.allowBackdrop) role.defaultRefractionAmountDp else 0,
            )
        }
    }
}
