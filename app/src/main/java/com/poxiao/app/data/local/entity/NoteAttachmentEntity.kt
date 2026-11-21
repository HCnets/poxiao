package com.poxiao.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 笔记附件元数据。
 *
 * relativePath 相对于 filesDir/course_note_assets/。
 * parseStatus 标记附件文本解析状态（pending / completed / failed）。
 * parsedTextPath 为解析后的纯文本文件路径（用于知识点提取和全文搜索）。
 */
@Entity(
    tableName = "note_attachments",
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
data class NoteAttachmentEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val displayName: String,
    val mimeType: String = "",
    val relativePath: String,
    val sizeBytes: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val parseStatus: String = "pending",
    val parsedTextPath: String? = null,
)
