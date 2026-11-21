package com.poxiao.app.ui.interactions

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.rendercore.LocalPageActive
import com.poxiao.app.ui.rendercore.LocalRenderBudget

/**
 * 带有微光呼吸动画的骨架屏占位块，用于网络请求等耗时加载场景。
 */
@Composable
fun SkeletonPlaceholder(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    baseColor: Color = Color.White.copy(alpha = 0.12f),
    highlightColor: Color = Color.White.copy(alpha = 0.32f),
) {
    val renderBudget = LocalRenderBudget.current.asPageBudget(LocalPageActive.current)
    val shimmerOffset = remember { Animatable(320f) }

    LaunchedEffect(renderBudget.allowAnimations) {
        if (!renderBudget.allowAnimations) {
            shimmerOffset.snapTo(320f)
            return@LaunchedEffect
        }

        shimmerOffset.snapTo(0f)
        while (true) {
            shimmerOffset.animateTo(
                targetValue = 1000f,
                animationSpec = tween(
                    durationMillis = 1400,
                    easing = FastOutSlowInEasing,
                ),
            )
            shimmerOffset.snapTo(0f)
        }
    }

    val brush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(shimmerOffset.value - 400f, shimmerOffset.value - 400f),
        end = Offset(shimmerOffset.value, shimmerOffset.value),
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}
