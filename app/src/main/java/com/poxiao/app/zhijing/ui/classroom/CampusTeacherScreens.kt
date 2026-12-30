package com.poxiao.app.zhijing.ui.classroom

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.poxiao.app.classroom.WeeklyReport
import com.poxiao.app.insights.study.StudyCard
import com.poxiao.app.insights.study.StudyColors
import com.poxiao.app.insights.study.StudyHero
import com.poxiao.app.insights.study.StudyLineChart
import com.poxiao.app.insights.study.StudyMetric
import com.poxiao.app.insights.study.StudyRing
import com.poxiao.app.insights.study.StudySectionHeader
import com.poxiao.app.insights.study.studyText

private sealed interface TeacherRoute {
    data object Home : TeacherRoute
    data object Warning : TeacherRoute
    data object Publish : TeacherRoute
    data object Weekly : TeacherRoute
    data class Student(val name: String) : TeacherRoute
}

@Composable
internal fun CampusTeacherHost(
    onBack: () -> Unit,
    onOpenWrongReview: () -> Unit = {},
    onPublishTask: (TeacherTaskDraft) -> Unit = {},
    onWarningAction: (List<Long>, String) -> Unit = { _, _ -> },
    onLoadWeekly: suspend (String) -> WeeklyReport = { error("周报接口未接入") },
    onSwitchAccount: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    data: TeacherClassData = TeacherClassData.demo(),
) {
    var route by remember { mutableStateOf<TeacherRoute>(TeacherRoute.Home) }
    Box(modifier = modifier.fillMaxSize()) {
        when (val current = route) {
            TeacherRoute.Home -> CampusTeacherHomeScreen(
                data = data,
                onBack = onBack,
                onOpenWarning = { route = TeacherRoute.Warning },
                onOpenPublish = { route = TeacherRoute.Publish },
                onOpenWeekly = { route = TeacherRoute.Weekly },
                onOpenStudent = { route = TeacherRoute.Student(it) },
                onSwitchAccount = onSwitchAccount,
            )
            TeacherRoute.Weekly -> CampusTeacherWeeklyScreen(
                data = data,
                onBack = { route = TeacherRoute.Home },
                loadReport = onLoadWeekly,
            )
            TeacherRoute.Warning -> CampusTeacherWarningScreen(
                data = data,
                onBack = { route = TeacherRoute.Home },
                onOpenStudent = { route = TeacherRoute.Student(it) },
                onWarningAction = onWarningAction,
            )
            TeacherRoute.Publish -> CampusTeacherPublishScreen(
                data = data,
                onBack = { route = TeacherRoute.Home },
                onPublish = onPublishTask,
            )
            is TeacherRoute.Student -> CampusTeacherStudentScreen(
                student = data.students.firstOrNull { it.name == current.name } ?: data.students.first(),
                data = data,
                onBack = { route = TeacherRoute.Home },
                onOpenWrongReview = onOpenWrongReview,
            )
        }
    }
}

@Composable
private fun CampusTeacherHomeScreen(
    data: TeacherClassData,
    onBack: () -> Unit,
    onOpenWarning: () -> Unit,
    onOpenPublish: () -> Unit,
    onOpenWeekly: () -> Unit,
    onOpenStudent: (String) -> Unit,
    onSwitchAccount: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var trendRange by remember { mutableStateOf("近7天") }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "班级概览",
                subtitle = "看见每一个学生的进度",
                onBack = onBack,
                height = 245.dp,
                trailing = onSwitchAccount?.let { action ->
                    {
                        Text(
                            "切换",
                            modifier = Modifier.clickable { action() }.padding(8.dp),
                            style = studyText(9, FontWeight.Bold, StudyColors.Deep),
                        )
                    }
                },
            ) {
                Spacer(Modifier.weight(1f))
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.9f)).padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(42.dp).clip(CircleShape).background(StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(25.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(data.teacherName, style = studyText(16, FontWeight.ExtraBold, StudyColors.Ink))
                            Text(data.college, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(StudyColors.Line))
                    Spacer(Modifier.height(9.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.School, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(21.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(data.className, style = studyText(13, FontWeight.Bold, StudyColors.Ink))
                            Text("学生 ${data.studentCount} 人", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                        }
                        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp), padding = PaddingValues(horizontal = 6.dp, vertical = 14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StudyMetric(Icons.Rounded.Groups, StudyColors.Blue, "${data.studentCount}", "人", "学生人数", Modifier.weight(1f))
                    StudyMetric(Icons.Rounded.Person, StudyColors.Green, "${data.activeToday}", "人", "今日活跃", Modifier.weight(1f), delta = "${data.activeRate}%", deltaColor = StudyColors.Green)
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        StudyRing(percent = data.mastery, color = StudyColors.Blue, modifier = Modifier.size(56.dp), label = null)
                        Text("平均掌握度", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    }
                    StudyMetric(Icons.Rounded.Warning, StudyColors.Red, "${data.warningCount}", "人", "学情预警", Modifier.weight(1f), deltaColor = StudyColors.Red)
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "班级学习趋势")
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("近7天", "近30天", "更多").forEach { label ->
                        Surface(
                            onClick = { trendRange = label },
                            shape = RoundedCornerShape(50),
                            color = if (trendRange == label) StudyColors.BlueSoft else Color.Transparent,
                        ) {
                            Text(label, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp), style = studyText(8, FontWeight.Medium, if (trendRange == label) StudyColors.Deep else StudyColors.Soft))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Box(modifier = Modifier.weight(1f)) {
                        StudyLineChart(
                            points = if (trendRange == "近30天") data.trend30 else data.trend,
                            labels = if (trendRange == "近30天") listOf("30天前", "20天前", "10天前", "今天") else data.trendLabels,
                            modifier = Modifier.height(150.dp),
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text("今日活跃率 ${data.activeRate.toInt()}%", modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(StudyColors.Blue).padding(horizontal = 8.dp, vertical = 4.dp), style = studyText(7, FontWeight.Bold, Color.White))
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StudyCard(modifier = Modifier.weight(1.35f), padding = PaddingValues(14.dp)) {
                    StudySectionHeader(title = "最近提交", action = "全部")
                    Spacer(Modifier.height(5.dp))
                    data.recentSubmissions.forEach { (name, title, time) ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            ClassAvatar(name, 22.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(name, style = studyText(8, FontWeight.Bold, StudyColors.Ink))
                            Spacer(Modifier.width(4.dp))
                            Text("提交了 $title", modifier = Modifier.weight(1f), style = studyText(8, FontWeight.Normal, StudyColors.Soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(time, style = studyText(7, FontWeight.Normal, StudyColors.Soft))
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TeacherActionCard(Icons.Rounded.Add, "发布任务", "", StudyColors.Blue, onOpenPublish)
                    TeacherActionCard(Icons.Rounded.Warning, "学情预警", "${data.warningCount} 人需关注", StudyColors.Red, onOpenWarning)
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "班级管理")
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TeacherManageItem(Icons.Rounded.Groups, "学生管理", StudyColors.Blue) { onOpenStudent(data.students.first().name) }
                    TeacherManageItem(Icons.Rounded.BarChart, "成绩分析", StudyColors.Green) { Toast.makeText(context, "成绩分析将在后续页面接入", Toast.LENGTH_SHORT).show() }
                    TeacherManageItem(Icons.Rounded.Description, "学习报告", StudyColors.Orange, onOpenWeekly)
                    TeacherManageItem(Icons.Rounded.Settings, "班级设置", StudyColors.Purple) { Toast.makeText(context, "班级设置将在后续页面接入", Toast.LENGTH_SHORT).show() }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "班级公告", action = "全部")
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Campaign, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(data.announcement, style = studyText(10, FontWeight.Bold, StudyColors.Ink))
                        Text(data.announcementDate, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    }
                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(15.dp))
                }
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(18.dp)).background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFFEAF3FF), Color(0xFFF7FAFF))),
                ).padding(16.dp),
            ) {
                Text("“ 用数据看见成长，让每一位学生都被关注。”", style = studyText(12, FontWeight.Bold, StudyColors.Deep))
                Spacer(Modifier.height(4.dp))
                Text("南工破晓 · 与你共建更好的学习", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
            }
        }
    }
}

@Composable
private fun TeacherActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    color: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = studyText(10, FontWeight.Bold, StudyColors.Ink))
            if (subtitle.isNotBlank()) Text(subtitle, style = studyText(7, FontWeight.Normal, if (color == StudyColors.Red) StudyColors.Red else StudyColors.Soft))
        }
        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(13.dp))
    }
}

@Composable
private fun TeacherManageItem(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(label, style = studyText(8, FontWeight.Medium, StudyColors.Ink))
    }
}
