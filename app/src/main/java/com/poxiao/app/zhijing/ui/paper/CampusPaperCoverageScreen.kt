package com.poxiao.app.zhijing.ui.paper

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.R
import com.poxiao.app.zhijing.domain.paper.ChapterCoverage
import com.poxiao.app.zhijing.domain.paper.CoverageReport
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.TagCoverage
import kotlin.math.roundToInt

private val CBlue = Color(0xFF3B7DF8)
private val CBlueDeep = Color(0xFF1F5FE0)
private val CBlueSoft = Color(0xFFEAF2FF)
private val CGreen = Color(0xFF4FAE74)
private val CGreenSoft = Color(0xFFE8F7EE)
private val COrange = Color(0xFFF08A4B)
private val COrangeSoft = Color(0xFFFFF0E2)
private val CRed = Color(0xFFE05A5A)
private val CRedSoft = Color(0xFFFDE8E8)
private val CInk = Color(0xFF17233A)
private val CSoft = Color(0xFF6B7890)
private val CBg = Color(0xFFF5F9FF)
private val CCard = Color.White
private val CLine = Color(0xFFE6EDF7)

private enum class CoverageTab(val label: String) {
    TAGS("考点覆盖"),
    CHAPTERS("章节分布"),
    WEAK("薄弱点"),
    DISTRIBUTION("题数/分值"),
}

@Composable
fun CampusPaperCoverageScreen(
    paperId: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    viewModel: PaperViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    var tab by remember { mutableStateOf(CoverageTab.TAGS) }
    LaunchedEffect(paperId) { viewModel.buildCoverage(paperId) }
    val report = state.coverage?.takeIf { state.coveragePaperId == paperId }
    val paper = state.coveragePaper?.takeIf { it.id == paperId }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CBg),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CHeader(onBack = onBack) }
        item { CPaperCard(paper = paper, report = report) }
        item {
            CTabs(selected = tab, onSelect = { tab = it })
        }
        if (report == null) {
            item {
                Text(
                    if (state.coverageBuilding) "正在分析考点覆盖…" else state.coverageError ?: "还没有覆盖数据。",
                    modifier = Modifier.padding(24.dp),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = CSoft),
                )
            }
        } else {
            when (tab) {
                CoverageTab.TAGS -> item { CTagCoverage(report = report) }
                CoverageTab.CHAPTERS -> item { CChapterCoverage(report = report) }
                CoverageTab.WEAK -> item { CWeakCoverage(report = report) }
                CoverageTab.DISTRIBUTION -> item { CDistribution(report = report) }
            }
            item {
                Text(
                    "共 ${report.totalQuestions} 题，满分 ${formatPaperScore(report.totalScore)} 分" +
                        if (report.totalQuestions > 0) {
                            "，平均每题约 ${formatPaperScore(report.totalScore / report.totalQuestions)} 分。"
                        } else "。",
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CBlueSoft)
                        .padding(12.dp),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = CBlueDeep),
                )
            }
        }
    }
}

@Composable
private fun CHeader(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.25f,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(CBg.copy(alpha = 0.45f), CBg))),
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = CInk)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "覆盖分析",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CInk,
                    ),
                )
                Text(
                    "多维度分析你的复习情况，找到提升方向",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = CSoft),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "南工破晓",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF16345F),
                    ),
                )
                Text(
                    "让每一次努力\n都看见方向",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, lineHeight = 12.sp, color = Color(0xFF4D6C96)),
                )
            }
        }
    }
}

@Composable
private fun CPaperCard(paper: Paper?, report: CoverageReport?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(CCard)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CBlueSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Insights, contentDescription = null, tint = CBlue, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                paper?.courseName ?: report?.courseName ?: "真题",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CInk,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    paper?.year?.let { "$it 年" },
                    paper?.examType?.let { paperExamTypeLabel(it) },
                ).joinToString(" · "),
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = CSoft),
            )
        }
    }
}

@Composable
private fun CTabs(selected: CoverageTab, onSelect: (CoverageTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CoverageTab.entries.forEach { tab ->
            val active = tab == selected
            Surface(
                onClick = { onSelect(tab) },
                shape = RoundedCornerShape(14.dp),
                color = if (active) CBlue else CCard,
            ) {
                Text(
                    tab.label,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) Color.White else CSoft,
                    ),
                )
            }
        }
    }
}

@Composable
private fun CTagCoverage(report: CoverageReport) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.MenuBook, contentDescription = null, tint = CBlue, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "考点覆盖情况",
                style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = CInk),
                modifier = Modifier.weight(1f),
            )
            Text(
                "总计 ${report.totalTags} 个考点",
                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = CSoft),
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(modifier = Modifier.size(96.dp)) {
                    val stroke = 10.dp.toPx()
                    drawArc(
                        color = CLine,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = CBlue,
                        startAngle = -90f,
                        sweepAngle = 360f * report.tagCoverage.toFloat().coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${(report.tagCoverage * 100).roundToInt()}%",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = CInk,
                        ),
                    )
                    Text(
                        "考点覆盖率",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = CSoft),
                    )
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CLegend("已掌握", report.masteredTags, CGreen)
                CLegend("已覆盖", (report.coveredTags - report.masteredTags).coerceAtLeast(0), CBlue)
                CLegend("未覆盖", (report.totalTags - report.coveredTags).coerceAtLeast(0), COrange)
                CLegend("暂未考察", 0, CSoft)
            }
        }
    }
}

@Composable
private fun CLegend(label: String, count: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            modifier = Modifier.width(54.dp),
            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = CSoft),
        )
        Text(
            "$count 个",
            style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CInk),
        )
    }
}

@Composable
private fun CChapterCoverage(report: CoverageReport) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CCard)
            .padding(16.dp),
    ) {
        Text(
            "章节分布",
            style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = CInk),
        )
        Spacer(Modifier.height(10.dp))
        val chapters = remember(report.chapters) {
            report.chapters.sortedBy { chapterSortKey(it.chapter) }
        }
        chapters.forEach { chapter ->
            CChapterRow(chapter)
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun CChapterRow(chapter: ChapterCoverage) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                chapter.chapter,
                modifier = Modifier.weight(1f),
                style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = CInk),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${chapter.coveredTagCount}/${chapter.tagCount}",
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = CSoft),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "${(chapter.coverage * 100).roundToInt()}%",
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CBlue),
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(CLine),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(chapter.coverage.toFloat().coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(CBlue),
            )
        }
    }
}

@Composable
private fun CWeakCoverage(report: CoverageReport) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Place, contentDescription = null, tint = COrange, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "薄弱点分析",
                style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = CInk),
                modifier = Modifier.weight(1f),
            )
            Text(
                "按掌握度排序",
                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = CSoft),
            )
        }
        Spacer(Modifier.height(10.dp))
        val weak = report.weakTags.take(5)
        if (weak.isEmpty()) {
            Text(
                "当前没有薄弱考点，继续保持。",
                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = CSoft),
            )
        } else {
            weak.forEachIndexed { index, tag ->
                CWeakRow(index + 1, tag)
                if (index != weak.lastIndex) Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun CWeakRow(rank: Int, tag: TagCoverage) {
    val mastery = tag.weightedMastery
    val noQuestions = tag.questionCount == 0
    val (label, color, bg) = when {
        noQuestions || !tag.covered -> Triple("未覆盖", CSoft, Color(0xFFF1F5FB))
        mastery < 0.4 -> Triple("较薄弱", CRed, CRedSoft)
        mastery < 0.7 -> Triple("需加强", COrange, COrangeSoft)
        else -> Triple("待巩固", CBlue, CBlueSoft)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF7FAFF))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(
                    when {
                        noQuestions -> Color(0xFFE6EDF7)
                        rank == 1 -> CRed
                        rank == 2 -> COrange
                        else -> COrangeSoft
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$rank",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        noQuestions -> CSoft
                        rank <= 2 -> Color.White
                        else -> COrange
                    },
                ),
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                tag.tagName,
                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CInk),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (noQuestions) {
                    "暂无题目 · 掌握度未统计"
                } else {
                    "${tag.questionCount} 题 · 掌握度 ${(mastery * 100).roundToInt()}%"
                },
                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = CSoft),
            )
        }
        Text(
            label,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(bg)
                .padding(horizontal = 7.dp, vertical = 3.dp),
            style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = color),
        )
    }
}

@Composable
private fun CDistribution(report: CoverageReport) {
    var byScore by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "题数 / 分值分布",
                style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = CInk),
                modifier = Modifier.weight(1f),
            )
            Surface(
                onClick = { byScore = !byScore },
                shape = RoundedCornerShape(10.dp),
                color = CBlueSoft,
            ) {
                Text(
                    if (byScore) "按分值" else "按题数",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = CBlue),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        val chapters = remember(report.chapters) {
            report.chapters.sortedBy { chapterSortKey(it.chapter) }
        }
        val maxValue = chapters.maxOfOrNull { if (byScore) it.score else it.questionCount.toDouble() } ?: 1.0
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            chapters.forEach { chapter ->
                val value = if (byScore) chapter.score else chapter.questionCount.toDouble()
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (byScore) formatPaperScore(value) else "${chapter.questionCount}",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = CSoft),
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height((90 * (value / maxValue)).coerceAtLeast(4.0).dp)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(CBlue),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        chapter.chapter.take(4),
                        style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = CSoft),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun chapterSortKey(chapter: String): Int {
    val match = Regex("第([一二三四五六七八九十百]+)章").find(chapter) ?: return Int.MAX_VALUE
    val digits = mapOf('一' to 1, '二' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9)
    var total = 0
    var pending = 0
    for (ch in match.groupValues[1]) {
        when (ch) {
            '十' -> {
                total += (if (pending == 0) 1 else pending) * 10
                pending = 0
            }
            '百' -> {
                total += (if (pending == 0) 1 else pending) * 100
                pending = 0
            }
            else -> pending = digits[ch] ?: 0
        }
    }
    return total + pending
}
