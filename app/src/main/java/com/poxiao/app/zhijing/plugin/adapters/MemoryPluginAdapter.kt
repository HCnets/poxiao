package com.poxiao.app.zhijing.plugin.adapters

import com.poxiao.app.zhijing.domain.algo.KnowledgeCardExtractor
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.zhijing.plugin.api.EvidenceSnapshot
import com.poxiao.app.zhijing.plugin.api.MemoryNote
import com.poxiao.app.zhijing.plugin.api.MemoryNoteSource
import com.poxiao.app.zhijing.plugin.api.MemoryPlugin
import com.poxiao.app.zhijing.plugin.api.ReviewOutcome
import com.poxiao.app.zhijing.plugin.api.ZhijingPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginContext
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginIds
import java.time.LocalDate

/**
 * [MemoryPlugin] 的默认适配器。
 *
 * 包装现有 [ZhijingService]，只做：
 * - 笔记 DTO ↔ KnowledgeCardExtractor.NoteInput；
 * - ZhijingService.SubmitV2Result → [ReviewOutcome]；
 * - ZhijingService.EvidenceResult → [EvidenceSnapshot]。
 *
 * 不修改 ZhijingService，也不触达 Room / Compose。
 */
class MemoryPluginAdapter(
    private val serviceProvider: () -> ZhijingService,
    private val noteSource: MemoryNoteSource = MemoryNoteSource.Empty,
) : MemoryPlugin, ZhijingPlugin {

    private val service: ZhijingService
        get() = serviceProvider()

    override val id: String = ZhijingPluginIds.MEMORY
    override val version: String = ZhijingPluginIds.defaultVersion
    override val dependencies: Set<String> = ZhijingPluginIds.dependencies.getValue(id)

    override suspend fun initialize(context: ZhijingPluginContext) = Unit

    override fun dispose() = Unit

    override suspend fun notes(): List<MemoryNote> =
        runCatching { noteSource.load() }.getOrDefault(emptyList())

    override suspend fun cards(): List<KnowledgeCard> =
        service.listCards().getOrDefault(emptyList())

    override suspend fun generateFromNote(
        noteId: String,
        replaceExisting: Boolean,
    ): Result<List<KnowledgeCard>> {
        val note = notes().firstOrNull { it.id == noteId }
            ?: return Result.failure(
                IllegalStateException("笔记不存在或没有可用内容：$noteId"),
            )
        return generateFromNote(note, replaceExisting)
    }

    override suspend fun generateFromNote(
        note: MemoryNote,
        replaceExisting: Boolean,
    ): Result<List<KnowledgeCard>> {
        if (note.content.isBlank()) {
            return Result.failure(IllegalStateException("这条笔记还没有可抽取的内容。"))
        }
        return service.generateFromNote(
            note = KnowledgeCardExtractor.NoteInput(
                noteId = note.id,
                courseName = note.courseName,
                noteTitle = note.title,
                content = note.content,
                chapter = note.chapter,
            ),
            replaceExisting = replaceExisting,
        )
    }

    override suspend fun questionsForToday(
        targetId: String,
        today: LocalDate,
        limit: Int,
    ): Result<List<Question>> = service.questionsForToday(targetId, today, limit)

    override suspend fun submitAnswer(
        questionId: String,
        grade: ReviewGrade,
        latencyMs: Long,
        now: Long,
        today: LocalDate,
    ): Result<ReviewOutcome> = service
        .submitAnswerV2(questionId, grade, latencyMs, now, today)
        .map { submitted ->
            ReviewOutcome(
                state = submitted.state,
                mastery = submitted.masteryDisplay,
                correct = submitted.correct,
                nextDueAt = submitted.nextDueAt,
                feedback = submitted.feedback,
            )
        }

    override suspend fun evidence(
        targetId: String,
        today: LocalDate,
    ): Result<EvidenceSnapshot> = service.evidence(targetId, today).map { evidence ->
        EvidenceSnapshot(
            target = evidence.target,
            cards = evidence.cards,
            coverage = evidence.coverage,
            averageMastery = evidence.averageMastery,
            todayDone = evidence.todayDone,
            todayTotal = evidence.todayTotal,
            streakDays = evidence.streakDays,
        )
    }
}
