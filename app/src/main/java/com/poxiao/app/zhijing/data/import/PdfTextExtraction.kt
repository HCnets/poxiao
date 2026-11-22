package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.domain.paper.ParseStatus
import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

/**
 * PDF 文本层抽取接口（D2）。
 *
 * 生产实现：`PdfBoxPdfTextLayerExtractor`（PDFBox-Android）。
 * JVM 回退/测试实现：[SimplePdfTextLayerExtractor]（仅支持未加密、未使用对象流压缩的简单 PDF）。
 *
 * 限制（规格 §6.3）：单文件 ≤ 20 MB、页数 ≤ 60；失败必须带明确 errorCode。
 */
interface PdfTextLayerExtractor {
    fun extract(bytes: ByteArray, options: PdfExtractOptions = PdfExtractOptions()): PdfExtractResult
}

data class PdfExtractOptions(
    val maxBytes: Long = ImportSecurityPolicy.DEFAULT_MAX_FILE_BYTES,
    val maxPages: Int = 60,
    val password: String = "",
)

data class PdfPageText(
    val page: Int,
    val text: String,
)

data class PdfExtractResult(
    val status: ParseStatus,
    val pages: List<PdfPageText>,
    val error: String? = null,
    val errorCode: String? = null,
    val encrypted: Boolean = false,
    val scanned: Boolean = false,
    val warnings: List<String> = emptyList(),
) {
    /** 转成解析器可读的 Markdown：每页前插入页码标记。 */
    fun toMarkdown(): String = pages.joinToString("\n\n") { page ->
        "<!-- page: ${page.page} -->\n${page.text}"
    }

    val pageCount: Int
        get() = pages.size
}

/**
 * 纯 JVM 的简单 PDF 文本层抽取。
 *
 * 支持：
 * - `%PDF-` 文件头校验；
 * - `/Encrypt` 检测（加密 → 明确错误）；
 * - 未压缩内容流（BT/ET、Tj、TJ、Td/TD/Tm/T*、'、"）；
 * - PDF 字面量字符串转义、十六进制字符串（UTF-16BE BOM 中文）；
 * - FlateDecode 内容流（Inflater 解压）。
 *
 * 不支持：对象流（ObjStm）压缩的 PDF、CID 字体映射。找不到任何文本时：
 * - 若存在 `/Type /Page` → 判定为扫描件（`pdf_scanned_no_text`）；
 * - 否则判定为损坏（`pdf_broken`）。
 */
class SimplePdfTextLayerExtractor : PdfTextLayerExtractor {

    override fun extract(bytes: ByteArray, options: PdfExtractOptions): PdfExtractResult {
        if (bytes.size > options.maxBytes) {
            return failure(
                code = "pdf_file_too_large",
                message = "PDF 超过 ${options.maxBytes / 1024 / 1024} MB 上限",
            )
        }
        val ascii = String(bytes, Charsets.ISO_8859_1)
        if (!ascii.contains(PDF_HEADER)) {
            return failure(code = "pdf_broken", message = "不是有效的 PDF 文件")
        }
        if (ENCRYPT.containsMatchIn(ascii)) {
            return PdfExtractResult(
                status = ParseStatus.FAILED,
                pages = emptyList(),
                error = "PDF 已加密，无法在本机读取",
                errorCode = "pdf_encrypted",
                encrypted = true,
            )
        }

        val pageCount = countPages(ascii)
        if (pageCount > options.maxPages) {
            return failure(
                code = "pdf_page_limit",
                message = "PDF 页数 $pageCount 超过 ${options.maxPages} 页上限",
            )
        }

        val pages = mutableListOf<PdfPageText>()
        var warnings = emptyList<String>()
        val streams = extractContentStreams(bytes, ascii)
        for (stream in streams) {
            val text = extractText(stream)
            if (text.isBlank()) continue
            pages += PdfPageText(page = pages.size + 1, text = text)
        }
        if (pages.isEmpty()) {
            if (pageCount > 0 && PAGE_OBJECT.containsMatchIn(ascii)) {
                return PdfExtractResult(
                    status = ParseStatus.UNSUPPORTED,
                    pages = emptyList(),
                    error = "PDF 没有可提取的文本层，可能是扫描件",
                    errorCode = "pdf_scanned_no_text",
                    scanned = true,
                )
            }
            return failure(code = "pdf_no_content_stream", message = "PDF 中没有可解析的内容流")
        }
        if (pages.size < pageCount) {
            warnings += "pdf_pages_without_text:${pageCount - pages.size}"
        }
        return PdfExtractResult(
            status = ParseStatus.PARSED,
            pages = pages,
            warnings = warnings,
        )
    }

    // ---------------------------------------------------------------------
    // 流定位 / 解压
    // ---------------------------------------------------------------------

    private fun extractContentStreams(bytes: ByteArray, ascii: String): List<String> {
        val streams = mutableListOf<String>()
        var searchFrom = 0
        while (searchFrom < ascii.length) {
            val streamIndex = ascii.indexOf("stream", searchFrom)
            if (streamIndex < 0) break
            // 跳过 "endstream" 中的 "stream"
            if (streamIndex > 0 && ascii[streamIndex - 1].isLetter()) {
                searchFrom = streamIndex + 6
                continue
            }
            val dictStart = maxOf(0, streamIndex - 400)
            val dictionary = ascii.substring(dictStart, streamIndex)
            if (BINARY_STREAM_HINTS.any { dictionary.contains(it) }) {
                searchFrom = streamIndex + 6
                continue
            }
            var dataStart = streamIndex + 6
            if (dataStart < bytes.size && bytes[dataStart] == '\r'.code.toByte()) dataStart++
            if (dataStart < bytes.size && bytes[dataStart] == '\n'.code.toByte()) dataStart++
            val end = ascii.indexOf("endstream", dataStart)
            if (end < 0 || end < dataStart) break
            val raw = bytes.copyOfRange(dataStart, end)
            val decoded = if (dictionary.contains("/FlateDecode")) inflate(raw) ?: raw else raw
            val content = String(decoded, Charsets.ISO_8859_1)
            if (!content.contains("BT") && !content.contains("Tj") && !content.contains("TJ")) {
                searchFrom = end + "endstream".length
                continue
            }
            streams += content
            searchFrom = end + "endstream".length
        }
        return streams
    }

    private fun inflate(data: ByteArray): ByteArray? {
        val inflater = Inflater()
        return try {
            inflater.setInput(data)
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var guard = 0
            while (!inflater.finished() && guard < 100_000) {
                val read = inflater.inflate(buffer)
                if (read == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    out.write(buffer, 0, read)
                }
                guard++
            }
            out.toByteArray()
        } catch (t: Throwable) {
            null
        } finally {
            inflater.end()
        }
    }

    private fun countPages(ascii: String): Int {
        val count = PAGE_OBJECT.findAll(ascii).count()
        return if (count > 0) count else if (PDF_HEADER in ascii) 1 else 0
    }

    // ---------------------------------------------------------------------
    // 内容流文本提取
    // ---------------------------------------------------------------------

    private fun extractText(stream: String): String {
        val lines = mutableListOf<String>()
        val current = StringBuilder()
        val pending = StringBuilder()
        val numbers = ArrayDeque<Double>()
        var index = 0

        fun flushLine() {
            val line = current.toString().trim()
            if (line.isNotEmpty()) lines += line
            current.setLength(0)
        }

        fun showPending() {
            if (pending.isEmpty()) return
            current.append(pending)
            pending.setLength(0)
        }

        while (index < stream.length) {
            val char = stream[index]
            when {
                char.isWhitespace() -> index++

                char == '%' -> {
                    while (index < stream.length && stream[index] != '\n') index++
                }

                char == '(' -> {
                    val (text, next) = readLiteralString(stream, index)
                    pending.append(text)
                    index = next
                }

                char == '<' && stream.getOrNull(index + 1) != '<' -> {
                    val (text, next) = readHexString(stream, index)
                    pending.append(text)
                    index = next
                }

                char == '<' && stream.getOrNull(index + 1) == '<' -> {
                    val end = stream.indexOf(">>", index + 2)
                    index = if (end < 0) stream.length else end + 2
                }

                char == '[' -> {
                    val (text, next) = readArray(stream, index)
                    pending.append(text)
                    index = next
                }

                char == ']' || char == '>' || char == ')' -> index++

                char == '/' -> {
                    index++
                    while (index < stream.length && !isDelimiter(stream[index])) index++
                }

                char.isDigit() || char == '-' || char == '+' || char == '.' -> {
                    val start = index
                    while (index < stream.length && !isDelimiter(stream[index])) index++
                    stream.substring(start, index).toDoubleOrNull()?.let { numbers.addLast(it) }
                }

                else -> {
                    val start = index
                    while (index < stream.length && !isDelimiter(stream[index])) index++
                    if (start == index) {
                        index++
                        continue
                    }
                    val token = stream.substring(start, index)
                    when (token) {
                        "Tj" -> showPending()
                        "TJ" -> showPending()
                        "'" -> {
                            flushLine()
                            showPending()
                        }

                        "\"" -> {
                            flushLine()
                            showPending()
                        }

                        "T*", "BT", "ET" -> flushLine()
                        "Td", "TD" -> {
                            val y = numbers.lastOrNull() ?: 0.0
                            if (kotlin.math.abs(y) > 0.01) flushLine()
                        }

                        "Tm" -> {
                            val y = numbers.lastOrNull() ?: 0.0
                            if (kotlin.math.abs(y) > 0.01) flushLine()
                        }
                    }
                    numbers.clear()
                }
            }
        }
        flushLine()
        return lines.joinToString("\n").trim()
    }

    private fun isDelimiter(char: Char): Boolean =
        char.isWhitespace() || char in "()<>[]{}/%"

    private fun readLiteralString(stream: String, start: Int): Pair<String, Int> {
        val builder = StringBuilder()
        var index = start + 1
        var depth = 1
        while (index < stream.length) {
            val char = stream[index]
            when {
                char == '\\' -> {
                    index++
                    if (index >= stream.length) break
                    when (val escaped = stream[index]) {
                        'n' -> builder.append('\n')
                        'r' -> builder.append('\r')
                        't' -> builder.append('\t')
                        'b' -> builder.append('\b')
                        'f' -> builder.append('\u000C')
                        '(', ')', '\\' -> builder.append(escaped)
                        '\r' -> {
                            if (stream.getOrNull(index + 1) == '\n') index++
                        }

                        '\n' -> Unit
                        in '0'..'7' -> {
                            var value = 0
                            var count = 0
                            while (count < 3 && index < stream.length && stream[index] in '0'..'7') {
                                value = value * 8 + (stream[index] - '0')
                                index++
                                count++
                            }
                            index--
                            builder.append(value.toChar())
                        }

                        else -> builder.append(escaped)
                    }
                    index++
                }

                char == '(' -> {
                    depth++
                    builder.append(char)
                    index++
                }

                char == ')' -> {
                    depth--
                    index++
                    if (depth == 0) return builder.toString() to index
                    builder.append(char)
                }

                else -> {
                    builder.append(char)
                    index++
                }
            }
        }
        return builder.toString() to index
    }

    private fun readHexString(stream: String, start: Int): Pair<String, Int> {
        val end = stream.indexOf('>', start + 1)
        if (end < 0) return "" to stream.length
        var hex = stream.substring(start + 1, end).filter { !it.isWhitespace() }
        if (hex.length % 2 == 1) hex += "0"
        val bytes = hex.chunked(2)
            .mapNotNull { it.toIntOrNull(16)?.toByte() }
            .toByteArray()
        val text = if (bytes.size >= 2 &&
            bytes[0].u8() == 0xFE && bytes[1].u8() == 0xFF
        ) {
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        } else {
            String(bytes, Charsets.ISO_8859_1)
        }
        return text to (end + 1)
    }

    private fun readArray(stream: String, start: Int): Pair<String, Int> {
        val builder = StringBuilder()
        var index = start + 1
        while (index < stream.length) {
            when {
                stream[index] == ']' -> return builder.toString() to (index + 1)
                stream[index] == '(' -> {
                    val (text, next) = readLiteralString(stream, index)
                    builder.append(text)
                    index = next
                }

                stream[index] == '<' && stream.getOrNull(index + 1) != '<' -> {
                    val (text, next) = readHexString(stream, index)
                    builder.append(text)
                    index = next
                }

                stream[index].isDigit() || stream[index] in "-+." -> {
                    val numberStart = index
                    while (index < stream.length &&
                        (stream[index].isDigit() || stream[index] in "-+.")
                    ) {
                        index++
                    }
                    val number = stream.substring(numberStart, index).toDoubleOrNull()
                    // TJ 中的大负值代表字间距，转成空格
                    if (number != null && number <= -150.0) builder.append(' ')
                }

                else -> index++
            }
        }
        return builder.toString() to index
    }

    private fun failure(code: String, message: String): PdfExtractResult = PdfExtractResult(
        status = ParseStatus.FAILED,
        pages = emptyList(),
        error = message,
        errorCode = code,
    )

    companion object {
        private const val PDF_HEADER = "%PDF-"
        private val ENCRYPT = Regex("/Encrypt\\s*(?:\\d+\\s+\\d+\\s+R|<<)")
        private val PAGE_OBJECT = Regex("/Type\\s*/Page(?!s)")
        private val BINARY_STREAM_HINTS = listOf(
            "/Subtype /Image",
            "/Subtype/Image",
            "/FontFile",
            "/ObjStm",
            "/XRef",
            "/Metadata",
            "/ICCBased",
        )
    }
}

/** 11/23 占位实现：不引 PDF 库时明确返回 unsupported，避免污染题库。 */
object UnsupportedPdfTextLayerExtractor : PdfTextLayerExtractor {
    override fun extract(bytes: ByteArray, options: PdfExtractOptions): PdfExtractResult = PdfExtractResult(
        status = ParseStatus.UNSUPPORTED,
        pages = emptyList(),
        error = "PDF text-layer extraction is not enabled in this build",
        errorCode = "pdf_engine_unavailable",
    )
}


private fun Byte.u8(): Int = toInt() and 0xFF
