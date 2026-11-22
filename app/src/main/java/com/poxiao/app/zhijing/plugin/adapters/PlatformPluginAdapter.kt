package com.poxiao.app.zhijing.plugin.adapters

import com.poxiao.app.zhijing.domain.repo.ZhijingRepository
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.zhijing.plugin.api.PlatformInfo
import com.poxiao.app.zhijing.plugin.api.PlatformPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginContext
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginIds

/**
 * [PlatformPlugin] 的默认适配器。
 *
 * 备份/恢复直接使用 [ZhijingRepository] 的 exportJson/importJson；
 * 清空学习数据复用 [ZhijingService.clearAll]；晓灵重置由宿主注入。
 */
class PlatformPluginAdapter(
    private val serviceProvider: () -> ZhijingService,
    private val repositoryProvider: () -> ZhijingRepository,
    private val spiritResetter: suspend () -> Unit = {},
    private val appId: String = "com.poxiao.app",
    private val versionName: String = "",
    private val versionCode: Long = 0L,
    private val pluginIdsProvider: () -> List<String> = { emptyList() },
) : PlatformPlugin, ZhijingPlugin {

    private val service: ZhijingService
        get() = serviceProvider()

    private val repository: ZhijingRepository
        get() = repositoryProvider()

    override val id: String = ZhijingPluginIds.PLATFORM
    override val version: String = ZhijingPluginIds.defaultVersion
    override val dependencies: Set<String> = ZhijingPluginIds.dependencies.getValue(id)

    override suspend fun initialize(context: ZhijingPluginContext) = Unit

    override fun dispose() = Unit

    override fun info(): PlatformInfo = PlatformInfo(
        appId = appId,
        versionName = versionName,
        versionCode = versionCode,
        pluginIds = pluginIdsProvider(),
    )

    override suspend fun exportJson(): Result<String> =
        runCatching { repository.exportJson() }

    override suspend fun importJson(json: String): Result<Unit> = runCatching {
        require(json.isNotBlank()) { "备份内容为空。" }
        repository.importJson(json)
    }

    override suspend fun clearLearningData(): Result<Unit> = service.clearAll()

    override suspend fun resetSpirit(): Result<Unit> = runCatching { spiritResetter() }
}
