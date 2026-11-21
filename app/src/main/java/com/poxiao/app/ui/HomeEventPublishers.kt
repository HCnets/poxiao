package com.poxiao.app.ui

import com.poxiao.app.data.AppEvent
import com.poxiao.app.data.AppEventBus

/**
 * Home 侧事件发布辅助函数：收拢 Home 相关代码对 AppEventBus.tryEmit 的直接调用。
 *
 * 设计意图：
 * - 将散落在 HomeAssistantActionExecutor / HomeSceneEngineEffect 等位置的裸发射调用收拢
 * - 每个 helper 只做一次发射，不引入新判断、新逻辑
 * - 事件类型、payload、发射时机完全不变
 */
internal fun publishTodoCreated(title: String, priority: String) {
    AppEventBus.tryEmit(AppEvent.TodoCreated(title, priority))
}

internal fun publishFocusStarted(duration: Int, task: String) {
    AppEventBus.tryEmit(AppEvent.FocusStarted(duration, task))
}

internal fun publishFocusRecordSaved(taskTitle: String, seconds: Int) {
    AppEventBus.tryEmit(AppEvent.FocusRecordSaved(taskTitle, seconds))
}

internal fun publishDocumentGenerated(title: String, type: String, filePath: String) {
    AppEventBus.tryEmit(AppEvent.DocumentGenerated(title, type, filePath))
}

internal fun publishMemorySaved(fact: String) {
    AppEventBus.tryEmit(AppEvent.MemorySaved(fact))
}

internal fun publishSceneTriggered(sceneLabel: String, ruleId: String) {
    AppEventBus.tryEmit(AppEvent.SceneTriggered(sceneLabel, ruleId))
}
