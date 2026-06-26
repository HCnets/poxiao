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
import com.poxiao.app.notes.CourseNotesScreen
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
            OverlayPage.CourseNotes -> CourseNotesScreen(
                modifier = Modifier.fillMaxSize(),
                initialSeed = courseNoteSeed,
                onBack = scaffoldState::closeOverlay,
            )
            OverlayPage.ReviewPlanner -> ReviewPlannerScreen(
                modifier = Modifier.fillMaxSize(),
                initialSeed = reviewPlannerSeed,
                onOpenAssistantHistory = scaffoldState::focusAssistantHistory,
                onOpenCourseNoteSource = scaffoldState::openCourseNotes,
                onOpenExportCenter = scaffoldState::openExportCenter,
                onBack = scaffoldState::closeOverlay,
            )
            OverlayPage.NotificationPreferences -> NotificationPreferencesScreen(
                modifier = Modifier.fillMaxSize(),
                onBack = scaffoldState::closeOverlay,
            )
            OverlayPage.LearningDashboard -> if (capabilities.canShowInsights) {
                LearningDashboardScreen(
                    modifier = Modifier.fillMaxSize(),
                    onOpenExportCenter = scaffoldState::openExportCenter,
                    onBack = scaffoldState::closeOverlay,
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
                onOpenPomodoro = scaffoldState::openPomodoro,
            )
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
        
        val lifecycleOwner = LocalLifecycleOwner.current
        var isStopped by remember { mutableStateOf(false) }
        
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) {
                    isStopped = false
                } else if (event == Lifecycle.Event.ON_STOP) {
                    isStopped = true
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        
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
                                initialAssistantHistoryFocusAt = assistantHistoryFocusAt,
                                onAssistantHistoryFocusConsumed = scaffoldState::consumeAssistantHistoryFocus,
                                onOpenMap = scaffoldState::openCampusMap,
                                onOpenScheduleDay = scaffoldState::openScheduleDay,
                                onOpenScheduleExamWeek = scaffoldState::openScheduleExamWeek,
                                onOpenCampusServices = scaffoldState::openCampusServices,
                                onOpenTodoPending = { scaffoldState.openTodoPending(it) },
                                onOpenPomodoro = scaffoldState::openPomodoro,
                                onOpenReviewPlanner = scaffoldState::openReviewPlanner,
                                onOpenReviewPlannerSeeded = scaffoldState::openReviewPlanner,
                                onOpenAssistantPermissions = scaffoldState::openAssistantPermissions,
                                onOpenCourseNotes = scaffoldState::openCourseNotes,
                                onOpenVocab = scaffoldState::openVocab,
                                onOpenWorkflowCenter = scaffoldState::openWorkflowCenter,
                            )
                            PrimarySection.Schedule -> ScheduleScreen(
                                repository,
                                active = active,
                                initialMode = scheduleEntryMode,
                                initialWorkbench = scheduleEntryWorkbench,
                                onOpenAcademicAccount = scaffoldState::openMoreSection,
                                onOpenCourseNotes = scaffoldState::openCourseNotes,
                            )
                            PrimarySection.Todo -> TodoScreen(
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                active = active,
                                initialFilter = todoEntryFilter
                            )
                            PrimarySection.Pomodoro -> PomodoroScreen(active = active)
                            PrimarySection.More -> MoreScreen(
                                repository = repository,
                                onOpenAcademicAccount = scaffoldState::openAcademicAccount,
                                onOpenCampusServices = scaffoldState::openCampusServices,
                                onOpenCalculator = scaffoldState::openCalculator,
                                onOpenCourseNotes = scaffoldState::openCourseNotes,
                                onOpenReviewPlanner = scaffoldState::openReviewPlanner,
                                onOpenNotificationPreferences = scaffoldState::openNotificationPreferences,
                                onOpenLearningDashboard = scaffoldState::openLearningDashboard,
                                onOpenExportCenter = scaffoldState::openExportCenter,
                                onOpenPreferences = scaffoldState::openPreferences,
                                onOpenVocab = scaffoldState::openVocab,
                            )
                        }
                    }
                }

                // 终极性能黑洞阻断策略：
                // 之前在 ON_PAUSE 时卸载页面，导致退后台上划动画瞬间触发 Compose 的巨量 onDispose 节点清理，
                // 主线程被死死卡住，引发系统过渡动画严重掉帧！
                // 现在改为在 ON_STOP (应用完全不可见时) 才进行物理卸载，既保住了上划的绝对丝滑，又能在后台释放内存。
                val isPreviousSection = residentSection == previousSection
                val isTransitioning = transition.easedTransition < 1f
                val shouldMount = !isStopped || isCurrentSection || (isPreviousSection && isTransitioning)

                if (shouldMount) {
                    Box(modifier = sectionModifier) {
                        sectionContent(isCurrentSection)
                    }
                }
            }
        }
    }
}
