package com.poxiao.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import com.poxiao.app.notes.CourseNoteSeed
import com.poxiao.app.ui.theme.BambooGlass
import com.poxiao.app.ui.theme.BambooStroke
import com.poxiao.app.ui.theme.CloudWhite
import com.poxiao.app.ui.theme.PoxiaoThemeState

private data class QuickEntrySpec(
    val title: String,
    val subtitle: String,
    val accent: Color,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
internal fun HomeWelcomeCard(
    todayLabel: String,
    contextGreeting: String,
    homeEditMode: Boolean,
    nextCourseSubtitle: String,
    priorityTodoTitle: String,
    urgentReviewTitle: String,
    pomodoroSubtitle: String,
    onToggleEditMode: () -> Unit,
    onOpenScheduleDay: () -> Unit,
    onOpenTodoPending: (TodoFilter) -> Unit,
    onOpenReviewPlanner: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onOpenTodayLearning: () -> Unit,
    capabilities: EditionCapabilities = LocalEditionCapabilities.current,
    isToxicInterviewMode: Boolean = false,
) {
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("破晓", style = MaterialTheme.typography.headlineLarge, color = PoxiaoThemeState.palette.ink)
            ActionPill(
                text = if (homeEditMode) "完成编辑" else "编辑工作台",
                background = if (homeEditMode) PoxiaoThemeState.palette.primary else PoxiaoThemeState.palette.backgroundTop,
                onClick = onToggleEditMode,
            )
        }
        Text(
            todayLabel,
            style = MaterialTheme.typography.labelSmall,
            color = PoxiaoThemeState.palette.softText,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            contextGreeting,
            style = MaterialTheme.typography.bodyMedium,
            color = PoxiaoThemeState.palette.softText,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (homeEditMode) {
            Text(
                "当前处于编辑模式，可调整模块显隐、顺序和尺寸。",
                style = MaterialTheme.typography.bodyMedium,
                color = PoxiaoThemeState.palette.ink.copy(alpha = 0.68f),
            )
            Spacer(modifier = Modifier.height(16.dp))
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }
        val quickEntries = buildList {
            if (capabilities.canShowSchedule) {
                add(
                    QuickEntrySpec(
                        title = "今日课表",
                        subtitle = nextCourseSubtitle,
                        accent = PoxiaoThemeState.palette.primary,
                        icon = PrimarySection.Plan.icon,
                        onClick = onOpenScheduleDay,
                    ),
                )
            }
            add(
                QuickEntrySpec(
                    title = "待办清单",
                    subtitle = priorityTodoTitle,
                    accent = PoxiaoThemeState.palette.primary,
                    icon = PrimarySection.Todo.icon,
                    onClick = { onOpenTodoPending(TodoFilter.All) },
                ),
            )
            add(
                QuickEntrySpec(
                    title = "今日学习",
                    subtitle = "今天该复习什么",
                    accent = PoxiaoThemeState.palette.primary,
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onOpenTodayLearning,
                ),
            )
            add(
                QuickEntrySpec(
                    title = "番茄钟",
                    subtitle = pomodoroSubtitle,
                    accent = PoxiaoThemeState.palette.secondary,
                    icon = PrimarySection.Pomodoro.icon,
                    onClick = onOpenPomodoro,
                ),
            )
        }
        quickEntries.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { entry ->
                    HomeQuickEntry(
                        title = entry.title,
                        subtitle = entry.subtitle,
                        accent = entry.accent,
                        icon = entry.icon,
                        onClick = entry.onClick,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
internal fun HomeSearchPanel(
    searchQuery: String,
    heroAccent: Color,
    searchHistory: List<String>,
    quickKeywords: List<String>,
    localSearchResults: List<HomeSearchResult>,
    gradeSearchResults: List<HomeSearchResult>,
    gradeSearchLoading: Boolean,
    gradeSearchStatus: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectKeyword: (String) -> Unit,
    onResultClick: (HomeSearchResult) -> Unit,
    capabilities: EditionCapabilities = LocalEditionCapabilities.current,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                "搜索",
                style = com.poxiao.app.ui.dawn.Dawn.section,
                color = com.poxiao.app.ui.dawn.Dawn.Ink,
            )
            Text(
                if (searchQuery.isBlank()) {
                    if (capabilities.canShowAcademic) "课程 · 待办 · 成绩" else "待办 · 笔记 · 楼栋"
                } else {
                    "命中 ${(localSearchResults.size + (if (capabilities.canShowAcademic) gradeSearchResults.size else 0)).coerceAtMost(8)} 条"
                },
                style = com.poxiao.app.ui.dawn.Dawn.label.copy(
                    color = com.poxiao.app.ui.dawn.Dawn.InkSoft,
                ),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        com.poxiao.app.ui.dawn.DawnHairline()
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = {
                Text(
                    if (capabilities.canShowAcademic) "搜索课程、待办、成绩、教学楼" else "搜索待办、笔记、教学楼",
                    style = com.poxiao.app.ui.dawn.Dawn.bodySoft.copy(fontSize = 14.sp),
                )
            },
            shape = RoundedCornerShape(2.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = com.poxiao.app.ui.dawn.Dawn.Jade,
                unfocusedBorderColor = com.poxiao.app.ui.dawn.Dawn.HairlineStrong,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                cursorColor = com.poxiao.app.ui.dawn.Dawn.Jade,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (searchQuery.isBlank()) {
            if (searchHistory.isNotEmpty()) {
                Text("最近搜索", style = MaterialTheme.typography.titleMedium, color = PoxiaoThemeState.palette.ink)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    searchHistory.take(8).forEach { history ->
                        key(history) {
                            ActionPill(history, PoxiaoThemeState.palette.backgroundTop) { onSelectHistory(history) }
                        }
                    }
                    ActionPill("清空", CloudWhite, onClick = onClearHistory)
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            Text("快捷词", style = MaterialTheme.typography.titleMedium, color = PoxiaoThemeState.palette.ink)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quickKeywords.forEach { keyword ->
                    key(keyword) {
                        ActionPill(keyword, BambooGlass) { onSelectKeyword(keyword) }
                    }
                }
            }
        }
        if (searchQuery.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            val mergedResults = remember {
                derivedStateOf {
                    if (capabilities.canShowAcademic) localSearchResults + gradeSearchResults else localSearchResults
                }
            }.value
            if (mergedResults.isEmpty()) {
                Text(
                    text = if (capabilities.canShowAcademic && gradeSearchLoading) "正在整理搜索结果..." else gradeSearchStatus.ifBlank { "当前没有匹配结果。" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = PoxiaoThemeState.palette.ink.copy(alpha = 0.72f),
                )
            } else {
                mergedResults.take(8).forEachIndexed { index, result ->
                    key(result.id) {
                        SearchResultRow(
                            result = result,
                            onClick = { onResultClick(result) },
                        )
                    }
                    if (index != minOf(mergedResults.size, 8) - 1) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                if (capabilities.canShowAcademic && gradeSearchStatus.isNotBlank() && gradeSearchResults.isEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(gradeSearchStatus, style = MaterialTheme.typography.bodySmall, color = PoxiaoThemeState.palette.ink.copy(alpha = 0.68f))
                }
            }
        }
    }
}

@Composable
internal fun HomeWorkbenchHeader(
    homeEditMode: Boolean,
    visibleModulesCount: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("工作台模块", style = MaterialTheme.typography.titleLarge, color = PoxiaoThemeState.palette.ink)
            Text(
                if (homeEditMode) {
                    "当前可直接调整模块显隐、顺序和尺寸。"
                } else {
                    "下面开始是首页的可编排模块，按你的学习节奏自由组合。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = PoxiaoThemeState.palette.ink.copy(alpha = 0.68f),
            )
        }
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White.copy(alpha = 0.28f),
            border = BorderStroke(1.dp, BambooStroke.copy(alpha = 0.24f)),
        ) {
            Text(
                text = "$visibleModulesCount 个模块",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = PoxiaoThemeState.palette.ink,
            )
        }
    }
}
