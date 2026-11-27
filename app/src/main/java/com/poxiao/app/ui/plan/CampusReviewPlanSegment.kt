package com.poxiao.app.ui.plan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.ui.CampusReviewScreen
import com.poxiao.app.zhijing.ui.CreateTargetDialog
import com.poxiao.app.zhijing.ui.NotePickerDialog
import com.poxiao.app.zhijing.ui.ZhijingViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val RBlue = Color(0xFF3B7DF8)
private val RBlueDeep = Color(0xFF1F5FE0)
private val RBlueSoft = Color(0xFFEAF2FF)
private val RGreen = Color(0xFF4FAE74)
private val RGreenSoft = Color(0xFFE8F7EE)
private val ROrange = Color(0xFFF08A4B)
private val ROrangeSoft = Color(0xFFFFF0E2)
private val RRed = Color(0xFFE05A5A)
private val RPurple = Color(0xFF8B6FD6)
private val RPurpleSoft = Color(0xFFF0EBFF)
private val RInk = Color(0xFF17233A)
private val RSoft = Color(0xFF6B7890)
private val RBg = Color(0xFFF5F9FF)
private val RCard = Color.White
private val rShortDate = DateTimeFormatter.ofPattern("M/d")
private val rFullDate = DateTimeFormatter.ofPattern("yyyy年M月d日")

/**
 * 计划 Tab 的复习计划段。
 *
 * 复用 ZhijingViewModel 的真实考试目标/7 天路径/今日任务/证据；
 * 不复制日课页的头图和底部栏，避免"计划壳 + 日课 hero"双层头。
 */
@Composable
internal fun CampusReviewPlanSegment(
    onOpenPlanBoard: () -> Unit,
    onOpenPaperLibrary: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ZhijingViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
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

    val target = state.selectedTarget
    val today = state.today
    val path = state.path
    val evidence = state.evidence
    val cardsById = state.cards.associateBy { it.id }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(RBg),
        contentPadding = PaddingValues(bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (target == null) {
            item {
                EmptyPlanCard(
                    busy = state.busy,
                    hasNotes = state.notes.isNotEmpty(),
                    onCreateTarget = { viewModel.showCreateTarget(true) },
                    onCreateSampleNote = viewModel::createSampleNote,
                )
            }
        } else {
            item { TargetPlanCard(target = target, evidence = evidence) }
            item { WeekPathCard(path = path) }
            item {
                TodayThingsCard(
                    today = today,
                    cardsById = cardsById,
                    onStart = viewModel::startReview,
                )
            }
            item { PlanMetricsCard(today = today, path = path, evidence = evidence) }
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenPlanBoard,
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = RInk),
                    ) { Text("调整计划", fontSize = 11.sp) }
                    Button(
                        onClick = viewModel::startReview,
                        modifier = Modifier.weight(1.3f).height(46.dp),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RBlueDeep),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("开始复习", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlanMiniAction("真题库", Icons.Rounded.CalendarMonth, RBlue, onOpenPaperLibrary, Modifier.weight(1f))
                    PlanMiniAction("重排计划", Icons.Rounded.Refresh, RGreen, viewModel::replan, Modifier.weight(1f))
                }
            }
        }
    }

    if (state.showCreateTarget) {
        CreateTargetDialog(
            busy = state.busy,
            onDismiss = { viewModel.showCreateTarget(false) },
            onCreate = viewModel::createTarget,
        )
    }
    if (state.showNotePicker) {
        NotePickerDialog(
            notes = state.notes,
            onDismiss = { viewModel.showNotePicker(false) },
            onSelect = viewModel::generateFromNote,
        )
    }
}

@Composable
private fun TargetPlanCard(
    target: ExamTarget,
    evidence: com.poxiao.app.zhijing.domain.service.ZhijingService.EvidenceResult?,
) {
    val days = ChronoUnit.DAYS.between(LocalDate.now(), target.examDate).coerceAtLeast(0)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(18.dp)).background(RCard).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(RBlueSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = RBlue, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(target.title, style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = RInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(target.courseName, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = RSoft))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("还有 $days 天", style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = RBlueDeep))
                Text(target.examDate.format(rFullDate), style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = RSoft))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row {
            PlanStat("${target.dailyMinutes}", "每日分钟", RGreen, Modifier.weight(1f))
            PlanStat("${evidence?.coverage?.coverage?.let { (it * 100).toInt() } ?: 0}%", "真题覆盖", ROrange, Modifier.weight(1f))
            PlanStat("${evidence?.averageMastery?.let { (it * 100).toInt() } ?: 0}%", "平均掌握", RPurple, Modifier.weight(1f))
        }
    }
}

@Composable
private fun WeekPathCard(path: List<DailyPlan>) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(18.dp)).background(RCard).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("未来 7 天复习路径", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = RInk), modifier = Modifier.weight(1f))
            Text("查看完整计划 ›", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = RBlueDeep))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
            (0 until 7).forEach { offset ->
                val date = LocalDate.now().plusDays(offset.toLong())
                val plan = path.firstOrNull { it.date == date }
                val done = plan?.items?.count { it.status == PlanItemStatus.DONE } ?: 0
                val total = plan?.items?.size ?: 0
                val selected = offset == 0
                Column(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (selected) RBlue else Color(0xFFF7F9FD))
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(date.format(rShortDate), style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = if (selected) Color.White else RSoft))
                    Text("$done/$total", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else RInk))
                }
            }
        }
        val todayPlan = path.firstOrNull { it.date == LocalDate.now() }
        if (todayPlan != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                "今天 · ${todayPlan.items.size} 项任务 · 约 ${todayPlan.totalMinutes} 分钟",
                style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = RSoft),
            )
        }
    }
}

@Composable
private fun TodayThingsCard(
    today: DailyPlan?,
    cardsById: Map<String, com.poxiao.app.zhijing.domain.model.KnowledgeCard>,
    onStart: () -> Unit,
) {
    val items = today?.items.orEmpty().take(3)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(18.dp)).background(RCard).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("今日 3 件事", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = RInk), modifier = Modifier.weight(1f))
            Text("全部任务 ›", modifier = Modifier.clickable(onClick = onStart), style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = RBlueDeep))
        }
        if (items.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("今天还没有安排。先建立考试目标，或从笔记生成知识卡。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = RSoft))
        } else {
            items.forEachIndexed { index, item ->
                val title = cardsById[item.cardId]?.title ?: "复习任务"
                Row(modifier = Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(listOf(RBlueSoft, RGreenSoft, ROrangeSoft)[index % 3]), contentAlignment = Alignment.Center) {
                        Text("${index + 1}", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = listOf(RBlue, RGreen, ROrange)[index % 3]))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = RInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.reason.ifBlank { "到期复习" }, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = RSoft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("${item.minutes} 分钟", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = RSoft))
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        if (item.status == PlanItemStatus.DONE) Icons.Outlined.CheckCircle else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = if (item.status == PlanItemStatus.DONE) RGreen else RBlue,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanMetricsCard(
    today: DailyPlan?,
    path: List<DailyPlan>,
    evidence: com.poxiao.app.zhijing.domain.service.ZhijingService.EvidenceResult?,
) {
    val total = today?.items?.size ?: 0
    val done = today?.items?.count { it.status == PlanItemStatus.DONE } ?: 0
    val remaining = path.sumOf { day -> day.items.count { it.status != PlanItemStatus.DONE } }
    val overloaded = path.count { it.overloaded }
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PlanStat("${if (total == 0) 0 else done * 100 / total}%", "完成率", RBlue, Modifier.weight(1f), "${done}/$total")
        PlanStat("${evidence?.coverage?.coverage?.let { (it * 100).toInt() } ?: 0}%", "覆盖率", RGreen, Modifier.weight(1f), "真题考点")
        PlanStat("$remaining", "剩余任务", ROrange, Modifier.weight(1f), "本周")
        PlanStat("$overloaded", "超载天数", RRed, Modifier.weight(1f), "需调整")
    }
}

@Composable
private fun PlanStat(
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    hint: String? = null,
) {
    Column(modifier = modifier.clip(RoundedCornerShape(14.dp)).background(RCard).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = color))
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = RSoft))
        hint?.let { Text(it, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = RSoft)) }
    }
}

@Composable
private fun PlanMiniAction(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(13.dp)).background(RCard).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = RInk))
    }
}

@Composable
private fun EmptyPlanCard(
    busy: Boolean,
    hasNotes: Boolean,
    onCreateTarget: () -> Unit,
    onCreateSampleNote: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 20.dp).clip(RoundedCornerShape(18.dp)).background(RCard).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = RBlue, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(8.dp))
        Text("还没有考试目标", style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = RInk))
        Text("建一个考试，复习计划才知道要往哪天排。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = RSoft), textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onCreateTarget, enabled = !busy, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = RBlueDeep)) {
            Text("新建考试目标", fontSize = 10.sp)
        }
        if (!hasNotes) {
            Spacer(Modifier.height(6.dp))
            Button(onClick = onCreateSampleNote, enabled = !busy, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = RInk)) {
                Text("生成示例笔记", fontSize = 10.sp)
            }
        }
    }
}
