package com.poxiao.app.ui.food

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.ui.HomeModuleSize
import com.poxiao.app.ui.LiquidGlassCard
import com.poxiao.app.ui.rendercore.RenderSurfaceRole
import com.poxiao.app.ui.interactions.rememberHapticManager
import com.poxiao.app.ui.homeSectionTitleStyle
import com.poxiao.app.ui.theme.PoxiaoThemeState

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeFoodModuleCard(
    modifier: Modifier,
    paired: Boolean,
    moduleSize: HomeModuleSize,
    foodStore: FoodStore,
    onOrderFood: () -> Unit,
    onFoodRecommend: ((Int) -> Unit)? = null,
) {
    val palette = PoxiaoThemeState.palette
    val haptic = rememberHapticManager()
    var recommendation by remember { mutableStateOf(foodStore.recommend()) }

    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        tint = palette.card,
        borderColor = palette.cardBorder,
        surfaceRole = RenderSurfaceRole.GlassCard,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "今天吃啥",
                    style = homeSectionTitleStyle(moduleSize),
                    color = palette.ink,
                )
                TextButton(onClick = {
                    haptic.playLightClick()
                    recommendation = foodStore.recommend()
                    onFoodRecommend?.invoke(foodStore.recommendCount)
                }) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "换一个",
                        tint = palette.primary,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("换一个", color = palette.primary)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            AnimatedContent(
                targetState = recommendation,
                transitionSpec = {
                    (slideInVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessLow)
                    ) { it / 2 } + fadeIn()).togetherWith(
                        slideOutVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessLow)
                        ) { -it / 2 } + fadeOut())
                },
                label = "food-switch",
            ) { rec ->
                Column {
                    Text(
                        rec.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.ink.copy(alpha = 0.6f),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        rec.item.name,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FoodTag(rec.item.category, palette.primary.copy(alpha = 0.12f), palette.primary)
                        rec.item.tags.forEach { tag ->
                            FoodTag(tag, palette.ink.copy(alpha = 0.06f), palette.ink.copy(alpha = 0.7f))
                        }
                        FoodTag(rec.item.price, palette.ambientGlow.copy(alpha = 0.12f), palette.ambientGlow)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        rec.item.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.ink.copy(alpha = 0.5f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                onClick = {
                    haptic.playHeavyClick()
                    onOrderFood()
                },
                shape = RoundedCornerShape(14.dp),
                color = palette.primary.copy(alpha = 0.1f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Rounded.Restaurant,
                        contentDescription = null,
                        tint = palette.primary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "外卖拼单",
                        color = palette.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun FoodTag(text: String, bgColor: Color, textColor: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
        )
    }
}
