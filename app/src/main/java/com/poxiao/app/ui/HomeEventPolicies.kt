package com.poxiao.app.ui

import com.poxiao.app.data.AppEvent

/**
 * Home 侧事件刷新策略：收拢"哪些 AppEvent 会触发首页刷新"的判断逻辑。
 *
 * 设计意图：
 * - 将事件按语义域分类，避免所有事件都落到同一个刷新触发器
 * - 支持粒度更细的首页局部刷新
 */
internal enum class HomeRefreshDomain {
    /** 待办相关数据刷新 */
    Todo,
    /** 专注相关数据刷新 */
    Focus,
}

/**
 * 将事件映射到对应的刷新域，返回 null 表示该事件不需要触发首页数据刷新。
 *
 * 设计决策：
 * - [AppEvent.TodoCreated] → Todo（影响待办列表）
 * - [AppEvent.FocusRecordSaved] → Focus（专注记录已持久化，影响 focusRecords / focusedMinutes / topFocusTask）
 * - [AppEvent.FocusStarted] 不触发首页刷新（仅表示专注开始，此时 focusRecords 尚未变化）
 * - [AppEvent.DocumentGenerated] / [AppEvent.MemorySaved] / [AppEvent.SceneTriggered]
 *   不影响首页 dashboard 数据，无需触发 todo/focus 刷新
 */
internal fun classifyHomeRefreshDomain(event: AppEvent): HomeRefreshDomain? {
    return when (event) {
        is AppEvent.TodoCreated -> HomeRefreshDomain.Todo
        is AppEvent.FocusRecordSaved -> HomeRefreshDomain.Focus
        else -> null
    }
}

/** @deprecated 使用 [classifyHomeRefreshDomain] 替代，保留向后兼容 */
internal fun shouldRefreshHomeForEvent(event: AppEvent): Boolean {
    return classifyHomeRefreshDomain(event) != null
}
