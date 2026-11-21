package com.poxiao.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.runtime.Stable
import androidx.compose.runtime.Immutable

@Stable
data class AssistantToolCall(
    val id: String,
    val title: String,
    val status: String,
    val summary: String,
    val timestamp: Long,
)

@Stable
data class AssistantConversation(
    val id: String,
    val title: String,
    val draftInput: String,
    val updatedAt: Long,
    val messages: List<ChatMessage>,
    val toolCalls: List<AssistantToolCall>,
)

/**
 * 智能体对话会话持久化存储 (Agent Session Store)
 * 
 * 引入 Memory Sandbox 机制：
 * 提供获取最近 N 条历史记录的能力，用于构建多轮对话上下文，
 * 让智能体拥有“短期记忆”。
 */
class AssistantSessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("assistant_local_session", Context.MODE_PRIVATE)

    /** 保护 conversation_list_v1 的 read-modify-write 路径，防止并发覆盖。 */
    private val conversationWriteLock = Any()

    /**
     * 获取最近 N 条用于构建多轮上下文的对话历史。
     * @param limit 限制获取的条数，防止上下文过长导致 Token 爆炸。默认取最近 5 条。
     */
    fun getRecentContextMessages(limit: Int = 5): List<com.poxiao.app.data.agent.Message> {
        val currentConversations = loadConversations()
        val messages = currentConversations.flatMap { it.messages }
        return messages
            .takeLast(limit)
            .map { 
                // 将内部的 ChatMessage 转换为网络层的 Message
                com.poxiao.app.data.agent.Message(
                    role = it.role, 
                    content = it.content,
                    reasoningContent = it.reasoningContent
                )
            }
    }

    /**
     * 获取长期记忆库（Core Memory），用于跨会话穿透
     */
    fun getCoreMemories(): List<String> {
        val raw = prefs.getString("core_memory_list_v1", "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { array.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    /**
     * 添加一条新的长期记忆
     */
    fun addCoreMemory(fact: String) {
        val memories = getCoreMemories().toMutableList()
        if (!memories.contains(fact)) {
            memories.add(fact)
            saveCoreMemories(memories)
        }
    }

    /**
     * 清除一条长期记忆
     */
    fun removeCoreMemory(fact: String) {
        val memories = getCoreMemories().toMutableList()
        if (memories.remove(fact)) {
            saveCoreMemories(memories)
        }
    }

    private fun saveCoreMemories(memories: List<String>) {
        prefs.edit()
            .putString(
                "core_memory_list_v1",
                JSONArray().apply { memories.forEach { put(it) } }.toString()
            )
            .apply()
    }

    fun addMessageToConversation(conversationId: String, message: ChatMessage) {
        synchronized(conversationWriteLock) {
            val conversations = loadConversations().toMutableList()
            val index = conversations.indexOfFirst { it.id == conversationId }
            if (index != -1) {
                val conv = conversations[index]
                conversations[index] = conv.copy(messages = conv.messages + message, updatedAt = System.currentTimeMillis())
                saveConversationsInternal(conversations, conversationId)
            }
        }
    }

    fun updateMessageContent(
        conversationId: String, 
        messageId: String, 
        newContent: String, 
        newReasoningContent: String? = null,
        isStreaming: Boolean = false, 
        provider: String? = null, 
        isError: Boolean = false
    ) {
        synchronized(conversationWriteLock) {
            val conversations = loadConversations().toMutableList()
            val convIndex = conversations.indexOfFirst { it.id == conversationId }
            if (convIndex != -1) {
                val conv = conversations[convIndex]
                val messages = conv.messages.toMutableList()
                val msgIndex = messages.indexOfFirst { it.id == messageId }
                if (msgIndex != -1) {
                    val oldMsg = messages[msgIndex]
                    messages[msgIndex] = oldMsg.copy(
                        content = newContent,
                        reasoningContent = newReasoningContent ?: oldMsg.reasoningContent,
                        timestamp = System.currentTimeMillis(),
                        // actualProvider 保持原值不丢失
                    )
                    conversations[convIndex] = conv.copy(messages = messages, updatedAt = System.currentTimeMillis())
                    saveConversationsInternal(conversations, conversationId)
                }
            }
        }
    }

    fun loadConversations(): List<AssistantConversation> {
        val raw = prefs.getString("conversation_list_v1", "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val root = array.optJSONObject(index) ?: continue
                    add(
                        AssistantConversation(
                            id = root.optString("id", "default"),
                            title = root.optString("title", "\u667A\u80FD\u4F53"),
                            draftInput = root.optString("draftInput"),
                            updatedAt = root.optLong("updatedAt", System.currentTimeMillis()),
                            messages = buildList {
                                val messagesArray = root.optJSONArray("messages") ?: JSONArray()
                                for (messageIndex in 0 until messagesArray.length()) {
                                    val item = messagesArray.optJSONObject(messageIndex) ?: continue
                                    add(
                                        ChatMessage(
                                            id = item.optString("id"),
                                            role = item.optString("role"),
                                            content = item.optString("content"),
                                            reasoningContent = item.optString("reasoningContent").takeIf { it.isNotEmpty() },
                                            timestamp = item.optLong("timestamp"),
                                            actualProvider = item.optString("actualProvider").takeIf { it.isNotEmpty() }?.let {
                                                runCatching { AssistantProviderType.valueOf(it) }.getOrNull()
                                            },
                                        ),
                                    )
                                }
                            },
                            toolCalls = buildList {
                                val toolArray = root.optJSONArray("toolCalls") ?: JSONArray()
                                for (toolIndex in 0 until toolArray.length()) {
                                    val item = toolArray.optJSONObject(toolIndex) ?: continue
                                    add(
                                        AssistantToolCall(
                                            id = item.optString("id"),
                                            title = item.optString("title"),
                                            status = item.optString("status"),
                                            summary = item.optString("summary"),
                                            timestamp = item.optLong("timestamp"),
                                        ),
                                    )
                                }
                            },
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun loadActiveConversationId(): String {
        return prefs.getString("active_conversation_id", "default").orEmpty().ifBlank { "default" }
    }

    fun defaultConversation(id: String = "default"): AssistantConversation {
        return AssistantConversation(
            id = id,
            title = if (id == "default") "\u667A\u80FD\u4F53" else "\u65B0\u4F1A\u8BDD",
            draftInput = "",
            updatedAt = System.currentTimeMillis(),
            messages = listOf(
                ChatMessage(
                    id = "seed-$id",
                    role = "assistant",
                    content = if (id == "default") {
                        "\u667A\u80FD\u4F53\u5165\u53E3\u5DF2\u6062\u590D\u3002\u4F60\u53EF\u4EE5\u4ECE\u8FD9\u91CC\u53D1\u8D77\u8BFE\u8868\u6574\u7406\u3001\u5F85\u529E\u62C6\u89E3\u6216\u4E13\u6CE8\u8BA1\u5212\u3002"
                    } else {
                        "\u5DF2\u521B\u5EFA\u65B0\u4F1A\u8BDD\u3002\u4F60\u53EF\u4EE5\u4ECE\u8FD9\u91CC\u5F00\u59CB\u65B0\u7684\u63D0\u95EE\u6216\u4EFB\u52A1\u62C6\u89E3\u3002"
                    },
                    reasoningContent = null,
                    timestamp = System.currentTimeMillis(),
                ),
            ),
            toolCalls = emptyList(),
        )
    }

    fun newConversationTemplate(existingCount: Int): AssistantConversation {
        val id = "conversation-${System.currentTimeMillis()}"
        return defaultConversation(id).copy(title = "\u4F1A\u8BDD ${existingCount + 1}")
    }

    /**
     * 仅保存指定会话的草稿（draftInput），不触碰消息列表。
     *
     * **注意**：本方法与 [saveConversations] 共享同一个 `conversation_list_v1` key，
     * 属于"轻量语义"覆盖——通过只修改 draftInput 字段来避免全量序列化，
     * 但底层仍是 read-modify-write 模式，并非独立 key 的真正 O(1) 存储。
     *
     * 当前通过 [conversationWriteLock] 统一互斥，降低并发覆盖风险。
     */
    fun saveDraftOnly(conversationId: String, draft: String) {
        synchronized(conversationWriteLock) {
            val raw = prefs.getString("conversation_list_v1", "").orEmpty()
            if (raw.isBlank()) {
                // 首次场景：conversation list 尚未初始化，构造最小可保存结构避免草稿丢失
                val minimal = JSONArray().apply {
                    put(JSONObject().apply {
                        put("id", conversationId)
                        put("title", "\u667A\u80FD\u4F53")
                        put("draftInput", draft)
                        put("updatedAt", System.currentTimeMillis())
                        put("messages", JSONArray())
                        put("toolCalls", JSONArray())
                    })
                }
                prefs.edit().putString("conversation_list_v1", minimal.toString()).apply()
                return
            }
            val array = runCatching { JSONArray(raw) }.getOrNull() ?: return
            var found = false
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optString("id") == conversationId) {
                    obj.put("draftInput", draft)
                    found = true
                    break
                }
            }
            if (!found) {
                // conversationId 不在列表中（可能是新建会话尚未落盘），追加最小条目
                array.put(JSONObject().apply {
                    put("id", conversationId)
                    put("title", "\u65B0\u4F1A\u8BDD")
                    put("draftInput", draft)
                    put("updatedAt", System.currentTimeMillis())
                    put("messages", JSONArray())
                    put("toolCalls", JSONArray())
                })
            }
            prefs.edit().putString("conversation_list_v1", array.toString()).apply()
        }
    }

    fun saveConversations(
        conversations: List<AssistantConversation>,
        activeConversationId: String,
    ) {
        synchronized(conversationWriteLock) {
            saveConversationsInternal(conversations, activeConversationId)
        }
    }

    /** 内部实现，调用方必须已持有 [conversationWriteLock]。 */
    private fun saveConversationsInternal(
        conversations: List<AssistantConversation>,
        activeConversationId: String,
    ) {
        val normalized = if (conversations.isEmpty()) listOf(defaultConversation()) else conversations
        prefs.edit()
            .putString(
                "conversation_list_v1",
                JSONArray().apply {
                    normalized.forEach { conversation ->
                        put(
                            JSONObject().apply {
                                put("id", conversation.id)
                                put("title", conversation.title)
                                put("draftInput", conversation.draftInput)
                                put("updatedAt", conversation.updatedAt)
                                put(
                                    "messages",
                                    JSONArray().apply {
                                        conversation.messages.forEach { message ->
                                            put(
                                                JSONObject().apply {
                                                    put("id", message.id)
                                                    put("role", message.role)
                                                    put("content", message.content)
                                                    if (message.reasoningContent != null) {
                                                        put("reasoningContent", message.reasoningContent)
                                                    }
                                                    put("timestamp", message.timestamp)
                                                    if (message.actualProvider != null) {
                                                        put("actualProvider", message.actualProvider.name)
                                                    }
                                                },
                                            )
                                        }
                                    },
                                )
                                put(
                                    "toolCalls",
                                    JSONArray().apply {
                                        conversation.toolCalls.forEach { tool ->
                                            put(
                                                JSONObject().apply {
                                                    put("id", tool.id)
                                                    put("title", tool.title)
                                                    put("status", tool.status)
                                                    put("summary", tool.summary)
                                                    put("timestamp", tool.timestamp)
                                                },
                                            )
                                        }
                                    },
                                )
                            },
                        )
                    }
                }.toString(),
            )
            .putString("active_conversation_id", activeConversationId)
            .apply()
    }
}
