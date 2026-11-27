package com.poxiao.app.zhijing.ui.paper

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.R
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.poxiao.app.zhijing.ui.paper.tools.QuestionBankSettingsStore
import com.poxiao.app.zhijing.ui.paper.wrong.WrongReviewRepository
import com.poxiao.app.zhijing.ui.paper.wrong.WrongReviewSummary
import kotlin.math.roundToInt

private enum class PaperFilter { ALL, UNRESOLVED, PARSED }

private val PaperBlue = Color(0xFF3B7DF8)
private val PaperBlueDeep = Color(0xFF1F5FE0)
private val PaperBlueSoft = Color(0xFFEAF2FF)
private val PaperGreen = Color(0xFF4FAE74)
private val PaperGreenSoft = Color(0xFFE8F7EE)
private val PaperOrange = Color(0xFFF08A4B)
private val PaperOrangeSoft = Color(0xFFFFF0E2)
private val PaperRed = Color(0xFFE05A5A)
private val PaperPurple = Color(0xFF8B6FD6)
private val PaperPurpleSoft = Color(0xFFF0EBFF)
private val PaperInk = Color(0xFF17233A)
private val PaperSoft = Color(0xFF6B7890)
private val PaperBg = Color(0xFFF5F9FF)
private val PaperCard = Color.White
private val PaperLine = Color(0xFFE6EDF7)

/**
 * 真题库首页：与首页/日课/答题同一套蓝白校园系统。
 *
 * 数据全部来自 PaperViewModel：试卷、题数、总分、解析状态、考点覆盖、模拟卷。
 */
@Composable
fun CampusPaperLibraryScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenPaper: (String) -> Unit,
    onOpenCoverage: (String) -> Unit,
    onOpenMock: (String) -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenReport: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenWrongReview: () -> Unit = {},
    showBack: Boolean = true,
    viewModel: PaperViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val bankSettings = remember { QuestionBankSettingsStore(context).load() }
    val wrongRepository = remember { WrongReviewRepository(context, com.poxiao.app.zhijing.data.local.ZhijingDatabase.get(context).paperDao()) }
    var wrongSummary by remember { mutableStateOf<WrongReviewSummary?>(null) }
    var showImportSheet by remember { mutableStateOf(false) }
    var showMockSheet by remember { mutableStateOf(false) }
    var selectedCourse by remember { mutableStateOf<String?>(null) }
    var selectedYear by remember { mutableStateOf<Int?>(null) }
    var filterMode by remember { mutableStateOf(PaperFilter.ALL) }
    var courseMenu by remember { mutableStateOf(false) }
    var yearMenu by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importFile(uri)
    }
    val pickFile: () -> Unit = { filePicker.launch(arrayOf("*/*")) }
    val openImport: () -> Unit = {
        viewModel.clearImportFeedback()
        showImportSheet = true
    }

    LaunchedEffect(Unit) { viewModel.loadPapers() }
    LaunchedEffect(state.papers.size) {
        wrongSummary = runCatching { wrongRepository.summary() }.getOrNull()
    }

    LaunchedEffect(state.mockPaper?.id) {
        val built = state.mockPaper ?: return@LaunchedEffect
        viewModel.consumeBuiltMock()
        showMockSheet = false
        onOpenMock(built.id)
    }

    val courses = state.papers.map { it.paper.courseName }.distinct().sorted()
    val years = state.papers.mapNotNull { it.paper.year }.distinct().sortedDescending()
    val filtered = state.papers.filter { entry ->
        (selectedCourse == null || entry.paper.courseName == selectedCourse) &&
            (selectedYear == null || entry.paper.year == selectedYear) &&
            when (filterMode) {
                PaperFilter.ALL -> true
                PaperFilter.UNRESOLVED -> entry.paper.parseStatus != ParseStatus.PARSED
                PaperFilter.PARSED -> entry.paper.parseStatus == ParseStatus.PARSED
            }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PaperBg),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CampusPaperHeader(onBack = onBack, showBack = showBack) }
        item {
            CampusImportHero(
                importing = state.importing,
                onPickFile = pickFile,
                onSample = openImport,
                onMock = {
                    viewModel.clearMockFeedback()
                    showMockSheet = true
                },
            )
        }
        item {
            WrongReviewEntryCard(
                summary = wrongSummary,
                onClick = onOpenWrongReview,
            )
        }
        item {
            QuestionBankToolRow(
                onOpenFavorites = onOpenFavorites,
                onOpenHistory = onOpenHistory,
                onOpenReport = onOpenReport,
                onOpenSettings = onOpenSettings,
            )
        }
        if (state.papers.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        CampusFilterChip(
                            text = selectedCourse ?: "全部课程",
                            onClick = { courseMenu = true },
                        )
                        DropdownMenu(expanded = courseMenu, onDismissRequest = { courseMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("全部课程") },
                                onClick = { selectedCourse = null; courseMenu = false },
                            )
                            courses.forEach { course ->
                                DropdownMenuItem(
                                    text = { Text(course) },
                                    onClick = { selectedCourse = course; courseMenu = false },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box {
                        CampusFilterChip(
                            text = selectedYear?.let { "$it 年" } ?: "全部年份",
                            onClick = { yearMenu = true },
                        )
                        DropdownMenu(expanded = yearMenu, onDismissRequest = { yearMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("全部年份") },
                                onClick = { selectedYear = null; yearMenu = false },
                            )
                            years.forEach { year ->
                                DropdownMenuItem(
                                    text = { Text("$year 年") },
                                    onClick = { selectedYear = year; yearMenu = false },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier.clickable {
                            filterMode = when (filterMode) {
                                PaperFilter.ALL -> PaperFilter.UNRESOLVED
                                PaperFilter.UNRESOLVED -> PaperFilter.PARSED
                                PaperFilter.PARSED -> PaperFilter.ALL
                            }
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = "筛选",
                            tint = if (filterMode == PaperFilter.ALL) PaperSoft else PaperBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            when (filterMode) {
                                PaperFilter.ALL -> "筛选"
                                PaperFilter.UNRESOLVED -> "未解析"
                                PaperFilter.PARSED -> "已解析"
                            },
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 11.sp,
                                color = if (filterMode == PaperFilter.ALL) PaperSoft else PaperBlue,
                            ),
                        )
                    }
                }
            }
        }
        state.message?.let { message ->
            item {
                PaperNoticeCard(
                    text = message,
                    isError = false,
                    onDismiss = viewModel::clearMessage,
                )
            }
        }
        state.importError?.let { importError ->
            item {
                PaperNoticeCard(
                    text = importError,
                    isError = true,
                    actionLabel = "重试",
                    onAction = viewModel::importSample,
                    onDismiss = viewModel::clearImportFeedback,
                )
            }
        }
        if (state.loading && state.papers.isEmpty()) {
            item { PaperLoadingCard("正在加载真题库") }
        } else {
            state.error?.let { error ->
                item {
                    PaperNoticeCard(
                        text = error,
                        isError = true,
                        actionLabel = "重试",
                        onAction = viewModel::loadPapers,
                        onDismiss = viewModel::clearError,
                    )
                }
            }
            if (state.papers.isEmpty()) {
                if (state.error == null) {
                    item {
                        CampusPaperEmpty(
                            importing = state.importing,
                            onPickFile = pickFile,
                            onSample = openImport,
                        )
                    }
                }
            } else {
                items(items = filtered, key = { it.paper.id }) { entry ->
                    val index = state.papers.indexOf(entry)
                    CampusPaperCard(
                        entry = entry,
                        index = index,
                        onClick = { onOpenPaper(entry.paper.id) },
                        onCoverage = { onOpenCoverage(entry.paper.id) },
                    )
                }
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            "当前筛选没有试卷。换个课程或年份试试。",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                            style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = PaperSoft),
                        )
                    }
                }
            }
            if (state.mockPapers.isNotEmpty()) {
                item {
                    Text(
                        "模拟卷",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PaperInk,
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                items(items = state.mockPapers, key = { "mock_${it.id}" }) { mock ->
                    CampusMockRow(mock = mock, onOpenMock = { onOpenMock(mock.id) })
                }
            }
        }
        item {
            Text(
                text = "真题仅保存在本机；示例卷来自公开许可的演示数据。",
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PaperSoft),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }
    }

    CampusPaperImportSheet(
        visible = showImportSheet,
        viewModel = viewModel,
        onDismiss = {
            if (!state.importing) showImportSheet = false
        },
    )

    CampusMockBuilderSheet(
        visible = showMockSheet,
        papers = state.papers,
        building = state.mockBuilding,
        error = state.mockError,
        defaultQuestionCount = bankSettings.defaultQuestionCount,
        defaultDurationMinutes = bankSettings.defaultDurationMinutes,
        onDismiss = {
            if (!state.mockBuilding) {
                showMockSheet = false
                viewModel.clearMockFeedback()
            }
        },
        onBuild = { courseName, questionCount, durationMinutes ->
            viewModel.buildLibraryMock(
                courseName = courseName,
                questionCount = questionCount,
                durationMinutes = durationMinutes,
                shuffle = bankSettings.shuffleQuestions,
            )
        },
    )
}

@Composable
private fun WrongReviewEntryCard(
    summary: WrongReviewSummary?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFFFFF1F1))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(PaperRed),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Description, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("错题回炉", style = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = PaperInk))
            Text("针对错题，强化练习", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PaperSoft))
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("${summary?.pending ?: 0} 题", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PaperRed))
                Text("待回炉", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PaperSoft))
                Text("${summary?.accuracyPercent ?: 0}%", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PaperInk))
                Text("正确率", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PaperSoft))
                Text("${summary?.completionPercent ?: 0}%", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PaperGreen))
                Text("回炉完成率", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PaperSoft))
            }
        }
        Text("去回炉 ›", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PaperRed))
    }
}

@Composable
private fun QuestionBankToolRow(
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        QBToolItem("我的收藏", Icons.Rounded.Star, PaperBlue, onOpenFavorites, Modifier.weight(1f))
        QBToolItem("练习记录", Icons.Outlined.Description, PaperGreen, onOpenHistory, Modifier.weight(1f))
        QBToolItem("做题报告", Icons.Rounded.Insights, PaperOrange, onOpenReport, Modifier.weight(1f))
        QBToolItem("题库设置", Icons.Rounded.Settings, PaperSoft, onOpenSettings, Modifier.weight(1f))
    }
}

@Composable
private fun QBToolItem(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(PaperCard).clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = PaperInk), maxLines = 1)
    }
}

@Composable
private fun CampusPaperHeader(onBack: () -> Unit, showBack: Boolean = true) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.28f,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(PaperBg.copy(alpha = 0.45f), PaperBg),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showBack) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = PaperInk)
                    }
                }
                Column(modifier = Modifier.weight(1f).padding(start = if (showBack) 0.dp else 6.dp)) {
                    Text(
                        "题库",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PaperInk,
                        ),
                    )
                    Text(
                        "真题、错题、模拟卷，都在这里",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = PaperSoft),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "南工破晓",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF16345F),
                        ),
                    )
                    Text(
                        "让每一次努力\n都看见方向",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 9.sp,
                            lineHeight = 12.sp,
                            color = Color(0xFF4D6C96),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CampusImportHero(
    importing: Boolean,
    onPickFile: () -> Unit,
    onSample: () -> Unit,
    onMock: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1.2f)
                .height(124.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFEAF2FF), Color(0xFFDCE9FF)),
                    ),
                )
                .clickable(onClick = onPickFile)
                .padding(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PaperBlue),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.UploadFile,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (importing) "正在导入…" else "导入试卷",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PaperInk,
                ),
            )
            Text(
                "支持本地文件导入",
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PaperSoft),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .height(124.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CampusImportTile(
                title = "示例卷",
                subtitle = "体验真题解析效果",
                icon = Icons.Outlined.Description,
                tint = PaperBlue,
                background = PaperBlueSoft,
                onClick = onSample,
                modifier = Modifier.weight(1f),
            )
            CampusImportTile(
                title = "组一套模拟卷",
                subtitle = "基于考点智能组卷",
                icon = Icons.Rounded.AutoAwesome,
                tint = PaperGreen,
                background = PaperGreenSoft,
                onClick = onMock,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CampusImportTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    background: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PaperCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(7.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PaperInk,
                ),
                maxLines = 1,
            )
            Text(
                subtitle,
                style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = PaperSoft),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = Color(0xFF9AA9C2),
            modifier = Modifier.size(13.dp),
        )
    }
}

@Composable
private fun CampusFilterChip(
    text: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(PaperCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = PaperInk),
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            Icons.Rounded.Tune,
            contentDescription = null,
            tint = PaperSoft,
            modifier = Modifier.size(12.dp),
        )
    }
}

@Composable
private fun CampusPaperCard(
    entry: PaperListEntry,
    index: Int,
    onClick: () -> Unit,
    onCoverage: () -> Unit,
) {
    val paper = entry.paper
    val (icon, tint, bg) = when (index % 4) {
        0 -> Triple(Icons.Rounded.Calculate, PaperBlue, PaperBlueSoft)
        1 -> Triple(Icons.Rounded.Insights, PaperGreen, PaperGreenSoft)
        2 -> Triple(Icons.Rounded.MenuBook, PaperOrange, PaperOrangeSoft)
        else -> Triple(Icons.Rounded.School, PaperPurple, PaperPurpleSoft)
    }
    val (statusText, statusTint) = when (paper.parseStatus) {
        ParseStatus.PARSED -> "已解析" to PaperGreen
        ParseStatus.PARTIAL -> "部分解析" to PaperOrange
        ParseStatus.FAILED, ParseStatus.UNSUPPORTED -> "未解析" to PaperSoft
        ParseStatus.PENDING -> "待解析" to PaperSoft
    }
    val coverage = entry.coverage
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(PaperCard)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    paper.courseName,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PaperInk,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        paper.year?.let { "$it 年" },
                        paperExamTypeLabel(paper.examType),
                    ).joinToString(" · "),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PaperSoft),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "查看详情",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PaperBlue),
                )
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = PaperBlue,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            CampusPaperStat(
                value = "${entry.questionCount}",
                unit = "题",
                label = "题数",
                modifier = Modifier.weight(1f),
            )
            CampusPaperStat(
                value = formatPaperScore(entry.totalScore),
                unit = "分",
                label = "总分",
                modifier = Modifier.weight(1f),
            )
            Column(modifier = Modifier.weight(1.2f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (paper.parseStatus == ParseStatus.PARSED) Icons.Outlined.CheckCircle else Icons.Rounded.Insights,
                        contentDescription = null,
                        tint = statusTint,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        statusText,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusTint,
                        ),
                    )
                }
                Text(
                    "解析状态",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PaperSoft),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onCoverage),
                horizontalAlignment = Alignment.Start,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CampusCoverageRing(progress = coverage.toFloat())
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (entry.totalTagCount == 0) "—" else "${(coverage * 100).roundToInt()}%",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PaperInk,
                        ),
                    )
                }
                Text(
                    "考点覆盖",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PaperSoft),
                )
            }
        }
    }
}

@Composable
private fun CampusPaperStat(
    value: String,
    unit: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PaperInk,
                ),
            )
            Text(
                " $unit",
                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PaperSoft),
            )
        }
        Text(
            label,
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = PaperSoft),
        )
    }
}

@Composable
private fun CampusCoverageRing(progress: Float) {
    androidx.compose.foundation.Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = 2.5.dp.toPx()
        drawArc(
            color = PaperLine,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
            color = PaperBlue,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun CampusPaperEmpty(
    importing: Boolean,
    onPickFile: () -> Unit,
    onSample: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(PaperCard)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(PaperBlueSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.UploadFile,
                contentDescription = null,
                tint = PaperBlue,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "还没有导入任何试卷",
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PaperInk,
            ),
        )
        Text(
            "导入课程真题，开启高效备考之旅",
            style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = PaperSoft),
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onPickFile,
                enabled = !importing,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PaperBlue),
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("导入第一套试卷")
            }
            Button(
                onClick = onSample,
                enabled = !importing,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PaperBlueSoft,
                    contentColor = PaperBlueDeep,
                ),
            ) {
                Text("查看示例卷")
            }
        }
    }
}

@Composable
private fun CampusMockRow(
    mock: com.poxiao.app.zhijing.domain.paper.MockPaper,
    onOpenMock: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(PaperCard)
            .clickable(onClick = onOpenMock)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                mock.title,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PaperInk,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${mock.questionIds.size} 题 · ${formatPaperScore(mock.totalScore)} 分 · ${mock.durationMinutes} 分钟",
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = PaperSoft),
            )
        }
        Text(
            "继续作答",
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = PaperBlue,
            ),
        )
    }
}
