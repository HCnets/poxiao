package com.poxiao.app.ui.plan

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.R
import com.poxiao.app.notes.CourseNoteSeed
import com.poxiao.app.schedule.AcademicRepository
import com.poxiao.app.ui.schedule.CampusScheduleScreen
import com.poxiao.app.zhijing.ui.plan.CampusPlanBoardScreen

private val PlanBlue = Color(0xFF3B7DF8)
private val PlanBlueDeep = Color(0xFF1F5FE0)
private val PlanBlueSoft = Color(0xFFEAF2FF)
private val PlanInk = Color(0xFF17233A)
private val PlanSoft = Color(0xFF6B7890)
private val PlanBg = Color(0xFFF5F9FF)
private val PlanCard = Color.White

private enum class PlanTabSegment(val label: String) {
    Timetable("课表"),
    Board("计划看板"),
    Review("复习计划"),
}

/**
 * 计划一级 Tab：课表 / 计划看板 / 复习计划三段式。
 *
 * 三个子页都保留真实数据源；只统一壳和分段，不复制业务。
 */
@Composable
fun CampusPlanTabScreen(
    repository: AcademicRepository,
    onOpenAcademicAccount: () -> Unit = {},
    onOpenCourseNotes: (CourseNoteSeed) -> Unit = {},
    onOpenEmptyClassrooms: () -> Unit = {},
    onOpenPaperLibrary: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var segment by remember { mutableStateOf(PlanTabSegment.Timetable) }

    Column(modifier = modifier.fillMaxSize().background(PlanBg)) {
        PlanTabHero(segment = segment, onSelect = { segment = it })
        Box(modifier = Modifier.weight(1f)) {
            when (segment) {
                PlanTabSegment.Timetable -> CampusScheduleScreen(
                    repository = repository,
                    onOpenAcademicAccount = onOpenAcademicAccount,
                    onOpenCourseNotes = onOpenCourseNotes,
                    onOpenEmptyClassrooms = onOpenEmptyClassrooms,
                    onOpenPlanBoard = { segment = PlanTabSegment.Board },
                    onOpenReviewPlanner = { segment = PlanTabSegment.Review },
                    embedded = true,
                    modifier = Modifier.fillMaxSize(),
                )
                PlanTabSegment.Board -> CampusPlanBoardScreen(
                    embedded = true,
                    onBack = { segment = PlanTabSegment.Timetable },
                    modifier = Modifier.fillMaxSize(),
                )
                PlanTabSegment.Review -> CampusReviewPlanSegment(
                    onOpenPlanBoard = { segment = PlanTabSegment.Board },
                    onOpenPaperLibrary = onOpenPaperLibrary,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun PlanTabHero(
    segment: PlanTabSegment,
    onSelect: (PlanTabSegment) -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().height(226.dp)) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0x22FFFFFF), Color(0xAAF5F9FF), PlanBg)),
            ),
        )
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("计划", style = androidx.compose.ui.text.TextStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = PlanInk))
                    Text("课表 · 计划看板 · 复习计划", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PlanSoft))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("南工破晓", style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PlanInk))
                    Text(
                        "让每一次努力\n都看见方向",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, lineHeight = 13.sp, color = PlanSoft, textAlign = TextAlign.End),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(PlanCard.copy(alpha = 0.92f))
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PlanTabSegment.entries.forEach { item ->
                    val selected = item == segment
                    Surface(
                        modifier = Modifier.weight(1f).clickable { onSelect(item) },
                        shape = RoundedCornerShape(13.dp),
                        color = if (selected) PlanBlue else Color.Transparent,
                    ) {
                        Text(
                            item.label,
                            modifier = Modifier.padding(vertical = 9.dp),
                            textAlign = TextAlign.Center,
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else PlanInk,
                            ),
                        )
                    }
                }
            }
        }
    }
}
