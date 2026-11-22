package com.poxiao.app.classroom

/** 登录用户。刻意不携带邮箱：课堂功能不需要，也不在端侧保存。 */
data class ClassroomUser(
    val id: Long,
    val role: String,
    val displayName: String,
    val tenantName: String?,
) {
    val isTeacher: Boolean get() = role == "teacher"
    val isStudent: Boolean get() = role == "student"
}

data class ClassroomSession(
    val token: String,
    val expiresAt: String,
    val user: ClassroomUser,
)

data class ClassroomSummary(
    val id: Long,
    val name: String,
    val joinCode: String?,
    val memberCount: Int,
    val teacherName: String?,
    val createdAt: String,
)

data class CoStudyGoal(
    val id: Long,
    val title: String,
    val goalType: String,
    val targetValue: Int,
    val periodStart: String,
    val periodEnd: String,
    val totalProgress: Int,
    val participants: Int,
    val optedOutCount: Int,
    val percent: Double,
    val remaining: Int,
    val daysLeft: Int,
    val state: String,
    val optedOutByMe: Boolean,
    val privacyNote: String,
) {
    val isMinutes: Boolean get() = goalType == "minutes"
    val unitLabel: String get() = if (isMinutes) "分钟" else "次"
    val progressFraction: Float get() = (percent / 100.0).coerceIn(0.0, 1.0).toFloat()
}

data class CoStudyOverview(
    val classId: Long,
    val goals: List<CoStudyGoal>,
    val privacyNote: String,
) {
    val currentGoal: CoStudyGoal?
        get() = goals.firstOrNull { it.state == "active" } ?: goals.firstOrNull()
}

data class QaAnswer(
    val id: Long,
    val alias: String,
    val body: String,
    val createdAt: String,
)

data class QaQuestion(
    val id: Long,
    val alias: String,
    val body: String,
    val createdAt: String,
    val answers: List<QaAnswer>,
)

data class QaFeed(
    val classId: Long,
    val questions: List<QaQuestion>,
    val privacyNote: String,
)

data class ClassroomPost(
    val id: Long,
    val classId: Long,
    val kind: String,
    val title: String,
    val body: String,
    val dueDate: String?,
    val createdAt: String,
) {
    val kindLabel: String get() = if (kind == "assignment") "作业" else "通知"
}

data class WeeklyDailyPoint(
    val date: String,
    val minutes: Int,
    val activeStudents: Int,
)

data class WeeklyStudentRow(
    val displayName: String,
    val minutes: Int,
    val cardsReviewed: Int,
    val correctCount: Int,
    val accuracy: Double,
    val activeDays: Int,
)

data class WeeklyReport(
    val classId: Long,
    val className: String,
    val weekStart: String,
    val weekEnd: String,
    val totalStudents: Int,
    val activeStudents: Int,
    val totalMinutes: Int,
    val avgMinutesPerActiveStudent: Double,
    val cardsReviewed: Int,
    val correctCount: Int,
    val reviewAccuracy: Double,
    val daily: List<WeeklyDailyPoint>,
    val students: List<WeeklyStudentRow>,
    val suppressed: Boolean,
    val reason: String?,
) {
    val activeRate: Float
        get() = if (totalStudents <= 0) 0f else (activeStudents.toFloat() / totalStudents).coerceIn(0f, 1f)
}

class ClassroomDataException(message: String) : IllegalArgumentException(message)

/**
 * 把后端 JSON 映射成不可变的 UI 模型。
 *
 * 映射层只读取白名单字段；即使后端多返回邮箱或内部 ID，也不会进入端侧模型。
 */
object ClassroomMappings {

    fun parseSession(text: String): ClassroomSession =
        parseSession(ClassroomJson.parse(text))

    fun parseSession(value: ClassroomJsonValue): ClassroomSession {
        val root = value.objectOrThrow("登录响应")
        val user = root.obj("user")?.let(::parseUser)
            ?: throw ClassroomDataException("登录响应缺少 user")
        return ClassroomSession(
            token = root.requiredString("token"),
            expiresAt = root.stringOrEmpty("expires_at"),
            user = user,
        )
    }

    fun parseUser(value: ClassroomJsonValue): ClassroomUser {
        val root = value.objectOrThrow("用户信息")
        return ClassroomUser(
            id = root.requiredLong("id"),
            role = root.requiredString("role"),
            displayName = root.requiredString("display_name"),
            tenantName = root.string("tenant_name"),
        )
    }

    fun parseClassList(text: String): List<ClassroomSummary> =
        parseClassList(ClassroomJson.parse(text))

    fun parseClassList(value: ClassroomJsonValue): List<ClassroomSummary> {
        val array = value as? ClassroomJsonArray
            ?: throw ClassroomDataException("班级列表格式不正确")
        return array.items.map(::parseClassSummary)
    }

    fun parseClassSummary(text: String): ClassroomSummary =
        parseClassSummary(ClassroomJson.parse(text))

    fun parseClassSummary(value: ClassroomJsonValue): ClassroomSummary {
        val root = value.objectOrThrow("班级信息")
        return ClassroomSummary(
            id = root.requiredLong("id"),
            name = root.requiredString("name"),
            joinCode = root.string("join_code"),
            memberCount = root.int("member_count") ?: 0,
            teacherName = root.string("teacher_name"),
            createdAt = root.stringOrEmpty("created_at"),
        )
    }

    fun parseCoStudy(text: String): CoStudyOverview =
        parseCoStudy(ClassroomJson.parse(text))

    fun parseCoStudy(value: ClassroomJsonValue): CoStudyOverview {
        val root = value.objectOrThrow("共学进度")
        return CoStudyOverview(
            classId = root.requiredLong("class_id"),
            goals = root.array("goals")?.items?.map(::parseCoStudyGoal).orEmpty(),
            privacyNote = root.stringOrEmpty("privacy_note"),
        )
    }

    fun parseCoStudyGoal(text: String): CoStudyGoal =
        parseCoStudyGoal(ClassroomJson.parse(text))

    fun parseCoStudyGoal(value: ClassroomJsonValue): CoStudyGoal {
        val root = value.objectOrThrow("共学目标")
        return CoStudyGoal(
            id = root.requiredLong("id"),
            title = root.requiredString("title"),
            goalType = root.stringOrEmpty("goal_type").ifBlank { "minutes" },
            targetValue = root.int("target_value") ?: 0,
            periodStart = root.stringOrEmpty("period_start"),
            periodEnd = root.stringOrEmpty("period_end"),
            totalProgress = root.int("total_progress") ?: 0,
            participants = root.int("participants") ?: 0,
            optedOutCount = root.int("opted_out_count") ?: 0,
            percent = root.double("percent") ?: 0.0,
            remaining = root.int("remaining") ?: 0,
            daysLeft = root.int("days_left") ?: 0,
            state = root.stringOrEmpty("state").ifBlank { "active" },
            optedOutByMe = root.boolean("opted_out_by_me") ?: false,
            privacyNote = root.stringOrEmpty("privacy_note"),
        )
    }

    fun parseQaFeed(text: String): QaFeed = parseQaFeed(ClassroomJson.parse(text))

    fun parseQaFeed(value: ClassroomJsonValue): QaFeed {
        val root = value.objectOrThrow("匿名问答")
        return QaFeed(
            classId = root.requiredLong("class_id"),
            questions = root.array("questions")?.items?.map(::parseQuestion).orEmpty(),
            privacyNote = root.stringOrEmpty("privacy_note"),
        )
    }

    fun parseQuestion(text: String): QaQuestion =
        parseQuestion(ClassroomJson.parse(text))

    fun parseQuestion(value: ClassroomJsonValue): QaQuestion {
        val root = value.objectOrThrow("问题")
        return QaQuestion(
            id = root.requiredLong("id"),
            alias = root.requiredString("alias"),
            body = root.requiredString("body"),
            createdAt = root.stringOrEmpty("created_at"),
            answers = root.array("answers")?.items?.map(::parseAnswer).orEmpty(),
        )
    }

    fun parseAnswer(text: String): QaAnswer =
        parseAnswer(ClassroomJson.parse(text))

    fun parseAnswer(value: ClassroomJsonValue): QaAnswer {
        val root = value.objectOrThrow("回答")
        return QaAnswer(
            id = root.requiredLong("id"),
            alias = root.requiredString("alias"),
            body = root.requiredString("body"),
            createdAt = root.stringOrEmpty("created_at"),
        )
    }

    fun parsePosts(text: String): List<ClassroomPost> =
        parsePosts(ClassroomJson.parse(text))

    fun parsePosts(value: ClassroomJsonValue): List<ClassroomPost> {
        val array = value as? ClassroomJsonArray
            ?: throw ClassroomDataException("通知列表格式不正确")
        return array.items.map(::parsePost)
    }

    fun parsePost(value: ClassroomJsonValue): ClassroomPost {
        val root = value.objectOrThrow("通知")
        return ClassroomPost(
            id = root.requiredLong("id"),
            classId = root.requiredLong("class_id"),
            kind = root.stringOrEmpty("kind").ifBlank { "announcement" },
            title = root.requiredString("title"),
            body = root.stringOrEmpty("body"),
            dueDate = root.string("due_date"),
            createdAt = root.stringOrEmpty("created_at"),
        )
    }

    fun parseWeeklyReport(text: String): WeeklyReport =
        parseWeeklyReport(ClassroomJson.parse(text))

    fun parseWeeklyReport(value: ClassroomJsonValue): WeeklyReport {
        val root = value.objectOrThrow("周报")
        return WeeklyReport(
            classId = root.requiredLong("class_id"),
            className = root.requiredString("class_name"),
            weekStart = root.stringOrEmpty("week_start"),
            weekEnd = root.stringOrEmpty("week_end"),
            totalStudents = root.int("total_students") ?: 0,
            activeStudents = root.int("active_students") ?: 0,
            totalMinutes = root.int("total_minutes") ?: 0,
            avgMinutesPerActiveStudent = root.double("avg_minutes_per_active_student") ?: 0.0,
            cardsReviewed = root.int("cards_reviewed") ?: 0,
            correctCount = root.int("correct_count") ?: 0,
            reviewAccuracy = root.double("review_accuracy") ?: 0.0,
            daily = root.array("daily")?.items?.map(::parseDailyPoint).orEmpty(),
            students = root.array("students")?.items?.map(::parseStudentRow).orEmpty(),
            suppressed = root.boolean("suppressed") ?: false,
            reason = root.string("reason"),
        )
    }

    fun parseDailyPoint(value: ClassroomJsonValue): WeeklyDailyPoint {
        val root = value.objectOrThrow("日趋势")
        return WeeklyDailyPoint(
            date = root.stringOrEmpty("date"),
            minutes = root.int("minutes") ?: 0,
            activeStudents = root.int("active_students") ?: 0,
        )
    }

    fun parseStudentRow(value: ClassroomJsonValue): WeeklyStudentRow {
        val root = value.objectOrThrow("学生行")
        return WeeklyStudentRow(
            displayName = root.stringOrEmpty("display_name"),
            minutes = root.int("minutes") ?: 0,
            cardsReviewed = root.int("cards_reviewed") ?: 0,
            correctCount = root.int("correct_count") ?: 0,
            accuracy = root.double("accuracy") ?: 0.0,
            activeDays = root.int("active_days") ?: 0,
        )
    }

    private fun ClassroomJsonValue.objectOrThrow(label: String): ClassroomJsonObject =
        this as? ClassroomJsonObject ?: throw ClassroomDataException("$label 不是 JSON 对象")

    private fun ClassroomJsonObject.requiredString(key: String): String =
        string(key)?.takeIf { it.isNotBlank() }
            ?: throw ClassroomDataException("缺少字段 $key")

    private fun ClassroomJsonObject.requiredLong(key: String): Long =
        long(key) ?: throw ClassroomDataException("缺少字段 $key")
}
