package com.poxiao.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import com.poxiao.app.data.AppEventBus

/**
 * 首页事件监听 Effect：监听 AppEventBus 并触发首页数据刷新。
 *
 * 设计意图：
 * - 将 HomeScreen 中的 LaunchedEffect(Unit) { AppEventBus.events.collect {...} } 下沉
 * - 事件匹配规则、触发条件完全不变
 * - 刷新判断逻辑收拢到 shouldRefreshHomeForEvent
 */
@Composable
internal fun HomeEventRefreshEffect(
    eventRefreshTrigger: MutableState<Int>,
) {
    LaunchedEffect(Unit) {
        AppEventBus.events.collect { event ->
            if (shouldRefreshHomeForEvent(event)) {
                eventRefreshTrigger.value++
            }
        }
    }
}
