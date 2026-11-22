package com.poxiao.app.zhijing

import com.poxiao.app.zhijing.data.import.GateAction
import com.poxiao.app.zhijing.data.import.ImportRequest
import com.poxiao.app.zhijing.data.import.MarkdownPaperParser
import com.poxiao.app.zhijing.data.import.PaperDeduplicator
import com.poxiao.app.zhijing.data.import.PaperImporter
import com.poxiao.app.zhijing.data.import.PaperMarkup
import com.poxiao.app.zhijing.data.import.PaperQualityGate
import com.poxiao.app.zhijing.domain.paper.CoverageAnalyzer
import com.poxiao.app.zhijing.domain.paper.ExamType
import com.poxiao.app.zhijing.domain.paper.GradingMode
import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import com.poxiao.app.zhijing.domain.paper.MockPaper
import com.poxiao.app.zhijing.domain.paper.MockPaperBuilder
import com.poxiao.app.zhijing.domain.paper.MockPaperRequest
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.poxiao.app.zhijing.domain.paper.QuestionTag
import com.poxiao.app.zhijing.domain.paper.ReviewStatus
import com.poxiao.app.zhijing.domain.paper.SourceType
import com.poxiao.app.zhijing.domain.paper.TagCardLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperImportPipelineTest {

    private val fixedNow = 1_700_000_000_000L
    private val importer = PaperImporter()

    // -----------------------------------------------------------------
    // 1. Golden 全链路
    // -----------------------------------------------------------------

    @Test
    fun `golden paper imports 30 questions and 10 knowledge tags`() {
        val result = importGolden()

        assertEquals(30, result.questions.size)
        assertEquals(30, result.questions.map { it.number }.distinct().size)
        assertEquals(30, result.questions.map { it.id }.distinct().size)
        assertEquals(10, result.questionTags.map { it.tagId }.distinct().size)
        assertEquals(90.0, result.questions.sumOf { it.score }, 0.001)

        assertEquals("数据结构", result.paper.courseName)
        assertEquals(2024, result.paper.year ?: 0)
        assertEquals(ExamType.FINAL, result.paper.examType)
        assertEquals(SourceType.PUBLIC, result.paper.sourceType)
        assertEquals(ParseStatus.PARSED, result.paper.parseStatus)
        assertEquals("paper-md-v1", result.paper.parserVersion)
        assertNotNull(result.paper.fileHash)

        assertEquals(5, result.questions.count { it.type == PaperQuestionType.FILL })
        assertEquals(4, result.questions.count { it.type == PaperQuestionType.MULTI_CHOICE })
        assertEquals(6, result.questions.count { it.type == PaperQuestionType.TRUE_FALSE })
        assertEquals(10, result.questions.count { it.type == PaperQuestionType.CHOICE })

        val question7 = result.questions.first { it.originalNumber == 7 && it.type == PaperQuestionType.CHOICE }
        assertEquals(1, question7.page ?: 0)
        assertEquals("A", question7.answer)

        val fill22 = result.questions.first { it.type == PaperQuestionType.FILL && it.originalNumber == 22 }
        assertEquals(2, fill22.blankCount)
        assertEquals("后进先出；栈顶", fill22.answer)
        assertEquals(listOf("后进先出", "栈顶"), fill22.acceptedAnswers)

        assertEquals(30, result.importJob.questionCount)
        assertEquals(ParseStatus.PARSED, result.importJob.status)
    }

    // -----------------------------------------------------------------
    // 2. 切分：题型段落、题号、选项
    // -----------------------------------------------------------------

    @Test
    fun `segmenter splits sections and extracts option text`() {
        val text = """
            # 切分测试试卷
            - 课程：数据结构
            - 年份：2024

            ## 一、选择题（每题2分，共4分）

            1. 以下哪个是线性表的特点？（2分）
            A. 元素之间没有顺序
            B. 元素之间是一对一关系
            C. 元素之间是多对多关系
            D. 元素之间是随意关系

            2. 栈的插入操作在何处进行？（2分）
            A、栈底
            B、栈顶
            C、任意位置
            D、队尾

            ## 二、填空题（每题2分，共2分）

            1. 队列的特点是____。
        """.trimIndent()

        val parsed = MarkdownPaperParser().parse(text)
        assertEquals(3, parsed.blocks.size)

        val first = parsed.blocks[0]
        assertEquals(PaperQuestionType.CHOICE, first.type)
        assertEquals("一、选择题（每题2分，共4分）", first.sectionTitle)
        assertEquals(4, first.options.size)
        assertEquals("元素之间是一对一关系", first.options[1])
        assertEquals(2.0, first.score, 0.001)
        assertEquals(1, first.number)

        val second = parsed.blocks[1]
        assertEquals("栈顶", second.options[1])
        assertEquals(2.0, second.score, 0.001)

        val third = parsed.blocks[2]
        assertEquals(PaperQuestionType.FILL, third.type)
        assertEquals(1, third.blankCount)
        assertEquals(1, third.number)
    }

    // -----------------------------------------------------------------
    // 3. 答案绑定：题型段落 + 重号题号
    // -----------------------------------------------------------------

    @Test
    fun `answer binder matches questions by section and number`() {
        val text = """
            # 重号绑定测试试卷
            - 课程：数据结构
            - 年份：2023

            ## 一、选择题（每题2分，共2分）

            1. 线性表是一种什么样的数据结构？（2分）
            A. 一对一关系
            B. 多对多关系

            ## 二、判断题（每题1分，共1分）

            1. 队列是一种先进后出的线性表。（1分）

            ## 参考答案

            ### 一、选择题
            1. A

            ### 二、判断题
            1. 错误
        """.trimIndent()

        val result = importer.importMarkdown(ImportRequest(text = text, fileName = "repeat.md", now = fixedNow))
        assertEquals(2, result.questions.size)
        assertEquals(PaperQuestionType.CHOICE, result.questions[0].type)
        assertEquals("A", result.questions[0].answer)
        assertEquals(PaperQuestionType.TRUE_FALSE, result.questions[1].type)
        assertEquals("错误", result.questions[1].answer)
        assertTrue(result.questions[1].acceptedAnswers.contains("错误"))
    }

    // -----------------------------------------------------------------
    // 4. 多答案 / 多空
    // -----------------------------------------------------------------

    @Test
    fun `multi choice and multi blank answers are normalized`() {
        val text = """
            # 多答案测试试卷
            - 课程：数据结构
            - 年份：2024

            ## 一、多选题（每题3分，共3分）

            1. 下列属于图存储结构的有（ ）（3分）
            A. 邻接矩阵
            B. 邻接表
            C. 顺序表

            ## 二、填空题（每题2分，共2分）

            1. 栈的插入端是____，删除端是____。（2分）

            ## 参考答案

            ### 一、多选题
            1. A、B

            ### 二、填空题
            1. (1) 栈顶 (2) 栈顶
        """.trimIndent()

        val result = importer.importMarkdown(ImportRequest(text = text, fileName = "multi.md", now = fixedNow))
        val multi = result.questions.first { it.type == PaperQuestionType.MULTI_CHOICE }
        assertEquals("AB", multi.answer)
        assertTrue(multi.acceptedAnswers.contains("邻接矩阵"))
        assertTrue(multi.acceptedAnswers.contains("邻接表"))

        val fill = result.questions.first { it.type == PaperQuestionType.FILL }
        assertEquals(2, fill.blankCount)
        assertEquals(listOf("栈顶", "栈顶"), fill.acceptedAnswers)
        assertEquals("栈顶；栈顶", fill.answer)
    }

    // -----------------------------------------------------------------
    // 5. 缺答案 → NEEDS_REVIEW
    // -----------------------------------------------------------------

    @Test
    fun `missing answer marks question needs review instead of dropping it`() {
        val text = """
            # 缺答案测试试卷
            - 课程：数据结构

            ## 一、选择题（每题2分，共2分）

            1. 下列关于栈的基本操作的说法，哪一项是正确的？（2分）
            A. 只能在栈底插入
            B. 只能在栈顶插入和删除
        """.trimIndent()

        val result = importer.importMarkdown(ImportRequest(text = text, fileName = "missing.md", now = fixedNow))
        assertEquals(1, result.questions.size)
        val question = result.questions[0]
        assertEquals("", question.answer)
        assertEquals(ReviewStatus.NEEDS_REVIEW, question.reviewStatus)
        assertFalse(question.verified)
        assertTrue(question.parseWarnings.contains("answer_missing"))
        assertTrue(question.parseWarnings.contains("gate_answer_missing"))
        assertTrue(result.qualityReports.any { it.questionId == question.id && it.action == GateAction.REVIEW })
    }

    // -----------------------------------------------------------------
    // 6. 去重
    // -----------------------------------------------------------------

    @Test
    fun `dedup flags numeric variants and keeps unrelated questions`() {
        val deduplicator = PaperDeduplicator()
        val first = "已知线性表长度为 10，求第 3 个元素的位置"
        val numericVariant = "已知线性表长度为 20，求第 5 个元素的位置"
        val unrelated = "简述快速排序的基本思想并分析其平均时间复杂度"

        assertTrue(deduplicator.isDuplicate(first, numericVariant))
        assertFalse(deduplicator.isDuplicate(first, unrelated))
        assertEquals(0, deduplicator.hamming(deduplicator.simHash(first), deduplicator.simHash(first)))

        val questions = listOf(
            sampleQuestion(id = "q1", stem = first, number = 1),
            sampleQuestion(id = "q2", stem = numericVariant, number = 2),
            sampleQuestion(id = "q3", stem = unrelated, number = 3),
            sampleQuestion(id = "q4", stem = "在散列表中，装填因子越大冲突越频繁", number = 4),
        )
        val duplicates = deduplicator.markDuplicates(questions)
        assertEquals("q1", duplicates["q2"])
        assertFalse(duplicates.containsKey("q3"))
        assertFalse(duplicates.containsKey("q4"))
    }

    // -----------------------------------------------------------------
    // 7. 质量闸门
    // -----------------------------------------------------------------

    @Test
    fun `quality gate rejects sensitive and malformed questions but keeps missing answers for review`() {
        val gate = PaperQualityGate()

        val sensitive = sampleQuestion(
            id = "sensitive",
            stem = "这份小抄整理了线性表的全部公式和常考结论",
            options = listOf("甲", "乙"),
            answer = "A",
        )
        assertEquals(GateAction.REJECT, gate.evaluate(sensitive).action)

        val tooFewOptions = sampleQuestion(
            id = "few-options",
            stem = "下列关于线性表的说法哪一项是正确的",
            options = listOf("唯一选项"),
            answer = "A",
        )
        assertEquals(GateAction.REJECT, gate.evaluate(tooFewOptions).action)

        val shortStem = sampleQuestion(
            id = "short",
            stem = "求值",
            options = listOf("甲", "乙"),
            answer = "A",
        )
        assertEquals(GateAction.REJECT, gate.evaluate(shortStem).action)

        val subjectiveAuto = sampleQuestion(
            id = "subjective",
            stem = "已知一棵完全二叉树有 1000 个结点，求叶子结点数",
            type = PaperQuestionType.CALC,
            answer = "500",
            options = emptyList(),
            gradingMode = GradingMode.AUTO,
        )
        val subjectiveReport = gate.evaluate(subjectiveAuto)
        assertEquals(GateAction.REVIEW, subjectiveReport.action)
        assertEquals(GradingMode.MANUAL, subjectiveReport.sanitized.gradingMode)

        val missingAnswer = sampleQuestion(
            id = "missing",
            stem = "下列关于栈的插入和删除操作的说法哪项正确",
            options = listOf("甲", "乙"),
            answer = "",
        )
        assertEquals(GateAction.REVIEW, gate.evaluate(missingAnswer).action)
    }

    // -----------------------------------------------------------------
    // 8. 覆盖统计
    // -----------------------------------------------------------------

    @Test
    fun `coverage counts distinct tags and applies weighted mastery`() {
        val paper2024 = Paper(
            id = "p2024",
            title = "2024 真题",
            courseName = "数据结构",
            year = 2024,
            createdAt = fixedNow,
        )
        val paper2023 = Paper(
            id = "p2023",
            title = "2023 真题",
            courseName = "数据结构",
            year = 2023,
            createdAt = fixedNow,
        )
        val tags = listOf(
            KnowledgeTag(id = "tag1", courseName = "数据结构", chapter = "线性结构", name = "线性表"),
            KnowledgeTag(id = "tag2", courseName = "数据结构", chapter = "线性结构", name = "栈"),
            KnowledgeTag(id = "tag3", courseName = "数据结构", chapter = "树", name = "二叉树"),
        )
        val questions = listOf(
            sampleQuestion(
                id = "q1",
                stem = "线性表的顺序存储与链式存储有何区别",
                paperId = "p2024",
                number = 1,
                score = 5.0,
                type = PaperQuestionType.CHOICE,
                options = listOf("甲", "乙"),
                answer = "A",
            ),
            sampleQuestion(
                id = "q2",
                stem = "栈的插入和删除只能在栈顶进行",
                paperId = "p2023",
                number = 1,
                score = 10.0,
                type = PaperQuestionType.FILL,
                answer = "栈顶；栈底",
                acceptedAnswers = listOf("栈顶", "栈底"),
                blankCount = 2,
            ),
            sampleQuestion(
                id = "q3",
                stem = "证明二叉树的叶子结点数等于度为二的结点数加一",
                paperId = "p2023",
                number = 2,
                score = 8.0,
                type = PaperQuestionType.PROOF,
                answer = "证明过程",
                reviewStatus = ReviewStatus.NEEDS_REVIEW,
                gradingMode = GradingMode.MANUAL,
                verified = false,
            ),
        )
        val questionTags = listOf(
            QuestionTag(questionId = "q1", tagId = "tag1"),
            QuestionTag(questionId = "q2", tagId = "tag1"),
            QuestionTag(questionId = "q2", tagId = "tag2"),
            QuestionTag(questionId = "q3", tagId = "tag3"),
        )
        val links = listOf(
            TagCardLink(tagId = "tag1", cardId = "card1", weight = 1.0, mastery = 0.9),
            TagCardLink(tagId = "tag2", cardId = "card2", weight = 3.0, mastery = 0.4),
        )

        val report = CoverageAnalyzer().analyze(
            papers = listOf(paper2024, paper2023),
            questions = questions,
            tags = tags,
            questionTags = questionTags,
            cardLinks = links,
            masteryThreshold = 0.7,
            courseName = "数据结构",
        )

        assertEquals(3, report.totalTags)
        assertEquals(3, report.coveredTags)
        assertEquals(1.0, report.tagCoverage, 1e-9)
        assertEquals(1, report.masteredTags)
        assertEquals(1.0 / 3.0, report.masteryCoverage, 1e-9)
        assertEquals(0.525, report.weightedMastery, 1e-9)

        val tag1 = report.tags.first { it.tagId == "tag1" }
        assertEquals(2, tag1.questionCount)
        assertEquals(2, tag1.paperCount)
        assertEquals(15.0, tag1.score, 1e-9)
        assertEquals(0.9, tag1.weightedMastery, 1e-9)
        assertTrue(tag1.mastered)

        val tag2 = report.tags.first { it.tagId == "tag2" }
        assertEquals(0.4, tag2.weightedMastery, 1e-9)
        assertFalse(tag2.mastered)

        val tag3 = report.tags.first { it.tagId == "tag3" }
        assertFalse(tag3.hasCardLinks)
        assertFalse(tag3.mastered)

        val chapter = report.chapters.first { it.chapter == "线性结构" }
        assertEquals(2, chapter.tagCount)
        assertEquals(2, chapter.coveredTagCount)
        assertEquals(2, chapter.questionCount)
        assertEquals(15.0, chapter.score, 1e-9)

        assertEquals(23.0, report.totalScore, 1e-9)
        assertEquals(2, report.years.size)
        assertTrue(report.years.any { it.year == 2024 && it.questionCount == 1 })
        assertTrue(report.years.any { it.year == 2023 && it.questionCount == 2 })
        assertEquals(3, report.types.size)
        assertEquals(2, report.weakTags.size)
    }

    // -----------------------------------------------------------------
    // 9. 组卷 + 自动判分 + 主观题 MANUAL
    // -----------------------------------------------------------------

    @Test
    fun `mock builder respects quotas scales scores and grades objective answers`() {
        val paper = Paper(
            id = "paper_build",
            title = "组卷数据源",
            courseName = "数据结构",
            year = 2024,
            createdAt = fixedNow,
        )
        val c1 = sampleQuestion(
            id = "c1",
            stem = "线性表顺序存储的插入操作平均移动多少元素",
            paperId = "paper_build",
            number = 1,
            score = 2.0,
            type = PaperQuestionType.CHOICE,
            options = listOf("甲", "乙", "丙", "丁"),
            answer = "B",
        )
        val c2 = sampleQuestion(
            id = "c2",
            stem = "循环队列中队满条件通常是哪一个表达式",
            paperId = "paper_build",
            number = 2,
            score = 2.0,
            type = PaperQuestionType.CHOICE,
            options = listOf("甲", "乙", "丙", "丁"),
            answer = "A",
        )
        val fill = sampleQuestion(
            id = "f1",
            stem = "栈的插入端是____，删除端是____",
            paperId = "paper_build",
            number = 3,
            score = 4.0,
            type = PaperQuestionType.FILL,
            answer = "栈顶；栈底",
            acceptedAnswers = listOf("栈顶", "栈底"),
            blankCount = 2,
        )
        val trueFalse = sampleQuestion(
            id = "t1",
            stem = "队列是一种先进先出的线性表",
            paperId = "paper_build",
            number = 4,
            score = 1.0,
            type = PaperQuestionType.TRUE_FALSE,
            answer = "正确",
        )
        val calc = sampleQuestion(
            id = "calc1",
            stem = "分析快速排序在最好情况下的递归深度",
            paperId = "paper_build",
            number = 5,
            score = 10.0,
            type = PaperQuestionType.CALC,
            answer = "递归深度为 O(log n)",
            reviewStatus = ReviewStatus.NEEDS_REVIEW,
            gradingMode = GradingMode.MANUAL,
            verified = false,
        )
        val builder = MockPaperBuilder()
        val result = builder.build(
            request = MockPaperRequest(
                title = "模拟卷 A",
                courseName = "数据结构",
                questionCount = 3,
                totalScore = 20.0,
                durationMinutes = 60,
                typeWeights = mapOf(PaperQuestionType.CHOICE to 1.0),
                seed = 7L,
            ),
            papers = listOf(paper),
            questions = listOf(c1, c2, fill, trueFalse, calc),
        )

        assertEquals(3, result.questions.size)
        assertEquals(20.0, result.mockPaper.totalScore, 0.001)
        assertEquals(20.0, result.questions.sumOf { it.score }, 0.001)
        assertEquals(2, result.typeCounts[PaperQuestionType.CHOICE] ?: 0)
        assertEquals(result.questions.map { it.id }, result.mockPaper.questionIds)

        assertTrue(builder.gradeAnswer(c1, "B").correct == true)
        assertTrue(builder.gradeAnswer(c1, "乙").correct == true)
        assertFalse(builder.gradeAnswer(c1, "C").correct == true)
        assertEquals(2.0, builder.gradeAnswer(c1, "B").awardedScore, 0.001)

        assertTrue(builder.gradeAnswer(fill, "栈顶；栈底").correct == true)
        assertFalse(builder.gradeAnswer(fill, "栈底；栈顶").correct == true)

        val manualGrade = builder.gradeAnswer(calc, "任意过程")
        assertTrue(manualGrade.manual)
        assertNull(manualGrade.correct)
        assertEquals(GradingMode.MANUAL, manualGrade.gradingMode)

        val allQuestions = listOf(c1, c2, fill, trueFalse, calc)
        val mockPaper = MockPaper(
            id = "mock_all",
            title = "全题型",
            courseName = "数据结构",
            questionIds = allQuestions.map { it.id },
            totalScore = 19.0,
            durationMinutes = 60,
        )
        val attempt = builder.gradeAttempt(
            mockPaper = mockPaper,
            questions = allQuestions,
            userAnswers = mapOf(
                "c1" to "B",
                "c2" to "A",
                "f1" to "栈顶；栈底",
                "t1" to "正确",
                "calc1" to "随便写写",
            ),
            attemptId = "att1",
            now = fixedNow,
        )
        assertEquals(9.0, attempt.attempt.objectiveScore, 0.001)
        assertEquals(9.0, attempt.attempt.totalScore, 0.001)
        assertEquals(1, attempt.attempt.manualPending)
        assertEquals(5, attempt.answers.size)
        assertEquals(1, attempt.manualQuestions.size)
    }

    @Test
    fun `mock builder can compose across all courses when requested`() {
        val dataPaper = Paper(
            id = "p_data",
            title = "数据结构真题",
            courseName = "数据结构",
            year = 2024,
            createdAt = fixedNow,
        )
        val mathPaper = Paper(
            id = "p_math",
            title = "微积分真题",
            courseName = "微积分",
            year = 2024,
            createdAt = fixedNow,
        )
        val dataQuestion = sampleQuestion(
            id = "q_data",
            stem = "栈的插入端是？",
            paperId = "p_data",
            number = 1,
            score = 5.0,
            options = listOf("栈顶", "栈底"),
            answer = "A",
        )
        val mathQuestion = sampleQuestion(
            id = "q_math",
            stem = "求极限 lim(x->0) sin x / x",
            paperId = "p_math",
            number = 1,
            score = 5.0,
            options = listOf("0", "1"),
            answer = "B",
        )

        val result = MockPaperBuilder().build(
            request = MockPaperRequest(
                title = "综合模拟卷",
                courseName = "",
                questionCount = 2,
                durationMinutes = 60,
                includeAllCourses = true,
            ),
            papers = listOf(dataPaper, mathPaper),
            questions = listOf(dataQuestion, mathQuestion),
        )

        assertEquals(setOf("q_data", "q_math"), result.mockPaper.questionIds.toSet())
        assertEquals(10.0, result.mockPaper.totalScore, 0.001)
    }

    // -----------------------------------------------------------------
    // 10. 页眉页脚 / 跨页
    // -----------------------------------------------------------------

    @Test
    fun `page markers footers and repeated headers are filtered and cross page merges`() {
        val text = """
            # 页眉页脚测试试卷
            - 课程：数据结构

            哈尔滨工业大学（深圳）期末考试试卷
            哈尔滨工业大学（深圳）期末考试试卷
            哈尔滨工业大学（深圳）期末考试试卷

            <!-- page: 1 -->

            ## 一、选择题（每题2分，共6分）

            1. 线性表在顺序存储时插入元素的平均代价是多少？（2分）
            A. n
            B. n/2

            2. 队列的删除操作在何处进行？（2分）
            <!-- page: 2 -->
            A. 队头
            B. 队尾

            3. 散列表的查找效率主要受什么影响？（2分）
            A. 装填因子
            B. 元素个数

            共 2 页
        """.trimIndent()

        val parsed = MarkdownPaperParser().parse(text)
        assertEquals(3, parsed.blocks.size)
        assertTrue(parsed.blocks.none { it.stem.contains("哈尔滨工业大学") })
        assertTrue(parsed.blocks[1].warnings.contains("cross_page_merged"))
        assertEquals(2, parsed.blocks[2].page)
        assertEquals(listOf("队头", "队尾"), parsed.blocks[1].options)
        assertFalse(PaperMarkup.isFooterLine("A. 队头"))
        assertEquals(2, parsed.pageCount)
    }

    // -----------------------------------------------------------------
    // 辅助
    // -----------------------------------------------------------------

    private fun importGolden() = importer.importMarkdown(
        ImportRequest(
            text = loadGolden(),
            fileName = "paper_md_01.md",
            assetPath = "golden/paper_md_01.md",
            syllabus = syllabus(),
            now = fixedNow,
        ),
    )

    private fun loadGolden(): String =
        javaClass.getResourceAsStream("/golden/paper_md_01.md")
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: error("golden file not found: /golden/paper_md_01.md")

    private fun syllabus(): List<KnowledgeTag> = listOf(
        KnowledgeTag(id = "tag_linear", courseName = "数据结构", chapter = "线性表", name = "线性表"),
        KnowledgeTag(id = "tag_stack", courseName = "数据结构", chapter = "栈和队列", name = "栈"),
        KnowledgeTag(id = "tag_queue", courseName = "数据结构", chapter = "栈和队列", name = "队列"),
        KnowledgeTag(id = "tag_tree", courseName = "数据结构", chapter = "树", name = "二叉树"),
        KnowledgeTag(id = "tag_graph", courseName = "数据结构", chapter = "图", name = "图"),
        KnowledgeTag(id = "tag_sort", courseName = "数据结构", chapter = "排序", name = "排序"),
        KnowledgeTag(id = "tag_search", courseName = "数据结构", chapter = "查找", name = "查找"),
        KnowledgeTag(id = "tag_hash", courseName = "数据结构", chapter = "查找", name = "散列表"),
        KnowledgeTag(id = "tag_recursion", courseName = "数据结构", chapter = "递归", name = "递归"),
        KnowledgeTag(id = "tag_dp", courseName = "数据结构", chapter = "动态规划", name = "动态规划"),
    )

    private fun sampleQuestion(
        id: String,
        stem: String,
        paperId: String = "paper_test",
        number: Int = 1,
        type: PaperQuestionType = PaperQuestionType.CHOICE,
        options: List<String> = emptyList(),
        answer: String = "",
        acceptedAnswers: List<String> = emptyList(),
        blankCount: Int = 1,
        score: Double = 5.0,
        reviewStatus: ReviewStatus = ReviewStatus.AUTO_VERIFIED,
        gradingMode: GradingMode = if (type.requiresManualGrading) GradingMode.MANUAL else GradingMode.AUTO,
        verified: Boolean = true,
    ): PaperQuestion = PaperQuestion(
        id = id,
        paperId = paperId,
        number = number,
        type = type,
        stem = stem,
        options = options,
        answer = answer,
        acceptedAnswers = acceptedAnswers,
        blankCount = blankCount,
        score = score,
        reviewStatus = reviewStatus,
        gradingMode = gradingMode,
        verified = verified,
        createdAt = fixedNow,
    )
}
