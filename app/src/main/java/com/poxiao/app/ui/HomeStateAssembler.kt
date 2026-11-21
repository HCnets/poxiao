package com.poxiao.app.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
    active: Boolean = true,
    snapshotProvider: com.poxiao.app.ui.unified.SnapshotProvider = com.poxiao.app.ui.unified.UnifiedSnapshotLoader,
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
    // active 作为 remember key：当用户从其他页面导航回首页时，所有数据从 SP/Store 重载。
    // 这是页面级最小刷新前置：不依赖 AppEventBus、不污染 ChangePropagator、不新增订阅系统。
    val todoTasks = remember(todoRefreshTrigger.intValue, active) { loadTodoTasks(prefs.todoPrefs) }
    val courseNotes = remember { stores.noteStore.loadNotes() }
    val reviewItems = remember(active) { stores.reviewStore.loadItems() }
    val focusRecords = remember(focusRefreshTrigger.intValue, active) { loadFocusRecords(prefs.focusRecordPrefs) }
    val completedExamWeekIds = remember { loadStringList(prefs.scheduleAuthPrefs, "completed_ids") }

    // 6. 课程表数据
    val cachedSchedule = remember(prefs.authPrefs, prefs.schedulePrefs, capabilities.canShowSchedule, active) {
        if (capabilities.canShowSchedule) loadPrimaryScheduleState(prefs.authPrefs, prefs.schedulePrefs) else null
    }
    val scheduleEvents = remember(capabilities.canShowSchedule, active) {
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

    // 8b. 统一快照（单一状态源，依赖域数据变化触发重算）
    // 域数据（todo/focus/review/vocab）+ 工作流窄签名变化时重载快照。
    // 窄签名只包含首页摘要需要的字段（id + status + title），不包含 currentStepIndex。
    // 步骤级进度由 WorkflowCenterScreen 自行处理，首页不承担步骤级实时追踪。
    // 跨域变化通过 active 参数触发：导航回首页时，所有域数据重载，unifiedSnapshot 联动重算。
    val workflowStore = remember { com.poxiao.app.ui.workflow.WorkflowExecutionStore.getInstance(context) }
    val workflowSignature = buildString {
        workflowStore.activeWorkflows.forEach { w ->
            append(w.workflowId); append(':'); append(w.status.name); append(':'); append(w.intent.title); append('|')
        }
        append("h:")
        workflowStore.historyWorkflows.forEach { w ->
            append(w.workflowId); append(':'); append(w.status.name); append('|')
        }
    }
    val vocabStats by vocabStore.statsFlow.collectAsState()
    val vocabSignature = "${vocabStats.learnedWords}_${vocabStats.streakDays}"
    val unifiedSnapshot = remember(
        todoTasks, focusRecords, reviewItems, workflowSignature, vocabSignature, active,
    ) {
        snapshotProvider.load(context)
    }
    val snapshotSummary = remember(unifiedSnapshot) {
        com.poxiao.app.ui.unified.UnifiedSummaryEngine.buildHomeSnapshotSummary(unifiedSnapshot)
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

    // 10. 助手相关状态（从统一摘要层获取上下文，共享 unifiedSnapshot）
    val assistantContextLines = remember(unifiedSnapshot) {
        com.poxiao.app.ui.unified.UnifiedSummaryEngine.buildAssistantContext(unifiedSnapshot)
    }
    val assistantSummaries = remember(assistantContextLines) {
        assistantContextLines.map { line ->
            com.poxiao.app.data.AssistantContextSummary(
                id = line.id,
                title = line.source,
                body = line.body,
                source = line.source,
                priority = line.priority,
            )
        }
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
        welcomeSummary = welcomeSummary,
        snapshotSummary = snapshotSummary,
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
