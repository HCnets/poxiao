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
 * 火山引擎大模型客户端 —— 实现 [AgentClient] 流式接口。
 *
 * 用于接入配置了知识库和工作流的火山引擎 Agent（伴读管家）。
 *
 * ## 配置
 * 在 `local.properties` 或 `gradle.properties` 中设置：
 * ```
 * VOLCENGINE_BASE_URL=https://ark.cn-beijing.volces.com/api/v3/bots/chat/completions
 * VOLCENGINE_API_KEY=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
 * VOLCENGINE_BOT_ID=bot-xxxxxxxx
 * ```
 */
class VolcengineAgentClient(
    private val baseUrl: String = resolveBaseUrl(),
    private val apiKey: String = resolveApiKey(),
    private val botId: String = resolveBotId(),
    private val client: OkHttpClient = GlobalOkHttpClient.client,
) : AgentClient {

    override val providerType: AssistantProviderType = AssistantProviderType.VOLCENGINE

    override suspend fun chat(
        messages: List<Message>,
        onChunk: (String) -> Unit,
    ): Result<String> {
        // 校验配置
        if (apiKey.isBlank()) {
            return Result.failure(IllegalStateException("火山引擎 API Key 未配置，请在 gradle.properties 中设置 VOLCENGINE_API_KEY"))
        }
        if (botId.isBlank()) {
            return Result.failure(IllegalStateException("火山引擎 Bot ID 未配置，请在 gradle.properties 中设置 VOLCENGINE_BOT_ID"))
        }

        val requestBody = buildRequestBody(messages, botId)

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
                            RuntimeException("火山引擎 API 返回 HTTP ${response.code}: $errorBody")
                        )
                    }

                    val body = response.body
                        ?: return@withContext Result.failure(RuntimeException("火山引擎 响应体为空"))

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

                            // 防御性解析
                            val chunk = runCatching { JSONObject(jsonStr) }.getOrNull()
                            if (chunk == null) continue
                            
                            val choices = chunk.optJSONArray("choices") ?: continue
                            for (i in 0 until choices.length()) {
                                val choice = choices.optJSONObject(i) ?: continue
                                val delta = choice.optJSONObject("delta") ?: continue
                                
                                val contentChunk = delta.optString("content", "")
                                if (contentChunk.isNotEmpty()) {
                                    fullContent.append(contentChunk)
                                    onChunk(contentChunk)
                                }
                            }
                        }
                    }
                    Result.success(fullContent.toString())
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    // ──── 请求体构建 ────

    private fun buildRequestBody(messages: List<Message>, botId: String): JSONObject {
        val messagesArray = JSONArray().apply {
            messages.forEach { msg ->
                put(
                    JSONObject().apply {
                        put("role", msg.role)
                        put("content", msg.content)
                    }
                )
            }
        }

        return JSONObject().apply {
            put("model", botId) // 火山 API 中 model 字段传 bot id
            put("messages", messagesArray)
            put("stream", true)
            put("temperature", 0.7)
            put("max_tokens", 4096)
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private const val DEFAULT_BASE_URL = "https://ark.cn-beijing.volces.com/api/v3/bots/chat/completions"

        private fun resolveBaseUrl(): String {
            return try {
                BuildConfig::class.java.getField("VOLCENGINE_BASE_URL").get(null) as? String ?: DEFAULT_BASE_URL
            } catch (e: Exception) {
                DEFAULT_BASE_URL
            }
        }

        private fun resolveApiKey(): String {
            return try {
                BuildConfig::class.java.getField("VOLCENGINE_API_KEY").get(null) as? String ?: ""
            } catch (e: Exception) {
                ""
            }
        }

        private fun resolveBotId(): String {
            return try {
                BuildConfig::class.java.getField("VOLCENGINE_BOT_ID").get(null) as? String ?: ""
            } catch (e: Exception) {
                ""
            }
        }
    }
}