package com.poxiao.app.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.R
import com.poxiao.app.todo.TodoPriority
import com.poxiao.app.todo.TodoQuadrant
import com.poxiao.app.todo.TodoSubtask
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.zhijing.integration.completeTodoAndWriteBack
import com.poxiao.app.zhijing.integration.writeBackTodoCompletion
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import kotlinx.coroutines.launch

private val TBlue = Color(0xFF3B7DF8)
private val TBlueDeep = Color(0xFF1F5FE0)
private val TBlueSoft = Color(0xFFEAF2FF)
private val TGreen = Color(0xFF4FAE74)
private val TGreenSoft = Color(0xFFE8F7EE)
private val TOrange = Color(0xFFF08A4B)
private val TOrangeSoft = Color(0xFFFFF0E2)
private val TRed = Color(0xFFE05A5A)
private val TRedSoft = Color(0xFFFDE8E8)
private val TPurple = Color(0xFF8B6FD6)
private val TPurpleSoft = Color(0xFFF0EBFF)
private val TInk = Color(0xFF17233A)
private val TSoft = Color(0xFF6B7890)
private val TBg = Color(0xFFF5F9FF)
private val TCard = Color.White
private val TLine = Color(0xFFE6EDF7)
private val tShortDate = DateTimeFormatter.ofPattern("M月d日")
private val tWeekday = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

private enum class TodoRoute { List, Editor, Focus }
private enum class TodoFilterDialog { QUADRANT, LIST, GOAL, TAG, DATE, MORE }
private enum class TodoEditorPicker { DUE, REMINDER, REPEAT, LIST }
private enum class TodoListFilter(val label: String) {
    TODAY("今天"),
    ALL("全部"),
    DONE("已完成"),
    QUADRANT("四象限"),
}

@Composable
internal fun CampusTodoScreen(
    active: Boolean = true,
    onOpenPomodoro: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("todo_board", Context.MODE_PRIVATE) }
    val tasks = remember { mutableStateListOf<TodoTask>() }
    var route by remember { mutableStateOf(TodoRoute.List) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var focusTaskId by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf(TodoListFilter.TODAY) }
    var showFilter by remember { mutableStateOf(false) }
    var filterQuadrant by remember { mutableStateOf<TodoQuadrant?>(null) }
    var filterList by remember { mutableStateOf<String?>(null) }
    var filterGoal by remember { mutableStateOf("全部") }
    var filterTag by remember { mutableStateOf<String?>(null) }
    var filterDate by remember { mutableStateOf("全部") }
    var filterPriority by remember { mutableStateOf<TodoPriority?>(null) }
    var filterStatus by remember { mutableStateOf("全部") }
    var editMode by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun reload() {
        tasks.clear()
        tasks.addAll(loadTodoTasks(prefs))
    }
    LaunchedEffect(active) { if (active) reload() }

    fun persist() = saveTodoTasks(prefs, tasks)

    fun toggle(task: TodoTask) {
        val index = tasks.indexOfFirst { it.id == task.id }
        if (index < 0) return
        val updated = tasks[index].copy(
            done = !tasks[index].done,
            completedAt = if (!tasks[index].done) todoCompletionStamp() else "",
        )
        tasks[index] = updated
        persist()
        if (updated.done) {
            scope.launch {
                runCatching { completeTodoAndWriteBack(context, updated.id) }
                reload()
            }
        }
    }

    fun delete(task: TodoTask) {
        tasks.removeAll { it.id == task.id }
        persist()
    }

    fun postpone(task: TodoTask) {
        if (!task.allowPostpone) {
            Toast.makeText(context, "这条任务已设为不可顺延", Toast.LENGTH_SHORT).show()
            return
        }
        val index = tasks.indexOfFirst { it.id == task.id }
        if (index < 0) return
        postponeTodoTask(tasks, index)
        persist()
    }

    fun saveTask(task: TodoTask, isNew: Boolean) {
        if (isNew) {
            tasks.add(0, task)
        } else {
            val index = tasks.indexOfFirst { it.id == task.id }
            if (index >= 0) tasks[index] = task
        }
        persist()
        route = TodoRoute.List
        editingId = null
    }

    val now = LocalDateTime.now()
    val today = now.toLocalDate()
    val allToday = tasks.filter { task ->
        dueDateOf(task, now)?.isEqual(today) == true || task.dueText.contains("今天")
    }.let { if (it.isEmpty()) tasks else it }
    val doneCount = allToday.count { it.done }
    val inProgress = allToday.count { !it.done && it.focusCount > 0 }
    val overdue = tasks.filter { task ->
        val due = dueDateOf(task, now)
        !task.done && due != null && due.isBefore(today)
    }

    val filtered = remember(
        tasks.toList(), filter, filterQuadrant, filterList, filterGoal, filterTag, filterDate,
        filterPriority, filterStatus, now,
    ) {
        tasks.toList()
            .filter { task ->
                when (filter) {
                    TodoListFilter.TODAY -> {
                        val due = dueDateOf(task, now)
                        task.dueText.contains("今天") || due?.isEqual(today) == true
                    }
                    TodoListFilter.ALL -> true
                    TodoListFilter.DONE -> task.done
                    TodoListFilter.QUADRANT -> true
                }
            }
            .filter { task -> filterQuadrant == null || task.quadrant == filterQuadrant }
            .filter { task -> filterList == null || task.listName == filterList }
            .filter { task ->
                when (filterGoal) {
                    "有目标" -> task.focusGoal > 0
                    "未达成" -> task.focusGoal > 0 && task.focusCount < task.focusGoal
                    "已达成" -> task.focusGoal > 0 && task.focusCount >= task.focusGoal
                    else -> true
                }
            }
            .filter { task -> filterTag == null || filterTag in task.tags }
            .filter { task -> filterPriority == null || task.priority == filterPriority }
            .filter { task ->
                when (filterStatus) {
                    "未完成" -> !task.done
                    "已完成" -> task.done
                    else -> true
                }
            }
            .filter { task ->
                when (filterDate) {
                    "今天" -> {
                        val due = dueDateOf(task, now)
                        task.dueText.contains("今天") || due?.isEqual(today) == true
                    }
                    "本周" -> {
                        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                        val due = dueDateOf(task, now)
                        due != null && !due.isBefore(monday) && !due.isAfter(monday.plusDays(6))
                    }
                    "逾期" -> {
                        val due = dueDateOf(task, now)
                        !task.done && due != null && due.isBefore(today)
                    }
                    else -> true
                }
            }
            .sortedWith(compareByDescending<TodoTask> { it.pinned })
    }

    val allTags = tasks.flatMap { it.tags }.distinct().sorted()
    val allLists = tasks.map { it.listName }.distinct().sorted()

    when (route) {
        TodoRoute.List -> CampusTodoListPage(
            today = today,
            todayTotal = allToday.size,
            doneCount = doneCount,
            inProgress = inProgress,
            overdueCount = overdue.size,
            overdueTask = overdue.firstOrNull(),
            filter = filter,
            tasks = filtered,
            allTasksCount = tasks.size,
            doneTotal = tasks.count { it.done },
            onFilterChange = { filter = it },
            onOpenFilter = { showFilter = true },
            onToggle = ::toggle,
            onEdit = { task ->
                editingId = task.id
                route = TodoRoute.Editor
            },
            onPostpone = ::postpone,
            onBindFocus = { task ->
                focusTaskId = task.id
                route = TodoRoute.Focus
            },
            onDelete = ::delete,
            onAdd = {
                editingId = null
                route = TodoRoute.Editor
            },
            onFocus = {
                focusTaskId = null
                route = TodoRoute.Focus
            },
            editMode = editMode,
            onToggleEditMode = { editMode = !editMode },
            modifier = modifier,
        )

        TodoRoute.Editor -> CampusTodoEditorPage(
            task = tasks.firstOrNull { it.id == editingId },
            onBack = { route = TodoRoute.List; editingId = null },
            onSave = ::saveTask,
            onDelete = { task -> delete(task); route = TodoRoute.List; editingId = null },
            modifier = modifier,
        )

        TodoRoute.Focus -> CampusTodoFocusPage(
            tasks = tasks.filter { !it.done },
            initialTaskId = focusTaskId,
            onBack = { route = TodoRoute.List; focusTaskId = null },
            onAddTask = { focusTaskId = null; editingId = null; route = TodoRoute.Editor },
            onStart = { task, minutes, strict, ambient, autoNext, taskReminder ->
                val focusPrefs = context.getSharedPreferences("focus_bridge", Context.MODE_PRIVATE)
                bindTodoTaskToPomodoro(focusPrefs, task)
                val sessionPrefs = context.getSharedPreferences("pomodoro_session", Context.MODE_PRIVATE)
                savePomodoroSession(
                    sessionPrefs,
                    PomodoroSession(
                        mode = PomodoroMode.Focus,
                        presetTitle = "$minutes 分钟",
                        presetSeconds = minutes * 60,
                        leftSeconds = minutes * 60,
                        running = true,
                        autoNext = autoNext,
                        strictMode = strict,
                        boundTask = task.title,
                        sound = "校园白噪",
                        ambientOn = ambient,
                        focusMinutes = 125,
                        cycles = 4,
                        customMinutes = minutes,
                        customSeconds = 0,
                        onlyPendingGoalTasks = true,
                        taskReminder = taskReminder,
                        markTaskDone = true,
                        screenOn = false,
                    ),
                )
                onOpenPomodoro()
            },
            modifier = modifier,
        )
    }

    if (showFilter) {
        CampusTodoFilterSheet(
            quadrant = filterQuadrant,
            list = filterList,
            goal = filterGoal,
            tag = filterTag,
            date = filterDate,
            priority = filterPriority,
            status = filterStatus,
            allTags = allTags,
            allLists = allLists,
            resultCount = filtered.size,
            onQuadrant = { filterQuadrant = it },
            onList = { filterList = it },
            onGoal = { filterGoal = it },
            onTag = { filterTag = it },
            onDate = { filterDate = it },
            onPriority = { filterPriority = it },
            onStatus = { filterStatus = it },
            onApply = {
                showFilter = false
                if (filterDate != "全部" || filterQuadrant != null || filterList != null ||
                    filterTag != null || filterGoal != "全部" || filterPriority != null ||
                    filterStatus != "全部"
                ) {
                    filter = TodoListFilter.ALL
                }
            },
            onDismiss = { showFilter = false },
        )
    }
}

private fun dueDateOf(task: TodoTask, now: LocalDateTime): LocalDate? =
    runCatching { parseTodoDateTime(task.dueText, now)?.toLocalDate() }.getOrNull()

@Composable
private fun CampusTodoListPage(
    today: LocalDate,
    todayTotal: Int,
    doneCount: Int,
    inProgress: Int,
    overdueCount: Int,
    overdueTask: TodoTask?,
    filter: TodoListFilter,
    tasks: List<TodoTask>,
    allTasksCount: Int,
    doneTotal: Int,
    onFilterChange: (TodoListFilter) -> Unit,
    onOpenFilter: () -> Unit,
    onToggle: (TodoTask) -> Unit,
    onEdit: (TodoTask) -> Unit,
    onPostpone: (TodoTask) -> Unit,
    onBindFocus: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onAdd: () -> Unit,
    onFocus: () -> Unit,
    editMode: Boolean,
    onToggleEditMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(TBg),
        contentPadding = PaddingValues(bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            TodoHero(
                today = today,
                total = todayTotal,
                done = doneCount,
                inProgress = inProgress,
                overdue = overdueCount,
                editMode = editMode,
                onToggleEditMode = onToggleEditMode,
            )
        }
        item {
            if (overdueTask != null) {
                OverdueBanner(count = overdueCount, task = overdueTask, onClick = onOpenFilter)
            } else {
                NoOverdueBanner()
            }
        }
        item {
            TodoFilterRow(
                filter = filter,
                allCount = allTasksCount,
                todayCount = todayTotal,
                doneCount = doneTotal,
                onFilterChange = onFilterChange,
                onOpenFilter = onOpenFilter,
            )
        }
        if (tasks.isEmpty()) {
            item {
                EmptyTodoCard(onAdd = onAdd)
            }
        } else if (filter == TodoListFilter.QUADRANT) {
            TodoQuadrant.entries.forEach { quadrant ->
                val group = tasks.filter { it.quadrant == quadrant }
                if (group.isNotEmpty()) {
                    item(key = "q_${quadrant.name}") {
                        Text(
                            quadrant.title,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TInk,
                            ),
                        )
                    }
                    items(group, key = { it.id + "_" + quadrant.name }) { task ->
                        CampusTodoTaskCard(
                            task = task,
                            editMode = editMode,
                            onToggle = { onToggle(task) },
                            onEdit = { onEdit(task) },
                            onPostpone = { onPostpone(task) },
                            onBindFocus = { onBindFocus(task) },
                            onDelete = { onDelete(task) },
                        )
                    }
                }
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                CampusTodoTaskCard(
                    task = task,
                    editMode = editMode,
                    onToggle = { onToggle(task) },
                    onEdit = { onEdit(task) },
                    onPostpone = { onPostpone(task) },
                    onBindFocus = { onBindFocus(task) },
                    onDelete = { onDelete(task) },
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionCard(
                    title = "新增任务",
                    subtitle = "把想法落成行动",
                    icon = Icons.Outlined.Add,
                    tint = TBlue,
                    bg = TBlueSoft,
                    onClick = onAdd,
                    modifier = Modifier.weight(1f),
                )
                ActionCard(
                    title = "开始专注",
                    subtitle = "25 分钟 · 番茄钟",
                    icon = Icons.Outlined.PlayArrow,
                    tint = TBlueDeep,
                    bg = TBlueSoft,
                    onClick = onFocus,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(82.dp)
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                Image(
                    painter = painterResource(R.drawable.home_quote_bg),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(listOf(Color(0x66FFFFFF), Color(0x11FFFFFF))),
                    ),
                )
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        "“自律不是束缚，而是通往选择的自由。”",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TInk,
                        ),
                    )
                    Text(
                        "南工破晓 · 陪你走过每一次考试",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft),
                    )
                }
            }
        }
    }
}

@Composable
private fun TodoHero(
    today: LocalDate,
    total: Int,
    done: Int,
    inProgress: Int,
    overdue: Int,
    editMode: Boolean,
    onToggleEditMode: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().height(292.dp)) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color(0x22FFFFFF), Color(0x66F5F9FF), TBg),
                ),
            ),
        )
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${today.format(tShortDate)} ${tWeekday[today.dayOfWeek.value - 1]}",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = TSoft),
                    )
                    Text(
                        "待办事项",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 29.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TInk,
                        ),
                    )
                    Text(
                        "把今天的计划，变成明天的底气。",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = TSoft),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "南工破晓",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TInk,
                        ),
                    )
                    Text(
                        "让每一次努力\n都看见方向",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 9.sp,
                            lineHeight = 13.sp,
                            color = TSoft,
                            textAlign = TextAlign.End,
                        ),
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        onClick = onToggleEditMode,
                        shape = RoundedCornerShape(9.dp),
                        color = Color.White.copy(alpha = 0.86f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (editMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = TBlueDeep,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                if (editMode) "完成编辑" else "切换为编辑",
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TBlueDeep,
                                ),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White.copy(alpha = 0.95f),
                    shadowElevation = 2.dp,
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressRing(done = done, total = total)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    "今日完成进度",
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = TInk,
                                    ),
                                )
                                Text(
                                    if (done >= total && total > 0) "今日计划已完成，继续保持！" else "保持节奏，稳步向前",
                                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            HeroMetric("$total", "今日计划", TInk, Modifier.weight(1f))
                            HeroMetric("$done", "已完成", TGreen, Modifier.weight(1f))
                            HeroMetric("$inProgress", "进行中", TBlue, Modifier.weight(1f))
                            HeroMetric("$overdue", "逾期", TRed, Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.width(4.dp))
                Box(modifier = Modifier.width(110.dp).height(120.dp)) {
                    Image(
                        painter = painterResource(R.drawable.todo_mascot),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                    if (total > 0 && done <= total) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopCenter),
                            shape = RoundedCornerShape(9.dp),
                            color = Color.White.copy(alpha = 0.92f),
                        ) {
                            Text(
                                if (done > 0) "今日计划已完成一半\n继续加油！" else "今天也要加油呀！",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                textAlign = TextAlign.Center,
                                style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = TInk),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressRing(done: Int, total: Int) {
    val progress = if (total <= 0) 0f else done.toFloat() / total
    Box(contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(58.dp)) {
            val stroke = 6.dp.toPx()
            drawArc(
                color = Color(0xFFE8F0FD),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
            drawArc(
                color = TBlue,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
        }
        Text(
            "$done/$total",
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TBlueDeep,
            ),
        )
    }
}

@Composable
private fun HeroMetric(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = color,
            ),
        )
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = TSoft), maxLines = 1)
    }
}

@Composable
private fun OverdueBanner(count: Int, task: TodoTask, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(TRedSoft)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(TRed),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "有 $count 项任务已逾期",
                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TRed),
            )
            Text(
                task.title,
                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text("查看详情", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TBlueDeep))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TBlueDeep, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun NoOverdueBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(TGreenSoft.copy(alpha = 0.7f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).background(TGreen),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("暂无逾期任务", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TGreen))
            Text("节奏很好，继续保持今天的安排。", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = TSoft))
        }
    }
}

@Composable
private fun TodoFilterRow(
    filter: TodoListFilter,
    allCount: Int,
    todayCount: Int,
    doneCount: Int,
    onFilterChange: (TodoListFilter) -> Unit,
    onOpenFilter: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TodoListFilter.entries.forEach { item ->
            val selected = item == filter
            Surface(
                modifier = Modifier.weight(if (item == TodoListFilter.QUADRANT) 1.05f else 1f).clickable { onFilterChange(item) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) TBlue else Color.White.copy(alpha = 0.86f),
            ) {
                Text(
                    when (item) {
                        TodoListFilter.TODAY -> "今天 ($todayCount)"
                        TodoListFilter.ALL -> "全部 ($allCount)"
                        TodoListFilter.DONE -> "已完成 ($doneCount)"
                        TodoListFilter.QUADRANT -> "四象限"
                    },
                    modifier = Modifier.padding(vertical = 8.dp),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 9.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else TInk,
                    ),
                )
            }
        }
        IconButton(onClick = onOpenFilter, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Rounded.Tune, contentDescription = "筛选", tint = TSoft, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun CampusTodoTaskCard(
    task: TodoTask,
    editMode: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onPostpone: () -> Unit,
    onBindFocus: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val (tagColor, tagBg) = quadrantColors(task.quadrant)
    val colorTag = todoColorTag(task.colorTag)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(TCard)
            .clickable(onClick = onEdit)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 3.dp, end = 8.dp)
                .width(3.dp)
                .height(42.dp)
                .clip(CircleShape)
                .background(colorTag.color),
        )
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (task.done) TBlue else Color.Transparent)
                .then(
                    if (task.done) Modifier else Modifier
                        .clip(CircleShape)
                        .background(Color(0xFFF2F5FA)),
                )
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            if (task.done) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            } else {
                Box(
                    modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(0xFFE1E8F2)),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    task.title,
                    modifier = Modifier.weight(1f),
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (task.done) TSoft else TInk,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (task.pinned) {
                    Icon(
                        Icons.Outlined.Flag,
                        contentDescription = "已置顶",
                        tint = colorTag.color,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                task.quadrant.title,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(tagBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = tagColor,
                ),
            )
            if (task.attachments.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.AttachFile,
                        contentDescription = null,
                        tint = TSoft,
                        modifier = Modifier.size(10.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "${task.attachments.size} 个附件",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = TSoft),
                    )
                }
            }
            if (task.note.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    task.note,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = if (isOverdue(task)) TRed else TSoft, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    task.dueText.ifBlank { "未设置" },
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 9.sp,
                        color = if (isOverdue(task)) TRed else TSoft,
                    ),
                )
            }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Timer, contentDescription = null, tint = TSoft, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    if (task.focusGoal > 0) "${task.focusCount}/${task.focusGoal}" else "${task.focusCount}",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft),
                )
            }
        }
        if (editMode) {
            IconButton(onClick = onEdit, modifier = Modifier.size(24.dp)) {
                Icon(
                    Icons.Rounded.Edit,
                    contentDescription = "编辑任务",
                    tint = TBlue,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "更多", tint = Color(0xFF9AA9C2), modifier = Modifier.size(16.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("编辑任务") }, onClick = { menu = false; onEdit() })
                DropdownMenuItem(text = { Text("顺延到明天") }, onClick = { menu = false; onPostpone() })
                DropdownMenuItem(text = { Text("绑定专注") }, onClick = { menu = false; onBindFocus() })
                DropdownMenuItem(text = { Text("删除任务", color = TRed) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

private fun isOverdue(task: TodoTask): Boolean {
    val due = dueDateOf(task, LocalDateTime.now()) ?: return false
    return !task.done && due.isBefore(LocalDate.now())
}

private fun quadrantColors(quadrant: TodoQuadrant): Pair<Color, Color> = when (quadrant) {
    TodoQuadrant.ImportantUrgent -> TRed to TRedSoft
    TodoQuadrant.ImportantNotUrgent -> TBlueDeep to TBlueSoft
    TodoQuadrant.UrgentNotImportant -> TOrange to TOrangeSoft
    TodoQuadrant.Neither -> TGreen to TGreenSoft
}

@Composable
private fun EmptyTodoCard(onAdd: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(TCard)
            .padding(vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.Checklist, contentDescription = null, tint = TSoft, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(8.dp))
        Text("还没有待办", style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TInk))
        Text("把今天想做的事写下来，一件一件完成。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft))
        Spacer(Modifier.height(10.dp))
        Surface(onClick = onAdd, shape = RoundedCornerShape(10.dp), color = TBlue) {
            Text(
                "+ 添加第一项",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun ActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(TCard)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TInk))
            Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = TSoft), maxLines = 1)
        }
    }
}

@Composable
private fun CampusTodoEditorPage(
    task: TodoTask?,
    onBack: () -> Unit,
    onSave: (TodoTask, Boolean) -> Unit,
    onDelete: (TodoTask) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isEditing = task != null
    var title by remember(task?.id) { mutableStateOf(task?.title.orEmpty()) }
    var note by remember(task?.id) { mutableStateOf(task?.note.orEmpty()) }
    var dueText by remember(task?.id) { mutableStateOf(task?.dueText ?: "今天 18:00") }
    var reminder by remember(task?.id) { mutableStateOf(task?.reminderText?.ifBlank { "不提醒" } ?: "不提醒") }
    var repeat by remember(task?.id) { mutableStateOf(task?.repeatText ?: "不重复") }
    var listName by remember(task?.id) { mutableStateOf(task?.listName ?: "学习计划") }
    var quadrant by remember(task?.id) { mutableStateOf(task?.quadrant ?: TodoQuadrant.ImportantUrgent) }
    var priority by remember(task?.id) { mutableStateOf(task?.priority ?: TodoPriority.Medium) }
    var focusGoal by remember(task?.id) { mutableIntStateOf(task?.focusGoal ?: 1) }
    var tagDraft by remember { mutableStateOf("") }
    val tags = remember(task?.id) { mutableStateListOf<String>().apply { addAll(task?.tags.orEmpty()) } }
    var subtaskDraft by remember { mutableStateOf("") }
    val subtasks = remember(task?.id) { mutableStateListOf<TodoSubtask>().apply { addAll(task?.subtasks.orEmpty()) } }
    var picker by remember { mutableStateOf<TodoEditorPicker?>(null) }
    var showMore by remember { mutableStateOf(false) }
    var colorTag by remember(task?.id) { mutableStateOf(task?.colorTag ?: "blue") }
    var pinned by remember(task?.id) { mutableStateOf(task?.pinned ?: false) }
    var allowPostpone by remember(task?.id) { mutableStateOf(task?.allowPostpone ?: true) }
    val attachments = remember(task?.id) {
        mutableStateListOf<String>().apply { addAll(task?.attachments.orEmpty()) }
    }
    val attachmentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val raw = uri.toString()
            if (raw !in attachments) attachments += raw
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(TBg).imePadding(),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TodoEditorHeader(title = if (isEditing) "编辑任务" else "新建任务", onBack = onBack)
        }
        item {
            TodoFormCard {
                EditorField(
                    icon = Icons.Outlined.Description,
                    label = "标题",
                    value = title,
                    onChange = { title = it.take(50) },
                    placeholder = "请输入任务标题，如：高等数学真题一套",
                    required = true,
                    maxLength = 50,
                )
                EditorField(
                    icon = Icons.Outlined.Checklist,
                    label = "备注",
                    value = note,
                    onChange = { note = it.take(300) },
                    placeholder = "记录任务详情、目标或需要注意的事项...",
                    minLines = 2,
                    maxLength = 300,
                )
            }
        }
        item {
            TodoFormCard {
                CycleRow(Icons.Outlined.CalendarMonth, "截止时间", dueText) {
                    picker = TodoEditorPicker.DUE
                }
                CycleRow(Icons.Outlined.Notifications, "提醒", reminder) {
                    picker = TodoEditorPicker.REMINDER
                }
                CycleRow(Icons.Outlined.Repeat, "重复", repeat) {
                    picker = TodoEditorPicker.REPEAT
                }
                CycleRow(Icons.Outlined.List, "清单", listName) {
                    picker = TodoEditorPicker.LIST
                }
            }
        }
        item {
            TodoFormCard {
                LabelRow(Icons.Outlined.Checklist, "四象限")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TodoQuadrant.entries.forEach { item ->
                        EditorChip(item.title, quadrant == item) { quadrant = item }
                    }
                }
                Spacer(Modifier.height(10.dp))
                LabelRow(Icons.Outlined.Flag, "优先级")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    TodoPriority.entries.forEach { item ->
                        EditorChip(item.title, priority == item, Modifier.weight(1f)) { priority = item }
                    }
                }
            }
        }
        item {
            TodoFormCard {
                CycleRow(Icons.Outlined.Timer, "专注目标", "$focusGoal 轮") {
                    focusGoal = (focusGoal + 1).let { if (it > 6) 0 else it }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (0..5).forEach { value ->
                        EditorChip(if (value == 0) "不设" else "$value 轮", focusGoal == value) { focusGoal = value }
                    }
                }
            }
        }
        item {
            TodoFormCard {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { showMore = !showMore },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, tint = TBlue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "更多设置",
                        modifier = Modifier.weight(1f),
                        style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TInk),
                    )
                    Text(
                        "颜色 · 附件 · 高级",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = TSoft),
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = TSoft,
                        modifier = Modifier.size(16.dp).rotate(if (showMore) 90f else 0f),
                    )
                }
                if (showMore) {
                    Spacer(Modifier.height(12.dp))
                    LabelRow(Icons.Outlined.Tune, "任务颜色")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        TodoColorTags.forEach { tag ->
                            TodoColorChip(tag = tag, selected = colorTag == tag.key) { colorTag = tag.key }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LabelRow(Icons.Outlined.AttachFile, "附件")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (attachments.isEmpty()) "未添加附件" else "已添加 ${attachments.size} 个附件",
                            modifier = Modifier.weight(1f),
                            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft),
                        )
                        Surface(
                            onClick = { attachmentLauncher.launch(arrayOf("*/*")) },
                            shape = RoundedCornerShape(9.dp),
                            color = TBlueSoft,
                        ) {
                            Text(
                                "+ 添加附件",
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TBlueDeep),
                            )
                        }
                    }
                    attachments.forEach { raw ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(0xFFF7F9FD))
                                .clickable { openTodoAttachment(context, raw) }
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = TBlue, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                todoAttachmentLabel(context, raw),
                                modifier = Modifier.weight(1f),
                                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TInk),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "移除附件",
                                tint = TSoft,
                                modifier = Modifier.size(14.dp).clickable { attachments.remove(raw) },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LabelRow(Icons.Outlined.Flag, "高级")
                    TodoSwitchRow("置顶任务", "置顶后排在列表最前", pinned) { pinned = it }
                    TodoSwitchRow("允许顺延", "关闭后不能顺延到明天", allowPostpone) { allowPostpone = it }
                }
            }
        }
        item {
            TodoFormCard {
                LabelRow(Icons.Outlined.Label, "标签")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = tagDraft,
                        onValueChange = { tagDraft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("添加标签", fontSize = 10.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = {
                            val tag = tagDraft.trim()
                            if (tag.isNotBlank() && tag !in tags) tags += tag
                            tagDraft = ""
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = TBlueSoft,
                    ) {
                        Text("+ 添加", modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = TBlueDeep, fontWeight = FontWeight.Bold))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    tags.forEach { tag ->
                        Surface(shape = RoundedCornerShape(8.dp), color = TBlueSoft) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(tag, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TBlueDeep))
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Rounded.Close, contentDescription = null, tint = TBlueDeep, modifier = Modifier.size(11.dp).clickable { tags.remove(tag) })
                            }
                        }
                    }
                }
            }
        }
        item {
            TodoFormCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LabelRow(Icons.Outlined.Checklist, "子任务", Modifier.weight(1f))
                    Surface(onClick = {
                        val text = subtaskDraft.trim()
                        if (text.isNotBlank()) subtasks += TodoSubtask(text)
                        subtaskDraft = ""
                    }, shape = RoundedCornerShape(8.dp), color = TBlueSoft) {
                        Text("+ 添加子任务", modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TBlueDeep, fontWeight = FontWeight.Bold))
                    }
                }
                OutlinedTextField(
                    value = subtaskDraft,
                    onValueChange = { subtaskDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("拆分任务，逐步完成", fontSize = 10.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                )
                subtasks.forEachIndexed { index, subtask ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (subtask.done) Icons.Rounded.Check else Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = if (subtask.done) TGreen else TSoft,
                            modifier = Modifier.size(16.dp).clickable {
                                subtasks[index] = subtask.copy(done = !subtask.done)
                            },
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(subtask.title, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = TInk))
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = TSoft, modifier = Modifier.size(13.dp).clickable { subtasks.removeAt(index) })
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onBack,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = TInk),
                ) { Text("取消", fontSize = 12.sp) }
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            Toast.makeText(context, "请填写任务标题", Toast.LENGTH_SHORT).show()
                        } else {
                            val newTask = TodoTask(
                                id = task?.id ?: "todo-${UUID.randomUUID()}",
                                title = title.trim(),
                                note = note.trim(),
                                quadrant = quadrant,
                                priority = priority,
                                dueText = dueText,
                                tags = tags.toList(),
                                listName = listName,
                                reminderText = reminder,
                                repeatText = repeat,
                                subtasks = subtasks.toList(),
                                focusCount = task?.focusCount ?: 0,
                                focusGoal = focusGoal,
                                done = task?.done ?: false,
                                colorTag = colorTag,
                                pinned = pinned,
                                allowPostpone = allowPostpone,
                                attachments = attachments.toList(),
                            )
                            onSave(newTask, !isEditing)
                        }
                    },
                    modifier = Modifier.weight(1.45f).height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TBlueDeep),
                ) { Text(if (isEditing) "保存修改" else "创建任务", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        }
        if (isEditing && task != null) {
            item {
                TextButton(
                    onClick = { onDelete(task) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("删除任务", color = TRed, fontSize = 11.sp) }
            }
        }
    }
    val activePicker = picker
    if (activePicker != null) {
        val title = when (activePicker) {
            TodoEditorPicker.DUE -> "截止时间"
            TodoEditorPicker.REMINDER -> "提醒"
            TodoEditorPicker.REPEAT -> "重复"
            TodoEditorPicker.LIST -> "清单"
        }
        val options = when (activePicker) {
            TodoEditorPicker.DUE -> listOf("今天 10:00", "今天 14:00", "今天 18:00", "今天 22:00", "明天 09:00")
            TodoEditorPicker.REMINDER -> listOf("不提醒", "提前 10 分钟", "提前 30 分钟")
            TodoEditorPicker.REPEAT -> listOf("不重复", "每天", "每周")
            TodoEditorPicker.LIST -> listOf("学习计划", "学习", "生活", "收集箱")
        }
        val selectedValue = when (activePicker) {
            TodoEditorPicker.DUE -> dueText
            TodoEditorPicker.REMINDER -> reminder
            TodoEditorPicker.REPEAT -> repeat
            TodoEditorPicker.LIST -> listName
        }
        AlertDialog(
            onDismissRequest = { picker = null },
            title = { Text(title) },
            text = {
                Column {
                    options.forEach { option ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                when (activePicker) {
                                    TodoEditorPicker.DUE -> dueText = option
                                    TodoEditorPicker.REMINDER -> reminder = option
                                    TodoEditorPicker.REPEAT -> repeat = option
                                    TodoEditorPicker.LIST -> listName = option
                                }
                                picker = null
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(option, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = TInk))
                            if (option == selectedValue) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = TBlue, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picker = null }) { Text("关闭") } },
        )
    }
}

@Composable
private fun TodoEditorHeader(title: String, onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().height(176.dp)) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x44FFFFFF), Color(0xBBF5F9FF), TBg))))
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = TInk)
                }
                Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = TInk))
                Spacer(Modifier.weight(1f))
            }
            Text(
                "把小小的待办\n变成大大的可能。",
                modifier = Modifier.padding(start = 16.dp, top = 2.dp),
                style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = TInk),
            )
        }
        Image(
            painter = painterResource(R.drawable.todo_mascot),
            contentDescription = null,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 0.dp).width(110.dp).height(120.dp),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun TodoFormCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(TCard)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun EditorField(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    required: Boolean = false,
    minLines: Int = 1,
    maxLength: Int? = null,
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = TBlue, modifier = Modifier.padding(top = 12.dp).size(16.dp))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (required) "$label *" else label,
                    modifier = Modifier.weight(1f),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TInk),
                )
                if (maxLength != null) {
                    Text(
                        "${value.length}/$maxLength",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = TSoft),
                    )
                }
            }
            OutlinedTextField(
                value = value,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(placeholder, fontSize = 10.sp) },
                minLines = minLines,
                shape = RoundedCornerShape(10.dp),
            )
        }
    }
}

@Composable
private fun CycleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = TBlue, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TInk))
        Spacer(Modifier.weight(1f))
        Text(value, style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = TSoft))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TSoft, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun LabelRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = TBlue, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TInk))
    }
}

@Composable
private fun EditorChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(9.dp),
        color = if (selected) TBlue else Color(0xFFF5F7FB),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            textAlign = TextAlign.Center,
            maxLines = 1,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) Color.White else TInk,
            ),
        )
    }
}

@Composable
private fun RowScope.TodoColorChip(tag: TodoColorTag, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) tag.soft else Color(0xFFF5F7FB))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(tag.color),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            tag.label,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 8.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) tag.color else TSoft,
            ),
        )
    }
}

@Composable
private fun TodoSwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFF7F9FD))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TInk))
            Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = TSoft))
        }
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun CampusTodoFocusPage(
    tasks: List<TodoTask>,
    initialTaskId: String?,
    onBack: () -> Unit,
    onAddTask: () -> Unit,
    onStart: (TodoTask, Int, Boolean, Boolean, Boolean, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedId by remember(initialTaskId) { mutableStateOf(initialTaskId ?: tasks.firstOrNull()?.id) }
    var minutes by remember { mutableIntStateOf(25) }
    var strict by remember { mutableStateOf(false) }
    var ambient by remember { mutableStateOf(true) }
    var autoNext by remember { mutableStateOf(true) }
    var taskReminder by remember { mutableStateOf(true) }
    val selected = tasks.firstOrNull { it.id == selectedId }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(TBg),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth().height(220.dp)) {
                Image(
                    painter = painterResource(R.drawable.home_campus_hero),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x88F5F9FF), TBg))))
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = TInk) }
                        Text("专注绑定", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = TSoft), modifier = Modifier.weight(1f))
                        Text("专注设置", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = TSoft))
                    }
                    Text(
                        "选择一条待办\n绑定番茄钟",
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                        style = androidx.compose.ui.text.TextStyle(fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.ExtraBold, color = TInk),
                    )
                    Text("绑定是行动的开始，时间会给你答案。", modifier = Modifier.padding(start = 16.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft))
                }
                Image(
                    painter = painterResource(R.drawable.pomodoro_mascot),
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp).width(120.dp).height(130.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        item {
            Text(
                "选择要专注的待办",
                modifier = Modifier.padding(horizontal = 18.dp),
                style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = TInk),
            )
        }
        if (tasks.isEmpty()) {
            item {
                Text(
                    "暂无未完成待办，先新建一条任务。",
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 24.dp),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = TSoft),
                )
            }
            item {
                Surface(
                    onClick = onAddTask,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = TBlueSoft,
                ) {
                    Text(
                        "+ 添加新任务",
                        modifier = Modifier.padding(vertical = 10.dp),
                        textAlign = TextAlign.Center,
                        style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TBlueDeep),
                    )
                }
            }
        } else {
            items(tasks, key = { "focus_${it.id}" }) { task ->
                val selectedTask = task.id == selectedId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selectedTask) TBlueSoft else TCard)
                        .clickable { selectedId = task.id }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(20.dp).clip(CircleShape)
                            .background(if (selectedTask) TBlue else Color.Transparent)
                            .then(if (selectedTask) Modifier else Modifier.clip(CircleShape).background(Color(0xFFF0F3F8))),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selectedTask) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(task.quadrant.title, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = quadrantColors(task.quadrant).first))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(task.dueText, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = TSoft))
                        Text("${task.focusCount}/${task.focusGoal}", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = TSoft))
                    }
                }
            }
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(TCard).padding(14.dp)) {
                Text("选择专注时长", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = TInk))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(25 to "经典番茄钟", 45 to "深度学习", 60 to "长时专注").forEach { (value, hint) ->
                        Surface(
                            modifier = Modifier.weight(1f).clickable { minutes = value },
                            shape = RoundedCornerShape(12.dp),
                            color = if (minutes == value) TBlueSoft else Color(0xFFF6F8FC),
                            border = if (minutes == value) BorderStroke(1.dp, TBlue) else null,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text("$value 分钟", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TInk))
                                Text(hint, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = TSoft))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("更多设置", style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TInk))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FocusSetting("专注白噪音", if (ambient) "已开启" else "已关闭", Icons.Outlined.Tune, Modifier.weight(1f)) { ambient = !ambient }
                    FocusSetting("专注模式", if (strict) "严格模式" else "普通模式", Icons.Outlined.CheckCircle, Modifier.weight(1f)) { strict = !strict }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FocusSetting("自动休息", if (autoNext) "专注后短休" else "手动切换", Icons.Outlined.Timer, Modifier.weight(1f)) { autoNext = !autoNext }
                    FocusSetting("任务提醒", if (taskReminder) "完成时提醒" else "静默完成", Icons.Outlined.Notifications, Modifier.weight(1f)) { taskReminder = !taskReminder }
                }
            }
        }
        item {
            Button(
                onClick = {
                    val target = selected
                    if (target == null) {
                        Toast.makeText(context, "请选择一条待办", Toast.LENGTH_SHORT).show()
                    } else {
                        onStart(target, minutes, strict, ambient, autoNext, taskReminder)
                    }
                },
                enabled = selected != null,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TBlueDeep),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("开始专注", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("$minutes 分钟 · ${selected?.title ?: "未选择任务"}", fontSize = 8.sp, color = Color.White.copy(alpha = 0.8f))
                }
            }
        }
    }
}

@Composable
private fun FocusSetting(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7F9FD)).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = TBlue, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TInk))
            Text(value, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = TSoft))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampusTodoFilterSheet(
    quadrant: TodoQuadrant?,
    list: String?,
    goal: String,
    tag: String?,
    date: String,
    priority: TodoPriority?,
    status: String,
    allTags: List<String>,
    allLists: List<String>,
    resultCount: Int,
    onQuadrant: (TodoQuadrant?) -> Unit,
    onList: (String?) -> Unit,
    onGoal: (String) -> Unit,
    onTag: (String?) -> Unit,
    onDate: (String) -> Unit,
    onPriority: (TodoPriority?) -> Unit,
    onStatus: (String) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val comboPrefs = remember { context.getSharedPreferences("todo_filter", Context.MODE_PRIVATE) }
    var enabledCombos by remember { mutableStateOf(loadTodoQuickCombos(comboPrefs)) }
    var showComboEditor by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<TodoFilterDialog?>(null) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = TBg,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("筛选", style = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = TInk))
                    Text("快速找到你想要的任务", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft))
                }
                Text(
                    "↻ 重置",
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White).clickable {
                        onQuadrant(null); onList(null); onGoal("全部"); onTag(null); onDate("全部")
                        onPriority(null); onStatus("全部")
                    }.padding(horizontal = 8.dp, vertical = 5.dp),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft),
                )
            }
            FilterSheetRow(Icons.Outlined.Checklist, "四象限", "按紧急程度和重要程度筛选", quadrant?.title ?: "全部") {
                dialog = TodoFilterDialog.QUADRANT
            }
            FilterSheetRow(Icons.Outlined.List, "清单", "按不同任务清单筛选", list ?: "全部") {
                dialog = TodoFilterDialog.LIST
            }
            FilterSheetRow(Icons.Outlined.Timer, "专注目标", "按专注目标筛选", goal) {
                dialog = TodoFilterDialog.GOAL
            }
            FilterSheetRow(Icons.Outlined.Label, "标签", "按标签分类筛选", tag ?: "全部") {
                dialog = TodoFilterDialog.TAG
            }
            FilterSheetRow(Icons.Outlined.EditCalendar, "日历", "按日期范围筛选", date) {
                dialog = TodoFilterDialog.DATE
            }
            FilterSheetRow(
                Icons.Outlined.Tune,
                "更多筛选",
                "优先级、状态、学科等",
                listOfNotNull(priority?.title, status.takeIf { it != "全部" }).joinToString(" · ").ifBlank { "展开" },
            ) {
                dialog = TodoFilterDialog.MORE
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "常用组合",
                    modifier = Modifier.weight(1f),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TInk),
                )
                Text(
                    "编辑",
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .clickable { showComboEditor = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TBlueDeep),
                )
            }
            val visibleCombos = TodoQuickCombo.entries.filter { it.key in enabledCombos }
            if (visibleCombos.isEmpty()) {
                Text(
                    "暂无常用组合，点“编辑”添加。",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft),
                )
            } else {
                visibleCombos.chunked(2).forEach { rowCombos ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowCombos.forEach { combo ->
                            FilterCombo(
                                combo.title,
                                when (combo) {
                                    TodoQuickCombo.Today -> Icons.Outlined.CalendarMonth
                                    TodoQuickCombo.Overdue -> Icons.Outlined.Warning
                                    TodoQuickCombo.InProgress -> Icons.Outlined.PlayArrow
                                    TodoQuickCombo.NotStarted -> Icons.Outlined.Timer
                                },
                                Modifier.weight(1f),
                            ) {
                                when (combo) {
                                    TodoQuickCombo.Today -> onDate("今天")
                                    TodoQuickCombo.Overdue -> onDate("逾期")
                                    TodoQuickCombo.InProgress -> onGoal("有目标")
                                    TodoQuickCombo.NotStarted -> onGoal("未达成")
                                }
                            }
                        }
                        if (rowCombos.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Button(
                onClick = onApply,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TBlueDeep),
            ) {
                Text("查看结果（$resultCount）", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            val activeDialog = dialog
            if (activeDialog != null) {
                val title = when (activeDialog) {
                    TodoFilterDialog.QUADRANT -> "四象限"
                    TodoFilterDialog.LIST -> "清单"
                    TodoFilterDialog.GOAL -> "专注目标"
                    TodoFilterDialog.TAG -> "标签"
                    TodoFilterDialog.DATE -> "日历"
                    TodoFilterDialog.MORE -> "更多筛选"
                }
                val options: List<Pair<String, () -> Unit>> = when (activeDialog) {
                    TodoFilterDialog.QUADRANT -> buildList {
                        add("全部" to { onQuadrant(null); dialog = null })
                        TodoQuadrant.entries.forEach { q -> add(q.title to { onQuadrant(q); dialog = null }) }
                    }
                    TodoFilterDialog.LIST -> buildList {
                        add("全部" to { onList(null); dialog = null })
                        allLists.forEach { item -> add(item to { onList(item); dialog = null }) }
                    }
                    TodoFilterDialog.GOAL -> listOf("全部", "有目标", "未达成", "已达成").map { item ->
                        item to { onGoal(item); dialog = null }
                    }
                    TodoFilterDialog.TAG -> buildList {
                        add("全部" to { onTag(null); dialog = null })
                        allTags.forEach { item -> add(item to { onTag(item); dialog = null }) }
                    }
                    TodoFilterDialog.DATE -> listOf("全部", "今天", "本周", "逾期").map { item ->
                        item to { onDate(item); dialog = null }
                    }
                    TodoFilterDialog.MORE -> buildList {
                        add("全部优先级" to { onPriority(null); dialog = null })
                        TodoPriority.entries.forEach { p -> add(p.title to { onPriority(p); dialog = null }) }
                        add("全部状态" to { onStatus("全部"); dialog = null })
                        add("未完成" to { onStatus("未完成"); dialog = null })
                        add("已完成" to { onStatus("已完成"); dialog = null })
                    }
                }
                val selectedValue = when (activeDialog) {
                    TodoFilterDialog.QUADRANT -> quadrant?.title ?: "全部"
                    TodoFilterDialog.LIST -> list ?: "全部"
                    TodoFilterDialog.GOAL -> goal
                    TodoFilterDialog.TAG -> tag ?: "全部"
                    TodoFilterDialog.DATE -> date
                    TodoFilterDialog.MORE -> priority?.title ?: status
                }
                AlertDialog(
                    onDismissRequest = { dialog = null },
                    title = { Text(title) },
                    text = {
                        Column {
                            options.forEach { (label, action) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable(onClick = action).padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        label,
                                        modifier = Modifier.weight(1f),
                                        style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = TInk),
                                    )
                                    if (label == selectedValue) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = TBlue, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { dialog = null }) { Text("关闭") }
                    },
                )
            }
            if (showComboEditor) {
                AlertDialog(
                    onDismissRequest = { showComboEditor = false },
                    title = { Text("编辑常用组合") },
                    text = {
                        Column {
                            TodoQuickCombo.entries.forEach { combo ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        enabledCombos = if (combo.key in enabledCombos) {
                                            enabledCombos - combo.key
                                        } else {
                                            enabledCombos + combo.key
                                        }
                                    }.padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = combo.key in enabledCombos,
                                        onCheckedChange = { checked ->
                                            enabledCombos = if (checked) enabledCombos + combo.key else enabledCombos - combo.key
                                        },
                                    )
                                    Text(
                                        combo.title,
                                        style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = TInk),
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            saveTodoQuickCombos(comboPrefs, enabledCombos)
                            showComboEditor = false
                        }) { Text("保存") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showComboEditor = false }) { Text("取消") }
                    },
                )
            }
        }
    }
}

@Composable
private fun FilterSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(TCard).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(TBlueSoft), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = TBlue, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TInk))
            Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = TSoft))
        }
        Text(value, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TSoft))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TSoft, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun FilterCombo(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = TBlue, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = TInk))
    }
}

private fun cycle(current: String, options: List<String>): String {
    if (options.isEmpty()) return current
    val index = options.indexOf(current)
    return options[(index + 1).mod(options.size)]
}
