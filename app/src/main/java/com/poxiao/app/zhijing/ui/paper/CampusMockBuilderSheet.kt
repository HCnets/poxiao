package com.poxiao.app.zhijing.ui.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val MBBlue = Color(0xFF3B7DF8)
private val MBBlueDeep = Color(0xFF1F5FE0)
private val MBBlueSoft = Color(0xFFEAF2FF)
private val MBInk = Color(0xFF17233A)
private val MBSoft = Color(0xFF6B7890)
private val MBLine = Color(0xFFE6EDF7)
private val MBRed = Color(0xFFE05A5A)
private val MBRedSoft = Color(0xFFFDE8E8)

/**
 * 真题库首页的组卷设置。
 *
 * 不在这里直接跳转：组卷成功由首页消费 `PaperUiState.mockPaper` 后导航，
 * 这样导入/组卷失败都能留在弹层里解释原因。
 */
@Composable
fun CampusMockBuilderSheet(
    visible: Boolean,
    papers: List<PaperListEntry>,
    building: Boolean,
    error: String?,
    defaultQuestionCount: Int = 20,
    defaultDurationMinutes: Int = 90,
    onDismiss: () -> Unit,
    onBuild: (courseName: String?, questionCount: Int, durationMinutes: Int) -> Unit,
) {
    if (!visible) return

    val courses = remember(papers) {
        papers.map { it.paper.courseName }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val availableCount = remember(papers) { papers.sumOf { it.questionCount } }
    var courseName by remember { mutableStateOf<String?>(null) }
    var questionCount by remember(defaultQuestionCount) { mutableIntStateOf(defaultQuestionCount) }
    var durationMinutes by remember(defaultDurationMinutes) { mutableIntStateOf(defaultDurationMinutes) }

    Dialog(
        onDismissRequest = { if (!building) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = Color.White,
                shadowElevation = 20.dp,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(MBBlueSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MBBlue,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "组一套模拟卷",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MBInk,
                            )
                            Text(
                                "按课程与题量，从已导入真题里抽题",
                                fontSize = 11.sp,
                                color = MBSoft,
                            )
                        }
                        IconButton(onClick = onDismiss, enabled = !building) {
                            Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = MBSoft)
                        }
                    }

                    MBLabel("课程范围")
                    MBChipRow {
                        MBChip(
                            text = "全部课程",
                            selected = courseName == null,
                            onClick = { courseName = null },
                        )
                        courses.forEach { course ->
                            MBChip(
                                text = course,
                                selected = courseName == course,
                                onClick = { courseName = course },
                            )
                        }
                    }

                    MBLabel("题量")
                    MBChipRow {
                        listOf(10, 20, 30).forEach { count ->
                            MBChip(
                                text = "$count 题",
                                selected = questionCount == count,
                                onClick = { questionCount = count },
                            )
                        }
                        Text(
                            "题库共 $availableCount 题",
                            fontSize = 10.sp,
                            color = MBSoft,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }

                    MBLabel("建议时长")
                    MBChipRow {
                        listOf(60, 90, 120).forEach { minutes ->
                            MBChip(
                                text = "$minutes 分钟",
                                selected = durationMinutes == minutes,
                                onClick = { durationMinutes = minutes },
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFF5F9FF),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                "${courseName ?: "综合"} · $questionCount 题 · $durationMinutes 分钟",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MBInk,
                            )
                            Text(
                                "高频考点优先，客观题自动判分，主观题交卷后标记待判分。",
                                fontSize = 11.sp,
                                color = MBSoft,
                            )
                        }
                    }

                    if (error != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MBRedSoft,
                        ) {
                            Text(
                                error,
                                modifier = Modifier.padding(11.dp),
                                fontSize = 12.sp,
                                color = MBRed,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onDismiss,
                            enabled = !building,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFF1F5FB),
                                contentColor = MBInk,
                            ),
                        ) {
                            Text("取消", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { onBuild(courseName, questionCount, durationMinutes) },
                            enabled = !building && availableCount > 0,
                            modifier = Modifier
                                .weight(1.4f)
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MBBlueDeep),
                        ) {
                            Text(
                                if (building) "正在组卷…" else "开始组卷",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MBLabel(text: String) {
    Text(
        text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = MBSoft,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MBChipRow(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        content()
    }
}

@Composable
private fun MBChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MBBlueSoft else Color(0xFFF7F9FC),
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(1.dp, MBBlue)
        } else {
            androidx.compose.foundation.BorderStroke(1.dp, MBLine)
        },
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MBBlueDeep else MBInk,
        )
    }
}
