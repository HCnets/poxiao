package com.poxiao.app.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.poxiao.app.data.PreferencesManager
import com.poxiao.app.notes.CourseNoteSeed
import com.poxiao.app.review.ReviewItem
import com.poxiao.app.review.ReviewPlannerSeed
import com.poxiao.app.security.SecurePrefs
import kotlinx.coroutines.CoroutineScope

/**
 * 首页动作分发器：将 HomeScreen 中所有动作 lambda 集中构建。
 *
 * 设计意图：
 * - 将 HomeScreen 中 200+ 行的动作定义下沉到独立函数
 * - 动作语义、触发条件、副作用行为完全不变
 * - HomeScreen 只需调用 actionDispatcher.xxx，不再内联业务逻辑
 */
@Composable
internal fun rememberHomeActionDispatcher(
    context: Context,
    scope: CoroutineScope,
    state: HomeScreenState,
    dialogState: HomeDialogState,
    poxiaoAppUiState: PoxiaoAppUiState,
    dragSwapThreshold: Float,
    onOpenMap: () -> Unit,
    onOpenScheduleDay: () -> Unit,
    onOpenScheduleExamWeek: () -> Unit,
    onOpenCampusServices: () -> Unit,
    onOpenTodoPending: (TodoFilter) -> Unit,
    onOpenPomodoro: () -> Unit,
    onOpenReviewPlanner: () -> Unit,
    onOpenReviewPlannerSeeded: (ReviewPlannerSeed) -> Unit,
    onOpenAssistantPermissions: () -> Unit,
    onOpenCourseNotes: (CourseNoteSeed?) -> Unit,
    onOpenVocab: () -> Unit,
): HomeActionDispatcher {
    val prefs = state.prefs
    val stores = state.stores
    val assistantUiState = state.assistantUiState
    val searchUiState = state.searchUiState
    val workbenchUiState = state.workbenchUiState
    val assistantStore = stores.assistantStore
    val toolKit = stores.toolKit
    val capabilities = LocalEditionCapabilities.current

    // 模块折叠切换
    val toggleCollapsedModule: (HomeModule) -> Unit = { module ->
        val updatedCollapsedModules = toggleHomeCollapsedModule(workbenchUiState.collapsedModules, module)
        workbenchUiState.collapsedModules.clear()
        workbenchUiState.collapsedModules.addAll(updatedCollapsedModules)
        saveCollapsedHomeModules(prefs.homePrefs, workbenchUiState.collapsedModules)
    }

    // 复习专注绑定
    val bindReviewFocusAndOpenPomodoro: (ReviewItem) -> Unit = { review ->
        bindHomeReviewFocus(prefs.focusPrefs, review)
        onOpenPomodoro()
    }

    // 专注目标绑定
    val bindGoalTodoFocusAndOpenPomodoro: (com.poxiao.app.todo.TodoTask) -> Unit = { task ->
        bindHomeGoalTodoFocus(prefs.focusPrefs, task)
        onOpenPomodoro()
    }

    // 创建会话
    val createAssistantConversationAndActivate: () -> Unit = {
        applyHomeAssistantConversationCreation(
            assistantStore = assistantStore,
            assistantUiState = assistantUiState,
        )
    }

    // 执行展开切换
    val toggleExecutionExpandedAt: (Long) -> Unit = { executedAt ->
        assistantUiState.expandedReviewExecutionAt.value = toggleExpandedReviewExecution(
            currentExpandedAt = assistantUiState.expandedReviewExecutionAt.value,
            executedAt = executedAt,
        )
    }

    // 打开复习计划
    val openReviewPlannerSeededFromExecution: (ReviewBridgeExecutionSummary) -> Unit = { execution ->
        onOpenReviewPlannerSeeded(buildReviewPlannerSeed(execution))
    }

    // 撤销执行
    val undoExecutionAction: (ReviewBridgeExecutionSummary) -> Unit = { execution ->
        applyHomeReviewUndoAction(
            context = context,
            assistantBridgePrefs = prefs.assistantBridgePrefs,
            assistantUiState = assistantUiState,
            execution = execution,
        )
    }

    // 重放执行
    val replayExecutionAction: (ReviewBridgeExecutionSummary) -> Unit = { execution ->
        applyHomeReviewReplayAction(
            context = context,
            assistantBridgePrefs = prefs.assistantBridgePrefs,
            assistantUiState = assistantUiState,
            execution = execution,
        )
    }

    // 发送助手消息
    val sendAssistantPrompt: () -> Unit = {
        applyHomeAssistantSend(
            scope = scope,
            gateway = state.gateway,
            context = context,
            toolKit = toolKit,
            assistantBridgePrefs = prefs.assistantBridgePrefs,
            assistantUiState = assistantUiState,
            assistantSummaries = state.assistantSummaries,
            assistantTools = state.assistantTools,
            capabilities = capabilities,
            isToxicInterviewMode = poxiaoAppUiState.isToxicInterviewMode,
            // 工作流首步自动执行参数
            todoPrefs = prefs.todoPrefs,
            focusPrefs = prefs.focusPrefs,
            assistantStore = assistantStore,
            onOpenMap = onOpenMap,
            onOpenPomodoro = onOpenPomodoro,
            onShowOrderFoodDialog = { dialogState.showOrderFoodDialog.value = true },
            onPromptChange = { assistantUiState.prompt.value = it },
        )
    }

    // Assistant Action 处理
    val handleAssistantAction: (com.poxiao.app.ui.components.charts.ParsedAction) -> Unit = { action ->
        executeAssistantAction(
            action = action,
            context = context,
            todoPrefs = prefs.todoPrefs,
            focusPrefs = prefs.focusPrefs,
            assistantStore = assistantStore,
            onOpenMap = onOpenMap,
            onOpenPomodoro = onOpenPomodoro,
            onShowOrderFoodDialog = { dialogState.showOrderFoodDialog.value = true },
            onPromptChange = { assistantUiState.prompt.value = it },
        )
    }

    // 模块动作包
    val moduleActions = HomeModuleActionPack(
        onToggleModuleCollapsed = toggleCollapsedModule,
        onBindReviewFocus = bindReviewFocusAndOpenPomodoro,
        onBindGoalTodoFocus = bindGoalTodoFocusAndOpenPomodoro,
        onSelectConversation = { assistantUiState.activeConversationId.value = it },
        onCreateConversation = createAssistantConversationAndActivate,
        onPromptTool = { tool -> assistantUiState.prompt.value = "${tool.title}：${tool.description}" },
        onInjectSummary = { summary -> applyHomeAssistantSummaryInjection(assistantUiState, summary) },
        onToggleExecutionExpanded = toggleExecutionExpandedAt,
        onOpenReviewPlannerSeeded = openReviewPlannerSeededFromExecution,
        onUndoExecution = { assistantUiState.reviewExecutionSummary.value?.let { undoExecutionAction(it) } },
        onReplayExecution = replayExecutionAction,
        onPromptChange = { assistantUiState.prompt.value = it },
        onImageUriChange = { uri -> assistantUiState.imageUri.value = uri },
        onSend = sendAssistantPrompt,
    )

    // 内容动作包
    val homeContentActions = buildHomeContentActionPack(
        homePrefs = prefs.homePrefs,
        searchHistory = searchUiState.searchHistory,
        visibleModules = workbenchUiState.visibleModules,
        moduleSizes = workbenchUiState.moduleSizes,
        searchQueryProvider = { searchUiState.searchQuery.value },
        draggingModuleProvider = { workbenchUiState.draggingModule.value },
        dragOffsetYProvider = { workbenchUiState.dragOffsetY.value },
        dragSwapThreshold = dragSwapThreshold,
        onSearchQueryChange = { searchUiState.searchQuery.value = it },
        onDraggingModuleChange = { workbenchUiState.draggingModule.value = it },
        onDragOffsetYChange = { workbenchUiState.dragOffsetY.value = it },
        onHomeEditModeToggle = { workbenchUiState.homeEditMode.value = !workbenchUiState.homeEditMode.value },
        onOpenScheduleDay = onOpenScheduleDay,
        onOpenCourseNotes = onOpenCourseNotes,
        onOpenTodoPending = onOpenTodoPending,
        onOpenCampusServices = onOpenCampusServices,
        onOpenMap = onOpenMap,
    )

    return HomeActionDispatcher(
        toggleCollapsedModule = toggleCollapsedModule,
        bindReviewFocusAndOpenPomodoro = bindReviewFocusAndOpenPomodoro,
        bindGoalTodoFocusAndOpenPomodoro = bindGoalTodoFocusAndOpenPomodoro,
        createAssistantConversationAndActivate = createAssistantConversationAndActivate,
        toggleExecutionExpandedAt = toggleExecutionExpandedAt,
        openReviewPlannerSeededFromExecution = openReviewPlannerSeededFromExecution,
        undoExecutionAction = undoExecutionAction,
        replayExecutionAction = replayExecutionAction,
        sendAssistantPrompt = sendAssistantPrompt,
        handleAssistantAction = handleAssistantAction,
        moduleActions = moduleActions,
        contentActions = homeContentActions,
    )
}
