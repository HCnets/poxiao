package com.poxiao.app.ui

import com.poxiao.app.ui.rendercore.RenderTierOverride
import com.poxiao.app.ui.theme.PoxiaoThemePreset

internal data class PoxiaoAppUiState(
    val themePreset: PoxiaoThemePreset,
    val densityPreset: UiDensityPreset,
    val glassStrengthPreset: GlassStrengthPreset,
    val liquidGlassStylePreset: LiquidGlassStylePreset,
    val customBlur: Float,
    val customGlow: Float,
    val customAlpha: Float,
    val customHueOffset: Float,
    val customSaturation: Float,
    val gyroIntensity: Float = 1f,
    val gyroInvertX: Boolean = false,
    val gyroInvertY: Boolean = false,
    val isToxicInterviewMode: Boolean = false,
    val renderTierOverride: RenderTierOverride = RenderTierOverride.Auto,
    val onThemePresetChange: (PoxiaoThemePreset) -> Unit,
    val onDensityPresetChange: (UiDensityPreset) -> Unit,
    val onGlassStrengthChange: (GlassStrengthPreset) -> Unit,
    val onLiquidGlassStyleChange: (LiquidGlassStylePreset) -> Unit,
    val onCustomBlurChange: (Float) -> Unit,
    val onCustomGlowChange: (Float) -> Unit,
    val onCustomAlphaChange: (Float) -> Unit,
    val onCustomHueOffsetChange: (Float) -> Unit,
    val onCustomSaturationChange: (Float) -> Unit,
    val onGyroIntensityChange: (Float) -> Unit = {},
    val onGyroInvertXChange: (Boolean) -> Unit = {},
    val onGyroInvertYChange: (Boolean) -> Unit = {},
    val onToxicInterviewModeChange: (Boolean) -> Unit = {},
    val onRenderTierOverrideChange: (RenderTierOverride) -> Unit = {},
)
