package com.poxiao.app.zhijing.ui.classroom

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.poxiao.app.classroom.ClassroomApiClient
import com.poxiao.app.classroom.ClassroomSummary
import com.poxiao.app.classroom.WeeklyDailyPoint
import com.poxiao.app.classroom.WeeklyReport
import com.poxiao.app.classroom.WeeklyStudentRow
import com.poxiao.app.ui.theme.PoxiaoThemeState
import java.time.LocalDate
import kotlinx.coroutines.launch

/**
 * 教师周报（只读）。
 *
 * 优先读取真实后端；无班级或后端不可达时回退到明确标注的只读演示数据。
 * 班级人数少于 5 人时只展示聚合，不展示个人行。
 */
@Composable
internal fun TeacherReportScreen(
    client: ClassroomApiClient,
    classSummary: ClassroomSummary?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<WeeklyReport?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var usingDemo by remember { mutableStateOf(false) }

    val weekStart = remember {
        val today = LocalDate.now()
        today.minusDays((today.dayOfWeek.value - 1).toLong()).toString()
    }

    suspend fun load() {
        loading = true
        error = null
        if (classSummary == null) {
            report = ClassroomDemoData.weeklyReport
            usingDemo = true
            loading = false
            return
        }
        try {
            report = client.weeklyReport(classSummary.id, weekStart)
            usingDemo = false
        } catch (failure: Exception) {
            report = ClassroomDemoData.weeklyReport
            usingDemo = true
            error = failure.classroomMessage()
        } finally {
            loading = false
        }
    }

    LaunchedEffect(classSummary?.id, weekStart) { load() }

    ClassroomFrame(
        title = "班级周报",
        subtitle = classSummary?.name ?: "只读演示",
        onBack = onBack,
        modifier = modifier,
        actions = {
            if (usingDemo) {
                ClassroomHeaderButton(
                    text = "重试真实数据",
                    onClick = { scope.launch { load() } },
                )
            } else {
                ClassroomRefreshButton { scope.launch { load() } }
            }
        },
    ) {
        val current = report
        when {
            loading && current == null -> ClassroomLoadingState("正在汇总班级周报…")
            current == null -> Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                ClassroomErrorState(error ?: "暂无周报数据") { scope.launch { load() } }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (usingDemo) {
                    item("demo") {
                        DemoBanner(
                            reason = error ?: "尚未选择真实班级",
                            onRetry = { scope.launch { load() } },
                        )
                    }
                }
                item("period") {
                    Text(
                        text = "${current.className} · ${current.weekStart} 至 ${current.weekEnd}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText,
                    )
                }
                item("summary") { SummaryCard(current) }
                if (current.totalMinutes == 0 && current.activeStudents == 0) {
                    item("empty") {
                        ClassroomEmptyState(
                            title = "本周暂无学习数据",
                            detail = "学生上报学习汇总后，这里会出现班级整体趋势。",
                        )
                    }
                } else {
                    item("daily") { DailyTrendCard(current.daily, current.totalMinutes) }
                    if (current.suppressed) {
                        item("suppressed") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = palette.warning.copy(alpha = 0.10f)
                                ),
                                border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.35f)),
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text(
                                        "个人明细已按隐私规则隐藏",
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.ink,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        current.reason
                                            ?: "班级人数少于 5 人，仅展示聚合数据。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.softText,
                                    )
                                }
                            }
                        }
                    } else {
                        item("student-header") {
                            Text(
                                "个人明细（仅班级人数 ≥ 5 时展示，按显示名排序）",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.softText,
                            )
                        }
                        items(current.students.sortedBy { it.displayName }) { student ->
                            StudentRowCard(student)
                        }
                    }
                }
                item("privacy") {
                    Text(
                        text = "周报只包含每日学习汇总计数；不包含邮箱、笔记、问答正文或排名。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText,
                    )
                }
            }
        }
    }
}

@Composable
private fun DemoBanner(reason: String, onRetry: () -> Unit) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ClassroomGold.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, ClassroomGold.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "当前展示只读演示数据",
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Text(reason, style = MaterialTheme.typography.bodySmall, color = palette.softText)
            ClassroomSecondaryButton(text = "重试连接后端", onClick = onRetry)
        }
    }
}

@Composable
private fun SummaryCard(report: WeeklyReport) {
    val palette = PoxiaoThemeState.palette
    ClassroomSectionCard(
        title = "本周概览",
        subtitle = "仅基于班级聚合值",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricTile("班级人数", "${report.totalStudents}", Modifier.weight(1f))
            MetricTile("活跃人数", "${report.activeStudents}", Modifier.weight(1f))
            MetricTile("活跃率", "${(report.activeRate * 100).toInt()}%", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricTile("总时长", "${report.totalMinutes} 分钟", Modifier.weight(1f))
            MetricTile(
                "人均时长",
                "${report.avgMinutesPerActiveStudent} 分钟",
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricTile("复习卡片", "${report.cardsReviewed}", Modifier.weight(1f))
            MetricTile("复习正确率", "${(report.reviewAccuracy * 100).toInt()}%",
                Modifier.weight(1f))
        }
        HorizontalDivider(color = palette.cardBorder)
        Text(
            text = "聚合口径：活跃人数按有上报记录的学生去重；正确率 = 正确数 / 复习卡片数。",
            style = MaterialTheme.typography.labelSmall,
            color = palette.softText,
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = PoxiaoThemeState.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardGlow)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.softText)
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.ink,
        )
    }
}

@Composable
private fun DailyTrendCard(daily: List<WeeklyDailyPoint>, totalMinutes: Int) {
    val palette = PoxiaoThemeState.palette
    val maxMinutes = daily.maxOfOrNull { it.minutes }?.coerceAtLeast(1) ?: 1
    ClassroomSectionCard(
        title = "每日趋势",
        subtitle = "班级总时长（分钟）",
    ) {
        if (daily.isEmpty()) {
            Text(
                "暂无按日数据",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
        } else {
            daily.forEach { point ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = point.date.takeLast(5),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.softText,
                        modifier = Modifier.width(44.dp),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.primary.copy(alpha = 0.12f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(point.minutes.toFloat() / maxMinutes)
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (point.minutes == 0) palette.cardBorder else palette.primary
                                ),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${point.minutes}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.ink,
                        modifier = Modifier.width(32.dp),
                    )
                }
            }
            Text(
                text = "本周累计 $totalMinutes 分钟",
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
            )
        }
    }
}

@Composable
private fun StudentRowCard(student: WeeklyStudentRow) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        border = BorderStroke(1.dp, palette.cardBorder),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    student.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = palette.ink,
                )
                Text(
                    "活跃 ${student.activeDays} 天 · 卡片 ${student.cardsReviewed} 张",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${student.minutes} 分钟",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                )
                Text(
                    "正确率 ${(student.accuracy * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                )
            }
        }
    }
}
