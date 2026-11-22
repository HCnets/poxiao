package com.poxiao.app.zhijing.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 计划项 v2 实体（新增表，不动既有 zj_plan）。
 *
 * 与 [PlanItemEntity] 并存，供 D3 动态重排使用：
 * 带真实时间片、锁定、来源、稳定 id 和 originDate。
 */
@Entity(
    tableName = "zj_plan_v2",
    indices = [
        Index(value = ["targetId", "planDateEpochDay"]),
        Index(value = ["planDateEpochDay"]),
        Index("sourceId"),
        Index("locked"),
        Index("status"),
    ],
)
data class PlanItemV2Entity(
    @PrimaryKey val id: String,
    val targetId: String,
    val sourceId: String,
    val planDateEpochDay: Long,
    val startMinute: Int,
    val endMinute: Int,
    val locked: Boolean,
    val sourceType: String,
    val originDateEpochDay: Long,
    val sortKey: Long,
    val courseName: String,
    val kind: String,
    val status: String,
    val reason: String,
    val priority: Double,
)

/**
 * 拖拽/移动审计实体。
 *
 * [rowId] 自增只用于 DAO 级撤销与清理；领域层用
 * targetId + sourceId + sequence 定位。
 */
@Entity(
    tableName = "zj_plan_overrides",
    indices = [
        Index(value = ["targetId", "sourceId"]),
        Index("undoneAt"),
        Index("sequence"),
    ],
)
data class PlanOverrideEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0L,
    val targetId: String,
    val sourceId: String,
    val fromDateEpochDay: Long,
    val toDateEpochDay: Long,
    val fromStartMinute: Int,
    val toStartMinute: Int,
    val sequence: Long,
    val undoneAt: Long?,
)
