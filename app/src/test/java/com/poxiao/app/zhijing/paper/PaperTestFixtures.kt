package com.poxiao.app.zhijing.paper

import com.poxiao.app.zhijing.data.import.OcrBlock
import com.poxiao.app.zhijing.data.import.OcrPage
import com.poxiao.app.zhijing.data.import.OcrRecognizer
import com.poxiao.app.zhijing.data.import.PdfPageRenderer
import com.poxiao.app.zhijing.domain.paper.GradingMode
import com.poxiao.app.zhijing.domain.paper.PaperQuestion
import com.poxiao.app.zhijing.domain.paper.PaperQuestionType
import com.poxiao.app.zhijing.domain.paper.ReviewStatus
import org.apache.poi.xwpf.usermodel.XWPFDocument
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater

/**
 * D2 单测夹具：纯 JVM 生成 PDF/DOCX/图片字节，避免把二进制资源提交进仓库。
 */
object PaperTestFixtures {

    const val FIXED_NOW: Long = 1_700_000_000_000L

    fun question(
        id: String,
        stem: String,
        number: Int = 1,
        paperId: String = "paper_test",
        type: PaperQuestionType = PaperQuestionType.CHOICE,
        options: List<String> = emptyList(),
        answer: String = "",
        acceptedAnswers: List<String> = emptyList(),
        blankCount: Int = 1,
        score: Double = 5.0,
        reviewStatus: ReviewStatus = ReviewStatus.AUTO_VERIFIED,
        verified: Boolean = true,
        parseWarnings: List<String> = emptyList(),
        headingPath: List<String> = emptyList(),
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
        gradingMode = if (type.requiresManualGrading) GradingMode.MANUAL else GradingMode.AUTO,
        verified = verified,
        parseWarnings = parseWarnings,
        createdAt = FIXED_NOW,
        headingPath = headingPath,
    )

    // ---------------------------------------------------------------------
    // PDF fixture
    // ---------------------------------------------------------------------

    /**
     * 生成一个结构合法但未压缩 xref 的最小 PDF。
     * [pages] 每个元素是一页的文本行；每行用独立 Tj 绘制（用 Td 换行）。
     */
    fun buildPdf(
        pages: List<List<String>>,
        encrypted: Boolean = false,
        flate: Boolean = false,
        emptyText: Boolean = false,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        fun write(text: String) = out.write(text.toByteArray(Charsets.ISO_8859_1))

        write("%PDF-1.4\n")
        val pageObjectNumbers = pages.indices.map { 3 + it * 2 }
        write("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        write("2 0 obj\n<< /Type /Pages /Count ${pages.size} /Kids [")
        write(pageObjectNumbers.joinToString(" ") { "$it 0 R" })
        write("] >>\nendobj\n")

        pages.forEachIndexed { index, lines ->
            val pageObject = pageObjectNumbers[index]
            val contentObject = pageObject + 1
            write("$pageObject 0 obj\n")
            write("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents $contentObject 0 R >>\n")
            write("endobj\n")

            val content = buildString {
                append("BT\n/F1 12 Tf\n72 720 Td\n")
                if (emptyText) {
                    append("q Q\n")
                } else {
                    lines.forEachIndexed { lineIndex, line ->
                        if (lineIndex > 0) append("0 -18 Td\n")
                        append("(")
                        append(escapePdfString(line))
                        append(") Tj\n")
                    }
                }
                append("ET\n")
            }
            if (flate) {
                val compressed = deflate(content.toByteArray(Charsets.ISO_8859_1))
                write("$contentObject 0 obj\n")
                write("<< /Length ${compressed.size} /Filter /FlateDecode >>\nstream\n")
                out.write(compressed)
                write("\nendstream\nendobj\n")
            } else {
                write("$contentObject 0 obj\n")
                write("<< /Length ${content.toByteArray(Charsets.ISO_8859_1).size} >>\nstream\n")
                write(content)
                write("endstream\nendobj\n")
            }
        }

        write("trailer\n<< /Root 1 0 R")
        if (encrypted) write(" /Encrypt 99 0 R")
        write(" >>\n%%EOF\n")
        return out.toByteArray()
    }

    /** 含 UTF-16BE 十六进制字符串（中文）的最小 PDF。 */
    fun buildPdfWithHexText(hexUtf16Be: String): ByteArray {
        val content = "BT\n/F1 12 Tf\n72 720 Td\n<$hexUtf16Be> Tj\nET\n"
        val out = ByteArrayOutputStream()
        fun write(text: String) = out.write(text.toByteArray(Charsets.ISO_8859_1))
        write("%PDF-1.4\n")
        write("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        write("2 0 obj\n<< /Type /Pages /Count 1 /Kids [3 0 R] >>\nendobj\n")
        write("3 0 obj\n<< /Type /Page /Parent 2 0 R /Contents 4 0 R >>\nendobj\n")
        write("4 0 obj\n<< /Length ${content.toByteArray(Charsets.ISO_8859_1).size} >>\nstream\n")
        write(content)
        write("endstream\nendobj\ntrailer\n<< /Root 1 0 R >>\n%%EOF\n")
        return out.toByteArray()
    }

    private fun escapePdfString(text: String): String = text
        .replace("\\", "\\\\")
        .replace("(", "\\(")
        .replace(")", "\\)")

    private fun deflate(bytes: ByteArray): ByteArray {
        val deflater = Deflater()
        return try {
            deflater.setInput(bytes)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (!deflater.finished()) {
                val read = deflater.deflate(buffer)
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    // ---------------------------------------------------------------------
    // DOCX fixture
    // ---------------------------------------------------------------------

    fun buildDocx(): ByteArray {
        val document = XWPFDocument()
        try {
            val title = document.createParagraph()
            title.style = "Heading1"
            title.createRun().setText("第一章 线性表")

            val section = document.createParagraph()
            section.style = "Heading2"
            section.createRun().setText("1.1 顺序存储")

            val body = document.createParagraph()
            body.createRun().setText("1. 线性表的顺序存储支持随机访问吗？")

            document.createParagraph().createRun().setText("A. 支持")
            document.createParagraph().createRun().setText("B. 不支持")

            val answer = document.createParagraph()
            answer.createRun().setText("答案：A")

            val table = document.createTable(2, 2)
            table.getRow(0).getCell(0).setText("方法")
            table.getRow(0).getCell(1).setText("特点")
            table.getRow(1).getCell(0).setText("顺序存储")
            table.getRow(1).getCell(1).setText("随机访问")

            val out = ByteArrayOutputStream()
            document.write(out)
            return out.toByteArray()
        } finally {
            document.close()
        }
    }

    // ---------------------------------------------------------------------
    // 图片 / OCR fakes
    // ---------------------------------------------------------------------

    /** 带 PNG 魔数的假图片，[marker] 用于 fake OCR 路由。 */
    fun fakePng(marker: String): ByteArray {
        val header = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        )
        return header + marker.toByteArray(Charsets.ISO_8859_1)
    }

    fun fakeJpeg(marker: String): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()) +
            marker.toByteArray(Charsets.ISO_8859_1)

    class FakeOcrRecognizer(
        private val pages: Map<String, OcrPage>,
    ) : OcrRecognizer {
        val calls = mutableListOf<String>()

        override suspend fun recognize(imageBytes: ByteArray): OcrPage {
            val text = String(imageBytes, Charsets.ISO_8859_1)
            val key = pages.keys.firstOrNull { text.contains(it) }
                ?: throw IllegalStateException("no fake OCR page for marker in ${text.take(40)}")
            calls += key
            return pages.getValue(key)
        }
    }

    class FakePdfPageRenderer(
        private val pageImages: List<ByteArray>,
        private val fail: Boolean = false,
    ) : PdfPageRenderer {
        override fun renderPages(bytes: ByteArray, maxPages: Int, dpi: Int): List<ByteArray> {
            if (fail) throw IllegalStateException("render failed")
            return pageImages.take(maxPages)
        }
    }

    fun ocrPage(vararg blocks: String, page: Int = 1): OcrPage = OcrPage(
        page = page,
        blocks = blocks.mapIndexed { index, text ->
            OcrBlock(text = text, left = 0, top = index * 40, right = 400, bottom = index * 40 + 30)
        },
        text = blocks.joinToString("\n"),
        width = 1000,
        height = 1400,
    )
}
