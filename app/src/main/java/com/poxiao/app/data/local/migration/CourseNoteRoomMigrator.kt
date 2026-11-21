package com.poxiao.app.data.local.migration

import android.content.Context
import android.content.SharedPreferences
import com.poxiao.app.data.local.AppDatabase
import com.poxiao.app.data.local.dao.NoteAttachmentDao
import com.poxiao.app.data.local.dao.NoteDao
import com.poxiao.app.data.local.entity.NoteAttachmentEntity
import com.poxiao.app.data.local.entity.NoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONArray

/**
 * CourseNoteStore (SharedPreferences) → Room 一次性迁移。
 *
 * v1.31.0 Forge 批次 B1：
 * - 检查迁移标识 `room_migrated_v1`
 * - 从 SP notes_v1 读取 JSON 并转换为 NoteEntity / NoteAttachmentEntity
 * - 写入 Room
 * - 成功后设置标识
 * - 失败时保留旧 SP 数据不动
 *
 * 迁移阻塞在 IO 线程执行（runBlocking + Dispatchers.IO），
 * 因为调用方 loadNotes() 是同步函数。
 * 对于 < 100 条笔记的单次操作，耗时通常在 5-20ms 内。
 */
class CourseNoteRoomMigrator(
    private val prefs: SharedPreferences,
    private val noteDao: NoteDao,
    private val attachmentDao: NoteAttachmentDao,
) {
    companion object {
        private const val ROOM_MIGRATED_KEY = "room_migrated_v1"
    }

    /**
     * 检查是否已迁移。
     */
    fun isMigrated(): Boolean = prefs.getBoolean(ROOM_MIGRATED_KEY, false)

    /**
     * 尝试执行一次性迁移。
     * 如果已迁移或 SP 无数据，直接标记成功并返回。
     * 如果解析或写入失败，不设标识、不丢数据。
     *
     * @return true 表示迁移成功（或无需迁移），false 表示迁移失败
     */
    fun runOnce(rawJson: String): Boolean {
        if (isMigrated()) return true
        if (rawJson.isBlank()) {
            markDone()
            return true
        }
        // 先验证 JSON 合法性 — 非法 JSON 不标记完成
        val array = try {
            JSONArray(rawJson)
        } catch (_: Exception) {
            return false
        }
        if (array.length() == 0) {
            markDone()
            return true
        }
        val notes = parseNotesFromJson(array)
        if (notes.isEmpty()) {
            // 非空 JSON 数组但无有效条目 — 迁移失败，不标完成
            return false
        }
        val success = runBlocking(Dispatchers.IO) {
            try {
                notes.forEach { (courseNote, attachmentEntities) ->
                    noteDao.insertNote(courseNote)
                    if (attachmentEntities.isNotEmpty()) {
                        attachmentDao.insertAttachments(attachmentEntities)
                    }
                }
                true
            } catch (e: Exception) {
                false
            }
        }
        if (success) {
            markDone()
        }
        return success
    }

    // ── 内部方法 ──

    private fun markDone() {
        prefs.edit().putBoolean(ROOM_MIGRATED_KEY, true).apply()
    }

    /**
     * 解析 SP notes_v1 JSON → (NoteEntity, List<NoteAttachmentEntity>) 列表。
     * 解析逻辑与 CourseNoteStore.loadNotes() 保持一致。
     */
    private fun parseNotesFromJson(array: JSONArray): List<Pair<NoteEntity, List<NoteAttachmentEntity>>> {
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue

                // 解析 tags / knowledgePoints → JSON 数组字符串
                val tagsArray = item.optJSONArray("tags") ?: JSONArray()
                val tagsList = mutableListOf<String>()
                for (tagIndex in 0 until tagsArray.length()) {
                    val tag = tagsArray.optString(tagIndex)
                    if (tag.isNotBlank()) tagsList += tag
                }
                val pointsArray = item.optJSONArray("knowledgePoints") ?: JSONArray()
                val pointsList = mutableListOf<String>()
                for (pointIndex in 0 until pointsArray.length()) {
                    val point = pointsArray.optString(pointIndex)
                    if (point.isNotBlank()) pointsList += point
                }

                val attachmentsArray = item.optJSONArray("attachments") ?: JSONArray()
                val attachmentEntities = mutableListOf<NoteAttachmentEntity>()
                for (attIndex in 0 until attachmentsArray.length()) {
                    val attItem = attachmentsArray.optJSONObject(attIndex) ?: continue
                    val relativePath = attItem.optString("relativePath")
                    if (relativePath.isBlank()) continue
                    attachmentEntities += NoteAttachmentEntity(
                        id = attItem.optString("id"),
                        noteId = item.optString("id"),
                        displayName = attItem.optString("displayName").ifBlank { "附件" },
                        mimeType = attItem.optString("mimeType"),
                        relativePath = relativePath,
                        sizeBytes = attItem.optLong("sizeBytes"),
                        addedAt = attItem.optLong("addedAt"),
                        parseStatus = "not_parsed",
                        parsedTextPath = null,
                    )
                }

                val noteEntity = NoteEntity(
                    id = item.optString("id"),
                    groupId = null,
                    courseName = item.optString("courseName"),
                    title = item.optString("title"),
                    content = item.optString("content"),
                    teacher = item.optString("teacher"),
                    classroom = item.optString("classroom"),
                    courseLabel = item.optString("courseLabel"),
                    isPinned = false,
                    isStarred = false,
                    isArchived = false,
                    isDeleted = false,
                    tagsJson = tagsList.distinct().let { JSONArray(it).toString() },
                    knowledgePointsJson = pointsList.distinct().let { JSONArray(it).toString() },
                    createdAt = item.optLong("createdAt"),
                    updatedAt = item.optLong("updatedAt"),
                )
                add(noteEntity to attachmentEntities)
            }
        }
    }

}

/**
 * 便捷工厂，从 Context 创建 CourseNoteRoomMigrator 实例。
 */
fun createCourseNoteRoomMigrator(context: Context): CourseNoteRoomMigrator {
    val appContext = context.applicationContext
    val prefs = appContext.getSharedPreferences("course_notes", Context.MODE_PRIVATE)
    val db = AppDatabase.getInstance(appContext)
    return CourseNoteRoomMigrator(prefs, db.noteDao(), db.noteAttachmentDao())
}
