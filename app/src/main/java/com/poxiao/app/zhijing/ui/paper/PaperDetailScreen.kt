package com.poxiao.app.zhijing.ui.paper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.poxiao.app.zhijing.domain.paper.ReviewStatus

/**
 * 原卷题目页：只读展示题干、题型、答案与考点。
 *
 * 不做编辑、不做判分；「覆盖分析」与「组一套模拟卷」作为下一步动作。
 */
@Composable
fun PaperDetailScreen(
    paperId: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenCoverage: (String) -> Unit = {},
    onOpenMock: (String) -> Unit = {},
    viewModel: PaperViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    val palette = PoxiaoThemeState.palette
    val paper = state.selectedPaper?.takeIf { it.id == paperId }
    val totalScore = remember(state.questions) { state.questions.sumOf { it.score } }

    androidx.activity.compose.BackHandler(onBack = onBack)

    LaunchedEffect(paperId) {
        viewModel.selectPaper(paperId)
    }

    val subtitle = paper?.let {
        listOf(
            it.courseName,
            paperYearLabel(it.year),
            paperExamTypeLabel(it.examType),
        ).joinToString(" · ")
    } ?: "只读浏览题干、答案与考点"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PaperPageHeader(
                title = "原卷题目",
                subtitle = subtitle,
                onBack = onBack,
            )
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
        state.mockPaper?.let { mock ->
            item {
                PaperSectionCard(
                    title = "模拟卷已保存",
                    subtitle = "按原卷结构组卷，客观题自动判分；主观题标记待判分。",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PaperStatTile(
                            label = "题目",
                            value = "${mock.questionIds.size} 题",
                            modifier = Modifier.weight(1f),
                        )
                        PaperStatTile(
                            label = "总分",
                            value = "${formatPaperScore(mock.totalScore)} 分",
                            modifier = Modifier.weight(1f),
                        )
                        PaperStatTile(
                            label = "时长",
                            value = "${mock.durationMinutes} 分钟",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onOpenMock(mock.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("开始作答")
                    }
                }
            }
        }
        state.mockError?.let { error ->
            item {
                PaperNoticeCard(
                    text = error,
                    isError = true,
                    actionLabel = "重试",
                    onAction = viewModel::startMock,
                    onDismiss = viewModel::clearMockFeedback,
                )
            }
        }
        state.detailError?.let { error ->
            item {
                PaperNoticeCard(
                    text = error,
                    isError = true,
                    actionLabel = "重试",
                    onAction = { viewModel.selectPaper(paperId) },
                )
            }
        }

        when {
            state.detailLoading || (paper == null && state.detailError == null) ->
                item { PaperLoadingCard("正在加载原卷") }
            paper == null -> {
                if (state.detailError == null) {
                    item {
                        PaperEmptyCard(
                            title = "找不到这套卷",
                            body = "试卷可能已被删除，请返回真题库重新导入。",
                        )
                    }
                }
            }
            else -> {
                item {
                    PaperDetailHeader(
                        paper = paper,
                        questionCount = state.questions.size,
                        totalScore = totalScore,
                        mockBuilding = state.mockBuilding,
                        onOpenCoverage = { onOpenCoverage(paperId) },
                        onStartMock = viewModel::startMock,
                    )
                }
                if (state.detailError == null) {
                    if (state.questions.isEmpty()) {
                        item {
                            PaperEmptyCard(
                                title = "这套卷还没有题目",
                                body = "可能是解析失败或题目被质量闸门全部拦截，请回到真题库重新导入。",
                            )
                        }
                    } else {
                        items(items = state.questions, key = { it.id }) { question ->
                            QuestionCard(
                                question = question,
                                tagNames = state.questionTagNames[question.id].orEmpty(),
                            )
                        }
                    }
                }
            }
        }

        if (state.questions.isNotEmpty()) {
            item {
                Text(
                    text = "以上为原卷只读内容；如有疑问请以原始试卷为准。",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun PaperDetailHeader(
    paper: Paper,
    questionCount: Int,
    totalScore: Double,
    mockBuilding: Boolean,
    onOpenCoverage: () -> Unit,
    onStartMock: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = paper.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                PaperPill(
                    text = paperParseStatusLabel(paper.parseStatus),
                    tint = if (paper.parseStatus == ParseStatus.PARSED) palette.primary else palette.warning,
                )
            }
            Text(
                text = listOf(
                    paper.courseName,
                    paperYearLabel(paper.year),
                    paperExamTypeLabel(paper.examType),
                    paperSourceTypeLabel(paper.sourceType),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
            if (paper.license.isNotBlank()) {
                Text(
                    text = "许可：${paper.license}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PaperStatTile(
                    label = "题目",
                    value = "$questionCount 题",
                    modifier = Modifier.weight(1f),
                )
                PaperStatTile(
                    label = "合计分值",
                    value = "${formatPaperScore(totalScore)} 分",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenCoverage,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("覆盖分析")
                }
                Button(
                    onClick = onStartMock,
                    enabled = !mockBuilding && questionCount > 0,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    if (mockBuilding) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = palette.pillOn,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (mockBuilding) "组卷中" else "组一套模拟卷")
                }
            }
            paper.parseError?.takeIf { it.isNotBlank() }?.let { parseError ->
                Text(
                    text = if (parseError.contains("cross_page_merged")) {
                        "部分题目跨页排列，导入时已自动合并题干。"
                    } else {
                        "个别题目格式不规整，已标记，建议对照原卷核对。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.softText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QuestionCard(
    question: PaperQuestion,
    tagNames: List<String>,
) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "第 ${question.number} 题",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                )
                Spacer(Modifier.width(8.dp))
                PaperPill(
                    text = paperQuestionTypeLabel(question.type),
                    tint = palette.primary,
                )
                if (question.score > 0.0) {
                    Spacer(Modifier.width(6.dp))
                    PaperPill(
                        text = "${formatPaperScore(question.score)} 分",
                        tint = palette.secondary,
                    )
                }
                Spacer(Modifier.weight(1f))
                val reviewTint = when (question.reviewStatus) {
                    ReviewStatus.APPROVED, ReviewStatus.AUTO_VERIFIED -> palette.primary
                    ReviewStatus.NEEDS_REVIEW, ReviewStatus.REJECTED -> palette.warning
                }
                PaperPill(
                    text = paperReviewStatusLabel(question.reviewStatus),
                    tint = reviewTint,
                )
            }
            Text(
                text = question.stem,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.ink,
            )
            if (question.options.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    question.options.forEachIndexed { index, option ->
                        Row {
                            Text(
                                text = "${'A' + index}.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.ink,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.25f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "答案",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.softText,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = answerText(question),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                )
            }
            if (question.explanation.isNotBlank()) {
                Text(
                    text = "解析",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.softText,
                )
                Text(
                    text = question.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
                )
            }
            Text(
                text = "考点",
                style = MaterialTheme.typography.labelMedium,
                color = palette.softText,
            )
            Text(
                text = if (tagNames.isEmpty()) "未标注" else tagNames.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = if (tagNames.isEmpty()) palette.softText else palette.ink,
            )
            if (question.duplicateOf != null) {
                Text(
                    text = "此题与卷内其他题目重复，暂不参与模拟组卷。",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.warning,
                )
            }
        }
    }
}

private fun answerText(question: PaperQuestion): String {
    if (question.answer.isNotBlank()) return question.answer
    val accepted = question.acceptedAnswers.filter { it.isNotBlank() }
    return if (accepted.isEmpty()) "未提供答案" else accepted.joinToString("；")
}
