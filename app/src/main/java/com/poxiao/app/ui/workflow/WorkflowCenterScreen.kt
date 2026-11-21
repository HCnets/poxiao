package com.poxiao.app.ui.workflow

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.poxiao.app.data.AppEvent
import com.poxiao.app.data.AppEventBus
import com.poxiao.app.data.AssistantSessionStore
import com.poxiao.app.notes.DocumentExportConfig
import com.poxiao.app.ui.nexus.AgentAlert
import com.poxiao.app.ui.nexus.AgentAlertLevel
import com.poxiao.app.ui.nexus.AgentBriefing
import com.poxiao.app.ui.nexus.AgentGoal
import com.poxiao.app.ui.nexus.AgentWeeklyReport
import com.poxiao.app.ui.nexus.ProactiveAgentStore
import com.poxiao.app.ui.nexus.StructuredActionPlan
import com.poxiao.app.ui.nexus.StructuredActionType
import com.poxiao.app.ui.orchestration.CrossDomainOrchestrationContext
import com.poxiao.app.ui.orchestration.CrossDomainOrchestrationCoordinator
import com.poxiao.app.ui.orchestration.OrchestrationResult
import com.poxiao.app.ui.reactor.ReactorMode
import com.poxiao.app.ui.reactor.ReactorPlanningEngine
import com.poxiao.app.ui.reactor.ReactorReplanReason
import com.poxiao.app.ui.reactor.ReactorStage
import com.poxiao.app.ui.reactor.ChangePropagator
import com.poxiao.app.ui.reactor.SnapshotChangeDomain
import com.poxiao.app.ui.reactor.SnapshotChangeEvent
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.ui.unified.UnifiedDomainSnapshot
import com.poxiao.app.ui.unified.UnifiedSnapshotLoader
import com.poxiao.app.campus.toEmptyClassroomSlots
import java.time.LocalDate
import java.time.ZoneId

/**
 * 工作流中心页面（指挥中心）：展示活跃工作流、历史记录、今日简报、风险预警、目标追踪、周报入口。
 *
 * v1.19.0: Continue / Skip / Retry 按钮接通真实执行链。
 * v1.20.0 Nexus: 增强为主动式 Agent 指挥中心，新增作战卡、风险预警、目标追踪、周报。
 * v1.21.0 Fuse: 数据来源统一为 UnifiedSnapshotLoader + UnifiedSummaryEngine。
 */
@Composable
internal fun WorkflowCenterScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenMap: () -> Unit = {},
    onOpenEmptyClassrooms: () -> Unit = {},
    onOpenCampusServices: () -> Unit = {},
    onOpenPomodoro: () -> Unit = {},
    onShowOrderFoodDialog: () -> Unit = {},
    onPromptChange: (String) -> Unit = {},
    onOpenTodoPage: () -> Unit = {},
    onOpenReviewPage: () -> Unit = {},
    onOpenVocabPage: () -> Unit = {},
    onOpenExportCenter: () -> Unit = {},
    snapshotProvider: com.poxiao.app.ui.unified.SnapshotProvider = UnifiedSnapshotLoader,
) {
    val context = LocalContext.current
    val store = remember { WorkflowExecutionStore.getInstance(context) }
    val nexusStore = remember { ProactiveAgentStore.getInstance(context) }
    val palette = PoxiaoThemeState.palette

    // 执行链所需的 prefs 和 store（仅用于 Continue/Skip/Retry 和行动卡执行）
    val todoPrefs = remember { context.getSharedPreferences("todo_board", Context.MODE_PRIVATE) }
    val focusPrefs = remember { context.getSharedPreferences("focus_bridge", Context.MODE_PRIVATE) }
    val assistantStore = remember { AssistantSessionStore(context) }

    // 刷新触发器
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var needsForceRefresh by remember { mutableStateOf(false) }
    fun requestRefresh() { needsForceRefresh = true; refreshTrigger++ }

    // ── 统一快照：所有摘要数据的唯一来源 ──
    // needsForceRefresh 作为 remember key，确保手动刷新绕过 TTL 缓存
    val snapshot: UnifiedDomainSnapshot = remember(refreshTrigger, needsForceRefresh) {
        snapshotProvider.load(context, forceRefresh = needsForceRefresh).also {
            needsForceRefresh = false
        }
    }

    var goals by remember { mutableStateOf(nexusStore.loadGoals()) }
    val weeklyReports = remember(refreshTrigger) { nexusStore.loadWeeklyReports() }
    var showWeeklyReport by remember { mutableStateOf(false) }

    // 自动刷新（首帧加载，不需要强制刷新）
    LaunchedEffect(Unit) { refreshTrigger++ }

    // 目标进度同步：基于统一快照计算真实值
    LaunchedEffect(refreshTrigger) {
        val currentGoals = nexusStore.loadGoals()
        var anyChanged = false
        val updatedGoals = currentGoals.map { goal ->
            val realValue = com.poxiao.app.ui.unified.UnifiedSummaryEngine.computeGoalCurrentValue(goal, snapshot)
            if (realValue != goal.currentValue) {
                anyChanged = true
                goal.copy(currentValue = realValue)
            } else {
                goal
            }
        }
        if (anyChanged) {
            nexusStore.saveGoals(updatedGoals)
            goals = updatedGoals
        }
    }

    // ── 标准信号：从快照派生，作为 Reactor 的信号级输入 ──
    val signals = remember(snapshot) {
        com.poxiao.app.ui.reactor.DomainSignalMapper.map(snapshot)
    }

    // ── Reactor 编排计划：通过信号链入口生成 ──
    val reactorPlan = remember(snapshot, goals, refreshTrigger) {
        ReactorPlanningEngine.generatePlanFromSignals(signals, snapshot, goals)
    }

    val briefing: AgentBriefing = reactorPlan.briefing
    val alerts: List<AgentAlert> = reactorPlan.alerts
    val reactorMode: ReactorMode = reactorPlan.mode
    val replanReasons: List<ReactorReplanReason> = reactorPlan.replanReasons

    // ── 共享状态：提升到 LazyColumn 之前，供多个 item 引用 ──
    val examPlan = remember(snapshot, refreshTrigger) {
        com.poxiao.app.ui.study.ExamBattlePlan.build(snapshot)
    }
    var emptyClassrooms by remember { mutableStateOf<List<com.poxiao.app.campus.EmptyClassroomSlot>>(emptyList()) }
    LaunchedEffect(Unit) {
        val authPrefs = context.getSharedPreferences("schedule_auth", Context.MODE_PRIVATE)
        val studentId = com.poxiao.app.security.SecurePrefs.getString(authPrefs, "student_id_secure", "student_id")
        val password = com.poxiao.app.security.SecurePrefs.getString(authPrefs, "password_secure", "password")
        if (studentId.isNotBlank() && password.isNotBlank()) {
            runCatching {
                val gateway = com.poxiao.app.campus.HitaAcademicGateway(studentId, password)
                gateway.getEmptyClassrooms("today")
            }.onSuccess { feedCards ->
                emptyClassrooms = feedCards.toEmptyClassroomSlots()
            }
        }
    }
    val campusSnapshot = remember(refreshTrigger, emptyClassrooms) {
        com.poxiao.app.campus.CampusIntelligenceAggregator.aggregate(
            intentHint = if (signals.campusSpace.hasFocusSuggestion) "focus" else null,
            emptyClassrooms = emptyClassrooms,
        )
    }
    val focusRecordPrefs = remember { context.getSharedPreferences("focus_records", Context.MODE_PRIVATE) }
    val achievementPrefs = remember { context.getSharedPreferences("achievements", Context.MODE_PRIVATE) }
    val gamificationPrefs = remember { context.getSharedPreferences("gamification", Context.MODE_PRIVATE) }
    val localTodoTasks = remember(refreshTrigger) { com.poxiao.app.ui.loadTodoTasks(todoPrefs) }
    val localFocusRecords = remember(refreshTrigger) { com.poxiao.app.ui.loadFocusRecords(focusRecordPrefs) }
    val achievementStore = remember { com.poxiao.app.ui.gamification.AchievementStore.getInstance(achievementPrefs) }
    val gamificationStore = remember { com.poxiao.app.ui.gamification.GamificationStore.getInstance(gamificationPrefs) }
    val executionStats = remember(localTodoTasks, localFocusRecords, refreshTrigger) {
        com.poxiao.app.ui.execution.ExecutionLoopStats.compute(
            todoTasks = localTodoTasks,
            focusRecords = localFocusRecords,
            achievementStore = achievementStore,
            gamificationStore = gamificationStore,
        )
    }
    val studyPrefs = remember { context.getSharedPreferences("study_sessions", Context.MODE_PRIVATE) }
    val noteStore = remember { com.poxiao.app.notes.CourseNoteStore(context) }
    val recentNotes: List<com.poxiao.app.notes.CourseNote> = remember(refreshTrigger) {
        noteStore.loadNotes().sortedByDescending { it.updatedAt }.take(10)
    }
    var dailyReportGenerated by remember { mutableStateOf(false) }
    var pendingDocTitle by remember { mutableStateOf<String?>(null) }
    var pendingDocContent by remember { mutableStateOf("") }
    var orchestrationResult by remember { mutableStateOf<OrchestrationResult?>(null) }
    LaunchedEffect(Unit) {
        AppEventBus.events.collect { event ->
            if (event is AppEvent.DocumentGenerated && pendingDocTitle != null &&
                event.title.startsWith(pendingDocTitle!!)
            ) {
                val exportPrefs = context.getSharedPreferences("export_center_prefs", Context.MODE_PRIVATE)
                val historyRaw = exportPrefs.getString("history_v1", "").orEmpty()
                val historyArray = if (historyRaw.isNotBlank()) {
                    runCatching { org.json.JSONArray(historyRaw) }.getOrDefault(org.json.JSONArray())
                } else {
                    org.json.JSONArray()
                }
                val newEntry = org.json.JSONObject().apply {
                    put("bundleName", "学习数据摘要")
                    put("action", "生成文档")
                    put("templateName", "简报版")
                    put("rangeName", "仅今天")
                    put("target", "全部")
                    put("createdAt", System.currentTimeMillis())
                    if (pendingDocContent.isNotBlank()) put("content", pendingDocContent)
                }
                val merged = org.json.JSONArray()
                merged.put(newEntry)
                for (i in 0 until minOf(historyArray.length(), 7)) {
                    merged.put(historyArray.get(i))
                }
                exportPrefs.edit().putString("history_v1", merged.toString()).apply()
                dailyReportGenerated = true
                pendingDocTitle = null
                pendingDocContent = ""
            }
        }
    }

    Column(modifier = modifier) {
        // ── 顶部栏 ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.ink)
            }
            Text(
                "指挥中心",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { requestRefresh() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = palette.ink)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            // ── Reactor 模式指示器 ──
            item(key = "reactor_badge") {
                ReactorModeBadge(mode = reactorMode)
                Spacer(modifier = Modifier.height(8.dp))
            }

            // ── 重排原因（仅在 Replan/Fallback/Sprint 模式显示）──
            if (replanReasons.isNotEmpty() && reactorMode != ReactorMode.Normal) {
                item(key = "replan_reasons") {
                    ReplanReasonsSection(reasons = replanReasons)
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // ── 今日作战卡 ──
            item(key = "briefing") {
                BriefingCard(briefing = briefing)
                Spacer(modifier = Modifier.height(16.dp))
            }

            // ── 考试作战板（v1.30.0 Apex SB-02）──
            item(key = "exam_battle") {
                ExamBattleCard(
                plan = examPlan,
                context = context,
                refreshTrigger = refreshTrigger,
                todoPrefs = todoPrefs,
                focusPrefs = focusPrefs,
                assistantStore = assistantStore,
                onOpenReview = onOpenReviewPage,
                onOpenTodo = onOpenTodoPage,
                onOpenPomodoro = onOpenPomodoro,
                onRefresh = { requestRefresh() },
            )
            Spacer(modifier = Modifier.height(16.dp))
                }

            // ── 校园空间建议卡（v1.30.0 Apex CI-04）──
            item(key = "campus_suggestion") {
            CampusSuggestionCard(
                snapshot = campusSnapshot,
                context = context,
                todoPrefs = todoPrefs,
                focusPrefs = focusPrefs,
                assistantStore = assistantStore,
                onOpenMap = onOpenMap,
                onOpenEmptyClassrooms = onOpenEmptyClassrooms,
                onOpenServices = onOpenCampusServices,
                onOpenPomodoro = onOpenPomodoro,
                onRefresh = { requestRefresh() },
            )
            Spacer(modifier = Modifier.height(16.dp))
                }

            // ── 风险预警区 ──
            if (alerts.isNotEmpty()) {
                item(key = "risk_alerts") {
                    AlertsSection(
                    alerts = alerts,
                    onNavigate = { targetPage ->
                        when (targetPage) {
                            "TodoScreen" -> onOpenTodoPage()
                            "PomodoroScreen" -> onOpenPomodoro()
                            "ReviewPlannerScreen" -> onOpenReviewPage()
                        }
                    },
                )
                Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // ── 今日作战序列 ──
            if (reactorPlan.stages.isNotEmpty()) {
                item(key = "reactor_stages") {
                    ReactorStagesSection(
                    stages = reactorPlan.stages,
                    onExecute = { stage ->
                        executeActionPlan(
                            plan = stage.actionPlan,
                            context = context,
                            todoPrefs = todoPrefs,
                            focusPrefs = focusPrefs,
                            assistantStore = assistantStore,
                            onOpenMap = onOpenMap,
                            onOpenPomodoro = onOpenPomodoro,
                            onShowOrderFoodDialog = onShowOrderFoodDialog,
                            onPromptChange = onPromptChange,
                            onOpenTodoPage = onOpenTodoPage,
                            onOpenReviewPage = onOpenReviewPage,
                            onOpenVocabPage = onOpenVocabPage,
                            onRefresh = { requestRefresh() },
                        )
                    },
                )
                Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // ── 目标追踪区 ──
            item(key = "goals") {
                GoalsSection(goals = goals)
                Spacer(modifier = Modifier.height(16.dp))
            }

            // ── 执行复盘区（v1.30.0 Apex EL-05）──
            item(key = "execution_review") {
                ExecutionLoopReviewCard(stats = executionStats)
                Spacer(modifier = Modifier.height(8.dp))
            }

            // ── 学术输出区（v1.30.0 Apex AO-01 ~ AO-04）──
            item(key = "academic_output") {
                com.poxiao.app.ui.GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    com.poxiao.app.ui.theme.PoxiaoThemeState.palette.let { palette ->
                        Text(
                            "学术产出",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.ink,
                            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            com.poxiao.app.ui.ActionPill("生成学习日报", palette.primary, onClick = {
                                val config = DocumentExportConfig.dailyReport()
                                val today = LocalDate.now()
                                val todayStart = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                val todaySessions = com.poxiao.app.ui.study.loadStudySessions(studyPrefs)
                                    .filter { it.createdAt >= todayStart }
                                val report = com.poxiao.app.reports.AcademicOutputAssembler.assembleDailyReport(
                                    stats = executionStats,
                                    studySessions = todaySessions,
                                    recentNotes = recentNotes,
                                    reviewItems = snapshot.reviewItems,
                                    pressureEvents = snapshot.scheduleEvents,
                                )
                                val actionTitle = "${config.title}_$today"
                                val action = com.poxiao.app.ui.workflow.CanonicalAction.GenerateDocument(
                                    id = "academic_daily_${System.currentTimeMillis()}",
                                    title = actionTitle,
                                    type = "Word",
                                    content = report,
                                )
                                pendingDocTitle = actionTitle
                                pendingDocContent = report
                                com.poxiao.app.ui.workflow.WorkflowActionBridge.executeCanonicalAction(
                                    action = action, context = context, todoPrefs = todoPrefs, focusPrefs = focusPrefs,
                                    assistantStore = assistantStore,
                                    onOpenMap = {}, onOpenPomodoro = {}, onShowOrderFoodDialog = {},
                                    onPromptChange = {},
                                )
                                requestRefresh()
                            })
                        }
                        if (dailyReportGenerated) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                com.poxiao.app.ui.ActionPill("查看导出记录", palette.secondary, onClick = {
                                    onOpenExportCenter()
                                })
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // ── 跨域编排区 ──
            item(key = "orchestration") {
                com.poxiao.app.ui.GlassCard(
                modifier = Modifier.fillMaxWidth(),
            ) {
                com.poxiao.app.ui.theme.PoxiaoThemeState.palette.let { palette ->
                    Text(
                        "跨域编排",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        com.poxiao.app.ui.ActionPill("执行跨域编排", palette.primary, onClick = {
                            // 与"生成学习日报"统一口径：实时计算当日学习会话
                            val today = LocalDate.now()
                            val todayStart = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            val todaySessions = com.poxiao.app.ui.study.loadStudySessions(studyPrefs)
                                .filter { it.createdAt >= todayStart }
                            val hasAcademicNeed = signals.reviewPressure.isActive ||
                                signals.todoBacklog.isActive ||
                                todaySessions.isNotEmpty() ||
                                (executionStats != null && executionStats.totalFocusMinutes > 0)
                            val academicContent = if (hasAcademicNeed) {
                                runCatching {
                                    com.poxiao.app.reports.AcademicOutputAssembler.assembleDailyReport(
                                        stats = executionStats,
                                        studySessions = todaySessions,
                                        recentNotes = recentNotes,
                                        reviewItems = snapshot.reviewItems,
                                        pressureEvents = snapshot.scheduleEvents,
                                    )
                                }.getOrNull()
                            } else null
                            val ctx = CrossDomainOrchestrationContext.of(
                                signals = signals,
                                reactorPlan = reactorPlan,
                                executionStats = executionStats,
                                goals = goals,
                                briefing = briefing,
                                campusSnapshot = campusSnapshot,
                                academicReportContent = academicContent,
                            )
                            val actionPlans = CrossDomainOrchestrationCoordinator.assembleActionPlans(ctx)
                            val result = CrossDomainOrchestrationCoordinator.execute(
                                context = ctx,
                                plans = actionPlans,
                                androidContext = context,
                                todoPrefs = todoPrefs,
                                focusPrefs = focusPrefs,
                                assistantStore = assistantStore,
                                onOpenPomodoro = { onOpenPomodoro() },
                            )
                            orchestrationResult = result
                            requestRefresh()
                        })
                    }
                    // 编排结果：导航型建议供用户选择，执行型按真实成败展示
                    orchestrationResult?.let { result ->
                        if (result.allPlans.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "📊 ${result.summaryText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.ink.copy(alpha = 0.7f),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                            )
                            // 已执行型计划——按真实结果渲染（✓ 成功 / ✗ 失败）
                            val navActionTypes = setOf(
                                StructuredActionType.OpenTodoPage, StructuredActionType.OpenReviewPage,
                                StructuredActionType.OpenVocabPage, StructuredActionType.OpenWorkflow,
                                StructuredActionType.OpenMap, StructuredActionType.OpenEmptyClassroom,
                                StructuredActionType.OpenServices, StructuredActionType.OpenExportCenter,
                            )
                            val failedPlanIdsSet = result.failedPlanIds.toSet()
                            result.allPlans.filter { it.actionType !in navActionTypes }.forEach { plan ->
                                val isFailed = plan.id in failedPlanIdsSet
                                Text(
                                    "${if (isFailed) "✗" else "✓"} ${plan.actionType.label}：${plan.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isFailed) MaterialTheme.colorScheme.error else palette.ink.copy(alpha = 0.65f),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 1.dp),
                                )
                            }
                            // 导航型计划——作为待用户选择的建议列表展示，点击后跳转
                            result.navigationPlans.forEach { plan ->
                                Text(
                                    "→ ${plan.actionType.label}：${plan.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.primary,
                                    modifier = Modifier
                                        .clickable {
                                            when (plan.actionType) {
                                                StructuredActionType.OpenTodoPage -> onOpenTodoPage()
                                                StructuredActionType.OpenReviewPage -> onOpenReviewPage()
                                                StructuredActionType.OpenVocabPage -> onOpenVocabPage()
                                                StructuredActionType.OpenWorkflow -> { /* 已在指挥中心 */ }
                                                StructuredActionType.OpenMap -> onOpenMap()
                                                StructuredActionType.OpenEmptyClassroom -> onOpenEmptyClassrooms()
                                                StructuredActionType.OpenServices -> onOpenCampusServices()
                                                StructuredActionType.OpenExportCenter -> onOpenExportCenter()
                                                else -> {}
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 1.dp),
                                )
                            }
                            if (result.allPlans.size > 6) {
                                Text(
                                    "… 等 ${result.allPlans.size} 项行动",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.ink.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            }

            // ── 周报入口 ──
            item(key = "weekly_report") {
                WeeklyReportEntry(
                    latestReport = weeklyReports.firstOrNull(),
                    onViewReport = { showWeeklyReport = !showWeeklyReport },
                    onGenerateReport = {
                        val report = com.poxiao.app.ui.unified.UnifiedSummaryEngine.buildWeeklyReport(snapshot, alerts)
                        nexusStore.saveWeeklyReport(report)
                        requestRefresh()
                        showWeeklyReport = true
                    },
                )
            }

            if (showWeeklyReport && weeklyReports.isNotEmpty()) {
                item(key = "weekly_report_card") {
                    Spacer(modifier = Modifier.height(8.dp))
                    WeeklyReportCard(report = weeklyReports.first())
                }
            }

            item(key = "weekly_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }

            // ── 活跃工作流 ──
            if (store.activeWorkflows.isNotEmpty()) {
                item(key = "active_workflows_title") {
                    Text(
                        "执行中工作流",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                itemsIndexed(store.activeWorkflows, key = { i, wf -> "active_wf_${wf.workflowId}" }) { _, wf ->
                    WorkflowCard(
                        workflow = wf,
                        onStepAction = { stepId, action ->
                            handleStepAction(
                                action = action,
                                workflowId = wf.workflowId,
                                store = store,
                                context = context,
                                todoPrefs = todoPrefs,
                                focusPrefs = focusPrefs,
                                assistantStore = assistantStore,
                                onOpenMap = onOpenMap,
                                onOpenPomodoro = onOpenPomodoro,
                                onShowOrderFoodDialog = onShowOrderFoodDialog,
                                onPromptChange = onPromptChange,
                            )
                            requestRefresh()
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // ── 历史工作流 ──
            if (store.historyWorkflows.isNotEmpty()) {
                item(key = "history_workflows_title") {
                    Text(
                        "历史记录",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                itemsIndexed(store.historyWorkflows.take(10), key = { i, wf -> "history_wf_${wf.workflowId}" }) { _, wf ->
                    WorkflowCard(
                        workflow = wf,
                        isHistory = true,
                        onStepAction = { _, _ -> },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // ── 空状态 ──
            if (store.activeWorkflows.isEmpty() && store.historyWorkflows.isEmpty() && alerts.isEmpty()) {
                item(key = "empty_state") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = palette.ink.copy(alpha = 0.24f),
                                modifier = Modifier.height(48.dp).width(48.dp),
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "指挥中心就绪",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.ink.copy(alpha = 0.48f),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "向智能体提出复杂目标时，系统会自动识别并组织为工作流",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.ink.copy(alpha = 0.36f),
                            )
                        }
                    }
                }
            }

            // ── 底部留白 ──
            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

// ── 行动卡执行桥接 ────────────────────────────────────────────────

private fun executeActionPlan(
    plan: StructuredActionPlan,
    context: Context,
    todoPrefs: SharedPreferences,
    focusPrefs: SharedPreferences,
    assistantStore: AssistantSessionStore,
    onOpenMap: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onShowOrderFoodDialog: () -> Unit,
    onPromptChange: (String) -> Unit,
    onOpenTodoPage: () -> Unit,
    onOpenReviewPage: () -> Unit,
    onOpenVocabPage: () -> Unit,
    onOpenEmptyClassrooms: () -> Unit = {},
    onOpenCampusServices: () -> Unit = {},
    onOpenExportCenter: () -> Unit = {},
    onRefresh: () -> Unit,
) {
    when (plan.actionType) {
        StructuredActionType.CreateTodo -> {
            val title = plan.payload["title"] ?: plan.description
            val priority = plan.payload["priority"] ?: "Medium"
            val action = CanonicalAction.CreateTodo(id = plan.id, title = title, priority = priority)
            WorkflowActionBridge.executeCanonicalAction(
                action = action, context = context, todoPrefs = todoPrefs, focusPrefs = focusPrefs,
                assistantStore = assistantStore, onOpenMap = onOpenMap, onOpenPomodoro = onOpenPomodoro,
                onShowOrderFoodDialog = onShowOrderFoodDialog, onPromptChange = onPromptChange,
            )
            onRefresh()
        }
        StructuredActionType.StartFocus -> {
            val duration = plan.payload["duration"]?.toIntOrNull() ?: 25
            val task = plan.payload["task"] ?: "日常专注"
            val action = CanonicalAction.StartFocus(id = plan.id, duration = duration, task = task)
            WorkflowActionBridge.executeCanonicalAction(
                action = action, context = context, todoPrefs = todoPrefs, focusPrefs = focusPrefs,
                assistantStore = assistantStore, onOpenMap = onOpenMap, onOpenPomodoro = onOpenPomodoro,
                onShowOrderFoodDialog = onShowOrderFoodDialog, onPromptChange = onPromptChange,
            )
            onRefresh()
        }
        StructuredActionType.GenerateDocument -> {
            val title = plan.payload["title"] ?: plan.description
            val type = plan.payload["type"] ?: "Word"
            val content = plan.payload["content"] ?: ""
            val action = CanonicalAction.GenerateDocument(id = plan.id, title = title, type = type, content = content)
            WorkflowActionBridge.executeCanonicalAction(
                action = action, context = context, todoPrefs = todoPrefs, focusPrefs = focusPrefs,
                assistantStore = assistantStore, onOpenMap = onOpenMap, onOpenPomodoro = onOpenPomodoro,
                onShowOrderFoodDialog = onShowOrderFoodDialog, onPromptChange = onPromptChange,
            )
            onRefresh()
        }
        StructuredActionType.OpenTodoPage -> onOpenTodoPage()
        StructuredActionType.OpenReviewPage -> onOpenReviewPage()
        StructuredActionType.OpenVocabPage -> onOpenVocabPage()
        StructuredActionType.OpenWorkflow -> { /* 已在指挥中心 */ }
        StructuredActionType.OpenMap -> onOpenMap()
        StructuredActionType.OpenEmptyClassroom -> onOpenEmptyClassrooms()
        StructuredActionType.OpenServices -> onOpenCampusServices()
        StructuredActionType.OpenExportCenter -> onOpenExportCenter()
    }
}

// ── 简报卡 ────────────────────────────────────────────────────────

@Composable
private fun BriefingCard(briefing: AgentBriefing) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.primary.copy(alpha = 0.06f),
        border = BorderStroke(0.5.dp, palette.primary.copy(alpha = 0.15f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "今日作战卡 · ${briefing.date}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.ink,
            )
            Spacer(modifier = Modifier.height(12.dp))
            BriefingRow(label = "待办", text = briefing.todoSummary)
            BriefingRow(label = "专注", text = briefing.focusSummary)
            BriefingRow(label = "复习", text = briefing.reviewSummary)
            BriefingRow(label = "工作流", text = briefing.workflowSummary)
            // v1.26.0：轻量变化摘要感知（空值不显示）
            briefing.lastChangeSummary?.takeIf { it.isNotBlank() }?.let { changeText ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "📡 $changeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.ink.copy(alpha = 0.5f),
                )
            }
            if (briefing.suggestions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                briefing.suggestions.forEach { suggestion ->
                    Text("• $suggestion", style = MaterialTheme.typography.bodySmall, color = palette.primary)
                }
            }
        }
    }
}

@Composable
private fun BriefingRow(label: String, text: String) {
    val palette = PoxiaoThemeState.palette
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text("$label：", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = palette.ink.copy(alpha = 0.6f))
        Text(text, style = MaterialTheme.typography.bodySmall, color = palette.ink)
    }
}

// ── 风险预警区 ────────────────────────────────────────────────────

@Composable
private fun AlertsSection(alerts: List<AgentAlert>, onNavigate: (String) -> Unit) {
    val palette = PoxiaoThemeState.palette
    Column {
        Text("风险预警", style = MaterialTheme.typography.titleMedium, color = palette.ink)
        Spacer(modifier = Modifier.height(8.dp))
        alerts.forEach { alert ->
            AlertCard(alert = alert, onNavigate = onNavigate)
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AlertCard(alert: AgentAlert, onNavigate: (String) -> Unit) {
    val palette = PoxiaoThemeState.palette
    val levelColor = when (alert.level) {
        AgentAlertLevel.Warning -> Color(0xFFFF9800)
        AgentAlertLevel.Critical -> Color(0xFFE53935)
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = levelColor.copy(alpha = 0.06f),
        border = BorderStroke(0.5.dp, levelColor.copy(alpha = 0.2f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Warning, contentDescription = null, tint = levelColor, modifier = Modifier.height(20.dp).width(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(alert.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = palette.ink)
                Text(alert.description, style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.7f))
                if (alert.suggestedAction != null) {
                    Text("建议：${alert.suggestedAction}", style = MaterialTheme.typography.labelSmall, color = levelColor)
                }
            }
            if (alert.targetPage != null) {
                IconButton(onClick = { onNavigate(alert.targetPage) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "前往", tint = palette.primary, modifier = Modifier.height(18.dp).width(18.dp))
                }
            }
        }
    }
}

// ── 目标追踪区 ────────────────────────────────────────────────────

@Composable
private fun GoalsSection(goals: List<AgentGoal>) {
    val palette = PoxiaoThemeState.palette
    Column {
        Text("目标追踪", style = MaterialTheme.typography.titleMedium, color = palette.ink)
        Spacer(modifier = Modifier.height(8.dp))
        goals.forEach { goal ->
            GoalRow(goal = goal)
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun GoalRow(goal: AgentGoal) {
    val palette = PoxiaoThemeState.palette
    val progressColor = if (goal.isAchieved) Color(0xFF4CAF50) else palette.primary
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.card.copy(alpha = 0.48f),
        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.15f)),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(goal.title, style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                Text("${goal.currentValue}/${goal.targetValue} ${goal.unit}", style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.6f))
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { goal.progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = progressColor,
                trackColor = progressColor.copy(alpha = 0.12f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(goal.deviationLabel, style = MaterialTheme.typography.labelSmall, color = if (goal.isAchieved) Color(0xFF4CAF50) else palette.ink.copy(alpha = 0.5f))
        }
    }
}

// ── 周报入口 ──────────────────────────────────────────────────────

@Composable
private fun WeeklyReportEntry(
    latestReport: AgentWeeklyReport?,
    onViewReport: () -> Unit,
    onGenerateReport: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.card.copy(alpha = 0.48f),
        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.15f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("周报摘要", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = palette.ink)
                if (latestReport != null) {
                    Text(latestReport.weekLabel, style = MaterialTheme.typography.labelSmall, color = palette.ink.copy(alpha = 0.5f))
                } else {
                    Text("暂无周报，点击右侧按钮生成", style = MaterialTheme.typography.labelSmall, color = palette.ink.copy(alpha = 0.5f))
                }
            }
            if (latestReport != null) {
                Text("${latestReport.totalCompletedTodos} 待办 · ${latestReport.totalFocusMinutes} 分钟", style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onViewReport) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "展开周报", tint = palette.ink.copy(alpha = 0.3f), modifier = Modifier.height(16.dp).width(16.dp))
                }
            }
            IconButton(onClick = onGenerateReport) {
                Icon(Icons.Rounded.Refresh, contentDescription = "生成本周周报", tint = palette.primary, modifier = Modifier.height(18.dp).width(18.dp))
            }
        }
    }
}

// ── 周报详情卡 ────────────────────────────────────────────────────

@Composable
private fun WeeklyReportCard(report: AgentWeeklyReport) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.card.copy(alpha = 0.48f),
        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.15f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("周报 · ${report.weekLabel}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.ink)
            Spacer(modifier = Modifier.height(12.dp))
            ReportRow(label = "累计完成待办", value = "${report.totalCompletedTodos} 项")
            ReportRow(label = "本周专注时长", value = "${report.totalFocusMinutes} 分钟")
            ReportRow(label = "本周完成工作流", value = "${report.completedWorkflows} 个")
            ReportRow(label = "累计已学单词", value = "${report.vocabWordsReviewed} 词")
            if (report.risks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("风险提示", style = MaterialTheme.typography.labelMedium, color = Color(0xFFE53935))
                report.risks.forEach { risk ->
                    Text("• ${risk.title}: ${risk.description}", style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.7f))
                }
            }
            if (report.nextWeekSuggestions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("下周建议", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                report.nextWeekSuggestions.forEach { suggestion ->
                    Text("• $suggestion", style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun ReportRow(label: String, value: String) {
    val palette = PoxiaoThemeState.palette
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.6f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = palette.ink)
    }
}

// ── 工作流处理 ────────────────────────────────────────────────────

private fun handleStepAction(
    action: StepAction,
    workflowId: String,
    store: WorkflowExecutionStore,
    context: Context,
    todoPrefs: SharedPreferences,
    focusPrefs: SharedPreferences,
    assistantStore: AssistantSessionStore,
    onOpenMap: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onShowOrderFoodDialog: () -> Unit,
    onPromptChange: (String) -> Unit,
) {
    val workflowTitle = store.activeWorkflows.firstOrNull { it.workflowId == workflowId }?.intent?.title ?: ""
    when (action) {
        StepAction.Continue -> {
            store.executeCurrentStep(
                workflowId = workflowId, context = context, todoPrefs = todoPrefs, focusPrefs = focusPrefs,
                assistantStore = assistantStore, onOpenMap = onOpenMap, onOpenPomodoro = onOpenPomodoro,
                onShowOrderFoodDialog = onShowOrderFoodDialog, onPromptChange = onPromptChange,
            )
            // v1.26.0 Flux：工作流步骤执行后传播变化
            ChangePropagator.propagate(context, SnapshotChangeEvent(
                domain = SnapshotChangeDomain.Workflow,
                occurredAt = System.currentTimeMillis(),
                description = "工作流步骤推进：$workflowTitle",
            ))
        }
        StepAction.Skip -> {
            store.skipCurrentStep(workflowId)
            // v1.26.0 Flux：工作流步骤跳过后传播变化
            ChangePropagator.propagate(context, SnapshotChangeEvent(
                domain = SnapshotChangeDomain.Workflow,
                occurredAt = System.currentTimeMillis(),
                description = "工作流步骤跳过：$workflowTitle",
            ))
        }
        StepAction.Retry -> {
            store.retryCurrentStep(
                workflowId = workflowId, context = context, todoPrefs = todoPrefs, focusPrefs = focusPrefs,
                assistantStore = assistantStore, onOpenMap = onOpenMap, onOpenPomodoro = onOpenPomodoro,
                onShowOrderFoodDialog = onShowOrderFoodDialog, onPromptChange = onPromptChange,
            )
            // v1.26.0 Flux：工作流步骤重试后传播变化
            ChangePropagator.propagate(context, SnapshotChangeEvent(
                domain = SnapshotChangeDomain.Workflow,
                occurredAt = System.currentTimeMillis(),
                description = "工作流步骤重试：$workflowTitle",
            ))
        }
    }
}

// ── Workflow Card ─────────────────────────────────────────────────

@Composable
private fun WorkflowCard(workflow: WorkflowExecution, isHistory: Boolean = false, onStepAction: (stepId: String, StepAction) -> Unit) {
    val palette = PoxiaoThemeState.palette
    val statusColor = when (workflow.status) {
        WorkflowStatus.Completed -> Color(0xFF4CAF50)
        WorkflowStatus.Failed -> Color(0xFFE53935)
        WorkflowStatus.Running -> palette.primary
        WorkflowStatus.Pending -> palette.ink.copy(alpha = 0.4f)
        WorkflowStatus.Skipped -> palette.ink.copy(alpha = 0.3f)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.card.copy(alpha = 0.48f),
        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.18f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(workflow.intent.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.ink)
                    if (workflow.intent.templateType != null) {
                        Text(workflow.intent.templateType.label, style = MaterialTheme.typography.labelSmall, color = palette.primary)
                    }
                }
                StatusBadge(workflow.status)
            }
            if (!isHistory) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(progress = { workflow.progress }, modifier = Modifier.fillMaxWidth().height(4.dp), color = statusColor, trackColor = statusColor.copy(alpha = 0.12f))
                Spacer(modifier = Modifier.height(4.dp))
                Text("步骤 ${workflow.currentStepIndex + 1} / ${workflow.steps.size}", style = MaterialTheme.typography.labelSmall, color = palette.ink.copy(alpha = 0.5f))
            }
            Spacer(modifier = Modifier.height(12.dp))
            workflow.steps.forEachIndexed { index, step ->
                StepRow(step = step, index = index, isCurrent = index == workflow.currentStepIndex && !isHistory, onAction = { action -> onStepAction(step.id, action) })
                if (index < workflow.steps.lastIndex) { Spacer(modifier = Modifier.height(6.dp)) }
            }
            if (!isHistory && !workflow.isTerminal) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("继续", Icons.Rounded.PlayArrow, palette.primary) { onStepAction(workflow.currentStep?.id ?: "", StepAction.Continue) }
                    ActionButton("跳过", Icons.Rounded.SkipNext, palette.ink.copy(alpha = 0.5f)) { onStepAction(workflow.currentStep?.id ?: "", StepAction.Skip) }
                    ActionButton("重试", Icons.Rounded.Refresh, palette.ink.copy(alpha = 0.5f)) { onStepAction(workflow.currentStep?.id ?: "", StepAction.Retry) }
                }
            }
        }
    }
}

// ── Step Row ──────────────────────────────────────────────────────

@Composable
private fun StepRow(step: WorkflowStep, index: Int, isCurrent: Boolean, onAction: (StepAction) -> Unit) {
    val palette = PoxiaoThemeState.palette
    val statusIcon = when (step.status) {
        WorkflowStatus.Completed -> Icons.Rounded.CheckCircle
        WorkflowStatus.Failed -> Icons.Rounded.Refresh
        WorkflowStatus.Running -> Icons.Rounded.PlayArrow
        else -> null
    }
    val statusColor = when (step.status) {
        WorkflowStatus.Completed -> Color(0xFF4CAF50)
        WorkflowStatus.Failed -> Color(0xFFE53935)
        WorkflowStatus.Running -> palette.primary
        WorkflowStatus.Pending -> palette.ink.copy(alpha = 0.3f)
        WorkflowStatus.Skipped -> palette.ink.copy(alpha = 0.2f)
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (statusIcon != null) {
            Icon(statusIcon, contentDescription = step.status.name, tint = statusColor, modifier = Modifier.height(18.dp).width(18.dp))
        } else {
            Surface(shape = RoundedCornerShape(9.dp), color = if (isCurrent) palette.primary.copy(alpha = 0.15f) else palette.ink.copy(alpha = 0.06f), modifier = Modifier.height(18.dp).width(18.dp)) {
                Box(contentAlignment = Alignment.Center) { Text("${index + 1}", style = MaterialTheme.typography.labelSmall, color = if (isCurrent) palette.primary else palette.ink.copy(alpha = 0.4f)) }
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(step.title, style = MaterialTheme.typography.bodyMedium, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal, color = if (isCurrent) palette.ink else palette.ink.copy(alpha = 0.7f))
            if (step.resultPreview != null) { Text(step.resultPreview, style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.5f)) }
        }
        if (step.status == WorkflowStatus.Running) { Text("执行中", style = MaterialTheme.typography.labelSmall, color = palette.primary) }
    }
}

// ── Status Badge ──────────────────────────────────────────────────

@Composable
private fun StatusBadge(status: WorkflowStatus) {
    val palette = PoxiaoThemeState.palette
    val (text, color) = when (status) {
        WorkflowStatus.Pending -> "等待中" to palette.ink.copy(alpha = 0.4f)
        WorkflowStatus.Running -> "执行中" to palette.primary
        WorkflowStatus.Completed -> "已完成" to Color(0xFF4CAF50)
        WorkflowStatus.Failed -> "失败" to Color(0xFFE53935)
        WorkflowStatus.Skipped -> "已跳过" to palette.ink.copy(alpha = 0.3f)
    }
    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.12f)) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

// ── Action Button ─────────────────────────────────────────────────

@Composable
private fun ActionButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(10.dp), color = color.copy(alpha = 0.1f)) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = text, tint = color, modifier = Modifier.height(14.dp).width(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}

// ── Reactor 模式指示器 ────────────────────────────────────────────

@Composable
private fun ReactorModeBadge(mode: ReactorMode) {
    val palette = PoxiaoThemeState.palette
    val (label, color) = when (mode) {
        ReactorMode.Normal -> "正常推进" to Color(0xFF4CAF50)
        ReactorMode.Replan -> "动态重排" to Color(0xFFFF9800)
        ReactorMode.Fallback -> "保底救火" to Color(0xFFE53935)
        ReactorMode.Sprint -> "战役冲刺" to Color(0xFF2196F3)
    }
    Surface(shape = RoundedCornerShape(12.dp), color = color.copy(alpha = 0.1f), border = BorderStroke(0.5.dp, color.copy(alpha = 0.25f))) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = color, modifier = Modifier.height(16.dp).width(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = color)
        }
    }
}

// ── 重排原因区 ────────────────────────────────────────────────────

@Composable
private fun ReplanReasonsSection(reasons: List<ReactorReplanReason>) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFFF9800).copy(alpha = 0.06f),
        border = BorderStroke(0.5.dp, Color(0xFFFF9800).copy(alpha = 0.2f)),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("触发重排", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = palette.ink)
            Spacer(modifier = Modifier.height(4.dp))
            reasons.forEach { reason ->
                Text("• ${reason.description}", style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.7f))
            }
        }
    }
}

// ── 今日作战序列 ────────────────────────────────────────────────

@Composable
private fun ReactorStagesSection(
    stages: List<ReactorStage>,
    onExecute: (ReactorStage) -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Column {
        Text("今日作战序列", style = MaterialTheme.typography.titleMedium, color = palette.ink)
        Spacer(modifier = Modifier.height(8.dp))
        stages.forEachIndexed { index, stage ->
            ReactorStageCard(stage = stage, index = index, onExecute = { onExecute(stage) })
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ReactorStageCard(
    stage: ReactorStage,
    index: Int,
    onExecute: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    val blockingColor = if (stage.isBlocking) Color(0xFFE53935) else palette.ink.copy(alpha = 0.4f)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.card.copy(alpha = 0.48f),
        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.15f)),
        modifier = Modifier.clickable { onExecute() },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // 阶段序号
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = palette.primary.copy(alpha = 0.12f),
            ) {
                Text(
                    "${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stage.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = palette.ink,
                    )
                    if (stage.isBlocking) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "阻挡",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE53935),
                        )
                    }
                    if (stage.estimatedMinutes != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "≈${stage.estimatedMinutes}分钟",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.ink.copy(alpha = 0.4f),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    stage.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.ink.copy(alpha = 0.6f),
                )
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = palette.ink.copy(alpha = 0.3f), modifier = Modifier.height(16.dp).width(16.dp))
        }
    }
}

// ── Exam Battle Card（v1.30.0 Apex SB-02）──

@Composable
private fun ExamBattleCard(
    plan: com.poxiao.app.ui.study.ExamBattlePlan,
    context: Context,
    refreshTrigger: Int,
    todoPrefs: SharedPreferences,
    focusPrefs: SharedPreferences,
    assistantStore: com.poxiao.app.data.AssistantSessionStore,
    onOpenReview: () -> Unit,
    onOpenTodo: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onRefresh: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    com.poxiao.app.ui.GlassCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            "考试作战板",
            style = MaterialTheme.typography.titleMedium,
            color = palette.ink,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            plan.todayBattlePlan,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.softText,
        )
        if (plan.riskLevel > 0) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                when (plan.riskLevel) {
                    2 -> "⚠ 高风险：学业压力大，建议优先处理"
                    else -> "⚡ 中风险：建议查看待办和复习计划"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (plan.riskLevel == 2) Color(0xFFE53935) else Color(0xFFFFA000),
            )
        }

        // —— 考试/作业列表 ——
        if (plan.examItems.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                "近期待办考试/作业",
                style = MaterialTheme.typography.labelMedium,
                color = palette.ink.copy(alpha = 0.7f),
            )
            plan.examItems.forEach { item ->
                Spacer(modifier = Modifier.height(4.dp))
                val itemColor = when (item.riskLevel) {
                    2 -> Color(0xFFE53935)
                    1 -> Color(0xFFFFA000)
                    else -> palette.softText
                }
                val tag = if (item.type == "考试") "📝" else "📄"
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$tag ${item.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = itemColor,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "剩余 ${item.daysRemaining} 天",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText.copy(alpha = 0.7f),
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "暂无近 14 天考试/作业事件。如有考试安排，可添加到课表考试提醒中。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText.copy(alpha = 0.6f),
            )
        }

        // —— 逾期复习风险列表 ——
        if (plan.reviewRiskItems.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "逾期复习",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFE53935).copy(alpha = 0.8f),
            )
            plan.reviewRiskItems.forEach { item ->
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "🔄 ${item.noteTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE53935),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "逾期 ${item.daysOverdue} 天 · 掌握度 ${(item.mastery * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText.copy(alpha = 0.7f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            com.poxiao.app.ui.ActionPill("复习计划", palette.primary, onClick = onOpenReview)
            com.poxiao.app.ui.ActionPill("查看待办", palette.primary, onClick = onOpenTodo)
            com.poxiao.app.ui.ActionPill("开始专注", palette.primary, onClick = onOpenPomodoro)
        }
        // SB-03：消费学习会话记录，显示今日学习概况
        val studyPrefs = remember { context.getSharedPreferences("study_sessions", android.content.Context.MODE_PRIVATE) }
        val recentSessions = remember(studyPrefs, refreshTrigger) { com.poxiao.app.ui.study.loadStudySessions(studyPrefs) }
        val todaySessions = recentSessions.filter {
            java.time.LocalDate.ofEpochDay(java.time.LocalDate.now().toEpochDay()).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() <= it.createdAt
        }
        if (todaySessions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "今日学习：${todaySessions.size} 次 · ${todaySessions.sumOf { it.durationMinutes }} 分钟",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
        }
        if (plan.riskLevel >= 1) {
            Spacer(modifier = Modifier.height(8.dp))
            com.poxiao.app.ui.ActionPill("生成作战任务", Color(0xFFE53935), onClick = {
                val action = com.poxiao.app.ui.workflow.CanonicalAction.CreateTodo(
                    id = "exam_battle_${System.currentTimeMillis()}",
                    title = "【备考】${plan.todayBattlePlan}",
                    priority = if (plan.riskLevel == 2) "High" else "Medium",
                )
                com.poxiao.app.ui.workflow.WorkflowActionBridge.executeCanonicalAction(
                    action = action, context = context, todoPrefs = todoPrefs, focusPrefs = focusPrefs,
                    assistantStore = assistantStore,
                    onOpenMap = {}, onOpenPomodoro = {}, onShowOrderFoodDialog = {},
                    onPromptChange = {},
                )
                onRefresh()
            })
        }
    }
}

// ── Campus Suggestion Card（v1.30.0 Apex CI-04）──

@Composable
private fun CampusSuggestionCard(
    snapshot: com.poxiao.app.campus.CampusIntelligenceSnapshot,
    context: android.content.Context,
    todoPrefs: android.content.SharedPreferences,
    focusPrefs: android.content.SharedPreferences,
    assistantStore: com.poxiao.app.data.AssistantSessionStore,
    onOpenMap: () -> Unit,
    onOpenEmptyClassrooms: () -> Unit,
    onOpenServices: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onRefresh: () -> Unit,
) {
    if (snapshot.suggestedActions.isEmpty()) return
    val palette = com.poxiao.app.ui.theme.PoxiaoThemeState.palette
    com.poxiao.app.ui.GlassCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            "校园空间建议",
            style = MaterialTheme.typography.titleMedium,
            color = palette.ink,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            snapshot.currentRecommendation,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.softText,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            snapshot.suggestedActions.forEach { action ->
                when (action.actionType) {
                    com.poxiao.app.campus.CampusActionType.OpenMap ->
                        com.poxiao.app.ui.ActionPill(action.label, palette.primary, onClick = onOpenMap)
                    com.poxiao.app.campus.CampusActionType.OpenEmptyClassroom ->
                        com.poxiao.app.ui.ActionPill(action.label, palette.primary, onClick = onOpenEmptyClassrooms)
                    com.poxiao.app.campus.CampusActionType.OpenServices ->
                        com.poxiao.app.ui.ActionPill(action.label, palette.primary, onClick = onOpenServices)
                    com.poxiao.app.campus.CampusActionType.OpenPomodoro ->
                        com.poxiao.app.ui.ActionPill(action.label, palette.primary, onClick = onOpenPomodoro)
                    com.poxiao.app.campus.CampusActionType.CreateTodoAndFocus -> {
                        val campusTodoTitle = "【校园】去图书馆专注学习"
                        com.poxiao.app.ui.ActionPill(action.label, palette.primary, onClick = {
                            // 去重保护：已有同名未完成待办时不重复创建
                            val existingTasks = com.poxiao.app.ui.loadTodoTasks(todoPrefs)
                            val hasPending = existingTasks.any { it.title == campusTodoTitle && !it.done }
                            if (!hasPending) {
                                val todoId = "campus_focus_${System.currentTimeMillis()}"
                                val todoAction = com.poxiao.app.ui.workflow.CanonicalAction.CreateTodo(
                                    id = todoId,
                                    title = campusTodoTitle,
                                    priority = "Medium",
                                )
                                com.poxiao.app.ui.workflow.WorkflowActionBridge.executeCanonicalAction(
                                    action = todoAction, context = context, todoPrefs = todoPrefs, focusPrefs = focusPrefs,
                                    assistantStore = assistantStore,
                                    onOpenMap = {}, onOpenPomodoro = {}, onShowOrderFoodDialog = {},
                                    onPromptChange = {},
                                )
                                val created = com.poxiao.app.ui.loadTodoTasks(todoPrefs).any { it.id == todoId }
                                if (created) {
                                    focusPrefs.edit()
                                        .remove("bound_task_title")
                                        .remove("bound_task_list")
                                        .apply()
                                    com.poxiao.app.security.SecurePrefs.putString(focusPrefs, "bound_task_title_secure", campusTodoTitle)
                                    com.poxiao.app.security.SecurePrefs.putString(focusPrefs, "bound_task_list_secure", "校园")
                                }
                                onRefresh()
                                if (created) onOpenPomodoro()
                            } else {
                                // 已有待办，直接打开番茄钟（复用已创建任务）
                                focusPrefs.edit()
                                    .remove("bound_task_title")
                                    .remove("bound_task_list")
                                    .apply()
                                com.poxiao.app.security.SecurePrefs.putString(focusPrefs, "bound_task_title_secure", campusTodoTitle)
                                com.poxiao.app.security.SecurePrefs.putString(focusPrefs, "bound_task_list_secure", "校园")
                                onRefresh()
                                onOpenPomodoro()
                            }
                        })
                    }
                }
            }
        }
    }
}

// ── Execution Loop Review Card（v1.30.0 Apex EL-05）──

@Composable
private fun ExecutionLoopReviewCard(
    stats: com.poxiao.app.ui.execution.ExecutionLoopStats,
) {
    val palette = PoxiaoThemeState.palette
    com.poxiao.app.ui.GlassCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            "执行复盘",
            style = MaterialTheme.typography.titleMedium,
            color = palette.ink,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${(stats.completionRate * 100).toInt()}%",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.primary,
                )
                Text(
                    "完成率",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${stats.totalFocusMinutes}",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.primary,
                )
                Text(
                    "专注分钟",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${stats.unlockedAchievementCount}/${stats.totalAchievementCount}",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.primary,
                )
                Text(
                    "成就",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stats.currentLevelName,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
                    color = palette.primary,
                )
                Text(
                    "${stats.currentXp} XP",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                )
            }
        }
    }
}

// ── Step Action ───────────────────────────────────────────────────

enum class StepAction { Continue, Skip, Retry }
