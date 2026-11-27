package com.poxiao.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.poxiao.app.calculator.ScientificCalculatorScreen
import com.poxiao.app.campus.CampusMapScreen
import com.poxiao.app.campus.CampusServicesScreen
import com.poxiao.app.insights.LearningDashboardScreen
import com.poxiao.app.reports.ExportCenterScreen
import com.poxiao.app.review.ReviewPlannerScreen
import com.poxiao.app.settings.NotificationPreferencesScreen
import com.poxiao.app.ui.theme.PoxiaoThemePreset
import com.poxiao.app.ui.EditionCapabilities
import com.poxiao.app.ui.LocalEditionCapabilities
import com.poxiao.app.ui.vocab.VocabScreen
import com.poxiao.app.ui.vocab.VocabStore
import android.content.Context
import androidx.compose.ui.platform.LocalContext

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun PoxiaoAppScaffoldScene(
    poxiaoAppUiState: PoxiaoAppUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    scaffoldState: PoxiaoAppScaffoldState,
    themePreset: PoxiaoThemePreset,
    densityPreset: UiDensityPreset,
    glassStrengthPreset: GlassStrengthPreset,
    liquidGlassStylePreset: LiquidGlassStylePreset,
    customBlur: Float,
    customGlow: Float,
    customAlpha: Float,
    customHueOffset: Float,
    customSaturation: Float,
    gyroIntensity: Float,
    gyroInvertX: Boolean,
    gyroInvertY: Boolean,
    onThemePresetChange: (PoxiaoThemePreset) -> Unit,
    onDensityPresetChange: (UiDensityPreset) -> Unit,
    onGlassStrengthChange: (GlassStrengthPreset) -> Unit,
    onLiquidGlassStyleChange: (LiquidGlassStylePreset) -> Unit,
    onCustomBlurChange: (Float) -> Unit,
    onCustomGlowChange: (Float) -> Unit,
    onCustomAlphaChange: (Float) -> Unit,
    onCustomHueOffsetChange: (Float) -> Unit,
    onCustomSaturationChange: (Float) -> Unit,
    onGyroIntensityChange: (Float) -> Unit,
    onGyroInvertXChange: (Boolean) -> Unit,
    onGyroInvertYChange: (Boolean) -> Unit,
    capabilities: EditionCapabilities = LocalEditionCapabilities.current,
) {
    with(scaffoldState) {
        LiquidGlassScene(modifier = Modifier.fillMaxSize()) {
            if (overlayPage != null) {
                PoxiaoOverlayHost(
                    poxiaoAppUiState = poxiaoAppUiState,
                    scaffoldState = scaffoldState,
                    themePreset = themePreset,
                    densityPreset = densityPreset,
                    glassStrengthPreset = glassStrengthPreset,
                    liquidGlassStylePreset = liquidGlassStylePreset,
                    customBlur = customBlur,
                    customGlow = customGlow,
                    customAlpha = customAlpha,
                    customHueOffset = customHueOffset,
                    customSaturation = customSaturation,
                    gyroIntensity = gyroIntensity,
                    gyroInvertX = gyroInvertX,
                    gyroInvertY = gyroInvertY,
                    onThemePresetChange = onThemePresetChange,
                    onDensityPresetChange = onDensityPresetChange,
                    onGlassStrengthChange = onGlassStrengthChange,
                    onLiquidGlassStyleChange = onLiquidGlassStyleChange,
                    onCustomBlurChange = onCustomBlurChange,
                    onCustomGlowChange = onCustomGlowChange,
                    onCustomAlphaChange = onCustomAlphaChange,
                    onCustomHueOffsetChange = onCustomHueOffsetChange,
                    onCustomSaturationChange = onCustomSaturationChange,
                    onGyroIntensityChange = onGyroIntensityChange,
                    onGyroInvertXChange = onGyroInvertXChange,
                    onGyroInvertYChange = onGyroInvertYChange,
                    capabilities = capabilities,
                )
            } else {
                PoxiaoSectionHost(
                    poxiaoAppUiState = poxiaoAppUiState,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    scaffoldState = scaffoldState,
                    currentSection = section,
                )
            }

            PoxiaoScaffoldIslandHint(scaffoldState)

            if (overlayPage == null) {
                PoxiaoAppScaffoldControls(scaffoldState)
            }
        }
    }
}

@Composable
private fun BoxScope.PoxiaoScaffoldIslandHint(
    scaffoldState: PoxiaoAppScaffoldState,
) {
    with(scaffoldState) {
        IslandHint(
            text = overlayPage?.label ?: section.label,
            icon = section.icon,
            visible = islandVisible && overlayPage == null && !sideNavExpanded,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp),
        )
    }
}

@Composable
private fun PoxiaoOverlayHost(
    poxiaoAppUiState: PoxiaoAppUiState,
    scaffoldState: PoxiaoAppScaffoldState,
    themePreset: PoxiaoThemePreset,
    densityPreset: UiDensityPreset,
    glassStrengthPreset: GlassStrengthPreset,
    liquidGlassStylePreset: LiquidGlassStylePreset,
    customBlur: Float,
    customGlow: Float,
    customAlpha: Float,
    customHueOffset: Float,
    customSaturation: Float,
    gyroIntensity: Float,
    gyroInvertX: Boolean,
    gyroInvertY: Boolean,
    onThemePresetChange: (PoxiaoThemePreset) -> Unit,
    onDensityPresetChange: (UiDensityPreset) -> Unit,
    onGlassStrengthChange: (GlassStrengthPreset) -> Unit,
    onLiquidGlassStyleChange: (LiquidGlassStylePreset) -> Unit,
    onCustomBlurChange: (Float) -> Unit,
    onCustomGlowChange: (Float) -> Unit,
    onCustomAlphaChange: (Float) -> Unit,
    onCustomHueOffsetChange: (Float) -> Unit,
    onCustomSaturationChange: (Float) -> Unit,
    onGyroIntensityChange: (Float) -> Unit,
    onGyroInvertXChange: (Boolean) -> Unit,
    onGyroInvertYChange: (Boolean) -> Unit,
    capabilities: EditionCapabilities = LocalEditionCapabilities.current,
) {
    val context = LocalContext.current
    with(scaffoldState) {
        AnimatedContent(
            targetState = overlayPage,
            transitionSpec = {
                val isEntering = targetState != null
                if (isEntering) {
                    (slideInVertically { fullHeight -> fullHeight } + fadeIn(tween(320)))
                        .togetherWith(slideOutVertically { fullHeight -> -fullHeight / 3 } + fadeOut(tween(220)))
                } else {
                    (slideInVertically { fullHeight -> -fullHeight / 3 } + fadeIn(tween(220)))
                        .togetherWith(slideOutVertically { fullHeight -> fullHeight } + fadeOut(tween(320)))
                }
            },
            label = "overlay-transition",
        ) { page ->
            when (page) {
            OverlayPage.CampusServices -> if (capabilities.canShowCampus) {
                CampusServicesScreen(
                    modifier = Modifier.fillMaxSize(),
                    onBack = scaffoldState::closeOverlay,
                    onOpenMap = scaffoldState::openCampusMap,
                )
            }
            OverlayPage.CampusMap -> if (capabilities.canShowCampus) {
                CampusMapScreen(
                    modifier = Modifier.fillMaxSize(),
                    onBack = scaffoldState::closeOverlay,
                )
            }
            OverlayPage.AcademicAccount -> if (capabilities.canShowAcademic) {
                AcademicAccountScreen(
                    repository = repository,
                    modifier = Modifier.fillMaxSize(),
                    onBack = scaffoldState::closeOverlay,
                )
            }
            OverlayPage.Calculator -> ScientificCalculatorScreen(
                modifier = Modifier.fillMaxSize(),
                onBack = scaffoldState::closeOverlay,
            )
            OverlayPage.CourseNotes -> CampusNotesHost(
                modifier = Modifier.fillMaxSize(),
                initialSeed = courseNoteSeed,
                onBack = scaffoldState::closeOverlay,
                onOpenTodayLearning = scaffoldState::openTodayLearning,
            )
            OverlayPage.ReviewPlanner -> ReviewPlannerScreen(
                modifier = Modifier.fillMaxSize(),
                initialSeed = reviewPlannerSeed,
                onOpenCourseNoteSource = scaffoldState::openCourseNotes,
                onOpenExportCenter = scaffoldState::openExportCenter,
                onBack = scaffoldState::closeOverlay,
            )
            OverlayPage.NotificationPreferences -> NotificationPreferencesScreen(
                modifier = Modifier.fillMaxSize(),
                onBack = scaffoldState::closeOverlay,
            )
            OverlayPage.LearningDashboard -> if (capabilities.canShowInsights) {
                com.poxiao.app.insights.study.StudyDataHost(
                    onBack = scaffoldState::closeOverlay,
                    onOpenPaper = scaffoldState::openPaperFromOverlay,
                    onOpenWrongReview = scaffoldState::openWrongReviewFromOverlay,
                    onOpenDailyReport = scaffoldState::openDailyReport,
                    onOpenExport = scaffoldState::openExportCenter,
                )
            }
            OverlayPage.ExportCenter -> ExportCenterScreen(
                modifier = Modifier.fillMaxSize(),
                onBack = scaffoldState::closeOverlay,
                capabilities = capabilities,
            )
            OverlayPage.Preferences -> PreferencesScreen(
                modifier = Modifier.fillMaxSize(),
                currentPreset = themePreset,
                currentDensity = densityPreset,
                currentGlassStrength = glassStrengthPreset,
                currentGlassStyle = liquidGlassStylePreset,
                currentRenderTierOverride = poxiaoAppUiState.renderTierOverride,
                customBlur = customBlur,
                customGlow = customGlow,
                customAlpha = customAlpha,
                customHueOffset = customHueOffset,
                customSaturation = customSaturation,
                gyroIntensity = gyroIntensity,
                gyroInvertX = gyroInvertX,
                gyroInvertY = gyroInvertY,
                isToxicInterviewMode = poxiaoAppUiState.isToxicInterviewMode,
                onSelectPreset = onThemePresetChange,
                onSelectDensity = onDensityPresetChange,
                onSelectGlassStrength = onGlassStrengthChange,
                onSelectGlassStyle = onLiquidGlassStyleChange,
                onRenderTierOverrideChange = poxiaoAppUiState.onRenderTierOverrideChange,
                onCustomBlurChange = onCustomBlurChange,
                onCustomGlowChange = onCustomGlowChange,
                onCustomAlphaChange = onCustomAlphaChange,
                onCustomHueOffsetChange = onCustomHueOffsetChange,
                onCustomSaturationChange = onCustomSaturationChange,
                onGyroIntensityChange = onGyroIntensityChange,
                onGyroInvertXChange = onGyroInvertXChange,
                onGyroInvertYChange = onGyroInvertYChange,
                onToxicInterviewModeChange = poxiaoAppUiState.onToxicInterviewModeChange,
                onBack = scaffoldState::closeOverlay,
            )
            OverlayPage.AssistantPermissions -> AssistantPermissionScreen(
                repository = repository,
                modifier = Modifier.fillMaxSize(),
                onBack = scaffoldState::closeOverlay,
            )
            OverlayPage.Vocab -> VocabScreen(
                modifier = Modifier.fillMaxSize(),
                vocabStore = VocabStore.getInstance(context.getSharedPreferences("vocab_store", Context.MODE_PRIVATE)),
                onBack = scaffoldState::closeOverlay,
            )
            OverlayPage.WorkflowCenter -> com.poxiao.app.ui.workflow.WorkflowCenterScreen(
                modifier = Modifier.fillMaxSize(),
                onBack = scaffoldState::closeOverlay,
                onOpenMap = scaffoldState::openCampusMap,
                onOpenEmptyClassrooms = scaffoldState::openEmptyClassrooms,
                onOpenCampusServices = scaffoldState::openCampusServices,
                onOpenPomodoro = { scaffoldState.openSectionFromOverlay(PrimarySection.Pomodoro) },
                onOpenTodoPage = { scaffoldState.openSectionFromOverlay(PrimarySection.Todo) },
                onOpenReviewPage = { scaffoldState.openOverlayReplacingCurrent(OverlayPage.ReviewPlanner) },
                onOpenVocabPage = { scaffoldState.openOverlayReplacingCurrent(OverlayPage.Vocab) },
                onOpenExportCenter = scaffoldState::openExportCenter,
            )
            OverlayPage.TodayLearning -> com.poxiao.app.zhijing.ui.CampusZhijingScreen(
                modifier = Modifier.fillMaxSize(),
                onBack = scaffoldState::closeOverlay,
                onOpenPlanBoard = scaffoldState::openPlanBoard,
                onOpenPaperLibrary = scaffoldState::openPaperLibrary,
                onOpenPomodoro = { scaffoldState.openSectionFromOverlay(PrimarySection.Pomodoro) },
            )
            OverlayPage.PlanBoard -> com.poxiao.app.zhijing.ui.plan.CampusPlanBoardScreen(
                modifier = Modifier.fillMaxSize(),
                onBack = scaffoldState::closeOverlay,
            )
            OverlayPage.PaperLibrary -> {
                var paperRoute by remember { mutableStateOf<PaperUiRoute>(PaperUiRoute.Library) }
                when (val current = paperRoute) {
                    PaperUiRoute.Library -> com.poxiao.app.zhijing.ui.paper.CampusPaperLibraryScreen(
                        modifier = Modifier.fillMaxSize(),
                        onBack = scaffoldState::closeOverlay,
                        onOpenPaper = { paperRoute = PaperUiRoute.Detail(it) },
                        onOpenCoverage = { paperRoute = PaperUiRoute.Coverage(it) },
                        onOpenMock = { paperRoute = PaperUiRoute.Mock(it) },
                    )
                    is PaperUiRoute.Detail -> com.poxiao.app.zhijing.ui.paper.CampusPaperDetailScreen(
                        paperId = current.paperId,
                        modifier = Modifier.fillMaxSize(),
                        onBack = { paperRoute = PaperUiRoute.Library },
                        onOpenCoverage = { paperRoute = PaperUiRoute.Coverage(it) },
                    )
                    is PaperUiRoute.Coverage -> com.poxiao.app.zhijing.ui.paper.CampusPaperCoverageScreen(
                        paperId = current.paperId,
                        modifier = Modifier.fillMaxSize(),
                        onBack = { paperRoute = PaperUiRoute.Library },
                    )
                    is PaperUiRoute.Mock -> com.poxiao.app.zhijing.ui.paper.CampusMockPaperScreen(
                        mockPaperId = current.mockPaperId,
                        modifier = Modifier.fillMaxSize(),
                        onBack = { paperRoute = PaperUiRoute.Library },
                    )
                }
            }
            OverlayPage.QuestionBankFavorites -> com.poxiao.app.zhijing.ui.paper.tools.QuestionBankToolsHost(
                initialTool = com.poxiao.app.zhijing.ui.paper.tools.QuestionBankTool.Favorites,
                onBack = scaffoldState::closeOverlay,
                onOpenPaper = { id ->
                    com.poxiao.app.zhijing.ui.paper.tools.QuestionBankNavigationBus.openPaper(id)
                    scaffoldState.closeOverlay()
                },
                onOpenMock = { id ->
                    com.poxiao.app.zhijing.ui.paper.tools.QuestionBankNavigationBus.openMock(id)
                    scaffoldState.closeOverlay()
                },
            )
            OverlayPage.QuestionBankHistory -> com.poxiao.app.zhijing.ui.paper.tools.QuestionBankToolsHost(
                initialTool = com.poxiao.app.zhijing.ui.paper.tools.QuestionBankTool.History,
                onBack = scaffoldState::closeOverlay,
                onOpenPaper = { id ->
                    com.poxiao.app.zhijing.ui.paper.tools.QuestionBankNavigationBus.openPaper(id)
                    scaffoldState.closeOverlay()
                },
                onOpenMock = { id ->
                    com.poxiao.app.zhijing.ui.paper.tools.QuestionBankNavigationBus.openMock(id)
                    scaffoldState.closeOverlay()
                },
            )
            OverlayPage.QuestionBankReport -> com.poxiao.app.zhijing.ui.paper.tools.QuestionBankToolsHost(
                initialTool = com.poxiao.app.zhijing.ui.paper.tools.QuestionBankTool.Report,
                onBack = scaffoldState::closeOverlay,
                onOpenPaper = { id ->
                    com.poxiao.app.zhijing.ui.paper.tools.QuestionBankNavigationBus.openPaper(id)
                    scaffoldState.closeOverlay()
                },
                onOpenMock = { id ->
                    com.poxiao.app.zhijing.ui.paper.tools.QuestionBankNavigationBus.openMock(id)
                    scaffoldState.closeOverlay()
                },
            )
            OverlayPage.QuestionBankSettings -> com.poxiao.app.zhijing.ui.paper.tools.QuestionBankToolsHost(
                initialTool = com.poxiao.app.zhijing.ui.paper.tools.QuestionBankTool.Settings,
                onBack = scaffoldState::closeOverlay,
            )
            OverlayPage.DailyReport -> com.poxiao.app.insights.study.StudyReportHost(
                onBack = scaffoldState::closeOverlay,
                onOpenData = scaffoldState::openLearningDashboard,
                onOpenWrongReview = scaffoldState::openWrongReviewFromOverlay,
                onOpenFavorites = scaffoldState::openQuestionBankFavorites,
            )
            OverlayPage.Classroom -> com.poxiao.app.zhijing.ui.classroom.backend.CampusClassroomGate(
                modifier = Modifier.fillMaxSize(),
                onBack = scaffoldState::closeOverlay,
                onOpenQuestionBank = scaffoldState::openPaperLibrary,
            )
            OverlayPage.Teacher -> com.poxiao.app.zhijing.ui.classroom.backend.CampusClassroomGate(
                modifier = Modifier.fillMaxSize(),
                onBack = scaffoldState::closeOverlay,
                onOpenWrongReview = scaffoldState::openWrongReviewFromOverlay,
            )
            OverlayPage.Settings -> com.poxiao.app.settings.CampusSettingsHost(
                onBack = scaffoldState::closeOverlay,
                initialPage = com.poxiao.app.settings.CampusSettingsPage.Home,
                onOpenLearningGoal = scaffoldState::openTodayLearning,
                onOpenNotificationPreferences = scaffoldState::openNotificationPreferences,
                onOpenExport = scaffoldState::openExportCenter,
                onOpenPreferences = scaffoldState::openPreferences,
            )
            OverlayPage.Backup -> com.poxiao.app.settings.CampusSettingsHost(
                onBack = scaffoldState::closeOverlay,
                initialPage = com.poxiao.app.settings.CampusSettingsPage.Backup,
                onOpenLearningGoal = scaffoldState::openTodayLearning,
                onOpenNotificationPreferences = scaffoldState::openNotificationPreferences,
                onOpenExport = scaffoldState::openExportCenter,
                onOpenPreferences = scaffoldState::openPreferences,
            )
            OverlayPage.EmptyClassrooms -> if (capabilities.canShowCampus) {
                com.poxiao.app.campus.EmptyClassroomScreen(
                    modifier = Modifier.fillMaxSize(),
                    onBack = scaffoldState::closeOverlay,
                )
            }
            null -> Unit
        }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun PoxiaoSectionHost(
    poxiaoAppUiState: PoxiaoAppUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    scaffoldState: PoxiaoAppScaffoldState,
    currentSection: PrimarySection,
) {
    with(scaffoldState) {
        val renderSections = sectionOrder.filter { it in residentSections }
        val transition = rememberPoxiaoSectionTransitionSnapshot(sectionSweepProgress.value)
        
        // 性能优化：使用 movableContentOf 缓存已经创建的页面节点，避免切换时的冗余重绘
        // 将 active 状态作为参数传入，避免因为闭包捕获导致死值，同时也避免了 active 变化引发整个组件树的暴力重建
        val movableSections = remember {
            mutableMapOf<PrimarySection, @Composable (Boolean) -> Unit>()
        }

        Box(modifier = Modifier.fillMaxSize()) {
            renderSections.forEach { residentSection ->
                val isCurrentSection = residentSection == currentSection
                val sectionModifier = Modifier.poxiaoSectionHostModifier(
                    isCurrentSection = isCurrentSection,
                    transition = transition,
                )

                // 获取或创建缓存的页面内容
                val sectionContent = movableSections.getOrPut(residentSection) {
                    movableContentOf { active: Boolean ->
                        when (residentSection) {
                            PrimarySection.Home -> HomeScreen(
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                active = active,
                                repository = repository,
                                poxiaoAppUiState = poxiaoAppUiState,
                                onOpenMap = scaffoldState::openCampusMap,
                                onOpenScheduleDay = scaffoldState::openScheduleDay,
                                onOpenScheduleExamWeek = scaffoldState::openScheduleExamWeek,
                                onOpenCampusServices = scaffoldState::openCampusServices,
                                onOpenTodoPending = { scaffoldState.openTodoPending(it) },
                                onOpenPomodoro = scaffoldState::openPomodoro,
                                onOpenTodayLearning = scaffoldState::openTodayLearning,
                                onOpenReviewPlanner = scaffoldState::openReviewPlanner,
                                onOpenAssistantPermissions = scaffoldState::openAssistantPermissions,
                                onOpenCourseNotes = scaffoldState::openCourseNotes,
                                onOpenVocab = scaffoldState::openVocab,
                                onOpenWorkflowCenter = scaffoldState::openWorkflowCenter,
                            )
                            PrimarySection.Plan -> com.poxiao.app.ui.plan.CampusPlanTabScreen(
                                repository = repository,
                                onOpenAcademicAccount = scaffoldState::openAcademicAccount,
                                onOpenCourseNotes = scaffoldState::openCourseNotes,
                                onOpenEmptyClassrooms = scaffoldState::openEmptyClassrooms,
                                onOpenPaperLibrary = scaffoldState::openPaperLibrary,
                            )
                            PrimarySection.Todo -> CampusTodoScreen(
                                active = active,
                                onOpenPomodoro = { section = PrimarySection.Pomodoro },
                            )
                            PrimarySection.QuestionBank -> com.poxiao.app.zhijing.ui.paper.CampusPaperTabScreen(
                                modifier = Modifier.fillMaxSize(),
                                onOpenFavorites = scaffoldState::openQuestionBankFavorites,
                                onOpenHistory = scaffoldState::openQuestionBankHistory,
                                onOpenReport = scaffoldState::openQuestionBankReport,
                                onOpenSettings = scaffoldState::openQuestionBankSettings,
                            )
                            PrimarySection.Pomodoro -> CampusPomodoroScreen(
                                active = active,
                                onOpenTodo = { section = PrimarySection.Todo },
                                onOpenExport = scaffoldState::openExportCenter,
                            )
                            PrimarySection.More -> MoreScreen(
                                repository = repository,
                                active = active,
                                onOpenAcademicAccount = scaffoldState::openAcademicAccount,
                                onOpenCampusServices = scaffoldState::openCampusServices,
                                onOpenCalculator = scaffoldState::openCalculator,
                                onOpenCourseNotes = scaffoldState::openCourseNotes,
                                onOpenNotificationPreferences = scaffoldState::openNotificationPreferences,
                                onOpenLearningDashboard = scaffoldState::openLearningDashboard,
                                onOpenExportCenter = scaffoldState::openExportCenter,
                                onOpenPreferences = scaffoldState::openPreferences,
                                onOpenVocab = scaffoldState::openVocab,
                                onOpenTodayLearning = scaffoldState::openTodayLearning,
                                onOpenDailyReport = scaffoldState::openDailyReport,
                                onOpenClassroom = scaffoldState::openClassroom,
                                onOpenTeacher = scaffoldState::openTeacher,
                                onOpenSettings = scaffoldState::openSettings,
                            )
                        }
                    }
                }

                // 性能止血策略（v1.29.0 Lens 阶段 B）：
                // 仅挂载当前 section 和过渡中的上一个 section，非当前 section 不挂载。
                // 原策略在前台时挂载所有 5 个 resident section（alpha=0 隐藏），导致非当前页动画/Canvas/blur 持续运行。
                // 新策略：前台只挂载当前页，切换时保留上一页直到过渡完成，退后台时同理。
                val isPreviousSection = residentSection == previousSection
                val isTransitioning = transition.easedTransition < 1f
                val shouldMount = isCurrentSection || (isPreviousSection && isTransitioning)

                if (shouldMount) {
                    // Render Core：提供页面级活跃状态，组件通过 LocalPageActive 读取
                    CompositionLocalProvider(
                        com.poxiao.app.ui.rendercore.LocalPageActive provides isCurrentSection,
                    ) {
                        Box(modifier = sectionModifier) {
                            sectionContent(isCurrentSection)
                        }
                    }
                }
            }
        }
    }
}


private sealed interface PaperUiRoute {
    data object Library : PaperUiRoute
    data class Detail(val paperId: String) : PaperUiRoute
    data class Coverage(val paperId: String) : PaperUiRoute
    data class Mock(val mockPaperId: String) : PaperUiRoute
}
