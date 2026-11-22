package com.poxiao.app.zhijing.paper

import com.poxiao.app.zhijing.data.import.ImportErrorCode
import com.poxiao.app.zhijing.data.import.ImportRequest
import com.poxiao.app.zhijing.data.import.ImportResult
import com.poxiao.app.zhijing.data.import.ImportSource
import com.poxiao.app.zhijing.data.import.PaperImportOutcome
import com.poxiao.app.zhijing.data.import.PaperImportService
import com.poxiao.app.zhijing.data.import.PaperImportStore
import com.poxiao.app.zhijing.data.import.PaperSourceReader
import com.poxiao.app.zhijing.data.import.SimplePdfTextLayerExtractor
import com.poxiao.app.zhijing.domain.paper.ImportJob
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperImportServiceTest {

    private val text = """
        # 重复导入测试试卷
        - 课程：数据结构

        ## 一、选择题（每题2分，共2分）

        1. 栈的插入操作在何处进行？（2分）
        A. 栈底
        B. 栈顶
        答案：B
    """.trimIndent()

    @Test
    fun `same file bytes are imported once then reported as duplicate`() = runBlocking {
        val store = FakePaperImportStore()
        val service = PaperImportService(reader = PaperSourceReader())
        val bytes = text.toByteArray()
        val source = ImportSource("repeat.md", bytes, mimeType = "text/markdown")

        val first = service.import(source, ImportRequest(text = "", fileName = "repeat.md"), store, now = 100)
        assertTrue(first is PaperImportOutcome.Imported)
        val imported = first as PaperImportOutcome.Imported
        assertEquals(1, imported.result.questions.size)
        assertEquals(1, store.saveCount)
        assertEquals(1, store.jobs.size)
        assertEquals(ParseStatus.PARSED, store.jobs.first().status)

        val second = service.import(source, ImportRequest(text = "", fileName = "repeat.md"), store, now = 200)
        assertTrue(second is PaperImportOutcome.Duplicate)
        assertEquals(1, store.saveCount)
    }

    @Test
    fun `same text with different bytes is reported as duplicate by text hash`() = runBlocking {
        val store = FakePaperImportStore()
        val service = PaperImportService(reader = PaperSourceReader())
        val first = service.import(
            ImportSource("a.md", text.toByteArray(), mimeType = "text/markdown"),
            ImportRequest(text = "", fileName = "a.md"),
            store,
            now = 100,
        )
        assertTrue(first is PaperImportOutcome.Imported)

        // 加 UTF-8 BOM：字节不同、归一化文本相同
        val bomBytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray()
        val second = service.import(
            ImportSource("b.md", bomBytes, mimeType = "text/markdown"),
            ImportRequest(text = "", fileName = "b.md"),
            store,
            now = 200,
        )
        assertTrue(second is PaperImportOutcome.Duplicate)
        assertNotNull((second as PaperImportOutcome.Duplicate).existingPaperId)
        assertEquals(1, store.saveCount)
    }

    @Test
    fun `service enables auto tagging and persists derived tags`() = runBlocking {
        val store = FakePaperImportStore()
        val service = PaperImportService(reader = PaperSourceReader())
        val structured = """
            # 自动标注试卷
            - 课程：数据结构

            ## 第一章 线性表

            ## 一、选择题（每题2分，共4分）

            1. 线性表的顺序存储支持随机访问吗？（2分）
            A. 支持
            B. 不支持

            2. 线性表的链式存储插入时需要移动元素吗？（2分）
            A. 需要
            B. 不需要
        """.trimIndent()
        val outcome = service.import(
            ImportSource("auto.md", structured.toByteArray(), mimeType = "text/markdown"),
            ImportRequest(text = "", fileName = "auto.md"),
            store,
            now = 500,
        )
        assertTrue(outcome is PaperImportOutcome.Imported)
        val result = (outcome as PaperImportOutcome.Imported).result
        assertTrue(result.tags.any { it.name == "线性表" })
        assertTrue(result.questionTags.isNotEmpty())
    }

    @Test
    fun `failed ingestion records failed job and can be retried`() = runBlocking {
        val store = FakePaperImportStore()
        val service = PaperImportService(reader = PaperSourceReader())
        val bad = service.import(
            ImportSource("photo.png", PaperTestFixtures.fakePng("PAGE1")),
            ImportRequest(text = "", fileName = "photo.png"),
            store,
            now = 100,
        )
        assertTrue(bad is PaperImportOutcome.Failed)
        val failed = bad as PaperImportOutcome.Failed
        assertEquals(ImportErrorCode.OCR_UNAVAILABLE, failed.error.code)
        assertEquals(ParseStatus.FAILED, failed.job.status)
        assertEquals(1, store.jobs.size)
        assertEquals(0, store.saveCount)

        // 同一文件在 OCR 可用后重试：失败作业不应阻止导入。
        val reader = PaperSourceReader(
            ocrRecognizer = PaperTestFixtures.FakeOcrRecognizer(
                mapOf("PAGE1" to PaperTestFixtures.ocrPage("1. 栈顶在哪里？", "A. 顶部", "B. 底部")),
            ),
        )
        val retry = PaperImportService(reader = reader).import(
            ImportSource("photo.png", PaperTestFixtures.fakePng("PAGE1")),
            ImportRequest(text = "", fileName = "photo.png"),
            store,
            now = 300,
        )
        assertTrue(retry is PaperImportOutcome.Imported)
        assertEquals(1, store.saveCount)
    }

    @Test
    fun `pdf source is imported through service with file hash job`() = runBlocking {
        val store = FakePaperImportStore()
        val pdf = PaperTestFixtures.buildPdf(
            pages = listOf(
                listOf(
                    "1. Which structure follows LIFO?",
                    "A. Queue",
                    "B. Stack",
                    "Answer: B",
                ),
            ),
        )
        val service = PaperImportService(
            reader = PaperSourceReader(pdfTextExtractor = SimplePdfTextLayerExtractor()),
        )
        val outcome = service.import(
            ImportSource("exam.pdf", pdf, mimeType = "application/pdf"),
            ImportRequest(text = "", fileName = "exam.pdf"),
            store,
            now = 400,
        )
        assertTrue(outcome is PaperImportOutcome.Imported)
        val job = store.jobs.last()
        assertEquals(64, job.fileHash.length)
        assertEquals("pdf", job.message.substringBefore('|'))
        assertEquals(1, job.questionCount)
    }

    private class FakePaperImportStore : PaperImportStore {
        private val papers = mutableMapOf<String, Paper>()
        val jobs = mutableListOf<ImportJob>()
        var saveCount = 0

        override suspend fun paperByTextHash(textHash: String): Paper? = papers[textHash]

        override suspend fun jobByFileHash(fileHash: String): ImportJob? =
            jobs.lastOrNull {
                it.fileHash == fileHash &&
                    (it.status == ParseStatus.PARSED || it.status == ParseStatus.PARTIAL)
            }

        override suspend fun saveImport(result: ImportResult) {
            saveCount++
            result.paper.fileHash?.let { papers[it] = result.paper }
            jobs += result.importJob
        }

        override suspend fun recordJob(job: ImportJob) {
            jobs += job
        }
    }
}
