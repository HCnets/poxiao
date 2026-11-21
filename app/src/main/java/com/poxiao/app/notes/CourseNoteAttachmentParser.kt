package com.poxiao.app.notes

import android.content.Context
import java.io.File
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/**
 * 笔记附件文本抽取工具。
 *
 * v1.31.0 Forge B6：
 * - 仅支持 .txt / .md 文本抽取
 * - 其他格式标记为 unsupported
 * - 抽取结果写入 filesDir/course_note_parsed/{attachmentId}.txt
 */
object CourseNoteAttachmentParser {

    private const val PARSED_DIR = "course_note_parsed"
    private const val PREVIEW_MAX_LENGTH = 200
    private const val TEXT_PLAIN = "text/plain"
    private const val TEXT_MARKDOWN = "text/markdown"

    /**
     * 抽取附件文本。
     *
     * @param attachmentFile 附件实际文件
     * @param mimeType MIME 类型
     * @param appContext 应用上下文（用于 parsed 目录）
     * @return ParseResult(status, preview, relativeTextPath)
     */
    fun parse(
        attachmentFile: File,
        mimeType: String,
        appContext: Context,
    ): ParseResult {
        if (!attachmentFile.exists() || !attachmentFile.isFile) {
            return ParseResult("failed", "", null)
        }

        val extension = attachmentFile.extension.lowercase()
        val isTextType = mimeType.startsWith(TEXT_PLAIN) ||
            mimeType.startsWith(TEXT_MARKDOWN) ||
            extension == "txt" ||
            extension == "md"

        if (!isTextType) {
            return ParseResult("unsupported", "", null)
        }

        return try {
            val text = attachmentFile.readText(StandardCharsets.UTF_8)
            val preview = text.take(PREVIEW_MAX_LENGTH)
            val parsedDir = File(appContext.filesDir, PARSED_DIR).apply { mkdirs() }
            val textFile = File(parsedDir, "${attachmentFile.nameWithoutExtension}.txt")
            textFile.writeText(text, StandardCharsets.UTF_8)
            ParseResult(
                status = "parsed",
                preview = preview,
                relativeTextPath = "$PARSED_DIR/${textFile.name}",
            )
        } catch (e: Exception) {
            // 降级尝试系统默认 charset
            try {
                val text = attachmentFile.readText(Charset.defaultCharset())
                val preview = text.take(PREVIEW_MAX_LENGTH)
                val parsedDir = File(appContext.filesDir, PARSED_DIR).apply { mkdirs() }
                val textFile = File(parsedDir, "${attachmentFile.nameWithoutExtension}.txt")
                textFile.writeText(text, Charset.defaultCharset())
                ParseResult(
                    status = "parsed",
                    preview = preview,
                    relativeTextPath = "$PARSED_DIR/${textFile.name}",
                )
            } catch (e2: Exception) {
                ParseResult("failed", "", null)
            }
        }
    }

    /**
     * 读取已抽取的完整文本。
     */
    fun loadParsedText(relativeTextPath: String?, appContext: Context): String {
        if (relativeTextPath.isNullOrBlank()) return ""
        return try {
            val file = File(appContext.filesDir, relativeTextPath)
            if (file.exists()) file.readText(StandardCharsets.UTF_8) else ""
        } catch (_: Exception) {
            ""
        }
    }

    data class ParseResult(
        val status: String,      // "not_parsed" | "parsed" | "unsupported" | "failed"
        val preview: String,     // 前 200 字预览
        val relativeTextPath: String?, // 相对于 filesDir 的路径
    )
}
