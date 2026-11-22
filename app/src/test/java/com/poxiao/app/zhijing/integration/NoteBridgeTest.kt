package com.poxiao.app.zhijing.integration

import com.poxiao.app.notes.CourseNote
import com.poxiao.app.zhijing.domain.service.ZhijingService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteBridgeTest {

    @Test
    fun `noteOptionsFrom filters deleted and blank notes`() {
        val notes = listOf(
            note(id = "a", content = "导数是指函数在某一点的瞬时变化率。", updatedAt = 30L),
            note(id = "b", content = "   \n  ", updatedAt = 20L),
            note(id = "c", content = "可导必连续。", isDeleted = true, updatedAt = 10L),
        )

        val options = noteOptionsFrom(notes)

        assertEquals(1, options.size)
        assertEquals("a", options.single().id)
    }

    @Test
    fun `noteOptionsFrom keeps newest notes first`() {
        val notes = listOf(
            note(id = "old", content = "旧笔记内容。", updatedAt = 1L),
            note(id = "new", content = "新笔记内容。", updatedAt = 9L),
        )

        val options = noteOptionsFrom(notes)

        assertEquals(listOf("new", "old"), options.map { it.id })
    }

    @Test
    fun `toZhijingNoteInput keeps ids and uses course label as chapter`() {
        val source = note(
            id = "note-1",
            content = "导数是指函数在某一点的瞬时变化率。",
            title = "导数与微分",
            courseName = "微积分",
            courseLabel = "第一章",
        )

        val input = source.toZhijingNoteInput()

        assertEquals("note-1", input.noteId)
        assertEquals("微积分", input.courseName)
        assertEquals("导数与微分", input.noteTitle)
        assertEquals("第一章", input.chapter)
        assertEquals(source.content, input.content)
    }

    @Test
    fun `toZhijingNoteInput falls back to group name and readable defaults`() {
        val source = note(
            id = "",
            content = "内容",
            title = "",
            courseName = "",
            courseLabel = "",
            groupName = "期末复习",
        )

        val input = source.toZhijingNoteInput()

        assertEquals("期末复习", input.chapter)
        assertEquals("未分类课程", input.courseName)
        assertEquals("未命名笔记", input.noteTitle)
        assertTrue(input.noteId.startsWith("note_"))
        assertTrue(input.noteId.length > "note_".length)
    }

    @Test
    fun `generateCardsFromNote creates five to twelve cards and questions`() = runBlocking {
        val repo = FakeZhijingRepository()
        val service = ZhijingService(repo = repo)
        val source = note(id = "note-d6", content = COURSE_CONTENT)

        val result = generateCardsFromNote(source, service).getOrThrow()

        assertTrue(
            "expected 5..12 cards, got ${result.cardCount}",
            result.cardCount in 5..12,
        )
        assertTrue(result.inTargetRange)
        assertEquals(result.cardCount, repo.cardsForNote("note-d6").size)
        assertTrue("service should also persist generated questions", repo.questions.isNotEmpty())
        assertTrue(repo.cards.values.all { it.noteId == "note-d6" })
        assertTrue(result.message.contains("记忆卡"))
    }

    @Test
    fun `generateCardsFromNote replaces old cards instead of stacking duplicates`() = runBlocking {
        val repo = FakeZhijingRepository()
        val service = ZhijingService(repo = repo)
        val source = note(id = "note-d6", content = COURSE_CONTENT)

        val first = generateCardsFromNote(source, service).getOrThrow()
        val second = generateCardsFromNote(source, service).getOrThrow()

        assertEquals(first.cardCount, second.cardCount)
        assertEquals(second.cardCount, repo.cardsForNote("note-d6").size)
    }

    @Test
    fun `generateCardsFromNote rejects blank content with readable error`() = runBlocking {
        val repo = FakeZhijingRepository()
        val service = ZhijingService(repo = repo)
        val source = note(id = "note-blank", content = "   \n  ")

        val result = generateCardsFromNote(source, service)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("正文") == true)
        assertTrue(repo.cards.isEmpty())
    }

    @Test
    fun `generateCardsFromNote keeps stable note id and title`() = runBlocking {
        val repo = FakeZhijingRepository()
        val service = ZhijingService(repo = repo)

        val result = generateCardsFromNote(
            note(id = "note-42", content = COURSE_CONTENT, title = "数据结构核心结论"),
            service,
        ).getOrThrow()

        assertEquals("note-42", result.noteId)
        assertEquals("数据结构核心结论", result.noteTitle)
        assertFalse(result.message.isBlank())
    }

    private fun note(
        id: String,
        content: String,
        isDeleted: Boolean = false,
        updatedAt: Long = 0L,
        title: String = "笔记",
        courseName: String = "微积分",
        courseLabel: String = "",
        groupName: String = "",
    ): CourseNote = CourseNote(
        id = id,
        courseName = courseName,
        title = title,
        content = content,
        teacher = "",
        classroom = "",
        courseLabel = courseLabel,
        tags = emptyList(),
        knowledgePoints = emptyList(),
        attachments = emptyList(),
        createdAt = updatedAt,
        updatedAt = updatedAt,
        groupName = groupName,
        isDeleted = isDeleted,
    )

    private companion object {
        val COURSE_CONTENT = """
            栈是一种后进先出的线性表，只允许在表尾插入和删除。
            队列是指先进先出的线性表，允许在表尾插入、表头删除。
            二叉树是每个节点最多有两个子节点的树结构。
            图的存储结构包括邻接矩阵和邻接表，邻接矩阵适合稠密图。
            散列表的冲突处理方法包括开放定址法和链地址法。
            排序算法的时间复杂度是衡量算法效率的重要指标。
            递归算法的基本思想是把大问题分解成同类小问题。
            动态规划适用于具有最优子结构和重叠子问题的问题。
            图的遍历方法包括深度优先搜索和广度优先搜索。
            最小生成树算法包括普里姆算法和克鲁斯卡尔算法。
        """.trimIndent()
    }
}
