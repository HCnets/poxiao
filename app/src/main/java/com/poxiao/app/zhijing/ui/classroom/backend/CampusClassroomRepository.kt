package com.poxiao.app.zhijing.ui.classroom.backend

import android.content.Context
import com.poxiao.app.classroom.ClassroomApiClient
import com.poxiao.app.classroom.ClassroomJson
import com.poxiao.app.classroom.ClassroomJsonObject
import com.poxiao.app.classroom.ClassroomSession
import com.poxiao.app.classroom.ClassroomUser
import com.poxiao.app.classroom.QaAnswer
import com.poxiao.app.classroom.QaFeed
import com.poxiao.app.classroom.QaQuestion
import com.poxiao.app.classroom.WeeklyReport
import com.poxiao.app.zhijing.ui.classroom.ClassCommunityData
import com.poxiao.app.zhijing.ui.classroom.ClassFeedEvent
import com.poxiao.app.zhijing.ui.classroom.ClassFeedType
import com.poxiao.app.zhijing.ui.classroom.ClassMember
import com.poxiao.app.zhijing.ui.classroom.ClassTask
import com.poxiao.app.zhijing.ui.classroom.TeacherClassData
import com.poxiao.app.zhijing.ui.classroom.TeacherHandleStatus
import com.poxiao.app.zhijing.ui.classroom.TeacherRisk
import com.poxiao.app.zhijing.ui.classroom.TeacherStudent
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.roundToInt

internal class NoClassroomException(val teacher: Boolean) :
    IllegalStateException(if (teacher) "当前教师账号还没有创建班级" else "当前账号还没有加入班级")

data class StoredClassroomSession(
    val baseUrl: String,
    val session: ClassroomSession,
)

internal class CampusClassroomSessionStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("campus_classroom_session", Context.MODE_PRIVATE)

    fun load(): StoredClassroomSession? {
        val token = prefs.getString("token", null)?.takeIf { it.isNotBlank() } ?: return null
        val baseUrl = prefs.getString("base_url", null)?.takeIf { it.isNotBlank() } ?: return null
        val role = prefs.getString("role", null)?.takeIf { it.isNotBlank() } ?: return null
        val user = ClassroomUser(
            id = prefs.getLong("user_id", 0L),
            role = role,
            displayName = prefs.getString("display_name", "").orEmpty(),
            tenantName = prefs.getString("tenant_name", null),
        )
        return StoredClassroomSession(
            baseUrl = baseUrl,
            session = ClassroomSession(
                token = token,
                expiresAt = prefs.getString("expires_at", "").orEmpty(),
                user = user,
            ),
        )
    }

    fun save(baseUrl: String, session: ClassroomSession) {
        prefs.edit()
            .putString("token", session.token)
            .putString("base_url", baseUrl)
            .putString("expires_at", session.expiresAt)
            .putString("role", session.user.role)
            .putLong("user_id", session.user.id)
            .putString("display_name", session.user.displayName)
            .putString("tenant_name", session.user.tenantName)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}

/**
 * 把后端 D4 接口映射成现有班级/教师页面模型。
 *
 * 页面只读这里的结果；网络与 JSON 解析不进入 Compose。
 */
internal class CampusClassroomRepository(
    private val client: ClassroomApiClient,
    private val session: ClassroomSession,
) {
    val isTeacher: Boolean get() = session.user.isTeacher

    suspend fun loadStudentData(): Result<ClassCommunityData> = runCatching {
        val classSummary = client.listClasses().firstOrNull()
            ?: throw NoClassroomException(teacher = false)
        val classId = classSummary.id
        val ranking = client.ranking(classId, "week")
        val allRanking = client.ranking(classId, "all")
        val taskList = client.tasks(classId)
        val coStudy = client.coStudy(classId)
        val posts = runCatching { client.listPosts(classId) }.getOrDefault(emptyList())
        val feed = runCatching { client.feed(classId) }.getOrNull()
        val members = ranking.array("members")?.items.orEmpty().mapNotNull { item ->
            val obj = item as? ClassroomJsonObject ?: return@mapNotNull null
            ClassMember(
                name = obj.stringOrEmpty("display_name"),
                minutes = obj.int("minutes") ?: 0,
                completionPercent = obj.int("completion_percent") ?: 0,
                isMe = obj.boolean("is_me") == true,
            )
        }
        val me = members.firstOrNull { it.isMe }
        val allMembers = allRanking.array("members")?.items.orEmpty().mapNotNull { item ->
            val obj = item as? ClassroomJsonObject ?: return@mapNotNull null
            ClassMember(
                name = obj.stringOrEmpty("display_name"),
                minutes = obj.int("minutes") ?: 0,
                completionPercent = obj.int("completion_percent") ?: 0,
                isMe = obj.boolean("is_me") == true,
            )
        }
        val allMe = allMembers.firstOrNull { it.isMe }
        val taskObj = taskList.array("tasks")?.items
            ?.mapNotNull { it as? ClassroomJsonObject }
            ?.firstOrNull { it.string("status") == "active" }
            ?: taskList.array("tasks")?.items?.firstOrNull() as? ClassroomJsonObject
        val goal = coStudy.currentGoal
        val announcement = posts.firstOrNull { it.kind == "announcement" } ?: posts.firstOrNull()
        val feedEvents = feed?.array("items")?.items.orEmpty().mapNotNull { item ->
            val obj = item as? ClassroomJsonObject ?: return@mapNotNull null
            ClassFeedEvent(
                name = obj.stringOrEmpty("name"),
                action = obj.stringOrEmpty("action"),
                target = obj.stringOrEmpty("target"),
                course = obj.stringOrEmpty("course"),
                time = obj.stringOrEmpty("time"),
                likes = obj.int("likes") ?: 0,
                comments = obj.int("comments") ?: 0,
                type = when (obj.string("type")) {
                    "wrong" -> ClassFeedType.Wrong
                    "note" -> ClassFeedType.Note
                    "streak" -> ClassFeedType.Streak
                    else -> ClassFeedType.Task
                },
            )
        }
        ClassCommunityData(
            classId = classId,
            name = classSummary.name,
            memberCount = classSummary.memberCount,
            announcement = announcement?.body?.ifBlank { announcement.title }.orEmpty().ifBlank { "暂无班级公告" },
            announcementDate = announcement?.createdAt?.take(10)?.let { formatMonthDay(it) }.orEmpty(),
            goalPercent = if ((taskObj?.int("total_count") ?: 0) > 0) {
                ((taskObj?.int("joined_count") ?: 0) * 100.0 / (taskObj?.int("total_count") ?: 1)).roundToInt()
            } else {
                goal?.percent?.roundToInt() ?: 0
            },
            goalDone = taskObj?.int("joined_count") ?: goal?.totalProgress ?: 0,
            goalTotal = taskObj?.int("total_count") ?: goal?.targetValue ?: 0,
            myRank = ranking.int("my_rank") ?: 0,
            myMinutes = me?.minutes ?: 0,
            myCompletion = me?.completionPercent ?: 0,
            weeklyUp = 0,
            members = members.take(12),
            allMembers = allMembers,
            allMyRank = allRanking.int("my_rank") ?: 0,
            allMyMinutes = allMe?.minutes ?: 0,
            allMyCompletion = allMe?.completionPercent ?: 0,
            feed = feedEvents,
            task = taskObj?.toClassTask() ?: ClassCommunityData.demo().task,
        )
    }

    suspend fun loadTeacherData(): Result<TeacherClassData> = runCatching {
        val classSummary = client.listClasses().firstOrNull()
            ?: throw NoClassroomException(teacher = true)
        val classId = classSummary.id
        val dashboard = client.dashboard(classId)
        val warnings = client.warnings(classId)
        val warningItems = warnings.array("students")?.items.orEmpty().mapNotNull { item ->
            val obj = item as? ClassroomJsonObject ?: return@mapNotNull null
            TeacherStudent(
                name = obj.stringOrEmpty("display_name"),
                numericId = obj.int("student_id")?.toLong() ?: 0L,
                studentId = obj.int("student_id")?.let { "2024" + it.toString().padStart(6, '0') } ?: "—",
                risk = when (obj.string("risk")) {
                    "high" -> TeacherRisk.High
                    "medium" -> TeacherRisk.Medium
                    else -> TeacherRisk.Low
                },
                reason = obj.stringOrEmpty("reason"),
                lastActive = relativeDay(obj.string("last_active")),
                mastery = obj.int("mastery") ?: 0,
                status = when (obj.string("status")) {
                    "reminded" -> TeacherHandleStatus.Reminded
                    "handled" -> TeacherHandleStatus.Handled
                    "none" -> TeacherHandleStatus.None
                    else -> TeacherHandleStatus.Pending
                },
                weekHours = ((obj.int("week_minutes") ?: 0) / 60f).roundToInt(),
                wrongCount = obj.int("wrong_count") ?: 0,
                completion = obj.int("completion") ?: 0,
                weakPoints = obj.array("weak_points")?.items.orEmpty().mapNotNull { weak ->
                    (weak as? ClassroomJsonObject)?.let {
                        it.stringOrEmpty("name") to (it.int("mastery") ?: 0)
                    }
                },
                activities = obj.array("activities")?.items.orEmpty().mapNotNull { activity ->
                    (activity as? ClassroomJsonObject)?.let {
                        Triple(
                            it.stringOrEmpty("text"),
                            it.stringOrEmpty("time"),
                            it.stringOrEmpty("kind"),
                        )
                    }
                },
                trend = obj.array("trend")?.items.orEmpty().mapNotNull { point ->
                    (point as? ClassroomJsonObject)?.int("value")?.toFloat()
                },
                trend30 = obj.array("trend30")?.items.orEmpty().mapNotNull { point ->
                    (point as? ClassroomJsonObject)?.int("value")?.toFloat()
                },
                trend90 = obj.array("trend90")?.items.orEmpty().mapNotNull { point ->
                    (point as? ClassroomJsonObject)?.int("value")?.toFloat()
                },
            )
        }
        val trend = dashboard.array("trend")?.items.orEmpty().mapNotNull { item ->
            (item as? ClassroomJsonObject)?.int("value")?.toFloat()
        }
        val trend30 = dashboard.array("trend30")?.items.orEmpty().mapNotNull { item ->
            (item as? ClassroomJsonObject)?.int("value")?.toFloat()
        }
        val trendLabels = dashboard.array("trend")?.items.orEmpty().mapNotNull { item ->
            (item as? ClassroomJsonObject)?.string("label")
        }
        val recent = dashboard.array("recent_submissions")?.items.orEmpty().mapNotNull { item ->
            val obj = item as? ClassroomJsonObject ?: return@mapNotNull null
            Triple(
                obj.stringOrEmpty("name"),
                obj.stringOrEmpty("title"),
                obj.stringOrEmpty("time"),
            )
        }
        TeacherClassData(
            classId = classId,
            teacherName = dashboard.stringOrEmpty("teacher_name"),
            college = dashboard.stringOrEmpty("college"),
            className = dashboard.stringOrEmpty("class_name"),
            studentCount = dashboard.int("student_count") ?: classSummary.memberCount,
            activeToday = dashboard.int("active_today") ?: 0,
            activeRate = dashboard.double("active_rate")?.toFloat() ?: 0f,
            mastery = dashboard.int("mastery") ?: 0,
            warningCount = dashboard.int("warning_count") ?: 0,
            highRiskCount = warnings.int("high") ?: 0,
            mediumRiskCount = warnings.int("medium") ?: 0,
            lowRiskCount = warnings.int("low") ?: 0,
            trend = trend,
            trend30 = trend30.ifEmpty { trend },
            trendLabels = trendLabels,
            recentSubmissions = recent,
            announcement = dashboard.stringOrEmpty("announcement"),
            announcementDate = dashboard.stringOrEmpty("announcement_date"),
            students = warningItems,
        )
    }

    suspend fun joinTask(classId: Long, taskId: Long): Result<Unit> = runCatching {
        client.joinTask(classId, taskId)
    }

    suspend fun leaveTask(classId: Long, taskId: Long): Result<Unit> = runCatching {
        client.leaveTask(classId, taskId)
    }

    suspend fun createTask(
        classId: Long,
        title: String,
        description: String,
        taskType: String,
        targetValue: Int,
        targetUnit: String,
        deadline: String,
        points: Int,
    ): Result<Unit> = runCatching {
        client.createTask(classId, title, description, taskType, targetValue, targetUnit, deadline, points)
    }

    suspend fun warn(classId: Long, studentId: Long, statusValue: String): Result<Unit> = runCatching {
        client.warningAction(classId, studentId, statusValue)
    }

    suspend fun warnBatch(classId: Long, studentIds: List<Long>, statusValue: String): Result<Unit> = runCatching {
        client.warningBatchAction(classId, studentIds, statusValue)
    }

    suspend fun loadQaFeed(classId: Long): Result<QaFeed> = runCatching {
        client.listQuestions(classId)
    }

    suspend fun askQuestion(classId: Long, body: String): Result<QaQuestion> = runCatching {
        client.askQuestion(classId, body)
    }

    suspend fun answerQuestion(classId: Long, questionId: Long, body: String): Result<QaAnswer> = runCatching {
        client.answerQuestion(classId, questionId, body)
    }

    suspend fun loadWeeklyReport(classId: Long, weekStart: String): Result<WeeklyReport> = runCatching {
        client.weeklyReport(classId, weekStart)
    }

    fun signOut() = client.signOut()
}

private fun ClassroomJsonObject.toClassTask(): ClassTask {
    val joinedCount = int("joined_count") ?: 0
    val totalCount = int("total_count") ?: 0
    val overallDone = int("overall_done") ?: 0
    val overallTotal = int("overall_total") ?: 0
    return ClassTask(
        id = long("id") ?: 0L,
        classId = long("class_id") ?: 0L,
        title = stringOrEmpty("title"),
        dateRange = stringOrEmpty("deadline") + " 截止",
        progress = "已完成 $joinedCount / $totalCount 人",
        status = if (string("status") == "active") "进行中" else "已结束",
        initiator = "老师",
        description = stringOrEmpty("description"),
        joinedCount = joinedCount,
        totalCount = totalCount,
        overallDone = overallDone,
        overallTotal = overallTotal,
        daysLeft = int("days_left") ?: 0,
        myDone = int("my_done") ?: 0,
        myTotal = int("my_total") ?: 0,
        rules = stringList("rules"),
        points = int("points") ?: 0,
        joined = boolean("joined") == true,
    )
}

private fun formatMonthDay(raw: String): String =
    runCatching {
        LocalDate.parse(raw).format(DateTimeFormatter.ofPattern("M月d日"))
    }.getOrDefault(raw)

private fun relativeDay(raw: String?): String {
    if (raw.isNullOrBlank()) return "暂无"
    val day = runCatching { LocalDate.parse(raw.take(10)) }.getOrNull() ?: return raw
    val today = LocalDate.now()
    val days = java.time.temporal.ChronoUnit.DAYS.between(day, today).toInt()
    return when {
        days <= 0 -> "今天"
        days == 1 -> "昨天"
        days < 7 -> "${days}天前"
        else -> day.format(DateTimeFormatter.ofPattern("M月d日"))
    }
}
