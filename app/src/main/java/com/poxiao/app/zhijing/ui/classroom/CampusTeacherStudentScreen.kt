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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poxiao.app.insights.study.StudyActionButton
import com.poxiao.app.insights.study.StudyCard
import com.poxiao.app.insights.study.StudyColors
import com.poxiao.app.insights.study.StudyHero
import com.poxiao.app.insights.study.StudyLineChart
import com.poxiao.app.insights.study.StudyMetric
import com.poxiao.app.insights.study.StudyRing
import com.poxiao.app.insights.study.StudySectionHeader
import com.poxiao.app.insights.study.studyText

@Composable
internal fun CampusTeacherStudentScreen(
    student: TeacherStudent,
    data: TeacherClassData,
    onBack: () -> Unit,
    onOpenWrongReview: () -> Unit,
) {
    val context = LocalContext.current
    var trendRange by remember { mutableStateOf("近7天") }
    val trend = when (trendRange) {
        "近30天" -> student.trend30
        "近90天" -> student.trend90
        else -> student.trend
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "学生详情",
                subtitle = "看见他的努力，也看见他的困难",
                onBack = onBack,
                height = 220.dp,
            ) {
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.9f)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ClassAvatar(student.name, 62.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(student.name, style = studyText(20, FontWeight.ExtraBold, StudyColors.Ink))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(data.className, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                        }
                        Text("学号：${student.studentId}", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    }
                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(16.dp))
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp), padding = PaddingValues(horizontal = 6.dp, vertical = 14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StudyMetric(Icons.Rounded.Timer, StudyColors.Blue, "${student.weekHours}", "小时", "本周学习", Modifier.weight(1f))
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        StudyRing(percent = student.mastery, color = StudyColors.Blue, modifier = Modifier.size(58.dp))
                        Text("掌握度", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    }
                    StudyMetric(Icons.Rounded.Description, StudyColors.Orange, "${student.wrongCount}", "个", "错题数", Modifier.weight(1f))
                    StudyMetric(Icons.Rounded.CheckCircle, StudyColors.Green, "${student.completion}", "%", "任务完成率", Modifier.weight(1f))
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StudyCard(modifier = Modifier.weight(1.15f), padding = PaddingValues(14.dp)) {
                    StudySectionHeader(title = "最近动态", action = "全部")
                    Spacer(Modifier.height(5.dp))
                    student.activities.forEach { (text, time, kind) ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                            Box(modifier = Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (kind == "note") StudyColors.GreenSoft else StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                                Icon(if (kind == "note") Icons.Rounded.Description else Icons.Rounded.PlayArrow, contentDescription = null, tint = if (kind == "note") StudyColors.Green else StudyColors.Blue, modifier = Modifier.size(13.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text, style = studyText(8, FontWeight.Normal, StudyColors.Ink), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(time, style = studyText(7, FontWeight.Normal, StudyColors.Soft))
                            }
                        }
                    }
                }
                StudyCard(modifier = Modifier.weight(1f), padding = PaddingValues(14.dp)) {
                    StudySectionHeader(title = "薄弱考点", action = "全部")
                    Spacer(Modifier.height(5.dp))
                    student.weakPoints.take(5).forEachIndexed { index, (name, mastery) ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(17.dp).clip(RoundedCornerShape(5.dp)).background(StudyColors.RedSoft), contentAlignment = Alignment.Center) {
                                Text("${index + 1}", style = studyText(8, FontWeight.Bold, StudyColors.Red))
                            }
                            Spacer(Modifier.width(5.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, style = studyText(8, FontWeight.Bold, StudyColors.Ink), maxLines = 1)
                                Text("掌握度 $mastery%", style = studyText(7, FontWeight.Normal, StudyColors.Soft))
                            }
                            Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(11.dp))
                        }
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "学习趋势")
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("近7天", "近30天", "近90天").forEach { label ->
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
                StudyLineChart(
                    points = trend,
                    labels = if (trendRange == "近7天") listOf("10/14", "10/15", "10/16", "10/17", "10/18", "10/19", "10/20") else listOf("90天前", "60天前", "30天前", "今天"),
                    modifier = Modifier.height(150.dp),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text("10/20 学习 ${student.weekHours} 小时", modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(StudyColors.Blue).padding(horizontal = 8.dp, vertical = 4.dp), style = studyText(7, FontWeight.Bold, Color.White))
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudyActionButton(
                    text = "发送提醒",
                    onClick = { Toast.makeText(context, "已向 ${student.name} 发送学习提醒", Toast.LENGTH_SHORT).show() },
                    primary = false,
                    icon = Icons.Rounded.Notifications,
                    modifier = Modifier.weight(1f),
                )
                StudyActionButton(
                    text = "查看错题",
                    onClick = onOpenWrongReview,
                    icon = Icons.Rounded.Description,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "更多功能")
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StudentMoreItem(Icons.Rounded.BarChart, "成绩分析", StudyColors.Green) { Toast.makeText(context, "成绩分析待接入", Toast.LENGTH_SHORT).show() }
                    StudentMoreItem(Icons.Rounded.Description, "学习报告", StudyColors.Orange) { Toast.makeText(context, "学习报告待接入", Toast.LENGTH_SHORT).show() }
                    StudentMoreItem(Icons.Rounded.Chat, "师生沟通", StudyColors.Purple) { Toast.makeText(context, "师生沟通待接入", Toast.LENGTH_SHORT).show() }
                    StudentMoreItem(Icons.Rounded.Settings, "学习设置", StudyColors.Blue) { Toast.makeText(context, "学习设置待接入", Toast.LENGTH_SHORT).show() }
                }
            }
        }
    }
}

@Composable
private fun StudentMoreItem(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(label, style = studyText(8, FontWeight.Medium, StudyColors.Ink))
    }
}
