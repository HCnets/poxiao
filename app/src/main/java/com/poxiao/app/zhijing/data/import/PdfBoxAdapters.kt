package com.poxiao.app.zhijing.data.import

import android.content.Context
import android.graphics.Bitmap
import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * PDFBox-Android 适配层（D2）。
 *
 * 与纯 JVM 的 [SimplePdfTextLayerExtractor] 分开，避免 PDFBox 的 Android 依赖污染单测。
 * 所有失败都转换为带 errorCode 的 [PdfExtractResult]，不向调用方抛异常。
 */
object PdfBoxRuntime {
    @Volatile
    private var initialized = false

    @Synchronized
    fun ensure(context: Context?) {
        if (initialized || PDFBoxResourceLoader.isReady()) {
            initialized = true
            return
        }
        requireNotNull(context) { "PDFBoxResourceLoader 需要 Android Context" }
        PDFBoxResourceLoader.init(context.applicationContext)
        initialized = true
    }
}

/** 使用 PDFBox-Android 的 `PDFTextStripper` 抽取文本层。 */
class PdfBoxPdfTextLayerExtractor(
    private val context: Context? = null,
) : PdfTextLayerExtractor {

    override fun extract(bytes: ByteArray, options: PdfExtractOptions): PdfExtractResult {
        if (bytes.size > options.maxBytes) {
            return failure("pdf_file_too_large", "PDF 超过 ${options.maxBytes / 1024 / 1024} MB 上限")
        }
        try {
            PdfBoxRuntime.ensure(context)
        } catch (t: Throwable) {
            return failure("pdf_engine_unavailable", "PDF 引擎不可用：${t.message.orEmpty()}")
        }

        return try {
            ByteArrayInputStream(bytes).use { input ->
                PDDocument.load(input, options.password, MemoryUsageSetting.setupMainMemoryOnly())
                    .use { document ->
                        val pageCount = document.numberOfPages
                        if (pageCount > options.maxPages) {
                            return failure(
                                "pdf_page_limit",
                                "PDF 页数 $pageCount 超过 ${options.maxPages} 页上限",
                            )
                        }
                        val stripper = PDFTextStripper().apply {
                            sortByPosition = true
                        }
                        val pages = (1..pageCount).mapNotNull { page ->
                            stripper.startPage = page
                            stripper.endPage = page
                            val text = runCatching { stripper.getText(document) }
                                .getOrElse {
                                    return failure(
                                        "pdf_broken",
                                        "PDF 第 $page 页无法读取：${it.message.orEmpty()}",
                                    )
                                }
                                .trim()
                            if (text.isEmpty()) null else PdfPageText(page = page, text = text)
                        }
                        if (pages.isEmpty()) {
                            return PdfExtractResult(
                                status = ParseStatus.UNSUPPORTED,
                                pages = emptyList(),
                                error = "PDF 没有文本层，可能是扫描件",
                                errorCode = "pdf_scanned_no_text",
                                scanned = true,
                            )
                        }
                        val warnings = if (pages.size < pageCount) {
                            listOf("pdf_pages_without_text:${pageCount - pages.size}")
                        } else {
                            emptyList()
                        }
                        PdfExtractResult(status = ParseStatus.PARSED, pages = pages, warnings = warnings)
                    }
            }
        } catch (e: InvalidPasswordException) {
            PdfExtractResult(
                status = ParseStatus.FAILED,
                pages = emptyList(),
                error = "PDF 已加密，无法在本机读取",
                errorCode = "pdf_encrypted",
                encrypted = true,
            )
        } catch (e: IOException) {
            failure("pdf_broken", "PDF 无法读取（可能已损坏）：${e.message.orEmpty()}")
        } catch (t: Throwable) {
            failure("pdf_broken", "PDF 解析失败：${t.message.orEmpty()}")
        }
    }

    private fun failure(code: String, message: String): PdfExtractResult = PdfExtractResult(
        status = ParseStatus.FAILED,
        pages = emptyList(),
        error = message,
        errorCode = code,
    )
}

/** 使用 PDFBox `PDFRenderer` 把页面渲染成 PNG，用于扫描件 OCR。 */
class PdfBoxPdfPageRenderer(
    private val context: Context? = null,
) : PdfPageRenderer {

    override fun renderPages(bytes: ByteArray, maxPages: Int, dpi: Int): List<ByteArray> {
        if (maxPages <= 0) return emptyList()
        PdfBoxRuntime.ensure(context)
        return ByteArrayInputStream(bytes).use { input ->
            PDDocument.load(input, MemoryUsageSetting.setupMainMemoryOnly()).use { document ->
                val count = minOf(document.numberOfPages, maxPages)
                val renderer = PDFRenderer(document)
                (0 until count).map { index ->
                    val bitmap = renderer.renderImageWithDPI(index, dpi.toFloat())
                    try {
                        ByteArrayOutputStream().use { output ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                            output.toByteArray()
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
        }
    }
}
