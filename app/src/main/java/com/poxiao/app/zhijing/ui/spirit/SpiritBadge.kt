package com.poxiao.app.zhijing.ui.spirit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.theme.PoxiaoTheme
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.domain.spirit.SpiritProgress
import com.poxiao.app.zhijing.domain.spirit.SpiritState
import com.poxiao.app.zhijing.domain.spirit.SpiritStateBuilder

/**
 * 单行徽章的布局契约。
 *
 * 375dp 屏幕通常有 18dp×2 的列表内边距，实际可用宽度约 339dp；
 * 减去徽章内边距、头像、间距和 XP 预留宽度后，中间文字仍有 180dp+，
 * 配合所有文本 `maxLines = 1` + ellipsis，不会横向溢出。
 */
internal object SpiritBadgeLayout {
    const val HORIZONTAL_PADDING_DP: Int = 20
    const val VERTICAL_PADDING_DP: Int = 8
    const val AVATAR_SIZE_DP: Int = 40
    const val AVATAR_GAP_DP: Int = 10
    const val XP_GAP_DP: Int = 8
    const val XP_MAX_WIDTH_DP: Int = 76

    /** 徽章内部留给“名字/阶段/进度/心情”文字的宽度。 */
    fun contentWidthDp(availableWidthDp: Int): Int {
        return availableWidthDp -
            HORIZONTAL_PADDING_DP -
            AVATAR_SIZE_DP -
            AVATAR_GAP_DP -
            XP_GAP_DP -
            XP_MAX_WIDTH_DP
    }
}

/**
 * 日课首页/答题反馈里的晓灵小状态条。
 *
 * 外层始终只有一行：头像 + 三行文字信息 + XP，约 56~64dp 高，
 * 适合插在“今天要做的三件事”卡片之间。所有文本都限制单行并省略，
 * 375dp 屏幕（列表内容宽约 339dp）下不会横向溢出。
 */
@Composable
fun SpiritBadge(
    state: SpiritState,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val palette = PoxiaoThemeState.palette
    val shape = RoundedCornerShape(18.dp)
    val clickModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.card)
            .border(1.dp, palette.cardBorder.copy(alpha = 0.30f), shape)
            .then(clickModifier)
            .padding(
                horizontal = SpiritBadgeLayout.HORIZONTAL_PADDING_DP.dp,
                vertical = SpiritBadgeLayout.VERTICAL_PADDING_DP.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpiritAvatar(state = state, size = SpiritBadgeLayout.AVATAR_SIZE_DP.dp)
        Spacer(Modifier.width(SpiritBadgeLayout.AVATAR_GAP_DP.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = state.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    maxLines = 1,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = state.stageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Lv.${state.level}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(4.dp))
            SpiritProgressBar(
                progress = state.stageProgressPercent / 100f,
                color = palette.primary,
                track = palette.cardBorder.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = "晓灵阶段进度 ${state.stageProgressPercent}%"
                    },
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${state.moodLabel} · ${state.suggestion}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(SpiritBadgeLayout.XP_GAP_DP.dp))
        Text(
            text = formatSpiritExperience(state.experience),
            modifier = Modifier.widthIn(max = SpiritBadgeLayout.XP_MAX_WIDTH_DP.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = palette.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * XP 展示永远不为负；超过一万时压缩成 `12.3k XP`，避免长数字挤压 375dp 布局。
 */
internal fun formatSpiritExperience(experience: Int): String {
    val safe = experience.coerceAtLeast(0)
    return if (safe >= 10_000) {
        val tenths = safe / 100
        "${tenths / 10}.${tenths % 10}k XP"
    } else {
        "$safe XP"
    }
}

/** 轻量进度条：避免依赖不同 Material3 版本的 LinearProgressIndicator API。 */
@Composable
internal fun SpiritProgressBar(
    progress: Float,
    color: Color,
    track: Color,
    modifier: Modifier = Modifier,
    height: Dp = 5.dp,
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(percent = 50))
            .background(track),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .background(color),
        )
    }
}

/** 8 大家族的稳定主色，未知家族回退到当前主题主色。 */
internal fun spiritAccentColor(familyKey: String, fallback: Color): Color {
    return when (familyKey) {
        "dawnfox" -> Color(0xFFE08A4C)
        "bookcat" -> Color(0xFF7A8FB8)
        "cloudrabbit" -> Color(0xFF9BC7E8)
        "dawndragon" -> Color(0xFFD6A84F)
        "wisdomdeer" -> Color(0xFF78A56B)
        "moonjelly" -> Color(0xFFA68BD9)
        "circuitbird" -> Color(0xFF4FB8A8)
        "sproutling" -> Color(0xFF8FC46A)
        else -> fallback
    }
}

/** 375dp 预览：确认单行徽章在最大内容下仍不横向溢出。 */
@Preview(
    name = "SpiritBadge 375dp",
    widthDp = 375,
    heightDp = 140,
    showBackground = true,
)
@Composable
private fun SpiritBadge375Preview() {
    PoxiaoTheme {
        Box(modifier = Modifier.padding(18.dp)) {
            SpiritBadge(
                state = SpiritStateBuilder().build(
                    SpiritProgress(
                        experience = 760,
                        reviewsCompleted = 60,
                        correctReviews = 52,
                        currentStreakDays = 9,
                        bestStreakDays = 9,
                        awardedStreakDays = 9,
                        todayPlanTotal = 5,
                        todayPlanDone = 2,
                    ),
                ),
            )
        }
    }
}
