package com.poxiao.app.ui

import androidx.compose.ui.graphics.Color
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.ui.theme.PoxiaoThemeState
import androidx.compose.runtime.Composable
import java.time.LocalDateTime

@Composable
internal fun todoDueStatus(task: TodoTask): TodoDueStatus {
    val palette = PoxiaoThemeState.palette
    if (task.done) return TodoDueStatus("已完成", palette.secondary)
    val now = LocalDateTime.now()
    val dueAt = parseTodoDateTime(task.dueText, now)
    val isGoalTask = task.focusGoal > 0 && task.focusCount < task.focusGoal

    if (dueAt != null && dueAt.isBefore(now)) {
        return when {
            dueAt.toLocalDate() == now.toLocalDate() -> if (isGoalTask) TodoDueStatus("目标临近", palette.islandEnd) else TodoDueStatus("即将逾期", palette.islandEnd)
            else -> if (isGoalTask) TodoDueStatus("目标逾期", palette.islandEnd) else TodoDueStatus("已逾期", palette.islandEnd)
        }
    }
    if (dueAt != null) {
        val daysUntil = java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), dueAt.toLocalDate())
        return when {
            daysUntil == 0L -> if (isGoalTask) TodoDueStatus("目标临近", palette.islandEnd) else TodoDueStatus("今天截止", palette.islandEnd)
            daysUntil == 1L -> if (isGoalTask) TodoDueStatus("目标将至", palette.ambientGlow) else TodoDueStatus("明天截止", palette.ambientGlow)
            daysUntil <= 3L -> if (isGoalTask) TodoDueStatus("目标推进中", palette.primary) else TodoDueStatus("即将截止", palette.primary)
            else -> if (isGoalTask) TodoDueStatus("目标推进中", palette.primary) else TodoDueStatus("已安排", palette.backgroundTop)
        }
    }
    if (isGoalTask) {
        return when {
            task.dueText.contains("今天") || task.dueText.contains("今晚") -> TodoDueStatus("目标临期", palette.islandEnd)
            task.dueText.contains("明天") || task.dueText.contains("明晚") -> TodoDueStatus("目标将至", palette.ambientGlow)
            else -> TodoDueStatus("目标推进中", palette.primary)
        }
    }
    return when {
        task.dueText.contains("今天") || task.dueText.contains("今晚") -> TodoDueStatus("临近截止", palette.islandEnd)
        task.dueText.contains("明天") || task.dueText.contains("明晚") -> TodoDueStatus("即将到期", palette.ambientGlow)
        task.dueText.contains("周") || task.dueText.contains("本周") -> TodoDueStatus("本周处理", palette.primary)
        else -> TodoDueStatus("已安排", palette.backgroundTop)
    }
}
