package com.poxiao.app.zhijing.ui.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.domain.paper.ExamType
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.poxiao.app.zhijing.domain.paper.ReviewStatus
import com.poxiao.app.zhijing.domain.paper.SourceType
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 真题库列表页。
 *
 * 结构：顶部返回 + 标题；空态直接给「导入示例卷」；有数据后按
 * 课程 / 年份 / 题数 / 考点覆盖展示，并提供原卷与覆盖分析入口。
 * 页面不负责导航，跳转由调用方注入的回调决定。
 */
@Composable
fun PaperLibraryScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenPaper: (String) -> Unit,
    onOpenCoverage: (String) -> Unit,
    onOpenMock: (String) -> Unit = {},
    viewModel: PaperViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    var showImportSheet by remember { mutableStateOf(false) }
    val palette = PoxiaoThemeState.palette
    val filePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importFile(uri)
    }
    val pickFile: () -> Unit = { filePicker.launch(arrayOf("*/*")) }

    LaunchedEffect(Unit) {
        viewModel.loadPapers()
    }

    val openImport: () -> Unit = {
        viewModel.clearImportFeedback()
        showImportSheet = true
    }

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
                title = "真题库",
                subtitle = "导入真题 · 查看原卷 · 分析考点覆盖",
                onBack = onBack,
                actionLabel = "导入",
                onAction = openImport,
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
                        PaperEmptyCard(
                            title = "真题库还是空的",
                            body = "导入本机 Markdown / TXT / PDF / DOCX / 图片试卷，或先用示例卷体验：30 题，带答案与考点标注。",
                            actionLabel = "从文件导入",
                            onAction = pickFile,
                            secondaryActionLabel = "导入示例卷",
                            onSecondaryAction = openImport,
                        )
                    }
                }
            } else {
                items(items = state.papers, key = { it.paper.id }) { entry ->
                    PaperRow(
                        entry = entry,
                        onOpenPaper = { onOpenPaper(entry.paper.id) },
                        onOpenCoverage = { onOpenCoverage(entry.paper.id) },
                    )
                }
                item {
                    PaperImportCard(
                        importing = state.importing,
                        onImport = openImport,
                        onPickFile = pickFile,
                    )
                }
            }
            if (state.mockPapers.isNotEmpty()) {
                item {
                    Text(
                        "模拟卷",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(items = state.mockPapers, key = { "mock_${it.id}" }) { mock ->
                    MockPaperRow(mock = mock, onOpenMock = { onOpenMock(mock.id) })
                }
            }
        }
        item {
            Text(
                text = "真题仅保存在本机；示例卷来自公开许可的演示数据。",
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    PaperImportSheet(
        visible = showImportSheet,
        running = state.importing,
        job = state.job,
        error = state.importError,
        onImport = viewModel::importSample,
        onDismiss = {
            if (!state.importing) showImportSheet = false
        },
    )
}

@Composable
private fun MockPaperRow(
    mock: MockPaper,
    onOpenMock: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    mock.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${mock.questionIds.size} 题 · ${formatPaperScore(mock.totalScore)} 分 · 建议 ${mock.durationMinutes} 分钟",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.softText,
                )
            }
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = onOpenMock,
                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
            ) {
                Text("继续作答")
            }
        }
    }
}

@Composable
private fun PaperRow(
    entry: PaperListEntry,
    onOpenPaper: () -> Unit,
    onOpenCoverage: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    val paper = entry.paper
    val statusTint = when (paper.parseStatus) {
        ParseStatus.PARSED -> palette.primary
        ParseStatus.PARTIAL, ParseStatus.FAILED, ParseStatus.UNSUPPORTED -> palette.warning
        ParseStatus.PENDING -> palette.softText
    }
    val meta = listOfNotNull(
        paper.courseName,
        paperYearLabel(paper.year),
        paperExamTypeLabel(paper.examType),
        "${entry.questionCount} 题",
    ).joinToString(" · ")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPaper),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = paper.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                PaperPill(
                    text = paperParseStatusLabel(paper.parseStatus),
                    tint = statusTint,
                )
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "考点覆盖",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.softText,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = entry.coverageLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                )
            }
            if (entry.totalTagCount > 0) {
                PaperProgressBar(
                    progress = entry.coverage.toFloat(),
                    label = "考点覆盖率 ${formatPaperPercent(entry.coverage)}",
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenCoverage,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("覆盖分析")
                }
                Button(
                    onClick = onOpenPaper,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("查看原卷")
                }
            }
        }
    }
}

@Composable
private fun PaperImportCard(
    importing: Boolean,
    onImport: () -> Unit,
    onPickFile: () -> Unit,
) {
    PaperSectionCard(
        title = "导入更多真题",
        subtitle = "支持本机 Markdown / TXT / PDF / DOCX / 图片；也可以先试示例卷，30 题带答案与考点标注。",
    ) {
        OutlinedButton(
            onClick = onImport,
            enabled = !importing,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (importing) "正在导入…" else "导入示例卷")
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = onPickFile,
            enabled = !importing,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.UploadFile,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("从文件导入")
        }
    }
}

// ---------------------------------------------------------------------------
// 页面共用组件（同包内可见）
// ---------------------------------------------------------------------------

@Composable
internal fun PaperPageHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = PoxiaoThemeState.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = palette.ink,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
internal fun PaperNoticeCard(
    text: String,
    isError: Boolean,
    onDismiss: (() -> Unit)? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isError) {
            palette.warning.copy(alpha = 0.12f)
        } else {
            palette.secondary.copy(alpha = 0.16f)
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.ink,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp),
            )
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(actionLabel)
                }
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭提示",
                        tint = palette.softText,
                    )
                }
            }
        }
    }
}

@Composable
internal fun PaperLoadingCard(text: String) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LinearProgressIndicator(
                modifier = Modifier.weight(1f),
                color = palette.primary,
                trackColor = palette.cardBorder.copy(alpha = 0.25f),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.softText,
            )
        }
    }
}

@Composable
internal fun PaperEmptyCard(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.softText,
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(actionLabel)
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                OutlinedButton(
                    onClick = onSecondaryAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}

@Composable
internal fun PaperSectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.softText,
                )
            }
            content()
        }
    }
}

@Composable
internal fun PaperStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    Column(
        modifier = modifier
            .background(
                color = palette.backgroundBottom.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = palette.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.softText,
            maxLines = 1,
        )
    }
}

@Composable
internal fun PaperPill(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = 0.14f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun PaperProgressBar(
    progress: Float,
    label: String,
    modifier: Modifier = Modifier,
) {
    val palette = PoxiaoThemeState.palette
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .semantics { contentDescription = label },
        color = palette.primary,
        trackColor = palette.cardBorder.copy(alpha = 0.3f),
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

// ---------------------------------------------------------------------------
// 文案与格式化
// ---------------------------------------------------------------------------

internal fun paperYearLabel(year: Int?): String =
    year?.let { "$it 年" } ?: "年份未标注"

internal fun paperExamTypeLabel(type: ExamType): String = when (type) {
    ExamType.QUIZ -> "小测"
    ExamType.MIDTERM -> "期中"
    ExamType.FINAL -> "期末"
    ExamType.OTHER -> "其他"
}

internal fun paperQuestionTypeLabel(type: PaperQuestionType): String = when (type) {
    PaperQuestionType.CHOICE -> "单选"
    PaperQuestionType.MULTI_CHOICE -> "多选"
    PaperQuestionType.FILL -> "填空"
    PaperQuestionType.CALC -> "计算"
    PaperQuestionType.PROOF -> "证明"
    PaperQuestionType.SHORT -> "简答"
    PaperQuestionType.TRUE_FALSE -> "判断"
}

internal fun paperSourceTypeLabel(type: SourceType): String = when (type) {
    SourceType.PUBLIC -> "公开"
    SourceType.AUTHORIZED -> "授权"
    SourceType.SELF_BUILT -> "自建"
}

internal fun paperParseStatusLabel(status: ParseStatus): String = when (status) {
    ParseStatus.PENDING -> "待解析"
    ParseStatus.PARSED -> "已解析"
    ParseStatus.PARTIAL -> "部分解析"
    ParseStatus.FAILED -> "解析失败"
    ParseStatus.UNSUPPORTED -> "暂不支持"
}

internal fun paperReviewStatusLabel(status: ReviewStatus): String = when (status) {
    ReviewStatus.AUTO_VERIFIED -> "自动校验"
    ReviewStatus.NEEDS_REVIEW -> "待复核"
    ReviewStatus.APPROVED -> "已通过"
    ReviewStatus.REJECTED -> "已拒绝"
}

internal fun formatPaperScore(value: Double): String {
    val rounded = (value * 10).roundToInt() / 10.0
    return if (rounded == rounded.toInt().toDouble()) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.CHINA, "%.1f", rounded)
    }
}

internal fun formatPaperPercent(value: Double): String =
    "${(value.coerceIn(0.0, 1.0) * 100).roundToInt()}%"
