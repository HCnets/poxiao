package com.poxiao.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * 场景剧本引擎 —— 监听应用事件，自动触发 AI 工作流。
 *
 * ## 设计思路
 * 场景规则定义了「何时触发」+「问 AI 什么」。引擎监听 AppEventBus，
 * 当事件匹配规则时，自动构造 prompt 发送给 AI，实现 Agent 主动服务。
 *
 * ## 场景规则
 * - 晨间简报：每天首次打开 + 有课时，AI 生成今日课表建议
 * - 待办提醒：待办创建后 2 小时未完成，AI 主动提醒
 * - 专注完成：番茄钟结束后，AI 建议下一步
 * - 空闲引导：连续 3 天未学习，AI 推送复习建议
 */
class SceneScriptEngine(
    private val scope: CoroutineScope,
    private val onTriggerScene: suspend (prompt: String, sceneLabel: String, ruleId: String) -> Unit,
) {
    private val cooldownMap = mutableMapOf<String, Long>()

    /**
     * 启动事件监听。
     * 在 LaunchedEffect 中调用，绑定 Composable 生命周期。
     */
    fun start() {
        scope.launch(Dispatchers.Default) {
            AppEventBus.events.collect { event ->
                handleEvent(event)
            }
        }
    }

    private suspend fun handleEvent(event: AppEvent) {
        when (event) {
            is AppEvent.TodoCreated -> {
                // 待办创建 → AI 建议立即开始
                triggerIfNotCooling(
                    ruleId = "todo_created_${event.title.hashCode()}",
                    cooldownMs = 5 * 60 * 1000L, // 5 分钟冷却
                    prompt = "用户刚创建了一个待办「${event.title}」（优先级：${event.priority}）。" +
                            "请简短鼓励用户开始执行，并建议是否需要启动专注模式。" +
                            "如果优先级是 High，语气更紧迫一些。",
                    sceneLabel = "待办创建提醒"
                )
            }

            is AppEvent.FocusStarted -> {
                // 专注开始 → AI 给出专注建议
                triggerIfNotCooling(
                    ruleId = "focus_started",
                    cooldownMs = 10 * 60 * 1000L,
                    prompt = "用户启动了一个 ${event.duration} 分钟的番茄钟，专注任务：「${event.task}」。" +
                            "请给出简短的专注建议（如关闭通知、深呼吸等），并在专注结束后提醒休息。",
                    sceneLabel = "专注启动建议"
                )
            }

            is AppEvent.DocumentGenerated -> {
                // 文档生成完成 → AI 确认并建议下一步
                triggerIfNotCooling(
                    ruleId = "doc_generated",
                    cooldownMs = 5 * 60 * 1000L,
                    prompt = "用户刚刚生成了一份${event.type}文档「${event.title}」。" +
                            "请简短确认文档已生成，并建议用户可以如何使用这份文档（如复习、分享等）。",
                    sceneLabel = "文档生成确认"
                )
            }

            is AppEvent.CompoundActionCompleted -> {
                // 复合操作完成 → AI 总结
                triggerIfNotCooling(
                    ruleId = "compound_done",
                    cooldownMs = 3 * 60 * 1000L,
                    prompt = "用户完成了 ${event.actionCount} 个步骤的操作。${event.summary}。" +
                            "请简短总结完成情况，并给出下一步建议。",
                    sceneLabel = "操作完成总结"
                )
            }

            else -> { /* 其他事件暂不处理 */ }
        }
    }

    /**
     * 外部主动触发场景（如定时器、手动触发）。
     */
    fun triggerScene(ruleId: String, prompt: String, sceneLabel: String) {
        scope.launch {
            triggerIfNotCooling(ruleId, 0L, prompt, sceneLabel)
        }
    }

    private suspend fun triggerIfNotCooling(
        ruleId: String,
        cooldownMs: Long,
        prompt: String,
        sceneLabel: String,
    ) {
        val now = System.currentTimeMillis()
        val lastTriggered = cooldownMap[ruleId] ?: 0L
        if (now - lastTriggered < cooldownMs) return

        cooldownMap[ruleId] = now
        onTriggerScene(prompt, sceneLabel, ruleId)
    }

    companion object {
        /**
         * 构建晨间简报 prompt。
         * 由 HomeScreen 在每天首次打开时调用。
         */
        fun buildMorningBriefingPrompt(
            todayCourseCount: Int,
            pendingTodos: Int,
            streakDays: Int,
        ): String {
            return buildString {
                append("现在是早上好，用户今天")
                if (todayCourseCount > 0) {
                    append("有 ${todayCourseCount} 节课")
                } else {
                    append("没有课")
                }
                if (pendingTodos > 0) {
                    append("，还有 ${pendingTodos} 个待办未完成")
                }
                if (streakDays > 0) {
                    append("，已连续打卡 ${streakDays} 天")
                }
                append("。请生成一份简短的今日简报，包含时间安排建议和鼓励语。")
            }
        }

        /**
         * 构建空闲提醒 prompt。
         * 当用户长时间未学习时触发。
         */
        fun buildIdleReminderPrompt(daysIdle: Int): String {
            return "用户已经 ${daysIdle} 天没有进行学习活动了。" +
                    "请用温和的方式提醒用户回归学习，不要有压力感，" +
                    "建议一个小而可行的学习任务（如背 5 个单词、做一个番茄钟）。"
        }
    }
}
