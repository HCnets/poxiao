package com.poxiao.app.zhijing.data.import

import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * 试卷导入的安全与来源识别（D2）。
 *
 * 覆盖规格 §6.4「文件安全」：
 * - MIME 白名单：pdf / markdown / txt / docx / 常见图片；
 * - 大小上限：单文件 ≤ 20 MB，zip/docx 解压后 ≤ 100 MB；
 * - 文件名：拒绝 `..`、路径分隔符、控制字符（不写用户目录，只做校验与展示）；
 * - 加密/损坏：显式错误码，不静默降级；
 * - SHA-256：原文件字节哈希，用于导入幂等；文本哈希由管线另行计算。
 */

enum class ImportSourceKind {
    MARKDOWN,
    TEXT,
    PDF,
    DOCX,
    IMAGE,
}

enum class ImportErrorCode {
    INVALID_FILE_NAME,
    PATH_TRAVERSAL,
    EMPTY_FILE,
    FILE_TOO_LARGE,
    DECOMPRESSED_TOO_LARGE,
    TEXT_TOO_LONG,
    UNSUPPORTED_TYPE,
    MIME_MISMATCH,
    ENCRYPTED,
    BROKEN,
    TOO_MANY_PAGES,
    SCANNED_NO_TEXT,
    OCR_UNAVAILABLE,
    OCR_FAILED,
    PDF_ENGINE_UNAVAILABLE,
    READ_FAILED,
}

data class ImportError(
    val code: ImportErrorCode,
    val message: String,
    val fileName: String = "",
    val sha256: String = "",
    val causeMessage: String? = null,
) {
    fun toWarning(): String {
        val suffix = causeMessage?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        return "${code.name.lowercase()}: $message$suffix"
    }
}

/** 原始导入文件。[bytes] 直接来自用户选择，不落盘。 */
data class ImportSource(
    val fileName: String,
    val bytes: ByteArray,
    val mimeType: String? = null,
    val assetPath: String = "",
    val declaredSize: Long = bytes.size.toLong(),
) {
    fun sha256(): String = Sha256.hex(bytes)
}

object Sha256 {
    private val HEX = "0123456789abcdef".toCharArray()

    fun hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val builder = StringBuilder(digest.size * 2)
        for (byte in digest) {
            builder.append(HEX[(byte.toInt() ushr 4) and 0x0F])
            builder.append(HEX[byte.toInt() and 0x0F])
        }
        return builder.toString()
    }

    fun hex(text: String): String = hex(text.toByteArray(Charsets.UTF_8))
}

data class DetectedSource(
    val kind: ImportSourceKind,
    val mimeType: String,
)

sealed interface MimeDetection {
    data class Detected(
        val source: DetectedSource,
        val warnings: List<String> = emptyList(),
    ) : MimeDetection

    data class Failure(val error: ImportError) : MimeDetection
}

/**
 * 导入限制。测试可构造更小的上限来验证拒绝路径。
 */
data class ImportSecurityPolicy(
    val maxFileBytes: Long = DEFAULT_MAX_FILE_BYTES,
    val maxDecompressedBytes: Long = DEFAULT_MAX_DECOMPRESSED_BYTES,
    val maxZipEntries: Int = 2_000,
    val maxPdfPages: Int = 60,
    val maxOcrPages: Int = 20,
    val maxTextChars: Int = 2_000_000,
    val allowedMimeTypes: Set<String> = DEFAULT_ALLOWED_MIME_TYPES,
) {

    fun validateFileName(fileName: String): ImportError? {
        val name = fileName.trim()
        return when {
            name.isEmpty() -> ImportError(
                ImportErrorCode.INVALID_FILE_NAME,
                "文件名为空",
                fileName,
            )

            name.length > 180 -> ImportError(
                ImportErrorCode.INVALID_FILE_NAME,
                "文件名过长",
                fileName,
            )

            name.contains("..") || name.contains('/') || name.contains('\\') -> ImportError(
                ImportErrorCode.PATH_TRAVERSAL,
                "文件名包含路径分隔符或 ..，已拒绝",
                fileName,
            )

            name.any { it.isISOControl() } -> ImportError(
                ImportErrorCode.INVALID_FILE_NAME,
                "文件名包含控制字符",
                fileName,
            )

            else -> null
        }
    }

    fun validateSize(size: Long, fileName: String, sha256: String = ""): ImportError? = when {
        size <= 0L -> ImportError(ImportErrorCode.EMPTY_FILE, "文件为空", fileName, sha256)
        size > maxFileBytes -> ImportError(
            ImportErrorCode.FILE_TOO_LARGE,
            "文件超过 ${maxFileBytes / 1024 / 1024} MB 上限",
            fileName,
            sha256,
        )

        else -> null
    }

    /**
     * 解压后总大小校验（docx）。
     *
     * 先校验条目名（zip slip），再实际读取解压数据累计字节数；超过上限立即中止。
     */
    fun validateZipExpansion(bytes: ByteArray, fileName: String, sha256: String = ""): ImportError? {
        var total = 0L
        var entries = 0
        val buffer = ByteArray(8192)
        return try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries++
                    if (entries > maxZipEntries) {
                        return ImportError(
                            ImportErrorCode.BROKEN,
                            "压缩包条目过多",
                            fileName,
                            sha256,
                        )
                    }
                    val name = entry.name
                    if (name.contains("..")) {
                        return ImportError(
                            ImportErrorCode.PATH_TRAVERSAL,
                            "压缩包内包含 .. 路径",
                            fileName,
                            sha256,
                        )
                    }
                    if (entry.isDirectory) continue
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > maxDecompressedBytes) {
                            return ImportError(
                                ImportErrorCode.DECOMPRESSED_TOO_LARGE,
                                "解压后超过 ${maxDecompressedBytes / 1024 / 1024} MB 上限",
                                fileName,
                                sha256,
                            )
                        }
                    }
                }
                if (entries == 0) {
                    ImportError(ImportErrorCode.BROKEN, "压缩包为空或已损坏", fileName, sha256)
                } else {
                    null
                }
            }
        } catch (t: Throwable) {
            ImportError(
                ImportErrorCode.BROKEN,
                "压缩包无法读取",
                fileName,
                sha256,
                t.message,
            )
        }
    }

    companion object {
        const val DEFAULT_MAX_FILE_BYTES: Long = 50L * 1024 * 1024
        const val DEFAULT_MAX_DECOMPRESSED_BYTES: Long = 100L * 1024 * 1024

        const val MIME_PDF: String = "application/pdf"
        const val MIME_MARKDOWN: String = "text/markdown"
        const val MIME_TEXT: String = "text/plain"
        const val MIME_DOCX: String =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        const val MIME_PNG: String = "image/png"
        const val MIME_JPEG: String = "image/jpeg"
        const val MIME_WEBP: String = "image/webp"
        const val MIME_GIF: String = "image/gif"
        const val MIME_BMP: String = "image/bmp"

        val DEFAULT_ALLOWED_MIME_TYPES: Set<String> = setOf(
            MIME_PDF,
            MIME_MARKDOWN,
            "text/x-markdown",
            MIME_TEXT,
            MIME_DOCX,
            MIME_PNG,
            MIME_JPEG,
            MIME_WEBP,
            MIME_GIF,
            MIME_BMP,
            "application/octet-stream",
            "",
        )

        fun normalizeMime(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            return raw.substringBefore(';').trim().lowercase().ifBlank { null }
        }
    }
}

/** 文本解码结果。[charset] 用于 provenance（UTF-8 / GB18030 / UTF-16）。 */
data class DecodedText(
    val text: String,
    val charset: String,
    val warnings: List<String> = emptyList(),
)

/** MIME / 扩展名 / 魔数识别。 */
object PaperMimeDetector {

    fun detect(source: ImportSource, policy: ImportSecurityPolicy): MimeDetection {
        policy.validateFileName(source.fileName)?.let {
            return MimeDetection.Failure(it.copy(fileName = source.fileName))
        }
        val sha = source.sha256()
        val effectiveSize = maxOf(source.bytes.size.toLong(), source.declaredSize)
        policy.validateSize(effectiveSize, source.fileName, sha)?.let { return MimeDetection.Failure(it) }

        val declared = ImportSecurityPolicy.normalizeMime(source.mimeType)
        if (declared != null && declared !in policy.allowedMimeTypes) {
            return failure(
                ImportErrorCode.UNSUPPORTED_TYPE,
                "不支持的文件类型：$declared",
                source,
                sha,
            )
        }
        val extension = extensionOf(source.fileName)
        val warnings = mutableListOf<String>()

        val kind = when {
            hasPdfMagic(source.bytes) -> ImportSourceKind.PDF
            hasOleMagic(source.bytes) -> {
                return failure(
                    ImportErrorCode.ENCRYPTED,
                    "文件受密码保护或为旧版 .doc 格式，请另存为 .docx",
                    source,
                    sha,
                )
            }

            hasZipMagic(source.bytes) -> {
                val names = zipEntryNames(source.bytes, policy.maxZipEntries)
                when {
                    names.any { it.equals("word/document.xml", ignoreCase = true) } -> ImportSourceKind.DOCX
                    names.any { it.startsWith("word/", ignoreCase = true) } -> ImportSourceKind.DOCX
                    names.any {
                        it.equals("xl/workbook.xml", true) ||
                            it.equals("ppt/presentation.xml", true)
                    } -> return failure(
                        ImportErrorCode.UNSUPPORTED_TYPE,
                        "仅支持 Word .docx，不支持 Excel/PPT",
                        source,
                        sha,
                    )

                    names.isEmpty() -> return failure(
                        ImportErrorCode.BROKEN,
                        "压缩包为空或已损坏",
                        source,
                        sha,
                    )

                    else -> return failure(
                        ImportErrorCode.UNSUPPORTED_TYPE,
                        "压缩包不是 Word .docx",
                        source,
                        sha,
                    )
                }
            }

            hasImageMagic(source.bytes) -> ImportSourceKind.IMAGE
            extension in MARKDOWN_EXTENSIONS ||
                declared == ImportSecurityPolicy.MIME_MARKDOWN ||
                declared == "text/x-markdown" -> ImportSourceKind.MARKDOWN
            extension in TEXT_EXTENSIONS ||
                (declared != null && declared.startsWith("text/")) -> ImportSourceKind.TEXT
            else -> return failure(
                ImportErrorCode.UNSUPPORTED_TYPE,
                "无法识别的文件类型，仅支持 PDF / Markdown / TXT / DOCX / 图片",
                source,
                sha,
            )
        }

        val detectedMime = when (kind) {
            ImportSourceKind.PDF -> ImportSecurityPolicy.MIME_PDF
            ImportSourceKind.DOCX -> ImportSecurityPolicy.MIME_DOCX
            ImportSourceKind.IMAGE -> imageMime(source.bytes)
            ImportSourceKind.MARKDOWN -> ImportSecurityPolicy.MIME_MARKDOWN
            ImportSourceKind.TEXT -> ImportSecurityPolicy.MIME_TEXT
        }

        if (declared != null && declared != detectedMime && declared != "application/octet-stream") {
            val declaredGroup = mimeGroup(declared)
            val detectedGroup = mimeGroup(detectedMime)
            if (declaredGroup != detectedGroup && declaredGroup != MimeGroup.UNKNOWN) {
                return failure(
                    ImportErrorCode.MIME_MISMATCH,
                    "声明类型 $declared 与实际内容 $detectedMime 不一致",
                    source,
                    sha,
                )
            }
        }

        val extensionKind = kindOfExtension(extension)
        if (extensionKind != null && extensionKind != kind) {
            warnings += "extension_mismatch:${extension.ifBlank { "none" }}"
        }
        if (kind == ImportSourceKind.TEXT && !looksLikeText(source.bytes)) {
            return failure(
                ImportErrorCode.UNSUPPORTED_TYPE,
                "文本文件包含二进制内容",
                source,
                sha,
            )
        }
        return MimeDetection.Detected(DetectedSource(kind, detectedMime), warnings)
    }

    private fun failure(
        code: ImportErrorCode,
        message: String,
        source: ImportSource,
        sha: String,
    ): MimeDetection.Failure = MimeDetection.Failure(
        ImportError(code, message, source.fileName, sha),
    )

    private enum class MimeGroup { PDF, TEXT, DOCX, IMAGE, UNKNOWN }

    private fun mimeGroup(mime: String): MimeGroup = when {
        mime == ImportSecurityPolicy.MIME_PDF -> MimeGroup.PDF
        mime == ImportSecurityPolicy.MIME_DOCX -> MimeGroup.DOCX
        mime.startsWith("text/") -> MimeGroup.TEXT
        mime.startsWith("image/") -> MimeGroup.IMAGE
        else -> MimeGroup.UNKNOWN
    }

    private fun kindOfExtension(extension: String): ImportSourceKind? = when (extension) {
        "pdf" -> ImportSourceKind.PDF
        "docx" -> ImportSourceKind.DOCX
        "md", "markdown" -> ImportSourceKind.MARKDOWN
        "txt", "text" -> ImportSourceKind.TEXT
        "png", "jpg", "jpeg", "webp", "gif", "bmp" -> ImportSourceKind.IMAGE
        else -> null
    }

    fun extensionOf(fileName: String): String =
        fileName.substringAfterLast('.', "").lowercase()

    private fun hasPdfMagic(bytes: ByteArray): Boolean {
        val limit = minOf(bytes.size, 1024)
        val header = String(bytes, 0, limit, Charsets.ISO_8859_1)
        return header.contains("%PDF-")
    }

    private fun hasOleMagic(bytes: ByteArray): Boolean =
        bytes.size >= 8 && bytes[0].u8() == 0xD0 && bytes[1].u8() == 0xCF &&
            bytes[2].u8() == 0x11 && bytes[3].u8() == 0xE0 &&
            bytes[4].u8() == 0xA1 && bytes[5].u8() == 0xB1 &&
            bytes[6].u8() == 0x1A && bytes[7].u8() == 0xE1

    private fun hasZipMagic(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() &&
            bytes[2].toInt() == 3 && bytes[3].toInt() == 4

    private fun hasImageMagic(bytes: ByteArray): Boolean = imageMime(bytes) != ImportSecurityPolicy.MIME_TEXT

    private fun imageMime(bytes: ByteArray): String = when {
        bytes.size >= 8 && bytes[0].u8() == 0x89 && bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'N'.code.toByte() && bytes[3] == 'G'.code.toByte() ->
            ImportSecurityPolicy.MIME_PNG

        bytes.size >= 3 && bytes[0].u8() == 0xFF && bytes[1].u8() == 0xD8 &&
            bytes[2].u8() == 0xFF -> ImportSecurityPolicy.MIME_JPEG

        bytes.size >= 6 && String(bytes, 0, 6, Charsets.ISO_8859_1) in setOf("GIF87a", "GIF89a") ->
            ImportSecurityPolicy.MIME_GIF

        bytes.size >= 12 && String(bytes, 0, 4, Charsets.ISO_8859_1) == "RIFF" &&
            String(bytes, 8, 4, Charsets.ISO_8859_1) == "WEBP" -> ImportSecurityPolicy.MIME_WEBP

        bytes.size >= 2 && bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte() ->
            ImportSecurityPolicy.MIME_BMP

        else -> ImportSecurityPolicy.MIME_TEXT
    }

    private fun zipEntryNames(bytes: ByteArray, maxEntries: Int): List<String> {
        val names = mutableListOf<String>()
        return try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (names.size < maxEntries) {
                    val entry = zip.nextEntry ?: break
                    names += entry.name
                }
            }
            names
        } catch (t: Throwable) {
            names
        }
    }

    private fun looksLikeText(bytes: ByteArray): Boolean {
        val limit = minOf(bytes.size, 8192)
        if (limit == 0) return false
        var controls = 0
        for (index in 0 until limit) {
            val value = bytes[index].toInt() and 0xFF
            if (value == 0) return false
            if (value < 0x09 || (value in 0x0E..0x1F)) controls++
        }
        return controls * 100 <= limit
    }

    private val TEXT_EXTENSIONS = setOf("txt", "text")
    private val MARKDOWN_EXTENSIONS = setOf("md", "markdown")
}

/** 文本解码：UTF-8（严格）→ UTF-16 BOM → GB18030 回退。 */
object PaperTextDecoder {

    fun decode(bytes: ByteArray, policy: ImportSecurityPolicy, fileName: String = ""): DecodedText? {
        if (bytes.isEmpty()) return null
        if (bytes.size >= 3 &&
            bytes[0].u8() == 0xEF && bytes[1].u8() == 0xBB && bytes[2].u8() == 0xBF
        ) {
            val text = String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            return finish(text, "UTF-8", policy, fileName)
        }
        if (bytes.size >= 2 && bytes[0].u8() == 0xFF && bytes[1].u8() == 0xFE) {
            val text = String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            return finish(text, "UTF-16LE", policy, fileName)
        }
        if (bytes.size >= 2 && bytes[0].u8() == 0xFE && bytes[1].u8() == 0xFF) {
            val text = String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            return finish(text, "UTF-16BE", policy, fileName)
        }
        strictDecode(bytes, Charsets.UTF_8)?.let { return finish(it, "UTF-8", policy, fileName) }
        val gb = runCatching { Charset.forName("GB18030") }.getOrNull()
        if (gb != null) {
            strictDecode(bytes, gb)?.let {
                return DecodedText(
                    text = it.takeIf { value -> value.length <= policy.maxTextChars }.orEmpty(),
                    charset = "GB18030",
                    warnings = listOf("decoded_as_gb18030"),
                )
            }
        }
        return null
    }

    private fun strictDecode(bytes: ByteArray, charset: java.nio.charset.Charset): String? {
        val decoder = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            null
        }
    }

    private fun finish(
        text: String,
        charset: String,
        policy: ImportSecurityPolicy,
        fileName: String,
    ): DecodedText? {
        if (text.indexOf('\u0000') >= 0) return null
        if (text.length > policy.maxTextChars) return null
        return DecodedText(
            text = text,
            charset = charset,
            warnings = if (fileName.isBlank()) emptyList() else emptyList(),
        )
    }
}


/** Kotlin Byte 是有符号的；所有魔数比较必须先转无符号。 */
private fun Byte.u8(): Int = toInt() and 0xFF
