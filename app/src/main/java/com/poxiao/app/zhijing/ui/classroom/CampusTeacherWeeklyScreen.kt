package com.poxiao.app.zhijing.ui.classroom

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.poxiao.app.classroom.WeeklyReport
import com.poxiao.app.classroom.WeeklyStudentRow
import com.poxiao.app.insights.study.StudyBarChart
import com.poxiao.app.insights.study.StudyCard
import com.poxiao.app.insights.study.StudyColors
import com.poxiao.app.insights.study.StudyEmptyCard
import com.poxiao.app.insights.study.StudyHero
import com.poxiao.app.insights.study.StudySectionHeader
import com.poxiao.app.insights.study.studyText
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

@Composable
internal fun CampusTeacherWeeklyScreen(
    data: TeacherClassData,
    onBack: () -> Unit,
    loadReport: suspend (String) -> WeeklyReport,
    modifier: Modifier = Modifier,
) {
    val baseMonday = remember { LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    var weekOffset by remember { mutableIntStateOf(0) }
    var report by remember { mutableStateOf<WeeklyReport?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val weekStart = remember(weekOffset) { baseMonday.plusWeeks(weekOffset.toLong()).toString() }

    LaunchedEffect(weekOffset) {
        loading = true
        error = null
        runCatching { loadReport(weekStart) }
            .onSuccess { report = it }
            .onFailure { error = it.message ?: "周报加载失败" }
        loading = false
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "班级周报",
                subtitle = data.className,
                onBack = onBack,
                height = 190.dp,
            ) {
                Spacer(Modifier.weight(1f))
                Text(
                    "只看班级趋势与周度变化，个人明细按隐私规则展示。",
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    style = studyText(9, FontWeight.Medium, StudyColors.Deep),
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("‹ 上一周", modifier = Modifier.clickable { weekOffset -= 1 }.padding(8.dp), style = studyText(9, FontWeight.Bold, StudyColors.Deep))
                Text(
                    report?.let { "${formatDay(it.weekStart)} - ${formatDay(it.weekEnd)}" } ?: formatDay(weekStart),
                    style = studyText(11, FontWeight.Bold, StudyColors.Ink),
                )
                Text("下一周 ›", modifier = Modifier.clickable { weekOffset += 1 }.padding(8.dp), style = studyText(9, FontWeight.Bold, StudyColors.Deep))
            }
        }
        if (loading) {
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = StudyColors.Blue)
                    Spacer(Modifier.height(8.dp))
                    Text("正在加载周报", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                }
            }
        } else if (error != null) {
            item { StudyEmptyCard(error ?: "周报加载失败", modifier = Modifier.padding(horizontal = 16.dp)) }
        } else {
            val current = report
            if (current == null) {
                item { StudyEmptyCard("这一周还没有学习记录。", modifier = Modifier.padding(horizontal = 16.dp)) }
            } else {
                item {
                    StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        StudySectionHeader(title = "本周概览", action = "活跃 ${current.activeStudents}/${current.totalStudents} 人")
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WeekMetric("总时长", "${current.totalMinutes}", "分钟", Modifier.weight(1f))
                            WeekMetric("人均", "${current.avgMinutesPerActiveStudent.roundToInt()}", "分钟", Modifier.weight(1f))
                            WeekMetric("复习正确率", percent(current.reviewAccuracy), "", Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WeekMetric("复习卡片", "${current.cardsReviewed}", "张", Modifier.weight(1f))
                            WeekMetric("正确数", "${current.correctCount}", "次", Modifier.weight(1f))
                            WeekMetric("活跃率", "${(current.activeRate * 100).roundToInt()}%", "", Modifier.weight(1f))
                        }
                    }
                }
                item {
                    StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        StudySectionHeader(title = "每日学习时长")
                        Spacer(Modifier.height(8.dp))
                        if (current.daily.isEmpty()) {
                            Text("这一周还没有每日记录。", style = studyText(10, FontWeight.Normal, StudyColors.Soft))
                        } else {
                            StudyBarChart(
                                values = current.daily.map { it.minutes.toFloat() },
                                labels = current.daily.map { formatDay(it.date) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                item {
                    StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        StudySectionHeader(title = "个人明细", action = if (current.suppressed) "已隐藏" else "前 10 名")
                        Spacer(Modifier.height(6.dp))
                        if (current.suppressed) {
                            StudyEmptyCard(
                                current.reason ?: "班级人数少于 5 人，个人明细按隐私规则隐藏。",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            current.students.take(10).forEach { student ->
                                StudentWeekRow(student)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "仅展示昵称与聚合后的学习数据，不包含邮箱；小班会按 k>=5 抑制个人明细。",
                                style = studyText(8, FontWeight.Normal, StudyColors.Soft),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekMetric(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = studyText(18, FontWeight.ExtraBold, StudyColors.Ink))
            if (unit.isNotBlank()) {
                Spacer(Modifier.width(2.dp))
                Text(unit, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
            }
        }
        Text(label, style = studyText(8, FontWeight.Normal, StudyColors.Soft), textAlign = TextAlign.Center)
    }
}

@Composable
private fun StudentWeekRow(student: WeeklyStudentRow) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(student.displayName, modifier = Modifier.weight(1f), style = studyText(10, FontWeight.Bold, StudyColors.Ink))
        Text("${student.minutes} 分钟", modifier = Modifier.width(58.dp), style = studyText(9, FontWeight.Medium, StudyColors.Soft), textAlign = TextAlign.End)
        Text("${student.activeDays} 天", modifier = Modifier.width(38.dp), style = studyText(9, FontWeight.Normal, StudyColors.Soft), textAlign = TextAlign.End)
        Text(percent(student.accuracy), modifier = Modifier.width(48.dp), style = studyText(9, FontWeight.Medium, StudyColors.Soft), textAlign = TextAlign.End)
    }
}

private fun formatDay(raw: String): String = runCatching {
    LocalDate.parse(raw.take(10)).format(DateTimeFormatter.ofPattern("M/d"))
}.getOrDefault(raw)

private fun percent(value: Double): String =
    if (value <= 1.0) "${(value * 100).roundToInt()}%" else "${value.roundToInt()}%"
