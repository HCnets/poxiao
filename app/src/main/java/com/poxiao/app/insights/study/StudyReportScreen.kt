package com.poxiao.app.insights.study

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun StudyReportHost(
    onBack: () -> Unit,
    onOpenData: () -> Unit,
    onOpenWrongReview: () -> Unit,
    onOpenFavorites: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { StudyInsightRepository(context) }
    var snapshot by remember { mutableStateOf<StudySnapshot?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableStateOf<StudyDayStat?>(null) }
    LaunchedEffect(Unit) { snapshot = withContext(Dispatchers.IO) { repository.load() } }

    if (showHistory) {
        StudyHistoryReportScreen(
            snapshot = snapshot,
            onBack = { showHistory = false },
            onOpenDay = { selectedDay = it },
        )
    } else {
        StudyDailyReportScreen(
            snapshot = snapshot,
            onBack = onBack,
            onOpenHistory = { showHistory = true },
            onOpenData = onOpenData,
            onOpenWrongReview = onOpenWrongReview,
            onOpenFavorites = onOpenFavorites,
        )
    }
    selectedDay?.let { day ->
        StudyDayDetailDialog(day = day, onDismiss = { selectedDay = null })
    }
}

@Composable
private fun StudyDailyReportScreen(
    snapshot: StudySnapshot?,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenData: () -> Unit,
    onOpenWrongReview: () -> Unit,
    onOpenFavorites: () -> Unit,
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val dateLabel = today.format(DateTimeFormatter.ofPattern("M月d日")) + " " +
        today.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.CHINA)
    val doneTasks = snapshot?.tasks?.count { it.done } ?: 0
    val focusMinutes = snapshot?.today?.focusMinutes ?: 0
    val wrongCorrected = snapshot?.today?.wrongCorrected ?: 0
    val greeting = when (java.time.LocalTime.now().hour) {
        in 5..10 -> "早上好！"
        in 11..13 -> "中午好！"
        in 14..18 -> "下午好！"
        else -> "晚上好！"
    }
    val share: () -> Unit = {
        val text = buildString {
            appendLine("南工破晓 · 学习日报")
            appendLine("$dateLabel")
            appendLine("今日专注：${focusMinutes / 60} 小时 ${focusMinutes % 60} 分")
            appendLine("完成任务：$doneTasks 件")
            appendLine("错题订正：$wrongCorrected 题")
            appendLine("连续学习：${snapshot?.streakDays ?: 0} 天")
            append("每一份专注，都会在未来发光。")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "分享学习日报")) }
        Unit
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "学习日报",
                subtitle = "把今天的努力，变成看得见的成长",
                onBack = onBack,
                height = 220.dp,
                trailing = {
                    Surface(onClick = share, shape = CircleShape, color = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(38.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Share, contentDescription = "分享", tint = StudyColors.Ink, modifier = Modifier.size(19.dp))
                        }
                    }
                },
            ) {
                Text(dateLabel, style = studyText(12, FontWeight.Medium, Color(0xFF2C4A75)))
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(greeting, style = studyText(32, FontWeight.ExtraBold, Color(0xFF12233D)))
                        Spacer(Modifier.height(3.dp))
                        Text("新的一天，也要继续加油呀！", style = studyText(11, FontWeight.Normal, Color(0xFF3E5A7D)))
                    }
                    StudyMascot(size = 100.dp, modifier = Modifier.offset(x = 8.dp, y = (-4).dp))
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "今日学习概览", action = "与昨天对比")
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    val focusValue = if (focusMinutes >= 60) "${focusMinutes / 60}" else "$focusMinutes"
                    val focusUnit = if (focusMinutes >= 60) "小时 ${focusMinutes % 60} 分" else "分钟"
                    StudyMetric(Icons.Rounded.Timer, StudyColors.Blue, focusValue, focusUnit, "今日专注", Modifier.weight(1f))
                    StudyMetric(Icons.Rounded.CheckCircle, StudyColors.Green, "$doneTasks", "件", "完成任务", Modifier.weight(1f))
                    StudyMetric(Icons.Rounded.Description, StudyColors.Orange, "$wrongCorrected", "题", "错题订正", Modifier.weight(1f))
                    StudyMetric(Icons.Rounded.LocalFireDepartment, StudyColors.Red, "${snapshot?.streakDays ?: 0}", "天", "连续学习", Modifier.weight(1f))
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "今日三件事", action = "$doneTasks/${snapshot?.tasks?.size ?: 0} 已完成")
                Spacer(Modifier.height(10.dp))
                val tasks = snapshot?.tasks.orEmpty()
                if (tasks.isEmpty()) {
                    StudyEmptyCard("今天还没有安排任务，去待办里添加第一件事吧。")
                } else {
                    tasks.forEachIndexed { index, task ->
                        StudyTaskReportRow(index = index, task = task)
                        if (index != tasks.lastIndex) Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(StudyColors.BlueSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.BarChart, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("今日评价", style = studyText(14, FontWeight.ExtraBold, StudyColors.Ink))
                        Spacer(Modifier.height(3.dp))
                        Text(
                            when {
                                doneTasks > 0 && wrongCorrected > 0 -> "“ 专注的你，正在走向更好的自己。”"
                                doneTasks > 0 -> "“ 先把今天做完，答案会在路上出现。”"
                                else -> "“ 从一件小事开始，今天就会不一样。”"
                            },
                            style = studyText(10, FontWeight.Normal, StudyColors.Soft),
                        )
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(StudyColors.OrangeSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = StudyColors.Orange, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("明日建议", style = studyText(14, FontWeight.ExtraBold, StudyColors.Ink))
                        Spacer(Modifier.height(7.dp))
                        val first = if (focusMinutes < 60) "先安排 30 分钟专注，把学习节奏接上" else "保持今天的专注节奏，明天再加 10 分钟"
                        val weak = snapshot?.weakPoints?.firstOrNull()?.name
                        val second = if (weak != null) "安排 20 分钟回炉「$weak」" else "睡前用 10 分钟复盘今天的笔记"
                        SuggestionLine(1, first)
                        Spacer(Modifier.height(4.dp))
                        SuggestionLine(2, second)
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReportShortcut(Icons.Rounded.History, "回顾历史", "查看往日记录", StudyColors.Purple, onOpenHistory, Modifier.weight(1f))
                ReportShortcut(Icons.Rounded.Insights, "学习数据", "查看统计分析", StudyColors.Green, onOpenData, Modifier.weight(1f))
                ReportShortcut(Icons.Rounded.Description, "错题本", "巩固薄弱知识", StudyColors.Orange, onOpenWrongReview, Modifier.weight(1f))
                ReportShortcut(Icons.Rounded.Bookmark, "收藏夹", "管理学习资料", StudyColors.Blue, onOpenFavorites, Modifier.weight(1f))
            }
        }
        item {
            StudyActionButton(
                text = "分享今日日报",
                onClick = share,
                icon = Icons.Rounded.Share,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun StudyTaskReportRow(index: Int, task: StudyTaskRow) {
    val accents = listOf(StudyColors.Red, StudyColors.Orange, StudyColors.Green, StudyColors.Purple)
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7FAFF)).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).background(accents[index % accents.size].copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Text("${index + 1}", style = studyText(10, FontWeight.ExtraBold, accents[index % accents.size]))
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier.size(20.dp).clip(CircleShape).background(if (task.done) StudyColors.Green else Color.White)
                .then(if (task.done) Modifier else Modifier.border(1.dp, Color(0xFFD8E2F0), CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            if (task.done) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(task.title, style = studyText(11, FontWeight.Bold, StudyColors.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(task.course, style = studyText(8, FontWeight.Normal, StudyColors.Soft), maxLines = 1)
        }
        Text("${task.minutes} 分钟", style = studyText(9, FontWeight.Medium, StudyColors.Soft))
    }
}

@Composable
private fun SuggestionLine(number: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text("$number", style = studyText(10, FontWeight.ExtraBold, StudyColors.Orange))
        Spacer(Modifier.width(8.dp))
        Text(text, style = studyText(10, FontWeight.Normal, StudyColors.Ink))
    }
}

@Composable
private fun ReportShortcut(
    icon: ImageVector,
    title: String,
    subtitle: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(title, style = studyText(9, FontWeight.Bold, StudyColors.Ink), maxLines = 1)
        Text(subtitle, style = studyText(7, FontWeight.Normal, StudyColors.Soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StudyHistoryReportScreen(
    snapshot: StudySnapshot?,
    onBack: () -> Unit,
    onOpenDay: (StudyDayStat) -> Unit,
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val weekStart = today.minusDays(6)
    val monthLabel = today.format(DateTimeFormatter.ofPattern("yyyy年M月"))
    val days = snapshot?.days.orEmpty().reversed()
    val weekFocus = snapshot?.days.orEmpty().sumOf { it.focusMinutes }
    val weekWrong = snapshot?.days.orEmpty().sumOf { it.wrongCorrected }
    val weekDays = snapshot?.days.orEmpty().count { it.focusMinutes > 0 || it.tasksDone > 0 || it.wrongCorrected > 0 }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "历史日报",
                subtitle = "每一天，都有迹可循",
                onBack = onBack,
                height = 198.dp,
                trailing = {
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(38.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = StudyColors.Ink, modifier = Modifier.size(19.dp))
                        }
                    }
                },
            ) {
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(monthLabel, style = studyText(20, FontWeight.ExtraBold, Color(0xFF12233D)), modifier = Modifier.weight(1f))
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(30.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(18.dp)) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = CircleShape, color = StudyColors.Blue, modifier = Modifier.size(30.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "本周汇总", action = "${weekStart.format(DateTimeFormatter.ofPattern("M月d日"))} - ${today.format(DateTimeFormatter.ofPattern("M月d日"))}")
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    StudyMetric(Icons.Rounded.CalendarMonth, StudyColors.Blue, "$weekDays", "天", "学习天数", Modifier.weight(1f))
                    StudyMetric(Icons.Rounded.Timer, StudyColors.Purple, "${weekFocus / 60}", "小时", "专注时长", Modifier.weight(1f))
                    StudyMetric(Icons.Rounded.Description, StudyColors.Orange, "$weekWrong", "题", "订正错题", Modifier.weight(1f))
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "近 7 天日报", action = "全部课程")
                Spacer(Modifier.height(8.dp))
                days.forEach { day ->
                    HistoryDayRow(day = day, onClick = { onOpenDay(day) })
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(StudyColors.BlueSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.BarChart, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("按课程查看", style = studyText(13, FontWeight.ExtraBold, StudyColors.Ink))
                        Text("选择课程，查看历史学习情况", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                    }
                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(16.dp))
                }
            }
        }
        item {
            StudyActionButton(
                text = "导出历史日报",
                onClick = {
                    val text = buildString {
                        appendLine("南工破晓 · 历史日报")
                        days.forEach { day ->
                            appendLine("${day.date} 专注 ${day.focusMinutes} 分 · 完成 ${day.tasksDone} 件 · 订正 ${day.wrongCorrected} 题")
                        }
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    runCatching { context.startActivity(Intent.createChooser(intent, "导出历史日报")) }
                    Unit
                },
                icon = Icons.Rounded.Share,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun HistoryDayRow(day: StudyDayStat, onClick: () -> Unit) {
    val weekday = day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.CHINA)
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (day.date == LocalDate.now()) StudyColors.BlueSoft else Color(0xFFF7FAFF)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${day.date.dayOfMonth}", style = studyText(18, FontWeight.ExtraBold, StudyColors.Ink))
            Text("${day.date.monthValue}月", style = studyText(7, FontWeight.Normal, StudyColors.Soft))
            Text(weekday, style = studyText(7, FontWeight.Normal, StudyColors.Soft))
        }
        Spacer(Modifier.width(14.dp))
        ReportDayValue(Icons.Rounded.Timer, StudyColors.Blue, "${day.focusMinutes / 60}小时${day.focusMinutes % 60}分")
        Spacer(Modifier.width(8.dp))
        ReportDayValue(Icons.Rounded.CheckCircle, StudyColors.Green, "${day.tasksDone}件")
        Spacer(Modifier.width(8.dp))
        ReportDayValue(Icons.Rounded.Description, StudyColors.Orange, "${day.wrongCorrected}题")
        Spacer(Modifier.weight(1f))
        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun ReportDayValue(icon: ImageVector, color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text(text, style = studyText(9, FontWeight.Medium, StudyColors.Ink))
    }
}

@Composable
private fun StudyDayDetailDialog(day: StudyDayStat, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${day.date.format(DateTimeFormatter.ofPattern("M月d日"))} 学习日报", style = studyText(16, FontWeight.ExtraBold, StudyColors.Ink)) },
        text = {
            Column {
                Text("专注 ${day.focusMinutes / 60} 小时 ${day.focusMinutes % 60} 分", style = studyText(11, FontWeight.Medium, StudyColors.Ink))
                Spacer(Modifier.height(6.dp))
                Text("完成任务 ${day.tasksDone} 件 · 订正错题 ${day.wrongCorrected} 题", style = studyText(11, FontWeight.Normal, StudyColors.Soft))
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}
