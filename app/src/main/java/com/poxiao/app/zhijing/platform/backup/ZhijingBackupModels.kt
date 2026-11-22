package com.poxiao.app.zhijing.platform.backup

import com.poxiao.app.zhijing.data.local.entity.AnswerRecordEntity
import com.poxiao.app.zhijing.data.local.entity.ExamPointEntity
import com.poxiao.app.zhijing.data.local.entity.ExamTargetEntity
import com.poxiao.app.zhijing.data.local.entity.ImportJobEntity
import com.poxiao.app.zhijing.data.local.entity.KnowledgeCardEntity
import com.poxiao.app.zhijing.data.local.entity.KnowledgeTagEntity
import com.poxiao.app.zhijing.data.local.entity.MemoryStateEntity
import com.poxiao.app.zhijing.data.local.entity.MockAnswerEntity
import com.poxiao.app.zhijing.data.local.entity.MockAttemptEntity
import com.poxiao.app.zhijing.data.local.entity.MockPaperEntity
import com.poxiao.app.zhijing.data.local.entity.PaperEntity
import com.poxiao.app.zhijing.data.local.entity.PaperQuestionEntity
import com.poxiao.app.zhijing.data.local.entity.PlanItemEntity
import com.poxiao.app.zhijing.data.local.entity.PlanItemV2Entity
import com.poxiao.app.zhijing.data.local.entity.QuestionEntity
import com.poxiao.app.zhijing.data.local.entity.QuestionTagEntity
import com.poxiao.app.zhijing.data.local.entity.ReviewLogEntity
import com.poxiao.app.zhijing.data.local.entity.TagCardLinkEntity
import java.io.File

/**
 * 知径备份快照。
 *
 * 只包含知径独立库 `zhijing.db` 中的 19 张表；
 * **不包含**主库 `AppDatabase` 的笔记、任务、课表等数据，也永远不应包含。
 *
 * 快照直接复用 Room 实体：实体是纯 Kotlin data class，
 * 在 JVM 测试里可以直接构造，不需要 Android Context；生产适配器负责读写 DAO。
 */
data class ZhijingBackupSnapshot(
    // 学习引擎（v1）
    val targets: List<ExamTargetEntity> = emptyList(),
    val examPoints: List<ExamPointEntity> = emptyList(),
    val cards: List<KnowledgeCardEntity> = emptyList(),
    val questions: List<QuestionEntity> = emptyList(),
    val memoryStates: List<MemoryStateEntity> = emptyList(),
    val answers: List<AnswerRecordEntity> = emptyList(),
    val planItems: List<PlanItemEntity> = emptyList(),
    // v2：复习日志、计划 v2、拖拽审计
    val reviewLogs: List<ReviewLogEntity> = emptyList(),
    val planV2: List<PlanItemV2Entity> = emptyList(),
    val planOverrides: List<PlanOverrideBackup> = emptyList(),
    // v2：真题库
    val papers: List<PaperEntity> = emptyList(),
    val paperQuestions: List<PaperQuestionEntity> = emptyList(),
    val paperTags: List<KnowledgeTagEntity> = emptyList(),
    val paperTagCards: List<TagCardLinkEntity> = emptyList(),
    val paperQuestionTags: List<QuestionTagEntity> = emptyList(),
    val mockPapers: List<MockPaperEntity> = emptyList(),
    val mockAttempts: List<MockAttemptEntity> = emptyList(),
    val mockAnswers: List<MockAnswerEntity> = emptyList(),
    val importJobs: List<ImportJobEntity> = emptyList(),
) {
    val counts: ZhijingBackupCounts get() = ZhijingBackupCounts.of(this)

    fun isEmpty(): Boolean = counts.total == 0
}

/**
 * 拖拽审计记录的备份形态。
 *
 * 不备份自增 `rowId`：它只服务 DAO 级撤销与清理，恢复时由 SQLite 重新分配；
 * `targetId + sourceId + sequence` 才是领域层可定位的业务键。
 */
data class PlanOverrideBackup(
    val targetId: String,
    val sourceId: String,
    val fromDateEpochDay: Long,
    val toDateEpochDay: Long,
    val fromStartMinute: Int,
    val toStartMinute: Int,
    val sequence: Long,
    val undoneAt: Long?,
)

/** 每张表的行数，用于导出摘要、恢复报告与 UI 展示。 */
data class ZhijingBackupCounts(
    val targets: Int = 0,
    val examPoints: Int = 0,
    val cards: Int = 0,
    val questions: Int = 0,
    val memoryStates: Int = 0,
    val answers: Int = 0,
    val planItems: Int = 0,
    val reviewLogs: Int = 0,
    val planV2: Int = 0,
    val planOverrides: Int = 0,
    val papers: Int = 0,
    val paperQuestions: Int = 0,
    val paperTags: Int = 0,
    val paperTagCards: Int = 0,
    val paperQuestionTags: Int = 0,
    val mockPapers: Int = 0,
    val mockAttempts: Int = 0,
    val mockAnswers: Int = 0,
    val importJobs: Int = 0,
) {
    val total: Int
        get() = targets + examPoints + cards + questions + memoryStates + answers + planItems +
            reviewLogs + planV2 + planOverrides + papers + paperQuestions + paperTags +
            paperTagCards + paperQuestionTags + mockPapers + mockAttempts + mockAnswers + importJobs

    companion object {
        fun of(snapshot: ZhijingBackupSnapshot): ZhijingBackupCounts = ZhijingBackupCounts(
            targets = snapshot.targets.size,
            examPoints = snapshot.examPoints.size,
            cards = snapshot.cards.size,
            questions = snapshot.questions.size,
            memoryStates = snapshot.memoryStates.size,
            answers = snapshot.answers.size,
            planItems = snapshot.planItems.size,
            reviewLogs = snapshot.reviewLogs.size,
            planV2 = snapshot.planV2.size,
            planOverrides = snapshot.planOverrides.size,
            papers = snapshot.papers.size,
            paperQuestions = snapshot.paperQuestions.size,
            paperTags = snapshot.paperTags.size,
            paperTagCards = snapshot.paperTagCards.size,
            paperQuestionTags = snapshot.paperQuestionTags.size,
            mockPapers = snapshot.mockPapers.size,
            mockAttempts = snapshot.mockAttempts.size,
            mockAnswers = snapshot.mockAnswers.size,
            importJobs = snapshot.importJobs.size,
        )
    }
}

/** 只读校验结果，不写数据库。 */
data class ZhijingBackupSummary(
    val format: String,
    val schemaVersion: Int,
    val exportedAt: Long,
    val counts: ZhijingBackupCounts,
)

/** 恢复成功后的报告。 */
data class ZhijingRestoreReport(
    val schemaVersion: Int,
    val exportedAt: Long,
    val replacedAll: Boolean,
    val counts: ZhijingBackupCounts,
) {
    val restoredRows: Int get() = counts.total
}

/** 删除成功后的报告；计数来自删除前的快照。 */
data class ZhijingDeleteReport(
    val deletedRows: Int,
    val deletedCounts: ZhijingBackupCounts,
)

/** 导出到文件的结果。 */
data class ZhijingExportResult(
    val file: File,
    val bytes: Long,
    val summary: ZhijingBackupSummary,
)
