package com.poxiao.app.zhijing.data

import android.content.Context
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
import com.poxiao.app.zhijing.data.local.dao.RoomReviewLogStore
import com.poxiao.app.zhijing.data.repository.RoomPaperRepository
import com.poxiao.app.zhijing.data.repository.RoomZhijingRepository
import com.poxiao.app.zhijing.domain.service.ExamWeightSyncService
import com.poxiao.app.zhijing.domain.service.ZhijingService

/**
 * 日课运行时的单例装配点。
 *
 * 这里只做装配，不做业务：
 * - Room 数据库（独立 zhijing.db）
 * - RoomZhijingRepository
 * - ZhijingService（领域算法）
 *
 * 测试/迁移脚本可调用 [reset] 释放单例。
 */
object ZhijingRuntime {

    @Volatile
    private var service: ZhijingService? = null

    fun service(context: Context): ZhijingService {
        return service ?: synchronized(this) {
            service ?: run {
                val db = ZhijingDatabase.get(context.applicationContext)
                ZhijingService(
                    repo = RoomZhijingRepository(db),
                    reviewLogStore = RoomReviewLogStore(db.reviewLogDao()),
                ).also { service = it }
            }
        }
    }

    fun reset() {
        synchronized(this) {
            service = null
            ZhijingDatabase.resetForTest()
        }
    }

    /** 真题 → 卡片权重的同步器；复用同一个数据库，不缓存，调用方在 IO 线程使用。 */
    fun examWeightSync(context: Context): ExamWeightSyncService {
        val db = ZhijingDatabase.get(context.applicationContext)
        return ExamWeightSyncService(
            zhijingRepo = RoomZhijingRepository(db),
            paperRepo = RoomPaperRepository(db.paperDao()),
        )
    }
}
