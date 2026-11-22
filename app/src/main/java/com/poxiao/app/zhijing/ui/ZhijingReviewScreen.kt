package com.poxiao.app.zhijing.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.ui.dawn.Dawn
import com.poxiao.app.ui.dawn.DawnBackground
import com.poxiao.app.ui.dawn.DawnHairline
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.model.QuestionType
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.spirit.SpiritState
import com.poxiao.app.zhijing.ui.spirit.SpiritBadge
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dueFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

/**
 * 答题页：一屏一题，三档反馈，出处可回看。
 *
 * 设计原则：
 * - 不一次给一堆题，只给当前这一题；
 * - 答完立刻看到掌握度变化与下次复习时间；
 * - 任何答案都能点回原文，避免“AI 说的”无法核验。
 */
@Composable
internal fun ZhijingReviewScreen(
    session: ReviewSession,
    busy: Boolean,
    spiritState: SpiritState? = null,
    modifier: Modifier = Modifier,
    onGrade: (ReviewGrade, Long) -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    val question = session.current
    if (question == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    var selectedOption by remember(question.id) { mutableStateOf<String?>(null) }
    var showAnswer by remember(question.id) { mutableStateOf(false) }
    var typedAnswer by remember(question.id) { mutableStateOf("") }
    var showSource by remember { mutableStateOf(false) }
    val feedback = session.feedback
    val isChoice = question.type == QuestionType.SINGLE_CHOICE || question.type == QuestionType.TRUE_FALSE

    DawnBackground {
        Column(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "退出答题", tint = palette.ink)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "第 ${session.index + 1} / ${session.questions.size} 题",
                    style = Dawn.section.copy(fontSize = 18.sp),
                    color = Dawn.Ink,
                )
                Text(
                    "已答 ${session.answered} · 正确 ${session.correct}",
                    style = Dawn.label.copy(color = Dawn.InkSoft),
                )
            }
            Text(
                "${(session.progress * 100).toInt()}%",
                style = Dawn.label.copy(color = Dawn.Gold),
            )
        }
        LinearProgressIndicator(
            progress = { session.progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
            color = Dawn.Gold,
            trackColor = Dawn.Hairline,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                QuestionCard(
                    question = question,
                    selectedOption = selectedOption,
                    typedAnswer = typedAnswer,
                    showAnswer = showAnswer,
                    feedback = feedback,
                    onSelect = { option ->
                        if (feedback == null) selectedOption = option
                    },
                    onTypedAnswerChange = { typedAnswer = it },
                )
            }
            spiritState?.let { spirit ->
                item { SpiritBadge(state = spirit) }
            }
            if (feedback != null) {
                item { FeedbackCard(feedback = feedback) }
            }
            item {
                OutlinedButton(
                    onClick = { showSource = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.softText.copy(alpha = 0.35f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = palette.card,
                        contentColor = palette.ink,
                    ),
                ) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("查看出处")
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Dawn.PaperRaised.copy(alpha = 0.97f),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                DawnHairline()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            top = 10.dp,
                            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp,
                        ),
                ) {
                when {
                    feedback != null -> {
                        Button(
                            onClick = onNext,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (session.index + 1 >= session.questions.size) "完成这一轮" else "下一题")
                        }
                    }
                    isChoice -> {
                        Button(
                            onClick = {
                                val correct = selectedOption == question.answer
                                onGrade(
                                    if (correct) ReviewGrade.GOOD else ReviewGrade.AGAIN,
                                    System.currentTimeMillis() - session.shownAt,
                                )
                            },
                            enabled = !busy && selectedOption != null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("提交")
                        }
                    }
                    !showAnswer -> {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Button(
                                onClick = { showAnswer = true },
                                enabled = typedAnswer.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("核对答案")
                            }
                            TextButton(
                                onClick = { showAnswer = true },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    "想不起来，直接看答案",
                                    color = palette.softText,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GradeButton(
                                modifier = Modifier.weight(1f),
                                label = "忘了",
                                color = palette.warning,
                                enabled = !busy,
                                onClick = {
                                    onGrade(
                                        ReviewGrade.AGAIN,
                                        System.currentTimeMillis() - session.shownAt,
                                    )
                                },
                            )
                            GradeButton(
                                modifier = Modifier.weight(1f),
                                label = "模糊",
                                color = palette.secondary,
                                enabled = !busy,
                                onClick = {
                                    onGrade(
                                        ReviewGrade.HARD,
                                        System.currentTimeMillis() - session.shownAt,
                                    )
                                },
                            )
                            GradeButton(
                                modifier = Modifier.weight(1f),
                                label = "记得",
                                color = palette.primary,
                                enabled = !busy,
                                onClick = {
                                    onGrade(
                                        ReviewGrade.GOOD,
                                        System.currentTimeMillis() - session.shownAt,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
    }

    if (showSource) {
        SourceDialog(
            question = question,
            onDismiss = { showSource = false },
        )
    }
}
}

@Composable
private fun QuestionCard(
    question: Question,
    selectedOption: String?,
    typedAnswer: String,
    showAnswer: Boolean,
    feedback: ReviewFeedback?,
    onSelect: (String) -> Unit,
    onTypedAnswerChange: (String) -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    val isChoice = question.type == QuestionType.SINGLE_CHOICE || question.type == QuestionType.TRUE_FALSE
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Dawn.PaperRaised),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(0.8.dp, Dawn.Hairline),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                when (question.type) {
                    QuestionType.CLOZE -> "填空"
                    QuestionType.SINGLE_CHOICE -> "选择"
                    QuestionType.TRUE_FALSE -> "判断"
                },
                style = Dawn.label.copy(color = Dawn.Gold),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                question.stem,
                style = Dawn.title.copy(fontSize = 23.sp, lineHeight = 32.sp),
                color = Dawn.Ink,
            )
            Spacer(Modifier.height(14.dp))
            if (isChoice) {
                question.options.forEach { option ->
                    val selected = option == selectedOption
                    val isCorrect = option == question.answer
                    val container = when {
                        feedback != null && isCorrect -> Dawn.Jade.copy(alpha = 0.10f)
                        feedback != null && selected && !isCorrect -> Dawn.Vermilion.copy(alpha = 0.08f)
                        selected -> Dawn.Gold.copy(alpha = 0.12f)
                        else -> Color.Transparent
                    }
                    val outline = when {
                        feedback != null && isCorrect -> Dawn.Jade.copy(alpha = 0.45f)
                        selected -> Dawn.Gold.copy(alpha = 0.55f)
                        else -> Dawn.Hairline
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(container)
                            .border(BorderStroke(0.8.dp, outline), RoundedCornerShape(2.dp))
                            .clickable(enabled = feedback == null) { onSelect(option) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .then(
                                    if (selected) {
                                        Modifier.background(palette.primary, RoundedCornerShape(10.dp))
                                    } else {
                                        Modifier.border(
                                            BorderStroke(1.5.dp, palette.softText.copy(alpha = 0.55f)),
                                            RoundedCornerShape(10.dp),
                                        )
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(Color.White, RoundedCornerShape(4.dp)),
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            option,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink,
                            modifier = Modifier.weight(1f),
                        )
                        if (feedback != null && isCorrect) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "正确答案",
                                tint = palette.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else if (!showAnswer && feedback == null) {
                OutlinedTextField(
                    value = typedAnswer,
                    onValueChange = onTypedAnswerChange,
                    placeholder = { Text("写下关键词") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = zhijingFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "先在心里回忆，再核对答案；能写出来，才是真的记住。",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.softText,
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.primary.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "答案",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.softText,
                        )
                        Text(
                            question.answer,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primary,
                        )
                    }
                }
                if (typedAnswer.isNotBlank() && feedback == null) {
                    Spacer(Modifier.height(10.dp))
                    val matched = typedAnswerMatches(typedAnswer, question.answer)
                    Text(
                        if (matched) {
                            "你的作答与答案一致"
                        } else {
                            "你的作答「$typedAnswer」与答案不一致，看完答案再自评。"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (matched) palette.primary else palette.warning,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedbackCard(feedback: ReviewFeedback) {
    val palette = PoxiaoThemeState.palette
    val due = Instant.ofEpochMilli(feedback.nextDueAt)
        .atZone(ZoneId.systemDefault())
        .toLocalDateTime()
        .format(dueFormatter)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (feedback.correct) {
                palette.primary.copy(alpha = 0.10f)
            } else {
                palette.warning.copy(alpha = 0.12f)
            },
        ),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                if (feedback.correct) "答对了" else "答错了，没关系",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                feedback.text,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.softText,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "当前掌握度 ${(feedback.mastery * 100).toInt()}% · 下次复习 $due",
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary,
            )
        }
    }
}

@Composable
private fun GradeButton(
    modifier: Modifier = Modifier,
    label: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = Color.White,
        ),
    ) {
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun SourceDialog(
    question: Question,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("出处") },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp)) {
                Text(
                    highlightAnswer(question.sourceExcerpt, question.answer),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "答案必须在原文中能定位，否则这道题不会进入复习队列。",
                    style = MaterialTheme.typography.labelSmall,
                    color = PoxiaoThemeState.palette.softText,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("知道了") }
        },
    )
}

private fun highlightAnswer(excerpt: String, answer: String): AnnotatedString {
    val index = excerpt.indexOf(answer)
    if (index < 0 || answer.isBlank()) return AnnotatedString(excerpt)
    return buildAnnotatedString {
        append(excerpt.substring(0, index))
        withStyle(
            SpanStyle(
                background = Color(0x33D9A441),
                fontWeight = FontWeight.Bold,
            ),
        ) {
            append(answer)
        }
        append(excerpt.substring(index + answer.length))
    }
}

/** 自评辅助：忽略标点/空格/大小写后做包含匹配，只提示对错，不替代用户自评。 */
internal fun typedAnswerMatches(typed: String, answer: String): Boolean {
    val normalizedTyped = typed.filter { it.isLetterOrDigit() }.lowercase()
    val normalizedAnswer = answer.filter { it.isLetterOrDigit() }.lowercase()
    if (normalizedTyped.isEmpty() || normalizedAnswer.isEmpty()) return false
    return normalizedTyped.contains(normalizedAnswer) || normalizedAnswer.contains(normalizedTyped)
}
