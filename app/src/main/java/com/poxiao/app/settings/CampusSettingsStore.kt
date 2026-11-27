package com.poxiao.app.settings

import android.content.Context
import android.os.Build
import com.poxiao.app.ui.LocalBackupPreferenceNames
import com.poxiao.app.ui.buildLocalBackupPayload
import com.poxiao.app.ui.restoreLocalBackupPayload
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class SettingsProfile(
    val name: String,
    val school: String,
    val major: String,
)

internal data class BackupRecord(
    val id: String,
    val file: File,
    val createdAt: Long,
    val sizeBytes: Long,
    val device: String,
) {
    val timeLabel: String
        get() = SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(createdAt))
    val sizeLabel: String
        get() = if (sizeBytes >= 1024 * 1024) {
            String.format(Locale.CHINA, "%.1f MB", sizeBytes / 1024f / 1024f)
        } else {
            String.format(Locale.CHINA, "%d KB", (sizeBytes / 1024).coerceAtLeast(1))
        }
}

/**
 * 设置/备份的本地存储。
 *
 * 备份文件写入应用私有目录，同时复用主应用的本地 SharedPreferences 备份协议；
 * 删除数据只清本地偏好与缓存，不清备份文件，避免误删最后一份可恢复数据。
 */
internal class CampusSettingsStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("campus_settings", Context.MODE_PRIVATE)
    private val backupDir = File(context.filesDir, "settings_backups").apply { mkdirs() }
    private val timeFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA)

    fun profile(): SettingsProfile = SettingsProfile(
        name = prefs.getString("profile_name", "南工小晨").orEmpty().ifBlank { "南工小晨" },
        school = prefs.getString("profile_school", "南京工业大学").orEmpty().ifBlank { "南京工业大学" },
        major = prefs.getString("profile_major", "计算机科学与技术").orEmpty().ifBlank { "计算机科学与技术" },
    )

    fun saveProfile(profile: SettingsProfile) {
        prefs.edit()
            .putString("profile_name", profile.name)
            .putString("profile_school", profile.school)
            .putString("profile_major", profile.major)
            .apply()
    }

    fun autoBackupEnabled(): Boolean = prefs.getBoolean("auto_backup", true)

    fun setAutoBackup(enabled: Boolean) {
        prefs.edit().putBoolean("auto_backup", enabled).apply()
    }

    fun backupFrequency(): String = prefs.getString("backup_frequency", "每天").orEmpty().ifBlank { "每天" }

    fun setBackupFrequency(value: String) {
        prefs.edit().putString("backup_frequency", value).apply()
    }

    fun records(): List<BackupRecord> {
        return backupDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                BackupRecord(
                    id = file.name,
                    file = file,
                    createdAt = file.lastModified(),
                    sizeBytes = file.length(),
                    device = "本机 · ${Build.MANUFACTURER} ${Build.MODEL}",
                )
            }
            .orEmpty()
    }

    fun lastBackup(): BackupRecord? = records().firstOrNull()

    fun createBackup(): Result<BackupRecord> = runCatching {
        val payload = buildLocalBackupPayload(context)
        val file = File(backupDir, "backup_${timeFormat.format(Date())}.json")
        file.writeText(payload, Charsets.UTF_8)
        BackupRecord(
            id = file.name,
            file = file,
            createdAt = file.lastModified(),
            sizeBytes = file.length(),
            device = "本机 · ${Build.MANUFACTURER} ${Build.MODEL}",
        )
    }

    fun restore(record: BackupRecord): Result<String> = runCatching {
        val raw = record.file.readText(Charsets.UTF_8)
        restoreLocalBackupPayload(context, raw)
    }

    fun exportPayload(): String = buildLocalBackupPayload(context)

    fun storageUsedBytes(): Long {
        val backups = backupDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val cache = runCatching { context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)
        return backups + cache
    }

    /** 清除本地偏好与缓存；备份文件保留，便于恢复。 */
    fun clearLocalData(): String {
        LocalBackupPreferenceNames.forEach { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().apply()
        }
        runCatching { context.cacheDir.deleteRecursively() }
        return "已清除本地偏好与缓存，备份记录已保留。"
    }
}
