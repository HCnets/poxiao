package com.poxiao.app.ui

import com.poxiao.app.data.AssistantConversation
import com.poxiao.app.data.AssistantMockExecution
import com.poxiao.app.data.ChatMessage

internal data class HomeAssistantLocalExecutionResult(
    val localExecution: AssistantMockExecution,
)

internal data class AssistantSendPreparation(
    val targetConversationId: String,
    val pendingId: String,
    val requestPayload: String,
    val requestHistory: List<ChatMessage>,
    val seededConversations: List<AssistantConversation>,
)
