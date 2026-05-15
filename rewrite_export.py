import re

file_path = "app/src/main/java/com/poxiao/app/reports/ExportCenterScreen.kt"

with open(file_path, "r", encoding="utf-8") as f:
    content = f.read()

# We will replace the ExportCenterScreen and its sub-composables
start_idx = content.find("@Composable\nfun ExportCenterScreen(")
if start_idx == -1:
    start_idx = content.find("@Composable\nfun ExportCenterScreen")

new_ui_code = """@Composable
fun ExportCenterScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    capabilities: EditionCapabilities = LocalEditionCapabilities.current,
) {
    val context = LocalContext.current
    val palette = PoxiaoThemeState.palette
    val clipboard = remember { context.getSystemService(ClipboardManager::class.java) }
    val noteStore = remember { CourseNoteStore(context) }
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
    val items = buildItems(context, noteStore, selectedRange, targetSelections, capabilities)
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.backgroundTop,
                        palette.backgroundBottom,
                    )
                )
            ),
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
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.MeetingRoom, contentDescription = "返回", tint = palette.ink, modifier = Modifier.padding(12.dp).size(20.dp))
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
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            history.value.forEach { record ->
                                ExportFilterPill(
                                    title = "${record.bundleName} · ${record.action}",
                                    selected = false,
                                    activeColor = palette.primary,
                                ) {
                                    restoreHistory(record)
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
        val pairedItems = items.chunked(2)
        items(pairedItems) { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowItems.forEach { item ->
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
                        modifier = Modifier.weight(1f).height(180.dp)
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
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
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.bundle.title, style = MaterialTheme.typography.titleMedium, color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.previewCount, style = MaterialTheme.typography.labelLarge, color = item.bundle.accent)
            }
            
            if (showTargets && item.targets.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(item.targets) { t ->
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.targets.size > 1) {
                        ActionMiniButton("筛选", palette.ink.copy(alpha = 0.1f), palette.ink) { showTargets = true }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    ActionMiniButton("复制", palette.ink.copy(alpha = 0.1f), palette.ink, onCopy)
                    ActionMiniButton("卡片", item.bundle.accent.copy(alpha = 0.15f), item.bundle.accent, onShareCard)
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
"""

new_content = content[:start_idx] + new_ui_code + "\n" + content[content.find("private fun buildItems("):]

with open(file_path, "w", encoding="utf-8") as f:
    f.write(new_content)

print("Replacement done!")
