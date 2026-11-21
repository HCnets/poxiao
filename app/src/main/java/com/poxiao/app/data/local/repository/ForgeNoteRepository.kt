package com.poxiao.app.data.local.repository

import com.poxiao.app.data.local.dao.ChallengeDao
import com.poxiao.app.data.local.dao.NoteAttachmentDao
import com.poxiao.app.data.local.dao.NoteDao
import com.poxiao.app.data.local.entity.ChallengeAttemptEntity
import com.poxiao.app.data.local.entity.ChallengeLevelEntity
import com.poxiao.app.data.local.entity.ChallengeQuestionEntity
import com.poxiao.app.data.local.entity.ChallengeWrongQuestionEntity
import com.poxiao.app.data.local.entity.NoteAttachmentEntity
import com.poxiao.app.data.local.entity.NoteEntity
import kotlinx.coroutines.flow.Flow

/**
 * Forge 笔记闯关仓库 — 空壳封装。
 *
 * v1.31.0 Forge 批次 B0：
 * - 仅提供基础 CRUD 代理方法
 * - 不调用 CourseNoteStore
 * - 不做迁移
 * - 后续批次将在此添加缓存策略、离线队列、批量同步
 */
class ForgeNoteRepository(
    private val noteDao: NoteDao,
    private val noteAttachmentDao: NoteAttachmentDao,
    private val challengeDao: ChallengeDao,
) {

    // ── 笔记 ──

    suspend fun saveNote(note: NoteEntity) = noteDao.insertNote(note)
    suspend fun updateNote(note: NoteEntity) = noteDao.updateNote(note)
    suspend fun getNoteById(noteId: String) = noteDao.getNoteById(noteId)
    fun getAllActiveNotes(): Flow<List<NoteEntity>> = noteDao.getAllActiveNotes()
    /** B1: 非 Flow 版本，供 CourseNoteStore 同步调用 */
    suspend fun getAllActiveNotesList(): List<NoteEntity> = noteDao.getAllActiveNotesList()
    fun searchNotes(query: String): Flow<List<NoteEntity>> = noteDao.searchActiveNotes(query)
    fun getNotesByCourse(courseName: String): Flow<List<NoteEntity>> = noteDao.getNotesByCourse(courseName)
    fun getPinnedNotes(): Flow<List<NoteEntity>> = noteDao.getPinnedNotes()
    fun getStarredNotes(): Flow<List<NoteEntity>> = noteDao.getStarredNotes()
    fun getArchivedNotes(): Flow<List<NoteEntity>> = noteDao.getArchivedNotes()
    fun getDeletedNotes(): Flow<List<NoteEntity>> = noteDao.getDeletedNotes()
    suspend fun softDeleteNote(noteId: String) = noteDao.softDeleteNote(noteId)
    suspend fun restoreNote(noteId: String) = noteDao.restoreNote(noteId)
    /** B1: 清空活跃笔记 */
    suspend fun deleteAllActiveNotes() = noteDao.deleteAllActiveNotes()
    /** B2-FIX-01: 全量笔记查询 */
    suspend fun getAllNotesList(): List<NoteEntity> = noteDao.getAllNotesList()
    /** B2-FIX-01: 全量删除 */
    suspend fun deleteAllNotes() = noteDao.deleteAllNotes()

    // ── 附件 ──

    suspend fun saveAttachments(attachments: List<NoteAttachmentEntity>) =
        noteAttachmentDao.insertAttachments(attachments)
    fun getAttachmentsByNoteId(noteId: String): Flow<List<NoteAttachmentEntity>> =
        noteAttachmentDao.getAttachmentsByNoteId(noteId)
    /** B1: 非 Flow 版本 */
    suspend fun getAttachmentsByNoteIdList(noteId: String): List<NoteAttachmentEntity> =
        noteAttachmentDao.getAttachmentsByNoteIdList(noteId)
    suspend fun deleteAttachment(attachmentId: String) =
        noteAttachmentDao.deleteAttachmentById(attachmentId)
    /** B1: 按 noteId 删除附件 */
    suspend fun deleteAttachmentsByNoteId(noteId: String) =
        noteAttachmentDao.deleteAttachmentsByNoteId(noteId)

    // ── 闯关 ──

    suspend fun saveLevels(levels: List<ChallengeLevelEntity>) = challengeDao.insertLevels(levels)
    fun getLevelsByNoteId(noteId: String): Flow<List<ChallengeLevelEntity>> =
        challengeDao.getLevelsByNoteId(noteId)
    suspend fun updateLevelStatus(levelId: String, status: String, completedAt: Long? = null) =
        challengeDao.updateLevelStatus(levelId, status, completedAt)
    suspend fun saveQuestions(questions: List<ChallengeQuestionEntity>) =
        challengeDao.insertQuestions(questions)
    fun getQuestionsByLevelId(levelId: String): Flow<List<ChallengeQuestionEntity>> =
        challengeDao.getQuestionsByLevelId(levelId)
    suspend fun saveAttempt(attempt: ChallengeAttemptEntity) =
        challengeDao.insertAttempt(attempt)
    suspend fun saveWrongQuestion(wrongQuestion: ChallengeWrongQuestionEntity) =
        challengeDao.insertWrongQuestion(wrongQuestion)
    fun getWrongQuestionsByNoteId(noteId: String): Flow<List<ChallengeWrongQuestionEntity>> =
        challengeDao.getWrongQuestionsByNoteId(noteId)
    suspend fun resolveWrongQuestion(wrongQuestionId: String) =
        challengeDao.resolveWrongQuestion(wrongQuestionId)
}
