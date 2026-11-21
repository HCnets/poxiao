package com.poxiao.app.reports

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.poxiao.app.ui.ActionPill
import com.poxiao.app.ui.EditionCapabilities
import com.poxiao.app.ui.LiquidGlassCard
import com.poxiao.app.ui.LocalEditionCapabilities
import com.poxiao.app.ui.theme.PoxiaoThemePreset
import com.poxiao.app.ui.theme.PoxiaoThemeState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.max

private enum class ExportBundle(
    val title: String,
    val subtitle: String,
    val accent: Color,
) {
    Schedule("课表摘要", "导出当前课程安排与日程重点。", com.poxiao.app.ui.theme.ForestGreen),
    Review("复习计划摘要", "导出今日复习、错题来源与冲刺重点。", com.poxiao.app.ui.theme.TeaGreen),
    Grade("成绩趋势摘要", "导出成绩表现、状态与学期概览。", com.poxiao.app.ui.theme.MossGreen),
    Learning("学习数据摘要", "导出课表、待办、专注、成绩与笔记总览。", com.poxiao.app.ui.theme.ForestGreen),
    Todo("待办周报", "导出待办推进、目标任务和重点事项。", com.poxiao.app.ui.theme.Ginkgo),
    Focus("专注周报", "导出专注时长、任务投入与近期走势。", com.poxiao.app.ui.theme.TeaGreen),
}

private enum class ExportTemplate(val title: String) {
    Brief("简报版"),
    Poster("海报版"),
    Minimal("极简版"),
}

private enum class ExportRange(val title: String) {
    Today("仅今天"),
    ThisWeek("本周"),
    Recent7Days("最近 7 天"),
    All("全部摘要"),
}

private data class ExportItem(
    val bundle: ExportBundle,
    val previewCount: String,
    val preview: String,
    val fullText: String,
    val targets: List<String> = listOf("全部"),
)

private data class ExportThemeSpec(
    val badge: String,
    val start: Int,
    val mid: Int,
    val end: Int,
    val panel: Int,
    val stroke: Int,
    val title: Int,
    val body: Int,
    val footer: Int,
)

private data class ExportHistoryRecord(
    val bundleName: String,
    val action: String,
    val templateName: String,
    val rangeName: String,
    val target: String,
    val createdAt: Long,
    val content: String = "",
) { fun hasContent(): Boolean = content.isNotBlank() }

private data class ExportSaveRequest(
    val bundle: ExportBundle,
    val fileName: String,
    val content: String,
)

@Composable
fun ExportCenterScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    capabilities: EditionCapabilities = LocalEditionCapabilities.current,
) {
    val context = LocalContext.current
    val palette = PoxiaoThemeState.palette
    val clipboard = remember { context.getSystemService(ClipboardManager::class.java) }
    val theme = remember { loadThemeSpec(context) }
    val exportPrefs = remember {
        context.getSharedPreferences("export_center_prefs", Context.MODE_PRIVATE)
    }

    val initialTemplate = remember(exportPrefs) {
        runCatching {
            ExportTemplate.valueOf(
                exportPrefs.getString("template", ExportTemplate.Brief.name).orEmpty()
            )
        }.getOrDefault(ExportTemplate.Brief)
    }
    val initialRange = remember(exportPrefs) {
        runCatching {
            ExportRange.valueOf(
                exportPrefs.getString("range", ExportRange.ThisWeek.name).orEmpty()
            )
        }.getOrDefault(ExportRange.ThisWeek)
    }

    var selectedTemplate by remember { mutableStateOf(initialTemplate) }
    var selectedRange by remember { mutableStateOf(initialRange) }
    var pendingSave by remember { mutableStateOf<ExportSaveRequest?>(null) }
    val targetSelections = remember {
        mutableStateMapOf<String, String>().apply {
            ExportBundle.entries.forEach { bundle ->
                val stored = exportPrefs.getString("target_${bundle.name}", null)
                if (!stored.isNullOrBlank()) {
                    put(bundle.name, stored)
                }
            }
        }
    }
    val history = remember { mutableStateOf(loadExportHistory(exportPrefs)) }
    val items = remember(selectedRange, targetSelections, capabilities) { buildItems(context, selectedRange, targetSelections, capabilities) }
    var statusText by remember { mutableStateOf("可复制文本、系统分享，或生成图片卡。") }

    fun recordHistory(bundle: ExportBundle, action: String) {
        val record = ExportHistoryRecord(
            bundleName = bundle.title,
            action = action,
            templateName = selectedTemplate.title,
            rangeName = selectedRange.title,
            target = targetSelections[bundle.name] ?: "全部",
            createdAt = System.currentTimeMillis(),
        )
        val updated = listOf(record) + history.value
        history.value = updated.take(8)
        persistExportHistory(exportPrefs, history.value)
    }

    val createTextDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val request = pendingSave
        pendingSave = null
        if (request == null) return@rememberLauncherForActivityResult
        if (uri == null) {
            statusText = "已取消保存“${request.bundle.title}”导出文件。"
            return@rememberLauncherForActivityResult
        }
        if (writeExportText(context, uri, request.content)) {
            recordHistory(request.bundle, "保存文件")
            statusText = "已保存“${request.bundle.title}”文本文件。"
        } else {
            statusText = "保存“${request.bundle.title}”文件失败，请稍后重试。"
        }
    }

    fun restoreHistory(record: ExportHistoryRecord) {
        selectedTemplate = ExportTemplate.entries.firstOrNull { it.title == record.templateName } ?: selectedTemplate
        selectedRange = ExportRange.entries.firstOrNull { it.title == record.rangeName } ?: selectedRange
        val bundle = ExportBundle.entries.firstOrNull { it.title == record.bundleName }
        if (bundle != null && record.target.isNotBlank()) {
            targetSelections[bundle.name] = record.target
            exportPrefs.edit().putString("target_${bundle.name}", record.target).apply()
        }
        exportPrefs.edit()
            .putString("template", selectedTemplate.name)
            .putString("range", selectedRange.name)
            .apply()
        statusText = "已恢复“${record.bundleName}”上次导出预设。"
    }

    fun copyText(label: String, value: String) {
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        ExportBundle.entries.firstOrNull { it.title == label }?.let { recordHistory(it, "复制文本") }
        statusText = "已复制“$label”文本摘要。"
    }

    fun shareText(title: String, value: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, value)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "分享$title"))
        }.onSuccess {
            ExportBundle.entries.firstOrNull { it.title == title }?.let { recordHistory(it, "系统分享") }
            statusText = "已打开“$title”的系统分享面板。"
        }.onFailure {
            statusText = "系统分享暂时不可用，请稍后重试。"
        }
    }

    fun shareCard(item: ExportItem) {
        val uri = createImageCard(context, item, theme, selectedTemplate)
        if (uri == null) {
            statusText = "图片卡生成失败，请稍后重试。"
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "分享${item.bundle.title}"))
        }.onSuccess {
            recordHistory(item.bundle, "分享卡片")
            statusText = "已生成“${item.bundle.title} ${selectedTemplate.title}”图片卡。"
        }.onFailure {
            statusText = "系统分享暂时不可用，但图片卡已生成到缓存目录。"
        }
    }

    fun saveText(item: ExportItem) {
        val target = targetSelections[item.bundle.name] ?: item.targets.firstOrNull().orEmpty().ifBlank { "全部" }
        val fileName = buildExportFileName(item.bundle.title, selectedRange.title, target)
        pendingSave = ExportSaveRequest(
            bundle = item.bundle,
            fileName = fileName,
            content = buildExportFileContent(item, selectedTemplate, selectedRange, target),
        )
        createTextDocument.launch(fileName)
    }

    val bgBrush = remember(palette.backgroundTop, palette.backgroundBottom) {
        Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 26.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("导出中心", style = MaterialTheme.typography.headlineMedium, color = palette.ink)
                    Text("一键生成极简数据卡片", style = MaterialTheme.typography.bodyMedium, color = palette.ink.copy(alpha = 0.6f))
                }
                com.poxiao.app.ui.LiquidGlassSurface(
                    cornerRadius = 16.dp,
                    tint = palette.card.copy(alpha = 0.5f),
                    borderColor = palette.cardBorder,
                    modifier = Modifier.clickable { onBack() },
                ) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.ArrowBack, contentDescription = "返回", tint = palette.ink, modifier = Modifier.padding(12.dp).size(20.dp))
                }
            }
        }
        
        if (statusText.isNotBlank()) {
            item {
                Text(statusText, style = MaterialTheme.typography.bodySmall, color = palette.primary)
            }
        }

        // Global Configuration Bento
        item {
            com.poxiao.app.ui.LiquidGlassSurface(
                cornerRadius = 24.dp,
                tint = palette.card.copy(alpha = 0.4f),
                borderColor = palette.cardBorder.copy(alpha = 0.2f),
                glowColor = palette.cardGlow.copy(alpha = 0.1f),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("全局导出设置", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                    
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("导出范围", style = MaterialTheme.typography.labelMedium, color = palette.ink.copy(alpha = 0.6f))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportRange.entries.forEach { range ->
                                ExportFilterPill(
                                    title = range.title,
                                    selected = range == selectedRange,
                                    activeColor = palette.primary,
                                ) {
                                    selectedRange = range
                                    exportPrefs.edit().putString("range", range.name).apply()
                                    statusText = "已切换导出范围为：${range.title}"
                                }
                            }
                        }
                    }
                    
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("卡片版式", style = MaterialTheme.typography.labelMedium, color = palette.ink.copy(alpha = 0.6f))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportTemplate.entries.forEach { template ->
                                ExportFilterPill(
                                    title = template.title,
                                    selected = template == selectedTemplate,
                                    activeColor = palette.primary,
                                ) {
                                    selectedTemplate = template
                                    exportPrefs.edit().putString("template", template.name).apply()
                                    statusText = "已切换卡片版式为：${template.title}"
                                }
                            }
                        }
                    }
                }
            }
        }

        if (history.value.isNotEmpty()) {
            item {
                com.poxiao.app.ui.LiquidGlassSurface(
                    cornerRadius = 24.dp,
                    tint = palette.card.copy(alpha = 0.4f),
                    borderColor = palette.cardBorder.copy(alpha = 0.2f),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("最近导出", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                        // 可查看内容的记录（如学习日报）
                        history.value.filter { it.hasContent() }.take(3).forEach { record ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(record.bundleName, style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                                    Text(
                                        java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(record.createdAt), java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm")),
                                        style = MaterialTheme.typography.bodySmall, color = palette.softText,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    com.poxiao.app.ui.ActionPill("复制内容", palette.primary, onClick = {
                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("export", record.content))
                                        statusText = "已复制“${record.bundleName}”内容到剪贴板。"
                                    })
                                    com.poxiao.app.ui.ActionPill("分享", palette.secondary, onClick = {
                                        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(android.content.Intent.EXTRA_TEXT, record.content)
                                        }
                                        context.startActivity(android.content.Intent.createChooser(shareIntent, "分享 ${record.bundleName}"))
                                        statusText = "已打开分享面板，可粘贴到其他应用。"
                                    })
                                }
                            }
                        }
                        // 无内容的历史记录：仅恢复导出预设
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            history.value.forEach { record ->
                                ExportFilterPill(
                                    title = "${record.bundleName} · ${record.action}",
                                    selected = false,
                                    activeColor = palette.primary,
                                ) {
                                    restoreHistory(record)
                                    if (!record.hasContent()) {
                                        statusText = "已恢复导出预设“${record.bundleName}”，可重新生成。"
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("导出模块", style = MaterialTheme.typography.titleMedium, color = palette.ink, modifier = Modifier.padding(top = 8.dp))
        }

        // Bento Grid for Export Items
        items(items, key = { it.bundle.name }) { item ->
            ExportBentoCard(
                item = item,
                target = targetSelections[item.bundle.name] ?: item.targets.firstOrNull() ?: "全部",
                onTargetChange = { newTarget ->
                    targetSelections[item.bundle.name] = newTarget
                    exportPrefs.edit().putString("target_${item.bundle.name}", newTarget).apply()
                    statusText = "“${item.bundle.title}”已切换到对象“$newTarget”。"
                },
                onCopy = { copyText(item.bundle.title, item.fullText) },
                onShareCard = { shareCard(item) },
                onSaveText = { saveText(item) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ExportFilterPill(title: String, selected: Boolean, activeColor: Color, onClick: () -> Unit) {
    val palette = PoxiaoThemeState.palette
    com.poxiao.app.ui.LiquidGlassSurface(
        cornerRadius = 16.dp,
        tint = if (selected) activeColor.copy(alpha = 0.15f) else palette.card.copy(alpha = 0.5f),
        borderColor = if (selected) activeColor.copy(alpha = 0.3f) else palette.cardBorder.copy(alpha = 0.3f),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(title, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium, color = if (selected) activeColor else palette.ink.copy(alpha = 0.8f))
    }
}

@Composable
private fun ExportBentoCard(
    item: ExportItem,
    target: String,
    onTargetChange: (String) -> Unit,
    onCopy: () -> Unit,
    onShareCard: () -> Unit,
    onSaveText: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PoxiaoThemeState.palette
    var showTargets by remember { mutableStateOf(false) }

    com.poxiao.app.ui.LiquidGlassSurface(
        cornerRadius = 24.dp,
        tint = palette.card.copy(alpha = 0.6f),
        borderColor = palette.cardBorder.copy(alpha = 0.4f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.bundle.title, style = MaterialTheme.typography.titleLarge, color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.bundle.subtitle, style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.6f))
                }
                Text(item.previewCount, style = MaterialTheme.typography.titleMedium, color = item.bundle.accent)
            }
            
            Text(
                text = item.preview,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.ink.copy(alpha = 0.8f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            
            if (showTargets && item.targets.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(item.targets, key = { it }) { t ->
                            ExportFilterPill(
                                title = t,
                                selected = t == target,
                                activeColor = item.bundle.accent
                            ) {
                                onTargetChange(t)
                                showTargets = false
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (item.targets.size > 1) {
                        ActionMiniButton("筛选对象", palette.ink.copy(alpha = 0.08f), palette.ink) { showTargets = true }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    ActionMiniButton("保存", palette.ink.copy(alpha = 0.08f), palette.ink, onSaveText)
                    ActionMiniButton("复制", palette.ink.copy(alpha = 0.08f), palette.ink, onCopy)
                    ActionMiniButton("生成卡片", item.bundle.accent.copy(alpha = 0.15f), item.bundle.accent, onShareCard)
                }
            }
        }
    }
}

@Composable
private fun ActionMiniButton(text: String, bg: Color, contentColor: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

private fun buildItems(
    context: Context,
    range: ExportRange,
    targets: Map<String, String>,
    capabilities: com.poxiao.app.ui.EditionCapabilities,
): List<ExportItem> {
    // 统一快照 + 统一摘要引擎：所有导出数据和业务摘要的唯一来源
    val snapshot = com.poxiao.app.ui.unified.UnifiedSnapshotLoader.load(context)
    val bundleData = com.poxiao.app.ui.unified.UnifiedSummaryEngine.buildExportBundleData(snapshot)
    return buildList {
        if (capabilities.supportsAcademic) {
            add(buildScheduleItem(bundleData.schedule, range, targets[ExportBundle.Schedule.name] ?: "全部"))
            add(buildGradeItem(bundleData.grade, range, targets[ExportBundle.Grade.name] ?: "全部"))
            add(buildLearningItem(bundleData.learning, range, targets[ExportBundle.Learning.name] ?: "总览"))
        }
        add(buildReviewItem(bundleData.review, range, targets[ExportBundle.Review.name] ?: "全部"))
        add(buildTodoItem(bundleData.todo, range, targets[ExportBundle.Todo.name] ?: "全部"))
        add(buildFocusItem(bundleData.focus, range, targets[ExportBundle.Focus.name] ?: "全部"))
    }
}

private fun buildScheduleItem(
    schedule: com.poxiao.app.ui.unified.ExportScheduleSummary,
    range: ExportRange,
    target: String,
): ExportItem {
    if (schedule.courses.isEmpty()) {
        return ExportItem(ExportBundle.Schedule, "0 条", "当前还没有可导出的课表缓存。", "当前还没有可导出的课表缓存。")
    }
    val targets = mutableListOf("全部")
    schedule.courses.forEach { c -> if (!targets.contains(c.courseName)) targets += c.courseName }
    val items = schedule.courses.filter { target == "全部" || it.courseName == target }
    val lines = mutableListOf<String>()
    lines += "课表摘要"
    if (schedule.termName.isNotBlank() || schedule.weekTitle.isNotBlank()) {
        lines += listOf(schedule.termName, schedule.weekTitle).filter { it.isNotBlank() }.joinToString(" · ")
    }
    lines += when (range) {
        ExportRange.Today -> "导出范围：今天，命中 ${items.size} 条课程"
        ExportRange.ThisWeek -> "导出范围：本周，命中 ${items.size} 条课程"
        ExportRange.Recent7Days -> "导出范围：最近 7 天（当前课表缓存），命中 ${items.size} 条课程"
        ExportRange.All -> "导出范围：全部摘要（当前课表缓存），命中 ${items.size} 条课程"
    }
    if (target != "全部") lines += "导出对象：$target"
    items.take(if (range == ExportRange.Today) 8 else 6).forEach { c ->
        lines += "• ${c.courseName.ifBlank { "课程待补全" }} · 第${c.majorIndex}大节 · ${c.classroom.ifBlank { "教室待补全" }}"
    }
    return ExportItem(ExportBundle.Schedule, "${items.size} 条", lines.drop(1).take(3).joinToString("\n"), lines.joinToString("\n"), targets)
}

private fun buildGradeItem(
    grade: com.poxiao.app.ui.unified.ExportGradeSummary,
    range: ExportRange,
    target: String,
): ExportItem {
    if (grade.entries.isEmpty()) {
        return ExportItem(ExportBundle.Grade, "0 门", "当前还没有同步到可导出的成绩缓存。", "当前还没有同步到可导出的成绩缓存。")
    }
    val targets = mutableListOf("全部")
    grade.entries.forEach { e -> if (!targets.contains(e.title)) targets += e.title }
    val items = grade.entries.filter { target == "全部" || it.title == target }
    val lines = mutableListOf<String>()
    lines += "成绩趋势摘要"
    lines += if (range == ExportRange.All) "导出范围：全部摘要，命中 ${items.size} 门课程" else "导出范围：精选摘要，命中 ${items.size} 门课程"
    if (target != "全部") lines += "导出对象：$target"
    val display = if (range == ExportRange.All) items else items.take(8)
    display.forEach { e -> lines += "• ${e.title.ifBlank { "课程待补全" }} · ${e.source.ifBlank { "状态待补全" }} · ${e.description.ifBlank { "暂无成绩说明" }}" }
    lines += "优秀 ${grade.excellent} 门，预警 ${grade.warning} 门"
    return ExportItem(ExportBundle.Grade, "${items.size} 门", lines.drop(1).take(3).joinToString("\n"), lines.joinToString("\n"), targets)
}

private fun buildLearningItem(
    learning: com.poxiao.app.ui.unified.ExportLearningSummary,
    range: ExportRange,
    target: String,
): ExportItem {
    val targets = listOf("总览", "课表", "待办", "专注", "成绩", "笔记")
    val lines = mutableListOf<String>()
    lines += "学习数据摘要"
    lines += "导出范围：${range.title}"
    if (target != "总览") lines += "导出对象：$target"
    if (target == "总览" || target == "课表") lines += when (range) {
        ExportRange.Today -> "课表：今日日程 ${learning.todayCourseCount} 条"
        ExportRange.ThisWeek -> "课表：本周课程 ${learning.weekCourseCount} 条，今日日程 ${learning.todayCourseCount} 条"
        ExportRange.Recent7Days -> "课表：当前课表缓存 ${learning.weekCourseCount} 条，今日日程 ${learning.todayCourseCount} 条"
        ExportRange.All -> "课表：当前课表缓存 ${learning.weekCourseCount} 条，今日日程 ${learning.todayCourseCount} 条"
    }
    if (target == "总览" || target == "待办") lines += "待办：命中 ${learning.todoCount} 条任务"
    if (target == "总览" || target == "专注") lines += "专注：命中 ${learning.focusWeekMinutes} 分钟"
    if (target == "总览" || target == "成绩") lines += "成绩：已缓存 ${learning.gradeCount} 门"
    if (target == "总览" || target == "笔记") lines += "笔记：命中 ${learning.noteCount} 条，覆盖 ${learning.noteCourseCount} 门课程"
    return ExportItem(ExportBundle.Learning, "${max(lines.size - 1, 0)} 条摘要", lines.drop(1).take(4).joinToString("\n"), lines.joinToString("\n"), targets)
}

private fun buildReviewItem(
    review: com.poxiao.app.ui.unified.ExportReviewSummary,
    range: ExportRange,
    target: String,
): ExportItem {
    if (review.entries.isEmpty()) {
        return ExportItem(ExportBundle.Review, "0 项", "当前还没有可导出的复习计划。", "当前还没有可导出的复习计划。")
    }
    val targets = mutableListOf("全部")
    review.entries.forEach { e -> if (!targets.contains(e.courseName)) targets += e.courseName }
    val items = review.entries.filter { e -> (target == "全部" || e.courseName == target) && reviewEntryMatchesRange(e, range) }
    val lines = mutableListOf<String>()
    lines += "复习计划摘要"
    lines += "导出范围：${range.title} · 命中 ${items.size} 项"
    if (target != "全部") lines += "导出对象：$target"
    lines += "逾期 ${review.overdueCount} 项 · 错题 ${review.errorProneCount} 项 · 核心 ${review.coreCount} 项"
    review.topSources.forEach { entry -> lines += "• ${entry.label} · ${entry.count} 项" }
    items.take(if (range == ExportRange.Today) 6 else 8).forEach { e ->
        lines += "• ${e.courseName.ifBlank { "课程待补全" }} · ${e.noteTitle.ifBlank { "知识点待补全" }} · ${e.recommendedMinutes} 分钟 · ${e.sourceTitle.ifBlank { "来源待补全" }}"
    }
    return ExportItem(ExportBundle.Review, "${items.size} 项", lines.drop(1).take(4).joinToString("\n"), lines.joinToString("\n"), targets)
}

private fun buildTodoItem(
    todo: com.poxiao.app.ui.unified.ExportTodoSummary,
    range: ExportRange,
    target: String,
): ExportItem {
    if (todo.entries.isEmpty()) {
        return ExportItem(ExportBundle.Todo, "0 项", "当前还没有待办数据。", "当前还没有待办数据。")
    }
    val targets = mutableListOf("全部")
    todo.entries.forEach { e -> if (!targets.contains(e.listName)) targets += e.listName }
    val items = todo.entries.filter { e -> target == "全部" || e.listName == target || e.title == target }
    val lines = mutableListOf<String>()
    lines += "待办周报"
    lines += when (range) {
        ExportRange.Today -> "导出范围：今日摘要"
        ExportRange.ThisWeek -> "导出范围：本周"
        ExportRange.Recent7Days -> "导出范围：最近 7 天"
        else -> "导出范围：全部摘要"
    }
    if (target != "全部") lines += "导出对象：$target"
    lines += "总任务 ${items.size} 项，待完成 ${items.count { !it.done }} 项，已完成 ${items.count { it.done }} 项"
    lines += "带专注目标任务 ${todo.focusGoalCount} 项，课程笔记 ${todo.noteCount} 条"
    if (todo.highPriorityTitles.isNotEmpty()) {
        lines += "当前优先推进"
        todo.highPriorityTitles.take(if (range == ExportRange.Today) 3 else 5).forEach { title -> lines += "• $title" }
    }
    return ExportItem(ExportBundle.Todo, "${items.size} 项", lines.drop(1).take(4).joinToString("\n"), lines.joinToString("\n"), targets)
}

private fun buildFocusItem(
    focus: com.poxiao.app.ui.unified.ExportFocusSummary,
    range: ExportRange,
    target: String,
): ExportItem {
    if (focus.entries.isEmpty()) {
        return ExportItem(ExportBundle.Focus, "0 分钟", "当前还没有专注记录。", "当前还没有专注记录。")
    }
    val today = java.time.LocalDate.now()
    val weekStart = today.minusDays(today.dayOfWeek.value.toLong() - 1)
    val filtered = focus.entries.filter { e ->
        val date = parseFocusRecordDate(e.finishedAt)
        when (range) {
            ExportRange.Today -> date == today
            ExportRange.ThisWeek -> date != null && !date.isBefore(weekStart)
            ExportRange.Recent7Days -> date != null && !date.isBefore(today.minusDays(6))
            ExportRange.All -> true
        }
    }
    val perTask = linkedMapOf<String, Int>()
    filtered.forEach { e -> perTask[e.taskTitle] = (perTask[e.taskTitle] ?: 0) + e.seconds }
    val selectedEntries = perTask.entries.filter { target == "全部" || it.key == target }.sortedByDescending { it.value }
    val selectedSeconds = if (target == "全部") filtered.sumOf { it.seconds } else selectedEntries.sumOf { it.value }
    val selectedSessions = if (target == "全部") filtered.size else filtered.count { it.taskTitle == target }
    if (selectedSessions == 0) {
        return ExportItem(ExportBundle.Focus, "0 分钟", "当前范围内还没有专注记录。", "当前范围内还没有专注记录。", mutableListOf("全部"))
    }
    val targets = mutableListOf("全部")
    focus.entries.forEach { e -> if (!targets.contains(e.taskTitle)) targets += e.taskTitle }
    val lines = mutableListOf<String>()
    lines += "专注周报"
    if (target != "全部") lines += "导出对象：$target"
    lines += when (range) {
        ExportRange.Today -> "导出范围：今日摘要 · 共 ${selectedSeconds / 60} 分钟"
        ExportRange.ThisWeek -> "导出范围：本周 · 共 ${selectedSeconds / 60} 分钟"
        ExportRange.Recent7Days -> "导出范围：最近 7 天 · 共 ${selectedSeconds / 60} 分钟"
        ExportRange.All -> "导出范围：全部摘要 · 累计 ${selectedSeconds / 60} 分钟"
    }
    lines += "累计完成 $selectedSessions 个专注轮次"
    selectedEntries.take(if (range == ExportRange.Today) 3 else 5).forEach { entry ->
        lines += "• ${entry.key} · ${entry.value / 60} 分钟"
    }
    return ExportItem(ExportBundle.Focus, "${selectedSeconds / 60} 分钟", lines.take(4).joinToString("\n"), lines.joinToString("\n"), targets)
}

private fun buildExportFileName(title: String, range: String, target: String): String {
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
    val safeTitle = sanitizeExportName(title)
    val safeRange = sanitizeExportName(range)
    val safeTarget = sanitizeExportName(target).ifBlank { "全部" }
    return "颇晓-$safeTitle-$safeRange-$safeTarget-$date.txt"
}

private fun buildExportFileContent(
    item: ExportItem,
    template: ExportTemplate,
    range: ExportRange,
    target: String,
): String {
    val header = buildList {
        add(item.bundle.title)
        add("模板：${template.title}")
        add("范围：${range.title}")
        add("对象：${target.ifBlank { "全部" }}")
        add("导出时间：${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}")
        add("")
    }
    return (header + item.fullText).joinToString("\n")
}

private val SANITIZE_EXPORT_NAME_REGEX = Regex("""[\\/:*?"<>|]""")
private val EXPORT_DATE_FULL_REGEX = Regex("""(\d{4}-\d{2}-\d{2})""")
private val EXPORT_DATE_SHORT_REGEX = Regex("""(\d{2}-\d{2})""")

private fun sanitizeExportName(value: String): String {
    return value.trim().replace(SANITIZE_EXPORT_NAME_REGEX, "-")
}

private fun writeExportText(
    context: Context,
    uri: Uri,
    content: String,
): Boolean {
    return runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8).use { writer ->
            requireNotNull(writer)
            writer.write(content)
            writer.flush()
        }
        true
    }.getOrDefault(false)
}

private fun parseFocusRecordDate(value: String): java.time.LocalDate? {
    if (value.isBlank()) return null
    return runCatching {
        LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")).toLocalDate()
    }.recoverCatching {
        val currentYear = LocalDate.now().year
        LocalDateTime.parse("$currentYear-$value", DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")).toLocalDate()
    }.getOrNull()
}

private fun resolveTodayScheduleCourses(
    root: JSONObject,
    week: JSONObject,
): List<JSONObject> {
    val today = LocalDate.now().toString()
    val days = week.optJSONArray("days") ?: JSONArray()
    val todayWeekDay = (0 until days.length())
        .mapNotNull { index -> days.optJSONObject(index) }
        .firstOrNull { day ->
            day.optString("fullDate").ifBlank { day.optString("date") } == today
        }
        ?.optInt("weekDay", -1)
        ?: -1
    if (todayWeekDay <= 0) return emptyList()
    return jsonObjectList(week.optJSONArray("courses")).filter { it.optInt("dayOfWeek") == todayWeekDay }
}

private fun jsonObjectList(array: JSONArray?): List<JSONObject> {
    if (array == null) return emptyList()
    return buildList {
        for (index in 0 until array.length()) {
            array.optJSONObject(index)?.let(::add)
        }
    }
}

private fun epochMillisToDate(value: Long): LocalDate? {
    if (value <= 0L) return null
    return runCatching {
        java.time.Instant.ofEpochMilli(value).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    }.getOrNull()
}

private fun matchesExportRange(
    date: LocalDate?,
    range: ExportRange,
): Boolean {
    if (range == ExportRange.All) return true
    if (date == null) return false
    val today = LocalDate.now()
    val weekStart = today.minusDays(today.dayOfWeek.value.toLong() - 1)
    val weekEnd = weekStart.plusDays(6)
    return when (range) {
        ExportRange.Today -> date == today
        ExportRange.ThisWeek -> !date.isBefore(weekStart) && !date.isAfter(weekEnd)
        ExportRange.Recent7Days -> !date.isBefore(today.minusDays(6)) && !date.isAfter(today)
        ExportRange.All -> true
    }
}

private fun reviewItemMatchesRange(item: JSONObject, range: ExportRange): Boolean {
    if (range == ExportRange.All) return true
    val zone = java.time.ZoneId.systemDefault()
    val today = LocalDate.now()
    val weekStart = today.minusDays(today.dayOfWeek.value.toLong() - 1)
    val weekEnd = weekStart.plusDays(6)
    val nextReviewDate = item.optLong("nextReviewAt")
        .takeIf { it > 0L }
        ?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    val lastReviewedDate = item.optLong("lastReviewedAt")
        .takeIf { it > 0L }
        ?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    return reviewDatesMatchRange(nextReviewDate, lastReviewedDate, range, today, weekStart, weekEnd)
}

private fun reviewItemMatchesRange(item: com.poxiao.app.review.ReviewItem, range: ExportRange): Boolean {
    if (range == ExportRange.All) return true
    val zone = java.time.ZoneId.systemDefault()
    val today = LocalDate.now()
    val weekStart = today.minusDays(today.dayOfWeek.value.toLong() - 1)
    val weekEnd = weekStart.plusDays(6)
    val nextReviewDate = item.nextReviewAt.takeIf { it > 0L }
        ?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    val lastReviewedDate = item.lastReviewedAt.takeIf { it > 0L }
        ?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    return reviewDatesMatchRange(nextReviewDate, lastReviewedDate, range, today, weekStart, weekEnd)
}

private fun reviewEntryMatchesRange(entry: com.poxiao.app.ui.unified.ExportReviewEntry, range: ExportRange): Boolean {
    if (range == ExportRange.All) return true
    val zone = java.time.ZoneId.systemDefault()
    val today = LocalDate.now()
    val weekStart = today.minusDays(today.dayOfWeek.value.toLong() - 1)
    val weekEnd = weekStart.plusDays(6)
    val nextReviewDate = entry.nextReviewAt.takeIf { it > 0L }
        ?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    val lastReviewedDate = entry.lastReviewedAt.takeIf { it > 0L }
        ?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    return reviewDatesMatchRange(nextReviewDate, lastReviewedDate, range, today, weekStart, weekEnd)
}

private fun reviewDatesMatchRange(
    nextReviewDate: LocalDate?,
    lastReviewedDate: LocalDate?,
    range: ExportRange,
    today: LocalDate,
    weekStart: LocalDate,
    weekEnd: LocalDate,
): Boolean {
    return when (range) {
        ExportRange.Today -> nextReviewDate == today
        ExportRange.ThisWeek -> nextReviewDate != null && !nextReviewDate.isBefore(weekStart) && !nextReviewDate.isAfter(weekEnd)
        ExportRange.Recent7Days -> {
            val recentStart = today.minusDays(6)
            (lastReviewedDate != null && !lastReviewedDate.isBefore(recentStart) && !lastReviewedDate.isAfter(today)) ||
                (nextReviewDate != null && !nextReviewDate.isBefore(recentStart) && !nextReviewDate.isAfter(today))
        }
        ExportRange.All -> true
    }
}

private fun todoItemMatchesRange(item: JSONObject, range: ExportRange): Boolean {
    if (range == ExportRange.All) return true
    val today = LocalDate.now()
    val weekStart = today.minusDays(today.dayOfWeek.value.toLong() - 1)
    val weekEnd = weekStart.plusDays(6)
    val dueText = item.optString("dueText")
    val dueDate = parseTodoDueDate(dueText)
    return when (range) {
        ExportRange.Today -> dueDate == today || dueText.contains("今天") || dueText.contains("今晚")
        ExportRange.ThisWeek -> {
            (dueDate != null && !dueDate.isBefore(weekStart) && !dueDate.isAfter(weekEnd)) ||
                dueText.contains("今天") ||
                dueText.contains("今晚") ||
                dueText.contains("明天") ||
                dueText.contains("明晚") ||
                dueText.contains("本周") ||
                dueText.contains("周末")
        }
        ExportRange.Recent7Days -> {
            val recentStart = today.minusDays(6)
            (dueDate != null && !dueDate.isBefore(recentStart) && !dueDate.isAfter(today)) ||
                dueText.contains("今天") ||
                dueText.contains("今晚")
        }
        ExportRange.All -> true
    }
}

private fun parseTodoDueDate(value: String): LocalDate? {
    val trimmed = value.trim()
    if (trimmed.isBlank()) return null
    val today = LocalDate.now()
    return when {
        trimmed.contains("今天") || trimmed.contains("今晚") -> today
        trimmed.contains("明天") || trimmed.contains("明晚") -> today.plusDays(1)
        else -> {
            val fullMatch = EXPORT_DATE_FULL_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
            val shortMatch = EXPORT_DATE_SHORT_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
            when {
                fullMatch != null -> runCatching { LocalDate.parse(fullMatch, DateTimeFormatter.ofPattern("yyyy-MM-dd")) }.getOrNull()
                shortMatch != null -> runCatching {
                    LocalDate.parse("${today.year}-$shortMatch", DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                }.getOrNull()
                else -> null
            }
        }
    }
}

private fun createImageCard(
    context: Context,
    item: ExportItem,
    theme: ExportThemeSpec,
    template: ExportTemplate,
): android.net.Uri? = runCatching {
    val width = when (template) {
        ExportTemplate.Brief -> 1240
        ExportTemplate.Poster -> 1440
        ExportTemplate.Minimal -> 1080
    }
    val height = when (template) {
        ExportTemplate.Brief -> 1754
        ExportTemplate.Poster -> 1920
        ExportTemplate.Minimal -> 1440
    }

    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            intArrayOf(theme.start, theme.mid, theme.end),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)

    val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.panel }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.stroke
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = item.bundle.accent.copy(alpha = 0.92f).toArgb() }
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.title
        isFakeBoldText = true
    }
    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.body }
    val metricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = item.bundle.accent.toArgb()
        isFakeBoldText = true
    }
    val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.footer
        textSize = 28f
    }

    when (template) {
        ExportTemplate.Brief -> {
            canvas.drawRoundRect(RectF(80f, 92f, width - 80f, height - 92f), 58f, 58f, panelPaint)
            canvas.drawRoundRect(RectF(80f, 92f, width - 80f, height - 92f), 58f, 58f, strokePaint)
            canvas.drawRoundRect(RectF(120f, 132f, 380f, 200f), 34f, 34f, badgePaint)
            titlePaint.textSize = 40f
            bodyPaint.textSize = 44f
            metricPaint.textSize = 72f
            canvas.drawText(theme.badge, 156f, 178f, titlePaint)
            canvas.drawText(item.previewCount, width - 350f, 188f, metricPaint)
            drawBlock(canvas, item.bundle.title, titlePaint, 120, 252, width - 240)
            drawBlock(canvas, item.fullText, bodyPaint, 120, 360, width - 240)
        }

        ExportTemplate.Poster -> {
            canvas.drawRoundRect(RectF(90f, 120f, width - 90f, height - 120f), 72f, 72f, panelPaint)
            canvas.drawRoundRect(RectF(90f, 120f, width - 90f, height - 120f), 72f, 72f, strokePaint)
            canvas.drawRoundRect(RectF(120f, 160f, width - 120f, 740f), 60f, 60f, badgePaint)
            titlePaint.textSize = 44f
            bodyPaint.textSize = 56f
            metricPaint.textSize = 110f
            canvas.drawText(theme.badge, 164f, 228f, titlePaint)
            canvas.drawText(item.previewCount, 164f, 360f, metricPaint)
            drawBlock(canvas, item.bundle.title, bodyPaint, 160, 450, width - 320)
            drawBlock(canvas, item.fullText, TextPaint(bodyPaint).apply { textSize = 42f }, 150, 840, width - 300)
        }

        ExportTemplate.Minimal -> {
            val card = RectF(72f, 72f, width - 72f, height - 72f)
            canvas.drawRoundRect(card, 42f, 42f, panelPaint)
            canvas.drawRoundRect(card, 42f, 42f, strokePaint)
            titlePaint.textSize = 30f
            bodyPaint.textSize = 38f
            metricPaint.textSize = 60f
            footerPaint.textSize = 24f
            canvas.drawText(theme.badge, 112f, 132f, titlePaint)
            canvas.drawText(item.previewCount, width - 320f, 132f, metricPaint)
            drawBlock(canvas, item.bundle.title, TextPaint(bodyPaint).apply { textSize = 68f }, 112, 210, width - 224)
            drawBlock(canvas, item.fullText, bodyPaint, 112, 360, width - 224)
        }
    }

    val footerText = "生成时间 · ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}\n来自 破晓 · 校园学习工作台"
    drawBlock(canvas, footerText, footerPaint, 112, height - 160, width - 224)

    val directory = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(directory, "export_${item.bundle.name.lowercase()}_${template.name.lowercase()}.png")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()

private fun drawBlock(
    canvas: Canvas,
    text: String,
    paint: TextPaint,
    left: Int,
    top: Int,
    width: Int,
) {
    val layout = StaticLayout.Builder
        .obtain(text, 0, text.length, paint, width)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(false)
        .setLineSpacing(0f, 1.18f)
        .build()
    canvas.save()
    canvas.translate(left.toFloat(), top.toFloat())
    layout.draw(canvas)
    canvas.restore()
}

private fun loadExportHistory(prefs: android.content.SharedPreferences): List<ExportHistoryRecord> {
    val raw = prefs.getString("history_v1", "").orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val source = JSONArray(raw)
        val records = mutableListOf<ExportHistoryRecord>()
        for (index in 0 until source.length()) {
            val item = source.optJSONObject(index) ?: continue
            records += ExportHistoryRecord(
                bundleName = item.optString("bundleName"),
                action = item.optString("action"),
                templateName = item.optString("templateName"),
                rangeName = item.optString("rangeName"),
                target = item.optString("target"),
                createdAt = item.optLong("createdAt"),
                content = item.optString("content", ""),
            )
        }
        records
    }.getOrDefault(emptyList())
}

private fun persistExportHistory(
    prefs: android.content.SharedPreferences,
    records: List<ExportHistoryRecord>,
) {
    val source = JSONArray()
    records.forEach { record ->
        source.put(
            JSONObject().apply {
                put("bundleName", record.bundleName)
                put("action", record.action)
                put("templateName", record.templateName)
                put("rangeName", record.rangeName)
                put("target", record.target)
                put("createdAt", record.createdAt)
                if (record.content.isNotBlank()) put("content", record.content)
            }
        )
    }
    prefs.edit().putString("history_v1", source.toString()).apply()
}

private fun loadThemeSpec(context: Context): ExportThemeSpec {
    val stored = context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)
        .getString("theme_preset", PoxiaoThemePreset.Forest.name)
        .orEmpty()
    val preset = runCatching { PoxiaoThemePreset.valueOf(stored) }.getOrDefault(PoxiaoThemePreset.Forest)
    return when (preset) {
        PoxiaoThemePreset.Forest -> ExportThemeSpec("森林青屿", Color(0xFFF7F3EA).toArgb(), Color(0xFFE6F3E6).toArgb(), Color(0xFFD5E9DA).toArgb(), Color.White.copy(alpha = 0.70f).toArgb(), Color.White.copy(alpha = 0.55f).toArgb(), Color(0xFF12352A).toArgb(), Color(0xCC1F4837).toArgb(), Color(0xA63B5F4E).toArgb())
        PoxiaoThemePreset.Aero -> ExportThemeSpec("Frutiger Aero", Color(0xFFF2FCFF).toArgb(), Color(0xFFD9F4FF).toArgb(), Color(0xFFD8F5EA).toArgb(), Color.White.copy(alpha = 0.74f).toArgb(), Color(0x99D8F7FF).toArgb(), Color(0xFF104A5D).toArgb(), Color(0xCC2D6375).toArgb(), Color(0xA6406E83).toArgb())
        PoxiaoThemePreset.Ink -> ExportThemeSpec("墨白书卷", Color(0xFFF7F2E8).toArgb(), Color(0xFFF0E8D8).toArgb(), Color(0xFFE4DAC7).toArgb(), Color(0xE6FFFDF8).toArgb(), Color(0x99D5CCBE).toArgb(), Color(0xFF1F2925).toArgb(), Color(0xCC49554F).toArgb(), Color(0xA66A756F).toArgb())
        PoxiaoThemePreset.Sunset -> ExportThemeSpec("落日果汽", Color(0xFFFFF4EC).toArgb(), Color(0xFFFFE6D9).toArgb(), Color(0xFFFFD0BF).toArgb(), Color(0xEFFFF7F3).toArgb(), Color(0x88FFE2D1).toArgb(), Color(0xFF572E24).toArgb(), Color(0xCC7A4A3A).toArgb(), Color(0xA68F614E).toArgb())
        PoxiaoThemePreset.Night -> ExportThemeSpec("夜航雾岛", Color(0xFF0D1524).toArgb(), Color(0xFF13263A).toArgb(), Color(0xFF1D3957).toArgb(), Color(0xCC16243A).toArgb(), Color(0x668ADFFF).toArgb(), Color(0xFFF2FBFF).toArgb(), Color(0xD1CAE9F2).toArgb(), Color(0x99B8D9E6).toArgb())
        PoxiaoThemePreset.Dynamic -> ExportThemeSpec("时光流转", Color(0xFFF7F3EA).toArgb(), Color(0xFFE6F3E6).toArgb(), Color(0xFFD5E9DA).toArgb(), Color.White.copy(alpha = 0.70f).toArgb(), Color.White.copy(alpha = 0.55f).toArgb(), Color(0xFF12352A).toArgb(), Color(0xCC1F4837).toArgb(), Color(0xA63B5F4E).toArgb())
    }
}
