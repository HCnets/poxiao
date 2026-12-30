package com.poxiao.app.zhijing.ui.classroom

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.classroom.QaAnswer
import com.poxiao.app.classroom.QaFeed
import com.poxiao.app.classroom.QaQuestion
import com.poxiao.app.insights.study.StudyActionButton
import com.poxiao.app.insights.study.StudyCard
import com.poxiao.app.insights.study.StudyColors
import com.poxiao.app.insights.study.StudyHero
import com.poxiao.app.insights.study.StudyMascot
import com.poxiao.app.insights.study.StudyRing
import com.poxiao.app.insights.study.StudySectionHeader
import com.poxiao.app.insights.study.studyText
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

private sealed interface ClassRoute {
    data object Home : ClassRoute
    data object Rank : ClassRoute
    data object Feed : ClassRoute
    data object Task : ClassRoute
    data object Qa : ClassRoute
}

@Composable
internal fun CampusClassroomHost(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenQuestionBank: () -> Unit = {},
    onTaskJoinChanged: (ClassTask, Boolean) -> Unit = { _, _ -> },
    onSwitchAccount: (() -> Unit)? = null,
    onJoinClass: (() -> Unit)? = null,
    onLoadQa: suspend () -> QaFeed,
    onAskQuestion: suspend (String) -> QaQuestion,
    onAnswerQuestion: suspend (Long, String) -> QaAnswer,
    data: ClassCommunityData = ClassCommunityData.demo(),
) {
    var route by remember { mutableStateOf<ClassRoute>(ClassRoute.Home) }
    Box(modifier = modifier.fillMaxSize()) {
        when (route) {
            ClassRoute.Home -> CampusClassHomeScreen(
                data = data,
                onBack = onBack,
                onOpenRank = { route = ClassRoute.Rank },
                onOpenFeed = { route = ClassRoute.Feed },
                onOpenTask = { route = ClassRoute.Task },
                onOpenQa = { route = ClassRoute.Qa },
                onSwitchAccount = onSwitchAccount,
                onJoinClass = onJoinClass,
            )
            ClassRoute.Rank -> CampusClassRankScreen(
                data = data,
                onBack = { route = ClassRoute.Home },
            )
            ClassRoute.Feed -> CampusClassFeedScreen(
                data = data,
                onBack = { route = ClassRoute.Home },
            )
            ClassRoute.Task -> CampusClassTaskScreen(
                data = data,
                onBack = { route = ClassRoute.Home },
                onOpenQuestionBank = onOpenQuestionBank,
                onTaskJoinChanged = onTaskJoinChanged,
            )
            ClassRoute.Qa -> CampusClassQaScreen(
                data = data,
                onBack = { route = ClassRoute.Home },
                loadFeed = onLoadQa,
                askQuestion = onAskQuestion,
                answerQuestion = onAnswerQuestion,
            )
        }
    }
}

@Composable
private fun CampusClassHomeScreen(
    data: ClassCommunityData,
    onBack: () -> Unit,
    onOpenRank: () -> Unit,
    onOpenFeed: () -> Unit,
    onOpenTask: () -> Unit,
    onOpenQa: () -> Unit,
    onSwitchAccount: (() -> Unit)? = null,
    onJoinClass: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "班级共学",
                subtitle = "一个人走得快，一群人走得远",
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
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.9f)).clickable {
                        Toast.makeText(context, "当前只有 1 个班级", Toast.LENGTH_SHORT).show()
                    }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(StudyColors.Blue), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(data.name, style = studyText(15, FontWeight.ExtraBold, StudyColors.Ink))
                        Text("成员 ${data.memberCount} 人", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                    }
                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.82f)).padding(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Rounded.Campaign, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("班级公告", style = studyText(10, FontWeight.Bold, StudyColors.Ink), modifier = Modifier.weight(1f))
                            Text("查看全部 ›", style = studyText(7, FontWeight.Normal, StudyColors.Soft))
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(data.announcement, style = studyText(8, FontWeight.Normal, StudyColors.Soft), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(data.announcementDate, modifier = Modifier.fillMaxWidth(), style = studyText(7, FontWeight.Normal, StudyColors.Soft), textAlign = TextAlign.End)
                    }
                }
            }
        }
        item {
            val weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val weekEnd = weekStart.plusDays(6)
            val weekRange = "${weekStart.format(DateTimeFormatter.ofPattern("M月d日"))} - ${weekEnd.format(DateTimeFormatter.ofPattern("M月d日"))}"
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "本周共学目标", action = weekRange)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StudyRing(percent = data.goalPercent, color = StudyColors.Blue, modifier = Modifier.size(84.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("已参与 ${data.goalDone} / ${data.goalTotal} 人", style = studyText(12, FontWeight.Bold, StudyColors.Ink))
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Color(0xFFE9F0FC))) {
                            Box(Modifier.fillMaxWidth(data.goalPercent / 100f).height(7.dp).clip(CircleShape).background(StudyColors.Blue))
                        }
                        Spacer(Modifier.height(5.dp))
                        Text("再接再厉，一起完成本周目标！", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StudyCard(modifier = Modifier.weight(1f), padding = PaddingValues(14.dp)) {
                    StudySectionHeader(title = "我的班级排名", action = "详情", onAction = onOpenRank)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Color(0xFFF2B544), modifier = Modifier.size(46.dp))
                            Text("${data.myRank}", style = studyText(15, FontWeight.ExtraBold, Color.White))
                        }
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("第 ${data.myRank} 名", style = studyText(16, FontWeight.ExtraBold, StudyColors.Ink))
                            Text(
                                "超过了 ${if (data.memberCount > 0) ((data.memberCount - data.myRank).coerceAtLeast(0) * 100f / data.memberCount).roundToInt() else 0}% 的同学",
                                style = studyText(8, FontWeight.Normal, StudyColors.Soft),
                            )
                            if (data.weeklyUp > 0) {
                                Text("▲ 较上周上升 ${data.weeklyUp} 名", style = studyText(8, FontWeight.Bold, StudyColors.Green))
                            } else {
                                Text("本周排名稳定", style = studyText(8, FontWeight.Medium, StudyColors.Soft))
                            }
                        }
                    }
                }
                StudyCard(modifier = Modifier.weight(1f), padding = PaddingValues(14.dp)) {
                    StudySectionHeader(title = "班级排行", action = "查看", onAction = onOpenRank)
                    Spacer(Modifier.height(4.dp))
                    data.members.take(5).forEachIndexed { index, member ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(16.dp).clip(CircleShape).background(if (index == 2) StudyColors.BlueSoft else Color(0xFFF0F4FA)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("${index + 1}", style = studyText(8, FontWeight.Bold, if (index == 2) StudyColors.Deep else StudyColors.Soft))
                            }
                            Spacer(Modifier.width(5.dp))
                            ClassAvatar(member.name, 20.dp, member.isMe)
                            Spacer(Modifier.width(5.dp))
                            Text(member.name, modifier = Modifier.weight(1f), style = studyText(8, FontWeight.Bold, if (member.isMe) StudyColors.Deep else StudyColors.Ink), maxLines = 1)
                            Text("${member.minutes} 分钟", style = studyText(7, FontWeight.Normal, StudyColors.Soft))
                        }
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "同学动态", action = "查看更多", onAction = onOpenFeed)
                Spacer(Modifier.height(6.dp))
                data.feed.take(3).forEachIndexed { index, event ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        ClassAvatar(event.name, 30.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(event.name, style = studyText(9, FontWeight.Bold, StudyColors.Ink))
                        Spacer(Modifier.width(4.dp))
                        Text(event.action, modifier = Modifier.weight(1f), style = studyText(9, FontWeight.Normal, StudyColors.Soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(event.time, style = studyText(7, FontWeight.Normal, StudyColors.Soft))
                    }
                    if (index != 2) Box(Modifier.fillMaxWidth().height(1.dp).background(StudyColors.Line.copy(alpha = 0.6f)))
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "共学任务", action = "查看全部", onAction = onOpenTask)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7FAFF)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(data.task.title, style = studyText(10, FontWeight.Bold, StudyColors.Ink))
                        Text(data.task.dateRange, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    }
                    Surface(onClick = onOpenTask, shape = RoundedCornerShape(50), color = StudyColors.BlueSoft) {
                        Text("去完成", modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = studyText(8, FontWeight.Bold, StudyColors.Deep))
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "匿名问答", action = "进入", onAction = onOpenQa)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7FAFF)).clickable(onClick = onOpenQa).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.ChatBubble, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("把卡住的地方匿名问出来", style = studyText(10, FontWeight.Bold, StudyColors.Ink))
                        Text("只显示匿名代号，教师端不展示正文", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    }
                    Text("去提问", modifier = Modifier.clip(RoundedCornerShape(50)).background(StudyColors.BlueSoft).padding(horizontal = 10.dp, vertical = 4.dp), style = studyText(8, FontWeight.Bold, StudyColors.Deep))
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ClassActionCard(Icons.Rounded.SwapHoriz, "切换班级", "当前 1 个班级", StudyColors.Blue, Modifier.weight(1f)) {
                    Toast.makeText(context, "当前只有 1 个班级", Toast.LENGTH_SHORT).show()
                }
                ClassActionCard(Icons.Rounded.AddCircle, "加入班级", "输入班级码加入", StudyColors.Green, Modifier.weight(1f)) {
                    onJoinClass?.invoke() ?: Toast.makeText(context, "加入班级需要班级码", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

@Composable
private fun CampusClassRankScreen(
    data: ClassCommunityData,
    onBack: () -> Unit,
) {
    var allTime by remember { mutableStateOf(false) }
    val members = if (allTime) data.allMembers else data.members
    val me = members.firstOrNull { it.isMe }
    val myRank = if (allTime) data.allMyRank else data.myRank
    val myMinutes = if (allTime) data.allMyMinutes else (me?.minutes ?: data.myMinutes)
    val myCompletion = if (allTime) data.allMyCompletion else (me?.completionPercent ?: data.myCompletion)
    val podium = members.take(3)
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "班级排行",
                subtitle = "和同学一起，把坚持变成习惯",
                onBack = onBack,
                height = 200.dp,
            ) {
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.84f)).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(false to "本周榜", true to "总榜").forEach { (value, label) ->
                        Surface(
                            onClick = { allTime = value },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (allTime == value) StudyColors.Blue else Color.Transparent,
                        ) {
                            Row(modifier = Modifier.padding(vertical = 9.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (value) Icons.Rounded.EmojiEvents else Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = if (allTime == value) Color.White else StudyColors.Soft,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(label, style = studyText(10, if (allTime == value) FontWeight.Bold else FontWeight.Medium, if (allTime == value) Color.White else StudyColors.Soft))
                            }
                        }
                    }
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp), padding = PaddingValues(horizontal = 8.dp, vertical = 18.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    PodiumColumn(podium.getOrNull(1), 2, StudyColors.BlueSoft, Color(0xFF8FB8F5), Modifier.weight(1f))
                    PodiumColumn(podium.getOrNull(0), 1, Color(0xFFFFF3D8), Color(0xFFF2B544), Modifier.weight(1.1f))
                    PodiumColumn(podium.getOrNull(2), 3, StudyColors.OrangeSoft, StudyColors.Orange, Modifier.weight(1f))
                }
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "完整榜单", action = "共 ${data.memberCount} 人 | 更新时间：10月19日 20:30")
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("排名", modifier = Modifier.width(34.dp), style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    Text("同学", modifier = Modifier.weight(1f), style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    Text("学习时长", modifier = Modifier.width(70.dp), style = studyText(8, FontWeight.Normal, StudyColors.Soft), textAlign = TextAlign.End)
                    Text("任务完成率", modifier = Modifier.width(70.dp), style = studyText(8, FontWeight.Normal, StudyColors.Soft), textAlign = TextAlign.End)
                }
                Spacer(Modifier.height(4.dp))
                members.take(10).forEachIndexed { index, member ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (member.isMe) StudyColors.BlueSoft else Color.Transparent).padding(horizontal = 6.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.width(26.dp).height(20.dp).clip(RoundedCornerShape(6.dp)).background(
                                when (index) {
                                    0 -> Color(0xFFFFE9B8)
                                    1 -> Color(0xFFE8EEF7)
                                    2 -> Color(0xFFFFE3D2)
                                    else -> Color.Transparent
                                },
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${index + 1}", style = studyText(9, FontWeight.Bold, if (index < 3) StudyColors.Ink else StudyColors.Soft))
                        }
                        Spacer(Modifier.width(8.dp))
                        ClassAvatar(member.name, 26.dp, member.isMe)
                        Spacer(Modifier.width(7.dp))
                        Text(member.name, modifier = Modifier.weight(1f), style = studyText(10, FontWeight.Bold, StudyColors.Ink))
                        Text("${member.minutes} 分钟", modifier = Modifier.width(70.dp), style = studyText(9, FontWeight.Medium, StudyColors.Soft), textAlign = TextAlign.End)
                        Text("${member.completionPercent}%", modifier = Modifier.width(70.dp), style = studyText(9, FontWeight.Medium, StudyColors.Soft), textAlign = TextAlign.End)
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("我的排名", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("第 $myRank 名", style = studyText(22, FontWeight.ExtraBold, StudyColors.Ink))
                        Text(" / ${data.memberCount} 人", style = studyText(9, FontWeight.Medium, StudyColors.Soft))
                    }
                }
                Spacer(Modifier.width(16.dp))
                Box(Modifier.width(1.dp).height(40.dp).background(StudyColors.Line))
                Spacer(Modifier.width(16.dp))
                ClassAvatar("我", 36.dp, true)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("我", style = studyText(11, FontWeight.Bold, StudyColors.Ink))
                    Text("$myMinutes 分钟 | 任务完成率 $myCompletion%", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                }
            }
        }
        item {
            Text(
                "ⓘ 为保护同学隐私，榜单仅显示昵称。",
                modifier = Modifier.fillMaxWidth(),
                style = studyText(8, FontWeight.Normal, StudyColors.Soft),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PodiumColumn(
    member: ClassMember?,
    rank: Int,
    background: Color,
    medalColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 3.dp).clip(RoundedCornerShape(16.dp)).background(background).padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.TopCenter) {
            ClassAvatar(member?.name ?: "同学", if (rank == 1) 66.dp else 54.dp, member?.isMe == true)
            Box(
                modifier = Modifier.offset(y = (-8).dp).size(22.dp).clip(CircleShape).background(medalColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(member?.name ?: "—", style = studyText(11, FontWeight.Bold, StudyColors.Ink), maxLines = 1)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${member?.minutes ?: 0}", style = studyText(17, FontWeight.ExtraBold, if (rank == 1) StudyColors.Deep else StudyColors.Blue))
            Text(" 分钟", style = studyText(8, FontWeight.Medium, StudyColors.Soft))
        }
        Text("任务完成率 ${member?.completionPercent ?: 0}%", style = studyText(7, FontWeight.Normal, StudyColors.Soft))
    }
}

@Composable
private fun CampusClassFeedScreen(
    data: ClassCommunityData,
    onBack: () -> Unit,
) {
    var filter by remember { mutableStateOf<ClassFeedType?>(null) }
    val events = data.feed.filter { filter == null || it.type == filter }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            StudyHero(
                title = "同学动态",
                subtitle = "看看大家今天在做什么",
                onBack = onBack,
                height = 190.dp,
            ) {
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.86f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(StudyColors.Blue), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(data.name, modifier = Modifier.weight(1f), style = studyText(11, FontWeight.Bold, StudyColors.Ink))
                    Text("▾", style = studyText(11, FontWeight.Bold, StudyColors.Soft))
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClassFilterChip("全部", filter == null) { filter = null }
                ClassFeedType.entries.forEach { type ->
                    ClassFilterChip(type.label, filter == type) { filter = type }
                }
            }
        }
        if (events.isEmpty()) {
            item { com.poxiao.app.insights.study.StudyEmptyCard("这个筛选下还没有动态。", modifier = Modifier.padding(horizontal = 16.dp)) }
        } else {
            events.forEach { event ->
                item(key = "${event.name}-${event.time}-${event.target}") {
                    StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ClassAvatar(event.name, 32.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(event.name, style = studyText(10, FontWeight.Bold, StudyColors.Ink))
                                    Spacer(Modifier.width(4.dp))
                                    Text(event.action, style = studyText(9, FontWeight.Normal, StudyColors.Soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(event.time, style = studyText(7, FontWeight.Normal, StudyColors.Soft))
                            }
                            Text("⋮", style = studyText(12, FontWeight.Bold, StudyColors.Soft))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7FAFF)).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                                Icon(if (event.type == ClassFeedType.Note) Icons.Rounded.MenuBook else Icons.Rounded.Description, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(event.target, style = studyText(10, FontWeight.Bold, StudyColors.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(event.course, style = studyText(8, FontWeight.Normal, StudyColors.Soft), maxLines = 1)
                            }
                            Text("查看", modifier = Modifier.clip(RoundedCornerShape(50)).background(StudyColors.BlueSoft).padding(horizontal = 10.dp, vertical = 4.dp), style = studyText(8, FontWeight.Bold, StudyColors.Deep))
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ThumbUp, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("${event.likes}", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                            Spacer(Modifier.width(12.dp))
                            Icon(Icons.Rounded.ChatBubble, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("${event.comments}", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassFilterChip(text: String, active: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = if (active) StudyColors.Blue else Color.White) {
        Text(text, modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp), style = studyText(9, if (active) FontWeight.Bold else FontWeight.Medium, if (active) Color.White else StudyColors.Soft))
    }
}

@Composable
private fun ClassActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).clickable(onClick = onClick).padding(12.dp),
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

@Composable
internal fun ClassAvatar(name: String, size: Dp, isMe: Boolean = false) {
    val palette = listOf(
        listOf(Color(0xFFB8D4FF), Color(0xFF6FA8F5)),
        listOf(Color(0xFFFFD6B8), Color(0xFFF3A66D)),
        listOf(Color(0xFFC9E8D8), Color(0xFF63B98A)),
        listOf(Color(0xFFE3D6FF), Color(0xFF9C82E0)),
        listOf(Color(0xFFFFD6E2), Color(0xFFE88BA8)),
    )
    val colors = if (isMe) listOf(Color(0xFF8FBEFF), StudyColors.Blue) else palette[(name.hashCode() and Int.MAX_VALUE) % palette.size]
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.takeLast(1),
            style = studyText((size.value * 0.4f).toInt().coerceAtLeast(9), FontWeight.ExtraBold, Color.White),
        )
    }
}
