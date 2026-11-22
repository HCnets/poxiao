package com.poxiao.app.ui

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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.ui.unified.HomeSnapshotStat
import com.poxiao.app.ui.unified.HomeSnapshotSummary

/**
 * 首页轻量快照卡：替代原 HomeHeroOverviewCard。
 *
 * 只展示状态概览和跳转入口，不再承担"今天先做什么"的全局决策。
 * 全局决策职责已收敛到 WorkflowCenterScreen。
 *
 * v1.21.1: 提升信息密度，增加今日课次、活跃工作流、背词连击等上下文。
 * v1.21.1: 使用 GlassCard 统一视觉语言。
 */
@Composable
internal fun HomeSnapshotCard(
    summary: HomeSnapshotSummary,
    onOpenWorkflowCenter: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    GlassCard {
        // 标题行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    "今日概览",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                )
                Text(
                    summary.date,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                )
            }
            Surface(
                onClick = onOpenWorkflowCenter,
                shape = RoundedCornerShape(8.dp),
                color = palette.primary.copy(alpha = 0.1f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "指挥中心",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.height(12.dp).width(12.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 摘要 headline
        Text(
            summary.headline,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.ink,
        )

        // 上下文提示（不越权，只做状态补充）
        val contextHints = buildList {
            if (summary.todayCourseCount > 0) {
                add("今日 ${summary.todayCourseCount} 节课")
            }
            summary.activeWorkflowTitle?.let { add("工作流进行中") }
            if (summary.vocabStreakDays > 0) {
                add("背词连击 ${summary.vocabStreakDays} 天")
            }
        }
        if (contextHints.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                contextHints.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 关键指标
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            summary.stats.forEach { stat ->
                StatTile(stat = stat)
            }
        }
    }
}

@Composable
private fun StatTile(stat: HomeSnapshotStat) {
    val palette = PoxiaoThemeState.palette
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stat.value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = palette.primary,
        )
        Text(
            "${stat.label}${stat.unit}",
            style = MaterialTheme.typography.labelMedium,
            color = palette.softText,
        )
    }
}
