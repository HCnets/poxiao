package com.poxiao.app.ui


import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.dawn.DawnBackground
import com.poxiao.app.ui.dawn.DawnMasthead
import com.poxiao.app.ui.dawn.DawnTodaySection
import com.poxiao.app.notes.CourseNoteSeed
import com.poxiao.app.review.ReviewPlannerSeed
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.ui.home.CampusHomeScreen

import com.poxiao.app.ui.unified.HomeSnapshotSummary

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun HomeScreenContent(
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    todayLabel: String,
    contextGreeting: String,
    homeEditMode: Boolean,
    welcomeSummary: HomeWelcomeSummary,
    snapshotSummary: HomeSnapshotSummary,
    searchQuery: String,
    searchHistory: List<String>,
    quickKeywords: List<String>,
    localSearchResults: List<HomeSearchResult>,
    gradeSearchResults: List<HomeSearchResult>,
    gradeSearchLoading: Boolean,
    gradeSearchStatus: String,
    visibleModules: List<HomeModule>,
    moduleSizes: Map<HomeModule, HomeModuleSize>,
    draggingModule: HomeModule?,
    dragOffsetY: Float,
    dragSwapThreshold: Float,
    moduleRows: List<List<HomeModule>>,
    renderHomeModule: @Composable (HomeModule, androidx.compose.ui.Modifier, Boolean) -> Unit,
    onToggleEditMode: () -> Unit,
    onOpenScheduleDay: () -> Unit,
    onOpenTodoPending: (TodoFilter) -> Unit,
    onOpenReviewPlanner: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onOpenTodayLearning: () -> Unit,
    onOpenScheduleExamWeek: () -> Unit,
    onOpenWorkflowCenter: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectKeyword: (String) -> Unit,
    onSearchResultClick: (HomeSearchResult) -> Unit,
    onToggleModuleVisibility: (HomeModule) -> Unit,
    onDragStart: (HomeModule) -> Unit,
    onDragCancel: () -> Unit,
    onDragEnd: () -> Unit,
    onDragMove: (HomeModule, Float) -> Unit,
    onSelectModuleSize: (HomeModule, HomeModuleSize) -> Unit,
    capabilities: EditionCapabilities = LocalEditionCapabilities.current,
    isToxicInterviewMode: Boolean = false,
 ) {
    val shortGreeting = contextGreeting
        .substringBefore('，')
        .substringBefore(',')
        .ifBlank { "你好" }
        .let { if (it.endsWith("好")) "$it！" else it }
    CampusHomeScreen(
        todayLabel = todayLabel,
        greeting = shortGreeting,
        onOpenScheduleDay = onOpenScheduleDay,
        onOpenTodoPending = { onOpenTodoPending(TodoFilter.All) },
        onOpenTodayLearning = onOpenTodayLearning,
        onOpenPomodoro = onOpenPomodoro,
    )
}

