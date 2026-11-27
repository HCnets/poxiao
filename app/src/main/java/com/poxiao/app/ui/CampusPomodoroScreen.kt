package com.poxiao.app.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.R
import com.poxiao.app.pomodoro.NoisePlayer
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.zhijing.integration.writeBackTodoCompletion
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive

private val PBlue = Color(0xFF3B7DF8)
private val PBlueDeep = Color(0xFF1F5FE0)
private val PBlueSoft = Color(0xFFEAF2FF)
private val PGreen = Color(0xFF4FAE74)
private val PGreenSoft = Color(0xFFE8F7EE)
private val POrange = Color(0xFFF08A4B)
private val POrangeSoft = Color(0xFFFFF0E2)
private val PRed = Color(0xFFE05A5A)
private val PRedSoft = Color(0xFFFDE8E8)
private val PPurple = Color(0xFF8B6FD6)
private val PPurpleSoft = Color(0xFFF0EBFF)
private val PInk = Color(0xFF17233A)
private val PSoft = Color(0xFF6B7890)
private val PBg = Color(0xFFF5F9FF)
private val PCard = Color.White
private val PLine = Color(0xFFE6EDF7)
private val pDate = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

private enum class PomodoroRoute { Timer, Stats }

private data class FocusStat(
    val date: LocalDate,
    val taskTitle: String,
    val minutes: Int,
    val finishedAt: LocalDateTime,
    val mode: String,
)

@Composable
internal fun CampusPomodoroScreen(
    active: Boolean = true,
    onOpenTodo: () -> Unit = {},
    onOpenExport: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sessionPrefs = remember { context.getSharedPreferences("pomodoro_session", Context.MODE_PRIVATE) }
    val focusRecordPrefs = remember { context.getSharedPreferences("focus_records", Context.MODE_PRIVATE) }
    val todoPrefs = remember { context.getSharedPreferences("todo_board", Context.MODE_PRIVATE) }
    val gamificationPrefs = remember { context.getSharedPreferences("gamification", Context.MODE_PRIVATE) }
    val noisePlayer = remember { NoisePlayer(context) }
    val restored = remember { loadPomodoroSession(sessionPrefs) }
    var route by remember { mutableStateOf(PomodoroRoute.Timer) }
    var mode by remember { mutableStateOf(restored?.mode ?: PomodoroMode.Focus) }
    var totalSeconds by remember {
        mutableIntStateOf(restored?.presetSeconds?.takeIf { it > 0 } ?: (25 * 60))
    }
    var leftSeconds by remember {
        val saved = restored?.leftSeconds ?: 0
        mutableIntStateOf(if (saved > 0) saved.coerceAtMost(totalSeconds) else totalSeconds)
    }
    var running by remember { mutableStateOf(restored?.running ?: false) }
    var autoNext by remember { mutableStateOf(restored?.autoNext ?: true) }
    var strictMode by remember { mutableStateOf(restored?.strictMode ?: false) }
    var boundTask by remember { mutableStateOf(restored?.boundTask.orEmpty()) }
    var sound by remember { mutableStateOf(restored?.sound ?: "校园白噪") }
    var ambientOn by remember { mutableStateOf(restored?.ambientOn ?: true) }
    var showBind by remember { mutableStateOf(false) }
    var taskReminder by remember { mutableStateOf(restored?.taskReminder ?: true) }
    var markTaskDone by remember { mutableStateOf(restored?.markTaskDone ?: true) }
    var screenOn by remember { mutableStateOf(restored?.screenOn ?: false) }
    val records = remember { mutableStateListOf<FocusRecord>().also { it.addAll(loadFocusRecords(focusRecordPrefs)) } }
    val scope = rememberCoroutineScope()

    fun persist() {
        savePomodoroSession(
            sessionPrefs,
            PomodoroSession(
                mode = mode,
                presetTitle = "${totalSeconds / 60} 分钟",
                presetSeconds = totalSeconds,
                leftSeconds = leftSeconds,
                running = running,
                autoNext = autoNext,
                strictMode = strictMode,
                boundTask = boundTask,
                sound = sound,
                ambientOn = ambientOn,
                focusMinutes = 125,
                cycles = records.count { it.finishedAt.startsWith(LocalDate.now().toString()) },
                customMinutes = totalSeconds / 60,
                customSeconds = 0,
                onlyPendingGoalTasks = true,
                taskReminder = taskReminder,
                markTaskDone = markTaskDone,
                screenOn = screenOn,
            ),
        )
    }

    fun selectMode(next: PomodoroMode) {
        mode = next
        running = false
        totalSeconds = when (next) {
            PomodoroMode.Focus -> 25 * 60
            PomodoroMode.ShortBreak -> 5 * 60
            PomodoroMode.LongBreak -> 15 * 60
        }
        leftSeconds = totalSeconds
        persist()
    }

    fun completeFocus() {
        val minutes = totalSeconds / 60
        records.add(
            0,
            FocusRecord(
                taskTitle = boundTask.ifBlank { "未命名专注" },
                modeTitle = mode.title,
                seconds = totalSeconds,
                finishedAt = formatSyncTime(LocalDateTime.now()),
            ),
        )
        saveFocusRecords(focusRecordPrefs, records)
        if (boundTask.isNotBlank()) {
            recordTodoFocusProgress(context, todoPrefs, boundTask, gamificationPrefs)
            val updated = loadTodoTasks(todoPrefs).firstOrNull { it.title == boundTask }
            if (updated != null && markTaskDone) {
                val completed = updated.copy(done = true, completedAt = todoCompletionStamp())
                val tasks = loadTodoTasks(todoPrefs).toMutableList()
                val index = tasks.indexOfFirst { it.id == completed.id }
                if (index >= 0) {
                    tasks[index] = completed
                    saveTodoTasks(todoPrefs, tasks)
                }
                scope.launch {
                    runCatching { writeBackTodoCompletion(context.applicationContext, completed) }
                }
            }
        }
        if (taskReminder) {
            Toast.makeText(context, "专注完成：$minutes 分钟", Toast.LENGTH_SHORT).show()
        }
        if (autoNext) {
            mode = PomodoroMode.ShortBreak
            totalSeconds = 5 * 60
            leftSeconds = totalSeconds
            running = true
            Toast.makeText(context, "进入短休息", Toast.LENGTH_SHORT).show()
        } else {
            running = false
            leftSeconds = totalSeconds
        }
        persist()
    }

    LaunchedEffect(running, mode, totalSeconds) {
        if (!running) return@LaunchedEffect
        while (isActive && running && leftSeconds > 0) {
            delay(1000)
            if (leftSeconds > 0) leftSeconds -= 1
        }
        if (running && leftSeconds <= 0) {
            running = false
            if (mode == PomodoroMode.Focus) {
                completeFocus()
            } else {
                mode = PomodoroMode.Focus
                totalSeconds = 25 * 60
                leftSeconds = totalSeconds
                Toast.makeText(context, "休息结束，开始下一轮专注", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(running, ambientOn, sound, route) {
        if (running && ambientOn && route == PomodoroRoute.Timer) {
            noisePlayer.start(sound)
        } else {
            noisePlayer.stop()
        }
    }
    DisposableEffect(Unit) { onDispose { noisePlayer.stop() } }

    LaunchedEffect(leftSeconds) {
        if (running && leftSeconds > 0 && leftSeconds % 15 == 0) persist()
    }

    val stats = remember(records.size) { buildFocusStats(records) }

    when (route) {
        PomodoroRoute.Timer -> PomodoroTimerPage(
            mode = mode,
            totalSeconds = totalSeconds,
            leftSeconds = leftSeconds,
            running = running,
            boundTask = boundTask,
            sound = sound,
            stats = stats,
            onMode = ::selectMode,
            onToggle = {
                if (leftSeconds <= 0) {
                    leftSeconds = totalSeconds
                }
                running = !running
                persist()
            },
            onReset = {
                running = false
                leftSeconds = totalSeconds
                persist()
            },
            onSkip = {
                running = false
                leftSeconds = totalSeconds
                mode = if (mode == PomodoroMode.Focus) PomodoroMode.ShortBreak else PomodoroMode.Focus
                totalSeconds = when (mode) {
                    PomodoroMode.Focus -> 25 * 60
                    PomodoroMode.ShortBreak -> 5 * 60
                    PomodoroMode.LongBreak -> 15 * 60
                }
                leftSeconds = totalSeconds
                persist()
            },
            onBind = { showBind = true; },
            onUnbind = { boundTask = ""; persist() },
            onSound = { selected -> sound = selected; ambientOn = true },
            onOpenStats = { route = PomodoroRoute.Stats },
            onOpenTodo = onOpenTodo,
            modifier = modifier,
        )

        PomodoroRoute.Stats -> PomodoroStatsPage(
            stats = stats,
            records = records,
            onBack = { route = PomodoroRoute.Timer },
            onOpenExport = onOpenExport,
            modifier = modifier,
        )
    }

    if (showBind) {
        PomodoroBindSheet(
            onDismiss = { showBind = false },
            onAddTask = { showBind = false; onOpenTodo() },
            initialTask = boundTask,
            onConfirm = { task, goal, auto, reminder, done, screen, strict, ambient ->
                boundTask = task?.title ?: boundTask
                autoNext = auto
                taskReminder = reminder
                markTaskDone = done
                screenOn = screen
                strictMode = strict
                ambientOn = ambient
                if (task != null && goal > 0) {
                    val tasks = loadTodoTasks(todoPrefs).toMutableList()
                    val index = tasks.indexOfFirst { it.id == task.id }
                    if (index >= 0) {
                        tasks[index] = tasks[index].copy(focusGoal = goal)
                        saveTodoTasks(todoPrefs, tasks)
                    }
                }
                persist()
                showBind = false
            },
        )
    }
}

@Composable
private fun PomodoroTimerPage(
    mode: PomodoroMode,
    totalSeconds: Int,
    leftSeconds: Int,
    running: Boolean,
    boundTask: String,
    sound: String,
    stats: FocusStats,
    onMode: (PomodoroMode) -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onSkip: () -> Unit,
    onBind: () -> Unit,
    onUnbind: () -> Unit,
    onSound: (String) -> Unit,
    onOpenStats: () -> Unit,
    onOpenTodo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(PBg),
        contentPadding = PaddingValues(bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { PomodoroHero() }
        item {
            PomodoroModeTabs(mode = mode, onMode = onMode)
        }
        item {
            PomodoroTimerCard(
                mode = mode,
                totalSeconds = totalSeconds,
                leftSeconds = leftSeconds,
                running = running,
                boundTask = boundTask,
                onToggle = onToggle,
                onReset = onReset,
                onSkip = onSkip,
                onBind = onBind,
                onUnbind = onUnbind,
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RecommendCard(
                    currentMinutes = totalSeconds / 60,
                    onPick = { minutes ->
                        val next = if (minutes == 5) PomodoroMode.ShortBreak else if (minutes == 15) PomodoroMode.LongBreak else PomodoroMode.Focus
                        onMode(next)
                    },
                    modifier = Modifier.weight(1f),
                )
                SoundCard(current = sound, onPick = onSound, modifier = Modifier.weight(1.15f))
            }
        }
        item {
            PomodoroTodayStats(stats = stats, onOpenStats = onOpenStats)
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PTile("绑定任务", "选择今日任务", Icons.Outlined.CheckCircle, PBlue, PBlueSoft, onBind, Modifier.weight(1f))
                PTile("专注记录", "回顾成长", Icons.Outlined.Timer, PGreen, PGreenSoft, onOpenStats, Modifier.weight(1f))
                PTile("个性设置", "铃声 · 提醒", Icons.Rounded.Tune, POrange, POrangeSoft, onBind, Modifier.weight(1f))
                PTile("更多功能", "桌面组件等", Icons.Rounded.Add, PPurple, PPurpleSoft, onOpenTodo, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PomodoroHero() {
    Box(modifier = Modifier.fillMaxWidth().height(212.dp)) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0x22FFFFFF), Color(0x66F5F9FF), PBg)),
            ),
        )
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "番茄钟",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = PInk),
                    )
                    Text(
                        "专注当下，遇见更好的自己。",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = PSoft),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("南工破晓", style = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = PInk))
                    Text(
                        "让每一次努力\n都看见方向",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, lineHeight = 13.sp, color = PSoft, textAlign = TextAlign.End),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Spacer(Modifier.weight(1f))
                Box(modifier = Modifier.width(130.dp).height(150.dp)) {
                    Image(
                        painter = painterResource(R.drawable.pomodoro_mascot),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.TopCenter),
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.94f),
                    ) {
                        Text(
                            "专注的你，\n今天也很棒！",
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            textAlign = TextAlign.Center,
                            style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PInk),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PomodoroModeTabs(mode: PomodoroMode, onMode: (PomodoroMode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(PCard.copy(alpha = 0.94f))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PomodoroMode.entries.forEach { item ->
            val selected = item == mode
            Surface(
                modifier = Modifier.weight(1f).clickable { onMode(item) },
                shape = RoundedCornerShape(13.dp),
                color = if (selected) PBlue else Color.Transparent,
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        when (item) {
                            PomodoroMode.Focus -> Icons.Outlined.Timer
                            PomodoroMode.ShortBreak -> Icons.Outlined.Headphones
                            else -> Icons.Outlined.Star
                        },
                        contentDescription = null,
                        tint = if (selected) Color.White else PSoft,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        item.title,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else PInk,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun PomodoroTimerCard(
    mode: PomodoroMode,
    totalSeconds: Int,
    leftSeconds: Int,
    running: Boolean,
    boundTask: String,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onSkip: () -> Unit,
    onBind: () -> Unit,
    onUnbind: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(PCard)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onBind)
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Tune, contentDescription = null, tint = PBlue, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(3.dp))
                Text("专注设置", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PBlueDeep))
            }
        }
        Box(contentAlignment = Alignment.Center) {
            val progress = if (totalSeconds <= 0) 0f else (totalSeconds - leftSeconds).toFloat() / totalSeconds
            val animated by animateFloatAsState(progress.coerceIn(0f, 1f), label = "timer")
            Canvas(modifier = Modifier.size(172.dp)) {
                val stroke = 9.dp.toPx()
                drawArc(
                    color = Color(0xFFE9F0FC),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = PBlue,
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🍅", fontSize = 28.sp)
                Text(
                    formatPomodoroTime(leftSeconds),
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 42.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PInk,
                    ),
                )
                Text("${mode.title}时间", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PSoft))
            }
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onBind),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFF7F9FD),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(PBlueSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = PBlue, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        boundTask.ifBlank { "未绑定任务" },
                        style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PInk),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (boundTask.isBlank()) "点击选择今天要专注的任务" else "保持专注，完成这一轮",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PSoft),
                    )
                }
                if (boundTask.isNotBlank()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "取消绑定",
                        tint = PSoft,
                        modifier = Modifier.size(16.dp).clickable(onClick = onUnbind),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onToggle,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PBlue),
        ) {
            Icon(if (running) Icons.Outlined.Timer else Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (running) "暂停专注" else "开始专注", fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier.weight(1f).clickable(onClick = onReset),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF3F7FD),
            ) {
                Row(modifier = Modifier.padding(vertical = 9.dp), horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = PBlue, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("重置", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PInk))
                }
            }
            Surface(
                modifier = Modifier.weight(1f).clickable(onClick = onSkip),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF3F7FD),
            ) {
                Row(modifier = Modifier.padding(vertical = 9.dp), horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = PSoft, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("跳过", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PInk))
                }
            }
        }
    }
}

@Composable
private fun RecommendCard(
    currentMinutes: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(PCard).padding(12.dp),
    ) {
        Text("✨ 推荐时长", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PInk))
        Spacer(Modifier.height(7.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(25 to "专注", 5 to "短休", 15 to "长休").forEach { (minutes, label) ->
                Surface(
                    modifier = Modifier.weight(1f).clickable { onPick(minutes) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (currentMinutes == minutes) PBlue else Color(0xFFF6F8FC),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 7.dp)) {
                        Text("$minutes 分钟", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = if (currentMinutes == minutes) Color.White else PInk))
                        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = if (currentMinutes == minutes) Color.White.copy(alpha = 0.8f) else PSoft))
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundCard(
    current: String,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sounds = listOf(
        Triple("校园白噪", R.drawable.sound_campus_white, Color(0xFF7FB8F8)),
        Triple("海浪声", R.drawable.sound_ocean, Color(0xFF65C9C0)),
        Triple("森林声", R.drawable.sound_forest, Color(0xFF8BCB9A)),
        Triple("轻音乐", R.drawable.sound_light_music, Color(0xFFB5A4F0)),
    )
    Column(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(PCard).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("♪ 环境声", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PInk), modifier = Modifier.weight(1f))
            Text("›", style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = PSoft))
        }
        Spacer(Modifier.height(7.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            sounds.forEach { (label, res, color) ->
                val selected = label == current
                Column(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).clickable { onPick(label) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(color.copy(alpha = 0.22f)),
                    ) {
                        Image(
                            painter = painterResource(res),
                            contentDescription = label,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            alpha = if (selected) 1f else 0.82f,
                        )
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(color.copy(alpha = 0.16f)),
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        label,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 7.sp,
                            color = if (selected) PBlueDeep else PSoft,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun PomodoroTodayStats(stats: FocusStats, onOpenStats: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(18.dp)).background(PCard).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("今日专注统计", style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = PInk), modifier = Modifier.weight(1f))
            Row(modifier = Modifier.clickable(onClick = onOpenStats), verticalAlignment = Alignment.CenterVertically) {
                Text("查看详情", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PSoft))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = PSoft, modifier = Modifier.size(13.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            PStat("${stats.todayCount}/3", "专注次数", "比昨天多 ${stats.todayCount} 次", PBlue, Modifier.weight(1f))
            PStat("${formatPomodoroHours(stats.todayMinutes)} 小时", "专注时长", "已超越 60% 同学", POrange, Modifier.weight(1f))
            PStat("${stats.efficiency}%", "专注效率", "保持专注状态", PGreen, Modifier.weight(1f))
            PStat("${stats.streak} 天", "连续专注", "继续加油！", PPurple, Modifier.weight(1f))
        }
    }
}

@Composable
private fun PStat(value: String, label: String, hint: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = color), maxLines = 1)
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PInk), maxLines = 1)
        Text(hint, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(PCard).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = PInk), maxLines = 1)
        Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft), maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PomodoroBindSheet(
    onDismiss: () -> Unit,
    onAddTask: () -> Unit,
    initialTask: String,
    onConfirm: (TodoTask?, Int, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("todo_board", Context.MODE_PRIVATE) }
    val tasks = remember { mutableStateListOf<TodoTask>().also { it.addAll(loadTodoTasks(prefs)) } }
    var selectedId by remember(initialTask) {
        mutableStateOf(tasks.firstOrNull { it.title == initialTask }?.id)
    }
    var goal by remember { mutableStateOf("") }
    var autoBreak by remember { mutableStateOf(true) }
    var reminder by remember { mutableStateOf(true) }
    var markDone by remember { mutableStateOf(true) }
    var keepScreen by remember { mutableStateOf(false) }
    var strict by remember { mutableStateOf(false) }
    var ambient by remember { mutableStateOf(true) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun saveRounds(task: TodoTask, goalRounds: Int) {
        val index = tasks.indexOfFirst { it.id == task.id }
        if (index >= 0) {
            tasks[index] = tasks[index].copy(focusGoal = goalRounds.coerceIn(1, 12))
            saveTodoTasks(prefs, tasks)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = PCard) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("绑定任务", style = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = PInk))
                    Text("选择一个任务，带着目标开始专注吧", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PSoft))
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = PSoft) }
            }
            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFF5F8FE)) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, tint = PBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("专注目标", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PInk))
                        OutlinedTextField(
                            value = goal,
                            onValueChange = { goal = it.take(50) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("请输入本次专注的具体目标或内容...", fontSize = 9.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                        )
                    }
                }
            }
            Text("待办列表", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PInk))
            tasks.filter { !it.done }.forEach { task ->
                val selected = task.id == selectedId
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (selected) PBlueSoft else Color(0xFFF8FAFD)).clickable { selectedId = task.id }.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(18.dp).clip(CircleShape).background(if (selected) PBlue else Color(0xFFE6ECF5)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(task.listName, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft))
                    }
                    Text("预计 ${task.focusGoal.coerceAtLeast(1)} 轮", style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft))
                    IconButton(
                        onClick = { saveRounds(task, task.focusGoal - 1) },
                        modifier = Modifier.size(24.dp),
                    ) { Icon(Icons.Outlined.Remove, contentDescription = null, tint = PSoft, modifier = Modifier.size(13.dp)) }
                    Text("${task.focusGoal.coerceAtLeast(1)}", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PInk))
                    IconButton(
                        onClick = { saveRounds(task, task.focusGoal + 1) },
                        modifier = Modifier.size(24.dp),
                    ) { Icon(Icons.Rounded.Add, contentDescription = null, tint = PBlue, modifier = Modifier.size(14.dp)) }
                }
            }
            Surface(
                onClick = onAddTask,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = PBlueSoft,
            ) {
                Text(
                    "+ 添加新任务",
                    modifier = Modifier.padding(vertical = 9.dp),
                    textAlign = TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = PBlueDeep),
                )
            }
            Text("更多设置", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PInk))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                BindSwitch("自动开始休息", autoBreak, Modifier.weight(1f)) { autoBreak = it }
                BindSwitch("任务提醒", reminder, Modifier.weight(1f)) { reminder = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                BindSwitch("任务完成标记", markDone, Modifier.weight(1f)) { markDone = it }
                BindSwitch("屏幕常亮", keepScreen, Modifier.weight(1f)) { keepScreen = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                BindSwitch("专注模式", strict, Modifier.weight(1f)) { strict = it }
                BindSwitch("白噪音", ambient, Modifier.weight(1f)) { ambient = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = PInk),
                ) { Text("取消", fontSize = 11.sp) }
                Button(
                    onClick = {
                        val selected = tasks.firstOrNull { it.id == selectedId }
                        onConfirm(selected, selected?.focusGoal ?: 1, autoBreak, reminder, markDone, keepScreen, strict, ambient)
                    },
                    modifier = Modifier.weight(1.4f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PBlueDeep),
                ) { Text("确定任务", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun BindSwitch(title: String, checked: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(11.dp)).background(Color(0xFFF7F9FD)).padding(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PInk))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = PBlue),
            modifier = Modifier.height(24.dp),
        )
    }
}

@Composable
private fun PomodoroStatsPage(
    stats: FocusStats,
    records: List<FocusRecord>,
    onBack: () -> Unit,
    onOpenExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by remember { mutableIntStateOf(0) }
    var showAchievements by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val goalPrefs = remember { context.getSharedPreferences("focus_goal", Context.MODE_PRIVATE) }
    var weeklyGoal by remember { mutableIntStateOf(goalPrefs.getInt("weekly_goal", 500)) }
    LazyColumn(
        modifier = modifier.fillMaxSize().background(PBg),
        contentPadding = PaddingValues(bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth().height(170.dp)) {
                Image(
                    painter = painterResource(R.drawable.home_campus_hero),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x22FFFFFF), Color(0xAAF5F9FF), PBg))))
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = PInk) }
                        Text("专注统计", style = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = PInk))
                    }
                    Text("每一份专注，都是更好的自己。", modifier = Modifier.padding(start = 16.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PSoft))
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(PCard).padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("统计", "任务", "数据", "日历").forEachIndexed { index, label ->
                    Surface(
                        modifier = Modifier.weight(1f).clickable { tab = index },
                        shape = RoundedCornerShape(11.dp),
                        color = if (tab == index) PBlue else Color.Transparent,
                    ) {
                        Text(
                            label,
                            modifier = Modifier.padding(vertical = 8.dp),
                            textAlign = TextAlign.Center,
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 10.sp,
                                fontWeight = if (tab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (tab == index) Color.White else PInk,
                            ),
                        )
                    }
                }
            }
        }
        if (tab == 0) {
            item { StatsWeekSummary(stats) }
            item {
                StatsTimeAndGoal(stats, weeklyGoal) {
                    val options = listOf(300, 500, 800, 1000)
                    val index = options.indexOf(weeklyGoal).coerceAtLeast(0)
                    weeklyGoal = options[(index + 1) % options.size]
                    goalPrefs.edit().putInt("weekly_goal", weeklyGoal).apply()
                }
            }
        } else if (tab == 1) {
            item { StatsTaskRanking(stats) }
            item { StatsRecentRecords(records) }
        } else if (tab == 2) {
            item { StatsDailyBars("每日专注时长", stats.dailyMinutes) }
            item { StatsDataOverview(stats) }
        } else {
            item { StatsCalendarCard(stats) }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PTile("历史记录", "回顾每一次专注", Icons.Outlined.Timer, PBlue, PBlueSoft, { tab = 1 }, Modifier.weight(1f))
                PTile("数据导出", "生成学习报告", Icons.Outlined.AccessTime, PGreen, PGreenSoft, onOpenExport, Modifier.weight(1f))
                PTile("专注日历", "查看每日轨迹", Icons.Outlined.CalendarMonth, POrange, POrangeSoft, { tab = 3 }, Modifier.weight(1f))
                PTile("成就勋章", "解锁专属荣誉", Icons.Outlined.Star, POrange, POrangeSoft, { showAchievements = true }, Modifier.weight(1f))
            }
        }
    }
    if (showAchievements) {
        StatsAchievementsDialog(stats, records) { showAchievements = false }
    }
}

@Composable
private fun StatsWeekSummary(stats: FocusStats) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(18.dp)).background(PCard).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("本周专注", style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = PInk), modifier = Modifier.weight(1f))
            Text("本周累计", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PSoft))
        }
        Text(stats.weekLabel, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PSoft))
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${stats.weekMinutes}", style = androidx.compose.ui.text.TextStyle(fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = PBlueDeep))
            Text(" 分钟", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PSoft))
        }
        Spacer(Modifier.height(8.dp))
        Row {
            PStat("${stats.weekCount}", "专注次数", "本周", PBlueDeep, Modifier.weight(1f))
            PStat("${formatPomodoroHours(stats.weekMinutes)}", "专注时长(h)", "累计", POrange, Modifier.weight(1f))
            PStat("${stats.efficiency}%", "专注效率", "保持状态", PGreen, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatsTimeAndGoal(stats: FocusStats, weeklyGoal: Int, onCycleGoal: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(PCard).padding(12.dp)) {
            Text("专注时段分布", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PInk))
            Spacer(Modifier.height(8.dp))
            TimeDistribution(stats)
        }
        Column(modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(PCard).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("专注目标达成", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PInk))
                Text("设置目标", modifier = Modifier.clickable(onClick = onCycleGoal), style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft))
            }
            Spacer(Modifier.height(8.dp))
            GoalRing(progress = (stats.weekMinutes / weeklyGoal.toFloat()).coerceIn(0f, 1f))
            Text("${(stats.weekMinutes / weeklyGoal.toFloat() * 100).toInt().coerceIn(0, 100)}%", style = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = PBlueDeep))
            Text("本周 ${stats.weekMinutes}/$weeklyGoal 分钟", style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft))
        }
    }
}

@Composable
private fun StatsTaskRanking(stats: FocusStats) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(PCard).padding(14.dp)) {
        Text("任务专注排行", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = PInk))
        Spacer(Modifier.height(8.dp))
        stats.taskRanking.take(5).forEachIndexed { index, item ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Text("${index + 1}", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = listOf(PBlue, POrange, PGreen, PPurple, PSoft)[index]))
                Spacer(Modifier.width(8.dp))
                Text(item.first, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(modifier = Modifier.width(80.dp).height(5.dp).clip(CircleShape).background(Color(0xFFEDF2FA))) {
                    Box(modifier = Modifier.fillMaxWidth((item.second.toFloat() / (stats.taskRanking.firstOrNull()?.second ?: 1).toFloat()).coerceIn(0f, 1f)).height(5.dp).clip(CircleShape).background(PBlue))
                }
                Spacer(Modifier.width(6.dp))
                Text("${item.second} 分钟", style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft))
            }
        }
        if (stats.taskRanking.isEmpty()) {
            Text("完成一轮专注后，这里会出现任务排行。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PSoft))
        }
    }
}

@Composable
private fun StatsRecentRecords(records: List<FocusRecord>) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(PCard).padding(14.dp)) {
        Text("最近专注", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = PInk))
        Spacer(Modifier.height(6.dp))
        if (records.isEmpty()) {
            Text("还没有专注记录，完成第一轮后会出现在这里。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PSoft))
        } else {
            records.take(8).forEach { record ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(PBlue))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(record.taskTitle.ifBlank { "未命名专注" }, style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${record.modeTitle} · ${record.finishedAt.take(16)}", style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft))
                    }
                    Text("${record.seconds / 60} 分钟", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PBlueDeep))
                }
            }
        }
    }
}

@Composable
private fun StatsDailyBars(title: String, daily: List<Int>) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(18.dp)).background(PCard).padding(14.dp)) {
        Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = PInk))
        Spacer(Modifier.height(10.dp))
        WeeklyBars(daily)
    }
}

@Composable
private fun StatsDataOverview(stats: FocusStats) {
    val bestDay = stats.dailyMinutes.maxOrNull() ?: 0
    val average = if (stats.dailyMinutes.isEmpty()) 0 else stats.dailyMinutes.sum() / stats.dailyMinutes.size
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(PCard).padding(14.dp)) {
        Text("本周数据概览", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = PInk))
        Spacer(Modifier.height(10.dp))
        Row {
            PStat("${stats.weekMinutes}", "本周分钟", "累计", PBlueDeep, Modifier.weight(1f))
            PStat("$average", "日均分钟", "7 天", POrange, Modifier.weight(1f))
            PStat("$bestDay", "单日最高", "峰值", PGreen, Modifier.weight(1f))
            PStat("${stats.streak}", "连续天数", "当前", PPurple, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatsCalendarCard(stats: FocusStats) {
    val today = LocalDate.now()
    val first = today.withDayOfMonth(1)
    val offset = first.dayOfWeek.value - 1
    val days = first.lengthOfMonth()
    val max = (stats.monthMinutes.values.maxOrNull() ?: 1).coerceAtLeast(1)
    val cells = buildList<Int?> {
        repeat(offset) { add(null) }
        for (day in 1..days) add(day)
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(18.dp)).background(PCard).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("专注日历", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = PInk), modifier = Modifier.weight(1f))
            Text(stats.monthLabel, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PSoft))
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                Text(label, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PSoft))
            }
        }
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                week.forEach { day ->
                    if (day == null) {
                        Spacer(Modifier.weight(1f).height(36.dp))
                    } else {
                        val date = first.withDayOfMonth(day)
                        val minutes = stats.monthMinutes[date] ?: 0
                        val alpha = if (minutes <= 0) 0f else (0.16f + 0.7f * minutes / max.toFloat()).coerceIn(0f, 0.86f)
                        Box(
                            modifier = Modifier.weight(1f).padding(2.dp).height(36.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (minutes > 0) PBlue.copy(alpha = alpha) else Color(0xFFF3F7FD)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "$day",
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = 9.sp,
                                    fontWeight = if (date == today) FontWeight.ExtraBold else FontWeight.Normal,
                                    color = if (alpha > 0.45f) Color.White else PInk,
                                ),
                            )
                        }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f).height(36.dp)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("少", style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft))
            Spacer(Modifier.width(4.dp))
            listOf(0.12f, 0.28f, 0.48f, 0.72f).forEach { alpha ->
                Box(modifier = Modifier.padding(horizontal = 2.dp).size(10.dp).clip(RoundedCornerShape(3.dp)).background(PBlue.copy(alpha = alpha)))
            }
            Spacer(Modifier.width(4.dp))
            Text("多", style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft))
            Spacer(Modifier.weight(1f))
            Text("本月 ${stats.monthMinutes.values.sum()} 分钟", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PBlueDeep))
        }
    }
}

@Composable
private fun StatsAchievementsDialog(stats: FocusStats, records: List<FocusRecord>, onDismiss: () -> Unit) {
    val badges = listOf(
        Triple("初次专注", "完成第一轮专注", records.isNotEmpty()),
        Triple("连续三天", "连续专注达到 3 天", stats.streak >= 3),
        Triple("本周 300 分钟", "本周累计专注 300 分钟", stats.weekMinutes >= 300),
        Triple("高效专注", "本周专注效率达到 80%", stats.efficiency >= 80),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("成就勋章") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                badges.forEach { (title, subtitle, unlocked) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Star,
                            contentDescription = null,
                            tint = if (unlocked) POrange else Color(0xFFD5DCE8),
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (unlocked) PInk else PSoft))
                            Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PSoft))
                        }
                        Text(if (unlocked) "已解锁" else "未解锁", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = if (unlocked) PGreen else PSoft))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("知道了") } },
    )
}

@Composable
private fun WeeklyBars(daily: List<Int>) {
    val max = (daily.maxOrNull() ?: 1).coerceAtLeast(1)
    Row(
        modifier = Modifier.fillMaxWidth().height(120.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        daily.forEachIndexed { index, value ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(if (value > 0) "$value" else "", style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft))
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height((18 + 62f * value / max).dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (value > 0) Brush.verticalGradient(listOf(PBlue.copy(alpha = 0.55f), PBlue)) else Brush.verticalGradient(listOf(Color(0xFFEFF4FA), Color(0xFFF7FAFD)))),
                )
                Spacer(Modifier.height(3.dp))
                Text(listOf("一", "二", "三", "四", "五", "六", "日")[index], style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft))
            }
        }
    }
}

@Composable
private fun TimeDistribution(stats: FocusStats) {
    val values = listOf(stats.morning, stats.noon, stats.afternoon, stats.evening)
    val total = values.sum().coerceAtLeast(1)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(76.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(68.dp)) {
                var start = -90f
                val colors = listOf(PBlue, POrange, PGreen, PPurple)
                values.forEachIndexed { index, value ->
                    val sweep = 360f * value / total
                    drawArc(
                        color = colors[index],
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(width = 9.dp.toPx()),
                    )
                    start += sweep
                }
            }
            Text("$total 分", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = PInk))
        }
        Spacer(Modifier.width(6.dp))
        Column {
            listOf("上午" to PBlue, "中午" to POrange, "下午" to PGreen, "晚上" to PPurple).forEachIndexed { index, (label, color) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(color))
                    Spacer(Modifier.width(4.dp))
                    Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PSoft))
                    Text(" ${values[index] * 100 / total}%", style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = PInk))
                }
            }
        }
    }
}

@Composable
private fun GoalRing(progress: Float) {
    Box(contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(62.dp)) {
            val stroke = 7.dp.toPx()
            drawArc(Color(0xFFE9F0FC), -90f, 360f, false, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(PBlue, -90f, 360f * progress, false, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text("${(progress * 100).toInt()}%", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PBlueDeep))
    }
}

private data class FocusStats(
    val todayCount: Int,
    val todayMinutes: Int,
    val weekCount: Int,
    val weekMinutes: Int,
    val weekLabel: String,
    val efficiency: Int,
    val streak: Int,
    val dailyMinutes: List<Int>,
    val morning: Int,
    val noon: Int,
    val afternoon: Int,
    val evening: Int,
    val taskRanking: List<Pair<String, Int>>,
    val monthLabel: String,
    val monthMinutes: Map<LocalDate, Int>,
)

private fun buildFocusStats(records: List<FocusRecord>): FocusStats {
    val formatter = pDate
    val parsed = records.mapNotNull { record ->
        runCatching {
            val at = LocalDateTime.parse(record.finishedAt, formatter)
            FocusStat(at.toLocalDate(), record.taskTitle, record.seconds / 60, at, record.modeTitle)
        }.getOrNull()
    }
    val today = LocalDate.now()
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val week = parsed.filter { !it.date.isBefore(monday) && !it.date.isAfter(monday.plusDays(6)) }
    val todayRecords = parsed.filter { it.date == today }
    val focusRecords = week.filter { it.mode.contains("专注") }
    val efficiency = if (week.isEmpty()) 0 else (focusRecords.size * 100.0 / week.size).toInt().coerceIn(0, 100)
    val daily = (0..6).map { offset -> week.filter { it.date == monday.plusDays(offset.toLong()) }.sumOf { it.minutes } }
    val morning = focusRecords.filter { it.finishedAt.hour < 12 }.sumOf { it.minutes }
    val noon = focusRecords.filter { it.finishedAt.hour in 12..13 }.sumOf { it.minutes }
    val afternoon = focusRecords.filter { it.finishedAt.hour in 14..17 }.sumOf { it.minutes }
    val evening = focusRecords.filter { it.finishedAt.hour >= 18 }.sumOf { it.minutes }
    val ranking = focusRecords.groupBy { it.taskTitle.ifBlank { "未命名专注" } }
        .mapValues { entry -> entry.value.sumOf { it.minutes } }
        .toList()
        .sortedByDescending { it.second }
    val streak = run {
        var count = 0
        var day = today
        while (parsed.any { it.date == day }) {
            count += 1
            day = day.minusDays(1)
        }
        count
    }
    val monthMinutes = parsed
        .filter { it.date.year == today.year && it.date.month == today.month }
        .groupBy { it.date }
        .mapValues { entry -> entry.value.sumOf { it.minutes } }
    return FocusStats(
        todayCount = todayRecords.count { it.mode.contains("专注") },
        todayMinutes = todayRecords.filter { it.mode.contains("专注") }.sumOf { it.minutes },
        weekCount = focusRecords.size,
        weekMinutes = focusRecords.sumOf { it.minutes },
        weekLabel = "${monday.format(DateTimeFormatter.ofPattern("M月d日"))} - ${monday.plusDays(6).format(DateTimeFormatter.ofPattern("M月d日"))}",
        efficiency = efficiency,
        streak = streak,
        dailyMinutes = daily,
        morning = morning,
        noon = noon,
        afternoon = afternoon,
        evening = evening,
        taskRanking = ranking,
        monthLabel = "${today.year}年${today.monthValue}月",
        monthMinutes = monthMinutes,
    )
}

private fun formatPomodoroTime(seconds: Int): String =
    "%02d:%02d".format(seconds.coerceAtLeast(0) / 60, seconds.coerceAtLeast(0) % 60)

private fun formatPomodoroHours(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60}" else String.format("%.1f", minutes / 60.0)
