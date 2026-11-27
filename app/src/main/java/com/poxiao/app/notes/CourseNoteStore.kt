package com.poxiao.app.notes

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.poxiao.app.ui.ActionPill
import com.poxiao.app.ui.LiquidGlassCard
import com.poxiao.app.ui.theme.PoxiaoThemeState

// ── v1.31.0 Forge B1: Room 迁移兼容 ──
import com.poxiao.app.data.local.AppDatabase
import com.poxiao.app.data.local.entity.NoteAttachmentEntity
import com.poxiao.app.data.local.entity.NoteEntity
import com.poxiao.app.data.local.entity.NoteGroupEntity
import com.poxiao.app.data.local.migration.createCourseNoteRoomMigrator
import com.poxiao.app.data.local.repository.NoteChallengeRepository
import com.poxiao.app.data.local.repository.ChallengeSetDetailedStats
import com.poxiao.app.data.local.entity.NoteChallengeQuestionEntity
import com.poxiao.app.notes.challenge.NoteChallengeStats
import com.poxiao.app.notes.challenge.NoteChallengeMistake
import com.poxiao.app.notes.challenge.NoteChallengeReportAssembler
import com.poxiao.app.notes.challenge.NoteChallengeSessionPanel
import com.poxiao.app.zhijing.integration.generateCardsFromNote
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

data class CourseNoteSeed(
    val courseName: String,
    val teacher: String = "",
    val classroom: String = "",
    val courseLabel: String = "",
    val focusTitle: String = "",
)

data class CourseNoteAttachment(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val relativePath: String,
    val sizeBytes: Long,
    val addedAt: Long,
    // ── v1.31.0 Forge B6: 附件文本抽取状态 ──
    val parseStatus: String = "not_parsed",
    val parsedTextPreview: String = "",
)

data class CourseNote(
    val id: String,
    val courseName: String,
    val title: String,
    val content: String,
    val teacher: String,
    val classroom: String,
    val courseLabel: String,
    val tags: List<String>,
    val knowledgePoints: List<String>,
    val attachments: List<CourseNoteAttachment>,
    val createdAt: Long,
    val updatedAt: Long,
    // ── v1.31.0 Forge B2: 基础笔记管理字段 ──
    val groupId: String? = null,
    val groupName: String = "",
    val isPinned: Boolean = false,
    val isStarred: Boolean = false,
    val isArchived: Boolean = false,
    val isDeleted: Boolean = false,
)

private val CornerShape18: RoundedCornerShape = RoundedCornerShape(18.dp)
private val CornerShape20: RoundedCornerShape = RoundedCornerShape(20.dp)
private val CornerShape24: RoundedCornerShape = RoundedCornerShape(24.dp)

// ── v1.31.0 Forge B1: CourseNote ↔ Room Entity 转换函数 ──

private fun CourseNote.toNoteEntity(): NoteEntity = NoteEntity(
    id = id,
    groupId = groupId,
    groupName = groupName,
    courseName = courseName,
    title = title,
    content = content,
    teacher = teacher,
    classroom = classroom,
    courseLabel = courseLabel,
    isPinned = isPinned,
    isStarred = isStarred,
    isArchived = isArchived,
    isDeleted = isDeleted,
    tagsJson = JSONArray(tags).toString(),
    knowledgePointsJson = JSONArray(knowledgePoints).toString(),
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun CourseNoteAttachment.toNoteAttachmentEntity(noteId: String): NoteAttachmentEntity = NoteAttachmentEntity(
    id = id,
    noteId = noteId,
    displayName = displayName,
    mimeType = mimeType,
    relativePath = relativePath,
    sizeBytes = sizeBytes,
    addedAt = addedAt,
    parseStatus = "not_parsed",
    parsedTextPath = null,
)

private fun NoteEntity.toCourseNote(attachments: List<NoteAttachmentEntity>): CourseNote = CourseNote(
    id = id,
    groupId = groupId,
    courseName = courseName,
    title = title,
    content = content,
    teacher = teacher,
    classroom = classroom,
    courseLabel = courseLabel,
    tags = parseJsonStringList(tagsJson),
    knowledgePoints = parseJsonStringList(knowledgePointsJson),
    attachments = attachments.map { att ->
        CourseNoteAttachment(
            id = att.id,
            displayName = att.displayName,
            mimeType = att.mimeType,
            relativePath = att.relativePath,
            sizeBytes = att.sizeBytes,
            addedAt = att.addedAt,
            // B6: 映射 Room 解析状态（缺 parsedTextPreview 时默认空）
            parseStatus = att.parseStatus,
            parsedTextPreview = "",
        )
    },
    createdAt = createdAt,
    updatedAt = updatedAt,
    groupName = groupName,
    isPinned = isPinned,
    isStarred = isStarred,
    isArchived = isArchived,
    isDeleted = isDeleted,
)

/** 解析 JSON 数组字符串为字符串列表，空或非法返回 emptyList，只保留非空字符串并去重 */
private fun parseJsonStringList(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return try {
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optString(i)
                if (item.isNotBlank()) add(item)
            }
        }.distinct()
    } catch (_: Exception) {
        emptyList()
    }
}

/** v1.31.0 Forge B3-FIX-02: 统一搜索匹配，覆盖所有可搜索字段 */
private fun CourseNote.matchesSearch(query: String): Boolean {
    val keyword = query.trim()
    if (keyword.isBlank()) return true
    return courseName.contains(keyword, true) ||
        title.contains(keyword, true) ||
        content.contains(keyword, true) ||
        tags.any { it.contains(keyword, true) } ||
        knowledgePoints.any { it.contains(keyword, true) } ||
        groupName.contains(keyword, true) ||
        attachments.any { it.displayName.contains(keyword, true) || it.parsedTextPreview.contains(keyword, true) }
}

/** v1.31.0 Forge B4-FIX-02: 用户真实输入判断 — 排除 courseName/teacher/classroom/courseLabel */
private fun hasUserDraftContent(
    title: String, content: String,
    tags: String, knowledgePoints: String,
    groupId: String?, groupName: String,
): Boolean {
    return title.isNotBlank() || content.isNotBlank() ||
        tags.isNotBlank() || knowledgePoints.isNotBlank() ||
        groupId != null || groupName.isNotBlank()
}

private fun CourseNoteDraft.hasContent(): Boolean = hasUserDraftContent(
    title = title, content = content,
    tags = tags, knowledgePoints = knowledgePoints,
    groupId = groupId, groupName = groupName,
)

/** v1.31.0 Forge B4: 编辑草稿快照 */
internal data class CourseNoteDraft(
    val editingNoteId: String?,
    val draftNoteId: String?,
    val courseName: String,
    val title: String,
    val content: String,
    val teacher: String,
    val classroom: String,
    val courseLabel: String,
    val tags: String,
    val knowledgePoints: String,
    val groupId: String?,
    val groupName: String,
    val updatedAt: Long,
)

class CourseNoteStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("course_notes", Context.MODE_PRIVATE)
    private val attachmentRoot = File(appContext.filesDir, ATTACHMENT_DIR).apply { mkdirs() }

    // ── v1.31.0 Forge B1: Room 迁移兼容 ──
    private val db by lazy { AppDatabase.getInstance(appContext) }
    private val noteDao by lazy { db.noteDao() }
    private val attachmentDao by lazy { db.noteAttachmentDao() }
    private val migrator by lazy { createCourseNoteRoomMigrator(appContext) }
    private var roomMigrated: Boolean = false

    companion object {
        private const val NOTES_KEY = "notes_v1"
        private const val ATTACHMENT_DIR = "course_note_assets"
        private const val ROOM_MIGRATED_KEY = "room_migrated_v1"
        private const val GROUPS_KEY = "note_groups_v1" // B3
        private const val DRAFT_KEY = "note_draft_v1"   // B4
    }

    fun loadNotes(): List<CourseNote> {
        // B1: 首次加载时尝试迁移
        val raw = prefs.getString(NOTES_KEY, "").orEmpty()
        if (!roomMigrated) {
            migrator.runOnce(raw)
            roomMigrated = migrator.isMigrated()
        }

        // B1: 迁移成功后优先从 Room 读取
        if (roomMigrated) {
            val roomNotes = dbCall {
                val entities = noteDao.getAllNotesList()
                if (entities.isNotEmpty()) {
                    entities.map { entity ->
                        val attachments = attachmentDao.getAttachmentsByNoteIdList(entity.id)
                        entity.toCourseNote(attachments)
                    }
                } else {
                    emptyList()
                }
            }
            if (roomNotes != null && roomNotes.isNotEmpty()) {
                return roomNotes
            }
            // Room 为空或失败时降级到 SP
        }

        // 旧 SP 读取（含全部笔记，包括 isDeleted = true）
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val tagsArray = item.optJSONArray("tags") ?: JSONArray()
                    val tags = mutableListOf<String>()
                    for (tagIndex in 0 until tagsArray.length()) {
                        val tag = tagsArray.optString(tagIndex)
                        if (tag.isNotBlank()) tags += tag
                    }
                    val pointsArray = item.optJSONArray("knowledgePoints") ?: JSONArray()
                    val knowledgePoints = mutableListOf<String>()
                    for (pointIndex in 0 until pointsArray.length()) {
                        val point = pointsArray.optString(pointIndex)
                        if (point.isNotBlank()) knowledgePoints += point
                    }
                    val attachmentsArray = item.optJSONArray("attachments") ?: JSONArray()
                    val attachments = mutableListOf<CourseNoteAttachment>()
                    for (attachmentIndex in 0 until attachmentsArray.length()) {
                        val attachmentItem = attachmentsArray.optJSONObject(attachmentIndex) ?: continue
                        val relativePath = attachmentItem.optString("relativePath")
                        if (relativePath.isBlank()) continue
                        attachments += CourseNoteAttachment(
                            id = attachmentItem.optString("id"),
                            displayName = attachmentItem.optString("displayName").ifBlank { "附件" },
                            mimeType = attachmentItem.optString("mimeType"),
                            relativePath = relativePath,
                            sizeBytes = attachmentItem.optLong("sizeBytes"),
                            addedAt = attachmentItem.optLong("addedAt"),
                            // B6: 读取解析状态，旧数据使用默认值
                            parseStatus = attachmentItem.optString("parseStatus", "not_parsed"),
                            parsedTextPreview = attachmentItem.optString("parsedTextPreview", ""),
                        )
                    }
                    add(
                        CourseNote(
                            id = item.optString("id"),
                            courseName = item.optString("courseName"),
                            title = item.optString("title"),
                            content = item.optString("content"),
                            teacher = item.optString("teacher"),
                            classroom = item.optString("classroom"),
                            courseLabel = item.optString("courseLabel"),
                            tags = tags,
                            knowledgePoints = knowledgePoints,
                            attachments = attachments,
                            createdAt = item.optLong("createdAt"),
                            updatedAt = item.optLong("updatedAt"),
                            // B2: 从 JSON 读取管理字段，不存在时使用默认值
                            groupId = item.optString("groupId", null),
                            groupName = item.optString("groupName"),
                            isPinned = item.optBoolean("isPinned", false),
                            isStarred = item.optBoolean("isStarred", false),
                            isArchived = item.optBoolean("isArchived", false),
                            isDeleted = item.optBoolean("isDeleted", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    // ── B1: Room 阻塞桥接辅助（runBlocking + IO，见报告风险说明）──
    private fun <T> dbCall(block: suspend () -> T): T? = runCatching {
        runBlocking(Dispatchers.IO) { block() }
    }.getOrNull()

    fun saveNotes(notes: List<CourseNote>) {
        // 1. 始终写入 SP（保留 tags/knowledgePoints 兼容备份）
        val array = JSONArray()
        notes.forEach { note ->
            array.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("courseName", note.courseName)
                    put("title", note.title)
                    put("content", note.content)
                    put("teacher", note.teacher)
                    put("classroom", note.classroom)
                    put("courseLabel", note.courseLabel)
                    put("tags", JSONArray(note.tags))
                    put("knowledgePoints", JSONArray(note.knowledgePoints))
                    put(
                        "attachments",
                        JSONArray().apply {
                            note.attachments.forEach { attachment ->
                                put(
                                    JSONObject().apply {
                                        put("id", attachment.id)
                                        put("displayName", attachment.displayName)
                                        put("mimeType", attachment.mimeType)
                                        put("relativePath", attachment.relativePath)
                                        put("sizeBytes", attachment.sizeBytes)
                                        put("addedAt", attachment.addedAt)
                                        // B6: 写入解析状态
                                        put("parseStatus", attachment.parseStatus)
                                        if (attachment.parsedTextPreview.isNotBlank()) {
                                            put("parsedTextPreview", attachment.parsedTextPreview)
                                        }
                                    },
                                )
                            }
                        },
                    )
                    put("createdAt", note.createdAt)
                    put("updatedAt", note.updatedAt)
                    // B2: 写入管理字段
                    note.groupId?.let { put("groupId", it) }
                    if (note.groupName.isNotBlank()) put("groupName", note.groupName)
                    put("isPinned", note.isPinned)
                    put("isStarred", note.isStarred)
                    put("isArchived", note.isArchived)
                    put("isDeleted", note.isDeleted)
                },
            )
        }
        prefs.edit().putString(NOTES_KEY, array.toString()).apply()

        // 2. B1: 同步写入 Room（双写，Room 失败不影响 SP）
        if (roomMigrated) {
            dbCall {
                noteDao.deleteAllNotes()
                notes.forEach { note ->
                    noteDao.insertNote(note.toNoteEntity())
                    val attachmentEntities = note.attachments.map { it.toNoteAttachmentEntity(note.id) }
                    if (attachmentEntities.isNotEmpty()) {
                        attachmentDao.insertAttachments(attachmentEntities)
                    }
                }
            }
        }
    }

    // ── v1.31.0 Forge B2: 基础笔记管理操作 ──
    // 所有方法均通过 loadNotes + saveNotes 保证 SP 和 Room 双写一致

    /** 切换置顶状态 */
    fun togglePinned(noteId: String) {
        val all = loadNotes()
        saveNotes(all.map { if (it.id == noteId) it.copy(isPinned = !it.isPinned, updatedAt = System.currentTimeMillis()) else it })
    }

    /** 切换收藏状态 */
    fun toggleStarred(noteId: String) {
        val all = loadNotes()
        saveNotes(all.map { if (it.id == noteId) it.copy(isStarred = !it.isStarred, updatedAt = System.currentTimeMillis()) else it })
    }

    /** 归档笔记 */
    fun archiveNote(noteId: String) {
        val all = loadNotes()
        saveNotes(all.map { if (it.id == noteId) it.copy(isArchived = true, updatedAt = System.currentTimeMillis()) else it })
    }

    /** 恢复笔记（取消归档 / 取消删除） */
    fun restoreNote(noteId: String) {
        val all = loadNotes()
        saveNotes(all.map { if (it.id == noteId) it.copy(isDeleted = false, isArchived = false, updatedAt = System.currentTimeMillis()) else it })
    }

    /** 软删除笔记 */
    fun softDeleteNote(noteId: String) {
        val all = loadNotes()
        saveNotes(all.map { if (it.id == noteId) it.copy(isDeleted = true, updatedAt = System.currentTimeMillis()) else it })
    }

    // ── v1.31.0 Forge B3: 分组管理 ──

    /** 读取全部分组（SP 存储，B3-FIX-01：去掉 dbCall emptyList 包装） */
    fun loadGroups(): List<NoteGroupEntity> {
        return runCatching {
            val raw = prefs.getString(GROUPS_KEY, "").orEmpty()
            if (raw.isBlank()) return@runCatching emptyList()
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    add(
                        NoteGroupEntity(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            type = item.optString("type", "manual"),
                            courseName = item.optString("courseName", null),
                            sortOrder = item.optInt("sortOrder"),
                            createdAt = item.optLong("createdAt"),
                            updatedAt = item.optLong("updatedAt"),
                        )
                    )
                }
            }
                .filter { it.name.isNotBlank() }
                .distinctBy { it.id }
                .sortedWith(compareBy<NoteGroupEntity> { it.sortOrder }.thenBy { it.createdAt })
        }.getOrDefault(emptyList())
    }

    /** 保存分组到 SP（全量替换） */
    fun saveGroups(groups: List<NoteGroupEntity>) {
        val array = JSONArray()
        groups.forEach { g ->
            array.put(
                JSONObject().apply {
                    put("id", g.id)
                    put("name", g.name)
                    put("type", g.type)
                    g.courseName?.let { put("courseName", it) }
                    put("sortOrder", g.sortOrder)
                    put("createdAt", g.createdAt)
                    put("updatedAt", g.updatedAt)
                }
            )
        }
        prefs.edit().putString(GROUPS_KEY, array.toString()).apply()
    }

    /** 新建分组 */
    fun createGroup(name: String): NoteGroupEntity {
        val groups = loadGroups().toMutableList()
        val group = NoteGroupEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
        )
        groups.add(group)
        saveGroups(groups)
        return group
    }

    /** 删除分组：清空属于该分组的笔记的 groupId/groupName，再移除分组 */
    fun deleteGroup(groupId: String) {
        val all = loadNotes()
        saveNotes(all.map { if (it.groupId == groupId) it.copy(groupId = null, groupName = "") else it })
        val groups = loadGroups().filterNot { it.id == groupId }
        saveGroups(groups)
    }

    /** 为笔记分配分组 */
    fun assignGroup(noteId: String, groupId: String?, groupName: String) {
        val all = loadNotes()
        saveNotes(all.map { if (it.id == noteId) it.copy(groupId = groupId, groupName = groupName, updatedAt = System.currentTimeMillis()) else it })
    }

    // ── v1.31.0 Forge B4: 草稿自动保存 ──

    /** 保存草稿到 SP */
    internal fun saveDraft(draft: CourseNoteDraft) {
        val json = JSONObject().apply {
            put("editingNoteId", draft.editingNoteId ?: JSONObject.NULL)
            put("draftNoteId", draft.draftNoteId ?: JSONObject.NULL)
            put("courseName", draft.courseName)
            put("title", draft.title)
            put("content", draft.content)
            put("teacher", draft.teacher)
            put("classroom", draft.classroom)
            put("courseLabel", draft.courseLabel)
            put("tags", draft.tags)
            put("knowledgePoints", draft.knowledgePoints)
            put("groupId", draft.groupId ?: JSONObject.NULL)
            put("groupName", draft.groupName)
            put("updatedAt", draft.updatedAt)
        }
        prefs.edit().putString(DRAFT_KEY, json.toString()).apply()
    }

    /** 读取草稿，无草稿返回 null */
    internal fun loadDraft(): CourseNoteDraft? {
        return runCatching {
            val raw = prefs.getString(DRAFT_KEY, "").orEmpty()
            if (raw.isBlank()) return@runCatching null
            val json = JSONObject(raw)
            CourseNoteDraft(
                editingNoteId = json.optString("editingNoteId", null)?.takeIf { it != "null" },
                draftNoteId = json.optString("draftNoteId", null)?.takeIf { it != "null" },
                courseName = json.optString("courseName"),
                title = json.optString("title"),
                content = json.optString("content"),
                teacher = json.optString("teacher"),
                classroom = json.optString("classroom"),
                courseLabel = json.optString("courseLabel"),
                tags = json.optString("tags"),
                knowledgePoints = json.optString("knowledgePoints"),
                groupId = json.optString("groupId", null)?.takeIf { it != "null" },
                groupName = json.optString("groupName"),
                updatedAt = json.optLong("updatedAt"),
            )
        }.getOrNull()
    }

    /** 清除草稿 */
    fun clearDraftState() {
        prefs.edit().remove(DRAFT_KEY).apply()
    }

    // ── v1.31.0 Forge B6: 附件文本抽取 ──

    /** 对附件执行文本抽取，更新附件状态并持久化 */
    fun parseAttachmentText(noteId: String, attachment: CourseNoteAttachment): CourseNoteAttachment {
        val attachmentFile = resolveAttachmentFile(attachment.relativePath)
        val result = CourseNoteAttachmentParser.parse(attachmentFile, attachment.mimeType, appContext)
        val updated = attachment.copy(
            parseStatus = result.status,
            parsedTextPreview = result.preview,
        )
        // 持久化到 SP + Room
        val allNotes = loadNotes()
        saveNotes(allNotes.map { note ->
            if (note.id == noteId) {
                note.copy(attachments = note.attachments.map { a ->
                    if (a.id == attachment.id) updated else a
                })
            } else note
        })
        return updated
    }

    /** 读取已抽取附件的完整文本 */
    fun loadParsedAttachmentText(attachment: CourseNoteAttachment): String {
        val parsedDir = File(appContext.filesDir, "course_note_parsed")
        val textFile = File(parsedDir, "${attachment.id}.txt")
        return if (textFile.exists()) runCatching { textFile.readText(StandardCharsets.UTF_8) }.getOrDefault("") else ""
    }

    // ── v1.31.0 Forge B7: 闯关生成 ──

    /** 为指定笔记生成本地闯关题，返回生成的题目数，0 表示失败 */
    fun generateChallenge(note: CourseNote, parsedText: String = ""): Int {
        val repo = NoteChallengeRepository(db.noteChallengeDao())
        return runBlocking(Dispatchers.IO) {
            val setId = repo.generateChallengeSetFromNote(note, parsedText)
            if (setId != null) {
                val set = repo.getSetStats(setId)
                set.totalQuestions
            } else 0
        }
    }

    // ── v1.31.0 Forge B8: 闯关会话 ──

    /** 开始闯关：获取最新闯关集，若无则先生成 */
    fun startChallenge(note: CourseNote): ChallengeStartResult? {
        val repo = NoteChallengeRepository(db.noteChallengeDao())
        return runBlocking(Dispatchers.IO) {
            var setId = repo.getLatestChallengeSetForNote(note.id)?.id
            if (setId == null) {
                setId = repo.generateChallengeSetFromNote(note)
            }
            if (setId == null) return@runBlocking null
            val (set, questions) = repo.getSetWithQuestions(setId)
            val stats = repo.getStatsForSet(setId)
            ChallengeStartResult(
                setId = setId,
                title = set?.title ?: "闯关练习",
                questions = questions,
                stats = stats,
            )
        }
    }

    /** 提交答案 */
    fun submitAnswer(setId: String, questionId: String, answer: String): SubmitAnswerResult? {
        val repo = NoteChallengeRepository(db.noteChallengeDao())
        return runBlocking(Dispatchers.IO) {
            val progress = repo.submitAnswerLenient(setId, questionId, answer)
            val questions = repo.getQuestions(setId)
            val question = questions.find { it.id == questionId }
            SubmitAnswerResult(
                isCorrect = progress.isCorrect,
                correctAnswer = question?.answer ?: "",
                explanation = question?.explanation ?: "",
            )
        }
    }

    /** 获取闯关统计 */
    fun getChallengeStats(setId: String): ChallengeSetDetailedStats? {
        val repo = NoteChallengeRepository(db.noteChallengeDao())
        return runBlocking(Dispatchers.IO) {
            repo.getStatsForSet(setId)
        }
    }

    data class ChallengeStartResult(
        val setId: String,
        val title: String,
        val questions: List<NoteChallengeQuestionEntity>,
        val stats: ChallengeSetDetailedStats,
    )

    data class SubmitAnswerResult(
        val isCorrect: Boolean,
        val correctAnswer: String,
        val explanation: String,
    )

    // ── v1.31.0 Forge B9: 统计查询 ──

    /** 获取笔记的闯关统计 */
    fun getChallengeStatsForNote(noteId: String): List<NoteChallengeStats> {
        val repo = NoteChallengeRepository(db.noteChallengeDao())
        return runBlocking(Dispatchers.IO) { repo.getStatsForNote(noteId) }
    }

    /** 获取笔记的错题列表 */
    fun getMistakesForNote(noteId: String): List<NoteChallengeMistake> {
        val repo = NoteChallengeRepository(db.noteChallengeDao())
        return runBlocking(Dispatchers.IO) { repo.getMistakesForNote(noteId) }
    }

    fun importAttachments(noteId: String, uris: List<Uri>): List<CourseNoteAttachment> {
        return buildList {
            uris.forEach { uri ->
                val meta = queryAttachmentMeta(uri)
                val targetFile = createAttachmentFile(noteId, meta.displayName)
                val imported = runCatching {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        targetFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@runCatching null
                    CourseNoteAttachment(
                        id = UUID.randomUUID().toString(),
                        displayName = meta.displayName,
                        mimeType = meta.mimeType,
                        relativePath = targetFile.relativeTo(attachmentRoot).path.replace('\\', '/'),
                        sizeBytes = meta.sizeBytes.takeIf { it > 0 } ?: targetFile.length(),
                        addedAt = System.currentTimeMillis(),
                    )
                }.getOrNull()
                if (imported != null) add(imported)
            }
        }
    }

    fun resolveAttachmentFile(relativePath: String): File {
        return File(attachmentRoot, relativePath.replace('/', File.separatorChar))
    }

    fun attachmentExists(relativePath: String): Boolean = resolveAttachmentFile(relativePath).exists()

    fun deleteAttachment(relativePath: String) {
        runCatching { resolveAttachmentFile(relativePath).delete() }
    }

    fun deleteAttachments(relativePaths: Collection<String>) {
        relativePaths.forEach(::deleteAttachment)
    }

    fun deleteNoteAttachments(noteId: String) {
        runCatching { File(attachmentRoot, noteId).deleteRecursively() }
    }

    private fun queryAttachmentMeta(uri: Uri): AttachmentMeta {
        var displayName = "附件"
        var sizeBytes = 0L
        runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIndex >= 0) displayName = cursor.getString(nameIndex).orEmpty().ifBlank { displayName }
                    if (sizeIndex >= 0) sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        }
        return AttachmentMeta(
            displayName = sanitizeAttachmentName(displayName),
            mimeType = appContext.contentResolver.getType(uri).orEmpty().ifBlank { guessAttachmentMimeType(displayName) },
            sizeBytes = sizeBytes,
        )
    }

    private fun createAttachmentFile(noteId: String, displayName: String): File {
        val noteDir = File(attachmentRoot, noteId).apply { mkdirs() }
        val sanitized = sanitizeAttachmentName(displayName)
        val hasExtension = sanitized.contains('.')
        val extension = sanitized.substringAfterLast('.', "")
        val baseName = if (hasExtension) sanitized.removeSuffix(".$extension") else sanitized
        var candidate = File(noteDir, sanitized)
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(
                noteDir,
                if (hasExtension) "$baseName-$suffix.$extension" else "$baseName-$suffix",
            )
            suffix += 1
        }
        return candidate
    }

    private val SANITIZE_ATTACHMENT_REGEX = Regex("[\\\\/:*?\"<>|]")

    private fun sanitizeAttachmentName(name: String): String {
        val trimmed = name.trim().ifBlank { "附件" }
        return trimmed.replace(SANITIZE_ATTACHMENT_REGEX, "_")
    }

    private data class AttachmentMeta(
        val displayName: String,
        val mimeType: String,
        val sizeBytes: Long,
    )
}

private fun guessAttachmentMimeType(fileName: String): String {
    val extension = fileName.substringAfterLast('.', "").lowercase()
    if (extension.isBlank()) return "application/octet-stream"
    if (extension == "pdf") return "application/pdf"
    if (extension == "ppt") return "application/vnd.ms-powerpoint"
    if (extension == "pptx") return "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
}
