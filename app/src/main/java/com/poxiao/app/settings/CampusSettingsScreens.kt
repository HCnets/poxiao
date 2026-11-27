package com.poxiao.app.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.poxiao.app.R
import com.poxiao.app.insights.study.StudyColors
import com.poxiao.app.insights.study.StudyMascot
import com.poxiao.app.insights.study.studyText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class CampusSettingsPage {
    Home,
    Backup,
    Privacy,
}

@Composable
internal fun CampusSettingsHost(
    onBack: () -> Unit,
    initialPage: CampusSettingsPage = CampusSettingsPage.Home,
    onOpenLearningGoal: () -> Unit = {},
    onOpenNotificationPreferences: () -> Unit = {},
    onOpenExport: () -> Unit = {},
    onOpenPreferences: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { CampusSettingsStore(context) }
    var page by remember { mutableStateOf(initialPage) }
    when (page) {
        CampusSettingsPage.Home -> SettingsHomeScreen(
            store = store,
            onBack = onBack,
            onOpenBackup = { page = CampusSettingsPage.Backup },
            onOpenPrivacy = { page = CampusSettingsPage.Privacy },
            onOpenLearningGoal = onOpenLearningGoal,
            onOpenNotificationPreferences = onOpenNotificationPreferences,
            onOpenExport = onOpenExport,
            onOpenPreferences = onOpenPreferences,
        )
        CampusSettingsPage.Backup -> SettingsBackupScreen(
            store = store,
            onBack = { page = CampusSettingsPage.Home },
        )
        CampusSettingsPage.Privacy -> SettingsPrivacyScreen(
            store = store,
            onBack = { page = CampusSettingsPage.Home },
        )
    }
}

@Composable
private fun SettingsHomeScreen(
    store: CampusSettingsStore,
    onBack: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenLearningGoal: () -> Unit,
    onOpenNotificationPreferences: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenPreferences: () -> Unit,
) {
    val context = LocalContext.current
    var profile by remember { mutableStateOf(store.profile()) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "1.0.0" }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(StudyColors.Bg),
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SettingsHeader(
                title = "设置",
                subtitle = "把学习环境，调成你喜欢的样子",
                onBack = onBack,
                height = 245.dp,
            ) {
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.9f)).clickable { showProfileDialog = true }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(62.dp).clip(CircleShape).background(StudyColors.BlueSoft), contentAlignment = Alignment.Center) {
                        StudyMascot(size = 58.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.name, style = studyText(18, FontWeight.ExtraBold, StudyColors.Ink))
                        Text(profile.school, style = studyText(10, FontWeight.Normal, StudyColors.Soft))
                        Text(profile.major, style = studyText(10, FontWeight.Normal, StudyColors.Soft))
                    }
                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(16.dp))
                }
            }
        }
        item {
            SettingsGroup {
                SettingsRow(Icons.Rounded.Campaign, StudyColors.Blue, "学习目标", "设定目标，让每一次努力更有方向", onOpenLearningGoal)
                SettingsRow(Icons.Rounded.Notifications, StudyColors.Orange, "提醒设置", "管理学习提醒，不错过重要安排", onOpenNotificationPreferences)
                SettingsRow(Icons.Rounded.Cloud, StudyColors.Green, "数据备份", "上次备份 ${store.lastBackup()?.timeLabel ?: "暂无"}", onOpenBackup)
                SettingsRow(Icons.Rounded.Share, StudyColors.Orange, "导出中心", "导出学习数据，留存你的成长", onOpenExport)
            }
        }
        item {
            SettingsGroup {
                SettingsRow(Icons.Rounded.Lock, StudyColors.Purple, "隐私与权限", "管理个人信息与应用权限", onOpenPrivacy)
            }
        }
        item {
            SettingsGroup {
                SettingsRow(Icons.Rounded.Info, StudyColors.Blue, "关于南工破晓", "了解应用信息与版本更新", { showAbout = true }, trailingText = "V$version")
                SettingsRow(Icons.Rounded.Settings, StudyColors.Soft, "其他设置", "个性化与更多选项", onOpenPreferences)
            }
        }
    }
    if (showProfileDialog) {
        ProfileEditDialog(
            initial = profile,
            onDismiss = { showProfileDialog = false },
            onSave = {
                profile = it
                store.saveProfile(it)
                showProfileDialog = false
            },
        )
    }
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("关于南工破晓", style = studyText(17, FontWeight.ExtraBold, StudyColors.Ink)) },
            text = {
                Column {
                    Text("南工破晓 · V$version", style = studyText(12, FontWeight.Bold, StudyColors.Ink))
                    Spacer(Modifier.height(6.dp))
                    Text("把真题排进每一天的复习，让每一次努力都看见方向。", style = studyText(10, FontWeight.Normal, StudyColors.Soft))
                }
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("知道了") } },
        )
    }
}

@Composable
private fun SettingsBackupScreen(
    store: CampusSettingsStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var records by remember { mutableStateOf(store.records()) }
    var autoBackup by remember { mutableStateOf(store.autoBackupEnabled()) }
    var frequency by remember { mutableStateOf(store.backupFrequency()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var confirmRestore by remember { mutableStateOf<BackupRecord?>(null) }
    var confirmExternal by remember { mutableStateOf<String?>(null) }
    var showFrequency by remember { mutableStateOf(false) }
    val usedBytes = remember(records) { store.storageUsedBytes() }
    val capacity = 5L * 1024 * 1024 * 1024
    val usedPercent = ((usedBytes * 100.0 / capacity).toInt()).coerceIn(1, 100)

    fun createBackup() {
        if (busy) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { store.createBackup() }
            busy = false
            result.onSuccess {
                records = store.records()
                status = "已创建备份：${it.sizeLabel}"
            }.onFailure {
                status = "备份失败：${it.message}"
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val payload = withContext(Dispatchers.IO) { store.exportPayload() }
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
                }.isSuccess
            }
            status = if (ok) "已导出备份文件" else "导出失败"
        }
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }
            if (text.isNullOrBlank()) status = "读取失败：文件为空" else confirmExternal = text
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(StudyColors.Bg)) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                SettingsHeader(
                    title = "备份与恢复",
                    subtitle = "把重要的学习记录，稳稳留住",
                    onBack = onBack,
                    height = 165.dp,
                ) {
                    Spacer(Modifier.weight(1f))
                }
            }
            item {
                SettingsCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(StudyColors.GreenSoft), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Cloud, contentDescription = null, tint = StudyColors.Green, modifier = Modifier.size(23.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("上次备份", style = studyText(10, FontWeight.Normal, StudyColors.Soft))
                            Text(store.lastBackup()?.timeLabel ?: "还没有备份", style = studyText(13, FontWeight.Bold, StudyColors.Ink))
                            Text(store.lastBackup()?.sizeLabel ?: "点击下方立即备份", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                        }
                        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(15.dp))
                    }
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = { createBackup() },
                        modifier = Modifier.weight(1f).height(76.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = StudyColors.Blue,
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(if (busy) "备份中…" else "立即备份", style = studyText(12, FontWeight.Bold, Color.White))
                                Text("备份当前学习数据", style = studyText(8, FontWeight.Normal, Color.White.copy(alpha = 0.8f)))
                            }
                        }
                    }
                    Surface(
                        onClick = { openLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.weight(1f).height(76.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("从备份恢复", style = studyText(12, FontWeight.Bold, StudyColors.Ink))
                                Text("选择备份恢复数据", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                            }
                        }
                    }
                }
            }
            item {
                SettingsCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = StudyColors.Orange, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("自动备份", style = studyText(12, FontWeight.Bold, StudyColors.Ink))
                            Text("在 Wi-Fi 环境下自动备份学习数据", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                        }
                        Switch(checked = autoBackup, onCheckedChange = {
                            autoBackup = it
                            store.setAutoBackup(it)
                        }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = StudyColors.Blue))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth().clickable { showFrequency = true }, verticalAlignment = Alignment.CenterVertically) {
                        Text("自动备份频率", modifier = Modifier.weight(1f), style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                        Text(frequency, style = studyText(9, FontWeight.Bold, StudyColors.Deep))
                        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(13.dp))
                    }
                }
            }
            item {
                SettingsCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(StudyColors.PurpleSoft), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = StudyColors.Purple, modifier = Modifier.size(21.dp))
                        }
                        Spacer(Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("存储占用", style = studyText(12, FontWeight.Bold, StudyColors.Ink))
                            Text("已使用 ${formatBytes(usedBytes)} / 5 GB", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                            Spacer(Modifier.height(5.dp))
                            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color(0xFFE9F0FC))) {
                                Box(Modifier.fillMaxWidth(usedPercent / 100f).height(6.dp).clip(CircleShape).background(StudyColors.Blue))
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("$usedPercent%", style = studyText(8, FontWeight.Bold, StudyColors.Soft))
                    }
                }
            }
            item {
                SettingsCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("备份记录", style = studyText(13, FontWeight.ExtraBold, StudyColors.Ink), modifier = Modifier.weight(1f))
                        Row(modifier = Modifier.clickable { exportLauncher.launch("poxiao_backup.json") }, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("导出到文件", style = studyText(8, FontWeight.Bold, StudyColors.Deep))
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    if (records.isEmpty()) {
                        Text("还没有备份记录，点击「立即备份」创建第一份。", style = studyText(9, FontWeight.Normal, StudyColors.Soft))
                    } else {
                        records.take(4).forEach { record ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(StudyColors.GreenSoft), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Cloud, contentDescription = null, tint = StudyColors.Green, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(record.timeLabel, style = studyText(10, FontWeight.Bold, StudyColors.Ink))
                                    Text("${record.sizeLabel} · ${record.device}", style = studyText(8, FontWeight.Normal, StudyColors.Soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Surface(onClick = { confirmRestore = record }, shape = RoundedCornerShape(50), color = StudyColors.BlueSoft) {
                                    Text("恢复", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = studyText(8, FontWeight.Bold, StudyColors.Deep))
                                }
                                Text("···", modifier = Modifier.padding(start = 8.dp), style = studyText(10, FontWeight.Bold, StudyColors.Soft))
                            }
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(StudyColors.RedSoft).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = StudyColors.Red, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("恢复数据将覆盖本地数据", style = studyText(10, FontWeight.Bold, StudyColors.Red))
                        Text("恢复后，当前设备中的学习数据将被备份中的数据替换，此操作无法撤销。", style = studyText(8, FontWeight.Normal, StudyColors.Soft))
                    }
                    Surface(onClick = {
                        val latest = records.firstOrNull()
                        if (latest == null) {
                            Toast.makeText(context, "请先创建一份备份", Toast.LENGTH_SHORT).show()
                        } else {
                            confirmRestore = latest
                        }
                    }, shape = RoundedCornerShape(10.dp), color = StudyColors.Red) {
                        Text("恢复", modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = studyText(9, FontWeight.Bold, Color.White))
                    }
                }
            }
            status?.let { text ->
                item {
                    Text(
                        text,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        style = studyText(9, FontWeight.Medium, if (text.contains("失败")) StudyColors.Red else StudyColors.Green),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
    }
    if (showFrequency) {
        AlertDialog(
            onDismissRequest = { showFrequency = false },
            title = { Text("自动备份频率", style = studyText(16, FontWeight.Bold, StudyColors.Ink)) },
            text = {
                Column {
                    listOf("每天", "每 3 天", "每周").forEach { option ->
                        Row(modifier = Modifier.fillMaxWidth().clickable {
                            frequency = option
                            store.setBackupFrequency(option)
                            showFrequency = false
                        }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(option, style = studyText(11, FontWeight.Normal, StudyColors.Ink))
                            Spacer(Modifier.weight(1f))
                            if (frequency == option) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StudyColors.Blue, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFrequency = false }) { Text("关闭") } },
        )
    }
    confirmRestore?.let { record ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text("恢复备份？", style = studyText(16, FontWeight.Bold, StudyColors.Ink)) },
            text = { Text("将使用 ${record.timeLabel} 的备份覆盖当前本地学习数据，此操作无法撤销。", style = studyText(10, FontWeight.Normal, StudyColors.Soft)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = null
                    busy = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { store.restore(record) }
                        busy = false
                        status = result.getOrElse { "恢复失败：${it.message}" }
                    }
                }) { Text("确认恢复") }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text("取消") } },
        )
    }
    confirmExternal?.let { payload ->
        AlertDialog(
            onDismissRequest = { confirmExternal = null },
            title = { Text("从文件恢复？", style = studyText(16, FontWeight.Bold, StudyColors.Ink)) },
            text = { Text("当前本地学习数据将被所选备份替换，此操作无法撤销。", style = studyText(10, FontWeight.Normal, StudyColors.Soft)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmExternal = null
                    busy = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { com.poxiao.app.ui.restoreLocalBackupPayload(context, payload) }
                        }
                        busy = false
                        status = result.getOrElse { "恢复失败：${it.message}" }
                    }
                }) { Text("确认恢复") }
            },
            dismissButton = { TextButton(onClick = { confirmExternal = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun SettingsPrivacyScreen(
    store: CampusSettingsStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var showPrivacy by remember { mutableStateOf(false) }
    var showUsage by remember { mutableStateOf(false) }
    var showClear by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull().orEmpty().ifBlank { "1.0.0" }
    }
    val notificationGranted = if (Build.VERSION.SDK_INT >= 33) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
    val calendarGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    val openAppSettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
            )
        }
        Unit
    }
    Column(modifier = Modifier.fillMaxSize().background(StudyColors.Bg)) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                SettingsHeader(
                    title = "隐私与权限",
                    subtitle = "你的数据，由你决定",
                    onBack = onBack,
                    height = 165.dp,
                ) {
                    Spacer(Modifier.weight(1f))
                }
            }
            item {
                SettingsGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                    PermissionRow(Icons.Rounded.Notifications, StudyColors.Purple, "通知权限", "管理应用的通知权限", if (notificationGranted) "已授权" else "去授权", notificationGranted, openAppSettings)
                    PermissionRow(Icons.Rounded.CalendarMonth, StudyColors.Blue, "日历权限", "管理日程访问权限", if (calendarGranted) "已授权" else "去授权", calendarGranted, openAppSettings)
                    PermissionRow(Icons.Rounded.Folder, StudyColors.Green, "存储与导出权限", "管理文件读写与数据导出权限", "按需使用", true, openAppSettings)
                }
            }
            item {
                SettingsGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SettingsRow(Icons.Rounded.Description, StudyColors.Orange, "数据使用说明", "了解我们如何收集和使用数据", { showUsage = true })
                    SettingsRow(Icons.Rounded.Lock, StudyColors.Purple, "隐私政策", "查看完整的隐私政策", { showPrivacy = true })
                }
            }
            item {
                SettingsGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SettingsRow(Icons.Rounded.Delete, StudyColors.Red, "清除本地数据", "清除应用缓存及本地数据", { showClear = true })
                }
            }
            item {
                SettingsGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SettingsRow(Icons.Rounded.Info, StudyColors.Blue, "版本信息", "当前版本 V$version", { showAbout = true })
                    SettingsRow(Icons.Rounded.Settings, StudyColors.Soft, "其他权限设置", "管理更多系统权限", openAppSettings)
                }
            }
            status?.let { text ->
                item {
                    Text(text, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), style = studyText(9, FontWeight.Medium, StudyColors.Green), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
    if (showUsage) {
        InfoDialog("数据使用说明", "南工破晓只在本地保存你的学习计划、专注记录、课程笔记和错题数据，用于生成学习日报、学习数据与复习建议。应用不会把个人学习数据上传到第三方；导出和备份由你主动触发。", { showUsage = false })
    }
    if (showPrivacy) {
        InfoDialog("隐私政策", "我们遵循最小必要原则：不收集与服务无关的个人信息；不向第三方出售数据；你可以随时导出、备份或清除本地数据。班级排行仅展示昵称，不展示学号与联系方式。", { showPrivacy = false })
    }
    if (showAbout) {
        InfoDialog("版本信息", "南工破晓 V$version\n把真题排进每一天的复习。", { showAbout = false })
    }
    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            title = { Text("清除本地数据？", style = studyText(16, FontWeight.Bold, StudyColors.Ink)) },
            text = { Text("将清除本地偏好与缓存，备份记录会保留，便于之后恢复。此操作无法撤销。", style = studyText(10, FontWeight.Normal, StudyColors.Soft)) },
            confirmButton = {
                TextButton(onClick = {
                    showClear = false
                    status = store.clearLocalData()
                }) { Text("确认清除", color = StudyColors.Red) }
            },
            dismissButton = { TextButton(onClick = { showClear = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun SettingsHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    height: androidx.compose.ui.unit.Dp,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {},
) {
    Box(modifier = Modifier.fillMaxWidth().height(height)) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.18f),
                    0.58f to Color.Transparent,
                    0.9f to StudyColors.Bg,
                    1f to StudyColors.Bg,
                ),
            ),
        )
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            Row(modifier = Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(onClick = onBack, shape = CircleShape, color = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(36.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = StudyColors.Ink, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Text(title, style = studyText(30, FontWeight.ExtraBold, Color(0xFF12233D)))
            Text(subtitle, style = studyText(10, FontWeight.Normal, Color(0xFF3E5A7D)))
            content()
        }
    }
}

@Composable
private fun SettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp), content = content)
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailingText: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(color.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = studyText(12, FontWeight.Bold, StudyColors.Ink))
            Text(subtitle, style = studyText(8, FontWeight.Normal, StudyColors.Soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailingText != null) {
            Text(trailingText, style = studyText(8, FontWeight.Normal, StudyColors.Soft))
            Spacer(Modifier.width(4.dp))
        }
        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    status: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(color.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = studyText(12, FontWeight.Bold, StudyColors.Ink))
            Text(subtitle, style = studyText(8, FontWeight.Normal, StudyColors.Soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            status,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (granted) StudyColors.GreenSoft else StudyColors.OrangeSoft).padding(horizontal = 8.dp, vertical = 4.dp),
            style = studyText(8, FontWeight.Bold, if (granted) StudyColors.Green else StudyColors.Orange),
        )
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = StudyColors.Soft, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun InfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = studyText(16, FontWeight.Bold, StudyColors.Ink)) },
        text = { Text(body, style = studyText(10, FontWeight.Normal, StudyColors.Soft)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("知道了") } },
    )
}

@Composable
private fun ProfileEditDialog(
    initial: SettingsProfile,
    onDismiss: () -> Unit,
    onSave: (SettingsProfile) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var school by remember { mutableStateOf(initial.school) }
    var major by remember { mutableStateOf(initial.major) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑个人信息", style = studyText(16, FontWeight.Bold, StudyColors.Ink)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(20) }, label = { Text("昵称") }, singleLine = true, shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = school, onValueChange = { school = it.take(30) }, label = { Text("学校") }, singleLine = true, shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = major, onValueChange = { major = it.take(30) }, label = { Text("专业") }, singleLine = true, shape = RoundedCornerShape(10.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(SettingsProfile(name.ifBlank { initial.name }, school.ifBlank { initial.school }, major.ifBlank { initial.major })) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024 * 1024 -> String.format(java.util.Locale.CHINA, "%.1f GB", bytes / 1024f / 1024f / 1024f)
        bytes >= 1024L * 1024 -> String.format(java.util.Locale.CHINA, "%.1f MB", bytes / 1024f / 1024f)
        else -> String.format(java.util.Locale.CHINA, "%d KB", (bytes / 1024).coerceAtLeast(0))
    }
}
