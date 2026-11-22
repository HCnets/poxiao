package com.poxiao.app.zhijing.paper

import com.poxiao.app.zhijing.data.import.ImportErrorCode
import com.poxiao.app.zhijing.data.import.ImportRequest
import com.poxiao.app.zhijing.data.import.ImportSource
import com.poxiao.app.zhijing.data.import.ImportSourceKind
import com.poxiao.app.zhijing.data.import.PaperImporter
import com.poxiao.app.zhijing.data.import.PaperSourceReadResult
import com.poxiao.app.zhijing.data.import.PaperSourceReader
import com.poxiao.app.zhijing.data.import.PdfExtractOptions
import com.poxiao.app.zhijing.data.import.SimplePdfTextLayerExtractor
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfIngestionTest {

    private val extractor = SimplePdfTextLayerExtractor()

    @Test
    fun `simple extractor reads uncompressed text lines`() {
        val pdf = PaperTestFixtures.buildPdf(
            pages = listOf(
                listOf("1. What is a stack?", "A. LIFO", "B. FIFO"),
            ),
        )
        val result = extractor.extract(pdf)
        assertEquals(ParseStatus.PARSED, result.status)
        assertEquals(1, result.pageCount)
        val text = result.pages.first().text
        assertTrue(text.contains("1. What is a stack?"))
        assertTrue(text.contains("A. LIFO"))
        assertTrue(text.contains("B. FIFO"))
    }

    @Test
    fun `simple extractor merges pages in order`() {
        val pdf = PaperTestFixtures.buildPdf(
            pages = listOf(
                listOf("page one question"),
                listOf("page two question"),
                listOf("page three question"),
            ),
        )
        val result = extractor.extract(pdf)
        assertEquals(ParseStatus.PARSED, result.status)
        assertEquals(3, result.pageCount)
        assertEquals(listOf(1, 2, 3), result.pages.map { it.page })
        assertTrue(result.pages[0].text.contains("page one"))
        assertTrue(result.pages[2].text.contains("page three"))
    }

    @Test
    fun `flate compressed content stream is inflated`() {
        val pdf = PaperTestFixtures.buildPdf(
            pages = listOf(listOf("compressed text survives")),
            flate = true,
        )
        val result = extractor.extract(pdf)
        assertEquals(ParseStatus.PARSED, result.status)
        assertTrue(result.pages.first().text.contains("compressed text survives"))
    }

    @Test
    fun `hex utf16be string is decoded to chinese`() {
        // U+6808 U+0020 U+6808 -> 栈 栈
        val pdf = PaperTestFixtures.buildPdfWithHexText("FEFF680800206808")
        val result = extractor.extract(pdf)
        assertEquals(ParseStatus.PARSED, result.status)
        assertEquals("栈 栈", result.pages.first().text.trim())
    }

    @Test
    fun `encrypted pdf returns explicit error`() {
        val pdf = PaperTestFixtures.buildPdf(
            pages = listOf(listOf("secret")),
            encrypted = true,
        )
        val result = extractor.extract(pdf)
        assertEquals(ParseStatus.FAILED, result.status)
        assertEquals("pdf_encrypted", result.errorCode)
        assertTrue(result.encrypted)
    }

    @Test
    fun `pdf without text layer is reported as scanned`() {
        val pdf = PaperTestFixtures.buildPdf(
            pages = listOf(listOf("ignored")),
            emptyText = true,
        )
        val result = extractor.extract(pdf)
        assertEquals(ParseStatus.UNSUPPORTED, result.status)
        assertTrue(result.scanned)
        assertEquals("pdf_scanned_no_text", result.errorCode)
    }

    @Test
    fun `broken pdf returns broken error`() {
        val result = extractor.extract("%PDF-1.4\nnot really a pdf".toByteArray())
        assertEquals(ParseStatus.FAILED, result.status)
        assertEquals("pdf_no_content_stream", result.errorCode)
    }

    @Test
    fun `page limit is enforced`() {
        val pdf = PaperTestFixtures.buildPdf(pages = listOf(listOf("a"), listOf("b")))
        val result = extractor.extract(pdf, PdfExtractOptions(maxPages = 1))
        assertEquals(ParseStatus.FAILED, result.status)
        assertEquals("pdf_page_limit", result.errorCode)
    }

    @Test
    fun `reader maps pdf to document with page markers and then importer parses questions`() = runBlocking {
        val pdf = PaperTestFixtures.buildPdf(
            pages = listOf(
                listOf(
                    "Data Structure Final Paper",
                    "Course: Data Structure",
                    "1. Which structure follows LIFO?",
                    "A. Queue",
                    "B. Stack",
                    "Answer: B",
                ),
            ),
        )
        val reader = PaperSourceReader(pdfTextExtractor = extractor)
        val read = reader.read(ImportSource("exam.pdf", pdf, mimeType = "application/pdf"))
        assertTrue(read is PaperSourceReadResult.Success)
        val document = (read as PaperSourceReadResult.Success).document
        assertEquals(ImportSourceKind.PDF, document.kind)
        assertFalse(document.usedOcr)
        assertTrue(document.text.contains("<!-- page: 1 -->"))
        assertTrue(document.text.contains("Which structure follows LIFO"))

        val importResult = PaperImporter().importSource(
            document = document,
            request = ImportRequest(text = "", fileName = "exam.pdf", now = PaperTestFixtures.FIXED_NOW),
        )
        assertEquals(1, importResult.questions.size)
        val question = importResult.questions.first()
        assertEquals("B", question.answer)
        assertEquals(PaperTestFixtures.FIXED_NOW, question.createdAt)
    }

    @Test
    fun `reader reports scanned pdf without ocr as explicit failure`() = runBlocking {
        val pdf = PaperTestFixtures.buildPdf(pages = listOf(listOf("")), emptyText = true)
        val reader = PaperSourceReader(pdfTextExtractor = extractor)
        val read = reader.read(ImportSource("scan.pdf", pdf))
        assertTrue(read is PaperSourceReadResult.Failure)
        assertEquals(
            ImportErrorCode.SCANNED_NO_TEXT,
            (read as PaperSourceReadResult.Failure).error.code,
        )
    }

    @Test
    fun `reader without pdf engine returns engine unavailable`() = runBlocking {
        val pdf = PaperTestFixtures.buildPdf(pages = listOf(listOf("text")))
        val read = PaperSourceReader().read(ImportSource("exam.pdf", pdf))
        assertTrue(read is PaperSourceReadResult.Failure)
        assertEquals(
            ImportErrorCode.PDF_ENGINE_UNAVAILABLE,
            (read as PaperSourceReadResult.Failure).error.code,
        )
    }
}
