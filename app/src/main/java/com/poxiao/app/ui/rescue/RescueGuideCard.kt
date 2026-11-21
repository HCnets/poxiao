package com.poxiao.app.ui.rescue

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.HomeModuleSize
import com.poxiao.app.ui.LiquidGlassCard
import com.poxiao.app.ui.rendercore.RenderSurfaceRole
import com.poxiao.app.ui.homeSectionTitleStyle
import com.poxiao.app.ui.interactions.rememberHapticManager
import com.poxiao.app.ui.recordRescueCourseQuery
import com.poxiao.app.ui.theme.PoxiaoThemeState

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeRescueGuideCard(
    modifier: Modifier,
    paired: Boolean,
    moduleSize: HomeModuleSize,
    store: RescueGuideStore,
    onGeneratePlan: (RescueCourse) -> Unit,
    onStartFocus: (RescueCourse) -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    val haptic = rememberHapticManager()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCourse by remember { mutableStateOf<RescueCourse?>(null) }
    val searchResults = remember(searchQuery) { RescueCourseSeed.search(searchQuery) }
    val recentCourses by store.recentCoursesFlow.collectAsState()

    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        tint = palette.card,
        borderColor = palette.cardBorder,
        surfaceRole = RenderSurfaceRole.GlassCard,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "挂科急救",
                style = homeSectionTitleStyle(moduleSize),
                color = palette.ink,
            )
            Text(
                "48 小时极限生存指南",
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink.copy(alpha = 0.5f),
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 搜索框
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    selectedCourse = null
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索课程名...", color = palette.ink.copy(alpha = 0.4f)) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.primary)
                },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    if (searchResults.size == 1) {
                        selectedCourse = searchResults.first()
                        recordRescueCourseQuery(store, searchResults.first().id)
                        haptic.playLightClick()
                    }
                }),
            )

            // 搜索结果下拉
            AnimatedVisibility(
                visible = searchQuery.isNotBlank() && selectedCourse == null && searchResults.isNotEmpty(),
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(6.dp))
                    searchResults.take(5).forEach { course ->
                        Surface(
                            onClick = {
                                selectedCourse = course
                                searchQuery = course.name
                                recordRescueCourseQuery(store, course.id)
                                haptic.playLightClick()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(course.name, color = palette.ink, fontWeight = FontWeight.Medium)
                                Text(
                                    "${course.department} · 难度 ${"★".repeat(course.difficulty)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.ink.copy(alpha = 0.5f),
                                )
                            }
                        }
                    }
                }
            }

            // 最近查询
            if (selectedCourse == null && searchQuery.isBlank() && recentCourses.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "最近查询",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.ink.copy(alpha = 0.5f),
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    recentCourses.forEach { course ->
                        Surface(
                            onClick = {
                                selectedCourse = course
                                searchQuery = course.name
                                haptic.playLightClick()
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = palette.primary.copy(alpha = 0.1f),
                        ) {
                            Text(
                                course.name,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                            )
                        }
                    }
                }
            }

            // 课程详情
            selectedCourse?.let { course ->
                Spacer(modifier = Modifier.height(12.dp))
                RescueCourseDetail(course, palette)
                Spacer(modifier = Modifier.height(12.dp))

                // 操作按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = {
                            haptic.playHeavyClick()
                            onGeneratePlan(course)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.primary,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                "生成 48h 计划",
                                color = Color.White,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            haptic.playHeavyClick()
                            onStartFocus(course)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.primary.copy(alpha = 0.1f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = palette.primary,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "立即专注",
                                color = palette.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RescueCourseDetail(course: RescueCourse, palette: com.poxiao.app.ui.theme.PoxiaoPalette) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.ink.copy(alpha = 0.04f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    course.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.ink,
                )
                Text(
                    "★".repeat(course.difficulty),
                    color = palette.warning,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "${course.department} · ${course.examFormat}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink.copy(alpha = 0.6f),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "核心考点",
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                course.keyTopics.forEach { topic ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = palette.primary.copy(alpha = 0.1f),
                    ) {
                        Text(
                            topic,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "速成建议",
                style = MaterialTheme.typography.labelMedium,
                color = palette.ambientGlow,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                course.crashTip,
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink.copy(alpha = 0.7f),
            )
            if (course.pastExamYears.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "历年真题年份：${course.pastExamYears.joinToString("、")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.ink.copy(alpha = 0.4f),
                )
            }
        }
    }
}
