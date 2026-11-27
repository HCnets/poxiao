package com.poxiao.app.classroom

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class ClassroomApiException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)

/**
 * 课堂功能的最小 API 客户端。
 *
 * - 只保存内存中的 Bearer 令牌，不落盘、不写日志；
 * - Base URL 可配置，默认 [ClassroomValidation.DEFAULT_BASE_URL]（Android 模拟器访问宿主机）；
 * - 所有 JSON 解析通过 [ClassroomMappings]，不依赖 Android 的 org.json。
 */
class ClassroomApiClient(
    baseUrl: String = ClassroomValidation.DEFAULT_BASE_URL,
    private val httpClient: OkHttpClient = defaultClient(),
) {
    var baseUrl: String = ClassroomValidation.normalizeBaseUrl(baseUrl)
        private set

    private var token: String? = null

    val isSignedIn: Boolean get() = !token.isNullOrBlank()

    fun updateBaseUrl(raw: String) {
        baseUrl = ClassroomValidation.normalizeBaseUrl(raw)
    }

    /** 清除内存令牌；不删除任何本地数据（本功能不持久化令牌）。 */
    fun signOut() {
        token = null
    }

    /** 恢复已保存的会话（启动时使用；令牌仍由外部存储负责加密/清理）。 */
    fun restoreSession(session: ClassroomSession) {
        token = session.token
    }

    suspend fun login(email: String, password: String): ClassroomSession {
        ClassroomValidation.emailError(email)?.let { throw ClassroomApiException(0, it) }
        ClassroomValidation.passwordError(password)?.let { throw ClassroomApiException(0, it) }
        val response = request(
            method = "POST",
            path = "/api/auth/login",
            body = ClassroomJson.obj(
                "email" to ClassroomJson.string(ClassroomValidation.normalizeEmail(email)),
                "password" to ClassroomJson.string(password),
            ),
            authenticated = false,
        )
        return ClassroomMappings.parseSession(response).also { token = it.token }
    }

    suspend fun register(
        email: String,
        password: String,
        displayName: String,
        role: String,
        tenantName: String? = null,
    ): ClassroomSession {
        ClassroomValidation.emailError(email)?.let { throw ClassroomApiException(0, it) }
        ClassroomValidation.passwordError(password)?.let { throw ClassroomApiException(0, it) }
        ClassroomValidation.displayNameError(displayName)?.let { throw ClassroomApiException(0, it) }
        if (role != "teacher" && role != "student") {
            throw ClassroomApiException(0, "角色必须为学生或教师")
        }
        val fields = mutableListOf<Pair<String, ClassroomJsonValue>>(
            "email" to ClassroomJson.string(ClassroomValidation.normalizeEmail(email)),
            "password" to ClassroomJson.string(password),
            "display_name" to ClassroomJson.string(displayName.trim()),
            "role" to ClassroomJson.string(role),
        )
        if (role == "teacher") {
            fields += "tenant_name" to ClassroomJson.string(
                tenantName?.trim().takeUnless { it.isNullOrEmpty() } ?: "${displayName.trim()}的班级空间"
            )
        }
        val response = request(
            method = "POST",
            path = "/api/auth/register",
            body = ClassroomJsonObject(linkedMapOf(*fields.toTypedArray())),
            authenticated = false,
        )
        return ClassroomMappings.parseSession(response).also { token = it.token }
    }

    suspend fun listClasses(): List<ClassroomSummary> =
        ClassroomMappings.parseClassList(
            request("GET", "/api/classes")
        )

    suspend fun createClass(name: String): ClassroomSummary {
        val safeName = name.trim()
        if (safeName.isEmpty()) throw ClassroomApiException(0, "班级名称不能为空")
        if (safeName.length > 60) throw ClassroomApiException(0, "班级名称最多 60 个字符")
        return ClassroomMappings.parseClassSummary(
            request(
                method = "POST",
                path = "/api/classes",
                body = ClassroomJson.obj("name" to ClassroomJson.string(safeName)),
            )
        )
    }

    suspend fun joinClass(joinCode: String): ClassroomSummary {
        ClassroomValidation.joinCodeError(joinCode)?.let { throw ClassroomApiException(0, it) }
        return ClassroomMappings.parseClassSummary(
            request(
                method = "POST",
                path = "/api/classes/join",
                body = ClassroomJson.obj(
                    "join_code" to ClassroomJson.string(
                        ClassroomValidation.normalizeJoinCode(joinCode)
                    )
                ),
            )
        )
    }

    suspend fun leaveClass(classId: Long) {
        request(
            method = "POST",
            path = "/api/classes/$classId/leave",
            body = ClassroomJson.obj(),
        )
    }

    suspend fun coStudy(classId: Long): CoStudyOverview =
        ClassroomMappings.parseCoStudy(request("GET", "/api/classes/$classId/co-study"))

    suspend fun createGoal(
        classId: Long,
        title: String,
        goalType: String,
        targetValue: Int,
        periodStart: String? = null,
    ): CoStudyGoal {
        ClassroomValidation.goalTitleError(title)?.let { throw ClassroomApiException(0, it) }
        ClassroomValidation.goalTargetError(targetValue.toString())
            ?.let { throw ClassroomApiException(0, it) }
        if (goalType != "minutes" && goalType != "tasks") {
            throw ClassroomApiException(0, "目标类型必须为 minutes 或 tasks")
        }
        val fields = mutableListOf<Pair<String, ClassroomJsonValue>>(
            "title" to ClassroomJson.string(title.trim()),
            "goal_type" to ClassroomJson.string(goalType),
            "target_value" to ClassroomJson.number(targetValue),
        )
        if (!periodStart.isNullOrBlank()) {
            fields += "period_start" to ClassroomJson.string(periodStart)
        }
        return ClassroomMappings.parseCoStudyGoal(
            request(
                method = "POST",
                path = "/api/classes/$classId/goals",
                body = ClassroomJsonObject(linkedMapOf(*fields.toTypedArray())),
            )
        )
    }

    suspend fun optOutGoal(classId: Long, goalId: Long) {
        request("POST", "/api/classes/$classId/goals/$goalId/opt-out", ClassroomJson.obj())
    }

    suspend fun optInGoal(classId: Long, goalId: Long) {
        request("POST", "/api/classes/$classId/goals/$goalId/opt-in", ClassroomJson.obj())
    }

    suspend fun listQuestions(classId: Long): QaFeed =
        ClassroomMappings.parseQaFeed(request("GET", "/api/classes/$classId/qa/questions"))

    suspend fun askQuestion(classId: Long, body: String): QaQuestion {
        ClassroomValidation.questionBodyError(body)?.let { throw ClassroomApiException(0, it) }
        return ClassroomMappings.parseQuestion(
            request(
                method = "POST",
                path = "/api/classes/$classId/qa/questions",
                body = ClassroomJson.obj("body" to ClassroomJson.string(body.trim())),
            )
        )
    }

    suspend fun answerQuestion(classId: Long, questionId: Long, body: String): QaAnswer {
        ClassroomValidation.answerBodyError(body)?.let { throw ClassroomApiException(0, it) }
        return ClassroomMappings.parseAnswer(
            request(
                method = "POST",
                path = "/api/classes/$classId/qa/questions/$questionId/answers",
                body = ClassroomJson.obj("body" to ClassroomJson.string(body.trim())),
            )
        )
    }

    suspend fun reportQuestion(classId: Long, questionId: Long, reason: String) {
        ClassroomValidation.reportReasonError(reason)?.let { throw ClassroomApiException(0, it) }
        request(
            method = "POST",
            path = "/api/classes/$classId/qa/questions/$questionId/report",
            body = ClassroomJson.obj("reason" to ClassroomJson.string(reason)),
        )
    }

    suspend fun reportAnswer(classId: Long, answerId: Long, reason: String) {
        ClassroomValidation.reportReasonError(reason)?.let { throw ClassroomApiException(0, it) }
        request(
            method = "POST",
            path = "/api/classes/$classId/qa/answers/$answerId/report",
            body = ClassroomJson.obj("reason" to ClassroomJson.string(reason)),
        )
    }

    suspend fun listPosts(classId: Long): List<ClassroomPost> =
        ClassroomMappings.parsePosts(request("GET", "/api/classes/$classId/posts"))

    suspend fun weeklyReport(classId: Long, weekStart: String): WeeklyReport {
        val safeWeek = weekStart.trim()
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(safeWeek)) {
            throw ClassroomApiException(0, "周报起始日格式应为 YYYY-MM-DD")
        }
        return ClassroomMappings.parseWeeklyReport(
            request("GET", "/api/classes/$classId/weekly-report?week_start=$safeWeek")
        )
    }

    // ---------------------------------------------------------------------
    // 教师运营 / 排行 / 预警 / 任务 / 学生详情 / 动态（原始 JSON）
    // ---------------------------------------------------------------------

    suspend fun dashboard(classId: Long): ClassroomJsonObject =
        parseObject(request("GET", "/api/classes/$classId/dashboard"))

    suspend fun warnings(classId: Long): ClassroomJsonObject =
        parseObject(request("GET", "/api/classes/$classId/warnings"))

    suspend fun warningAction(classId: Long, studentId: Long, statusValue: String): ClassroomJsonObject =
        parseObject(request(
            "POST",
            "/api/classes/$classId/warnings/$studentId/action",
            ClassroomJson.obj("status" to ClassroomJson.string(statusValue)),
        ))

    suspend fun warningBatchAction(classId: Long, studentIds: List<Long>, statusValue: String): ClassroomJsonObject =
        parseObject(request(
            "POST",
            "/api/classes/$classId/warnings/action",
            ClassroomJsonObject(linkedMapOf(
                "student_ids" to ClassroomJson.array(studentIds.map { ClassroomJson.number(it) }),
                "status" to ClassroomJson.string(statusValue),
            )),
        ))

    suspend fun ranking(classId: Long, range: String): ClassroomJsonObject =
        parseObject(request("GET", "/api/classes/$classId/ranking?range=$range"))

    suspend fun tasks(classId: Long): ClassroomJsonObject =
        parseObject(request("GET", "/api/classes/$classId/tasks"))

    suspend fun createTask(
        classId: Long,
        title: String,
        description: String,
        taskType: String,
        targetValue: Int,
        targetUnit: String,
        deadline: String,
        points: Int,
    ): ClassroomJsonObject = parseObject(request(
        "POST",
        "/api/classes/$classId/tasks",
        ClassroomJsonObject(linkedMapOf(
            "title" to ClassroomJson.string(title),
            "description" to ClassroomJson.string(description),
            "task_type" to ClassroomJson.string(taskType),
            "target_value" to ClassroomJson.number(targetValue),
            "target_unit" to ClassroomJson.string(targetUnit),
            "deadline" to ClassroomJson.string(deadline),
            "points" to ClassroomJson.number(points),
            "audience" to ClassroomJson.string("all"),
        )),
    ))

    suspend fun joinTask(classId: Long, taskId: Long): ClassroomJsonObject =
        parseObject(request("POST", "/api/classes/$classId/tasks/$taskId/join", ClassroomJson.obj()))

    suspend fun leaveTask(classId: Long, taskId: Long): ClassroomJsonObject =
        parseObject(request("POST", "/api/classes/$classId/tasks/$taskId/leave", ClassroomJson.obj()))

    suspend fun studentDetail(classId: Long, studentId: Long): ClassroomJsonObject =
        parseObject(request("GET", "/api/classes/$classId/students/$studentId"))

    suspend fun feed(classId: Long): ClassroomJsonObject =
        parseObject(request("GET", "/api/classes/$classId/feed"))

    private fun parseObject(raw: String): ClassroomJsonObject =
        ClassroomJson.parse(raw) as? ClassroomJsonObject
            ?: throw ClassroomApiException(0, "服务端返回格式不正确")

    private suspend fun request(
        method: String,
        path: String,
        body: ClassroomJsonObject? = null,
        authenticated: Boolean = true,
    ): String {
        val url = baseUrl + path
        return try {
            withContext(Dispatchers.IO) {
                val builder = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                val activeToken = token
                if (authenticated && !activeToken.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $activeToken")
                }
                when (method) {
                    "GET" -> builder.get()
                    "POST" -> builder.post(
                        (body?.let(ClassroomJson::stringify) ?: "{}")
                            .toRequestBody(JSON_MEDIA_TYPE)
                    )
                    else -> throw ClassroomApiException(0, "不支持的请求方法 $method")
                }
                httpClient.newCall(builder.build()).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw ClassroomApiException(
                            response.code,
                            describeError(response.code, text),
                        )
                    }
                    text
                }
            }
        } catch (error: ClassroomApiException) {
            throw error
        } catch (error: IOException) {
            throw ClassroomApiException(
                0,
                "无法连接课堂后端：${error.message ?: "网络错误"}。" +
                    "请确认后端已启动，模拟器使用 http://10.0.2.2:8000，真机使用电脑局域网 IP。",
            )
        }
    }

    private fun describeError(code: Int, raw: String): String {
        val detail = runCatching {
            val root = ClassroomJson.parse(raw) as? ClassroomJsonObject ?: return@runCatching null
            when (val value = root["detail"]) {
                is ClassroomJsonString -> value.value
                is ClassroomJsonArray -> value.items.mapNotNull { item ->
                    val obj = item as? ClassroomJsonObject
                    obj?.string("msg") ?: (item as? ClassroomJsonString)?.value
                }.joinToString("；").takeIf { it.isNotBlank() }
                else -> null
            }
        }.getOrNull()
        if (!detail.isNullOrBlank()) return detail
        return when (code) {
            401 -> "登录已过期，请重新登录"
            403 -> "没有权限执行该操作"
            404 -> "班级或内容不存在"
            409 -> "操作冲突，请刷新后重试"
            422 -> "提交内容不符合要求"
            429 -> "操作过于频繁，请稍后再试"
            in 500..599 -> "后端处理失败，请稍后再试"
            else -> "请求失败（HTTP $code）"
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
