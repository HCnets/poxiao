package com.poxiao.app.data.agent

import com.poxiao.app.data.AssistantProviderType

/**
 * Assistant 路由策略：负责根据用户输入选择目标 provider。
 *
 * 设计意图：
 * - 将 MultiAgentRouter 中的 provider 选择逻辑独立
 * - classify() 的判断规则、优先级、兜底策略完全不变
 * - 后续新增 provider 或调整策略时，只需修改此文件
 */
internal object AssistantRoutingPolicy {

    private val VOLCENGINE_REGEX = Regex("保研|报验|保延|包严|综测|总测|综合测评|加分|加芬|选课|选客|排雷|避坑|大纲|学分|政策|手册|教务|怎么选|给分|老师评价|请假|学工|指南|经验")
    private val DEEPSEEK_REGEX = Regex("高数|高等数学|微积分|线代|代数|概率论|推导|证明|求解|方程|定理|极限|导数|积分|矩阵|特征值|微分|代码|编程|算法|debug|调试|数据结构|leetcode|编译|报错|python|java|kotlin|c\\+\\+|函数|分析|推理|原理|深度|逻辑|归纳")
    private val SPARK_REGEX = Regex("课表|课程|上课|教室|闲聊|聊天|你好|天气|吃饭|食堂|待办|任务|番茄|专注|复习|考试|成绩|图书馆|地图|导航")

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
        if (VOLCENGINE_REGEX.containsMatchIn(normalized)) {
            return AssistantProviderType.VOLCENGINE
        }
        if (DEEPSEEK_REGEX.containsMatchIn(normalized)) {
            return AssistantProviderType.DEEPSEEK
        }
        if (SPARK_REGEX.containsMatchIn(normalized)) {
            return AssistantProviderType.SPARK
        }

        // ── 3. 兜底策略 ──
        if (normalized.length <= 6) {
            return AssistantProviderType.SPARK
        }

        return if (normalized.length > 30) {
            AssistantProviderType.DEEPSEEK
        } else {
            AssistantProviderType.SPARK
        }
    }

    /**
     * 剥离强制路由前缀，防止大模型产生幻觉。
     */
    fun stripRoutingPrefix(prompt: String): String {
        val normalized = prompt.trim()
        val lower = normalized.lowercase()

        val prefixes = listOf(
            "/v", "@火山", "@教务",
            "/d", "@ds", "@深度",
            "/s", "@星火", "@闲聊"
        )

        for (prefix in prefixes) {
            if (lower.startsWith(prefix)) {
                return normalized.substring(prefix.length).trimStart()
            }
        }

        return normalized
    }
}
