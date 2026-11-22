package com.poxiao.app.ui

import com.poxiao.app.notes.CourseNoteSeed
import com.poxiao.app.review.ReviewPlannerSeed

internal fun PoxiaoAppScaffoldState.toggleSideNav() {
    sideNavExpanded = !sideNavExpanded
}

internal fun PoxiaoAppScaffoldState.dismissDrawer() {
    pendingDrawerAction = null
    sideNavExpanded = false
}

internal fun PoxiaoAppScaffoldState.queueSectionSelection(target: PrimarySection) {
    pendingDrawerAction = {
        overlayPage = null
        section = target
    }
    sideNavExpanded = false
}

internal fun PoxiaoAppScaffoldState.queueOverlayOpen(target: OverlayPage) {
    pendingDrawerAction = {
        when (target) {
            OverlayPage.CourseNotes -> openCourseNotes()
            OverlayPage.ReviewPlanner -> openReviewPlanner()
            else -> overlayPage = target
        }
    }
    sideNavExpanded = false
}

internal fun PoxiaoAppScaffoldState.selectBottomSection(target: PrimarySection) {
    section = target
}

internal fun PoxiaoAppScaffoldState.closeOverlay() {
    val parent = overlayParent
    overlayParent = null
    overlayPage = parent
}

/**
 * 统一导航契约：从 overlay 跳转到主分区。
 * 先关闭 overlay，再切换 section，确保用户直接看到目标页面。
 * 所有 overlay -> section 跳转必须走此入口，不允许各页面自行处理。
 */
internal fun PoxiaoAppScaffoldState.openSectionFromOverlay(target: PrimarySection) {
    overlayPage = null
    section = target
}

/**
 * 统一导航契约：替换当前 overlay 为另一个 overlay。
 * 用于 overlay 内部跳转到另一个 overlay 的场景。
 */
internal fun PoxiaoAppScaffoldState.openOverlayReplacingCurrent(target: OverlayPage) {
    overlayParent = null
    overlayPage = target
}

internal fun PoxiaoAppScaffoldState.openCampusMap() {
    overlayPage = OverlayPage.CampusMap
}

internal fun PoxiaoAppScaffoldState.openCampusServices() {
    overlayPage = OverlayPage.CampusServices
}

internal fun PoxiaoAppScaffoldState.openAcademicAccount() {
    overlayPage = OverlayPage.AcademicAccount
}

internal fun PoxiaoAppScaffoldState.openCalculator() {
    overlayPage = OverlayPage.Calculator
}

internal fun PoxiaoAppScaffoldState.openCourseNotes(seed: CourseNoteSeed? = null) {
    courseNoteSeed = seed
    overlayPage = OverlayPage.CourseNotes
}

internal fun PoxiaoAppScaffoldState.openReviewPlanner(seed: ReviewPlannerSeed? = null) {
    reviewPlannerSeed = seed
    overlayPage = OverlayPage.ReviewPlanner
}

internal fun PoxiaoAppScaffoldState.openExportCenter() {
    overlayPage = OverlayPage.ExportCenter
}

internal fun PoxiaoAppScaffoldState.openNotificationPreferences() {
    overlayPage = OverlayPage.NotificationPreferences
}

internal fun PoxiaoAppScaffoldState.openLearningDashboard() {
    overlayPage = OverlayPage.LearningDashboard
}

internal fun PoxiaoAppScaffoldState.openPreferences() {
    overlayPage = OverlayPage.Preferences
}

internal fun PoxiaoAppScaffoldState.openAssistantPermissions() {
    overlayPage = OverlayPage.AssistantPermissions
}

internal fun PoxiaoAppScaffoldState.openVocab() {
    overlayPage = OverlayPage.Vocab
}

internal fun PoxiaoAppScaffoldState.openWorkflowCenter() {
    overlayPage = OverlayPage.WorkflowCenter
}

internal fun PoxiaoAppScaffoldState.openZhijing() {
    overlayParent = null
    overlayPage = OverlayPage.Zhijing
}

internal fun PoxiaoAppScaffoldState.openPlanBoard() {
    overlayParent = overlayPage.takeIf { it == OverlayPage.Zhijing }
    overlayPage = OverlayPage.PlanBoard
}

internal fun PoxiaoAppScaffoldState.openPaperLibrary() {
    overlayParent = overlayPage.takeIf { it == OverlayPage.Zhijing }
    overlayPage = OverlayPage.PaperLibrary
}

internal fun PoxiaoAppScaffoldState.openDailyReport() {
    overlayParent = null
    overlayPage = OverlayPage.DailyReport
}

internal fun PoxiaoAppScaffoldState.openClassroom() {
    overlayParent = null
    overlayPage = OverlayPage.Classroom
}

internal fun PoxiaoAppScaffoldState.openBackup() {
    overlayParent = null
    overlayPage = OverlayPage.Backup
}

internal fun PoxiaoAppScaffoldState.openScheduleDay() {
    scheduleEntryWorkbench = ScheduleWorkbench.Timetable
    scheduleEntryMode = ScheduleMode.Day
    section = PrimarySection.Schedule
}

internal fun PoxiaoAppScaffoldState.openScheduleExamWeek() {
    scheduleEntryWorkbench = ScheduleWorkbench.ExamWeek
    section = PrimarySection.Schedule
}

internal fun PoxiaoAppScaffoldState.openTodoPending(filter: TodoFilter = TodoFilter.All) {
    todoEntryFilter = filter
    section = PrimarySection.Todo
}

internal fun PoxiaoAppScaffoldState.openPomodoro() {
    section = PrimarySection.Pomodoro
}

internal fun PoxiaoAppScaffoldState.openEmptyClassrooms() {
    overlayPage = OverlayPage.EmptyClassrooms
}

internal fun PoxiaoAppScaffoldState.openMoreSection() {
    section = PrimarySection.More
}
