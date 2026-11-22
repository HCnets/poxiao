package com.poxiao.app.zhijing.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 只追加的复习日志表。
 *
 * 设计约束：
 * - 不设外键：卡被删除后日志仍需保留，用于审计与参数拟合；
 * - 枚举以 wireName 存 String，避免枚举顺序变化导致误读；
 * - 复合索引 (cardId, reviewedAt) 支撑单卡重放；
 * - 生产代码不提供 update / delete 单条，只允许整表 clear（测试/重置）。
 */
@Entity(
    tableName = "zj_review_logs",
    indices = [
        Index("cardId"),
        Index("reviewedAt"),
        Index(value = ["cardId", "reviewedAt"]),
        Index("schedulerVersion"),
    ],
)
data class ReviewLogEntity(
    @PrimaryKey val id: String,
    val cardId: String,
    val rating: Int,
    val stateBefore: String,
    val stabilityBefore: Double,
    val difficultyBefore: Double,
    val elapsedDays: Double,
    val scheduledDays: Int,
    val stateAfter: String,
    val stabilityAfter: Double,
    val difficultyAfter: Double,
    val schedulerVersion: String,
    val reviewedAt: Long,
    val latencyMs: Long,
    val sameDay: Boolean,
)
