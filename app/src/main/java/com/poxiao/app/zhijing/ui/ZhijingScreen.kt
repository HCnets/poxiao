package com.poxiao.app.zhijing.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.ui.dawn.Dawn
import com.poxiao.app.ui.dawn.DawnBackground
import com.poxiao.app.ui.dawn.DawnHairline
import com.poxiao.app.zhijing.ui.spirit.SpiritBadge
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private val dayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd")

/**
 * 日课首页。
 *
 * 产品原则：第一屏不是功能列表，而是“今天要做的三件事”。
 * 没有考试目标时，先让用户建一个；有目标时，按“目标 → 今天 → 证据 → 笔记 → 7 天”顺序展开。
 */
@Composable
internal fun ZhijingScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenPlanBoard: () -> Unit = {},
    onOpenPaperLibrary: () -> Unit = {},
    viewModel: ZhijingViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    val selectedTarget = state.selectedTarget
    val palette = PoxiaoThemeState.palette

    val session = state.session
    if (session != null) {
        ZhijingReviewScreen(
            session = session,
            busy = state.busy,
            spiritState = state.spiritState,
            modifier = modifier,
            onGrade = viewModel::submitAnswer,
            onNext = viewModel::nextQuestion,
            onClose = viewModel::closeReview,
        )
        return
    }

    DawnBackground {
        Box(modifier = modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 124.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
            item {
                ZhijingTopBar(onBack = onBack)
            }
            state.spiritState?.let { spirit ->
                item {
                    SpiritBadge(state = spirit)
                }
            }
            state.message?.let { message ->
                item {
                    NoticeCard(
                        text = message,
                        isError = false,
                        onDismiss = viewModel::clearMessage,
                    )
                }
            }
            state.error?.let { error ->
                item {
                    NoticeCard(
                        text = error,
                        isError = true,
                        onDismiss = viewModel::clearError,
                    )
                }
            }

            if (state.loading) {
                item { LoadingCard() }
            } else if (selectedTarget == null) {
                item {
                    CreateTargetForm(
                        busy = state.busy,
                        onCreate = viewModel::createTarget,
                    )
                }
                item {
                    EmptyHintCard(
                        title = "还没有考试目标",
                        body = "先建一个考试，日课才知道要往哪天排。比如：数据结构，11-28 期末，每天 20 分钟。",
                        actionLabel = if (state.notes.isEmpty()) "没有笔记？生成一条示例笔记" else null,
                        onAction = viewModel::createSampleNote,
                    )
                }
            } else {
                item {
                    TargetCard(
                        target = selectedTarget,
                        today = state.today,
                        busy = state.busy,
                        onRefresh = viewModel::refreshAll,
                        onCreateAnother = { viewModel.showCreateTarget(true) },
                    )
                }
                item {
                    TodayPlanCard(
                        today = state.today,
                        cards = state.cards,
                        busy = state.busy,
                        onStart = viewModel::startReview,
                        onMoveToTomorrow = viewModel::moveToTomorrow,
                    )
                }
                item {
                    EvidenceCard(evidence = state.evidence)
                }
                item {
                    QuickLinksCard(
                        onOpenPlanBoard = onOpenPlanBoard,
                        onOpenPaperLibrary = onOpenPaperLibrary,
                    )
                }
                item {
                    NotesCard(
                        noteCount = state.notes.size,
                        cardCount = state.cards.size,
                        busy = state.busy,
                        onOpenPicker = { viewModel.showNotePicker(true) },
                    )
                }
                item {
                    PathCard(path = state.path)
                }
            }
        }

        BottomActionBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            enabled = state.selectedTarget != null && !state.busy,
            onStart = viewModel::startReview,
            onGenerate = { viewModel.showNotePicker(true) },
        )
        }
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
private fun ZhijingTopBar(onBack: () -> Unit) {
    val palette = PoxiaoThemeState.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.ink)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "日课",
                style = Dawn.title.copy(fontSize = 34.sp),
            )
            Text(
                "今天该复习什么，它替你排好",
                style = Dawn.label.copy(color = Dawn.InkSoft),
            )
        }
    }
}

@Composable
private fun NoticeCard(
    text: String,
    isError: Boolean,
    onDismiss: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isError) palette.warning.copy(alpha = 0.12f) else palette.secondary.copy(alpha = 0.14f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = palette.softText)
            }
        }
    }
}

@Composable
private fun LoadingCard() {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LinearProgressIndicator(modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text("正在加载今天的日课", color = palette.softText, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun TargetCard(
    target: ExamTarget,
    today: DailyPlan?,
    busy: Boolean,
    onRefresh: () -> Unit,
    onCreateAnother: () -> Unit,
) {
    val daysLeft = ChronoUnit.DAYS.between(LocalDate.now(), target.examDate)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(target.title, style = Dawn.section)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${target.courseName} · 每天 ${target.dailyMinutes} 分钟",
                    style = Dawn.label.copy(color = Dawn.InkSoft),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    if (daysLeft >= 0) "%02d".format(daysLeft) else "已考",
                    style = Dawn.number.copy(
                        fontSize = 42.sp,
                        color = if (daysLeft in 0L..3L) Dawn.Vermilion else Dawn.JadeDeep,
                    ),
                )
                Text(
                    if (daysLeft >= 0) "天后" else "考试",
                    style = Dawn.label.copy(color = Dawn.InkSoft),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        DawnHairline()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                today?.let { "今日 ${it.items.size} 项 · 约 ${it.totalMinutes} 分钟" } ?: "正在排今日计划",
                style = Dawn.bodySoft.copy(fontSize = 13.sp),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRefresh, enabled = !busy) {
                Text("重排", style = Dawn.label.copy(color = Dawn.Jade))
            }
            TextButton(onClick = onCreateAnother, enabled = !busy) {
                Text("新建", style = Dawn.label.copy(color = Dawn.Jade))
            }
        }
        today?.summary?.takeIf { it.isNotBlank() }?.let { summary ->
            Text(
                summary,
                style = Dawn.label.copy(color = Dawn.InkSoft, letterSpacing = 0.sp),
            )
        }
    }
}

@Composable
private fun TodayPlanCard(
    today: DailyPlan?,
    cards: List<com.poxiao.app.zhijing.domain.model.KnowledgeCard>,
    busy: Boolean,
    onStart: () -> Unit,
    onMoveToTomorrow: (String) -> Unit,
) {
    val titleById = remember(cards) { cards.associateBy { it.id } }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "今天的三件事",
                style = Dawn.section,
                modifier = Modifier.weight(1f),
            )
            today?.let {
                Text(
                    "${it.items.size} 项 · ${it.totalMinutes} 分钟",
                    style = Dawn.label.copy(color = Dawn.InkSoft),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        DawnHairline()
        val items = today?.items.orEmpty().take(5)
        if (items.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                "今天没有安排。先从笔记生成知识卡，或者把考试日期改近一点。",
                style = Dawn.bodySoft,
            )
        } else {
            items.forEachIndexed { index, item ->
                TodayItemRow(
                    index = index + 1,
                    item = item,
                    title = titleById[item.cardId]?.title ?: "知识卡",
                    busy = busy,
                    onStart = onStart,
                    onMoveToTomorrow = onMoveToTomorrow,
                )
                if (index != items.lastIndex) {
                    DawnHairline(color = Dawn.Hairline.copy(alpha = 0.55f))
                }
            }
        }
    }
}

@Composable
private fun TodayItemRow(
    index: Int,
    item: PlanItem,
    title: String,
    busy: Boolean,
    onStart: () -> Unit,
    onMoveToTomorrow: (String) -> Unit,
) {
    val done = item.status == PlanItemStatus.DONE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "%02d".format(index),
            style = Dawn.label.copy(color = if (done) Dawn.InkFaint else Dawn.Gold),
            modifier = Modifier.width(28.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = Dawn.body.copy(
                    fontWeight = FontWeight.Medium,
                    color = if (done) Dawn.InkFaint else Dawn.Ink,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${item.minutes} 分钟 · ${item.reason}",
                style = Dawn.label.copy(color = Dawn.InkSoft, letterSpacing = 0.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!done) {
            TextButton(onClick = { onMoveToTomorrow(item.id) }, enabled = !busy) {
                Text("明天", style = Dawn.label.copy(color = Dawn.InkSoft))
            }
            IconButton(onClick = onStart, enabled = !busy) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "开始复习",
                    tint = Dawn.Jade,
                )
            }
        }
    }
}

@Composable
private fun EvidenceCard(evidence: ZhijingService.EvidenceResult?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("证据", style = Dawn.section, modifier = Modifier.weight(1f))
            Text(
                "来自本机记录",
                style = Dawn.label.copy(color = Dawn.InkSoft),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "数据来自本地复习记录与已导入真题；没有的数据留空，不做估算。",
            style = Dawn.label.copy(color = Dawn.InkSoft, letterSpacing = 0.sp),
        )
        Spacer(Modifier.height(12.dp))
        DawnHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
        ) {
            DawnStat(
                modifier = Modifier.weight(1f),
                label = "平均掌握",
                value = evidence?.averageMastery?.let { "${(it * 100).roundToInt()}%" } ?: "—",
            )
            DawnStat(
                modifier = Modifier.weight(1f),
                label = "高频掌握",
                value = evidence?.coverage?.let {
                    if (it.totalPoints == 0) "—" else "${it.coveredPoints}/${it.totalPoints}"
                } ?: "—",
            )
            DawnStat(
                modifier = Modifier.weight(1f),
                label = "今日完成",
                value = evidence?.let { "${it.todayDone}/${it.todayTotal}" } ?: "—",
            )
            DawnStat(
                modifier = Modifier.weight(1f),
                label = "连续天数",
                value = evidence?.streakDays?.toString() ?: "0",
            )
        }
        evidence?.coverage?.takeIf { it.totalPoints > 0 }?.let { coverage ->
            LinearProgressIndicator(
                progress = { coverage.coverage.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = Dawn.Gold,
                trackColor = Dawn.Hairline,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "真题高频卡掌握 ${(coverage.coverage * 100).roundToInt()}% · 待攻克 ${coverage.weakPoints.size} 张",
                style = Dawn.label.copy(color = Dawn.InkSoft, letterSpacing = 0.sp),
            )
        }
    }
}

@Composable
private fun DawnStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            value,
            style = Dawn.title.copy(
                fontSize = 24.sp,
                color = if (value == "—") Dawn.InkFaint else Dawn.JadeDeep,
            ),
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = Dawn.label.copy(color = Dawn.InkSoft, letterSpacing = 0.sp),
            maxLines = 1,
        )
    }
}

@Composable
private fun StatTile(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
) {
    val palette = PoxiaoThemeState.palette
    Column(
        modifier = modifier
            .background(palette.backgroundBottom.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (value == "—") palette.softText else palette.primary,
            maxLines = 1,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.softText,
            maxLines = 1,
        )
    }
}

@Composable
private fun QuickLinksCard(
    onOpenPlanBoard: () -> Unit,
    onOpenPaperLibrary: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("学习工具", style = Dawn.section)
        Spacer(Modifier.height(6.dp))
        DawnHairline()
        DawnLinkRow(
            title = "计划看板",
            hint = "拖拽重排 · 锁定 · 撤销",
            onClick = onOpenPlanBoard,
        )
        DawnHairline(color = Dawn.Hairline.copy(alpha = 0.55f))
        DawnLinkRow(
            title = "真题库",
            hint = "导入 · 覆盖 · 模拟卷",
            onClick = onOpenPaperLibrary,
        )
    }
}

@Composable
private fun DawnLinkRow(
    title: String,
    hint: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = Dawn.body.copy(fontWeight = FontWeight.Medium))
            Text(
                hint,
                style = Dawn.label.copy(color = Dawn.InkSoft, letterSpacing = 0.sp),
            )
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = Dawn.InkFaint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun NotesCard(
    noteCount: Int,
    cardCount: Int,
    busy: Boolean,
    onOpenPicker: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("从笔记生成知识卡", style = Dawn.section)
        Spacer(Modifier.height(4.dp))
        Text(
            "已有 $noteCount 条笔记、$cardCount 张卡",
            style = Dawn.label.copy(color = Dawn.InkSoft, letterSpacing = 0.sp),
        )
        Spacer(Modifier.height(6.dp))
        DawnHairline()
        TextButton(
            onClick = onOpenPicker,
            enabled = !busy && noteCount > 0,
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
        ) {
            Text(
                if (noteCount > 0) "选择一条笔记" else "还没有笔记",
                style = Dawn.label.copy(color = Dawn.Jade),
            )
        }
    }
}

@Composable
private fun PathCard(path: List<DailyPlan>) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("未来 7 天", style = Dawn.section)
        Spacer(Modifier.height(6.dp))
        DawnHairline()
        if (path.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                "还没有路径。创建考试目标后自动生成。",
                style = Dawn.bodySoft,
            )
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                path.take(7).forEach { day ->
                    Column(
                        modifier = Modifier
                            .width(84.dp)
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                    ) {
                        Text(
                            day.date.format(dayFormatter),
                            style = Dawn.label.copy(color = Dawn.InkSoft, letterSpacing = 0.sp),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${day.items.size} 项",
                            style = Dawn.body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                        )
                        Text(
                            "${day.totalMinutes} 分钟",
                            style = Dawn.label.copy(color = Dawn.InkSoft, letterSpacing = 0.sp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(0.7.dp)
                            .height(48.dp)
                            .background(Dawn.Hairline)
                            .align(Alignment.CenterVertically),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHintCard(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.ink)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = palette.softText)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

/** 日课统一输入框样式：卡片底 + 可见描边，避免默认主题下边框淡到看不见。 */
@Composable
internal fun zhijingFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = PoxiaoThemeState.palette.ink,
    unfocusedTextColor = PoxiaoThemeState.palette.ink,
    focusedContainerColor = PoxiaoThemeState.palette.card,
    unfocusedContainerColor = PoxiaoThemeState.palette.card,
    focusedBorderColor = PoxiaoThemeState.palette.primary,
    unfocusedBorderColor = PoxiaoThemeState.palette.softText.copy(alpha = 0.38f),
    focusedLabelColor = PoxiaoThemeState.palette.primary,
    unfocusedLabelColor = PoxiaoThemeState.palette.softText,
    cursorColor = PoxiaoThemeState.palette.primary,
    focusedPlaceholderColor = PoxiaoThemeState.palette.softText.copy(alpha = 0.72f),
    unfocusedPlaceholderColor = PoxiaoThemeState.palette.softText.copy(alpha = 0.72f),
)

@Composable
private fun CreateTargetForm(
    busy: Boolean,
    onCreate: (title: String, courseName: String, examDateText: String, dailyMinutes: Int) -> Unit,
    embedded: Boolean = false,
) {
    val palette = PoxiaoThemeState.palette
    var title by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().plusDays(7).toString()) }
    var minutes by remember { mutableStateOf("20") }

    val fields: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        if (!embedded) {
            Text(
                "建一个考试目标",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Text(
                "比如：数据结构，11-28 期末，每天 20 分钟。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
        }
        OutlinedTextField(
            value = course,
            onValueChange = { course = it },
            label = { Text("课程") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = zhijingFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("考试名称") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = zhijingFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text("考试日期（YYYY-MM-DD）") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = zhijingFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = minutes,
            onValueChange = { minutes = it.filter { ch -> ch.isDigit() }.take(3) },
            label = { Text("每天分钟数") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = zhijingFieldColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { onCreate(title, course, date, minutes.toIntOrNull() ?: 20) },
            enabled = !busy && title.isNotBlank() && course.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("创建并生成 7 天路径")
        }
    }

    if (embedded) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = fields,
        )
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = palette.card),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = fields,
            )
        }
    }
}

@Composable
internal fun CreateTargetDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (title: String, courseName: String, examDateText: String, dailyMinutes: Int) -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        titleContentColor = palette.ink,
        textContentColor = palette.softText,
        title = {
            Text(
                "新建考试目标",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Box(modifier = Modifier.heightIn(max = 560.dp)) {
                CreateTargetForm(busy = busy, onCreate = onCreate, embedded = true)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = palette.softText)
            }
        },
    )
}

@Composable
internal fun NotePickerDialog(
    notes: List<NoteOption>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择一条笔记") },
        text = {
            if (notes.isEmpty()) {
                Text("还没有可用的笔记。先去课程笔记里写一页。")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(notes, key = { it.id }) { note ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(note.id) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            Text(
                                note.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                note.courseName,
                                style = MaterialTheme.typography.labelSmall,
                                color = PoxiaoThemeState.palette.softText,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun BottomActionBar(
    modifier: Modifier = Modifier,
    enabled: Boolean,
    onStart: () -> Unit,
    onGenerate: () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Dawn.PaperRaised.copy(alpha = 0.96f),
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DawnHairline()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = 10.dp,
                        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp,
                    ),
            ) {
                Button(
                    onClick = onStart,
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Dawn.Jade,
                        contentColor = Dawn.PaperRaised,
                        disabledContainerColor = Dawn.Hairline,
                        disabledContentColor = Dawn.InkFaint,
                    ),
                ) {
                    Text("开始复习", style = Dawn.label.copy(letterSpacing = 1.sp))
                }
                TextButton(
                    onClick = onGenerate,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "从笔记生成",
                        style = Dawn.label.copy(color = Dawn.InkSoft),
                    )
                }
            }
        }
    }
}
