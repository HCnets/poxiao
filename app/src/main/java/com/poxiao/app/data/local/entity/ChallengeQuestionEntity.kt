package com.poxiao.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 闯关题目。
 *
 * type 取值：single_choice / multiple_choice / fill_blank / true_false / essay。
 * optionsJson: JSON 数组字符串，如 ["A. 选项1", "B. 选项2"]。
 * answer: 标准答案。选择题为选项字母/字母组合；填空为文本；判断为 "true"/"false"。
 * acceptableAnswersJson: 可接受的答案列表 JSON 数组（用于填空题容错）。
 */
@Entity(
    tableName = "challenge_questions",
    foreignKeys = [
        ForeignKey(
            entity = ChallengeLevelEntity::class,
            parentColumns = ["id"],
            childColumns = ["levelId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["levelId"])],
)
data class ChallengeQuestionEntity(
    @PrimaryKey val id: String,
    val levelId: String,
    val sourceKnowledgePointId: String? = null,
    val type: String = "single_choice",
    val stem: String,
    val optionsJson: String = "[]",
    val answer: String,
    val acceptableAnswersJson: String = "[]",
    val explanation: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
