package com.poxiao.app.zhijing.ui.paper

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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.domain.paper.CoverageReport
import com.poxiao.app.zhijing.domain.paper.Paper

/**
 * 覆盖分析页。
 *
 * 统计口径以 [com.poxiao.app.zhijing.domain.paper.CoverageAnalyzer] 为准：
 * - 考点覆盖按 distinct 考点计数；
 * - 章节按知识树汇总；
 * - 年份 / 题型按题量、分值与小分占比展示；
 * - 薄弱考点取未掌握集合的前 10 个。
 */
@Composable
fun PaperCoverageScreen(
    paperId: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    viewModel: PaperViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    val palette = PoxiaoThemeState.palette
    val report = state.coverage?.takeIf { state.coveragePaperId == paperId }
    val coveragePaper = state.coveragePaper?.takeIf { it.id == paperId }

    androidx.activity.compose.BackHandler(onBack = onBack)

    LaunchedEffect(paperId) {
        viewModel.buildCoverage(paperId)
    }

    val subtitle = coveragePaper?.let {
        listOf(
            it.courseName,
            paperYearLabel(it.year),
            paperExamTypeLabel(it.examType),
        ).joinToString(" · ")
    } ?: "按卷统计考点覆盖、章节与题型分布"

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
                title = "覆盖分析",
                subtitle = subtitle,
                onBack = onBack,
            )
        }

        when {
            state.coverageBuilding || (report == null && state.coverageError == null) ->
                item { PaperLoadingCard("正在统计考点覆盖") }
            state.coverageError != null -> item {
                PaperNoticeCard(
                    text = state.coverageError.orEmpty(),
                    isError = true,
                    actionLabel = "重试",
                    onAction = { viewModel.buildCoverage(paperId) },
                )
            }
            report == null -> item {
                PaperEmptyCard(
                    title = "还没有覆盖数据",
                    body = "先在真题库导入一套真题，系统会按考点、章节、年份和题型统计覆盖。",
                )
            }
            else -> {
                item { CoverageSummaryCard(report = report, paper = coveragePaper) }
                item { ChapterCoverageCard(report = report) }
                item { YearCoverageCard(report = report) }
                item { TypeCoverageCard(report = report) }
                item { WeakTagsCard(report = report) }
            }
        }

        item {
            Text(
                text = "覆盖按去重考点计数；多标签题会在每个考点下各计一次分值。",
                style = MaterialTheme.typography.labelSmall,
                color = palette.softText,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun CoverageSummaryCard(
    report: CoverageReport,
    paper: Paper?,
) {
    val palette = PoxiaoThemeState.palette
    val hasCardLinks = report.tags.any { it.hasCardLinks }
    PaperSectionCard(
        title = "覆盖概览",
        subtitle = paper?.let {
            "${it.courseName} · ${paperYearLabel(it.year)} · ${paperExamTypeLabel(it.examType)}"
        } ?: "按这套卷统计",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PaperStatTile(
                label = "已覆盖考点",
                value = "${report.coveredTags}/${report.totalTags}",
                modifier = Modifier.weight(1f),
            )
            PaperStatTile(
                label = "考点覆盖率",
                value = formatPaperPercent(report.tagCoverage),
                modifier = Modifier.weight(1f),
            )
            PaperStatTile(
                label = "总题数",
                value = "${report.totalQuestions}",
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PaperStatTile(
                label = "总题分",
                value = "${formatPaperScore(report.totalScore)} 分",
                modifier = Modifier.weight(1f),
            )
            PaperStatTile(
                label = "掌握考点",
                value = if (hasCardLinks) "${report.masteredTags}" else "—",
                modifier = Modifier.weight(1f),
            )
            PaperStatTile(
                label = "平均掌握",
                value = if (hasCardLinks) formatPaperPercent(report.weightedMastery) else "—",
                modifier = Modifier.weight(1f),
            )
        }
        PaperProgressBar(
            progress = report.tagCoverage.toFloat(),
            label = "考点覆盖率 ${formatPaperPercent(report.tagCoverage)}",
        )
        when {
            report.totalTags == 0 -> Text(
                text = "还没有考点数据。请先在真题库导入示例卷，导入时会同步写入本地考点大纲。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.warning,
            )
            !hasCardLinks -> Text(
                text = "尚未关联知识卡，掌握度暂不统计；当前先看覆盖与薄弱考点。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
            else -> Text(
                text = "掌握度来自考点关联知识卡的加权平均，阈值按 70% 计。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
        }
    }
}

@Composable
private fun ChapterCoverageCard(report: CoverageReport) {
    val palette = PoxiaoThemeState.palette
    PaperSectionCard(
        title = "章节覆盖",
        subtitle = "章节内已覆盖考点 / 章节考点总数。",
    ) {
        if (report.chapters.isEmpty()) {
            Text(
                text = "暂无章节数据。",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.softText,
            )
        } else {
            val orderedChapters = remember(report.chapters) {
                report.chapters.sortedBy { chapterSortKey(it.chapter) }
            }
            orderedChapters.forEachIndexed { index, chapter ->
                if (index > 0) {
                    HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.25f))
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = chapter.chapter,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = palette.ink,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${chapter.coveredTagCount}/${chapter.tagCount} 考点",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.softText,
                        )
                    }
                    PaperProgressBar(
                        progress = chapter.coverage.toFloat(),
                        label = "${chapter.chapter} 覆盖 ${formatPaperPercent(chapter.coverage)}",
                    )
                    Text(
                        text = "覆盖 ${formatPaperPercent(chapter.coverage)} · " +
                            "${chapter.questionCount} 题 · ${formatPaperScore(chapter.score)} 分",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText,
                    )
                }
            }
        }
    }
}

@Composable
private fun YearCoverageCard(report: CoverageReport) {
    val palette = PoxiaoThemeState.palette
    PaperSectionCard(
        title = "年份分布",
        subtitle = "按试卷年份聚合题量、考点与分值。",
    ) {
        if (report.years.isEmpty()) {
            Text(
                text = "暂无年份数据。",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.softText,
            )
        } else {
            report.years.forEachIndexed { index, year ->
                if (index > 0) {
                    HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.25f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = paperYearLabel(year.year),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = palette.ink,
                        )
                        Text(
                            text = "${year.questionCount} 题 · ${year.distinctTags} 个考点 · " +
                                "${formatPaperScore(year.score)} 分",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.softText,
                        )
                    }
                    Text(
                        text = "${year.paperCount} 套卷",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.softText,
                    )
                }
            }
        }
    }
}

@Composable
private fun TypeCoverageCard(report: CoverageReport) {
    val palette = PoxiaoThemeState.palette
    PaperSectionCard(
        title = "题型分布",
        subtitle = "题量占比与分值占比，用来判断这套卷的练习结构。",
    ) {
        if (report.types.isEmpty()) {
            Text(
                text = "暂无题型数据。",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.softText,
            )
        } else {
            report.types.forEachIndexed { index, type ->
                if (index > 0) {
                    HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.25f))
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = paperQuestionTypeLabel(type.type),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = palette.ink,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${type.questionCount} 题 · ${formatPaperPercent(type.share)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.softText,
                        )
                    }
                    PaperProgressBar(
                        progress = type.share.toFloat(),
                        label = "${paperQuestionTypeLabel(type.type)} 题量占比 ${formatPaperPercent(type.share)}",
                    )
                    Text(
                        text = "合计 ${formatPaperScore(type.score)} 分",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeakTagsCard(report: CoverageReport) {
    val palette = PoxiaoThemeState.palette
    val weakTags = report.weakTags.take(10)
    PaperSectionCard(
        title = "薄弱考点前 10",
        subtitle = "未覆盖或掌握度低于 70% 的考点，按掌握度从低到高排序。",
    ) {
        if (weakTags.isEmpty()) {
            Text(
                text = "没有薄弱考点，继续保持。",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primary,
            )
        } else {
            weakTags.forEachIndexed { index, tag ->
                if (index > 0) {
                    HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.25f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.backgroundBottom.copy(alpha = 0.7f),
                        modifier = Modifier.size(28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary,
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tag.tagName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = palette.ink,
                        )
                        Text(
                            text = tag.chapter,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.softText,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        val status = when {
                            !tag.covered -> "未覆盖"
                            !tag.hasCardLinks -> "未关联卡片"
                            else -> "掌握 ${formatPaperPercent(tag.weightedMastery)}"
                        }
                        val statusColor = when {
                            !tag.covered -> palette.warning
                            tag.hasCardLinks && tag.weightedMastery < 0.7 -> palette.warning
                            else -> palette.softText
                        }
                        Text(
                            text = status,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                        )
                        Text(
                            text = "${tag.questionCount} 题",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.softText,
                        )
                    }
                }
            }
        }
    }
}

/** 章节名按“第一章/第十二章”的数字排序；无法解析的排在最后。 */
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
