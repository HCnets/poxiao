package com.poxiao.app.zhijing.ui.classroom.backend

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.classroom.ClassroomApiClient
import com.poxiao.app.classroom.ClassroomSession
import com.poxiao.app.insights.study.StudyColors
import com.poxiao.app.insights.study.studyText
import com.poxiao.app.zhijing.ui.classroom.CampusClassroomHost
import com.poxiao.app.zhijing.ui.classroom.CampusTeacherHost
import com.poxiao.app.zhijing.ui.classroom.ClassCommunityData
import com.poxiao.app.zhijing.ui.classroom.TeacherClassData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val DEFAULT_CLASSROOM_URL = "http://127.0.0.1:8000"
private const val STUDENT_DEMO_EMAIL = "student01@poxiao.demo"
private const val TEACHER_DEMO_EMAIL = "teacher1@poxiao.demo"
private const val STUDENT_DEMO_PASSWORD = "Student#2026"
private const val TEACHER_DEMO_PASSWORD = "Teacher#2026"

private sealed interface GateState {
    data object Login : GateState
    data object Loading : GateState
    data class Student(val data: ClassCommunityData) : GateState
    data class Teacher(val data: TeacherClassData) : GateState
    data class NeedsClass(
        val isTeacher: Boolean,
        val busy: Boolean = false,
        val error: String? = null,
    ) : GateState
    data class Error(val message: String) : GateState
}

@Composable
internal fun CampusClassroomGate(
    onBack: () -> Unit,
    onOpenQuestionBank: () -> Unit = {},
    onOpenWrongReview: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { CampusClassroomSessionStore(context) }
    val client = remember { ClassroomApiClient() }
    var baseUrl by remember { mutableStateOf(DEFAULT_CLASSROOM_URL) }
    var email by remember { mutableStateOf(STUDENT_DEMO_EMAIL) }
    var password by remember { mutableStateOf(STUDENT_DEMO_PASSWORD) }
    var busy by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf<GateState>(GateState.Loading) }
    var activeRepository by remember { mutableStateOf<CampusClassroomRepository?>(null) }
    var activeSession by remember { mutableStateOf<ClassroomSession?>(null) }
    var joinDialog by remember { mutableStateOf(false) }
    var joinCode by remember { mutableStateOf("") }
    var joinBusy by remember { mutableStateOf(false) }
    var joinError by remember { mutableStateOf<String?>(null) }

    fun load(session: ClassroomSession) {
        scope.launch {
            state = GateState.Loading
            activeSession = session
            val repository = CampusClassroomRepository(client, session)
            activeRepository = repository
            val result = withContext(Dispatchers.IO) {
                if (session.user.isTeacher) repository.loadTeacherData() else repository.loadStudentData()
            }
            state = result.fold(
                onSuccess = { data ->
                    when (data) {
                        is ClassCommunityData -> GateState.Student(data)
                        is TeacherClassData -> GateState.Teacher(data)
                        else -> GateState.Error("服务端返回了未知的班级数据")
                    }
                },
                onFailure = { error ->
                    if (error is NoClassroomException) {
                        GateState.NeedsClass(isTeacher = error.teacher)
                    } else {
                        GateState.Error(error.message ?: "班级数据加载失败")
                    }
                },
            )
        }
    }

    fun refresh(session: ClassroomSession) {
        scope.launch {
            activeSession = session
            val repository = activeRepository ?: CampusClassroomRepository(client, session).also { activeRepository = it }
            val result = withContext(Dispatchers.IO) {
                if (session.user.isTeacher) repository.loadTeacherData() else repository.loadStudentData()
            }
            state = result.fold(
                onSuccess = { data ->
                    when (data) {
                        is ClassCommunityData -> GateState.Student(data)
                        is TeacherClassData -> GateState.Teacher(data)
                        else -> GateState.Error("服务端返回了未知的班级数据")
                    }
                },
                onFailure = { error ->
                    if (error is NoClassroomException) GateState.NeedsClass(error.teacher)
                    else GateState.Error(error.message ?: "班级数据加载失败")
                },
            )
        }
    }

    LaunchedEffect(Unit) {
        val stored = store.load()
        if (stored == null) {
            state = GateState.Login
        } else {
            baseUrl = stored.baseUrl
            client.updateBaseUrl(stored.baseUrl)
            client.restoreSession(stored.session)
            load(stored.session)
        }
    }

    fun submitClass(codeOrName: String) {
        val current = state as? GateState.NeedsClass ?: return
        val session = activeSession ?: return
        if (current.busy) return
        state = current.copy(busy = true, error = null)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (current.isTeacher) client.createClass(codeOrName) else client.joinClass(codeOrName)
                }
            }
            result.onSuccess { load(session) }
                .onFailure {
                    state = current.copy(
                        busy = false,
                        error = it.message ?: if (current.isTeacher) "创建班级失败" else "加入班级失败",
                    )
                }
        }
    }

    fun login() {
        if (busy) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    client.updateBaseUrl(baseUrl)
                    client.login(email.trim(), password)
                }
            }
            busy = false
            result.onSuccess { session ->
                store.save(baseUrl, session)
                load(session)
            }.onFailure {
                state = GateState.Error(it.message ?: "登录失败")
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(StudyColors.Bg)) {
        when (val current = state) {
            GateState.Loading -> GateLoading()
            is GateState.Error -> GateError(
                message = current.message,
                onRetry = {
                    val stored = store.load()
                    if (stored != null) load(stored.session) else state = GateState.Login
                },
                onLogin = { store.clear(); state = GateState.Login },
                onBack = onBack,
            )
            GateState.Login -> GateLogin(
                baseUrl = baseUrl,
                email = email,
                password = password,
                busy = busy,
                onBaseUrlChange = { baseUrl = it },
                onEmailChange = { email = it },
                onPasswordChange = { password = it },
                onLogin = ::login,
                onStudentDemo = {
                    email = STUDENT_DEMO_EMAIL
                    password = STUDENT_DEMO_PASSWORD
                },
                onTeacherDemo = {
                    email = TEACHER_DEMO_EMAIL
                    password = TEACHER_DEMO_PASSWORD
                },
                onBack = onBack,
            )
            is GateState.Student -> CampusClassroomHost(
                data = current.data,
                onBack = onBack,
                onOpenQuestionBank = onOpenQuestionBank,
                onSwitchAccount = {
                    store.clear()
                    client.signOut()
                    activeRepository = null
                    activeSession = null
                    state = GateState.Login
                },
                onJoinClass = {
                    joinCode = ""
                    joinError = null
                    joinDialog = true
                },
                onLoadQa = {
                    activeRepository?.loadQaFeed(current.data.classId)?.getOrThrow()
                        ?: error("班级会话已失效")
                },
                onAskQuestion = { body ->
                    activeRepository?.askQuestion(current.data.classId, body)?.getOrThrow()
                        ?: error("班级会话已失效")
                },
                onAnswerQuestion = { questionId, body ->
                    activeRepository?.answerQuestion(current.data.classId, questionId, body)?.getOrThrow()
                        ?: error("班级会话已失效")
                },
                onTaskJoinChanged = { task, join ->
                    val repository = activeRepository
                    val session = activeSession
                    if (repository != null && session != null && task.id > 0L) {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                if (join) repository.joinTask(current.data.classId, task.id)
                                else repository.leaveTask(current.data.classId, task.id)
                            }
                            refresh(session)
                        }
                    }
                },
            )
            is GateState.NeedsClass -> GateClassSetup(
                isTeacher = current.isTeacher,
                busy = current.busy,
                error = current.error,
                onSubmit = ::submitClass,
                onSwitchAccount = {
                    store.clear()
                    client.signOut()
                    activeRepository = null
                    activeSession = null
                    state = GateState.Login
                },
                onBack = onBack,
            )
            is GateState.Teacher -> CampusTeacherHost(
                data = current.data,
                onBack = onBack,
                onOpenWrongReview = onOpenWrongReview,
                onLoadWeekly = { start ->
                    activeRepository?.loadWeeklyReport(current.data.classId, start)?.getOrThrow()
                        ?: error("班级会话已失效")
                },
                onSwitchAccount = {
                    store.clear()
                    client.signOut()
                    activeRepository = null
                    activeSession = null
                    state = GateState.Login
                },
                onPublishTask = { draft ->
                    val repository = activeRepository
                    val session = activeSession
                    if (repository != null && session != null) {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                repository.createTask(
                                    classId = current.data.classId,
                                    title = draft.title,
                                    description = draft.description,
                                    taskType = draft.taskType,
                                    targetValue = draft.targetValue,
                                    targetUnit = draft.targetUnit,
                                    deadline = draft.deadline,
                                    points = draft.points,
                                )
                            }
                            refresh(session)
                        }
                    }
                },
                onWarningAction = { studentIds, statusValue ->
                    val repository = activeRepository
                    val session = activeSession
                    if (repository != null && session != null) {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                repository.warnBatch(current.data.classId, studentIds, statusValue)
                            }
                            refresh(session)
                        }
                    }
                },
            )
        }
        if (joinDialog) {
            AlertDialog(
                onDismissRequest = { if (!joinBusy) joinDialog = false },
                title = { Text("加入班级", style = studyText(17, FontWeight.ExtraBold, StudyColors.Ink)) },
                text = {
                    Column {
                        Text("输入老师给你的 6 位班级码。", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = joinCode,
                            onValueChange = { joinCode = it.uppercase().take(6); joinError = null },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("班级码", style = studyText(9, FontWeight.Normal, StudyColors.Soft)) },
                            textStyle = studyText(12, FontWeight.Bold, StudyColors.Ink),
                            shape = RoundedCornerShape(12.dp),
                        )
                        if (joinError != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(joinError!!, style = studyText(9, FontWeight.Medium, StudyColors.Red))
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !joinBusy && joinCode.length == 6,
                        onClick = {
                            val session = activeSession ?: return@TextButton
                            joinBusy = true
                            joinError = null
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching { client.joinClass(joinCode) }
                                }
                                joinBusy = false
                                result.onSuccess {
                                    joinDialog = false
                                    refresh(session)
                                }.onFailure {
                                    joinError = it.message ?: "加入失败"
                                }
                            }
                        },
                    ) { Text(if (joinBusy) "加入中…" else "加入") }
                },
                dismissButton = {
                    TextButton(onClick = { joinDialog = false }, enabled = !joinBusy) { Text("取消") }
                },
            )
        }
    }
}

@Composable
private fun GateClassSetup(
    isTeacher: Boolean,
    busy: Boolean,
    error: String?,
    onSubmit: (String) -> Unit,
    onSwitchAccount: () -> Unit,
    onBack: () -> Unit,
) {
    var value by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
            Text("‹ 返回", style = studyText(10, FontWeight.Medium, StudyColors.Soft))
        }
        Spacer(Modifier.height(18.dp))
        Text(
            if (isTeacher) "创建班级" else "加入班级",
            style = studyText(30, FontWeight.ExtraBold, StudyColors.Ink),
        )
        Text(
            if (isTeacher) "创建后会自动生成 6 位加入码，学生凭码入班。" else "输入老师给你的 6 位班级码。",
            style = studyText(10, FontWeight.Normal, StudyColors.Soft),
        )
        Spacer(Modifier.height(18.dp))
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it.take(if (isTeacher) 60 else 6) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = {
                    Text(
                        if (isTeacher) "班级名称" else "班级码",
                        style = studyText(9, FontWeight.Normal, StudyColors.Soft),
                    )
                },
                placeholder = {
                    Text(
                        if (isTeacher) "例如：2024 级数据结构 1 班" else "例如：PX2026",
                        style = studyText(9, FontWeight.Normal, StudyColors.Soft),
                    )
                },
                textStyle = studyText(11, FontWeight.Normal, StudyColors.Ink),
                shape = RoundedCornerShape(12.dp),
            )
            if (error != null) {
                Text(error, style = studyText(9, FontWeight.Medium, StudyColors.Red))
            }
            Button(
                onClick = { onSubmit(value.trim()) },
                enabled = !busy && value.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudyColors.Blue),
            ) {
                Text(
                    if (busy) "处理中…" else if (isTeacher) "创建班级" else "加入班级",
                    style = studyText(11, FontWeight.Bold, Color.White),
                )
            }
            TextButton(onClick = onSwitchAccount, modifier = Modifier.fillMaxWidth()) {
                Text("切换账号", style = studyText(9, FontWeight.Medium, StudyColors.Soft))
            }
        }
    }
}

@Composable
private fun GateLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = StudyColors.Blue)
            Spacer(Modifier.height(12.dp))
            Text("正在连接班级…", style = studyText(10, FontWeight.Normal, StudyColors.Soft))
        }
    }
}

@Composable
private fun GateError(
    message: String,
    onRetry: () -> Unit,
    onLogin: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("班级连接失败", style = studyText(22, FontWeight.ExtraBold, StudyColors.Ink))
        Spacer(Modifier.height(8.dp))
        Text(message, style = studyText(10, FontWeight.Normal, StudyColors.Soft), textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = StudyColors.Blue)) {
            Text("重试")
        }
        TextButton(onClick = onLogin) { Text("重新登录", color = StudyColors.Deep) }
        TextButton(onClick = onBack) { Text("返回", color = StudyColors.Soft) }
    }
}

@Composable
private fun GateLogin(
    baseUrl: String,
    email: String,
    password: String,
    busy: Boolean,
    onBaseUrlChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onStudentDemo: () -> Unit,
    onTeacherDemo: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
            Text("‹ 返回", style = studyText(10, FontWeight.Medium, StudyColors.Soft))
        }
        Spacer(Modifier.height(18.dp))
        Text("班级共学", style = studyText(32, FontWeight.ExtraBold, StudyColors.Ink))
        Text("连接真实班级，查看共学目标、排行和教师任务。", style = studyText(11, FontWeight.Normal, StudyColors.Soft))
        Spacer(Modifier.height(18.dp))
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = baseUrl,
                onValueChange = onBaseUrlChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("后端地址", style = studyText(9, FontWeight.Normal, StudyColors.Soft)) },
                textStyle = studyText(10, FontWeight.Normal, StudyColors.Ink),
                shape = RoundedCornerShape(12.dp),
            )
            Text("MuMu 本地调试用 http://127.0.0.1:8000（需 adb reverse）。", style = studyText(7, FontWeight.Normal, StudyColors.Soft))
            OutlinedTextField(
                value = email,
                onValueChange = onEmailChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("邮箱", style = studyText(9, FontWeight.Normal, StudyColors.Soft)) },
                textStyle = studyText(10, FontWeight.Normal, StudyColors.Ink),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(12.dp),
            )
            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("密码", style = studyText(9, FontWeight.Normal, StudyColors.Soft)) },
                textStyle = studyText(10, FontWeight.Normal, StudyColors.Ink),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(12.dp),
            )
            Button(
                onClick = onLogin,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudyColors.Blue),
            ) {
                Text(if (busy) "连接中…" else "登录并连接班级", style = studyText(11, FontWeight.Bold, Color.White))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onStudentDemo, modifier = Modifier.weight(1f)) {
                    Text("填学生演示账号", style = studyText(8, FontWeight.Medium, StudyColors.Deep))
                }
                TextButton(onClick = onTeacherDemo, modifier = Modifier.weight(1f)) {
                    Text("填教师演示账号", style = studyText(8, FontWeight.Medium, StudyColors.Deep))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "演示账号：student01@poxiao.demo / Student#2026；教师 teacher1@poxiao.demo / Teacher#2026",
            style = studyText(7, FontWeight.Normal, StudyColors.Soft),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
