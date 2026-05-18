package com.poxiao.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.poxiao.app.data.agent.MultiAgentRouter
import com.poxiao.app.data.agent.SparkAgentClient
import com.poxiao.app.data.agent.DeepSeekAgentClient
import com.poxiao.app.data.agent.VolcengineAgentClient
import com.poxiao.app.data.AssistantProviderType
import com.poxiao.app.data.AssistantContextSummary
import com.poxiao.app.data.AssistantConversation
import com.poxiao.app.data.AssistantToolDefinition
import com.poxiao.app.ui.components.charts.AssistantMessageParser
import com.poxiao.app.ui.components.charts.MessageSegment
import com.poxiao.app.ui.theme.BambooStroke
import com.poxiao.app.ui.theme.CloudWhite
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.ui.components.charts.AssistantMessageContent
import com.poxiao.app.ui.components.charts.ParsedAction
import java.time.Instant
import java.time.LocalDateTime
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.asPaddingValues

private val AssistantCornerShape12: RoundedCornerShape = RoundedCornerShape(12.dp)
private val AssistantCornerShape18: RoundedCornerShape = RoundedCornerShape(18.dp)
private val AssistantCornerShape20: RoundedCornerShape = RoundedCornerShape(20.dp)

@Composable
internal fun HomeAssistantModuleCard(
    modifier: Modifier,
    paired: Boolean,
    moduleSize: HomeModuleSize,
    collapsed: Boolean,
    conversations: List<AssistantConversation>,
    activeConversationId: String,
    activeConversation: AssistantConversation,
    assistantTools: List<AssistantToolDefinition>,
    assistantSummaries: List<AssistantContextSummary>,
    reviewExecutionSummary: ReviewBridgeExecutionSummary?,
    reviewExecutionHistory: List<ReviewBridgeExecutionSummary>,
    expandedReviewExecutionAt: Long?,
    prompt: String,
    imageUri: android.net.Uri?,
    assistantBusy: Boolean,
    onToggleCollapsed: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onCreateConversation: () -> Unit,
    onOpenAssistantPermissions: () -> Unit,
    onPromptTool: (AssistantToolDefinition) -> Unit,
    onInjectSummary: (AssistantContextSummary) -> Unit,
    onToggleExecutionExpanded: (Long) -> Unit,
    onOpenReviewPlannerSeeded: (ReviewBridgeExecutionSummary) -> Unit,
    onOpenTodoPending: (TodoFilter) -> Unit,
    onOpenPomodoro: () -> Unit,
    onUndoExecution: (ReviewBridgeExecutionSummary) -> Unit,
    onReplayExecution: (ReviewBridgeExecutionSummary) -> Unit,
    onPromptChange: (String) -> Unit,
    onImageUriChange: (android.net.Uri?) -> Unit,
    onSend: () -> Unit,
    onActionClick: ((ParsedAction) -> Unit)? = null,
    isToxicInterviewMode: Boolean = false
) {

    var explicitModelOverride by remember { androidx.compose.runtime.mutableStateOf<AssistantProviderType?>(null) }
    val palette = PoxiaoThemeState.palette
    GlassCard(modifier = modifier) {
        val activeSize = if (paired) HomeModuleSize.Compact else moduleSize
        val visibleMessages = remember(activeConversation.messages, paired, moduleSize) {
            activeConversation.messages.takeLast(
                when {
                    paired -> 2
                    moduleSize == HomeModuleSize.Compact -> 2
                    moduleSize == HomeModuleSize.Standard -> 3
                    else -> 4
                },
            )
        }
        val sortedConversations = remember(conversations) {
            conversations.sortedByDescending { it.updatedAt }.take(6)
        }
        HomeModuleHeader(
            title = "智能体",
            collapsed = collapsed,
            collapsible = true,
            sizePreset = activeSize,
            onToggleCollapsed = onToggleCollapsed,
        )
        Spacer(modifier = Modifier.height(homeSectionSpacing(activeSize) - 2.dp))
        if (collapsed) {
            Text(
                "已收起智能体面板。当前保留最近 ${visibleMessages.size} 条对话摘要入口。",
                style = homeSectionBodyStyle(activeSize),
                color = PoxiaoThemeState.palette.ink.copy(alpha = 0.72f),
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(sortedConversations, key = { it.id }) { conversation ->
                    SelectionChip(
                        text = conversation.title,
                        chosen = conversation.id == activeConversation.id,
                        onClick = { onSelectConversation(conversation.id) },
                    )
                }
                item {
                    ActionPill("新建会话", palette.backgroundTop, onClick = onCreateConversation)
                }
                item {
                    ActionPill("权限", palette.islandEnd, onClick = onOpenAssistantPermissions)
                }
            }
            Spacer(modifier = Modifier.height(homeSectionSpacing(activeSize) - 2.dp))
            if (assistantTools.isNotEmpty()) {
                Text(
                    "可用工具",
                    style = if (activeSize == HomeModuleSize.Hero) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize)))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    assistantTools.take(6).forEach { tool ->
                        SelectionChip(
                            text = tool.title,
                            chosen = false,
                            onClick = { onPromptTool(tool) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(homeSectionSpacing(activeSize) - 2.dp))
            }
            if (assistantSummaries.isNotEmpty()) {
                Text(
                    "可用上下文",
                    style = if (activeSize == HomeModuleSize.Hero) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize)))
                assistantSummaries.take(if (activeSize == HomeModuleSize.Hero) 4 else 3).forEachIndexed { index, summary ->
                    Surface(
                        shape = AssistantCornerShape18,
                        color = palette.card.copy(alpha = 0.48f),
                        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.22f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onInjectSummary(summary) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("${summary.source} · ${summary.title}", style = MaterialTheme.typography.labelLarge, color = palette.primary)
                            Text(summary.body, style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                        }
                    }
                    if (index != minOf(assistantSummaries.size, if (activeSize == HomeModuleSize.Hero) 4 else 3) - 1) {
                        Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize)))
                    }
                }
                Spacer(modifier = Modifier.height(homeSectionSpacing(activeSize) - 2.dp))
            }
            reviewExecutionSummary?.let { execution ->
                Surface(
                    shape = AssistantCornerShape18,
                    color = palette.card.copy(alpha = 0.44f),
                    border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.20f)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("复习计划执行结果", style = MaterialTheme.typography.labelLarge, color = palette.primary)
                        Text(execution.summary, style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                        Text(
                            "执行于 ${formatSyncTime(LocalDateTime.ofInstant(Instant.ofEpochMilli(execution.executedAt), java.time.ZoneId.systemDefault()))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.ink.copy(alpha = 0.68f),
                        )
                        if (execution.createdTaskTitles.isNotEmpty() || execution.boundTaskTitle.isNotBlank()) {
                            ActionPill(
                                if (expandedReviewExecutionAt == execution.executedAt) "收起明细" else "展开明细",
                                PoxiaoThemeState.palette.ambientGlow.copy(alpha = 0.28f),
                            ) {
                                onToggleExecutionExpanded(execution.executedAt)
                            }
                        }
                        if (expandedReviewExecutionAt == execution.executedAt) {
                            ReviewExecutionDetailBlock(execution = execution)
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ActionPill("回到复习页", PoxiaoThemeState.palette.islandEnd.copy(alpha = 0.82f)) {
                                onOpenReviewPlannerSeeded(execution)
                            }
                            ActionPill("查看待办", PoxiaoThemeState.palette.islandEnd) { onOpenTodoPending(TodoFilter.All) }
                            ActionPill("查看番茄钟", PoxiaoThemeState.palette.backgroundTop, onClick = onOpenPomodoro)
                            ActionPill("撤销执行", CloudWhite) {
                                onUndoExecution(execution)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(homeSectionSpacing(activeSize) - 2.dp))
            }
            if (reviewExecutionHistory.isNotEmpty()) {
                Text("最近接管历史", style = MaterialTheme.typography.titleMedium, color = PoxiaoThemeState.palette.ink)
                Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize)))
                reviewExecutionHistory.take(3).forEachIndexed { index, execution ->
                    Surface(
                        shape = AssistantCornerShape18,
                        color = palette.card.copy(alpha = 0.40f),
                        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.18f)),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                "执行于 ${formatSyncTime(LocalDateTime.ofInstant(Instant.ofEpochMilli(execution.executedAt), java.time.ZoneId.systemDefault()))}",
                                style = MaterialTheme.typography.labelLarge,
                                color = PoxiaoThemeState.palette.primary,
                            )
                            Text(execution.summary, style = MaterialTheme.typography.bodyMedium, color = PoxiaoThemeState.palette.ink)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ActionPill(
                                    if (expandedReviewExecutionAt == execution.executedAt) "收起明细" else "展开明细",
                                    PoxiaoThemeState.palette.ambientGlow.copy(alpha = 0.24f),
                                ) {
                                    onToggleExecutionExpanded(execution.executedAt)
                                }
                                ActionPill("回放方案", PoxiaoThemeState.palette.backgroundTop) {
                                    onReplayExecution(execution)
                                }
                                ActionPill("回到复习页", PoxiaoThemeState.palette.islandEnd.copy(alpha = 0.82f)) {
                                    onOpenReviewPlannerSeeded(execution)
                                }
                            }
                            if (expandedReviewExecutionAt == execution.executedAt) {
                                ReviewExecutionDetailBlock(execution = execution)
                            }
                        }
                    }
                    if (index != minOf(reviewExecutionHistory.size, 3) - 1) {
                        Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize)))
                    }
                }
                Spacer(modifier = Modifier.height(homeSectionSpacing(activeSize) - 2.dp))
            }
            visibleMessages.forEachIndexed { index, message ->
                key(message.id) {
                    // 判断这条消息的来源（我们可以在 message 中增加 provider 字段，但目前通过简单的特征或者默认给予边框）
                    // 为了向前兼容，我们可以根据 providerType 动态赋予左侧边框。由于 Message 实体目前可能没有存 provider，
                    // 我们暂且在气泡渲染时默认给予星火主题色，如果有办法获取 provider，可以做动态切换。
                    val (bubbleBg, indicatorColor) = when (message.role) {
                        "assistant" -> palette.card.copy(alpha = 0.52f) to if (isToxicInterviewMode) Color(0xFFFF3333).copy(alpha = 0.8f) else palette.primary.copy(alpha = 0.8f)
                        "system" -> (if (isToxicInterviewMode) Color(0xFFFFE5E5).copy(alpha = 0.24f) else palette.ambientGlow.copy(alpha = 0.24f)) to Color.Transparent
                        else -> (if (isToxicInterviewMode) Color(0x2AFF3333) else palette.primary.copy(alpha = 0.24f)) to Color.Transparent
                    }

                    // 1. 在 UI 层通过 AssistantMessageParser.parse 来分离出正文和可能的情感标签
                    val parsedSegments = remember(message.content) { AssistantMessageParser.parse(message.content) }
                    // 获取正文中的情感标签（如果有）
                    val messageEmotion = remember(parsedSegments) { parsedSegments.firstNotNullOfOrNull { (it as? MessageSegment.Text)?.emotion } }

                    // 2. 如果最新一条 AI 消息带有了特定情感，我们可以触发全局背景变化（通过在 PoxiaoAppScaffoldRenderer 层处理，或者这里用 LaunchedEffect 改变全局状态）
                    // TODO: 未来可对接全局状态以改变 LiquidGlass 底色

                    Row(modifier = Modifier.fillMaxWidth()) {
                        if (message.role == "assistant") {
                            Box(
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .width(3.dp)
                                    .height(24.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(indicatorColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Surface(
                            shape = AssistantCornerShape20,
                            color = bubbleBg,
                            modifier = Modifier.weight(1f)
                        ) {
                            AssistantMessageContent(
                                content = message.content,
                                reasoningContent = message.reasoningContent,
                                modifier = Modifier.padding(14.dp),
                                textStyle = if (activeSize == HomeModuleSize.Hero) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                                textColor = palette.ink,
                                onActionClick = onActionClick
                            )
                        }
                    }
                }
                if (index != visibleMessages.lastIndex) Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize)))
            }
            if (activeConversation.toolCalls.isNotEmpty()) {
                Spacer(modifier = Modifier.height(homeSectionSpacing(activeSize) - 2.dp))
                Text("最近工具调用", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize)))
                activeConversation.toolCalls.takeLast(3).reversed().forEachIndexed { index, toolCall ->
                    Surface(
                        shape = AssistantCornerShape18,
                        color = palette.card.copy(alpha = 0.42f),
                        border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.20f)),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("${toolCall.title} · ${toolCall.status}", style = MaterialTheme.typography.labelLarge, color = palette.ink)
                            Text(toolCall.summary, style = MaterialTheme.typography.bodySmall, color = palette.softText)
                        }
                    }
                    if (index != minOf(activeConversation.toolCalls.size, 3) - 1) {
                        Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize)))
                    }
                }
            }
            Spacer(modifier = Modifier.height(homeSectionSpacing(activeSize) - 2.dp))

            val predictedModel = remember(prompt, explicitModelOverride) {
                explicitModelOverride ?: MultiAgentRouter.classify(prompt)
            }
            
            val (pillColor, pillText, pillIcon) = if (isToxicInterviewMode) {
                Triple(
                    Color(0xFFFF3333).copy(alpha = 0.9f),
                    "毒舌大厂面试官正在审视你的漏洞",
                    Icons.Rounded.Psychology
                )
            } else {
                when (predictedModel) {
                    AssistantProviderType.DEEPSEEK -> Triple(
                        Color(0xFF2C52F5).copy(alpha = 0.8f),
                        "DeepSeek V4 Pro 正在思考",
                        Icons.Rounded.AutoAwesome
                    )
                    AssistantProviderType.VOLCENGINE -> Triple(
                        palette.primary,
                        "火山引擎 伴读管家正在整理",
                        Icons.Rounded.AutoAwesome
                    )
                    else -> Triple(
                        palette.islandEnd,
                        "星火认知大模型 正在回复",
                        Icons.Rounded.AutoAwesome
                    )
                }
            }

            AnimatedVisibility(
                visible = prompt.isNotBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(AssistantCornerShape12)
                                .background(pillColor.copy(alpha = 0.12f))
                                .border(0.5.dp, pillColor.copy(alpha = 0.2f), AssistantCornerShape12)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = pillIcon,
                                contentDescription = null,
                                tint = pillColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = pillText,
                                style = MaterialTheme.typography.labelSmall,
                                color = pillColor
                            )
                        }
                        
                        // 手动模型切换器
                        val modelOptions = listOf(
                            null to "自动",
                            AssistantProviderType.VOLCENGINE to "火山",
                            AssistantProviderType.DEEPSEEK to "DeepSeek",
                            AssistantProviderType.SPARK to "星火"
                        )
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            modelOptions.forEach { (type, label) ->
                                ActionPill(
                                    text = label,
                                    background = if (explicitModelOverride == type) palette.primary else palette.card.copy(alpha = 0.5f),
                                    onClick = { explicitModelOverride = type }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            LiquidGlassTextField(
                value = prompt,
                onValueChange = onPromptChange,
                label = { Text("给智能体一句话...", style = MaterialTheme.typography.labelLarge, color = palette.softText) },
                modifier = Modifier.fillMaxWidth(),
            )
            if (assistantBusy) {
                Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize)))
                Text("智能体正在整理回复...", style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.68f))
            }
            Spacer(modifier = Modifier.height(homeSecondarySpacing(activeSize) + 2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 图片选择器
                val imagePickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri: android.net.Uri? ->
                    onImageUriChange(uri)
                }

                // 视觉解题/多模态图片上传入口 (Task [4])
                Surface(
                    shape = AssistantCornerShape20,
                    color = palette.card.copy(alpha = 0.5f),
                    border = BorderStroke(0.5.dp, palette.cardBorder),
                    modifier = Modifier
                        .height(44.dp)
                        .width(48.dp)
                        .clickable {
                            if (imageUri == null) {
                                imagePickerLauncher.launch("image/*")
                            } else {
                                onImageUriChange(null) // 点击取消已选图片
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (imageUri != null) {
                            AsyncImage(
                                model = imageUri,
                                contentDescription = "已选择的图片",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            // 叠加半透明遮罩和叉号表示可取消
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "取消图片",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "多模态视觉解题",
                                tint = palette.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
                
                ActionPill(
                    text = "发送",
                    onClick = {
                        val overridePrefix = when (explicitModelOverride) {
                            AssistantProviderType.DEEPSEEK -> "@ds "
                            AssistantProviderType.VOLCENGINE -> "@火山 "
                            AssistantProviderType.SPARK -> "@星火 "
                            else -> ""
                        }
                        if (overridePrefix.isNotEmpty() && !prompt.startsWith("@")) {
                            onPromptChange(overridePrefix + prompt)
                        }
                        onSend()
                    },
                    background = palette.primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
