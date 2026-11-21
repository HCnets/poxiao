package com.poxiao.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.poxiao.app.data.HiagentGateway
import com.poxiao.app.data.SceneScriptEngine
import kotlinx.coroutines.CoroutineScope

/**
 * 场景引擎创建与启动：将 HomeScreen 中的 sceneEngine 初始化逻辑外提。
 *
 * 设计意图：
 * - 将 HomeScreen 中的 sceneEngine 创建和启动细节下沉
 * - remember key、启动时机、异常处理语义完全不变
 * - HomeScreen 只保留简洁调用，不再展开初始化细节
 */
@Composable
internal fun rememberHomeSceneEngine(
    scope: CoroutineScope,
    gateway: HiagentGateway,
): SceneScriptEngine {
    return remember(scope) {
        SceneScriptEngine(scope) { prompt, sceneLabel, ruleId ->
            try {
                val response = gateway.sendText(prompt, emptyList())
                if (response.content.isNotBlank()) {
                    publishSceneTriggered(sceneLabel, ruleId)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            }
        }
    }
}

/**
 * 场景引擎启动 Effect：在 LaunchedEffect(Unit) 中启动 sceneEngine。
 *
 * 设计意图：
 * - 将 HomeScreen 中的 LaunchedEffect(Unit) { sceneEngine.start() } 下沉
 * - 启动时机完全不变（Composition 首次进入时启动一次）
 */
@Composable
internal fun HomeSceneEngineStartEffect(
    sceneEngine: SceneScriptEngine,
) {
    LaunchedEffect(Unit) { sceneEngine.start() }
}
