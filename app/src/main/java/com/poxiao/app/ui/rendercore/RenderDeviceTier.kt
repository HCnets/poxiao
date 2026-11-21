package com.poxiao.app.ui.rendercore

import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Render Core 设备分档系统。
 *
 * 职责：
 * - 根据设备性能等级调整 Render Core 的决策
 * - 让高端设备获得完整材质效果，低端设备自动降级
 * - 为用户提供手动选择渲染档位的能力
 *
 * 决策逻辑：
 * - 自动判定基于：省电模式、内存等级、设备能力
 * - 用户手动覆盖优先于自动判定
 * - 省电档形成明显降级：关闭动态效果、大幅降低 blur/refraction
 *
 * v1.29.0 Lens 阶段 E：设备分档第一版。
 */

/**
 * 渲染档位。
 */
enum class RenderTier(
    /** 档位名称。 */
    val displayName: String,
    /** blur 强度缩放因子。 */
    val blurScale: Float,
    /** refraction 强度缩放因子。 */
    val refractionScale: Float,
    /** parallax 强度缩放因子。 */
    val parallaxScale: Float,
    /** 是否允许 backdrop 效果。 */
    val allowBackdrop: Boolean,
    /** 是否允许动态效果。 */
    val allowMotion: Boolean,
) {
    /**
     * 高性能档：完整效果。
     * 适合高端设备，允许所有材质效果。
     */
    High(
        displayName = "高性能",
        blurScale = 1.0f,
        refractionScale = 1.0f,
        parallaxScale = 1.0f,
        allowBackdrop = true,
        allowMotion = true,
    ),

    /**
     * 平衡档：适度降级。
     * 适合中端设备，降低 blur 和 refraction 强度。
     */
    Balanced(
        displayName = "平衡",
        blurScale = 0.7f,
        refractionScale = 0.6f,
        parallaxScale = 0.7f,
        allowBackdrop = true,
        allowMotion = true,
    ),

    /**
     * 省电档：最大降级。
     * 适合低端设备或省电模式，关闭高代价效果。
     */
    PowerSaving(
        displayName = "省电",
        blurScale = 0.3f,
        refractionScale = 0.2f,
        parallaxScale = 0.0f,
        allowBackdrop = false,
        allowMotion = false,
    ),
}

/**
 * 用户手动覆盖选项。
 */
enum class RenderTierOverride(
    val displayName: String,
) {
    /** 自动判定（基于设备能力）。 */
    Auto("自动"),
    /** 高性能。 */
    High("高性能"),
    /** 平衡。 */
    Balanced("平衡"),
    /** 省电。 */
    PowerSaving("省电"),
}

/**
 * 设备分档判定器。
 *
 * 自动判定逻辑：
 * 1. 检查省电模式 → PowerSaving
 * 2. 检查内存等级（< 4GB → PowerSaving，< 6GB → Balanced）
 * 3. 默认 High
 */
object RenderTierDetector {

    /**
     * 自动判定设备的渲染档位。
     *
     * @param context Android Context
     * @return 自动判定的渲染档位
     */
    fun detect(context: Context): RenderTier {
        // 1. 检查省电模式
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (powerManager?.isPowerSaveMode == true) {
            return RenderTier.PowerSaving
        }

        // 2. 检查内存等级
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (activityManager != null) {
            val memInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memInfo)
            val totalMemGB = memInfo.totalMem / (1024L * 1024L * 1024L)
            when {
                totalMemGB < 4 -> return RenderTier.PowerSaving
                totalMemGB < 6 -> return RenderTier.Balanced
            }
        }

        // 3. 默认高性能
        return RenderTier.High
    }

    /**
     * 根据用户覆盖和自动判定，计算最终渲染档位。
     *
     * @param override 用户手动覆盖选项
     * @param context Android Context
     * @return 最终渲染档位
     */
    fun resolve(override: RenderTierOverride, context: Context): RenderTier {
        return when (override) {
            RenderTierOverride.Auto -> detect(context)
            RenderTierOverride.High -> RenderTier.High
            RenderTierOverride.Balanced -> RenderTier.Balanced
            RenderTierOverride.PowerSaving -> RenderTier.PowerSaving
        }
    }
}

/**
 * 渲染档位的 CompositionLocal。
 *
 * 所有需要根据设备性能调整的组件通过此 Local 读取当前档位。
 * 在 [com.poxiao.app.ui.PoxiaoApp] 中提供。
 */
val LocalRenderTier = staticCompositionLocalOf { RenderTier.High }
