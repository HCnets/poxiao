package com.poxiao.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.todo.TodoQuadrant
import com.poxiao.app.todo.TodoTask
import com.poxiao.app.ui.gamification.GamificationRealms
import com.poxiao.app.ui.gamification.GamificationState

private val CTBlue = Color(0xFF3B7DF8)
private val CTBlueSoft = Color(0xFFEAF2FF)
private val CTGreen = Color(0xFF4FAE74)
private val CTGreenSoft = Color(0xFFE8F7EE)
private val CTPurple = Color(0xFF8B6FD6)
private val CTPurpleSoft = Color(0xFFF0EBFF)
private val CTPink = Color(0xFFE05A5A)
private val CTPinkSoft = Color(0xFFFDE8E8)
private val CTInk = Color(0xFF17233A)
private val CTSoft = Color(0xFF6B7890)
private val CTLine = Color(0xFFE6EDF7)

/** 蓝白校园系统的待办总览：四指标 + 轻量 XP + 四象限，全部在一屏内。 */
@Composable
internal fun CampusTodoOverviewCard(
    tasks: List<TodoTask>,
    completedCount: Int,
    focusCount: Int,
    gamificationState: GamificationState?,
    modifier: Modifier = Modifier,
) {
    val achieved = tasks.count { it.focusGoal > 0 && it.focusCount >= it.focusGoal }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .padding(16.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            CTMetric("总任务", tasks.size.toString(), CTInk, Modifier.weight(1f))
            CTMetric("已完成", completedCount.toString(), CTGreen, Modifier.weight(1f))
            CTMetric("专注回写", "$focusCount 次", CTBlue, Modifier.weight(1f))
            CTMetric("目标达成", achieved.toString(), CTPurple, Modifier.weight(1f))
        }
        if (gamificationState != null) {
            Spacer(Modifier.height(14.dp))
            val realm = GamificationRealms.nameForLevel(gamificationState.level)
            val progress = GamificationRealms.progressInLevel(gamificationState).coerceIn(0f, 1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "修仙境界 · $realm",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CTInk,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "Lv.${gamificationState.level}",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = CTSoft),
                )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = CTBlue,
                trackColor = CTBlueSoft,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
        Spacer(Modifier.height(14.dp))
        val entries = TodoQuadrant.entries
        entries.chunked(2).forEachIndexed { rowIndex, rowItems ->
            if (rowIndex > 0) Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems.forEach { quadrant ->
                    CTQuadrant(
                        title = quadrant.title,
                        count = tasks.count { it.quadrant == quadrant },
                        accent = when (quadrant) {
                            TodoQuadrant.ImportantUrgent -> CTPink
                            TodoQuadrant.ImportantNotUrgent -> CTBlue
                            TodoQuadrant.UrgentNotImportant -> CTPurple
                            else -> CTGreen
                        },
                        background = when (quadrant) {
                            TodoQuadrant.ImportantUrgent -> CTPinkSoft
                            TodoQuadrant.ImportantNotUrgent -> CTBlueSoft
                            TodoQuadrant.UrgentNotImportant -> CTPurpleSoft
                            else -> CTGreenSoft
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CTMetric(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = color,
            ),
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = CTSoft),
            maxLines = 1,
        )
    }
}

@Composable
private fun CTQuadrant(
    title: String,
    count: Int,
    accent: Color,
    background: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(background.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = CTInk,
            ),
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$count",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                ),
            )
        }
    }
}
