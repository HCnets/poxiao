package com.poxiao.app.ui.document

import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFRun
import org.apache.poi.xwpf.usermodel.XWPFTable
import org.apache.poi.util.Units
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xslf.usermodel.XSLFSlide
import org.apache.poi.xslf.usermodel.XSLFTextShape
import org.apache.poi.xslf.usermodel.XSLFTextParagraph
import org.apache.poi.xslf.usermodel.XSLFTextRun
import java.io.File
import java.io.FileOutputStream
import java.util.regex.Pattern

object NativeDocumentGenerator {

    // 破晓绿色调 (HEX strings for Word doc)
    private const val PRIMARY_HEX = "229954"    // Forest Green
    private const val TEXT_HEX = "2C3E50"        // Dark Blue Grey
    private const val QUOTE_HEX = "7F8C8D"       // Grey
    private const val SUBTITLE_HEX = "34495E"    // Darker Blue Grey

    // java.awt.Color for PPT (used only when available)
    private val PRIMARY_AWT = java.awt.Color(34, 153, 84)
    private val TEXT_AWT = java.awt.Color(44, 62, 80)
    private val QUOTE_AWT = java.awt.Color(127, 140, 141)
    private val SUBTITLE_AWT = java.awt.Color(52, 73, 94)

    /**
     * 生成 Word 文档 (.docx)
     */
    fun generateDocx(title: String, markdown: String, outputDir: File): File {
        outputDir.mkdirs()
        val outputFile = File(outputDir, "${sanitizeFileName(title)}.docx")

        val doc = XWPFDocument()

        // 页面设置 A4
        val section = doc.document.body.addNewSectPr()
        val pgSz = section.addNewPgSz()
        pgSz.w = 11906  // A4 width in twips
        pgSz.h = 16838  // A4 height in twips
        val pgMar = section.addNewPgMar()
        pgMar.top = 1440    // 1 inch
        pgMar.bottom = 1440
        pgMar.left = 1729   // 1.2 inch
        pgMar.right = 1729

        // 主标题
        val titlePara = doc.createParagraph()
        titlePara.alignment = org.apache.poi.xwpf.usermodel.ParagraphAlignment.CENTER
        val titleRun = titlePara.createRun()
        titleRun.setText(title)
        titleRun.setBold(true)
        titleRun.fontSize = 28
        titleRun.fontFamily = "Microsoft YaHei"
        titleRun.color = PRIMARY_HEX

        // 空行
        doc.createParagraph()

        // 解析 Markdown 内容
        val lines = markdown.split('\n')
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()

            when {
                line.isEmpty() -> { /* skip blank lines */ }

                line.startsWith("### ") -> {
                    val para = doc.createParagraph()
                    val run = para.createRun()
                    run.setText(line.substring(4).replace("**", ""))
                    run.setBold(true)
                    run.fontSize = 16
                    run.fontFamily = "Microsoft YaHei"
                    run.color = SUBTITLE_HEX
                }

                line.startsWith("## ") -> {
                    val para = doc.createParagraph()
                    val run = para.createRun()
                    run.setText(line.substring(3).replace("**", ""))
                    run.setBold(true)
                    run.fontSize = 20
                    run.fontFamily = "Microsoft YaHei"
                    run.color = PRIMARY_HEX
                }

                line.startsWith("# ") -> {
                    val para = doc.createParagraph()
                    val run = para.createRun()
                    run.setText(line.substring(2).replace("**", ""))
                    run.setBold(true)
                    run.fontSize = 24
                    run.fontFamily = "Microsoft YaHei"
                    run.color = PRIMARY_HEX
                }

                line.startsWith("- ") || line.startsWith("* ") -> {
                    val text = line.substring(2)
                    val para = doc.createParagraph()
                    para.style = "List Bullet"
                    addInlineFormattedRuns(para, text)
                }

                line.matches(Regex("^\\d+\\.\\s.*")) -> {
                    val text = line.replace(Regex("^\\d+\\.\\s"), "")
                    val para = doc.createParagraph()
                    para.style = "List Number"
                    addInlineFormattedRuns(para, text)
                }

                line.startsWith("> ") -> {
                    val para = doc.createParagraph()
                    para.indentationLeft = 720 // 0.5 inch in twips
                    val run = para.createRun()
                    run.setText(line.substring(2))
                    run.setItalic(true)
                    run.fontFamily = "Microsoft YaHei"
                    run.color = QUOTE_HEX
                }

                line.startsWith("---") -> {
                    // 分隔线 - 添加一个空行
                    doc.createParagraph()
                }

                else -> {
                    val para = doc.createParagraph()
                    addInlineFormattedRuns(para, line)
                }
            }
            i++
        }

        FileOutputStream(outputFile).use { doc.write(it) }
        return outputFile
    }

    /**
     * 生成 PPT 演示文稿 (.pptx)
     */
    fun generatePptx(title: String, markdown: String, outputDir: File): File {
        outputDir.mkdirs()
        val outputFile = File(outputDir, "${sanitizeFileName(title)}.pptx")

        val pptx = XMLSlideShow()
        val slideMaster = pptx.slideMasters[0]
        val slideLayouts = slideMaster.slideLayouts

        // 封面页
        val titleSlide = pptx.createSlide(slideLayouts[0])
        val titleShape = titleSlide.placeholders[0]
        titleShape.clearText()
        val titlePara = titleShape.addNewTextParagraph()
        val titleRun = titlePara.addNewTextRun()
        titleRun.setText(title)
        titleRun.fontFamily = "Microsoft YaHei"
        titleRun.setFontSize(36.0)
        titleRun.setBold(true)
        titleRun.setFontColor(TEXT_AWT)

        val subtitleShape = titleSlide.placeholders[1]
        subtitleShape.clearText()
        val subtitlePara = subtitleShape.addNewTextParagraph()
        val subtitleRun = subtitlePara.addNewTextRun()
        subtitleRun.setText("由 南工破晓 全域伴读智能体 自动生成")
        subtitleRun.fontFamily = "Microsoft YaHei"
        subtitleRun.setFontSize(18.0)
        subtitleRun.setFontColor(SUBTITLE_AWT)

        // 解析 Markdown 内容
        val lines = markdown.split('\n')
        var currentSlide: XSLFSlide? = null
        var currentShape: XSLFTextShape? = null

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            when {
                trimmed.startsWith("# ") || trimmed.startsWith("## ") -> {
                    // 新幻灯片
                    val slideTitle = trimmed.replace(Regex("^#+\\s"), "").replace("**", "")
                    currentSlide = pptx.createSlide(slideLayouts[1])

                    // 设置标题
                    val slideTitleShape = currentSlide.placeholders[0]
                    slideTitleShape.clearText()
                    val slideTitlePara = slideTitleShape.addNewTextParagraph()
                    val slideTitleRun = slideTitlePara.addNewTextRun()
                    slideTitleRun.setText(slideTitle)
                    slideTitleRun.fontFamily = "Microsoft YaHei"
                    slideTitleRun.setFontSize(28.0)
                    slideTitleRun.setBold(true)
                    slideTitleRun.setFontColor(PRIMARY_AWT)

                    // 获取内容区域
                    currentShape = currentSlide.placeholders[1]
                    currentShape.clearText()
                }

                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    if (currentShape == null) continue
                    val text = trimmed.substring(2).replace("**", "")
                    val para = currentShape.addNewTextParagraph()
                    para.setIndentLevel(0)
                    val run = para.addNewTextRun()
                    run.setText(text)
                    run.fontFamily = "Microsoft YaHei"
                    run.setFontSize(22.0)
                    run.setFontColor(TEXT_AWT)
                    // 添加 bullet
                    para.setBullet(true)
                }

                trimmed.startsWith("  - ") || trimmed.startsWith("  * ") -> {
                    if (currentShape == null) continue
                    val text = trimmed.trimStart().substring(2).replace("**", "")
                    val para = currentShape.addNewTextParagraph()
                    para.setIndentLevel(1)
                    val run = para.addNewTextRun()
                    run.setText(text)
                    run.fontFamily = "Microsoft YaHei"
                    run.setFontSize(18.0)
                    run.setFontColor(TEXT_AWT)
                    para.setBullet(true)
                }

                trimmed.startsWith("> ") -> {
                    if (currentShape == null) continue
                    val para = currentShape.addNewTextParagraph()
                    val run = para.addNewTextRun()
                    run.setText(trimmed.substring(2))
                    run.fontFamily = "Microsoft YaHei"
                    run.setFontSize(20.0)
                    run.setItalic(true)
                    run.setFontColor(QUOTE_AWT)
                }

                trimmed.startsWith("---") -> {
                    // skip separators
                }

                else -> {
                    if (currentShape == null) continue
                    val para = currentShape.addNewTextParagraph()
                    val cleanText = trimmed.replace("**", "")
                    val run = para.addNewTextRun()
                    run.setText(cleanText)
                    run.fontFamily = "Microsoft YaHei"
                    run.setFontSize(20.0)
                    run.setFontColor(TEXT_AWT)
                }
            }
        }

        FileOutputStream(outputFile).use { pptx.write(it) }
        return outputFile
    }

    /**
     * 解析行内格式（粗体、斜体）并添加到段落
     */
    private fun addInlineFormattedRuns(para: XWPFParagraph, text: String) {
        // 简单的 Markdown 行内格式解析
        val parts = text.split(Regex("(\\*\\*.*?\\*\\*|\\*.*?\\*)"))
        for (part in parts) {
            when {
                part.startsWith("**") && part.endsWith("**") -> {
                    val run = para.createRun()
                    run.setText(part.substring(2, part.length - 2))
                    run.setBold(true)
                    run.fontFamily = "Microsoft YaHei"
                }
                part.startsWith("*") && part.endsWith("*") && part.length > 2 -> {
                    val run = para.createRun()
                    run.setText(part.substring(1, part.length - 1))
                    run.setItalic(true)
                    run.fontFamily = "Microsoft YaHei"
                }
                part.isNotEmpty() -> {
                    val run = para.createRun()
                    run.setText(part)
                    run.fontFamily = "Microsoft YaHei"
                }
            }
        }
    }

    /**
     * 清理文件名中的非法字符
     */
    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(50)
    }
}
