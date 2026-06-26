package com.poxiao.app.data.agent

/**
 * Assistant Prompt 注入器：负责 system prompt 的条件判断与注入。
 *
 * 设计意图：
 * - 将 MultiAgentRouter 中的 prompt 注入逻辑独立
 * - 每个 shouldInject*() 的触发条件完全不变
 * - injectSystemPrompt() 的追加语义完全不变
 * - 所有 system prompt 文案内容完全不变
 */
internal object AssistantPromptInjector {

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

    /**
     * 判断用户意图是否需要注入图表 System Prompt。
     */
    fun shouldInjectChartPrompt(userMessage: String): Boolean {
        val normalized = userMessage.lowercase().trim()
        return CHART_TRIGGER_KEYWORDS.any { normalized.contains(it) }
    }

    /**
     * 判断用户意图是否需要注入动作 System Prompt。
     */
    fun shouldInjectActionPrompt(userMessage: String): Boolean {
        val normalized = userMessage.lowercase().trim()
        return ACTION_TRIGGER_KEYWORDS.any { normalized.contains(it) }
    }

    /**
     * 判断用户意图是否需要注入学术黑话翻译 Prompt。
     */
    fun shouldInjectJargonPrompt(userMessage: String): Boolean {
        if (userMessage.length < 50) return false
        return listOf("翻译", "人话", "反黑话", "废话", "看不懂", "什么意思", "帮我看", "解读", "通知", "公告", "文件说").any { userMessage.contains(it) }
    }

    /**
     * 判断用户意图是否需要注入挂科急救 Prompt。
     */
    fun shouldInjectRescuePrompt(userMessage: String): Boolean {
        return listOf("挂科", "急救", "复习计划", "速成", "极限复习", "48 小时", "救命", "考前", "突击").any { userMessage.contains(it) }
    }

    /**
     * 判断用户意图是否需要注入学术研究助手 Prompt。
     */
    fun shouldInjectResearchPrompt(userMessage: String): Boolean {
        return listOf("论文", "文献", "paper", "abstract", "摘要", "research", "研究", "journal", "conference", "arXiv", "arxiv", "SCI", "EI").any { userMessage.contains(it, ignoreCase = true) }
    }

    /**
     * 在消息列表头部注入 System Prompt。
     * 如果已存在 system 消息，则在原内容后追加；否则插入到最前面。
     */
    fun injectSystemPrompt(messages: List<Message>, promptText: String): List<Message> {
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

    /**
     * 根据用户输入构建增强后的 system prompts 列表。
     */
    fun buildAugmentedSystemPrompts(userMessage: String, coreMemories: List<String>): List<String> {
        val systemPrompts = mutableListOf<String>()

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

        return systemPrompts
    }
}
