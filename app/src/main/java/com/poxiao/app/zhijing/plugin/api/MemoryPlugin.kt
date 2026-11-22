package com.poxiao.app.zhijing.plugin.api

import com.poxiao.app.zhijing.domain.model.CardEvidence
import com.poxiao.app.zhijing.domain.model.ExamCoverage
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import java.time.LocalDate

/**
 * 笔记里可供出题的最小视图。
 *
 * 刻意不复用 `com.poxiao.app.notes.CourseNote`：该模型定义在 Compose 页面文件里，
 * 属于 UI 层。笔记读取由调用方注入 [MemoryNoteSource]，插件 api 不 import UI。
 */
data class MemoryNote(
    val id: String,
    val courseName: String,
    val title: String,
    val content: String,
    val chapter: String? = null,
)

/** 一次作答的稳定返回值，替代对 ZhijingService.SubmitV2Result 的直接依赖。 */
data class ReviewOutcome(
    val state: MemoryState,
    val mastery: Double,
    val correct: Boolean,
    val nextDueAt: Long,
    val feedback: String,
)

/** 证据页快照；字段与既有 EvidenceResult 对齐，但不暴露具体服务类型。 */
data class EvidenceSnapshot(
    val target: ExamTarget,
    val cards: List<CardEvidence>,
    val coverage: ExamCoverage,
    val averageMastery: Double,
    val todayDone: Int,
    val todayTotal: Int,
    val streakDays: Int,
)

/**
 * 笔记读取端口。
 *
 * 宿主默认不接线（避免 plugin 包 import notes UI 文件），
 * 调用方可在构造 Host 时注入自己的实现。
 */
fun interface MemoryNoteSource {
    suspend fun load(): List<MemoryNote>

    companion object {
        val Empty: MemoryNoteSource = MemoryNoteSource { emptyList() }
    }
}

/**
 * 记忆/知识点门面：笔记出卡、今日题目、作答、证据。
 *
 * 只依赖 domain.model 与 api 内的 DTO；不出现 Room / Compose / ViewModel。
 */
interface MemoryPlugin {

    /** 可用笔记；读取失败时返回空列表。 */
    suspend fun notes(): List<MemoryNote>

    /** 全部知识卡；读取失败时返回空列表。 */
    suspend fun cards(): List<KnowledgeCard>

    /** 按 noteId 在 [MemoryNoteSource] 中查找并生成知识卡。 */
    suspend fun generateFromNote(
        noteId: String,
        replaceExisting: Boolean = true,
    ): Result<List<KnowledgeCard>>

    /** 直接对调用方已有的笔记生成知识卡（不需要 note source）。 */
    suspend fun generateFromNote(
        note: MemoryNote,
        replaceExisting: Boolean = true,
    ): Result<List<KnowledgeCard>>

    /** 今日题队列；与 ZhijingService.questionsForToday 语义一致。 */
    suspend fun questionsForToday(
        targetId: String,
        today: LocalDate = LocalDate.now(),
        limit: Int = 20,
    ): Result<List<Question>>

    /** 提交作答并更新记忆状态；返回 UI 可直接展示的反馈。 */
    suspend fun submitAnswer(
        questionId: String,
        grade: ReviewGrade,
        latencyMs: Long,
        now: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now(),
    ): Result<ReviewOutcome>

    /** 掌握度、真题覆盖、今日完成与连续天数。 */
    suspend fun evidence(
        targetId: String,
        today: LocalDate = LocalDate.now(),
    ): Result<EvidenceSnapshot>
}
