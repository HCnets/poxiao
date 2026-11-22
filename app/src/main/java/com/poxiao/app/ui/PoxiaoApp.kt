
package com.poxiao.app.ui
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.poxiao.app.ui.rendercore.BackdropSourceType
import com.poxiao.app.ui.rendercore.LocalBackdropPolicy
import com.poxiao.app.ui.rendercore.LocalBackdropSource
import com.poxiao.app.ui.rendercore.LocalMaterialTokens
import com.poxiao.app.ui.rendercore.LocalMotionMode
import com.poxiao.app.ui.rendercore.LocalRenderBudget
import com.poxiao.app.ui.rendercore.LocalRenderTier
import com.poxiao.app.ui.rendercore.RenderBackdropPolicy
import com.poxiao.app.ui.rendercore.RenderBudget
import com.poxiao.app.ui.rendercore.RenderBudgetGovernor
import com.poxiao.app.ui.rendercore.RenderMaterialProfile
import com.poxiao.app.ui.rendercore.RenderMotionMode
import com.poxiao.app.ui.rendercore.RenderTier
import com.poxiao.app.ui.rendercore.RenderTierDetector
import com.poxiao.app.ui.rendercore.RenderTierOverride
import com.poxiao.app.ui.rendercore.SharedBackdropHost
import com.poxiao.app.ui.theme.PoxiaoTheme
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.ui.interactions.rememberHapticManager
import com.poxiao.app.ui.EditionCapabilities
import com.poxiao.app.ui.editionCapabilitiesFromBuildConfig

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)
@Composable
fun PoxiaoApp() {
    val context = LocalContext.current
    val uiState = rememberPoxiaoAppUiState(context)
    val editionCapabilities = editionCapabilitiesFromBuildConfig()
    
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
            // Render Core：读取真实环境状态计算预算。
            val isWindowFocused = LocalWindowInfo.current.isWindowFocused
            val lifecycleOwner = LocalLifecycleOwner.current
            var isAppForeground by remember { mutableStateOf(true) }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> isAppForeground = true
                        Lifecycle.Event.ON_STOP -> isAppForeground = false
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            val budget = RenderBudgetGovernor.computeBudget(
                isWindowFocused = isWindowFocused,
                isAppForeground = isAppForeground,
            )
            
            // 材质系统：根据 style preset + glass strength 生成材质 token
            val materialTokens = RenderMaterialProfile.from(
                stylePreset = uiState.liquidGlassStylePreset,
                glassStrength = uiState.glassStrengthPreset,
            )
            
            // 共享 backdrop 源：根据预算决定
            val backdropSource = SharedBackdropHost.resolveSource(
                backdropMode = materialTokens.glassBackdropMode,
                budget = budget,
            )
            
            // 设备分档：自动判定 + 用户手动覆盖
            // 自动判定基于省电模式、内存等级等设备信号
            // 用户手动覆盖优先于自动判定
            val renderTier = RenderTierDetector.resolve(
                override = uiState.renderTierOverride,
                context = context,
            )
            
            CompositionLocalProvider(
                LocalRenderBudget provides budget,
                LocalMaterialTokens provides materialTokens,
                LocalBackdropSource provides backdropSource,
                LocalRenderTier provides renderTier,
                LocalMotionMode provides when (budget) {
                    RenderBudget.Full -> RenderMotionMode.Full
                    RenderBudget.Static -> RenderMotionMode.InteractionOnly
                    RenderBudget.Suspended -> RenderMotionMode.Static
                },
                LocalBackdropPolicy provides when (budget) {
                    RenderBudget.Full -> RenderBackdropPolicy.Full
                    RenderBudget.Static -> RenderBackdropPolicy.Lightweight
                    RenderBudget.Suspended -> RenderBackdropPolicy.None
                },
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
                                // 状态栏区域由根背景填充；否则透明状态栏会露出 AppCompat 的灰色 windowBackground。
                                .background(PoxiaoThemeState.palette.backgroundTop)
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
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
