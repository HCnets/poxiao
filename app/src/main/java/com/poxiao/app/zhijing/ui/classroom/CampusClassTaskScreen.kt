package com.poxiao.app.zhijing.ui.classroom

import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poxiao.app.insights.study.StudyActionButton
import com.poxiao.app.insights.study.StudyCard
import com.poxiao.app.insights.study.StudyColors
import com.poxiao.app.insights.study.StudyHero
import com.poxiao.app.insights.study.StudyRing
import com.poxiao.app.insights.study.StudySectionHeader
import com.poxiao.app.insights.study.studyText
import kotlin.math.roundToInt

@Composable
internal fun CampusClassTaskScreen(
    data: ClassCommunityData,
    onBack: () -> Unit,
    onOpenQuestionBank: () -> Unit,
    onTaskJoinChanged: (ClassTask, Boolean) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val task = data.task
    var joined by remember(task.joined) { mutableStateOf(task.joined) }
    val myPercent = if (task.myTotal == 0) 0 else (task.myDone * 100.0 / task.myTotal).roundToInt()
    val overallPercent = if (task.overallTotal == 0) 0 else (task.overallDone * 100.0 / task.overallTotal).roundToInt()
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "共学任务",
                subtitle = "一起完成，才算真的完成",
                onBack = onBack,
                height = 250.dp,
            ) {
                Spacer(Modifier.weight(1f))
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.9f)).padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(StudyColors.Blue), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Description, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(task.title, style = studyText(16, FontWeight.ExtraBold, StudyColors.Ink))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(task.dateRange, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                            }
                        }
                        Text(task.status, modifier = Modifier.clip(RoundedCornerShape(50)).background(StudyColors.BlueSoft).padding(horizontal = 8.dp, vertical = 4.dp), style = studyText(8, FontWeight.Bold, StudyColors.Deep))
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(task.description, style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                    Spacer(Modifier.height(9.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("发起人", style = studyText(7, FontWeight.Normal, StudyColors.Soft))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ClassAvatar(task.initiator, 20.dp)
                                Spacer(Modifier.width(4.dp))
                                Text(task.initiator, style = studyText(9, FontWeight.Bold, StudyColors.Ink))
                            }
                        }
                        Box(Modifier.width(1.dp).height(28.dp).background(StudyColors.Line))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1.4f)) {
                            Text("所属班级", style = studyText(7, FontWeight.Normal, StudyColors.Soft))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Groups, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(data.name, style = studyText(9, FontWeight.Bold, StudyColors.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(" ›", style = studyText(9, FontWeight.Bold, StudyColors.Soft))
                            }
                        }
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "参与情况", action = "已参与 ${task.joinedCount} / ${task.totalCount} 人")
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    data.members.take(8).forEach { member ->
                        Box(modifier = Modifier.padding(end = 5.dp)) {
                            ClassAvatar(member.name, 30.dp, member.isMe)
                        }
                    }
                    Box(modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(0xFFF0F4FA)), contentAlignment = Alignment.Center) {
                        Text("+${(task.totalCount - task.joinedCount).coerceAtLeast(0)}", style = studyText(8, FontWeight.Bold, StudyColors.Soft))
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "总体进度", action = "剩余 ${task.daysLeft} 天")
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StudyRing(percent = overallPercent, color = StudyColors.Blue, modifier = Modifier.size(88.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("已完成 ${task.overallDone} / ${task.overallTotal} 题", style = studyText(11, FontWeight.Bold, StudyColors.Ink))
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Color(0xFFE9F0FC))) {
                            Box(Modifier.fillMaxWidth((overallPercent / 100f).coerceIn(0f, 1f)).height(7.dp).clip(CircleShape).background(StudyColors.Blue))
                        }
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "我的进度", action = "已完成 ${task.myDone} / ${task.myTotal} 题")
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ClassAvatar("我", 30.dp, true)
                    Spacer(Modifier.width(8.dp))
                    Text("我", style = studyText(10, FontWeight.Bold, StudyColors.Ink))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(Color(0xFFE9F0FC))) {
                        Box(Modifier.fillMaxWidth((myPercent / 100f).coerceIn(0f, 1f)).height(8.dp).clip(CircleShape).background(StudyColors.Blue))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("$myPercent%", style = studyText(10, FontWeight.Bold, StudyColors.Deep))
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "任务规则")
                Spacer(Modifier.height(7.dp))
                task.rules.forEachIndexed { index, rule ->
                    Row(modifier = Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                        Box(modifier = Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                            Icon(
                                when (index) {
                                    0 -> Icons.Rounded.Description
                                    1 -> Icons.Rounded.Groups
                                    else -> Icons.Rounded.Star
                                },
                                contentDescription = null,
                                tint = StudyColors.Blue,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("${index + 1}. $rule", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "班级积分", action = "积分明细")
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(StudyColors.OrangeSoft), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = StudyColors.Orange, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("${task.points}", style = studyText(24, FontWeight.ExtraBold, StudyColors.Ink))
                            Text(" 分", style = studyText(9, FontWeight.Medium, StudyColors.Soft))
                        }
                        Text("完成任务的同学们将获得班级积分", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (joined) {
                    StudyActionButton(
                        text = "退出任务",
                        onClick = {
                            joined = false
                            onTaskJoinChanged(task, false)
                            Toast.makeText(context, "已退出任务", Toast.LENGTH_SHORT).show()
                        },
                        primary = false,
                        icon = Icons.Rounded.ArrowForward,
                        modifier = Modifier.weight(1f),
                    )
                    StudyActionButton(
                        text = "继续完成",
                        onClick = onOpenQuestionBank,
                        icon = Icons.Rounded.PlayArrow,
                        modifier = Modifier.weight(1.3f),
                    )
                } else {
                    StudyActionButton(
                        text = "加入共学",
                        onClick = {
                            joined = true
                            onTaskJoinChanged(task, true)
                            Toast.makeText(context, "已加入共学任务", Toast.LENGTH_SHORT).show()
                        },
                        icon = Icons.Rounded.AddCircle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
