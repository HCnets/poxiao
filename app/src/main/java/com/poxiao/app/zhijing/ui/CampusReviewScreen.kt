package com.poxiao.app.zhijing.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.R
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.model.QuestionType
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private val QBlue = Color(0xFF3B7DF8)
private val QBlueDeep = Color(0xFF1F5FE0)
private val QBlueSoft = Color(0xFFEAF2FF)
private val QGreen = Color(0xFF4FAE74)
private val QGreenSoft = Color(0xFFE8F7EE)
private val QRed = Color(0xFFE05A5A)
private val QRedSoft = Color(0xFFFDE8E8)
private val QInk = Color(0xFF17233A)
private val QSoft = Color(0xFF6B7890)
private val QBg = Color(0xFFF5F9FF)
private val QCard = Color.White
private val QLine = Color(0xFFE6EDF7)

private val dueFormat = DateTimeFormatter.ofPattern("MM月dd日")

/**
 * 答题页：一题一屏，客观题自动判分，主观题自评。
 *
 * 版式对齐首页/日课的蓝白校园系统；题干、选项、反馈、掌握度、下次复习都是真数据。
 */
@Composable
internal fun CampusReviewScreen(
    session: ReviewSession,
    busy: Boolean,
    modifier: Modifier = Modifier,
    onGrade: (ReviewGrade, Long) -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val question = session.current
    if (question == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    var selectedOption by remember(question.id) { mutableStateOf<String?>(null) }
    var typedAnswer by remember(question.id) { mutableStateOf("") }
    var revealed by remember(question.id) { mutableStateOf(false) }
    var showSource by remember { mutableStateOf(false) }
    val feedback = session.feedback
    val isChoice = question.type == QuestionType.SINGLE_CHOICE || question.type == QuestionType.TRUE_FALSE
    val isMulti = false

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(QBg),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 108.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                QHeader(onClose = onClose)
            }
            item {
                QProgress(session = session)
            }
            item {
                QQuestionCard(
                    question = question,
                    selectedOption = selectedOption,
                    typedAnswer = typedAnswer,
                    revealed = revealed || feedback != null,
                    isChoice = isChoice,
                    isMulti = isMulti,
                    busy = busy,
                    feedbackCorrect = feedback?.correct,
                    onSelect = { if (feedback == null) selectedOption = it },
                    onTypedAnswerChange = { typedAnswer = it },
                    onSubmitChoice = {
                        val correct = selectedOption == question.answer
                        onGrade(
                            if (correct) ReviewGrade.GOOD else ReviewGrade.AGAIN,
                            System.currentTimeMillis() - session.shownAt,
                        )
                    },
                    onReveal = { revealed = true },
                    onShowSource = { showSource = true },
                )
            }
            if (feedback != null) {
                item {
                    QFeedbackCard(
                        question = question,
                        feedback = feedback,
                        onShowSource = { showSource = true },
                    )
                }
                item {
                    QMasteryRow(
                        feedback = feedback,
                    )
                }
            } else if (revealed && !isChoice) {
                item {
                    QSelfGradeCard(
                        busy = busy,
                        onGrade = { grade ->
                            onGrade(grade, System.currentTimeMillis() - session.shownAt)
                        },
                    )
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }

        if (feedback != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                color = Color.White,
                shadowElevation = 8.dp,
            ) {
                Button(
                    onClick = onNext,
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = QBlue),
                ) {
                    Text(
                        if (session.index + 1 >= session.questions.size) "完成这一轮" else "下一题",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }

    if (showSource) {
        SourceDialog(question = question, onDismiss = { showSource = false })
    }
}

@Composable
private fun QHeader(onClose: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(116.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.30f,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(QBg.copy(alpha = 0.55f), QBg),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = QInk)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "南工破晓",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = QInk,
                    ),
                )
                Text(
                    "让每一次努力 都看见方向",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = QSoft),
                )
            }
            Spacer(Modifier.width(48.dp))
        }
    }
}

@Composable
private fun QProgress(session: ReviewSession) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(QCard)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "第 ${session.index + 1} 题 / ${session.questions.size} 题",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = QInk,
                ),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE8F0FD)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(session.progress.coerceIn(0f, 1f))
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(QBlue),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "${(session.progress * 100).roundToInt()}%",
                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = QSoft),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Edit, contentDescription = null, tint = QSoft, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                "已答 ${session.answered} 题",
                style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = QSoft),
            )
            Text(
                "   |   ",
                style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = QLine),
            )
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = QSoft, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                "掌握 ${session.correct} 题",
                style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = QSoft),
            )
        }
    }
}

@Composable
private fun QQuestionCard(
    question: Question,
    selectedOption: String?,
    typedAnswer: String,
    revealed: Boolean,
    isChoice: Boolean,
    isMulti: Boolean,
    busy: Boolean,
    feedbackCorrect: Boolean?,
    onSelect: (String) -> Unit,
    onTypedAnswerChange: (String) -> Unit,
    onSubmitChoice: () -> Unit,
    onReveal: () -> Unit,
    onShowSource: () -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(QCard)
            .padding(18.dp),
    ) {
        Text(
            when (question.type) {
                QuestionType.SINGLE_CHOICE -> "今日学习 · 单选题"
                QuestionType.TRUE_FALSE -> "今日学习 · 判断题"
                QuestionType.CLOZE -> "今日学习 · 填空题"
            },
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(QBlueSoft)
                .padding(horizontal = 8.dp, vertical = 3.dp),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = QBlueDeep,
            ),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            question.stem,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 21.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                color = QInk,
            ),
        )
        Spacer(Modifier.height(14.dp))
        if (isChoice) {
            question.options.forEachIndexed { index, option ->
                val selected = option == selectedOption
                val correct = option == question.answer
                val container = when {
                    feedbackCorrect != null && correct -> QGreenSoft
                    feedbackCorrect == null && selected -> QBlueSoft
                    else -> Color(0xFFF7FAFF)
                }
                val border = when {
                    feedbackCorrect != null && correct -> QGreen.copy(alpha = 0.55f)
                    feedbackCorrect == null && selected -> QBlue
                    else -> QLine
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(container)
                        .border(BorderStroke(1.dp, border), RoundedCornerShape(14.dp))
                        .clickable(enabled = feedbackCorrect == null && !busy) { onSelect(option) }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (selected) QBlueSoft else Color(0xFFEFF3FA)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            ('A' + index).toString(),
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) QBlueDeep else QSoft,
                            ),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        option,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = QInk,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (feedbackCorrect != null && correct) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "正确答案",
                            tint = QGreen,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            if (feedbackCorrect == null) {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onSubmitChoice,
                    enabled = selectedOption != null && !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = QBlue,
                        disabledContainerColor = Color(0xFFDCE8FA),
                        disabledContentColor = Color(0xFF8FA3C2),
                    ),
                ) {
                    Text(
                        "提交答案",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        } else if (feedbackCorrect == null) {
            androidx.compose.material3.OutlinedTextField(
                value = typedAnswer,
                onValueChange = onTypedAnswerChange,
                enabled = !revealed && !busy,
                placeholder = {
                    Text(
                        "写下你的答案或关键词",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = QSoft),
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            if (!revealed) {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onReveal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = QBlue),
                ) {
                    Text("核对答案")
                }
                Text(
                    "想不起来？直接点“核对答案”也可以。",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    textAlign = TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = QSoft),
                )
            } else {
                Spacer(Modifier.height(12.dp))
                QAnswerBlock(question = question)
            }
        }
    }
}

@Composable
private fun QAnswerBlock(question: Question) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(QGreenSoft)
            .padding(14.dp),
    ) {
        Text(
            "参考答案",
            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = QSoft),
        )
        Text(
            question.answer,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = QGreen,
            ),
        )
        if (question.explanation.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                question.explanation,
                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, lineHeight = 18.sp, color = QSoft),
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QFeedbackCard(
    question: Question,
    feedback: ReviewFeedback,
    onShowSource: () -> Unit,
) {
    val correct = feedback.correct
    val selfGraded = question.type == QuestionType.CLOZE
    val accent = when {
        selfGraded -> QBlue
        correct -> QGreen
        else -> QRed
    }
    val background = when {
        selfGraded -> QBlueSoft
        correct -> QGreenSoft
        else -> QRedSoft
    }
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(background)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                when {
                    selfGraded -> Icons.Outlined.MenuBook
                    correct -> Icons.Rounded.CheckCircle
                    else -> Icons.Outlined.Close
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    selfGraded -> "已核对参考答案"
                    correct -> "回答正确！"
                    else -> "答错了，没关系"
                },
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                ),
                modifier = Modifier.weight(1f),
            )
            Surface(
                onClick = onShowSource,
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.75f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.MenuBook, contentDescription = null, tint = QBlue, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "查看出处",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBlue),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "正确答案",
                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = QSoft),
            )
            Spacer(Modifier.width(10.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.7f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    question.answer,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = QGreen,
                    ),
                )
            }
        }
        val explanation = question.explanation.removePrefix("出处：").trim()
        if (explanation.isNotBlank() && explanation != question.sourceExcerpt.trim()) {
            Spacer(Modifier.height(10.dp))
            Text(
                "解析",
                style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = QSoft),
            )
            Text(
                explanation,
                style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, lineHeight = 20.sp, color = QInk),
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.55f))
                .clickable(onClick = onShowSource)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.MenuBook, contentDescription = null, tint = QSoft, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    "出处",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QSoft),
                )
                Text(
                    question.sourceExcerpt,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = QSoft),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QMasteryRow(feedback: ReviewFeedback) {
    val due = Instant.ofEpochMilli(feedback.nextDueAt).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val days = ChronoUnit.DAYS.between(LocalDate.now(), due.toLocalDate()).coerceAtLeast(0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(QCard)
                .padding(14.dp),
        ) {
            Text(
                "掌握度变化",
                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QInk),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(QLine),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(feedback.mastery.toFloat().coerceIn(0f, 1f))
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(QBlue),
                    )
                }
                Spacer(Modifier.width(8.dp))
                val before = feedback.previousMastery
                Text(
                    if (before != null) {
                        "${(before * 100).roundToInt()}% → ${(feedback.mastery * 100).roundToInt()}%"
                    } else if (feedback.mastery > 0.0) {
                        "首次 → ${(feedback.mastery * 100).roundToInt()}%"
                    } else {
                        "0%"
                    },
                    style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QInk),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(0.8f)
                .clip(RoundedCornerShape(18.dp))
                .background(QCard)
                .padding(14.dp),
        ) {
            Text(
                "下次复习时间",
                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QInk),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (days == 0L) "今天" else "$days 天后",
                style = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = QBlue),
            )
            Text(
                due.toLocalDate().format(dueFormat),
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = QSoft),
            )
        }
    }
}

@Composable
private fun QSelfGradeCard(
    busy: Boolean,
    onGrade: (ReviewGrade) -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(QCard)
            .padding(14.dp),
    ) {
        Text(
            "你对这道题的掌握程度是？",
            style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QInk),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GradeTile(
                label = "忘了",
                hint = "完全不记得",
                color = QRed,
                background = QRedSoft,
                onClick = { onGrade(ReviewGrade.AGAIN) },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            )
            GradeTile(
                label = "模糊",
                hint = "有点印象",
                color = QBlue,
                background = QBlueSoft,
                onClick = { onGrade(ReviewGrade.HARD) },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            )
            GradeTile(
                label = "记得",
                hint = "已经掌握",
                color = QGreen,
                background = QGreenSoft,
                onClick = { onGrade(ReviewGrade.GOOD) },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun GradeTile(
    label: String,
    hint: String,
    color: Color,
    background: Color,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            label,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = color,
            ),
        )
        Text(
            hint,
            style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = QSoft),
            maxLines = 1,
        )
    }
}
