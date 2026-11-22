package com.poxiao.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.ui.graphics.vector.ImageVector

public enum class PrimarySection(val label: String, val navLabel: String, val icon: ImageVector) {
    Home("首页", "首页", Icons.Rounded.Home),
    Schedule("课表", "课表", Icons.Rounded.CalendarMonth),
    Todo("待办", "待办", Icons.Rounded.ViewKanban),
    Paper("真题", "真题", Icons.Rounded.Description),
    Pomodoro("番茄钟", "番茄钟", Icons.Rounded.Timer),
    More("我的", "我的", Icons.Rounded.Person),
}

public enum class OverlayPage(val label: String) {
    CampusServices("校园服务"),
    CampusMap("校园地图"),
    AcademicAccount("教务账号"),
    Calculator("科学计算器"),
    CourseNotes("课程笔记"),
    ReviewPlanner("复习计划"),
    NotificationPreferences("通知偏好"),
    LearningDashboard("学习数据"),
    ExportCenter("导出中心"),
    Preferences("界面偏好"),
    AssistantPermissions("智能体权限"),
    Vocab("每日单词"),
    WorkflowCenter("工作流中心"),
    Zhijing("日课"),
    PlanBoard("计划看板"),
    PaperLibrary("真题库"),
    DailyReport("学习日报"),
    Classroom("班级共学"),
    Backup("数据与备份"),
    EmptyClassrooms("空教室"),
}
