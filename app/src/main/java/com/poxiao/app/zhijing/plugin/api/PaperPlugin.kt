package com.poxiao.app.zhijing.plugin.api

import com.poxiao.app.zhijing.domain.paper.CoverageReport
import com.poxiao.app.zhijing.domain.paper.ImportJob
import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import com.poxiao.app.zhijing.domain.paper.MockAttemptResult
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.MockPaperResult
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.QuestionGrade

/** 列表页一行：试卷 + 题数 + 考点覆盖计数。 */
data class PaperSummary(
    val paper: Paper,
    val questionCount: Int,
    val coveredTagCount: Int,
    val totalTagCount: Int,
) {
    /** 0..1；没有考点大纲时为 0。 */
    val coverage: Double
        get() = if (totalTagCount <= 0) 0.0 else coveredTagCount.toDouble() / totalTagCount
}

/** 原卷详情：题目 + 每题考点名。 */
data class PaperDetail(
    val paper: Paper,
    val questions: List<PaperQuestion>,
    val tagNamesByQuestion: Map<String, List<String>>,
)

/** 覆盖分析结果。 */
data class PaperCoverage(
    val paper: Paper,
    val report: CoverageReport,
)

/** 打开一份模拟卷所需的全部数据。 */
data class MockPaperSession(
    val mockPaper: MockPaper,
    val questions: List<PaperQuestion>,
)

/** 导入结果摘要；不暴露 data.import.ImportResult。 */
data class PaperImportOutcome(
    val job: ImportJob,
    val paper: Paper,
    val questionCount: Int,
    val warnings: List<String>,
)

/**
 * 真题门面：列表、原卷、覆盖、组卷、模拟判分、Markdown 导入。
 *
 * 复用 domain.paper 的模型与算法结果（MockPaperResult / MockAttemptResult），
 * 不暴露 Room / DAO / data.import 内部类型。
 */
interface PaperPlugin {

    suspend fun papers(courseName: String? = null): Result<List<PaperSummary>>

    suspend fun paperDetail(paperId: String): Result<PaperDetail>

    suspend fun coverage(paperId: String): Result<PaperCoverage>

    suspend fun mockPapers(courseName: String? = null): Result<List<MockPaper>>

    /**
     * 组卷并持久化 MockPaper。
     *
     * 题目必须来自该 paper；不足时返回失败，与现有 ViewModel 行为一致。
     */
    suspend fun buildMockPaper(
        paperId: String,
        questionCount: Int = 20,
        durationMinutes: Int = 90,
        seed: Long = 20_261_121L,
    ): Result<MockPaperResult>

    suspend fun loadMockPaper(mockPaperId: String): Result<MockPaperSession>

    /** 单题即时判分（纯函数，不写库）。 */
    fun gradeAnswer(question: PaperQuestion, userAnswer: String): QuestionGrade

    /** 整卷判分并保存 attempt / answers。 */
    suspend fun finishMockPaper(
        mockPaperId: String,
        questions: List<PaperQuestion>,
        userAnswers: Map<String, String>,
        attemptId: String? = null,
        now: Long = System.currentTimeMillis(),
    ): Result<MockAttemptResult>

    /**
     * 导入 Markdown/TXT 文本并落库。
     *
     * [syllabus] 为空表示使用规则标注；非空时先写考点再写题目标注。
     */
    suspend fun importMarkdown(
        text: String,
        fileName: String,
        assetPath: String = "",
        syllabus: List<KnowledgeTag> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): Result<PaperImportOutcome>

    suspend fun importJobs(limit: Int = 50): List<ImportJob>
}
