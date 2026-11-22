package com.poxiao.app.zhijing.paper

import com.poxiao.app.zhijing.data.import.ImportErrorCode
import com.poxiao.app.zhijing.data.import.ImportSource
import com.poxiao.app.zhijing.data.import.ImportSourceKind
import com.poxiao.app.zhijing.data.import.PaperSourceReadResult
import com.poxiao.app.zhijing.data.import.PaperSourceReader
import com.poxiao.app.zhijing.data.import.SimplePdfTextLayerExtractor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrIngestionTest {

    @Test
    fun `image ocr returns per block text and merges in order`() = runBlocking {
        val fake = PaperTestFixtures.FakeOcrRecognizer(
            mapOf(
                "PAGE1" to PaperTestFixtures.ocrPage("1. 栈的插入端是？", "A. 栈顶", "B. 栈底"),
            ),
        )
        val reader = PaperSourceReader(ocrRecognizer = fake)
        val bytes = PaperTestFixtures.fakePng("PAGE1")
        val read = reader.read(ImportSource("question.png", bytes, mimeType = "image/png"))
        assertTrue(read is PaperSourceReadResult.Success)
        val document = (read as PaperSourceReadResult.Success).document
        assertEquals(ImportSourceKind.IMAGE, document.kind)
        assertTrue(document.usedOcr)
        assertEquals(1, document.pageCount)
        assertEquals(3, document.pages.first().blocks.size)
        assertEquals("1. 栈的插入端是？", document.pages.first().blocks.first().text)
        assertTrue(document.text.contains("A. 栈顶"))
        assertEquals("mlkit-chinese-bundled", document.metadata["ocr_engine"])
        assertEquals(listOf("PAGE1"), fake.calls)
    }

    @Test
    fun `scanned pdf pages are rendered and ocr merged in page order`() = runBlocking {
        val pdf = PaperTestFixtures.buildPdf(pages = listOf(listOf(""), listOf("")), emptyText = true)
        val fake = PaperTestFixtures.FakeOcrRecognizer(
            mapOf(
                "PAGE1" to PaperTestFixtures.ocrPage("第一页 第一题"),
                "PAGE2" to PaperTestFixtures.ocrPage("第二页 第二题"),
            ),
        )
        val renderer = PaperTestFixtures.FakePdfPageRenderer(
            listOf(PaperTestFixtures.fakePng("PAGE1"), PaperTestFixtures.fakePng("PAGE2")),
        )
        val reader = PaperSourceReader(
            pdfTextExtractor = SimplePdfTextLayerExtractor(),
            ocrRecognizer = fake,
            pdfPageRenderer = renderer,
        )
        val read = reader.read(ImportSource("scan.pdf", pdf))
        assertTrue(read is PaperSourceReadResult.Success)
        val document = (read as PaperSourceReadResult.Success).document
        assertTrue(document.usedOcr)
        assertEquals(2, document.pageCount)
        assertEquals(listOf(1, 2), document.pages.map { it.page })
        assertTrue(document.text.indexOf("第一页") < document.text.indexOf("第二页"))
        assertTrue(document.text.contains("<!-- page: 1 -->"))
        assertTrue(document.text.contains("<!-- page: 2 -->"))
        assertEquals(listOf("PAGE1", "PAGE2"), fake.calls)
        assertEquals(2, document.metadata["ocr_pages"]?.toInt())
    }

    @Test
    fun `image without ocr recognizer fails explicitly`() = runBlocking {
        val reader = PaperSourceReader()
        val read = reader.read(ImportSource("question.png", PaperTestFixtures.fakePng("PAGE1")))
        assertTrue(read is PaperSourceReadResult.Failure)
        assertEquals(
            ImportErrorCode.OCR_UNAVAILABLE,
            (read as PaperSourceReadResult.Failure).error.code,
        )
    }

    @Test
    fun `ocr failure on one page aborts with page number`() = runBlocking {
        val pdf = PaperTestFixtures.buildPdf(pages = listOf(listOf(""), listOf("")), emptyText = true)
        val fake = PaperTestFixtures.FakeOcrRecognizer(
            mapOf("PAGE1" to PaperTestFixtures.ocrPage("only page one")),
        )
        val renderer = PaperTestFixtures.FakePdfPageRenderer(
            listOf(PaperTestFixtures.fakePng("PAGE1"), PaperTestFixtures.fakePng("PAGE2")),
        )
        val reader = PaperSourceReader(
            pdfTextExtractor = SimplePdfTextLayerExtractor(),
            ocrRecognizer = fake,
            pdfPageRenderer = renderer,
        )
        val read = reader.read(ImportSource("scan.pdf", pdf))
        assertTrue(read is PaperSourceReadResult.Failure)
        val error = (read as PaperSourceReadResult.Failure).error
        assertEquals(ImportErrorCode.OCR_FAILED, error.code)
        assertTrue(error.message.contains("2"))
    }
}
