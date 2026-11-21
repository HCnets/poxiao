package com.poxiao.app.notes.challenge

import com.poxiao.app.notes.CourseNote
import com.poxiao.app.notes.CourseNoteAttachment

/**
 * v1.31.0 Forge B10: 笔记闯关成果报告组装器。
 *
 * 汇总"高级笔记 + 文件抽取 + 闯关 + 统计 + 错题"为可展示的 Markdown 学习报告。
 * 所有数据均为本地规则生成，不夸大 AI 能力。
 */
object NoteChallengeReportAssembler {

    private const val SEPARATOR = "\n\n---\n\n"

    /**
     * 组装完整笔记闯关报告。
     */
    fun assembleReport(
        note: CourseNote,
        attachmentSummaries: List<AttachmentSummary>,
        stats: List<NoteChallengeStats>,
        mistakes: List<NoteChallengeMistake>,
    ): String = buildString {
        appendLine("# 学习成果报告")
        appendLine()
        appendLine("> 本地规则生成 | 数据截止 ${java.time.LocalDate.now()}")
        appendLine()

        // 1. 学习笔记概览
        appendLine("## 1. 学习笔记概览")
        appendLine()
        appendLine("- **笔记标题**：${note.title.ifBlank { "未命名笔记" }}")
        appendLine("- **所属课程**：${note.courseName.ifBlank { "未指定" }}")
        appendLine("- **笔记字数**：${note.content.length} 字")
        appendLine("- **标签数**：${note.tags.size}")
        appendLine("- **知识点数**：${note.knowledgePoints.size}")
        val contentSummary = if (note.content.length > 100) note.content.take(100) + "…" else note.content
        if (contentSummary.isNotBlank()) {
            appendLine()
            appendLine("**内容摘要**：")
            appendLine("> $contentSummary")
        }

        append(SEPARATOR)

        // 2. 资料导入与文本抽取
        appendLine("## 2. 资料导入与文本抽取")
        appendLine()
        if (attachmentSummaries.isEmpty()) {
            appendLine("> 未导入附件资料。")
        } else {
            appendLine("- **附件总数**：${attachmentSummaries.size}")
            val parsedCount = attachmentSummaries.count { it.parseStatus == "parsed" }
            appendLine("- **已抽取文本**：$parsedCount / ${attachmentSummaries.size}")
            attachmentSummaries.forEach { s ->
                appendLine("  - ${s.displayName}：${s.parseStatusLabel}")
            }
        }

        append(SEPARATOR)

        // 3. 笔记生成题目
        appendLine("## 3. 笔记生成题目")
        appendLine()
        if (stats.isEmpty()) {
            appendLine("> 尚未生成闯关题目。完成笔记编辑后点击「生成闯关」即可由本地规则生成。")
        } else {
            appendLine("- **闯关套数**：${stats.size}")
            val totalQ = stats.sumOf { it.questionCount }
            val totalA = stats.sumOf { it.answeredCount }
            val totalC = stats.sumOf { it.correctCount }
            appendLine("- **题目总数**：$totalQ")
            appendLine("- **已答题数**：$totalA")
            appendLine("- **正确数**：$totalC")
            val accuracy = if (totalA > 0) "%.1f%%".format(totalC.toFloat() / totalA * 100) else "0%"
            appendLine("- **正确率**：$accuracy")
            appendLine()
            appendLine("> 题目由本地规则基于 knowledgePoints、Markdown 标题、任务列表、长句生成。非 AI 生成。")
        }

        append(SEPARATOR)

        // 4. 闯关完成情况
        appendLine("## 4. 闯关完成情况")
        appendLine()
        if (stats.isEmpty()) {
            appendLine("> 暂无闯关记录。")
        } else {
            stats.forEachIndexed { index, s ->
                appendLine("### 第 ${index + 1} 套：${s.title}")
                appendLine("- 题量：${s.questionCount}")
                appendLine("- 已答：${s.answeredCount}")
                appendLine("- 正确：${s.correctCount}")
                appendLine("- 正确率：${"%.1f%%".format(s.accuracy * 100)}")
                if (s.lastAnsweredAt > 0) {
                    val time = java.time.Instant.ofEpochMilli(s.lastAnsweredAt)
                        .atZone(java.time.ZoneId.systemDefault())
                        .toLocalDateTime()
                        .format(java.time.format.DateTimeFormatter.ofPattern("MM月dd日 HH:mm"))
                    appendLine("- 最近作答：$time")
                }
                appendLine()
            }
        }

        append(SEPARATOR)

        // 5. 正确率与薄弱点
        appendLine("## 5. 正确率与薄弱点")
        appendLine()
        if (stats.isEmpty()) {
            appendLine("> 完成闯关后此处自动分析。")
        } else {
            val totalA = stats.sumOf { it.answeredCount }
            val totalC = stats.sumOf { it.correctCount }
            val accuracy = if (totalA > 0) totalC.toFloat() / totalA else 0f
            val mistakeCount = totalA - totalC
            appendLine("- **综合正确率**：${"%.1f%%".format(accuracy * 100)}")
            appendLine("- **错题总数**：$mistakeCount")
            val weakReason = when {
                totalA == 0 -> "未开始闯关"
                accuracy < 0.6 -> "正确率偏低，建议重点复习错题笔记。"
                mistakeCount >= 3 -> "错题较多，建议逐个复盘。"
                else -> "掌握稳定，继续保持。"
            }
            appendLine("- **本地评估**：$weakReason")
        }

        append(SEPARATOR)

        // 6. 错题复盘
        appendLine("## 6. 错题复盘")
        appendLine()
        if (mistakes.isEmpty()) {
            appendLine("> 暂无错题记录，继续保持！")
        } else {
            mistakes.forEachIndexed { index, m ->
                appendLine("### 错题 ${index + 1}")
                appendLine("- **题干**：${m.stem}")
                appendLine("- **我的答案**：${m.userAnswer}")
                appendLine("- **参考答案**：${m.answer}")
                if (m.explanation.isNotBlank()) {
                    appendLine("- **解析**：${m.explanation}")
                }
                appendLine()
            }
        }

        append(SEPARATOR)

        // 7. 下一步学习建议
        appendLine("## 7. 下一步学习建议")
        appendLine()
        appendLine("基于本地数据统计，建议如下：")
        appendLine()
        if (mistakes.isNotEmpty()) {
            appendLine("1. 优先回顾错题对应的笔记知识点。")
        }
        val totalA = stats.sumOf { it.answeredCount }
        val totalQ = stats.sumOf { it.questionCount }
        if (totalA < totalQ) {
            appendLine("2. 完成全部闯关题目，获取完整学习反馈。")
        }
        if (note.knowledgePoints.isEmpty()) {
            appendLine("3. 在笔记中补充知识点，可生成更多有针对性的题目。")
        }
        if (note.tags.isEmpty()) {
            appendLine("4. 为笔记添加标签，便于分类检索。")
        }
        appendLine()
        appendLine("---")
        appendLine("*本报告由南工破晓 Forge 本地规则生成，数据仅供学习参考。*")
    }

    data class AttachmentSummary(
        val displayName: String,
        val parseStatus: String,
        val parseStatusLabel: String,
    )

    /** 从 CourseNoteAttachment 构建摘要 */
    fun summarizeAttachments(attachments: List<CourseNoteAttachment>): List<AttachmentSummary> {
        return attachments.map { a ->
            AttachmentSummary(
                displayName = a.displayName,
                parseStatus = a.parseStatus,
                parseStatusLabel = when (a.parseStatus) {
                    "parsed" -> "已抽取"
                    "failed" -> "抽取失败"
                    "unsupported" -> "格式已保存"
                    else -> "未解析"
                },
            )
        }
    }
}
