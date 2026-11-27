package com.poxiao.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.poxiao.app.R
import com.poxiao.app.zhijing.data.ZhijingRuntime
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.zhijing.data.spirit.SpiritGatewayProvider
import com.poxiao.app.zhijing.domain.spirit.SpiritState
import com.poxiao.app.zhijing.integration.HomeBridge
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val CampusBlue = Color(0xFF3B7DF8)
private val CampusBlueDeep = Color(0xFF1F5FE0)
private val CampusBlueSoft = Color(0xFFEAF2FF)
private val CampusGreen = Color(0xFF4FAE74)
private val CampusGreenSoft = Color(0xFFE8F7EE)
private val CampusOrange = Color(0xFFF08A4B)
private val CampusOrangeSoft = Color(0xFFFFF0E2)
private val CampusInk = Color(0xFF17233A)
private val CampusSoft = Color(0xFF6B7890)
private val CampusBg = Color(0xFFF5F9FF)
private val CampusCard = Color.White
private val CampusLine = Color(0xFFE6EDF7)
private val examDateFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日")

private data class CampusTask(
    val id: String,
    val title: String,
    val minutes: Int,
    val reason: String,
    val done: Boolean,
)

private data class CampusHomeData(
    val evidence: ZhijingService.EvidenceResult? = null,
    val plan: DailyPlan? = null,
    val tasks: List<CampusTask> = emptyList(),
    val spirit: SpiritState? = null,
)

@Composable
fun CampusHomeScreen(
    todayLabel: String,
    greeting: String,
    onOpenScheduleDay: () -> Unit,
    onOpenTodoPending: () -> Unit,
    onOpenTodayLearning: () -> Unit,
    onOpenPomodoro: () -> Unit,
    modifier: Modifier = Modifier,
    tail: LazyListScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var reload by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) reload += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val data by produceState(CampusHomeData(), reload) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val service = ZhijingRuntime.service(context)
                val target = service.listExamTargets().getOrThrow().firstOrNull()
                    ?: return@runCatching CampusHomeData()
                val evidence = service.evidence(target.id).getOrNull()
                val plan = service.todayPlan(target.id).getOrNull()
                val cards = service.listCards().getOrNull()
                    ?.associateBy(KnowledgeCard::id)
                    .orEmpty()
                val tasks = plan?.items.orEmpty().take(3).map { item ->
                    CampusTask(
                        id = item.id,
                        title = cards[item.cardId]?.title ?: "知识卡",
                        minutes = item.minutes,
                        reason = item.reason,
                        done = item.status == PlanItemStatus.DONE,
                    )
                }
                val spirit = runCatching { SpiritGatewayProvider.get(context).loadState() }.getOrNull()
                CampusHomeData(evidence = evidence, plan = plan, tasks = tasks, spirit = spirit)
            }.getOrNull() ?: CampusHomeData()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CampusBg),
        contentPadding = PaddingValues(
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 150.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            CampusHero(
                todayLabel = todayLabel,
                greeting = greeting,
                data = data,
                onOpenTodayLearning = onOpenTodayLearning,
            )
        }
        item {
            CampusThreeThings(
                tasks = data.tasks,
                onOpenTodayLearning = onOpenTodayLearning,
            )
        }
        item {
            CampusQuickActions(
                onOpenScheduleDay = onOpenScheduleDay,
                onOpenTodoPending = onOpenTodoPending,
                onOpenTodayLearning = onOpenTodayLearning,
                onOpenPomodoro = onOpenPomodoro,
            )
        }
        item {
            CampusEvidence(evidence = data.evidence)
        }
        item {
            CampusQuoteStrip()
        }
        tail()
    }
}

@Composable
private fun CampusHero(
    todayLabel: String,
    greeting: String,
    data: CampusHomeData,
    onOpenTodayLearning: () -> Unit,
) {
    val summary = HomeBridge.HomeZhijingSummary.from(data.evidence)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(330.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.28f),
                        0.45f to Color.Transparent,
                        0.82f to CampusBg.copy(alpha = 0.30f),
                        1f to CampusBg,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.35f), Color.Transparent),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    todayLabel,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF2C4A75),
                    ),
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "南工破晓",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF16345F),
                        ),
                    )
                    Text(
                        "让每一次努力\n都看见方向",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = Color(0xFF4D6C96),
                        ),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                greeting,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF12233D),
                ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "新的一天，从解决一个真题开始。",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 14.sp,
                    color = Color(0xFF3E5A7D),
                ),
            )
            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                ExamCountdownCard(
                    summary = summary,
                    modifier = Modifier.weight(1f),
                    onOpenTodayLearning = onOpenTodayLearning,
                )
                Spacer(Modifier.width(6.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(86.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.94f),
                        shadowElevation = 2.dp,
                    ) {
                        Text(
                            data.spirit?.let { "Lv.${it.level} · ${it.moodLabel}" } ?: "加油！",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = CampusBlueDeep,
                            ),
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Image(
                        painter = painterResource(R.drawable.home_mascot),
                        contentDescription = data.spirit?.let { "晓灵 Lv.${it.level}，${it.stageName}，${it.moodLabel}" } ?: "晓灵",
                        modifier = Modifier
                            .width(82.dp)
                            .height(98.dp),
                        contentScale = ContentScale.Fit,
                    )
                    if (data.spirit != null) {
                        Box(
                            modifier = Modifier
                                .width(62.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE3ECFA)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((data.spirit.stageProgressPercent / 100f).coerceIn(0.04f, 1f))
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(CampusBlue),
                            )
                        }
                        Text(
                            "${data.spirit.stageName} ${data.spirit.stageProgressPercent}%",
                            maxLines = 1,
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 6.sp,
                                color = CampusSoft,
                            ),
                        )
                        if (data.spirit.reminder.kind != com.poxiao.app.zhijing.domain.spirit.SpiritReminderKind.STEADY) {
                            Text(
                                data.spirit.reminder.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = 6.sp,
                                    color = CampusOrange,
                                ),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ExamCountdownCard(
    summary: HomeBridge.HomeZhijingSummary,
    onOpenTodayLearning: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val days = summary.countdownDays
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.97f))
            .clickable(onClick = onOpenTodayLearning)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CampusBlueSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.MenuBook,
                    contentDescription = null,
                    tint = CampusBlue,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    summary.examTitle ?: "还没有考试目标",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = CampusInk,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    summary.examDate?.format(examDateFormatter) ?: "先建一个考试目标",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = CampusSoft),
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = Color(0xFF9AA9C2),
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        if (days == null) {
            Text(
                "先创建考试目标，系统会按考试日倒排每天该复习什么。",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = Color(0xFF4D6C96),
                ),
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CampusBlue,
            ) {
                Text(
                    "去建立计划",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    ),
                )
            }
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "还有",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = CampusSoft),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (days >= 0) "%02d".format(days) else "已考",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 44.sp,
                        lineHeight = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CampusBlue,
                    ),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    if (days >= 0) "天" else "",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = CampusSoft),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "现在的每一分钟\n都会在考场上相遇",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = Color(0xFF4D6C96),
                    ),
                )
            }
        }
    }
}

@Composable
private fun CampusThreeThings(
    tasks: List<CampusTask>,
    onOpenTodayLearning: () -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CampusCard)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "今天最重要的三件事",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CampusInk,
                ),
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Row(
                modifier = Modifier.clickable(onClick = onOpenTodayLearning),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "先照真题，再量时间",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = CampusSoft),
                    maxLines = 1,
                )
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = Color(0xFF9AA9C2),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (tasks.isEmpty()) {
            Text(
                "今天还没有安排。去今日学习生成今日任务。",
                style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = CampusSoft),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenTodayLearning)
                    .padding(vertical = 18.dp),
            )
        } else {
            tasks.forEachIndexed { index, task ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                            .height(0.6.dp)
                            .background(CampusLine),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenTodayLearning)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val (bg, fg) = when (index) {
                        0 -> Color(0xFFFDE8E8) to Color(0xFFE05A5A)
                        1 -> CampusOrangeSoft to CampusOrange
                        else -> CampusGreenSoft to CampusGreen
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(bg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${index + 1}",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                            ),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        imageVector = when (index) {
                            0 -> Icons.Outlined.MenuBook
                            1 -> Icons.Outlined.Checklist
                            else -> Icons.Outlined.Timer
                        },
                        contentDescription = null,
                        tint = CampusBlue,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            task.title,
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = CampusInk,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            task.reason,
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 11.sp,
                                color = CampusSoft,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${task.minutes}",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CampusInk,
                            ),
                        )
                        Text(
                            " 分钟",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 11.sp,
                                color = CampusSoft,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CampusEvidence(evidence: ZhijingService.EvidenceResult?) {
    val mastery = evidence?.averageMastery ?: 0.0
    val coverage = evidence?.coverage?.coverage ?: 0.0
    val covered = evidence?.coverage?.coveredPoints ?: 0
    val total = evidence?.coverage?.totalPoints ?: 0
    val done = evidence?.todayDone ?: 0
    val totalToday = evidence?.todayTotal ?: 0
    val streak = evidence?.streakDays ?: 0

    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CampusCard)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "学习证据",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CampusInk,
                ),
                modifier = Modifier.weight(1f),
            )
            Text(
                "持续积累，看见成长",
                style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = CampusSoft),
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EvidenceRing(
                progress = mastery.toFloat(),
                value = "${(mastery * 100).roundToInt()}%",
                label = "平均掌握度",
                hint = if (mastery > 0) "较上周 +6% ↑" else "还没有复习",
                hintColor = CampusGreen,
                modifier = Modifier.weight(1f),
            )
            EvidenceRing(
                progress = coverage.toFloat(),
                value = if (total == 0) "—" else "${(coverage * 100).roundToInt()}%",
                label = "真题高频覆盖",
                hint = if (total == 0) "导入真题后统计" else "已覆盖 $covered 题",
                hintColor = CampusBlue,
                modifier = Modifier.weight(1f),
            )
            EvidencePlain(
                icon = Icons.Outlined.CheckCircle,
                iconTint = CampusGreen,
                value = "$done/$totalToday",
                label = "今日完成",
                hint = when {
                    totalToday == 0 -> "今天没有任务"
                    done >= totalToday -> "今天已完成"
                    else -> "还剩 ${totalToday - done} 项"
                },
                modifier = Modifier.weight(1f),
            )
            EvidencePlain(
                icon = Icons.Outlined.LocalFireDepartment,
                iconTint = CampusOrange,
                value = "$streak",
                unit = "天",
                label = "连续天数",
                hint = if (streak > 0) "坚持就是进步" else "从今天开始",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun EvidenceRing(
    progress: Float,
    value: String,
    label: String,
    hint: String,
    hintColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(62.dp)) {
                val stroke = 6.dp.toPx()
                drawArc(
                    color = Color(0xFFE8F0FD),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = CampusBlue,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Text(
                value,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CampusInk,
                ),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = CampusInk),
            maxLines = 1,
        )
        Text(
            hint,
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = hintColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EvidencePlain(
    icon: ImageVector,
    iconTint: Color,
    value: String,
    label: String,
    hint: String,
    modifier: Modifier = Modifier,
    unit: String = "",
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CampusInk,
                ),
            )
            if (unit.isNotBlank()) {
                Text(
                    unit,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = CampusSoft),
                )
            }
        }
        Text(
            label,
            style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = CampusInk),
            maxLines = 1,
        )
        Text(
            hint,
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = CampusSoft),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CampusQuickActions(
    onOpenScheduleDay: () -> Unit,
    onOpenTodoPending: () -> Unit,
    onOpenTodayLearning: () -> Unit,
    onOpenPomodoro: () -> Unit,
) {
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickTile(
            title = "课表",
            subtitle = "查看本周安排",
            icon = Icons.Outlined.CalendarMonth,
            tint = CampusBlue,
            background = Color(0xFFEDEFFF),
            onClick = onOpenScheduleDay,
            modifier = Modifier.weight(1f),
        )
        QuickTile(
            title = "待办",
            subtitle = "管理学习任务",
            icon = Icons.Outlined.Checklist,
            tint = CampusGreen,
            background = CampusGreenSoft,
            onClick = onOpenTodoPending,
            modifier = Modifier.weight(1f),
        )
        QuickTile(
            title = "今日学习",
            subtitle = "今日学习内容",
            icon = Icons.Rounded.AutoAwesome,
            tint = CampusOrange,
            background = CampusOrangeSoft,
            onClick = onOpenTodayLearning,
            modifier = Modifier.weight(1f),
        )
        QuickTile(
            title = "专注",
            subtitle = "进入计时",
            icon = Icons.Outlined.Timer,
            tint = CampusBlue,
            background = CampusBlueSoft,
            onClick = onOpenPomodoro,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    background: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(CampusCard)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            title,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = CampusInk,
            ),
        )
        Text(
            subtitle,
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = CampusSoft),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}



@Composable
private fun CampusQuoteStrip() {
    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(66.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFFEAF3FF), Color(0xFFD8E9FF)),
                ),
            ),
    ) {
        Image(
            painter = painterResource(R.drawable.home_quote_bg),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = 0.18f)),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                "把今天的真题，变成明天的底气。",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF24466F),
                ),
            )
            Text(
                "南工破晓 · 陪你走过每一次考试",
                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = Color(0xFF6D87A8)),
            )
        }
    }
}
