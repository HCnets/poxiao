package com.poxiao.app.zhijing.ui.classroom

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.poxiao.app.classroom.ClassroomApiClient
import com.poxiao.app.classroom.ClassroomPost
import com.poxiao.app.classroom.ClassroomSession
import com.poxiao.app.classroom.ClassroomSummary
import com.poxiao.app.classroom.ClassroomValidation
import com.poxiao.app.ui.theme.PoxiaoThemeState
import kotlinx.coroutines.launch

/**
 * 班级共学唯一公开入口。
 *
 * 路由标识见 [CLASSROOM_ROUTE_ID]。页面内部自行管理“登录 → 班级总览 →
 * 共学目标 / 匿名问答 / 教师周报”的轻量导航，不依赖项目现有导航结构。
 */
@Composable
fun ClassroomEntry(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialBaseUrl: String = ClassroomValidation.DEFAULT_BASE_URL,
) {
    val client = remember { ClassroomApiClient(initialBaseUrl) }
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf<ClassroomSession?>(null) }
    var stage by remember { mutableStateOf(ClassroomStage.Home) }
    var classes by remember { mutableStateOf<List<ClassroomSummary>>(emptyList()) }
    var selectedClass by remember { mutableStateOf<ClassroomSummary?>(null) }
    var loadingClasses by remember { mutableStateOf(false) }
    var homeError by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var baseUrlInput by remember { mutableStateOf(initialBaseUrl) }

    suspend fun loadClasses() {
        loadingClasses = true
        homeError = null
        try {
            val previousId = selectedClass?.id
            val loaded = client.listClasses()
            classes = loaded
            selectedClass = loaded.firstOrNull { it.id == previousId } ?: loaded.firstOrNull()
        } catch (failure: Exception) {
            homeError = failure.classroomMessage()
        } finally {
            loadingClasses = false
        }
    }

    LaunchedEffect(session?.token) {
        if (session != null) loadClasses()
    }

    val activeSession = session
    if (activeSession == null) {
        ClassroomLoginScreen(
            client = client,
            baseUrlInput = baseUrlInput,
            onBaseUrlChange = { baseUrlInput = it },
            onAuthenticated = { authenticated ->
                baseUrlInput = client.baseUrl
                session = authenticated
                stage = ClassroomStage.Home
                notice = "已登录：${authenticated.user.displayName}"
            },
            onBack = onBack,
            modifier = modifier,
        )
        return
    }

    val target = selectedClass
    val logout = {
        client.signOut()
        session = null
        classes = emptyList()
        selectedClass = null
        stage = ClassroomStage.Home
    }
    when {
        stage == ClassroomStage.Goal && target != null -> ClassGoalScreen(
            client = client,
            classSummary = target,
            isTeacher = activeSession.user.isTeacher,
            onBack = { stage = ClassroomStage.Home },
            modifier = modifier,
        )
        stage == ClassroomStage.Qa && target != null && !activeSession.user.isTeacher -> PeerQaScreen(
            client = client,
            classSummary = target,
            onBack = { stage = ClassroomStage.Home },
            modifier = modifier,
        )
        stage == ClassroomStage.Report -> TeacherReportScreen(
            client = client,
            classSummary = target,
            onBack = { stage = ClassroomStage.Home },
            modifier = modifier,
        )
        else -> ClassroomHomeScreen(
            client = client,
            session = activeSession,
            classes = classes,
            selectedClass = selectedClass,
            loading = loadingClasses,
            error = homeError,
            notice = notice,
            onBack = onBack,
            onRefresh = { scope.launch { loadClasses() } },
            onSelectClass = { selectedClass = it },
            onJoined = { joined ->
                classes = (classes.filterNot { it.id == joined.id } + joined).sortedBy { it.id }
                selectedClass = joined
                notice = "已加入「${joined.name}」"
            },
            onCreated = { created ->
                classes = (classes.filterNot { it.id == created.id } + created).sortedBy { it.id }
                selectedClass = created
                notice = "已创建「${created.name}」"
            },
            onLeft = { classId ->
                classes = classes.filterNot { it.id == classId }
                selectedClass = classes.firstOrNull()
                notice = "已退出班级，相关个人学习汇总已从该班移除"
            },
            onLogout = logout,
            onOpenGoal = { stage = ClassroomStage.Goal },
            onOpenQa = { stage = ClassroomStage.Qa },
            onOpenReport = { stage = ClassroomStage.Report },
            modifier = modifier,
        )
    }
}

private enum class ClassroomStage { Home, Goal, Qa, Report }

private enum class ClassroomAuthMode { Login, Register }

@Composable
private fun ClassroomLoginScreen(
    client: ClassroomApiClient,
    baseUrlInput: String,
    onBaseUrlChange: (String) -> Unit,
    onAuthenticated: (ClassroomSession) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(ClassroomAuthMode.Login) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var tenantName by remember { mutableStateOf("") }
    var registerAsTeacher by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ClassroomFrame(
        title = "班级共学",
        subtitle = "登录后查看班级聚合数据",
        onBack = onBack,
        modifier = modifier,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item("intro") {
                ClassroomSectionCard(
                    title = "教师看趋势，学生共学不内卷",
                    subtitle = "班级周报、共学目标与建议只使用聚合数据；匿名问答不显示真实姓名，也没有排名。",
                ) {
                    Text(
                        "本页不会上传笔记、题目原文或聊天内容；登录令牌只保存在内存中。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText,
                    )
                }
            }
            item("auth") {
                ClassroomSectionCard(
                    title = if (mode == ClassroomAuthMode.Login) "账号登录" else "注册新账号",
                    subtitle = "学生账号在首次加入班级时绑定班级空间。",
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (mode == ClassroomAuthMode.Login) {
                            ClassroomPrimaryButton(
                                "登录", { mode = ClassroomAuthMode.Login; error = null },
                                Modifier.weight(1f), enabled = !busy,
                            )
                        } else {
                            ClassroomSecondaryButton(
                                "登录", { mode = ClassroomAuthMode.Login; error = null },
                                Modifier.weight(1f), enabled = !busy,
                            )
                        }
                        if (mode == ClassroomAuthMode.Register) {
                            ClassroomPrimaryButton(
                                "注册", { mode = ClassroomAuthMode.Register; error = null },
                                Modifier.weight(1f), enabled = !busy,
                            )
                        } else {
                            ClassroomSecondaryButton(
                                "注册", { mode = ClassroomAuthMode.Register; error = null },
                                Modifier.weight(1f), enabled = !busy,
                            )
                        }
                    }
                    ClassroomTextField(
                        value = email,
                        onValueChange = { email = it; error = null },
                        label = "邮箱",
                        placeholder = "name@example.com",
                        keyboardType = KeyboardType.Email,
                    )
                    ClassroomTextField(
                        value = password,
                        onValueChange = { password = it; error = null },
                        label = "密码",
                        placeholder = "至少 8 位",
                        keyboardType = KeyboardType.Password,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    if (mode == ClassroomAuthMode.Register) {
                        ClassroomTextField(
                            value = displayName,
                            onValueChange = { displayName = it; error = null },
                            label = "显示名",
                            placeholder = "课堂中展示的名字",
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!registerAsTeacher) {
                                ClassroomPrimaryButton(
                                    "我是学生", { registerAsTeacher = false },
                                    Modifier.weight(1f), enabled = !busy,
                                )
                            } else {
                                ClassroomSecondaryButton(
                                    "我是学生", { registerAsTeacher = false },
                                    Modifier.weight(1f), enabled = !busy,
                                )
                            }
                            if (registerAsTeacher) {
                                ClassroomPrimaryButton(
                                    "我是教师", { registerAsTeacher = true },
                                    Modifier.weight(1f), enabled = !busy,
                                )
                            } else {
                                ClassroomSecondaryButton(
                                    "我是教师", { registerAsTeacher = true },
                                    Modifier.weight(1f), enabled = !busy,
                                )
                            }
                        }
                        if (registerAsTeacher) {
                            ClassroomTextField(
                                value = tenantName,
                                onValueChange = { tenantName = it },
                                label = "班级空间名称",
                                placeholder = "例如：高一(3)班",
                            )
                        }
                    }
                    if (!error.isNullOrBlank()) {
                        ClassroomInlineError(error.orEmpty())
                    }
                    ClassroomPrimaryButton(
                        text = when {
                            busy -> "请稍候…"
                            mode == ClassroomAuthMode.Login -> "登录"
                            else -> "注册并登录"
                        },
                        onClick = {
                            val baseError = ClassroomValidation.baseUrlError(baseUrlInput)
                            val emailError = ClassroomValidation.emailError(email)
                            val passwordError = ClassroomValidation.passwordError(password)
                            val nameError = if (mode == ClassroomAuthMode.Register) {
                                ClassroomValidation.displayNameError(displayName)
                            } else {
                                null
                            }
                            error = baseError ?: emailError ?: passwordError ?: nameError
                            if (error == null) {
                                scope.launch {
                                    busy = true
                                    error = null
                                    try {
                                        client.updateBaseUrl(baseUrlInput)
                                        val newSession = if (mode == ClassroomAuthMode.Login) {
                                            client.login(email, password)
                                        } else {
                                            client.register(
                                                email = email,
                                                password = password,
                                                displayName = displayName,
                                                role = if (registerAsTeacher) "teacher" else "student",
                                                tenantName = tenantName.takeIf { it.isNotBlank() },
                                            )
                                        }
                                        onAuthenticated(newSession)
                                    } catch (failure: Exception) {
                                        error = failure.classroomMessage()
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                    )
                }
            }
            item("base-url") {
                ClassroomSectionCard(
                    title = "连接设置",
                    subtitle = "后端地址可修改，默认面向 Android 模拟器。",
                ) {
                    ClassroomTextField(
                        value = baseUrlInput,
                        onValueChange = { onBaseUrlChange(it); error = null },
                        label = "Base URL",
                        placeholder = ClassroomValidation.DEFAULT_BASE_URL,
                        keyboardType = KeyboardType.Uri,
                        isError = ClassroomValidation.baseUrlError(baseUrlInput) != null,
                        supportingText = ClassroomValidation.baseUrlError(baseUrlInput)
                            ?: "模拟器访问本机：http://10.0.2.2:8000；真机请填电脑局域网 IP。",
                    )
                    Text(
                        "演示账号可由后端 backend/demo_seed.py 生成；应用内不内置任何密钥。",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.softText,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassroomHomeScreen(
    client: ClassroomApiClient,
    session: ClassroomSession,
    classes: List<ClassroomSummary>,
    selectedClass: ClassroomSummary?,
    loading: Boolean,
    error: String?,
    notice: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectClass: (ClassroomSummary) -> Unit,
    onJoined: (ClassroomSummary) -> Unit,
    onCreated: (ClassroomSummary) -> Unit,
    onLeft: (Long) -> Unit,
    onLogout: () -> Unit,
    onOpenGoal: () -> Unit,
    onOpenQa: () -> Unit,
    onOpenReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    val scope = rememberCoroutineScope()
    val isTeacher = session.user.isTeacher
    var joinCode by remember { mutableStateOf("") }
    var joinBusy by remember { mutableStateOf(false) }
    var joinError by remember { mutableStateOf<String?>(null) }
    var createName by remember { mutableStateOf("") }
    var createBusy by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<String?>(null) }
    var posts by remember { mutableStateOf<List<ClassroomPost>>(emptyList()) }
    var postsLoading by remember { mutableStateOf(false) }
    var postsError by remember { mutableStateOf<String?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    var leaveBusy by remember { mutableStateOf(false) }
    var leaveError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedClass?.id) {
        val target = selectedClass
        if (target == null) {
            posts = emptyList()
            postsError = null
            return@LaunchedEffect
        }
        postsLoading = true
        postsError = null
        try {
            posts = client.listPosts(target.id)
        } catch (failure: Exception) {
            postsError = failure.classroomMessage()
        } finally {
            postsLoading = false
        }
    }

    ClassroomFrame(
        title = "班级共学",
        subtitle = if (isTeacher) "教师端 · 只看聚合与趋势" else "学生端 · 与同学一起完成 7 天目标",
        onBack = onBack,
        modifier = modifier,
        actions = {
            ClassroomHeaderButton(text = "退出登录", onClick = onLogout)
        },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!notice.isNullOrBlank()) {
                item("notice") {
                    Text(notice, style = MaterialTheme.typography.bodySmall, color = palette.primary)
                }
            }
            if (error != null) {
                item("error") { ClassroomErrorState(error, onRetry = onRefresh) }
            }
            if (loading && classes.isEmpty()) {
                item("loading") { ClassroomLoadingState("正在读取班级列表…") }
            } else if (classes.isEmpty() && selectedClass == null) {
                item("empty") {
                    ClassroomEmptyState(
                        title = if (isTeacher) "还没有创建班级" else "还没有加入班级",
                        detail = if (isTeacher) {
                            "创建一个班级后，学生会凭 6 位加入码进入。"
                        } else {
                            "向老师索取 6 位加入码，在下方加入班级。"
                        },
                    )
                }
            }

            if (classes.size > 1) {
                item("selector") {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        classes.forEach { item ->
                            if (item.id == selectedClass?.id) {
                                ClassroomPrimaryButton(
                                    text = item.name,
                                    onClick = { onSelectClass(item) },
                                )
                            } else {
                                ClassroomSecondaryButton(
                                    text = item.name,
                                    onClick = { onSelectClass(item) },
                                )
                            }
                        }
                    }
                }
            }

            selectedClass?.let { current ->
                item("overview") {
                    ClassroomSectionCard(
                        title = current.name,
                        subtitle = current.teacherName?.let { "教师：$it" } ?: "班级空间",
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ClassroomTag(text = "成员 ${current.memberCount}")
                            if (isTeacher && !current.joinCode.isNullOrBlank()) {
                                ClassroomTag(text = "加入码 ${current.joinCode}")
                            }
                        }
                        Text(
                            text = if (isTeacher) {
                                "你看到的是班级聚合数据；匿名问答正文不会出现在教师界面。"
                            } else {
                                "共学进度只展示班级总量，不展示任何同学的个人明细或排名。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.softText,
                        )
                    }
                }
                item("actions") {
                    ClassroomSectionCard(
                        title = "班级功能",
                        subtitle = "所有结果都来自后端实时聚合",
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ClassroomPrimaryButton(
                                text = "共学目标",
                                onClick = onOpenGoal,
                                modifier = Modifier.weight(1f),
                            )
                            if (isTeacher) {
                                ClassroomSecondaryButton(
                                    text = "教师周报",
                                    onClick = onOpenReport,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                ClassroomSecondaryButton(
                                    text = "匿名问答",
                                    onClick = onOpenQa,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (isTeacher) {
                            Text(
                                "教师端不展示匿名问答正文；周报与趋势均为班级聚合值。",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.softText,
                            )
                        }
                    }
                }
                item("posts") {
                    PostsCard(
                        posts = posts,
                        loading = postsLoading,
                        error = postsError,
                        onRetry = {
                            scope.launch {
                                postsLoading = true
                                postsError = null
                                try {
                                    posts = client.listPosts(current.id)
                                } catch (failure: Exception) {
                                    postsError = failure.classroomMessage()
                                } finally {
                                    postsLoading = false
                                }
                            }
                        },
                    )
                }
                if (!isTeacher) {
                    item("leave") {
                        TextButton(
                            onClick = {
                                leaveError = null
                                confirmLeave = true
                            },
                            enabled = !leaveBusy,
                        ) {
                            Text("退出当前班级", color = palette.warning)
                        }
                    }
                }
            }

            if (!isTeacher) {
                item("join") {
                    ClassroomSectionCard(
                        title = "加入班级",
                        subtitle = "加入码由老师提供，6 位大写字母或数字。",
                    ) {
                        ClassroomTextField(
                            value = joinCode,
                            onValueChange = {
                                joinCode = ClassroomValidation.normalizeJoinCode(it)
                                    .filter { char -> char.isLetterOrDigit() }
                                    .take(6)
                                joinError = null
                            },
                            label = "6 位加入码",
                            placeholder = "例如 PX2026",
                        )
                        if (!joinError.isNullOrBlank()) {
                            ClassroomInlineError(joinError.orEmpty())
                        }
                        ClassroomPrimaryButton(
                            text = if (joinBusy) "加入中…" else "加入班级",
                            onClick = {
                                val codeError = ClassroomValidation.joinCodeError(joinCode)
                                joinError = codeError
                                if (codeError == null) {
                                    scope.launch {
                                        joinBusy = true
                                        joinError = null
                                        try {
                                            val joined = client.joinClass(joinCode)
                                            joinCode = ""
                                            onJoined(joined)
                                        } catch (failure: Exception) {
                                            joinError = failure.classroomMessage()
                                        } finally {
                                            joinBusy = false
                                        }
                                    }
                                }
                            },
                            enabled = !joinBusy,
                        )
                    }
                }
            } else {
                item("create") {
                    ClassroomSectionCard(
                        title = "创建新班级",
                        subtitle = "创建后生成 6 位加入码，可随时在班级卡片查看。",
                    ) {
                        ClassroomTextField(
                            value = createName,
                            onValueChange = {
                                createName = it.take(60)
                                createError = null
                            },
                            label = "班级名称",
                            placeholder = "例如：高一(3)班 · 算法与思维",
                        )
                        if (!createError.isNullOrBlank()) {
                            ClassroomInlineError(createError.orEmpty())
                        }
                        ClassroomPrimaryButton(
                            text = if (createBusy) "创建中…" else "创建班级",
                            onClick = {
                                if (createName.trim().isEmpty()) {
                                    createError = "班级名称不能为空"
                                } else {
                                    scope.launch {
                                        createBusy = true
                                        createError = null
                                        try {
                                            val created = client.createClass(createName)
                                            createName = ""
                                            onCreated(created)
                                        } catch (failure: Exception) {
                                            createError = failure.classroomMessage()
                                        } finally {
                                            createBusy = false
                                        }
                                    }
                                }
                            },
                            enabled = !createBusy,
                        )
                    }
                }
            }

            item("footer") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "后端地址：${client.baseUrl}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.softText,
                    )
                    Text(
                        "默认模拟器地址为 http://10.0.2.2:8000；如连不上，请在登录页修改为电脑局域网 IP。",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.softText,
                    )
                    Text(
                        "隐私：不上传笔记、题目原文或聊天内容；个人明细仅在班级人数 ≥ 5 时展示。",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.softText,
                    )
                }
            }
        }
    }

    val leaveTarget = selectedClass
    if (confirmLeave && leaveTarget != null) {
        AlertDialog(
            onDismissRequest = { if (!leaveBusy) confirmLeave = false },
            title = { Text("退出班级？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "退出后，你在该班的学习汇总与匿名问答内容会被删除；" +
                            "可以再次凭加入码加入。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (!leaveError.isNullOrBlank()) {
                        ClassroomInlineError(leaveError.orEmpty())
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !leaveBusy,
                    onClick = {
                        scope.launch {
                            leaveBusy = true
                            leaveError = null
                            try {
                                client.leaveClass(leaveTarget.id)
                                confirmLeave = false
                                onLeft(leaveTarget.id)
                            } catch (failure: Exception) {
                                leaveError = failure.classroomMessage()
                            } finally {
                                leaveBusy = false
                            }
                        }
                    },
                ) { Text("确认退出") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }, enabled = !leaveBusy) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun PostsCard(
    posts: List<ClassroomPost>,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    ClassroomSectionCard(
        title = "作业与通知",
        subtitle = "老师发布的最新内容",
    ) {
        when {
            loading -> Text("正在加载…", style = MaterialTheme.typography.bodySmall,
                color = palette.softText)
            error != null -> {
                ClassroomInlineError(error)
                ClassroomSecondaryButton(text = "重试", onClick = onRetry)
            }
            posts.isEmpty() -> Text(
                "暂无作业或通知。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
            else -> posts.forEachIndexed { index, post ->
                if (index > 0) HorizontalDivider(color = palette.cardBorder)
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ClassroomTag(
                            text = post.kindLabel,
                            tone = if (post.kind == "assignment") palette.primary else ClassroomGold,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = post.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = palette.ink,
                        )
                    }
                    if (post.body.isNotBlank()) {
                        Text(
                            post.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.softText,
                        )
                    }
                    val due = post.dueDate
                    if (!due.isNullOrBlank()) {
                        Text(
                            "截止：$due",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warning,
                        )
                    }
                }
            }
        }
    }
}
