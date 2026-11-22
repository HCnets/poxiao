package com.poxiao.app.zhijing.platform.backup

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 知径本地备份服务：导出 / 校验 / 恢复 / 删除。
 *
 * 边界：
 * - 只读写 `zhijing.db`（19 张表），不读不写主库 `AppDatabase`；
 * - 恢复是“全量替换”，不做按行合并，避免主键冲突与半新半旧状态；
 * - 所有 JSON 在进入数据库前完成语法、版本、重复 ID、真题库外键校验；
 * - 恢复本身由 [ZhijingBackupDataSource] 在单个数据库事务内执行。
 */
class ZhijingBackupService(
    private val dataSource: ZhijingBackupDataSource,
    private val clock: () -> Long = System::currentTimeMillis,
    private val appVersion: String = DEFAULT_APP_VERSION,
    private val zoneId: () -> ZoneId = ZoneId::systemDefault,
) {

    /** 读取当前数据库快照，不产生文件。 */
    suspend fun snapshot(): ZhijingBackupSnapshot = dataSource.snapshot()

    /** 生成版本化 JSON 文本。 */
    suspend fun exportJson(pretty: Boolean = true): String {
        val snapshot = dataSource.snapshot()
        return ZhijingBackupJson.encode(
            snapshot = snapshot,
            exportedAt = clock(),
            appVersion = appVersion,
            pretty = pretty,
        )
    }

    /**
     * 导出到 UTF-8 文件。
     *
     * 先写同目录临时文件，再原子替换目标，避免导出中断留下半个 JSON。
     */
    suspend fun exportTo(file: File): ZhijingExportResult {
        val snapshot = dataSource.snapshot()
        val exportedAt = clock()
        val json = ZhijingBackupJson.encode(
            snapshot = snapshot,
            exportedAt = exportedAt,
            appVersion = appVersion,
            pretty = true,
        )
        val target = file.absoluteFile
        val parent = target.parentFile ?: throw IllegalArgumentException("导出路径缺少父目录：$target")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IllegalStateException("无法创建导出目录：$parent")
        }
        val temp = File(parent, "${target.name}.tmp-${clock()}")
        try {
            temp.writeText(json, Charsets.UTF_8)
            moveReplacing(temp, target)
        } finally {
            if (temp.exists()) temp.delete()
        }
        val decoded = ZhijingBackupJson.decode(json)
        return ZhijingExportResult(
            file = target,
            bytes = json.toByteArray(Charsets.UTF_8).size.toLong(),
            summary = ZhijingBackupJson.summary(decoded),
        )
    }

    /** 只解析与校验，不写数据库；损坏、未来版本、重复 ID 都会抛出。 */
    suspend fun verifyBackup(json: String): ZhijingBackupSummary =
        ZhijingBackupJson.summary(ZhijingBackupJson.decode(json))

    /**
     * 全量恢复。
     *
     * 解码与校验全部在 [dataSource.replaceAll] 之前完成；
     * 因此 [ZhijingBackupException] 抛出时数据库未被修改。
     */
    suspend fun restore(json: String): ZhijingRestoreReport {
        val decoded = ZhijingBackupJson.decode(json)
        dataSource.replaceAll(decoded.snapshot)
        return ZhijingRestoreReport(
            schemaVersion = decoded.schemaVersion,
            exportedAt = decoded.exportedAt,
            replacedAll = true,
            counts = decoded.snapshot.counts,
        )
    }

    /** 从 UTF-8 文件恢复；读取失败抛 [java.io.IOException]，内容问题抛 [ZhijingBackupException]。 */
    suspend fun restoreFromFile(file: File): ZhijingRestoreReport =
        restore(file.readText(Charsets.UTF_8))

    /** 清空 19 张知径表；报告中的行数来自清空前快照。 */
    suspend fun deleteAll(): ZhijingDeleteReport {
        val before = dataSource.snapshot()
        dataSource.clearAll()
        return ZhijingDeleteReport(
            deletedRows = before.counts.total,
            deletedCounts = before.counts,
        )
    }

    /** 默认文件名：`zhijing-backup-20261122-093015.json`（设备本地时区）。 */
    fun defaultFileName(): String {
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
            .withZone(zoneId())
            .format(Instant.ofEpochMilli(clock()))
        return "zhijing-backup-$stamp.json"
    }

    private fun moveReplacing(source: File, target: File) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    companion object {
        /** 仅用于备份元信息，不代表构建系统注入的版本号。 */
        const val DEFAULT_APP_VERSION: String = "2.0.0"
    }
}
