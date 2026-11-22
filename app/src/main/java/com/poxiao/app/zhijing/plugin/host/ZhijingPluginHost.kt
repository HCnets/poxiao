package com.poxiao.app.zhijing.plugin.host

import android.app.Application
import android.content.Context
import com.poxiao.app.zhijing.plugin.adapters.DefaultZhijingPlugins
import com.poxiao.app.zhijing.plugin.api.ClassPlugin
import com.poxiao.app.zhijing.plugin.api.IntegrationPlugin
import com.poxiao.app.zhijing.plugin.api.MemoryNoteSource
import com.poxiao.app.zhijing.plugin.api.MemoryPlugin
import com.poxiao.app.zhijing.plugin.api.PaperPlugin
import com.poxiao.app.zhijing.plugin.api.PlanPlugin
import com.poxiao.app.zhijing.plugin.api.PlatformPlugin
import com.poxiao.app.zhijing.plugin.api.SpiritPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginContext
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginIds
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginRegistry

/**
 * 默认插件宿主：用 Application Context 装配 7 个门面。
 *
 * 装配策略：
 * - Registry 在构造时注册全部插件，启动顺序由 [ZhijingPluginIds.dependencies] 决定；
 * - 具体数据源在 adapters.DefaultZhijingPlugins 的 lazy 里，只有真正调用门面方法时才打开数据库；
 * - `memory` / `paper` / ... 属性返回稳定接口，不暴露 ZhijingService / Room。
 *
 * 两个已知缺口（不编辑现有文件的约束下）：
 * 1. 笔记模型 CourseNote 定义在 notes 的 Compose 文件中，为避免 plugin 包 import UI，
 *    Host 不默认接线笔记读取；需要笔记列表时由调用方传入 [MemoryNoteSource]。
 * 2. 计划看板 V2 没有现成的 Room 版 PlanBoardRepository，本 Host 只包装
 *    ZhijingService 的倒排计划，不接管看板内存会话。
 */
class ZhijingPluginHost private constructor(
    application: Application,
    noteSource: MemoryNoteSource,
) {

    private val appContext: Context = application.applicationContext

    val registry: ZhijingPluginRegistry = ZhijingPluginRegistry(
        ZhijingPluginContext(
            mapOf(ZhijingPluginContext.ANDROID_APPLICATION to appContext),
        ),
    )

    private val plugins = DefaultZhijingPlugins(
        context = appContext,
        noteSource = noteSource,
        pluginIdsProvider = { registry.ids() },
    )

    init {
        plugins.all.forEach { plugin -> registry.register(plugin) }
    }

    val memory: MemoryPlugin
        get() = registry.requirePlugin<MemoryPlugin>(ZhijingPluginIds.MEMORY)

    val paper: PaperPlugin
        get() = registry.requirePlugin<PaperPlugin>(ZhijingPluginIds.PAPER)

    val plan: PlanPlugin
        get() = registry.requirePlugin<PlanPlugin>(ZhijingPluginIds.PLAN)

    /** Kotlin 关键字属性，供需要精确命名的调用方使用。 */
    val `class`: ClassPlugin
        get() = registry.requirePlugin<ClassPlugin>(ZhijingPluginIds.CLASS)

    /** `class` 的非关键字别名。 */
    val classPlugin: ClassPlugin
        get() = `class`

    val spirit: SpiritPlugin
        get() = registry.requirePlugin<SpiritPlugin>(ZhijingPluginIds.SPIRIT)

    val integration: IntegrationPlugin
        get() = registry.requirePlugin<IntegrationPlugin>(ZhijingPluginIds.INTEGRATION)

    val platform: PlatformPlugin
        get() = registry.requirePlugin<PlatformPlugin>(ZhijingPluginIds.PLATFORM)

    /** 启动全部插件（按依赖拓扑序）；返回 this 便于链式调用。 */
    suspend fun start(): ZhijingPluginHost {
        registry.startAll()
        return this
    }

    /** 按反向拓扑序停止全部插件。 */
    suspend fun stop() {
        registry.stopAll()
    }

    fun pluginIds(): List<String> = registry.ids()

    companion object {

        @Volatile
        private var instance: ZhijingPluginHost? = null

        /** 新建一个独立 Host（测试/多进程场景推荐）。 */
        fun create(
            application: Application,
            noteSource: MemoryNoteSource = MemoryNoteSource.Empty,
        ): ZhijingPluginHost = ZhijingPluginHost(application, noteSource)

        /**
         * 进程内单例。第一次调用决定 noteSource；后续调用返回同一实例。
         */
        fun get(
            application: Application,
            noteSource: MemoryNoteSource = MemoryNoteSource.Empty,
        ): ZhijingPluginHost = instance ?: synchronized(this) {
            instance ?: ZhijingPluginHost(application, noteSource).also { instance = it }
        }

        /** 单测/数据库重置时释放单例；不负责 stop（stop 是 suspend）。 */
        fun resetForTest() {
            synchronized(this) {
                instance = null
            }
        }
    }
}
