package com.poxiao.app.zhijing.ui.paper.tools

import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.zhijing.domain.paper.Paper

private val QBBlue = Color(0xFF3B7DF8)
private val QBBlueDeep = Color(0xFF1F5FE0)
private val QBBlueSoft = Color(0xFFEAF2FF)
private val QBGreen = Color(0xFF4FAE74)
private val QBGreenSoft = Color(0xFFE8F7EE)
private val QBOrange = Color(0xFFF08A4B)
private val QBOrangeSoft = Color(0xFFFFF0E2)
private val QBRed = Color(0xFFE05A5A)
private val QBRedSoft = Color(0xFFFDE8E8)
private val QBPurple = Color(0xFF8B6FD6)
private val QBPurpleSoft = Color(0xFFF0EBFF)
private val QBInk = Color(0xFF17233A)
private val QBSoft = Color(0xFF6B7890)
private val QBBg = Color(0xFFF5F9FF)
private val QBCard = Color.White
private val QBLine = Color(0xFFE6EDF7)

internal enum class QuestionBankTool(val title: String) {
    Favorites("我的收藏"),
    History("练习记录"),
    Report("做题报告"),
    Settings("题库设置"),
}

@Composable
internal fun QuestionBankToolsHost(
    initialTool: QuestionBankTool,
    onBack: () -> Unit,
    onOpenPaper: (String) -> Unit = {},
    onOpenMock: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dao = remember { com.poxiao.app.zhijing.data.local.ZhijingDatabase.get(context.applicationContext).paperDao() }
    val repository = remember { QuestionBankToolsRepository(dao) }
    val favorites = remember { PaperFavoriteStore(context) }
    val settingsStore = remember { QuestionBankSettingsStore(context) }
    var tool by remember(initialTool) { mutableStateOf(initialTool) }

    Box(modifier = modifier.fillMaxSize().background(QBBg).navigationBarsPadding()) {
    when (tool) {
        QuestionBankTool.Favorites -> FavoritesScreen(
            repository = repository,
            store = favorites,
            onBack = onBack,
            onOpenPaper = onOpenPaper,
            modifier = modifier,
        )
        QuestionBankTool.History -> PracticeHistoryScreen(
            repository = repository,
            onBack = onBack,
            onOpenReport = { tool = QuestionBankTool.Report },
            onOpenMock = onOpenMock,
            modifier = modifier,
        )
        QuestionBankTool.Report -> PracticeReportScreen(
            repository = repository,
            onBack = onBack,
            onOpenHistory = { tool = QuestionBankTool.History },
            modifier = modifier,
        )
        QuestionBankTool.Settings -> QuestionBankSettingsScreen(
            store = settingsStore,
            onBack = onBack,
            modifier = Modifier.fillMaxSize(),
        )
    }
    }
}

@Composable
private fun ToolTopBar(title: String, subtitle: String? = null, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(QBBg)
            .statusBarsPadding()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = QBInk)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, color = QBInk))
            subtitle?.let {
                Text(it, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBSoft))
            }
        }
        Text("南工破晓", style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = QBInk))
    }
}

@Composable
private fun ToolSegment(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            Surface(
                modifier = Modifier.weight(1f).clickable { onSelect(index) },
                shape = RoundedCornerShape(11.dp),
                color = if (index == selected) QBBlue else Color.Transparent,
            ) {
                Text(
                    label,
                    modifier = Modifier.padding(vertical = 8.dp),
                    textAlign = TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 10.sp,
                        fontWeight = if (index == selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (index == selected) Color.White else QBInk,
                    ),
                )
            }
        }
    }
}

@Composable
private fun ToolEmpty(title: String, subtitle: String, action: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(18.dp)).background(QBCard).padding(26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(46.dp).clip(CircleShape).background(QBBlueSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Description, contentDescription = null, tint = QBBlue, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = QBInk))
        Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBSoft), textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onAction,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = QBBlueDeep),
        ) { Text(action, fontSize = 10.sp) }
    }
}

@Composable
private fun FavoriteStar(active: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(32.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (active) QBRedSoft else Color(0xFFF2F5FA),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                if (active) Icons.Rounded.Star else Icons.Outlined.Star,
                contentDescription = if (active) "取消收藏" else "收藏",
                tint = if (active) QBRed else QBSoft,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun FavoritesScreen(
    repository: QuestionBankToolsRepository,
    store: PaperFavoriteStore,
    onBack: () -> Unit,
    onOpenPaper: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by remember { mutableIntStateOf(0) }
    var version by remember { mutableIntStateOf(0) }
    var papers by remember { mutableStateOf<List<FavoritePaper>>(emptyList()) }
    var questions by remember { mutableStateOf<List<FavoriteQuestion>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(version, tab) {
        loading = true
        val paperMap = store.paperFavorites()
        val questionMap = store.questionFavorites()
        papers = repository.favoritePapers(paperMap.keys).sortedByDescending { paperMap[it.paper.id] ?: 0L }
        questions = repository.favoriteQuestions(questionMap.keys).sortedByDescending { questionMap[it.question.id] ?: 0L }
        loading = false
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(QBBg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ToolTopBar("我的收藏", "试卷和题目分开收藏", onBack) }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("收藏总数", style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = QBSoft))
                    Text(
                        "${papers.size + questions.size} 个",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = QBInk),
                    )
                }
                Box(modifier = Modifier.size(52.dp).clip(CircleShape).background(QBBlueSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = QBBlue, modifier = Modifier.size(26.dp))
                }
            }
        }
        item {
            ToolSegment(listOf("试卷 ${papers.size}", "题目 ${questions.size}"), tab, { tab = it }, Modifier.padding(horizontal = 16.dp))
        }
        if (loading) {
            item { Text("正在加载收藏…", modifier = Modifier.padding(18.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = QBSoft)) }
        } else if (tab == 0) {
            if (papers.isEmpty()) {
                item { ToolEmpty("还没有收藏的试卷", "在真题详情页点亮星标，就会出现在这里。", "去题库看看", onBack) }
            } else {
                items(papers, key = { it.paper.id }) { item ->
                    FavoritePaperCard(
                        item = item,
                        onOpen = { onOpenPaper(item.paper.id) },
                        onToggle = {
                            store.togglePaper(item.paper.id)
                            version++
                        },
                    )
                }
            }
        } else {
            if (questions.isEmpty()) {
                item { ToolEmpty("还没有收藏的题目", "在题目详情页点“收藏题目”，就会出现在这里。", "去题库看看", onBack) }
            } else {
                items(questions, key = { it.question.id }) { item ->
                    FavoriteQuestionCard(
                        item = item,
                        onOpen = { onOpenPaper(item.question.paperId) },
                        onToggle = {
                            store.toggleQuestion(item.question.id)
                            version++
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoritePaperCard(
    item: FavoritePaper,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(QBCard).clickable(onClick = onOpen).padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(QBBlueSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Description, contentDescription = null, tint = QBBlue, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.paper.title, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QBInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                buildString {
                    append(item.paper.courseName)
                    item.paper.year?.let { append(" · $it 年") }
                },
                style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = QBSoft),
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("${item.questionCount} 题", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBInk))
                Text("${item.totalScore.toInt()} 分", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBInk))
                Text("查看详情 ›", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBBlueDeep))
            }
        }
        FavoriteStar(active = true, onClick = onToggle)
    }
}

@Composable
private fun FavoriteQuestionCard(
    item: FavoriteQuestion,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(QBCard).clickable(onClick = onOpen).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.question.stem,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QBInk),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    item.paper?.courseName ?: "来源未标注",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = QBSoft),
                )
            }
            Spacer(Modifier.width(8.dp))
            FavoriteStar(active = true, onClick = onToggle)
        }
        Spacer(Modifier.height(8.dp))
        QuestionMetaBar(meta = item.meta, showPaperTitle = false)
    }
}

@Composable
private fun PracticeHistoryScreen(
    repository: QuestionBankToolsRepository,
    onBack: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenMock: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var records by remember { mutableStateOf<List<PracticeRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var statusFilter by remember { mutableStateOf<PracticeStatus?>(null) }

    LaunchedEffect(Unit) {
        records = repository.practiceRecords()
        loading = false
    }
    val filtered = records.filter { statusFilter == null || it.status == statusFilter }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(QBBg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ToolTopBar("练习记录", "每一次练习都有迹可循", onBack) }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryMetric("${records.size}", "总练习", QBBlue, Modifier.weight(1f))
                HistoryMetric("${records.count { it.status == PracticeStatus.COMPLETED }}", "已完成", QBGreen, Modifier.weight(1f))
                HistoryMetric("${records.count { it.status == PracticeStatus.PENDING_MANUAL }}", "待判分", QBOrange, Modifier.weight(1f))
                HistoryMetric("${records.count { it.status == PracticeStatus.IN_PROGRESS }}", "进行中", QBPurple, Modifier.weight(1f))
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(null to "全部状态", PracticeStatus.COMPLETED to "已完成", PracticeStatus.PENDING_MANUAL to "待判分", PracticeStatus.IN_PROGRESS to "进行中").forEach { (status, label) ->
                    Surface(
                        onClick = { statusFilter = status },
                        shape = RoundedCornerShape(10.dp),
                        color = if (statusFilter == status) QBBlue else QBCard,
                    ) {
                        Text(
                            label,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = if (statusFilter == status) Color.White else QBInk),
                        )
                    }
                }
            }
        }
        if (loading) {
            item { Text("正在加载练习记录…", modifier = Modifier.padding(18.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = QBSoft)) }
        } else if (filtered.isEmpty()) {
            item { ToolEmpty("还没有练习记录", "去组一套模拟卷，开始你的第一次练习吧。", "去组一套模拟卷", onBack) }
        } else {
            items(filtered, key = { it.attemptId }) { record ->
                PracticeRecordCard(
                    record = record,
                    onOpenReport = onOpenReport,
                    onOpenMock = { onOpenMock(record.mockPaperId) },
                )
            }
        }
    }
}

@Composable
private fun HistoryMetric(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = color))
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = QBSoft))
    }
}

@Composable
private fun PracticeRecordCard(
    record: PracticeRecord,
    onOpenReport: () -> Unit,
    onOpenMock: () -> Unit,
) {
    val statusColor = when (record.status) {
        PracticeStatus.COMPLETED -> QBGreen
        PracticeStatus.PENDING_MANUAL -> QBOrange
        PracticeStatus.IN_PROGRESS -> QBBlue
    }
    val statusBg = when (record.status) {
        PracticeStatus.COMPLETED -> QBGreenSoft
        PracticeStatus.PENDING_MANUAL -> QBOrangeSoft
        PracticeStatus.IN_PROGRESS -> QBBlueSoft
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(QBCard).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(record.title, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QBInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(record.courseName, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = QBSoft))
                Text(record.dateLabel, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = QBSoft))
            }
            Text(
                record.status.label,
                modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(statusBg).padding(horizontal = 7.dp, vertical = 3.dp),
                style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = statusColor),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(record.scoreText, style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = QBInk))
            Spacer(Modifier.width(12.dp))
            Text("${record.durationMinutes} 分钟", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBSoft))
            Spacer(Modifier.weight(1f))
            if (record.status == PracticeStatus.IN_PROGRESS) {
                ToolSmallButton("继续作答", QBBlueDeep, onOpenMock)
                Spacer(Modifier.width(6.dp))
            } else {
                ToolSmallButton("查看报告", QBBlueDeep, onOpenReport)
                Spacer(Modifier.width(6.dp))
                ToolSmallButton("重做", QBBlueDeep, onOpenMock)
            }
        }
    }
}

@Composable
private fun ToolSmallButton(text: String, color: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(9.dp), color = color.copy(alpha = 0.1f)) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = color),
        )
    }
}

@Composable
private fun PracticeReportScreen(
    repository: QuestionBankToolsRepository,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var range by remember { mutableStateOf(PracticeRange.Week) }
    var report by remember { mutableStateOf<PracticeReport?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(range) {
        loading = true
        report = repository.practiceReport(range)
        loading = false
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(QBBg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ToolTopBar("做题报告", "数据看得见，薄弱清晰可见", onBack) }
        item {
            ToolSegment(listOf("本周", "本月", "全部"), range.ordinal, { range = PracticeRange.entries[it] }, Modifier.padding(horizontal = 16.dp))
        }
        if (loading) {
            item { Text("正在汇总做题数据…", modifier = Modifier.padding(18.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = QBSoft)) }
        } else {
            val data = report
            if (data == null || data.totalCount == 0) {
                item { ToolEmpty("暂无练习数据", "快去刷题吧，数据会在这里统计。", "去组一套模拟卷", onBack) }
            } else {
                item {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReportMetric("${data.totalCount}", "总练习", QBBlue, Modifier.weight(1f))
                        ReportMetric("${data.averageScore}", "平均分", QBGreen, Modifier.weight(1f))
                        ReportMetric("${data.correctRate}%", "正确率", QBOrange, Modifier.weight(1f))
                        ReportMetric("${data.totalMinutes / 60}h", "累计用时", QBRed, Modifier.weight(1f))
                    }
                }
                item {
                    ReportCard("最近 7 次得分趋势") {
                        ScoreTrend(data.recentScores)
                    }
                }
                item {
                    ReportCard("按课程分布") {
                        data.courseDistribution.take(4).forEach { slice ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                                Text(slice.name, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${slice.count} 次", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBSoft))
                                Spacer(Modifier.width(8.dp))
                                Text("${slice.percent}%", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = QBBlueDeep))
                            }
                        }
                    }
                }
                item {
                    ReportCard("Top 3 薄弱考点") {
                        if (data.weakTags.isEmpty()) {
                            Text("完成更多练习后，这里会出现薄弱考点。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBSoft))
                        } else {
                            data.weakTags.forEachIndexed { index, tag ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                                    Text("${index + 1}", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = listOf(QBRed, QBOrange, QBPurple)[index]))
                                    Spacer(Modifier.width(8.dp))
                                    Text(tag.name, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${tag.accuracy}%", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = QBRed))
                                }
                            }
                        }
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpenHistory,
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = QBBlueDeep),
                        ) { Text("查看练习记录", fontSize = 10.sp) }
                        Button(
                            onClick = { sharePracticeReport(context, data) },
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = QBInk),
                        ) { Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(14.dp)); Text("导出/分享", fontSize = 10.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportMetric(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = color))
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = QBSoft))
    }
}

@Composable
private fun ReportCard(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(QBCard).padding(14.dp)) {
        Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QBInk))
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun ScoreTrend(points: List<ScorePoint>) {
    if (points.isEmpty()) {
        Text("完成一次练习后出现趋势。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = QBSoft))
        return
    }
    val max = (points.maxOfOrNull { it.score } ?: 1.0).coerceAtLeast(1.0)
    Row(
        modifier = Modifier.fillMaxWidth().height(120.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        points.forEach { point ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text("${point.score.toInt()}", style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = QBSoft))
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier.width(20.dp).height((20 + 68f * point.score / max).dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.verticalGradient(listOf(QBBlue.copy(alpha = 0.5f), QBBlue))),
                )
                Spacer(Modifier.height(3.dp))
                Text(point.label, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = QBSoft))
            }
        }
    }
}

private fun sharePracticeReport(context: Context, report: PracticeReport) {
    val text = buildString {
        appendLine("南工破晓 · 做题报告")
        appendLine("总练习：${report.totalCount} 次")
        appendLine("平均分：${report.averageScore}")
        appendLine("正确率：${report.correctRate}%")
        appendLine("累计用时：${report.totalMinutes} 分钟")
        if (report.weakTags.isNotEmpty()) {
            appendLine("薄弱考点：${report.weakTags.joinToString("、") { it.name }}")
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "南工破晓 · 做题报告")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "分享做题报告")) }
}

@Composable
private fun QuestionBankSettingsScreen(
    store: QuestionBankSettingsStore,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(store.load()) }
    LazyColumn(
        modifier = modifier.fillMaxSize().background(QBBg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ToolTopBar("题库设置", "默认值会带入下一次组卷", onBack) }
        item {
            SettingChoiceCard(
                title = "默认组卷题量",
                subtitle = "生成模拟卷时默认包含的题目数量",
                options = listOf(10, 20, 30),
                selected = settings.defaultQuestionCount,
                label = { "$it 题" },
                onSelect = { settings = settings.copy(defaultQuestionCount = it) },
            )
        }
        item {
            SettingChoiceCard(
                title = "默认时长",
                subtitle = "生成模拟卷时的默认考试时长",
                options = listOf(60, 90, 120),
                selected = settings.defaultDurationMinutes,
                label = { "$it 分钟" },
                onSelect = { settings = settings.copy(defaultDurationMinutes = it) },
            )
        }
        item {
            SettingSwitchCard("题目乱序", "组卷时随机打乱题目顺序", settings.shuffleQuestions) {
                settings = settings.copy(shuffleQuestions = it)
            }
        }
        item {
            SettingSwitchCard("自动保存草稿", "作答过程中自动保存，防止意外丢失", settings.autoSaveDraft) {
                settings = settings.copy(autoSaveDraft = it)
            }
        }
        item {
            SettingSwitchCard("交卷后立即显示答案", "提交试卷后自动展开题目答案", settings.showAnswerAfterSubmit) {
                settings = settings.copy(showAnswerAfterSubmit = it)
            }
        }
        item {
            SettingSwitchCard("显示答案解析", "练习和模拟卷中显示解析入口", settings.showExplanation) {
                settings = settings.copy(showExplanation = it)
            }
        }
        item {
            SettingSwitchCard("主观题待判分提醒", "交卷后对主观题显示“待判分”提示", settings.manualGradingReminder) {
                settings = settings.copy(manualGradingReminder = it)
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        settings = store.reset()
                        Toast.makeText(context, "已恢复默认设置", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = QBInk),
                ) { Text("恢复默认", fontSize = 10.sp) }
                Button(
                    onClick = {
                        store.save(settings)
                        Toast.makeText(context, "题库设置已保存", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1.4f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = QBBlueDeep),
                ) { Text("保存设置", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun SettingChoiceCard(
    title: String,
    subtitle: String,
    options: List<Int>,
    selected: Int,
    label: (Int) -> String,
    onSelect: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(QBCard).padding(14.dp)) {
        Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QBInk))
        Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = QBSoft))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            options.forEach { option ->
                Surface(
                    onClick = { onSelect(option) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected == option) QBBlue else Color(0xFFF5F7FB),
                ) {
                    Text(
                        label(option),
                        modifier = Modifier.padding(vertical = 8.dp),
                        textAlign = TextAlign.Center,
                        style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (selected == option) Color.White else QBInk),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchCard(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(QBCard).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = QBInk))
            Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = QBSoft))
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = QBBlue),
        )
    }
}
