package com.poxiao.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 闯关错题记录。
 *
 * 记录用户答错的题目，用于薄弱知识点分析和错题重练。
 * resolved 标记是否已解决（错题重练答对后标记为 true）。
 */
@Entity(
    tableName = "challenge_wrong_questions",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["noteId"]),
        Index(value = ["resolved"]),
    ],
)
data class ChallengeWrongQuestionEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val levelId: String,
    val questionId: String,
    val userAnswer: String,
    val correctAnswer: String,
    val explanation: String = "",
    val sourceKnowledgePointId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val resolved: Boolean = false,
)
