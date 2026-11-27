package com.poxiao.app.zhijing.ui.report

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.poxiao.app.zhijing.data.ZhijingRuntime
import com.poxiao.app.zhijing.integration.ReportBridge
import com.poxiao.app.ui.theme.PoxiaoThemeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * 日课学习日报页（自包含）。
 *
 * - 只读现有 [ZhijingRuntime] 服务：今日计划 + 证据快照；
 * - 展示今日三件事、完成率、平均掌握度、真题覆盖、连续学习、考试倒计时；
 * - 底部"导出文本/导出 JSON"走系统分享面板，不依赖 docx/文件导出链。
 *
 * 页面没有改动任何首页或导航文件；编排层可直接打开：
 * `DailyReportScreen(onBack = { ... })`。
 */
@Composable
fun DailyReportScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val palette = PoxiaoThemeState.palette
    var reloadKey by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<DailyReportUiState>(DailyReportUiState.Loading) }

    LaunchedEffect(reloadKey) {
        state = DailyReportUiState.Loading
        state = withContext(Dispatchers.IO) {
            loadDailyReport(context)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.backgroundTop, palette.backgroundBottom),
                ),
            ),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 28.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "学习日报",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.ink,
                        )
                        Text(
                            text = LocalDate.now().toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.softText,
                        )
                    }
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.card.copy(alpha = 0.55f),
                            contentColor = palette.ink,
                        ),
                    ) {
                        Text("返回")
                    }
                }
            }

            when (val current = state) {
                is DailyReportUiState.Loading -> item {
                    ReportCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.width(22.dp).height(22.dp),
                                color = palette.primary,
                            )
                            Text("正在汇总今日学习…", color = palette.softText)
                        }
                    }
                }

                is DailyReportUiState.Empty -> item {
                    ReportCard {
                        Text("今天还没有可汇总的学习安排。", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                        Spacer(Modifier.height(6.dp))
                        Text(current.message, color = palette.softText)
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { reloadKey++ },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                        ) {
                            Text("重新检查")
                        }
                    }
                }

                is DailyReportUiState.Error -> item {
                    ReportCard {
                        Text("日报加载失败", style = MaterialTheme.typography.titleMedium, color = palette.warning)
                        Spacer(Modifier.height(6.dp))
                        Text(current.message, color = palette.softText)
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { reloadKey++ },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                        ) {
                            Text("重试")
                        }
                    }
                }

                is DailyReportUiState.Ready -> {
                    item { ThreeThingsCard(current.report) }
                    item { MetricsCard(current.report) }
                    item { ExportCard(context, current.report) }
                }
            }
        }
    }
}

@Composable
private fun ThreeThingsCard(report: ReportBridge.DailyReport) {
    val palette = PoxiaoThemeState.palette
    ReportCard {
        Text("今日三件事", style = MaterialTheme.typography.titleMedium, color = palette.ink)
        Spacer(Modifier.height(8.dp))
        if (report.threeThings.isEmpty()) {
            Text("今天没有学习安排，保持节奏即可。", color = palette.softText)
        } else {
            report.threeThings.forEachIndexed { index, line ->
                Text(
                    text = "${index + 1}. $line",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.ink,
                )
                if (index != report.threeThings.lastIndex) Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun MetricsCard(report: ReportBridge.DailyReport) {
    val palette = PoxiaoThemeState.palette
    ReportCard {
        Text("学习数据", style = MaterialTheme.typography.titleMedium, color = palette.ink)
        Spacer(Modifier.height(10.dp))
        ReportMetric("完成率", report.completionText)
        ReportMetric("平均掌握度", report.masteryText)
        ReportMetric("真题覆盖", report.coverageText)
        ReportMetric("连续学习", "${report.streakDays} 天")
        ReportMetric("考试倒计时", report.countdownText)
    }
}

@Composable
private fun ExportCard(
    context: Context,
    report: ReportBridge.DailyReport,
) {
    val palette = PoxiaoThemeState.palette
    ReportCard {
        Text("导出", style = MaterialTheme.typography.titleMedium, color = palette.ink)
        Spacer(Modifier.height(4.dp))
        Text("文本适合直接贴进日报，JSON 适合归档或二次分析。", color = palette.softText)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    shareReport(
                        context = context,
                        subject = "学习日报 ${report.date}",
                        payload = ReportBridge.dailyToText(report),
                        json = false,
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
            ) {
                Text("导出文本")
            }
            Button(
                onClick = {
                    shareReport(
                        context = context,
                        subject = "学习日报 ${report.date}",
                        payload = ReportBridge.dailyToJson(report),
                        json = true,
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.card.copy(alpha = 0.65f),
                    contentColor = palette.ink,
                ),
            ) {
                Text("导出 JSON")
            }
        }
    }
}

@Composable
private fun ReportMetric(label: String, value: String) {
    val palette = PoxiaoThemeState.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = palette.softText)
        Text(value, color = palette.ink, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ReportCard(content: @Composable ColumnScope.() -> Unit) {
    val palette = PoxiaoThemeState.palette
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = palette.card.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            content = content,
        )
    }
}

private fun shareReport(
    context: Context,
    subject: String,
    payload: String,
    json: Boolean,
) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = if (json) "application/json" else "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, payload)
    }
    context.startActivity(
        Intent.createChooser(intent, if (json) "导出日报 JSON" else "导出日报文本"),
    )
}

private suspend fun loadDailyReport(context: Context): DailyReportUiState = runCatching {
    val service = ZhijingRuntime.service(context.applicationContext)
    val targets = service.listExamTargets().getOrThrow()
    val target = targets.firstOrNull()
        ?: return@runCatching DailyReportUiState.Empty(
            "还没有考试目标。先在今日学习页建一个考试目标，再回来查看日报。",
        )
    val today = LocalDate.now()
    val plan = service.todayPlan(target.id, today).getOrNull()
    val evidence = service.evidence(target.id, today).getOrThrow()
    DailyReportUiState.Ready(
        report = ReportBridge.buildDailyReport(plan = plan, evidence = evidence, today = today),
    )
}.getOrElse { error ->
    DailyReportUiState.Error(error.message ?: "读取学习数据失败，请稍后重试。")
}

private sealed interface DailyReportUiState {
    data object Loading : DailyReportUiState
    data class Ready(val report: ReportBridge.DailyReport) : DailyReportUiState
    data class Empty(val message: String) : DailyReportUiState
    data class Error(val message: String) : DailyReportUiState
}
