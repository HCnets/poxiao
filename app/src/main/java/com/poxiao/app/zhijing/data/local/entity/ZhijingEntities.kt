package com.poxiao.app.zhijing.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 知径独立数据库的实体。
 *
 * 为什么单独一个库：
 * - 主库 AppDatabase 已有 v3 + 多次迁移，动它风险高；
 * - 知径是一个 bounded context（学习引擎），独立库便于未来抽成 :core-memory；
 * - 通过 noteId 软关联主库笔记，不建跨库外键，避免迁移耦合。
 *
 * 所有枚举以 String 存储，所有日期以 epochDay（Long）存储，所有时间以 epoch millis 存储，
 * 这样导出 JSON、跨版本迁移、未来换 SQLDelight 都不需要 TypeConverter。
 */

@Entity(
    tableName = "zj_cards",
    indices = [Index("noteId"), Index("courseName"), Index("createdAt")],
)
data class KnowledgeCardEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val courseName: String,
    val chapter: String?,
    val title: String,
    val summary: String,
    val sourceExcerpt: String,
    val sourceStart: Int,
    val sourceEnd: Int,
    val importance: Int,
    val difficulty: Int,
    val tagsJson: String,
    val createdAt: Long,
)

@Entity(
    tableName = "zj_questions",
    indices = [Index("cardId"), Index("type"), Index("verified")],
)
data class QuestionEntity(
    @PrimaryKey val id: String,
    val cardId: String,
    val type: String,
    val stem: String,
    val answer: String,
    val optionsJson: String,
    val explanation: String,
    val sourceExcerpt: String,
    val difficulty: Int,
    val verified: Boolean,
    val generator: String,
    val createdAt: Long,
)

@Entity(
    tableName = "zj_memory",
    indices = [Index(value = ["dueAt"]), Index("mastery")],
)
data class MemoryStateEntity(
    @PrimaryKey val cardId: String,
    val stability: Double,
    val difficulty: Double,
    val dueAt: Long,
    val lastReviewAt: Long?,
    val reps: Int,
    val lapses: Int,
    val mastery: Double,
    val updatedAt: Long,
)

@Entity(
    tableName = "zj_exam_targets",
    indices = [Index("examDateEpochDay"), Index("courseName")],
)
data class ExamTargetEntity(
    @PrimaryKey val id: String,
    val title: String,
    val courseName: String,
    val examDateEpochDay: Long,
    val dailyMinutes: Int,
    val sourceEventId: String?,
    val createdAt: Long,
)

@Entity(
    tableName = "zj_exam_points",
    indices = [Index("examTargetId"), Index("cardId"), Index("year")],
)
data class ExamPointEntity(
    @PrimaryKey val id: String,
    val examTargetId: String,
    val year: Int,
    val courseName: String,
    val cardId: String?,
    val weight: Double,
    val sourceType: String,
    val sourceRef: String,
)

@Entity(
    tableName = "zj_answers",
    indices = [Index("cardId"), Index("questionId"), Index(value = ["answeredAt"])],
)
data class AnswerRecordEntity(
    @PrimaryKey val id: String,
    val questionId: String,
    val cardId: String,
    val grade: Int,
    val correct: Boolean,
    val latencyMs: Long,
    val answeredAt: Long,
)

@Entity(
    tableName = "zj_plan",
    indices = [Index("planDateEpochDay"), Index("cardId"), Index("status")],
)
data class PlanItemEntity(
    @PrimaryKey val id: String,
    val planDateEpochDay: Long,
    val cardId: String,
    val questionId: String?,
    val kind: String,
    val minutes: Int,
    val priority: Double,
    val reason: String,
    val status: String,
)

/** 作答统计投影，避免四次查询。 */
data class AnswerStatsRow(
    val total: Int,
    val correct: Int,
    val avgLatencyMs: Double,
    val lastAnsweredAt: Long?,
)
