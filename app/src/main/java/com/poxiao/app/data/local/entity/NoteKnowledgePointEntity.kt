package com.poxiao.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 笔记知识点提取结果。
 *
 * 从笔记正文、附件解析文本中提取的知识点单元。
 * priority 取值：high / medium / low。
 * difficulty 取值：1-5。
 * sourceTextPath 为知识来源文本片段文件路径。
 */
@Entity(
    tableName = "note_knowledge_points",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["noteId"])],
)
data class NoteKnowledgePointEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val attachmentId: String? = null,
    val title: String,
    val summary: String = "",
    val sourceTextPath: String? = null,
    val priority: String = "medium",
    val difficulty: Int = 3,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
