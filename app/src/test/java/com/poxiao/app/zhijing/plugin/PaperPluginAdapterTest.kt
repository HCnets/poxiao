package com.poxiao.app.zhijing.plugin

import com.poxiao.app.zhijing.domain.paper.ExamType
import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.QuestionTag
import com.poxiao.app.zhijing.domain.paper.ReviewStatus
import com.poxiao.app.zhijing.plugin.adapters.PaperPluginAdapter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperPluginAdapterTest {

    private val fixedNow = 1_700_000_000_000L

    @Test
    fun `paper list aggregates question and covered tag counts`() = runBlocking {
        val repo = FakePaperRepository()
        val paper = paper()
        repo.upsertPaper(paper)
        val q1 = question(id = "q1", number = 1)
        val q2 = question(id = "q2", number = 2)
        repo.upsertQuestions(listOf(q1, q2))
        val tag = KnowledgeTag(
            id = "tag-1",
            courseName = "数据结构",
            chapter = "线性表",
            name = "线性表",
        )
        repo.upsertTags(listOf(tag))
        repo.upsertQuestionTags(
            listOf(
                QuestionTag(questionId = q1.id, tagId = tag.id),
                QuestionTag(questionId = q2.id, tagId = tag.id),
            ),
        )

        val adapter = PaperPluginAdapter(repositoryProvider = { repo })
        val summary = adapter.papers().getOrThrow().single()

        assertEquals(2, summary.questionCount)
        assertEquals(1, summary.totalTagCount)
        assertEquals(1, summary.coveredTagCount)
        assertEquals(1.0, summary.coverage, 0.0001)

        val detail = adapter.paperDetail(paper.id).getOrThrow()
        assertEquals(2, detail.questions.size)
        assertEquals(listOf("线性表"), detail.tagNamesByQuestion.getValue(q1.id))
    }

    @Test
    fun `mock paper build and finish persists attempt and answers`() = runBlocking {
        val repo = FakePaperRepository()
        val paper = paper()
        repo.upsertPaper(paper)
        val q1 = question(id = "q1", number = 1)
        val q2 = question(id = "q2", number = 2)
        repo.upsertQuestions(listOf(q1, q2))

        val adapter = PaperPluginAdapter(repositoryProvider = { repo })
        val built = adapter.buildMockPaper(
            paperId = paper.id,
            questionCount = 2,
            durationMinutes = 90,
            seed = 7L,
        ).getOrThrow()

        assertEquals(2, built.mockPaper.questionIds.size)
        assertNotNull(repo.mockPapers[built.mockPaper.id])

        val session = adapter.loadMockPaper(built.mockPaper.id).getOrThrow()
        assertEquals(2, session.questions.size)

        val finished = adapter.finishMockPaper(
            mockPaperId = built.mockPaper.id,
            questions = session.questions,
            userAnswers = session.questions.associate { it.id to "A" },
            attemptId = "attempt-1",
            now = fixedNow,
        ).getOrThrow()

        assertEquals("attempt-1", finished.attempt.id)
        assertEquals(10.0, finished.attempt.totalScore, 0.0001)
        assertEquals(0, finished.attempt.manualPending)
        assertNotNull(repo.attempts["attempt-1"])
        assertEquals(2, repo.answersFor("attempt-1").size)
    }

    @Test
    fun `markdown import persists paper questions and job`() = runBlocking {
        val repo = FakePaperRepository()
        val adapter = PaperPluginAdapter(repositoryProvider = { repo })

        val outcome = adapter.importMarkdown(
            text = loadGolden(),
            fileName = "paper_md_01.md",
            assetPath = "golden/paper_md_01.md",
            now = fixedNow,
        ).getOrThrow()

        assertEquals(30, outcome.questionCount)
        assertEquals("数据结构", outcome.paper.courseName)
        assertEquals(1, repo.papers.size)
        assertEquals(30, repo.questions.size)
        assertEquals(1, repo.jobs.size)
        assertTrue(adapter.importJobs().isNotEmpty())
    }

    private fun paper(): Paper = Paper(
        id = "paper-1",
        title = "2024 数据结构期末",
        courseName = "数据结构",
        year = 2024,
        examType = ExamType.FINAL,
        fileHash = "hash-1",
    )

    private fun question(id: String, number: Int): PaperQuestion = PaperQuestion(
        id = id,
        paperId = "paper-1",
        number = number,
        type = PaperQuestionType.CHOICE,
        stem = "第 $number 题：线性表插入的平均移动次数？",
        options = listOf("n", "n/2", "n+1", "1"),
        answer = "A",
        score = 5.0,
        reviewStatus = ReviewStatus.APPROVED,
        verified = true,
    )

    private fun loadGolden(): String =
        javaClass.getResourceAsStream("/golden/paper_md_01.md")
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: error("golden file not found: /golden/paper_md_01.md")
}
