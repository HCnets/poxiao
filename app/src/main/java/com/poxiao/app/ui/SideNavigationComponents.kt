package com.poxiao.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.theme.BambooGlass
import com.poxiao.app.ui.theme.CloudWhite
import com.poxiao.app.ui.rendercore.RenderSurfaceRole
import com.poxiao.app.ui.theme.PoxiaoThemeState
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import com.poxiao.app.security.SecurePrefs

internal fun sectionDisplayTitle(section: PrimarySection): String =
    when (section) {
        PrimarySection.Home -> "首页"
        else -> section.label
    }

@Composable
internal fun sideNavAccentForSection(section: PrimarySection): Color =
    when (section) {
        PrimarySection.Home -> PoxiaoThemeState.palette.primary
        PrimarySection.Plan -> PoxiaoThemeState.palette.ambientGlow
        PrimarySection.Todo -> PoxiaoThemeState.palette.backgroundTop
        PrimarySection.QuestionBank -> PoxiaoThemeState.palette.secondary
        PrimarySection.Pomodoro -> PoxiaoThemeState.palette.islandEnd
        PrimarySection.More -> BambooGlass
    }

@Composable
internal fun SideNavToggleButton(
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    val stylePreset = LocalLiquidGlassStylePreset.current
    val tint = when (stylePreset) {
        LiquidGlassStylePreset.Aura -> palette.card
        LiquidGlassStylePreset.Glacier -> palette.card
        LiquidGlassStylePreset.Obsidian -> palette.primary.copy(alpha = 0.14f)
    }
    val border = when (stylePreset) {
        LiquidGlassStylePreset.Aura -> palette.ink.copy(alpha = 0.16f)
        LiquidGlassStylePreset.Glacier -> palette.ink.copy(alpha = 0.16f)
        LiquidGlassStylePreset.Obsidian -> palette.secondary.copy(alpha = 0.28f)
    }
    val glow = when (stylePreset) {
        LiquidGlassStylePreset.Aura -> Color.Transparent
        LiquidGlassStylePreset.Glacier -> Color.Transparent
        LiquidGlassStylePreset.Obsidian -> palette.secondary.copy(alpha = 0.12f)
    }
    val lineColor = if (expanded) palette.primary else palette.ink.copy(alpha = 0.82f)
    val interactionSource = remember { MutableInteractionSource() }

    LiquidGlassSurface(
        modifier = modifier
            .size(36.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        cornerRadius = 18.dp,
        shapeOverride = CircleShape,
        contentPadding = PaddingValues(0.dp),
        tint = tint,
        borderColor = border,
        glowColor = glow,
        shadowColor = Color.Transparent,
        blurRadius = 10.dp,
        refractionHeight = 8.dp,
        refractionAmount = 10.dp,
        surfaceRole = RenderSurfaceRole.GlassCard,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.requiredWidth(16.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                listOf(14.dp, if (expanded) 10.dp else 14.dp, 14.dp).forEach { width ->
                    Box(
                        modifier = Modifier
                            .width(width)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(lineColor.copy(alpha = 0.96f)),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SideNavigationDrawer(
    expanded: Boolean,
    currentSection: PrimarySection,
    currentOverlay: OverlayPage?,
    onDismiss: () -> Unit,
    onSelectSection: (PrimarySection) -> Unit,
    onOpenOverlay: (OverlayPage) -> Unit,
    modifier: Modifier = Modifier,
    capabilities: EditionCapabilities = LocalEditionCapabilities.current,
    sectionOrder: List<PrimarySection> = emptyList(),
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("schedule_auth", Context.MODE_PRIVATE) }
    val savedStudentId = remember { SecurePrefs.getString(prefs, "student_id_secure", null) }
    val savedRealName = remember { prefs.getString("academic_account_real_name_$savedStudentId", "") }
    val displayName = if (!savedRealName.isNullOrBlank()) {
        savedRealName
    } else if (!savedStudentId.isNullOrBlank() && savedStudentId != "student_id") {
        savedStudentId
    } else {
        "破晓管家"
    }
    val displayStatus = if (!savedStudentId.isNullOrBlank() && savedStudentId != "student_id") "教务已连接" else "系统良好"

    val palette = PoxiaoThemeState.palette
    val stylePreset = LocalLiquidGlassStylePreset.current
    val panelEasing = remember { CubicBezierEasing(0.2f, 0.92f, 0.22f, 1f) }
    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(durationMillis = 340, easing = panelEasing),
        label = "side-nav-progress",
    )

    val scrimAlpha = 0.28f * progress
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(
        modifier = modifier.drawWithContent {
            if (progress > 0.001f) {
                drawContent()
            }
        },
    ) {
        val panelModifier = if (progress > 0.001f || expanded) {
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(280.dp)
                .offset(x = (-280.dp) * (1f - progress))
                .alpha((0.001f + 0.999f * progress).coerceIn(0f, 1f))
                .scale(0.96f + 0.04f * progress)
        } else {
            Modifier
                .requiredWidth(1.dp)
                .requiredHeight(1.dp)
                .offset(x = (-640).dp, y = (-640).dp)
                .alpha(0f)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .then(
                    if (progress > 0.001f) {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures(onTap = { onDismiss() })
                        }
                    } else {
                        Modifier
                    },
                ),
        )

        Surface(
            modifier = panelModifier,
            shape = RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFFE6EDF7)),
            shadowElevation = 18.dp,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = statusTop + 16.dp,
                        bottom = navigationBottom + 16.dp,
                        start = 16.dp,
                        end = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    SideNavHeader(
                        currentLabel = currentOverlay?.label ?: sectionDisplayTitle(currentSection),
                        userName = displayName,
                        userStatus = displayStatus
                    )
                }
                item {
                    SideNavGroupTitle(title = "主分区", detail = "${sectionOrder.size} 项")
                }
                items(sectionOrder, key = { it.name }) { item ->
                    SideNavEntry(
                        title = sectionDisplayTitle(item),
                        icon = item.icon,
                        accent = sideNavAccentForSection(item),
                        active = currentOverlay == null && currentSection == item,
                        onClick = { onSelectSection(item) },
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(2.dp))
                    SideNavGroupTitle(title = "快捷入口", detail = "常用功能")
                }
                item {
                    SideNavEntry(
                        title = "课程笔记",
                        accent = PoxiaoThemeState.palette.secondary,
                        active = currentOverlay == OverlayPage.CourseNotes,
                        onClick = { onOpenOverlay(OverlayPage.CourseNotes) },
                    )
                }
                item {
                    SideNavEntry(
                        title = "复习计划",
                        accent = PoxiaoThemeState.palette.ambientGlow,
                        active = currentOverlay == OverlayPage.ReviewPlanner,
                        onClick = { onOpenOverlay(OverlayPage.ReviewPlanner) },
                    )
                }
                item {
                    SideNavEntry(
                        title = "今日学习",
                        accent = PoxiaoThemeState.palette.primary,
                        active = currentOverlay == OverlayPage.TodayLearning,
                        onClick = { onOpenOverlay(OverlayPage.TodayLearning) },
                    )
                }
                item {
                    SideNavEntry(
                        title = "学习日报",
                        accent = PoxiaoThemeState.palette.secondary,
                        active = currentOverlay == OverlayPage.DailyReport,
                        onClick = { onOpenOverlay(OverlayPage.DailyReport) },
                    )
                }
                item {
                    SideNavEntry(
                        title = "班级共学",
                        accent = PoxiaoThemeState.palette.islandEnd,
                        active = currentOverlay == OverlayPage.Classroom,
                        onClick = { onOpenOverlay(OverlayPage.Classroom) },
                    )
                }
                item {
                    SideNavEntry(
                        title = "教师端",
                        accent = PoxiaoThemeState.palette.islandEnd,
                        active = currentOverlay == OverlayPage.Teacher,
                        onClick = { onOpenOverlay(OverlayPage.Teacher) },
                    )
                }
                item {
                    SideNavEntry(
                        title = "设置",
                        accent = PoxiaoThemeState.palette.softText,
                        active = currentOverlay == OverlayPage.Settings,
                        onClick = { onOpenOverlay(OverlayPage.Settings) },
                    )
                }
                item {
                    SideNavEntry(
                        title = "数据与备份",
                        accent = PoxiaoThemeState.palette.softText,
                        active = currentOverlay == OverlayPage.Backup,
                        onClick = { onOpenOverlay(OverlayPage.Backup) },
                    )
                }
                if (capabilities.canShowInsights) {
                    item {
                        SideNavEntry(
                            title = "学习数据",
                            accent = PoxiaoThemeState.palette.islandEnd,
                            active = currentOverlay == OverlayPage.LearningDashboard,
                            onClick = { onOpenOverlay(OverlayPage.LearningDashboard) },
                        )
                    }
                }
                item {
                    SideNavEntry(
                        title = "工作流中心",
                        accent = PoxiaoThemeState.palette.primary,
                        active = currentOverlay == OverlayPage.WorkflowCenter,
                        onClick = { onOpenOverlay(OverlayPage.WorkflowCenter) },
                    )
                }
                item {
                    SideNavEntry(
                        title = "导出中心",
                        accent = PoxiaoThemeState.palette.backgroundTop,
                        active = currentOverlay == OverlayPage.ExportCenter,
                        onClick = { onOpenOverlay(OverlayPage.ExportCenter) },
                    )
                }
                if (capabilities.canShowCampus) {
                    item {
                        SideNavEntry(
                            title = "校园服务",
                            accent = BambooGlass,
                            active = currentOverlay == OverlayPage.CampusServices || currentOverlay == OverlayPage.CampusMap,
                            onClick = { onOpenOverlay(OverlayPage.CampusServices) },
                        )
                    }
                }
                item {
                    SideNavEntry(
                        title = "科学计算器",
                        accent = CloudWhite,
                        active = currentOverlay == OverlayPage.Calculator,
                        onClick = { onOpenOverlay(OverlayPage.Calculator) },
                    )
                }
                item {
                    SideNavEntry(
                        title = "通知偏好",
                        accent = PoxiaoThemeState.palette.primary,
                        active = currentOverlay == OverlayPage.NotificationPreferences,
                        onClick = { onOpenOverlay(OverlayPage.NotificationPreferences) },
                    )
                }
                item {
                    SideNavEntry(
                        title = "界面偏好",
                        accent = palette.primary,
                        active = currentOverlay == OverlayPage.Preferences,
                        onClick = { onOpenOverlay(OverlayPage.Preferences) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SideNavGroupTitle(
    title: String,
    detail: String,
) {
    val palette = PoxiaoThemeState.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.ink,
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = palette.softText.copy(alpha = 0.8f),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            palette.cardBorder.copy(alpha = 0.4f),
                            palette.cardBorder.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
    }
}

@Composable
private fun SideNavHeader(
    currentLabel: String,
    userName: String = "破晓管家",
    userStatus: String = "系统良好",
) {
    val palette = PoxiaoThemeState.palette
    val accent = palette.primary
    
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.card.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.6f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = 0.15f),
                            Color.Transparent,
                        ),
                    ),
                )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Top Row: Avatar + Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Avatar
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.2f)),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Profile",
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    
                    // Status Pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.6f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(PoxiaoThemeState.palette.ambientGlow),
                            )
                            Text(
                                text = userStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.softText,
                            )
                        }
                    }
                }
                
                // Greeting & Section
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = userName,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                    )
                    Text(
                        text = currentLabel,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun SideNavHeaderChip(
    title: String,
    value: String,
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = palette.ink,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = palette.softText,
            )
        }
    }
}

@Composable
private fun SideNavEntry(
    title: String,
    subtitle: String = "",
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
) {
    val palette = PoxiaoThemeState.palette
    val shape = RoundedCornerShape(20.dp)
    val backgroundBrush = if (active) {
        SolidColor(accent.copy(alpha = 0.12f))
    } else {
        SolidColor(Color.Transparent)
    }
    
    val border = if (active) accent.copy(alpha = 0.18f) else Color.Transparent

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundBrush)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (active) 0.28f else 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = if (active) 0.32f else 0.2f)),
                ) {
                    Box(
                        modifier = Modifier.size(if (active) 36.dp else 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (active) accent else palette.ink.copy(alpha = 0.88f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .width(10.dp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    accent,
                                    accent.copy(alpha = 0.52f),
                                ),
                            ),
                        ),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.softText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (active) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.2f)),
                ) {
                    Text(
                        text = "当前",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}
