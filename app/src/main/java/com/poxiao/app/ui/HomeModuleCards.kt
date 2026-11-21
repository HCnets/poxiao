package com.poxiao.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.poxiao.app.review.ReviewItem
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.ui.theme.BambooStroke
import com.poxiao.app.ui.interactions.bouncyClick
import com.poxiao.app.ui.interactions.rememberHapticManager
import com.poxiao.app.ui.rendercore.RenderSurfaceRole
import com.poxiao.app.ui.theme.PoxiaoThemeState

@Composable
internal fun HomeMetricsModuleCard(
    modifier: Modifier,
    paired: Boolean,
    moduleSize: HomeModuleSize,
    todayClassCount: Int,
    pendingExamCount: Int,
    pendingTodoCount: Int,
    focusedMinutes: Int,
    onOpenScheduleDay: () -> Unit,
    onOpenScheduleExamWeek: () -> Unit,
    onOpenTodoPending: (TodoFilter) -> Unit,
    onOpenPomodoro: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    if (paired) {
        LiquidGlassCard(
            modifier = modifier.clickable(onClick = onOpenScheduleDay),
            cornerRadius = 24.dp,
            tint = palette.card,
            borderColor = palette.cardBorder,
            surfaceRole = RenderSurfaceRole.GlassCard,
        ) {
            Text("核心指标", style = homeSectionTitleStyle(moduleSize), color = PoxiaoThemeState.palette.ink)
            Spacer(modifier = Modifier.height(homeSectionSpacing(moduleSize)))
            HomeLine("课表", "今日课次 $todayClassCount", "待办 $pendingTodoCount · 专注 $focusedMinutes 分钟", sizePreset = HomeModuleSize.Compact)
            Spacer(modifier = Modifier.height(homeLineGap(HomeModuleSize.Compact)))
            HomeLine("考试周", "待处理 $pendingExamCount", "点此查看当前事项", sizePreset = HomeModuleSize.Compact)
        }
    } else {
        val hapticManager = rememberHapticManager()
        Row(horizontalArrangement = Arrangement.spacedBy(homeMetricSpacing(moduleSize)), modifier = modifier.horizontalScroll(rememberScrollState())) {
            MetricCard("今日课次", todayClassCount.toString(), PoxiaoThemeState.palette.primary, sizePreset = moduleSize, modifier = Modifier.bouncyClick(hapticManager = hapticManager, onClick = onOpenScheduleDay))
            MetricCard("考试周", pendingExamCount.toString(), PoxiaoThemeState.palette.ambientGlow, sizePreset = moduleSize, modifier = Modifier.bouncyClick(hapticManager = hapticManager, onClick = onOpenScheduleExamWeek))
            MetricCard("待完成", pendingTodoCount.toString(), PoxiaoThemeState.palette.islandEnd, sizePreset = moduleSize, modifier = Modifier.bouncyClick(hapticManager = hapticManager, onClick = { onOpenTodoPending(TodoFilter.All) }))
            MetricCard("专注时长", "$focusedMinutes 分钟", PoxiaoThemeState.palette.secondary, sizePreset = moduleSize, modifier = Modifier.bouncyClick(hapticManager = hapticManager, onClick = onOpenPomodoro))
        }
    }
}

@Composable
internal fun HomeRhythmModuleCard(
    modifier: Modifier,
    paired: Boolean,
    moduleSize: HomeModuleSize,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        tint = palette.card,
        borderColor = palette.cardBorder,
        surfaceRole = RenderSurfaceRole.GlassCard,
    ) {
        HomeModuleHeader(
            title = "今日节奏",
            collapsed = collapsed,
            collapsible = true,
            sizePreset = moduleSize,
            onToggleCollapsed = onToggleCollapsed,
        )
        Spacer(modifier = Modifier.height(homeSectionSpacing(moduleSize)))
        if (collapsed) {
            Text("已收起今日节奏。", style = homeSectionBodyStyle(moduleSize), color = PoxiaoThemeState.palette.ink.copy(alpha = 0.72f))
        } else {
            Text(
                "今天的状态一目了然——顶部快照卡已汇总待办、专注与复习进度。需要更详细的行动建议时，指挥中心随时待命。",
                style = homeSectionBodyStyle(moduleSize),
                color = PoxiaoThemeState.palette.ink.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
internal fun HomeLearningModuleCard(
    modifier: Modifier,
    paired: Boolean,
    moduleSize: HomeModuleSize,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        tint = palette.card,
        borderColor = palette.cardBorder,
        surfaceRole = RenderSurfaceRole.GlassCard,
    ) {
        HomeModuleHeader(
            title = "学习推进",
            collapsed = collapsed,
            collapsible = true,
            sizePreset = moduleSize,
            onToggleCollapsed = onToggleCollapsed,
        )
        Spacer(modifier = Modifier.height(homeSectionSpacing(moduleSize)))
        if (collapsed) {
            Text("已收起学习推进。", style = homeSectionBodyStyle(moduleSize), color = PoxiaoThemeState.palette.ink.copy(alpha = 0.72f))
        } else {
            Text(
                "课表密度、成绩趋势、笔记沉淀等深度分析，在「学习数据」中查看。需要跨域行动建议时，指挥中心会综合待办、复习与专注数据给出方案。",
                style = homeSectionBodyStyle(moduleSize),
                color = PoxiaoThemeState.palette.ink.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
internal fun HomeQuickPointsModuleCard(
    modifier: Modifier,
    paired: Boolean,
    moduleSize: HomeModuleSize,
    favoritePoints: List<String>,
    onOpenMap: () -> Unit,
) {
    if (favoritePoints.isEmpty()) return
    val palette = PoxiaoThemeState.palette
    val activeSize = if (paired) HomeModuleSize.Compact else moduleSize
    LiquidGlassCard(
        modifier = modifier.clickable(onClick = onOpenMap),
        cornerRadius = 24.dp,
        tint = palette.card,
        borderColor = palette.cardBorder,
        surfaceRole = RenderSurfaceRole.GlassCard,
    ) {
        Text("首页快捷点位", style = homeSectionTitleStyle(activeSize), color = PoxiaoThemeState.palette.ink)
        Spacer(modifier = Modifier.height(homeSectionSpacing(activeSize) - 2.dp))
        Text(
            favoritePoints.take(if (activeSize == HomeModuleSize.Hero) 5 else if (activeSize == HomeModuleSize.Standard) 4 else 3).joinToString(" · "),
            style = homeSectionBodyStyle(activeSize),
            color = PoxiaoThemeState.palette.ink.copy(alpha = 0.76f),
        )
        Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize)))
        Text(
            "已从校园地图同步点位，可继续查看导航。",
            style = if (activeSize == HomeModuleSize.Compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = PoxiaoThemeState.palette.ink.copy(alpha = 0.68f),
        )
    }
}

@Composable
internal fun HomeRecentPointsModuleCard(
    modifier: Modifier,
    paired: Boolean,
    moduleSize: HomeModuleSize,
    recentPoints: List<String>,
    onOpenMap: () -> Unit,
) {
    if (recentPoints.isEmpty()) return
    val palette = PoxiaoThemeState.palette
    val activeSize = if (paired) HomeModuleSize.Compact else moduleSize
    LiquidGlassCard(
        modifier = modifier.clickable(onClick = onOpenMap),
        cornerRadius = 24.dp,
        tint = palette.card,
        borderColor = palette.cardBorder,
        surfaceRole = RenderSurfaceRole.GlassCard,
    ) {
        Text("最近访问", style = homeSectionTitleStyle(activeSize), color = PoxiaoThemeState.palette.ink)
        Spacer(modifier = Modifier.height(homeSectionSpacing(activeSize) - 2.dp))
        Text(
            recentPoints.take(if (activeSize == HomeModuleSize.Hero) 4 else 3).joinToString(" · "),
            style = homeSectionBodyStyle(activeSize),
            color = PoxiaoThemeState.palette.ink.copy(alpha = 0.76f),
        )
        Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize)))
        Text(
            "点此回到校园地图继续查看。",
            style = if (activeSize == HomeModuleSize.Compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = PoxiaoThemeState.palette.ink.copy(alpha = 0.68f),
        )
    }
}
