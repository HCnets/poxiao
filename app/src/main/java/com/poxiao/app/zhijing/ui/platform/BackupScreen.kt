package com.poxiao.app.zhijing.ui.platform

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.zhijing.platform.ZhijingBackupRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 数据与备份：导出 JSON、恢复、彻底删除。
 *
 * 只动知径库（zhijing.db），不碰主应用笔记库；恢复前二次确认。
 */
@Composable
fun BackupScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = PoxiaoThemeState.palette
    val scope = rememberCoroutineScope()
    val service = remember(context) { ZhijingBackupRuntime.create(context) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var confirmRestore by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val result = runCatching {
                val json = withContext(Dispatchers.IO) { service.exportJson() }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("无法写入所选文件")
                }
                json.length
            }
            busy = false
            status = result.fold(
                onSuccess = { "已导出 ${it / 1024} KB 的 JSON 备份。" },
                onFailure = { "导出失败：${it.message}" },
            )
        }
    }

    val openBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val text = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }
            busy = false
            if (text.isNullOrBlank()) {
                status = "读取失败：文件为空或无法访问。"
            } else {
                confirmRestore = text
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.ink)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "数据与备份",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                )
                Text(
                    "只备份今日学习数据；主应用笔记不受影响。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.softText,
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.card),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            "JSON 备份",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.ink,
                        )
                        Text(
                            "包含考试目标、知识卡、题目、复习日志、计划、真题与模拟卷。文件不加密，请自行保管。",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.softText,
                        )
                        Button(
                            onClick = { createBackup.launch(service.defaultFileName()) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (busy) "处理中…" else "导出 JSON")
                        }
                        OutlinedButton(
                            onClick = { openBackup.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("从备份恢复")
                        }
                    }
                }
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.card),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            "清除今日学习数据",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.ink,
                        )
                        Text(
                            "删除全部考试目标、卡片、复习记录、计划与题库。此操作不可恢复，建议先导出备份。",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.softText,
                        )
                        OutlinedButton(
                            onClick = { confirmDelete = true },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("删除全部今日学习数据")
                        }
                    }
                }
            }
            status?.let { message ->
                item {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message.contains("失败")) palette.warning else palette.primary,
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    confirmRestore?.let { json ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text("恢复备份？") },
            text = { Text("当前今日学习数据会被备份内容整体替换。主应用笔记不受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = null
                    scope.launch {
                        busy = true
                        val result = runCatching {
                            withContext(Dispatchers.IO) { service.restore(json) }
                        }
                        busy = false
                        status = result.fold(
                            onSuccess = { "已恢复 ${it.restoredRows} 行数据。" },
                            onFailure = { "恢复失败：${it.message}" },
                        )
                    }
                }) { Text("确认恢复") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = null }) { Text("取消") }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除全部今日学习数据？") },
            text = { Text("删除后不可恢复。建议先导出 JSON 备份。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        busy = true
                        val result = runCatching {
                            withContext(Dispatchers.IO) { service.deleteAll() }
                        }
                        busy = false
                        status = result.fold(
                            onSuccess = { "已删除 ${it.deletedRows} 行今日学习数据。" },
                            onFailure = { "删除失败：${it.message}" },
                        )
                    }
                }) { Text("确认删除", color = palette.warning) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            },
        )
    }
}
