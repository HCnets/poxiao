package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.domain.paper.ParseStatus
import com.poxiao.app.zhijing.domain.paper.PaperTextNormalizer

/**
 * 统一来源读取器（D2）：Markdown / TXT / PDF 文本层 / DOCX / 图片 OCR。
 *
 * 输出 [PaperSourceDocument]：
 * - [PaperSourceDocument.text] 已是解析器可直接消费的 Markdown/TXT（PDF/OCR 带 `<!-- page: N -->` 标记）；
 * - [PaperSourceDocument.pages] 与 [PaperSourceDocument.blocks] 保留逐页/逐块结构，便于 UI 回看与调试；
 * - [PaperSourceDocument.sha256] 是原文件 SHA-256，用于幂等；
 * - 所有失败返回 [PaperSourceReadResult.Failure]，带显式 [ImportErrorCode]，不抛异常。
 *
 * PDF 引擎与 OCR 都是可注入的：
 * - 生产：`PaperSourceReader.android(context)`（PDFBox-Android + ML Kit bundled 中文模型）；
 * - 测试：注入 [SimplePdfTextLayerExtractor] 与 fake [OcrRecognizer]。
 */
data class ExtractedBlock(
    val page: Int,
    val index: Int,
    val text: String,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
) {
    init {
        require(page >= 1) { "page must be >= 1" }
        require(index >= 0) { "index must be >= 0" }
        require(text.isNotBlank()) { "block text must not be blank" }
    }
}

data class ExtractedPage(
    val page: Int,
    val text: String,
    val blocks: List<ExtractedBlock> = emptyList(),
    val width: Int = 0,
    val height: Int = 0,
) {
    init {
        require(page >= 1) { "page must be >= 1" }
    }
}

data class PaperSourceDocument(
    val fileName: String,
    val kind: ImportSourceKind,
    val mimeType: String,
    val text: String,
    val pages: List<ExtractedPage>,
    val sha256: String,
    val sizeBytes: Long,
    val usedOcr: Boolean = false,
    val metadata: Map<String, String> = emptyMap(),
    val warnings: List<String> = emptyList(),
    val parserVersion: String = PAPER_SOURCE_PARSER_VERSION,
) {
    val pageCount: Int
        get() = pages.size

    val blocks: List<ExtractedBlock>
        get() = pages.flatMap { it.blocks }
}

const val PAPER_SOURCE_PARSER_VERSION: String = "paper-source-v1"

sealed interface PaperSourceReadResult {
    data class Success(val document: PaperSourceDocument) : PaperSourceReadResult

    data class Failure(val error: ImportError) : PaperSourceReadResult
}

class PaperSourceReader(
    private val policy: ImportSecurityPolicy = ImportSecurityPolicy(),
    private val pdfTextExtractor: PdfTextLayerExtractor? = null,
    private val docxExtractor: DocxTextExtractor = DocxTextExtractor(),
    private val ocrRecognizer: OcrRecognizer? = null,
    private val pdfPageRenderer: PdfPageRenderer? = null,
) {

    suspend fun read(source: ImportSource): PaperSourceReadResult {
        val detection = PaperMimeDetector.detect(source, policy)
        val detected = when (detection) {
            is MimeDetection.Failure -> return PaperSourceReadResult.Failure(detection.error)
            is MimeDetection.Detected -> detection
        }
        val sha = source.sha256()
        val fileName = source.fileName.trim()
        val kind = detected.source.kind

        return try {
            when (kind) {
                ImportSourceKind.MARKDOWN, ImportSourceKind.TEXT ->
                    readText(source, kind, detected, sha)

                ImportSourceKind.PDF -> readPdf(source, detected, sha)

                ImportSourceKind.DOCX -> readDocx(source, detected, sha)

                ImportSourceKind.IMAGE -> readImage(source, detected, sha)
            }
        } catch (t: Throwable) {
            PaperSourceReadResult.Failure(
                ImportError(
                    code = ImportErrorCode.READ_FAILED,
                    message = "读取「$fileName」失败",
                    fileName = fileName,
                    sha256 = sha,
                    causeMessage = t.message,
                ),
            )
        }
    }

    // ---------------------------------------------------------------------
    // 纯文本
    // ---------------------------------------------------------------------

    private fun readText(
        source: ImportSource,
        kind: ImportSourceKind,
        detected: MimeDetection.Detected,
        sha: String,
    ): PaperSourceReadResult {
        val decoded = PaperTextDecoder.decode(source.bytes, policy, source.fileName)
            ?: return failure(
                ImportErrorCode.UNSUPPORTED_TYPE,
                "文本编码无法识别（支持 UTF-8 / UTF-16 / GB18030）",
                source,
                sha,
            )
        val normalized = PaperMarkup.normalizeText(decoded.text)
        if (normalized.isBlank()) {
            return failure(ImportErrorCode.EMPTY_FILE, "文本内容为空", source, sha)
        }
        val pageTexts = splitTextPages(normalized)
        val pages = pageTexts.mapIndexed { index, pageText ->
            ExtractedPage(
                page = index + 1,
                text = pageText,
                blocks = pageText.lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .mapIndexed { blockIndex, line ->
                        ExtractedBlock(index + 1, blockIndex, line)
                    },
            )
        }
        val warnings = detected.warnings + decoded.warnings
        return success(
            source = source,
            kind = kind,
            mimeType = detected.source.mimeType,
            text = normalized,
            pages = pages,
            sha = sha,
            usedOcr = false,
            warnings = warnings,
            metadata = mapOf(
                "charset" to decoded.charset,
                "chars" to normalized.length.toString(),
            ),
        )
    }

    private fun splitTextPages(text: String): List<String> {
        val prepared = text.replace("\u000C", "\n[[PAGE]]\n")
        val pages = mutableListOf<String>()
        val current = StringBuilder()
        for (line in prepared.split('\n')) {
            if (PaperMarkup.parsePageMarker(line) != null) {
                if (current.isNotBlank()) pages += current.toString().trim()
                current.setLength(0)
                continue
            }
            current.append(line).append('\n')
        }
        if (current.isNotBlank()) pages += current.toString().trim()
        return if (pages.isEmpty()) listOf(text) else pages
    }

    // ---------------------------------------------------------------------
    // PDF
    // ---------------------------------------------------------------------

    private suspend fun readPdf(
        source: ImportSource,
        detected: MimeDetection.Detected,
        sha: String,
    ): PaperSourceReadResult {
        val extractor = pdfTextExtractor
            ?: return failure(
                ImportErrorCode.PDF_ENGINE_UNAVAILABLE,
                "当前构建未启用 PDF 解析",
                source,
                sha,
            )
        val options = PdfExtractOptions(
            maxBytes = policy.maxFileBytes,
            maxPages = policy.maxPdfPages,
        )
        val extracted = extractor.extract(source.bytes, options)
        return when {
            extracted.status == ParseStatus.PARSED && extracted.pages.isNotEmpty() ->
                successFromPdf(source, detected, sha, extracted, usedOcr = false)

            extracted.scanned || extracted.errorCode == "pdf_scanned_no_text" ->
                readScannedPdf(source, detected, sha, extracted)

            else -> PaperSourceReadResult.Failure(
                ImportError(
                    code = mapPdfErrorCode(extracted.errorCode),
                    message = extracted.error ?: "PDF 解析失败",
                    fileName = source.fileName,
                    sha256 = sha,
                ),
            )
        }
    }

    private suspend fun readScannedPdf(
        source: ImportSource,
        detected: MimeDetection.Detected,
        sha: String,
        extracted: PdfExtractResult,
    ): PaperSourceReadResult {
        val recognizer = ocrRecognizer
            ?: return failure(
                ImportErrorCode.SCANNED_NO_TEXT,
                "PDF 没有文本层（扫描件），需要启用离线 OCR 才能导入",
                source,
                sha,
            )
        val renderer = pdfPageRenderer
            ?: return failure(
                ImportErrorCode.SCANNED_NO_TEXT,
                "PDF 没有文本层（扫描件），当前构建缺少页面渲染器",
                source,
                sha,
            )
        val images = try {
            renderer.renderPages(source.bytes, policy.maxOcrPages)
        } catch (t: Throwable) {
            return failure(
                ImportErrorCode.OCR_FAILED,
                "扫描件页面渲染失败",
                source,
                sha,
                t.message,
            )
        }
        if (images.isEmpty()) {
            return failure(ImportErrorCode.OCR_FAILED, "扫描件没有可识别的页面", source, sha)
        }
        val pages = mutableListOf<ExtractedPage>()
        for ((index, image) in images.withIndex()) {
            val ocr = try {
                recognizer.recognize(image)
            } catch (t: Throwable) {
                return failure(
                    ImportErrorCode.OCR_FAILED,
                    "第 ${index + 1} 页 OCR 失败：${t.message.orEmpty()}",
                    source,
                    sha,
                    t.message,
                )
            }
            val normalized = PaperMarkup.normalizeText(ocr.text)
            pages += ExtractedPage(
                page = index + 1,
                text = normalized,
                blocks = ocr.blocks.filter { it.text.isNotBlank() }.mapIndexed { blockIndex, block ->
                    ExtractedBlock(
                        page = index + 1,
                        index = blockIndex,
                        text = PaperTextNormalizer.normalizeWhitespace(block.text),
                        left = block.left,
                        top = block.top,
                        right = block.right,
                        bottom = block.bottom,
                    )
                },
                width = ocr.width,
                height = ocr.height,
            )
        }
        if (pages.all { it.text.isBlank() }) {
            return failure(ImportErrorCode.OCR_FAILED, "扫描件未识别到任何文字", source, sha)
        }
        val text = pagesToMarkdown(pages)
        return success(
            source = source,
            kind = ImportSourceKind.PDF,
            mimeType = detected.source.mimeType,
            text = text,
            pages = pages,
            sha = sha,
            usedOcr = true,
            warnings = detected.warnings + "ocr_used" + images.let {
                if (it.size >= policy.maxOcrPages) listOf("ocr_page_limit") else emptyList()
            } + extracted.warnings,
            metadata = mapOf(
                "ocr_engine" to "mlkit-chinese-bundled",
                "ocr_pages" to pages.size.toString(),
            ),
        )
    }

    private fun successFromPdf(
        source: ImportSource,
        detected: MimeDetection.Detected,
        sha: String,
        extracted: PdfExtractResult,
        usedOcr: Boolean,
    ): PaperSourceReadResult {
        val pages = extracted.pages.map { page ->
            ExtractedPage(
                page = page.page,
                text = PaperMarkup.normalizeText(page.text),
                blocks = page.text.lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .mapIndexed { blockIndex, line ->
                        ExtractedBlock(page = page.page, index = blockIndex, text = line)
                    },
            )
        }.filter { it.text.isNotBlank() || it.blocks.isNotEmpty() }
        if (pages.isEmpty()) {
            return failure(ImportErrorCode.SCANNED_NO_TEXT, "PDF 文本层为空", source, sha)
        }
        val text = pagesToMarkdown(pages)
        return success(
            source = source,
            kind = ImportSourceKind.PDF,
            mimeType = detected.source.mimeType,
            text = text,
            pages = pages,
            sha = sha,
            usedOcr = usedOcr,
            warnings = detected.warnings + extracted.warnings,
            metadata = mapOf("pdf_pages" to pages.size.toString()),
        )
    }

    // ---------------------------------------------------------------------
    // DOCX
    // ---------------------------------------------------------------------

    private fun readDocx(
        source: ImportSource,
        detected: MimeDetection.Detected,
        sha: String,
    ): PaperSourceReadResult {
        val result = docxExtractor.extract(source.bytes, policy, source.fileName)
        if (result.status != ParseStatus.PARSED || result.markdown.isBlank()) {
            return PaperSourceReadResult.Failure(
                ImportError(
                    code = mapDocxErrorCode(result.errorCode),
                    message = result.error ?: "DOCX 解析失败",
                    fileName = source.fileName,
                    sha256 = sha,
                ),
            )
        }
        val page = ExtractedPage(
            page = 1,
            text = result.markdown,
            blocks = result.blocks
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { index, line -> ExtractedBlock(1, index, line) },
        )
        return success(
            source = source,
            kind = ImportSourceKind.DOCX,
            mimeType = detected.source.mimeType,
            text = result.markdown,
            pages = listOf(page),
            sha = sha,
            usedOcr = false,
            warnings = detected.warnings + result.warnings,
            metadata = mapOf(
                "docx_headings" to result.headings.size.toString(),
                "docx_blocks" to result.blocks.size.toString(),
            ),
        )
    }

    // ---------------------------------------------------------------------
    // 图片 OCR
    // ---------------------------------------------------------------------

    private suspend fun readImage(
        source: ImportSource,
        detected: MimeDetection.Detected,
        sha: String,
    ): PaperSourceReadResult {
        val recognizer = ocrRecognizer
            ?: return failure(
                ImportErrorCode.OCR_UNAVAILABLE,
                "当前构建未启用离线 OCR，无法导入图片",
                source,
                sha,
            )
        val ocr = try {
            recognizer.recognize(source.bytes)
        } catch (t: Throwable) {
            return failure(
                ImportErrorCode.OCR_FAILED,
                "图片 OCR 失败：${t.message.orEmpty()}",
                source,
                sha,
                t.message,
            )
        }
        val normalized = PaperMarkup.normalizeText(ocr.text)
        if (normalized.isBlank()) {
            return failure(ImportErrorCode.OCR_FAILED, "图片未识别到任何文字", source, sha)
        }
        val blocks = ocr.blocks.filter { it.text.isNotBlank() }.mapIndexed { index, block ->
            ExtractedBlock(
                page = 1,
                index = index,
                text = PaperTextNormalizer.normalizeWhitespace(block.text),
                left = block.left,
                top = block.top,
                right = block.right,
                bottom = block.bottom,
            )
        }
        val page = ExtractedPage(
            page = 1,
            text = normalized,
            blocks = blocks,
            width = ocr.width,
            height = ocr.height,
        )
        return success(
            source = source,
            kind = ImportSourceKind.IMAGE,
            mimeType = detected.source.mimeType,
            text = normalized,
            pages = listOf(page),
            sha = sha,
            usedOcr = true,
            warnings = detected.warnings + "ocr_used",
            metadata = mapOf(
                "ocr_engine" to "mlkit-chinese-bundled",
                "ocr_blocks" to blocks.size.toString(),
            ),
        )
    }

    // ---------------------------------------------------------------------
    // 工具
    // ---------------------------------------------------------------------

    private fun pagesToMarkdown(pages: List<ExtractedPage>): String =
        pages.joinToString("\n\n") { page ->
            "<!-- page: ${page.page} -->\n${page.text}"
        }

    private fun success(
        source: ImportSource,
        kind: ImportSourceKind,
        mimeType: String,
        text: String,
        pages: List<ExtractedPage>,
        sha: String,
        usedOcr: Boolean,
        warnings: List<String>,
        metadata: Map<String, String>,
    ): PaperSourceReadResult.Success = PaperSourceReadResult.Success(
        PaperSourceDocument(
            fileName = source.fileName,
            kind = kind,
            mimeType = mimeType,
            text = text,
            pages = pages,
            sha256 = sha,
            sizeBytes = source.bytes.size.toLong(),
            usedOcr = usedOcr,
            metadata = metadata,
            warnings = warnings.distinct(),
        ),
    )

    private fun failure(
        code: ImportErrorCode,
        message: String,
        source: ImportSource,
        sha: String,
        cause: String? = null,
    ): PaperSourceReadResult.Failure = PaperSourceReadResult.Failure(
        ImportError(
            code = code,
            message = message,
            fileName = source.fileName,
            sha256 = sha,
            causeMessage = cause,
        ),
    )

    private fun mapPdfErrorCode(code: String?): ImportErrorCode = when (code) {
        "pdf_encrypted" -> ImportErrorCode.ENCRYPTED
        "pdf_page_limit" -> ImportErrorCode.TOO_MANY_PAGES
        "pdf_scanned_no_text" -> ImportErrorCode.SCANNED_NO_TEXT
        "pdf_file_too_large" -> ImportErrorCode.FILE_TOO_LARGE
        "pdf_engine_unavailable" -> ImportErrorCode.PDF_ENGINE_UNAVAILABLE
        else -> ImportErrorCode.BROKEN
    }

    private fun mapDocxErrorCode(code: String?): ImportErrorCode = when (code) {
        "path_traversal" -> ImportErrorCode.PATH_TRAVERSAL
        "decompressed_too_large" -> ImportErrorCode.DECOMPRESSED_TOO_LARGE
        "encrypted" -> ImportErrorCode.ENCRYPTED
        else -> ImportErrorCode.BROKEN
    }

    companion object {
        /** 生产装配：PDFBox-Android 文本层 + PDF 渲染 + ML Kit bundled 中文 OCR。 */
        fun android(context: android.content.Context): PaperSourceReader = PaperSourceReader(
            pdfTextExtractor = PdfBoxPdfTextLayerExtractor(context.applicationContext),
            ocrRecognizer = MlKitChineseOcrRecognizer(),
            pdfPageRenderer = PdfBoxPdfPageRenderer(context.applicationContext),
        )

        /** 仅文本 + 纯 JVM PDF 回退（无 OCR），用于离线降级/测试装配。 */
        fun noOcr(policy: ImportSecurityPolicy = ImportSecurityPolicy()): PaperSourceReader = PaperSourceReader(
            policy = policy,
            pdfTextExtractor = SimplePdfTextLayerExtractor(),
        )

    }
}
