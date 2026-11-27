package com.poxiao.app.insights.study

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.R
import kotlin.math.max

internal object StudyColors {
    val Blue = Color(0xFF3B7DF8)
    val Deep = Color(0xFF1E5FD8)
    val BlueSoft = Color(0xFFEAF2FF)
    val Ink = Color(0xFF17233A)
    val Soft = Color(0xFF6B7890)
    val Bg = Color(0xFFF5F9FF)
    val Card = Color.White
    val Line = Color(0xFFE6EEFA)
    val Green = Color(0xFF4FAE74)
    val GreenSoft = Color(0xFFE8F7EE)
    val Orange = Color(0xFFF08A4B)
    val OrangeSoft = Color(0xFFFFF1E7)
    val Red = Color(0xFFE05A5A)
    val RedSoft = Color(0xFFFDE8E8)
    val Purple = Color(0xFF8B6FD6)
    val PurpleSoft = Color(0xFFF0EBFF)
    val Teal = Color(0xFF3FB6A8)
    val TealSoft = Color(0xFFE6F7F5)
}

@Composable
internal fun StudyHero(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    height: Dp = 238.dp,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxWidth().height(height)) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.18f),
                    0.55f to Color.Transparent,
                    0.86f to StudyColors.Bg.copy(alpha = 0.72f),
                    1f to StudyColors.Bg,
                ),
            ),
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0.52f), Color.Transparent, Color.White.copy(alpha = 0.16f)),
                ),
            ),
        )
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp),
        ) {
            StudyTopBar(title = title, subtitle = subtitle, onBack = onBack, trailing = trailing)
            content()
        }
    }
}

@Composable
internal fun StudyTopBar(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)?,
    trailing: (@Composable () -> Unit)? = null,
) {
    Box(modifier = Modifier.fillMaxWidth().height(58.dp)) {
        if (onBack != null) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.align(Alignment.CenterStart).size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = StudyColors.Ink, modifier = Modifier.size(21.dp))
                }
            }
        }
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = studyText(20, FontWeight.ExtraBold, StudyColors.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = studyText(9, FontWeight.Normal, StudyColors.Soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) {
            Box(modifier = Modifier.align(Alignment.CenterEnd)) { trailing() }
        }
    }
}

@Composable
internal fun StudyMascot(modifier: Modifier = Modifier, size: Dp = 120.dp) {
    Image(
        painter = painterResource(R.drawable.home_mascot),
        contentDescription = null,
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit,
    )
}

@Composable
internal fun StudyCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(StudyColors.Card).padding(padding),
        content = content,
    )
}

@Composable
internal fun StudySectionHeader(
    title: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), style = studyText(15, FontWeight.ExtraBold, StudyColors.Ink))
        if (action != null) {
            Row(
                modifier = Modifier.clickable(enabled = onAction != null) { onAction?.invoke() }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, style = studyText(9, FontWeight.Medium, StudyColors.Soft))
                if (onAction != null) {
                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}

@Composable
internal fun StudyMetric(
    icon: ImageVector,
    color: Color,
    value: String,
    unit: String,
    label: String,
    modifier: Modifier = Modifier,
    delta: String? = null,
    deltaColor: Color = StudyColors.Green,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = studyText(19, FontWeight.ExtraBold, StudyColors.Ink))
            if (unit.isNotBlank()) Text(unit, modifier = Modifier.padding(start = 1.dp, bottom = 2.dp), style = studyText(9, FontWeight.Medium, StudyColors.Soft))
        }
        Text(label, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
        if (delta != null) {
            Text(delta, style = studyText(7, FontWeight.Medium, deltaColor), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun StudyPill(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = if (active) StudyColors.Blue else Color.White.copy(alpha = 0.72f),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = studyText(9, if (active) FontWeight.Bold else FontWeight.Medium, if (active) Color.White else StudyColors.Soft),
        )
    }
}

@Composable
internal fun StudyActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    icon: ImageVector? = null,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (primary) StudyColors.Blue else Color.White,
        border = if (primary) null else androidx.compose.foundation.BorderStroke(1.dp, StudyColors.Line),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (primary) Color.White else StudyColors.Blue, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
            }
            Text(text, style = studyText(12, FontWeight.Bold, if (primary) Color.White else StudyColors.Deep))
        }
    }
}

@Composable
internal fun StudyRing(
    percent: Int,
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 7.dp,
    label: String? = null,
    textSize: Int = 17,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2
            drawArc(
                color = Color(0xFFE9F0FC),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = color,
                startAngle = 135f,
                sweepAngle = 270f * (percent.coerceIn(0, 100) / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$percent%", style = studyText(textSize, FontWeight.ExtraBold, StudyColors.Ink))
            if (label != null) Text(label, style = studyText(7, FontWeight.Normal, StudyColors.Soft))
        }
    }
}

@Composable
internal fun StudyLineChart(
    points: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    color: Color = StudyColors.Blue,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.fillMaxWidth().height(122.dp)) {
            if (points.isEmpty()) return@Canvas
            val maxValue = max(points.maxOrNull() ?: 1f, 1f)
            val left = 2.dp.toPx()
            val right = size.width - 2.dp.toPx()
            val top = 10.dp.toPx()
            val bottom = size.height - 8.dp.toPx()
            val step = if (points.size <= 1) 0f else (right - left) / (points.size - 1)
            val coords = points.mapIndexed { index, value ->
                Offset(left + step * index, bottom - (bottom - top) * (value / maxValue))
            }
            val path = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                coords.drop(1).forEach { lineTo(it.x, it.y) }
            }
            val area = Path().apply {
                moveTo(coords.first().x, bottom)
                coords.forEach { lineTo(it.x, it.y) }
                lineTo(coords.last().x, bottom)
                close()
            }
            drawPath(
                path = area,
                brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), color.copy(alpha = 0.01f))),
            )
            drawPath(path = path, color = color, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
            coords.forEach { point ->
                drawCircle(color = Color.White, radius = 4.dp.toPx(), center = point)
                drawCircle(color = color, radius = 2.5.dp.toPx(), center = point)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { label ->
                Text(label, style = studyText(7, FontWeight.Normal, StudyColors.Soft), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun StudyDonut(
    slices: List<Pair<Color, Float>>,
    centerTop: String,
    centerBottom: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 15.dp.toPx()
            val inset = stroke / 2
            val total = slices.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(0.0001f)
            var start = -90f
            slices.forEach { (color, value) ->
                val sweep = 360f * (value / total)
                drawArc(
                    color = color,
                    startAngle = start + 2f,
                    sweepAngle = (sweep - 4f).coerceAtLeast(0.5f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTop, style = studyText(16, FontWeight.ExtraBold, StudyColors.Ink), maxLines = 1)
            Text(centerBottom, style = studyText(7, FontWeight.Normal, StudyColors.Soft))
        }
    }
}

@Composable
internal fun StudyBarChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    color: Color = StudyColors.Blue,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(118.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        val maxValue = max(values.maxOrNull() ?: 1f, 1f)
        values.forEachIndexed { index, value ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(
                    if (value <= 0f) "0" else value.toInt().toString(),
                    style = studyText(7, FontWeight.Medium, StudyColors.Soft),
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height((12 + 74f * (value / maxValue)).dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.55f), color))),
                )
                Spacer(Modifier.height(4.dp))
                Text(labels.getOrElse(index) { "" }, style = studyText(7, FontWeight.Normal, StudyColors.Soft), maxLines = 1)
            }
        }
    }
}

@Composable
internal fun StudyEmptyCard(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFF7FAFF)).padding(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = studyText(10, FontWeight.Normal, StudyColors.Soft), textAlign = TextAlign.Center)
    }
}

internal fun studyText(size: Int, weight: FontWeight, color: Color) =
    androidx.compose.ui.text.TextStyle(fontSize = size.sp, fontWeight = weight, color = color)

@Composable
internal fun StudyScreenBackground(content: @Composable BoxScope.() -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(StudyColors.Bg), content = content)
}

@Composable
internal fun StudyFooterSpace(height: Dp = 28.dp) {
    Spacer(Modifier.height(height))
}

@Composable
internal fun StudyDelta(current: Int, previous: Int, unit: String = ""): Pair<String, Color> {
    val diff = current - previous
    return when {
        diff > 0 -> "+$diff$unit" to StudyColors.Green
        diff < 0 -> "$diff$unit" to StudyColors.Red
        else -> "持平" to StudyColors.Soft
    }
}
