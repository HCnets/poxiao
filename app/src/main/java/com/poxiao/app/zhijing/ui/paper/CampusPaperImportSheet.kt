package com.poxiao.app.zhijing.ui.paper

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val IBlue = Color(0xFF3B7DF8)
private val IBlueDeep = Color(0xFF1F5FE0)
private val IBlueSoft = Color(0xFFEAF2FF)
private val IGreen = Color(0xFF4FAE74)
private val IGreenSoft = Color(0xFFE8F7EE)
private val IOrange = Color(0xFFF08A4B)
private val IOrangeSoft = Color(0xFFFFF0E2)
private val IRed = Color(0xFFE05A5A)
private val IRedSoft = Color(0xFFFDE8E8)
private val IInk = Color(0xFF17233A)
private val ISoft = Color(0xFF6B7890)
private val ILine = Color(0xFFE6EDF7)

/**
 * 真题导入弹层：本地文件 / 示例卷两个页签。
 *
 * 本地文件支持多选，逐个解析并展示每个文件的结果；示例卷走原有导入管线。
 */
@Composable
fun CampusPaperImportSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    viewModel: PaperViewModel,
) {
    if (!visible) return
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) selected = uris
    }
    LaunchedEffect(visible) {
        if (!visible) selected = emptyList()
    }

    Dialog(
        onDismissRequest = { if (!state.importing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 720.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 18.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "导入试卷",
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = IInk,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismiss, enabled = !state.importing) {
                            Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = ISoft)
                        }
                    }
                    Text(
                        "支持 Word、PDF 等格式文件，快速解析真题",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = ISoft),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF5F9FF))
                            .padding(4.dp),
                    ) {
                        ITab("本地文件", tab == 0, Modifier.weight(1f)) { tab = 0 }
                        ITab("示例卷", tab == 1, Modifier.weight(1f)) { tab = 1 }
                    }

                    if (tab == 0) {
                        IDropZone(
                            onClick = { picker.launch(arrayOf("*/*")) },
                            enabled = !state.importing,
                        )
                        selected.forEach { uri ->
                            ISelectedFile(
                                name = fileName(context, uri),
                                size = fileSize(context, uri),
                                onRemove = { selected = selected - uri },
                                enabled = !state.importing,
                            )
                        }
                        Button(
                            onClick = { viewModel.importFiles(selected) },
                            enabled = selected.isNotEmpty() && !state.importing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = IBlue),
                        ) {
                            Text(if (state.importing) "正在导入…" else "开始导入")
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(IBlueSoft)
                                .padding(16.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Description,
                                contentDescription = null,
                                tint = IBlue,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "2024 年数据结构期末示例卷",
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IInk,
                                ),
                            )
                            Text(
                                "30 题 · 90 分 · 带答案与 24 个考点",
                                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = ISoft),
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = viewModel::importSample,
                                enabled = !state.importing,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = IBlue),
                            ) {
                                Text(if (state.importing) "正在导入…" else "导入示例卷")
                            }
                        }
                    }

                    val queue = state.importQueue
                    if (queue.isNotEmpty()) {
                        val done = queue.count {
                            it.status == PaperImportQueueStatus.DONE || it.status == PaperImportQueueStatus.FAILED
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFF7FAFF))
                                .padding(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "导入进度",
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IInk,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "$done / ${queue.size}",
                                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = ISoft),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { if (queue.isEmpty()) 0f else done.toFloat() / queue.size },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = IBlue,
                                trackColor = ILine,
                                gapSize = 0.dp,
                                drawStopIndicator = {},
                            )
                            Spacer(Modifier.height(8.dp))
                            queue.forEach { item ->
                                IQueueRow(item)
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }

                    state.error?.let {
                        Text(
                            it,
                            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = IRed),
                        )
                    }
                    state.message?.let {
                        Text(
                            it,
                            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = IGreen),
                        )
                    }

                    Surface(
                        onClick = onDismiss,
                        enabled = !state.importing,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF5F9FF),
                    ) {
                        Text(
                            "关闭",
                            modifier = Modifier.padding(vertical = 12.dp),
                            textAlign = TextAlign.Center,
                            style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = IBlue),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ITab(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(9.dp),
        color = if (active) IBlue else Color.Transparent,
    ) {
        Text(
            label,
            modifier = Modifier.padding(vertical = 9.dp),
            textAlign = TextAlign.Center,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                color = if (active) Color.White else ISoft,
            ),
        )
    }
}

@Composable
private fun IDropZone(onClick: () -> Unit, enabled: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .drawBehind {
                drawRoundRect(
                    color = IBlue.copy(alpha = 0.28f),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                    ),
                    cornerRadius = CornerRadius(16.dp.toPx()),
                )
            }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(IBlueSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = IBlue, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "点击选择文件，支持多选",
            style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = IInk),
        )
        Text(
            "支持 .pdf / .docx / .md / .txt / 图片，单个文件不超过 50MB",
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = ISoft),
        )
    }
}

@Composable
private fun ISelectedFile(
    name: String,
    size: String,
    onRemove: () -> Unit,
    enabled: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF7FAFF))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(IRedSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Description, contentDescription = null, tint = IRed, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                name,
                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IInk),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(size, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = ISoft))
        }
        IconButton(onClick = onRemove, enabled = enabled, modifier = Modifier.size(24.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "移除", tint = ISoft, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun IQueueRow(item: PaperImportQueueItem) {
    val (label, color) = when (item.status) {
        PaperImportQueueStatus.PENDING -> "等待中" to ISoft
        PaperImportQueueStatus.RUNNING -> "解析中" to IOrange
        PaperImportQueueStatus.DONE -> "解析完成" to IGreen
        PaperImportQueueStatus.FAILED -> "解析失败" to IRed
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (item.status == PaperImportQueueStatus.DONE) Icons.Rounded.CheckCircle else Icons.Outlined.Description,
            contentDescription = null,
            tint = if (item.status == PaperImportQueueStatus.FAILED) IRed else color,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                item.fileName,
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = IInk),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.questionCount > 0) {
                Text(
                    "${item.questionCount} 题",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = ISoft),
                )
            }
        }
        Text(
            label,
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = color),
        )
    }
}

private fun fileName(context: android.content.Context, uri: Uri): String =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        ?: "导入的试卷"

private fun fileSize(context: android.content.Context, uri: Uri): String {
    val size = context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
        ?: 0L
    return if (size <= 0) "未知大小" else String.format("%.1f MB", size / 1024.0 / 1024.0)
}
