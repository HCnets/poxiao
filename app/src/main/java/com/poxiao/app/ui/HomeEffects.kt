package com.poxiao.app.ui

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.poxiao.app.data.AssistantConversation
import com.poxiao.app.data.AssistantSessionStore
import com.poxiao.app.data.ChatMessage
import com.poxiao.app.data.agent.Message
import com.poxiao.app.data.agent.MultiAgentRouter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.UUID

/**
 * 首页助手/学术相关 Effect 收拢层。
 *
 * 设计意图：
 * - 将 HomeScreen 中分散的 5 个 Effect 调用收拢为单一入口
 * - 每个 Effect 的 key、触发条件、副作用执行顺序完全不变
 * - HomeScreen 只需调用一次，不再逐个声明
 */
@Composable
internal fun HomeAssistantEffectsGroup(
    state: HomeScreenState,
    capabilities: EditionCapabilities,
    initialAssistantHistoryFocusAt: Long?,
    onAssistantHistoryFocusConsumed: () -> Unit,
) {
    val assistantUiState = state.assistantUiState
    val conversations = assistantUiState.conversations
    val activeConversationId = assistantUiState.activeConversationId.value
    val activeConversation = conversations.firstOrNull { it.id == activeConversationId } ?: conversations.first()

    HomeAssistantGreetingEffect(
        conversations = conversations,
        activeConversationId = activeConversationId,
        assistantSummaries = state.assistantSummaries,
        onConversationUpdate = { updatedConversation ->
            val index = conversations.indexOfFirst { it.id == updatedConversation.id }
            if (index != -1) {
                conversations[index] = updatedConversation
                state.stores.assistantStore.saveConversations(conversations, activeConversationId)
            }
        }
    )

    HomeAssistantHistoryFocusEffect(
        initialAssistantHistoryFocusAt = initialAssistantHistoryFocusAt,
        onExpandedReviewExecutionAtChange = { assistantUiState.expandedReviewExecutionAt.value = it },
        onAssistantHistoryFocusConsumed = onAssistantHistoryFocusConsumed,
    )

    if (capabilities.canShowAcademic) {
        HomeGradeSearchEffect(
            searchQuery = state.searchUiState.searchQuery.value,
            authPrefs = state.prefs.authPrefs,
            campusPrefs = state.prefs.campusPrefs,
            onLoadingChange = { state.searchUiState.gradeSearchLoading.value = it },
            onStatusChange = { state.searchUiState.gradeSearchStatus.value = it },
            onCardsChange = { state.searchUiState.gradeSearchCards.value = it },
        )
    }

    HomeAssistantDraftEffect(
        activeConversationId = activeConversationId,
        activeConversation = activeConversation,
        onPromptChange = { assistantUiState.prompt.value = it },
    )

    HomeAssistantPersistenceEffect(
        activeConversationId = activeConversationId,
        prompt = assistantUiState.prompt.value,
        conversations = conversations,
        assistantStore = state.stores.assistantStore,
    )
}

@Composable
internal fun HomeAssistantGreetingEffect(
    conversations: List<AssistantConversation>,
    activeConversationId: String,
    assistantSummaries: List<com.poxiao.app.data.AssistantContextSummary>,
    onConversationUpdate: (AssistantConversation) -> Unit,
) {
    LaunchedEffect(activeConversationId) {
        val active = conversations.firstOrNull { it.id == activeConversationId } ?: return@LaunchedEffect
        // 如果当前会话是默认的新开会话打招呼内容，则用伴读内容覆盖它
        val isDefaultGreeting = active.messages.size == 1 && active.messages.first().id.startsWith("seed-")
        
        if (active.messages.isEmpty() || isDefaultGreeting) {
            // 提取上下文摘要生成千人千面的问候
            val classSummary = assistantSummaries.firstOrNull { it.id == "today_schedule" }?.body
            val todoSummary = assistantSummaries.firstOrNull { it.id == "today_todo" }?.body

            val greetingText = buildString {
                // ── v1.10.0 分时段感性情绪引擎 ──
                val now = LocalTime.now()
                val hour = now.hour

                val greetingPrefix = when {
                    // 05:00 - 09:00 晨间
                    hour in 5..8 -> {
                        if (classSummary != null && classSummary.isNotBlank())
                            "早安，迎着晨光去上课吧！"
                        else
                            "早安，今天是个轻松的早晨。"
                    }
                    // 09:00 - 12:00 上午
                    hour in 9..11 -> "上午好！保持专注。"
                    // 12:00 - 14:00 午间
                    hour in 12..13 -> "中午好，记得按时吃午饭，休息一下大脑。"
                    // 14:00 - 18:00 下午
                    hour in 14..17 -> "下午好，喝杯水，继续战斗吧。"
                    // 18:00 - 22:00 晚间
                    hour in 18..21 -> "晚上好！今天的任务完成得怎么样了？"
                    // 22:00 - 05:00 深夜
                    else -> {
                        if (todoSummary != null && todoSummary.isNotBlank())
                            "夜深了，虽然还有待办，但也别熬太晚哦。"
                        else
                            "夜深了，早点休息，明天见。"
                    }
                }
                append(greetingPrefix)

                if (classSummary != null && classSummary.isNotBlank()) {
                    append(" 关于今天的课表：$classSummary。")
                } else {
                    append(" 今天似乎没有排课，可以自由支配时间。")
                }

                if (todoSummary != null && todoSummary.isNotBlank()) {
                    append(" 关于待办：$todoSummary。")
                }

                append(" 需要我帮你安排番茄钟，或者解答学习上的疑问吗？")
            }

            val greetingMsg = ChatMessage(
                id = "system-greeting-${UUID.randomUUID()}",
                role = "assistant",
                content = greetingText,
                timestamp = System.currentTimeMillis()
            )
            onConversationUpdate(
                active.copy(messages = listOf(greetingMsg))
            )
        }
    }
}

@Composable
internal fun HomeAssistantHistoryFocusEffect(
    initialAssistantHistoryFocusAt: Long?,
    onExpandedReviewExecutionAtChange: (Long?) -> Unit,
    onAssistantHistoryFocusConsumed: () -> Unit,
) {
    LaunchedEffect(initialAssistantHistoryFocusAt) {
        initialAssistantHistoryFocusAt?.let {
            onExpandedReviewExecutionAtChange(it)
            onAssistantHistoryFocusConsumed()
        }
    }
}

@Composable
internal fun HomeGradeSearchEffect(
    searchQuery: String,
    authPrefs: SharedPreferences,
    campusPrefs: SharedPreferences,
    onLoadingChange: (Boolean) -> Unit,
    onStatusChange: (String) -> Unit,
    onCardsChange: (List<com.poxiao.app.data.FeedCard>) -> Unit,
) {
    LaunchedEffect(searchQuery) {
        onLoadingChange(true)
        onStatusChange(if (searchQuery.isBlank()) "" else "正在检索成绩...")
        val refreshResult = refreshHomeGradeSearch(
            searchQuery = searchQuery,
            authPrefs = authPrefs,
            campusPrefs = campusPrefs,
        )
        onCardsChange(refreshResult.cards)
        onStatusChange(refreshResult.status)
        onLoadingChange(refreshResult.loading)
    }
}

@Composable
internal fun HomeAssistantDraftEffect(
    activeConversationId: String,
    activeConversation: AssistantConversation,
    onPromptChange: (String) -> Unit,
) {
    LaunchedEffect(activeConversationId) {
        onPromptChange(activeConversation.draftInput)
    }
}

@Composable
internal fun HomeAssistantPersistenceEffect(
    activeConversationId: String,
    prompt: String,
    conversations: List<AssistantConversation>,
    assistantStore: AssistantSessionStore,
) {
    // 结构性变化（消息增删、标题变更、会话切换）→ 立即全量保存
    val structuralKey = conversations.joinToString("|") { "${it.id}:${it.updatedAt}:${it.messages.size}:${it.title}" }
    LaunchedEffect(activeConversationId, structuralKey) {
        val snapshot = buildAssistantConversationSnapshot(
            conversations = conversations,
            activeConversationId = activeConversationId,
            prompt = prompt,
        )
        assistantStore.saveConversations(snapshot, activeConversationId)
    }

    // 草稿输入 → 防抖保存，避免每次击键都触发全量序列化
    LaunchedEffect(activeConversationId, prompt) {
        delay(500L)
        assistantStore.saveDraftOnly(activeConversationId, prompt)
    }
}

/**
 * 处理发送消息给智能体的核心副作用逻辑。
 * 
 * v1.10.2: 引入 Memory Sandbox 多轮对话上下文。
 */
fun handleSendAssistantMessage(
    input: String,
    scope: CoroutineScope,
    multiAgentRouter: MultiAgentRouter,
    sessionStore: AssistantSessionStore,
    activeConversationId: String,
    onConversationUpdate: () -> Unit
) {
    if (input.isBlank()) return
    
    // 1. 将用户输入保存到数据库
    val userMsgId = java.util.UUID.randomUUID().toString()
    sessionStore.addMessageToConversation(
        activeConversationId, 
        com.poxiao.app.data.ChatMessage(id = userMsgId, role = "user", content = input, reasoningContent = null, timestamp = System.currentTimeMillis())
    )
    onConversationUpdate()
    
    // 2. 准备接收 AI 回复的占位记录
    val aiMsgId = java.util.UUID.randomUUID().toString()
    sessionStore.addMessageToConversation(
        activeConversationId, 
        com.poxiao.app.data.ChatMessage(id = aiMsgId, role = "assistant", content = "", reasoningContent = null, timestamp = System.currentTimeMillis())
    )
    onConversationUpdate()
    
    // 3. 构建多轮对话上下文 (Memory Sandbox)
    val historyMessages = sessionStore.getRecentContextMessages(limit = 6) // 取最近的6条记录
    val coreMemories = sessionStore.getCoreMemories() // 提取长时记忆库
    
    // 4. 发起流式请求
    scope.launch {
        try {
            var fullResponse = ""
            var fullReasoning = ""
            var lastUpdateTime = System.currentTimeMillis()
            val result = multiAgentRouter.route(
            messages = historyMessages,
            coreMemories = coreMemories,
            onChunk = { chunk ->
                fullResponse += chunk
                val now = System.currentTimeMillis()
                if (now - lastUpdateTime > 80) { // 防抖：最多每 80ms 刷新一次
                    lastUpdateTime = now
                    // 实时更新数据库中的流式内容
                    sessionStore.updateMessageContent(
                        conversationId = activeConversationId, 
                        messageId = aiMsgId, 
                        newContent = fullResponse, 
                        newReasoningContent = fullReasoning.takeIf { it.isNotEmpty() },
                        isStreaming = true
                    )
                    onConversationUpdate()
                }
            },
            onReasoningChunk = { reasoningChunk ->
                fullReasoning += reasoningChunk
                val now = System.currentTimeMillis()
                if (now - lastUpdateTime > 80) { // 防抖：最多每 80ms 刷新一次
                    lastUpdateTime = now
                    sessionStore.updateMessageContent(
                        conversationId = activeConversationId, 
                        messageId = aiMsgId, 
                        newContent = fullResponse, 
                        newReasoningContent = fullReasoning,
                        isStreaming = true
                    )
                    onConversationUpdate()
                }
            }
        )
            
            // 5. 请求结束，标记为非流式状态
            sessionStore.updateMessageContent(
                conversationId = activeConversationId, 
                messageId = aiMsgId, 
                newContent = result.content.ifEmpty { fullResponse }, 
                newReasoningContent = fullReasoning.takeIf { it.isNotEmpty() },
                isStreaming = false,
                provider = result.provider.name
            )
            onConversationUpdate()
            
        } catch (e: Exception) {
            e.printStackTrace()
            sessionStore.updateMessageContent(
                activeConversationId, 
                aiMsgId, 
                "抱歉，网络似乎出了点问题或连接超时。请稍后再试。\n(错误信息: ${e.message})", 
                isStreaming = false,
                isError = true
            )
            onConversationUpdate()
        }
    }
}
