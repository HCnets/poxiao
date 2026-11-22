package com.poxiao.app.zhijing.ui.paper

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.domain.paper.GradingMode
import com.poxiao.app.zhijing.domain.paper.MockAttempt
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.QuestionGrade
import kotlin.math.roundToInt

/**
 * 模拟卷作答页：一题一屏，客观题自动判分，主观题标记待人工复核。
 *
 * 不写 FSRS 记忆状态，避免把“模拟卷”误当成日常复习；完成后只保存 attempts/answers。
 */
@Composable
fun MockPaperScreen(
    mockPaperId: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    viewModel: PaperViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    val palette = PoxiaoThemeState.palette

    LaunchedEffect(mockPaperId) { viewModel.openMockPaper(mockPaperId) }
    androidx.activity.compose.BackHandler(onBack = onBack)

    val paper = state.mockActivePaper
    val questions = state.mockQuestions
    val grades = state.mockGrades
    var questionIndex by remember(paper?.id) { mutableStateOf(0) }
    val current = questions.getOrNull(questionIndex)
    var typedAnswer by remember(current?.id) { mutableStateOf("") }
    var selectedOptions by remember(current?.id) { mutableStateOf<Set<Int>>(emptySet()) }

    val isMulti = current?.type == PaperQuestionType.MULTI_CHOICE
    val isChoice = current?.type == PaperQuestionType.CHOICE ||
        current?.type == PaperQuestionType.MULTI_CHOICE ||
        current?.type == PaperQuestionType.TRUE_FALSE
    val answerText = if (isChoice) {
        selectedOptions.sorted().joinToString("") { ('A' + it).toString() }
    } else {
        typedAnswer.trim()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        PaperPageHeader(
            title = "模拟卷",
            subtitle = paper?.let {
                "${it.title} · ${questions.size} 题 · 建议 ${it.durationMinutes} 分钟"
            } ?: "按原卷结构组卷，客观题自动判分",
            onBack = onBack,
        )

        val answered = grades.size
        val total = questions.size.coerceAtLeast(1)
        LinearProgressIndicator(
            progress = { answered.toFloat() / total },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
            color = palette.primary,
            trackColor = palette.cardBorder.copy(alpha = 0.3f),
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Text(
            text = if (state.mockFinished) "已交卷" else "已答 $answered / ${questions.size} 题",
            style = MaterialTheme.typography.labelSmall,
            color = palette.softText,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            state.mockError?.let { error ->
                item {
                    PaperNoticeCard(text = error, isError = true, onDismiss = viewModel::clearMockFeedback)
                }
            }
            when {
                state.mockLoading -> item {
                    PaperLoadingCard("正在加载模拟卷")
                }
                state.mockFinished -> item {
                    MockResultCard(
                        paper = paper,
                        attempt = state.mockAttempt,
                        grades = grades.values.toList(),
                    )
                }
                current != null -> item {
                    MockQuestionCard(
                        index = questionIndex,
                        question = current,
                        selectedOptions = selectedOptions,
                        typedAnswer = typedAnswer,
                        grade = grades[current.id],
                        onToggleOption = { optionIndex ->
                            selectedOptions = if (isMulti) {
                                if (optionIndex in selectedOptions) selectedOptions - optionIndex
                                else selectedOptions + optionIndex
                            } else {
                                setOf(optionIndex)
                            }
                        },
                        onTypedAnswerChange = { typedAnswer = it },
                    )
                }
                questions.isNotEmpty() -> item {
                    MockResultCard(
                        paper = paper,
                        attempt = null,
                        grades = grades.values.toList(),
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.card,
            tonalElevation = 4.dp,
            shadowElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                when {
                    state.mockFinished -> Button(
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("返回真题库")
                    }
                    current == null && questions.isNotEmpty() -> Button(
                        onClick = viewModel::finishMockPaper,
                        enabled = !state.mockBuilding,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (state.mockBuilding) "正在计分…" else "完成并计分")
                    }
                    current != null && grades[current.id] != null -> Button(
                        onClick = {
                            questionIndex = (questionIndex + 1).coerceAtMost(questions.size)
                            typedAnswer = ""
                            selectedOptions = emptySet()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (questionIndex + 1 >= questions.size) "完成作答" else "下一题")
                    }
                    current != null -> Button(
                        onClick = {
                            viewModel.submitMockAnswer(current.id, answerText)
                        },
                        enabled = answerText.isNotBlank() && !state.mockBuilding,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("提交答案")
                    }
                    else -> Button(
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("返回真题库")
                    }
                }
            }
        }
    }
}

@Composable
private fun MockQuestionCard(
    index: Int,
    question: PaperQuestion,
    selectedOptions: Set<Int>,
    typedAnswer: String,
    grade: QuestionGrade?,
    onToggleOption: (Int) -> Unit,
    onTypedAnswerChange: (String) -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    val isChoice = question.options.isNotEmpty() &&
        question.type != PaperQuestionType.FILL &&
        question.type != PaperQuestionType.SHORT &&
        question.type != PaperQuestionType.CALC &&
        question.type != PaperQuestionType.PROOF

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "第 ${index + 1} 题",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                )
                Spacer(Modifier.width(8.dp))
                PaperPill(text = paperQuestionTypeLabel(question.type), tint = palette.primary)
                if (question.score > 0) {
                    Spacer(Modifier.width(6.dp))
                    PaperPill(text = "${formatPaperScore(question.score)} 分", tint = palette.secondary)
                }
                Spacer(Modifier.weight(1f))
                grade?.let {
                    val tint = when (it.correct) {
                        true -> palette.primary
                        false -> palette.warning
                        null -> palette.softText
                    }
                    PaperPill(
                        text = when (it.correct) {
                            true -> "答对"
                            false -> "答错"
                            null -> "待判分"
                        },
                        tint = tint,
                    )
                }
            }
            Text(
                question.stem,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.ink,
            )
            if (isChoice) {
                question.options.forEachIndexed { optionIndex, option ->
                    val selected = optionIndex in selectedOptions
                    val isCorrectOption = grade != null && optionMatches(question, optionIndex)
                    val container = when {
                        grade != null && isCorrectOption -> palette.primary.copy(alpha = 0.14f)
                        selected -> palette.secondary.copy(alpha = 0.14f)
                        else -> palette.backgroundTop.copy(alpha = 0.55f)
                    }
                    val outline = when {
                        grade != null && isCorrectOption -> palette.primary.copy(alpha = 0.55f)
                        selected -> palette.secondary.copy(alpha = 0.65f)
                        else -> palette.ink.copy(alpha = 0.10f)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(container)
                            .border(BorderStroke(1.dp, outline), RoundedCornerShape(14.dp))
                            .clickable(enabled = grade == null) { onToggleOption(optionIndex) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${('A' + optionIndex)}.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            option,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.ink,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = typedAnswer,
                    onValueChange = onTypedAnswerChange,
                    enabled = grade == null,
                    placeholder = { Text("写下你的答案或关键步骤") },
                    shape = RoundedCornerShape(14.dp),
                    colors = paperFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            grade?.let {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.primary.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "参考答案",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.softText,
                        )
                        Text(
                            it.expected.ifBlank { "未提供答案" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.ink,
                        )
                        if (question.explanation.isNotBlank()) {
                            Text(
                                question.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.softText,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MockResultCard(
    paper: MockPaper?,
    attempt: MockAttempt?,
    grades: List<QuestionGrade>,
) {
    val palette = PoxiaoThemeState.palette
    val correct = grades.count { it.correct == true }
    val wrong = grades.count { it.correct == false }
    val manual = grades.count { it.correct == null && it.gradingMode == GradingMode.MANUAL }
    val objective = attempt?.objectiveScore ?: grades.sumOf { it.awardedScore }
    val totalScore = paper?.totalScore ?: grades.sumOf { it.awardedScore }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (attempt != null) "本次模拟结果" else "答完所有题目后计分",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    formatPaperScore(objective),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.primary,
                )
                Text(
                    " / ${formatPaperScore(totalScore)} 分",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.softText,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ResultTile("答对", correct.toString(), Modifier.weight(1f))
                ResultTile("答错", wrong.toString(), Modifier.weight(1f))
                ResultTile("待判分", manual.toString(), Modifier.weight(1f))
            }
            Text(
                if (manual > 0) {
                    "客观题已自动判分；$manual 道主观题标记为待判分，可在复盘时人工核对。"
                } else {
                    "全部题目已自动判分。主观题不写回日常记忆曲线，避免影响期末排课。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
        }
    }
}

@Composable
private fun ResultTile(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = PoxiaoThemeState.palette
    Column(
        modifier = modifier
            .background(palette.backgroundBottom.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = palette.primary,
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.softText)
    }
}

private fun optionMatches(question: PaperQuestion, optionIndex: Int): Boolean {
    val letter = ('A' + optionIndex).toString()
    return question.answer.uppercase().trim().contains(letter)
}

@Composable
private fun paperFieldColors() = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
    focusedTextColor = PoxiaoThemeState.palette.ink,
    unfocusedTextColor = PoxiaoThemeState.palette.ink,
    focusedContainerColor = PoxiaoThemeState.palette.card,
    unfocusedContainerColor = PoxiaoThemeState.palette.card,
    focusedBorderColor = PoxiaoThemeState.palette.primary,
    unfocusedBorderColor = PoxiaoThemeState.palette.softText.copy(alpha = 0.38f),
    focusedLabelColor = PoxiaoThemeState.palette.primary,
    unfocusedLabelColor = PoxiaoThemeState.palette.softText,
    cursorColor = PoxiaoThemeState.palette.primary,
)
