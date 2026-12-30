package com.poxiao.app.schedule

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

class AcademicScheduleRepository(
    private var adapter: AcademicAdapter = AcademicAdapterRegistry.current(),
    private val weekCachePrefs: android.content.SharedPreferences? = null,
) : AcademicRepository {
    private val uiState = MutableStateFlow(AcademicUiState())
    private var session: AcademicAuthSession? = null
    private var authRequestVersion: Long = 0

    override fun observeUiState(): StateFlow<AcademicUiState> = uiState

    fun restoreCachedState(cached: AcademicUiState) {
        // 缓存仅用于展示，不标识会话可用。connectionState = Cached，loggedIn = false
        uiState.value = cached.copy(
            loading = false,
            loggedIn = false,
            authExpired = false,
            connectionState = ConnectionState.Cached,
            status = if (cached.weekSchedule.courses.isEmpty()) {
                "已恢复缓存，当前周暂无课程安排。"
            } else {
                "已恢复上次缓存课表。"
            },
        )
    }

    /**
     * 在当前缓存周内切换浏览日期（Cached 态专用）。
     * 不访问网关，不要求 session，仅基于当前 [weekSchedule] 更新 selectedDate/selectedDateCourses。
     * 如果 date 不在当前缓存周的 days 内，忽略本次操作（避免回退到首日课程）。
     */
    fun selectCachedDate(date: String) {
        val schedule = uiState.value.weekSchedule
        val matchedDay = schedule.days.firstOrNull { it.fullDate == date } ?: return
        val dayCourses = schedule.courses.filter { it.dayOfWeek == matchedDay.weekDay }
        uiState.value = uiState.value.copy(
            selectedDate = date,
            selectedDateCourses = dayCourses,
        )
    }

    /**
     * 静默重连：用已有凭证重建 session，不同步课表数据。
     * 成功时 connectionState = Connected，失败时保持当前状态。
     */
    suspend fun tryReconnect(studentId: String, password: String) {
        if (studentId.isBlank() || password.isBlank()) return
        runCatching {
            adapter.login(studentId, password)
        }.onSuccess { auth ->
            session = auth
            val current = uiState.value
            uiState.value = current.copy(
                loggedIn = true,
                connectionState = ConnectionState.Connected,
                status = current.status,
            )
        }.onFailure {
            // 静默重连失败，保留缓存态，不清空展示
        }
    }

    override suspend fun login(studentId: String, password: String) {
        val requestVersion = ++authRequestVersion
        if (studentId.isBlank() || password.isBlank()) {
            uiState.value = uiState.value.copy(status = "请输入学号和密码。")
            return
        }

        uiState.value = uiState.value.copy(loading = true, status = "正在连接教务系统...")
        runCatching {
            val auth = adapter.login(studentId, password)
            val terms = filterTerms(adapter.fetchTerms(auth), auth.studentId.ifBlank { studentId })
            val currentTerm = terms.firstOrNull { it.isCurrent } ?: terms.firstOrNull() ?: AcademicSchedulePreview.currentTerm
            val weeks = adapter.fetchWeeks(auth, currentTerm)
            val currentWeek = findCurrentWeek(auth, currentTerm, weeks)
            val schedule = adapter.fetchWeekSchedule(auth, currentTerm, currentWeek)
            val currentDate = resolveCurrentDate(schedule)
            auth to uiState.value.copy(
                loading = false,
                loggedIn = true,
                authExpired = false,
                connectionState = ConnectionState.Connected,
                studentId = auth.studentId.ifBlank { studentId },
                studentName = auth.studentName,
                terms = if (terms.isEmpty()) uiState.value.terms else terms,
                currentTerm = currentTerm,
                weeks = if (weeks.isEmpty()) uiState.value.weeks else weeks,
                currentWeek = currentWeek,
                weekSchedule = schedule,
                selectedDate = currentDate,
                selectedDateCourses = adapter.fetchDaySchedule(auth, currentDate).ifEmpty {
                    schedule.courses.filter { it.dayOfWeek == resolveCurrentWeekday(schedule, currentDate) }
                },
                status = "已连接 ${auth.studentName.ifBlank { auth.studentId }} 的教务数据。",
            )
        }.onSuccess { (auth, state) ->
            if (requestVersion != authRequestVersion) return@onSuccess
            session = auth
            uiState.value = state
        }.onFailure { error ->
            if (requestVersion != authRequestVersion) return@onFailure
            val message = error.message.orEmpty()
            val authFailure = isAuthExpired(error) ||
                message.contains("密码") ||
                message.contains("账号") ||
                message.contains("登录") ||
                message.contains("认证")
            uiState.value = uiState.value.copy(
                loading = false,
                loggedIn = false,
                connectionState = ConnectionState.LoggedOut,
                authExpired = isAuthExpired(error),
                status = if (authFailure) {
                    "账号或密码不正确，请检查后重试。"
                } else {
                    error.message ?: "教务连接失败，请检查网络后重试。"
                },
            )
        }
    }

    override fun logout() {
        authRequestVersion++
        adapter.logout()
        session = null
        uiState.value = uiState.value.copy(
            loading = false,
            loggedIn = false,
            connectionState = ConnectionState.LoggedOut,
            authExpired = false,
            studentId = "",
            studentName = "",
            status = "已退出教务账号。",
        )
    }

    /** 切换课表来源；只换适配器，不清空本地学习数据。 */
    fun selectAdapter(id: String): Boolean {
        if (!AcademicAdapterRegistry.select(id)) return false
        authRequestVersion++
        adapter = AcademicAdapterRegistry.current()
        session = null
        uiState.value = if (id == "manual") {
            AcademicUiState.preview().copy(status = "已切换到手动导入课表。")
        } else {
            AcademicUiState().copy(status = "已切换到本科教务，请登录。")
        }
        return true
    }

    override suspend fun refresh() {
        val auth = session ?: run {
            uiState.value = uiState.value.copy(status = "当前还没有可刷新的登录会话。")
            return
        }
        val current = uiState.value
        uiState.value = current.copy(loading = true, status = "正在刷新课表数据...")
        runCatching {
            val schedule = adapter.fetchWeekSchedule(auth, current.currentTerm, current.currentWeek)
            val currentDate = if (schedule.days.any { it.fullDate == current.selectedDate }) {
                current.selectedDate
            } else {
                resolveCurrentDate(schedule)
            }
            val courses = adapter.fetchDaySchedule(auth, currentDate).ifEmpty {
                schedule.courses.filter { it.dayOfWeek == resolveCurrentWeekday(schedule, currentDate) }
            }
            uiState.value = current.copy(
                loading = false,
                loggedIn = true,
                authExpired = false,
                weekSchedule = schedule,
                selectedDate = currentDate,
                selectedDateCourses = courses,
                status = "课表已刷新。",
            )
        }.onFailure { error ->
            uiState.value = current.copy(
                loading = false,
                authExpired = isAuthExpired(error),
                status = error.message ?: "课表刷新失败。",
            )
        }
    }

    override suspend fun selectTerm(term: AcademicTerm) {
        val auth = session ?: run {
            uiState.value = uiState.value.copy(currentTerm = term, status = "当前为预览模式，登录后可加载真实学期。")
            return
        }
        uiState.value = uiState.value.copy(loading = true, currentTerm = term, status = "正在切换学期...")
        runCatching {
            val weeks = adapter.fetchWeeks(auth, term)
            val currentWeek = findCurrentWeek(auth, term, weeks)
            val schedule = adapter.fetchWeekSchedule(auth, term, currentWeek)
            val currentDate = resolveCurrentDate(schedule)
            uiState.value = uiState.value.copy(
                loading = false,
                authExpired = false,
                weeks = if (weeks.isEmpty()) uiState.value.weeks else weeks,
                currentWeek = currentWeek,
                weekSchedule = schedule,
                selectedDate = currentDate,
                selectedDateCourses = adapter.fetchDaySchedule(auth, currentDate).ifEmpty {
                    schedule.courses.filter { it.dayOfWeek == resolveCurrentWeekday(schedule, currentDate) }
                },
                status = "已切换到 ${term.name}。",
            )
        }.onFailure {
            uiState.value = uiState.value.copy(
                loading = false,
                authExpired = isAuthExpired(it),
                status = it.message ?: "学期切换失败。",
            )
        }
    }

    override suspend fun selectWeek(week: AcademicWeek) {
        val auth = session ?: run {
            uiState.value = uiState.value.copy(currentWeek = week, status = "当前为预览模式，登录后可加载真实周课表。")
            return
        }
        uiState.value = uiState.value.copy(loading = true, currentWeek = week, status = "正在加载 ${week.title}...")
        runCatching {
            val schedule = adapter.fetchWeekSchedule(auth, uiState.value.currentTerm, week)
            val currentDate = resolveCurrentDate(schedule)
            uiState.value = uiState.value.copy(
                loading = false,
                authExpired = false,
                currentWeek = week,
                weekSchedule = schedule,
                selectedDate = currentDate,
                selectedDateCourses = adapter.fetchDaySchedule(auth, currentDate).ifEmpty {
                    schedule.courses.filter { it.dayOfWeek == resolveCurrentWeekday(schedule, currentDate) }
                },
                status = "已加载 ${week.title} 课表。",
            )
        }.onFailure {
            uiState.value = uiState.value.copy(
                loading = false,
                authExpired = isAuthExpired(it),
                status = it.message ?: "周课表加载失败。",
            )
        }
    }

    /**
     * 后台缓存指定周课表：只写入 SharedPreferences 缓存，不修改当前 uiState。
     * 用于登录后预取全学期课表，不阻塞首屏、不改变用户当前浏览周。
     */
    suspend fun cacheWeekInBackground(
        week: AcademicWeek,
        term: AcademicTerm,
        prefs: android.content.SharedPreferences,
    ) {
        val auth = session ?: return
        runCatching {
            val schedule = adapter.fetchWeekSchedule(auth, term, week)
            com.poxiao.app.ui.saveCachedScheduleWeek(prefs, term, week, schedule)
        }
        // 失败时静默忽略，不污染已有缓存
    }

    override suspend fun selectDate(date: String) {
        val auth = session ?: return
        runCatching {
            val courses = adapter.fetchDaySchedule(auth, date)
            uiState.value = uiState.value.copy(
                selectedDate = date,
                authExpired = false,
                selectedDateCourses = courses.ifEmpty {
                    val fallbackDay = resolveCurrentWeekday(uiState.value.weekSchedule, date)
                    uiState.value.weekSchedule.courses.filter { it.dayOfWeek == fallbackDay }
                },
            )
        }.onFailure {
            uiState.value = uiState.value.copy(
                authExpired = isAuthExpired(it),
                status = it.message ?: "日课表加载失败。",
            )
        }
    }

    override suspend fun syncToCloud() {
        // 当前实现暂不支持云端同步
    }

    override suspend fun importFromCloud() {
        // 当前实现暂不支持云端导入
    }

    private fun filterTerms(terms: List<AcademicTerm>, studentId: String): List<AcademicTerm> {
        val enrollmentYear = studentId.take(4).toIntOrNull() ?: return terms
        val filtered = terms.filter { term ->
            term.year.take(4).toIntOrNull()?.let { it >= enrollmentYear } ?: true
        }
        return filtered.ifEmpty { terms }
    }

    private suspend fun findCurrentWeek(auth: AcademicAuthSession, term: AcademicTerm, weeks: List<AcademicWeek>): AcademicWeek {
        val today = LocalDate.now().toString()
        weeks.forEach { week ->
            val schedule = adapter.fetchWeekSchedule(auth, term, week)
            if (schedule.days.any { it.fullDate == today }) return week
        }
        return weeks.firstOrNull() ?: AcademicSchedulePreview.weeks.first()
    }

    private fun resolveCurrentDate(schedule: AcademicWeekSchedule): String {
        val today = LocalDate.now().toString()
        return schedule.days.firstOrNull { it.fullDate == today }?.fullDate
            ?: schedule.days.firstOrNull()?.fullDate
            ?: today
    }

    private fun resolveCurrentWeekday(schedule: AcademicWeekSchedule, date: String): Int {
        return schedule.days.firstOrNull { it.fullDate == date }?.weekDay
            ?: schedule.days.firstOrNull()?.weekDay
            ?: 1
    }

    private fun isAuthExpired(error: Throwable): Boolean {
        val message = error.message.orEmpty().lowercase()
        return listOf("401", "403", "token", "expired", "session", "login", "auth", "认证", "登录", "会话").any {
            message.contains(it)
        }
    }
}
