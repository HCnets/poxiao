package com.poxiao.app.data.agent

import com.poxiao.app.data.AssistantProviderType

/**
 * Assistant Fallback 策略：负责 Volcengine 失败时的降级决策。
 *
 * 设计意图：
 * - 将 MultiAgentRouter 中的 fallback 逻辑独立
 * - Volcengine -> DeepSeek -> Spark 的 fallback 顺序完全不变
 * - CampusKnowledgeFallback 注入条件完全不变
 * - 后续调整 fallback 策略时，只需修改此文件
 */
internal object AssistantFallbackPolicy {

    /**
     * 执行 Volcengine 失败后的 fallback 逻辑。
     *
     * @param primaryResult 主请求的结果
     * @param target 原始目标 provider
     * @param augmentedMessages 增强后的消息列表
     * @param userMessage 用户原始输入
     * @param deepSeekClient DeepSeek 客户端
     * @param sparkClient Spark 客户端
     * @param onChunk 流式文本回调
     * @param onReasoningChunk reasoning 回调
     * @return 最终结果
     */
    suspend fun executeFallbackIfNeeded(
        primaryResult: Result<String>,
        target: AssistantProviderType,
        finalTarget: AssistantProviderType,
        augmentedMessages: List<Message>,
        userMessage: String,
        deepSeekClient: AgentClient,
        sparkClient: AgentClient,
        onChunk: (String) -> Unit,
        onReasoningChunk: ((String) -> Unit)?,
    ): Result<String> {
        if (primaryResult.isSuccess || finalTarget != AssistantProviderType.VOLCENGINE) {
            return primaryResult
        }

        val fallbackPrompt = if (CampusKnowledgeFallback.shouldInject(userMessage)) {
            CampusKnowledgeFallback.buildFullFallbackPrompt()
        } else {
            "你是「南工破晓」的校园 AI 助手，请尽力回答用户问题。"
        }
        val fallbackMessages = AssistantPromptInjector.injectSystemPrompt(augmentedMessages, fallbackPrompt)

        return try {
            if (deepSeekClient is DeepSeekAgentClient) {
                deepSeekClient.chatWithReasoning(fallbackMessages, onChunk, onReasoningChunk)
            } else {
                deepSeekClient.chat(fallbackMessages, onChunk)
            }
        } catch (_: Exception) {
            sparkClient.chat(fallbackMessages, onChunk)
        }
    }
}
