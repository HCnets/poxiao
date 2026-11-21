package com.poxiao.app.ui.workflow

import com.poxiao.app.data.AssistantProviderType

// ── Canonical Action ──────────────────────────────────────────────────

/**
 * 统一动作语义层：将不同 provider 输出的动作归一化为端侧统一模型。
 *
 * 设计意图：
 * - HiAgent 输出的 action:xxx 代码块
 * - DeepSeek 输出的结构化步骤
 * - Spark 输出的弱结构化建议
 * 都最终归一到这套模型中，执行层和 UI 层只认识 CanonicalAction。
 */
sealed class CanonicalAction {
    abstract val id: String
    abstract val displayName: String

    data class Remember(
        override val id: String,
        val fact: String,
    ) : CanonicalAction() {
        override val displayName get() = "记住"
    }

    data class CreateTodo(
        override val id: String,
        val title: String,
        val priority: String = "Medium",
        val course: String? = null,
    ) : CanonicalAction() {
        override val displayName get() = "创建待办"
    }

    data class StartFocus(
        override val id: String,
        val duration: Int = 25,
        val task: String,
        val course: String? = null,
    ) : CanonicalAction() {
        override val displayName get() = "开始专注"
    }

    data class GenerateDocument(
        override val id: String,
        val title: String,
        val type: String = "Word",
        val content: String = "",
    ) : CanonicalAction() {
        override val displayName get() = "生成文档"
    }

    data class MapNavigation(
        override val id: String,
        val destination: String,
    ) : CanonicalAction() {
        override val displayName get() = "地图导航"
    }

    data class OrderFood(
        override val id: String,
        val restaurant: String? = null,
        val items: List<String> = emptyList(),
    ) : CanonicalAction() {
        override val displayName get() = "点餐"
    }

    /** 兼容兜底：无法识别的动作 */
    data class Unknown(
        override val id: String,
        val rawType: String,
        val rawPayload: String,
    ) : CanonicalAction() {
        override val displayName get() = rawType
    }
}

// ── Workflow Status ───────────────────────────────────────────────────

enum class WorkflowStatus {
    Pending,
    Running,
    Completed,
    Failed,
    Skipped,
}

// ── Workflow Step ─────────────────────────────────────────────────────

data class WorkflowStep(
    val id: String,
    val title: String,
    val action: CanonicalAction,
    val status: WorkflowStatus = WorkflowStatus.Pending,
    val summary: String = "",
    val requiresUserAttention: Boolean = false,
    val resultPreview: String? = null,
)

// ── Workflow Template ─────────────────────────────────────────────────

enum class WorkflowTemplate(val label: String) {
    StudyPreparation("学习准备"),
    ExamSprint("考试冲刺"),
    DocumentProduction("文档生产"),
}

// ── Workflow Intent ───────────────────────────────────────────────────

data class WorkflowIntent(
    val id: String,
    val title: String,
    val sourceProvider: AssistantProviderType,
    val templateType: WorkflowTemplate? = null,
    val originPrompt: String,
    val createdAt: Long = System.currentTimeMillis(),
)

// ── Workflow Execution ────────────────────────────────────────────────

data class WorkflowExecution(
    val workflowId: String,
    val intent: WorkflowIntent,
    val steps: List<WorkflowStep>,
    val status: WorkflowStatus = WorkflowStatus.Pending,
    val currentStepIndex: Int = 0,
    val startedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = startedAt,
    val provider: AssistantProviderType = AssistantProviderType.SPARK,
    val originConversationId: String = "",
) {
    val isTerminal get() = status == WorkflowStatus.Completed || status == WorkflowStatus.Failed
    val currentStep get() = steps.getOrNull(currentStepIndex)
    val progress get() = if (steps.isEmpty()) 0f else currentStepIndex.toFloat() / steps.size
}
