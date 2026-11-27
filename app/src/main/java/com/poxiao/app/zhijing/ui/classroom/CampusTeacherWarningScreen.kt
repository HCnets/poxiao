package com.poxiao.app.zhijing.ui.classroom

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.poxiao.app.insights.study.StudyCard
import com.poxiao.app.insights.study.StudyColors
import com.poxiao.app.insights.study.StudyHero
import com.poxiao.app.insights.study.StudyMetric
import com.poxiao.app.insights.study.StudyRing
import com.poxiao.app.insights.study.studyText
import kotlin.math.ceil

@Composable
internal fun CampusTeacherWarningScreen(
    data: TeacherClassData,
    onBack: () -> Unit,
    onOpenStudent: (String) -> Unit,
    onWarningAction: (List<Long>, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    var riskFilter by remember { mutableStateOf<TeacherRisk?>(null) }
    var statusFilter by remember { mutableStateOf<TeacherHandleStatus?>(null) }
    var query by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    val filtered = data.students.filter { student ->
        (riskFilter == null || student.risk == riskFilter) &&
            (statusFilter == null || student.status == statusFilter) &&
            (query.isBlank() || student.name.contains(query, ignoreCase = true))
    }
    val pageCount = ceil(filtered.size / 10.0).toInt().coerceAtLeast(1)
    val pageItems = filtered.drop(page * 10).take(10)
    Column(modifier = Modifier.fillMaxSize().background(StudyColors.Bg)) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                StudyHero(
                    title = "学情预警",
                    subtitle = "早一点发现，早一点帮上忙",
                    onBack = onBack,
                    height = 228.dp,
                ) {
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.9f)).padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WarningSummary(Icons.Rounded.Error, StudyColors.Red, StudyColors.RedSoft, "${data.highRiskCount}", "高风险", "${(data.highRiskCount * 100f / data.studentCount).format1()}%", Modifier.weight(1f))
                        WarningSummary(Icons.Rounded.Warning, StudyColors.Orange, StudyColors.OrangeSoft, "${data.mediumRiskCount}", "中风险", "${(data.mediumRiskCount * 100f / data.studentCount).format1()}%", Modifier.weight(1f))
                        WarningSummary(Icons.Rounded.Shield, StudyColors.Green, StudyColors.GreenSoft, "${data.lowRiskCount}", "低风险", "${(data.lowRiskCount * 100f / data.studentCount).format1()}%", Modifier.weight(1f))
                    }
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterDropdown(
                        label = riskFilter?.label ?: "全部风险",
                        options = listOf(null to "全部风险") + TeacherRisk.entries.map { it to it.label },
                        onSelect = { riskFilter = it; page = 0 },
                        modifier = Modifier.weight(1f),
                    )
                    FilterDropdown(
                        label = statusFilter?.label ?: "全部状态",
                        options = listOf(null to "全部状态") + TeacherHandleStatus.entries.map { it to it.label },
                        onSelect = { statusFilter = it; page = 0 },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; page = 0 },
                        modifier = Modifier.weight(1.4f).height(44.dp),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        placeholder = { Text("搜索学生姓名", style = studyText(9, FontWeight.Normal, StudyColors.Soft)) },
                        textStyle = studyText(9, FontWeight.Normal, StudyColors.Ink),
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(16.dp)) },
                    )
                }
            }
            item {
                StudyCard(modifier = Modifier.padding(horizontal = 16.dp), padding = PaddingValues(horizontal = 4.dp, vertical = 10.dp)) {
                    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        WarningTableHeader()
                        if (pageItems.isEmpty()) {
                            Box(modifier = Modifier.width(302.dp).padding(20.dp), contentAlignment = Alignment.Center) {
                                Text("没有符合条件的预警学生", style = studyText(10, FontWeight.Normal, StudyColors.Soft))
                            }
                        } else {
                            pageItems.forEach { student ->
                                WarningTableRow(
                                    student = student,
                                    selected = student.name in selected,
                                    onSelect = {
                                        selected = if (student.name in selected) selected - student.name else selected + student.name
                                    },
                                    onOpen = { onOpenStudent(student.name) },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("共 ${data.studentCount} 人", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                        Spacer(Modifier.weight(1f))
                        WarningPageButton(Icons.Rounded.ChevronLeft, page > 0) { if (page > 0) page-- }
                        for (index in 0 until pageCount.coerceAtMost(5)) {
                            Surface(
                                onClick = { page = index },
                                shape = RoundedCornerShape(7.dp),
                                color = if (page == index) StudyColors.BlueSoft else Color.Transparent,
                            ) {
                                Text(
                                    "${index + 1}",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    style = studyText(9, FontWeight.Bold, if (page == index) StudyColors.Deep else StudyColors.Soft),
                                )
                            }
                        }
                        WarningPageButton(Icons.Rounded.ChevronRight, page < pageCount - 1) { if (page < pageCount - 1) page++ }
                    }
                }
            }
        }
        Surface(modifier = Modifier.fillMaxWidth(), color = Color.White, shadowElevation = 10.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(18.dp).clip(CircleShape).background(if (selected.isEmpty()) Color.White else StudyColors.Blue).border(if (selected.isEmpty()) 1.dp else 0.dp, Color(0xFFD8E2F0), CircleShape).clickable {
                        selected = if (selected.isEmpty()) filtered.map { it.name }.toSet() else emptySet()
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected.isNotEmpty()) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(5.dp))
                Text("全选", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                Spacer(Modifier.width(8.dp))
                Text("已选 ${selected.size} 人", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = {
                        val ids = data.students.filter { it.name in selected }
                            .map { it.numericId }
                            .filter { it > 0L }
                        if (ids.isEmpty()) {
                            Toast.makeText(context, "请先选择学生", Toast.LENGTH_SHORT).show()
                        } else {
                            onWarningAction(ids, "reminded")
                            selected = emptySet()
                            Toast.makeText(context, "已向 ${ids.size} 位学生发送提醒", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = StudyColors.BlueSoft,
                ) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Send, contentDescription = null, tint = StudyColors.Deep, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("发送提醒", style = studyText(9, FontWeight.Bold, StudyColors.Deep))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = { onOpenStudent(selected.firstOrNull() ?: filtered.firstOrNull()?.name ?: data.students.first().name) },
                    shape = RoundedCornerShape(12.dp),
                    color = StudyColors.Blue,
                ) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("查看学生", style = studyText(9, FontWeight.Bold, Color.White))
                    }
                }
            }
        }
    }
}

@Composable
private fun WarningSummary(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    background: Color,
    value: String,
    label: String,
    percent: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(background), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = studyText(19, FontWeight.ExtraBold, StudyColors.Ink))
            Text(" 人", style = studyText(8, FontWeight.Medium, StudyColors.Soft))
        }
        Text(label, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
        Text(percent, style = studyText(8, FontWeight.Bold, color))
    }
}

@Composable
private fun <T> FilterDropdown(
    label: String,
    options: List<Pair<T?, String>>,
    onSelect: (T?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            modifier = Modifier.fillMaxWidth().height(44.dp),
        ) {
            Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, modifier = Modifier.weight(1f), style = studyText(8, FontWeight.Medium, StudyColors.Soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("▾", style = studyText(9, FontWeight.Bold, StudyColors.Soft))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text, style = studyText(10, FontWeight.Normal, StudyColors.Ink)) }, onClick = {
                    onSelect(value)
                    expanded = false
                })
            }
        }
    }
}

@Composable
private fun WarningTableHeader() {
    Row(modifier = Modifier.width(302.dp).padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("学生", modifier = Modifier.width(72.dp), style = studyText(8, FontWeight.Normal, StudyColors.Soft))
        Text("风险等级", modifier = Modifier.width(46.dp), style = studyText(8, FontWeight.Normal, StudyColors.Soft))
        Text("原因", modifier = Modifier.width(64.dp), style = studyText(8, FontWeight.Normal, StudyColors.Soft))
        Text("最近活跃", modifier = Modifier.width(38.dp), style = studyText(8, FontWeight.Normal, StudyColors.Soft))
        Text("掌握度", modifier = Modifier.width(34.dp), style = studyText(8, FontWeight.Normal, StudyColors.Soft))
        Text("处理状态", modifier = Modifier.width(46.dp), style = studyText(8, FontWeight.Normal, StudyColors.Soft))
        Spacer(Modifier.width(4.dp))
    }
}

@Composable
private fun WarningTableRow(
    student: TeacherStudent,
    selected: Boolean,
    onSelect: () -> Unit,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier.width(302.dp).clip(RoundedCornerShape(8.dp)).background(if (selected) StudyColors.BlueSoft else Color.Transparent).clickable(onClick = onSelect).padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(modifier = Modifier.width(72.dp), verticalAlignment = Alignment.CenterVertically) {
            ClassAvatar(student.name, 24.dp)
            Spacer(Modifier.width(5.dp))
            Text(student.name, style = studyText(9, FontWeight.Bold, StudyColors.Ink), maxLines = 1)
        }
        val riskColor = when (student.risk) {
            TeacherRisk.High -> StudyColors.Red
            TeacherRisk.Medium -> StudyColors.Orange
            TeacherRisk.Low -> StudyColors.Green
        }
        val riskBg = when (student.risk) {
            TeacherRisk.High -> StudyColors.RedSoft
            TeacherRisk.Medium -> StudyColors.OrangeSoft
            TeacherRisk.Low -> StudyColors.GreenSoft
        }
        Text(student.risk.label, modifier = Modifier.width(46.dp).padding(end = 4.dp).clip(RoundedCornerShape(50)).background(riskBg).padding(vertical = 3.dp), style = studyText(7, FontWeight.Bold, riskColor), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(student.reason, modifier = Modifier.width(64.dp), style = studyText(8, FontWeight.Normal, StudyColors.Soft), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(student.lastActive, modifier = Modifier.width(38.dp), style = studyText(8, FontWeight.Normal, StudyColors.Soft))
        Box(modifier = Modifier.width(34.dp), contentAlignment = Alignment.Center) {
            StudyRing(percent = student.mastery, color = StudyColors.Blue, modifier = Modifier.size(30.dp), textSize = 8)
        }
        val statusColor = when (student.status) {
            TeacherHandleStatus.Pending -> StudyColors.Red
            TeacherHandleStatus.Reminded -> StudyColors.Blue
            TeacherHandleStatus.Handled -> StudyColors.Green
            TeacherHandleStatus.None -> StudyColors.Soft
        }
        val statusBg = when (student.status) {
            TeacherHandleStatus.Pending -> StudyColors.RedSoft
            TeacherHandleStatus.Reminded -> StudyColors.BlueSoft
            TeacherHandleStatus.Handled -> StudyColors.GreenSoft
            TeacherHandleStatus.None -> Color(0xFFF0F4FA)
        }
        Text(student.status.label, modifier = Modifier.width(46.dp).padding(end = 4.dp).clip(RoundedCornerShape(50)).background(statusBg).padding(vertical = 3.dp), style = studyText(7, FontWeight.Bold, statusColor), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun WarningPageButton(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Icon(
        icon,
        contentDescription = null,
        tint = if (enabled) StudyColors.Soft else Color(0xFFD8E2F0),
        modifier = Modifier.padding(horizontal = 5.dp).size(16.dp).clickable(enabled = enabled, onClick = onClick),
    )
}

private fun Float.format1(): String = String.format(java.util.Locale.CHINA, "%.1f", this)
