package com.poxiao.app.ui.gamification

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.ui.interactions.rememberHapticManager
import com.poxiao.app.ui.rendercore.LocalPageActive
import com.poxiao.app.ui.rendercore.LocalRenderBudget
import com.poxiao.app.ui.theme.PoxiaoThemeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AchievementUnlockOverlay(
    achievement: Achievement,
    onDismiss: () -> Unit,
) {
    val hapticManager = rememberHapticManager()
    val scale = remember { Animatable(0.2f) }
    val fadeAlpha = remember { Animatable(0f) }
    val glowPhase = remember { Animatable(0.72f) }
    val orbitDegrees = remember { Animatable(0f) }
    val palette = PoxiaoThemeState.palette
    val renderBudget = LocalRenderBudget.current.asPageBudget(LocalPageActive.current)

    LaunchedEffect(achievement, renderBudget.allowAnimations) {
        hapticManager.playSuccess()
        if (renderBudget.allowAnimations) {
            launch {
                glowPhase.snapTo(0.45f)
                while (true) {
                    glowPhase.animateTo(1f, animationSpec = tween(900, easing = LinearEasing))
                    glowPhase.animateTo(0.45f, animationSpec = tween(900, easing = LinearEasing))
                }
            }
            launch {
                orbitDegrees.snapTo(0f)
                while (true) {
                    orbitDegrees.animateTo(360f, animationSpec = tween(2200, easing = LinearEasing))
                    orbitDegrees.snapTo(0f)
                }
            }
        } else {
            glowPhase.snapTo(0.72f)
            orbitDegrees.snapTo(0f)
        }
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.4f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
        fadeAlpha.animateTo(1f, animationSpec = tween(200))
        delay(1500)
        fadeAlpha.animateTo(0f, animationSpec = tween(300))
        onDismiss()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = fadeAlpha.value },
        ) {
            val baseRadius = size.minDimension * 0.15f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.ambientGlow.copy(alpha = 0.5f * glowPhase.value),
                        palette.primary.copy(alpha = 0.2f * glowPhase.value),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = baseRadius * 3f,
                ),
                radius = baseRadius * 3f,
                center = center,
            )
            val particles = listOf(
                Triple(0f, 0.28f, 0.06f),
                Triple(90f, 0.24f, 0.05f),
                Triple(180f, 0.3f, 0.055f),
                Triple(270f, 0.22f, 0.05f),
            )
            particles.forEachIndexed { index, (offsetDeg, orbitFactor, radiusFactor) ->
                val angle = Math.toRadians((orbitDegrees.value + offsetDeg).toDouble())
                val px = center.x + cos(angle).toFloat() * size.minDimension * orbitFactor
                val py = center.y + sin(angle).toFloat() * size.minDimension * orbitFactor
                val r = size.minDimension * radiusFactor
                val color = if (index % 2 == 0) palette.ambientGlow else palette.primary
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            color.copy(alpha = 0.6f),
                            color.copy(alpha = 0.2f),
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

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    alpha = fadeAlpha.value
                }
                .padding(horizontal = 32.dp),
        ) {
            Text(
                text = achievement.icon,
                fontSize = 48.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "成就解锁！",
                style = MaterialTheme.typography.titleSmall,
                color = palette.ambientGlow.copy(alpha = 0.8f),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = achievement.name,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = achievement.description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.ink.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
        }
    }
}
