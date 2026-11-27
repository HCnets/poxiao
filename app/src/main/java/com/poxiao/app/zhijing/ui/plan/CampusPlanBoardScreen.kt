package com.poxiao.app.zhijing.ui.plan
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.layout.navigationBarsPadding
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.geometry.CornerRadius

import androidx.compose.foundation.BorderStroke
import kotlinx.coroutines.launch
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.zhijing.data.ZhijingRuntime
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PBlue = Color(0xFF3B7DF8)
private val PBlueDeep = Color(0xFF1F5FE0)
private val PBlueSoft = Color(0xFFEAF2FF)
private val PGreen = Color(0xFF4FAE74)
private val PGreenSoft = Color(0xFFE8F7EE)
private val POrange = Color(0xFFF08A4B)
private val POrangeSoft = Color(0xFFFFF0E2)
private val PPurple = Color(0xFF8B6FD6)
private val PPurpleSoft = Color(0xFFF0EBFF)
private val PRed = Color(0xFFE05A5A)
private val PInk = Color(0xFF17233A)
private val PSoft = Color(0xFF6B7890)
private val PBg = Color(0xFFF5F9FF)
private val PCard = Color.White
private val PLine = Color(0xFFE6EDF7)

/**
 * 计划看板：与首页/日课/答题/真题库同一套蓝白校园系统。
 *
 * 保留原有 Room 计划、拖拽换天、锁定、撤销、超载三选一、一键重排。
 */
@Composable
fun CampusPlanBoardScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    embedded: Boolean = false,
) {
    val context = LocalContext.current
    val viewModel: PlanBoardViewModel = viewModel(factory = PlanBoardViewModel.factory(context))
    val state by viewModel.state.collectAsState()

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val chipBounds = remember { mutableStateMapOf<LocalDate, Rect>() }
    var draggingItem by remember { mutableStateOf<PlanItemV2?>(null) }
    var draggingTitle by remember { mutableStateOf("") }
    var dragPosition by remember { mutableStateOf(Offset.Zero) }
    var hoveredDate by remember { mutableStateOf<LocalDate?>(null) }
    var moveDialogItem by remember { mutableStateOf<PlanItemV2?>(null) }
    var showAdjustHelp by remember { mutableStateOf(false) }
    var showAddTask by remember { mutableStateOf(false) }
    var menuItem by remember { mutableStateOf<PlanItemV2?>(null) }
    var sourceItem by remember { mutableStateOf<PlanItemV2?>(null) }
    var knowledgeCards by remember { mutableStateOf<List<KnowledgeCard>>(emptyList()) }

    LaunchedEffect(Unit) {
        knowledgeCards = withContext(Dispatchers.IO) {
            runCatching {
                ZhijingRuntime.service(context.applicationContext)
                    .listCards()
                    .getOrDefault(emptyList())
            }.getOrDefault(emptyList())
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PBg)
            .onGloballyPositioned { rootOrigin = it.positionInWindow() },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = if (embedded) 130.dp else 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (embedded) {
                item {
                    PWeekSummary(
                        planned = state.weekPlannedMinutes,
                        capacity = state.weekCapacityMinutes,
                        overload = state.weekOverloadMinutes,
                    )
                }
            } else {
                item {
                    PTopBar(
                        onBack = onBack,
                        onToday = { viewModel.selectDay(state.today) },
                    )
                }
            }
            item {
                PWeekStrip(
                    days = state.days,
                    selectedDate = state.selectedDate,
                    today = state.today,
                    hoveredDate = hoveredDate,
                    onSelect = viewModel::selectDay,
                    onBounds = { date, rect -> chipBounds[date] = rect },
                )
            }
            item {
                PDayHeader(
                    date = state.selectedDate,
                    capacity = state.days.firstOrNull { it.date == state.selectedDate }?.capacityMinutes ?: 0,
                )
            }
            state.message?.let { message ->
                item {
                    PNotice(message = message)
                }
            }
            state.error?.let { error ->
                item {
                    PNotice(message = error, error = true)
                }
            }
            if (state.loading && state.days.isEmpty()) {
                item {
                    Text(
                        "正在加载计划…",
                        modifier = Modifier.padding(24.dp),
                        style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = PSoft),
                    )
                }
            } else if (state.items.isEmpty()) {
                item {
                    PEmptyDay(
                        onRefresh = viewModel::refresh,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            } else {
                items(state.items, key = { it.id }) { item ->
                    val title = state.titlesByItemId[item.id]
                        ?: item.courseName.ifBlank { "复习计划" }
                    PTimelineCard(
                        item = item,
                        title = title,
                        isDragging = draggingItem?.id == item.id,
                        enabled = !state.refreshing && !state.loading,
                        onDragStart = { position ->
                            draggingItem = item
                            draggingTitle = title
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
                        onOpenMenu = { menuItem = item },
                    )
                }
                item {
                    PAddTaskButton(
                        onClick = { showAddTask = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
            if (!embedded) {
                item {
                    PWeekSummary(
                        planned = state.weekPlannedMinutes,
                        capacity = state.weekCapacityMinutes,
                        overload = state.weekOverloadMinutes,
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
                    Surface(
                        onClick = { showAdjustHelp = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = PBlueSoft,
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = PBlue,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    "调整计划",
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PBlueDeep,
                                    ),
                                )
                                Text(
                                    "手动拖动，灵活调整",
                                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PSoft),
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = { viewModel.refresh() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = PBlue,
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    "一键重排",
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    ),
                                )
                                Text(
                                    "智能优化，更高效率",
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = 9.sp,
                                        color = Color.White.copy(alpha = 0.8f),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
            item {
                PQuote(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .height(94.dp),
                )
            }
        }

        state.message?.let { message ->
            PUndoBar(
                message = message,
                canUndo = state.canUndo,
                onUndo = viewModel::undo,
                onDismiss = viewModel::clearMessage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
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
                shape = RoundedCornerShape(14.dp),
                color = PCard,
                border = BorderStroke(1.dp, PBlue),
                shadowElevation = 10.dp,
            ) {
                Text(
                    text = draggingTitle,
                    modifier = Modifier.padding(12.dp),
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = PInk,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (showAddTask) {
        PAddTaskDialog(
            targets = state.targets,
            defaultCourse = state.targets.firstOrNull()?.courseName ?: "",
            defaultDate = state.selectedDate,
            days = state.days.map { it.date },
            cards = knowledgeCards,
            onDismiss = { showAddTask = false },
            onSave = { title, course, date, startMinute, minutes, kind, linkedCardTitle ->
                viewModel.addManualItem(title, course, date, startMinute, minutes, kind, linkedCardTitle)
                showAddTask = false
            },
        )
    }
    menuItem?.let { item ->
        PTaskMenuSheet(
            item = item,
            title = state.titlesByItemId[item.id] ?: item.courseName,
            onDismiss = { menuItem = null },
            onLockToggle = {
                viewModel.lock(item.id, !item.locked)
                menuItem = null
            },
            onMove = {
                menuItem = null
                moveDialogItem = item
            },
            onDelete = {
                menuItem = null
                viewModel.deleteItem(item.id)
            },
            onSource = {
                menuItem = null
                sourceItem = item
            },
        )
    }
    sourceItem?.let { item ->
        PSourceDialog(
            item = item,
            title = state.titlesByItemId[item.id] ?: item.courseName,
            onDismiss = { sourceItem = null },
        )
    }
    state.overload?.let { overload ->
        POverloadDialog(
            targetDate = overload.targetDate,
            itemTitle = overload.itemTitle,
            overflowMinutes = overload.overflowMinutes,
            onPostponeLowest = { viewModel.confirmOverload(OverloadChoice.POSTPONE_LOWEST) },
            onExtendTenMinutes = { viewModel.confirmOverload(OverloadChoice.EXTEND_TEN_MINUTES) },
            onCancel = { viewModel.confirmOverload(OverloadChoice.CANCEL) },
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
    if (showAdjustHelp) {
        AlertDialog(
            onDismissRequest = { showAdjustHelp = false },
            title = { Text("调整计划") },
            text = { Text("长按任意任务卡片，拖到上方日期条即可换天；卡片右侧菜单可锁定或移到其他日期。") },
            confirmButton = {
                TextButton(onClick = { showAdjustHelp = false }) { Text("知道了") }
            },
        )
    }
}

@Composable
private fun PTopBar(
    onBack: () -> Unit,
    onToday: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color(0xFFEAF4FF), PBg)),
            )
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = PInk)
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "计划看板",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PInk,
                    ),
                )
                Text(
                    "合理安排每一天，让努力更有方向",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PSoft),
                )
            }
            Surface(
                onClick = onToday,
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, PLine),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = PBlue,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "回到今天",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PBlue),
                    )
                }
            }
        }
    }
}

@Composable
private fun PWeekStrip(
    days: List<PlanBoardDay>,
    selectedDate: LocalDate,
    today: LocalDate,
    hoveredDate: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    onBounds: (LocalDate, Rect) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        days.forEach { day ->
            val selected = day.date == selectedDate
            val isToday = day.date == today
            val hovered = day.date == hoveredDate
            val dot = when {
                day.overloaded -> PRed
                day.capacityMinutes > 0 -> PGreen
                else -> PSoft
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            selected -> PBlue
                            hovered -> PBlueSoft
                            else -> Color.White
                        },
                    )
                    .onGloballyPositioned { coordinates ->
                        val position = coordinates.positionInWindow()
                        onBounds(
                            day.date,
                            Rect(
                                position.x,
                                position.y,
                                position.x + coordinates.size.width,
                                position.y + coordinates.size.height,
                            ),
                        )
                    }
                    .clickable { onSelect(day.date) }
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (isToday) "今天" else weekdayLabel(day.date),
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (selected) Color.White else PSoft,
                    ),
                    maxLines = 1,
                )
                Text(
                    "${day.date.dayOfMonth}",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (selected) Color.White else PInk,
                    ),
                )
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (selected) Color.White else dot),
                )
                Text(
                    "已排${day.plannedMinutes}",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 7.sp,
                        color = if (selected) Color.White.copy(alpha = 0.85f) else PSoft,
                    ),
                    maxLines = 1,
                )
                Text(
                    "可用${day.capacityMinutes}",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 7.sp,
                        color = if (selected) Color.White.copy(alpha = 0.85f) else PSoft,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PDayHeader(
    date: LocalDate,
    capacity: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "${date.monthValue}月${date.dayOfMonth}日 ${weekdayLabel(date)}",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PInk,
                ),
            )
            Text(
                "计划有序，前进的每一步都算数",
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PSoft),
            )
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = PBlueSoft,
        ) {
            Text(
                "总可用时长 $capacity 分钟",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PBlueDeep),
            )
        }
    }
}

@Composable
private fun PTimelineCard(
    item: PlanItemV2,
    title: String,
    isDragging: Boolean,
    enabled: Boolean,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var cardOrigin by remember { mutableStateOf(Offset.Zero) }
    val dragEnabled = enabled && !item.locked && !item.isCompleted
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
    val course = item.courseName.ifBlank { "复习" }
    val (courseBg, courseFg) = when (course.hashCode() and 3) {
        0 -> PBlueSoft to PBlueDeep
        1 -> PGreenSoft to PGreen
        2 -> POrangeSoft to POrange
        else -> PPurpleSoft to PPurple
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier.width(44.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                formatClockMinute(item.startMinute),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = PInk,
                ),
            )
            Text(
                formatClockMinute(item.endMinute),
                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PSoft),
            )
        }
        Column(
            modifier = Modifier
                .width(18.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(PBlue),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .weight(1f)
                    .background(PLine),
            )
        }
        Card(
            modifier = Modifier
                .weight(1f)
                .alpha(if (isDragging) 0.55f else 1f)
                .onGloballyPositioned { cardOrigin = it.positionInWindow() }
                .then(dragModifier)
                .semantics {
                    contentDescription = "$title，${course}，${item.minutes} 分钟"
                },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PCard),
            border = BorderStroke(
                if (isDragging) 1.5.dp else 0.8.dp,
                if (isDragging) PBlue else PLine,
            ),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        course,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(courseBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = courseFg,
                        ),
                        maxLines = 1,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${item.minutes} 分钟",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PInk,
                        ),
                    )
                    if (item.locked) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "已锁定",
                            tint = PSoft,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenMenu,
                        enabled = enabled,
                        modifier = Modifier.size(24.dp),
                    ) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "更多操作",
                            tint = PSoft,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    title,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = PInk,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    item.reason.ifBlank { "按当前空档安排" },
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PSoft),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PWeekSummary(
    planned: Int,
    capacity: Int,
    overload: Int,
) {
    val total = (capacity + overload).coerceAtLeast(1)
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(PCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "本周学习情况",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PInk,
                ),
                modifier = Modifier.weight(1f),
            )
            Text(
                "一周一小步，离目标更近一步",
                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PSoft),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PWeekStat("已排分钟", planned, PBlue, planned.toFloat() / total, Modifier.weight(1f))
            PWeekStat("可用分钟", capacity, PGreen, capacity.toFloat() / total, Modifier.weight(1f))
            PWeekStat("超载分钟", overload, PRed, overload.toFloat() / total, Modifier.weight(1f))
        }
    }
}

@Composable
private fun PWeekStat(
    label: String,
    value: Int,
    color: Color,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            "$value",
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = color,
            ),
        )
        Text(
            label,
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PSoft),
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(PLine),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun PQuote(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(PBlueSoft),
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(com.poxiao.app.R.drawable.home_quote_bg),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = 0.18f)),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                "“好的计划，是把理想变成日常。”",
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

@Composable
private fun PEmptyDay(
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(PCard)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "今天还没有安排",
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PInk,
            ),
        )
        Text(
            "去今日学习生成任务，或一键重排。",
            style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = PSoft),
        )
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onRefresh) { Text("一键重排") }
    }
}

@Composable
private fun PNotice(message: String, error: Boolean = false) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (error) Color(0xFFFDE8E8) else PBlueSoft,
    ) {
        Text(
            message,
            modifier = Modifier.padding(12.dp),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 11.sp,
                color = if (error) PRed else PBlueDeep,
            ),
        )
    }
}

@Composable
private fun PUndoBar(
    message: String,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = PInk,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                message,
                style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = Color.White),
                modifier = Modifier.weight(1f),
            )
            if (canUndo) {
                TextButton(onClick = onUndo) {
                    Text("撤销", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = Color(0xFFD8B978)))
                }
            }
            TextButton(onClick = onDismiss) {
                Text("关闭", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f)))
            }
        }
    }
}

@Composable
private fun PAddTaskButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .drawBehind {
                drawRoundRect(
                    color = PLine,
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                    ),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                )
            }
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, tint = PBlue, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            "添加任务",
            style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PBlue),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PAddTaskDialog(
    targets: List<PlanBoardTarget>,
    defaultCourse: String,
    defaultDate: LocalDate,
    days: List<LocalDate>,
    cards: List<KnowledgeCard>,
    onDismiss: () -> Unit,
    onSave: (String, String, LocalDate, Int, Int, PlanItemKind, String) -> Unit,
) {
    var course by remember { mutableStateOf(defaultCourse) }
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(defaultDate) }
    var startText by remember { mutableStateOf("07:30") }
    var minutesText by remember { mutableStateOf("60") }
    var kind by remember { mutableStateOf(PlanItemKind.REVIEW) }
    var dateMenu by remember { mutableStateOf(false) }
    var courseMenu by remember { mutableStateOf(false) }
    var cardMenu by remember { mutableStateOf(false) }
    var selectedCardId by remember { mutableStateOf<String?>(null) }
    val selectedCard = cards.firstOrNull { it.id == selectedCardId }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(PBg)
                .imePadding(),
            color = PBg,
        ) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = PInk)
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "添加任务",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PInk,
                            ),
                        )
                        Text(
                            "合理安排每一次学习，让进步看得见",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PSoft),
                        )
                    }
                    Spacer(Modifier.width(48.dp))
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PFormCard {
                        PFieldLabel("课程", Icons.Rounded.School)
                        Box {
                            PFormValue(
                                text = course.ifBlank { "选择课程" },
                                onClick = { courseMenu = true },
                            )
                            DropdownMenu(expanded = courseMenu, onDismissRequest = { courseMenu = false }) {
                                targets.map { it.courseName }.distinct().forEach { name ->
                                    DropdownMenuItem(
                                        text = { Text(name) },
                                        onClick = { course = name; courseMenu = false },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        PFieldLabel("任务名", Icons.Outlined.Edit)
                        OutlinedTextField(
                            value = title,
                            onValueChange = { if (it.length <= 30) title = it },
                            placeholder = { Text("请输入任务名", color = PSoft, fontSize = 13.sp) },
                            supportingText = {
                                Text(
                                    "例如：真题第一套 · 选择题 · ${title.length}/30",
                                    color = PSoft,
                                    fontSize = 9.sp,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = planFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        PFieldLabel("日期", Icons.Rounded.CalendarMonth)
                        Box {
                            PFormValue(
                                text = "${date.year}年${date.monthValue}月${date.dayOfMonth}日 ${weekdayLabel(date)}",
                                onClick = { dateMenu = true },
                            )
                            DropdownMenu(expanded = dateMenu, onDismissRequest = { dateMenu = false }) {
                                days.forEach { day ->
                                    DropdownMenuItem(
                                        text = { Text("${day.monthValue}月${day.dayOfMonth}日 ${weekdayLabel(day)}") },
                                        onClick = { date = day; dateMenu = false },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        PFieldLabel("开始时间", Icons.Rounded.AccessTime)
                        OutlinedTextField(
                            value = startText,
                            onValueChange = { startText = it.take(5) },
                            placeholder = { Text("07:30", color = PSoft, fontSize = 13.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            colors = planFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        PFieldLabel("预计分钟", Icons.Outlined.Timer)
                        OutlinedTextField(
                            value = minutesText,
                            onValueChange = { minutesText = it.filter(Char::isDigit).take(3) },
                            supportingText = { Text("建议 15-120 分钟，合理安排更高效", color = PSoft, fontSize = 9.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            colors = planFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        PFieldLabel("任务类型", Icons.Rounded.Info)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PKindChip("复习", PlanItemKind.REVIEW, kind) { kind = it }
                            PKindChip("练习", PlanItemKind.PRACTICE, kind) { kind = it }
                            PKindChip("刷题", PlanItemKind.EXAM_SIM, kind) { kind = it }
                        }
                        Spacer(Modifier.height(10.dp))
                        PFieldLabel("关联知识卡", Icons.Rounded.School)
                        Box {
                            PFormValue(
                                text = selectedCard?.title ?: "不关联",
                                onClick = { cardMenu = true },
                            )
                            DropdownMenu(expanded = cardMenu, onDismissRequest = { cardMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("不关联") },
                                    onClick = { selectedCardId = null; cardMenu = false },
                                )
                                cards.take(30).forEach { card ->
                                    DropdownMenuItem(
                                        text = { Text(card.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        onClick = { selectedCardId = card.id; cardMenu = false },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "手动任务会进入当前日期的看板；选择知识卡后，任务来源会保留关联信息。",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PSoft),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(0.8.dp, PLine),
                        ) {
                            Text(
                                "取消",
                                modifier = Modifier.padding(vertical = 14.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = PInk),
                            )
                        }
                        Surface(
                            onClick = {
                                val minutes = minutesText.toIntOrNull()?.coerceIn(15, 120) ?: 60
                                val parts = startText.split(":")
                                val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
                                val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 30
                                onSave(
                                    title.ifBlank { "手动任务" },
                                    course,
                                    date,
                                    hour * 60 + minute,
                                    minutes,
                                    kind,
                                    selectedCard?.title.orEmpty(),
                                )
                            },
                            modifier = Modifier.weight(1.4f),
                            shape = RoundedCornerShape(14.dp),
                            color = PBlue,
                        ) {
                            Text(
                                "保存任务",
                                modifier = Modifier.padding(vertical = 14.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                ),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun PFormCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
private fun PFieldLabel(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = PBlue, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PInk),
        )
    }
}

@Composable
private fun PFormValue(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF5F9FF))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            modifier = Modifier.weight(1f),
            style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = PInk),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = PSoft,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun PKindChip(
    label: String,
    value: PlanItemKind,
    selected: PlanItemKind,
    onSelect: (PlanItemKind) -> Unit,
) {
    val active = value == selected
    Surface(
        onClick = { onSelect(value) },
        shape = RoundedCornerShape(10.dp),
        color = if (active) PBlueSoft else Color(0xFFF5F9FF),
        border = BorderStroke(1.dp, if (active) PBlue.copy(alpha = 0.45f) else PLine),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) PBlueDeep else PSoft,
            ),
        )
    }
}

@Composable
private fun planFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PBlue,
    unfocusedBorderColor = PLine,
    focusedContainerColor = Color(0xFFF5F9FF),
    unfocusedContainerColor = Color(0xFFF5F9FF),
    focusedTextColor = PInk,
    unfocusedTextColor = PInk,
    cursorColor = PBlue,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PTaskMenuSheet(
    item: PlanItemV2,
    title: String,
    onDismiss: () -> Unit,
    onLockToggle: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onSource: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "任务菜单",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PInk,
                ),
            )
            Text(
                "$title · ${item.courseName}",
                style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = PSoft),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF5F9FF))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = PBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("锁定", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PInk)
                    Text("开启后任务将无法被删除或修改", fontSize = 9.sp, color = PSoft)
                }
                Switch(
                    checked = item.locked,
                    onCheckedChange = { onLockToggle() },
                    colors = SwitchDefaults.colors(checkedTrackColor = PBlue),
                )
            }
            PMenuRow("移到其他日期", "选择一个新的日期来安排此任务", Icons.Rounded.CalendarMonth, PBlue, onMove)
            PMenuRow("删除", "删除后将无法恢复", Icons.Rounded.Delete, PRed, onDelete, danger = true)
            PMenuRow("查看来源", "查看该任务的创建来源", Icons.Rounded.Info, PGreen, onSource)
            Surface(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF5F9FF),
            ) {
                Text(
                    "取消",
                    modifier = Modifier.padding(vertical = 12.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = PBlue),
                )
            }
        }
    }
}

@Composable
private fun PMenuRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (danger) Color(0xFFFDF2F2) else Color(0xFFF5F9FF))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (danger) PRed else PInk)
            Text(subtitle, fontSize = 9.sp, color = PSoft)
        }
        Icon(
            Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = PSoft,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun PSourceDialog(
    item: PlanItemV2,
    title: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("任务来源") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("任务：$title", fontSize = 13.sp, color = PInk)
                Text("课程：${item.courseName}", fontSize = 12.sp, color = PSoft)
                Text("来源类型：${item.sourceType.name}", fontSize = 12.sp, color = PSoft)
                Text("来源 ID：${item.sourceId}", fontSize = 11.sp, color = PSoft)
                Text("安排理由：${item.reason.ifBlank { "—" }}", fontSize = 12.sp, color = PSoft)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("知道了") } },
    )
}

@Composable
private fun POverloadDialog(
    targetDate: LocalDate,
    itemTitle: String,
    overflowMinutes: Int,
    onPostponeLowest: () -> Unit,
    onExtendTenMinutes: () -> Unit,
    onCancel: () -> Unit,
) {
    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            shadowElevation = 16.dp,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFDE8E8)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("!", color = PRed, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "目标日已满",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PInk,
                    ),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "「$itemTitle」需要 ${overflowMinutes} 分钟，${targetDate.monthValue}月${targetDate.dayOfMonth}日 的可用时长已不足。",
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, lineHeight = 17.sp, color = PSoft),
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF5F9FF),
                    ) {
                        Text(
                            "取消",
                            modifier = Modifier.padding(vertical = 10.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PInk),
                        )
                    }
                    Surface(
                        onClick = onExtendTenMinutes,
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(0.8.dp, PBlue.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            "加时 10 分钟",
                            modifier = Modifier.padding(vertical = 10.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PBlue),
                        )
                    }
                    Surface(
                        onClick = onPostponeLowest,
                        modifier = Modifier.weight(1.6f),
                        shape = RoundedCornerShape(12.dp),
                        color = PBlue,
                    ) {
                        Text(
                            "顺延最低优先级",
                            modifier = Modifier.padding(vertical = 10.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White),
                        )
                    }
                }
            }
        }
    }
}
