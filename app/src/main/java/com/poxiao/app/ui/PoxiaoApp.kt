
package com.poxiao.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.theme.PoxiaoTheme
import com.poxiao.app.ui.interactions.rememberHapticManager
import com.poxiao.app.ui.EditionCapabilities
import com.poxiao.app.ui.editionCapabilitiesFromBuildConfig

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)
@Composable
fun PoxiaoApp() {
    val context = LocalContext.current
    val uiState = rememberPoxiaoAppUiState(context)
    val editionCapabilities = editionCapabilitiesFromBuildConfig()
    
    // 全局高斯模糊状态（用于弹窗、抽屉等底层遮罩）
    var blurRadius by remember { mutableStateOf(0.dp) }

    LaunchedEffect(Unit) {
        refreshLocalReminderSchedule(context)
    }

    PoxiaoTheme(
        preset = uiState.themePreset,
        customHueOffset = uiState.customHueOffset,
        customSaturation = uiState.customSaturation,
        isToxicInterviewMode = uiState.isToxicInterviewMode,
    ) {
        GyroScopeProvider(
            intensity = uiState.gyroIntensity,
            invertX = uiState.gyroInvertX,
            invertY = uiState.gyroInvertY,
        ) {
            // 屏蔽 Android 原生的丑陋 Overscroll 水波纹，提升 iOS 级的滑动弹性阻尼感
            CompositionLocalProvider(
                LocalUiDensityPreset provides uiState.densityPreset,
                LocalGlassStrengthPreset provides uiState.glassStrengthPreset,
                LocalLiquidGlassStylePreset provides uiState.liquidGlassStylePreset,
                LocalCustomBlur provides uiState.customBlur,
                LocalCustomGlow provides uiState.customGlow,
                LocalCustomAlpha provides uiState.customAlpha,
                LocalGyroIntensity provides uiState.gyroIntensity,
                LocalGyroInvertX provides uiState.gyroInvertX,
                LocalGyroInvertY provides uiState.gyroInvertY,
                androidx.compose.foundation.LocalOverscrollFactory provides null,
            ) {
                SharedTransitionLayout {
                    AnimatedVisibility(visible = true) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                // Edge-to-Edge: 让内容延伸到状态栏和导航栏下方，但在顶层 Box 避开它们，
                                // 确保子组件不会被物理刘海/药丸遮挡
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .blur(radius = blurRadius, edgeTreatment = androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
                        ) {
                            PoxiaoAppScaffold(
                                poxiaoAppUiState = uiState,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = this@AnimatedVisibility,
                                editionCapabilities = editionCapabilities,
                            themePreset = uiState.themePreset,
                            densityPreset = uiState.densityPreset,
                            glassStrengthPreset = uiState.glassStrengthPreset,
                            liquidGlassStylePreset = uiState.liquidGlassStylePreset,
                            customBlur = uiState.customBlur,
                            customGlow = uiState.customGlow,
                            customAlpha = uiState.customAlpha,
                            customHueOffset = uiState.customHueOffset,
                            customSaturation = uiState.customSaturation,
                    gyroIntensity = uiState.gyroIntensity,
                    gyroInvertX = uiState.gyroInvertX,
                    gyroInvertY = uiState.gyroInvertY,
                    onThemePresetChange = uiState.onThemePresetChange,
                            onDensityPresetChange = uiState.onDensityPresetChange,
                            onGlassStrengthChange = uiState.onGlassStrengthChange,
                            onLiquidGlassStyleChange = uiState.onLiquidGlassStyleChange,
                            onCustomBlurChange = uiState.onCustomBlurChange,
                            onCustomGlowChange = uiState.onCustomGlowChange,
                            onCustomAlphaChange = uiState.onCustomAlphaChange,
                            onCustomHueOffsetChange = uiState.onCustomHueOffsetChange,
                            onCustomSaturationChange = uiState.onCustomSaturationChange,
                            onGyroIntensityChange = uiState.onGyroIntensityChange,
                            onGyroInvertXChange = uiState.onGyroInvertXChange,
                            onGyroInvertYChange = uiState.onGyroInvertYChange,
                        )
                        }
                    }
                }
            }
        }
    }
}
