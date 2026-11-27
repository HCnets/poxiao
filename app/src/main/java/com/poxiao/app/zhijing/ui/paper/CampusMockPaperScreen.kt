package com.poxiao.app.zhijing.ui.paper

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.R
import com.poxiao.app.zhijing.domain.paper.GradingMode
import com.poxiao.app.zhijing.domain.paper.MockAttempt
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.QuestionGrade
import com.poxiao.app.zhijing.ui.paper.tools.MockDraftStore
import com.poxiao.app.zhijing.ui.paper.tools.QuestionBankSettingsStore
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val MBlue = Color(0xFF3B7DF8)
private val MBlueDeep = Color(0xFF1F5FE0)
private val MBlueSoft = Color(0xFFEAF2FF)
private val MGreen = Color(0xFF4FAE74)
private val MGreenSoft = Color(0xFFE8F7EE)
private val MOrange = Color(0xFFF08A4B)
private val MOrangeSoft = Color(0xFFFFF0E2)
private val MRed = Color(0xFFE05A5A)
private val MInk = Color(0xFF17233A)
private val MSoft = Color(0xFF6B7890)
private val MBg = Color(0xFFF5F9FF)
private val MCard = Color.White
private val MLine = Color(0xFFE6EDF7)

/**
 * 模拟卷：考试模式。
 *
 * 开始页 → 逐题作答（自动保存草稿）→ 答题卡 → 交卷确认 → 得分/待判分。
 * 不写 FSRS 记忆状态，交卷时统一判分并落 attempts/answers。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusMockPaperScreen(
    mockPaperId: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    viewModel: PaperViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val bankSettings = remember { QuestionBankSettingsStore(context).load() }
    val draftStore = remember { MockDraftStore(context) }
    var started by remember(mockPaperId) { mutableStateOf(false) }
    var index by remember(mockPaperId) { mutableIntStateOf(0) }
    var remainingSeconds by remember(mockPaperId) { mutableIntStateOf(0) }
    var showCard by remember { mutableStateOf(false) }
    var showSubmit by remember { mutableStateOf(false) }
    var reviewing by remember(mockPaperId) { mutableStateOf(false) }
    var flagged by remember(mockPaperId) { mutableStateOf<Set<String>>(emptySet()) }
    val cardSheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(mockPaperId) { viewModel.openMockPaper(mockPaperId) }
    LaunchedEffect(state.mockActivePaper?.id) {
        val minutes = state.mockActivePaper?.durationMinutes ?: 90
        remainingSeconds = minutes * 60
    }
    LaunchedEffect(mockPaperId, state.mockActivePaper?.id) {
        if (bankSettings.autoSaveDraft && state.mockActivePaper?.id == mockPaperId && !state.mockFinished) {
            val draft = draftStore.load(mockPaperId)
            if (draft.isNotEmpty()) viewModel.restoreMockDraft(draft)
        }
    }
    LaunchedEffect(started, state.mockFinished) {
        if (!started || state.mockFinished) return@LaunchedEffect
        while (remainingSeconds > 0) {
            delay(1000)
            remainingSeconds -= 1
        }
        if (!state.mockFinished) {
            draftStore.clear(mockPaperId)
            viewModel.finishMockPaper()
        }
    }

    val paper = state.mockActivePaper
    val questions = state.mockQuestions
    val question = questions.getOrNull(index)
    val finished = state.mockFinished

    LaunchedEffect(finished, bankSettings.showAnswerAfterSubmit) {
        if (finished && bankSettings.showAnswerAfterSubmit && bankSettings.showExplanation && questions.isNotEmpty()) {
            reviewing = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MBg),
    ) {
        when {
            state.mockLoading || (paper == null && state.mockError == null) -> {
                Text(
                    "正在加载模拟卷…",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = MSoft),
                )
            }
            finished -> {
                if (reviewing && questions.isNotEmpty()) {
                    MReview(
                        paper = paper,
                        questions = questions,
                        grades = state.mockGrades,
                        answers = state.mockUserAnswers,
                        onBack = { reviewing = false },
                        showManualReminder = bankSettings.manualGradingReminder,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    MResult(
                        paper = paper,
                        attempt = state.mockAttempt,
                        grades = state.mockGrades.values.toList(),
                        canReview = questions.isNotEmpty() && bankSettings.showExplanation,
                        onReview = { reviewing = true },
                        onBack = onBack,
                        showManualReminder = bankSettings.manualGradingReminder,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            !started -> {
                MStart(
                    paper = paper,
                    onStart = { started = true },
                    onClose = onBack,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            question == null -> {
                MResult(
                    paper = paper,
                    attempt = state.mockAttempt,
                    grades = state.mockGrades.values.toList(),
                    canReview = questions.isNotEmpty() && bankSettings.showExplanation,
                    onReview = { reviewing = true },
                    onBack = onBack,
                    showManualReminder = bankSettings.manualGradingReminder,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                MExam(
                    paper = paper,
                    question = question,
                    index = index,
                    total = questions.size,
                    remainingSeconds = remainingSeconds,
                    answer = state.mockUserAnswers[question.id].orEmpty(),
                    flagged = question.id in flagged,
                    onToggleFlag = {
                        flagged = if (question.id in flagged) flagged - question.id else flagged + question.id
                    },
                    onAnswer = { value ->
                        viewModel.saveMockDraft(question.id, value)
                        if (bankSettings.autoSaveDraft) {
                            draftStore.save(mockPaperId, state.mockUserAnswers + (question.id to value))
                        }
                    },
                    onPrev = { if (index > 0) index-- },
                    onNext = { if (index < questions.lastIndex) index++ },
                    onCard = { showCard = true },
                    onSubmit = { showSubmit = true },
                    onClose = onBack,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (showCard && questions.isNotEmpty()) {
        ModalBottomSheet(
            onDismissRequest = { showCard = false },
            sheetState = cardSheet,
            containerColor = Color.White,
        ) {
            MAnswerCard(
                questions = questions,
                current = index,
                answers = state.mockUserAnswers,
                flagged = flagged,
                onSelect = {
                    index = it
                    showCard = false
                },
                onFlag = { id ->
                    flagged = if (id in flagged) flagged - id else flagged + id
                },
                onSubmit = {
                    showCard = false
                    showSubmit = true
                },
            )
        }
    }

    if (showSubmit) {
        AlertDialog(
            onDismissRequest = { showSubmit = false },
            icon = {
                Icon(Icons.Rounded.Star, contentDescription = null, tint = MBlue, modifier = Modifier.size(34.dp))
            },
            title = { Text("确认交卷？") },
            text = {
                Text(
                    "共 ${questions.size} 题，已作答 ${state.mockUserAnswers.count { it.value.isNotBlank() }} 题。交卷后将无法继续作答。",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = MSoft),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSubmit = false
                    draftStore.clear(mockPaperId)
                    viewModel.finishMockPaper()
                }) { Text("确认交卷", color = MBlue) }
            },
            dismissButton = {
                TextButton(onClick = { showSubmit = false }) { Text("再检查一下", color = MSoft) }
            },
        )
    }
}

@Composable
private fun MStart(
    paper: MockPaper?,
    onStart: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.home_campus_hero),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = 0.25f,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(MBg.copy(alpha = 0.4f), MBg))),
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = MInk)
                    }
                    Text(
                        "模拟卷作答",
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MInk,
                        ),
                    )
                    Spacer(Modifier.width(48.dp))
                }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MCard)
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MBlueSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Description, contentDescription = null, tint = MBlue, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            paper?.title ?: "模拟卷",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MInk,
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            paper?.courseName ?: "按原卷结构组卷",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = MSoft),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    MStat("${paper?.questionIds?.size ?: 0}", "题目数量", Modifier.weight(1f))
                    MStat("${paper?.durationMinutes ?: 90}", "考试时长/分钟", Modifier.weight(1f))
                    MStat(formatPaperScore(paper?.totalScore ?: 0.0), "总分", Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "考试说明",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MInk),
                )
                Text(
                    "1. 本卷为模拟考试，题目与真题难度、题型一致。\n2. 作答过程中可随时切换题目，系统自动保存答案。\n3. 交卷后无法继续作答，请确认后提交。",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, lineHeight = 18.sp, color = MSoft),
                )
            }
        }
        item {
            Button(
                onClick = onStart,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MBlue),
            ) {
                Text("开始作答", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            value,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MInk,
            ),
        )
        Text(
            label,
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = MSoft),
        )
    }
}

@Composable
private fun MExam(
    paper: MockPaper?,
    question: PaperQuestion,
    index: Int,
    total: Int,
    remainingSeconds: Int,
    answer: String,
    flagged: Boolean,
    onToggleFlag: () -> Unit,
    onAnswer: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onCard: () -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isChoice = question.options.isNotEmpty() &&
        question.type != PaperQuestionType.FILL &&
        question.type != PaperQuestionType.SHORT &&
        question.type != PaperQuestionType.CALC &&
        question.type != PaperQuestionType.PROOF
    val selectedIndices = remember(answer, question.type) {
        if (question.type == PaperQuestionType.TRUE_FALSE) {
            question.options.indexOfFirst { it == answer }.takeIf { it >= 0 }?.let { setOf(it) } ?: emptySet()
        } else {
            answer.uppercase().filter { it in 'A'..'Z' }.map { it - 'A' }.toSet()
        }
    }
    var selected by remember(question.id, answer) { mutableStateOf(selectedIndices) }
    var typed by remember(question.id, answer) {
        mutableStateOf(if (isChoice) "" else answer)
    }
    val isMulti = question.type == PaperQuestionType.MULTI_CHOICE

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color(0xFFEAF4FF), MBg)),
                )
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = MInk)
                }
                Text(
                    "模拟卷作答",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MInk,
                    ),
                )
                Text(
                    "答题卡",
                    modifier = Modifier
                        .clickable(onClick = onCard)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = MBlue),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "第 ${index + 1} / $total 题",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MInk),
                )
                Spacer(Modifier.weight(1f))
                Icon(Icons.Outlined.Timer, contentDescription = null, tint = MSoft, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    formatRemaining(remainingSeconds),
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 11.sp,
                        color = if (remainingSeconds < 300) MRed else MSoft,
                    ),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MCard)
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            paperQuestionTypeLabel(question.type),
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(MBlueSoft)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = MBlueDeep),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${formatPaperScore(question.score)} 分",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = MSoft),
                        )
                        Spacer(Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (flagged) MOrangeSoft else Color(0xFFF5F9FF))
                                .clickable(onClick = onToggleFlag)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (flagged) MOrange else MSoft,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                if (flagged) "已标记" else "标记",
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = 9.sp,
                                    color = if (flagged) MOrange else MSoft,
                                ),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        question.stem,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 17.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = MInk,
                        ),
                    )
                    Spacer(Modifier.height(12.dp))
                    if (isChoice) {
                        question.options.forEachIndexed { i, option ->
                            val active = i in selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) MBlueSoft else Color(0xFFF7FAFF))
                                    .clickable {
                                        val next = if (isMulti) {
                                            if (active) selected - i else selected + i
                                        } else {
                                            setOf(i)
                                        }
                                        selected = next
                                        onAnswer(
                                            if (question.type == PaperQuestionType.TRUE_FALSE) {
                                                question.options.getOrNull(next.firstOrNull() ?: 0).orEmpty()
                                            } else {
                                                next.sorted().joinToString("") { ('A' + it).toString() }
                                            },
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(if (active) MBlue else Color(0xFFEFF3FA)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        ('A' + i).toString(),
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) Color.White else MSoft,
                                        ),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    option,
                                    style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = MInk),
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = typed,
                            onValueChange = {
                                typed = it
                                onAnswer(it)
                            },
                            placeholder = {
                                Text("写下你的答案或关键步骤", style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = MSoft))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            shadowElevation = 10.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onPrev,
                    enabled = index > 0,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, if (index > 0) MBlue.copy(alpha = 0.4f) else MLine),
                ) {
                    Text(
                        "上一题",
                        modifier = Modifier.padding(vertical = 11.dp),
                        textAlign = TextAlign.Center,
                        style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = if (index > 0) MBlue else MSoft),
                    )
                }
                Surface(
                    onClick = if (index >= total - 1) onSubmit else onNext,
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(22.dp),
                    color = MBlue,
                ) {
                    Text(
                        if (index >= total - 1) "交卷" else "下一题",
                        modifier = Modifier.padding(vertical = 11.dp),
                        textAlign = TextAlign.Center,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun MAnswerCard(
    questions: List<PaperQuestion>,
    current: Int,
    answers: Map<String, String>,
    flagged: Set<String>,
    onSelect: (Int) -> Unit,
    onFlag: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "答题卡",
                modifier = Modifier.weight(1f),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MInk,
                ),
            )
            Text(
                "已答 ${answers.count { it.value.isNotBlank() }} / ${questions.size}",
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = MSoft),
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MChip("未作答", Color(0xFFEFF3FA), MSoft)
            MChip("已作答", MBlue, Color.White)
            MChip("标记", MOrangeSoft, MOrange)
        }
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(questions) { i, q ->
                val answered = answers[q.id].orEmpty().isNotBlank()
                val active = i == current
                val isFlagged = q.id in flagged
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            when {
                                active -> MBlueSoft
                                answered -> MBlue
                                else -> Color(0xFFF5F9FF)
                            },
                        )
                        .clickable { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${i + 1}",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                active -> MBlueDeep
                                answered -> Color.White
                                else -> MSoft
                            },
                        ),
                    )
                    if (isFlagged) {
                        Text(
                            "·",
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp),
                            style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = MOrange),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            shape = RoundedCornerShape(23.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MBlue),
        ) {
            Text("交卷", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MChip(label: String, background: Color, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(background),
        )
        Spacer(Modifier.width(3.dp))
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = color))
    }
}

@Composable
private fun MResult(
    paper: MockPaper?,
    attempt: MockAttempt?,
    grades: List<QuestionGrade>,
    canReview: Boolean,
    onReview: () -> Unit,
    onBack: () -> Unit,
    showManualReminder: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val correct = grades.count { it.correct == true }
    val manual = grades.count { it.correct == null && it.gradingMode == GradingMode.MANUAL }
    val objective = attempt?.objectiveScore ?: grades.sumOf { it.awardedScore }
    val total = paper?.totalScore ?: grades.sumOf { it.awardedScore }
    val pending = manual > 0
    val displayPending = pending && showManualReminder
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(30.dp))
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(if (displayPending) MOrangeSoft else MBlueSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (displayPending) Icons.Outlined.Timer else Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = if (displayPending) MOrange else MBlue,
                modifier = Modifier.size(44.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (displayPending) "部分题目待判分" else "本次得分",
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MInk,
            ),
        )
        Text(
            "${formatPaperScore(objective)} / ${formatPaperScore(total)}",
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MBlue,
            ),
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MCard)
                .padding(16.dp),
        ) {
            MStat("${paper?.questionIds?.size ?: grades.size}", "题目数量", Modifier.weight(1f))
            MStat("$correct", "正确题数", Modifier.weight(1f))
            MStat("${if (grades.isEmpty()) 0 else (correct * 100.0 / grades.size).roundToInt()}%", "正确率", Modifier.weight(1f))
        }
        if (displayPending) {
            Spacer(Modifier.height(10.dp))
            Text(
                "主观题已提交，待人工/智能批改；客观题得分 ${formatPaperScore(objective)} 分。",
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = MSoft),
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (canReview) {
                Button(
                    onClick = onReview,
                    modifier = Modifier
                        .weight(1.15f)
                        .height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MBlue),
                ) {
                    Text("查看解析", fontWeight = FontWeight.Bold)
                }
            }
            Button(
                onClick = onBack,
                modifier = Modifier
                    .weight(if (canReview) 0.85f else 1f)
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (canReview) Color(0xFFF1F5FB) else MBlue,
                    contentColor = if (canReview) MInk else Color.White,
                ),
            ) {
                Text(if (canReview) "返回" else "返回真题库", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MReview(
    paper: MockPaper?,
    questions: List<PaperQuestion>,
    grades: Map<String, QuestionGrade>,
    answers: Map<String, String>,
    onBack: () -> Unit,
    showManualReminder: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val ordered = paper?.questionIds
        ?.mapNotNull { id -> questions.firstOrNull { it.id == id } }
        ?.ifEmpty { questions }
        ?: questions
    val gradeList = grades.values.toList()
    val correct = gradeList.count { it.correct == true }
    val pending = gradeList.count { it.correct == null && it.gradingMode == GradingMode.MANUAL }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MBg),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFFEAF4FF), MBg))),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回成绩", tint = MInk)
                }
                Text(
                    "试卷解析",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MInk,
                    ),
                )
                Text(
                    "对 $correct / ${gradeList.size}",
                    modifier = Modifier.padding(end = 12.dp),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = MSoft),
                )
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MCard)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            paper?.title ?: "模拟卷",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MInk,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (pending > 0 && showManualReminder) "客观题已判分，$pending 道主观题待判分" else "客观题已判分",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = MSoft),
                        )
                    }
                    Text(
                        "${if (gradeList.isEmpty()) 0 else (correct * 100.0 / gradeList.size).roundToInt()}%",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MBlue,
                        ),
                    )
                }
            }
            itemsIndexed(items = ordered, key = { _, question -> question.id }) { reviewIndex, question ->
                MReviewCard(
                    sequence = reviewIndex + 1,
                    question = question,
                    grade = grades[question.id],
                    userAnswer = answers[question.id].orEmpty(),
                )
            }
        }
    }
}

@Composable
private fun MReviewCard(
    sequence: Int,
    question: PaperQuestion,
    grade: QuestionGrade?,
    userAnswer: String,
) {
    val pending = grade == null || grade.manual || grade.gradingMode == GradingMode.MANUAL
    val answered = userAnswer.isNotBlank()
    val correct = grade?.correct
    val statusText = when {
        pending -> "待判分"
        !answered -> "未作答"
        correct == true -> "答对"
        else -> "答错"
    }
    val statusColor = when {
        pending -> MOrange
        !answered -> MSoft
        correct == true -> MGreen
        else -> MRed
    }
    val statusBg = when {
        pending -> MOrangeSoft
        !answered -> Color(0xFFF1F5FB)
        correct == true -> MGreenSoft
        else -> Color(0xFFFDE8E8)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MCard)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(MBlueSoft),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$sequence",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MBlue,
                    ),
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                mTypeLabel(question.type),
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = MSoft),
                modifier = Modifier.weight(1f),
            )
            Text(
                statusText,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusBg)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                ),
            )
        }
        Spacer(Modifier.height(9.dp))
        Text(
            question.stem,
            style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, lineHeight = 20.sp, color = MInk),
        )
        Spacer(Modifier.height(9.dp))
        MReviewAnswerRow(
            "你的答案",
            userAnswer.ifBlank { "未作答" },
            when {
                !answered -> MSoft
                correct == false -> MRed
                else -> MInk
            },
        )
        Spacer(Modifier.height(4.dp))
        MReviewAnswerRow("正确答案", question.answer.ifBlank { "暂无" }, MGreen)
        if (question.explanation.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                "解析",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MSoft,
                ),
            )
            Text(
                question.explanation,
                style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, lineHeight = 18.sp, color = MSoft),
            )
        }
        if (grade != null && !pending) {
            Text(
                "${formatPaperScore(grade.awardedScore)} / ${formatPaperScore(question.score)} 分",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                textAlign = TextAlign.End,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                ),
            )
        }
    }
}

@Composable
private fun MReviewAnswerRow(label: String, value: String, valueColor: Color) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            label,
            modifier = Modifier.width(58.dp),
            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = MSoft),
        )
        Text(
            value,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = valueColor,
            ),
        )
    }
}

private fun mTypeLabel(type: PaperQuestionType): String = when (type) {
    PaperQuestionType.CHOICE -> "单选题"
    PaperQuestionType.MULTI_CHOICE -> "多选题"
    PaperQuestionType.TRUE_FALSE -> "判断题"
    PaperQuestionType.FILL -> "填空题"
    PaperQuestionType.CALC -> "计算题"
    PaperQuestionType.PROOF -> "证明题"
    PaperQuestionType.SHORT -> "简答题"
}

private fun formatRemaining(seconds: Int): String {    val safe = seconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) {
        "%02d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}
