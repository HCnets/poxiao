package com.poxiao.app.zhijing.paper

import com.poxiao.app.zhijing.data.import.ImportErrorCode
import com.poxiao.app.zhijing.data.import.ImportSecurityPolicy
import com.poxiao.app.zhijing.data.import.ImportSource
import com.poxiao.app.zhijing.data.import.ImportSourceKind
import com.poxiao.app.zhijing.data.import.PaperSourceReadResult
import com.poxiao.app.zhijing.data.import.PaperSourceReader
import com.poxiao.app.zhijing.data.import.Sha256
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IngestionSecurityTest {

    private val reader = PaperSourceReader()

    @Test
    fun `markdown reader returns text pages sha and charset`() = runBlocking {
        val bytes = """
            # 数据结构期末试卷
            - 课程：数据结构

            1. 栈的插入操作在何处进行？
            A. 栈底
            B. 栈顶
        """.trimIndent().toByteArray(Charsets.UTF_8)
        val result = reader.read(ImportSource("paper.md", bytes, mimeType = "text/markdown"))
        assertTrue(result is PaperSourceReadResult.Success)
        val document = (result as PaperSourceReadResult.Success).document
        assertEquals(ImportSourceKind.MARKDOWN, document.kind)
        assertEquals(ImportSecurityPolicy.MIME_MARKDOWN, document.mimeType)
        assertEquals(Sha256.hex(bytes), document.sha256)
        assertEquals(1, document.pageCount)
        assertTrue(document.text.contains("栈的插入操作"))
        assertTrue(document.blocks.any { it.text.contains("数据结构") })
        assertEquals(bytes.size.toLong(), document.sizeBytes)
    }

    @Test
    fun `oversized file is rejected before parsing`() = runBlocking {
        val policy = ImportSecurityPolicy(maxFileBytes = 16)
        val bytes = "1234567890abcdefghij".toByteArray()
        val result = PaperSourceReader(policy).read(ImportSource("big.txt", bytes))
        assertTrue(result is PaperSourceReadResult.Failure)
        assertEquals(
            ImportErrorCode.FILE_TOO_LARGE,
            (result as PaperSourceReadResult.Failure).error.code,
        )
    }

    @Test
    fun `path traversal file name is rejected`() = runBlocking {
        val result = reader.read(ImportSource("../secret.md", "# x".toByteArray()))
        assertTrue(result is PaperSourceReadResult.Failure)
        assertEquals(
            ImportErrorCode.PATH_TRAVERSAL,
            (result as PaperSourceReadResult.Failure).error.code,
        )
    }

    @Test
    fun `declared mime that contradicts content is rejected`() = runBlocking {
        val result = reader.read(
            ImportSource(
                fileName = "notes.txt",
                bytes = "hello markdown".toByteArray(),
                mimeType = "application/pdf",
            ),
        )
        assertTrue(result is PaperSourceReadResult.Failure)
        assertEquals(
            ImportErrorCode.MIME_MISMATCH,
            (result as PaperSourceReadResult.Failure).error.code,
        )
    }

    @Test
    fun `unknown binary is rejected`() = runBlocking {
        val binary = byteArrayOf(0x00, 0x01, 0x02, 0x03, 0x04, 0x05)
        val result = reader.read(ImportSource("mystery.bin", binary))
        assertTrue(result is PaperSourceReadResult.Failure)
        assertEquals(
            ImportErrorCode.UNSUPPORTED_TYPE,
            (result as PaperSourceReadResult.Failure).error.code,
        )
    }

    @Test
    fun `utf16 text with bom is decoded`() = runBlocking {
        val body = "数据结构试卷".toByteArray(Charsets.UTF_16LE)
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + body
        val result = reader.read(ImportSource("utf16.txt", bytes))
        assertTrue(result is PaperSourceReadResult.Success)
        val document = (result as PaperSourceReadResult.Success).document
        assertTrue(document.text.contains("数据结构试卷"))
        assertEquals("UTF-16LE", document.metadata["charset"])
    }

    @Test
    fun `sha256 is stable and lowercase hex`() {
        val empty = Sha256.hex(ByteArray(0))
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            empty,
        )
        assertEquals(Sha256.hex("abc"), Sha256.hex("abc"))
    }
}
