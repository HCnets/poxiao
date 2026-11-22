package com.poxiao.app.zhijing.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 真题库实体（D2）。
 *
 * 约定：
 * - 表名统一 pap_ 前缀，避免与 zj_ 前缀的学习引擎表混淆；
 * - 枚举、列表、坐标框一律以 String 存储，减少 TypeConverter 与迁移成本；
 * - paperId 外键全部 ON DELETE CASCADE：删卷即删题，避免孤儿行；
 * - 题目在卷内全局编号，唯一索引 (paperId, number)；
 * - 试卷 fileHash 唯一，保证同一份文本重复导入是幂等的。
 */

@Entity(
    tableName = "pap_papers",
    indices = [
        Index(value = ["fileHash"], unique = true),
        Index("courseName"),
        Index("year"),
        Index("parseStatus"),
        Index("createdAt"),
    ],
)
data class PaperEntity(
    @PrimaryKey val id: String,
    val title: String,
    val courseName: String,
    val year: Int?,
    val examType: String,
    val sourceType: String,
    val license: String,
    val sourceUrl: String,
    val fileHash: String?,
    val parseStatus: String,
    val parseError: String?,
    val parserVersion: String,
    val assetPath: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "pap_questions",
    foreignKeys = [
        ForeignKey(
            entity = PaperEntity::class,
            parentColumns = ["id"],
            childColumns = ["paperId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["paperId", "number"], unique = true),
        Index("type"),
        Index("reviewStatus"),
        Index("duplicateOf"),
        Index("cardId"),
    ],
)
data class PaperQuestionEntity(
    @PrimaryKey val id: String,
    val paperId: String,
    /** 卷内全局序号（1..N），唯一。 */
    val number: Int,
    /** 原卷题号（每个题型段落通常从 1 开始）。 */
    val originalNumber: Int,
    val type: String,
    val stem: String,
    val optionsJson: String,
    val answer: String,
    val acceptedAnswersJson: String,
    val blankCount: Int,
    val explanation: String,
    val score: Double,
    val section: String,
    val reviewStatus: String,
    val gradingMode: String,
    val parseWarningsJson: String,
    val cardId: String?,
    val page: Int?,
    val bboxJson: String?,
    val verified: Boolean,
    val duplicateOf: String?,
    val difficulty: Int,
    val createdAt: Long,
)

@Entity(
    tableName = "pap_tags",
    indices = [
        Index(value = ["courseName", "name"], unique = true),
        Index("courseName"),
        Index("chapter"),
    ],
)
data class KnowledgeTagEntity(
    @PrimaryKey val id: String,
    val courseName: String,
    val chapter: String,
    val name: String,
    val aliasesJson: String,
    val weight: Double,
    val syllabusRef: String,
    val createdAt: Long,
)

@Entity(
    tableName = "pap_tag_cards",
    primaryKeys = ["tagId", "cardId"],
    foreignKeys = [
        ForeignKey(
            entity = KnowledgeTagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("tagId"),
        Index("cardId"),
    ],
)
data class TagCardLinkEntity(
    val tagId: String,
    val cardId: String,
    val weight: Double,
    val mastery: Double?,
)

@Entity(
    tableName = "pap_question_tags",
    primaryKeys = ["questionId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = PaperQuestionEntity::class,
            parentColumns = ["id"],
            childColumns = ["questionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = KnowledgeTagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("questionId"),
        Index("tagId"),
    ],
)
data class QuestionTagEntity(
    val questionId: String,
    val tagId: String,
    val confidence: Double,
    val source: String,
)

@Entity(
    tableName = "pap_mock_papers",
    indices = [
        Index("courseName"),
        Index("createdAt"),
    ],
)
data class MockPaperEntity(
    @PrimaryKey val id: String,
    val title: String,
    val courseName: String,
    val questionIdsJson: String,
    val totalScore: Double,
    val durationMinutes: Int,
    val seed: Long,
    val createdAt: Long,
)

@Entity(
    tableName = "pap_mock_attempts",
    foreignKeys = [
        ForeignKey(
            entity = MockPaperEntity::class,
            parentColumns = ["id"],
            childColumns = ["mockPaperId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("mockPaperId"),
        Index("startedAt"),
    ],
)
data class MockAttemptEntity(
    @PrimaryKey val id: String,
    val mockPaperId: String,
    val startedAt: Long,
    val submittedAt: Long?,
    val objectiveScore: Double,
    val totalScore: Double,
    val manualPending: Int,
)

@Entity(
    tableName = "pap_mock_answers",
    foreignKeys = [
        ForeignKey(
            entity = MockAttemptEntity::class,
            parentColumns = ["id"],
            childColumns = ["attemptId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PaperQuestionEntity::class,
            parentColumns = ["id"],
            childColumns = ["questionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["attemptId", "questionId"], unique = true),
        Index("questionId"),
    ],
)
data class MockAnswerEntity(
    @PrimaryKey val id: String,
    val attemptId: String,
    val questionId: String,
    val userAnswer: String,
    val awardedScore: Double,
    val correct: Boolean?,
    val gradingMode: String,
    val answeredAt: Long,
)

@Entity(
    tableName = "pap_import_jobs",
    indices = [
        Index("fileHash"),
        Index("paperId"),
        Index("status"),
        Index("createdAt"),
    ],
)
data class ImportJobEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val sourcePath: String,
    val fileHash: String,
    val parserVersion: String,
    val status: String,
    val paperId: String?,
    val questionCount: Int,
    val message: String,
    val createdAt: Long,
    val finishedAt: Long?,
)

/** 题目 + 考点名的联表投影，供标注回显使用。 */
data class QuestionTagRow(
    val questionId: String,
    val tagId: String,
    val tagName: String,
    val confidence: Double,
)
