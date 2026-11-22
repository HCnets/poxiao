package com.poxiao.app.zhijing.ui.paper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.domain.paper.ExamType
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.ReviewStatus
import com.poxiao.app.zhijing.domain.paper.SourceType
import java.util.Locale
import kotlin.math.roundToInt

/** 真题库新页共用的提示/加载与文案格式化，避免恢复旧页面壳。 */
@Composable
internal fun PaperNoticeCard(
    text: String,
    isError: Boolean,
    onDismiss: (() -> Unit)? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isError) palette.warning.copy(alpha = 0.12f) else palette.secondary.copy(alpha = 0.16f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.ink,
                modifier = Modifier.weight(1f).padding(vertical = 6.dp),
            )
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(actionLabel)
                }
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭提示", tint = palette.softText)
                }
            }
        }
    }
}

@Composable
internal fun PaperLoadingCard(text: String) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LinearProgressIndicator(
                modifier = Modifier.weight(1f),
                color = palette.primary,
                trackColor = palette.cardBorder.copy(alpha = 0.25f),
            )
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = palette.softText)
        }
    }
}

internal fun paperExamTypeLabel(type: ExamType): String = when (type) {
    ExamType.QUIZ -> "小测"
    ExamType.MIDTERM -> "期中"
    ExamType.FINAL -> "期末"
    ExamType.OTHER -> "其他"
}

internal fun paperQuestionTypeLabel(type: PaperQuestionType): String = when (type) {
    PaperQuestionType.CHOICE -> "单选"
    PaperQuestionType.MULTI_CHOICE -> "多选"
    PaperQuestionType.FILL -> "填空"
    PaperQuestionType.CALC -> "计算"
    PaperQuestionType.PROOF -> "证明"
    PaperQuestionType.SHORT -> "简答"
    PaperQuestionType.TRUE_FALSE -> "判断"
}

internal fun paperSourceTypeLabel(type: SourceType): String = when (type) {
    SourceType.PUBLIC -> "公开"
    SourceType.AUTHORIZED -> "授权"
    SourceType.SELF_BUILT -> "自建"
}

internal fun paperParseStatusLabel(status: ParseStatus): String = when (status) {
    ParseStatus.PENDING -> "待解析"
    ParseStatus.PARSED -> "已解析"
    ParseStatus.PARTIAL -> "部分解析"
    ParseStatus.FAILED -> "解析失败"
    ParseStatus.UNSUPPORTED -> "暂不支持"
}

internal fun paperReviewStatusLabel(status: ReviewStatus): String = when (status) {
    ReviewStatus.AUTO_VERIFIED -> "自动校验"
    ReviewStatus.NEEDS_REVIEW -> "待复核"
    ReviewStatus.APPROVED -> "已通过"
    ReviewStatus.REJECTED -> "已拒绝"
}

internal fun formatPaperScore(value: Double): String {
    val rounded = (value * 10).roundToInt() / 10.0
    return if (rounded == rounded.toInt().toDouble()) rounded.toInt().toString()
    else String.format(Locale.CHINA, "%.1f", rounded)
}

internal fun formatPaperPercent(value: Double): String =
    "${(value.coerceIn(0.0, 1.0) * 100).roundToInt()}%"
