package com.poxiao.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.theme.PoxiaoThemeState

@Composable
internal fun SearchResultRow(
    result: HomeSearchResult,
    onClick: () -> Unit,
) {
    val accent = when (result.category) {
        HomeSearchCategory.Course -> PoxiaoThemeState.palette.primary
        HomeSearchCategory.Note -> PoxiaoThemeState.palette.ink
        HomeSearchCategory.Todo -> PoxiaoThemeState.palette.islandEnd
        HomeSearchCategory.Grade -> PoxiaoThemeState.palette.secondary
        HomeSearchCategory.Building -> PoxiaoThemeState.palette.ambientGlow
    }
    val palette = PoxiaoThemeState.palette
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = palette.card.copy(alpha = 0.64f),
        border = BorderStroke(0.75.dp, palette.cardBorder.copy(alpha = 0.26f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = PoxiaoThemeState.palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${result.category.title} · ${result.subtitle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PoxiaoThemeState.palette.ink.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = result.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = PoxiaoThemeState.palette.ink.copy(alpha = 0.64f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ActionPill("进入", accent, onClick = onClick)
        }
    }
}
