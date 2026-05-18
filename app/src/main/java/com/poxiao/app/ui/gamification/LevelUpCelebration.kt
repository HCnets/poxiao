package com.poxiao.app.ui.gamification

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.ui.interactions.rememberHapticManager
import com.poxiao.app.ui.theme.PoxiaoThemeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LevelUpCelebrationOverlay(
    result: LevelUpResult,
    onDismiss: () -> Unit,
) {
    val hapticManager = rememberHapticManager()
    val scale = remember { Animatable(0.3f) }
    val fadeAlpha = remember { Animatable(0f) }
    val palette = PoxiaoThemeState.palette

    LaunchedEffect(result) {
        hapticManager.playSuccess()
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.45f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
        fadeAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(200),
        )
        delay(1200)
        fadeAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(300),
        )
        onDismiss()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "level-up-glow")
    val glowPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow-phase",
    )
    val orbitDegrees by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit-degrees",
    )
    val shimmer by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmer",
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { this.alpha = fadeAlpha.value },
        ) {
            val cx = center.x
            val cy = center.y
            val baseRadius = size.minDimension * 0.18f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.ambientGlow.copy(alpha = 0.6f * glowPhase),
                        palette.primary.copy(alpha = 0.3f * glowPhase),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = baseRadius * 3f,
                ),
                radius = baseRadius * 3f,
                center = center,
            )

            val particles = listOf(
                Triple(0f, 0.32f, 0.08f),
                Triple(60f, 0.28f, 0.065f),
                Triple(120f, 0.36f, 0.075f),
                Triple(180f, 0.24f, 0.06f),
                Triple(240f, 0.3f, 0.07f),
                Triple(300f, 0.34f, 0.08f),
            )
            particles.forEachIndexed { index, (offsetDeg, orbitFactor, radiusFactor) ->
                val angle = Math.toRadians((orbitDegrees + offsetDeg).toDouble())
                val px = cx + cos(angle).toFloat() * size.minDimension * orbitFactor
                val py = cy + sin(angle).toFloat() * size.minDimension * orbitFactor * 0.72f
                val r = size.minDimension * radiusFactor * shimmer
                val particleColor = if (index % 2 == 0) palette.ambientGlow else palette.primary
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            particleColor.copy(alpha = 0.7f - index * 0.08f),
                            particleColor.copy(alpha = 0.3f - index * 0.04f),
                            Color.Transparent,
                        ),
                        center = Offset(px, py),
                        radius = r * 2.5f,
                    ),
                    radius = r * 2.5f,
                    center = Offset(px, py),
                )
            }
        }

        Text(
            text = "突破！${result.newLevelName}",
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
            ),
            color = palette.ambientGlow,
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    alpha = fadeAlpha.value
                }
                .padding(bottom = 80.dp),
        )
    }
}
