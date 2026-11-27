package com.poxiao.app.insights.study

import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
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
import kotlin.math.roundToInt

private enum class DataPeriod(val label: String) {
    Week("本周"),
    Month("本月"),
    Term("本学期"),
}

private sealed interface StudyDataRoute {
    data object Home : StudyDataRoute
    data class Course(val name: String) : StudyDataRoute
    data class Weak(val name: String) : StudyDataRoute
}

@Composable
internal fun StudyDataHost(
    onBack: () -> Unit,
    onOpenPaper: (String, Boolean) -> Unit,
    onOpenWrongReview: () -> Unit,
    onOpenDailyReport: () -> Unit,
    onOpenExport: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { StudyInsightRepository(context) }
    var snapshot by remember { mutableStateOf<StudySnapshot?>(null) }
    var route by remember { mutableStateOf<StudyDataRoute>(StudyDataRoute.Home) }
    LaunchedEffect(Unit) { snapshot = withContext(Dispatchers.IO) { repository.load() } }

    when (val current = route) {
        StudyDataRoute.Home -> StudyDataScreen(
            snapshot = snapshot,
            onBack = onBack,
            onOpenCourse = { route = StudyDataRoute.Course(it) },
            onOpenWeak = { route = StudyDataRoute.Weak(it) },
            onOpenDailyReport = onOpenDailyReport,
            onOpenExport = onOpenExport,
        )
        is StudyDataRoute.Course -> StudyCourseDetailScreen(
            course = snapshot?.courses?.firstOrNull { it.name == current.name },
            onBack = { route = StudyDataRoute.Home },
            onOpenWeak = { route = StudyDataRoute.Weak(it) },
            onOpenPaper = onOpenPaper,
            onPractice = onOpenWrongReview,
        )
        is StudyDataRoute.Weak -> StudyWeakPointScreen(
            point = snapshot?.weakPoints?.firstOrNull { it.name == current.name },
            peers = snapshot?.weakPoints.orEmpty(),
            onBack = { route = StudyDataRoute.Home },
            onOpenCourse = { route = StudyDataRoute.Course(it) },
            onOpenPaper = onOpenPaper,
            onPractice = onOpenWrongReview,
            onOpenReport = onOpenDailyReport,
        )
    }
}

@Composable
private fun StudyDataScreen(
    snapshot: StudySnapshot?,
    onBack: () -> Unit,
    onOpenCourse: (String) -> Unit,
    onOpenWeak: (String) -> Unit,
    onOpenDailyReport: () -> Unit,
    onOpenExport: () -> Unit,
) {
    var period by remember { mutableStateOf(DataPeriod.Week) }
    val periodDays = when (period) {
        DataPeriod.Week -> snapshot?.days.orEmpty()
        DataPeriod.Month -> snapshot?.monthDays.orEmpty()
        DataPeriod.Term -> snapshot?.termWeeks.orEmpty()
    }
    val focusMinutes = periodDays.sumOf { it.focusMinutes }
    val focusSessions = periodDays.sumOf { it.focusSessions }
    val labels = when (period) {
        DataPeriod.Week -> listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        DataPeriod.Month -> listOf("30天前", "20天前", "10天前", "今天")
        DataPeriod.Term -> listOf("16周前", "12周前", "8周前", "4周前", "本周")
    }
    val points = periodDays.map { it.focusMinutes.toFloat() }
    val weekDeltaMinutes = (snapshot?.weekFocusMinutes ?: 0) - (snapshot?.previousWeekFocusMinutes ?: 0)
    val weekDeltaSessions = (snapshot?.days.orEmpty().sumOf { it.focusSessions }) - (snapshot?.previousWeekFocusSessions ?: 0)
    val weekDeltaTasks = (snapshot?.days.orEmpty().sumOf { it.tasksDone }) - (snapshot?.previousWeekTasksDone ?: 0)
    val weekDeltaWrongs = (snapshot?.days.orEmpty().sumOf { it.wrongCorrected }) - (snapshot?.previousWeekWrongCorrected ?: 0)
    val courses = snapshot?.courses.orEmpty()
    val visibleCourses = courses.filter { it.minutes > 0 }
    val totalCourseMinutes = visibleCourses.sumOf { it.minutes }
    val colors = listOf(StudyColors.Blue, StudyColors.Green, StudyColors.Orange, StudyColors.Purple, StudyColors.Teal)
    val slices = if (totalCourseMinutes > 0) {
        visibleCourses.take(4).mapIndexed { index, course ->
            colors[index % colors.size] to course.minutes.toFloat()
        }
    } else {
        listOf(Color(0xFFE3EBF7) to 1f)
    }
    val weak = snapshot?.weakPoints.orEmpty().take(3)
    val today = LocalDate.now()
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "学习数据",
                subtitle = "看见投入，也看见进步",
                onBack = onBack,
                height = 218.dp,
            ) {
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.82f)).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DataPeriod.entries.forEach { item ->
                        Surface(
                            onClick = { period = item },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (period == item) StudyColors.Blue else Color.Transparent,
                        ) {
                            Text(
                                item.label,
                                modifier = Modifier.padding(vertical = 9.dp),
                                style = studyText(10, if (period == item) FontWeight.Bold else FontWeight.Medium, if (period == item) Color.White else StudyColors.Soft),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (period) {
                            DataPeriod.Week -> "${today.minusDays(6).format(DateTimeFormatter.ofPattern("M月d日"))} - ${today.format(DateTimeFormatter.ofPattern("M月d日"))}"
                            DataPeriod.Month -> "近 30 天"
                            DataPeriod.Term -> "本学期 16 周"
                        },
                        modifier = Modifier.weight(1f),
                        style = studyText(10, FontWeight.Medium, Color(0xFF2C4A75)),
                    )
                    StudyMascot(size = 76.dp)
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp), padding = PaddingValues(horizontal = 8.dp, vertical = 14.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    StudyMetric(
                        Icons.Rounded.Timer, StudyColors.Blue,
                        String.format(Locale.CHINA, "%.1f", focusMinutes / 60f), "小时", "学习时长",
                        Modifier.weight(1f),
                        if (period == DataPeriod.Week) signed(weekDeltaMinutes, " 分钟") else null,
                    )
                    StudyMetric(
                        Icons.Rounded.Insights, StudyColors.Green, "$focusSessions", "次", "专注次数",
                        Modifier.weight(1f),
                        if (period == DataPeriod.Week) signed(weekDeltaSessions, " 次") else null,
                    )
                    StudyMetric(
                        Icons.Rounded.CheckCircle, StudyColors.Orange, "${snapshot?.taskCompletionPercent ?: 0}", "%", "任务完成率",
                        Modifier.weight(1f),
                        if (period == DataPeriod.Week) signed(weekDeltaTasks, " 件") else null,
                    )
                    StudyMetric(
                        Icons.Rounded.Description, StudyColors.Purple, "${snapshot?.accuracyPercent ?: 0}", "%", "错题订正率",
                        Modifier.weight(1f),
                        if (period == DataPeriod.Week) signed(weekDeltaWrongs, " 题") else null,
                    )
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "学习时长趋势", action = "单位：小时")
                Spacer(Modifier.height(8.dp))
                StudyLineChart(
                    points = points,
                    labels = labels,
                    modifier = Modifier.height(150.dp),
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StudyCard(modifier = Modifier.weight(1.45f), padding = PaddingValues(14.dp)) {
                    StudySectionHeader(title = "课程投入分布", action = "查看详情", onAction = { (visibleCourses.firstOrNull { it.name != "其他" } ?: visibleCourses.firstOrNull())?.let { onOpenCourse(it.name) } })
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StudyDonut(
                            slices = slices,
                            centerTop = String.format(Locale.CHINA, "%.1f", focusMinutes / 60f),
                            centerBottom = "小时",
                            modifier = Modifier.size(92.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            visibleCourses.take(4).forEachIndexed { index, course ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(6.dp).clip(CircleShape).background(colors[index % colors.size]))
                                    Spacer(Modifier.width(5.dp))
                                    Text(course.name, modifier = Modifier.weight(1f), style = studyText(8, FontWeight.Normal, StudyColors.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (totalCourseMinutes == 0) "0%" else "${(course.minutes * 100.0 / totalCourseMinutes).roundToInt()}%",
                                        style = studyText(8, FontWeight.Medium, StudyColors.Soft),
                                    )
                                }
                            }
                            if (visibleCourses.isEmpty()) Text("暂无课程投入", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                        }
                    }
                }
                StudyCard(modifier = Modifier.weight(1f), padding = PaddingValues(14.dp)) {
                    StudySectionHeader(title = "整体掌握度")
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        StudyRing(percent = snapshot?.masteryPercent ?: 0, color = StudyColors.Blue, modifier = Modifier.size(92.dp))
                    }
                    Text(
                        "错题正确率 ${snapshot?.accuracyPercent ?: 0}%",
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        style = studyText(8, FontWeight.Normal, StudyColors.Soft),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StudyCard(modifier = Modifier.weight(1.35f), padding = PaddingValues(14.dp)) {
                    StudySectionHeader(title = "薄弱考点 Top 3", action = "查看详情", onAction = { weak.firstOrNull()?.let { onOpenWeak(it.name) } })
                    Spacer(Modifier.height(8.dp))
                    if (weak.isEmpty()) {
                        Text("暂时没有薄弱考点", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                    } else {
                        weak.forEachIndexed { index, point ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(19.dp).clip(RoundedCornerShape(6.dp)).background(listOf(StudyColors.RedSoft, StudyColors.OrangeSoft, StudyColors.GreenSoft)[index]),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("${index + 1}", style = studyText(9, FontWeight.ExtraBold, listOf(StudyColors.Red, StudyColors.Orange, StudyColors.Green)[index]))
                                }
                                Spacer(Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${point.course} · ${point.name}", style = studyText(8, FontWeight.Medium, StudyColors.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(3.dp))
                                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0xFFE9F0FC))) {
                                        Box(Modifier.fillMaxWidth((point.masteryPercent / 100f).coerceIn(0.04f, 1f)).height(4.dp).clip(CircleShape).background(listOf(StudyColors.Red, StudyColors.Orange, StudyColors.Green)[index]))
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("${point.masteryPercent}%", style = studyText(8, FontWeight.Bold, StudyColors.Soft))
                            }
                            if (index != weak.lastIndex) Spacer(Modifier.height(8.dp))
                        }
                    }
                }
                StudyCard(modifier = Modifier.weight(1f), padding = PaddingValues(14.dp)) {
                    StudySectionHeader(title = "连续学习天数")
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = StudyColors.Orange, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${snapshot?.streakDays ?: 0}", style = studyText(26, FontWeight.ExtraBold, StudyColors.Ink))
                        Text("天", style = studyText(9, FontWeight.Medium, StudyColors.Soft))
                    }
                    Text("再坚持 1 天即可获得新徽章", style = studyText(7, FontWeight.Normal, StudyColors.Soft))
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        snapshot?.days.orEmpty().forEach { day ->
                            val active = day.focusMinutes > 0 || day.tasksDone > 0 || day.wrongCorrected > 0
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier.size(17.dp).clip(CircleShape).background(if (active) StudyColors.Blue else Color(0xFFE9F0FC)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (active) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                                Text(
                                    day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.CHINA).takeLast(1),
                                    style = studyText(7, FontWeight.Normal, StudyColors.Soft),
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DataShortcut(Icons.Rounded.MenuBook, "课程详情", "查看课程学习情况", StudyColors.Blue, { (visibleCourses.firstOrNull { it.name != "其他" } ?: visibleCourses.firstOrNull())?.let { onOpenCourse(it.name) } }, Modifier.weight(1f))
                DataShortcut(Icons.Rounded.Description, "考点详情", "查看考点掌握情况", StudyColors.Orange, { weak.firstOrNull()?.let { onOpenWeak(it.name) } }, Modifier.weight(1f))
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DataShortcut(Icons.Rounded.BarChart, "学习报告", "生成阶段学习报告", StudyColors.Purple, onOpenDailyReport, Modifier.weight(1f))
                DataShortcut(Icons.Rounded.Insights, "数据导出", "导出学习数据", StudyColors.Green, onOpenExport, Modifier.weight(1f))
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(18.dp)).background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFFEAF3FF), Color(0xFFF7FAFF))),
                ).padding(16.dp),
            ) {
                Text("“ 每一份专注，都会在未来发光。”", style = studyText(12, FontWeight.Bold, StudyColors.Deep))
                Spacer(Modifier.height(4.dp))
                Text("南工破晓 · 陪你走过每一次考试", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
            }
        }
    }
}

@Composable
private fun DataShortcut(
    icon: ImageVector,
    title: String,
    subtitle: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = studyText(10, FontWeight.Bold, StudyColors.Ink))
            Text(subtitle, style = studyText(7, FontWeight.Normal, StudyColors.Soft), maxLines = 1)
        }
        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(13.dp))
    }
}

private fun signed(value: Int, unit: String): String = when {
    value > 0 -> "较上期 +$value$unit"
    value < 0 -> "较上期 $value$unit"
    else -> "较上期持平"
}

@Composable
private fun StudyCourseDetailScreen(
    course: StudyCourseModel?,
    onBack: () -> Unit,
    onOpenWeak: (String) -> Unit,
    onOpenPaper: (String, Boolean) -> Unit,
    onPractice: () -> Unit,
) {
    if (course == null) {
        StudyDataEmptyPage(title = "课程投入详情", subtitle = "这门课，你把时间花在了哪里", onBack = onBack, message = "还没有可分析的课程数据。")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "课程投入详情",
                subtitle = "这门课，你把时间花在了哪里",
                onBack = onBack,
                height = 200.dp,
            ) {
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.86f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(StudyColors.Purple.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = StudyColors.Purple, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(course.name, style = studyText(20, FontWeight.ExtraBold, StudyColors.Ink))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            CourseTag("课程")
                            CourseTag("掌握度 ${course.masteryPercent}%")
                        }
                    }
                    StudyMascot(size = 70.dp)
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp), padding = PaddingValues(horizontal = 4.dp, vertical = 14.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    StudyMetric(Icons.Rounded.Timer, StudyColors.Blue, String.format(Locale.CHINA, "%.1f", course.minutes / 60f), "小时", "学习时长", Modifier.weight(1f))
                    StudyMetric(Icons.Rounded.Insights, StudyColors.Green, "${course.focusCount}", "次", "专注次数", Modifier.weight(1f))
                    StudyMetric(Icons.Rounded.CheckCircle, StudyColors.Orange, "${course.tasksDone}", "个", "完成任务数", Modifier.weight(1f))
                    StudyMetric(Icons.Rounded.Description, StudyColors.Red, "${course.wrongCount}", "个", "错题数", Modifier.weight(1f))
                    StudyMetric(Icons.Rounded.Star, StudyColors.Purple, "${course.masteryPercent}", "%", "掌握度", Modifier.weight(1f))
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "近 4 周学习时长趋势", action = "单位：小时")
                Spacer(Modifier.height(10.dp))
                StudyBarChart(
                    values = course.weeklyMinutes.map { it / 60f },
                    labels = listOf("4周前", "3周前", "2周前", "本周"),
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StudyCard(modifier = Modifier.weight(1.4f), padding = PaddingValues(14.dp)) {
                    StudySectionHeader(title = "薄弱考点 Top 3")
                    Spacer(Modifier.height(8.dp))
                    if (course.weakPoints.isEmpty()) {
                        Text("这门课暂时没有薄弱考点", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                    } else {
                        course.weakPoints.forEachIndexed { index, point ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onOpenWeak(point.name) }) {
                                Box(modifier = Modifier.size(19.dp).clip(RoundedCornerShape(6.dp)).background(listOf(StudyColors.RedSoft, StudyColors.OrangeSoft, StudyColors.GreenSoft)[index]), contentAlignment = Alignment.Center) {
                                    Text("${index + 1}", style = studyText(9, FontWeight.ExtraBold, listOf(StudyColors.Red, StudyColors.Orange, StudyColors.Green)[index]))
                                }
                                Spacer(Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(point.name, style = studyText(9, FontWeight.Medium, StudyColors.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(3.dp))
                                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0xFFE9F0FC))) {
                                        Box(Modifier.fillMaxWidth((point.masteryPercent / 100f).coerceIn(0.04f, 1f)).height(4.dp).clip(CircleShape).background(listOf(StudyColors.Red, StudyColors.Orange, StudyColors.Green)[index]))
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("${point.masteryPercent}%", style = studyText(8, FontWeight.Bold, StudyColors.Soft))
                            }
                            if (index != course.weakPoints.lastIndex) Spacer(Modifier.height(8.dp))
                        }
                    }
                }
                StudyCard(modifier = Modifier.weight(1f), padding = PaddingValues(14.dp)) {
                    StudySectionHeader(title = "知识点掌握度")
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        StudyRing(percent = course.masteryPercent, color = StudyColors.Blue, modifier = Modifier.size(88.dp))
                    }
                    KnowledgeLegend("已掌握", course.knowledgeMastered, StudyColors.Blue)
                    KnowledgeLegend("正在学习", course.knowledgeLearning, Color(0xFF9DC2FF))
                    KnowledgeLegend("未掌握", course.knowledgeUnmastered, Color(0xFFD8E2F0))
                }
            }
        }
        if (course.papers.isNotEmpty()) {
            item {
                StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    StudySectionHeader(title = "相关真题与模拟卷", action = "查看全部")
                    Spacer(Modifier.height(6.dp))
                    course.papers.forEach { paper ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7FAFF)).clickable { onOpenPaper(paper.id, paper.isMock) }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(if (paper.isMock) StudyColors.OrangeSoft else StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                                Icon(if (paper.isMock) Icons.Rounded.Description else Icons.Rounded.MenuBook, contentDescription = null, tint = if (paper.isMock) StudyColors.Orange else StudyColors.Blue, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(paper.title, style = studyText(10, FontWeight.Bold, StudyColors.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(paper.subtitle, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                            }
                            Text("去练习 ›", style = studyText(9, FontWeight.Bold, StudyColors.Deep))
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudyActionButton(text = "去复习", onClick = onPractice, primary = false, icon = Icons.Rounded.MenuBook, modifier = Modifier.weight(1f))
                StudyActionButton(text = "去练习", onClick = onPractice, icon = Icons.Rounded.PlayArrow, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CourseTag(text: String) {
    Text(text, modifier = Modifier.clip(RoundedCornerShape(50)).background(StudyColors.BlueSoft).padding(horizontal = 7.dp, vertical = 2.dp), style = studyText(7, FontWeight.Medium, StudyColors.Deep))
}

@Composable
private fun KnowledgeLegend(label: String, count: Int, color: Color) {
    Row(modifier = Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, modifier = Modifier.weight(1f), style = studyText(7, FontWeight.Normal, StudyColors.Soft))
        Text("$count", style = studyText(7, FontWeight.Bold, StudyColors.Ink))
    }
}

@Composable
private fun StudyWeakPointScreen(
    point: StudyWeakPointModel?,
    peers: List<StudyWeakPointModel>,
    onBack: () -> Unit,
    onOpenCourse: (String) -> Unit,
    onOpenPaper: (String, Boolean) -> Unit,
    onPractice: () -> Unit,
    onOpenReport: () -> Unit,
) {
    if (point == null) {
        StudyDataEmptyPage(title = "薄弱考点", subtitle = "把最容易丢分的地方补上", onBack = onBack, message = "暂时没有这个考点的数据。")
        return
    }
    val context = LocalContext.current
    var starred by remember { mutableStateOf(false) }
    var showExplanation by remember { mutableStateOf(false) }
    val sample = point.sample
    val peersMastered = peers.filter { it.course == point.course && it.name != point.name && it.masteryPercent >= 60 }.take(3)
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "薄弱考点",
                subtitle = "把最容易丢分的地方补上",
                onBack = onBack,
                height = 195.dp,
            ) {
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.86f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Insights, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(23.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(point.name, style = studyText(19, FontWeight.ExtraBold, StudyColors.Ink))
                        Text(point.course, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    }
                    Row(modifier = Modifier.clickable { if (point.course.isNotBlank()) onOpenCourse(point.course) }, verticalAlignment = Alignment.CenterVertically) {
                        Text("查看课程", style = studyText(8, FontWeight.Medium, StudyColors.Deep))
                        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Deep, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp), padding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    WeakMetric(Icons.Rounded.Description, StudyColors.Red, "错误次数", "${point.wrongCount}", "次", Modifier.weight(1f))
                    Box(modifier = Modifier.height(56.dp).width(1.dp).background(StudyColors.Line))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        StudyRing(percent = point.masteryPercent, color = StudyColors.Blue, modifier = Modifier.size(70.dp), label = "掌握度")
                    }
                    Box(modifier = Modifier.height(56.dp).width(1.dp).background(StudyColors.Line))
                    WeakMetric(Icons.Rounded.CalendarMonth, StudyColors.Purple, "最近错误时间", point.lastWrongLabel, "", Modifier.weight(1f))
                    Box(modifier = Modifier.height(56.dp).width(1.dp).background(StudyColors.Line))
                    WeakMetric(Icons.Rounded.Description, StudyColors.Orange, "关联题目数", "${point.questionCount}", "道", Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "真题 ${point.paperCount} | 模拟 ${point.mockCount}",
                    modifier = Modifier.fillMaxWidth(),
                    style = studyText(8, FontWeight.Normal, StudyColors.Soft),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "典型错题", action = "查看更多")
                Spacer(Modifier.height(8.dp))
                if (sample == null) {
                    StudyEmptyCard("这个考点还没有典型错题。")
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(sample.typeLabel, modifier = Modifier.clip(RoundedCornerShape(50)).background(StudyColors.BlueSoft).padding(horizontal = 8.dp, vertical = 3.dp), style = studyText(7, FontWeight.Bold, StudyColors.Deep))
                        Spacer(Modifier.weight(1f))
                        Text(sample.sourceLabel, style = studyText(7, FontWeight.Normal, StudyColors.Soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(sample.stem, style = studyText(12, FontWeight.Bold, StudyColors.Ink))
                    Spacer(Modifier.height(8.dp))
                    val correctLetters = sample.correctAnswer.uppercase().filter { it in 'A'..'Z' }
                    sample.options.take(4).forEachIndexed { index, option ->
                        val letter = ('A' + index).toString()
                        val isCorrect = letter in correctLetters
                        val isUser = sample.userAnswer.contains(letter)
                        val bg = when {
                            isCorrect -> StudyColors.GreenSoft
                            isUser -> StudyColors.RedSoft
                            else -> Color(0xFFF7FAFF)
                        }
                        val accent = when {
                            isCorrect -> StudyColors.Green
                            isUser -> StudyColors.Red
                            else -> StudyColors.Soft
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(9.dp)).background(bg).padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(if (isCorrect || isUser) accent else Color(0xFFEFF3FA)), contentAlignment = Alignment.Center) {
                                Text(letter, style = studyText(8, FontWeight.Bold, if (isCorrect || isUser) Color.White else StudyColors.Soft))
                            }
                            Spacer(Modifier.width(7.dp))
                            Text(option, modifier = Modifier.weight(1f), style = studyText(10, FontWeight.Normal, StudyColors.Ink))
                            if (isCorrect) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StudyColors.Green, modifier = Modifier.size(14.dp))
                            else if (isUser) Icon(Icons.Rounded.Description, contentDescription = null, tint = StudyColors.Red, modifier = Modifier.size(13.dp))
                        }
                    }
                    if (sample.options.isEmpty()) {
                        Text("我的答案：${sample.userAnswer.ifBlank { "未作答" }}    正确答案：${sample.correctAnswer}", style = studyText(9, FontWeight.Medium, StudyColors.Soft))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(StudyColors.RedSoft).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("我的答案：", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                        Text(sample.userAnswer.ifBlank { "未作答" }, style = studyText(9, FontWeight.Bold, StudyColors.Red))
                        Spacer(Modifier.width(10.dp))
                        Text("正确答案：", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                        Text(sample.correctAnswer, style = studyText(9, FontWeight.Bold, StudyColors.Green))
                        Spacer(Modifier.weight(1f))
                        Text(if (showExplanation) "收起解析" else "查看解析 ›", modifier = Modifier.clickable { showExplanation = !showExplanation }, style = studyText(8, FontWeight.Bold, StudyColors.Deep))
                    }
                    if (showExplanation) {
                        Spacer(Modifier.height(6.dp))
                        Text(sample.explanation.ifBlank { "暂无解析。" }, style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        repeat(5) { index ->
                            Box(
                                modifier = Modifier.padding(horizontal = 2.dp).size(if (index == 0) 6.dp else 4.dp).clip(CircleShape)
                                    .background(if (index == 0) StudyColors.Blue else Color(0xFFD8E2F0)),
                            )
                        }
                    }
                }
            }
        }
        if (peersMastered.isNotEmpty()) {
            item {
                StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    StudySectionHeader(title = "同类已掌握考点", action = "查看更多")
                    Spacer(Modifier.height(6.dp))
                    peersMastered.forEach { peer ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(StudyColors.GreenSoft), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StudyColors.Green, modifier = Modifier.size(15.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(peer.name, style = studyText(10, FontWeight.Bold, StudyColors.Ink))
                                Text(peer.course, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                            }
                            Text("掌握度 ${peer.masteryPercent}%", style = studyText(8, FontWeight.Medium, StudyColors.Soft))
                            Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudyActionButton(text = "加入回炉", onClick = onPractice, primary = false, icon = Icons.Rounded.Refresh, modifier = Modifier.weight(1f))
                StudyActionButton(text = "开始专项练习", onClick = onPractice, icon = Icons.Rounded.PlayArrow, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                WeakFooterAction(Icons.Rounded.Star, if (starred) "已收藏" else "收藏考点", if (starred) StudyColors.Orange else StudyColors.Soft) {
                    starred = !starred
                    Toast.makeText(context, if (starred) "已收藏考点" else "已取消收藏", Toast.LENGTH_SHORT).show()
                }
                WeakFooterAction(Icons.Rounded.Description, "查看真题", StudyColors.Soft) {
                    sample?.takeIf { !it.isNote }?.paperId?.takeIf { it.isNotBlank() }?.let { onOpenPaper(it, false) } ?: onPractice()
                }
                WeakFooterAction(Icons.Rounded.MenuBook, "查看模拟卷", StudyColors.Soft) {
                    sample?.takeIf { !it.isNote && it.isMockPaper }?.paperId?.takeIf { it.isNotBlank() }?.let { onOpenPaper(it, true) } ?: onPractice()
                }
                WeakFooterAction(Icons.Rounded.BarChart, "学习报告", StudyColors.Soft, onOpenReport)
            }
        }
    }
}

@Composable
private fun WeakMetric(icon: ImageVector, color: Color, label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(color.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = studyText(7, FontWeight.Normal, StudyColors.Soft))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = studyText(19, FontWeight.ExtraBold, StudyColors.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (unit.isNotBlank()) Text(unit, style = studyText(8, FontWeight.Medium, StudyColors.Soft))
        }
    }
}

@Composable
private fun WeakFooterAction(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Column(modifier = Modifier.width(72.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, style = studyText(8, FontWeight.Normal, StudyColors.Soft), maxLines = 1)
    }
}

@Composable
private fun StudyDataEmptyPage(title: String, subtitle: String, onBack: () -> Unit, message: String) {
    Column(modifier = Modifier.fillMaxSize().background(StudyColors.Bg)) {
        StudyHero(title = title, subtitle = subtitle, onBack = onBack, height = 200.dp) {
            Spacer(Modifier.weight(1f))
        }
        StudyEmptyCard(message, modifier = Modifier.padding(16.dp))
    }
}