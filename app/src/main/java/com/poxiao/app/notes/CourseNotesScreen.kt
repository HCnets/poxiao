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

private fun Context.openCourseNoteAttachment(file: File, mimeType: String, displayName: String): Boolean {
    if (!file.exists()) return false
    val contentUri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
    val resolvedMimeType = mimeType.ifBlank { guessAttachmentMimeType(file.name) }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, resolvedMimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        startActivity(
            Intent.createChooser(intent, "打开${displayName.ifBlank { "附件" }}").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }.isSuccess
}

private fun Context.shareCourseNoteAttachment(file: File, mimeType: String, displayName: String): Boolean {
    if (!file.exists()) return false
    val contentUri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
    val resolvedMimeType = mimeType.ifBlank { guessAttachmentMimeType(file.name) }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = resolvedMimeType
        putExtra(Intent.EXTRA_STREAM, contentUri)
        putExtra(Intent.EXTRA_TITLE, displayName.ifBlank { file.name })
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        startActivity(
            Intent.createChooser(intent, "分享${displayName.ifBlank { "附件" }}").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }.isSuccess
}

private fun CourseNoteAttachment.readableTypeLabel(): String {
    return when {
        mimeType.startsWith("image/") -> "图片"
        mimeType.contains("pdf", ignoreCase = true) || displayName.endsWith(".pdf", true) -> "PDF"
        mimeType.contains("powerpoint", ignoreCase = true) ||
            displayName.endsWith(".ppt", true) ||
            displayName.endsWith(".pptx", true) -> "PPT"
        else -> "文件"
    }
}

@Composable
fun CourseNotesScreen(
    modifier: Modifier = Modifier,
    initialSeed: CourseNoteSeed? = null,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { CourseNoteStore(context) }
    val scope = rememberCoroutineScope()
    val palette = PoxiaoThemeState.palette
    val notes = remember { mutableStateListOf<CourseNote>().apply { addAll(store.loadNotes()) } }
    var selectedCourse by remember { mutableStateOf(initialSeed?.courseName.orEmpty()) }
    var searchText by remember { mutableStateOf(initialSeed?.focusTitle.orEmpty()) }
    // B2: 筛选模式 — all / pinned / starred / archived / deleted
    var filterMode by remember { mutableStateOf("all") }
    // B3: 分组筛选
    var selectedGroupId by remember { mutableStateOf<String?>(null) }
    var groups by remember { mutableStateOf(store.loadGroups()) }
    var groupNameInput by remember { mutableStateOf("") } // B3: 新建分组输入
    var editingNoteId by remember { mutableStateOf<String?>(null) }
    var draftNoteId by remember { mutableStateOf<String?>(null) }
    var draftCourseName by remember { mutableStateOf(initialSeed?.courseName.orEmpty()) }
    var draftTitle by remember { mutableStateOf("") }
    var draftContent by remember { mutableStateOf("") }
    var draftTeacher by remember { mutableStateOf(initialSeed?.teacher.orEmpty()) }
    var draftClassroom by remember { mutableStateOf(initialSeed?.classroom.orEmpty()) }
    var draftCourseLabel by remember { mutableStateOf(initialSeed?.courseLabel.orEmpty()) }
    var draftTags by remember { mutableStateOf("") }
    var draftKnowledgePoints by remember { mutableStateOf("") }
    var draftAttachments by remember { mutableStateOf<List<CourseNoteAttachment>>(emptyList()) }
    var existingAttachmentPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var removedAttachmentPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var draftGroupId by remember { mutableStateOf<String?>(null) }    // B3
    var draftGroupName by remember { mutableStateOf("") }            // B3
    var editMode by remember { mutableStateOf("edit") }              // B5
    var draftParsedText by remember { mutableStateOf("") }           // B6
    var draftParsedAttachmentName by remember { mutableStateOf("") } // B6
    // B8: 闯关 session 状态
    var activeChallengeSetId by remember { mutableStateOf<String?>(null) }
    var activeQuestions by remember { mutableStateOf<List<NoteChallengeQuestionEntity>>(emptyList()) }
    var currentQuestionIndex by remember { mutableStateOf(0) }
    var currentAnswer by remember { mutableStateOf("") }
    var submittedResult by remember { mutableStateOf<Boolean?>(null) }
    var resultExplanation by remember { mutableStateOf("") }
    var challengeStats by remember { mutableStateOf<ChallengeSetDetailedStats?>(null) }
    var challengeTitle by remember { mutableStateOf("") }
    // B9: 学习数据状态
    var showMistakes by remember { mutableStateOf(false) }
    var mistakeList by remember { mutableStateOf<List<NoteChallengeMistake>>(emptyList()) }
    var noteStatsList by remember { mutableStateOf<List<NoteChallengeStats>>(emptyList()) }
    // B10: 报告状态
    var showReport by remember { mutableStateOf(false) }
    var reportContent by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("课程笔记会保存在本地，后续可直接接入 hoa.moe。") }
    var memoryCardBusy by remember { mutableStateOf(false) } // 日课：记忆卡生成进行中
    var draftSaveStatus by remember { mutableStateOf("") } // B4: 草稿状态提示
    var draftRestored by remember { mutableStateOf(false) } // B4-FIX-01

    // B4: 进入时恢复草稿
    LaunchedEffect(Unit) {
        val draft = store.loadDraft()
        if (draft != null && draft.hasContent()) {
            editingNoteId = draft.editingNoteId
            draftNoteId = draft.draftNoteId
            draftCourseName = draft.courseName
            draftTitle = draft.title
            draftContent = draft.content
            draftTeacher = draft.teacher
            draftClassroom = draft.classroom
            draftCourseLabel = draft.courseLabel
            draftTags = draft.tags
            draftKnowledgePoints = draft.knowledgePoints
            draftGroupId = draft.groupId
            draftGroupName = draft.groupName
            statusText = "已恢复上次未完成的笔记草稿。"
        }
        draftRestored = true
    }

    // B4: 防抖自动保存（800ms）
    LaunchedEffect(draftCourseName, draftTitle, draftContent, draftTeacher, draftClassroom, draftCourseLabel, draftTags, draftKnowledgePoints, draftGroupId, draftGroupName, editingNoteId, draftNoteId) {
        if (!draftRestored) return@LaunchedEffect
        if (editingNoteId != null || hasUserDraftContent(draftTitle, draftContent, draftTags, draftKnowledgePoints, draftGroupId, draftGroupName)) {
            delay(800)
            store.saveDraft(
                CourseNoteDraft(
                    editingNoteId = editingNoteId,
                    draftNoteId = draftNoteId,
                    courseName = draftCourseName,
                    title = draftTitle,
                    content = draftContent,
                    teacher = draftTeacher,
                    classroom = draftClassroom,
                    courseLabel = draftCourseLabel,
                    tags = draftTags,
                    knowledgePoints = draftKnowledgePoints,
                    groupId = draftGroupId,
                    groupName = draftGroupName,
                    updatedAt = System.currentTimeMillis(),
                )
            )
            draftSaveStatus = "草稿已自动保存"
        }
    }

    LaunchedEffect(initialSeed?.courseName, initialSeed?.focusTitle) {
        if (initialSeed != null) {
            selectedCourse = initialSeed.courseName
            if (draftCourseName.isBlank()) draftCourseName = initialSeed.courseName
            if (draftTeacher.isBlank()) draftTeacher = initialSeed.teacher
            if (draftClassroom.isBlank()) draftClassroom = initialSeed.classroom
            if (draftCourseLabel.isBlank()) draftCourseLabel = initialSeed.courseLabel
            if (searchText.isBlank() && initialSeed.focusTitle.isNotBlank()) {
                searchText = initialSeed.focusTitle
            }
        }
    }

    val allCourseNames = remember(notes.toList(), initialSeed?.courseName) {
        val courseNames = mutableSetOf<String>()
        if (initialSeed?.courseName?.isNotBlank() == true) courseNames += initialSeed.courseName
        notes.forEach { if (it.courseName.isNotBlank()) courseNames += it.courseName }
        courseNames.toList().sorted()
    }
    val filteredNotes = remember(notes.toList(), selectedCourse, searchText, filterMode, selectedGroupId) {
        notes
            .filter { selectedCourse.isBlank() || it.courseName == selectedCourse }
            .filter { note ->
                when (filterMode) {
                    "pinned" -> note.isPinned && !note.isDeleted
                    "starred" -> note.isStarred && !note.isDeleted
                    "archived" -> note.isArchived && !note.isDeleted
                    "deleted" -> note.isDeleted
                    else -> !note.isDeleted && !note.isArchived // "all" 默认
                }
            }
            .filter { note ->
                selectedGroupId == null || note.groupId == selectedGroupId
            }
            .filter { note ->
                note.matchesSearch(searchText)
            }
            .let { list ->
                if (filterMode == "deleted") {
                    list.sortedByDescending { it.updatedAt }
                } else {
                    list.sortedWith(compareByDescending<CourseNote> { it.isPinned }.thenByDescending { it.updatedAt })
                }
            }
    }
    val groupedNotes = remember(filteredNotes) { filteredNotes.groupBy { it.courseName } }
    val currentDraftTags = remember(draftTags) {
        draftTags
            .split("，", ",", " ", "\n", "\t")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }
    val suggestedDraftTags = remember(draftTitle, draftContent, draftTags) {
        extractNoteTagSuggestions(draftTitle, draftContent, currentDraftTags)
    }
    val parsedDraftKnowledgePoints = remember(draftKnowledgePoints) {
        draftKnowledgePoints
            .split("\n", "；", ";")
            .map { it.trim().trimStart('-', '*', '•', '1', '2', '3', '4', '5', '6', '7', '8', '9', '.', '、') }
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
    }
    val suggestedKnowledgePoints = remember(draftTitle, draftContent, draftKnowledgePoints) {
        extractStructuredKnowledgePoints(draftTitle, draftContent, parsedDraftKnowledgePoints)
    }

    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val noteId = draftNoteId ?: editingNoteId ?: UUID.randomUUID().toString().also { draftNoteId = it }
        val imported = store.importAttachments(noteId, uris)
        if (imported.isEmpty()) {
            statusText = "附件导入失败，请重试。"
        } else {
            draftAttachments = (draftAttachments + imported).distinctBy { it.relativePath }
            statusText = "已插入 ${imported.size} 个附件。"
        }
    }

    fun openAttachment(attachment: CourseNoteAttachment) {
        val opened = context.openCourseNoteAttachment(
            file = store.resolveAttachmentFile(attachment.relativePath),
            mimeType = attachment.mimeType,
            displayName = attachment.displayName,
        )
        statusText = if (opened) {
            "已打开 ${attachment.displayName}。"
        } else {
            "当前设备没有可读取该附件的应用，或附件已丢失。"
        }
    }

    fun shareAttachment(attachment: CourseNoteAttachment) {
        val shared = context.shareCourseNoteAttachment(
            file = store.resolveAttachmentFile(attachment.relativePath),
            mimeType = attachment.mimeType,
            displayName = attachment.displayName,
        )
        statusText = if (shared) {
            "已发起分享：${attachment.displayName}。"
        } else {
            "附件已丢失，或当前设备无法分享该文件。"
        }
    }

    fun clearDraft(
        keepCourse: Boolean = true,
        discardTransientAttachments: Boolean = true,
        clearPersistedDraft: Boolean = true,      // B4-FIX-01
        statusAfterClear: String = "草稿已清空",  // B4-FIX-01
    ) {
        if (discardTransientAttachments) {
            draftAttachments
                .filterNot { existingAttachmentPaths.contains(it.relativePath) }
                .forEach { store.deleteAttachment(it.relativePath) }
        }
        editingNoteId = null
        draftNoteId = null
        draftTitle = ""
        draftContent = ""
        draftTags = ""
        draftKnowledgePoints = ""
        draftAttachments = emptyList()
        existingAttachmentPaths = emptySet()
        removedAttachmentPaths = emptySet()
        draftGroupId = null         // B3
        draftGroupName = ""         // B3
        if (clearPersistedDraft) store.clearDraftState() // B4-FIX-01
        draftSaveStatus = statusAfterClear              // B4-FIX-01
        if (!keepCourse) draftCourseName = initialSeed?.courseName.orEmpty()
        draftTeacher = if (keepCourse && draftCourseName == initialSeed?.courseName) initialSeed?.teacher.orEmpty() else ""
        draftClassroom = if (keepCourse && draftCourseName == initialSeed?.courseName) initialSeed?.classroom.orEmpty() else ""
        draftCourseLabel = if (keepCourse && draftCourseName == initialSeed?.courseName) initialSeed?.courseLabel.orEmpty() else ""
    }

    fun persistNotes(updated: List<CourseNote>) {
        notes.clear()
        notes.addAll(updated.sortedByDescending { it.updatedAt })
        store.saveNotes(notes)
    }

    fun startEdit(note: CourseNote) {
        editingNoteId = note.id
        draftNoteId = note.id
        draftCourseName = note.courseName
        draftTitle = note.title
        draftContent = note.content
        draftTeacher = note.teacher
        draftClassroom = note.classroom
        draftCourseLabel = note.courseLabel
        draftTags = note.tags.joinToString("，")
        draftKnowledgePoints = note.knowledgePoints.joinToString("\n")
        draftAttachments = note.attachments
        existingAttachmentPaths = note.attachments.map { it.relativePath }.toSet()
        removedAttachmentPaths = emptySet()
        draftGroupId = note.groupId      // B3
        draftGroupName = note.groupName  // B3
        selectedCourse = note.courseName
        statusText = "正在编辑《${note.title}》。"
    }

    fun saveDraft() {
        if (draftCourseName.isBlank() || draftTitle.isBlank() || draftContent.isBlank()) {
            statusText = "请先填写课程、标题和正文。"
            return
        }
        val now = System.currentTimeMillis()
        val noteId = editingNoteId ?: draftNoteId ?: UUID.randomUUID().toString()
        val parsedTags = draftTags
            .split("，", ",", " ", "\n", "\t")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val updated = notes.toMutableList()
        val existingIndex = updated.indexOfFirst { it.id == editingNoteId }
        val createdAt = if (existingIndex >= 0) updated[existingIndex].createdAt else now
        // B2: 编辑时保留已有的管理字段，新建时使用默认值
        val existingNote = if (existingIndex >= 0) updated[existingIndex] else null
        val note = CourseNote(
            id = noteId,
            courseName = draftCourseName.trim(),
            title = draftTitle.trim(),
            content = draftContent.trim(),
            teacher = draftTeacher.trim(),
            classroom = draftClassroom.trim(),
            courseLabel = draftCourseLabel.trim(),
            tags = parsedTags,
            knowledgePoints = parsedDraftKnowledgePoints,
            attachments = draftAttachments,
            createdAt = createdAt,
            updatedAt = now,
            groupId = draftGroupId,
            groupName = draftGroupName,
            isPinned = existingNote?.isPinned ?: false,
            isStarred = existingNote?.isStarred ?: false,
            isArchived = existingNote?.isArchived ?: false,
            isDeleted = existingNote?.isDeleted ?: false,
        )
        if (existingIndex >= 0) {
            updated[existingIndex] = note
            statusText = "已更新《${note.title}》。"
        } else {
            updated.add(note)
            statusText = "已新增《${note.title}》。"
        }
        persistNotes(updated)
        store.deleteAttachments(removedAttachmentPaths)
        selectedCourse = note.courseName
        clearDraft(discardTransientAttachments = false, clearPersistedDraft = true, statusAfterClear = "已保存为正式笔记")
    }

    fun deleteEditing() {
        val targetId = editingNoteId ?: return
        val removed = notes.firstOrNull { it.id == targetId } ?: return
        // B2: 改为软删除，不删除附件文件
        persistNotes(notes.map { if (it.id == targetId) it.copy(isDeleted = true, updatedAt = System.currentTimeMillis()) else it })
        clearDraft(discardTransientAttachments = false)
        statusText = "已删除《${removed.title}》。"
    }

    fun toggleDraftTag(tag: String) {
        draftTags = if (currentDraftTags.contains(tag)) {
            currentDraftTags.filterNot { it == tag }.joinToString("，")
        } else {
            (currentDraftTags + tag).distinct().joinToString("，")
        }
    }

    fun removeDraftAttachment(attachment: CourseNoteAttachment) {
        draftAttachments = draftAttachments.filterNot { it.id == attachment.id }
        if (existingAttachmentPaths.contains(attachment.relativePath)) {
            removedAttachmentPaths = removedAttachmentPaths + attachment.relativePath
        } else {
            store.deleteAttachment(attachment.relativePath)
        }
        statusText = "已移除 ${attachment.displayName}。"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.backgroundTop.copy(alpha = 0.94f),
                        palette.backgroundBottom.copy(alpha = 0.98f),
                    ),
                ),
            ),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            NotesGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(0.76f),
                    ) {
                        Text("课程笔记", style = MaterialTheme.typography.headlineMedium, color = palette.ink)
                        Text(
                            if (initialSeed == null) {
                                "按课程沉淀课堂要点、复习摘要与资料线索。"
                            } else {
                                "已从 ${initialSeed.courseName} 进入，可直接记录本门课的笔记。"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.softText,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    ActionPill("返回", palette.secondary, onClick = onBack)
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryPill(title = "课程", value = allCourseNames.size.toString())
                    SummaryPill(title = "笔记", value = notes.size.toString())
                    SummaryPill(title = "筛选", value = if (selectedCourse.isBlank()) "全部" else "单课")
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(statusText, style = MaterialTheme.typography.bodyMedium, color = palette.softText)
                // B4: 草稿自动保存状态
                if (draftSaveStatus.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(draftSaveStatus, style = MaterialTheme.typography.bodySmall, color = palette.softText.copy(alpha = 0.7f))
                }
            }
        }
        item {
            NotesGlassCard {
                Text("笔记编辑", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = draftCourseName,
                    onValueChange = { draftCourseName = it },
                    label = { Text("课程名称") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CornerShape20,
                    singleLine = true,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    label = { Text("笔记标题") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CornerShape20,
                    singleLine = true,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draftTeacher,
                    onValueChange = { draftTeacher = it },
                    label = { Text("教师") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CornerShape20,
                    singleLine = true,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draftClassroom,
                    onValueChange = { draftClassroom = it },
                    label = { Text("教室") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CornerShape20,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = draftCourseLabel,
                    onValueChange = { draftCourseLabel = it },
                    label = { Text("课内标记") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CornerShape20,
                    singleLine = true,
                )
                Spacer(modifier = Modifier.height(10.dp))
                // B3: 分组选择
                Text("笔记分组", style = MaterialTheme.typography.labelLarge, color = palette.softText)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CourseFilterChip(
                        title = "不分组",
                        selected = draftGroupId == null,
                        onClick = { draftGroupId = null; draftGroupName = "" },
                    )
                    groups.forEach { group ->
                        CourseFilterChip(
                            title = group.name,
                            selected = draftGroupId == group.id,
                            onClick = { draftGroupId = group.id; draftGroupName = group.name },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draftTags,
                    onValueChange = { draftTags = it },
                    label = { Text("标签，支持多个") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CornerShape20,
                    singleLine = true,
                )
                if (currentDraftTags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        currentDraftTags.forEach { tag ->
                            CourseFilterChip(
                                title = "$tag 移除",
                                selected = true,
                                onClick = { toggleDraftTag(tag) },
                            )
                        }
                    }
                }
                if (suggestedDraftTags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("标签建议", style = MaterialTheme.typography.labelLarge, color = palette.softText)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        suggestedDraftTags.forEach { tag ->
                            CourseFilterChip(
                                title = tag,
                                selected = currentDraftTags.contains(tag),
                                onClick = { toggleDraftTag(tag) },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                // B5: 编辑/预览模式切换
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CourseFilterChip(
                        title = "编辑",
                        selected = editMode == "edit",
                        onClick = { editMode = "edit" },
                    )
                    CourseFilterChip(
                        title = "预览",
                        selected = editMode == "preview",
                        onClick = { editMode = "preview" },
                    )
                }
                if (editMode == "edit") {
                    // B5: 快捷格式工具栏
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            "标题" to "## ",
                            "加粗" to "**文本**",
                            "清单" to "- [ ] ",
                            "引用" to "> ",
                            "分割线" to "---",
                            "代码" to "`文本`",
                        ).forEach { (label, insertion) ->
                            ActionPill(label, palette.secondary, onClick = {
                                draftContent = if (draftContent.isBlank()) insertion else "$draftContent\n$insertion"
                            })
                        }
                        ActionPill("知识点", palette.secondary, onClick = {
                            val extract = extractKnowledgePointPreview(draftContent)
                            if (extract.isNotEmpty()) {
                                val newKp = (parsedDraftKnowledgePoints + extract).distinct().joinToString("\n")
                                draftKnowledgePoints = newKp
                            }
                        })
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (editMode == "edit") {
                    OutlinedTextField(
                        value = draftContent,
                        onValueChange = { draftContent = it },
                        label = { Text("正文 (支持 Markdown 格式)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CornerShape24,
                        minLines = 5,
                        maxLines = 10,
                    )
                } else {
                    // B5: Markdown 预览 + 结构面板
                    val headings = remember(draftContent) { extractNoteHeadings(draftContent) }
                    NoteStructurePanel(
                        headings = headings,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    MarkdownPreview(
                        content = draftContent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("资料附件", style = MaterialTheme.typography.labelLarge, color = palette.softText)
                Spacer(modifier = Modifier.height(8.dp))
                ActionPill("选择附件", palette.secondary, onClick = {
                    attachmentPicker.launch(
                            arrayOf(
                                "image/*",
                                "application/pdf",
                                "application/vnd.ms-powerpoint",
                                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                            ),
                        )
                    },
                )
                if (draftAttachments.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        draftAttachments.forEach { attachment ->
                            CourseNoteAttachmentRow(
                                attachment = attachment,
                                available = store.attachmentExists(attachment.relativePath),
                                onOpen = { openAttachment(attachment) },
                                onShare = { shareAttachment(attachment) },
                                onRemove = { removeDraftAttachment(attachment) },
                                // B6: 文本抽取 — 使用 editingNoteId ?: draftNoteId 作为 noteId
                                onParseText = {
                                    val noteId = editingNoteId ?: draftNoteId
                                    if (noteId == null) {
                                        statusText = "请先保存笔记后再抽取附件文本。"
                                    } else {
                                        val updated = store.parseAttachmentText(noteId, attachment)
                                        draftAttachments = draftAttachments.map { if (it.id == attachment.id) updated else it }
                                        statusText = when (updated.parseStatus) {
                                            "parsed" -> "已抽取 ${attachment.displayName} 的文本。"
                                            "unsupported" -> "${attachment.displayName} 格式已保存，暂不支持本地文本抽取。"
                                            "failed" -> "${attachment.displayName} 文本抽取失败。"
                                            else -> "${attachment.displayName} 暂未抽取。"
                                        }
                                    }
                                },
                                onViewText = {
                                    val text = store.loadParsedAttachmentText(attachment)
                                    if (text.isNotBlank()) {
                                        draftParsedText = text
                                        draftParsedAttachmentName = attachment.displayName
                                    } else {
                                        statusText = "解析文本不可用。"
                                    }
                                },
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "支持插入图片、PPT、PDF，保存后可直接打开。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText,
                    )
                }
                // B6: 抽取文本预览区
                if (draftParsedText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("抽取文本 — ${draftParsedAttachmentName}", style = MaterialTheme.typography.labelLarge, color = palette.softText)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        draftParsedText.take(500),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ActionPill("追加到正文", palette.primary, onClick = {
                        draftContent = if (draftContent.isBlank()) draftParsedText else "$draftContent\n\n${draftParsedText}"
                        draftParsedText = ""
                        draftParsedAttachmentName = ""
                    })
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draftKnowledgePoints,
                    onValueChange = { draftKnowledgePoints = it },
                    label = { Text("知识点结构化编辑") },
                    placeholder = { Text("一行一个知识点，或用分号分隔") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CornerShape24,
                    minLines = 4,
                    maxLines = 8,
                )
                if (parsedDraftKnowledgePoints.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("当前知识点", style = MaterialTheme.typography.labelLarge, color = palette.softText)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        parsedDraftKnowledgePoints.forEach { point ->
                            CourseFilterChip(
                                title = "$point 移除",
                                selected = true,
                                onClick = {
                                    draftKnowledgePoints = parsedDraftKnowledgePoints
                                        .filterNot { it == point }
                                        .joinToString("\n")
                                },
                            )
                        }
                    }
                }
                if (suggestedKnowledgePoints.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("知识点建议", style = MaterialTheme.typography.labelLarge, color = palette.softText)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        suggestedKnowledgePoints.forEach { point ->
                            CourseFilterChip(
                                title = point,
                                selected = parsedDraftKnowledgePoints.contains(point),
                                onClick = {
                                    draftKnowledgePoints = (parsedDraftKnowledgePoints + point)
                                        .distinct()
                                        .joinToString("\n")
                                },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ActionPill(
                        text = if (editingNoteId == null) "保存笔记" else "保存修改",
                        background = palette.primary,
                        onClick = ::saveDraft,
                    )
                    ActionPill("清空表单", palette.secondary, onClick = { clearDraft(keepCourse = true) })
                    if (editingNoteId != null) {
                        ActionPill("删除笔记", palette.secondary, onClick = ::deleteEditing)
                    }
                    // D6: 唯一入口——把当前笔记交给日课，一次生成 5–12 张记忆卡与配套题目
                    ActionPill(
                        text = if (memoryCardBusy) "生成记忆卡中…" else "生成记忆卡",
                        background = palette.primary,
                        onClick = {
                            if (memoryCardBusy) return@ActionPill
                            if (draftTitle.isBlank() || draftContent.isBlank()) {
                                statusText = "请先填写笔记标题和正文，再生成记忆卡。"
                                return@ActionPill
                            }
                            // 未保存笔记也使用稳定 id，后续保存会复用同一条 noteId。
                            val noteId = editingNoteId ?: draftNoteId
                                ?: UUID.randomUUID().toString().also { draftNoteId = it }
                            val courseNote = CourseNote(
                                id = noteId,
                                courseName = draftCourseName.trim(),
                                title = draftTitle.trim(),
                                content = draftContent.trim(),
                                teacher = draftTeacher.trim(),
                                classroom = draftClassroom.trim(),
                                courseLabel = draftCourseLabel.trim(),
                                tags = currentDraftTags,
                                knowledgePoints = parsedDraftKnowledgePoints,
                                attachments = draftAttachments,
                                createdAt = System.currentTimeMillis(),
                                updatedAt = System.currentTimeMillis(),
                                groupId = draftGroupId,
                                groupName = draftGroupName,
                            )
                            memoryCardBusy = true
                            statusText = "正在从《${courseNote.title}》生成记忆卡…"
                            scope.launch {
                                generateCardsFromNote(context, courseNote)
                                    .onSuccess { statusText = it.message }
                                    .onFailure { error ->
                                        statusText = "生成记忆卡失败：${error.message ?: "请稍后重试。"}"
                                    }
                                memoryCardBusy = false
                            }
                        },
                    )
                    // B7: 闯关生成
                    ActionPill("生成闯关", palette.secondary, onClick = {
                        val noteId = editingNoteId ?: draftNoteId
                        if (noteId == null && draftTitle.isBlank() && draftContent.isBlank()) {
                            statusText = "请先撰写笔记内容后再生成闯关题。"
                            return@ActionPill
                        }
                        val courseNote = CourseNote(
                            id = noteId ?: UUID.randomUUID().toString(),
                            courseName = draftCourseName.trim(),
                            title = draftTitle.trim(),
                            content = draftContent.trim(),
                            teacher = draftTeacher.trim(),
                            classroom = draftClassroom.trim(),
                            courseLabel = draftCourseLabel.trim(),
                            tags = currentDraftTags,
                            knowledgePoints = parsedDraftKnowledgePoints,
                            attachments = draftAttachments,
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis(),
                            groupId = draftGroupId,
                            groupName = draftGroupName,
                        )
                        val count = store.generateChallenge(courseNote)
                        if (count > 0) {
                            statusText = "已生成 $count 道闯关题。"
                        } else {
                            statusText = "笔记内容不足，无法生成闯关题。"
                        }
                    })
                }
                // B8: 开始闯关按钮
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ActionPill("开始闯关", palette.primary, onClick = {
                        val noteId = editingNoteId ?: draftNoteId
                        val courseNote = CourseNote(
                            id = noteId ?: UUID.randomUUID().toString(),
                            courseName = draftCourseName.trim(),
                            title = draftTitle.trim(),
                            content = draftContent.trim(),
                            teacher = draftTeacher.trim(),
                            classroom = draftClassroom.trim(),
                            courseLabel = draftCourseLabel.trim(),
                            tags = currentDraftTags,
                            knowledgePoints = parsedDraftKnowledgePoints,
                            attachments = draftAttachments,
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis(),
                            groupId = draftGroupId,
                            groupName = draftGroupName,
                        )
                        val result = store.startChallenge(courseNote)
                        if (result != null) {
                            activeChallengeSetId = result.setId
                            activeQuestions = result.questions
                            challengeTitle = result.title
                            challengeStats = result.stats
                            currentQuestionIndex = 0
                            currentAnswer = ""
                            submittedResult = null
                            resultExplanation = ""
                            statusText = "已加载 ${result.questions.size} 道闯关题。"
                        } else {
                            statusText = "笔记内容不足，无法开始闯关。"
                        }
                    })
                }
            }
        }
        // B8: 闯关面板（在编辑卡和分组管理卡之间）
        if (activeChallengeSetId != null) {
            item {
                NoteChallengeSessionPanel(
                    title = challengeTitle,
                    questions = activeQuestions,
                    currentIndex = currentQuestionIndex,
                    userAnswer = currentAnswer,
                    onAnswerChange = { answer -> currentAnswer = answer },
                    onSubmit = {
                        if (currentQuestionIndex < activeQuestions.size) {
                            val q = activeQuestions[currentQuestionIndex]
                            val result = store.submitAnswer(activeChallengeSetId!!, q.id, currentAnswer)
                            if (result != null) {
                                submittedResult = result.isCorrect
                                resultExplanation = buildString {
                                    if (!result.isCorrect) {
                                        append("参考答案：${result.correctAnswer}")
                                    }
                                    if (result.explanation.isNotBlank()) {
                                        if (isNotEmpty()) append(" | ")
                                        append(result.explanation)
                                    }
                                }
                                statusText = if (result.isCorrect) "回答正确！" else "已记录答案。"
                                // 更新统计
                                challengeStats = store.getChallengeStats(activeChallengeSetId!!)
                            }
                        }
                    },
                    onNext = {
                        if (currentQuestionIndex + 1 < activeQuestions.size) {
                            currentQuestionIndex++
                            currentAnswer = ""
                            submittedResult = null
                            resultExplanation = ""
                        } else {
                            // 最后一题，显示完成状态
                            currentQuestionIndex = activeQuestions.size // 触发完成面板
                            challengeStats = store.getChallengeStats(activeChallengeSetId!!)
                        }
                    },
                    onExit = {
                        activeChallengeSetId = null
                        activeQuestions = emptyList()
                        currentQuestionIndex = 0
                        currentAnswer = ""
                        submittedResult = null
                        resultExplanation = ""
                        challengeStats = null
                    },
                    submittedResult = submittedResult,
                    resultExplanation = resultExplanation,
                    stats = challengeStats,
                )
            }
        }
        // B9: 学习数据展示
        item {
            NotesGlassCard {
                Text("学习数据", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                Spacer(modifier = Modifier.height(12.dp))
                // 加载统计数据
                val noteId = editingNoteId ?: draftNoteId
                if (noteId != null) {
                    LaunchedEffect(noteId) {
                        noteStatsList = store.getChallengeStatsForNote(noteId)
                    }
                }
                if (noteStatsList.isEmpty()) {
                    Text(
                        "完成一次笔记闯关后，这里会显示正确率和薄弱点。",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.softText,
                    )
                } else {
                    val totalQ = noteStatsList.sumOf { it.questionCount }
                    val totalA = noteStatsList.sumOf { it.answeredCount }
                    val totalC = noteStatsList.sumOf { it.correctCount }
                    val avgAcc = if (totalA > 0) "%.1f%%".format(totalC.toFloat() / totalA * 100) else "0%"
                    Text("已生成 ${noteStatsList.size} 套闯关", style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                    Text("已答 $totalA / 总题 $totalQ", style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                    Text("正确率 $avgAcc", style = MaterialTheme.typography.bodyMedium, color = palette.primary)
                    val mistakeCount = totalA - totalC
                    if (mistakeCount > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ActionPill("查看错题 ($mistakeCount)", palette.secondary, onClick = {
                            if (noteId != null) {
                                mistakeList = store.getMistakesForNote(noteId)
                                showMistakes = !showMistakes
                            }
                        })
                    }
                }
                // 错题回看
                if (showMistakes && mistakeList.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("错题回看", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                    Spacer(modifier = Modifier.height(8.dp))
                    mistakeList.forEach { m ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = palette.card.copy(alpha = 0.40f),
                            border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.24f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("题干：${m.stem}", style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                                Text("我的答案：${m.userAnswer}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFE53935))
                                Text("参考答案：${m.answer}", style = MaterialTheme.typography.bodySmall, color = palette.primary)
                                if (m.explanation.isNotBlank()) {
                                    Text("解析：${m.explanation}", style = MaterialTheme.typography.bodySmall, color = palette.softText)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    ActionPill("收起错题", palette.secondary, onClick = { showMistakes = false })
                }
                // B10: 生成学习报告
                Spacer(modifier = Modifier.height(10.dp))
                ActionPill("生成学习报告", palette.primary, onClick = {
                    val noteId = editingNoteId ?: draftNoteId
                    if (noteId == null) {
                        statusText = "请先保存笔记后再生成报告。"
                        return@ActionPill
                    }
                    val courseNote = CourseNote(
                        id = noteId,
                        courseName = draftCourseName.trim(),
                        title = draftTitle.trim(),
                        content = draftContent.trim(),
                        teacher = draftTeacher.trim(),
                        classroom = draftClassroom.trim(),
                        courseLabel = draftCourseLabel.trim(),
                        tags = currentDraftTags,
                        knowledgePoints = parsedDraftKnowledgePoints,
                        attachments = draftAttachments,
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                        groupId = draftGroupId,
                        groupName = draftGroupName,
                    )
                    val attachmentSummaries = NoteChallengeReportAssembler.summarizeAttachments(draftAttachments)
                    reportContent = NoteChallengeReportAssembler.assembleReport(
                        note = courseNote,
                        attachmentSummaries = attachmentSummaries,
                        stats = noteStatsList,
                        mistakes = mistakeList,
                    )
                    showReport = true
                    statusText = "已生成笔记学习报告。"
                })
                if (showReport && reportContent.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("学习报告预览", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        reportContent.take(1000),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText,
                        maxLines = 30,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionPill("复制报告", palette.primary, onClick = {
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val clip = android.content.ClipData.newPlainText("学习报告", reportContent)
                            clipboard.setPrimaryClip(clip)
                            statusText = "报告已复制到剪贴板。"
                        })
                        ActionPill("收起报告", palette.secondary, onClick = { showReport = false })
                    }
                }
            }
        }
        // B3: 分组管理卡
        item {
            NotesGlassCard {
                Text("分组管理", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CourseFilterChip(
                        title = "不分组",
                        selected = selectedGroupId == null,
                        onClick = { selectedGroupId = null },
                    )
                    groups.forEach { group ->
                        CourseFilterChip(
                            title = group.name,
                            selected = false,
                            onClick = { selectedGroupId = group.id },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = groupNameInput,
                        onValueChange = { groupNameInput = it },
                        label = { Text("新建分组名称") },
                        modifier = Modifier.fillMaxWidth(0.62f),
                        shape = CornerShape20,
                        singleLine = true,
                    )
                    ActionPill("新建", palette.primary, onClick = {
                        val name = groupNameInput.trim()
                        if (name.isNotBlank()) {
                            store.createGroup(name)
                            groups = store.loadGroups()
                            groupNameInput = ""
                        }
                    })
                    ActionPill("删除分组", palette.secondary, onClick = {
                        val gid = selectedGroupId
                        if (gid != null) {
                            store.deleteGroup(gid)
                            groups = store.loadGroups()
                            selectedGroupId = null
                            // 重新加载笔记
                            notes.clear(); notes.addAll(store.loadNotes())
                        }
                    })
                }
            }
        }
        item {
            NotesGlassCard {
                Text("检索与分组", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    label = { Text("搜索课程、标题、正文或标签") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CornerShape20,
                    singleLine = true,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CourseFilterChip(
                        title = "全部课程",
                        selected = selectedCourse.isBlank(),
                        onClick = { selectedCourse = "" },
                    )
                    allCourseNames.forEach { course ->
                        CourseFilterChip(
                            title = course,
                            selected = selectedCourse == course,
                            onClick = { selectedCourse = course },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("筛选", style = MaterialTheme.typography.labelLarge, color = palette.softText)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("all" to "全部", "pinned" to "置顶", "starred" to "收藏", "archived" to "归档", "deleted" to "回收站").forEach { (mode, label) ->
                        CourseFilterChip(
                            title = label,
                            selected = filterMode == mode,
                            onClick = { filterMode = mode },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("分组筛选", style = MaterialTheme.typography.labelLarge, color = palette.softText)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CourseFilterChip(
                        title = "全部分组",
                        selected = selectedGroupId == null,
                        onClick = { selectedGroupId = null },
                    )
                    groups.forEach { group ->
                        CourseFilterChip(
                            title = group.name,
                            selected = selectedGroupId == group.id,
                            onClick = { selectedGroupId = group.id },
                        )
                    }
                }
            }
        }
        if (groupedNotes.isEmpty()) {
            item {
                NotesGlassCard {
                    Text("暂时还没有匹配到笔记", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        when {
                            notes.isEmpty() -> "可以先从课程详情进入，也可以直接在这里新建。"
                            filterMode == "deleted" -> "回收站中没有已删除的笔记。"
                            filterMode == "archived" -> "没有已归档的笔记。"
                            filterMode == "starred" -> "还没有收藏过笔记。"
                            filterMode == "pinned" -> "还没有置顶的笔记。"
                            else -> "试试切换课程筛选或修改搜索词。"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.softText,
                    )
                }
            }
        } else {
            groupedNotes.forEach { (courseName, courseNotes) ->
                item {
                    Text(courseName, style = MaterialTheme.typography.titleLarge, color = palette.ink)
                }
                items(courseNotes, key = { it.id }) { note ->
                    CourseNoteCard(
                        note = note,
                        onEdit = { startEdit(note) },
                        onOpenAttachment = ::openAttachment,
                        onTogglePin = {
                            persistNotes(notes.toList().map { if (it.id == note.id) it.copy(isPinned = !it.isPinned, updatedAt = System.currentTimeMillis()) else it })
                        },
                        onToggleStar = {
                            persistNotes(notes.toList().map { if (it.id == note.id) it.copy(isStarred = !it.isStarred, updatedAt = System.currentTimeMillis()) else it })
                        },
                        onArchive = {
                            persistNotes(notes.toList().map { if (it.id == note.id) it.copy(isArchived = true, updatedAt = System.currentTimeMillis()) else it })
                        },
                        onRestore = {
                            persistNotes(notes.toList().map { if (it.id == note.id) it.copy(isDeleted = false, isArchived = false, updatedAt = System.currentTimeMillis()) else it })
                        },
                        onDelete = {
                            persistNotes(notes.toList().map { if (it.id == note.id) it.copy(isDeleted = true, updatedAt = System.currentTimeMillis()) else it })
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesGlassCard(content: @Composable ColumnScope.() -> Unit) {
    val palette = PoxiaoThemeState.palette
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 30.dp,
        contentPadding = PaddingValues(18.dp),
        tint = palette.card.copy(alpha = 0.34f),
        borderColor = palette.cardBorder.copy(alpha = 0.82f),
        glowColor = palette.cardGlow.copy(alpha = 0.22f),
        blurRadius = 12.dp,
        refractionHeight = 12.dp,
        refractionAmount = 18.dp,
        content = content,
    )
}

@Composable
private fun SummaryPill(title: String, value: String) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = CornerShape18,
        color = palette.card.copy(alpha = 0.40f),
        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.24f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = palette.softText)
            Text(value, style = MaterialTheme.typography.titleMedium, color = palette.ink)
        }
    }
}

@Composable
private fun CourseFilterChip(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = CornerShape20,
        color = if (selected) palette.primary.copy(alpha = 0.92f) else palette.card.copy(alpha = 0.36f),
        border = BorderStroke(1.dp, if (selected) palette.primary.copy(alpha = 0.2f) else palette.cardBorder),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = title,
            color = if (selected) palette.pillOn else palette.ink,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CourseNoteCard(
    note: CourseNote,
    onEdit: () -> Unit,
    onOpenAttachment: (CourseNoteAttachment) -> Unit,
    onTogglePin: () -> Unit,    // B2
    onToggleStar: () -> Unit,   // B2
    onArchive: () -> Unit,      // B2
    onRestore: () -> Unit,      // B2
    onDelete: () -> Unit,       // B2
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = CornerShape24,
        color = palette.card.copy(alpha = 0.40f),
        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.24f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.76f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(note.title, style = MaterialTheme.typography.titleMedium, color = palette.ink, fontWeight = FontWeight.SemiBold)
                    Text(
                        buildList {
                            if (note.teacher.isNotBlank()) add(note.teacher)
                            if (note.classroom.isNotBlank()) add(note.classroom)
                            if (note.courseLabel.isNotBlank()) add(note.courseLabel)
                            if (note.groupName.isNotBlank()) add("分组：${note.groupName}")
                        }.joinToString(" · ").ifBlank { "本地课程笔记" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.softText,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                ActionPill("编辑", palette.secondary, onClick = onEdit)
            }
            Text(
                note.content,
                style = MaterialTheme.typography.bodyLarge,
                color = PoxiaoThemeState.palette.ink.copy(alpha = 0.86f),
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
            val knowledgePreview = remember(note.knowledgePoints, note.content) {
                if (note.knowledgePoints.isNotEmpty()) note.knowledgePoints.take(3) else extractKnowledgePointPreview(note.content)
            }
            if (knowledgePreview.isNotEmpty()) {
                Text(
                            "知识点：${knowledgePreview.joinToString(" · ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.softText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (note.tags.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    note.tags.forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.card.copy(alpha = 0.32f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(tag, style = MaterialTheme.typography.labelMedium, color = palette.softText)
                        }
                    }
                }
            }
            if (note.attachments.isNotEmpty()) {
                Text(
                    "附件 ${note.attachments.size} 个",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.softText,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    note.attachments.forEach { attachment ->
                        AttachmentChip(
                            title = "${attachment.readableTypeLabel()} · ${attachment.displayName}",
                            onClick = { onOpenAttachment(attachment) },
                        )
                    }
                }
            }
            Text(
                "更新于 ${note.updatedAt.toDisplayTime()}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
            // B2: 笔记操作按钮行
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (note.isDeleted) {
                    ActionPill("恢复", palette.secondary, onClick = onRestore)
                } else {
                    ActionPill(
                        if (note.isPinned) "已置顶" else "置顶",
                        palette.secondary,
                        onClick = onTogglePin,
                    )
                    ActionPill(
                        if (note.isStarred) "已收藏" else "收藏",
                        palette.secondary,
                        onClick = onToggleStar,
                    )
                    if (!note.isArchived) {
                        ActionPill("归档", palette.secondary, onClick = onArchive)
                    }
                    ActionPill("删除", palette.secondary, onClick = onDelete)
                }
            }
        }
    }
}

@Composable
private fun CourseNoteAttachmentRow(
    attachment: CourseNoteAttachment,
    available: Boolean,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRemove: () -> Unit,
    onParseText: () -> Unit = {},      // B6
    onViewText: () -> Unit = {},       // B6
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = CornerShape20,
        color = palette.card.copy(alpha = 0.36f),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.8f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.62f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        attachment.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.ink,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        buildString {
                            append(attachment.readableTypeLabel())
                            append(" · ")
                            append(attachment.sizeBytes.toReadableSize())
                            if (!available) append(" · 文件缺失")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPill("打开", palette.secondary, onClick = onOpen)
                    ActionPill("分享", palette.secondary, onClick = onShare)
                    ActionPill("移除", palette.secondary, onClick = onRemove)
                }
            }
            // B6: 解析状态与操作
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    when (attachment.parseStatus) {
                        "parsed" -> "已抽取"
                        "unsupported" -> "格式已保存"
                        "failed" -> "抽取失败"
                        else -> "未解析"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when (attachment.parseStatus) {
                        "parsed" -> palette.primary
                        "unsupported" -> palette.softText
                        "failed" -> Color(0xFFE53935)
                        else -> palette.softText
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (attachment.parseStatus) {
                        "parsed" -> {
                            ActionPill("查看文本", palette.secondary, onClick = onViewText)
                        }
                        "not_parsed" -> {
                            ActionPill("抽取文本", palette.secondary, onClick = onParseText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentChip(
    title: String,
    onClick: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = CornerShape18,
        color = palette.card.copy(alpha = 0.40f),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.82f)),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = palette.softText,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun Long.toDisplayTime(): String {
    if (this <= 0L) return "刚刚"
    return runCatching {
        DateTimeFormatter.ofPattern("MM月dd日 HH:mm")
            .format(Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDateTime())
    }.getOrDefault("刚刚")
}

private fun Long.toReadableSize(): String {
    if (this <= 0L) return "未知大小"
    val size = this.toDouble()
    return when {
        size >= 1024 * 1024 -> String.format("%.1f MB", size / (1024 * 1024))
        size >= 1024 -> String.format("%.0f KB", size / 1024)
        else -> "${this} B"
    }
}

private fun extractNoteTagSuggestions(
    title: String,
    content: String,
    existingTags: List<String>,
): List<String> {
    val source = "$title\n$content"
    val suggestions = buildList {
        if (source.contains("定义")) add("定义")
        if (source.contains("公式") || source.contains("=") || source.contains("定理")) add("公式")
        if (source.contains("例题") || source.contains("习题")) add("例题")
        if (source.contains("实验") || source.contains("操作")) add("实验")
        if (source.contains("作业")) add("作业")
        if (source.contains("考试") || source.contains("必考", true) || source.contains("重点")) add("重点")
        if (source.contains("难点") || source.contains("证明")) add("难点")
        if (source.contains("易错") || source.contains("错题")) add("错题")
        if (source.contains("总结") || source.contains("结论")) add("总结")
        if (source.contains("复习")) add("复习")
    }
    return suggestions.distinct().filterNot { existingTags.contains(it) }.take(8)
}

private val NOTES_WHITESPACE_REGEX = Regex("\\s+")

private fun extractStructuredKnowledgePoints(
    title: String,
    content: String,
    existingPoints: List<String>,
): List<String> {
    val candidates = mutableListOf<String>()
    if (title.isNotBlank()) candidates += title
    candidates += content
        .replace("\r", "\n")
        .replace("；", "\n")
        .replace(";", "\n")
        .lines()
        .map { it.trim().trimStart('-', '*', '•', '1', '2', '3', '4', '5', '6', '7', '8', '9', '.', '、') }
        .map { it.trim() }
        .filter { it.length >= 4 }
    return candidates
        .map { it.replace(NOTES_WHITESPACE_REGEX, " ").trim() }
        .filter { it.isNotBlank() && it !in existingPoints }
        .distinct()
        .take(6)
}

private fun extractKnowledgePointPreview(content: String): List<String> {
    return content
        .lines()
        .map { it.trim().removePrefix("-").removePrefix("•").trim() }
        .filter { it.isNotBlank() }
        .take(3)
}
