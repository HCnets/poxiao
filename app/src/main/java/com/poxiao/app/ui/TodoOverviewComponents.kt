package com.poxiao.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.poxiao.app.todo.TodoQuadrant
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.ui.gamification.GamificationRealms
import com.poxiao.app.ui.gamification.GamificationState
import com.poxiao.app.ui.gamification.Achievement
import com.poxiao.app.ui.gamification.Achievements
import com.poxiao.app.ui.gamification.AchievementStore
import com.poxiao.app.ui.theme.PoxiaoThemeState

@Composable
internal fun TodoOverviewCard(
    modifier: Modifier = Modifier,
    tasks: List<TodoTask>,
    completedCount: Int,
    focusCount: Int,
    quadrantCounts: Map<TodoQuadrant, Int>,
    gamificationState: GamificationState? = null,
    achievementStore: AchievementStore? = null,
) {
    GlassCard(modifier = modifier) {
        Text("待办工作台", style = MaterialTheme.typography.headlineMedium, color = PoxiaoThemeState.palette.ink)
        Spacer(modifier = Modifier.height(8.dp))
        Text("支持四象限、自定义任务、提醒、重复与清单归类。", style = MaterialTheme.typography.bodyLarge, color = PoxiaoThemeState.palette.ink.copy(alpha = 0.78f))
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            MetricCard("总任务", tasks.size.toString(), PoxiaoThemeState.palette.primary)
            MetricCard("已完成", completedCount.toString(), PoxiaoThemeState.palette.secondary)
            MetricCard("专注回写", "${focusCount} 次", PoxiaoThemeState.palette.islandEnd)
            MetricCard("目标达成", tasks.count { it.focusGoal > 0 && it.focusCount >= it.focusGoal }.toString(), PoxiaoThemeState.palette.ambientGlow)
        }
        if (gamificationState != null) {
            Spacer(modifier = Modifier.height(12.dp))
            GamificationBar(gamificationState)
        }
        if (achievementStore != null) {
            Spacer(modifier = Modifier.height(12.dp))
            AchievementSection(achievementStore)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            TodoQuadrant.entries.forEach { item ->
                Surface(shape = RoundedCornerShape(22.dp), color = Color.White.copy(alpha = 0.54f), modifier = Modifier.width(164.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium, color = PoxiaoThemeState.palette.ink, modifier = Modifier.fillMaxWidth(0.72f))
                            Text("${quadrantCounts[item] ?: 0}", style = MaterialTheme.typography.titleMedium, color = PoxiaoThemeState.palette.primary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(item.subtitle, style = MaterialTheme.typography.bodyMedium, color = PoxiaoThemeState.palette.ink.copy(alpha = 0.7f), maxLines = 2)
                    }
                }
            }
        }
    }
}

@Composable
private fun GamificationBar(state: GamificationState) {
    val palette = PoxiaoThemeState.palette
    val realmName = GamificationRealms.nameForLevel(state.level)
    val progress = GamificationRealms.progressInLevel(state)
    val xpCurrent = state.xp - GamificationRealms.xpForCurrentLevel(state.level)
    val xpNeeded = GamificationRealms.xpForNextLevel(state.level) - GamificationRealms.xpForCurrentLevel(state.level)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "xp-progress",
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "修仙境界",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink.copy(alpha = 0.7f),
                )
                Text(
                    realmName,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ambientGlow,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.ink.copy(alpha = 0.08f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(palette.primary, palette.ambientGlow),
                            ),
                        ),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Lv.${state.level} $xpCurrent / $xpNeeded XP",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.ink.copy(alpha = 0.6f),
                )
                if (state.currentStreak > 0) {
                    Text(
                        "连续 ${state.currentStreak} 天",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.ink.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Composable
private fun AchievementSection(store: AchievementStore) {
    val palette = PoxiaoThemeState.palette
    var expanded by remember { mutableStateOf(false) }
    val allAchievements = remember { store.allWithStatus() }
    val unlockedCount = allAchievements.count { it.second }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Surface(
                onClick = { expanded = !expanded },
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "成就墙",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink.copy(alpha = 0.7f),
                    )
                    Text(
                        "$unlockedCount / ${allAchievements.size}",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ambientGlow,
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    allAchievements.forEach { (achievement, unlocked) ->
                        AchievementRow(achievement, unlocked)
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementRow(achievement: Achievement, unlocked: Boolean) {
    val palette = PoxiaoThemeState.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (unlocked) achievement.icon else "🔒",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (unlocked) achievement.name else if (achievement.secret) "???" else achievement.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (unlocked) FontWeight.Bold else FontWeight.Normal,
                color = if (unlocked) palette.ink else palette.ink.copy(alpha = 0.4f),
            )
            if (!achievement.secret || unlocked) {
                Text(
                    text = achievement.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.ink.copy(alpha = if (unlocked) 0.6f else 0.3f),
                )
            }
        }
    }
}
