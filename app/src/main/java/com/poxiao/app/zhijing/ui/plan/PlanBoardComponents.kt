package com.poxiao.app.zhijing.ui.plan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.domain.plan.PlanDiff
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val boardDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd")
private val boardMonthDayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日")
private val weekdayLabels: List<String> =
    listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

internal fun formatBoardDate(date: LocalDate): String = date.format(boardDateFormatter)

internal fun formatMonthDay(date: LocalDate): String = date.format(boardMonthDayFormatter)

internal fun weekdayLabel(date: LocalDate): String =
    weekdayLabels[(date.dayOfWeek.value - 1).coerceIn(0, weekdayLabels.lastIndex)]

/** 分钟 -> "HH:mm"；1440 显示为 24:00。 */
internal fun formatClockMinute(minute: Int): String {
    val clamped = minute.coerceIn(0, 1440)
    val hour = clamped / 60
    val rest = clamped % 60
    return hour.toString().padStart(2, '0') + ":" + rest.toString().padStart(2, '0')
}

/**
 * 7 日签中的一格。
 *
 * 视觉上区分：选中、今天、拖拽悬停目标、超载。375dp 下横向滚动，
 * 不要求 7 天同屏。
 */
@Composable
fun DayChip(
    day: PlanBoardDay,
    selected: Boolean,
    isToday: Boolean,
    isDropTarget: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    val container = when {
        isDropTarget -> palette.secondary.copy(alpha = 0.28f)
        selected -> palette.primary.copy(alpha = 0.14f)
        else -> palette.card
    }
    val borderColor = when {
        isDropTarget -> palette.warning
        selected -> palette.primary
        day.overloaded -> palette.warning.copy(alpha = 0.65f)
        else -> palette.cardBorder
    }
    val description = buildString {
        append(weekdayLabel(day.date))
        append(" ")
        append(formatBoardDate(day.date))
        if (isToday) append("，今天")
        append("，已排 ${day.plannedMinutes} 分钟，可用 ${day.capacityMinutes} 分钟")
        if (day.overloaded) append("，超载 ${day.overflowMinutes} 分钟")
        if (selected) append("，已选中")
    }

    Surface(
        modifier = modifier.semantics { contentDescription = description },
        shape = RoundedCornerShape(18.dp),
        color = container,
        border = BorderStroke(
            width = if (selected || isDropTarget) 2.dp else 1.dp,
            color = borderColor,
        ),
        tonalElevation = if (isDropTarget) 6.dp else 0.dp,
    ) {
        Column(
            modifier = Modifier
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = "查看 ${weekdayLabel(day.date)} 的计划",
                    onClick = onClick,
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = if (isToday) "今天" else weekdayLabel(day.date),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected || isToday) palette.primary else palette.softText,
                maxLines = 1,
            )
            Text(
                text = formatBoardDate(day.date),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
                maxLines = 1,
            )
            Text(
                text = "${day.plannedMinutes}/${day.capacityMinutes}",
                style = MaterialTheme.typography.labelSmall,
                color = if (day.overloaded) palette.warning else palette.softText,
                maxLines = 1,
            )
            if (day.overloaded) {
                Text(
                    text = "超载",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.warning,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 本周容量条：已排 / 可用 / 超载 + 撤销入口。 */
@Composable
fun CapacityBar(
    plannedMinutes: Int,
    capacityMinutes: Int,
    overloadMinutes: Int,
    canUndo: Boolean,
    busy: Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    val progress = if (capacityMinutes <= 0) {
        0f
    } else {
        (plannedMinutes.toFloat() / capacityMinutes).coerceIn(0f, 1f)
    }
    val summary = "已排 $plannedMinutes 分 · 可用 $capacityMinutes 分 · 超载 $overloadMinutes 分"

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        border = BorderStroke(1.dp, palette.cardBorder),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "本周容量",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink,
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (overloadMinutes > 0) palette.warning else palette.softText,
                    )
                }
                TextButton(onClick = onUndo, enabled = canUndo && !busy) {
                    Text("撤销")
                }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .semantics { contentDescription = summary },
                color = if (overloadMinutes > 0) palette.warning else palette.primary,
                trackColor = palette.cardBorder.copy(alpha = 0.3f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

/**
 * 单日计划卡。
 *
 * 长按后进入拖拽（由调用方把窗口坐标映射到日签）；
 * 右侧菜单提供“移到…”和锁定，作为无障碍备选。
 */
@Composable
fun PlanCard(
    item: PlanItemV2,
    title: String,
    targetLabel: String = "",
    isDragging: Boolean,
    enabled: Boolean,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onLockToggle: () -> Unit,
    onRequestMove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    val haptics = LocalHapticFeedback.current
    var cardOrigin by remember { mutableStateOf(Offset.Zero) }
    var menuExpanded by remember { mutableStateOf(false) }

    val timeLabel = formatClockMinute(item.startMinute) + "-" + formatClockMinute(item.endMinute)
    val courseLabel = buildString {
        if (item.courseName.isNotBlank()) {
            append(item.courseName)
            append(" · ")
        }
        append(timeLabel)
    }
    val displayTarget = targetLabel.takeIf {
        it.isNotBlank() && !it.equals(item.courseName, ignoreCase = true)
    }.orEmpty()
    val metaLabel = listOf(displayTarget, courseLabel)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    val dragEnabled = enabled && !item.locked && !item.isCompleted
    val description = buildString {
        append(title)
        append("，")
        if (displayTarget.isNotBlank()) {
            append(displayTarget)
            append("，")
        }
        append(courseLabel)
        append("，")
        append(item.minutes)
        append(" 分钟")
        if (item.reason.isNotBlank()) {
            append("，")
            append(item.reason)
        }
        if (item.locked) append("，已锁定")
        if (item.isCompleted) append("，已完成")
        append(
            if (dragEnabled) {
                "。长按可拖动到其他日期，也可用更多操作中的移到"
            } else {
                "。可用更多操作查看"
            },
        )
    }

    val dragModifier = if (dragEnabled) {
        Modifier.pointerInput(item.id, enabled) {
            var current = Offset.Zero
            detectDragGesturesAfterLongPress(
                onDragStart = { local ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    current = cardOrigin + local
                    onDragStart(current)
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    current += dragAmount
                    onDrag(current)
                },
                onDragEnd = { onDragEnd() },
                onDragCancel = { onDragCancel() },
            )
        }
    } else {
        Modifier
    }

    Card(
        modifier = modifier
            .alpha(if (isDragging) 0.55f else 1f)
            .onGloballyPositioned { coordinates ->
                cardOrigin = coordinates.positionInWindow()
            }
            .then(dragModifier)
            .semantics { contentDescription = description },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        border = BorderStroke(
            width = if (isDragging) 2.dp else 1.dp,
            color = if (isDragging) palette.primary else palette.cardBorder,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = metaLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.softText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.locked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "已锁定",
                        tint = palette.secondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        enabled = enabled,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "更多操作：锁定或移到其他日期",
                            tint = palette.softText,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (item.locked) "取消锁定" else "锁定") },
                            onClick = {
                                menuExpanded = false
                                onLockToggle()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("移到…") },
                            onClick = {
                                menuExpanded = false
                                onRequestMove()
                            },
                            enabled = !item.locked && !item.isCompleted,
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${item.minutes} 分钟",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = item.reason.ifBlank { "按当前空档安排" },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.isCompleted) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "已完成",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                    )
                }
            }
        }
    }
}

/**
 * 多考试目标筛选条。
 *
 * 只改变下方列表展示，不改变本周容量；“全部”始终可以把视图切回共享容量。
 */
@Composable
fun TargetFilterRow(
    targets: List<PlanBoardTarget>,
    selectedTargetId: String?,
    totalMinutes: Int,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (targets.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "target-all") {
            TargetChip(
                title = "全部目标",
                minutes = totalMinutes,
                itemCount = targets.sumOf { it.itemCount },
                selected = selectedTargetId == null,
                onClick = { onSelect(null) },
            )
        }
        items(targets, key = { it.id }) { target ->
            TargetChip(
                title = target.title,
                minutes = target.plannedMinutes,
                itemCount = target.itemCount,
                selected = selectedTargetId == target.id,
                onClick = { onSelect(target.id) },
            )
        }
    }
}

@Composable
private fun TargetChip(
    title: String,
    minutes: Int,
    itemCount: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) palette.primary.copy(alpha = 0.14f) else palette.card,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) palette.primary else palette.cardBorder,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) palette.primary else palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$itemCount 项 · $minutes 分",
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
                maxLines = 1,
            )
        }
    }
}

/** 无课表缓存时的降级说明：容量只按手动作息/用餐/睡眠计算。 */
@Composable
fun ScheduleFallbackNote(
    reason: String,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.warning.copy(alpha = 0.10f),
    ) {
        Text(
            text = reason,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelSmall,
            color = palette.softText,
        )
    }
}

/**
 * “本次调整”卡片：移动项 + 原因 + 增删/保留分钟 + 仍超载的日期。
 *
 * 重排和手动保存都会产出一份 [PlanDiff]；这里限制展示条数，避免 500 卡时撑满页面。
 */
@Composable
fun PlanDiffCard(
    diff: PlanDiff,
    titlesByItemId: Map<String, String>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    maxMovedRows: Int = 5,
) {
    val palette = PoxiaoThemeState.palette
    val summary = buildList {
        add("移动 ${diff.movedItemCount} 项")
        if (diff.addedItemCount > 0) {
            add("新增 ${diff.addedItemCount} 项/${diff.addedMinutes} 分")
        }
        if (diff.removedItemCount > 0) {
            add("移除 ${diff.removedItemCount} 项/${diff.removedMinutes} 分")
        }
        add("保留 ${diff.keptMinutes} 分")
        if (diff.deferredCount > 0) {
            add("顺延 ${diff.deferredCount} 项")
        }
    }.joinToString(" · ")

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "本次调整",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink,
                    )
                    Text(
                        text = if (diff.reason.isBlank()) summary else "${diff.reason} · $summary",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.softText,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭本次调整",
                        tint = palette.softText,
                    )
                }
            }

            val shown = diff.moved.take(maxMovedRows)
            for (moved in shown) {
                val movedTitle = titlesByItemId[moved.itemId]
                    ?.takeIf { it.isNotBlank() }
                    ?: moved.courseName.ifBlank { moved.sourceId }
                Column(modifier = Modifier.padding(end = 10.dp)) {
                    Text(
                        text = buildString {
                            append(movedTitle)
                            append("：")
                            append(formatBoardDate(moved.fromDate))
                            append(" ")
                            append(formatClockMinute(moved.fromStartMinute))
                            append(" → ")
                            append(formatBoardDate(moved.toDate))
                            append(" ")
                            append(formatClockMinute(moved.toStartMinute))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = moved.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.softText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (diff.moved.size > shown.size) {
                Text(
                    text = "另有 ${diff.moved.size - shown.size} 项移动未展开",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
            if (diff.overloadedDays.isNotEmpty()) {
                Text(
                    text = diff.overloadedDays.joinToString(" · ") { day ->
                        "${formatBoardDate(day.date)} 超载 ${day.overflowMinutes} 分"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.warning,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
        }
    }
}

/** 超载三选一弹窗。 */
@Composable
fun OverloadDialog(
    targetDate: LocalDate,
    itemTitle: String,
    overflowMinutes: Int,
    onPostponeLowest: () -> Unit,
    onExtendTenMinutes: () -> Unit,
    onCancel: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Dialog(onDismissRequest = onCancel) {
        Surface(
            modifier = Modifier.widthIn(min = 280.dp, max = 340.dp),
            shape = RoundedCornerShape(24.dp),
            color = palette.card,
            border = BorderStroke(1.dp, palette.cardBorder),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "这一天排满了",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                )
                Text(
                    text = "「$itemTitle」移到 ${formatMonthDay(targetDate)} 后，会超出 " +
                        "${overflowMinutes.coerceAtLeast(0)} 分钟。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
                )
                Text(
                    text = "可以顺延当天优先级最低的一项，或给这一天加时 10 分钟。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.softText,
                )
                Spacer(Modifier.height(2.dp))
                Button(
                    onClick = onPostponeLowest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("顺延最低优先级")
                }
                OutlinedButton(
                    onClick = onExtendTenMinutes,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("加时 10 分钟")
                }
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("取消移动")
                }
            }
        }
    }
}
