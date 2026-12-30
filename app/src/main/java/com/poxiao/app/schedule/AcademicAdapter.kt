package com.poxiao.app.schedule

import java.time.LocalDate

/**
 * 多校教务兼容层的统一协议。
 *
 * 页面和计划看板只依赖通用模型；学校差异留在具体 adapter 中。
 */
interface AcademicAdapter {
    val id: String
    val displayName: String
    val capabilities: AcademicCapabilities

    suspend fun login(studentId: String, password: String): AcademicAuthSession
    suspend fun fetchTerms(session: AcademicAuthSession): List<AcademicTerm>
    suspend fun fetchWeeks(session: AcademicAuthSession, term: AcademicTerm): List<AcademicWeek>
    suspend fun fetchWeekSchedule(
        session: AcademicAuthSession,
        term: AcademicTerm,
        week: AcademicWeek,
    ): AcademicWeekSchedule

    suspend fun fetchDaySchedule(
        session: AcademicAuthSession,
        date: String,
    ): List<AcademicCourseBlock>

    fun logout()
}

data class AcademicCapabilities(
    val schedule: Boolean = true,
    val grades: Boolean = false,
    val exams: Boolean = false,
    val emptyClassrooms: Boolean = false,
    val manualImport: Boolean = false,
)

/** 现有本校本科教务网关的适配器包装，保持原有登录和课表行为不变。 */
class UndergraduateAcademicAdapter(
    private val gateway: AcademicScheduleGateway = AcademicScheduleGatewayImpl(),
) : AcademicAdapter {
    override val id: String = "undergraduate"
    override val displayName: String = "本科教务"
    override val capabilities = AcademicCapabilities(schedule = true)

    override suspend fun login(studentId: String, password: String): AcademicAuthSession =
        gateway.login(studentId, password)

    override suspend fun fetchTerms(session: AcademicAuthSession): List<AcademicTerm> =
        gateway.fetchTerms(session)

    override suspend fun fetchWeeks(
        session: AcademicAuthSession,
        term: AcademicTerm,
    ): List<AcademicWeek> = gateway.fetchWeeks(session, term)

    override suspend fun fetchWeekSchedule(
        session: AcademicAuthSession,
        term: AcademicTerm,
        week: AcademicWeek,
    ): AcademicWeekSchedule = gateway.fetchWeekSchedule(session, term, week)

    override suspend fun fetchDaySchedule(
        session: AcademicAuthSession,
        date: String,
    ): List<AcademicCourseBlock> = gateway.fetchDaySchedule(session, date)

    override fun logout() = Unit
}

/**
 * 手动导入/本地课表适配器。
 *
 * 无教务账号时也能把一份 [AcademicWeekSchedule] 交给计划看板；
 * 导入数据只存在内存或本地缓存，不发起网络请求。
 */
class ManualAcademicAdapter(
    initial: AcademicWeekSchedule = AcademicSchedulePreview.schedule,
) : AcademicAdapter {
    override val id: String = "manual"
    override val displayName: String = "手动导入课表"
    override val capabilities = AcademicCapabilities(
        schedule = true,
        manualImport = true,
    )

    private var schedule: AcademicWeekSchedule = initial

    fun importSchedule(next: AcademicWeekSchedule) {
        schedule = next
    }

    override suspend fun login(studentId: String, password: String): AcademicAuthSession =
        AcademicAuthSession(studentId = studentId.ifBlank { "manual" })

    override suspend fun fetchTerms(session: AcademicAuthSession): List<AcademicTerm> =
        listOf(schedule.term)

    override suspend fun fetchWeeks(
        session: AcademicAuthSession,
        term: AcademicTerm,
    ): List<AcademicWeek> = listOf(schedule.week)

    override suspend fun fetchWeekSchedule(
        session: AcademicAuthSession,
        term: AcademicTerm,
        week: AcademicWeek,
    ): AcademicWeekSchedule = schedule

    override suspend fun fetchDaySchedule(
        session: AcademicAuthSession,
        date: String,
    ): List<AcademicCourseBlock> {
        val weekday = runCatching { LocalDate.parse(date).dayOfWeek.value }.getOrNull()
            ?: return emptyList()
        return schedule.courses.filter { it.dayOfWeek == weekday }
    }

    override fun logout() = Unit
}

/** 当前可选适配器。默认仍是本科教务，手动导入作为无登录回退。 */
object AcademicAdapterRegistry {
    private val adapters: LinkedHashMap<String, AcademicAdapter> = linkedMapOf(
        "undergraduate" to UndergraduateAcademicAdapter(),
        "manual" to ManualAcademicAdapter(),
    )
    private var currentId: String = "undergraduate"

    fun all(): List<AcademicAdapter> = adapters.values.toList()

    fun current(): AcademicAdapter = adapters[currentId] ?: adapters.getValue("undergraduate")

    fun currentId(): String = currentId

    fun select(id: String): Boolean {
        if (!adapters.containsKey(id)) return false
        adapters[currentId]?.logout()
        currentId = id
        return true
    }
}
