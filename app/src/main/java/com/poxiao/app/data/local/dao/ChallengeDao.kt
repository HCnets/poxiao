package com.poxiao.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.poxiao.app.data.local.entity.ChallengeAttemptEntity
import com.poxiao.app.data.local.entity.ChallengeLevelEntity
import com.poxiao.app.data.local.entity.ChallengeQuestionEntity
import com.poxiao.app.data.local.entity.ChallengeWrongQuestionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChallengeDao {

    // ── 关卡 ──

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLevels(levels: List<ChallengeLevelEntity>)

    @Query("SELECT * FROM challenge_levels WHERE sourceNoteId = :noteId ORDER BY orderIndex ASC")
    fun getLevelsByNoteId(noteId: String): Flow<List<ChallengeLevelEntity>>

    @Query("UPDATE challenge_levels SET status = :status, completedAt = :completedAt WHERE id = :levelId")
    suspend fun updateLevelStatus(levelId: String, status: String, completedAt: Long? = null)

    // ── 题目 ──

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestions(questions: List<ChallengeQuestionEntity>)

    @Query("SELECT * FROM challenge_questions WHERE levelId = :levelId ORDER BY createdAt ASC")
    fun getQuestionsByLevelId(levelId: String): Flow<List<ChallengeQuestionEntity>>

    @Query("SELECT * FROM challenge_questions WHERE id = :questionId LIMIT 1")
    suspend fun getQuestionById(questionId: String): ChallengeQuestionEntity?

    // ── 作答记录 ──

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: ChallengeAttemptEntity)

    // ── 错题 ──

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWrongQuestion(wrongQuestion: ChallengeWrongQuestionEntity)

    @Query("SELECT * FROM challenge_wrong_questions WHERE noteId = :noteId ORDER BY createdAt DESC")
    fun getWrongQuestionsByNoteId(noteId: String): Flow<List<ChallengeWrongQuestionEntity>>

    @Query("SELECT * FROM challenge_wrong_questions ORDER BY createdAt DESC")
    suspend fun getAllWrongQuestions(): List<ChallengeWrongQuestionEntity>

    @Query("UPDATE challenge_wrong_questions SET resolved = 1 WHERE id = :wrongQuestionId")
    suspend fun resolveWrongQuestion(wrongQuestionId: String)

    @Query("SELECT COUNT(*) FROM challenge_wrong_questions WHERE noteId = :noteId AND resolved = 0")
    suspend fun getUnresolvedWrongQuestionCount(noteId: String): Int
}
