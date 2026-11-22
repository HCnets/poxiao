package com.poxiao.app.zhijing.plugin.adapters

import android.content.Context
import com.poxiao.app.BuildConfig
import com.poxiao.app.zhijing.data.ZhijingRuntime
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
import com.poxiao.app.zhijing.data.repository.RoomPaperRepository
import com.poxiao.app.zhijing.data.repository.RoomZhijingRepository
import com.poxiao.app.zhijing.data.spirit.PrefsSpiritGateway
import com.poxiao.app.zhijing.domain.paper.PaperRepository
import com.poxiao.app.zhijing.domain.repo.ZhijingRepository
import com.poxiao.app.zhijing.domain.service.ExamWeightSyncService
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.zhijing.domain.spirit.SpiritGateway
import com.poxiao.app.zhijing.plugin.api.ClassScheduleSource
import com.poxiao.app.zhijing.plugin.api.MemoryNoteSource
import com.poxiao.app.zhijing.plugin.api.ZhijingPlugin

/**
 * 默认插件装配包。
 *
 * 这是 plugin 包中唯一允许 import 具体实现（data / Room / Runtime）的地方：
 * - Host 只依赖本类与 api 接口；
 * - 所有具体服务都放在 [ZhijingPluginDependencies] 的 lazy 中，首次使用时才初始化；
 * - 适配器本身只依赖接口（ZhijingService / PaperRepository / SpiritGateway 等）。
 */
class DefaultZhijingPlugins(
    context: Context,
    noteSource: MemoryNoteSource = MemoryNoteSource.Empty,
    pluginIdsProvider: () -> List<String> = { emptyList() },
) {

    private val dependencies = ZhijingPluginDependencies(context.applicationContext)

    private val memory = MemoryPluginAdapter(
        serviceProvider = { dependencies.zhijingService },
        noteSource = noteSource,
    )

    private val paper = PaperPluginAdapter(
        repositoryProvider = { dependencies.paperRepository },
    )

    private val plan = PlanPluginAdapter(
        serviceProvider = { dependencies.zhijingService },
    )

    private val classPlugin = ClassPluginAdapter(
        source = dependencies.classScheduleSource,
    )

    private val spirit = SpiritPluginAdapter(
        gatewayProvider = { dependencies.spiritGateway },
    )

    private val integration = IntegrationPluginAdapter(
        examWeightSync = { courseName ->
            val sync = dependencies.examWeightSync
            if (courseName.isNullOrBlank()) sync.syncAll() else sync.syncCourse(courseName)
        },
    )

    private val platform = PlatformPluginAdapter(
        serviceProvider = { dependencies.zhijingService },
        repositoryProvider = { dependencies.zhijingRepository },
        spiritResetter = { dependencies.spiritGateway.reset() },
        appId = BuildConfig.APPLICATION_ID,
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE.toLong(),
        pluginIdsProvider = pluginIdsProvider,
    )

    /** 注册顺序；真正启动顺序由依赖图拓扑排序决定。 */
    val all: List<ZhijingPlugin> = listOf(
        memory,
        paper,
        plan,
        classPlugin,
        spirit,
        integration,
        platform,
    )
}

/**
 * 默认依赖的懒加载容器。
 *
 * 数据源都在首次访问时才初始化，避免仅仅创建 Host 就打开 Room 数据库。
 */
private class ZhijingPluginDependencies(context: Context) {

    private val appContext: Context = context.applicationContext

    val zhijingService: ZhijingService by lazy {
        ZhijingRuntime.service(appContext)
    }

    val zhijingRepository: ZhijingRepository by lazy {
        RoomZhijingRepository(ZhijingDatabase.get(appContext))
    }

    val paperRepository: PaperRepository by lazy {
        RoomPaperRepository(ZhijingDatabase.get(appContext).paperDao())
    }

    val spiritGateway: SpiritGateway by lazy {
        PrefsSpiritGateway(appContext)
    }

    val examWeightSync: ExamWeightSyncService by lazy {
        ExamWeightSyncService(
            zhijingRepo = zhijingRepository,
            paperRepo = paperRepository,
        )
    }

    val classScheduleSource: ClassScheduleSource by lazy {
        BridgedClassScheduleSource(appContext)
    }
}
