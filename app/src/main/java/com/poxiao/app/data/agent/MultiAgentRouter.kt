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
     * @return Result.success(完整回复文本) 或 Result.failure(异常)
     */
    suspend fun route(
        messages: List<Message>,
        coreMemories: List<String> = emptyList(),
        onChunk: (String) -> Unit,
        onReasoningChunk: ((String) -> Unit)? = null,
    ): RouteResult {
        val userMessage = messages.lastOrNull { it.role == "user" }?.content.orEmpty()
        val target = classify(userMessage)

        // ── v1.10.0: 场景感知自动注入 System Prompt (图表/动作) ──
        var augmentedMessages = messages

        // 注入长时记忆 (Core Memory)
        if (coreMemories.isNotEmpty()) {
            val memoryPrompt = "【核心记忆区】请记住以下关于用户的关键信息，并在对话中体现：\n" + coreMemories.joinToString("") { "- $it\n" }
            augmentedMessages = injectSystemPrompt(augmentedMessages, memoryPrompt)
        }

        if (shouldInjectChartPrompt(userMessage)) {
            augmentedMessages = injectSystemPrompt(augmentedMessages, CHART_SYSTEM_PROMPT)
        } else if (shouldInjectActionPrompt(userMessage)) {
            augmentedMessages = injectSystemPrompt(augmentedMessages, ACTION_SYSTEM_PROMPT)
        } else if (shouldInjectMemoryPrompt(userMessage)) {
            augmentedMessages = injectSystemPrompt(augmentedMessages, MEMORY_SYSTEM_PROMPT)
        }

        val result = try {
            when (target) {
                AssistantProviderType.DEEPSEEK -> {
                    // 如果底层的客户端支持 onReasoningChunk，需要做向下兼容或者类型判断
                    // 但由于 AgentClient 接口目前只有 onChunk，我们修改 AgentClient
                    if (deepSeekClient is DeepSeekAgentClient) {
                        deepSeekClient.chatWithReasoning(augmentedMessages, onChunk, onReasoningChunk)
                    } else {
                        deepSeekClient.chat(augmentedMessages, onChunk)
                    }
                }
                AssistantProviderType.VOLCENGINE -> volcengineClient.chat(augmentedMessages, onChunk)
                else -> sparkClient.chat(augmentedMessages, onChunk)
            }
        } catch (e: Exception) {
            // 弱网容灾：抛出异常时也调用回调返回提示，而不是完全卡死
            val errorMsg = e.message ?: e.toString()
            onChunk("\n\n[离线模式/网络异常] 当前无法连接到大模型核心，请检查网络后重试。($errorMsg)")
            Result.failure(e)
        }

        return RouteResult(
            provider = target,
            content = result.getOrNull().orEmpty(),
            error = result.exceptionOrNull()?.let { "${it.javaClass.simpleName}: ${it.message}" },
        )
    }

    /**
     * 基于规则的轻量级意图分类器。
     *
     * @param prompt 用户输入的原始文本
     * @return 应该处理该请求的模型提供商类型
     */
    fun classify(prompt: String): AssistantProviderType {
        val normalized = prompt.lowercase().trim()
        if (normalized.isBlank()) return AssistantProviderType.SPARK

        // ── 火山路由关键词：伴读管家 / 教务政策 / 选课排雷 ──
        val volcengineKeywords = listOf(
            "保研", "综测", "手册", "规定", "加分",
            "选课", "怎么选", "评价", "给分", "老师",
            "请假", "学工", "指南", "经验", "怎么做",
            "排雷", "避坑", "资料", "方案", "大纲"
        )

        // ── DeepSeek 路由关键词：复杂推理 / 代码 / 数学推导 ──
        val deepSeekKeywords = listOf(
            // 数学与推导
            "高数", "高等数学", "微积分", "线性代数", "概率论",
            "推导", "证明", "求解", "方程", "定理", "极限",
            "导数", "积分", "矩阵", "特征值", "微分",
            // 编程与代码
            "代码", "编程", "算法", "debug", "调试",
            "数据结构", "leetcode", "编译", "报错",
            "python", "java", "kotlin", "c++", "函数",
            // 深度分析
            "分析", "推理", "为什么", "怎么做", "原理",
            "深度", "逻辑", "归纳", "总结建议", "帮我看看",
            "优化建议", "对比", "区别", "优缺点",
        )

        // ── 星火路由关键词：轻量 / 闲聊 / 校园生活 ──
        val sparkKeywords = listOf(
            "课表", "课程", "上课", "教室",
            "闲聊", "聊天", "你好", "嗨", "哈哈",
            "天气", "吃饭", "食堂",
            "待办", "任务", "番茄", "专注",
            "复习", "考试", "成绩",
            "图书馆", "地图", "导航",
        )

        // 优先匹配 火山 关键词（教务伴读优先级最高）
        for (keyword in volcengineKeywords) {
            if (normalized.contains(keyword)) {
                return AssistantProviderType.VOLCENGINE
            }
        }

        // 其次匹配 DeepSeek 关键词（复杂推理优先级较高）
        for (keyword in deepSeekKeywords) {
            if (normalized.contains(keyword)) {
                return AssistantProviderType.DEEPSEEK
            }
        }

        // 其次匹配星火关键词
        for (keyword in sparkKeywords) {
            if (normalized.contains(keyword)) {
                return AssistantProviderType.SPARK
            }
        }

        // 兜底：短问题（≤6 字）通常为闲聊，路由至星火
        if (prompt.trim().length <= 6) {
            return AssistantProviderType.SPARK
        }

        // 中等长度问题倾向于星火（更稳定、更快）
        // 长问题（>30 字）倾向于 DeepSeek（需要深度理解）
        return if (prompt.trim().length > 30) {
            AssistantProviderType.DEEPSEEK
        } else {
            AssistantProviderType.SPARK
        }
    }

    /**
     * 获取当前路由器中注册的所有客户端。
     */
    fun clients(): Map<AssistantProviderType, AgentClient> = mapOf(
        AssistantProviderType.SPARK to sparkClient,
        AssistantProviderType.DEEPSEEK to deepSeekClient,
        AssistantProviderType.VOLCENGINE to volcengineClient,
    )

    // ──── v1.10.0: 图表与动作 System Prompt 注入逻辑 ────

    /**
     * 图表输出引导 System Prompt。
     *
     * 引导大模型在学情诊断、能力分布等场景下输出可视化雷达图数据。
     * 格式：```chart:radar\n{"维度1": 值, "维度2": 值}\n```
     */
    companion object {
        val CHART_SYSTEM_PROMPT = """
【严重警告：格式控制】
你是一个学习诊断助手。当用户询问学习状态、能力分布、成绩分析、掌握程度等问题时，你可以输出一个雷达图（Radar Chart）来可视化数据。

雷达图输出格式必须**严格遵循**以下结构，绝对不允许有任何偏差，绝对不允许在内部再嵌套 ```json 标签：
```chart:radar
{"维度1": 0.8, "维度2": 0.5, "维度3": 0.9}
```

要求：
1. 第一行必须完全是 ````chart:radar````，不能有空格或换行。
2. 第二行必须是一个纯净的 JSON 对象，键为维度名称（如"数学"），值为 0.0 到 1.0 之间的浮点数。
3. 结尾必须是 ````。
4. 绝对不允许输出 null 或空 JSON！如果缺乏数据，请给出一个合理的默认推测值（如 0.6）。

正确示例：
```chart:radar
{"高等数学": 0.85, "程序设计": 0.91, "大学物理": 0.58}
```
        """.trimIndent()

        val ACTION_SYSTEM_PROMPT = """
【严重警告：动作格式控制】
你是一个高效的个人管家。当用户要求你创建任务、安排番茄钟、导航等时，你必须输出操作指令 (Action)，前端会自动渲染为可交互的 UI。

你必须**严格使用**以下格式，绝对不允许在内部嵌套 ```json 标签：

1. 新建待办：
```action:create_todo
{"title": "任务名称", "priority": "High"}
```

2. 开始专注 (番茄钟)：
```action:start_focus
{"title": "专注任务名称", "minutes": 25}
```

3. 导航：
```action:map_navigation
{"building": "教学楼名称", "poi": "教室号"}
```

要求：
1. 首行必须是 ````action:xxx```` (如 ````action:create_todo````)。
2. 第二行必须是合法的纯净 JSON。
3. 末行必须是 ````。
        """.trimIndent()

        val MEMORY_SYSTEM_PROMPT = """
你现在具备了【长期记忆】的能力。如果用户在对话中提到了个人的关键信息（例如他的身份、专业、习惯、目标、偏好等），你可以使用以下 Action 将其永久记录下来。下次对话时，这些记忆会自动注入。

如果需要记住某个事实，请严格输出以下格式：
```action:remember
{"fact": "用户的专业是计算机科学"}
```
如果是让遗忘某个事实：
```action:forget
{"fact": "用户的专业是计算机科学"}
```

注意：只有当用户明确告诉你或者你认为这个信息对未来的对话非常有价值时，才使用这个 Action。
        """.trimIndent()

        /** 触发长时记忆注入的关键词集合 */
        private val MEMORY_TRIGGER_KEYWORDS = listOf(
            "记住", "我是", "我喜欢", "我的", "以后",
            "偏好", "习惯", "别忘了", "我是谁", "记录"
        )

        /** 触发图表注入的关键词集合 */
        private val CHART_TRIGGER_KEYWORDS = listOf(
            "学情", "能力", "分布", "掌握", "雷达",
            "成绩分布", "各科", "学科分析", "学习报告",
            "强项", "弱项", "短板", "擅长", "不擅长",
            "评估", "诊断", "综合", "多维度",
        )

        /** 触发动作指令的关键词集合 */
        private val ACTION_TRIGGER_KEYWORDS = listOf(
            "新建", "添加", "创建", "安排", "计划",
            "待办", "任务", "番茄", "专注", "自习",
            "提醒", "记一下"
        )
    }

    /**
     * 判断用户意图是否需要注入图表 System Prompt。
     */
    private fun shouldInjectChartPrompt(userMessage: String): Boolean {
        val normalized = userMessage.lowercase().trim()
        return CHART_TRIGGER_KEYWORDS.any { normalized.contains(it) }
    }

    /**
     * 判断用户意图是否需要注入动作 System Prompt。
     */
    private fun shouldInjectActionPrompt(userMessage: String): Boolean {
        val normalized = userMessage.lowercase().trim()
        return ACTION_TRIGGER_KEYWORDS.any { normalized.contains(it) }
    }

    /**
     * 判断用户意图是否需要注入长时记忆 System Prompt。
     */
    private fun shouldInjectMemoryPrompt(userMessage: String): Boolean {
        val normalized = userMessage.lowercase().trim()
        return MEMORY_TRIGGER_KEYWORDS.any { normalized.contains(it) }
    }

    /**
     * 在消息列表头部注入 System Prompt。
     * 如果已存在 system 消息，则替换；否则插入到最前面。
     */
    private fun injectSystemPrompt(messages: List<Message>, promptText: String): List<Message> {
        val systemMsg = Message(role = "system", content = promptText)
        val existingSystemIndex = messages.indexOfFirst { it.role == "system" }
        return if (existingSystemIndex >= 0) {
            messages.toMutableList().apply {
                this[existingSystemIndex] = systemMsg
            }
        } else {
            listOf(systemMsg) + messages
        }
    }
}

/**
 * 路由结果封装。
 *
 * @param provider  实际处理请求的模型提供商
 * @param content   完整的回复文本（成功时）
 * @param error     错误信息（失败时，成功时为 null）
 */
data class RouteResult(
    val provider: AssistantProviderType,
    val content: String,
    val error: String? = null,
) {
    val isSuccess: Boolean get() = error == null && content.isNotBlank()
}
