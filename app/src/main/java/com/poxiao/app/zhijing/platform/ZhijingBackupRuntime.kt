package com.poxiao.app.zhijing.platform

import android.content.Context
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
import com.poxiao.app.zhijing.platform.backup.RoomZhijingBackupDataSource
import com.poxiao.app.zhijing.platform.backup.ZhijingBackupService

/**
 * D7 备份能力的唯一装配入口。
 *
 * 不缓存单例：导出/恢复是低频操作，调用方按需创建即可，
 * 避免持有 Context 或与 `ZhijingRuntime.reset()` 的生命周期互相干扰。
 *
 * 集成示例（UI / WorkManager / 设置页）：
 * ```
 * val service = ZhijingBackupRuntime.create(context)
 * val file = File(context.getExternalFilesDir(null), service.defaultFileName())
 * service.exportTo(file)
 * ```
 */
object ZhijingBackupRuntime {

    fun create(context: Context): ZhijingBackupService {
        val db = ZhijingDatabase.get(context.applicationContext)
        return ZhijingBackupService(
            dataSource = RoomZhijingBackupDataSource(db),
        )
    }

    /** 数据库名；运维脚本/文档用它定位文件，不要硬编码字符串。 */
    val databaseName: String get() = ZhijingDatabase.NAME
}
