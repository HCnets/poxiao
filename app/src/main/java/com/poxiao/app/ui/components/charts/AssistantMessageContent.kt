package com.poxiao.app.ui.components.charts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import com.poxiao.app.ui.LiquidGlassSurface
import com.poxiao.app.ui.theme.PoxiaoThemeState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp

/**
 * 智能体消息内容渲染组件（图表拦截器）。
 *
 * 自动检测消息文本中的 ```chart:radar``` 代码块，
 * 将其替换为 Canvas 雷达图组件渲染，而非作为纯代码文本展示。
 *
 * ## 使用方式
 * 替换原本的 `Text(text = message.content, ...)`：
 * ```kotlin
 * AssistantMessageContent(
 *     content = message.content,
 *     textColor = PoxiaoThemeState.palette.ink,
 *     textStyle = MaterialTheme.typography.bodyLarge,
 *     modifier = Modifier.padding(14.dp),
 * )
 * ```
 *
 * @param content   原始消息文本（可能包含 chart 代码块）
 * @param textColor 纯文本的颜色
 * @param textStyle 纯文本的样式
 * @param modifier  修饰符
 */
@Composable
fun AssistantMessageContent(
    content: String,
    reasoningContent: String? = null,
    textColor: androidx.compose.ui.graphics.Color,
    textStyle: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    onActionClick: ((ParsedAction) -> Unit)? = null
) {
    val segments = remember(content) { AssistantMessageParser.parse(content) }
    var isReasoningExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        // --- 思考过程面板 (DeepSeek R1/V4 Reasoning) ---
        if (!reasoningContent.isNullOrEmpty()) {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isReasoningExpanded = !isReasoningExpanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = "深度思考",
                            tint = PoxiaoThemeState.palette.primary,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text(
                            text = if (isReasoningExpanded) "收起深度思考" else "已深度思考",
                            color = PoxiaoThemeState.palette.primary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }

                    AnimatedVisibility(
                        visible = isReasoningExpanded,
                        enter = expandVertically(animationSpec = tween(300)),
                        exit = shrinkVertically(animationSpec = tween(200))
                    ) {
                        Text(
                            text = reasoningContent,
                            color = textColor.copy(alpha = 0.75f),
                            style = textStyle.copy(fontSize = 14.sp, lineHeight = 20.sp),
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                        )
                    }
                }
            }
        }

        // --- 正文内容 ---
        segments.forEachIndexed { index, segment ->
            when (segment) {
                is MessageSegment.Text -> {
                    Text(
                        text = segment.content,
                        color = textColor,
                        style = textStyle,
                    )
                }

                is MessageSegment.Chart -> {
                    when (segment.chart.type) {
                        "radar" -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            RadarChart(
                                data = segment.chart.data,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        else -> {
                            Text(
                                text = "[图表:${segment.chart.type}] ${segment.chart.rawJson}",
                                color = textColor.copy(alpha = 0.5f),
                                style = textStyle,
                            )
                        }
                    }
                }
                
                is MessageSegment.Action -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    AssistantActionPill(
                        action = segment.action,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onActionClick?.invoke(segment.action) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            if (index < segments.lastIndex && segment is MessageSegment.Text) {
                // 文本段之间自然换行由 Text 自身处理
            }
        }
    }
}
