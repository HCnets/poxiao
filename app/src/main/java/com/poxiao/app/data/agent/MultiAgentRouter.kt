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

        val systemPrompts = mutableListOf<String>()

        // 注入长时记忆 (Core Memory)
        if (coreMemories.isNotEmpty()) {
            val memoryPrompt = "【核心记忆区】请记住以下关于用户的关键信息，并在对话中体现：\n" + coreMemories.joinToString("") { "- $it\n" }
            systemPrompts.add(memoryPrompt)
        }

        if (shouldInjectChartPrompt(userMessage)) {
            systemPrompts.add(CHART_SYSTEM_PROMPT)
        }
        if (shouldInjectActionPrompt(userMessage)) {
            systemPrompts.add(ACTION_SYSTEM_PROMPT)
        }
        if (shouldInjectJargonPrompt(userMessage)) {
            systemPrompts.add(JARGON_DEOBFUSCATOR_SYSTEM_PROMPT)
        }
        if (shouldInjectRescuePrompt(userMessage)) {
            systemPrompts.add(RESCUE_GUIDE_SYSTEM_PROMPT)
        }
        if (shouldInjectResearchPrompt(userMessage)) {
            systemPrompts.add(RESEARCH_ASSISTANT_SYSTEM_PROMPT)
        }

        if (systemPrompts.isNotEmpty()) {
            val combinedPrompt = systemPrompts.joinToString("\n\n")
            augmentedMessages = injectSystemPrompt(augmentedMessages, combinedPrompt)
        }

        val result = try {
            // 如果请求中包含图片，强制走 DeepSeek (多模态) 直连绕过学校网关
            val isMultimodalRequest = messages.any { it.imageUri != null || it.imageBase64 != null }
            val finalTarget = if (isMultimodalRequest) AssistantProviderType.DEEPSEEK else target
            
            val primaryResult = when (finalTarget) {
                AssistantProviderType.DEEPSEEK -> {
                    if (deepSeekClient is DeepSeekAgentClient) {
                        deepSeekClient.chatWithReasoning(augmentedMessages, onChunk, onReasoningChunk)
                    } else {
                        deepSeekClient.chat(augmentedMessages, onChunk)
                    }
                }
                AssistantProviderType.VOLCENGINE -> volcengineClient.chat(augmentedMessages, onChunk)
                else -> sparkClient.chat(augmentedMessages, onChunk)
            }

            // v1.18.2: 火山 Agent 失败时自动降级到 DeepSeek / Spark，并注入校园知识兜底。
            if (primaryResult.isFailure && finalTarget == AssistantProviderType.VOLCENGINE) {
                val fallbackPrompt = if (CampusKnowledgeFallback.shouldInject(userMessage)) {
                    CampusKnowledgeFallback.buildFullFallbackPrompt()
                } else {
                    "你是「南工破晓」的校园 AI 助手，请尽力回答用户问题。"
                }
                val fallbackMessages = injectSystemPrompt(augmentedMessages, fallbackPrompt)
                try {
                    if (deepSeekClient is DeepSeekAgentClient) {
                        deepSeekClient.chatWithReasoning(fallbackMessages, onChunk, onReasoningChunk)
                    } else {
                        deepSeekClient.chat(fallbackMessages, onChunk)
                    }
                } catch (_: Exception) {
                    sparkClient.chat(fallbackMessages, onChunk)
                }
            } else {
                primaryResult
            }
        } catch (e: Exception) {
            // 弱网容灾：抛出异常时也调用回调返回提示，而不是完全卡死
            val errorMsg = e.message ?: e.toString()
            onChunk("\n\n[离线模式/网络异常] 当前无法连接到大模型核心，请检查网络后重试。($errorMsg)")
            Result.failure(e)
        }

        return RouteResult(
            provider = if (messages.any { it.imageBase64 != null }) AssistantProviderType.DEEPSEEK else target,
            content = result.getOrNull().orEmpty(),
            error = result.exceptionOrNull()?.let { "${it.javaClass.simpleName}: ${it.message}" },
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

    // ──── v1.10.0: 图表与动作 System Prompt 注入逻辑 ────

    // 在类外部或伴生对象内统一定义 System Prompts，确保所有模型（包括星火、DeepSeek）
    // 在路由时都能被正确注入相同的 Action 和 Chart 规约，解决端侧渲染失效的问题。
    companion object {
        private val VOLCENGINE_REGEX = Regex("保研|报验|保延|包严|综测|总测|综合测评|加分|加芬|选课|选客|排雷|避坑|大纲|学分|政策|手册|教务|怎么选|给分|老师评价|请假|学工|指南|经验")
        private val DEEPSEEK_REGEX = Regex("高数|高等数学|微积分|线代|代数|概率论|推导|证明|求解|方程|定理|极限|导数|积分|矩阵|特征值|微分|代码|编程|算法|debug|调试|数据结构|leetcode|编译|报错|python|java|kotlin|c\\+\\+|函数|分析|推理|原理|深度|逻辑|归纳")
        private val SPARK_REGEX = Regex("课表|课程|上课|教室|闲聊|聊天|你好|天气|吃饭|食堂|待办|任务|番茄|专注|复习|考试|成绩|图书馆|地图|导航")


        val CHART_SYSTEM_PROMPT = """
            【极客实验室：图表渲染指令】
            当用户要求你分析成绩、或者学情能力分布时，
            你除了正常文字分析外，必须在回复最末尾输出以下雷达图 JSON 指令：
            ```chart:radar
            {"代码能力": 0.8, "数学": 0.5, "活跃度": 0.9}
            ```
            (数值必须在 0.0 到 1.0 之间)
        """.trimIndent()

        val ACTION_SYSTEM_PROMPT = """
            【极客实验室：端侧动作触发指令】
            为了与手机端原生 UI 产生联动，你在特定情境下必须在回答的最末尾输出特定的动作指令。
            【极其重要的格式警告】：所有的 action 代码块必须以 ````action:动作名` 开头，以 ````` 结尾。内部必须是合法的 JSON。绝对不允许在 action 外面再嵌套一层 ```json 标签！

            1. 时空记忆沙盒 (Long-term Memory)
            触发条件：当用户提到需要长期记住的重要事实。
            ```action:remember
            {"fact": "提取的重要记忆内容"}
            ```

            2. 动态日程与番茄钟干预
            触发条件：当用户决定去复习，或者需要专注时。
            ```action:create_todo
            {"title": "你要创建的任务名", "priority": "High"}
            ```
            或
            ```action:start_focus
            {"duration": 25, "task": "专注任务名"}
            ```

            3. 一键生成生产力交付
            触发条件：用户没时间，要求写报告/PPT。你必须在 content 字段中提供完整的 Markdown 格式文档正文。
            ```action:generate_document
            {"title": "文档标题", "type": "Word/PPT", "content": "完整的 Markdown 格式文档正文，包含标题、列表、正文等"}
            ```
            注意：content 必须是完整的 Markdown 文本，不要省略。用 # 表示标题，- 表示列表，**粗体** 表示强调。
        """.trimIndent()

        val JARGON_DEOBFUSCATOR_SYSTEM_PROMPT = """
            【极客实验室：学术反黑话 · 废话剥离机】
            用户粘贴了一段官方通知/文件/公告。你的任务是把它翻译成"人话"——简洁、直接、可执行的白话文。

            翻译规则：
            1. 删除所有套话、空话、形容词堆砌（如"赋能"、"抓手"、"对齐颗粒度"、"协同联动"、"闭环"）
            2. 提取核心信息：时间、地点、人物、做什么、后果/奖励
            3. 用口语化的短句重新组织，像一个靠谱的同校学长在微信群里转达
            4. 如果有具体行动项（交材料、扫码、报名），用【待办】标记
            5. 如果有截止时间，用⏰标记
            6. 如果涉及素拓分/学分/绩点等利益，用⭐标记

            输出格式：
            🗣️ 人话版：
            （翻译后的内容）

            📋 关键行动：
            - 【待办】xxx ⏰ 截止时间
            - ⭐ 涉及 xxx 分
        """.trimIndent()

        val RESCUE_GUIDE_SYSTEM_PROMPT = """
            【极客实验室：挂科急救 · 48 小时极限生存指南】
            用户正在面临挂科危机，需要一份精确到小时的极限复习计划。

            你的任务：
            1. 根据用户提供的课程名，生成一份 48 小时极限复习计划
            2. 按照"高频考点优先"原则排列，摒弃官方教材的长篇大论
            3. 每个时间段标注：时间段 + 复习内容 + 预期用时
            4. 在计划末尾，输出一个番茄钟专注建议，格式如下：
            ```action:start_focus
            {"duration": 25, "task": "复习 [课程名] [具体章节]"}
            ```

            输出格式：
            🚨 [课程名] 48 小时极限复习计划

            📅 第一天（Day 1）
            ⏰ 08:00-10:00 | [核心考点 1] | 重点刷题
            ⏰ 10:15-12:00 | [核心考点 2] | 概念速记
            ...

            📅 第二天（Day 2）
            ⏰ 08:00-10:00 | [考点回顾] | 错题重做
            ...

            💡 急救锦囊：
            - [最重要的 3 个应试技巧]

            知识库 D 联动：如果用户提供的课程有历年真题数据，请在计划中穿插真题练习时间。
        """.trimIndent()

        val RESEARCH_ASSISTANT_SYSTEM_PROMPT = """
            【极客实验室：学术文献翻译摘要 · 研究助手】
            用户粘贴了一段英文学术论文的摘要、标题或内容。你的任务是提供一份结构化的中文文献分析报告。

            分析规则：
            1. 将英文内容翻译为准确、学术化的中文
            2. 提取并标注以下关键信息：
               - 🎯 研究目的：这篇论文要解决什么问题？
               - 🔬 方法论：用了什么方法/技术/数据？
               - 💡 关键发现：最重要的结论是什么？
               - ⚠️ 研究局限性：作者承认了哪些不足？
               - 🔗 课程关联：这与哪些大学课程相关？（如高数、数据结构、机器学习等）
            3. 如果用户提供了论文链接或 arXiv ID，提醒用户可以通过学校图书馆数据库获取全文
            4. 如果内容过长，提取核心 3-5 个要点即可

            输出格式：
            📄 论文摘要分析

            🎯 研究目的：
            （翻译 + 解读）

            🔬 方法论：
            （翻译 + 解读）

            💡 关键发现：
            - 发现 1
            - 发现 2

            ⚠️ 局限性：
            - 局限 1

            🔗 课程关联：
            - 与 [课程名] 相关，涉及 [知识点]
        """.trimIndent()

        private fun shouldInjectChartPrompt(input: String): Boolean {
            return listOf("成绩", "雷达图", "分析", "能力", "水平").any { input.contains(it) }
        }

        private fun shouldInjectActionPrompt(input: String): Boolean {
            return listOf("任务", "待办", "番茄", "专注", "复习", "ppt", "报告", "写", "安排").any { input.contains(it) }
        }

        private fun shouldInjectMemoryPrompt(input: String): Boolean {
            return listOf("记住", "偏好", "讨厌", "喜欢", "习惯").any { input.contains(it) }
        }

        private fun shouldInjectJargonPrompt(input: String): Boolean {
            if (input.length < 50) return false
            return listOf("翻译", "人话", "反黑话", "废话", "看不懂", "什么意思", "帮我看", "解读", "通知", "公告", "文件说").any { input.contains(it) }
        }

        private fun shouldInjectRescuePrompt(input: String): Boolean {
            return listOf("挂科", "急救", "复习计划", "速成", "极限复习", "48 小时", "救命", "考前", "突击").any { input.contains(it) }
        }

        private fun shouldInjectResearchPrompt(input: String): Boolean {
            return listOf("论文", "文献", "paper", "abstract", "摘要", "research", "研究", "journal", "conference", "arXiv", "arxiv", "SCI", "EI").any { input.contains(it, ignoreCase = true) }
        }
        /**
         * 剥离强制路由前缀，防止大模型产生“我是火山”、“给我找火山的书”的幻觉
         */
        fun stripRoutingPrefix(prompt: String): String {
            val normalized = prompt.trim()
            val lower = normalized.lowercase()
            
            // 匹配已知的所有前缀，找到最长匹配的一个并剔除
            val prefixes = listOf(
                "/v", "@火山", "@教务",
                "/d", "@ds", "@深度",
                "/s", "@星火", "@闲聊"
            )
            
            for (prefix in prefixes) {
                if (lower.startsWith(prefix)) {
                    // 剔除前缀，并去除紧跟的空格
                    return normalized.substring(prefix.length).trimStart()
                }
            }
            
            return normalized
        }

        /**
         * 基于规则与正则模糊匹配的意图分类器。
         *
         * @param prompt 用户输入的原始文本
         * @return 应该处理该请求的模型提供商类型
         */
        fun classify(prompt: String): AssistantProviderType {
            val normalized = prompt.lowercase().trim()
            if (normalized.isBlank()) return AssistantProviderType.SPARK

            // ── 1. 显式指令强路由 (Explicit Override) ──
            // 允许用户通过特殊前缀直接强制唤起指定的智能体
            if (normalized.startsWith("/v") || normalized.startsWith("@火山") || normalized.startsWith("@教务")) {
                return AssistantProviderType.VOLCENGINE
            }
            if (normalized.startsWith("/d") || normalized.startsWith("@ds") || normalized.startsWith("@深度")) {
                return AssistantProviderType.DEEPSEEK
            }
            if (normalized.startsWith("/s") || normalized.startsWith("@星火") || normalized.startsWith("@闲聊")) {
                return AssistantProviderType.SPARK
            }

            // ── 2. 模糊正则匹配 (Fuzzy Regex Matching) ──
            // 包含常见的错别字、同音词以及核心语义簇，解决模糊输入无法匹配的问题

            // 优先匹配 火山 关键词（教务伴读优先级最高）
            if (VOLCENGINE_REGEX.containsMatchIn(normalized)) {
                return AssistantProviderType.VOLCENGINE
            }

            // 其次匹配 DeepSeek 关键词（复杂推理优先级较高）
            if (DEEPSEEK_REGEX.containsMatchIn(normalized)) {
                return AssistantProviderType.DEEPSEEK
            }

            // 其次匹配星火关键词
            if (SPARK_REGEX.containsMatchIn(normalized)) {
                return AssistantProviderType.SPARK
            }

            // ── 3. 兜底策略 ──
            // 短问题（≤6 字）通常为闲聊，路由至星火
            if (normalized.length <= 6) {
                return AssistantProviderType.SPARK
            }

            // 长问题（>30 字）倾向于 DeepSeek（需要深度理解）
            return if (normalized.length > 30) {
                AssistantProviderType.DEEPSEEK
            } else {
                AssistantProviderType.SPARK
            }
        }


        /** 触发图表注入的关键词集合 */
        val CHART_TRIGGER_KEYWORDS = listOf(
            "学情", "能力", "分布", "掌握", "雷达",
            "成绩分布", "各科", "学科分析", "学习报告",
            "强项", "弱项", "短板", "擅长", "不擅长",
            "评估", "诊断", "综合", "多维度",
        )

        /** 触发动作指令的关键词集合 */
        val ACTION_TRIGGER_KEYWORDS = listOf(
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
     * 在消息列表头部注入 System Prompt。
     * 如果已存在 system 消息，则在原内容后追加；否则插入到最前面。
     */
    private fun injectSystemPrompt(messages: List<Message>, promptText: String): List<Message> {
        val existingSystemIndex = messages.indexOfFirst { it.role == "system" }
        return if (existingSystemIndex >= 0) {
            messages.toMutableList().apply {
                val existing = this[existingSystemIndex]
                this[existingSystemIndex] = Message(
                    role = "system",
                    content = existing.content + "\n\n" + promptText,
                )
            }
        } else {
            listOf(Message(role = "system", content = promptText)) + messages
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
