package com.poxiao.app.notes.challenge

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.poxiao.app.data.local.entity.NoteChallengeQuestionEntity
import com.poxiao.app.data.local.repository.ChallengeSetDetailedStats
import com.poxiao.app.ui.ActionPill
import com.poxiao.app.ui.LiquidGlassCard
import com.poxiao.app.ui.theme.PoxiaoThemeState

/**
 * 闯关答题面板。
 *
 * v1.31.0 Forge B8：最小可玩闭环。
 * 一次显示 1 题，提交后显示正误/解析，可进入下一题。
 */
@Composable
fun NoteChallengeSessionPanel(
    title: String,
    questions: List<NoteChallengeQuestionEntity>,
    currentIndex: Int,
    userAnswer: String,
    onAnswerChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onNext: () -> Unit,
    onExit: () -> Unit,
    submittedResult: Boolean?,   // null=未提交, true=正确, false=错误
    resultExplanation: String,
    stats: ChallengeSetDetailedStats?,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette

    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 30.dp,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        tint = palette.card.copy(alpha = 0.34f),
        borderColor = palette.cardBorder.copy(alpha = 0.82f),
        glowColor = palette.cardGlow.copy(alpha = 0.22f),
        blurRadius = 12.dp,
        refractionHeight = 12.dp,
        refractionAmount = 18.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title.ifBlank { "闯关" },
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                )
                ActionPill("退出", palette.secondary, onClick = onExit)
            }

            if (currentIndex >= questions.size && stats != null) {
                // ── 完成状态 ──
                Text("闯关完成！", style = MaterialTheme.typography.headlineMedium, color = palette.primary)
                Text(
                    "总题数：${stats.totalQuestions}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.ink,
                )
                Text(
                    "已答题：${stats.answeredCount}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.ink,
                )
                Text(
                    "正确数：${stats.correctCount}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.primary,
                )
                Text(
                    "正确率：${"%.1f".format(stats.accuracy)}%",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (stats.accuracy >= 60f) palette.primary else palette.softText,
                )
                Spacer(modifier = Modifier.height(8.dp))
                ActionPill("退出", palette.primary, onClick = onExit)
            } else if (questions.isNotEmpty() && currentIndex < questions.size) {
                val q = questions[currentIndex]

                // 题号
                Text(
                    "第 ${currentIndex + 1} / ${questions.size} 题",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.softText,
                )

                // 题型标签
                val typeLabel = when (q.type) {
                    "fill_blank" -> "填空题"
                    "reading" -> "阅读理解"
                    "review" -> "复盘题"
                    "short_answer" -> "简答题"
                    else -> "问答题"
                }
                Text(
                    "[$typeLabel]",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.softText,
                )

                // 题干
                Text(
                    q.stem,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.ink,
                )

                // 输入框
                OutlinedTextField(
                    value = userAnswer,
                    onValueChange = onAnswerChange,
                    label = { Text("输入答案") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    minLines = 2,
                    maxLines = 4,
                )

                // 提交结果反馈
                if (submittedResult != null) {
                    Text(
                        if (submittedResult) "回答正确！" else "已记录答案",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (submittedResult) palette.primary else palette.softText,
                    )
                    if (resultExplanation.isNotBlank()) {
                        Text(
                            "解析：$resultExplanation",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.softText,
                        )
                    }
                }

                // 按钮行
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (submittedResult == null) {
                        ActionPill("提交答案", palette.primary, onClick = onSubmit)
                    } else {
                        ActionPill(
                            if (currentIndex + 1 < questions.size) "下一题" else "完成闯关",
                            palette.primary,
                            onClick = onNext,
                        )
                    }
                }
            } else {
                // 空状态
                Text(
                    "暂无题目",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.softText,
                )
                ActionPill("退出", palette.secondary, onClick = onExit)
            }
        }
    }
}
