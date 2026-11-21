package com.poxiao.app.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.theme.PoxiaoThemeState

// ── 标题提取 ──

/**
 * 从 Markdown 内容中提取标题行（# / ## / ###）。
 * 返回最多 6 条格式化标题文本（去掉 # 前缀）。
 */
fun extractNoteHeadings(content: String): List<String> {
    if (content.isBlank()) return emptyList()
    return content.lineSequence()
        .map { it.trim() }
        .filter { it.startsWith("#") }
        .map { it.replace(Regex("^#+\\s*"), "").trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .take(6)
        .toList()
}

// ── 预览渲染 ──

/**
 * 轻量 Markdown 预览渲染。
 * 支持：标题 #/##/###、普通列表 -、任务列表 - [ ]/- [x]、引用 >、分隔线 ---。
 * 行内 **加粗** 简化为普通文本（标记符号保留），不会报错。
 */
@Composable
fun MarkdownPreview(
    content: String,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette

    if (content.isBlank()) {
        Text(
            "开始记录课堂要点、推导过程或复习摘要。",
            style = MaterialTheme.typography.bodyLarge,
            color = palette.softText,
            modifier = modifier.padding(vertical = 8.dp),
        )
        return
    }

    val lines = content.split("\n")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        lines.forEach { rawLine ->
            val line = rawLine.trimEnd()

            when {
                // 分隔线
                line.trim() == "---" -> {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.cardBorder.copy(alpha = 0.4f))
                    )
                }
                // 标题
                line.startsWith("### ") -> {
                    Text(
                        line.removePrefix("### ").trim(),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                line.startsWith("## ") -> {
                    Text(
                        line.removePrefix("## ").trim(),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                        fontWeight = FontWeight.Bold,
                    )
                }
                line.startsWith("# ") -> {
                    Text(
                        line.removePrefix("# ").trim(),
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.ink,
                        fontWeight = FontWeight.Bold,
                    )
                }
                // 任务列表
                line.trim().startsWith("- [x]") || line.trim().startsWith("- [X]") -> {
                    Row(modifier = Modifier.padding(start = 8.dp)) {
                        Text("☑ ", color = palette.primary)
                        Text(
                            line.trim().replace(Regex("^- \\[[xX]\\]\\s*"), ""),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink.copy(alpha = 0.7f),
                        )
                    }
                }
                line.trim().startsWith("- [") -> {
                    Row(modifier = Modifier.padding(start = 8.dp)) {
                        Text("☐ ", color = palette.softText)
                        Text(
                            line.trim().replace(Regex("^- \\[[ 　]\\]\\s*"), ""),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink,
                        )
                    }
                }
                // 普通列表
                line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") -> {
                    Row(modifier = Modifier.padding(start = 12.dp)) {
                        Text("•  ", color = palette.softText)
                        Text(
                            line.trimStart().replace(Regex("^[-*]\\s+"), ""),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink,
                        )
                    }
                }
                // 引用
                line.trimStart().startsWith("> ") -> {
                    Text(
                        line.trimStart().removePrefix("> ").trim(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.softText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.card.copy(alpha = 0.3f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                // 普通正文
                else -> {
                    if (line.isNotBlank()) {
                        Text(
                            line,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink,
                        )
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun NoteStructurePanel(
    headings: List<String>,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette

    if (headings.isEmpty()) return

    Column(modifier = modifier) {
        Text(
            "本文结构",
            style = MaterialTheme.typography.labelLarge,
            color = palette.softText,
        )
        Spacer(modifier = Modifier.height(6.dp))
        headings.forEach { heading ->
            Text(
                "· $heading",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
