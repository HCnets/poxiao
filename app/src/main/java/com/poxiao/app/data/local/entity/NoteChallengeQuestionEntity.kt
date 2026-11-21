package com.poxiao.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 闯关题目 — B7 本地确定性生成版本。
 *
 * type 取值：fill_blank / reading / review / short_answer。
 * optionsJson: 选择题选项 JSON 数组（本批暂不使用，预留）。
 */
@Entity(
    tableName = "note_challenge_questions",
    foreignKeys = [
        ForeignKey(
            entity = NoteChallengeSetEntity::class,
            parentColumns = ["id"],
            childColumns = ["setId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["setId"]), Index(value = ["sourceNoteId"])],
)
data class NoteChallengeQuestionEntity(
    @PrimaryKey val id: String,
    val setId: String,
    val sourceNoteId: String,
    val type: String = "fill_blank",
    val stem: String,
    val answer: String,
    val optionsJson: String = "[]",
    val explanation: String = "",
    val difficulty: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
)
