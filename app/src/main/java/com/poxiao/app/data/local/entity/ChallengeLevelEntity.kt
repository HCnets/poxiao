package com.poxiao.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 闯关关卡。
 *
 * 每个关卡关联一条笔记及其知识点。
 * status 取值：locked / unlocked / in_progress / completed / failed。
 * contentPath 为 AI 生成的闯关内容文件路径。
 */
@Entity(
    tableName = "challenge_levels",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceNoteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["sourceNoteId"]),
        Index(value = ["status"]),
    ],
)
data class ChallengeLevelEntity(
    @PrimaryKey val id: String,
    val sourceNoteId: String,
    val title: String,
    val orderIndex: Int = 0,
    val priority: String = "medium",
    val status: String = "locked",
    val contentPath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
)
