package com.poxiao.app.zhijing.paper

import com.poxiao.app.zhijing.data.import.DocxTextExtractor
import com.poxiao.app.zhijing.data.import.ImportErrorCode
import com.poxiao.app.zhijing.data.import.ImportRequest
import com.poxiao.app.zhijing.data.import.ImportSecurityPolicy
import com.poxiao.app.zhijing.data.import.ImportSource
import com.poxiao.app.zhijing.data.import.ImportSourceKind
import com.poxiao.app.zhijing.data.import.PaperImporter
import com.poxiao.app.zhijing.data.import.PaperSourceReadResult
import com.poxiao.app.zhijing.data.import.PaperSourceReader
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocxIngestionTest {

    @Test
    fun `docx extractor keeps heading style paragraphs and tables`() {
        val bytes = PaperTestFixtures.buildDocx()
        val result = DocxTextExtractor().extract(bytes)
        assertEquals(ParseStatus.PARSED, result.status)
        assertTrue(result.markdown.contains("## 第一章 线性表"))
        assertTrue(result.markdown.contains("### 1.1 顺序存储"))
        assertTrue(result.markdown.contains("线性表的顺序存储支持随机访问吗"))
        assertTrue(result.markdown.contains("顺序存储 | 随机访问"))
        assertEquals(2, result.headings.size)
        assertEquals(2, result.headings.first().level)
        assertTrue(result.warnings.contains("docx_table_flattened"))
    }

    @Test
    fun `reader returns docx document and importer parses it`() = runBlocking {
        val bytes = PaperTestFixtures.buildDocx()
        val reader = PaperSourceReader()
        val read = reader.read(
            ImportSource(
                fileName = "exam.docx",
                bytes = bytes,
                mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            ),
        )
        assertTrue(read is PaperSourceReadResult.Success)
        val document = (read as PaperSourceReadResult.Success).document
        assertEquals(ImportSourceKind.DOCX, document.kind)
        assertEquals(1, document.pageCount)
        assertFalse(document.usedOcr)

        val result = PaperImporter().importSource(
            document = document,
            request = ImportRequest(text = "", fileName = "exam.docx", now = PaperTestFixtures.FIXED_NOW),
        )
        assertEquals(1, result.questions.size)
        val question = result.questions.first()
        assertEquals("A", question.answer)
        assertEquals(listOf("支持", "不支持"), question.options)
        assertTrue(result.headings.any { it.text.contains("线性表") })
    }

    @Test
    fun `decompressed size limit is enforced`() {
        val bytes = PaperTestFixtures.buildDocx()
        val policy = ImportSecurityPolicy(maxDecompressedBytes = 10)
        val result = DocxTextExtractor().extract(bytes, policy, "exam.docx")
        assertEquals(ParseStatus.FAILED, result.status)
        assertEquals("decompressed_too_large", result.errorCode)
    }

    @Test
    fun `broken docx is rejected with broken code`() = runBlocking {
        val bytes = "PK\u0003\u0004garbage-does-not-contain-central-directory".toByteArray(Charsets.ISO_8859_1)
        val read = PaperSourceReader().read(ImportSource("broken.docx", bytes))
        assertTrue(read is PaperSourceReadResult.Failure)
        assertEquals(
            ImportErrorCode.BROKEN,
            (read as PaperSourceReadResult.Failure).error.code,
        )
    }
}
