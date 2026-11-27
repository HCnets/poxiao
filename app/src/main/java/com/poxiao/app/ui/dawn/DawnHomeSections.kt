package com.poxiao.app.ui.dawn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.poxiao.app.zhijing.data.ZhijingRuntime
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.zhijing.integration.HomeBridge
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val dateFormat = DateTimeFormatter.ofPattern("yyyy.MM.dd")

data class DawnTask(
    val id: String,
    val title: String,
    val minutes: Int,
    val done: Boolean,
)

data class DawnHomeData(
    val evidence: ZhijingService.EvidenceResult? = null,
    val plan: DailyPlan? = null,
    val tasks: List<DawnTask> = emptyList(),
)

@Composable
fun DawnMasthead(
    todayLabel: String,
    greeting: String,
    homeEditMode: Boolean,
    onToggleEditMode: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DawnEyebrow("NANGONG · POXIAO")
            Text(
                todayLabel,
                style = Dawn.label.copy(color = Dawn.InkSoft),
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("破晓", style = Dawn.display)
                Spacer(Modifier.height(6.dp))
                Text("先照真题，再量时间", style = Dawn.bodySoft.copy(fontSize = 14.sp))
            }
            TextButton(
                onClick = onToggleEditMode,
                modifier = Modifier.padding(bottom = 4.dp),
            ) {
                Text(
                    if (homeEditMode) "完成" else "编辑",
                    style = Dawn.label.copy(color = Dawn.Jade),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        DawnHairline()
        Spacer(Modifier.height(16.dp))
        Text(
            greeting,
            style = Dawn.bodySoft.copy(fontSize = 14.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun DawnTodaySection(
    onOpenTodayLearning: () -> Unit,
    modifier: Modifier = Modifier,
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
    val data by produceState(DawnHomeData(), reload) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val service = ZhijingRuntime.service(context)
                val targets = service.listExamTargets().getOrThrow()
                val target = targets.firstOrNull() ?: return@runCatching DawnHomeData()
                val evidence = service.evidence(target.id).getOrNull()
                val plan = service.todayPlan(target.id).getOrNull()
                val cards = service.listCards().getOrNull()
                    ?.associateBy(KnowledgeCard::id)
                    .orEmpty()
                val tasks = plan?.items.orEmpty().take(3).map { item ->
                    DawnTask(
                        id = item.id,
                        title = cards[item.cardId]?.title ?: "知识卡",
                        minutes = item.minutes,
                        done = item.status == PlanItemStatus.DONE,
                    )
                }
                DawnHomeData(evidence = evidence, plan = plan, tasks = tasks)
            }.getOrNull() ?: DawnHomeData()
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text("今日", style = Dawn.section)
        Spacer(Modifier.height(12.dp))
        if (data.evidence == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Dawn.PaperRaised.copy(alpha = 0.65f))
                    .padding(18.dp),
            ) {
                Text(
                    "还没有考试目标",
                    style = Dawn.title.copy(fontSize = 24.sp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "从一个考试日期开始，学习计划会替你倒排到考前。",
                    style = Dawn.bodySoft,
                )
                Spacer(Modifier.height(14.dp))
                DawnTextLink("建立学习计划", onOpenTodayLearning)
            }
            Spacer(Modifier.height(22.dp))
            return@Column
        }

        val summary = HomeBridge.HomeZhijingSummary.from(data.evidence)
        val days = summary.countdownDays
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    summary.examTitle ?: "考试目标",
                    style = Dawn.section.copy(fontSize = 17.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    summary.examDate?.format(dateFormat) ?: "考试日期待定",
                    style = Dawn.label.copy(color = Dawn.InkSoft),
                )
            }
            DawnProgressRing(
                progress = summary.completionRate.toFloat(),
                label = "${summary.todayDone}/${summary.todayTotal}",
            )
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    when {
                        days == null -> "—"
                        days >= 0 -> "%02d".format(days)
                        else -> "已考"
                    },
                    style = Dawn.number.copy(
                        fontSize = 46.sp,
                        color = if (days != null && days in 0L..3L) Dawn.Vermilion else Dawn.JadeDeep,
                    ),
                )
                Text(
                    if (days != null && days >= 0) "天后" else "考试",
                    style = Dawn.label.copy(color = Dawn.InkSoft),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        DawnHairline()
        if (data.tasks.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("今天没有安排，去今日学习看看。", style = Dawn.bodySoft)
        } else {
            data.tasks.forEachIndexed { index, task ->
                DawnTaskRow(
                    index = index + 1,
                    task = task,
                    onClick = onOpenTodayLearning,
                )
                if (index != data.tasks.lastIndex) DawnHairline(color = Dawn.Hairline.copy(alpha = 0.6f))
            }
        }
        Spacer(Modifier.height(14.dp))
        DawnTextLink("进入今日学习", onOpenTodayLearning)
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun DawnTaskRow(
    index: Int,
    task: DawnTask,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "%02d".format(index),
            style = Dawn.label.copy(
                color = if (task.done) Dawn.InkFaint else Dawn.Gold,
                fontSize = 12.sp,
            ),
            modifier = Modifier.width(28.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                task.title,
                style = Dawn.body.copy(
                    fontWeight = if (task.done) FontWeight.Normal else FontWeight.Medium,
                    color = if (task.done) Dawn.InkFaint else Dawn.Ink,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (task.done) "已完成" else "${task.minutes} 分钟",
                style = Dawn.label.copy(color = Dawn.InkSoft, fontSize = 10.sp),
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = Dawn.InkFaint,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
fun DawnQuickActions(
    onOpenScheduleDay: () -> Unit,
    onOpenTodoPending: () -> Unit,
    onOpenTodayLearning: () -> Unit,
    onOpenPomodoro: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        DawnEyebrow("学习工具")
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DawnQuickAction("课表", Icons.Outlined.CalendarMonth, onOpenScheduleDay)
            DawnQuickAction("待办", Icons.Outlined.Checklist, onOpenTodoPending)
            DawnQuickAction("今日学习", Icons.Rounded.AutoAwesome, onOpenTodayLearning)
            DawnQuickAction("专注", Icons.Outlined.Timer, onOpenPomodoro)
        }
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun DawnQuickAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(Dawn.Jade.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = Dawn.Jade, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = Dawn.label.copy(color = Dawn.Ink, letterSpacing = 0.4.sp))
    }
}

@Composable
fun DawnTextLink(
    text: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Dawn.label.copy(color = Dawn.Jade, letterSpacing = 0.4.sp))
        Spacer(Modifier.width(6.dp))
        Icon(
            Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = Dawn.Jade,
            modifier = Modifier.size(13.dp),
        )
    }
}

@Composable
fun DawnProgressRing(
    progress: Float,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp,
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = 2.2.dp.toPx()
            val inset = stroke
            drawArc(
                color = Dawn.Hairline,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - inset * 2, this.size.height - inset * 2),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (progress > 0f) {
                drawArc(
                    color = Dawn.Gold,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(this.size.width - inset * 2, this.size.height - inset * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            label,
            style = Dawn.label.copy(color = Dawn.Ink, fontSize = 10.sp, letterSpacing = 0.sp),
        )
    }
}
