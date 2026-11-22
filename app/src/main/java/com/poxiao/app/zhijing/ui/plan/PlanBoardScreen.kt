package com.poxiao.app.zhijing.ui.plan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * 计划看板入口。
 *
 * 375dp：顶部返回 + 标题 + 重排；本周容量条；横向 7 日签；下方只展示
 * 选中日的单列计划卡（不做 7 列同屏）。
 * 深色/字体 1.3x 均依赖 PoxiaoThemeState.palette 与自适应高度。
 *
 * 导航由外部接入 OverlayPage，本文件不写导航。
 */
@Composable
fun PlanBoardScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    viewModel: PlanBoardViewModel = planBoardViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val palette = PoxiaoThemeState.palette

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val chipBounds = remember { mutableStateMapOf<LocalDate, Rect>() }
    var draggingItem by remember { mutableStateOf<PlanItemV2?>(null) }
    var draggingTitle by remember { mutableStateOf("") }
    var dragPosition by remember { mutableStateOf(Offset.Zero) }
    var hoveredDate by remember { mutableStateOf<LocalDate?>(null) }
    var moveDialogItem by remember { mutableStateOf<PlanItemV2?>(null) }

    val selectedDay = state.days.firstOrNull { it.date == state.selectedDate }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                rootOrigin = coordinates.positionInWindow()
            },
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            PlanBoardTopBar(
                refreshing = state.refreshing,
                onBack = onBack,
                onRefresh = viewModel::refresh,
            )
            if (state.days.isNotEmpty()) {
                CapacityBar(
                    plannedMinutes = state.weekPlannedMinutes,
                    capacityMinutes = state.weekCapacityMinutes,
                    overloadMinutes = state.weekOverloadMinutes,
                    canUndo = state.canUndo,
                    busy = state.refreshing || state.loading,
                    onUndo = viewModel::undo,
                    modifier = Modifier.padding(horizontal = 14.dp),
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.days, key = { it.date.toEpochDay() }) { day ->
                        DayChip(
                            day = day,
                            selected = day.date == state.selectedDate,
                            isToday = day.date == state.today,
                            isDropTarget = hoveredDate == day.date,
                            enabled = !state.refreshing,
                            onClick = { viewModel.selectDay(day.date) },
                            modifier = Modifier.onGloballyPositioned { coordinates ->
                                val position = coordinates.positionInWindow()
                                val size = coordinates.size
                                chipBounds[day.date] = Rect(
                                    position.x,
                                    position.y,
                                    position.x + size.width,
                                    position.y + size.height,
                                )
                            },
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                TargetFilterRow(
                    targets = state.targets,
                    selectedTargetId = state.selectedTargetId,
                    totalMinutes = state.weekPlannedMinutes,
                    onSelect = viewModel::selectTarget,
                )
                state.scheduleFallbackReason?.let { reason ->
                    ScheduleFallbackNote(
                        reason = reason,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                when {
                    state.loading && state.days.isEmpty() -> {
                        PlanBoardLoading(Modifier.fillMaxSize())
                    }
                    state.days.isEmpty() -> {
                        PlanBoardError(
                            message = state.error ?: "本周没有可用的计划数据。",
                            onRetry = viewModel::load,
                            onDismiss = viewModel::clearError,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 4.dp,
                                bottom = 110.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item(key = "day-header") {
                                SelectedDayHeader(
                                    date = state.selectedDate,
                                    day = selectedDay,
                                )
                            }
                            state.diff?.takeIf { !it.isEmpty }?.let { diff ->
                                item(key = "plan-diff") {
                                    PlanDiffCard(
                                        diff = diff,
                                        titlesByItemId = state.titlesByItemId,
                                        onDismiss = viewModel::clearDiff,
                                    )
                                }
                            }
                            state.error?.let { message ->
                                item(key = "error-banner") {
                                    InlineErrorBanner(
                                        message = message,
                                        onDismiss = viewModel::clearError,
                                    )
                                }
                            }
                            if (state.items.isEmpty()) {
                                item(key = "empty-day") {
                                    EmptyDayCard(
                                        filtered = state.selectedTargetId != null,
                                        onClearFilter = { viewModel.selectTarget(null) },
                                        onRefresh = viewModel::refresh,
                                    )
                                }
                            } else {
                                items(state.items, key = { it.id }) { item ->
                                    val cardTitle = state.titlesByItemId[item.id]
                                        ?: item.courseName.ifBlank { "复习计划" }
                                    PlanCard(
                                        item = item,
                                        title = cardTitle,
                                        targetLabel = state.targetLabelsByItemId[item.id].orEmpty(),
                                        isDragging = draggingItem?.id == item.id,
                                        enabled = !state.refreshing && !state.loading,
                                        onDragStart = { position ->
                                            draggingItem = item
                                            draggingTitle = cardTitle
                                            dragPosition = position
                                            hoveredDate = chipBounds.entries
                                                .firstOrNull { (_, rect) -> rect.contains(position) }
                                                ?.key
                                        },
                                        onDrag = { position ->
                                            dragPosition = position
                                            hoveredDate = chipBounds.entries
                                                .firstOrNull { (_, rect) -> rect.contains(position) }
                                                ?.key
                                        },
                                        onDragEnd = {
                                            val target = hoveredDate
                                            draggingItem = null
                                            hoveredDate = null
                                            if (target != null && target != item.planDate) {
                                                viewModel.moveToDay(item.id, target)
                                            }
                                        },
                                        onDragCancel = {
                                            draggingItem = null
                                            hoveredDate = null
                                        },
                                        onLockToggle = {
                                            viewModel.lock(item.id, !item.locked)
                                        },
                                        onRequestMove = { moveDialogItem = item },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        state.message?.let { message ->
            UndoSnackbar(
                message = message,
                canUndo = state.canUndo,
                onUndo = viewModel::undo,
                onDismiss = viewModel::clearMessage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }

        draggingItem?.let {
            Surface(
                modifier = Modifier
                    .offset {
                        val local = dragPosition - rootOrigin
                        IntOffset(
                            (local.x - 72.dp.toPx()).roundToInt(),
                            (local.y - 28.dp.toPx()).roundToInt(),
                        )
                    }
                    .widthIn(min = 160.dp, max = 220.dp)
                    .zIndex(3f),
                shape = RoundedCornerShape(16.dp),
                color = palette.card,
                border = BorderStroke(1.dp, palette.primary),
                shadowElevation = 10.dp,
            ) {
                Text(
                    text = draggingTitle,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    state.overload?.let { overload ->
        OverloadDialog(
            targetDate = overload.targetDate,
            itemTitle = overload.itemTitle,
            overflowMinutes = overload.overflowMinutes,
            onPostponeLowest = {
                viewModel.confirmOverload(OverloadChoice.POSTPONE_LOWEST)
            },
            onExtendTenMinutes = {
                viewModel.confirmOverload(OverloadChoice.EXTEND_TEN_MINUTES)
            },
            onCancel = {
                viewModel.confirmOverload(OverloadChoice.CANCEL)
            },
        )
    }

    moveDialogItem?.let { item ->
        MoveToDayDialog(
            item = item,
            days = state.days,
            onDismiss = { moveDialogItem = null },
            onSelect = { date ->
                moveDialogItem = null
                viewModel.moveToDay(item.id, date)
            },
        )
    }
}

/**
 * 正式入口的默认 ViewModel：Room 持久化 + 课表缓存空档。
 *
 * 测试/演示若需要内存种子，可直接把 [InMemoryPlanBoardRepository] 传给
 * `PlanBoardViewModel(repository)` 后再传入本 Screen。
 */
@Composable
private fun planBoardViewModel(): PlanBoardViewModel {
    val context = LocalContext.current.applicationContext
    return viewModel<PlanBoardViewModel>(factory = PlanBoardViewModel.factory(context))
}

@Composable
private fun PlanBoardTopBar(
    refreshing: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = palette.ink,
            )
        }
        Column(modifier = Modifier.weight(1f).padding(start = 2.dp)) {
            Text(
                text = "计划看板",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Text(
                text = "长按卡片拖动换天，超载时再决定",
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
            )
        }
        if (refreshing) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = palette.primary,
                )
            }
        } else {
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "按空档重新排程",
                    tint = palette.primary,
                )
            }
        }
    }
}

@Composable
private fun PlanBoardLoading(modifier: Modifier = Modifier) {
    val palette = PoxiaoThemeState.palette
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(color = palette.primary)
            Text(
                text = "正在加载本周计划",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.softText,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PlanBoardError(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    Box(
        modifier = modifier.padding(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = palette.card),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, palette.cardBorder),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "计划加载失败",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.softText,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRetry) { Text("重试") }
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
            }
        }
    }
}

@Composable
private fun InlineErrorBanner(
    message: String,
    onDismiss: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.warning.copy(alpha = 0.12f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭错误提示",
                    tint = palette.softText,
                )
            }
        }
    }
}

@Composable
private fun SelectedDayHeader(
    date: LocalDate,
    day: PlanBoardDay?,
) {
    val palette = PoxiaoThemeState.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${formatMonthDay(date)} ${weekdayLabel(date)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Text(
                text = if (day == null) {
                    "没有这一天的容量数据"
                } else {
                    "${day.itemCount} 项 · 已排 ${day.plannedMinutes} 分钟 · 可用 ${day.capacityMinutes} 分钟"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
            )
        }
        if (day != null && day.overloaded) {
            Text(
                text = "超载 ${day.overflowMinutes} 分",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = palette.warning,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun EmptyDayCard(
    filtered: Boolean,
    onClearFilter: () -> Unit,
    onRefresh: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, palette.cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (filtered) "该目标这一天没有安排" else "这一天还没有安排",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Text(
                text = if (filtered) {
                    "其他目标可能仍有计划；切回全部目标即可查看共享容量。"
                } else {
                    "可以从其他日期长按卡片拖过来，或者点「重排」按空档重新分配。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (filtered) {
                    TextButton(onClick = onClearFilter) { Text("查看全部目标") }
                }
                TextButton(onClick = onRefresh) { Text("重排本周") }
            }
        }
    }
}

@Composable
private fun UndoSnackbar(
    message: String,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = palette.card,
        border = BorderStroke(1.dp, palette.cardBorder),
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (canUndo) {
                TextButton(onClick = onUndo) {
                    Text(
                        text = "撤销",
                        color = palette.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭提示",
                    tint = palette.softText,
                )
            }
        }
    }
}

@Composable
internal fun MoveToDayDialog(
    item: PlanItemV2,
    days: List<PlanBoardDay>,
    onDismiss: () -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("移到其他日期") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(days, key = { it.date.toEpochDay() }) { day ->
                    TextButton(
                        onClick = { onSelect(day.date) },
                        enabled = !item.locked && !item.isCompleted && day.date != item.planDate,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${weekdayLabel(day.date)} ${formatBoardDate(day.date)}",
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Start,
                            )
                            Text(
                                text = "${day.plannedMinutes}/${day.capacityMinutes} 分",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.softText,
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
