package com.poxiao.app.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import com.poxiao.app.security.SecurePrefs
import com.poxiao.app.schedule.AcademicRepository
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 首页状态装配器：负责将依赖、UI状态、数据加载、派生状态组装为统一的 HomeScreenState。
 * 
 * 设计意图：
 * - 将 HomeScreen 中的状态装配逻辑下沉，使 HomeScreen 成为薄壳协调器
 * - 所有状态初始化和派生计算集中管理，便于维护和测试
 * - 不改变任何业务行为，仅做逻辑分层
 */
@Composable
internal fun rememberHomeScreenState(
    context: Context,
    repository: AcademicRepository,
    capabilities: EditionCapabilities,
    initialAssistantHistoryFocusAt: Long?,
): HomeScreenState {
    // 1. 依赖初始化
    val homeDependencies = rememberHomeDependencies(context, repository)
    val gateway = homeDependencies.gateway
    val prefs = homeDependencies.prefs
    val stores = homeDependencies.stores

    // 2. Store 初始化（收拢到 createHomeFeatureStores）
    val featureStores = remember { createHomeFeatureStores() }
    val foodStore = featureStores.foodStore
    val achievementStore = featureStores.achievementStore
    val gamificationStore = featureStores.gamificationStore
    val rescueStore = featureStores.rescueStore
    val vocabStore = featureStores.vocabStore
    val homeContextEngine = remember { com.poxiao.app.data.HomeContextEngine(context) }

    // 3. UI 状态
    val assistantUiState = rememberHomeAssistantUiState(
        assistantSessionBootstrap = remember(stores.assistantStore) { bootstrapHomeAssistantSession(stores.assistantStore) },
        initialPermissionState = stores.permissionStore.load(),
        initialReviewExecutionSummary = loadReviewBridgeExecutionSummary(prefs.assistantBridgePrefs),
        initialReviewExecutionHistory = loadReviewBridgeExecutionHistory(prefs.assistantBridgePrefs),
    )
    val searchUiState = rememberHomeSearchUiState(
        initialGradeCards = loadHomeGradeCache(prefs.campusPrefs),
        initialSearchHistory = loadStringList(prefs.homePrefs, "search_history"),
        initialQuickKeywords = loadHomeQuickKeywords(prefs.homePrefs),
    )
    val workbenchUiState = rememberHomeWorkbenchUiState(
        homeWorkbenchBootstrap = remember(prefs.homePrefs) { bootstrapHomeWorkbench(prefs.homePrefs) },
    )

    // 4. 事件刷新触发器（按语义域拆分，避免无关数据连带重算）
    val eventRefreshTrigger = remember { mutableIntStateOf(0) }  // 保留兼容，后续可移除
    val todoRefreshTrigger = remember { mutableIntStateOf(0) }
    val focusRefreshTrigger = remember { mutableIntStateOf(0) }

    // 5. 数据加载
    val todoTasks = remember(todoRefreshTrigger.intValue) { loadTodoTasks(prefs.todoPrefs) }
    val courseNotes = remember { stores.noteStore.loadNotes() }
    val reviewItems = remember { stores.reviewStore.loadItems() }
    val focusRecords = remember(focusRefreshTrigger.intValue) { loadFocusRecords(prefs.focusRecordPrefs) }
    val completedExamWeekIds = remember { loadStringList(prefs.scheduleAuthPrefs, "completed_ids") }

    // 6. 课程表数据
    val cachedSchedule = remember(prefs.authPrefs, prefs.schedulePrefs, capabilities.canShowSchedule) {
        if (capabilities.canShowSchedule) loadPrimaryScheduleState(prefs.authPrefs, prefs.schedulePrefs) else null
    }
    val scheduleEvents = remember(capabilities.canShowSchedule) {
        if (capabilities.canShowSchedule) loadPrimaryScheduleEvents(prefs.authPrefs, prefs.schedulePrefs) else emptyList()
    }

    // 7. 仪表盘快照（依赖 todoTasks/focusRecords，它们已由各自的 trigger 驱动刷新）
    val dashboardSnapshot = remember(
        cachedSchedule, scheduleEvents, todoTasks, reviewItems, focusRecords, completedExamWeekIds,
    ) {
        buildHomeDashboardSnapshot(
            cachedSchedule = cachedSchedule,
            scheduleEvents = scheduleEvents,
            todoTasks = todoTasks,
            reviewItems = reviewItems,
            focusRecords = focusRecords,
            completedExamWeekIds = completedExamWeekIds,
        )
    }

    // 8. 派生状态
    val favoritePoints = remember(prefs.mapPrefs) { loadHomeFavoritePoints(prefs.mapPrefs) }
    val recentPoints = remember(prefs.mapPrefs) { loadHomeRecentPoints(prefs.mapPrefs) }
    val buildingCandidates = remember(prefs.mapPrefs) { loadHomeBuildingCandidates(prefs.mapPrefs) }
    val boundTask = remember { SecurePrefs.getString(prefs.focusPrefs, "bound_task_title_secure", "bound_task_title") }
    val todayLabel = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("M月d日")) }

    val todayTimeline = remember(
        dashboardSnapshot.nextCourse, dashboardSnapshot.priorityTodo, dashboardSnapshot.pendingGoalTodo,
        boundTask, dashboardSnapshot.urgentExamItem, dashboardSnapshot.urgentReviewItem, dashboardSnapshot.topFocusTask,
    ) {
        buildHomeTodayTimeline(
            nextCourse = dashboardSnapshot.nextCourse,
            urgentExamItem = dashboardSnapshot.urgentExamItem,
            urgentReviewItem = dashboardSnapshot.urgentReviewItem,
            priorityTodo = dashboardSnapshot.priorityTodo,
            pendingGoalTodo = dashboardSnapshot.pendingGoalTodo,
            boundTask = boundTask,
            topFocusTask = dashboardSnapshot.topFocusTask,
        )
    }
    val heroState = remember(
        dashboardSnapshot.urgentReviewItem, dashboardSnapshot.priorityTodo, dashboardSnapshot.nextCourse,
        dashboardSnapshot.pendingGoalTodo, dashboardSnapshot.focusedMinutes, dashboardSnapshot.pendingTodoCount,
    ) {
        buildHomeHeroState(
            urgentReviewItem = dashboardSnapshot.urgentReviewItem,
            priorityTodo = dashboardSnapshot.priorityTodo,
            nextCourse = dashboardSnapshot.nextCourse,
            pendingGoalTodo = dashboardSnapshot.pendingGoalTodo,
            focusedMinutes = dashboardSnapshot.focusedMinutes,
            pendingTodoCount = dashboardSnapshot.pendingTodoCount,
        )
    }
    val welcomeSummary = remember(
        dashboardSnapshot.nextCourse, dashboardSnapshot.priorityTodo,
        dashboardSnapshot.urgentReviewItem, boundTask, dashboardSnapshot.topFocusTask,
    ) {
        buildHomeWelcomeSummary(
            nextCourse = dashboardSnapshot.nextCourse,
            priorityTodo = dashboardSnapshot.priorityTodo,
            urgentReviewItem = dashboardSnapshot.urgentReviewItem,
            boundTask = boundTask,
            topFocusTask = dashboardSnapshot.topFocusTask,
        )
    }
    val contextGreeting = remember(
        dashboardSnapshot.todayClassCount, dashboardSnapshot.pendingTodoCount,
        dashboardSnapshot.focusedMinutes, todoRefreshTrigger.intValue, focusRefreshTrigger.intValue,
    ) {
        homeContextEngine.buildGreeting()
    }

    // 9. 搜索结果
    val localSearchResults = remember(
        searchUiState.searchQuery.value, cachedSchedule, todoTasks, buildingCandidates, courseNotes,
    ) {
        buildHomeLocalSearchResults(
            searchQuery = searchUiState.searchQuery.value,
            cachedSchedule = cachedSchedule,
            todoTasks = todoTasks,
            buildingCandidates = buildingCandidates,
            courseNotes = courseNotes,
        )
    }
    val cachedGradeCards = remember(searchUiState.searchQuery.value, searchUiState.gradeSearchCards.value.size) {
        loadHomeGradeCache(prefs.campusPrefs)
    }
    val gradeSearchResults = remember(
        searchUiState.searchQuery.value, searchUiState.gradeSearchCards.value, cachedGradeCards,
    ) {
        buildHomeGradeSearchResults(
            searchQuery = searchUiState.searchQuery.value,
            liveCards = searchUiState.gradeSearchCards.value,
            cachedCards = cachedGradeCards,
        )
    }

    // 10. 助手相关状态
    val assistantSummaries = remember(
        dashboardSnapshot.todayClassCount, dashboardSnapshot.pendingTodoCount,
        dashboardSnapshot.focusedMinutes, boundTask, searchUiState.gradeSearchCards.value.size, capabilities,
    ) {
        stores.summaryProvider.loadSummaries(capabilities)
    }
    val assistantTools = remember(assistantUiState.assistantPermissionState.value, capabilities) {
        stores.toolKit.availableTools(assistantUiState.assistantPermissionState.value, capabilities)
    }

    return HomeScreenState(
        // 依赖
        gateway = gateway,
        prefs = prefs,
        stores = stores,
        // Store
        foodStore = foodStore,
        achievementStore = achievementStore,
        gamificationStore = gamificationStore,
        rescueStore = rescueStore,
        vocabStore = vocabStore,
        // UI 状态
        assistantUiState = assistantUiState,
        searchUiState = searchUiState,
        workbenchUiState = workbenchUiState,
        eventRefreshTrigger = eventRefreshTrigger,
        todoRefreshTrigger = todoRefreshTrigger,
        focusRefreshTrigger = focusRefreshTrigger,
        // 数据
        todoTasks = todoTasks,
        courseNotes = courseNotes,
        reviewItems = reviewItems,
        focusRecords = focusRecords,
        cachedSchedule = cachedSchedule,
        scheduleEvents = scheduleEvents,
        // 仪表盘快照
        dashboardSnapshot = dashboardSnapshot,
        // 派生状态
        favoritePoints = favoritePoints,
        recentPoints = recentPoints,
        buildingCandidates = buildingCandidates,
        boundTask = boundTask,
        todayLabel = todayLabel,
        todayTimeline = todayTimeline,
        heroState = heroState,
        welcomeSummary = welcomeSummary,
        contextGreeting = contextGreeting,
        // 搜索结果
        localSearchResults = localSearchResults,
        gradeSearchResults = gradeSearchResults,
        cachedGradeCards = cachedGradeCards,
        // 助手状态
        assistantSummaries = assistantSummaries,
        assistantTools = assistantTools,
    )
}
