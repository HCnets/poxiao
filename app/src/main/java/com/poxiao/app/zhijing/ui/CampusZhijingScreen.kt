package com.poxiao.app.zhijing.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.R
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.spirit.SpiritState
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.plan.PlanTimeSlots
import com.poxiao.app.zhijing.domain.service.ZhijingService
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private val ZBlue = Color(0xFF3B7DF8)
private val ZBlueDeep = Color(0xFF1F5FE0)
private val ZBlueSoft = Color(0xFFEAF2FF)
private val ZGreen = Color(0xFF4FAE74)
private val ZGreenSoft = Color(0xFFE8F7EE)
private val ZOrange = Color(0xFFF08A4B)
private val ZOrangeSoft = Color(0xFFFFF0E2)
private val ZPink = Color(0xFFE05A5A)
private val ZPinkSoft = Color(0xFFFDE8E8)
private val ZInk = Color(0xFF17233A)
private val ZSoft = Color(0xFF6B7890)
private val ZBg = Color(0xFFF5F9FF)
private val ZCard = Color.White
private val ZLine = Color(0xFFE6EDF7)
private val zDate = DateTimeFormatter.ofPattern("yyyy年M月d日")
private val zShortDate = DateTimeFormatter.ofPattern("MM/dd")

/**
 * 日课执行页。
 *
 * 和首页的分工：首页回答“今天大概怎么样”，这里回答“现在先做哪件、怎么做、做不完怎么调”。
 */
@Composable
internal fun CampusZhijingScreen(
    onBack: () -> Unit,
    onOpenPlanBoard: () -> Unit,
    onOpenPaperLibrary: () -> Unit,
    onOpenPomodoro: () -> Unit = {},
    embedded: Boolean = false,
    modifier: Modifier = Modifier,
    viewModel: ZhijingViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.refreshAll() }
    val target = state.selectedTarget
    val session = state.session
    if (session != null) {
        BackHandler { viewModel.closeReview() }
        CampusReviewScreen(
            session = session,
            busy = state.busy,
            modifier = modifier,
            onGrade = viewModel::submitAnswer,
            onNext = viewModel::nextQuestion,
            onClose = viewModel::closeReview,
        )
        return
    }

    val locked = remember { mutableStateMapOf<String, Boolean>() }
    var targetMenu by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZBg),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 136.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!embedded) {
                item {
                    ZTopBar(
                        target = target,
                        targets = state.targets,
                        menuExpanded = targetMenu,
                        onMenuExpanded = { targetMenu = it },
                        onSelectTarget = viewModel::selectTarget,
                        onBack = onBack,
                    )
                }
            }
            item {
                ZHero(target = target, spirit = state.spiritState)
            }
            item {
                ZProgress(today = state.today)
            }
            item {
                ZTaskList(
                    today = state.today,
                    cards = state.cards,
                    busy = state.busy,
                    locked = locked,
                    onStart = viewModel::startReview,
                    onMoveTomorrow = { item ->
                        if (locked[item.id] != true) viewModel.moveToTomorrow(item.id)
                    },
                    onToggleLock = { item ->
                        locked[item.id] = !(locked[item.id] ?: false)
                    },
                    onRefresh = viewModel::replan,
                    onSyncTodos = viewModel::syncTodayTodos,
                    onFocus = { item -> viewModel.startFocus(item, onOpenPomodoro) },
                )
            }
            item {
                ZWeekLoad(
                    path = state.path,
                    onOpenPlanBoard = onOpenPlanBoard,
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ZEvidenceCard(
                        evidence = state.evidence,
                        modifier = Modifier.weight(1f),
                    )
                    ZNotesCard(
                        noteCount = state.notes.size,
                        cardCount = state.cards.size,
                        busy = state.busy,
                        onGenerate = { viewModel.showNotePicker(true) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenPlanBoard,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, ZLine),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = ZBlue,
                        ),
                    ) { Text("计划看板") }
                    OutlinedButton(
                        onClick = onOpenPaperLibrary,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, ZLine),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = ZBlue,
                        ),
                    ) { Text("真题库") }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }

        if (target == null) {
            ZEmptyTarget(
                busy = state.busy,
                hasNotes = state.notes.isNotEmpty(),
                onCreateSample = viewModel::createSampleNote,
                onCreateTarget = { viewModel.showCreateTarget(true) },
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            )
        }

        ZBottomBar(
            enabled = target != null && !state.busy,
            onStart = viewModel::startReview,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = if (embedded) 84.dp else 0.dp),
        )
    }

    if (state.showNotePicker) {
        NotePickerDialog(
            notes = state.notes,
            onDismiss = { viewModel.showNotePicker(false) },
            onSelect = viewModel::generateFromNote,
        )
    }
    if (state.showCreateTarget) {
        CreateTargetDialog(
            busy = state.busy,
            onDismiss = { viewModel.showCreateTarget(false) },
            onCreate = viewModel::createTarget,
        )
    }
}

@Composable
private fun ZTopBar(
    target: ExamTarget?,
    targets: List<ExamTarget>,
    menuExpanded: Boolean,
    onMenuExpanded: (Boolean) -> Unit,
    onSelectTarget: (String) -> Unit,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .statusBarsPadding()
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = ZInk)
        }
        Text(
            "南工破晓 · 今日学习",
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = ZInk,
            ),
            modifier = Modifier.weight(1f),
        )
        Box {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = androidx.compose.foundation.BorderStroke(1.dp, ZLine),
                modifier = Modifier.clickable(enabled = targets.size > 1) { onMenuExpanded(true) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        target?.courseName ?: "选择考试",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = ZInk,
                        ),
                        maxLines = 1,
                    )
                    if (targets.size > 1) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = ZSoft,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { onMenuExpanded(false) }) {
                targets.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item.courseName) },
                        onClick = {
                            onSelectTarget(item.id)
                            onMenuExpanded(false)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ZHero(target: ExamTarget?, spirit: SpiritState? = null) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp),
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
                        0f to Color.White.copy(alpha = 0.22f),
                        0.55f to Color.Transparent,
                        0.86f to ZBg.copy(alpha = 0.35f),
                        1f to ZBg,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(
                "今天也加油！",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF12233D),
                ),
            )
            Text(
                "专注当下，积累每一分进步。",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 13.sp,
                    color = Color(0xFF3E5A7D),
                ),
            )
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                ZExamCard(
                    target = target,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(82.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.94f),
                        shadowElevation = 2.dp,
                    ) {
                        Text(
                            "一步一个脚印，\n你可以做到的！",
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 8.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = ZBlueDeep,
                            ),
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Image(
                        painter = painterResource(R.drawable.home_mascot),
                        contentDescription = spirit?.let { "晓灵 Lv.${it.level}，${it.stageName}，${it.moodLabel}" } ?: "晓灵",
                        modifier = Modifier
                            .width(78.dp)
                            .height(92.dp),
                        contentScale = ContentScale.Fit,
                    )
                    if (spirit != null) {
                        Box(
                            modifier = Modifier
                                .width(58.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE3ECFA)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((spirit.stageProgressPercent / 100f).coerceIn(0.04f, 1f))
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(ZBlue),
                            )
                        }
                        Text(
                            "${spirit.stageProgressPercent}%",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 6.sp, color = ZSoft),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZExamCard(
    target: ExamTarget?,
    modifier: Modifier = Modifier,
) {
    val days = target?.let { ChronoUnit.DAYS.between(LocalDate.now(), it.examDate) }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.94f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ZBlueSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.MenuBook,
                contentDescription = null,
                tint = ZBlue,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                target?.title ?: "还没有考试目标",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ZInk,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                target?.examDate?.format(zDate) ?: "先建一个考试目标",
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = ZSoft),
            )
        }
        if (days != null) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "还有",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = ZSoft),
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        if (days >= 0) "%02d".format(days) else "已考",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 30.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ZBlue,
                        ),
                    )
                    if (days >= 0) {
                        Text(
                            " 天",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = ZSoft),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZProgress(today: DailyPlan?) {
    val total = today?.items?.size ?: 0
    val done = today?.items?.count { it.status == PlanItemStatus.DONE } ?: 0
    val totalMin = today?.totalMinutes ?: 0
    val doneMin = today?.items?.filter { it.status == PlanItemStatus.DONE }?.sumOf { it.minutes } ?: 0
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(ZCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "今日进度",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZInk,
                ),
                modifier = Modifier.weight(1f),
            )
            Text(
                "查看详情 >",
                style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = ZSoft),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            ProgressMetric(
                value = "$done / $total 项已完成",
                progress = if (total == 0) 0f else done.toFloat() / total,
                color = ZGreen,
                modifier = Modifier.weight(1f),
            )
            ProgressMetric(
                value = "$doneMin / $totalMin 分钟",
                progress = if (totalMin == 0) 0f else doneMin.toFloat() / totalMin,
                color = ZBlue,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "“坚持下去，明天会遇见更好的自己。”",
            modifier = Modifier.fillMaxWidth(),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 11.sp,
                color = ZSoft,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            ),
        )
    }
}

@Composable
private fun ProgressMetric(
    value: String,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            value,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ZInk,
            ),
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(ZLine),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun ZTaskList(
    today: DailyPlan?,
    cards: List<KnowledgeCard>,
    busy: Boolean,
    locked: Map<String, Boolean>,
    onStart: () -> Unit,
    onMoveTomorrow: (PlanItem) -> Unit,
    onToggleLock: (PlanItem) -> Unit,
    onRefresh: () -> Unit,
    onSyncTodos: () -> Unit,
    onFocus: (PlanItem) -> Unit,
) {
    val titleById = remember(cards) { cards.associateBy { it.id } }
    val items = today?.items.orEmpty()
    val firstPending = items.firstOrNull { it.status != PlanItemStatus.DONE }
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(ZCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "今日任务清单",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZInk,
                ),
                modifier = Modifier.weight(1f),
            )
            ZMiniAction("待办", Icons.Outlined.Checklist) { if (!busy) onSyncTodos() }
            Spacer(Modifier.width(10.dp))
            ZMiniAction("重排", Icons.Rounded.Refresh) { if (!busy) onRefresh() }
            Spacer(Modifier.width(10.dp))
            ZMiniAction("移到明天", Icons.AutoMirrored.Rounded.ArrowForward) {
                firstPending?.let { if (!busy) onMoveTomorrow(it) }
            }
            Spacer(Modifier.width(10.dp))
            ZMiniAction("锁定", Icons.Rounded.Lock) {
                firstPending?.let { onToggleLock(it) }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (items.isEmpty()) {
            Text(
                "今天还没有任务。去真题库或笔记里生成今天的第一张卡。",
                style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = ZSoft),
                modifier = Modifier.padding(vertical = 18.dp),
            )
        } else {
            val now = LocalTime.now()
            var cursor = PlanTimeSlots.firstStartMinute(
                date = LocalDate.now(),
                today = LocalDate.now(),
                nowMinute = now.hour * 60 + now.minute,
            )
            items.forEachIndexed { index, item ->
                val start = cursor
                cursor += item.minutes + 10
                ZTaskRow(
                    index = index,
                    item = item,
                    title = titleById[item.cardId]?.title ?: "知识卡",
                    startLabel = "%02d:%02d".format(start / 60, start % 60),
                    endLabel = "%02d:%02d".format((start + item.minutes) / 60, (start + item.minutes) % 60),
                    highlighted = item.id == firstPending?.id,
                    locked = locked[item.id] == true,
                    busy = busy,
                    onStart = onStart,
                    onFocus = { onFocus(item) },
                    onToggleLock = { onToggleLock(item) },
                )
                if (index != items.lastIndex) Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ZMiniAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = ZSoft, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text(
            label,
            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = ZSoft),
        )
    }
}

@Composable
private fun ZTaskRow(
    index: Int,
    item: PlanItem,
    title: String,
    startLabel: String,
    endLabel: String,
    highlighted: Boolean,
    locked: Boolean,
    busy: Boolean,
    onStart: () -> Unit,
    onFocus: () -> Unit,
    onToggleLock: () -> Unit,
) {
    val done = item.status == PlanItemStatus.DONE
    val isNew = item.reason.contains("新卡") || item.reason.contains("新学")
    val (tagText, tagBg, tagFg) = when {
        isNew -> Triple("新学", ZGreenSoft, ZGreen)
        item.kind == PlanItemKind.EXAM_SIM -> Triple("刷题", ZPinkSoft, ZPink)
        item.kind == PlanItemKind.PRACTICE -> Triple("练习", ZOrangeSoft, ZOrange)
        else -> Triple("复习", ZGreenSoft, ZGreen)
    }
    val numberBg = when {
        highlighted -> ZBlueSoft
        done -> ZGreenSoft
        else -> ZOrangeSoft
    }
    val numberFg = when {
        highlighted -> ZBlueDeep
        done -> ZGreen
        else -> ZOrange
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (highlighted) Color(0xFFF3F8FF) else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        if (highlighted) {
            Text(
                "最推荐",
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ZBlue)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                ),
            )
            Spacer(Modifier.height(4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(numberBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${index + 1}",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = numberFg,
                    ),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = ZInk,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tagText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(tagBg)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = tagFg,
                        ),
                    )
                    if (locked) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "已锁定",
                            tint = ZSoft,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
                Text(
                    item.reason,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = ZSoft),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = ZSoft,
                        modifier = Modifier.size(11.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "$startLabel - $endLabel",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = ZSoft),
                    )
                    Spacer(Modifier.width(10.dp))
                    if (done) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = ZGreen,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            "已完成",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                color = ZGreen,
                            ),
                        )
                    } else {
                        Text(
                            "待完成",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = ZSoft),
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${item.minutes}",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ZInk,
                        ),
                    )
                    Text(
                        " 分钟",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = ZSoft),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Surface(
                    onClick = onStart,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    color = if (done) ZBlueSoft else ZBlue,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (done) ZBlue else Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            if (done) "再次学习" else "开始复习",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (done) ZBlue else Color.White,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Surface(
                    onClick = onFocus,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    color = ZGreenSoft,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.Timer,
                            contentDescription = null,
                            tint = ZGreen,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            "专注",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = ZGreen,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZWeekLoad(
    path: List<DailyPlan>,
    onOpenPlanBoard: () -> Unit,
) {
    val days = path.take(7)
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(ZCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "未来 7 天负荷",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZInk,
                ),
                modifier = Modifier.weight(1f),
            )
            Row(
                modifier = Modifier.clickable(onClick = onOpenPlanBoard),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "调整计划",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = ZSoft),
                )
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = ZSoft,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEachIndexed { index, day ->
                val isToday = day.date == LocalDate.now()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isToday) ZBlue else Color(0xFFF7FAFF))
                        .padding(vertical = 8.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (isToday) "今天" else day.date.format(zShortDate),
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 9.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday) Color.White else ZSoft,
                        ),
                        maxLines = 1,
                    )
                    Text(
                        "${day.items.size}项",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isToday) Color.White else ZInk,
                        ),
                    )
                    Text(
                        "${day.totalMinutes}分",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 8.sp,
                            color = if (isToday) Color.White.copy(alpha = 0.85f) else ZSoft,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ZEvidenceCard(
    evidence: ZhijingService.EvidenceResult?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(ZCard)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "学习证据",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZInk,
                ),
                modifier = Modifier.weight(1f),
            )
            Text(
                "详情 >",
                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = ZSoft),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            ZMiniRing(
                value = "${((evidence?.averageMastery ?: 0.0) * 100).roundToInt()}%",
                label = "平均掌握",
                progress = evidence?.averageMastery?.toFloat() ?: 0f,
            )
            ZMiniRing(
                value = "${((evidence?.coverage?.coverage ?: 0.0) * 100).roundToInt()}%",
                label = "真题覆盖",
                progress = evidence?.coverage?.coverage?.toFloat() ?: 0f,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Outlined.LocalFireDepartment,
                    contentDescription = null,
                    tint = ZOrange,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    "${evidence?.streakDays ?: 0}天",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ZInk,
                    ),
                )
                Text(
                    "连续天数",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = ZSoft),
                )
            }
        }
    }
}

@Composable
private fun ZMiniRing(value: String, label: String, progress: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(modifier = Modifier.size(38.dp)) {
                val stroke = 4.dp.toPx()
                drawArc(
                    color = ZLine,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = ZBlue,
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
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZInk,
                ),
            )
        }
        Text(
            label,
            style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = ZSoft),
            maxLines = 1,
        )
    }
}

@Composable
private fun ZNotesCard(
    noteCount: Int,
    cardCount: Int,
    busy: Boolean,
    onGenerate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(ZCard)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "从笔记生成知识卡",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZInk,
                ),
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Text(
                "去生成 >",
                modifier = Modifier.clickable(enabled = !busy && noteCount > 0, onClick = onGenerate),
                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = ZBlue),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text(
                    "$noteCount",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ZInk,
                    ),
                )
                Text(
                    "条笔记",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = ZSoft),
                )
            }
            Column {
                Text(
                    "$cardCount",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ZInk,
                    ),
                )
                Text(
                    "张知识卡",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = ZSoft),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "把笔记变成知识卡，记得更牢。",
            style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = ZSoft),
            maxLines = 2,
        )
    }
}

@Composable
private fun ZBottomBar(
    enabled: Boolean,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 10.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Button(
                onClick = onStart,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(27.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ZBlue,
                    contentColor = Color.White,
                    disabledContainerColor = ZLine,
                    disabledContentColor = ZSoft,
                ),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "开始复习",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            Text(
                "从当前最推荐的任务开始",
                modifier = Modifier.fillMaxWidth(),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 9.sp,
                    color = ZSoft,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                ),
            )
        }
    }
}

@Composable
private fun ZEmptyTarget(
    busy: Boolean,
    hasNotes: Boolean,
    onCreateSample: () -> Unit,
    onCreateTarget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "还没有考试目标",
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ZInk,
            ),
        )
        Text(
            "先建一个考试，学习计划才知道要往哪天排。",
            style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = ZSoft),
        )
        Button(onClick = onCreateTarget, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text("新建考试目标")
        }
        if (hasNotes) {
            OutlinedButton(onClick = onCreateSample, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("生成示例笔记")
            }
        } else {
            OutlinedButton(onClick = onCreateSample, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("没有笔记？生成一条示例笔记")
            }
        }
    }
}
