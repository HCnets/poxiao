package com.poxiao.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 闯关答题进度 — B7 按题记录。
 *
 * 每次用户回答一道题记录一条。
 * isCorrect: 简单判分结果。
 */
@Entity(
    tableName = "note_challenge_progress",
    foreignKeys = [
        ForeignKey(
            entity = NoteChallengeSetEntity::class,
            parentColumns = ["id"],
            childColumns = ["setId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["setId"]), Index(value = ["questionId"])],
)
data class NoteChallengeProgressEntity(
    @PrimaryKey val id: String,
    val setId: String,
    val questionId: String,
    val answeredAt: Long = System.currentTimeMillis(),
    val userAnswer: String = "",
    val isCorrect: Boolean = false,
    val elapsedMs: Long = 0L,
)
