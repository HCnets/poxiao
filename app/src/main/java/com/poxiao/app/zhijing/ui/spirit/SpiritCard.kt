package com.poxiao.app.zhijing.ui.spirit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.domain.spirit.SpiritActionTarget
import com.poxiao.app.zhijing.domain.spirit.SpiritReminderKind
import com.poxiao.app.zhijing.domain.spirit.SpiritState

/**
 * 晓灵成长卡片：一块横向安全的自适应卡片，不是整页。
 *
 * 建议插在日课首页“今日计划”上方；答题反馈里也可以复用，
 * 通过 [onAction] 把按钮点击交回 ViewModel 路由。
 *
 * 375dp 屏安全：内部全部使用 `fillMaxWidth` / `weight`，最小横向边距 16dp，
 * 不出现超过 335dp 的固定宽度。
 */
@Composable
fun SpiritCard(
    state: SpiritState,
    modifier: Modifier = Modifier,
    onAction: ((SpiritActionTarget) -> Unit)? = null,
) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.30f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SpiritHeader(state = state)
            Spacer(Modifier.height(14.dp))
            SpiritStageProgress(state = state)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SpiritVital(
                    label = "能量",
                    value = "${state.energy} / ${state.maxEnergy}",
                    progress = if (state.maxEnergy <= 0) {
                        0f
                    } else {
                        state.energy.toFloat() / state.maxEnergy.toFloat()
                    },
                    color = palette.primary,
                    modifier = Modifier.weight(1f),
                )
                SpiritVital(
                    label = "羁绊",
                    value = "${state.bond} / ${state.maxBond}",
                    progress = if (state.maxBond <= 0) {
                        0f
                    } else {
                        state.bond.toFloat() / state.maxBond.toFloat()
                    },
                    color = palette.secondary,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            SpiritSuggestionBlock(
                state = state,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun SpiritHeader(state: SpiritState) {
    val palette = PoxiaoThemeState.palette
    Row(verticalAlignment = Alignment.CenterVertically) {
        SpiritAvatar(state = state, size = 64.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = state.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.ink,
                    maxLines = 1,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Lv.${state.level}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${state.species} · ${state.elementName}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${state.stageName} · ${state.personalityName} · ${state.moodLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SpiritStageProgress(state: SpiritState) {
    val palette = PoxiaoThemeState.palette
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "成长进度",
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${formatSpiritExperience(state.experience)} · ${state.stageProgressPercent}%",
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(5.dp))
        SpiritProgressBar(
            progress = state.stageProgressPercent / 100f,
            color = palette.primary,
            track = palette.cardBorder.copy(alpha = 0.16f),
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription =
                        "晓灵成长进度 ${state.stageProgressPercent}%，${state.experience} 经验"
                },
        )
        if (state.evolutionReady) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = state.evolutionFeedback,
                style = MaterialTheme.typography.labelSmall,
                color = palette.primary,
            )
        }
    }
}

@Composable
private fun SpiritVital(
    label: String,
    value: String,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = palette.ink,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(4.dp))
        SpiritProgressBar(
            progress = progress,
            color = color,
            track = palette.cardBorder.copy(alpha = 0.16f),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "$label $value" },
        )
    }
}

@Composable
private fun SpiritSuggestionBlock(
    state: SpiritState,
    onAction: ((SpiritActionTarget) -> Unit)?,
) {
    val palette = PoxiaoThemeState.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.primary.copy(alpha = 0.08f))
            .padding(12.dp),
    ) {
        Text(
            text = state.suggestion,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.ink,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = state.reason,
            style = MaterialTheme.typography.bodySmall,
            color = palette.softText,
        )
        if (state.reminder.kind != SpiritReminderKind.STEADY && state.reminder.detail.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${state.reminder.label} · ${state.reminder.detail}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onAction != null) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onAction(state.primaryActionTarget) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.pillOn,
                ),
            ) {
                Text(
                    text = state.primaryActionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
