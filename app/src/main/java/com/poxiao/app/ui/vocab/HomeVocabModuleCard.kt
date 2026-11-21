package com.poxiao.app.ui.vocab

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.ui.HomeModuleSize
import com.poxiao.app.ui.LiquidGlassCard
import com.poxiao.app.ui.rendercore.RenderSurfaceRole
import com.poxiao.app.ui.homeSectionTitleStyle
import com.poxiao.app.ui.interactions.rememberHapticManager
import com.poxiao.app.ui.markWordReviewed
import com.poxiao.app.ui.theme.PoxiaoThemeState

@Composable
internal fun HomeVocabModuleCard(
    modifier: Modifier,
    paired: Boolean,
    moduleSize: HomeModuleSize,
    vocabStore: VocabStore,
    onOpenMore: () -> Unit,
    onWordReviewed: () -> Unit = {},
) {
    val palette = PoxiaoThemeState.palette
    val context = LocalContext.current
    val haptic = rememberHapticManager()
    val reviewStates by vocabStore.reviewStates.collectAsState()
    val stats = remember(reviewStates) { vocabStore.stats() }

    var dailyWords by remember { mutableStateOf(vocabStore.getDailyWords()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var completedCount by remember { mutableIntStateOf(0) }

    val currentWord = dailyWords.getOrNull(currentIndex)

    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        tint = palette.card,
        borderColor = palette.cardBorder,
        surfaceRole = RenderSurfaceRole.GlassCard,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // ── 标题行 ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.School,
                        contentDescription = "每日单词",
                        tint = palette.primary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "每日单词",
                        style = homeSectionTitleStyle(moduleSize),
                        color = palette.ink,
                    )
                }
                TextButton(onClick = {
                    haptic.playLightClick()
                    onOpenMore()
                }) {
                    Text("更多", color = palette.primary)
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "更多单词",
                        tint = palette.primary,
                    )
                }
            }

            // ── 统计行 ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "已学 ${stats.learnedWords} 词",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.softText,
                )
                Text(
                    "连续 ${stats.streakDays} 天",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.softText,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // ── 今日进度条 ──
            val progress = if (dailyWords.isEmpty()) 0f else completedCount.toFloat() / dailyWords.size
            val animatedProgress by animateFloatAsState(
                targetValue = progress,
                animationSpec = tween(400),
                label = "vocab-progress",
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = palette.primary,
                trackColor = palette.primary.copy(alpha = 0.12f),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                "今日 $completedCount / ${dailyWords.size}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ── 闪卡区域 ──
            if (currentWord != null && completedCount < dailyWords.size) {
                FlashcardArea(
                    word = currentWord,
                    isFlipped = isFlipped,
                    onFlip = {
                        isFlipped = !isFlipped
                        haptic.playLightClick()
                    },
                )

                Spacer(modifier = Modifier.height(12.dp))

                // ── 认识/不认识 按钮 ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                            onClick = {
                                haptic.playHeavyClick()
                                markWordReviewed(context, vocabStore, currentWord.id, 1) // 不认识
                            onWordReviewed()
                            isFlipped = false
                            completedCount++
                            if (currentIndex < dailyWords.size - 1) currentIndex++
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.ink.copy(alpha = 0.06f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "不认识", tint = palette.ink.copy(alpha = 0.6f))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("不认识", color = palette.ink.copy(alpha = 0.7f), fontWeight = FontWeight.Medium)
                        }
                    }
                    Surface(
                            onClick = {
                                haptic.playHeavyClick()
                                markWordReviewed(context, vocabStore, currentWord.id, 4) // 认识
                            onWordReviewed()
                            isFlipped = false
                            completedCount++
                            if (currentIndex < dailyWords.size - 1) currentIndex++
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.primary.copy(alpha = 0.12f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "认识", tint = palette.primary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("认识", color = palette.primary, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            } else {
                // ── 完成状态 ──
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (dailyWords.isEmpty()) "词库为空，去添加单词吧！" else "今日任务完成!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.ink,
                        )
                        if (dailyWords.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "+${completedCount * 2} XP",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardArea(
    word: VocabWord,
    isFlipped: Boolean,
    onFlip: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    val rotationY by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "card-flip",
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.ink.copy(alpha = 0.04f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onFlip() }
            .graphicsLayer {
                this.rotationY = rotationY
                cameraDistance = 12f * density
            },
    ) {
        Box(
            modifier = Modifier.padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (rotationY <= 90f) {
                // 正面：英文 + 音标
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        word.word,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.ink,
                    )
                    if (word.phonetic.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            word.phonetic,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.softText,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "点击翻转",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.softText.copy(alpha = 0.5f),
                    )
                }
            } else {
                // 背面：释义 + 例句
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer { this.rotationY = 180f },
                ) {
                    Text(
                        word.meaning,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.ink,
                        textAlign = TextAlign.Center,
                    )
                    if (word.example.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            word.example,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.softText,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
