package com.poxiao.app.ui.rendercore

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Render Core 统一传感器驱动入口。
 *
 * 职责：
 * - 将传感器读取从组件私有逻辑收编为统一入口
 * - 提供受控的 parallax 值，组件不再各自私读传感器
 * - 为后续"motion source splitter"提供正式基座
 *
 * 设计原则：
 * - 传感器读取仍由 GyroScopeProvider 执行（不改传感器层）
 * - 但 parallax 的"是否使用"和"如何缩放"由 Render Core 统一控制
 * - 组件通过 [LocalMotionMode] + [LocalMaterialTokens] 获取受控的 parallax 值
 *
 * v1.29.0 Lens 阶段 D：真材质系统落地。
 */

/**
 * 运动桥接器：将传感器原始值转换为受控的 parallax 偏移。
 */
object RenderMotionBridge {

    /**
     * 计算受控的 parallax 偏移。
     *
     * @param rawX 传感器原始 X 值（来自 GyroOffsetState.x）
     * @param rawY 传感器原始 Y 值（来自 GyroOffsetState.y）
     * @param motionMode 当前动态模式
     * @param materialTokens 当前材质 token
     * @return 受控的 (offsetX, offsetY) 偏移量（已归一化到 [-1, 1]）
     */
    fun computeParallaxOffset(
        rawX: Float,
        rawY: Float,
        motionMode: RenderMotionMode,
        materialTokens: RenderMaterialTokens,
    ): Pair<Float, Float> {
        // 动态模式不允许传感器 parallax → 返回零偏移
        if (!motionMode.allowSensorParallax) {
            return 0f to 0f
        }

        // 材质 token 的 motionResponse 控制响应强度
        // motionResponse 范围 [0, 10]，映射到 [0.0, 1.0] 的缩放因子
        val responseScale = materialTokens.glassMotionResponse / 10f

        return (rawX * responseScale) to (rawY * responseScale)
    }

    /**
     * 是否应该应用 parallax。
     *
     * 统一判断逻辑：动态模式允许 + 材质 token 响应 > 0。
     */
    fun shouldApplyParallax(
        motionMode: RenderMotionMode,
        materialTokens: RenderMaterialTokens,
    ): Boolean {
        return motionMode.allowSensorParallax && materialTokens.glassMotionResponse > 0
    }
}
