package com.poxiao.app.zhijing.ui.spirit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.rendercore.LocalMotionMode
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.domain.spirit.SpiritIllustrationCatalog
import com.poxiao.app.zhijing.domain.spirit.SpiritState
import kotlin.math.PI
import kotlin.math.sin

/** 进化的一次性动画时长；不是循环动画。 */
private const val EVOLUTION_ANIMATION_MILLIS: Int = 900

/**
 * 晓灵形象。
 *
 * 资源优先级：
 * 1. [SpiritIllustrationCatalog] 给出稳定插画名；
 * 2. [spiritIllustrationDrawable] 映射到 `R.drawable.spirit_*` 后用
 *    [painterResource] 加载 512×512 透明 PNG；
 * 3. 名称未知或资源缺失时回退到 [SpiritCanvasFallback] 的纯 Canvas 占位，
 *    保证任何数据损坏情况下都有一张可渲染的形象。
 *
 * 动效：只监听 `state.stage` 的增长做一次性缩放/淡入/光环扩散，
 * 不创建任何无限动画；[LocalMotionMode.allowInfiniteAnimations] 为 false
 * 时直接静态渲染，满足省电/静态模式约束。
 */
@Composable
internal fun SpiritAvatar(
    state: SpiritState,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    val accent = spiritAccentColor(state.genome.familyKey, palette.primary)
    val motionMode = LocalMotionMode.current
    val illustration = SpiritIllustrationCatalog.illustrationFor(
        familyKey = state.genome.familyKey,
        stage = state.stage,
    )
    val drawableId = spiritIllustrationDrawable(illustration.drawableName)
    val painter = if (drawableId != null) {
        painterResource(id = drawableId)
    } else {
        null
    }
    val description = "晓灵形象：${state.stageName}，${state.moodLabel}"

    val evolution = remember { Animatable(0f) }
    var lastStage by remember { mutableIntStateOf(state.stage) }
    var stageUpSignal by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.stage) {
        if (state.stage > lastStage) {
            stageUpSignal += 1
        }
        lastStage = state.stage
    }

    val canCelebrate = motionMode.allowInfiniteAnimations
    LaunchedEffect(stageUpSignal, canCelebrate) {
        if (stageUpSignal <= 0) {
            evolution.snapTo(0f)
            return@LaunchedEffect
        }
        if (canCelebrate) {
            evolution.snapTo(0f)
            evolution.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = EVOLUTION_ANIMATION_MILLIS,
                    easing = FastOutSlowInEasing,
                ),
            )
        } else {
            evolution.snapTo(0f)
        }
        // 消费本次信号：静态模式或动画结束后不再重播，也不会产生循环动画。
        stageUpSignal = 0
    }

    val progress = evolution.value
    val celebrating = stageUpSignal > 0 && canCelebrate && progress < 1f
    val scale = if (celebrating) {
        1f + 0.09f * sin(progress * PI.toFloat()).coerceAtLeast(0f)
    } else {
        1f
    }
    val contentAlpha = if (celebrating) 0.55f + 0.45f * progress else 1f
    val glowAlpha = if (celebrating) (1f - progress) * 0.55f else 0f
    val glowScale = 0.74f + 0.34f * progress

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(accent.copy(alpha = 0.26f), palette.card),
                ),
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (celebrating && glowAlpha > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minDim = minOf(this.size.width, this.size.height)
                drawCircle(
                    color = accent.copy(alpha = glowAlpha * 0.18f),
                    radius = minDim * 0.48f * glowScale,
                    center = Offset(this.size.width / 2f, this.size.height * 0.52f),
                )
                drawCircle(
                    color = accent.copy(alpha = glowAlpha * 0.75f),
                    radius = minDim * 0.46f * glowScale,
                    center = Offset(this.size.width / 2f, this.size.height * 0.52f),
                    style = Stroke(width = minDim * 0.035f),
                )
            }
        }

        val contentModifier = Modifier
            .fillMaxSize()
            .padding(1.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = contentAlpha
            }

        if (painter != null) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = contentModifier,
            )
        } else {
            SpiritCanvasFallback(
                state = state,
                accent = accent,
                modifier = contentModifier,
            )
        }
    }
}

/**
 * 无资源时的纯 Canvas 占位：8 阶段用不同层次的光环/身体/星星表示。
 *
 * 只在映射失败时使用；保持与 PNG 相同的森林/奶油/金色取向。
 */
@Composable
private fun SpiritCanvasFallback(
    state: SpiritState,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    Canvas(modifier = modifier.padding(4.dp)) {
        val width = this.size.width
        val height = this.size.height
        val minDim = minOf(width, height)
        val centerX = width / 2f

        if (state.stage <= 0) {
            drawCircle(
                color = accent.copy(alpha = 0.30f),
                radius = minDim * 0.46f,
                center = Offset(centerX, height * 0.50f),
                style = Stroke(width = minDim * 0.03f),
            )
            drawOval(
                color = accent,
                topLeft = Offset(width * 0.24f, height * 0.14f),
                size = Size(width * 0.52f, height * 0.72f),
            )
            drawOval(
                color = Color.White.copy(alpha = 0.55f),
                topLeft = Offset(width * 0.36f, height * 0.24f),
                size = Size(width * 0.14f, height * 0.18f),
            )
        } else {
            if (state.stage >= 5) {
                drawCircle(
                    color = accent.copy(alpha = 0.20f),
                    radius = minDim * 0.47f,
                    center = Offset(centerX, height * 0.56f),
                )
            }
            drawCircle(
                color = accent,
                radius = minDim * 0.30f,
                center = Offset(centerX, height * 0.68f),
            )
            drawCircle(
                color = accent,
                radius = minDim * 0.23f,
                center = Offset(centerX, height * 0.37f),
            )
            drawCircle(
                color = accent,
                radius = minDim * 0.11f,
                center = Offset(centerX - minDim * 0.17f, height * 0.18f),
            )
            drawCircle(
                color = accent,
                radius = minDim * 0.11f,
                center = Offset(centerX + minDim * 0.17f, height * 0.18f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.38f),
                radius = minDim * 0.16f,
                center = Offset(centerX, height * 0.73f),
            )
            val eyeColor = palette.ink.copy(alpha = 0.86f)
            drawCircle(
                color = eyeColor,
                radius = minDim * 0.035f,
                center = Offset(centerX - minDim * 0.08f, height * 0.37f),
            )
            drawCircle(
                color = eyeColor,
                radius = minDim * 0.035f,
                center = Offset(centerX + minDim * 0.08f, height * 0.37f),
            )
            if (state.stage >= 6) {
                drawCircle(
                    color = palette.secondary,
                    radius = minDim * 0.04f,
                    center = Offset(width * 0.15f, height * 0.20f),
                )
                drawCircle(
                    color = palette.secondary,
                    radius = minDim * 0.03f,
                    center = Offset(width * 0.85f, height * 0.30f),
                )
            }
        }
    }
}
