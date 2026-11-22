package com.poxiao.app.zhijing.ui.paper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.domain.paper.ImportJob
import com.poxiao.app.zhijing.domain.paper.ParseStatus

/**
 * 示例卷导入底部弹层。
 *
 * 只负责呈现导入进度、错误与结果；解析与落库由 PaperViewModel 完成。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaperImportSheet(
    visible: Boolean,
    running: Boolean,
    job: ImportJob?,
    error: String?,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val palette = PoxiaoThemeState.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = { if (!running) onDismiss() },
        sheetState = sheetState,
        containerColor = palette.card,
        contentColor = palette.ink,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "导入示例卷",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Text(
                text = "paper_md_01.md · 2024 年数据结构期末 · 30 题",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.softText,
            )
            Text(
                text = "读取试卷 → 识别题目 → 匹配答案 → 校验格式 → 标注考点 → 保存到本机",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
            if (running) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.primary,
                    trackColor = palette.cardBorder.copy(alpha = 0.25f),
                )
                Text(
                    text = "正在解析并写入题库，请稍候…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
                )
            }
            error?.let { message ->
                PaperNoticeCard(text = message, isError = true)
            }
            job?.let { importJob ->
                PaperImportResultCard(job = importJob)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = if (job == null) onDismiss else onImport,
                    enabled = !running,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(if (job == null) "关闭" else "再次导入")
                }
                Button(
                    onClick = if (job == null) onImport else onDismiss,
                    enabled = !running,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(if (job == null) "开始导入" else "完成")
                }
            }
            Text(
                text = "示例卷来自公开许可的演示数据，仅用于本地体验与功能演示。",
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
            )
        }
    }
}

@Composable
private fun PaperImportResultCard(job: ImportJob) {
    val palette = PoxiaoThemeState.palette
    val statusTint = when (job.status) {
        ParseStatus.PARSED -> palette.primary
        ParseStatus.PARTIAL, ParseStatus.FAILED, ParseStatus.UNSUPPORTED -> palette.warning
        ParseStatus.PENDING -> palette.softText
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.backgroundBottom.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "导入结果",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                PaperPill(
                    text = paperParseStatusLabel(job.status),
                    tint = statusTint,
                )
            }
            Text(
                text = "文件：${job.fileName}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
            Text(
                text = "题目：${job.questionCount} 题",
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink,
            )
            if (job.message.isNotBlank()) {
                Text(
                    text = if (job.message.contains("cross_page_merged")) {
                        "部分题目跨页排列，已自动合并题干。"
                    } else {
                        "已记录导入提示，可在原卷页对照核对。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.softText,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
