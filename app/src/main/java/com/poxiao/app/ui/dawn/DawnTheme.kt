package com.poxiao.app.ui.dawn

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.R

/**
 * “晨光 · 纸本”视觉系统。
 *
 * 目标不是再做一套 Material 卡片，而是把界面做成一张可读的纸：
 * 大面积留白、细线、衬线标题、单色墨迹、少量金色作为“光”。
 */
object Dawn {
    val Paper = Color(0xFFF4EFE3)
    val PaperDeep = Color(0xFFEDE5D4)
    val PaperRaised = Color(0xFFFBF8EF)
    val Ink = Color(0xFF15251C)
    val InkSoft = Color(0xFF58645A)
    val InkFaint = Color(0xFF8A9389)
    val Jade = Color(0xFF1F5B45)
    val JadeDeep = Color(0xFF123D2E)
    val Gold = Color(0xFFB07A2A)
    val GoldSoft = Color(0xFFD8B978)
    val Vermilion = Color(0xFF9C3D2E)
    val Hairline = Color(0x2415251C)
    val HairlineStrong = Color(0x3D15251C)

    val display = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 54.sp,
        lineHeight = 58.sp,
        letterSpacing = (-0.5).sp,
        fontWeight = FontWeight.Medium,
        color = Ink,
    )

    val title = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.SemiBold,
        color = Ink,
    )

    val section = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        color = Ink,
    )

    val body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        color = Ink,
    )

    val bodySoft = body.copy(color = InkSoft)

    val label = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.2.sp,
        fontWeight = FontWeight.Medium,
        color = InkSoft,
    )

    val number = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 44.sp,
        lineHeight = 46.sp,
        fontWeight = FontWeight.Medium,
        color = JadeDeep,
    )
}

@Composable
fun DawnBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFFF8EAD4),
                    0.28f to Dawn.Paper,
                    1f to Dawn.PaperDeep,
                ),
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Dawn.GoldSoft.copy(alpha = 0.22f), Color.Transparent),
                        radius = 760f,
                    ),
                ),
        )
        content()
    }
}

@Composable
fun DawnHairline(
    modifier: Modifier = Modifier,
    color: Color = Dawn.Hairline,
    thickness: androidx.compose.ui.unit.Dp = 0.7.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
            .clip(RoundedCornerShape(1.dp))
            .background(color),
    )
}

@Composable
fun DawnEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Dawn.InkSoft,
) {
    Text(
        text = text,
        modifier = modifier,
        style = Dawn.label.copy(color = color),
        maxLines = 1,
    )
}
