package com.poxiao.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.poxiao.app.ui.workflow.WorkflowExecutionStore

/**
 * 首页模块渲染提供层：将 renderHomeModule lambda 从 HomeScreen 外提。
 *
 * 设计意图：
 * - 将 HomeScreen 中 80+ 行的模块特化渲染逻辑下沉
 * - isSupported 判断、参数映射、特化行为完全不变
 * - HomeScreen 不再保留大段模块特化渲染逻辑
 */
@Composable
internal fun rememberHomeModuleRenderer(
    state: HomeScreenState,
    dialogState: HomeDialogState,
    actionDispatcher: HomeActionDispatcher,
    capabilities: EditionCapabilities,
    poxiaoAppUiState: PoxiaoAppUiState,
    onOpenMap: () -> Unit,
    onOpenScheduleDay: () -> Unit,
    onOpenScheduleExamWeek: () -> Unit,
    onOpenTodoPending: (TodoFilter) -> Unit,
    onOpenPomodoro: () -> Unit,
    onOpenReviewPlanner: () -> Unit,
    onOpenAssistantPermissions: () -> Unit,
    onOpenVocab: () -> Unit,
    onOpenWorkflowCenter: () -> Unit = {},
): @Composable (HomeModule, androidx.compose.ui.Modifier, Boolean) -> Unit {
    val context = LocalContext.current
    val workflowStore = remember { WorkflowExecutionStore.getInstance(context) }
    val assistantUiState = state.assistantUiState
    val conversations = assistantUiState.conversations
    val activeConversationId = assistantUiState.activeConversationId.value
    val prompt = assistantUiState.prompt.value
    val imageUri = assistantUiState.imageUri.value
    val assistantBusy = assistantUiState.assistantBusy.value
    val expandedReviewExecutionAt = assistantUiState.expandedReviewExecutionAt.value
    val reviewExecutionSummary = assistantUiState.reviewExecutionSummary.value
    val reviewExecutionHistory = assistantUiState.reviewExecutionHistory.value
    val activeConversation = conversations.firstOrNull { it.id == activeConversationId } ?: conversations.first()

    return { module, modifier, paired ->
        val isSupported = when (module) {
            HomeModule.Metrics -> capabilities.canShowSchedule || capabilities.canShowTodo
            HomeModule.Rhythm -> true
            HomeModule.Learning -> true
            HomeModule.QuickPoints -> capabilities.canShowCampus
            HomeModule.RecentPoints -> capabilities.canShowCampus
            HomeModule.Food -> true
            HomeModule.Rescue -> true
            HomeModule.Vocab -> true
            HomeModule.Assistant -> true
        }

        if (isSupported) {
            HomeModuleRenderer(
                module = module,
                modifier = modifier,
                paired = paired,
                moduleSizes = state.workbenchUiState.moduleSizes,
                collapsedModules = state.workbenchUiState.collapsedModules,
                todayClassCount = state.dashboardSnapshot.todayClassCount,
                pendingExamItems = state.dashboardSnapshot.pendingExamItems,
                pendingTodoCount = state.dashboardSnapshot.pendingTodoCount,
                focusedMinutes = state.dashboardSnapshot.focusedMinutes,
                todayTimeline = state.todayTimeline,
                topFocusTask = state.dashboardSnapshot.topFocusTask,
                pendingReviewItems = state.dashboardSnapshot.pendingReviewItems,
                urgentReviewItem = state.dashboardSnapshot.urgentReviewItem,
                pendingGoalTodo = state.dashboardSnapshot.pendingGoalTodo,
                favoritePoints = state.favoritePoints,
                recentPoints = state.recentPoints,
                conversations = conversations,
                activeConversationId = activeConversationId,
                activeConversation = activeConversation,
                assistantTools = state.assistantTools,
                assistantSummaries = state.assistantSummaries,
                reviewExecutionSummary = reviewExecutionSummary,
                reviewExecutionHistory = reviewExecutionHistory,
                expandedReviewExecutionAt = expandedReviewExecutionAt,
                prompt = prompt,
                imageUri = imageUri,
                assistantBusy = assistantBusy,
                onToggleModuleCollapsed = actionDispatcher.moduleActions.onToggleModuleCollapsed,
                onOpenMap = onOpenMap,
                onOpenScheduleDay = onOpenScheduleDay,
                onOpenScheduleExamWeek = onOpenScheduleExamWeek,
                onOpenTodoPending = onOpenTodoPending,
                onOpenPomodoro = onOpenPomodoro,
                onOpenReviewPlanner = onOpenReviewPlanner,
                onOpenReviewPlannerSeeded = actionDispatcher.moduleActions.onOpenReviewPlannerSeeded,
                onOpenAssistantPermissions = onOpenAssistantPermissions,
                onBindReviewFocus = actionDispatcher.moduleActions.onBindReviewFocus,
                onBindGoalTodoFocus = actionDispatcher.moduleActions.onBindGoalTodoFocus,
                onSelectConversation = actionDispatcher.moduleActions.onSelectConversation,
                onCreateConversation = actionDispatcher.moduleActions.onCreateConversation,
                onPromptTool = actionDispatcher.moduleActions.onPromptTool,
                onInjectSummary = actionDispatcher.moduleActions.onInjectSummary,
                onToggleExecutionExpanded = actionDispatcher.moduleActions.onToggleExecutionExpanded,
                onUndoExecution = actionDispatcher.moduleActions.onUndoExecution,
                onReplayExecution = actionDispatcher.moduleActions.onReplayExecution,
                onPromptChange = actionDispatcher.moduleActions.onPromptChange,
                onImageUriChange = actionDispatcher.moduleActions.onImageUriChange,
                onSend = actionDispatcher.moduleActions.onSend,
                onActionClick = actionDispatcher.handleAssistantAction,
                isToxicInterviewMode = poxiaoAppUiState.isToxicInterviewMode,
                foodStore = state.foodStore,
                onOrderFood = { dialogState.showOrderFoodDialog.value = true },
                onFoodRecommend = { count ->
                    tryUnlockFoodAdventurer(state.achievementStore, count)?.let {
                        dialogState.achievementToShow.value = it
                    }
                },
                rescueStore = state.rescueStore,
                onRescueGeneratePlan = { course ->
                    assistantUiState.prompt.value = "请为「${course.name}」生成一份 48 小时极限复习计划。核心考点：${course.keyTopics.joinToString("、")}。考试形式：${course.examFormat}。"
                },
                onRescueStartFocus = { course ->
                    bindRescueFocusTask(state.prefs.focusPrefs, course)
                    onOpenPomodoro()
                },
                vocabStore = state.vocabStore,
                onOpenVocab = onOpenVocab,
                onVocabWordReviewed = { recordVocabReviewXp(state.gamificationStore) },
                onOpenWorkflowCenter = onOpenWorkflowCenter,
                activeWorkflow = workflowStore.activeWorkflows.firstOrNull()
            )
        }
    }
}
