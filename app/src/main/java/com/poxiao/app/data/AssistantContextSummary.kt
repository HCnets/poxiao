package com.poxiao.app.data

/**
 * 助手上下文摘要：用于向 AI 助手注入本地状态信息。
 *
 * 由 UnifiedSummaryEngine 生成，不再由 AppSummaryProvider 生成。
 */
data class AssistantContextSummary(
    val id: String,
    val title: String,
    val body: String,
    val source: String,
    val priority: Int,
)
