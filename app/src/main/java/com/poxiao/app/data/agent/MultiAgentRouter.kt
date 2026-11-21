package com.poxiao.app.data.agent

import com.poxiao.app.data.AssistantProviderType

/**
 * 多智能体路由中枢 (Multi-Agent Router)。
 *
 * 根据用户输入的语义关键词进行轻量级意图分类，
 * 将请求分发给最合适的大模型客户端处理。
 *
 * ## 路由规则
 * - **DeepSeek**：复杂推理场景（高数、推导、代码、分析、建议、为什么、怎么做 等）
 * - **星火 Spark**：轻量场景（课表、闲聊、日常、待办、番茄 等）
 * - **兜底**：默认路由至星火
 *
 * ## v1.18.3 重构
 * 职责拆分到独立 policy 类：
 * - [AssistantRoutingPolicy] provider 选择
 * - [AssistantPromptInjector] system prompt 注入
 * - [AssistantFallbackPolicy] fallback 策略
 *
 * ## 混流防护
 * 主请求使用 onChunk 直接流式输出到 UI。
 * fallback 尝试使用独立缓冲区，只有最终成功的内容进入 RouteResult。
 * 多模态请求 DeepSeek 失败时不降级到 Spark。
 *
 * @param sparkClient       星火大模型客户端
 * @param deepSeekClient    DeepSeek 大模型客户端
 * @param volcengineClient  火山大模型客户端 (主伴读管家)
 */
class MultiAgentRouter(
    private val sparkClient: AgentClient,
    private val deepSeekClient: AgentClient,
    private val volcengineClient: AgentClient,
) {
    /**
     * 根据意图路由并执行流式对话。
     *
     * 当用户意图涉及学情诊断 / 能力分布时，自动注入图表 System Prompt，
     * 引导大模型输出 ```chart:radar``` 格式的可视化数据。
     *
     * @param messages  对话消息列表
     * @param onChunk   流式文本回调
     * @return RouteResult 包含真实执行来源和 fallback 信息
     */
    suspend fun route(
        messages: List<Message>,
        coreMemories: List<String> = emptyList(),
        onChunk: (String) -> Unit,
        onReasoningChunk: ((String) -> Unit)? = null,
    ): RouteResult {
        val userMessage = messages.lastOrNull { it.role == "user" }?.content.orEmpty()
        val target = classify(userMessage)

        // ── 构建增强消息 ──
        val systemPrompts = AssistantPromptInjector.buildAugmentedSystemPrompts(userMessage, coreMemories)
        var augmentedMessages = messages
        if (systemPrompts.isNotEmpty()) {
            val combinedPrompt = systemPrompts.joinToString("\n\n")
            augmentedMessages = AssistantPromptInjector.injectSystemPrompt(augmentedMessages, combinedPrompt)
        }

        // 如果请求中包含图片，强制走 DeepSeek (多模态) 直连绕过学校网关
        val isMultimodalRequest = messages.any { it.imageUri != null || it.imageBase64 != null }
        val finalTarget = if (isMultimodalRequest) AssistantProviderType.DEEPSEEK else target

        // ── 主请求：使用 onChunk 直接流式输出 ──
        // 如果上层未传 onReasoningChunk，使用独立缓冲区收集 reasoning，避免混入正文
        val reasoningBuffer = StringBuilder()
        val effectiveOnReasoningChunk: ((String) -> Unit)? = onReasoningChunk ?: { chunk ->
            reasoningBuffer.append(chunk)
        }

        val primaryResult = try {
            when (finalTarget) {
                AssistantProviderType.DEEPSEEK -> {
                    if (deepSeekClient is DeepSeekAgentClient) {
                        deepSeekClient.chatWithReasoning(augmentedMessages, onChunk, effectiveOnReasoningChunk)
                    } else {
                        deepSeekClient.chat(augmentedMessages, onChunk)
                    }
                }
                AssistantProviderType.VOLCENGINE -> volcengineClient.chat(augmentedMessages, onChunk)
                else -> sparkClient.chat(augmentedMessages, onChunk)
            }
        } catch (e: Exception) {
            Result.failure<String>(e)
        }

        // ── Fallback：使用独立缓冲区，不直接流到 UI ──
        // 传递 effectiveOnReasoningChunk 给 fallback，确保 fallback DeepSeek 也能分离 reasoning
        val fallbackResult = try {
            AssistantFallbackPolicy.execute(
                primaryResult = primaryResult,
                requestedProvider = target,
                finalTarget = finalTarget,
                augmentedMessages = augmentedMessages,
                userMessage = userMessage,
                isMultimodalRequest = isMultimodalRequest,
                deepSeekClient = deepSeekClient,
                sparkClient = sparkClient,
                onChunk = onChunk,
                onReasoningChunk = effectiveOnReasoningChunk,
            )
        } catch (e: Exception) {
            val errorMsg = e.message ?: e.toString()
            onChunk("\n\n[离线模式/网络异常] 当前无法连接到大模型核心，请检查网络后重试。($errorMsg)")
            FallbackResult(
                result = Result.failure(e),
                provider = finalTarget,
                occurred = false,
                handled = true,
                trace = "",
            )
        }

        // ── 构建最终内容 ──
        // 当 fallback 策略接管了结果（handled=true），无论 occurred 如何，都使用 fallbackResult
        // 这覆盖：多模态拦截、正常 fallback 成功、全部 fallback 失败
        val finalContent = if (fallbackResult.handled) {
            fallbackResult.result.getOrNull().orEmpty()
        } else {
            primaryResult.getOrNull().orEmpty()
        }

        val finalError = if (fallbackResult.handled) {
            fallbackResult.result.exceptionOrNull()?.let { "${it.javaClass.simpleName}: ${it.message}" }
        } else {
            primaryResult.exceptionOrNull()?.let { "${it.javaClass.simpleName}: ${it.message}" }
        }

        return RouteResult(
            requestedProvider = target,
            actualProvider = fallbackResult.provider,
            content = finalContent,
            error = finalError,
            fallbackOccurred = fallbackResult.occurred,
            fallbackTrace = fallbackResult.trace,
            reasoningContent = if (fallbackResult.handled) {
                fallbackResult.reasoningContent
            } else {
                reasoningBuffer.toString().takeIf { it.isNotBlank() }
            },
        )
    }

    /**
     * 获取当前路由器中注册的所有客户端。
     */
    fun clients(): Map<AssistantProviderType, AgentClient> = mapOf(
        AssistantProviderType.SPARK to sparkClient,
        AssistantProviderType.DEEPSEEK to deepSeekClient,
        AssistantProviderType.VOLCENGINE to volcengineClient,
    )

    companion object {
        /**
         * 基于规则与正则模糊匹配的意图分类器。
         * 委托给 [AssistantRoutingPolicy.classify]。
         */
        fun classify(prompt: String): AssistantProviderType {
            return AssistantRoutingPolicy.classify(prompt)
        }

        /**
         * 剥离强制路由前缀，防止大模型产生幻觉。
         * 委托给 [AssistantRoutingPolicy.stripRoutingPrefix]。
         */
        fun stripRoutingPrefix(prompt: String): String {
            return AssistantRoutingPolicy.stripRoutingPrefix(prompt)
        }

        // ── 保留原有公开常量以保持向后兼容 ──
        val CHART_SYSTEM_PROMPT get() = AssistantPromptInjector.CHART_SYSTEM_PROMPT
        val ACTION_SYSTEM_PROMPT get() = AssistantPromptInjector.ACTION_SYSTEM_PROMPT
        val JARGON_DEOBFUSCATOR_SYSTEM_PROMPT get() = AssistantPromptInjector.JARGON_DEOBFUSCATOR_SYSTEM_PROMPT
        val RESCUE_GUIDE_SYSTEM_PROMPT get() = AssistantPromptInjector.RESCUE_GUIDE_SYSTEM_PROMPT
        val RESEARCH_ASSISTANT_SYSTEM_PROMPT get() = AssistantPromptInjector.RESEARCH_ASSISTANT_SYSTEM_PROMPT
        val CHART_TRIGGER_KEYWORDS get() = AssistantPromptInjector.CHART_TRIGGER_KEYWORDS
        val ACTION_TRIGGER_KEYWORDS get() = AssistantPromptInjector.ACTION_TRIGGER_KEYWORDS
    }
}

/**
 * 路由结果封装。
 *
 * @param requestedProvider  初始路由分类目标
 * @param actualProvider     最终实际执行成功或最终失败落点的 provider
 * @param content            完整的回复文本（成功时）
 * @param error              错误信息（失败时，成功时为 null）
 * @param fallbackOccurred   是否发生了 fallback
 * @param fallbackTrace      fallback 链路摘要（如 "VOLCENGINE->DEEPSEEK"）
 * @param reasoningContent   推理内容（DeepSeek 主链或 fallback 成功时有值）
 */
data class RouteResult(
    val requestedProvider: AssistantProviderType,
    val actualProvider: AssistantProviderType,
    val content: String,
    val error: String? = null,
    val fallbackOccurred: Boolean = false,
    val fallbackTrace: String = "",
    val reasoningContent: String? = null,
) {
    /** 向后兼容：provider 指向 actualProvider */
    val provider: AssistantProviderType get() = actualProvider
    val isSuccess: Boolean get() = error == null && content.isNotBlank()
}
