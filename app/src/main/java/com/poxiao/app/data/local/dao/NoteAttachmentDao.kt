package com.poxiao.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.poxiao.app.data.local.entity.NoteAttachmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteAttachmentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachments(attachments: List<NoteAttachmentEntity>)

    @Query("SELECT * FROM note_attachments WHERE noteId = :noteId ORDER BY addedAt DESC")
    fun getAttachmentsByNoteId(noteId: String): Flow<List<NoteAttachmentEntity>>

    /** B1: 非 Flow 版本，供 CourseNoteStore 同步调用 */
    @Query("SELECT * FROM note_attachments WHERE noteId = :noteId ORDER BY addedAt DESC")
    suspend fun getAttachmentsByNoteIdList(noteId: String): List<NoteAttachmentEntity>

    @Query("DELETE FROM note_attachments WHERE id = :attachmentId")
    suspend fun deleteAttachmentById(attachmentId: String)

    /** B1: 按 noteId 删除附件（用于 saveNotes 全量替换） */
    @Query("DELETE FROM note_attachments WHERE noteId = :noteId")
    suspend fun deleteAttachmentsByNoteId(noteId: String)

    @Query("UPDATE note_attachments SET parseStatus = :status, parsedTextPath = :textPath WHERE id = :attachmentId")
    suspend fun markParseStatus(attachmentId: String, status: String, textPath: String? = null)
}
