package com.poxiao.app.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility


import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.ui.platform.LocalContext
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.ui.gamification.GamificationStore
import com.poxiao.app.ui.gamification.LevelUpCelebrationOverlay
import com.poxiao.app.ui.gamification.LevelUpResult
import kotlinx.coroutines.launch

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun TodoScreen(
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    active: Boolean,
    initialFilter: TodoFilter = TodoFilter.All,
    onOpenPomodoro: () -> Unit = {},
) {
    var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("todo_board", Context.MODE_PRIVATE) }
    val draftPrefs = remember { context.getSharedPreferences("todo_draft", Context.MODE_PRIVATE) }
    val tasks = remember { mutableStateListOf<TodoTask>() }
    var editorOpen by remember { mutableStateOf(false) }
    var filtersOpen by remember { mutableStateOf(false) }

    LaunchedEffect(active) {
        if (active) {
            tasks.clear()
            tasks.addAll(loadTodoTasks(prefs))
        }
    }

    val focusPrefs = remember { context.getSharedPreferences("focus_bridge", Context.MODE_PRIVATE) }
    val gamificationPrefs = remember { context.getSharedPreferences("gamification", Context.MODE_PRIVATE) }
    val gamificationStore = remember { GamificationStore.getInstance(gamificationPrefs) }
    val gamificationState by gamificationStore.state.collectAsState()
    var levelUpResult by remember { mutableStateOf<LevelUpResult?>(null) }
    val achievementPrefs = remember { context.getSharedPreferences("achievements", Context.MODE_PRIVATE) }
    val achievementStore = remember { com.poxiao.app.ui.gamification.AchievementStore.getInstance(achievementPrefs) }
    var achievementToShow by remember { mutableStateOf<com.poxiao.app.ui.gamification.Achievement?>(null) }

    LaunchedEffect(Unit) {
        val hour = java.time.LocalTime.now().hour
        if (hour in 0..5) achievementStore.unlock("night_owl")?.let { achievementToShow = it }
        if (hour < 6) achievementStore.unlock("early_bird")?.let { achievementToShow = it }
    }

    val editorState = rememberTodoEditorState()
    var searchQuery by remember { mutableStateOf("") }
    val selectedTags = remember { mutableStateListOf<String>() }
    val restoredTodoDraft = remember { loadTodoDraft(draftPrefs) }
    var editingTaskId by remember { mutableStateOf(restoredTodoDraft?.editingTaskId) }
    var todoHint by remember { mutableStateOf("") }
    var viewMode by remember { mutableStateOf(TodoViewMode.Flat) }
    val editingTask = tasks.firstOrNull { it.id == editingTaskId }
    var listFilter by remember { mutableStateOf("全部清单") }
    var focusGoalFilter by remember { mutableStateOf(TodoFocusGoalFilter.All) }
    var draftReady by remember { mutableStateOf(false) }
    var draftRestored by remember { mutableStateOf(false) }
    val snapshot = remember(tasks.toList(), filter, listFilter, searchQuery, selectedTags.toList(), focusGoalFilter) {
        buildTodoScreenSnapshot(
            tasks = tasks,
            filter = filter,
            listFilter = listFilter,
            searchQuery = searchQuery,
            selectedTags = selectedTags,
            focusGoalFilter = focusGoalFilter,
        )
    }
    var archiveExpanded by remember { mutableStateOf(false) }
    TodoDraftRestoreEffect(
        editingTaskId,
        editingTask = editingTask,
        draftPrefs = draftPrefs,
        editorState = editorState,
        draftRestored = draftRestored,
        onTodoHintChange = { todoHint = it },
        onDraftRestoredChange = { draftRestored = it },
        onDraftReadyChange = { draftReady = it },
    )
    TodoDraftPersistenceEffect(
        editingTaskId = editingTaskId,
        editorState = editorState,
        draftReady = draftReady,
        draftPrefs = draftPrefs,
    )
    TodoReminderRefreshEffect(
        context = context,
        tasks = tasks,
    )

    CompositionLocalProvider(LocalStaticGlassMode provides true) {
        Box {
        ScreenColumn {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "待办工作台",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF17233A),
                            ),
                        )
                        Text(
                            "把今天最重要的事做完",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 11.sp,
                                color = Color(0xFF6B7890),
                            ),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { filtersOpen = !filtersOpen },
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFEAF2FF),
                        ) {
                            Text(
                                if (filtersOpen) "收起" else "筛选",
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1F5FE0),
                                ),
                            )
                        }
                        Surface(
                            onClick = { editorOpen = true },
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF3B7DF8),
                        ) {
                            Text(
                                "+ 新建",
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                ),
                            )
                        }
                    }
                }
            }
            item {
                CampusTodoOverviewCard(
                    tasks = tasks,
                    completedCount = snapshot.completedCount,
                    focusCount = snapshot.focusCount,
                    gamificationState = gamificationState,
                )
            }
            item {
                AnimatedVisibility(visible = filtersOpen) {
                    TodoFilterPanel(
                        filter = filter,
                        onFilterChange = { filter = it },
                        viewMode = viewMode,
                        onViewModeChange = { viewMode = it },
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        allTags = snapshot.allTags,
                        selectedTags = selectedTags,
                        listOptions = snapshot.listOptions,
                        listFilter = listFilter,
                        onListFilterChange = { listFilter = it },
                        focusGoalFilter = focusGoalFilter,
                        onFocusGoalFilterChange = { focusGoalFilter = it },
                    )
                }
                TodoListSections(
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    viewMode = viewMode,
                    tasks = tasks,
                    finalVisibleTasks = snapshot.finalVisibleTasks,
                    groupedTasks = snapshot.groupedTasks,
                    archivedTasks = snapshot.archivedTasks,
                    archiveExpanded = archiveExpanded,
                    onToggleArchiveExpanded = { archiveExpanded = !archiveExpanded },
                    onClearCompleted = {
                        todoHint = clearCompletedTodoTasks(tasks, prefs)
                        archiveExpanded = false
                    },
                    onToggleTask = { task ->
                        scope.launch {
                            val levelBefore = gamificationState.level
                            toggleTodoTaskAction(context, tasks, prefs, task, gamificationPrefs)?.let { todoHint = it }
                            val levelAfter = gamificationStore.state.value.level
                            if (levelAfter > levelBefore) {
                                levelUpResult = LevelUpResult(
                                    leveledUp = true,
                                    newLevel = levelAfter,
                                    newLevelName = com.poxiao.app.ui.gamification.GamificationRealms.nameForLevel(levelAfter),
                                    xpGained = 0,
                                )
                            }
                            // Achievement checks
                            val completedCount = tasks.count { it.done }
                            if (completedCount >= 1) achievementStore.unlock("first_task")?.let { achievementToShow = it }
                            if (completedCount >= 10) achievementStore.unlock("ten_tasks")?.let { achievementToShow = it }
                            if (gamificationState.currentStreak >= 7) achievementStore.unlock("streak_7")?.let { achievementToShow = it }
                            val quadrants = tasks.filter { it.done }.map { it.quadrant }.toSet()
                            if (quadrants.size >= 4) achievementStore.unlock("all_quadrants")?.let { achievementToShow = it }
                            if (levelAfter >= 3) achievementStore.unlock("level_5")?.let { achievementToShow = it }
                            if (levelAfter >= 10) achievementStore.unlock("level_10")?.let { achievementToShow = it }
                        }
                    },
                    onPostponeTask = { task ->
                        postponeTodoTaskAction(tasks, prefs, task)?.let { todoHint = it }
                    },
                    onEditTask = { task ->
                        editingTaskId = task.id
                        editorOpen = true
                        todoHint = "正在编辑 ${task.title}"
                    },
                    onBindPomodoroTask = { task ->
                        todoHint = bindTodoTaskToPomodoro(focusPrefs, task)
                        onOpenPomodoro()
                    },
                    onNotifyTask = { task ->
                        todoHint = notifyTodoTask(context, task)
                    },
                    onToggleSubtask = { task, subtaskIndex ->
                        toggleTodoSubtask(tasks, prefs, task, subtaskIndex)
                    },
                    onMoveUpTask = { task ->
                        moveTodoTask(tasks, prefs, task, -1)
                    },
                    onMoveDownTask = { task ->
                        moveTodoTask(tasks, prefs, task, 1)
                    },
                    canMoveUp = { task ->
                        canMoveTodoTask(tasks, task, -1)
                    },
                    canMoveDown = { task ->
                        canMoveTodoTask(tasks, task, 1)
                    },
                )
            }
            if (editorOpen || editingTask != null) {
                item {
                    TodoEditorCard(
                        editingTask = editingTask,
                        title = editorState.title,
                        onTitleChange = { editorState.title = it },
                        note = editorState.note,
                        onNoteChange = { editorState.note = it },
                        duePreset = editorState.duePreset,
                        onDuePresetChange = { editorState.duePreset = it },
                        dueClock = editorState.dueClock,
                        onDueClockChange = { editorState.dueClock = it },
                        listName = editorState.listName,
                        onListNameChange = { editorState.listName = it },
                        reminderPreset = editorState.reminderPreset,
                        onReminderPresetChange = { editorState.reminderPreset = it },
                        repeatText = editorState.repeatText,
                        onRepeatTextChange = { editorState.repeatText = it },
                        quadrant = editorState.quadrant,
                        onQuadrantChange = { editorState.quadrant = it },
                        priority = editorState.priority,
                        onPriorityChange = { editorState.priority = it },
                        focusGoal = editorState.focusGoal,
                        onFocusGoalChange = { editorState.focusGoal = it },
                        tagDraft = editorState.tagDraft,
                        onTagDraftChange = { editorState.tagDraft = it },
                        draftTags = editorState.draftTags,
                        onAddTag = editorState::addTag,
                        onRemoveTag = editorState::removeTag,
                        subtaskDraft = editorState.subtaskDraft,
                        onSubtaskDraftChange = { editorState.subtaskDraft = it },
                        draftSubtasks = editorState.draftSubtasks,
                        onAddSubtask = editorState::addSubtask,
                        onToggleDraftSubtask = editorState::toggleDraftSubtask,
                        onRemoveDraftSubtask = editorState::removeDraftSubtask,
                        onSubmit = {
                            if (editorState.title.isNotBlank()) {
                                todoHint = submitTodoEditor(
                                    tasks = tasks,
                                    prefs = prefs,
                                    draftPrefs = draftPrefs,
                                    editorState = editorState,
                                    editingTask = editingTask,
                                )
                                editingTaskId = null
                                draftRestored = false
                                editorOpen = false
                                editorState.reset()
                            } else {
                                todoHint = "请先填写任务标题"
                            }
                        },
                        onDelete = {
                            if (editingTask != null) {
                                todoHint = deleteTodoTask(
                                    tasks = tasks,
                                    prefs = prefs,
                                    draftPrefs = draftPrefs,
                                    task = editingTask,
                                )
                                editingTaskId = null
                                draftRestored = false
                                editorOpen = false
                                editorState.reset()
                            }
                        },
                        todoHint = todoHint,
                    )
                }
            } else {
                item {
                    Surface(
                        onClick = { editorOpen = true },
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFFF7FAFF),
                    ) {
                        Text(
                            "+ 新建任务",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 15.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF3B7DF8),
                            ),
                        )
                    }
                }
            }
        }
        levelUpResult?.let { result ->
            LevelUpCelebrationOverlay(result = result) { levelUpResult = null }
        }
        achievementToShow?.let { ach ->
            com.poxiao.app.ui.gamification.AchievementUnlockOverlay(achievement = ach) { achievementToShow = null }
        }
        }
    }
}
