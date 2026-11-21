package com.poxiao.app.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.poxiao.app.ui.rendercore.BackdropSourceType
import com.poxiao.app.ui.rendercore.GlassBackdropMode
import com.poxiao.app.ui.rendercore.LocalBackdropPolicy
import com.poxiao.app.ui.rendercore.LocalBackdropSource
import com.poxiao.app.ui.rendercore.LocalMaterialTokens
import com.poxiao.app.ui.rendercore.LocalMotionMode
import com.poxiao.app.ui.rendercore.LocalPageActive
import com.poxiao.app.ui.rendercore.LocalRenderBudget
import com.poxiao.app.ui.rendercore.LocalRenderTier
import com.poxiao.app.ui.rendercore.RenderMotionBridge
import com.poxiao.app.ui.rendercore.RenderSurfaceConfig
import com.poxiao.app.ui.rendercore.RenderSurfaceRole
import com.poxiao.app.ui.theme.PoxiaoPalette
import com.poxiao.app.ui.theme.PoxiaoThemeState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * 陀螺仪偏移量数据类
 */
class GyroOffsetState {
    var x by mutableStateOf(0f)
    var y by mutableStateOf(0f)
}

/**
 * 全局陀螺仪 CompositionLocal
 */
val LocalGyroOffset = staticCompositionLocalOf { GyroOffsetState() }
val LocalGyroIntensity = staticCompositionLocalOf { 1f }
val LocalGyroInvertX = staticCompositionLocalOf { false }
val LocalGyroInvertY = staticCompositionLocalOf { false }

@Composable
fun GyroScopeProvider(
    intensity: Float = LocalGyroIntensity.current,
    invertX: Boolean = LocalGyroInvertX.current,
    invertY: Boolean = LocalGyroInvertY.current,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val gyroState = remember { GyroOffsetState() }
    
    // 使用 rememberUpdatedState 保证在 DisposableEffect 中总是能读到最新的配置
    val currentIntensity by androidx.compose.runtime.rememberUpdatedState(intensity)
    val currentInvertX by androidx.compose.runtime.rememberUpdatedState(invertX)
    val currentInvertY by androidx.compose.runtime.rememberUpdatedState(invertY)

    DisposableEffect(lifecycleOwner) {
        // 用于低通滤波的平滑状态
        var smoothedRoll = 0f
        var smoothedPitch = 0f
        
        // 初始校准参考值
        var baseRoll: Float? = null
        var basePitch: Float? = null
        
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null) return
                
                // GRAVITY 传感器返回的是各轴的重力加速度 (m/s^2)
                val pitch = event.values[1] // Y轴，上下倾斜
                val roll = event.values[0]  // X轴，左右倾斜

                // 1. 动态自适应基准面
                if (baseRoll == null || basePitch == null) {
                    baseRoll = roll
                    basePitch = pitch
                } else {
                    baseRoll = baseRoll!! * 0.995f + roll * 0.005f
                    basePitch = basePitch!! * 0.995f + pitch * 0.005f
                }

                val currentBaseRoll = baseRoll ?: 0f
                val currentBasePitch = basePitch ?: 0f

                val relativeRoll = roll - currentBaseRoll
                val relativePitch = pitch - currentBasePitch

                val alpha = 0.12f
                smoothedRoll = smoothedRoll + alpha * (relativeRoll - smoothedRoll)
                smoothedPitch = smoothedPitch + alpha * (relativePitch - smoothedPitch)
                
                val baseTargetX = (smoothedRoll / 4.5f).coerceIn(-1f, 1f)
                val baseTargetY = (smoothedPitch / 4.5f).coerceIn(-1f, 1f)
                
                gyroState.x = (if (currentInvertX) -baseTargetX else baseTargetX) * currentIntensity
                gyroState.y = (if (currentInvertY) -baseTargetY else baseTargetY) * currentIntensity
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        
        val gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
        var isRegistered = false

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (!isRegistered) {
                        sensorManager.registerListener(listener, gravitySensor, SensorManager.SENSOR_DELAY_UI)
                        isRegistered = true
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (isRegistered) {
                        sensorManager.unregisterListener(listener)
                        isRegistered = false
                    }
                }
                else -> {}
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isRegistered) {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    CompositionLocalProvider(
        LocalGyroOffset provides gyroState
    ) {
        content()
    }
}

enum class LiquidGlassStylePreset(
    val title: String,
    val subtitle: String,
    val blurScale: Float,
    val refractionScale: Float,
    val tintScale: Float,
    val glowScale: Float,
    val edgeScale: Float,
    val whiteSheenScale: Float,
    val chromaticAberration: Boolean,
) {
    Aura(
        title = "星辉雾晶",
        subtitle = "柔雾、温润、散射宽，如星光平铺的通透柔雾面。",
        blurScale = 0.8f,
        refractionScale = 0.3f,
        tintScale = 1.0f,
        glowScale = 0.2f,
        edgeScale = 0.2f,
        whiteSheenScale = 0.3f,
        chromaticAberration = false,
    ),
    Glacier(
        title = "冰川透镜",
        subtitle = "冷白纯净，顶部高光和边缘切光最强，质感如冰晶般硬朗。",
        blurScale = 0.4f,
        refractionScale = 0.6f,
        tintScale = 0f,
        glowScale = 0.01f,
        edgeScale = 0.15f,
        whiteSheenScale = 0.15f,
        chromaticAberration = false,
    ),
    Obsidian(
        title = "深邃星瞳",
        subtitle = "深黑底色，荧光边缘轮廓，无毛玻璃干扰的极客暗黑风。",
        blurScale = 0.1f,
        refractionScale = 0.05f,
        tintScale = 1.0f,
        glowScale = 0.8f,
        edgeScale = 1.0f,
        whiteSheenScale = 0.05f,
        chromaticAberration = false,
    ),
}

val LocalLiquidGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }
val LocalLiquidGlassStylePreset = staticCompositionLocalOf { LiquidGlassStylePreset.Glacier }
val LocalCustomBlur = staticCompositionLocalOf { 1f }
val LocalCustomGlow = staticCompositionLocalOf { 1f }
val LocalCustomAlpha = staticCompositionLocalOf { 1f }

private data class BackdropSceneMetrics(
    val size: Size = Size.Zero,
) {
    val isReady: Boolean
        get() = size.width > 0f && size.height > 0f
}

private val LocalBackdropSceneMetrics = staticCompositionLocalOf { BackdropSceneMetrics() }

private fun DrawScope.drawBackdropSceneRecipe(
    stylePreset: LiquidGlassStylePreset,
    palette: PoxiaoPalette,
    sceneSize: Size,
    sampleOffset: Offset = Offset.Zero,
    drawAmbientDetails: Boolean = true,
) {
    val sceneWidth = if (sceneSize.width > 0f) sceneSize.width else size.width
    val sceneHeight = if (sceneSize.height > 0f) sceneSize.height else size.height
    val sceneMin = min(sceneWidth, sceneHeight)

    fun mappedOffset(xFraction: Float, yFraction: Float): Offset =
        Offset(sceneWidth * xFraction - sampleOffset.x, sceneHeight * yFraction - sampleOffset.y)

    fun mappedSize(widthFraction: Float, heightFraction: Float): Size =
        Size(sceneWidth * widthFraction, sceneHeight * heightFraction)

    fun mappedCorner(heightFraction: Float): CornerRadius =
        CornerRadius(sceneHeight * heightFraction, sceneHeight * heightFraction)

    fun drawGlowOrb(
        centerFractionX: Float,
        centerFractionY: Float,
        radiusFraction: Float,
        innerColor: Color,
        middleColor: Color,
    ) {
        val center = mappedOffset(centerFractionX, centerFractionY)
        val radius = sceneMin * radiusFraction
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(innerColor, middleColor, Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }

    val isDarkMode = stylePreset == LiquidGlassStylePreset.Obsidian
    drawRect(
        brush = Brush.linearGradient(
            colors = if (isDarkMode) {
                listOf(Color(0xFF0F0F12), Color(0xFF16161A), Color(0xFF09090B))
            } else {
                listOf(
                    palette.backgroundTop.copy(alpha = 0.98f),
                    palette.backgroundBottom.copy(alpha = 0.98f),
                    palette.backgroundBottom.copy(alpha = 0.95f),
                )
            },
            start = Offset(0f, -sampleOffset.y),
            end = Offset(0f, sceneHeight - sampleOffset.y),
        ),
    )

    if (!drawAmbientDetails) {
        return
    }

    drawGlowOrb(
        centerFractionX = 0.18f,
        centerFractionY = 0.2f,
        radiusFraction = when (stylePreset) {
            LiquidGlassStylePreset.Aura -> 0.62f
            LiquidGlassStylePreset.Glacier -> 0.38f
            LiquidGlassStylePreset.Obsidian -> 0.48f
        },
        innerColor = palette.ambientGlow.copy(
            alpha = when (stylePreset) {
                LiquidGlassStylePreset.Aura -> 0.66f
                LiquidGlassStylePreset.Glacier -> 0.06f
                LiquidGlassStylePreset.Obsidian -> 0.82f
            },
        ),
        middleColor = palette.cardGlow.copy(
            alpha = when (stylePreset) {
                LiquidGlassStylePreset.Aura -> 0.1f
                LiquidGlassStylePreset.Glacier -> 0.008f
                LiquidGlassStylePreset.Obsidian -> (0.34f * stylePreset.glowScale).coerceAtMost(0.68f)
            },
        ),
    )
    drawGlowOrb(
        centerFractionX = 0.82f,
        centerFractionY = 0.24f,
        radiusFraction = when (stylePreset) {
            LiquidGlassStylePreset.Aura -> 0.34f
            LiquidGlassStylePreset.Glacier -> 0.36f
            LiquidGlassStylePreset.Obsidian -> 0.44f
        },
        innerColor = palette.primary.copy(
            alpha = when (stylePreset) {
                LiquidGlassStylePreset.Aura -> 0.08f
                LiquidGlassStylePreset.Glacier -> 0.004f
                LiquidGlassStylePreset.Obsidian -> 0.28f
            },
        ),
        middleColor = palette.secondary.copy(
            alpha = when (stylePreset) {
                LiquidGlassStylePreset.Aura -> 0.04f
                LiquidGlassStylePreset.Glacier -> 0.003f
                LiquidGlassStylePreset.Obsidian -> 0.2f
            },
        ),
    )
    drawGlowOrb(
        centerFractionX = 0.48f,
        centerFractionY = 0.74f,
        radiusFraction = when (stylePreset) {
            LiquidGlassStylePreset.Aura -> 0.56f
            LiquidGlassStylePreset.Glacier -> 0.44f
            LiquidGlassStylePreset.Obsidian -> 0.5f
        },
        innerColor = Color.White.copy(
            alpha = when (stylePreset) {
                LiquidGlassStylePreset.Aura -> 0.12f
                LiquidGlassStylePreset.Glacier -> 0.035f
                LiquidGlassStylePreset.Obsidian -> 0.18f
            },
        ),
        middleColor = palette.cardGlow.copy(
            alpha = when (stylePreset) {
                LiquidGlassStylePreset.Aura -> 0.08f
                LiquidGlassStylePreset.Glacier -> 0.008f
                LiquidGlassStylePreset.Obsidian -> 0.22f
            },
        ),
    )

    drawRoundRect(
        brush = Brush.linearGradient(
            colors = when (stylePreset) {
                LiquidGlassStylePreset.Aura -> listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.16f),
                    Color(0xFFF4FAFF).copy(alpha = 0.08f),
                    Color.Transparent,
                )
                LiquidGlassStylePreset.Glacier -> listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.12f),
                    Color.White.copy(alpha = 0.004f),
                    Color.Transparent,
                )
                LiquidGlassStylePreset.Obsidian -> listOf(
                    Color.Transparent,
                    palette.secondary.copy(alpha = 0.22f),
                    palette.primary.copy(alpha = 0.18f),
                    Color.Transparent,
                )
            },
            start = mappedOffset(0.04f, 0.58f),
            end = mappedOffset(0.96f, 0.78f),
        ),
        topLeft = mappedOffset(-0.06f, 0.58f),
        size = mappedSize(1.12f, 0.18f),
        cornerRadius = mappedCorner(0.16f),
        blendMode = BlendMode.Screen,
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(
                    alpha = when (stylePreset) {
                        LiquidGlassStylePreset.Aura -> 0.16f
                        LiquidGlassStylePreset.Glacier -> 0.14f
                        LiquidGlassStylePreset.Obsidian -> 0.16f
                    },
                ),
                Color.Transparent,
                Color.White.copy(
                    alpha = when (stylePreset) {
                        LiquidGlassStylePreset.Aura -> 0.04f
                        LiquidGlassStylePreset.Glacier -> 0.004f
                        LiquidGlassStylePreset.Obsidian -> 0.08f
                    },
                ),
            ),
            start = mappedOffset(0.08f, 0.08f),
            end = mappedOffset(0.84f, 0.18f),
        ),
        topLeft = mappedOffset(0.08f, 0.08f),
        size = mappedSize(0.72f, 0.09f),
        cornerRadius = mappedCorner(0.08f),
        blendMode = BlendMode.Screen,
    )

    when (stylePreset) {
        LiquidGlassStylePreset.Aura -> {
            drawGlowOrb(
                centerFractionX = 0.52f,
                centerFractionY = 0.48f,
                radiusFraction = 0.72f,
                innerColor = Color.White.copy(alpha = 0.18f),
                middleColor = Color(0xFFF5FAFF).copy(alpha = 0.1f),
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    start = mappedOffset(0.18f, 0.12f),
                    end = mappedOffset(0.18f, 0.28f),
                ),
                topLeft = mappedOffset(0.18f, 0.12f),
                size = mappedSize(0.46f, 0.16f),
                cornerRadius = mappedCorner(0.12f),
                blendMode = BlendMode.Screen,
            )
        }

        LiquidGlassStylePreset.Glacier -> {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    start = mappedOffset(0.16f, 0.14f),
                    end = mappedOffset(0.74f, 0.34f),
                ),
                topLeft = mappedOffset(0.16f, 0.14f),
                size = mappedSize(0.5f, 0.08f),
                cornerRadius = mappedCorner(0.08f),
                blendMode = BlendMode.Screen,
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    start = mappedOffset(0.68f, 0.1f),
                    end = mappedOffset(0.92f, 0.34f),
                ),
                topLeft = mappedOffset(0.66f, 0.1f),
                size = mappedSize(0.16f, 0.12f),
                cornerRadius = mappedCorner(0.12f),
                blendMode = BlendMode.Screen,
            )
        }

        LiquidGlassStylePreset.Obsidian -> {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.secondary.copy(alpha = 0.24f),
                        palette.primary.copy(alpha = 0.3f),
                        Color.Transparent,
                    ),
                    start = mappedOffset(0.1f, 0.66f),
                    end = mappedOffset(0.92f, 0.88f),
                ),
                topLeft = mappedOffset(0.06f, 0.64f),
                size = mappedSize(0.92f, 0.16f),
                cornerRadius = mappedCorner(0.14f),
                blendMode = BlendMode.Screen,
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.primary.copy(alpha = 0.22f),
                        palette.secondary.copy(alpha = 0.34f),
                        Color.Transparent,
                    ),
                    start = mappedOffset(0.2f, 0.16f),
                    end = mappedOffset(0.84f, 0.42f),
                ),
                topLeft = mappedOffset(0.22f, 0.14f),
                size = mappedSize(0.48f, 0.1f),
                cornerRadius = mappedCorner(0.1f),
                blendMode = BlendMode.Screen,
            )
        }
    }
}

private fun DrawScope.drawGlassSurfaceBodyOverlay(
    stylePreset: LiquidGlassStylePreset,
    palette: PoxiaoPalette,
) {
    when (stylePreset) {
        LiquidGlassStylePreset.Aura -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.04f),
                        Color.Transparent,
                    ),
                ),
            )
        }

        LiquidGlassStylePreset.Glacier -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.01f), Color.Transparent),
                ),
                blendMode = BlendMode.Screen,
            )
        }

        LiquidGlassStylePreset.Obsidian -> {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.primary.copy(alpha = 0.06f),
                        palette.secondary.copy(alpha = 0.04f),
                        Color.Transparent,
                    ),
                    start = Offset(size.width * 0.1f, size.height * 0.1f),
                    end = Offset(size.width * 0.9f, size.height * 0.8f),
                ),
            )
        }
    }
}

private fun DrawScope.drawGlassFrontOverlay() {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
            start = Offset(size.width * 0.1f, size.height * 0.04f),
            end = Offset(size.width * 0.5f, size.height * 0.3f),
        ),
        blendMode = BlendMode.Screen,
    )
}

private fun glassSurfaceBackgroundBrush(
    stylePreset: LiquidGlassStylePreset,
    styledGlow: Color,
): Brush = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(
            alpha = when (stylePreset) {
                LiquidGlassStylePreset.Glacier -> 0f
                else -> (0.1f * stylePreset.whiteSheenScale).coerceAtMost(0.16f)
            },
        ),
        Color.Transparent,
        styledGlow.copy(
            alpha = when (stylePreset) {
                LiquidGlassStylePreset.Glacier -> 0f
                else -> (styledGlow.alpha * 0.36f).coerceAtMost(1f)
            },
        ),
    ),
)

class SmoothSuperellipseShape(
    private val exponent: Float = 4.6f,
) : Shape {
    private var cachedSize: Size? = null
    private var cachedPath: Path? = null

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val existing = cachedPath
        if (existing != null && cachedSize == size) {
            return Outline.Generic(existing)
        }
        val halfWidth = size.width / 2f
        val halfHeight = size.height / 2f
        val power = (2f / exponent).toDouble()
        val path = Path()
        val steps = 96
        repeat(steps + 1) { index ->
            val theta = (index.toDouble() / steps.toDouble()) * (PI * 2.0)
            val cosTheta = cos(theta)
            val sinTheta = sin(theta)
            val x = halfWidth + (halfWidth * sign(cosTheta) * abs(cosTheta).pow(power)).toFloat()
            val y = halfHeight + (halfHeight * sign(sinTheta) * abs(sinTheta).pow(power)).toFloat()
            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }
        path.close()
        cachedSize = size
        cachedPath = path
        return Outline.Generic(path)
    }
}

@Composable
fun LiquidGlassScene(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    var sceneSize by remember { mutableStateOf(Size.Zero) }
    Box(
        modifier = modifier.onSizeChanged { sceneSize = Size(it.width.toFloat(), it.height.toFloat()) },
    ) {
        LiquidGlassBackdropLayer(
            backdrop = backdrop,
            modifier = Modifier.fillMaxSize(),
        )
        CompositionLocalProvider(
            LocalLiquidGlassBackdrop provides backdrop,
            LocalBackdropSceneMetrics provides BackdropSceneMetrics(size = sceneSize),
        ) {
            content()
        }
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 30.dp,
    contentPadding: PaddingValues = PaddingValues(24.dp),
    tint: Color = PoxiaoThemeState.palette.card.copy(alpha = 0.6f),
    borderColor: Color = PoxiaoThemeState.palette.cardBorder.copy(alpha = 0.22f),
    glowColor: Color = PoxiaoThemeState.palette.cardGlow.copy(alpha = 0.04f),
    blurRadius: Dp = 8.dp,
    refractionHeight: Dp = 8.dp,
    refractionAmount: Dp = 10.dp,
    highlightAlpha: Float = 0.4f,
    surfaceRole: RenderSurfaceRole? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    LiquidGlassSurface(
        modifier = modifier,
        cornerRadius = cornerRadius,
        contentPadding = contentPadding,
        tint = tint,
        borderColor = borderColor,
        glowColor = glowColor,
        blurRadius = blurRadius,
        refractionHeight = refractionHeight,
        refractionAmount = refractionAmount,
        highlightAlpha = highlightAlpha,
        surfaceRole = surfaceRole,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 30.dp,
    shapeOverride: Shape? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    tint: Color = PoxiaoThemeState.palette.card.copy(alpha = 0.6f),
    borderColor: Color = PoxiaoThemeState.palette.cardBorder.copy(alpha = 0.22f),
    glowColor: Color = PoxiaoThemeState.palette.cardGlow.copy(alpha = 0.04f),
    shadowColor: Color = Color.Black.copy(alpha = 0.08f),
    blurRadius: Dp = 8.dp,
    refractionHeight: Dp = 8.dp,
    refractionAmount: Dp = 10.dp,
    highlightAlpha: Float = 0.4f,
    surfaceRole: RenderSurfaceRole? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    val defaultShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val shape = shapeOverride ?: defaultShape
    val backdrop = LocalLiquidGlassBackdrop.current
    val sceneMetrics = LocalBackdropSceneMetrics.current
    val stylePreset = LocalLiquidGlassStylePreset.current
    val glassStrength = LocalGlassStrengthPreset.current
    val customBlurVal = LocalCustomBlur.current
    val customGlowVal = LocalCustomGlow.current
    val customAlphaVal = LocalCustomAlpha.current
    var localBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    
    // Render Core：读取预算、页面活跃状态、动态模式、backdrop 策略、材质 token、共享 backdrop 源和设备档位
    val rootBudget = LocalRenderBudget.current
    val isPageActive = LocalPageActive.current
    val budget = rootBudget.asPageBudget(isPageActive)
    val motionMode = LocalMotionMode.current
    val backdropPolicy = LocalBackdropPolicy.current
    val materialTokens = LocalMaterialTokens.current
    val backdropSource = LocalBackdropSource.current
    val renderTier = LocalRenderTier.current
    
    // Render Core：当声明了 surfaceRole 时，用 config 驱动实际参数
    // 否则回退到直接参数（兼容未迁移的 surface）
    val surfaceConfig = surfaceRole?.let { RenderSurfaceConfig.from(it, budget) }
    
    val effectiveBlurRadius = surfaceConfig?.let { it.blurRadiusDp.dp } ?: blurRadius
    val effectiveRefractionHeight = surfaceConfig?.let { it.refractionHeightDp.dp } ?: refractionHeight
    val effectiveRefractionAmount = surfaceConfig?.let { it.refractionAmountDp.dp } ?: refractionAmount
    // 设备分档：renderTier.allowBackdrop 作为统一硬闸门
    // 无论 surfaceConfig 是否存在，都必须与 renderTier.allowBackdrop 做 AND
    // 确保 PowerSaving 下所有 surface（已迁移和未迁移）都被统一关闭 backdrop
    val effectiveEnableBackdrop = (surfaceConfig?.enableBackdrop ?: (backdropPolicy.allowed && budget.allowBackdrop)) && renderTier.allowBackdrop
    
    // 材质 token 接线：glassDepth 调整 blur
    val depthScale = materialTokens.glassDepth / 6f
    val finalBlurRadius = effectiveBlurRadius * depthScale
    
    // 材质 token 接线：glassRefraction 调整 refractionAmount
    // glassRefraction [0, 10] 映射到缩放因子，以 5 为基准
    val refractionScale = materialTokens.glassRefraction / 5f
    val finalRefractionAmount = effectiveRefractionAmount * refractionScale
    
    // 材质 token 接线：glassFrost 调整 blur 软度
    // glassFrost [0, 10] 映射到 blur 额外缩放，frost 越高 blur 越柔和
    val frostScale = 1f + (materialTokens.glassFrost - 3) * 0.05f // frost=3 为基准 1.0
    val finalBlurWithFrost = finalBlurRadius * frostScale
    
    // 设备分档：应用档位的 blur 和 refraction 缩放
    val tierAdjustedBlur = finalBlurWithFrost * renderTier.blurScale
    val tierAdjustedRefraction = finalRefractionAmount * renderTier.refractionScale
    
    val styledTint = tint.copy(alpha = (tint.alpha * stylePreset.tintScale * glassStrength.cardAlpha * customAlphaVal).coerceIn(0f, 1f))
    val styledGlow = glowColor.copy(alpha = (glowColor.alpha * stylePreset.glowScale * glassStrength.glowScale * customGlowVal).coerceIn(0f, 1f))
    val styledBorder = borderColor.copy(alpha = (borderColor.alpha * stylePreset.edgeScale).coerceIn(0f, 1f))
    
    // 材质 token 接线：glassEdgeEnergy 调整 border alpha
    // glassEdgeEnergy [0, 10] 映射到 border 缩放因子，以 5 为基准
    val edgeEnergyScale = materialTokens.glassEdgeEnergy / 5f
    val finalStyledBorder = styledBorder.copy(
        alpha = (styledBorder.alpha * edgeEnergyScale).coerceIn(0f, 1f)
    )
    
    // 材质 token 接线：glassSpecular 调整 highlight alpha
    // glassSpecular [0, 10] 映射到 highlight 缩放因子，以 5 为基准
    val specularScale = materialTokens.glassSpecular / 5f
    val finalHighlightAlpha = (highlightAlpha * specularScale).coerceIn(0f, 1f)

    // 设备分档：检查档位是否允许动态效果
    val tierAllowsMotion = renderTier.allowMotion
    
    // Render Core：使用 MotionBridge 统一计算 parallax，但必须受 surface role 和设备档位约束
    // surfaceConfig.enableSensorParallax 是 role 级约束，bridge 是统一桥接，tier 是设备级约束
    // 三层必须同时满足：role 允许 && bridge 判断应该应用 && 档位允许动态
    val roleAllowsParallax = surfaceConfig?.enableSensorParallax ?: true
    val bridgeAllowsParallax = RenderMotionBridge.shouldApplyParallax(motionMode, materialTokens)
    val shouldParallax = roleAllowsParallax && bridgeAllowsParallax && tierAllowsMotion
    
    val gyroState = LocalGyroOffset.current
    val (parallaxX, parallaxY) = if (shouldParallax) {
        val (rawX, rawY) = RenderMotionBridge.computeParallaxOffset(
            rawX = gyroState.x,
            rawY = gyroState.y,
            motionMode = motionMode,
            materialTokens = materialTokens,
        )
        // 设备分档：应用档位的 parallax 缩放
        rawX * renderTier.parallaxScale to rawY * renderTier.parallaxScale
    } else {
        0f to 0f
    }
    val parallaxModifier = if (shouldParallax) {
        modifier.graphicsLayer {
            translationX = parallaxX * 6.dp.toPx()
            translationY = parallaxY * 6.dp.toPx()
        }
    } else {
        modifier
    }

    // Render Core：BackdropSamplingPipeline 路径
    // - Shared：使用全局 backdrop host（由 LiquidGlassScene 的 .layerBackdrop() 提供采样源）
    // - Local：软件局部采样路径（局部采样 + 分层缓存，不走原生 local host）
    // - None：关闭 backdrop
    val modeAllowsBackdrop = materialTokens.glassBackdropMode != GlassBackdropMode.None
    val modeAllowsVibrancy = materialTokens.glassBackdropMode == GlassBackdropMode.Standard
    val modeAllowsLens = materialTokens.glassBackdropMode == GlassBackdropMode.Standard

    // 材质 token：glassNoise 噪点纹理
    val noiseAlpha = (materialTokens.glassNoise * 0.008f).coerceIn(0f, 0.08f)
    // 噪点与 backdrop 降级策略一致：省电档下 backdrop 关闭，噪点也关闭
    val hasNoise = noiseAlpha > 0.001f && budget.allowBackdrop && renderTier.allowBackdrop

    // 噪点 modifier：静态程序化噪点，不引入永动热源
    val noiseModifier = if (hasNoise) {
        Modifier.drawWithContent {
            drawContent()
            val noiseSize = 4.dp.toPx()
            val cols = (size.width / noiseSize).toInt()
            val rows = (size.height / noiseSize).toInt()
            for (row in 0 until rows) {
                for (col in 0 until cols) {
                    val hash = ((row * 7919 + col * 104729) * 2654435761L).toInt()
                    val brightness = ((hash ushr 16) and 0xFF) / 255f
                    if (brightness > 0.5f) {
                        drawRect(
                            color = Color.White.copy(alpha = noiseAlpha * (brightness - 0.5f) * 2f),
                            topLeft = Offset(col * noiseSize, row * noiseSize),
                            size = Size(noiseSize, noiseSize),
                        )
                    }
                }
            }
        }
    } else {
        Modifier
    }

    val surfaceBackgroundBrush = remember(stylePreset, styledGlow) {
        glassSurfaceBackgroundBrush(
            stylePreset = stylePreset,
            styledGlow = styledGlow,
        )
    }

    // 构建 surface modifier：根据 source type 选择不同路径
    // Shared 路径：使用全局 backdrop host，走完整 drawBackdrop 管线
    // Local 路径：走软件局部采样 + drawWithCache 复用，避免原生 local host 兼容性风险
    // None 路径：无 backdrop
    val useSharedBackdrop = backdropSource == BackdropSourceType.Shared && backdrop != null
    val useLocalBackdrop =
        backdropSource == BackdropSourceType.Local &&
            effectiveEnableBackdrop &&
            modeAllowsBackdrop &&
            sceneMetrics.isReady
    val localBackdropModifier = if (useLocalBackdrop) {
        parallaxModifier
            .onGloballyPositioned { coordinates ->
                localBoundsInRoot = coordinates.boundsInRoot()
            }
            .then(noiseModifier)
            .clip(shape)
            .drawWithCache {
                val sampleOffset = Offset(localBoundsInRoot.left, localBoundsInRoot.top)
                val canSampleScene =
                    sceneMetrics.isReady &&
                        localBoundsInRoot.width > 0f &&
                        localBoundsInRoot.height > 0f
                val fallbackBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.18f),
                        styledTint,
                        styledGlow.copy(alpha = (styledGlow.alpha * 0.72f).coerceAtMost(1f)),
                    ),
                )
                onDrawWithContent {
                    if (canSampleScene) {
                        drawBackdropSceneRecipe(
                            stylePreset = stylePreset,
                            palette = palette,
                            sceneSize = sceneMetrics.size,
                            sampleOffset = sampleOffset,
                        )
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.08f),
                                    styledTint,
                                    styledGlow.copy(alpha = (styledGlow.alpha * 0.42f).coerceAtMost(1f)),
                                ),
                            ),
                        )
                        drawGlassSurfaceBodyOverlay(
                            stylePreset = stylePreset,
                            palette = palette,
                        )
                    } else {
                        drawRect(brush = fallbackBrush)
                    }
                    drawRect(brush = surfaceBackgroundBrush)
                    drawContent()
                    drawGlassFrontOverlay()
                }
            }
            .border(width = 1.dp, color = finalStyledBorder, shape = shape)
    } else {
        Modifier
    }

    val surfaceModifier = if (useSharedBackdrop && effectiveEnableBackdrop && modeAllowsBackdrop) {
        // Shared 路径：全局 backdrop host
        parallaxModifier
            .then(noiseModifier)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    if (modeAllowsVibrancy && backdropPolicy.allowVibrancy) vibrancy()
                    val baseBlur = tierAdjustedBlur.toPx() * stylePreset.blurScale * customBlurVal
                    if (backdropPolicy.allowBlur) blur(baseBlur)
                    if (modeAllowsLens && backdropPolicy.allowLens) lens(
                        refractionHeight = effectiveRefractionHeight.toPx(),
                        refractionAmount = tierAdjustedRefraction.toPx() * stylePreset.refractionScale,
                        depthEffect = false,
                        chromaticAberration = false,
                    )
                },
                highlight = {
                    Highlight.Ambient.copy(
                        width = (1.0f * stylePreset.edgeScale).dp,
                        blurRadius = (12f * stylePreset.edgeScale).dp,
                        alpha = (finalHighlightAlpha).coerceAtMost(0.6f),
                    )
                },
                onDrawSurface = {
                    drawGlassSurfaceBodyOverlay(
                        stylePreset = stylePreset,
                        palette = palette,
                    )
                },
                onDrawFront = {
                    drawGlassFrontOverlay()
                }
            )
            .background(
                brush = surfaceBackgroundBrush,
            )
            .border(width = 1.dp, color = finalStyledBorder, shape = shape)
    } else if (useLocalBackdrop) {
        // Local 路径：软件局部采样 + 分层缓存 + 可降级 fallback
        localBackdropModifier
    } else {
        // Local / None 路径：安全降级，仅渐变 + tint + border + noise
        // 不走原生 backdrop 采样，避免设备兼容性问题
        parallaxModifier
            .then(noiseModifier)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.18f),
                        styledTint,
                        styledGlow.copy(alpha = (styledGlow.alpha * 0.72f).coerceAtMost(1f)),
                    ),
                ),
            )
            .border(width = 1.dp, color = finalStyledBorder, shape = shape)
    }

    // 单一根节点 Box
    Box(
        modifier = surfaceModifier,
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
private fun LiquidGlassBackdropLayer(
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isPaused by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) isPaused = false
            else if (event == Lifecycle.Event.ON_PAUSE) isPaused = true
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isWindowFocused = LocalWindowInfo.current.isWindowFocused

    val palette = PoxiaoThemeState.palette
    val stylePreset = LocalLiquidGlassStylePreset.current
    val budget = LocalRenderBudget.current

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .layerBackdrop(backdrop),
    ) {
        val shouldDrawAmbientDetails = budget.allowBackdrop && !isPaused && isWindowFocused
        drawBackdropSceneRecipe(
            stylePreset = stylePreset,
            palette = palette,
            sceneSize = size,
            drawAmbientDetails = shouldDrawAmbientDetails,
        )
    }
}
