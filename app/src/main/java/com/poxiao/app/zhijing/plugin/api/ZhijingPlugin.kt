package com.poxiao.app.zhijing.plugin.api

/**
 * 知径插件生命周期契约。
 *
 * 设计约束：
 * - 生命周期只依赖 [ZhijingPluginContext]，不直接依赖 [android.app.Application]，
 *   便于在纯 JVM 单测里注册假插件；
 * - [dependencies] 只声明"启动顺序"，不表示运行期持有关系；具体依赖由宿主注入；
 * - [initialize] 必须可重入（stop 后再次 start 会重新调用），失败时宿主会把状态置为 FAILED；
 * - [dispose] 不抛出异常，重复调用应安全。
 */
interface ZhijingPlugin {

    /** 全局唯一 id，例如 `zhijing.memory`。 */
    val id: String

    /** 语义版本号，仅用于排障与展示。 */
    val version: String

    /**
     * 启动前需要先初始化的插件 id。
     *
     * 注册时不校验，start/stop/startAll 时统一做拓扑排序与缺失/环检测。
     */
    val dependencies: Set<String>
        get() = emptySet()

    /** 初始化插件。宿主保证依赖已先初始化；实现不得回调 Registry 触发重入。 */
    suspend fun initialize(context: ZhijingPluginContext)

    /** 释放资源。必须幂等。 */
    fun dispose()
}

/**
 * 插件初始化上下文。
 *
 * 使用字符串键 + Any 值，避免 api 包依赖 Android / Room / Compose。
 * 宿主默认注入 [ANDROID_APPLICATION]；单测可构造空上下文。
 */
class ZhijingPluginContext(
    private val attributes: Map<String, Any> = emptyMap(),
) {

    fun value(key: String): Any? = attributes[key]

    fun contains(key: String): Boolean = attributes.containsKey(key)

    companion object {
        /** Android Application Context 的键；值类型为 `android.content.Context`。 */
        const val ANDROID_APPLICATION: String = "android.applicationContext"
    }
}

/** 插件注册、启动、停止过程中的可读异常。 */
class ZhijingPluginException(
    message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)
