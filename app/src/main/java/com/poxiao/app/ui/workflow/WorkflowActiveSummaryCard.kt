package com.poxiao.app.ui.workflow

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.ActionPill
import com.poxiao.app.ui.theme.PoxiaoThemeState

/**
 * 活跃工作流摘要卡片：在助手卡中展示当前活跃工作流的轻量摘要。
 *
 * 设计意图：
 * - 让用户在首页助手区域能直接感知"系统已帮你组织成工作流"
 * - 只展示最关键信息：标题、模板、当前步骤、进度、状态
 * - 点击"查看详情"进入工作流中心
 * - 不在助手卡内重演完整工作流步骤
 */
@Composable
internal fun WorkflowActiveSummaryCard(
    workflow: WorkflowExecution,
    onViewDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette

    val statusColor = when (workflow.status) {
        WorkflowStatus.Running -> palette.primary
        WorkflowStatus.Pending -> palette.ink.copy(alpha = 0.4f)
        WorkflowStatus.Failed -> Color(0xFFE53935)
        else -> palette.ink.copy(alpha = 0.3f)
    }

    val statusText = when (workflow.status) {
        WorkflowStatus.Running -> "执行中"
        WorkflowStatus.Pending -> "待开始"
        WorkflowStatus.Failed -> "已失败"
        WorkflowStatus.Completed -> "已完成"
        WorkflowStatus.Skipped -> "已跳过"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.primary.copy(alpha = 0.06f),
        border = BorderStroke(0.5.dp, palette.primary.copy(alpha = 0.18f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 标题行
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.height(16.dp).width(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        workflow.intent.title,
                        style = MaterialTheme.typography.labelLarge,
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
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.12f),
                ) {
                    Text(
                        statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            // 进度条
            LinearProgressIndicator(
                progress = { workflow.progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = palette.primary,
                trackColor = palette.primary.copy(alpha = 0.12f),
            )

            // 当前步骤 + 查看详情按钮
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val currentStep = workflow.currentStep
                if (currentStep != null) {
                    Text(
                        "步骤 ${workflow.currentStepIndex + 1}/${workflow.steps.size}：${currentStep.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.ink.copy(alpha = 0.68f),
                        modifier = Modifier.weight(1f),
                    )
                }
                ActionPill(
                    text = "查看详情",
                    background = palette.primary.copy(alpha = 0.12f),
                    onClick = onViewDetails,
                )
            }
        }
    }
}
