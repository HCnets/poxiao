package com.poxiao.app.ui

import com.poxiao.app.data.AppEvent

/**
 * Home 侧事件刷新策略：收拢"哪些 AppEvent 会触发首页刷新"的判断逻辑。
 *
 * 设计意图：
 * - 将 HomeEventRefreshEffect 中的 when / 类型判断收拢为独立函数
 * - 判断规则完全不变，只做边界收口
 * - 不引入新的事件类型或过滤条件
 */
internal fun shouldRefreshHomeForEvent(event: AppEvent): Boolean {
    return when (event) {
        is AppEvent.TodoCreated,
        is AppEvent.FocusStarted,
        is AppEvent.DocumentGenerated,
        is AppEvent.MemorySaved,
        is AppEvent.SceneTriggered -> true
        else -> false
    }
}
