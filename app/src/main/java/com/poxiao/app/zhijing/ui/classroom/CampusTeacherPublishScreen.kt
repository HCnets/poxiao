package com.poxiao.app.zhijing.ui.classroom

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.poxiao.app.insights.study.StudyColors
import com.poxiao.app.insights.study.StudyTopBar
import com.poxiao.app.insights.study.studyText
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun CampusTeacherPublishScreen(
    data: TeacherClassData,
    onBack: () -> Unit,
    onPublish: (TeacherTaskDraft) -> Unit = {},
) {
    val context = LocalContext.current
    var type by remember { mutableStateOf("真题练习") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var targetMode by remember { mutableStateOf("题数") }
    var target by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf("") }
    var deadlineIso by remember { mutableStateOf("") }
    var audienceAll by remember { mutableStateOf(true) }
    var includePoints by remember { mutableStateOf(true) }
    var published by remember { mutableStateOf(false) }
    val types = listOf(
        Triple("真题练习", Icons.Rounded.Description, StudyColors.Blue),
        Triple("错题回炉", Icons.Rounded.Close, StudyColors.Orange),
        Triple("专注打卡", Icons.Rounded.Timer, StudyColors.Green),
        Triple("自定义", Icons.Rounded.Add, StudyColors.Purple),
    )
    Column(modifier = Modifier.fillMaxSize().background(StudyColors.Bg)) {
        Column(modifier = Modifier.statusBarsPadding()) {
            StudyTopBar(title = "发布任务", subtitle = "把班级的下一步，安排清楚", onBack = onBack)
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                StudyMenuCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("班级选择", style = studyText(12, FontWeight.Bold, StudyColors.Ink), modifier = Modifier.width(74.dp))
                        Row(modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7FAFF)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.School, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(data.className, style = studyText(10, FontWeight.Bold, StudyColors.Ink))
                                Text("学生 ${data.studentCount} 人", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                            }
                            Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
            item {
                StudyMenuCard {
                    Text("任务类型", style = studyText(12, FontWeight.Bold, StudyColors.Ink))
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        types.forEach { (label, icon, color) ->
                            val active = type == label
                            Column(
                                modifier = Modifier.width(72.dp).clip(RoundedCornerShape(12.dp)).background(if (active) StudyColors.BlueSoft else Color(0xFFF7FAFF))
                                    .clickable { type = label }
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(label, style = studyText(8, FontWeight.Medium, if (active) StudyColors.Deep else StudyColors.Ink))
                            }
                        }
                    }
                }
            }
            item {
                StudyMenuCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("任务标题", style = studyText(12, FontWeight.Bold, StudyColors.Ink), modifier = Modifier.width(74.dp))
                        OutlinedTextField(
                            value = title,
                            onValueChange = { if (it.length <= 50) title = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("请输入任务标题", style = studyText(9, FontWeight.Normal, StudyColors.Soft)) },
                            shape = RoundedCornerShape(12.dp),
                            textStyle = studyText(10, FontWeight.Normal, StudyColors.Ink),
                        )
                        Text("${title.length}/50", style = studyText(7, FontWeight.Normal, StudyColors.Soft), modifier = Modifier.padding(start = 6.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("任务说明", style = studyText(12, FontWeight.Bold, StudyColors.Ink))
                    Spacer(Modifier.height(5.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 500) description = it },
                        modifier = Modifier.fillMaxWidth().height(88.dp),
                        placeholder = { Text("请输入任务说明（可选）", style = studyText(9, FontWeight.Normal, StudyColors.Soft)) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = studyText(10, FontWeight.Normal, StudyColors.Ink),
                    )
                }
            }
            item {
                StudyMenuCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("目标题数或时长", style = studyText(12, FontWeight.Bold, StudyColors.Ink))
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.weight(1f))
                        Row(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFFF7FAFF)).padding(2.dp)) {
                            listOf("题数", "时长").forEach { mode ->
                                Surface(
                                    onClick = { targetMode = mode },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (targetMode == mode) StudyColors.BlueSoft else Color.Transparent,
                                ) {
                                    Text(mode, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = studyText(8, FontWeight.Bold, if (targetMode == mode) StudyColors.Deep else StudyColors.Soft))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it.filter { ch -> ch.isDigit() }.take(5) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(if (targetMode == "题数") "请输入题数" else "请输入时长（分钟）", style = studyText(9, FontWeight.Normal, StudyColors.Soft)) },
                        suffix = { Text(if (targetMode == "题数") "题" else "分钟", style = studyText(9, FontWeight.Normal, StudyColors.Soft)) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = studyText(10, FontWeight.Normal, StudyColors.Ink),
                    )
                }
            }
            item {
                StudyMenuCard {
                    Row(modifier = Modifier.clickable {
                        val today = LocalDate.now()
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                val picked = LocalDate.of(year, month + 1, day)
                                deadline = picked.format(DateTimeFormatter.ofPattern("yyyy年M月d日")) + " 23:59"
                                deadlineIso = picked.toString()
                            },
                            today.year,
                            today.monthValue - 1,
                            today.dayOfMonth,
                        ).show()
                    }, verticalAlignment = Alignment.CenterVertically) {
                        Text("截止时间", style = studyText(12, FontWeight.Bold, StudyColors.Ink), modifier = Modifier.width(74.dp))
                        Row(modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7FAFF)).padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(deadline.ifBlank { "请选择截止时间" }, modifier = Modifier.weight(1f), style = studyText(9, FontWeight.Normal, if (deadline.isBlank()) StudyColors.Soft else StudyColors.Ink))
                            Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            item {
                StudyMenuCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("发布对象", style = studyText(12, FontWeight.Bold, StudyColors.Ink), modifier = Modifier.width(74.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = audienceAll, onClick = { audienceAll = true }, colors = RadioButtonDefaults.colors(selectedColor = StudyColors.Blue))
                            Text("全班学生", style = studyText(9, FontWeight.Normal, StudyColors.Ink))
                        }
                        Spacer(Modifier.width(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = !audienceAll, onClick = { audienceAll = false }, colors = RadioButtonDefaults.colors(selectedColor = StudyColors.Blue))
                            Text("按学生选择", style = studyText(9, FontWeight.Normal, StudyColors.Ink))
                        }
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(14.dp))
                    }
                }
            }
            item {
                StudyMenuCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("是否计入班级积分", style = studyText(12, FontWeight.Bold, StudyColors.Ink))
                            Text("计入后，学生完成任务可获得班级积分", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                        }
                        Switch(checked = includePoints, onCheckedChange = { includePoints = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = StudyColors.Blue))
                    }
                }
            }
            item {
                StudyMenuCard {
                    Text("任务预览", style = studyText(12, FontWeight.Bold, StudyColors.Ink))
                    Spacer(Modifier.height(7.dp))
                    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7FAFF)).padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                                Icon(types.firstOrNull { it.first == type }?.second ?: Icons.Rounded.Description, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(type, style = studyText(10, FontWeight.Bold, StudyColors.Ink), modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(14.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        PreviewLine(Icons.Rounded.Description, "目标${if (targetMode == "题数") "题数" else "时长"}", "${target.ifBlank { "—" }} ${if (targetMode == "题数") "题" else "分钟"}")
                        PreviewLine(Icons.Rounded.CalendarMonth, "截止时间", deadline.ifBlank { "未选择" })
                        PreviewLine(Icons.Rounded.Groups, "发布对象", if (audienceAll) "全班学生" else "按学生选择")
                        PreviewLine(Icons.Rounded.EmojiEvents, "计入积分", if (includePoints) "是" else "否")
                    }
                }
            }
            item {
                Surface(
                    onClick = {
                        when {
                            title.isBlank() -> Toast.makeText(context, "请先填写任务标题", Toast.LENGTH_SHORT).show()
                            target.isBlank() -> Toast.makeText(context, "请先填写目标题数或时长", Toast.LENGTH_SHORT).show()
                            deadline.isBlank() || deadlineIso.isBlank() -> Toast.makeText(context, "请先选择截止时间", Toast.LENGTH_SHORT).show()
                            else -> {
                                onPublish(
                                    TeacherTaskDraft(
                                        title = title.trim(),
                                        description = description.trim(),
                                        taskType = when (type) {
                                            "错题回炉" -> "wrong"
                                            "专注打卡" -> "focus"
                                            "自定义" -> "custom"
                                            else -> "practice"
                                        },
                                        targetValue = target.toIntOrNull() ?: 1,
                                        targetUnit = if (targetMode == "题数") "questions" else "minutes",
                                        deadline = deadlineIso,
                                        points = if (includePoints) 320 else 0,
                                    ),
                                )
                                published = true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).padding(top = 2.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = StudyColors.Blue,
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("发布任务", style = studyText(12, FontWeight.Bold, Color.White))
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
    if (published) {
        AlertDialog(
            onDismissRequest = { published = false },
            title = { Text("发布成功", style = studyText(17, FontWeight.ExtraBold, StudyColors.Ink)) },
            text = { Text("「${title.ifBlank { type }}」已发布到 ${data.className}，学生端会看到任务提醒。", style = studyText(10, FontWeight.Normal, StudyColors.Soft)) },
            confirmButton = {
                TextButton(onClick = { published = false; onBack() }) { Text("返回班级") }
            },
        )
    }
}

@Composable
private fun StudyMenuCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp),
    ) { content() }
}

@Composable
private fun PreviewLine(icon: ImageVector, label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, style = studyText(8, FontWeight.Normal, StudyColors.Soft), modifier = Modifier.width(72.dp))
        Text(value, style = studyText(9, FontWeight.Medium, StudyColors.Ink))
    }
}
