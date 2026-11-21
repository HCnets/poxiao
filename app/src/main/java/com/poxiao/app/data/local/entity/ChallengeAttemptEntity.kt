package com.poxiao.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 闯关作答记录。
 *
 * weakKnowledgePointIdsJson: 薄弱知识点 ID 列表 JSON 数组字符串。
 * 用于后续错题复习和知识点强化建议。
 */
@Entity(
    tableName = "challenge_attempts",
    indices = [Index(value = ["levelId"])],
)
data class ChallengeAttemptEntity(
    @PrimaryKey val id: String,
    val levelId: String,
    val startedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val correctCount: Int = 0,
    val totalCount: Int = 0,
    val weakKnowledgePointIdsJson: String = "[]",
)
