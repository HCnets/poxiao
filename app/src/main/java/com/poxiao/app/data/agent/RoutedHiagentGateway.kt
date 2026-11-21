package com.poxiao.app.data.agent

import com.poxiao.app.data.AssistantCapability
import com.poxiao.app.data.AssistantProviderType
import com.poxiao.app.data.ChatMessage
import com.poxiao.app.data.HiagentGateway
import java.util.UUID

/**
 * 多智能体路由网关 —— 桥接 [HiagentGateway] 旧接口与 [MultiAgentRouter] 新架构。
 *
 * 该类实现了原有的 [HiagentGateway] 接口，内部通过 [MultiAgentRouter]
 * 进行意图分类与分发，使得现有 UI 层无需任何改动即可享受多模型路由能力。
 *
 * ## 流式支持
 * 通过 [onChunk] 回调实现逐字流式输出，外部可通过构造函数注入
 * 自定义流式处理逻辑（如更新 UI 状态）。
 *
 * ## 混流防护
 * 最终消息内容使用 RouteResult.content（来自最终成功 provider），
 * 而非累积所有 provider 的 chunk。避免失败 provider 的半截内容污染。
 *
 * @param router       多智能体路由器
 * @param onStreamChunk 流式分片回调（可选），用于 UI 实时逐字渲染
 */
class RoutedHiagentGateway(
    private val router: MultiAgentRouter,
    private val onStreamChunk: ((String) -> Unit)? = null,
) : HiagentGateway {

    override suspend fun sendText(
        message: String,
        history: List<ChatMessage>,
        imageUri: String?,
        imageBase64: String?,
    ): ChatMessage {
        val now = System.currentTimeMillis()
        val trimmed = message.trim()

        if (trimmed.isBlank() && imageUri == null) {
            return ChatMessage(
                id = "assistant-empty-$now",
                role = "assistant",
                content = "请输入你想咨询的问题或上传图片。",
                timestamp = now,
            )
        }

        // 转换 ChatMessage -> Message
        val messages = history.map {
            Message(role = it.role, content = it.content, imageUri = it.imageUri, imageBase64 = it.imageBase64)
        } + Message(role = "user", content = trimmed, imageUri = imageUri, imageBase64 = imageBase64)

        // 通过路由器分发
        // onChunk 用于主请求的实时流式输出
        // fallback 内部使用独立缓冲区，不直接流到 UI
        val routeResult = router.route(
            messages = messages,
            coreMemories = emptyList(),
            onChunk = { chunk ->
                onStreamChunk?.invoke(chunk)
            }
        )

        return if (routeResult.isSuccess) {
            // 使用 RouteResult.content（来自最终成功 provider），而非累积所有 chunk
            val finalContent = buildFinalContent(routeResult.content, routeResult)
            ChatMessage(
                id = "assistant-${UUID.randomUUID()}",
                role = "assistant",
                content = finalContent.ifBlank {
                    "智能体没有返回有效内容，请稍后再试。"
                },
                reasoningContent = routeResult.reasoningContent,
                timestamp = System.currentTimeMillis(),
                actualProvider = routeResult.actualProvider,
            )
        } else {
            ChatMessage(
                id = "assistant-error-$now",
                role = "assistant",
                content = buildErrorText(routeResult),
                timestamp = System.currentTimeMillis(),
                actualProvider = routeResult.actualProvider,
            )
        }
    }

    override suspend fun sendVoice(audioUri: String): ChatMessage {
        return ChatMessage(
            id = "assistant-voice-${System.currentTimeMillis()}",
            role = "assistant",
            content = "当前接入的是多智能体路由中枢，语音入口暂未启用。",
            timestamp = System.currentTimeMillis(),
        )
    }

    override suspend fun sendImage(imageUri: String, prompt: String): ChatMessage {
        return ChatMessage(
            id = "assistant-image-${System.currentTimeMillis()}",
            role = "assistant",
            content = "当前接入的是多智能体路由中枢，图像入口暂未启用。",
            timestamp = System.currentTimeMillis(),
        )
    }

    override fun capability(): AssistantCapability {
        return AssistantCapability(
            voiceEnabled = false,
            textEnabled = true,
            imageEnabled = false,
        )
    }

    override fun providerType(): AssistantProviderType {
        // 路由模式下返回 PREVIEW 表示多模型混合
        return AssistantProviderType.PREVIEW
    }

    // ──── 辅助方法 ────

    /**
     * 构建最终内容：如有 fallback，在正文前加轻量前缀。
     * 前缀必须真实反映实际执行来源，不能伪装。
     */
    private fun buildFinalContent(content: String, result: RouteResult): String {
        if (!result.fallbackOccurred || result.fallbackTrace.isBlank()) {
            return content
        }

        val prefix = buildFallbackPrefix(result)
        return if (prefix.isNotBlank()) {
            "【$prefix】\n$content"
        } else {
            content
        }
    }

    /**
     * 根据 fallback trace 构建真实的降级前缀。
     */
    private fun buildFallbackPrefix(result: RouteResult): String {
        val trace = result.fallbackTrace
        return when {
            trace.startsWith("VOLCENGINE->DEEPSEEK") && result.actualProvider == AssistantProviderType.DEEPSEEK ->
                "伴读管家暂不可用，已切换到 DeepSeek"
            trace.startsWith("VOLCENGINE->DEEPSEEK->SPARK") && result.actualProvider == AssistantProviderType.SPARK ->
                "伴读管家和 DeepSeek 暂不可用，已降级到星火"
            trace.startsWith("VOLCENGINE") && trace.contains("SPARK") && result.actualProvider == AssistantProviderType.SPARK ->
                "伴读管家暂不可用，已降级到星火"
            trace.startsWith("DEEPSEEK") && result.actualProvider == AssistantProviderType.SPARK ->
                "DeepSeek 暂不可用，已降级到星火"
            else -> ""
        }
    }

    /**
     * 构建错误提示，使用最终失败 provider 而非初始 provider。
     */
    private fun buildErrorText(result: RouteResult): String {
        val providerName = when (result.actualProvider) {
            AssistantProviderType.DEEPSEEK -> "DeepSeek"
            AssistantProviderType.SPARK -> "星火助手"
            AssistantProviderType.VOLCENGINE -> "伴读管家"
            else -> "智能体"
        }
        val detail = sanitizeErrorDetail(result.error)
        val traceInfo = if (result.fallbackTrace.isNotBlank()) " (链路: ${result.fallbackTrace})" else ""
        val downgradeSummary = buildFailureSummary(result)
        return if (detail.isBlank()) {
            (downgradeSummary ?: "$providerName 暂时不可用，请稍后再试。") + traceInfo
        } else {
            val headline = downgradeSummary ?: "$providerName 暂时不可用"
            "$headline，原因：$detail$traceInfo\n\n(内部错误码: ${result.actualProvider})"
        }
    }

    private fun sanitizeErrorDetail(raw: String?): String {
        return raw.orEmpty()
            .trim()
            .removePrefix("RuntimeException: ")
            .removePrefix("IllegalStateException: ")
    }

    private fun buildFailureSummary(result: RouteResult): String? {
        val trace = result.fallbackTrace
        return when {
            result.actualProvider == AssistantProviderType.SPARK &&
                trace.startsWith("VOLCENGINE->DEEPSEEK->SPARK") ->
                "伴读管家与 DeepSeek 暂不可用，已尝试降级到星火，但星火也不可用"
            result.actualProvider == AssistantProviderType.SPARK &&
                trace.startsWith("DEEPSEEK->SPARK") ->
                "DeepSeek 暂不可用，已尝试降级到星火，但星火也不可用"
            result.actualProvider == AssistantProviderType.SPARK &&
                trace.startsWith("VOLCENGINE") && trace.contains("SPARK") ->
                "伴读管家暂不可用，已尝试降级到星火，但星火也不可用"
            else -> null
        }
    }
}
