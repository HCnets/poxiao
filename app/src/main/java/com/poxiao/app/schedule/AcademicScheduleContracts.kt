package com.poxiao.app.schedule

import com.poxiao.app.data.FeedCard

data class AcademicAuthSession(
    val accessToken: String = "",
    val refreshToken: String = "",
    val routeCookie: String = "",
    val jsessionId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentType: String = "1",
)

data class AcademicTerm(
    val year: String,
    val term: String,
    val name: String,
    val isCurrent: Boolean,
)

data class AcademicWeek(
    val index: Int,
    val title: String,
)

data class AcademicWeekDay(
    val weekDay: Int,
    val label: String,
    val date: String,
    val fullDate: String = "",
)

data class AcademicTimeSlot(
    val majorIndex: Int,
    val label: String,
    val timeRange: String,
    val startSection: Int,
    val endSection: Int,
)

data class AcademicCourseBlock(
    val courseName: String,
    val classroom: String,
    val teacher: String,
    val dayOfWeek: Int,
    val majorIndex: Int,
    val accent: Long,
)

data class AcademicWeekSchedule(
    val term: AcademicTerm,
    val week: AcademicWeek,
    val days: List<AcademicWeekDay>,
    val timeSlots: List<AcademicTimeSlot>,
    val courses: List<AcademicCourseBlock>,
)

interface AcademicScheduleGateway {
    suspend fun initializeRoute()
    suspend fun fetchRsaKey()
    suspend fun login(studentId: String, password: String): AcademicAuthSession
    suspend fun fetchTerms(session: AcademicAuthSession): List<AcademicTerm>
    suspend fun fetchWeeks(session: AcademicAuthSession, term: AcademicTerm): List<AcademicWeek>
    suspend fun fetchDaySchedule(session: AcademicAuthSession, date: String): List<AcademicCourseBlock>
    suspend fun fetchWeekSchedule(session: AcademicAuthSession, term: AcademicTerm, week: AcademicWeek): AcademicWeekSchedule
    suspend fun fetchGrades(session: AcademicAuthSession, term: AcademicTerm): List<FeedCard>
    suspend fun fetchTeachingBuildings(session: AcademicAuthSession): List<FeedCard>
    suspend fun fetchEmptyClassrooms(session: AcademicAuthSession, date: String, buildingId: String): List<FeedCard>
}

object AcademicApiGuide {
    const val BaseUrl = "https://mjw.hitsz.edu.cn/incoSpringBoot"
    const val InitRoute = "/component/queryApplicationSetting/rsa"
    const val FetchRsa = "/c_raskey"
    const val LdapLogin = "/authentication/ldap"
    const val QueryTerms = "/app/commapp/queryxnxqlist"
    const val QueryWeeks = "/app/commapp/queryzclistbyxnxq"
    const val QueryWeekMatrix = "/app/Kbcx/query"
    const val QueryDayCourses = "/app/kbrcbyapp/querykbrcbyday"
    const val QuerySelectedCourses = "/app/Xsxk/queryYxkc?_lang=zh_CN"
    const val QueryGrades = "/app/cjgl/xscjList?_lang=zh_CN"
    const val QueryBuildings = "/app/commapp/queryjxllist"
    const val QueryEmptyClassrooms = "/app/kbrcbyapp/querycdzyxx"
}

object AcademicSchedulePreview {
    val currentTerm = AcademicTerm("2025-2026", "2", "2026 春季", true)
    val terms = listOf(
        currentTerm,
        AcademicTerm("2025-2026", "1", "2025 秋季", false),
        AcademicTerm("2024-2025", "3", "2025 夏季", false),
    )
    val weeks = (1..18).map { AcademicWeek(it, "第 ${it} 周") }
    val schedule = AcademicWeekSchedule(
        term = currentTerm,
        week = weeks.first(),
        days = listOf(
            AcademicWeekDay(1, "周一", "03-09", "2026-03-09"),
            AcademicWeekDay(2, "周二", "03-10", "2026-03-10"),
            AcademicWeekDay(3, "周三", "03-11", "2026-03-11"),
            AcademicWeekDay(4, "周四", "03-12", "2026-03-12"),
            AcademicWeekDay(5, "周五", "03-13", "2026-03-13"),
            AcademicWeekDay(6, "周六", "03-14", "2026-03-14"),
            AcademicWeekDay(7, "周日", "03-15", "2026-03-15"),
        ),
        timeSlots = listOf(
            AcademicTimeSlot(1, "第 1-2 节", "08:30 - 10:15", 1, 2),
            AcademicTimeSlot(2, "第 3-4 节", "10:30 - 12:15", 3, 4),
            AcademicTimeSlot(3, "第 5-6 节", "14:00 - 15:45", 5, 6),
            AcademicTimeSlot(4, "第 7-8 节", "16:00 - 17:45", 7, 8),
            AcademicTimeSlot(5, "第 9-10 节", "18:45 - 20:30", 9, 10),
        ),
        courses = listOf(
            AcademicCourseBlock("机器学习", "A309", "陈老师", 1, 3, 0xFF7FAF74),
            AcademicCourseBlock("交互设计", "T2102", "林老师", 2, 1, 0xFFC6A45A),
            AcademicCourseBlock("设计史论", "A106", "顾老师", 3, 2, 0xFF5E9D7A),
            AcademicCourseBlock("算法设计", "B201", "周老师", 4, 3, 0xFF4E8B68),
            AcademicCourseBlock("学术英语", "T3203", "刘老师", 5, 1, 0xFF8EB76D),
        ),
    )
}
