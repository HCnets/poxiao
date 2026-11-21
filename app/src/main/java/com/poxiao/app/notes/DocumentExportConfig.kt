package com.poxiao.app.notes

/**
 * AcademicOutput 导出配置模型——轻量配置，不做执行。
 *
 * v1.30.0 Apex AO-01：不新增第二套导出引擎，配置直接喂给既有 executeAssistantAction("generate_document") 链。
 *
 * @param title 文档标题（用作文件名 + 文档标题）
 * @param outputType 输出类型：daily / weekly / course_review / review_summary
 * @param includeNotes 是否包含课程笔记摘要
 * @param includeReview 是否包含复习进度
 * @param includeFocus 是否包含专注记录
 * @param includeStudySessions 是否包含学习会话
 */
data class DocumentExportConfig(
    val title: String,
    val outputType: String,
    val includeNotes: Boolean = true,
    val includeReview: Boolean = true,
    val includeFocus: Boolean = true,
    val includeStudySessions: Boolean = true,
) {
    companion object {
        fun dailyReport() = DocumentExportConfig(
            title = "学习日报",
            outputType = "daily",
        )
    }
}
