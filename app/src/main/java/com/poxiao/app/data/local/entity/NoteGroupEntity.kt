package com.poxiao.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 笔记分组 / 课程分组。
 *
 * type 取值：course（课程组）、manual（手动分组）、challenge（闯关组）。
 * courseName 非空时关联到教务课表课程。
 */
@Entity(
    tableName = "note_groups",
    indices = [Index(value = ["courseName"])],
)
data class NoteGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String = "manual",
    val courseName: String? = null,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
