package com.poxiao.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 笔记闯关集 — B7 本地确定性生成版本。
 *
 * 一个闯关集对应一条笔记的一次生成结果。
 * 不替代 B0 ChallengeLevelEntity（AI 闯关），两者共存。
 */
@Entity(
    tableName = "note_challenge_sets",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceNoteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["sourceNoteId"])],
)
data class NoteChallengeSetEntity(
    @PrimaryKey val id: String,
    val sourceNoteId: String,
    val title: String,
    val courseName: String = "",
    val questionCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
