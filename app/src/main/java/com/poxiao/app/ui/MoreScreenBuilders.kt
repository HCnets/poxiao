package com.poxiao.app.ui

import android.content.SharedPreferences
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpColor
import com.poxiao.app.schedule.AcademicUiState
import com.poxiao.app.security.SecurePrefs
import com.poxiao.app.ui.theme.ForestGreen
import com.poxiao.app.ui.theme.PineInk
import com.poxiao.app.ui.theme.PoxiaoPalette

internal data class MoreAccountSummary(
    val displayName: String,
    val summaryStudentId: String,
    val accountProfile: AcademicAccountProfile,
    val hasBoundAccount: Boolean,
    val accountStatusText: String,
    val accountStatusAccent: Color,
)

internal data class MoreNavigationContent(
    val domainEntries: List<MoreNavigationItem>,
    val toolEntries: List<MoreNavigationItem>,
)

internal fun buildMoreAccountSummary(
    schedulePrefs: SharedPreferences,
    uiState: AcademicUiState,
    palette: PoxiaoPalette,
): MoreAccountSummary {
    val sessionStudentId = uiState.studentId.trim()
    val persistedStudentId = getPersistedAcademicStudentId(schedulePrefs)
    val persistedPassword = SecurePrefs.getString(schedulePrefs, "password_secure", "password").trim()
    val liveBoundStudentId = sessionStudentId.takeIf {
        uiState.loggedIn && isLikelyCompleteAcademicStudentId(it)
    }.orEmpty()
    val storedBoundStudentId = persistedStudentId.takeIf {
        isLikelyCompleteAcademicStudentId(it) && persistedPassword.isNotBlank()
    }.orEmpty()
    val summaryStudentId = liveBoundStudentId.ifBlank { storedBoundStudentId }
    val accountProfile = if (isLikelyCompleteAcademicStudentId(summaryStudentId)) {
        resolveAcademicAccountProfile(schedulePrefs, summaryStudentId)
    } else {
        AcademicAccountProfile("", "", "")
    }
    val realName = accountProfile.realName.ifBlank {
        if (uiState.loggedIn && sessionStudentId == summaryStudentId) uiState.studentName else ""
    }
    val hasBoundAccount = summaryStudentId.isNotBlank() && (realName.isNotBlank() || storedBoundStudentId.isNotBlank())
    val displayName = if (hasBoundAccount) {
        accountProfile.nickname.ifBlank {
            realName.ifBlank { summaryStudentId }
        }
    } else {
        "教务账号"
    }
    val accountStatusText = when {
        uiState.loading -> "同步中"
        uiState.authExpired && hasBoundAccount -> "会话失效"
        uiState.loggedIn && hasBoundAccount -> "已连接"
        else -> "未登录"
    }
    val accountStatusAccent = when {
        uiState.loading -> com.poxiao.app.ui.theme.Ginkgo
        uiState.authExpired && hasBoundAccount -> com.poxiao.app.ui.theme.WarmMist
        uiState.loggedIn && hasBoundAccount -> ForestGreen
        else -> PineInk.copy(alpha = 0.6f)
    }
    return MoreAccountSummary(
        displayName = displayName,
        summaryStudentId = summaryStudentId,
        accountProfile = accountProfile,
        hasBoundAccount = hasBoundAccount,
        accountStatusText = accountStatusText,
        accountStatusAccent = accountStatusAccent
    )
}

internal fun buildMoreNavigationContent(
    palette: PoxiaoPalette,
    onOpenCampusServices: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenCourseNotes: () -> Unit,
    onOpenNotificationPreferences: () -> Unit,
    onOpenLearningDashboard: () -> Unit,
    onOpenExportCenter: () -> Unit,
    onOpenPreferences: () -> Unit,
    onOpenVocab: () -> Unit,
    onOpenTodayLearning: () -> Unit,
    onOpenDailyReport: () -> Unit = {},
    onOpenClassroom: () -> Unit = {},
    onOpenTeacher: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    capabilities: EditionCapabilities,
): MoreNavigationContent {
    return MoreNavigationContent(
        domainEntries = buildList {
            if (capabilities.canShowCampus) {
                add(
                    MoreNavigationItem(
                        title = "校园服务",
                        subtitle = "校园设施与服务查询",
                        icon = Icons.Rounded.Apartment,
                        accent = palette.primary,
                        actionLabel = "进入",
                        onClick = onOpenCampusServices,
                    )
                )
            }
            add(
                MoreNavigationItem(
                    title = "今日学习",
                    subtitle = "今天该复习什么",
                    icon = Icons.Rounded.School,
                    accent = palette.primary,
                    actionLabel = "进入",
                    onClick = onOpenTodayLearning,
                )
            )
            add(
                MoreNavigationItem(
                    title = "课程笔记",
                    subtitle = "课程笔记管理",
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    accent = lerpColor(palette.primary, palette.secondary, 0.28f),
                    actionLabel = "进入",
                    onClick = onOpenCourseNotes,
                )
            )
            add(
                MoreNavigationItem(
                    title = "每日单词",
                    subtitle = "四六级/考研词汇",
                    icon = Icons.Rounded.School,
                    accent = lerpColor(palette.primary, palette.secondary, 0.6f),
                    actionLabel = "进入",
                    onClick = onOpenVocab,
                )
            )
            if (capabilities.canShowInsights) {
                add(
                    MoreNavigationItem(
                        title = "学习日报",
                        subtitle = "今天的学习成果与明日建议",
                        icon = Icons.Rounded.Assessment,
                        accent = palette.primary,
                        actionLabel = "查看",
                        onClick = onOpenDailyReport,
                    )
                )
                add(
                    MoreNavigationItem(
                        title = "学习数据",
                        subtitle = "成绩趋势与学习分析",
                        icon = Icons.Rounded.Insights,
                        accent = palette.secondary,
                        actionLabel = "查看",
                        onClick = onOpenLearningDashboard,
                    )
                )
                add(
                    MoreNavigationItem(
                        title = "班级共学",
                        subtitle = "班级目标、排行与同学动态",
                        icon = Icons.Rounded.Apartment,
                        accent = lerpColor(palette.primary, palette.secondary, 0.4f),
                        actionLabel = "进入",
                        onClick = onOpenClassroom,
                    )
                )
                add(
                    MoreNavigationItem(
                        title = "教师端",
                        subtitle = "班级概览、学情预警与任务发布",
                        icon = Icons.Rounded.School,
                        accent = lerpColor(palette.secondary, palette.primary, 0.5f),
                        actionLabel = "进入",
                        onClick = onOpenTeacher,
                    )
                )
            }
        },
        toolEntries = buildList {
            add(
                MoreNavigationItem(
                    title = "导出中心",
                    subtitle = "数据导出与报告生成",
                    icon = Icons.Rounded.Share,
                    accent = lerpColor(palette.primary, palette.secondary, 0.7f),
                    actionLabel = "进入",
                    onClick = onOpenExportCenter,
                )
            )
            add(
                MoreNavigationItem(
                    title = "科学计算器",
                    subtitle = "专业计算工具",
                    icon = Icons.Rounded.Calculate,
                    accent = palette.secondary,
                    actionLabel = "打开",
                    onClick = onOpenCalculator,
                )
            )
            add(
                MoreNavigationItem(
                    title = "通知偏好",
                    subtitle = "提醒与通知设置",
                    icon = Icons.Rounded.Notifications,
                    accent = lerpColor(palette.secondary, palette.primary, 0.18f),
                    actionLabel = "设置",
                    onClick = onOpenNotificationPreferences,
                )
            )
            add(
                MoreNavigationItem(
                    title = "界面偏好",
                    subtitle = "主题与显示设置",
                    icon = Icons.Rounded.Tune,
                    accent = palette.primary,
                    actionLabel = "设置",
                    onClick = onOpenPreferences,
                )
            )
            add(
                MoreNavigationItem(
                    title = "设置",
                    subtitle = "个人信息、备份、隐私与权限",
                    icon = Icons.Rounded.Settings,
                    accent = palette.softText,
                    actionLabel = "进入",
                    onClick = onOpenSettings,
                )
            )
        },
    )
}
