package com.poxiao.app.zhijing.integration

import android.content.Context
import com.poxiao.app.notes.CourseNote
import com.poxiao.app.notes.CourseNoteStore
import com.poxiao.app.zhijing.data.ZhijingRuntime
import com.poxiao.app.zhijing.domain.algo.KnowledgeCardExtractor
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.zhijing.ui.NoteOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 笔记 → 日课 桥。
 *
 * 只读课程笔记（复用 [CourseNoteStore]，不改现有笔记页面、不改笔记实体）：
 * - [toZhijingNoteInput] 把 [CourseNote] 转成知识卡抽取器需要的 [KnowledgeCardExtractor.NoteInput]；
 * - [noteOptionsFrom] 是纯函数过滤层：剔除已删除、空内容的笔记；
 * - [loadNotesForZhijing] 在 IO 线程读真实笔记库，失败时返回空列表而不是抛错；
 * - [generateCardsFromNote] 把一条真实 [CourseNote] 交给现有
 *   [ZhijingService.generateFromNote]，一次生成 5–12 张知识卡与配套题目。
 *
 * 章节推断优先级：courseLabel > groupName > null（交给抽取器按标题识别）。
 */
fun CourseNote.toZhijingNoteInput(): KnowledgeCardExtractor.NoteInput {
    val inputCourse = courseName.trim().ifBlank { "未分类课程" }
    val inputTitle = title.trim().ifBlank { "未命名笔记" }
    return KnowledgeCardExtractor.NoteInput(
        noteId = id.ifBlank { fallbackNoteId(inputCourse, inputTitle) },
        courseName = inputCourse,
        noteTitle = inputTitle,
        content = content,
        chapter = listOf(courseLabel, groupName)
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() },
    )
}

/** 笔记 → 日课笔记选择器的一行。字段与现有 ViewModel 的映射保持一致。 */
fun CourseNote.toNoteOption(): NoteOption = NoteOption(
    id = id,
    courseName = courseName,
    title = title,
    content = content,
)

/**
 * 纯函数：过滤并排序笔记。
 *
 * 过滤规则与 ZhijingViewModel 现有逻辑一致：删除的、内容为空的都不进选择器；
 * 排序用 updatedAt 倒序，最近编辑的排前面，保证"今天写的那条"第一眼可见。
 */
fun noteOptionsFrom(notes: List<CourseNote>): List<NoteOption> = notes
    .asSequence()
    .filter { !it.isDeleted }
    .filter { it.content.isNotBlank() }
    .sortedWith(compareByDescending<CourseNote> { it.updatedAt }.thenByDescending { it.createdAt })
    .map { it.toNoteOption() }
    .toList()

/** 异步读取课程笔记；任何 IO/数据库异常都降级为空列表，由 UI 展示空态。 */
suspend fun loadNotesForZhijing(context: Context): List<NoteOption> = withContext(Dispatchers.IO) {
    runCatching { CourseNoteStore(context.applicationContext).loadNotes() }
        .map(::noteOptionsFrom)
        .getOrDefault(emptyList())
}

/**
 * 一次"笔记 → 记忆卡"的结果。
 *
 * [cards] 直接来自 [ZhijingService.generateFromNote]：该服务已经完成
 * 知识卡抽取、题目生成与落库，因此本桥不重复实现任何算法。
 * 抽取器目标区间为 [KnowledgeCardExtractor.MIN_CARDS]–[KnowledgeCardExtractor.MAX_CARDS]；
 * 正文过短时可能少于下限，用 [message] 如实提示，绝不补造卡片。
 */
data class NoteCardGenerationResult(
    val noteId: String,
    val noteTitle: String,
    val cards: List<KnowledgeCard>,
) {
    val cardCount: Int get() = cards.size

    val inTargetRange: Boolean
        get() = cardCount in KnowledgeCardExtractor.MIN_CARDS..KnowledgeCardExtractor.MAX_CARDS

    /** 可直接展示给用户的一句话结果。 */
    val message: String
        get() = when {
            cardCount == 0 -> "这条笔记还没有可抽取的知识点。补一段定义、定理或结论再试。"
            cardCount < KnowledgeCardExtractor.MIN_CARDS ->
                "已从《$noteTitle》生成 $cardCount 张记忆卡（正文偏少，建议再补几条定义或定理）。"
            else -> "已从《$noteTitle》生成 $cardCount 张记忆卡和配套题目。"
        }
}

/**
 * 用真实的 [ZhijingService] 从一条真实课程笔记生成知识卡与题目。
 *
 * - 只复用现有 [ZhijingService.generateFromNote]，不另起抽取/出题实现；
 * - [replaceExisting] 与现有日课页一致：默认先清掉该笔记旧卡，重复点击不会堆叠；
 * - 失败时返回 [Result.failure]，由笔记页展示可读错误。
 */
suspend fun generateCardsFromNote(
    note: CourseNote,
    service: ZhijingService,
    replaceExisting: Boolean = true,
): Result<NoteCardGenerationResult> = runCatching {
    if (note.content.isBlank()) {
        throw IllegalArgumentException("这条笔记还没有正文，先写几条定义或结论再生成记忆卡。")
    }
    val input = note.toZhijingNoteInput()
    val cards = service.generateFromNote(input, replaceExisting).getOrThrow()
    if (cards.isEmpty()) {
        throw IllegalStateException("这条笔记还没有可抽取的知识点。补一段定义、定理或结论再试。")
    }
    NoteCardGenerationResult(
        noteId = input.noteId,
        noteTitle = input.noteTitle,
        cards = cards,
    )
}

/** 生产入口：取运行时单例并在 IO 线程执行，笔记页可直接调用。 */
suspend fun generateCardsFromNote(
    context: Context,
    note: CourseNote,
    replaceExisting: Boolean = true,
): Result<NoteCardGenerationResult> = withContext(Dispatchers.IO) {
    generateCardsFromNote(
        note = note,
        service = ZhijingRuntime.service(context.applicationContext),
        replaceExisting = replaceExisting,
    )
}

private fun fallbackNoteId(courseName: String, title: String): String {
    val raw = "$courseName#$title"
    return "note_" + raw.hashCode().toUInt().toString(16)
}
