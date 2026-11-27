package com.poxiao.app.zhijing.ui.paper.wrong

import android.widget.Toast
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.poxiao.app.R
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
import com.poxiao.app.zhijing.domain.paper.MockPaperBuilder
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.WrongQuestionStatus
import com.poxiao.app.zhijing.ui.paper.tools.PaperFavoriteStore
import com.poxiao.app.zhijing.ui.paper.tools.QuestionMetaBar
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val WBlue = Color(0xFF3B7DF8)
private val WBlueDeep = Color(0xFF1F5FE0)
private val WBlueSoft = Color(0xFFEAF2FF)
private val WGreen = Color(0xFF4FAE74)
private val WGreenSoft = Color(0xFFE8F7EE)
private val WOrange = Color(0xFFF08A4B)
private val WOrangeSoft = Color(0xFFFFF0E2)
private val WRed = Color(0xFFE05A5A)
private val WRedSoft = Color(0xFFFDE8E8)
private val WPurple = Color(0xFF8B6FD6)
private val WPurpleSoft = Color(0xFFF0EBFF)
private val WInk = Color(0xFF17233A)
private val WSoft = Color(0xFF6B7890)
private val WBg = Color(0xFFF5F9FF)
private val WCard = Color.White

@Composable
internal fun CampusWrongReviewScreen(
    onBack: () -> Unit,
    onOpenPaper: (String) -> Unit = {},
    onOpenMock: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dao = remember { ZhijingDatabase.get(context.applicationContext).paperDao() }
    val repository = remember { WrongReviewRepository(context, dao) }
    val reasonStore = remember { WrongReasonStore(context) }
    val favoriteStore = remember { PaperFavoriteStore(context) }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<WrongReviewItem>>(emptyList()) }
    var summary by remember { mutableStateOf<WrongReviewSummary?>(null) }
    var stats by remember { mutableStateOf<WrongReviewStats?>(null) }
    var loading by remember { mutableStateOf(true) }
    var version by remember { mutableIntStateOf(0) }
    var showStats by remember { mutableStateOf(false) }
    var filterStatus by remember { mutableStateOf("全部") }
    var filterSource by remember { mutableStateOf<WrongSource?>(null) }
    var filterCourse by remember { mutableStateOf<String?>(null) }
    var practiceItems by remember { mutableStateOf<List<WrongReviewItem>?>(null) }
    var detailItem by remember { mutableStateOf<WrongReviewItem?>(null) }
    var buildingMock by remember { mutableStateOf(false) }

    LaunchedEffect(version) {
        loading = true
        val loaded = repository.items()
        items = loaded
        summary = repository.summary(loaded)
        stats = repository.stats(loaded)
        loading = false
    }

    val courses = items.map { it.wrong.courseName }.filter { it.isNotBlank() }.distinct().sorted()
    val filtered = items.filter { item ->
        (filterSource == null || item.source == filterSource) &&
            (filterStatus == "全部" ||
            (filterStatus == "待订正" && !item.isCorrected) ||
            (filterStatus == "已订正" && item.isCorrected)) &&
            (filterCourse == null || item.wrong.courseName == filterCourse)
    }
    val recommended = filtered.filter { !it.isCorrected }
        .sortedByDescending { repository.priority(it) }
        .take(5)

    if (showStats) {
        WrongStatsPage(
            stats = stats,
            onBack = { showStats = false },
            modifier = modifier,
        )
    } else {
        WrongReviewMain(
            summary = summary,
            items = filtered,
            recommended = recommended,
            courses = courses,
            filterStatus = filterStatus,
            filterSource = filterSource,
            filterCourse = filterCourse,
            loading = loading,
            buildingMock = buildingMock,
            onBack = onBack,
            onOpenStats = { showStats = true },
            onFilterStatus = { filterStatus = it },
            onFilterSource = { filterSource = it },
            onFilterCourse = { filterCourse = it },
            onOpenDetail = { detailItem = it },
            onPracticeOne = { practiceItems = listOf(it) },
            onStartAll = {
                val open = items.filter { !it.isCorrected }
                if (open.isEmpty()) {
                    Toast.makeText(context, "暂无待回炉错题", Toast.LENGTH_SHORT).show()
                } else {
                    practiceItems = open
                }
            },
            onBuildMock = {
                val open = items.filter { !it.isCorrected }
                if (open.isEmpty()) {
                    Toast.makeText(context, "暂无待回炉错题", Toast.LENGTH_SHORT).show()
                } else if (open.none { it.source == WrongSource.PAPER }) {
                    Toast.makeText(context, "笔记练习错题暂不支持组卷", Toast.LENGTH_SHORT).show()
                } else if (!buildingMock) {
                    buildingMock = true
                    scope.launch {
                        val mock = repository.buildWrongMock(open, minOf(20, open.size), 60)
                        buildingMock = false
                        if (mock != null) onOpenMock(mock.id) else Toast.makeText(context, "组卷失败，请稍后重试", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onBackToBank = onBack,
            modifier = modifier,
        )
    }

    practiceItems?.let { session ->
        WrongPracticeDialog(
            repository = repository,
            favoriteStore = favoriteStore,
            items = session,
            onClose = { practiceItems = null; version++ },
            onOpenPaper = onOpenPaper,
            modifier = Modifier,
        )
    }

    detailItem?.let { item ->
        WrongDetailDialog(
            repository = repository,
            reasonStore = reasonStore,
            favoriteStore = favoriteStore,
            items = items,
            initial = item,
            onClose = { detailItem = null; version++ },
            onOpenPaper = onOpenPaper,
            onPractice = { practiceItems = listOf(it); detailItem = null },
        )
    }
}

@Composable
private fun WrongTopBar(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(WBg).statusBarsPadding().padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = WInk) }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, color = WInk))
            Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = WSoft))
        }
        Text("南工破晓", style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WInk))
    }
}

@Composable
private fun WrongReviewMain(
    summary: WrongReviewSummary?,
    items: List<WrongReviewItem>,
    recommended: List<WrongReviewItem>,
    courses: List<String>,
    filterStatus: String,
    filterSource: WrongSource?,
    filterCourse: String?,
    loading: Boolean,
    buildingMock: Boolean,
    onBack: () -> Unit,
    onOpenStats: () -> Unit,
    onFilterStatus: (String) -> Unit,
    onFilterSource: (WrongSource?) -> Unit,
    onFilterCourse: (String?) -> Unit,
    onOpenDetail: (WrongReviewItem) -> Unit,
    onPracticeOne: (WrongReviewItem) -> Unit,
    onStartAll: () -> Unit,
    onBuildMock: () -> Unit,
    onBackToBank: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(WBg),
        contentPadding = PaddingValues(bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth().height(218.dp)) {
                Image(painterResource(R.drawable.home_campus_hero), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x22FFFFFF), Color(0xAAF5F9FF), WBg))))
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = WInk) }
                        Spacer(Modifier.weight(1f))
                        Text("南工破晓", style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WInk))
                    }
                    Text(
                        "错题回炉",
                        modifier = Modifier.padding(start = 8.dp),
                        style = androidx.compose.ui.text.TextStyle(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = WInk),
                    )
                    Text("把错过的题，变成会做的题。", modifier = Modifier.padding(start = 8.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = WSoft))
                }
                Image(
                    painter = painterResource(R.drawable.wrong_mascot),
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp).width(140.dp).height(150.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        item {
            summary?.let { WrongSummaryCard(it, onOpenStats) }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("全部", "待订正", "已订正").forEach { label ->
                    Surface(
                        onClick = { onFilterStatus(label) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (filterStatus == label) WBlue else WCard,
                    ) {
                        Text(label, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = if (filterStatus == label) Color.White else WInk))
                    }
                }
                courses.take(5).forEach { course ->
                    Surface(
                        onClick = { onFilterCourse(if (filterCourse == course) null else course) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (filterCourse == course) WBlue else WCard,
                    ) {
                        Text(course, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = if (filterCourse == course) Color.White else WSoft))
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(null to "全部来源", WrongSource.PAPER to "模拟卷/真题", WrongSource.NOTE to "笔记练习").forEach { (source, label) ->
                    Surface(
                        onClick = { onFilterSource(source) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (filterSource == source) WBlue else WCard,
                    ) {
                        Text(label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = if (filterSource == source) Color.White else WInk))
                    }
                }
            }
        }
        if (loading) {
            item { Text("正在加载错题…", modifier = Modifier.padding(18.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = WSoft)) }
        } else if (recommended.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(18.dp)).background(WCard).padding(26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(painterResource(R.drawable.wrong_mascot), contentDescription = null, modifier = Modifier.width(100.dp).height(100.dp), contentScale = ContentScale.Fit)
                    Text("暂时没有待回炉的错题", style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = WInk))
                    Text("太棒了！继续保持吧～", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = WSoft))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolPill("去模拟卷", WBlueDeep, onBackToBank)
                        ToolPill("去练习", WBlueDeep, onBackToBank)
                    }
                }
            }
        } else {
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("今日推荐回炉 (${recommended.size})", style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = WInk), modifier = Modifier.weight(1f))
                    Text("智能推荐，优先高频错题", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = WSoft))
                }
            }
            items(recommended, key = { it.wrong.questionId }) { item ->
                WrongRecommendCard(
                    item = item,
                    onPractice = { onPracticeOne(item) },
                    onDetail = { onOpenDetail(item) },
                )
            }
            if (items.size > recommended.size) {
                item {
                    Row(modifier = Modifier.fillMaxWidth().clickable { onOpenStats() }.padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
                        Text("查看更多错题 ›", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = WBlueDeep))
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onStartAll,
                    modifier = Modifier.weight(1.2f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WBlueDeep),
                ) { Text("开始回炉 (${summary?.pending ?: 0})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                Button(
                    onClick = onBuildMock,
                    enabled = !buildingMock,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = WBlueDeep),
                ) { Text(if (buildingMock) "组卷中…" else "组一套错题卷", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun WrongSummaryCard(summary: WrongReviewSummary, onOpenStats: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(18.dp)).background(WCard).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("今日待回炉数量", style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WInk))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${summary.pending}", style = androidx.compose.ui.text.TextStyle(fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, color = WBlueDeep))
                    Text(" 题", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = WSoft))
                }
            }
            Surface(onClick = onOpenStats, shape = RoundedCornerShape(12.dp), color = WBlueSoft) {
                Text("查看统计", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = WBlueDeep))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row {
            WrongMetric("${summary.pending}", "待订正", WRed, Modifier.weight(1f))
            WrongMetric("${summary.corrected}", "已订正", WGreen, Modifier.weight(1f))
            WrongMetric("${summary.accuracyPercent}%", "正确率", WBlue, Modifier.weight(1f))
        }
    }
}

@Composable
private fun WrongMetric(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = color))
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = WSoft))
    }
}

@Composable
private fun WrongRecommendCard(
    item: WrongReviewItem,
    onPractice: () -> Unit,
    onDetail: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(WCard).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(WRedSoft), contentAlignment = Alignment.Center) {
                Text("${item.wrong.wrongCount}", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = WRed))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                item.wrong.question.stem,
                modifier = Modifier.weight(1f),
                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WInk),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        QuestionMetaBar(meta = item.meta, showPaperTitle = false)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("错误 ${item.wrong.wrongCount} 次", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = WRed))
            Spacer(Modifier.width(8.dp))
            Text(item.dateLabel(), style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = WSoft))
            Spacer(Modifier.weight(1f))
            ToolPill("重练", WBlueDeep, onPractice)
            Spacer(Modifier.width(6.dp))
            ToolPill("看解析", WBlueDeep, onDetail)
        }
    }
}

@Composable
private fun ToolPill(text: String, color: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(9.dp), color = color.copy(alpha = 0.1f)) {
        Text(text, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = color))
    }
}

@Composable
private fun WrongStatsPage(
    stats: WrongReviewStats?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(WBg),
        contentPadding = PaddingValues(bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { WrongTopBar("错题统计", "数据看得见，薄弱清晰可见", onBack) }
        if (stats == null) {
            item { Text("正在汇总错题数据…", modifier = Modifier.padding(18.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = WSoft)) }
        } else {
            item { WrongSummaryCard(stats.summary, onBack) }
            item {
                WrongCard("正确率趋势") {
                    Row(modifier = Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        stats.trend.forEach { point ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                Text("${point.accuracy}%", style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = WSoft))
                                Box(modifier = Modifier.width(18.dp).height((20 + 60f * point.accuracy / 100f).dp).clip(RoundedCornerShape(5.dp)).background(Brush.verticalGradient(listOf(WBlue.copy(alpha = 0.5f), WBlue))))
                                Text(point.label, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = WSoft))
                            }
                        }
                    }
                }
            }
            item {
                WrongCard("按课程分布") {
                    stats.courseSlices.take(5).forEach { slice ->
                        Row(modifier = Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(slice.name, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = WInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${slice.count} 题", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = WSoft))
                            Spacer(Modifier.width(8.dp))
                            Text("${slice.percent}%", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = WBlueDeep))
                        }
                    }
                }
            }
            item {
                WrongCard("按考点分布") {
                    stats.pointSlices.forEach { (name, count) ->
                        Row(modifier = Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = WInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$count 题", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = WSoft))
                        }
                    }
                }
            }
            item {
                WrongCard("Top 3 薄弱考点") {
                    stats.weakTags.forEachIndexed { index, tag ->
                        Row(modifier = Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${index + 1}", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = listOf(WRed, WOrange, WPurple)[index]))
                            Spacer(Modifier.width(8.dp))
                            Text(tag.name, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = WInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${tag.accuracy}%", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = WRed))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WrongCard(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(WCard).padding(14.dp)) {
        Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WInk))
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun WrongPracticeDialog(
    repository: WrongReviewRepository,
    favoriteStore: PaperFavoriteStore,
    items: List<WrongReviewItem>,
    onClose: () -> Unit,
    onOpenPaper: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var index by remember { mutableIntStateOf(0) }
    var answer by remember { mutableStateOf("") }
    var checked by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var correct by remember { mutableStateOf<Boolean?>(null) }
    var favorite by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val item = items.getOrNull(index) ?: return
    val question = item.wrong.question
    val isChoice = when (question.type) {
        PaperQuestionType.TRUE_FALSE -> true
        PaperQuestionType.FILL, PaperQuestionType.SHORT, PaperQuestionType.CALC, PaperQuestionType.PROOF -> false
        else -> question.options.isNotEmpty()
    }
    val displayOptions = if (question.type == PaperQuestionType.TRUE_FALSE && question.options.isEmpty()) listOf("正确", "错误") else question.options
    val isMulti = question.type == PaperQuestionType.MULTI_CHOICE
    val selectedIndices = if (question.type == PaperQuestionType.TRUE_FALSE) {
        when {
            answer.contains("错") || answer.equals("F", true) || answer.equals("false", true) -> setOf(1)
            answer.contains("对") || answer.contains("正确") || answer.equals("T", true) || answer.equals("true", true) -> setOf(0)
            else -> emptySet()
        }
    } else {
        answer.uppercase().filter { it in 'A'..'Z' }.map { it - 'A' }.toSet()
    }
    val correctLetters = question.answer.uppercase().filter { it in 'A'..'Z' }
    val before = repository.masteryPercent(item)
    val after = when (correct) {
        true -> (before + 20).coerceAtMost(95)
        false -> before
        null -> before
    }
    LaunchedEffect(item.wrong.questionId) {
        answer = ""
        checked = false
        correct = null
        favorite = favoriteStore.isQuestionFavorite(item.wrong.questionId)
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize().background(WBg)) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = WInk) }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("回炉练习", style = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = WInk))
                        Text("把错过的题，变成会做的题。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = WSoft))
                    }
                    Text("${index + 1} / ${items.size}", style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = WBlueDeep))
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("回炉进度", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WInk))
                            Spacer(Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Color(0xFFE9F0FC))) {
                                Box(modifier = Modifier.fillMaxWidth((index + 1f) / items.size).height(6.dp).clip(CircleShape).background(WBlue))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("${index + 1} / ${items.size}", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = WSoft))
                        }
                    }
                    item {
                        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(WCard).padding(14.dp)) {
                            QuestionMetaBar(meta = item.meta, showPaperTitle = true)
                            Spacer(Modifier.height(10.dp))
                            Text(item.wrong.question.stem, style = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = WInk))
                            Spacer(Modifier.height(10.dp))
                            Text("你的作答", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WInk))
                            if (isChoice) {
                                displayOptions.forEachIndexed { optionIndex, option ->
                                    val letter = ('A' + optionIndex).toString()
                                    val active = optionIndex in selectedIndices
                                    val expectedFalse = question.answer.contains("错") || question.answer.equals("F", true) ||
                                        question.answer.equals("false", true) || question.answer.equals("×")
                                    val optionCorrect = if (question.type == PaperQuestionType.TRUE_FALSE) {
                                        (optionIndex == 1) == expectedFalse
                                    } else {
                                        letter in correctLetters
                                    }
                                    val bg = when {
                                        checked && optionCorrect -> WGreenSoft
                                        checked && active -> WRedSoft
                                        active -> WBlueSoft
                                        else -> Color(0xFFF7FAFF)
                                    }
                                    val accent = when {
                                        checked && optionCorrect -> WGreen
                                        checked && active -> WRed
                                        active -> WBlueDeep
                                        else -> WSoft
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp)).background(bg)
                                            .clickable(enabled = !checked) {
                                                val next = if (isMulti) {
                                                    if (active) selectedIndices - optionIndex else selectedIndices + optionIndex
                                                } else {
                                                    setOf(optionIndex)
                                                }
                                                answer = if (question.type == PaperQuestionType.TRUE_FALSE) {
                                                    displayOptions.getOrNull(next.firstOrNull() ?: 0).orEmpty()
                                                } else {
                                                    next.sorted().joinToString("") { ('A' + it).toString() }
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(if (active || (checked && optionCorrect)) accent else Color(0xFFEFF3FA)), contentAlignment = Alignment.Center) {
                                            Text(letter, style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (active || (checked && optionCorrect)) Color.White else WSoft))
                                        }
                                        Spacer(Modifier.width(9.dp))
                                        Text(option, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = WInk))
                                        if (checked && optionCorrect) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = WGreen, modifier = Modifier.size(15.dp))
                                        } else if (checked && active) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, tint = WRed, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = answer,
                                    onValueChange = { if (!checked) answer = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = { Text("请输入你的答案…", fontSize = 10.sp) },
                                    enabled = !checked,
                                    shape = RoundedCornerShape(10.dp),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    if (answer.isBlank()) {
                                        Toast.makeText(context, "请先输入答案并核对", Toast.LENGTH_SHORT).show()
                                    } else if (!submitting) {
                                        submitting = true
                                        val grade = MockPaperBuilder().gradeAnswer(item.wrong.question, answer)
                                        correct = grade.correct
                                        checked = true
                                        scope.launch {
                                            repository.markReattempted(item, answer, grade.correct)
                                            submitting = false
                                        }
                                    }
                                },
                                enabled = !checked && !submitting,
                                modifier = Modifier.fillMaxWidth().height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = WBlueDeep),
                            ) { Text(if (submitting) "核对中…" else if (checked) "已核对" else "核对答案", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    if (checked) {
                        item {
                            Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (correct == true) WGreenSoft else if (correct == false) WRedSoft else WOrangeSoft).padding(14.dp)) {
                                Text(
                                    when (correct) {
                                        true -> "回答正确！"
                                        false -> "这次没答对"
                                        null -> "已提交，待判分"
                                    },
                                    style = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = when (correct) { true -> WGreen; false -> WRed; null -> WOrange }),
                                )
                                Text(
                                    when (correct) {
                                        true -> "这道题已经掌握了～"
                                        false -> "看看解析，下一次会更好。"
                                        null -> "主观题已记录，等待人工/智能批改。"
                                    },
                                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = WSoft),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("正确答案", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = WInk))
                                Text(item.wrong.question.answer, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = WInk))
                                if (item.wrong.question.explanation.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text("解析", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = WInk))
                                    Text(item.wrong.question.explanation, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, lineHeight = 18.sp, color = WSoft))
                                }
                            }
                        }
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Insights, contentDescription = null, tint = WBlue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("掌握度变化", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = WInk))
                                Spacer(Modifier.weight(1f))
                                Text("$before% → $after%", style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (after > before) WGreen else WSoft))
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { if (index < items.lastIndex) index++ else onClose() },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = WInk),
                    ) { Text(if (index < items.lastIndex) "再练一道" else "返回错题本", fontSize = 11.sp) }
                    Button(
                        onClick = onClose,
                        modifier = Modifier.weight(1.2f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WBlueDeep),
                    ) { Text("完成回炉", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun WrongDetailDialog(
    repository: WrongReviewRepository,
    reasonStore: WrongReasonStore,
    favoriteStore: PaperFavoriteStore,
    items: List<WrongReviewItem>,
    initial: WrongReviewItem,
    onClose: () -> Unit,
    onOpenPaper: (String) -> Unit,
    onPractice: (WrongReviewItem) -> Unit,
) {
    var index by remember { mutableIntStateOf(items.indexOfFirst { it.wrong.questionId == initial.wrong.questionId }.coerceAtLeast(0)) }
    val item = items.getOrNull(index) ?: initial
    val tags = item.tags
    var reason by remember { mutableStateOf(reasonStore.reason(item.wrong.questionId)) }
    var favorite by remember { mutableStateOf(favoriteStore.isQuestionFavorite(item.wrong.questionId)) }
    var showReasonDialog by remember { mutableStateOf(false) }
    val before = repository.masteryPercent(item)
    val stars = (before / 20.0).roundToInt().coerceIn(1, 5)

    LaunchedEffect(item.wrong.questionId) {
        reason = reasonStore.reason(item.wrong.questionId)
        favorite = favoriteStore.isQuestionFavorite(item.wrong.questionId)
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize().background(WBg)) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = WInk) }
                    Text("错题详情", modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = androidx.compose.ui.text.TextStyle(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = WInk))
                    Text("${index + 1} / ${items.size}", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = WBlueDeep))
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(WCard).padding(14.dp)) {
                            QuestionMetaBar(meta = item.meta, showPaperTitle = true)
                            Spacer(Modifier.height(10.dp))
                            Text(item.wrong.question.stem, style = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = WInk))
                            if (item.wrong.question.options.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                item.wrong.question.options.forEachIndexed { optionIndex, option ->
                                    val letter = ('A' + optionIndex).toString()
                                    val isCorrect = letter in item.wrong.question.answer.uppercase() || option == item.wrong.question.answer
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(8.dp)).background(if (isCorrect) WGreenSoft else Color(0xFFF7FAFF)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(letter, style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (isCorrect) WGreen else WSoft))
                                        Spacer(Modifier.width(8.dp))
                                        Text(option, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = WInk))
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(WCard).padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Flag, contentDescription = null, tint = WBlue, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (item.source == WrongSource.NOTE) "来源" else "来源试卷", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = WInk), modifier = Modifier.weight(1f))
                                if (item.source == WrongSource.PAPER) {
                                    Text("查看原卷 ›", modifier = Modifier.clickable { onClose(); onOpenPaper(item.wrong.paperId) }, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = WBlueDeep))
                                } else {
                                    Text("笔记练习", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = WSoft))
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(item.meta.source?.fullLabel ?: "来源未标注", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = WSoft))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                            tags.forEach { tag ->
                                Surface(shape = RoundedCornerShape(7.dp), color = WBlueSoft) {
                                    Text(tag, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = WBlueDeep))
                                }
                            }
                        }
                    }
                    item {
                        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(WRedSoft).padding(12.dp)) {
                            Text("你的答案", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = WRed))
                            Text(item.wrong.lastUserAnswer.ifBlank { "未作答" }, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = WInk))
                        }
                    }
                    item {
                        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(WGreenSoft).padding(12.dp)) {
                            Text("正确答案", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = WGreen))
                            Text(item.wrong.question.answer, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = WInk))
                        }
                    }
                    if (item.wrong.question.explanation.isNotBlank()) {
                        item {
                            Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(WCard).padding(12.dp)) {
                                Text("解析", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = WInk))
                                Spacer(Modifier.height(4.dp))
                                Text(item.wrong.question.explanation, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, lineHeight = 18.sp, color = WSoft))
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            DetailBox("错误原因", modifier = Modifier.weight(1f)) {
                                Text(reason, modifier = Modifier.clickable { showReasonDialog = true }, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WRed))
                                Text("点击修改", style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = WSoft))
                            }
                            DetailBox("掌握度", modifier = Modifier.weight(1f)) {
                                Row {
                                    repeat(5) { star ->
                                        Icon(if (star < stars) Icons.Rounded.Star else Icons.Outlined.Star, contentDescription = null, tint = if (star < stars) WOrange else Color(0xFFD5DCE8), modifier = Modifier.size(13.dp))
                                    }
                                }
                                Text("$before%", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = WSoft))
                            }
                            DetailBox("历史错误", modifier = Modifier.weight(1f)) {
                                Text("${item.wrong.wrongCount} 次", style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = WInk))
                                Text(item.dateLabel(), style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = WSoft))
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            favorite = favoriteStore.toggleQuestion(item.wrong.questionId)
                        },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = if (favorite) WBlueDeep else WInk),
                    ) { Text(if (favorite) "已收藏" else "收藏题目", fontSize = 10.sp) }
                    Button(
                        onClick = { onPractice(item) },
                        modifier = Modifier.weight(1.2f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WBlueDeep),
                    ) { Text("加入回炉", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { if (index < items.lastIndex) index++ else onClose() },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = WInk),
                    ) { Text(if (index < items.lastIndex) "下一题" else "关闭", fontSize = 10.sp) }
                }
            }
        }
    }

    if (showReasonDialog) {
        AlertDialog(
            onDismissRequest = { showReasonDialog = false },
            title = { Text("错误原因") },
            text = {
                Column {
                    WrongReasonStore.OPTIONS.forEach { option ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                reason = option
                                reasonStore.save(item.wrong.questionId, option)
                                showReasonDialog = false
                            }.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(option, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = WInk))
                            Spacer(Modifier.weight(1f))
                            if (reason == option) Icon(Icons.Rounded.Check, contentDescription = null, tint = WBlue, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showReasonDialog = false }) { Text("关闭") } },
        )
    }
}

@Composable
private fun DetailBox(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier = modifier.clip(RoundedCornerShape(12.dp)).background(WCard).padding(10.dp)) {
        Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = WSoft))
        Spacer(Modifier.height(4.dp))
        content()
    }
}
