package com.poxiao.app.zhijing.ui.classroom

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.poxiao.app.classroom.QaAnswer
import com.poxiao.app.classroom.QaFeed
import com.poxiao.app.classroom.QaQuestion
import com.poxiao.app.insights.study.StudyActionButton
import com.poxiao.app.insights.study.StudyCard
import com.poxiao.app.insights.study.StudyColors
import com.poxiao.app.insights.study.StudyEmptyCard
import com.poxiao.app.insights.study.StudyHero
import com.poxiao.app.insights.study.StudySectionHeader
import com.poxiao.app.insights.study.studyText
import kotlinx.coroutines.launch

@Composable
internal fun CampusClassQaScreen(
    data: ClassCommunityData,
    onBack: () -> Unit,
    loadFeed: suspend () -> QaFeed,
    askQuestion: suspend (String) -> QaQuestion,
    answerQuestion: suspend (Long, String) -> QaAnswer,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var feed by remember { mutableStateOf<QaFeed?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var questionText by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf(false) }
    val drafts = remember { mutableStateMapOf<Long, String>() }
    val answering = remember { mutableStateMapOf<Long, Boolean>() }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            runCatching { loadFeed() }
                .onSuccess { feed = it }
                .onFailure { error = it.message ?: "匿名问答加载失败" }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StudyHero(
                title = "匿名问答",
                subtitle = data.name,
                onBack = onBack,
                height = 190.dp,
            ) {
                Spacer(Modifier.weight(1f))
                Text(
                    "只显示匿名代号；教师端不展示问答正文。",
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    style = studyText(9, FontWeight.Medium, StudyColors.Deep),
                )
            }
        }
        item {
            StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudySectionHeader(title = "问一个问题", action = "匿名发布")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = questionText,
                    onValueChange = { questionText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    placeholder = { Text("把学习里卡住的地方写下来", style = studyText(10, FontWeight.Normal, StudyColors.Soft)) },
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(8.dp))
                StudyActionButton(
                    text = if (asking) "发布中..." else "匿名提问",
                    onClick = {
                        val body = questionText.trim()
                        if (body.isNotBlank() && !asking) {
                            asking = true
                            error = null
                            scope.launch {
                                runCatching { askQuestion(body) }
                                    .onSuccess { questionText = ""; refresh() }
                                    .onFailure { error = it.message ?: "提问失败" }
                                asking = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!feed?.privacyNote.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(feed?.privacyNote.orEmpty(), style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                }
            }
        }
        if (error != null) {
            item { StudyEmptyCard(error ?: "加载失败", modifier = Modifier.padding(horizontal = 16.dp)) }
        }
        if (loading && feed == null) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = StudyColors.Blue)
                    Spacer(Modifier.height(8.dp))
                    Text("正在加载班级问答", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                }
            }
        } else if (feed?.questions.isNullOrEmpty()) {
            item { StudyEmptyCard("还没有人提问，来问第一个问题。", modifier = Modifier.padding(horizontal = 16.dp)) }
        } else {
            feed?.questions?.forEach { question ->
                item(key = "q-${question.id}") {
                    StudyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(question.alias, style = studyText(10, FontWeight.Bold, StudyColors.Deep))
                            Spacer(Modifier.width(6.dp))
                            Text(question.createdAt, style = studyText(7, FontWeight.Normal, StudyColors.Soft))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(question.body, style = studyText(11, FontWeight.Medium, StudyColors.Ink))
                        if (question.answers.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            question.answers.forEach { answer ->
                                AnswerRow(answer)
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = drafts[question.id].orEmpty(),
                            onValueChange = { drafts[question.id] = it },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 1,
                            maxLines = 3,
                            placeholder = { Text("写一个回答", style = studyText(9, FontWeight.Normal, StudyColors.Soft)) },
                            shape = RoundedCornerShape(12.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            StudyActionButton(
                                text = if (answering[question.id] == true) "发布中..." else "回答",
                                onClick = {
                                    val body = drafts[question.id].orEmpty().trim()
                                    if (body.isNotBlank() && answering[question.id] != true) {
                                        answering[question.id] = true
                                        error = null
                                        scope.launch {
                                            runCatching { answerQuestion(question.id, body) }
                                                .onSuccess { drafts[question.id] = ""; refresh() }
                                                .onFailure { error = it.message ?: "回答失败" }
                                            answering[question.id] = false
                                        }
                                    }
                                },
                                primary = false,
                                modifier = Modifier.width(96.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnswerRow(answer: QaAnswer) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(StudyColors.BlueSoft).padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(answer.alias, style = studyText(9, FontWeight.Bold, StudyColors.Deep))
            Spacer(Modifier.width(6.dp))
            Text(answer.createdAt, style = studyText(7, FontWeight.Normal, StudyColors.Soft))
        }
        Spacer(Modifier.height(4.dp))
        Text(answer.body, style = studyText(10, FontWeight.Normal, StudyColors.Ink))
    }
}
