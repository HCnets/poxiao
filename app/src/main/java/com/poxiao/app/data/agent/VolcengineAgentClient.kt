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
    private val studentId: String = "poxiao_user_default", // 由外部传入真实的 UserID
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

        return withContext(Dispatchers.IO) {
            try {
                // 第一步：调用 /create_conversation 接口获取真实的 AppConversationID
                val createConvUrl = if (baseUrl.endsWith("/")) "${baseUrl}create_conversation" else "$baseUrl/create_conversation"
                val createConvBody = JSONObject().apply {
                    put("UserID", studentId) // 必须和后面发消息的 UserID 一致
                }
                val createConvRequest = Request.Builder()
                    .url(createConvUrl)
                    .post(createConvBody.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .header("Apikey", apiKey)
                    .header("Content-Type", "application/json")
                    .build()

                var realConversationId = ""
                client.newCall(createConvRequest).execute().use { response ->
                    if (!response.isSuccessful) {
                        val errorBody = response.body?.string().orEmpty()
                        return@withContext Result.failure(RuntimeException("获取会话ID失败 HTTP ${response.code}: $errorBody"))
                    }
                    val respBody = response.body?.string().orEmpty()
                    val jsonResp = runCatching { JSONObject(respBody) }.getOrNull()
                    realConversationId = jsonResp?.optJSONObject("Conversation")?.optString("AppConversationID", "") ?: ""
                }

                if (realConversationId.isBlank()) {
                    return@withContext Result.failure(RuntimeException("无法从服务器响应中提取 AppConversationID"))
                }

                // 第二步：使用真实的 ConversationID 发起聊天请求
                val requestBody = buildRequestBody(messages, botId, realConversationId)

                // 拼接学校的代理网关后缀
                val requestUrl = if (baseUrl.endsWith("/")) {
                    "${baseUrl}chat_query_v2"
                } else {
                    "$baseUrl/chat_query_v2"
                }

                val request = Request.Builder()
                    .url(requestUrl)
                    .post(requestBody.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .header("Apikey", apiKey) // 根据文档，学校代理要求用 Apikey: xxx 而不是 Authorization: Bearer
                    .header("Content-Type", "application/json")
                    .header("Accept", "text/event-stream")
                    .build()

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

                    try {
                        reader.use { br ->
                            var line: String?
                            while (br.readLine().also { line = it } != null) {
                                val currentLine = line ?: continue
                                // SSE 数据行格式: "data: {...}" 或者 "data:{...}"
                                if (!currentLine.startsWith("data:")) continue

                                // 兼容 data: 后有没有空格的情况
                                val jsonStr = currentLine.substringAfter("data:").trim()
                                if (jsonStr == "[DONE]") break

                                // 防御性解析
                                val chunk = runCatching { JSONObject(jsonStr) }.getOrNull()
                                if (chunk == null) {
                                    // 打印错误日志，方便调试
                                    System.err.println("火山引擎解析异常: 不是有效的JSON: $jsonStr")
                                    continue
                                }
                                
                                val choices = chunk.optJSONArray("choices")
                                if (choices != null) {
                                    // 兼容原生标准 SSE 解析
                                    for (i in 0 until choices.length()) {
                                        val choice = choices.optJSONObject(i) ?: continue
                                        val delta = choice.optJSONObject("delta") ?: continue
                                        
                                        val contentChunk = delta.optString("content", "")
                                        if (contentChunk.isNotEmpty()) {
                                            fullContent.append(contentChunk)
                                            onChunk(contentChunk)
                                        }
                                    }
                                } else {
                                    // 兼容学校 HiAgent 网关返回的数据格式 (包含 answer 字段)
                                    val answerStr = chunk.optString("answer", "")
                                    if (answerStr.isNotEmpty()) {
                                        fullContent.append(answerStr)
                                        onChunk(answerStr)
                                    } else {
                                        // 兼容其他可能包含 Message 的旧格式
                                        val messageStr = chunk.optString("Message", "")
                                        if (messageStr.isNotEmpty()) {
                                            fullContent.append(messageStr)
                                            onChunk(messageStr)
                                        } else {
                                            // 可能是检索过程事件等无文本的内容，忽略，不要报错
                                            System.err.println("火山引擎返回了非文本事件块: $jsonStr")
                                        }
                                    }
                                }
                            }
                        }
                    } catch (e: java.io.EOFException) {
                        // 学校代理网关在流结束时可能不会发送规范的 HTTP/1.1 chunked 结束符，
                        // 而是直接粗暴断开 TCP 连接，这会导致 OkHttp 抛出 EOFException。
                        // 由于是流式对话，如果已经拿到了部分内容，就可以认为正常结束。
                        System.err.println("火山引擎 SSE 流被网关截断 (EOFException)，已获取到的内容长度: ${fullContent.length}")
                    } catch (e: java.net.SocketException) {
                        // 同理，Socket 被重置或断开也当做结束
                        System.err.println("火山引擎 Socket 被重置 (SocketException)，已获取到的内容长度: ${fullContent.length}")
                    }

                    if (fullContent.isEmpty()) {
                         // 有些请求可能真的没有任何内容，只是一个空白确认。或者我们没解析对。
                         System.err.println("火山引擎返回成功但未解析到任何文本内容。")
                    }
                    Result.success(fullContent.toString())
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    // ──── 请求体构建 ────

    private fun buildRequestBody(messages: List<Message>, botId: String, conversationId: String): JSONObject {
        // 学校 HiAgent 网关规范：POST /chat_query_v2
        val lastUserMessage = messages.lastOrNull { it.role == "user" }
        val textContent = lastUserMessage?.content ?: ""
        val imageUri = lastUserMessage?.imageUri

        return JSONObject().apply {
            put("BotId", botId)
            
            // 方案 C: 如果是端侧直连，不再尝试在学校网关里上传 base64。学校网关这里恢复纯文本降级处理
            val imageBase64 = lastUserMessage?.imageBase64
            val finalQuery = if (imageUri != null) {
                "[附加图片附件: $imageUri]\n\n$textContent"
            } else {
                textContent
            }
            
            put("Query", finalQuery)
            put("AppConversationID", conversationId) // 传入由 create_conversation 接口真实生成的会话 ID
            put("ResponseMode", "streaming")
            put("UserID", studentId) // 使用传入的真实学号
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private const val DEFAULT_BASE_URL = "https://agent.hit.edu.cn/api/proxy/api/v1"

        private fun resolveBaseUrl(): String {
            return try {
                BuildConfig::class.java.getField("VOLCENGINE_BASE_URL").get(null) as? String ?: DEFAULT_BASE_URL
            } catch (e: Exception) {
                DEFAULT_BASE_URL
            }
        }

        private fun resolveApiKey(): String {
            return try {
                BuildConfig::class.java.getField("VOLCENGINE_API_KEY").get(null) as? String ?: "d838mq5g77ds2k2cid10"
            } catch (e: Exception) {
                "d838mq5g77ds2k2cid10"
            }
        }

        private fun resolveBotId(): String {
            return try {
                BuildConfig::class.java.getField("VOLCENGINE_BOT_ID").get(null) as? String ?: "d8370atg77ds2k2chibg"
            } catch (e: Exception) {
                "d8370atg77ds2k2chibg"
            }
        }
    }
}