package com.poxiao.app.data.agent

import com.poxiao.app.BuildConfig
import com.poxiao.app.data.AssistantProviderType
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

import com.poxiao.app.data.network.GlobalOkHttpClient

/**
 * DeepSeek 大模型客户端 —— 实现 [AgentClient] 流式接口。
 *
 * 采用标准 OpenAI 兼容的 HTTP 请求格式，通过 SSE (Server-Sent Events)
 * 实现流式文本生成。每收到一个 token 分片即回调 [onChunk]。
 *
 * ## 配置
 * 在 `local.properties` 或 `gradle.properties` 中设置：
 * ```
 * DEEPSEEK_BASE_URL=https://api.deepseek.com/v1/chat/completions
 * DEEPSEEK_API_KEY=sk-xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
 * DEEPSEEK_MODEL=deepseek-chat
 * ```
 */
class DeepSeekAgentClient(
    private val baseUrl: String = resolveBaseUrl(),
    private val apiKey: String = resolveApiKey(),
    private val model: String = resolveModel(),
    private val client: OkHttpClient = GlobalOkHttpClient.client,
) : AgentClient {

    override val providerType: AssistantProviderType = AssistantProviderType.DEEPSEEK

    override suspend fun chat(
        messages: List<Message>,
        onChunk: (String) -> Unit,
    ): Result<String> {
        return chatWithReasoning(messages, onChunk, null)
    }

    suspend fun chatWithReasoning(
        messages: List<Message>,
        onChunk: (String) -> Unit,
        onReasoningChunk: ((String) -> Unit)?,
    ): Result<String> {
        // 校验配置
        if (apiKey.isBlank()) {
            return Result.failure(IllegalStateException("DeepSeek API Key 未配置，请在 local.properties 或 gradle.properties 中设置 DEEPSEEK_API_KEY"))
        }
        if (baseUrl.isBlank()) {
            return Result.failure(IllegalStateException("DeepSeek Base URL 未配置"))
        }

        val requestBody = buildRequestBody(messages, model)

        val request = Request.Builder()
            .url(baseUrl)
            .post(requestBody.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .build()

        return withContext(Dispatchers.IO) {
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val errorBody = response.body?.string().orEmpty()
                        return@withContext Result.failure(
                            RuntimeException("DeepSeek API 返回 HTTP ${response.code}: $errorBody")
                        )
                    }

                    val body = response.body
                        ?: return@withContext Result.failure(RuntimeException("DeepSeek 响应体为空"))

                    val reader = BufferedReader(InputStreamReader(body.byteStream(), StandardCharsets.UTF_8))
                    val fullContent = StringBuilder()

                    reader.use { br ->
                        var line: String?
                        while (br.readLine().also { line = it } != null) {
                            val currentLine = line ?: continue
                            // SSE 数据行格式: "data: {...}"
                            if (!currentLine.startsWith("data: ")) continue

                            val jsonStr = currentLine.removePrefix("data: ").trim()
                            if (jsonStr == "[DONE]") break

                            // 防御性解析：容错处理不完整的 JSON 片段或模型幻觉
                            val chunk = runCatching { JSONObject(jsonStr) }.getOrNull()
                            if (chunk == null) {
                                System.err.println("DeepSeek JSON 解析警告: 收到了非标准 SSE 数据块 [$jsonStr]")
                                continue
                            }
                            
                            val choices = chunk.optJSONArray("choices") ?: continue
                            for (i in 0 until choices.length()) {
                                val choice = choices.optJSONObject(i) ?: continue
                                val delta = choice.optJSONObject("delta") ?: continue
                                
                                // 关键修复：防止 JSONObject 把 JSON 中的 null 解析为字符串 "null"
                                // 以及拦截网络断流时产生的异常 null
                                if (!delta.isNull("content")) {
                                    val content = delta.optString("content", "")
                                    if (content.isNotEmpty() && content.lowercase() != "null") {
                                        fullContent.append(content)
                                        onChunk(content)
                                    }
                                }
                                
                                // 处理 DeepSeek R1/V4 可能返回的推理内容 (reasoning_content)
                                if (!delta.isNull("reasoning_content")) {
                                    val reasoningContent = delta.optString("reasoning_content", "")
                                    if (reasoningContent.isNotEmpty() && reasoningContent.lowercase() != "null") {
                                        if (onReasoningChunk != null) {
                                            onReasoningChunk(reasoningContent)
                                        } else {
                                            // 兼容旧逻辑：如果上层不支持思考流，则拼接到正文中
                                            fullContent.append(reasoningContent)
                                            onChunk(reasoningContent)
                                        }
                                    }
                                }
                            }

                            // 检查是否结束
                            for (i in 0 until choices.length()) {
                                val choice = choices.optJSONObject(i) ?: continue
                                val finishReason = choice.optString("finish_reason", "")
                                if (finishReason == "stop" || finishReason == "length" || finishReason == "content_filter") {
                                    // 流正常结束或因策略阻断
                                }
                            }
                        }
                    }

                    val result = fullContent.toString().trim()
                    if (result.isBlank()) {
                        Result.failure(RuntimeException("DeepSeek 未返回有效内容"))
                    } else {
                        Result.success(result)
                    }
                }
            } catch (e: Exception) {
                Result.failure(RuntimeException("DeepSeek 网络请求失败: ${e.message}", e))
            }
        }
    }

    // ──── 请求体构建 ────

    private fun buildRequestBody(messages: List<Message>, model: String): JSONObject {
        val messagesArray = JSONArray().apply {
            messages.forEach { msg ->
                val roleStr = if (msg.role == "system") "system" else if (msg.role == "user") "user" else "assistant"
                
                // 处理多模态：如果有图片 Base64
                if (msg.imageBase64 != null) {
                    val contentArray = JSONArray().apply {
                        // 文字部分
                        put(JSONObject().apply {
                            put("type", "text")
                            put("text", msg.content.ifBlank { "请描述这张图片。" })
                        })
                        // 图片部分
                        put(JSONObject().apply {
                            put("type", "image_url")
                            put("image_url", JSONObject().apply {
                                put("url", "data:image/jpeg;base64,${msg.imageBase64}")
                            })
                        })
                    }
                    put(
                        JSONObject().apply {
                            put("role", roleStr)
                            put("content", contentArray)
                        }
                    )
                } else {
                    // 纯文本
                    put(
                        JSONObject().apply {
                            put("role", roleStr)
                            put("content", msg.content)
                        }
                    )
                }
            }
        }

        // 强行切换到视觉模型 (如果使用了多模态格式，普通的 deepseek-chat 可能会拒绝请求)
        val finalModel = if (messages.any { it.imageBase64 != null }) {
            // 火山/豆包平台的视觉模型名字可能是 doubao-vision-pro 或者其他
            // 为了安全起见，这里假设如果传了图片，我们就切换到专门处理视觉的模型
            "doubao-vision-pro-32k" // 或者你真实的视觉大模型 Endpoint ID
        } else {
            model
        }

        return JSONObject().apply {
            put("model", finalModel)
            put("messages", messagesArray)
            put("stream", true)
            put("temperature", 0.7)
            put("max_tokens", 4096)
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private const val DEFAULT_BASE_URL = "https://api.deepseek.com/v1/chat/completions"
        private const val DEFAULT_MODEL = "deepseek-v4-pro"

        private fun resolveBaseUrl(): String {
            return BuildConfig.DEEPSEEK_BASE_URL.ifBlank { DEFAULT_BASE_URL }
        }

        private fun resolveApiKey(): String {
            return BuildConfig.DEEPSEEK_API_KEY
        }

        private fun resolveModel(): String {
            return BuildConfig.DEEPSEEK_MODEL.ifBlank { DEFAULT_MODEL }
        }
    }
}
