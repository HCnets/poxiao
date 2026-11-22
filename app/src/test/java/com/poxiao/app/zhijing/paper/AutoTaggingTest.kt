package com.poxiao.app.zhijing.paper

import com.poxiao.app.zhijing.data.import.AutoTagDeriver
import com.poxiao.app.zhijing.data.import.ImportRequest
import com.poxiao.app.zhijing.data.import.PaperImporter
import com.poxiao.app.zhijing.domain.paper.CoverageAnalyzer
import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoTaggingTest {

    private val structured = """
        # 数据结构练习卷
        - 课程：数据结构

        ## 第一章 线性表

        ## 一、选择题（每题2分，共6分）

        1. 线性表的顺序存储结构支持随机访问吗？（2分）
        A. 支持
        B. 不支持

        2. 线性表的链式存储结构在插入时需要移动元素吗？（2分）
        A. 需要
        B. 不需要

        3. 线性表的顺序存储和链式存储相比较，哪个查找更快？（2分）
        A. 顺序存储
        B. 链式存储

        ## 第二章 栈和队列

        ## 一、选择题（每题2分，共4分）

        1. 栈的插入和删除操作只能在栈顶进行吗？（2分）
        A. 是
        B. 否

        2. 队列的删除操作在队头进行吗？（2分）
        A. 是
        B. 否
    """.trimIndent()

    @Test
    fun `structured user paper without syllabus gets heading and term tags`() {
        val result = PaperImporter().importMarkdown(
            ImportRequest(text = structured, fileName = "user.md", now = PaperTestFixtures.FIXED_NOW, autoTag = true),
        )
        assertEquals(5, result.questions.size)
        assertTrue(result.tags.any { it.name == "线性表" })
        assertTrue(result.tags.any { it.name == "栈和队列" })
        assertTrue(result.tags.all { it.id.startsWith("tag_auto_") })
        assertTrue(result.headings.any { it.text.contains("第一章") })

        val headingLinks = result.questionTags.filter { it.source == "auto_heading" }
        assertTrue(headingLinks.isNotEmpty())
        assertTrue(result.questionTags.all { it.confidence in 0.0..1.0 })
        assertEquals(5, result.questionTags.map { it.questionId }.distinct().size)
    }

    @Test
    fun `coverage is no longer empty for well structured user paper`() {
        val result = PaperImporter().importMarkdown(
            ImportRequest(text = structured, fileName = "user.md", now = PaperTestFixtures.FIXED_NOW, autoTag = true),
        )
        val coverage = CoverageAnalyzer().analyze(
            papers = listOf(result.paper),
            questions = result.questions,
            tags = result.tags,
            questionTags = result.questionTags,
        )
        assertTrue(coverage.totalTags >= 2)
        assertTrue(coverage.coveredTags >= 2)
        assertTrue(coverage.tagCoverage > 0.0)
        assertTrue(coverage.tags.any { it.tagName == "线性表" && it.questionCount >= 2 })
    }

    @Test
    fun `tag ids and aliases are deterministic`() {
        val first = PaperImporter().importMarkdown(
            ImportRequest(text = structured, fileName = "user.md", now = 1000L, autoTag = true),
        )
        val second = PaperImporter().importMarkdown(
            ImportRequest(text = structured, fileName = "user.md", now = 2000L, autoTag = true),
        )
        assertEquals(first.tags.map { it.id }.sorted(), second.tags.map { it.id }.sorted())
        assertEquals(
            first.questionTags.map { it.tagId to it.questionId }.sortedBy { it.second + it.first },
            second.questionTags.map { it.tagId to it.questionId }.sortedBy { it.second + it.first },
        )
        val linear = first.tags.first { it.name == "线性表" }
        assertTrue(linear.aliases.any { it.contains("第一章") })
        assertEquals("第一章 线性表", linear.chapter)
    }

    @Test
    fun `explicit point line becomes high confidence tag`() {
        val text = """
            # 考点练习
            - 课程：数据结构

            1. 二叉树的中序遍历顺序是什么？（2分）
            A. 左根右
            B. 根左右
            考点：二叉树
        """.trimIndent()
        val result = PaperImporter().importMarkdown(
            ImportRequest(text = text, fileName = "point.md", now = PaperTestFixtures.FIXED_NOW, autoTag = true),
        )
        val tag = result.tags.firstOrNull { it.name == "二叉树" }
        assertTrue(tag != null)
        assertEquals("auto:explicit", tag!!.syllabusRef)
        assertTrue(result.questionTags.any { it.tagId == tag.id })
    }

    @Test
    fun `deriver merges with syllabus tag ids when name matches`() {
        val questions = PaperImporter().importMarkdown(
            ImportRequest(text = structured, fileName = "user.md", now = PaperTestFixtures.FIXED_NOW, autoTag = true),
        ).questions
        val syllabusTag = KnowledgeTag(
            id = "tag_syllabus_linear",
            courseName = "数据结构",
            chapter = "线性结构",
            name = "线性表",
            aliases = listOf("线性结构"),
        )
        val result = AutoTagDeriver().derive(
            questions = questions,
            courseName = "数据结构",
            headings = PaperImporter().importMarkdown(
                ImportRequest(text = structured, fileName = "user.md", now = PaperTestFixtures.FIXED_NOW, autoTag = true),
            ).headings,
            syllabus = listOf(syllabusTag),
            now = PaperTestFixtures.FIXED_NOW,
        )
        val merged = result.tags.first { it.name == "线性表" }
        assertEquals("tag_syllabus_linear", merged.id)
        assertEquals("线性结构", merged.chapter)
        assertTrue(result.questionTags.any { it.tagId == "tag_syllabus_linear" })
        assertFalse(result.tags.any { it.id.startsWith("tag_auto_") && it.name == "线性表" })
    }

    @Test
    fun `legacy importer path without syllabus stays tag free`() {
        // UI 旧路径直接 saveImport，不先写 tags；默认 autoTag=false 避免外键指向未持久化标签。
        val result = PaperImporter().importMarkdown(
            ImportRequest(text = structured, fileName = "user.md", now = PaperTestFixtures.FIXED_NOW),
        )
        assertTrue(result.tags.isEmpty())
        assertTrue(result.questionTags.isEmpty())
        assertTrue(result.warnings.contains("no_tag_matches"))
    }

    @Test
    fun `auto tag fallback keeps original syllabus tags`() {
        val syllabusTag = KnowledgeTag(
            id = "tag_syllabus_graph",
            courseName = "数据结构",
            chapter = "图",
            name = "图论",
        )
        val result = PaperImporter().importMarkdown(
            ImportRequest(
                text = structured,
                fileName = "user.md",
                syllabus = listOf(syllabusTag),
                now = PaperTestFixtures.FIXED_NOW,
                autoTag = true,
            ),
        )
        assertTrue(result.tags.any { it.id == "tag_syllabus_graph" })
        assertTrue(result.tags.any { it.name == "线性表" })
        assertTrue(result.warnings.contains("auto_tag_fallback"))
    }
}
