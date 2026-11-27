package com.poxiao.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.R
import com.poxiao.app.data.local.AppDatabase
import com.poxiao.app.data.local.entity.ChallengeQuestionEntity
import com.poxiao.app.data.local.entity.ChallengeWrongQuestionEntity
import com.poxiao.app.notes.CourseNote
import com.poxiao.app.notes.CourseNoteAttachment
import com.poxiao.app.notes.CourseNoteSeed
import com.poxiao.app.notes.CourseNoteStore
import com.poxiao.app.notes.formatNoteAttachmentSize
import com.poxiao.app.notes.openCourseNoteAttachment
import com.poxiao.app.notes.readableTypeLabel
import com.poxiao.app.notes.shareCourseNoteAttachment
import com.poxiao.app.zhijing.data.ZhijingRuntime
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.integration.generateCardsFromNote
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val NBlue = Color(0xFF3B7DF8)
private val NBlueDeep = Color(0xFF1F5FE0)
private val NBlueSoft = Color(0xFFEAF2FF)
private val NGreen = Color(0xFF4FAE74)
private val NGreenSoft = Color(0xFFE8F7EE)
private val NOrange = Color(0xFFF08A4B)
private val NOrangeSoft = Color(0xFFFFF0E2)
private val NRed = Color(0xFFE05A5A)
private val NRedSoft = Color(0xFFFDE8E8)
private val NPurple = Color(0xFF8B6FD6)
private val NPurpleSoft = Color(0xFFF0EBFF)
private val NInk = Color(0xFF17233A)
private val NSoft = Color(0xFF6B7890)
private val NBg = Color(0xFFF5F9FF)
private val NCard = Color.White
private val NLine = Color(0xFFE6EDF7)
private val nTime = DateTimeFormatter.ofPattern("M月d日 HH:mm")

private enum class NotesRoute { List, Detail, Editor, Generate, Wrong }

private data class NoteStat(val cards: Int = 0, val wrong: Int = 0)

private data class WrongRowData(
    val wrong: ChallengeWrongQuestionEntity,
    val question: ChallengeQuestionEntity?,
)

@Composable
internal fun CampusNotesHost(
    initialSeed: CourseNoteSeed? = null,
    onBack: () -> Unit,
    onOpenTodayLearning: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val store = remember { CourseNoteStore(context) }
    val notes = remember { mutableStateListOf<CourseNote>().also { it.addAll(store.loadNotes().filter { note -> !note.isDeleted }) } }
    var route by remember { mutableStateOf<NotesRoute>(NotesRoute.List) }
    var activeId by remember { mutableStateOf<String?>(null) }
    var stats by remember { mutableStateOf<Map<String, NoteStat>>(emptyMap()) }
    var cardTitlesByNote by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var seed by remember { mutableStateOf(initialSeed) }
    val scope = rememberCoroutineScope()

    fun reload() {
        notes.clear()
        notes.addAll(store.loadNotes().filter { !it.isDeleted })
    }

    fun addAttachments(uris: List<Uri>) {
        val id = activeId ?: return
        if (uris.isEmpty()) return
        val imported = store.importAttachments(id, uris)
        if (imported.isEmpty()) return
        store.saveNotes(
            store.loadNotes().map { note ->
                if (note.id == id) {
                    note.copy(
                        attachments = note.attachments + imported,
                        updatedAt = System.currentTimeMillis(),
                    )
                } else {
                    note
                }
            },
        )
        reload()
    }

    fun removeAttachment(attachment: CourseNoteAttachment) {
        val id = activeId ?: return
        store.deleteAttachment(attachment.relativePath)
        store.saveNotes(
            store.loadNotes().map { note ->
                if (note.id == id) {
                    note.copy(
                        attachments = note.attachments.filterNot { it.id == attachment.id },
                        updatedAt = System.currentTimeMillis(),
                    )
                } else {
                    note
                }
            },
        )
        reload()
    }

    LaunchedEffect(notes.size, notes.map { it.updatedAt }.sum()) {
        val service = ZhijingRuntime.service(context.applicationContext)
        val loaded = withContext(Dispatchers.IO) {
            val cards = runCatching { service.listCards().getOrDefault(emptyList()) }.getOrDefault(emptyList())
            val cardCounts = cards.groupBy { it.noteId }.mapValues { it.value.size }
            val cardTitles = cards.groupBy { it.noteId }.mapValues { entry -> entry.value.map { it.title } }
            val dao = AppDatabase.getInstance(context.applicationContext).challengeDao()
            val noteStats = notes.associate { note ->
                note.id to NoteStat(
                    cards = cardCounts[note.id] ?: 0,
                    wrong = runCatching { dao.getUnresolvedWrongQuestionCount(note.id) }.getOrDefault(0),
                )
            }
            noteStats to cardTitles
        }
        stats = loaded.first
        cardTitlesByNote = loaded.second
    }

    LaunchedEffect(initialSeed) {
        if (initialSeed != null) {
            val matched = notes.firstOrNull { it.courseName == initialSeed.courseName }
            if (matched != null) {
                activeId = matched.id
                route = NotesRoute.Detail
            }
        }
    }

    val active = notes.firstOrNull { it.id == activeId }

    when (route) {
        NotesRoute.List -> NotesListPage(
            notes = notes,
            stats = stats,
            seed = seed,
            onBack = onBack,
            onCreate = { seed = null; activeId = null; route = NotesRoute.Editor },
            onOpen = { note -> activeId = note.id; route = NotesRoute.Detail },
            onImport = { note ->
                store.saveNotes(store.loadNotes() + note)
                reload()
                activeId = note.id
                route = NotesRoute.Detail
            },
            onEdit = { note -> activeId = note.id; route = NotesRoute.Editor },
            onTogglePinned = { note ->
                store.togglePinned(note.id)
                reload()
            },
            onDelete = { note ->
                store.saveNotes(store.loadNotes().map { if (it.id == note.id) it.copy(isDeleted = true, updatedAt = System.currentTimeMillis()) else it })
                reload()
            },
            modifier = modifier,
        )

        NotesRoute.Detail -> {
            if (active == null) {
                NotesMissingPage(onBack = { route = NotesRoute.List }, modifier = modifier)
            } else {
                NoteDetailPage(
                    note = active,
                    stat = stats[active.id] ?: NoteStat(),
                    knowledgePoints = cardTitlesByNote[active.id].orEmpty().ifEmpty { active.knowledgePoints },
                    onBack = { route = NotesRoute.List; activeId = null },
                    onEdit = { route = NotesRoute.Editor },
                    onGenerate = { route = NotesRoute.Generate },
                    onWrong = { route = NotesRoute.Wrong },
                    onOpenDaily = onOpenTodayLearning,
                    onImportAttachments = ::addAttachments,
                    onDeleteAttachment = ::removeAttachment,
                    onOpenAttachment = { attachment ->
                        runCatching {
                            val file = store.resolveAttachmentFile(attachment.relativePath)
                            context.openCourseNoteAttachment(file, attachment.mimeType, attachment.displayName)
                        }
                    },
                    onShareAttachment = { attachment ->
                        runCatching {
                            val file = store.resolveAttachmentFile(attachment.relativePath)
                            context.shareCourseNoteAttachment(file, attachment.mimeType, attachment.displayName)
                        }
                    },
                    modifier = modifier,
                )
            }
        }

        NotesRoute.Editor -> NotesEditorPage(
            note = active,
            seed = seed,
            onBack = { route = NotesRoute.List; seed = null },
            onSave = { note ->
                val all = store.loadNotes().filter { it.id != note.id } + note
                store.saveNotes(all)
                reload()
                activeId = note.id
                seed = null
                route = NotesRoute.Detail
            },
            modifier = modifier,
        )

        NotesRoute.Generate -> {
            if (active == null) {
                NotesMissingPage(onBack = { route = NotesRoute.List }, modifier = modifier)
            } else {
                NoteGeneratePage(
                    note = active,
                    onBack = { route = NotesRoute.Detail },
                    onOpenDaily = onOpenTodayLearning,
                    onWrong = { route = NotesRoute.Wrong },
                    modifier = modifier,
                )
            }
        }

        NotesRoute.Wrong -> {
            if (active == null) {
                NotesMissingPage(onBack = { route = NotesRoute.List }, modifier = modifier)
            } else {
                NoteWrongPage(
                    note = active,
                    onBack = { route = NotesRoute.Detail },
                    onGenerate = { route = NotesRoute.Generate },
                    modifier = modifier,
                )
            }
        }
    }
}

@Composable
private fun NotesListPage(
    notes: List<CourseNote>,
    stats: Map<String, NoteStat>,
    seed: CourseNoteSeed?,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onOpen: (CourseNote) -> Unit,
    onImport: (CourseNote) -> Unit,
    onEdit: (CourseNote) -> Unit,
    onTogglePinned: (CourseNote) -> Unit,
    onDelete: (CourseNote) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf(seed?.focusTitle.orEmpty()) }
    var course by remember { mutableStateOf(seed?.courseName?.ifBlank { null }) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "导入笔记"
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            if (text.isNotBlank()) {
                val now = System.currentTimeMillis()
                onImport(
                    CourseNote(
                        id = "note-${UUID.randomUUID()}",
                        courseName = "导入笔记",
                        title = name,
                        content = text.take(20000),
                        teacher = "",
                        classroom = "",
                        courseLabel = "导入",
                        tags = listOf("导入"),
                        knowledgePoints = emptyList(),
                        attachments = emptyList(),
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            } else {
                Toast.makeText(context, "没有读到文本内容", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val courses = notes.map { it.courseName }.filter { it.isNotBlank() }.distinct().sorted()
    val filtered = notes.filter { note ->
        (course == null || note.courseName == course) &&
            (search.isBlank() || note.title.contains(search, true) || note.courseName.contains(search, true))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(NBg),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            NotesHero(
                onBack = onBack,
                onCreate = onCreate,
                onImport = { picker.launch(arrayOf("text/*", "application/pdf", "application/octet-stream")) },
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = NCard,
                ) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = NSoft) },
                        placeholder = { Text("搜索课程或笔记标题...", fontSize = 10.sp) },
                        shape = RoundedCornerShape(14.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(NCard).clickable { }.padding(horizontal = 9.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = "筛选", tint = NSoft, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("筛选", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NSoft))
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NoteCourseChip("全部课程", course == null) { course = null }
                courses.forEach { item -> NoteCourseChip(item, course == item) { course = item } }
                NoteCourseChip("其他", course == "其他") { course = "其他" }
            }
        }
        if (filtered.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(18.dp)).background(NCard).padding(vertical = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = NSoft, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("还没有课程笔记", style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NInk))
                    Text("新建一条，或从文件导入。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NSoft))
                }
            }
        } else {
            items(filtered, key = { it.id }) { note ->
                NoteListCard(
                    note = note,
                    stat = stats[note.id] ?: NoteStat(),
                    onOpen = { onOpen(note) },
                    onEdit = { onEdit(note) },
                    onPin = { onTogglePinned(note) },
                    onDelete = { onDelete(note) },
                )
            }
        }
    }
}

@Composable
private fun NotesHero(onBack: () -> Unit, onCreate: () -> Unit, onImport: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().height(280.dp)) {
        Image(
            painter = painterResource(R.drawable.home_campus_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x22FFFFFF), Color(0x66F5F9FF), NBg))))
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 14.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = NInk) }
                Text("返回首页", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = NSoft), modifier = Modifier.weight(1f))
                Text("南工破晓", style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NInk))
            }
            Text("课程笔记", style = androidx.compose.ui.text.TextStyle(fontSize = 29.sp, fontWeight = FontWeight.ExtraBold, color = NInk))
            Text("记录知识，沉淀成长。", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = NSoft))
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NoteActionCard("新建笔记", "记录新的知识点", Icons.Rounded.Add, NBlue, NBlueSoft, onCreate, Modifier.weight(1f))
                    NoteActionCard("导入笔记", "从文件快速导入", Icons.Outlined.UploadFile, NGreen, NGreenSoft, onImport, Modifier.weight(1f))
                }
                Image(
                    painter = painterResource(R.drawable.todo_mascot),
                    contentDescription = null,
                    modifier = Modifier.width(92.dp).height(120.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}

@Composable
private fun NoteActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(NCard.copy(alpha = 0.94f)).clickable(onClick = onClick).padding(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NInk),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = NSoft),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NoteCourseChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NBlue else Color.White.copy(alpha = 0.9f),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) Color.White else NInk,
            ),
        )
    }
}

@Composable
private fun NoteListCard(
    note: CourseNote,
    stat: NoteStat,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val accent = courseAccent(note.courseName)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(18.dp)).background(NCard).clickable(onClick = onOpen).padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(note.title, modifier = Modifier.weight(1f), style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatNoteTime(note.updatedAt), style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft))
            }
            Text(note.courseName, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft))
            Spacer(Modifier.height(4.dp))
            Text(
                note.content.replace("\n", " ").take(46),
                style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NSoft),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Description, contentDescription = null, tint = NBlue, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("${stat.cards} 张知识卡", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = NRed, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("${stat.wrong} 道错题", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft))
                }
            }
        }
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.size(26.dp)) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "更多", tint = NSoft, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("编辑笔记") }, onClick = { menu = false; onEdit() })
                DropdownMenuItem(text = { Text(if (note.isPinned) "取消置顶" else "置顶") }, onClick = { menu = false; onPin() })
                DropdownMenuItem(text = { Text("删除", color = NRed) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
private fun NoteDetailPage(
    note: CourseNote,
    stat: NoteStat,
    knowledgePoints: List<String>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onGenerate: () -> Unit,
    onWrong: () -> Unit,
    onOpenDaily: () -> Unit,
    onImportAttachments: (List<Uri>) -> Unit,
    onDeleteAttachment: (CourseNoteAttachment) -> Unit,
    onOpenAttachment: (CourseNoteAttachment) -> Unit,
    onShareAttachment: (CourseNoteAttachment) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showKnowledge by remember { mutableStateOf(false) }
    var showAttachments by remember { mutableStateOf(false) }
    var showMindMap by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportAttachments(listOf(uri))
    }
    LazyColumn(
        modifier = modifier.fillMaxSize().background(NBg),
        contentPadding = PaddingValues(bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth().height(240.dp)) {
                Image(painter = painterResource(R.drawable.home_campus_hero), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0xAAF5F9FF), NBg))))
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = NInk) }
                        Text("返回笔记列表", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = NSoft), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(note.title, style = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = NInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(note.courseName, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NSoft))
                            Spacer(Modifier.height(6.dp))
                            Text(note.content.replace("\n", " ").take(60), style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NSoft), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("📄 ${stat.cards} 张知识卡", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft))
                                Text("✕ ${stat.wrong} 道错题", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft))
                            }
                        }
                        Image(painter = painterResource(R.drawable.todo_mascot), contentDescription = null, modifier = Modifier.width(100.dp).height(126.dp), contentScale = ContentScale.Fit)
                    }
                }
            }
        }
        item {
            NoteRow(Icons.Outlined.Description, "正文", "查看和编辑笔记正文内容") { onEdit() }
            NoteRow(Icons.Rounded.MenuBook, "知识点", "提炼核心知识点，构建知识体系") { showKnowledge = true }
            NoteRow(Icons.Outlined.AttachFile, "附件", "查看和管理相关文档、图片等附件") { showAttachments = true }
            NoteRow(Icons.Rounded.AutoAwesome, "生成知识卡", "基于笔记内容，智能生成知识卡片", badge = "AI 生成", onClick = onGenerate)
            NoteRow(Icons.Outlined.Close, "错题回看", "查看从笔记中整理的错题，强化薄弱环节", badge = "${stat.wrong} 道错题", tint = NRed, onClick = onWrong)
            NoteRow(Icons.Outlined.CalendarMonth, "打开今日学习", "打开今日学习，把这张笔记排进今天", tint = NOrange, onClick = onOpenDaily)
            NoteRow(Icons.Rounded.Star, "思维导图", "基于知识卡生成结构化导图", badge = "AI 生成") { showMindMap = true }
            NoteRow(Icons.Rounded.School, "更多功能", "导出、分享或复制这张笔记") { showMore = true }
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(NCard).padding(14.dp)) {
                Text("学习数据", style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NInk))
                Spacer(Modifier.height(8.dp))
                Row {
                    DetailMetric("${stat.cards}", "知识卡片", NBlue, Modifier.weight(1f))
                    DetailMetric("${stat.wrong}", "错题数量", NRed, Modifier.weight(1f))
                    DetailMetric("${stat.cards * 2}", "学习分钟", NGreen, Modifier.weight(1f))
                    DetailMetric(if (stat.cards > 0) "92%" else "—", "掌握度", NPurple, Modifier.weight(1f))
                }
            }
        }
        item {
            Button(
                onClick = onGenerate,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NBlue),
            ) {
                Text("开始学习", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }

    if (showKnowledge) {
        AlertDialog(
            onDismissRequest = { showKnowledge = false },
            title = { Text("知识点") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (knowledgePoints.isEmpty()) {
                        Text("还没有提炼知识点。生成知识卡后会自动整理。", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = NSoft))
                        TextButton(onClick = { showKnowledge = false; onGenerate() }) { Text("去生成知识卡") }
                    } else {
                        knowledgePoints.forEachIndexed { index, point ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text("${index + 1}.", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NBlue))
                                Spacer(Modifier.width(6.dp))
                                Text(point, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, lineHeight = 17.sp, color = NInk))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showKnowledge = false }) { Text("关闭") } },
        )
    }

    if (showAttachments) {
        AlertDialog(
            onDismissRequest = { showAttachments = false },
            title = { Text("附件") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (note.attachments.isEmpty()) {
                        Text("还没有附件。", style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = NSoft))
                    } else {
                        note.attachments.forEach { attachment ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = NBlue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(attachment.displayName, style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${attachment.readableTypeLabel()} · ${formatNoteAttachmentSize(attachment.sizeBytes)}", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft))
                                }
                                TextButton(onClick = { onOpenAttachment(attachment) }) { Text("打开", fontSize = 9.sp) }
                                TextButton(onClick = { onShareAttachment(attachment) }) { Text("分享", fontSize = 9.sp) }
                                TextButton(onClick = { onDeleteAttachment(attachment) }) { Text("删除", fontSize = 9.sp, color = NRed) }
                            }
                        }
                    }
                    TextButton(onClick = { attachmentPicker.launch(arrayOf("*/*")) }) { Text("+ 添加附件") }
                }
            },
            confirmButton = { TextButton(onClick = { showAttachments = false }) { Text("关闭") } },
        )
    }

    if (showMindMap) {
        val branches = knowledgePoints.ifEmpty { listOf("生成知识卡后自动生成导图") }
        AlertDialog(
            onDismissRequest = { showMindMap = false },
            title = { Text("思维导图") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(note.title, style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NInk))
                    branches.forEachIndexed { index, branch ->
                        Text(
                            if (index == branches.lastIndex) "└─ $branch" else "├─ $branch",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, lineHeight = 17.sp, color = NSoft),
                        )
                    }
                    if (knowledgePoints.isEmpty()) {
                        TextButton(onClick = { showMindMap = false; onGenerate() }) { Text("去生成知识卡") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMindMap = false }) { Text("关闭") } },
        )
    }

    if (showMore) {
        fun shareText() {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, note.title)
                putExtra(Intent.EXTRA_TEXT, "${note.title}\n\n${note.content}")
            }
            runCatching { context.startActivity(Intent.createChooser(intent, "分享笔记")) }
        }
        fun copyText() {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(note.title, note.content))
            Toast.makeText(context, "已复制正文", Toast.LENGTH_SHORT).show()
        }
        AlertDialog(
            onDismissRequest = { showMore = false },
            title = { Text("更多功能") },
            text = {
                Column {
                    TextButton(onClick = { showMore = false; shareText() }, modifier = Modifier.fillMaxWidth()) {
                        Text("分享笔记", modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(onClick = { copyText() }, modifier = Modifier.fillMaxWidth()) {
                        Text("复制正文", modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(onClick = { showMore = false; onEdit() }, modifier = Modifier.fillMaxWidth()) {
                        Text("编辑正文", modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMore = false }) { Text("关闭") } },
        )
    }
}

@Composable
private fun NoteRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    tint: Color = NBlue,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(14.dp)).background(NCard).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NInk))
            Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (badge != null) {
            Text(badge, modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(NBlueSoft).padding(horizontal = 6.dp, vertical = 3.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = NBlueDeep))
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NSoft, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun DetailMetric(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = color))
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = NSoft))
    }
}

@Composable
private fun NoteGeneratePage(
    note: CourseNote,
    onBack: () -> Unit,
    onOpenDaily: () -> Unit,
    onWrong: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var generation by remember { mutableIntStateOf(0) }
    var generating by remember { mutableStateOf(true) }
    var progress by remember { mutableFloatStateOf(0f) }
    var cards by remember { mutableStateOf<List<KnowledgeCard>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(generating) {
        while (generating && progress < 0.9f) {
            delay(180)
            progress = (progress + 0.035f).coerceAtMost(0.9f)
        }
    }
    LaunchedEffect(note.id, generation) {
        generating = true
        progress = 0f
        error = null
        val result = withContext(Dispatchers.IO) { generateCardsFromNote(context.applicationContext, note, replaceExisting = true) }
        result.onSuccess { cards = it.cards; progress = 1f; generating = false }
            .onFailure { error = it.message; progress = 1f; generating = false }
    }

    fun shareCards() {
        if (cards.isEmpty()) {
            Toast.makeText(context, "还没有可分享的知识卡", Toast.LENGTH_SHORT).show()
            return
        }
        val body = cards.joinToString("\n\n") { card -> "【${card.title}】\n${card.summary}" }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${note.title} · 知识卡")
            putExtra(Intent.EXTRA_TEXT, body)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "分享知识卡")) }
    }
    LazyColumn(
        modifier = modifier.fillMaxSize().background(NBg),
        contentPadding = PaddingValues(bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth().height(180.dp)) {
                Image(painter = painterResource(R.drawable.home_campus_hero), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0xBBF5F9FF), NBg))))
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = NInk) }
                        Text("返回笔记", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NSoft))
                    }
                    Text("生成知识卡", style = androidx.compose.ui.text.TextStyle(fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = NInk))
                    Text("提炼核心知识，助你高效记忆。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NSoft))
                }
                Image(
                    painter = painterResource(R.drawable.todo_mascot),
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp).width(92.dp).height(112.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(NCard).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(NBlueSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Description, contentDescription = null, tint = NBlue, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(note.title, style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${note.courseName} · ${cards.size} 张知识卡", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft))
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NSoft, modifier = Modifier.size(14.dp))
            }
        }
        if (generating) {
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(NCard).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NBlue, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                when {
                                    progress < 0.25f -> "正在提取正文…"
                                    progress < 0.55f -> "正在识别核心概念…"
                                    progress < 0.8f -> "正在生成可判分题…"
                                    else -> "正在校验出处…"
                                },
                                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NInk),
                            )
                            Text("已生成 ${cards.size} 张知识卡", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft))
                        }
                        Text("${(progress * 100).toInt()}%", style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NBlueDeep))
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = NBlue,
                        trackColor = NBlueSoft,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
            }
        }
        error?.let {
            item {
                Text(it, modifier = Modifier.padding(horizontal = 14.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NRedSoft).padding(12.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = NRed))
            }
        }
        if (cards.isNotEmpty()) {
            item {
                Text("结果预览", modifier = Modifier.padding(horizontal = 14.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = NInk))
            }
            val preview = cards.take(3)
            items(preview.size) { index ->
                val card = preview[index]
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(NCard).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("概念", modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(NBlueSoft).padding(horizontal = 6.dp, vertical = 3.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NBlueDeep))
                        Spacer(Modifier.weight(1f))
                        Text("${index + 1}/${preview.size}", style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(card.title, style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = NInk))
                    Text(card.summary, style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, lineHeight = 17.sp, color = NSoft), maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { generation++ },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = NInk),
                ) { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp)); Text("重新生成", fontSize = 11.sp) }
                Button(
                    onClick = onOpenDaily,
                    enabled = cards.isNotEmpty(),
                    modifier = Modifier.weight(1.35f).height(46.dp),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NBlueDeep),
                ) { Text("去今日学习复习", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(NCard).padding(14.dp)) {
                Text("知识卡操作", style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NInk))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GenerationTile("分享知识卡", "发送到其他应用", Icons.Outlined.UploadFile, NBlue, NBlueSoft, Modifier.weight(1f)) { shareCards() }
                    GenerationTile("查看错题", "巩固薄弱点", Icons.Outlined.Insights, NGreen, NGreenSoft, Modifier.weight(1f)) { onWrong() }
                }
            }
        }
    }
}

@Composable
private fun GenerationTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(modifier = modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFFF8FAFD)).clickable(onClick = onClick).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.width(6.dp))
        Column {
            Text(title, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = NInk))
            Text(subtitle, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = NSoft), maxLines = 1)
        }
    }
}

@Composable
private fun NoteWrongPage(
    note: CourseNote,
    onBack: () -> Unit,
    onGenerate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var rows by remember { mutableStateOf<List<WrongRowData>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(note.id) {
        rows = withContext(Dispatchers.IO) {
            runCatching {
                val dao = AppDatabase.getInstance(context.applicationContext).challengeDao()
                val wrongs = dao.getWrongQuestionsByNoteId(note.id).first()
                val byLevel = wrongs.map { it.levelId }.distinct().associateWith { levelId ->
                    runCatching { dao.getQuestionsByLevelId(levelId).first() }.getOrDefault(emptyList())
                }
                wrongs.map { wrong -> WrongRowData(wrong, byLevel[wrong.levelId]?.firstOrNull { it.id == wrong.questionId }) }
            }.getOrDefault(emptyList())
        }
        loading = false
    }
    var filter by remember { mutableStateOf("全部错题") }
    val unresolved = rows.count { !it.wrong.resolved }
    val resolved = rows.count { it.wrong.resolved }
    val accuracy = if (rows.isEmpty()) 0 else (resolved * 100 / rows.size)
    val filteredRows = rows.filter { row ->
        when (filter) {
            "待订正" -> !row.wrong.resolved
            "已订正" -> row.wrong.resolved
            note.courseName.ifBlank { "本课程" } -> true
            else -> true
        }
    }
    LazyColumn(
        modifier = modifier.fillMaxSize().background(NBg),
        contentPadding = PaddingValues(bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth().height(230.dp)) {
                Image(painter = painterResource(R.drawable.home_campus_hero), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0xAAF5F9FF), NBg))))
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = NInk) }
                        Text("返回笔记", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NSoft), modifier = Modifier.weight(1f))
                        Text("南工破晓", style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NInk))
                    }
                    Text("错题回看", style = androidx.compose.ui.text.TextStyle(fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = NInk))
                    Text("直面错题，查漏补缺，稳步提升。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NSoft))
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(16.dp)).background(NCard).padding(10.dp)) {
                        WrongMetric("$unresolved", "待订正", NRed, Modifier.weight(1f))
                        WrongMetric("$resolved", "已订正", NBlue, Modifier.weight(1f))
                        WrongMetric("$accuracy%", "正确率", NOrange, Modifier.weight(1f))
                        WrongMetric("${rows.size}", "全部错题", NPurple, Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NoteCourseChip("全部错题", filter == "全部错题") { filter = "全部错题" }
                NoteCourseChip("待订正", filter == "待订正") { filter = "待订正" }
                NoteCourseChip("已订正", filter == "已订正") { filter = "已订正" }
                NoteCourseChip(note.courseName.ifBlank { "本课程" }, filter == note.courseName.ifBlank { "本课程" }) {
                    filter = note.courseName.ifBlank { "本课程" }
                }
            }
        }
        if (loading) {
            item { Text("正在加载错题…", modifier = Modifier.padding(18.dp), style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = NSoft)) }
        } else if (rows.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(NCard).padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = NGreen, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("还没有错题记录", style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NInk))
                    Text("完成一次知识卡练习后，错题会自动出现在这里。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NSoft), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onGenerate,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NBlueDeep),
                    ) { Text("去生成知识卡", fontSize = 10.sp) }
                }
            }
        } else if (filteredRows.isEmpty()) {
            item {
                Text(
                    "当前筛选下没有错题。",
                    modifier = Modifier.padding(18.dp),
                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = NSoft),
                )
            }
        } else {
            items(filteredRows.size, key = { filteredRows[it].wrong.id }) { index ->
                val row = filteredRows[index]
                WrongCard(row = row, courseName = note.courseName)
            }
        }
    }
}

@Composable
private fun WrongMetric(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = color))
        Text(label, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = NSoft))
    }
}

@Composable
private fun WrongCard(row: WrongRowData, courseName: String) {
    val wrong = row.wrong
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(15.dp)).background(NCard).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                row.question?.stem?.take(34) ?: "题目 ${wrong.questionId.take(12)}",
                modifier = Modifier.weight(1f),
                style = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NInk),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (wrong.resolved) "已订正" else "待订正",
                modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(if (wrong.resolved) NGreenSoft else NRedSoft).padding(horizontal = 6.dp, vertical = 3.dp),
                style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, fontWeight = FontWeight.Bold, color = if (wrong.resolved) NGreen else NRed),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(courseName.ifBlank { "课程笔记" }, style = androidx.compose.ui.text.TextStyle(fontSize = 7.sp, color = NSoft))
        Spacer(Modifier.height(4.dp))
        Text("你的答案：${wrong.userAnswer.ifBlank { "—" }}", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NRed), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("正确答案：${wrong.correctAnswer.ifBlank { "—" }}", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NGreen), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (wrong.explanation.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(wrong.explanation, style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, color = NSoft), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(5.dp))
        Text(
            if (wrong.resolved) "查看解析" else "重新做题",
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (wrong.resolved) NBlueSoft else NBlue).padding(horizontal = 9.dp, vertical = 5.dp),
            style = androidx.compose.ui.text.TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = if (wrong.resolved) NBlueDeep else Color.White),
        )
    }
}

@Composable
private fun NotesEditorPage(
    note: CourseNote?,
    seed: CourseNoteSeed?,
    onBack: () -> Unit,
    onSave: (CourseNote) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var title by remember(note?.id) { mutableStateOf(note?.title ?: seed?.focusTitle.orEmpty()) }
    var course by remember(note?.id) { mutableStateOf(note?.courseName ?: seed?.courseName.orEmpty()) }
    var content by remember(note?.id) { mutableStateOf(note?.content.orEmpty()) }
    LazyColumn(
        modifier = modifier.fillMaxSize().background(NBg).imePadding(),
        contentPadding = PaddingValues(bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                Image(painter = painterResource(R.drawable.home_campus_hero), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x22FFFFFF), Color(0xAAF5F9FF), NBg))))
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = NInk) }
                        Text(if (note == null) "新建笔记" else "编辑笔记", style = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = NInk))
                    }
                    Text("把知识写下来，复习才有据可依。", style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, color = NSoft), modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(NCard).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth(), label = { Text("笔记标题") }, singleLine = true, shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = course, onValueChange = { course = it }, modifier = Modifier.fillMaxWidth(), label = { Text("课程") }, singleLine = true, shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = content, onValueChange = { content = it }, modifier = Modifier.fillMaxWidth().height(260.dp), label = { Text("正文") }, placeholder = { Text("记录定义、定理、例题与自己的理解…") }, shape = RoundedCornerShape(10.dp))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onBack, modifier = Modifier.weight(1f).height(46.dp), shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5FB), contentColor = NInk)) { Text("取消", fontSize = 11.sp) }
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            Toast.makeText(context, "请填写笔记标题", Toast.LENGTH_SHORT).show()
                        } else {
                            val now = System.currentTimeMillis()
                            onSave(
                                CourseNote(
                                    id = note?.id ?: "note-${UUID.randomUUID()}",
                                    courseName = course.ifBlank { "未分类" },
                                    title = title.trim(),
                                    content = content.trim(),
                                    teacher = note?.teacher ?: seed?.teacher.orEmpty(),
                                    classroom = note?.classroom ?: seed?.classroom.orEmpty(),
                                    courseLabel = note?.courseLabel ?: seed?.courseLabel.orEmpty(),
                                    tags = note?.tags ?: emptyList(),
                                    knowledgePoints = note?.knowledgePoints ?: emptyList(),
                                    attachments = note?.attachments ?: emptyList(),
                                    createdAt = note?.createdAt ?: now,
                                    updatedAt = now,
                                    groupId = note?.groupId,
                                    groupName = note?.groupName.orEmpty(),
                                    isPinned = note?.isPinned ?: false,
                                    isStarred = note?.isStarred ?: false,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.weight(1.4f).height(46.dp),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NBlueDeep),
                ) { Text(if (note == null) "保存笔记" else "保存修改", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun NotesMissingPage(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize().background(NBg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("笔记不存在或已删除", style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = NInk))
        TextButton(onClick = onBack) { Text("返回笔记列表") }
    }
}

private fun courseAccent(course: String): Color = when (course.hashCode().mod(5)) {
    0 -> NBlue
    1 -> NGreen
    2 -> NOrange
    3 -> NPurple
    else -> Color(0xFF39B8A8)
}

private fun formatNoteTime(millis: Long): String =
    runCatching { Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime().format(nTime) }
        .getOrDefault("刚刚")
