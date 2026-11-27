package com.poxiao.app.schedule

import kotlinx.coroutines.flow.StateFlow

/**
 * 通用教务学术数据仓库接口
 * 用于支持多校（Multi-School）适配架构
 */
interface AcademicRepository {
    /**
     * 观察教务状态流
     */
    fun observeUiState(): StateFlow<AcademicUiState>

    /**
     * 登录教务系统
     */
    suspend fun login(studentId: String, password: String)

    /**
     * 刷新当前课表数据
     */
    suspend fun refresh()

    /**
     * 切换学期
     */
    suspend fun selectTerm(term: AcademicTerm)

    /**
     * 切换周次
     */
    suspend fun selectWeek(week: AcademicWeek)

    /**
     * 切换选中日期
     */
    suspend fun selectDate(date: String)

    /**
     * 退出登录并清除缓存
     */
    fun logout()

    /**
     * 同步数据至云端（如果支持）
     */
    suspend fun syncToCloud()

    /**
     * 从云端导入数据（如果支持）
     */
    suspend fun importFromCloud()
}

/**
 * 教务连接状态：显式区分缓存展示、完整登录、未登录，避免 loggedIn 单一布尔带来的状态歧义。
 */
enum class ConnectionState {
    /** 未登录/无凭证 */
    LoggedOut,
    /** 有缓存课表可展示，但无可刷新的真实会话 */
    Cached,
    /** 已登录且会话可用 */
    Connected,
}

/**
 * 通用教务 UI 状态模型
 *
 * 默认值为空状态，不含任何示例/预览课表数据。
 * 预览数据仅保留在 AcademicSchedulePreview 中，供 demo/预览专用路径消费。
 */
data class AcademicUiState(
    val loading: Boolean = false,
    val loggedIn: Boolean = false,
    val authExpired: Boolean = false,
    val connectionState: ConnectionState = ConnectionState.LoggedOut,
    val studentId: String = "",
    val studentName: String = "",
    val terms: List<AcademicTerm> = emptyList(),
    val currentTerm: AcademicTerm = AcademicTerm("", "", "", false),
    val weeks: List<AcademicWeek> = emptyList(),
    val currentWeek: AcademicWeek = AcademicWeek(0, ""),
    val weekSchedule: AcademicWeekSchedule = AcademicWeekSchedule(
        term = AcademicTerm("", "", "", false),
        week = AcademicWeek(0, ""),
        days = emptyList(),
        timeSlots = emptyList(),
        courses = emptyList(),
    ),
    val selectedDate: String = "",
    val selectedDateCourses: List<AcademicCourseBlock> = emptyList(),
    val status: String = "等待连接教务系统...",
) {
    /** 会话是否可用：仅 Connected 状态下允许刷新/切学期/切周/切日期 */
    val sessionReady: Boolean get() = connectionState == ConnectionState.Connected

    companion object {
        /** 预览/演示状态，仅在未登录且预览模式时使用。 */
        fun preview() = AcademicUiState(
            connectionState = ConnectionState.LoggedOut,
            terms = AcademicSchedulePreview.terms,
            currentTerm = AcademicSchedulePreview.currentTerm,
            weeks = AcademicSchedulePreview.weeks,
            currentWeek = AcademicSchedulePreview.weeks.first(),
            weekSchedule = AcademicSchedulePreview.schedule,
            selectedDate = AcademicSchedulePreview.schedule.days.first().fullDate,
            selectedDateCourses = AcademicSchedulePreview.schedule.courses.filter { it.dayOfWeek == 1 },
            status = "等待连接教务系统...",
        )
    }
}
