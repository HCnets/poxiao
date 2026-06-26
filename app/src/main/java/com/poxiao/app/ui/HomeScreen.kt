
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

/**
 * 首页薄壳协调器：只负责组装状态、分发动作、渲染内容。
 *
 * v1.18.3 重构：将状态装配、动作分发、事件监听分别下沉到：
 * - [rememberHomeScreenState] 状态装配
 * - [rememberHomeActionDispatcher] 动作分发
 * - [HomeEventRefreshEffect] 事件监听
 *
 * UI 外观、导航行为、模块顺序与交互语义均不变。
 */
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
    onOpenWorkflowCenter: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val capabilities = LocalEditionCapabilities.current

    // ── 状态装配（下沉到 rememberHomeScreenState）──
    val state = rememberHomeScreenState(
        context = context,
        repository = repository,
        capabilities = capabilities,
        initialAssistantHistoryFocusAt = initialAssistantHistoryFocusAt,
    )

    // ── 场景引擎（外提到 HomeSceneEngineEffect）──
    val sceneEngine = rememberHomeSceneEngine(scope = scope, gateway = state.gateway)
    HomeSceneEngineStartEffect(sceneEngine = sceneEngine)

    // ── 对话框/覆盖层状态（收口到 HomeDialogState）──
    val dialogState = rememberHomeDialogState()

    // ── 动作分发器（下沉到 rememberHomeActionDispatcher）──
    val dragSwapThreshold = with(LocalDensity.current) { 46.dp.toPx() }
    val actionDispatcher = rememberHomeActionDispatcher(
        context = context,
        scope = scope,
        state = state,
        dialogState = dialogState,
        poxiaoAppUiState = poxiaoAppUiState,
        dragSwapThreshold = dragSwapThreshold,
        onOpenMap = onOpenMap,
        onOpenScheduleDay = onOpenScheduleDay,
        onOpenScheduleExamWeek = onOpenScheduleExamWeek,
        onOpenCampusServices = onOpenCampusServices,
        onOpenTodoPending = onOpenTodoPending,
        onOpenPomodoro = onOpenPomodoro,
        onOpenReviewPlanner = onOpenReviewPlanner,
        onOpenReviewPlannerSeeded = onOpenReviewPlannerSeeded,
        onOpenAssistantPermissions = onOpenAssistantPermissions,
        onOpenCourseNotes = onOpenCourseNotes,
        onOpenVocab = onOpenVocab,
    )

    // ── 事件监听（下沉到 HomeEventRefreshEffect）──
    HomeEventRefreshEffect(
        todoRefreshTrigger = state.todoRefreshTrigger,
        focusRefreshTrigger = state.focusRefreshTrigger,
    )

    // ── 副作用 Effects（收拢到 HomeAssistantEffectsGroup）──
    HomeAssistantEffectsGroup(
        state = state,
        capabilities = capabilities,
        initialAssistantHistoryFocusAt = initialAssistantHistoryFocusAt,
        onAssistantHistoryFocusConsumed = onAssistantHistoryFocusConsumed,
    )

    // ── 模块渲染器（外提到 rememberHomeModuleRenderer）──
    val moduleRows = buildHomeModuleRows(state.workbenchUiState.visibleModules, state.workbenchUiState.moduleSizes)
    val renderHomeModule = rememberHomeModuleRenderer(
        state = state,
        dialogState = dialogState,
        actionDispatcher = actionDispatcher,
        capabilities = capabilities,
        poxiaoAppUiState = poxiaoAppUiState,
        onOpenMap = onOpenMap,
        onOpenScheduleDay = onOpenScheduleDay,
        onOpenScheduleExamWeek = onOpenScheduleExamWeek,
        onOpenTodoPending = onOpenTodoPending,
        onOpenPomodoro = onOpenPomodoro,
        onOpenReviewPlanner = onOpenReviewPlanner,
        onOpenAssistantPermissions = onOpenAssistantPermissions,
        onOpenVocab = onOpenVocab,
        onOpenWorkflowCenter = onOpenWorkflowCenter,
    )

    // ── 主内容 ──
    HomeScreenContent(
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        todayLabel = state.todayLabel,
        contextGreeting = state.contextGreeting,
        homeEditMode = state.workbenchUiState.homeEditMode.value,
        welcomeSummary = state.welcomeSummary,
        heroState = state.heroState,
        todayClassCount = state.dashboardSnapshot.todayClassCount,
        pendingTodoCount = state.dashboardSnapshot.pendingTodoCount,
        focusedMinutes = state.dashboardSnapshot.focusedMinutes,
        pendingReviewCount = state.dashboardSnapshot.pendingReviewItems.size,
        todayTimeline = state.todayTimeline,
        searchQuery = state.searchUiState.searchQuery.value,
        searchHistory = state.searchUiState.searchHistory,
        quickKeywords = state.searchUiState.quickKeywords,
        localSearchResults = state.localSearchResults,
        gradeSearchResults = state.gradeSearchResults,
        gradeSearchLoading = state.searchUiState.gradeSearchLoading.value,
        gradeSearchStatus = state.searchUiState.gradeSearchStatus.value,
        visibleModules = state.workbenchUiState.visibleModules,
        moduleSizes = state.workbenchUiState.moduleSizes,
        draggingModule = state.workbenchUiState.draggingModule.value,
        dragOffsetY = state.workbenchUiState.dragOffsetY.value,
        dragSwapThreshold = dragSwapThreshold,
        moduleRows = moduleRows,
        renderHomeModule = renderHomeModule,
        onToggleEditMode = actionDispatcher.contentActions.onToggleEditMode,
        onOpenScheduleDay = onOpenScheduleDay,
        onOpenTodoPending = onOpenTodoPending,
        onOpenReviewPlanner = onOpenReviewPlanner,
        onOpenPomodoro = onOpenPomodoro,
        onOpenScheduleExamWeek = onOpenScheduleExamWeek,
        onSearchQueryChange = actionDispatcher.contentActions.onSearchQueryChange,
        onSelectHistory = actionDispatcher.contentActions.onSelectHistory,
        onClearHistory = actionDispatcher.contentActions.onClearHistory,
        onSelectKeyword = actionDispatcher.contentActions.onSelectKeyword,
        onSearchResultClick = actionDispatcher.contentActions.onSearchResultClick,
        onToggleModuleVisibility = actionDispatcher.contentActions.onToggleModuleVisibility,
        onDragStart = actionDispatcher.contentActions.onDragStart,
        onDragCancel = actionDispatcher.contentActions.onDragCancel,
        onDragEnd = actionDispatcher.contentActions.onDragEnd,
        onDragMove = actionDispatcher.contentActions.onDragMove,
        onSelectModuleSize = actionDispatcher.contentActions.onSelectModuleSize,
        capabilities = capabilities,
        isToxicInterviewMode = poxiaoAppUiState.isToxicInterviewMode
    )

    // ── 对话框覆盖层 ──
    if (dialogState.showOrderFoodDialog.value) {
        com.poxiao.app.ui.food.OrderFoodDialog(onDismiss = { dialogState.showOrderFoodDialog.value = false })
    }
    dialogState.achievementToShow.value?.let { ach ->
        com.poxiao.app.ui.gamification.AchievementUnlockOverlay(achievement = ach) { dialogState.achievementToShow.value = null }
    }
}
