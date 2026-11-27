package com.poxiao.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poxiao.app.schedule.AcademicCourseBlock
import com.poxiao.app.ui.theme.BambooGlass
import com.poxiao.app.ui.theme.BambooStroke
import com.poxiao.app.ui.theme.PoxiaoThemeState
import java.time.LocalDate

@Composable
internal fun DaySummaryCard(
    title: String,
    body: String,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (selected) PoxiaoThemeState.palette.card.copy(alpha = 0.3f) else PoxiaoThemeState.palette.card.copy(alpha = 0.22f),
        border = BorderStroke(
            1.dp,
            if (selected) PoxiaoThemeState.palette.cardBorder else BambooStroke.copy(alpha = 0.16f),
        ),
        modifier = Modifier
            .width(220.dp)
            .clickable(enabled = onClick != null) { onClick?.invoke() },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = PoxiaoThemeState.palette.ink)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = PoxiaoThemeState.palette.ink.copy(alpha = 0.74f))
        }
    }
}

@Composable
internal fun TrendInsightCard(
    title: String,
    headline: String,
    body: String,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = PoxiaoThemeState.palette.card.copy(alpha = 0.24f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.18f)),
        modifier = Modifier.width(228.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SelectionChip(text = title, chosen = true, onClick = {})
            Text(
                headline,
                style = MaterialTheme.typography.titleMedium,
                color = PoxiaoThemeState.palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = PoxiaoThemeState.palette.ink.copy(alpha = 0.74f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun CourseCell(
    courses: List<AcademicCourseBlock>,
    reviewBlocks: List<ScheduleReviewBlock> = emptyList(),
    selectedCourse: AcademicCourseBlock?,
    onClick: (AcademicCourseBlock) -> Unit,
    onReviewClick: (ScheduleReviewBlock) -> Unit = {},
) {
    val primaryCourse = courses.firstOrNull()
    val primaryReview = reviewBlocks.firstOrNull()
    val hasConflict = courses.size > 1 || (courses.isNotEmpty() && reviewBlocks.isNotEmpty())
    val isSelected = primaryCourse != null && selectedCourse?.let {
        courses.any { course ->
            it.courseName == course.courseName && it.dayOfWeek == course.dayOfWeek && it.majorIndex == course.majorIndex
        }
    } == true
    val isRelated = primaryCourse != null && selectedCourse != null && courses.any { selectedCourse.courseName == it.courseName }
    
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = when {
            hasConflict -> PoxiaoThemeState.palette.warning.copy(alpha = 0.18f)
            isSelected -> PoxiaoThemeState.palette.card.copy(alpha = 0.34f)
            isRelated -> PoxiaoThemeState.palette.card.copy(alpha = 0.28f)
            primaryReview != null -> PoxiaoThemeState.palette.islandEnd.copy(alpha = 0.24f)
            else -> PoxiaoThemeState.palette.card.copy(alpha = 0.22f)
        },
        border = BorderStroke(
            1.dp,
            when {
                hasConflict -> PoxiaoThemeState.palette.warning.copy(alpha = 0.4f)
                isSelected -> PoxiaoThemeState.palette.cardBorder
                isRelated -> BambooStroke.copy(alpha = 0.2f)
                primaryReview != null -> PoxiaoThemeState.palette.islandEnd.copy(alpha = 0.4f)
                else -> BambooStroke.copy(alpha = 0.14f)
            },
        ),
        modifier = Modifier
            .heightIn(min = 108.dp)
            .clickable(enabled = primaryCourse != null || primaryReview != null) {
                if (primaryCourse != null) primaryCourse.let(onClick)
                else primaryReview?.let(onReviewClick)
            },
    ) {
        if (primaryCourse == null && primaryReview == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("留白", style = MaterialTheme.typography.bodyMedium, color = PoxiaoThemeState.palette.ink.copy(alpha = 0.35f))
            }
        } else if (primaryCourse != null) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(primaryCourse.accent)),
                )
                Text(
                    if (hasConflict) "发生冲突" else primaryCourse.courseName,
                    style = MaterialTheme.typography.titleMedium,
                    color = PoxiaoThemeState.palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasConflict) {
                    val conflictText = if (reviewBlocks.isNotEmpty()) "课程与复习冲突" else "${courses.size} 门课程冲突"
                    Text(conflictText, style = MaterialTheme.typography.bodySmall, color = PoxiaoThemeState.palette.warning)
                } else {
                    Text(primaryCourse.classroom, style = MaterialTheme.typography.bodyMedium, color = PoxiaoThemeState.palette.ink.copy(alpha = 0.72f))
                    Text(primaryCourse.teacher.ifBlank { "教师待补充" }, style = MaterialTheme.typography.bodyMedium, color = PoxiaoThemeState.palette.ink.copy(alpha = 0.68f))
                }
            }
        } else if (primaryReview != null) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SelectionChip(text = "智能复习", chosen = true, onClick = {})
                    if (primaryReview.suggestedMajorIndex != null) {
                        Surface(
                            shape = CircleShape,
                            color = PoxiaoThemeState.palette.islandEnd.copy(alpha = 0.2f),
                            modifier = Modifier.size(48.dp).clickable { onReviewClick(primaryReview) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "智能调优",
                                    tint = PoxiaoThemeState.palette.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                Text(
                    primaryReview.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = PoxiaoThemeState.palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (primaryReview.conflictCourseName != null) {
                    Text(
                        "与 ${primaryReview.conflictCourseName} 冲突",
                        style = MaterialTheme.typography.bodySmall,
                        color = PoxiaoThemeState.palette.warning
                    )
                } else if (primaryReview.focusGoal > 0) {
                    Text(
                        "专注 ${primaryReview.focusCount}/${primaryReview.focusGoal}",
                        style = MaterialTheme.typography.bodySmall,
                        color = PoxiaoThemeState.palette.ink.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun MonthCell(
    date: LocalDate?,
    selected: Boolean,
    active: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "month-cell",
    )
    val palette = PoxiaoThemeState.palette
    val background = when {
        selected -> Brush.verticalGradient(listOf(palette.card.copy(alpha = 0.72f), BambooGlass))
        active -> Brush.verticalGradient(listOf(palette.card.copy(alpha = 0.46f), palette.card.copy(alpha = 0.26f)))
        else -> Brush.verticalGradient(listOf(palette.card.copy(alpha = 0.20f), palette.card.copy(alpha = 0.12f)))
    }

    Box(
        modifier = Modifier
            .width(40.dp)
            .height(52.dp)
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .border(
                BorderStroke(1.dp, if (selected) BambooStroke else palette.cardBorder),
                RoundedCornerShape(16.dp),
            )
            .clickable(enabled = date != null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (date != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (isToday) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(PoxiaoThemeState.palette.islandEnd, Color.Transparent))),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) PoxiaoThemeState.palette.ink else PoxiaoThemeState.palette.ink,
                )
                if (active) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(PoxiaoThemeState.palette.secondary, PoxiaoThemeState.palette.ambientGlow))),
                    )
                }
            }
        }
    }
}
