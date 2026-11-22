package com.poxiao.app.zhijing.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.poxiao.app.zhijing.data.local.entity.AnswerRecordEntity
import com.poxiao.app.zhijing.data.local.entity.AnswerStatsRow
import com.poxiao.app.zhijing.data.local.entity.ExamPointEntity
import com.poxiao.app.zhijing.data.local.entity.ExamTargetEntity
import com.poxiao.app.zhijing.data.local.entity.KnowledgeCardEntity
import com.poxiao.app.zhijing.data.local.entity.MemoryStateEntity
import com.poxiao.app.zhijing.data.local.entity.PlanItemEntity
import com.poxiao.app.zhijing.data.local.entity.QuestionEntity

@Dao
interface ZhijingCardDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cards: List<KnowledgeCardEntity>)

    @Query("SELECT * FROM zj_cards WHERE noteId = :noteId ORDER BY sourceStart")
    suspend fun forNote(noteId: String): List<KnowledgeCardEntity>

    @Query("SELECT * FROM zj_cards ORDER BY courseName, sourceStart")
    suspend fun all(): List<KnowledgeCardEntity>

    @Query("SELECT * FROM zj_cards WHERE id = :id LIMIT 1")
    suspend fun byId(id: String): KnowledgeCardEntity?

    @Query("SELECT id FROM zj_cards WHERE noteId = :noteId")
    suspend fun idsForNote(noteId: String): List<String>

    @Query("DELETE FROM zj_cards WHERE noteId = :noteId")
    suspend fun deleteForNote(noteId: String)

    @Query("DELETE FROM zj_cards WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM zj_cards")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM zj_cards")
    suspend fun count(): Int
}

@Dao
interface ZhijingQuestionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(questions: List<QuestionEntity>)

    @Query("SELECT * FROM zj_questions WHERE cardId = :cardId ORDER BY createdAt")
    suspend fun forCard(cardId: String): List<QuestionEntity>

    @Query("SELECT * FROM zj_questions WHERE id = :id LIMIT 1")
    suspend fun byId(id: String): QuestionEntity?

    @Query("DELETE FROM zj_questions WHERE cardId IN (:cardIds)")
    suspend fun deleteForCards(cardIds: List<String>)

    @Query("DELETE FROM zj_questions")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM zj_questions WHERE cardId = :cardId AND verified = 1")
    suspend fun verifiedCount(cardId: String): Int

    @Query("SELECT * FROM zj_questions ORDER BY cardId, createdAt")
    suspend fun allForExport(): List<QuestionEntity>
}

@Dao
interface ZhijingMemoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: MemoryStateEntity)

    @Query("SELECT * FROM zj_memory WHERE cardId = :cardId LIMIT 1")
    suspend fun byCard(cardId: String): MemoryStateEntity?

    @Query("SELECT * FROM zj_memory ORDER BY dueAt")
    suspend fun all(): List<MemoryStateEntity>

    @Query("SELECT * FROM zj_memory WHERE dueAt <= :now ORDER BY dueAt")
    suspend fun due(now: Long): List<MemoryStateEntity>

    @Query("DELETE FROM zj_memory WHERE cardId IN (:cardIds)")
    suspend fun deleteForCards(cardIds: List<String>)

    @Query("DELETE FROM zj_memory")
    suspend fun clear()
}

@Dao
interface ZhijingAnswerDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: AnswerRecordEntity)

    @Query(
        """
        SELECT COUNT(*) AS total,
               COALESCE(SUM(CASE WHEN correct = 1 THEN 1 ELSE 0 END), 0) AS correct,
               COALESCE(AVG(latencyMs), 0) AS avgLatencyMs,
               MAX(answeredAt) AS lastAnsweredAt
        FROM zj_answers WHERE cardId = :cardId
        """,
    )
    suspend fun stats(cardId: String): AnswerStatsRow

    @Query("SELECT * FROM zj_answers WHERE cardId = :cardId ORDER BY answeredAt DESC LIMIT :limit")
    suspend fun recent(cardId: String, limit: Int): List<AnswerRecordEntity>

    @Query("DELETE FROM zj_answers WHERE cardId IN (:cardIds)")
    suspend fun deleteForCards(cardIds: List<String>)

    @Query("SELECT * FROM zj_answers ORDER BY answeredAt")
    suspend fun allForExport(): List<AnswerRecordEntity>

    @Query("DELETE FROM zj_answers")
    suspend fun clear()
}

@Dao
interface ZhijingExamDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTarget(target: ExamTargetEntity)

    @Query("SELECT * FROM zj_exam_targets ORDER BY examDateEpochDay")
    suspend fun targets(): List<ExamTargetEntity>

    @Query("SELECT * FROM zj_exam_targets WHERE id = :id LIMIT 1")
    suspend fun target(id: String): ExamTargetEntity?

    @Query("DELETE FROM zj_exam_targets WHERE id = :id")
    suspend fun deleteTarget(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPoints(points: List<ExamPointEntity>)

    @Query("SELECT * FROM zj_exam_points WHERE examTargetId = :targetId ORDER BY year")
    suspend fun points(targetId: String): List<ExamPointEntity>

    @Query("DELETE FROM zj_exam_points WHERE examTargetId = :targetId")
    suspend fun deletePoints(targetId: String)

    @Query("DELETE FROM zj_exam_targets")
    suspend fun clearTargets()

    @Query("SELECT * FROM zj_exam_points ORDER BY examTargetId, year")
    suspend fun allPointsForExport(): List<ExamPointEntity>

    @Query("DELETE FROM zj_exam_points")
    suspend fun clearPoints()
}

@Dao
interface ZhijingPlanDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(items: List<PlanItemEntity>)

    @Query("DELETE FROM zj_plan WHERE planDateEpochDay IN (:days)")
    suspend fun deleteDays(days: List<Long>)

    @Query("DELETE FROM zj_plan WHERE cardId IN (:cardIds)")
    suspend fun deleteForCards(cardIds: List<String>)

    @Query("SELECT * FROM zj_plan WHERE planDateEpochDay = :day ORDER BY priority DESC, id")
    suspend fun forDay(day: Long): List<PlanItemEntity>

    @Query("SELECT * FROM zj_plan WHERE planDateEpochDay >= :day ORDER BY planDateEpochDay, priority DESC, id")
    suspend fun fromDay(day: Long): List<PlanItemEntity>

    @Query("UPDATE zj_plan SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)

    @Query("UPDATE zj_plan SET planDateEpochDay = :day WHERE id = :id")
    suspend fun updateDate(id: String, day: Long)

    @Query("SELECT * FROM zj_plan ORDER BY planDateEpochDay, priority DESC")
    suspend fun allForExport(): List<PlanItemEntity>

    @Query("DELETE FROM zj_plan")
    suspend fun clear()
}
