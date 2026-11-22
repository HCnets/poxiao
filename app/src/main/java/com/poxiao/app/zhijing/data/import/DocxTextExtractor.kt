package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.domain.paper.ParseStatus
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFTable
import java.io.ByteArrayInputStream

/**
 * DOCX 文本抽取（Apache POI）。
 *
 * 只读文本：段落 + 表格，不执行宏、不解析公式图片（保留文字占位）。
 * 标题样式（`Heading1`/`标题 1`/数字样式 ID）会转成 Markdown `##` 并回传 [PaperHeading]，
 * 用于无大纲时的自动考点归纳。
 */
class DocxTextExtractor {

    data class Result(
        val status: ParseStatus,
        val markdown: String = "",
        val blocks: List<String> = emptyList(),
        val headings: List<PaperHeading> = emptyList(),
        val errorCode: String? = null,
        val error: String? = null,
        val warnings: List<String> = emptyList(),
    )

    fun extract(
        bytes: ByteArray,
        policy: ImportSecurityPolicy = ImportSecurityPolicy(),
        fileName: String = "",
    ): Result {
        policy.validateZipExpansion(bytes, fileName.ifBlank { "document.docx" })
            ?.let { error ->
                return Result(
                    status = ParseStatus.FAILED,
                    errorCode = error.code.name.lowercase(),
                    error = error.message,
                )
            }

        return try {
            ByteArrayInputStream(bytes).use { input ->
                XWPFDocument(input).use { document ->
                    val lines = mutableListOf<String>()
                    val blocks = mutableListOf<String>()
                    val headings = mutableListOf<PaperHeading>()
                    var sawTable = false

                    for (element in document.bodyElements) {
                        when (element) {
                            is XWPFParagraph -> {
                                val text = element.text.trim()
                                if (text.isEmpty()) {
                                    if (lines.isNotEmpty() && lines.last().isNotEmpty()) lines += ""
                                    continue
                                }
                                val level = headingLevel(element)
                                if (level != null) {
                                    val heading = PaperMarkup.normalizeHeading(text)
                                    if (heading.isNotBlank()) {
                                        lines += "${"#".repeat(level)} $heading"
                                        headings += PaperHeading(level = level, text = heading)
                                        blocks += heading
                                    }
                                } else {
                                    lines += text
                                    blocks += text
                                }
                            }

                            is XWPFTable -> {
                                sawTable = true
                                for (row in element.rows) {
                                    val cells = row.tableCells.map { it.text.trim() }
                                    if (cells.all { it.isEmpty() }) continue
                                    val line = cells.joinToString(" | ")
                                    lines += line
                                    blocks += line
                                }
                                lines += ""
                            }

                            else -> Unit
                        }
                    }

                    val markdown = PaperMarkup.normalizeText(lines.joinToString("\n"))
                    if (markdown.isBlank()) {
                        Result(
                            status = ParseStatus.FAILED,
                            errorCode = "docx_empty",
                            error = "DOCX 没有可读取的文字",
                        )
                    } else {
                        Result(
                            status = ParseStatus.PARSED,
                            markdown = markdown,
                            blocks = blocks,
                            headings = headings,
                            warnings = if (sawTable) listOf("docx_table_flattened") else emptyList(),
                        )
                    }
                }
            }
        } catch (t: Throwable) {
            Result(
                status = ParseStatus.FAILED,
                errorCode = "docx_broken",
                error = "DOCX 无法读取（可能已损坏或受密码保护）",
                warnings = listOfNotNull(t.message),
            )
        }
    }

    private fun headingLevel(paragraph: XWPFParagraph): Int? {
        val styleId = paragraph.styleID?.trim().orEmpty()
        val style = paragraph.style?.trim().orEmpty()
        val candidates = listOf(style, styleId).filter { it.isNotBlank() }
        for (candidate in candidates) {
            val lower = candidate.lowercase()
            if (lower.contains("heading") || lower.contains("标题")) {
                val digit = lower.lastOrNull { it.isDigit() }?.digitToInt() ?: 1
                // Word Heading1 对应章节，不是试卷标题；整体下移一级，保留 `#` 给文档标题。
                return (digit + 1).coerceIn(2, 6)
            }
            if (candidate.length == 1 && candidate[0] in '1'..'5') {
                return (candidate[0].digitToInt() + 1).coerceIn(2, 6)
            }
        }
        return null
    }
}

/** 供测试与调用方复用的空 DOCX 结果摘要。 */
internal fun DocxTextExtractor.Result.errorSummary(): String =
    errorCode?.let { "$it: ${error.orEmpty()}" } ?: error.orEmpty()
