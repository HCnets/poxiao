package com.poxiao.app.zhijing.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.ui.theme.PoxiaoThemeState
import java.time.LocalDate

@Composable
internal fun zhijingFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = PoxiaoThemeState.palette.ink,
    unfocusedTextColor = PoxiaoThemeState.palette.ink,
    focusedContainerColor = PoxiaoThemeState.palette.card,
    unfocusedContainerColor = PoxiaoThemeState.palette.card,
    focusedBorderColor = PoxiaoThemeState.palette.primary,
    unfocusedBorderColor = PoxiaoThemeState.palette.softText.copy(alpha = 0.38f),
    focusedLabelColor = PoxiaoThemeState.palette.primary,
    unfocusedLabelColor = PoxiaoThemeState.palette.softText,
    cursorColor = PoxiaoThemeState.palette.primary,
    focusedPlaceholderColor = PoxiaoThemeState.palette.softText.copy(alpha = 0.72f),
    unfocusedPlaceholderColor = PoxiaoThemeState.palette.softText.copy(alpha = 0.72f),
)

@Composable
private fun CreateTargetForm(
    busy: Boolean,
    onCreate: (title: String, courseName: String, examDateText: String, dailyMinutes: Int) -> Unit,
    embedded: Boolean = false,
) {
    val palette = PoxiaoThemeState.palette
    var title by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().plusDays(7).toString()) }
    var minutes by remember { mutableStateOf("20") }

    val fields: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        if (!embedded) {
            Text(
                "建一个考试目标",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Text(
                "比如：数据结构，11-28 期末，每天 20 分钟。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
        }
        OutlinedTextField(
            value = course,
            onValueChange = { course = it },
            label = { Text("课程") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = zhijingFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("考试名称") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = zhijingFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text("考试日期（YYYY-MM-DD）") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = zhijingFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = minutes,
            onValueChange = { minutes = it.filter { ch -> ch.isDigit() }.take(3) },
            label = { Text("每天分钟数") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = zhijingFieldColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { onCreate(title, course, date, minutes.toIntOrNull() ?: 20) },
            enabled = !busy && title.isNotBlank() && course.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("创建并生成 7 天路径")
        }
    }

    if (embedded) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = fields,
        )
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = palette.card),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = fields,
            )
        }
    }
}

@Composable
internal fun CreateTargetDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (title: String, courseName: String, examDateText: String, dailyMinutes: Int) -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        titleContentColor = palette.ink,
        textContentColor = palette.softText,
        title = {
            Text(
                "新建考试目标",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Box(modifier = Modifier.heightIn(max = 560.dp)) {
                CreateTargetForm(busy = busy, onCreate = onCreate, embedded = true)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = palette.softText)
            }
        },
    )
}

@Composable
internal fun NotePickerDialog(
    notes: List<NoteOption>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择一条笔记") },
        text = {
            if (notes.isEmpty()) {
                Text("还没有可用的笔记。先去课程笔记里写一页。")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(notes, key = { it.id }) { note ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(note.id) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            Text(
                                note.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                note.courseName,
                                style = MaterialTheme.typography.labelSmall,
                                color = PoxiaoThemeState.palette.softText,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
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
                Spacer(modifier = Modifier.height(10.dp))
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
