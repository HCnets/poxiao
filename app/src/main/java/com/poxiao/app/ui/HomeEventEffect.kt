package com.poxiao.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import com.poxiao.app.data.AppEventBus

/**
 * 首页事件监听 Effect：监听 AppEventBus 并按语义域触发局部数据刷新。
 *
 * 设计意图：
 * - 将事件精确映射到对应的刷新域，避免无关数据连带重算
 * - TodoCreated → todoRefreshTrigger（仅影响待办列表）
 * - FocusRecordSaved → focusRefreshTrigger（专注记录已持久化）
 * - DocumentGenerated / MemorySaved / SceneTriggered 不影响 dashboard，不触发刷新
 */
@Composable
internal fun HomeEventRefreshEffect(
    todoRefreshTrigger: MutableState<Int>,
    focusRefreshTrigger: MutableState<Int>,
) {
    LaunchedEffect(Unit) {
        AppEventBus.events.collect { event ->
            when (classifyHomeRefreshDomain(event)) {
                HomeRefreshDomain.Todo -> todoRefreshTrigger.value++
                HomeRefreshDomain.Focus -> focusRefreshTrigger.value++
                null -> { /* 不需要触发首页数据刷新 */ }
            }
        }
    }
}
