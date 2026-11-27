package com.poxiao.app.ui.schedule

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.R
import com.poxiao.app.notes.CourseNoteSeed
import com.poxiao.app.schedule.AcademicRepository
import com.poxiao.app.schedule.AcademicCourseBlock
import com.poxiao.app.schedule.AcademicTerm
import com.poxiao.app.schedule.AcademicTimeSlot
import com.poxiao.app.schedule.AcademicWeek
import com.poxiao.app.schedule.AcademicWeekDay
import com.poxiao.app.schedule.AcademicWeekSchedule
import com.poxiao.app.schedule.AcademicSchedulePreview
import com.poxiao.app.zhijing.domain.plan.PeriodTable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

private val SBlue = Color(0xFF3B7DF8)
private val SBlueDeep = Color(0xFF1F5FE0)
private val SBlueSoft = Color(0xFFEAF2FF)
private val SGreen = Color(0xFF4FAE74)
private val SGreenSoft = Color(0xFFE8F7EE)
private val SOrange = Color(0xFFF08A4B)
private val SOrangeSoft = Color(0xFFFFF0E2)
private val SPurple = Color(0xFF8B6FD6)
private val SPurpleSoft = Color(0xFFF0EBFF)
private val SRed = Color(0xFFE05A5A)
private val SRedSoft = Color(0xFFFDE8E8)
private val SInk = Color(0xFF17233A)
private val SSoft = Color(0xFF6B7890)
private val SBg = Color(0xFFF5F9FF)
private val SCard = Color.White
private val SLine = Color(0xFFE6EDF7)
private val sDate = DateTimeFormatter.ofPattern("M月d日")
private val sShort = DateTimeFormatter.ofPattern("MM/dd")
private val sWeekday = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

private enum class ScheduleRoute { Week, Day, Add, Exam }

@Composable
internal fun CampusScheduleScreen(
    repository: AcademicRepository,
    onOpenAcademicAccount: () -> Unit = {},
    onOpenCourseNotes: (CourseNoteSeed) -> Unit = {},
    onOpenEmptyClassrooms: () -> Unit = {},
    onOpenPlanBoard: () -> Unit = {},
    onOpenReviewPlanner: () -> Unit = {},
    embedded: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val liveState by repository.observeUiState().collectAsState()
    val isPreview = liveState.weekSchedule.courses.isEmpty()
    val schedule = remember(isPreview, liveState.weekSchedule) {
        if (isPreview) campusPreviewSchedule() else liveState.weekSchedule
    }
    val table = remember(schedule) { PeriodTable.fromSchedule(schedule) }
    var localCourses by remember { mutableStateOf(CampusScheduleStore.load(context)) }
    val courses = remember(schedule, localCourses, table) {
        schedule.courses.map { it.toCampusCourse(table) } +
            localCourses.map { it.toCampusCourse(table) }
    }
    var route by remember { mutableStateOf(ScheduleRoute.Week) }
    val today = LocalDate.now()
    var weekOffset by remember {
        mutableIntStateOf(if (today.dayOfWeek.value >= 6) 1 else 0)
    }
    val monday = remember(weekOffset) {
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .plusWeeks(weekOffset.toLong())
    }
    val dates = remember(monday) { (0..6).map { monday.plusDays(it.toLong()) } }
    val todayIndex = today.dayOfWeek.value
    var selectedDay by remember {
        mutableIntStateOf(
            if (courses.any { it.dayOfWeek == todayIndex }) todayIndex else 1,
        )
    }
    val selectedCourses = remember(courses, selectedDay) {
        courses.filter { it.dayOfWeek == selectedDay }.sortedBy { it.startMinute }
    }
    val dayLabel = "${dates[selectedDay - 1].format(sDate)} ${sWeekday[selectedDay - 1]}"

    fun saveLocal(course: CampusLocalCourse) {
        val updated = localCourses + course
        localCourses = updated
        CampusScheduleStore.save(context, updated)
        selectedDay = course.dayOfWeek
        route = ScheduleRoute.Week
        Toast.makeText(context, "已添加课程：${course.courseName}", Toast.LENGTH_SHORT).show()
    }

    when (route) {
        ScheduleRoute.Week -> CampusWeekPage(
            isPreview = isPreview,
            weekCount = courses.size,
            dayCount = selectedCourses.size,
            dates = dates,
            selectedDay = selectedDay,
            today = today,
            dayLabel = dayLabel,
            courses = selectedCourses,
            table = table,
            onSelectDay = { selectedDay = it },
            onPrevWeek = { weekOffset -= 1 },
            onNextWeek = { weekOffset += 1 },
            onToday = { weekOffset = 0; selectedDay = todayIndex },
            onOpenDay = { route = ScheduleRoute.Day },
            onAddCourse = { route = ScheduleRoute.Add },
            onExamWeek = { route = ScheduleRoute.Exam },
            onLogin = onOpenAcademicAccount,
            onOpenNotes = {
                val first = selectedCourses.firstOrNull()
                if (first != null) {
                    onOpenCourseNotes(
                        CourseNoteSeed(
                            courseName = first.courseName,
                            teacher = first.teacher,
                            classroom = first.room,
                        ),
                    )
                } else {
                    onOpenCourseNotes(CourseNoteSeed(courseName = "课程笔记"))
                }
            },
            onOpenClassrooms = onOpenEmptyClassrooms,
            onOpenPlanBoard = onOpenPlanBoard,
            onOpenReviewPlanner = onOpenReviewPlanner,
            embedded = embedded,
            modifier = modifier,
        )

        ScheduleRoute.Day -> CampusDayPage(
            dayLabel = dayLabel,
            dates = dates,
            selectedDay = selectedDay,
            today = today,
            courses = selectedCourses,
            table = table,
            onBack = { route = ScheduleRoute.Week },
            onSelectDay = { selectedDay = it },
            onPrevWeek = { weekOffset -= 1 },
            onNextWeek = { weekOffset += 1 },
            onToday = { weekOffset = 0; selectedDay = todayIndex },
            onOpenNotes = {
                val first = selectedCourses.firstOrNull()
                if (first != null) {
                    onOpenCourseNotes(
                        CourseNoteSeed(
                            courseName = first.courseName,
                            teacher = first.teacher,
                            classroom = first.room,
                        ),
                    )
                } else {
                    onOpenCourseNotes(CourseNoteSeed(courseName = "课程笔记"))
                }
            },
            onAddCourse = { route = ScheduleRoute.Add },
            onOpenClassrooms = onOpenEmptyClassrooms,
            modifier = modifier,
        )

        ScheduleRoute.Add -> CampusAddCoursePage(
            onBack = { route = ScheduleRoute.Week },
            onSave = ::saveLocal,
            modifier = modifier,
        )

        ScheduleRoute.Exam -> CampusExamPage(
            schedule = schedule,
            selectedDay = selectedDay,
            dates = dates,
            today = today,
            onBack = { route = ScheduleRoute.Week },
            onSelectDay = { selectedDay = it },
            modifier = modifier,
        )
    }
}

@Composable
private fun CampusWeekPage(
    isPreview: Boolean,
    weekCount: Int,
    dayCount: Int,
    dates: List<LocalDate>,
    selectedDay: Int,
    today: LocalDate,
    dayLabel: String,
    courses: List<CampusCourse>,
    table: PeriodTable,
    onSelectDay: (Int) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onToday: () -> Unit,
    onOpenDay: () -> Unit,
    onAddCourse: () -> Unit,
    onExamWeek: () -> Unit,
    onLogin: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenClassrooms: () -> Unit,
    onOpenPlanBoard: () -> Unit,
    onOpenReviewPlanner: () -> Unit,
    embedded: Boolean = false,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(SBg),
        contentPadding = PaddingValues(bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (embedded) {
            item { CompactScheduleStats(weekCount = weekCount, dayCount = dayCount) }
        } else {
            item {
                ScheduleHero(
                    isPreview = isPreview,
                    weekCount = weekCount,
                    dayCount = dayCount,
                    onLogin = onLogin,
                )
            }
            item {
                PlanToolsRow(
                    onOpenPlanBoard = onOpenPlanBoard,
                    onOpenReviewPlanner = onOpenReviewPlanner,
                )
            }
        }
        item {
            ScheduleDateStrip(
                dates = dates,
                selectedDay = selectedDay,
                today = today,
                onSelectDay = onSelectDay,
                onPrevWeek = onPrevWeek,
                onNextWeek = onNextWeek,
            )
        }
        item {
            DayHeader(dayLabel = dayLabel, onToday = onToday, onExamWeek = onExamWeek)
        }
        item {
            ScheduleTimeline(
                courses = courses,
                table = table,
                detailed = false,
                onOpenDay = onOpenDay,
                onEmptyAdd = onAddCourse,
            )
        }
        item {
            ScheduleQuickActions(
                onSchedule = onOpenDay,
                onAddCourse = onAddCourse,
                onExamWeek = onExamWeek,
                onStatistics = onExamWeek,
            )
        }
    }
}

@Composable
private fun CompactScheduleStats(weekCount: Int, dayCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ScheduleCompactMetric("$weekCount", "本周课程", SBlue, Modifier.weight(1f))
        ScheduleCompactMetric("$dayCount", "当天课程", SGreen, Modifier.weight(1f))
        Column(
            modifier = Modifier.weight(1.3f).clip(RoundedCornerShape(14.dp)).background(SCard).padding(12.dp),
        ) {
            Text("每一段专注的时光，都会在未来发光。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = SInk))
            Text("—— 南工破晓", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = SSoft))
        }
    }
}

@Composable
private fun ScheduleCompactMetric(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clip(RoundedCornerShape(14.dp)).background(SCard).padding(12.dp)) {
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = SSoft))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = androidx.compose.ui.text.TextStyle(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = color))
            Text(" 节", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = SSoft))
        }
    }
}

@Composable
private fun PlanToolsRow(
    onOpenPlanBoard: () -> Unit,
    onOpenReviewPlanner: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PToolCard(
            title = "计划看板",
            subtitle = "7 天路径 · 拖动重排",
            icon = Icons.Rounded.ViewKanban,
            tint = SBlue,
            bg = SBlueSoft,
            onClick = onOpenPlanBoard,
            modifier = Modifier.weight(1f),
        )
        PToolCard(
            title = "复习计划",
            subtitle = "考试倒排 · 每日分钟",
            icon = Icons.Outlined.Checklist,
            tint = SOrange,
            bg = SOrangeSoft,
            onClick = onOpenReviewPlanner,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PToolCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SCard)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SInk))
            Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = SSoft), maxLines = 1)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SSoft, modifier = Modifier.size(13.dp))
    }
}

@Composable
private fun CampusDayPage(
    dayLabel: String,
    dates: List<LocalDate>,
    selectedDay: Int,
    today: LocalDate,
    courses: List<CampusCourse>,
    table: PeriodTable,
    onBack: () -> Unit,
    onSelectDay: (Int) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onToday: () -> Unit,
    onOpenNotes: () -> Unit,
    onAddCourse: () -> Unit,
    onOpenClassrooms: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(SBg),
        contentPadding = PaddingValues(bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScheduleSubHeader(
                title = dayLabel,
                subtitle = "把每一节课，走成更好的自己。",
                onBack = onBack,
            )
        }
        item {
            ScheduleDateStrip(
                dates = dates,
                selectedDay = selectedDay,
                today = today,
                onSelectDay = onSelectDay,
                onPrevWeek = onPrevWeek,
                onNextWeek = onNextWeek,
            )
        }
        item {
            DayHeader(dayLabel = dayLabel, onToday = onToday, onExamWeek = null)
        }
        item {
            ScheduleTimeline(
                courses = courses,
                table = table,
                detailed = true,
                onOpenDay = {},
                onEmptyAdd = onAddCourse,
            )
        }
        item {
            ConflictCard()
        }
        item {
            DayActionGrid(
                onOpenNotes = onOpenNotes,
                onAddCourse = onAddCourse,
                onOpenClassrooms = onOpenClassrooms,
            )
        }
    }
}

@Composable
private fun ScheduleHero(
    isPreview: Boolean,
    weekCount: Int,
    dayCount: Int,
    onLogin: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().height(310.dp)) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x33FFFFFF), Color(0x66F5F9FF), SBg),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "课表",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = SInk,
                            ),
                        )
                        if (isPreview) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                onClick = onLogin,
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.9f),
                            ) {
                                Text(
                                    "演示 · 去登录",
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SBlueDeep,
                                    ),
                                )
                            }
                        }
                    }
                    Text(
                        "把每一节课，走成更好的自己。",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = SSoft),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "南工破晓",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = SInk,
                        ),
                    )
                    Text(
                        "让每一次努力\n都看见方向",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 9.sp,
                            lineHeight = 13.sp,
                            color = SSoft,
                            textAlign = TextAlign.End,
                        ),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                HMetric(
                    icon = Icons.Rounded.CalendarMonth,
                    label = "本周课程数",
                    value = "$weekCount",
                    unit = "节",
                    hint = "按本周课表统计",
                    tint = SBlue,
                    bg = SBlueSoft,
                    modifier = Modifier.weight(1f),
                )
                HMetric(
                    icon = Icons.Outlined.Checklist,
                    label = "当天课程数",
                    value = "$dayCount",
                    unit = "节",
                    hint = "加油，按计划来！",
                    tint = SGreen,
                    bg = SGreenSoft,
                    modifier = Modifier.weight(1f),
                )
                QuoteCard(
                    text = "每一段专注的\n时光，都会在未来\n发光。",
                    modifier = Modifier.weight(1.05f),
                )
            }
        }
    }
}

@Composable
private fun HMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    unit: String,
    hint: String,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.94f))
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(5.dp))
            Text(
                label,
                maxLines = 1,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Medium,
                    color = SSoft,
                ),
            )
        }
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 24.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SInk,
                ),
            )
            Text(
                " $unit",
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = SSoft),
            )
        }
        Text(
            hint,
            style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = SSoft),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuoteCard(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.88f))
            .padding(10.dp),
    ) {
        Text(
            text,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 10.sp,
                lineHeight = 15.sp,
                color = SInk,
            ),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "—— 南工破晓",
            style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = SSoft),
        )
    }
}

@Composable
private fun ScheduleDateStrip(
    dates: List<LocalDate>,
    selectedDay: Int,
    today: LocalDate,
    onSelectDay: (Int) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        shape = RoundedCornerShape(18.dp),
        color = SCard,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevWeek, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一周", tint = SSoft)
            }
            dates.forEachIndexed { index, date ->
                val selected = index + 1 == selectedDay
                val isToday = date == today
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) SBlue else Color.Transparent)
                        .clickable { onSelectDay(index + 1) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        date.format(sShort),
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 9.sp,
                            color = if (selected) Color.White.copy(alpha = 0.85f) else SSoft,
                        ),
                    )
                    Text(
                        sWeekday[index],
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else SInk,
                        ),
                    )
                    if (isToday) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(3.dp)
                                .clip(CircleShape)
                                .background(if (selected) Color.White else SBlue),
                        )
                    }
                }
            }
            IconButton(onClick = onNextWeek, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "下一周", tint = SSoft)
            }
        }
    }
}

@Composable
private fun DayHeader(
    dayLabel: String,
    onToday: () -> Unit,
    onExamWeek: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            dayLabel,
            modifier = Modifier.weight(1f),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = SInk,
            ),
        )
        if (onExamWeek != null) {
            Text(
                "考试周",
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onExamWeek)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBlueDeep,
                ),
            )
        }
        Text(
            "回到今天",
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onToday)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = SBlueDeep),
        )
    }
}

@Composable
private fun ScheduleTimeline(
    courses: List<CampusCourse>,
    table: PeriodTable,
    detailed: Boolean,
    onOpenDay: () -> Unit,
    onEmptyAdd: () -> Unit,
) {
    val slots = table.all
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(SCard)
            .padding(14.dp),
    ) {
        if (courses.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = SSoft,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text("今天没有课程安排", style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = SInk, fontWeight = FontWeight.Bold))
                Text("可以去添加一门课程，或享受自由时间。", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = SSoft))
                Spacer(Modifier.height(10.dp))
                Surface(
                    onClick = onEmptyAdd,
                    shape = RoundedCornerShape(10.dp),
                    color = SBlue,
                ) {
                    Text(
                        "+ 添加课程",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold),
                    )
                }
            }
            return@Column
        }

        val byMajor = courses.groupBy { it.majorIndex }
        var lastEnd = 0
        slots.forEachIndexed { index, slot ->
            if (index == 2) {
                TimeGapRow(time = "12:00", text = "午休时间，放松一下～")
            }
            val slotCourses = byMajor[slot.majorIndex].orEmpty()
            if (slotCourses.isNotEmpty()) {
                slotCourses.forEach { course ->
                    CourseBlock(course = course, detailed = detailed, onClick = onOpenDay)
                    Spacer(Modifier.height(10.dp))
                    lastEnd = maxOf(lastEnd, course.endMinute)
                }
            }
        }
        if (lastEnd in 1..(16 * 60)) {
            TimeGapRow(time = formatMinute(lastEnd), text = "下午没有课程，享受自由时光吧！")
        }
        TimeGapRow(time = "20:00", text = "今天的课程已结束，辛苦了！")
    }
}

@Composable
private fun TimeGapRow(time: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            time,
            modifier = Modifier.width(48.dp),
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = SSoft),
        )
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(SLine),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFF8FAFD))
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = SSoft),
            )
        }
    }
}

@Composable
private fun CourseBlock(
    course: CampusCourse,
    detailed: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            localStart(course.timeRange),
            modifier = Modifier.width(48.dp).padding(top = 4.dp),
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = SSoft),
        )
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(course.accent),
        )
        Spacer(Modifier.width(8.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(course.accent.copy(alpha = 0.10f))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    course.timeRange,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = SSoft),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (course.required) "必修" else "选考",
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(course.accent.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = course.accent,
                    ),
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                course.courseName,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SInk,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = SSoft, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    course.room.ifBlank { "教室待补充" },
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = SSoft),
                )
                if (detailed && course.teacher.isNotBlank()) {
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.Outlined.Person, contentDescription = null, tint = SSoft, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(course.teacher, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = SSoft))
                }
            }
            if (detailed) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White.copy(alpha = 0.76f),
                    onClick = onClick,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Notifications, contentDescription = null, tint = SSoft, modifier = Modifier.size(10.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "上课前 ${course.reminderMinutes} 分钟提醒我",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = SSoft),
                            modifier = Modifier.weight(1f),
                        )
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SSoft, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }
    }
}

private fun localStart(timeRange: String): String =
    timeRange.substringBefore(' ').takeIf { it.contains(':') } ?: ""

@Composable
private fun ScheduleQuickActions(
    onSchedule: () -> Unit,
    onAddCourse: () -> Unit,
    onExamWeek: () -> Unit,
    onStatistics: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickTile("课程安排", Icons.Rounded.MenuBook, SBlue, SBlueSoft, onSchedule, Modifier.weight(1f))
        QuickTile("添加课程", Icons.Rounded.Add, SGreen, SGreenSoft, onAddCourse, Modifier.weight(1f))
        QuickTile("考试周", Icons.Rounded.School, SOrange, SOrangeSoft, onExamWeek, Modifier.weight(1f))
        QuickTile("课程统计", Icons.Rounded.Insights, SBlue, Color(0xFFEDEFFF), onStatistics, Modifier.weight(1f))
    }
}

@Composable
private fun QuickTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SCard)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = SInk,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun ConflictCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFFFF1F1))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(CircleShape).background(SRedSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text("!", style = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SRed))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("本日无课程冲突", style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SRed))
            Text("当前没有时间冲突，时间安排很合理！", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = SSoft))
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SSoft, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun DayActionGrid(
    onOpenNotes: () -> Unit,
    onAddCourse: () -> Unit,
    onOpenClassrooms: () -> Unit,
) {
    val actions = listOf(
        Triple("课程笔记", Icons.Rounded.MenuBook, onOpenNotes),
        Triple("作业任务", Icons.Outlined.Checklist, onAddCourse),
        Triple("提醒设置", Icons.Rounded.Notifications, onOpenNotes),
        Triple("添加日程", Icons.Outlined.EditCalendar, onAddCourse),
        Triple("课程资料", Icons.Outlined.Description, onOpenNotes),
        Triple("空教室", Icons.Outlined.Place, onOpenClassrooms),
    )
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        actions.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (title, icon, action) ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SCard)
                            .clickable(onClick = action)
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, contentDescription = null, tint = SBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            title,
                            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = SInk),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CampusAddCoursePage(
    onBack: () -> Unit,
    onSave: (CampusLocalCourse) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var teacher by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    var day by remember { mutableIntStateOf(1) }
    var period by remember { mutableIntStateOf(1) }
    var weekMode by remember { mutableStateOf("全部周次") }
    var color by remember { mutableStateOf(CampusCourseColors.first()) }
    var reminder by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("") }
    var moreOpen by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(SBg),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScheduleSubHeader(
                title = "新建课程",
                subtitle = "把每一门课，都安排得井井有条。",
                onBack = onBack,
            )
        }
        item {
            FormCard {
                FormField("课程名称", "例如：高等数学", name, { name = it }, required = true)
                FormField("授课教师", "例如：张老师", teacher, { teacher = it })
                FormField("上课教室", "例如：教学楼A101", room, { room = it })
            }
        }
        item {
            FormCard {
                FormLabel("上课星期", required = true)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    sWeekday.forEachIndexed { index, label ->
                        SelectChip(
                            text = label,
                            selected = day == index + 1,
                            onClick = { day = index + 1 },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                FormLabel("上课节次", required = true)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CampusPeriods.chunked(6).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { p ->
                                SelectChip(
                                    text = "${p.index}",
                                    selected = period == p.index,
                                    onClick = { period = p.index },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "已选择：第 $period 节（${CampusPeriods[period - 1].rangeLabel}）",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = SSoft),
                )
            }
        }
        item {
            FormCard {
                FormLabel("周次范围", required = true)
                listOf("全部周次", "自定义周次", "单双周").forEach { option ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { weekMode = option }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (weekMode == option) SBlue else Color.Transparent)
                                .then(
                                    if (weekMode == option) Modifier else Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFFE6EDF7)),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (weekMode == option) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White))
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(option, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = SInk))
                    }
                }
                Spacer(Modifier.height(12.dp))
                FormLabel("课程颜色")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CampusCourseColors.forEach { value ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(value))
                                .clickable { color = value },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (color == value) {
                                Text("✓", style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }
        }
        item {
            FormCard {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { moreOpen = !moreOpen },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "更多设置（可选）",
                        modifier = Modifier.weight(1f),
                        style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SInk),
                    )
                    Text(if (moreOpen) "收起" else "展开", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = SSoft))
                }
                if (moreOpen) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = SBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("课前提醒", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = SInk))
                            Text("上课前 10 分钟提醒我", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = SSoft))
                        }
                        Switch(
                            checked = reminder,
                            onCheckedChange = { reminder = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = SBlue),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(200) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("课程备注", fontSize = 10.sp) },
                        placeholder = { Text("例如：带课本、实验报告等", fontSize = 10.sp) },
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onBack,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = SInk),
                ) { Text("取消", fontSize = 12.sp) }
                Button(
                    onClick = {
                        if (name.isBlank()) {
                            Toast.makeText(context, "请填写课程名称", Toast.LENGTH_SHORT).show()
                        } else {
                            onSave(
                                CampusLocalCourse(
                                    courseName = name.trim(),
                                    teacher = teacher.trim(),
                                    room = room.trim(),
                                    dayOfWeek = day,
                                    period = period,
                                    weekMode = weekMode,
                                    colorArgb = color,
                                    reminderMinutes = if (reminder) 10 else 0,
                                    note = note.trim(),
                                ),
                            )
                        }
                    },
                    modifier = Modifier.weight(1.45f).height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SBlueDeep),
                ) { Text("保存课程", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun FormCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(SCard)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun FormField(
    label: String,
    placeholder: String,
    value: String,
    onChange: (String) -> Unit,
    required: Boolean = false,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.width(74.dp),
            style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = SInk),
        )
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text(placeholder, fontSize = 10.sp) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
        )
    }
}

@Composable
private fun FormLabel(text: String, required: Boolean = false) {
    Text(
        if (required) "$text *" else text,
        style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SInk),
    )
}

@Composable
private fun SelectChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(9.dp),
        color = if (selected) SBlue else Color(0xFFF3F6FB),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            textAlign = TextAlign.Center,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) Color.White else SInk,
            ),
        )
    }
}

@Composable
private fun CampusExamPage(
    schedule: AcademicWeekSchedule,
    selectedDay: Int,
    dates: List<LocalDate>,
    today: LocalDate,
    onBack: () -> Unit,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val exams = remember(schedule, dates, today) {
        (0..6).flatMap { index ->
            val date = dates[index]
            val weekday = index + 1
            schedule.courses
                .filter { it.dayOfWeek == weekday }
                .sortedBy { it.majorIndex }
                .map { course ->
                    ExamCardData(
                        name = course.courseName,
                        room = course.classroom,
                        teacher = course.teacher,
                        date = date,
                        dayOfWeek = weekday,
                        daysAway = ChronoUnit.DAYS.between(today, date),
                        time = schedule.timeSlots.firstOrNull { it.majorIndex == course.majorIndex }
                            ?.timeRange ?: "时间待补充",
                        accent = Color(course.accent),
                    )
                }
        }
    }
    val selectedExams = exams.filter { it.dayOfWeek == selectedDay }
    val upcoming = exams.filter { it.daysAway >= 0 }
    val nearest = upcoming.minByOrNull { it.daysAway }
    LazyColumn(
        modifier = modifier.fillMaxSize().background(SBg),
        contentPadding = PaddingValues(bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScheduleSubHeader(
                title = "考试周",
                subtitle = "每一次考试，都是成长的证明。",
                onBack = onBack,
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HMetric(
                    icon = Icons.Rounded.CalendarMonth,
                    label = "本周考核",
                    value = "${exams.size}",
                    unit = "门",
                    hint = "加油，你可以的！",
                    tint = SBlue,
                    bg = SBlueSoft,
                    modifier = Modifier.weight(1f),
                )
                HMetric(
                    icon = Icons.Outlined.AccessTime,
                    label = "最近一场",
                    value = nearest?.daysAway?.toString() ?: "—",
                    unit = "天",
                    hint = nearest?.date?.format(sDate) ?: "本周已结束",
                    tint = SGreen,
                    bg = SGreenSoft,
                    modifier = Modifier.weight(1f),
                )
                QuoteCard("认真准备，\n从容应考。", Modifier.weight(1f))
            }
        }
        item {
            ScheduleDateStrip(
                dates = dates,
                selectedDay = selectedDay,
                today = today,
                onSelectDay = onSelectDay,
                onPrevWeek = {},
                onNextWeek = {},
            )
        }
        item {
            Text(
                "课程与考核安排",
                modifier = Modifier.padding(horizontal = 18.dp),
                style = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = SInk),
            )
        }
        items(selectedExams.size) { index ->
            val exam = selectedExams[index]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SCard)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.width(4.dp).height(62.dp).clip(RoundedCornerShape(4.dp)).background(exam.accent),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(exam.name, style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = SInk), modifier = Modifier.weight(1f))
                        Text("必考", modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(SBlueSoft).padding(horizontal = 6.dp, vertical = 2.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = SBlueDeep, fontWeight = FontWeight.Bold))
                    }
                    Text(exam.time, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = SSoft))
                    Text(
                        "${exam.room.ifBlank { "地点待补充" }} · ${exam.teacher.ifBlank { "教师待补充" }}",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = SSoft),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("距考核", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = SSoft))
                    Text(
                        if (exam.daysAway >= 0) "${exam.daysAway}" else "—",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = if (exam.daysAway >= 0) exam.accent else SSoft),
                    )
                    Text("天", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = SSoft))
                }
            }
        }
    }
}

private data class ExamCardData(
    val name: String,
    val room: String,
    val teacher: String,
    val date: LocalDate,
    val dayOfWeek: Int,
    val daysAway: Long,
    val time: String,
    val accent: Color,
)

@Composable
private fun ScheduleSubHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().height(128.dp)) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0x44FFFFFF), Color(0x99F5F9FF), SBg)),
            ),
        )
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = SInk)
                }
                Text(
                    "返回课表",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = SSoft),
                )
                Spacer(Modifier.weight(1f))
                Text("南工破晓", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SInk))
            }
            Spacer(Modifier.height(2.dp))
            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = SInk))
            Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = SSoft))
        }
    }
}

private fun campusPreviewSchedule(): AcademicWeekSchedule {
    val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val base = AcademicSchedulePreview.schedule
    val days = (0..6).map { index ->
        val date = monday.plusDays(index.toLong())
        AcademicWeekDay(
            weekDay = index + 1,
            label = sWeekday[index],
            date = date.format(sShort),
            fullDate = date.toString(),
        )
    }
    val courses = listOf(
        AcademicCourseBlock("高等数学", "教学楼A101", "张老师", 1, 1, 0xFF3B7DF8),
        AcademicCourseBlock("大学英语", "教学楼B203", "李老师", 1, 2, 0xFF4FAE74),
        AcademicCourseBlock("数据结构", "教学楼C301", "王老师", 1, 3, 0xFFF08A4B),
        AcademicCourseBlock("计算机网络", "教学楼B202", "陈老师", 2, 2, 0xFF39B8A8),
        AcademicCourseBlock("概率论", "教学楼A205", "刘老师", 3, 1, 0xFFE0B13F),
        AcademicCourseBlock("操作系统", "教三楼301", "赵老师", 4, 3, 0xFF8B6FD6),
        AcademicCourseBlock("体育", "东操场", "周老师", 5, 4, 0xFF4FAE74),
    )
    return base.copy(
        days = days,
        courses = courses,
    )
}
