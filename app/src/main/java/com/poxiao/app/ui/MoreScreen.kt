package com.poxiao.app.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.poxiao.app.schedule.AcademicRepository
import com.poxiao.app.ui.rendercore.LocalMotionMode
import com.poxiao.app.ui.theme.PoxiaoThemeState
import kotlinx.coroutines.isActive

@Composable
internal fun MoreScreen(
    repository: AcademicRepository,
    active: Boolean = true,
    onOpenAcademicAccount: () -> Unit,
    onOpenCampusServices: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenCourseNotes: () -> Unit,
    onOpenNotificationPreferences: () -> Unit,
    onOpenLearningDashboard: () -> Unit,
    onOpenExportCenter: () -> Unit,
    onOpenPreferences: () -> Unit,
    onOpenVocab: () -> Unit = {},
    onOpenTodayLearning: () -> Unit = {},
    onOpenDailyReport: () -> Unit = {},
    onOpenClassroom: () -> Unit = {},
    onOpenTeacher: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val palette = PoxiaoThemeState.palette
    val capabilities = LocalEditionCapabilities.current
    val schedulePrefs = remember { context.getSharedPreferences("schedule_auth", Context.MODE_PRIVATE) }
    val clipboard = remember { context.getSystemService(ClipboardManager::class.java) }
    val uiState by repository.observeUiState().collectAsState()
    var backupText by remember { mutableStateOf("") }
    var backupStatus by remember { mutableStateOf("") }
    val accountSummary = remember(schedulePrefs, uiState, palette) {
        buildMoreAccountSummary(
            schedulePrefs = schedulePrefs,
            uiState = uiState,
            palette = palette,
        )
    }
    val navigationContent = remember(
        palette,
        onOpenCampusServices,
        onOpenCalculator,
        onOpenCourseNotes,
        onOpenNotificationPreferences,
        onOpenLearningDashboard,
        onOpenExportCenter,
        onOpenPreferences,
        onOpenVocab,
        onOpenTodayLearning,
        onOpenDailyReport,
        onOpenClassroom,
        onOpenTeacher,
        onOpenSettings,
        capabilities,
    ) {
        buildMoreNavigationContent(
            palette = palette,
            onOpenCampusServices = onOpenCampusServices,
            onOpenCalculator = onOpenCalculator,
            onOpenCourseNotes = onOpenCourseNotes,
            onOpenNotificationPreferences = onOpenNotificationPreferences,
            onOpenLearningDashboard = onOpenLearningDashboard,
            onOpenExportCenter = onOpenExportCenter,
            onOpenPreferences = onOpenPreferences,
            onOpenVocab = onOpenVocab,
            onOpenTodayLearning = onOpenTodayLearning,
            onOpenDailyReport = onOpenDailyReport,
            onOpenClassroom = onOpenClassroom,
            onOpenTeacher = onOpenTeacher,
            onOpenSettings = onOpenSettings,
            capabilities = capabilities,
        )
    }
    val densityPreset = LocalUiDensityPreset.current
    val scrollState = rememberLazyListState()
    val scrollOffset by remember { derivedStateOf { scrollState.firstVisibleItemScrollOffset } }
    val scrollIndex by remember { derivedStateOf { scrollState.firstVisibleItemIndex } }
    val headerCollapseFraction by remember {
        derivedStateOf {
            if (scrollIndex > 0) 1f
            else (scrollOffset / 200f).coerceIn(0f, 1f)
        }
    }
    val headerHeight = 72.dp * densityPreset.scale

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = scrollState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp * densityPreset.scale,
                end = 18.dp * densityPreset.scale,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + headerHeight,
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 110.dp * densityPreset.scale,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp * densityPreset.scale),
        ) {
            if (capabilities.canShowAcademic) {
                item {
                    MoreAccountCard(summary = accountSummary, onClick = onOpenAcademicAccount)
                }
            }
            item {
                MoreNavigationSections(
                    domainEntries = navigationContent.domainEntries,
                    toolEntries = navigationContent.toolEntries,
                )
            }
            item {
                GlassCard {
                    Text("本地备份与恢复", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("恢复会覆盖当前本地数据。", style = MaterialTheme.typography.bodyMedium, color = palette.softText)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ActionPill("复制备份", PoxiaoThemeState.palette.primary) {
                            val result = copyLocalBackupPayload(context, clipboard)
                            backupText = result.text
                            backupStatus = result.status
                        }
                        ActionPill("从剪贴板粘贴", PoxiaoThemeState.palette.backgroundTop) {
                            val result = pasteLocalBackupPayload(context, clipboard)
                            backupText = result.text
                            backupStatus = result.status
                        }
                        ActionPill("执行恢复", PoxiaoThemeState.palette.islandEnd) {
                            backupStatus = restoreLocalBackup(context, backupText)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LiquidGlassTextField(
                        value = backupText,
                        onValueChange = { backupText = it },
                        label = { Text("备份文本", color = palette.softText) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 5,
                        maxLines = 9,
                    )
                    if (backupStatus.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(backupStatus, style = MaterialTheme.typography.bodyMedium, color = palette.softText)
                    }
                }
            }
            item {
                VersionFooter(capabilities = capabilities, active = active)
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = (20.dp * densityPreset.scale) * (1f - headerCollapseFraction))
                .padding(horizontal = 18.dp * densityPreset.scale)
                .background(palette.card)
                .height(headerHeight),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(
                "我的",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.ink.copy(alpha = 1f - headerCollapseFraction * 0.2f),
                modifier = Modifier.padding(start = 48.dp * densityPreset.scale),
            )
        }
    }
}

@Composable
private fun VersionFooter(
    capabilities: EditionCapabilities,
    active: Boolean = true,
) {
    val palette = PoxiaoThemeState.palette
    
    // Render Core：读取动态模式
    val motionMode = LocalMotionMode.current
    val canAnimate = active && motionMode.allowInfiniteAnimations
    
    // 性能止血（v1.29.0 Lens 阶段 B）+ Render Core 集成（阶段 C）：
    // 用 Animatable + LaunchedEffect 替代 rememberInfiniteTransition。
    // 动画仅在 canAnimate（active && motionMode.allowInfiniteAnimations）时启动。
    val badgeAnimatable = remember { Animatable(0.8f) }
    
    LaunchedEffect(canAnimate) {
        if (canAnimate) {
            while (isActive) {
                badgeAnimatable.animateTo(1.0f, tween(1500, easing = LinearEasing))
                badgeAnimatable.animateTo(0.6f, tween(1500, easing = LinearEasing))
            }
        } else {
            badgeAnimatable.snapTo(0.8f)
        }
    }
    val badgeAlpha = badgeAnimatable.value
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "南工破晓 · ${capabilities.editionLabel}",
            style = MaterialTheme.typography.titleMedium,
            color = palette.ink.copy(alpha = 0.7f)
        )
        Text(
            text = "Version 1.21.1 (Fuse · Workflow Entry Polish)",
            style = MaterialTheme.typography.labelMedium,
            color = palette.softText.copy(alpha = 0.6f)
        )
        if (capabilities.edition == AppEdition.Hitsz) {
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = PoxiaoThemeState.palette.primary.copy(alpha = 0.1f * badgeAlpha),
                border = BorderStroke(0.5.dp, PoxiaoThemeState.palette.primary.copy(alpha = 0.2f * badgeAlpha))
            ) {
                Text(
                    text = "参赛主版本",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = PoxiaoThemeState.palette.primary
                )
            }
        }
    }
}
