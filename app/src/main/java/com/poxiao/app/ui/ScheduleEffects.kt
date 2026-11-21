package com.poxiao.app.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.poxiao.app.campus.HitaAcademicGateway
import com.poxiao.app.schedule.*
import com.poxiao.app.security.SecurePrefs
import java.time.LocalDateTime

@Composable
internal fun ScheduleBootstrapEffect(
    restored: Boolean,
    prefs: SharedPreferences,
    repository: AcademicRepository,
    savedStudentId: String,
    savedPassword: String,
    onRestoredChange: (Boolean) -> Unit,
) {
    LaunchedEffect(Unit) {
        if (!restored) {
            onRestoredChange(true)
            val cached = loadCachedScheduleUiState(prefs)
            if (cached != null && repository is com.poxiao.app.schedule.HitaScheduleRepository) {
                // 有缓存：恢复展示（connectionState = Cached，loggedIn = false）
                repository.restoreCachedState(cached)
                // 有凭证时静默重连：重建 session 但不拉数据，保持缓存展示
                if (savedStudentId.isNotBlank() && savedPassword.isNotBlank()) {
                    repository.tryReconnect(savedStudentId, savedPassword)
                }
            } else if (savedStudentId.isNotBlank() && savedPassword.isNotBlank()) {
                // 无缓存但有凭证：首次同步
                repository.login(savedStudentId, savedPassword)
            }
        }
    }
}

@Composable
internal fun ScheduleGradeTrendEffect(
    uiState: AcademicUiState,
    prefs: SharedPreferences,
    selectedTrendTerm: String?,
    onGradeTrendChange: (List<GradeTrendPoint>) -> Unit,
    onGradeTrendLoadingChange: (Boolean) -> Unit,
    onGradeTrendStatusChange: (String) -> Unit,
    onSelectedTrendTermChange: (String?) -> Unit,
) {
    LaunchedEffect(uiState.sessionReady, uiState.terms, uiState.studentId) {
        val currentStudentId = SecurePrefs.getString(prefs, "student_id_secure", "student_id")
        val currentPassword = SecurePrefs.getString(prefs, "password_secure", "password")
        val academicGateway = if (currentStudentId.isNotBlank() && currentPassword.isNotBlank()) {
            HitaAcademicGateway(currentStudentId, currentPassword)
        } else {
            null
        }
        if (!uiState.sessionReady || academicGateway == null) {
            onGradeTrendChange(emptyList())
            onGradeTrendStatusChange("登录后可查看成绩趋势。")
            return@LaunchedEffect
        }
        onGradeTrendLoadingChange(true)
        onGradeTrendStatusChange("正在整理各学期成绩趋势...")
        runCatching {
            val cardsByTerm = uiState.terms.mapNotNull { term ->
                val cards = academicGateway.fetchGradesForTerm(term)
                if (cards.isEmpty()) null else term.name to cards
            }
            buildGradeTrendPoints(cardsByTerm)
        }.onSuccess { points ->
            onGradeTrendChange(points)
            onSelectedTrendTermChange(
                selectedTrendTerm?.takeIf { target -> points.any { it.termName == target } }
                    ?: points.firstOrNull()?.termName,
            )
            onGradeTrendStatusChange(
                if (points.isEmpty()) {
                    "当前还没有可用于分析的成绩记录。"
                } else {
                    "已生成 ${points.size} 个学期的成绩趋势。"
                },
            )
        }.onFailure {
            onGradeTrendChange(emptyList())
            onGradeTrendStatusChange(it.message ?: "成绩趋势加载失败。")
        }
        onGradeTrendLoadingChange(false)
    }
}

@Composable
internal fun ScheduleUiStatePersistenceEffect(
    uiState: AcademicUiState,
    prefs: SharedPreferences,
    onLastSyncTimeChange: (String) -> Unit,
) {
    LaunchedEffect(
        uiState.sessionReady,
        uiState.loading,
        uiState.currentTerm,
        uiState.currentWeek,
        uiState.selectedDate,
        uiState.weekSchedule,
        uiState.selectedDateCourses,
    ) {
        if (uiState.sessionReady && !uiState.loading) {
            saveCachedScheduleUiState(prefs, uiState)
            // 将当前周课表按 term+week 索引单独缓存，支持跨周回看
            saveCachedScheduleWeek(prefs, uiState.currentTerm, uiState.currentWeek, uiState.weekSchedule)
            val syncText = formatSyncTime(LocalDateTime.now())
            onLastSyncTimeChange(syncText)
            prefs.edit().putString("schedule_last_sync", syncText).apply()
        }
    }
}

/**
 * 后台预取当前学期所有周课表，逐个缓存到 schedule_week_v1_{term}_{weekIdx}。
 * 不阻塞首屏、不修改当前 uiState；失败时保留已有缓存，不污染。
 */
@Composable
internal fun ScheduleWeekPrefetchEffect(
    prefs: SharedPreferences,
    uiState: AcademicUiState,
    repository: AcademicRepository,
) {
    LaunchedEffect(uiState.sessionReady, uiState.currentTerm, uiState.studentId) {
        if (!uiState.sessionReady || uiState.weeks.size <= 1) return@LaunchedEffect
        val repo = repository as? com.poxiao.app.schedule.HitaScheduleRepository ?: return@LaunchedEffect
        for (week in uiState.weeks) {
            if (week == uiState.currentWeek) continue
            val cached = loadCachedScheduleWeek(prefs, uiState.currentTerm, week)
            if (cached != null) continue
            kotlinx.coroutines.delay(100)
            repo.cacheWeekInBackground(week, uiState.currentTerm, prefs)
        }
    }
}

@Composable
internal fun ScheduleReminderRefreshEffect(
    context: Context,
    uiState: AcademicUiState,
    extraEvents: List<ScheduleExtraEvent>,
    completedExamWeekIds: List<String>,
) {
    LaunchedEffect(
        uiState.weekSchedule.week.title,
        uiState.selectedDate,
        extraEvents.joinToString("|") { "${it.id}:${it.date}:${it.time}:${it.title}:${it.type}" },
        completedExamWeekIds.joinToString("|"),
    ) {
        refreshLocalReminderSchedule(context)
    }
}
