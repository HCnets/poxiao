package com.poxiao.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 笔记主表。
 *
 * v1.31.0 Forge 笔记闯关系统核心 Entity。
 * 支持软删除、归档、置顶、收藏。
 */
@Entity(
    tableName = "notes",
    indices = [
        Index(value = ["courseName"]),
        Index(value = ["updatedAt"]),
        Index(value = ["isDeleted"]),
        Index(value = ["isPinned"]),
        Index(value = ["isStarred"]),
        Index(value = ["isArchived"]),
    ],
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val groupId: String? = null,
    /** v1.31.0 Forge B3: 分组名称，与 NoteGroupEntity.name 对应 */
    val groupName: String = "",
    val courseName: String,
    val title: String,
    val content: String,
    val teacher: String = "",
    val classroom: String = "",
    val courseLabel: String = "",
    val isPinned: Boolean = false,
    val isStarred: Boolean = false,
    val isArchived: Boolean = false,
    val isDeleted: Boolean = false,
    /** v1.31.0 Forge B1-FIX-01: tags JSON 数组字符串，B2 可拆为独立标签表 */
    val tagsJson: String = "[]",
    /** v1.31.0 Forge B1-FIX-01: knowledgePoints JSON 数组字符串，B2 可拆为 NoteKnowledgePointEntity */
    val knowledgePointsJson: String = "[]",
    val createdAt: Long,
    val updatedAt: Long,
)
