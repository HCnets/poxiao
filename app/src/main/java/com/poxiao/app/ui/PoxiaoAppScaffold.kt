package com.poxiao.app.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import com.poxiao.app.ui.theme.PoxiaoThemePreset
import com.poxiao.app.ui.rememberPoxiaoAppScaffoldState

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun PoxiaoAppScaffold(
    poxiaoAppUiState: PoxiaoAppUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    editionCapabilities: EditionCapabilities,
    themePreset: PoxiaoThemePreset,
    densityPreset: UiDensityPreset,
    glassStrengthPreset: GlassStrengthPreset,
    liquidGlassStylePreset: LiquidGlassStylePreset,
    customBlur: Float,
    customGlow: Float,
    customAlpha: Float,
    customHueOffset: Float,
    customSaturation: Float,
    gyroIntensity: Float,
    gyroInvertX: Boolean,
    gyroInvertY: Boolean,
    onThemePresetChange: (PoxiaoThemePreset) -> Unit,
    onDensityPresetChange: (UiDensityPreset) -> Unit,
    onGlassStrengthChange: (GlassStrengthPreset) -> Unit,
    onLiquidGlassStyleChange: (LiquidGlassStylePreset) -> Unit,
    onCustomBlurChange: (Float) -> Unit,
    onCustomGlowChange: (Float) -> Unit,
    onCustomAlphaChange: (Float) -> Unit,
    onCustomHueOffsetChange: (Float) -> Unit,
    onCustomSaturationChange: (Float) -> Unit,
    onGyroIntensityChange: (Float) -> Unit,
    onGyroInvertXChange: (Boolean) -> Unit,
    onGyroInvertYChange: (Boolean) -> Unit,
) {
    val scaffoldState = rememberPoxiaoAppScaffoldState(editionCapabilities)
    PoxiaoAppScaffoldEffects(scaffoldState)
    PoxiaoAppScaffoldScene(
        poxiaoAppUiState = poxiaoAppUiState,
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        scaffoldState = scaffoldState,
        themePreset = themePreset,
        densityPreset = densityPreset,
        glassStrengthPreset = glassStrengthPreset,
        liquidGlassStylePreset = liquidGlassStylePreset,
        customBlur = customBlur,
        customGlow = customGlow,
        customAlpha = customAlpha,
        customHueOffset = customHueOffset,
        customSaturation = customSaturation,
        gyroIntensity = gyroIntensity,
        gyroInvertX = gyroInvertX,
        gyroInvertY = gyroInvertY,
        onThemePresetChange = onThemePresetChange,
        onDensityPresetChange = onDensityPresetChange,
        onGlassStrengthChange = onGlassStrengthChange,
        onLiquidGlassStyleChange = onLiquidGlassStyleChange,
        onCustomBlurChange = onCustomBlurChange,
        onCustomGlowChange = onCustomGlowChange,
        onCustomAlphaChange = onCustomAlphaChange,
        onCustomHueOffsetChange = onCustomHueOffsetChange,
        onCustomSaturationChange = onCustomSaturationChange,
        onGyroIntensityChange = onGyroIntensityChange,
        onGyroInvertXChange = onGyroInvertXChange,
        onGyroInvertYChange = onGyroInvertYChange,
    )
}
