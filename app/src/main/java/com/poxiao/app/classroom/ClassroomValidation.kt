package com.poxiao.app.classroom

/**
 * 课堂功能的输入校验与 Base URL 规范化。
 *
 * 纯 Kotlin，不依赖 Android Context，可直接在 JVM 单元测试中覆盖。
 */
object ClassroomValidation {

    /** Android 模拟器访问宿主机 localhost 的固定地址；真机需换成电脑局域网 IP。 */
    const val DEFAULT_BASE_URL: String = "http://10.0.2.2:8000"

    private val emailRegex = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")
    private val joinCodeRegex = Regex("^[A-Z0-9]{6}$")

    /** 去掉首尾空白、末尾斜杠以及误填的 /api 后缀。失败时抛出 IllegalArgumentException。 */
    fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Base URL 不能为空" }
        require(!trimmed.contains(Regex("\\s"))) { "Base URL 不能包含空格" }
        val lower = trimmed.lowercase()
        require(lower.startsWith("http://") || lower.startsWith("https://")) {
            "Base URL 必须以 http:// 或 https:// 开头"
        }
        var normalized = trimmed.trimEnd('/')
        if (normalized.endsWith("/api")) {
            normalized = normalized.removeSuffix("/api").trimEnd('/')
        }
        require(normalized.length > "https://".length) { "Base URL 缺少主机地址" }
        return normalized
    }

    fun baseUrlError(raw: String): String? = try {
        normalizeBaseUrl(raw)
        null
    } catch (error: IllegalArgumentException) {
        error.message ?: "Base URL 格式不正确"
    }

    fun normalizeEmail(raw: String): String = raw.trim().lowercase()

    fun emailError(raw: String): String? {
        val email = normalizeEmail(raw)
        return when {
            email.isEmpty() -> "请输入邮箱"
            email.length > 254 -> "邮箱过长"
            !emailRegex.matches(email) -> "邮箱格式不正确"
            else -> null
        }
    }

    fun passwordError(raw: String): String? = when {
        raw.isEmpty() -> "请输入密码"
        raw.length < 8 -> "密码至少 8 位"
        raw.length > 128 -> "密码过长"
        else -> null
    }

    fun displayNameError(raw: String): String? {
        val name = raw.trim()
        return when {
            name.isEmpty() -> "请输入显示名"
            name.length > 40 -> "显示名最多 40 个字符"
            else -> null
        }
    }

    fun normalizeJoinCode(raw: String): String = raw.trim().uppercase()

    fun joinCodeError(raw: String): String? {
        val code = normalizeJoinCode(raw)
        return when {
            code.isEmpty() -> "请输入 6 位加入码"
            !joinCodeRegex.matches(code) -> "加入码为 6 位大写字母或数字"
            else -> null
        }
    }

    fun questionBodyError(raw: String): String? {
        val body = raw.trim()
        return when {
            body.isEmpty() -> "问题内容不能为空"
            body.length > 500 -> "问题最多 500 个字符"
            else -> null
        }
    }

    fun answerBodyError(raw: String): String? {
        val body = raw.trim()
        return when {
            body.isEmpty() -> "回答内容不能为空"
            body.length > 500 -> "回答最多 500 个字符"
            else -> null
        }
    }

    fun goalTitleError(raw: String): String? {
        val title = raw.trim()
        return when {
            title.isEmpty() -> "目标标题不能为空"
            title.length > 60 -> "目标标题最多 60 个字符"
            else -> null
        }
    }

    fun goalTargetError(raw: String): String? {
        val value = raw.trim().toIntOrNull()
        return when {
            value == null -> "目标值必须是整数"
            value < 1 -> "目标值至少为 1"
            value > 1_000_000 -> "目标值过大"
            else -> null
        }
    }

    /** 报告原因必须与后端白名单一致。 */
    fun reportReasonError(raw: String): String? =
        if (raw in setOf("spam", "abuse", "privacy", "other")) null else "举报原因不合法"

    fun reportReasonLabel(raw: String): String = when (raw) {
        "spam" -> "刷屏或广告"
        "abuse" -> "攻击性内容"
        "privacy" -> "泄露隐私"
        "other" -> "其他"
        else -> "其他"
    }
}
