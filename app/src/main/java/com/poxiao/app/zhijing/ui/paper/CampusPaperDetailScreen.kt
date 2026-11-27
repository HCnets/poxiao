package com.poxiao.app.zhijing.ui.paper

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.poxiao.app.zhijing.ui.paper.tools.PaperFavoriteStore
import com.poxiao.app.zhijing.ui.paper.tools.QuestionMetaBar
import com.poxiao.app.zhijing.ui.paper.tools.toQuestionMeta
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType

private val DBlue = Color(0xFF3B7DF8)
private val DBlueDeep = Color(0xFF1F5FE0)
private val DBlueSoft = Color(0xFFEAF2FF)
private val DGreen = Color(0xFF4FAE74)
private val DGreenSoft = Color(0xFFE8F7EE)
private val DPurple = Color(0xFF8B6FD6)
private val DPurpleSoft = Color(0xFFF0EBFF)
private val DOrange = Color(0xFFF08A4B)
private val DOrangeSoft = Color(0xFFFFF0E2)
private val DInk = Color(0xFF17233A)
private val DSoft = Color(0xFF6B7890)
private val DBg = Color(0xFFF5F9FF)
private val DCard = Color.White
private val DLine = Color(0xFFE6EDF7)

/**
 * 真题详情：一题一页，答案与考点直接展示，底部上一题/下一题/题目列表。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusPaperDetailScreen(
    paperId: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenCoverage: (String) -> Unit = {},
    viewModel: PaperViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val favoriteStore = remember { PaperFavoriteStore(context) }
    var index by remember(paperId) { mutableIntStateOf(0) }
    var favorite by remember(paperId) { mutableStateOf(favoriteStore.isPaperFavorite(paperId)) }
    var showList by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(paperId) { viewModel.selectPaper(paperId) }

    val paper = state.selectedPaper
    val questions = state.questions
    val current = questions.getOrNull(index)
    var questionFavorite by remember(current?.id) {
        mutableStateOf(current?.id?.let(favoriteStore::isQuestionFavorite) == true)
    }
    LaunchedEffect(questions.size) {
        if (index > questions.lastIndex) index = questions.lastIndex.coerceAtLeast(0)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DBg),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 92.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                DHeader(
                    index = if (questions.isEmpty()) 0 else index + 1,
                    total = questions.size,
                    onBack = onBack,
                    onList = { showList = true },
                )
            }
            if (state.detailLoading && questions.isEmpty()) {
                item {
                    Text(
                        "正在加载原卷…",
                        modifier = Modifier.padding(24.dp),
                        style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = DSoft),
                    )
                }
            } else if (current == null) {
                item {
                    Text(
                        state.detailError ?: "这份试卷还没有可展示的题目。",
                        modifier = Modifier.padding(24.dp),
                        style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = DSoft),
                    )
                }
            } else {
                item {
                    DPaperInfoCard(
                        paper = paper,
                        favorite = favorite,
                        onFavorite = { favorite = favoriteStore.togglePaper(paperId) },
                        onCoverage = { paper?.let { onOpenCoverage(it.id) } },
                    )
                }
                item {
                    DQuestionCard(
                        question = current,
                        paper = paper,
                        favorite = questionFavorite,
                        onFavorite = {
                            current?.let { question ->
                                questionFavorite = favoriteStore.toggleQuestion(question.id)
                            }
                        },
                    )
                }
                item {
                    DAnswerCard(question = current)
                }
                if (current.explanation.isNotBlank()) {
                    item {
                        DAnalysisCard(question = current)
                    }
                }
                val tags = state.questionTagNames[current.id].orEmpty()
                if (tags.isNotEmpty()) {
                    item {
                        DTagCard(tags = tags)
                    }
                }
                item {
                    DSourceCard(paper = paper, question = current)
                }
            }
        }

        if (questions.isNotEmpty()) {
            DBottomBar(
                hasPrev = index > 0,
                hasNext = index < questions.lastIndex,
                onPrev = { if (index > 0) index-- },
                onNext = { if (index < questions.lastIndex) index++ },
                onList = { showList = true },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showList) {
        ModalBottomSheet(
            onDismissRequest = { showList = false },
            sheetState = sheetState,
            containerColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
            ) {
                Text(
                    "题目列表",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = DInk,
                    ),
                )
                Text(
                    "共 ${questions.size} 题 · 点击跳到对应题目",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = DSoft),
                )
                Spacer(Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(questions) { i, _ ->
                        val active = i == index
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) DBlue else Color(0xFFF5F9FF))
                                .clickable {
                                    index = i
                                    showList = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${i + 1}",
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else DInk,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DHeader(
    index: Int,
    total: Int,
    onBack: () -> Unit,
    onList: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color(0xFFEAF4FF), DBg)),
            )
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = DInk)
            }
            Text(
                "真题详情",
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = DInk,
                ),
            )
            Row(
                modifier = Modifier.clickable(onClick = onList),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Description, contentDescription = null, tint = DBlue, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    "$index / $total",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = DBlue),
                )
            }
        }
    }
}

@Composable
private fun DPaperInfoCard(
    paper: Paper?,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onCoverage: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(DCard)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(DBlueSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Calculate, contentDescription = null, tint = DBlue, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                paper?.courseName ?: "真题",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = DInk,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    paper?.year?.let { "$it 年" },
                    paper?.examType?.let { paperExamTypeLabel(it) },
                ).joinToString(" · "),
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = DSoft),
            )
        }
        Surface(
            onClick = onCoverage,
            shape = RoundedCornerShape(14.dp),
            color = DBlueSoft,
        ) {
            Text(
                "覆盖分析",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = DBlueDeep),
            )
        }
        Spacer(Modifier.width(6.dp))
        Surface(
            onClick = onFavorite,
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            border = BorderStroke(1.dp, if (favorite) DBlue else DLine),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (favorite) Icons.Rounded.Star else Icons.Outlined.Star,
                    contentDescription = null,
                    tint = if (favorite) DBlue else DSoft,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    if (favorite) "已收藏" else "收藏",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = if (favorite) DBlue else DSoft),
                )
            }
        }
    }
}

@Composable
private fun DQuestionCard(
    question: PaperQuestion,
    paper: Paper?,
    favorite: Boolean,
    onFavorite: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(DCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                paperQuestionTypeLabel(question.type),
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(DBlue)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                ),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "第 ${question.number} 题",
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = DSoft),
            )
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = onFavorite,
                shape = RoundedCornerShape(10.dp),
                color = if (favorite) DBlueSoft else Color(0xFFF5F7FB),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (favorite) Icons.Rounded.Star else Icons.Outlined.Star,
                        contentDescription = if (favorite) "取消收藏" else "收藏题目",
                        tint = if (favorite) DBlue else DSoft,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        if (favorite) "已收藏" else "收藏题目",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = if (favorite) DBlue else DSoft),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        QuestionMetaBar(meta = question.toQuestionMeta(paper), showPaperTitle = true)
        Spacer(Modifier.height(12.dp))
        Text(
            question.stem,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 18.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                color = DInk,
            ),
        )
        if (question.options.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            question.options.forEachIndexed { i, option ->
                val letter = ('A' + i).toString()
                val correct = letter in question.answer.uppercase() || option == question.answer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (correct) DGreenSoft else Color(0xFFF7FAFF))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (correct) DGreen else Color(0xFFEFF3FA)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            letter,
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (correct) Color.White else DSoft,
                            ),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        option,
                        modifier = Modifier.weight(1f),
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 15.sp,
                            color = DInk,
                        ),
                    )
                    if (correct) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "正确答案",
                            tint = DGreen,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DAnswerCard(question: PaperQuestion) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(DCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = DGreen, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "正确答案",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = DInk,
                ),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            question.answer.ifBlank { "未提供答案" },
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = DGreen,
            ),
        )
    }
}

@Composable
private fun DAnalysisCard(question: PaperQuestion) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(DCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.EditNote, contentDescription = null, tint = DBlue, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "解析",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = DInk,
                ),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            question.explanation,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 13.sp,
                lineHeight = 21.sp,
                color = DInk,
            ),
        )
    }
}

@Composable
private fun DTagCard(tags: List<String>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(DCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Place, contentDescription = null, tint = DPurple, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "考点",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = DInk,
                ),
            )
        }
        Spacer(Modifier.height(8.dp))
        tags.forEach { tag ->
            Text(
                tag,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(DPurpleSoft)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = DPurple),
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DSourceCard(paper: Paper?, question: PaperQuestion) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(DCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.MenuBook, contentDescription = null, tint = DOrange, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "出处",
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = DInk,
                ),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            buildString {
                append(paper?.title ?: "真题")
                paper?.year?.let { append(" · $it 年") }
                append(" · 第 ${question.number} 题")
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(DOrangeSoft)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = DOrange),
        )
    }
}

@Composable
private fun DBottomBar(
    hasPrev: Boolean,
    hasNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onPrev,
                enabled = hasPrev,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                border = BorderStroke(1.dp, if (hasPrev) DBlue.copy(alpha = 0.45f) else DLine),
            ) {
                Text(
                    "上一题",
                    modifier = Modifier.padding(vertical = 12.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 13.sp,
                        color = if (hasPrev) DBlue else DSoft,
                    ),
                )
            }
            Surface(
                onClick = onNext,
                enabled = hasNext,
                modifier = Modifier.weight(1.2f),
                shape = RoundedCornerShape(24.dp),
                color = DBlue,
            ) {
                Text(
                    "下一题",
                    modifier = Modifier.padding(vertical = 12.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    ),
                )
            }
            Surface(
                onClick = onList,
                modifier = Modifier.weight(1.1f),
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                border = BorderStroke(1.dp, DBlue.copy(alpha = 0.35f)),
            ) {
                Text(
                    "题目列表",
                    modifier = Modifier.padding(vertical = 12.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = DBlue),
                )
            }
        }
    }
}
