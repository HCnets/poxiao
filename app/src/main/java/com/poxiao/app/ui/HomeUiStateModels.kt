package com.poxiao.app.ui

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import com.poxiao.app.data.AssistantContextSummary
import com.poxiao.app.data.AssistantConversation
import com.poxiao.app.data.AssistantGatewayFactory
import com.poxiao.app.data.AssistantPermissionState
import com.poxiao.app.data.AssistantPermissionStore
import com.poxiao.app.data.AssistantSessionStore
import com.poxiao.app.data.AssistantToolDefinition
import com.poxiao.app.data.AssistantToolKit
import com.poxiao.app.data.FeedCard
import com.poxiao.app.data.HiagentGateway
import com.poxiao.app.data.AppSummaryProvider
import com.poxiao.app.notes.CourseNote
import com.poxiao.app.notes.CourseNoteStore
import com.poxiao.app.review.ReviewItem
import com.poxiao.app.review.ReviewPlannerStore
import com.poxiao.app.schedule.AcademicRepository
import com.poxiao.app.schedule.AcademicUiState
import com.poxiao.app.schedule.HitaCourseBlock
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.ui.food.FoodStore
import com.poxiao.app.ui.gamification.AchievementStore
import com.poxiao.app.ui.gamification.GamificationStore
import com.poxiao.app.ui.rescue.RescueGuideStore
import com.poxiao.app.ui.vocab.VocabStore

internal data class HomeAssistantUiState(
    val conversations: MutableList<AssistantConversation>,
    val activeConversationId: MutableState<String>,
    val prompt: MutableState<String>,
    val imageUri: MutableState<android.net.Uri?>,
    val assistantBusy: MutableState<Boolean>,
    val assistantPermissionState: MutableState<AssistantPermissionState>,
    val reviewExecutionSummary: MutableState<ReviewBridgeExecutionSummary?>,
    val reviewExecutionHistory: MutableState<List<ReviewBridgeExecutionSummary>>,
    val expandedReviewExecutionAt: MutableState<Long?>,
)

internal data class HomeSearchUiState(
    val searchQuery: MutableState<String>,
    val gradeSearchLoading: MutableState<Boolean>,
    val gradeSearchStatus: MutableState<String>,
    val gradeSearchCards: MutableState<List<FeedCard>>,
    val searchHistory: MutableList<String>,
    val quickKeywords: MutableList<String>,
)

internal data class HomeWorkbenchUiState(
    val visibleModules: MutableList<HomeModule>,
    val collapsedModules: MutableList<HomeModule>,
    val moduleSizes: MutableMap<HomeModule, HomeModuleSize>,
    val draggingModule: MutableState<HomeModule?>,
    val dragOffsetY: MutableState<Float>,
    val homeEditMode: MutableState<Boolean>,
)

/**
 * 首页对话框/覆盖层本地 UI 状态。
 *
 * 设计意图：
 * - 将 HomeScreen 中散落的覆盖层状态集中收口
 * - 只承载页面覆盖层相关状态，不涉及业务逻辑
 * - 不改变任何对话框/覆盖层的显示/关闭行为
 */
internal data class HomeDialogState(
    val showOrderFoodDialog: MutableState<Boolean>,
    val achievementToShow: MutableState<com.poxiao.app.ui.gamification.Achievement?>,
)

/**
 * 首页完整状态：承载所有依赖、UI 状态、数据和派生状态。
 *
 * 设计意图：
 * - 将 HomeScreen 中分散的状态集中管理
 * - 为 HomeScreen 薄壳协调器提供统一状态入口
 * - 不改变任何业务行为，仅做逻辑分层
 */
internal data class HomeScreenState(
    // 依赖
    val gateway: HiagentGateway,
    val prefs: HomePreferencesBundle,
    val stores: HomeStoresBundle,
    // Store
    val foodStore: FoodStore,
    val achievementStore: AchievementStore,
    val gamificationStore: GamificationStore,
    val rescueStore: RescueGuideStore,
    val vocabStore: VocabStore,
    // UI 状态
    val assistantUiState: HomeAssistantUiState,
    val searchUiState: HomeSearchUiState,
    val workbenchUiState: HomeWorkbenchUiState,
    val eventRefreshTrigger: MutableState<Int>,
    val todoRefreshTrigger: MutableState<Int>,
    val focusRefreshTrigger: MutableState<Int>,
    // 数据
    val todoTasks: List<TodoTask>,
    val courseNotes: List<CourseNote>,
    val reviewItems: List<ReviewItem>,
    val focusRecords: List<FocusRecord>,
    val cachedSchedule: AcademicUiState?,
    val scheduleEvents: List<ScheduleExtraEvent>,
    // 仪表盘快照
    val dashboardSnapshot: HomeDashboardSnapshot,
    // 派生状态
    val favoritePoints: List<String>,
    val recentPoints: List<String>,
    val buildingCandidates: List<String>,
    val boundTask: String,
    val todayLabel: String,
    val todayTimeline: List<HomeLineData>,
    val heroState: HomeHeroState,
    val welcomeSummary: HomeWelcomeSummary,
    val contextGreeting: String,
    // 搜索结果
    val localSearchResults: List<HomeSearchResult>,
    val gradeSearchResults: List<HomeSearchResult>,
    val cachedGradeCards: List<FeedCard>,
    // 助手状态
    val assistantSummaries: List<AssistantContextSummary>,
    val assistantTools: List<AssistantToolDefinition>,
)
