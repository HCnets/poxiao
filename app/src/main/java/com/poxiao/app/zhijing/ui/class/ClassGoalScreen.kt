package com.poxiao.app.zhijing.ui.classroom

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.poxiao.app.classroom.ClassroomApiClient
import com.poxiao.app.classroom.ClassroomApiException
import com.poxiao.app.classroom.ClassroomSummary
import com.poxiao.app.classroom.ClassroomValidation
import com.poxiao.app.classroom.CoStudyGoal
import com.poxiao.app.classroom.CoStudyOverview
import com.poxiao.app.ui.theme.PoxiaoThemeState
import kotlinx.coroutines.launch

/**
 * 班级 7 天共学目标。
 *
 * 学生：查看聚合进度、退出/重新参与统计；教师：查看聚合进度并发布新目标。
 * 页面不展示任何个人进度或排名。
 */
@Composable
internal fun ClassGoalScreen(
    client: ClassroomApiClient,
    classSummary: ClassroomSummary,
    isTeacher: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    val scope = rememberCoroutineScope()
    var overview by remember { mutableStateOf<CoStudyOverview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        loading = true
        error = null
        try {
            overview = client.coStudy(classSummary.id)
        } catch (failure: Exception) {
            error = failure.classroomMessage()
        } finally {
            loading = false
        }
    }

    LaunchedEffect(classSummary.id) { load() }

    ClassroomFrame(
        title = "班级共学",
        subtitle = classSummary.name,
        onBack = onBack,
        modifier = modifier,
        actions = { ClassroomRefreshButton { scope.launch { load() } } },
    ) {
        when {
            loading && overview == null -> ClassroomLoadingState("正在同步共学进度…")
            error != null && overview == null -> Column(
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
                    item("error") {
                        ClassroomInlineError(error.orEmpty())
                    }
                }
                if (isTeacher) {
                    item("create") {
                        GoalCreateCard(
                            busy = busy,
                            onCreate = { title, goalType, target ->
                                scope.launch {
                                    busy = true
                                    error = null
                                    message = null
                                    try {
                                        val created = client.createGoal(
                                            classId = classSummary.id,
                                            title = title,
                                            goalType = goalType,
                                            targetValue = target,
                                        )
                                        message = "已发布目标「${created.title}」"
                                        load()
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
                val goals = overview?.goals.orEmpty()
                if (goals.isEmpty()) {
                    item("empty") {
                        ClassroomEmptyState(
                            title = "还没有共学目标",
                            detail = if (isTeacher) {
                                "在上方设置一个 7 天目标，班级成员会看到同一份聚合进度。"
                            } else {
                                "等待老师发布本周共学目标。"
                            },
                        )
                    }
                } else {
                    items(goals, key = { it.id }) { goal ->
                        GoalCard(
                            goal = goal,
                            isTeacher = isTeacher,
                            busy = busy,
                            onToggleOptOut = {
                                scope.launch {
                                    busy = true
                                    error = null
                                    message = null
                                    try {
                                        if (goal.optedOutByMe) {
                                            client.optInGoal(classSummary.id, goal.id)
                                            message = "已重新参与「${goal.title}」的统计"
                                        } else {
                                            client.optOutGoal(classSummary.id, goal.id)
                                            message = "已退出「${goal.title}」的统计，你的学习汇总不再计入该目标"
                                        }
                                        load()
                                    } catch (failure: Exception) {
                                        error = failure.classroomMessage()
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                        )
                    }
                    item("privacy") {
                        Text(
                            text = overview?.privacyNote
                                ?: "仅展示班级聚合进度，不展示个人明细，也不提供排名。",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.softText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalCreateCard(
    busy: Boolean,
    onCreate: (title: String, goalType: String, target: Int) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var goalType by remember { mutableStateOf("minutes") }
    var target by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    ClassroomSectionCard(
        title = "发布 7 天共学目标",
        subtitle = "目标从本周一开始，连续 7 天；只汇总班级整体进度。",
    ) {
        ClassroomTextField(
            value = title,
            onValueChange = {
                title = it
                localError = null
            },
            label = "目标标题",
            placeholder = "例如：本周班级共学 600 分钟",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (goalType == "minutes") {
                ClassroomPrimaryButton(
                    text = "按时长",
                    onClick = { goalType = "minutes" },
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                )
            } else {
                ClassroomSecondaryButton(
                    text = "按时长",
                    onClick = { goalType = "minutes" },
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                )
            }
            if (goalType == "tasks") {
                ClassroomPrimaryButton(
                    text = "按任务",
                    onClick = { goalType = "tasks" },
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                )
            } else {
                ClassroomSecondaryButton(
                    text = "按任务",
                    onClick = { goalType = "tasks" },
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                )
            }
        }
        ClassroomTextField(
            value = target,
            onValueChange = {
                target = it.filter(Char::isDigit).take(7)
                localError = null
            },
            label = if (goalType == "minutes") "目标时长（分钟）" else "目标任务数（次）",
            keyboardType = KeyboardType.Number,
            supportingText = if (goalType == "tasks") "任务数按“完成并上报的学习天数”累计。" else null,
        )
        if (!localError.isNullOrBlank()) {
            ClassroomInlineError(localError.orEmpty())
        }
        ClassroomPrimaryButton(
            text = if (busy) "发布中…" else "发布目标",
            onClick = {
                val titleError = ClassroomValidation.goalTitleError(title)
                val targetError = ClassroomValidation.goalTargetError(target)
                localError = titleError ?: targetError
                if (localError == null) {
                    onCreate(title, goalType, target.trim().toInt())
                }
            },
            enabled = !busy,
        )
    }
}

@Composable
private fun GoalCard(
    goal: CoStudyGoal,
    isTeacher: Boolean,
    busy: Boolean,
    onToggleOptOut: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    ClassroomSectionCard(
        title = goal.title,
        subtitle = "${goal.periodStart} 至 ${goal.periodEnd}",
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ClassroomTag(text = goalStateLabel(goal.state))
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = if (goal.daysLeft > 0) "剩余 ${goal.daysLeft} 天" else "周期已结束",
                style = MaterialTheme.typography.labelMedium,
                color = palette.softText,
            )
        }
        ClassroomProgressBar(progress = goal.progressFraction)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${goal.totalProgress} / ${goal.targetValue} ${goal.unitLabel}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "${goal.percent}%",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary,
            )
        }
        Text(
            text = "参与 ${goal.participants} 人 · 退出 ${goal.optedOutCount} 人 · 还差 ${goal.remaining} ${goal.unitLabel}",
            style = MaterialTheme.typography.bodySmall,
            color = palette.softText,
        )
        if (!isTeacher && goal.state != "closed") {
            ClassroomSecondaryButton(
                text = if (goal.optedOutByMe) "重新参与统计" else "退出该目标统计",
                onClick = onToggleOptOut,
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            )
        }
        if (goal.optedOutByMe) {
            Text(
                text = "你已退出该目标：你的个人学习汇总不会计入此共学进度。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.warning,
            )
        }
    }
}

private fun goalStateLabel(state: String): String = when (state) {
    "active" -> "进行中"
    "completed" -> "已完成"
    "expired" -> "已过期"
    "closed" -> "已关闭"
    else -> state
}

internal fun Throwable.classroomMessage(): String =
    (this as? ClassroomApiException)?.message
        ?: message?.takeIf { it.isNotBlank() }
        ?: "操作失败，请稍后再试"
