package com.poxiao.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.poxiao.app.data.local.entity.NoteChallengeProgressEntity
import com.poxiao.app.data.local.entity.NoteChallengeQuestionEntity
import com.poxiao.app.data.local.entity.NoteChallengeSetEntity
import kotlinx.coroutines.flow.Flow

/**
 * B7 本地确定性闯关 DAO。
 * 与 B0 ChallengeDao（AI 闯关）共存，互不干扰。
 */
@Dao
interface NoteChallengeDao {

    // ── 闯关集 ──

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSet(set: NoteChallengeSetEntity)

    @Query("SELECT * FROM note_challenge_sets WHERE sourceNoteId = :noteId ORDER BY createdAt DESC")
    fun getSetsByNoteId(noteId: String): Flow<List<NoteChallengeSetEntity>>

    @Query("SELECT * FROM note_challenge_sets ORDER BY createdAt DESC")
    suspend fun getAllSets(): List<NoteChallengeSetEntity>

    @Query("SELECT * FROM note_challenge_sets WHERE id = :setId")
    suspend fun getSetById(setId: String): NoteChallengeSetEntity?

    @Query("SELECT COUNT(*) FROM note_challenge_sets WHERE sourceNoteId = :noteId")
    suspend fun getSetCountByNoteId(noteId: String): Int

    /** B8: 获取笔记最新的闯关集 */
    @Query("SELECT * FROM note_challenge_sets WHERE sourceNoteId = :noteId ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestSetByNoteId(noteId: String): NoteChallengeSetEntity?

    /** B9: 获取笔记的所有闯关集（suspend 版本） */
    @Query("SELECT * FROM note_challenge_sets WHERE sourceNoteId = :noteId ORDER BY createdAt DESC")
    suspend fun getSetsByNoteIdList(noteId: String): List<NoteChallengeSetEntity>

    // ── 题目 ──

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestions(questions: List<NoteChallengeQuestionEntity>)

    @Query("SELECT * FROM note_challenge_questions WHERE setId = :setId ORDER BY createdAt ASC")
    suspend fun getQuestionsBySetId(setId: String): List<NoteChallengeQuestionEntity>

    @Query("SELECT * FROM note_challenge_questions WHERE setId = :setId ORDER BY createdAt ASC")
    fun getQuestionsBySetIdFlow(setId: String): Flow<List<NoteChallengeQuestionEntity>>

    @Query("SELECT COUNT(*) FROM note_challenge_questions WHERE setId = :setId")
    suspend fun getQuestionCountBySetId(setId: String): Int

    // ── 答题进度 ──

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgress(progress: NoteChallengeProgressEntity)

    @Query("SELECT * FROM note_challenge_progress WHERE setId = :setId ORDER BY answeredAt ASC")
    suspend fun getProgressBySetId(setId: String): List<NoteChallengeProgressEntity>

    @Query("SELECT COUNT(*) FROM note_challenge_progress WHERE setId = :setId AND isCorrect = 1")
    suspend fun getCorrectCountBySetId(setId: String): Int

    @Query("SELECT COUNT(*) FROM note_challenge_progress WHERE setId = :setId")
    suspend fun getTotalProgressCountBySetId(setId: String): Int

    // ── v1.31.0 Forge B9: 统计查询 ──

    /** 获取某笔记下所有闯关集的进度（JOIN 查询） */
    @Query("""
        SELECT p.* FROM note_challenge_progress p
        INNER JOIN note_challenge_sets s ON p.setId = s.id
        WHERE s.sourceNoteId = :noteId
        ORDER BY p.answeredAt DESC
    """)
    suspend fun getProgressByNoteId(noteId: String): List<NoteChallengeProgressEntity>

    /** 获取所有闯关集（suspend 版本） */
    @Query("SELECT * FROM note_challenge_sets ORDER BY createdAt DESC")
    suspend fun getAllSetsList(): List<NoteChallengeSetEntity>

    /** 获取所有闯关集（limit 版本） */
    @Query("SELECT * FROM note_challenge_sets ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecentSets(limit: Int): List<NoteChallengeSetEntity>
}
