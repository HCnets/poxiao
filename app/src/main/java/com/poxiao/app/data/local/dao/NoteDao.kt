package com.poxiao.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.poxiao.app.data.local.entity.NoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity)

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("SELECT * FROM notes WHERE id = :noteId")
    suspend fun getNoteById(noteId: String): NoteEntity?

    @Query("SELECT * FROM notes WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    fun getAllActiveNotes(): Flow<List<NoteEntity>>

    /** B1: 非 Flow 版本，供 CourseNoteStore 同步调用 */
    @Query("SELECT * FROM notes WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    suspend fun getAllActiveNotesList(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE isDeleted = 0 AND (title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%') ORDER BY updatedAt DESC")
    fun searchActiveNotes(query: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isDeleted = 0 AND courseName = :courseName ORDER BY updatedAt DESC")
    fun getNotesByCourse(courseName: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isPinned = 1 ORDER BY updatedAt DESC")
    fun getPinnedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isStarred = 1 ORDER BY updatedAt DESC")
    fun getStarredNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isArchived = 1 ORDER BY updatedAt DESC")
    fun getArchivedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isDeleted = 1 ORDER BY updatedAt DESC")
    fun getDeletedNotes(): Flow<List<NoteEntity>>

    @Query("UPDATE notes SET isDeleted = 1, updatedAt = :now WHERE id = :noteId")
    suspend fun softDeleteNote(noteId: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET isDeleted = 0, updatedAt = :now WHERE id = :noteId")
    suspend fun restoreNote(noteId: String, now: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM notes WHERE isDeleted = 0")
    suspend fun getActiveNoteCount(): Int

    /** B1: 清空活跃笔记（用于 saveNotes 全量替换时先清理旧数据） */
    @Query("DELETE FROM notes WHERE isDeleted = 0")
    suspend fun deleteAllActiveNotes()

    // ── v1.31.0 Forge B2: 基础笔记管理 ──

    @Query("UPDATE notes SET isPinned = :pinned, updatedAt = :now WHERE id = :noteId")
    suspend fun setPinned(noteId: String, pinned: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET isStarred = :starred, updatedAt = :now WHERE id = :noteId")
    suspend fun setStarred(noteId: String, starred: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET isArchived = :archived, updatedAt = :now WHERE id = :noteId")
    suspend fun setArchived(noteId: String, archived: Boolean, now: Long = System.currentTimeMillis())

    // ── v1.31.0 Forge B2-FIX-01: 全量笔记操作 ──

    /** 读取全部笔记（含已删除），供回收站跨会话可见 */
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    suspend fun getAllNotesList(): List<NoteEntity>

    /** 清空全部笔记（saveNotes 全量替换用） */
    @Query("DELETE FROM notes")
    suspend fun deleteAllNotes()
}
