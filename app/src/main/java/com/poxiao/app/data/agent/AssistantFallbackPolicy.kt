package com.poxiao.app.data.agent

import com.poxiao.app.data.AssistantProviderType

/**
 * Fallback 执行结果。
 *
 * @param result           最终执行结果
 * @param provider         最终实际执行的 provider（成功时=成功方，全失败时=最后尝试方）
 * @param occurred         是否发生了 fallback
 * @param handled          是否由 fallback 策略接管了结果（含多模态拦截等非 fallback 场景）
 * @param trace            fallback 链路摘要（如 "VOLCENGINE->DEEPSEEK->SPARK"）
 * @param reasoningContent 推理内容（仅 DeepSeek fallback 成功时有值）
 */
internal data class FallbackResult(
    val result: Result<String>,
    val provider: AssistantProviderType,
    val occurred: Boolean,
    val handled: Boolean,
    val trace: String,
    val reasoningContent: String? = null,
)

/**
 * Assistant Fallback 策略：负责 provider 失败时的降级决策。
 *
 * 设计意图：
 * - 将 MultiAgentRouter 中的 fallback 逻辑独立
 * - Volcengine -> DeepSeek -> Spark 的 fallback 顺序完全不变
 * - DeepSeek -> Spark 的 fallback 也被补齐
 * - CampusKnowledgeFallback 注入条件完全不变
 * - 后续调整 fallback 策略时，只需修改此文件
 *
 * ## 混流防护
 * 每次 fallback 尝试使用独立缓冲区，只有最终成功的 provider 内容进入返回值。
 * onChunk 回调仅用于最终成功 provider 的实时流式输出，避免失败 provider 的半截内容污染。
 *
 * ## Reasoning 隔离
 * DeepSeek fallback 路径使用独立 contentBuffer / reasoningBuffer，
 * 成功后正文走 onChunk，reasoning 走 onReasoningChunk（如有），
 * 不再把 reasoning 混入最终正文。
 */
internal object AssistantFallbackPolicy {

    /**
     * 执行 fallback 逻辑。
     *
     * 策略：
     * - 若初始为 VOLCENGINE：先火山 -> 再 DeepSeek -> 再 Spark
     * - 若初始为 DEEPSEEK：先 DeepSeek -> 再 Spark
     * - 若初始为 SPARK：仍走 Spark，不无意义升级
     *
     * @param primaryResult 主请求的结果
     * @param requestedProvider 初始路由分类目标
     * @param finalTarget 考虑多模态等因素后的实际目标
     * @param augmentedMessages 增强后的消息列表
     * @param userMessage 用户原始输入
     * @param isMultimodalRequest 是否为多模态请求（含图片）
     * @param deepSeekClient DeepSeek 客户端
     * @param sparkClient Spark 客户端
     * @param onChunk 流式文本回调（仅用于最终成功 provider 的实时输出）
     * @param onReasoningChunk reasoning 回调
     * @return FallbackResult 包含最终结果和来源信息
     */
    suspend fun execute(
        primaryResult: Result<String>,
        requestedProvider: AssistantProviderType,
        finalTarget: AssistantProviderType,
        augmentedMessages: List<Message>,
        userMessage: String,
        isMultimodalRequest: Boolean,
        deepSeekClient: AgentClient,
        sparkClient: AgentClient,
        onChunk: (String) -> Unit,
        onReasoningChunk: ((String) -> Unit)?,
    ): FallbackResult {
        // 主请求成功，直接返回
        if (primaryResult.isSuccess) {
            return FallbackResult(
                result = primaryResult,
                provider = finalTarget,
                occurred = false,
                handled = false,
                trace = "",
            )
        }

        // SPARK 不降级到其他 provider
        if (finalTarget == AssistantProviderType.SPARK) {
            return FallbackResult(
                result = primaryResult,
                provider = AssistantProviderType.SPARK,
                occurred = false,
                handled = false,
                trace = "",
            )
        }

        // 多模态请求不降级到 Spark（Spark 不支持图片语义）
        // 标记 handled = true，让上层使用此 result 而非 primaryResult
        if (isMultimodalRequest) {
            return FallbackResult(
                result = Result.failure(RuntimeException("DeepSeek 多模态请求失败，图片能力当前不可降级到其他 provider")),
                provider = AssistantProviderType.DEEPSEEK,
                occurred = false,
                handled = true,
                trace = "",
            )
        }

        // ── 构建 fallback 消息 ──
        val fallbackPrompt = if (finalTarget == AssistantProviderType.VOLCENGINE &&
            CampusKnowledgeFallback.shouldInject(userMessage)
        ) {
            CampusKnowledgeFallback.buildFullFallbackPrompt()
        } else {
            "你是「南工破晓」的校园 AI 助手，请尽力回答用户问题。"
        }
        val fallbackMessages = AssistantPromptInjector.injectSystemPrompt(augmentedMessages, fallbackPrompt)

        val traceParts = mutableListOf(finalTarget.name)

        // ── Volcengine 失败：尝试 DeepSeek ──
        if (finalTarget == AssistantProviderType.VOLCENGINE) {
            val dsResult = tryDeepSeek(deepSeekClient, fallbackMessages, onReasoningChunk)
            if (dsResult.result.isSuccess) {
                // DeepSeek 成功：输出其正文到 UI
                onChunk(dsResult.result.getOrNull().orEmpty())
                // 如上层传入了 onReasoningChunk，回放 reasoning
                if (dsResult.reasoningContent != null && onReasoningChunk != null) {
                    onReasoningChunk(dsResult.reasoningContent)
                }
                return FallbackResult(
                    result = dsResult.result,
                    provider = AssistantProviderType.DEEPSEEK,
                    occurred = true,
                    handled = true,
                    trace = (traceParts + "DEEPSEEK").joinToString("->"),
                    reasoningContent = dsResult.reasoningContent,
                )
            }
            traceParts.add("DEEPSEEK")
        }

        // ── DeepSeek 失败（或 Volcengine->DeepSeek 也失败）：尝试 Spark ──
        val sparkResult = try {
            sparkClient.chat(fallbackMessages, onChunk)
        } catch (_: Exception) {
            Result.failure(RuntimeException("Spark 请求失败"))
        }

        return if (sparkResult.isSuccess) {
            FallbackResult(
                result = sparkResult,
                provider = AssistantProviderType.SPARK,
                occurred = true,
                handled = true,
                trace = (traceParts + "SPARK").joinToString("->"),
            )
        } else {
            // 全部失败：actualProvider = 最后尝试的 provider (SPARK)
            FallbackResult(
                result = sparkResult,
                provider = AssistantProviderType.SPARK,
                occurred = true,
                handled = true,
                trace = (traceParts + "SPARK(FAILED)").joinToString("->"),
            )
        }
    }

    /**
     * 尝试 DeepSeek，使用独立缓冲区收集正文与 reasoning。
     * 返回 DeepSeekFallbackResult，正文与 reasoning 分离。
     */
    private suspend fun tryDeepSeek(
        deepSeekClient: AgentClient,
        messages: List<Message>,
        onReasoningChunk: ((String) -> Unit)?,
    ): DeepSeekFallbackResult {
        return try {
            if (deepSeekClient is DeepSeekAgentClient) {
                val contentBuffer = StringBuilder()
                val reasoningBuffer = StringBuilder()
                val result = deepSeekClient.chatWithReasoning(
                    messages,
                    { chunk -> contentBuffer.append(chunk) },
                    { reasoningChunk -> reasoningBuffer.append(reasoningChunk) },
                )
                if (result.isSuccess) {
                    DeepSeekFallbackResult(
                        result = Result.success(contentBuffer.toString()),
                        reasoningContent = reasoningBuffer.toString().takeIf { it.isNotBlank() },
                    )
                } else {
                    DeepSeekFallbackResult(result = result)
                }
            } else {
                val contentBuffer = StringBuilder()
                val result = deepSeekClient.chat(messages) { chunk -> contentBuffer.append(chunk) }
                if (result.isSuccess) {
                    DeepSeekFallbackResult(result = Result.success(contentBuffer.toString()))
                } else {
                    DeepSeekFallbackResult(result = result)
                }
            }
        } catch (_: Exception) {
            DeepSeekFallbackResult(result = Result.failure(RuntimeException("DeepSeek 请求失败")))
        }
    }
}

/**
 * DeepSeek fallback 内部结果，正文与 reasoning 分离。
 */
private data class DeepSeekFallbackResult(
    val result: Result<String>,
    val reasoningContent: String? = null,
)
