package com.poxiao.app.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.poxiao.app.ui.rendercore.RenderTierOverride
import com.poxiao.app.ui.theme.PoxiaoThemePreset

@Composable
internal fun rememberPoxiaoAppUiState(
    context: Context,
): PoxiaoAppUiState {
    val uiPrefs = remember { context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE) }
    var themePreset by remember {
        mutableStateOf(
            runCatching {
                PoxiaoThemePreset.valueOf(uiPrefs.getString("theme_preset", PoxiaoThemePreset.Forest.name).orEmpty())
            }.getOrDefault(PoxiaoThemePreset.Forest),
        )
    }
    var densityPreset by remember {
        mutableStateOf(
            runCatching {
                UiDensityPreset.valueOf(uiPrefs.getString("density_preset", UiDensityPreset.Comfortable.name).orEmpty())
            }.getOrDefault(UiDensityPreset.Comfortable),
        )
    }
    var glassStrengthPreset by remember {
        mutableStateOf(
            runCatching {
                GlassStrengthPreset.valueOf(uiPrefs.getString("glass_preset", GlassStrengthPreset.Balanced.name).orEmpty())
            }.getOrDefault(GlassStrengthPreset.Balanced),
        )
    }
    var liquidGlassStylePreset by remember {
        mutableStateOf(
            runCatching {
                LiquidGlassStylePreset.valueOf(
                    uiPrefs.getString("liquid_glass_style", LiquidGlassStylePreset.Glacier.name).orEmpty(),
                )
            }.getOrDefault(LiquidGlassStylePreset.Glacier),
        )
    }

    var customBlur by remember { mutableStateOf(uiPrefs.getFloat("custom_blur", 1f)) }
    var customGlow by remember { mutableStateOf(uiPrefs.getFloat("custom_glow", 1f)) }
    var customAlpha by remember { mutableStateOf(uiPrefs.getFloat("custom_alpha", 1f)) }
    var customHueOffset by remember { mutableStateOf(uiPrefs.getFloat("custom_hue_offset", 0f)) }
    var customSaturation by remember { mutableStateOf(uiPrefs.getFloat("custom_saturation", 1f)) }
    var gyroIntensity by remember { mutableStateOf(uiPrefs.getFloat("gyro_intensity", 1f)) }
    var gyroInvertX by remember { mutableStateOf(uiPrefs.getBoolean("gyro_invert_x", false)) }
    var gyroInvertY by remember { mutableStateOf(uiPrefs.getBoolean("gyro_invert_y", false)) }
    var isToxicInterviewMode by remember { mutableStateOf(uiPrefs.getBoolean("isToxicInterviewMode", false)) }
    var renderTierOverride by remember {
        mutableStateOf(
            runCatching {
                RenderTierOverride.valueOf(uiPrefs.getString("render_tier_override", RenderTierOverride.Auto.name).orEmpty())
            }.getOrDefault(RenderTierOverride.Auto),
        )
    }

    return PoxiaoAppUiState(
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
        onThemePresetChange = {
            themePreset = it
            uiPrefs.edit().putString("theme_preset", it.name).apply()
        },
        onDensityPresetChange = {
            densityPreset = it
            uiPrefs.edit().putString("density_preset", it.name).apply()
        },
        onGlassStrengthChange = {
            glassStrengthPreset = it
            uiPrefs.edit().putString("glass_preset", it.name).apply()
        },
        onLiquidGlassStyleChange = {
            liquidGlassStylePreset = it
            uiPrefs.edit().putString("liquid_glass_style", it.name).apply()
        },
        onCustomBlurChange = {
            customBlur = it
            uiPrefs.edit().putFloat("custom_blur", it).apply()
        },
        onCustomGlowChange = {
            customGlow = it
            uiPrefs.edit().putFloat("custom_glow", it).apply()
        },
        onCustomAlphaChange = {
            customAlpha = it
            uiPrefs.edit().putFloat("custom_alpha", it).apply()
        },
        onCustomHueOffsetChange = {
            customHueOffset = it
            uiPrefs.edit().putFloat("custom_hue_offset", it).apply()
        },
        onCustomSaturationChange = {
            customSaturation = it
            uiPrefs.edit().putFloat("custom_saturation", it).apply()
        },
        onGyroIntensityChange = {
            gyroIntensity = it
            uiPrefs.edit().putFloat("gyro_intensity", it).apply()
        },
        onGyroInvertXChange = {
            gyroInvertX = it
            uiPrefs.edit().putBoolean("gyro_invert_x", it).apply()
        },
        onGyroInvertYChange = {
            gyroInvertY = it
            uiPrefs.edit().putBoolean("gyro_invert_y", it).apply()
        },
        isToxicInterviewMode = isToxicInterviewMode,
        renderTierOverride = renderTierOverride,
        onToxicInterviewModeChange = {
            isToxicInterviewMode = it
            uiPrefs.edit().putBoolean("isToxicInterviewMode", it).apply()
        },
        onRenderTierOverrideChange = {
            renderTierOverride = it
            uiPrefs.edit().putString("render_tier_override", it.name).apply()
        },
    )
}
