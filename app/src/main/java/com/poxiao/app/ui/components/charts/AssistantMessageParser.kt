package com.poxiao.app.ui.components.charts

import org.json.JSONObject

data class ParsedChart(
    val type: String,
    val rawJson: String,
    val data: Map<String, Float>,
)

data class ParsedAction(
    val type: String,
    val rawJson: String,
    val payload: JSONObject,
)

sealed interface MessageSegment {
    data class Text(val content: String, val emotion: String? = null) : MessageSegment
    data class Chart(val chart: ParsedChart) : MessageSegment
    data class Action(val action: ParsedAction) : MessageSegment
}

object AssistantMessageParser {

    private val BLOCK_REGEX = Regex(
        """```(chart:radar|action:\w+)\s*\n(.*?)\n\s*```""",
        setOf(RegexOption.DOT_MATCHES_ALL),
    )

    private val EMOTION_REGEX = Regex("""\[emotion:\s*([a-zA-Z_]+)\s*]""")
    private val JSON_FENCE_REGEX = Regex("```json\\s*")

    fun parse(content: String): List<MessageSegment> {
        val segments = mutableListOf<MessageSegment>()
        
        // 1. 提取可能的情感标签，并将其从文本中移除以避免展示给用户
        var cleanContent = content
        var currentEmotion: String? = null
        val emotionMatch = EMOTION_REGEX.find(cleanContent)
        if (emotionMatch != null) {
            currentEmotion = emotionMatch.groupValues[1]
            cleanContent = cleanContent.replace(EMOTION_REGEX, "").trim()
        }

        val matches = BLOCK_REGEX.findAll(cleanContent).toList()

        if (matches.isEmpty()) {
            if (cleanContent.isNotBlank()) {
                segments.add(MessageSegment.Text(cleanContent, currentEmotion))
            }
            return segments
        }

        var lastEnd = 0
        var isFirstText = true
        for (match in matches) {
            if (match.range.first > lastEnd) {
                val textBefore = cleanContent.substring(lastEnd, match.range.first).trim()
                if (textBefore.isNotBlank()) {
                    segments.add(MessageSegment.Text(textBefore, if (isFirstText) currentEmotion else null))
                    isFirstText = false
                }
            }

            val blockType = match.groupValues.getOrElse(1) { "" }.trim()
            val jsonStr = match.groupValues.getOrElse(2) { "" }.trim()

            if (blockType == "chart:radar") {
                val parsedChart = parseRadarChart(jsonStr)
                if (parsedChart != null) {
                    segments.add(MessageSegment.Chart(parsedChart))
                } else {
                    segments.add(MessageSegment.Text(match.value))
                }
            } else if (blockType.startsWith("action:")) {
                val actionType = blockType.removePrefix("action:")
                val parsedAction = parseAction(actionType, jsonStr)
                if (parsedAction != null) {
                    segments.add(MessageSegment.Action(parsedAction))
                } else {
                    segments.add(MessageSegment.Text(match.value))
                }
            } else {
                segments.add(MessageSegment.Text(match.value))
            }

            lastEnd = match.range.last + 1
        }

        if (lastEnd < cleanContent.length) {
            val textAfter = cleanContent.substring(lastEnd).trim()
            if (textAfter.isNotBlank()) {
                segments.add(MessageSegment.Text(textAfter, if (isFirstText) currentEmotion else null))
            }
        }

        return segments
    }

    private fun parseRadarChart(jsonStr: String): ParsedChart? {
        return runCatching {
            // 清理可能被大模型错误嵌套的 Markdown json 标签
            val cleanJsonStr = jsonStr.replace(JSON_FENCE_REGEX, "")
                .replace("```", "")
                .trim()

            // 如果清理后为空或者是 null 字符串，直接返回 null
            if (cleanJsonStr.isBlank() || cleanJsonStr.lowercase() == "null") return null

            val root = JSONObject(cleanJsonStr)
            val data = mutableMapOf<String, Float>()
            root.keys().forEach { key ->
                val rawValue = root.opt(key)
                val value = if (rawValue is Number) {
                    rawValue.toFloat().coerceIn(0f, 1f)
                } else {
                    root.optDouble(key, 0.0).toFloat().coerceIn(0f, 1f)
                }
                if (value > 0f) {
                    data[key] = value
                }
            }
            if (data.isEmpty()) return null
            ParsedChart(type = "radar", rawJson = cleanJsonStr, data = data)
        }.getOrNull()
    }

    private fun parseAction(type: String, jsonStr: String): ParsedAction? {
        return runCatching {
            val cleanJsonStr = jsonStr.replace(JSON_FENCE_REGEX, "")
                .replace("```", "")
                .trim()

            // 防止 null 穿透
            if (cleanJsonStr.isBlank() || cleanJsonStr.lowercase() == "null") return null
            
            val root = JSONObject(cleanJsonStr)
            ParsedAction(type = type, rawJson = cleanJsonStr, payload = root)
        }.getOrNull()
    }
}
