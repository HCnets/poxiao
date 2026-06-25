
package com.poxiao.app.ui

import android.Manifest
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.poxiao.app.campus.CampusMapScreen
import com.poxiao.app.campus.CampusServicesScreen
import com.poxiao.app.campus.HitaAcademicGateway
import com.poxiao.app.calculator.ScientificCalculatorScreen
import com.poxiao.app.data.ChatMessage
import com.poxiao.app.data.FeedCard
import com.poxiao.app.data.AssistantContextSummary
import com.poxiao.app.data.AssistantConversation
import com.poxiao.app.data.AssistantMockExecution
import com.poxiao.app.data.AssistantPermissionState
import com.poxiao.app.data.AssistantPermissionStore
import com.poxiao.app.data.AssistantSessionStore
import com.poxiao.app.data.AssistantToolCall
import com.poxiao.app.data.AssistantToolKit
import com.poxiao.app.data.AppSummaryProvider
import com.poxiao.app.data.AssistantToolDefinition
import com.poxiao.app.data.AssistantGatewayFactory
import com.poxiao.app.insights.LearningDashboardScreen
import com.poxiao.app.notes.CourseNoteSeed
import com.poxiao.app.notes.CourseNoteStore
import com.poxiao.app.notes.CourseNotesScreen
import com.poxiao.app.pomodoro.NoisePlayer
import com.poxiao.app.notifications.LocalReminderReceiver
import com.poxiao.app.reports.ExportCenterScreen
import com.poxiao.app.review.*
import com.poxiao.app.settings.NotificationPreferencesScreen
import com.poxiao.app.schedule.AcademicRepository
import com.poxiao.app.schedule.AcademicUiState
import com.poxiao.app.schedule.HitaCourseBlock
import com.poxiao.app.schedule.HitaTerm
import com.poxiao.app.schedule.HitaTimeSlot
import com.poxiao.app.schedule.HitaWeek
import com.poxiao.app.schedule.HitaWeekDay
import com.poxiao.app.schedule.HitaWeekSchedule
import com.poxiao.app.settings.loadNotificationPreferenceState
import com.poxiao.app.todo.TodoPriority
import com.poxiao.app.todo.TodoQuadrant
import com.poxiao.app.todo.TodoTask

import com.poxiao.app.security.SecurePrefs
import com.poxiao.app.ui.theme.BambooGlass
import com.poxiao.app.ui.theme.BambooStroke
import com.poxiao.app.ui.theme.CloudWhite
import com.poxiao.app.ui.theme.PoxiaoTheme
import com.poxiao.app.ui.theme.PoxiaoThemePreset
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.ui.EditionCapabilities
import com.poxiao.app.ui.LocalEditionCapabilities
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Instant
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun HomeScreen(
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    active: Boolean,
    repository: AcademicRepository,
    poxiaoAppUiState: PoxiaoAppUiState,
    initialAssistantHistoryFocusAt: Long?,
    onAssistantHistoryFocusConsumed: () -> Unit,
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
    onOpenVocab: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val capabilities = LocalEditionCapabilities.current
    val homeDependencies = rememberHomeDependencies(context, repository)
    val gateway = homeDependencies.gateway
    val mapPrefs = homeDependencies.prefs.mapPrefs
    val homePrefs = homeDependencies.prefs.homePrefs
    val todoPrefs = homeDependencies.prefs.todoPrefs
    val focusPrefs = homeDependencies.prefs.focusPrefs
    val focusRecordPrefs = homeDependencies.prefs.focusRecordPrefs
    val schedulePrefs = homeDependencies.prefs.schedulePrefs
    val scheduleAuthPrefs = homeDependencies.prefs.scheduleAuthPrefs
    val authPrefs = homeDependencies.prefs.authPrefs
    val campusPrefs = homeDependencies.prefs.campusPrefs
    val assistantBridgePrefs = homeDependencies.prefs.assistantBridgePrefs
    val foodPrefs = remember { com.poxiao.app.data.PreferencesManager.foodStore }
    val foodStore = remember { com.poxiao.app.ui.food.FoodStore(foodPrefs) }
    var showOrderFoodDialog by remember { mutableStateOf(false) }
    val achievementPrefs = remember { com.poxiao.app.data.PreferencesManager.achievements }
    val achievementStore = remember { com.poxiao.app.ui.gamification.AchievementStore.getInstance(achievementPrefs) }
    var achievementToShow by remember { mutableStateOf<com.poxiao.app.ui.gamification.Achievement?>(null) }
    val gamificationPrefs = remember { com.poxiao.app.data.PreferencesManager.gamificationState }
    val gamificationStore = remember { com.poxiao.app.ui.gamification.GamificationStore.getInstance(gamificationPrefs) }
    val rescuePrefs = remember { com.poxiao.app.data.PreferencesManager.rescueGuide }
    val rescueStore = remember { com.poxiao.app.ui.rescue.RescueGuideStore.getInstance(rescuePrefs) }
    val vocabPrefs = remember { com.poxiao.app.data.PreferencesManager.vocabStore }
    val vocabStore = remember { com.poxiao.app.ui.vocab.VocabStore.getInstance(vocabPrefs) }
    val homeContextEngine = remember { com.poxiao.app.data.HomeContextEngine(context) }
    val sceneEngine = remember(scope) {
        com.poxiao.app.data.SceneScriptEngine(scope) { prompt, sceneLabel, ruleId ->
            try {
                val response = gateway.sendText(prompt, emptyList())
                if (response.content.isNotBlank()) {
                    com.poxiao.app.data.AppEventBus.tryEmit(
                        com.poxiao.app.data.AppEvent.SceneTriggered(sceneLabel, ruleId),
                    )
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            }
        }
    }
    LaunchedEffect(Unit) { sceneEngine.start() }
    val assistantStore = homeDependencies.stores.assistantStore
    val permissionStore = homeDependencies.stores.permissionStore
    val toolKit = homeDependencies.stores.toolKit
    val summaryProvider = homeDependencies.stores.summaryProvider
    val noteStore = homeDependencies.stores.noteStore
    val reviewStore = homeDependencies.stores.reviewStore
    val assistantSessionBootstrap = remember(assistantStore) {
        bootstrapHomeAssistantSession(assistantStore)
    }
    val assistantUiState = rememberHomeAssistantUiState(
        assistantSessionBootstrap = assistantSessionBootstrap,
        initialPermissionState = permissionStore.load(),
        initialReviewExecutionSummary = loadReviewBridgeExecutionSummary(assistantBridgePrefs),
        initialReviewExecutionHistory = loadReviewBridgeExecutionHistory(assistantBridgePrefs),
    )
    val conversations = assistantUiState.conversations
    var activeConversationId by assistantUiState.activeConversationId
    var prompt by assistantUiState.prompt
    var imageUri by assistantUiState.imageUri
    var assistantBusy by assistantUiState.assistantBusy
    var assistantPermissionState by assistantUiState.assistantPermissionState
    val searchUiState = rememberHomeSearchUiState(
        initialGradeCards = loadHomeGradeCache(campusPrefs),
        initialSearchHistory = loadStringList(homePrefs, "search_history"),
        initialQuickKeywords = loadHomeQuickKeywords(homePrefs),
    )
    var searchQuery by searchUiState.searchQuery
    var gradeSearchLoading by searchUiState.gradeSearchLoading
    var gradeSearchStatus by searchUiState.gradeSearchStatus
    var gradeSearchCards by searchUiState.gradeSearchCards
    val cachedGradeCards = remember(searchQuery, gradeSearchCards.size) { loadHomeGradeCache(campusPrefs) }
    val searchHistory = searchUiState.searchHistory
    val homeWorkbenchBootstrap = remember(homePrefs) {
        bootstrapHomeWorkbench(homePrefs)
    }
    val workbenchUiState = rememberHomeWorkbenchUiState(homeWorkbenchBootstrap)
    val quickKeywords = searchUiState.quickKeywords
    val visibleModules = workbenchUiState.visibleModules
    val collapsedModules = workbenchUiState.collapsedModules
    val moduleSizes = workbenchUiState.moduleSizes
    val favoritePoints = remember(mapPrefs) { loadHomeFavoritePoints(mapPrefs) }
    val recentPoints = remember(mapPrefs) { loadHomeRecentPoints(mapPrefs) }
    val cachedSchedule = remember(authPrefs, schedulePrefs, capabilities.canShowSchedule) {
        if (capabilities.canShowSchedule) {
            loadPrimaryScheduleState(authPrefs, schedulePrefs)
        } else {
            null
        }
    }
    val scheduleEvents = remember(capabilities.canShowSchedule) {
        if (capabilities.canShowSchedule) {
            loadPrimaryScheduleEvents(authPrefs, schedulePrefs)
        } else {
            emptyList()
        }
    }
    var eventRefreshTrigger by remember { mutableIntStateOf(0) }
    val todoTasks = remember(eventRefreshTrigger) { loadTodoTasks(todoPrefs) }
    val courseNotes = remember { noteStore.loadNotes() }
    val reviewItems = remember { reviewStore.loadItems() }
    val focusRecords = remember(eventRefreshTrigger) { loadFocusRecords(focusRecordPrefs) }
    val completedExamWeekIds = remember { loadStringList(scheduleAuthPrefs, "completed_ids") }
    val dashboardSnapshot = remember(
        cachedSchedule,
        scheduleEvents,
        todoTasks,
        reviewItems,
        focusRecords,
        completedExamWeekIds,
        eventRefreshTrigger,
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
    val pendingTodoCount = dashboardSnapshot.pendingTodoCount
    val todayClassCount = dashboardSnapshot.todayClassCount
    val focusedMinutes = dashboardSnapshot.focusedMinutes
    val nextCourse = dashboardSnapshot.nextCourse
    val priorityTodo = dashboardSnapshot.priorityTodo
    val pendingGoalTodo = dashboardSnapshot.pendingGoalTodo
    val pendingReviewItems = dashboardSnapshot.pendingReviewItems
    val urgentReviewItem = dashboardSnapshot.urgentReviewItem
    val boundTask = remember { SecurePrefs.getString(focusPrefs, "bound_task_title_secure", "bound_task_title") }
    val homeExamItems = dashboardSnapshot.homeExamItems
    val pendingExamItems = dashboardSnapshot.pendingExamItems
    val urgentExamItem = dashboardSnapshot.urgentExamItem
    val topFocusTask = dashboardSnapshot.topFocusTask
    val contextGreeting = remember(todayClassCount, pendingTodoCount, focusedMinutes, eventRefreshTrigger) {
        homeContextEngine.buildGreeting()
    }
    var draggingModule by workbenchUiState.draggingModule
    var dragOffsetY by workbenchUiState.dragOffsetY
    var homeEditMode by workbenchUiState.homeEditMode
    val dragSwapThreshold = with(LocalDensity.current) { 46.dp.toPx() }
    val assistantSummaries = remember(
        todayClassCount,
        pendingTodoCount,
        focusedMinutes,
        boundTask,
        gradeSearchCards.size,
        capabilities,
    ) { summaryProvider.loadSummaries(capabilities) }
    var reviewExecutionSummary by assistantUiState.reviewExecutionSummary
    var reviewExecutionHistory by assistantUiState.reviewExecutionHistory
    var expandedReviewExecutionAt by assistantUiState.expandedReviewExecutionAt

    HomeAssistantGreetingEffect(
        conversations = conversations,
        activeConversationId = activeConversationId,
        assistantSummaries = assistantSummaries,
        onConversationUpdate = { updatedConversation ->
            val index = conversations.indexOfFirst { it.id == updatedConversation.id }
            if (index != -1) {
                conversations[index] = updatedConversation
                assistantStore.saveConversations(conversations, activeConversationId)
            }
        }
    )

    HomeAssistantHistoryFocusEffect(
        initialAssistantHistoryFocusAt = initialAssistantHistoryFocusAt,
        onExpandedReviewExecutionAtChange = { expandedReviewExecutionAt = it },
        onAssistantHistoryFocusConsumed = onAssistantHistoryFocusConsumed,
    )
    LaunchedEffect(Unit) {
        com.poxiao.app.data.AppEventBus.events.collect { event ->
            when (event) {
                is com.poxiao.app.data.AppEvent.TodoCreated,
                is com.poxiao.app.data.AppEvent.FocusStarted,
                is com.poxiao.app.data.AppEvent.DocumentGenerated,
                is com.poxiao.app.data.AppEvent.MemorySaved,
                is com.poxiao.app.data.AppEvent.SceneTriggered -> eventRefreshTrigger++
                else -> Unit
            }
        }
    }
    val assistantTools = remember(assistantPermissionState, capabilities) {
        toolKit.availableTools(assistantPermissionState, capabilities)
    }
    val todayLabel = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("M月d日")) }
    val buildingCandidates = remember(mapPrefs) { loadHomeBuildingCandidates(mapPrefs) }
    val todayTimeline = remember(nextCourse, priorityTodo, pendingGoalTodo, boundTask, urgentExamItem, urgentReviewItem, topFocusTask) {
        buildHomeTodayTimeline(
            nextCourse = nextCourse,
            urgentExamItem = urgentExamItem,
            urgentReviewItem = urgentReviewItem,
            priorityTodo = priorityTodo,
            pendingGoalTodo = pendingGoalTodo,
            boundTask = boundTask,
            topFocusTask = topFocusTask,
        )
    }
    val heroState = remember(urgentReviewItem, priorityTodo, nextCourse, pendingGoalTodo, focusedMinutes, pendingTodoCount) {
        buildHomeHeroState(
            urgentReviewItem = urgentReviewItem,
            priorityTodo = priorityTodo,
            nextCourse = nextCourse,
            pendingGoalTodo = pendingGoalTodo,
            focusedMinutes = focusedMinutes,
            pendingTodoCount = pendingTodoCount,
        )
    }
    val welcomeSummary = remember(nextCourse, priorityTodo, urgentReviewItem, boundTask, topFocusTask) {
        buildHomeWelcomeSummary(
            nextCourse = nextCourse,
            priorityTodo = priorityTodo,
            urgentReviewItem = urgentReviewItem,
            boundTask = boundTask,
            topFocusTask = topFocusTask,
        )
    }
    val localSearchResults = remember(searchQuery, cachedSchedule, todoTasks, buildingCandidates, courseNotes) {
        buildHomeLocalSearchResults(
            searchQuery = searchQuery,
            cachedSchedule = cachedSchedule,
            todoTasks = todoTasks,
            buildingCandidates = buildingCandidates,
            courseNotes = courseNotes,
        )
    }
    val gradeSearchResults = remember(searchQuery, gradeSearchCards, cachedGradeCards) {
        buildHomeGradeSearchResults(
            searchQuery = searchQuery,
            liveCards = gradeSearchCards,
            cachedCards = cachedGradeCards,
        )
    }
    if (capabilities.canShowAcademic) {
        HomeGradeSearchEffect(
            searchQuery = searchQuery,
            authPrefs = authPrefs,
            campusPrefs = campusPrefs,
            onLoadingChange = { gradeSearchLoading = it },
            onStatusChange = { gradeSearchStatus = it },
            onCardsChange = { gradeSearchCards = it },
        )
    }
    val activeConversation = conversations.firstOrNull { it.id == activeConversationId } ?: conversations.first()
    HomeAssistantDraftEffect(
        activeConversationId = activeConversationId,
        activeConversation = activeConversation,
        onPromptChange = { prompt = it },
    )
    HomeAssistantPersistenceEffect(
        activeConversationId = activeConversationId,
        prompt = prompt,
        conversations = conversations,
        assistantStore = assistantStore,
    )
    val toggleCollapsedModule: (HomeModule) -> Unit = { module ->
        val updatedCollapsedModules = toggleHomeCollapsedModule(collapsedModules, module)
        collapsedModules.clear()
        collapsedModules.addAll(updatedCollapsedModules)
        saveCollapsedHomeModules(homePrefs, collapsedModules)
    }
    val bindReviewFocusAndOpenPomodoro: (ReviewItem) -> Unit = { review ->
        bindHomeReviewFocus(focusPrefs, review)
        onOpenPomodoro()
    }
    val bindGoalTodoFocusAndOpenPomodoro: (TodoTask) -> Unit = { task ->
        bindHomeGoalTodoFocus(focusPrefs, task)
        onOpenPomodoro()
    }
    val createAssistantConversationAndActivate: () -> Unit = {
        applyHomeAssistantConversationCreation(
            assistantStore = assistantStore,
            assistantUiState = assistantUiState,
        )
    }
    val toggleExecutionExpandedAt: (Long) -> Unit = { executedAt ->
        expandedReviewExecutionAt = toggleExpandedReviewExecution(
            currentExpandedAt = expandedReviewExecutionAt,
            executedAt = executedAt,
        )
    }
    val openReviewPlannerSeededFromExecution: (ReviewBridgeExecutionSummary) -> Unit = { execution ->
        onOpenReviewPlannerSeeded(buildReviewPlannerSeed(execution))
    }
    val undoExecutionAction: (ReviewBridgeExecutionSummary) -> Unit = { execution ->
        applyHomeReviewUndoAction(
            context = context,
            assistantBridgePrefs = assistantBridgePrefs,
            assistantUiState = assistantUiState,
            execution = execution,
        )
    }
    val replayExecutionAction: (ReviewBridgeExecutionSummary) -> Unit = { execution ->
        applyHomeReviewReplayAction(
            context = context,
            assistantBridgePrefs = assistantBridgePrefs,
            assistantUiState = assistantUiState,
            execution = execution,
        )
    }
    val sendAssistantPrompt: () -> Unit = {
        applyHomeAssistantSend(
            scope = scope,
            gateway = gateway,
            context = context,
            toolKit = toolKit,
            assistantBridgePrefs = assistantBridgePrefs,
            assistantUiState = assistantUiState,
            assistantSummaries = assistantSummaries,
            assistantTools = assistantTools,
            capabilities = capabilities,
            isToxicInterviewMode = poxiaoAppUiState.isToxicInterviewMode,
        )
    }
    val handleAssistantAction: (com.poxiao.app.ui.components.charts.ParsedAction) -> Unit = { action ->
        when (action.type) {
            "map_navigation" -> {
                val buildingId = action.payload.optString("buildingId", "")
                if (buildingId.isNotBlank()) {
                    // 跳转到地图并携带 buildingId
                    onOpenMap()
                }
            }
            "create_todo" -> {
                val title = action.payload.optString("title", "未命名任务")
                val priority = action.payload.optString("priority", "Medium")
                val newTasks = loadTodoTasks(todoPrefs).toMutableList()
                newTasks.add(0, TodoTask(
                    id = "todo-${System.currentTimeMillis()}",
                    title = title,
                    note = "由智能体助手添加",
                    priority = when(priority) {
                        "High" -> TodoPriority.High
                        "Medium" -> TodoPriority.Medium
                        else -> TodoPriority.Low
                    },
                    quadrant = TodoQuadrant.ImportantNotUrgent,
                    dueText = "尽快完成",
                    listName = "收集箱"
                ))
                saveTodoTasks(todoPrefs, newTasks)
                com.poxiao.app.data.AppEventBus.tryEmit(
                    com.poxiao.app.data.AppEvent.TodoCreated(title, priority),
                )
                val activity = context as? android.app.Activity
                activity?.runOnUiThread {
                    android.widget.Toast.makeText(context, "已添加待办：$title", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            "start_focus" -> {
                val title = action.payload.optString("task", action.payload.optString("title", "专注任务"))
                if (title.isNotBlank()) {
                    com.poxiao.app.security.SecurePrefs.putString(focusPrefs, "bound_task_title_secure", title)
                }
                val duration = action.payload.optInt("duration", 25)
                com.poxiao.app.data.AppEventBus.tryEmit(
                    com.poxiao.app.data.AppEvent.FocusStarted(duration, title),
                )
                onOpenPomodoro()
            }
            "generate_document" -> {
                val docTitle = action.payload.optString("title", "未命名文档")
                val docType = action.payload.optString("type", "Word/PPT")
                val docContent = action.payload.optString("content", "暂无内容，请在提示词中附带详细内容")

                val activity = context as? android.app.Activity
                activity?.runOnUiThread {
                    android.widget.Toast.makeText(context, "正在生成 $docType: $docTitle", android.widget.Toast.LENGTH_SHORT).show()

                    try {
                        val exportDir = java.io.File(context.cacheDir, "exports")
                        val isPptx = docType.contains("PPT", ignoreCase = true) || docType.contains("ppt", ignoreCase = true)
                        val outputFile = if (isPptx) {
                            com.poxiao.app.ui.document.NativeDocumentGenerator.generatePptx(docTitle, docContent, exportDir)
                        } else {
                            com.poxiao.app.ui.document.NativeDocumentGenerator.generateDocx(docTitle, docContent, exportDir)
                        }

                        val uri = androidx.core.content.FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            outputFile
                        )

                        val mimeType = if (isPptx) {
                            "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                        } else {
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        }

                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, mimeType)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }

                        com.poxiao.app.data.AppEventBus.tryEmit(
                            com.poxiao.app.data.AppEvent.DocumentGenerated(docTitle, docType, outputFile.absolutePath),
                        )
                        context.startActivity(Intent.createChooser(viewIntent, "打开文档"))
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(context, "生成失败: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
            "remember" -> {
                val fact = action.payload.optString("fact", "")
                if (fact.isNotBlank()) {
                    assistantStore.addCoreMemory(fact)
                    com.poxiao.app.data.AppEventBus.tryEmit(
                        com.poxiao.app.data.AppEvent.MemorySaved(fact),
                    )
                    val activity = context as? android.app.Activity
                    activity?.runOnUiThread {
                        android.widget.Toast.makeText(context, "已为你记住：$fact", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
            "forget" -> {
                val fact = action.payload.optString("fact", "")
                if (fact.isNotBlank()) {
                    assistantStore.removeCoreMemory(fact)
                    val activity = context as? android.app.Activity
                    activity?.runOnUiThread {
                        android.widget.Toast.makeText(context, "已遗忘：$fact", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
            "order_food" -> {
                showOrderFoodDialog = true
            }
        }
    }
    val moduleActions = HomeModuleActionPack(
        onToggleModuleCollapsed = toggleCollapsedModule,
        onBindReviewFocus = bindReviewFocusAndOpenPomodoro,
        onBindGoalTodoFocus = bindGoalTodoFocusAndOpenPomodoro,
        onSelectConversation = { activeConversationId = it },
        onCreateConversation = createAssistantConversationAndActivate,
        onPromptTool = { tool -> prompt = "${tool.title}：${tool.description}" },
        onInjectSummary = { summary -> applyHomeAssistantSummaryInjection(assistantUiState, summary) },
        onToggleExecutionExpanded = toggleExecutionExpandedAt,
        onOpenReviewPlannerSeeded = openReviewPlannerSeededFromExecution,
        onUndoExecution = { reviewExecutionSummary?.let { undoExecutionAction(it) } },
        onReplayExecution = replayExecutionAction,
        onPromptChange = { prompt = it },
        onImageUriChange = { uri -> imageUri = uri },
        onSend = sendAssistantPrompt,
    )
    val homeContentActions = buildHomeContentActionPack(
        homePrefs = homePrefs,
        searchHistory = searchHistory,
        visibleModules = visibleModules,
        moduleSizes = moduleSizes,
        searchQueryProvider = { searchQuery },
        draggingModuleProvider = { draggingModule },
        dragOffsetYProvider = { dragOffsetY },
        dragSwapThreshold = dragSwapThreshold,
        onSearchQueryChange = { searchQuery = it },
        onDraggingModuleChange = { draggingModule = it },
        onDragOffsetYChange = { dragOffsetY = it },
        onHomeEditModeToggle = { homeEditMode = !homeEditMode },
        onOpenScheduleDay = onOpenScheduleDay,
        onOpenCourseNotes = onOpenCourseNotes,
        onOpenTodoPending = onOpenTodoPending,
        onOpenCampusServices = onOpenCampusServices,
        onOpenMap = onOpenMap,
    )
    val moduleRows = buildHomeModuleRows(visibleModules, moduleSizes)
    val renderHomeModule: @Composable (HomeModule, Modifier, Boolean) -> Unit = { module, modifier, paired ->
        // 过滤不支持的模块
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
                moduleSizes = moduleSizes,
                collapsedModules = collapsedModules,
                todayClassCount = todayClassCount,
                pendingExamItems = pendingExamItems,
                pendingTodoCount = pendingTodoCount,
                focusedMinutes = focusedMinutes,
                todayTimeline = todayTimeline,
                topFocusTask = topFocusTask,
                pendingReviewItems = pendingReviewItems,
                urgentReviewItem = urgentReviewItem,
                pendingGoalTodo = pendingGoalTodo,
                favoritePoints = favoritePoints,
                recentPoints = recentPoints,
                conversations = conversations,
                activeConversationId = activeConversationId,
                activeConversation = activeConversation,
                assistantTools = assistantTools,
                assistantSummaries = assistantSummaries,
                reviewExecutionSummary = reviewExecutionSummary,
                reviewExecutionHistory = reviewExecutionHistory,
                expandedReviewExecutionAt = expandedReviewExecutionAt,
                prompt = prompt,
                imageUri = imageUri,
                assistantBusy = assistantBusy,
                onToggleModuleCollapsed = moduleActions.onToggleModuleCollapsed,
                onOpenMap = onOpenMap,
                onOpenScheduleDay = onOpenScheduleDay,
                onOpenScheduleExamWeek = onOpenScheduleExamWeek,
                onOpenTodoPending = onOpenTodoPending,
                onOpenPomodoro = onOpenPomodoro,
                onOpenReviewPlanner = onOpenReviewPlanner,
                onOpenReviewPlannerSeeded = moduleActions.onOpenReviewPlannerSeeded,
                onOpenAssistantPermissions = onOpenAssistantPermissions,
                onBindReviewFocus = moduleActions.onBindReviewFocus,
                onBindGoalTodoFocus = moduleActions.onBindGoalTodoFocus,
                onSelectConversation = moduleActions.onSelectConversation,
                onCreateConversation = moduleActions.onCreateConversation,
                onPromptTool = moduleActions.onPromptTool,
                onInjectSummary = moduleActions.onInjectSummary,
                onToggleExecutionExpanded = moduleActions.onToggleExecutionExpanded,
                onUndoExecution = moduleActions.onUndoExecution,
                onReplayExecution = moduleActions.onReplayExecution,
                onPromptChange = moduleActions.onPromptChange,
                onImageUriChange = moduleActions.onImageUriChange,
                onSend = moduleActions.onSend,
                onActionClick = handleAssistantAction,
                isToxicInterviewMode = poxiaoAppUiState.isToxicInterviewMode,
                foodStore = foodStore,
                onOrderFood = { showOrderFoodDialog = true },
                onFoodRecommend = { count ->
                    if (count >= 5) {
                        achievementStore.unlock("food_adventurer")?.let { achievementToShow = it }
                    }
                },
                rescueStore = rescueStore,
                onRescueGeneratePlan = { course ->
                    // 注入课程上下文到 AI 对话，触发 48h 复习计划生成
                    prompt = "请为「${course.name}」生成一份 48 小时极限复习计划。核心考点：${course.keyTopics.joinToString("、")}。考试形式：${course.examFormat}。"
                    // 切换到智能体助手 Tab
                },
                onRescueStartFocus = { course ->
                    // 绑定任务到番茄钟
                    com.poxiao.app.security.SecurePrefs.putString(focusPrefs, "bound_task_title_secure", "急救复习：${course.name}")
                    onOpenPomodoro()
                },
                vocabStore = vocabStore,
                onOpenVocab = onOpenVocab,
                onVocabWordReviewed = { gamificationStore.addXp(2) }
            )
        }
    }

    HomeScreenContent(
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        todayLabel = todayLabel,
        contextGreeting = contextGreeting,
        homeEditMode = homeEditMode,
        welcomeSummary = welcomeSummary,
        heroState = heroState,
        todayClassCount = todayClassCount,
        pendingTodoCount = pendingTodoCount,
        focusedMinutes = focusedMinutes,
        pendingReviewCount = pendingReviewItems.size,
        todayTimeline = todayTimeline,
        searchQuery = searchQuery,
        searchHistory = searchHistory,
        quickKeywords = quickKeywords,
        localSearchResults = localSearchResults,
        gradeSearchResults = gradeSearchResults,
        gradeSearchLoading = gradeSearchLoading,
        gradeSearchStatus = gradeSearchStatus,
        visibleModules = visibleModules,
        moduleSizes = moduleSizes,
        draggingModule = draggingModule,
        dragOffsetY = dragOffsetY,
        dragSwapThreshold = dragSwapThreshold,
        moduleRows = moduleRows,
        renderHomeModule = renderHomeModule,
        onToggleEditMode = homeContentActions.onToggleEditMode,
        onOpenScheduleDay = onOpenScheduleDay,
        onOpenTodoPending = onOpenTodoPending,
        onOpenReviewPlanner = onOpenReviewPlanner,
        onOpenPomodoro = onOpenPomodoro,
        onOpenScheduleExamWeek = onOpenScheduleExamWeek,
        onSearchQueryChange = homeContentActions.onSearchQueryChange,
        onSelectHistory = homeContentActions.onSelectHistory,
        onClearHistory = homeContentActions.onClearHistory,
        onSelectKeyword = homeContentActions.onSelectKeyword,
        onSearchResultClick = homeContentActions.onSearchResultClick,
        onToggleModuleVisibility = homeContentActions.onToggleModuleVisibility,
        onDragStart = homeContentActions.onDragStart,
        onDragCancel = homeContentActions.onDragCancel,
        onDragEnd = homeContentActions.onDragEnd,
        onDragMove = homeContentActions.onDragMove,
        onSelectModuleSize = homeContentActions.onSelectModuleSize,
        capabilities = capabilities,
        isToxicInterviewMode = poxiaoAppUiState.isToxicInterviewMode
    )

    if (showOrderFoodDialog) {
        com.poxiao.app.ui.food.OrderFoodDialog(onDismiss = { showOrderFoodDialog = false })
    }
    achievementToShow?.let { ach ->
        com.poxiao.app.ui.gamification.AchievementUnlockOverlay(achievement = ach) { achievementToShow = null }
    }
}







