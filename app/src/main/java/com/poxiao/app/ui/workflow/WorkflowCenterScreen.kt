package com.poxiao.app.ui.workflow

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.poxiao.app.data.AssistantSessionStore
import com.poxiao.app.ui.theme.PoxiaoThemeState

/**
 * 工作流中心页面：展示活跃工作流和历史记录。
 *
 * v1.19.0 修复：Continue / Skip / Retry 按钮接通真实执行链。
 */
@Composable
internal fun WorkflowCenterScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenMap: () -> Unit = {},
    onOpenPomodoro: () -> Unit = {},
    onShowOrderFoodDialog: () -> Unit = {},
    onPromptChange: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { WorkflowExecutionStore.getInstance(context) }
    val palette = PoxiaoThemeState.palette

    // 获取执行所需的 prefs 和 store
    val todoPrefs = remember { context.getSharedPreferences("todo_board", Context.MODE_PRIVATE) }
    val focusPrefs = remember { context.getSharedPreferences("focus_bridge", Context.MODE_PRIVATE) }
    val assistantStore = remember { AssistantSessionStore(context) }

    Column(modifier = modifier) {
        // ── 顶部栏 ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.ink)
            }
            Text(
                "工作流中心",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            // ── 活跃工作流 ──
            if (store.activeWorkflows.isNotEmpty()) {
                Text(
                    "执行中",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(8.dp))
                store.activeWorkflows.forEach { wf ->
                    WorkflowCard(
                        workflow = wf,
                        onStepAction = { stepId, action ->
                            handleStepAction(
                                action = action,
                                workflowId = wf.workflowId,
                                store = store,
                                context = context,
                                todoPrefs = todoPrefs,
                                focusPrefs = focusPrefs,
                                assistantStore = assistantStore,
                                onOpenMap = onOpenMap,
                                onOpenPomodoro = onOpenPomodoro,
                                onShowOrderFoodDialog = onShowOrderFoodDialog,
                                onPromptChange = onPromptChange,
                            )
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // ── 历史工作流 ──
            if (store.historyWorkflows.isNotEmpty()) {
                Text(
                    "历史记录",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(8.dp))
                store.historyWorkflows.take(10).forEach { wf ->
                    WorkflowCard(
                        workflow = wf,
                        isHistory = true,
                        onStepAction = { _, _ -> },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // ── 空状态 ──
            if (store.activeWorkflows.isEmpty() && store.historyWorkflows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 80.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = palette.ink.copy(alpha = 0.24f),
                            modifier = Modifier.height(48.dp).width(48.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "还没有工作流",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink.copy(alpha = 0.48f),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "向智能体提出复杂目标时，系统会自动识别并组织为工作流",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.ink.copy(alpha = 0.36f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

/**
 * 处理步骤操作：Continue / Skip / Retry
 */
private fun handleStepAction(
    action: StepAction,
    workflowId: String,
    store: WorkflowExecutionStore,
    context: Context,
    todoPrefs: SharedPreferences,
    focusPrefs: SharedPreferences,
    assistantStore: AssistantSessionStore,
    onOpenMap: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onShowOrderFoodDialog: () -> Unit,
    onPromptChange: (String) -> Unit,
) {
    when (action) {
        StepAction.Continue -> {
            store.executeCurrentStep(
                workflowId = workflowId,
                context = context,
                todoPrefs = todoPrefs,
                focusPrefs = focusPrefs,
                assistantStore = assistantStore,
                onOpenMap = onOpenMap,
                onOpenPomodoro = onOpenPomodoro,
                onShowOrderFoodDialog = onShowOrderFoodDialog,
                onPromptChange = onPromptChange,
            )
        }
        StepAction.Skip -> {
            store.skipCurrentStep(workflowId)
        }
        StepAction.Retry -> {
            store.retryCurrentStep(
                workflowId = workflowId,
                context = context,
                todoPrefs = todoPrefs,
                focusPrefs = focusPrefs,
                assistantStore = assistantStore,
                onOpenMap = onOpenMap,
                onOpenPomodoro = onOpenPomodoro,
                onShowOrderFoodDialog = onShowOrderFoodDialog,
                onPromptChange = onPromptChange,
            )
        }
    }
}

// ── Workflow Card ─────────────────────────────────────────────────────

@Composable
private fun WorkflowCard(
    workflow: WorkflowExecution,
    isHistory: Boolean = false,
    onStepAction: (stepId: String, StepAction) -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    var expanded by remember { mutableStateOf(!isHistory) }

    val statusColor = when (workflow.status) {
        WorkflowStatus.Completed -> Color(0xFF4CAF50)
        WorkflowStatus.Failed -> Color(0xFFE53935)
        WorkflowStatus.Running -> palette.primary
        WorkflowStatus.Pending -> palette.ink.copy(alpha = 0.4f)
        WorkflowStatus.Skipped -> palette.ink.copy(alpha = 0.3f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.card.copy(alpha = 0.48f),
        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.18f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        workflow.intent.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.ink,
                    )
                    if (workflow.intent.templateType != null) {
                        Text(
                            workflow.intent.templateType.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                        )
                    }
                }
                StatusBadge(workflow.status)
            }

            // 进度条
            if (!isHistory) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { workflow.progress },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = statusColor,
                    trackColor = statusColor.copy(alpha = 0.12f),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "步骤 ${workflow.currentStepIndex + 1} / ${workflow.steps.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.ink.copy(alpha = 0.5f),
                )
            }

            // 步骤列表
            Spacer(modifier = Modifier.height(12.dp))
            workflow.steps.forEachIndexed { index, step ->
                StepRow(
                    step = step,
                    index = index,
                    isCurrent = index == workflow.currentStepIndex && !isHistory,
                    onAction = { action -> onStepAction(step.id, action) },
                )
                if (index < workflow.steps.lastIndex) {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            // 操作按钮（仅活跃工作流）
            if (!isHistory && !workflow.isTerminal) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("继续", Icons.Rounded.PlayArrow, palette.primary) {
                        onStepAction(workflow.currentStep?.id ?: "", StepAction.Continue)
                    }
                    ActionButton("跳过", Icons.Rounded.SkipNext, palette.ink.copy(alpha = 0.5f)) {
                        onStepAction(workflow.currentStep?.id ?: "", StepAction.Skip)
                    }
                    ActionButton("重试", Icons.Rounded.Refresh, palette.ink.copy(alpha = 0.5f)) {
                        onStepAction(workflow.currentStep?.id ?: "", StepAction.Retry)
                    }
                }
            }
        }
    }
}

// ── Step Row ──────────────────────────────────────────────────────────

@Composable
private fun StepRow(
    step: WorkflowStep,
    index: Int,
    isCurrent: Boolean,
    onAction: (StepAction) -> Unit,
) {
    val palette = PoxiaoThemeState.palette

    val statusIcon = when (step.status) {
        WorkflowStatus.Completed -> Icons.Rounded.CheckCircle
        WorkflowStatus.Failed -> Icons.Rounded.Refresh
        WorkflowStatus.Running -> Icons.Rounded.PlayArrow
        else -> null
    }
    val statusColor = when (step.status) {
        WorkflowStatus.Completed -> Color(0xFF4CAF50)
        WorkflowStatus.Failed -> Color(0xFFE53935)
        WorkflowStatus.Running -> palette.primary
        WorkflowStatus.Pending -> palette.ink.copy(alpha = 0.3f)
        WorkflowStatus.Skipped -> palette.ink.copy(alpha = 0.2f)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 步骤编号/状态图标
        if (statusIcon != null) {
            Icon(
                statusIcon,
                contentDescription = step.status.name,
                tint = statusColor,
                modifier = Modifier.height(18.dp).width(18.dp),
            )
        } else {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (isCurrent) palette.primary.copy(alpha = 0.15f) else palette.ink.copy(alpha = 0.06f),
                modifier = Modifier.height(18.dp).width(18.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCurrent) palette.primary else palette.ink.copy(alpha = 0.4f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                step.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                color = if (isCurrent) palette.ink else palette.ink.copy(alpha = 0.7f),
            )
            if (step.resultPreview != null) {
                Text(
                    step.resultPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.ink.copy(alpha = 0.5f),
                )
            }
        }

        if (step.status == WorkflowStatus.Running) {
            Text(
                "执行中",
                style = MaterialTheme.typography.labelSmall,
                color = palette.primary,
            )
        }
    }
}

// ── Status Badge ──────────────────────────────────────────────────────

@Composable
private fun StatusBadge(status: WorkflowStatus) {
    val palette = PoxiaoThemeState.palette
    val (text, color) = when (status) {
        WorkflowStatus.Pending -> "等待中" to palette.ink.copy(alpha = 0.4f)
        WorkflowStatus.Running -> "执行中" to palette.primary
        WorkflowStatus.Completed -> "已完成" to Color(0xFF4CAF50)
        WorkflowStatus.Failed -> "失败" to Color(0xFFE53935)
        WorkflowStatus.Skipped -> "已跳过" to palette.ink.copy(alpha = 0.3f)
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.12f),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

// ── Action Button ─────────────────────────────────────────────────────

@Composable
private fun ActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.1f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = text, tint = color, modifier = Modifier.height(14.dp).width(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}

// ── Step Action ───────────────────────────────────────────────────────

enum class StepAction {
    Continue,
    Skip,
    Retry,
}
