package com.poxiao.app.zhijing.ui.classroom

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import com.poxiao.app.classroom.ClassroomApiClient
import com.poxiao.app.classroom.ClassroomSummary
import com.poxiao.app.classroom.ClassroomValidation
import com.poxiao.app.classroom.QaAnswer
import com.poxiao.app.classroom.QaFeed
import com.poxiao.app.classroom.QaQuestion
import com.poxiao.app.ui.theme.PoxiaoThemeState
import kotlinx.coroutines.launch

/**
 * 匿名同学问答。
 *
 * 服务端只返回匿名代号，端侧不请求也不保存真实姓名。教师端不进入此页面，
 * 以避免在任何教师界面展示问答正文。
 */
@Composable
internal fun PeerQaScreen(
    client: ClassroomApiClient,
    classSummary: ClassroomSummary,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    val scope = rememberCoroutineScope()
    var feed by remember { mutableStateOf<QaFeed?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var reportTarget by remember { mutableStateOf<ReportTarget?>(null) }

    suspend fun load() {
        loading = true
        error = null
        try {
            feed = client.listQuestions(classSummary.id)
        } catch (failure: Exception) {
            error = failure.classroomMessage()
        } finally {
            loading = false
        }
    }

    LaunchedEffect(classSummary.id) { load() }

    ClassroomFrame(
        title = "匿名同学问答",
        subtitle = classSummary.name,
        onBack = onBack,
        modifier = modifier,
        actions = { ClassroomRefreshButton { scope.launch { load() } } },
    ) {
        when {
            loading && feed == null -> ClassroomLoadingState("正在加载匿名问答…")
            error != null && feed == null -> Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                ClassroomErrorState(error!!) { scope.launch { load() } }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item("intro") {
                    Text(
                        text = feed?.privacyNote
                            ?: "所有问题以匿名代号展示；请勿在内容中填写真实姓名、邮箱或联系方式。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText,
                    )
                }
                if (!message.isNullOrBlank()) {
                    item("message") {
                        Text(
                            text = message.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.primary,
                        )
                    }
                }
                if (error != null) {
                    item("error") { ClassroomInlineError(error.orEmpty()) }
                }
                item("ask") {
                    AskQuestionCard(
                        busy = busy,
                        onAsk = { body, onSuccess ->
                            scope.launch {
                                busy = true
                                error = null
                                message = null
                                try {
                                    client.askQuestion(classSummary.id, body)
                                    message = "问题已匿名发布"
                                    load()
                                    onSuccess()
                                } catch (failure: Exception) {
                                    error = failure.classroomMessage()
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    )
                }
                val questions = feed?.questions.orEmpty()
                if (questions.isEmpty()) {
                    item("empty") {
                        ClassroomEmptyState(
                            title = "还没有人提问",
                            detail = "把卡住你的地方写下来，同学和老师之外的匿名同伴会看到。",
                        )
                    }
                } else {
                    items(questions, key = { it.id }) { question ->
                        QuestionCard(
                            question = question,
                            busy = busy,
                            onAnswer = { body, onSuccess ->
                                scope.launch {
                                    busy = true
                                    error = null
                                    message = null
                                    try {
                                        client.answerQuestion(
                                            classSummary.id, question.id, body
                                        )
                                        message = "回答已匿名发布"
                                        load()
                                        onSuccess()
                                    } catch (failure: Exception) {
                                        error = failure.classroomMessage()
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            onReport = { type, id -> reportTarget = ReportTarget(type, id) },
                        )
                    }
                }
            }
        }
    }

    reportTarget?.let { target ->
        ReportReasonDialog(
            target = target,
            onDismiss = { reportTarget = null },
            onReason = { reason ->
                reportTarget = null
                scope.launch {
                    busy = true
                    error = null
                    message = null
                    try {
                        if (target.type == "question") {
                            client.reportQuestion(classSummary.id, target.id, reason)
                        } else {
                            client.reportAnswer(classSummary.id, target.id, reason)
                        }
                        message = "举报已提交；教师审核时只看到举报原因，不会看到正文。"
                    } catch (failure: Exception) {
                        error = failure.classroomMessage()
                    } finally {
                        busy = false
                    }
                }
            },
        )
    }
}

private data class ReportTarget(val type: String, val id: Long)

@Composable
private fun AskQuestionCard(
    busy: Boolean,
    onAsk: (body: String, onSuccess: () -> Unit) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    ClassroomSectionCard(
        title = "提一个匿名问题",
        subtitle = "请描述具体卡点，不要写真实姓名、邮箱或联系方式。",
    ) {
        ClassroomTextField(
            value = draft,
            onValueChange = {
                draft = it.take(500)
                localError = null
            },
            label = "问题内容",
            placeholder = "例如：这道题的边界条件怎么判断？",
            singleLine = false,
            minLines = 3,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${draft.length}/500",
                style = MaterialTheme.typography.labelSmall,
                color = PoxiaoThemeState.palette.softText,
            )
            Spacer(modifier = Modifier.weight(1f))
            ClassroomPrimaryButton(
                text = if (busy) "发布中…" else "匿名发布",
                onClick = {
                    val bodyError = ClassroomValidation.questionBodyError(draft)
                    localError = bodyError
                    if (bodyError == null) {
                        onAsk(draft.trim()) { draft = "" }
                    }
                },
                enabled = !busy,
            )
        }
        if (!localError.isNullOrBlank()) {
            ClassroomInlineError(localError.orEmpty())
        }
    }
}

@Composable
private fun QuestionCard(
    question: QaQuestion,
    busy: Boolean,
    onAnswer: (body: String, onSuccess: () -> Unit) -> Unit,
    onReport: (type: String, id: Long) -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    var answering by remember(question.id) { mutableStateOf(false) }
    var draft by remember(question.id) { mutableStateOf("") }
    var localError by remember(question.id) { mutableStateOf<String?>(null) }

    ClassroomSectionCard(
        title = question.alias,
        subtitle = question.createdAt,
    ) {
        Text(
            text = question.body,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.ink,
        )
        question.answers.forEach { answer ->
            AnswerRow(answer = answer, onReport = { onReport("answer", answer.id) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { answering = !answering }, enabled = !busy) {
                Text(if (answering) "收起回答" else "写回答")
            }
            TextButton(onClick = { onReport("question", question.id) }, enabled = !busy) {
                Text("举报", color = palette.warning)
            }
        }
        if (answering) {
            ClassroomTextField(
                value = draft,
                onValueChange = {
                    draft = it.take(500)
                    localError = null
                },
                label = "匿名回答",
                placeholder = "给出一个可执行的思路，不要透露个人信息。",
                singleLine = false,
                minLines = 2,
            )
            if (!localError.isNullOrBlank()) {
                ClassroomInlineError(localError.orEmpty())
            }
            ClassroomSecondaryButton(
                text = if (busy) "发布中…" else "发布回答",
                onClick = {
                    val bodyError = ClassroomValidation.answerBodyError(draft)
                    localError = bodyError
                    if (bodyError == null) {
                        onAnswer(draft.trim()) {
                            draft = ""
                            answering = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            )
        }
    }
}

@Composable
private fun AnswerRow(answer: QaAnswer, onReport: () -> Unit) {
    val palette = PoxiaoThemeState.palette
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.cardGlow, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = answer.alias,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = answer.createdAt,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                )
            }
            Text(
                text = answer.body,
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink,
            )
            TextButton(onClick = onReport, contentPadding = PaddingValues(0.dp)) {
                Text("举报这条回答", style = MaterialTheme.typography.labelSmall,
                    color = palette.warning)
            }
        }
    }
}

@Composable
private fun ReportReasonDialog(
    target: ReportTarget,
    onDismiss: () -> Unit,
    onReason: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("举报${if (target.type == "question") "问题" else "回答"}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "请选择原因。教师只看到举报原因与目标编号，不会看到正文。",
                    style = MaterialTheme.typography.bodySmall,
                )
                listOf("spam", "abuse", "privacy", "other").forEach { reason ->
                    TextButton(onClick = { onReason(reason) }) {
                        Text(ClassroomValidation.reportReasonLabel(reason))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
