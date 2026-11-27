package com.poxiao.app.zhijing.ui.paper.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val MetaBlue = Color(0xFF3B7DF8)
private val MetaBlueDeep = Color(0xFF1F5FE0)
private val MetaBlueSoft = Color(0xFFEAF2FF)
private val MetaInk = Color(0xFF17233A)
private val MetaSoft = Color(0xFF6B7890)

@Composable
internal fun QuestionMetaBar(
    meta: QuestionMeta,
    modifier: Modifier = Modifier,
    showPaperTitle: Boolean = false,
    onOpenSource: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFF7F9FD))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            meta.typeLabel,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(MetaBlueSoft)
                .padding(horizontal = 6.dp, vertical = 3.dp),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = MetaBlueDeep,
            ),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            repeat(5) { index ->
                Icon(
                    if (index < meta.difficulty) Icons.Rounded.Star else Icons.Outlined.Star,
                    contentDescription = null,
                    tint = if (index < meta.difficulty) MetaBlue else Color(0xFFD5DCE8),
                    modifier = Modifier.size(11.dp),
                )
            }
            Spacer(Modifier.width(3.dp))
            Text(
                "${meta.difficulty}/5",
                style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = MetaSoft),
            )
        }
        Text(
            meta.scoreText,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = if (meta.score > 0.0) MetaInk else MetaSoft,
            ),
        )
        Spacer(Modifier.weight(1f))
        if (meta.source != null) {
            Row(
                modifier = if (onOpenSource != null) {
                    Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onOpenSource)
                } else {
                    Modifier
                }.padding(horizontal = 2.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MetaSoft,
                    modifier = Modifier.size(11.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    if (showPaperTitle) meta.source.fullLabel else meta.source.shortLabel,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = MetaSoft),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (onOpenSource != null) {
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MetaSoft,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        } else {
            Text(
                "来源未标注",
                style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = MetaSoft),
            )
        }
    }
}
