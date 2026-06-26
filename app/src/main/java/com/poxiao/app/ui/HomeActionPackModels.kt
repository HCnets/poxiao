package com.poxiao.app.ui

import com.poxiao.app.data.AssistantContextSummary
import com.poxiao.app.data.AssistantToolDefinition
import com.poxiao.app.review.ReviewItem
import com.poxiao.app.todo.TodoTask

internal data class HomeContentActionPack(
    val onToggleEditMode: () -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onSelectHistory: (String) -> Unit,
    val onClearHistory: () -> Unit,
    val onSelectKeyword: (String) -> Unit,
    val onSearchResultClick: (HomeSearchResult) -> Unit,
    val onToggleModuleVisibility: (HomeModule) -> Unit,
    val onDragStart: (HomeModule) -> Unit,
    val onDragCancel: () -> Unit,
    val onDragEnd: () -> Unit,
    val onDragMove: (HomeModule, Float) -> Unit,
    val onSelectModuleSize: (HomeModule, HomeModuleSize) -> Unit,
)

internal data class HomeModuleActionPack(
    val onToggleModuleCollapsed: (HomeModule) -> Unit,
    val onBindReviewFocus: (ReviewItem) -> Unit,
    val onBindGoalTodoFocus: (TodoTask) -> Unit,
    val onSelectConversation: (String) -> Unit,
    val onCreateConversation: () -> Unit,
    val onPromptTool: (AssistantToolDefinition) -> Unit,
    val onInjectSummary: (AssistantContextSummary) -> Unit,
    val onToggleExecutionExpanded: (Long) -> Unit,
    val onOpenReviewPlannerSeeded: (ReviewBridgeExecutionSummary) -> Unit,
    val onUndoExecution: (ReviewBridgeExecutionSummary) -> Unit,
    val onReplayExecution: (ReviewBridgeExecutionSummary) -> Unit,
    val onPromptChange: (String) -> Unit,
    val onImageUriChange: (android.net.Uri?) -> Unit,
    val onSend: () -> Unit,
)

/**
 * 首页动作分发器：聚合所有动作 lambda 和动作包。
 *
 * 设计意图：
 * - 将 HomeScreen 中分散的动作定义集中管理
 * - HomeScreen 只需引用 actionDispatcher.xxx，不再内联业务逻辑
 * - 不改变任何动作语义和触发条件
 */
internal data class HomeActionDispatcher(
    val toggleCollapsedModule: (HomeModule) -> Unit,
    val bindReviewFocusAndOpenPomodoro: (ReviewItem) -> Unit,
    val bindGoalTodoFocusAndOpenPomodoro: (TodoTask) -> Unit,
    val createAssistantConversationAndActivate: () -> Unit,
    val toggleExecutionExpandedAt: (Long) -> Unit,
    val openReviewPlannerSeededFromExecution: (ReviewBridgeExecutionSummary) -> Unit,
    val undoExecutionAction: (ReviewBridgeExecutionSummary) -> Unit,
    val replayExecutionAction: (ReviewBridgeExecutionSummary) -> Unit,
    val sendAssistantPrompt: () -> Unit,
    val handleAssistantAction: (com.poxiao.app.ui.components.charts.ParsedAction) -> Unit,
    val moduleActions: HomeModuleActionPack,
    val contentActions: HomeContentActionPack,
)
